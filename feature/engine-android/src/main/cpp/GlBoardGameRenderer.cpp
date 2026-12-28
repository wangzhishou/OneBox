#include "GlBoardGameRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstddef>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxBoardGame3D";
constexpr float kPi = 3.14159265358979323846F;
constexpr float kPlinthThickness = 0.14F;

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

// ─── 1. 3D 棋盘顶面着色器：程序木纹 PBR + 解析抗锯齿格线/棋格 + 声波涟漪 + 标记 ─────

constexpr const char* kBoardVert = R"(#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec2 aUv;
uniform mat4 uViewProj;
uniform vec2 uHalfSize;
out vec2 vUv;
out vec3 vWorldPos;
void main() {
    vUv = aUv;
    vec3 world = vec3((aUv.x * 2.0 - 1.0) * uHalfSize.x, 0.0, (aUv.y * 2.0 - 1.0) * uHalfSize.y);
    vWorldPos = world;
    gl_Position = uViewProj * vec4(world, 1.0);
}
)";

constexpr const char* kBoardFrag = R"(#version 300 es
precision highp float;
precision highp int;
in vec2 vUv;
in vec3 vWorldPos;
out vec4 fragColor;

uniform int uGameKind;       // 0=Xiangqi, 1=Chess, 2=Weiqi, 3=Gomoku
uniform int uCols;
uniform int uRows;
uniform float uFlipped;
uniform float uTime;
uniform float uIsDark;
uniform float uWoodStrength;
uniform float uIsGlass;
uniform vec2 uHalfSize;
uniform vec3 uCamPos;

uniform vec4 uSurfacePrimary;
uniform vec4 uSurfaceSecondary;
uniform vec4 uFrameOuter;
uniform vec4 uFrameInnerBevel;
uniform vec4 uGridLine;
uniform vec4 uLastMoveAccent;
uniform vec4 uSelectionAccent;
uniform vec4 uCheckAccent;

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

void main() {
    // 圆角板面裁剪（零锯齿）
    vec2 centered = (vUv - 0.5) * 2.0 * uHalfSize;
    float cornerR = 0.065;
    float boardSdf = roundedBoxSdf(centered, uHalfSize, cornerR);
    float aa = max(fwidth(boardSdf), 0.002);
    float boardAlpha = 1.0 - smoothstep(-aa, aa, boardSdf);
    if (boardAlpha < 0.003) discard;

    // 1. 基础盘面材质（名木 / 玄石 / 素宣 / 琉璃）
    float grain = fbmWood(vUv * vec2(1.0, uGameKind == 1 ? 1.4 : 1.0));
    vec3 baseCol = mix(uSurfacePrimary.rgb, uSurfaceSecondary.rgb, clamp(vUv.x * 0.35 + vUv.y * 0.65, 0.0, 1.0));
    baseCol = mix(baseCol, baseCol * (0.86 + 0.26 * grain), uWoodStrength);

    // 2. 倒角边框与玻璃面板基底（玻璃态三层配方与 2D FrostedGlassPanel 严格同源）
    float frameW = 0.032;
    float frameMask = smoothstep(-frameW - aa, -frameW + aa, boardSdf);
    float bevelBand = exp(-pow((boardSdf + frameW) / 0.010, 2.0));

    vec3 col;
    float glassAlpha = 1.0;
    if (uIsGlass > 0.5) {
        float aspectSq = uHalfSize.x * uHalfSize.x;
        float diag = clamp((vUv.x * aspectSq + vUv.y) / (aspectSq + 1.0), 0.0, 1.0);

        vec3 washCol = diag < 0.5 ? uLastMoveAccent.rgb : uSelectionAccent.rgb;
        float washA = 0.0;
        if (diag <= 0.44) washA = mix(uIsDark > 0.5 ? 0.20 : 0.16, 0.0, diag / 0.44);
        else if (diag >= 0.68) washA = mix(0.0, uIsDark > 0.5 ? 0.16 : 0.15, (diag - 0.68) / 0.32);

        vec3 frostCol = uIsDark > 0.5
            ? mix(vec3(0.1373, 0.1608, 0.2118), vec3(0.0902, 0.1059, 0.1490), vUv.y)
            : vec3(1.0);
        float frostA = mix(uIsDark > 0.5 ? 0.28 : 0.14, uIsDark > 0.5 ? 0.34 : 0.10, vUv.y);

        float sheenA = 0.0;
        if (diag <= 0.36) sheenA = mix(uIsDark > 0.5 ? 0.09 : 0.20, 0.0, diag / 0.36);
        else if (diag >= 0.78) sheenA = mix(0.0, uIsDark > 0.5 ? 0.05 : 0.08, (diag - 0.78) / 0.22);

        // src-over 顺序与 2D drawOutline 一致：wash 最底 -> frost -> sheen
        float aWf = frostA + washA * (1.0 - frostA);
        vec3 pWf = frostCol * frostA + washCol * washA * (1.0 - frostA);
        float aPanel = sheenA + aWf * (1.0 - sheenA);
        vec3 pPanel = vec3(1.0) * sheenA + pWf * (1.0 - sheenA);

        col = pPanel / max(aPanel, 0.0001);
        glassAlpha = aPanel;
    } else {
        col = mix(baseCol, uFrameOuter.rgb * (0.90 + 0.18 * grain), frameMask * 0.92);
        col = mix(col, uFrameInnerBevel.rgb, bevelBand * 0.52);
    }
    float inkMask = 0.0;

    // 3. 国际象棋 8×8 棋格底面（玻璃态直接复用 palette 的 RGBA，与 2D 格子完全同色）
    if (uGameKind == 1) {
        float pad = uIsGlass > 0.5 ? 0.0132 : 0.026;
        vec2 guv = (vUv - pad) / (1.0 - pad * 2.0);
        if (guv.x >= 0.0 && guv.x <= 1.0 && guv.y >= 0.0 && guv.y <= 1.0) {
            vec2 cell = floor(guv * 8.0);
            float parity = mod(cell.x + cell.y, 2.0);
            if (uIsGlass > 0.5) {
                vec4 cellRgba = mix(uSurfacePrimary, uSurfaceSecondary, parity);
                vec3 basePremul = col * glassAlpha;
                float mergedA = cellRgba.a + glassAlpha * (1.0 - cellRgba.a);
                col = (cellRgba.rgb * cellRgba.a + basePremul * (1.0 - cellRgba.a)) / max(mergedA, 0.0001);
                glassAlpha = mergedA;
            } else {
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
    }

    // 4. 光照与玻璃边缘高光（玻璃态不乘实体光照压暗面板色温，保持与 2D 一致）
    vec3 N = normalize(vec3((grain - 0.5) * 0.04 * uWoodStrength, 1.0, (grain - 0.5) * 0.03 * uWoodStrength));
    vec3 L = normalize(vec3(-0.32, 0.88, 0.36));
    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 H = normalize(L + V);
    float diff = 0.86 + 0.16 * max(dot(N, L), 0.0);
    float spec = pow(max(dot(N, H), 0.0), uIsGlass > 0.5 ? 64.0 : 42.0) * (uIsGlass > 0.5 ? 0.08 : (0.09 + 0.07 * uWoodStrength));
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.8) * (uIsGlass > 0.5 ? (uIsDark > 0.5 ? 0.12 : 0.14) : 0.0);
    if (uIsGlass > 0.5) {
        float rimLine = exp(-pow((boardSdf + 0.004) / 0.0025, 2.0));
        float rimA = rimLine * (uIsDark > 0.5 ? 0.30 : 0.50);
        col = mix(col, vec3(1.0), rimA);
        glassAlpha = glassAlpha + rimA * (1.0 - glassAlpha);

        float innerMask = exp(-pow((boardSdf + 0.017) / 0.003, 2.0));
        float innerA = innerMask * (uIsDark > 0.5 ? 0.14 : 0.12);
        col = mix(col, uGridLine.rgb, innerA);
        glassAlpha = glassAlpha + innerA * (1.0 - glassAlpha);

        float glassGlow = spec + fresnel * 0.5;
        col = col + vec3(1.0) * glassGlow;
        glassAlpha = clamp(glassAlpha + glassGlow * 0.5, 0.0, 0.96);
    } else {
        float vig = 1.0 - 0.05 * dot((vUv - 0.5) * 1.4, (vUv - 0.5) * 1.4);
        col = col * diff * vig + vec3(1.0, 0.99, 0.97) * spec;
    }

    // 5. 棋盘格线 / 星位 / 河界刻字（叠在玻璃反光之上，保持高对比锐利清晰）
    if (uGameKind == 1) {
        if (uIsGlass > 0.5) {
            float pad = 0.0132;
            vec2 guv = (vUv - pad) / (1.0 - pad * 2.0);
            float px = max(fwidth(guv.x), 0.0012);
            float borderDist = abs(max(abs(guv.x - 0.5) - 0.5, abs(guv.y - 0.5) - 0.5));
            float chessBorder = 1.0 - smoothstep(px * 0.5, px * 1.3, borderDist);
            col = mix(col, uGridLine.rgb, chessBorder * 0.24);
            inkMask = max(inkMask, chessBorder * 0.24);
        }
    } else if (uGameKind == 0) {
        // 中国象棋 9×10 宋刻双框 + 九宫 + 楚河汉界
        float padX = 0.072;
        float padY = 0.068;
        vec2 guv = (vUv - vec2(padX, padY)) / vec2(1.0 - padX * 2.0, 1.0 - padY * 2.0);
        float px = max(fwidth(guv.x), 0.0012);
        float py = max(fwidth(guv.y), 0.0012);
        float lw = max(px, py) * 1.25;

        float ox = uIsGlass > 0.5 ? 0.0075 : 0.018;
        float oy = uIsGlass > 0.5 ? 0.0075 : 0.016;
        float outerDist = abs(max(abs(guv.x - 0.5) - (0.5 + ox), abs(guv.y - 0.5) - (0.5 + oy)));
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

        inkMask = clamp(max(max(lineH, lineV), max(outerLine, palace)), 0.0, 1.0);
        col = mix(col, uGridLine.rgb, inkMask * uGridLine.a);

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
                inkMask = max(inkMask, riverInk * 0.75);
            }
        }
    } else {
        // 围棋 / 五子棋 N×N 交点盘
        float pad = 0.052;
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
        inkMask = clamp(max(lineMask, starMask), 0.0, 1.0);
        col = mix(col, uGridLine.rgb, inkMask * uGridLine.a);
    }

    // 6. 五子连珠金丝光脉
    if (uWinActive > 0.5) {
        float dWin = segDist(vUv, uWinLine.xy, uWinLine.zw);
        float beam = clamp(exp(-pow(dWin / 0.011, 2.0)) * 0.85 + exp(-pow(dWin / 0.028, 2.0)) * 0.35, 0.0, 1.0);
        col = mix(col, uLastMoveAccent.rgb * 1.20, beam);
        inkMask = max(inkMask, beam);
    }

    // 7. 触盘声波涟漪 / 将军警示波
    for (int i = 0; i < 4; ++i) {
        vec4 rip = uRipples[i];
        if (rip.z < 0.0 || rip.z > 0.95) continue;
        float t = rip.z / 0.95;
        float radius = 0.025 + t * 0.22;
        float dist = abs(length((vUv - rip.xy) * vec2(uHalfSize.x / uHalfSize.y, 1.0)) - radius);
        float ring = exp(-pow(dist / (0.008 + t * 0.012), 2.0));
        float fade = (1.0 - t) * (1.0 - t) * smoothstep(0.0, 0.05, t);
        vec3 ripCol = rip.w > 0.5 ? uCheckAccent.rgb : uLastMoveAccent.rgb;
        float ripAmt = clamp(ring * fade * 0.72, 0.0, 0.85);
        col = mix(col, ripCol * 1.15, ripAmt);
        inkMask = max(inkMask, ripAmt);
    }

    float finalAlpha = boardAlpha * (uIsGlass > 0.5
        ? clamp(max(glassAlpha, inkMask * 0.80), 0.06, 0.96)
        : 1.0);
    fragColor = vec4(clamp(col, 0.0, 1.0), finalAlpha);
}
)";

// ─── 2. 3D 棋盘侧壁木墩着色器（3D 桌台视角展现真实厚度） ────────────────────────

constexpr const char* kPlinthSideVert = R"(#version 300 es
precision highp float;
layout(location = 0) in vec2 aCornerSign; // (±1, ±1) 象限符号
layout(location = 1) in vec2 aArcNormal;  // (cos, sin) 单位法线
layout(location = 2) in float aY;         // 高度 (-0.002 or -kPlinthThickness)
uniform mat4 uViewProj;
uniform vec2 uHalfSize;
uniform float uCornerR;
out vec3 vNormal;
out vec3 vWorldPos;
void main() {
    vec2 inner = max(uHalfSize - vec2(uCornerR), vec2(0.01));
    vec2 xz = aCornerSign * inner + aArcNormal * uCornerR;
    vec3 world = vec3(xz.x, aY, xz.y);
    vNormal = vec3(aArcNormal.x, 0.0, aArcNormal.y);
    vWorldPos = world;
    gl_Position = uViewProj * vec4(world, 1.0);
}
)";

constexpr const char* kPlinthSideFrag = R"(#version 300 es
precision highp float;
in vec3 vNormal;
in vec3 vWorldPos;
out vec4 fragColor;
uniform vec4 uFrameOuter;
uniform float uIsGlass;
void main() {
    vec3 N = normalize(vNormal);
    vec3 L = normalize(vec3(-0.32, 0.88, 0.36));
    float diff = 0.48 + 0.45 * max(dot(N, L), 0.0);
    float heightShade = clamp((vWorldPos.y + 0.14) / 0.14, 0.0, 1.0);
    if (uIsGlass > 0.5) {
        // 玻璃侧壁是亮折射薄边，不画暗灰实体墩，避免浅色背景上出现一圈灰框
        vec3 glassSide = mix(uFrameOuter.rgb, vec3(1.0), 0.55) * (0.88 + 0.12 * diff) * (0.90 + 0.10 * heightShade);
        fragColor = vec4(glassSide, 0.22);
        return;
    }
    vec3 col = uFrameOuter.rgb * diff * (0.68 + 0.32 * heightShade);
    fragColor = vec4(col, 1.0);
}
)";

// ─── 3. Instanced 接触阴影着色器（棋子越离盘，投影越向右下扩散变柔） ──────────────

constexpr const char* kShadowVert = R"(#version 300 es
precision highp float;
layout(location = 0) in vec2 aCorner;
// Per-instance: iPosLiftScale = (u, v, lift, radius), iMeta = (side, glyph, alpha, selected)
layout(location = 1) in vec4 iPosLiftRadius;
layout(location = 2) in vec4 iMeta;
uniform mat4 uViewProj;
uniform vec2 uHalfSize;
out vec2 vLocal;
out float vAlpha;
out float vLift;
void main() {
    float r = iPosLiftRadius.w * (1.24 + iPosLiftRadius.z * 1.4);
    float cx = (iPosLiftRadius.x * 2.0 - 1.0) * uHalfSize.x + 0.018 + iPosLiftRadius.z * 0.24;
    float cz = (iPosLiftRadius.y * 2.0 - 1.0) * uHalfSize.y + 0.026 + iPosLiftRadius.z * 0.30;
    vec3 world = vec3(cx + aCorner.x * r * 2.0, 0.0025, cz + aCorner.y * r * 2.0);
    vLocal = aCorner * 2.0;
    vAlpha = iMeta.z;
    vLift = iPosLiftRadius.z;
    gl_Position = uViewProj * vec4(world, 1.0);
}
)";

constexpr const char* kShadowFrag = R"(#version 300 es
precision highp float;
in vec2 vLocal;
in float vAlpha;
in float vLift;
out vec4 fragColor;
void main() {
    float d2 = dot(vLocal, vLocal);
    if (d2 > 1.0) discard;
    float tight = exp(-d2 * 6.5) * 0.36;
    float soft = exp(-d2 * 2.4) * 0.24;
    float fade = (1.0 - smoothstep(0.65, 1.0, d2)) * clamp(1.0 - vLift * 1.2, 0.38, 1.0);
    float a = (tight + soft) * fade * vAlpha;
    if (a < 0.004) discard;
    fragColor = vec4(0.05, 0.04, 0.03, a);
}
)";

// ─── 4. Instanced 3D 雕塑棋子 PBR 着色器（云子/蛤石 · 双圈楷书木雕 · Staunton 浮雕）──

constexpr const char* kPieceVert = R"(#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec3 aPos;    // unit radius 1.0, height 0..1
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aTopUv;  // 0..1 planar UV on top crown

layout(location = 3) in vec4 iPosLiftRadius; // x=u, y=v, z=lift, w=worldRadius
layout(location = 4) in vec4 iMeta;          // x=side(0/1), y=glyphIndex, z=alpha, w=selected

uniform mat4 uViewProj;
uniform vec2 uHalfSize;
uniform int uGameKind;

out vec3 vNormal;
out vec3 vWorldPos;
out vec2 vTopUv;
out float vSide;
out float vGlyph;
out float vAlpha;
out float vSelected;
out float vHeightFrac;

void main() {
    float r = iPosLiftRadius.w * (1.0 + iMeta.w * 0.06);
    float hScale = (uGameKind == 2 || uGameKind == 3) ? (r * 0.56) : (uGameKind == 0 ? (r * 0.44) : (r * 0.52));
    vec3 local = vec3(aPos.x * r, aPos.y * hScale, aPos.z * r);
    float cx = (iPosLiftRadius.x * 2.0 - 1.0) * uHalfSize.x;
    float cz = (iPosLiftRadius.y * 2.0 - 1.0) * uHalfSize.y;
    vec3 world = vec3(cx, iPosLiftRadius.z + 0.003, cz) + local;

    // 正确缩放法线
    vec3 n = normalize(vec3(aNormal.x / max(r, 1e-4), aNormal.y / max(hScale, 1e-4), aNormal.z / max(r, 1e-4)));
    vNormal = n;
    vWorldPos = world;
    vTopUv = aTopUv;
    vSide = iMeta.x;
    vGlyph = iMeta.y;
    vAlpha = iMeta.z;
    vSelected = iMeta.w;
    vHeightFrac = aPos.y;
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

out vec4 fragColor;

uniform int uGameKind;
uniform vec3 uCamPos;
uniform vec4 uPieceLight;
uniform vec4 uPieceLightEdge;
uniform vec4 uPieceDark;
uniform vec4 uPieceDarkEdge;
uniform vec4 uRedInk;
uniform vec4 uBlackInk;
uniform vec4 uSelectionAccent;
uniform sampler2D uAtlas;
uniform int uHasAtlas;
uniform vec2 uAtlasGrid;

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 34.12);
    return fract(p.x * p.y);
}

void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 L = normalize(vec3(-0.34, 0.88, 0.34));
    vec3 H = normalize(L + V);

    vec2 centered = (vTopUv - 0.5) * 2.0;
    float radial = length(centered);
    float isTop = smoothstep(0.55, 0.90, vHeightFrac);

    vec3 albedo = uPieceLight.rgb;
    float specPow = 48.0;
    float specStrength = 0.28;

    if (uGameKind == 2 || uGameKind == 3) {
        // 围棋/五子棋：云子磨砂黑玉(边缘隐现翠绿次表面) × 蛤碁石象牙白(同心贝纹)
        bool isBlack = vSide < 0.5;
        if (isBlack) {
            albedo = mix(uPieceDark.rgb, uPieceDarkEdge.rgb, pow(radial, 2.2) * 0.35);
            // 云南云子特有的极微弱墨翠边缘透光
            float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
            albedo += vec3(0.05, 0.16, 0.13) * fresnel * (uGameKind == 2 ? 0.55 : 0.18);
            specPow = (uGameKind == 3) ? 84.0 : 38.0;
            specStrength = (uGameKind == 3) ? 0.42 : 0.22;
        } else {
            // 蛤碁石极细腻同心贝纹
            float shellStripe = sin(centered.x * 38.0 + sin(centered.y * 8.0) * 1.4) * 0.5 + 0.5;
            albedo = mix(uPieceLight.rgb, uPieceLightEdge.rgb, shellStripe * 0.07 + radial * radial * 0.12);
            specPow = 54.0;
            specStrength = 0.34;
        }
    } else if (uGameKind == 0) {
        // 中国象棋：车旋木胎 + 双圈刻槽 + 楷书凹雕填漆
        bool isRed = vSide < 0.5;
        vec3 inkCol = isRed ? uRedInk.rgb : uBlackInk.rgb;
        float woodGrain = sin(centered.y * 26.0 + hash21(floor(centered * 18.0)) * 0.4) * 0.5 + 0.5;
        albedo = mix(uPieceLight.rgb, uPieceLightEdge.rgb, woodGrain * 0.10 + (1.0 - isTop) * 0.28);

        if (isTop > 0.1) {
            float aa = max(fwidth(radial), 0.012);
            float ring1 = 1.0 - smoothstep(0.025, 0.025 + aa, abs(radial - 0.81));
            float ring2 = 1.0 - smoothstep(0.012, 0.012 + aa, abs(radial - 0.72));
            float rings = max(ring1 * 0.82, ring2 * 0.40) * isTop;
            albedo = mix(albedo, inkCol, rings);

            if (uHasAtlas > 0 && vGlyph >= 0.0 && radial < 0.70) {
                float ac = mod(floor(vGlyph + 0.5), uAtlasGrid.x);
                float ar = floor(floor(vGlyph + 0.5) / uAtlasGrid.x);
                vec2 glyphUv = (centered / 1.32) * 0.5 + 0.5;
                if (glyphUv.x > 0.01 && glyphUv.x < 0.99 && glyphUv.y > 0.01 && glyphUv.y < 0.99) {
                    vec2 auv = (vec2(ac, ar) + glyphUv) / uAtlasGrid;
                    float gCenter = texture(uAtlas, auv).a;
                    float gUp = texture(uAtlas, auv - vec2(0.0, 0.0025)).a;
                    // 凹雕高光沿（模拟刻刀凹槽底部受光）
                    float bevelGlow = clamp(gUp - gCenter, 0.0, 1.0) * 0.32;
                    albedo = mix(albedo + vec3(bevelGlow), inkCol, gCenter * isTop);
                }
            }
        }
        specPow = 32.0;
        specStrength = 0.20;
    } else {
        // 国际象棋：象牙/乌木雕塑浮雕棋章（2.5D/3D 双视角高辨识度）
        bool isWhite = vSide < 0.5;
        vec3 baseDisc = isWhite ? uPieceLight.rgb : uPieceDark.rgb;
        vec3 rimDisc = isWhite ? uPieceLightEdge.rgb : uPieceDarkEdge.rgb;
        albedo = mix(baseDisc, rimDisc, (1.0 - isTop) * 0.35 + radial * radial * 0.18);
        // 优雅金属感内倒角细环
        float aa = max(fwidth(radial), 0.012);
        float innerRim = (1.0 - smoothstep(0.018, 0.018 + aa, abs(radial - 0.85))) * isTop;
        albedo = mix(albedo, isWhite ? vec3(0.76, 0.65, 0.48) : vec3(0.78, 0.67, 0.49), innerRim * 0.55);

        if (uHasAtlas > 0 && vGlyph >= 0.0 && isTop > 0.1 && radial < 0.82) {
            float ac = mod(floor(vGlyph + 0.5), uAtlasGrid.x);
            float ar = floor(floor(vGlyph + 0.5) / uAtlasGrid.x);
            vec2 glyphUv = (centered / 1.56) * 0.5 + 0.5;
            if (glyphUv.x > 0.01 && glyphUv.x < 0.99 && glyphUv.y > 0.01 && glyphUv.y < 0.99) {
                vec2 auv = (vec2(ac, ar) + glyphUv) / uAtlasGrid;
                vec4 tex = texture(uAtlas, auv);
                // Android Bitmap(ARGB_8888) 为预乘 Alpha，直接按预乘公式混合以消除深色棋子上的抗锯齿暗圈
                albedo = albedo * (1.0 - tex.a * isTop) + tex.rgb * isTop;
            }
        }
        specPow = 44.0;
        specStrength = isWhite ? 0.30 : 0.34;
    }

    // 统一 PBR 光照 + 底部 AO + 选中态微光晕（清朗自然光）
    float diff = 0.68 + 0.36 * max(dot(N, L), 0.0);
    float spec = pow(max(dot(N, H), 0.0), specPow) * specStrength;
    float rim = pow(1.0 - max(dot(N, V), 0.0), 3.2) * 0.16;
    float ao = 0.78 + 0.22 * smoothstep(0.0, 0.45, vHeightFrac);

    vec3 color = albedo * diff * ao + vec3(1.0, 0.98, 0.94) * (spec + rim);
    if (vSelected > 0.5) {
        color = mix(color, uSelectionAccent.rgb * 1.15, rim * 1.6 + 0.08);
    }
    fragColor = vec4(clamp(color, 0.0, 1.0), vAlpha);
}
)";

Mat4 buildBoardCamera(const BoardGame3DScene& scene, float viewportAspect) {
    const float halfW = scene.boardAspect;
    const float halfH = 1.0F;
    const float fovRad = 34.0F * (kPi / 180.0F);
    const float tanHalfFov = std::tan(fovRad * 0.5F);
    // 2.5D 贴边最大化棋盘可视面积，3D 倾斜时自动后退防前缘裁切
    const float margin = 1.012F;
    const float distH = (halfH * margin) / tanHalfFov;
    const float distW = (halfW * margin) / (tanHalfFov * std::max(viewportAspect, 0.35F));
    const float dist = std::max(distH, distW) * (1.0F + scene.tiltRad * 0.28F);

    const float tilt = std::clamp(scene.tiltRad, 0.001F, 0.72F);
    const float camY = std::cos(tilt) * dist;
    const float horiz = std::sin(tilt) * dist;
    const float camX = std::sin(scene.yawRad) * horiz;
    const float camZ = std::cos(scene.yawRad) * horiz;

    const Vec3 eye{camX, camY, camZ};
    const Vec3 target{0.0F, -0.02F, 0.0F};
    const Vec3 up{0.0F, 0.0F, -1.0F};
    const Mat4 view = Mat4::lookAt(eye, target, tilt < 0.08F ? up : Vec3{0.0F, 1.0F, 0.0F});
    const Mat4 proj = Mat4::perspective(fovRad, std::max(viewportAspect, 0.35F), 0.2F, 40.0F);
    return proj * view;
}

Vec3 computeCamPos(const BoardGame3DScene& scene, float viewportAspect) {
    const float halfW = scene.boardAspect;
    const float halfH = 1.0F;
    const float fovRad = 34.0F * (kPi / 180.0F);
    const float tanHalfFov = std::tan(fovRad * 0.5F);
    const float margin = 1.012F;
    const float distH = (halfH * margin) / tanHalfFov;
    const float distW = (halfW * margin) / (tanHalfFov * std::max(viewportAspect, 0.35F));
    const float dist = std::max(distH, distW) * (1.0F + scene.tiltRad * 0.28F);
    const float tilt = std::clamp(scene.tiltRad, 0.001F, 0.72F);
    const float horiz = std::sin(tilt) * dist;
    return {std::sin(scene.yawRad) * horiz, std::cos(tilt) * dist, std::cos(scene.yawRad) * horiz};
}

}  // namespace

GlBoardGameRenderer::~GlBoardGameRenderer() {
    destroy();
}

bool GlBoardGameRenderer::ensureResources() {
    if (initialized_) return true;
    boardProgram_ = linkProgram(kBoardVert, kBoardFrag);
    plinthSideProgram_ = linkProgram(kPlinthSideVert, kPlinthSideFrag);
    shadowProgram_ = linkProgram(kShadowVert, kShadowFrag);
    pieceProgram_ = linkProgram(kPieceVert, kPieceFrag);
    if (!boardProgram_ || !plinthSideProgram_ || !shadowProgram_ || !pieceProgram_) {
        destroy();
        return false;
    }

    buildPlinthMesh();
    buildPieceMesh();
    cacheUniforms();

    // Shadow quad VAO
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

void GlBoardGameRenderer::buildPlinthMesh() {
    const float topQuad[] = {
        0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 1.0F,
        1.0F, 0.0F, 1.0F, 1.0F, 0.0F, 1.0F,
    };
    glGenVertexArrays(1, &boardVao_);
    glGenBuffers(1, &boardVbo_);
    glBindVertexArray(boardVao_);
    glBindBuffer(GL_ARRAY_BUFFER, boardVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(topQuad), topQuad, GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glBindVertexArray(0);

    // 参数化圆角木墩侧壁：在顶点着色器中按真实 uHalfSize + 等半径 uCornerR 展开，保证任何宽高比（如象棋 9:10）四角均为正圆贴合
    const float t = -kPlinthThickness;
    constexpr int kCornerSteps = 8;
    struct SkirtPt { float sx; float sz; float nx; float nz; };
    std::vector<SkirtPt> ring;
    ring.reserve(kCornerSteps * 4 + 4);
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
    std::vector<float> sides;
    sides.reserve(ring.size() * 6 * 5);
    for (std::size_t i = 0; i < ring.size(); ++i) {
        const auto& p0 = ring[i];
        const auto& p1 = ring[(i + 1) % ring.size()];
        auto pushV = [&](const SkirtPt& p, float y) {
            sides.push_back(p.sx); sides.push_back(p.sz);
            sides.push_back(p.nx); sides.push_back(p.nz);
            sides.push_back(y);
        };
        pushV(p0, -0.002F);
        pushV(p1, -0.002F);
        pushV(p0, t);
        pushV(p1, -0.002F);
        pushV(p1, t);
        pushV(p0, t);
    }
    sideVertexCount_ = static_cast<GLsizei>(sides.size() / 5);
    glGenVertexArrays(1, &sideVao_);
    glGenBuffers(1, &sideVbo_);
    glBindVertexArray(sideVao_);
    glBindBuffer(GL_ARRAY_BUFFER, sideVbo_);
    glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(sides.size() * sizeof(float)), sides.data(), GL_STATIC_DRAW);
    const GLsizei sStride = 5 * sizeof(float);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, sStride, nullptr);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, sStride, reinterpret_cast<void*>(2 * sizeof(float)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 1, GL_FLOAT, GL_FALSE, sStride, reinterpret_cast<void*>(4 * sizeof(float)));
    glBindVertexArray(0);
}

void GlBoardGameRenderer::cacheUniforms() {
    sideU_.viewProj = glGetUniformLocation(plinthSideProgram_, "uViewProj");
    sideU_.halfSize = glGetUniformLocation(plinthSideProgram_, "uHalfSize");
    sideU_.cornerR = glGetUniformLocation(plinthSideProgram_, "uCornerR");
    sideU_.frameOuter = glGetUniformLocation(plinthSideProgram_, "uFrameOuter");
    sideU_.isGlass = glGetUniformLocation(plinthSideProgram_, "uIsGlass");

    boardU_.viewProj = glGetUniformLocation(boardProgram_, "uViewProj");
    boardU_.halfSize = glGetUniformLocation(boardProgram_, "uHalfSize");
    boardU_.camPos = glGetUniformLocation(boardProgram_, "uCamPos");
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
    boardU_.ripples = glGetUniformLocation(boardProgram_, "uRipples");
    boardU_.winLine = glGetUniformLocation(boardProgram_, "uWinLine");
    boardU_.winActive = glGetUniformLocation(boardProgram_, "uWinActive");
    boardU_.hasAtlas = glGetUniformLocation(boardProgram_, "uHasAtlas");
    boardU_.atlasGrid = glGetUniformLocation(boardProgram_, "uAtlasGrid");
    boardU_.atlas = glGetUniformLocation(boardProgram_, "uAtlas");

    shadowU_.viewProj = glGetUniformLocation(shadowProgram_, "uViewProj");
    shadowU_.halfSize = glGetUniformLocation(shadowProgram_, "uHalfSize");

    pieceU_.viewProj = glGetUniformLocation(pieceProgram_, "uViewProj");
    pieceU_.halfSize = glGetUniformLocation(pieceProgram_, "uHalfSize");
    pieceU_.gameKind = glGetUniformLocation(pieceProgram_, "uGameKind");
    pieceU_.camPos = glGetUniformLocation(pieceProgram_, "uCamPos");
    pieceU_.pieceLight = glGetUniformLocation(pieceProgram_, "uPieceLight");
    pieceU_.pieceLightEdge = glGetUniformLocation(pieceProgram_, "uPieceLightEdge");
    pieceU_.pieceDark = glGetUniformLocation(pieceProgram_, "uPieceDark");
    pieceU_.pieceDarkEdge = glGetUniformLocation(pieceProgram_, "uPieceDarkEdge");
    pieceU_.redInk = glGetUniformLocation(pieceProgram_, "uRedInk");
    pieceU_.blackInk = glGetUniformLocation(pieceProgram_, "uBlackInk");
    pieceU_.selectionAccent = glGetUniformLocation(pieceProgram_, "uSelectionAccent");
    pieceU_.hasAtlas = glGetUniformLocation(pieceProgram_, "uHasAtlas");
    pieceU_.atlasGrid = glGetUniformLocation(pieceProgram_, "uAtlasGrid");
    pieceU_.atlas = glGetUniformLocation(pieceProgram_, "uAtlas");
}

void GlBoardGameRenderer::buildPieceMesh() {
    // 优雅的车旋雕塑棋子网格（底部圆润收口 + 饱满侧壁 + 微弧顶冠）
    constexpr int kSegs = 28;
    struct Ring {
        float r;
        float y;
        float nr;
        float ny;
    };
    constexpr std::array<Ring, 7> kProfile{{
        {0.82F, 0.00F, 0.55F, -0.83F},
        {0.97F, 0.18F, 0.96F, -0.28F},
        {1.00F, 0.48F, 1.00F,  0.00F},
        {0.95F, 0.78F, 0.85F,  0.53F},
        {0.82F, 0.94F, 0.42F,  0.91F},
        {0.46F, 0.99F, 0.14F,  0.99F},
        {0.00F, 1.00F, 0.00F,  1.00F},
    }};

    std::vector<float> verts;
    std::vector<std::uint16_t> indices;
    const int ringCount = static_cast<int>(kProfile.size());
    verts.reserve(static_cast<std::size_t>(ringCount * (kSegs + 1) * 8));

    for (int ri = 0; ri < ringCount; ++ri) {
        const auto& ring = kProfile[static_cast<std::size_t>(ri)];
        for (int si = 0; si <= kSegs; ++si) {
            const float ang = (static_cast<float>(si) / static_cast<float>(kSegs)) * 2.0F * kPi;
            const float ca = std::cos(ang);
            const float sa = std::sin(ang);
            const float px = ring.r * ca;
            const float pz = ring.r * sa;
            verts.push_back(px);
            verts.push_back(ring.y);
            verts.push_back(pz);
            verts.push_back(ring.nr * ca);
            verts.push_back(ring.ny);
            verts.push_back(ring.nr * sa);
            verts.push_back(px * 0.5F + 0.5F);
            verts.push_back(pz * 0.5F + 0.5F);
        }
    }

    const int stride = kSegs + 1;
    for (int ri = 0; ri < ringCount - 1; ++ri) {
        for (int si = 0; si < kSegs; ++si) {
            const auto i0 = static_cast<std::uint16_t>(ri * stride + si);
            const auto i1 = static_cast<std::uint16_t>(i0 + 1);
            const auto i2 = static_cast<std::uint16_t>((ri + 1) * stride + si);
            const auto i3 = static_cast<std::uint16_t>(i2 + 1);
            indices.push_back(i0);
            indices.push_back(i1);
            indices.push_back(i2);
            indices.push_back(i1);
            indices.push_back(i3);
            indices.push_back(i2);
        }
    }
    pieceIndexCount_ = static_cast<GLsizei>(indices.size());

    glGenVertexArrays(1, &pieceVao_);
    glGenBuffers(1, &pieceVbo_);
    glGenBuffers(1, &pieceIbo_);
    glGenBuffers(1, &instanceVbo_);

    glBindVertexArray(pieceVao_);
    glBindBuffer(GL_ARRAY_BUFFER, pieceVbo_);
    glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(verts.size() * sizeof(float)), verts.data(), GL_STATIC_DRAW);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, pieceIbo_);
    glBufferData(GL_ELEMENT_ARRAY_BUFFER, static_cast<GLsizeiptr>(indices.size() * sizeof(std::uint16_t)), indices.data(), GL_STATIC_DRAW);

    const GLsizei vStride = 8 * sizeof(float);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, vStride, nullptr);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<void*>(3 * sizeof(float)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 2, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<void*>(6 * sizeof(float)));

    glBindBuffer(GL_ARRAY_BUFFER, instanceVbo_);
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 4, GL_FLOAT, GL_FALSE, 8 * sizeof(float), nullptr);
    glVertexAttribDivisor(3, 1);
    glEnableVertexAttribArray(4);
    glVertexAttribPointer(4, 4, GL_FLOAT, GL_FALSE, 8 * sizeof(float), reinterpret_cast<void*>(4 * sizeof(float)));
    glVertexAttribDivisor(4, 1);
    glBindVertexArray(0);
}

void GlBoardGameRenderer::ensureAtlasTexture(const BoardGame3DScene& scene) {
    if (scene.atlasRevision == uploadedAtlasRev_ || scene.atlasWidth <= 0 || scene.atlasHeight <= 0 || scene.atlasRgba.empty()) {
        return;
    }
    if (!atlasTex_) {
        glGenTextures(1, &atlasTex_);
    }
    glBindTexture(GL_TEXTURE_2D, atlasTex_);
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
    glEnable(GL_DEPTH_TEST);
    glDepthFunc(GL_LEQUAL);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    glClear(GL_DEPTH_BUFFER_BIT);

    const float aspect = static_cast<float>(width) / static_cast<float>(height);
    const Mat4 viewProj = buildBoardCamera(scene, aspect);
    const Vec3 camPos = computeCamPos(scene, aspect);
    const float halfW = scene.boardAspect;
    const float halfH = 1.0F;

    // 1. 棋盘木墩侧壁（当有俯角时展现立体器物厚度，等半径正圆四角零缝隙）
    if (scene.tiltRad > 0.02F) {
        glUseProgram(plinthSideProgram_);
        glUniformMatrix4fv(sideU_.viewProj, 1, GL_FALSE, viewProj.m.data());
        glUniform2f(sideU_.halfSize, halfW, halfH);
        glUniform1f(sideU_.cornerR, 0.064F);
        glUniform4fv(sideU_.frameOuter, 1, scene.frameOuter.data());
        glUniform1f(sideU_.isGlass, scene.isGlassTheme);
        glBindVertexArray(sideVao_);
        glDrawArrays(GL_TRIANGLES, 0, sideVertexCount_);
    }

    // 2. 棋盘顶面（程序 PBR 木纹 + 网格 + 涟漪）
    glUseProgram(boardProgram_);
    glUniformMatrix4fv(boardU_.viewProj, 1, GL_FALSE, viewProj.m.data());
    glUniform2f(boardU_.halfSize, halfW, halfH);
    glUniform3f(boardU_.camPos, camPos.x, camPos.y, camPos.z);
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
    glDrawArrays(GL_TRIANGLES, 0, 6);

    // 3. 批量上传棋子实例数据（一次上传，阴影 + 棋子两次 Instanced 绘制复用）
    if (!scene.pieces.empty()) {
        const std::size_t count = scene.pieces.size();
        instanceScratch_.resize(count * 8U);
        for (std::size_t i = 0; i < count; ++i) {
            const auto& p = scene.pieces[i];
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

        // 3a. 接触阴影 Pass
        glDepthMask(GL_FALSE);
        glUseProgram(shadowProgram_);
        glUniformMatrix4fv(shadowU_.viewProj, 1, GL_FALSE, viewProj.m.data());
        glUniform2f(shadowU_.halfSize, halfW, halfH);
        glBindVertexArray(shadowVao_);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(count));
        glDepthMask(GL_TRUE);

        // 3b. 3D 雕塑棋子 Pass
        glUseProgram(pieceProgram_);
        glUniformMatrix4fv(pieceU_.viewProj, 1, GL_FALSE, viewProj.m.data());
        glUniform2f(pieceU_.halfSize, halfW, halfH);
        glUniform1i(pieceU_.gameKind, scene.gameKind);
        glUniform3f(pieceU_.camPos, camPos.x, camPos.y, camPos.z);
        glUniform4fv(pieceU_.pieceLight, 1, scene.pieceLight.data());
        glUniform4fv(pieceU_.pieceLightEdge, 1, scene.pieceLightEdge.data());
        glUniform4fv(pieceU_.pieceDark, 1, scene.pieceDark.data());
        glUniform4fv(pieceU_.pieceDarkEdge, 1, scene.pieceDarkEdge.data());
        glUniform4fv(pieceU_.redInk, 1, scene.redInk.data());
        glUniform4fv(pieceU_.blackInk, 1, scene.blackInk.data());
        glUniform4fv(pieceU_.selectionAccent, 1, scene.selectionAccent.data());
        glUniform1i(pieceU_.hasAtlas, hasAtlas ? 1 : 0);
        glUniform2f(pieceU_.atlasGrid, static_cast<float>(scene.atlasCols), static_cast<float>(scene.atlasRows));
        if (hasAtlas) {
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, atlasTex_);
            glUniform1i(pieceU_.atlas, 0);
        }

        glBindVertexArray(pieceVao_);
        glDrawElementsInstanced(GL_TRIANGLES, pieceIndexCount_, GL_UNSIGNED_SHORT, nullptr, static_cast<GLsizei>(count));
    }

    glBindVertexArray(0);
    glDisable(GL_DEPTH_TEST);
}

void GlBoardGameRenderer::destroy() {
    if (boardProgram_) glDeleteProgram(boardProgram_);
    if (plinthSideProgram_) glDeleteProgram(plinthSideProgram_);
    if (shadowProgram_) glDeleteProgram(shadowProgram_);
    if (pieceProgram_) glDeleteProgram(pieceProgram_);
    if (boardVao_) glDeleteVertexArrays(1, &boardVao_);
    if (boardVbo_) glDeleteBuffers(1, &boardVbo_);
    if (sideVao_) glDeleteVertexArrays(1, &sideVao_);
    if (sideVbo_) glDeleteBuffers(1, &sideVbo_);
    if (pieceVao_) glDeleteVertexArrays(1, &pieceVao_);
    if (pieceVbo_) glDeleteBuffers(1, &pieceVbo_);
    if (pieceIbo_) glDeleteBuffers(1, &pieceIbo_);
    if (instanceVbo_) glDeleteBuffers(1, &instanceVbo_);
    if (shadowVao_) glDeleteVertexArrays(1, &shadowVao_);
    if (shadowQuadVbo_) glDeleteBuffers(1, &shadowQuadVbo_);
    if (atlasTex_) glDeleteTextures(1, &atlasTex_);

    boardProgram_ = plinthSideProgram_ = shadowProgram_ = pieceProgram_ = 0;
    boardVao_ = boardVbo_ = sideVao_ = sideVbo_ = 0;
    pieceVao_ = pieceVbo_ = pieceIbo_ = instanceVbo_ = 0;
    shadowVao_ = shadowQuadVbo_ = atlasTex_ = 0;
    instanceCapacity_ = 0;
    uploadedAtlasRev_ = 0;
    initialized_ = false;
}

}  // namespace onebox::android
