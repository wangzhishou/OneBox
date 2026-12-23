#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>
#include <vector>

#include "ZodiacMascotAnimator.hpp"
#include "ZodiacPalette.hpp"
#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::chinese_zodiac {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr float kTau = 6.28318530717958647692F;
constexpr float kPairOffset = 0.70F;
constexpr float kFloorY = -0.917F;     // 地面高度，脚底与接触阴影共用
constexpr float kMascotSole = 0.86F;   // 模型原点到脚底的距离
constexpr float kMascotScale = 1.06F;
constexpr float kPairScale = 0.89F;
constexpr float kMascotMiddle = 0.912F; // 脚底到外形中心的距离（单位缩放）
constexpr int kBurstParticleCount = 96;

// 模型釉色与背光侧的深釉色。与当前主题调和后传给着色器，保留动物的固有色。
struct Glaze {
    Rgb body;
    Rgb shade;
};

constexpr std::array<Glaze, 12> kGlazes{{
    {{0.62F, 0.71F, 0.98F}, {0.23F, 0.26F, 0.60F}}, // 鼠
    {{0.96F, 0.78F, 0.54F}, {0.39F, 0.18F, 0.14F}}, // 牛
    {{1.00F, 0.62F, 0.14F}, {0.75F, 0.22F, 0.05F}}, // 虎
    {{1.00F, 0.94F, 0.98F}, {0.90F, 0.46F, 0.69F}}, // 兔
    {{0.15F, 0.88F, 0.78F}, {0.02F, 0.27F, 0.42F}}, // 龙
    {{0.68F, 0.92F, 0.38F}, {0.02F, 0.47F, 0.38F}}, // 蛇
    {{0.96F, 0.49F, 0.26F}, {0.38F, 0.13F, 0.20F}}, // 马
    {{1.00F, 0.86F, 0.73F}, {0.70F, 0.38F, 0.26F}}, // 羊
    {{0.84F, 0.46F, 0.23F}, {0.41F, 0.16F, 0.10F}}, // 猴
    {{1.00F, 0.89F, 0.44F}, {1.00F, 0.42F, 0.06F}}, // 鸡
    {{1.00F, 0.72F, 0.39F}, {0.60F, 0.24F, 0.10F}}, // 狗
    {{1.00F, 0.72F, 0.77F}, {0.86F, 0.29F, 0.45F}}, // 猪
}};

enum class ZodiacCommand : std::uint32_t {
    SetState = 256,        // int32[3]: mode(0..3), activeZodiac(0..11), partnerZodiac(0..11)
    OrbitDelta = 257,      // float[3]: deltaYaw, deltaPitch, zoomFactor
    GyroTilt = 258,        // float[2]: tiltX, tiltY
    SetTheme = 259,        // float[28]: 9 * rgb + isDark (112 bytes)
    AiDirectorCue = 260,   // int32[2]: cueType(0=Burst, 1=SpinShowcase, 2=PulseRelations, 3=CheerJump), param
    SetAudioEnabled = 261, // int32[1]: 0 or 1
    ResetCamera = 262,     // empty
    TriggerInteract = 263, // empty / tap mascot cheer
};

// 中国传统五声音阶（宫商角徵羽：C5, D5, E5, G5, A5, C6, D6, E6）
constexpr std::array<float, 8> kPentatonicHz{
    523.25F, 587.33F, 659.25F, 783.99F, 880.00F, 1046.50F, 1174.66F, 1318.51F,
};

struct BurstParticle {
    Vec3 pos{0.0F, 0.0F, 0.0F};
    Vec3 vel{0.0F, 0.0F, 0.0F};
    float life = 0.0F;
    float maxLife = 1.0F;
    float size = 1.0F;
};

struct SceneState {
    int mode = 0;           // 0=Stage, 1=Relations, 2=Synastry, 3=Timeline
    int activeZodiac = 4;   // 默认辰龙
    int partnerZodiac = 8;  // 默认申猴（三合贵人）
    bool audioEnabled = true;
    bool paused = false;

    // 3D 交互镜头与惯性抛转（默认微侧 14° 俏皮正颜看镜头）
    float orbitYaw = 0.24F;
    float orbitPitch = 0.15F;
    float velYaw = 0.0F;
    float velPitch = 0.0F;
    float zoom = 1.0F;
    float targetZoom = 1.0F;
    float gyroTiltX = 0.0F;
    float gyroTiltY = 0.0F;

    // 萌兽趣味动画状态
    float time = 0.0F;
    ZodiacMascotAnimator activeMascot{0x5A17U};
    ZodiacMascotAnimator partnerMascot{0xC3D9U};
    int tapCount = 0;
    float energyGlow = 0.0F;
    float spinAnimProgress = 1.0F; // 0..1 精准转一整圈 360° 后正面微笑停稳

    // 音频五声音阶琶音
    float chimeTimer = 0.0F;
    int chimeRemaining = 0;
    int chimeBaseIdx = 0;

    // 震动与快照节流
    std::uint32_t hapticSeq = 0;
    float lastHapticStrength = 0.0F;
    float snapshotTimer = 0.0F;

    ZodiacThemePalette theme{};
    ZodiacThemePalette targetTheme{};
    bool themeInitialized = false;

    std::vector<BurstParticle> bursts;
};

float hashFloat(int seed) {
    std::uint32_t x = static_cast<std::uint32_t>(seed) * 747796405U + 2891336453U;
    x = ((x >> ((x >> 28U) + 4U)) ^ x) * 277803737U;
    x = (x >> 22U) ^ x;
    return static_cast<float>(x & 0xFFFFU) / 65535.0F;
}

float shortestAngleDelta(float from, float to) {
    float diff = std::fmod(to - from + kPi, kTau);
    if (diff < 0.0F) diff += kTau;
    return diff - kPi;
}

void cheerMascots(SceneState& st, float strength) {
    st.activeMascot.cheer(st.activeZodiac, strength);
    if (st.mode == 2) st.partnerMascot.cheer(st.partnerZodiac, strength * 0.85F);
}

void triggerPentatonicChime(SceneState& st, int baseNote, int count) {
    if (!st.audioEnabled) return;
    st.chimeBaseIdx = baseNote;
    st.chimeRemaining = count;
    st.chimeTimer = 0.0F;
}

void spawnBurst(SceneState& st, float strength = 1.0F) {
    st.bursts.clear();
    st.bursts.reserve(kBurstParticleCount);
    for (int i = 0; i < kBurstParticleCount; ++i) {
        const float u = hashFloat(i * 19 + static_cast<int>(st.time * 100.0F));
        const float v = hashFloat(i * 37 + 11);
        const float theta = u * kTau;
        const float phi = (v - 0.35F) * kPi * 0.72F;
        const float spd = (1.1F + hashFloat(i * 53 + 7) * 2.1F) * strength;
        BurstParticle bp{};
        bp.pos = {std::cos(theta) * 0.18F, 0.15F, std::sin(theta) * 0.18F};
        bp.vel = {
            std::cos(theta) * std::cos(phi) * spd,
            std::sin(phi) * spd + 0.65F * strength,
            std::sin(theta) * std::cos(phi) * spd,
        };
        bp.life = 0.0F;
        bp.maxLife = 0.65F + hashFloat(i * 71 + 3) * 0.55F;
        bp.size = 0.75F + hashFloat(i * 29 + 5) * 0.95F;
        st.bursts.push_back(bp);
    }
}

void lerpPalette(ZodiacThemePalette& cur, const ZodiacThemePalette& target, float t) {
    cur.primary = mixRgb(cur.primary, target.primary, t);
    cur.onPrimary = mixRgb(cur.onPrimary, target.onPrimary, t);
    cur.primaryContainer = mixRgb(cur.primaryContainer, target.primaryContainer, t);
    cur.secondary = mixRgb(cur.secondary, target.secondary, t);
    cur.secondaryContainer = mixRgb(cur.secondaryContainer, target.secondaryContainer, t);
    cur.tertiary = mixRgb(cur.tertiary, target.tertiary, t);
    cur.tertiaryContainer = mixRgb(cur.tertiaryContainer, target.tertiaryContainer, t);
    cur.surfaceContainer = mixRgb(cur.surfaceContainer, target.surfaceContainer, t);
    cur.onSurface = mixRgb(cur.onSurface, target.onSurface, t);
    cur.isDark += (target.isDark - cur.isDark) * t;
}

void buildParticles(const SceneState& st, std::vector<ZodiacParticle3D>& out) {
    out.clear();
    // 只在切换、点击与 AI 提示时迸发，静置时画面保持干净。
    for (const auto& bp : st.bursts) {
        const float ratio = 1.0F - std::clamp(bp.life / std::max(0.01F, bp.maxLife), 0.0F, 1.0F);
        const Rgb col = mixRgb(st.theme.tertiary, st.theme.primary, ratio);
        out.push_back(ZodiacParticle3D{
            bp.pos.x, bp.pos.y, bp.pos.z,
            col[0], col[1], col[2],
            bp.size * (0.6F + ratio * 0.9F),
            ratio * 1.15F,
            bp.life * 6.0F,
            1.0F,
        });
    }
}

void pushSnapshot(EngineContext& context, const SceneState& st) {
    StateSnapshot snapshot{};
    snapshot.eventSequence = st.hapticSeq;
    snapshot.eventStrength = st.lastHapticStrength;
    snapshot.integers[0] = static_cast<std::uint32_t>(st.mode);
    snapshot.integers[1] = static_cast<std::uint32_t>(st.activeZodiac);
    snapshot.integers[2] = static_cast<std::uint32_t>(st.partnerZodiac);
    snapshot.floats[0] = st.energyGlow;
    snapshot.floats[1] = st.time;
    context.snapshots().publish(snapshot);
}

class ChineseZodiacScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.supportsIdle = true;
        context.maxFps = 60.0F;
        auto& registry = context.registry();
        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        // 完全透明背景，直接透出 OneBox 动态主题壁纸/渐变！
        cam.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        // 场景缓冲是 RGBA8，直接输出显示色，避免合成时二次压暗白釉和眼神光。
        cam.bloomStrength = 0.10F;
        cam.toneMappingExposure = 0.0F;

        const Entity sceneEntity = registry.create();
        auto& scene = registry.add<Zodiac3DScene>(sceneEntity);
        scene.transparentBackground = true;

        registry.add<SceneState>(sceneEntity);

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<SceneState>();
            auto& scenes = ctx.registry().pool<Zodiac3DScene>();
            auto& cams = ctx.registry().pool<Camera2D>();
            if (states.empty() || scenes.empty()) return;

            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) return;

            st.time += dt;
            lerpPalette(st.theme, st.targetTheme, std::min(1.0F, dt * 8.0F));

            // 深浅色下自动微调 Bloom 强度（深色流光璀璨、浅色通透清晰不泛白）
            if (!cams.empty()) {
                cams.front().bloomStrength = 0.045F + st.theme.isDark * 0.105F;
            }

            // 惯性抛转（相机独立于萌兽的 360° 展示旋转，永远不会停在背面）
            st.orbitYaw += st.velYaw * dt;
            st.orbitPitch = std::clamp(st.orbitPitch + st.velPitch * dt, -0.32F, 1.18F);
            const float damp = std::exp(-dt * 5.2F);
            st.velYaw *= damp;
            st.velPitch *= damp;
            if (st.spinAnimProgress < 1.0F) {
                st.spinAnimProgress = std::min(1.0F, st.spinAnimProgress + dt * 1.35F);
            }
            st.zoom += (st.targetZoom - st.zoom) * std::min(1.0F, dt * 9.0F);

            // 能量辉光衰减
            if (st.energyGlow > 0.0F) {
                st.energyGlow = std::max(0.0F, st.energyGlow - dt * 0.95F);
            }

            // 更新爆发粒子物理
            for (auto& bp : st.bursts) {
                bp.life += dt;
                bp.pos.x += bp.vel.x * dt;
                bp.pos.y += bp.vel.y * dt;
                bp.pos.z += bp.vel.z * dt;
                bp.vel.x *= std::exp(-dt * 2.1F);
                bp.vel.y = bp.vel.y * std::exp(-dt * 2.1F) - 0.85F * dt;
                bp.vel.z *= std::exp(-dt * 2.1F);
            }
            st.bursts.erase(
                std::remove_if(st.bursts.begin(), st.bursts.end(), [](const BurstParticle& b) {
                    return b.life >= b.maxLife;
                }),
                st.bursts.end()
            );

            // 五声音阶 Oboe 实时音频琶音
            if (st.chimeRemaining > 0 && st.audioEnabled) {
                st.chimeTimer -= dt;
                if (st.chimeTimer <= 0.0F) {
                    const int noteIdx = (st.chimeBaseIdx + (3 - st.chimeRemaining) * 2) % static_cast<int>(kPentatonicHz.size());
                    const float hz = kPentatonicHz[static_cast<std::size_t>(noteIdx)];
                    ctx.audioEvents().push(AudioEvent{hz, 0.095F, 0.24F});
                    ctx.audioEvents().push(AudioEvent{hz * 2.0F, 0.032F, 0.14F});
                    --st.chimeRemaining;
                    st.chimeTimer = 0.075F;
                }
            }

            // 四种模式共用平视机位，只改变距离与落点，为各自的信息层留出位置。
            float baseDist = 6.35F;
            float pitchBias = 0.18F;
            Vec3 targetLook{0.0F, 0.17F, 0.0F};
            if (st.mode == 1) {
                // 方位盘环绕在外圈：外形中心对准屏幕中心，缩放不参与，避免压住地支。
                baseDist = 10.4F;
                pitchBias = 0.12F;
                targetLook.y = kFloorY + kMascotMiddle * kMascotScale;
            } else if (st.mode == 2) {
                baseDist = 8.70F;
                pitchBias = 0.24F;
                targetLook.y = -0.36F;
            } else if (st.mode == 3) {
                baseDist = 7.0F;
                targetLook.y = -0.16F;
            }

            const float zoom = st.mode == 1 ? 1.0F : std::clamp(st.zoom, 0.65F, 1.75F);
            const float dist = baseDist / zoom;
            const float effYaw = st.orbitYaw + st.gyroTiltX * 0.24F;
            const float effPitch = std::clamp(st.orbitPitch * 0.65F + pitchBias * 0.35F + st.gyroTiltY * 0.16F, -0.18F, 1.28F);

            const float cp = std::cos(effPitch);
            const float sp = std::sin(effPitch);
            const float sy = std::sin(effYaw);
            const float cy = std::cos(effYaw);
            const Vec3 desiredCam{
                targetLook.x + dist * cp * sy,
                targetLook.y + dist * sp,
                targetLook.z + dist * cp * cy,
            };

            const float camSmooth = std::min(1.0F, dt * 8.5F);
            scene.cameraPos = {
                scene.cameraPos.x + (desiredCam.x - scene.cameraPos.x) * camSmooth,
                scene.cameraPos.y + (desiredCam.y - scene.cameraPos.y) * camSmooth,
                scene.cameraPos.z + (desiredCam.z - scene.cameraPos.z) * camSmooth,
            };
            scene.cameraTarget = {
                scene.cameraTarget.x + (targetLook.x - scene.cameraTarget.x) * camSmooth,
                scene.cameraTarget.y + (targetLook.y - scene.cameraTarget.y) * camSmooth,
                scene.cameraTarget.z + (targetLook.z - scene.cameraTarget.z) * camSmooth,
            };
            scene.cameraUp = {0.0F, 1.0F, 0.0F};
            scene.fovDegrees = 42.0F;
            scene.time = st.time;
            scene.isDarkTheme = st.theme.isDark;
            scene.transparentBackground = true;

            // 光照色彩完全派生自 MaterialTheme.colorScheme
            const Rgb keyLight = st.theme.isDark > 0.5F
                ? mixRgb({1.0F, 0.98F, 0.96F}, st.theme.primary, 0.14F)
                : mixRgb({1.0F, 0.99F, 0.98F}, st.theme.onPrimary, 0.06F);
            const Rgb rimLight = mixRgb(st.theme.primary, st.theme.tertiary, 0.42F);
            const Rgb ambTint = st.theme.isDark > 0.5F
                ? mixRgb(st.theme.primaryContainer, st.theme.secondaryContainer, 0.45F)
                : mixRgb(st.theme.surfaceContainer, {0.92F, 0.94F, 0.98F}, 0.55F);
            const Rgb shdTint = st.theme.isDark > 0.5F
                ? scaleRgb(st.theme.surfaceContainer, 0.65F)
                : mixRgb(st.theme.secondaryContainer, st.theme.primaryContainer, 0.50F);

            scene.keyLightColor = {keyLight[0], keyLight[1], keyLight[2], 1.0F};
            scene.rimLightColor = {rimLight[0], rimLight[1], rimLight[2], 1.0F};
            scene.ambientTint = {ambTint[0], ambTint[1], ambTint[2], 1.0F};
            scene.shadowTint = {shdTint[0], shdTint[1], shdTint[2], 1.0F};

            // ─── 配置 GPU 实时 3D SDF 雕刻萌兽（零接缝潮玩玉瓷手办，釉色与主题调和） ───
            const float spin = st.spinAnimProgress;
            const float spinYaw = spin < 1.0F ? spin * spin * (3.0F - 2.0F * spin) * kTau : 0.0F;
            const float sway = std::sin(st.time * 0.9F) * 0.06F;

            // 提纯且柔和的潮玩玉瓷配色（绝不灰扑扑，深浅主题皆明亮治愈）
            const Rgb creamTone = st.theme.isDark > 0.5F
                ? mixRgb(st.theme.onSurface, {1.0F, 0.98F, 0.96F}, 0.55F)
                : mixRgb({1.0F, 0.985F, 0.975F}, st.theme.primaryContainer, 0.14F);
            const Rgb inkTone = st.theme.isDark > 0.5F
                ? mixRgb(st.theme.onPrimary, {0.03F, 0.04F, 0.08F}, 0.78F)
                : mixRgb(st.theme.onSurface, {0.05F, 0.05F, 0.10F}, 0.72F);

            auto makeMascotDesc = [&](int zodiacIdx, const Vec3& pos, float yaw, float scale, float phase, bool partnerStyle) {
                ZodiacMascotDesc m{};
                (partnerStyle ? st.partnerMascot : st.activeMascot).applyTo(m);
                m.zodiacIndex = ((zodiacIdx % 12) + 12) % 12;
                m.position = pos;
                m.yawRad = yaw;
                m.scale = scale;
                m.energyGlow = st.energyGlow;
                m.animPhase = phase;
                const auto& glaze = kGlazes[m.zodiacIndex];
                const Rgb tint = partnerStyle ? st.theme.tertiary : st.theme.primary;
                const Rgb pCol = mixRgb(glaze.body, tint, 0.09F);
                const Rgb sCol = mixRgb(glaze.shade, st.theme.secondary, 0.12F);
                const Rgb aCol = mixRgb({1.0F, 0.71F, 0.25F}, tint, 0.08F);
                m.primaryColor = {pCol[0], pCol[1], pCol[2], 1.0F};
                m.secondaryColor = {sCol[0], sCol[1], sCol[2], 1.0F};
                m.accentColor = {aCol[0], aCol[1], aCol[2], 1.0F};
                m.creamColor = {creamTone[0], creamTone[1], creamTone[2], 1.0F};
                m.inkColor = {inkTone[0], inkTone[1], inkTone[2], 1.0F};
                return m;
            };

            // 视线以实际镜头为准，不含展示旋转，避免转身时头部反向追赶。
            const float cameraYaw = std::atan2(scene.cameraPos.x, scene.cameraPos.z);
            const float cameraPitch = std::atan2(
                scene.cameraPos.y - 0.3F, std::hypot(scene.cameraPos.x, scene.cameraPos.z)
            );
            if (st.mode == 2) {
                constexpr float facing = 0.34F;
                const float y = kFloorY + kMascotSole * kPairScale;
                st.activeMascot.update(
                    st.activeZodiac, dt, {shortestAngleDelta(facing, cameraYaw), cameraPitch, 0.5F}
                );
                st.partnerMascot.update(
                    st.partnerZodiac, dt, {shortestAngleDelta(-facing, cameraYaw), cameraPitch, -0.5F}
                );
                scene.mascotCount = 2;
                scene.mascots[0] = makeMascotDesc(
                    st.activeZodiac, {-kPairOffset, y, 0.0F}, facing + sway + spinYaw, kPairScale, 0.0F, false
                );
                scene.mascots[1] = makeMascotDesc(
                    st.partnerZodiac, {kPairOffset, y, 0.0F}, -facing - sway - spinYaw, kPairScale, 0.9F, true
                );
            } else {
                st.activeMascot.update(
                    st.activeZodiac, dt, {shortestAngleDelta(0.0F, cameraYaw), cameraPitch, 0.0F}
                );
                scene.mascotCount = 1;
                scene.mascots[0] = makeMascotDesc(
                    st.activeZodiac, {0.0F, kFloorY + kMascotSole * kMascotScale, 0.0F}, sway + spinYaw, kMascotScale, 0.0F, false
                );
            }

            scene.floorY = kFloorY;
            buildParticles(st, scene.particles);
            ++scene.particlesRevision;

            // 节流上报状态快照（每 0.1s 或有震动事件）
            st.snapshotTimer += dt;
            if (st.snapshotTimer >= 0.10F) {
                st.snapshotTimer = 0.0F;
                pushSnapshot(ctx, st);
            }
        });
    }

    void onStart(EngineContext& context) override {
        auto& states = context.registry().pool<SceneState>();
        if (states.empty()) return;
        auto& st = states.front();
        cheerMascots(st, 1.0F);
        st.energyGlow = 0.85F;
        spawnBurst(st, 0.9F);
        pushSnapshot(context, st);
    }

    void onCommand(EngineContext& context, const Command& command) override {
        auto& states = context.registry().pool<SceneState>();
        if (states.empty()) return;
        auto& st = states.front();
        if (command.type == static_cast<std::uint32_t>(CommonCommand::Pause)) {
            st.paused = true;
            st.chimeRemaining = 0;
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

        switch (static_cast<ZodiacCommand>(type)) {
            case ZodiacCommand::SetState: {
                if (!data || size < 12) return;
                std::int32_t vals[3]{};
                std::memcpy(vals, data, sizeof(vals));
                const bool signChanged = (vals[1] != st.activeZodiac) || (vals[2] != st.partnerZodiac);
                const bool modeChanged = (vals[0] != st.mode);
                st.mode = std::clamp(vals[0], 0, 3);
                st.activeZodiac = ((vals[1] % 12) + 12) % 12;
                st.partnerZodiac = ((vals[2] % 12) + 12) % 12;

                if (signChanged || modeChanged) {
                    cheerMascots(st, 1.0F);
                    st.energyGlow = 0.95F;
                    if (signChanged) st.spinAnimProgress = 0.0F;
                    if (modeChanged) {
                        st.orbitYaw = 0.20F;
                        st.orbitPitch = 0.15F;
                        st.velYaw = 0.0F;
                        st.velPitch = 0.0F;
                    }
                    spawnBurst(st, signChanged ? 1.15F : 0.75F);
                    triggerPentatonicChime(st, st.activeZodiac % 5, signChanged ? 3 : 2);
                    ++st.hapticSeq;
                    st.lastHapticStrength = signChanged ? 0.75F : 0.45F;
                    pushSnapshot(context, st);
                }
                break;
            }
            case ZodiacCommand::OrbitDelta: {
                if (!data || size < 12) return;
                float vals[3]{};
                std::memcpy(vals, data, sizeof(vals));
                st.orbitYaw += vals[0];
                st.orbitPitch = std::clamp(st.orbitPitch + vals[1], -0.25F, 1.20F);
                st.velYaw = std::clamp(vals[0] * 14.0F, -6.5F, 6.5F);
                st.velPitch = std::clamp(vals[1] * 10.0F, -4.0F, 4.0F);
                if (vals[2] > 0.01F && std::abs(vals[2] - 1.0F) > 0.001F) {
                    st.targetZoom = std::clamp(st.targetZoom * vals[2], 0.68F, 1.72F);
                }
                break;
            }
            case ZodiacCommand::GyroTilt: {
                if (!data || size < 8) return;
                float vals[2]{};
                std::memcpy(vals, data, sizeof(vals));
                st.gyroTiltX = std::clamp(vals[0], -1.0F, 1.0F);
                st.gyroTiltY = std::clamp(vals[1], -1.0F, 1.0F);
                break;
            }
            case ZodiacCommand::SetTheme: {
                if (!data || size < 112) return;
                float v[28]{};
                std::memcpy(v, data, sizeof(v));
                st.targetTheme.primary = {v[0], v[1], v[2]};
                st.targetTheme.onPrimary = {v[3], v[4], v[5]};
                st.targetTheme.primaryContainer = {v[6], v[7], v[8]};
                st.targetTheme.secondary = {v[9], v[10], v[11]};
                st.targetTheme.secondaryContainer = {v[12], v[13], v[14]};
                st.targetTheme.tertiary = {v[15], v[16], v[17]};
                st.targetTheme.tertiaryContainer = {v[18], v[19], v[20]};
                st.targetTheme.surfaceContainer = {v[21], v[22], v[23]};
                st.targetTheme.onSurface = {v[24], v[25], v[26]};
                st.targetTheme.isDark = v[27];
                if (!st.themeInitialized || st.time < 0.35F) {
                    st.theme = st.targetTheme;
                    st.themeInitialized = true;
                }
                break;
            }
            case ZodiacCommand::AiDirectorCue: {
                if (!data || size < 8) return;
                std::int32_t vals[2]{};
                std::memcpy(vals, data, sizeof(vals));
                const int cueType = vals[0];
                if (cueType == 0) {
                    // EnergyBurst
                    st.energyGlow = 1.0F;
                    spawnBurst(st, 1.25F);
                    triggerPentatonicChime(st, 2, 3);
                } else if (cueType == 1) {
                    // SpinShowcase
                    st.spinAnimProgress = 0.0F;
                    st.energyGlow = 0.85F;
                    triggerPentatonicChime(st, 0, 2);
                } else if (cueType == 2) {
                    // PulseRelations
                    st.energyGlow = 1.0F;
                    cheerMascots(st, 0.75F);
                    spawnBurst(st, 1.0F);
                } else {
                    // CheerJump
                    cheerMascots(st, 1.15F);
                    st.energyGlow = 0.90F;
                    triggerPentatonicChime(st, 4, 2);
                }
                ++st.hapticSeq;
                st.lastHapticStrength = 0.65F;
                pushSnapshot(context, st);
                break;
            }
            case ZodiacCommand::SetAudioEnabled: {
                if (!data || size < 4) return;
                std::int32_t enabled = 1;
                std::memcpy(&enabled, data, sizeof(enabled));
                st.audioEnabled = (enabled != 0);
                break;
            }
            case ZodiacCommand::ResetCamera: {
                st.orbitYaw = 0.24F;
                st.orbitPitch = 0.15F;
                st.velYaw = 0.0F;
                st.velPitch = 0.0F;
                st.targetZoom = 1.0F;
                cheerMascots(st, 0.7F);
                triggerPentatonicChime(st, 0, 2);
                break;
            }
            case ZodiacCommand::TriggerInteract: {
                if (st.mode == 2) {
                    const int delta = (st.activeZodiac - st.partnerZodiac + 12) % 12;
                    const bool isClash = (delta == 6);
                    const bool isHarmony = (delta == 4 || delta == 8 || (st.activeZodiac + st.partnerZodiac) % 12 == 1);
                    if (isClash) {
                        st.activeMascot.pout(-1.0F);
                        st.partnerMascot.pout(1.0F);
                        st.energyGlow = 0.55F;
                        spawnBurst(st, 0.55F);
                        triggerPentatonicChime(st, (st.activeZodiac + 4) % 5, 2);
                        ++st.hapticSeq;
                        st.lastHapticStrength = 0.45F;
                    } else if (isHarmony) {
                        cheerMascots(st, 1.28F);
                        st.energyGlow = 1.15F;
                        if (++st.tapCount % 2 == 0) st.spinAnimProgress = 0.0F;
                        spawnBurst(st, 1.45F);
                        triggerPentatonicChime(st, st.activeZodiac % 5, 5);
                        ++st.hapticSeq;
                        st.lastHapticStrength = 0.85F;
                    } else {
                        cheerMascots(st, 1.0F);
                        st.energyGlow = 0.95F;
                        if (++st.tapCount % 2 == 0) st.spinAnimProgress = 0.0F;
                        spawnBurst(st, 1.0F);
                        triggerPentatonicChime(st, (st.activeZodiac + 2) % 5, 3);
                        ++st.hapticSeq;
                        st.lastHapticStrength = 0.70F;
                    }
                } else {
                    cheerMascots(st, 1.0F);
                    st.energyGlow = 0.95F;
                    // 点按交替：原地欢呼 / 转身一跃。
                    if (++st.tapCount % 2 == 0) st.spinAnimProgress = 0.0F;
                    spawnBurst(st, 1.1F);
                    triggerPentatonicChime(st, (st.activeZodiac + 2) % 5, 3);
                    ++st.hapticSeq;
                    st.lastHapticStrength = 0.70F;
                }
                pushSnapshot(context, st);
                break;
            }
            default:
                break;
        }
    }
};

const bool kChineseZodiacRegistered = GameRegistry::registerGame("chinese_zodiac", [] {
    return std::make_unique<ChineseZodiacScene>();
});

}  // namespace
}  // namespace onebox::chinese_zodiac
