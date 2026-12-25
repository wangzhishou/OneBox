#include "SnakeSystems.hpp"

#include <algorithm>
#include <array>
#include <cmath>

namespace onebox::snake {
namespace {

inline constexpr std::size_t kMaxSnakeParticles = 240;
inline constexpr float kComboDurationSeconds = 4.6F;
inline constexpr float kBonusDurationSeconds = 8.0F;
inline constexpr float kGraceDurationSeconds = 0.115F;
inline constexpr float kEatPulseDurationSeconds = 0.20F;
inline constexpr float kInvincibleDurationSeconds = 2.4F;
inline constexpr float kReviveHoldSeconds = 0.45F;
inline constexpr float kSwipeThreshold = 0.042F;

inline constexpr std::array<float, 6> kPentatonicNotes{
    523.25F, 587.33F, 659.25F, 783.99F, 880.00F, 1046.50F,
};

std::array<float, 4> mixColor(
    const std::array<float, 4>& a,
    const std::array<float, 4>& b,
    float ratio
) {
    const float t = std::clamp(ratio, 0.0F, 1.0F);
    return {
        a[0] + (b[0] - a[0]) * t,
        a[1] + (b[1] - a[1]) * t,
        a[2] + (b[2] - a[2]) * t,
        a[3] + (b[3] - a[3]) * t,
    };
}

float colorLuma(const std::array<float, 4>& color) {
    return color[0] * 0.299F + color[1] * 0.587F + color[2] * 0.114F;
}

float nextRand(std::uint32_t& rng) {
    rng ^= rng << 13U;
    rng ^= rng >> 17U;
    rng ^= rng << 5U;
    return static_cast<float>(rng & 0xFFFFFFU) / static_cast<float>(0x1000000U);
}

int cellIndex(GridCoord coord) {
    return static_cast<int>(coord.y) * kGridCols + static_cast<int>(coord.x);
}

bool isInsideBoard(GridCoord coord) {
    return coord.x >= 0 && coord.x < kGridCols && coord.y >= 0 && coord.y < kGridRows;
}

GridCoord directionDelta(Direction direction) {
    switch (direction) {
        case Direction::Up: return {0, -1};
        case Direction::Right: return {1, 0};
        case Direction::Down: return {0, 1};
        case Direction::Left: return {-1, 0};
    }
    return {0, -1};
}

Vec2 directionUnitVec(Direction direction) {
    const GridCoord d = directionDelta(direction);
    return {static_cast<float>(d.x), static_cast<float>(d.y)};
}

float directionAngle(Direction direction) {
    switch (direction) {
        case Direction::Right: return 0.0F;
        case Direction::Down: return 1.5707963F;
        case Direction::Left: return 3.14159265F;
        case Direction::Up: return -1.5707963F;
    }
    return -1.5707963F;
}

float speedScaleForTier(SnakeSpeed speed) {
    switch (speed) {
        case SnakeSpeed::Slow: return 0.78F;
        case SnakeSpeed::Normal: return 1.00F;
        case SnakeSpeed::Fast: return 1.28F;
    }
    return 1.00F;
}

float stepIntervalForLength(int length, SnakeSpeed speed) {
    const float grown = static_cast<float>(std::max(0, length - kInitialSnakeLength));
    const float baseStepsPerSecond = std::min(11.5F, 5.4F + 6.1F * (1.0F - std::exp(-grown / 42.0F)));
    const float stepsPerSecond = baseStepsPerSecond * speedScaleForTier(speed);
    return 1.0F / stepsPerSecond;
}

void triggerHaptics(SnakeState& gameState, float strength) {
    ++gameState.hapticSequence;
    gameState.hapticStrength = std::clamp(strength, 0.0F, 1.0F);
}

void emitPentatonicVictory(EngineContext& context, const SnakeState& gameState, float pan) {
    emitTone(context, gameState, 523.25F, 0.18F, 0.18F, 0.0F, -pan * 0.4F, AudioTimbre::Bell);
    emitTone(context, gameState, 659.25F, 0.18F, 0.24F, 0.0F, pan * 0.3F, AudioTimbre::Bell);
    emitTone(context, gameState, 1046.50F, 0.20F, 0.34F, 0.0F, pan, AudioTimbre::Bell);
    emitTone(context, gameState, 261.63F, 0.08F, 0.62F, 0.0F, -0.22F, AudioTimbre::Pad);
    emitTone(context, gameState, 392.00F, 0.07F, 0.58F, 0.0F, 0.22F, AudioTimbre::Pad);
}

void spawnParticles(
    EngineContext& context,
    Vec2 origin,
    const std::array<float, 4>& primaryColor,
    const std::array<float, 4>& accentColor,
    int count,
    float speedScale = 1.0F
) {
    auto& registry = context.registry();
    auto& particles = registry.pool<Particle>();
    if (particles.entities().size() >= kMaxSnakeParticles) return;

    const int budget = static_cast<int>(std::min<std::size_t>(
        static_cast<std::size_t>(count),
        kMaxSnakeParticles - particles.entities().size()
    ));
    std::uint32_t rng = static_cast<std::uint32_t>(
        context.elapsedSeconds * 1000000.0F + origin.x * 41.0F + origin.y * 83.0F
    ) | 1U;
    const std::array<float, 4> blended = mixColor(primaryColor, accentColor, 0.45F);
    for (int i = 0; i < budget; ++i) {
        const float angle = nextRand(rng) * 6.2831853F;
        const float speed = (75.0F + nextRand(rng) * 210.0F) * speedScale;
        const float lifetime = 0.24F + nextRand(rng) * 0.26F;
        const float size = (4.8F + nextRand(rng) * 5.6F) * (speedScale > 1.1F ? 1.18F : 1.0F);
        const Entity particle = registry.create();
        registry.add<Transform>(particle).position = origin;
        registry.add<Velocity>(particle).value = {std::cos(angle) * speed, std::sin(angle) * speed};
        auto& glow = registry.add<GlowRender>(particle);
        glow.shape = SdfShape::Circle;
        glow.size = {size, size};
        glow.color = (i % 3 == 0) ? accentColor : blended;
        glow.color[3] = 0.94F;
        glow.accentColor = glow.color;
        glow.emissive = 0.14F;
        glow.sphericalShading = 0.55F;
        particles.add(particle, lifetime, lifetime);
    }
}

void hideEntity(Registry& registry, Entity entity) {
    if (entity == kInvalidEntity) return;
    if (auto* render = registry.get<GlowRender>(entity)) {
        render->size = {0.0F, 0.0F};
        render->color[3] = 0.0F;
    }
}

void placeConnector(
    Registry& registry,
    Entity entity,
    Vec2 a,
    Vec2 b,
    float thickness,
    const std::array<float, 4>& color,
    const std::array<float, 4>& accent
) {
    if (entity == kInvalidEntity) return;
    const Vec2 delta = b - a;
    const float dist = length(delta);
    if (dist < 0.25F || dist > kCellSize * 1.45F) {
        hideEntity(registry, entity);
        return;
    }
    if (auto* transform = registry.get<Transform>(entity)) {
        transform->position = (a + b) * 0.5F;
        transform->rotation = std::atan2(delta.y, delta.x);
    }
    if (auto* render = registry.get<GlowRender>(entity)) {
        render->shape = SdfShape::RoundedBox;
        render->size = {dist + thickness * 0.35F, thickness};
        render->color = color;
        render->accentColor = accent;
        render->emissive = 0.0F;
        render->sphericalShading = 0.0F;
    }
}

std::array<float, 4> segmentColor(const SnakePalette& palette, float ratio, float alpha) {
    // 蛇头高辨识强调色 -> 中段自然过渡到辅助强调色 -> 尾部柔和主容器色
    std::array<float, 4> color;
    if (ratio < 0.55F) {
        color = mixColor(palette.primaryAccent, palette.secondaryAccent, ratio / 0.55F * 0.65F);
    } else {
        const std::array<float, 4> mid = mixColor(palette.primaryAccent, palette.secondaryAccent, 0.65F);
        color = mixColor(mid, palette.primaryContainer, (ratio - 0.55F) / 0.45F * 0.58F);
    }
    color[3] = alpha;
    return color;
}

float segmentDiameter(float ratio) {
    // 蛇身从头后方 30.8 优雅收窄至蛇尾 21.0
    const float eased = ratio * ratio * 0.35F + ratio * 0.65F;
    return 30.8F - eased * 9.8F;
}

GridCoord computeNextHead(const SnakeState& gameState, Direction dir, bool& outHitWall) {
    const GridCoord delta = directionDelta(dir);
    GridCoord next{
        static_cast<std::int16_t>(gameState.segments[0].x + delta.x),
        static_cast<std::int16_t>(gameState.segments[0].y + delta.y),
    };
    outHitWall = false;
    if (gameState.mode == SnakeMode::Wrap) {
        if (next.x < 0) next.x = kGridCols - 1;
        else if (next.x >= kGridCols) next.x = 0;
        if (next.y < 0) next.y = kGridRows - 1;
        else if (next.y >= kGridRows) next.y = 0;
    } else if (!isInsideBoard(next)) {
        outHitWall = true;
    }
    return next;
}

bool wouldCollideSelf(const SnakeState& gameState, GridCoord candidate, bool willGrow) {
    if (!isInsideBoard(candidate)) return true;
    if (gameState.occupancy[static_cast<std::size_t>(cellIndex(candidate))] == 0U) return false;
    // 若本步不增长，当前最后一节蛇尾将在本步同步移走，踩到尾格是合法走位
    if (!willGrow && gameState.length > 1 && candidate == gameState.segments[static_cast<std::size_t>(gameState.length - 1)]) {
        return false;
    }
    return true;
}

bool isDirectionSafe(const SnakeState& gameState, Direction dir) {
    if (isOppositeDirection(dir, gameState.direction)) return false;
    bool hitWall = false;
    const GridCoord candidate = computeNextHead(gameState, dir, hitWall);
    if (hitWall) return false;
    const bool willGrow = (candidate == gameState.food) ||
        (gameState.bonusActive && candidate == gameState.bonusFood);
    return !wouldCollideSelf(gameState, candidate, willGrow);
}

Direction peekNextDirection(const SnakeState& gameState) {
    return gameState.inputQueueSize > 0 ? gameState.inputQueue[0] : gameState.direction;
}

Direction popNextDirection(SnakeState& gameState) {
    if (gameState.inputQueueSize <= 0) return gameState.direction;
    const Direction next = gameState.inputQueue[0];
    if (gameState.inputQueueSize == 2) {
        gameState.inputQueue[0] = gameState.inputQueue[1];
    }
    --gameState.inputQueueSize;
    return next;
}

bool snapshotEquals(const StateSnapshot& a, const StateSnapshot& b) {
    if (a.eventSequence != b.eventSequence) return false;
    if (a.integers != b.integers) return false;
    if (std::abs(a.floats[0] - b.floats[0]) > 0.012F) return false;
    if (std::ceil(a.floats[1]) != std::ceil(b.floats[1])) return false;
    if ((a.floats[1] > 0.0F) != (b.floats[1] > 0.0F)) return false;
    if (std::ceil(a.floats[2]) != std::ceil(b.floats[2])) return false;
    if ((a.floats[2] > 0.0F) != (b.floats[2] > 0.0F)) return false;
    if (static_cast<int>(a.floats[3]) != static_cast<int>(b.floats[3])) return false;
    return true;
}

void triggerGameOver(EngineContext& context, SnakeState& gameState) {
    gameState.phase = SnakePhase::GameOver;
    gameState.inGraceWindow = false;
    gameState.graceTimer = 0.0F;
    gameState.cameraTrauma = 0.62F;
    triggerHaptics(gameState, 1.0F);
    const float pan = headStereoPan(gameState);
    emitTone(context, gameState, 190.0F, 0.34F, 0.26F, 68.0F, pan, AudioTimbre::Impact);
    spawnParticles(
        context,
        gridToWorld(gameState.segments[0]),
        gameState.palette.errorContainer,
        gameState.palette.errorInk,
        18,
        1.15F
    );
}

void advanceOneGridStep(EngineContext& context, SnakeState& gameState) {
    const Direction plannedDir = peekNextDirection(gameState);
    bool hitWall = false;
    const GridCoord candidate = computeNextHead(gameState, plannedDir, hitWall);
    const bool eatsFood = !hitWall && candidate == gameState.food;
    const bool eatsBonus = !hitWall && gameState.bonusActive && candidate == gameState.bonusFood;
    const bool willGrow = eatsFood || eatsBonus;
    const bool hitSelf = !hitWall && wouldCollideSelf(gameState, candidate, willGrow);

    if (hitWall || hitSelf) {
        if (gameState.invincibleTimer > 0.0F) {
            // 无敌保护期内无论撞墙还是撞身，统一自动寻找安全方向转向；仅当四面全堵时原地保护悬停
            for (const Direction fallback : {Direction::Up, Direction::Right, Direction::Down, Direction::Left}) {
                if (isDirectionSafe(gameState, fallback)) {
                    gameState.inputQueueSize = 0;
                    gameState.direction = fallback;
                    gameState.stepAccumulator = 0.0F;
                    return;
                }
            }
            gameState.stepAccumulator = 0.0F;
            return;
        }

        // 进入死亡宽限窗口（Coyote Time），给予 115ms 侧向挽救机会
        if (!gameState.inGraceWindow) {
            gameState.inGraceWindow = true;
            gameState.graceTimer = kGraceDurationSeconds;
            gameState.cameraTrauma = std::max(gameState.cameraTrauma, 0.14F);
            triggerHaptics(gameState, 0.32F);
            return;
        }
        return;
    }

    // 合法推进：消费方向队列并更新蛇身
    gameState.inGraceWindow = false;
    gameState.graceTimer = 0.0F;
    gameState.prevDirection = gameState.direction;
    gameState.direction = popNextDirection(gameState);
    gameState.prevLength = gameState.length;
    for (int i = 0; i < gameState.length; ++i) {
        gameState.prevSegments[static_cast<std::size_t>(i)] = gameState.segments[static_cast<std::size_t>(i)];
    }

    const int nextLength = willGrow ? std::min(gameState.length + 1, kMaxCells) : gameState.length;
    for (int i = nextLength - 1; i >= 1; --i) {
        gameState.segments[static_cast<std::size_t>(i)] = gameState.segments[static_cast<std::size_t>(i - 1)];
    }
    gameState.segments[0] = candidate;
    gameState.length = nextLength;
    gameState.grewLastStep = willGrow;
    rebuildOccupancy(gameState);

    if (eatsFood) {
        ++gameState.foodsEaten;
        ++gameState.foodsSinceBonus;
        if (gameState.comboTimer > 0.0F) {
            gameState.combo = std::min<std::uint32_t>(gameState.combo + 1U, 5U);
        } else {
            gameState.combo = 1U;
        }
        gameState.comboTimer = kComboDurationSeconds;
        gameState.score += 10U * gameState.combo;
        gameState.eatPulseTimer = kEatPulseDurationSeconds;
        gameState.cameraTrauma = std::max(gameState.cameraTrauma, 0.08F + gameState.combo * 0.02F);

        const float pan = headStereoPan(gameState);
        const float note = kPentatonicNotes[static_cast<std::size_t>((gameState.foodsEaten - 1U) % kPentatonicNotes.size())];
        emitTone(context, gameState, note, 0.20F, 0.14F, 0.0F, pan, AudioTimbre::Bell);
        triggerHaptics(gameState, 0.36F + gameState.combo * 0.07F);
        spawnParticles(
            context,
            gridToWorld(candidate),
            gameState.palette.tertiaryAccent,
            gameState.palette.tertiaryContainer,
            12 + static_cast<int>(gameState.combo) * 2,
            1.0F
        );

        if (gameState.length >= kMaxCells || !spawnFood(gameState)) {
            gameState.phase = SnakePhase::Victory;
            emitPentatonicVictory(context, gameState, pan);
            triggerHaptics(gameState, 0.90F);
            return;
        }

        if (!gameState.bonusActive && gameState.foodsSinceBonus >= 5) {
            gameState.foodsSinceBonus = 0;
            spawnBonusFood(gameState);
        }
    } else if (eatsBonus) {
        gameState.bonusActive = false;
        gameState.bonusTimer = 0.0F;
        ++gameState.foodsEaten;
        gameState.combo = std::min<std::uint32_t>(gameState.combo + 1U, 5U);
        gameState.comboTimer = kComboDurationSeconds;
        gameState.score += 30U * gameState.combo;
        gameState.eatPulseTimer = kEatPulseDurationSeconds * 1.25F;
        gameState.cameraTrauma = std::max(gameState.cameraTrauma, 0.20F);

        const float pan = headStereoPan(gameState);
        emitTone(context, gameState, 392.0F, 0.26F, 0.18F, 0.0F, pan, AudioTimbre::Bass);
        emitTone(context, gameState, 1174.66F, 0.22F, 0.22F, 0.0F, pan, AudioTimbre::Bell);
        triggerHaptics(gameState, 0.72F);
        spawnParticles(
            context,
            gridToWorld(candidate),
            gameState.palette.secondaryAccent,
            gameState.palette.primaryAccent,
            22,
            1.28F
        );
        if (gameState.length >= kMaxCells) {
            gameState.phase = SnakePhase::Victory;
            emitPentatonicVictory(context, gameState, pan);
        }
    }
}

}  // namespace

float headStereoPan(const SnakeState& gameState) {
    return std::clamp(
        (gridToWorld(gameState.segments[0]).x - kBoardCenterX) / (kBoardWidth * 0.5F),
        -0.85F,
        0.85F
    );
}

void emitTone(
    EngineContext& context,
    const SnakeState& gameState,
    float freq,
    float amp,
    float duration,
    float endFreq,
    float pan,
    AudioTimbre timbre
) {
    if (gameState.soundMuted) return;
    context.audioEvents().push(AudioEvent{freq, amp, duration, endFreq, pan, timbre});
}

void fadeSnakeAudio(EngineContext& context) {
    context.audioEvents().push({0.0F, 0.0F, 0.0F});
}

SnakeState* state(EngineContext& context) {
    auto& states = context.registry().pool<SnakeState>();
    return states.empty() ? nullptr : &states.front();
}

const SnakeState* state(const EngineContext& context) {
    const auto& states = context.registry().pool<SnakeState>();
    return states.empty() ? nullptr : &states.front();
}

Vec2 gridToWorld(GridCoord coord) {
    return {
        kBoardLeft + (static_cast<float>(coord.x) + 0.5F) * kCellSize,
        kBoardTop + (static_cast<float>(coord.y) + 0.5F) * kCellSize,
    };
}

bool isOppositeDirection(Direction a, Direction b) {
    return (a == Direction::Up && b == Direction::Down) ||
        (a == Direction::Down && b == Direction::Up) ||
        (a == Direction::Left && b == Direction::Right) ||
        (a == Direction::Right && b == Direction::Left);
}

bool enqueueDirection(SnakeState& gameState, Direction direction) {
    // 处于就绪态但已关闭开屏弹窗时，滑动任意非反向方向即可立刻开跑
    if (gameState.phase == SnakePhase::Ready && !gameState.awaitingInitialStart) {
        if (!isOppositeDirection(direction, gameState.direction)) {
            gameState.direction = direction;
            gameState.prevDirection = direction;
            gameState.inputQueueSize = 0;
            gameState.phase = SnakePhase::Playing;
            gameState.stepAccumulator = stepIntervalForLength(gameState.length, gameState.speed) * 0.45F;
            return true;
        }
        return false;
    }
    if (gameState.phase != SnakePhase::Playing) return false;

    const Direction tailRef = gameState.inputQueueSize > 0
        ? gameState.inputQueue[static_cast<std::size_t>(gameState.inputQueueSize - 1)]
        : gameState.direction;

    if (direction == tailRef || isOppositeDirection(direction, tailRef)) {
        return false;
    }
    if (gameState.inputQueueSize < 2) {
        gameState.inputQueue[static_cast<std::size_t>(gameState.inputQueueSize++)] = direction;
    } else {
        // 队列满时更新第 2 步以响应最新意图（确保不与第 1 步反向）
        if (!isOppositeDirection(direction, gameState.inputQueue[0]) && direction != gameState.inputQueue[0]) {
            gameState.inputQueue[1] = direction;
        } else {
            return false;
        }
    }

    // 若正处于复活短暂停顿期，玩家一旦滑出合法方向立即恢复移动
    if (gameState.reviveHoldTimer > 0.0F) {
        gameState.reviveHoldTimer = 0.0F;
    }

    // 若正处于死亡宽限期且新方向安全，立刻解除危险并推进
    if (gameState.inGraceWindow && isDirectionSafe(gameState, gameState.inputQueue[0])) {
        gameState.inGraceWindow = false;
        gameState.graceTimer = 0.0F;
    }
    return true;
}

void handlePointerDown(EngineContext& context, float normalizedX, float normalizedY) {
    auto* gameState = state(context);
    if (!gameState) return;
    gameState->pointerActive = true;
    gameState->pointerAnchor = {normalizedX, normalizedY};
}

void handlePointerMove(EngineContext& context, float normalizedX, float normalizedY) {
    auto* gameState = state(context);
    if (!gameState) return;
    if (!gameState->pointerActive) {
        gameState->pointerActive = true;
        gameState->pointerAnchor = {normalizedX, normalizedY};
        return;
    }
    // 使用 View 宽高比校正横向位移，使横滑与竖滑物理手感完全一致
    const float aspect = std::clamp(gameState->viewAspect, 0.35F, 2.5F);
    const float dx = (normalizedX - gameState->pointerAnchor.x) * aspect;
    const float dy = normalizedY - gameState->pointerAnchor.y;
    const float distSq = dx * dx + dy * dy;
    const float threshold = kSwipeThreshold * std::min(aspect, 1.0F);
    if (distSq < threshold * threshold) return;

    const Direction swipeDir = std::abs(dx) >= std::abs(dy)
        ? (dx > 0.0F ? Direction::Right : Direction::Left)
        : (dy > 0.0F ? Direction::Down : Direction::Up);

    gameState->pointerAnchor = {normalizedX, normalizedY};
    if (enqueueDirection(*gameState, swipeDir)) {
        triggerHaptics(*gameState, 0.14F);
        emitTone(context, *gameState, 780.0F, 0.08F, 0.028F, 620.0F, headStereoPan(*gameState), AudioTimbre::Tick);
    }
}

void handlePointerUp(EngineContext& context) {
    if (auto* gameState = state(context)) {
        gameState->pointerActive = false;
    }
}

void rebuildOccupancy(SnakeState& gameState) {
    gameState.occupancy.fill(0U);
    for (int i = 0; i < gameState.length; ++i) {
        const GridCoord c = gameState.segments[static_cast<std::size_t>(i)];
        if (isInsideBoard(c)) {
            gameState.occupancy[static_cast<std::size_t>(cellIndex(c))] = 1U;
        }
    }
}

bool spawnFood(SnakeState& gameState) {
    std::array<GridCoord, kMaxCells> candidates{};
    int count = 0;
    for (int y = 0; y < kGridRows; ++y) {
        for (int x = 0; x < kGridCols; ++x) {
            const GridCoord c{static_cast<std::int16_t>(x), static_cast<std::int16_t>(y)};
            if (gameState.occupancy[static_cast<std::size_t>(cellIndex(c))] != 0U) continue;
            if (gameState.bonusActive && c == gameState.bonusFood) continue;
            candidates[static_cast<std::size_t>(count++)] = c;
        }
    }
    if (count == 0) return false;
    const int picked = static_cast<int>(nextRand(gameState.randomState) * static_cast<float>(count)) % count;
    gameState.food = candidates[static_cast<std::size_t>(picked)];
    gameState.foodSpawnAnim = 0.0F;
    return true;
}

void spawnBonusFood(SnakeState& gameState) {
    std::array<GridCoord, kMaxCells> candidates{};
    int count = 0;
    for (int y = 0; y < kGridRows; ++y) {
        for (int x = 0; x < kGridCols; ++x) {
            const GridCoord c{static_cast<std::int16_t>(x), static_cast<std::int16_t>(y)};
            if (gameState.occupancy[static_cast<std::size_t>(cellIndex(c))] != 0U) continue;
            if (c == gameState.food) continue;
            const int distFromHead = std::abs(c.x - gameState.segments[0].x) + std::abs(c.y - gameState.segments[0].y);
            if (distFromHead < 4) continue;
            candidates[static_cast<std::size_t>(count++)] = c;
        }
    }
    if (count == 0) return;
    const int picked = static_cast<int>(nextRand(gameState.randomState) * static_cast<float>(count)) % count;
    gameState.bonusFood = candidates[static_cast<std::size_t>(picked)];
    gameState.bonusActive = true;
    gameState.bonusTimer = kBonusDurationSeconds;
    gameState.bonusSpawnAnim = 0.0F;
}

void reviveSnake(EngineContext& context) {
    auto* gameState = state(context);
    if (!gameState || gameState->phase != SnakePhase::GameOver) return;

    gameState->phase = SnakePhase::Playing;
    gameState->inGraceWindow = false;
    gameState->graceTimer = 0.0F;
    gameState->stepAccumulator = 0.0F;
    gameState->inputQueueSize = 0;
    gameState->invincibleTimer = kInvincibleDurationSeconds;
    gameState->reviveHoldTimer = kReviveHoldSeconds;
    gameState->cameraTrauma = 0.0F;

    // 优先寻找一个绝对安全的转向，防止复活瞬间面向死路
    if (!isDirectionSafe(*gameState, gameState->direction)) {
        for (const Direction dir : {Direction::Up, Direction::Right, Direction::Down, Direction::Left}) {
            if (isDirectionSafe(*gameState, dir)) {
                gameState->direction = dir;
                gameState->prevDirection = dir;
                break;
            }
        }
    }

    // 同步 prevSegments 以保证复活原地平稳起步
    gameState->prevLength = gameState->length;
    for (int i = 0; i < gameState->length; ++i) {
        gameState->prevSegments[static_cast<std::size_t>(i)] = gameState->segments[static_cast<std::size_t>(i)];
    }

    const float pan = headStereoPan(*gameState);
    emitTone(context, *gameState, 587.33F, 0.16F, 0.12F, 0.0F, pan, AudioTimbre::Bell);
    emitTone(context, *gameState, 880.00F, 0.18F, 0.20F, 0.0F, pan, AudioTimbre::Bell);
    emitTone(context, *gameState, 293.66F, 0.08F, 0.45F, 0.0F, -pan * 0.5F, AudioTimbre::Pad);
    triggerHaptics(*gameState, 0.65F);
    spawnParticles(
        context,
        gridToWorld(gameState->segments[0]),
        gameState->palette.primaryAccent,
        gameState->palette.primaryContainer,
        16,
        1.1F
    );
}

void applyPalette(EngineContext& context) {
    auto* gameState = state(context);
    if (!gameState) return;
    auto& registry = context.registry();
    const auto& palette = gameState->palette;
    const auto& pool = gameState->pool;
    const bool isWrap = gameState->mode == SnakeMode::Wrap;
    const bool lightTheme = colorLuma(palette.neutralContainer) > 0.5F;

    // 穿墙模式：四周改为对称轻盈虚点 + 四角柔和主题圆点，一眼识别开放边界
    for (std::size_t i = 0; i < pool.borderTiles.size(); ++i) {
        auto* render = registry.get<GlowRender>(pool.borderTiles[i]);
        if (!render) continue;
        const std::uint8_t kind = pool.borderKinds[i];
        if (isWrap) {
            if (kind == 2U) {
                render->shape = SdfShape::Circle;
                render->size = {11.0F, 11.0F};
                render->color = palette.secondaryAccent;
                render->color[3] = 0.80F;
                render->accentColor = palette.onSecondaryContainer;
                render->emissive = 0.10F;
                render->sphericalShading = 0.45F;
            } else {
                // 每 2 步 (top/bottom 或 left/right 成对) 同步显示，确保四边 100% 对称
                const bool showDot = ((i / 2U) % 2U) == 0U;
                render->shape = SdfShape::Circle;
                render->size = showDot ? Vec2{6.8F, 6.8F} : Vec2{0.0F, 0.0F};
                render->color = palette.secondaryAccent;
                render->color[3] = showDot ? 0.46F : 0.0F;
                render->accentColor = palette.tertiaryContainer;
                render->emissive = 0.10F;
                render->sphericalShading = 0.35F;
            }
        } else {
            // 经典模式：紧致实体围栏砖块（卡片纵深微光）
            render->shape = SdfShape::RoundedBox;
            if (kind == 2U) {
                render->size = {13.5F, 13.5F};
            } else if (kind == 0U) {
                render->size = {kCellSize - 4.0F, 11.0F};
            } else {
                render->size = {11.0F, kCellSize - 4.0F};
            }
            render->color = palette.border;
            render->color[3] = lightTheme ? 0.78F : 0.86F;
            render->accentColor = palette.borderInk;
            render->emissive = 0.0F;
            render->sphericalShading = 0.18F;
        }
    }

    const std::array<float, 4> tileA = palette.neutralContainer;
    const std::array<float, 4> tileB = lightTheme
        ? mixColor(palette.neutralContainer, palette.onNeutralContainer, 0.075F)
        : mixColor(palette.neutralContainer, palette.onNeutralContainer, 0.10F);
    for (int r = 0; r < kGridRows; ++r) {
        for (int c = 0; c < kGridCols; ++c) {
            const int idx = r * kGridCols + c;
            auto* render = registry.get<GlowRender>(pool.boardTiles[static_cast<std::size_t>(idx)]);
            if (!render) continue;
            const bool alt = ((r + c) & 1) != 0;
            render->shape = SdfShape::RoundedBox;
            render->size = {kCellSize - 2.6F, kCellSize - 2.6F};
            render->color = alt ? tileB : tileA;
            render->color[3] = lightTheme ? (alt ? 0.42F : 0.26F) : (alt ? 0.52F : 0.36F);
            render->accentColor = {0.0F, 0.0F, 0.0F, 0.0F};
            render->sphericalShading = 0.0F;
        }
    }

    for (auto& camera : registry.pool<Camera2D>().values()) {
        camera.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        camera.toneMappingExposure = 1.05F;
        camera.bloomStrength = lightTheme ? 0.10F : 0.22F;
        camera.additiveBlending = false;
        camera.alignWorldToTop = false;
        camera.fillViewport = false;
    }
    syncRenderEntities(context);
}

void syncRenderEntities(EngineContext& context) {
    auto* gameState = state(context);
    if (!gameState) return;
    auto& registry = context.registry();
    const auto& palette = gameState->palette;
    const auto& pool = gameState->pool;
    const float tNow = context.elapsedSeconds;

    // 0. 穿墙模式传送门光点流光（环绕棋盘边界行进的柔和能量波）
    if (gameState->mode == SnakeMode::Wrap) {
        for (std::size_t i = 0; i < pool.borderTiles.size(); ++i) {
            const Entity ent = pool.borderTiles[i];
            auto* tr = registry.get<Transform>(ent);
            auto* rd = registry.get<GlowRender>(ent);
            if (!tr || !rd || rd->size.x <= 0.0F) continue;
            const float angle = std::atan2(tr->position.y - kBoardCenterY, tr->position.x - kBoardCenterX);
            const float wave = 0.5F + 0.5F * std::sin(tNow * 3.4F - angle * 6.0F);
            const bool corner = pool.borderKinds[i] == 2U;
            rd->color[3] = (corner ? 0.76F : 0.36F) + (corner ? 0.20F : 0.32F) * wave;
            rd->emissive = 0.06F + 0.16F * wave;
        }
    }

    // 1. 普通食物（呼吸光环 + 立体高光球）
    {
        const Vec2 foodPos = gridToWorld(gameState->food);
        const float spawnScale = 0.25F + 0.75F * std::min(1.0F, gameState->foodSpawnAnim)
            + std::sin(std::min(1.0F, gameState->foodSpawnAnim) * 3.14159265F) * 0.16F;
        const float pulse = 1.0F + std::sin(tNow * 4.8F) * 0.06F;
        const float coreSize = 25.5F * spawnScale * pulse;
        const float haloSize = 36.0F * spawnScale * (1.0F + std::sin(tNow * 4.8F - 0.6F) * 0.12F);

        if (auto* tr = registry.get<Transform>(pool.foodHalo)) tr->position = foodPos;
        if (auto* rd = registry.get<GlowRender>(pool.foodHalo)) {
            rd->size = {haloSize, haloSize};
            rd->color = palette.tertiaryContainer;
            rd->color[3] = 0.48F + std::sin(tNow * 4.8F) * 0.14F;
            rd->accentColor = {0.0F, 0.0F, 0.0F, 0.0F};
        }
        if (auto* tr = registry.get<Transform>(pool.foodCore)) tr->position = foodPos;
        if (auto* rd = registry.get<GlowRender>(pool.foodCore)) {
            rd->size = {coreSize, coreSize};
            rd->color = palette.tertiaryAccent;
            rd->color[3] = 1.0F;
            rd->accentColor = palette.onTertiaryContainer;
            rd->emissive = 0.10F;
            rd->sphericalShading = 1.0F;
        }
    }

    // 2. 限时惊喜金果（菱形晶石旋转 + 临近消失快闪）
    if (gameState->bonusActive) {
        const Vec2 bonusPos = gridToWorld(gameState->bonusFood);
        const float spawnScale = 0.25F + 0.75F * std::min(1.0F, gameState->bonusSpawnAnim);
        const float urgentBlink = gameState->bonusTimer < 2.2F
            ? (0.55F + 0.45F * std::sin(tNow * 18.0F))
            : 1.0F;
        const float pulse = 1.0F + std::sin(tNow * 6.2F) * 0.08F;

        if (auto* tr = registry.get<Transform>(pool.bonusHalo)) tr->position = bonusPos;
        if (auto* rd = registry.get<GlowRender>(pool.bonusHalo)) {
            rd->size = {40.0F * spawnScale * pulse, 40.0F * spawnScale * pulse};
            rd->color = palette.secondaryContainer;
            rd->color[3] = 0.55F * urgentBlink;
            rd->accentColor = {0.0F, 0.0F, 0.0F, 0.0F};
        }
        if (auto* tr = registry.get<Transform>(pool.bonusCore)) {
            tr->position = bonusPos;
            tr->rotation = std::sin(tNow * 3.0F) * 0.22F;
        }
        if (auto* rd = registry.get<GlowRender>(pool.bonusCore)) {
            rd->shape = SdfShape::BombBrick;
            rd->size = {28.0F * spawnScale * pulse, 28.0F * spawnScale * pulse};
            rd->color = palette.secondaryAccent;
            rd->color[3] = urgentBlink;
            rd->accentColor = palette.secondaryContainer;
            rd->emissive = 0.12F;
            rd->sphericalShading = 0.0F;
        }
    } else {
        hideEntity(registry, pool.bonusHalo);
        hideEntity(registry, pool.bonusCore);
    }

    // 3. 计算 120fps 亚帧插值比例
    const float interval = stepIntervalForLength(gameState->length, gameState->speed);
    const bool frozenPose = gameState->phase == SnakePhase::Ready ||
        gameState->phase == SnakePhase::GameOver ||
        gameState->phase == SnakePhase::Victory ||
        gameState->inGraceWindow ||
        gameState->reviveHoldTimer > 0.0F;
    const float alpha = frozenPose ? 1.0F : std::clamp(gameState->stepAccumulator / interval, 0.0F, 1.0F);
    const float snakeAlpha = gameState->invincibleTimer > 0.0F
        ? (0.62F + 0.38F * std::sin(tNow * 16.0F))
        : 1.0F;

    // 预计算每个逻辑节的插值位置
    const int len = gameState->length;
    std::array<Vec2, kMaxCells> worldPos{};
    bool headWrapped = false;
    Vec2 headGhostPos{};
    bool tailWrapped = false;
    Vec2 tailGhostPos{};

    for (int i = 0; i < len; ++i) {
        worldPos[static_cast<std::size_t>(i)] = gridToWorld(gameState->segments[static_cast<std::size_t>(i)]);
    }

    // 蛇头插值（从 prevSegments[0] 平滑滑向 segments[0]）
    if (len >= 2 && !frozenPose) {
        const GridCoord currHead = gameState->segments[0];
        const GridCoord prevHead = gameState->prevSegments[0];
        const int gx = std::abs(currHead.x - prevHead.x);
        const int gy = std::abs(currHead.y - prevHead.y);
        if (gx + gy == 1) {
            const Vec2 p0 = gridToWorld(prevHead);
            const Vec2 p1 = gridToWorld(currHead);
            worldPos[0] = p0 + (p1 - p0) * alpha;
        } else if (gx > 1 || gy > 1) {
            // 穿墙跨越：头从对侧边界外滑入 currHead，同时在旧边界滑出 Ghost
            const Vec2 dirVec = directionUnitVec(gameState->direction);
            worldPos[0] = gridToWorld(currHead) - dirVec * (kCellSize * (1.0F - alpha));
            headGhostPos = gridToWorld(prevHead) + dirVec * (kCellSize * alpha);
            headWrapped = true;
        }
    }

    // 蛇尾插值（未增长时，在 prevTail -> currTail 之间平滑收尾；保留 currTail 拐点，杜绝转角拉斜弦）
    bool hasTailTip = false;
    Vec2 tailTipPos{};
    if (len >= 2 && !frozenPose && !gameState->grewLastStep && gameState->prevLength >= len) {
        const GridCoord prevTail = gameState->prevSegments[static_cast<std::size_t>(gameState->prevLength - 1)];
        const GridCoord currTail = gameState->segments[static_cast<std::size_t>(len - 1)];
        const int gx = std::abs(currTail.x - prevTail.x);
        const int gy = std::abs(currTail.y - prevTail.y);
        if (gx + gy == 1) {
            const Vec2 p0 = gridToWorld(prevTail);
            const Vec2 p1 = gridToWorld(currTail);
            tailTipPos = p0 + (p1 - p0) * alpha;
            hasTailTip = true;
        } else if (gx > 1 || gy > 1) {
            // 穿墙收回尾节
            const Vec2 prevTailW = gridToWorld(prevTail);
            Vec2 exitDir{};
            if (prevTail.x == kGridCols - 1 && currTail.x == 0) exitDir = {1.0F, 0.0F};
            else if (prevTail.x == 0 && currTail.x == kGridCols - 1) exitDir = {-1.0F, 0.0F};
            else if (prevTail.y == kGridRows - 1 && currTail.y == 0) exitDir = {0.0F, 1.0F};
            else if (prevTail.y == 0 && currTail.y == kGridRows - 1) exitDir = {0.0F, -1.0F};
            tailGhostPos = prevTailW + exitDir * (kCellSize * alpha);
            tailWrapped = true;
        }
    }

    // 死亡宽限期给蛇头微颤提示
    if (gameState->inGraceWindow) {
        const Vec2 perp = directionUnitVec(gameState->direction);
        const float jitter = std::sin(tNow * 62.0F) * 2.4F;
        worldPos[0].x += -perp.y * jitter;
        worldPos[0].y += perp.x * jitter;
    }

    // 4. 写回蛇身池（严格按 尾 -> 头 顺序写入，确保头部方向节永远覆盖在尾部节上方）
    // 当 hasTailTip 为真时，poolIdx=0 放平滑收尾尖端 + 到 currTail 拐点的直连条，后续依次画 currTail .. seg[1]
    const int tailExtraSlot = hasTailTip ? 1 : 0;
    for (int poolIdx = 0; poolIdx < kMaxCells; ++poolIdx) {
        if (hasTailTip && poolIdx == 0) {
            const float tipDiameter = segmentDiameter(1.0F);
            const std::array<float, 4> tipColor = segmentColor(palette, 1.0F, snakeAlpha);
            const Entity nodeEnt = pool.bodyNodes[0];
            if (auto* tr = registry.get<Transform>(nodeEnt)) {
                tr->position = tailTipPos;
                tr->rotation = 0.0F;
            }
            if (auto* rd = registry.get<GlowRender>(nodeEnt)) {
                rd->shape = SdfShape::Circle;
                rd->size = {tipDiameter, tipDiameter};
                rd->color = tipColor;
                rd->accentColor = palette.onPrimaryContainer;
                rd->emissive = 0.0F;
                rd->sphericalShading = 0.38F;
            }
            const Vec2 cornerPos = worldPos[static_cast<std::size_t>(len - 1)];
            placeConnector(
                registry,
                pool.bodyConnectors[0],
                tailTipPos,
                cornerPos,
                tipDiameter * 0.96F,
                tipColor,
                {0.0F, 0.0F, 0.0F, 0.0F}
            );
            continue;
        }

        const int segIdx = len - 1 - (poolIdx - tailExtraSlot);
        if (segIdx <= 0 || segIdx >= len) {
            hideEntity(registry, pool.bodyNodes[static_cast<std::size_t>(poolIdx)]);
            hideEntity(registry, pool.bodyConnectors[static_cast<std::size_t>(poolIdx)]);
            continue;
        }
        const float ratio = static_cast<float>(segIdx) / static_cast<float>(std::max(1, len - 1));
        const float diameter = segmentDiameter(ratio);
        const std::array<float, 4> nodeColor = segmentColor(palette, ratio, snakeAlpha);

        const Entity nodeEnt = pool.bodyNodes[static_cast<std::size_t>(poolIdx)];
        if (auto* tr = registry.get<Transform>(nodeEnt)) {
            tr->position = worldPos[static_cast<std::size_t>(segIdx)];
            tr->rotation = 0.0F;
        }
        if (auto* rd = registry.get<GlowRender>(nodeEnt)) {
            rd->shape = SdfShape::Circle;
            rd->size = {diameter, diameter};
            rd->color = nodeColor;
            rd->accentColor = palette.onPrimaryContainer;
            rd->emissive = gameState->combo >= 3U ? (segIdx <= 3 ? 0.06F : (segIdx <= 6 ? 0.03F : 0.0F)) : 0.0F;
            rd->sphericalShading = 0.38F;
        }

        // 本节与前一节（segIdx - 1，更靠近头部）的连接条
        const Vec2 from = worldPos[static_cast<std::size_t>(segIdx)];
        const Vec2 to = worldPos[static_cast<std::size_t>(segIdx - 1)];
        const float prevRatio = static_cast<float>(segIdx - 1) / static_cast<float>(std::max(1, len - 1));
        const float connThickness = (diameter + segmentDiameter(prevRatio)) * 0.5F * 0.96F;
        placeConnector(
            registry,
            pool.bodyConnectors[static_cast<std::size_t>(poolIdx)],
            from,
            to,
            connThickness,
            mixColor(nodeColor, segmentColor(palette, prevRatio, snakeAlpha), 0.5F),
            {0.0F, 0.0F, 0.0F, 0.0F}
        );
    }

    // 穿墙 Ghost 补节
    if (tailWrapped) {
        const float d = segmentDiameter(1.0F);
        if (auto* tr = registry.get<Transform>(pool.wrapTailGhost)) tr->position = tailGhostPos;
        if (auto* rd = registry.get<GlowRender>(pool.wrapTailGhost)) {
            rd->size = {d, d};
            rd->color = segmentColor(palette, 1.0F, snakeAlpha * (1.0F - alpha));
            rd->sphericalShading = 0.42F;
        }
    } else {
        hideEntity(registry, pool.wrapTailGhost);
    }
    if (headWrapped) {
        const float d = segmentDiameter(0.08F);
        if (auto* tr = registry.get<Transform>(pool.wrapHeadGhost)) tr->position = headGhostPos;
        if (auto* rd = registry.get<GlowRender>(pool.wrapHeadGhost)) {
            rd->size = {d, d};
            rd->color = segmentColor(palette, 0.08F, snakeAlpha * (1.0F - alpha));
            rd->sphericalShading = 0.55F;
        }
    } else {
        hideEntity(registry, pool.wrapHeadGhost);
    }

    // 5. 蛇头与无敌保护环
    const float pulseFrac = gameState->eatPulseTimer > 0.0F
        ? std::sin((gameState->eatPulseTimer / kEatPulseDurationSeconds) * 3.14159265F)
        : 0.0F;
    const float headScale = 1.0F + pulseFrac * 0.16F;
    const float headSize = 33.4F * headScale;
    const Vec2 headPos = worldPos[0];

    if (gameState->invincibleTimer > 0.0F) {
        const float shieldPulse = 48.0F + std::sin(tNow * 10.0F) * 4.0F;
        if (auto* tr = registry.get<Transform>(pool.headShieldHalo)) tr->position = headPos;
        if (auto* rd = registry.get<GlowRender>(pool.headShieldHalo)) {
            rd->shape = SdfShape::Circle;
            rd->size = {shieldPulse, shieldPulse};
            rd->color = palette.primaryContainer;
            rd->color[3] = 0.42F + std::sin(tNow * 10.0F) * 0.14F;
            rd->accentColor = palette.primaryAccent;
            rd->emissive = 0.0F;
            rd->sphericalShading = 0.0F;
        }
    } else if (gameState->combo >= 3U) {
        const float auraSize = 46.0F + std::sin(tNow * 7.0F) * 3.5F;
        if (auto* tr = registry.get<Transform>(pool.headShieldHalo)) tr->position = headPos;
        if (auto* rd = registry.get<GlowRender>(pool.headShieldHalo)) {
            rd->shape = SdfShape::Circle;
            rd->size = {auraSize, auraSize};
            rd->color = palette.tertiaryContainer;
            rd->color[3] = 0.30F + std::sin(tNow * 7.0F) * 0.08F;
            rd->accentColor = {0.0F, 0.0F, 0.0F, 0.0F};
            rd->emissive = 0.10F;
            rd->sphericalShading = 0.0F;
        }
    } else {
        hideEntity(registry, pool.headShieldHalo);
    }

    if (auto* tr = registry.get<Transform>(pool.headNode)) {
        tr->position = headPos;
        tr->rotation = directionAngle(gameState->direction);
    }
    if (auto* rd = registry.get<GlowRender>(pool.headNode)) {
        rd->shape = SdfShape::Circle;
        rd->size = {headSize, headSize};
        rd->color = palette.primaryAccent;
        rd->color[3] = snakeAlpha;
        rd->accentColor = palette.onPrimaryContainer;
        rd->emissive = 0.06F + pulseFrac * 0.08F + (gameState->combo >= 3U ? 0.06F : 0.0F);
        rd->sphericalShading = 0.85F;
    }

    // 6. 灵动双眸（自动追踪当前最近食物方位）
    const Vec2 fwd = directionUnitVec(gameState->direction);
    const Vec2 right{-fwd.y, fwd.x};
    const Vec2 leftEyePos = headPos + fwd * (4.6F * headScale) - right * (6.8F * headScale);
    const Vec2 rightEyePos = headPos + fwd * (4.6F * headScale) + right * (6.8F * headScale);

    Vec2 lookTarget = gridToWorld(gameState->food);
    if (gameState->bonusActive) {
        const Vec2 bonusPos = gridToWorld(gameState->bonusFood);
        if (length(bonusPos - headPos) < length(lookTarget - headPos)) {
            lookTarget = bonusPos;
        }
    }
    Vec2 lookDir = lookTarget - headPos;
    const float lookLen = length(lookDir);
    if (lookLen > 0.001F) {
        lookDir = lookDir / lookLen;
    } else {
        lookDir = fwd;
    }
    const Vec2 pupilOffset = lookDir * (1.85F * headScale);

    const std::array<float, 4> eyeWhiteColor{0.99F, 0.99F, 1.0F, snakeAlpha};
    const std::array<float, 4> pupilColor = colorLuma(palette.primaryAccent) > 0.65F
        ? std::array<float, 4>{0.08F, 0.10F, 0.14F, snakeAlpha}
        : std::array<float, 4>{0.06F, 0.08F, 0.12F, snakeAlpha};

    const float eyeWhiteSize = 8.4F * headScale;
    const float pupilSize = 4.3F * headScale;

    if (auto* tr = registry.get<Transform>(pool.leftEyeWhite)) tr->position = leftEyePos;
    if (auto* rd = registry.get<GlowRender>(pool.leftEyeWhite)) {
        rd->size = {eyeWhiteSize, eyeWhiteSize};
        rd->color = eyeWhiteColor;
        rd->accentColor = {0.0F, 0.0F, 0.0F, 0.0F};
        rd->sphericalShading = 0.0F;
    }
    if (auto* tr = registry.get<Transform>(pool.rightEyeWhite)) tr->position = rightEyePos;
    if (auto* rd = registry.get<GlowRender>(pool.rightEyeWhite)) {
        rd->size = {eyeWhiteSize, eyeWhiteSize};
        rd->color = eyeWhiteColor;
        rd->accentColor = {0.0F, 0.0F, 0.0F, 0.0F};
        rd->sphericalShading = 0.0F;
    }
    if (auto* tr = registry.get<Transform>(pool.leftPupil)) tr->position = leftEyePos + pupilOffset;
    if (auto* rd = registry.get<GlowRender>(pool.leftPupil)) {
        rd->size = {pupilSize, pupilSize};
        rd->color = pupilColor;
        rd->accentColor = {0.0F, 0.0F, 0.0F, 0.0F};
        rd->sphericalShading = 0.0F;
    }
    if (auto* tr = registry.get<Transform>(pool.rightPupil)) tr->position = rightEyePos + pupilOffset;
    if (auto* rd = registry.get<GlowRender>(pool.rightPupil)) {
        rd->size = {pupilSize, pupilSize};
        rd->color = pupilColor;
        rd->accentColor = {0.0F, 0.0F, 0.0F, 0.0F};
        rd->sphericalShading = 0.0F;
    }
}

void snakeTickSystem(EngineContext& context, float deltaSeconds) {
    auto* gameState = state(context);
    if (!gameState) return;

    gameState->foodSpawnAnim = std::min(1.0F, gameState->foodSpawnAnim + deltaSeconds * 4.5F);
    if (gameState->bonusActive) {
        gameState->bonusSpawnAnim = std::min(1.0F, gameState->bonusSpawnAnim + deltaSeconds * 4.2F);
    }
    if (gameState->eatPulseTimer > 0.0F) {
        gameState->eatPulseTimer = std::max(0.0F, gameState->eatPulseTimer - deltaSeconds);
    }

    if (gameState->phase != SnakePhase::Playing) return;

    gameState->elapsedSeconds += deltaSeconds;

    if (gameState->invincibleTimer > 0.0F) {
        gameState->invincibleTimer = std::max(0.0F, gameState->invincibleTimer - deltaSeconds);
    }
    if (gameState->reviveHoldTimer > 0.0F) {
        gameState->reviveHoldTimer = std::max(0.0F, gameState->reviveHoldTimer - deltaSeconds);
        return;
    }

    if (gameState->comboTimer > 0.0F) {
        gameState->comboTimer = std::max(0.0F, gameState->comboTimer - deltaSeconds);
        if (gameState->comboTimer <= 0.0F) {
            gameState->combo = 1U;
        }
    }

    if (gameState->bonusActive) {
        gameState->bonusTimer -= deltaSeconds;
        if (gameState->bonusTimer <= 0.0F) {
            gameState->bonusActive = false;
            gameState->bonusTimer = 0.0F;
        }
    }

    if (gameState->inGraceWindow) {
        gameState->graceTimer -= deltaSeconds;
        // 宽限期内若玩家已切入安全方向则立刻脱险
        if (isDirectionSafe(*gameState, peekNextDirection(*gameState))) {
            gameState->inGraceWindow = false;
            gameState->graceTimer = 0.0F;
            advanceOneGridStep(context, *gameState);
            return;
        }
        if (gameState->graceTimer <= 0.0F) {
            triggerGameOver(context, *gameState);
        }
        return;
    }

    const float interval = stepIntervalForLength(gameState->length, gameState->speed);
    gameState->stepAccumulator += deltaSeconds;
    while (gameState->stepAccumulator >= interval && gameState->phase == SnakePhase::Playing && !gameState->inGraceWindow) {
        gameState->stepAccumulator -= interval;
        advanceOneGridStep(context, *gameState);
    }
}

void snakeRenderSystem(EngineContext& context, float) {
    syncRenderEntities(context);
}

void snakeCameraSystem(EngineContext& context, float deltaSeconds) {
    auto* gameState = state(context);
    if (!gameState) return;
    gameState->cameraTrauma = std::max(0.0F, gameState->cameraTrauma - deltaSeconds * 2.4F);
    const float shake = gameState->cameraTrauma * gameState->cameraTrauma * 10.0F;
    const Vec2 offset{
        std::sin(context.elapsedSeconds * 55.0F) * shake,
        std::cos(context.elapsedSeconds * 48.0F) * shake,
    };
    for (auto& camera : context.registry().pool<Camera2D>().values()) {
        camera.offset = offset;
        camera.trauma = gameState->cameraTrauma;
    }
}

void snakeSnapshotSystem(EngineContext& context, float) {
    const auto* gameState = state(context);
    if (!gameState) return;

    StateSnapshot snapshot{};
    snapshot.eventSequence = gameState->hapticSequence;
    snapshot.eventStrength = gameState->hapticStrength;
    snapshot.integers[0] = gameState->score;
    snapshot.integers[1] = static_cast<std::uint32_t>(gameState->length);
    snapshot.integers[2] = static_cast<std::uint32_t>(gameState->phase);
    snapshot.integers[3] = static_cast<std::uint32_t>(gameState->mode);
    snapshot.integers[4] = gameState->combo;
    snapshot.integers[5] = gameState->foodsEaten;
    snapshot.integers[6] = gameState->awaitingInitialStart ? 1U : 0U;
    snapshot.integers[7] = gameState->bonusActive ? 1U : 0U;
    snapshot.integers[8] = gameState->invincibleTimer > 0.0F ? 1U : 0U;
    snapshot.integers[9] = static_cast<std::uint32_t>(gameState->speed);
    snapshot.floats[0] = gameState->combo > 1U
        ? std::clamp(gameState->comboTimer / kComboDurationSeconds, 0.0F, 1.0F)
        : 0.0F;
    snapshot.floats[1] = gameState->bonusActive ? std::max(0.0F, gameState->bonusTimer) : 0.0F;
    snapshot.floats[2] = std::max(0.0F, gameState->invincibleTimer);
    snapshot.floats[3] = std::max(0.0F, gameState->elapsedSeconds);

    const StateSnapshot current = context.snapshots().read();
    if (current.sequence == 0U || !snapshotEquals(current, snapshot)) {
        context.snapshots().publish(snapshot);
    }
}

}  // namespace onebox::snake
