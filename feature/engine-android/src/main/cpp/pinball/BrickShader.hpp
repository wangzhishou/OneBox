#pragma once

namespace onebox::android::pinball_shader {

// ─── 3A. 单 Pass 解析光学琉璃晶块 + 宝石道具锚点 + 悬浮挡板 Pass ──────────────────
// 2D 下极低开销解析光学切面；2.5D/3D 下同一次 Draw Call 解析绘制折射厚壁，零额外实例

constexpr const char* kBrickVert = R"(#version 300 es
precision highp float;

layout(location=0) in vec2 aCorner;
layout(location=1) in vec4 iGeom;    // x, y, width, height
layout(location=2) in vec4 iMeta;    // rotation, kind (0..9), crackOrHitOffset, hitFlash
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
out float vExtrude;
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
    float scaleY = uView.w;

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
    float kind = iMeta.y;
    float relief = clamp(uView.y, 0.0, 1.0);
    bool isPaddle = kind > 5.5 && kind < 6.5;
    bool isNormalOrWall = kind < 0.5 || (kind > 4.5 && kind < 5.5);

    // 2.5D/3D 单 Pass 底部折射厚壁延展（2D 下 extrude=0，零额外片元）
    float extrude = relief > 0.08
        ? (isPaddle ? 5.2 : (isNormalOrWall ? 3.2 : 4.6)) * relief
        : 0.0;
    float elev = isPaddle ? 7.5 : (isNormalOrWall ? 2.5 * relief : 5.0 * relief);

    vec2 padSize = iGeom.zw + vec2(3.0, 3.0 + extrude);
    vec2 scaled = aCorner * padSize;
    // 顶部保持对齐，向下延展厚度区域
    scaled.y += extrude * 0.5;
    vec2 rot = vec2(scaled.x * c - scaled.y * s, scaled.x * s + scaled.y * c);
    vec2 world = iGeom.xy + rot;
    gl_Position = vec4(projectWorld(world, elev), 0.0, 1.0);
    vLocal = scaled;
    vSize = iGeom.zw;
    vKind = kind;
    vCrack = iMeta.z;
    vHitFlash = iMeta.w;
    vExtrude = extrude;
    vColor = iColor;
    vAccent = iAccent;
    vWorldPos = iGeom.xy;

    // 整张织锦共享一道斜向天窗柔和光带，消除单调复制感
    if (!isPaddle) {
        float band = dot(world - vec2(300.0, 340.0), vec2(0.00145, 0.00095));
        float light = max(0.0, 1.0 - (band + 0.18) * (band + 0.18) * 2.0);
        vColor.rgb *= 0.96 + 0.075 * light;
    }
}
)";

constexpr const char* kBrickFrag = R"(#version 300 es
precision highp float;

in vec2 vLocal;
in vec2 vSize;
in float vKind;
in float vCrack;
in float vHitFlash;
in float vExtrude;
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
uniform sampler2D uNoiseTex;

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
    float kind = vKind;
    bool isPaddle = kind > 5.5 && kind < 6.5;
    bool isWall = kind > 4.5 && kind < 5.5;
    bool isNormal = kind < 0.5;

    vec2 halfS = max(vSize * 0.5, vec2(1.0));
    float minHalf = min(halfS.x, halfS.y);
    float cornerR = isPaddle ? minHalf * 0.94 : (isWall ? minHalf * 0.24 : minHalf * 0.36);

    float dTop = sdRoundRect(vLocal, halfS, cornerR);
    float aa = max(fwidth(dTop), 0.34);
    float topMask = 1.0 - smoothstep(-aa, aa, dTop);

    // 单 Pass 解析底部折射厚壁（仅 2.5D/3D 激活）
    float sideMask = 0.0;
    if (vExtrude > 0.2) {
        vec2 shifted = vec2(vLocal.x, vLocal.y - vExtrude);
        float dBot = sdRoundRect(shifted, halfS, cornerR);
        float botMask = 1.0 - smoothstep(-aa, aa, dBot);
        sideMask = max(0.0, botMask - topMask);
    }

    float totalMask = clamp(topMask + sideMask, 0.0, 1.0);
    float glyphAA = max(fwidth(length(vLocal / minHalf)), 0.038);
    if (totalMask < 0.002) discard;

    float fade = 1.0 - uOverlayDim * (isPaddle ? 0.84 : 0.88);

    // 纯厚壁区域（顶面之下）直接走轻量折射暗面着色
    if (topMask < 0.02 && sideMask > 0.002) {
        vec2 normP = vLocal / halfS;
        vec3 sideCol = vColor.rgb * (uIsDark > 0.5 ? 0.60 : 0.80);
        sideCol *= mix(1.08, 0.86, clamp(normP.x * 0.5 + 0.5, 0.0, 1.0));
        float outA = sideMask * clamp(vColor.a, 0.0, 1.0) * fade;
        fragColor = vec4(clamp(sideCol, 0.0, 1.0) * outA, outA);
        return;
    }

    // 极简解析圆角法线方向
    vec2 q = abs(vLocal) - halfS + cornerR;
    vec2 outside = max(q, vec2(0.0));
    vec2 nXYDir = sign(vLocal) * (max(q.x, q.y) > 0.0
        ? outside * inversesqrt(max(dot(outside, outside), 1e-6))
        : (q.x > q.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0)));
    vec2 normP = vLocal / halfS;
    float grain = (texture(uNoiseTex, gl_FragCoord.xy / 64.0).r - 0.5) * 0.018;

    // ─── 普通琉璃晶块 & 建筑墙：2D 高性能光学切面快速路径 ───
    if (isNormal || isWall) {
        float edgeBand = smoothstep(-max(minHalf * 0.24, aa * 1.8), 0.0, dTop);
        float incidence = dot(nXYDir, vec2(-0.55, -0.83));
        float topSheen = clamp(0.5 - normP.y * 0.5, 0.0, 1.0);
        // 内部柔和通透光心（消除扁平死板色块）
        float innerGlass = exp(-dot(normP + vec2(0.12, 0.20), normP + vec2(0.12, 0.20)) * 1.55);
        float bevel = edgeBand * incidence * mix(0.085, 0.20, relief);

        vec3 face = vColor.rgb * (0.94 + topSheen * 0.09 + bevel);
        // 顶部冰晶微高光 + 内部次表面柔光
        vec3 glintTint = uIsDark > 0.5 ? mix(vColor.rgb, vec3(1.0), 0.72) : vec3(1.0);
        face += glintTint * (max(bevel, 0.0) * (uIsDark > 0.5 ? 0.52 : 0.48) + innerGlass * (uIsDark > 0.5 ? 0.08 : 0.06));
        // 精致 1px 上沿折射棱线
        float topRim = (1.0 - smoothstep(0.0, max(aa * 1.7, 1.0), abs(dTop + 0.6))) * clamp(incidence * 0.8 + 0.35, 0.0, 1.0);
        face = mix(face, vec3(1.0), topRim * (uIsDark > 0.5 ? 0.22 : 0.34));
        if (isWall) {
            face = mix(face, vAccent.rgb, 0.22);
        }
        face += vec3(grain);
        if (vHitFlash > 0.01) {
            face = mix(face, vec3(1.0), vHitFlash * 0.52);
        }
        float a = topMask * vColor.a * fade;
        fragColor = vec4(clamp(face, 0.0, 1.0) * a, a);
        return;
    }

    // ─── 宝石焦点道具砖 & 悬浮光学挡板 ───
    float bevelW = minHalf * (isPaddle ? 0.34 : 0.28);
    float bevelT = smoothstep(-bevelW, 0.0, dTop);
    float bevelScale = mix(0.42, 1.0, relief);
    float bevelSlope = (isPaddle ? 0.68 : 0.54) * bevelT * bevelScale;
    vec2 pillow = normP * (isPaddle ? vec2(0.035, 0.10) : vec2(0.04, 0.06)) * bevelScale;
    vec3 N = normalize(vec3(nXYDir * bevelSlope + pillow, max(0.35, sqrt(max(0.05, 1.0 - bevelSlope * bevelSlope)))));

    vec3 V = vec3(0.0, 0.0, 1.0);
    vec3 keyL = normalize(vec3(-0.38, -0.52, 0.77));
    vec3 Hkey = normalize(keyL + V);
    float keyDiff = max(dot(N, keyL), 0.0);
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.3);

    vec3 baseCol = vColor.rgb;
    vec3 inkCol = vAccent.a > 0.01 ? vAccent.rgb : vec3(0.15);
    float specPow = isPaddle ? 64.0 : 48.0;
    float specBoost = (isPaddle ? 0.36 : 0.28) * mix(0.55, 1.0, relief);
    vec3 emissive = vec3(0.0);

    float sheenGrad = mix(uIsDark > 0.5 ? 1.08 : 1.04, uIsDark > 0.5 ? 0.90 : 0.88, clamp(normP.y * 0.5 + 0.5, 0.0, 1.0));
    vec3 albedo = clamp(baseCol * sheenGrad, 0.0, 1.0);

    if (isPaddle) {
        // 中央瞄准宝石刻度
        float centerTick = (1.0 - smoothstep(1.3, 2.8, abs(vLocal.x)))
            * (1.0 - smoothstep(minHalf * 0.34, minHalf * 0.54, abs(vLocal.y)));
        vec3 tickCol = uIsDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.70) : vec3(1.0);
        albedo = mix(albedo, tickCol, centerTick * 0.52);

        // 顶部镜面光刃
        float streak = (normP.y + 0.62) * 8.5;
        float topStreak = exp(-streak * streak) * (1.0 - smoothstep(0.66, 0.96, abs(normP.x)));
        emissive += vec3(1.0, 0.99, 0.98) * topStreak * (uIsDark > 0.5 ? 0.30 : 0.32);

        // 接球横向能量冲击光波
        if (vHitFlash > 0.01) {
            float hitLocalX = vCrack * halfS.x;
            float distFromHit = abs(vLocal.x - hitLocalX) / max(halfS.x, 1.0);
            float wavePos = (1.0 - vHitFlash) * 1.48;
            float waveDelta = (distFromHit - wavePos) * 5.0;
            float wave = exp(-waveDelta * waveDelta) * vHitFlash;
            vec3 pulseCol = uIsDark > 0.5 ? mix(uPrimary.rgb, vec3(1.0), 0.68) : vec3(1.0);
            emissive += pulseCol * (wave * 0.72 + vHitFlash * 0.20);
        }
    } else {
        vec2 u = vLocal / minHalf;
        float uAa = glyphAA;
        vec3 symCol = uIsDark > 0.5 ? mix(inkCol, vec3(1.0), 0.44) : inkCol;

        // 宝石道具共有柔和呼吸内光晕，一眼区分于普通晶块
        float gemHalo = exp(-dot(u, u) * 1.45);
        float innerBorder = 1.0 - smoothstep(0.0, max(aa * 2.0, 1.1), abs(dTop + 1.4));
        emissive += mix(baseCol, vec3(1.0), 0.55) * innerBorder * (uIsDark > 0.5 ? 0.28 : 0.16);

        if (kind > 0.5 && kind < 1.5) {
            // 1: +3 分裂晶核（清晰加号 + 呼吸光心）
            float pulse = 0.78 + 0.22 * sin(uTime * 3.6 + vWorldPos.x * 0.03 + vWorldPos.y * 0.02);
            float crossH = max(abs(u.x) - 0.54, abs(u.y) - 0.145);
            float crossV = max(abs(u.x) - 0.135, abs(u.y) - 0.50);
            float crossMask = 1.0 - smoothstep(-uAa, uAa, min(crossH, crossV));
            albedo = mix(albedo, symCol, crossMask);
            emissive += mix(baseCol, vec3(1.0), 0.52) * gemHalo * pulse * (uIsDark > 0.5 ? 0.34 : 0.18);
        } else if (kind >= 1.5 && kind < 2.5) {
            // 2: 变大晶核（同心双环 + 珍珠光心）
            float r = length(u);
            float outerRing = 1.0 - smoothstep(-uAa, uAa, abs(r - 0.46) - 0.11);
            float innerDot = 1.0 - smoothstep(-uAa, uAa, r - 0.17);
            float breath = 0.76 + 0.24 * sin(uTime * 3.0 + vWorldPos.y * 0.04);
            albedo = mix(albedo, symCol, max(outerRing, innerDot * 0.92));
            emissive += mix(baseCol, vec3(1.0), 0.48) * gemHalo * breath * (uIsDark > 0.5 ? 0.28 : 0.14);
        } else if (kind >= 2.5 && kind < 3.5) {
            // 3: 装甲锁孔砖（双层切面框 + 裂纹光脉）
            float innerBox = abs(dTop + minHalf * 0.36) - minHalf * 0.09;
            float frameMask = 1.0 - smoothstep(-aa, aa, innerBox);
            albedo = mix(albedo, symCol, frameMask * 0.90);
            specPow = 72.0;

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
                albedo = mix(albedo, vec3(0.98, 0.99, 1.0), crackLine * 0.72);
                emissive += mix(uPrimary.rgb, vec3(1.0), 0.65) * crackGlint * (uIsDark > 0.5 ? 0.50 : 0.28);
            }
        } else if (kind >= 3.5 && kind < 4.5) {
            // 4: 连锁炸弹（暖珀切面菱核 + 脉冲火心）
            float pulse = 0.72 + 0.28 * sin(uTime * 5.6 + vWorldPos.x * 0.05);
            float diamond = abs(u.x) + abs(u.y) - 0.56;
            float dMask = 1.0 - smoothstep(-uAa, uAa, diamond);
            float core = 1.0 - smoothstep(-uAa, uAa, length(u) - 0.18);
            vec3 ember = uIsDark > 0.5 ? mix(uErrorInk.rgb, vec3(1.0, 0.80, 0.68), 0.40) : inkCol;
            albedo = mix(albedo, ember, dMask * 0.92);
            albedo = mix(albedo, mix(baseCol, vec3(1.0, 0.95, 0.88), 0.62), core * 0.92);
            emissive += mix(uErrorInk.rgb, vec3(1.0, 0.84, 0.72), 0.45) * gemHalo * pulse * (uIsDark > 0.5 ? 0.48 : 0.22);
        } else if (kind >= 6.5 && kind < 7.5) {
            // 7: 十字棱光束（Laser Cross：四角星芒 + 延伸十字光学准线）
            float pulse = 0.75 + 0.25 * sin(uTime * 4.8 + vWorldPos.x * 0.04);
            float star = min(
                max(abs(u.x) - 0.68, abs(u.y) - 0.10),
                max(abs(u.x) - 0.10, abs(u.y) - 0.62)
            );
            float diag = abs(u.x) + abs(u.y) - 0.34;
            float maskStar = 1.0 - smoothstep(-uAa, uAa, min(star, diag));
            float centerDot = 1.0 - smoothstep(-uAa, uAa, length(u) - 0.14);
            albedo = mix(albedo, symCol, maskStar * 0.92);
            albedo = mix(albedo, vec3(1.0), centerDot * 0.85);
            emissive += mix(uPrimary.rgb, vec3(1.0), 0.60) * gemHalo * pulse * (uIsDark > 0.5 ? 0.50 : 0.24);
        } else if (kind >= 7.5 && kind < 8.5) {
            // 8: 虹彩穿透彗星（Pierce：双层锐利上指光箭）
            float pulse = 0.78 + 0.22 * sin(uTime * 4.2 + vWorldPos.y * 0.05);
            float chev1 = min(
                sdSegment(u, vec2(-0.42, 0.08), vec2(0.0, -0.34)),
                sdSegment(u, vec2(0.0, -0.34), vec2(0.42, 0.08))
            ) - 0.095;
            float chev2 = min(
                sdSegment(u, vec2(-0.34, 0.42), vec2(0.0, 0.08)),
                sdSegment(u, vec2(0.0, 0.08), vec2(0.34, 0.42))
            ) - 0.085;
            float maskChev = 1.0 - smoothstep(-uAa, uAa, min(chev1, chev2));
            albedo = mix(albedo, symCol, maskChev * 0.92);
            emissive += mix(baseCol, vec3(1.0, 0.96, 0.88), 0.55) * gemHalo * pulse * (uIsDark > 0.5 ? 0.42 : 0.20);
        } else if (kind >= 8.5) {
            // 9: 柔光底盾（Aegis Shield：优雅光学弧盾 + 中央光点）
            float pulse = 0.80 + 0.20 * sin(uTime * 3.2 + vWorldPos.x * 0.03);
            vec2 arcP = u - vec2(0.0, 0.24);
            float arcR = length(arcP);
            float arcBand = abs(arcR - 0.52) - 0.095;
            float arcCut = arcP.y + 0.08;
            float arcSdf = max(arcBand, arcCut);
            float maskArc = 1.0 - smoothstep(-uAa, uAa, arcSdf);
            float pearl = 1.0 - smoothstep(-uAa, uAa, length(u - vec2(0.0, 0.14)) - 0.14);
            albedo = mix(albedo, symCol, max(maskArc * 0.92, pearl * 0.88));
            emissive += mix(uPrimary.rgb, vec3(0.92, 0.98, 1.0), 0.55) * gemHalo * pulse * (uIsDark > 0.5 ? 0.36 : 0.18);
        }
    }

    float specSharp = pow(max(dot(N, Hkey), 0.0), specPow) * specBoost * (uIsDark > 0.5 ? 1.0 : 0.80);
    float specBroad = pow(max(dot(N, Hkey), 0.0), 12.0) * (uIsDark > 0.5 ? 0.11 : 0.07);
    float flatLit = uIsDark > 0.5 ? 0.96 : 0.94;
    float reliefLit = uIsDark > 0.5 ? (0.60 + keyDiff * 0.40) : (0.58 + keyDiff * 0.38);

    vec3 lit = albedo * mix(flatLit, reliefLit, relief)
        + vec3(1.0, 0.99, 0.97) * (specSharp + specBroad)
        + mix(albedo * 1.25, vec3(1.0), 0.64) * fresnel * (uIsDark > 0.5 ? 0.42 : 0.22)
        + emissive
        + vec3(grain);

    float edgeHighlight = (1.0 - smoothstep(0.0, max(aa * 1.8, 1.0), abs(dTop + 0.65))) * 0.14;
    lit = mix(lit, vec3(1.0), edgeHighlight * mix(0.55, max(0.30, keyDiff), relief));

    if (!isPaddle && vHitFlash > 0.01) {
        lit = mix(lit, vec3(1.0), vHitFlash * 0.50);
    }

    if (isPaddle) {
        float endCap = smoothstep(0.84, 0.97, abs(normP.x));
        float seam = 1.0 - smoothstep(0.004, 0.015, abs(abs(normP.x) - 0.83));
        lit = mix(lit, uPrimary.rgb, 0.24 * endCap + 0.38 * seam);
    }
    float outA = topMask * clamp(vColor.a, 0.0, 1.0) * fade;
    fragColor = vec4(clamp(lit, 0.0, 1.0) * outA, outA);
}
)";

}  // namespace onebox::android::pinball_shader
