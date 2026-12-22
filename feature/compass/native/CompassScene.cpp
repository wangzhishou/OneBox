#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>
#include <vector>

#include "CompassMeshBuilder.hpp"
#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::compass {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr float kTau = 6.28318530717958647692F;
constexpr float kDegToRad = kPi / 180.0F;

enum class CompassCommand : std::uint32_t {
    SetMode = 256,          // int32[1]: 0=Luopan, 1=Classic
    SensorPose = 257,       // float[3]: azimuthDeg, pitchRad, rollRad
    OrbitDelta = 258,       // float[3]: deltaYaw, deltaPitch, zoomFactor
    SetTheme = 259,         // float[22]: 7 * rgb + isDark (88 bytes)
    UploadTexture = 260,    // int32[3](slot, w, h) + RGBA8 bytes
    ResetCamera = 261,      // empty
    OrbitRelease = 262,     // empty (release manual inspect drag -> spring back)
    SetAudioEnabled = 263,  // int32[1]: 0 or 1
    SetFraming = 264,       // float[4]: safeScaleX, safeScaleY, safeOffsetX, safeOffsetY
};

struct CompassState {
    int mode = 0;         // 0=Luopan, 1=Classic
    int targetMode = 0;
    bool paused = false;
    bool audioEnabled = true;

    // 传感器目标与 120Hz 二阶弹簧阻尼物理（悬液阻尼感）
    float targetHeadingRad = 0.0F;
    float dialAngleRad = 0.0F;
    float dialAngularVel = 0.0F;
    bool headingInitialized = false;

    float sensorPitchRad = 0.0F;
    float sensorRollRad = 0.0F;
    float smoothTiltX = 0.0F;
    float smoothTiltY = 0.0F;

    // 水平气泡物理（经典指南针）
    float bubbleX = 0.0F;
    float bubbleZ = 0.0F;
    float bubbleVx = 0.0F;
    float bubbleVz = 0.0F;

    // 3D 把玩手势轨道角（默认微俯角展示立体厚度，拖拽可自由端详，松手柔和回弹）
    float userYawOffset = 0.0F;
    float userPitchOffset = 0.0F;
    float userZoom = 1.0F;
    float targetZoom = 1.0F;
    bool isDragging = false;

    // 表盘切换 3D 翻转过渡
    float transitionProgress = 1.0F;
    bool transitionSwapped = true;

    // 机械刻度轻响与触感跟踪（每过 15° 二十四山 / 45° 方位）
    int lastDetentIndex = -1;
    float detentCooldown = 0.0F;
    std::uint32_t hapticSeq = 0;
    float lastHapticStrength = 0.0F;
    float snapshotTimer = 0.0F;

    float time = 0.0F;
    bool meshesDirty = true;
    CompassThemePalette theme{};
    CompassThemePalette targetTheme{};
    CompassThemePalette lastBuiltTheme{};
    bool themeInitialized = false;
};

float shortestAngleDelta(float from, float to) {
    float diff = std::fmod(to - from + kPi, kTau);
    if (diff < 0.0F) diff += kTau;
    return diff - kPi;
}

void lerpTheme(CompassThemePalette& cur, const CompassThemePalette& target, float t) {
    cur.primary = mixRgb(cur.primary, target.primary, t);
    cur.primaryContainer = mixRgb(cur.primaryContainer, target.primaryContainer, t);
    cur.secondary = mixRgb(cur.secondary, target.secondary, t);
    cur.tertiary = mixRgb(cur.tertiary, target.tertiary, t);
    cur.surfaceContainer = mixRgb(cur.surfaceContainer, target.surfaceContainer, t);
    cur.onSurface = mixRgb(cur.onSurface, target.onSurface, t);
    cur.errorAccent = mixRgb(cur.errorAccent, target.errorAccent, t);
    cur.isDark += (target.isDark - cur.isDark) * t;
}

float rgbMaxDelta(const Rgb& a, const Rgb& b) {
    return std::max({std::abs(a[0] - b[0]), std::abs(a[1] - b[1]), std::abs(a[2] - b[2])});
}

float themeMaxDelta(const CompassThemePalette& a, const CompassThemePalette& b) {
    return std::max({
        rgbMaxDelta(a.primary, b.primary),
        rgbMaxDelta(a.primaryContainer, b.primaryContainer),
        rgbMaxDelta(a.secondary, b.secondary),
        rgbMaxDelta(a.tertiary, b.tertiary),
        rgbMaxDelta(a.surfaceContainer, b.surfaceContainer),
        rgbMaxDelta(a.onSurface, b.onSurface),
        rgbMaxDelta(a.errorAccent, b.errorAccent),
        std::abs(a.isDark - b.isDark),
    });
}

void rebuildMeshes(Compass3DScene& scene, CompassState& st) {
    scene.housingVertices.clear();
    scene.housingIndices.clear();
    scene.dialVertices.clear();
    scene.dialIndices.clear();
    scene.needleVertices.clear();
    scene.needleIndices.clear();

    CompassMeshBuilder housingBuilder(scene.housingVertices, scene.housingIndices);
    CompassMeshBuilder dialBuilder(scene.dialVertices, scene.dialIndices);
    CompassMeshBuilder needleBuilder(scene.needleVertices, scene.needleIndices);

    if (st.mode == 0) {
        housingBuilder.buildLuopanHousing(st.theme);
        dialBuilder.buildLuopanDial(st.theme);
        needleBuilder.buildLuopanNeedle(st.theme);
    } else {
        housingBuilder.buildClassicHousing(st.theme);
        dialBuilder.buildClassicDial(st.theme);
        needleBuilder.buildClassicNeedle(st.theme);
    }

    st.lastBuiltTheme = st.theme;
    ++scene.housingRevision;
    ++scene.dialRevision;
    ++scene.needleRevision;
}

void pushSnapshot(EngineContext& context, const CompassState& st) {
    StateSnapshot snapshot{};
    snapshot.eventSequence = st.hapticSeq;
    snapshot.eventStrength = st.lastHapticStrength;
    snapshot.integers[0] = static_cast<std::uint32_t>(st.mode);
    snapshot.floats[0] = st.dialAngleRad;
    snapshot.floats[1] = st.smoothTiltX;
    snapshot.floats[2] = st.smoothTiltY;
    context.snapshots().publish(snapshot);
}

class CompassScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.supportsIdle = true;
        auto& registry = context.registry();
        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        cam.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        cam.bloomStrength = 0.22F;
        cam.toneMappingExposure = 1.04F;

        const Entity sceneEntity = registry.create();
        auto& scene = registry.add<Compass3DScene>(sceneEntity);
        scene.transparentBackground = true;
        auto& st = registry.add<CompassState>(sceneEntity);
        rebuildMeshes(scene, st);
        st.meshesDirty = false;

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<CompassState>();
            auto& scenes = ctx.registry().pool<Compass3DScene>();
            auto& cams = ctx.registry().pool<Camera2D>();
            if (states.empty() || scenes.empty()) return;

            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) return;

            st.time += dt;
            if (st.detentCooldown > 0.0F) st.detentCooldown = std::max(0.0F, st.detentCooldown - dt);

            // 1. 主题色平滑过渡（全调色板 delta 超阈值时重建几何材质，避免同亮/同暗切换漏刷）
            lerpTheme(st.theme, st.targetTheme, std::min(1.0F, dt * 8.0F));
            if (themeMaxDelta(st.theme, st.targetTheme) <= 0.025F) {
                st.theme = st.targetTheme;
            }
            if (themeMaxDelta(st.theme, st.lastBuiltTheme) > 0.025F) {
                st.meshesDirty = true;
            }
            if (!cams.empty()) {
                cams.front().bloomStrength = st.theme.isDark > 0.5F ? 0.26F : 0.10F;
                cams.front().toneMappingExposure = st.theme.isDark > 0.5F ? 1.05F : 1.00F;
            }

            // 2. 表盘切换 3D 翻转过渡动画
            if (st.transitionProgress < 1.0F) {
                st.transitionProgress = std::min(1.0F, st.transitionProgress + dt * 3.1F);
                if (!st.transitionSwapped && st.transitionProgress >= 0.5F) {
                    st.mode = st.targetMode;
                    st.transitionSwapped = true;
                    st.meshesDirty = true;
                }
            }
            if (st.meshesDirty) {
                rebuildMeshes(scene, st);
                st.meshesDirty = false;
            }

            // 3. 120Hz 二阶弹簧阻尼物理（模拟悬液罗盘的真实惯性与回稳）
            const float err = shortestAngleDelta(st.dialAngleRad, st.targetHeadingRad);
            constexpr float kStiffness = 74.0F;
            constexpr float kDamping = 12.8F;
            const float accel = err * kStiffness - st.dialAngularVel * kDamping;
            st.dialAngularVel += accel * dt;
            st.dialAngleRad = std::fmod(st.dialAngleRad + st.dialAngularVel * dt, kTau);
            if (st.dialAngleRad < 0.0F) st.dialAngleRad += kTau;

            // 经过二十四山(15°)或四正方位(45°)时的极轻机械棘轮反馈
            const float deg = st.dialAngleRad / kDegToRad;
            const float stepDeg = (st.mode == 0) ? 15.0F : 45.0F;
            const int detentIdx = static_cast<int>(std::floor((deg + stepDeg * 0.5F) / stepDeg)) % static_cast<int>(360.0F / stepDeg);
            if (st.lastDetentIndex >= 0 && detentIdx != st.lastDetentIndex && st.detentCooldown <= 0.0F && std::abs(st.dialAngularVel) > 0.12F) {
                st.detentCooldown = 0.09F;
                if (st.audioEnabled) {
                    const float freq = (detentIdx == 0) ? 980.0F : 720.0F;
                    ctx.audioEvents().push(AudioEvent{freq, 0.025F, 0.032F});
                }
                ++st.hapticSeq;
                st.lastHapticStrength = (detentIdx == 0) ? 0.35F : 0.16F;
                pushSnapshot(ctx, st);
            }
            st.lastDetentIndex = detentIdx;

            // 4. 手机姿态倾角视差 + 水平水准气泡物理
            const float rawTiltX = std::clamp(st.sensorRollRad / 0.65F, -1.0F, 1.0F);
            const float rawTiltY = std::clamp(st.sensorPitchRad / 0.65F, -1.0F, 1.0F);
            const float tiltLerp = std::min(1.0F, dt * 8.0F);
            st.smoothTiltX += (rawTiltX - st.smoothTiltX) * tiltLerp;
            st.smoothTiltY += (rawTiltY - st.smoothTiltY) * tiltLerp;

            const float targetBx = std::clamp(-rawTiltX * 0.55F, -0.52F, 0.52F);
            const float targetBz = std::clamp(rawTiltY * 0.55F, -0.52F, 0.52F);
            st.bubbleVx += ((targetBx - st.bubbleX) * 52.0F - st.bubbleVx * 11.0F) * dt;
            st.bubbleVz += ((targetBz - st.bubbleZ) * 52.0F - st.bubbleVz * 11.0F) * dt;
            st.bubbleX = std::clamp(st.bubbleX + st.bubbleVx * dt, -0.58F, 0.58F);
            st.bubbleZ = std::clamp(st.bubbleZ + st.bubbleVz * dt, -0.58F, 0.58F);

            // 5. 把玩视角：松手后平滑回弹至默认微俯读取角
            if (!st.isDragging) {
                const float ret = std::min(1.0F, dt * 5.5F);
                st.userYawOffset += (0.0F - st.userYawOffset) * ret;
                st.userPitchOffset += (0.0F - st.userPitchOffset) * ret;
            }
            st.userZoom += (st.targetZoom - st.userZoom) * std::min(1.0F, dt * 9.0F);

            // 相机计算：默认俯视微倾 22°（pitch = 1.18 rad from XZ plane），既清晰读数又立体感十足
            const float baseDist = (st.mode == 0) ? 5.95F : 5.65F;
            const float dist = baseDist / std::clamp(st.userZoom, 0.72F, 1.55F);
            const float effYaw = st.userYawOffset + st.smoothTiltX * 0.18F;
            const float effPitch = std::clamp(1.18F + st.userPitchOffset - st.smoothTiltY * 0.16F, 0.34F, 1.52F);

            const float cp = std::cos(effPitch);
            const float sp = std::sin(effPitch);
            const float sy = std::sin(effYaw);
            const float cy = std::cos(effYaw);
            scene.cameraTarget = {0.0F, -0.05F, 0.0F};
            scene.cameraPos = {
                dist * cp * sy,
                dist * sp,
                dist * cp * cy,
            };
            scene.cameraUp = {0.0F, 1.0F, 0.0F};
            scene.fovDegrees = 38.0F;
            scene.fitRadius = (st.mode == 0) ? 2.08F : 1.78F;
            scene.userZoom = std::clamp(st.userZoom, 0.72F, 1.55F);
            scene.time = st.time;
            scene.isDarkTheme = st.theme.isDark;
            scene.transparentBackground = true;

            scene.mode = st.mode;
            scene.dialAngleRad = st.dialAngleRad;
            // 罗盘天池磁针随真实南北转动；经典指南针磁针固定指 12 点并带极微阻尼微颤
            scene.needleAngleRad = (st.mode == 0)
                ? st.dialAngleRad
                : std::clamp(-st.dialAngularVel * 0.018F, -0.09F, 0.09F);
            scene.tiltX = st.smoothTiltX;
            scene.tiltY = st.smoothTiltY;

            // 切页翻转过渡曲线
            const float tp = st.transitionProgress;
            const float flipSin = std::sin(tp * kPi);
            scene.transitionScale = 1.0F - 0.16F * flipSin;
            scene.transitionFlipRad = (tp < 0.5F)
                ? (tp * 2.0F) * (kPi * 0.42F)
                : ((tp - 1.0F) * 2.0F) * (kPi * 0.42F);

            // 玻璃穹顶与水准气泡配置
            if (st.mode == 0) {
                // 罗盘：仅覆盖中心天池的小拱形玻璃盖
                scene.glassRadius = 0.63F;
                scene.glassCenterY = 0.045F;
                scene.glassDomeHeight = 0.085F;
                scene.glassOpacity = 0.32F;
                scene.showSpiritBubble = 0.0F;
            } else {
                // 经典指南针：覆盖整块表盘的蓝宝石弧面玻璃 + 中心 3D 水准气泡
                scene.glassRadius = 1.44F;
                scene.glassCenterY = 0.155F;
                scene.glassDomeHeight = 0.16F;
                scene.glassOpacity = 0.24F;
                scene.showSpiritBubble = 1.0F;
            }
            scene.bubbleOffsetX = st.bubbleX;
            scene.bubbleOffsetZ = st.bubbleZ;
            const float bubbleDist = std::hypot(st.bubbleX, st.bubbleZ);
            scene.isLevel = (bubbleDist < 0.055F) ? 1.0F : 0.0F;

            // 光照色彩派生自 MaterialTheme
            const Rgb keyLight = st.theme.isDark > 0.5F
                ? mixRgb({1.0F, 0.98F, 0.94F}, st.theme.primary, 0.12F)
                : Rgb{1.0F, 0.99F, 0.97F};
            const Rgb rimLight = mixRgb(st.theme.primary, st.theme.tertiary, 0.38F);
            const Rgb ambTint = mixRgb(st.theme.surfaceContainer, st.theme.primaryContainer, 0.35F);
            scene.keyLightColor = {keyLight[0], keyLight[1], keyLight[2], 1.0F};
            scene.rimLightColor = {rimLight[0], rimLight[1], rimLight[2], 1.0F};
            scene.ambientTint = {ambTint[0], ambTint[1], ambTint[2], 1.0F};
            scene.accentColor = {st.theme.errorAccent[0], st.theme.errorAccent[1], st.theme.errorAccent[2], 1.0F};

            st.snapshotTimer += dt;
            if (st.snapshotTimer >= 0.12F) {
                st.snapshotTimer = 0.0F;
                pushSnapshot(ctx, st);
            }
        });
    }

    void onStart(EngineContext& context) override {
        auto& states = context.registry().pool<CompassState>();
        if (states.empty()) return;
        pushSnapshot(context, states.front());
    }

    void onCommand(EngineContext& context, const Command& command) override {
        auto& states = context.registry().pool<CompassState>();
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
        auto& states = context.registry().pool<CompassState>();
        auto& scenes = context.registry().pool<Compass3DScene>();
        if (states.empty() || scenes.empty()) return;
        auto& st = states.front();
        auto& scene = scenes.front();

        switch (static_cast<CompassCommand>(type)) {
            case CompassCommand::SetMode: {
                if (!data || size < 4) return;
                std::int32_t newMode = 0;
                std::memcpy(&newMode, data, sizeof(newMode));
                newMode = std::clamp(newMode, 0, 1);
                if (newMode != st.targetMode) {
                    st.targetMode = newMode;
                    st.transitionProgress = 0.0F;
                    st.transitionSwapped = false;
                    if (st.audioEnabled) {
                        context.audioEvents().push(AudioEvent{newMode == 0 ? 523.25F : 659.25F, 0.055F, 0.12F});
                    }
                    ++st.hapticSeq;
                    st.lastHapticStrength = 0.45F;
                    pushSnapshot(context, st);
                }
                break;
            }
            case CompassCommand::SensorPose: {
                if (!data || size < 12) return;
                float vals[3]{};
                std::memcpy(vals, data, sizeof(vals));
                const float rad = std::fmod(vals[0] * kDegToRad, kTau);
                st.targetHeadingRad = rad < 0.0F ? rad + kTau : rad;
                if (!st.headingInitialized) {
                    st.dialAngleRad = st.targetHeadingRad;
                    st.headingInitialized = true;
                }
                st.sensorPitchRad = vals[1];
                st.sensorRollRad = vals[2];
                break;
            }
            case CompassCommand::OrbitDelta: {
                if (!data || size < 12) return;
                float vals[3]{};
                std::memcpy(vals, data, sizeof(vals));
                st.isDragging = true;
                st.userYawOffset = std::clamp(st.userYawOffset + vals[0], -1.35F, 1.35F);
                st.userPitchOffset = std::clamp(st.userPitchOffset + vals[1], -0.82F, 0.32F);
                if (vals[2] > 0.01F && std::abs(vals[2] - 1.0F) > 0.001F) {
                    st.targetZoom = std::clamp(st.targetZoom * vals[2], 0.75F, 1.50F);
                }
                break;
            }
            case CompassCommand::OrbitRelease: {
                st.isDragging = false;
                break;
            }
            case CompassCommand::SetTheme: {
                if (!data || size < 88) return;
                float v[22]{};
                std::memcpy(v, data, sizeof(v));
                st.targetTheme.primary = {v[0], v[1], v[2]};
                st.targetTheme.primaryContainer = {v[3], v[4], v[5]};
                st.targetTheme.secondary = {v[6], v[7], v[8]};
                st.targetTheme.tertiary = {v[9], v[10], v[11]};
                st.targetTheme.surfaceContainer = {v[12], v[13], v[14]};
                st.targetTheme.onSurface = {v[15], v[16], v[17]};
                st.targetTheme.errorAccent = {v[18], v[19], v[20]};
                st.targetTheme.isDark = v[21];
                if (!st.themeInitialized) {
                    st.theme = st.targetTheme;
                    st.themeInitialized = true;
                    st.meshesDirty = true;
                }
                break;
            }
            case CompassCommand::UploadTexture: {
                if (!data || size < 12) return;
                std::int32_t header[3]{};
                std::memcpy(header, data, sizeof(header));
                const int slot = header[0];
                const int w = header[1];
                const int h = header[2];
                const std::size_t expected = static_cast<std::size_t>(w) * static_cast<std::size_t>(h) * 4U;
                if (w <= 0 || h <= 0 || size < 12U + expected) return;
                if (slot == 0) {
                    scene.luopanTexWidth = w;
                    scene.luopanTexHeight = h;
                    scene.luopanTexRgba.assign(data + 12, data + 12 + expected);
                    ++scene.luopanTexRevision;
                } else {
                    scene.classicTexWidth = w;
                    scene.classicTexHeight = h;
                    scene.classicTexRgba.assign(data + 12, data + 12 + expected);
                    ++scene.classicTexRevision;
                }
                break;
            }
            case CompassCommand::ResetCamera: {
                st.isDragging = false;
                st.userYawOffset = 0.0F;
                st.userPitchOffset = 0.0F;
                st.targetZoom = 1.0F;
                break;
            }
            case CompassCommand::SetAudioEnabled: {
                if (!data || size < 4) return;
                std::int32_t enabled = 1;
                std::memcpy(&enabled, data, sizeof(enabled));
                st.audioEnabled = (enabled != 0);
                break;
            }
            case CompassCommand::SetFraming: {
                if (!data || size < 16) return;
                float v[4]{};
                std::memcpy(v, data, sizeof(v));
                scene.safeScaleX = std::clamp(v[0], 0.25F, 0.98F);
                scene.safeScaleY = std::clamp(v[1], 0.25F, 0.98F);
                scene.safeOffsetX = std::clamp(v[2], -0.6F, 0.6F);
                scene.safeOffsetY = std::clamp(v[3], -0.6F, 0.6F);
                break;
            }
            default:
                break;
        }
    }
};

const bool kCompassRegistered = GameRegistry::registerGame("compass_3d", [] {
    return std::make_unique<CompassScene>();
});

}  // namespace
}  // namespace onebox::compass
