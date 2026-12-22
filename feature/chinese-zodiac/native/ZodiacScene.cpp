#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>
#include <vector>

#include "ZodiacMascotAnimator.hpp"
#include "ZodiacMeshBuilder.hpp"
#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::chinese_zodiac {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr float kTau = 6.28318530717958647692F;
constexpr float kPairOffset = 0.70F;
constexpr float kPlinthTop = 0.063F;   // 台面高出罗盘基准的距离
constexpr float kMascotSole = 0.86F;   // 模型原点到脚底的距离
constexpr int kAmbientParticleCount = 112;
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
    SetState = 256,        // int32[6]: mode(0..3), activeZodiac(0..11), partnerZodiac(0..11), element(0..4), relationMask, synastryScore(0..100)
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

struct AmbientParticle {
    float angle = 0.0F;
    float radius = 1.0F;
    float height = 0.0F;
    float speed = 0.5F;
    float phase = 0.0F;
    float size = 1.0F;
    int shape = 0;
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
    int element = 0;        // 0=木, 1=火, 2=土, 3=金, 4=水
    int relationMask = 0x7; // bit0=SanHe, bit1=LiuHe, bit2=LiuChong
    int synastryScore = 92;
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

    // 罗盘平滑旋转状态
    float outerRingAngle = 0.0F;
    float targetOuterAngle = 0.0F;
    float middleRingAngle = 0.0F;
    float innerRingAngle = 0.0F;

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

    std::vector<AmbientParticle> ambient;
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

void initAmbientParticles(SceneState& st) {
    st.ambient.resize(kAmbientParticleCount);
    for (int i = 0; i < kAmbientParticleCount; ++i) {
        auto& p = st.ambient[i];
        p.angle = hashFloat(i * 13 + 1) * kTau;
        p.radius = 0.92F + hashFloat(i * 23 + 3) * 1.88F;
        p.height = -0.95F + hashFloat(i * 31 + 5) * 2.55F;
        p.speed = (0.22F + hashFloat(i * 41 + 7) * 0.55F) * (i % 3 == 0 ? -1.0F : 1.0F);
        p.phase = hashFloat(i * 59 + 11) * kTau;
        p.size = 0.26F + hashFloat(i * 67 + 13) * 0.63F;
        p.shape = (i % 5 == 0) ? 1 : ((i % 13 == 0) ? 2 : 0);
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

void pushLine(
    std::vector<ZodiacLine3D>& lines,
    const Vec3& a,
    const Vec3& b,
    const Rgb& color,
    float alpha,
    float width
) {
    lines.push_back(ZodiacLine3D{a.x, a.y, a.z, color[0], color[1], color[2], alpha, width});
    lines.push_back(ZodiacLine3D{b.x, b.y, b.z, color[0], color[1], color[2], alpha, width});
}

Vec3 plaquePos(int index, float outerAngle, float radius, float y) {
    const float a = outerAngle + kTau * static_cast<float>(index) / 12.0F;
    return {std::sin(a) * radius, y, std::cos(a) * radius};
}

// 星盘背环始终落在物体后方。以真实相机位置建立正交基，转动和俯视时都不会切过脸部。
void buildHalo(const SceneState& st, const Vec3& camera, std::vector<ZodiacLine3D>& lines) {
    if (st.mode == 1 || st.mode == 2) return;
    const float yaw = std::atan2(camera.x, camera.z);
    const float pitch = std::atan2(camera.y, std::hypot(camera.x, camera.z));
    const float cy = std::cos(yaw), sy = std::sin(yaw);
    const float cp = std::cos(pitch), sp = std::sin(pitch);
    const Vec3 right{cy, 0.0F, -sy};
    const Vec3 up{-sy * sp, cp, -cy * sp};
    const Vec3 center{-sy * cp, 0.12F - sp, -cy * cp};
    auto point = [&](float x, float y) -> Vec3 {
        return {center.x + right.x * x + up.x * y,
                center.y + up.y * y,
                center.z + right.z * x + up.z * y};
    };
    const Rgb gold = mixRgb({1.0F, 0.70F, 0.26F}, st.theme.tertiary, 0.23F);
    const Rgb blue = mixRgb(st.theme.primary, st.theme.secondary, 0.36F);
    constexpr int steps = 120;
    const float phase = st.innerRingAngle * 0.25F;
    float x = std::cos(phase);
    float y = std::sin(phase);
    for (int i = 0; i < steps; ++i) {
        const float angle = phase + kTau * (i + 1) / steps;
        const float nx = std::cos(angle), ny = std::sin(angle);
        auto radial = [&](float r) { return point(x * r, y * r); };
        pushLine(lines, radial(1.085F), point(nx * 1.085F, ny * 1.085F), blue, 0.48F, 2.1F);
        if (i % 10 != 0 && i % 10 != 9) {
            pushLine(lines, radial(1.17F), point(nx * 1.17F, ny * 1.17F), gold, 0.78F, 2.4F);
        }
        if (i % 10 == 0) {
            const Vec3 inner = radial(1.11F), outer = radial(1.23F);
            for (float d : {-0.031F, 0.031F}) {
                const Vec3 side = point(1.17F * x + y * d, 1.17F * y - x * d);
                pushLine(lines, inner, side, gold, 0.96F, 3.1F);
                pushLine(lines, side, outer, gold, 0.96F, 3.1F);
            }
        } else if (i % 2 == 0) {
            pushLine(lines, radial(1.126F), radial(1.15F), blue, 0.62F, 2.3F);
        }
        x = nx;
        y = ny;
    }
}

void buildRelationLines(const SceneState& st, const AstrolabeAnimParams& astro, Zodiac3DScene& scene) {
    auto& lines = scene.lines;
    lines.clear();
    buildHalo(st, scene.cameraPos, lines);
    const float sc = astro.ringScale;
    const float outerR = astro.outerRadius();
    const float yBase = astro.yOffset + 0.14F * sc;

    // 淡雅浑天仪能量连接光圈
    const int ringSteps = 48;
    const Rgb ringGlow = mixRgb(st.theme.primary, st.theme.secondary, 0.45F);
    for (int i = 0; i < ringSteps; ++i) {
        const float a0 = st.outerRingAngle + kTau * static_cast<float>(i) / static_cast<float>(ringSteps);
        const float a1 = st.outerRingAngle + kTau * static_cast<float>(i + 1) / static_cast<float>(ringSteps);
        const float pulse = 0.24F + 0.12F * std::sin(st.time * 2.4F + a0 * 3.0F);
        pushLine(
            lines,
            {std::sin(a0) * (outerR + 0.22F), yBase - 0.12F, std::cos(a0) * (outerR + 0.22F)},
            {std::sin(a1) * (outerR + 0.22F), yBase - 0.12F, std::cos(a1) * (outerR + 0.22F)},
            ringGlow, pulse, 1.8F
        );
    }

    const int act = ((st.activeZodiac % 12) + 12) % 12;
    const int sanHeA = (act + 4) % 12;
    const int sanHeB = (act + 8) % 12;
    const int liuHe = (13 - act) % 12;
    const int liuChong = (act + 6) % 12;

    if (st.mode == 1) {
        // 1. 三合贵人正三角形发光法阵
        if (st.relationMask & 1) {
            const Vec3 p0 = plaquePos(act, st.outerRingAngle, outerR, yBase + 0.08F);
            const Vec3 p1 = plaquePos(sanHeA, st.outerRingAngle, outerR, yBase + 0.08F);
            const Vec3 p2 = plaquePos(sanHeB, st.outerRingAngle, outerR, yBase + 0.08F);
            const Rgb triColor = mixRgb(st.theme.primary, st.theme.tertiary, 0.35F);
            const std::array<std::pair<Vec3, Vec3>, 3> edges{{{p0, p1}, {p1, p2}, {p2, p0}}};
            for (const auto& [u, v] : edges) {
                const int subs = 14;
                for (int s = 0; s < subs; ++s) {
                    const float t0 = static_cast<float>(s) / static_cast<float>(subs);
                    const float t1 = static_cast<float>(s + 1) / static_cast<float>(subs);
                    const float arch0 = std::sin(t0 * kPi) * 0.15F;
                    const float arch1 = std::sin(t1 * kPi) * 0.15F;
                    const Vec3 a{u.x + (v.x - u.x) * t0, u.y + (v.y - u.y) * t0 + arch0, u.z + (v.z - u.z) * t0};
                    const Vec3 b{u.x + (v.x - u.x) * t1, u.y + (v.y - u.y) * t1 + arch1, u.z + (v.z - u.z) * t1};
                    const float flow = 0.58F + 0.36F * std::sin(st.time * 4.5F - t0 * kTau);
                    pushLine(lines, a, b, triColor, flow, 3.6F);
                }
            }
        }
        // 2. 六合双螺旋发光引力桥
        if (st.relationMask & 2) {
            const Vec3 p0 = plaquePos(act, st.outerRingAngle, outerR, yBase + 0.10F);
            const Vec3 p1 = plaquePos(liuHe, st.outerRingAngle, outerR, yBase + 0.10F);
            const Rgb bridgeColor = st.theme.tertiary;
            const int subs = 18;
            for (int strand = 0; strand < 2; ++strand) {
                const float phaseOffset = strand * kPi;
                for (int s = 0; s < subs; ++s) {
                    const float t0 = static_cast<float>(s) / static_cast<float>(subs);
                    const float t1 = static_cast<float>(s + 1) / static_cast<float>(subs);
                    const float env0 = std::sin(t0 * kPi);
                    const float env1 = std::sin(t1 * kPi);
                    const float w0 = std::sin(t0 * kTau * 2.0F - st.time * 4.2F + phaseOffset) * 0.11F * env0;
                    const float w1 = std::sin(t1 * kTau * 2.0F - st.time * 4.2F + phaseOffset) * 0.11F * env1;
                    const Vec3 a{
                        p0.x + (p1.x - p0.x) * t0,
                        p0.y + (p1.y - p0.y) * t0 + env0 * 0.42F + w0,
                        p0.z + (p1.z - p0.z) * t0,
                    };
                    const Vec3 b{
                        p0.x + (p1.x - p0.x) * t1,
                        p0.y + (p1.y - p0.y) * t1 + env1 * 0.42F + w1,
                        p0.z + (p1.z - p0.z) * t1,
                    };
                    pushLine(lines, a, b, bridgeColor, 0.85F, 3.0F);
                }
            }
        }
        // 3. 六冲锯齿电弧裂隙射线
        if (st.relationMask & 4) {
            const Vec3 p0 = plaquePos(act, st.outerRingAngle, outerR, yBase + 0.06F);
            const Vec3 p1 = plaquePos(liuChong, st.outerRingAngle, outerR, yBase + 0.06F);
            const Rgb clashColor = mixRgb(st.theme.tertiary, {1.0F, 0.36F, 0.34F}, 0.55F);
            const int subs = 14;
            Vec3 prev = p0;
            for (int s = 1; s <= subs; ++s) {
                const float t = static_cast<float>(s) / static_cast<float>(subs);
                const float env = std::sin(t * kPi);
                const float jitterY = std::sin(st.time * 18.0F + s * 2.7F) * 0.14F * env;
                const float jitterX = std::cos(st.time * 15.0F + s * 3.1F) * 0.10F * env;
                const Vec3 cur{
                    p0.x + (p1.x - p0.x) * t + jitterX,
                    p0.y + (p1.y - p0.y) * t + jitterY + env * 0.12F,
                    p0.z + (p1.z - p0.z) * t,
                };
                pushLine(lines, prev, cur, clashColor, 0.80F, 2.8F);
                prev = cur;
            }
        }
    } else if (st.mode == 2) {
        // 双人合盘：左右两只萌兽之间的五行引力双螺旋弧桥
        const Vec3 leftPos{-kPairOffset, -0.24F, 0.0F};
        const Vec3 rightPos{kPairOffset, -0.24F, 0.0F};
        const int subs = 20;
        const bool harmonious = st.synastryScore >= 75;
        for (int strand = 0; strand < 2; ++strand) {
            const Rgb col = strand == 0 ? st.theme.primary : st.theme.tertiary;
            const float ph = strand * kPi;
            for (int s = 0; s < subs; ++s) {
                const float t0 = static_cast<float>(s) / static_cast<float>(subs);
                const float t1 = static_cast<float>(s + 1) / static_cast<float>(subs);
                const float env0 = std::sin(t0 * kPi);
                const float env1 = std::sin(t1 * kPi);
                const float amp = harmonious ? 0.18F : 0.26F;
                const float freq = harmonious ? 2.0F : 4.0F;
                const float y0 = std::sin(t0 * kTau * freq - st.time * 3.6F + ph) * amp * env0;
                const float z0 = std::cos(t0 * kTau * freq - st.time * 3.6F + ph) * amp * env0;
                const float y1 = std::sin(t1 * kTau * freq - st.time * 3.6F + ph) * amp * env1;
                const float z1 = std::cos(t1 * kTau * freq - st.time * 3.6F + ph) * amp * env1;
                pushLine(
                    lines,
                    {leftPos.x + (rightPos.x - leftPos.x) * t0, leftPos.y + y0 + env0 * 0.24F, z0},
                    {leftPos.x + (rightPos.x - leftPos.x) * t1, leftPos.y + y1 + env1 * 0.24F, z1},
                    col, 0.85F, 3.2F
                );
            }
        }
    }
}

void buildParticles(const SceneState& st, std::vector<ZodiacParticle3D>& out) {
    out.clear();
    out.reserve(st.ambient.size() + st.bursts.size() + 36);

    // 五行灵气粒子：颜色全部在 MaterialTheme.colorScheme (primary / secondary / tertiary) 家族内柔和偏移
    const Rgb elemA = (st.element % 3 == 0) ? st.theme.primary : ((st.element % 3 == 1) ? st.theme.tertiary : st.theme.secondary);
    const Rgb elemB = (st.element % 2 == 0) ? st.theme.tertiary : st.theme.primary;

    for (std::size_t i = 0; i < st.ambient.size(); ++i) {
        const auto& p = st.ambient[i];
        float a = p.angle + st.time * p.speed;
        float r = p.radius;
        float y = p.height;

        // 按五行赋予极具灵性的运动轨迹（木上升、火跃动、土沉稳环绕、金锐利公转、水柔波涟漪）
        switch (st.element) {
            case 0: // 木：轻盈螺旋上升
                y = std::fmod(p.height + st.time * 0.24F + 1.2F, 2.6F) - 1.0F;
                r += std::sin(st.time * 1.4F + p.phase) * 0.14F;
                break;
            case 1: // 火：热烈跃动升腾星火
                y = std::fmod(p.height + st.time * 0.42F + 1.2F, 2.7F) - 1.0F;
                r *= (0.72F + 0.28F * std::sin(st.time * 3.2F + p.phase));
                break;
            case 2: // 土：稳重低空星尘光环
                y = -0.82F + std::sin(a * 2.0F + p.phase) * 0.36F;
                break;
            case 3: // 金：凌厉高速环绕光芒
                a = p.angle + st.time * p.speed * 1.65F;
                y = std::sin(a * 2.0F + p.phase) * 0.72F + 0.15F;
                break;
            case 4: // 水：柔和起伏波纹
            default:
                y = -0.25F + std::sin(r * 3.0F - st.time * 2.6F + p.phase) * 0.48F;
                break;
        }

        const Rgb rawCol = mixRgb(elemA, elemB, hashFloat(static_cast<int>(i * 17 + 3)));
        const Rgb col = st.theme.isDark > 0.5F
            ? rawCol
            : mixRgb(rawCol, {0.98F, 0.96F, 1.00F}, 0.36F);
        out.push_back(ZodiacParticle3D{
            std::cos(a) * r,
            y,
            std::sin(a) * r,
            col[0], col[1], col[2],
            p.size * (st.theme.isDark > 0.5F ? 1.0F : 0.78F),
            (0.46F + 0.32F * std::sin(st.time * 2.2F + p.phase)) * (st.theme.isDark > 0.5F ? 1.0F : 0.72F),
            p.phase,
            static_cast<float>(p.shape),
        });
    }

    // 切换/点击/AI 能量爆发涡流粒子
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

    // 合盘中心碰撞能量粒子簇
    if (st.mode == 2) {
        for (int i = 0; i < 32; ++i) {
            const float ang = st.time * 2.8F + kTau * static_cast<float>(i) / 32.0F;
            const float rad = 0.16F + 0.22F * std::sin(st.time * 3.5F + static_cast<float>(i));
            const Rgb col = (i % 2 == 0) ? st.theme.primary : st.theme.tertiary;
            out.push_back(ZodiacParticle3D{
                std::cos(ang) * rad * 0.55F,
                0.02F + std::sin(ang * 1.5F) * rad,
                std::sin(ang) * rad,
                col[0], col[1], col[2],
                0.85F,
                0.92F,
                static_cast<float>(i),
                1.0F,
            });
        }
    }
}

void pushSnapshot(EngineContext& context, const SceneState& st) {
    StateSnapshot snapshot{};
    snapshot.eventSequence = st.hapticSeq;
    snapshot.eventStrength = st.lastHapticStrength;
    snapshot.integers[0] = static_cast<std::uint32_t>(st.mode);
    snapshot.integers[1] = static_cast<std::uint32_t>(st.activeZodiac);
    snapshot.integers[2] = static_cast<std::uint32_t>(st.partnerZodiac);
    snapshot.integers[3] = static_cast<std::uint32_t>(st.synastryScore);
    snapshot.floats[0] = st.energyGlow;
    snapshot.floats[1] = st.time;
    context.snapshots().publish(snapshot);
}

class ChineseZodiacScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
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

        auto& st = registry.add<SceneState>(sceneEntity);
        initAmbientParticles(st);
        st.targetOuterAngle = -kTau * static_cast<float>(st.activeZodiac) / 12.0F;
        st.outerRingAngle = st.targetOuterAngle;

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

            // 干支浑天罗盘三层环机械联动旋转
            const float outerDelta = shortestAngleDelta(st.outerRingAngle, st.targetOuterAngle);
            st.outerRingAngle += outerDelta * std::min(1.0F, dt * 6.5F);
            // 齿轮齿比：12/10 差速联动 + 缓慢匀速自转
            st.middleRingAngle = -st.outerRingAngle * 1.2F + st.time * 0.18F;
            st.innerRingAngle = st.outerRingAngle * 0.5F - st.time * 0.28F;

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

            // 按模式平滑计算 3D 相机（完整展现萌酷 3D 雕塑与三层干支浑天罗盘，上下 HUD 留足优雅呼吸空间）
            float baseDist = 6.35F;
            float targetPitchBias = 0.18F;
            Vec3 targetLook{0.0F, -0.10F, 0.0F};
            if (st.mode == 1) {
                // 合冲法阵俯瞰视角
                baseDist = 7.45F;
                targetPitchBias = 1.06F;
                targetLook = {0.0F, -0.52F, 0.0F};
            } else if (st.mode == 2) {
                // 双人合盘双萌兽并肩视角（确保两只萌兽耳朵/鹿角完整留白不裁边）
                baseDist = 8.70F;
                targetPitchBias = 0.24F;
                targetLook = {0.0F, -0.10F, 0.0F};
            } else if (st.mode == 3) {
                // 年历时光浑天仪视角
                baseDist = 6.90F;
                targetPitchBias = 0.72F;
                targetLook = {0.0F, -0.32F, 0.0F};
            }

            const float dist = baseDist / std::clamp(st.zoom, 0.65F, 1.75F);
            const float effYaw = st.orbitYaw + st.gyroTiltX * 0.24F;
            const float effPitch = std::clamp(st.orbitPitch * 0.65F + targetPitchBias * 0.35F + st.gyroTiltY * 0.16F, -0.18F, 1.28F);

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
            const float plinthTop = (st.mode == 1 ? -0.68F : -0.98F) + kPlinthTop;
            if (st.mode == 2) {
                constexpr float scale = 0.89F;
                constexpr float facing = 0.34F;
                const float y = plinthTop + kMascotSole * scale;
                st.activeMascot.update(
                    st.activeZodiac, dt, {shortestAngleDelta(facing, cameraYaw), cameraPitch, 0.5F}
                );
                st.partnerMascot.update(
                    st.partnerZodiac, dt, {shortestAngleDelta(-facing, cameraYaw), cameraPitch, -0.5F}
                );
                scene.mascotCount = 2;
                scene.mascots[0] = makeMascotDesc(
                    st.activeZodiac, {-kPairOffset, y, 0.0F}, facing + sway + spinYaw, scale, 0.0F, false
                );
                scene.mascots[1] = makeMascotDesc(
                    st.partnerZodiac, {kPairOffset, y, 0.0F}, -facing - sway - spinYaw, scale, 0.9F, true
                );
            } else {
                const float scale = st.mode == 1 ? 0.76F : 1.06F;
                st.activeMascot.update(
                    st.activeZodiac, dt, {shortestAngleDelta(0.0F, cameraYaw), cameraPitch, 0.0F}
                );
                scene.mascotCount = 1;
                scene.mascots[0] = makeMascotDesc(
                    st.activeZodiac, {0.0F, plinthTop + kMascotSole * scale, 0.0F}, sway + spinYaw, scale, 0.0F, false
                );
            }

            // ─── 构建三层干支浑天罗盘 Mesh ────────────────────────────────────
            scene.meshVertices.clear();
            scene.meshIndices.clear();
            ZodiacMeshBuilder builder(scene.meshVertices, scene.meshIndices);

            AstrolabeAnimParams astro{};
            astro.outerAngleRad = st.outerRingAngle;
            astro.middleAngleRad = st.middleRingAngle;
            astro.innerAngleRad = st.innerRingAngle;
            astro.time = st.time;
            astro.activeIndex = st.activeZodiac;
            astro.partnerIndex = st.partnerZodiac;
            astro.stageMode = st.mode;
            astro.relationMask = st.relationMask;
            astro.ringScale = st.mode == 2 ? 0.68F : (st.mode == 1 ? 0.555F : 0.48F);
            astro.yOffset = plinthTop - kPlinthTop;
            builder.buildCelestialAstrolabe(st.theme, astro);

            ++scene.meshRevision;

            // 构建 3D 法阵线带与五行粒子
            buildRelationLines(st, astro, scene);
            ++scene.linesRevision;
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
        } else if (command.type == static_cast<std::uint32_t>(CommonCommand::Resume)) {
            st.paused = false;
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
                if (!data || size < 24) return;
                std::int32_t vals[6]{};
                std::memcpy(vals, data, sizeof(vals));
                const bool signChanged = (vals[1] != st.activeZodiac) || (vals[2] != st.partnerZodiac);
                const bool modeChanged = (vals[0] != st.mode);
                st.mode = std::clamp(vals[0], 0, 3);
                st.activeZodiac = ((vals[1] % 12) + 12) % 12;
                st.partnerZodiac = ((vals[2] % 12) + 12) % 12;
                st.element = std::clamp(vals[3], 0, 4);
                st.relationMask = vals[4];
                st.synastryScore = std::clamp(vals[5], 0, 100);
                st.targetOuterAngle = -kTau * static_cast<float>(st.activeZodiac) / 12.0F;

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
                cheerMascots(st, 1.0F);
                st.energyGlow = 0.95F;
                // 点按交替：原地欢呼 / 转身一跃。
                if (++st.tapCount % 2 == 0) st.spinAnimProgress = 0.0F;
                spawnBurst(st, 1.1F);
                triggerPentatonicChime(st, (st.activeZodiac + 2) % 5, 3);
                ++st.hapticSeq;
                st.lastHapticStrength = 0.70F;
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
