#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::mysterybox {
namespace {

constexpr float kTwoPi = 6.28318530718F;
constexpr float kDefaultPitchRad = 0.24F;

enum class MysteryBoxCommand : std::uint32_t {
    // float[13]: primary(3), secondary(3), tertiary(3), surface(3), isDark
    SetTheme = 301,
    // float[6]: heroCenterX, heroCenterY, heroRadius, chargeLevel, lidOpenTarget, rewardGlow
    SetStageState = 302,
    // float[3]: normX, normY(from bottom), strength
    TriggerRipple = 303,
    // float[2]: staticMode(0/1), paused(0/1)
    SetPlayback = 304,
    // float[2]: deltaYawRad, deltaPitchRad
    OrbitDelta = 305,
    // float[1]: rewardGlow (0 = normal discovery, 1 = points reward burst)
    TriggerOpenBurst = 306,
};

struct Rgb {
    float r = 0.0F;
    float g = 0.0F;
    float b = 0.0F;
};

Rgb mixRgb(const Rgb& a, const Rgb& b, float t) {
    return {
        a.r + (b.r - a.r) * t,
        a.g + (b.g - a.g) * t,
        a.b + (b.b - a.b) * t,
    };
}

float hash01(std::uint32_t x) {
    x ^= x >> 16U;
    x *= 0x7FEB352DU;
    x ^= x >> 15U;
    x *= 0x846CA68BU;
    x ^= x >> 16U;
    return static_cast<float>(x & 0x00FFFFFFU) / 16777215.0F;
}

struct ParticleSim {
    float x = 0.0F;
    float y = 0.0F;
    float vx = 0.0F;
    float vy = 0.0F;
    float depth = 0.5F;
    float phase = 0.0F;
    float rot = 0.0F;
    float spin = 0.0F;
    float baseSize = 0.016F;
    float kind = 0.0F;
    float tintMix = 0.0F;
};

struct RippleSim {
    float x = 0.5F;
    float y = 0.5F;
    float age = -1.0F;
    float strength = 0.0F;
};

struct MysteryBoxState {
    bool paused = false;
    bool staticMode = false;
    bool staticFrameRendered = false;

    float time = 0.0F;
    float yawRad = -0.35F;
    float yawVelocity = 0.45F;
    float pitchRad = kDefaultPitchRad;
    float orbitCooldown = 0.0F;

    float lidOpen = 0.0F;
    float lidVelocity = 0.0F;
    float targetLidOpen = 0.0F;

    float squash = 0.0F;
    float squashVelocity = 0.0F;
    float chargeLevel = 0.0F;
    float targetChargeLevel = 0.0F;
    float pulseGlow = 0.0F;
    float rewardGlow = 0.0F;
    float targetRewardGlow = 0.0F;

    float heroCenterX = 0.50F;
    float heroCenterY = 0.54F;
    float heroRadius = 0.28F;
    float targetHeroCenterX = 0.50F;
    float targetHeroCenterY = 0.54F;
    float targetHeroRadius = 0.28F;

    Rgb primary{0.34F, 0.48F, 0.72F};
    Rgb secondary{0.48F, 0.54F, 0.68F};
    Rgb tertiary{0.84F, 0.62F, 0.34F};
    Rgb surface{0.96F, 0.96F, 0.98F};
    Rgb accent{0.86F, 0.66F, 0.32F};
    float isDark = 0.0F;

    Rgb targetPrimary{0.34F, 0.48F, 0.72F};
    Rgb targetSecondary{0.48F, 0.54F, 0.68F};
    Rgb targetTertiary{0.84F, 0.62F, 0.34F};
    Rgb targetSurface{0.96F, 0.96F, 0.98F};
    Rgb targetAccent{0.86F, 0.66F, 0.32F};
    float targetIsDark = 0.0F;
    bool themeInitialized = false;

    std::size_t nextRipple = 0;
    std::array<RippleSim, MysteryBox3DScene::kMaxRipples> ripples{};
    std::array<ParticleSim, MysteryBox3DScene::kMaxParticles> particles{};
};

void seedParticles(MysteryBoxState& st) {
    for (std::size_t i = 0; i < st.particles.size(); ++i) {
        auto& p = st.particles[i];
        const auto s = static_cast<std::uint32_t>(i * 7919U + 20261226U);
        p.x = hash01(s + 1U);
        p.y = hash01(s + 2U);
        p.depth = 0.28F + hash01(s + 3U) * 0.72F;
        p.phase = hash01(s + 4U) * kTwoPi;
        p.rot = hash01(s + 5U) * kTwoPi;
        p.spin = (hash01(s + 6U) - 0.5F) * 0.85F;
        p.tintMix = hash01(s + 7U);
        p.vx = (hash01(s + 8U) - 0.5F) * 0.016F;
        p.vy = 0.014F + p.depth * 0.020F;
        p.baseSize = 0.009F + p.depth * 0.015F;
        p.kind = (i % 4 == 0) ? 2.0F : ((i % 4 == 1) ? 1.0F : 0.0F);
    }
}

void spawnRipple(MysteryBoxState& st, float nx, float ny, float strength) {
    auto& r = st.ripples[st.nextRipple];
    r.x = std::clamp(nx, 0.02F, 0.98F);
    r.y = std::clamp(ny, 0.02F, 0.98F);
    r.age = 0.0F;
    r.strength = std::clamp(strength, 0.3F, 2.2F);
    st.nextRipple = (st.nextRipple + 1) % MysteryBox3DScene::kMaxRipples;
    st.pulseGlow = std::min(1.0F, st.pulseGlow + 0.50F * r.strength);
    st.squashVelocity -= 1.85F * r.strength;

    const float offCenter = (r.x - 0.5F);
    st.yawVelocity += std::clamp(offCenter * 2.4F, -1.2F, 1.2F) * r.strength;

    for (auto& p : st.particles) {
        const float dx = p.x - r.x;
        const float dy = p.y - r.y;
        const float d2 = dx * dx + dy * dy;
        if (d2 > 0.0004F && d2 < 0.25F) {
            const float invD = 1.0F / std::sqrt(d2);
            const float push = (1.0F - d2 / 0.25F) * 0.075F * r.strength;
            p.vx += dx * invD * push;
            p.vy += dy * invD * push + 0.020F * r.strength;
        }
    }
}

void triggerOpenBurst(MysteryBoxState& st, float rewardStrength) {
    st.targetLidOpen = 1.0F;
    st.lidVelocity = 4.2F;
    st.targetRewardGlow = std::clamp(rewardStrength, 0.0F, 1.0F);
    st.pulseGlow = 1.0F;
    st.squashVelocity = 2.6F;
    st.yawVelocity += 1.4F;
    spawnRipple(st, st.heroCenterX, st.heroCenterY, rewardStrength > 0.5F ? 2.0F : 1.4F);

    for (std::size_t i = 0; i < st.particles.size(); ++i) {
        auto& p = st.particles[i];
        const auto s = static_cast<std::uint32_t>(i * 3571U + static_cast<std::uint32_t>(st.time * 100.0F));
        const float angle = (hash01(s + 1U) - 0.5F) * 2.2F;
        const float speed = 0.14F + hash01(s + 2U) * 0.28F;
        p.x = st.heroCenterX + (hash01(s + 3U) - 0.5F) * 0.14F;
        p.y = st.heroCenterY + (hash01(s + 4U) - 0.5F) * 0.08F;
        p.vx = std::sin(angle) * speed * 0.85F;
        p.vy = std::cos(angle) * speed + 0.12F;
        p.kind = (rewardStrength > 0.5F && i % 2 == 0) ? 2.0F : ((i % 3 == 0) ? 1.0F : 0.0F);
    }
}

void syncSceneData(const MysteryBoxState& st, MysteryBox3DScene& scene) {
    scene.time = st.time;
    scene.yawRad = st.yawRad;
    scene.pitchRad = st.pitchRad;
    scene.lidOpen = std::clamp(st.lidOpen, 0.0F, 1.15F);
    scene.chargeLevel = st.chargeLevel;
    scene.squash = st.squash;
    scene.pulseGlow = st.pulseGlow;
    scene.rewardGlow = st.rewardGlow;
    scene.heroCenterX = st.heroCenterX;
    scene.heroCenterY = st.heroCenterY;
    scene.heroRadius = st.heroRadius;
    scene.isDarkTheme = st.isDark;
    scene.staticMode = st.staticMode ? 1.0F : 0.0F;
    scene.transparentBackground = true;

    scene.primaryColor = {st.primary.r, st.primary.g, st.primary.b, 1.0F};
    scene.secondaryColor = {st.secondary.r, st.secondary.g, st.secondary.b, 1.0F};
    scene.tertiaryColor = {st.tertiary.r, st.tertiary.g, st.tertiary.b, 1.0F};
    scene.surfaceColor = {st.surface.r, st.surface.g, st.surface.b, 1.0F};
    scene.accentColor = {st.accent.r, st.accent.g, st.accent.b, 1.0F};

    for (std::size_t i = 0; i < MysteryBox3DScene::kMaxRipples; ++i) {
        const auto& r = st.ripples[i];
        scene.ripples[i] = {r.x, r.y, r.age, r.strength};
    }

    scene.particleCount = st.staticMode
        ? 0U
        : static_cast<std::uint32_t>(MysteryBox3DScene::kMaxParticles);
    for (std::size_t i = 0; i < MysteryBox3DScene::kMaxParticles; ++i) {
        const auto& p = st.particles[i];
        const float edgeFade = std::sin(std::clamp(p.y, 0.0F, 1.0F) * 3.14159265F);
        const float twinkle = 0.70F + 0.30F * std::sin(st.time * 1.8F + p.phase);
        const float boost = 1.0F + st.pulseGlow * 0.35F + st.rewardGlow * 0.25F;
        scene.particles[i] = {
            p.x,
            p.y,
            p.depth,
            p.baseSize * boost,
            p.rot,
            edgeFade * twinkle * (0.28F + p.depth * 0.48F),
            p.kind,
            p.tintMix,
        };
    }
}

class MysteryBoxStageScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.audioEnabled = false;
        context.supportsIdle = true;
        context.maxFps = 30.0F;

        auto& registry = context.registry();
        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        cam.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        cam.bloomStrength = 0.0F;
        cam.toneMappingExposure = 0.0F;

        const Entity sceneEntity = registry.create();
        auto& scene = registry.add<MysteryBox3DScene>(sceneEntity);
        auto& st = registry.add<MysteryBoxState>(sceneEntity);
        seedParticles(st);
        syncSceneData(st, scene);

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<MysteryBoxState>();
            auto& scenes = ctx.registry().pool<MysteryBox3DScene>();
            if (states.empty() || scenes.empty()) return;

            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) {
                ctx.idle = true;
                return;
            }

            const float stepDt = std::clamp(dt, 0.0F, 0.05F);
            if (!st.staticMode) {
                st.time += stepDt;
            }

            const float smoothFast = 1.0F - std::exp(-stepDt * 8.5F);
            const float smoothTheme = 1.0F - std::exp(-stepDt * 5.2F);

            st.heroCenterX += (st.targetHeroCenterX - st.heroCenterX) * smoothFast;
            st.heroCenterY += (st.targetHeroCenterY - st.heroCenterY) * smoothFast;
            st.heroRadius += (st.targetHeroRadius - st.heroRadius) * smoothFast;
            st.chargeLevel += (st.targetChargeLevel - st.chargeLevel) * (1.0F - std::exp(-stepDt * 12.0F));
            st.rewardGlow += (st.targetRewardGlow - st.rewardGlow) * (1.0F - std::exp(-stepDt * 5.5F));
            st.pulseGlow = std::max(0.0F, st.pulseGlow - stepDt * 1.35F);

            // Spring physics for lid hinge (tactile open overshoot + smooth close)
            {
                const float k = 38.0F;
                const float damping = 7.4F;
                const float force = (st.targetLidOpen - st.lidOpen) * k - st.lidVelocity * damping;
                st.lidVelocity += force * stepDt;
                st.lidOpen = std::clamp(st.lidOpen + st.lidVelocity * stepDt, 0.0F, 1.15F);
            }

            // Spring physics for tactile knock/open squash
            {
                const float k = 120.0F;
                const float damping = 12.0F;
                const float force = (0.0F - st.squash) * k - st.squashVelocity * damping;
                st.squashVelocity += force * stepDt;
                st.squash = std::clamp(st.squash + st.squashVelocity * stepDt, -0.14F, 0.14F);
            }

            // Turntable sway + drag orbit inertia
            if (st.orbitCooldown > 0.0F) {
                st.orbitCooldown = std::max(0.0F, st.orbitCooldown - stepDt);
            }
            st.yawRad += st.yawVelocity * stepDt;
            st.yawVelocity *= std::exp(-stepDt * 4.0F);
            if (st.orbitCooldown <= 0.0F && std::abs(st.yawVelocity) < 0.08F && !st.staticMode) {
                const float targetYaw = std::sin(st.time * 0.62F) * 0.24F + 0.18F;
                float diff = std::fmod(targetYaw - st.yawRad + 3.14159265F, kTwoPi);
                if (diff < 0.0F) diff += kTwoPi;
                diff -= 3.14159265F;
                st.yawRad += diff * (1.0F - std::exp(-stepDt * 1.6F));
            }
            if (st.orbitCooldown <= 0.0F) {
                st.pitchRad += (kDefaultPitchRad - st.pitchRad) * (1.0F - std::exp(-stepDt * 2.8F));
            }
            st.pitchRad = std::clamp(st.pitchRad, -0.35F, 0.60F);

            st.primary = mixRgb(st.primary, st.targetPrimary, smoothTheme);
            st.secondary = mixRgb(st.secondary, st.targetSecondary, smoothTheme);
            st.tertiary = mixRgb(st.tertiary, st.targetTertiary, smoothTheme);
            st.surface = mixRgb(st.surface, st.targetSurface, smoothTheme);
            st.accent = mixRgb(st.accent, st.targetAccent, smoothTheme);
            st.isDark += (st.targetIsDark - st.isDark) * smoothTheme;

            bool hasActiveRipple = false;
            for (auto& r : st.ripples) {
                if (r.age >= 0.0F) {
                    r.age += stepDt;
                    if (r.age > 1.65F) {
                        r.age = -1.0F;
                        r.strength = 0.0F;
                    } else {
                        hasActiveRipple = true;
                    }
                }
            }

            if (!st.staticMode) {
                const float chargePull = st.chargeLevel * 0.30F;
                for (auto& p : st.particles) {
                    const float sway = std::sin(st.time * (0.85F + p.depth * 0.45F) + p.phase) * 0.012F;
                    if (chargePull > 0.01F) {
                        const float dx = st.heroCenterX - p.x;
                        const float dy = st.heroCenterY - p.y;
                        p.x += dx * chargePull * stepDt * 2.5F;
                        p.y += dy * chargePull * stepDt * 2.5F;
                    }
                    p.x += (p.vx + sway) * stepDt;
                    p.y += p.vy * stepDt;
                    p.vx *= std::exp(-stepDt * 1.9F);
                    const float targetVy = 0.016F + p.depth * 0.022F + st.lidOpen * 0.014F;
                    p.vy += (targetVy - p.vy) * (1.0F - std::exp(-stepDt * 2.0F));
                    p.rot += p.spin * stepDt;

                    if (p.y > 1.06F) {
                        p.y = -0.04F;
                        p.x = std::fmod(p.x + 0.37F, 1.0F);
                    }
                    if (p.x < -0.05F) p.x += 1.10F;
                    if (p.x > 1.05F) p.x -= 1.10F;
                }
            }

            const bool highMotion = hasActiveRipple
                || std::abs(st.lidVelocity) > 0.02F
                || std::abs(st.squashVelocity) > 0.02F
                || st.orbitCooldown > 0.0F
                || std::abs(st.yawVelocity) > 0.05F
                || st.chargeLevel > 0.01F
                || st.pulseGlow > 0.02F;
            ctx.maxFps = highMotion ? 60.0F : 30.0F;

            syncSceneData(st, scene);

            if (st.staticMode) {
                if (st.staticFrameRendered) {
                    ctx.idle = true;
                } else {
                    st.staticFrameRendered = true;
                }
            }
        });
    }

    void onStart(EngineContext& context) override {
        context.idle = false;
    }

    void onCommand(EngineContext& context, const Command& command) override {
        auto& states = context.registry().pool<MysteryBoxState>();
        if (states.empty()) return;
        auto& st = states.front();

        if (command.type == static_cast<std::uint32_t>(CommonCommand::Pause)) {
            st.paused = true;
            context.idle = true;
        } else if (command.type == static_cast<std::uint32_t>(CommonCommand::Resume)) {
            st.paused = false;
            st.staticFrameRendered = false;
            context.idle = false;
        }
    }

    void onPayload(
        EngineContext& context,
        std::uint32_t type,
        const std::uint8_t* data,
        std::size_t size
    ) override {
        if (!data || size == 0) return;
        auto& states = context.registry().pool<MysteryBoxState>();
        if (states.empty()) return;
        auto& st = states.front();

        auto readFloat = [&](std::size_t byteOffset) -> float {
            float v = 0.0F;
            std::memcpy(&v, data + byteOffset, sizeof(float));
            return v;
        };

        switch (static_cast<MysteryBoxCommand>(type)) {
            case MysteryBoxCommand::SetTheme: {
                if (size < 52) return;
                st.targetPrimary = {readFloat(0), readFloat(4), readFloat(8)};
                st.targetSecondary = {readFloat(12), readFloat(16), readFloat(20)};
                st.targetTertiary = {readFloat(24), readFloat(28), readFloat(32)};
                st.targetSurface = {readFloat(36), readFloat(40), readFloat(44)};
                st.targetIsDark = readFloat(48);
                st.targetAccent = st.targetTertiary;
                if (!st.themeInitialized) {
                    st.primary = st.targetPrimary;
                    st.secondary = st.targetSecondary;
                    st.tertiary = st.targetTertiary;
                    st.surface = st.targetSurface;
                    st.accent = st.targetAccent;
                    st.isDark = st.targetIsDark;
                    st.themeInitialized = true;
                }
                st.staticFrameRendered = false;
                context.idle = st.paused;
                break;
            }
            case MysteryBoxCommand::SetStageState: {
                if (size < 24) return;
                st.targetHeroCenterX = std::clamp(readFloat(0), 0.15F, 0.85F);
                st.targetHeroCenterY = std::clamp(readFloat(4), 0.20F, 0.80F);
                st.targetHeroRadius = std::clamp(readFloat(8), 0.14F, 0.45F);
                st.targetChargeLevel = std::clamp(readFloat(12), 0.0F, 1.0F);
                st.targetLidOpen = std::clamp(readFloat(16), 0.0F, 1.0F);
                st.targetRewardGlow = std::clamp(readFloat(20), 0.0F, 1.0F);
                st.staticFrameRendered = false;
                context.idle = st.paused;
                break;
            }
            case MysteryBoxCommand::TriggerRipple: {
                if (size < 12) return;
                spawnRipple(st, readFloat(0), readFloat(4), readFloat(8));
                st.staticFrameRendered = false;
                context.idle = st.paused;
                break;
            }
            case MysteryBoxCommand::SetPlayback: {
                if (size < 8) return;
                st.staticMode = readFloat(0) > 0.5F;
                st.paused = readFloat(4) > 0.5F;
                st.staticFrameRendered = false;
                context.idle = st.paused;
                break;
            }
            case MysteryBoxCommand::OrbitDelta: {
                if (size < 8) return;
                const float dYaw = std::clamp(readFloat(0), -0.6F, 0.6F);
                const float dPitch = std::clamp(readFloat(4), -0.4F, 0.4F);
                st.yawRad += dYaw;
                st.yawVelocity = dYaw * 16.0F;
                st.pitchRad = std::clamp(st.pitchRad + dPitch, -0.35F, 0.60F);
                st.orbitCooldown = 2.6F;
                st.staticFrameRendered = false;
                context.idle = st.paused;
                break;
            }
            case MysteryBoxCommand::TriggerOpenBurst: {
                if (size < 4) return;
                triggerOpenBurst(st, readFloat(0));
                st.staticFrameRendered = false;
                context.idle = st.paused;
                break;
            }
        }
    }

    void onDetach(EngineContext& context) override {
        (void)context;
    }
};

const bool kMysteryBoxStageRegistered = GameRegistry::registerGame("mystery_box_stage", [] {
    return std::make_unique<MysteryBoxStageScene>();
});

}  // namespace
}  // namespace onebox::mysterybox
