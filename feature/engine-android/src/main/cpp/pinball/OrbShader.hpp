#pragma once

namespace onebox::android::pinball_shader {

// ─── 3B. 解析折射琉璃球体 + 变大光学环 + 穿透彗星虹彩光冕 Pass ──────────────────

constexpr const char* kOrbVert = R"(#version 300 es
precision highp float;

layout(location=0) in vec2 aCorner;
layout(location=1) in vec4 iGeom;    // x, y, radius, quadScale
layout(location=2) in vec4 iVelMeta; // vx, vy, enlargeRatio, flash
layout(location=3) in vec4 iColor;
layout(location=4) in vec4 iAccent;  // rgb = accent, a = pierceRatio

uniform vec2 uResolution;
uniform vec4 uTransform;
uniform vec4 uBoundsY;
uniform vec4 uView;
uniform vec2 uShake;

out vec2 vLocal;
out vec2 vVel;
out float vEnlarge;
out float vPierce;
out float vFlash;
out vec4 vColor;
out vec3 vAccent;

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
    float scaleY = uView.w;

    vec2 centerW = iGeom.xy + uShake;
    float r = iGeom.z;
    float qScale = iGeom.w;
    float v = (centerW.y - minY) / spanY;
    float W = max(0.35, 1.0 + k * (1.0 - v));
    float baseCenterX = originX + worldW * 0.5 * pxPerUnit;
    float baseBottomY = originY + maxY * pxPerUnit;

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
    vPierce = iAccent.a;
    vFlash = iVelMeta.w;
    vColor = iColor;
    vAccent = iAccent.rgb;
}
)";

constexpr const char* kOrbFrag = R"(#version 300 es
precision highp float;

in vec2 vLocal;
in vec2 vVel;
in float vEnlarge;
in float vPierce;
in float vFlash;
in vec4 vColor;
in vec3 vAccent;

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

    float sweep = 0.5 + 0.5 * sin(atan(hitPos.y, hitPos.x) * 2.0 - uTime * 4.4 + yaw);
    float depthShade = clamp(0.72 + zHit * 0.24, 0.44, 1.18);
    float spec = pow(sweep, 5.0) * 0.65;
    vec3 col = ringTint * depthShade + vec3(1.0) * spec;
    float alpha = mask * (isDark > 0.5 ? 0.84 : 0.70) * clamp(0.78 + zHit * 0.18, 0.45, 1.0);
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

    float fade = 1.0 - uOverlayDim * 0.88;
    vec4 accum = vec4(0.0);

    // 穿透彗星虹彩光冕 / 深色柔和微晕
    if (vPierce > 0.01) {
        float pulse = 0.82 + 0.18 * sin(uTime * 10.0);
        float corona = exp(-r2 * 1.25) * 0.46 * pulse * vColor.a * fade;
        vec3 pCol = mix(uTertiary.rgb, vec3(1.0, 0.96, 0.86), 0.52);
        accum = overBlend(vec4(pCol * corona, corona), accum);
    } else if (uIsDark > 0.5) {
        float halo = exp(-r2 * 1.45) * (vEnlarge > 0.01 ? 0.28 : 0.20) * vColor.a * fade;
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
        float ringTilt = mix(0.06, 0.76, relief);
        evalGyroRing(vLocal, 1.46, 0.070, ringTilt, uTime * 2.2, ringTint, uIsDark, rBehind, rFront, sphereZ, sphereMask);
        accum = overBlend(rBehind * (vColor.a * fade * ringVis), accum);
    }

    if (sphereMask > 0.001) {
        vec3 baseBody = uIsDark > 0.5 ? mix(vColor.rgb, vec3(1.0), 0.44) : vColor.rgb;
        if (vPierce > 0.01) {
            baseBody = mix(baseBody, vec3(1.0, 0.95, 0.88), 0.45);
        }
        float edge = 1.0 - sphereZ;
        float rim = edge * edge;
        vec3 lit = baseBody * (1.0 - (0.14 + relief * 0.14) * (p.y * 0.85 + p.x * 0.45));
        // 精致天窗镜面高光
        vec2 window = (p + vec2(0.28, 0.34)) * vec2(3.5, 4.9);
        float glint = 1.0 - smoothstep(0.08, 1.32, dot(window, window));
        lit = mix(lit, vec3(1.0), glint * (0.68 + relief * 0.32));
        // 下半部光学弯月焦散（全视角保留，让 2D 球也晶莹通透）
        if (uView.z < 0.5) {
            float crescent = max(0.0, 1.0 - abs(r - 0.70) * 5.2);
            float caustic = crescent * max(0.0, dot(p, vec2(0.6, 0.8)));
            lit += mix(uSurface.rgb, vAccent, 0.38) * caustic * (0.28 + relief * 0.34);
        }
        lit = mix(lit, uIsDark > 0.5 ? uPrimary.rgb : baseBody * 0.36, rim * 0.65);
        lit += vec3(rim * max(0.0, -p.y) * 0.58);

        if (vFlash > 0.01) {
            lit = mix(lit, vec3(1.0), vFlash * 0.52);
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

}  // namespace onebox::android::pinball_shader
