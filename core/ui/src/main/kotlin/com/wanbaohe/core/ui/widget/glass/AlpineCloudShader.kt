/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.ui.widget.glass

/**
 * 高山云海（AlpineMist）— 自然通透玻璃感高性能 AGSL 3D 视差背景（Android 13+）。
 *
 * 复用「丝雾（Ethereal）」的高纯度水晶三色调色板（`uPrimary / uSecondary / uTertiary`）：
 * 1. **整体自然过渡**：去掉生硬的白色波峰描边与高光脊，改用宽柔非对称高斯云雾包络，
 *    让三层云雾通过色彩与明度自然叠合出空间纵深；
 * 2. **严格零接缝快速路径（`uv.y > 0.56`）**：所有顶部云雾层统一乘以
 *    `topEnv = 1.0 - smoothstep(0.34, 0.54, uv.y)`，在 `uv.y = 0.54` 处数学归零，绝无断层；
 * 3. **下部极淡渐变点缀**：纯净底面上轻点三处低不透明度主题柔光晕，零噪声采样，突出卡片内容。
 */
internal const val ALPINE_MIST_SHADER = """
uniform float2 uResolution;
uniform float2 uTilt;
uniform float uIsDark;
uniform float uOpacity;
uniform float3 uSurface;
uniform float3 uPrimary;
uniform float3 uSecondary;
uniform float3 uTertiary;

float hash12(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

// 舒展自然的山云弧波：无锯齿、无折角，平滑起伏营造空气纵深
float cloudWave(float x, float phase, float amp) {
    return (sin(x + phase) * 0.68 + sin(x * 1.62 - phase * 0.72 + 0.90) * 0.32) * amp;
}

// 单层自然柔雾云带：上缘略收、下缘舒缓散开的高斯体积包络（无刻意白边/高光脊）
float4 softCloudBand(
    float uvY,
    float x,
    float yCenter,
    float freq,
    float phase,
    float amp,
    float widthUp,
    float widthDown,
    float3 tintA,
    float3 tintB
) {
    float waveY = yCenter + cloudWave(x * freq, phase, amp);
    float d = uvY - waveY;
    float spread = d < 0.0 ? widthUp : widthDown;
    float normD = d / spread;
    if (abs(normD) > 2.6) {
        return float4(0.0);
    }

    float density = exp(-normD * normD * 1.45);
    float cMix = smoothstep(-0.85, 0.85, sin(x * 0.85 + phase * 0.45));
    float3 col = mix(tintA, tintB, cMix);

    return float4(col, density);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / uResolution;
    float aspect = clamp(uResolution.x / max(uResolution.y, 1.0), 0.48, 1.85);
    float px = (uv.x - 0.5) * max(aspect, 0.90);

    // 1. 纯净高明度卡片底面：浅色纯白瓷底，暗色深邃黑曜石底
    float3 lightCanvas = mix(uSurface, float3(0.996, 0.998, 1.0), 0.80);
    float3 darkCanvas  = mix(uSurface, float3(0.022, 0.026, 0.048), 0.56);
    float3 canvas = mix(lightCanvas, darkCanvas, uIsDark);
    float3 col = canvas;

    // 2. 下部轻轻淡淡的渐变点缀（纯解析椭圆光晕，零噪声开销，贯穿卡片区）
    {
        float2 p1 = float2(0.84 - uTilt.x * 0.025, 0.50 + uTilt.y * 0.015);
        float2 p2 = float2(0.14 - uTilt.x * 0.020, 0.72 + uTilt.y * 0.018);
        float2 p3 = float2(0.62 - uTilt.x * 0.015, 0.90 - uTilt.y * 0.012);

        float2 d1 = (uv - p1) * float2(1.18, 2.15);
        float2 d2 = (uv - p2) * float2(1.15, 2.10);
        float2 d3 = (uv - p3) * float2(1.05, 2.45);

        float g1 = exp(-dot(d1, d1) * 4.8);
        float g2 = exp(-dot(d2, d2) * 5.4);
        float g3 = exp(-dot(d3, d3) * 5.6);

        float lowerMask = smoothstep(0.24, 0.46, uv.y);
        if (uIsDark > 0.5) {
            col += uSecondary * g1 * 0.068 * lowerMask;
            col += uTertiary  * g2 * 0.060 * lowerMask;
            col += uPrimary   * g3 * 0.052 * lowerMask;
        } else {
            col = mix(col, uSecondary, g1 * 0.052 * lowerMask);
            col = mix(col, uTertiary,  g2 * 0.045 * lowerMask);
            col = mix(col, uPrimary,   g3 * 0.038 * lowerMask);
        }
    }

    // ── 快速路径：uv.y > 0.56 时所有顶部层已数学归零，零接缝直接返回 ──
    if (uv.y > 0.56) {
        float dither = (hash12(fragCoord) - 0.5) / 255.0;
        col = clamp(col + dither, 0.0, 1.0);
        return half4(half3(col * uOpacity), half(uOpacity));
    }

    // 顶部总包络：在 uv.y = 0.54 前平滑归零，保证绝无水平断层
    float topEnv = 1.0 - smoothstep(0.34, 0.54, uv.y);

    // 3. 顶部天穹柔光点缀（填补大标题与按钮区留白）
    float2 crownR = float2(0.78 - uTilt.x * 0.04, 0.08 + uTilt.y * 0.02);
    float2 crownL = float2(0.18 - uTilt.x * 0.03, 0.10 + uTilt.y * 0.02);
    float2 dR = (uv - crownR) * float2(1.08, 2.25);
    float2 dL = (uv - crownL) * float2(1.08, 2.40);
    float glowR = exp(-dot(dR, dR) * 4.6) * topEnv;
    float glowL = exp(-dot(dL, dL) * 5.2) * topEnv;

    float topWash = (1.0 - smoothstep(0.0, 0.36, uv.y)) * topEnv;
    if (uIsDark > 0.5) {
        col += uPrimary   * topWash * 0.10;
        col += uSecondary * glowR   * 0.15;
        col += uTertiary  * glowL   * 0.10;
    } else {
        col = mix(col, uPrimary,   topWash * 0.052);
        col = mix(col, uSecondary, glowR   * 0.100);
        col = mix(col, uTertiary,  glowL   * 0.065);
    }

    // 顶部细腻高空微光点（仅 uv.y < 0.18，轻盈精致）
    if (uv.y < 0.18) {
        float2 starGrid = (fragCoord / max(min(uResolution.x, uResolution.y), 1.0)) * 38.0
                        + float2(uTilt.x * 0.40, uTilt.y * 0.25);
        float2 cell = floor(starGrid);
        float2 starFrac = fract(starGrid) - 0.5;
        float rnd = hash12(cell);
        if (rnd > 0.948) {
            float2 jitter = float2(hash12(cell + 17.3), hash12(cell + 31.7)) - 0.5;
            float d = length(starFrac - jitter * 0.45);
            float speck = exp(-d * d * 95.0) * smoothstep(0.948, 1.0, rnd);
            float fadeY = (1.0 - smoothstep(0.08, 0.18, uv.y));
            float3 speckCol = mix(float3(1.0, 1.0, 1.0), float3(0.88, 0.94, 1.0), uIsDark);
            col = mix(col, speckCol, speck * fadeY * mix(0.28, 0.34, uIsDark));
        }
    }

    // 4. 三层自然叠合的极淡柔雾云带（纯色彩与明度空间纵深，大幅放淡融入底色）
    float4 farBand = softCloudBand(
        uv.y, px + uTilt.x * 0.036, 0.155 + uTilt.y * 0.008,
        2.05, 0.45, 0.034, 0.105, 0.145,
        uPrimary, uTertiary
    );
    float4 midBand = softCloudBand(
        uv.y, px + uTilt.x * 0.068, 0.205 + uTilt.y * 0.013,
        1.78, 2.35, 0.030, 0.100, 0.155,
        uSecondary, uPrimary
    );
    float4 nearBand = softCloudBand(
        uv.y, px + uTilt.x * 0.102, 0.265 + uTilt.y * 0.018,
        1.52, 4.10, 0.026, 0.095, 0.165,
        uTertiary, uSecondary
    );

    if (uIsDark > 0.5) {
        col += farBand.rgb  * farBand.a  * 0.11 * topEnv;
        col += midBand.rgb  * midBand.a  * 0.13 * topEnv;
        col += nearBand.rgb * nearBand.a * 0.10 * topEnv;
        col = col / (1.0 + col * 0.20);
    } else {
        col = mix(col, farBand.rgb,  farBand.a  * 0.075 * topEnv);
        col = mix(col, midBand.rgb,  midBand.a  * 0.095 * topEnv);
        col = mix(col, nearBand.rgb, nearBand.a * 0.070 * topEnv);
    }

    // 5. 8-bit 微抖动消除渐变色带
    float dither = (hash12(fragCoord) - 0.5) / 255.0;
    col = clamp(col + dither, 0.0, 1.0);

    return half4(half3(col * uOpacity), half(uOpacity));
}
"""
