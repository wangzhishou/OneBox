#include "GlPianoStageRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <cmath>

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxPiano3D";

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

constexpr const char* kPianoStageFrag = R"(#version 300 es
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform float uTime;
uniform float uIsDark;
uniform int uTimbre;
uniform int uPrevTimbre;
uniform float uMorph;
uniform float uSustain;
uniform float uReverb;
uniform float uPeak;
uniform float uStageBottom;
uniform float uVisibleSemitones;
uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uTertiary;
uniform vec4 uSurface;
uniform vec4 uOnSurface;
uniform float uSlotEnergy[25];
uniform float uSlotStrike[25];
uniform float uWaveform[32];

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float sampleWave(float u) {
    float idxF = clamp(u, 0.0, 1.0) * 31.0;
    int i0 = int(floor(idxF));
    float f = fract(idxF);
    float s0 = 0.0;
    float s1 = 0.0;
    for (int i = 0; i < 32; ++i) {
        if (i == i0) s0 = uWaveform[i];
        if (i == min(i0 + 1, 31)) s1 = uWaveform[i];
    }
    return mix(s0, s1, f);
}

// ─── 0. GRAND PIANO: 俯倾 3D 音乐会竖琴音板、曲桥弦钉、击弦锤与驻波琴弦 ─────────
vec4 evalGrand(vec2 suv, float aspect, float count, float pxWidth) {
    float yNorm = clamp(suv.y, 0.0, 1.0);
    float persp = mix(1.0, 0.72, yNorm);
    float px = (suv.x - 0.5) / persp + 0.5;
    float py = pow(yNorm, 0.90);

    // 1. Subtle architectural soundboard chamber & diagonal spruce acoustic ribs
    float grain = (vnoise(vec2(px * 52.0 + py * 14.0, py * 8.0)) - 0.5) * 0.055;
    float ribPhase = sin((px * 0.75 + py * 0.65) * 26.0);
    float ribShade = smoothstep(0.65, 1.0, ribPhase) * 0.06;

    vec3 cavityLight = mix(uSurface.rgb, mix(uPrimary.rgb, uTertiary.rgb, 0.45), 0.11);
    vec3 cavityDark = mix(uSurface.rgb, mix(uPrimary.rgb, uSecondary.rgb, 0.35), 0.14);
    vec3 col = mix(cavityLight, cavityDark, uIsDark) + vec3(grain * (uIsDark > 0.5 ? 0.55 : 0.45));
    col = mix(col, mix(col, uOnSurface.rgb, 0.14), ribShade);

    // Soft sculpted soundboard framing vignette (gives real interior depth without hard box)
    float boardMask = smoothstep(0.02, 0.16, yNorm) * (1.0 - smoothstep(0.78, 0.98, yNorm))
                    * smoothstep(-0.04, 0.10, px) * (1.0 - smoothstep(0.90, 1.04, px));
    float alpha = boardMask * (uIsDark > 0.5 ? 0.44 : 0.32);

    // Two subtle cast-iron harp resonance soundholes in upper-right soundboard
    vec2 h1 = vec2((px - 0.74) * aspect * persp, py - 0.34);
    vec2 h2 = vec2((px - 0.87) * aspect * persp, py - 0.25);
    float r1 = length(h1);
    float r2 = length(h2);
    float port1 = 1.0 - smoothstep(0.068, 0.078, r1);
    float port1Rim = exp(-pow((r1 - 0.074) / 0.006, 2.0));
    float port2 = 1.0 - smoothstep(0.046, 0.054, r2);
    float port2Rim = exp(-pow((r2 - 0.050) / 0.005, 2.0));
    vec3 portInterior = mix(mix(uSurface.rgb, uOnSurface.rgb, 0.20), vec3(0.02, 0.025, 0.04), uIsDark);
    vec3 metalTone = mix(
        mix(uOnSurface.rgb, uTertiary.rgb, 0.36),
        mix(uPrimary.rgb, vec3(0.94, 0.86, 0.72), 0.58),
        uIsDark
    );
    col = mix(col, portInterior, (port1 + port2) * 0.48 * boardMask);
    col = mix(col, metalTone * 1.15, (port1Rim + port2Rim) * (uIsDark > 0.5 ? 0.45 : 0.35) * boardMask);
    alpha = max(alpha, (port1 * 0.45 + port2 * 0.40 + (port1Rim + port2Rim) * 0.55) * boardMask);

    // 2. Curved grand piano cast-iron S-bridge with specular bevel & shadow
    float bridgeY = 0.78 - 0.22 * pow(clamp(px, 0.0, 1.0), 1.25) + 0.045 * sin(px * 4.8);
    float dBridge = py - bridgeY;
    float bridgeW = 0.028;
    float bridgeMask = (1.0 - smoothstep(bridgeW * 0.55, bridgeW, abs(dBridge)))
                     * smoothstep(0.01, 0.06, px) * (1.0 - smoothstep(0.94, 0.99, px));
    float bridgeShadow = exp(-max(0.0, -dBridge) * 24.0) * smoothstep(-0.14, 0.0, dBridge) * 0.40;
    float bridgeSpec = exp(-pow((dBridge - 0.007) / 0.008, 2.0));
    float bridgeEdge = exp(-pow((dBridge + 0.014) / 0.005, 2.0));
    col = mix(col, mix(col, uOnSurface.rgb, uIsDark > 0.5 ? 0.0 : 0.22) * (uIsDark > 0.5 ? 0.35 : 0.82), bridgeShadow * boardMask);
    vec3 bridgeCol = metalTone * (0.70 + 0.52 * bridgeSpec + 0.22 * bridgeEdge);
    col = mix(col, bridgeCol, bridgeMask * (uIsDark > 0.5 ? 0.78 : 0.54));
    alpha = max(alpha, bridgeMask * 0.84 + bridgeShadow * 0.42 * boardMask);

    // 3. Lower felt strike rail / damper bar near bottom of harp
    float railY = 0.14;
    float dRail = py - railY;
    float railMask = (1.0 - smoothstep(0.014, 0.022, abs(dRail)))
                   * smoothstep(0.02, 0.06, px) * (1.0 - smoothstep(0.94, 0.98, px));
    vec3 feltCol = mix(uTertiary.rgb, uOnSurface.rgb, 0.38);
    col = mix(col, feltCol, railMask * (uIsDark > 0.5 ? 0.55 : 0.38));
    alpha = max(alpha, railMask * 0.62);

    // 4. Crisp anti-aliased metallic wound strings + hitch pins + hammer strike heads
    float spanLeft = 0.055;
    float spanRight = 0.945;
    float minHalfW = max(1.45 * pxWidth, 0.0022) / max(persp, 0.60);
    float stringGlow = 0.0;
    vec3 glowAcc = vec3(0.0);

    int maxSlots = int(count + 0.5);
    for (int i = 0; i < 25; ++i) {
        if (i >= maxSlots) break;
        float frac = (float(i) + 0.5) / max(count, 1.0);
        float sx = mix(spanLeft, spanRight, frac);
        float e = uSlotEnergy[i];
        float st = uSlotStrike[i];

        float sBridgeY = 0.78 - 0.22 * pow(clamp(sx, 0.0, 1.0), 1.25) + 0.045 * sin(sx * 4.8);
        float segT = clamp((py - railY) / max(sBridgeY - railY, 0.18), 0.0, 1.0);
        float inActiveSpan = smoothstep(railY - 0.04, railY + 0.02, py)
                           * (1.0 - smoothstep(sBridgeY - 0.015, sBridgeY + 0.02, py));
        float freq = 26.0 + float(i) * 2.6;
        float vib = sin(3.14159265 * segT) * cos(uTime * freq + float(i) * 1.1)
                  + 0.32 * sin(6.2831853 * segT) * cos(uTime * freq * 1.98);
        float disp = vib * (e * 0.0115 + st * 0.0055) * inActiveSpan;

        float dx = px - (sx + disp);
        float halfW = max(minHalfW, (0.0028 + (1.0 - frac) * 0.0016) / max(persp, 0.58));

        // Soft cast shadow on soundboard underneath string
        float shDx = px - (sx + disp * 0.40 + 0.0065);
        float sh = exp(-pow(shDx / (halfW * 2.3), 2.0)) * inActiveSpan * (uIsDark > 0.5 ? 0.45 : 0.22);
        col = mix(col, mix(col, uOnSurface.rgb, 0.25) * (uIsDark > 0.5 ? 0.35 : 0.85), sh);

        // Metallic cylindrical string with crisp specular ridge
        float core = exp(-pow(dx / halfW, 2.0));
        float ridge = exp(-pow((dx + halfW * 0.30) / (halfW * 0.48), 2.0));
        vec3 sTint = mix(
            metalTone,
            mix(uPrimary.rgb, uTertiary.rgb, frac),
            clamp(e * 0.90 + uSustain * 0.16, 0.0, 1.0)
        );
        float baseVis = (uIsDark > 0.5 ? 0.52 : 0.46) + e * 0.48;
        vec3 sCol = sTint * (0.76 + 0.52 * ridge + st * 0.48);
        float vis = core * inActiveSpan * baseVis;
        col = mix(col, sCol, clamp(vis, 0.0, 1.0));
        alpha = max(alpha, vis * 0.95);

        // Bridge hitch pin dot at (sx, sBridgeY)
        vec2 dp = vec2((px - sx) * aspect * persp, py - sBridgeY);
        float pin = 1.0 - smoothstep(0.006, 0.010, length(dp));
        col = mix(col, metalTone * (1.15 + e * 0.35), pin * 0.78);
        alpha = max(alpha, pin * 0.85);

        // Felt hammer impulse glow & harmonic aura when vibrating
        if (e > 0.012 || st > 0.012) {
            float halo = exp(-pow(dx / (0.024 + e * 0.036), 2.0)) * sin(3.14159265 * segT);
            float hammer = exp(-pow(dx / 0.026, 2.0) - pow((py - (railY + 0.08)) / 0.09, 2.0)) * (st * 0.85 + e * 0.25);
            vec3 hTint = mix(uPrimary.rgb, uSecondary.rgb, frac);
            float hWeight = (halo * e * 0.48 + hammer * 0.72) * inActiveSpan;
            glowAcc += hTint * hWeight;
            stringGlow += hWeight;
        }
    }

    // Sympathetic sustain shimmer along bridge when sustain pedal is active
    float susRibbon = uSustain * (0.18 + uPeak * 0.38) * exp(-pow(dBridge / 0.048, 2.0));
    glowAcc += uTertiary.rgb * susRibbon;
    stringGlow += susRibbon * 0.85;

    col += glowAcc * (uIsDark > 0.5 ? 0.88 : 0.58);
    alpha = clamp(alpha + stringGlow * 0.75, 0.0, 0.96);

    float chamberFade = smoothstep(0.0, 0.10, yNorm) * (1.0 - smoothstep(0.84, 1.0, yNorm));
    return vec4(col, alpha * chamberFade);
}

// ─── 1. ELECTRIC PIANO (RHODES): 3D 音叉簧片与拾音磁柱阵列 ──────────────────
vec4 evalElectric(vec2 suv, float aspect, float count, float pxWidth) {
    float yNorm = clamp(suv.y, 0.0, 1.0);
    float persp = mix(1.0, 0.78, yNorm);
    float px = (suv.x - 0.5) / persp + 0.5;
    float py = yNorm;

    vec3 col = mix(uSurface.rgb, uSecondary.rgb, uIsDark > 0.5 ? 0.14 : 0.09);
    float chamberMask = smoothstep(0.04, 0.16, yNorm) * (1.0 - smoothstep(0.80, 0.96, yNorm))
                      * smoothstep(0.0, 0.08, px) * (1.0 - smoothstep(0.92, 1.0, px));
    float alpha = chamberMask * (uIsDark > 0.5 ? 0.38 : 0.26);

    // Brushed aluminum pickup rail across lower-middle
    float railY = 0.26;
    float dRail = py - railY;
    float railMask = (1.0 - smoothstep(0.042, 0.056, abs(dRail)))
                   * smoothstep(0.02, 0.06, px) * (1.0 - smoothstep(0.94, 0.98, px));
    float railBevel = exp(-pow((dRail - 0.026) / 0.010, 2.0));
    vec3 railCol = mix(
        mix(uSurface.rgb, uOnSurface.rgb, 0.22),
        mix(uSurface.rgb, uPrimary.rgb, 0.30),
        uIsDark
    );
    col = mix(col, railCol + vec3(railBevel * (uIsDark > 0.5 ? 0.28 : 0.18)), railMask * 0.80);
    alpha = max(alpha, railMask * 0.72);

    float spanLeft = 0.055;
    float spanRight = 0.945;
    float minHalfW = max(1.6 * pxWidth, 0.0025) / max(persp, 0.65);
    vec3 glowAcc = vec3(0.0);
    float glowAlpha = 0.0;

    int maxSlots = int(count + 0.5);
    for (int i = 0; i < 25; ++i) {
        if (i >= maxSlots) break;
        float frac = (float(i) + 0.5) / max(count, 1.0);
        float tx = mix(spanLeft, spanRight, frac);
        float e = uSlotEnergy[i];
        float st = uSlotStrike[i];

        // Cylindrical magnetic pickup pole at (tx, railY)
        vec2 dp = vec2((px - tx) * aspect * persp, py - railY);
        float pr = length(dp);
        float poleR = 0.0185;
        float poleBody = 1.0 - smoothstep(poleR * 0.74, poleR, pr);
        float poleRing = exp(-pow((pr - poleR * 0.85) / 0.0038, 2.0));
        vec3 poleCol = mix(uOnSurface.rgb, uPrimary.rgb, 0.32 + e * 0.65);
        col = mix(col, poleCol * (0.58 + 0.68 * poleRing), poleBody * (uIsDark > 0.5 ? 0.76 : 0.52));
        alpha = max(alpha, poleBody * 0.82);

        // Cantilever metallic tine rising from pickup rail upward
        float tineTop = mix(0.78, 0.52, frac);
        float tNorm = clamp((py - railY) / max(tineTop - railY, 0.10), 0.0, 1.0);
        float inTine = smoothstep(railY - 0.01, railY + 0.015, py) * (1.0 - smoothstep(tineTop - 0.015, tineTop + 0.01, py));
        float flex = sin(uTime * (20.0 + float(i) * 2.1)) * (e * 0.013 + st * 0.006) * (tNorm * tNorm);
        float dx = px - (tx + flex);
        float halfW = max(minHalfW, mix(0.0054, 0.0028, tNorm));
        float tineCore = exp(-pow(dx / halfW, 2.0)) * inTine;
        float tineSpec = exp(-pow((dx + halfW * 0.32) / (halfW * 0.45), 2.0)) * inTine;

        vec3 tineCol = mix(
            mix(uOnSurface.rgb, vec3(0.88, 0.91, 0.96), uIsDark * 0.72),
            mix(uPrimary.rgb, uTertiary.rgb, frac),
            clamp(e * 0.88, 0.0, 1.0)
        );
        float vis = tineCore * ((uIsDark > 0.5 ? 0.58 : 0.48) + e * 0.42);
        col = mix(col, tineCol * (0.80 + 0.55 * tineSpec), clamp(vis, 0.0, 1.0));
        alpha = max(alpha, vis * 0.94);

        // Tine tuning spring bead near tip
        vec2 td = vec2((px - (tx + flex)) * aspect * persp, py - (tineTop - 0.02));
        float tipBead = 1.0 - smoothstep(0.007, 0.012, length(td));
        col = mix(col, tineCol * 1.25, tipBead * 0.78);
        alpha = max(alpha, tipBead * 0.82);

        if (e > 0.012 || st > 0.012) {
            float coilHalo = exp(-pr * pr * (135.0 - e * 55.0)) * (e * 0.72 + st * 0.62);
            float tipHalo = exp(-pow(dx / 0.028, 2.0) - pow((py - tineTop) / 0.09, 2.0)) * e * 0.50;
            vec3 hCol = mix(uPrimary.rgb, uTertiary.rgb, 0.35 + 0.5 * frac);
            glowAcc += hCol * (coilHalo + tipHalo);
            glowAlpha += (coilHalo + tipHalo) * 0.82;
        }
    }

    col += glowAcc * (uIsDark > 0.5 ? 0.90 : 0.62);
    alpha = clamp(alpha + glowAlpha, 0.0, 0.96);
    float fade = smoothstep(0.0, 0.10, yNorm) * (1.0 - smoothstep(0.84, 1.0, yNorm));
    return vec4(col, alpha * fade);
}

// ─── 2. MUSIC BOX: 3D 自转精密金属音筒与拨动梳齿 ────────────────────────────
vec4 evalMusicBox(vec2 suv, float aspect, float count, float pxWidth) {
    float yNorm = clamp(suv.y, 0.0, 1.0);
    float px = suv.x;
    float py = yNorm;

    vec3 col = mix(uSurface.rgb, uTertiary.rgb, uIsDark > 0.5 ? 0.10 : 0.07);
    float alpha = 0.0;

    // Rotating precision brass/champagne cylinder in middle band
    float cylCenterY = 0.57;
    float cylHalfH = 0.135;
    float dy = (py - cylCenterY) / cylHalfH;
    float cylMask = (1.0 - smoothstep(0.92, 1.02, abs(dy))) *
                    smoothstep(0.06, 0.072, px) * (1.0 - smoothstep(0.928, 0.94, px));
    // Crisp metallic end-cap rims on left & right of cylinder
    float endCap = (1.0 - smoothstep(0.88, 1.0, abs(dy))) *
                   (exp(-pow((px - 0.066) / 0.009, 2.0)) + exp(-pow((px - 0.934) / 0.009, 2.0)));

    vec3 brassBase = mix(
        mix(uTertiary.rgb, vec3(0.72, 0.60, 0.44), 0.50),
        mix(uTertiary.rgb, vec3(0.90, 0.78, 0.58), 0.46),
        uIsDark
    );

    if (cylMask > 0.001) {
        float ny = clamp(dy, -0.99, 0.99);
        float nz = sqrt(max(0.001, 1.0 - ny * ny));
        vec3 n = vec3(0.0, ny, nz);
        vec3 lightDir = normalize(vec3(-0.22, 0.54, 0.81));
        float diff = 0.42 + 0.58 * max(dot(n, lightDir), 0.0);
        vec3 halfV = normalize(lightDir + vec3(0.0, 0.0, 1.0));
        float spec = pow(max(dot(n, halfV), 0.0), 26.0);
        float brushed = (vnoise(vec2(px * 90.0, ny * 6.0)) - 0.5) * 0.06;

        float theta = asin(ny) - uTime * (0.48 + uPeak * 0.65);
        float trackX = (px - 0.055) / 0.89 * count;
        float pinCellX = fract(trackX) - 0.5;
        float pinCellY = fract(theta * 2.2 + floor(trackX) * 0.37) - 0.5;
        float pinDist = length(vec2(pinCellX * 0.65, pinCellY));
        float pinDot = 1.0 - smoothstep(0.08, 0.16, pinDist);
        float pinVis = pinDot * smoothstep(0.25, 0.65, nz);

        vec3 cylCol = brassBase * (diff + brushed) + vec3(spec * (uIsDark > 0.5 ? 0.58 : 0.42));
        cylCol = mix(cylCol, cylCol * 1.48 + vec3(0.20), pinVis * 0.70);

        col = mix(col, cylCol, cylMask * (uIsDark > 0.5 ? 0.78 : 0.58));
        alpha = max(alpha, cylMask * (uIsDark > 0.5 ? 0.86 : 0.68));
    }
    if (endCap > 0.01) {
        vec3 capCol = mix(uOnSurface.rgb, brassBase, 0.55) * (uIsDark > 0.5 ? 1.15 : 0.85);
        col = mix(col, capCol, endCap * 0.72);
        alpha = max(alpha, endCap * 0.82);
    }

    float cylShadow = exp(-max(0.0, cylCenterY - cylHalfH - py) * 24.0) *
                      smoothstep(cylCenterY - cylHalfH - 0.11, cylCenterY - cylHalfH, py) *
                      smoothstep(0.05, 0.10, px) * (1.0 - smoothstep(0.90, 0.95, px));
    col = mix(col, mix(col, uOnSurface.rgb, 0.30) * (uIsDark > 0.5 ? 0.35 : 0.80), cylShadow * 0.42);
    alpha = max(alpha, cylShadow * 0.35);

    // Tuned steel comb teeth below cylinder
    float spanLeft = 0.055;
    float spanRight = 0.945;
    float minHalfW = max(1.6 * pxWidth, 0.0028);
    vec3 glowAcc = vec3(0.0);
    float glowAlpha = 0.0;
    float combTopY = cylCenterY - cylHalfH + 0.015;

    int maxSlots = int(count + 0.5);
    for (int i = 0; i < 25; ++i) {
        if (i >= maxSlots) break;
        float frac = (float(i) + 0.5) / max(count, 1.0);
        float tx = mix(spanLeft, spanRight, frac);
        float e = uSlotEnergy[i];
        float st = uSlotStrike[i];

        float toothBotY = mix(0.14, 0.30, frac);
        float tNorm = clamp((py - toothBotY) / max(combTopY - toothBotY, 0.08), 0.0, 1.0);
        float inTooth = smoothstep(toothBotY - 0.01, toothBotY + 0.01, py) *
                        (1.0 - smoothstep(combTopY - 0.01, combTopY + 0.01, py));
        float pluck = sin(uTime * (34.0 + float(i) * 3.1)) * (e * 0.010 + st * 0.005) * tNorm;
        float dx = px - (tx + pluck);
        float halfW = max(minHalfW, mix(0.0058, 0.0036, frac));
        float core = exp(-pow(dx / halfW, 2.0)) * inTooth;
        float spec = exp(-pow((dx + halfW * 0.30) / (halfW * 0.45), 2.0)) * inTooth;

        vec3 toothCol = mix(
            mix(uOnSurface.rgb, vec3(0.88, 0.91, 0.96), uIsDark * 0.72),
            mix(uPrimary.rgb, uTertiary.rgb, frac),
            clamp(e * 0.85, 0.0, 1.0)
        );
        float vis = core * ((uIsDark > 0.5 ? 0.58 : 0.48) + e * 0.42);
        col = mix(col, toothCol * (0.78 + 0.52 * spec), clamp(vis, 0.0, 1.0));
        alpha = max(alpha, vis * 0.94);

        if (e > 0.015 || st > 0.015) {
            vec2 gd = vec2((px - tx) * aspect, py - combTopY);
            float r2 = dot(gd, gd);
            float glint = exp(-r2 * 440.0) * (st * 0.98 + e * 0.45);
            float crossSpark = (exp(-abs(gd.x) * 85.0 - abs(gd.y) * 24.0) +
                                exp(-abs(gd.y) * 85.0 - abs(gd.x) * 24.0)) * st * 0.62;
            vec3 gCol = mix(vec3(1.0, 0.95, 0.82), uPrimary.rgb, 0.35);
            glowAcc += gCol * (glint + crossSpark);
            glowAlpha += (glint + crossSpark) * 0.88;
        }
    }

    col += glowAcc * (uIsDark > 0.5 ? 0.92 : 0.68);
    alpha = clamp(alpha + glowAlpha, 0.0, 0.96);
    float fade = smoothstep(0.0, 0.10, yNorm) * (1.0 - smoothstep(0.84, 1.0, yNorm));
    return vec4(col, alpha * fade);
}

// ─── 3. ANALOG PAD: 3D 声学谐波流体丝带曲面 ─────────────────────────────────
vec4 evalPad(vec2 suv, float aspect, float count, float pxWidth) {
    float yNorm = clamp(suv.y, 0.0, 1.0);
    float px = suv.x;

    vec3 col = vec3(0.0);
    float alpha = 0.0;

    float localEnergy = 0.0;
    int maxSlots = int(count + 0.5);
    for (int i = 0; i < 25; ++i) {
        if (i >= maxSlots) break;
        float e = uSlotEnergy[i];
        if (e < 0.01) continue;
        float frac = (float(i) + 0.5) / max(count, 1.0);
        float sx = mix(0.06, 0.94, frac);
        localEnergy += e * exp(-pow((px - sx) / 0.13, 2.0));
    }
    localEnergy = clamp(localEnergy, 0.0, 1.4);

    float pcm = sampleWave(px);
    float window = sin(clamp(px, 0.0, 1.0) * 3.14159265);

    for (int layer = 0; layer < 5; ++layer) {
        float lf = float(layer) / 4.0;
        float baseY = mix(0.24, 0.70, lf);
        float speed = mix(0.75, 1.35, lf);
        float wave = sin(px * (4.2 + lf * 3.5) + uTime * speed + lf * 1.9) * 0.038
                   + sin(px * 9.0 - uTime * (speed * 0.7) + lf) * 0.015;
        float audioLift = (pcm * 0.14 * (1.0 - lf * 0.45) + localEnergy * 0.095) * window;
        float ridgeY = baseY + (wave + audioLift) * (0.58 + uReverb * 0.65);

        float dist = yNorm - ridgeY;
        float crest = exp(-pow(dist / max(0.011 + lf * 0.006, 2.0 * pxWidth), 2.0));
        float veil = exp(-max(0.0, -dist) * (9.5 + lf * 4.0)) * smoothstep(-0.26, 0.01, dist);

        vec3 layerTint = mix(
            mix(uPrimary.rgb, uSecondary.rgb, lf),
            uTertiary.rgb,
            smoothstep(0.4, 1.0, px) * 0.45
        );
        float strength = (0.30 + localEnergy * 0.44 + uPeak * 0.25) * (1.0 - lf * 0.20);
        float layerAlpha = (crest * 0.85 + veil * 0.40) * strength * (uIsDark > 0.5 ? 1.0 : 0.78);
        col += layerTint * layerAlpha * (1.0 + crest * 0.42);
        alpha += layerAlpha * 0.76;
    }

    alpha = clamp(alpha, 0.0, 0.92);
    vec3 outCol = alpha > 0.001 ? clamp(col / max(alpha, 0.18), 0.0, 1.0) : uSurface.rgb;
    float fade = smoothstep(0.0, 0.12, yNorm) * (1.0 - smoothstep(0.82, 1.0, yNorm));
    return vec4(outCol, alpha * fade);
}

vec4 evalTimbre(int tId, vec2 suv, float aspect, float count, float pxWidth) {
    if (tId == 0) return evalGrand(suv, aspect, count, pxWidth);
    if (tId == 1) return evalElectric(suv, aspect, count, pxWidth);
    if (tId == 2) return evalMusicBox(suv, aspect, count, pxWidth);
    return evalPad(suv, aspect, count, pxWidth);
}

void main() {
    // Reserve top 11% for transparent TopAppBar & status bar optical headroom
    float stageTop = 0.89;
    float stageH = max(0.16, stageTop - uStageBottom);
    float aspect = uResolution.x / max(1.0, uResolution.y);
    float stageAspect = uResolution.x / max(1.0, uResolution.y * stageH);
    float pxWidth = 1.0 / max(1.0, uResolution.x);
    vec2 uv = vUv;

    float rawStageY = (uv.y - uStageBottom) / stageH;

    // Soft ambient acoustic glow spanning upper stage + gentle tail behind Liquid Glass deck
    vec2 glowCenter = vec2(0.5, uStageBottom + stageH * 0.45);
    vec2 gd = vec2((uv.x - glowCenter.x) * aspect, uv.y - glowCenter.y);
    float ambientRad = exp(-dot(gd, gd) * (3.2 - uPeak * 1.0));
    float ambientAlpha = ambientRad * ((uIsDark > 0.5 ? 0.22 : 0.14) + uPeak * 0.16 + uSustain * 0.06);
    vec3 ambientCol = mix(uPrimary.rgb, uSecondary.rgb, clamp(uv.x, 0.0, 1.0));
    float lowerTail = smoothstep(uStageBottom - 0.18, uStageBottom + 0.02, uv.y);
    ambientAlpha *= lowerTail;

    vec4 stageRes = vec4(0.0);
    if (rawStageY >= -0.04 && rawStageY <= 1.04) {
        vec2 suv = vec2(uv.x, clamp(rawStageY, 0.0, 1.0));
        float m = smoothstep(0.0, 1.0, clamp(uMorph, 0.0, 1.0));
        if (m >= 0.999 || uTimbre == uPrevTimbre) {
            stageRes = evalTimbre(uTimbre, suv, stageAspect, uVisibleSemitones, pxWidth);
        } else {
            vec4 prevR = evalTimbre(uPrevTimbre, suv, stageAspect, uVisibleSemitones, pxWidth);
            vec4 currR = evalTimbre(uTimbre, suv, stageAspect, uVisibleSemitones, pxWidth);
            stageRes = mix(prevR, currR, m);
        }
    }

    float outAlpha = clamp(stageRes.a + ambientAlpha * (1.0 - stageRes.a), 0.0, 0.98);
    vec3 outRgb = (stageRes.rgb * stageRes.a + ambientCol * ambientAlpha * (1.0 - stageRes.a))
                  / max(outAlpha, 0.001);

    // Output premultiplied alpha as required by GlRenderer::kCompositeFragment
    fragColor = vec4(clamp(outRgb, 0.0, 1.0) * outAlpha, outAlpha);
}
)";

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

GLuint createProgram(const char* vertSrc, const char* fragSrc) {
    GLuint vert = compileShader(GL_VERTEX_SHADER, vertSrc);
    GLuint frag = compileShader(GL_FRAGMENT_SHADER, fragSrc);
    if (!vert || !frag) {
        if (vert) glDeleteShader(vert);
        if (frag) glDeleteShader(frag);
        return 0;
    }
    GLuint program = glCreateProgram();
    glAttachShader(program, vert);
    glAttachShader(program, frag);
    glLinkProgram(program);
    glDeleteShader(vert);
    glDeleteShader(frag);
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

}  // namespace

GlPianoStageRenderer::~GlPianoStageRenderer() {
    destroy();
}

bool GlPianoStageRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    program_ = createProgram(kFullscreenVert, kPianoStageFrag);
    if (program_ == 0) {
        ready_ = false;
        return false;
    }

    glGenVertexArrays(1, &emptyVao_);

    resolutionLoc_ = glGetUniformLocation(program_, "uResolution");
    timeLoc_ = glGetUniformLocation(program_, "uTime");
    isDarkLoc_ = glGetUniformLocation(program_, "uIsDark");
    timbreLoc_ = glGetUniformLocation(program_, "uTimbre");
    prevTimbreLoc_ = glGetUniformLocation(program_, "uPrevTimbre");
    morphLoc_ = glGetUniformLocation(program_, "uMorph");
    sustainLoc_ = glGetUniformLocation(program_, "uSustain");
    reverbLoc_ = glGetUniformLocation(program_, "uReverb");
    peakLoc_ = glGetUniformLocation(program_, "uPeak");
    stageBottomLoc_ = glGetUniformLocation(program_, "uStageBottom");
    visibleSemitonesLoc_ = glGetUniformLocation(program_, "uVisibleSemitones");
    primaryLoc_ = glGetUniformLocation(program_, "uPrimary");
    secondaryLoc_ = glGetUniformLocation(program_, "uSecondary");
    tertiaryLoc_ = glGetUniformLocation(program_, "uTertiary");
    surfaceLoc_ = glGetUniformLocation(program_, "uSurface");
    onSurfaceLoc_ = glGetUniformLocation(program_, "uOnSurface");
    slotEnergyLoc_ = glGetUniformLocation(program_, "uSlotEnergy");
    slotStrikeLoc_ = glGetUniformLocation(program_, "uSlotStrike");
    waveformLoc_ = glGetUniformLocation(program_, "uWaveform");

    ready_ = true;
    return true;
}

void GlPianoStageRenderer::draw(const Piano3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized()) return;

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    glDisable(GL_BLEND);

    glUseProgram(program_);
    glUniform2f(resolutionLoc_, static_cast<float>(width), static_cast<float>(height));
    glUniform1f(timeLoc_, scene.time);
    glUniform1f(isDarkLoc_, scene.isDarkTheme);
    glUniform1i(timbreLoc_, scene.timbre);
    glUniform1i(prevTimbreLoc_, scene.prevTimbre);
    glUniform1f(morphLoc_, scene.morphProgress);
    glUniform1f(sustainLoc_, scene.sustain);
    glUniform1f(reverbLoc_, scene.reverb);
    glUniform1f(peakLoc_, scene.peak);
    glUniform1f(stageBottomLoc_, scene.stageBottom);
    glUniform1f(visibleSemitonesLoc_, scene.visibleSemitones);
    glUniform4fv(primaryLoc_, 1, scene.primaryColor.data());
    glUniform4fv(secondaryLoc_, 1, scene.secondaryColor.data());
    glUniform4fv(tertiaryLoc_, 1, scene.tertiaryColor.data());
    glUniform4fv(surfaceLoc_, 1, scene.surfaceColor.data());
    glUniform4fv(onSurfaceLoc_, 1, scene.onSurfaceColor.data());
    glUniform1fv(slotEnergyLoc_, static_cast<GLsizei>(Piano3DScene::kVisibleSlots), scene.slotEnergy.data());
    glUniform1fv(slotStrikeLoc_, static_cast<GLsizei>(Piano3DScene::kVisibleSlots), scene.slotStrike.data());
    glUniform1fv(waveformLoc_, static_cast<GLsizei>(Piano3DScene::kWaveSamples), scene.waveform.data());

    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);
    glBindVertexArray(0);

    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlPianoStageRenderer::destroy() {
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    if (program_ != 0) glDeleteProgram(program_);
    emptyVao_ = 0;
    program_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
