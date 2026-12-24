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
#include "onebox/math/Math3D.hpp"

namespace onebox::iching {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr float kTau = 6.28318530717958647692F;
constexpr float kFloorY = -0.52F;
constexpr float kCoinRestY = kFloorY + 0.12F;
constexpr float kCoinScale = 0.84F;
constexpr int kBurstParticlesPerCoin = 24;

using Rgb = std::array<float, 3>;

Rgb mixRgb(const Rgb& a, const Rgb& b, float t) {
    const float k = std::clamp(t, 0.0F, 1.0F);
    return {
        a[0] + (b[0] - a[0]) * k,
        a[1] + (b[1] - a[1]) * k,
        a[2] + (b[2] - a[2]) * k,
    };
}

enum class IChingCommand : std::uint32_t {
    SetTheme = 256,        // float[25]: 8 * rgb + isDark (100 bytes)
    StartToss = 257,       // int32[5]: coin0Front, coin1Front, coin2Front, durationMs, completedLines
    SetIdle = 258,         // empty
    SetLanded = 259,       // int32[4]: coin0Front, coin1Front, coin2Front, completedLines
    OrbitDelta = 260,      // float[3]: deltaYaw, deltaPitch, zoomFactor
    TriggerNudge = 261,    // empty (轻点舞台俏皮弹跳互动)
    SetFraming = 262,      // float[3]: targetOffsetX, targetOffsetY, distScale
    SetAudioEnabled = 263, // int32[1]: 0 or 1
};

// 柔和五声音阶金属清音
constexpr std::array<float, 5> kChimeHz{587.33F, 659.25F, 783.99F, 880.00F, 1046.50F};

struct ThemePalette {
    Rgb primary{0.46F, 0.66F, 0.98F};
    Rgb primaryContainer{0.82F, 0.89F, 1.00F};
    Rgb onPrimaryContainer{0.08F, 0.14F, 0.28F};
    Rgb secondary{0.58F, 0.56F, 0.78F};
    Rgb secondaryContainer{0.86F, 0.86F, 0.94F};
    Rgb tertiary{0.88F, 0.52F, 0.44F};
    Rgb surfaceContainer{0.93F, 0.94F, 0.97F};
    Rgb onSurface{0.10F, 0.11F, 0.15F};
    float isDark = 0.0F;
};

struct CoinSim {
    Vec3 restPos{0.0F, kCoinRestY, 0.0F};
    Vec3 startPos{0.0F, kCoinRestY, 0.0F};
    Vec3 targetPos{0.0F, kCoinRestY, 0.0F};
    Vec3 pos{0.0F, kCoinRestY, 0.0F};
    Quat orientation{};
    bool targetFront = true;
    float startFlipAngle = 0.0F;
    float totalHalfTurns = 6.0F;
    float peakHeight = 2.0F;
    float wobbleZ = 0.24F;
    float staggerSec = 0.0F;
    float flightSec = 0.78F;
    float elapsedSec = 0.0F;
    bool landedNotified = false;
    float glowBoost = 0.0F;
    float squash = 0.0F;
    float nudgeJump = 0.0F;
    float restYaw = 0.0F;
};

struct SparkParticle {
    Vec3 pos{0.0F, 0.0F, 0.0F};
    Vec3 vel{0.0F, 0.0F, 0.0F};
    float life = 0.0F;
    float maxLife = 1.0F;
    float size = 1.0F;
    float shapeMode = 1.0F;
};

enum class StageMode {
    Idle,
    Tossing,
    Landed,
};

struct SceneState {
    StageMode mode = StageMode::Idle;
    bool paused = false;
    bool audioEnabled = true;
    int completedLines = 0;

    float time = 0.0F;
    float orbitYaw = 0.0F;
    float orbitPitch = 0.0F;
    float velYaw = 0.0F;
    float velPitch = 0.0F;
    float zoom = 1.0F;
    float targetZoom = 1.0F;

    // 响应式取景偏移（竖屏居中略偏上避开底部坞，横屏偏左避开右侧面板）
    float frameOffsetX = 0.0F;
    float frameOffsetY = -0.18F;
    float frameDistScale = 1.0F;

    std::array<CoinSim, IChing3DScene::kCoinCount> coins{};
    std::vector<SparkParticle> sparks;

    ThemePalette theme{};
    ThemePalette targetTheme{};
    bool themeInitialized = false;

    std::uint32_t hapticSeq = 0;
    float lastHapticStrength = 0.0F;
    float snapshotTimer = 0.0F;
};

float hashFloat(int seed) {
    std::uint32_t x = static_cast<std::uint32_t>(seed) * 747796405U + 2891336453U;
    x = ((x >> ((x >> 28U) + 4U)) ^ x) * 277803737U;
    x = (x >> 22U) ^ x;
    return static_cast<float>(x & 0xFFFFU) / 65535.0F;
}

void lerpPalette(ThemePalette& cur, const ThemePalette& target, float t) {
    cur.primary = mixRgb(cur.primary, target.primary, t);
    cur.primaryContainer = mixRgb(cur.primaryContainer, target.primaryContainer, t);
    cur.onPrimaryContainer = mixRgb(cur.onPrimaryContainer, target.onPrimaryContainer, t);
    cur.secondary = mixRgb(cur.secondary, target.secondary, t);
    cur.secondaryContainer = mixRgb(cur.secondaryContainer, target.secondaryContainer, t);
    cur.tertiary = mixRgb(cur.tertiary, target.tertiary, t);
    cur.surfaceContainer = mixRgb(cur.surfaceContainer, target.surfaceContainer, t);
    cur.onSurface = mixRgb(cur.onSurface, target.onSurface, t);
    cur.isDark += (target.isDark - cur.isDark) * t;
}

std::array<Vec3, 3> idleRowPositions() {
    return {{
        {-1.46F, kCoinRestY, 0.06F},
        { 0.00F, kCoinRestY, -0.06F},
        { 1.46F, kCoinRestY, 0.06F},
    }};
}

std::array<Vec3, 3> landedTrianglePositions() {
    return {{
        { 0.00F, kCoinRestY, -0.78F},
        {-1.12F, kCoinRestY,  0.54F},
        { 1.12F, kCoinRestY,  0.54F},
    }};
}

// 分段抛物线 + 两段阻尼弹跳（与物理触地节奏严丝合缝）
float evalCoinHeight(float t, float peak) {
    if (t <= 0.68F) {
        const float u = t / 0.68F;
        return 4.0F * peak * u * (1.0F - u);
    }
    if (t <= 0.87F) {
        const float u = (t - 0.68F) / 0.19F;
        return 4.0F * (peak * 0.20F) * u * (1.0F - u);
    }
    const float u = std::clamp((t - 0.87F) / 0.13F, 0.0F, 1.0F);
    return 4.0F * (peak * 0.055F) * u * (1.0F - u);
}

// 空中高速翻滚，首次触地后柔和收正到精确正反面
float evalCoinFlipAngle(float t, float totalHalfTurns) {
    const float inv = 1.0F - std::clamp(t, 0.0F, 1.0F);
    const float ease = 1.0F - inv * inv * inv;
    const float clamped = t >= 0.94F ? 1.0F : ease;
    return totalHalfTurns * kPi * clamped;
}

void spawnCoinSparks(SceneState& st, const Vec3& origin, int count, float strength) {
    const int seedBase = static_cast<int>(st.time * 1000.0F) + static_cast<int>(st.sparks.size()) * 17;
    for (int i = 0; i < count; ++i) {
        const float a = hashFloat(seedBase + i * 19) * kTau;
        const float spd = (0.85F + hashFloat(seedBase + i * 37) * 1.65F) * strength;
        SparkParticle p{};
        p.pos = {origin.x + std::cos(a) * 0.22F, origin.y + 0.06F, origin.z + std::sin(a) * 0.22F};
        p.vel = {
            std::cos(a) * spd,
            (0.85F + hashFloat(seedBase + i * 53) * 1.25F) * strength,
            std::sin(a) * spd,
        };
        p.life = 0.0F;
        p.maxLife = 0.45F + hashFloat(seedBase + i * 71) * 0.45F;
        p.size = 0.65F + hashFloat(seedBase + i * 29) * 0.85F;
        p.shapeMode = (i % 3 == 0) ? 1.0F : 0.0F;
        st.sparks.push_back(p);
    }
    if (st.sparks.size() > 140) {
        st.sparks.erase(st.sparks.begin(), st.sparks.begin() + static_cast<std::ptrdiff_t>(st.sparks.size() - 140));
    }
}

void pushSnapshot(EngineContext& context, const SceneState& st) {
    StateSnapshot snapshot{};
    snapshot.eventSequence = st.hapticSeq;
    snapshot.eventStrength = st.lastHapticStrength;
    snapshot.integers[0] = static_cast<std::uint32_t>(st.mode);
    snapshot.integers[1] = static_cast<std::uint32_t>(st.completedLines);
    snapshot.floats[0] = st.time;
    context.snapshots().publish(snapshot);
}

class IChingDivination3DScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.supportsIdle = true;
        context.maxFps = 60.0F;
        auto& registry = context.registry();
        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        cam.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        cam.bloomStrength = 0.08F;
        cam.toneMappingExposure = 0.0F;

        const Entity sceneEntity = registry.create();
        auto& scene = registry.add<IChing3DScene>(sceneEntity);
        scene.transparentBackground = true;
        scene.floorY = kFloorY;

        auto& st = registry.add<SceneState>(sceneEntity);
        const auto rowPos = idleRowPositions();
        for (std::size_t i = 0; i < 3; ++i) {
            st.coins[i].restPos = rowPos[i];
            st.coins[i].startPos = rowPos[i];
            st.coins[i].targetPos = rowPos[i];
            st.coins[i].pos = rowPos[i];
            st.coins[i].targetFront = true;
            st.coins[i].restYaw = (static_cast<float>(i) - 1.0F) * 0.14F;
            st.coins[i].orientation = Quat::fromAxisAngle({0.0F, 1.0F, 0.0F}, st.coins[i].restYaw);
        }

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<SceneState>();
            auto& scenes = ctx.registry().pool<IChing3DScene>();
            auto& cams = ctx.registry().pool<Camera2D>();
            if (states.empty() || scenes.empty()) return;

            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) return;

            st.time += dt;
            lerpPalette(st.theme, st.targetTheme, std::min(1.0F, dt * 8.0F));

            if (!cams.empty()) {
                cams.front().bloomStrength = 0.04F + st.theme.isDark * 0.09F;
            }

            // 镜头惯性阻尼与柔和回正
            st.orbitYaw += st.velYaw * dt;
            st.orbitPitch = std::clamp(st.orbitPitch + st.velPitch * dt, -0.22F, 0.34F);
            const float damp = std::exp(-dt * 5.8F);
            st.velYaw *= damp;
            st.velPitch *= damp;
            // 松手后缓慢回正到舒适俯角，保持轻快克制
            if (std::abs(st.velYaw) < 0.02F && std::abs(st.velPitch) < 0.02F) {
                const float springBack = std::min(1.0F, dt * 2.4F);
                st.orbitYaw += (0.0F - st.orbitYaw) * springBack;
                st.orbitPitch += (0.0F - st.orbitPitch) * springBack;
            }
            st.zoom += (st.targetZoom - st.zoom) * std::min(1.0F, dt * 8.0F);

            // 更新三枚 3D 铜钱物理与表现状态
            for (std::size_t i = 0; i < 3; ++i) {
                auto& c = st.coins[i];
                c.glowBoost = std::max(0.0F, c.glowBoost - dt * 1.4F);
                c.squash += (0.0F - c.squash) * std::min(1.0F, dt * 14.0F);

                if (st.mode == StageMode::Tossing) {
                    c.elapsedSec += dt;
                    const float localSec = c.elapsedSec - c.staggerSec;
                    if (localSec <= 0.0F) {
                        // 起跳前蓄力微压
                        const float prep = std::clamp(c.elapsedSec / std::max(0.01F, c.staggerSec), 0.0F, 1.0F);
                        c.pos = c.startPos;
                        c.squash = -0.10F * std::sin(prep * kPi);
                    } else {
                        const float t = std::clamp(localSec / std::max(0.18F, c.flightSec), 0.0F, 1.0F);
                        const float smoothXZ = t * t * (3.0F - 2.0F * t);
                        const float h = evalCoinHeight(t, c.peakHeight);
                        c.pos = {
                            c.startPos.x + (c.targetPos.x - c.startPos.x) * smoothXZ,
                            kCoinRestY + h,
                            c.startPos.z + (c.targetPos.z - c.startPos.z) * smoothXZ,
                        };
                        const float flipX = c.startFlipAngle + evalCoinFlipAngle(t, c.totalHalfTurns);
                        const float wobbleZ = c.wobbleZ * std::sin(t * kPi) * (1.0F - t);
                        const float spinY = c.restYaw + (1.0F - smoothXZ) * 0.45F * (i == 1 ? -1.0F : 1.0F);
                        const Quat qY = Quat::fromAxisAngle({0.0F, 1.0F, 0.0F}, spinY);
                        const Quat qX = Quat::fromAxisAngle({1.0F, 0.0F, 0.0F}, flipX);
                        const Quat qZ = Quat::fromAxisAngle({0.0F, 0.0F, 1.0F}, wobbleZ);
                        c.orientation = (qY * qZ * qX).normalized();

                        // 首次触地瞬间触发微震 + 粒子迸发 + 弹性压扁
                        if (t >= 0.68F && !c.landedNotified) {
                            c.landedNotified = true;
                            c.squash = -0.16F;
                            c.glowBoost = 1.0F;
                            spawnCoinSparks(st, {c.pos.x, kCoinRestY, c.pos.z}, kBurstParticlesPerCoin, 1.05F);
                            ++st.hapticSeq;
                            st.lastHapticStrength = 0.55F;
                            if (st.audioEnabled) {
                                const float hz = kChimeHz[(i + static_cast<std::size_t>(st.completedLines)) % kChimeHz.size()];
                                ctx.audioEvents().push(AudioEvent{hz, 0.055F, 0.14F});
                            }
                            pushSnapshot(ctx, st);
                        }
                    }
                } else {
                    // Idle / Landed 态：柔和悬浮呼吸 + 点击轻跳回弹
                    const float smooth = std::min(1.0F, dt * 7.5F);
                    const float phase = st.time * 1.9F + static_cast<float>(i) * 1.15F;
                    const float idleBob = (st.mode == StageMode::Idle)
                        ? (0.14F + 0.075F * std::sin(phase))
                        : (0.025F + 0.015F * std::sin(phase));

                    float jumpOffset = 0.0F;
                    float jumpFlip = 0.0F;
                    if (c.nudgeJump > 0.0F) {
                        c.nudgeJump = std::max(0.0F, c.nudgeJump - dt * 2.2F);
                        const float u = 1.0F - c.nudgeJump;
                        jumpOffset = 0.72F * std::sin(u * kPi);
                        jumpFlip = u * kTau;
                    }

                    c.pos.x += (c.targetPos.x - c.pos.x) * smooth;
                    c.pos.z += (c.targetPos.z - c.pos.z) * smooth;
                    const float desiredY = kCoinRestY + idleBob + jumpOffset;
                    c.pos.y += (desiredY - c.pos.y) * std::min(1.0F, dt * 11.0F);

                    // Idle 态略微向镜头前倾，一眼看清卦纹与方孔；Landed 态平卧显露正反
                    const float tiltToCam = (st.mode == StageMode::Idle) ? 0.42F : 0.06F;
                    const float baseFaceX = c.targetFront ? tiltToCam : (kPi - tiltToCam);
                    const float swayX = std::sin(phase * 0.85F) * (st.mode == StageMode::Idle ? 0.08F : 0.02F);
                    const float swayZ = std::cos(phase * 0.72F) * (st.mode == StageMode::Idle ? 0.09F : 0.02F);
                    const Quat targetQ = (
                        Quat::fromAxisAngle({0.0F, 1.0F, 0.0F}, c.restYaw + std::sin(phase * 0.5F) * 0.06F) *
                        Quat::fromAxisAngle({0.0F, 0.0F, 1.0F}, swayZ) *
                        Quat::fromAxisAngle({1.0F, 0.0F, 0.0F}, baseFaceX + swayX + jumpFlip)
                    ).normalized();
                    c.orientation = Quat::slerp(c.orientation, targetQ, std::min(1.0F, dt * 9.0F));
                }
            }

            // 更新粒子
            for (auto& p : st.sparks) {
                p.life += dt;
                p.pos.x += p.vel.x * dt;
                p.pos.y += p.vel.y * dt;
                p.pos.z += p.vel.z * dt;
                p.vel.x *= std::exp(-dt * 2.4F);
                p.vel.y = p.vel.y * std::exp(-dt * 2.0F) - 1.6F * dt;
                p.vel.z *= std::exp(-dt * 2.4F);
            }
            st.sparks.erase(
                std::remove_if(st.sparks.begin(), st.sparks.end(), [](const SparkParticle& p) {
                    return p.life >= p.maxLife;
                }),
                st.sparks.end()
            );

            // 相机位置（轻快微俯视，跟随横竖屏取景偏移）
            const float baseDist = 6.25F * st.frameDistScale / std::clamp(st.zoom, 0.78F, 1.35F);
            const float pitch = std::clamp(0.76F + st.orbitPitch, 0.42F, 1.24F);
            const float yaw = st.orbitYaw;
            const Vec3 target{st.frameOffsetX, st.frameOffsetY, 0.05F};
            const Vec3 desiredCam{
                target.x + baseDist * std::cos(pitch) * std::sin(yaw),
                target.y + baseDist * std::sin(pitch),
                target.z + baseDist * std::cos(pitch) * std::cos(yaw),
            };
            const float camSmooth = std::min(1.0F, dt * 8.5F);
            scene.cameraPos = {
                scene.cameraPos.x + (desiredCam.x - scene.cameraPos.x) * camSmooth,
                scene.cameraPos.y + (desiredCam.y - scene.cameraPos.y) * camSmooth,
                scene.cameraPos.z + (desiredCam.z - scene.cameraPos.z) * camSmooth,
            };
            scene.cameraTarget = {
                scene.cameraTarget.x + (target.x - scene.cameraTarget.x) * camSmooth,
                scene.cameraTarget.y + (target.y - scene.cameraTarget.y) * camSmooth,
                scene.cameraTarget.z + (target.z - scene.cameraTarget.z) * camSmooth,
            };
            scene.cameraUp = {0.0F, 1.0F, 0.0F};
            scene.fovDegrees = 38.0F;
            scene.time = st.time;
            scene.isDarkTheme = st.theme.isDark;
            scene.transparentBackground = true;
            scene.floorY = kFloorY;

            scene.primaryColor = {st.theme.primary[0], st.theme.primary[1], st.theme.primary[2], 1.0F};
            scene.primaryContainerColor = {st.theme.primaryContainer[0], st.theme.primaryContainer[1], st.theme.primaryContainer[2], 1.0F};
            scene.onPrimaryContainerColor = {st.theme.onPrimaryContainer[0], st.theme.onPrimaryContainer[1], st.theme.onPrimaryContainer[2], 1.0F};
            scene.secondaryColor = {st.theme.secondary[0], st.theme.secondary[1], st.theme.secondary[2], 1.0F};
            scene.secondaryContainerColor = {st.theme.secondaryContainer[0], st.theme.secondaryContainer[1], st.theme.secondaryContainer[2], 1.0F};
            scene.tertiaryColor = {st.theme.tertiary[0], st.theme.tertiary[1], st.theme.tertiary[2], 1.0F};
            scene.surfaceContainerColor = {st.theme.surfaceContainer[0], st.theme.surfaceContainer[1], st.theme.surfaceContainer[2], 1.0F};
            scene.onSurfaceColor = {st.theme.onSurface[0], st.theme.onSurface[1], st.theme.onSurface[2], 1.0F};

            for (std::size_t i = 0; i < 3; ++i) {
                auto& out = scene.coins[i];
                out.emblemIndex = static_cast<int>(i);
                out.position = st.coins[i].pos;
                out.orientation = st.coins[i].orientation;
                out.scale = kCoinScale;
                out.glowBoost = st.coins[i].glowBoost;
                out.squash = st.coins[i].squash;
            }

            scene.particles.clear();
            scene.particles.reserve(st.sparks.size());
            for (const auto& sp : st.sparks) {
                const float ratio = 1.0F - std::clamp(sp.life / std::max(0.01F, sp.maxLife), 0.0F, 1.0F);
                const Rgb col = mixRgb(st.theme.tertiary, st.theme.primary, ratio);
                scene.particles.push_back(IChingParticle3D{
                    sp.pos.x, sp.pos.y, sp.pos.z,
                    col[0], col[1], col[2],
                    sp.size * (0.55F + 0.85F * ratio),
                    ratio * 1.10F,
                    sp.life * 6.5F,
                    sp.shapeMode,
                });
            }
            ++scene.particlesRevision;

            st.snapshotTimer += dt;
            if (st.snapshotTimer >= 0.12F) {
                st.snapshotTimer = 0.0F;
                pushSnapshot(ctx, st);
            }
        });
    }

    void onStart(EngineContext& context) override {
        auto& states = context.registry().pool<SceneState>();
        if (states.empty()) return;
        pushSnapshot(context, states.front());
    }

    void onCommand(EngineContext& context, const Command& command) override {
        auto& states = context.registry().pool<SceneState>();
        if (states.empty()) return;
        auto& st = states.front();
        if (command.type == static_cast<std::uint32_t>(CommonCommand::Pause)) {
            st.paused = true;
            context.idle = true;
        } else if (command.type == static_cast<std::uint32_t>(CommonCommand::Resume)) {
            st.paused = false;
            context.idle = false;
        }
    }

    void onDetach(EngineContext& context) override {
        (void)context;
    }

    void onPayload(EngineContext& context, std::uint32_t type, const std::uint8_t* data, std::size_t size) override {
        auto& states = context.registry().pool<SceneState>();
        if (states.empty()) return;
        auto& st = states.front();

        switch (static_cast<IChingCommand>(type)) {
            case IChingCommand::SetTheme: {
                if (!data || size < 100) return;
                float v[25]{};
                std::memcpy(v, data, sizeof(v));
                st.targetTheme.primary = {v[0], v[1], v[2]};
                st.targetTheme.primaryContainer = {v[3], v[4], v[5]};
                st.targetTheme.onPrimaryContainer = {v[6], v[7], v[8]};
                st.targetTheme.secondary = {v[9], v[10], v[11]};
                st.targetTheme.secondaryContainer = {v[12], v[13], v[14]};
                st.targetTheme.tertiary = {v[15], v[16], v[17]};
                st.targetTheme.surfaceContainer = {v[18], v[19], v[20]};
                st.targetTheme.onSurface = {v[21], v[22], v[23]};
                st.targetTheme.isDark = v[24];
                if (!st.themeInitialized || st.time < 0.35F) {
                    st.theme = st.targetTheme;
                    st.themeInitialized = true;
                }
                break;
            }
            case IChingCommand::StartToss: {
                if (!data || size < 20) return;
                std::int32_t vals[5]{};
                std::memcpy(vals, data, sizeof(vals));
                const float durationSec = std::clamp(static_cast<float>(vals[3]) / 1000.0F, 0.36F, 1.50F);
                st.completedLines = std::clamp(vals[4], 0, 6);
                st.mode = StageMode::Tossing;
                const auto triPos = landedTrianglePositions();
                const float staggerStep = durationSec < 0.70F ? 0.042F : 0.058F;
                const float flightSec = std::max(0.24F, durationSec - staggerStep * 2.0F - 0.03F);
                constexpr std::array<int, 3> baseHalfTurns{6, 8, 6};
                constexpr std::array<float, 3> peaks{1.85F, 2.25F, 1.98F};
                constexpr std::array<float, 3> wobbles{-0.26F, 0.18F, 0.28F};

                for (std::size_t i = 0; i < 3; ++i) {
                    auto& c = st.coins[i];
                    const bool wasFront = c.targetFront;
                    const bool targetFront = vals[i] != 0;
                    c.startPos = c.pos;
                    c.targetPos = triPos[i];
                    c.startFlipAngle = wasFront ? 0.0F : kPi;
                    c.targetFront = targetFront;
                    // 从当前朝向起翻：同面翻偶数半圈，异面翻奇数半圈，避免背面铜钱首帧瞬时翻正
                    const bool flipParity = (wasFront != targetFront);
                    c.totalHalfTurns = static_cast<float>(baseHalfTurns[i] + (flipParity ? 1 : 0));
                    c.peakHeight = peaks[i];
                    c.wobbleZ = wobbles[i];
                    c.staggerSec = staggerStep * static_cast<float>(i);
                    c.flightSec = flightSec;
                    c.elapsedSec = 0.0F;
                    c.landedNotified = false;
                    c.restYaw = (static_cast<float>(i) - 1.0F) * 0.22F;
                }
                pushSnapshot(context, st);
                break;
            }
            case IChingCommand::SetIdle: {
                st.mode = StageMode::Idle;
                st.completedLines = 0;
                const auto rowPos = idleRowPositions();
                for (std::size_t i = 0; i < 3; ++i) {
                    st.coins[i].targetPos = rowPos[i];
                    st.coins[i].targetFront = true;
                    st.coins[i].restYaw = (static_cast<float>(i) - 1.0F) * 0.14F;
                }
                pushSnapshot(context, st);
                break;
            }
            case IChingCommand::SetLanded: {
                if (!data || size < 16) return;
                std::int32_t vals[4]{};
                std::memcpy(vals, data, sizeof(vals));
                st.mode = StageMode::Landed;
                st.completedLines = std::clamp(vals[3], 0, 6);
                const auto triPos = landedTrianglePositions();
                for (std::size_t i = 0; i < 3; ++i) {
                    st.coins[i].targetPos = triPos[i];
                    st.coins[i].targetFront = vals[i] != 0;
                    st.coins[i].restYaw = (static_cast<float>(i) - 1.0F) * 0.22F;
                }
                pushSnapshot(context, st);
                break;
            }
            case IChingCommand::OrbitDelta: {
                if (!data || size < 12) return;
                float vals[3]{};
                std::memcpy(vals, data, sizeof(vals));
                st.orbitYaw = std::clamp(st.orbitYaw + vals[0], -0.95F, 0.95F);
                st.orbitPitch = std::clamp(st.orbitPitch + vals[1], -0.22F, 0.34F);
                st.velYaw = std::clamp(vals[0] * 10.0F, -4.5F, 4.5F);
                st.velPitch = std::clamp(vals[1] * 8.0F, -3.0F, 3.0F);
                if (vals[2] > 0.01F && std::abs(vals[2] - 1.0F) > 0.001F) {
                    st.targetZoom = std::clamp(st.targetZoom * vals[2], 0.78F, 1.35F);
                }
                break;
            }
            case IChingCommand::TriggerNudge: {
                if (st.mode == StageMode::Tossing) break;
                for (std::size_t i = 0; i < 3; ++i) {
                    st.coins[i].nudgeJump = 1.0F - static_cast<float>(i) * 0.12F;
                    st.coins[i].glowBoost = 0.85F;
                    spawnCoinSparks(st, st.coins[i].pos, 12, 0.85F);
                }
                ++st.hapticSeq;
                st.lastHapticStrength = 0.42F;
                if (st.audioEnabled) {
                    context.audioEvents().push(AudioEvent{kChimeHz[0], 0.05F, 0.14F});
                }
                pushSnapshot(context, st);
                break;
            }
            case IChingCommand::SetFraming: {
                if (!data || size < 12) return;
                float vals[3]{};
                std::memcpy(vals, data, sizeof(vals));
                st.frameOffsetX = std::clamp(vals[0], -2.50F, 2.50F);
                st.frameOffsetY = std::clamp(vals[1], -3.00F, 1.50F);
                st.frameDistScale = std::clamp(vals[2], 0.70F, 3.00F);
                break;
            }
            case IChingCommand::SetAudioEnabled: {
                if (!data || size < 4) return;
                std::int32_t enabled = 1;
                std::memcpy(&enabled, data, sizeof(enabled));
                st.audioEnabled = (enabled != 0);
                break;
            }
            default:
                break;
        }
    }
};

const bool kIChingRegistered = GameRegistry::registerGame("iching_divination", [] {
    return std::make_unique<IChingDivination3DScene>();
});

}  // namespace
}  // namespace onebox::iching
