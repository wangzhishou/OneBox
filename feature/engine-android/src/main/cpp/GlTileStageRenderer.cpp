#include "GlTileStageRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstddef>
#include <cstdint>
#include <vector>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxTileStage3D";
constexpr float kPi = 3.14159265358979323846F;
constexpr float kDegToRad = kPi / 180.0F;
constexpr float kFovDeg = 34.0F;
constexpr float kMargin = 1.06F;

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
    GLuint prog = glCreateProgram();
    glAttachShader(prog, v);
    glAttachShader(prog, f);
    glLinkProgram(prog);
    glDeleteShader(v);
    glDeleteShader(f);
    GLint ok = 0;
    glGetProgramiv(prog, GL_LINK_STATUS, &ok);
    if (!ok) {
        char log[1024]{};
        glGetProgramInfoLog(prog, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Program link error: %s", log);
        glDeleteProgram(prog);
        return 0;
    }
    return prog;
}

Mat4 makeRotX(float radians) {
    const float c = std::cos(radians);
    const float s = std::sin(radians);
    Mat4 m{};
    m.m[5] = c;
    m.m[6] = s;
    m.m[9] = -s;
    m.m[10] = c;
    return m;
}

Mat4 makeRotZ(float radians) {
    const float c = std::cos(radians);
    const float s = std::sin(radians);
    Mat4 m{};
    m.m[0] = c;
    m.m[1] = s;
    m.m[4] = -s;
    m.m[5] = c;
    return m;
}

Mat4 buildBoardModel(const TileStage3DScene& scene) {
    // Subtle tabletop inertia tilt: rotX(impulseTiltZ) * rotZ(-impulseTiltX)
    return makeRotX(scene.impulseTiltZ) * makeRotZ(-scene.impulseTiltX);
}

Mat4 buildTileStageCamera(const TileStage3DScene& scene, float viewportAspect, Vec3& outEye) {
    const float halfW = scene.boardAspect;
    const float halfH = 1.0F;
    const float aspect = std::max(viewportAspect, 0.35F);
    const float fovRad = kFovDeg * kDegToRad;
    const float tanHalf = std::tan(fovRad * 0.5F);
    const float tilt = std::clamp(scene.tiltRad, 0.001F, 0.65F);
    const float distH = (halfH * kMargin) / tanHalf;
    const float distW = (halfW * kMargin) / (tanHalf * aspect);
    const float dist = std::max(distH, distW) * (1.0F + tilt * 0.30F);

    const float horiz = std::sin(tilt) * dist;
    const Vec3 eye{
        std::sin(scene.yawRad) * horiz + scene.shakeX,
        std::cos(tilt) * dist,
        std::cos(scene.yawRad) * horiz + scene.shakeZ,
    };
    const Vec3 target{scene.shakeX * 0.3F, -0.01F, scene.shakeZ * 0.3F};
    const Vec3 up = tilt < 0.08F ? Vec3{0.0F, 0.0F, -1.0F} : Vec3{0.0F, 1.0F, 0.0F};

    outEye = eye;
    const Mat4 view = Mat4::lookAt(eye, target, up);
    const Mat4 proj = Mat4::perspective(fovRad, aspect, 0.2F, 80.0F);
    return proj * view;
}

// ─── Pass 1: Transparent direct-on-wallpaper stage with faint hairline border ─

constexpr const char* kTrayVert = R"(#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec2 aUv;
uniform mat4 uViewProj;
uniform mat4 uBoardModel;
uniform vec2 uTrayHalf;
uniform vec2 uHalfSize;
out vec2 vLocalXZ;
out vec2 vBoardUv;
out vec3 vWorldPos;
void main() {
    vec2 local = (aUv * 2.0 - 1.0) * (uTrayHalf + vec2(0.04));
    vLocalXZ = local;
    vBoardUv = local / uHalfSize * 0.5 + 0.5;
    vec4 wp = uBoardModel * vec4(local.x, 0.0, local.y, 1.0);
    vWorldPos = wp.xyz;
    gl_Position = uViewProj * wp;
}
)";

constexpr const char* kTrayFrag = R"(#version 300 es
precision highp float;
precision highp int;
in vec2 vLocalXZ;
in vec2 vBoardUv;
in vec3 vWorldPos;
out vec4 fragColor;

uniform vec2 uTrayHalf;
uniform vec2 uHalfSize;
uniform float uTrayRadius;
uniform vec2 uGridCount;
uniform int uTrayStyle;
uniform float uIsDark;
uniform float uIsGlass;
uniform vec3 uCamPos;
uniform vec4 uTrayColor;
uniform vec4 uTrayBorderColor;
uniform vec4 uSlotColor;
uniform vec4 uGridLineColor;
uniform vec4 uAccentColor;
uniform vec4 uRipples[8];
uniform vec4 uRippleColors[8];

float sdRoundRect(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void compositeOver(inout vec3 premulRgb, inout float alpha, vec3 col, float a) {
    a = clamp(a, 0.0, 1.0);
    if (a <= 0.001) return;
    premulRgb = col * a + premulRgb * (1.0 - a);
    alpha = a + alpha * (1.0 - a);
}

void main() {
    float r = min(uTrayRadius, min(uTrayHalf.x, uTrayHalf.y) * 0.85);
    float dOuter = sdRoundRect(vLocalXZ, uTrayHalf, r);
    float aa = max(fwidth(dOuter), 0.0010);
    float inside = 1.0 - smoothstep(-aa, aa, dOuter);

    bool glass = uIsGlass > 0.5;
    bool dark = uIsDark > 0.5;
    vec2 uv = vBoardUv;

    // Premultiplied accumulation starting from 100% transparent (no dark/opaque backing plate!)
    vec3 premul = vec3(0.0);
    float outA = 0.0;

    // Non-glass fallback keeps a clean solid M3 container; glass mode sits directly on the wallpaper
    if (!glass && inside > 0.002) {
        compositeOver(premul, outA, uTrayColor.rgb, 0.94 * inside);
    }

    vec3 frostBase = dark
        ? mix(vec3(0.88, 0.93, 1.0), uAccentColor.rgb, 0.34)
        : vec3(1.0);

    vec2 colsRows = max(uGridCount, vec2(1.0));
    if (inside > 0.002 && uv.x > -0.02 && uv.x < 1.02 && uv.y > -0.02 && uv.y < 1.02) {
        float boardEdgeDist = min(
            min(uv.x, 1.0 - uv.x) * 2.0 * uHalfSize.x,
            min(uv.y, 1.0 - uv.y) * 2.0 * uHalfSize.y
        );
        float boardMask = smoothstep(-0.001, 0.004, boardEdgeDist) * inside;

        if (uTrayStyle == 1) {
            // Sudoku: whisper-light alternating 3x3 palace cushions directly on the wallpaper (zero lines)
            const float kPalaceGap = 0.016;
            float palaceSpan = (1.0 - 2.0 * kPalaceGap) / 3.0;
            float stepP = palaceSpan + kPalaceGap;
            float px = clamp(floor((uv.x + kPalaceGap * 0.5) / stepP), 0.0, 2.0);
            float py = clamp(floor((uv.y + kPalaceGap * 0.5) / stepP), 0.0, 2.0);
            vec2 pCenterUv = vec2(px, py) * stepP + vec2(palaceSpan * 0.5);
            vec2 pLocal = (uv - pCenterUv) * 2.0 * uHalfSize;
            vec2 pHalf = vec2(palaceSpan * 0.5) * 2.0 * uHalfSize;
            float pRadius = min(pHalf.x, pHalf.y) * 0.16;
            float dPalace = sdRoundRect(pLocal, pHalf, pRadius);
            float pAa = max(fwidth(dPalace), 0.0008);
            float palaceMask = (1.0 - smoothstep(-pAa, pAa, dPalace)) * boardMask;
            float altPalace = mod(px + py, 2.0);

            if (palaceMask > 0.002) {
                vec3 pCol = altPalace > 0.5
                    ? mix(uSlotColor.rgb, frostBase, dark ? 0.18 : 0.28)
                    : frostBase;
                float pAlpha = altPalace > 0.5
                    ? (glass ? (dark ? 0.11 : 0.16) : 0.24)
                    : (glass ? (dark ? 0.035 : 0.06) : 0.06);
                compositeOver(premul, outA, pCol, palaceMask * pAlpha);
            }
        } else if (uSlotColor.a > 0.01) {
            // 2048: semi-transparent empty glass cells directly on the wallpaper
            vec2 cellUv = fract(uv * colsRows);
            vec2 cellWorld = (2.0 * uHalfSize) / colsRows;
            vec2 pCell = (cellUv - 0.5) * cellWorld;
            vec2 slotHalf = cellWorld * 0.425;
            float slotR = min(slotHalf.x, slotHalf.y) * 0.36;
            float dSlot = sdRoundRect(pCell, slotHalf, slotR);
            float sAa = max(fwidth(dSlot), 0.0009);
            float slotMask = (1.0 - smoothstep(-sAa, sAa, dSlot)) * boardMask;

            if (slotMask > 0.002) {
                vec3 slotRgb = dark
                    ? mix(uSlotColor.rgb, frostBase, 0.18)
                    : mix(uSlotColor.rgb, vec3(1.0), 0.32);
                float slotAlpha = clamp(uSlotColor.a, 0.0, 1.0) * (glass ? (dark ? 0.36 : 0.42) : 0.72);
                compositeOver(premul, outA, slotRgb, slotMask * slotAlpha);
            }
            // Ultra-faint hairline around empty cell so grid rhythm stays clear on any wallpaper
            float slotRim = (1.0 - smoothstep(0.0008, 0.0028 + sAa, abs(dSlot + 0.001))) * boardMask;
            if (slotRim > 0.002 && glass) {
                compositeOver(premul, outA, frostBase, slotRim * (dark ? 0.12 : 0.22));
            }
        }
    }

    // Caustic shockwave rings (up to 8 concurrent) directly over the stage
    for (int i = 0; i < 8; ++i) {
        vec4 rip = uRipples[i];
        if (rip.z < 0.0 || rip.z > 0.9) continue;
        float t = clamp(rip.z / 0.9, 0.0, 1.0);
        vec2 rp = vec2((rip.x * 2.0 - 1.0) * uHalfSize.x, (rip.y * 2.0 - 1.0) * uHalfSize.y);
        float d = length(vLocalXZ - rp);
        float radius = t * max(rip.w, 0.05) * 2.0;
        float w = 0.015 + t * 0.026;
        float ring1 = exp(-pow((d - radius) / w, 2.0));
        float ring2 = exp(-pow((d - radius * 0.80) / (w * 0.75), 2.0)) * 0.45;
        float fade = (1.0 - t) * (1.0 - t) * smoothstep(0.0, 0.035, t);
        vec4 rc = uRippleColors[i];
        float strength = (ring1 + ring2) * fade * rc.a * inside;
        if (strength > 0.002) {
            vec3 ripCol = clamp(rc.rgb + vec3(ring1 * fade * 0.25), 0.0, 1.0);
            compositeOver(premul, outA, ripCol, clamp(strength * 0.72, 0.0, 0.85));
        }
    }

    // Faint hairline outer glass rail border (matching Pinball's signature airy rail)
    float railLine = 1.0 - smoothstep(0.0010, 0.0032 + aa, abs(dOuter + 0.0015));
    float railGlow = exp(-dOuter * dOuter * 2400.0) * inside;
    vec3 railInk = dark
        ? mix(uAccentColor.rgb, vec3(0.86, 0.92, 1.0), 0.52)
        : mix(uAccentColor.rgb, uTrayBorderColor.rgb, 0.48);
    float railAlpha = railLine * (dark ? 0.24 : 0.22) + railGlow * (dark ? 0.045 : 0.04);
    compositeOver(premul, outA, railInk, railAlpha);

    if (outA < 0.002) discard;
    fragColor = vec4(clamp(premul / max(outA, 1e-4), 0.0, 1.0), clamp(outA, 0.0, 1.0));
}
)";

// ─── Pass 2: Single instanced draw call for sculpted 3D crystal glass tiles ──

constexpr const char* kTileVert = R"(#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 8) in vec3 aTopUvFlag;

layout(location = 2) in vec4 iPosSize;    // u, v, sizeU, sizeV
layout(location = 3) in vec4 iTransform;  // elevation, scale, cornerRadius, flipAngle
layout(location = 4) in vec4 iMaterial;   // glow, specular, glyphIndex, alpha
layout(location = 5) in vec4 iFillColor;
layout(location = 6) in vec4 iAccentColor;
layout(location = 7) in vec4 iGlyphTint;

uniform mat4 uViewProj;
uniform mat4 uBoardModel;
uniform vec2 uHalfSize;

out vec3 vNormal;
out vec3 vWorldPos;
out vec2 vTopUv;
out float vIsTop;
out float vHeightFrac;
out float vElevation;
out float vCornerRadius;
out vec4 vFillColor;
out vec4 vAccentColor;
out vec4 vGlyphTint;
out vec4 vMaterial;

mat3 flipRotation(float angle) {
    vec3 k = vec3(0.70710678, 0.0, 0.70710678);
    float c = cos(angle);
    float s = sin(angle);
    float t = 1.0 - c;
    return mat3(
        t * k.x * k.x + c,     t * k.x * k.y + s * k.z, t * k.x * k.z - s * k.y,
        t * k.x * k.y - s * k.z, t * k.y * k.y + c,     t * k.y * k.z + s * k.x,
        t * k.x * k.z + s * k.y, t * k.y * k.z - s * k.x, t * k.z * k.z + c
    );
}

void main() {
    float sc = max(iTransform.y, 0.01);
    vec2 halfExt = iPosSize.zw * uHalfSize * sc;
    float height = max(iTransform.x, 0.0035);
    vec3 local = vec3(aPos.x * 2.0 * halfExt.x, aPos.y * height, aPos.z * 2.0 * halfExt.y);

    mat3 R = flipRotation(iTransform.w);
    vec3 halfPivot = vec3(0.0, height * 0.5, 0.0);
    vec3 center = vec3((iPosSize.x * 2.0 - 1.0) * uHalfSize.x, height * 0.5, (iPosSize.y * 2.0 - 1.0) * uHalfSize.y);
    vec3 localWorld = center + R * (local - halfPivot);

    vec4 wp = uBoardModel * vec4(localWorld, 1.0);
    vec3 nLocal = normalize(vec3(aNormal.x / max(2.0 * halfExt.x, 1e-4), aNormal.y / height, aNormal.z / max(2.0 * halfExt.y, 1e-4)));
    vNormal = normalize(mat3(uBoardModel) * (R * nLocal));
    vWorldPos = wp.xyz;
    vTopUv = aTopUvFlag.xy;
    vIsTop = aTopUvFlag.z;
    vHeightFrac = aPos.y;
    vElevation = height;
    vCornerRadius = iTransform.z;
    vFillColor = iFillColor;
    vAccentColor = iAccentColor;
    vGlyphTint = iGlyphTint;
    vMaterial = iMaterial;
    gl_Position = uViewProj * wp;
}
)";

constexpr const char* kTileFrag = R"(#version 300 es
precision highp float;
in vec3 vNormal;
in vec3 vWorldPos;
in vec2 vTopUv;
in float vIsTop;
in float vHeightFrac;
in float vElevation;
in float vCornerRadius;
in vec4 vFillColor;
in vec4 vAccentColor;
in vec4 vGlyphTint;
in vec4 vMaterial;

uniform vec3 uCamPos;
uniform float uIsDark;
uniform float uIsGlass;
uniform int uHasAtlas;
uniform vec2 uAtlasGrid;
uniform sampler2D uAtlas;

out vec4 fragColor;

float sdRoundRect(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    float bodyAlpha = clamp(vMaterial.w * vFillColor.a, 0.0, 1.0);
    if (bodyAlpha < 0.003 && (uHasAtlas == 0 || vMaterial.z < 0.0)) discard;

    bool glass = uIsGlass > 0.5;
    bool dark = uIsDark > 0.5;
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 L = normalize(vec3(-0.42, 0.86, 0.36));
    vec3 H = normalize(L + V);
    float isTop = vIsTop * step(0.5, N.y);

    // Sculpted 3D prominence: flat cells stay frameless silky glass, elevated blocks catch crisp crystal bevels
    float raised = smoothstep(0.009, 0.030, vElevation);

    vec2 p = (vTopUv - 0.5) * 2.0;
    float cr = clamp(vCornerRadius, 0.05, 0.45) * 1.84;
    float sd = sdRoundRect(p, vec2(0.92), min(cr, 0.88));
    vec2 dirP = normalize(p + vec2(1e-4));
    float tlLight = max(dot(dirP, normalize(vec2(-0.70, -0.71))), 0.0);
    float brBounce = max(dot(dirP, normalize(vec2(0.70, 0.71))), 0.0);

    float bevelFace = (1.0 - vIsTop) * smoothstep(0.35, 0.92, N.y);
    float sideWall = (1.0 - vIsTop) * (1.0 - bevelFace);

    vec3 frostTint = dark
        ? mix(vec3(0.95, 0.97, 1.0), vAccentColor.rgb, 0.25)
        : vec3(1.0);
    vec3 albedo = vFillColor.rgb;
    if (glass) {
        // Preserve vibrant M3 container hues in both light and dark modes; keep directional bevels crisp
        albedo = mix(albedo, frostTint, dark ? 0.06 : 0.04);
        albedo = mix(albedo, mix(albedo, vAccentColor.rgb, 0.36), sideWall * raised * (dark ? 0.45 : 0.30));
        float dirBevel = pow(tlLight, 1.35) * 0.75 + pow(brBounce, 1.6) * 0.25;
        albedo = mix(albedo, mix(albedo, frostTint, 0.44), bevelFace * raised * dirBevel * (dark ? 0.52 : 0.58));
    } else {
        albedo = mix(albedo, mix(albedo, vAccentColor.rgb, 0.26), bevelFace * raised * 0.40);
        albedo *= mix(0.94, 1.0, smoothstep(0.0, 0.85, mix(vHeightFrac, 1.0, vIsTop)));
    }

    float keyDiff = max(dot(N, L), 0.0);
    float fillDiff = max(dot(N, normalize(vec3(0.62, 0.48, -0.45))), 0.0);
    vec3 ambient = glass
        ? mix(vec3(0.80, 0.81, 0.84), vec3(0.64, 0.68, 0.76), uIsDark)
        : mix(vec3(0.76, 0.78, 0.81), vec3(0.56, 0.59, 0.67), uIsDark);
    vec3 lighting = ambient
        + vec3(1.0, 0.99, 0.98) * keyDiff * (glass ? (dark ? 0.30 : 0.14) : (dark ? 0.34 : 0.22))
        + vec3(0.92, 0.96, 1.0) * fillDiff * (dark ? 0.12 : 0.06);

    vec3 col = albedo * lighting;

    // Soft silk dome sheen + whisper-fine directional crystal edge gleam (only on raised blocks!)
    float topSheen = clamp(0.54 - (p.x * 0.36 + p.y * 0.40), 0.0, 1.0) * vIsTop;
    if (glass) {
        col = mix(col, frostTint, topSheen * (dark ? 0.09 : 0.06) * (0.35 + 0.65 * raised));
    }

    float edgeBand = exp(-pow((sd + 0.020) / 0.022, 2.0)) * vIsTop;
    float dirRim = pow(tlLight, 1.45) * 0.85 + pow(brBounce, 1.8) * 0.28;
    float ndh = max(dot(N, H), 0.0);
    float specStrength = vMaterial.y;
    float spec = pow(ndh, 48.0) * specStrength * (glass ? 0.62 : 0.34)
        + pow(ndh, 12.0) * specStrength * (glass ? 0.14 : 0.08);
    float fres = pow(1.0 - max(dot(N, V), 0.0), 2.8);

    float bevelCatch = bevelFace * raised * pow(max(dot(N, L), 0.0), 1.6);
    col += vec3(1.0, 0.995, 0.985) * (spec * (0.35 + 0.65 * raised) + (glass ? bevelCatch * (dark ? 0.30 : 0.40) : bevelCatch * 0.12));
    col += mix(vAccentColor.rgb, vec3(1.0), 0.72) * fres * raised * (glass ? (0.14 + specStrength * 0.26) : 0.08);
    if (glass) {
        col = mix(col, frostTint, edgeBand * dirRim * raised * (dark ? 0.38 : 0.56));
    }

    float glow = max(vMaterial.x, 0.0);
    if (glow > 0.01) {
        col += (vAccentColor.rgb * 0.68 + vec3(0.32)) * glow * (0.20 + 0.44 * fres + 0.32 * edgeBand);
    }

    // Physical glass optics: raised glass walls/bevels catch subtle directional opacity without boxy outlines
    float outAlpha = bodyAlpha;
    if (glass && bodyAlpha > 0.003) {
        float opticalBoost = (bevelFace * dirRim * 0.18 + sideWall * 0.12 + edgeBand * dirRim * 0.14 + fres * 0.10)
            * raised * smoothstep(0.06, 0.35, bodyAlpha + 0.10);
        outAlpha = clamp(bodyAlpha + opticalBoost, bodyAlpha, 0.94);
    }

    // Crisp glyph from runtime-baked RGBA atlas: independent full opacity so text stays sharp over clear glass
    if (uHasAtlas == 1 && vMaterial.z >= 0.0 && isTop > 0.5) {
        float idx = floor(vMaterial.z + 0.5);
        float gridCols = max(uAtlasGrid.x, 1.0);
        float ac = mod(idx, gridCols);
        float ar = floor(idx / gridCols);
        vec2 gUv = (vTopUv - 0.5) * 1.18 + 0.5;
        float inBounds = step(0.0, gUv.x) * step(gUv.x, 1.0) * step(0.0, gUv.y) * step(gUv.y, 1.0);
        vec2 auv = (vec2(ac, ar) + clamp(gUv, 0.002, 0.998)) / max(uAtlasGrid, vec2(1.0));
        float ga = clamp(texture(uAtlas, auv).a * inBounds * vGlyphTint.a, 0.0, 1.0);
        if (ga > 0.004) {
            col = mix(col, vGlyphTint.rgb, ga);
            outAlpha = max(outAlpha, ga);
        }
    }

    if (outAlpha < 0.003) discard;
    fragColor = vec4(clamp(col, 0.0, 1.0), outAlpha);
}
)";

// ─── Pass 3: GPU spark / ember particles ─────────────────────────────────────

constexpr const char* kParticleVert = R"(#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec4 aColor;
layout(location = 2) in vec2 aMeta; // size, lifeFrac
uniform mat4 uViewProj;
uniform mat4 uBoardModel;
uniform float uViewportHeight;
out vec4 vColor;
out float vLifeFrac;
void main() {
    vec4 wp = uBoardModel * vec4(aPos, 1.0);
    vec4 clip = uViewProj * wp;
    gl_Position = clip;
    float depth = max(clip.w, 0.2);
    gl_PointSize = clamp(aMeta.x * (uViewportHeight / 1000.0) * (7.5 / depth) * (0.55 + 0.45 * (1.0 - aMeta.y)), 1.5, 128.0);
    vColor = aColor;
    vLifeFrac = aMeta.y;
}
)";

constexpr const char* kParticleFrag = R"(#version 300 es
precision highp float;
in vec4 vColor;
in float vLifeFrac;
out vec4 fragColor;
void main() {
    vec2 p = gl_PointCoord * 2.0 - 1.0;
    float r2 = dot(p, p);
    if (r2 > 1.0) discard;
    float soft = exp(-r2 * 3.6) * (1.0 - r2);
    float core = exp(-r2 * 15.0);
    float fade = 1.0 - smoothstep(0.55, 1.0, vLifeFrac);
    float a = clamp((soft * 0.78 + core * 0.65) * vColor.a * fade, 0.0, 1.0);
    if (a < 0.004) discard;
    vec3 col = mix(vColor.rgb, vec3(1.0, 0.98, 0.92), core * 0.55);
    fragColor = vec4(col, a);
}
)";

}  // namespace

GlTileStageRenderer::~GlTileStageRenderer() {
    destroy();
}

bool GlTileStageRenderer::ensureResources() {
    if (initialized_) return true;

    trayProgram_ = linkProgram(kTrayVert, kTrayFrag);
    tileProgram_ = linkProgram(kTileVert, kTileFrag);
    particleProgram_ = linkProgram(kParticleVert, kParticleFrag);
    if (!trayProgram_ || !tileProgram_ || !particleProgram_) {
        destroy();
        return false;
    }

    buildTileGeometry();
    buildTrayGeometry();
    buildParticleGeometry();
    cacheUniforms();
    initialized_ = true;
    return true;
}

void GlTileStageRenderer::buildTrayGeometry() {
    constexpr float topQuad[] = {
        0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 1.0F,
        1.0F, 0.0F, 1.0F, 1.0F, 0.0F, 1.0F,
    };
    glGenVertexArrays(1, &trayVao_);
    glGenBuffers(1, &trayVbo_);
    glBindVertexArray(trayVao_);
    glBindBuffer(GL_ARRAY_BUFFER, trayVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(topQuad), topQuad, GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glBindVertexArray(0);
}

void GlTileStageRenderer::buildTileGeometry() {
    constexpr int kPerSide = 5;
    constexpr int kRingCount = 4 * kPerSide;  // 20 perimeter points for silky rounded corners
    constexpr float kCornerR = 0.18F;         // soft squircle-glass corner radius in [-0.5..0.5]
    constexpr float kInner = 0.5F - kCornerR;
    constexpr float kTopInset = 0.945F;       // crisp jewel-like micro-chamfer (never chunky frame)

    std::vector<std::array<float, 3>> perimeter;
    perimeter.reserve(kRingCount);
    for (int c = 0; c < 4; ++c) {
        const float sx = (c == 0 || c == 3) ? 1.0F : -1.0F;
        const float sz = (c == 0 || c == 1) ? 1.0F : -1.0F;
        const float baseAngle = static_cast<float>(c) * (0.5F * kPi);
        for (int s = 0; s < kPerSide; ++s) {
            const float a = baseAngle + (static_cast<float>(s) / static_cast<float>(kPerSide)) * (0.5F * kPi);
            perimeter.push_back({sx * kInner + std::cos(a) * kCornerR, sz * kInner + std::sin(a) * kCornerR, a});
        }
    }

    // Vertex: pos(3), normal(3), topUv(2), topFlag(1) = 9 floats
    std::vector<float> verts;
    std::vector<std::uint16_t> indices;
    auto pushVertex = [&](float x, float y, float z, float nx, float ny, float nz, float topFlag) {
        verts.push_back(x);
        verts.push_back(y);
        verts.push_back(z);
        verts.push_back(nx);
        verts.push_back(ny);
        verts.push_back(nz);
        verts.push_back(x + 0.5F);
        verts.push_back(z + 0.5F);
        verts.push_back(topFlag);
    };

    // 1. Side wall: bottom ring (y=0, scale 1) -> shoulder ring (y=0.80, scale 1)
    const std::uint16_t sideBase = static_cast<std::uint16_t>(verts.size() / 9);
    for (const auto& p : perimeter) {
        const float nx = std::cos(p[2]);
        const float nz = std::sin(p[2]);
        pushVertex(p[0], 0.0F, p[1], nx, 0.0F, nz, 0.0F);
        pushVertex(p[0], 0.80F, p[1], nx, 0.0F, nz, 0.0F);
    }
    for (int i = 0; i < kRingCount; ++i) {
        const auto i0 = static_cast<std::uint16_t>(sideBase + i * 2);
        const auto i1 = static_cast<std::uint16_t>(i0 + 1);
        const auto j0 = static_cast<std::uint16_t>(sideBase + ((i + 1) % kRingCount) * 2);
        const auto j1 = static_cast<std::uint16_t>(j0 + 1);
        indices.insert(indices.end(), {i0, j0, j1, i0, j1, i1});
    }

    // 2. Chamfered bevel: shoulder ring -> crown ring (inset kTopInset, y=1)
    const std::uint16_t bevelBase = static_cast<std::uint16_t>(verts.size() / 9);
    for (const auto& p : perimeter) {
        const float nx = std::cos(p[2]);
        const float nz = std::sin(p[2]);
        // Normal of sloped bevel (dx = 0.5 - 0.43 = 0.07 per unit half-size, dy = 0.20)
        const Vec3 n = Vec3{nx * 0.20F, 0.07F, nz * 0.20F}.normalized();
        pushVertex(p[0], 0.80F, p[1], n.x, n.y, n.z, 0.0F);
        pushVertex(p[0] * kTopInset, 1.0F, p[1] * kTopInset, n.x, n.y, n.z, 0.0F);
    }
    for (int i = 0; i < kRingCount; ++i) {
        const auto i0 = static_cast<std::uint16_t>(bevelBase + i * 2);
        const auto i1 = static_cast<std::uint16_t>(i0 + 1);
        const auto j0 = static_cast<std::uint16_t>(bevelBase + ((i + 1) % kRingCount) * 2);
        const auto j1 = static_cast<std::uint16_t>(j0 + 1);
        indices.insert(indices.end(), {i0, j0, j1, i0, j1, i1});
    }

    // 3. Top crown fan (pure up normal for crisp glyph projection)
    const std::uint16_t centerIdx = static_cast<std::uint16_t>(verts.size() / 9);
    pushVertex(0.0F, 1.0F, 0.0F, 0.0F, 1.0F, 0.0F, 1.0F);
    const std::uint16_t topRingBase = static_cast<std::uint16_t>(verts.size() / 9);
    for (const auto& p : perimeter) {
        pushVertex(p[0] * kTopInset, 1.0F, p[1] * kTopInset, 0.0F, 1.0F, 0.0F, 1.0F);
    }
    for (int i = 0; i < kRingCount; ++i) {
        const auto a = static_cast<std::uint16_t>(topRingBase + i);
        const auto b = static_cast<std::uint16_t>(topRingBase + ((i + 1) % kRingCount));
        indices.insert(indices.end(), {centerIdx, a, b});
    }

    tileIndexCount_ = static_cast<GLsizei>(indices.size());
    glGenVertexArrays(1, &tileVao_);
    glGenBuffers(1, &tileVbo_);
    glGenBuffers(1, &tileIbo_);
    glGenBuffers(1, &instanceVbo_);

    glBindVertexArray(tileVao_);
    glBindBuffer(GL_ARRAY_BUFFER, tileVbo_);
    glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(verts.size() * sizeof(float)), verts.data(), GL_STATIC_DRAW);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, tileIbo_);
    glBufferData(GL_ELEMENT_ARRAY_BUFFER, static_cast<GLsizeiptr>(indices.size() * sizeof(std::uint16_t)), indices.data(), GL_STATIC_DRAW);

    const GLsizei vStride = 9 * sizeof(float);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, vStride, nullptr);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<void*>(3 * sizeof(float)));
    glEnableVertexAttribArray(8);
    glVertexAttribPointer(8, 3, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<void*>(6 * sizeof(float)));

    glBindBuffer(GL_ARRAY_BUFFER, instanceVbo_);
    const GLsizei iStride = 24 * sizeof(float);
    for (int loc = 2; loc <= 7; ++loc) {
        const auto offset = static_cast<std::size_t>(loc - 2) * 4U * sizeof(float);
        glEnableVertexAttribArray(loc);
        glVertexAttribPointer(loc, 4, GL_FLOAT, GL_FALSE, iStride, reinterpret_cast<void*>(offset));
        glVertexAttribDivisor(loc, 1);
    }
    glBindVertexArray(0);
}

void GlTileStageRenderer::buildParticleGeometry() {
    glGenVertexArrays(1, &particleVao_);
    glGenBuffers(1, &particleVbo_);
    glBindVertexArray(particleVao_);
    glBindBuffer(GL_ARRAY_BUFFER, particleVbo_);
    const GLsizei stride = 9 * sizeof(float);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, stride, nullptr);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 4, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(3 * sizeof(float)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 2, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(7 * sizeof(float)));
    glBindVertexArray(0);
}

void GlTileStageRenderer::cacheUniforms() {
    trayU_.viewProj = glGetUniformLocation(trayProgram_, "uViewProj");
    trayU_.boardModel = glGetUniformLocation(trayProgram_, "uBoardModel");
    trayU_.trayHalf = glGetUniformLocation(trayProgram_, "uTrayHalf");
    trayU_.halfSize = glGetUniformLocation(trayProgram_, "uHalfSize");
    trayU_.trayRadius = glGetUniformLocation(trayProgram_, "uTrayRadius");
    trayU_.gridCount = glGetUniformLocation(trayProgram_, "uGridCount");
    trayU_.trayStyle = glGetUniformLocation(trayProgram_, "uTrayStyle");
    trayU_.time = glGetUniformLocation(trayProgram_, "uTime");
    trayU_.isDark = glGetUniformLocation(trayProgram_, "uIsDark");
    trayU_.isGlass = glGetUniformLocation(trayProgram_, "uIsGlass");
    trayU_.camPos = glGetUniformLocation(trayProgram_, "uCamPos");
    trayU_.trayColor = glGetUniformLocation(trayProgram_, "uTrayColor");
    trayU_.trayBorderColor = glGetUniformLocation(trayProgram_, "uTrayBorderColor");
    trayU_.slotColor = glGetUniformLocation(trayProgram_, "uSlotColor");
    trayU_.gridLineColor = glGetUniformLocation(trayProgram_, "uGridLineColor");
    trayU_.accentColor = glGetUniformLocation(trayProgram_, "uAccentColor");
    trayU_.ripples = glGetUniformLocation(trayProgram_, "uRipples[0]");
    trayU_.rippleColors = glGetUniformLocation(trayProgram_, "uRippleColors[0]");

    tileU_.viewProj = glGetUniformLocation(tileProgram_, "uViewProj");
    tileU_.boardModel = glGetUniformLocation(tileProgram_, "uBoardModel");
    tileU_.halfSize = glGetUniformLocation(tileProgram_, "uHalfSize");
    tileU_.camPos = glGetUniformLocation(tileProgram_, "uCamPos");
    tileU_.isDark = glGetUniformLocation(tileProgram_, "uIsDark");
    tileU_.isGlass = glGetUniformLocation(tileProgram_, "uIsGlass");
    tileU_.hasAtlas = glGetUniformLocation(tileProgram_, "uHasAtlas");
    tileU_.atlasGrid = glGetUniformLocation(tileProgram_, "uAtlasGrid");
    tileU_.atlas = glGetUniformLocation(tileProgram_, "uAtlas");

    particleU_.viewProj = glGetUniformLocation(particleProgram_, "uViewProj");
    particleU_.boardModel = glGetUniformLocation(particleProgram_, "uBoardModel");
    particleU_.viewportHeight = glGetUniformLocation(particleProgram_, "uViewportHeight");
}

void GlTileStageRenderer::ensureAtlasTexture(const TileStage3DScene& scene) {
    if (scene.atlasRevision == uploadedAtlasRev_ || scene.atlasWidth <= 0 || scene.atlasHeight <= 0 || scene.atlasRgba.empty()) {
        return;
    }
    if (!atlasTex_) {
        glGenTextures(1, &atlasTex_);
    }
    glBindTexture(GL_TEXTURE_2D, atlasTex_);
    // GL_LINEAR without mipmaps prevents glyph cells from bleeding into neighboring cells
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glTexImage2D(
        GL_TEXTURE_2D, 0, GL_RGBA8,
        scene.atlasWidth, scene.atlasHeight, 0,
        GL_RGBA, GL_UNSIGNED_BYTE, scene.atlasRgba.data()
    );
    glBindTexture(GL_TEXTURE_2D, 0);
    uploadedAtlasRev_ = scene.atlasRevision;
    atlasWidth_ = scene.atlasWidth;
    atlasHeight_ = scene.atlasHeight;
}

void GlTileStageRenderer::draw(const TileStage3DScene& scene, GLuint targetFbo, int width, int height) {
    if (width <= 0 || height <= 0) return;
    if (!ensureResources()) return;
    ensureAtlasTexture(scene);

    glBindFramebuffer(GL_FRAMEBUFFER, targetFbo);
    glViewport(0, 0, width, height);
    glEnable(GL_DEPTH_TEST);
    glDepthFunc(GL_LEQUAL);
    glDepthMask(GL_TRUE);
    glClear(GL_DEPTH_BUFFER_BIT);
    glDisable(GL_CULL_FACE);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    glActiveTexture(GL_TEXTURE0);

    const float aspect = static_cast<float>(width) / static_cast<float>(height);
    Vec3 camPos{};
    const Mat4 viewProj = buildTileStageCamera(scene, aspect, camPos);
    const Mat4 boardModel = buildBoardModel(scene);
    const float halfW = scene.boardAspect;
    const float halfH = 1.0F;
    const float trayPadScale = 1.0F + std::max(scene.trayPadding, 0.0F) * 2.0F;
    const float trayHalfX = halfW * trayPadScale;
    const float trayHalfZ = halfH * trayPadScale;
    const float trayRadius = std::max(scene.trayCornerRadius, 0.02F);

    // ── 1. Transparent direct-on-wallpaper stage plane (faint outer rail + empty slots + ripples) ──
    glDepthMask(GL_FALSE);
    glDisable(GL_CULL_FACE);
    glUseProgram(trayProgram_);
    glUniformMatrix4fv(trayU_.viewProj, 1, GL_FALSE, viewProj.m.data());
    glUniformMatrix4fv(trayU_.boardModel, 1, GL_FALSE, boardModel.m.data());
    glUniform2f(trayU_.trayHalf, trayHalfX, trayHalfZ);
    glUniform2f(trayU_.halfSize, halfW, halfH);
    glUniform1f(trayU_.trayRadius, trayRadius);
    glUniform2f(trayU_.gridCount, static_cast<float>(std::max(scene.cols, 1)), static_cast<float>(std::max(scene.rows, 1)));
    glUniform1i(trayU_.trayStyle, scene.trayStyle);
    glUniform1f(trayU_.time, scene.time);
    glUniform1f(trayU_.isDark, scene.isDarkTheme);
    glUniform1f(trayU_.isGlass, scene.isGlassTheme);
    glUniform3f(trayU_.camPos, camPos.x, camPos.y, camPos.z);
    glUniform4fv(trayU_.trayColor, 1, scene.trayColor.data());
    glUniform4fv(trayU_.trayBorderColor, 1, scene.trayBorderColor.data());
    glUniform4fv(trayU_.slotColor, 1, scene.slotColor.data());
    glUniform4fv(trayU_.gridLineColor, 1, scene.gridLineColor.data());
    glUniform4fv(trayU_.accentColor, 1, scene.accentColor.data());

    float ripData[TileStage3DScene::kMaxRipples * 4]{};
    float ripColData[TileStage3DScene::kMaxRipples * 4]{};
    for (std::size_t i = 0; i < TileStage3DScene::kMaxRipples; ++i) {
        const auto& r = scene.ripples[i];
        ripData[i * 4 + 0] = r.u;
        ripData[i * 4 + 1] = r.v;
        ripData[i * 4 + 2] = r.ageSeconds;
        ripData[i * 4 + 3] = r.maxRadius;
        for (int k = 0; k < 4; ++k) ripColData[i * 4 + k] = r.color[k];
    }
    glUniform4fv(trayU_.ripples, static_cast<GLsizei>(TileStage3DScene::kMaxRipples), ripData);
    glUniform4fv(trayU_.rippleColors, static_cast<GLsizei>(TileStage3DScene::kMaxRipples), ripColData);
    glBindVertexArray(trayVao_);
    glDrawArrays(GL_TRIANGLES, 0, 6);
    glDepthMask(GL_TRUE);

    // ── 2. Soft contact shadows + single instanced draw call for all tiles ──
    const std::size_t tileCount = std::min(scene.tiles.size(), TileStage3DScene::kMaxTiles);
    if (tileCount > 0) {
        instanceScratch_.resize(tileCount * 24U);
        for (std::size_t i = 0; i < tileCount; ++i) {
            const auto& t = scene.tiles[i];
            float* dst = instanceScratch_.data() + i * 24U;
            dst[0] = t.u;
            dst[1] = t.v;
            dst[2] = t.sizeU;
            dst[3] = t.sizeV;
            dst[4] = t.elevation;
            dst[5] = t.scale;
            dst[6] = t.cornerRadius;
            dst[7] = t.flipAngle;
            dst[8] = t.glow;
            dst[9] = t.specular;
            dst[10] = t.glyphIndex;
            dst[11] = t.alpha;
            for (int k = 0; k < 4; ++k) dst[12 + k] = t.fillColor[k];
            for (int k = 0; k < 4; ++k) dst[16 + k] = t.accentColor[k];
            for (int k = 0; k < 4; ++k) dst[20 + k] = t.glyphTint[k];
        }

        glBindBuffer(GL_ARRAY_BUFFER, instanceVbo_);
        const GLsizeiptr bytes = static_cast<GLsizeiptr>(instanceScratch_.size() * sizeof(float));
        if (static_cast<std::size_t>(bytes) > instanceCapacity_) {
            instanceCapacity_ = instanceScratch_.size();
            glBufferData(GL_ARRAY_BUFFER, bytes, instanceScratch_.data(), GL_DYNAMIC_DRAW);
        } else {
            glBufferSubData(GL_ARRAY_BUFFER, 0, bytes, instanceScratch_.data());
        }

        const bool hasAtlas = (atlasTex_ != 0 && atlasWidth_ > 0);
        glEnable(GL_CULL_FACE);
        glCullFace(GL_BACK);
        glFrontFace(GL_CW);
        glUseProgram(tileProgram_);
        glUniformMatrix4fv(tileU_.viewProj, 1, GL_FALSE, viewProj.m.data());
        glUniformMatrix4fv(tileU_.boardModel, 1, GL_FALSE, boardModel.m.data());
        glUniform2f(tileU_.halfSize, halfW, halfH);
        glUniform3f(tileU_.camPos, camPos.x, camPos.y, camPos.z);
        glUniform1f(tileU_.isDark, scene.isDarkTheme);
        glUniform1f(tileU_.isGlass, scene.isGlassTheme);
        glUniform1i(tileU_.hasAtlas, hasAtlas ? 1 : 0);
        glUniform2f(tileU_.atlasGrid, static_cast<float>(std::max(scene.atlasCols, 1)), static_cast<float>(std::max(scene.atlasRows, 1)));
        if (hasAtlas) {
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, atlasTex_);
            glUniform1i(tileU_.atlas, 0);
        }
        glBindVertexArray(tileVao_);
        glDrawElementsInstanced(GL_TRIANGLES, tileIndexCount_, GL_UNSIGNED_SHORT, nullptr, static_cast<GLsizei>(tileCount));
        glDisable(GL_CULL_FACE);
        glFrontFace(GL_CCW);
    }

    // ── 3. GPU spark / ember particles ──
    const std::size_t particleCount = std::min(scene.particles.size(), TileStage3DScene::kMaxParticles);
    if (particleCount > 0) {
        particleScratch_.resize(particleCount * 9U);
        for (std::size_t i = 0; i < particleCount; ++i) {
            const auto& p = scene.particles[i];
            float* dst = particleScratch_.data() + i * 9U;
            dst[0] = p.x;
            dst[1] = p.y;
            dst[2] = p.z;
            dst[3] = p.color[0];
            dst[4] = p.color[1];
            dst[5] = p.color[2];
            dst[6] = p.color[3];
            dst[7] = p.size;
            dst[8] = p.maxLife > 1e-4F ? std::clamp(p.life / p.maxLife, 0.0F, 1.0F) : 1.0F;
        }
        glDepthMask(GL_FALSE);
        glUseProgram(particleProgram_);
        glUniformMatrix4fv(particleU_.viewProj, 1, GL_FALSE, viewProj.m.data());
        glUniformMatrix4fv(particleU_.boardModel, 1, GL_FALSE, boardModel.m.data());
        glUniform1f(particleU_.viewportHeight, static_cast<float>(height));
        glBindVertexArray(particleVao_);
        glBindBuffer(GL_ARRAY_BUFFER, particleVbo_);
        const GLsizeiptr pBytes = static_cast<GLsizeiptr>(particleScratch_.size() * sizeof(float));
        if (static_cast<std::size_t>(pBytes) > particleCapacity_) {
            particleCapacity_ = particleScratch_.size();
            glBufferData(GL_ARRAY_BUFFER, pBytes, particleScratch_.data(), GL_DYNAMIC_DRAW);
        } else {
            glBufferSubData(GL_ARRAY_BUFFER, 0, pBytes, particleScratch_.data());
        }
        glDrawArrays(GL_POINTS, 0, static_cast<GLsizei>(particleCount));
        glDepthMask(GL_TRUE);
    }

    // Clean GL state restoration
    glBindVertexArray(0);
    glUseProgram(0);
    glBindBuffer(GL_ARRAY_BUFFER, 0);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, 0);
    glDepthMask(GL_TRUE);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlTileStageRenderer::destroy() {
    if (trayProgram_) glDeleteProgram(trayProgram_);
    if (tileProgram_) glDeleteProgram(tileProgram_);
    if (particleProgram_) glDeleteProgram(particleProgram_);
    if (trayVao_) glDeleteVertexArrays(1, &trayVao_);
    if (trayVbo_) glDeleteBuffers(1, &trayVbo_);
    if (tileVao_) glDeleteVertexArrays(1, &tileVao_);
    if (tileVbo_) glDeleteBuffers(1, &tileVbo_);
    if (tileIbo_) glDeleteBuffers(1, &tileIbo_);
    if (instanceVbo_) glDeleteBuffers(1, &instanceVbo_);
    if (particleVao_) glDeleteVertexArrays(1, &particleVao_);
    if (particleVbo_) glDeleteBuffers(1, &particleVbo_);
    if (atlasTex_) glDeleteTextures(1, &atlasTex_);

    trayProgram_ = tileProgram_ = particleProgram_ = 0;
    trayVao_ = trayVbo_ = 0;
    tileVao_ = tileVbo_ = tileIbo_ = instanceVbo_ = 0;
    particleVao_ = particleVbo_ = 0;
    atlasTex_ = 0;
    tileIndexCount_ = 0;
    instanceCapacity_ = 0;
    particleCapacity_ = 0;
    uploadedAtlasRev_ = 0;
    atlasWidth_ = 0;
    atlasHeight_ = 0;
    instanceScratch_.clear();
    particleScratch_.clear();
    initialized_ = false;
}

}  // namespace onebox::android
