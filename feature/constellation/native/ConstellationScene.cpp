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
constexpr int kBackgroundStarCount = 1500;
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

struct BackgroundStar {
    Vec3 dir;
    float radius;
    std::array<float, 3> rgb;
    float size;
    float brightness;
    float twinklePhase;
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
    float fovDegrees = 52.0F;
    float targetFov = 52.0F;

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
    int aiMoodId = 0; // 0 = 跟随星座元素/四象
    float moodEnergy = 0.5F;
    float synastryPulse = 0.0F;
    float burstTimer = 0.0F;

    // 平滑插值的当前星云配色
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

    std::vector<BackgroundStar> bgStars;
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

Vec3 activeTargetDir(const SceneState& st) {
    if (st.skySystem == SkySystem::WesternZodiac) {
        const auto& def = zodiacDef(st.activeSign);
        return raDecToUnitDir(def.centerRaDeg, def.centerDecDeg);
    }
    const auto& def = mansionDef(st.activeMansion);
    return raDecToUnitDir(def.centerRaDeg, def.centerDecDeg);
}

NebulaPalette desiredPalette(const SceneState& st) {
    if (st.aiMoodId > 0) return aiMoodPalette(st.aiMoodId);
    if (st.skySystem == SkySystem::EasternMansions) {
        return fourSymbolPalette(mansionDef(st.activeMansion).element);
    }
    return zodiacElementPalette(zodiacDef(st.activeSign).element);
}

void generateBackgroundStars(SceneState& st) {
    st.bgStars.clear();
    st.bgStars.reserve(kBackgroundStarCount);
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
        const float radius = 64.0F + hashFloat(s + 6U) * 76.0F;
        const float size = inMilkyWay
            ? (0.28F + std::pow(magRoll, 3.0F) * 1.15F)
            : (0.34F + std::pow(magRoll, 2.6F) * 1.45F);
        const float brightness = 0.28F + std::pow(magRoll, 2.0F) * 0.72F;
        st.bgStars.push_back(BackgroundStar{
            dir,
            radius,
            bvToRgb(bv),
            size,
            brightness,
            hashFloat(s + 7U),
        });
    }
}

void appendLine(
    std::vector<StarLine3D>& lines,
    Vec3 a,
    Vec3 b,
    const std::array<float, 3>& rgb,
    float alpha
) {
    lines.push_back({a.x, a.y, a.z, rgb[0], rgb[1], rgb[2], alpha});
    lines.push_back({b.x, b.y, b.z, rgb[0], rgb[1], rgb[2], alpha});
}

void appendCircleRing(
    std::vector<StarLine3D>& lines,
    Vec3 center,
    Vec3 axisU,
    Vec3 axisV,
    float radius,
    int segments,
    const std::array<float, 3>& rgb,
    float alpha
) {
    for (int i = 0; i < segments; ++i) {
        const float t0 = kTau * static_cast<float>(i) / static_cast<float>(segments);
        const float t1 = kTau * static_cast<float>(i + 1) / static_cast<float>(segments);
        const Vec3 p0 = center + (axisU * std::cos(t0) + axisV * std::sin(t0)) * radius;
        const Vec3 p1 = center + (axisU * std::cos(t1) + axisV * std::sin(t1)) * radius;
        appendLine(lines, p0, p1, rgb, alpha);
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

void buildConstellationGeometry(SceneState& st, Starfield3DScene& out) {
    out.stars.clear();
    out.lines.clear();
    out.particles.clear();

    const bool isZodiac = (st.skySystem == SkySystem::WesternZodiac);
    const auto& palette = st.currentPalette;

    // 1. 背景深空恒星（始终存在，保证全屏 360° 纵深感）
    out.stars.reserve(st.bgStars.size() + 320);
    for (const auto& bg : st.bgStars) {
        const Vec3 pos = bg.dir * bg.radius;
        out.stars.push_back({
            pos.x, pos.y, pos.z,
            bg.rgb[0], bg.rgb[1], bg.rgb[2],
            bg.size, bg.brightness, bg.twinklePhase, 0.0F,
        });
    }

    if (st.mode == StageMode::Synastry) {
        // ─── 模式 2：双人引力合盘 3D 双星共振舞台 ─────────────────────────────────
        const auto& defA = zodiacDef(st.activeSign);
        const auto& defB = zodiacDef(st.partnerSign);
        const auto palA = zodiacElementPalette(defA.element);
        const auto palB = zodiacElementPalette(defB.element);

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
            const auto rgb = bvToRgb(defA.stars[i].bv);
            const float magScale = std::clamp(3.6F - defA.stars[i].mag * 0.52F, 1.15F, 3.3F);
            out.stars.push_back({
                worldA[i].x, worldA[i].y, worldA[i].z,
                rgb[0], rgb[1], rgb[2],
                magScale, 1.32F, static_cast<float>(i) * 0.17F, magScale > 1.8F ? 0.92F : 0.35F,
            });
        }
        for (std::size_t i = 0; i < ptsB.size(); ++i) {
            worldB[i] = centerB + tiltB.rotate(ptsB[i]) - Vec3{0.0F, breath, 0.0F};
            const auto rgb = bvToRgb(defB.stars[i].bv);
            const float magScale = std::clamp(3.6F - defB.stars[i].mag * 0.52F, 1.15F, 3.3F);
            out.stars.push_back({
                worldB[i].x, worldB[i].y, worldB[i].z,
                rgb[0], rgb[1], rgb[2],
                magScale, 1.32F, static_cast<float>(i) * 0.23F + 0.5F, magScale > 1.8F ? 0.92F : 0.35F,
            });
        }

        // 双星座连线
        for (int e = 0; e < defA.edgeCount; ++e) {
            appendLine(out.lines, worldA[defA.edges[e].a], worldA[defA.edges[e].b], palA.lineColor, 0.85F);
        }
        for (int e = 0; e < defB.edgeCount; ++e) {
            appendLine(out.lines, worldB[defB.edges[e].a], worldB[defB.edges[e].b], palB.lineColor, 0.85F);
        }

        // 双星座环绕全息轨道环
        const Vec3 ringU = tiltA.rotate({1.0F, 0.0F, 0.0F});
        const Vec3 ringV = tiltA.rotate({0.0F, 1.0F, 0.0F});
        appendCircleRing(out.lines, centerA, ringU, ringV, 4.55F, 56, palA.lineColor, 0.26F);
        const Vec3 ringBU = tiltB.rotate({1.0F, 0.0F, 0.0F});
        const Vec3 ringBV = tiltB.rotate({0.0F, 1.0F, 0.0F});
        appendCircleRing(out.lines, centerB, ringBU, ringBV, 4.55F, 56, palB.lineColor, 0.26F);

        // 主星之间引力光丝
        if (!worldA.empty() && !worldB.empty()) {
            const auto midRgb = lerp3(palA.lineColor, palB.lineColor, 0.5F);
            appendLine(out.lines, worldA[0], worldB[0], midRgb, 0.42F + 0.35F * st.synastryPulse);
        }

        // 320 颗实时双星引力粒子桥（契合度高=柔和双螺旋金蓝星流，低=高频张力跃动光弧）
        const float harmony = std::clamp(static_cast<float>(st.synastryScore) / 100.0F, 0.2F, 1.0F);
        const float tension = 1.0F - harmony;
        const float flowSpeed = (0.34F + 0.55F * tension + st.synastryPulse * 0.65F);
        out.particles.reserve(kSynastryParticleCount);
        for (int i = 0; i < kSynastryParticleCount; ++i) {
            const float seed = static_cast<float>(i) / static_cast<float>(kSynastryParticleCount);
            const float strand = (i % 2 == 0) ? 1.0F : -1.0F;
            const float u = std::fmod(seed + st.time * flowSpeed * (i % 2 == 0 ? 1.0F : 0.86F), 1.0F);
            const float x = -separation + u * (separation * 2.0F);
            const float envelope = std::sin(u * kPi);
            const float twistFreq = 2.6F + tension * 4.5F;
            const float radius = (0.55F + 1.85F * envelope * (0.65F + 0.45F * harmony))
                               * (1.0F + 0.28F * st.synastryPulse);
            const float angle = u * kTau * twistFreq * strand + st.time * (1.8F + tension * 2.2F) + seed * kTau;
            const float jitter = tension * 0.36F * std::sin(u * 29.0F + st.time * 9.0F + seed * 17.0F);
            const Vec3 pos{
                x,
                std::cos(angle) * radius + jitter,
                std::sin(angle) * radius,
            };
            const auto rgb = lerp3(palA.lineColor, palB.lineColor, u);
            const float size = (0.55F + 0.95F * envelope) * (1.0F + 0.4F * st.synastryPulse);
            out.particles.push_back({
                pos.x, pos.y, pos.z,
                rgb[0], rgb[1], rgb[2],
                size, (0.45F + 0.65F * envelope), seed, 0.0F,
            });
        }
        return;
    }

    if (st.mode == StageMode::ZodiacRing) {
        // ─── 模式 1：360° 全息黄道十二宫星环 + 太阳核心 + 出生星历七星落位 ──────────
        const float ringRadius = 15.5F;
        const float innerRadius = 12.2F;
        const std::array<float, 3> gold{0.96F, 0.80F, 0.46F};
        const std::array<float, 3> cyan{0.46F, 0.82F, 1.00F};

        // 太阳核心（中心多层发光体）
        out.stars.push_back({0.0F, 0.0F, 0.0F, 1.0F, 0.86F, 0.48F, 6.2F, 1.75F, 0.0F, 1.0F});
        out.stars.push_back({0.0F, 0.0F, 0.0F, 1.0F, 0.62F, 0.24F, 9.5F, 0.65F, 0.3F, 0.4F});

        // 双层黄道主环与内刻度环
        appendCircleRing(out.lines, {}, {1, 0, 0}, {0, 0, -1}, ringRadius, 120, gold, 0.65F);
        appendCircleRing(out.lines, {}, {1, 0, 0}, {0, 0, -1}, innerRadius, 96, cyan, 0.32F);
        appendCircleRing(out.lines, {}, {1, 0, 0}, {0, 0, -1}, 18.8F, 96, palette.lineColor, 0.18F);

        // 十二宫宫位分界刻度 + 悬浮微缩立体星座
        for (int s = 0; s < kZodiacCount; ++s) {
            const float startRad = static_cast<float>(s) * (kTau / 12.0F);
            const float midRad = (static_cast<float>(s) + 0.5F) * (kTau / 12.0F);
            const bool selected = (s == st.activeSign);
            const auto& def = zodiacDef(s);
            const auto sPal = zodiacElementPalette(def.element);

            const Vec3 pIn{std::cos(startRad) * innerRadius, 0.0F, -std::sin(startRad) * innerRadius};
            const Vec3 pOut{std::cos(startRad) * (ringRadius + 0.8F), 0.0F, -std::sin(startRad) * (ringRadius + 0.8F)};
            appendLine(out.lines, pIn, pOut, selected ? sPal.lineColor : gold, selected ? 0.92F : 0.36F);

            // 选中宫位高亮弧段
            if (selected) {
                for (int k = 0; k < 10; ++k) {
                    const float a0 = startRad + (kTau / 12.0F) * (static_cast<float>(k) / 10.0F);
                    const float a1 = startRad + (kTau / 12.0F) * (static_cast<float>(k + 1) / 10.0F);
                    appendLine(
                        out.lines,
                        {std::cos(a0) * ringRadius, 0.08F, -std::sin(a0) * ringRadius},
                        {std::cos(a1) * ringRadius, 0.08F, -std::sin(a1) * ringRadius},
                        sPal.lineColor, 1.0F
                    );
                }
            }

            // 每个宫位上方悬浮迷你 3D 星座星形
            const Vec3 anchor{std::cos(midRad) * 14.0F, selected ? 2.4F : 1.55F, -std::sin(midRad) * 14.0F};
            const auto localPts = buildLocalConstellationPoints(def, selected ? 2.15F : 1.35F, selected ? 0.7F : 0.25F);
            const Quat faceOut = Quat::fromAxisAngle({0.0F, 1.0F, 0.0F}, midRad - kPi * 0.5F);
            std::vector<Vec3> wPts(localPts.size());
            for (std::size_t i = 0; i < localPts.size(); ++i) {
                wPts[i] = anchor + faceOut.rotate(localPts[i]);
                const auto rgb = bvToRgb(def.stars[i].bv);
                const float size = selected ? 2.2F : 1.15F;
                out.stars.push_back({
                    wPts[i].x, wPts[i].y, wPts[i].z,
                    rgb[0], rgb[1], rgb[2],
                    size, selected ? 1.45F : 0.82F, static_cast<float>(s * 7 + i) * 0.13F,
                    selected && i == 0 ? 0.95F : 0.0F,
                });
            }
            for (int e = 0; e < def.edgeCount; ++e) {
                appendLine(
                    out.lines,
                    wPts[def.edges[e].a],
                    wPts[def.edges[e].b],
                    sPal.lineColor,
                    selected ? 0.95F : 0.34F
                );
            }
        }

        // 出生时刻七大天体黄经落位轨道（日、月、水、金、火、木、土）
        constexpr std::array<float, 7> planetRadii{4.2F, 5.4F, 6.5F, 7.6F, 8.8F, 10.1F, 11.3F};
        constexpr std::array<std::array<float, 3>, 7> planetColors{{
            {1.00F, 0.84F, 0.36F}, // Sun
            {0.88F, 0.92F, 1.00F}, // Moon
            {0.72F, 0.86F, 0.96F}, // Mercury
            {1.00F, 0.76F, 0.82F}, // Venus
            {1.00F, 0.44F, 0.30F}, // Mars
            {0.96F, 0.76F, 0.52F}, // Jupiter
            {0.86F, 0.80F, 0.58F}, // Saturn
        }};
        for (int p = 0; p < 7; ++p) {
            const float r = planetRadii[static_cast<std::size_t>(p)];
            appendCircleRing(out.lines, {}, {1, 0, 0}, {0, 0, -1}, r, 48, planetColors[static_cast<std::size_t>(p)], 0.14F);
            const float lonRad = st.planetLongitudes[static_cast<std::size_t>(p)] * kDegToRad;
            const Vec3 pPos{std::cos(lonRad) * r, 0.0F, -std::sin(lonRad) * r};
            const auto& c = planetColors[static_cast<std::size_t>(p)];
            out.stars.push_back({pPos.x, pPos.y, pPos.z, c[0], c[1], c[2], p < 2 ? 3.2F : 2.1F, 1.45F, p * 0.2F, p < 2 ? 0.75F : 0.25F});
            // 径向星历标尺线到黄道圈
            const Vec3 rimPos{std::cos(lonRad) * innerRadius, 0.0F, -std::sin(lonRad) * innerRadius};
            appendLine(out.lines, pPos, rimPos, c, 0.22F);
        }

        // 黄道星尘环流粒子
        out.particles.reserve(kAmbientSwirlCount);
        for (int i = 0; i < kAmbientSwirlCount; ++i) {
            const float u = static_cast<float>(i) / static_cast<float>(kAmbientSwirlCount);
            const float ang = u * kTau + st.time * 0.12F;
            const float rr = innerRadius + (ringRadius - innerRadius) * hashFloat(static_cast<std::uint32_t>(i * 37 + 9));
            const float yy = (hashFloat(static_cast<std::uint32_t>(i * 53 + 7)) - 0.5F) * 1.4F;
            out.particles.push_back({
                std::cos(ang) * rr, yy, -std::sin(ang) * rr,
                palette.lineColor[0], palette.lineColor[1], palette.lineColor[2],
                0.68F, 0.55F, u, 0.0F,
            });
        }
        return;
    }

    // ─── 模式 0（单星座真实 3D 光年纵深） & 模式 3（陀螺仪全天球寻星） ─────────────
    const int count = isZodiac ? kZodiacCount : kMansionCount;
    const int activeIdx = (st.mode == StageMode::GyroSky)
        ? (isZodiac ? st.lockedSign : st.lockedMansion)
        : (isZodiac ? st.activeSign : st.activeMansion);

    // 黄道参考天球大圆（倾斜 23.44°）
    constexpr float obliquity = 23.44F * kDegToRad;
    const Vec3 eclU{1.0F, 0.0F, 0.0F};
    const Vec3 eclV{0.0F, std::sin(obliquity), -std::cos(obliquity)};
    appendCircleRing(out.lines, {}, eclU, eclV, kSphereRadius * 1.02F, 128, {0.86F, 0.74F, 0.48F}, 0.16F);

    // 遍历所有 12 星座或 28 星宿，将真实恒星放到天球/真实光年 3D 位置
    for (int idx = 0; idx < count; ++idx) {
        const auto& def = isZodiac ? zodiacDef(idx) : mansionDef(idx);
        const bool isActive = (idx == activeIdx);
        const auto defPal = isZodiac ? zodiacElementPalette(def.element) : fourSymbolPalette(def.element);
        // 只有当前选中星座展开真实光年纵深，或者在 3D 纵深探索时全局渐进展开
        const float effDepth = (st.mode == StageMode::GyroSky)
            ? 0.0F
            : (isActive ? st.depthFactor : st.depthFactor * 0.35F);

        std::vector<Vec3> positions(def.starCount);
        for (int i = 0; i < def.starCount; ++i) {
            positions[static_cast<std::size_t>(i)] = starWorldPosition(def.stars[i], kSphereRadius, effDepth);
            const auto rgb = bvToRgb(def.stars[i].bv);
            const bool isAiFocused = isActive && (st.focusedStarIndex == i) && (st.focusStarTimer > 0.0F);
            const float magBase = std::clamp(3.65F - def.stars[i].mag * 0.52F, 0.95F, 3.6F);
            const float size = isActive
                ? (magBase * (isAiFocused ? 1.85F : 1.28F))
                : (magBase * 0.66F);
            const float bright = isActive
                ? (isAiFocused ? 2.15F : 1.45F)
                : 0.62F;
            const float spike = isActive
                ? (isAiFocused ? 1.35F : (magBase > 1.75F ? 0.95F : 0.42F))
                : (magBase > 2.2F ? 0.25F : 0.0F);

            out.stars.push_back({
                positions[static_cast<std::size_t>(i)].x,
                positions[static_cast<std::size_t>(i)].y,
                positions[static_cast<std::size_t>(i)].z,
                rgb[0], rgb[1], rgb[2],
                size, bright, static_cast<float>(idx * 13 + i) * 0.11F, spike,
            });

            // 真实光年纵深标尺线（当 depthFactor > 0.18 时，给当前星座拉出微弱的地球视向投影虚线，强化光年层次对比！）
            if (isActive && effDepth > 0.18F) {
                const Vec3 sphereProj = raDecToUnitDir(def.stars[i].raDeg, def.stars[i].decDeg) * kSphereRadius;
                appendLine(
                    out.lines,
                    sphereProj,
                    positions[static_cast<std::size_t>(i)],
                    defPal.lineColor,
                    0.22F * std::min(1.0F, (effDepth - 0.18F) * 1.6F)
                );
            }

            // AI 聚焦某颗主星时，环绕该星绘制脉冲光环
            if (isAiFocused) {
                const Vec3 sPos = positions[static_cast<std::size_t>(i)];
                const Vec3 toCam = (st.camPos - sPos).normalized();
                const Vec3 u = toCam.cross(Vec3{0.0F, 1.0F, 0.0F}).normalized();
                const Vec3 v = toCam.cross(u).normalized();
                const float pulseR = 1.05F + 0.32F * std::sin(st.time * 5.2F);
                appendCircleRing(out.lines, sPos, u, v, pulseR, 32, {1.0F, 0.88F, 0.56F}, 0.88F);
            }
        }

        // 星座连线（激活星座带顺序点亮动画，背景其他星座呈微弱星图参考）
        const float reveal = isActive ? st.lineReveal : 1.0F;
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
                defPal.lineColor,
                isActive ? 0.88F : (st.mode == StageMode::GyroSky ? 0.24F : 0.13F)
            );
        }
    }

    // 当前星座周围的环绕星尘与 AI 能量脉冲粒子
    const Vec3 anchor = activeTargetDir(st) * kSphereRadius;
    const Vec3 upRef = std::abs(anchor.normalized().y) > 0.9F ? Vec3{1, 0, 0} : Vec3{0, 1, 0};
    const Vec3 u = upRef.cross(anchor.normalized()).normalized();
    const Vec3 v = anchor.normalized().cross(u).normalized();

    out.particles.reserve(kAmbientSwirlCount);
    for (int i = 0; i < kAmbientSwirlCount; ++i) {
        const float f = static_cast<float>(i) / static_cast<float>(kAmbientSwirlCount);
        const float angle = f * kTau + st.time * (0.25F + st.moodEnergy * 0.45F);
        const float burstExpand = st.burstTimer > 0.0F ? (1.0F - st.burstTimer) * 14.0F : 0.0F;
        const float r = 3.5F + 9.5F * hashFloat(static_cast<std::uint32_t>(i * 71 + 3)) + burstExpand;
        const float zOff = (hashFloat(static_cast<std::uint32_t>(i * 97 + 11)) - 0.5F) * (4.0F + st.depthFactor * 12.0F);
        const Vec3 p = anchor + u * (std::cos(angle) * r) + v * (std::sin(angle) * r) + anchor.normalized() * zOff;
        out.particles.push_back({
            p.x, p.y, p.z,
            palette.lineColor[0], palette.lineColor[1], palette.lineColor[2],
            0.75F + st.burstTimer * 1.1F,
            0.35F + 0.45F * st.moodEnergy + st.burstTimer * 0.5F,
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
    st.fovDegrees += (st.targetFov - st.fovDegrees) * kLerp;
    st.lineReveal = std::min(1.0F, st.lineReveal + dt * 1.55F);
    st.warpFactor = std::max(0.0F, st.warpFactor - dt * 1.85F);
    st.synastryPulse = std::max(0.0F, st.synastryPulse - dt * 0.9F);
    st.burstTimer = std::max(0.0F, st.burstTimer - dt * 0.85F);
    if (st.focusStarTimer > 0.0F) st.focusStarTimer = std::max(0.0F, st.focusStarTimer - dt);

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
    } else if (st.mode == StageMode::Synastry) {
        st.orbitYaw += dt * 0.045F;
    }

    // 球面插值切换焦点方向
    const Vec3 targetDir = activeTargetDir(st);
    const Vec3 blended = st.focusCenterDir + (targetDir - st.focusCenterDir) * (1.0F - std::exp(-dt * 4.6F));
    st.focusCenterDir = blended.normalized();

    // 平滑星云调色板
    const auto targetPal = desiredPalette(st);
    const float palLerp = 1.0F - std::exp(-dt * 2.8F);
    st.currentPalette.primary = lerp4(st.currentPalette.primary, targetPal.primary, palLerp);
    st.currentPalette.secondary = lerp4(st.currentPalette.secondary, targetPal.secondary, palLerp);
    st.currentPalette.tertiary = lerp4(st.currentPalette.tertiary, targetPal.tertiary, palLerp);
    st.currentPalette.lineColor = lerp3(st.currentPalette.lineColor, targetPal.lineColor, palLerp);

    // 3. 按模式计算 3D 相机矩阵
    if (st.mode == StageMode::GyroSky) {
        const float gLerp = 1.0F - std::exp(-dt * 12.0F);
        st.smoothGyroForward = (st.smoothGyroForward + (st.gyroForward - st.smoothGyroForward) * gLerp).normalized();
        st.smoothGyroUp = (st.smoothGyroUp + (st.gyroUp - st.smoothGyroUp) * gLerp).normalized();
        st.camPos = {0.0F, 0.0F, 0.0F};
        st.camTarget = st.smoothGyroForward * 10.0F;
        st.camUp = st.smoothGyroUp;
        st.targetFov = 58.0F;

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
        const float dist = std::clamp(33.0F / st.zoom, 17.0F, 52.0F);
        const float pitch = std::clamp(0.56F + st.orbitPitch, 0.16F, 1.38F);
        st.camTarget = {0.0F, 0.6F, 0.0F};
        st.camPos = {
            std::cos(pitch) * std::sin(st.orbitYaw) * dist,
            std::sin(pitch) * dist,
            std::cos(pitch) * std::cos(st.orbitYaw) * dist,
        };
        st.camUp = {0.0F, 1.0F, 0.0F};
        st.targetFov = 48.0F;
    } else if (st.mode == StageMode::Synastry) {
        const float dist = std::clamp(22.5F / st.zoom, 12.5F, 36.0F);
        const float pitch = std::clamp(0.14F + st.orbitPitch, -0.75F, 0.85F);
        st.camTarget = {0.0F, 0.0F, 0.0F};
        st.camPos = {
            std::cos(pitch) * std::sin(st.orbitYaw) * dist,
            std::sin(pitch) * dist,
            std::cos(pitch) * std::cos(st.orbitYaw) * dist,
        };
        st.camUp = {0.0F, 1.0F, 0.0F};
        st.targetFov = 50.0F;
    } else {
        // 模式 0：单星座真实 3D 光年纵深轨道相机
        // 围绕目标星座中心点 (focusCenterDir * kSphereRadius) 旋转！
        // 当 orbitYaw = 0 时位于地球视角（原点朝向星座）；拖动旋转即可绕到侧面看真实光年纵深！
        const Vec3 pivot = st.focusCenterDir * kSphereRadius;
        const Vec3 earthToPivot = st.focusCenterDir;
        const Vec3 upRef = std::abs(earthToPivot.y) > 0.92F ? Vec3{1, 0, 0} : Vec3{0, 1, 0};
        const Vec3 basisRight = upRef.cross(earthToPivot).normalized();
        const Vec3 basisUp = earthToPivot.cross(basisRight).normalized();

        const float orbitRadius = std::clamp((26.5F / st.zoom), 12.0F, 44.0F);
        const float cosP = std::cos(st.orbitPitch);
        const float sinP = std::sin(st.orbitPitch);
        const float cosY = std::cos(st.orbitYaw);
        const float sinY = std::sin(st.orbitYaw);

        // yaw=0, pitch=0 -> offset = -earthToPivot * orbitRadius -> 正好从地球望向星座
        const Vec3 dirFromPivot =
            (-earthToPivot) * (cosP * cosY)
            + basisRight * (cosP * sinY)
            + basisUp * sinP;
        st.camTarget = pivot;
        st.camPos = pivot + dirFromPivot * orbitRadius;
        st.camUp = basisUp;
        st.targetFov = 50.0F;
    }

    // 4. 填充 Starfield3DScene 并自增版本号上传 GPU
    scene.cameraPos = st.camPos;
    scene.cameraTarget = st.camTarget;
    scene.cameraUp = st.camUp;
    scene.fovDegrees = st.fovDegrees;
    scene.time = st.time;
    scene.depthFactor = st.depthFactor;
    scene.warpFactor = st.warpFactor;
    scene.nebulaIntensity = 1.05F + 0.25F * st.moodEnergy;
    scene.moodEnergy = st.moodEnergy;
    scene.transparentBackground = false;
    scene.bgColor = {0.012F, 0.016F, 0.044F, 1.0F};
    scene.nebulaPrimary = st.currentPalette.primary;
    scene.nebulaSecondary = st.currentPalette.secondary;
    scene.nebulaTertiary = st.currentPalette.tertiary;

    buildConstellationGeometry(st, scene);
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
        camera.clearColor = {0.012F, 0.016F, 0.044F, 1.0F};
        camera.bloomStrength = 0.92F;
        camera.toneMappingExposure = 1.14F;
        registry.pool<Camera2D>().add(root, camera);

        SceneState state{};
        generateBackgroundStars(state);
        state.focusCenterDir = activeTargetDir(state);
        state.targetCenterDir = state.focusCenterDir;
        registry.pool<SceneState>().add(root, std::move(state));
        registry.pool<Starfield3DScene>().add(root, Starfield3DScene{});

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
                    st.lineReveal = 0.0F;
                    st.warpFactor = 0.85F;
                    st.focusedStarIndex = -1;
                    st.focusStarTimer = 0.0F;
                    if (nextMode == StageMode::ZodiacRing) {
                        // 把星环平滑对准当前选中的星座宫位
                        st.orbitYaw = -(static_cast<float>(nextSign) + 0.5F) * (kTau / 12.0F) + kPi * 0.5F;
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
                        st.focusStarTimer = 8.0F;
                        st.targetZoom = std::clamp(1.28F, 0.6F, 2.2F);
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
