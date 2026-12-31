#pragma once

namespace onebox::android::pinball_shader {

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
    float scaleY = uView.w;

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

}  // namespace onebox::android::pinball_shader
