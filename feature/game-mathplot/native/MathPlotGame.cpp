#include "MathPlotGame.hpp"

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstdlib>
#include <cstring>
#include <memory>
#include <string>
#include <string_view>
#include <vector>

#include "MathExpr.hpp"
#include "onebox/core/Command.hpp"
#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/math/Math3D.hpp"

namespace onebox::mathplot {
namespace {

constexpr std::uint32_t kCmdOrbit = 256U;
constexpr std::uint32_t kCmdPanZoom = 257U;
constexpr std::uint32_t kCmdSetParams = 258U;
constexpr std::uint32_t kCmdSetOptions = 259U;
constexpr std::uint32_t kCmdViewport = 260U;
constexpr std::uint32_t kCmdResetCamera = 261U;
constexpr std::uint32_t kCmdTheme = 262U;
constexpr std::uint32_t kCmdCurveColors = 263U;
constexpr std::uint32_t kPayloadSceneSpec = 300U;

constexpr float kPi = 3.14159265358979323846F;
constexpr float kTwoPi = 6.28318530717958647692F;

enum class PlotMode : std::uint32_t {
    Curve2D = 0,
    Curve3D = 1,
    SurfaceParam = 2,
    SurfaceExplicit = 3,
};

enum class Curve2DKind : std::uint32_t {
    Explicit = 0,   // y = f(x)
    Parametric = 1, // x(t), y(t)
    Polar = 2,      // r = f(theta)
    Implicit = 3,   // F(x, y) = 0
};

struct Curve2DItem {
    bool enabled = true;
    Curve2DKind kind = Curve2DKind::Explicit;
    std::uint32_t colorIndex = 0;
    float tMin = -6.0F;
    float tMax = 6.0F;
    CompiledExpr expr1;
    CompiledExpr expr2;
};

struct Curve3DItem {
    bool enabled = true;
    std::uint32_t colorIndex = 0;
    float tMin = 0.0F;
    float tMax = 4.0F * kPi;
    int samples = 320;
    float radius = 0.058F;
    CompiledExpr exprX;
    CompiledExpr exprY;
    CompiledExpr exprZ;
};

struct SurfaceSpec {
    bool isExplicit = false;
    float uMin = 0.0F;
    float uMax = kTwoPi;
    float vMin = 0.0F;
    float vMax = kTwoPi;
    int segU = 64;
    int segV = 64;
    float gridDensityU = 24.0F;
    float gridDensityV = 24.0F;
    CompiledExpr exprX;
    CompiledExpr exprY;
    CompiledExpr exprZ;
};

struct PlotWorldState {
    PlotMode mode = PlotMode::SurfaceParam;
    float aspect = 0.46F;

    // 2D 相机
    Vec2 center2D{0.0F, 0.0F};
    float halfExtentY2D = 4.5F;
    Vec2 targetCenter2D{0.0F, 0.0F};
    float targetHalfExtentY2D = 4.5F;
    bool smoothReset2D = false;

    // 3D 惯性轨球相机
    float yaw = 0.68F;
    float pitch = 0.46F;
    float distance = 8.8F;
    float yawVel = 0.0F;
    float pitchVel = 0.0F;
    Vec3 target3D{0.0F, 0.0F, 0.0F};
    bool smoothReset3D = false;

    // 模型自适应归一化（仅在切换新模型时刷新，拖参数时保持稳定不跳动）
    float normScale3D = 1.0F;
    Vec3 normCenter3D{0.0F, 0.0F, 0.0F};
    bool needsAutoFit3D = true;

    // 动态参数与选项
    float paramA = 1.0F;
    float paramB = 1.0F;
    float paramC = 1.0F;
    float paramAMin = 0.2F;
    float paramAMax = 3.0F;
    float animPhase = 0.0F;
    bool animateParam = false;
    bool autoRotate = true;
    bool showGrid = true;
    bool showAxes = true;
    std::uint32_t surfaceStyle = 0U; // 0=Aurora, 1=Hologram, 2=Wireframe

    std::vector<Curve2DItem> curves2D;
    std::vector<Curve3DItem> curves3D;
    SurfaceSpec surface{};

    std::uint32_t compileErrorMask = 0U;
    bool geometryDirty = true;
    bool axesDirty = true;
    float time = 0.0F;
    float last2DExtentForBuild = 4.5F;
    Vec2 last2DCenterForBuild{0.0F, 0.0F};
};

float readFloat(const Command& cmd, std::size_t offset, float fallback = 0.0F) {
    float v = fallback;
    if (cmd.payloadSize >= offset + sizeof(float)) {
        std::memcpy(&v, cmd.payload.data() + offset, sizeof(float));
    }
    return v;
}

std::uint32_t readU32(const Command& cmd, std::size_t offset, std::uint32_t fallback = 0U) {
    std::uint32_t v = fallback;
    if (cmd.payloadSize >= offset + sizeof(v)) {
        std::memcpy(&v, cmd.payload.data() + offset, sizeof(v));
    }
    return v;
}

std::array<float, 4> argbToVec4(std::uint32_t argb) {
    return {
        static_cast<float>((argb >> 16U) & 0xFFU) / 255.0F,
        static_cast<float>((argb >> 8U) & 0xFFU) / 255.0F,
        static_cast<float>(argb & 0xFFU) / 255.0F,
        static_cast<float>((argb >> 24U) & 0xFFU) / 255.0F,
    };
}

float computeNiceGridStep(float visibleHalfSpan) {
    const float target = std::max(visibleHalfSpan * 0.42F, 1e-4F);
    const float exp10 = std::pow(10.0F, std::floor(std::log10(target)));
    const float norm = target / exp10;
    if (norm < 1.5F) return exp10;
    if (norm < 3.5F) return 2.0F * exp10;
    if (norm < 7.5F) return 5.0F * exp10;
    return 10.0F * exp10;
}

float defaultDistanceForAspect(float aspect) {
    const float clamped = std::clamp(aspect, 0.36F, 2.0F);
    return clamped < 0.72F ? (7.4F + (0.72F - clamped) * 6.2F) : 6.8F;
}

bool isFiniteVec3(Vec3 v) {
    return std::isfinite(v.x) && std::isfinite(v.y) && std::isfinite(v.z)
        && std::fabs(v.x) < 1e4F && std::fabs(v.y) < 1e4F && std::fabs(v.z) < 1e4F;
}

// 数学坐标 (mx, my, mz, Z 轴向上) -> OpenGL 渲染坐标 (mx, mz, -my, Y 轴向上)
Vec3 mathToGl(float mx, float my, float mz) {
    return {mx, mz, -my};
}

std::vector<std::string_view> splitView(std::string_view sv, char delim) {
    std::vector<std::string_view> parts;
    std::size_t start = 0;
    while (start <= sv.size()) {
        const std::size_t end = sv.find(delim, start);
        if (end == std::string_view::npos) {
            parts.push_back(sv.substr(start));
            break;
        }
        parts.push_back(sv.substr(start, end - start));
        start = end + 1;
    }
    return parts;
}

float parseFloatView(std::string_view sv, float fallback) {
    if (sv.empty()) return fallback;
    std::string tmp(sv);
    char* end = nullptr;
    const float val = std::strtof(tmp.c_str(), &end);
    return (end != tmp.c_str() && std::isfinite(val)) ? val : fallback;
}

int parseIntView(std::string_view sv, int fallback) {
    if (sv.empty()) return fallback;
    std::string tmp(sv);
    char* end = nullptr;
    const long val = std::strtol(tmp.c_str(), &end, 10);
    return (end != tmp.c_str()) ? static_cast<int>(val) : fallback;
}

void setupDefaultTorus(PlotWorldState& state) {
    state.mode = PlotMode::SurfaceParam;
    state.paramA = 1.0F;
    state.paramB = 1.0F;
    state.paramC = 1.0F;
    state.paramAMin = 0.35F;
    state.paramAMax = 1.8F;
    state.surface.isExplicit = false;
    state.surface.uMin = 0.0F;
    state.surface.uMax = kTwoPi;
    state.surface.vMin = 0.0F;
    state.surface.vMax = kTwoPi;
    state.surface.segU = 68;
    state.surface.segV = 48;
    state.surface.gridDensityU = 28.0F;
    state.surface.gridDensityV = 18.0F;
    state.surface.exprX.compile("(2 + 0.68 * a * cos(v)) * cos(u)");
    state.surface.exprY.compile("(2 + 0.68 * a * cos(v)) * sin(u)");
    state.surface.exprZ.compile("0.68 * a * sin(v)");
    state.needsAutoFit3D = true;
    state.geometryDirty = true;
    state.axesDirty = true;
}

void buildAxes3D(MathPlotScene& scene, const PlotWorldState& state) {
    scene.line3DVertices.clear();
    const float len = 2.15F;
    const float arrow = 0.12F;
    const float dark = state.showAxes ? 1.0F : 0.0F;
    if (dark < 0.5F) {
        ++scene.line3DRevision;
        return;
    }

    auto pushSeg = [&](Vec3 a, Vec3 b, std::array<float, 4> col) {
        scene.line3DVertices.push_back({a.x, a.y, a.z, col[0], col[1], col[2], col[3]});
        scene.line3DVertices.push_back({b.x, b.y, b.z, col[0], col[1], col[2], col[3]});
    };

    const bool isDark = scene.isDarkTheme > 0.5F;
    const float alphaPos = isDark ? 0.85F : 0.78F;
    const float alphaNeg = isDark ? 0.25F : 0.22F;

    // 数学 X 轴 (GL +X) -> primary 偏暖红/主题色
    const std::array<float, 4> xCol{scene.primaryColor[0], scene.primaryColor[1], scene.primaryColor[2], alphaPos};
    const std::array<float, 4> xNeg{xCol[0], xCol[1], xCol[2], alphaNeg};
    // 数学 Y 轴 (GL -Z) -> tertiary
    const std::array<float, 4> yCol{scene.tertiaryColor[0], scene.tertiaryColor[1], scene.tertiaryColor[2], alphaPos};
    const std::array<float, 4> yNeg{yCol[0], yCol[1], yCol[2], alphaNeg};
    // 数学 Z 轴 (GL +Y 朝上) -> secondary
    const std::array<float, 4> zCol{scene.secondaryColor[0], scene.secondaryColor[1], scene.secondaryColor[2], alphaPos};
    const std::array<float, 4> zNeg{zCol[0], zCol[1], zCol[2], alphaNeg};

    // X 轴 (数学 X -> GL +X)
    pushSeg({-len, 0.0F, 0.0F}, {0.0F, 0.0F, 0.0F}, xNeg);
    pushSeg({0.0F, 0.0F, 0.0F}, {len, 0.0F, 0.0F}, xCol);
    pushSeg({len, 0.0F, 0.0F}, {len - arrow, arrow * 0.55F, 0.0F}, xCol);
    pushSeg({len, 0.0F, 0.0F}, {len - arrow, -arrow * 0.55F, 0.0F}, xCol);

    // Y 轴 (数学 +Y -> GL -Z)
    pushSeg({0.0F, 0.0F, len}, {0.0F, 0.0F, 0.0F}, yNeg);
    pushSeg({0.0F, 0.0F, 0.0F}, {0.0F, 0.0F, -len}, yCol);
    pushSeg({0.0F, 0.0F, -len}, {arrow * 0.55F, 0.0F, -len + arrow}, yCol);
    pushSeg({0.0F, 0.0F, -len}, {-arrow * 0.55F, 0.0F, -len + arrow}, yCol);

    // Z 轴 (数学 +Z -> GL +Y)
    pushSeg({0.0F, -len * 0.72F, 0.0F}, {0.0F, 0.0F, 0.0F}, zNeg);
    pushSeg({0.0F, 0.0F, 0.0F}, {0.0F, len, 0.0F}, zCol);
    pushSeg({0.0F, len, 0.0F}, {arrow * 0.55F, len - arrow, 0.0F}, zCol);
    pushSeg({0.0F, len, 0.0F}, {-arrow * 0.55F, len - arrow, 0.0F}, zCol);

    ++scene.line3DRevision;
}

void buildSurfaceGeometry(MathPlotScene& scene, PlotWorldState& state) {
    scene.surfaceVertices.clear();
    scene.surfaceIndices.clear();
    scene.tubeVertices.clear();
    scene.tubeIndices.clear();
    scene.curve2DVertices.clear();
    scene.curve2DIndices.clear();
    ++scene.tubeRevision;
    ++scene.curve2DRevision;

    const auto& spec = state.surface;
    if (spec.isExplicit && !spec.exprZ.valid()) {
        ++scene.surfaceRevision;
        return;
    }
    if (!spec.isExplicit && (!spec.exprX.valid() || !spec.exprY.valid() || !spec.exprZ.valid())) {
        ++scene.surfaceRevision;
        return;
    }

    const int nu = std::clamp(spec.segU, 16, 84);
    const int nv = std::clamp(spec.segV, 16, 84);
    const int cols = nu + 1;
    const int rows = nv + 1;

    std::vector<Vec3> rawPos(static_cast<std::size_t>(cols * rows));
    std::vector<std::uint8_t> validMask(static_cast<std::size_t>(cols * rows), 0U);

    EvalVars vars{};
    vars[static_cast<std::size_t>(VarSlot::A)] = state.paramA;
    vars[static_cast<std::size_t>(VarSlot::B)] = state.paramB;
    vars[static_cast<std::size_t>(VarSlot::C)] = state.paramC;
    vars[static_cast<std::size_t>(VarSlot::Time)] = state.time;

    Vec3 minB{1e9F, 1e9F, 1e9F};
    Vec3 maxB{-1e9F, -1e9F, -1e9F};
    bool anyValid = false;

    for (int iv = 0; iv <= nv; ++iv) {
        const float tv = static_cast<float>(iv) / static_cast<float>(nv);
        const float vVal = spec.vMin + (spec.vMax - spec.vMin) * tv;
        for (int iu = 0; iu <= nu; ++iu) {
            const float tu = static_cast<float>(iu) / static_cast<float>(nu);
            const float uVal = spec.uMin + (spec.uMax - spec.uMin) * tu;
            const std::size_t idx = static_cast<std::size_t>(iv * cols + iu);

            Vec3 p{};
            if (spec.isExplicit) {
                vars[static_cast<std::size_t>(VarSlot::X)] = uVal;
                vars[static_cast<std::size_t>(VarSlot::Y)] = vVal;
                vars[static_cast<std::size_t>(VarSlot::U)] = uVal;
                vars[static_cast<std::size_t>(VarSlot::V)] = vVal;
                const float zVal = spec.exprZ.eval(vars);
                p = mathToGl(uVal, vVal, zVal);
            } else {
                vars[static_cast<std::size_t>(VarSlot::U)] = uVal;
                vars[static_cast<std::size_t>(VarSlot::V)] = vVal;
                vars[static_cast<std::size_t>(VarSlot::X)] = uVal;
                vars[static_cast<std::size_t>(VarSlot::Y)] = vVal;
                const float mx = spec.exprX.eval(vars);
                const float my = spec.exprY.eval(vars);
                const float mz = spec.exprZ.eval(vars);
                p = mathToGl(mx, my, mz);
            }

            if (isFiniteVec3(p)) {
                rawPos[idx] = p;
                validMask[idx] = 1U;
                minB.x = std::min(minB.x, p.x);
                minB.y = std::min(minB.y, p.y);
                minB.z = std::min(minB.z, p.z);
                maxB.x = std::max(maxB.x, p.x);
                maxB.y = std::max(maxB.y, p.y);
                maxB.z = std::max(maxB.z, p.z);
                anyValid = true;
            }
        }
    }

    if (!anyValid) {
        ++scene.surfaceRevision;
        return;
    }

    if (state.needsAutoFit3D) {
        state.normCenter3D = (minB + maxB) * 0.5F;
        const Vec3 ext = maxB - minB;
        const float maxExtent = std::max({ext.x, ext.y, ext.z, 0.5F});
        state.normScale3D = 3.15F / maxExtent;
        state.needsAutoFit3D = false;
        scene.gridPlaneY = std::clamp((minB.y - state.normCenter3D.y) * state.normScale3D - 0.52F, -2.35F, -1.05F);
    }

    const float minYNorm = (minB.y - state.normCenter3D.y) * state.normScale3D;
    const float maxYNorm = (maxB.y - state.normCenter3D.y) * state.normScale3D;
    const float ySpan = std::max(maxYNorm - minYNorm, 0.25F);

    scene.surfaceVertices.resize(static_cast<std::size_t>(cols * rows));
    for (int iv = 0; iv <= nv; ++iv) {
        for (int iu = 0; iu <= nu; ++iu) {
            const std::size_t idx = static_cast<std::size_t>(iv * cols + iu);
            if (!validMask[idx]) continue;

            const Vec3 p = (rawPos[idx] - state.normCenter3D) * state.normScale3D;

            // 中心差分法线，极点退化时安全回退
            const int iu0 = std::max(0, iu - 1);
            const int iu1 = std::min(nu, iu + 1);
            const int iv0 = std::max(0, iv - 1);
            const int iv1 = std::min(nv, iv + 1);
            const std::size_t iU0 = static_cast<std::size_t>(iv * cols + iu0);
            const std::size_t iU1 = static_cast<std::size_t>(iv * cols + iu1);
            const std::size_t iV0 = static_cast<std::size_t>(iv0 * cols + iu);
            const std::size_t iV1 = static_cast<std::size_t>(iv1 * cols + iu);

            Vec3 du = (validMask[iU1] && validMask[iU0]) ? (rawPos[iU1] - rawPos[iU0]) : Vec3{1.0F, 0.0F, 0.0F};
            Vec3 dv = (validMask[iV1] && validMask[iV0]) ? (rawPos[iV1] - rawPos[iV0]) : Vec3{0.0F, 0.0F, 1.0F};
            Vec3 n = du.cross(dv);
            if (n.lengthSquared() < 1e-10F) {
                n = p.lengthSquared() > 1e-6F ? p.normalized() : Vec3{0.0F, 1.0F, 0.0F};
            } else {
                n = n.normalized();
            }

            const float hNorm = std::clamp((p.y - minYNorm) / ySpan, 0.0F, 1.0F);
            const float rNorm = std::clamp(std::sqrt(p.x * p.x + p.z * p.z) / 2.2F, 0.0F, 1.0F);
            const float scalar = std::clamp(hNorm * 0.72F + rNorm * 0.28F, 0.0F, 1.0F);

            scene.surfaceVertices[idx] = MathSurfaceVertex{
                p.x, p.y, p.z,
                n.x, n.y, n.z,
                static_cast<float>(iu) / static_cast<float>(nu),
                static_cast<float>(iv) / static_cast<float>(nv),
                scalar,
            };
        }
    }

    scene.surfaceIndices.reserve(static_cast<std::size_t>(nu * nv * 6));
    for (int iv = 0; iv < nv; ++iv) {
        for (int iu = 0; iu < nu; ++iu) {
            const auto v00 = static_cast<std::uint32_t>(iv * cols + iu);
            const auto v10 = v00 + 1U;
            const auto v01 = v00 + static_cast<std::uint32_t>(cols);
            const auto v11 = v01 + 1U;
            if (!validMask[v00] || !validMask[v10] || !validMask[v01] || !validMask[v11]) continue;
            scene.surfaceIndices.push_back(v00);
            scene.surfaceIndices.push_back(v10);
            scene.surfaceIndices.push_back(v11);
            scene.surfaceIndices.push_back(v00);
            scene.surfaceIndices.push_back(v11);
            scene.surfaceIndices.push_back(v01);
        }
    }

    scene.surfaceGridDensityU = spec.gridDensityU;
    scene.surfaceGridDensityV = spec.gridDensityV;
    ++scene.surfaceRevision;
}

void buildCurve3DGeometry(MathPlotScene& scene, PlotWorldState& state) {
    scene.surfaceVertices.clear();
    scene.surfaceIndices.clear();
    scene.curve2DVertices.clear();
    scene.curve2DIndices.clear();
    ++scene.surfaceRevision;
    ++scene.curve2DRevision;
    scene.tubeVertices.clear();
    scene.tubeIndices.clear();

    EvalVars vars{};
    vars[static_cast<std::size_t>(VarSlot::A)] = state.paramA;
    vars[static_cast<std::size_t>(VarSlot::B)] = state.paramB;
    vars[static_cast<std::size_t>(VarSlot::C)] = state.paramC;
    vars[static_cast<std::size_t>(VarSlot::Time)] = state.time;

    struct SampledCurve {
        std::vector<Vec3> pts;
        std::vector<float> ts;
        std::uint32_t colorIndex = 0;
        float radius = 0.055F;
    };

    std::vector<SampledCurve> sampledList;
    Vec3 minB{1e9F, 1e9F, 1e9F};
    Vec3 maxB{-1e9F, -1e9F, -1e9F};
    bool anyValid = false;

    for (const auto& item : state.curves3D) {
        if (!item.enabled || !item.exprX.valid() || !item.exprY.valid() || !item.exprZ.valid()) continue;
        const int n = std::clamp(item.samples, 64, 480);
        SampledCurve sc{};
        sc.colorIndex = item.colorIndex % 4U;
        sc.radius = item.radius;
        sc.pts.reserve(static_cast<std::size_t>(n + 1));
        sc.ts.reserve(static_cast<std::size_t>(n + 1));
        for (int i = 0; i <= n; ++i) {
            const float prog = static_cast<float>(i) / static_cast<float>(n);
            const float tVal = item.tMin + (item.tMax - item.tMin) * prog;
            vars[static_cast<std::size_t>(VarSlot::T)] = tVal;
            vars[static_cast<std::size_t>(VarSlot::U)] = tVal;
            const Vec3 p = mathToGl(item.exprX.eval(vars), item.exprY.eval(vars), item.exprZ.eval(vars));
            if (!isFiniteVec3(p)) continue;
            sc.pts.push_back(p);
            sc.ts.push_back(prog);
            minB.x = std::min(minB.x, p.x);
            minB.y = std::min(minB.y, p.y);
            minB.z = std::min(minB.z, p.z);
            maxB.x = std::max(maxB.x, p.x);
            maxB.y = std::max(maxB.y, p.y);
            maxB.z = std::max(maxB.z, p.z);
            anyValid = true;
        }
        if (sc.pts.size() >= 2U) sampledList.push_back(std::move(sc));
    }

    if (!anyValid) {
        ++scene.tubeRevision;
        return;
    }

    if (state.needsAutoFit3D) {
        state.normCenter3D = (minB + maxB) * 0.5F;
        const Vec3 ext = maxB - minB;
        const float maxExtent = std::max({ext.x, ext.y, ext.z, 0.5F});
        state.normScale3D = 3.15F / maxExtent;
        state.needsAutoFit3D = false;
        scene.gridPlaneY = std::clamp((minB.y - state.normCenter3D.y) * state.normScale3D - 0.52F, -2.35F, -1.05F);
    }

    constexpr int kRadialSegs = 8;
    for (const auto& sc : sampledList) {
        const std::size_t count = sc.pts.size();
        const auto baseVertex = static_cast<std::uint32_t>(scene.tubeVertices.size());

        // Parallel Transport Frame 避免拐点扭转
        Vec3 prevTangent = (sc.pts[1] - sc.pts[0]).normalized();
        Vec3 refUp = (std::fabs(prevTangent.y) < 0.9F) ? Vec3{0.0F, 1.0F, 0.0F} : Vec3{1.0F, 0.0F, 0.0F};
        Vec3 normal = prevTangent.cross(refUp).normalized();
        Vec3 binormal = prevTangent.cross(normal).normalized();

        for (std::size_t i = 0; i < count; ++i) {
            const Vec3 pos = (sc.pts[i] - state.normCenter3D) * state.normScale3D;
            Vec3 tangent{};
            if (i == 0) tangent = (sc.pts[1] - sc.pts[0]).normalized();
            else if (i + 1 == count) tangent = (sc.pts[i] - sc.pts[i - 1]).normalized();
            else tangent = (sc.pts[i + 1] - sc.pts[i - 1]).normalized();

            if (i > 0) {
                // 正交化更新标架
                normal = normal - tangent * normal.dot(tangent);
                if (normal.lengthSquared() < 1e-6F) {
                    const Vec3 alt = (std::fabs(tangent.y) < 0.9F) ? Vec3{0.0F, 1.0F, 0.0F} : Vec3{1.0F, 0.0F, 0.0F};
                    normal = tangent.cross(alt).normalized();
                } else {
                    normal = normal.normalized();
                }
                binormal = tangent.cross(normal).normalized();
            }

            for (int r = 0; r < kRadialSegs; ++r) {
                const float angle = kTwoPi * static_cast<float>(r) / static_cast<float>(kRadialSegs);
                const float ca = std::cos(angle);
                const float sa = std::sin(angle);
                const Vec3 ringN = (normal * ca + binormal * sa).normalized();
                const Vec3 vPos = pos + ringN * sc.radius;
                scene.tubeVertices.push_back(MathTubeVertex{
                    vPos.x, vPos.y, vPos.z,
                    ringN.x, ringN.y, ringN.z,
                    sc.ts[i],
                    static_cast<float>(sc.colorIndex),
                });
            }
        }

        for (std::size_t i = 0; i + 1 < count; ++i) {
            const auto ringA = baseVertex + static_cast<std::uint32_t>(i * kRadialSegs);
            const auto ringB = ringA + static_cast<std::uint32_t>(kRadialSegs);
            for (int r = 0; r < kRadialSegs; ++r) {
                const std::uint32_t rNext = static_cast<std::uint32_t>((r + 1) % kRadialSegs);
                const std::uint32_t a0 = ringA + static_cast<std::uint32_t>(r);
                const std::uint32_t a1 = ringA + rNext;
                const std::uint32_t b0 = ringB + static_cast<std::uint32_t>(r);
                const std::uint32_t b1 = ringB + rNext;
                scene.tubeIndices.push_back(a0);
                scene.tubeIndices.push_back(b0);
                scene.tubeIndices.push_back(b1);
                scene.tubeIndices.push_back(a0);
                scene.tubeIndices.push_back(b1);
                scene.tubeIndices.push_back(a1);
            }
        }
    }

    ++scene.tubeRevision;
}

void appendPolylineRibbon2D(
    MathPlotScene& scene,
    const std::vector<Vec2>& pts,
    const std::vector<float>& progs,
    std::uint32_t colorIndex
) {
    if (pts.size() < 2U) return;
    const auto base = static_cast<std::uint32_t>(scene.curve2DVertices.size());
    const float colIdx = static_cast<float>(colorIndex % 4U);

    for (std::size_t i = 0; i < pts.size(); ++i) {
        Vec2 dir{};
        if (i == 0) dir = pts[1] - pts[0];
        else if (i + 1 == pts.size()) dir = pts[i] - pts[i - 1];
        else dir = pts[i + 1] - pts[i - 1];
        const float len = std::sqrt(dir.x * dir.x + dir.y * dir.y);
        Vec2 n = (len > 1e-6F) ? Vec2{-dir.y / len, dir.x / len} : Vec2{0.0F, 1.0F};
        scene.curve2DVertices.push_back({pts[i].x, pts[i].y, n.x, n.y, -1.0F, progs[i], colIdx});
        scene.curve2DVertices.push_back({pts[i].x, pts[i].y, n.x, n.y,  1.0F, progs[i], colIdx});
    }

    for (std::size_t i = 0; i + 1 < pts.size(); ++i) {
        const auto v0 = base + static_cast<std::uint32_t>(i * 2);
        const auto v1 = v0 + 1U;
        const auto v2 = v0 + 2U;
        const auto v3 = v0 + 3U;
        scene.curve2DIndices.push_back(v0);
        scene.curve2DIndices.push_back(v2);
        scene.curve2DIndices.push_back(v3);
        scene.curve2DIndices.push_back(v0);
        scene.curve2DIndices.push_back(v3);
        scene.curve2DIndices.push_back(v1);
    }
}

void appendSegmentRibbon2D(
    MathPlotScene& scene,
    Vec2 a,
    Vec2 b,
    float progress,
    std::uint32_t colorIndex
) {
    const Vec2 dir = b - a;
    const float len = std::sqrt(dir.x * dir.x + dir.y * dir.y);
    if (len < 1e-6F) return;
    const Vec2 n{-dir.y / len, dir.x / len};
    const auto base = static_cast<std::uint32_t>(scene.curve2DVertices.size());
    const float colIdx = static_cast<float>(colorIndex % 4U);
    scene.curve2DVertices.push_back({a.x, a.y, n.x, n.y, -1.0F, progress, colIdx});
    scene.curve2DVertices.push_back({a.x, a.y, n.x, n.y,  1.0F, progress, colIdx});
    scene.curve2DVertices.push_back({b.x, b.y, n.x, n.y, -1.0F, progress, colIdx});
    scene.curve2DVertices.push_back({b.x, b.y, n.x, n.y,  1.0F, progress, colIdx});
    scene.curve2DIndices.push_back(base + 0U);
    scene.curve2DIndices.push_back(base + 2U);
    scene.curve2DIndices.push_back(base + 3U);
    scene.curve2DIndices.push_back(base + 0U);
    scene.curve2DIndices.push_back(base + 3U);
    scene.curve2DIndices.push_back(base + 1U);
}

void buildImplicitMarchingSquares(
    MathPlotScene& scene,
    const Curve2DItem& item,
    const PlotWorldState& state,
    float minX,
    float maxX,
    float minY,
    float maxY
) {
    constexpr int kGridN = 84;
    const int cols = kGridN + 1;
    std::vector<float> field(static_cast<std::size_t>(cols * cols));

    EvalVars vars{};
    vars[static_cast<std::size_t>(VarSlot::A)] = state.paramA;
    vars[static_cast<std::size_t>(VarSlot::B)] = state.paramB;
    vars[static_cast<std::size_t>(VarSlot::C)] = state.paramC;
    vars[static_cast<std::size_t>(VarSlot::Time)] = state.time;

    const float dx = (maxX - minX) / static_cast<float>(kGridN);
    const float dy = (maxY - minY) / static_cast<float>(kGridN);

    for (int iy = 0; iy <= kGridN; ++iy) {
        const float y = minY + dy * static_cast<float>(iy);
        vars[static_cast<std::size_t>(VarSlot::Y)] = y;
        for (int ix = 0; ix <= kGridN; ++ix) {
            const float x = minX + dx * static_cast<float>(ix);
            vars[static_cast<std::size_t>(VarSlot::X)] = x;
            field[static_cast<std::size_t>(iy * cols + ix)] = item.expr1.eval(vars);
        }
    }

    auto interp = [](Vec2 p0, Vec2 p1, float v0, float v1) -> Vec2 {
        const float denom = v1 - v0;
        const float t = (std::fabs(denom) < 1e-7F) ? 0.5F : std::clamp(-v0 / denom, 0.0F, 1.0F);
        return {p0.x + (p1.x - p0.x) * t, p0.y + (p1.y - p0.y) * t};
    };

    for (int iy = 0; iy < kGridN; ++iy) {
        const float y0 = minY + dy * static_cast<float>(iy);
        const float y1 = y0 + dy;
        for (int ix = 0; ix < kGridN; ++ix) {
            const float x0 = minX + dx * static_cast<float>(ix);
            const float x1 = x0 + dx;
            const float v00 = field[static_cast<std::size_t>(iy * cols + ix)];
            const float v10 = field[static_cast<std::size_t>(iy * cols + ix + 1)];
            const float v11 = field[static_cast<std::size_t>((iy + 1) * cols + ix + 1)];
            const float v01 = field[static_cast<std::size_t>((iy + 1) * cols + ix)];
            if (!std::isfinite(v00) || !std::isfinite(v10) || !std::isfinite(v11) || !std::isfinite(v01)) {
                continue;
            }
            const int mask = ((v00 > 0.0F) ? 1 : 0)
                | ((v10 > 0.0F) ? 2 : 0)
                | ((v11 > 0.0F) ? 4 : 0)
                | ((v01 > 0.0F) ? 8 : 0);
            if (mask == 0 || mask == 15) continue;

            const Vec2 p00{x0, y0};
            const Vec2 p10{x1, y0};
            const Vec2 p11{x1, y1};
            const Vec2 p01{x0, y1};

            const Vec2 eBottom = interp(p00, p10, v00, v10);
            const Vec2 eRight = interp(p10, p11, v10, v11);
            const Vec2 eTop = interp(p01, p11, v01, v11);
            const Vec2 eLeft = interp(p00, p01, v00, v01);
            const float prog = (static_cast<float>(ix + iy)) / static_cast<float>(2 * kGridN);

            switch (mask) {
                case 1: case 14: appendSegmentRibbon2D(scene, eLeft, eBottom, prog, item.colorIndex); break;
                case 2: case 13: appendSegmentRibbon2D(scene, eBottom, eRight, prog, item.colorIndex); break;
                case 3: case 12: appendSegmentRibbon2D(scene, eLeft, eRight, prog, item.colorIndex); break;
                case 4: case 11: appendSegmentRibbon2D(scene, eRight, eTop, prog, item.colorIndex); break;
                case 5:
                    appendSegmentRibbon2D(scene, eLeft, eTop, prog, item.colorIndex);
                    appendSegmentRibbon2D(scene, eBottom, eRight, prog, item.colorIndex);
                    break;
                case 6: case 9: appendSegmentRibbon2D(scene, eBottom, eTop, prog, item.colorIndex); break;
                case 7: case 8: appendSegmentRibbon2D(scene, eLeft, eTop, prog, item.colorIndex); break;
                case 10:
                    appendSegmentRibbon2D(scene, eLeft, eBottom, prog, item.colorIndex);
                    appendSegmentRibbon2D(scene, eRight, eTop, prog, item.colorIndex);
                    break;
                default: break;
            }
        }
    }
}

void buildCurve2DGeometry(MathPlotScene& scene, PlotWorldState& state) {
    scene.surfaceVertices.clear();
    scene.surfaceIndices.clear();
    scene.tubeVertices.clear();
    scene.tubeIndices.clear();
    ++scene.surfaceRevision;
    ++scene.tubeRevision;
    scene.curve2DVertices.clear();
    scene.curve2DIndices.clear();

    const float halfY = std::max(state.halfExtentY2D, 0.05F);
    const float halfX = halfY * std::clamp(state.aspect, 0.35F, 2.5F);
    const float minX = state.center2D.x - halfX * 1.15F;
    const float maxX = state.center2D.x + halfX * 1.15F;
    const float minY = state.center2D.y - halfY * 1.15F;
    const float maxY = state.center2D.y + halfY * 1.15F;

    state.last2DExtentForBuild = halfY;
    state.last2DCenterForBuild = state.center2D;

    EvalVars vars{};
    vars[static_cast<std::size_t>(VarSlot::A)] = state.paramA;
    vars[static_cast<std::size_t>(VarSlot::B)] = state.paramB;
    vars[static_cast<std::size_t>(VarSlot::C)] = state.paramC;
    vars[static_cast<std::size_t>(VarSlot::Time)] = state.time;

    std::vector<Vec2> runPts;
    std::vector<float> runProgs;

    for (const auto& item : state.curves2D) {
        if (!item.enabled || !item.expr1.valid()) continue;

        if (item.kind == Curve2DKind::Implicit) {
            buildImplicitMarchingSquares(scene, item, state, minX, maxX, minY, maxY);
            continue;
        }

        runPts.clear();
        runProgs.clear();

        if (item.kind == Curve2DKind::Explicit) {
            constexpr int kSamples = 480;
            const float jumpLimit = halfY * 2.6F;
            for (int i = 0; i <= kSamples; ++i) {
                const float prog = static_cast<float>(i) / static_cast<float>(kSamples);
                const float x = minX + (maxX - minX) * prog;
                vars[static_cast<std::size_t>(VarSlot::X)] = x;
                vars[static_cast<std::size_t>(VarSlot::T)] = x;
                const float y = item.expr1.eval(vars);
                const bool ok = std::isfinite(y) && std::fabs(y - state.center2D.y) < halfY * 8.0F;
                if (!ok) {
                    appendPolylineRibbon2D(scene, runPts, runProgs, item.colorIndex);
                    runPts.clear();
                    runProgs.clear();
                    continue;
                }
                if (!runPts.empty() && std::fabs(y - runPts.back().y) > jumpLimit) {
                    appendPolylineRibbon2D(scene, runPts, runProgs, item.colorIndex);
                    runPts.clear();
                    runProgs.clear();
                }
                runPts.push_back({x, y});
                runProgs.push_back(prog);
            }
            appendPolylineRibbon2D(scene, runPts, runProgs, item.colorIndex);
        } else if (item.kind == Curve2DKind::Parametric) {
            if (!item.expr2.valid()) continue;
            constexpr int kSamples = 520;
            for (int i = 0; i <= kSamples; ++i) {
                const float prog = static_cast<float>(i) / static_cast<float>(kSamples);
                const float t = item.tMin + (item.tMax - item.tMin) * prog;
                vars[static_cast<std::size_t>(VarSlot::T)] = t;
                vars[static_cast<std::size_t>(VarSlot::U)] = t;
                const float x = item.expr1.eval(vars);
                const float y = item.expr2.eval(vars);
                if (!std::isfinite(x) || !std::isfinite(y) || std::fabs(x) > 1e4F || std::fabs(y) > 1e4F) {
                    appendPolylineRibbon2D(scene, runPts, runProgs, item.colorIndex);
                    runPts.clear();
                    runProgs.clear();
                    continue;
                }
                runPts.push_back({x, y});
                runProgs.push_back(prog);
            }
            appendPolylineRibbon2D(scene, runPts, runProgs, item.colorIndex);
        } else if (item.kind == Curve2DKind::Polar) {
            constexpr int kSamples = 560;
            for (int i = 0; i <= kSamples; ++i) {
                const float prog = static_cast<float>(i) / static_cast<float>(kSamples);
                const float th = item.tMin + (item.tMax - item.tMin) * prog;
                vars[static_cast<std::size_t>(VarSlot::Theta)] = th;
                vars[static_cast<std::size_t>(VarSlot::T)] = th;
                vars[static_cast<std::size_t>(VarSlot::X)] = th;
                const float r = item.expr1.eval(vars);
                if (!std::isfinite(r) || std::fabs(r) > 1e4F) {
                    appendPolylineRibbon2D(scene, runPts, runProgs, item.colorIndex);
                    runPts.clear();
                    runProgs.clear();
                    continue;
                }
                runPts.push_back({r * std::cos(th), r * std::sin(th)});
                runProgs.push_back(prog);
            }
            appendPolylineRibbon2D(scene, runPts, runProgs, item.colorIndex);
        }
    }

    ++scene.curve2DRevision;
}

Vec2 projectPoint3D(const Mat4& viewProj, Vec3 p) {
    const float cx = viewProj.m[0] * p.x + viewProj.m[4] * p.y + viewProj.m[8] * p.z + viewProj.m[12];
    const float cy = viewProj.m[1] * p.x + viewProj.m[5] * p.y + viewProj.m[9] * p.z + viewProj.m[13];
    const float cw = viewProj.m[3] * p.x + viewProj.m[7] * p.y + viewProj.m[11] * p.z + viewProj.m[15];
    if (cw <= 0.05F) return {-2.0F, -2.0F};
    const float nx = cx / cw;
    const float ny = cy / cw;
    // 转成屏幕归一化坐标 [0,1] (Y 向下)
    return {nx * 0.5F + 0.5F, 0.5F - ny * 0.5F};
}

void parseSceneSpec(PlotWorldState& state, std::string_view text) {
    state.compileErrorMask = 0U;
    state.animPhase = 0.0F;
    PlotMode nextMode = state.mode;
    std::vector<Curve2DItem> next2D;
    std::vector<Curve3DItem> next3D;
    SurfaceSpec nextSurf{};
    std::string surfX, surfY, surfZ;
    bool resetView = false;

    const auto lines = splitView(text, '\n');
    for (const auto rawLine : lines) {
        if (rawLine.empty()) continue;
        if (rawLine.starts_with("MODE=")) {
            const auto val = rawLine.substr(5);
            if (val == "CURVE2D") nextMode = PlotMode::Curve2D;
            else if (val == "CURVE3D") nextMode = PlotMode::Curve3D;
            else if (val == "SURFACE_EXPLICIT") {
                nextMode = PlotMode::SurfaceExplicit;
                nextSurf.isExplicit = true;
            } else {
                nextMode = PlotMode::SurfaceParam;
                nextSurf.isExplicit = false;
            }
        } else if (rawLine.starts_with("RESET_VIEW=")) {
            resetView = (rawLine.substr(11) == "1");
        } else if (rawLine.starts_with("PARAM_A=")) {
            const auto parts = splitView(rawLine.substr(8), ',');
            if (parts.size() >= 1) state.paramA = parseFloatView(parts[0], state.paramA);
            if (parts.size() >= 2) state.paramAMin = parseFloatView(parts[1], state.paramAMin);
            if (parts.size() >= 3) state.paramAMax = parseFloatView(parts[2], state.paramAMax);
        } else if (rawLine.starts_with("PARAM_B=")) {
            state.paramB = parseFloatView(rawLine.substr(8), state.paramB);
        } else if (rawLine.starts_with("VIEW2D=")) {
            const auto parts = splitView(rawLine.substr(7), ',');
            if (parts.size() >= 3) {
                state.center2D = {parseFloatView(parts[0], 0.0F), parseFloatView(parts[1], 0.0F)};
                const float baseExtent = std::clamp(parseFloatView(parts[2], 4.5F), 0.2F, 50.0F);
                const float portraitBoost = state.aspect < 0.75F ? (0.95F / std::max(state.aspect, 0.42F)) : 1.0F;
                state.halfExtentY2D = std::clamp(baseExtent * portraitBoost * 0.85F, 0.2F, 60.0F);
                state.targetCenter2D = state.center2D;
                state.targetHalfExtentY2D = state.halfExtentY2D;
                state.smoothReset2D = false;
            }
        } else if (rawLine.starts_with("RANGE_U=")) {
            const auto parts = splitView(rawLine.substr(8), ',');
            if (parts.size() >= 2) {
                nextSurf.uMin = parseFloatView(parts[0], 0.0F);
                nextSurf.uMax = parseFloatView(parts[1], kTwoPi);
            }
            if (parts.size() >= 3) nextSurf.segU = parseIntView(parts[2], 64);
        } else if (rawLine.starts_with("RANGE_V=")) {
            const auto parts = splitView(rawLine.substr(8), ',');
            if (parts.size() >= 2) {
                nextSurf.vMin = parseFloatView(parts[0], 0.0F);
                nextSurf.vMax = parseFloatView(parts[1], kTwoPi);
            }
            if (parts.size() >= 3) nextSurf.segV = parseIntView(parts[2], 64);
        } else if (rawLine.starts_with("GRID_DENSITY=")) {
            const auto parts = splitView(rawLine.substr(13), ',');
            if (parts.size() >= 2) {
                nextSurf.gridDensityU = std::clamp(parseFloatView(parts[0], 24.0F), 6.0F, 64.0F);
                nextSurf.gridDensityV = std::clamp(parseFloatView(parts[1], 24.0F), 6.0F, 64.0F);
            }
        } else if (rawLine.starts_with("SURF_X=")) {
            surfX = std::string(rawLine.substr(7));
        } else if (rawLine.starts_with("SURF_Y=")) {
            surfY = std::string(rawLine.substr(7));
        } else if (rawLine.starts_with("SURF_Z=")) {
            surfZ = std::string(rawLine.substr(7));
        } else if (rawLine.starts_with("C2D|")) {
            // C2D|enabled|kind|colorIdx|tMin|tMax|expr1|expr2
            const auto p = splitView(rawLine, '|');
            if (p.size() >= 8) {
                Curve2DItem item{};
                item.enabled = (p[1] == "1");
                if (p[2] == "PARAM") item.kind = Curve2DKind::Parametric;
                else if (p[2] == "POLAR") item.kind = Curve2DKind::Polar;
                else if (p[2] == "IMPLICIT") item.kind = Curve2DKind::Implicit;
                else item.kind = Curve2DKind::Explicit;
                item.colorIndex = static_cast<std::uint32_t>(std::max(0, parseIntView(p[3], 0)));
                item.tMin = parseFloatView(p[4], -6.0F);
                item.tMax = parseFloatView(p[5], 6.0F);
                if (!item.expr1.compile(p[6])) {
                    state.compileErrorMask |= (1U << std::min<std::size_t>(next2D.size(), 7));
                }
                if (item.kind == Curve2DKind::Parametric) {
                    if (!item.expr2.compile(p[7])) {
                        state.compileErrorMask |= (1U << std::min<std::size_t>(next2D.size(), 7));
                    }
                }
                next2D.push_back(std::move(item));
            }
        } else if (rawLine.starts_with("C3D|")) {
            // C3D|enabled|colorIdx|tMin|tMax|samples|radius|exprX|exprY|exprZ
            const auto p = splitView(rawLine, '|');
            if (p.size() >= 10) {
                Curve3DItem item{};
                item.enabled = (p[1] == "1");
                item.colorIndex = static_cast<std::uint32_t>(std::max(0, parseIntView(p[2], 0)));
                item.tMin = parseFloatView(p[3], 0.0F);
                item.tMax = parseFloatView(p[4], 4.0F * kPi);
                item.samples = parseIntView(p[5], 320);
                item.radius = std::clamp(parseFloatView(p[6], 0.055F), 0.02F, 0.14F);
                const bool okX = item.exprX.compile(p[7]);
                const bool okY = item.exprY.compile(p[8]);
                const bool okZ = item.exprZ.compile(p[9]);
                if (!okX || !okY || !okZ) {
                    state.compileErrorMask |= (1U << std::min<std::size_t>(next3D.size(), 7));
                }
                next3D.push_back(std::move(item));
            }
        }
    }

    state.mode = nextMode;
    if (nextMode == PlotMode::Curve2D) {
        state.curves2D = std::move(next2D);
    } else if (nextMode == PlotMode::Curve3D) {
        state.curves3D = std::move(next3D);
        state.needsAutoFit3D = true;
    } else {
        if (nextSurf.isExplicit) {
            if (!nextSurf.exprZ.compile(surfZ)) state.compileErrorMask |= 1U;
        } else {
            const bool okX = nextSurf.exprX.compile(surfX);
            const bool okY = nextSurf.exprY.compile(surfY);
            const bool okZ = nextSurf.exprZ.compile(surfZ);
            if (!okX || !okY || !okZ) state.compileErrorMask |= 1U;
        }
        state.surface = std::move(nextSurf);
        state.needsAutoFit3D = true;
    }

    if (resetView) {
        state.yaw = 0.68F;
        state.pitch = 0.46F;
        state.distance = defaultDistanceForAspect(state.aspect);
        state.yawVel = 0.0F;
        state.pitchVel = 0.0F;
        state.target3D = {0.0F, 0.0F, 0.0F};
    }

    state.geometryDirty = true;
    state.axesDirty = true;
}

void updateSystem(EngineContext& context, float dt) {
    auto& statePool = context.registry().pool<PlotWorldState>();
    auto& scenePool = context.registry().pool<MathPlotScene>();
    auto& camPool = context.registry().pool<Camera2D>();
    if (statePool.empty() || scenePool.empty()) return;

    auto& state = statePool.front();
    auto& scene = scenePool.front();

    state.time += dt;
    scene.time = state.time;

    // 动画播放驱动参数 a 优雅往返
    if (state.animateParam) {
        state.animPhase += dt * 0.95F;
        const float wave = 0.5F - 0.5F * std::cos(state.animPhase);
        const float nextA = state.paramAMin + (state.paramAMax - state.paramAMin) * wave;
        if (std::fabs(nextA - state.paramA) > 1e-4F) {
            state.paramA = nextA;
            state.geometryDirty = true;
        }
    }

    const bool is3D = (state.mode != PlotMode::Curve2D);
    scene.is3D = is3D;
    scene.surfaceStyle = state.surfaceStyle;
    scene.showGrid = state.showGrid;
    scene.showAxes = state.showAxes;

    if (!camPool.empty()) {
        auto& cam = camPool.front();
        cam.clearColor = scene.transparentBackground
            ? std::array<float, 4>{0.0F, 0.0F, 0.0F, 0.0F}
            : scene.bgColor;
        // 深色主题强 Bloom 霓虹感，浅色主题克制通透
        cam.bloomStrength = scene.isDarkTheme > 0.5F ? 0.52F : 0.08F;
        cam.toneMappingExposure = scene.isDarkTheme > 0.5F ? 1.08F : 0.0F;
        cam.additiveBlending = false;
    }

    if (is3D) {
        if (state.smoothReset3D) {
            const float k = std::min(1.0F, dt * 8.0F);
            const float targetDist = defaultDistanceForAspect(state.aspect);
            state.yaw += (0.68F - state.yaw) * k;
            state.pitch += (0.46F - state.pitch) * k;
            state.distance += (targetDist - state.distance) * k;
            state.target3D = state.target3D * (1.0F - k);
            state.yawVel = 0.0F;
            state.pitchVel = 0.0F;
            if (std::fabs(state.yaw - 0.68F) < 0.005F && std::fabs(state.pitch - 0.46F) < 0.005F
                && std::fabs(state.distance - targetDist) < 0.02F) {
                state.smoothReset3D = false;
            }
        } else {
            // 惯性阻尼旋转 + 缓慢自转展示
            state.yaw += state.yawVel * dt;
            state.pitch = std::clamp(state.pitch + state.pitchVel * dt, -1.42F, 1.42F);
            const float damping = std::exp(-dt * 5.2F);
            state.yawVel *= damping;
            state.pitchVel *= damping;
            if (state.autoRotate && std::fabs(state.yawVel) < 0.05F) {
                state.yaw += dt * 0.24F;
            }
        }

        const float cp = std::cos(state.pitch);
        const float sp = std::sin(state.pitch);
        const float cy = std::cos(state.yaw);
        const float sy = std::sin(state.yaw);
        scene.cameraTarget = state.target3D;
        scene.cameraPos = state.target3D + Vec3{
            state.distance * cp * sy,
            state.distance * sp,
            state.distance * cp * cy,
        };
        scene.cameraUp = {0.0F, 1.0F, 0.0F};
        // 竖屏适当放大距离感，保证全屏留白黄金比例
        scene.fovDegrees = (state.aspect < 0.7F) ? 46.0F : 40.0F;

        if (state.axesDirty) {
            buildAxes3D(scene, state);
            state.axesDirty = false;
        }
        if (state.geometryDirty) {
            if (state.mode == PlotMode::Curve3D) {
                buildCurve3DGeometry(scene, state);
            } else {
                buildSurfaceGeometry(scene, state);
            }
            state.geometryDirty = false;
        }
    } else {
        if (state.smoothReset2D) {
            const float k = std::min(1.0F, dt * 8.5F);
            state.center2D.x += (state.targetCenter2D.x - state.center2D.x) * k;
            state.center2D.y += (state.targetCenter2D.y - state.center2D.y) * k;
            state.halfExtentY2D += (state.targetHalfExtentY2D - state.halfExtentY2D) * k;
            if (std::fabs(state.center2D.x - state.targetCenter2D.x) < 0.01F
                && std::fabs(state.center2D.y - state.targetCenter2D.y) < 0.01F
                && std::fabs(state.halfExtentY2D - state.targetHalfExtentY2D) < 0.01F) {
                state.smoothReset2D = false;
            }
            state.geometryDirty = true;
        }

        const float shiftX = std::fabs(state.center2D.x - state.last2DCenterForBuild.x);
        const float shiftY = std::fabs(state.center2D.y - state.last2DCenterForBuild.y);
        const float scaleRatio = state.halfExtentY2D / std::max(state.last2DExtentForBuild, 1e-4F);
        if (shiftX > state.halfExtentY2D * 0.06F || shiftY > state.halfExtentY2D * 0.06F
            || scaleRatio > 1.06F || scaleRatio < 0.94F) {
            state.geometryDirty = true;
        }

        scene.center2D = state.center2D;
        scene.halfExtentY2D = state.halfExtentY2D;
        const float minHalfSpan = state.halfExtentY2D * std::min(1.0F, std::clamp(state.aspect, 0.35F, 2.5F));
        scene.gridStep2D = computeNiceGridStep(minHalfSpan);

        if (state.geometryDirty) {
            buildCurve2DGeometry(scene, state);
            state.geometryDirty = false;
        }
    }

    // 发布精简快照供 Kotlin 叠层显示清晰轴标与刻度
    StateSnapshot snap{};
    snap.integers[0] = is3D ? 1U : 0U;
    snap.integers[1] = state.compileErrorMask;
    snap.integers[2] = state.animateParam ? 1U : 0U;
    snap.integers[3] = state.surfaceStyle;

    if (!is3D) {
        const float halfY = state.halfExtentY2D;
        const float halfX = halfY * std::clamp(state.aspect, 0.35F, 2.5F);
        snap.floats[0] = state.center2D.x - halfX;
        snap.floats[1] = state.center2D.x + halfX;
        snap.floats[2] = state.center2D.y - halfY;
        snap.floats[3] = state.center2D.y + halfY;
        snap.floats[4] = scene.gridStep2D;
    } else {
        constexpr float kDegToRad = 3.14159265F / 180.0F;
        const Mat4 proj = Mat4::perspective(scene.fovDegrees * kDegToRad, std::clamp(state.aspect, 0.35F, 2.5F), 0.1F, 120.0F);
        const Mat4 view = Mat4::lookAt(scene.cameraPos, scene.cameraTarget, scene.cameraUp);
        const Mat4 vp = proj * view;
        const Vec2 xEnd = projectPoint3D(vp, {2.35F, 0.0F, 0.0F});
        const Vec2 yEnd = projectPoint3D(vp, {0.0F, 0.0F, -2.35F});
        const Vec2 zEnd = projectPoint3D(vp, {0.0F, 2.35F, 0.0F});
        snap.floats[5] = xEnd.x;
        snap.floats[6] = xEnd.y;
        snap.floats[7] = yEnd.x;
        snap.floats[8] = yEnd.y;
        snap.floats[9] = zEnd.x;
        snap.floats[10] = zEnd.y;
    }
    snap.floats[11] = state.paramA;
    snap.floats[12] = state.paramB;
    context.snapshots().publish(snap);
}

}  // namespace

void MathPlotGame::onAttach(EngineContext& context) {
    const Entity world = context.registry().create();
    context.registry().add<Camera2D>(world);
    auto& state = context.registry().add<PlotWorldState>(world);
    context.registry().add<MathPlotScene>(world);
    setupDefaultTorus(state);
    context.systems().addPrePhysics(&updateSystem);
}

void MathPlotGame::onStart(EngineContext& context) {
    auto& statePool = context.registry().pool<PlotWorldState>();
    if (!statePool.empty()) {
        statePool.front().geometryDirty = true;
        statePool.front().axesDirty = true;
    }
}

void MathPlotGame::onCommand(EngineContext& context, const Command& command) {
    auto& statePool = context.registry().pool<PlotWorldState>();
    auto& scenePool = context.registry().pool<MathPlotScene>();
    if (statePool.empty() || scenePool.empty()) return;
    auto& state = statePool.front();
    auto& scene = scenePool.front();

    switch (command.type) {
        case kCmdOrbit: {
            const float dYaw = readFloat(command, 0);
            const float dPitch = readFloat(command, 4);
            if (state.mode != PlotMode::Curve2D) {
                state.smoothReset3D = false;
                state.yaw += dYaw;
                state.pitch = std::clamp(state.pitch + dPitch, -1.42F, 1.42F);
                state.yawVel = std::clamp(dYaw * 24.0F, -6.5F, 6.5F);
                state.pitchVel = std::clamp(dPitch * 24.0F, -5.0F, 5.0F);
            }
            break;
        }
        case kCmdPanZoom: {
            const float dxNorm = readFloat(command, 0);
            const float dyNorm = readFloat(command, 4);
            const float scaleFactor = std::clamp(readFloat(command, 8, 1.0F), 0.5F, 2.0F);
            const float pivotX = readFloat(command, 12, 0.5F);
            const float pivotY = readFloat(command, 16, 0.5F);

            if (state.mode == PlotMode::Curve2D) {
                state.smoothReset2D = false;
                const float aspect = std::clamp(state.aspect, 0.35F, 2.5F);
                const float worldW = 2.0F * state.halfExtentY2D * aspect;
                const float worldH = 2.0F * state.halfExtentY2D;
                state.center2D.x -= dxNorm * worldW;
                state.center2D.y += dyNorm * worldH;

                if (std::fabs(scaleFactor - 1.0F) > 1e-4F) {
                    const float newHalfY = std::clamp(state.halfExtentY2D / scaleFactor, 0.15F, 80.0F);
                    const float ratio = newHalfY / state.halfExtentY2D;
                    const float ndcX = pivotX * 2.0F - 1.0F;
                    const float ndcY = 1.0F - pivotY * 2.0F;
                    const float anchorX = state.center2D.x + ndcX * state.halfExtentY2D * aspect;
                    const float anchorY = state.center2D.y + ndcY * state.halfExtentY2D;
                    state.center2D.x = anchorX - (anchorX - state.center2D.x) * ratio;
                    state.center2D.y = anchorY - (anchorY - state.center2D.y) * ratio;
                    state.halfExtentY2D = newHalfY;
                }
            } else {
                state.smoothReset3D = false;
                if (std::fabs(scaleFactor - 1.0F) > 1e-4F) {
                    state.distance = std::clamp(state.distance / scaleFactor, 2.4F, 18.0F);
                }
                if (std::fabs(dxNorm) > 1e-5F || std::fabs(dyNorm) > 1e-5F) {
                    const Vec3 forward = (scene.cameraTarget - scene.cameraPos).normalized();
                    const Vec3 right = forward.cross({0.0F, 1.0F, 0.0F}).normalized();
                    const Vec3 up = right.cross(forward).normalized();
                    const float panScale = state.distance * 0.78F;
                    state.target3D -= right * (dxNorm * panScale);
                    state.target3D += up * (dyNorm * panScale);
                    state.target3D.x = std::clamp(state.target3D.x, -4.0F, 4.0F);
                    state.target3D.y = std::clamp(state.target3D.y, -4.0F, 4.0F);
                    state.target3D.z = std::clamp(state.target3D.z, -4.0F, 4.0F);
                }
            }
            break;
        }
        case kCmdSetParams: {
            const float a = readFloat(command, 0, state.paramA);
            const float b = readFloat(command, 4, state.paramB);
            const float c = readFloat(command, 8, state.paramC);
            if (std::fabs(a - state.paramA) > 1e-4F || std::fabs(b - state.paramB) > 1e-4F
                || std::fabs(c - state.paramC) > 1e-4F) {
                state.paramA = a;
                state.paramB = b;
                state.paramC = c;
                state.geometryDirty = true;
            }
            break;
        }
        case kCmdSetOptions: {
            state.surfaceStyle = readU32(command, 0, state.surfaceStyle) % 3U;
            const std::uint32_t flags = readU32(command, 4, 0x07U);
            const bool nextShowAxes = (flags & 2U) != 0U;
            if (nextShowAxes != state.showAxes) state.axesDirty = true;
            state.showGrid = (flags & 1U) != 0U;
            state.showAxes = nextShowAxes;
            state.autoRotate = (flags & 4U) != 0U;
            state.animateParam = (flags & 8U) != 0U;
            break;
        }
        case kCmdViewport: {
            const float prevAspect = state.aspect;
            state.aspect = std::clamp(readFloat(command, 0, 0.46F), 0.35F, 2.5F);
            if (std::fabs(state.aspect - prevAspect) > 0.05F && std::fabs(state.distance - defaultDistanceForAspect(prevAspect)) < 0.3F) {
                state.distance = defaultDistanceForAspect(state.aspect);
            }
            if (state.mode == PlotMode::Curve2D) state.geometryDirty = true;
            break;
        }
        case kCmdResetCamera: {
            if (state.mode == PlotMode::Curve2D) {
                const float portraitBoost = state.aspect < 0.75F ? (0.95F / std::max(state.aspect, 0.42F)) : 1.0F;
                state.targetCenter2D = {0.0F, 0.0F};
                state.targetHalfExtentY2D = std::clamp(4.2F * portraitBoost * 0.85F, 2.0F, 12.0F);
                state.smoothReset2D = true;
            } else {
                state.smoothReset3D = true;
            }
            break;
        }
        case kCmdTheme: {
            scene.bgColor = argbToVec4(readU32(command, 0));
            scene.surfaceColor = argbToVec4(readU32(command, 4));
            scene.primaryColor = argbToVec4(readU32(command, 8));
            scene.secondaryColor = argbToVec4(readU32(command, 12));
            scene.tertiaryColor = argbToVec4(readU32(command, 16));
            scene.gridColor = argbToVec4(readU32(command, 20));
            scene.axisColor = argbToVec4(readU32(command, 24));
            scene.isDarkTheme = readFloat(command, 28, 1.0F);
            state.axesDirty = true;
            break;
        }
        case kCmdCurveColors: {
            for (std::size_t i = 0; i < MathPlotScene::kMaxCurveColors; ++i) {
                scene.curveColors[i] = argbToVec4(readU32(command, i * 4U));
            }
            break;
        }
        default:
            break;
    }
}

void MathPlotGame::onPayload(
    EngineContext& context,
    std::uint32_t type,
    const std::uint8_t* data,
    std::size_t size
) {
    if (type != kPayloadSceneSpec || !data || size == 0U) return;
    auto& statePool = context.registry().pool<PlotWorldState>();
    if (statePool.empty()) return;
    const std::string_view spec(reinterpret_cast<const char*>(data), size);
    parseSceneSpec(statePool.front(), spec);
}

void MathPlotGame::onDetach(EngineContext& context) {
    context.registry().clear();
}

namespace {
const bool kRegistered = GameRegistry::registerGame("mathplot", [] {
    return std::make_unique<MathPlotGame>();
});
}  // namespace

}  // namespace onebox::mathplot
