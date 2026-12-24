#include "onebox/particles/ParticleSystem.hpp"

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <vector>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"

namespace onebox {

namespace {

inline constexpr std::size_t kMaxParticles = 280;
inline constexpr int kSparksPerHit = 6;

float random(std::uint32_t& state) {
    state ^= state << 13U;
    state ^= state >> 17U;
    state ^= state << 5U;
    return static_cast<float>(state & 0xFFFFFFU) / static_cast<float>(0x1000000U);
}

void spawnSparks(EngineContext& context, const CollisionEvent& event, std::uint32_t& randomState) {
    auto& registry = context.registry();
    auto& particles = registry.pool<Particle>();
    if (particles.entities().size() >= kMaxParticles) return;

    const auto* renderB = registry.get<GlowRender>(event.entityB);
    const GlowRender* sourceRender = renderB;
    if (!sourceRender) {
        // 仅当被撞击对象仍是存活的隐形墙体碰撞体时，借用撞击体颜色补火花；
        // 已被游戏系统销毁的砖块（已自行发射碎裂粒子）直接跳过。
        if (!registry.has<BoxCollider>(event.entityB)) return;
        sourceRender = registry.get<GlowRender>(event.entityA);
        if (!sourceRender) return;
    }
    const std::array<float, 4> color = sourceRender->accentColor[3] > 0.01F
        ? sourceRender->accentColor
        : sourceRender->color;
    const int budget = static_cast<int>(std::min<std::size_t>(
        kSparksPerHit,
        kMaxParticles - particles.entities().size()
    ));
    for (int index = 0; index < budget; ++index) {
        const float angle = random(randomState) * 6.2831853F;
        const float speed = 75.0F + random(randomState) * 210.0F;
        const float lifetime = 0.18F + random(randomState) * 0.26F;
        const float size = 3.0F + random(randomState) * 4.5F;
        const Entity particle = registry.create();
        registry.add<Transform>(particle).position = event.point;
        registry.add<Velocity>(particle).value = {std::cos(angle) * speed, std::sin(angle) * speed};
        auto& glow = registry.add<GlowRender>(particle);
        glow.shape = SdfShape::Circle;
        glow.size = {size, size};
        glow.color = color;
        glow.emissive = 0.22F;
        particles.add(particle, lifetime, lifetime);
    }
}

}  // namespace

void particleSystem(EngineContext& context, float deltaSeconds) {
    auto& queue = context.events().subscribe<ParticleSystemTag>();
    CollisionEvent event{};
    std::uint32_t randomState = static_cast<std::uint32_t>(context.elapsedSeconds * 1000000.0F) | 1U;
    while (queue.pop(event)) {
        if (event.impulse > 16.0F) spawnSparks(context, event, randomState);
    }

    auto& registry = context.registry();
    auto& particles = registry.pool<Particle>();
    if (particles.empty()) return;

    static thread_local std::vector<Entity> expired;
    expired.clear();
    const float drag = std::max(0.0F, 1.0F - 3.4F * deltaSeconds);
    for (const Entity entity : particles.entities()) {
        auto* particle = particles.get(entity);
        particle->remaining -= deltaSeconds;
        if (particle->remaining <= 0.0F) {
            expired.push_back(entity);
            continue;
        }
        if (auto* velocity = registry.get<Velocity>(entity)) {
            velocity->value = velocity->value * drag;
            if (auto* transform = registry.get<Transform>(entity)) {
                transform->position += velocity->value * deltaSeconds;
            }
        }
        if (auto* render = registry.get<GlowRender>(entity)) {
            const float lifeRatio = std::clamp(particle->remaining / particle->lifetime, 0.0F, 1.0F);
            render->color[3] = lifeRatio * 0.9F;
        }
    }
    for (const Entity entity : expired) registry.destroy(entity);
}

}  // namespace onebox
