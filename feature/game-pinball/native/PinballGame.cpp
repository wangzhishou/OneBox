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
inline constexpr float kDenseOriginY = 172.0F;
inline constexpr float kDensePitch = 22.0F;
inline constexpr Vec2 kDenseBrickSize{19.4F, 19.4F};
inline constexpr Vec2 kDenseBorderVisualSize{20.2F, 20.2F};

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
    auto& render = registry.add<GlowRender>(border);
    render.shape = SdfShape::RoundedBox;
    render.size = size;
    render.color = state(context)->palette.border;
    render.emissive = 0.10F;
}

void addBorderBlock(
    EngineContext& context,
    Vec2 position,
    Vec2 size = {38.0F, 38.0F},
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
    Vec2 size = {38.0F, 38.0F},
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
    const Brick brickData{hitPoints, hitPoints, score, effect, variant};
    registry.add<Brick>(brickEntity) = brickData;
    auto& render = registry.add<GlowRender>(brickEntity);
    render.shape = resolveBrickShape(brickData);
    render.size = size;
    render.color = resolveBrickColor(gameState->palette, brickData);
    render.emissive = (effect == BrickEffect::Split || effect == BrickEffect::Armor) ? 0.16F : 0.11F;
    ++gameState->remainingBricks;
}

Vec2 denseCellCenter(int row, int col) {
    return {
        kDenseOriginX + static_cast<float>(col) * kDensePitch,
        kDenseOriginY + static_cast<float>(row) * kDensePitch,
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

void instantiateDenseGrid(EngineContext& context, const DenseGrid& grid) {
    std::array<std::array<bool, kDenseCols>, kDenseRows> wallColliderAssigned{};

    // 1. Spawn visual border tiles & breakable micro-bricks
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
            }
        }
    }

    // 2. Merge contiguous horizontal wall runs (len >= 2) into smooth seam-free BoxColliders
    constexpr float wallHalfThickness = 9.0F;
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
                const float halfWidth = (right.x - left.x) * 0.5F + wallHalfThickness;
                addWallCollider(context, center, {halfWidth, wallHalfThickness});
            }
            c = endC + 1;
        }
    }

    // 3. Merge remaining unassigned vertical wall runs into smooth vertical BoxColliders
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
            const float halfHeight = (bottom.y - top.y) * 0.5F + wallHalfThickness;
            addWallCollider(context, center, {wallHalfThickness, halfHeight});
            r = endR + 1;
        }
    }
}

void buildFirstLevel(EngineContext& context) {
    for (int row = 0; row < 16; ++row) {
        for (int column = 0; column < 16; ++column) {
            const Vec2 position{30.0F + column * 44.0F, 188.0F + row * 42.0F};
            const BrickEffect effect = row == 5
                ? BrickEffect::Enlarge
                : ((row + column) % 4 != 0 ? BrickEffect::Split : BrickEffect::Normal);
            addBrick(context, position, effect, 1, 100);
        }
    }
}

void buildEnclosedLevel(EngineContext& context, bool narrowEntrance) {
    constexpr std::array<std::array<int, 2>, 15> splitPositions{{
        {{1, 4}}, {{1, 12}}, {{2, 2}}, {{2, 9}}, {{3, 6}}, {{3, 13}},
        {{6, 3}}, {{6, 11}}, {{7, 7}}, {{8, 1}}, {{8, 14}}, {{9, 5}},
        {{12, 4}}, {{12, 5}}, {{12, 11}},
    }};
    constexpr std::array<std::array<int, 2>, 3> extraEnlargePositions{{
        {{2, 7}}, {{7, 4}}, {{9, 10}},
    }};
    for (int row = 0; row < 16; ++row) {
        for (int column = 0; column < 16; ++column) {
            const Vec2 position{30.0F + column * 44.0F, 188.0F + row * 42.0F};
            const bool isBottomBorder = row == 15 && (
                column <= 4 || column >= 11 ||
                (narrowEntrance && column >= 5 && column <= 10 && column != 9 && column != 10)
            );
            if (row == 0 || column == 0 || column == 15 || isBottomBorder) {
                addBorderBlock(context, position);
                continue;
            }
            if (row == 15) continue;
            if (row == 12 && column >= 6 && column <= 9) continue;
            if (row == 13 && column >= 5 && column <= 10) continue;
            if (row == 14 && column >= 4 && column <= 11) continue;

            BrickEffect effect = row == 5 ? BrickEffect::Enlarge : BrickEffect::Normal;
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
            if (isSplit) effect = BrickEffect::Split;
            if (isExtraEnlarge) effect = BrickEffect::Enlarge;
            if (narrowEntrance && row == 11 && (column == 9 || column == 10)) {
                effect = BrickEffect::Split;
            }
            addBrick(context, position, effect, 1, 100);
        }
    }
    if (narrowEntrance) {
        addBorderBlock(context, {417.5F, 818.0F}, {33.0F, 38.0F});
        addBorderBlock(context, {478.5F, 818.0F}, {33.0F, 38.0F});
    }
}

// Level 4: Twin-Lock Antechamber (modeled after Reference Image 3)
// Central narrow bottom gate opens into a sealed flat antechamber whose ceiling is solid wall;
// player must bank angled shots into the upper-left or upper-right Armor Lock plugs to breach the vault.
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

    // Bottom central 2-tile gate
    g[33][15] = DenseCell::Empty;
    g[33][16] = DenseCell::Empty;

    // Sealed dark antechamber (rows 30..32, cols 6..25) with vertical side shoulders (col 5 & col 26)
    fillRect(g, 30, 6, 32, 25, DenseCell::Empty);
    fillRect(g, 29, 5, 32, 5, DenseCell::Wall);
    fillRect(g, 29, 26, 32, 26, DenseCell::Wall);

    // Solid shield ceiling directly blocking straight vertical shots
    fillRect(g, 29, 7, 29, 24, DenseCell::Wall);

    // Mandatory left & right upper corner Lock + Special plugs (homage to Image 3's corner key bricks)
    g[29][6] = DenseCell::Armor;
    g[30][6] = DenseCell::Enlarge;
    g[29][25] = DenseCell::Armor;
    g[30][25] = DenseCell::Split;

    constexpr std::array<std::array<int, 2>, 14> splits{{
        {{26, 6}}, {{26, 7}}, {{26, 24}}, {{26, 25}},
        {{22, 10}}, {{22, 21}}, {{18, 15}}, {{18, 16}},
        {{13, 8}}, {{13, 23}}, {{9, 15}}, {{9, 16}}, {{5, 11}}, {{5, 20}},
    }};
    for (const auto& p : splits) {
        g[static_cast<std::size_t>(p[0])][static_cast<std::size_t>(p[1])] = DenseCell::Split;
    }
    constexpr std::array<std::array<int, 2>, 6> enlarges{{
        {{24, 15}}, {{24, 16}}, {{15, 12}}, {{15, 19}}, {{7, 7}}, {{7, 24}},
    }};
    for (const auto& p : enlarges) {
        g[static_cast<std::size_t>(p[0])][static_cast<std::size_t>(p[1])] = DenseCell::Enlarge;
    }

    instantiateDenseGrid(context, g);
}

// Level 5: 3-Layer Staggered Chicane Labyrinth (modeled after Reference Image 1)
// Four horizontal indestructible wall layers at the bottom with offset 2-tile chicane gaps
// guard a massive 780-brick monolith above.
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

    // 4 horizontal labyrinth walls (rows 27, 29, 31, 33) + 3 horizontal corridors (rows 28, 30, 32)
    for (const int wallRow : {27, 29, 31, 33}) {
        fillRect(g, wallRow, 1, wallRow, kDenseCols - 2, DenseCell::Wall);
    }
    for (const int corridorRow : {28, 30, 32}) {
        fillRect(g, corridorRow, 1, corridorRow, kDenseCols - 2, DenseCell::Empty);
    }

    // Staggered chicane breaches: center-left -> right -> left -> vault throat
    g[33][12] = DenseCell::Empty;
    g[33][13] = DenseCell::Empty;
    g[31][21] = DenseCell::Empty;
    g[31][22] = DenseCell::Empty;
    g[29][8] = DenseCell::Empty;
    g[29][9] = DenseCell::Empty;
    g[27][13] = DenseCell::Empty;
    g[27][14] = DenseCell::Empty;
    g[26][13] = DenseCell::Empty;  // Signature 1-brick entry notch from Image 1

    constexpr std::array<std::array<int, 2>, 14> splits{{
        {{24, 13}}, {{24, 14}}, {{22, 9}}, {{22, 20}},
        {{18, 6}}, {{18, 15}}, {{18, 25}},
        {{13, 11}}, {{13, 20}}, {{8, 8}}, {{8, 16}}, {{8, 23}}, {{4, 14}}, {{4, 17}},
    }};
    for (const auto& p : splits) {
        g[static_cast<std::size_t>(p[0])][static_cast<std::size_t>(p[1])] = DenseCell::Split;
    }
    constexpr std::array<std::array<int, 2>, 6> enlarges{{
        {{20, 13}}, {{15, 8}}, {{15, 23}}, {{10, 15}}, {{5, 10}}, {{5, 21}},
    }};
    for (const auto& p : enlarges) {
        g[static_cast<std::size_t>(p[0])][static_cast<std::size_t>(p[1])] = DenseCell::Enlarge;
    }

    instantiateDenseGrid(context, g);
}

// Level 6: Trident Decoy Vault "Ψ / 山" (modeled after Reference Image 2)
// Concentric diamond brick sea split by a giant Ψ corridor: left & right forks are sealed dead-end decoys;
// ONLY the very top tip of the central vertical needle opens into the brick crown!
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

    // Bottom entrance into central vertical spine
    g[33][15] = DenseCell::Empty;
    g[33][16] = DenseCell::Empty;
    fillRect(g, 2, 15, 32, 16, DenseCell::Empty);
    fillRect(g, 2, 14, 32, 14, DenseCell::Wall);
    fillRect(g, 2, 17, 32, 17, DenseCell::Wall);

    // Horizontal crossbar tunnel (rows 22..23)
    fillRect(g, 22, 7, 23, 24, DenseCell::Empty);
    fillRect(g, 24, 6, 24, 14, DenseCell::Wall);
    fillRect(g, 24, 17, 24, 25, DenseCell::Wall);
    fillRect(g, 21, 9, 21, 14, DenseCell::Wall);
    fillRect(g, 21, 17, 21, 22, DenseCell::Wall);

    // Left sealed decoy prong
    fillRect(g, 8, 7, 23, 8, DenseCell::Empty);
    fillRect(g, 7, 6, 24, 6, DenseCell::Wall);
    fillRect(g, 7, 9, 21, 9, DenseCell::Wall);
    fillRect(g, 7, 6, 7, 9, DenseCell::Wall);

    // Right sealed decoy prong
    fillRect(g, 8, 23, 23, 24, DenseCell::Empty);
    fillRect(g, 7, 22, 21, 22, DenseCell::Wall);
    fillRect(g, 7, 25, 24, 25, DenseCell::Wall);
    fillRect(g, 7, 22, 7, 25, DenseCell::Wall);

    // Crown jackpot Split bricks right above the needle breach + quadrant boosters
    constexpr std::array<std::array<int, 2>, 16> splits{{
        {{1, 15}}, {{1, 16}}, {{3, 12}}, {{3, 19}},
        {{5, 4}}, {{5, 27}}, {{12, 11}}, {{12, 20}},
        {{16, 3}}, {{16, 28}}, {{18, 11}}, {{18, 20}},
        {{27, 8}}, {{27, 23}}, {{30, 4}}, {{30, 27}},
    }};
    for (const auto& p : splits) {
        g[static_cast<std::size_t>(p[0])][static_cast<std::size_t>(p[1])] = DenseCell::Split;
    }
    constexpr std::array<std::array<int, 2>, 8> enlarges{{
        {{2, 10}}, {{2, 21}}, {{10, 3}}, {{10, 28}},
        {{15, 12}}, {{15, 19}}, {{28, 11}}, {{28, 20}},
    }};
    for (const auto& p : enlarges) {
        g[static_cast<std::size_t>(p[0])][static_cast<std::size_t>(p[1])] = DenseCell::Enlarge;
    }

    instantiateDenseGrid(context, g);
}

// Level 7: Circular Core Fortress "NOT SO FAST" (modeled after Reference Image 4)
// Smooth 68-segment circular ring wall with a narrow 6-o'clock bottom gate + vertical gateposts,
// enclosing a dense ~520-brick circular dome with curved lower rebound cavity.
void buildLevel7CircularFortress(EngineContext& context) {
    // Sleek top ceiling border bar so outer deflections have a visible roof
    for (int c = 0; c < kDenseCols; ++c) {
        addBorderVisual(context, {kDenseOriginX + c * kDensePitch, kDenseOriginY}, kDenseBorderVisualSize);
    }
    addWallCollider(context, {360.0F, kDenseOriginY}, {356.0F, 9.5F});

    constexpr Vec2 ringCenter{360.0F, 534.0F};
    constexpr float ringRadius = 312.0F;
    constexpr int segmentCount = 68;
    constexpr float twoPi = 6.2831853F;
    constexpr float bottomAngle = 1.5707963F;  // 6 o'clock (pi / 2)
    constexpr float gateHalfAngle = 0.088F;    // ~55 world-unit gate opening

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
        addBorderBlock(context, pos, {34.0F, 15.0F}, tangentRotation);
    }

    // Twin vertical gateposts '|  |' at 6 o'clock (exact signature detail from Image 4!)
    const float gateXOffset = std::sin(gateHalfAngle) * ringRadius;
    const float gateY = ringCenter.y + std::cos(gateHalfAngle) * ringRadius + 14.0F;
    addBorderBlock(context, {ringCenter.x - gateXOffset, gateY}, {13.0F, 30.0F});
    addBorderBlock(context, {ringCenter.x + gateXOffset, gateY}, {13.0F, 30.0F});

    // Populate dense circular coral/cyan dome inside upper ~72% of the circle
    constexpr std::array<std::uint8_t, 3> variants{1U, 0U, 2U};
    for (int r = 1; r < kDenseRows - 2; ++r) {
        for (int c = 1; c < kDenseCols - 1; ++c) {
            const Vec2 pos = denseCellCenter(r, c);
            const float dx = pos.x - ringCenter.x;
            const float dy = pos.y - ringCenter.y;
            const float dist = std::sqrt(dx * dx + dy * dy);
            if (dist > ringRadius - 26.0F) continue;

            // Arched cavern ceiling at bottom of dome so left & right wings hug down along the ring like Image 4
            const float wingDrop = 82.0F * std::pow(std::min(1.0F, std::abs(dx) / 285.0F), 1.65F);
            const float domeFloorY = ringCenter.y + 52.0F + wingDrop;
            if (pos.y > domeFloorY) continue;

            BrickEffect effect = BrickEffect::Normal;
            int hp = 1;
            std::uint32_t score = 90;
            const std::uint8_t variant = variants[static_cast<std::size_t>(static_cast<int>(dist / 68.0F) % 3)];

            if (std::abs(dist - 128.0F) < 11.0F) {
                hp = 2;
                score = 160;
            }
            if (
                (r == 19 && (c == 12 || c == 19)) ||
                (r == 16 && (c == 9 || c == 15 || c == 16 || c == 22)) ||
                (r == 12 && (c == 11 || c == 20)) ||
                (r == 9 && (c == 14 || c == 17)) ||
                (r == 6 && (c == 15 || c == 16))
            ) {
                effect = BrickEffect::Split;
                hp = 1;
                score = 150;
            } else if (
                (r == 18 && (c == 15 || c == 16)) ||
                (r == 13 && (c == 7 || c == 24)) ||
                (r == 10 && (c == 15 || c == 16))
            ) {
                effect = BrickEffect::Enlarge;
                hp = 1;
                score = 150;
            } else if (r == 20 && (c == 14 || c == 17)) {
                effect = BrickEffect::Armor;
                hp = 3;
                score = 260;
            }

            addBrick(context, pos, effect, hp, score, kDenseBrickSize, variant);
        }
    }
}

// Level 8: Twin-Citadel Grand Finale (synthesizes Chicane + Twin Antechamber Armor Gates + Inner Sanctum Vault)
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

    // Stage 1: Outer Twin-Gate Chicane (rows 31..33)
    fillRect(g, 33, 0, 33, kDenseCols - 1, DenseCell::Wall);
    g[33][8] = DenseCell::Empty;
    g[33][9] = DenseCell::Empty;
    g[33][22] = DenseCell::Empty;
    g[33][23] = DenseCell::Empty;
    fillRect(g, 32, 1, 32, kDenseCols - 2, DenseCell::Empty);
    fillRect(g, 31, 1, 31, kDenseCols - 2, DenseCell::Wall);
    g[31][15] = DenseCell::Empty;
    g[31][16] = DenseCell::Empty;

    // Stage 2: Sealed Middle Antechamber + Twin 3-HP Armor Lock Gates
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

    // Stage 3: Inner Armored Core Sanctum (rows 7..16, cols 10..21)
    fillRect(g, 7, 10, 7, 21, DenseCell::Wall);
    fillRect(g, 7, 10, 16, 10, DenseCell::Wall);
    fillRect(g, 7, 21, 16, 21, DenseCell::Wall);
    fillRect(g, 16, 12, 16, 19, DenseCell::Wall);
    g[16][11] = DenseCell::Armor;
    g[16][20] = DenseCell::Armor;
    fillRect(g, 8, 11, 15, 20, DenseCell::Hardened);

    constexpr std::array<std::array<int, 2>, 14> splits{{
        {{14, 12}}, {{14, 19}}, {{12, 14}}, {{12, 17}}, {{10, 13}}, {{10, 18}},
        {{25, 8}}, {{25, 23}}, {{21, 5}}, {{21, 26}}, {{15, 4}}, {{15, 27}}, {{3, 11}}, {{3, 20}},
    }};
    for (const auto& p : splits) {
        g[static_cast<std::size_t>(p[0])][static_cast<std::size_t>(p[1])] = DenseCell::Split;
    }
    constexpr std::array<std::array<int, 2>, 6> enlarges{{
        {{13, 15}}, {{13, 16}}, {{24, 15}}, {{24, 16}}, {{9, 5}}, {{9, 26}},
    }};
    for (const auto& p : enlarges) {
        g[static_cast<std::size_t>(p[0])][static_cast<std::size_t>(p[1])] = DenseCell::Enlarge;
    }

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
        // Level 5 Labyrinth entrance is at cols 12..13 -> start paddle right under the entrance!
        return kDenseOriginX + 12.5F * kDensePitch;
    }
    return 360.0F;
}

float initialAimAngleForLevel(std::uint32_t level) {
    if (level >= 4U) {
        const std::uint32_t slot = (level - 4U) % 5U;
        if (slot == 0U) return -0.48F;  // Level 4: pre-aim subtly toward left corner lock as visual hint!
        if (slot == 4U) return -0.30F;  // Level 8: pre-aim toward left outer chicane gate!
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
    context.systems().addPostPhysics(snapshotSystem);
}

void PinballGame::onStart(EngineContext& context) {
    buildWorld(context, 0, 3, 1, /*awaitingInitialStart=*/true);
}

void PinballGame::updateAimFromPointer(EngineContext& context, float normalizedX, float normalizedY) {
    auto* gameState = state(context);
    if (!gameState) return;
    const auto* paddleCollider = context.registry().get<BoxCollider>(gameState->paddle);
    const float margin = (paddleCollider ? paddleCollider->halfSize.x : 72.0F) + 10.0F;
    const float worldX = std::clamp(normalizedX, 0.0F, 1.0F) * kWorldWidth;
    const float worldY = std::clamp(normalizedY, 0.0F, 1.0F) * kWorldHeight;

    if (gameState->phase != Phase::Ready || gameState->awaitingInitialStart) {
        gameState->paddleTargetX = std::clamp(worldX, margin, kWorldWidth - margin);
        return;
    }

    // In live Ready aiming mode:
    // - Dragging in bottom paddle zone slides launch X horizontally while keeping a crisp vertical sight-line;
    // - Dragging in the upper arena aims the trajectory laser directly from the ball toward the finger!
    if (worldY >= kPaddleY - 82.0F) {
        gameState->paddleTargetX = std::clamp(worldX, margin, kWorldWidth - margin);
    } else {
        const auto* ballTransform = context.registry().get<Transform>(gameState->ball);
        const Vec2 origin = ballTransform
            ? ballTransform->position
            : Vec2{gameState->paddleTargetX, kPaddleY - 26.0F};
        const float dx = worldX - origin.x;
        const float dy = std::min(-36.0F, worldY - origin.y);
        float angle = std::clamp(std::atan2(dx, -dy), -1.02F, 1.02F);
        if (std::abs(angle) < 0.032F) angle = 0.0F;
        gameState->aimAngle = angle;
    }
}

void PinballGame::onCommand(EngineContext& context, const Command& command) {
    auto* gameState = state(context);
    if (!gameState) return;
    if (command.type == kGameCommandTheme) {
        gameState->palette.border = readColor(command, 0);
        gameState->palette.normalBrick = readColor(command, 4);
        gameState->palette.splitBrick = readColor(command, 8);
        gameState->palette.enlargeBrick = readColor(command, 12);
        gameState->palette.splitBrickContent = readColor(command, 16);
        gameState->palette.ball = readColor(command, 20);
        applyPalette(context);
        return;
    }
    if (command.type == kGameCommandSelectLevel) {
        if (gameState->phase != Phase::Playing) {
            const auto level = std::clamp(readUnsignedInt(command, 0), 1U, kMaxSelectableLevel);
            buildWorld(context, 0, 3, level, /*awaitingInitialStart=*/true);
        }
        return;
    }

    const auto type = static_cast<CommonCommand>(command.type);
    if (type == CommonCommand::PointerDown) {
        const float nx = readFloat(command, 0);
        const float ny = readFloat(command, sizeof(float));
        if (gameState->phase == Phase::Ready && !gameState->awaitingInitialStart) {
            gameState->aimingActive = true;
        }
        updateAimFromPointer(context, nx, ny);
        return;
    }
    if (type == CommonCommand::PointerMove) {
        const float nx = readFloat(command, 0);
        const float ny = readFloat(command, sizeof(float));
        updateAimFromPointer(context, nx, ny);
        return;
    }
    if (type == CommonCommand::PointerUp) {
        if (gameState->phase == Phase::Ready && !gameState->awaitingInitialStart && gameState->aimingActive) {
            gameState->aimingActive = false;
            launch(context);
        }
        return;
    }
    if (type == CommonCommand::Pause) {
        if (gameState->phase == Phase::Playing || (gameState->phase == Phase::Ready && !gameState->awaitingInitialStart)) {
            gameState->phaseBeforePause = gameState->phase;
            gameState->phase = Phase::Paused;
            gameState->aimingActive = false;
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
        const std::uint32_t nextLevel = gameState->level + 1U;
        buildWorld(context, gameState->score, gameState->lives, nextLevel, /*awaitingInitialStart=*/false);
        gameState = state(context);
        if (nextLevel <= 3U) launch(context);
        return;
    }
    if (gameState->phase == Phase::Ready) {
        if (gameState->awaitingInitialStart) {
            gameState->awaitingInitialStart = false;
            if (gameState->level <= 3U) {
                launch(context);
            }
        } else {
            launch(context);
        }
    }
}

void PinballGame::onDetach(EngineContext& context) {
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
    if (const auto* current = state(context)) palette = current->palette;
    auto& registry = context.registry();
    registry.clear();
    context.events().clear();

    const Entity stateEntity = registry.create();
    auto& gameState = registry.add<PinballState>(stateEntity);
    gameState.score = score;
    gameState.lives = lives;
    gameState.level = level;
    gameState.palette = palette;
    gameState.awaitingInitialStart = awaitingInitialStart;
    gameState.paddleTargetX = initialPaddleXForLevel(level);
    gameState.aimAngle = initialAimAngleForLevel(level);
    registry.add<Camera2D>(stateEntity);

    // Outer world bounds (top boundary sits cleanly below TopAppBar!)
    addWallCollider(context, {-4.0F, 640.0F}, {8.0F, 648.0F});
    addWallCollider(context, {724.0F, 640.0F}, {8.0F, 648.0F});
    addWallCollider(context, {360.0F, kPlayfieldTopY - 8.0F}, {368.0F, 8.0F});

    if (level == 1U) {
        buildFirstLevel(context);
    } else if (level == 2U || level == 3U) {
        buildEnclosedLevel(context, level == 3U);
    } else {
        buildAdvancedLevel(context, level);
    }

    const float paddleWidth = level == 1U
        ? 220.0F
        : (level == 2U ? 180.0F : (level <= 4U ? 144.0F : 132.0F));
    const Entity paddle = registry.create();
    registry.add<Transform>(paddle).position = {gameState.paddleTargetX, kPaddleY};
    registry.add<RigidBody>(paddle);
    registry.add<Velocity>(paddle);
    auto& paddleCollider = registry.add<BoxCollider>(paddle);
    paddleCollider.halfSize = {paddleWidth * 0.5F, 10.0F};
    paddleCollider.restitution = 1.0F;
    paddleCollider.layer = 16;
    registry.add<PaddleTag>(paddle);
    auto& paddleRender = registry.add<GlowRender>(paddle);
    paddleRender.shape = SdfShape::RoundedBox;
    paddleRender.size = {paddleWidth, 20.0F};
    paddleRender.color = gameState.palette.ball;
    paddleRender.emissive = 0.14F;
    paddleRender.sphericalShading = 1.0F;

    for (std::size_t i = 0; i < gameState.aimDots.size(); ++i) {
        const Entity dotEntity = registry.create();
        registry.add<Transform>(dotEntity).position = {gameState.paddleTargetX, kPaddleY - 40.0F};
        auto& dotRender = registry.add<GlowRender>(dotEntity);
        dotRender.shape = SdfShape::Circle;
        dotRender.size = {6.0F, 6.0F};
        dotRender.color = gameState.palette.ball;
        dotRender.color[3] = 0.0F;
        dotRender.emissive = 0.35F;
        gameState.aimDots[i] = dotEntity;
    }

    const float restOffset = defaultBallRadiusForLevel(level) + 16.0F;
    gameState.paddle = paddle;
    gameState.ball = addBall(context, {gameState.paddleTargetX, kPaddleY - restOffset}, {});
    applyPalette(context);
}

void PinballGame::launch(EngineContext& context) {
    auto* gameState = state(context);
    if (!gameState || gameState->phase != Phase::Ready) return;
    gameState->phase = Phase::Playing;
    gameState->awaitingInitialStart = false;
    gameState->aimingActive = false;
    gameState->stallSeconds = 0.0F;
    auto* ball = context.registry().get<Ball>(gameState->ball);
    auto* body = context.registry().get<RigidBody>(gameState->ball);
    auto* velocity = context.registry().get<Velocity>(gameState->ball);
    if (ball) ball->attached = false;
    if (body) body->dynamic = true;
    if (velocity) {
        float angle = gameState->aimAngle;
        if (gameState->level <= 2U && std::abs(angle) < 0.01F) {
            angle = gameState->paddleTargetX < kWorldWidth * 0.5F ? 0.28F : -0.28F;
        }
        const Vec2 dir{std::sin(angle), -std::cos(angle)};
        const float speed = 560.0F + std::min(gameState->level, 10U) * 22.0F;
        velocity->value = normalized(dir) * speed;
    }
    context.audioEvents().push({392.0F, 0.18F, 0.16F});
}

}  // namespace onebox::pinball
