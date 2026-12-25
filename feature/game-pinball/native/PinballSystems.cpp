#include "PinballSystems.hpp"

#include <algorithm>
#include <array>
#include <cmath>
#include <vector>

namespace onebox::pinball {
namespace {

inline constexpr std::size_t kMaxPinballParticles = 240U;
inline constexpr std::size_t kMaxTotalTrails = 210U;

// D 大调五声疗愈音阶（D5, E5, F#5, A5, B5, D6, E6, F#6）
constexpr std::array<float, 8> kPentatonicScale{
    587.33F, 659.25F, 739.99F, 880.00F, 987.77F, 1174.66F, 1318.51F, 1479.98F,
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
        const float lifetime = 0.26F + nextRand(gameState.randomState) * 0.28F;
        const float size = (3.6F + nextRand(gameState.randomState) * 4.6F) * (speedScale > 1.1F ? 1.25F : 1.0F);
        const auto& col = (hasAccent && (i % 3 == 0)) ? accentColor : blended;
        SimPinballParticle pt{};
        pt.position = origin;
        pt.velocity = {std::cos(angle) * speed, std::sin(angle) * speed - 30.0F};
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
    // 第 1 关更轻松从容（475），后续关卡温和递增
    const float base = level <= 1U
        ? 475.0F
        : (505.0F + std::min(level - 2U, 8U) * 18.0F);
    const float endgameMult = endgameBoost ? 1.14F : 1.0F;
    const float ffMult = fastForward ? 1.75F : 1.0F;
    return base * endgameMult * ffMult;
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
    if (balls.entities().size() >= maxBalls) return;
    const Vec2 position = transform->position;
    const Vec2 sourceVelocity = velocity->value;
    const float enlargeSeconds = ball->enlargeSeconds;
    constexpr std::array<float, 3> splitAngles{-0.52F, 0.18F, 0.52F};
    for (const float angle : splitAngles) {
        if (balls.entities().size() >= maxBalls) break;
        Vec2 splitVelocity = rotated(sourceVelocity, angle);
        if (std::abs(splitVelocity.y) < 130.0F) {
            splitVelocity.y = splitVelocity.y <= 0.0F ? -160.0F : 160.0F;
        }
        addBall(context, position, splitVelocity, enlargeSeconds);
    }

    // +3 分裂三音快速水晶上行琶音（D5 -> F#5 -> A5）
    const float stormScale = 1.0F / std::sqrt(std::max(1.0F, static_cast<float>(balls.entities().size()) * 0.22F));
    pushAudio(context, 587.33F, 0.14F * stormScale, 0.22F, AudioTimbre::Bell, position.x - 24.0F);
    scheduleAudio(*gameState, 0.028F, 739.99F, 0.13F * stormScale, 0.24F, AudioTimbre::Bell, position.x);
    scheduleAudio(*gameState, 0.056F, 880.00F, 0.13F * stormScale, 0.28F, AudioTimbre::Bell, position.x + 24.0F);
    addRipple(*gameState, position, 0.0F);
}

void setAllBallsDynamic(Registry& registry, bool dynamic) {
    for (const Entity entity : registry.pool<Ball>().entities()) {
        if (auto* body = registry.get<RigidBody>(entity)) body->dynamic = dynamic;
    }
}

bool snapshotEquals(const StateSnapshot& a, const StateSnapshot& b) {
    if (a.eventSequence != b.eventSequence) return false;
    if (a.integers != b.integers) return false;
    if (std::abs(a.floats[0] - b.floats[0]) > 0.008F) return false;
    if (std::ceil(a.floats[1]) != std::ceil(b.floats[1])) return false;
    if ((a.floats[1] > 0.0F) != (b.floats[1] > 0.0F)) return false;
    return true;
}

void detonateBombs(
    EngineContext& context,
    PinballState* gameState,
    Entity sourceBall,
    std::vector<Vec2>& pendingBombs
) {
    auto& registry = context.registry();
    const float blastRadius = gameState->level >= 4U ? 66.0F : 76.0F;
    const float blastRadiusSq = blastRadius * blastRadius;
    std::size_t cursor = 0;
    while (cursor < pendingBombs.size()) {
        const Vec2 center = pendingBombs[cursor++];
        spawnGlassParticles(
            *gameState,
            center,
            gameState->palette.errorContainer,
            gameState->palette.errorInk,
            18,
            1.42F,
            1.0F
        );
        addRipple(*gameState, center, 1.0F);
        pushAudio(context, 185.0F, 0.26F, 0.30F, AudioTimbre::Impact, center.x, 56.0F);
        scheduleAudio(*gameState, 0.045F, 587.33F, 0.10F, 0.22F, AudioTimbre::Bell, center.x);
        ++gameState->hapticSequence;
        gameState->hapticStrength = 0.78F;
        for (auto& camera : registry.pool<Camera2D>().values()) {
            camera.trauma = std::min(0.85F, camera.trauma + 0.32F);
        }

        for (const Entity candidate : registry.pool<Brick>().entities()) {
            auto* targetBrick = registry.get<Brick>(candidate);
            const auto* targetTransform = registry.get<Transform>(candidate);
            if (!targetBrick || !targetTransform || targetBrick->hitPoints <= 0) continue;
            const Vec2 delta = targetTransform->position - center;
            if (dot(delta, delta) > blastRadiusSq) continue;

            --targetBrick->hitPoints;
            if (targetBrick->hitPoints > 0) {
                gameState->score += 35U;
                targetBrick->hitFlash = 1.0F;
                continue;
            }

            ++gameState->combo;
            gameState->comboSeconds = 2.5F;
            const std::uint32_t multiplier = 1U + std::min(gameState->combo / 4U, 5U);
            gameState->score += targetBrick->score * multiplier;
            if (gameState->remainingBricks > 0) --gameState->remainingBricks;

            const BrickVisual visual = resolveBrickVisual(gameState->palette, *targetBrick, gameState->level);
            spawnGlassParticles(
                *gameState,
                targetTransform->position,
                visual.color,
                visual.accentColor,
                4,
                1.08F
            );
            if (targetBrick->effect == BrickEffect::Split) {
                splitBall(context, sourceBall);
            } else if (targetBrick->effect == BrickEffect::Bomb) {
                pendingBombs.push_back(targetTransform->position);
            }
            targetBrick->hitPoints = -1;
        }
    }
}

bool pointHitsStaticObstacle(EngineContext& context, PinballState* gameState, Vec2 point) {
    auto& registry = context.registry();
    const Vec2 extent{4.0F, 4.0F};
    bool hit = false;
    context.grid().forEachNearby(point - extent, point + extent, [&](Entity other) {
        if (hit || other == gameState->paddle) return;
        const auto* box = registry.get<BoxCollider>(other);
        const auto* transform = registry.get<Transform>(other);
        if (!box || !transform) return;
        if (box->layer != 2U && box->layer != 4U) return;
        const Vec2 diff = point - transform->position;
        const Vec2 local = std::abs(transform->rotation) > 0.0001F
            ? rotated(diff, -transform->rotation)
            : diff;
        if (std::abs(local.x) <= box->halfSize.x + 4.0F && std::abs(local.y) <= box->halfSize.y + 4.0F) {
            hit = true;
        }
    });
    return hit;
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
        const float fH = std::max(1.0F, gameState.viewportHeight);
        const float safeTopPx = std::clamp(gameState.safeTopNorm, 0.0F, 0.35F) * fH;
        const float safeBottomPx = std::clamp(gameState.safeBottomNorm, 0.0F, 0.35F) * fH;
        const float availH = std::max(1.0F, fH - safeTopPx - safeBottomPx);
        const float pxPerUnitW = fW / kWorldWidth;
        const float availWorldH = availH / std::max(pxPerUnitW, 0.001F);
        gameState.dynamicWorldMaxY = std::clamp(kWorldMinY + availWorldH, 1170.0F, 1340.0F);
    } else {
        gameState.dynamicWorldMaxY = kWorldMaxY;
    }
    gameState.dynamicPaddleY = gameState.dynamicWorldMaxY - 46.0F;
}

PlayfieldProjection computeProjection(const PinballState& gameState) {
    const float fW = std::max(1.0F, gameState.viewportWidth);
    const float fH = std::max(1.0F, gameState.viewportHeight);
    const float padX = gameState.fullBleed ? 0.0F : std::min(fW * 0.022F, 24.0F);
    const float safeTopPx = std::clamp(gameState.safeTopNorm, 0.0F, 0.35F) * fH;
    const float safeBottomPx = std::clamp(gameState.safeBottomNorm, 0.0F, 0.35F) * fH;
    const float availW = std::max(1.0F, fW - padX * 2.0F);
    const float availH = std::max(1.0F, fH - safeTopPx - safeBottomPx);
    const float worldSpanY = std::max(1.0F, gameState.dynamicWorldMaxY - kWorldMinY);
    const float pxPerUnit = std::min(availW / kWorldWidth, availH / worldSpanY);
    const float originPxX = (fW - kWorldWidth * pxPerUnit) * 0.5F;
    const float originPxY = safeTopPx + (availH - worldSpanY * pxPerUnit) * 0.5F - kWorldMinY * pxPerUnit;
    return {originPxX, originPxY, pxPerUnit};
}

Vec2 screenPxToWorld(const PinballState& gameState, float pxX, float pxY) {
    const PlayfieldProjection proj = computeProjection(gameState);
    const float pxPerUnit = std::max(proj.pxPerUnit, 0.001F);
    const float spanY = std::max(1.0F, gameState.dynamicWorldMaxY - kWorldMinY);
    const float persp = std::clamp(gameState.perspectiveAmount, 0.0F, 1.0F);
    const float k = persp * 0.36F;
    const float scaleY = 1.0F + k * 0.22F;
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

BrickVisual resolveBrickVisual(const PinballPalette& palette, const Brick& brick, std::uint32_t level) {
    switch (brick.effect) {
        case BrickEffect::Split:
            return {palette.tertiaryContainer, palette.onTertiaryContainer};
        case BrickEffect::Enlarge:
            return {palette.secondaryContainer, palette.onSecondaryContainer};
        case BrickEffect::Bomb:
            return {palette.errorContainer, palette.errorInk};
        case BrickEffect::Armor: {
            if (brick.hitPoints >= 3) {
                return {
                    mixColor(palette.neutralContainer, palette.errorContainer, 0.30F),
                    palette.onErrorContainer,
                };
            }
            if (brick.hitPoints == 2) {
                return {
                    mixColor(palette.neutralContainer, palette.tertiaryContainer, 0.36F),
                    palette.onTertiaryContainer,
                };
            }
            return {palette.primaryContainer, palette.onPrimaryContainer};
        }
        case BrickEffect::Normal: {
            const std::uint32_t slot = level == 0U ? 0U : ((level - 1U) % 8U);
            BrickVisual v0{palette.primaryContainer, palette.onPrimaryContainer};
            BrickVisual v1{palette.neutralContainer, palette.onNeutralContainer};
            BrickVisual v2{
                mixColor(palette.primaryContainer, palette.secondaryContainer, 0.55F),
                palette.onSecondaryContainer,
            };

            switch (slot) {
                case 0U:
                    break;
                case 1U:
                    v0 = {palette.primaryContainer, palette.onPrimaryContainer};
                    v1 = {mixColor(palette.primaryContainer, palette.neutralContainer, 0.48F), palette.onPrimaryContainer};
                    v2 = {palette.secondaryContainer, palette.onSecondaryContainer};
                    break;
                case 2U:
                    v0 = {mixColor(palette.tertiaryContainer, palette.neutralContainer, 0.38F), palette.onTertiaryContainer};
                    v1 = {palette.neutralContainer, palette.onNeutralContainer};
                    v2 = {palette.primaryContainer, palette.onPrimaryContainer};
                    break;
                case 3U:
                    v0 = {palette.primaryContainer, palette.onPrimaryContainer};
                    v1 = {palette.neutralContainer, palette.onNeutralContainer};
                    v2 = {mixColor(palette.primaryContainer, palette.tertiaryContainer, 0.38F), palette.onTertiaryContainer};
                    break;
                case 4U:
                    v0 = {palette.primaryContainer, palette.onPrimaryContainer};
                    v1 = {palette.neutralContainer, palette.onNeutralContainer};
                    v2 = {mixColor(palette.secondaryContainer, palette.primaryContainer, 0.42F), palette.onSecondaryContainer};
                    break;
                case 5U:
                    v0 = {palette.primaryContainer, palette.onPrimaryContainer};
                    v1 = {mixColor(palette.neutralContainer, palette.primaryContainer, 0.28F), palette.onNeutralContainer};
                    v2 = {mixColor(palette.tertiaryContainer, palette.primaryContainer, 0.45F), palette.onTertiaryContainer};
                    break;
                case 6U:
                    v0 = {palette.primaryContainer, palette.onPrimaryContainer};
                    v1 = {mixColor(palette.errorContainer, palette.neutralContainer, 0.46F), palette.onErrorContainer};
                    v2 = {palette.neutralContainer, palette.onNeutralContainer};
                    break;
                default:
                    v0 = {palette.primaryContainer, palette.onPrimaryContainer};
                    v1 = {palette.neutralContainer, palette.onNeutralContainer};
                    v2 = {mixColor(palette.primaryContainer, palette.tertiaryContainer, 0.44F), palette.onPrimaryContainer};
                    break;
            }

            BrickVisual resolved = v0;
            if (brick.variant == 1U) {
                resolved = v1;
            } else if (brick.variant == 2U) {
                resolved = v2;
            }
            if (brick.maxHitPoints > 1 && brick.hitPoints >= 2) {
                if (slot == 7U) {
                    return {
                        mixColor(palette.errorContainer, palette.tertiaryContainer, 0.45F),
                        palette.onErrorContainer,
                    };
                }
                return {
                    mixColor(resolved.color, palette.tertiaryContainer, 0.32F),
                    palette.onPrimaryContainer,
                };
            }
            return resolved;
        }
    }
    return {palette.primaryContainer, palette.onPrimaryContainer};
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
    ballData.trailCount = 1U;
    ballData.trail[0] = position;
    registry.add<Ball>(ballEntity) = ballData;
    return ballEntity;
}

void applyPalette(EngineContext& context) {
    for (auto& camera : context.registry().pool<Camera2D>().values()) {
        camera.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        camera.toneMappingExposure = 0.0F;
        camera.bloomStrength = 0.0F;
        camera.additiveBlending = false;
        camera.alignWorldToTop = false;
        camera.fillViewport = true;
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
        ball->trailCount = 1U;
        ball->trail[0] = restPos;
    }
    setBallRadius(registry, gameState->ball, ballRadius);
}

void paddleControlSystem(EngineContext& context, float deltaSeconds) {
    auto* gameState = state(context);
    if (!gameState || gameState->phase == Phase::Paused) return;
    auto& registry = context.registry();
    auto* paddle = registry.get<Transform>(gameState->paddle);
    auto* paddleVelocity = registry.get<Velocity>(gameState->paddle);
    if (!paddle) return;
    const auto* collider = registry.get<BoxCollider>(gameState->paddle);
    const float margin = (collider ? collider->halfSize.x : 72.0F) + 10.0F;
    const float previousX = paddle->position.x;
    const float clampedTarget = std::clamp(gameState->paddleTargetX, margin, kWorldWidth - margin);
    const float follow = 1.0F - std::exp(-56.0F * deltaSeconds);
    paddle->position.x += (clampedTarget - paddle->position.x) * follow;
    // 竖屏 Ready -> Playing 时挡板平滑下沉贴近底边，留出最大操作与缓冲时间
    paddle->position.y += (gameState->dynamicPaddleY - paddle->position.y) * std::min(1.0F, deltaSeconds * 14.0F);
    const float vx = deltaSeconds > 0.0001F ? (paddle->position.x - previousX) / deltaSeconds : 0.0F;
    if (paddleVelocity) {
        paddleVelocity->value = {vx, 0.0F};
    }

    // 挡板横移惯性微倾与接球弹性回弹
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

void aimPreviewSystem(EngineContext& context, float deltaSeconds) {
    auto* gameState = state(context);
    if (!gameState) return;
    auto& registry = context.registry();
    const bool showAim = gameState->phase == Phase::Ready;
    const float targetAimAlpha = showAim ? (gameState->aimingActive ? 1.0F : 0.56F) : 0.0F;
    gameState->aimActive += (targetAimAlpha - gameState->aimActive) * std::min(1.0F, deltaSeconds * 14.0F);
    const auto* ballTransform = registry.get<Transform>(gameState->ball);
    if (gameState->aimActive < 0.01F || !ballTransform) {
        gameState->aimSegmentCount = 0U;
        return;
    }

    Vec2 start = ballTransform->position;
    Vec2 dir{std::sin(gameState->aimAngle), -std::cos(gameState->aimAngle)};
    Vec2 segStart = start;
    Vec2 cursor = start;
    constexpr float stepLength = 10.0F;
    constexpr float maxSteps = 72.0F;
    constexpr float minX = 16.0F;
    constexpr float maxX = kWorldWidth - 16.0F;

    std::uint32_t segCount = 0;
    bool bouncedOnce = false;
    for (int i = 0; i < static_cast<int>(maxSteps); ++i) {
        Vec2 next = cursor + dir * stepLength;
        if (!bouncedOnce && (next.x < minX || next.x > maxX)) {
            const float wallX = next.x < minX ? minX : maxX;
            const float frac = std::abs(next.x - cursor.x) > 0.001F
                ? std::clamp((wallX - cursor.x) / (next.x - cursor.x), 0.0F, 1.0F)
                : 0.0F;
            const Vec2 hitWall = cursor + (next - cursor) * frac;
            if (segCount < Pinball3DScene::kMaxAimSegments) {
                gameState->aimSegments[segCount++] = {segStart.x, segStart.y, hitWall.x, hitWall.y, 0.88F};
            }
            segStart = hitWall;
            cursor = hitWall;
            dir.x = -dir.x;
            bouncedOnce = true;
            continue;
        }
        cursor = next;
        if (cursor.y <= kPlayfieldTopY + 8.0F || pointHitsStaticObstacle(context, gameState, cursor)) {
            break;
        }
    }
    if (segCount < Pinball3DScene::kMaxAimSegments) {
        gameState->aimSegments[segCount++] = {
            segStart.x, segStart.y, cursor.x, cursor.y,
            bouncedOnce ? 0.56F : 0.88F,
        };
    }
    gameState->aimSegmentCount = segCount;
    gameState->aimHitX = cursor.x;
    gameState->aimHitY = cursor.y;
}

void paddleBounceSystem(EngineContext& context, float) {
    auto* gameState = state(context);
    auto& queue = context.events().subscribe<PaddleControlTag>();
    if (!gameState) {
        queue.clear();
        return;
    }
    auto& registry = context.registry();
    const auto* paddleTransform = registry.get<Transform>(gameState->paddle);
    const auto* paddleCollider = registry.get<BoxCollider>(gameState->paddle);
    const auto* paddleVelocity = registry.get<Velocity>(gameState->paddle);
    const float paddleSpeed = paddleVelocity ? paddleVelocity->value.x : 0.0F;
    const float halfWidth = (paddleCollider && paddleCollider->halfSize.x > 1.0F)
        ? paddleCollider->halfSize.x
        : 72.0F;
    const float horizontalSpin = std::clamp(paddleSpeed * 0.24F, -220.0F, 220.0F);
    const bool endgameBoost = gameState->remainingBricks <= 8U && registry.pool<Ball>().entities().size() <= 2U;
    const float speed = targetSpeedForLevel(gameState->level, endgameBoost, gameState->fastForward);

    CollisionEvent event{};
    while (queue.pop(event)) {
        if (gameState->phase != Phase::Playing || event.entityB != gameState->paddle || event.impulse <= 0.0F) {
            continue;
        }
        if (!registry.has<Ball>(event.entityA)) continue;
        gameState->stallSeconds = 0.0F;
        const auto* ballTransform = registry.get<Transform>(event.entityA);
        auto* velocity = registry.get<Velocity>(event.entityA);
        if (!ballTransform || !paddleTransform || !velocity) continue;

        const float hitRatio = std::clamp(
            (ballTransform->position.x - paddleTransform->position.x) / halfWidth,
            -1.0F,
            1.0F
        );
        gameState->paddleHitFlash = 1.0F;
        gameState->paddleHitOffset = hitRatio;
        gameState->paddleDipY = 4.2F;
        if (auto* ball = registry.get<Ball>(event.entityA)) {
            ball->flash = 0.85F;
        }
        addRipple(*gameState, {ballTransform->position.x, paddleTransform->position.y - 6.0F}, 3.0F);

        // 温润弹性挡板音（边角击球音高略扬，听声知折射角度）
        const float pitchLift = 1.0F + std::abs(hitRatio) * 0.16F;
        pushAudio(context, 155.0F * pitchLift, 0.17F, 0.13F, AudioTimbre::Bass, ballTransform->position.x, 205.0F * pitchLift);
        pushAudio(context, 1240.0F * pitchLift, 0.06F, 0.065F, AudioTimbre::Ceramic, ballTransform->position.x);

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
    const auto& ballEntities = registry.pool<Ball>().entities();
    const bool endgameAssist = gameState->remainingBricks > 0U
        && gameState->remainingBricks <= 8U
        && ballEntities.size() <= 2U;

    gameState->stallSeconds += deltaSeconds;
    const float stallThreshold = endgameAssist ? 3.2F : 5.5F;
    const bool applyAntiStall = gameState->stallSeconds > stallThreshold;
    if (applyAntiStall) gameState->stallSeconds = 1.8F;

    const float targetSpeed = targetSpeedForLevel(gameState->level, endgameAssist, gameState->fastForward);
    const float defaultRadius = defaultBallRadiusForLevel(gameState->level);
    constexpr float minVerticalSpeed = 118.0F;

    float lowestBallY = 0.0F;
    std::size_t index = 0;
    for (const Entity entity : ballEntities) {
        auto* ball = registry.get<Ball>(entity);
        const auto* transform = registry.get<Transform>(entity);
        if (transform) lowestBallY = std::max(lowestBallY, transform->position.y);

        if (ball) {
            ball->flash = std::max(0.0F, ball->flash - deltaSeconds * 5.2F);
            if (ball->enlargeSeconds > 0.0F) {
                ball->enlargeSeconds = std::max(0.0F, ball->enlargeSeconds - deltaSeconds);
                if (ball->enlargeSeconds == 0.0F) {
                    setBallRadius(registry, entity, defaultRadius);
                    if (transform) {
                        pushAudio(context, 440.0F, 0.08F, 0.16F, AudioTimbre::Bell, transform->position.x, 329.63F);
                    }
                }
            }
            // 更新弹球流光彗尾轨迹采样
            if (transform && !ball->attached) {
                ball->trailSampleAccum += deltaSeconds;
                if (ball->trailSampleAccum >= 0.012F) {
                    ball->trailSampleAccum = 0.0F;
                    if (ball->trailCount < kBallTrailPoints) {
                        ball->trail[ball->trailCount++] = transform->position;
                    } else {
                        for (std::size_t k = 0; k + 1U < kBallTrailPoints; ++k) {
                            ball->trail[k] = ball->trail[k + 1U];
                        }
                        ball->trail[kBallTrailPoints - 1U] = transform->position;
                    }
                }
            }
        }

        auto* velocity = registry.get<Velocity>(entity);
        if (!velocity || length(velocity->value) < 0.001F) continue;
        Vec2 value = velocity->value;
        if (applyAntiStall) {
            if (endgameAssist) {
                Vec2 nearestBrickPos{};
                float nearestDistSq = 1e12F;
                bool foundBrick = false;
                if (transform) {
                    for (const Entity brickEntity : registry.pool<Brick>().entities()) {
                        const auto* brick = registry.get<Brick>(brickEntity);
                        const auto* brickTransform = registry.get<Transform>(brickEntity);
                        if (!brick || brick->hitPoints <= 0 || !brickTransform) continue;
                        const Vec2 diff = brickTransform->position - transform->position;
                        const float distSq = dot(diff, diff);
                        if (distSq < nearestDistSq) {
                            nearestDistSq = distSq;
                            nearestBrickPos = brickTransform->position;
                            foundBrick = true;
                        }
                    }
                }
                if (foundBrick && transform) {
                    const Vec2 desired = normalized(nearestBrickPos - transform->position);
                    const Vec2 current = normalized(value);
                    value = normalized(current * 0.78F + desired * 0.22F) * targetSpeed;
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

    // 单球逼近底线时触发底部柔和警戒微光
    const float dangerStartY = gameState->dynamicPaddleY - 140.0F;
    const float targetDanger = (ballEntities.size() == 1U && lowestBallY > dangerStartY)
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
    static thread_local std::vector<Vec2> pendingBombs;
    pendingBombs.clear();

    const std::size_t activeBalls = std::max<std::size_t>(1U, registry.pool<Ball>().entities().size());
    const float stormScale = 1.0F / std::sqrt(std::max(1.0F, static_cast<float>(activeBalls) * 0.22F));

    CollisionEvent event{};
    while (queue.pop(event)) {
        if (gameState->phase != Phase::Playing || !registry.has<Ball>(event.entityA)) continue;
        if (auto* ball = registry.get<Ball>(event.entityA)) {
            ball->flash = 0.72F;
        }
        if (auto* brick = registry.get<Brick>(event.entityB)) {
            if (brick->hitPoints <= 0) continue;
            gameState->stallSeconds = 0.0F;
            --brick->hitPoints;

            const BrickVisual visual = resolveBrickVisual(gameState->palette, *brick, gameState->level);
            if (brick->hitPoints > 0) {
                gameState->score += 35U;
                brick->hitFlash = 1.0F;
                spawnGlassParticles(*gameState, event.point, visual.color, visual.accentColor, 4, 0.90F, 1.0F);
                // 装甲砖逐级上升清脆陶瓷敲击音（3->2: 740Hz, 2->1: 880Hz）
                const float armorPitch = brick->hitPoints >= 2 ? 739.99F : 880.00F;
                pushAudio(context, armorPitch, 0.14F * stormScale, 0.10F, AudioTimbre::Ceramic, event.point.x);
                ++gameState->hapticSequence;
                gameState->hapticStrength = 0.42F;
                continue;
            }

            ++gameState->combo;
            gameState->comboSeconds = 2.5F;
            const std::uint32_t multiplier = 1U + std::min(gameState->combo / 4U, 5U);
            gameState->score += brick->score * multiplier;
            if (gameState->remainingBricks > 0) --gameState->remainingBricks;

            // 每 15 连击激发一次全场柔光扫波
            const std::uint32_t milestone = gameState->combo / 15U;
            if (milestone > gameState->lastComboMilestone) {
                gameState->lastComboMilestone = milestone;
                addRipple(*gameState, event.point, 2.0F);
            } else if (activeBalls <= 8U) {
                addRipple(*gameState, event.point, 0.0F);
            }

            spawnGlassParticles(*gameState, event.point, visual.color, visual.accentColor, 6, 1.0F);

            if (brick->effect == BrickEffect::Armor) {
                // 装甲破壁双层确认音效
                pushAudio(context, 240.0F, 0.16F * stormScale, 0.16F, AudioTimbre::Impact, event.point.x, 120.0F);
                pushAudio(context, 880.0F, 0.13F * stormScale, 0.24F, AudioTimbre::Bell, event.point.x);
                addRipple(*gameState, event.point, 2.0F);
                ++gameState->hapticSequence;
                gameState->hapticStrength = 0.62F;
            } else if (brick->effect == BrickEffect::Split) {
                splitBall(context, event.entityA);
                ++gameState->hapticSequence;
                gameState->hapticStrength = 0.48F;
            } else if (brick->effect == BrickEffect::Enlarge) {
                if (auto* ball = registry.get<Ball>(event.entityA)) {
                    ball->enlargeSeconds = kEnlargeDurationSeconds;
                    setBallRadius(registry, event.entityA, enlargedBallRadiusForLevel(gameState->level));
                }
                addRipple(*gameState, event.point, 0.0F);
                pushAudio(context, 293.66F, 0.09F, 0.34F, AudioTimbre::Pad, event.point.x);
                pushAudio(context, 293.66F, 0.14F, 0.26F, AudioTimbre::Bell, event.point.x, 440.00F);
                ++gameState->hapticSequence;
                gameState->hapticStrength = 0.50F;
            } else if (brick->effect == BrickEffect::Bomb) {
                if (const auto* brickTransform = registry.get<Transform>(event.entityB)) {
                    pendingBombs.push_back(brickTransform->position);
                }
            }

            brick->hitPoints = -1;
            if (!pendingBombs.empty()) {
                detonateBombs(context, gameState, event.entityA, pendingBombs);
                pendingBombs.clear();
            }
        } else if (const auto* bumper = registry.get<Bumper>(event.entityB)) {
            gameState->score += bumper->score;
        }
    }
}

void brickCleanupSystem(EngineContext& context, float) {
    auto& registry = context.registry();
    static thread_local std::vector<Entity> destroyed;
    destroyed.clear();
    for (const Entity entity : registry.pool<Brick>().entities()) {
        if (const auto* brick = registry.get<Brick>(entity); brick && brick->hitPoints < 0) {
            destroyed.push_back(entity);
        }
    }
    for (const Entity entity : destroyed) registry.destroy(entity);
}

void roundSystem(EngineContext& context, float deltaSeconds) {
    auto* gameState = state(context);
    if (!gameState) return;
    auto& registry = context.registry();

    gameState->visualTime += deltaSeconds;
    gameState->worldAgeSeconds += deltaSeconds;
    gameState->overlayDim += (gameState->targetOverlayDim - gameState->overlayDim) * std::min(1.0F, deltaSeconds * 11.0F);
    // 2D / 2.5D / 3D 视角丝滑弹簧过渡
    const float targetPersp = gameState->viewMode == 0U ? 0.0F : (gameState->viewMode == 1U ? 0.22F : 1.0F);
    const float targetRelief = gameState->viewMode == 0U ? 0.0F : (gameState->viewMode == 1U ? 0.65F : 1.0F);
    const float viewLerp = std::min(1.0F, deltaSeconds * 9.0F);
    gameState->perspectiveAmount += (targetPersp - gameState->perspectiveAmount) * viewLerp;
    gameState->reliefAmount += (targetRelief - gameState->reliefAmount) * viewLerp;
    gameState->audioCooldown = std::max(0.0F, gameState->audioCooldown - deltaSeconds);
    gameState->wallAudioCooldown = std::max(0.0F, gameState->wallAudioCooldown - deltaSeconds);
    gameState->hapticCooldown = std::max(0.0F, gameState->hapticCooldown - deltaSeconds);

    // 推进延迟和弦音序器（+3 分裂琶音、过关 Dmaj9 琶音、失败温柔终止式）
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
                const float maxAge = rip.kind > 1.5F && rip.kind < 2.5F ? 0.85F : (rip.kind > 0.5F && rip.kind < 1.5F ? 0.68F : 0.44F);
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

        // 过关 Dmaj9 水晶琶音 + 柔光 Pad（第 8 关升级为全景荣耀号角）
        pushAudio(context, 293.66F, 0.09F, 1.15F, AudioTimbre::Pad, 360.0F);
        pushAudio(context, 587.33F, 0.14F, 0.48F, AudioTimbre::Bell, 140.0F);
        scheduleAudio(*gameState, 0.070F, 739.99F, 0.14F, 0.55F, AudioTimbre::Bell, 280.0F);
        scheduleAudio(*gameState, 0.140F, 880.00F, 0.15F, 0.65F, AudioTimbre::Bell, 420.0F);
        scheduleAudio(*gameState, 0.210F, 1108.73F, 0.14F, 0.78F, AudioTimbre::Bell, 540.0F);
        scheduleAudio(*gameState, 0.280F, 1318.51F, 0.15F, 0.96F, AudioTimbre::Bell, 620.0F);
        if (gameState->level >= kMaxSelectableLevel) {
            scheduleAudio(*gameState, 0.380F, 1479.98F, 0.16F, 1.10F, AudioTimbre::Marimba, 360.0F);
        }
        spawnGlassParticles(*gameState, {360.0F, 520.0F}, gameState->palette.primaryContainer, gameState->palette.tertiaryContainer, 28, 1.35F, 1.0F);
        return;
    }

    static thread_local std::vector<Entity> survivors;
    static thread_local std::vector<Entity> lost;
    survivors.clear();
    lost.clear();
    for (const Entity entity : registry.pool<Ball>().entities()) {
        const auto* transform = registry.get<Transform>(entity);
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
        // 温润柔和下行终止式（维持解压而非挫败感）
        pushAudio(context, 440.00F, 0.12F, 0.42F, AudioTimbre::Pad, 300.0F);
        scheduleAudio(*gameState, 0.14F, 392.00F, 0.12F, 0.44F, AudioTimbre::Pad, 340.0F);
        scheduleAudio(*gameState, 0.28F, 369.99F, 0.12F, 0.48F, AudioTimbre::Pad, 380.0F);
        scheduleAudio(*gameState, 0.44F, 293.66F, 0.13F, 0.72F, AudioTimbre::Pad, 360.0F);
        ++gameState->hapticSequence;
        gameState->hapticStrength = 0.75F;
    } else {
        // 丢命柔和下行双音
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
    const std::size_t activeBalls = std::max<std::size_t>(1U, registry.pool<Ball>().entities().size());
    const float stormAttenuation = 1.0F / std::sqrt(std::max(1.0F, static_cast<float>(activeBalls) * 0.25F));
    const float dynamicCooldown = activeBalls >= 16U ? 0.028F : (activeBalls >= 6U ? 0.034F : 0.042F);

    CollisionEvent event{};
    while (queue.pop(event)) {
        if (gameState->phase != Phase::Playing || event.impulse < 10.0F) continue;
        // 挡板已有专属弹性低音，此处跳过避免重复叠加
        if (event.entityB == gameState->paddle) continue;

        const bool isBrick = registry.has<Brick>(event.entityB);
        if (isBrick) {
            if (gameState->audioCooldown > 0.0F) continue;
            const std::size_t idx = gameState->combo % kPentatonicScale.size();
            const float octaveLift = gameState->combo >= 16U ? 1.5F : 1.0F;
            const float freq = std::min(2200.0F, kPentatonicScale[idx] * octaveLift);
            const float baseAmp = std::clamp(0.09F + event.impulse * 0.00028F, 0.09F, 0.21F);
            const float amp = baseAmp * stormAttenuation;
            pushAudio(context, freq, amp, 0.22F, AudioTimbre::Marimba, event.point.x);
            if (gameState->combo >= 12U && (gameState->combo % 3U == 0U)) {
                pushAudio(context, std::min(3200.0F, freq * 2.0F), amp * 0.34F, 0.26F, AudioTimbre::Bell, event.point.x);
            }
            gameState->audioCooldown = dynamicCooldown;
        } else {
            // 墙面反弹：极轻玻璃轻触，不喧宾夺主
            if (gameState->wallAudioCooldown > 0.0F) continue;
            pushAudio(context, 1960.0F, 0.045F * stormAttenuation, 0.042F, AudioTimbre::Tick, event.point.x);
            gameState->wallAudioCooldown = 0.075F;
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
        ++gameState->hapticSequence;
        gameState->hapticStrength = std::clamp(event.impulse / 950.0F, 0.14F, 0.52F);
        gameState->hapticCooldown = 0.065F;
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
        camera.trauma = std::min(0.85F, camera.trauma + event.impulse * 0.00022F);
    }
    camera.trauma = std::max(0.0F, camera.trauma - deltaSeconds * 3.2F);
    const float magnitude = camera.trauma * camera.trauma * 2.6F;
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
    scene->dangerPulse = gameState->dangerPulse;
    scene->winProgress = gameState->winProgress;
    scene->fastForward = gameState->fastForward ? 1.0F : 0.0F;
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

    // 活跃涟漪
    std::uint32_t ripCount = 0;
    for (const auto& rip : gameState->ripples) {
        if (rip.ageSeconds >= 0.0F && ripCount < Pinball3DScene::kMaxRipples) {
            scene->ripples[ripCount++] = rip;
        }
    }
    scene->rippleCount = ripCount;

    // 1. 砖块 + 建筑墙 + 3D 悬浮挡板
    scene->bricks.clear();
    const float age = gameState->worldAgeSeconds;
    for (const Entity entity : registry.pool<BorderBlock>().entities()) {
        const auto* block = registry.get<BorderBlock>(entity);
        const auto* transform = registry.get<Transform>(entity);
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

    for (const Entity entity : registry.pool<Brick>().entities()) {
        const auto* brick = registry.get<Brick>(entity);
        const auto* transform = registry.get<Transform>(entity);
        if (!brick || !transform || brick->hitPoints <= 0) continue;
        const float t = std::clamp((age - brick->appearDelay) * 5.2F, 0.0F, 1.0F);
        const float appear = t * t * (3.0F - 2.0F * t);
        const BrickVisual visual = resolveBrickVisual(pal, *brick, gameState->level);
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

    if (const auto* paddleTransform = registry.get<Transform>(gameState->paddle)) {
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

    // 2. 弹球与流体彗尾（满屏风暴自适应控量）
    scene->balls.clear();
    scene->trails.clear();
    const auto& ballEntities = registry.pool<Ball>().entities();
    const std::size_t ballCount = ballEntities.size();
    const std::size_t maxSegsPerBall = ballCount <= 8U ? 5U : (ballCount <= 24U ? 3U : 2U);

    for (const Entity entity : ballEntities) {
        const auto* ball = registry.get<Ball>(entity);
        const auto* transform = registry.get<Transform>(entity);
        const auto* velocity = registry.get<Velocity>(entity);
        const auto* collider = registry.get<CircleCollider>(entity);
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

        if (!ball->attached && ball->trailCount >= 2U && scene->trails.size() < kMaxTotalTrails) {
            const std::size_t available = static_cast<std::size_t>(ball->trailCount - 1U);
            const std::size_t segs = std::min(available, maxSegsPerBall);
            const std::size_t startIdx = static_cast<std::size_t>(ball->trailCount) - 1U - segs;
            for (std::size_t k = 0; k < segs && scene->trails.size() < kMaxTotalTrails; ++k) {
                const Vec2& p0 = ball->trail[startIdx + k];
                const Vec2& p1 = (k + 1U == segs) ? transform->position : ball->trail[startIdx + k + 1U];
                const float frac = static_cast<float>(k + 1U) / static_cast<float>(segs);
                PinballTrail3D tr{};
                tr.x0 = p0.x;
                tr.y0 = p0.y;
                tr.x1 = p1.x;
                tr.y1 = p1.y;
                tr.radius = collider->radius * (0.34F + 0.56F * frac);
                tr.alpha = frac * (enlarged ? 0.92F : 0.78F);
                tr.color = gameState->combo >= 12U
                    ? mixColor(bCol, pal.tertiaryContainer, 0.42F)
                    : bCol;
                scene->trails.push_back(tr);
            }
        }
    }

    // 3. 切面玻璃碎屑 & 光学星芒粒子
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
        (gameState->remainingBricks <= 12U || gameState->stallSeconds >= 4.5F)) ? 1U : 0U;
    snapshot.floats[0] = gameState->comboSeconds / 2.5F;
    snapshot.floats[1] = enlargeSeconds;

    if (gameState->hasPublishedSnapshot && snapshotEquals(snapshot, gameState->lastPublishedSnapshot)) return;
    gameState->lastPublishedSnapshot = snapshot;
    gameState->hasPublishedSnapshot = true;
    context.snapshots().publish(snapshot);
}

}  // namespace onebox::pinball
