#include "GlRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstring>

namespace onebox::android {
namespace {

constexpr const char* kSdfVertex = R"(#version 300 es
precision highp float;
layout(location=0) in vec2 aCorner;
layout(location=1) in vec2 iPosition;
layout(location=2) in vec2 iSize;
layout(location=3) in vec4 iMeta;
layout(location=4) in vec4 iColor;
layout(location=5) in vec4 iAccentColor;
uniform vec2 uWorldSize;
uniform vec2 uCamera;
uniform vec2 uShapeClipScale;
out vec2 vLocal;
out vec4 vColor;
out vec4 vAccentColor;
out float vShape;
out float vEmissive;
out float vSphericalShading;
void main() {
    float angle = iMeta.x;
    float c = cos(angle);
    float s = sin(angle);
    vec2 local = aCorner * iSize;
    vec2 rotated = vec2(local.x*c-local.y*s, local.x*s+local.y*c);
    vec2 center = iPosition - uCamera;
    vec2 clip = vec2(center.x/uWorldSize.x*2.0-1.0, 1.0-center.y/uWorldSize.y*2.0);
    clip += vec2(rotated.x*uShapeClipScale.x, -rotated.y*uShapeClipScale.y);
    gl_Position = vec4(clip, 0.0, 1.0);
    vLocal = aCorner;
    vColor = iColor;
    vAccentColor = iAccentColor;
    vShape = iMeta.y;
    vEmissive = iMeta.z;
    vSphericalShading = iMeta.w;
}
)";

constexpr const char* kSdfFragment = R"(#version 300 es
precision highp float;
in vec2 vLocal;
in vec4 vColor;
in vec4 vAccentColor;
in float vShape;
in float vEmissive;
in float vSphericalShading;
out vec4 fragColor;
void main() {
    vec2 p = vLocal * 2.0;
    float distanceField;
    if (vShape < 0.5) {
        distanceField = length(p) - 1.0;
    } else {
        vec2 q = abs(p) - vec2(0.76);
        distanceField = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.24;
    }
    float antialias = max(fwidth(distanceField), 0.006);
    float alpha = (1.0 - smoothstep(-antialias, antialias, distanceField)) * vColor.a;
    if (alpha < 0.002) discard;
    bool hasAccent = vAccentColor.a > 0.01;
    float luma = dot(vColor.rgb, vec3(0.299, 0.587, 0.114));
    vec3 contrastInk = hasAccent
        ? vAccentColor.rgb
        : (luma > 0.58 ? vec3(0.10, 0.11, 0.14) : vec3(0.98, 0.99, 1.0));
    float emission = hasAccent ? (1.0 + vEmissive * 0.25) : (0.8 + vEmissive * 1.5);
    vec3 light = clamp(vColor.rgb * emission, 0.0, 1.0);
    if (hasAccent && vShape >= 0.5 && vSphericalShading <= 0.0) {
        float verticalGrad = mix(1.028, 0.972, clamp(vLocal.y + 0.5, 0.0, 1.0));
        light = clamp(light * verticalGrad, 0.0, 1.0);
        float rimBand = smoothstep(-0.18, -0.02, distanceField);
        vec3 rimColor = luma > 0.52 ? contrastInk : vec3(1.0);
        float rimStrength = luma > 0.52 ? 0.11 : 0.13;
        light = mix(light, rimColor, rimBand * rimStrength);
    }
    if (vShape > 1.5 && vShape < 2.5) {
        float crossH = max(abs(p.x) - 0.48, abs(p.y) - 0.13);
        float crossV = max(abs(p.x) - 0.13, abs(p.y) - 0.48);
        float crossSdf = min(crossH, crossV);
        float crossMask = 1.0 - smoothstep(-antialias, antialias, crossSdf);
        light = mix(light, contrastInk, crossMask * 0.88);
    } else if (vShape >= 2.5 && vShape < 3.5) {
        float frameSdf = abs(distanceField + 0.30) - 0.085;
        float frameMask = 1.0 - smoothstep(-antialias, antialias, frameSdf);
        float innerMask = 1.0 - smoothstep(-antialias, antialias, distanceField + 0.42);
        light = mix(light, mix(light, contrastInk, 0.14), innerMask * 0.65);
        light = mix(light, contrastInk, frameMask * 0.72);
    } else if (vShape >= 3.5 && vShape < 4.5) {
        float diamondSdf = abs(p.x) + abs(p.y) - 0.54;
        float diamondMask = 1.0 - smoothstep(-antialias, antialias, diamondSdf);
        float coreSdf = length(p) - 0.17;
        float coreMask = 1.0 - smoothstep(-antialias, antialias, coreSdf);
        light = mix(light, contrastInk, diamondMask * 0.90);
        light = mix(light, vColor.rgb, coreMask * 0.94);
    } else if (vShape >= 4.5 && vShape < 5.5) {
        float ringSdf = abs(length(p) - 0.36) - 0.095;
        float ringMask = 1.0 - smoothstep(-antialias, antialias, ringSdf);
        light = mix(light, contrastInk, ringMask * 0.86);
    }
    if (vSphericalShading > 0.0) {
        vec3 normal = vec3(p, sqrt(max(0.0, 1.0 - dot(p, p))));
        vec3 lightDirection = normalize(vec3(-0.45, -0.65, 0.8));
        float diffuse = 0.68 + 0.40 * max(dot(normal, lightDirection), 0.0);
        vec3 halfDirection = normalize(lightDirection + vec3(0.0, 0.0, 1.0));
        float highlight = pow(max(dot(normal, halfDirection), 0.0), 28.0) * 0.30;
        vec3 spherical = clamp((vColor.rgb * diffuse + vec3(highlight)) * emission, 0.0, 1.0);
        light = mix(light, spherical, clamp(vSphericalShading, 0.0, 1.0));
    }
    fragColor = vec4(light, alpha);
}
)";

constexpr const char* kFullscreenVertex = R"(#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 position = gl_VertexID == 0 ? vec2(-1.0,-1.0) : (gl_VertexID == 1 ? vec2(3.0,-1.0) : vec2(-1.0,3.0));
    vUv = position * 0.5 + 0.5;
    gl_Position = vec4(position, 0.0, 1.0);
}
)";

constexpr const char* kThresholdFragment = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uTexture;
out vec4 fragColor;
void main() {
    vec4 sampleVal = texture(uTexture, vUv);
    vec3 color = sampleVal.rgb;
    float brightness = max(color.r, max(color.g, color.b));
    float contribution = max(brightness - 0.48, 0.0) / max(brightness, 0.001);
    fragColor = vec4(color * contribution * sampleVal.a, 1.0);
}
)";

constexpr const char* kBlurFragment = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uTexture;
uniform vec2 uDirection;
out vec4 fragColor;
void main() {
    vec3 color = texture(uTexture, vUv).rgb * 0.227027;
    color += texture(uTexture, vUv + uDirection * 1.384615).rgb * 0.316216;
    color += texture(uTexture, vUv - uDirection * 1.384615).rgb * 0.316216;
    color += texture(uTexture, vUv + uDirection * 3.230769).rgb * 0.070270;
    color += texture(uTexture, vUv - uDirection * 3.230769).rgb * 0.070270;
    fragColor = vec4(color, 1.0);
}
)";

constexpr const char* kCompositeFragment = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uTexture;
uniform sampler2D uBloom;
uniform float uBloomStrength;
uniform float uExposure;
uniform float uTransparentBg;
out vec4 fragColor;
void main() {
    vec4 sceneSample = texture(uTexture, vUv);
    vec3 bloom = uBloomStrength > 0.001 ? texture(uBloom, vUv).rgb * uBloomStrength : vec3(0.0);
    if (uTransparentBg > 0.5) {
        // 透明画布输出标准 Premultiplied Alpha，无暗角黑框、无透明黑边
        vec3 color = sceneSample.rgb + bloom * 0.75;
        if (uExposure > 0.0) {
            // 对预乘色彩在安全范围内做柔和色调映射，保持 rgb <= alpha
            vec3 mapped = vec3(1.0) - exp(-color * uExposure);
            color = mapped;
        }
        float bloomAlpha = clamp(max(bloom.r, max(bloom.g, bloom.b)) * 0.85, 0.0, 1.0);
        float outAlpha = clamp(sceneSample.a + bloomAlpha * (1.0 - sceneSample.a), 0.0, 1.0);
        color = min(clamp(color, 0.0, 1.0), vec3(outAlpha));
        fragColor = vec4(color, outAlpha);
        return;
    }
    vec2 centered = vUv * 2.0 - 1.0;
    float vignette = (uExposure > 0.0 || uBloomStrength > 0.001)
        ? (1.0 - dot(centered, centered) * 0.16)
        : 1.0;
    vec3 color = (sceneSample.rgb + bloom * 0.8) * vignette;
    if (uExposure > 0.0) color = vec3(1.0) - exp(-color * uExposure);
    fragColor = vec4(color, sceneSample.a);
}
)";

// ─── 3D Dice Studio Tabletop + Analytical Soft Shadows ────────────────────────

constexpr const char* kDiceFloorVertex = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
uniform mat4 uViewProj;
out vec3 vWorldPos;
void main() {
    vWorldPos = aPos;
    gl_Position = uViewProj * vec4(aPos, 1.0);
}
)";

constexpr const char* kDiceFloorFragment = R"(#version 300 es
precision highp float;
in vec3 vWorldPos;
uniform vec4 uTableColor;
uniform vec4 uAccentColor;
uniform float uIsDark;
uniform int uDiceCount;
uniform vec4 uDiceInfo[6];
out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    vec2 xz = vWorldPos.xz;
    // Studio overhead radial spotlight centered slightly above middle
    float radialDist = length((xz - vec2(0.0, 0.15)) * vec2(0.24, 0.18));
    float spot = exp(-radialDist * radialDist * 1.15);
    vec3 base = uTableColor.rgb;
    vec3 lit = mix(base * (uIsDark > 0.5 ? 0.72 : 0.90), base * (uIsDark > 0.5 ? 1.38 : 1.05), spot);
    // Subtle accent halo in the center of the studio stage
    float halo = exp(-radialDist * radialDist * 2.4);
    lit = mix(lit, uAccentColor.rgb, halo * (uIsDark > 0.5 ? 0.11 : 0.055));

    // Fine matte studio tabletop grain
    float grain = (hash21(floor(xz * 26.0)) - 0.5) * (uIsDark > 0.5 ? 0.018 : 0.012);
    lit += vec3(grain);

    // Subtle circular arena ring sized cleanly for portrait viewports
    float ringDist = abs(length(xz - vec2(0.0, 0.05)) - 1.55);
    float ringMask = 1.0 - smoothstep(0.0, 0.045, ringDist);
    lit = mix(lit, uAccentColor.rgb, ringMask * (uIsDark > 0.5 ? 0.10 : 0.055));

    // Analytical contact AO + directional soft shadow for each die
    float shadowAcc = 0.0;
    for (int i = 0; i < 6; ++i) {
        if (i >= uDiceCount) break;
        vec4 info = uDiceInfo[i];
        float scale = info.w;
        float heightAbove = max(0.0, info.y - scale * 0.5);

        // Tight contact occlusion directly underneath the die
        float dContact = length(xz - info.xz);
        float contactRadius = scale * 0.68;
        float contact = (1.0 - smoothstep(contactRadius * 0.25, contactRadius, dContact))
            * exp(-heightAbove * 2.1) * 0.72;

        // Soft directional cast shadow (key light from upper-left-front)
        vec2 castCenter = info.xz + vec2(0.26, 0.38) * info.y;
        float dCast = length(xz - castCenter);
        float castRadius = scale * (0.64 + heightAbove * 0.18);
        float castShadow = (1.0 - smoothstep(castRadius * 0.15, castRadius * 1.15, dCast))
            * (0.58 / (1.0 + heightAbove * 0.52));

        shadowAcc = max(shadowAcc, max(contact, castShadow));
    }

    float shadowStrength = uIsDark > 0.5 ? 0.68 : 0.34;
    vec3 shadowTint = uIsDark > 0.5 ? vec3(0.01, 0.015, 0.03) : mix(uAccentColor.rgb * 0.28, vec3(0.08, 0.10, 0.16), 0.7);
    vec3 finalColor = mix(lit, shadowTint, clamp(shadowAcc * shadowStrength, 0.0, 0.78));
    fragColor = vec4(clamp(finalColor, 0.0, 1.0), 1.0);
}
)";

// ─── 3D Beveled D6 Mesh + Analytical Concave Pips ────────────────────────────

constexpr const char* kDiceMeshVertex = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aLocalPos;
layout(location=1) in vec3 aLocalNormal;
uniform mat4 uViewProj;
uniform mat4 uModel;
out vec3 vLocalPos;
out vec3 vLocalNormal;
out vec3 vWorldPos;
out vec3 vWorldNormal;
void main() {
    vec4 worldPos = uModel * vec4(aLocalPos, 1.0);
    vLocalPos = aLocalPos;
    vLocalNormal = aLocalNormal;
    vWorldPos = worldPos.xyz;
    vWorldNormal = normalize(mat3(uModel) * aLocalNormal);
    gl_Position = uViewProj * worldPos;
}
)";

constexpr const char* kDiceMeshFragment = R"(#version 300 es
precision highp float;
in vec3 vLocalPos;
in vec3 vLocalNormal;
in vec3 vWorldPos;
in vec3 vWorldNormal;
uniform mat4 uModel;
uniform vec3 uCameraPos;
uniform vec4 uBodyColor;
uniform vec4 uPipColor;
uniform vec4 uRedPipColor;
uniform vec4 uTableColor;
uniform float uIsDark;
uniform float uHighlightBoost;
out vec4 fragColor;

void evalPip(vec2 uv, vec2 center, float radius, inout float minDist, inout vec2 nearestDelta) {
    vec2 d = uv - center;
    float dist = length(d) - radius;
    if (dist < minDist) {
        minDist = dist;
        nearestDelta = d;
    }
}

void main() {
    vec3 nLocal = normalize(vLocalNormal);
    vec3 absN = abs(nLocal);

    // Identify dominant face and tangent basis for analytical recessed pips
    vec2 uv = vec2(0.0);
    vec3 tangent = vec3(1.0, 0.0, 0.0);
    vec3 bitangent = vec3(0.0, 0.0, 1.0);
    int faceId = 0; // 1:+Y, 6:-Y, 2:+Z, 5:-Z, 3:+X, 4:-X
    float flatness = 0.0;

    if (absN.y >= absN.x && absN.y >= absN.z) {
        flatness = absN.y;
        if (nLocal.y > 0.0) {
            faceId = 1;
            uv = vec2(vLocalPos.x, -vLocalPos.z);
            tangent = vec3(1.0, 0.0, 0.0);
            bitangent = vec3(0.0, 0.0, -1.0);
        } else {
            faceId = 6;
            uv = vec2(vLocalPos.x, vLocalPos.z);
            tangent = vec3(1.0, 0.0, 0.0);
            bitangent = vec3(0.0, 0.0, 1.0);
        }
    } else if (absN.z >= absN.x) {
        flatness = absN.z;
        if (nLocal.z > 0.0) {
            faceId = 2;
            uv = vec2(vLocalPos.x, vLocalPos.y);
            tangent = vec3(1.0, 0.0, 0.0);
            bitangent = vec3(0.0, 1.0, 0.0);
        } else {
            faceId = 5;
            uv = vec2(-vLocalPos.x, vLocalPos.y);
            tangent = vec3(-1.0, 0.0, 0.0);
            bitangent = vec3(0.0, 1.0, 0.0);
        }
    } else {
        flatness = absN.x;
        if (nLocal.x > 0.0) {
            faceId = 3;
            uv = vec2(-vLocalPos.z, vLocalPos.y);
            tangent = vec3(0.0, 0.0, -1.0);
            bitangent = vec3(0.0, 1.0, 0.0);
        } else {
            faceId = 4;
            uv = vec2(vLocalPos.z, vLocalPos.y);
            tangent = vec3(0.0, 0.0, 1.0);
            bitangent = vec3(0.0, 1.0, 0.0);
        }
    }

    float minDist = 1.0;
    vec2 nearestDelta = vec2(0.0);
    float pipRadius = 0.078;
    bool useRed = false;

    if (flatness > 0.82) {
        if (faceId == 1) {
            pipRadius = 0.122;
            useRed = true;
            evalPip(uv, vec2(0.0, 0.0), pipRadius, minDist, nearestDelta);
        } else if (faceId == 2) {
            pipRadius = 0.082;
            evalPip(uv, vec2(-0.195, -0.195), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(0.195, 0.195), pipRadius, minDist, nearestDelta);
        } else if (faceId == 3) {
            pipRadius = 0.078;
            evalPip(uv, vec2(-0.21, -0.21), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(0.0, 0.0), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(0.21, 0.21), pipRadius, minDist, nearestDelta);
        } else if (faceId == 4) {
            pipRadius = 0.082;
            useRed = true;
            evalPip(uv, vec2(-0.195, -0.195), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(0.195, -0.195), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(-0.195, 0.195), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(0.195, 0.195), pipRadius, minDist, nearestDelta);
        } else if (faceId == 5) {
            pipRadius = 0.076;
            evalPip(uv, vec2(-0.205, -0.205), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(0.205, -0.205), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(0.0, 0.0), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(-0.205, 0.205), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(0.205, 0.205), pipRadius, minDist, nearestDelta);
        } else if (faceId == 6) {
            pipRadius = 0.072;
            evalPip(uv, vec2(-0.195, -0.22), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(-0.195, 0.0), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(-0.195, 0.22), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(0.195, -0.22), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(0.195, 0.0), pipRadius, minDist, nearestDelta);
            evalPip(uv, vec2(0.195, 0.22), pipRadius, minDist, nearestDelta);
        }
    }

    float aa = max(fwidth(minDist), 0.004);
    float pipMask = 1.0 - smoothstep(-aa, aa, minDist);

    // Perturb local normal inside each pip to simulate a carved spherical dimple
    vec3 shadedLocalNormal = nLocal;
    float pipAo = 1.0;
    if (pipMask > 0.001) {
        vec2 normDelta = nearestDelta / max(pipRadius, 0.001);
        float r2 = clamp(dot(normDelta, normDelta), 0.0, 1.0);
        // Concave bowl normal tilts opposite to radial offset
        vec3 dimpleN = normalize(nLocal - (tangent * normDelta.x + bitangent * normDelta.y) * 0.78);
        shadedLocalNormal = normalize(mix(nLocal, dimpleN, pipMask));
        pipAo = mix(1.0, 0.76 + 0.24 * r2, pipMask);
    }

    // Transform perturbed normal back to world space
    vec3 worldN = normalize(mat3(uModel) * shadedLocalNormal);
    vec3 V = normalize(uCameraPos - vWorldPos);

    // Albedo: warm ivory/resin body + crisp recessed pip pigment
    vec3 pipAlbedo = useRed ? uRedPipColor.rgb : uPipColor.rgb;
    vec3 albedo = mix(uBodyColor.rgb, pipAlbedo, pipMask) * pipAo;

    // Subtle edge bevel highlight contrast (slightly brighter sheen on rounded corners)
    float bevelFactor = 1.0 - smoothstep(0.84, 0.99, flatness);

    // 3-point studio lighting
    vec3 keyDir = normalize(vec3(-0.32, 1.0, -0.45));
    vec3 fillDir = normalize(vec3(0.68, 0.42, 0.58));
    vec3 rimDir = normalize(vec3(0.12, 0.35, -0.92));

    float keyDiff = max(dot(worldN, keyDir), 0.0);
    float fillDiff = max(dot(worldN, fillDir), 0.0);
    float rimDiff = max(dot(worldN, rimDir), 0.0);

    // Hemisphere ambient: studio sky above + soft tabletop bounce below
    float hemi = worldN.y * 0.5 + 0.5;
    vec3 skyAmb = uIsDark > 0.5 ? vec3(0.36, 0.40, 0.48) : vec3(0.56, 0.58, 0.62);
    vec3 groundAmb = mix(uTableColor.rgb, vec3(0.24, 0.26, 0.30), 0.35) * (uIsDark > 0.5 ? 0.55 : 0.78);
    vec3 ambient = mix(groundAmb, skyAmb, hemi);

    // Glossy clearcoat specular (stronger on smooth body & rounded bevels, matte inside pips)
    vec3 halfKey = normalize(keyDir + V);
    vec3 halfFill = normalize(fillDir + V);
    float specMask = mix(1.0, 0.25, pipMask);
    float specSharp = pow(max(dot(worldN, halfKey), 0.0), 72.0) * (0.48 + bevelFactor * 0.25);
    float specBroad = pow(max(dot(worldN, halfKey), 0.0), 16.0) * 0.12;
    float specFill = pow(max(dot(worldN, halfFill), 0.0), 32.0) * 0.14;
    float fresnel = pow(1.0 - max(dot(worldN, V), 0.0), 3.2) * (0.14 + bevelFactor * 0.10);

    vec3 lighting = ambient * 0.62
        + vec3(1.0, 0.985, 0.96) * keyDiff * 0.66
        + vec3(0.86, 0.92, 1.0) * fillDiff * 0.24
        + vec3(0.95, 0.97, 1.0) * rimDiff * 0.10;

    vec3 color = albedo * lighting
        + vec3(1.0, 0.99, 0.97) * (specSharp + specBroad + specFill) * specMask
        + vec3(1.0) * fresnel * (uIsDark > 0.5 ? 0.85 : 0.55);

    // Subtle lift when newly settled
    color += albedo * uHighlightBoost * 0.12;

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
)";

GLuint compileShader(GLenum type, const char* source) {
    const GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &source, nullptr);
    glCompileShader(shader);
    GLint compiled = GL_FALSE;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &compiled);
    if (compiled == GL_TRUE) return shader;
    std::array<char, 1024> log{};
    glGetShaderInfoLog(shader, log.size(), nullptr, log.data());
    __android_log_write(ANDROID_LOG_ERROR, "OneBoxEngine", log.data());
    glDeleteShader(shader);
    return 0;
}

GLuint createProgram(const char* vertexSource, const char* fragmentSource) {
    const GLuint vertex = compileShader(GL_VERTEX_SHADER, vertexSource);
    const GLuint fragment = compileShader(GL_FRAGMENT_SHADER, fragmentSource);
    if (vertex == 0 || fragment == 0) {
        if (vertex != 0) glDeleteShader(vertex);
        if (fragment != 0) glDeleteShader(fragment);
        return 0;
    }
    const GLuint program = glCreateProgram();
    glAttachShader(program, vertex);
    glAttachShader(program, fragment);
    glLinkProgram(program);
    glDeleteShader(vertex);
    glDeleteShader(fragment);
    GLint linked = GL_FALSE;
    glGetProgramiv(program, GL_LINK_STATUS, &linked);
    if (linked == GL_TRUE) return program;
    std::array<char, 1024> log{};
    glGetProgramInfoLog(program, log.size(), nullptr, log.data());
    __android_log_write(ANDROID_LOG_ERROR, "OneBoxEngine", log.data());
    glDeleteProgram(program);
    return 0;
}

void buildRoundedCubeMesh(std::vector<float>& vertices, std::vector<std::uint16_t>& indices) {
    vertices.clear();
    indices.clear();
    // 13 non-uniform stops per axis: dense in the bevel zone (0.39..0.50) for smooth rounded edges
    constexpr std::array<float, 13> stops{
        -0.50F, -0.478F, -0.442F, -0.39F, -0.26F, -0.13F, 0.0F,
         0.13F,  0.26F,   0.39F,   0.442F, 0.478F, 0.50F,
    };
    constexpr float cornerRadius = 0.11F;
    constexpr float inner = 0.50F - cornerRadius;
    constexpr std::size_t gridN = stops.size();

    struct FaceDef {
        Vec3 normal;
        Vec3 right;
        Vec3 up;
    };
    constexpr std::array<FaceDef, 6> faces{{
        {{ 0.0F,  1.0F,  0.0F}, { 1.0F, 0.0F,  0.0F}, {0.0F, 0.0F, -1.0F}}, // +Y (1)
        {{ 0.0F, -1.0F,  0.0F}, { 1.0F, 0.0F,  0.0F}, {0.0F, 0.0F,  1.0F}}, // -Y (6)
        {{ 0.0F,  0.0F,  1.0F}, { 1.0F, 0.0F,  0.0F}, {0.0F, 1.0F,  0.0F}}, // +Z (2)
        {{ 0.0F,  0.0F, -1.0F}, {-1.0F, 0.0F,  0.0F}, {0.0F, 1.0F,  0.0F}}, // -Z (5)
        {{ 1.0F,  0.0F,  0.0F}, { 0.0F, 0.0F, -1.0F}, {0.0F, 1.0F,  0.0F}}, // +X (3)
        {{-1.0F,  0.0F,  0.0F}, { 0.0F, 0.0F,  1.0F}, {0.0F, 1.0F,  0.0F}}, // -X (4)
    }};

    vertices.reserve(6 * gridN * gridN * 6);
    indices.reserve(6 * (gridN - 1) * (gridN - 1) * 6);

    for (const auto& face : faces) {
        const auto baseVertex = static_cast<std::uint16_t>(vertices.size() / 6);
        for (std::size_t iy = 0; iy < gridN; ++iy) {
            const float v = stops[iy];
            for (std::size_t ix = 0; ix < gridN; ++ix) {
                const float u = stops[ix];
                const Vec3 q = face.normal * 0.50F + face.right * u + face.up * v;
                const Vec3 c{
                    std::clamp(q.x, -inner, inner),
                    std::clamp(q.y, -inner, inner),
                    std::clamp(q.z, -inner, inner),
                };
                const Vec3 n = (q - c).normalized();
                const Vec3 p = c + n * cornerRadius;
                vertices.push_back(p.x);
                vertices.push_back(p.y);
                vertices.push_back(p.z);
                vertices.push_back(n.x);
                vertices.push_back(n.y);
                vertices.push_back(n.z);
            }
        }
        for (std::size_t iy = 0; iy + 1 < gridN; ++iy) {
            for (std::size_t ix = 0; ix + 1 < gridN; ++ix) {
                const auto v00 = static_cast<std::uint16_t>(baseVertex + iy * gridN + ix);
                const auto v10 = static_cast<std::uint16_t>(v00 + 1U);
                const auto v01 = static_cast<std::uint16_t>(v00 + gridN);
                const auto v11 = static_cast<std::uint16_t>(v01 + 1U);
                indices.push_back(v00);
                indices.push_back(v10);
                indices.push_back(v11);
                indices.push_back(v00);
                indices.push_back(v11);
                indices.push_back(v01);
            }
        }
    }
}

}  // namespace

GlRenderer::~GlRenderer() {
    destroy();
}

bool GlRenderer::initialize(int width, int height) {
    sdfProgram_ = createProgram(kSdfVertex, kSdfFragment);
    thresholdProgram_ = createProgram(kFullscreenVertex, kThresholdFragment);
    blurProgram_ = createProgram(kFullscreenVertex, kBlurFragment);
    compositeProgram_ = createProgram(kFullscreenVertex, kCompositeFragment);
    if (sdfProgram_ == 0 || thresholdProgram_ == 0 || blurProgram_ == 0 || compositeProgram_ == 0) return false;

    sdfWorldSizeLoc_ = glGetUniformLocation(sdfProgram_, "uWorldSize");
    sdfCameraLoc_ = glGetUniformLocation(sdfProgram_, "uCamera");
    sdfShapeClipScaleLoc_ = glGetUniformLocation(sdfProgram_, "uShapeClipScale");
    thresholdTexLoc_ = glGetUniformLocation(thresholdProgram_, "uTexture");
    blurTexLoc_ = glGetUniformLocation(blurProgram_, "uTexture");
    blurDirLoc_ = glGetUniformLocation(blurProgram_, "uDirection");
    compTexLoc_ = glGetUniformLocation(compositeProgram_, "uTexture");
    compBloomLoc_ = glGetUniformLocation(compositeProgram_, "uBloom");
    compBloomStrengthLoc_ = glGetUniformLocation(compositeProgram_, "uBloomStrength");
    compExposureLoc_ = glGetUniformLocation(compositeProgram_, "uExposure");
    compTransparentLoc_ = glGetUniformLocation(compositeProgram_, "uTransparentBg");

    glGenVertexArrays(1, &vao_);
    glGenVertexArrays(1, &emptyVao_);
    glBindVertexArray(vao_);
    glGenBuffers(1, &quadBuffer_);
    glBindBuffer(GL_ARRAY_BUFFER, quadBuffer_);
    constexpr std::array<float, 12> quad{-0.5F,-0.5F, 0.5F,-0.5F, -0.5F,0.5F, -0.5F,0.5F, 0.5F,-0.5F, 0.5F,0.5F};
    glBufferData(GL_ARRAY_BUFFER, sizeof(quad), quad.data(), GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glGenBuffers(1, &instanceBuffer_);
    glBindBuffer(GL_ARRAY_BUFFER, instanceBuffer_);
    constexpr GLsizei stride = 16 * sizeof(float);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, stride, nullptr);
    glVertexAttribDivisor(1, 1);
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 2, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(2 * sizeof(float)));
    glVertexAttribDivisor(2, 1);
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 4, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(4 * sizeof(float)));
    glVertexAttribDivisor(3, 1);
    glEnableVertexAttribArray(4);
    glVertexAttribPointer(4, 4, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(8 * sizeof(float)));
    glVertexAttribDivisor(4, 1);
    glEnableVertexAttribArray(5);
    glVertexAttribPointer(5, 4, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(12 * sizeof(float)));
    glVertexAttribDivisor(5, 1);
    instanceBufferCapacity_ = 0;
    resize(width, height);
    return true;
}

GlRenderer::Target GlRenderer::createTarget(int width, int height) {
    Target target{};
    target.width = width;
    target.height = height;
    glGenTextures(1, &target.texture);
    glBindTexture(GL_TEXTURE_2D, target.texture);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glGenFramebuffers(1, &target.framebuffer);
    glBindFramebuffer(GL_FRAMEBUFFER, target.framebuffer);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, target.texture, 0);
    return target;
}

void GlRenderer::destroyTarget(Target& target) {
    if (target.framebuffer != 0) glDeleteFramebuffers(1, &target.framebuffer);
    if (target.texture != 0) glDeleteTextures(1, &target.texture);
    target = {};
}

void GlRenderer::ensureBloomTargets() {
    const int halfWidth = std::max(1, width_ / 2);
    const int halfHeight = std::max(1, height_ / 2);
    if (bloomA_.framebuffer == 0 || bloomA_.width != halfWidth || bloomA_.height != halfHeight) {
        destroyTarget(bloomA_);
        destroyTarget(bloomB_);
        bloomA_ = createTarget(halfWidth, halfHeight);
        bloomB_ = createTarget(halfWidth, halfHeight);
    }
}

void GlRenderer::ensureSceneDepth() {
    if (scene_.framebuffer == 0) return;
    if (sceneDepthRb_ != 0 && sceneDepthWidth_ == width_ && sceneDepthHeight_ == height_) return;
    if (sceneDepthRb_ != 0) {
        glDeleteRenderbuffers(1, &sceneDepthRb_);
        sceneDepthRb_ = 0;
    }
    glGenRenderbuffers(1, &sceneDepthRb_);
    glBindRenderbuffer(GL_RENDERBUFFER, sceneDepthRb_);
    glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT24, width_, height_);
    glBindFramebuffer(GL_FRAMEBUFFER, scene_.framebuffer);
    glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, sceneDepthRb_);
    glBindRenderbuffer(GL_RENDERBUFFER, 0);
    sceneDepthWidth_ = width_;
    sceneDepthHeight_ = height_;
}

bool GlRenderer::ensureDice3DResources() {
    if (dice3DInitialized_) return diceMeshProgram_ != 0 && diceFloorProgram_ != 0;
    dice3DInitialized_ = true;

    diceFloorProgram_ = createProgram(kDiceFloorVertex, kDiceFloorFragment);
    diceMeshProgram_ = createProgram(kDiceMeshVertex, kDiceMeshFragment);
    if (diceFloorProgram_ == 0 || diceMeshProgram_ == 0) return false;

    floorViewProjLoc_ = glGetUniformLocation(diceFloorProgram_, "uViewProj");
    floorTableColorLoc_ = glGetUniformLocation(diceFloorProgram_, "uTableColor");
    floorAccentColorLoc_ = glGetUniformLocation(diceFloorProgram_, "uAccentColor");
    floorIsDarkLoc_ = glGetUniformLocation(diceFloorProgram_, "uIsDark");
    floorDiceCountLoc_ = glGetUniformLocation(diceFloorProgram_, "uDiceCount");
    floorDiceInfoLoc_ = glGetUniformLocation(diceFloorProgram_, "uDiceInfo");

    diceViewProjLoc_ = glGetUniformLocation(diceMeshProgram_, "uViewProj");
    diceModelLoc_ = glGetUniformLocation(diceMeshProgram_, "uModel");
    diceCameraPosLoc_ = glGetUniformLocation(diceMeshProgram_, "uCameraPos");
    diceBodyColorLoc_ = glGetUniformLocation(diceMeshProgram_, "uBodyColor");
    dicePipColorLoc_ = glGetUniformLocation(diceMeshProgram_, "uPipColor");
    diceRedPipColorLoc_ = glGetUniformLocation(diceMeshProgram_, "uRedPipColor");
    diceTableColorLoc_ = glGetUniformLocation(diceMeshProgram_, "uTableColor");
    diceIsDarkLoc_ = glGetUniformLocation(diceMeshProgram_, "uIsDark");
    diceHighlightBoostLoc_ = glGetUniformLocation(diceMeshProgram_, "uHighlightBoost");

    // Tabletop quad on Y = 0
    constexpr std::array<float, 18> floorVerts{
        -24.0F, 0.0F, -32.0F,
        -24.0F, 0.0F,  32.0F,
         24.0F, 0.0F,  32.0F,
        -24.0F, 0.0F, -32.0F,
         24.0F, 0.0F,  32.0F,
         24.0F, 0.0F, -32.0F,
    };
    glGenVertexArrays(1, &diceFloorVao_);
    glBindVertexArray(diceFloorVao_);
    glGenBuffers(1, &diceFloorVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, diceFloorVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(floorVerts), floorVerts.data(), GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, 3 * sizeof(float), nullptr);

    // Beveled D6 mesh
    std::vector<float> vertices;
    std::vector<std::uint16_t> indices;
    buildRoundedCubeMesh(vertices, indices);
    diceIndexCount_ = static_cast<GLsizei>(indices.size());

    glGenVertexArrays(1, &diceVao_);
    glBindVertexArray(diceVao_);
    glGenBuffers(1, &diceVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, diceVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(vertices.size() * sizeof(float)),
        vertices.data(),
        GL_STATIC_DRAW
    );
    glGenBuffers(1, &diceIbo_);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, diceIbo_);
    glBufferData(
        GL_ELEMENT_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(indices.size() * sizeof(std::uint16_t)),
        indices.data(),
        GL_STATIC_DRAW
    );
    constexpr GLsizei stride = 6 * sizeof(float);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, stride, nullptr);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(3 * sizeof(float)));
    glBindVertexArray(0);
    return true;
}

void GlRenderer::destroyDice3DResources() {
    if (sceneDepthRb_ != 0) glDeleteRenderbuffers(1, &sceneDepthRb_);
    if (diceFloorProgram_ != 0) glDeleteProgram(diceFloorProgram_);
    if (diceMeshProgram_ != 0) glDeleteProgram(diceMeshProgram_);
    if (diceFloorVbo_ != 0) glDeleteBuffers(1, &diceFloorVbo_);
    if (diceFloorVao_ != 0) glDeleteVertexArrays(1, &diceFloorVao_);
    if (diceVbo_ != 0) glDeleteBuffers(1, &diceVbo_);
    if (diceIbo_ != 0) glDeleteBuffers(1, &diceIbo_);
    if (diceVao_ != 0) glDeleteVertexArrays(1, &diceVao_);
    sceneDepthRb_ = 0;
    sceneDepthWidth_ = sceneDepthHeight_ = 0;
    diceFloorProgram_ = diceMeshProgram_ = 0;
    diceFloorVbo_ = diceFloorVao_ = diceVbo_ = diceIbo_ = diceVao_ = 0;
    diceIndexCount_ = 0;
    dice3DInitialized_ = false;
}

void GlRenderer::resize(int width, int height) {
    width = std::max(1, width);
    height = std::max(1, height);
    if (width == width_ && height == height_) return;
    width_ = width;
    height_ = height;
    if (sceneDepthRb_ != 0) {
        glDeleteRenderbuffers(1, &sceneDepthRb_);
        sceneDepthRb_ = 0;
        sceneDepthWidth_ = sceneDepthHeight_ = 0;
    }
    destroyTarget(scene_);
    destroyTarget(bloomA_);
    destroyTarget(bloomB_);
    scene_ = createTarget(width_, height_);
}

void GlRenderer::destroy() {
    mathPlotRenderer_.destroy();
    starfieldRenderer_.destroy();
    zodiacRenderer_.destroy();
    compassRenderer_.destroy();
    atmosphereRenderer_.destroy();
    ichingRenderer_.destroy();
    pianoStageRenderer_.destroy();
    boardGameRenderer_.destroy();
    tileStageRenderer_.destroy();
    poemRenderer_.destroy();
    survive3DRenderer_.destroy();
    pinball3DRenderer_.destroy();
    noiseTerrainRenderer_.destroy();
    browserStageRenderer_.destroy();
    blessingRenderer_.destroy();
    mysteryBoxRenderer_.destroy();
    decisionWheelRenderer_.destroy();
    destroyDice3DResources();
    destroyTarget(scene_);
    destroyTarget(bloomA_);
    destroyTarget(bloomB_);
    if (sdfProgram_ != 0) glDeleteProgram(sdfProgram_);
    if (thresholdProgram_ != 0) glDeleteProgram(thresholdProgram_);
    if (blurProgram_ != 0) glDeleteProgram(blurProgram_);
    if (compositeProgram_ != 0) glDeleteProgram(compositeProgram_);
    if (quadBuffer_ != 0) glDeleteBuffers(1, &quadBuffer_);
    if (instanceBuffer_ != 0) glDeleteBuffers(1, &instanceBuffer_);
    if (vao_ != 0) glDeleteVertexArrays(1, &vao_);
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    sdfProgram_ = thresholdProgram_ = blurProgram_ = compositeProgram_ = 0;
    quadBuffer_ = instanceBuffer_ = vao_ = emptyVao_ = 0;
    instanceBufferCapacity_ = 0;
    width_ = height_ = 0;
}

void GlRenderer::clear(const Camera2D& camera) {
    cameraOffset_ = camera.offset;
    toneMappingExposure_ = camera.toneMappingExposure;
    bloomStrength_ = camera.bloomStrength;
    alignWorldToTop_ = camera.alignWorldToTop;
    fillViewport_ = camera.fillViewport;
    transparentBackground_ = camera.clearColor[3] < 0.99F;
    additiveBlending_ = camera.additiveBlending;
    directOutput_ = camera.directToScreen && camera.bloomStrength <= 0.001F && camera.toneMappingExposure <= 0.0F;
    glBindFramebuffer(GL_FRAMEBUFFER, directOutput_ ? 0U : scene_.framebuffer);
    glViewport(0, 0, width_, height_);
    glDisable(GL_DEPTH_TEST);
    glClearColor(camera.clearColor[0], camera.clearColor[1], camera.clearColor[2], camera.clearColor[3]);
    glClear(GL_COLOR_BUFFER_BIT);
    glEnable(GL_BLEND);
    if (camera.additiveBlending) {
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
    } else {
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    }
}

void GlRenderer::drawDice3D(const Dice3DScene& scene) {
    if (!ensureDice3DResources()) return;
    ensureSceneDepth();

    glBindFramebuffer(GL_FRAMEBUFFER, scene_.framebuffer);
    glViewport(0, 0, width_, height_);
    glEnable(GL_DEPTH_TEST);
    glDepthFunc(GL_LEQUAL);
    glDepthMask(GL_TRUE);
    glClear(GL_DEPTH_BUFFER_BIT);
    glDisable(GL_BLEND);

    const float aspect = static_cast<float>(width_) / static_cast<float>(std::max(1, height_));
    constexpr float kDegToRad = 3.14159265F / 180.0F;
    const Mat4 proj = Mat4::perspective(scene.fovDegrees * kDegToRad, aspect, 0.2F, 80.0F);
    const Mat4 view = Mat4::lookAt(scene.cameraPos, scene.cameraTarget, {0.0F, 1.0F, 0.0F});
    const Mat4 viewProj = proj * view;

    const std::uint32_t count = std::min<std::uint32_t>(scene.diceCount, Dice3DScene::kMaxDice);

    // 1. Studio tabletop + analytical soft shadows
    std::array<float, Dice3DScene::kMaxDice * 4> diceInfo{};
    for (std::uint32_t i = 0; i < count; ++i) {
        const auto& d = scene.dice[i];
        diceInfo[i * 4 + 0] = d.position.x;
        diceInfo[i * 4 + 1] = d.position.y;
        diceInfo[i * 4 + 2] = d.position.z;
        diceInfo[i * 4 + 3] = d.scale;
    }

    glDisable(GL_CULL_FACE);
    glUseProgram(diceFloorProgram_);
    glUniformMatrix4fv(floorViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
    glUniform4fv(floorTableColorLoc_, 1, scene.tableColor.data());
    glUniform4fv(floorAccentColorLoc_, 1, scene.accentColor.data());
    glUniform1f(floorIsDarkLoc_, scene.isDarkTheme);
    glUniform1i(floorDiceCountLoc_, static_cast<GLint>(count));
    glUniform4fv(floorDiceInfoLoc_, static_cast<GLsizei>(Dice3DScene::kMaxDice), diceInfo.data());
    glBindVertexArray(diceFloorVao_);
    glDrawArrays(GL_TRIANGLES, 0, 6);

    // 2. Beveled 3D D6 dice
    glEnable(GL_CULL_FACE);
    glCullFace(GL_BACK);
    glFrontFace(GL_CCW);
    glUseProgram(diceMeshProgram_);
    glUniformMatrix4fv(diceViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
    glUniform3f(diceCameraPosLoc_, scene.cameraPos.x, scene.cameraPos.y, scene.cameraPos.z);
    glUniform4fv(diceTableColorLoc_, 1, scene.tableColor.data());
    glUniform1f(diceIsDarkLoc_, scene.isDarkTheme);
    glBindVertexArray(diceVao_);

    for (std::uint32_t i = 0; i < count; ++i) {
        const auto& d = scene.dice[i];
        const Mat4 model = Mat4::fromTRS(d.position, d.orientation, d.scale);
        glUniformMatrix4fv(diceModelLoc_, 1, GL_FALSE, model.m.data());
        glUniform4fv(diceBodyColorLoc_, 1, d.bodyColor.data());
        glUniform4fv(dicePipColorLoc_, 1, d.pipColor.data());
        glUniform4fv(diceRedPipColorLoc_, 1, d.redPipColor.data());
        glUniform1f(diceHighlightBoostLoc_, d.highlightBoost);
        glDrawElements(GL_TRIANGLES, diceIndexCount_, GL_UNSIGNED_SHORT, nullptr);
    }

    // Restore 2D state
    glBindVertexArray(0);
    glDisable(GL_CULL_FACE);
    glDisable(GL_DEPTH_TEST);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlRenderer::drawMathPlot(const MathPlotScene& scene) {
    ensureSceneDepth();
    if (scene.transparentBackground) transparentBackground_ = true;
    mathPlotRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawStarfield3D(const Starfield3DScene& scene) {
    starfieldRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawZodiac3D(const Zodiac3DScene& scene) {
    ensureSceneDepth();
    if (scene.transparentBackground) transparentBackground_ = true;
    zodiacRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawCompass3D(const Compass3DScene& scene) {
    ensureSceneDepth();
    if (scene.transparentBackground) transparentBackground_ = true;
    compassRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawAtmosphere3D(const Atmosphere3DScene& scene) {
    if (scene.transparentBackground) transparentBackground_ = true;
    atmosphereRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawIChing3D(const IChing3DScene& scene) {
    ensureSceneDepth();
    if (scene.transparentBackground) transparentBackground_ = true;
    ichingRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawPiano3D(const Piano3DScene& scene) {
    if (scene.transparentBackground) transparentBackground_ = true;
    pianoStageRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawBoardGame3D(const BoardGame3DScene& scene) {
    ensureSceneDepth();
    if (scene.transparentBackground) transparentBackground_ = true;
    boardGameRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawTileStage3D(const TileStage3DScene& scene) {
    ensureSceneDepth();
    if (scene.transparentBackground) transparentBackground_ = true;
    tileStageRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawPoem3D(const Poem3DScene& scene) {
    if (scene.transparentBackground) transparentBackground_ = true;
    poemRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawSurvive3D(const Survive3DScene& scene) {
    if (scene.transparentBackground) transparentBackground_ = true;
    survive3DRenderer_.draw(scene, scene_.framebuffer, width_, height_);
    // 使用已知相机混合状态直接恢复，避免每帧 glIsEnabled/glGetIntegerv 同步管线停顿
    glEnable(GL_BLEND);
    if (additiveBlending_) {
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
    } else {
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    }
}

void GlRenderer::drawPinball3D(const Pinball3DScene& scene) {
    if (scene.transparentBackground) transparentBackground_ = true;
    pinball3DRenderer_.draw(scene, directOutput_ ? 0U : scene_.framebuffer, width_, height_);
    glEnable(GL_BLEND);
    if (additiveBlending_) {
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
    } else {
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    }
}

void GlRenderer::drawNoiseTerrain3D(const NoiseTerrain3DScene& scene) {
    ensureSceneDepth();
    if (scene.transparentBackground) transparentBackground_ = true;
    noiseTerrainRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawBrowserStage3D(const BrowserStage3DScene& scene) {
    if (scene.transparentBackground) transparentBackground_ = true;
    browserStageRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawBlessing3D(const Blessing3DScene& scene) {
    if (scene.transparentBackground) transparentBackground_ = true;
    blessingRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawMysteryBox3D(const MysteryBox3DScene& scene) {
    if (scene.transparentBackground) transparentBackground_ = true;
    mysteryBoxRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawDecisionWheel3D(const DecisionWheel3DScene& scene) {
    ensureSceneDepth();
    if (scene.transparentBackground) transparentBackground_ = true;
    decisionWheelRenderer_.draw(scene, scene_.framebuffer, width_, height_);
}

void GlRenderer::drawSdfBatch(const std::vector<SdfInstance>& instances) {
    drawInstances(instances);
}

void GlRenderer::drawParticles(const std::vector<SdfInstance>& instances) {
    drawInstances(instances);
}

void GlRenderer::drawInstances(const std::vector<SdfInstance>& instances) {
    if (instances.empty()) return;
    instanceData_.clear();
    const std::size_t floatCount = instances.size() * 16;
    if (instanceData_.capacity() < floatCount) instanceData_.reserve(floatCount);
    for (const auto& instance : instances) {
        instanceData_.insert(instanceData_.end(), {
            instance.position.x, instance.position.y,
            instance.size.x, instance.size.y,
            instance.rotation, static_cast<float>(instance.shape), instance.emissive, instance.sphericalShading,
            instance.color[0], instance.color[1], instance.color[2], instance.color[3],
            instance.accentColor[0], instance.accentColor[1], instance.accentColor[2], instance.accentColor[3],
        });
    }
    glBindFramebuffer(GL_FRAMEBUFFER, scene_.framebuffer);
    const float scale = std::min(width_ / 720.0F, height_ / 1280.0F);
    if (fillViewport_) {
        glViewport(0, 0, width_, height_);
    } else {
        const int viewportWidth = static_cast<int>(720.0F * scale);
        const int viewportHeight = static_cast<int>(1280.0F * scale);
        const int viewportY = alignWorldToTop_ ? height_ - viewportHeight : (height_ - viewportHeight) / 2;
        glViewport((width_ - viewportWidth) / 2, viewportY, viewportWidth, viewportHeight);
    }
    glUseProgram(sdfProgram_);
    glUniform2f(sdfWorldSizeLoc_, 720.0F, 1280.0F);
    glUniform2f(sdfCameraLoc_, cameraOffset_.x, cameraOffset_.y);
    const float shapeClipX = fillViewport_ ? 2.0F * scale / width_ : 2.0F / 720.0F;
    const float shapeClipY = fillViewport_ ? 2.0F * scale / height_ : 2.0F / 1280.0F;
    glUniform2f(sdfShapeClipScaleLoc_, shapeClipX, shapeClipY);
    glBindVertexArray(vao_);
    glBindBuffer(GL_ARRAY_BUFFER, instanceBuffer_);
    const GLsizeiptr byteSize = static_cast<GLsizeiptr>(instanceData_.size() * sizeof(float));
    if (instanceData_.size() > instanceBufferCapacity_) {
        instanceBufferCapacity_ = std::max(instanceData_.size(), instanceBufferCapacity_ * 2);
        glBufferData(
            GL_ARRAY_BUFFER,
            static_cast<GLsizeiptr>(instanceBufferCapacity_ * sizeof(float)),
            nullptr,
            GL_DYNAMIC_DRAW
        );
    }
    glBufferSubData(GL_ARRAY_BUFFER, 0, byteSize, instanceData_.data());
    glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(instances.size()));
}

void GlRenderer::setTarget(const Target& target) {
    glBindFramebuffer(GL_FRAMEBUFFER, target.framebuffer);
    glViewport(0, 0, target.width, target.height);
}

void GlRenderer::drawFullscreen(GLuint program, GLint textureUniformLocation, GLuint texture) {
    glUseProgram(program);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, texture);
    glUniform1i(textureUniformLocation, 0);
    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);
}

void GlRenderer::postProcess(bool bloomEnabled) {
    if (directOutput_) return;
    glDisable(GL_BLEND);
    const bool runBloom = bloomEnabled && bloomStrength_ > 0.001F;
    if (runBloom) {
        ensureBloomTargets();
        setTarget(bloomA_);
        drawFullscreen(thresholdProgram_, thresholdTexLoc_, scene_.texture);
        setTarget(bloomB_);
        glUseProgram(blurProgram_);
        glUniform2f(blurDirLoc_, 1.0F / bloomA_.width, 0.0F);
        drawFullscreen(blurProgram_, blurTexLoc_, bloomA_.texture);
        setTarget(bloomA_);
        glUseProgram(blurProgram_);
        glUniform2f(blurDirLoc_, 0.0F, 1.0F / bloomB_.height);
        drawFullscreen(blurProgram_, blurTexLoc_, bloomB_.texture);
    }
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glViewport(0, 0, width_, height_);
    glUseProgram(compositeProgram_);
    glUniform1f(compBloomStrengthLoc_, runBloom ? bloomStrength_ : 0.0F);
    glUniform1f(compExposureLoc_, toneMappingExposure_);
    glUniform1f(compTransparentLoc_, transparentBackground_ ? 1.0F : 0.0F);
    if (runBloom) {
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, bloomA_.texture);
        glUniform1i(compBloomLoc_, 1);
    }
    glActiveTexture(GL_TEXTURE0);
    drawFullscreen(compositeProgram_, compTexLoc_, scene_.texture);
}

}  // namespace onebox::android
