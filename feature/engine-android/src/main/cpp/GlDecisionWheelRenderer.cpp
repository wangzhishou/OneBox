#include "GlDecisionWheelRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstddef>
#include <vector>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr GLenum kGlTextureMaxAnisotropyExt = 0x84FE;
constexpr GLenum kGlMaxTextureMaxAnisotropyExt = 0x84FF;

struct WheelVertex {
    float x, y, z;
    float nx, ny, nz;
    float u, v;
    float roughness;
    float metallic;
    float useTex;
};

constexpr const char* kBackdropVert = R"(#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0) : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

// Pure transparent backdrop: crisp theme ripples & settle sparks
constexpr const char* kBackdropFrag = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform vec2 uResolution;
uniform vec2 uHeroCenter;
uniform float uHeroScale;
uniform float uSettleGlow;
uniform vec3 uPrimary;
uniform vec3 uTertiary;
uniform vec4 uRipples[4];
uniform int uParticleCount;
uniform vec4 uParticlesA[32]; // xy, size, alpha
uniform vec4 uParticlesB[32]; // rot, tintMix, 0, 0
out vec4 fragColor;

void main() {
    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    float rad = 0.42 * clamp(uHeroScale, 0.6, 1.3);

    float rippleAcc = 0.0;
    for (int i = 0; i < 4; ++i) {
        vec4 rp = uRipples[i];
        if (rp.z >= 0.0 && rp.z < 1.25) {
            vec2 rd = (vUv - rp.xy) * (uResolution / minDim);
            float rDist = length(rd);
            float waveR = rad * 0.90 + rp.z * 0.30;
            float fade = 1.0 - rp.z / 1.25;
            fade = fade * fade;
            rippleAcc += exp(-pow((rDist - waveR) / 0.012, 2.0)) * fade * rp.w * 0.32;
        }
    }

    vec3 col = mix(uPrimary, uTertiary, 0.25 + 0.35 * uSettleGlow);
    float alpha = clamp(rippleAcc, 0.0, 0.42);

    vec3 sparkColor = vec3(0.0);
    float sparkAlpha = 0.0;
    int count = clamp(uParticleCount, 0, 32);
    for (int i = 0; i < count; ++i) {
        vec4 pa = uParticlesA[i];
        if (pa.w <= 0.005) continue;
        vec2 pd = (vUv - pa.xy) * (uResolution / minDim);
        float c = cos(uParticlesB[i].x);
        float s = sin(uParticlesB[i].x);
        vec2 rp = vec2(pd.x * c - pd.y * s, pd.x * s + pd.y * c);
        float sz = max(pa.z, 0.002);
        float dDiamond = (abs(rp.x) + abs(rp.y)) / sz;
        float dCore = length(rp) / (sz * 0.45);
        float shape = smoothstep(1.0, 0.15, dDiamond) * 0.72 + smoothstep(1.0, 0.0, dCore) * 0.45;
        float a = clamp(shape * pa.w, 0.0, 1.0);
        vec3 pc = mix(uPrimary, mix(uTertiary, vec3(1.0), 0.45), uParticlesB[i].y);
        sparkColor += pc * a;
        sparkAlpha = max(sparkAlpha, a);
    }

    vec3 finalCol = clamp(col * alpha + sparkColor * 0.85, 0.0, 1.0);
    float finalAlpha = clamp(alpha + sparkAlpha * 0.75, 0.0, 0.82);
    fragColor = vec4(finalCol, finalAlpha);
}
)";

// World-space translucent stained-glass caustic & ultra-clean floating elevation cushion
constexpr const char* kCausticVert = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
layout(location=2) in vec2 aUv;

uniform mat4 uViewProj;
uniform mat4 uModel;
uniform vec2 uTilt;
uniform float uDepthFactor;

out vec3 vLocalPos;
out vec2 vUv;

void main() {
    float d = clamp(uDepthFactor, 0.0, 1.0);
    // Slightly offset away from overhead key light so the crystal slab visibly floats above the canvas
    vec3 shifted = vec3(
        aPos.x + (0.045 - uTilt.x * 0.035) * d,
        aPos.y * mix(0.25, 1.0, d),
        aPos.z + (-0.038 - uTilt.y * 0.035) * d
    );
    vLocalPos = aPos;
    vUv = aUv;
    gl_Position = uViewProj * (uModel * vec4(shifted, 1.0));
}
)";

constexpr const char* kCausticFrag = R"(#version 300 es
precision highp float;
in vec3 vLocalPos;
in vec2 vUv;

uniform vec3 uPrimary;
uniform float uIsDark;
uniform float uHasTex;
uniform sampler2D uDialTex;
uniform float uDepthFactor;

out vec4 fragColor;

void main() {
    float d = clamp(uDepthFactor, 0.0, 1.0);
    if (d < 0.04) discard;

    float r = length(vLocalPos.xz);
    if (r > 1.22) discard;

    // Sample pure sector color from outer text-free ring (r = 0.94) with wide angular blur for soft stained-glass caustic
    vec3 causticCol = uPrimary;
    if (uHasTex > 0.5 && r > 0.005) {
        vec2 dir = vLocalPos.xz / r;
        float baseAng = atan(dir.x, -dir.y);
        vec3 acc = vec3(0.0);
        for (int i = -2; i <= 2; ++i) {
            float a = baseAng + float(i) * 0.14;
            vec2 sampleUv = vec2(0.5 + sin(a) * 0.465, 0.5 - cos(a) * 0.465);
            acc += texture(uDialTex, sampleUv).rgb;
        }
        causticCol = acc * 0.2;
    }

    // Soft colored light transmission focused inside the disc + bright rim caustic ring
    float bodyFalloff = (1.0 - smoothstep(0.18, 1.12, r)) * (0.52 + 0.48 * smoothstep(0.10, 0.65, r));
    float rimCaustic = exp(-pow((r - 0.96) / 0.12, 2.0));
    float outerShadow = (1.0 - smoothstep(0.52, 1.18, r)) * smoothstep(0.0, 0.45, r);

    // Light mode: airy tinted glass shadow + luminous sector caustic (ZERO muddy dark gray)
    // Dark mode: soft dark elevation anchor + subtle luminous stained-glass glow
    vec3 shadowTint = uIsDark > 0.5
        ? mix(vec3(0.01, 0.015, 0.03), causticCol * 0.30, 0.38)
        : mix(causticCol * 0.62, mix(uPrimary * 0.48, vec3(0.22, 0.27, 0.36), 0.45), 0.38);

    vec3 glowTint = uIsDark > 0.5
        ? mix(causticCol, vec3(1.0), 0.16)
        : mix(causticCol, mix(causticCol, vec3(1.0), 0.14), 0.30);

    float shadowA = outerShadow * (uIsDark > 0.5 ? 0.25 : 0.145) * d;
    float causticA = (bodyFalloff * 0.14 + rimCaustic * 0.15) * (uIsDark > 0.5 ? 1.20 : 1.05) * d;

    float outAlpha = clamp(shadowA + causticA * (1.0 - shadowA), 0.0, 0.38);
    if (outAlpha < 0.003) discard;

    vec3 premul = shadowTint * shadowA + glowTint * causticA * (1.0 - shadowA);
    premul = min(clamp(premul, 0.0, 1.0), vec3(outAlpha));
    fragColor = vec4(premul, outAlpha);
}
)";

constexpr const char* kMeshVert = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec2 aUv;
layout(location=3) in vec3 aMat; // x=roughness, y=metallic, z=useTexture

uniform mat4 uViewProj;
uniform mat4 uModel;
uniform float uDepthFactor; // 0.0 (2D flat) .. 0.55 (2.5D) .. 1.0 (3D sculpted)

out vec3 vLocalPos;
out vec3 vWorldPos;
out vec3 vWorldNormal;
out vec2 vUv;
out vec3 vMat;

void main() {
    float yScale = mix(0.06, 1.0, uDepthFactor);
    vec3 scaledPos = vec3(aPos.x, aPos.y * yScale, aPos.z);
    vLocalPos = scaledPos;
    vec4 worldPos = uModel * vec4(scaledPos, 1.0);
    vWorldPos = worldPos.xyz;
    // Correct inverse-transpose normal scaling for non-uniform Y depth scaling
    vec3 nScaled = normalize(vec3(aNormal.x * yScale, aNormal.y, aNormal.z * yScale));
    vWorldNormal = normalize(mat3(uModel) * nScaled);
    vUv = aUv;
    vMat = aMat;
    gl_Position = uViewProj * worldPos;
}
)";

// Sculpted translucent crystal/acrylic 2D / 2.5D / 3D wheel fragment shader:
// - Preserves exact theme & sector colors while delivering physical multi-layer glass translucency
// - Pass 1 (uPassMode == 1): translucent interior far-wall & bottom crystal base (text-free, zero ghosting)
// - Pass 2 (uPassMode == 0): optical beveled top dial, carved sector grooves, clearcoat dome hub, jewel pegs & faceted pointer
constexpr const char* kMeshFrag = R"(#version 300 es
precision highp float;
in vec3 vLocalPos;
in vec3 vWorldPos;
in vec3 vWorldNormal;
in vec2 vUv;
in vec3 vMat;

uniform vec3 uCameraPos;
uniform vec3 uPrimary;
uniform vec3 uSurface;
uniform vec3 uOnSurface;
uniform vec2 uTilt;
uniform float uIsDark;
uniform float uHasTex;
uniform sampler2D uDialTex;
uniform vec3 uWinnerRange; // x=startRad, y=sweepRad, z=hasHighlight
uniform float uSettleGlow;
uniform float uSpinEnergy;
uniform float uDepthFactor;
uniform int uPartId;      // 1=dial, 2=peg, 3=hub, 4=pointer
uniform int uPassMode;    // 0=front surface, 1=back interior crystal pass
uniform int uPegCount;
uniform float uPegAngles[32];
uniform float uPointerDeflect;

out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

// Signed distance from 2D point p to segment ab
float distToSegment(vec2 p, vec2 a, vec2 b, out float tOut) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-5), 0.0, 1.0);
    tOut = h;
    return length(pa - ba * h);
}

void main() {
    float depth = clamp(uDepthFactor, 0.0, 1.0);
    float yScale = mix(0.06, 1.0, depth);
    vec3 N = normalize(vWorldNormal);
    if (uPassMode == 1) {
        N = -N;
    }
    vec3 V = normalize(uCameraPos - vWorldPos);

    float roughness = clamp(vMat.x, 0.06, 0.95);
    float metallic = clamp(vMat.y, 0.0, 1.0);
    float useTex = vMat.z * uHasTex;

    vec3 hubBase = mix(
        mix(uSurface, vec3(0.99, 0.99, 1.00), 0.78),
        mix(uSurface, uOnSurface, 0.18),
        uIsDark
    );
    vec3 pegBase = mix(
        mix(uPrimary, vec3(0.99, 0.99, 1.00), 0.56),
        mix(uPrimary, uOnSurface, 0.52),
        uIsDark
    );

    vec3 albedo = hubBase;
    float outAlpha = 0.78;
    float textMask = 0.0;
    float grooveHighlight = 0.0;
    float pointerShadow = 0.0;
    bool isDialSide = false;
    bool isDialBottom = false;
    float unscaledY = vLocalPos.y / max(yScale, 0.01);

    if (uPartId == 1) {
        float radial = length(vLocalPos.xz);
        isDialBottom = (unscaledY < -0.217 && depth > 0.04);
        isDialSide = (!isDialBottom && unscaledY < -0.002 && depth > 0.04);

        // On back-face interior bottom base, sample pure sector color at r=0.94 so text NEVER ghosts through the glass
        vec2 sampleUv = vUv;
        if (uPassMode == 1 && radial < 0.94 && radial > 0.002) {
            vec2 dir = vLocalPos.xz / radial;
            sampleUv = vec2(0.5 + dir.x * 0.47, 0.5 + dir.y * 0.47);
        }
        vec4 texSample = useTex > 0.5 ? texture(uDialTex, sampleUv) : vec4(uSurface, 0.42);
        albedo = texSample.rgb;
        float texLuma = dot(albedo, vec3(0.299, 0.587, 0.114));
        vec3 jewelColor = clamp(mix(vec3(texLuma), albedo, 1.26), 0.0, 1.0);

        if (uPassMode == 1) {
            // Single-layer crystal interior: far straight vertical wall & flat bottom plate seen through the top face
            float ndotvIn = max(dot(N, V), 0.0);
            float tirRim = pow(1.0 - ndotvIn, 1.8);
            if (isDialSide) {
                float vNormIn = clamp((unscaledY + 0.220) / 0.220, 0.0, 1.0);
                float botEdge = exp(-pow(vNormIn / 0.055, 2.0));
                vec3 innerWallCol = mix(jewelColor * 0.88, mix(jewelColor, vec3(1.0), 0.55), tirRim * 0.34 + botEdge * 0.42);
                outAlpha = mix(0.24, 0.46, clamp(tirRim * 0.65 + botEdge * 0.40, 0.0, 1.0));
                fragColor = vec4(clamp(innerWallCol, 0.0, 1.0) * outAlpha, outAlpha);
                return;
            } else {
                // Crystal-clear bottom plate with one sharp 90° outer rim edge
                float bottomEdge = exp(-pow((radial - 0.996) / 0.014, 2.0));
                vec3 baseTint = mix(albedo, mix(jewelColor, vec3(1.0), 0.50), bottomEdge * 0.55);
                outAlpha = mix(0.08, 0.34, bottomEdge) * (uIsDark > 0.5 ? 1.15 : 1.0);
                fragColor = vec4(clamp(baseTint, 0.0, 1.0) * outAlpha, outAlpha);
                return;
            }
        }

        // Front-surface pass (uPassMode == 0)
        if (isDialSide || isDialBottom) {
            // Single-layer crisp straight vertical crystal wall from y=0.0 down to y=-0.220
            float vNorm = clamp((unscaledY + 0.220) / 0.220, 0.0, 1.0);
            float topEdge = exp(-pow((1.0 - vNorm) / 0.055, 2.0));
            float botEdge = exp(-pow(vNorm / 0.065, 2.0));
            albedo = jewelColor * mix(0.80, 1.00, smoothstep(0.0, 0.92, vNorm));
            albedo = mix(albedo, mix(jewelColor, vec3(1.0), 0.68), botEdge * (uIsDark > 0.5 ? 0.44 : 0.58));
            albedo = mix(albedo, vec3(1.0), topEdge * (uIsDark > 0.5 ? 0.42 : 0.62));
            outAlpha = mix(0.50, 0.64, 1.0 - vNorm * 0.22) + (topEdge + botEdge) * 0.14;
            roughness = 0.06;
            isDialSide = true;
        } else {
            // Razor-flat single-layer crystal top face reaching all the way to the 90° edge r=1.000
            textMask = smoothstep(0.50, 0.84, texSample.a);
            vec3 clearGlassAlbedo = clamp(mix(vec3(texLuma), albedo, 1.14), 0.0, 1.0);
            albedo = mix(clearGlassAlbedo, albedo, textMask);
            float baseGlassAlpha = mix(0.48, 0.34, depth);
            outAlpha = mix(baseGlassAlpha, 0.96, textMask);
            roughness = mix(0.08, 0.36, textMask);

            if (depth > 0.05) {
                // 1. Razor-sharp 90° top outer crystal rim glint right at r = 0.996
                float outerEdge = exp(-pow((radial - 0.996) / 0.008, 2.0));
                grooveHighlight = max(grooveHighlight, outerEdge * (uIsDark > 0.5 ? 0.56 : 0.78) * depth);

                // 2. Crisp hairline seating ring right where the straight-walled center crystal hub meets the dial
                float collarDist = radial - 0.188;
                if (abs(collarDist) < 0.011 && radial > 0.01) {
                    float rimSharp = exp(-pow(collarDist / 0.0045, 2.0));
                    grooveHighlight = max(grooveHighlight, rimSharp * 0.42 * depth);
                }

                // 3. Sharp diamond-cut V-grooves along each sector divider seam
                if (uPegCount > 0 && radial > 0.188 && radial < 0.994) {
                    float ang = atan(vLocalPos.x, -vLocalPos.z);
                    if (ang < 0.0) ang += 6.28318530718;
                    float bestSigned = 10.0;
                    int pCount = clamp(uPegCount, 0, 32);
                    for (int i = 0; i < pCount; ++i) {
                        float diff = ang - uPegAngles[i];
                        diff = mod(diff + 3.14159265359, 6.28318530718) - 3.14159265359;
                        if (abs(diff) < abs(bestSigned)) {
                            bestSigned = diff;
                        }
                    }
                    float seamLinear = bestSigned * radial;
                    float gw = 0.011;
                    if (abs(seamLinear) < gw) {
                        vec3 worldTan = normalize(vec3(-vWorldPos.z, 0.0, vWorldPos.x));
                        float vMask = 1.0 - smoothstep(gw * 0.72, gw, abs(seamLinear));
                        float sideSign = smoothstep(-0.0016, 0.0016, seamLinear) * 2.0 - 1.0;
                        N = normalize(N - worldTan * (sideSign * vMask * 0.56 * depth * (1.0 - textMask)));
                        float edgeCrisp = exp(-pow((abs(seamLinear) - gw * 0.78) / 0.0020, 2.0));
                        grooveHighlight = max(grooveHighlight, edgeCrisp * 0.46 * depth * (1.0 - textMask));
                    }
                }

                // 4. Micro-shadow cast onto the glass dial right beneath the hovering 12 o'clock pointer tip
                vec2 pPivot = vec2(0.0, -0.99);
                vec2 pTip = vec2(sin(uPointerDeflect) * 0.228, -0.99 + cos(uPointerDeflect) * 0.228);
                vec2 lightShift = vec2(0.020 - uTilt.x * 0.015, -0.018 - uTilt.y * 0.015) * depth;
                float segT = 0.0;
                float pDist = distToSegment(vWorldPos.xz - lightShift, pPivot, pTip, segT);
                float bladeHalfW = mix(0.056, 0.012, segT);
                float pMask = (1.0 - smoothstep(bladeHalfW * 0.35, bladeHalfW + 0.036, pDist)) * smoothstep(0.05, 0.22, segT);
                pointerShadow = pMask * (uIsDark > 0.5 ? 0.30 : 0.17) * depth * (1.0 - textMask * 0.65);

                // Ultra-fine optical satin micro-grain
                float grain = (hash12(floor(vUv * 420.0)) - 0.5) * 0.008 * depth;
                albedo = clamp(albedo + grain, 0.0, 1.0);
            }
        }
    } else if (uPartId == 2) {
        // Clean single-layer straight-walled octagonal crystal rim studs
        albedo = pegBase;
        outAlpha = mix(0.78, 0.90, depth);
        roughness = 0.07;
        metallic = 0.38;
    } else if (uPartId == 3) {
        // Single-layer crisp straight-walled crystal center puck (pure flat top lens + straight 90° vertical wall)
        float hr = length(vLocalPos.xz);
        bool isHubWall = (unscaledY < 0.052 && depth > 0.04);
        float topRimEdge = exp(-pow((hr - 0.182) / 0.006, 2.0));
        float innerRing = exp(-pow((hr - 0.132) / 0.006, 2.0)) * (0.28 + 0.45 * uSpinEnergy + 0.45 * uSettleGlow);
        albedo = mix(hubBase, uPrimary, clamp(innerRing * 0.68, 0.0, 0.78));
        if (isHubWall) {
            float wallV = clamp((unscaledY + 0.004) / 0.058, 0.0, 1.0);
            float rimGlint = exp(-pow((1.0 - wallV) / 0.14, 2.0));
            albedo = mix(albedo * 0.90, vec3(1.0), rimGlint * (uIsDark > 0.5 ? 0.45 : 0.70));
            outAlpha = mix(0.62, 0.84, rimGlint);
            roughness = 0.06;
        } else {
            albedo = mix(albedo, vec3(1.0), topRimEdge * (uIsDark > 0.5 ? 0.52 : 0.80));
            outAlpha = mix(0.40, 0.76, topRimEdge);
            roughness = 0.08;
        }

        if (N.y > 0.65) {
            vec2 tp = vLocalPos.xz;
            float tri = max(abs(tp.y) - (0.046 - tp.x) * 0.62, -tp.x - 0.032);
            float triMask = (1.0 - smoothstep(-0.0025, 0.003, tri)) * (1.0 - smoothstep(0.02, 0.16, uSpinEnergy));
            albedo = mix(albedo, uPrimary, triMask * 0.94);
            outAlpha = mix(outAlpha, 0.96, triMask);
            roughness = mix(roughness, 0.20, triMask);
        }
    } else if (uPartId == 4) {
        // Razor-faceted 3D crystal/enamel pointer blade + clean straight-walled jewel pivot cap
        float pivotDist = length(vLocalPos.xz);
        float isPivot = 1.0 - smoothstep(0.036, 0.048, pivotDist);
        float pivotEdge = exp(-pow((pivotDist - 0.044) / 0.005, 2.0));
        float centerJewel = 1.0 - smoothstep(0.015, 0.022, pivotDist);
        vec3 bladeColor = mix(uPrimary * 0.92, mix(uPrimary, vec3(1.0), 0.26), smoothstep(0.03, 0.102, unscaledY));
        albedo = mix(bladeColor, mix(vec3(1.0), hubBase, 0.20), isPivot * 0.78);
        albedo = mix(albedo, mix(uPrimary, vec3(1.0), 0.62), centerJewel * 0.70);
        albedo = mix(albedo, vec3(1.0), pivotEdge * 0.55);
        outAlpha = mix(0.82, 0.94, isPivot);
        roughness = 0.08;
        metallic = 0.26;
    }

    // Winner sector luminous highlight (works cleanly in 2D, 2.5D, and 3D)
    float winnerGlow = 0.0;
    if (uPartId == 1 && !isDialSide && !isDialBottom && uWinnerRange.z > 0.01) {
        float radial = length(vLocalPos.xz);
        if (radial > 0.185 && radial < 0.995) {
            float ang = atan(vLocalPos.x, -vLocalPos.z);
            if (ang < 0.0) ang += 6.28318530718;
            float rel = mod(ang - uWinnerRange.x + 6.28318530718, 6.28318530718);
            if (rel <= uWinnerRange.y) {
                float edgeSoft = smoothstep(0.0, 0.022, rel) * smoothstep(0.0, 0.022, uWinnerRange.y - rel);
                winnerGlow = uWinnerRange.z * edgeSoft * (0.14 + 0.14 * uSettleGlow);
            }
        }
    }

    // Dual-softbox studio glass lighting + clearcoat specular + Fresnel rim brilliance
    float ndotv = max(dot(N, V), 0.0);
    vec3 keyDir = normalize(vec3(-0.34 + uTilt.x * 0.48, 1.18, 0.46 + uTilt.y * 0.48));
    vec3 rimDir = normalize(vec3(0.62 - uTilt.x * 0.25, 0.72, -0.58 - uTilt.y * 0.25));
    vec3 Hkey = normalize(keyDir + V);
    vec3 Hrim = normalize(rimDir + V);

    float keyDiff = max(dot(N, keyDir), 0.0);
    float rimDiff = max(dot(N, rimDir), 0.0);

    // Broad satin glass sheen + razor-sharp diamond clearcoat reflection
    float broadShininess = mix(48.0, 14.0, roughness);
    float clearcoatShininess = mix(220.0, 56.0, roughness);
    float specBroad = pow(max(dot(N, Hkey), 0.0), broadShininess) * mix(0.45, 0.08, roughness);
    float specClear = pow(max(dot(N, Hkey), 0.0), clearcoatShininess) * mix(1.15, 0.20, roughness);
    float specRim = pow(max(dot(N, Hrim), 0.0), 82.0) * mix(0.55, 0.10, roughness);
    float fresnel = pow(1.0 - ndotv, 2.6);

    // Dual-band studio skylight glass reflection sweeping gently across the dial (kept off text strokes)
    float glassSheen = 0.0;
    if (uPartId == 1 && !isDialSide && !isDialBottom) {
        float diag = dot(vWorldPos.xz, normalize(vec2(-0.55 + uTilt.x * 0.35, 0.83 + uTilt.y * 0.35)));
        float broadBand = exp(-pow((diag - 0.22) / 0.42, 2.0)) * (uIsDark > 0.5 ? 0.14 : 0.20);
        float crispGlint = exp(-pow((diag + 0.36) / 0.085, 2.0)) * (uIsDark > 0.5 ? 0.13 : 0.20);
        glassSheen = (broadBand + crispGlint) * (1.0 - textMask * 0.88);
    }

    // Crisp faceted shading contrast: pure bright top dial, sharp light/dark plane separation on vertical wall & hardware
    float diffFloor = (uPartId == 1 && !isDialSide)
        ? 0.88
        : (uPartId == 4 || uPartId == 2 ? 0.52 : 0.60);
    float lightFactor = mix(diffFloor, 1.06, keyDiff * 0.76 + rimDiff * 0.24);

    float specScale = (uPartId == 1)
        ? (isDialSide ? 0.82 : mix(0.55, 0.08, textMask))
        : (uPartId == 3 ? 0.92 : 1.05);
    float fresnelScale = (uPartId == 1)
        ? (isDialSide ? 0.50 : mix(0.24, 0.04, textMask))
        : (uPartId == 3 ? 0.58 : 0.42);

    vec3 specColor = mix(vec3(1.0), albedo, metallic * 0.65);
    vec3 rimTint = mix(vec3(1.0), mix(uPrimary, albedo, 0.5), 0.28);

    float totalSpec = (specBroad * 0.55 + specClear * 0.85 + specRim * 0.45) * specScale;
    float totalFresnel = fresnel * fresnelScale;

    vec3 lit3D = albedo * lightFactor * (1.0 - pointerShadow)
        + specColor * (totalSpec + glassSheen + grooveHighlight * 0.55)
        + rimTint * totalFresnel;

    // Blend smoothly between pure translucent 2D (depth=0) and sculpted crystal 2.5D/3D (depth=0.55..1.0)
    vec3 color = mix(albedo, lit3D, depth);

    // Physical Fresnel & specular opacity lift so crisp white glass highlights stay radiant on any wallpaper
    float reflectionLift = clamp((totalSpec * 0.68 + totalFresnel * 0.58 + glassSheen * 0.45 + grooveHighlight * 0.28) * depth, 0.0, 0.42);
    outAlpha = clamp(outAlpha + reflectionLift * (1.0 - outAlpha), 0.0, 0.98);

    if (winnerGlow > 0.001) {
        color = mix(color, mix(color + vec3(0.24), vec3(1.0), 0.28), clamp(winnerGlow * 1.5, 0.0, 0.34));
        outAlpha = mix(outAlpha, 0.88, clamp(winnerGlow * 1.5, 0.0, 0.45));
    }

    // Output premultiplied alpha so GlRenderer composites translucent crystal glass cleanly over any App background
    vec3 clamped = clamp(color, 0.0, 1.0);
    fragColor = vec4(clamped * outAlpha, outAlpha);
}
)";

GLuint compileShader(GLenum type, const char* src) {
    GLuint s = glCreateShader(type);
    glShaderSource(s, 1, &src, nullptr);
    glCompileShader(s);
    GLint ok = GL_FALSE;
    glGetShaderiv(s, GL_COMPILE_STATUS, &ok);
    if (ok != GL_TRUE) {
        char log[512];
        glGetShaderInfoLog(s, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, "GlDecisionWheel", "Shader compile error: %s", log);
        glDeleteShader(s);
        return 0;
    }
    return s;
}

GLuint linkProgram(const char* vsSrc, const char* fsSrc) {
    GLuint vs = compileShader(GL_VERTEX_SHADER, vsSrc);
    GLuint fs = compileShader(GL_FRAGMENT_SHADER, fsSrc);
    if (!vs || !fs) {
        if (vs) glDeleteShader(vs);
        if (fs) glDeleteShader(fs);
        return 0;
    }
    GLuint prog = glCreateProgram();
    glAttachShader(prog, vs);
    glAttachShader(prog, fs);
    glLinkProgram(prog);
    glDeleteShader(vs);
    glDeleteShader(fs);
    GLint ok = GL_FALSE;
    glGetProgramiv(prog, GL_LINK_STATUS, &ok);
    if (ok != GL_TRUE) {
        char log[512];
        glGetProgramInfoLog(prog, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, "GlDecisionWheel", "Program link error: %s", log);
        glDeleteProgram(prog);
        return 0;
    }
    return prog;
}

Mat4 makeRotY(float rad) {
    const float c = std::cos(rad);
    const float s = std::sin(rad);
    Mat4 out{};
    out.m[0] = c;   out.m[8] = s;
    out.m[2] = -s;  out.m[10] = c;
    return out;
}

Mat4 makeTranslate(float x, float y, float z) {
    Mat4 out{};
    out.m[12] = x;
    out.m[13] = y;
    out.m[14] = z;
    return out;
}

void uploadMesh(
    const std::vector<WheelVertex>& verts,
    const std::vector<std::uint32_t>& indices,
    GLuint& vao,
    GLuint& vbo,
    GLuint& ibo,
    GLsizei& indexCount
) {
    glGenVertexArrays(1, &vao);
    glGenBuffers(1, &vbo);
    glGenBuffers(1, &ibo);
    glBindVertexArray(vao);
    glBindBuffer(GL_ARRAY_BUFFER, vbo);
    glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(verts.size() * sizeof(WheelVertex)), verts.data(), GL_STATIC_DRAW);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo);
    glBufferData(GL_ELEMENT_ARRAY_BUFFER, static_cast<GLsizeiptr>(indices.size() * sizeof(std::uint32_t)), indices.data(), GL_STATIC_DRAW);

    const GLsizei stride = static_cast<GLsizei>(sizeof(WheelVertex));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(WheelVertex, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(WheelVertex, nx)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 2, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(WheelVertex, u)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(WheelVertex, roughness)));

    glBindVertexArray(0);
    indexCount = static_cast<GLsizei>(indices.size());
}

// Hard-crease faceted lathe revolution (split normals between consecutive profile bands):
// Each segment (p -> p+1) gets its own exact outward face normal so chamfers & bevel edges stay razor-sharp.
// When flatSides == true, circumferential quads also get flat per-facet normals (for diamond-cut polygonal studs).
void buildFacetedLatheRing(
    const std::vector<std::pair<float, float>>& profile,
    int segments,
    bool flatSides,
    float roughness,
    float metallic,
    float useTex,
    std::vector<WheelVertex>& verts,
    std::vector<std::uint32_t>& indices
) {
    const int ringCount = static_cast<int>(profile.size());
    for (int p = 0; p < ringCount - 1; ++p) {
        const float r0 = profile[static_cast<std::size_t>(p)].first;
        const float y0 = profile[static_cast<std::size_t>(p)].second;
        const float r1 = profile[static_cast<std::size_t>(p + 1)].first;
        const float y1 = profile[static_cast<std::size_t>(p + 1)].second;
        const float dr = r1 - r0;
        const float dy = y1 - y0;
        float nr = -dy;
        float ny = dr;
        const float len = std::sqrt(nr * nr + ny * ny);
        if (len > 1e-5F) {
            nr /= len;
            ny /= len;
        } else {
            nr = 0.0F;
            ny = 1.0F;
        }

        const auto makeUv = [](float r, float sa, float ca) -> std::pair<float, float> {
            const float uvR = std::min(r, 0.982F);
            return {0.5F + (uvR * sa) * 0.5F, 0.5F + (-uvR * ca) * 0.5F};
        };

        if (flatSides) {
            for (int s = 0; s < segments; ++s) {
                const float a0 = (static_cast<float>(s) / static_cast<float>(segments)) * 2.0F * kPi;
                const float a1 = (static_cast<float>(s + 1) / static_cast<float>(segments)) * 2.0F * kPi;
                const float aMid = 0.5F * (a0 + a1);
                const float nx = nr * std::sin(aMid);
                const float nz = -nr * std::cos(aMid);

                const float sa0 = std::sin(a0), ca0 = std::cos(a0);
                const float sa1 = std::sin(a1), ca1 = std::cos(a1);
                const auto [u00, v00] = makeUv(r0, sa0, ca0);
                const auto [u01, v01] = makeUv(r0, sa1, ca1);
                const auto [u10, v10] = makeUv(r1, sa0, ca0);
                const auto [u11, v11] = makeUv(r1, sa1, ca1);

                const std::uint32_t base = static_cast<std::uint32_t>(verts.size());
                verts.push_back({r0 * sa0, y0, -r0 * ca0, nx, ny, nz, u00, v00, roughness, metallic, useTex});
                verts.push_back({r0 * sa1, y0, -r0 * ca1, nx, ny, nz, u01, v01, roughness, metallic, useTex});
                verts.push_back({r1 * sa0, y1, -r1 * ca0, nx, ny, nz, u10, v10, roughness, metallic, useTex});
                verts.push_back({r1 * sa1, y1, -r1 * ca1, nx, ny, nz, u11, v11, roughness, metallic, useTex});

                indices.push_back(base + 0);
                indices.push_back(base + 1);
                indices.push_back(base + 2);
                indices.push_back(base + 1);
                indices.push_back(base + 3);
                indices.push_back(base + 2);
            }
        } else {
            const std::uint32_t base = static_cast<std::uint32_t>(verts.size());
            const int stride = segments + 1;
            for (int row = 0; row < 2; ++row) {
                const float r = (row == 0) ? r0 : r1;
                const float y = (row == 0) ? y0 : y1;
                for (int s = 0; s <= segments; ++s) {
                    const float a = (static_cast<float>(s) / static_cast<float>(segments)) * 2.0F * kPi;
                    const float sa = std::sin(a);
                    const float ca = std::cos(a);
                    const auto [u, v] = makeUv(r, sa, ca);
                    verts.push_back({r * sa, y, -r * ca, nr * sa, ny, -nr * ca, u, v, roughness, metallic, useTex});
                }
            }
            for (int s = 0; s < segments; ++s) {
                const std::uint32_t i0 = base + static_cast<std::uint32_t>(s);
                const std::uint32_t i1 = i0 + 1;
                const std::uint32_t i2 = i0 + static_cast<std::uint32_t>(stride);
                const std::uint32_t i3 = i2 + 1;
                indices.push_back(i0);
                indices.push_back(i1);
                indices.push_back(i2);
                indices.push_back(i1);
                indices.push_back(i3);
                indices.push_back(i2);
            }
        }
    }
}

}  // namespace

GlDecisionWheelRenderer::~GlDecisionWheelRenderer() {
    destroy();
}

void GlDecisionWheelRenderer::destroyMesh(MeshBuffer& mesh) {
    if (mesh.ibo) glDeleteBuffers(1, &mesh.ibo);
    if (mesh.vbo) glDeleteBuffers(1, &mesh.vbo);
    if (mesh.vao) glDeleteVertexArrays(1, &mesh.vao);
    mesh = {};
}

void GlDecisionWheelRenderer::destroy() {
    destroyMesh(causticMesh_);
    destroyMesh(dialMesh_);
    destroyMesh(pegMesh_);
    destroyMesh(hubMesh_);
    destroyMesh(pointerMesh_);
    if (dialTexture_) {
        glDeleteTextures(1, &dialTexture_);
        dialTexture_ = 0;
    }
    if (emptyVao_) {
        glDeleteVertexArrays(1, &emptyVao_);
        emptyVao_ = 0;
    }
    if (backdropProgram_) {
        glDeleteProgram(backdropProgram_);
        backdropProgram_ = 0;
    }
    if (causticProgram_) {
        glDeleteProgram(causticProgram_);
        causticProgram_ = 0;
    }
    if (meshProgram_) {
        glDeleteProgram(meshProgram_);
        meshProgram_ = 0;
    }
    initialized_ = false;
    initFailed_ = false;
    hasDialTexture_ = false;
    uploadedTexRevision_ = 0;
}

void GlDecisionWheelRenderer::buildCausticMesh() {
    std::vector<WheelVertex> verts;
    std::vector<std::uint32_t> indices;
    constexpr int kSegs = 64;
    constexpr float kRadius = 1.26F;
    constexpr float kFloorY = -0.275F;

    verts.push_back({0.0F, kFloorY, 0.0F, 0.0F, 1.0F, 0.0F, 0.5F, 0.5F, 0.5F, 0.0F, 1.0F});
    for (int s = 0; s <= kSegs; ++s) {
        const float a = (static_cast<float>(s) / static_cast<float>(kSegs)) * 2.0F * kPi;
        const float sa = std::sin(a);
        const float ca = std::cos(a);
        const float x = kRadius * sa;
        const float z = -kRadius * ca;
        verts.push_back({x, kFloorY, z, 0.0F, 1.0F, 0.0F, 0.5F + sa * 0.5F, 0.5F - ca * 0.5F, 0.5F, 0.0F, 1.0F});
    }
    for (int s = 0; s < kSegs; ++s) {
        indices.push_back(0);
        indices.push_back(static_cast<std::uint32_t>(s + 2));
        indices.push_back(static_cast<std::uint32_t>(s + 1));
    }
    uploadMesh(verts, indices, causticMesh_.vao, causticMesh_.vbo, causticMesh_.ibo, causticMesh_.indexCount);
}

void GlDecisionWheelRenderer::buildDialMesh() {
    std::vector<WheelVertex> verts;
    std::vector<std::uint32_t> indices;
    constexpr int kSegs = 96;
    constexpr float kTopFlatR = 1.000F;

    // 1. Razor-flat single-layer optical top dial face reaching full 90° rim (r: 0 .. 1.000)
    verts.push_back({0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.5F, 0.5F, 0.08F, 0.04F, 1.0F});
    const std::uint32_t rimStart = 1;
    for (int s = 0; s <= kSegs; ++s) {
        const float a = (static_cast<float>(s) / static_cast<float>(kSegs)) * 2.0F * kPi;
        const float sa = std::sin(a);
        const float ca = std::cos(a);
        const float x = kTopFlatR * sa;
        const float z = -kTopFlatR * ca;
        verts.push_back({x, 0.0F, z, 0.0F, 1.0F, 0.0F, 0.5F + x * 0.495F, 0.5F + z * 0.495F, 0.08F, 0.04F, 1.0F});
    }
    for (int s = 0; s < kSegs; ++s) {
        indices.push_back(0);
        indices.push_back(rimStart + static_cast<std::uint32_t>(s + 1));
        indices.push_back(rimStart + static_cast<std::uint32_t>(s));
    }

    // 2. Clean single-layer 90° straight vertical crystal wall + flat bottom plate (ZERO stepped chamfers)
    const std::vector<std::pair<float, float>> crystalShellProfile = {
        {1.000F,  0.000F},
        {1.000F, -0.220F},
        {0.001F, -0.220F},
    };
    buildFacetedLatheRing(crystalShellProfile, kSegs, false, 0.06F, 0.06F, 1.0F, verts, indices);

    uploadMesh(verts, indices, dialMesh_.vao, dialMesh_.vbo, dialMesh_.ibo, dialMesh_.indexCount);
}

void GlDecisionWheelRenderer::buildPegMesh() {
    std::vector<WheelVertex> verts;
    std::vector<std::uint32_t> indices;
    // Crisp single-layer straight-walled 8-sided crystal prism stud
    const std::vector<std::pair<float, float>> profile = {
        {0.001F,  0.068F},
        {0.028F,  0.068F},
        {0.028F, -0.004F},
    };
    buildFacetedLatheRing(profile, 8, true, 0.07F, 0.38F, 0.0F, verts, indices);
    uploadMesh(verts, indices, pegMesh_.vao, pegMesh_.vbo, pegMesh_.ibo, pegMesh_.indexCount);
}

void GlDecisionWheelRenderer::buildHubMesh() {
    std::vector<WheelVertex> verts;
    std::vector<std::uint32_t> indices;
    // Clean single-layer straight-walled crystal center puck (sharp 90° flat top + straight vertical wall)
    const std::vector<std::pair<float, float>> profile = {
        {0.001F,  0.054F},
        {0.184F,  0.054F},
        {0.184F, -0.004F},
    };
    buildFacetedLatheRing(profile, 72, false, 0.07F, 0.12F, 0.0F, verts, indices);
    uploadMesh(verts, indices, hubMesh_.vao, hubMesh_.vbo, hubMesh_.ibo, hubMesh_.indexCount);
}

void GlDecisionWheelRenderer::buildPointerMesh() {
    std::vector<WheelVertex> verts;
    std::vector<std::uint32_t> indices;

    // Clean single-layer straight-walled 12-sided jewel pivot cap
    const std::vector<std::pair<float, float>> bossProfile = {
        {0.001F, 0.098F},
        {0.046F, 0.098F},
        {0.046F, 0.008F},
    };
    buildFacetedLatheRing(bossProfile, 12, true, 0.08F, 0.28F, 0.0F, verts, indices);

    // Razor-sharp dual-bevel crystal/enamel pointer blade pointing along +Z (CCW outward winding)
    const auto addTri = [&](Vec3 a, Vec3 b, Vec3 c) {
        const Vec3 n = (b - a).cross(c - a).normalized();
        const std::uint32_t idx = static_cast<std::uint32_t>(verts.size());
        verts.push_back({a.x, a.y, a.z, n.x, n.y, n.z, 0.0F, 0.0F, 0.08F, 0.26F, 0.0F});
        verts.push_back({b.x, b.y, b.z, n.x, n.y, n.z, 0.0F, 0.0F, 0.08F, 0.26F, 0.0F});
        verts.push_back({c.x, c.y, c.z, n.x, n.y, n.z, 0.0F, 0.0F, 0.08F, 0.26F, 0.0F});
        indices.push_back(idx);
        indices.push_back(idx + 1);
        indices.push_back(idx + 2);
    };

    const Vec3 backTop{0.0F, 0.104F, -0.026F};
    const Vec3 ridgeMid{0.0F, 0.100F, 0.058F};
    const Vec3 tip{0.0F, 0.042F, 0.232F};
    const Vec3 leftWing{-0.064F, 0.054F, 0.024F};
    const Vec3 rightWing{0.064F, 0.054F, 0.024F};
    const Vec3 leftBot{-0.046F, 0.026F, 0.024F};
    const Vec3 rightBot{0.046F, 0.026F, 0.024F};
    const Vec3 tipBot{0.0F, 0.026F, 0.216F};
    const Vec3 backBot{0.0F, 0.026F, -0.020F};

    addTri(backTop, leftWing, ridgeMid);
    addTri(backTop, ridgeMid, rightWing);
    addTri(ridgeMid, leftWing, tip);
    addTri(ridgeMid, tip, rightWing);
    addTri(leftWing, leftBot, tipBot);
    addTri(leftWing, tipBot, tip);
    addTri(rightWing, tip, tipBot);
    addTri(rightWing, tipBot, rightBot);
    addTri(leftBot, backBot, tipBot);
    addTri(rightBot, tipBot, backBot);

    uploadMesh(verts, indices, pointerMesh_.vao, pointerMesh_.vbo, pointerMesh_.ibo, pointerMesh_.indexCount);
}

bool GlDecisionWheelRenderer::ensureResources() {
    if (initialized_) return true;
    if (initFailed_) return false;

    backdropProgram_ = linkProgram(kBackdropVert, kBackdropFrag);
    causticProgram_ = linkProgram(kCausticVert, kCausticFrag);
    meshProgram_ = linkProgram(kMeshVert, kMeshFrag);
    if (!backdropProgram_ || !causticProgram_ || !meshProgram_) {
        initFailed_ = true;
        return false;
    }

    glGenVertexArrays(1, &emptyVao_);

    bdResolutionLoc_ = glGetUniformLocation(backdropProgram_, "uResolution");
    bdCenterLoc_ = glGetUniformLocation(backdropProgram_, "uHeroCenter");
    bdScaleLoc_ = glGetUniformLocation(backdropProgram_, "uHeroScale");
    bdSettleLoc_ = glGetUniformLocation(backdropProgram_, "uSettleGlow");
    bdPrimaryLoc_ = glGetUniformLocation(backdropProgram_, "uPrimary");
    bdTertiaryLoc_ = glGetUniformLocation(backdropProgram_, "uTertiary");
    bdRipplesLoc_ = glGetUniformLocation(backdropProgram_, "uRipples");
    bdParticleCountLoc_ = glGetUniformLocation(backdropProgram_, "uParticleCount");
    bdParticlesALoc_ = glGetUniformLocation(backdropProgram_, "uParticlesA");
    bdParticlesBLoc_ = glGetUniformLocation(backdropProgram_, "uParticlesB");

    cViewProjLoc_ = glGetUniformLocation(causticProgram_, "uViewProj");
    cModelLoc_ = glGetUniformLocation(causticProgram_, "uModel");
    cPrimaryLoc_ = glGetUniformLocation(causticProgram_, "uPrimary");
    cTiltLoc_ = glGetUniformLocation(causticProgram_, "uTilt");
    cIsDarkLoc_ = glGetUniformLocation(causticProgram_, "uIsDark");
    cHasTexLoc_ = glGetUniformLocation(causticProgram_, "uHasTex");
    cDialTexLoc_ = glGetUniformLocation(causticProgram_, "uDialTex");
    cDepthFactorLoc_ = glGetUniformLocation(causticProgram_, "uDepthFactor");

    mViewProjLoc_ = glGetUniformLocation(meshProgram_, "uViewProj");
    mModelLoc_ = glGetUniformLocation(meshProgram_, "uModel");
    mCameraPosLoc_ = glGetUniformLocation(meshProgram_, "uCameraPos");
    mPrimaryLoc_ = glGetUniformLocation(meshProgram_, "uPrimary");
    mSurfaceLoc_ = glGetUniformLocation(meshProgram_, "uSurface");
    mOnSurfaceLoc_ = glGetUniformLocation(meshProgram_, "uOnSurface");
    mTiltLoc_ = glGetUniformLocation(meshProgram_, "uTilt");
    mIsDarkLoc_ = glGetUniformLocation(meshProgram_, "uIsDark");
    mHasTexLoc_ = glGetUniformLocation(meshProgram_, "uHasTex");
    mDialTexLoc_ = glGetUniformLocation(meshProgram_, "uDialTex");
    mWinnerRangeLoc_ = glGetUniformLocation(meshProgram_, "uWinnerRange");
    mSettleGlowLoc_ = glGetUniformLocation(meshProgram_, "uSettleGlow");
    mSpinEnergyLoc_ = glGetUniformLocation(meshProgram_, "uSpinEnergy");
    mDepthFactorLoc_ = glGetUniformLocation(meshProgram_, "uDepthFactor");
    mPartIdLoc_ = glGetUniformLocation(meshProgram_, "uPartId");
    mPassModeLoc_ = glGetUniformLocation(meshProgram_, "uPassMode");
    mPegCountLoc_ = glGetUniformLocation(meshProgram_, "uPegCount");
    mPegAnglesLoc_ = glGetUniformLocation(meshProgram_, "uPegAngles");
    mPointerDeflectLoc_ = glGetUniformLocation(meshProgram_, "uPointerDeflect");

    buildCausticMesh();
    buildDialMesh();
    buildPegMesh();
    buildHubMesh();
    buildPointerMesh();

    initialized_ = true;
    return true;
}

void GlDecisionWheelRenderer::uploadDialTexture(const DecisionWheel3DScene& scene) {
    if (scene.dialTexRevision == 0 || scene.dialTexRevision == uploadedTexRevision_) return;
    if (scene.dialTexWidth == 0 || scene.dialTexHeight == 0) return;
    const std::size_t expected = static_cast<std::size_t>(scene.dialTexWidth) * scene.dialTexHeight * 4U;
    if (scene.dialTexRgba.size() < expected) return;

    if (!dialTexture_) {
        glGenTextures(1, &dialTexture_);
    }
    glBindTexture(GL_TEXTURE_2D, dialTexture_);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    glTexImage2D(
        GL_TEXTURE_2D,
        0,
        GL_RGBA8,
        static_cast<GLsizei>(scene.dialTexWidth),
        static_cast<GLsizei>(scene.dialTexHeight),
        0,
        GL_RGBA,
        GL_UNSIGNED_BYTE,
        scene.dialTexRgba.data()
    );
    glGenerateMipmap(GL_TEXTURE_2D);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);

    GLfloat maxAniso = 1.0F;
    glGetFloatv(kGlMaxTextureMaxAnisotropyExt, &maxAniso);
    if (maxAniso > 1.0F) {
        glTexParameterf(GL_TEXTURE_2D, kGlTextureMaxAnisotropyExt, std::min(maxAniso, 8.0F));
    }
    glBindTexture(GL_TEXTURE_2D, 0);

    uploadedTexRevision_ = scene.dialTexRevision;
    hasDialTexture_ = true;
}

void GlDecisionWheelRenderer::draw(
    const DecisionWheel3DScene& scene,
    GLuint sceneFramebuffer,
    int width,
    int height
) {
    if (width <= 0 || height <= 0) return;
    if (!ensureResources()) return;
    uploadDialTexture(scene);

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);

    // ─── Pass 1: Clean transparent ripples & settle sparks ───────────────────
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    glEnable(GL_BLEND);
    glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    glUseProgram(backdropProgram_);
    glUniform2f(bdResolutionLoc_, static_cast<float>(width), static_cast<float>(height));
    glUniform2f(bdCenterLoc_, scene.heroCenterX, scene.heroCenterY);
    glUniform1f(bdScaleLoc_, scene.heroScale);
    glUniform1f(bdSettleLoc_, scene.settleGlow);
    glUniform3f(bdPrimaryLoc_, scene.primaryColor[0], scene.primaryColor[1], scene.primaryColor[2]);
    glUniform3f(bdTertiaryLoc_, scene.tertiaryColor[0], scene.tertiaryColor[1], scene.tertiaryColor[2]);

    std::array<float, DecisionWheel3DScene::kMaxRipples * 4> rippleData{};
    for (std::size_t i = 0; i < DecisionWheel3DScene::kMaxRipples; ++i) {
        rippleData[i * 4 + 0] = scene.ripples[i][0];
        rippleData[i * 4 + 1] = scene.ripples[i][1];
        rippleData[i * 4 + 2] = scene.ripples[i][2];
        rippleData[i * 4 + 3] = scene.ripples[i][3];
    }
    glUniform4fv(bdRipplesLoc_, static_cast<GLsizei>(DecisionWheel3DScene::kMaxRipples), rippleData.data());

    const std::uint32_t pCount = std::min<std::uint32_t>(scene.particleCount, DecisionWheel3DScene::kMaxParticles);
    glUniform1i(bdParticleCountLoc_, static_cast<GLint>(pCount));
    if (pCount > 0) {
        std::array<float, DecisionWheel3DScene::kMaxParticles * 4> pa{};
        std::array<float, DecisionWheel3DScene::kMaxParticles * 4> pb{};
        for (std::uint32_t i = 0; i < pCount; ++i) {
            const auto& p = scene.particles[i];
            pa[i * 4 + 0] = p.x;
            pa[i * 4 + 1] = p.y;
            pa[i * 4 + 2] = p.size;
            pa[i * 4 + 3] = p.alpha;
            pb[i * 4 + 0] = p.rotation;
            pb[i * 4 + 1] = p.tintMix;
        }
        glUniform4fv(bdParticlesALoc_, static_cast<GLsizei>(DecisionWheel3DScene::kMaxParticles), pa.data());
        glUniform4fv(bdParticlesBLoc_, static_cast<GLsizei>(DecisionWheel3DScene::kMaxParticles), pb.data());
    }

    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    // ─── Camera & Projection ─────────────────────────────────────────────────
    const float aspect = static_cast<float>(width) / static_cast<float>(height);
    const float fovYRad = 32.0F * kPi / 180.0F;
    const float tanHalfFov = std::tan(fovYRad * 0.5F);
    const float minAxis = std::min(1.0F, aspect);
    const float fitFraction = std::clamp(0.955F * scene.heroScale, 0.50F, 0.985F);
    const float camDist = (1.015F / fitFraction) / (tanHalfFov * minAxis);

    const float pitch = std::clamp(scene.pitchRad, 0.0F, 1.08F);
    const float yaw = std::clamp(scene.yawRad, -0.95F, 0.95F);
    const float sinP = std::sin(pitch);
    const float cosP = std::cos(pitch);
    const float sinY = std::sin(yaw);
    const float cosY = std::cos(yaw);
    const Vec3 camPos{
        sinY * camDist * sinP,
        cosP * camDist,
        cosY * camDist * sinP,
    };
    const Vec3 camUp{-sinY * cosP, sinP, -cosY * cosP};
    Mat4 view = Mat4::lookAt(camPos, {0.0F, 0.0F, 0.0F}, camUp);
    Mat4 proj = Mat4::perspective(fovYRad, aspect, 0.25F, camDist + 12.0F);
    proj.m[8] = -(scene.heroCenterX * 2.0F - 1.0F);
    proj.m[9] = -(scene.heroCenterY * 2.0F - 1.0F);
    const Mat4 viewProj = proj * view;

    const float depthFactor = std::clamp(scene.depthFactor, 0.0F, 1.0F);
    const Mat4 dialModel = makeRotY(-scene.wheelAngleRad);

    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, hasDialTexture_ ? dialTexture_ : 0);

    // ─── Pass 2: Soft World-Space Stained-Glass Caustic & Floating Cushion ───
    if (depthFactor > 0.04F && causticMesh_.vao && causticMesh_.indexCount > 0) {
        glUseProgram(causticProgram_);
        glUniformMatrix4fv(cViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniformMatrix4fv(cModelLoc_, 1, GL_FALSE, dialModel.m.data());
        glUniform3f(cPrimaryLoc_, scene.primaryColor[0], scene.primaryColor[1], scene.primaryColor[2]);
        glUniform2f(cTiltLoc_, scene.tiltX, scene.tiltY);
        glUniform1f(cIsDarkLoc_, scene.isDarkTheme);
        glUniform1f(cHasTexLoc_, hasDialTexture_ ? 1.0F : 0.0F);
        glUniform1i(cDialTexLoc_, 0);
        glUniform1f(cDepthFactorLoc_, depthFactor);
        glBindVertexArray(causticMesh_.vao);
        glDrawElements(GL_TRIANGLES, causticMesh_.indexCount, GL_UNSIGNED_INT, nullptr);
    }

    // ─── Pass 3 & 4: Sculpted Translucent Crystal Wheel Assembly ─────────────
    glEnable(GL_DEPTH_TEST);
    glClear(GL_DEPTH_BUFFER_BIT);
    glEnable(GL_BLEND);
    glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    glEnable(GL_CULL_FACE);

    glUseProgram(meshProgram_);
    glUniformMatrix4fv(mViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
    glUniform3f(mCameraPosLoc_, camPos.x, camPos.y, camPos.z);
    glUniform3f(mPrimaryLoc_, scene.primaryColor[0], scene.primaryColor[1], scene.primaryColor[2]);
    glUniform3f(mSurfaceLoc_, scene.surfaceColor[0], scene.surfaceColor[1], scene.surfaceColor[2]);
    glUniform3f(mOnSurfaceLoc_, scene.onSurfaceColor[0], scene.onSurfaceColor[1], scene.onSurfaceColor[2]);
    glUniform2f(mTiltLoc_, scene.tiltX, scene.tiltY);
    glUniform1f(mIsDarkLoc_, scene.isDarkTheme);
    glUniform1f(mHasTexLoc_, hasDialTexture_ ? 1.0F : 0.0F);
    glUniform3f(mWinnerRangeLoc_, scene.winnerStartRad, scene.winnerSweepRad, scene.hasWinnerHighlight);
    glUniform1f(mSettleGlowLoc_, scene.settleGlow);
    glUniform1f(mSpinEnergyLoc_, scene.spinEnergy);
    glUniform1f(mDepthFactorLoc_, depthFactor);
    glUniform1i(mDialTexLoc_, 0);
    glUniform1f(mPointerDeflectLoc_, scene.pointerDeflectRad);

    const std::uint32_t pegs = std::min<std::uint32_t>(scene.pegCount, DecisionWheel3DScene::kMaxPegs);
    glUniform1i(mPegCountLoc_, static_cast<GLint>(pegs));
    if (pegs > 0) {
        glUniform1fv(mPegAnglesLoc_, static_cast<GLsizei>(pegs), scene.pegAnglesRad.data());
    }

    const auto drawPart = [&](const MeshBuffer& mesh, const Mat4& model, int partId, int passMode) {
        if (!mesh.vao || mesh.indexCount <= 0) return;
        glUniformMatrix4fv(mModelLoc_, 1, GL_FALSE, model.m.data());
        glUniform1i(mPartIdLoc_, partId);
        glUniform1i(mPassModeLoc_, passMode);
        glBindVertexArray(mesh.vao);
        glDrawElements(GL_TRIANGLES, mesh.indexCount, GL_UNSIGNED_INT, nullptr);
    };

    // Pass 3: Crystal dial interior back-faces & bottom plate (visible through translucent top face)
    if (depthFactor > 0.04F) {
        glDepthMask(GL_FALSE);
        glCullFace(GL_FRONT);
        drawPart(dialMesh_, dialModel, 1, 1);
    }

    // Pass 4: Crystal dial front-faces (curved chamfer bevel, thick glass side wall, optical top face)
    glDepthMask(GL_TRUE);
    glCullFace(GL_BACK);
    drawPart(dialMesh_, dialModel, 1, 0);

    // Pass 5: Sculpted 3D hardware on top of dial (blended smoothly over translucent crystal)
    constexpr float kPegOrbit = 0.946F;
    for (std::uint32_t i = 0; i < pegs; ++i) {
        const float worldPegAngle = scene.pegAnglesRad[i] + scene.wheelAngleRad;
        const float px = kPegOrbit * std::sin(worldPegAngle);
        const float pz = -kPegOrbit * std::cos(worldPegAngle);
        drawPart(pegMesh_, makeTranslate(px, 0.0F, pz), 2, 0);
    }

    const float hubDrop = -0.020F * std::clamp(scene.hubPressDepth, 0.0F, 1.0F);
    drawPart(hubMesh_, makeTranslate(0.0F, hubDrop, 0.0F), 3, 0);

    const Mat4 pointerModel = makeTranslate(0.0F, 0.014F, -0.99F) * makeRotY(scene.pointerDeflectRad);
    drawPart(pointerMesh_, pointerModel, 4, 0);

    glBindVertexArray(0);
    glBindTexture(GL_TEXTURE_2D, 0);
    glDisable(GL_CULL_FACE);
    glDisable(GL_DEPTH_TEST);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

}  // namespace onebox::android
