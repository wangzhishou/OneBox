#include "PinballSystems.hpp"
#include "onebox/renderer/PinballProjection.hpp"

#include <algorithm>
#include <array>
#include <cmath>
#include <vector>

namespace onebox::pinball {
namespace {

inline constexpr std::size_t kMaxPinballParticles = 220U;

// 温润中低音区 D 大调五声音阶（D4..A5，保留清脆敲击韵律且绝不在 Pad 扬声器上刺耳）
constexpr std::array<float, 9> kPentatonicScale{
    293.66F, 329.63F, 369.99F, 440.00F, 493.88F, 587.33F, 659.25F, 739.99F, 880.00F,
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

using Tone = std::array<float, 4>;

void prepareTileColors(PinballState& game) {
    const auto& p = game.palette;
    const bool dark = p.isDarkTheme > 0.5F;
    const Tone crystal = mixColor(p.primaryContainer, dark ? p.onPrimaryContainer : Tone{1.0F, 1.0F, 1.0F, 1.0F}, dark ? 0.22F : 0.14F);
    const Tone pearl = mixColor(p.primaryContainer, p.surface, dark ? 0.34F : 0.54F);
    const Tone mist = mixColor(p.secondaryContainer, p.primaryContainer, 0.42F);
    const Tone iris = mixColor(p.tertiaryContainer, p.primaryContainer, dark ? 0.38F : 0.48F);
    const Tone dusk = mixColor(p.primaryContainer, p.onPrimaryContainer, dark ? 0.34F : 0.22F);
    const Tone dawn = mixColor(p.tertiaryContainer, p.errorContainer, 0.36F);

    std::array<Tone, 3> bands{};
    switch (game.level) {
        case 1: bands = {crystal, pearl, iris}; break;
        case 2: bands = {mist, pearl, crystal}; break;
        case 3: bands = {iris, dawn, pearl}; break;
        case 4: bands = {crystal, pearl, mist}; break;
        case 5: bands = {dusk, crystal, pearl}; break;
        case 6: bands = {iris, mist, pearl}; break;
        case 7: bands = {dusk, pearl, crystal}; break;
        default: bands = {dusk, dawn, pearl}; break;
    }
    for (std::size_t i = 0; i < bands.size(); ++i) {
        game.tileColors[i] = {bands[i], p.onPrimaryContainer};
    }
}

BrickVisual resolveBrickVisual(const PinballState& game, const Brick& brick) {
    const auto& p = game.palette;
    const bool dark = p.isDarkTheme > 0.5F;
    switch (brick.effect) {
        case BrickEffect::Split:
            return {mixColor(p.tertiaryContainer, p.onTertiaryContainer, dark ? 0.22F : 0.12F), p.onTertiaryContainer};
        case BrickEffect::Enlarge:
            return {mixColor(p.secondaryContainer, p.onSecondaryContainer, dark ? 0.24F : 0.14F), p.onSecondaryContainer};
        case BrickEffect::Bomb:
            return {mixColor(p.errorContainer, p.errorInk, dark ? 0.24F : 0.12F), p.errorInk};
        case BrickEffect::Armor:
            if (brick.hitPoints >= 3) return {p.errorContainer, p.onErrorContainer};
            if (brick.hitPoints == 2) return {p.tertiaryContainer, p.onTertiaryContainer};
            return {p.primaryContainer, p.onPrimaryContainer};
        case BrickEffect::Normal:
            if (brick.hitPoints > 1) return {p.tertiaryContainer, p.onTertiaryContainer};
            return game.tileColors[brick.variant % game.tileColors.size()];
    }
    return game.tileColors.front();
}

float nextRand(std::uint32_t& state) {
    state ^= state << 13U;
    state ^= state >> 17U;
    state ^= state << 5U;
    return static_cast<float>(state & 0xFFFFFFU) / static_cast<float>(0x1000000U);
}

void spawnGlassParticles(
    PinballState& gameState,
    Vec2 origin,
    const std::array<float, 4>& color,
    const std::array<float, 4>& accentColor,
    int count,
    float speedScale = 1.0F,
    float kindBias = 0.0F
) {
    if (gameState.particles.size() >= kMaxPinballParticles) return;
    const int budget = static_cast<int>(std::min<std::size_t>(
        static_cast<std::size_t>(count),
        kMaxPinballParticles - gameState.particles.size()
    ));
    const bool hasAccent = accentColor[3] > 0.01F;
    const std::array<float, 4> blended = hasAccent ? mixColor(color, accentColor, 0.36F) : color;
    for (int i = 0; i < budget; ++i) {
        const float angle = nextRand(gameState.randomState) * 6.2831853F;
        const float speed = (78.0F + nextRand(gameState.randomState) * 230.0F) * speedScale;
        const float lifetime = 0.24F + nextRand(gameState.randomState) * 0.26F;
        const float size = (3.4F + nextRand(gameState.randomState) * 4.4F) * (speedScale > 1.1F ? 1.22F : 1.0F);
        const auto& col = (hasAccent && (i % 3 == 0)) ? accentColor : blended;
        SimPinballParticle pt{};
        pt.position = origin;
        pt.velocity = {std::cos(angle) * speed, std::sin(angle) * speed - 28.0F};
        pt.size = size;
        pt.rotation = nextRand(gameState.randomState) * 6.2831853F;
        pt.angularVelocity = (nextRand(gameState.randomState) * 2.0F - 1.0F) * 11.0F;
        pt.age = 0.0F;
        pt.lifetime = lifetime;
        pt.r = col[0];
        pt.g = col[1];
        pt.b = col[2];
        pt.kind = (kindBias > 0.5F || (i % 4 == 0)) ? 1.0F : 0.0F;
        gameState.particles.push_back(pt);
    }
}

void updateParticles(PinballState& gameState, float dt) {
    std::size_t write = 0;
    const float drag = std::max(0.0F, 1.0F - 2.6F * dt);
    for (std::size_t i = 0; i < gameState.particles.size(); ++i) {
        auto& pt = gameState.particles[i];
        pt.age += dt;
        if (pt.age >= pt.lifetime) continue;
        pt.velocity.y += (pt.kind > 0.5F ? 60.0F : 220.0F) * dt;
        pt.velocity = pt.velocity * drag;
        pt.position += pt.velocity * dt;
        pt.rotation += pt.angularVelocity * dt;
        gameState.particles[write++] = pt;
    }
    gameState.particles.resize(write);
}

void setBallRadius(Registry& registry, Entity entity, float radius) {
    if (auto* collider = registry.get<CircleCollider>(entity)) {
        collider->radius = radius;
    }
}

Vec2 rotated(const Vec2& value, float angle) {
    const float cosine = std::cos(angle);
    const float sine = std::sin(angle);
    return {value.x * cosine - value.y * sine, value.x * sine + value.y * cosine};
}

float targetSpeedForLevel(std::uint32_t level, bool endgameBoost, bool fastForward) {
    const float base = level <= 1U
        ? 485.0F
        : (510.0F + std::min(level - 2U, 8U) * 18.0F);
    const float endgameMult = endgameBoost ? 1.18F : 1.0F;
    const float ffMult = fastForward ? 1.75F : 1.0F;
    return base * endgameMult * ffMult;
}

void impactHaptic(PinballState& game, float strength) {
    if (game.hapticCooldown > 0.0F && strength <= game.hapticStrength) return;
    ++game.hapticSequence;
    game.hapticStrength = strength;
    game.hapticCooldown = 0.075F;
}

void registerCombo(PinballState& gameState) {
    ++gameState.combo;
    if (gameState.combo > gameState.maxCombo) gameState.maxCombo = gameState.combo;
    gameState.comboSeconds = 2.6F;
}

void setAllBallsDynamic(Registry& registry, bool dynamic) {
    auto& bodies = registry.pool<RigidBody>();
    for (const Entity entity : registry.pool<Ball>().entities()) {
        if (auto* body = bodies.get(entity)) body->dynamic = dynamic;
    }
}

bool snapshotEquals(const StateSnapshot& a, const StateSnapshot& b) {
    if (a.eventSequence != b.eventSequence) return false;
    if (a.integers != b.integers) return false;
    if (std::ceil(a.floats[1]) != std::ceil(b.floats[1])) return false;
    if ((a.floats[1] > 0.0F) != (b.floats[1] > 0.0F)) return false;
    return true;
}

void splitBall(EngineContext& context, Entity source) {
    auto& registry = context.registry();
    auto* gameState = state(context);
    if (!gameState) return;
    const auto* velocity = registry.get<Velocity>(source);
    const auto* transform = registry.get<Transform>(source);
    const auto* ball = registry.get<Ball>(source);
    if (!velocity || !transform || !ball || length(velocity->value) < 0.001F) return;

    auto& balls = registry.pool<Ball>();
    const std::size_t maxBalls = maxBallsForLevel(gameState->level);
    const Vec2 position = transform->position;
    if (balls.entities().size() >= maxBalls) {
        addRipple(*gameState, position, 0.0F);
        return;
    }

    const Vec2 sourceVelocity = velocity->value;
    const float enlargeSeconds = ball->enlargeSeconds;
    constexpr std::array<float, 3> splitAngles{-0.52F, 0.16F, 0.52F};
    for (const float angle : splitAngles) {
        if (balls.entities().size() >= maxBalls) break;
        Vec2 splitVelocity = rotated(sourceVelocity, angle);
        if (std::abs(splitVelocity.y) < 135.0F) {
            splitVelocity.y = splitVelocity.y <= 0.0F ? -165.0F : 165.0F;
        }
        addBall(context, position, splitVelocity, enlargeSeconds);
    }

    addRipple(*gameState, position, 0.0F);
    if (gameState->splitCooldown > 0.0F) return;
    gameState->splitCooldown = 0.14F;
    const float stormScale = 1.0F / std::sqrt(std::max(1.0F, static_cast<float>(balls.entities().size()) * 0.32F));
    pushAudio(context, 440.00F, 0.10F * stormScale, 0.22F, AudioTimbre::Harp, position.x - 24.0F);
    scheduleAudio(*gameState, 0.032F, 587.33F, 0.09F * stormScale, 0.24F, AudioTimbre::Harp, position.x + 24.0F);
}

void detonateBombs(
    EngineContext& context,
    PinballState* gameState,
    Entity sourceBall,
    std::vector<Vec2>& pendingBombs
) {
    auto& registry = context.registry();
    auto& brickPool = registry.pool<Brick>();
    const auto& transformPool = registry.pool<Transform>();
    auto& cameraPool = registry.pool<Camera2D>();

    // 克制爆炸半径（小簇点缀，不瞬间清光全屏，保留敲击解压节奏）
    const float blastRadius = gameState->level >= 4U ? 58.0F : 64.0F;
    const float blastRadiusSq = blastRadius * blastRadius;
    static thread_local std::vector<Entity> affected;
    std::size_t cursor = 0;

    while (cursor < pendingBombs.size()) {
        const Vec2 center = pendingBombs[cursor++];
        spawnGlassParticles(*gameState, center, gameState->palette.errorContainer, gameState->palette.errorInk, 14, 1.32F, 1.0F);
        addRipple(*gameState, center, 1.0F);
        if (gameState->bombAudioCooldown <= 0.0F) {
            gameState->bombAudioCooldown = 0.12F;
            pushAudio(context, 152.0F, 0.19F, 0.26F, AudioTimbre::Impact, center.x, 52.0F);
            scheduleAudio(*gameState, 0.045F, 440.00F, 0.07F, 0.20F, AudioTimbre::Harp, center.x);
        }
        impactHaptic(*gameState, 0.72F);
        for (auto& camera : cameraPool.values()) {
            camera.trauma = std::min(0.80F, camera.trauma + 0.26F);
        }

        affected.clear();
        const Vec2 ext{blastRadius, blastRadius};
        context.grid().forEachNearby(center - ext, center + ext, [&](Entity candidate) {
            const auto* targetBrick = brickPool.get(candidate);
            const auto* targetTransform = transformPool.get(candidate);
            if (!targetBrick || !targetTransform || targetBrick->hitPoints <= 0) return;
            const Vec2 delta = targetTransform->position - center;
            if (dot(delta, delta) <= blastRadiusSq) {
                affected.push_back(candidate);
            }
        });

        for (const Entity candidate : affected) {
            auto* targetBrick = brickPool.get(candidate);
            const auto* targetTransform = transformPool.get(candidate);
            if (!targetBrick || !targetTransform || targetBrick->hitPoints <= 0) continue;

            --targetBrick->hitPoints;
            if (targetBrick->hitPoints > 0) {
                gameState->score += 35U;
                targetBrick->hitFlash = 1.0F;
                continue;
            }

            registerCombo(*gameState);
            const std::uint32_t multiplier = 1U + std::min(gameState->combo / 4U, 5U);
            gameState->score += targetBrick->score * multiplier;
            if (gameState->remainingBricks > 0) --gameState->remainingBricks;

            const BrickVisual visual = resolveBrickVisual(*gameState, *targetBrick);
            spawnGlassParticles(*gameState, targetTransform->position, visual.color, visual.accentColor, 4, 1.05F);
            if (targetBrick->effect == BrickEffect::Split) {
                splitBall(context, sourceBall);
            } else if (targetBrick->effect == BrickEffect::Bomb && pendingBombs.size() < 16U) {
                pendingBombs.push_back(targetTransform->position);
            }
            targetBrick->hitPoints = -1;
        }
    }
}

Entity findObstacleAtPoint(EngineContext& context, PinballState* gameState, Vec2 point, float radius) {
    auto& registry = context.registry();
    const auto& boxes = registry.pool<BoxCollider>();
    const auto& transforms = registry.pool<Transform>();
    const Vec2 extent{radius, radius};
    Entity hitEntity = kInvalidEntity;
    context.grid().forEachNearby(point - extent, point + extent, [&](Entity other) {
        if (hitEntity != kInvalidEntity || other == gameState->paddle) return;
        const auto* box = boxes.get(other);
        const auto* transform = transforms.get(other);
        if (!box || !transform) return;
        if (box->layer != 2U && box->layer != 4U) return;
        const Vec2 diff = point - transform->position;
        const Vec2 local = std::abs(transform->rotation) > 0.0001F
            ? rotated(diff, -transform->rotation)
            : diff;
        const float dx = std::max(0.0F, std::abs(local.x) - box->halfSize.x);
        const float dy = std::max(0.0F, std::abs(local.y) - box->halfSize.y);
        if (dx * dx + dy * dy < radius * radius) {
            hitEntity = other;
        }
    });
    return hitEntity;
}

float brickKindCode(const Brick& brick) {
    switch (brick.effect) {
        case BrickEffect::Split: return 1.0F;
        case BrickEffect::Enlarge: return 2.0F;
        case BrickEffect::Armor: return 3.0F;
        case BrickEffect::Bomb: return 4.0F;
        case BrickEffect::Normal:
        default:
            return brick.maxHitPoints > 1 ? 3.0F : 0.0F;
    }
}

}  // namespace

PinballState* state(EngineContext& context) {
    auto& states = context.registry().pool<PinballState>();
    return states.empty() ? nullptr : &states.front();
}

void updateDynamicBounds(PinballState& gameState) {
    if (gameState.fullBleed) {
        const float fW = std::max(1.0F, gameState.viewportWidth);
        const float availWorldH = gameState.physicsHeightPx * kWorldWidth / fW;
        gameState.dynamicWorldMaxY = std::clamp(kWorldMinY + availWorldH, 1170.0F, 1340.0F);
    } else {
        gameState.dynamicWorldMaxY = kWorldMaxY;
    }
    gameState.dynamicPaddleY = gameState.dynamicWorldMaxY - 46.0F;
}

Vec2 screenPxToWorld(const PinballState& gameState, float pxX, float pxY) {
    const auto proj = PinballProjection::fit(
        gameState.viewportWidth, gameState.viewportHeight, kWorldWidth, kWorldMinY,
        gameState.dynamicWorldMaxY, gameState.fullBleed, gameState.safeTopNorm, gameState.safeBottomNorm
    );
    const float pxPerUnit = std::max(proj.pxPerUnit, 0.001F);
    const float spanY = std::max(1.0F, gameState.dynamicWorldMaxY - kWorldMinY);
    const float persp = std::clamp(gameState.perspectiveAmount, 0.0F, 1.0F);
    const float k = persp * 0.36F;
    const float scaleY = PinballProjection::verticalScale(persp);
    const float baseCenterX = proj.originPxX + kWorldWidth * 0.5F * pxPerUnit;
    const float baseBottomY = proj.originPxY + gameState.dynamicWorldMaxY * pxPerUnit;
    const float hPx = spanY * pxPerUnit;

    const float t = (baseBottomY - pxY) / std::max(hPx * scaleY, 1.0F);
    const float denom = std::max(0.12F, 1.0F - k * t);
    const float q = t / denom;
    const float v = 1.0F - q;
    const float W = std::max(0.35F, 1.0F + k * q);
    return {
        kWorldWidth * 0.5F + (pxX - baseCenterX) * W / pxPerUnit,
        kWorldMinY + v * spanY,
    };
}

void addRipple(PinballState& gameState, Vec2 pos, float kind) {
    auto& slot = gameState.ripples[gameState.rippleCursor % Pinball3DScene::kMaxRipples];
    slot.x = pos.x;
    slot.y = pos.y;
    slot.ageSeconds = 0.0F;
    slot.kind = kind;
    ++gameState.rippleCursor;
}

void pushAudio(
    EngineContext& context,
    float freq,
    float amp,
    float duration,
    AudioTimbre timbre,
    float worldX,
    float endFreq
) {
    const auto* gameState = state(context);
    if (!gameState || gameState->soundMuted) return;
    const float pan = std::clamp((worldX / kWorldWidth) * 2.0F - 1.0F, -0.74F, 0.74F);
    context.audioEvents().push(AudioEvent{freq, amp, duration, endFreq, pan, timbre});
}

void scheduleAudio(
    PinballState& gameState,
    float delaySeconds,
    float freq,
    float amp,
    float duration,
    AudioTimbre timbre,
    float worldX,
    float endFreq
) {
    if (gameState.soundMuted) return;
    const float pan = std::clamp((worldX / kWorldWidth) * 2.0F - 1.0F, -0.74F, 0.74F);
    for (auto& slot : gameState.delayedNotes) {
        if (!slot.active) {
            slot = DelayedAudioNote{delaySeconds, freq, amp, duration, endFreq, pan, timbre, true};
            return;
        }
    }
}

void fadeAudio(EngineContext& context) {
    context.audioEvents().push(AudioEvent{0.0F, 0.0F, 0.0F, 0.0F, 0.0F, AudioTimbre::Classic});
    if (auto* gameState = state(context)) {
        for (auto& slot : gameState->delayedNotes) slot.active = false;
    }
}

Entity addBall(EngineContext& context, Vec2 position, Vec2 velocity, float enlargeSeconds) {
    auto& registry = context.registry();
    const auto* gameState = state(context);
    const std::uint32_t level = gameState ? gameState->level : 1U;
    const bool enlarged = enlargeSeconds > 0.0F;
    const float radius = enlarged
        ? enlargedBallRadiusForLevel(level)
        : defaultBallRadiusForLevel(level);
    const Entity ballEntity = registry.create();
    registry.add<Transform>(ballEntity).position = position;
    auto& body = registry.add<RigidBody>(ballEntity);
    body.dynamic = length(velocity) > 0.001F;
    body.gravityScale = 0.28F;
    registry.add<Velocity>(ballEntity).value = velocity;
    auto& collider = registry.add<CircleCollider>(ballEntity);
    collider.radius = radius;
    collider.restitution = 0.99F;
    collider.layer = 1;
    Ball ballData{};
    ballData.attached = !body.dynamic;
    ballData.enlargeSeconds = enlargeSeconds;
    ballData.flash = body.dynamic ? 0.65F : 0.0F;
    registry.add<Ball>(ballEntity) = ballData;
    return ballEntity;
}

void applyPalette(EngineContext& context) {
    if (auto* game = state(context)) prepareTileColors(*game);
    for (auto& camera : context.registry().pool<Camera2D>().values()) {
        camera.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        camera.toneMappingExposure = 0.0F;
        camera.bloomStrength = 0.0F;
        camera.additiveBlending = false;
        camera.alignWorldToTop = false;
        camera.fillViewport = true;
        camera.directToScreen = true;
    }
}

void resetBall(EngineContext& context) {
    auto* gameState = state(context);
    if (!gameState) return;
    auto& registry = context.registry();
    gameState->phase = Phase::Ready;
    gameState->combo = 0;
    gameState->comboSeconds = 0.0F;
    gameState->stallSeconds = 0.0F;
    gameState->aimingActive = false;
    gameState->fastForward = false;
    gameState->dangerPulse = 0.0F;
    gameState->lastComboMilestone = 0;

    const float ballRadius = defaultBallRadiusForLevel(gameState->level);
    const float restOffset = ballRadius + 16.0F;
    if (!registry.has<Ball>(gameState->ball)) {
        gameState->ball = addBall(context, {360.0F, gameState->dynamicPaddleY - restOffset}, {});
    }
    static thread_local std::vector<Entity> extraBalls;
    extraBalls.clear();
    for (const Entity entity : registry.pool<Ball>().entities()) {
        if (entity != gameState->ball) extraBalls.push_back(entity);
    }
    for (const Entity entity : extraBalls) registry.destroy(entity);

    const auto* paddle = registry.get<Transform>(gameState->paddle);
    const Vec2 restPos{
        paddle ? paddle->position.x : 360.0F,
        paddle ? paddle->position.y - restOffset : (gameState->dynamicPaddleY - restOffset),
    };
    if (auto* transform = registry.get<Transform>(gameState->ball)) {
        transform->position = restPos;
    }
    if (auto* velocity = registry.get<Velocity>(gameState->ball)) velocity->value = {};
    if (auto* body = registry.get<RigidBody>(gameState->ball)) body->dynamic = false;
    if (auto* ball = registry.get<Ball>(gameState->ball)) {
        *ball = {};
    }
    setBallRadius(registry, gameState->ball, ballRadius);
}

void paddleControlSystem(EngineContext& context, float deltaSeconds) {
    auto* gameState = state(context);
    if (!gameState || gameState->phase == Phase::Paused) return;
    auto& registry = context.registry();
    auto* paddle = registry.get<Transform>(gameState->paddle);
    auto* paddleVelocity = registry.get<Velocity>(gameState->paddle);
    const auto* collider = registry.get<BoxCollider>(gameState->paddle);
    if (!paddle) return;

    const float margin = (collider ? collider->halfSize.x : 72.0F) + 10.0F;
    const float previousX = paddle->position.x;
    const float clampedTarget = std::clamp(gameState->paddleTargetX, margin, kWorldWidth - margin);
    const float follow = 1.0F - std::exp(-56.0F * deltaSeconds);
    paddle->position.x += (clampedTarget - paddle->position.x) * follow;
    paddle->position.y += (gameState->dynamicPaddleY - paddle->position.y) * std::min(1.0F, deltaSeconds * 14.0F);
    const float vx = deltaSeconds > 0.0001F ? (paddle->position.x - previousX) / deltaSeconds : 0.0F;
    if (paddleVelocity) {
        paddleVelocity->value = {vx, 0.0F};
    }

    const float targetTilt = std::clamp(vx * 0.000042F, -0.048F, 0.048F);
    gameState->paddleTilt += (targetTilt - gameState->paddleTilt) * std::min(1.0F, deltaSeconds * 18.0F);
    gameState->paddleDipY = std::max(0.0F, gameState->paddleDipY - deltaSeconds * 28.0F);
    gameState->paddleHitFlash = std::max(0.0F, gameState->paddleHitFlash - deltaSeconds * 4.5F);

    const auto* ball = registry.get<Ball>(gameState->ball);
    if (ball && ball->attached) {
        const float restOffset = defaultBallRadiusForLevel(gameState->level) + 16.0F;
        const float hover = std::sin(gameState->visualTime * 3.2F) * 2.2F;
        if (auto* transform = registry.get<Transform>(gameState->ball)) {
            transform->position = {paddle->position.x, paddle->position.y - restOffset + hover};
        }
    }
}

Vec2 launchDirection(const PinballState& game) {
    float angle = game.aimAngle;
    if (std::abs(angle) < 0.01F && game.level <= 2U) {
        const float bias = game.level == 1U ? 0.06F : 0.24F;
        angle = game.paddleTargetX < kWorldWidth * 0.5F ? bias : -bias;
    }
    return {std::sin(angle), -std::cos(angle)};
}

void aimPreviewSystem(EngineContext& context, float) {
    auto* gameState = state(context);
    if (!gameState) return;
    auto& registry = context.registry();
    const bool showAim = gameState->phase == Phase::Ready;
    const float targetAimAlpha = showAim ? (gameState->aimingActive ? 1.0F : 0.62F) : 0.0F;
    gameState->aimActive += (targetAimAlpha - gameState->aimActive) * 0.24F;
    const auto* ballTransform = registry.get<Transform>(gameState->ball);
    if (gameState->aimActive < 0.01F || !ballTransform) {
        gameState->aimSegmentCount = 0U;
        gameState->aimOnPowerUp = 0.0F;
        return;
    }

    Vec2 start = ballTransform->position;
    Vec2 dir = launchDirection(*gameState);
    Vec2 segStart = start;
    Vec2 cursor = start;
    const auto* collider = registry.get<CircleCollider>(gameState->ball);
    const float radius = collider ? collider->radius : defaultBallRadiusForLevel(gameState->level);
    const float stepLength = radius * 0.78F;
    const float minX = 4.0F + radius;
    const float maxX = kWorldWidth - minX;

    std::uint32_t segCount = 0;
    bool bouncedOnce = false;
    Entity hitEntity = kInvalidEntity;
    for (float travel = 0.0F; travel < 1100.0F; travel += stepLength) {
        Vec2 next = cursor + dir * stepLength;
        if (!bouncedOnce && (next.x < minX || next.x > maxX)) {
            const float wallX = next.x < minX ? minX : maxX;
            const float frac = std::abs(next.x - cursor.x) > 0.001F
                ? std::clamp((wallX - cursor.x) / (next.x - cursor.x), 0.0F, 1.0F)
                : 0.0F;
            const Vec2 hitWall = cursor + (next - cursor) * frac;
            if (segCount < Pinball3DScene::kMaxAimSegments) {
                gameState->aimSegments[segCount++] = {segStart.x, segStart.y, hitWall.x, hitWall.y, 0.90F};
            }
            segStart = hitWall;
            cursor = hitWall;
            dir.x = -dir.x;
            bouncedOnce = true;
            continue;
        }
        hitEntity = findObstacleAtPoint(context, gameState, next, radius);
        if (hitEntity != kInvalidEntity) {
            for (int j = 0; j < 4; ++j) {
                const Vec2 mid = (cursor + next) * 0.5F;
                const Entity midHit = findObstacleAtPoint(context, gameState, mid, radius);
                if (midHit != kInvalidEntity) {
                    hitEntity = midHit;
                    next = mid;
                } else {
                    cursor = mid;
                }
            }
            break;
        }
        cursor = next;
    }
    if (segCount < Pinball3DScene::kMaxAimSegments) {
        gameState->aimSegments[segCount++] = {
            segStart.x, segStart.y, cursor.x, cursor.y,
            bouncedOnce ? 0.58F : 0.90F,
        };
    }
    gameState->aimSegmentCount = segCount;
    gameState->aimHitX = cursor.x;
    gameState->aimHitY = cursor.y;
    const auto* hitBrick = hitEntity != kInvalidEntity ? registry.get<Brick>(hitEntity) : nullptr;
    gameState->aimOnPowerUp = (hitBrick && hitBrick->effect != BrickEffect::Normal) ? 1.0F : 0.0F;
}

void paddleBounceSystem(EngineContext& context, float) {
    auto* gameState = state(context);
    auto& queue = context.events().subscribe<PaddleControlTag>();
    if (!gameState) {
        queue.clear();
        return;
    }
    auto& registry = context.registry();
    auto& ballPool = registry.pool<Ball>();
    auto& transformPool = registry.pool<Transform>();
    auto& velocityPool = registry.pool<Velocity>();

    const auto* paddleTransform = transformPool.get(gameState->paddle);
    const auto* paddleCollider = registry.get<BoxCollider>(gameState->paddle);
    const auto* paddleVelocity = velocityPool.get(gameState->paddle);
    const float paddleSpeed = paddleVelocity ? paddleVelocity->value.x : 0.0F;
    const float halfWidth = (paddleCollider && paddleCollider->halfSize.x > 1.0F)
        ? paddleCollider->halfSize.x
        : 72.0F;
    const float horizontalSpin = std::clamp(paddleSpeed * 0.24F, -220.0F, 220.0F);
    const bool endgameBoost = gameState->remainingBricks <= 10U && ballPool.entities().size() <= 3U;
    const float speed = targetSpeedForLevel(gameState->level, endgameBoost, gameState->fastForward);

    CollisionEvent event{};
    while (queue.pop(event)) {
        if (gameState->phase != Phase::Playing || event.entityB != gameState->paddle || event.impulse <= 0.0F) {
            continue;
        }
        auto* ball = ballPool.get(event.entityA);
        if (!ball) continue;
        gameState->stallSeconds = 0.0F;
        const auto* ballTransform = transformPool.get(event.entityA);
        auto* velocity = velocityPool.get(event.entityA);
        if (!ballTransform || !paddleTransform || !velocity) continue;

        const float hitRatio = std::clamp(
            (ballTransform->position.x - paddleTransform->position.x) / halfWidth,
            -1.0F,
            1.0F
        );
        gameState->paddleHitFlash = 1.0F;
        gameState->paddleHitOffset = hitRatio;
        gameState->paddleDipY = 4.2F;
        ball->flash = 0.85F;
        addRipple(*gameState, {ballTransform->position.x, paddleTransform->position.y - 6.0F}, 3.0F);

        if (gameState->paddleCooldown <= 0.0F) {
            const float pitch = 1.0F + std::abs(hitRatio) * 0.14F;
            const float x = ballTransform->position.x;
            pushAudio(context, 148.0F * pitch, 0.14F, 0.12F, AudioTimbre::Bass, x, 185.0F * pitch);
            pushAudio(context, 520.0F * pitch, 0.035F, 0.055F, AudioTimbre::Ceramic, x);
            gameState->paddleCooldown = 0.065F;
        }

        if (event.normal.y <= -0.35F) {
            const float shapedRatio = std::abs(hitRatio) < 0.08F
                ? 0.0F
                : hitRatio * (0.72F + 0.28F * std::abs(hitRatio));
            const float maxDeflectAngle = 1.02F;
            const float steerAngle = shapedRatio * maxDeflectAngle;
            const Vec2 steered{std::sin(steerAngle) * speed, -std::cos(steerAngle) * speed};
            Vec2 blended = steered * 0.72F
                + Vec2{velocity->value.x + horizontalSpin, -std::abs(velocity->value.y)} * 0.28F;
            if (blended.y > -180.0F) blended.y = -180.0F;
            velocity->value = normalized(blended) * speed;
        } else {
            velocity->value.x += horizontalSpin;
        }
    }
}

void ballMotionSystem(EngineContext& context, float deltaSeconds) {
    auto* gameState = state(context);
    if (!gameState || gameState->phase != Phase::Playing) return;
    auto& registry = context.registry();
    auto& ballPool = registry.pool<Ball>();
    const auto& transformPool = registry.pool<Transform>();
    auto& velocityPool = registry.pool<Velocity>();
    auto& circlePool = registry.pool<CircleCollider>();
    const auto& brickPool = registry.pool<Brick>();

    const auto& ballEntities = ballPool.entities();
    const bool endgameAssist = gameState->remainingBricks > 0U
        && gameState->remainingBricks <= 10U
        && ballEntities.size() <= 3U;

    gameState->stallSeconds += deltaSeconds;
    const float stallThreshold = endgameAssist ? 1.8F : 4.8F;
    const bool applyAntiStall = gameState->stallSeconds > stallThreshold;
    if (applyAntiStall) gameState->stallSeconds = 0.6F;

    const float targetSpeed = targetSpeedForLevel(gameState->level, endgameAssist, gameState->fastForward);
    const float defaultRadius = defaultBallRadiusForLevel(gameState->level);
    constexpr float minVerticalSpeed = 122.0F;

    float lowestBallY = 0.0F;
    std::size_t index = 0;
    for (const Entity entity : ballEntities) {
        auto* ball = ballPool.get(entity);
        const auto* transform = transformPool.get(entity);
        if (transform) lowestBallY = std::max(lowestBallY, transform->position.y);

        if (ball) {
            ball->flash = std::max(0.0F, ball->flash - deltaSeconds * 5.2F);
            if (ball->enlargeSeconds > 0.0F) {
                ball->enlargeSeconds = std::max(0.0F, ball->enlargeSeconds - deltaSeconds);
                if (ball->enlargeSeconds == 0.0F) {
                    if (auto* c = circlePool.get(entity)) c->radius = defaultRadius;
                    if (transform) {
                        pushAudio(context, 440.0F, 0.08F, 0.16F, AudioTimbre::Bell, transform->position.x, 329.63F);
                    }
                }
            }
        }

        auto* velocity = velocityPool.get(entity);
        if (!velocity || length(velocity->value) < 0.001F) continue;
        Vec2 value = velocity->value;
        if (applyAntiStall) {
            if (endgameAssist && transform) {
                Vec2 nearestBrickPos{};
                float nearestDistSq = 1e12F;
                bool foundBrick = false;
                for (const Entity brickEntity : brickPool.entities()) {
                    const auto* brick = brickPool.get(brickEntity);
                    const auto* brickTransform = transformPool.get(brickEntity);
                    if (!brick || brick->hitPoints <= 0 || !brickTransform) continue;
                    const Vec2 diff = brickTransform->position - transform->position;
                    const float distSq = dot(diff, diff);
                    if (distSq < nearestDistSq) {
                        nearestDistSq = distSq;
                        nearestBrickPos = brickTransform->position;
                        foundBrick = true;
                    }
                }
                if (foundBrick) {
                    const Vec2 desired = normalized(nearestBrickPos - transform->position);
                    const Vec2 current = normalized(value);
                    value = normalized(current * 0.72F + desired * 0.28F) * targetSpeed;
                } else {
                    const float nudge = ((index % 2U == 0U) ? 1.0F : -1.0F) * 0.16F;
                    value = rotated(value, nudge);
                }
            } else {
                const float nudge = ((index % 2U == 0U) ? 1.0F : -1.0F) * 0.16F;
                value = rotated(value, nudge);
            }
        }
        value = normalized(value) * targetSpeed;
        if (std::abs(value.y) < minVerticalSpeed) {
            value.y = (value.y < 0.0F ? -minVerticalSpeed : minVerticalSpeed);
            value = normalized(value) * targetSpeed;
        }
        velocity->value = value;
        ++index;
    }

    const float dangerStartY = gameState->dynamicPaddleY - 140.0F;
    const float targetDanger = (ballEntities.size() == 1U && gameState->shieldCharges == 0U && lowestBallY > dangerStartY)
        ? std::clamp((lowestBallY - dangerStartY) / 170.0F, 0.0F, 1.0F)
        : 0.0F;
    gameState->dangerPulse += (targetDanger - gameState->dangerPulse) * std::min(1.0F, deltaSeconds * 10.0F);
}

void brickHitSystem(EngineContext& context, float) {
    auto* gameState = state(context);
    auto& queue = context.events().subscribe<BrickHitTag>();
    if (!gameState) {
        queue.clear();
        return;
    }
    auto& registry = context.registry();
    auto& ballPool = registry.pool<Ball>();
    auto& brickPool = registry.pool<Brick>();
    const auto& transformPool = registry.pool<Transform>();
    const auto& bumperPool = registry.pool<Bumper>();
    auto& circlePool = registry.pool<CircleCollider>();

    static thread_local std::vector<Vec2> pendingBombs;
    pendingBombs.clear();

    const std::size_t activeBalls = std::max<std::size_t>(1U, ballPool.entities().size());
    const float stormScale = 1.0F / std::sqrt(std::max(1.0F, static_cast<float>(activeBalls) * 0.28F));

    CollisionEvent event{};
    while (queue.pop(event)) {
        if (gameState->phase != Phase::Playing) continue;
        auto* ball = ballPool.get(event.entityA);
        if (!ball) continue;
        ball->flash = 0.72F;

        if (auto* brick = brickPool.get(event.entityB)) {
            if (brick->hitPoints <= 0) continue;
            gameState->stallSeconds = 0.0F;
            --brick->hitPoints;

            const BrickVisual visual = resolveBrickVisual(*gameState, *brick);
            if (brick->hitPoints > 0) {
                gameState->score += 35U;
                brick->hitFlash = 1.0F;
                spawnGlassParticles(*gameState, event.point, visual.color, visual.accentColor, 4, 0.90F, 1.0F);
                const float armorPitch = brick->hitPoints >= 2 ? 587.33F : 659.25F;
                pushAudio(context, armorPitch, 0.12F * stormScale, 0.10F, AudioTimbre::Ceramic, event.point.x);
                impactHaptic(*gameState, 0.42F);
                continue;
            }

            registerCombo(*gameState);
            const std::uint32_t multiplier = 1U + std::min(gameState->combo / 4U, 5U);
            gameState->score += brick->score * multiplier;
            if (gameState->remainingBricks > 0) --gameState->remainingBricks;

            const std::uint32_t milestone = gameState->combo / 15U;
            if (milestone > gameState->lastComboMilestone) {
                gameState->lastComboMilestone = milestone;
                addRipple(*gameState, event.point, 2.0F);
            } else if (activeBalls <= 8U) {
                addRipple(*gameState, event.point, 0.0F);
            }

            spawnGlassParticles(*gameState, event.point, visual.color, visual.accentColor, 5, 1.0F);

            switch (brick->effect) {
                case BrickEffect::Armor:
                    pushAudio(context, 220.0F, 0.14F * stormScale, 0.16F, AudioTimbre::Impact, event.point.x, 110.0F);
                    pushAudio(context, 659.25F, 0.11F * stormScale, 0.22F, AudioTimbre::Harp, event.point.x);
                    addRipple(*gameState, event.point, 2.0F);
                    impactHaptic(*gameState, 0.62F);
                    break;
                case BrickEffect::Split:
                    splitBall(context, event.entityA);
                    impactHaptic(*gameState, 0.44F);
                    break;
                case BrickEffect::Enlarge:
                    ball->enlargeSeconds = kEnlargeDurationSeconds;
                    if (auto* c = circlePool.get(event.entityA)) {
                        c->radius = enlargedBallRadiusForLevel(gameState->level);
                    }
                    addRipple(*gameState, event.point, 0.0F);
                    pushAudio(context, 293.66F, 0.09F, 0.30F, AudioTimbre::Pad, event.point.x);
                    pushAudio(context, 293.66F, 0.12F, 0.24F, AudioTimbre::Harp, event.point.x, 440.00F);
                    impactHaptic(*gameState, 0.48F);
                    break;
                case BrickEffect::Bomb:
                    if (const auto* brickTransform = transformPool.get(event.entityB)) {
                        pendingBombs.push_back(brickTransform->position);
                    }
                    break;
                case BrickEffect::Normal:
                default:
                    break;
            }

            brick->hitPoints = -1;
            if (!pendingBombs.empty()) {
                detonateBombs(context, gameState, event.entityA, pendingBombs);
                pendingBombs.clear();
            }
        } else if (const auto* bumper = bumperPool.get(event.entityB)) {
            gameState->score += bumper->score;
        }
    }
}

void brickCleanupSystem(EngineContext& context, float) {
    auto& registry = context.registry();
    auto& brickPool = registry.pool<Brick>();
    static thread_local std::vector<Entity> destroyed;
    destroyed.clear();
    for (const Entity entity : brickPool.entities()) {
        if (const auto* brick = brickPool.get(entity); brick && brick->hitPoints < 0) {
            destroyed.push_back(entity);
        }
    }
    for (const Entity entity : destroyed) {
        context.grid().removeEntity(entity);
        registry.destroy(entity);
    }
}

void roundSystem(EngineContext& context, float deltaSeconds) {
    auto* gameState = state(context);
    if (!gameState) return;
    auto& registry = context.registry();

    gameState->visualTime += deltaSeconds;
    gameState->worldAgeSeconds += deltaSeconds;
    gameState->overlayDim += (gameState->targetOverlayDim - gameState->overlayDim) * std::min(1.0F, deltaSeconds * 11.0F);
    const float targetPersp = gameState->viewMode == 0U ? 0.0F : (gameState->viewMode == 1U ? 0.22F : 1.0F);
    const float targetRelief = gameState->viewMode == 0U ? 0.0F : (gameState->viewMode == 1U ? 0.65F : 1.0F);
    const float viewLerp = std::min(1.0F, deltaSeconds * 9.0F);
    gameState->perspectiveAmount += (targetPersp - gameState->perspectiveAmount) * viewLerp;
    gameState->reliefAmount += (targetRelief - gameState->reliefAmount) * viewLerp;
    gameState->audioCooldown = std::max(0.0F, gameState->audioCooldown - deltaSeconds);
    gameState->splitCooldown = std::max(0.0F, gameState->splitCooldown - deltaSeconds);
    gameState->paddleCooldown = std::max(0.0F, gameState->paddleCooldown - deltaSeconds);
    gameState->bombAudioCooldown = std::max(0.0F, gameState->bombAudioCooldown - deltaSeconds);
    gameState->wallAudioCooldown = std::max(0.0F, gameState->wallAudioCooldown - deltaSeconds);
    gameState->hapticCooldown = std::max(0.0F, gameState->hapticCooldown - deltaSeconds);
    gameState->snapshotCooldown = std::max(0.0F, gameState->snapshotCooldown - deltaSeconds);
    gameState->shieldFlash = std::max(0.0F, gameState->shieldFlash - deltaSeconds * 2.8F);
    gameState->shieldGraceSeconds = std::max(0.0F, gameState->shieldGraceSeconds - deltaSeconds);

    for (auto& note : gameState->delayedNotes) {
        if (!note.active) continue;
        note.delaySeconds -= deltaSeconds;
        if (note.delaySeconds <= 0.0F) {
            note.active = false;
            if (!gameState->soundMuted) {
                context.audioEvents().push(AudioEvent{
                    note.frequency,
                    note.amplitude,
                    note.durationSeconds,
                    note.endFrequency,
                    note.pan,
                    note.timbre,
                });
            }
        }
    }

    if (gameState->phase != Phase::Paused) {
        for (auto& rip : gameState->ripples) {
            if (rip.ageSeconds >= 0.0F) {
                rip.ageSeconds += deltaSeconds;
                const float maxAge = rip.kind > 1.5F && rip.kind < 2.5F ? 0.78F : (rip.kind > 0.5F && rip.kind < 1.5F ? 0.62F : 0.40F);
                if (rip.ageSeconds > maxAge) rip.ageSeconds = -1.0F;
            }
        }
        for (auto& brick : registry.pool<Brick>().values()) {
            if (brick.hitFlash > 0.0F) {
                brick.hitFlash = std::max(0.0F, brick.hitFlash - deltaSeconds * 5.2F);
            }
        }
        updateParticles(*gameState, deltaSeconds);
    }

    if (gameState->phase == Phase::LevelComplete) {
        gameState->winProgress = std::min(1.0F, gameState->winProgress + deltaSeconds * 0.85F);
        return;
    }

    if (gameState->phase != Phase::Playing) return;

    gameState->levelElapsedSeconds += deltaSeconds;

    if (gameState->comboSeconds > 0.0F) {
        gameState->comboSeconds = std::max(0.0F, gameState->comboSeconds - deltaSeconds);
        if (gameState->comboSeconds == 0.0F) {
            gameState->combo = 0;
            gameState->lastComboMilestone = 0;
        }
    }
    const float targetComboInt = std::clamp(static_cast<float>(gameState->combo) / 24.0F, 0.0F, 1.0F);
    gameState->comboIntensity += (targetComboInt - gameState->comboIntensity) * std::min(1.0F, deltaSeconds * 6.0F);

    if (gameState->remainingBricks == 0) {
        gameState->phase = Phase::LevelComplete;
        gameState->fastForward = false;
        gameState->dangerPulse = 0.0F;
        gameState->winProgress = 0.02F;
        setAllBallsDynamic(registry, false);

        pushAudio(context, 293.66F, 0.09F, 1.15F, AudioTimbre::Pad, 360.0F);
        pushAudio(context, 440.00F, 0.13F, 0.48F, AudioTimbre::Harp, 140.0F);
        scheduleAudio(*gameState, 0.070F, 587.33F, 0.13F, 0.55F, AudioTimbre::Harp, 280.0F);
        scheduleAudio(*gameState, 0.140F, 739.99F, 0.14F, 0.65F, AudioTimbre::Harp, 420.0F);
        scheduleAudio(*gameState, 0.210F, 880.00F, 0.13F, 0.78F, AudioTimbre::Bell, 540.0F);
        scheduleAudio(*gameState, 0.280F, 1108.73F, 0.13F, 0.92F, AudioTimbre::Bell, 620.0F);
        spawnGlassParticles(*gameState, {360.0F, 520.0F}, gameState->palette.primaryContainer, gameState->palette.tertiaryContainer, 28, 1.35F, 1.0F);
        return;
    }

    auto& ballPool = registry.pool<Ball>();
    auto& transformPool = registry.pool<Transform>();
    auto& velocityPool = registry.pool<Velocity>();

    // 第 1 关自带 1 次轻柔底线反弹保护，放空也不易断档
    const float shieldLineY = gameState->dynamicWorldMaxY - 16.0F;
    if (gameState->shieldCharges > 0U || gameState->shieldGraceSeconds > 0.0F) {
        bool triggeredThisStep = false;
        for (const Entity entity : ballPool.entities()) {
            auto* transform = transformPool.get(entity);
            auto* velocity = velocityPool.get(entity);
            if (!transform || !velocity) continue;
            if (transform->position.y >= shieldLineY && velocity->value.y > 0.0F) {
                transform->position.y = shieldLineY - 2.0F;
                velocity->value.y = -std::max(std::abs(velocity->value.y), 420.0F);
                if (auto* b = ballPool.get(entity)) b->flash = 0.95F;
                addRipple(*gameState, {transform->position.x, shieldLineY}, 3.0F);
                triggeredThisStep = true;
            }
        }
        if (triggeredThisStep) {
            gameState->shieldFlash = 1.0F;
            if (gameState->shieldGraceSeconds <= 0.0F && gameState->shieldCharges > 0U) {
                --gameState->shieldCharges;
                gameState->shieldGraceSeconds = 0.65F;
                pushAudio(context, 293.66F, 0.12F, 0.34F, AudioTimbre::Harp, 260.0F);
                scheduleAudio(*gameState, 0.042F, 440.00F, 0.11F, 0.38F, AudioTimbre::Harp, 460.0F);
                impactHaptic(*gameState, 0.42F);
            }
        }
    }

    static thread_local std::vector<Entity> survivors;
    static thread_local std::vector<Entity> lost;
    survivors.clear();
    lost.clear();
    for (const Entity entity : ballPool.entities()) {
        const auto* transform = transformPool.get(entity);
        if (transform && transform->position.y < gameState->dynamicWorldMaxY + 46.0F) {
            survivors.push_back(entity);
        } else {
            lost.push_back(entity);
        }
    }
    if (lost.empty()) return;
    if (!survivors.empty()) {
        const bool primaryLost = std::find(lost.begin(), lost.end(), gameState->ball) != lost.end();
        for (const Entity entity : lost) registry.destroy(entity);
        if (primaryLost) gameState->ball = survivors.front();
        return;
    }

    const Entity keeper = lost.front();
    for (const Entity entity : lost) {
        if (entity != keeper) registry.destroy(entity);
    }
    gameState->ball = keeper;
    --gameState->lives;
    if (gameState->lives == 0) {
        gameState->phase = Phase::GameOver;
        gameState->fastForward = false;
        gameState->dangerPulse = 0.0F;
        if (auto* body = registry.get<RigidBody>(keeper)) body->dynamic = false;
        pushAudio(context, 440.00F, 0.12F, 0.42F, AudioTimbre::Pad, 300.0F);
        scheduleAudio(*gameState, 0.14F, 392.00F, 0.12F, 0.44F, AudioTimbre::Pad, 340.0F);
        scheduleAudio(*gameState, 0.28F, 369.99F, 0.12F, 0.48F, AudioTimbre::Pad, 380.0F);
        scheduleAudio(*gameState, 0.44F, 293.66F, 0.13F, 0.72F, AudioTimbre::Pad, 360.0F);
        ++gameState->hapticSequence;
        gameState->hapticStrength = 0.75F;
    } else {
        pushAudio(context, 392.00F, 0.11F, 0.24F, AudioTimbre::Pad, 360.0F, 293.66F);
        ++gameState->hapticSequence;
        gameState->hapticStrength = 0.46F;
        resetBall(context);
    }
}

void pentatonicAudioSystem(EngineContext& context, float) {
    auto* gameState = state(context);
    auto& queue = context.events().subscribe<PentatonicAudioTag>();
    if (!gameState) {
        queue.clear();
        return;
    }
    auto& registry = context.registry();
    const auto& brickPool = registry.pool<Brick>();
    const std::size_t activeBalls = std::max<std::size_t>(1U, registry.pool<Ball>().entities().size());
    const float stormAttenuation = 1.0F / std::sqrt(std::max(1.0F, static_cast<float>(activeBalls) * 0.30F));
    // 保持绵密、温润的连续敲击韵律（不过度沉默也绝不糊音刺耳）
    const float dynamicCooldown = activeBalls >= 20U ? 0.072F : (activeBalls >= 8U ? 0.056F : 0.044F);

    CollisionEvent event{};
    while (queue.pop(event)) {
        if (gameState->phase != Phase::Playing || event.impulse < 10.0F) continue;
        if (event.entityB == gameState->paddle) continue;

        if (const auto* brick = brickPool.get(event.entityB)) {
            if (brick->effect != BrickEffect::Normal || brick->maxHitPoints > 1) {
                if (gameState->audioCooldown <= 0.0F && brick->hitPoints < 0 && (brick->effect == BrickEffect::Armor || brick->maxHitPoints > 1)) {
                    gameState->audioCooldown = dynamicCooldown;
                    pushAudio(context, 659.25F, 0.10F * stormAttenuation, 0.13F, AudioTimbre::Ceramic, event.point.x);
                }
                continue;
            }
            if (gameState->audioCooldown > 0.0F) continue;
            const std::size_t idx = gameState->combo % kPentatonicScale.size();
            const float freq = kPentatonicScale[idx];
            const float baseAmp = std::clamp(0.095F + event.impulse * 0.00022F, 0.095F, 0.18F);
            const float amp = baseAmp * stormAttenuation;
            pushAudio(context, freq, amp, 0.16F, AudioTimbre::Marimba, event.point.x);
            if (activeBalls < 10U && gameState->combo >= 12U && (gameState->combo % 4U == 0U)) {
                pushAudio(context, std::min(1174.66F, freq * 1.5F), amp * 0.26F, 0.24F, AudioTimbre::Harp, event.point.x);
            }
            gameState->audioCooldown = dynamicCooldown;
        } else {
            // 始终保留温润木玉碰壁轻叩（中频 520Hz + 低通柔化），让碰壁音效持续解压不刺耳
            if (gameState->wallAudioCooldown > 0.0F) continue;
            pushAudio(context, 520.0F, 0.048F * stormAttenuation, 0.048F, AudioTimbre::Tick, event.point.x);
            gameState->wallAudioCooldown = activeBalls >= 12U ? 0.095F : 0.070F;
        }
    }
}

void hapticsSystem(EngineContext& context, float) {
    auto* gameState = state(context);
    auto& queue = context.events().subscribe<HapticsTag>();
    if (!gameState) {
        queue.clear();
        return;
    }
    CollisionEvent event{};
    while (queue.pop(event)) {
        if (gameState->phase != Phase::Playing || event.impulse < 36.0F || gameState->hapticCooldown > 0.0F) continue;
        if (event.entityB != gameState->paddle) continue;
        impactHaptic(*gameState, std::clamp(event.impulse / 1300.0F, 0.14F, 0.38F));
    }
}

void cameraSystem(EngineContext& context, float deltaSeconds) {
    auto& queue = context.events().subscribe<CameraTag>();
    CollisionEvent event{};
    auto& cameras = context.registry().pool<Camera2D>();
    if (cameras.empty()) {
        queue.clear();
        return;
    }
    auto& camera = cameras.front();
    while (queue.pop(event)) {
        camera.trauma = std::min(0.85F, camera.trauma + event.impulse * 0.00018F);
    }
    camera.trauma = std::max(0.0F, camera.trauma - deltaSeconds * 3.4F);
    const float magnitude = camera.trauma * camera.trauma * 2.2F;
    camera.offset = {
        std::sin(context.elapsedSeconds * 71.0F) * magnitude,
        std::cos(context.elapsedSeconds * 59.0F) * magnitude,
    };
}

void renderSceneSystem(EngineContext& context, float) {
    const auto* gameState = state(context);
    if (!gameState) return;
    auto& registry = context.registry();
    auto* scene = registry.get<Pinball3DScene>(gameState->sceneEntity);
    if (!scene) return;

    const auto& pal = gameState->palette;
    scene->time = gameState->visualTime;
    scene->isDarkTheme = pal.isDarkTheme;
    scene->overlayDim = gameState->overlayDim;
    scene->comboIntensity = gameState->comboIntensity;
    scene->comboProgress = (gameState->phase == Phase::Playing && gameState->combo > 1U)
        ? std::clamp(gameState->comboSeconds / 2.6F, 0.0F, 1.0F)
        : 0.0F;
    scene->dangerPulse = gameState->dangerPulse;
    scene->winProgress = gameState->winProgress;
    scene->fastForward = gameState->fastForward ? 1.0F : 0.0F;
    scene->shieldCharges = static_cast<float>(gameState->shieldCharges);
    scene->shieldFlash = gameState->shieldFlash;
    scene->perspectiveAmount = gameState->perspectiveAmount;
    scene->reliefAmount = gameState->reliefAmount;
    scene->fullBleed = gameState->fullBleed ? 1.0F : 0.0F;
    scene->transparentBackground = true;

    scene->worldMinY = kWorldMinY;
    scene->worldMaxY = gameState->dynamicWorldMaxY;
    scene->worldWidth = kWorldWidth;
    scene->safeTopNorm = gameState->safeTopNorm;
    scene->safeBottomNorm = gameState->safeBottomNorm;

    const auto& cameras = registry.pool<Camera2D>();
    if (!cameras.empty()) {
        scene->shakeX = cameras.front().offset.x;
        scene->shakeY = cameras.front().offset.y;
    } else {
        scene->shakeX = 0.0F;
        scene->shakeY = 0.0F;
    }

    scene->aimActive = gameState->aimActive;
    scene->aimOnPowerUp = gameState->aimOnPowerUp;
    scene->aimHitX = gameState->aimHitX;
    scene->aimHitY = gameState->aimHitY;
    scene->aimSegmentCount = gameState->aimSegmentCount;
    scene->aimSegments = gameState->aimSegments;

    scene->primaryContainer = pal.primaryContainer;
    scene->onPrimaryContainer = pal.onPrimaryContainer;
    scene->tertiaryContainer = pal.tertiaryContainer;
    scene->onTertiaryContainer = pal.onTertiaryContainer;
    scene->onNeutralContainer = pal.onNeutralContainer;
    scene->errorInk = pal.errorInk;
    scene->surfaceColor = pal.surface;

    std::uint32_t ripCount = 0;
    for (const auto& rip : gameState->ripples) {
        if (rip.ageSeconds >= 0.0F && ripCount < Pinball3DScene::kMaxRipples) {
            scene->ripples[ripCount++] = rip;
        }
    }
    scene->rippleCount = ripCount;

    const auto& transformPool = registry.pool<Transform>();
    const auto& borderPool = registry.pool<BorderBlock>();
    const auto& brickPool = registry.pool<Brick>();
    const auto& ballPool = registry.pool<Ball>();
    const auto& velocityPool = registry.pool<Velocity>();
    const auto& circlePool = registry.pool<CircleCollider>();

    scene->bricks.clear();
    const float age = gameState->worldAgeSeconds;
    for (const Entity entity : borderPool.entities()) {
        const auto* block = borderPool.get(entity);
        const auto* transform = transformPool.get(entity);
        if (!block || !transform) continue;
        const float t = std::clamp((age - block->appearDelay) * 4.8F, 0.0F, 1.0F);
        const float appear = t * t * (3.0F - 2.0F * t);
        PinballBrick3D item{};
        item.x = transform->position.x;
        item.y = transform->position.y;
        item.width = block->visualSize.x;
        item.height = block->visualSize.y;
        item.rotation = transform->rotation;
        item.kind = 5.0F;
        item.appear = appear;
        item.color = pal.border;
        item.accentColor = pal.borderInk;
        scene->bricks.push_back(item);
    }

    for (const Entity entity : brickPool.entities()) {
        const auto* brick = brickPool.get(entity);
        const auto* transform = transformPool.get(entity);
        if (!brick || !transform || brick->hitPoints <= 0) continue;
        const float t = std::clamp((age - brick->appearDelay) * 5.2F, 0.0F, 1.0F);
        const float appear = t * t * (3.0F - 2.0F * t);
        const BrickVisual visual = resolveBrickVisual(*gameState, *brick);
        PinballBrick3D item{};
        item.x = transform->position.x;
        item.y = transform->position.y;
        item.width = brick->visualSize.x;
        item.height = brick->visualSize.y;
        item.rotation = transform->rotation;
        item.kind = brickKindCode(*brick);
        item.crackLevel = static_cast<float>(std::max(0, brick->maxHitPoints - brick->hitPoints));
        item.hitFlash = brick->hitFlash;
        item.appear = appear;
        item.color = visual.color;
        item.accentColor = visual.accentColor;
        scene->bricks.push_back(item);
    }

    if (const auto* paddleTransform = transformPool.get(gameState->paddle)) {
        const auto* paddleCollider = registry.get<BoxCollider>(gameState->paddle);
        const float pw = paddleCollider ? paddleCollider->halfSize.x * 2.0F : 160.0F;
        const float ph = paddleCollider ? paddleCollider->halfSize.y * 2.0F : 21.0F;
        PinballBrick3D pad{};
        pad.x = paddleTransform->position.x;
        pad.y = paddleTransform->position.y + gameState->paddleDipY;
        pad.width = pw;
        pad.height = ph;
        pad.rotation = gameState->paddleTilt;
        pad.kind = 6.0F;
        pad.crackLevel = gameState->paddleHitOffset;
        pad.hitFlash = gameState->paddleHitFlash;
        pad.appear = 1.0F;
        pad.color = pal.paddle;
        pad.accentColor = pal.onSecondaryContainer;
        scene->bricks.push_back(pad);
    }

    scene->balls.clear();
    scene->trails.clear();
    for (const Entity entity : ballPool.entities()) {
        const auto* ball = ballPool.get(entity);
        const auto* transform = transformPool.get(entity);
        const auto* velocity = velocityPool.get(entity);
        const auto* collider = circlePool.get(entity);
        if (!ball || !transform || !collider) continue;

        const bool enlarged = ball->enlargeSeconds > 0.0F;
        const auto& bCol = enlarged ? pal.enlargedBall : pal.ball;
        const auto& bAcc = enlarged ? pal.onTertiaryContainer : pal.onPrimaryContainer;
        PinballBall3D item{};
        item.x = transform->position.x;
        item.y = transform->position.y;
        item.radius = collider->radius;
        item.vx = velocity ? velocity->value.x : 0.0F;
        item.vy = velocity ? velocity->value.y : 0.0F;
        item.enlargeRatio = std::clamp(ball->enlargeSeconds / kEnlargeDurationSeconds, 0.0F, 1.0F);
        item.flash = ball->flash;
        item.color = bCol;
        item.accentColor = bAcc;
        scene->balls.push_back(item);
    }

    scene->particles.clear();
    for (const auto& pt : gameState->particles) {
        const float progress = std::clamp(pt.age / std::max(pt.lifetime, 0.01F), 0.0F, 1.0F);
        const float alpha = (1.0F - progress) * (1.0F - progress * 0.4F);
        PinballParticle3D out{};
        out.x = pt.position.x;
        out.y = pt.position.y;
        out.size = pt.size * (1.0F - progress * 0.35F);
        out.rotation = pt.rotation;
        out.alpha = alpha;
        out.r = pt.r;
        out.g = pt.g;
        out.b = pt.b;
        out.kind = pt.kind;
        scene->particles.push_back(out);
    }
}

void snapshotSystem(EngineContext& context, float) {
    auto* gameState = state(context);
    if (!gameState) return;
    StateSnapshot snapshot{};
    snapshot.eventSequence = gameState->hapticSequence;
    snapshot.eventStrength = gameState->hapticStrength;
    snapshot.integers[0] = gameState->score;
    snapshot.integers[1] = gameState->combo;
    snapshot.integers[2] = gameState->lives;
    snapshot.integers[3] = gameState->remainingBricks;
    snapshot.integers[4] = static_cast<std::uint32_t>(gameState->phase);
    snapshot.integers[5] = gameState->level;
    std::uint32_t enlargedBalls = 0;
    float enlargeSeconds = 0.0F;
    const auto& balls = context.registry().pool<Ball>();
    for (const auto& ball : balls.values()) {
        if (ball.enlargeSeconds > 0.0F) ++enlargedBalls;
        enlargeSeconds = std::max(enlargeSeconds, ball.enlargeSeconds);
    }
    snapshot.integers[6] = static_cast<std::uint32_t>(balls.entities().size());
    snapshot.integers[7] = enlargedBalls;
    snapshot.integers[8] = gameState->awaitingInitialStart ? 1U : 0U;
    snapshot.integers[9] = gameState->totalBricks;
    snapshot.integers[10] = gameState->fastForward ? 1U : 0U;
    snapshot.integers[11] = (gameState->phase == Phase::Playing &&
        (gameState->remainingBricks <= 12U || gameState->stallSeconds >= 4.0F)) ? 1U : 0U;
    snapshot.integers[12] = gameState->shieldCharges;
    snapshot.integers[13] = gameState->maxCombo;
    snapshot.integers[14] = static_cast<std::uint32_t>(gameState->levelElapsedSeconds);
    snapshot.floats[0] = gameState->comboSeconds / 2.6F;
    snapshot.floats[1] = enlargeSeconds;

    if (gameState->hasPublishedSnapshot) {
        if (snapshotEquals(snapshot, gameState->lastPublishedSnapshot)) return;
        const bool urgent = snapshot.eventSequence != gameState->lastPublishedSnapshot.eventSequence
            || snapshot.integers[4] != gameState->lastPublishedSnapshot.integers[4]
            || snapshot.integers[2] != gameState->lastPublishedSnapshot.integers[2]
            || snapshot.integers[5] != gameState->lastPublishedSnapshot.integers[5]
            || snapshot.integers[12] != gameState->lastPublishedSnapshot.integers[12]
            || snapshot.integers[3] == 0U;
        if (!urgent && gameState->snapshotCooldown > 0.0F) return;
    }
    gameState->snapshotCooldown = 0.055F;
    gameState->lastPublishedSnapshot = snapshot;
    gameState->hasPublishedSnapshot = true;
    context.snapshots().publish(snapshot);
}

}  // namespace onebox::pinball
