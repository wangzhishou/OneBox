#pragma once

namespace onebox::android::pinball_shader {

// ─── 1. 透底光学聚光台面、底盾光膜、连击流光条与焦散涟漪 Pass ──────────────────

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
uniform vec4 uView;            // persp, relief, fullBleed, verticalScale
uniform vec2 uShake;
uniform vec4 uParams0;         // time, comboIntensity, dangerPulse, winProgress
uniform vec4 uParams1;         // comboProgress, shieldCharges, shieldFlash, fastForward
uniform vec4 uPrimary;
uniform vec4 uOnPrimary;
uniform vec4 uOnTertiary;
uniform vec4 uOnNeutral;
uniform vec4 uErrorInk;
uniform int uRippleCount;
uniform vec4 uRipples[8];      // x, y, age, kind
uniform sampler2D uNoiseTex;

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

    float comboProg = uParams1.x;
    float shieldCharges = uParams1.y;
    float shieldFlash = uParams1.z;

    // 精确可逆单应透视反算（2D 下 persp=0 退化为纯线性映射）
    vec2 topDownPx = vec2(gl_FragCoord.x, uResolution.y - gl_FragCoord.y);
    float spanY = max(1.0, maxY - minY);
    float k = persp * 0.36;
    float scaleY = uView.w;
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
    bool inPlayX = w.x >= -18.0 && w.x <= worldW + 18.0;
    bool inPlayY = w.y >= minY - 18.0 && w.y <= maxY + 42.0;
    bool inStage = inPlayX && inPlayY;

    bool hasWin = winProg > 0.002 && w.x > -40.0;
    if (!inStage && !hasWin && uRippleCount == 0 && overlayDim < 0.01) {
        fragColor = vec4(0.0);
        return;
    }

    vec3 outRgb = vec3(0.0);
    float outA = 0.0;
    float stageFade = 1.0 - overlayDim * 0.52;

    if (inStage) {
        vec2 uv = (w - vec2(0.0, minY)) / vec2(worldW, spanY);

        // 0. 无框光学舞台聚光池：极清透径向主题柔光，给琉璃砖阵提供空间锚定且绝不遮盖 App 背景
        vec2 railCenter = vec2(worldW * 0.5, (minY + maxY) * 0.5);
        vec2 railHalf = vec2(worldW * 0.5 - 2.0, (maxY - minY) * 0.5 - 2.0);
        float railCorner = fullBleed > 0.5 ? (persp > 0.15 ? 22.0 : 10.0) : 28.0;
        float dRail = sdRoundRect(w - railCenter, railHalf, railCorner);
        float insideDeck = 1.0 - smoothstep(-unitPerPx * 1.5, unitPerPx * 1.5, dRail);

        // 上方主聚光 + 下方挡板微弱地平反射光，消除浅色死白与深色死黑
        vec2 spotDelta = (uv - vec2(0.50, 0.34)) * vec2(1.15, 1.35);
        float spot = exp(-dot(spotDelta, spotDelta) * 2.2);
        vec2 lowerDelta = (uv - vec2(0.50, 0.90)) * vec2(1.1, 3.8);
        float lowerGlow = exp(-dot(lowerDelta, lowerDelta) * 2.6) * (0.45 + 0.55 * combo);

        vec3 spotCol = isDark > 0.5
            ? mix(uPrimary.rgb, uOnPrimary.rgb, 0.35)
            : mix(uPrimary.rgb, vec3(1.0), 0.42);
        float spotAlpha = insideDeck * (spot * (isDark > 0.5 ? 0.11 : 0.10) + lowerGlow * (isDark > 0.5 ? 0.10 : 0.08)) * stageFade;
        // 极细蓝噪声防渐变色带
        float grain = (texture(uNoiseTex, gl_FragCoord.xy / 64.0).r - 0.5) * 0.014;
        addLayer(outRgb, outA, clamp(spotCol + vec3(grain), 0.0, 1.0), spotAlpha);

        // 2.5D / 3D 模式下补充极克制纵深台面与微网格
        if (persp > 0.08) {
            float bottomFade = 1.0 - smoothstep(maxY - 120.0, maxY - 4.0, w.y);
            float deckA = insideDeck * bottomFade * (0.06 + 0.08 * persp) * stageFade;
            addLayer(outRgb, outA, spotCol, deckA);

            if (persp > 0.35) {
                float gridFade = smoothstep(0.35, 0.85, persp) * insideDeck * bottomFade;
                float gx = abs(fract(w.x / 90.0 + 0.5) - 0.5) * 90.0;
                float gy = abs(fract((w.y - minY) / 90.0 + 0.5) - 0.5) * 90.0;
                float lineX = 1.0 - smoothstep(unitPerPx * 0.55, unitPerPx * 1.45, gx);
                float lineY = 1.0 - smoothstep(unitPerPx * 0.55, unitPerPx * 1.45, gy);
                float gridMask = max(lineX, lineY) * gridFade;
                vec3 gridCol = isDark > 0.5 ? mix(uPrimary.rgb, vec3(0.88, 0.94, 1.0), 0.45) : uOnNeutral.rgb;
                addLayer(outRgb, outA, gridCol, gridMask * (isDark > 0.5 ? 0.09 : 0.045) * stageFade);
            }
        }

        // Pad 非全出血或 3D 模式保留极柔和雾化边界光，竖屏 2D 彻底去掉廉价硬线框
        if (fullBleed < 0.5 || persp > 0.25) {
            float bottomOpen = 1.0 - smoothstep(maxY - 96.0, maxY - 16.0, w.y);
            float hairline = (1.0 - smoothstep(unitPerPx * 0.8, unitPerPx * 2.0, abs(dRail))) * bottomOpen;
            vec3 railInk = isDark > 0.5 ? mix(uPrimary.rgb, vec3(0.90, 0.95, 1.0), 0.42) : uOnPrimary.rgb;
            float vis = fullBleed < 0.5 ? 0.16 : smoothstep(0.25, 0.85, persp) * 0.22;
            addLayer(outRgb, outA, mix(railInk, uOnTertiary.rgb, combo * 0.35), hairline * vis * stageFade);
        }

        // 1. 挡板滑轨微光地平线（克制的 1px 悬浮光学轨道，取代两侧杂乱刻度线）
        float trackY = maxY - 46.0;
        float dTrack = abs(w.y - trackY);
        if (dTrack < 16.0) {
            float xMask = 1.0 - smoothstep(worldW * 0.36, worldW * 0.48, abs(w.x - worldW * 0.5));
            float coreLine = (1.0 - smoothstep(unitPerPx * 0.55, unitPerPx * 1.6, dTrack)) * xMask;
            float softBand = exp(-dTrack * dTrack * 0.045) * xMask;
            vec3 trackCol = isDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.35) : uOnPrimary.rgb;
            float trackA = (coreLine * (isDark > 0.5 ? 0.18 : 0.12) + softBand * (0.03 + combo * 0.05)) * stageFade;
            addLayer(outRgb, outA, trackCol, trackA);
        }

        // 2. 底线柔光护盾光膜（Aegis Floor Shield）
        if (shieldCharges > 0.5 || shieldFlash > 0.01) {
            float shieldY = maxY - 12.0;
            float waveOffset = sin(w.x * 0.022 - time * 4.2) * 2.2;
            float dShield = abs(w.y - (shieldY + waveOffset));
            if (dShield < 34.0) {
                float xMask = 1.0 - smoothstep(worldW * 0.44, worldW * 0.50, abs(w.x - worldW * 0.5));
                float shimmer = 0.78 + 0.22 * sin(w.x * 0.035 + time * 6.0);
                float core = (1.0 - smoothstep(unitPerPx * 0.9, unitPerPx * 2.6, dShield)) * xMask;
                float halo = exp(-dShield * dShield * 0.012) * xMask;
                float strength = max(shieldCharges > 0.5 ? (shieldCharges > 1.5 ? 1.0 : 0.78) : 0.0, shieldFlash);
                vec3 sCol = isDark > 0.5
                    ? mix(uPrimary.rgb, vec3(0.86, 0.96, 1.0), 0.55 + shieldFlash * 0.45)
                    : mix(uOnPrimary.rgb, uOnTertiary.rgb, 0.32);
                float sA = (core * 0.62 + halo * 0.26) * shimmer * strength * stageFade;
                addLayer(outRgb, outA, mix(sCol, vec3(1.0), core * 0.45 + shieldFlash * 0.4), sA);
            }
        }

        // 3. 底部危险警界线呼吸微光（仅无护盾且单球濒临漏底时触发）
        if (danger > 0.02 && shieldCharges < 0.5 && w.y > maxY - 110.0) {
            float distBottom = abs(w.y - (maxY - 16.0));
            float xMask = 1.0 - smoothstep(worldW * 0.44, worldW * 0.50, abs(w.x - worldW * 0.5));
            float breath = 0.72 + 0.28 * sin(time * 10.0);
            float band = exp(-distBottom * distBottom * 0.0024) * xMask * danger * breath;
            vec3 dCol = isDark > 0.5 ? mix(uErrorInk.rgb, vec3(1.0, 0.48, 0.45), 0.45) : uErrorInk.rgb;
            addLayer(outRgb, outA, dCol, band * (isDark > 0.5 ? 0.42 : 0.26) * stageFade);
        }

        // 4. GLSL 底部连击能量流光条（彻底取代 Compose 120Hz 重组进度条）
        if (comboProg > 0.005) {
            float barY = maxY + 6.0;
            float dBarY = abs(w.y - barY);
            if (dBarY < 10.0) {
                float halfSpan = (worldW * 0.42) * clamp(comboProg, 0.0, 1.0);
                float dx = abs(w.x - worldW * 0.5) - halfSpan;
                float barMask = (1.0 - smoothstep(-unitPerPx, unitPerPx, dx))
                    * (1.0 - smoothstep(unitPerPx * 0.9, unitPerPx * 2.4, dBarY));
                float barGlow = (1.0 - smoothstep(-4.0, 12.0, dx)) * exp(-dBarY * dBarY * 0.08) * 0.35;
                vec3 cCol = mix(
                    isDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.38) : uOnPrimary.rgb,
                    uOnTertiary.rgb,
                    clamp(combo * 0.75, 0.0, 1.0)
                );
                addLayer(outRgb, outA, cCol, (barMask * 0.85 + barGlow) * stageFade);
            }
        }
    }

    // 5. 通关净化光波
    if (hasWin) {
        vec2 winOrigin = vec2(worldW * 0.5, (minY + maxY) * 0.46);
        float dist = length(w - winOrigin);
        float waveR = winProg * 900.0;
        float dd = dist - waveR;
        if (abs(dd) < 120.0) {
            float band = exp(-dd * dd * 0.00042) * (1.0 - winProg * 0.78);
            vec3 winCol = mix(uPrimary.rgb, vec3(1.0, 0.97, 0.88), 0.55);
            addLayer(outRgb, outA, winCol, band * 0.65);
        }
    }

    // 6. 活跃焦散涟漪
    for (int i = 0; i < 8; ++i) {
        if (i >= uRippleCount || w.x < -40.0) break;
        vec4 rip = uRipples[i];
        float kind = rip.w;
        float maxAge = kind > 1.5 && kind < 2.5 ? 0.78 : (kind > 0.5 && kind < 1.5 ? 0.62 : 0.40);
        float tRip = clamp(rip.z / maxAge, 0.0, 1.0);
        vec2 delta = w - rip.xy;
        float extent = kind > 1.5 && kind < 2.5 ? 460.0 : (kind > 0.5 && kind < 1.5 ? 210.0 : 96.0);
        if (dot(delta, delta) > extent * extent) continue;
        float d = length(delta);

        if (kind > 0.5 && kind < 1.5) {
            float r1 = 22.0 + tRip * 165.0;
            float r2 = 12.0 + tRip * 112.0;
            float d1 = d - r1;
            float d2 = d - r2;
            float w1 = abs(d1) < 32.0 ? exp(-d1 * d1 * 0.0068) : 0.0;
            float w2 = abs(d2) < 22.0 ? exp(-d2 * d2 * 0.014) * 0.65 : 0.0;
            float fade = (1.0 - tRip) * (1.0 - tRip) * smoothstep(0.0, 0.06, tRip);
            vec3 bCol = isDark > 0.5 ? mix(uErrorInk.rgb, vec3(1.0, 0.84, 0.72), 0.48) : uErrorInk.rgb;
            addLayer(outRgb, outA, bCol, (w1 + w2) * fade * (isDark > 0.5 ? 0.82 : 0.54) * stageFade);
        } else if (kind >= 1.5 && kind < 2.5) {
            float r1 = 30.0 + tRip * 390.0;
            float dd = d - r1;
            if (abs(dd) < 46.0) {
                float wave = exp(-dd * dd * 0.0024);
                float fade = (1.0 - tRip) * (1.0 - tRip);
                vec3 cCol = isDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.48) : uOnTertiary.rgb;
                addLayer(outRgb, outA, cCol, wave * fade * (isDark > 0.5 ? 0.46 : 0.28) * stageFade);
            }
        } else {
            float maxR = kind >= 2.5 ? 58.0 : 70.0;
            float r1 = 8.0 + tRip * maxR;
            float dd = d - r1;
            if (abs(dd) < 18.0) {
                float wave = exp(-dd * dd * 0.022);
                float fade = (1.0 - tRip) * (1.0 - tRip) * smoothstep(0.0, 0.08, tRip);
                vec3 cCol = isDark > 0.5 ? mix(uPrimary.rgb, vec3(0.94, 0.98, 1.0), 0.50) : uOnPrimary.rgb;
                addLayer(outRgb, outA, cCol, wave * fade * (isDark > 0.5 ? 0.58 : 0.36) * stageFade);
            }
        }
    }

    // 7. 浮层景深暗幕
    if (overlayDim > 0.01 && fullBleed > 0.5) {
        vec3 scrim = isDark > 0.5 ? vec3(0.02, 0.025, 0.05) : vec3(0.10, 0.12, 0.18);
        addLayer(outRgb, outA, scrim, overlayDim * (isDark > 0.5 ? 0.56 : 0.28));
    }

    fragColor = vec4(clamp(outRgb, 0.0, outA), clamp(outA, 0.0, 1.0));
}
)";

}  // namespace onebox::android::pinball_shader
