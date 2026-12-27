#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::blessing {
namespace {

constexpr float kPi = 3.14159265359F;
constexpr float kTwoPi = 6.28318530718F;
constexpr float kDefaultPitchRad = 0.18F;
constexpr std::size_t kIncenseAmbientSlots = 12;

enum class BlessingCommand : std::uint32_t {
    // int32 archetype (0..3), float[3] accentRgb, optional int32 artifactId
    SetArchetype = 300,
    // float[13]: primary(3), secondary(3), tertiary(3), surface(3), isDark
    SetTheme = 301,
    // float[5]: heroCenterX, heroCenterY, heroRadius, chargeLevel, ritualProgress
    SetStageState = 302,
    // float[3]: normX, normY(from bottom), strength (1.0=tap, 1.8=channel/milestone)
    TriggerRipple = 303,
    // float[2]: staticMode(0/1), paused(0/1)
    SetPlayback = 304,
    // float[2]: deltaYawRad, deltaPitchRad (touch orbit drag)
    OrbitDelta = 305,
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

float smoothstep01(float from, float to, float x) {
    const float t = std::clamp((x - from) / std::max(1e-5F, to - from), 0.0F, 1.0F);
    return t * t * (3.0F - 2.0F * t);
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
    float baseSize = 0.018F;
    float kind = 0.0F;
    float tintMix = 0.0F;
    // Incense smoke puff lifecycle (used when artifactId == 1)
    float age = -1.0F;        // < 0 inactive or pre-launch delay; >= 0 active
    float delay = 0.0F;       // staggered launch delay in seconds
    float maxAge = 2.4F;
    float endSize = 0.095F;
    float swayAmp = 0.055F;
    float swayFreq = 2.4F;
    float peakAlpha = 0.65F;
    bool isBurst = false;
};

struct RippleSim {
    float x = 0.5F;
    float y = 0.5F;
    float age = -1.0F;
    float strength = 0.0F;
};

struct BlessingState {
    bool paused = false;
    bool staticMode = false;
    bool staticFrameRendered = false;

    float time = 0.0F;
    int archetype = 0;
    int prevArchetype = 0;
    float archetypeBlend = 1.0F;

    // 3D artifact state (-1 = no selection)
    int artifactId = -1;
    float yawRad = 0.0F;
    float yawVelocity = 0.0F;
    float pitchRad = kDefaultPitchRad;
    float pitchVelocity = 0.0F;
    float orbitCooldown = 0.0F;
    float tapElapsed = -1.0F;
    float tapDuration = 0.65F;
    float squash = 0.0F;

    float heroCenterX = 0.50F;
    float heroCenterY = 0.56F;
    float heroRadius = 0.28F;
    float targetHeroCenterX = 0.50F;
    float targetHeroCenterY = 0.56F;
    float targetHeroRadius = 0.28F;

    float chargeLevel = 0.0F;
    float targetChargeLevel = 0.0F;
    float pulseGlow = 0.0F;
    float ritualProgress = 0.0F;

    Rgb primary{0.34F, 0.48F, 0.72F};
    Rgb secondary{0.48F, 0.54F, 0.68F};
    Rgb tertiary{0.82F, 0.60F, 0.34F};
    Rgb surface{0.96F, 0.96F, 0.98F};
    Rgb accent{0.88F, 0.66F, 0.28F};
    float isDark = 0.0F;

    Rgb targetPrimary{0.34F, 0.48F, 0.72F};
    Rgb targetSecondary{0.48F, 0.54F, 0.68F};
    Rgb targetTertiary{0.82F, 0.60F, 0.34F};
    Rgb targetSurface{0.96F, 0.96F, 0.98F};
    Rgb targetAccent{0.88F, 0.66F, 0.28F};
    float targetIsDark = 0.0F;
    bool themeInitialized = false;

    std::size_t nextRipple = 0;
    std::size_t nextSmokeBurstSlot = kIncenseAmbientSlots;
    std::uint32_t smokeSeed = 1337U;
    std::array<RippleSim, Blessing3DScene::kMaxRipples> ripples{};
    std::array<ParticleSim, Blessing3DScene::kMaxParticles> particles{};
};

// Project a 3D point on the Incense burner (ARTIFACT_ID == 1) into focus-normalized offsets
// relative to heroCenter: uv.x = heroCenterX + dxFocus * (focus / aspect), uv.y = heroCenterY + dyFocus * focus.
void projectIncenseModelPoint(
    float mx,
    float my,
    float mz,
    float yawRad,
    float pitchDelta,
    float& outDxFocus,
    float& outDyFocus
) {
    // Inverse of shader's invYaw = rot2(-uYaw), invPitch = rot2(-uPitch)
    const float cy = std::cos(yawRad);
    const float sy = std::sin(yawRad);
    const float wx = mx * cy + mz * sy;
    const float wz0 = -mx * sy + mz * cy;

    const float cp = std::cos(pitchDelta);
    const float sp = std::sin(pitchDelta);
    const float wy = my * cp + wz0 * sp;
    const float wz = -my * sp + wz0 * cp;

    // Camera for ARTIFACT_ID == 1: roW = (0, 0.88, 3.65), target = (0, 0, 0), lensScale = 0.246
    constexpr float kCamY = 0.88F;
    constexpr float kCamZ = 3.65F;
    constexpr float kFwY = -0.23438F;
    constexpr float kFwZ = -0.97214F;
    constexpr float kUpY = 0.97214F;
    constexpr float kUpZ = -0.23438F;
    constexpr float kLensScale = 0.246F;

    const float rx = wx;
    const float ry = wy - kCamY;
    const float rz = wz - kCamZ;
    const float depth = std::max(0.5F, ry * kFwY + rz * kFwZ);
    const float projScale = 0.5F / (depth * kLensScale);
    outDxFocus = rx * projScale;
    outDyFocus = (ry * kUpY + rz * kUpZ) * projScale;
}

void initIncenseAmbientPuff(BlessingState& st, ParticleSim& p, std::size_t idx, float initialAgeFrac) {
    const std::uint32_t s = ++st.smokeSeed * 7919U + static_cast<std::uint32_t>(idx) * 293U;
    const int stick = static_cast<int>(idx % 3);
    const float ox = (static_cast<float>(stick) - 1.0F) * 0.125F;
    float sx = 0.0F;
    float sy = 0.0F;
    projectIncenseModelPoint(ox, 0.615F, 0.0F, st.yawRad, st.pitchRad - kDefaultPitchRad, sx, sy);

    p.isBurst = false;
    p.kind = 3.0F;
    p.delay = 0.0F;
    p.maxAge = 2.6F + hash01(s + 1U) * 1.4F;
    p.age = initialAgeFrac * p.maxAge;
    p.x = sx + (hash01(s + 2U) - 0.5F) * 0.015F;
    p.y = sy + p.age * 0.18F;
    p.vx = (hash01(s + 3U) - 0.5F) * 0.032F;
    p.vy = 0.16F + hash01(s + 4U) * 0.07F;
    p.depth = 0.45F + hash01(s + 5U) * 0.50F;
    p.phase = hash01(s + 6U) * kTwoPi;
    p.rot = hash01(s + 7U) * kTwoPi;
    p.spin = (hash01(s + 8U) - 0.5F) * 0.55F;
    p.baseSize = 0.030F + hash01(s + 9U) * 0.016F;
    p.endSize = 0.115F + hash01(s + 10U) * 0.045F;
    p.swayAmp = 0.036F + hash01(s + 11U) * 0.028F;
    p.swayFreq = 1.8F + hash01(s + 12U) * 1.1F;
    p.peakAlpha = 0.32F + hash01(s + 13U) * 0.16F;
    p.tintMix = hash01(s + 14U);
}

void spawnIncenseSmokeBurst(BlessingState& st, float strength) {
    const int count = strength > 1.35F ? 20 : 14;
    const float pitchDelta = st.pitchRad - kDefaultPitchRad;
    for (int i = 0; i < count; ++i) {
        auto& p = st.particles[st.nextSmokeBurstSlot];
        st.nextSmokeBurstSlot += 1;
        if (st.nextSmokeBurstSlot >= st.particles.size()) {
            st.nextSmokeBurstSlot = kIncenseAmbientSlots;
        }
        const std::uint32_t s = ++st.smokeSeed * 4999U + static_cast<std::uint32_t>(i) * 353U;
        const bool fromCenserRim = (i >= count - 4);

        float mx = 0.0F;
        float my = 0.615F;
        float mz = 0.0F;
        if (fromCenserRim) {
            // Warm curling smoke wafting directly out of the censer rim & ash bowl
            const float ang = hash01(s + 1U) * kTwoPi;
            const float rad = 0.12F + hash01(s + 2U) * 0.18F;
            mx = std::cos(ang) * rad;
            mz = std::sin(ang) * rad;
            my = 0.06F + hash01(s + 3U) * 0.08F;
        } else {
            // Lush billowing plumes rising from the 3 burning incense tips
            const int stick = i % 3;
            mx = (static_cast<float>(stick) - 1.0F) * 0.125F + (hash01(s + 1U) - 0.5F) * 0.025F;
            my = 0.605F + hash01(s + 2U) * 0.045F;
            mz = (hash01(s + 3U) - 0.5F) * 0.025F;
        }

        float sx = 0.0F;
        float sy = 0.0F;
        projectIncenseModelPoint(mx, my, mz, st.yawRad, pitchDelta, sx, sy);

        p.isBurst = true;
        p.kind = 3.0F;
        // Stagger launch slightly so a single click creates a continuous curling smoke ribbon
        p.delay = (static_cast<float>(i) / static_cast<float>(count)) * 0.36F + hash01(s + 4U) * 0.05F;
        p.age = 0.0F;
        p.maxAge = 2.05F + hash01(s + 5U) * 1.15F;
        p.x = sx;
        p.y = sy;
        p.vx = (hash01(s + 6U) - 0.5F) * (fromCenserRim ? 0.14F : 0.095F);
        p.vy = (fromCenserRim ? 0.25F : 0.34F) + hash01(s + 7U) * 0.16F * std::clamp(strength, 0.85F, 1.4F);
        p.depth = 0.50F + hash01(s + 8U) * 0.50F;
        p.phase = hash01(s + 9U) * kTwoPi;
        p.rot = hash01(s + 10U) * kTwoPi;
        p.spin = (hash01(s + 11U) - 0.5F) * 0.95F;
        p.baseSize = (fromCenserRim ? 0.055F : 0.038F) + hash01(s + 12U) * 0.022F;
        p.endSize = (fromCenserRim ? 0.20F : 0.165F) + hash01(s + 13U) * 0.065F;
        p.swayAmp = 0.055F + hash01(s + 14U) * 0.048F;
        p.swayFreq = 2.1F + hash01(s + 15U) * 1.4F;
        p.peakAlpha = (fromCenserRim ? 0.56F : 0.78F) * std::clamp(0.85F + strength * 0.20F, 0.85F, 1.20F);
        p.tintMix = hash01(s + 16U);
    }
}

void seedParticles(BlessingState& st, int archetype) {
    if (archetype == 2) {
        st.nextSmokeBurstSlot = kIncenseAmbientSlots;
        for (std::size_t i = 0; i < st.particles.size(); ++i) {
            auto& p = st.particles[i];
            if (i < kIncenseAmbientSlots) {
                initIncenseAmbientPuff(st, p, i, static_cast<float>(i) / static_cast<float>(kIncenseAmbientSlots));
            } else {
                p = {};
                p.kind = 3.0F;
                p.age = -1.0F;
                p.isBurst = true;
            }
        }
        return;
    }

    for (std::size_t i = 0; i < st.particles.size(); ++i) {
        auto& p = st.particles[i];
        p = {};
        const auto s = static_cast<std::uint32_t>(i * 7919U + static_cast<std::uint32_t>(archetype) * 1013U + 2026U);
        p.x = hash01(s + 1U);
        p.y = hash01(s + 2U);
        p.depth = 0.28F + hash01(s + 3U) * 0.72F;
        p.phase = hash01(s + 4U) * kTwoPi;
        p.rot = hash01(s + 5U) * kTwoPi;
        p.spin = (hash01(s + 6U) - 0.5F) * 0.65F;
        p.tintMix = hash01(s + 7U);

        if (archetype == 1) {
            p.vx = (hash01(s + 9U) - 0.5F) * 0.016F;
            p.vy = 0.018F + p.depth * 0.022F;
            p.baseSize = 0.011F + p.depth * 0.017F;
            p.kind = (i % 4 == 0) ? 1.0F : 0.0F;
        } else if (archetype == 3) {
            p.vx = (hash01(s + 9U) - 0.5F) * 0.020F;
            p.vy = 0.012F + p.depth * 0.018F;
            p.baseSize = 0.010F + p.depth * 0.016F;
            p.kind = (i % 3 == 0) ? 2.0F : 0.0F;
        } else {
            p.vx = (hash01(s + 9U) - 0.5F) * 0.012F;
            p.vy = 0.016F + p.depth * 0.020F;
            p.baseSize = 0.009F + p.depth * 0.015F;
            p.kind = 0.0F;
        }
    }
}

void spawnRipple(BlessingState& st, float nx, float ny, float strength) {
    auto& r = st.ripples[st.nextRipple];
    r.x = std::clamp(nx, 0.02F, 0.98F);
    r.y = std::clamp(ny, 0.02F, 0.98F);
    r.age = 0.0F;
    r.strength = std::clamp(strength, 0.3F, 2.2F);
    st.nextRipple = (st.nextRipple + 1) % Blessing3DScene::kMaxRipples;
    st.pulseGlow = std::min(1.0F, st.pulseGlow + 0.55F * r.strength);

    // Trigger 3D artifact tap timeline & tactile yaw nudge
    st.tapElapsed = 0.0F;
    if (st.artifactId == 0) {
        st.tapDuration = 0.38F;
    } else if (st.artifactId == 1) {
        st.tapDuration = 0.90F;
    } else if (Blessing3DScene::usesFigureMesh(st.artifactId)) {
        st.tapDuration = 1.1F;
    } else {
        st.tapDuration = 0.72F;
    }

    if (st.artifactId >= 0) {
        const float offCenter = (r.x - 0.5F);
        const float yawScale = (st.artifactId == 1) ? 0.55F : 2.2F;
        st.yawVelocity += std::clamp(offCenter * yawScale, -1.1F, 1.1F) * r.strength;
    }

    if (st.artifactId == Blessing3DScene::kWealthGod || Blessing3DScene::usesFigureMesh(st.artifactId)) {
        r.x = st.yawRad;
        r.y = st.pitchRad - kDefaultPitchRad;
        if (st.staticMode) r.age = -1.0F;
        return;
    }

    // Incense burner: spawn rising curling smoke bursts from the sticks & censer mouth (no outward ring blow)
    if (st.artifactId == 1 || st.archetype == 2) {
        spawnIncenseSmokeBurst(st, r.strength);
        return;
    }

    for (auto& p : st.particles) {
        const float dx = p.x - r.x;
        const float dy = p.y - r.y;
        const float d2 = dx * dx + dy * dy;
        if (d2 > 0.0004F && d2 < 0.22F) {
            const float invD = 1.0F / std::sqrt(d2);
            const float push = (1.0F - d2 / 0.22F) * 0.065F * r.strength;
            p.vx += dx * invD * push;
            p.vy += dy * invD * push + 0.015F * r.strength;
        }
    }
}

void syncSceneData(const BlessingState& st, Blessing3DScene& scene) {
    scene.time = st.time;
    scene.archetype = st.archetype;
    scene.prevArchetype = st.prevArchetype;
    scene.archetypeBlend = st.archetypeBlend;
    scene.artifactId = st.artifactId;
    scene.yawRad = st.yawRad;
    // Each camera defines its own resting elevation. Only pass the drag offset.
    scene.pitchRad = st.pitchRad - kDefaultPitchRad;
    scene.tapProgress = (st.tapElapsed >= 0.0F && st.tapDuration > 0.01F)
        ? std::clamp(st.tapElapsed / st.tapDuration, 0.0F, 1.0F)
        : 0.0F;

    scene.squash = st.squash;

    scene.heroCenterX = st.heroCenterX;
    scene.heroCenterY = st.heroCenterY;
    scene.heroRadius = st.heroRadius;
    scene.chargeLevel = st.chargeLevel;
    scene.pulseGlow = st.pulseGlow;
    scene.ritualProgress = st.ritualProgress;
    scene.isDarkTheme = st.isDark;
    scene.staticMode = st.staticMode ? 1.0F : 0.0F;
    scene.transparentBackground = true;

    scene.primaryColor = {st.primary.r, st.primary.g, st.primary.b, 1.0F};
    scene.secondaryColor = {st.secondary.r, st.secondary.g, st.secondary.b, 1.0F};
    scene.tertiaryColor = {st.tertiary.r, st.tertiary.g, st.tertiary.b, 1.0F};
    scene.surfaceColor = {st.surface.r, st.surface.g, st.surface.b, 1.0F};
    scene.accentColor = {st.accent.r, st.accent.g, st.accent.b, 1.0F};

    for (std::size_t i = 0; i < Blessing3DScene::kMaxRipples; ++i) {
        const auto& r = st.ripples[i];
        scene.ripples[i] = {r.x, r.y, r.age, r.strength};
    }

    if (st.staticMode) {
        scene.particleCount = 0U;
        return;
    }

    if (st.archetype == 2) {
        std::uint32_t outIdx = 0U;
        for (std::size_t i = 0; i < Blessing3DScene::kMaxParticles; ++i) {
            const auto& p = st.particles[i];
            if (p.age < 0.0F || p.delay > 0.0F) continue;
            const float lifeFrac = std::clamp(p.age / std::max(0.1F, p.maxAge), 0.0F, 1.0F);
            const float fadeIn = smoothstep01(0.0F, 0.14F, lifeFrac);
            const float fadeOut = 1.0F - smoothstep01(0.32F, 1.0F, lifeFrac);
            const float alpha = fadeIn * fadeOut * p.peakAlpha;
            if (alpha <= 0.004F) continue;
            const float expand = std::pow(lifeFrac, 0.72F);
            const float curSize = p.baseSize + (p.endSize - p.baseSize) * expand;
            scene.particles[outIdx++] = {
                p.x,
                p.y,
                p.depth,
                curSize,
                p.rot,
                alpha,
                3.0F,
                lifeFrac,
            };
        }
        scene.particleCount = outIdx;
        return;
    }

    scene.particleCount = static_cast<std::uint32_t>(Blessing3DScene::kMaxParticles);
    for (std::size_t i = 0; i < Blessing3DScene::kMaxParticles; ++i) {
        const auto& p = st.particles[i];
        const float edgeFade = std::sin(std::clamp(p.y, 0.0F, 1.0F) * kPi);
        const float twinkle = 0.72F + 0.28F * std::sin(st.time * 1.4F + p.phase);
        scene.particles[i] = {
            p.x,
            p.y,
            p.depth,
            p.baseSize * (1.0F + st.pulseGlow * 0.22F),
            p.rot,
            edgeFade * twinkle * (0.28F + p.depth * 0.42F),
            p.kind,
            p.tintMix,
        };
    }
}

class BlessingSanctuaryScene final : public IGame {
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
        auto& scene = registry.add<Blessing3DScene>(sceneEntity);
        auto& st = registry.add<BlessingState>(sceneEntity);
        seedParticles(st, 0);
        syncSceneData(st, scene);

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<BlessingState>();
            auto& scenes = ctx.registry().pool<Blessing3DScene>();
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
            st.pulseGlow = std::max(0.0F, st.pulseGlow - stepDt * (st.artifactId == 1 ? 0.95F : 1.45F));

            if (st.archetypeBlend < 1.0F) {
                st.archetypeBlend = std::min(1.0F, st.archetypeBlend + stepDt * 2.4F);
            }

            // 3D Artifact tap animation + spring squash + silky orbit physics
            bool tapActive = false;
            if (st.tapElapsed >= 0.0F) {
                st.tapElapsed += stepDt;
                if (st.tapElapsed >= st.tapDuration) {
                    st.tapElapsed = -1.0F;
                    st.squash = 0.0F;
                } else {
                    tapActive = true;
                    const float p = st.tapElapsed / st.tapDuration;
                    // Woodblock hits at p=0.20; Incense settles calmly; other vessels bounce softly
                    const float impactStart = (st.artifactId == 0) ? 0.20F : 0.02F;
                    const float amp = (st.artifactId == 1) ? 0.022F : 0.11F;
                    if (p > impactStart) {
                        const float t = (p - impactStart) / (1.0F - impactStart);
                        st.squash = -std::sin(t * kTwoPi) * (1.0F - t) * (1.0F - t) * amp;
                    } else {
                        st.squash = 0.0F;
                    }
                }
            } else {
                st.squash *= std::exp(-stepDt * 14.0F);
            }

            if (st.artifactId >= 0) {
                if (st.orbitCooldown > 0.0F) {
                    st.orbitCooldown = std::max(0.0F, st.orbitCooldown - stepDt);
                }
                st.yawRad += st.yawVelocity * stepDt;
                st.yawVelocity *= std::exp(-stepDt * 4.2F);
                // Gentle idle turntable sway when not dragging
                if (st.orbitCooldown <= 0.0F && std::abs(st.yawVelocity) < 0.08F && !st.staticMode) {
                    const float targetYaw = std::sin(st.time * 0.65F) * 0.18F;
                    float diff = std::fmod(targetYaw - st.yawRad + kPi, kTwoPi);
                    if (diff < 0.0F) diff += kTwoPi;
                    diff -= kPi;
                    st.yawRad += diff * (1.0F - std::exp(-stepDt * 1.6F));
                }
                if (st.orbitCooldown <= 0.0F) {
                    st.pitchRad += (kDefaultPitchRad - st.pitchRad) * (1.0F - std::exp(-stepDt * 2.8F));
                }
                st.pitchRad = std::clamp(st.pitchRad, -0.45F, 0.56F);
            }

            st.primary = mixRgb(st.primary, st.targetPrimary, smoothTheme);
            st.secondary = mixRgb(st.secondary, st.targetSecondary, smoothTheme);
            st.tertiary = mixRgb(st.tertiary, st.targetTertiary, smoothTheme);
            st.surface = mixRgb(st.surface, st.targetSurface, smoothTheme);
            st.accent = mixRgb(st.accent, st.targetAccent, smoothTheme);
            st.isDark += (st.targetIsDark - st.isDark) * smoothTheme;

            // Include the staggered launch delay as well as flight time.
            const float rippleMaxAge = Blessing3DScene::usesFigureMesh(st.artifactId)
                ? 2.6F : st.artifactId == Blessing3DScene::kWealthGod
                ? 2.0F : (st.artifactId == 1 ? 2.65F : 1.65F);
            bool hasActiveRipple = false;
            for (auto& r : st.ripples) {
                if (r.age >= 0.0F) {
                    r.age += stepDt;
                    if (r.age > rippleMaxAge) {
                        r.age = -1.0F;
                        r.strength = 0.0F;
                    } else {
                        hasActiveRipple = true;
                    }
                }
            }

            bool hasActiveSmokeBurst = false;
            if (!st.staticMode) {
                if (st.archetype == 2) {
                    // Incense curling smoke puffs (ambient wisps + tap-triggered billowing plumes)
                    for (std::size_t i = 0; i < st.particles.size(); ++i) {
                        auto& p = st.particles[i];
                        if (p.isBurst) {
                            if (p.age < 0.0F) continue;
                            if (p.delay > 0.0F) {
                                p.delay = std::max(0.0F, p.delay - stepDt);
                                hasActiveSmokeBurst = true;
                                continue;
                            }
                            p.age += stepDt;
                            if (p.age >= p.maxAge) {
                                p.age = -1.0F;
                                continue;
                            }
                            hasActiveSmokeBurst = true;
                            const float life = p.age / std::max(0.1F, p.maxAge);
                            const float curl = std::sin(p.age * p.swayFreq + p.phase) * p.swayAmp * (0.45F + 0.85F * life);
                            p.x += (p.vx + curl) * stepDt;
                            p.y += p.vy * stepDt;
                            p.vx *= std::exp(-stepDt * 1.45F);
                            const float buoyantTarget = 0.13F + 0.06F * p.depth;
                            p.vy += (buoyantTarget - p.vy) * (1.0F - std::exp(-stepDt * 1.35F));
                            p.rot += p.spin * stepDt;
                        } else {
                            p.age += stepDt;
                            if (p.age >= p.maxAge) {
                                initIncenseAmbientPuff(st, p, i, 0.0F);
                            } else {
                                const float life = p.age / std::max(0.1F, p.maxAge);
                                const float curl = std::sin(p.age * p.swayFreq + p.phase) * p.swayAmp * (0.35F + 0.75F * life);
                                p.x += (p.vx + curl) * stepDt;
                                p.y += p.vy * stepDt;
                                p.vx *= std::exp(-stepDt * 1.2F);
                                p.rot += p.spin * stepDt;
                            }
                        }
                    }
                } else {
                    const float chargePull = st.chargeLevel * 0.24F;
                    for (auto& p : st.particles) {
                        const float sway = std::sin(st.time * (0.75F + p.depth * 0.45F) + p.phase) * 0.012F;
                        if (chargePull > 0.01F) {
                            const float dx = st.heroCenterX - p.x;
                            const float dy = st.heroCenterY - p.y;
                            p.x += dx * chargePull * stepDt * 2.2F;
                            p.y += dy * chargePull * stepDt * 2.2F;
                        }
                        p.x += (p.vx + sway) * stepDt;
                        p.y += p.vy * stepDt;
                        p.vx *= std::exp(-stepDt * 1.8F);
                        const float targetVy = 0.015F + p.depth * 0.020F;
                        p.vy += (targetVy - p.vy) * (1.0F - std::exp(-stepDt * 2.2F));
                        p.rot += p.spin * stepDt;

                        if (p.y > 1.06F) {
                            p.y = -0.05F;
                            p.x = std::fmod(p.x + 0.37F, 1.0F);
                        }
                        if (p.x < -0.05F) p.x += 1.10F;
                        if (p.x > 1.05F) p.x -= 1.10F;
                    }
                }
            }

            const bool highMotion = hasActiveRipple
                || hasActiveSmokeBurst
                || tapActive
                || st.orbitCooldown > 0.0F
                || std::abs(st.yawVelocity) > 0.05F
                || st.archetypeBlend < 0.99F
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
        auto& states = context.registry().pool<BlessingState>();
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
        auto& states = context.registry().pool<BlessingState>();
        if (states.empty()) return;
        auto& st = states.front();

        auto readFloat = [&](std::size_t byteOffset) -> float {
            float v = 0.0F;
            std::memcpy(&v, data + byteOffset, sizeof(float));
            return v;
        };
        auto readInt = [&](std::size_t byteOffset) -> std::int32_t {
            std::int32_t v = 0;
            std::memcpy(&v, data + byteOffset, sizeof(std::int32_t));
            return v;
        };

        switch (static_cast<BlessingCommand>(type)) {
            case BlessingCommand::SetArchetype: {
                if (size < 16) return;
                const int nextArch = std::clamp(readInt(0), 0, 3);
                st.targetAccent = {readFloat(4), readFloat(8), readFloat(12)};
                const int nextArtifact = (size >= 20)
                    ? std::clamp(readInt(16), -1, Blessing3DScene::kArtifactCount - 1) : -1;
                if (nextArtifact != st.artifactId) {
                    st.artifactId = nextArtifact;
                    st.yawRad = -0.26F; // Gentle hero entrance sweep
                    st.yawVelocity = 0.65F;
                    st.pitchRad = kDefaultPitchRad;
                    st.tapElapsed = -1.0F;
                    st.squash = 0.0F;
                    for (auto& r : st.ripples) {
                        r.age = -1.0F;
                        r.strength = 0.0F;
                    }
                }
                if (nextArch != st.archetype) {
                    st.prevArchetype = st.archetype;
                    st.archetype = nextArch;
                    st.archetypeBlend = 0.0F;
                    seedParticles(st, nextArch);
                } else if (nextArtifact == 1) {
                    seedParticles(st, 2);
                }
                if (!st.themeInitialized) {
                    st.accent = st.targetAccent;
                }
                st.staticFrameRendered = false;
                context.idle = st.paused;
                break;
            }
            case BlessingCommand::SetTheme: {
                if (size < 52) return;
                st.targetPrimary = {readFloat(0), readFloat(4), readFloat(8)};
                st.targetSecondary = {readFloat(12), readFloat(16), readFloat(20)};
                st.targetTertiary = {readFloat(24), readFloat(28), readFloat(32)};
                st.targetSurface = {readFloat(36), readFloat(40), readFloat(44)};
                st.targetIsDark = readFloat(48);
                if (!st.themeInitialized) {
                    st.primary = st.targetPrimary;
                    st.secondary = st.targetSecondary;
                    st.tertiary = st.targetTertiary;
                    st.surface = st.targetSurface;
                    st.isDark = st.targetIsDark;
                    st.themeInitialized = true;
                }
                st.staticFrameRendered = false;
                context.idle = st.paused;
                break;
            }
            case BlessingCommand::SetStageState: {
                if (size < 20) return;
                st.targetHeroCenterX = std::clamp(readFloat(0), 0.15F, 0.85F);
                st.targetHeroCenterY = std::clamp(readFloat(4), 0.20F, 0.80F);
                st.targetHeroRadius = std::clamp(readFloat(8), 0.14F, 0.45F);
                st.targetChargeLevel = std::clamp(readFloat(12), 0.0F, 1.0F);
                st.ritualProgress = std::clamp(readFloat(16), 0.0F, 1.0F);
                st.staticFrameRendered = false;
                context.idle = st.paused;
                break;
            }
            case BlessingCommand::TriggerRipple: {
                if (size < 12) return;
                spawnRipple(st, readFloat(0), readFloat(4), readFloat(8));
                st.staticFrameRendered = false;
                context.idle = st.paused;
                break;
            }
            case BlessingCommand::SetPlayback: {
                if (size < 8) return;
                st.staticMode = readFloat(0) > 0.5F;
                st.paused = readFloat(4) > 0.5F;
                st.staticFrameRendered = false;
                context.idle = st.paused;
                break;
            }
            case BlessingCommand::OrbitDelta: {
                if (size < 8 || st.artifactId < 0) return;
                const float dYaw = std::clamp(readFloat(0), -0.6F, 0.6F);
                const float dPitch = std::clamp(readFloat(4), -0.4F, 0.4F);
                st.yawRad += dYaw;
                st.yawVelocity = dYaw * 16.0F;
                st.pitchRad = std::clamp(st.pitchRad + dPitch, -0.45F, 0.56F);
                st.orbitCooldown = 2.6F;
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

const bool kBlessingSanctuaryRegistered = GameRegistry::registerGame("blessing_sanctuary_stage", [] {
    return std::make_unique<BlessingSanctuaryScene>();
});

}  // namespace
}  // namespace onebox::blessing
