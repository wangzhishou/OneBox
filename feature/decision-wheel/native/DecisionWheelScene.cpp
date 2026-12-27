#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>
#include <vector>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::decisionwheel {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr float kTwoPi = 6.28318530718F;
constexpr float kDegToRad = kPi / 180.0F;
constexpr float kRadToDeg = 180.0F / kPi;

enum class WheelCommand : std::uint32_t {
    // float[16]: primary(3), secondary(3), tertiary(3), surface(3), onSurface(3), isDark
    SetTheme = 321,
    // float[6]: heroCenterX, heroCenterY, heroScale, pitchRad, yawRad, depthFactor
    SetLayout = 322,
    // payload: int32 count + float[count] pegStartDeg (0..360 clockwise from 12 o'clock)
    SetPegs = 323,
    // float[6]: targetAngleDeg, durationSec, winnerIndex, winnerStartDeg, winnerSweepDeg, boostFactor
    StartSpin = 324,
    // float[2]: deltaDeg, isDragging(0/1)
    DragDelta = 325,
    // float[1]: pressDepth (0..1)
    SetHubPress = 326,
    // float[3]: hasHighlight(0/1), startDeg, sweepDeg
    SetHighlight = 327,
    // float[2]: tiltX, tiltY
    SetTilt = 328,
    // float[2]: staticMode(0/1), paused(0/1)
    SetPlayback = 329,
    // payload: int32 width, int32 height, RGBA8 bytes
    UploadDialTexture = 330,
    // float[2]: snapAngleDeg, clearHighlight(0/1)
    SnapAngle = 331,
    // float[2]: deltaYawRad, deltaPitchRad (interactive 3D perspective orbit)
    OrbitDelta = 332,
};

struct Rgb {
    float r = 0.0F;
    float g = 0.0F;
    float b = 0.0F;
};

float hash01(std::uint32_t x) {
    x ^= x >> 16U;
    x *= 0x7FEB352DU;
    x ^= x >> 15U;
    x *= 0x846CA68BU;
    x ^= x >> 16U;
    return static_cast<float>(x & 0x00FFFFFFU) / 16777215.0F;
}

float normalizeDeg360(float deg) {
    float r = std::fmod(deg, 360.0F);
    if (r < 0.0F) r += 360.0F;
    return r;
}

// Smooth high-energy friction deceleration curve (cubic-bezier-like easeOutQuart/quint blend)
float evaluateSpinEasing(float t) {
    const float u = 1.0F - std::clamp(t, 0.0F, 1.0F);
    // Quintic-quartic hybrid: crisp fast start, long suspenseful final crawl
    const float u3 = u * u * u;
    const float u4 = u3 * u;
    const float u5 = u4 * u;
    return 1.0F - (0.35F * u3 + 0.40F * u4 + 0.25F * u5);
}

struct RippleSim {
    float x = 0.5F;
    float y = 0.55F;
    float age = -1.0F;
    float strength = 0.0F;
};

struct SparkSim {
    float x = 0.5F;
    float y = 0.55F;
    float vx = 0.0F;
    float vy = 0.0F;
    float size = 0.012F;
    float life = 0.0F;
    float maxLife = 1.0F;
    float rot = 0.0F;
    float spin = 0.0F;
    float tintMix = 0.0F;
};

struct WheelRuntimeState {
    bool paused = false;
    bool staticMode = false;
    bool dirtyFrame = true;

    float time = 0.0F;
    float angleDeg = 0.0F;
    float prevAngleDeg = 0.0F;
    float angularVelDegSec = 0.0F;

    // Spin trajectory state
    bool spinning = false;
    float spinElapsed = 0.0F;
    float spinDuration = 4.0F;
    float spinStartDeg = 0.0F;
    float spinTargetDeg = 0.0F;
    int spinWinnerIndex = -1;
    float spinWinnerStartDeg = 0.0F;
    float spinWinnerSweepDeg = 0.0F;
    int settledNonce = 0;

    // Manual drag tracking
    bool manualDragging = false;
    float manualDragDecay = 0.0F;

    // Articulated escapement pointer spring
    float pointerAngleRad = 0.0F;
    float pointerVelRad = 0.0F;

    // Hub press spring
    float hubPress = 0.0F;
    float targetHubPress = 0.0F;

    // Visual glow & highlight
    float settleGlow = 0.0F;
    float hasHighlight = 0.0F;
    float targetHighlight = 0.0F;
    float highlightStartDeg = 0.0F;
    float highlightSweepDeg = 0.0F;

    // Layout & camera
    float heroCenterX = 0.50F;
    float heroCenterY = 0.55F;
    float heroScale = 1.0F;
    float targetHeroCenterX = 0.50F;
    float targetHeroCenterY = 0.55F;
    float targetHeroScale = 1.0F;
    float pitchRad = 0.36F;
    float targetPitchRad = 0.36F;
    float yawRad = 0.0F;
    float targetYawRad = 0.0F;
    float depthFactor = 0.55F;
    float targetDepthFactor = 0.55F;
    float tiltX = 0.0F;
    float tiltY = 0.0F;
    float targetTiltX = 0.0F;
    float targetTiltY = 0.0F;

    // Theme
    Rgb primary{0.46F, 0.62F, 0.96F};
    Rgb secondary{0.58F, 0.54F, 0.84F};
    Rgb tertiary{0.82F, 0.64F, 0.44F};
    Rgb surface{0.16F, 0.17F, 0.22F};
    Rgb onSurface{0.92F, 0.93F, 0.96F};
    float isDark = 1.0F;

    // Weighted sector boundaries (degrees clockwise from 12 o'clock)
    std::vector<float> pegAnglesDeg;
    int lastSectorIndex = -1;
    int pegEventSeq = 0;
    float lastPegSpeedRadSec = 0.0F;
    bool lastPegWasDrag = false;

    std::size_t nextRipple = 0;
    std::array<RippleSim, DecisionWheel3DScene::kMaxRipples> ripples{};
    std::array<SparkSim, DecisionWheel3DScene::kMaxParticles> sparks{};
};

int findSectorAtAngle(const std::vector<float>& pegAnglesDeg, float wheelAngleDeg) {
    if (pegAnglesDeg.empty()) return -1;
    const float pointerAngle = normalizeDeg360(360.0F - std::fmod(wheelAngleDeg, 360.0F));
    const int n = static_cast<int>(pegAnglesDeg.size());
    for (int i = 0; i < n; ++i) {
        const float start = pegAnglesDeg[static_cast<std::size_t>(i)];
        const float end = (i + 1 < n) ? pegAnglesDeg[static_cast<std::size_t>(i + 1)] : 360.0F;
        if (pointerAngle >= start && pointerAngle < end) {
            return i;
        }
    }
    return n - 1;
}

void spawnRipple(WheelRuntimeState& st, float strength) {
    auto& r = st.ripples[st.nextRipple];
    r.x = st.heroCenterX;
    r.y = st.heroCenterY;
    r.age = 0.0F;
    r.strength = std::clamp(strength, 0.3F, 1.8F);
    st.nextRipple = (st.nextRipple + 1) % DecisionWheel3DScene::kMaxRipples;
}

void triggerSettleCelebration(WheelRuntimeState& st) {
    st.settleGlow = 1.0F;
    st.targetHighlight = 1.0F;
    st.highlightStartDeg = st.spinWinnerStartDeg;
    st.highlightSweepDeg = st.spinWinnerSweepDeg;
    spawnRipple(st, 1.35F);

    if (st.staticMode) return;
    const auto seedBase = static_cast<std::uint32_t>(st.settledNonce * 7919 + 20261227);
    for (std::size_t i = 0; i < st.sparks.size(); ++i) {
        auto& p = st.sparks[i];
        const std::uint32_t s = seedBase + static_cast<std::uint32_t>(i * 97U);
        // Radiate subtly around the upper dial / 12 o'clock winner zone
        const float ang = (hash01(s + 1U) - 0.5F) * kTwoPi;
        const float radius = 0.14F + hash01(s + 2U) * 0.24F * st.heroScale;
        const float speed = 0.08F + hash01(s + 3U) * 0.16F;
        p.x = st.heroCenterX + std::sin(ang) * radius * 0.72F;
        p.y = st.heroCenterY + std::cos(ang) * radius * 0.58F + 0.06F;
        p.vx = std::sin(ang) * speed;
        p.vy = std::cos(ang) * speed + 0.04F;
        p.size = 0.008F + hash01(s + 4U) * 0.011F;
        p.maxLife = 0.65F + hash01(s + 5U) * 0.65F;
        p.life = p.maxLife;
        p.rot = hash01(s + 6U) * kTwoPi;
        p.spin = (hash01(s + 7U) - 0.5F) * 2.4F;
        p.tintMix = hash01(s + 8U);
    }
}

void publishSnapshot(EngineContext& ctx, const WheelRuntimeState& st) {
    StateSnapshot snap{};
    snap.eventSequence = static_cast<std::uint32_t>(std::max(0, st.pegEventSeq));
    snap.eventStrength = std::clamp(st.lastPegSpeedRadSec / 18.0F, 0.08F, 1.0F);
    snap.integers[0] = static_cast<std::uint32_t>(std::max(0, st.pegEventSeq));
    snap.integers[1] = static_cast<std::uint32_t>(st.lastSectorIndex);
    snap.integers[2] = st.spinning ? 1U : 0U;
    snap.integers[3] = static_cast<std::uint32_t>(std::max(0, st.settledNonce));
    snap.integers[4] = static_cast<std::uint32_t>(st.spinWinnerIndex);
    snap.floats[0] = st.angleDeg;
    snap.floats[1] = st.lastPegSpeedRadSec;
    snap.floats[2] = st.lastPegWasDrag ? 1.0F : 0.0F;
    ctx.snapshots().publish(snap);
}

void syncScene(const WheelRuntimeState& st, DecisionWheel3DScene& scene) {
    scene.time = st.time;
    scene.wheelAngleRad = st.angleDeg * kDegToRad;
    scene.pointerDeflectRad = st.pointerAngleRad;
    scene.hubPressDepth = st.hubPress;
    scene.spinEnergy = std::clamp(std::abs(st.angularVelDegSec) / 720.0F, 0.0F, 1.0F);
    scene.settleGlow = st.settleGlow;
    scene.winnerStartRad = st.highlightStartDeg * kDegToRad;
    scene.winnerSweepRad = st.highlightSweepDeg * kDegToRad;
    scene.hasWinnerHighlight = st.hasHighlight;

    scene.heroCenterX = st.heroCenterX;
    scene.heroCenterY = st.heroCenterY;
    scene.heroScale = st.heroScale;
    scene.tiltX = st.tiltX;
    scene.tiltY = st.tiltY;
    scene.pitchRad = st.pitchRad;
    scene.yawRad = st.yawRad;
    scene.depthFactor = st.depthFactor;

    scene.isDarkTheme = st.isDark;
    scene.staticMode = st.staticMode ? 1.0F : 0.0F;
    scene.transparentBackground = true;

    scene.primaryColor = {st.primary.r, st.primary.g, st.primary.b, 1.0F};
    scene.secondaryColor = {st.secondary.r, st.secondary.g, st.secondary.b, 1.0F};
    scene.tertiaryColor = {st.tertiary.r, st.tertiary.g, st.tertiary.b, 1.0F};
    scene.surfaceColor = {st.surface.r, st.surface.g, st.surface.b, 1.0F};
    scene.onSurfaceColor = {st.onSurface.r, st.onSurface.g, st.onSurface.b, 1.0F};

    const std::size_t pCount = std::min(st.pegAnglesDeg.size(), DecisionWheel3DScene::kMaxPegs);
    scene.pegCount = static_cast<std::uint32_t>(pCount);
    for (std::size_t i = 0; i < pCount; ++i) {
        scene.pegAnglesRad[i] = st.pegAnglesDeg[i] * kDegToRad;
    }

    for (std::size_t i = 0; i < DecisionWheel3DScene::kMaxRipples; ++i) {
        const auto& r = st.ripples[i];
        scene.ripples[i] = {r.x, r.y, r.age, r.strength};
    }

    std::uint32_t activeSparks = 0;
    if (!st.staticMode) {
        for (const auto& p : st.sparks) {
            if (p.life <= 0.0F) continue;
            const float normLife = std::clamp(p.life / std::max(p.maxLife, 0.01F), 0.0F, 1.0F);
            const float fade = normLife * normLife;
            scene.particles[activeSparks++] = {
                p.x, p.y, p.size * (0.6F + 0.4F * normLife), fade * 0.78F, p.rot, p.tintMix
            };
        }
    }
    scene.particleCount = activeSparks;
}

class DecisionWheelStageScene final : public IGame {
public:
    void onStart(EngineContext& context) override {
        (void)context;
    }

    void onAttach(EngineContext& context) override {
        context.audioEnabled = false;
        context.supportsIdle = true;
        context.maxFps = 0.0F; // Full native 60/120fps via Swappy during spin, idle sleep when still

        auto& registry = context.registry();
        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        cam.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        cam.bloomStrength = 0.0F;
        cam.toneMappingExposure = 0.0F;

        const Entity sceneEntity = registry.create();
        auto& scene = registry.add<DecisionWheel3DScene>(sceneEntity);
        auto& st = registry.add<WheelRuntimeState>(sceneEntity);
        syncScene(st, scene);

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<WheelRuntimeState>();
            auto& scenes = ctx.registry().pool<DecisionWheel3DScene>();
            if (states.empty() || scenes.empty()) return;

            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) {
                ctx.idle = true;
                return;
            }

            const float stepDt = std::clamp(dt, 0.0F, 0.05F);
            st.time += stepDt;

            const float smoothFast = 1.0F - std::exp(-stepDt * 11.0F);
            const float smoothTilt = 1.0F - std::exp(-stepDt * 8.0F);
            st.heroCenterX += (st.targetHeroCenterX - st.heroCenterX) * smoothFast;
            st.heroCenterY += (st.targetHeroCenterY - st.heroCenterY) * smoothFast;
            st.heroScale += (st.targetHeroScale - st.heroScale) * smoothFast;
            st.pitchRad += (st.targetPitchRad - st.pitchRad) * smoothFast;
            st.yawRad += (st.targetYawRad - st.yawRad) * smoothFast;
            st.depthFactor += (st.targetDepthFactor - st.depthFactor) * smoothFast;
            st.tiltX += (st.targetTiltX - st.tiltX) * smoothTilt;
            st.tiltY += (st.targetTiltY - st.tiltY) * smoothTilt;
            st.hubPress += (st.targetHubPress - st.hubPress) * (1.0F - std::exp(-stepDt * 18.0F));
            st.hasHighlight += (st.targetHighlight - st.hasHighlight) * (1.0F - std::exp(-stepDt * 7.0F));
            st.settleGlow = std::max(0.0F, st.settleGlow - stepDt * 0.85F);

            bool snapshotNeeded = false;
            st.prevAngleDeg = st.angleDeg;

            if (st.spinning) {
                if (st.staticMode) {
                    st.angleDeg = st.spinTargetDeg;
                    st.angularVelDegSec = 0.0F;
                    st.spinning = false;
                    st.settledNonce++;
                    triggerSettleCelebration(st);
                    snapshotNeeded = true;
                } else {
                    st.spinElapsed += stepDt;
                    const float progress = std::clamp(st.spinElapsed / std::max(st.spinDuration, 0.2F), 0.0F, 1.0F);
                    const float eased = evaluateSpinEasing(progress);
                    st.angleDeg = st.spinStartDeg + (st.spinTargetDeg - st.spinStartDeg) * eased;
                    st.angularVelDegSec = (stepDt > 1e-5F)
                        ? (st.angleDeg - st.prevAngleDeg) / stepDt
                        : 0.0F;

                    if (progress >= 1.0F) {
                        st.angleDeg = st.spinTargetDeg;
                        st.angularVelDegSec = 0.0F;
                        st.spinning = false;
                        st.settledNonce++;
                        triggerSettleCelebration(st);
                        snapshotNeeded = true;
                    }
                }
            } else if (!st.manualDragging) {
                st.angularVelDegSec *= std::exp(-stepDt * 14.0F);
            }

            // Detect weighted peg crossings (works for both active spin and manual finger drag!)
            if (!st.pegAnglesDeg.empty()) {
                const int currSector = findSectorAtAngle(st.pegAnglesDeg, st.angleDeg);
                if (st.lastSectorIndex >= 0 && currSector != st.lastSectorIndex) {
                    const float delta = st.angleDeg - st.prevAngleDeg;
                    const float dir = (delta >= 0.0F) ? 1.0F : -1.0F;
                    const float speedRadSec = std::abs(st.angularVelDegSec) * kDegToRad;
                    // Physical impulse into the 3D escapement flapper spring
                    const float impulse = std::clamp(4.2F + speedRadSec * 0.58F, 4.2F, 13.5F);
                    st.pointerVelRad += dir * impulse;
                    st.pointerAngleRad = std::clamp(st.pointerAngleRad + dir * 0.08F, -0.68F, 0.68F);

                    st.pegEventSeq++;
                    st.lastPegSpeedRadSec = std::max(speedRadSec, 0.6F);
                    st.lastPegWasDrag = !st.spinning;
                    snapshotNeeded = true;
                }
                st.lastSectorIndex = currSector;
            }

            // 2nd-order damped spring physics for 12 o'clock escapement pointer
            {
                constexpr float kSpring = 420.0F;
                constexpr float kDamping = 18.0F;
                const float force = -st.pointerAngleRad * kSpring - st.pointerVelRad * kDamping;
                st.pointerVelRad += force * stepDt;
                st.pointerAngleRad = std::clamp(st.pointerAngleRad + st.pointerVelRad * stepDt, -0.68F, 0.68F);
            }

            // Advance ripples & sparks
            bool activeFx = false;
            for (auto& r : st.ripples) {
                if (r.age >= 0.0F) {
                    r.age += stepDt;
                    if (r.age > 1.35F) {
                        r.age = -1.0F;
                    } else {
                        activeFx = true;
                    }
                }
            }
            for (auto& p : st.sparks) {
                if (p.life > 0.0F) {
                    p.life -= stepDt;
                    p.x += p.vx * stepDt;
                    p.y += p.vy * stepDt;
                    p.vx *= std::exp(-stepDt * 1.8F);
                    p.vy *= std::exp(-stepDt * 1.8F);
                    p.rot += p.spin * stepDt;
                    if (p.life > 0.0F) activeFx = true;
                }
            }

            syncScene(st, scene);
            if (snapshotNeeded) {
                publishSnapshot(ctx, st);
            }

            // Idle sleep check for zero battery drain when stationary
            const bool layoutMoving =
                std::abs(st.heroCenterX - st.targetHeroCenterX) > 0.0008F ||
                std::abs(st.heroCenterY - st.targetHeroCenterY) > 0.0008F ||
                std::abs(st.heroScale - st.targetHeroScale) > 0.001F ||
                std::abs(st.pitchRad - st.targetPitchRad) > 0.001F ||
                std::abs(st.yawRad - st.targetYawRad) > 0.001F ||
                std::abs(st.depthFactor - st.targetDepthFactor) > 0.002F ||
                std::abs(st.tiltX - st.targetTiltX) > 0.002F ||
                std::abs(st.tiltY - st.targetTiltY) > 0.002F ||
                std::abs(st.hubPress - st.targetHubPress) > 0.002F ||
                std::abs(st.hasHighlight - st.targetHighlight) > 0.003F;
            const bool pointerMoving =
                std::abs(st.pointerAngleRad) > 0.002F || std::abs(st.pointerVelRad) > 0.01F;
            const bool glowActive = st.settleGlow > 0.003F;

            if (!st.spinning && !st.manualDragging && !layoutMoving && !pointerMoving && !activeFx && !glowActive && !st.dirtyFrame) {
                ctx.idle = true;
            } else {
                st.dirtyFrame = false;
                ctx.idle = false;
            }
        });
    }

    void onCommand(EngineContext& context, const Command& command) override {
        handleMessage(context, command.type, command.payload.data(), command.payloadSize);
    }

    void onPayload(EngineContext& context, std::uint32_t type, const std::uint8_t* data, std::size_t size) override {
        handleMessage(context, type, data, size);
    }

    void onDetach(EngineContext& context) override {
        (void)context;
    }

private:
    void handleMessage(EngineContext& context, std::uint32_t type, const std::uint8_t* data, std::size_t size) {
        auto& states = context.registry().pool<WheelRuntimeState>();
        auto& scenes = context.registry().pool<DecisionWheel3DScene>();
        if (states.empty() || scenes.empty()) return;
        auto& st = states.front();
        auto& scene = scenes.front();

        const auto readFloat = [&](std::size_t offset) -> float {
            if (!data || offset + 4 > size) return 0.0F;
            float v = 0.0F;
            std::memcpy(&v, data + offset, sizeof(float));
            return v;
        };
        const auto readInt32 = [&](std::size_t offset) -> std::int32_t {
            if (!data || offset + 4 > size) return 0;
            std::int32_t v = 0;
            std::memcpy(&v, data + offset, sizeof(std::int32_t));
            return v;
        };

        switch (static_cast<WheelCommand>(type)) {
            case WheelCommand::SetTheme: {
                if (size < 64) return;
                st.primary = {readFloat(0), readFloat(4), readFloat(8)};
                st.secondary = {readFloat(12), readFloat(16), readFloat(20)};
                st.tertiary = {readFloat(24), readFloat(28), readFloat(32)};
                st.surface = {readFloat(36), readFloat(40), readFloat(44)};
                st.onSurface = {readFloat(48), readFloat(52), readFloat(56)};
                st.isDark = readFloat(60) > 0.5F ? 1.0F : 0.0F;
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            case WheelCommand::SetLayout: {
                if (size < 20) return;
                st.targetHeroCenterX = std::clamp(readFloat(0), 0.15F, 0.85F);
                st.targetHeroCenterY = std::clamp(readFloat(4), 0.20F, 0.80F);
                st.targetHeroScale = std::clamp(readFloat(8), 0.55F, 1.20F);
                st.targetPitchRad = std::clamp(readFloat(12), 0.0F, 1.05F);
                st.targetYawRad = std::clamp(readFloat(16), -0.90F, 0.90F);
                if (size >= 24) {
                    st.targetDepthFactor = std::clamp(readFloat(20), 0.0F, 1.0F);
                }
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            case WheelCommand::SetPegs: {
                if (size < 4) return;
                const int count = std::clamp(readInt32(0), 0, static_cast<int>(DecisionWheel3DScene::kMaxPegs));
                if (size < static_cast<std::size_t>(4 + count * 4)) return;
                st.pegAnglesDeg.resize(static_cast<std::size_t>(count));
                for (int i = 0; i < count; ++i) {
                    st.pegAnglesDeg[static_cast<std::size_t>(i)] = readFloat(static_cast<std::size_t>(4 + i * 4));
                }
                st.lastSectorIndex = findSectorAtAngle(st.pegAnglesDeg, st.angleDeg);
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            case WheelCommand::StartSpin: {
                if (size < 24) return;
                st.spinStartDeg = st.angleDeg;
                st.spinTargetDeg = readFloat(0);
                st.spinDuration = std::clamp(readFloat(4), 0.6F, 12.0F);
                st.spinWinnerIndex = static_cast<int>(std::lround(readFloat(8)));
                st.spinWinnerStartDeg = readFloat(12);
                st.spinWinnerSweepDeg = readFloat(16);
                st.spinElapsed = 0.0F;
                st.spinning = true;
                st.manualDragging = false;
                st.targetHighlight = 0.0F;
                st.settleGlow = 0.0F;
                spawnRipple(st, 0.65F);
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            case WheelCommand::DragDelta: {
                if (size < 8 || st.spinning) return;
                const float deltaDeg = readFloat(0);
                const bool dragging = readFloat(4) > 0.5F;
                st.manualDragging = dragging;
                if (dragging) {
                    st.angleDeg += deltaDeg;
                    st.angularVelDegSec = deltaDeg * 60.0F;
                    st.targetHighlight = 0.0F;
                }
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            case WheelCommand::SetHubPress: {
                if (size < 4) return;
                st.targetHubPress = std::clamp(readFloat(0), 0.0F, 1.0F);
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            case WheelCommand::SetHighlight: {
                if (size < 12) return;
                st.targetHighlight = std::clamp(readFloat(0), 0.0F, 1.0F);
                st.highlightStartDeg = readFloat(4);
                st.highlightSweepDeg = readFloat(8);
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            case WheelCommand::SetTilt: {
                if (size < 8) return;
                st.targetTiltX = std::clamp(readFloat(0), -1.0F, 1.0F);
                st.targetTiltY = std::clamp(readFloat(4), -1.0F, 1.0F);
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            case WheelCommand::SetPlayback: {
                if (size < 8) return;
                st.staticMode = readFloat(0) > 0.5F;
                st.paused = readFloat(4) > 0.5F;
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            case WheelCommand::UploadDialTexture: {
                if (size < 8) return;
                const int w = readInt32(0);
                const int h = readInt32(4);
                if (w <= 0 || h <= 0 || w > 2048 || h > 2048) return;
                const std::size_t expected = static_cast<std::size_t>(w) * static_cast<std::size_t>(h) * 4U;
                if (size < 8U + expected) return;
                scene.dialTexWidth = static_cast<std::uint32_t>(w);
                scene.dialTexHeight = static_cast<std::uint32_t>(h);
                scene.dialTexRgba.assign(data + 8, data + 8 + expected);
                scene.dialTexRevision++;
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            case WheelCommand::SnapAngle: {
                if (size < 8) return;
                st.spinning = false;
                st.manualDragging = false;
                st.angleDeg = readFloat(0);
                st.prevAngleDeg = st.angleDeg;
                st.angularVelDegSec = 0.0F;
                if (readFloat(4) > 0.5F) {
                    st.targetHighlight = 0.0F;
                    st.hasHighlight = 0.0F;
                }
                st.lastSectorIndex = findSectorAtAngle(st.pegAnglesDeg, st.angleDeg);
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            case WheelCommand::OrbitDelta: {
                if (size < 8) return;
                const float dYaw = std::clamp(readFloat(0), -0.5F, 0.5F);
                const float dPitch = std::clamp(readFloat(4), -0.4F, 0.4F);
                st.targetYawRad = std::clamp(st.targetYawRad + dYaw, -0.88F, 0.88F);
                st.targetPitchRad = std::clamp(st.targetPitchRad + dPitch, 0.08F, 1.05F);
                st.dirtyFrame = true;
                context.idle = st.paused;
                break;
            }
            default:
                break;
        }
    }
};

const bool kDecisionWheelStageRegistered = GameRegistry::registerGame("decision_wheel_stage", [] {
    return std::make_unique<DecisionWheelStageScene>();
});

}  // namespace
}  // namespace onebox::decisionwheel
