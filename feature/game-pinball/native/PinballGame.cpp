#include "PinballGame.hpp"

#include <algorithm>
#include <array>
#include <cmath>
#include <cstring>
#include <memory>

#include "PinballSystems.hpp"
#include "onebox/core/EngineContext.hpp"

namespace onebox::pinball {
namespace {

inline constexpr int kDenseRows = 34;
inline constexpr int kDenseCols = 32;
inline constexpr float kDenseOriginX = 19.0F;
inline constexpr float kDenseOriginY = 142.0F;
inline constexpr float kDensePitchX = 22.0F;
inline constexpr float kDensePitchY = 20.2F;
inline constexpr Vec2 kDenseBrickSize{19.4F, 17.8F};
inline constexpr Vec2 kDenseBorderVisualSize{20.2F, 18.6F};

enum class DenseCell : std::uint8_t {
    Empty = 0,
    Wall,
    Normal,
    NormalLight,
    NormalDeep,
    Hardened,
    Armor,
    Split,
    Enlarge,
    Bomb,
};

using DenseGrid = std::array<std::array<DenseCell, kDenseCols>, kDenseRows>;

float readFloat(const Command& command, std::size_t offset) {
    float value = 0.0F;
    if (command.payloadSize >= offset + sizeof(float)) {
        std::memcpy(&value, command.payload.data() + offset, sizeof(float));
    }
    return value;
}

std::uint32_t readUnsignedInt(const Command& command, std::size_t offset) {
    std::uint32_t value = 0;
    if (command.payloadSize >= offset + sizeof(value)) {
        std::memcpy(&value, command.payload.data() + offset, sizeof(value));
    }
    return value;
}

std::array<float, 4> readColor(const Command& command, std::size_t offset) {
    std::uint32_t argb = 0;
    if (command.payloadSize >= offset + sizeof(argb)) {
        std::memcpy(&argb, command.payload.data() + offset, sizeof(argb));
    }
    return {
        static_cast<float>((argb >> 16U) & 0xFFU) / 255.0F,
        static_cast<float>((argb >> 8U) & 0xFFU) / 255.0F,
        static_cast<float>(argb & 0xFFU) / 255.0F,
        static_cast<float>((argb >> 24U) & 0xFFU) / 255.0F,
    };
}

float computeAppearDelay(Vec2 position) {
    const float dx = std::abs(position.x - 360.0F) / 360.0F;
    const float dy = std::clamp((position.y - kPlayfieldTopY) / 760.0F, 0.0F, 1.0F);
    return (dx * 0.12F + dy * 0.16F);
}

Entity addWallCollider(
    EngineContext& context,
    Vec2 position,
    Vec2 halfSize,
    float rotation = 0.0F
) {
    auto& registry = context.registry();
    const Entity entity = registry.create();
    auto& transform = registry.add<Transform>(entity);
    transform.position = position;
    transform.rotation = rotation;
    registry.add<RigidBody>(entity);
    auto& collider = registry.add<BoxCollider>(entity);
    collider.halfSize = halfSize;
    collider.restitution = 0.99F;
    collider.layer = 2;
    return entity;
}

void addBorderVisual(
    EngineContext& context,
    Vec2 position,
    Vec2 size,
    float rotation = 0.0F
) {
    auto& registry = context.registry();
    const Entity border = registry.create();
    auto& transform = registry.add<Transform>(border);
    transform.position = position;
    transform.rotation = rotation;
    registry.add<BorderTag>(border);
    registry.add<BorderBlock>(border) = BorderBlock{size, computeAppearDelay(position)};
}

void addBorderBlock(
    EngineContext& context,
    Vec2 position,
    Vec2 size = {38.0F, 34.0F},
    float rotation = 0.0F
) {
    addBorderVisual(context, position, size, rotation);
    addWallCollider(context, position, size * 0.5F, rotation);
}

void addBrick(
    EngineContext& context,
    Vec2 position,
    BrickEffect effect,
    int hitPoints,
    std::uint32_t score,
    Vec2 size = {38.0F, 34.0F},
    std::uint8_t variant = 0
) {
    auto& registry = context.registry();
    auto* gameState = state(context);
    const Entity brickEntity = registry.create();
    registry.add<Transform>(brickEntity).position = position;
    registry.add<RigidBody>(brickEntity);
    auto& collider = registry.add<BoxCollider>(brickEntity);
    collider.halfSize = size * 0.5F;
    collider.restitution = 0.98F;
    collider.layer = 4;
    registry.add<Brick>(brickEntity) = Brick{
        hitPoints,
        hitPoints,
        score,
        effect,
        variant,
        size,
        0.0F,
        computeAppearDelay(position),
    };
    ++gameState->remainingBricks;
    ++gameState->totalBricks;
}

Vec2 denseCellCenter(int row, int col) {
    return {
        kDenseOriginX + static_cast<float>(col) * kDensePitchX,
        kDenseOriginY + static_cast<float>(row) * kDensePitchY,
    };
}

void fillRect(DenseGrid& grid, int r0, int c0, int r1, int c1, DenseCell value) {
    const int minR = std::clamp(r0, 0, kDenseRows - 1);
    const int maxR = std::clamp(r1, 0, kDenseRows - 1);
    const int minC = std::clamp(c0, 0, kDenseCols - 1);
    const int maxC = std::clamp(c1, 0, kDenseCols - 1);
    for (int r = minR; r <= maxR; ++r) {
        for (int c = minC; c <= maxC; ++c) {
            grid[static_cast<std::size_t>(r)][static_cast<std::size_t>(c)] = value;
        }
    }
}

void frameOuterBorder(DenseGrid& grid) {
    fillRect(grid, 0, 0, 0, kDenseCols - 1, DenseCell::Wall);
    fillRect(grid, kDenseRows - 1, 0, kDenseRows - 1, kDenseCols - 1, DenseCell::Wall);
    fillRect(grid, 0, 0, kDenseRows - 1, 0, DenseCell::Wall);
    fillRect(grid, 0, kDenseCols - 1, kDenseRows - 1, kDenseCols - 1, DenseCell::Wall);
}

void setCellIfBreakable(DenseGrid& grid, int row, int col, DenseCell value) {
    if (row <= 0 || row >= kDenseRows - 1 || col <= 0 || col >= kDenseCols - 1) return;
    const DenseCell current = grid[static_cast<std::size_t>(row)][static_cast<std::size_t>(col)];
    if (current == DenseCell::Empty || current == DenseCell::Wall || current == DenseCell::Armor) return;
    grid[static_cast<std::size_t>(row)][static_cast<std::size_t>(col)] = value;
}

void instantiateDenseGrid(EngineContext& context, const DenseGrid& grid) {
    std::array<std::array<bool, kDenseCols>, kDenseRows> wallColliderAssigned{};

    for (int r = 0; r < kDenseRows; ++r) {
        for (int c = 0; c < kDenseCols; ++c) {
            const DenseCell cell = grid[static_cast<std::size_t>(r)][static_cast<std::size_t>(c)];
            const Vec2 pos = denseCellCenter(r, c);
            switch (cell) {
                case DenseCell::Empty:
                    break;
                case DenseCell::Wall:
                    addBorderVisual(context, pos, kDenseBorderVisualSize);
                    break;
                case DenseCell::Normal:
                    addBrick(context, pos, BrickEffect::Normal, 1, 80, kDenseBrickSize, 0);
                    break;
                case DenseCell::NormalLight:
                    addBrick(context, pos, BrickEffect::Normal, 1, 80, kDenseBrickSize, 1);
                    break;
                case DenseCell::NormalDeep:
                    addBrick(context, pos, BrickEffect::Normal, 1, 80, kDenseBrickSize, 2);
                    break;
                case DenseCell::Hardened:
                    addBrick(context, pos, BrickEffect::Normal, 2, 150, kDenseBrickSize, 1);
                    break;
                case DenseCell::Armor:
                    addBrick(context, pos, BrickEffect::Armor, 3, 260, kDenseBrickSize, 0);
                    break;
                case DenseCell::Split:
                    addBrick(context, pos, BrickEffect::Split, 1, 140, kDenseBrickSize, 0);
                    break;
                case DenseCell::Enlarge:
                    addBrick(context, pos, BrickEffect::Enlarge, 1, 140, kDenseBrickSize, 0);
                    break;
                case DenseCell::Bomb:
                    addBrick(context, pos, BrickEffect::Bomb, 1, 180, kDenseBrickSize, 0);
                    break;
            }
        }
    }

    constexpr float wallHalfThicknessX = 9.0F;
    constexpr float wallHalfThicknessY = 7.5F;
    for (int r = 0; r < kDenseRows; ++r) {
        int c = 0;
        while (c < kDenseCols) {
            if (grid[static_cast<std::size_t>(r)][static_cast<std::size_t>(c)] != DenseCell::Wall) {
                ++c;
                continue;
            }
            int endC = c;
            while (
                endC + 1 < kDenseCols &&
                grid[static_cast<std::size_t>(r)][static_cast<std::size_t>(endC + 1)] == DenseCell::Wall
            ) {
                ++endC;
            }
            const int runLen = endC - c + 1;
            if (runLen >= 2) {
                for (int k = c; k <= endC; ++k) {
                    wallColliderAssigned[static_cast<std::size_t>(r)][static_cast<std::size_t>(k)] = true;
                }
                const Vec2 left = denseCellCenter(r, c);
                const Vec2 right = denseCellCenter(r, endC);
                const Vec2 center{(left.x + right.x) * 0.5F, left.y};
                const float halfWidth = (right.x - left.x) * 0.5F + wallHalfThicknessX;
                addWallCollider(context, center, {halfWidth, wallHalfThicknessY});
            }
            c = endC + 1;
        }
    }

    for (int c = 0; c < kDenseCols; ++c) {
        int r = 0;
        while (r < kDenseRows) {
            const bool isUnassignedWall =
                grid[static_cast<std::size_t>(r)][static_cast<std::size_t>(c)] == DenseCell::Wall &&
                !wallColliderAssigned[static_cast<std::size_t>(r)][static_cast<std::size_t>(c)];
            if (!isUnassignedWall) {
                ++r;
                continue;
            }
            int endR = r;
            while (
                endR + 1 < kDenseRows &&
                grid[static_cast<std::size_t>(endR + 1)][static_cast<std::size_t>(c)] == DenseCell::Wall &&
                !wallColliderAssigned[static_cast<std::size_t>(endR + 1)][static_cast<std::size_t>(c)]
            ) {
                ++endR;
            }
            for (int k = r; k <= endR; ++k) {
                wallColliderAssigned[static_cast<std::size_t>(k)][static_cast<std::size_t>(c)] = true;
            }
            const Vec2 top = denseCellCenter(r, c);
            const Vec2 bottom = denseCellCenter(endR, c);
            const Vec2 center{top.x, (top.y + bottom.y) * 0.5F};
            const float halfHeight = (bottom.y - top.y) * 0.5F + wallHalfThicknessY;
            addWallCollider(context, center, {wallHalfThicknessX, halfHeight});
            r = endR + 1;
        }
    }
}

// 第 1 关：织锦初鸣（轻松解压爽关：68 枚对称脉冲分裂核心 + 12 枚连锁炸弹 + 14 枚变大晶块，首球即爆满屏 96 球风暴）
void buildFirstLevel(EngineContext& context) {
    constexpr int rows = 24;
    constexpr int cols = 24;
    constexpr float pitchX = 27.6F;
    constexpr float pitchY = 23.4F;
    constexpr float originX = 360.0F - (cols - 1) * 0.5F * pitchX;
    constexpr float originY = 148.0F;
    constexpr Vec2 brickSize{24.6F, 20.6F};

    constexpr std::array<std::array<int, 2>, 68> splitCells{{
        // 底部宽容迎击新月带（随便怎么发都能 2 秒引爆多球爽感）
        {{23, 5}}, {{23, 8}}, {{23, 11}}, {{23, 12}}, {{23, 15}}, {{23, 18}},
        {{22, 7}}, {{22, 10}}, {{22, 13}}, {{22, 16}},
        {{21, 3}}, {{21, 6}}, {{21, 9}}, {{21, 11}}, {{21, 12}}, {{21, 14}}, {{21, 17}}, {{21, 20}},
        {{19, 4}}, {{19, 8}}, {{19, 11}}, {{19, 12}}, {{19, 15}}, {{19, 19}},
        // 下半区钻石翼
        {{17, 2}}, {{17, 6}}, {{17, 10}}, {{17, 13}}, {{17, 17}}, {{17, 21}},
        {{15, 5}}, {{15, 8}}, {{15, 15}}, {{15, 18}},
        {{14, 3}}, {{14, 10}}, {{14, 13}}, {{14, 20}},
        // 中央核心花瓣
        {{12, 4}}, {{12, 8}}, {{12, 11}}, {{12, 12}}, {{12, 15}}, {{12, 19}},
        {{10, 6}}, {{10, 9}}, {{10, 14}}, {{10, 17}},
        {{9, 3}}, {{9, 11}}, {{9, 12}}, {{9, 20}},
        // 上半区扩散阵
        {{7, 5}}, {{7, 8}}, {{7, 15}}, {{7, 18}},
        {{5, 3}}, {{5, 7}}, {{5, 11}}, {{5, 12}}, {{5, 16}}, {{5, 20}},
        {{3, 5}}, {{3, 9}}, {{3, 14}}, {{3, 18}},
        {{1, 11}}, {{1, 12}},
    }};
    constexpr std::array<std::array<int, 2>, 14> enlargeCells{{
        {{20, 2}}, {{20, 10}}, {{20, 13}}, {{20, 21}},
        {{16, 4}}, {{16, 19}},
        {{12, 6}}, {{12, 17}},
        {{8, 2}}, {{8, 11}}, {{8, 12}}, {{8, 21}},
        {{4, 6}}, {{4, 17}},
    }};
    constexpr std::array<std::array<int, 2>, 12> bombCells{{
        {{20, 7}}, {{20, 16}},
        {{16, 11}}, {{16, 12}},
        {{13, 4}}, {{13, 19}},
        {{11, 11}}, {{11, 12}},
        {{6, 4}}, {{6, 19}},
        {{6, 11}}, {{6, 12}},
    }};

    for (int row = 0; row < rows; ++row) {
        for (int col = 0; col < cols; ++col) {
            const Vec2 position{originX + col * pitchX, originY + row * pitchY};
            // 对称菱形水波纹三阶色彩织锦
            const float dist = std::abs(static_cast<float>(row) - 11.5F) + std::abs(static_cast<float>(col) - 11.5F);
            const std::uint8_t variant = static_cast<std::uint8_t>(static_cast<int>(dist / 4.2F) % 3);

            BrickEffect effect = BrickEffect::Normal;
            auto matches = [row, col](const auto& list) {
                return std::any_of(list.begin(), list.end(), [row, col](const auto& cell) {
                    return cell[0] == row && cell[1] == col;
                });
            };
            if (matches(bombCells)) {
                effect = BrickEffect::Bomb;
            } else if (matches(enlargeCells)) {
                effect = BrickEffect::Enlarge;
            } else if (matches(splitCells)) {
                effect = BrickEffect::Split;
            }
            const std::uint32_t score = effect == BrickEffect::Bomb ? 160 : (effect == BrickEffect::Normal ? 80 : 120);
            addBrick(context, position, effect, 1, score, brickSize, variant);
        }
    }
}

void buildEnclosedLevel(EngineContext& context, bool narrowEntrance) {
    constexpr std::array<std::array<int, 2>, 32> splitPositions{{
        {{1, 3}}, {{1, 7}}, {{1, 12}},
        {{2, 2}}, {{2, 5}}, {{2, 9}}, {{2, 13}},
        {{3, 4}}, {{3, 6}}, {{3, 10}}, {{3, 13}},
        {{4, 2}}, {{4, 8}}, {{4, 12}},
        {{6, 3}}, {{6, 7}}, {{6, 11}}, {{6, 14}},
        {{7, 2}}, {{7, 5}}, {{7, 9}}, {{7, 13}},
        {{8, 1}}, {{8, 6}}, {{8, 11}}, {{8, 14}},
        {{9, 4}}, {{9, 8}}, {{9, 12}},
        {{11, 5}}, {{11, 10}}, {{12, 4}},
    }};
    constexpr std::array<std::array<int, 2>, 4> extraEnlargePositions{{
        {{2, 7}}, {{7, 4}}, {{9, 10}}, {{11, 7}},
    }};
    constexpr std::array<std::array<int, 2>, 4> bombPositions{{
        {{3, 8}}, {{6, 5}}, {{6, 10}}, {{10, 7}},
    }};
    constexpr float originY = 148.0F;
    constexpr float pitchY = 38.0F;
    constexpr Vec2 blockSize{38.0F, 34.0F};

    for (int row = 0; row < 16; ++row) {
        for (int column = 0; column < 16; ++column) {
            const Vec2 position{30.0F + column * 44.0F, originY + row * pitchY};
            const bool isBottomBorder = row == 15 && (
                column <= 4 || column >= 11 ||
                (narrowEntrance && column >= 5 && column <= 10 && column != 9 && column != 10)
            );
            if (row == 0 || column == 0 || column == 15 || isBottomBorder) {
                addBorderBlock(context, position, blockSize);
                continue;
            }
            if (row == 15) continue;
            if (row == 12 && column >= 6 && column <= 9) continue;
            if (row == 13 && column >= 5 && column <= 10) continue;
            if (row == 14 && column >= 4 && column <= 11) continue;

            BrickEffect effect = row == 5 && (column % 3 == 1) ? BrickEffect::Enlarge : BrickEffect::Normal;
            const bool isSplit = std::any_of(
                splitPositions.begin(),
                splitPositions.end(),
                [row, column](const auto& cell) { return cell[0] == row && cell[1] == column; }
            );
            const bool isExtraEnlarge = std::any_of(
                extraEnlargePositions.begin(),
                extraEnlargePositions.end(),
                [row, column](const auto& cell) { return cell[0] == row && cell[1] == column; }
            );
            const bool isBomb = std::any_of(
                bombPositions.begin(),
                bombPositions.end(),
                [row, column](const auto& cell) { return cell[0] == row && cell[1] == column; }
            );
            if (isSplit) effect = BrickEffect::Split;
            if (isExtraEnlarge) effect = BrickEffect::Enlarge;
            if (isBomb) effect = BrickEffect::Bomb;
            if (narrowEntrance && row == 11 && (column == 8 || column == 9 || column == 10)) {
                effect = BrickEffect::Split;
            }
            const std::uint8_t variant = static_cast<std::uint8_t>((row / 3 + column / 5) % 3);
            addBrick(context, position, effect, 1, effect == BrickEffect::Bomb ? 160 : 100, blockSize, variant);
        }
    }
    if (narrowEntrance) {
        const float gateY = originY + 15.0F * pitchY;
        addBorderBlock(context, {417.5F, gateY}, {33.0F, 34.0F});
        addBorderBlock(context, {478.5F, gateY}, {33.0F, 34.0F});
    }
}

void buildLevel4TwinLock(EngineContext& context) {
    DenseGrid g{};
    frameOuterBorder(g);
    constexpr std::array<DenseCell, 3> shades{
        DenseCell::Normal,
        DenseCell::NormalLight,
        DenseCell::NormalDeep,
    };
    for (int r = 1; r < kDenseRows - 1; ++r) {
        for (int c = 1; c < kDenseCols - 1; ++c) {
            const int band = ((r + std::abs(c - 15)) / 5) % 3;
            g[static_cast<std::size_t>(r)][static_cast<std::size_t>(c)] = shades[static_cast<std::size_t>(band)];
        }
    }

    g[33][15] = DenseCell::Empty;
    g[33][16] = DenseCell::Empty;
    fillRect(g, 30, 6, 32, 25, DenseCell::Empty);
    fillRect(g, 29, 5, 32, 5, DenseCell::Wall);
    fillRect(g, 29, 26, 32, 26, DenseCell::Wall);
    fillRect(g, 29, 7, 29, 24, DenseCell::Wall);

    g[29][6] = DenseCell::Armor;
    g[30][6] = DenseCell::Enlarge;
    g[29][25] = DenseCell::Armor;
    g[30][25] = DenseCell::Split;

    constexpr std::array<std::array<int, 2>, 38> splits{{
        {{28, 6}}, {{28, 25}}, {{27, 5}}, {{27, 7}}, {{27, 24}}, {{27, 26}},
        {{26, 6}}, {{26, 7}}, {{26, 12}}, {{26, 19}}, {{26, 24}}, {{26, 25}},
        {{23, 4}}, {{23, 27}}, {{22, 10}}, {{22, 15}}, {{22, 16}}, {{22, 21}},
        {{19, 7}}, {{19, 24}}, {{18, 12}}, {{18, 15}}, {{18, 16}}, {{18, 19}},
        {{14, 4}}, {{14, 27}}, {{13, 8}}, {{13, 14}}, {{13, 17}}, {{13, 23}},
        {{9, 6}}, {{9, 15}}, {{9, 16}}, {{9, 25}},
        {{5, 11}}, {{5, 20}}, {{3, 4}}, {{3, 27}},
    }};
    for (const auto& p : splits) setCellIfBreakable(g, p[0], p[1], DenseCell::Split);

    constexpr std::array<std::array<int, 2>, 6> enlarges{{
        {{24, 15}}, {{24, 16}}, {{15, 12}}, {{15, 19}}, {{7, 7}}, {{7, 24}},
    }};
    for (const auto& p : enlarges) setCellIfBreakable(g, p[0], p[1], DenseCell::Enlarge);

    constexpr std::array<std::array<int, 2>, 5> bombs{{
        {{25, 15}}, {{20, 9}}, {{20, 22}}, {{11, 15}}, {{6, 16}},
    }};
    for (const auto& p : bombs) setCellIfBreakable(g, p[0], p[1], DenseCell::Bomb);

    instantiateDenseGrid(context, g);
}

void buildLevel5Labyrinth(EngineContext& context) {
    DenseGrid g{};
    frameOuterBorder(g);
    constexpr std::array<DenseCell, 3> shades{
        DenseCell::NormalLight,
        DenseCell::Normal,
        DenseCell::NormalDeep,
    };
    for (int r = 1; r <= 26; ++r) {
        for (int c = 1; c < kDenseCols - 1; ++c) {
            const int band = ((r / 4) + ((c / 8) % 2)) % 3;
            g[static_cast<std::size_t>(r)][static_cast<std::size_t>(c)] = shades[static_cast<std::size_t>(band)];
        }
    }

    for (const int wallRow : {27, 29, 31, 33}) {
        fillRect(g, wallRow, 1, wallRow, kDenseCols - 2, DenseCell::Wall);
    }
    for (const int corridorRow : {28, 30, 32}) {
        fillRect(g, corridorRow, 1, corridorRow, kDenseCols - 2, DenseCell::Empty);
    }

    g[33][12] = DenseCell::Empty;
    g[33][13] = DenseCell::Empty;
    g[31][21] = DenseCell::Empty;
    g[31][22] = DenseCell::Empty;
    g[29][8] = DenseCell::Empty;
    g[29][9] = DenseCell::Empty;
    g[27][13] = DenseCell::Empty;
    g[27][14] = DenseCell::Empty;
    g[26][13] = DenseCell::Empty;

    constexpr std::array<std::array<int, 2>, 38> splits{{
        {{25, 12}}, {{25, 13}}, {{25, 14}}, {{25, 15}},
        {{24, 8}}, {{24, 13}}, {{24, 14}}, {{24, 21}},
        {{22, 5}}, {{22, 9}}, {{22, 16}}, {{22, 20}}, {{22, 26}},
        {{19, 11}}, {{19, 19}},
        {{18, 4}}, {{18, 6}}, {{18, 15}}, {{18, 25}}, {{18, 28}},
        {{15, 13}}, {{15, 18}},
        {{13, 6}}, {{13, 11}}, {{13, 20}}, {{13, 25}},
        {{10, 4}}, {{10, 12}}, {{10, 19}}, {{10, 27}},
        {{8, 8}}, {{8, 16}}, {{8, 23}},
        {{4, 6}}, {{4, 14}}, {{4, 17}}, {{4, 25}}, {{2, 15}},
    }};
    for (const auto& p : splits) setCellIfBreakable(g, p[0], p[1], DenseCell::Split);

    constexpr std::array<std::array<int, 2>, 6> enlarges{{
        {{20, 13}}, {{15, 8}}, {{15, 23}}, {{10, 15}}, {{5, 10}}, {{5, 21}},
    }};
    for (const auto& p : enlarges) setCellIfBreakable(g, p[0], p[1], DenseCell::Enlarge);

    constexpr std::array<std::array<int, 2>, 5> bombs{{
        {{23, 14}}, {{17, 10}}, {{17, 21}}, {{11, 16}}, {{6, 15}},
    }};
    for (const auto& p : bombs) setCellIfBreakable(g, p[0], p[1], DenseCell::Bomb);

    instantiateDenseGrid(context, g);
}

void buildLevel6Trident(EngineContext& context) {
    DenseGrid g{};
    frameOuterBorder(g);
    constexpr std::array<DenseCell, 3> shades{
        DenseCell::NormalLight,
        DenseCell::NormalDeep,
        DenseCell::Normal,
    };
    for (int r = 1; r <= 32; ++r) {
        for (int c = 1; c < kDenseCols - 1; ++c) {
            const float dist = std::abs(static_cast<float>(r) - 16.5F) + std::abs(static_cast<float>(c) - 15.5F);
            const int dInt = static_cast<int>(dist);
            if (dInt == 6 || dInt == 12) {
                g[static_cast<std::size_t>(r)][static_cast<std::size_t>(c)] = DenseCell::Hardened;
            } else {
                const int ring = static_cast<int>(dist / 5.5F) % 3;
                g[static_cast<std::size_t>(r)][static_cast<std::size_t>(c)] = shades[static_cast<std::size_t>(ring)];
            }
        }
    }

    g[33][15] = DenseCell::Empty;
    g[33][16] = DenseCell::Empty;
    fillRect(g, 2, 15, 32, 16, DenseCell::Empty);
    fillRect(g, 2, 14, 32, 14, DenseCell::Wall);
    fillRect(g, 2, 17, 32, 17, DenseCell::Wall);

    fillRect(g, 22, 7, 23, 24, DenseCell::Empty);
    fillRect(g, 24, 6, 24, 14, DenseCell::Wall);
    fillRect(g, 24, 17, 24, 25, DenseCell::Wall);
    fillRect(g, 21, 9, 21, 14, DenseCell::Wall);
    fillRect(g, 21, 17, 21, 22, DenseCell::Wall);

    fillRect(g, 8, 7, 23, 8, DenseCell::Empty);
    fillRect(g, 7, 6, 24, 6, DenseCell::Wall);
    fillRect(g, 7, 9, 21, 9, DenseCell::Wall);
    fillRect(g, 7, 6, 7, 9, DenseCell::Wall);

    fillRect(g, 8, 23, 23, 24, DenseCell::Empty);
    fillRect(g, 7, 22, 21, 22, DenseCell::Wall);
    fillRect(g, 7, 25, 24, 25, DenseCell::Wall);
    fillRect(g, 7, 22, 7, 25, DenseCell::Wall);

    constexpr std::array<std::array<int, 2>, 38> splits{{
        {{1, 14}}, {{1, 15}}, {{1, 16}}, {{1, 17}},
        {{2, 12}}, {{2, 19}}, {{3, 8}}, {{3, 12}}, {{3, 19}}, {{3, 23}},
        {{5, 4}}, {{5, 11}}, {{5, 20}}, {{5, 27}},
        {{9, 3}}, {{9, 12}}, {{9, 19}}, {{9, 28}},
        {{12, 11}}, {{12, 20}}, {{14, 4}}, {{14, 27}},
        {{16, 3}}, {{16, 12}}, {{16, 19}}, {{16, 28}},
        {{18, 11}}, {{18, 20}}, {{20, 4}}, {{20, 27}},
        {{26, 4}}, {{26, 12}}, {{26, 19}}, {{26, 27}},
        {{27, 8}}, {{27, 23}}, {{30, 4}}, {{30, 27}},
    }};
    for (const auto& p : splits) setCellIfBreakable(g, p[0], p[1], DenseCell::Split);

    constexpr std::array<std::array<int, 2>, 8> enlarges{{
        {{2, 10}}, {{2, 21}}, {{10, 3}}, {{10, 28}},
        {{15, 12}}, {{15, 19}}, {{28, 11}}, {{28, 20}},
    }};
    for (const auto& p : enlarges) setCellIfBreakable(g, p[0], p[1], DenseCell::Enlarge);

    constexpr std::array<std::array<int, 2>, 5> bombs{{
        {{4, 15}}, {{11, 4}}, {{11, 27}}, {{28, 6}}, {{28, 25}},
    }};
    for (const auto& p : bombs) setCellIfBreakable(g, p[0], p[1], DenseCell::Bomb);

    instantiateDenseGrid(context, g);
}

void buildLevel7CircularFortress(EngineContext& context) {
    for (int c = 0; c < kDenseCols; ++c) {
        addBorderVisual(context, {kDenseOriginX + c * kDensePitchX, kDenseOriginY}, kDenseBorderVisualSize);
    }
    addWallCollider(context, {360.0F, kDenseOriginY}, {356.0F, 8.5F});

    constexpr Vec2 ringCenter{360.0F, 470.0F};
    constexpr float ringRadius = 304.0F;
    constexpr int segmentCount = 68;
    constexpr float twoPi = 6.2831853F;
    constexpr float bottomAngle = 1.5707963F;
    constexpr float gateHalfAngle = 0.092F;

    for (int i = 0; i < segmentCount; ++i) {
        const float theta = (static_cast<float>(i) + 0.5F) / static_cast<float>(segmentCount) * twoPi;
        float diff = std::fmod(theta - bottomAngle + 3.14159265F, twoPi);
        if (diff < 0.0F) diff += twoPi;
        diff = std::abs(diff - 3.14159265F);
        if (diff < gateHalfAngle) continue;

        const Vec2 pos{
            ringCenter.x + std::cos(theta) * ringRadius,
            ringCenter.y + std::sin(theta) * ringRadius,
        };
        const float tangentRotation = theta + 1.5707963F;
        addBorderBlock(context, pos, {34.0F, 14.0F}, tangentRotation);
    }

    const float gateXOffset = std::sin(gateHalfAngle) * ringRadius;
    const float gateY = ringCenter.y + std::cos(gateHalfAngle) * ringRadius + 14.0F;
    addBorderBlock(context, {ringCenter.x - gateXOffset, gateY}, {13.0F, 28.0F});
    addBorderBlock(context, {ringCenter.x + gateXOffset, gateY}, {13.0F, 28.0F});

    constexpr std::array<std::uint8_t, 3> variants{1U, 0U, 2U};
    for (int r = 1; r < kDenseRows - 2; ++r) {
        for (int c = 1; c < kDenseCols - 1; ++c) {
            const Vec2 pos = denseCellCenter(r, c);
            const float dx = pos.x - ringCenter.x;
            const float dy = pos.y - ringCenter.y;
            const float dist = std::sqrt(dx * dx + dy * dy);
            if (dist > ringRadius - 26.0F) continue;

            const float wingDrop = 78.0F * std::pow(std::min(1.0F, std::abs(dx) / 275.0F), 1.65F);
            const float domeFloorY = ringCenter.y + 50.0F + wingDrop;
            if (pos.y > domeFloorY) continue;

            BrickEffect effect = BrickEffect::Normal;
            int hp = 1;
            std::uint32_t score = 90;
            const std::uint8_t variant = variants[static_cast<std::size_t>(static_cast<int>(dist / 66.0F) % 3)];

            if (std::abs(dist - 124.0F) < 10.5F) {
                hp = 2;
                score = 160;
            }
            if (
                (r == 18 && (c == 11 || c == 14 || c == 17 || c == 20)) ||
                (r == 17 && (c == 8 || c == 15 || c == 16 || c == 23)) ||
                (r == 15 && (c == 6 || c == 12 || c == 19 || c == 25)) ||
                (r == 13 && (c == 9 || c == 15 || c == 16 || c == 22)) ||
                (r == 11 && (c == 7 || c == 11 || c == 20 || c == 24)) ||
                (r == 9 && (c == 10 || c == 14 || c == 17 || c == 21)) ||
                (r == 7 && (c == 12 || c == 15 || c == 16 || c == 19)) ||
                (r == 5 && (c == 13 || c == 18))
            ) {
                effect = BrickEffect::Split;
                hp = 1;
                score = 150;
            } else if (
                (r == 16 && (c == 10 || c == 21)) ||
                (r == 12 && (c == 15 || c == 16)) ||
                (r == 8 && (c == 15 || c == 16))
            ) {
                effect = BrickEffect::Bomb;
                hp = 1;
                score = 180;
            } else if (
                (r == 16 && (c == 15 || c == 16)) ||
                (r == 12 && (c == 7 || c == 24)) ||
                (r == 10 && (c == 15 || c == 16))
            ) {
                effect = BrickEffect::Enlarge;
                hp = 1;
                score = 150;
            } else if (r == 19 && (c == 14 || c == 17)) {
                effect = BrickEffect::Armor;
                hp = 3;
                score = 260;
            }

            addBrick(context, pos, effect, hp, score, kDenseBrickSize, variant);
        }
    }
}

void buildLevel8Citadel(EngineContext& context) {
    DenseGrid g{};
    frameOuterBorder(g);
    constexpr std::array<DenseCell, 3> shades{
        DenseCell::NormalDeep,
        DenseCell::Normal,
        DenseCell::NormalLight,
    };
    for (int r = 1; r <= 27; ++r) {
        for (int c = 1; c < kDenseCols - 1; ++c) {
            const float dist = std::abs(static_cast<float>(r) - 12.0F) + std::abs(static_cast<float>(c) - 15.5F);
            const int band = static_cast<int>(dist / 4.5F) % 3;
            g[static_cast<std::size_t>(r)][static_cast<std::size_t>(c)] = shades[static_cast<std::size_t>(band)];
        }
    }

    fillRect(g, 33, 0, 33, kDenseCols - 1, DenseCell::Wall);
    g[33][8] = DenseCell::Empty;
    g[33][9] = DenseCell::Empty;
    g[33][22] = DenseCell::Empty;
    g[33][23] = DenseCell::Empty;
    fillRect(g, 32, 1, 32, kDenseCols - 2, DenseCell::Empty);
    fillRect(g, 31, 1, 31, kDenseCols - 2, DenseCell::Wall);
    g[31][15] = DenseCell::Empty;
    g[31][16] = DenseCell::Empty;

    for (const int r : {29, 30}) {
        fillRect(g, r, 1, r, 4, DenseCell::Normal);
        fillRect(g, r, 6, r, 25, DenseCell::Empty);
        fillRect(g, r, 27, r, 30, DenseCell::Normal);
    }
    fillRect(g, 28, 5, 30, 5, DenseCell::Wall);
    fillRect(g, 28, 26, 30, 26, DenseCell::Wall);
    fillRect(g, 28, 5, 28, 26, DenseCell::Wall);
    g[28][8] = DenseCell::Armor;
    g[28][9] = DenseCell::Armor;
    g[28][22] = DenseCell::Armor;
    g[28][23] = DenseCell::Armor;

    fillRect(g, 7, 10, 7, 21, DenseCell::Wall);
    fillRect(g, 7, 10, 16, 10, DenseCell::Wall);
    fillRect(g, 7, 21, 16, 21, DenseCell::Wall);
    fillRect(g, 16, 12, 16, 19, DenseCell::Wall);
    g[16][11] = DenseCell::Armor;
    g[16][20] = DenseCell::Armor;
    fillRect(g, 8, 11, 15, 20, DenseCell::Hardened);

    constexpr std::array<std::array<int, 2>, 40> splits{{
        {{27, 8}}, {{27, 9}}, {{27, 22}}, {{27, 23}},
        {{25, 4}}, {{25, 8}}, {{25, 13}}, {{25, 18}}, {{25, 23}}, {{25, 27}},
        {{22, 7}}, {{22, 15}}, {{22, 16}}, {{22, 24}},
        {{21, 5}}, {{21, 26}}, {{19, 8}}, {{19, 23}},
        {{15, 4}}, {{15, 11}}, {{15, 20}}, {{15, 27}},
        {{14, 12}}, {{14, 19}}, {{12, 5}}, {{12, 14}}, {{12, 17}}, {{12, 26}},
        {{10, 13}}, {{10, 18}}, {{9, 15}}, {{9, 16}},
        {{6, 4}}, {{6, 11}}, {{6, 20}}, {{6, 27}},
        {{3, 8}}, {{3, 11}}, {{3, 20}}, {{3, 23}},
    }};
    for (const auto& p : splits) setCellIfBreakable(g, p[0], p[1], DenseCell::Split);

    constexpr std::array<std::array<int, 2>, 6> enlarges{{
        {{13, 15}}, {{13, 16}}, {{24, 15}}, {{24, 16}}, {{9, 5}}, {{9, 26}},
    }};
    for (const auto& p : enlarges) setCellIfBreakable(g, p[0], p[1], DenseCell::Enlarge);

    constexpr std::array<std::array<int, 2>, 6> bombs{{
        {{26, 15}}, {{18, 15}}, {{11, 15}}, {{11, 16}}, {{4, 15}}, {{4, 16}},
    }};
    for (const auto& p : bombs) setCellIfBreakable(g, p[0], p[1], DenseCell::Bomb);

    instantiateDenseGrid(context, g);
}

void buildAdvancedLevel(EngineContext& context, std::uint32_t level) {
    switch ((level - 4U) % 5U) {
        case 0U: buildLevel4TwinLock(context); break;
        case 1U: buildLevel5Labyrinth(context); break;
        case 2U: buildLevel6Trident(context); break;
        case 3U: buildLevel7CircularFortress(context); break;
        default: buildLevel8Citadel(context); break;
    }
}

float initialPaddleXForLevel(std::uint32_t level) {
    if (level >= 4U && ((level - 4U) % 5U) == 1U) {
        return kDenseOriginX + 12.5F * kDensePitchX;
    }
    return 360.0F;
}

float initialAimAngleForLevel(std::uint32_t level) {
    if (level >= 4U) {
        const std::uint32_t slot = (level - 4U) % 5U;
        if (slot == 0U) return -0.48F;
        if (slot == 4U) return -0.30F;
    }
    return 0.0F;
}

struct PinballRegistrar {
    PinballRegistrar() {
        GameRegistry::registerGame("pinball", [] { return std::make_unique<PinballGame>(); });
    }
};

const PinballRegistrar registrar;

}  // namespace

void PinballGame::onAttach(EngineContext& context) {
    context.audioEnabled = true;
    context.grid().configure({kWorldWidth, kWorldHeight}, 36.0F);
    context.gravity = {0.0F, 14.0F};
    context.events().subscribe<PaddleControlTag>();
    context.events().subscribe<BrickHitTag>();
    context.events().subscribe<PentatonicAudioTag>();
    context.events().subscribe<HapticsTag>();
    context.events().subscribe<CameraTag>();
    context.systems().addPrePhysics(paddleControlSystem);
    context.systems().addPrePhysics(aimPreviewSystem);
    context.systems().addPrePhysics(ballMotionSystem);
    context.systems().addPostPhysics(paddleBounceSystem);
    context.systems().addPostPhysics(brickHitSystem);
    context.systems().addPostPhysics(brickCleanupSystem);
    context.systems().addPostPhysics(roundSystem);
    context.systems().addPostPhysics(pentatonicAudioSystem);
    context.systems().addPostPhysics(hapticsSystem);
    context.systems().addPostPhysics(cameraSystem);
    context.systems().addPostPhysics(renderSceneSystem);
    context.systems().addPostPhysics(snapshotSystem);
}

void PinballGame::onStart(EngineContext& context) {
    buildWorld(context, 0, 3, 1, /*awaitingInitialStart=*/true);
}

void PinballGame::updateAimFromWorld(EngineContext& context, float worldX, float worldY) {
    auto* gameState = state(context);
    if (!gameState) return;
    const auto* paddleCollider = context.registry().get<BoxCollider>(gameState->paddle);
    const float margin = (paddleCollider ? paddleCollider->halfSize.x : 72.0F) + 10.0F;

    if (gameState->phase != Phase::Ready) {
        gameState->paddleTargetX = std::clamp(worldX, margin, kWorldWidth - margin);
        return;
    }

    const float paddleZoneTop = gameState->dynamicPaddleY - 96.0F;
    if (worldY >= paddleZoneTop) {
        gameState->paddleTargetX = std::clamp(worldX, margin, kWorldWidth - margin);
    } else {
        const auto* ballTransform = context.registry().get<Transform>(gameState->ball);
        const Vec2 origin = ballTransform
            ? ballTransform->position
            : Vec2{gameState->paddleTargetX, gameState->dynamicPaddleY - 26.0F};
        const float dx = worldX - origin.x;
        const float dy = std::min(-36.0F, worldY - origin.y);
        float angle = std::clamp(std::atan2(dx, -dy), -1.04F, 1.04F);
        if (std::abs(angle) < 0.028F) angle = 0.0F;
        gameState->aimAngle = angle;
    }
}

void PinballGame::handleWorldPointer(EngineContext& context, std::uint32_t action, float worldX, float worldY) {
    auto* gameState = state(context);
    if (!gameState) return;
    const float paddleZoneTop = gameState->dynamicPaddleY - 96.0F;
    if (action == 0U) { // Down
        if (worldY < kPlayfieldTopY - 24.0F) {
            gameState->aimingActive = false;
            return;
        }
        if (gameState->phase == Phase::Ready) {
            if (worldY < paddleZoneTop) {
                gameState->awaitingInitialStart = false;
                gameState->aimingActive = true;
            } else {
                gameState->aimingActive = false;
            }
        }
        updateAimFromWorld(context, worldX, worldY);
    } else if (action == 1U) { // Move
        if (worldY < kPlayfieldTopY - 24.0F) return;
        if (gameState->phase == Phase::Ready && worldY < paddleZoneTop) {
            gameState->awaitingInitialStart = false;
            gameState->aimingActive = true;
        }
        updateAimFromWorld(context, worldX, worldY);
    } else if (action == 2U) { // Up
        if (gameState->phase == Phase::Ready && gameState->aimingActive) {
            gameState->aimingActive = false;
            launch(context);
        }
    }
}

void PinballGame::onCommand(EngineContext& context, const Command& command) {
    auto* gameState = state(context);
    if (!gameState) return;

    if (command.type == kGameCommandTheme) {
        if (command.payloadSize >= 64U) {
            gameState->palette.border = readColor(command, 0);
            gameState->palette.borderInk = readColor(command, 4);
            gameState->palette.primaryContainer = readColor(command, 8);
            gameState->palette.onPrimaryContainer = readColor(command, 12);
            gameState->palette.secondaryContainer = readColor(command, 16);
            gameState->palette.onSecondaryContainer = readColor(command, 20);
            gameState->palette.tertiaryContainer = readColor(command, 24);
            gameState->palette.onTertiaryContainer = readColor(command, 28);
            gameState->palette.neutralContainer = readColor(command, 32);
            gameState->palette.onNeutralContainer = readColor(command, 36);
            gameState->palette.errorContainer = readColor(command, 40);
            gameState->palette.errorInk = readColor(command, 44);
            gameState->palette.onErrorContainer = readColor(command, 48);
            gameState->palette.ball = readColor(command, 52);
            gameState->palette.enlargedBall = readColor(command, 56);
            gameState->palette.paddle = readColor(command, 60);
            applyPalette(context);
        }
        return;
    }

    if (command.type == kGameCommandSurfaceTheme) {
        if (command.payloadSize >= 8U) {
            gameState->palette.surface = readColor(command, 0);
            gameState->palette.isDarkTheme = readFloat(command, 4);
            applyPalette(context);
        }
        return;
    }

    if (command.type == kGameCommandViewport) {
        if (command.payloadSize >= 16U) {
            gameState->viewportWidth = std::max(1.0F, readFloat(command, 0));
            gameState->viewportHeight = std::max(1.0F, readFloat(command, 4));
            gameState->safeTopNorm = std::clamp(readFloat(command, 8), 0.0F, 0.35F);
            gameState->safeBottomNorm = std::clamp(readFloat(command, 12), 0.0F, 0.35F);
            if (command.payloadSize >= 20U) {
                gameState->fullBleed = readFloat(command, 16) > 0.5F;
            } else {
                gameState->fullBleed = gameState->viewportHeight >= gameState->viewportWidth;
            }
            updateDynamicBounds(*gameState);
        }
        return;
    }

    if (command.type == kGameCommandViewMode) {
        if (command.payloadSize >= 4U) {
            gameState->viewMode = std::min(readUnsignedInt(command, 0), 2U);
        }
        return;
    }

    if (command.type == kGameCommandMute) {
        if (command.payloadSize >= 4U) {
            gameState->soundMuted = readUnsignedInt(command, 0) != 0U;
            if (gameState->soundMuted) fadeAudio(context);
        }
        return;
    }

    if (command.type == kGameCommandOverlayDim) {
        if (command.payloadSize >= 4U) {
            gameState->targetOverlayDim = std::clamp(readFloat(command, 0), 0.0F, 1.0F);
        }
        return;
    }

    if (command.type == kGameCommandFastForward) {
        if (command.payloadSize >= 4U) {
            gameState->fastForward = readUnsignedInt(command, 0) != 0U;
        }
        return;
    }

    if (command.type == kGameCommandPointerPx) {
        if (command.payloadSize >= 12U) {
            const std::uint32_t action = readUnsignedInt(command, 0);
            const float pxX = readFloat(command, 4);
            const float pxY = readFloat(command, 8);
            const Vec2 world = screenPxToWorld(*gameState, pxX, pxY);
            handleWorldPointer(context, action, world.x, world.y);
        }
        return;
    }

    if (command.type == kGameCommandPaddleNudge) {
        if (command.payloadSize >= 4U && gameState->phase != Phase::Paused &&
            gameState->phase != Phase::GameOver && gameState->phase != Phase::LevelComplete) {
            const float deltaWorldX = readFloat(command, 0);
            const auto* paddleCollider = context.registry().get<BoxCollider>(gameState->paddle);
            const float margin = (paddleCollider ? paddleCollider->halfSize.x : 72.0F) + 10.0F;
            gameState->paddleTargetX = std::clamp(gameState->paddleTargetX + deltaWorldX, margin, kWorldWidth - margin);
        }
        return;
    }

    if (command.type == kGameCommandSelectLevel) {
        if (gameState->phase != Phase::Playing) {
            const auto level = std::clamp(readUnsignedInt(command, 0), 1U, kMaxSelectableLevel);
            buildWorld(context, 0, 3, level, /*awaitingInitialStart=*/true);
        }
        return;
    }

    if (command.type == kGameCommandRevive) {
        if (gameState->phase == Phase::GameOver) {
            gameState->lives = 3U;
            gameState->awaitingInitialStart = false;
            gameState->fastForward = false;
            resetBall(context);
            if (gameState->level <= 3U) {
                launch(context);
            }
        }
        return;
    }

    const auto type = static_cast<CommonCommand>(command.type);
    if (type == CommonCommand::PointerDown || type == CommonCommand::PointerMove || type == CommonCommand::PointerUp) {
        const float nx = readFloat(command, 0);
        const float ny = readFloat(command, sizeof(float));
        const Vec2 world = screenPxToWorld(*gameState, nx * gameState->viewportWidth, ny * gameState->viewportHeight);
        const std::uint32_t action = type == CommonCommand::PointerDown ? 0U : (type == CommonCommand::PointerMove ? 1U : 2U);
        handleWorldPointer(context, action, world.x, world.y);
        return;
    }

    if (type == CommonCommand::Pause) {
        if (gameState->phase == Phase::Playing || (gameState->phase == Phase::Ready && !gameState->awaitingInitialStart)) {
            gameState->phaseBeforePause = gameState->phase;
            gameState->phase = Phase::Paused;
            gameState->aimingActive = false;
            fadeAudio(context);
            for (const Entity entity : context.registry().pool<Ball>().entities()) {
                if (auto* body = context.registry().get<RigidBody>(entity)) body->dynamic = false;
            }
        }
        return;
    }

    if (type == CommonCommand::Resume) {
        if (gameState->phase == Phase::Paused) {
            gameState->phase = gameState->phaseBeforePause;
            if (gameState->phase == Phase::Playing) {
                for (const Entity entity : context.registry().pool<Ball>().entities()) {
                    if (auto* body = context.registry().get<RigidBody>(entity)) body->dynamic = true;
                }
            }
        }
        return;
    }

    if (type == CommonCommand::Reset) {
        buildWorld(context, 0, 3, gameState->level, /*awaitingInitialStart=*/false);
        return;
    }

    if (command.type != kGameCommandLaunch) return;

    if (gameState->phase == Phase::GameOver) {
        const std::uint32_t currentLevel = gameState->level;
        buildWorld(context, 0, 3, currentLevel, /*awaitingInitialStart=*/false);
        gameState = state(context);
        if (currentLevel <= 3U) launch(context);
        return;
    }
    if (gameState->phase == Phase::LevelComplete) {
        const bool finishedFinal = gameState->level >= kMaxSelectableLevel;
        const std::uint32_t nextLevel = finishedFinal ? 1U : (gameState->level + 1U);
        const std::uint32_t carryScore = finishedFinal ? 0U : gameState->score;
        const std::uint32_t carryLives = finishedFinal ? 3U : gameState->lives;
        buildWorld(context, carryScore, carryLives, nextLevel, /*awaitingInitialStart=*/false);
        gameState = state(context);
        if (nextLevel <= 3U) launch(context);
        return;
    }
    if (gameState->phase == Phase::Ready) {
        gameState->awaitingInitialStart = false;
        launch(context);
    }
}

void PinballGame::onDetach(EngineContext& context) {
    fadeAudio(context);
    context.registry().clear();
    context.events().clear();
}

void PinballGame::buildWorld(
    EngineContext& context,
    std::uint32_t score,
    std::uint32_t lives,
    std::uint32_t level,
    bool awaitingInitialStart
) {
    PinballPalette palette;
    bool soundMuted = false;
    bool fullBleed = true;
    std::uint32_t viewMode = 1U;
    float perspectiveAmount = 0.22F;
    float reliefAmount = 0.65F;
    float viewportW = 720.0F;
    float viewportH = 1280.0F;
    float safeTop = 0.10F;
    float safeBottom = 0.12F;
    float visualTime = 0.0F;
    float overlayDim = 0.0F;
    float targetOverlayDim = 0.0F;
    if (const auto* current = state(context)) {
        palette = current->palette;
        soundMuted = current->soundMuted;
        fullBleed = current->fullBleed;
        viewMode = current->viewMode;
        perspectiveAmount = current->perspectiveAmount;
        reliefAmount = current->reliefAmount;
        viewportW = current->viewportWidth;
        viewportH = current->viewportHeight;
        safeTop = current->safeTopNorm;
        safeBottom = current->safeBottomNorm;
        visualTime = current->visualTime;
        overlayDim = current->overlayDim;
        targetOverlayDim = current->targetOverlayDim;
    }

    auto& registry = context.registry();
    registry.clear();
    context.events().clear();

    const Entity stateEntity = registry.create();
    auto& gameState = registry.add<PinballState>(stateEntity);
    gameState.sceneEntity = stateEntity;
    gameState.score = score;
    gameState.lives = lives;
    gameState.level = level;
    gameState.palette = palette;
    gameState.soundMuted = soundMuted;
    gameState.fullBleed = fullBleed;
    gameState.viewMode = viewMode;
    gameState.perspectiveAmount = perspectiveAmount;
    gameState.reliefAmount = reliefAmount;
    gameState.viewportWidth = viewportW;
    gameState.viewportHeight = viewportH;
    gameState.safeTopNorm = safeTop;
    gameState.safeBottomNorm = safeBottom;
    gameState.visualTime = visualTime;
    gameState.overlayDim = overlayDim;
    gameState.targetOverlayDim = targetOverlayDim;
    gameState.awaitingInitialStart = awaitingInitialStart;
    gameState.paddleTargetX = initialPaddleXForLevel(level);
    gameState.aimAngle = initialAimAngleForLevel(level);
    updateDynamicBounds(gameState);
    for (auto& rip : gameState.ripples) rip.ageSeconds = -1.0F;
    registry.add<Camera2D>(stateEntity);
    auto& scene = registry.add<Pinball3DScene>(stateEntity);
    scene.bricks.reserve(1100U);
    scene.balls.reserve(104U);
    scene.trails.reserve(240U);
    scene.particles.reserve(240U);

    // 扩大侧墙纵向覆盖，适配全屏高竖屏底部挡板
    addWallCollider(context, {-4.0F, 760.0F}, {8.0F, 780.0F});
    addWallCollider(context, {724.0F, 760.0F}, {8.0F, 780.0F});
    addWallCollider(context, {360.0F, kPlayfieldTopY - 8.0F}, {368.0F, 8.0F});

    if (level == 1U) {
        buildFirstLevel(context);
    } else if (level == 2U || level == 3U) {
        buildEnclosedLevel(context, level == 3U);
    } else {
        buildAdvancedLevel(context, level);
    }

    // 第 1 关超宽轻松挡板（288，占宽 40%），后续关卡平滑递进
    const float paddleWidth = level == 1U
        ? 288.0F
        : (level == 2U ? 216.0F : (level <= 4U ? 172.0F : 154.0F));
    const Entity paddle = registry.create();
    registry.add<Transform>(paddle).position = {gameState.paddleTargetX, gameState.dynamicPaddleY};
    registry.add<RigidBody>(paddle);
    registry.add<Velocity>(paddle);
    auto& paddleCollider = registry.add<BoxCollider>(paddle);
    paddleCollider.halfSize = {paddleWidth * 0.5F, 11.0F};
    paddleCollider.restitution = 1.0F;
    paddleCollider.layer = 16;
    registry.add<PaddleTag>(paddle);

    const float restOffset = defaultBallRadiusForLevel(level) + 16.0F;
    gameState.paddle = paddle;
    gameState.ball = addBall(context, {gameState.paddleTargetX, gameState.dynamicPaddleY - restOffset}, {});
    applyPalette(context);
}

void PinballGame::launch(EngineContext& context) {
    auto* gameState = state(context);
    if (!gameState || gameState->phase != Phase::Ready) return;
    gameState->phase = Phase::Playing;
    gameState->awaitingInitialStart = false;
    gameState->aimingActive = false;
    gameState->stallSeconds = 0.0F;
    gameState->paddleHitFlash = 0.72F;
    gameState->paddleHitOffset = 0.0F;
    gameState->paddleDipY = 3.2F;

    auto* ball = context.registry().get<Ball>(gameState->ball);
    auto* body = context.registry().get<RigidBody>(gameState->ball);
    auto* velocity = context.registry().get<Velocity>(gameState->ball);
    const auto* ballTransform = context.registry().get<Transform>(gameState->ball);
    if (ball) {
        ball->attached = false;
        ball->flash = 0.9F;
    }
    if (body) body->dynamic = true;
    if (velocity) {
        float angle = gameState->aimAngle;
        if (gameState->level == 1U && std::abs(angle) < 0.01F) {
            angle = gameState->paddleTargetX < kWorldWidth * 0.5F ? 0.06F : -0.06F;
        } else if (gameState->level == 2U && std::abs(angle) < 0.01F) {
            angle = gameState->paddleTargetX < kWorldWidth * 0.5F ? 0.24F : -0.24F;
        }
        const Vec2 dir{std::sin(angle), -std::cos(angle)};
        const float base = gameState->level == 1U
            ? 475.0F
            : (505.0F + std::min(gameState->level - 2U, 8U) * 18.0F);
        const float speed = base * (gameState->fastForward ? 1.75F : 1.0F);
        velocity->value = normalized(dir) * speed;
    }
    const Vec2 origin = ballTransform ? ballTransform->position : Vec2{gameState->paddleTargetX, gameState->dynamicPaddleY - 26.0F};
    addRipple(*gameState, origin, 3.0F);
    pushAudio(context, 329.63F, 0.14F, 0.16F, AudioTimbre::Bell, origin.x, 493.88F);
    pushAudio(context, 1680.0F, 0.05F, 0.045F, AudioTimbre::Tick, origin.x);
    ++gameState->hapticSequence;
    gameState->hapticStrength = 0.28F;
}

}  // namespace onebox::pinball
