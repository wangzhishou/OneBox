#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>
#include <vector>

#include "StarCatalog.hpp"
#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::constellation {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr float kTau = 6.28318530717958647692F;
constexpr float kDegToRad = kPi / 180.0F;
constexpr float kSphereRadius = 30.0F;
constexpr float kFocusSeconds = 8.0F;
constexpr int kBackgroundStarCount = 18000;
constexpr int kSynastryParticleCount = 320;
constexpr int kAmbientSwirlCount = 140;

// 指令编号（与 Kotlin EngineController 严格对齐）
enum class ConstellationCommand : std::uint32_t {
    SetState = 256,        // int32[6]: skySystem(0=Zodiac,1=Mansion), mode(0..3), sign(0..11), partner(0..11), mansion(0..27), synastryScore(0..100)
    SetDepth = 257,        // float[1]: targetDepthFactor (0..1)
    OrbitDelta = 258,      // float[3]: deltaYaw, deltaPitch, zoomFactor
    GyroAttitude = 259,    // float[6]: forward(x,y,z), up(x,y,z)
    SetBirthPlanets = 260, // float[7]: Sun, Moon, Mercury, Venus, Mars, Jupiter, Saturn ecliptic longitudes (deg)
    AiDirectorCue = 261,   // int32[2] + float[2]: cueType, intParam, floatA, floatB
    SetAudioEnabled = 262, // int32[1]: 0 or 1
    ResetCamera = 263,     // empty
    SetTheme = 264,        // payload(72 bytes): float[3] bg, primary, complementary, inverted, triadicA, triadicB
};

struct ThemeHarmony {
    std::array<float, 3> bg{0.012F, 0.016F, 0.044F};
    std::array<float, 3> primary{0.34F, 0.62F, 1.00F};
    std::array<float, 3> complementary{1.00F, 0.62F, 0.28F};
    std::array<float, 3> inverted{0.98F, 0.98F, 1.00F};
    std::array<float, 3> triadicA{0.28F, 0.88F, 0.74F};
    std::array<float, 3> triadicB{0.78F, 0.44F, 0.98F};
};

enum class SkySystem : int {
    WesternZodiac = 0,
    EasternMansions = 1,
};

enum class StageMode : int {
    Constellation = 0,
    ZodiacRing = 1,
    Synastry = 2,
    GyroSky = 3,
};

enum class AiCueType : int {
    FocusStar = 0,
    MorphDepth = 1,
    SetMood = 2,
    OrbitRing = 3,
    SynastryPulse = 4,
    EnergyBurst = 5,
    ClearMood = 6,
};

struct SceneState {
    SkySystem skySystem = SkySystem::WesternZodiac;
    StageMode mode = StageMode::Constellation;
    int activeSign = 7;        // 默认天蝎座（高辨识度经典星形）
    int partnerSign = 11;      // 默认双鱼座
    int activeMansion = 4;     // 默认心宿（心宿二）
    int synastryScore = 88;
    bool audioEnabled = true;
    bool paused = false;

    // 真实 3D 光年纵深插值 (0=地球平面天球投影, 1=真实光年对数视差)
    float depthFactor = 0.22F;
    float targetDepthFactor = 0.22F;

    // 相机与平滑运镜状态
    Vec3 camPos{0.0F, 0.0F, 0.0F};
    Vec3 camTarget{0.0F, 0.0F, -1.0F};
    Vec3 camUp{0.0F, 1.0F, 0.0F};
    Vec2 framing{};
    Vec2 signFraming{};
    std::vector<Vec3> positions;

    // 单星座 / 合盘 / 星环轨道视角参数
    float orbitYaw = 0.0F;
    float orbitPitch = 0.12F;
    float velYaw = 0.0F;
    float velPitch = 0.0F;
    float zoom = 1.0F;
    float targetZoom = 1.0F;

    // 切换星座时的跃迁与连线点亮动画
    Vec3 focusCenterDir{0.0F, 0.0F, -1.0F};
    Vec3 targetCenterDir{0.0F, 0.0F, -1.0F};
    float warpFactor = 0.0F;
    float lineReveal = 1.0F;

    // 陀螺仪寻星状态
    Vec3 gyroForward{0.0F, 0.0F, -1.0F};
    Vec3 gyroUp{0.0F, 1.0F, 0.0F};
    Vec3 smoothGyroForward{0.0F, 0.0F, -1.0F};
    Vec3 smoothGyroUp{0.0F, 1.0F, 0.0F};
    int lockedSign = 7;
    int lockedMansion = 4;
    float lockedAngleDeg = 0.0F;

    // 出生时刻 7 颗主要天体黄经（太阳、月亮、水、金、火、木、土）
    std::array<float, 7> planetLongitudes{215.0F, 128.0F, 202.0F, 245.0F, 174.0F, 312.0F, 48.0F};

    // AI 反向控屏导演状态
    int focusedStarIndex = -1;
    float focusStarTimer = 0.0F;
    Vec3 focusOffset{};
    int aiMoodId = 0; // 0 = 跟随星座元素/四象
    float moodEnergy = 0.5F;
    float synastryPulse = 0.0F;
    float burstTimer = 0.0F;

    // 平滑插值的当前星云配色与动态主题和谐色板（主色/互补色/反色/三角色）
    ThemeHarmony theme{};
    ThemeHarmony targetTheme{};
    NebulaPalette currentPalette = zodiacElementPalette(3);

    // 音频琶音队列
    float chimeTimer = 0.0F;
    int chimeNotesRemaining = 0;
    int chimeBaseIndex = 0;

    // 震动事件计数与快照节流
    std::uint32_t hapticSeq = 0;
    float lastHapticStrength = 0.0F;
    int lastRingSector = -1;
    float snapshotTimer = 0.0F;
    float time = 0.0F;
};

float hashFloat(std::uint32_t seed) {
    seed ^= seed >> 16U;
    seed *= 0x7FEB352DU;
    seed ^= seed >> 15U;
    seed *= 0x846CA68BU;
    seed ^= seed >> 16U;
    return static_cast<float>(seed & 0x00FFFFFFU) / static_cast<float>(0x01000000U);
}

std::array<float, 4> lerp4(const std::array<float, 4>& a, const std::array<float, 4>& b, float t) {
    return {
        a[0] + (b[0] - a[0]) * t,
        a[1] + (b[1] - a[1]) * t,
        a[2] + (b[2] - a[2]) * t,
        a[3] + (b[3] - a[3]) * t,
    };
}

std::array<float, 3> lerp3(const std::array<float, 3>& a, const std::array<float, 3>& b, float t) {
    return {
        a[0] + (b[0] - a[0]) * t,
        a[1] + (b[1] - a[1]) * t,
        a[2] + (b[2] - a[2]) * t,
    };
}

void triggerChime(SceneState& st, int noteCount, int baseIndex) {
    if (!st.audioEnabled) return;
    st.chimeNotesRemaining = std::clamp(noteCount, 1, 5);
    st.chimeBaseIndex = baseIndex;
    st.chimeTimer = 0.0F;
}

void pushHaptic(SceneState& st, float strength) {
    st.hapticSeq++;
    st.lastHapticStrength = strength;
}

// 在默认视角的切平面上包围实际星点。只在切换星座时计算基础取景范围。
void frameSign(SceneState& st) {
    const auto& def = st.skySystem == SkySystem::WesternZodiac
        ? zodiacDef(st.activeSign) : mansionDef(st.activeMansion);
    const Vec3 center = raDecToUnitDir(def.centerRaDeg, def.centerDecDeg);
    const Vec3 right = center.cross({0, 1, 0}).normalized();
    const Vec3 up = right.cross(center);
    Vec2 low{1, 1}, high{-1, -1};
    for (int i = 0; i < def.starCount; ++i) {
        const Vec3 dir = raDecToUnitDir(def.stars[i].raDeg, def.stars[i].decDeg);
        const Vec3 p = dir / dir.dot(center);
        low = {std::min(low.x, p.dot(right)), std::min(low.y, p.dot(up))};
        high = {std::max(high.x, p.dot(right)), std::max(high.y, p.dot(up))};
    }
    const Vec2 middle = (low + high) * 0.5F;
    st.targetCenterDir = (center + right * middle.x + up * middle.y).normalized();
    const Vec2 half = (high - low) * 0.5F;
    st.signFraming = {std::max(0.104F, half.x / 0.80F), std::max(0.18F, half.y / 0.50F)};
}

NebulaPalette themeElementPalette(const ThemeHarmony& th, int element) {
    // 将四象/四元素映射到当前主题色的 色彩和谐轮（主色 / 互补色 / 三角色A / 三角色B / 反色）
    switch (element & 3) {
        case 0: // Fire / 青龙 -> 三角色 B + 互补色
            return {
                {th.triadicB[0], th.triadicB[1], th.triadicB[2], 1.0F},
                {th.complementary[0], th.complementary[1], th.complementary[2], 1.0F},
                {th.primary[0], th.primary[1], th.primary[2], 1.0F},
                th.complementary,
            };
        case 1: // Earth / 玄武 -> 三角色 A + 主色
            return {
                {th.triadicA[0], th.triadicA[1], th.triadicA[2], 1.0F},
                {th.primary[0], th.primary[1], th.primary[2], 1.0F},
                {th.complementary[0], th.complementary[1], th.complementary[2], 1.0F},
                th.triadicA,
            };
        case 2: // Air / 白虎 -> 主色 + 三角色 B
            return {
                {th.primary[0], th.primary[1], th.primary[2], 1.0F},
                {th.triadicB[0], th.triadicB[1], th.triadicB[2], 1.0F},
                {th.triadicA[0], th.triadicA[1], th.triadicA[2], 1.0F},
                th.primary,
            };
        default: // Water / 朱雀 -> 主色 + 互补色 + 三角色 A
            return {
                {th.primary[0], th.primary[1], th.primary[2], 1.0F},
                {th.complementary[0], th.complementary[1], th.complementary[2], 1.0F},
                {th.triadicA[0], th.triadicA[1], th.triadicA[2], 1.0F},
                th.triadicB,
            };
    }
}

NebulaPalette desiredPalette(const SceneState& st) {
    const auto& th = st.theme;
    const bool eastern = st.skySystem == SkySystem::EasternMansions;
    const int element = eastern ? mansionDef(st.activeMansion).element : zodiacDef(st.activeSign).element;
    const auto sky = st.aiMoodId > 0 ? aiMoodPalette(st.aiMoodId)
        : (eastern ? fourSymbolPalette(element) : zodiacElementPalette(element));
    const auto base = themeElementPalette(th, element);
    return {
        lerp4(base.primary, sky.primary, 0.78F),
        lerp4(base.secondary, sky.secondary, 0.78F),
        lerp4(base.tertiary, sky.tertiary, 0.78F),
        lerp3(base.lineColor, sky.lineColor, 0.70F),
    };
}

std::array<float, 3> starHarmonizedRgb(float bv, const std::array<float, 3>& accent) {
    return lerp3(bvToRgb(bv), accent, 0.30F);
}

void generateBackgroundStars(std::vector<StarPoint3D>& stars) {
    stars.reserve(kBackgroundStarCount);
    const Vec3 galNormal = Vec3{0.28F, 0.84F, -0.46F}.normalized();
    const Vec3 galU = galNormal.cross(Vec3{0.0F, 1.0F, 0.0F}).normalized();
    const Vec3 galV = galNormal.cross(galU).normalized();

    for (int i = 0; i < kBackgroundStarCount; ++i) {
        const std::uint32_t s = static_cast<std::uint32_t>(i * 977 + 131);
        Vec3 dir{};
        const bool inMilkyWay = (i % 5) < 2; // 40% 聚拢在银河带
        if (inMilkyWay) {
            const float lon = hashFloat(s + 1U) * kTau;
            const float latSpread = (hashFloat(s + 2U) + hashFloat(s + 3U) - 1.0F) * 0.24F;
            dir = (galU * std::cos(lon) + galV * std::sin(lon) + galNormal * latSpread).normalized();
        } else {
            const float z = hashFloat(s + 1U) * 2.0F - 1.0F;
            const float phi = hashFloat(s + 2U) * kTau;
            const float r = std::sqrt(std::max(0.0F, 1.0F - z * z));
            dir = {r * std::cos(phi), z, r * std::sin(phi)};
        }

        const float magRoll = hashFloat(s + 4U);
        const float bv = -0.25F + hashFloat(s + 5U) * 1.75F;
        const float power = magRoll * magRoll * magRoll;
        const auto color = bvToRgb(bv);
        stars.push_back({
            dir.x, dir.y, dir.z, color[0], color[1], color[2],
            0.46F + power * (inMilkyWay ? 0.85F : 1.45F),
            0.18F + power * 0.66F, hashFloat(s + 7U), 0.0F,
        });
    }
}

void appendLine(
    std::vector<StarLine3D>& lines,
    Vec3 a,
    Vec3 b,
    const std::array<float, 3>& rgb,
    float alpha,
    float width = 1.4F
) {
    lines.push_back({a.x, a.y, a.z, rgb[0], rgb[1], rgb[2], alpha, width});
    lines.push_back({b.x, b.y, b.z, rgb[0], rgb[1], rgb[2], alpha, width});
}

void appendCircleRing(
    std::vector<StarLine3D>& lines,
    Vec3 center,
    Vec3 axisU,
    Vec3 axisV,
    float radius,
    int segments,
    const std::array<float, 3>& rgb,
    float alpha,
    float width = 1.2F
) {
    for (int i = 0; i < segments; ++i) {
        const float t0 = kTau * static_cast<float>(i) / static_cast<float>(segments);
        const float t1 = kTau * static_cast<float>(i + 1) / static_cast<float>(segments);
        const Vec3 p0 = center + (axisU * std::cos(t0) + axisV * std::sin(t0)) * radius;
        const Vec3 p1 = center + (axisU * std::cos(t1) + axisV * std::sin(t1)) * radius;
        appendLine(lines, p0, p1, rgb, alpha, width);
    }
}

// 将星座几何投影到本地局部坐标系（用于双人合盘左右对称悬浮展示）
std::vector<Vec3> buildLocalConstellationPoints(const ConstellationDef& def, float scale, float depthFactor) {
    const Vec3 centerDir = raDecToUnitDir(def.centerRaDeg, def.centerDecDeg);
    const Vec3 upRef = std::abs(centerDir.y) > 0.92F ? Vec3{1.0F, 0.0F, 0.0F} : Vec3{0.0F, 1.0F, 0.0F};
    const Vec3 right = upRef.cross(centerDir).normalized();
    const Vec3 up = centerDir.cross(right).normalized();

    std::vector<Vec3> pts;
    pts.reserve(def.starCount);
    Vec3 mean{};
    for (int i = 0; i < def.starCount; ++i) {
        const Vec3 world = starWorldPosition(def.stars[i], kSphereRadius, depthFactor);
        const Vec3 rel = world - centerDir * kSphereRadius;
        const Vec3 local{rel.dot(right), rel.dot(up), rel.dot(centerDir)};
        pts.push_back(local);
        mean += local;
    }
    if (!pts.empty()) {
        mean = mean / static_cast<float>(pts.size());
        float maxExtent = 1.0F;
        for (auto& p : pts) {
            p -= mean;
            maxExtent = std::max(maxExtent, std::sqrt(p.x * p.x + p.y * p.y));
        }
        const float norm = scale / maxExtent;
        for (auto& p : pts) {
            p.x *= norm;
            p.y *= norm;
            p.z *= norm * 0.65F;
        }
    }
    return pts;
}

// 用未缩放的相机计算侧视时的安全范围，保留手动缩放与聚焦的放大效果。
void fitOrbit(const SceneState& st, Vec2& framing) {
    const Vec3 forward = (st.camTarget - st.camPos).normalized();
    const Vec3 right = forward.cross(st.camUp).normalized();
    const Vec3 up = right.cross(forward);
    const Vec3 pivot = st.targetCenterDir * kSphereRadius;
    for (const Vec3& star : st.positions) {
        const Vec3 relative = star - pivot;
        const float distance = std::max(1.0F, kSphereRadius + relative.dot(forward));
        framing.x = std::max(framing.x, std::abs(relative.dot(right)) / (distance * 0.85F));
        framing.y = std::max(framing.y, std::abs(relative.dot(up)) / (distance * 0.52F));
    }
}

void buildConstellationGeometry(SceneState& st, Starfield3DScene& out) {
    out.stars.clear();
    out.lines.clear();
    out.particles.clear();

    const bool isZodiac = (st.skySystem == SkySystem::WesternZodiac);
    const auto& palette = st.currentPalette;
    const auto& th = st.theme;

    out.stars.reserve(192);

    if (st.mode == StageMode::Synastry) {
        // ─── 模式 2：双人引力合盘 3D 双星共振舞台（主色 × 互补色 × 三角色双螺旋粒子桥） ───
        const auto& defA = zodiacDef(st.activeSign);
        const auto& defB = zodiacDef(st.partnerSign);
        const auto colorA = lerp3(th.primary, zodiacElementPalette(2).lineColor, 0.68F);
        const auto colorB = lerp3(th.complementary, zodiacElementPalette(0).lineColor, 0.82F);
        const auto bridgeMid = th.triadicA;
        const auto bridgeAlt = th.triadicB;

        const float separation = 6.8F;
        const Vec3 centerA{-separation, 0.25F, 0.0F};
        const Vec3 centerB{separation, -0.25F, 0.0F};
        const float breath = 0.22F * std::sin(st.time * 1.4F);

        const auto ptsA = buildLocalConstellationPoints(defA, 3.6F, 0.45F + st.depthFactor * 0.55F);
        const auto ptsB = buildLocalConstellationPoints(defB, 3.6F, 0.45F + st.depthFactor * 0.55F);

        const Quat tiltA = Quat::fromAxisAngle({0.0F, 1.0F, 0.0F}, 0.28F + 0.08F * std::sin(st.time * 0.6F));
        const Quat tiltB = Quat::fromAxisAngle({0.0F, 1.0F, 0.0F}, -0.28F - 0.08F * std::cos(st.time * 0.6F));

        std::vector<Vec3> worldA(ptsA.size());
        std::vector<Vec3> worldB(ptsB.size());
        for (std::size_t i = 0; i < ptsA.size(); ++i) {
            worldA[i] = centerA + tiltA.rotate(ptsA[i]) + Vec3{0.0F, breath, 0.0F};
            const auto rgb = starHarmonizedRgb(defA.stars[i].bv, colorA);
            const float magScale = std::clamp(3.6F - defA.stars[i].mag * 0.52F, 1.15F, 3.3F);
            out.stars.push_back({
                worldA[i].x, worldA[i].y, worldA[i].z,
                rgb[0], rgb[1], rgb[2],
                magScale, 1.32F, static_cast<float>(i) * 0.17F, magScale > 1.8F ? 0.92F : 0.35F,
            });
        }
        for (std::size_t i = 0; i < ptsB.size(); ++i) {
            worldB[i] = centerB + tiltB.rotate(ptsB[i]) - Vec3{0.0F, breath, 0.0F};
            const auto rgb = starHarmonizedRgb(defB.stars[i].bv, colorB);
            const float magScale = std::clamp(3.6F - defB.stars[i].mag * 0.52F, 1.15F, 3.3F);
            out.stars.push_back({
                worldB[i].x, worldB[i].y, worldB[i].z,
                rgb[0], rgb[1], rgb[2],
                magScale, 1.32F, static_cast<float>(i) * 0.23F + 0.5F, magScale > 1.8F ? 0.92F : 0.35F,
            });
        }

        // 双星座连线
        for (int e = 0; e < defA.edgeCount; ++e) {
            appendLine(out.lines, worldA[defA.edges[e].a], worldA[defA.edges[e].b], colorA, 0.72F, 1.1F);
        }
        for (int e = 0; e < defB.edgeCount; ++e) {
            appendLine(out.lines, worldB[defB.edges[e].a], worldB[defB.edges[e].b], colorB, 0.72F, 1.1F);
        }

        // 双星座环绕全息轨道环
        const Vec3 ringU = tiltA.rotate({1.0F, 0.0F, 0.0F});
        const Vec3 ringV = tiltA.rotate({0.0F, 1.0F, 0.0F});
        appendCircleRing(out.lines, centerA, ringU, ringV, 4.55F, 96, colorA, 0.31F, 0.65F);
        const Vec3 ringBU = tiltB.rotate({1.0F, 0.0F, 0.0F});
        const Vec3 ringBV = tiltB.rotate({0.0F, 1.0F, 0.0F});
        appendCircleRing(out.lines, centerB, ringBU, ringBV, 4.55F, 96, colorB, 0.31F, 0.65F);

        // 主星之间引力光丝
        if (!worldA.empty() && !worldB.empty()) {
            const auto beamRgb = lerp3(bridgeMid, th.inverted, 0.25F);
            appendLine(out.lines, worldA[0], worldB[0], beamRgb, 0.12F + 0.35F * st.synastryPulse, 0.7F);
        }

        // 320 颗实时双星引力粒子桥（两股螺旋分别沿 主色->三角色A->互补色 与 主色->三角色B->互补色 渐变）
        const float harmony = std::clamp(static_cast<float>(st.synastryScore) / 100.0F, 0.2F, 1.0F);
        const float tension = 1.0F - harmony;
        const float flowSpeed = (0.34F + 0.55F * tension + st.synastryPulse * 0.65F);
        out.particles.reserve(kSynastryParticleCount);
        for (int i = 0; i < kSynastryParticleCount; ++i) {
            const float seed = static_cast<float>(i) / static_cast<float>(kSynastryParticleCount);
            const bool strandA = (i % 2 == 0);
            const float strand = strandA ? 1.0F : -1.0F;
            const float u = std::fmod(seed + st.time * flowSpeed * (strandA ? 1.0F : 0.86F), 1.0F);
            const float x = -separation + u * (separation * 2.0F);
            const float envelope = std::sin(u * kPi);
            const float twistFreq = 1.35F + tension * 2.0F;
            const float radius = (0.55F + 1.85F * envelope * (0.65F + 0.45F * harmony))
                               * (1.0F + 0.28F * st.synastryPulse);
            const float angle = u * kTau * twistFreq + st.time * (1.3F + tension * 1.6F);
            const float scatter = (hashFloat(i * 7U + 3U) - 0.5F) * 0.38F * envelope;
            const float arm = strand * (radius + scatter);
            const float jitter = tension * 0.36F * std::sin(u * 29.0F + st.time * 9.0F + seed * 17.0F);
            const Vec3 pos{
                x,
                std::cos(angle) * arm + jitter,
                std::sin(angle) * arm,
            };
            const auto& midColor = strandA ? bridgeMid : bridgeAlt;
            const auto rgb = u < 0.5F
                ? lerp3(colorA, midColor, u * 2.0F)
                : lerp3(midColor, colorB, (u - 0.5F) * 2.0F);
            const float size = (0.26F + 0.34F * envelope) * (1.0F + 0.4F * st.synastryPulse);
            out.particles.push_back({
                pos.x, pos.y, pos.z,
                rgb[0], rgb[1], rgb[2],
                size, 0.38F + 0.20F * envelope, seed, 0.0F,
            });
        }
        return;
    }

    if (st.mode == StageMode::ZodiacRing) {
        // ─── 模式 1：360° 全息黄道十二宫星环（主色 / 互补色 / 三角色 / 反色和谐构图） ───
        const float ringRadius = 15.5F;
        const float innerRadius = 12.2F;

        // 太阳核心（互补色日冕 + 主色外晕）
        out.stars.push_back({0.0F, 0.0F, 0.0F, th.complementary[0], th.complementary[1], th.complementary[2], 6.2F, 1.75F, 0.0F, 1.0F});
        out.stars.push_back({0.0F, 0.0F, 0.0F, th.primary[0], th.primary[1], th.primary[2], 9.5F, 0.62F, 0.3F, 0.4F});

        // 刻度与轨道使用不同的亮度，给星座轮廓留出空间。
        appendCircleRing(out.lines, {}, {1, 0, 0}, {0, 0, -1}, ringRadius, 192, th.primary, 0.53F, 0.85F);
        appendCircleRing(out.lines, {}, {1, 0, 0}, {0, 0, -1}, innerRadius, 144, th.complementary, 0.32F, 0.65F);
        appendCircleRing(out.lines, {}, {1, 0, 0}, {0, 0, -1}, 18.8F, 192, th.triadicA, 0.26F, 0.55F);
        for (int i = 0; i < 144; ++i) {
            const float a = kTau * i / 144.0F;
            const Vec3 radial{std::cos(a), 0, -std::sin(a)};
            const bool major = i % 12 == 0;
            appendLine(out.lines, radial * (major ? 17.6F : 18.35F), radial * 18.8F,
                       th.primary, major ? 0.66F : 0.30F, major ? 1.0F : 0.6F);
        }

        for (int s = 0; s < kZodiacCount; ++s) {
            const float startRad = static_cast<float>(s) * (kTau / 12.0F);
            const float midRad = (static_cast<float>(s) + 0.5F) * (kTau / 12.0F);
            const bool selected = (s == st.activeSign);
            const auto& def = zodiacDef(s);
            const auto sPal = themeElementPalette(th, def.element);

            const Vec3 pIn{std::cos(startRad) * innerRadius, 0.0F, -std::sin(startRad) * innerRadius};
            const Vec3 pOut{std::cos(startRad) * (ringRadius + 0.8F), 0.0F, -std::sin(startRad) * (ringRadius + 0.8F)};
            appendLine(out.lines, pIn, pOut, selected ? th.inverted : th.primary, selected ? 0.92F : 0.34F);

            if (selected) {
                for (int k = 0; k < 10; ++k) {
                    const float a0 = startRad + (kTau / 12.0F) * (static_cast<float>(k) / 10.0F);
                    const float a1 = startRad + (kTau / 12.0F) * (static_cast<float>(k + 1) / 10.0F);
                    appendLine(
                        out.lines,
                        {std::cos(a0) * ringRadius, 0.08F, -std::sin(a0) * ringRadius},
                        {std::cos(a1) * ringRadius, 0.08F, -std::sin(a1) * ringRadius},
                        th.complementary, 1.0F
                    );
                }
            }

            const Vec3 anchor{std::cos(midRad) * 14.0F, selected ? 2.4F : 1.55F, -std::sin(midRad) * 14.0F};
            const auto localPts = buildLocalConstellationPoints(def, selected ? 2.15F : 1.35F, selected ? 0.7F : 0.25F);
            const Quat faceOut = Quat::fromAxisAngle({0.0F, 1.0F, 0.0F}, midRad - kPi * 0.5F);
            std::vector<Vec3> wPts(localPts.size());
            for (std::size_t i = 0; i < localPts.size(); ++i) {
                wPts[i] = anchor + faceOut.rotate(localPts[i]);
                const auto rgb = starHarmonizedRgb(def.stars[i].bv, selected ? th.complementary : sPal.lineColor);
                const float size = selected ? 1.85F : 0.95F;
                out.stars.push_back({
                    wPts[i].x, wPts[i].y, wPts[i].z,
                    rgb[0], rgb[1], rgb[2],
                    size, selected ? 1.45F : 0.82F,
                    static_cast<float>(s * 7 + i) * 0.13F,
                    selected && i == 0 ? 0.95F : 0.0F,
                });
            }
            for (int e = 0; e < def.edgeCount; ++e) {
                appendLine(
                    out.lines,
                    wPts[def.edges[e].a],
                    wPts[def.edges[e].b],
                    selected ? th.complementary : sPal.lineColor,
                    selected ? 0.94F : 0.44F,
                    selected ? 1.15F : 0.65F
                );
            }
        }

        // 七大天体黄经落位轨道（沿和谐色轮循环着色）
        constexpr std::array<float, 7> planetRadii{4.2F, 5.4F, 6.5F, 7.6F, 8.8F, 10.1F, 11.3F};
        const std::array<std::array<float, 3>, 7> planetColors{{
            th.complementary,
            th.inverted,
            th.triadicA,
            th.triadicB,
            th.primary,
            lerp3(th.complementary, th.triadicA, 0.5F),
            lerp3(th.primary, th.triadicB, 0.5F),
        }};
        for (int p = 0; p < 7; ++p) {
            const float r = planetRadii[static_cast<std::size_t>(p)];
            const auto& c = planetColors[static_cast<std::size_t>(p)];
            appendCircleRing(out.lines, {}, {1, 0, 0}, {0, 0, -1}, r, 96, c, 0.18F, 0.55F);
            const float lonRad = st.planetLongitudes[static_cast<std::size_t>(p)] * kDegToRad;
            const Vec3 pPos{std::cos(lonRad) * r, 0.0F, -std::sin(lonRad) * r};
            out.stars.push_back({pPos.x, pPos.y, pPos.z, c[0], c[1], c[2], p < 2 ? 3.2F : 2.1F, 1.45F, p * 0.2F, p < 2 ? 0.75F : 0.25F});
            const Vec3 rimPos{std::cos(lonRad) * innerRadius, 0.0F, -std::sin(lonRad) * innerRadius};
            appendLine(out.lines, pPos, rimPos, c, 0.22F, 0.55F);
        }

        out.particles.reserve(kAmbientSwirlCount);
        for (int i = 0; i < kAmbientSwirlCount; ++i) {
            const float u = static_cast<float>(i) / static_cast<float>(kAmbientSwirlCount);
            const float ang = u * kTau + st.time * 0.12F;
            const float rr = innerRadius + (ringRadius - innerRadius) * hashFloat(static_cast<std::uint32_t>(i * 37 + 9));
            const float yy = (hashFloat(static_cast<std::uint32_t>(i * 53 + 7)) - 0.5F) * 1.4F;
            const auto c = lerp3(th.primary, th.complementary, u);
            out.particles.push_back({
                std::cos(ang) * rr, yy, -std::sin(ang) * rr,
                c[0], c[1], c[2],
                0.70F, 0.55F, u, 0.0F,
            });
        }
        return;
    }

    // ─── 模式 0（单星座真实 3D 光年纵深） & 模式 3（陀螺仪全天球寻星） ─────────────
    const int count = isZodiac ? kZodiacCount : kMansionCount;
    const int activeIdx = (st.mode == StageMode::GyroSky)
        ? (isZodiac ? st.lockedSign : st.lockedMansion)
        : (isZodiac ? st.activeSign : st.activeMansion);

    // 黄道参考天球大圆（互补色微光）
    constexpr float obliquity = 23.44F * kDegToRad;
    const Vec3 eclU{1.0F, 0.0F, 0.0F};
    const Vec3 eclV{0.0F, std::sin(obliquity), -std::cos(obliquity)};
    appendCircleRing(out.lines, {}, eclU, eclV, kSphereRadius * 1.02F, 256, th.complementary, st.mode == StageMode::GyroSky ? 0.20F : 0.07F, 0.55F);

    for (int idx = 0; idx < count; ++idx) {
        const auto& def = isZodiac ? zodiacDef(idx) : mansionDef(idx);
        const bool isActive = (idx == activeIdx);
        const auto defPal = themeElementPalette(th, def.element);
        const float effDepth = (st.mode == StageMode::GyroSky)
            ? 0.0F
            : (isActive ? st.depthFactor : st.depthFactor * 0.35F);

        auto& positions = st.positions;
        positions.resize(def.starCount);
        for (int i = 0; i < def.starCount; ++i) {
            positions[static_cast<std::size_t>(i)] = starWorldPosition(def.stars[i], kSphereRadius, effDepth);
            const bool isAiFocused = isActive && (st.focusedStarIndex == i) && (st.focusStarTimer > 0.0F);
            const auto starAccent = isAiFocused ? th.complementary : (isActive ? palette.lineColor : defPal.lineColor);
            const auto rgb = starHarmonizedRgb(def.stars[i].bv, starAccent);
            const float magBase = std::clamp(3.85F - def.stars[i].mag * 0.50F, 1.25F, 4.1F);
            const float size = isActive
                ? magBase * (isAiFocused ? 2.4F : (i == 0 ? 1.85F : 1.22F))
                : magBase * 0.48F;
            const float bright = isActive ? (isAiFocused ? 1.42F : 1.05F) : 0.48F;
            const float spike = isActive ? (isAiFocused || i == 0 ? 1.0F : magBase * 0.19F) : 0.0F;

            out.stars.push_back({
                positions[static_cast<std::size_t>(i)].x,
                positions[static_cast<std::size_t>(i)].y,
                positions[static_cast<std::size_t>(i)].z,
                rgb[0], rgb[1], rgb[2],
                size, bright, static_cast<float>(idx * 13 + i) * 0.11F, spike,
            });

            // 真实光年纵深标尺线（三角色 A 轻线）
            if (isActive && effDepth > 0.18F) {
                const Vec3 sphereProj = raDecToUnitDir(def.stars[i].raDeg, def.stars[i].decDeg) * kSphereRadius;
                appendLine(
                    out.lines,
                    sphereProj,
                    positions[static_cast<std::size_t>(i)],
                    th.triadicA,
                    0.28F * std::min(1.0F, (effDepth - 0.18F) * 1.6F)
                );
            }

            // AI / 点击聚焦主星脉冲光环（互补色 + 反色）
            if (isAiFocused) {
                const Vec3 sPos = positions[static_cast<std::size_t>(i)];
                const Vec3 toCam = (st.camPos - sPos).normalized();
                const Vec3 u = toCam.cross(Vec3{0.0F, 1.0F, 0.0F}).normalized();
                const Vec3 v = toCam.cross(u).normalized();
                const float pulseR = 0.82F + 0.14F * std::sin(st.time * 3.2F);
                appendCircleRing(out.lines, sPos, u, v, pulseR, 64, th.complementary, 0.74F, 0.85F);
            }
        }

        if (isActive && st.mode == StageMode::Constellation) fitOrbit(st, out.framing);
        const float reveal = isActive ? st.lineReveal : 1.0F;
        const auto activeLineRgb = lerp3(palette.lineColor, th.inverted, 0.18F);
        for (int e = 0; e < def.edgeCount; ++e) {
            const float segStart = static_cast<float>(e) / static_cast<float>(std::max<int>(1, def.edgeCount));
            const float segEnd = static_cast<float>(e + 1) / static_cast<float>(std::max<int>(1, def.edgeCount));
            if (isActive && reveal <= segStart) continue;
            const float t = isActive ? std::clamp((reveal - segStart) / (segEnd - segStart), 0.0F, 1.0F) : 1.0F;
            const Vec3 pA = positions[def.edges[e].a];
            const Vec3 pB = positions[def.edges[e].b];
            const Vec3 pEnd = pA + (pB - pA) * t;
            appendLine(
                out.lines,
                pA,
                pEnd,
                isActive ? activeLineRgb : defPal.lineColor,
                isActive ? 0.74F : (st.mode == StageMode::GyroSky ? 0.27F : 0.11F),
                isActive ? 1.20F : 0.55F
            );
            if (isActive && t < 1.0F) {
                out.stars.push_back({pEnd.x, pEnd.y, pEnd.z, activeLineRgb[0], activeLineRgb[1],
                                     activeLineRgb[2], 1.6F, 1.15F, 0.0F, 0.6F});
            }
        }
    }

    // 环绕星尘与 AI 脉冲粒子（三角色 A / 三角色 B / 互补色交织）
    const Vec3 anchor = st.targetCenterDir * kSphereRadius;
    const Vec3 upRef = std::abs(st.targetCenterDir.y) > 0.9F ? Vec3{1, 0, 0} : Vec3{0, 1, 0};
    const Vec3 u = upRef.cross(st.targetCenterDir).normalized();
    const Vec3 v = st.targetCenterDir.cross(u).normalized();

    out.particles.reserve(kAmbientSwirlCount);
    for (int i = 0; i < kAmbientSwirlCount; ++i) {
        const float f = static_cast<float>(i) / static_cast<float>(kAmbientSwirlCount);
        const float angle = f * kTau + st.time * (0.024F + st.moodEnergy * 0.048F);
        const float burstExpand = st.burstTimer > 0.0F ? (1.0F - st.burstTimer) * 14.0F : 0.0F;
        const float r = 3.5F + 9.5F * hashFloat(static_cast<std::uint32_t>(i * 71 + 3)) + burstExpand;
        const float zOff = (hashFloat(static_cast<std::uint32_t>(i * 97 + 11)) - 0.5F) * (4.0F + st.depthFactor * 12.0F);
        const Vec3 p = anchor + u * (std::cos(angle) * r) + v * (std::sin(angle) * r) + st.targetCenterDir * zOff;
        const auto c = (i % 3 == 0) ? th.triadicA : ((i % 3 == 1) ? th.triadicB : th.complementary);
        out.particles.push_back({
            p.x, p.y, p.z,
            c[0], c[1], c[2],
            0.18F + 0.24F * hashFloat(i + 42U) + st.burstTimer * 0.75F,
            0.36F + 0.42F * st.moodEnergy + st.burstTimer * 0.45F,
            f, 0.0F,
        });
    }
}

void updateConstellationSystem(EngineContext& context, float dt) {
    auto& st = context.registry().pool<SceneState>().front();
    auto& scene = context.registry().pool<Starfield3DScene>().front();
    if (st.paused) return;

    st.time += dt;

    // 1. 音频五声音阶星光琶音定时吐音
    if (st.chimeNotesRemaining > 0) {
        st.chimeTimer -= dt;
        if (st.chimeTimer <= 0.0F) {
            constexpr std::array<float, 10> kPentatonic{
                523.25F, 587.33F, 659.25F, 783.99F, 880.00F,
                1046.50F, 1174.66F, 1318.51F, 1567.98F, 1760.00F
            };
            const int noteIdx = (st.chimeBaseIndex + (5 - st.chimeNotesRemaining)) % static_cast<int>(kPentatonic.size());
            context.audioEvents().push(AudioEvent{kPentatonic[static_cast<std::size_t>(noteIdx)], 0.075F, 0.24F});
            st.chimeNotesRemaining--;
            st.chimeTimer = 0.072F;
        }
    }

    // 2. 平滑过渡参数（纵深、缩放、连线动画、跃迁、AI 脉冲、星云色板）
    const float kLerp = 1.0F - std::exp(-dt * 5.2F);
    st.depthFactor += (st.targetDepthFactor - st.depthFactor) * kLerp;
    st.zoom += (st.targetZoom - st.zoom) * kLerp;
    st.lineReveal = std::min(1.0F, st.lineReveal + dt * 1.55F);
    st.warpFactor = std::max(0.0F, st.warpFactor - dt * 1.85F);
    st.synastryPulse = std::max(0.0F, st.synastryPulse - dt * 0.9F);
    st.burstTimer = std::max(0.0F, st.burstTimer - dt * 0.85F);
    if (st.focusStarTimer > 0.0F) {
        st.focusStarTimer = std::max(0.0F, st.focusStarTimer - dt);
        if (st.focusStarTimer == 0.0F) st.focusedStarIndex = -1;
    }

    // 惯性阻尼轨道角速度
    st.orbitYaw += st.velYaw * dt;
    st.orbitPitch = std::clamp(st.orbitPitch + st.velPitch * dt, -1.22F, 1.22F);
    const float damp = std::exp(-dt * 4.5F);
    st.velYaw *= damp;
    st.velPitch *= damp;

    // 缓慢宇宙巡航呼吸感
    if (st.mode == StageMode::ZodiacRing) {
        st.orbitYaw += dt * 0.055F;
        // 检测划过十二宫刻度，触发机械星盘微震
        float normAngle = std::fmod(st.orbitYaw, kTau);
        if (normAngle < 0.0F) normAngle += kTau;
        const int sector = static_cast<int>(normAngle / (kTau / 12.0F)) % 12;
        if (st.lastRingSector != -1 && sector != st.lastRingSector && std::abs(st.velYaw) > 0.15F) {
            pushHaptic(st, 0.25F);
        }
        st.lastRingSector = sector;
    }

    // 球面插值切换焦点方向
    const Vec3 targetDir = st.targetCenterDir;
    const Vec3 blended = st.focusCenterDir + (targetDir - st.focusCenterDir) * (1.0F - std::exp(-dt * 4.6F));
    st.focusCenterDir = blended.normalized();

    // 平滑插值动态主题色板（切换主题色时避免闪烁）
    const float thLerp = 1.0F - std::exp(-dt * 6.5F);
    st.theme.bg = lerp3(st.theme.bg, st.targetTheme.bg, thLerp);
    st.theme.primary = lerp3(st.theme.primary, st.targetTheme.primary, thLerp);
    st.theme.complementary = lerp3(st.theme.complementary, st.targetTheme.complementary, thLerp);
    st.theme.inverted = lerp3(st.theme.inverted, st.targetTheme.inverted, thLerp);
    st.theme.triadicA = lerp3(st.theme.triadicA, st.targetTheme.triadicA, thLerp);
    st.theme.triadicB = lerp3(st.theme.triadicB, st.targetTheme.triadicB, thLerp);

    // 平滑星云调色板
    const auto targetPal = desiredPalette(st);
    const float palLerp = 1.0F - std::exp(-dt * 3.5F);
    st.currentPalette.primary = lerp4(st.currentPalette.primary, targetPal.primary, palLerp);
    st.currentPalette.secondary = lerp4(st.currentPalette.secondary, targetPal.secondary, palLerp);
    st.currentPalette.tertiary = lerp4(st.currentPalette.tertiary, targetPal.tertiary, palLerp);
    st.currentPalette.lineColor = lerp3(st.currentPalette.lineColor, targetPal.lineColor, palLerp);

    // 3. 按模式计算 3D 相机矩阵
    Vec2 framing = st.signFraming;
    if (st.mode == StageMode::GyroSky) {
        const float gLerp = 1.0F - std::exp(-dt * 12.0F);
        st.smoothGyroForward = (st.smoothGyroForward + (st.gyroForward - st.smoothGyroForward) * gLerp).normalized();
        st.smoothGyroUp = (st.smoothGyroUp + (st.gyroUp - st.smoothGyroUp) * gLerp).normalized();
        st.camPos = {0.0F, 0.0F, 0.0F};
        st.camTarget = st.smoothGyroForward * 10.0F;
        st.camUp = st.smoothGyroUp;
        framing = {0.0F, 0.554F};

        // 实时寻找镜头正中央最近的星座/星宿并吸附锁星
        const bool isZodiac = (st.skySystem == SkySystem::WesternZodiac);
        const int count = isZodiac ? kZodiacCount : kMansionCount;
        int bestIdx = 0;
        float bestDot = -2.0F;
        for (int i = 0; i < count; ++i) {
            const auto& def = isZodiac ? zodiacDef(i) : mansionDef(i);
            const Vec3 d = raDecToUnitDir(def.centerRaDeg, def.centerDecDeg);
            const float dp = d.dot(st.smoothGyroForward);
            if (dp > bestDot) {
                bestDot = dp;
                bestIdx = i;
            }
        }
        st.lockedAngleDeg = std::acos(std::clamp(bestDot, -1.0F, 1.0F)) / kDegToRad;
        if (isZodiac) {
            if (bestIdx != st.lockedSign && st.lockedAngleDeg < 22.0F) {
                st.lockedSign = bestIdx;
                st.lineReveal = 0.0F;
                pushHaptic(st, 0.55F);
                triggerChime(st, 2, bestIdx);
            }
        } else {
            if (bestIdx != st.lockedMansion && st.lockedAngleDeg < 16.0F) {
                st.lockedMansion = bestIdx;
                st.lineReveal = 0.0F;
                pushHaptic(st, 0.55F);
                triggerChime(st, 2, bestIdx);
            }
        }
    } else if (st.mode == StageMode::ZodiacRing) {
        const float dist = std::clamp(48.0F / st.zoom, 21.0F, 84.0F);
        const float pitch = std::clamp(0.78F + st.orbitPitch, 0.16F, 1.38F);
        st.camTarget = {0.0F, 0.6F, 0.0F};
        st.camPos = {
            std::cos(pitch) * std::sin(st.orbitYaw) * dist,
            std::sin(pitch) * dist,
            std::cos(pitch) * std::cos(st.orbitYaw) * dist,
        };
        st.camUp = {0.0F, 1.0F, 0.0F};
        framing = {0.455F, 0.63F};
    } else if (st.mode == StageMode::Synastry) {
        // 小角度巡航，避免两张星图自动转到侧面重叠。
        const float yaw = st.orbitYaw + 0.16F * std::sin(st.time * 0.24F);
        const float dist = std::clamp(32.0F / st.zoom, 14.0F, 58.0F);
        const float pitch = std::clamp(0.14F + st.orbitPitch, -0.75F, 0.85F);
        st.camTarget = {0.0F, 0.0F, 0.0F};
        st.camPos = {
            std::cos(pitch) * std::sin(yaw) * dist,
            std::sin(pitch) * dist,
            std::cos(pitch) * std::cos(yaw) * dist,
        };
        st.camUp = {0.0F, 1.0F, 0.0F};
        framing = {0.40F, 0.34F};
    } else {
        // 模式 0：单星座真实 3D 光年纵深轨道相机
        // 围绕目标星座中心点 (focusCenterDir * kSphereRadius) 旋转！
        // 当 orbitYaw = 0 时位于地球视角（原点朝向星座）；拖动旋转即可绕到侧面看真实光年纵深！
        const Vec3 pivot = st.focusCenterDir * kSphereRadius;
        const Vec3 earthToPivot = st.focusCenterDir;
        const Vec3 upRef = std::abs(earthToPivot.y) > 0.92F ? Vec3{1, 0, 0} : Vec3{0, 1, 0};
        const Vec3 basisRight = upRef.cross(earthToPivot).normalized();
        const Vec3 basisUp = earthToPivot.cross(basisRight).normalized();

        const float focusZoom = 1.0F + 0.28F * std::min(st.focusStarTimer * 2.0F, 1.0F)
            * std::clamp((kFocusSeconds - st.focusStarTimer) * 2.0F, 0.0F, 1.0F);
        const float orbitRadius = std::clamp(kSphereRadius / (st.zoom * focusZoom), 14.0F, 52.0F);
        const float cosP = std::cos(st.orbitPitch);
        const float sinP = std::sin(st.orbitPitch);
        const float cosY = std::cos(st.orbitYaw);
        const float sinY = std::sin(st.orbitYaw);

        // yaw=0, pitch=0 -> offset = -earthToPivot * orbitRadius -> 正好从地球望向星座
        const Vec3 dirFromPivot =
            (-earthToPivot) * (cosP * cosY)
            + basisRight * (cosP * sinY)
            + basisUp * sinP;
        // 聚焦时把轨道中心平滑移向所选恒星，避免放大后星点跑出屏幕。
        Vec3 offset{};
        const auto& def = st.skySystem == SkySystem::WesternZodiac
            ? zodiacDef(st.activeSign) : mansionDef(st.activeMansion);
        if (st.focusStarTimer > 0 && st.focusedStarIndex >= 0 && st.focusedStarIndex < def.starCount) {
            const Vec3 star = starWorldPosition(def.stars[st.focusedStarIndex], kSphereRadius, st.depthFactor);
            offset = (star - pivot) * 0.75F;
        }
        st.focusOffset += (offset - st.focusOffset) * kLerp;
        st.camTarget = pivot + st.focusOffset;
        st.camPos = st.camTarget + dirFromPivot * orbitRadius;
        st.camUp = basisUp;
    }

    // 4. 填充 Starfield3DScene 并自增版本号上传 GPU
    scene.cameraPos = st.camPos;
    scene.cameraTarget = st.camTarget;
    scene.cameraUp = st.camUp;
    scene.framing = framing;
    scene.time = st.time;
    scene.warpFactor = st.warpFactor;
    scene.nebulaIntensity = 1.05F + 0.25F * st.moodEnergy;
    scene.bgColor = {st.theme.bg[0], st.theme.bg[1], st.theme.bg[2], 1.0F};
    scene.nebulaPrimary = st.currentPalette.primary;
    scene.nebulaSecondary = st.currentPalette.secondary;
    scene.nebulaTertiary = st.currentPalette.tertiary;
    scene.invertedCoreColor = {st.theme.inverted[0], st.theme.inverted[1], st.theme.inverted[2], 1.0F};

    buildConstellationGeometry(st, scene);
    st.framing += (scene.framing - st.framing) * kLerp;
    scene.framing = st.framing;
    scene.starsRevision++;
    scene.linesRevision++;
    scene.particlesRevision++;

    // 5. 每 40ms 发布一次 StateSnapshot 回传 Kotlin UI（Gyro 锁星、纵深值、震动事件等）
    st.snapshotTimer += dt;
    if (st.snapshotTimer >= 0.04F) {
        st.snapshotTimer = 0.0F;
        StateSnapshot snap{};
        snap.eventSequence = st.hapticSeq;
        snap.eventStrength = st.lastHapticStrength;
        snap.integers[0] = static_cast<std::uint32_t>(st.skySystem);
        snap.integers[1] = static_cast<std::uint32_t>(st.mode);
        snap.integers[2] = static_cast<std::uint32_t>(st.activeSign);
        snap.integers[3] = static_cast<std::uint32_t>(st.partnerSign);
        snap.integers[4] = static_cast<std::uint32_t>(st.activeMansion);
        snap.integers[5] = static_cast<std::uint32_t>(st.lockedSign);
        snap.integers[6] = static_cast<std::uint32_t>(st.lockedMansion);
        snap.integers[7] = static_cast<std::uint32_t>(st.focusedStarIndex >= 0 ? st.focusedStarIndex : 999);
        snap.floats[0] = st.depthFactor;
        snap.floats[1] = st.zoom;
        snap.floats[2] = st.orbitYaw;
        snap.floats[3] = st.orbitPitch;
        snap.floats[4] = st.lockedAngleDeg;
        context.snapshots().publish(snap);
    }
}

class ConstellationScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.audioEnabled = true;
        context.supportsIdle = false;

        auto& registry = context.registry();
        const Entity root = registry.create();

        Camera2D camera{};
        camera.clearColor = {0.0F, 0.0F, 0.0F, 1.0F};
        camera.bloomStrength = 0.0F;
        camera.toneMappingExposure = 0.0F;
        registry.pool<Camera2D>().add(root, camera);

        SceneState state{};
        frameSign(state);
        state.focusCenterDir = state.targetCenterDir;
        state.framing = state.signFraming;
        registry.pool<SceneState>().add(root, std::move(state));
        auto& sky = registry.pool<Starfield3DScene>().add(root, Starfield3DScene{});
        generateBackgroundStars(sky.backgroundStars);

        context.systems().addPostPhysics(updateConstellationSystem);
    }

    void onStart(EngineContext& context) override {
        auto& st = context.registry().pool<SceneState>().front();
        st.lineReveal = 0.0F;
        st.warpFactor = 0.65F;
        triggerChime(st, 3, st.activeSign);
    }

    void onCommand(EngineContext& context, const Command& command) override {
        auto& st = context.registry().pool<SceneState>().front();
        switch (static_cast<CommonCommand>(command.type)) {
            case CommonCommand::Pause:
                st.paused = true;
                return;
            case CommonCommand::Resume:
                st.paused = false;
                return;
            case CommonCommand::Reset:
                resetCamera(st);
                return;
            default:
                break;
        }
        handleCustomCommand(st, command.type, command.payload.data(), command.payloadSize);
    }

    void onPayload(
        EngineContext& context,
        std::uint32_t type,
        const std::uint8_t* data,
        std::size_t size
    ) override {
        auto& st = context.registry().pool<SceneState>().front();
        handleCustomCommand(st, type, data, size);
    }

    void onDetach(EngineContext&) override {}

private:
    static void resetCamera(SceneState& st) {
        st.focusedStarIndex = -1;
        st.focusStarTimer = 0.0F;
        st.orbitYaw = 0.0F;
        st.orbitPitch = (st.mode == StageMode::ZodiacRing) ? 0.0F : 0.06F;
        st.velYaw = 0.0F;
        st.velPitch = 0.0F;
        st.targetZoom = 1.0F;
    }

    static void handleCustomCommand(
        SceneState& st,
        std::uint32_t type,
        const std::uint8_t* data,
        std::size_t size
    ) {
        switch (static_cast<ConstellationCommand>(type)) {
            case ConstellationCommand::SetState: {
                if (!data || size < 24) return;
                std::int32_t vals[6]{};
                std::memcpy(vals, data, sizeof(vals));
                const auto nextSys = vals[0] == 1 ? SkySystem::EasternMansions : SkySystem::WesternZodiac;
                const auto nextMode = static_cast<StageMode>(std::clamp(vals[1], 0, 3));
                const int nextSign = ((vals[2] % kZodiacCount) + kZodiacCount) % kZodiacCount;
                const int nextPartner = ((vals[3] % kZodiacCount) + kZodiacCount) % kZodiacCount;
                const int nextMansion = ((vals[4] % kMansionCount) + kMansionCount) % kMansionCount;
                const int nextScore = std::clamp(vals[5], 0, 100);

                const bool targetChanged = (nextSys != st.skySystem)
                    || (nextSys == SkySystem::WesternZodiac && nextSign != st.activeSign)
                    || (nextSys == SkySystem::EasternMansions && nextMansion != st.activeMansion)
                    || (nextMode != st.mode);

                st.skySystem = nextSys;
                st.mode = nextMode;
                st.activeSign = nextSign;
                st.partnerSign = nextPartner;
                st.activeMansion = nextMansion;
                st.synastryScore = nextScore;

                if (targetChanged) {
                    frameSign(st);
                    st.focusOffset = {};
                    st.velYaw = st.velPitch = 0.0F;
                    st.lineReveal = 0.0F;
                    st.warpFactor = 0.85F;
                    st.focusedStarIndex = -1;
                    st.focusStarTimer = 0.0F;
                    if (nextMode == StageMode::ZodiacRing) {
                        // 把星环平滑对准当前选中的星座宫位
                        st.orbitYaw = (static_cast<float>(nextSign) + 0.5F) * (kTau / 12.0F) + kPi * 0.5F;
                        st.orbitPitch = 0.0F;
                        st.targetZoom = 1.0F;
                    } else if (nextMode == StageMode::Constellation) {
                        st.orbitYaw = 0.0F;
                        st.orbitPitch = 0.06F;
                        st.targetZoom = 1.0F;
                    } else if (nextMode == StageMode::Synastry) {
                        st.orbitYaw = 0.0F;
                        st.orbitPitch = 0.08F;
                        st.targetZoom = 1.0F;
                        st.synastryPulse = 1.0F;
                    }
                    pushHaptic(st, 0.42F);
                    triggerChime(st, 3, nextSys == SkySystem::WesternZodiac ? nextSign : nextMansion);
                }
                break;
            }
            case ConstellationCommand::SetDepth: {
                if (!data || size < 4) return;
                float depth = 0.0F;
                std::memcpy(&depth, data, sizeof(depth));
                st.targetDepthFactor = std::clamp(depth, 0.0F, 1.0F);
                break;
            }
            case ConstellationCommand::OrbitDelta: {
                if (!data || size < 12) return;
                float vals[3]{};
                std::memcpy(vals, data, sizeof(vals));
                st.orbitYaw += vals[0];
                st.orbitPitch = std::clamp(st.orbitPitch + vals[1], -1.22F, 1.22F);
                st.velYaw = vals[0] * 14.0F;
                st.velPitch = vals[1] * 14.0F;
                if (vals[2] > 0.01F && std::abs(vals[2] - 1.0F) > 0.0005F) {
                    st.targetZoom = std::clamp(st.targetZoom * vals[2], 0.55F, 2.4F);
                }
                break;
            }
            case ConstellationCommand::GyroAttitude: {
                if (!data || size < 24) return;
                float vals[6]{};
                std::memcpy(vals, data, sizeof(vals));
                st.gyroForward = Vec3{vals[0], vals[1], vals[2]}.normalized();
                st.gyroUp = Vec3{vals[3], vals[4], vals[5]}.normalized();
                break;
            }
            case ConstellationCommand::SetBirthPlanets: {
                if (!data || size < 28) return;
                std::memcpy(st.planetLongitudes.data(), data, 28);
                break;
            }
            case ConstellationCommand::AiDirectorCue: {
                if (!data || size < 16) return;
                std::int32_t ints[2]{};
                float floats[2]{};
                std::memcpy(ints, data, 8);
                std::memcpy(floats, data + 8, 8);
                const auto cue = static_cast<AiCueType>(ints[0]);
                switch (cue) {
                    case AiCueType::FocusStar:
                        st.focusedStarIndex = std::max(0, ints[1]);
                        st.focusStarTimer = kFocusSeconds;
                        pushHaptic(st, 0.35F);
                        triggerChime(st, 2, st.focusedStarIndex + 2);
                        break;
                    case AiCueType::MorphDepth:
                        st.targetDepthFactor = std::clamp(floats[0], 0.0F, 1.0F);
                        if (st.mode == StageMode::Constellation && st.targetDepthFactor > 0.5F) {
                            // AI 讲解真实光年纵深时，顺手给一点优雅的侧角运镜展示立体纵深！
                            st.velYaw = 0.65F;
                        }
                        break;
                    case AiCueType::SetMood:
                        st.aiMoodId = std::clamp(ints[1], 0, 5);
                        st.moodEnergy = std::clamp(floats[0], 0.15F, 1.0F);
                        break;
                    case AiCueType::OrbitRing:
                        st.mode = StageMode::ZodiacRing;
                        st.warpFactor = 0.72F;
                        st.targetZoom = 1.05F;
                        triggerChime(st, 4, st.activeSign);
                        break;
                    case AiCueType::SynastryPulse:
                        st.synastryPulse = 1.0F;
                        st.burstTimer = 0.85F;
                        pushHaptic(st, 0.48F);
                        triggerChime(st, 3, st.partnerSign);
                        break;
                    case AiCueType::EnergyBurst:
                        st.burstTimer = 1.0F;
                        st.lineReveal = 0.0F;
                        pushHaptic(st, 0.35F);
                        triggerChime(st, 3, 4);
                        break;
                    case AiCueType::ClearMood:
                        st.aiMoodId = 0;
                        st.moodEnergy = 0.5F;
                        break;
                }
                break;
            }
            case ConstellationCommand::SetAudioEnabled: {
                if (!data || size < 4) return;
                std::int32_t enabled = 1;
                std::memcpy(&enabled, data, sizeof(enabled));
                st.audioEnabled = (enabled != 0);
                break;
            }
            case ConstellationCommand::ResetCamera:
                resetCamera(st);
                break;
            case ConstellationCommand::SetTheme: {
                if (!data || size < 72) return;
                float vals[18]{};
                std::memcpy(vals, data, sizeof(vals));
                st.targetTheme.bg = {vals[0], vals[1], vals[2]};
                st.targetTheme.primary = {vals[3], vals[4], vals[5]};
                st.targetTheme.complementary = {vals[6], vals[7], vals[8]};
                st.targetTheme.inverted = {vals[9], vals[10], vals[11]};
                st.targetTheme.triadicA = {vals[12], vals[13], vals[14]};
                st.targetTheme.triadicB = {vals[15], vals[16], vals[17]};
                // 首帧收到主题立刻同步，避免闪一下默认深蓝
                if (st.time < 0.25F) {
                    st.theme = st.targetTheme;
                    st.currentPalette = desiredPalette(st);
                }
                break;
            }
            default:
                break;
        }
    }
};

const bool kConstellationRegistered = GameRegistry::registerGame("constellation", [] {
    return std::make_unique<ConstellationScene>();
});

}  // namespace
}  // namespace onebox::constellation
