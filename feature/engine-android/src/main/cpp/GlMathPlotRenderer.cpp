#include "GlMathPlotRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstddef>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr const char* kFullscreenVert = R"(#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0)
             : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

// ─── 2D 无限自适应抗锯齿网格 + 氛围光背景 ───────────────────────────────────

constexpr const char* kBg2dFrag = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform vec2 uResolution;
uniform vec2 uCenter;
uniform float uHalfExtentY;
uniform float uGridStep;
uniform float uShowGrid;
uniform float uShowAxes;
uniform float uIsDark;
uniform float uTransparentBg;
uniform vec4 uBgColor;
uniform vec4 uPrimaryColor;
uniform vec4 uTertiaryColor;
uniform vec4 uGridColor;
uniform vec4 uAxisColor;
out vec4 fragColor;

float gridLineMask(vec2 coord, float stepSize, float thicknessPx) {
    vec2 scaled = coord / stepSize;
    vec2 grid = abs(fract(scaled - 0.5) - 0.5) / max(fwidth(scaled), vec2(1e-5));
    float d = min(grid.x, grid.y);
    return 1.0 - smoothstep(thicknessPx - 0.6, thicknessPx + 0.6, d);
}

void main() {
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    vec2 ndc = vUv * 2.0 - 1.0;
    vec2 world = uCenter + vec2(ndc.x * uHalfExtentY * aspect, ndc.y * uHalfExtentY);

    if (uTransparentBg > 0.5) {
        // 透明画布：仅绘制自适应抗锯齿网格、坐标轴与原点光点（输出 Premultiplied Alpha）
        vec3 col = vec3(0.0);
        float alpha = 0.0;

        if (uShowGrid > 0.5) {
            float minorStep = max(uGridStep * 0.25, 1e-4);
            float majorMask = gridLineMask(world, max(uGridStep, 1e-4), 1.05);
            float minorMask = gridLineMask(world, minorStep, 0.85);
            float minorAlpha = uIsDark > 0.5 ? 0.12 : 0.09;
            float majorAlpha = uIsDark > 0.5 ? 0.28 : 0.22;
            float gridA = clamp(minorMask * minorAlpha + majorMask * majorAlpha, 0.0, 0.45);
            col = uGridColor.rgb * gridA;
            alpha = gridA;
        }

        if (uShowAxes > 0.5) {
            vec2 pxPerWorld = uResolution / vec2(2.0 * uHalfExtentY * aspect, 2.0 * uHalfExtentY);
            float distXAxis = abs(world.y) * pxPerWorld.y;
            float distYAxis = abs(world.x) * pxPerWorld.x;
            float axisMask = max(
                1.0 - smoothstep(0.75, 1.65, distXAxis),
                1.0 - smoothstep(0.75, 1.65, distYAxis)
            );
            float axisA = clamp(axisMask * (uIsDark > 0.5 ? 0.78 : 0.68), 0.0, 1.0);
            col = uAxisColor.rgb * axisA + col * (1.0 - axisA);
            alpha = axisA + alpha * (1.0 - axisA);

            float originPx = length(world * pxPerWorld);
            float originDot = (1.0 - smoothstep(2.8, 4.4, originPx)) * 0.90;
            col = uPrimaryColor.rgb * originDot + col * (1.0 - originDot);
            alpha = originDot + alpha * (1.0 - originDot);
        }

        fragColor = vec4(clamp(col, 0.0, 1.0), clamp(alpha, 0.0, 1.0));
        return;
    }

    // 非透明回退路径
    vec3 base = uBgColor.rgb;
    float centerGlow = exp(-dot(ndc * vec2(1.0, 0.85), ndc * vec2(1.0, 0.85)) * 1.45);
    float cornerGlow = exp(-dot(ndc - vec2(0.55, 0.65), ndc - vec2(0.55, 0.65)) * 1.6);
    float glowAmt = uIsDark > 0.5 ? 0.13 : 0.065;
    vec3 col = mix(base, uPrimaryColor.rgb, centerGlow * glowAmt);
    col = mix(col, uTertiaryColor.rgb, cornerGlow * glowAmt * 0.72);

    if (uShowGrid > 0.5) {
        float minorStep = max(uGridStep * 0.25, 1e-4);
        float majorMask = gridLineMask(world, max(uGridStep, 1e-4), 1.05);
        float minorMask = gridLineMask(world, minorStep, 0.85);
        float minorAlpha = uIsDark > 0.5 ? 0.10 : 0.085;
        float majorAlpha = uIsDark > 0.5 ? 0.24 : 0.20;
        col = mix(col, uGridColor.rgb, clamp(minorMask * minorAlpha + majorMask * majorAlpha, 0.0, 0.48));
    }

    if (uShowAxes > 0.5) {
        vec2 pxPerWorld = uResolution / vec2(2.0 * uHalfExtentY * aspect, 2.0 * uHalfExtentY);
        float distXAxis = abs(world.y) * pxPerWorld.y;
        float distYAxis = abs(world.x) * pxPerWorld.x;
        float axisMask = max(
            1.0 - smoothstep(0.75, 1.65, distXAxis),
            1.0 - smoothstep(0.75, 1.65, distYAxis)
        );
        float axisGlow = max(exp(-distXAxis * 0.18), exp(-distYAxis * 0.18)) * (uIsDark > 0.5 ? 0.14 : 0.05);
        col = mix(col, uAxisColor.rgb, clamp(axisMask * (uIsDark > 0.5 ? 0.78 : 0.68), 0.0, 1.0));
        col += uPrimaryColor.rgb * axisGlow;

        float originPx = length(world * pxPerWorld);
        float originDot = 1.0 - smoothstep(2.8, 4.4, originPx);
        col = mix(col, uPrimaryColor.rgb, originDot * 0.85);
    }

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
)";

// ─── 2D 屏幕等宽发光抗锯齿曲线带 ────────────────────────────────────────────

constexpr const char* kCurve2dVert = R"(#version 300 es
precision highp float;
layout(location=0) in vec2 aWorldPos;
layout(location=1) in vec2 aNormal;
layout(location=2) in float aSide;
layout(location=3) in float aProgress;
layout(location=4) in float aColorIndex;
uniform vec2 uResolution;
uniform vec2 uCenter;
uniform float uHalfExtentY;
uniform float uHalfWidthPx;
out float vSide;
out float vProgress;
out float vColorIndex;
void main() {
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    vec2 rel = aWorldPos - uCenter;
    vec2 ndc = vec2(rel.x / (uHalfExtentY * aspect), rel.y / uHalfExtentY);
    vec2 pxPerWorld = uResolution / vec2(2.0 * uHalfExtentY * aspect, 2.0 * uHalfExtentY);
    // 将世界法线映射到屏幕空间方向，确保缩放比例不同也能保持恒定像素宽度
    vec2 screenNormal = normalize(aNormal * pxPerWorld + vec2(1e-6, 0.0));
    vec2 ndcOffset = (screenNormal * aSide * uHalfWidthPx) * (2.0 / uResolution);
    gl_Position = vec4(ndc + ndcOffset, 0.0, 1.0);
    vSide = aSide;
    vProgress = aProgress;
    vColorIndex = aColorIndex;
}
)";

constexpr const char* kCurve2dFrag = R"(#version 300 es
precision highp float;
in float vSide;
in float vProgress;
in float vColorIndex;
uniform float uTime;
uniform float uIsDark;
uniform vec4 uCurveColors[4];
out vec4 fragColor;
void main() {
    int idx = clamp(int(vColorIndex + 0.5), 0, 3);
    vec3 baseCol = uCurveColors[idx].rgb;
    float d = abs(vSide);

    // 清晰高锐度核心 + 柔光晕
    float core = 1.0 - smoothstep(0.18, 0.38, d);
    float halo = exp(-d * d * 4.8) * (uIsDark > 0.5 ? 0.62 : 0.28);

    // 沿曲线缓慢奔跑的示波能量光斑
    float wavePhase = fract(vProgress - uTime * 0.16 + float(idx) * 0.27);
    float pulse = exp(-pow(min(wavePhase, 1.0 - wavePhase) * 14.0, 2.0));

    vec3 highlightTint = uIsDark > 0.5 ? vec3(1.0) : mix(baseCol, vec3(1.0), 0.45);
    vec3 col = baseCol * (1.0 + (uIsDark > 0.5 ? 0.35 : 0.05) + pulse * (uIsDark > 0.5 ? 0.75 : 0.32));
    col = mix(col, highlightTint, core * (0.28 + pulse * 0.42));

    float alpha = clamp(core + halo, 0.0, 1.0);
    if (alpha < 0.008) discard;
    fragColor = vec4(clamp(col, 0.0, 1.8), alpha);
}
)";

// ─── 3D 渐变氛围背景 ────────────────────────────────────────────────────────

constexpr const char* kBg3dFrag = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform float uIsDark;
uniform vec4 uBgColor;
uniform vec4 uSurfaceColor;
uniform vec4 uPrimaryColor;
uniform vec4 uTertiaryColor;
out vec4 fragColor;
void main() {
    vec2 p = vUv * 2.0 - 1.0;
    float vertical = clamp(vUv.y, 0.0, 1.0);
    vec3 base = mix(uBgColor.rgb, uSurfaceColor.rgb, smoothstep(0.0, 1.0, vertical));

    // 中央聚光 + 对角极光柔雾
    float radial = exp(-dot(p * vec2(0.85, 0.95), p * vec2(0.85, 0.95)) * 1.45);
    float accent = exp(-dot(p - vec2(-0.55, 0.60), p - vec2(-0.55, 0.60)) * 1.7);
    float strength = uIsDark > 0.5 ? 0.18 : 0.085;
    vec3 col = mix(base, uPrimaryColor.rgb, radial * strength);
    col = mix(col, uTertiaryColor.rgb, accent * strength * 0.75);
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
)";

// ─── 3D 全息空间参考底网 ────────────────────────────────────────────────────

constexpr const char* kGrid3dVert = R"(#version 300 es
precision highp float;
layout(location=0) in vec2 aUnitXZ;
uniform mat4 uViewProj;
uniform float uPlaneY;
uniform float uRadius;
out vec3 vWorldPos;
void main() {
    vec3 world = vec3(aUnitXZ.x * uRadius, uPlaneY, aUnitXZ.y * uRadius);
    vWorldPos = world;
    gl_Position = uViewProj * vec4(world, 1.0);
}
)";

constexpr const char* kGrid3dFrag = R"(#version 300 es
precision highp float;
in vec3 vWorldPos;
uniform float uRadius;
uniform float uIsDark;
uniform vec4 uGridColor;
uniform vec4 uPrimaryColor;
out vec4 fragColor;
void main() {
    vec2 xz = vWorldPos.xz;
    float dist = length(xz);
    float radialFade = 1.0 - smoothstep(uRadius * 0.42, uRadius * 0.98, dist);
    if (radialFade <= 0.004) discard;

    vec2 gridUv = abs(fract(xz - 0.5) - 0.5) / max(fwidth(xz), vec2(1e-4));
    float line = 1.0 - smoothstep(0.35, 1.35, min(gridUv.x, gridUv.y));

    vec2 subUv = abs(fract(xz * 2.0 - 0.5) - 0.5) / max(fwidth(xz * 2.0), vec2(1e-4));
    float subLine = 1.0 - smoothstep(0.35, 1.25, min(subUv.x, subUv.y));

    // 同心圆坐标环
    float ringDist = abs(fract(dist * 0.5 - 0.5) - 0.5) / max(fwidth(dist * 0.5), 1e-4);
    float ring = (1.0 - smoothstep(0.35, 1.45, ringDist)) * 0.55;

    float baseAlpha = (line * 0.46 + subLine * 0.14 + ring * 0.30) * radialFade;
    float scaleAlpha = uIsDark > 0.5 ? 0.65 : 0.46;
    vec3 col = mix(uGridColor.rgb, uPrimaryColor.rgb, clamp(ring + (1.0 - dist / uRadius) * 0.35, 0.0, 0.65));
    float alpha = clamp(baseAlpha * scaleAlpha, 0.0, 0.72);
    if (alpha < 0.005) discard;
    fragColor = vec4(col, alpha);
}
)";

// ─── 3D 曲面：极光实体 / 全息玻璃 / 精密线框 三态着色器 ───────────────────────

constexpr const char* kSurfaceVert = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec2 aUv;
layout(location=3) in float aScalar;
uniform mat4 uViewProj;
out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
out float vScalar;
void main() {
    vWorldPos = aPos;
    vNormal = aNormal;
    vUv = aUv;
    vScalar = aScalar;
    gl_Position = uViewProj * vec4(aPos, 1.0);
}
)";

constexpr const char* kSurfaceFrag = R"(#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
in float vScalar;
uniform vec3 uCameraPos;
uniform vec2 uGridDensity;
uniform float uTime;
uniform float uIsDark;
uniform int uStyle;
uniform vec4 uPrimaryColor;
uniform vec4 uSecondaryColor;
uniform vec4 uTertiaryColor;
out vec4 fragColor;

vec3 auroraPalette(float s) {
    float t = clamp(s, 0.0, 1.0);
    if (t < 0.5) {
        return mix(uSecondaryColor.rgb, uPrimaryColor.rgb, smoothstep(0.0, 0.5, t));
    }
    return mix(uPrimaryColor.rgb, uTertiaryColor.rgb, smoothstep(0.5, 1.0, t));
}

void main() {
    vec3 N = normalize(vNormal);
    if (!gl_FrontFacing) N = -N;
    vec3 V = normalize(uCameraPos - vWorldPos);

    // 程序化亚像素抗锯齿等参网格线
    vec2 uvScaled = vUv * uGridDensity;
    vec2 gridDeriv = max(fwidth(uvScaled), vec2(1e-4));
    vec2 gridDist = abs(fract(uvScaled - 0.5) - 0.5) / gridDeriv;
    float linePx = uStyle == 2 ? 1.15 : 0.78;
    float wireMask = 1.0 - smoothstep(linePx - 0.45, linePx + 0.55, min(gridDist.x, gridDist.y));

    // 主等参强调线（每 4 格一条）
    vec2 majorUv = uvScaled * 0.25;
    vec2 majorDist = abs(fract(majorUv - 0.5) - 0.5) / max(fwidth(majorUv), vec2(1e-4));
    float majorWire = 1.0 - smoothstep(0.65, 1.65, min(majorDist.x, majorDist.y));

    // 三点棚拍光照
    vec3 keyDir = normalize(vec3(0.55, 0.85, 0.45));
    vec3 fillDir = normalize(vec3(-0.72, 0.25, -0.55));
    vec3 rimDir = normalize(vec3(-0.20, 0.50, -0.85));

    float keyDiff = max(dot(N, keyDir), 0.0);
    float fillDiff = max(dot(N, fillDir), 0.0);
    float rimDiff = max(dot(N, rimDir), 0.0);

    vec3 halfKey = normalize(keyDir + V);
    float specSharp = pow(max(dot(N, halfKey), 0.0), 56.0);
    float specBroad = pow(max(dot(N, halfKey), 0.0), 14.0);
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.8);

    // 动态色带（轻微呼吸微移）
    float shimmer = 0.03 * sin(vScalar * 6.2831 - uTime * 1.4);
    vec3 baseAlbedo = auroraPalette(vScalar + shimmer);
    if (!gl_FrontFacing) {
        // 背面略微冷色调区分内外曲面（对莫比乌斯带、单叶双曲面极直观）
        baseAlbedo = mix(baseAlbedo, uSecondaryColor.rgb * 0.82, 0.28);
    }

    vec3 wireTint = uIsDark > 0.5
        ? mix(baseAlbedo, vec3(1.0), 0.58)
        : mix(baseAlbedo * 0.42, vec3(0.08, 0.12, 0.18), 0.45);

    if (uStyle == 2) {
        // 精密线框雕塑模式
        float combinedWire = clamp(wireMask * 0.86 + majorWire * 0.45, 0.0, 1.0);
        float fillAlpha = uIsDark > 0.5 ? 0.09 : 0.07;
        float alpha = clamp(max(combinedWire, fillAlpha + fresnel * 0.18), 0.0, 1.0);
        if (alpha < 0.02) discard;
        vec3 col = mix(baseAlbedo * 0.55, mix(baseAlbedo, wireTint, 0.45), combinedWire);
        col += vec3(1.0) * (specSharp * 0.35 + fresnel * (uIsDark > 0.5 ? 0.32 : 0.15));
        fragColor = vec4(clamp(col, 0.0, 1.6), alpha);
        return;
    }

    float hemi = N.y * 0.5 + 0.5;
    float ambStrength = uIsDark > 0.5 ? 0.34 : 0.56;
    vec3 ambient = mix(baseAlbedo * 0.45, baseAlbedo * 1.10, hemi) * ambStrength;
    vec3 diffuse = baseAlbedo * (keyDiff * 0.72 + fillDiff * 0.26 + rimDiff * 0.16);
    vec3 specular = vec3(1.0, 0.98, 0.96) * (specSharp * 0.58 + specBroad * 0.16);
    vec3 rimGlow = mix(uPrimaryColor.rgb, uTertiaryColor.rgb, 0.5) * fresnel * (uIsDark > 0.5 ? 0.72 : 0.34);

    vec3 lit = ambient + diffuse + specular + rimGlow;

    if (uStyle == 1) {
        // 半透明全息玻璃模式
        float holoWire = clamp(wireMask * 0.72 + majorWire * 0.40, 0.0, 1.0);
        vec3 col = mix(lit, wireTint * (uIsDark > 0.5 ? 1.25 : 0.95), holoWire * 0.72);
        float alpha = clamp(0.22 + fresnel * 0.52 + holoWire * 0.58 + specSharp * 0.25, 0.16, 0.94);
        fragColor = vec4(clamp(col, 0.0, 1.7), alpha);
        return;
    }

    // 默认 0：Aurora 极光实体 + 细腻等参微格
    float gridMix = clamp(wireMask * (uIsDark > 0.5 ? 0.24 : 0.20) + majorWire * 0.18, 0.0, 0.42);
    vec3 finalCol = mix(lit, wireTint, gridMix);
    fragColor = vec4(clamp(finalCol, 0.0, 1.65), 0.96);
}
)";

// ─── 3D 空间曲线立体光管（Tube）着色器 ──────────────────────────────────────

constexpr const char* kTubeVert = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in float aT;
layout(location=3) in float aColorIndex;
uniform mat4 uViewProj;
out vec3 vWorldPos;
out vec3 vNormal;
out float vT;
out float vColorIndex;
void main() {
    vWorldPos = aPos;
    vNormal = aNormal;
    vT = aT;
    vColorIndex = aColorIndex;
    gl_Position = uViewProj * vec4(aPos, 1.0);
}
)";

constexpr const char* kTubeFrag = R"(#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
in float vT;
in float vColorIndex;
uniform vec3 uCameraPos;
uniform float uTime;
uniform float uIsDark;
uniform vec4 uPrimaryColor;
uniform vec4 uSecondaryColor;
uniform vec4 uTertiaryColor;
uniform vec4 uCurveColors[4];
out vec4 fragColor;
void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCameraPos - vWorldPos);
    int idx = clamp(int(vColorIndex + 0.5), 0, 3);
    vec3 baseA = uCurveColors[idx].rgb;
    vec3 baseB = idx == 0 ? uTertiaryColor.rgb : uSecondaryColor.rgb;
    float gradWave = 0.5 - 0.5 * cos(vT * 6.2831853);
    vec3 albedo = mix(baseA, baseB, gradWave);

    vec3 keyDir = normalize(vec3(0.5, 0.9, 0.4));
    float diff = 0.42 + 0.65 * max(dot(N, keyDir), 0.0);
    vec3 H = normalize(keyDir + V);
    float spec = pow(max(dot(N, H), 0.0), 48.0) * 0.65;
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.5);

    // 沿曲线流光脉冲
    float phase = fract(vT - uTime * 0.22 + float(idx) * 0.35);
    float pulse = exp(-pow(min(phase, 1.0 - phase) * 16.0, 2.0));

    vec3 col = albedo * diff
        + vec3(1.0) * spec
        + albedo * fresnel * (uIsDark > 0.5 ? 0.85 : 0.35)
        + mix(albedo, vec3(1.0), 0.55) * pulse * (uIsDark > 0.5 ? 0.95 : 0.45);
    fragColor = vec4(clamp(col, 0.0, 1.8), 1.0);
}
)";

// ─── 3D 空间坐标轴与箭头线 ──────────────────────────────────────────────────

constexpr const char* kLine3dVert = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
layout(location=1) in vec4 aColor;
uniform mat4 uViewProj;
out vec4 vColor;
void main() {
    vColor = aColor;
    gl_Position = uViewProj * vec4(aPos, 1.0);
}
)";

constexpr const char* kLine3dFrag = R"(#version 300 es
precision highp float;
in vec4 vColor;
out vec4 fragColor;
void main() {
    fragColor = vColor;
}
)";

GLuint compileShader(GLenum type, const char* source) {
    const GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &source, nullptr);
    glCompileShader(shader);
    GLint compiled = GL_FALSE;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &compiled);
    if (compiled == GL_TRUE) return shader;
    std::array<char, 1024> log{};
    glGetShaderInfoLog(shader, static_cast<GLsizei>(log.size()), nullptr, log.data());
    __android_log_write(ANDROID_LOG_ERROR, "OneBoxMathPlot", log.data());
    glDeleteShader(shader);
    return 0;
}

GLuint createProgram(const char* vert, const char* frag) {
    const GLuint v = compileShader(GL_VERTEX_SHADER, vert);
    const GLuint f = compileShader(GL_FRAGMENT_SHADER, frag);
    if (v == 0 || f == 0) {
        if (v != 0) glDeleteShader(v);
        if (f != 0) glDeleteShader(f);
        return 0;
    }
    const GLuint prog = glCreateProgram();
    glAttachShader(prog, v);
    glAttachShader(prog, f);
    glLinkProgram(prog);
    glDeleteShader(v);
    glDeleteShader(f);
    GLint linked = GL_FALSE;
    glGetProgramiv(prog, GL_LINK_STATUS, &linked);
    if (linked == GL_TRUE) return prog;
    std::array<char, 1024> log{};
    glGetProgramInfoLog(prog, static_cast<GLsizei>(log.size()), nullptr, log.data());
    __android_log_write(ANDROID_LOG_ERROR, "OneBoxMathPlot", log.data());
    glDeleteProgram(prog);
    return 0;
}

}  // namespace

GlMathPlotRenderer::~GlMathPlotRenderer() {
    destroy();
}

bool GlMathPlotRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    bg2dProgram_ = createProgram(kFullscreenVert, kBg2dFrag);
    curve2dProgram_ = createProgram(kCurve2dVert, kCurve2dFrag);
    bg3dProgram_ = createProgram(kFullscreenVert, kBg3dFrag);
    grid3dProgram_ = createProgram(kGrid3dVert, kGrid3dFrag);
    surfaceProgram_ = createProgram(kSurfaceVert, kSurfaceFrag);
    tubeProgram_ = createProgram(kTubeVert, kTubeFrag);
    line3dProgram_ = createProgram(kLine3dVert, kLine3dFrag);

    if (bg2dProgram_ == 0 || curve2dProgram_ == 0 || bg3dProgram_ == 0 || grid3dProgram_ == 0
        || surfaceProgram_ == 0 || tubeProgram_ == 0 || line3dProgram_ == 0) {
        destroy();
        initialized_ = true;
        ready_ = false;
        return false;
    }

    glGenVertexArrays(1, &emptyVao_);

    // 3D 地面参考网格单位四边形 [-1, 1]^2
    constexpr std::array<float, 12> unitQuad{
        -1.0F, -1.0F,  1.0F, -1.0F,  1.0F,  1.0F,
        -1.0F, -1.0F,  1.0F,  1.0F, -1.0F,  1.0F,
    };
    glGenVertexArrays(1, &grid3dVao_);
    glBindVertexArray(grid3dVao_);
    glGenBuffers(1, &grid3dVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, grid3dVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(unitQuad), unitQuad.data(), GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);

    // 3D 曲面 VAO/VBO/IBO
    glGenVertexArrays(1, &surfaceVao_);
    glBindVertexArray(surfaceVao_);
    glGenBuffers(1, &surfaceVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, surfaceVbo_);
    glGenBuffers(1, &surfaceIbo_);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, surfaceIbo_);
    constexpr GLsizei surfStride = sizeof(MathSurfaceVertex);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, surfStride, reinterpret_cast<void*>(offsetof(MathSurfaceVertex, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, surfStride, reinterpret_cast<void*>(offsetof(MathSurfaceVertex, nx)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 2, GL_FLOAT, GL_FALSE, surfStride, reinterpret_cast<void*>(offsetof(MathSurfaceVertex, u)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 1, GL_FLOAT, GL_FALSE, surfStride, reinterpret_cast<void*>(offsetof(MathSurfaceVertex, scalar)));

    // 3D 曲线光管 VAO/VBO/IBO
    glGenVertexArrays(1, &tubeVao_);
    glBindVertexArray(tubeVao_);
    glGenBuffers(1, &tubeVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, tubeVbo_);
    glGenBuffers(1, &tubeIbo_);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, tubeIbo_);
    constexpr GLsizei tubeStride = sizeof(MathTubeVertex);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, tubeStride, reinterpret_cast<void*>(offsetof(MathTubeVertex, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, tubeStride, reinterpret_cast<void*>(offsetof(MathTubeVertex, nx)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 1, GL_FLOAT, GL_FALSE, tubeStride, reinterpret_cast<void*>(offsetof(MathTubeVertex, t)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 1, GL_FLOAT, GL_FALSE, tubeStride, reinterpret_cast<void*>(offsetof(MathTubeVertex, colorIndex)));

    // 2D 曲线带 VAO/VBO/IBO
    glGenVertexArrays(1, &curve2dVao_);
    glBindVertexArray(curve2dVao_);
    glGenBuffers(1, &curve2dVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, curve2dVbo_);
    glGenBuffers(1, &curve2dIbo_);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, curve2dIbo_);
    constexpr GLsizei c2dStride = sizeof(MathCurve2DVertex);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, c2dStride, reinterpret_cast<void*>(offsetof(MathCurve2DVertex, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, c2dStride, reinterpret_cast<void*>(offsetof(MathCurve2DVertex, nx)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 1, GL_FLOAT, GL_FALSE, c2dStride, reinterpret_cast<void*>(offsetof(MathCurve2DVertex, side)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 1, GL_FLOAT, GL_FALSE, c2dStride, reinterpret_cast<void*>(offsetof(MathCurve2DVertex, progress)));
    glEnableVertexAttribArray(4);
    glVertexAttribPointer(4, 1, GL_FLOAT, GL_FALSE, c2dStride, reinterpret_cast<void*>(offsetof(MathCurve2DVertex, colorIndex)));

    // 3D 辅助轴线 VAO/VBO
    glGenVertexArrays(1, &line3dVao_);
    glBindVertexArray(line3dVao_);
    glGenBuffers(1, &line3dVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, line3dVbo_);
    constexpr GLsizei l3dStride = sizeof(MathLine3DVertex);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, l3dStride, reinterpret_cast<void*>(offsetof(MathLine3DVertex, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 4, GL_FLOAT, GL_FALSE, l3dStride, reinterpret_cast<void*>(offsetof(MathLine3DVertex, r)));

    glBindVertexArray(0);
    ready_ = true;
    return true;
}

void GlMathPlotRenderer::uploadSurfaceMesh(const MathPlotScene& scene) {
    if (uploadedSurfaceRev_ == scene.surfaceRevision) return;
    uploadedSurfaceRev_ = scene.surfaceRevision;
    surfaceIndexCount_ = static_cast<GLsizei>(scene.surfaceIndices.size());
    if (scene.surfaceVertices.empty() || scene.surfaceIndices.empty()) {
        surfaceIndexCount_ = 0;
        return;
    }
    glBindVertexArray(surfaceVao_);
    glBindBuffer(GL_ARRAY_BUFFER, surfaceVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.surfaceVertices.size() * sizeof(MathSurfaceVertex)),
        scene.surfaceVertices.data(),
        GL_DYNAMIC_DRAW
    );
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, surfaceIbo_);
    glBufferData(
        GL_ELEMENT_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.surfaceIndices.size() * sizeof(std::uint32_t)),
        scene.surfaceIndices.data(),
        GL_DYNAMIC_DRAW
    );
}

void GlMathPlotRenderer::uploadTubeMesh(const MathPlotScene& scene) {
    if (uploadedTubeRev_ == scene.tubeRevision) return;
    uploadedTubeRev_ = scene.tubeRevision;
    tubeIndexCount_ = static_cast<GLsizei>(scene.tubeIndices.size());
    if (scene.tubeVertices.empty() || scene.tubeIndices.empty()) {
        tubeIndexCount_ = 0;
        return;
    }
    glBindVertexArray(tubeVao_);
    glBindBuffer(GL_ARRAY_BUFFER, tubeVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.tubeVertices.size() * sizeof(MathTubeVertex)),
        scene.tubeVertices.data(),
        GL_DYNAMIC_DRAW
    );
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, tubeIbo_);
    glBufferData(
        GL_ELEMENT_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.tubeIndices.size() * sizeof(std::uint32_t)),
        scene.tubeIndices.data(),
        GL_DYNAMIC_DRAW
    );
}

void GlMathPlotRenderer::uploadCurve2DMesh(const MathPlotScene& scene) {
    if (uploadedCurve2dRev_ == scene.curve2DRevision) return;
    uploadedCurve2dRev_ = scene.curve2DRevision;
    curve2dIndexCount_ = static_cast<GLsizei>(scene.curve2DIndices.size());
    if (scene.curve2DVertices.empty() || scene.curve2DIndices.empty()) {
        curve2dIndexCount_ = 0;
        return;
    }
    glBindVertexArray(curve2dVao_);
    glBindBuffer(GL_ARRAY_BUFFER, curve2dVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.curve2DVertices.size() * sizeof(MathCurve2DVertex)),
        scene.curve2DVertices.data(),
        GL_DYNAMIC_DRAW
    );
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, curve2dIbo_);
    glBufferData(
        GL_ELEMENT_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.curve2DIndices.size() * sizeof(std::uint32_t)),
        scene.curve2DIndices.data(),
        GL_DYNAMIC_DRAW
    );
}

void GlMathPlotRenderer::uploadLine3DMesh(const MathPlotScene& scene) {
    if (uploadedLine3dRev_ == scene.line3DRevision) return;
    uploadedLine3dRev_ = scene.line3DRevision;
    line3dVertexCount_ = static_cast<GLsizei>(scene.line3DVertices.size());
    if (scene.line3DVertices.empty()) {
        line3dVertexCount_ = 0;
        return;
    }
    glBindVertexArray(line3dVao_);
    glBindBuffer(GL_ARRAY_BUFFER, line3dVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.line3DVertices.size() * sizeof(MathLine3DVertex)),
        scene.line3DVertices.data(),
        GL_DYNAMIC_DRAW
    );
}

void GlMathPlotRenderer::draw(
    const MathPlotScene& scene,
    GLuint sceneFramebuffer,
    int width,
    int height
) {
    if (!ensureInitialized()) return;

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);

    std::array<float, 16> curveColorsFlat{};
    for (std::size_t i = 0; i < MathPlotScene::kMaxCurveColors; ++i) {
        for (std::size_t c = 0; c < 4; ++c) {
            curveColorsFlat[i * 4 + c] = scene.curveColors[i][c];
        }
    }

    if (!scene.is3D) {
        // ─── 2D 平面可视化模式 ────────────────────────────────────────────
        glDisable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE);
        glDisable(GL_BLEND);

        glUseProgram(bg2dProgram_);
        glUniform2f(glGetUniformLocation(bg2dProgram_, "uResolution"), static_cast<float>(width), static_cast<float>(height));
        glUniform2f(glGetUniformLocation(bg2dProgram_, "uCenter"), scene.center2D.x, scene.center2D.y);
        glUniform1f(glGetUniformLocation(bg2dProgram_, "uHalfExtentY"), std::max(scene.halfExtentY2D, 1e-3F));
        glUniform1f(glGetUniformLocation(bg2dProgram_, "uGridStep"), std::max(scene.gridStep2D, 1e-4F));
        glUniform1f(glGetUniformLocation(bg2dProgram_, "uShowGrid"), scene.showGrid ? 1.0F : 0.0F);
        glUniform1f(glGetUniformLocation(bg2dProgram_, "uShowAxes"), scene.showAxes ? 1.0F : 0.0F);
        glUniform1f(glGetUniformLocation(bg2dProgram_, "uIsDark"), scene.isDarkTheme);
        glUniform1f(glGetUniformLocation(bg2dProgram_, "uTransparentBg"), scene.transparentBackground ? 1.0F : 0.0F);
        glUniform4fv(glGetUniformLocation(bg2dProgram_, "uBgColor"), 1, scene.bgColor.data());
        glUniform4fv(glGetUniformLocation(bg2dProgram_, "uPrimaryColor"), 1, scene.primaryColor.data());
        glUniform4fv(glGetUniformLocation(bg2dProgram_, "uTertiaryColor"), 1, scene.tertiaryColor.data());
        glUniform4fv(glGetUniformLocation(bg2dProgram_, "uGridColor"), 1, scene.gridColor.data());
        glUniform4fv(glGetUniformLocation(bg2dProgram_, "uAxisColor"), 1, scene.axisColor.data());
        glBindVertexArray(emptyVao_);
        glDrawArrays(GL_TRIANGLES, 0, 3);

        uploadCurve2DMesh(scene);
        if (!scene.curve2DIndices.empty() && curve2dIndexCount_ > 0) {
            glEnable(GL_BLEND);
            glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            glUseProgram(curve2dProgram_);
            const float minDim = static_cast<float>(std::min(width, height));
            const float halfWidthPx = std::clamp(minDim * 0.0115F, 6.5F, 15.0F);
            glUniform2f(glGetUniformLocation(curve2dProgram_, "uResolution"), static_cast<float>(width), static_cast<float>(height));
            glUniform2f(glGetUniformLocation(curve2dProgram_, "uCenter"), scene.center2D.x, scene.center2D.y);
            glUniform1f(glGetUniformLocation(curve2dProgram_, "uHalfExtentY"), std::max(scene.halfExtentY2D, 1e-3F));
            glUniform1f(glGetUniformLocation(curve2dProgram_, "uHalfWidthPx"), halfWidthPx);
            glUniform1f(glGetUniformLocation(curve2dProgram_, "uTime"), scene.time);
            glUniform1f(glGetUniformLocation(curve2dProgram_, "uIsDark"), scene.isDarkTheme);
            glUniform4fv(glGetUniformLocation(curve2dProgram_, "uCurveColors"), 4, curveColorsFlat.data());
            glBindVertexArray(curve2dVao_);
            glDrawElements(GL_TRIANGLES, curve2dIndexCount_, GL_UNSIGNED_INT, nullptr);
        }

        glBindVertexArray(0);
        glEnable(GL_BLEND);
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        return;
    }

    // ─── 3D 空间曲线 / 空间曲面模式 ─────────────────────────────────────────

    // 1. 全屏主题氛围背景（透明背景模式下保留透明清屏，直接透出 App 动态壁纸与玻璃底色）
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    glDisable(GL_BLEND);
    if (!scene.transparentBackground) {
        glUseProgram(bg3dProgram_);
        glUniform1f(glGetUniformLocation(bg3dProgram_, "uIsDark"), scene.isDarkTheme);
        glUniform4fv(glGetUniformLocation(bg3dProgram_, "uBgColor"), 1, scene.bgColor.data());
        glUniform4fv(glGetUniformLocation(bg3dProgram_, "uSurfaceColor"), 1, scene.surfaceColor.data());
        glUniform4fv(glGetUniformLocation(bg3dProgram_, "uPrimaryColor"), 1, scene.primaryColor.data());
        glUniform4fv(glGetUniformLocation(bg3dProgram_, "uTertiaryColor"), 1, scene.tertiaryColor.data());
        glBindVertexArray(emptyVao_);
        glDrawArrays(GL_TRIANGLES, 0, 3);
    }

    // 2. 开启深度测试并计算相机矩阵
    glEnable(GL_DEPTH_TEST);
    glDepthFunc(GL_LEQUAL);
    glDepthMask(GL_TRUE);
    glClear(GL_DEPTH_BUFFER_BIT);

    const float aspect = static_cast<float>(width) / static_cast<float>(std::max(1, height));
    constexpr float kDegToRad = 3.14159265F / 180.0F;
    const Mat4 proj = Mat4::perspective(scene.fovDegrees * kDegToRad, aspect, 0.1F, 120.0F);
    const Mat4 view = Mat4::lookAt(scene.cameraPos, scene.cameraTarget, scene.cameraUp);
    const Mat4 viewProj = proj * view;

    // 3. 3D 空间参考底网（写入颜色但不遮挡后续前景）
    if (scene.showGrid) {
        glEnable(GL_BLEND);
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(GL_FALSE);
        glUseProgram(grid3dProgram_);
        glUniformMatrix4fv(glGetUniformLocation(grid3dProgram_, "uViewProj"), 1, GL_FALSE, viewProj.m.data());
        glUniform1f(glGetUniformLocation(grid3dProgram_, "uPlaneY"), scene.gridPlaneY);
        glUniform1f(glGetUniformLocation(grid3dProgram_, "uRadius"), scene.gridRadius);
        glUniform1f(glGetUniformLocation(grid3dProgram_, "uIsDark"), scene.isDarkTheme);
        glUniform4fv(glGetUniformLocation(grid3dProgram_, "uGridColor"), 1, scene.gridColor.data());
        glUniform4fv(glGetUniformLocation(grid3dProgram_, "uPrimaryColor"), 1, scene.primaryColor.data());
        glBindVertexArray(grid3dVao_);
        glDrawArrays(GL_TRIANGLES, 0, 6);
        glDepthMask(GL_TRUE);
    }

    // 4. 3D 空间坐标轴
    uploadLine3DMesh(scene);
    if (scene.showAxes && line3dVertexCount_ > 0) {
        glEnable(GL_BLEND);
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glUseProgram(line3dProgram_);
        glUniformMatrix4fv(glGetUniformLocation(line3dProgram_, "uViewProj"), 1, GL_FALSE, viewProj.m.data());
        glBindVertexArray(line3dVao_);
        glLineWidth(2.4F);
        glDrawArrays(GL_LINES, 0, line3dVertexCount_);
    }

    // 5. 3D 空间曲线立体光管（不透明，写深度）
    uploadTubeMesh(scene);
    if (!scene.tubeIndices.empty() && tubeIndexCount_ > 0) {
        glDisable(GL_BLEND);
        glDepthMask(GL_TRUE);
        glUseProgram(tubeProgram_);
        glUniformMatrix4fv(glGetUniformLocation(tubeProgram_, "uViewProj"), 1, GL_FALSE, viewProj.m.data());
        glUniform3f(glGetUniformLocation(tubeProgram_, "uCameraPos"), scene.cameraPos.x, scene.cameraPos.y, scene.cameraPos.z);
        glUniform1f(glGetUniformLocation(tubeProgram_, "uTime"), scene.time);
        glUniform1f(glGetUniformLocation(tubeProgram_, "uIsDark"), scene.isDarkTheme);
        glUniform4fv(glGetUniformLocation(tubeProgram_, "uPrimaryColor"), 1, scene.primaryColor.data());
        glUniform4fv(glGetUniformLocation(tubeProgram_, "uSecondaryColor"), 1, scene.secondaryColor.data());
        glUniform4fv(glGetUniformLocation(tubeProgram_, "uTertiaryColor"), 1, scene.tertiaryColor.data());
        glUniform4fv(glGetUniformLocation(tubeProgram_, "uCurveColors"), 4, curveColorsFlat.data());
        glBindVertexArray(tubeVao_);
        glDrawElements(GL_TRIANGLES, tubeIndexCount_, GL_UNSIGNED_INT, nullptr);
    }

    // 6. 3D 空间曲面（支持 Aurora 实体 / Hologram 全息半透明 / Wireframe 精密线框）
    uploadSurfaceMesh(scene);
    if (!scene.surfaceIndices.empty() && surfaceIndexCount_ > 0) {
        const bool translucentSurface = scene.surfaceStyle != 0U;
        glUseProgram(surfaceProgram_);
        glUniformMatrix4fv(glGetUniformLocation(surfaceProgram_, "uViewProj"), 1, GL_FALSE, viewProj.m.data());
        glUniform3f(glGetUniformLocation(surfaceProgram_, "uCameraPos"), scene.cameraPos.x, scene.cameraPos.y, scene.cameraPos.z);
        glUniform2f(glGetUniformLocation(surfaceProgram_, "uGridDensity"), scene.surfaceGridDensityU, scene.surfaceGridDensityV);
        glUniform1f(glGetUniformLocation(surfaceProgram_, "uTime"), scene.time);
        glUniform1f(glGetUniformLocation(surfaceProgram_, "uIsDark"), scene.isDarkTheme);
        glUniform1i(glGetUniformLocation(surfaceProgram_, "uStyle"), static_cast<GLint>(scene.surfaceStyle));
        glUniform4fv(glGetUniformLocation(surfaceProgram_, "uPrimaryColor"), 1, scene.primaryColor.data());
        glUniform4fv(glGetUniformLocation(surfaceProgram_, "uSecondaryColor"), 1, scene.secondaryColor.data());
        glUniform4fv(glGetUniformLocation(surfaceProgram_, "uTertiaryColor"), 1, scene.tertiaryColor.data());
        glBindVertexArray(surfaceVao_);

        if (translucentSurface) {
            glEnable(GL_BLEND);
            glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            glDepthMask(GL_FALSE);
            // 先画背面再画正面，避免半透明穿插伪影
            glEnable(GL_CULL_FACE);
            glCullFace(GL_FRONT);
            glDrawElements(GL_TRIANGLES, surfaceIndexCount_, GL_UNSIGNED_INT, nullptr);
            glCullFace(GL_BACK);
            glDrawElements(GL_TRIANGLES, surfaceIndexCount_, GL_UNSIGNED_INT, nullptr);
            glDisable(GL_CULL_FACE);
            glDepthMask(GL_TRUE);
        } else {
            glEnable(GL_BLEND);
            glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            glDisable(GL_CULL_FACE);
            glDepthMask(GL_TRUE);
            glDrawElements(GL_TRIANGLES, surfaceIndexCount_, GL_UNSIGNED_INT, nullptr);
        }
    }

    // 恢复 2D 默认状态
    glBindVertexArray(0);
    glDisable(GL_CULL_FACE);
    glDisable(GL_DEPTH_TEST);
    glDepthMask(GL_TRUE);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlMathPlotRenderer::destroy() {
    auto delProg = [](GLuint& p) { if (p != 0) { glDeleteProgram(p); p = 0; } };
    auto delBuf = [](GLuint& b) { if (b != 0) { glDeleteBuffers(1, &b); b = 0; } };
    auto delVao = [](GLuint& v) { if (v != 0) { glDeleteVertexArrays(1, &v); v = 0; } };

    delProg(bg2dProgram_);
    delProg(curve2dProgram_);
    delProg(bg3dProgram_);
    delProg(grid3dProgram_);
    delProg(surfaceProgram_);
    delProg(tubeProgram_);
    delProg(line3dProgram_);

    delBuf(grid3dVbo_);
    delBuf(surfaceVbo_);
    delBuf(surfaceIbo_);
    delBuf(tubeVbo_);
    delBuf(tubeIbo_);
    delBuf(curve2dVbo_);
    delBuf(curve2dIbo_);
    delBuf(line3dVbo_);

    delVao(emptyVao_);
    delVao(grid3dVao_);
    delVao(surfaceVao_);
    delVao(tubeVao_);
    delVao(curve2dVao_);
    delVao(line3dVao_);

    uploadedSurfaceRev_ = 0;
    uploadedTubeRev_ = 0;
    uploadedCurve2dRev_ = 0;
    uploadedLine3dRev_ = 0;
    surfaceIndexCount_ = tubeIndexCount_ = curve2dIndexCount_ = line3dVertexCount_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
