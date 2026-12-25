#include "SnakeGame.hpp"

#include <algorithm>
#include <cstring>
#include <memory>
#include <random>

#include "SnakeSystems.hpp"
#include "onebox/core/EngineContext.hpp"

namespace onebox::snake {
namespace {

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

Entity createRenderEntity(
    Registry& registry,
    Vec2 position,
    SdfShape shape,
    Vec2 size = {0.0F, 0.0F}
) {
    const Entity entity = registry.create();
    registry.add<Transform>(entity).position = position;
    auto& render = registry.add<GlowRender>(entity);
    render.shape = shape;
    render.size = size;
    render.color = {0.0F, 0.0F, 0.0F, 0.0F};
    render.accentColor = {0.0F, 0.0F, 0.0F, 0.0F};
    return entity;
}

struct SnakeRegistrar {
    SnakeRegistrar() {
        GameRegistry::registerGame("snake", [] { return std::make_unique<SnakeGame>(); });
    }
};

const SnakeRegistrar registrar;

}  // namespace

void SnakeGame::onAttach(EngineContext& context) {
    context.grid().configure({kWorldWidth, kWorldHeight}, 72.0F);
    context.gravity = {};
    context.systems().addPrePhysics(snakeTickSystem);
    context.systems().addPostPhysics(snakeRenderSystem);
    context.systems().addPostPhysics(snakeCameraSystem);
    context.systems().addPostPhysics(snakeSnapshotSystem);
}

void SnakeGame::onStart(EngineContext& context) {
    buildWorld(context, SnakeMode::Classic, /*awaitingInitialStart=*/true);
}

void SnakeGame::onCommand(EngineContext& context, const Command& command) {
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
            gameState->palette.primaryAccent = readColor(command, 52);
            gameState->palette.secondaryAccent = readColor(command, 56);
            gameState->palette.tertiaryAccent = readColor(command, 60);
            applyPalette(context);
        }
        return;
    }

    if (command.type == kGameCommandSetMode) {
        const std::uint32_t rawMode = readUnsignedInt(command, 0);
        const SnakeMode nextMode = rawMode == 1U ? SnakeMode::Wrap : SnakeMode::Classic;
        if (gameState->phase != SnakePhase::Playing) {
            // 无论从 Ready / Paused / GameOver 切模式，都稳稳留在准备弹窗供确认后再出发
            buildWorld(context, nextMode, /*awaitingInitialStart=*/true);
        }
        return;
    }

    if (command.type == kGameCommandSetSpeed) {
        const std::uint32_t rawSpeed = readUnsignedInt(command, 0);
        const SnakeSpeed nextSpeed = rawSpeed == 0U
            ? SnakeSpeed::Slow
            : (rawSpeed == 2U ? SnakeSpeed::Fast : SnakeSpeed::Normal);
        gameState->speed = nextSpeed;
        gameState->stepAccumulator = 0.0F;
        return;
    }

    if (command.type == kGameCommandDirection) {
        const std::uint32_t rawDir = readUnsignedInt(command, 0);
        if (rawDir <= 3U) {
            const Direction dir = static_cast<Direction>(rawDir);
            if (enqueueDirection(*gameState, dir)) {
                ++gameState->hapticSequence;
                gameState->hapticStrength = 0.14F;
                emitTone(context, *gameState, 780.0F, 0.08F, 0.028F, 620.0F, headStereoPan(*gameState), AudioTimbre::Tick);
            }
        }
        return;
    }

    if (command.type == kGameCommandRevive) {
        reviveSnake(context);
        return;
    }

    if (command.type == kGameCommandConfig) {
        if (command.payloadSize >= 8U) {
            gameState->soundMuted = readUnsignedInt(command, 0) != 0U;
            if (gameState->soundMuted) {
                fadeSnakeAudio(context);
            }
            const float aspect = readFloat(command, 4);
            if (aspect > 0.2F && aspect < 4.0F) {
                gameState->viewAspect = aspect;
            }
        }
        return;
    }

    if (command.type == kGameCommandStart) {
        if (gameState->phase == SnakePhase::Ready) {
            gameState->awaitingInitialStart = false;
            gameState->phase = SnakePhase::Playing;
            emitTone(context, *gameState, 523.25F, 0.14F, 0.14F, 0.0F, headStereoPan(*gameState), AudioTimbre::Bell);
            emitTone(context, *gameState, 261.63F, 0.07F, 0.32F, 0.0F, 0.0F, AudioTimbre::Pad);
        } else if (gameState->phase == SnakePhase::GameOver || gameState->phase == SnakePhase::Victory) {
            const SnakeMode currentMode = gameState->mode;
            buildWorld(context, currentMode, /*awaitingInitialStart=*/false);
            if (auto* fresh = state(context)) {
                fresh->phase = SnakePhase::Playing;
                emitTone(context, *fresh, 523.25F, 0.14F, 0.14F, 0.0F, headStereoPan(*fresh), AudioTimbre::Bell);
            }
        }
        return;
    }

    const auto common = static_cast<CommonCommand>(command.type);
    if (common == CommonCommand::PointerDown) {
        handlePointerDown(context, readFloat(command, 0), readFloat(command, sizeof(float)));
        return;
    }
    if (common == CommonCommand::PointerMove) {
        handlePointerMove(context, readFloat(command, 0), readFloat(command, sizeof(float)));
        return;
    }
    if (common == CommonCommand::PointerUp) {
        handlePointerUp(context);
        return;
    }
    if (common == CommonCommand::Pause) {
        if (gameState->phase == SnakePhase::Playing) {
            gameState->phase = SnakePhase::Paused;
            gameState->pointerActive = false;
        }
        return;
    }
    if (common == CommonCommand::Resume) {
        if (gameState->phase == SnakePhase::Paused) {
            gameState->phase = SnakePhase::Playing;
        }
        return;
    }
    if (common == CommonCommand::Reset) {
        const SnakeMode currentMode = gameState->mode;
        buildWorld(context, currentMode, /*awaitingInitialStart=*/false);
        if (auto* fresh = state(context)) {
            fresh->phase = SnakePhase::Playing;
        }
    }
}

void SnakeGame::onDetach(EngineContext& context) {
    fadeSnakeAudio(context);
    context.registry().clear();
    context.events().clear();
}

void SnakeGame::buildWorld(EngineContext& context, SnakeMode mode, bool awaitingInitialStart) {
    SnakePalette palette{};
    SnakeSpeed speed = SnakeSpeed::Normal;
    bool muted = false;
    float aspect = 9.0F / 16.0F;
    if (const auto* current = state(context)) {
        palette = current->palette;
        speed = current->speed;
        muted = current->soundMuted;
        aspect = current->viewAspect;
    }

    auto& registry = context.registry();
    registry.clear();
    context.events().clear();

    const Entity stateEntity = registry.create();
    auto& gameState = registry.add<SnakeState>(stateEntity);
    gameState.phase = SnakePhase::Ready;
    gameState.mode = mode;
    gameState.speed = speed;
    gameState.awaitingInitialStart = awaitingInitialStart;
    gameState.palette = palette;
    gameState.soundMuted = muted;
    gameState.viewAspect = aspect;

    std::random_device randomDevice;
    gameState.randomState = randomDevice() | 1U;
    registry.add<Camera2D>(stateEntity);

    // 初始蛇身：居中偏下、朝上
    gameState.length = kInitialSnakeLength;
    gameState.prevLength = kInitialSnakeLength;
    gameState.direction = Direction::Up;
    gameState.prevDirection = Direction::Up;
    constexpr int startX = kGridCols / 2;       // 9
    constexpr int startY = kGridRows / 2 + 2;   // 14
    for (int i = 0; i < kInitialSnakeLength; ++i) {
        const GridCoord c{static_cast<std::int16_t>(startX), static_cast<std::int16_t>(startY + i)};
        gameState.segments[static_cast<std::size_t>(i)] = c;
        gameState.prevSegments[static_cast<std::size_t>(i)] = c;
    }
    rebuildOccupancy(gameState);
    spawnFood(gameState);

    // 严格按 Z-Order 从底到顶一次性预分配所有渲染实体，永不 destroy，杜绝 swap-and-pop 错层
    auto& pool = gameState.pool;

    // Layer 1: 棋盘四周分块边框（经典模式实墙 / 穿墙模式轻盈虚点，绝无大矩形圆角切角问题）
    int borderCursor = 0;
    constexpr float borderOffset = 10.5F;
    const auto addBorder = [&](Vec2 pos, std::uint8_t kind) {
        pool.borderKinds[static_cast<std::size_t>(borderCursor)] = kind;
        pool.borderTiles[static_cast<std::size_t>(borderCursor++)] =
            createRenderEntity(registry, pos, SdfShape::RoundedBox);
    };
    for (int c = 0; c < kGridCols; ++c) {
        const float x = kBoardLeft + (static_cast<float>(c) + 0.5F) * kCellSize;
        addBorder({x, kBoardTop - borderOffset}, 0U);
        addBorder({x, kBoardTop + kBoardHeight + borderOffset}, 0U);
    }
    for (int r = 0; r < kGridRows; ++r) {
        const float y = kBoardTop + (static_cast<float>(r) + 0.5F) * kCellSize;
        addBorder({kBoardLeft - borderOffset, y}, 1U);
        addBorder({kBoardLeft + kBoardWidth + borderOffset, y}, 1U);
    }
    addBorder({kBoardLeft - borderOffset, kBoardTop - borderOffset}, 2U);
    addBorder({kBoardLeft + kBoardWidth + borderOffset, kBoardTop - borderOffset}, 2U);
    addBorder({kBoardLeft - borderOffset, kBoardTop + kBoardHeight + borderOffset}, 2U);
    addBorder({kBoardLeft + kBoardWidth + borderOffset, kBoardTop + kBoardHeight + borderOffset}, 2U);

    // Layer 2: 432 格柔和双色微圆角棋盘底格
    for (int r = 0; r < kGridRows; ++r) {
        for (int c = 0; c < kGridCols; ++c) {
            const int idx = r * kGridCols + c;
            pool.boardTiles[static_cast<std::size_t>(idx)] = createRenderEntity(
                registry,
                gridToWorld({static_cast<std::int16_t>(c), static_cast<std::int16_t>(r)}),
                SdfShape::RoundedBox,
                {kCellSize - 2.6F, kCellSize - 2.6F}
            );
        }
    }

    // Layer 4: 食物与惊喜金果
    pool.foodHalo = createRenderEntity(registry, gridToWorld(gameState.food), SdfShape::Circle);
    pool.foodCore = createRenderEntity(registry, gridToWorld(gameState.food), SdfShape::Circle);
    pool.bonusHalo = createRenderEntity(registry, {kBoardCenterX, kBoardCenterY}, SdfShape::Circle);
    pool.bonusCore = createRenderEntity(registry, {kBoardCenterX, kBoardCenterY}, SdfShape::BombBrick);

    // Layer 5: 蛇身池（低索引为尾，高索引为头，connector 与 node 交替铺设实现自然衔接）
    pool.wrapTailGhost = createRenderEntity(registry, {kBoardCenterX, kBoardCenterY}, SdfShape::Circle);
    for (int i = 0; i < kMaxCells; ++i) {
        pool.bodyConnectors[static_cast<std::size_t>(i)] = createRenderEntity(
            registry,
            {kBoardCenterX, kBoardCenterY},
            SdfShape::RoundedBox
        );
        pool.bodyNodes[static_cast<std::size_t>(i)] = createRenderEntity(
            registry,
            {kBoardCenterX, kBoardCenterY},
            SdfShape::Circle
        );
    }
    pool.wrapHeadGhost = createRenderEntity(registry, {kBoardCenterX, kBoardCenterY}, SdfShape::Circle);

    // Layer 6: 蛇头护盾光环、蛇头本体、双眼（永远最顶层）
    pool.headShieldHalo = createRenderEntity(registry, gridToWorld(gameState.segments[0]), SdfShape::Circle);
    pool.headNode = createRenderEntity(registry, gridToWorld(gameState.segments[0]), SdfShape::Circle);
    pool.leftEyeWhite = createRenderEntity(registry, gridToWorld(gameState.segments[0]), SdfShape::Circle);
    pool.rightEyeWhite = createRenderEntity(registry, gridToWorld(gameState.segments[0]), SdfShape::Circle);
    pool.leftPupil = createRenderEntity(registry, gridToWorld(gameState.segments[0]), SdfShape::Circle);
    pool.rightPupil = createRenderEntity(registry, gridToWorld(gameState.segments[0]), SdfShape::Circle);

    applyPalette(context);
}

}  // namespace onebox::snake
