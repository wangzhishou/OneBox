#include "GlPinball3DRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxPinball3D";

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
    GLuint program = glCreateProgram();
    glAttachShader(program, v);
    glAttachShader(program, f);
    glLinkProgram(program);
    glDeleteShader(v);
    glDeleteShader(f);
    GLint ok = 0;
    glGetProgramiv(program, GL_LINK_STATUS, &ok);
    if (!ok) {
        char log[1024]{};
        glGetProgramInfoLog(program, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Program link error: %s", log);
        glDeleteProgram(program);
        return 0;
    }
    return program;
}

// ─── 1. 全屏透底光学台面与场域反馈 Pass（支持 2D/2.5D/3D 精确单应透视逆映射）───

constexpr const char* kFullscreenVert = R"(#version 300 es
precision highp float;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0)
             : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

constexpr const char* kStageFrag = R"(#version 300 es
precision highp float;

out vec4 fragColor;

uniform vec2 uResolution;
uniform vec4 uTransform;       // originPxX, originPxY, pxPerUnit, worldWidth
uniform vec4 uBoundsY;         // worldMinY, worldMaxY, overlayDim, isDark
uniform vec4 uView;            // persp, relief, fullBleed, 0
uniform vec2 uShake;
uniform vec4 uParams0;         // time, comboIntensity, dangerPulse, winProgress
uniform vec4 uPrimary;
uniform vec4 uOnPrimary;
uniform vec4 uOnTertiary;
uniform vec4 uOnNeutral;
uniform vec4 uErrorInk;
uniform int uRippleCount;
uniform vec4 uRipples[8];      // x, y, age, kind

void addLayer(inout vec3 premulRgb, inout float alpha, vec3 col, float a) {
    a = clamp(a, 0.0, 1.0);
    if (a <= 0.001) return;
    premulRgb = col * a + premulRgb * (1.0 - a);
    alpha = a + alpha * (1.0 - a);
}

float sdRoundRect(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    float originX = uTransform.x;
    float originY = uTransform.y;
    float pxPerUnit = max(uTransform.z, 0.001);
    float worldW = uTransform.w;
    float minY = uBoundsY.x;
    float maxY = uBoundsY.y;
    float overlayDim = uBoundsY.z;
    float isDark = uBoundsY.w;
    float persp = clamp(uView.x, 0.0, 1.0);
    float fullBleed = uView.z;

    float time = uParams0.x;
    float combo = uParams0.y;
    float danger = uParams0.z;
    float winProg = uParams0.w;

    // 精确可逆单应透视反算：将屏幕像素精确映回台面世界坐标 w
    vec2 topDownPx = vec2(gl_FragCoord.x, uResolution.y - gl_FragCoord.y);
    float spanY = max(1.0, maxY - minY);
    float k = persp * 0.36;
    float scaleY = 1.0 + k * 0.22;
    float baseCenterX = originX + worldW * 0.5 * pxPerUnit;
    float baseBottomY = originY + maxY * pxPerUnit;
    float Hpx = spanY * pxPerUnit;

    float t = (baseBottomY - topDownPx.y) / max(Hpx * scaleY, 1.0);
    float denom = 1.0 - k * t;
    vec2 w;
    float W = 1.0;
    if (denom <= 0.08) {
        if (overlayDim < 0.01) {
            fragColor = vec4(0.0);
            return;
        }
        w = vec2(-9999.0);
    } else {
        float q = t / denom;
        float v = 1.0 - q;
        W = 1.0 + k * q;
        w = vec2(
            worldW * 0.5 + (topDownPx.x - baseCenterX) * W / pxPerUnit,
            minY + v * spanY
        ) - uShake;
    }

    float unitPerPx = W / pxPerUnit;
    bool inPlayX = w.x >= -12.0 && w.x <= worldW + 12.0;
    bool inPlayY = w.y >= minY - 12.0 && w.y <= maxY + 36.0;

    vec2 railCenter = vec2(worldW * 0.5, (minY + maxY) * 0.5);
    vec2 railHalf = vec2(worldW * 0.5 - (fullBleed > 0.5 ? 1.5 : 3.0), (maxY - minY) * 0.5 - 3.0);
    float railCorner = fullBleed > 0.5 ? (persp > 0.15 ? 20.0 : 6.0) : 26.0;
    float dRail = sdRoundRect(w - railCenter, railHalf, railCorner);

    bool nearRail = abs(dRail) < 28.0 && w.x > -40.0;
    bool show3DDeck = persp > 0.08 && inPlayX && inPlayY && dRail <= 4.0;
    bool nearDanger = danger > 0.02 && w.y > maxY - 120.0 && w.y < maxY + 40.0 && inPlayX;
    bool hasWin = winProg > 0.002 && w.x > -40.0;
    if (!nearRail && !show3DDeck && !nearDanger && !hasWin && uRippleCount == 0 && overlayDim < 0.01) {
        fragColor = vec4(0.0);
        return;
    }

    vec3 outRgb = vec3(0.0);
    float outA = 0.0;
    float stageFade = 1.0 - overlayDim * 0.48;

    // 0. 2.5D / 3D 模式下的极清透透视玻璃台面与远近景深网格（增强空间纵深而不遮壁纸）
    if (show3DDeck) {
        float insideDeck = 1.0 - smoothstep(-unitPerPx * 1.5, unitPerPx * 1.5, dRail);
        float bottomFade = 1.0 - smoothstep(maxY - 120.0, maxY - 4.0, w.y);
        vec3 deckTint = isDark > 0.5
            ? mix(uPrimary.rgb, vec3(0.10, 0.14, 0.24), 0.72)
            : mix(uPrimary.rgb, vec3(1.0), 0.62);
        // 极轻透视雾化玻璃底板（2.5D 约 0.04, 3D 约 0.11）
        float deckA = insideDeck * bottomFade * persp * (isDark > 0.5 ? 0.14 : 0.08) * stageFade;
        addLayer(outRgb, outA, deckTint, deckA);

        // 3D 纵深透视微网格线（一眼感知 3D 倾斜弹台空间）
        if (persp > 0.35) {
            float gridFade = smoothstep(0.35, 0.85, persp) * insideDeck * bottomFade;
            float gx = abs(fract(w.x / 90.0 + 0.5) - 0.5) * 90.0;
            float gy = abs(fract((w.y - minY) / 90.0 + 0.5) - 0.5) * 90.0;
            float lineX = 1.0 - smoothstep(unitPerPx * 0.6, unitPerPx * 1.6, gx);
            float lineY = 1.0 - smoothstep(unitPerPx * 0.6, unitPerPx * 1.6, gy);
            float gridMask = max(lineX, lineY) * gridFade;
            vec3 gridCol = isDark > 0.5 ? mix(uPrimary.rgb, vec3(0.85, 0.92, 1.0), 0.5) : uOnNeutral.rgb;
            addLayer(outRgb, outA, gridCol, gridMask * (isDark > 0.5 ? 0.11 : 0.055) * stageFade);
        }
    }

    // 1. 光学台面轨道边界（竖屏 2D/2.5D 全出血贴边，3D 呈现斜角透视玻璃导轨）
    if (nearRail) {
        float bottomOpenMask = 1.0 - smoothstep(maxY - 90.0, maxY - 12.0, w.y);
        float lineMask = (1.0 - smoothstep(unitPerPx * 0.9, unitPerPx * 2.2, abs(dRail))) * bottomOpenMask;
        float glowBand = exp(-dRail * dRail * 0.022) * bottomOpenMask;
        vec3 railInk = isDark > 0.5
            ? mix(uPrimary.rgb, vec3(0.86, 0.92, 1.0), 0.48)
            : uOnNeutral.rgb;
        // 竖屏 2D 全出血贴边时弱化硬框线，3D 模式下强化透视玻璃侧轨
        float railVisibility = fullBleed > 0.5 ? mix(0.42, 1.18, persp) : 1.0;
        float comboLift = combo * (isDark > 0.5 ? 0.14 : 0.08);
        float railA = (lineMask * (isDark > 0.5 ? 0.24 : 0.15) * railVisibility
            + glowBand * (0.035 + comboLift) * railVisibility) * stageFade;
        addLayer(outRgb, outA, mix(railInk, uOnTertiary.rgb, combo * 0.35), railA);

        // 顶部左右光学角标（非全出血或 3D 模式）
        if (fullBleed < 0.5 || persp > 0.30) {
            float topCorner = smoothstep(minY + 48.0, minY + 12.0, w.y)
                * (1.0 - smoothstep(unitPerPx * 1.4, unitPerPx * 3.0, abs(dRail)))
                * smoothstep(worldW * 0.34, worldW * 0.46, abs(w.x - worldW * 0.5));
            addLayer(outRgb, outA, isDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.35) : uOnPrimary.rgb, topCorner * 0.28 * stageFade);
        }
    }

    // 2. 底部危险警界线呼吸微光
    if (nearDanger) {
        float distBottom = abs(w.y - (maxY - 18.0));
        float xMask = 1.0 - smoothstep(worldW * 0.44, worldW * 0.50, abs(w.x - worldW * 0.5));
        float breath = 0.72 + 0.28 * sin(time * 10.0);
        float band = exp(-distBottom * distBottom * 0.0022) * xMask * danger * breath;
        vec3 dCol = isDark > 0.5 ? mix(uErrorInk.rgb, vec3(1.0, 0.46, 0.44), 0.42) : uErrorInk.rgb;
        addLayer(outRgb, outA, dCol, band * (isDark > 0.5 ? 0.44 : 0.28) * stageFade);
    }

    // 3. 通关净化光波
    if (hasWin) {
        vec2 winOrigin = vec2(worldW * 0.5, (minY + maxY) * 0.46);
        float dist = length(w - winOrigin);
        float waveR = winProg * 880.0;
        float dd = dist - waveR;
        if (abs(dd) < 110.0) {
            float band = exp(-dd * dd * 0.00045) * (1.0 - winProg * 0.78);
            vec3 winCol = mix(uPrimary.rgb, vec3(1.0, 0.96, 0.86), 0.52);
            addLayer(outRgb, outA, winCol, band * 0.62);
        }
    }

    // 4. 活跃焦散涟漪
    for (int i = 0; i < 8; ++i) {
        if (i >= uRippleCount || w.x < -40.0) break;
        vec4 rip = uRipples[i];
        float kind = rip.w;
        float maxAge = kind > 1.5 && kind < 2.5 ? 0.85 : (kind > 0.5 && kind < 1.5 ? 0.68 : 0.44);
        float tRip = clamp(rip.z / maxAge, 0.0, 1.0);
        float d = length(w - rip.xy);

        if (kind > 0.5 && kind < 1.5) {
            float r1 = 18.0 + tRip * 142.0;
            float r2 = 10.0 + tRip * 98.0;
            float d1 = d - r1;
            float d2 = d - r2;
            float w1 = abs(d1) < 30.0 ? exp(-d1 * d1 * 0.0075) : 0.0;
            float w2 = abs(d2) < 22.0 ? exp(-d2 * d2 * 0.015) * 0.65 : 0.0;
            float fade = (1.0 - tRip) * (1.0 - tRip) * smoothstep(0.0, 0.06, tRip);
            vec3 bCol = isDark > 0.5 ? mix(uErrorInk.rgb, vec3(1.0, 0.82, 0.72), 0.45) : uErrorInk.rgb;
            addLayer(outRgb, outA, bCol, (w1 + w2) * fade * (isDark > 0.5 ? 0.80 : 0.52) * stageFade);
        } else if (kind >= 1.5 && kind < 2.5) {
            float r1 = 36.0 + tRip * 440.0;
            float dd = d - r1;
            if (abs(dd) < 48.0) {
                float wave = exp(-dd * dd * 0.0022);
                float fade = (1.0 - tRip) * (1.0 - tRip);
                vec3 cCol = isDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.42) : uOnTertiary.rgb;
                addLayer(outRgb, outA, cCol, wave * fade * (isDark > 0.5 ? 0.42 : 0.24) * stageFade);
            }
        } else {
            float maxR = kind >= 2.5 ? 54.0 : 66.0;
            float r1 = 8.0 + tRip * maxR;
            float dd = d - r1;
            if (abs(dd) < 18.0) {
                float wave = exp(-dd * dd * 0.024);
                float fade = (1.0 - tRip) * (1.0 - tRip) * smoothstep(0.0, 0.08, tRip);
                vec3 cCol = isDark > 0.5 ? mix(uPrimary.rgb, vec3(0.92, 0.97, 1.0), 0.45) : uOnPrimary.rgb;
                addLayer(outRgb, outA, cCol, wave * fade * (isDark > 0.5 ? 0.56 : 0.34) * stageFade);
            }
        }
    }

    // 5. 浮层景深暗幕
    if (overlayDim > 0.01) {
        vec3 scrim = isDark > 0.5 ? vec3(0.02, 0.025, 0.05) : vec3(0.10, 0.12, 0.18);
        addLayer(outRgb, outA, scrim, overlayDim * (isDark > 0.5 ? 0.58 : 0.30));
    }

    fragColor = vec4(clamp(outRgb, 0.0, outA), clamp(outA, 0.0, 1.0));
}
)";

// ─── 2. 软阴影 + 流体彗尾 + 激光折射瞄准线 + 靶心微环 Pass ────────────────────

constexpr const char* kFxVert = R"(#version 300 es
precision highp float;

layout(location=0) in vec2 aCorner;
layout(location=1) in vec4 iGeom;    // x, y, halfLenX, halfLenY (world units)
layout(location=2) in vec4 iMeta;    // angle, kind (0=shadow,1=trail,2=aimRay,3=aimRing), alpha, extra
layout(location=3) in vec4 iColor;

uniform vec2 uResolution;
uniform vec4 uTransform;
uniform vec4 uBoundsY;
uniform vec4 uView;
uniform vec2 uShake;

out vec2 vLocal;
out vec2 vSize;
out float vKind;
out float vAlpha;
out float vExtra;
out vec4 vColor;

vec2 projectWorld(vec2 worldPos, float elevZ) {
    float originX = uTransform.x;
    float originY = uTransform.y;
    float pxPerUnit = uTransform.z;
    float worldW = uTransform.w;
    float minY = uBoundsY.x;
    float maxY = uBoundsY.y;
    float spanY = max(1.0, maxY - minY);
    float persp = clamp(uView.x, 0.0, 1.0);
    float relief = clamp(uView.y, 0.0, 1.0);
    float k = persp * 0.36;
    float scaleY = 1.0 + k * 0.22;

    vec2 wp = worldPos + uShake;
    float v = (wp.y - minY) / spanY;
    float W = max(0.35, 1.0 + k * (1.0 - v));
    float baseCenterX = originX + worldW * 0.5 * pxPerUnit;
    float baseBottomY = originY + maxY * pxPerUnit;
    float px = baseCenterX + (wp.x - worldW * 0.5) * pxPerUnit / W;
    float py = baseBottomY + ((wp.y - maxY) * pxPerUnit / W) * scaleY
        - elevZ * pxPerUnit * (0.20 * relief + 0.52 * persp) / W;
    return vec2(px / uResolution.x * 2.0 - 1.0, 1.0 - py / uResolution.y * 2.0);
}

void main() {
    float c = cos(iMeta.x);
    float s = sin(iMeta.x);
    vec2 scaled = aCorner * 2.0 * iGeom.zw;
    vec2 rot = vec2(scaled.x * c - scaled.y * s, scaled.x * s + scaled.y * c);
    vec2 world = iGeom.xy + rot;
    // 阴影贴地 (elev=0)，彗尾与瞄准线略悬浮在球心高度
    float elev = iMeta.y < 0.5 ? 0.0 : (iMeta.y < 1.5 ? 8.0 : 5.0);
    gl_Position = vec4(projectWorld(world, elev), 0.0, 1.0);
    vLocal = aCorner * 2.0;
    vSize = iGeom.zw;
    vKind = iMeta.y;
    vAlpha = iMeta.z;
    vExtra = iMeta.w;
    vColor = iColor;
}
)";

constexpr const char* kFxFrag = R"(#version 300 es
precision highp float;

in vec2 vLocal;
in vec2 vSize;
in float vKind;
in float vAlpha;
in float vExtra;
in vec4 vColor;

uniform float uTime;
uniform float uIsDark;

out vec4 fragColor;

float sdRoundRect(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    if (vKind < 0.5) {
        if (vExtra > 0.5) {
            vec2 p = vLocal * vSize;
            vec2 b = max(vSize - vec2(5.5), vec2(1.0));
            float r = min(b.x, b.y) * 0.42;
            float d = sdRoundRect(p, b, r);
            float a = exp(-max(d, 0.0) * 0.34) * smoothstep(9.0, -2.0, d) * vAlpha;
            if (a < 0.002) discard;
            fragColor = vec4(vColor.rgb * a, a);
            return;
        }
        vec2 pContact = vLocal + vec2(0.16, 0.20);
        vec2 pCast = vLocal - vec2(0.08, 0.10);
        float contact = exp(-dot(pContact, pContact) * 6.5) * 0.56;
        float castS = exp(-dot(pCast, pCast) * 3.0) * 0.44;
        float edgeFade = 1.0 - smoothstep(0.62, 1.0, dot(vLocal, vLocal));
        float a = clamp((contact + castS) * edgeFade * vAlpha, 0.0, 0.72);
        if (a < 0.002) discard;
        fragColor = vec4(vColor.rgb * a, a);
        return;
    }

    if (vKind < 1.5) {
        float along = clamp((vLocal.x + 1.0) * 0.5, 0.0, 1.0);
        float widthAt = mix(0.20, 0.94, pow(along, 0.62));
        float crossD = abs(vLocal.y) / max(widthAt, 0.05);
        float profile = exp(-crossD * crossD * 2.9)
            * smoothstep(0.0, 0.20, along)
            * (1.0 - smoothstep(0.86, 1.0, along));
        float a = clamp(profile * vAlpha, 0.0, 0.85);
        if (a < 0.002) discard;
        vec3 col = mix(vColor.rgb, vec3(1.0), profile * (uIsDark > 0.5 ? 0.36 : 0.18));
        fragColor = vec4(col * a, a);
        return;
    }

    if (vKind < 2.5) {
        float along = (vLocal.x + 1.0) * 0.5;
        float worldDist = along * vSize.x * 2.0;
        float dashPhase = fract((worldDist - uTime * 88.0) / 22.0);
        float dash = smoothstep(0.12, 0.24, dashPhase) * (1.0 - smoothstep(0.62, 0.76, dashPhase));
        float core = exp(-vLocal.y * vLocal.y * 18.0);
        float halo = exp(-vLocal.y * vLocal.y * 3.4) * 0.36;
        float endFade = smoothstep(0.0, 0.08, along) * (1.0 - smoothstep(0.88, 1.0, along));
        float a = clamp((core * (0.28 + 0.72 * dash) + halo * (0.22 + 0.58 * dash)) * endFade * vAlpha, 0.0, 0.92);
        if (a < 0.002) discard;
        vec3 col = mix(vColor.rgb, vec3(1.0), core * (uIsDark > 0.5 ? 0.55 : 0.30));
        fragColor = vec4(col * a, a);
        return;
    }

    float r = length(vLocal);
    float breath = 0.78 + 0.14 * sin(uTime * 5.2);
    float ring = 1.0 - smoothstep(0.08, 0.20, abs(r - breath * 0.72));
    float dotC = 1.0 - smoothstep(0.16, 0.28, r);
    float a = clamp((ring * 0.85 + dotC * 0.65) * vAlpha, 0.0, 0.92);
    if (a < 0.002) discard;
    vec3 col = mix(vColor.rgb, vec3(1.0), dotC * 0.45);
    fragColor = vec4(col * a, a);
}
)";

// ─── 3A. 2D 平面 / 2.5D 浮雕 / 3D 挤出厚晶块砖阵 + 挡板 Pass ────────────────────

constexpr const char* kBrickVert = R"(#version 300 es
precision highp float;

layout(location=0) in vec2 aCorner;
layout(location=1) in vec4 iGeom;    // x, y, width, height
layout(location=2) in vec4 iMeta;    // rotation, kind (0..6, +10 for 3D extruded wall skirt), crackOrHitOffset, hitFlash
layout(location=3) in vec4 iColor;
layout(location=4) in vec4 iAccent;

uniform vec2 uResolution;
uniform vec4 uTransform;
uniform vec4 uBoundsY;
uniform vec4 uView;
uniform vec2 uShake;

out vec2 vLocal;
out vec2 vSize;
out float vKind;
out float vCrack;
out float vHitFlash;
out vec4 vColor;
out vec4 vAccent;
out vec2 vWorldPos;

vec2 projectWorld(vec2 worldPos, float elevZ) {
    float originX = uTransform.x;
    float originY = uTransform.y;
    float pxPerUnit = uTransform.z;
    float worldW = uTransform.w;
    float minY = uBoundsY.x;
    float maxY = uBoundsY.y;
    float spanY = max(1.0, maxY - minY);
    float persp = clamp(uView.x, 0.0, 1.0);
    float relief = clamp(uView.y, 0.0, 1.0);
    float k = persp * 0.36;
    float scaleY = 1.0 + k * 0.22;

    vec2 wp = worldPos + uShake;
    float v = (wp.y - minY) / spanY;
    float W = max(0.35, 1.0 + k * (1.0 - v));
    float baseCenterX = originX + worldW * 0.5 * pxPerUnit;
    float baseBottomY = originY + maxY * pxPerUnit;
    float px = baseCenterX + (wp.x - worldW * 0.5) * pxPerUnit / W;
    float py = baseBottomY + ((wp.y - maxY) * pxPerUnit / W) * scaleY
        - elevZ * pxPerUnit * (0.20 * relief + 0.52 * persp) / W;
    return vec2(px / uResolution.x * 2.0 - 1.0, 1.0 - py / uResolution.y * 2.0);
}

void main() {
    float angle = iMeta.x;
    float c = cos(angle);
    float s = sin(angle);
    bool isSkirt = iMeta.y >= 9.5;
    float baseKind = isSkirt ? (iMeta.y - 10.0) : iMeta.y;
    // 2.5D/3D 顶面悬浮高度；底座厚壁贴地形成真实 3D 玻璃厚度侧壁
    float elev = isSkirt ? 0.0 : (baseKind > 5.5 ? 11.0 : (baseKind > 4.5 ? 12.5 : 9.5));

    vec2 padSize = iGeom.zw + vec2(3.0);
    vec2 scaled = aCorner * padSize;
    vec2 rot = vec2(scaled.x * c - scaled.y * s, scaled.x * s + scaled.y * c);
    vec2 world = iGeom.xy + rot;
    gl_Position = vec4(projectWorld(world, elev), 0.0, 1.0);
    vLocal = scaled;
    vSize = iGeom.zw;
    vKind = iMeta.y;
    vCrack = iMeta.z;
    vHitFlash = iMeta.w;
    vColor = iColor;
    vAccent = iAccent;
    vWorldPos = iGeom.xy;
}
)";

constexpr const char* kBrickFrag = R"(#version 300 es
precision highp float;

in vec2 vLocal;
in vec2 vSize;
in float vKind;
in float vCrack;
in float vHitFlash;
in vec4 vColor;
in vec4 vAccent;
in vec2 vWorldPos;

uniform float uTime;
uniform float uIsDark;
uniform float uOverlayDim;
uniform vec4 uView;
uniform vec4 uSurface;
uniform vec4 uPrimary;
uniform vec4 uErrorInk;

out vec4 fragColor;

float sdRoundRect(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float sdSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a, ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-5), 0.0, 1.0);
    return length(pa - ba * h);
}

void main() {
    float relief = clamp(uView.y, 0.0, 1.0);
    bool isSkirt = vKind >= 9.5;
    float kind = isSkirt ? (vKind - 10.0) : vKind;
    bool isPaddle = kind > 5.5;
    bool isWall = kind > 4.5 && kind <= 5.5;

    vec2 halfS = max(vSize * 0.5, vec2(1.0));
    float minHalf = min(halfS.x, halfS.y);
    float cornerR = isPaddle ? minHalf * 0.94 : (isWall ? minHalf * 0.24 : minHalf * 0.30);
    float d = sdRoundRect(vLocal, halfS, cornerR);
    float aa = max(fwidth(d), 0.35);
    float mask = 1.0 - smoothstep(-aa, aa, d);
    if (mask < 0.002) discard;

    float fade = 1.0 - uOverlayDim * (isPaddle ? 0.72 : 0.76);

    // 2.5D / 3D 晶块挤出厚壁（暗调折射侧壁 + 底部微反射棱线）
    if (isSkirt) {
        vec2 normP = vLocal / halfS;
        vec3 sideCol = vColor.rgb * (uIsDark > 0.5 ? 0.52 : 0.70);
        // 左侧略亮右侧略暗，与主光方向一致
        sideCol *= mix(1.08, 0.86, clamp(normP.x * 0.5 + 0.5, 0.0, 1.0));
        float bottomRim = 1.0 - smoothstep(0.0, max(aa * 2.0, 1.4), abs(d + 0.9));
        sideCol = mix(sideCol, vColor.rgb * 1.15, bottomRim * 0.25);
        float outA = mask * clamp(vColor.a, 0.0, 1.0) * fade;
        fragColor = vec4(clamp(sideCol, 0.0, 1.0) * outA, outA);
        return;
    }

    // 根据 2D(relief=0) / 2.5D(0.65) / 3D(1.0) 平滑过渡斜切法线强度
    float eps = max(minHalf * 0.06, 0.35);
    vec2 grad = vec2(
        sdRoundRect(vLocal + vec2(eps, 0.0), halfS, cornerR) - sdRoundRect(vLocal - vec2(eps, 0.0), halfS, cornerR),
        sdRoundRect(vLocal + vec2(0.0, eps), halfS, cornerR) - sdRoundRect(vLocal - vec2(0.0, eps), halfS, cornerR)
    );
    float gLen = length(grad);
    vec2 nXYDir = gLen > 1e-4 ? (grad / gLen) : vec2(0.0);

    float bevelW = isPaddle ? minHalf * 0.65 : (isWall ? minHalf * 0.34 : minHalf * 0.38);
    float bevelT = smoothstep(-bevelW, 0.0, d);
    float bevelScale = mix(0.14, 1.0, relief);
    float bevelSlope = (isPaddle ? 0.72 : 0.58) * bevelT * bevelScale;
    vec2 pillow = (vLocal / halfS) * (isPaddle ? vec2(0.06, 0.26) : vec2(0.10, 0.12)) * bevelScale;
    vec3 N = normalize(vec3(nXYDir * bevelSlope + pillow, max(0.32, sqrt(max(0.05, 1.0 - bevelSlope * bevelSlope)))));

    vec3 V = vec3(0.0, 0.0, 1.0);
    vec3 keyL = normalize(vec3(-0.38, -0.52, 0.77));
    vec3 fillL = normalize(vec3(0.58, 0.46, 0.67));
    vec3 rimL = normalize(vec3(0.10, -0.82, 0.56));

    float keyDiff = max(dot(N, keyL), 0.0);
    float fillDiff = max(dot(N, fillL), 0.0);
    float rimDiff = max(dot(N, rimL), 0.0);
    vec3 Hkey = normalize(keyL + V);
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.5);

    vec3 baseCol = vColor.rgb;
    vec3 inkCol = vAccent.a > 0.01 ? vAccent.rgb : vec3(0.15);
    float specPow = isPaddle ? 64.0 : (isWall ? 26.0 : 44.0);
    float specBoost = (isPaddle ? 0.56 : (isWall ? 0.22 : 0.36)) * mix(0.28, 1.0, relief);
    vec3 emissive = vec3(0.0);

    vec2 normP = vLocal / halfS;
    float sheenGrad = mix(uIsDark > 0.5 ? 1.05 : 1.02, uIsDark > 0.5 ? 0.93 : 0.90, clamp(normP.y * 0.5 + 0.5, 0.0, 1.0));
    vec3 albedo = clamp(baseCol * sheenGrad, 0.0, 1.0);

    if (isPaddle) {
        float centerTick = (1.0 - smoothstep(1.2, 2.6, abs(vLocal.x)))
            * (1.0 - smoothstep(minHalf * 0.36, minHalf * 0.54, abs(vLocal.y)));
        vec3 tickCol = uIsDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.65) : vec3(1.0);
        albedo = mix(albedo, tickCol, centerTick * 0.42);

        float topStreak = exp(-pow((normP.y + 0.46) * 4.4, 2.0)) * (1.0 - smoothstep(0.62, 0.96, abs(normP.x)));
        emissive += vec3(1.0, 0.99, 0.98) * topStreak * (uIsDark > 0.5 ? 0.24 : 0.26) * mix(0.45, 1.0, relief);

        if (vHitFlash > 0.01) {
            float hitLocalX = vCrack * halfS.x;
            float distFromHit = abs(vLocal.x - hitLocalX) / max(halfS.x, 1.0);
            float wavePos = (1.0 - vHitFlash) * 1.45;
            float wave = exp(-pow((distFromHit - wavePos) * 5.2, 2.0)) * vHitFlash;
            vec3 pulseCol = uIsDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.62) : vec3(1.0);
            emissive += pulseCol * (wave * 0.65 + vHitFlash * 0.16);
        }
    } else if (!isWall) {
        vec2 u = vLocal / minHalf;
        float uAa = max(fwidth(length(u)), 0.04);

        if (kind > 0.5 && kind < 1.5) {
            float pulse = 0.78 + 0.22 * sin(uTime * 3.4 + vWorldPos.x * 0.03 + vWorldPos.y * 0.02);
            float crossH = max(abs(u.x) - 0.44, abs(u.y) - 0.115);
            float crossV = max(abs(u.x) - 0.115, abs(u.y) - 0.44);
            float crossSdf = min(crossH, crossV);
            float crossMask = 1.0 - smoothstep(-uAa, uAa, crossSdf);
            float innerHalo = exp(-dot(u, u) * 1.8) * pulse;
            vec3 symCol = uIsDark > 0.5 ? mix(inkCol, vec3(1.0), 0.36) : inkCol;
            albedo = mix(albedo, symCol, crossMask * 0.86);
            emissive += mix(baseCol, vec3(1.0), 0.45) * innerHalo * (uIsDark > 0.5 ? 0.28 : 0.12);
            specBoost *= 1.32;
        } else if (kind >= 1.5 && kind < 2.5) {
            float r = length(u);
            float outerRing = 1.0 - smoothstep(-uAa, uAa, abs(r - 0.44) - 0.075);
            float innerDot = 1.0 - smoothstep(-uAa, uAa, r - 0.15);
            float breath = 0.75 + 0.25 * sin(uTime * 2.8 + vWorldPos.y * 0.04);
            vec3 symCol = uIsDark > 0.5 ? mix(inkCol, vec3(1.0), 0.35) : inkCol;
            albedo = mix(albedo, symCol, max(outerRing * 0.84, innerDot * 0.55));
            emissive += mix(baseCol, vec3(1.0), 0.40) * exp(-r * r * 2.2) * breath * (uIsDark > 0.5 ? 0.22 : 0.10);
            specBoost *= 1.28;
        } else if (kind >= 2.5 && kind < 3.5) {
            float innerBox = abs(d + minHalf * 0.36) - minHalf * 0.085;
            float frameMask = 1.0 - smoothstep(-aa, aa, innerBox);
            vec3 symCol = uIsDark > 0.5 ? mix(inkCol, vec3(1.0), 0.25) : inkCol;
            albedo = mix(albedo, symCol, frameMask * 0.58);
            specPow = 68.0;
            specBoost *= 1.38;

            if (vCrack > 0.5) {
                float c1 = sdSegment(u, vec2(-0.52, -0.44), vec2(0.06, 0.08));
                float c2 = sdSegment(u, vec2(0.06, 0.08), vec2(0.48, 0.42));
                float crackD = min(c1, c2);
                if (vCrack > 1.5) {
                    float c3 = sdSegment(u, vec2(0.06, 0.08), vec2(-0.36, 0.50));
                    float c4 = sdSegment(u, vec2(-0.18, -0.14), vec2(0.42, -0.44));
                    crackD = min(crackD, min(c3, c4));
                }
                float crackLine = 1.0 - smoothstep(0.035, 0.095, crackD);
                float crackGlint = exp(-crackD * crackD * 42.0);
                albedo = mix(albedo, vec3(0.98, 0.99, 1.0), crackLine * 0.65);
                emissive += mix(uPrimary.rgb, vec3(1.0), 0.60) * crackGlint * (uIsDark > 0.5 ? 0.48 : 0.24);
            }
        } else if (kind >= 3.5 && kind < 4.5) {
            float pulse = 0.72 + 0.28 * sin(uTime * 5.4 + vWorldPos.x * 0.05);
            float diamond = abs(u.x) + abs(u.y) - 0.52;
            float dMask = 1.0 - smoothstep(-uAa, uAa, diamond);
            float core = 1.0 - smoothstep(-uAa, uAa, length(u) - 0.16);
            vec3 ember = uIsDark > 0.5 ? mix(uErrorInk.rgb, vec3(1.0, 0.78, 0.68), 0.35) : inkCol;
            albedo = mix(albedo, ember, dMask * 0.88);
            albedo = mix(albedo, mix(baseCol, vec3(1.0, 0.94, 0.86), 0.55), core * 0.90);
            emissive += mix(uErrorInk.rgb, vec3(1.0, 0.82, 0.70), 0.40) * exp(-dot(u, u) * 2.4) * pulse * (uIsDark > 0.5 ? 0.42 : 0.18);
            specBoost *= 1.42;
        }
    } else {
        float groove = 1.0 - smoothstep(-aa, aa, abs(d + minHalf * 0.26) - minHalf * 0.055);
        albedo = mix(albedo, inkCol, groove * 0.16);
    }

    float specSharp = pow(max(dot(N, Hkey), 0.0), specPow) * specBoost * (uIsDark > 0.5 ? 1.0 : 0.78);
    float specBroad = pow(max(dot(N, Hkey), 0.0), 12.0) * (uIsDark > 0.5 ? 0.10 : 0.06) * mix(0.35, 1.0, relief);
    vec3 ambientBounce = mix(uSurface.rgb, albedo, 0.58) * (uIsDark > 0.5 ? 0.26 : 0.22);

    float flatLit = uIsDark > 0.5 ? 0.96 : 0.92;
    float reliefLit = uIsDark > 0.5 ? (0.56 + keyDiff * 0.44 + fillDiff * 0.12) : (0.52 + keyDiff * 0.40 + fillDiff * 0.09);
    vec3 lit = albedo * mix(flatLit, reliefLit, relief)
        + ambientBounce * (1.0 - keyDiff) * 0.22 * relief
        + vec3(1.0, 0.99, 0.97) * (specSharp + specBroad)
        + mix(albedo * 1.22, vec3(1.0), 0.62) * fresnel * (uIsDark > 0.5 ? 0.44 : 0.20) * mix(0.25, 1.0, relief)
        + vec3(1.0) * rimDiff * (uIsDark > 0.5 ? 0.10 : 0.03) * relief
        + emissive;

    float edgeHighlight = (1.0 - smoothstep(0.0, max(aa * 1.8, 1.0), abs(d + 0.65))) * (isWall ? 0.16 : 0.20);
    lit = mix(lit, uIsDark > 0.5 ? vec3(0.95, 0.97, 1.0) : vec3(1.0), edgeHighlight * mix(0.40, max(0.25, keyDiff), relief));

    if (!isPaddle && vHitFlash > 0.01) {
        lit = mix(lit, vec3(1.0), vHitFlash * 0.48);
    }

    float outA = mask * clamp(vColor.a, 0.0, 1.0) * fade;
    fragColor = vec4(clamp(lit, 0.0, 1.0) * outA, outA);
}
)";

// ─── 3B. 2D/2.5D/3D 自适应解析射线 PBR 琉璃球体 + 变大 3D 陀螺折射环 Pass ────────

constexpr const char* kOrbVert = R"(#version 300 es
precision highp float;

layout(location=0) in vec2 aCorner;
layout(location=1) in vec4 iGeom;    // x, y, radius, quadScale
layout(location=2) in vec4 iVelMeta; // vx, vy, enlargeRatio, flash
layout(location=3) in vec4 iColor;
layout(location=4) in vec4 iAccent;

uniform vec2 uResolution;
uniform vec4 uTransform;
uniform vec4 uBoundsY;
uniform vec4 uView;
uniform vec2 uShake;

out vec2 vLocal;
out vec2 vVel;
out float vEnlarge;
out float vFlash;
out vec4 vColor;
out vec4 vAccent;

void main() {
    float originX = uTransform.x;
    float originY = uTransform.y;
    float pxPerUnit = uTransform.z;
    float worldW = uTransform.w;
    float minY = uBoundsY.x;
    float maxY = uBoundsY.y;
    float spanY = max(1.0, maxY - minY);
    float persp = clamp(uView.x, 0.0, 1.0);
    float relief = clamp(uView.y, 0.0, 1.0);
    float k = persp * 0.36;
    float scaleY = 1.0 + k * 0.22;

    vec2 centerW = iGeom.xy + uShake;
    float r = iGeom.z;
    float qScale = iGeom.w;
    float v = (centerW.y - minY) / spanY;
    float W = max(0.35, 1.0 + k * (1.0 - v));
    float baseCenterX = originX + worldW * 0.5 * pxPerUnit;
    float baseBottomY = originY + maxY * pxPerUnit;

    // 球心透视投影，保持球体屏幕正圆不压扁（真实 3D 球体视角特征）
    float cx = baseCenterX + (centerW.x - worldW * 0.5) * pxPerUnit / W;
    float cy = baseBottomY + ((centerW.y - maxY) * pxPerUnit / W) * scaleY
        - (r * 1.15) * pxPerUnit * (0.20 * relief + 0.52 * persp) / W;
    float rPx = r * pxPerUnit / W;
    vec2 localUnits = aCorner * 2.0 * qScale;
    vec2 px = vec2(cx, cy) + localUnits * rPx;
    vec2 ndc = vec2(px.x / uResolution.x * 2.0 - 1.0, 1.0 - px.y / uResolution.y * 2.0);
    gl_Position = vec4(ndc, 0.0, 1.0);
    vLocal = localUnits;
    vVel = iVelMeta.xy;
    vEnlarge = iVelMeta.z;
    vFlash = iVelMeta.w;
    vColor = iColor;
    vAccent = iAccent;
}
)";

constexpr const char* kOrbFrag = R"(#version 300 es
precision highp float;

in vec2 vLocal;
in vec2 vVel;
in float vEnlarge;
in float vFlash;
in vec4 vColor;
in vec4 vAccent;

uniform float uTime;
uniform float uIsDark;
uniform float uOverlayDim;
uniform vec4 uView;
uniform vec4 uPrimary;
uniform vec4 uTertiary;
uniform vec4 uSurface;

out vec4 fragColor;

void evalGyroRing(
    vec2 p,
    float ringR,
    float thickness,
    float tiltX,
    float yaw,
    vec3 ringTint,
    float isDark,
    out vec4 behindCol,
    out vec4 frontCol,
    float sphereZ,
    float sphereMask
) {
    behindCol = vec4(0.0);
    frontCol = vec4(0.0);
    float cx = cos(tiltX), sx = sin(tiltX);
    float cz = cos(yaw), sz = sin(yaw);
    vec3 n = normalize(vec3(sx * sz, -sx * cz, cx));
    if (abs(n.z) < 0.14) return;

    float zHit = -(p.x * n.x + p.y * n.y) / n.z;
    vec3 hitPos = vec3(p.x, p.y, zHit);
    float r3 = length(hitPos);
    float dRing = abs(r3 - ringR) - thickness;
    float aa = max(fwidth(dRing) * 1.15, 0.022);
    float mask = 1.0 - smoothstep(-aa, aa, dRing);
    if (mask < 0.002) return;

    float sweep = 0.5 + 0.5 * sin(atan(hitPos.y, hitPos.x) * 2.0 - uTime * 4.2 + yaw);
    float depthShade = clamp(0.70 + zHit * 0.24, 0.42, 1.18);
    float spec = pow(sweep, 5.0) * 0.65;
    vec3 col = ringTint * depthShade + vec3(1.0) * spec;
    float alpha = mask * (isDark > 0.5 ? 0.82 : 0.68) * clamp(0.76 + zHit * 0.18, 0.45, 1.0);
    vec4 premul = vec4(clamp(col, 0.0, 1.0) * alpha, alpha);

    if (sphereMask > 0.5 && zHit < sphereZ) {
        behindCol = premul;
    } else {
        frontCol = premul;
    }
}

vec4 overBlend(vec4 top, vec4 bottom) {
    return top + bottom * (1.0 - top.a);
}

void main() {
    float relief = clamp(uView.y, 0.0, 1.0);
    vec2 p = vLocal;
    float speed = length(vVel);
    if (speed > 40.0) {
        vec2 dir = vVel / speed;
        float stretch = clamp((speed - 40.0) * 0.00010, 0.0, 0.095);
        float along = dot(p, dir);
        vec2 perp = p - dir * along;
        p = dir * (along / (1.0 + stretch)) + perp * (1.0 + stretch * 0.48);
    }

    float r2 = dot(p, p);
    float r = sqrt(r2);
    float aa = max(fwidth(r) * 1.15, 0.018);
    float sphereMask = 1.0 - smoothstep(1.0 - aa, 1.0 + aa, r);
    float sphereZ = sqrt(max(0.0, 1.0 - min(r2, 1.0)));

    float fade = 1.0 - uOverlayDim * 0.76;
    vec4 accum = vec4(0.0);

    if (uIsDark > 0.5) {
        float halo = exp(-r2 * 1.35) * (vEnlarge > 0.01 ? 0.28 : 0.20) * vColor.a * fade;
        vec3 hCol = vEnlarge > 0.01 ? mix(uTertiary.rgb, vec3(1.0), 0.35) : mix(vColor.rgb, uPrimary.rgb, 0.55);
        accum = overBlend(vec4(hCol * halo, halo), accum);
    }

    vec4 rBehind = vec4(0.0), rFront = vec4(0.0);
    float ringVis = 1.0;
    if (vEnlarge > 0.01) {
        if (vEnlarge < 0.17) {
            ringVis = 0.45 + 0.55 * abs(sin(uTime * 11.0));
        }
        vec3 ringTint = uIsDark > 0.5
            ? mix(uTertiary.rgb, vec3(0.98, 0.92, 1.0), 0.46)
            : mix(vColor.rgb, uPrimary.rgb, 0.35);
        // 2D 下平环光圈，2.5D/3D 下真 3D 倾斜陀螺折射环
        float ringTilt = mix(0.08, 0.76, relief);
        evalGyroRing(vLocal, 1.48, 0.070, ringTilt, uTime * 2.2, ringTint, uIsDark, rBehind, rFront, sphereZ, sphereMask);
        accum = overBlend(rBehind * (vColor.a * fade * ringVis), accum);
    }

    if (sphereMask > 0.001) {
        vec3 N = normalize(vec3(p.x, p.y, sphereZ));
        vec3 V = vec3(0.0, 0.0, 1.0);
        vec3 keyL = normalize(vec3(-0.42, -0.38, 0.82));
        vec3 fillL = normalize(vec3(0.62, 0.48, 0.52));
        vec3 rimL = normalize(vec3(0.15, -0.82, 0.45));

        float keyDiff = max(dot(N, keyL), 0.0);
        float fillDiff = max(dot(N, fillL), 0.0);
        float rimDiff = max(dot(N, rimL), 0.0);
        vec3 Hkey = normalize(keyL + V);
        vec3 Hfill = normalize(fillL + V);

        float specSharp = pow(max(dot(N, Hkey), 0.0), 72.0) * 0.84;
        float specSoft = pow(max(dot(N, Hkey), 0.0), 15.0) * 0.22;
        float specFill = pow(max(dot(N, Hfill), 0.0), 22.0) * 0.14;
        float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.5);
        float innerCore = exp(-r2 * 2.3);

        vec3 gemBase = uIsDark > 0.5
            ? mix(vColor.rgb, mix(uPrimary.rgb, vec3(0.90, 0.95, 1.0), 0.38), 0.34)
            : vColor.rgb;
        vec3 coreGlow = mix(gemBase * 1.32, vec3(1.0, 0.97, 0.94), 0.36);
        vec3 ambientBounce = mix(uSurface.rgb, gemBase, 0.50) * (uIsDark > 0.5 ? 0.28 : 0.38);

        vec3 lit3D = gemBase * (0.44 + keyDiff * 0.58 + fillDiff * 0.16)
            + ambientBounce * (1.0 - keyDiff) * 0.25
            + coreGlow * innerCore * (uIsDark > 0.5 ? 0.34 : 0.30)
            + vec3(1.0, 0.99, 0.97) * (specSharp * 0.88 + specSoft * 0.72 + specFill * 0.62)
            + mix(gemBase * 1.35, vec3(1.0), 0.56) * fresnel * (uIsDark > 0.5 ? 0.58 : 0.44)
            + mix(vAccent.rgb, vec3(1.0), 0.45) * rimDiff * 0.12;

        // 2D 下呈极简平面通透琉璃圆点，2.5D/3D 呈饱满 3D 宝石球
        vec3 lit2D = gemBase * (0.86 + innerCore * 0.18) + vec3(1.0) * fresnel * 0.18;
        vec3 lit = mix(lit2D, lit3D, mix(0.25, 1.0, relief));

        if (vFlash > 0.01) {
            lit = mix(lit, vec3(1.0), vFlash * 0.48);
        }

        float a = sphereMask * vColor.a * fade;
        accum = overBlend(vec4(clamp(lit, 0.0, 1.0) * a, a), accum);
    }

    if (vEnlarge > 0.01) {
        accum = overBlend(rFront * (vColor.a * fade * ringVis), accum);
    }

    if (accum.a < 0.002) discard;
    fragColor = accum;
}
)";

// ─── 4. 翻面闪光菱形玻璃碎屑 & 四角光学星芒粒子 Pass ─────────────────────────

constexpr const char* kParticleVert = R"(#version 300 es
precision highp float;

layout(location=0) in vec2 aCorner;
layout(location=1) in vec4 iGeom;   // x, y, size, rotation
layout(location=2) in vec4 iColor;
layout(location=3) in float iKind;

uniform vec2 uResolution;
uniform vec4 uTransform;
uniform vec4 uBoundsY;
uniform vec4 uView;
uniform vec2 uShake;

out vec2 vLocal;
out float vKind;
out float vRot;
out vec4 vColor;

void main() {
    float originX = uTransform.x;
    float originY = uTransform.y;
    float pxPerUnit = uTransform.z;
    float worldW = uTransform.w;
    float minY = uBoundsY.x;
    float maxY = uBoundsY.y;
    float spanY = max(1.0, maxY - minY);
    float persp = clamp(uView.x, 0.0, 1.0);
    float relief = clamp(uView.y, 0.0, 1.0);
    float k = persp * 0.36;
    float scaleY = 1.0 + k * 0.22;

    float c = cos(iGeom.w);
    float s = sin(iGeom.w);
    vec2 centerW = iGeom.xy + uShake;
    float v = (centerW.y - minY) / spanY;
    float W = max(0.35, 1.0 + k * (1.0 - v));
    float baseCenterX = originX + worldW * 0.5 * pxPerUnit;
    float baseBottomY = originY + maxY * pxPerUnit;
    float cx = baseCenterX + (centerW.x - worldW * 0.5) * pxPerUnit / W;
    float cy = baseBottomY + ((centerW.y - maxY) * pxPerUnit / W) * scaleY
        - 10.0 * pxPerUnit * (0.20 * relief + 0.52 * persp) / W;

    vec2 scaled = aCorner * 2.0 * (iGeom.z * pxPerUnit / W);
    vec2 rot = vec2(scaled.x * c - scaled.y * s, scaled.x * s + scaled.y * c);
    vec2 px = vec2(cx, cy) + rot;
    vec2 ndc = vec2(px.x / uResolution.x * 2.0 - 1.0, 1.0 - px.y / uResolution.y * 2.0);
    gl_Position = vec4(ndc, 0.0, 1.0);
    vLocal = aCorner * 2.0;
    vKind = iKind;
    vRot = iGeom.w;
    vColor = iColor;
}
)";

constexpr const char* kParticleFrag = R"(#version 300 es
precision highp float;

in vec2 vLocal;
in float vKind;
in float vRot;
in vec4 vColor;

uniform float uTime;
uniform float uIsDark;

out vec4 fragColor;

void main() {
    float shape = 0.0;
    float glint = 0.0;
    if (vKind < 0.5) {
        float d = abs(vLocal.x) * 1.15 + abs(vLocal.y) * 0.85;
        shape = 1.0 - smoothstep(0.56, 0.94, d);
        glint = pow(0.5 + 0.5 * sin(vRot * 3.0 + uTime * 9.0), 4.0) * 0.65;
    } else {
        float r = length(vLocal);
        if (r > 1.0) discard;
        float core = exp(-r * r * 5.2);
        float crossStar = exp(-abs(vLocal.x) * 8.0 - abs(vLocal.y) * 2.4) * 0.48
            + exp(-abs(vLocal.y) * 8.0 - abs(vLocal.x) * 2.4) * 0.48;
        shape = clamp(core + crossStar * (1.0 - r), 0.0, 1.0);
        glint = core * 0.55;
    }
    float a = clamp(shape * vColor.a, 0.0, 0.96);
    if (a < 0.002) discard;
    vec3 col = mix(vColor.rgb, vec3(1.0), clamp(glint * (uIsDark > 0.5 ? 0.85 : 0.55), 0.0, 0.85));
    fragColor = vec4(col * a, a);
}
)";

}  // namespace

GlPinball3DRenderer::~GlPinball3DRenderer() {
    destroy();
}

bool GlPinball3DRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    stageProgram_ = linkProgram(kFullscreenVert, kStageFrag);
    fxProgram_ = linkProgram(kFxVert, kFxFrag);
    brickProgram_ = linkProgram(kBrickVert, kBrickFrag);
    orbProgram_ = linkProgram(kOrbVert, kOrbFrag);
    particleProgram_ = linkProgram(kParticleVert, kParticleFrag);
    if (!stageProgram_ || !fxProgram_ || !brickProgram_ || !orbProgram_ || !particleProgram_) {
        destroy();
        initialized_ = true;
        ready_ = false;
        return false;
    }

    stageResLoc_ = glGetUniformLocation(stageProgram_, "uResolution");
    stageTransformLoc_ = glGetUniformLocation(stageProgram_, "uTransform");
    stageBoundsYLoc_ = glGetUniformLocation(stageProgram_, "uBoundsY");
    stageViewLoc_ = glGetUniformLocation(stageProgram_, "uView");
    stageShakeLoc_ = glGetUniformLocation(stageProgram_, "uShake");
    stageParams0Loc_ = glGetUniformLocation(stageProgram_, "uParams0");
    stagePrimaryLoc_ = glGetUniformLocation(stageProgram_, "uPrimary");
    stageOnPrimaryLoc_ = glGetUniformLocation(stageProgram_, "uOnPrimary");
    stageOnTertiaryLoc_ = glGetUniformLocation(stageProgram_, "uOnTertiary");
    stageOnNeutralLoc_ = glGetUniformLocation(stageProgram_, "uOnNeutral");
    stageErrorInkLoc_ = glGetUniformLocation(stageProgram_, "uErrorInk");
    stageRippleCountLoc_ = glGetUniformLocation(stageProgram_, "uRippleCount");
    stageRipplesLoc_ = glGetUniformLocation(stageProgram_, "uRipples");

    fxResLoc_ = glGetUniformLocation(fxProgram_, "uResolution");
    fxTransformLoc_ = glGetUniformLocation(fxProgram_, "uTransform");
    fxBoundsYLoc_ = glGetUniformLocation(fxProgram_, "uBoundsY");
    fxViewLoc_ = glGetUniformLocation(fxProgram_, "uView");
    fxShakeLoc_ = glGetUniformLocation(fxProgram_, "uShake");
    fxTimeLoc_ = glGetUniformLocation(fxProgram_, "uTime");
    fxIsDarkLoc_ = glGetUniformLocation(fxProgram_, "uIsDark");

    brickResLoc_ = glGetUniformLocation(brickProgram_, "uResolution");
    brickTransformLoc_ = glGetUniformLocation(brickProgram_, "uTransform");
    brickBoundsYLoc_ = glGetUniformLocation(brickProgram_, "uBoundsY");
    brickViewLoc_ = glGetUniformLocation(brickProgram_, "uView");
    brickShakeLoc_ = glGetUniformLocation(brickProgram_, "uShake");
    brickTimeLoc_ = glGetUniformLocation(brickProgram_, "uTime");
    brickIsDarkLoc_ = glGetUniformLocation(brickProgram_, "uIsDark");
    brickOverlayDimLoc_ = glGetUniformLocation(brickProgram_, "uOverlayDim");
    brickSurfaceLoc_ = glGetUniformLocation(brickProgram_, "uSurface");
    brickPrimaryLoc_ = glGetUniformLocation(brickProgram_, "uPrimary");
    brickErrorInkLoc_ = glGetUniformLocation(brickProgram_, "uErrorInk");

    orbResLoc_ = glGetUniformLocation(orbProgram_, "uResolution");
    orbTransformLoc_ = glGetUniformLocation(orbProgram_, "uTransform");
    orbBoundsYLoc_ = glGetUniformLocation(orbProgram_, "uBoundsY");
    orbViewLoc_ = glGetUniformLocation(orbProgram_, "uView");
    orbShakeLoc_ = glGetUniformLocation(orbProgram_, "uShake");
    orbTimeLoc_ = glGetUniformLocation(orbProgram_, "uTime");
    orbIsDarkLoc_ = glGetUniformLocation(orbProgram_, "uIsDark");
    orbOverlayDimLoc_ = glGetUniformLocation(orbProgram_, "uOverlayDim");
    orbPrimaryLoc_ = glGetUniformLocation(orbProgram_, "uPrimary");
    orbTertiaryLoc_ = glGetUniformLocation(orbProgram_, "uTertiary");
    orbSurfaceLoc_ = glGetUniformLocation(orbProgram_, "uSurface");

    partResLoc_ = glGetUniformLocation(particleProgram_, "uResolution");
    partTransformLoc_ = glGetUniformLocation(particleProgram_, "uTransform");
    partBoundsYLoc_ = glGetUniformLocation(particleProgram_, "uBoundsY");
    partViewLoc_ = glGetUniformLocation(particleProgram_, "uView");
    partShakeLoc_ = glGetUniformLocation(particleProgram_, "uShake");
    partTimeLoc_ = glGetUniformLocation(particleProgram_, "uTime");
    partIsDarkLoc_ = glGetUniformLocation(particleProgram_, "uIsDark");

    glGenVertexArrays(1, &emptyVao_);

    constexpr std::array<float, 12> quad{
        -0.5F, -0.5F,  0.5F, -0.5F, -0.5F, 0.5F,
        -0.5F,  0.5F,  0.5F, -0.5F,  0.5F, 0.5F,
    };
    glGenBuffers(1, &quadVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, quadVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(quad), quad.data(), GL_STATIC_DRAW);

    glGenVertexArrays(1, &fxVao_);
    glBindVertexArray(fxVao_);
    glBindBuffer(GL_ARRAY_BUFFER, quadVbo_);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glGenBuffers(1, &fxInstanceVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, fxInstanceVbo_);
    constexpr GLsizei fxStride = 12 * sizeof(float);
    for (GLuint loc = 1; loc <= 3; ++loc) {
        glEnableVertexAttribArray(loc);
        glVertexAttribPointer(loc, 4, GL_FLOAT, GL_FALSE, fxStride, reinterpret_cast<void*>((loc - 1) * 4 * sizeof(float)));
        glVertexAttribDivisor(loc, 1);
    }

    glGenVertexArrays(1, &brickVao_);
    glBindVertexArray(brickVao_);
    glBindBuffer(GL_ARRAY_BUFFER, quadVbo_);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glGenBuffers(1, &brickInstanceVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, brickInstanceVbo_);
    constexpr GLsizei brickStride = 16 * sizeof(float);
    for (GLuint loc = 1; loc <= 4; ++loc) {
        glEnableVertexAttribArray(loc);
        glVertexAttribPointer(loc, 4, GL_FLOAT, GL_FALSE, brickStride, reinterpret_cast<void*>((loc - 1) * 4 * sizeof(float)));
        glVertexAttribDivisor(loc, 1);
    }

    glGenVertexArrays(1, &orbVao_);
    glBindVertexArray(orbVao_);
    glBindBuffer(GL_ARRAY_BUFFER, quadVbo_);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glGenBuffers(1, &orbInstanceVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, orbInstanceVbo_);
    constexpr GLsizei orbStride = 16 * sizeof(float);
    for (GLuint loc = 1; loc <= 4; ++loc) {
        glEnableVertexAttribArray(loc);
        glVertexAttribPointer(loc, 4, GL_FLOAT, GL_FALSE, orbStride, reinterpret_cast<void*>((loc - 1) * 4 * sizeof(float)));
        glVertexAttribDivisor(loc, 1);
    }

    glGenVertexArrays(1, &particleVao_);
    glBindVertexArray(particleVao_);
    glBindBuffer(GL_ARRAY_BUFFER, quadVbo_);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glGenBuffers(1, &particleInstanceVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, particleInstanceVbo_);
    constexpr GLsizei partStride = 9 * sizeof(float);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 4, GL_FLOAT, GL_FALSE, partStride, nullptr);
    glVertexAttribDivisor(1, 1);
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 4, GL_FLOAT, GL_FALSE, partStride, reinterpret_cast<void*>(4 * sizeof(float)));
    glVertexAttribDivisor(2, 1);
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 1, GL_FLOAT, GL_FALSE, partStride, reinterpret_cast<void*>(8 * sizeof(float)));
    glVertexAttribDivisor(3, 1);

    glBindVertexArray(0);
    ready_ = true;
    return true;
}

void GlPinball3DRenderer::uploadBuffer(GLuint vbo, std::size_t& capacity, const std::vector<float>& data) {
    glBindBuffer(GL_ARRAY_BUFFER, vbo);
    const GLsizeiptr byteSize = static_cast<GLsizeiptr>(data.size() * sizeof(float));
    if (data.size() > capacity) {
        capacity = std::max(data.size(), capacity * 2);
        glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(capacity * sizeof(float)), nullptr, GL_DYNAMIC_DRAW);
    }
    glBufferSubData(GL_ARRAY_BUFFER, 0, byteSize, data.data());
}

void GlPinball3DRenderer::draw(const Pinball3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized()) return;

    const float fW = static_cast<float>(std::max(1, width));
    const float fH = static_cast<float>(std::max(1, height));
    const bool fullBleed = scene.fullBleed > 0.5F;
    const float padX = fullBleed ? 0.0F : std::min(fW * 0.022F, 24.0F);
    const float safeTopPx = std::clamp(scene.safeTopNorm, 0.0F, 0.35F) * fH;
    const float safeBottomPx = std::clamp(scene.safeBottomNorm, 0.0F, 0.35F) * fH;
    const float availW = std::max(1.0F, fW - padX * 2.0F);
    const float availH = std::max(1.0F, fH - safeTopPx - safeBottomPx);
    const float worldSpanY = std::max(1.0F, scene.worldMaxY - scene.worldMinY);
    const float pxPerUnit = std::min(availW / scene.worldWidth, availH / worldSpanY);
    const float originPxX = (fW - scene.worldWidth * pxPerUnit) * 0.5F;
    const float originPxY = safeTopPx + (availH - worldSpanY * pxPerUnit) * 0.5F - scene.worldMinY * pxPerUnit;

    const float persp = std::clamp(scene.perspectiveAmount, 0.0F, 1.0F);
    const float relief = std::clamp(scene.reliefAmount, 0.0F, 1.0F);

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);

    // ─── Pass 1: 透底光学台面、边界轨与场域涟漪 ───
    glDisable(GL_BLEND);
    glUseProgram(stageProgram_);
    glUniform2f(stageResLoc_, fW, fH);
    glUniform4f(stageTransformLoc_, originPxX, originPxY, pxPerUnit, scene.worldWidth);
    glUniform4f(stageBoundsYLoc_, scene.worldMinY, scene.worldMaxY, scene.overlayDim, scene.isDarkTheme);
    glUniform4f(stageViewLoc_, persp, relief, scene.fullBleed, 0.0F);
    glUniform2f(stageShakeLoc_, scene.shakeX, scene.shakeY);
    glUniform4f(stageParams0Loc_, scene.time, scene.comboIntensity, scene.dangerPulse, scene.winProgress);
    glUniform4fv(stagePrimaryLoc_, 1, scene.primaryContainer.data());
    glUniform4fv(stageOnPrimaryLoc_, 1, scene.onPrimaryContainer.data());
    glUniform4fv(stageOnTertiaryLoc_, 1, scene.onTertiaryContainer.data());
    glUniform4fv(stageOnNeutralLoc_, 1, scene.onNeutralContainer.data());
    glUniform4fv(stageErrorInkLoc_, 1, scene.errorInk.data());

    const int rippleCount = static_cast<int>(std::min<std::uint32_t>(scene.rippleCount, Pinball3DScene::kMaxRipples));
    glUniform1i(stageRippleCountLoc_, rippleCount);
    if (rippleCount > 0) {
        std::array<float, Pinball3DScene::kMaxRipples * 4> rippleArr{};
        for (int i = 0; i < rippleCount; ++i) {
            rippleArr[i * 4 + 0] = scene.ripples[i].x;
            rippleArr[i * 4 + 1] = scene.ripples[i].y;
            rippleArr[i * 4 + 2] = scene.ripples[i].ageSeconds;
            rippleArr[i * 4 + 3] = scene.ripples[i].kind;
        }
        glUniform4fv(stageRipplesLoc_, rippleCount, rippleArr.data());
    }
    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    glEnable(GL_BLEND);
    glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    // ─── Pass 2: 方向软阴影 + 弹球彗尾 + 激光折射瞄准线 ───
    fxData_.clear();
    const std::array<float, 3> shadowTint = scene.isDarkTheme > 0.5F
        ? std::array<float, 3>{0.01F, 0.015F, 0.03F}
        : std::array<float, 3>{
            scene.onNeutralContainer[0] * 0.42F,
            scene.onNeutralContainer[1] * 0.46F,
            scene.onNeutralContainer[2] * 0.56F,
        };
    const float stageFade = 1.0F - std::clamp(scene.overlayDim, 0.0F, 1.0F) * 0.78F;
    const float shadowScale = 0.25F + 0.75F * relief;
    const float brickShadowAlpha = (scene.isDarkTheme > 0.5F ? 0.34F : 0.16F) * stageFade * shadowScale;
    const float ballShadowAlpha = (scene.isDarkTheme > 0.5F ? 0.48F : 0.26F) * stageFade * shadowScale;

    auto pushFx = [&](float x, float y, float hx, float hy, float angle, float kind, float alpha, float extra,
                      float r, float g, float b) {
        fxData_.insert(fxData_.end(), {x, y, hx, hy, angle, kind, alpha, extra, r, g, b, 1.0F});
    };

    for (const auto& b : scene.bricks) {
        if (b.appear <= 0.05F) continue;
        const bool isPaddle = b.kind > 5.5F;
        const float offX = (isPaddle ? 4.5F : 2.6F) * (0.4F + 0.85F * relief);
        const float offY = (isPaddle ? 8.5F : 4.2F) * (0.4F + 0.95F * relief);
        const float pad = isPaddle ? 9.0F : 4.5F;
        const float a = (isPaddle ? brickShadowAlpha * 1.65F : brickShadowAlpha) * b.appear;
        pushFx(
            b.x + offX, b.y + offY,
            b.width * 0.5F * b.appear + pad,
            b.height * 0.5F * b.appear + pad,
            b.rotation, 0.0F, a, 1.0F,
            shadowTint[0], shadowTint[1], shadowTint[2]
        );
    }

    for (const auto& ball : scene.balls) {
        const float sRad = ball.radius * 1.54F;
        pushFx(
            ball.x + ball.radius * (0.36F + 0.28F * relief),
            ball.y + ball.radius * (0.50F + 0.42F * relief),
            sRad, sRad, 0.0F, 0.0F,
            ballShadowAlpha, 0.0F,
            shadowTint[0], shadowTint[1], shadowTint[2]
        );
    }

    for (const auto& tr : scene.trails) {
        if (tr.alpha <= 0.01F) continue;
        const float dx = tr.x1 - tr.x0;
        const float dy = tr.y1 - tr.y0;
        const float len = std::hypot(dx, dy);
        if (len < 0.5F) continue;
        pushFx(
            (tr.x0 + tr.x1) * 0.5F,
            (tr.y0 + tr.y1) * 0.5F,
            std::max(len * 0.62F, tr.radius * 0.55F),
            tr.radius * 0.88F,
            std::atan2(dy, dx),
            1.0F,
            tr.alpha * (scene.isDarkTheme > 0.5F ? 0.44F : 0.30F) * stageFade,
            0.0F,
            tr.color[0], tr.color[1], tr.color[2]
        );
    }

    if (scene.aimActive > 0.01F && scene.aimSegmentCount > 0U) {
        const auto& rayCol = scene.isDarkTheme > 0.5F ? scene.primaryContainer : scene.onPrimaryContainer;
        const std::uint32_t segCount = std::min<std::uint32_t>(scene.aimSegmentCount, Pinball3DScene::kMaxAimSegments);
        for (std::uint32_t i = 0; i < segCount; ++i) {
            const auto& seg = scene.aimSegments[i];
            if (seg.alpha <= 0.01F) continue;
            const float dx = seg.x1 - seg.x0;
            const float dy = seg.y1 - seg.y0;
            const float len = std::hypot(dx, dy);
            if (len < 2.0F) continue;
            pushFx(
                (seg.x0 + seg.x1) * 0.5F,
                (seg.y0 + seg.y1) * 0.5F,
                len * 0.5F,
                7.5F,
                std::atan2(dy, dx),
                2.0F,
                seg.alpha * scene.aimActive * stageFade,
                0.0F,
                rayCol[0], rayCol[1], rayCol[2]
            );
        }
        pushFx(
            scene.aimHitX, scene.aimHitY,
            13.5F, 13.5F, 0.0F, 3.0F,
            0.85F * scene.aimActive * stageFade,
            0.0F,
            rayCol[0], rayCol[1], rayCol[2]
        );
    }

    if (!fxData_.empty()) {
        glUseProgram(fxProgram_);
        glUniform2f(fxResLoc_, fW, fH);
        glUniform4f(fxTransformLoc_, originPxX, originPxY, pxPerUnit, scene.worldWidth);
        glUniform4f(fxBoundsYLoc_, scene.worldMinY, scene.worldMaxY, scene.overlayDim, scene.isDarkTheme);
        glUniform4f(fxViewLoc_, persp, relief, scene.fullBleed, 0.0F);
        glUniform2f(fxShakeLoc_, scene.shakeX, scene.shakeY);
        glUniform1f(fxTimeLoc_, scene.time);
        glUniform1f(fxIsDarkLoc_, scene.isDarkTheme);
        glBindVertexArray(fxVao_);
        uploadBuffer(fxInstanceVbo_, fxCapacity_, fxData_);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(fxData_.size() / 12));
    }

    // ─── Pass 3A: 砖块 + 墙块 + 挡板（2.5D/3D 自动附带挤出厚壁底座，画家算法先绘底座再绘顶面）───
    if (!scene.bricks.empty()) {
        const bool drawExtrusion = relief > 0.12F;
        brickData_.clear();
        brickData_.reserve(scene.bricks.size() * (drawExtrusion ? 32U : 16U));
        auto pushBrick = [&](const PinballBrick3D& b, bool skirt) {
            if (b.appear <= 0.01F) return;
            const float scale = b.appear * (1.0F + b.hitFlash * (b.kind > 5.5F ? 0.03F : 0.08F));
            brickData_.insert(brickData_.end(), {
                b.x, b.y, b.width * scale, b.height * scale,
                b.rotation, skirt ? (b.kind + 10.0F) : b.kind, b.crackLevel, b.hitFlash,
                b.color[0], b.color[1], b.color[2], b.color[3] * b.appear,
                b.accentColor[0], b.accentColor[1], b.accentColor[2], b.accentColor[3],
            });
        };
        if (drawExtrusion) {
            for (const auto& b : scene.bricks) pushBrick(b, true);
        }
        for (const auto& b : scene.bricks) pushBrick(b, false);

        if (!brickData_.empty()) {
            glUseProgram(brickProgram_);
            glUniform2f(brickResLoc_, fW, fH);
            glUniform4f(brickTransformLoc_, originPxX, originPxY, pxPerUnit, scene.worldWidth);
            glUniform4f(brickBoundsYLoc_, scene.worldMinY, scene.worldMaxY, scene.overlayDim, scene.isDarkTheme);
            glUniform4f(brickViewLoc_, persp, relief, scene.fullBleed, 0.0F);
            glUniform2f(brickShakeLoc_, scene.shakeX, scene.shakeY);
            glUniform1f(brickTimeLoc_, scene.time);
            glUniform1f(brickIsDarkLoc_, scene.isDarkTheme);
            glUniform1f(brickOverlayDimLoc_, scene.overlayDim);
            glUniform4fv(brickSurfaceLoc_, 1, scene.surfaceColor.data());
            glUniform4fv(brickPrimaryLoc_, 1, scene.primaryContainer.data());
            glUniform4fv(brickErrorInkLoc_, 1, scene.errorInk.data());
            glBindVertexArray(brickVao_);
            uploadBuffer(brickInstanceVbo_, brickCapacity_, brickData_);
            glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(brickData_.size() / 16));
        }
    }

    // ─── Pass 3B: 2D/2.5D/3D 解析球体 & 变大态陀螺折射环 ───
    if (!scene.balls.empty()) {
        orbData_.clear();
        orbData_.reserve(scene.balls.size() * 16U);
        for (const auto& ball : scene.balls) {
            const float qScale = ball.enlargeRatio > 0.01F ? 1.95F : 1.35F;
            orbData_.insert(orbData_.end(), {
                ball.x, ball.y, ball.radius, qScale,
                ball.vx, ball.vy, ball.enlargeRatio, ball.flash,
                ball.color[0], ball.color[1], ball.color[2], ball.color[3],
                ball.accentColor[0], ball.accentColor[1], ball.accentColor[2], ball.accentColor[3],
            });
        }
        glUseProgram(orbProgram_);
        glUniform2f(orbResLoc_, fW, fH);
        glUniform4f(orbTransformLoc_, originPxX, originPxY, pxPerUnit, scene.worldWidth);
        glUniform4f(orbBoundsYLoc_, scene.worldMinY, scene.worldMaxY, scene.overlayDim, scene.isDarkTheme);
        glUniform4f(orbViewLoc_, persp, relief, scene.fullBleed, 0.0F);
        glUniform2f(orbShakeLoc_, scene.shakeX, scene.shakeY);
        glUniform1f(orbTimeLoc_, scene.time);
        glUniform1f(orbIsDarkLoc_, scene.isDarkTheme);
        glUniform1f(orbOverlayDimLoc_, scene.overlayDim);
        glUniform4fv(orbPrimaryLoc_, 1, scene.primaryContainer.data());
        glUniform4fv(orbTertiaryLoc_, 1, scene.tertiaryContainer.data());
        glUniform4fv(orbSurfaceLoc_, 1, scene.surfaceColor.data());
        glBindVertexArray(orbVao_);
        uploadBuffer(orbInstanceVbo_, orbCapacity_, orbData_);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(orbData_.size() / 16));
    }

    // ─── Pass 4: 切面玻璃碎屑 & 光学星芒微粒 ───
    if (!scene.particles.empty()) {
        particleData_.clear();
        particleData_.reserve(scene.particles.size() * 9U);
        for (const auto& pt : scene.particles) {
            if (pt.alpha <= 0.005F) continue;
            particleData_.insert(particleData_.end(), {
                pt.x, pt.y, pt.size, pt.rotation,
                pt.r, pt.g, pt.b, pt.alpha * stageFade,
                pt.kind,
            });
        }
        if (!particleData_.empty()) {
            glUseProgram(particleProgram_);
            glUniform2f(partResLoc_, fW, fH);
            glUniform4f(partTransformLoc_, originPxX, originPxY, pxPerUnit, scene.worldWidth);
            glUniform4f(partBoundsYLoc_, scene.worldMinY, scene.worldMaxY, scene.overlayDim, scene.isDarkTheme);
            glUniform4f(partViewLoc_, persp, relief, scene.fullBleed, 0.0F);
            glUniform2f(partShakeLoc_, scene.shakeX, scene.shakeY);
            glUniform1f(partTimeLoc_, scene.time);
            glUniform1f(partIsDarkLoc_, scene.isDarkTheme);
            glBindVertexArray(particleVao_);
            uploadBuffer(particleInstanceVbo_, particleCapacity_, particleData_);
            glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(particleData_.size() / 9));
        }
    }

    glBindVertexArray(0);
}

void GlPinball3DRenderer::destroy() {
    if (stageProgram_) glDeleteProgram(stageProgram_);
    if (fxProgram_) glDeleteProgram(fxProgram_);
    if (brickProgram_) glDeleteProgram(brickProgram_);
    if (orbProgram_) glDeleteProgram(orbProgram_);
    if (particleProgram_) glDeleteProgram(particleProgram_);
    if (emptyVao_) glDeleteVertexArrays(1, &emptyVao_);
    if (quadVbo_) glDeleteBuffers(1, &quadVbo_);
    if (fxVao_) glDeleteVertexArrays(1, &fxVao_);
    if (fxInstanceVbo_) glDeleteBuffers(1, &fxInstanceVbo_);
    if (brickVao_) glDeleteVertexArrays(1, &brickVao_);
    if (brickInstanceVbo_) glDeleteBuffers(1, &brickInstanceVbo_);
    if (orbVao_) glDeleteVertexArrays(1, &orbVao_);
    if (orbInstanceVbo_) glDeleteBuffers(1, &orbInstanceVbo_);
    if (particleVao_) glDeleteVertexArrays(1, &particleVao_);
    if (particleInstanceVbo_) glDeleteBuffers(1, &particleInstanceVbo_);
    stageProgram_ = fxProgram_ = brickProgram_ = orbProgram_ = particleProgram_ = 0;
    emptyVao_ = quadVbo_ = fxVao_ = fxInstanceVbo_ = brickVao_ = brickInstanceVbo_ = 0;
    orbVao_ = orbInstanceVbo_ = particleVao_ = particleInstanceVbo_ = 0;
    fxCapacity_ = brickCapacity_ = orbCapacity_ = particleCapacity_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
