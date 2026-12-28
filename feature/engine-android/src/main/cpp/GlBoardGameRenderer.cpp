#include "GlBoardGameRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstddef>
#include <numeric>
#include <vector>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxBoardGame3D";
constexpr float kPi = 3.14159265358979323846F;
constexpr float kBoardThickness = 0.145F;
constexpr float kBoardCornerR = 0.068F;
constexpr GLenum kGlTextureMaxAnisotropyExt = 0x84FE;
constexpr GLenum kGlMaxTextureMaxAnisotropyExt = 0x84FF;

struct BoardSlabVertex {
    float sx, sz;        // corner sign (±1, ±1) or (0, 0) for center
    float ax, az;        // arc outward normal (cos a, sin a) or (0, 0) for center
    float localY;        // 0.0 (top) or -kBoardThickness (bottom)
    float nx, ny, nz;    // split face normal
    float faceType;      // 0.0 = top, 1.0 = side, 2.0 = bottom
};

struct PieceVertex {
    float x, y, z;       // unit radius 1.0, height 0..1
    float nx, ny, nz;    // split face normal
    float u, v;          // planar top/bottom UV 0..1
    float faceType;      // 0.0 = top, 1.0 = side, 2.0 = bottom
};

GLuint compileShader(GLenum type, const char* src) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &src, nullptr);
    glCompileShader(shader);
    GLint ok = 0;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &ok);
    if (!ok) {
        char log[1024]{};
        glGetShaderInfoLog(shader, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Shader compile error: %s", log);
        glDeleteShader(shader);
        return 0;
    }
    return shader;
}

GLuint linkProgram(const char* vertSrc, const char* fragSrc) {
    GLuint v = compileShader(GL_VERTEX_SHADER, vertSrc);
    GLuint f = compileShader(GL_FRAGMENT_SHADER, fragSrc);
    if (!v || !f) {
        if (v) glDeleteShader(v);
        if (f) glDeleteShader(f);
        return 0;
    }
    GLuint prog = glCreateProgram();
    glAttachShader(prog, v);
    glAttachShader(prog, f);
    glLinkProgram(prog);
    glDeleteShader(v);
    glDeleteShader(f);
    GLint ok = 0;
    glGetProgramiv(prog, GL_LINK_STATUS, &ok);
    if (!ok) {
        char log[1024]{};
        glGetProgramInfoLog(prog, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Program link error: %s", log);
        glDeleteProgram(prog);
        return 0;
    }
    return prog;
}

// ─── 1. 悬浮彩色透光焦散与柔和托底（3D/2.5D 显示，2D 自动隐藏，严禁脏灰黑圈） ────

constexpr const char* kBoardCausticVert = R"(#version 300 es
precision highp float;
layout(location = 0) in vec2 aQuad; // -1..+1
uniform mat4 uViewProj;
uniform vec2 uHalfSize;
uniform float uDepthFactor;
uniform float uTiltRad;

out vec2 vLocalXZ;
out vec2 vUv;

void main() {
    float d = clamp(uDepthFactor, 0.0, 1.0);
    vec2 pad = uHalfSize + vec2(0.16);
    vec2 localXZ = aQuad * pad;
    float floorY = (-0.145 - 0.036) * mix(0.10, 1.0, d);
    vec3 world = vec3(
        localXZ.x + (0.024 + uTiltRad * 0.014) * d,
        floorY,
        localXZ.y + (0.010 + uTiltRad * 0.016) * d
    );
    vLocalXZ = localXZ;
    vUv = localXZ / (2.0 * uHalfSize) + 0.5;
    gl_Position = uViewProj * vec4(world, 1.0);
}
)";

constexpr const char* kBoardCausticFrag = R"(#version 300 es
precision highp float;
in vec2 vLocalXZ;
in vec2 vUv;
out vec4 fragColor;

uniform vec2 uHalfSize;
uniform float uCornerR;
uniform float uDepthFactor;
uniform float uIsDark;
uniform float uIsGlass;
uniform int uGameKind;
uniform vec4 uThemePrimary;
uniform vec4 uSurfacePrimary;
uniform vec4 uSurfaceSecondary;

float roundedBoxSdf(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    float d = clamp(uDepthFactor, 0.0, 1.0);
    if (d < 0.04) discard;

    float sdf = roundedBoxSdf(vLocalXZ, uHalfSize, uCornerR);
    if (sdf > 0.15) discard;

    if (uIsGlass > 0.5) {
        // 严格沿用当前主题色，叠加柔和彩色透光焦散与外缘晶亮折射环（零脏灰黑圈）
        vec3 causticCol = mix(uThemePrimary.rgb, mix(uSurfacePrimary.rgb, uSurfaceSecondary.rgb, clamp(vUv.x * 0.4 + vUv.y * 0.6, 0.0, 1.0)), 0.35);
        if (uGameKind == 1) {
            vec2 guv = clamp((vUv - 0.018) / (1.0 - 0.036), 0.0, 1.0);
            vec2 cell = floor(guv * 8.0);
            float parity = mod(cell.x + cell.y, 2.0);
            vec3 chessTint = mix(mix(uThemePrimary.rgb, vec3(1.0), 0.45), uThemePrimary.rgb, parity);
            causticCol = mix(causticCol, chessTint, 0.48);
        }
        float luma = dot(causticCol, vec3(0.299, 0.587, 0.114));
        causticCol = clamp(mix(vec3(luma), causticCol, 1.24), 0.0, 1.0);

        float insideMask = 1.0 - smoothstep(-0.08, 0.11, sdf);
        float rimCaustic = exp(-pow((sdf - 0.008) / 0.048, 2.0)) * (1.0 - smoothstep(0.08, 0.145, sdf));
        float outerCushion = (1.0 - smoothstep(0.0, 0.14, sdf)) * smoothstep(-0.20, 0.02, sdf);

        vec3 cushionTint = uIsDark > 0.5
            ? mix(vec3(0.01, 0.015, 0.03), causticCol * 0.34, 0.42)
            : mix(causticCol * 0.62, mix(uThemePrimary.rgb * 0.50, vec3(0.24, 0.29, 0.38), 0.40), 0.36);

        vec3 glowTint = uIsDark > 0.5
            ? mix(causticCol, vec3(1.0), 0.18)
            : mix(causticCol, vec3(1.0), 0.14);

        float cushionA = outerCushion * (uIsDark > 0.5 ? 0.22 : 0.125) * d;
        float causticA = (insideMask * 0.12 + rimCaustic * 0.14) * (uIsDark > 0.5 ? 1.18 : 1.02) * d;

        float outAlpha = clamp(cushionA + causticA * (1.0 - cushionA), 0.0, 0.34);
        if (outAlpha < 0.003) discard;

        vec3 premul = cushionTint * cushionA + glowTint * causticA * (1.0 - cushionA);
        premul = min(clamp(premul, 0.0, 1.0), vec3(outAlpha));
        fragColor = vec4(premul, outAlpha);
    } else {
        // 实体木/石/宣纸棋盘：极柔和桌台托底投影（无焦散发光，2D 自动隐藏）
        float soft = 1.0 - smoothstep(-0.04, 0.14, sdf);
        float tight = 1.0 - smoothstep(-0.02, 0.055, sdf);
        float outAlpha = clamp((soft * 0.18 + tight * 0.12) * d, 0.0, 0.30);
        if (outAlpha < 0.003) discard;
        vec3 shadowCol = vec3(0.06, 0.05, 0.04);
        fragColor = vec4(shadowCol * outAlpha, outAlpha);
    }
}
)";

// ─── 2. 单层闭合 90° 直壁棋盘着色器（分法线 + 双 Pass 透射 + 解析 V 型凹槽） ────────

constexpr const char* kBoardVert = R"(#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec2 aCornerSign;
layout(location = 1) in vec2 aArcNormal;
layout(location = 2) in float aLocalY;
layout(location = 3) in vec3 aNormal;
layout(location = 4) in float aFaceType; // 0=top, 1=side, 2=bottom

uniform mat4 uViewProj;
uniform vec2 uHalfSize;
uniform float uCornerR;
uniform float uDepthFactor;

out vec2 vUv;
out vec3 vWorldPos;
out vec3 vWorldNormal;
out float vUnscaledY;
out float vFaceType;

void main() {
    float depth = clamp(uDepthFactor, 0.0, 1.0);
    float yScale = mix(0.02, 1.0, depth);
    vec2 inner = max(uHalfSize - vec2(uCornerR), vec2(0.01));
    vec2 xz = aCornerSign * inner + aArcNormal * uCornerR;
    vec3 world = vec3(xz.x, aLocalY * yScale, xz.y);

    vUv = xz / (2.0 * uHalfSize) + 0.5;
    vWorldPos = world;
    vWorldNormal = normalize(aNormal);
    vUnscaledY = aLocalY;
    vFaceType = aFaceType;
    gl_Position = uViewProj * vec4(world, 1.0);
}
)";

constexpr const char* kBoardFrag = R"(#version 300 es
precision highp float;
precision highp int;
in vec2 vUv;
in vec3 vWorldPos;
in vec3 vWorldNormal;
in float vUnscaledY;
in float vFaceType;

out vec4 fragColor;

uniform int uGameKind;       // 0=Xiangqi, 1=Chess, 2=Weiqi, 3=Gomoku
uniform int uCols;
uniform int uRows;
uniform float uFlipped;
uniform float uTime;
uniform float uIsDark;
uniform float uWoodStrength;
uniform float uIsGlass;
uniform float uDepthFactor;
uniform float uTiltRad;
uniform int uPassMode;       // 0=front surface, 1=back interior crystal pass
uniform vec2 uHalfSize;
uniform float uCornerR;
uniform vec3 uCamPos;

uniform vec4 uSurfacePrimary;
uniform vec4 uSurfaceSecondary;
uniform vec4 uFrameOuter;
uniform vec4 uFrameInnerBevel;
uniform vec4 uGridLine;
uniform vec4 uLastMoveAccent;
uniform vec4 uSelectionAccent;
uniform vec4 uCheckAccent;
uniform vec4 uThemePrimary;
uniform vec4 uThemeSurface;
uniform vec4 uThemeOnSurface;

uniform vec4 uRipples[4];    // xy = uv, z = age, w = isAlert
uniform vec4 uWinLine;       // xy = start uv, zw = end uv
uniform float uWinActive;

uniform sampler2D uAtlas;
uniform int uHasAtlas;
uniform vec2 uAtlasGrid;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbmWood(vec2 p) {
    float n = 0.0;
    n += 0.55 * vnoise(vec2(p.x * 2.2, p.y * 22.0));
    n += 0.28 * vnoise(vec2(p.x * 5.0 + 3.1, p.y * 48.0));
    n += 0.17 * sin(p.y * 34.0 + vnoise(p * 6.0) * 5.2) * 0.5 + 0.085;
    return n;
}

float segDist(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a, ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-6), 0.0, 1.0);
    return length(pa - ba * h);
}

float roundedBoxSdf(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

// 中国象棋炮位/兵卒位十字星花距离（局部坐标系）
float xiangqiStarMark(vec2 guv, float fx, float fy, float lw) {
    vec2 p = (guv - vec2(fx / 8.0, fy / 9.0)) * vec2(8.0, 9.0);
    float gap = 0.095;
    float len = 0.185;
    float d = 10.0;
    if (fx > 0.5) {
        vec2 q = vec2(-p.x, abs(p.y));
        d = min(d, segDist(q, vec2(gap, gap), vec2(gap + len, gap)));
        d = min(d, segDist(q, vec2(gap, gap), vec2(gap, gap + len)));
    }
    if (fx < 7.5) {
        vec2 q = vec2(p.x, abs(p.y));
        d = min(d, segDist(q, vec2(gap, gap), vec2(gap + len, gap)));
        d = min(d, segDist(q, vec2(gap, gap), vec2(gap, gap + len)));
    }
    return 1.0 - smoothstep(lw * 4.0, lw * 9.5, d);
}

vec3 saturateColor(vec3 col, float amount) {
    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), col, amount), 0.0, 1.0);
}

// 玻璃态纯色主体基底（严格沿用当前主题色 + 轻微饱和度补偿，绝不采样文字/线条，供正反双 Pass 共用）
void evaluateGlassBoardBase(vec2 uv, out vec3 bodyCol, out vec3 jewelCol, out float baseAlpha) {
    float depth = clamp(uDepthFactor, 0.0, 1.0);
    float grad = clamp(uv.x * 0.36 + uv.y * 0.64, 0.0, 1.0);

    if (uGameKind == 1) {
        float pad = 0.018;
        vec2 guv = (uv - pad) / (1.0 - pad * 2.0);
        vec3 rimBase = mix(uSurfacePrimary.rgb, uThemePrimary.rgb, uIsDark > 0.5 ? 0.30 : 0.24);
        if (guv.x >= 0.0 && guv.x <= 1.0 && guv.y >= 0.0 && guv.y <= 1.0) {
            vec2 cell = floor(guv * 8.0);
            float parity = mod(cell.x + cell.y, 2.0);
            vec3 lightSq = mix(
                mix(uThemeSurface.rgb, vec3(1.0), uIsDark > 0.5 ? 0.18 : 0.32),
                uThemePrimary.rgb,
                uIsDark > 0.5 ? 0.14 : 0.10
            );
            vec3 darkSq = mix(uSurfaceSecondary.rgb, uThemePrimary.rgb, uIsDark > 0.5 ? 0.44 : 0.36);
            bodyCol = mix(lightSq, darkSq, parity);
            baseAlpha = mix(mix(0.36, 0.32, depth), mix(0.47, 0.42, depth), parity);
        } else {
            bodyCol = rimBase;
            baseAlpha = mix(0.42, 0.38, depth);
        }
    } else {
        vec3 baseMix = mix(uSurfacePrimary.rgb, uSurfaceSecondary.rgb, grad);
        // 严格沿用主题色相并轻轻向主题色收敛，避免浅色背景下发灰发白
        vec3 themed = mix(baseMix, uThemePrimary.rgb, uIsDark > 0.5 ? 0.22 : 0.20);
        bodyCol = themed;
        baseAlpha = mix(0.43, 0.36, depth);
    }

    // 轻微饱和度补偿：正面保持清爽通透，侧壁/折射内壁呈清透宝石感
    bodyCol = saturateColor(bodyCol, uIsDark > 0.5 ? 1.14 : 1.18);
    jewelCol = saturateColor(mix(bodyCol, uThemePrimary.rgb, 0.24), 1.26);
}

void main() {
    float depth = clamp(uDepthFactor, 0.0, 1.0);
    bool isSide = (vFaceType > 0.5 && vFaceType < 1.5);
    bool isBottom = (vFaceType >= 1.5);

    vec3 N = normalize(vWorldNormal);
    if (uPassMode == 1) {
        N = -N;
    }
    vec3 V = normalize(uCamPos - vWorldPos);
    float boardSdf = roundedBoxSdf(vWorldPos.xz, uHalfSize, uCornerR);

    // ─── Pass 1：晶体玻璃内部背面透射（GL_FRONT 剔除，绝不采样文字/格线防止重影） ─
    if (uPassMode == 1) {
        if (uIsGlass < 0.5 || depth < 0.04) discard;
        vec3 bodyCol;
        vec3 jewelCol;
        float unusedA;
        evaluateGlassBoardBase(vUv, bodyCol, jewelCol, unusedA);

        float ndotvIn = max(dot(N, V), 0.0);
        float tirRim = pow(1.0 - ndotvIn, 1.8);
        if (isSide) {
            float vNormIn = clamp((vUnscaledY + 0.145) / 0.145, 0.0, 1.0);
            float botEdge = exp(-pow(vNormIn / 0.065, 2.0));
            vec3 innerWallCol = mix(jewelCol * 0.88, mix(jewelCol, vec3(1.0), 0.56), tirRim * 0.34 + botEdge * 0.44);
            float outAlpha = mix(0.24, 0.46, clamp(tirRim * 0.65 + botEdge * 0.40, 0.0, 1.0));
            fragColor = vec4(clamp(innerWallCol, 0.0, 1.0) * outAlpha, outAlpha);
            return;
        } else {
            // 透光平底板 + 一道锐利 90° 底缘轮廓
            float bottomEdge = exp(-pow(max(-boardSdf, 0.0) / 0.016, 2.0));
            vec3 baseTint = mix(bodyCol, mix(jewelCol, vec3(1.0), 0.52), bottomEdge * 0.56);
            float outAlpha = mix(0.08, 0.34, bottomEdge) * (uIsDark > 0.5 ? 1.15 : 1.0);
            fragColor = vec4(clamp(baseTint, 0.0, 1.0) * outAlpha, outAlpha);
            return;
        }
    }

    // ─── Pass 2：正面可见表面（GL_BACK 剔除） ─────────────────────────────────
    vec3 keyDir = normalize(vec3(-0.34, 1.15, 0.44));
    vec3 rimDir = normalize(vec3(0.60, 0.70, -0.56));
    vec3 Hkey = normalize(keyDir + V);
    vec3 Hrim = normalize(rimDir + V);

    if (uIsGlass > 0.5) {
        vec3 bodyCol;
        vec3 jewelCol;
        float baseGlassAlpha;
        evaluateGlassBoardBase(vUv, bodyCol, jewelCol, baseGlassAlpha);

        if (isSide || isBottom) {
            // 单层笔直 90° 晶体侧壁（y: 0.0 -> -0.145），顶缘与底缘极细锐利白色高光线
            float vNorm = clamp((vUnscaledY + 0.145) / 0.145, 0.0, 1.0);
            float topEdge = exp(-pow((1.0 - vNorm) / 0.060, 2.0));
            float botEdge = exp(-pow(vNorm / 0.070, 2.0));
            vec3 albedo = jewelCol * mix(0.80, 1.00, smoothstep(0.0, 0.92, vNorm));
            albedo = mix(albedo, mix(jewelCol, vec3(1.0), 0.68), botEdge * (uIsDark > 0.5 ? 0.44 : 0.58));
            albedo = mix(albedo, vec3(1.0), topEdge * (uIsDark > 0.5 ? 0.46 : 0.68));

            float ndotv = max(dot(N, V), 0.0);
            float keyDiff = max(dot(N, keyDir), 0.0);
            float rimDiff = max(dot(N, rimDir), 0.0);
            float lightFactor = mix(0.64, 1.06, keyDiff * 0.76 + rimDiff * 0.24);
            float specBroad = pow(max(dot(N, Hkey), 0.0), 46.0) * 0.42;
            float specClear = pow(max(dot(N, Hkey), 0.0), 210.0) * 1.05;
            float specRim = pow(max(dot(N, Hrim), 0.0), 82.0) * 0.50;
            float fresnel = pow(1.0 - ndotv, 2.5);
            float totalSpec = (specBroad * 0.55 + specClear * 0.85 + specRim * 0.45) * 0.82;
            float totalFresnel = fresnel * 0.50;

            vec3 rimTint = mix(vec3(1.0), mix(uThemePrimary.rgb, albedo, 0.5), 0.28);
            vec3 color = albedo * lightFactor + vec3(1.0) * totalSpec + rimTint * totalFresnel;

            float outAlpha = mix(0.50, 0.64, 1.0 - vNorm * 0.22) + (topEdge + botEdge) * 0.14;
            float reflLift = clamp((totalSpec * 0.66 + totalFresnel * 0.56) * depth, 0.0, 0.40);
            outAlpha = clamp(outAlpha + reflLift * (1.0 - outAlpha), 0.0, 0.96);

            vec3 clamped = clamp(color, 0.0, 1.0);
            fragColor = vec4(clamped * outAlpha, outAlpha);
            return;
        }

        // ─── 玻璃纯平顶面：90° 顶缘锐利高光 + 解析 V 型凹槽 + 双带斜向天光 + 0.95+ 清晰格线/文字 ─
        vec3 albedo = bodyCol;
        float outAlpha = baseGlassAlpha;
        float inkMask = 0.0;
        float grooveHighlight = 0.0;

        // 1. 90° 顶缘极细锐利白色高光线（2D 轻盈保留轮廓，2.5D/3D 满锐度）
        float outerEdge = exp(-pow(max(-boardSdf, 0.0) / 0.0085, 2.0));
        grooveHighlight = max(grooveHighlight, outerEdge * (uIsDark > 0.5 ? 0.58 : 0.80) * mix(0.55, 1.0, depth));

        // 2. 分界线解析式 V 型凹槽法线扰动 + 高对比清晰格线/河界字
        if (uGameKind == 1) {
            // 国际象棋 8×8：棋格接缝解析式 V 型凹槽 + 外框内嵌接缝
            float pad = 0.018;
            vec2 guv = (vUv - pad) / (1.0 - pad * 2.0);
            float px = max(fwidth(guv.x), 0.0012);
            if (guv.x >= -0.01 && guv.x <= 1.01 && guv.y >= -0.01 && guv.y <= 1.01) {
                vec2 cellPos = guv * 8.0;
                vec2 toSeam = cellPos - round(cellPos); // -0.5..+0.5
                float gw = max(px * 8.0 * 2.2, 0.022);
                if (depth > 0.04) {
                    if (abs(toSeam.x) < gw) {
                        float vMask = 1.0 - smoothstep(gw * 0.65, gw, abs(toSeam.x));
                        float sSign = smoothstep(-gw * 0.15, gw * 0.15, toSeam.x) * 2.0 - 1.0;
                        N = normalize(N + vec3(sSign * vMask * 0.44 * depth, 0.0, 0.0));
                        float edgeCrisp = exp(-pow((abs(toSeam.x) - gw * 0.75) / max(gw * 0.24, 0.004), 2.0));
                        grooveHighlight = max(grooveHighlight, edgeCrisp * 0.34 * depth);
                    }
                    if (abs(toSeam.y) < gw) {
                        float vMask = 1.0 - smoothstep(gw * 0.65, gw, abs(toSeam.y));
                        float sSign = smoothstep(-gw * 0.15, gw * 0.15, toSeam.y) * 2.0 - 1.0;
                        N = normalize(N + vec3(0.0, 0.0, sSign * vMask * 0.44 * depth));
                        float edgeCrisp = exp(-pow((abs(toSeam.y) - gw * 0.75) / max(gw * 0.24, 0.004), 2.0));
                        grooveHighlight = max(grooveHighlight, edgeCrisp * 0.34 * depth);
                    }
                }
                // 棋格内嵌外框极细高光线
                float borderDist = abs(max(abs(guv.x - 0.5) - 0.5, abs(guv.y - 0.5) - 0.5));
                float chessBorder = 1.0 - smoothstep(px * 0.5, px * 1.4, borderDist);
                float borderGlint = exp(-pow(borderDist / max(px * 2.4, 0.0045), 2.0));
                grooveHighlight = max(grooveHighlight, borderGlint * 0.46 * mix(0.45, 1.0, depth));
                albedo = mix(albedo, uGridLine.rgb, chessBorder * 0.35);
                inkMask = max(inkMask, chessBorder * 0.40);
            }
        } else if (uGameKind == 0) {
            // 中国象棋 9×10：解析式 V 型凹槽刻线 + 宋刻双框 + 九宫 + 星花 + 楚河汉界
            float padX = 0.064;
            float padY = 0.058;
            vec2 guv = (vUv - vec2(padX, padY)) / vec2(1.0 - padX * 2.0, 1.0 - padY * 2.0);
            float px = max(fwidth(guv.x), 0.0012);
            float py = max(fwidth(guv.y), 0.0012);
            float lw = max(px, py) * 1.25;

            float ox = 0.011;
            float oy = 0.010;
            float outerDist = abs(max(abs(guv.x - 0.5) - (0.5 + ox), abs(guv.y - 0.5) - (0.5 + oy)));
            float outerLine = 1.0 - smoothstep(lw * 0.85, lw * 2.1, outerDist);

            float inGrid = step(-lw, guv.x) * step(guv.x, 1.0 + lw) * step(-lw, guv.y) * step(guv.y, 1.0 + lw);
            float gx = guv.x * 8.0;
            float gy = guv.y * 9.0;
            float signedH = (gy - round(gy)) / 9.0;
            float signedV = (gx - round(gx)) / 8.0;
            float inRiver = step(4.02, gy) * step(gy, 4.98) * step(0.1, gx) * step(gx, 7.9);
            float lineH = (1.0 - smoothstep(lw * 0.48, lw * 1.20, abs(signedH))) * inGrid;
            float lineV = (1.0 - smoothstep(lw * 0.48, lw * 1.20, abs(signedV))) * inGrid * (1.0 - inRiver);

            // 解析式 V 型凹槽法线扰动（沿纵横线及外双框边缘）
            if (depth > 0.04 && inGrid > 0.5) {
                float gw = lw * 2.8;
                if (abs(signedH) < gw) {
                    float vMask = 1.0 - smoothstep(gw * 0.65, gw, abs(signedH));
                    float sSign = smoothstep(-lw * 0.3, lw * 0.3, signedH) * 2.0 - 1.0;
                    N = normalize(N + vec3(0.0, 0.0, sSign * vMask * 0.36 * depth));
                    grooveHighlight = max(grooveHighlight, exp(-pow((abs(signedH) - gw * 0.72) / max(lw * 0.6, 0.0012), 2.0)) * 0.24 * depth);
                }
                if (abs(signedV) < gw && inRiver < 0.5) {
                    float vMask = 1.0 - smoothstep(gw * 0.65, gw, abs(signedV));
                    float sSign = smoothstep(-lw * 0.3, lw * 0.3, signedV) * 2.0 - 1.0;
                    N = normalize(N + vec3(sSign * vMask * 0.36 * depth, 0.0, 0.0));
                    grooveHighlight = max(grooveHighlight, exp(-pow((abs(signedV) - gw * 0.72) / max(lw * 0.6, 0.0012), 2.0)) * 0.24 * depth);
                }
            }
            grooveHighlight = max(grooveHighlight, exp(-pow(outerDist / max(lw * 2.4, 0.003), 2.0)) * 0.38 * depth);

            float p1 = segDist(guv, vec2(3.0/8.0, 0.0), vec2(5.0/8.0, 2.0/9.0));
            float p2 = segDist(guv, vec2(5.0/8.0, 0.0), vec2(3.0/8.0, 2.0/9.0));
            float p3 = segDist(guv, vec2(3.0/8.0, 7.0/9.0), vec2(5.0/8.0, 1.0));
            float p4 = segDist(guv, vec2(5.0/8.0, 7.0/9.0), vec2(3.0/8.0, 1.0));
            float palace = 1.0 - smoothstep(lw * 0.48, lw * 1.20, min(min(p1, p2), min(p3, p4)));

            // 炮位与兵卒位十字星花
            float starMarks = 0.0;
            if (inGrid > 0.5) {
                starMarks = max(starMarks, xiangqiStarMark(guv, 1.0, 2.0, lw));
                starMarks = max(starMarks, xiangqiStarMark(guv, 7.0, 2.0, lw));
                starMarks = max(starMarks, xiangqiStarMark(guv, 1.0, 7.0, lw));
                starMarks = max(starMarks, xiangqiStarMark(guv, 7.0, 7.0, lw));
                for (int si = 0; si < 5; ++si) {
                    float fx = float(si * 2);
                    starMarks = max(starMarks, xiangqiStarMark(guv, fx, 3.0, lw));
                    starMarks = max(starMarks, xiangqiStarMark(guv, fx, 6.0, lw));
                }
            }

            float gridStroke = clamp(max(max(lineH, lineV), max(max(outerLine, palace), starMarks)), 0.0, 1.0);
            albedo = mix(albedo, uGridLine.rgb, gridStroke * clamp(uGridLine.a * 1.25, 0.72, 0.96));
            inkMask = max(inkMask, gridStroke * 0.90);

            if (uHasAtlas > 0 && gy > 4.06 && gy < 4.94 && gx > 0.8 && gx < 7.2) {
                float isRight = step(4.0, gx);
                float localU = isRight > 0.5 ? (gx - 5.15) / 1.70 : (gx - 1.15) / 1.70;
                float localV = (gy - 4.08) / 0.84;
                if (localU >= 0.0 && localU <= 1.0 && localV >= 0.0 && localV <= 1.0) {
                    float cellIdx = (isRight > 0.5) ? (uFlipped > 0.5 ? 14.0 : 15.0) : (uFlipped > 0.5 ? 15.0 : 14.0);
                    float ac = mod(cellIdx, uAtlasGrid.x);
                    float ar = floor(cellIdx / uAtlasGrid.x);
                    vec2 auv = (vec2(ac, ar) + vec2(localU, localV)) / uAtlasGrid;
                    float riverInk = texture(uAtlas, auv).a;
                    albedo = mix(albedo, uGridLine.rgb, riverInk * 0.86);
                    inkMask = max(inkMask, riverInk * 0.96);
                }
            }
        } else {
            // 围棋 / 五子棋 N×N 交点盘：解析 V 型刻线 + 星位
            float pad = 0.048;
            vec2 guv = (vUv - pad) / (1.0 - pad * 2.0);
            float n = float(uCols - 1);
            float px = max(fwidth(guv.x), 0.0012);
            float lw = px * 1.18;
            float inGrid = step(-lw, guv.x) * step(guv.x, 1.0 + lw) * step(-lw, guv.y) * step(guv.y, 1.0 + lw);
            vec2 gpos = guv * n;
            float signedX = (gpos.x - round(gpos.x)) / n;
            float signedY = (gpos.y - round(gpos.y)) / n;
            float onEdge = step(abs(guv.x - 0.5), 0.502) * (1.0 - step(abs(guv.x - 0.5), 0.495))
                         + step(abs(guv.y - 0.5), 0.502) * (1.0 - step(abs(guv.y - 0.5), 0.495));
            float w = lw * (onEdge > 0.5 ? 1.50 : 1.0);
            float lineMask = max(
                1.0 - smoothstep(w * 0.45, w * 1.18, abs(signedX)),
                1.0 - smoothstep(w * 0.45, w * 1.18, abs(signedY))
            ) * inGrid;

            // 解析式 V 型凹槽法线扰动（路数越大越精致克制，19 路清爽不杂乱）
            if (depth > 0.04 && inGrid > 0.5) {
                float gw = lw * 2.5;
                float grooveAmp = (uCols >= 19) ? 0.24 : 0.34;
                if (abs(signedX) < gw) {
                    float vMask = 1.0 - smoothstep(gw * 0.65, gw, abs(signedX));
                    float sSign = smoothstep(-lw * 0.3, lw * 0.3, signedX) * 2.0 - 1.0;
                    N = normalize(N + vec3(sSign * vMask * grooveAmp * depth, 0.0, 0.0));
                    grooveHighlight = max(grooveHighlight, exp(-pow((abs(signedX) - gw * 0.72) / max(lw * 0.6, 0.001), 2.0)) * 0.20 * depth);
                }
                if (abs(signedY) < gw) {
                    float vMask = 1.0 - smoothstep(gw * 0.65, gw, abs(signedY));
                    float sSign = smoothstep(-lw * 0.3, lw * 0.3, signedY) * 2.0 - 1.0;
                    N = normalize(N + vec3(0.0, 0.0, sSign * vMask * grooveAmp * depth));
                    grooveHighlight = max(grooveHighlight, exp(-pow((abs(signedY) - gw * 0.72) / max(lw * 0.6, 0.001), 2.0)) * 0.20 * depth);
                }
            }

            float edge = (uCols == 9) ? 2.0 : 3.0;
            float mid = floor(float(uCols) * 0.5);
            float far = float(uCols - 1) - edge;
            float starMask = 0.0;
            float starR = 0.100 / n;
            for (int sy = 0; sy < 3; ++sy) {
                float ry = (sy == 0) ? edge : (sy == 1 ? mid : far);
                for (int sx = 0; sx < 3; ++sx) {
                    if (uCols != 19 && ((sx == 1) != (sy == 1))) continue;
                    float rx = (sx == 0) ? edge : (sx == 1 ? mid : far);
                    float dStar = length(guv - vec2(rx, ry) / n);
                    starMask = max(starMask, 1.0 - smoothstep(starR - px, starR + px, dStar));
                }
            }
            float gridStroke = clamp(max(lineMask, starMask), 0.0, 1.0);
            albedo = mix(albedo, uGridLine.rgb, gridStroke * clamp(uGridLine.a * 1.25, 0.72, 0.96));
            inkMask = max(inkMask, gridStroke * 0.92);
        }

        // 文字/线条保持高不透明度（0.95+）且不受镜面高光冲刷
        outAlpha = mix(baseGlassAlpha, 0.95, inkMask);
        float roughness = mix(0.08, 0.38, inkMask);

        float ndotv = max(dot(N, V), 0.0);
        float keyDiff = max(dot(N, keyDir), 0.0);
        float rimDiff = max(dot(N, rimDir), 0.0);
        float broadShininess = mix(48.0, 14.0, roughness);
        float clearcoatShininess = mix(220.0, 56.0, roughness);
        float specBroad = pow(max(dot(N, Hkey), 0.0), broadShininess) * mix(0.42, 0.06, roughness);
        float specClear = pow(max(dot(N, Hkey), 0.0), clearcoatShininess) * mix(1.05, 0.14, roughness);
        float specRim = pow(max(dot(N, Hrim), 0.0), 82.0) * mix(0.48, 0.08, roughness);
        float fresnel = pow(1.0 - ndotv, 2.6);

        // 顶面双带斜向天光反光（随视角/倾角轻移，避开文字与线条）
        float diagShift = uTiltRad * 0.34;
        float diag = dot(vWorldPos.xz, normalize(vec2(-0.55, 0.83))) + diagShift;
        float broadBand = exp(-pow((diag - 0.24) / 0.44, 2.0)) * (uIsDark > 0.5 ? 0.13 : 0.19);
        float crispGlint = exp(-pow((diag + 0.38) / 0.09, 2.0)) * (uIsDark > 0.5 ? 0.12 : 0.18);
        float glassSheen = (broadBand + crispGlint) * (1.0 - inkMask * 0.90);

        float lightFactor = mix(0.90, 1.05, keyDiff * 0.76 + rimDiff * 0.24);
        float specScale = mix(0.52, 0.06, inkMask);
        float fresnelScale = mix(0.24, 0.04, inkMask);
        float totalSpec = (specBroad * 0.55 + specClear * 0.85 + specRim * 0.45) * specScale;
        float totalFresnel = fresnel * fresnelScale;
        vec3 rimTint = mix(vec3(1.0), mix(uThemePrimary.rgb, albedo, 0.5), 0.28);

        vec3 lit3D = albedo * lightFactor
            + vec3(1.0) * (totalSpec + glassSheen + grooveHighlight * 0.56)
            + rimTint * totalFresnel;

        // 2D 下同样保留清透双带天光与 90° 顶缘细高光，3D 下拉满立体受光
        vec3 lit2D = albedo
            + vec3(1.0) * (glassSheen * 0.72 + grooveHighlight * 0.52);
        vec3 color = mix(lit2D, lit3D, depth);

        float reflLift = clamp(
            (totalSpec * 0.65 + totalFresnel * 0.55 + glassSheen * 0.46 + grooveHighlight * 0.30) * mix(0.55, 1.0, depth),
            0.0,
            0.42
        );
        outAlpha = clamp(outAlpha + reflLift * (1.0 - outAlpha), 0.0, 0.98);

        // 五子连珠金丝光脉
        if (uWinActive > 0.5) {
            float dWin = segDist(vUv, uWinLine.xy, uWinLine.zw);
            float beam = clamp(exp(-pow(dWin / 0.011, 2.0)) * 0.88 + exp(-pow(dWin / 0.028, 2.0)) * 0.36, 0.0, 1.0);
            color = mix(color, uLastMoveAccent.rgb * 1.20, beam);
            outAlpha = max(outAlpha, beam * 0.92);
        }

        // 触盘声波涟漪 / 将军警示波
        for (int i = 0; i < 4; ++i) {
            vec4 rip = uRipples[i];
            if (rip.z < 0.0 || rip.z > 0.95) continue;
            float t = rip.z / 0.95;
            float radius = 0.025 + t * 0.22;
            float dist = abs(length((vUv - rip.xy) * vec2(uHalfSize.x / uHalfSize.y, 1.0)) - radius);
            float ring = exp(-pow(dist / (0.008 + t * 0.012), 2.0));
            float fade = (1.0 - t) * (1.0 - t) * smoothstep(0.0, 0.05, t);
            vec3 ripCol = rip.w > 0.5 ? uCheckAccent.rgb : uLastMoveAccent.rgb;
            float ripAmt = clamp(ring * fade * 0.75, 0.0, 0.85);
            color = mix(color, ripCol * 1.15, ripAmt);
            outAlpha = max(outAlpha, ripAmt * 0.88);
        }

        vec3 clamped = clamp(color, 0.0, 1.0);
        fragColor = vec4(clamped * outAlpha, outAlpha);
        return;
    }

    // ─── 非玻璃实体材质（匠造木韵 / 跟随主题 / 玄石 / 素宣） ─────────────────────
    if (isSide || isBottom) {
        float diff = 0.50 + 0.46 * max(dot(N, keyDir), 0.0);
        float heightShade = clamp((vUnscaledY + 0.145) / 0.145, 0.0, 1.0);
        vec3 col = uFrameOuter.rgb * diff * (0.70 + 0.30 * heightShade);
        fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
        return;
    }

    float grain = fbmWood(vUv * vec2(1.0, uGameKind == 1 ? 1.4 : 1.0));
    vec3 baseCol = mix(uSurfacePrimary.rgb, uSurfaceSecondary.rgb, clamp(vUv.x * 0.35 + vUv.y * 0.65, 0.0, 1.0));
    baseCol = mix(baseCol, baseCol * (0.86 + 0.26 * grain), uWoodStrength);

    float frameW = 0.032;
    float aa = max(fwidth(boardSdf), 0.002);
    float frameMask = smoothstep(-frameW - aa, -frameW + aa, boardSdf);
    float bevelBand = exp(-pow((boardSdf + frameW) / 0.010, 2.0));
    vec3 col = mix(baseCol, uFrameOuter.rgb * (0.90 + 0.18 * grain), frameMask * 0.92);
    col = mix(col, uFrameInnerBevel.rgb, bevelBand * 0.52);

    if (uGameKind == 1) {
        float pad = 0.018;
        vec2 guv = (vUv - pad) / (1.0 - pad * 2.0);
        if (guv.x >= 0.0 && guv.x <= 1.0 && guv.y >= 0.0 && guv.y <= 1.0) {
            vec2 cell = floor(guv * 8.0);
            float parity = mod(cell.x + cell.y, 2.0);
            float sqGrain = fbmWood(guv * vec2(2.4, 2.4) + cell * 0.37);
            vec3 lightSq = uSurfacePrimary.rgb * (0.94 + 0.12 * sqGrain * uWoodStrength);
            vec3 darkSq = uSurfaceSecondary.rgb * (0.92 + 0.16 * sqGrain * uWoodStrength);
            col = mix(lightSq, darkSq, parity);
            vec2 f = fract(guv * 8.0);
            float seam = min(min(f.x, 1.0 - f.x), min(f.y, 1.0 - f.y));
            float seamShade = 1.0 - smoothstep(0.0, max(fwidth(guv.x) * 8.0 * 1.4, 0.018), seam);
            col *= (1.0 - seamShade * 0.08);
        }
    }

    vec3 Nwood = normalize(vec3((grain - 0.5) * 0.04 * uWoodStrength, 1.0, (grain - 0.5) * 0.03 * uWoodStrength));
    float diff = 0.86 + 0.16 * max(dot(Nwood, keyDir), 0.0);
    float spec = pow(max(dot(Nwood, Hkey), 0.0), 42.0) * (0.09 + 0.07 * uWoodStrength) * mix(0.25, 1.0, depth);
    float vig = 1.0 - 0.05 * dot((vUv - 0.5) * 1.4, (vUv - 0.5) * 1.4);
    col = col * diff * vig + vec3(1.0, 0.99, 0.97) * spec;

    if (uGameKind == 0) {
        float padX = 0.064;
        float padY = 0.058;
        vec2 guv = (vUv - vec2(padX, padY)) / vec2(1.0 - padX * 2.0, 1.0 - padY * 2.0);
        float px = max(fwidth(guv.x), 0.0012);
        float py = max(fwidth(guv.y), 0.0012);
        float lw = max(px, py) * 1.25;
        float outerDist = abs(max(abs(guv.x - 0.5) - 0.518, abs(guv.y - 0.5) - 0.516));
        float outerLine = 1.0 - smoothstep(lw * 0.9, lw * 2.2, outerDist);
        float inGrid = step(-lw, guv.x) * step(guv.x, 1.0 + lw) * step(-lw, guv.y) * step(guv.y, 1.0 + lw);
        float gx = guv.x * 8.0;
        float gy = guv.y * 9.0;
        float distH = abs(gy - round(gy)) / 9.0;
        float distV = abs(gx - round(gx)) / 8.0;
        float inRiver = step(4.02, gy) * step(gy, 4.98) * step(0.1, gx) * step(gx, 7.9);
        float lineH = (1.0 - smoothstep(lw * 0.45, lw * 1.15, distH)) * inGrid;
        float lineV = (1.0 - smoothstep(lw * 0.45, lw * 1.15, distV)) * inGrid * (1.0 - inRiver);
        float p1 = segDist(guv, vec2(3.0/8.0, 0.0), vec2(5.0/8.0, 2.0/9.0));
        float p2 = segDist(guv, vec2(5.0/8.0, 0.0), vec2(3.0/8.0, 2.0/9.0));
        float p3 = segDist(guv, vec2(3.0/8.0, 7.0/9.0), vec2(5.0/8.0, 1.0));
        float p4 = segDist(guv, vec2(5.0/8.0, 7.0/9.0), vec2(3.0/8.0, 1.0));
        float palace = 1.0 - smoothstep(lw * 0.45, lw * 1.15, min(min(p1, p2), min(p3, p4)));
        float starMarks = 0.0;
        if (inGrid > 0.5) {
            starMarks = max(starMarks, xiangqiStarMark(guv, 1.0, 2.0, lw));
            starMarks = max(starMarks, xiangqiStarMark(guv, 7.0, 2.0, lw));
            starMarks = max(starMarks, xiangqiStarMark(guv, 1.0, 7.0, lw));
            starMarks = max(starMarks, xiangqiStarMark(guv, 7.0, 7.0, lw));
            for (int si = 0; si < 5; ++si) {
                float fx = float(si * 2);
                starMarks = max(starMarks, xiangqiStarMark(guv, fx, 3.0, lw));
                starMarks = max(starMarks, xiangqiStarMark(guv, fx, 6.0, lw));
            }
        }
        float ink = clamp(max(max(lineH, lineV), max(max(outerLine, palace), starMarks)), 0.0, 1.0);
        col = mix(col, uGridLine.rgb, ink * uGridLine.a);
        if (uHasAtlas > 0 && gy > 4.06 && gy < 4.94 && gx > 0.8 && gx < 7.2) {
            float isRight = step(4.0, gx);
            float localU = isRight > 0.5 ? (gx - 5.15) / 1.70 : (gx - 1.15) / 1.70;
            float localV = (gy - 4.08) / 0.84;
            if (localU >= 0.0 && localU <= 1.0 && localV >= 0.0 && localV <= 1.0) {
                float cellIdx = (isRight > 0.5) ? (uFlipped > 0.5 ? 14.0 : 15.0) : (uFlipped > 0.5 ? 15.0 : 14.0);
                float ac = mod(cellIdx, uAtlasGrid.x);
                float ar = floor(cellIdx / uAtlasGrid.x);
                vec2 auv = (vec2(ac, ar) + vec2(localU, localV)) / uAtlasGrid;
                float riverInk = texture(uAtlas, auv).a;
                col = mix(col, uGridLine.rgb, riverInk * 0.72 * uGridLine.a);
            }
        }
    } else if (uGameKind >= 2) {
        float pad = 0.048;
        vec2 guv = (vUv - pad) / (1.0 - pad * 2.0);
        float n = float(uCols - 1);
        float px = max(fwidth(guv.x), 0.0012);
        float lw = px * 1.15;
        float inGrid = step(-lw, guv.x) * step(guv.x, 1.0 + lw) * step(-lw, guv.y) * step(guv.y, 1.0 + lw);
        vec2 gpos = guv * n;
        float dx = abs(gpos.x - round(gpos.x)) / n;
        float dy = abs(gpos.y - round(gpos.y)) / n;
        float onEdge = step(abs(guv.x - 0.5), 0.502) * (1.0 - step(abs(guv.x - 0.5), 0.495))
                     + step(abs(guv.y - 0.5), 0.502) * (1.0 - step(abs(guv.y - 0.5), 0.495));
        float w = lw * (onEdge > 0.5 ? 1.45 : 1.0);
        float lineMask = max(
            1.0 - smoothstep(w * 0.45, w * 1.15, dx),
            1.0 - smoothstep(w * 0.45, w * 1.15, dy)
        ) * inGrid;
        float edge = (uCols == 9) ? 2.0 : 3.0;
        float mid = floor(float(uCols) * 0.5);
        float far = float(uCols - 1) - edge;
        float starMask = 0.0;
        float starR = 0.095 / n;
        for (int sy = 0; sy < 3; ++sy) {
            float ry = (sy == 0) ? edge : (sy == 1 ? mid : far);
            for (int sx = 0; sx < 3; ++sx) {
                if (uCols != 19 && ((sx == 1) != (sy == 1))) continue;
                float rx = (sx == 0) ? edge : (sx == 1 ? mid : far);
                float d = length(guv - vec2(rx, ry) / n);
                starMask = max(starMask, 1.0 - smoothstep(starR - px, starR + px, d));
            }
        }
        col = mix(col, uGridLine.rgb, clamp(max(lineMask, starMask), 0.0, 1.0) * uGridLine.a);
    }

    if (uWinActive > 0.5) {
        float dWin = segDist(vUv, uWinLine.xy, uWinLine.zw);
        float beam = clamp(exp(-pow(dWin / 0.011, 2.0)) * 0.85 + exp(-pow(dWin / 0.028, 2.0)) * 0.35, 0.0, 1.0);
        col = mix(col, uLastMoveAccent.rgb * 1.20, beam);
    }
    for (int i = 0; i < 4; ++i) {
        vec4 rip = uRipples[i];
        if (rip.z < 0.0 || rip.z > 0.95) continue;
        float t = rip.z / 0.95;
        float radius = 0.025 + t * 0.22;
        float dist = abs(length((vUv - rip.xy) * vec2(uHalfSize.x / uHalfSize.y, 1.0)) - radius);
        float ring = exp(-pow(dist / (0.008 + t * 0.012), 2.0));
        float fade = (1.0 - t) * (1.0 - t) * smoothstep(0.0, 0.05, t);
        vec3 ripCol = rip.w > 0.5 ? uCheckAccent.rgb : uLastMoveAccent.rgb;
        col = mix(col, ripCol * 1.15, clamp(ring * fade * 0.72, 0.0, 0.85));
    }

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
)";

// ─── 3. Instanced 棋子悬浮焦散 / 接触投影（玻璃态彩色焦散，2D 自动隐藏） ────────────

constexpr const char* kShadowVert = R"(#version 300 es
precision highp float;
layout(location = 0) in vec2 aCorner;
layout(location = 1) in vec4 iPosLiftRadius; // x=u, y=v, z=lift, w=radius
layout(location = 2) in vec4 iMeta;          // x=side, y=glyph, z=alpha, w=selected

uniform mat4 uViewProj;
uniform vec2 uHalfSize;
uniform float uDepthFactor;

out vec2 vLocal;
out float vSide;
out float vAlpha;
out float vLift;

void main() {
    float d = clamp(uDepthFactor, 0.0, 1.0);
    float lift = iPosLiftRadius.z * d;
    float r = iPosLiftRadius.w * (1.22 + lift * 1.35);
    float cx = (iPosLiftRadius.x * 2.0 - 1.0) * uHalfSize.x + (0.014 + lift * 0.22) * d;
    float cz = (iPosLiftRadius.y * 2.0 - 1.0) * uHalfSize.y + (0.020 + lift * 0.26) * d;
    vec3 world = vec3(cx + aCorner.x * r * 2.0, 0.0022, cz + aCorner.y * r * 2.0);
    vLocal = aCorner * 2.0;
    vSide = iMeta.x;
    vAlpha = iMeta.z;
    vLift = lift;
    gl_Position = uViewProj * vec4(world, 1.0);
}
)";

constexpr const char* kShadowFrag = R"(#version 300 es
precision highp float;
in vec2 vLocal;
in float vSide;
in float vAlpha;
in float vLift;
out vec4 fragColor;

uniform float uDepthFactor;
uniform float uIsDark;
uniform float uIsGlass;
uniform int uGameKind;
uniform vec4 uThemePrimary;
uniform vec4 uRedInk;

void main() {
    float d = clamp(uDepthFactor, 0.0, 1.0);
    if (d < 0.04) discard;

    float d2 = dot(vLocal, vLocal);
    if (d2 > 1.0) discard;
    float r = sqrt(d2);

    if (uIsGlass > 0.5) {
        // 玻璃棋子专属彩色透光焦散 + 极轻柔和托底（零脏灰黑圈）
        vec3 pieceTint = uThemePrimary.rgb;
        if (uGameKind == 0) {
            pieceTint = (vSide < 0.5)
                ? mix(uRedInk.rgb, uThemePrimary.rgb, 0.30)
                : mix(uThemePrimary.rgb, vec3(0.32, 0.42, 0.58), 0.42);
        } else if (uGameKind == 1) {
            pieceTint = (vSide < 0.5)
                ? mix(vec3(0.88, 0.93, 1.0), uThemePrimary.rgb, 0.38)
                : mix(uThemePrimary.rgb, vec3(0.24, 0.30, 0.44), 0.48);
        } else {
            pieceTint = (vSide < 0.5)
                ? mix(uThemePrimary.rgb, vec3(0.18, 0.30, 0.36), 0.45)
                : mix(vec3(0.90, 0.95, 1.0), uThemePrimary.rgb, 0.35);
        }

        float bodyGlow = (1.0 - smoothstep(0.10, 0.96, r)) * 0.14;
        float rimRing = exp(-pow((r - 0.78) / 0.14, 2.0)) * 0.16;
        float cushion = (1.0 - smoothstep(0.35, 1.0, r)) * (uIsDark > 0.5 ? 0.22 : 0.13);
        float fade = clamp(1.0 - vLift * 1.1, 0.42, 1.0) * d * vAlpha;

        vec3 cushionCol = uIsDark > 0.5
            ? mix(vec3(0.01, 0.015, 0.03), pieceTint * 0.36, 0.45)
            : mix(pieceTint * 0.62, uThemePrimary.rgb * 0.46, 0.38);
        vec3 glowCol = mix(pieceTint, vec3(1.0), uIsDark > 0.5 ? 0.22 : 0.18);

        float cA = cushion * fade;
        float gA = (bodyGlow + rimRing) * fade * (uIsDark > 0.5 ? 1.15 : 1.0);
        float outAlpha = clamp(cA + gA * (1.0 - cA), 0.0, 0.34);
        if (outAlpha < 0.003) discard;

        vec3 premul = cushionCol * cA + glowCol * gA * (1.0 - cA);
        premul = min(clamp(premul, 0.0, 1.0), vec3(outAlpha));
        fragColor = vec4(premul, outAlpha);
    } else {
        float tight = exp(-d2 * 6.5) * 0.34;
        float soft = exp(-d2 * 2.4) * 0.22;
        float fade = (1.0 - smoothstep(0.65, 1.0, d2)) * clamp(1.0 - vLift * 1.2, 0.38, 1.0) * d;
        float a = (tight + soft) * fade * vAlpha;
        if (a < 0.004) discard;
        vec3 col = vec3(0.05, 0.04, 0.03);
        fragColor = vec4(col * a, a);
    }
}
)";

// ─── 4. Instanced 单层闭合 90° 直壁晶体棋子着色器（分法线 + 双 Pass 透射） ──────────

constexpr const char* kPieceVert = R"(#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec3 aPos;      // unit radius 1.0, height 0..1
layout(location = 1) in vec3 aNormal;   // split normal: (0,1,0) top, (cos,0,sin) side, (0,-1,0) bottom
layout(location = 2) in vec2 aTopUv;    // 0..1 planar UV
layout(location = 3) in float aFaceType;// 0=top, 1=side, 2=bottom

layout(location = 4) in vec4 iPosLiftRadius; // x=u, y=v, z=lift, w=worldRadius
layout(location = 5) in vec4 iMeta;          // x=side(0/1), y=glyphIndex, z=alpha, w=selected

uniform mat4 uViewProj;
uniform vec2 uHalfSize;
uniform float uDepthFactor;
uniform int uGameKind;

out vec3 vNormal;
out vec3 vWorldPos;
out vec2 vTopUv;
out float vSide;
out float vGlyph;
out float vAlpha;
out float vSelected;
out float vHeightFrac;
out float vFaceType;

void main() {
    float depth = clamp(uDepthFactor, 0.0, 1.0);
    float r = iPosLiftRadius.w * (1.0 + iMeta.w * 0.06);
    float baseH = (uGameKind == 2 || uGameKind == 3)
        ? (r * 0.46)
        : (uGameKind == 0 ? (r * 0.42) : (r * 0.48));
    float hScale = baseH * mix(0.06, 1.0, depth);
    float lift = iPosLiftRadius.z * mix(0.15, 1.0, depth);
    vec3 local = vec3(aPos.x * r, aPos.y * hScale, aPos.z * r);
    float cx = (iPosLiftRadius.x * 2.0 - 1.0) * uHalfSize.x;
    float cz = (iPosLiftRadius.y * 2.0 - 1.0) * uHalfSize.y;
    vec3 world = vec3(cx, lift + 0.003, cz) + local;

    vNormal = normalize(aNormal);
    vWorldPos = world;
    vTopUv = aTopUv;
    vSide = iMeta.x;
    vGlyph = iMeta.y;
    vAlpha = iMeta.z;
    vSelected = iMeta.w;
    vHeightFrac = aPos.y;
    vFaceType = aFaceType;
    gl_Position = uViewProj * vec4(world, 1.0);
}
)";

constexpr const char* kPieceFrag = R"(#version 300 es
precision highp float;
precision highp int;
in vec3 vNormal;
in vec3 vWorldPos;
in vec2 vTopUv;
in float vSide;
in float vGlyph;
in float vAlpha;
in float vSelected;
in float vHeightFrac;
in float vFaceType;

out vec4 fragColor;

uniform int uGameKind;
uniform float uDepthFactor;
uniform float uTiltRad;
uniform int uPassMode;       // 0=front surface, 1=back interior crystal pass
uniform float uIsDark;
uniform float uIsGlass;
uniform vec3 uCamPos;
uniform vec4 uPieceLight;
uniform vec4 uPieceLightEdge;
uniform vec4 uPieceDark;
uniform vec4 uPieceDarkEdge;
uniform vec4 uRedInk;
uniform vec4 uBlackInk;
uniform vec4 uSelectionAccent;
uniform vec4 uThemePrimary;
uniform vec4 uThemeSurface;
uniform vec4 uThemeOnSurface;
uniform sampler2D uAtlas;
uniform int uHasAtlas;
uniform vec2 uAtlasGrid;

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 34.12);
    return fract(p.x * p.y);
}

vec3 saturateColor(vec3 col, float amount) {
    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), col, amount), 0.0, 1.0);
}

// 玻璃态棋子纯色主体配方（不含文字/图案，供背面透射 Pass 与正面 Pass 共用）
void evaluateGlassPieceBody(out vec3 bodyCol, out vec3 jewelCol, out float topAlpha, out float sideAlpha) {
    float depth = clamp(uDepthFactor, 0.0, 1.0);
    if (uGameKind == 0) {
        // 中国象棋：主题琉璃底色轻染朱红/玄青，保持通透质感的同时柔和衬托楷书字形
        bool isRed = vSide < 0.5;
        vec3 baseGlass = mix(
            mix(vec3(0.96, 0.97, 1.00), uThemePrimary.rgb, 0.18),
            mix(uThemeSurface.rgb, uThemePrimary.rgb, 0.28),
            uIsDark
        );
        vec3 sideTint = isRed
            ? mix(uRedInk.rgb, vec3(0.96, 0.34, 0.30), uIsDark * 0.5)
            : mix(uThemePrimary.rgb, vec3(0.16, 0.24, 0.34), 0.52);
        bodyCol = mix(baseGlass, sideTint, isRed ? 0.16 : (uIsDark > 0.5 ? 0.26 : 0.15));
        jewelCol = saturateColor(mix(bodyCol, sideTint, 0.38), 1.26);
        topAlpha = mix(0.52, 0.47, depth);
        sideAlpha = 0.60;
    } else if (uGameKind == 1) {
        // 国际象棋：透白晶钻（白子）× 烟熏主题琉璃（黑子）
        bool isWhite = vSide < 0.5;
        if (isWhite) {
            bodyCol = mix(vec3(0.96, 0.98, 1.00), mix(uThemePrimary.rgb, vec3(1.0), 0.68), 0.34);
            jewelCol = saturateColor(mix(bodyCol, mix(uThemePrimary.rgb, vec3(1.0), 0.45), 0.36), 1.22);
            topAlpha = uIsDark > 0.5 ? mix(0.52, 0.46, depth) : mix(0.46, 0.42, depth);
            sideAlpha = 0.60;
        } else {
            vec3 darkCore = mix(vec3(0.07, 0.09, 0.14), uThemePrimary.rgb * 0.44, 0.46);
            bodyCol = saturateColor(darkCore, 1.22);
            jewelCol = saturateColor(mix(darkCore, uThemePrimary.rgb * 0.66, 0.40), 1.30);
            topAlpha = mix(0.52, 0.47, depth);
            sideAlpha = 0.64;
        }
    } else {
        // 围棋 / 五子棋：高质感不透明墨玉黑子 × 凝脂白晶子（保留 90° 直壁、棱角高光与天光反光，任何背景下皆清晰锐利）
        bool isBlack = vSide < 0.5;
        if (isBlack) {
            vec3 core = (uGameKind == 2) ? vec3(0.05, 0.07, 0.08) : vec3(0.06, 0.07, 0.09);
            bodyCol = mix(core, uThemePrimary.rgb * 0.22, 0.14);
            jewelCol = mix(core * 1.15, uThemePrimary.rgb * 0.34, 0.22);
            topAlpha = 0.97;
            sideAlpha = 0.99;
        } else {
            bodyCol = mix(vec3(0.97, 0.98, 1.00), mix(uThemePrimary.rgb, vec3(1.0), 0.86), 0.22);
            jewelCol = mix(vec3(0.84, 0.87, 0.92), mix(uThemePrimary.rgb, vec3(0.90, 0.93, 0.97), 0.65), 0.35);
            topAlpha = 0.97;
            sideAlpha = 0.99;
        }
    }
    bodyCol = saturateColor(bodyCol, 1.14);
}

void main() {
    float depth = clamp(uDepthFactor, 0.0, 1.0);
    bool isSide = (vFaceType > 0.5 && vFaceType < 1.5);
    bool isBottom = (vFaceType >= 1.5);

    vec3 N = normalize(vNormal);
    if (uPassMode == 1) {
        N = -N;
    }
    vec3 V = normalize(uCamPos - vWorldPos);
    vec2 centered = (vTopUv - 0.5) * 2.0;
    float radial = length(centered);

    // ─── Pass 1：晶体棋子内部背面透射（GL_FRONT 剔除，避开文字与图标防止重影；围棋/五子棋实心不透明子直接跳过） ────
    if (uPassMode == 1) {
        if (uIsGlass < 0.5 || depth < 0.04 || uGameKind >= 2) discard;
        vec3 bodyCol;
        vec3 jewelCol;
        float topA;
        float sideA;
        evaluateGlassPieceBody(bodyCol, jewelCol, topA, sideA);

        float ndotvIn = max(dot(N, V), 0.0);
        float tirRim = pow(1.0 - ndotvIn, 1.8);
        if (isSide) {
            float vNormIn = clamp(vHeightFrac, 0.0, 1.0);
            float botEdge = exp(-pow(vNormIn / 0.11, 2.0));
            vec3 innerWallCol = mix(jewelCol * 0.88, mix(jewelCol, vec3(1.0), 0.55), tirRim * 0.34 + botEdge * 0.44);
            float outAlpha = mix(0.24, 0.46, clamp(tirRim * 0.65 + botEdge * 0.40, 0.0, 1.0)) * vAlpha;
            fragColor = vec4(clamp(innerWallCol, 0.0, 1.0) * outAlpha, outAlpha);
            return;
        } else {
            float bottomEdge = exp(-pow((1.0 - radial) / 0.065, 2.0));
            vec3 baseTint = mix(bodyCol, mix(jewelCol, vec3(1.0), 0.52), bottomEdge * 0.56);
            float outAlpha = mix(0.08, 0.34, bottomEdge) * (uIsDark > 0.5 ? 1.15 : 1.0) * vAlpha;
            fragColor = vec4(clamp(baseTint, 0.0, 1.0) * outAlpha, outAlpha);
            return;
        }
    }

    // ─── Pass 2：正面可见表面（GL_BACK 剔除） ─────────────────────────────────
    vec3 keyDir = normalize(vec3(-0.34, 1.16, 0.44));
    vec3 rimDir = normalize(vec3(0.62, 0.72, -0.56));
    vec3 Hkey = normalize(keyDir + V);
    vec3 Hrim = normalize(rimDir + V);

    if (uIsGlass > 0.5) {
        vec3 bodyCol;
        vec3 jewelCol;
        float baseTopAlpha;
        float baseSideAlpha;
        evaluateGlassPieceBody(bodyCol, jewelCol, baseTopAlpha, baseSideAlpha);

        if (isSide || isBottom) {
            // 棋子笔直 90° 晶体侧壁 + 上下锐利白色高光线
            float vNorm = clamp(vHeightFrac, 0.0, 1.0);
            float topEdge = exp(-pow((1.0 - vNorm) / 0.10, 2.0));
            float botEdge = exp(-pow(vNorm / 0.11, 2.0));
            vec3 albedo = jewelCol * mix(0.78, 1.00, smoothstep(0.0, 0.90, vNorm));
            albedo = mix(albedo, mix(jewelCol, vec3(1.0), 0.68), botEdge * (uIsDark > 0.5 ? 0.45 : 0.60));
            albedo = mix(albedo, vec3(1.0), topEdge * (uIsDark > 0.5 ? 0.48 : 0.72));

            float ndotv = max(dot(N, V), 0.0);
            float keyDiff = max(dot(N, keyDir), 0.0);
            float rimDiff = max(dot(N, rimDir), 0.0);
            float lightFactor = mix(0.58, 1.08, keyDiff * 0.76 + rimDiff * 0.24);
            float specBroad = pow(max(dot(N, Hkey), 0.0), 46.0) * 0.44;
            float specClear = pow(max(dot(N, Hkey), 0.0), 210.0) * 1.10;
            float specRim = pow(max(dot(N, Hrim), 0.0), 82.0) * 0.52;
            float fresnel = pow(1.0 - ndotv, 2.5);
            float totalSpec = (specBroad * 0.55 + specClear * 0.85 + specRim * 0.45) * 0.86;
            float totalFresnel = fresnel * 0.52;
            vec3 rimTint = mix(vec3(1.0), mix(uThemePrimary.rgb, albedo, 0.5), 0.28);

            vec3 color = albedo * lightFactor + vec3(1.0) * totalSpec + rimTint * totalFresnel;
            if (vSelected > 0.5) {
                color = mix(color, mix(uSelectionAccent.rgb, vec3(1.0), 0.25), 0.22 + fresnel * 0.30);
            }

            float reflLift = clamp((totalSpec * 0.65 + totalFresnel * 0.56) * depth, 0.0, 0.36);
            float sideBase = clamp(baseSideAlpha + (topEdge + botEdge) * 0.15, 0.50, 0.82);
            float outAlpha = (uGameKind >= 2)
                ? clamp(baseSideAlpha * vAlpha, 0.0, 1.0)
                : clamp((sideBase + reflLift * (1.0 - sideBase)) * vAlpha, 0.0, 0.98);

            vec3 clamped = clamp(color, 0.0, 1.0);
            fragColor = vec4(clamped * outAlpha, outAlpha);
            return;
        }

        // ─── 棋子纯平晶体顶面：90° 外缘高光 + 解析 V 型刻环 + 0.96+ 清晰字形/剪影 + 双带天光 ─
        vec3 albedo = bodyCol;
        float outAlpha = baseTopAlpha;
        float inkMask = 0.0;
        float grooveHighlight = 0.0;

        // 1. 90° 顶缘极细锐利白色高光线（全视角清晰勾勒直壁棱角）
        float outerEdge = exp(-pow(max(1.0 - radial, 0.0) / 0.048, 2.0));
        grooveHighlight = max(grooveHighlight, outerEdge * (uIsDark > 0.5 ? 0.62 : 0.84) * mix(0.65, 1.0, depth));

        // 2. 分棋种顶面精雕细节
        vec2 radDir = radial > 0.001 ? (centered / radial) : vec2(1.0, 0.0);

        if (uGameKind == 0) {
            // 中国象棋：双圈解析 V 型刻槽 + 高不透明度楷书字形
            bool isRed = vSide < 0.5;
            vec3 inkCol = isRed
                ? (uIsDark > 0.5 ? vec3(1.00, 0.38, 0.33) : uRedInk.rgb)
                : (uIsDark > 0.5 ? vec3(0.94, 0.97, 1.00) : uBlackInk.rgb);

            float aa = max(fwidth(radial), 0.014);
            float dRing1 = radial - 0.81;
            float dRing2 = radial - 0.72;
            float ring1 = 1.0 - smoothstep(0.024, 0.024 + aa, abs(dRing1));
            float ring2 = 1.0 - smoothstep(0.012, 0.012 + aa, abs(dRing2));

            // 解析 V 型凹槽扰动法线（外刻环左右/内外受光反差）
            if (depth > 0.04 && abs(dRing1) < 0.065) {
                float vMask = 1.0 - smoothstep(0.040, 0.065, abs(dRing1));
                float sSign = smoothstep(-0.012, 0.012, dRing1) * 2.0 - 1.0;
                N = normalize(N + vec3(radDir.x, 0.0, radDir.y) * (sSign * vMask * 0.42 * depth));
                grooveHighlight = max(grooveHighlight, exp(-pow((abs(dRing1) - 0.044) / 0.014, 2.0)) * 0.38 * depth);
            }

            float rings = max(ring1 * 0.88, ring2 * 0.46);
            albedo = mix(albedo, inkCol, rings);
            inkMask = max(inkMask, rings * 0.90);

            if (uHasAtlas > 0 && vGlyph >= 0.0 && radial < 0.70) {
                float ac = mod(floor(vGlyph + 0.5), uAtlasGrid.x);
                float ar = floor(floor(vGlyph + 0.5) / uAtlasGrid.x);
                vec2 glyphUv = (centered / 1.32) * 0.5 + 0.5;
                if (glyphUv.x > 0.01 && glyphUv.x < 0.99 && glyphUv.y > 0.01 && glyphUv.y < 0.99) {
                    vec2 auv = (vec2(ac, ar) + glyphUv) / uAtlasGrid;
                    float gCenter = texture(uAtlas, auv).a;
                    albedo = mix(albedo, inkCol, gCenter);
                    inkMask = max(inkMask, gCenter);
                }
            }
        } else if (uGameKind == 1) {
            // 国际象棋：内嵌 V 型细环 + 0.97 锐利高对比 Staunton 剪影
            bool isWhite = vSide < 0.5;
            vec3 iconCol = isWhite ? vec3(0.11, 0.14, 0.19) : vec3(0.96, 0.97, 1.00);
            float aa = max(fwidth(radial), 0.014);
            float dRing = radial - 0.85;
            float innerRing = 1.0 - smoothstep(0.018, 0.018 + aa, abs(dRing));
            if (depth > 0.04 && abs(dRing) < 0.055) {
                float vMask = 1.0 - smoothstep(0.032, 0.055, abs(dRing));
                float sSign = smoothstep(-0.010, 0.010, dRing) * 2.0 - 1.0;
                N = normalize(N + vec3(radDir.x, 0.0, radDir.y) * (sSign * vMask * 0.38 * depth));
                grooveHighlight = max(grooveHighlight, exp(-pow((abs(dRing) - 0.036) / 0.012, 2.0)) * 0.42 * depth);
            }
            albedo = mix(albedo, mix(iconCol, uThemePrimary.rgb, 0.35), innerRing * 0.55);
            inkMask = max(inkMask, innerRing * 0.55);

            if (uHasAtlas > 0 && vGlyph >= 0.0 && radial < 0.82) {
                float ac = mod(floor(vGlyph + 0.5), uAtlasGrid.x);
                float ar = floor(floor(vGlyph + 0.5) / uAtlasGrid.x);
                vec2 glyphUv = (centered / 1.56) * 0.5 + 0.5;
                if (glyphUv.x > 0.01 && glyphUv.x < 0.99 && glyphUv.y > 0.01 && glyphUv.y < 0.99) {
                    vec2 auv = (vec2(ac, ar) + glyphUv) / uAtlasGrid;
                    float gAlpha = texture(uAtlas, auv).a;
                    albedo = mix(albedo, iconCol, gAlpha);
                    inkMask = max(inkMask, gAlpha);
                }
            }
        } else {
            // 围棋 / 五子棋：精工晶体棋子，极细内嵌折光环增强浅色底白子与深色底黑子轮廓辨识
            bool isBlack = vSide < 0.5;
            float dRing = radial - 0.84;
            if (depth > 0.04 && abs(dRing) < 0.060) {
                float vMask = 1.0 - smoothstep(0.034, 0.060, abs(dRing));
                float sSign = smoothstep(-0.012, 0.012, dRing) * 2.0 - 1.0;
                N = normalize(N + vec3(radDir.x, 0.0, radDir.y) * (sSign * vMask * 0.30 * depth));
                grooveHighlight = max(grooveHighlight, exp(-pow((abs(dRing) - 0.038) / 0.014, 2.0)) * 0.30 * depth);
            }
            // 白子外缘叠加清透主题色折射轮廓线 + 内嵌折光环，确保在纯白云朵/浅色玻璃盘上依然轮廓分明
            if (!isBlack) {
                float rimDefine = exp(-pow(max(1.0 - radial, 0.0) / 0.085, 2.0));
                float innerLine = exp(-pow(abs(radial - 0.86) / 0.032, 2.0));
                vec3 rimColor = mix(uThemeOnSurface.rgb * 0.65, uThemePrimary.rgb * 0.62, 0.55);
                albedo = mix(albedo, rimColor, rimDefine * (uIsDark > 0.5 ? 0.22 : 0.44) + innerLine * (uIsDark > 0.5 ? 0.12 : 0.20));
                outAlpha = max(outAlpha, rimDefine * (uIsDark > 0.5 ? 0.78 : 0.86));
            } else {
                // 黑子外缘叠加极细晶亮白高光环，在深色背景下同样轮廓锐利
                float darkRim = exp(-pow(max(1.0 - radial, 0.0) / 0.070, 2.0));
                grooveHighlight = max(grooveHighlight, darkRim * (uIsDark > 0.5 ? 0.72 : 0.46));
            }
        }

        // 文字/图标高不透明度（0.96+）且屏蔽高光冲刷
        outAlpha = mix(outAlpha, 0.97, inkMask);
        float roughness = mix(0.07, 0.36, inkMask);

        float ndotv = max(dot(N, V), 0.0);
        float keyDiff = max(dot(N, keyDir), 0.0);
        float rimDiff = max(dot(N, rimDir), 0.0);
        float broadShininess = mix(48.0, 14.0, roughness);
        float clearcoatShininess = mix(220.0, 56.0, roughness);
        float specBroad = pow(max(dot(N, Hkey), 0.0), broadShininess) * mix(0.45, 0.05, roughness);
        float specClear = pow(max(dot(N, Hkey), 0.0), clearcoatShininess) * mix(1.15, 0.12, roughness);
        float specRim = pow(max(dot(N, Hrim), 0.0), 82.0) * mix(0.55, 0.08, roughness);
        float fresnel = pow(1.0 - ndotv, 2.5);

        // 棋子顶面双带斜向天光反光（随倾角轻移，绝不冲刷文字/图标）
        float diag = dot(centered, normalize(vec2(-0.56, 0.83))) + uTiltRad * 0.42;
        float broadBand = exp(-pow((diag - 0.22) / 0.46, 2.0)) * (uIsDark > 0.5 ? 0.16 : 0.22);
        float crispGlint = exp(-pow((diag + 0.38) / 0.11, 2.0)) * (uIsDark > 0.5 ? 0.15 : 0.22);
        float glassSheen = (broadBand + crispGlint) * (1.0 - inkMask * 0.92);

        float lightFactor = mix(0.88, 1.06, keyDiff * 0.76 + rimDiff * 0.24);
        float specScale = mix(0.62, 0.06, inkMask);
        float fresnelScale = mix(0.32, 0.04, inkMask);
        float totalSpec = (specBroad * 0.55 + specClear * 0.85 + specRim * 0.45) * specScale;
        float totalFresnel = fresnel * fresnelScale;
        vec3 rimTint = mix(vec3(1.0), mix(uThemePrimary.rgb, albedo, 0.5), 0.28);

        vec3 lit3D = albedo * lightFactor
            + vec3(1.0) * (totalSpec + glassSheen + grooveHighlight * 0.58)
            + rimTint * totalFresnel;
        vec3 lit2D = albedo
            + vec3(1.0) * (glassSheen * 0.78 + grooveHighlight * 0.56);
        vec3 color = mix(lit2D, lit3D, depth);

        if (vSelected > 0.5) {
            color = mix(color, mix(uSelectionAccent.rgb, vec3(1.0), 0.22), 0.16 + fresnel * 0.24);
        }

        float reflLift = clamp(
            (totalSpec * 0.68 + totalFresnel * 0.58 + glassSheen * 0.46 + grooveHighlight * 0.32) * mix(0.55, 1.0, depth),
            0.0,
            0.44
        );
        outAlpha = clamp((outAlpha + reflLift * (1.0 - outAlpha)) * vAlpha, 0.0, 0.98);

        vec3 clamped = clamp(color, 0.0, 1.0);
        fragColor = vec4(clamped * outAlpha, outAlpha);
        return;
    }

    // ─── 非玻璃实体材质棋子（名木 / 云子蛤石 / 象牙乌木） ─────────────────────────
    float isTop = isSide || isBottom ? 0.0 : 1.0;
    vec3 albedo = uPieceLight.rgb;
    float specPow = 48.0;
    float specStrength = 0.26;

    if (uGameKind == 2 || uGameKind == 3) {
        bool isBlack = vSide < 0.5;
        if (isBlack) {
            albedo = mix(uPieceDark.rgb, uPieceDarkEdge.rgb, (1.0 - isTop) * 0.30 + pow(radial, 2.2) * 0.25);
            float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
            albedo += vec3(0.05, 0.16, 0.13) * fresnel * (uGameKind == 2 ? 0.55 : 0.18);
            specPow = (uGameKind == 3) ? 84.0 : 38.0;
            specStrength = (uGameKind == 3) ? 0.40 : 0.22;
        } else {
            float shellStripe = sin(centered.x * 38.0 + sin(centered.y * 8.0) * 1.4) * 0.5 + 0.5;
            albedo = mix(uPieceLight.rgb, uPieceLightEdge.rgb, (1.0 - isTop) * 0.24 + shellStripe * 0.07 + radial * radial * 0.12);
            specPow = 54.0;
            specStrength = 0.32;
        }
    } else if (uGameKind == 0) {
        bool isRed = vSide < 0.5;
        vec3 inkCol = isRed ? uRedInk.rgb : uBlackInk.rgb;
        float woodGrain = sin(centered.y * 26.0 + hash21(floor(centered * 18.0)) * 0.4) * 0.5 + 0.5;
        albedo = mix(uPieceLight.rgb, uPieceLightEdge.rgb, woodGrain * 0.10 + (1.0 - isTop) * 0.30);

        if (isTop > 0.5) {
            float aa = max(fwidth(radial), 0.012);
            float ring1 = 1.0 - smoothstep(0.025, 0.025 + aa, abs(radial - 0.81));
            float ring2 = 1.0 - smoothstep(0.012, 0.012 + aa, abs(radial - 0.72));
            albedo = mix(albedo, inkCol, max(ring1 * 0.82, ring2 * 0.40));

            if (uHasAtlas > 0 && vGlyph >= 0.0 && radial < 0.70) {
                float ac = mod(floor(vGlyph + 0.5), uAtlasGrid.x);
                float ar = floor(floor(vGlyph + 0.5) / uAtlasGrid.x);
                vec2 glyphUv = (centered / 1.32) * 0.5 + 0.5;
                if (glyphUv.x > 0.01 && glyphUv.x < 0.99 && glyphUv.y > 0.01 && glyphUv.y < 0.99) {
                    vec2 auv = (vec2(ac, ar) + glyphUv) / uAtlasGrid;
                    float gCenter = texture(uAtlas, auv).a;
                    float gUp = texture(uAtlas, auv - vec2(0.0, 0.0025)).a;
                    float bevelGlow = clamp(gUp - gCenter, 0.0, 1.0) * 0.30;
                    albedo = mix(albedo + vec3(bevelGlow), inkCol, gCenter);
                }
            }
        }
        specPow = 32.0;
        specStrength = 0.20;
    } else {
        bool isWhite = vSide < 0.5;
        vec3 baseDisc = isWhite ? uPieceLight.rgb : uPieceDark.rgb;
        vec3 rimDisc = isWhite ? uPieceLightEdge.rgb : uPieceDarkEdge.rgb;
        albedo = mix(baseDisc, rimDisc, (1.0 - isTop) * 0.35 + radial * radial * 0.18);
        if (isTop > 0.5) {
            float aa = max(fwidth(radial), 0.012);
            float innerRim = 1.0 - smoothstep(0.018, 0.018 + aa, abs(radial - 0.85));
            albedo = mix(albedo, isWhite ? vec3(0.76, 0.65, 0.48) : vec3(0.78, 0.67, 0.49), innerRim * 0.55);

            if (uHasAtlas > 0 && vGlyph >= 0.0 && radial < 0.82) {
                float ac = mod(floor(vGlyph + 0.5), uAtlasGrid.x);
                float ar = floor(floor(vGlyph + 0.5) / uAtlasGrid.x);
                vec2 glyphUv = (centered / 1.56) * 0.5 + 0.5;
                if (glyphUv.x > 0.01 && glyphUv.x < 0.99 && glyphUv.y > 0.01 && glyphUv.y < 0.99) {
                    vec2 auv = (vec2(ac, ar) + glyphUv) / uAtlasGrid;
                    vec4 tex = texture(uAtlas, auv);
                    albedo = albedo * (1.0 - tex.a) + tex.rgb;
                }
            }
        }
        specPow = 44.0;
        specStrength = isWhite ? 0.28 : 0.32;
    }

    float diff = (isTop > 0.5 ? 0.80 : 0.56) + 0.26 * max(dot(N, keyDir), 0.0);
    float spec = pow(max(dot(N, Hkey), 0.0), specPow) * specStrength * mix(0.35, 1.0, depth);
    float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0) * 0.14 * depth;
    float edgeHighlight = (isTop > 0.5) ? exp(-pow(max(1.0 - radial, 0.0) / 0.055, 2.0)) * 0.14 : 0.0;
    vec3 color = albedo * diff + vec3(1.0, 0.98, 0.95) * (spec + rim + edgeHighlight);
    if (vSelected > 0.5) {
        color = mix(color, uSelectionAccent.rgb * 1.15, rim * 1.4 + 0.08);
    }
    vec3 clamped = clamp(color, 0.0, 1.0);
    fragColor = vec4(clamped * vAlpha, vAlpha);
}
)";

Mat4 buildBoardCamera(const BoardGame3DScene& scene, float viewportAspect) {
    const float halfW = scene.boardAspect;
    const float halfH = 1.0F;
    const float fovRad = 34.0F * (kPi / 180.0F);
    const float tanHalfFov = std::tan(fovRad * 0.5F);
    const float margin = 1.008F;
    const float distH = (halfH * margin) / tanHalfFov;
    const float distW = (halfW * margin) / (tanHalfFov * std::max(viewportAspect, 0.35F));
    const float tilt = std::clamp(scene.tiltRad, 0.0F, 0.72F);
    const float dist = std::max(distH, distW) * (1.0F + tilt * 0.22F);

    const float sinT = std::sin(tilt);
    const float cosT = std::cos(tilt);
    const float sinY = std::sin(scene.yawRad);
    const float cosY = std::cos(scene.yawRad);
    const float horiz = sinT * dist;
    const Vec3 eye{sinY * horiz, cosT * dist, cosY * horiz};
    const Vec3 target{0.0F, -0.055F * std::clamp(tilt / 0.44F, 0.0F, 1.0F), 0.0F};
    // Continuous singularity-free up vector for all tilt in [0, 0.72] (matching GlDecisionWheelRenderer)
    const Vec3 up{-sinY * cosT, sinT, -cosY * cosT};
    const Mat4 view = Mat4::lookAt(eye, target, up);
    const Mat4 proj = Mat4::perspective(fovRad, std::max(viewportAspect, 0.35F), 0.2F, 40.0F);
    return proj * view;
}

Vec3 computeCamPos(const BoardGame3DScene& scene, float viewportAspect) {
    const float halfW = scene.boardAspect;
    const float halfH = 1.0F;
    const float fovRad = 34.0F * (kPi / 180.0F);
    const float tanHalfFov = std::tan(fovRad * 0.5F);
    const float margin = 1.008F;
    const float distH = (halfH * margin) / tanHalfFov;
    const float distW = (halfW * margin) / (tanHalfFov * std::max(viewportAspect, 0.35F));
    const float tilt = std::clamp(scene.tiltRad, 0.0F, 0.72F);
    const float dist = std::max(distH, distW) * (1.0F + tilt * 0.22F);
    const float horiz = std::sin(tilt) * dist;
    return {std::sin(scene.yawRad) * horiz, std::cos(tilt) * dist, std::cos(scene.yawRad) * horiz};
}

}  // namespace

GlBoardGameRenderer::~GlBoardGameRenderer() {
    destroy();
}

bool GlBoardGameRenderer::ensureResources() {
    if (initialized_) return true;
    causticProgram_ = linkProgram(kBoardCausticVert, kBoardCausticFrag);
    boardProgram_ = linkProgram(kBoardVert, kBoardFrag);
    shadowProgram_ = linkProgram(kShadowVert, kShadowFrag);
    pieceProgram_ = linkProgram(kPieceVert, kPieceFrag);
    if (!causticProgram_ || !boardProgram_ || !shadowProgram_ || !pieceProgram_) {
        destroy();
        return false;
    }

    buildBoardCausticMesh();
    buildBoardSlabMesh();
    buildPieceMesh();
    cacheUniforms();

    // Shadow / piece caustic quad VAO
    const float quad[] = {
        -0.5F, -0.5F, 0.5F, -0.5F, -0.5F, 0.5F,
        0.5F, -0.5F, 0.5F, 0.5F, -0.5F, 0.5F,
    };
    glGenVertexArrays(1, &shadowVao_);
    glGenBuffers(1, &shadowQuadVbo_);
    glBindVertexArray(shadowVao_);
    glBindBuffer(GL_ARRAY_BUFFER, shadowQuadVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(quad), quad, GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);

    glBindBuffer(GL_ARRAY_BUFFER, instanceVbo_);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 4, GL_FLOAT, GL_FALSE, 8 * sizeof(float), nullptr);
    glVertexAttribDivisor(1, 1);
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 4, GL_FLOAT, GL_FALSE, 8 * sizeof(float), reinterpret_cast<void*>(4 * sizeof(float)));
    glVertexAttribDivisor(2, 1);
    glBindVertexArray(0);

    initialized_ = true;
    return true;
}

void GlBoardGameRenderer::buildBoardCausticMesh() {
    const float quad[] = {
        -1.0F, -1.0F,  1.0F, -1.0F, -1.0F,  1.0F,
         1.0F, -1.0F,  1.0F,  1.0F, -1.0F,  1.0F,
    };
    glGenVertexArrays(1, &causticVao_);
    glGenBuffers(1, &causticVbo_);
    glBindVertexArray(causticVao_);
    glBindBuffer(GL_ARRAY_BUFFER, causticVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(quad), quad, GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glBindVertexArray(0);
}

void GlBoardGameRenderer::buildBoardSlabMesh() {
    // 单层闭合 90° 直壁圆角矩形晶体棋盘网格（纯平顶面 + 笔直 90° 侧壁 + 透光平底，全转折面独立分法线，严格 CCW 外向绕序）
    constexpr int kCornerSteps = 10;
    struct RimPt {
        float sx;
        float sz;
        float nx;
        float nz;
    };
    std::vector<RimPt> ring;
    ring.reserve(static_cast<std::size_t>((kCornerSteps + 1) * 4));
    const std::array<std::array<float, 3>, 4> corners{{
        { 1.0F,  1.0F, 0.0F},
        {-1.0F,  1.0F, 0.5F * kPi},
        {-1.0F, -1.0F, kPi},
        { 1.0F, -1.0F, 1.5F * kPi},
    }};
    for (const auto& c : corners) {
        for (int s = 0; s <= kCornerSteps; ++s) {
            const float a = c[2] + (static_cast<float>(s) / static_cast<float>(kCornerSteps)) * (0.5F * kPi);
            ring.push_back({c[0], c[1], std::cos(a), std::sin(a)});
        }
    }

    const float botY = -kBoardThickness;
    const std::size_t n = ring.size();
    std::vector<BoardSlabVertex> verts;
    verts.reserve(n * 12U);

    // 1. 纯平顶面 (faceType = 0, N = +Y, CCW: center -> p1 -> p0)
    const BoardSlabVertex topCenter{0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F};
    for (std::size_t i = 0; i < n; ++i) {
        const auto& p0 = ring[i];
        const auto& p1 = ring[(i + 1U) % n];
        verts.push_back(topCenter);
        verts.push_back({p1.sx, p1.sz, p1.nx, p1.nz, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F});
        verts.push_back({p0.sx, p0.sz, p0.nx, p0.nz, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F});
    }

    // 2. 笔直 90° 侧壁 (faceType = 1, 独立水平分法线 N = (nx, 0, nz), CCW outward)
    for (std::size_t i = 0; i < n; ++i) {
        const auto& p0 = ring[i];
        const auto& p1 = ring[(i + 1U) % n];
        const BoardSlabVertex t0{p0.sx, p0.sz, p0.nx, p0.nz, 0.0F, p0.nx, 0.0F, p0.nz, 1.0F};
        const BoardSlabVertex t1{p1.sx, p1.sz, p1.nx, p1.nz, 0.0F, p1.nx, 0.0F, p1.nz, 1.0F};
        const BoardSlabVertex b0{p0.sx, p0.sz, p0.nx, p0.nz, botY, p0.nx, 0.0F, p0.nz, 1.0F};
        const BoardSlabVertex b1{p1.sx, p1.sz, p1.nx, p1.nz, botY, p1.nx, 0.0F, p1.nz, 1.0F};
        verts.push_back(t0);
        verts.push_back(t1);
        verts.push_back(b0);
        verts.push_back(t1);
        verts.push_back(b1);
        verts.push_back(b0);
    }

    // 3. 透光平底板 (faceType = 2, N = -Y, CCW outward from below: center -> p0 -> p1)
    const BoardSlabVertex botCenter{0.0F, 0.0F, 0.0F, 0.0F, botY, 0.0F, -1.0F, 0.0F, 2.0F};
    for (std::size_t i = 0; i < n; ++i) {
        const auto& p0 = ring[i];
        const auto& p1 = ring[(i + 1U) % n];
        verts.push_back(botCenter);
        verts.push_back({p0.sx, p0.sz, p0.nx, p0.nz, botY, 0.0F, -1.0F, 0.0F, 2.0F});
        verts.push_back({p1.sx, p1.sz, p1.nx, p1.nz, botY, 0.0F, -1.0F, 0.0F, 2.0F});
    }

    boardVertexCount_ = static_cast<GLsizei>(verts.size());
    glGenVertexArrays(1, &boardVao_);
    glGenBuffers(1, &boardVbo_);
    glBindVertexArray(boardVao_);
    glBindBuffer(GL_ARRAY_BUFFER, boardVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(verts.size() * sizeof(BoardSlabVertex)),
        verts.data(),
        GL_STATIC_DRAW
    );

    const GLsizei stride = static_cast<GLsizei>(sizeof(BoardSlabVertex));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(BoardSlabVertex, sx)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(BoardSlabVertex, ax)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 1, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(BoardSlabVertex, localY)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(BoardSlabVertex, nx)));
    glEnableVertexAttribArray(4);
    glVertexAttribPointer(4, 1, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(BoardSlabVertex, faceType)));
    glBindVertexArray(0);
}

void GlBoardGameRenderer::buildPieceMesh() {
    // 单层闭合 90° 直壁圆柱晶体棋子（纯平顶面 + 笔直 90° 侧壁 + 透光平底，全转折面独立分法线）
    constexpr int kSegs = 36;
    std::vector<PieceVertex> verts;
    std::vector<std::uint16_t> indices;
    verts.reserve(static_cast<std::size_t>((kSegs + 2) * 4));
    indices.reserve(static_cast<std::size_t>(kSegs * 12));

    // 1. 纯平顶面 (y = 1.0, N = +Y, faceType = 0)
    const auto topCenterIdx = static_cast<std::uint16_t>(verts.size());
    verts.push_back({0.0F, 1.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.5F, 0.5F, 0.0F});
    const auto topRimBase = static_cast<std::uint16_t>(verts.size());
    for (int s = 0; s <= kSegs; ++s) {
        const float a = (static_cast<float>(s) / static_cast<float>(kSegs)) * 2.0F * kPi;
        const float ca = std::cos(a);
        const float sa = std::sin(a);
        verts.push_back({ca, 1.0F, sa, 0.0F, 1.0F, 0.0F, ca * 0.5F + 0.5F, sa * 0.5F + 0.5F, 0.0F});
    }
    for (int s = 0; s < kSegs; ++s) {
        indices.push_back(topCenterIdx);
        indices.push_back(static_cast<std::uint16_t>(topRimBase + s + 1));
        indices.push_back(static_cast<std::uint16_t>(topRimBase + s));
    }

    // 2. 笔直 90° 侧壁 (y: 1.0 -> 0.0, N = (cos a, 0, sin a), faceType = 1)
    const auto sideTopBase = static_cast<std::uint16_t>(verts.size());
    for (int s = 0; s <= kSegs; ++s) {
        const float a = (static_cast<float>(s) / static_cast<float>(kSegs)) * 2.0F * kPi;
        const float ca = std::cos(a);
        const float sa = std::sin(a);
        verts.push_back({ca, 1.0F, sa, ca, 0.0F, sa, ca * 0.5F + 0.5F, sa * 0.5F + 0.5F, 1.0F});
    }
    const auto sideBotBase = static_cast<std::uint16_t>(verts.size());
    for (int s = 0; s <= kSegs; ++s) {
        const float a = (static_cast<float>(s) / static_cast<float>(kSegs)) * 2.0F * kPi;
        const float ca = std::cos(a);
        const float sa = std::sin(a);
        verts.push_back({ca, 0.0F, sa, ca, 0.0F, sa, ca * 0.5F + 0.5F, sa * 0.5F + 0.5F, 1.0F});
    }
    for (int s = 0; s < kSegs; ++s) {
        const auto t0 = static_cast<std::uint16_t>(sideTopBase + s);
        const auto t1 = static_cast<std::uint16_t>(sideTopBase + s + 1);
        const auto b0 = static_cast<std::uint16_t>(sideBotBase + s);
        const auto b1 = static_cast<std::uint16_t>(sideBotBase + s + 1);
        indices.push_back(t0);
        indices.push_back(t1);
        indices.push_back(b0);
        indices.push_back(t1);
        indices.push_back(b1);
        indices.push_back(b0);
    }

    // 3. 透光平底 (y = 0.0, N = -Y, faceType = 2)
    const auto botCenterIdx = static_cast<std::uint16_t>(verts.size());
    verts.push_back({0.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, 0.5F, 0.5F, 2.0F});
    const auto botRimBase = static_cast<std::uint16_t>(verts.size());
    for (int s = 0; s <= kSegs; ++s) {
        const float a = (static_cast<float>(s) / static_cast<float>(kSegs)) * 2.0F * kPi;
        const float ca = std::cos(a);
        const float sa = std::sin(a);
        verts.push_back({ca, 0.0F, sa, 0.0F, -1.0F, 0.0F, ca * 0.5F + 0.5F, sa * 0.5F + 0.5F, 2.0F});
    }
    for (int s = 0; s < kSegs; ++s) {
        indices.push_back(botCenterIdx);
        indices.push_back(static_cast<std::uint16_t>(botRimBase + s));
        indices.push_back(static_cast<std::uint16_t>(botRimBase + s + 1));
    }

    pieceIndexCount_ = static_cast<GLsizei>(indices.size());

    glGenVertexArrays(1, &pieceVao_);
    glGenBuffers(1, &pieceVbo_);
    glGenBuffers(1, &pieceIbo_);
    glGenBuffers(1, &instanceVbo_);

    glBindVertexArray(pieceVao_);
    glBindBuffer(GL_ARRAY_BUFFER, pieceVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(verts.size() * sizeof(PieceVertex)),
        verts.data(),
        GL_STATIC_DRAW
    );
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, pieceIbo_);
    glBufferData(
        GL_ELEMENT_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(indices.size() * sizeof(std::uint16_t)),
        indices.data(),
        GL_STATIC_DRAW
    );

    const GLsizei vStride = static_cast<GLsizei>(sizeof(PieceVertex));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<const void*>(offsetof(PieceVertex, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<const void*>(offsetof(PieceVertex, nx)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 2, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<const void*>(offsetof(PieceVertex, u)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 1, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<const void*>(offsetof(PieceVertex, faceType)));

    glBindBuffer(GL_ARRAY_BUFFER, instanceVbo_);
    glEnableVertexAttribArray(4);
    glVertexAttribPointer(4, 4, GL_FLOAT, GL_FALSE, 8 * sizeof(float), nullptr);
    glVertexAttribDivisor(4, 1);
    glEnableVertexAttribArray(5);
    glVertexAttribPointer(5, 4, GL_FLOAT, GL_FALSE, 8 * sizeof(float), reinterpret_cast<void*>(4 * sizeof(float)));
    glVertexAttribDivisor(5, 1);
    glBindVertexArray(0);
}

void GlBoardGameRenderer::cacheUniforms() {
    causticU_.viewProj = glGetUniformLocation(causticProgram_, "uViewProj");
    causticU_.halfSize = glGetUniformLocation(causticProgram_, "uHalfSize");
    causticU_.cornerR = glGetUniformLocation(causticProgram_, "uCornerR");
    causticU_.depthFactor = glGetUniformLocation(causticProgram_, "uDepthFactor");
    causticU_.tiltRad = glGetUniformLocation(causticProgram_, "uTiltRad");
    causticU_.isDark = glGetUniformLocation(causticProgram_, "uIsDark");
    causticU_.isGlass = glGetUniformLocation(causticProgram_, "uIsGlass");
    causticU_.gameKind = glGetUniformLocation(causticProgram_, "uGameKind");
    causticU_.themePrimary = glGetUniformLocation(causticProgram_, "uThemePrimary");
    causticU_.surfacePrimary = glGetUniformLocation(causticProgram_, "uSurfacePrimary");
    causticU_.surfaceSecondary = glGetUniformLocation(causticProgram_, "uSurfaceSecondary");

    boardU_.viewProj = glGetUniformLocation(boardProgram_, "uViewProj");
    boardU_.halfSize = glGetUniformLocation(boardProgram_, "uHalfSize");
    boardU_.cornerR = glGetUniformLocation(boardProgram_, "uCornerR");
    boardU_.camPos = glGetUniformLocation(boardProgram_, "uCamPos");
    boardU_.depthFactor = glGetUniformLocation(boardProgram_, "uDepthFactor");
    boardU_.tiltRad = glGetUniformLocation(boardProgram_, "uTiltRad");
    boardU_.passMode = glGetUniformLocation(boardProgram_, "uPassMode");
    boardU_.gameKind = glGetUniformLocation(boardProgram_, "uGameKind");
    boardU_.cols = glGetUniformLocation(boardProgram_, "uCols");
    boardU_.rows = glGetUniformLocation(boardProgram_, "uRows");
    boardU_.flipped = glGetUniformLocation(boardProgram_, "uFlipped");
    boardU_.time = glGetUniformLocation(boardProgram_, "uTime");
    boardU_.isDark = glGetUniformLocation(boardProgram_, "uIsDark");
    boardU_.woodStrength = glGetUniformLocation(boardProgram_, "uWoodStrength");
    boardU_.isGlass = glGetUniformLocation(boardProgram_, "uIsGlass");
    boardU_.surfacePrimary = glGetUniformLocation(boardProgram_, "uSurfacePrimary");
    boardU_.surfaceSecondary = glGetUniformLocation(boardProgram_, "uSurfaceSecondary");
    boardU_.frameOuter = glGetUniformLocation(boardProgram_, "uFrameOuter");
    boardU_.frameInnerBevel = glGetUniformLocation(boardProgram_, "uFrameInnerBevel");
    boardU_.gridLine = glGetUniformLocation(boardProgram_, "uGridLine");
    boardU_.lastMoveAccent = glGetUniformLocation(boardProgram_, "uLastMoveAccent");
    boardU_.selectionAccent = glGetUniformLocation(boardProgram_, "uSelectionAccent");
    boardU_.checkAccent = glGetUniformLocation(boardProgram_, "uCheckAccent");
    boardU_.themePrimary = glGetUniformLocation(boardProgram_, "uThemePrimary");
    boardU_.themeSurface = glGetUniformLocation(boardProgram_, "uThemeSurface");
    boardU_.themeOnSurface = glGetUniformLocation(boardProgram_, "uThemeOnSurface");
    boardU_.ripples = glGetUniformLocation(boardProgram_, "uRipples");
    boardU_.winLine = glGetUniformLocation(boardProgram_, "uWinLine");
    boardU_.winActive = glGetUniformLocation(boardProgram_, "uWinActive");
    boardU_.hasAtlas = glGetUniformLocation(boardProgram_, "uHasAtlas");
    boardU_.atlasGrid = glGetUniformLocation(boardProgram_, "uAtlasGrid");
    boardU_.atlas = glGetUniformLocation(boardProgram_, "uAtlas");

    shadowU_.viewProj = glGetUniformLocation(shadowProgram_, "uViewProj");
    shadowU_.halfSize = glGetUniformLocation(shadowProgram_, "uHalfSize");
    shadowU_.depthFactor = glGetUniformLocation(shadowProgram_, "uDepthFactor");
    shadowU_.isDark = glGetUniformLocation(shadowProgram_, "uIsDark");
    shadowU_.isGlass = glGetUniformLocation(shadowProgram_, "uIsGlass");
    shadowU_.gameKind = glGetUniformLocation(shadowProgram_, "uGameKind");
    shadowU_.themePrimary = glGetUniformLocation(shadowProgram_, "uThemePrimary");
    shadowU_.redInk = glGetUniformLocation(shadowProgram_, "uRedInk");

    pieceU_.viewProj = glGetUniformLocation(pieceProgram_, "uViewProj");
    pieceU_.halfSize = glGetUniformLocation(pieceProgram_, "uHalfSize");
    pieceU_.depthFactor = glGetUniformLocation(pieceProgram_, "uDepthFactor");
    pieceU_.tiltRad = glGetUniformLocation(pieceProgram_, "uTiltRad");
    pieceU_.passMode = glGetUniformLocation(pieceProgram_, "uPassMode");
    pieceU_.gameKind = glGetUniformLocation(pieceProgram_, "uGameKind");
    pieceU_.isDark = glGetUniformLocation(pieceProgram_, "uIsDark");
    pieceU_.isGlass = glGetUniformLocation(pieceProgram_, "uIsGlass");
    pieceU_.camPos = glGetUniformLocation(pieceProgram_, "uCamPos");
    pieceU_.pieceLight = glGetUniformLocation(pieceProgram_, "uPieceLight");
    pieceU_.pieceLightEdge = glGetUniformLocation(pieceProgram_, "uPieceLightEdge");
    pieceU_.pieceDark = glGetUniformLocation(pieceProgram_, "uPieceDark");
    pieceU_.pieceDarkEdge = glGetUniformLocation(pieceProgram_, "uPieceDarkEdge");
    pieceU_.redInk = glGetUniformLocation(pieceProgram_, "uRedInk");
    pieceU_.blackInk = glGetUniformLocation(pieceProgram_, "uBlackInk");
    pieceU_.selectionAccent = glGetUniformLocation(pieceProgram_, "uSelectionAccent");
    pieceU_.themePrimary = glGetUniformLocation(pieceProgram_, "uThemePrimary");
    pieceU_.themeSurface = glGetUniformLocation(pieceProgram_, "uThemeSurface");
    pieceU_.themeOnSurface = glGetUniformLocation(pieceProgram_, "uThemeOnSurface");
    pieceU_.hasAtlas = glGetUniformLocation(pieceProgram_, "uHasAtlas");
    pieceU_.atlasGrid = glGetUniformLocation(pieceProgram_, "uAtlasGrid");
    pieceU_.atlas = glGetUniformLocation(pieceProgram_, "uAtlas");
}

void GlBoardGameRenderer::ensureAtlasTexture(const BoardGame3DScene& scene) {
    if (scene.atlasRevision == uploadedAtlasRev_ || scene.atlasWidth <= 0 || scene.atlasHeight <= 0 || scene.atlasRgba.empty()) {
        return;
    }
    if (!atlasTex_) {
        glGenTextures(1, &atlasTex_);
    }
    glBindTexture(GL_TEXTURE_2D, atlasTex_);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glTexImage2D(
        GL_TEXTURE_2D, 0, GL_RGBA8,
        scene.atlasWidth, scene.atlasHeight, 0,
        GL_RGBA, GL_UNSIGNED_BYTE, scene.atlasRgba.data()
    );
    glGenerateMipmap(GL_TEXTURE_2D);
    GLfloat maxAniso = 1.0F;
    glGetFloatv(kGlMaxTextureMaxAnisotropyExt, &maxAniso);
    if (maxAniso > 1.0F) {
        glTexParameterf(GL_TEXTURE_2D, kGlTextureMaxAnisotropyExt, std::min(maxAniso, 8.0F));
    }
    glBindTexture(GL_TEXTURE_2D, 0);
    uploadedAtlasRev_ = scene.atlasRevision;
    atlasWidth_ = scene.atlasWidth;
    atlasHeight_ = scene.atlasHeight;
}

void GlBoardGameRenderer::draw(const BoardGame3DScene& scene, GLuint targetFbo, int width, int height) {
    if (width <= 0 || height <= 0) return;
    if (!ensureResources()) return;
    ensureAtlasTexture(scene);

    glBindFramebuffer(GL_FRAMEBUFFER, targetFbo);
    glViewport(0, 0, width, height);

    const float aspect = static_cast<float>(width) / static_cast<float>(height);
    const Mat4 viewProj = buildBoardCamera(scene, aspect);
    const Vec3 camPos = computeCamPos(scene, aspect);
    const float halfW = scene.boardAspect;
    const float halfH = 1.0F;
    const float depthFactor = std::clamp(scene.depthFactor, 0.0F, 1.0F);
    const bool isGlass = scene.isGlassTheme > 0.5F;

    // 统一使用 Premultiplied Alpha 混合（与 GlDecisionWheelRenderer / GlRenderer composite 一致）
    glEnable(GL_BLEND);
    glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    // ─── Pass 1: 棋盘悬浮彩色透光焦散与柔和托底（3D/2.5D 显示，2D 自动隐藏） ────
    if (depthFactor > 0.04F) {
        glDisable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE);
        glUseProgram(causticProgram_);
        glUniformMatrix4fv(causticU_.viewProj, 1, GL_FALSE, viewProj.m.data());
        glUniform2f(causticU_.halfSize, halfW, halfH);
        glUniform1f(causticU_.cornerR, kBoardCornerR);
        glUniform1f(causticU_.depthFactor, depthFactor);
        glUniform1f(causticU_.tiltRad, scene.tiltRad);
        glUniform1f(causticU_.isDark, scene.isDarkTheme);
        glUniform1f(causticU_.isGlass, scene.isGlassTheme);
        glUniform1i(causticU_.gameKind, scene.gameKind);
        glUniform4fv(causticU_.themePrimary, 1, scene.themePrimary.data());
        glUniform4fv(causticU_.surfacePrimary, 1, scene.surfacePrimary.data());
        glUniform4fv(causticU_.surfaceSecondary, 1, scene.surfaceSecondary.data());
        glBindVertexArray(causticVao_);
        glDrawArrays(GL_TRIANGLES, 0, 6);
    }

    // ─── Pass 2 & 3: 单层闭合 90° 直壁晶体棋盘（双 Pass 透射） ─────────────────
    glEnable(GL_DEPTH_TEST);
    glDepthFunc(GL_LEQUAL);
    glClear(GL_DEPTH_BUFFER_BIT);
    glEnable(GL_CULL_FACE);

    glUseProgram(boardProgram_);
    glUniformMatrix4fv(boardU_.viewProj, 1, GL_FALSE, viewProj.m.data());
    glUniform2f(boardU_.halfSize, halfW, halfH);
    glUniform1f(boardU_.cornerR, kBoardCornerR);
    glUniform3f(boardU_.camPos, camPos.x, camPos.y, camPos.z);
    glUniform1f(boardU_.depthFactor, depthFactor);
    glUniform1f(boardU_.tiltRad, scene.tiltRad);
    glUniform1i(boardU_.gameKind, scene.gameKind);
    glUniform1i(boardU_.cols, scene.gridCols);
    glUniform1i(boardU_.rows, scene.gridRows);
    glUniform1f(boardU_.flipped, scene.flipped);
    glUniform1f(boardU_.time, scene.time);
    glUniform1f(boardU_.isDark, scene.isDarkTheme);
    glUniform1f(boardU_.woodStrength, scene.woodGrainStrength);
    glUniform1f(boardU_.isGlass, scene.isGlassTheme);

    glUniform4fv(boardU_.surfacePrimary, 1, scene.surfacePrimary.data());
    glUniform4fv(boardU_.surfaceSecondary, 1, scene.surfaceSecondary.data());
    glUniform4fv(boardU_.frameOuter, 1, scene.frameOuter.data());
    glUniform4fv(boardU_.frameInnerBevel, 1, scene.frameInnerBevel.data());
    glUniform4fv(boardU_.gridLine, 1, scene.gridLine.data());
    glUniform4fv(boardU_.lastMoveAccent, 1, scene.lastMoveAccent.data());
    glUniform4fv(boardU_.selectionAccent, 1, scene.selectionAccent.data());
    glUniform4fv(boardU_.checkAccent, 1, scene.checkAccent.data());
    glUniform4fv(boardU_.themePrimary, 1, scene.themePrimary.data());
    glUniform4fv(boardU_.themeSurface, 1, scene.themeSurface.data());
    glUniform4fv(boardU_.themeOnSurface, 1, scene.themeOnSurface.data());

    float ripData[16]{};
    for (std::size_t i = 0; i < BoardGame3DScene::kMaxRipples; ++i) {
        ripData[i * 4 + 0] = scene.ripples[i].u;
        ripData[i * 4 + 1] = scene.ripples[i].v;
        ripData[i * 4 + 2] = scene.ripples[i].ageSeconds;
        ripData[i * 4 + 3] = scene.ripples[i].isAlert;
    }
    glUniform4fv(boardU_.ripples, 4, ripData);
    glUniform4f(boardU_.winLine, scene.winU0, scene.winV0, scene.winU1, scene.winV1);
    glUniform1f(boardU_.winActive, scene.winningActive);

    const bool hasAtlas = (atlasTex_ != 0 && atlasWidth_ > 0);
    glUniform1i(boardU_.hasAtlas, hasAtlas ? 1 : 0);
    glUniform2f(boardU_.atlasGrid, static_cast<float>(scene.atlasCols), static_cast<float>(scene.atlasRows));
    if (hasAtlas) {
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, atlasTex_);
        glUniform1i(boardU_.atlas, 0);
    }

    glBindVertexArray(boardVao_);

    // Pass 2: 棋盘背面透射（关深度写 + GL_FRONT 剔除，绘制远侧内壁与透光平底）
    if (isGlass && depthFactor > 0.04F) {
        glDepthMask(GL_FALSE);
        glCullFace(GL_FRONT);
        glUniform1i(boardU_.passMode, 1);
        glDrawArrays(GL_TRIANGLES, 0, boardVertexCount_);
    }

    // Pass 3: 棋盘正面可见面（开深度写 + GL_BACK 剔除，绘制正面侧壁与顶面）
    glDepthMask(GL_TRUE);
    glCullFace(GL_BACK);
    glUniform1i(boardU_.passMode, 0);
    glDrawArrays(GL_TRIANGLES, 0, boardVertexCount_);

    // ─── Pass 4, 5, 6: Instanced 棋子（由远到近排序保证玻璃棋子重叠透射零伪影） ──
    if (!scene.pieces.empty()) {
        const std::size_t count = scene.pieces.size();
        sortOrder_.resize(count);
        std::iota(sortOrder_.begin(), sortOrder_.end(), 0U);
        if (isGlass && depthFactor > 0.04F && count > 1U) {
            std::sort(sortOrder_.begin(), sortOrder_.end(), [&](std::size_t a, std::size_t b) {
                const auto& pa = scene.pieces[a];
                const auto& pb = scene.pieces[b];
                const float ax = (pa.u * 2.0F - 1.0F) * halfW - camPos.x;
                const float ay = pa.lift - camPos.y;
                const float az = (pa.v * 2.0F - 1.0F) * halfH - camPos.z;
                const float bx = (pb.u * 2.0F - 1.0F) * halfW - camPos.x;
                const float by = pb.lift - camPos.y;
                const float bz = (pb.v * 2.0F - 1.0F) * halfH - camPos.z;
                return (ax * ax + ay * ay + az * az) > (bx * bx + by * by + bz * bz);
            });
        }

        instanceScratch_.resize(count * 8U);
        for (std::size_t i = 0; i < count; ++i) {
            const auto& p = scene.pieces[sortOrder_[i]];
            float* dst = instanceScratch_.data() + i * 8U;
            dst[0] = p.u;
            dst[1] = p.v;
            dst[2] = p.lift;
            dst[3] = p.radius * p.scale;
            dst[4] = static_cast<float>(p.side);
            dst[5] = static_cast<float>(p.glyphIndex);
            dst[6] = p.alpha;
            dst[7] = p.selected;
        }
        glBindBuffer(GL_ARRAY_BUFFER, instanceVbo_);
        const std::size_t bytes = instanceScratch_.size() * sizeof(float);
        if (bytes > instanceCapacity_) {
            glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(bytes), instanceScratch_.data(), GL_DYNAMIC_DRAW);
            instanceCapacity_ = bytes;
        } else {
            glBufferSubData(GL_ARRAY_BUFFER, 0, static_cast<GLsizeiptr>(bytes), instanceScratch_.data());
        }

        // Pass 4: 棋子下方彩色透光焦散 / 接触投影（2D 自动隐藏）
        if (depthFactor > 0.04F) {
            glDepthMask(GL_FALSE);
            glDisable(GL_CULL_FACE);
            glUseProgram(shadowProgram_);
            glUniformMatrix4fv(shadowU_.viewProj, 1, GL_FALSE, viewProj.m.data());
            glUniform2f(shadowU_.halfSize, halfW, halfH);
            glUniform1f(shadowU_.depthFactor, depthFactor);
            glUniform1f(shadowU_.isDark, scene.isDarkTheme);
            glUniform1f(shadowU_.isGlass, scene.isGlassTheme);
            glUniform1i(shadowU_.gameKind, scene.gameKind);
            glUniform4fv(shadowU_.themePrimary, 1, scene.themePrimary.data());
            glUniform4fv(shadowU_.redInk, 1, scene.redInk.data());
            glBindVertexArray(shadowVao_);
            glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(count));
        }

        // Pass 5 & 6: 单层闭合 90° 直壁晶体棋子（双 Pass 透射）
        glEnable(GL_CULL_FACE);
        glUseProgram(pieceProgram_);
        glUniformMatrix4fv(pieceU_.viewProj, 1, GL_FALSE, viewProj.m.data());
        glUniform2f(pieceU_.halfSize, halfW, halfH);
        glUniform1f(pieceU_.depthFactor, depthFactor);
        glUniform1f(pieceU_.tiltRad, scene.tiltRad);
        glUniform1i(pieceU_.gameKind, scene.gameKind);
        glUniform1f(pieceU_.isDark, scene.isDarkTheme);
        glUniform1f(pieceU_.isGlass, scene.isGlassTheme);
        glUniform3f(pieceU_.camPos, camPos.x, camPos.y, camPos.z);
        glUniform4fv(pieceU_.pieceLight, 1, scene.pieceLight.data());
        glUniform4fv(pieceU_.pieceLightEdge, 1, scene.pieceLightEdge.data());
        glUniform4fv(pieceU_.pieceDark, 1, scene.pieceDark.data());
        glUniform4fv(pieceU_.pieceDarkEdge, 1, scene.pieceDarkEdge.data());
        glUniform4fv(pieceU_.redInk, 1, scene.redInk.data());
        glUniform4fv(pieceU_.blackInk, 1, scene.blackInk.data());
        glUniform4fv(pieceU_.selectionAccent, 1, scene.selectionAccent.data());
        glUniform4fv(pieceU_.themePrimary, 1, scene.themePrimary.data());
        glUniform4fv(pieceU_.themeSurface, 1, scene.themeSurface.data());
        glUniform4fv(pieceU_.themeOnSurface, 1, scene.themeOnSurface.data());
        glUniform1i(pieceU_.hasAtlas, hasAtlas ? 1 : 0);
        glUniform2f(pieceU_.atlasGrid, static_cast<float>(scene.atlasCols), static_cast<float>(scene.atlasRows));
        if (hasAtlas) {
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, atlasTex_);
            glUniform1i(pieceU_.atlas, 0);
        }

        glBindVertexArray(pieceVao_);

        // Pass 5: 棋子背面透射（关深度写 + GL_FRONT 剔除，绘制内部远壁与透光底轮廓，避开字形；围棋/五子棋不透明实子跳过）
        if (isGlass && depthFactor > 0.04F && scene.gameKind < 2) {
            glDepthMask(GL_FALSE);
            glCullFace(GL_FRONT);
            glUniform1i(pieceU_.passMode, 1);
            glDrawElementsInstanced(GL_TRIANGLES, pieceIndexCount_, GL_UNSIGNED_SHORT, nullptr, static_cast<GLsizei>(count));
        }

        // Pass 6: 棋子正面侧壁与纯平顶面（开深度写 + GL_BACK 剔除）
        glDepthMask(GL_TRUE);
        glCullFace(GL_BACK);
        glUniform1i(pieceU_.passMode, 0);
        glDrawElementsInstanced(GL_TRIANGLES, pieceIndexCount_, GL_UNSIGNED_SHORT, nullptr, static_cast<GLsizei>(count));
    }

    glBindVertexArray(0);
    glBindTexture(GL_TEXTURE_2D, 0);
    glDisable(GL_CULL_FACE);
    glDisable(GL_DEPTH_TEST);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlBoardGameRenderer::destroy() {
    if (causticProgram_) glDeleteProgram(causticProgram_);
    if (boardProgram_) glDeleteProgram(boardProgram_);
    if (shadowProgram_) glDeleteProgram(shadowProgram_);
    if (pieceProgram_) glDeleteProgram(pieceProgram_);
    if (causticVao_) glDeleteVertexArrays(1, &causticVao_);
    if (causticVbo_) glDeleteBuffers(1, &causticVbo_);
    if (boardVao_) glDeleteVertexArrays(1, &boardVao_);
    if (boardVbo_) glDeleteBuffers(1, &boardVbo_);
    if (pieceVao_) glDeleteVertexArrays(1, &pieceVao_);
    if (pieceVbo_) glDeleteBuffers(1, &pieceVbo_);
    if (pieceIbo_) glDeleteBuffers(1, &pieceIbo_);
    if (instanceVbo_) glDeleteBuffers(1, &instanceVbo_);
    if (shadowVao_) glDeleteVertexArrays(1, &shadowVao_);
    if (shadowQuadVbo_) glDeleteBuffers(1, &shadowQuadVbo_);
    if (atlasTex_) glDeleteTextures(1, &atlasTex_);

    causticProgram_ = boardProgram_ = shadowProgram_ = pieceProgram_ = 0;
    causticVao_ = causticVbo_ = 0;
    boardVao_ = boardVbo_ = 0;
    boardVertexCount_ = 0;
    pieceVao_ = pieceVbo_ = pieceIbo_ = instanceVbo_ = 0;
    shadowVao_ = shadowQuadVbo_ = atlasTex_ = 0;
    instanceCapacity_ = 0;
    uploadedAtlasRev_ = 0;
    initialized_ = false;
}

}  // namespace onebox::android
