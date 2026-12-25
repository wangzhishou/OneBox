#include "GlSurvive3DRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxSurvive3D";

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

// ─── 1. 全屏透底光学星盘与场域反馈 Pass（零遮挡底板，严格 early-out，Premultiplied Alpha）──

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
uniform float uPxPerUnit;
uniform vec2 uWorldHalf;        // full-screen world half-width, half-height
uniform vec4 uDial;             // x=dialCenterZ, y=dialRadius, z=overlayDim, w=isDark
uniform vec2 uShake;
uniform vec4 uParams0;          // time, progress, dangerLevel, difficultyBlend
uniform vec2 uParams1;          // phasePulse, winProgress
uniform vec4 uPrimary;
uniform vec4 uOnPrimary;
uniform vec4 uOnTertiary;
uniform vec4 uOnNeutral;
uniform vec4 uPlayer;
uniform int uRippleCount;
uniform vec4 uRipples[6];       // x, z, age, kind
uniform int uTelegraphCount;
uniform vec4 uTelegraphs0[8];   // x, z, nx, nz
uniform float uTelegraphs1[8];  // intensity

void addLayer(inout vec3 premulRgb, inout float alpha, vec3 col, float a) {
    a = clamp(a, 0.0, 1.0);
    if (a <= 0.001) return;
    // Standard premultiplied over: src_over_dst
    premulRgb = col * a + premulRgb * (1.0 - a);
    alpha = a + alpha * (1.0 - a);
}

void main() {
    float time = uParams0.x;
    float progress = clamp(uParams0.y, 0.0, 1.0);
    float danger = clamp(uParams0.z, 0.0, 1.0);
    float diffBlend = clamp(uParams0.w, 0.0, 2.0);
    float phasePulse = uParams1.x;
    float winProg = uParams1.y;
    float dialCenterZ = uDial.x;
    float dialR = uDial.y;
    float overlayDim = uDial.z;
    float isDark = uDial.w;

    vec2 topDownPx = vec2(gl_FragCoord.x, uResolution.y - gl_FragCoord.y);
    vec2 centerPx = uResolution * 0.5;
    vec2 w = (topDownPx - centerPx) / max(uPxPerUnit, 1.0) - uShake;
    float pxUnit = 1.0 / max(uPxPerUnit, 1.0);
    float aa = max(pxUnit * 1.4, 0.0022);

    vec2 dialP = w - vec2(0.0, dialCenterZ);
    float r = length(dialP);
    float innerR = dialR * 0.60;
    float edgeDist = min(uWorldHalf.x - abs(w.x), uWorldHalf.y - abs(w.y));

    // 极速 Early-Out：绝大多数纯透明空白像素跳过全部三角函数与循环
    bool nearDial = (r >= innerR - 0.05 && r <= dialR + 0.14);
    bool nearDanger = (danger > 0.42 && edgeDist < 0.28);
    bool hasWaves = (phasePulse > 0.002 || winProg > 0.002);
    if (!nearDial && !nearDanger && !hasWaves && uRippleCount == 0 && uTelegraphCount == 0) {
        fragColor = vec4(0.0);
        return;
    }

    vec3 outRgb = vec3(0.0);
    float outA = 0.0;
    float dialFade = 1.0 - overlayDim * 0.45;

    // 1. 悬浮 30 秒精密刻蚀光学星盘（内部完全透出真实壁纸）
    if (nearDial) {
        vec3 inkCol = isDark > 0.5 ? mix(uPrimary.rgb, vec3(0.88, 0.93, 1.0), 0.52) : uOnNeutral.rgb;
        float ringMain = 1.0 - smoothstep(pxUnit * 0.85, pxUnit * 2.2, abs(r - dialR));
        float ringInner = 1.0 - smoothstep(pxUnit * 0.75, pxUnit * 2.0, abs(r - innerR));
        float ringOuter = 1.0 - smoothstep(pxUnit * 0.75, pxUnit * 2.0, abs(r - (dialR + 0.088)));

        float angCW = mod(atan(dialP.x, -dialP.y) + 6.2831853, 6.2831853);
        float normAng = angCW * 0.15915494; // 1 / 2pi
        float tickStep = 0.20943951;        // 2pi / 30
        float tickIdx = floor((angCW + tickStep * 0.5) / tickStep);
        float tickDelta = abs(angCW - tickIdx * tickStep);
        float mod10 = mod(tickIdx, 10.0);
        float mod5 = mod(tickIdx, 5.0);
        float isMajor = step(0.5, 1.0 - min(mod10, 10.0 - mod10));
        float isMid = step(0.5, 1.0 - min(mod5, 5.0 - mod5));
        float tickHalfLen = mix(0.017, mix(0.026, 0.042, isMajor), max(isMid, isMajor));
        float tickRadial = 1.0 - smoothstep(tickHalfLen - aa, tickHalfLen + aa, abs(r - (dialR + 0.040)));
        float tickAngular = 1.0 - smoothstep(pxUnit * 0.75, pxUnit * 1.9, tickDelta * max(r, 0.15));
        float tickMask = tickRadial * tickAngular;

        // 极淡四方位准线
        float crossH = (1.0 - smoothstep(pxUnit * 0.7, pxUnit * 1.8, abs(dialP.y)))
                     * smoothstep(innerR - 0.03, innerR, abs(dialP.x))
                     * (1.0 - smoothstep(dialR - 0.02, dialR + 0.02, abs(dialP.x)));
        float crossV = (1.0 - smoothstep(pxUnit * 0.7, pxUnit * 1.8, abs(dialP.x)))
                     * smoothstep(innerR - 0.03, innerR, abs(dialP.y))
                     * (1.0 - smoothstep(dialR - 0.02, dialR + 0.02, abs(dialP.y)));

        float etchA = (ringMain * 0.24 + ringInner * 0.12 + ringOuter * 0.09
                     + tickMask * mix(0.20, 0.36, isMajor) + (crossH + crossV) * 0.09)
                    * (isDark > 0.5 ? 0.92 : 0.68) * dialFade;
        addLayer(outRgb, outA, inkCol, etchA);

        // 实时 30 秒顺时针流光进度弧 + 前端微光晕
        if (progress > 0.001) {
            float arcBand = 1.0 - smoothstep(pxUnit * 1.7, pxUnit * 4.0, abs(r - dialR));
            float arcActive = smoothstep(progress + 0.004, progress - 0.004, normAng);
            vec3 progCol = progress < 0.333
                ? uOnPrimary.rgb
                : (progress < 0.666
                    ? mix(uOnPrimary.rgb, uOnTertiary.rgb, (progress - 0.333) * 3.0)
                    : mix(uOnTertiary.rgb, uPlayer.rgb, (progress - 0.666) * 3.0));
            if (isDark > 0.5) {
                progCol = mix(progCol, mix(uPrimary.rgb, vec3(0.95, 0.42, 0.44), smoothstep(0.55, 0.95, progress)), 0.58);
            }

            float headDist = abs(normAng - progress);
            headDist = min(headDist, 1.0 - headDist);
            float headGlow = exp(-headDist * headDist * 650.0) * exp(-(r - dialR) * (r - dialR) * 260.0);
            float litTick = tickMask * smoothstep(progress + 0.008, progress - 0.002, normAng);

            float progA = (arcBand * arcActive * (isDark > 0.5 ? 0.84 : 0.68)
                         + litTick * (isDark > 0.5 ? 0.72 : 0.52)
                         + headGlow * (isDark > 0.5 ? 0.82 : 0.42)) * dialFade;
            vec3 progBright = mix(progCol, vec3(1.0), headGlow * (isDark > 0.5 ? 0.55 : 0.25));
            addLayer(outRgb, outA, progBright, progA);
        }
    }

    // 2. 阶段跃迁扫波（10s / 20s）
    if (phasePulse > 0.002) {
        float sweepR = mix(0.25, 2.25, 1.0 - phasePulse);
        float dS = r - sweepR;
        if (abs(dS) < 0.22) {
            float sweepBand = exp(-dS * dS * 175.0) * phasePulse;
            vec3 sweepCol = diffBlend > 1.2 ? uPlayer.rgb : uOnTertiary.rgb;
            if (isDark > 0.5) sweepCol = mix(sweepCol, vec3(1.0), 0.40);
            addLayer(outRgb, outA, sweepCol, sweepBand * (isDark > 0.5 ? 0.52 : 0.30));
        }
    }

    // 3. 通关净化光波
    if (winProg > 0.002) {
        float wR = winProg * 2.6;
        float dW = r - wR;
        if (abs(dW) < 0.30) {
            float wBand = exp(-dW * dW * 72.0) * (1.0 - winProg * 0.75);
            vec3 winCol = mix(uPrimary.rgb, vec3(1.0, 0.95, 0.82), 0.48);
            addLayer(outRgb, outA, winCol, wBand * 0.68);
        }
    }

    // 4. 活跃焦散涟漪（仅循环活跃数量，空闲时 0 次迭代）
    for (int i = 0; i < 6; ++i) {
        if (i >= uRippleCount) break;
        vec4 rip = uRipples[i];
        float kind = rip.w;
        float maxAge = kind > 2.5 ? 4.0 : (kind > 0.5 ? 0.95 : 0.72);
        float t = clamp(rip.z / maxAge, 0.0, 1.0);
        float d = length(w - rip.xy);
        if (kind > 2.5) {
            float pulseR = 0.14 + 0.028 * sin(time * 4.5);
            float dd = d - pulseR;
            if (abs(dd) < 0.06) {
                float ring = exp(-dd * dd * 4200.0);
                addLayer(outRgb, outA, uPlayer.rgb, ring * 0.68 * dialFade);
            }
        } else if (kind > 0.5) {
            float rad1 = 0.08 + t * 1.15;
            float rad2 = 0.04 + t * 0.86;
            float d1 = d - rad1;
            float d2 = d - rad2;
            float w1 = abs(d1) < 0.12 ? exp(-d1 * d1 * 980.0) : 0.0;
            float w2 = abs(d2) < 0.09 ? exp(-d2 * d2 * 2400.0) * 0.65 : 0.0;
            float fade = (1.0 - t) * (1.0 - t) * smoothstep(0.0, 0.05, t);
            vec3 rCol = isDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.45) : uOnPrimary.rgb;
            addLayer(outRgb, outA, rCol, (w1 + w2) * fade * (isDark > 0.5 ? 0.84 : 0.54));
        } else {
            float rad = 0.06 + t * 0.44;
            float dd = d - rad;
            if (abs(dd) < 0.08) {
                float wave = exp(-dd * dd * 2800.0);
                float fade = (1.0 - t) * (1.0 - t) * smoothstep(0.0, 0.08, t);
                vec3 cCol = isDark > 0.5 ? mix(uPrimary.rgb, vec3(0.86, 0.96, 1.0), 0.42) : uOnPrimary.rgb;
                addLayer(outRgb, outA, cCol, wave * fade * (isDark > 0.5 ? 0.74 : 0.48));
            }
        }
    }

    // 5. 全屏边缘来袭微光预警（仅循环活跃数量）
    for (int i = 0; i < 8; ++i) {
        if (i >= uTelegraphCount) break;
        float inten = uTelegraphs1[i];
        vec4 tg = uTelegraphs0[i];
        vec2 dp = w - tg.xy;
        float along = dot(dp, tg.zw);
        if (along < -0.04 || along > 0.28) continue;
        float perp = length(dp - tg.zw * along);
        if (perp > 0.36) continue;
        float glow = exp(-perp * perp * 52.0) * exp(-max(along, 0.0) * 14.0) * smoothstep(-0.04, 0.01, along);
        vec3 tgCol = mix(uOnTertiary.rgb, uPlayer.rgb, clamp(diffBlend - 0.5, 0.0, 1.0));
        if (isDark > 0.5) tgCol = mix(tgCol, vec3(1.0, 0.84, 0.78), 0.38);
        addLayer(outRgb, outA, tgCol, glow * inten * (isDark > 0.5 ? 0.78 : 0.52));
    }

    // 6. 全屏视口边缘危险呼吸光晕
    if (nearDanger) {
        float dAmt = smoothstep(0.42, 0.95, danger);
        float breath = 0.72 + 0.28 * sin(time * 9.5);
        float edgeGlow = (1.0 - smoothstep(0.0, 0.26, edgeDist)) * dAmt * breath;
        vec3 dCol = isDark > 0.5 ? mix(uPlayer.rgb, vec3(0.95, 0.26, 0.30), 0.5) : uPlayer.rgb;
        addLayer(outRgb, outA, dCol, edgeGlow * (isDark > 0.5 ? 0.36 : 0.24));
    }

    fragColor = vec4(clamp(outRgb, 0.0, outA), clamp(outA, 0.0, 1.0));
}
)";

// ─── 2. 阴影 + 彗尾 + 玩家尾迹 + 擦身引力光丝 Pass（全屏无盒子裁剪，Premultiplied Alpha）──

constexpr const char* kFxVert = R"(#version 300 es
precision highp float;

layout(location=0) in vec2 aCorner;
layout(location=1) in vec4 iGeom;    // x, z, halfLenX, halfLenZ
layout(location=2) in vec4 iMeta;    // angle, kind (0=shadow,1=wake/trail,2=filament), alpha, extra
layout(location=3) in vec4 iColor;

uniform vec2 uResolution;
uniform float uPxPerUnit;
uniform vec2 uShake;

out vec2 vLocal;
out vec2 vWorld;
out float vKind;
out float vAlpha;
out vec4 vColor;

void main() {
    float c = cos(iMeta.x);
    float s = sin(iMeta.x);
    vec2 scaled = aCorner * 2.0 * iGeom.zw;
    vec2 rot = vec2(scaled.x * c - scaled.y * s, scaled.x * s + scaled.y * c);
    vec2 world = iGeom.xy + rot;
    vec2 px = uResolution * 0.5 + (world + uShake) * uPxPerUnit;
    vec2 ndc = vec2(px.x / uResolution.x * 2.0 - 1.0, 1.0 - px.y / uResolution.y * 2.0);
    gl_Position = vec4(ndc, 0.0, 1.0);
    vLocal = aCorner * 2.0;
    vWorld = world;
    vKind = iMeta.y;
    vAlpha = iMeta.z;
    vColor = iColor;
}
)";

constexpr const char* kFxFrag = R"(#version 300 es
precision highp float;

in vec2 vLocal;
in vec2 vWorld;
in float vKind;
in float vAlpha;
in vec4 vColor;

uniform float uTopFeatherZ;
uniform float uIsDark;

out vec4 fragColor;

void main() {
    // 顶部状态栏极轻柔渐隐，防止球影生硬压住状态栏时间
    float topMask = smoothstep(uTopFeatherZ - 0.16, uTopFeatherZ + 0.08, vWorld.y);
    if (topMask < 0.002) discard;

    if (vKind < 0.5) {
        vec2 pContact = vLocal + vec2(0.18, 0.22);
        vec2 pCast = vLocal - vec2(0.10, 0.12);
        float contact = exp(-dot(pContact, pContact) * 6.8) * 0.56;
        float castS = exp(-dot(pCast, pCast) * 3.1) * 0.44;
        float edgeFade = 1.0 - smoothstep(0.62, 1.0, dot(vLocal, vLocal));
        float a = clamp((contact + castS) * edgeFade * vAlpha * topMask, 0.0, 0.72);
        if (a < 0.002) discard;
        fragColor = vec4(vColor.rgb * a, a);
        return;
    }

    if (vKind < 1.5) {
        float along = clamp((vLocal.x + 1.0) * 0.5, 0.0, 1.0);
        float widthAt = mix(0.18, 0.92, pow(along, 0.65));
        float crossD = abs(vLocal.y) / max(widthAt, 0.05);
        float profile = exp(-crossD * crossD * 2.8) * smoothstep(0.0, 0.22, along) * (1.0 - smoothstep(0.84, 1.0, along));
        float a = clamp(profile * vAlpha * topMask, 0.0, 0.85);
        if (a < 0.002) discard;
        vec3 col = mix(vColor.rgb, vec3(1.0), profile * (uIsDark > 0.5 ? 0.34 : 0.16));
        fragColor = vec4(col * a, a);
        return;
    }

    float endFade = 1.0 - smoothstep(0.75, 1.0, abs(vLocal.x));
    float core = exp(-vLocal.y * vLocal.y * 28.0);
    float halo = exp(-vLocal.y * vLocal.y * 4.5) * 0.45;
    float a = clamp((core + halo) * endFade * vAlpha * topMask, 0.0, 0.95);
    if (a < 0.002) discard;
    vec3 col = mix(vColor.rgb, vec3(1.0), core * 0.72);
    fragColor = vec4(col * a, a);
}
)";

// ─── 3. 3D 解析射线球体 PBR + 玩家 3D 陀螺仪护盾折射环 + 3 段充能弧 Pass ─────────

constexpr const char* kOrbVert = R"(#version 300 es
precision highp float;

layout(location=0) in vec2 aCorner;
layout(location=1) in vec4 iGeom;    // x, z, radius, quadScale
layout(location=2) in vec4 iVelMeta; // vx, vz, style, pulse
layout(location=3) in vec4 iColor;   // rgba (a = alpha)
layout(location=4) in vec4 iAccent;

uniform vec2 uResolution;
uniform float uPxPerUnit;
uniform vec2 uShake;

out vec2 vLocal;
out vec2 vWorld;
out vec2 vVel;
out float vStyle;
out float vPulse;
out vec4 vColor;
out vec4 vAccent;

void main() {
    float r = iGeom.z;
    float qScale = iGeom.w;
    vec2 localUnits = aCorner * 2.0 * qScale;
    vec2 world = iGeom.xy + localUnits * r;
    vec2 px = uResolution * 0.5 + (world + uShake) * uPxPerUnit;
    vec2 ndc = vec2(px.x / uResolution.x * 2.0 - 1.0, 1.0 - px.y / uResolution.y * 2.0);
    gl_Position = vec4(ndc, 0.0, 1.0);
    vLocal = localUnits;
    vWorld = world;
    vVel = iVelMeta.xy;
    vStyle = iVelMeta.z;
    vPulse = iVelMeta.w;
    vColor = iColor;
    vAccent = iAccent;
}
)";

constexpr const char* kOrbFrag = R"(#version 300 es
precision highp float;

in vec2 vLocal;
in vec2 vWorld;
in vec2 vVel;
in float vStyle;
in float vPulse;
in vec4 vColor;
in vec4 vAccent;

uniform float uTopFeatherZ;
uniform float uTime;
uniform float uIsDark;
uniform vec4 uPlayerMeta0; // shieldCount, nearMissCharge, chargeFlash, invincibleRatio
uniform vec2 uPlayerMeta1; // touchActive, dangerLevel
uniform vec4 uPrimary;
uniform vec4 uOnPrimary;
uniform vec4 uSurface;
uniform vec4 uPlayer;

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
    if (abs(n.z) < 0.12) return;

    float zHit = -(p.x * n.x + p.y * n.y) / n.z;
    vec3 hitPos = vec3(p.x, p.y, zHit);
    float r3 = length(hitPos);
    float dRing = abs(r3 - ringR) - thickness;
    float aa = max(fwidth(dRing) * 1.15, 0.018);
    float mask = 1.0 - smoothstep(-aa, aa, dRing);
    if (mask < 0.002) return;

    float sweep = 0.5 + 0.5 * sin(atan(hitPos.y, hitPos.x) * 2.0 - uTime * 3.8 + yaw);
    float depthShade = clamp(0.68 + zHit * 0.24, 0.42, 1.18);
    float spec = pow(sweep, 5.0) * 0.65;
    vec3 col = ringTint * depthShade + vec3(1.0) * spec;
    float alpha = mask * (isDark > 0.5 ? 0.80 : 0.68) * clamp(0.75 + zHit * 0.18, 0.45, 1.0);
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
    bool isPlayer = vStyle > 3.5;

    // 顶部状态栏软渐隐（全屏沉浸的同时不遮挡状态栏时钟/电量）
    float topMask = isPlayer ? 1.0 : smoothstep(uTopFeatherZ - 0.14, uTopFeatherZ + 0.06, vWorld.y);
    if (topMask < 0.002) discard;

    vec2 p = vLocal;
    float speed = length(vVel);
    if (speed > 0.02) {
        vec2 dir = vVel / speed;
        float stretch = isPlayer ? clamp(speed * 0.030, 0.0, 0.080) : clamp(speed * 0.016, 0.0, 0.050);
        float along = dot(p, dir);
        vec2 perp = p - dir * along;
        p = dir * (along / (1.0 + stretch)) + perp * (1.0 + stretch * 0.48);
    }

    float r2 = dot(p, p);
    float r = sqrt(r2);
    float aa = max(fwidth(r) * 1.15, 0.014);
    float sphereMask = 1.0 - smoothstep(1.0 - aa, 1.0 + aa, r);
    float sphereZ = sqrt(max(0.0, 1.0 - min(r2, 1.0)));

    vec4 accum = vec4(0.0);

    if (isPlayer) {
        float shieldCount = uPlayerMeta0.x;
        float charge = uPlayerMeta0.y;
        float chargeFlash = uPlayerMeta0.z;
        float invRatio = uPlayerMeta0.w;
        float touchActive = uPlayerMeta1.x;
        float danger = uPlayerMeta1.y;

        // 玩家外围柔和解析光晕（替代昂贵的 3-pass 全屏 Bloom，深色下更通透）
        if (uIsDark > 0.5) {
            float halo = exp(-r2 * 1.05) * 0.26 * vColor.a;
            vec3 hCol = mix(vec3(0.88, 0.26, 0.30), uPrimary.rgb, invRatio * 0.65);
            accum = overBlend(vec4(hCol * halo, halo), accum);
        }

        // 防指尖遮挡 4 瓣精密光学准星环
        if (touchActive > 0.01) {
            float retR = 2.15;
            float retBand = 1.0 - smoothstep(0.018, 0.044, abs(length(vLocal) - retR));
            float ang = atan(vLocal.y, vLocal.x);
            float quad = abs(mod(ang + 0.785398, 1.570796) - 0.785398);
            float cornerArc = 1.0 - smoothstep(0.22, 0.30, quad);
            float retAlpha = retBand * cornerArc * touchActive * (uIsDark > 0.5 ? 0.58 : 0.44);
            vec3 retCol = uIsDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.52) : uOnPrimary.rgb;
            accum = overBlend(vec4(retCol * retAlpha, retAlpha), accum);
        }

        // 3 段擦身充能弧
        {
            float arcR = 1.38;
            float lr = length(vLocal);
            float arcBand = 1.0 - smoothstep(0.026, 0.056, abs(lr - arcR));
            if (arcBand > 0.002) {
                float angCW = mod(atan(vLocal.x, -vLocal.y) + 6.2831853, 6.2831853);
                float segSize = 2.0943951;
                float segIdx = floor(angCW / segSize);
                float localInSeg = mod(angCW, segSize) / segSize;
                float segMask = smoothstep(0.06, 0.11, localInSeg) * (1.0 - smoothstep(0.89, 0.94, localInSeg));
                bool filled = segIdx < charge - 0.1 || shieldCount >= 1.9;
                vec3 activeCol = uIsDark > 0.5
                    ? mix(uPrimary.rgb, vec3(0.92, 0.98, 1.0), 0.45 + chargeFlash * 0.45)
                    : mix(uOnPrimary.rgb, uPrimary.rgb, 0.18);
                vec3 emptyCol = uIsDark > 0.5 ? vec3(0.62, 0.68, 0.80) : uOnPrimary.rgb;
                float a = arcBand * segMask * (filled ? (0.78 + chargeFlash * 0.20) : (uIsDark > 0.5 ? 0.20 : 0.14)) * vColor.a;
                vec3 col = filled ? activeCol : emptyCol;
                accum = overBlend(vec4(col * a, a), accum);
            }
        }

        // 3D 陀螺仪护盾折射环（后半环）
        vec4 r1Behind = vec4(0.0), r1Front = vec4(0.0);
        vec4 r2Behind = vec4(0.0), r2Front = vec4(0.0);
        vec3 shieldTint1 = uIsDark > 0.5 ? mix(uPrimary.rgb, vec3(0.84, 0.96, 1.0), 0.48) : mix(uOnPrimary.rgb, uPrimary.rgb, 0.35);
        vec3 shieldTint2 = uIsDark > 0.5 ? mix(uPrimary.rgb, vec3(0.98, 0.92, 1.0), 0.40) : uOnPrimary.rgb;

        if (shieldCount > 0.5 || invRatio > 0.02) {
            float rScale = invRatio > 0.02 ? mix(1.68, 1.95, invRatio) : 1.66;
            evalGyroRing(vLocal, rScale, 0.062, 0.72, uTime * 1.45, shieldTint1, uIsDark, r1Behind, r1Front, sphereZ, sphereMask);
            accum = overBlend(r1Behind * vColor.a, accum);
        }
        if (shieldCount > 1.5) {
            evalGyroRing(vLocal, 1.82, 0.052, -0.78, -uTime * 1.25 + 1.1, shieldTint2, uIsDark, r2Behind, r2Front, sphereZ, sphereMask);
            accum = overBlend(r2Behind * vColor.a, accum);
        }

        // 玩家宝石核心本体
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
            float specSharp = pow(max(dot(N, Hkey), 0.0), 68.0) * 0.78;
            float specSoft = pow(max(dot(N, Hkey), 0.0), 14.0) * 0.20;
            float specFill = pow(max(dot(N, Hfill), 0.0), 22.0) * 0.12;
            float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.6);

            float innerCore = exp(-r2 * 2.4);
            float pulse = danger > 0.55 ? (0.5 + 0.5 * sin(uTime * 14.0)) * (danger - 0.55) : 0.0;
            vec3 rubyBase = uIsDark > 0.5
                ? mix(vColor.rgb * 0.58, vec3(0.84, 0.22, 0.26), 0.58)
                : vColor.rgb;
            vec3 baseGem = mix(rubyBase, mix(uPrimary.rgb, vec3(0.88, 0.96, 1.0), 0.45), invRatio * 0.60);
            vec3 coreGlow = mix(baseGem * 1.28 + vec3(0.18, 0.05, 0.04), vec3(1.0, 0.88, 0.82), 0.24 + invRatio * 0.32);

            vec3 lit = baseGem * (0.44 + keyDiff * 0.58 + fillDiff * 0.16)
                     + coreGlow * innerCore * (uIsDark > 0.5 ? (0.30 + pulse * 0.24) : (0.34 + pulse * 0.28))
                     + vec3(1.0, 0.98, 0.96) * (specSharp * 0.86 + specSoft * 0.72 + specFill * 0.65)
                     + mix(baseGem * 1.35, vec3(1.0), 0.52) * fresnel * (uIsDark > 0.5 ? 0.54 : 0.42)
                     + mix(uPrimary.rgb, vec3(1.0), 0.45) * rimDiff * 0.10;

            float a = sphereMask * vColor.a;
            accum = overBlend(vec4(clamp(lit, 0.0, 1.0) * a, a), accum);
        }

        // 3D 护盾前半环（真 3D 前后遮挡）
        accum = overBlend(r1Front * vColor.a, accum);
        accum = overBlend(r2Front * vColor.a, accum);

        if (accum.a < 0.002) discard;
        fragColor = accum;
        return;
    }

    if (sphereMask < 0.002) discard;

    vec3 N = normalize(vec3(p.x, p.y, sphereZ));
    vec3 V = vec3(0.0, 0.0, 1.0);
    vec3 keyL = normalize(vec3(-0.42, -0.38, 0.82));
    vec3 fillL = normalize(vec3(0.64, 0.50, 0.48));
    vec3 rimL = normalize(vec3(0.18, -0.78, 0.50));

    float keyDiff = max(dot(N, keyL), 0.0);
    float fillDiff = max(dot(N, fillL), 0.0);
    float rimDiff = max(dot(N, rimL), 0.0);
    float wrapDiff = clamp((dot(N, keyL) + 0.45) / 1.45, 0.0, 1.0);

    vec3 Hkey = normalize(keyL + V);
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.8);

    vec3 albedo = vColor.rgb;
    float specPower = 38.0;
    float specBoost = 0.44;
    float fresnelBoost = uIsDark > 0.5 ? 0.50 : 0.32;
    vec3 emissiveTerm = vec3(0.0);

    if (vStyle > 0.5 && vStyle < 1.5) {
        vec2 moveDir = speed > 0.01 ? vVel / speed : vec2(0.0, 1.0);
        float eq = dot(p, moveDir);
        float band = 1.0 - smoothstep(0.11, 0.21, abs(eq));
        albedo = mix(albedo, mix(vAccent.rgb, vec3(0.96, 0.97, 1.0), uIsDark > 0.5 ? 0.44 : 0.14), band * 0.52);
        specPower = mix(42.0, 82.0, band);
        specBoost = mix(0.46, 0.72, band);
    } else if (vStyle >= 1.5 && vStyle < 2.5) {
        float innerCore = exp(-r2 * 3.4);
        float beat = 0.72 + 0.28 * sin(uTime * 8.0 + vWorld.x * 4.0);
        albedo = mix(albedo, vAccent.rgb, 0.30);
        emissiveTerm = mix(uPlayer.rgb, vec3(1.0, 0.86, 0.78), 0.35) * innerCore * beat * (uIsDark > 0.5 ? 0.62 : 0.34);
        specPower = 64.0;
        specBoost = 0.64;
        fresnelBoost = uIsDark > 0.5 ? 0.60 : 0.38;
    } else if (vStyle >= 2.5) {
        specPower = 54.0;
        specBoost = 0.54;
    }

    float spec = pow(max(dot(N, Hkey), 0.0), specPower) * specBoost;
    float broadSpec = pow(max(dot(N, Hkey), 0.0), 12.0) * 0.12;
    vec3 ambientBounce = mix(uSurface.rgb, albedo, 0.45) * (uIsDark > 0.5 ? 0.30 : 0.44);

    vec3 lit = albedo * (0.48 + wrapDiff * 0.48 + fillDiff * 0.16)
             + ambientBounce * (1.0 - keyDiff) * 0.35
             + vec3(1.0, 0.99, 0.97) * (spec + broadSpec)
             + mix(albedo * 1.25, vec3(1.0), 0.65) * fresnel * fresnelBoost
             + vAccent.rgb * rimDiff * (uIsDark > 0.5 ? 0.20 : 0.06)
             + emissiveTerm;

    if (vPulse > 0.01) {
        vec3 flashCol = uIsDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.65) : mix(uOnPrimary.rgb, vec3(1.0), 0.55);
        lit = mix(lit, flashCol, (0.35 + fresnel * 0.65) * vPulse);
    }

    float outA = sphereMask * vColor.a * topMask;
    fragColor = vec4(clamp(lit, 0.0, 1.0) * outA, outA);
}
)";

// ─── 4. 3D 光学微粒 Pass ─────────────────────────────────────────────────────

constexpr const char* kParticleVert = R"(#version 300 es
precision highp float;

layout(location=0) in vec2 aCorner;
layout(location=1) in vec4 iGeom;   // x, z, size, kind
layout(location=2) in vec4 iColor;  // r, g, b, a

uniform vec2 uResolution;
uniform float uPxPerUnit;
uniform vec2 uShake;

out vec2 vLocal;
out float vKind;
out vec4 vColor;

void main() {
    vec2 world = iGeom.xy + aCorner * 2.0 * iGeom.z;
    vec2 px = uResolution * 0.5 + (world + uShake) * uPxPerUnit;
    vec2 ndc = vec2(px.x / uResolution.x * 2.0 - 1.0, 1.0 - px.y / uResolution.y * 2.0);
    gl_Position = vec4(ndc, 0.0, 1.0);
    vLocal = aCorner * 2.0;
    vKind = iGeom.w;
    vColor = iColor;
}
)";

constexpr const char* kParticleFrag = R"(#version 300 es
precision highp float;

in vec2 vLocal;
in float vKind;
in vec4 vColor;

uniform float uIsDark;

out vec4 fragColor;

void main() {
    float r = length(vLocal);
    if (r > 1.0) discard;
    float shape;
    if (vKind > 0.5 && vKind < 1.5) {
        float d = abs(vLocal.x) + abs(vLocal.y);
        shape = 1.0 - smoothstep(0.55, 0.92, d);
    } else {
        float core = exp(-r * r * 5.2);
        float crossStar = exp(-abs(vLocal.x) * 8.0 - abs(vLocal.y) * 2.4) * 0.45
                        + exp(-abs(vLocal.y) * 8.0 - abs(vLocal.x) * 2.4) * 0.45;
        shape = clamp(core + crossStar * (1.0 - r), 0.0, 1.0);
    }
    float a = clamp(shape * vColor.a, 0.0, 0.96);
    if (a < 0.002) discard;
    vec3 col = mix(vColor.rgb, vec3(1.0), shape * (uIsDark > 0.5 ? 0.55 : 0.30));
    fragColor = vec4(col * a, a);
}
)";

}  // namespace

GlSurvive3DRenderer::~GlSurvive3DRenderer() {
    destroy();
}

bool GlSurvive3DRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    stageProgram_ = linkProgram(kFullscreenVert, kStageFrag);
    fxProgram_ = linkProgram(kFxVert, kFxFrag);
    orbProgram_ = linkProgram(kOrbVert, kOrbFrag);
    particleProgram_ = linkProgram(kParticleVert, kParticleFrag);
    if (!stageProgram_ || !fxProgram_ || !orbProgram_ || !particleProgram_) {
        destroy();
        initialized_ = true;
        ready_ = false;
        return false;
    }

    stageResLoc_ = glGetUniformLocation(stageProgram_, "uResolution");
    stagePxPerUnitLoc_ = glGetUniformLocation(stageProgram_, "uPxPerUnit");
    stageWorldHalfLoc_ = glGetUniformLocation(stageProgram_, "uWorldHalf");
    stageDialLoc_ = glGetUniformLocation(stageProgram_, "uDial");
    stageShakeLoc_ = glGetUniformLocation(stageProgram_, "uShake");
    stageParams0Loc_ = glGetUniformLocation(stageProgram_, "uParams0");
    stageParams1Loc_ = glGetUniformLocation(stageProgram_, "uParams1");
    stagePrimaryLoc_ = glGetUniformLocation(stageProgram_, "uPrimary");
    stageOnPrimaryLoc_ = glGetUniformLocation(stageProgram_, "uOnPrimary");
    stageOnTertiaryLoc_ = glGetUniformLocation(stageProgram_, "uOnTertiary");
    stageOnNeutralLoc_ = glGetUniformLocation(stageProgram_, "uOnNeutral");
    stagePlayerLoc_ = glGetUniformLocation(stageProgram_, "uPlayer");
    stageRippleCountLoc_ = glGetUniformLocation(stageProgram_, "uRippleCount");
    stageRipplesLoc_ = glGetUniformLocation(stageProgram_, "uRipples");
    stageTelegraphCountLoc_ = glGetUniformLocation(stageProgram_, "uTelegraphCount");
    stageTelegraphs0Loc_ = glGetUniformLocation(stageProgram_, "uTelegraphs0");
    stageTelegraphs1Loc_ = glGetUniformLocation(stageProgram_, "uTelegraphs1");

    fxResLoc_ = glGetUniformLocation(fxProgram_, "uResolution");
    fxPxPerUnitLoc_ = glGetUniformLocation(fxProgram_, "uPxPerUnit");
    fxShakeLoc_ = glGetUniformLocation(fxProgram_, "uShake");
    fxTopFeatherZLoc_ = glGetUniformLocation(fxProgram_, "uTopFeatherZ");
    fxIsDarkLoc_ = glGetUniformLocation(fxProgram_, "uIsDark");

    orbResLoc_ = glGetUniformLocation(orbProgram_, "uResolution");
    orbPxPerUnitLoc_ = glGetUniformLocation(orbProgram_, "uPxPerUnit");
    orbShakeLoc_ = glGetUniformLocation(orbProgram_, "uShake");
    orbTopFeatherZLoc_ = glGetUniformLocation(orbProgram_, "uTopFeatherZ");
    orbTimeLoc_ = glGetUniformLocation(orbProgram_, "uTime");
    orbIsDarkLoc_ = glGetUniformLocation(orbProgram_, "uIsDark");
    orbPlayerMeta0Loc_ = glGetUniformLocation(orbProgram_, "uPlayerMeta0");
    orbPlayerMeta1Loc_ = glGetUniformLocation(orbProgram_, "uPlayerMeta1");
    orbPrimaryLoc_ = glGetUniformLocation(orbProgram_, "uPrimary");
    orbOnPrimaryLoc_ = glGetUniformLocation(orbProgram_, "uOnPrimary");
    orbSurfaceLoc_ = glGetUniformLocation(orbProgram_, "uSurface");
    orbPlayerLoc_ = glGetUniformLocation(orbProgram_, "uPlayer");

    partResLoc_ = glGetUniformLocation(particleProgram_, "uResolution");
    partPxPerUnitLoc_ = glGetUniformLocation(particleProgram_, "uPxPerUnit");
    partShakeLoc_ = glGetUniformLocation(particleProgram_, "uShake");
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
    constexpr GLsizei partStride = 8 * sizeof(float);
    for (GLuint loc = 1; loc <= 2; ++loc) {
        glEnableVertexAttribArray(loc);
        glVertexAttribPointer(loc, 4, GL_FLOAT, GL_FALSE, partStride, reinterpret_cast<void*>((loc - 1) * 4 * sizeof(float)));
        glVertexAttribDivisor(loc, 1);
    }

    glBindVertexArray(0);
    ready_ = true;
    return true;
}

void GlSurvive3DRenderer::uploadBuffer(GLuint vbo, std::size_t& capacity, const std::vector<float>& data) {
    glBindBuffer(GL_ARRAY_BUFFER, vbo);
    const GLsizeiptr byteSize = static_cast<GLsizeiptr>(data.size() * sizeof(float));
    if (data.size() > capacity) {
        capacity = std::max(data.size(), capacity * 2);
        glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(capacity * sizeof(float)), nullptr, GL_DYNAMIC_DRAW);
    }
    glBufferSubData(GL_ARRAY_BUFFER, 0, byteSize, data.data());
}

void GlSurvive3DRenderer::draw(const Survive3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized()) return;

    const float fW = static_cast<float>(std::max(1, width));
    const float fH = static_cast<float>(std::max(1, height));
    const float pxPerUnit = std::min(fW / (2.0F * scene.worldHalfW), fH / (2.0F * scene.worldHalfH));

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);

    // ─── Pass 1: 全屏透底光学星盘与场域反馈 ───
    glDisable(GL_BLEND);
    glUseProgram(stageProgram_);
    glUniform2f(stageResLoc_, fW, fH);
    glUniform1f(stagePxPerUnitLoc_, pxPerUnit);
    glUniform2f(stageWorldHalfLoc_, scene.worldHalfW, scene.worldHalfH);
    glUniform4f(stageDialLoc_, scene.dialCenterZ, scene.dialRadius, scene.overlayDim, scene.isDarkTheme);
    glUniform2f(stageShakeLoc_, scene.shakeX, scene.shakeZ);
    glUniform4f(stageParams0Loc_, scene.time, scene.progress, scene.dangerLevel, scene.difficultyBlend);
    glUniform2f(stageParams1Loc_, scene.phasePulse, scene.winProgress);
    glUniform4fv(stagePrimaryLoc_, 1, scene.primaryContainer.data());
    glUniform4fv(stageOnPrimaryLoc_, 1, scene.onPrimaryContainer.data());
    glUniform4fv(stageOnTertiaryLoc_, 1, scene.onTertiaryContainer.data());
    glUniform4fv(stageOnNeutralLoc_, 1, scene.onNeutralContainer.data());
    glUniform4fv(stagePlayerLoc_, 1, scene.playerColor.data());

    const int rippleCount = static_cast<int>(std::min<std::uint32_t>(scene.rippleCount, Survive3DScene::kMaxRipples));
    glUniform1i(stageRippleCountLoc_, rippleCount);
    if (rippleCount > 0) {
        std::array<float, Survive3DScene::kMaxRipples * 4> rippleArr{};
        for (int i = 0; i < rippleCount; ++i) {
            rippleArr[i * 4 + 0] = scene.ripples[i].x;
            rippleArr[i * 4 + 1] = scene.ripples[i].z;
            rippleArr[i * 4 + 2] = scene.ripples[i].ageSeconds;
            rippleArr[i * 4 + 3] = scene.ripples[i].kind;
        }
        glUniform4fv(stageRipplesLoc_, rippleCount, rippleArr.data());
    }

    const int telegraphCount = static_cast<int>(std::min<std::uint32_t>(scene.telegraphCount, Survive3DScene::kMaxTelegraphs));
    glUniform1i(stageTelegraphCountLoc_, telegraphCount);
    if (telegraphCount > 0) {
        std::array<float, Survive3DScene::kMaxTelegraphs * 4> tg0{};
        std::array<float, Survive3DScene::kMaxTelegraphs> tg1{};
        for (int i = 0; i < telegraphCount; ++i) {
            tg0[i * 4 + 0] = scene.telegraphs[i].x;
            tg0[i * 4 + 1] = scene.telegraphs[i].z;
            tg0[i * 4 + 2] = scene.telegraphs[i].nx;
            tg0[i * 4 + 3] = scene.telegraphs[i].nz;
            tg1[i] = scene.telegraphs[i].intensity;
        }
        glUniform4fv(stageTelegraphs0Loc_, telegraphCount, tg0.data());
        glUniform1fv(stageTelegraphs1Loc_, telegraphCount, tg1.data());
    }

    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    // 预乘 Alpha 叠加后续光学层
    glEnable(GL_BLEND);
    glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    // ─── Pass 2: 解析软阴影 + 彗尾 + 玩家光带 + 擦身细丝 ───
    fxData_.clear();
    const std::array<float, 3> shadowTint = scene.isDarkTheme > 0.5F
        ? std::array<float, 3>{0.01F, 0.015F, 0.03F}
        : std::array<float, 3>{
            scene.onNeutralContainer[0] * 0.42F,
            scene.onNeutralContainer[1] * 0.45F,
            scene.onNeutralContainer[2] * 0.55F,
        };
    const float shadowAlphaBase = scene.isDarkTheme > 0.5F ? 0.48F : 0.26F;
    const float playerAlpha = 1.0F - std::clamp(scene.overlayDim, 0.0F, 1.0F) * 0.56F;

    auto pushFx = [&](float x, float z, float hx, float hz, float angle, float kind, float alpha, float extra,
                      float r, float g, float b) {
        fxData_.insert(fxData_.end(), {x, z, hx, hz, angle, kind, alpha, extra, r, g, b, 1.0F});
    };

    for (const auto& orb : scene.orbs) {
        const float sRad = orb.radius * 1.48F;
        pushFx(
            orb.x + orb.radius * 0.42F,
            orb.z + orb.radius * 0.54F,
            sRad, sRad, 0.0F, 0.0F,
            shadowAlphaBase * orb.alpha, 0.0F,
            shadowTint[0], shadowTint[1], shadowTint[2]
        );
    }
    {
        const float pRad = scene.playerRadius * 1.56F;
        pushFx(
            scene.playerX + scene.playerRadius * 0.46F,
            scene.playerZ + scene.playerRadius * 0.58F,
            pRad, pRad, 0.0F, 0.0F,
            shadowAlphaBase * 1.15F * playerAlpha, 0.0F,
            shadowTint[0], shadowTint[1], shadowTint[2]
        );
    }

    for (const auto& orb : scene.orbs) {
        if (orb.style < 0.5F || orb.style > 2.5F) continue;
        const float spd = std::hypot(orb.vx, orb.vz);
        if (spd < 0.25F) continue;
        const float wakeLen = std::clamp(orb.radius * (1.2F + spd * 0.72F), orb.radius * 1.2F, orb.radius * 3.4F);
        const float angle = std::atan2(orb.vz, orb.vx);
        const float dirX = orb.vx / spd;
        const float dirZ = orb.vz / spd;
        pushFx(
            orb.x - dirX * (wakeLen * 0.72F),
            orb.z - dirZ * (wakeLen * 0.72F),
            wakeLen * 0.85F, orb.radius * 0.78F, angle, 1.0F,
            (scene.isDarkTheme > 0.5F ? 0.36F : 0.24F) * orb.alpha, 0.0F,
            orb.color[0], orb.color[1], orb.color[2]
        );
    }

    if (scene.trailCount >= 2U) {
        const std::uint32_t count = std::min<std::uint32_t>(scene.trailCount, Survive3DScene::kMaxTrail);
        for (std::uint32_t i = 0; i + 1U < count; ++i) {
            const auto& a = scene.trail[i];
            const auto& b = scene.trail[i + 1U];
            if (a.alpha <= 0.01F && b.alpha <= 0.01F) continue;
            const float dx = b.x - a.x;
            const float dz = b.z - a.z;
            const float segLen = std::hypot(dx, dz);
            if (segLen < 0.001F) continue;
            const float angle = std::atan2(dz, dx);
            const float t = static_cast<float>(i + 1U) / static_cast<float>(count);
            const float segAlpha = std::max(a.alpha, b.alpha) * (scene.isDarkTheme > 0.5F ? 0.44F : 0.30F) * t * playerAlpha;
            pushFx(
                (a.x + b.x) * 0.5F, (a.z + b.z) * 0.5F,
                std::max(segLen * 0.65F, scene.playerRadius * 0.45F),
                scene.playerRadius * (0.28F + 0.52F * t),
                angle, 1.0F, segAlpha, 0.0F,
                scene.playerColor[0], scene.playerColor[1], scene.playerColor[2]
            );
        }
    }

    for (const auto& fil : scene.filaments) {
        if (fil.alpha <= 0.01F) continue;
        const float dx = fil.x1 - fil.x0;
        const float dz = fil.z1 - fil.z0;
        const float len = std::hypot(dx, dz);
        if (len < 0.005F) continue;
        const auto& fCol = scene.isDarkTheme > 0.5F ? scene.primaryContainer : scene.onPrimaryContainer;
        pushFx(
            (fil.x0 + fil.x1) * 0.5F, (fil.z0 + fil.z1) * 0.5F,
            len * 0.52F, 0.028F, std::atan2(dz, dx), 2.0F, fil.alpha * 0.92F, 0.0F,
            fCol[0], fCol[1], fCol[2]
        );
    }

    if (!fxData_.empty()) {
        glUseProgram(fxProgram_);
        glUniform2f(fxResLoc_, fW, fH);
        glUniform1f(fxPxPerUnitLoc_, pxPerUnit);
        glUniform2f(fxShakeLoc_, scene.shakeX, scene.shakeZ);
        glUniform1f(fxTopFeatherZLoc_, scene.topFeatherZ);
        glUniform1f(fxIsDarkLoc_, scene.isDarkTheme);
        glBindVertexArray(fxVao_);
        uploadBuffer(fxInstanceVbo_, fxCapacity_, fxData_);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(fxData_.size() / 12));
    }

    // ─── Pass 3: 3D 球体 + 玩家陀螺护盾 ───
    orbData_.clear();
    orbData_.reserve((scene.orbs.size() + 1U) * 16U);
    for (const auto& orb : scene.orbs) {
        orbData_.insert(orbData_.end(), {
            orb.x, orb.z, orb.radius, 1.12F,
            orb.vx, orb.vz, orb.style, orb.pulse,
            orb.color[0], orb.color[1], orb.color[2], orb.alpha,
            orb.accentColor[0], orb.accentColor[1], orb.accentColor[2], orb.accentColor[3],
        });
    }
    orbData_.insert(orbData_.end(), {
        scene.playerX, scene.playerZ, scene.playerRadius, 2.55F,
        scene.playerVx, scene.playerVz, 4.0F, scene.chargeFlash,
        scene.playerColor[0], scene.playerColor[1], scene.playerColor[2], playerAlpha,
        scene.onErrorContainer[0], scene.onErrorContainer[1], scene.onErrorContainer[2], 1.0F,
    });

    glUseProgram(orbProgram_);
    glUniform2f(orbResLoc_, fW, fH);
    glUniform1f(orbPxPerUnitLoc_, pxPerUnit);
    glUniform2f(orbShakeLoc_, scene.shakeX, scene.shakeZ);
    glUniform1f(orbTopFeatherZLoc_, scene.topFeatherZ);
    glUniform1f(orbTimeLoc_, scene.time);
    glUniform1f(orbIsDarkLoc_, scene.isDarkTheme);
    glUniform4f(
        orbPlayerMeta0Loc_,
        static_cast<float>(scene.shieldCount),
        static_cast<float>(scene.nearMissCharge),
        scene.chargeFlash,
        scene.invincibleRatio
    );
    glUniform2f(orbPlayerMeta1Loc_, scene.touchActive, scene.dangerLevel);
    glUniform4fv(orbPrimaryLoc_, 1, scene.primaryContainer.data());
    glUniform4fv(orbOnPrimaryLoc_, 1, scene.onPrimaryContainer.data());
    glUniform4fv(orbSurfaceLoc_, 1, scene.surfaceColor.data());
    glUniform4fv(orbPlayerLoc_, 1, scene.playerColor.data());
    glBindVertexArray(orbVao_);
    uploadBuffer(orbInstanceVbo_, orbCapacity_, orbData_);
    glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(orbData_.size() / 16));

    // ─── Pass 4: 光学微粒 ───
    if (!scene.particles.empty()) {
        particleData_.clear();
        particleData_.reserve(scene.particles.size() * 8U);
        for (const auto& pt : scene.particles) {
            if (pt.alpha <= 0.005F) continue;
            particleData_.insert(particleData_.end(), {
                pt.x, pt.z, pt.size, pt.kind,
                pt.r, pt.g, pt.b, pt.alpha,
            });
        }
        if (!particleData_.empty()) {
            glUseProgram(particleProgram_);
            glUniform2f(partResLoc_, fW, fH);
            glUniform1f(partPxPerUnitLoc_, pxPerUnit);
            glUniform2f(partShakeLoc_, scene.shakeX, scene.shakeZ);
            glUniform1f(partIsDarkLoc_, scene.isDarkTheme);
            glBindVertexArray(particleVao_);
            uploadBuffer(particleInstanceVbo_, particleCapacity_, particleData_);
            glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(particleData_.size() / 8));
        }
    }

    glBindVertexArray(0);
}

void GlSurvive3DRenderer::destroy() {
    if (stageProgram_) glDeleteProgram(stageProgram_);
    if (fxProgram_) glDeleteProgram(fxProgram_);
    if (orbProgram_) glDeleteProgram(orbProgram_);
    if (particleProgram_) glDeleteProgram(particleProgram_);
    if (emptyVao_) glDeleteVertexArrays(1, &emptyVao_);
    if (quadVbo_) glDeleteBuffers(1, &quadVbo_);
    if (fxVao_) glDeleteVertexArrays(1, &fxVao_);
    if (fxInstanceVbo_) glDeleteBuffers(1, &fxInstanceVbo_);
    if (orbVao_) glDeleteVertexArrays(1, &orbVao_);
    if (orbInstanceVbo_) glDeleteBuffers(1, &orbInstanceVbo_);
    if (particleVao_) glDeleteVertexArrays(1, &particleVao_);
    if (particleInstanceVbo_) glDeleteBuffers(1, &particleInstanceVbo_);
    stageProgram_ = fxProgram_ = orbProgram_ = particleProgram_ = 0;
    emptyVao_ = quadVbo_ = fxVao_ = fxInstanceVbo_ = orbVao_ = orbInstanceVbo_ = particleVao_ = particleInstanceVbo_ = 0;
    fxCapacity_ = orbCapacity_ = particleCapacity_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
