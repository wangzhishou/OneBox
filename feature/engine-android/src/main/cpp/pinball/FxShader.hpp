#pragma once

namespace onebox::android::pinball_shader {

// ─── 2. 软阴影 + 流体彗尾 + 光纤瞄准束 + 靶心微环 + 十字棱光束 Pass ─────────────

constexpr const char* kFxVert = R"(#version 300 es
precision highp float;

layout(location=0) in vec2 aCorner;
layout(location=1) in vec4 iGeom;    // x, y, halfLenX, halfLenY (world units)
layout(location=2) in vec4 iMeta;    // angle, kind (0=shadow,1=trail,2=aimRay,3=aimRing,4=laserBeam), alpha, extra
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
    float c = cos(iMeta.x);
    float s = sin(iMeta.x);
    vec2 scaled = aCorner * 2.0 * iGeom.zw;
    vec2 rot = vec2(scaled.x * c - scaled.y * s, scaled.x * s + scaled.y * c);
    vec2 world = iGeom.xy + rot;
    float elev = iMeta.y < 0.5 ? 0.0 : (iMeta.y < 1.5 ? 8.0 : (iMeta.y > 3.5 ? 11.0 : 5.0));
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
    // 0: 柔和投影
    if (vKind < 0.5) {
        if (vExtra > 0.5) {
            vec2 p = vLocal * vSize;
            vec2 b = max(vSize - vec2(5.5), vec2(1.0));
            float r = min(b.x, b.y) * 0.40;
            float d = sdRoundRect(p, b, r);
            float a = exp(-max(d, 0.0) * 0.34) * (1.0 - smoothstep(-2.0, 9.0, d)) * vAlpha;
            if (a < 0.002) discard;
            fragColor = vec4(vColor.rgb * a, a);
            return;
        }
        vec2 pContact = vLocal + vec2(0.14, 0.18);
        vec2 pCast = vLocal - vec2(0.08, 0.10);
        float contact = exp(-dot(pContact, pContact) * 6.5) * 0.56;
        float castS = exp(-dot(pCast, pCast) * 3.0) * 0.44;
        float edgeFade = 1.0 - smoothstep(0.62, 1.0, dot(vLocal, vLocal));
        float a = clamp((contact + castS) * edgeFade * vAlpha, 0.0, 0.72);
        if (a < 0.002) discard;
        fragColor = vec4(vColor.rgb * a, a);
        return;
    }

    // 1: 丝绸彗尾（vExtra > 0.5 时为穿透彗星虹彩光带）
    if (vKind < 1.5) {
        float along = clamp((vLocal.x + 1.0) * 0.5, 0.0, 1.0);
        float widthAt = mix(0.22, 0.96, pow(along, 0.60));
        float crossD = abs(vLocal.y) / max(widthAt, 0.05);
        float profile = exp(-crossD * crossD * 2.8)
            * smoothstep(0.0, 0.18, along)
            * (1.0 - smoothstep(0.86, 1.0, along));
        float a = clamp(profile * vAlpha, 0.0, 0.90);
        if (a < 0.002) discard;
        vec3 base = vColor.rgb;
        if (vExtra > 0.5) {
            float shimmer = 0.5 + 0.5 * sin(along * 9.0 - uTime * 14.0);
            base = mix(base, vec3(1.0, 0.96, 0.90), shimmer * 0.42);
        }
        vec3 col = mix(base, vec3(1.0), profile * (uIsDark > 0.5 ? 0.42 : 0.24));
        fragColor = vec4(col * a, a);
        return;
    }

    // 2: 光纤折射瞄准脉冲束
    if (vKind < 2.5) {
        float along = (vLocal.x + 1.0) * 0.5;
        float worldDist = along * vSize.x * 2.0;
        float taper = smoothstep(0.0, 0.06, along) * (1.0 - smoothstep(0.92, 1.0, along));
        float beamY = abs(vLocal.y);
        // 纤细连续光纤芯 + 向上流动的光脉冲段
        float filament = exp(-beamY * beamY * 14.0) * 0.34;
        float pulsePhase = fract((worldDist - uTime * 68.0) / 34.0) - 0.5;
        float pulseDash = exp(-pulsePhase * pulsePhase * 26.0) * exp(-beamY * beamY * 6.5);
        float boost = vExtra > 0.5 ? 1.25 : 1.0;
        float a = min(0.94, (filament + pulseDash * 0.92) * taper * vAlpha * boost);
        if (a < 0.002) discard;
        vec3 col = mix(vColor.rgb, vec3(1.0), pulseDash * (uIsDark > 0.5 ? 0.65 : 0.36));
        fragColor = vec4(col * a, a);
        return;
    }

    // 3: 瞄准落点双环聚焦靶心
    if (vKind < 3.5) {
        float r = length(vLocal);
        float breath = 0.76 + 0.12 * sin(uTime * 5.6);
        float outerRing = 1.0 - smoothstep(0.06, 0.16, abs(r - breath * 0.80));
        float innerDot = 1.0 - smoothstep(0.14, 0.26, r);
        float halo = exp(-r * r * 3.8) * (vExtra > 0.5 ? 0.52 : 0.22);
        float a = clamp((outerRing * 0.88 + innerDot * 0.72 + halo) * vAlpha, 0.0, 0.95);
        if (a < 0.002) discard;
        vec3 col = mix(vColor.rgb, vec3(1.0), clamp(innerDot * 0.55 + halo * 0.4, 0.0, 0.85));
        fragColor = vec4(col * a, a);
        return;
    }

    // 4: 十字棱光束（Laser Cross）高能光学射线
    float crossY = abs(vLocal.y);
    float edgeTaper = 1.0 - smoothstep(0.88, 1.0, abs(vLocal.x));
    float core = exp(-crossY * crossY * 22.0);
    float aura = exp(-crossY * crossY * 3.6) * 0.62;
    float shimmer = 0.88 + 0.12 * sin(vLocal.x * 18.0 - uTime * 28.0);
    float a = clamp((core + aura) * edgeTaper * shimmer * vAlpha, 0.0, 0.96);
    if (a < 0.002) discard;
    vec3 col = mix(vColor.rgb, vec3(1.0), clamp(core * 0.88 + 0.12, 0.0, 1.0));
    fragColor = vec4(col * a, a);
}
)";

}  // namespace onebox::android::pinball_shader
