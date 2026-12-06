#include "PinballSystems.hpp"

#include <algorithm>
#include <array>
#include <cmath>
#include <vector>

namespace onebox::pinball {
namespace {

inline constexpr std::size_t kMaxPinballParticles = 260;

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

void spawnBrickParticles(
    EngineContext& context,
    Vec2 origin,
    const std::array<float, 4>& color,
    const std::array<float, 4>& accentColor,
    int count,
    float speedScale = 1.0F
) {
    auto& registry = context.registry();
    auto& particles = registry.pool<Particle>();
    if (particles.entities().size() >= kMaxPinballParticles) return;

    const int budget = static_cast<int>(std::min<std::size_t>(
        static_cast<std::size_t>(count),
        kMaxPinballParticles - particles.entities().size()
    ));
    const bool hasAccent = accentColor[3] > 0.01F;
    const std::array<float, 4> blendedSpark = hasAccent ? mixColor(color, accentColor, 0.48F) : color;
    std::uint32_t rng = static_cast<std::uint32_t>(
        context.elapsedSeconds * 1000000.0F + origin.x * 37.0F + origin.y * 91.0F
    ) | 1U;
    for (int i = 0; i < budget; ++i) {
        const float angle = nextRand(rng) * 6.2831853F;
        const float speed = (80.0F + nextRand(rng) * 220.0F) * speedScale;
        const float lifetime = 0.20F + nextRand(rng) * 0.24F;
        const float size = (3.4F + nextRand(rng) * 4.4F) * (speedScale > 1.1F ? 1.25F : 1.0F);
        const Entity particle = registry.create();
        registry.add<Transform>(particle).position = origin;
        registry.add<Velocity>(particle).value = {std::cos(angle) * speed, std::sin(angle) * speed};
        auto& glow = registry.add<GlowRender>(particle);
        glow.shape = SdfShape::Circle;
        glow.size = {size, size};
        glow.color = (hasAccent && (i % 3 == 0)) ? accentColor : blendedSpark;
        glow.color[3] = 0.92F;
        glow.accentColor = glow.color;
        glow.emissive = 0.12F;
        particles.add(particle, lifetime, lifetime);
    }
}

void setBallVisual(
    Registry& registry,
    Entity entity,
    const PinballPalette& palette,
    float radius,
    bool enlarged
) {
    if (auto* collider = registry.get<CircleCollider>(entity)) collider->radius = radius;
    if (auto* render = registry.get<GlowRender>(entity)) {
        render->size = {radius * 2.0F, radius * 2.0F};
        render->color = enlarged ? palette.enlargedBall : palette.ball;
        render->accentColor = enlarged ? palette.onTertiaryContainer : palette.onPrimaryContainer;
    }
}

Vec2 rotated(const Vec2& value, float angle) {
    const float cosine = std::cos(angle);
    const float sine = std::sin(angle);
    return {value.x * cosine - value.y * sine, value.x * sine + value.y * cosine};
}

float targetSpeedForLevel(std::uint32_t level, bool endgameBoost = false) {
    const float base = 560.0F + std::min(level, 10U) * 20.0F;
    return endgameBoost ? base * 1.12F : base;
}

void splitBall(EngineContext& context, Entity source) {
    auto& registry = context.registry();
    const auto* gameState = state(context);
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
        spawnBrickParticles(
            context,
            center,
            gameState->palette.errorContainer,
            gameState->palette.errorInk,
            14,
            1.35F
        );
        context.audioEvents().push({196.0F, 0.24F, 0.18F});
        ++gameState->hapticSequence;
        gameState->hapticStrength = 0.72F;
        for (auto& camera : registry.pool<Camera2D>().values()) {
            camera.trauma = std::min(0.85F, camera.trauma + 0.28F);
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
                if (auto* render = registry.get<GlowRender>(candidate)) {
                    const BrickVisual visual = resolveBrickVisual(gameState->palette, *targetBrick, gameState->level);
                    render->color = visual.color;
                    render->accentColor = visual.accentColor;
                    render->shape = resolveBrickShape(*targetBrick);
                }
                continue;
            }

            ++gameState->combo;
            gameState->comboSeconds = 2.5F;
            const std::uint32_t multiplier = 1U + std::min(gameState->combo / 4U, 5U);
            gameState->score += targetBrick->score * multiplier;
            if (gameState->remainingBricks > 0) --gameState->remainingBricks;

            if (const auto* render = registry.get<GlowRender>(candidate)) {
                spawnBrickParticles(
                    context,
                    targetTransform->position,
                    render->color,
                    render->accentColor,
                    4,
                    1.05F
                );
            }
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

}  // namespace

PinballState* state(EngineContext& context) {
    auto& states = context.registry().pool<PinballState>();
    return states.empty() ? nullptr : &states.front();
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
            // 每关围绕首页卡片四色（Primary / Secondary / Tertiary / Neutral）与柔和 error 色阶做差异化编排
            const std::uint32_t slot = level == 0U ? 0U : ((level - 1U) % 8U);
            BrickVisual v0{palette.primaryContainer, palette.onPrimaryContainer};
            BrickVisual v1{palette.neutralContainer, palette.onNeutralContainer};
            BrickVisual v2{
                mixColor(palette.primaryContainer, palette.secondaryContainer, 0.55F),
                palette.onSecondaryContainer,
            };

            switch (slot) {
                case 0U:  // 第 1 关：首页卡片织锦（主色柔蓝 × 中性云灰 × 雾蓝灰，配柔紫红分裂与珊瑚炸弹）
                    break;
                case 1U:  // 第 2 关：静谧蓝雾庭院（主色柔蓝渐变到浅云与次级蓝灰）
                    v0 = {palette.primaryContainer, palette.onPrimaryContainer};
                    v1 = {mixColor(palette.primaryContainer, palette.neutralContainer, 0.48F), palette.onPrimaryContainer};
                    v2 = {palette.secondaryContainer, palette.onSecondaryContainer};
                    break;
                case 2U:  // 第 3 关：绯紫拱门（柔粉雾 × 云灰 × 主色蓝）
                    v0 = {mixColor(palette.tertiaryContainer, palette.neutralContainer, 0.38F), palette.onTertiaryContainer};
                    v1 = {palette.neutralContainer, palette.onNeutralContainer};
                    v2 = {palette.primaryContainer, palette.onPrimaryContainer};
                    break;
                case 3U:  // 第 4 关：双锁人字纹（主色柔蓝 × 云灰亮带 × 紫蓝柔带）
                    v0 = {palette.primaryContainer, palette.onPrimaryContainer};
                    v1 = {palette.neutralContainer, palette.onNeutralContainer};
                    v2 = {mixColor(palette.primaryContainer, palette.tertiaryContainer, 0.38F), palette.onTertiaryContainer};
                    break;
                case 4U:  // 第 5 关：拼色迷宫 Bento 格子（云灰 × 主色柔蓝 × 雾蓝）
                    v0 = {palette.primaryContainer, palette.onPrimaryContainer};
                    v1 = {palette.neutralContainer, palette.onNeutralContainer};
                    v2 = {mixColor(palette.secondaryContainer, palette.primaryContainer, 0.42F), palette.onSecondaryContainer};
                    break;
                case 5U:  // 第 6 关：三叉菱环（珠光雾 × 主色蓝 × 鸢尾紫蓝）
                    v0 = {palette.primaryContainer, palette.onPrimaryContainer};
                    v1 = {mixColor(palette.neutralContainer, palette.primaryContainer, 0.28F), palette.onNeutralContainer};
                    v2 = {mixColor(palette.tertiaryContainer, palette.primaryContainer, 0.45F), palette.onTertiaryContainer};
                    break;
                case 6U:  // 第 7 关：环形核心堡垒（柔珊瑚云 × 主色柔蓝 × 中性云灰）
                    v0 = {palette.primaryContainer, palette.onPrimaryContainer};
                    v1 = {mixColor(palette.errorContainer, palette.neutralContainer, 0.46F), palette.onErrorContainer};
                    v2 = {palette.neutralContainer, palette.onNeutralContainer};
                    break;
                default:  // 第 8 关：双城终章（鸢尾紫蓝 × 主色柔蓝 × 中性银云）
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

SdfShape resolveBrickShape(const Brick& brick) {
    if (brick.effect == BrickEffect::Split) return SdfShape::SplitBrick;
    if (brick.effect == BrickEffect::Enlarge) return SdfShape::EnlargeBrick;
    if (brick.effect == BrickEffect::Bomb) return SdfShape::BombBrick;
    if (brick.effect == BrickEffect::Armor && brick.hitPoints >= 2) return SdfShape::ArmorBrick;
    if (brick.maxHitPoints > 1 && brick.hitPoints >= 2) return SdfShape::ArmorBrick;
    return SdfShape::RoundedBox;
}

Entity addBall(EngineContext& context, Vec2 position, Vec2 velocity, float enlargeSeconds) {
    auto& registry = context.registry();
    const auto* gameState = state(context);
    const std::uint32_t level = gameState ? gameState->level : 1U;
    const bool enlarged = enlargeSeconds > 0.0F;
    const float radius = enlarged
        ? enlargedBallRadiusForLevel(level)
        : defaultBallRadiusForLevel(level);
    const Entity ball = registry.create();
    registry.add<Transform>(ball).position = position;
    auto& body = registry.add<RigidBody>(ball);
    body.dynamic = length(velocity) > 0.001F;
    body.gravityScale = 0.28F;
    registry.add<Velocity>(ball).value = velocity;
    auto& collider = registry.add<CircleCollider>(ball);
    collider.radius = radius;
    collider.restitution = 0.99F;
    collider.layer = 1;
    registry.add<Ball>(ball) = {!body.dynamic, enlargeSeconds};
    const PinballPalette fallbackPalette{};
    const auto& palette = gameState ? gameState->palette : fallbackPalette;
    auto& render = registry.add<GlowRender>(ball);
    render.size = {radius * 2.0F, radius * 2.0F};
    render.color = enlarged ? palette.enlargedBall : palette.ball;
    render.accentColor = enlarged ? palette.onTertiaryContainer : palette.onPrimaryContainer;
    render.emissive = 0.08F;
    render.sphericalShading = 1.0F;
    return ball;
}

void applyPalette(EngineContext& context) {
    auto* gameState = state(context);
    if (!gameState) return;
    auto& registry = context.registry();
    const auto& palette = gameState->palette;
    for (const Entity entity : registry.pool<Brick>().entities()) {
        const auto* brick = registry.get<Brick>(entity);
        auto* render = registry.get<GlowRender>(entity);
        if (!brick || !render) continue;
        const BrickVisual visual = resolveBrickVisual(palette, *brick, gameState->level);
        render->color = visual.color;
        render->accentColor = visual.accentColor;
        render->shape = resolveBrickShape(*brick);
    }
    for (const Entity entity : registry.pool<BorderTag>().entities()) {
        if (auto* render = registry.get<GlowRender>(entity)) {
            render->color = palette.border;
            render->accentColor = palette.borderInk;
        }
    }
    for (const Entity entity : registry.pool<Bumper>().entities()) {
        if (auto* render = registry.get<GlowRender>(entity)) {
            render->color = palette.secondaryContainer;
            render->accentColor = palette.onSecondaryContainer;
        }
    }
    for (const Entity entity : registry.pool<Ball>().entities()) {
        const auto* ball = registry.get<Ball>(entity);
        const bool enlarged = ball && ball->enlargeSeconds > 0.0F;
        if (auto* render = registry.get<GlowRender>(entity)) {
            render->color = enlarged ? palette.enlargedBall : palette.ball;
            render->accentColor = enlarged ? palette.onTertiaryContainer : palette.onPrimaryContainer;
        }
    }
    for (std::size_t i = 0; i < gameState->aimDots.size(); ++i) {
        if (auto* render = registry.get<GlowRender>(gameState->aimDots[i])) {
            const float alpha = render->color[3];
            render->color = palette.ball;
            render->color[3] = alpha;
            render->accentColor = palette.onPrimaryContainer;
        }
    }
    if (auto* render = registry.get<GlowRender>(gameState->paddle)) {
        render->color = palette.paddle;
        render->accentColor = palette.onSecondaryContainer;
    }
    for (auto& camera : registry.pool<Camera2D>().values()) {
        camera.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        camera.toneMappingExposure = 0.0F;
        camera.bloomStrength = 0.0F;
        camera.additiveBlending = false;
        camera.alignWorldToTop = false;
        camera.fillViewport = false;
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
    const float ballRadius = defaultBallRadiusForLevel(gameState->level);
    const float restOffset = ballRadius + 16.0F;
    if (!registry.has<Ball>(gameState->ball)) {
        gameState->ball = addBall(context, {360.0F, kPaddleY - restOffset}, {});
    }
    static thread_local std::vector<Entity> extraBalls;
    extraBalls.clear();
    for (const Entity entity : registry.pool<Ball>().entities()) {
        if (entity != gameState->ball) extraBalls.push_back(entity);
    }
    for (const Entity entity : extraBalls) registry.destroy(entity);

    const auto* paddle = registry.get<Transform>(gameState->paddle);
    if (auto* transform = registry.get<Transform>(gameState->ball)) {
        transform->position = {
            paddle ? paddle->position.x : 360.0F,
            paddle ? paddle->position.y - restOffset : (kPaddleY - restOffset),
        };
    }
    if (auto* velocity = registry.get<Velocity>(gameState->ball)) velocity->value = {};
    if (auto* body = registry.get<RigidBody>(gameState->ball)) body->dynamic = false;
    if (auto* ball = registry.get<Ball>(gameState->ball)) *ball = {};
    setBallVisual(registry, gameState->ball, gameState->palette, ballRadius, /*enlarged=*/false);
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
    paddle->position.x = std::clamp(gameState->paddleTargetX, margin, kWorldWidth - margin);
    if (paddleVelocity && deltaSeconds > 0.0001F) {
        paddleVelocity->value = {(paddle->position.x - previousX) / deltaSeconds, 0.0F};
    }
    const auto* ball = registry.get<Ball>(gameState->ball);
    if (ball && ball->attached) {
        const float restOffset = defaultBallRadiusForLevel(gameState->level) + 16.0F;
        if (auto* transform = registry.get<Transform>(gameState->ball)) {
            transform->position = {paddle->position.x, paddle->position.y - restOffset};
        }
    }
}

void aimPreviewSystem(EngineContext& context, float) {
    auto* gameState = state(context);
    if (!gameState) return;
    auto& registry = context.registry();
    const bool showAim = gameState->phase == Phase::Ready && !gameState->awaitingInitialStart;
    const auto* ballTransform = registry.get<Transform>(gameState->ball);
    if (!showAim || !ballTransform) {
        for (const Entity dotEntity : gameState->aimDots) {
            if (auto* render = registry.get<GlowRender>(dotEntity)) render->color[3] = 0.0F;
        }
        return;
    }

    Vec2 cursor = ballTransform->position;
    Vec2 dir{std::sin(gameState->aimAngle), -std::cos(gameState->aimAngle)};
    constexpr float stepLength = 28.0F;
    constexpr float minX = 18.0F;
    constexpr float maxX = kWorldWidth - 18.0F;
    bool blocked = false;

    for (std::size_t i = 0; i < gameState->aimDots.size(); ++i) {
        const Entity dotEntity = gameState->aimDots[i];
        if (blocked) {
            if (auto* render = registry.get<GlowRender>(dotEntity)) render->color[3] = 0.0F;
            continue;
        }
        cursor = cursor + dir * stepLength;
        if (cursor.x < minX) {
            cursor.x = minX + (minX - cursor.x);
            dir.x = -dir.x;
        } else if (cursor.x > maxX) {
            cursor.x = maxX - (cursor.x - maxX);
            dir.x = -dir.x;
        }
        if (cursor.y <= kPlayfieldTopY + 10.0F || pointHitsStaticObstacle(context, gameState, cursor)) {
            blocked = true;
        }
        if (auto* transform = registry.get<Transform>(dotEntity)) {
            transform->position = cursor;
        }
        if (auto* render = registry.get<GlowRender>(dotEntity)) {
            const float progress = static_cast<float>(i) / static_cast<float>(gameState->aimDots.size());
            const float dotDiameter = 7.6F - progress * 2.8F;
            render->size = {dotDiameter, dotDiameter};
            render->color = gameState->palette.ball;
            render->color[3] = (cursor.y > kPlayfieldTopY + 6.0F) ? (0.78F * (1.0F - progress * 0.72F)) : 0.0F;
        }
    }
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
    const float speed = targetSpeedForLevel(gameState->level, endgameBoost);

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

        if (event.normal.y <= -0.35F) {
            const float hitRatio = std::clamp(
                (ballTransform->position.x - paddleTransform->position.x) / halfWidth,
                -1.0F,
                1.0F
            );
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

    const float targetSpeed = targetSpeedForLevel(gameState->level, endgameAssist);
    const float defaultRadius = defaultBallRadiusForLevel(gameState->level);
    constexpr float minVerticalSpeed = 118.0F;

    std::size_t index = 0;
    for (const Entity entity : ballEntities) {
        auto* ball = registry.get<Ball>(entity);
        if (ball && ball->enlargeSeconds > 0.0F) {
            ball->enlargeSeconds = std::max(0.0F, ball->enlargeSeconds - deltaSeconds);
            if (ball->enlargeSeconds == 0.0F) {
                setBallVisual(registry, entity, gameState->palette, defaultRadius, /*enlarged=*/false);
            }
        }
        auto* velocity = registry.get<Velocity>(entity);
        if (!velocity || length(velocity->value) < 0.001F) continue;
        Vec2 value = velocity->value;
        if (applyAntiStall) {
            if (endgameAssist) {
                const auto* ballTransform = registry.get<Transform>(entity);
                Vec2 nearestBrickPos{};
                float nearestDistSq = 1e12F;
                bool foundBrick = false;
                if (ballTransform) {
                    for (const Entity brickEntity : registry.pool<Brick>().entities()) {
                        const auto* brick = registry.get<Brick>(brickEntity);
                        const auto* brickTransform = registry.get<Transform>(brickEntity);
                        if (!brick || brick->hitPoints <= 0 || !brickTransform) continue;
                        const Vec2 diff = brickTransform->position - ballTransform->position;
                        const float distSq = dot(diff, diff);
                        if (distSq < nearestDistSq) {
                            nearestDistSq = distSq;
                            nearestBrickPos = brickTransform->position;
                            foundBrick = true;
                        }
                    }
                }
                if (foundBrick && ballTransform) {
                    const Vec2 desired = normalized(nearestBrickPos - ballTransform->position);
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

    CollisionEvent event{};
    while (queue.pop(event)) {
        if (gameState->phase != Phase::Playing || !registry.has<Ball>(event.entityA)) continue;
        if (auto* brick = registry.get<Brick>(event.entityB)) {
            if (brick->hitPoints <= 0) continue;
            gameState->stallSeconds = 0.0F;
            --brick->hitPoints;
            if (brick->hitPoints > 0) {
                gameState->score += 35U;
                if (auto* render = registry.get<GlowRender>(event.entityB)) {
                    const BrickVisual visual = resolveBrickVisual(gameState->palette, *brick, gameState->level);
                    render->color = visual.color;
                    render->accentColor = visual.accentColor;
                    render->shape = resolveBrickShape(*brick);
                    spawnBrickParticles(context, event.point, render->color, render->accentColor, 3, 0.85F);
                }
                continue;
            }

            ++gameState->combo;
            gameState->comboSeconds = 2.5F;
            const std::uint32_t multiplier = 1U + std::min(gameState->combo / 4U, 5U);
            gameState->score += brick->score * multiplier;
            if (gameState->remainingBricks > 0) --gameState->remainingBricks;

            if (const auto* render = registry.get<GlowRender>(event.entityB)) {
                spawnBrickParticles(context, event.point, render->color, render->accentColor, 6, 1.0F);
            }

            if (brick->effect == BrickEffect::Split) {
                splitBall(context, event.entityA);
            } else if (brick->effect == BrickEffect::Enlarge) {
                if (auto* ball = registry.get<Ball>(event.entityA)) {
                    ball->enlargeSeconds = kEnlargeDurationSeconds;
                    setBallVisual(
                        registry,
                        event.entityA,
                        gameState->palette,
                        enlargedBallRadiusForLevel(gameState->level),
                        /*enlarged=*/true
                    );
                }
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
    gameState->audioCooldown = std::max(0.0F, gameState->audioCooldown - deltaSeconds);
    if (gameState->phase != Phase::Playing) return;
    if (gameState->comboSeconds > 0.0F) {
        gameState->comboSeconds = std::max(0.0F, gameState->comboSeconds - deltaSeconds);
        if (gameState->comboSeconds == 0.0F) gameState->combo = 0;
    }
    if (gameState->remainingBricks == 0) {
        gameState->phase = Phase::LevelComplete;
        setAllBallsDynamic(registry, false);
        return;
    }

    static thread_local std::vector<Entity> survivors;
    static thread_local std::vector<Entity> lost;
    survivors.clear();
    lost.clear();
    for (const Entity entity : registry.pool<Ball>().entities()) {
        const auto* transform = registry.get<Transform>(entity);
        if (transform && transform->position.y < kWorldHeight + 36.0F) {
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
        if (auto* body = registry.get<RigidBody>(keeper)) body->dynamic = false;
    } else {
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
    CollisionEvent event{};
    while (queue.pop(event)) {
        if (gameState->phase != Phase::Playing || event.impulse < 12.0F || gameState->audioCooldown > 0.0F) continue;
        constexpr std::array<float, 6> scale{261.63F, 293.66F, 329.63F, 392.0F, 440.0F, 523.25F};
        const float octaveBoost = gameState->combo >= 12U ? 1.5F : 1.0F;
        const float frequency = scale[gameState->combo % scale.size()] * octaveBoost;
        const float amplitude = std::clamp(0.08F + event.impulse * 0.00035F, 0.08F, 0.28F);
        context.audioEvents().push({frequency, amplitude, 0.13F});
        gameState->audioCooldown = 0.042F;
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
        if (gameState->phase != Phase::Playing || event.impulse < 32.0F) continue;
        ++gameState->hapticSequence;
        gameState->hapticStrength = std::clamp(event.impulse / 750.0F, 0.15F, 1.0F);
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
        camera.trauma = std::min(0.85F, camera.trauma + event.impulse * 0.00028F);
    }
    camera.trauma = std::max(0.0F, camera.trauma - deltaSeconds * 3.0F);
    const float magnitude = camera.trauma * camera.trauma * 1.8F;
    camera.offset = {
        std::sin(context.elapsedSeconds * 71.0F) * magnitude,
        std::cos(context.elapsedSeconds * 59.0F) * magnitude,
    };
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
    snapshot.floats[0] = gameState->comboSeconds / 2.5F;
    snapshot.floats[1] = enlargeSeconds;

    if (gameState->hasPublishedSnapshot && snapshotEquals(snapshot, gameState->lastPublishedSnapshot)) return;
    gameState->lastPublishedSnapshot = snapshot;
    gameState->hasPublishedSnapshot = true;
    context.snapshots().publish(snapshot);
}

}  // namespace onebox::pinball
