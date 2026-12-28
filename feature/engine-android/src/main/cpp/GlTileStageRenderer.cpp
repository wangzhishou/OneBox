#include "GlTileStageRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstddef>
#include <cstdint>
#include <numeric>
#include <vector>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxTileStage3D";
constexpr float kPi = 3.14159265358979323846F;
constexpr float kDegToRad = kPi / 180.0F;
constexpr float kFovDeg = 34.0F;
constexpr float kMargin = 1.06F;
constexpr float kTrayThickness = 0.125F;
constexpr GLenum kGlTextureMaxAnisotropyExt = 0x84FE;
constexpr GLenum kGlMaxTextureMaxAnisotropyExt = 0x84FF;

struct SlabVertex {
    float sx, sz;        // corner sign (±1, ±1) or (0, 0) for center
    float ax, az;        // outward corner arc normal (cos a, sin a) or (0, 0) for center
    float localY;        // 0.0 (top) or -kTrayThickness (bottom)
    float nx, ny, nz;    // strict split face normal
    float faceType;      // 0.0 = top, 1.0 = side, 2.0 = bottom
};

struct TileVertex {
    float sx, sz;        // corner sign (±1, ±1) or (0, 0) for center
    float ax, az;        // outward corner arc normal (cos a, sin a) or (0, 0) for center
    float yFrac;         // 1.0 (top) or 0.0 (bottom)
    float nx, ny, nz;    // strict split face normal
    float faceType;      // 0.0 = top, 1.0 = side, 2.0 = bottom
};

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

// ─── Pass 0: 悬浮彩色透光焦散与柔和托底（3D/2.5D 显示，2D 自动隐藏，零脏灰黑圈） ──

constexpr const char* kBoardCausticVert = R"(#version 300 es
precision highp float;
layout(location = 0) in vec2 aCorner; // -1..+1

uniform mat4 uViewProj;
uniform mat4 uBoardModel;
uniform vec2 uTrayHalf;
uniform float uDepthFactor;
uniform vec2 uImpulseTilt;

out vec2 vLocalXZ;
out vec2 vQuadNorm;

void main() {
    float d = clamp(uDepthFactor, 0.0, 1.0);
    vec2 pad = vec2(0.068) * d;
    vec2 localXZ = aCorner * (uTrayHalf + pad);
    // Offset subtly away from key light (-0.34, +1.15, +0.44) -> slight +X and -Z shift
    // Shifting slightly toward -Z keeps the caustic cleanly inside the bottom viewport edge.
    vec2 lightShift = vec2(0.026 - uImpulseTilt.x * 0.045, -0.024 - uImpulseTilt.y * 0.045) * d;
    float floorY = -(0.125 + 0.018) * mix(0.10, 1.0, d);
    vec4 wp = uBoardModel * vec4(localXZ.x + lightShift.x, floorY, localXZ.y + lightShift.y, 1.0);
    vLocalXZ = localXZ;
    vQuadNorm = aCorner;
    gl_Position = uViewProj * wp;
}
)";

constexpr const char* kBoardCausticFrag = R"(#version 300 es
precision highp float;
in vec2 vLocalXZ;
in vec2 vQuadNorm;
out vec4 fragColor;

uniform vec2 uTrayHalf;
uniform float uTrayRadius;
uniform float uDepthFactor;
uniform float uIsDark;
uniform float uIsGlass;
uniform vec4 uTrayColor;
uniform vec4 uAccentColor;

float sdRoundRect(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

vec3 saturateColor(vec3 col, float amount) {
    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), col, amount), 0.0, 1.0);
}

void main() {
    float d = clamp(uDepthFactor, 0.0, 1.0);
    if (d < 0.04) discard;

    float r = min(uTrayRadius, min(uTrayHalf.x, uTrayHalf.y) * 0.45);
    float sdf = sdRoundRect(vLocalXZ, uTrayHalf, r);
    // Smooth quad-boundary feather guarantees zero clipping edges
    float edgeFade = 1.0 - smoothstep(0.84, 1.0, max(abs(vQuadNorm.x), abs(vQuadNorm.y)));
    if (edgeFade < 0.002) discard;

    bool glass = uIsGlass > 0.5;
    bool dark = uIsDark > 0.5;
    vec3 themeTint = saturateColor(mix(uTrayColor.rgb, uAccentColor.rgb, 0.62), 1.32);

    if (glass) {
        // Stained-glass colored light pool + crisp caustic rim + airy tinted elevation cushion
        float insideBody = 1.0 - smoothstep(-0.04, 0.055, sdf);
        float rimCaustic = exp(-pow((sdf + 0.004) / 0.030, 2.0));
        float softCushion = (1.0 - smoothstep(-0.02, 0.062, sdf)) * smoothstep(-0.18, 0.015, sdf);

        vec3 cushionTint = dark
            ? mix(vec3(0.01, 0.016, 0.032), themeTint * 0.34, 0.48)
            : mix(themeTint * 0.72, uAccentColor.rgb * 0.58, 0.42);
        vec3 glowTint = dark
            ? mix(themeTint, vec3(1.0), 0.22)
            : mix(themeTint, vec3(1.0), 0.14);

        float cA = softCushion * (dark ? 0.20 : 0.11) * d * edgeFade;
        float gA = (insideBody * 0.11 + rimCaustic * 0.17) * (dark ? 1.24 : 1.12) * d * edgeFade;

        float outAlpha = clamp(cA + gA * (1.0 - cA), 0.0, 0.34);
        if (outAlpha < 0.003) discard;

        vec3 premul = cushionTint * cA + glowTint * gA * (1.0 - cA);
        premul = min(clamp(premul, 0.0, 1.0), vec3(outAlpha));
        fragColor = vec4(premul, outAlpha);
    } else {
        // Clean tinted elevation cushion in non-glass mode
        float softShadow = 1.0 - smoothstep(-0.02, 0.062, sdf);
        float a = softShadow * (dark ? 0.24 : 0.12) * d * edgeFade;
        if (a < 0.003) discard;
        vec3 col = mix(vec3(0.06, 0.07, 0.10), themeTint * 0.40, 0.32);
        fragColor = vec4(col * a, a);
    }
}
)";

// ─── Pass 1 & 2: 单层闭合 90° 直壁晶体底座（独立分法线 + 双 Pass 透射 + 解析 V 型凹槽） ──

constexpr const char* kTrayVert = R"(#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec2 aCornerSign;
layout(location = 1) in vec2 aArcNormal;
layout(location = 2) in float aLocalY;
layout(location = 3) in vec3 aNormal;
layout(location = 4) in float aFaceType; // 0=top, 1=side, 2=bottom

uniform mat4 uViewProj;
uniform mat4 uBoardModel;
uniform vec2 uTrayHalf;
uniform vec2 uHalfSize;
uniform float uTrayRadius;
uniform float uDepthFactor;

out vec2 vLocalXZ;
out vec2 vBoardUv;
out vec3 vWorldPos;
out vec3 vWorldNormal;
out float vUnscaledY;
out float vFaceType;

void main() {
    float depth = clamp(uDepthFactor, 0.0, 1.0);
    float yScale = mix(0.03, 1.0, depth);
    float r = min(uTrayRadius, min(uTrayHalf.x, uTrayHalf.y) * 0.45);
    vec2 inner = max(uTrayHalf - vec2(r), vec2(0.005));
    vec2 xz = aCornerSign * inner + aArcNormal * r;
    vec3 localPos = vec3(xz.x, aLocalY * yScale, xz.y);
    vec4 wp = uBoardModel * vec4(localPos, 1.0);

    vLocalXZ = xz;
    vBoardUv = xz / (2.0 * max(uHalfSize, vec2(1e-4))) + 0.5;
    vWorldPos = wp.xyz;
    vWorldNormal = normalize(mat3(uBoardModel) * aNormal);
    vUnscaledY = aLocalY;
    vFaceType = aFaceType;
    gl_Position = uViewProj * wp;
}
)";

constexpr const char* kTrayFrag = R"(#version 300 es
precision highp float;
precision highp int;
in vec2 vLocalXZ;
in vec2 vBoardUv;
in vec3 vWorldPos;
in vec3 vWorldNormal;
in float vUnscaledY;
in float vFaceType;

out vec4 fragColor;

uniform vec2 uTrayHalf;
uniform vec2 uHalfSize;
uniform float uTrayRadius;
uniform vec2 uGridCount;
uniform int uTrayStyle;
uniform float uDepthFactor;
uniform float uTiltRad;
uniform vec2 uImpulseTilt;
uniform int uPassMode;       // 0=front surface, 1=back interior crystal pass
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

vec3 saturateColor(vec3 col, float amount) {
    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), col, amount), 0.0, 1.0);
}

// 晶体底座纯色主体配方（严格沿用当前主题色 + 轻微饱和度补偿，正反双 Pass 共用）
void evaluateGlassTrayBase(vec2 uv, out vec3 bodyCol, out vec3 jewelCol, out float baseAlpha) {
    bool dark = uIsDark > 0.5;
    float depth = clamp(uDepthFactor, 0.0, 1.0);
    float grad = clamp(uv.x * 0.36 + uv.y * 0.64, 0.0, 1.0);
    vec3 themed = mix(uTrayColor.rgb, uAccentColor.rgb, dark ? 0.22 : 0.16);
    vec3 subtleVar = mix(themed, mix(uTrayColor.rgb, uTrayBorderColor.rgb, 0.32), grad * 0.22);
    bodyCol = saturateColor(subtleVar, dark ? 1.16 : 1.22);
    jewelCol = saturateColor(mix(bodyCol, uAccentColor.rgb, dark ? 0.26 : 0.22), 1.28);
    baseAlpha = mix(0.41, 0.35, depth);
}

void main() {
    float depth = clamp(uDepthFactor, 0.0, 1.0);
    bool isSide = (vFaceType > 0.5 && vFaceType < 1.5);
    bool isBottom = (vFaceType >= 1.5);
    bool glass = uIsGlass > 0.5;
    bool dark = uIsDark > 0.5;

    vec3 N = normalize(vWorldNormal);
    if (uPassMode == 1) {
        N = -N;
    }
    vec3 V = normalize(uCamPos - vWorldPos);

    float r = min(uTrayRadius, min(uTrayHalf.x, uTrayHalf.y) * 0.45);
    float slabSdf = sdRoundRect(vLocalXZ, uTrayHalf, r);

    // ─── Pass 1: 晶体底座背面透射（GL_FRONT 剔除，画远侧内壁与透光平底，绝不采样文字/线条） ──
    if (uPassMode == 1) {
        if (!glass || depth < 0.04) discard;
        vec3 bodyCol;
        vec3 jewelCol;
        float unusedA;
        evaluateGlassTrayBase(vBoardUv, bodyCol, jewelCol, unusedA);

        float ndotvIn = max(dot(N, V), 0.0);
        float tirRim = pow(1.0 - ndotvIn, 1.8);
        if (isSide) {
            float vNormIn = clamp((vUnscaledY + 0.125) / 0.125, 0.0, 1.0);
            float botEdge = exp(-pow(vNormIn / 0.070, 2.0));
            vec3 innerWallCol = mix(jewelCol * 0.90, mix(jewelCol, vec3(1.0), 0.60), tirRim * 0.35 + botEdge * 0.46);
            float outAlpha = mix(0.24, 0.46, clamp(tirRim * 0.65 + botEdge * 0.40, 0.0, 1.0));
            fragColor = vec4(clamp(innerWallCol, 0.0, 1.0) * outAlpha, outAlpha);
            return;
        } else {
            // 透光平底板 + 锐利 90° 底缘轮廓
            float bottomEdge = exp(-pow(max(-slabSdf, 0.0) / 0.016, 2.0));
            vec3 baseTint = mix(bodyCol, mix(jewelCol, vec3(1.0), 0.56), bottomEdge * 0.58);
            float outAlpha = mix(0.08, 0.34, bottomEdge) * (dark ? 1.16 : 1.0);
            fragColor = vec4(clamp(baseTint, 0.0, 1.0) * outAlpha, outAlpha);
            return;
        }
    }

    // ─── Pass 2: 正面可见表面（GL_BACK 剔除） ─────────────────────────────────
    vec3 keyDir = normalize(vec3(-0.34 + uImpulseTilt.x * 0.35, 1.15, 0.44 + uImpulseTilt.y * 0.35));
    vec3 rimDir = normalize(vec3(0.60, 0.72, -0.56));
    vec3 Hkey = normalize(keyDir + V);
    vec3 Hrim = normalize(rimDir + V);

    if (glass) {
        vec3 bodyCol;
        vec3 jewelCol;
        float baseGlassAlpha;
        evaluateGlassTrayBase(vBoardUv, bodyCol, jewelCol, baseGlassAlpha);

        if (isSide || isBottom) {
            // 单层笔直 90° 晶体侧壁（y: 0.0 -> -0.125），顶缘与底缘极细锐利白色高光线
            float vNorm = clamp((vUnscaledY + 0.125) / 0.125, 0.0, 1.0);
            float topEdge = exp(-pow((1.0 - vNorm) / 0.065, 2.0));
            float botEdge = exp(-pow(vNorm / 0.075, 2.0));
            vec3 albedo = jewelCol * mix(dark ? 0.82 : 0.88, 1.00, smoothstep(0.0, 0.90, vNorm));
            albedo = mix(albedo, mix(jewelCol, vec3(1.0), 0.72), botEdge * (dark ? 0.48 : 0.66));
            albedo = mix(albedo, vec3(1.0), topEdge * (dark ? 0.54 : 0.78));

            float ndotv = max(dot(N, V), 0.0);
            float keyDiff = max(dot(N, keyDir), 0.0);
            float rimDiff = max(dot(N, rimDir), 0.0);
            float lightFactor = mix(dark ? 0.64 : 0.74, 1.08, keyDiff * 0.76 + rimDiff * 0.24);
            float specBroad = pow(max(dot(N, Hkey), 0.0), 46.0) * 0.42;
            float specClear = pow(max(dot(N, Hkey), 0.0), 210.0) * 1.08;
            float specRim = pow(max(dot(N, Hrim), 0.0), 82.0) * 0.52;
            float fresnel = pow(1.0 - ndotv, 2.5);
            float totalSpec = (specBroad * 0.55 + specClear * 0.85 + specRim * 0.45) * 0.86;
            float totalFresnel = fresnel * 0.52;

            vec3 rimTint = mix(vec3(1.0), mix(uAccentColor.rgb, albedo, 0.5), 0.26);
            vec3 color = albedo * lightFactor + vec3(1.0) * totalSpec + rimTint * totalFresnel;

            float outAlpha = mix(0.50, 0.64, 1.0 - vNorm * 0.22) + (topEdge + botEdge) * 0.14;
            float reflLift = clamp((totalSpec * 0.66 + totalFresnel * 0.56) * depth, 0.0, 0.40);
            outAlpha = clamp(outAlpha + reflLift * (1.0 - outAlpha), 0.0, 0.96);

            vec3 clamped = clamp(color, 0.0, 1.0);
            fragColor = vec4(clamped * outAlpha, outAlpha);
            return;
        }

        // ─── 晶体底座纯平顶面：90° 外缘高光 + 解析 V 型凹槽分界线 + 双带斜向天光 ──
        vec3 albedo = bodyCol;
        float outAlpha = baseGlassAlpha;
        float grooveHighlight = 0.0;
        vec2 uv = vBoardUv;
        vec2 colsRows = max(uGridCount, vec2(1.0));

        // 1. 90° 顶缘极细锐利白色高光线（全视角清晰勾勒直壁棱角）
        float outerEdge = exp(-pow(max(-slabSdf, 0.0) / 0.0085, 2.0));
        grooveHighlight = max(grooveHighlight, outerEdge * (dark ? 0.62 : 0.84) * mix(0.60, 1.0, depth));

        // 2. 按舞台类型精雕解析式 V 型凹槽模块分界线与内嵌接缝
        float inBoard = step(-0.006, uv.x) * step(uv.x, 1.006) * step(-0.006, uv.y) * step(uv.y, 1.006);
        if (inBoard > 0.5) {
            if (uTrayStyle == 1) {
                // 数独 9×9：3×3 宫格解析式 V 型凹槽分界线 + 柔和交替宫格晶域
                const float kPalaceGap = 0.016;
                float palaceSpan = (1.0 - 2.0 * kPalaceGap) / 3.0;
                float stepP = palaceSpan + kPalaceGap;
                float px = clamp(floor((uv.x + kPalaceGap * 0.5) / stepP), 0.0, 2.0);
                float py = clamp(floor((uv.y + kPalaceGap * 0.5) / stepP), 0.0, 2.0);
                vec2 pCenterUv = vec2(px, py) * stepP + vec2(palaceSpan * 0.5);
                vec2 pLocal = (uv - pCenterUv) * 2.0 * uHalfSize;
                vec2 pHalf = vec2(palaceSpan * 0.5) * 2.0 * uHalfSize;
                float pRadius = min(pHalf.x, pHalf.y) * 0.11;
                float dPalace = sdRoundRect(pLocal, pHalf, pRadius);
                float pAa = max(fwidth(dPalace), 0.0012);
                float palaceMask = 1.0 - smoothstep(-pAa, pAa, dPalace);
                float altPalace = mod(px + py, 2.0);

                // 交替宫格微调晶透色阶，强化九宫视觉韵律
                vec3 altTint = saturateColor(mix(uSlotColor.rgb, uAccentColor.rgb, 0.24), dark ? 1.18 : 1.24);
                albedo = mix(albedo, altTint, palaceMask * altPalace * (dark ? 0.26 : 0.30));
                outAlpha += palaceMask * altPalace * 0.04;

                // 3×3 宫格分界通道解析式 V 型凹槽（2 条横槽 + 2 条纵槽）
                float div1 = palaceSpan + kPalaceGap * 0.5;
                float div2 = 1.0 - div1;
                float sX1 = uv.x - div1;
                float sX2 = uv.x - div2;
                float sY1 = uv.y - div1;
                float sY2 = uv.y - div2;
                float signedX = (abs(sX1) < abs(sX2)) ? sX1 : sX2;
                float signedY = (abs(sY1) < abs(sY2)) ? sY1 : sY2;
                float gw = max(kPalaceGap * 0.85, max(fwidth(uv.x), 0.0014) * 3.0);

                if (abs(signedX) < gw) {
                    float vMask = 1.0 - smoothstep(gw * 0.62, gw, abs(signedX));
                    float sSign = smoothstep(-gw * 0.16, gw * 0.16, signedX) * 2.0 - 1.0;
                    N = normalize(N + vec3(sSign * vMask * 0.46 * mix(0.45, 1.0, depth), 0.0, 0.0));
                    float edgeCrisp = exp(-pow((abs(signedX) - gw * 0.72) / max(gw * 0.22, 0.0022), 2.0));
                    grooveHighlight = max(grooveHighlight, edgeCrisp * (dark ? 0.44 : 0.56) * mix(0.55, 1.0, depth));
                }
                if (abs(signedY) < gw) {
                    float vMask = 1.0 - smoothstep(gw * 0.62, gw, abs(signedY));
                    float sSign = smoothstep(-gw * 0.16, gw * 0.16, signedY) * 2.0 - 1.0;
                    N = normalize(N + vec3(0.0, 0.0, sSign * vMask * 0.46 * mix(0.45, 1.0, depth)));
                    float edgeCrisp = exp(-pow((abs(signedY) - gw * 0.72) / max(gw * 0.22, 0.0022), 2.0));
                    grooveHighlight = max(grooveHighlight, edgeCrisp * (dark ? 0.44 : 0.56) * mix(0.55, 1.0, depth));
                }

                // 宫格内嵌边缘极细高光
                float palaceRim = exp(-pow(abs(dPalace) / max(pAa * 2.0, 0.0042), 2.0));
                grooveHighlight = max(grooveHighlight, palaceRim * (dark ? 0.26 : 0.34) * mix(0.50, 1.0, depth));
            } else if (uSlotColor.a > 0.01) {
                // 2048：每个空格位采用内嵌直角/微圆角解析 V 型凹槽 + 细腻晶槽高光
                vec2 cellUv = fract(uv * colsRows);
                vec2 cellWorld = (2.0 * uHalfSize) / colsRows;
                vec2 pCell = (cellUv - 0.5) * cellWorld;
                vec2 slotHalf = cellWorld * 0.425;
                float slotR = min(slotHalf.x, slotHalf.y) * 0.16;
                float dSlot = sdRoundRect(pCell, slotHalf, slotR);
                float sAa = max(fwidth(dSlot), 0.0012);
                float slotMask = 1.0 - smoothstep(-sAa, sAa, dSlot);

                vec3 slotRgb = saturateColor(mix(uSlotColor.rgb, uAccentColor.rgb, dark ? 0.18 : 0.14), dark ? 1.14 : 1.20);
                albedo = mix(albedo, slotRgb, slotMask * (dark ? 0.42 : 0.46));
                outAlpha += slotMask * 0.04;

                // 内嵌格槽边缘解析式 V 型凹槽法线扰动（产生清晰的左右/上下受光反差）
                float gw = max(sAa * 3.0, min(cellWorld.x, cellWorld.y) * 0.045);
                if (abs(dSlot) < gw) {
                    // Use analytical outward normal of rounded box for noise-free shading
                    vec2 q = abs(pCell) - slotHalf + vec2(slotR);
                    vec2 nBox = (max(q.x, q.y) > 0.0)
                        ? normalize(max(q, 0.0) + vec2(1e-5))
                        : (q.x > q.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0));
                    nBox *= sign(pCell + vec2(1e-5));
                    float vMask = 1.0 - smoothstep(gw * 0.60, gw, abs(dSlot));
                    float sSign = smoothstep(-gw * 0.18, gw * 0.18, dSlot) * 2.0 - 1.0;
                    N = normalize(N + vec3(nBox.x, 0.0, nBox.y) * (sSign * vMask * 0.42 * mix(0.45, 1.0, depth)));
                    float rimGlint = exp(-pow((abs(dSlot) - gw * 0.55) / max(gw * 0.26, 0.0022), 2.0));
                    grooveHighlight = max(grooveHighlight, rimGlint * (dark ? 0.40 : 0.54) * mix(0.55, 1.0, depth));
                }
            } else {
                // 扫雷：按行列精雕解析式 V 型凹槽网格分界线（行列越密越精致克制）
                vec2 gpos = uv * colsRows;
                float signedX = (gpos.x - round(gpos.x)) / colsRows.x;
                float signedY = (gpos.y - round(gpos.y)) / colsRows.y;
                float px = max(fwidth(uv.x), 0.0010);
                float py = max(fwidth(uv.y), 0.0010);
                float lw = max(px, py);
                float densityScale = clamp(10.0 / max(colsRows.x, colsRows.y), 0.45, 1.0);
                float gw = lw * 2.6;
                float grooveAmp = 0.36 * densityScale * mix(0.40, 1.0, depth);
                if (abs(signedX) < gw) {
                    float vMask = 1.0 - smoothstep(gw * 0.62, gw, abs(signedX));
                    float sSign = smoothstep(-lw * 0.3, lw * 0.3, signedX) * 2.0 - 1.0;
                    N = normalize(N + vec3(sSign * vMask * grooveAmp, 0.0, 0.0));
                    grooveHighlight = max(grooveHighlight, exp(-pow((abs(signedX) - gw * 0.68) / max(lw * 0.65, 0.0012), 2.0)) * 0.28 * densityScale * mix(0.50, 1.0, depth));
                }
                if (abs(signedY) < gw) {
                    float vMask = 1.0 - smoothstep(gw * 0.62, gw, abs(signedY));
                    float sSign = smoothstep(-lw * 0.3, lw * 0.3, signedY) * 2.0 - 1.0;
                    N = normalize(N + vec3(0.0, 0.0, sSign * vMask * grooveAmp));
                    grooveHighlight = max(grooveHighlight, exp(-pow((abs(signedY) - gw * 0.68) / max(lw * 0.65, 0.0012), 2.0)) * 0.28 * densityScale * mix(0.50, 1.0, depth));
                }
            }
        }

        float ndotv = max(dot(N, V), 0.0);
        float keyDiff = max(dot(N, keyDir), 0.0);
        float rimDiff = max(dot(N, rimDir), 0.0);
        float specBroad = pow(max(dot(N, Hkey), 0.0), 48.0) * 0.40;
        float specClear = pow(max(dot(N, Hkey), 0.0), 210.0) * 1.02;
        float specRim = pow(max(dot(N, Hrim), 0.0), 82.0) * 0.46;
        float fresnel = pow(1.0 - ndotv, 2.6);

        // 顶面双带斜向天光反光（随视角/倾角轻移）
        float diagShift = uTiltRad * 0.36 + uImpulseTilt.x * 0.55 - uImpulseTilt.y * 0.45;
        float diag = dot(vWorldPos.xz, normalize(vec2(-0.55, 0.83))) + diagShift;
        float broadBand = exp(-pow((diag - 0.24) / 0.44, 2.0)) * (dark ? 0.13 : 0.19);
        float crispGlint = exp(-pow((diag + 0.38) / 0.09, 2.0)) * (dark ? 0.12 : 0.18);
        float glassSheen = broadBand + crispGlint;

        float lightFactor = mix(0.88, 1.06, keyDiff * 0.76 + rimDiff * 0.24);
        float totalSpec = (specBroad * 0.55 + specClear * 0.85 + specRim * 0.45) * 0.52;
        float totalFresnel = fresnel * 0.24;
        vec3 rimTint = mix(vec3(1.0), mix(uAccentColor.rgb, albedo, 0.5), 0.28);

        vec3 lit3D = albedo * lightFactor
            + vec3(1.0) * (totalSpec + glassSheen + grooveHighlight * 0.56)
            + rimTint * totalFresnel;
        vec3 lit2D = albedo
            + vec3(1.0) * (glassSheen * 0.72 + grooveHighlight * 0.54);
        vec3 color = mix(lit2D, lit3D, depth);

        float reflLift = clamp(
            (totalSpec * 0.65 + totalFresnel * 0.55 + glassSheen * 0.46 + grooveHighlight * 0.32) * mix(0.55, 1.0, depth),
            0.0,
            0.40
        );
        outAlpha = clamp(outAlpha + reflLift * (1.0 - outAlpha), 0.0, 0.96);

        // Caustic shockwave ripples (up to 8 concurrent)
        for (int i = 0; i < 8; ++i) {
            vec4 rip = uRipples[i];
            if (rip.z < 0.0 || rip.z > 0.9) continue;
            float t = clamp(rip.z / 0.9, 0.0, 1.0);
            vec2 rp = vec2((rip.x * 2.0 - 1.0) * uHalfSize.x, (rip.y * 2.0 - 1.0) * uHalfSize.y);
            float dist = length(vLocalXZ - rp);
            float radius = t * max(rip.w, 0.05) * 2.0;
            float w = 0.015 + t * 0.026;
            float ring1 = exp(-pow((dist - radius) / w, 2.0));
            float ring2 = exp(-pow((dist - radius * 0.80) / (w * 0.75), 2.0)) * 0.45;
            float fade = (1.0 - t) * (1.0 - t) * smoothstep(0.0, 0.035, t);
            vec4 rc = uRippleColors[i];
            float strength = clamp((ring1 + ring2) * fade * rc.a * 0.75, 0.0, 0.85);
            if (strength > 0.002) {
                vec3 ripCol = clamp(rc.rgb + vec3(ring1 * fade * 0.25), 0.0, 1.0);
                color = mix(color, ripCol, strength);
                outAlpha = max(outAlpha, strength * 0.88);
            }
        }

        vec3 clamped = clamp(color, 0.0, 1.0);
        fragColor = vec4(clamped * outAlpha, outAlpha);
        return;
    }

    // ─── 非玻璃实体材质底座（干净直壁 M3 容器质感 + V 型刻槽） ───────────────────
    if (isSide || isBottom) {
        float vNorm = clamp((vUnscaledY + 0.125) / 0.125, 0.0, 1.0);
        float diff = 0.56 + 0.42 * max(dot(N, keyDir), 0.0);
        vec3 col = mix(uTrayColor.rgb, uTrayBorderColor.rgb, 0.26) * diff * (0.76 + 0.24 * vNorm);
        fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
        return;
    }

    vec3 col = uTrayColor.rgb;
    vec2 uv = vBoardUv;
    vec2 colsRows = max(uGridCount, vec2(1.0));
    float inBoard = step(-0.006, uv.x) * step(uv.x, 1.006) * step(-0.006, uv.y) * step(uv.y, 1.006);
    if (inBoard > 0.5) {
        if (uTrayStyle == 1) {
            const float kPalaceGap = 0.016;
            float palaceSpan = (1.0 - 2.0 * kPalaceGap) / 3.0;
            float stepP = palaceSpan + kPalaceGap;
            float px = clamp(floor((uv.x + kPalaceGap * 0.5) / stepP), 0.0, 2.0);
            float py = clamp(floor((uv.y + kPalaceGap * 0.5) / stepP), 0.0, 2.0);
            float altPalace = mod(px + py, 2.0);
            col = mix(col, uSlotColor.rgb, altPalace * 0.24);
        } else if (uSlotColor.a > 0.01) {
            vec2 cellUv = fract(uv * colsRows);
            vec2 cellWorld = (2.0 * uHalfSize) / colsRows;
            vec2 pCell = (cellUv - 0.5) * cellWorld;
            vec2 slotHalf = cellWorld * 0.425;
            float slotR = min(slotHalf.x, slotHalf.y) * 0.16;
            float dSlot = sdRoundRect(pCell, slotHalf, slotR);
            float sAa = max(fwidth(dSlot), 0.0012);
            float slotMask = 1.0 - smoothstep(-sAa, sAa, dSlot);
            col = mix(col, uSlotColor.rgb, slotMask * 0.72);
        }
    }
    float diff = 0.88 + 0.14 * max(dot(N, keyDir), 0.0);
    float outerEdge = exp(-pow(max(-slabSdf, 0.0) / 0.009, 2.0));
    col = col * diff + vec3(1.0) * outerEdge * (dark ? 0.12 : 0.18);
    for (int i = 0; i < 8; ++i) {
        vec4 rip = uRipples[i];
        if (rip.z < 0.0 || rip.z > 0.9) continue;
        float t = clamp(rip.z / 0.9, 0.0, 1.0);
        vec2 rp = vec2((rip.x * 2.0 - 1.0) * uHalfSize.x, (rip.y * 2.0 - 1.0) * uHalfSize.y);
        float dist = length(vLocalXZ - rp);
        float radius = t * max(rip.w, 0.05) * 2.0;
        float w = 0.015 + t * 0.026;
        float ring1 = exp(-pow((dist - radius) / w, 2.0));
        float ring2 = exp(-pow((dist - radius * 0.80) / (w * 0.75), 2.0)) * 0.45;
        float fade = (1.0 - t) * (1.0 - t) * smoothstep(0.0, 0.035, t);
        vec4 rc = uRippleColors[i];
        float strength = clamp((ring1 + ring2) * fade * rc.a * 0.72, 0.0, 0.82);
        if (strength > 0.002) {
            col = mix(col, clamp(rc.rgb + vec3(ring1 * fade * 0.25), 0.0, 1.0), strength);
        }
    }
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
)";

// ─── Pass 3: Instanced 单块晶体下方彩色透光焦散（位于底座顶面，2D 自动隐藏） ─────

constexpr const char* kTileCausticVert = R"(#version 300 es
precision highp float;
layout(location = 0) in vec2 aCorner;      // -1..+1

layout(location = 2) in vec4 iPosSize;     // u, v, sizeU, sizeV
layout(location = 3) in vec4 iTransform;   // elevation, scale, cornerRadius, flipAngle
layout(location = 4) in vec4 iMaterial;    // glow, specular, glyphIndex, alpha
layout(location = 5) in vec4 iFillColor;
layout(location = 6) in vec4 iAccentColor;

uniform mat4 uViewProj;
uniform mat4 uBoardModel;
uniform vec2 uHalfSize;
uniform float uDepthFactor;
uniform vec2 uImpulseTilt;

out vec2 vLocalXZ;
out vec2 vHalfExt;
out float vCornerR;
out float vElev;
out float vAlpha;
out vec3 vFillRgb;
out vec3 vAccentRgb;

void main() {
    float d = clamp(uDepthFactor, 0.0, 1.0);
    float sc = max(iTransform.y, 0.01);
    float elev = max(iTransform.x, 0.0035);
    vec2 halfExt = iPosSize.zw * uHalfSize * sc;
    float cornerR = clamp(iTransform.z, 0.04, 0.30) * 0.72 * min(halfExt.x, halfExt.y);
    float spread = (0.012 + elev * 0.45) * d;
    vec2 localXZ = aCorner * (halfExt + vec2(spread));
    vec2 lightShift = vec2(0.006 + elev * 0.24 - uImpulseTilt.x * 0.018, -0.005 - elev * 0.18 - uImpulseTilt.y * 0.018) * d;
    vec2 centerXZ = vec2((iPosSize.x * 2.0 - 1.0) * uHalfSize.x, (iPosSize.y * 2.0 - 1.0) * uHalfSize.y);
    vec4 wp = uBoardModel * vec4(centerXZ.x + localXZ.x + lightShift.x, 0.0018, centerXZ.y + localXZ.y + lightShift.y, 1.0);

    vLocalXZ = localXZ;
    vHalfExt = halfExt;
    vCornerR = cornerR;
    vElev = elev;
    vAlpha = clamp(iMaterial.w * iFillColor.a, 0.0, 1.0);
    vFillRgb = iFillColor.rgb;
    vAccentRgb = iAccentColor.rgb;
    gl_Position = uViewProj * wp;
}
)";

constexpr const char* kTileCausticFrag = R"(#version 300 es
precision highp float;
in vec2 vLocalXZ;
in vec2 vHalfExt;
in float vCornerR;
in float vElev;
in float vAlpha;
in vec3 vFillRgb;
in vec3 vAccentRgb;

out vec4 fragColor;

uniform float uDepthFactor;
uniform float uIsDark;
uniform float uIsGlass;

float sdRoundRect(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

vec3 saturateColor(vec3 col, float amount) {
    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), col, amount), 0.0, 1.0);
}

void main() {
    float d = clamp(uDepthFactor, 0.0, 1.0);
    float raised = smoothstep(0.008, 0.026, vElev);
    if (d < 0.04 || raised < 0.01 || vAlpha < 0.05) discard;

    float spread = max(0.010 + vElev * 0.40, 0.012);
    float sdf = sdRoundRect(vLocalXZ, vHalfExt, vCornerR);
    if (sdf > spread) discard;

    bool glass = uIsGlass > 0.5;
    bool dark = uIsDark > 0.5;
    float fade = d * raised * smoothstep(0.06, 0.34, vAlpha);

    if (glass) {
        vec3 tileTint = saturateColor(mix(vFillRgb, vAccentRgb, 0.42), 1.30);
        float bodyPool = (1.0 - smoothstep(-0.01, spread * 0.85, sdf)) * 0.14;
        float rimCaustic = exp(-pow((sdf - spread * 0.10) / max(spread * 0.38, 0.005), 2.0)) * 0.16;
        float cushion = (1.0 - smoothstep(0.0, spread, sdf)) * (dark ? 0.20 : 0.11);

        vec3 cushionCol = dark
            ? mix(vec3(0.01, 0.015, 0.03), tileTint * 0.36, 0.45)
            : mix(tileTint * 0.65, vAccentRgb * 0.50, 0.40);
        vec3 glowCol = mix(tileTint, vec3(1.0), dark ? 0.22 : 0.16);

        float cA = cushion * fade;
        float gA = (bodyPool + rimCaustic) * fade * (dark ? 1.15 : 1.0);
        float outAlpha = clamp(cA + gA * (1.0 - cA), 0.0, 0.32);
        if (outAlpha < 0.003) discard;

        vec3 premul = cushionCol * cA + glowCol * gA * (1.0 - cA);
        premul = min(clamp(premul, 0.0, 1.0), vec3(outAlpha));
        fragColor = vec4(premul, outAlpha);
    } else {
        float soft = (1.0 - smoothstep(-0.005, spread, sdf)) * (dark ? 0.26 : 0.14) * fade;
        if (soft < 0.003) discard;
        vec3 col = vec3(0.05, 0.06, 0.08);
        fragColor = vec4(col * soft, soft);
    }
}
)";

// ─── Pass 4 & 5: Instanced 单层闭合 90° 直壁晶体方块（分法线 + 双 Pass 透射） ──

constexpr const char* kTileVert = R"(#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec2 aCornerSign;
layout(location = 1) in vec2 aArcNormal;
layout(location = 8) in float aYFrac;
layout(location = 10) in vec3 aNormal;
layout(location = 11) in float aFaceType; // 0=top, 1=side, 2=bottom

layout(location = 2) in vec4 iPosSize;    // u, v, sizeU, sizeV
layout(location = 3) in vec4 iTransform;  // elevation, scale, cornerRadius, flipAngle
layout(location = 4) in vec4 iMaterial;   // glow, specular, glyphIndex, alpha
layout(location = 5) in vec4 iFillColor;
layout(location = 6) in vec4 iAccentColor;
layout(location = 7) in vec4 iGlyphTint;

uniform mat4 uViewProj;
uniform mat4 uBoardModel;
uniform vec2 uHalfSize;
uniform float uDepthFactor;

out vec3 vNormal;
out vec3 vWorldPos;
out vec2 vLocalXZ;
out vec2 vHalfExt;
out float vCornerR;
out vec2 vTopUv;
out float vFaceType;
out float vHeightFrac;
out float vElevation;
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
        t * k.x * k.x + c,       t * k.x * k.y + s * k.z, t * k.x * k.z - s * k.y,
        t * k.x * k.y - s * k.z, t * k.y * k.y + c,       t * k.y * k.z + s * k.x,
        t * k.x * k.z + s * k.y, t * k.y * k.z - s * k.x, t * k.z * k.z + c
    );
}

void main() {
    float depth = clamp(uDepthFactor, 0.0, 1.0);
    float sc = max(iTransform.y, 0.01);
    vec2 halfExt = iPosSize.zw * uHalfSize * sc;
    float cornerR = clamp(iTransform.z, 0.04, 0.30) * 0.72 * min(halfExt.x, halfExt.y);
    vec2 inner = max(halfExt - vec2(cornerR), vec2(0.0005));
    vec2 xz = aCornerSign * inner + aArcNormal * cornerR;

    float baseHeight = max(iTransform.x, 0.0035);
    // Smoothly compress vertical wall to wafer-thin in 2D (prevents perspective side-slivers on outer rows/cols)
    float height = baseHeight * mix(0.05, 1.0, depth);
    vec3 local = vec3(xz.x, aYFrac * height, xz.y);

    mat3 R = flipRotation(iTransform.w);
    vec3 halfPivot = vec3(0.0, height * 0.5, 0.0);
    vec3 center = vec3(
        (iPosSize.x * 2.0 - 1.0) * uHalfSize.x,
        0.0022 + height * 0.5,
        (iPosSize.y * 2.0 - 1.0) * uHalfSize.y
    );
    vec3 localWorld = center + R * (local - halfPivot);
    vec4 wp = uBoardModel * vec4(localWorld, 1.0);

    vNormal = normalize(mat3(uBoardModel) * (R * aNormal));
    vWorldPos = wp.xyz;
    vLocalXZ = xz;
    vHalfExt = halfExt;
    vCornerR = cornerR;
    vTopUv = xz / (2.0 * max(halfExt, vec2(1e-4))) + 0.5;
    vFaceType = aFaceType;
    vHeightFrac = aYFrac;
    vElevation = baseHeight;
    vFillColor = iFillColor;
    vAccentColor = iAccentColor;
    vGlyphTint = iGlyphTint;
    vMaterial = iMaterial;
    gl_Position = uViewProj * wp;
}
)";

constexpr const char* kTileFrag = R"(#version 300 es
precision highp float;
precision highp int;
in vec3 vNormal;
in vec3 vWorldPos;
in vec2 vLocalXZ;
in vec2 vHalfExt;
in float vCornerR;
in vec2 vTopUv;
in float vFaceType;
in float vHeightFrac;
in float vElevation;
in vec4 vFillColor;
in vec4 vAccentColor;
in vec4 vGlyphTint;
in vec4 vMaterial;

uniform vec3 uCamPos;
uniform float uDepthFactor;
uniform float uTiltRad;
uniform vec2 uImpulseTilt;
uniform int uPassMode;       // 0=front surface, 1=back interior crystal pass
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

vec3 saturateColor(vec3 col, float amount) {
    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    return clamp(mix(vec3(luma), col, amount), 0.0, 1.0);
}

void main() {
    float rawAlpha = clamp(vMaterial.w * vFillColor.a, 0.0, 1.0);
    if (rawAlpha < 0.003 && (uHasAtlas == 0 || vMaterial.z < 0.0)) discard;

    float depth = clamp(uDepthFactor, 0.0, 1.0);
    bool glass = uIsGlass > 0.5;
    bool dark = uIsDark > 0.5;
    bool isSide = (vFaceType > 0.5 && vFaceType < 1.5);
    bool isBottom = (vFaceType >= 1.5);

    vec3 N = normalize(vNormal);
    if (uPassMode == 1) {
        N = -N;
    }
    vec3 V = normalize(uCamPos - vWorldPos);

    float minHalf = max(min(vHalfExt.x, vHalfExt.y), 0.005);
    float tileSdf = sdRoundRect(vLocalXZ, vHalfExt, vCornerR);
    float raised = smoothstep(0.007, 0.024, vElevation);

    // 严格沿用主题色相 + 轻微饱和度补偿（避免浅色背景下发灰发白）
    vec3 bodyCol = saturateColor(vFillColor.rgb, dark ? 1.15 : 1.22);
    vec3 jewelCol = saturateColor(mix(bodyCol, vAccentColor.rgb, 0.24), 1.30);

    // ─── Pass 1: 晶体方块背面透射（GL_FRONT 剔除，绝不采样文字防止重影） ──────
    if (uPassMode == 1) {
        if (!glass || depth < 0.04 || raised < 0.02 || rawAlpha < 0.06) discard;
        float wallPresence = smoothstep(0.06, 0.32, rawAlpha) * raised;
        float ndotvIn = max(dot(N, V), 0.0);
        float tirRim = pow(1.0 - ndotvIn, 1.8);

        if (isSide) {
            float vNormIn = clamp(vHeightFrac, 0.0, 1.0);
            float botEdge = exp(-pow(vNormIn / 0.11, 2.0));
            vec3 innerWallCol = mix(jewelCol * 0.88, mix(jewelCol, vec3(1.0), 0.58), tirRim * 0.35 + botEdge * 0.45);
            float outAlpha = mix(0.22, 0.44, clamp(tirRim * 0.65 + botEdge * 0.40, 0.0, 1.0)) * wallPresence * vMaterial.w;
            if (outAlpha < 0.003) discard;
            fragColor = vec4(clamp(innerWallCol, 0.0, 1.0) * outAlpha, outAlpha);
            return;
        } else {
            // 透光平底板 + 一道锐利 90° 底缘轮廓
            float bottomEdge = exp(-pow(max(-tileSdf, 0.0) / max(minHalf * 0.09, 0.004), 2.0));
            vec3 baseTint = mix(bodyCol, mix(jewelCol, vec3(1.0), 0.54), bottomEdge * 0.56);
            float outAlpha = mix(0.07, 0.32, bottomEdge) * (dark ? 1.15 : 1.0) * wallPresence * vMaterial.w;
            if (outAlpha < 0.003) discard;
            fragColor = vec4(clamp(baseTint, 0.0, 1.0) * outAlpha, outAlpha);
            return;
        }
    }

    // ─── Pass 2: 正面可见表面（GL_BACK 剔除） ─────────────────────────────────
    vec3 keyDir = normalize(vec3(-0.34 + uImpulseTilt.x * 0.35, 1.16, 0.44 + uImpulseTilt.y * 0.35));
    vec3 rimDir = normalize(vec3(0.62, 0.72, -0.56));
    vec3 Hkey = normalize(keyDir + V);
    vec3 Hrim = normalize(rimDir + V);

    if (glass) {
        if (isSide || isBottom) {
            if (rawAlpha < 0.03) discard;
            float wallPresence = smoothstep(0.04, 0.30, rawAlpha);
            float vNorm = clamp(vHeightFrac, 0.0, 1.0);
            float topEdge = exp(-pow((1.0 - vNorm) / 0.10, 2.0));
            float botEdge = exp(-pow(vNorm / 0.11, 2.0));

            vec3 albedo = jewelCol * mix(dark ? 0.80 : 0.88, 1.00, smoothstep(0.0, 0.90, vNorm));
            albedo = mix(albedo, mix(jewelCol, vec3(1.0), 0.72), botEdge * (dark ? 0.48 : 0.66));
            albedo = mix(albedo, vec3(1.0), topEdge * (dark ? 0.54 : 0.78));

            float ndotv = max(dot(N, V), 0.0);
            float keyDiff = max(dot(N, keyDir), 0.0);
            float rimDiff = max(dot(N, rimDir), 0.0);
            float lightFactor = mix(dark ? 0.62 : 0.74, 1.08, keyDiff * 0.76 + rimDiff * 0.24);

            float specStrength = clamp(0.68 + vMaterial.y * 0.42, 0.55, 1.15);
            float specBroad = pow(max(dot(N, Hkey), 0.0), 46.0) * 0.44;
            float specClear = pow(max(dot(N, Hkey), 0.0), 210.0) * 1.10;
            float specRim = pow(max(dot(N, Hrim), 0.0), 82.0) * 0.52;
            float fresnel = pow(1.0 - ndotv, 2.5);
            float totalSpec = (specBroad * 0.55 + specClear * 0.85 + specRim * 0.45) * 0.86 * specStrength;
            float totalFresnel = fresnel * 0.52;
            vec3 rimTint = mix(vec3(1.0), mix(vAccentColor.rgb, albedo, 0.5), 0.28);

            vec3 color = albedo * lightFactor + vec3(1.0) * totalSpec + rimTint * totalFresnel;
            float glow = max(vMaterial.x, 0.0);
            if (glow > 0.01) {
                color += mix(vAccentColor.rgb, vec3(1.0), 0.35) * glow * (0.20 + 0.35 * fresnel);
            }

            // 侧壁透明度目标：0.50–0.64（低平空格自动衰减，高光与边缘适度抬升）
            float sideBase = mix(0.50, 0.64, 1.0 - vNorm * 0.22) * wallPresence + (topEdge + botEdge) * 0.14 * wallPresence;
            float reflLift = clamp((totalSpec * 0.65 + totalFresnel * 0.56) * depth * wallPresence, 0.0, 0.36);
            float outAlpha = clamp((sideBase + reflLift * (1.0 - sideBase)) * vMaterial.w, 0.0, 0.96);

            vec3 clamped = clamp(color, 0.0, 1.0);
            fragColor = vec4(clamped * outAlpha, outAlpha);
            return;
        }

        // ─── 晶体方块纯平顶面：90° 顶缘锐利高光 + 双带天光 + 0.95+ 清晰字形 ──────
        vec3 albedo = bodyCol;
        float baseTopAlpha = clamp(rawAlpha, 0.0, 0.56);
        float outAlpha = baseTopAlpha;
        float inkMask = 0.0;
        float grooveHighlight = 0.0;

        // 1. 90° 顶缘极细锐利白色高光线（全视角勾勒直壁水晶棱角）
        float rimWidth = max(minHalf * 0.072, 0.0042);
        float outerEdge = exp(-pow(max(-tileSdf, 0.0) / rimWidth, 2.0));
        float rimPresence = smoothstep(0.08, 0.32, rawAlpha) * mix(0.45, 1.0, raised);
        grooveHighlight = max(grooveHighlight, outerEdge * (dark ? 0.62 : 0.84) * rimPresence * mix(0.65, 1.0, depth));

        // 2. 高不透明度清晰文字/图标（0.96+ 且屏蔽高光与天光冲刷）
        if (uHasAtlas == 1 && vMaterial.z >= 0.0) {
            float idx = floor(vMaterial.z + 0.5);
            float gridCols = max(uAtlasGrid.x, 1.0);
            float ac = mod(idx, gridCols);
            float ar = floor(idx / gridCols);
            vec2 gUv = (vTopUv - 0.5) * 1.14 + 0.5;
            float inBounds = step(0.002, gUv.x) * step(gUv.x, 0.998) * step(0.002, gUv.y) * step(gUv.y, 0.998);
            if (inBounds > 0.5) {
                vec2 auv = (vec2(ac, ar) + gUv) / max(uAtlasGrid, vec2(1.0));
                float ga = clamp(texture(uAtlas, auv).a * vGlyphTint.a, 0.0, 1.0);
                if (ga > 0.004) {
                    albedo = mix(albedo, vGlyphTint.rgb, ga);
                    inkMask = max(inkMask, ga);
                }
            }
        }

        outAlpha = mix(baseTopAlpha, 0.97, inkMask);
        float roughness = mix(0.07, 0.36, inkMask);

        float ndotv = max(dot(N, V), 0.0);
        float keyDiff = max(dot(N, keyDir), 0.0);
        float rimDiff = max(dot(N, rimDir), 0.0);
        float broadShininess = mix(48.0, 14.0, roughness);
        float clearcoatShininess = mix(220.0, 56.0, roughness);
        float specStrength = clamp(0.60 + vMaterial.y * 0.45, 0.45, 1.12);
        float specBroad = pow(max(dot(N, Hkey), 0.0), broadShininess) * mix(0.44, 0.05, roughness);
        float specClear = pow(max(dot(N, Hkey), 0.0), clearcoatShininess) * mix(1.12, 0.12, roughness);
        float specRim = pow(max(dot(N, Hrim), 0.0), 82.0) * mix(0.52, 0.08, roughness);
        float fresnel = pow(1.0 - ndotv, 2.5);

        // 双带斜向天光反光（以全局舞台坐标为主、叠加微弱单块切面偏转，随视角/倾角轻移，严格避开文字）
        vec2 sheenDir = normalize(vec2(-0.56, 0.83));
        vec2 localNorm = vLocalXZ / max(vHalfExt, vec2(1e-4));
        float diag = dot(vWorldPos.xz * 0.78 + localNorm * 0.22, sheenDir)
            + uTiltRad * 0.38 + uImpulseTilt.x * 0.58 - uImpulseTilt.y * 0.48;
        float broadBand = exp(-pow((diag - 0.24) / 0.46, 2.0)) * (dark ? 0.14 : 0.20);
        float crispGlint = exp(-pow((diag + 0.38) / 0.10, 2.0)) * (dark ? 0.13 : 0.19);
        float glassSheen = (broadBand + crispGlint) * (1.0 - inkMask * 0.92) * rimPresence;

        float lightFactor = mix(0.88, 1.06, keyDiff * 0.76 + rimDiff * 0.24);
        float specScale = mix(0.58 * specStrength, 0.05, inkMask) * rimPresence;
        float fresnelScale = mix(0.28, 0.04, inkMask) * rimPresence;
        float totalSpec = (specBroad * 0.55 + specClear * 0.85 + specRim * 0.45) * specScale;
        float totalFresnel = fresnel * fresnelScale;
        vec3 rimTint = mix(vec3(1.0), mix(vAccentColor.rgb, albedo, 0.5), 0.28);

        vec3 lit3D = albedo * lightFactor
            + vec3(1.0) * (totalSpec + glassSheen + grooveHighlight * 0.58)
            + rimTint * totalFresnel;
        vec3 lit2D = albedo
            + vec3(1.0) * (glassSheen * 0.76 + grooveHighlight * 0.56);
        vec3 color = mix(lit2D, lit3D, depth);

        float glow = max(vMaterial.x, 0.0);
        if (glow > 0.01) {
            color += mix(vAccentColor.rgb, vec3(1.0), 0.34) * glow * (0.16 + 0.34 * fresnel + 0.28 * outerEdge) * (1.0 - inkMask * 0.75);
        }

        // 高光与 Fresnel 区域适度抬升 alpha，保证浅深色模式下反光均清透亮眼
        float reflLift = clamp(
            (totalSpec * 0.68 + totalFresnel * 0.56 + glassSheen * 0.46 + grooveHighlight * 0.32) * mix(0.56, 1.0, depth),
            0.0,
            0.44
        );
        outAlpha = clamp(outAlpha + reflLift * (1.0 - outAlpha), 0.0, 0.98);
        if (outAlpha < 0.003) discard;

        vec3 clamped = clamp(color, 0.0, 1.0);
        fragColor = vec4(clamped * outAlpha, outAlpha);
        return;
    }

    // ─── 非玻璃实体材质方块（锐利 90° 直壁精工哑光亚克力） ──────────────────────
    vec3 albedo = vFillColor.rgb;
    float outAlpha = rawAlpha;
    float inkMask = 0.0;
    if (isSide || isBottom) {
        float vNorm = clamp(vHeightFrac, 0.0, 1.0);
        float topEdge = exp(-pow((1.0 - vNorm) / 0.10, 2.0));
        albedo = mix(albedo, vAccentColor.rgb, 0.14) * mix(0.76, 1.0, smoothstep(0.0, 0.90, vNorm));
        float diff = 0.56 + 0.44 * max(dot(N, keyDir), 0.0);
        float spec = pow(max(dot(N, Hkey), 0.0), 42.0) * 0.24 * depth;
        vec3 color = albedo * diff + vec3(1.0) * (spec + topEdge * 0.18);
        vec3 clamped = clamp(color, 0.0, 1.0);
        fragColor = vec4(clamped * outAlpha, outAlpha);
        return;
    }

    if (uHasAtlas == 1 && vMaterial.z >= 0.0) {
        float idx = floor(vMaterial.z + 0.5);
        float gridCols = max(uAtlasGrid.x, 1.0);
        float ac = mod(idx, gridCols);
        float ar = floor(idx / gridCols);
        vec2 gUv = (vTopUv - 0.5) * 1.14 + 0.5;
        float inBounds = step(0.002, gUv.x) * step(gUv.x, 0.998) * step(0.002, gUv.y) * step(gUv.y, 0.998);
        if (inBounds > 0.5) {
            vec2 auv = (vec2(ac, ar) + gUv) / max(uAtlasGrid, vec2(1.0));
            float ga = clamp(texture(uAtlas, auv).a * vGlyphTint.a, 0.0, 1.0);
            if (ga > 0.004) {
                albedo = mix(albedo, vGlyphTint.rgb, ga);
                inkMask = max(inkMask, ga);
                outAlpha = max(outAlpha, ga);
            }
        }
    }

    float rimWidth = max(minHalf * 0.072, 0.0042);
    float outerEdge = exp(-pow(max(-tileSdf, 0.0) / rimWidth, 2.0)) * raised;
    float diff = 0.86 + 0.16 * max(dot(N, keyDir), 0.0);
    float spec = pow(max(dot(N, Hkey), 0.0), 48.0) * 0.22 * (1.0 - inkMask * 0.85) * depth;
    vec3 color = albedo * diff + vec3(1.0) * (spec + outerEdge * 0.18 * (1.0 - inkMask));
    float glow = max(vMaterial.x, 0.0);
    if (glow > 0.01) {
        color += mix(vAccentColor.rgb, vec3(1.0), 0.30) * glow * 0.18 * (1.0 - inkMask * 0.75);
    }
    if (outAlpha < 0.003) discard;
    vec3 clamped = clamp(color, 0.0, 1.0);
    fragColor = vec4(clamped * outAlpha, outAlpha);
}
)";

// ─── Pass 6: GPU spark / ember particles (Premultiplied Alpha) ───────────────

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
    fragColor = vec4(clamp(col, 0.0, 1.0) * a, a);
}
)";

}  // namespace

GlTileStageRenderer::~GlTileStageRenderer() {
    destroy();
}

bool GlTileStageRenderer::ensureResources() {
    if (initialized_) return true;

    boardCausticProgram_ = linkProgram(kBoardCausticVert, kBoardCausticFrag);
    trayProgram_ = linkProgram(kTrayVert, kTrayFrag);
    tileCausticProgram_ = linkProgram(kTileCausticVert, kTileCausticFrag);
    tileProgram_ = linkProgram(kTileVert, kTileFrag);
    particleProgram_ = linkProgram(kParticleVert, kParticleFrag);
    if (!boardCausticProgram_ || !trayProgram_ || !tileCausticProgram_ || !tileProgram_ || !particleProgram_) {
        destroy();
        return false;
    }

    buildBoardCausticGeometry();
    buildTrayGeometry();
    buildTileGeometry();
    buildTileCausticGeometry();
    buildParticleGeometry();
    cacheUniforms();
    initialized_ = true;
    return true;
}

void GlTileStageRenderer::buildBoardCausticGeometry() {
    constexpr float quad[] = {
        -1.0F, -1.0F,  1.0F, -1.0F, -1.0F,  1.0F,
         1.0F, -1.0F,  1.0F,  1.0F, -1.0F,  1.0F,
    };
    glGenVertexArrays(1, &boardCausticVao_);
    glGenBuffers(1, &boardCausticVbo_);
    glBindVertexArray(boardCausticVao_);
    glBindBuffer(GL_ARRAY_BUFFER, boardCausticVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(quad), quad, GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);
    glBindVertexArray(0);
}

void GlTileStageRenderer::buildTrayGeometry() {
    // 单层闭合 90° 直壁圆角矩形晶体底座（纯平顶面 + 笔直 90° 侧壁 + 透光平底，全转折面独立分法线，严格 CCW 外向绕序）
    constexpr int kCornerSteps = 10;
    struct RimPt {
        float sx;
        float sz;
        float nx;
        float nz;
    };
    std::vector<RimPt> ring;
    ring.reserve(static_cast<std::size_t>((kCornerSteps + 1) * 4));
    const std::array<std::array<float, 3>, 4> corners{{
        { 1.0F,  1.0F, 0.0F},
        {-1.0F,  1.0F, 0.5F * kPi},
        {-1.0F, -1.0F, kPi},
        { 1.0F, -1.0F, 1.5F * kPi},
    }};
    for (const auto& c : corners) {
        for (int s = 0; s <= kCornerSteps; ++s) {
            const float a = c[2] + (static_cast<float>(s) / static_cast<float>(kCornerSteps)) * (0.5F * kPi);
            ring.push_back({c[0], c[1], std::cos(a), std::sin(a)});
        }
    }

    const float botY = -kTrayThickness;
    const std::size_t n = ring.size();
    std::vector<SlabVertex> verts;
    verts.reserve(n * 12U);

    // 1. 纯平顶面 (faceType = 0, N = +Y, CCW: center -> p1 -> p0)
    const SlabVertex topCenter{0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F};
    for (std::size_t i = 0; i < n; ++i) {
        const auto& p0 = ring[i];
        const auto& p1 = ring[(i + 1U) % n];
        verts.push_back(topCenter);
        verts.push_back({p1.sx, p1.sz, p1.nx, p1.nz, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F});
        verts.push_back({p0.sx, p0.sz, p0.nx, p0.nz, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F});
    }

    // 2. 笔直 90° 侧壁 (faceType = 1, 独立水平分法线 N = (nx, 0, nz), CCW outward)
    for (std::size_t i = 0; i < n; ++i) {
        const auto& p0 = ring[i];
        const auto& p1 = ring[(i + 1U) % n];
        const SlabVertex t0{p0.sx, p0.sz, p0.nx, p0.nz, 0.0F, p0.nx, 0.0F, p0.nz, 1.0F};
        const SlabVertex t1{p1.sx, p1.sz, p1.nx, p1.nz, 0.0F, p1.nx, 0.0F, p1.nz, 1.0F};
        const SlabVertex b0{p0.sx, p0.sz, p0.nx, p0.nz, botY, p0.nx, 0.0F, p0.nz, 1.0F};
        const SlabVertex b1{p1.sx, p1.sz, p1.nx, p1.nz, botY, p1.nx, 0.0F, p1.nz, 1.0F};
        verts.push_back(t0);
        verts.push_back(t1);
        verts.push_back(b0);
        verts.push_back(t1);
        verts.push_back(b1);
        verts.push_back(b0);
    }

    // 3. 透光平底板 (faceType = 2, N = -Y, CCW outward from below: center -> p0 -> p1)
    const SlabVertex botCenter{0.0F, 0.0F, 0.0F, 0.0F, botY, 0.0F, -1.0F, 0.0F, 2.0F};
    for (std::size_t i = 0; i < n; ++i) {
        const auto& p0 = ring[i];
        const auto& p1 = ring[(i + 1U) % n];
        verts.push_back(botCenter);
        verts.push_back({p0.sx, p0.sz, p0.nx, p0.nz, botY, 0.0F, -1.0F, 0.0F, 2.0F});
        verts.push_back({p1.sx, p1.sz, p1.nx, p1.nz, botY, 0.0F, -1.0F, 0.0F, 2.0F});
    }

    trayVertexCount_ = static_cast<GLsizei>(verts.size());
    glGenVertexArrays(1, &trayVao_);
    glGenBuffers(1, &trayVbo_);
    glBindVertexArray(trayVao_);
    glBindBuffer(GL_ARRAY_BUFFER, trayVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(verts.size() * sizeof(SlabVertex)),
        verts.data(),
        GL_STATIC_DRAW
    );

    const GLsizei stride = static_cast<GLsizei>(sizeof(SlabVertex));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(SlabVertex, sx)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(SlabVertex, ax)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 1, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(SlabVertex, localY)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(SlabVertex, nx)));
    glEnableVertexAttribArray(4);
    glVertexAttribPointer(4, 1, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(SlabVertex, faceType)));
    glBindVertexArray(0);
}

void GlTileStageRenderer::buildTileGeometry() {
    // 单层闭合 90° 直壁圆角方柱晶体块（纯平顶面 + 笔直 90° 侧壁 + 透光平底，无 45° 斜切肩，全转折面独立分法线，严格 CCW 外向绕序）
    constexpr int kCornerSteps = 6;
    struct RimPt {
        float sx;
        float sz;
        float nx;
        float nz;
    };
    std::vector<RimPt> ring;
    ring.reserve(static_cast<std::size_t>((kCornerSteps + 1) * 4));
    const std::array<std::array<float, 3>, 4> corners{{
        { 1.0F,  1.0F, 0.0F},
        {-1.0F,  1.0F, 0.5F * kPi},
        {-1.0F, -1.0F, kPi},
        { 1.0F, -1.0F, 1.5F * kPi},
    }};
    for (const auto& c : corners) {
        for (int s = 0; s <= kCornerSteps; ++s) {
            const float a = c[2] + (static_cast<float>(s) / static_cast<float>(kCornerSteps)) * (0.5F * kPi);
            ring.push_back({c[0], c[1], std::cos(a), std::sin(a)});
        }
    }

    const std::size_t n = ring.size();
    std::vector<TileVertex> verts;
    std::vector<std::uint16_t> indices;
    verts.reserve(n * 4U + 2U);
    indices.reserve(n * 12U);

    // 1. 纯平顶面 (yFrac = 1.0, N = +Y, faceType = 0, CCW: center -> p1 -> p0)
    const auto topCenterIdx = static_cast<std::uint16_t>(verts.size());
    verts.push_back({0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 1.0F, 0.0F, 0.0F});
    const auto topRimBase = static_cast<std::uint16_t>(verts.size());
    for (const auto& p : ring) {
        verts.push_back({p.sx, p.sz, p.nx, p.nz, 1.0F, 0.0F, 1.0F, 0.0F, 0.0F});
    }
    for (std::size_t i = 0; i < n; ++i) {
        const auto a = static_cast<std::uint16_t>(topRimBase + i);
        const auto b = static_cast<std::uint16_t>(topRimBase + ((i + 1U) % n));
        indices.insert(indices.end(), {topCenterIdx, b, a});
    }

    // 2. 笔直 90° 侧壁 (yFrac: 1.0 -> 0.0, 独立水平分法线 N = (nx, 0, nz), faceType = 1, CCW outward)
    const auto sideTopBase = static_cast<std::uint16_t>(verts.size());
    for (const auto& p : ring) {
        verts.push_back({p.sx, p.sz, p.nx, p.nz, 1.0F, p.nx, 0.0F, p.nz, 1.0F});
    }
    const auto sideBotBase = static_cast<std::uint16_t>(verts.size());
    for (const auto& p : ring) {
        verts.push_back({p.sx, p.sz, p.nx, p.nz, 0.0F, p.nx, 0.0F, p.nz, 1.0F});
    }
    for (std::size_t i = 0; i < n; ++i) {
        const std::size_t j = (i + 1U) % n;
        const auto t0 = static_cast<std::uint16_t>(sideTopBase + i);
        const auto t1 = static_cast<std::uint16_t>(sideTopBase + j);
        const auto b0 = static_cast<std::uint16_t>(sideBotBase + i);
        const auto b1 = static_cast<std::uint16_t>(sideBotBase + j);
        indices.insert(indices.end(), {t0, t1, b0, t1, b1, b0});
    }

    // 3. 透光平底 (yFrac = 0.0, N = -Y, faceType = 2, CCW outward from below: center -> p0 -> p1)
    const auto botCenterIdx = static_cast<std::uint16_t>(verts.size());
    verts.push_back({0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, 2.0F});
    const auto botRimBase = static_cast<std::uint16_t>(verts.size());
    for (const auto& p : ring) {
        verts.push_back({p.sx, p.sz, p.nx, p.nz, 0.0F, 0.0F, -1.0F, 0.0F, 2.0F});
    }
    for (std::size_t i = 0; i < n; ++i) {
        const auto a = static_cast<std::uint16_t>(botRimBase + i);
        const auto b = static_cast<std::uint16_t>(botRimBase + ((i + 1U) % n));
        indices.insert(indices.end(), {botCenterIdx, a, b});
    }

    tileIndexCount_ = static_cast<GLsizei>(indices.size());
    glGenVertexArrays(1, &tileVao_);
    glGenBuffers(1, &tileVbo_);
    glGenBuffers(1, &tileIbo_);
    glGenBuffers(1, &instanceVbo_);

    glBindVertexArray(tileVao_);
    glBindBuffer(GL_ARRAY_BUFFER, tileVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(verts.size() * sizeof(TileVertex)),
        verts.data(),
        GL_STATIC_DRAW
    );
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, tileIbo_);
    glBufferData(
        GL_ELEMENT_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(indices.size() * sizeof(std::uint16_t)),
        indices.data(),
        GL_STATIC_DRAW
    );

    const GLsizei vStride = static_cast<GLsizei>(sizeof(TileVertex));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<const void*>(offsetof(TileVertex, sx)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<const void*>(offsetof(TileVertex, ax)));
    glEnableVertexAttribArray(8);
    glVertexAttribPointer(8, 1, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<const void*>(offsetof(TileVertex, yFrac)));
    glEnableVertexAttribArray(10);
    glVertexAttribPointer(10, 3, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<const void*>(offsetof(TileVertex, nx)));
    glEnableVertexAttribArray(11);
    glVertexAttribPointer(11, 1, GL_FLOAT, GL_FALSE, vStride, reinterpret_cast<const void*>(offsetof(TileVertex, faceType)));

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

void GlTileStageRenderer::buildTileCausticGeometry() {
    constexpr float quad[] = {
        -1.0F, -1.0F,  1.0F, -1.0F, -1.0F,  1.0F,
         1.0F, -1.0F,  1.0F,  1.0F, -1.0F,  1.0F,
    };
    glGenVertexArrays(1, &tileCausticVao_);
    glGenBuffers(1, &tileCausticQuadVbo_);
    glBindVertexArray(tileCausticVao_);
    glBindBuffer(GL_ARRAY_BUFFER, tileCausticQuadVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(quad), quad, GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 2 * sizeof(float), nullptr);

    glBindBuffer(GL_ARRAY_BUFFER, instanceVbo_);
    const GLsizei iStride = 24 * sizeof(float);
    for (int loc = 2; loc <= 6; ++loc) {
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
    boardCausticU_.viewProj = glGetUniformLocation(boardCausticProgram_, "uViewProj");
    boardCausticU_.boardModel = glGetUniformLocation(boardCausticProgram_, "uBoardModel");
    boardCausticU_.trayHalf = glGetUniformLocation(boardCausticProgram_, "uTrayHalf");
    boardCausticU_.trayRadius = glGetUniformLocation(boardCausticProgram_, "uTrayRadius");
    boardCausticU_.depthFactor = glGetUniformLocation(boardCausticProgram_, "uDepthFactor");
    boardCausticU_.isDark = glGetUniformLocation(boardCausticProgram_, "uIsDark");
    boardCausticU_.isGlass = glGetUniformLocation(boardCausticProgram_, "uIsGlass");
    boardCausticU_.trayColor = glGetUniformLocation(boardCausticProgram_, "uTrayColor");
    boardCausticU_.accentColor = glGetUniformLocation(boardCausticProgram_, "uAccentColor");
    boardCausticU_.impulseTilt = glGetUniformLocation(boardCausticProgram_, "uImpulseTilt");

    trayU_.viewProj = glGetUniformLocation(trayProgram_, "uViewProj");
    trayU_.boardModel = glGetUniformLocation(trayProgram_, "uBoardModel");
    trayU_.trayHalf = glGetUniformLocation(trayProgram_, "uTrayHalf");
    trayU_.halfSize = glGetUniformLocation(trayProgram_, "uHalfSize");
    trayU_.trayRadius = glGetUniformLocation(trayProgram_, "uTrayRadius");
    trayU_.gridCount = glGetUniformLocation(trayProgram_, "uGridCount");
    trayU_.trayStyle = glGetUniformLocation(trayProgram_, "uTrayStyle");
    trayU_.depthFactor = glGetUniformLocation(trayProgram_, "uDepthFactor");
    trayU_.tiltRad = glGetUniformLocation(trayProgram_, "uTiltRad");
    trayU_.impulseTilt = glGetUniformLocation(trayProgram_, "uImpulseTilt");
    trayU_.passMode = glGetUniformLocation(trayProgram_, "uPassMode");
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

    tileCausticU_.viewProj = glGetUniformLocation(tileCausticProgram_, "uViewProj");
    tileCausticU_.boardModel = glGetUniformLocation(tileCausticProgram_, "uBoardModel");
    tileCausticU_.halfSize = glGetUniformLocation(tileCausticProgram_, "uHalfSize");
    tileCausticU_.depthFactor = glGetUniformLocation(tileCausticProgram_, "uDepthFactor");
    tileCausticU_.isDark = glGetUniformLocation(tileCausticProgram_, "uIsDark");
    tileCausticU_.isGlass = glGetUniformLocation(tileCausticProgram_, "uIsGlass");
    tileCausticU_.impulseTilt = glGetUniformLocation(tileCausticProgram_, "uImpulseTilt");

    tileU_.viewProj = glGetUniformLocation(tileProgram_, "uViewProj");
    tileU_.boardModel = glGetUniformLocation(tileProgram_, "uBoardModel");
    tileU_.halfSize = glGetUniformLocation(tileProgram_, "uHalfSize");
    tileU_.camPos = glGetUniformLocation(tileProgram_, "uCamPos");
    tileU_.depthFactor = glGetUniformLocation(tileProgram_, "uDepthFactor");
    tileU_.tiltRad = glGetUniformLocation(tileProgram_, "uTiltRad");
    tileU_.impulseTilt = glGetUniformLocation(tileProgram_, "uImpulseTilt");
    tileU_.passMode = glGetUniformLocation(tileProgram_, "uPassMode");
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
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    // Cap mip levels at 2 so crisp 3D-tilted glyph filtering stays artifact-free with zero cross-cell bleed
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, 2);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glTexImage2D(
        GL_TEXTURE_2D, 0, GL_RGBA8,
        scene.atlasWidth, scene.atlasHeight, 0,
        GL_RGBA, GL_UNSIGNED_BYTE, scene.atlasRgba.data()
    );
    glGenerateMipmap(GL_TEXTURE_2D);
    GLfloat maxAniso = 1.0F;
    glGetFloatv(kGlMaxTextureMaxAnisotropyExt, &maxAniso);
    if (maxAniso > 1.0F) {
        glTexParameterf(GL_TEXTURE_2D, kGlTextureMaxAnisotropyExt, std::min(maxAniso, 8.0F));
    }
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
    glFrontFace(GL_CCW);
    glEnable(GL_BLEND);
    // Unified Premultiplied Alpha blending across every pass (matches GlRenderer transparent composite)
    glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    glActiveTexture(GL_TEXTURE0);

    const float aspect = static_cast<float>(width) / static_cast<float>(height);
    Vec3 camPos{};
    const Mat4 viewProj = buildTileStageCamera(scene, aspect, camPos);
    const Mat4 boardModel = buildBoardModel(scene);
    const float halfW = scene.boardAspect;
    const float halfH = 1.0F;
    // Uniform architectural border width on all 4 sides while staying safely inside camera margin
    const float padWorld = std::min(std::max(scene.trayPadding, 0.0F) * 2.0F, std::min(halfW, halfH) * 0.048F);
    const float trayHalfX = halfW + padWorld;
    const float trayHalfZ = halfH + padWorld;
    const float trayRadius = std::clamp(scene.trayCornerRadius, 0.025F, 0.095F);
    const float depthFactor = std::clamp((scene.tiltRad - 0.015F) / 0.305F, 0.0F, 1.0F);
    const bool isGlass = scene.isGlassTheme > 0.5F;

    // ── Pass 0: 悬浮彩色透光焦散与柔和托底（3D/2.5D 显示，2D 自动隐藏） ─────────
    if (depthFactor > 0.04F) {
        glDepthMask(GL_FALSE);
        glDisable(GL_CULL_FACE);
        glUseProgram(boardCausticProgram_);
        glUniformMatrix4fv(boardCausticU_.viewProj, 1, GL_FALSE, viewProj.m.data());
        glUniformMatrix4fv(boardCausticU_.boardModel, 1, GL_FALSE, boardModel.m.data());
        glUniform2f(boardCausticU_.trayHalf, trayHalfX, trayHalfZ);
        glUniform1f(boardCausticU_.trayRadius, trayRadius);
        glUniform1f(boardCausticU_.depthFactor, depthFactor);
        glUniform1f(boardCausticU_.isDark, scene.isDarkTheme);
        glUniform1f(boardCausticU_.isGlass, scene.isGlassTheme);
        glUniform4fv(boardCausticU_.trayColor, 1, scene.trayColor.data());
        glUniform4fv(boardCausticU_.accentColor, 1, scene.accentColor.data());
        glUniform2f(boardCausticU_.impulseTilt, scene.impulseTiltX, scene.impulseTiltZ);
        glBindVertexArray(boardCausticVao_);
        glDrawArrays(GL_TRIANGLES, 0, 6);
    }

    // ── Pass 1 & 2: 单层闭合 90° 直壁晶体底座（双 Pass 透射） ───────────────────
    glEnable(GL_CULL_FACE);
    glUseProgram(trayProgram_);
    glUniformMatrix4fv(trayU_.viewProj, 1, GL_FALSE, viewProj.m.data());
    glUniformMatrix4fv(trayU_.boardModel, 1, GL_FALSE, boardModel.m.data());
    glUniform2f(trayU_.trayHalf, trayHalfX, trayHalfZ);
    glUniform2f(trayU_.halfSize, halfW, halfH);
    glUniform1f(trayU_.trayRadius, trayRadius);
    glUniform2f(trayU_.gridCount, static_cast<float>(std::max(scene.cols, 1)), static_cast<float>(std::max(scene.rows, 1)));
    glUniform1i(trayU_.trayStyle, scene.trayStyle);
    glUniform1f(trayU_.depthFactor, depthFactor);
    glUniform1f(trayU_.tiltRad, scene.tiltRad);
    glUniform2f(trayU_.impulseTilt, scene.impulseTiltX, scene.impulseTiltZ);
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

    // Pass 1: 底座背面透射（关深度写 + GL_FRONT 剔除，画内部远壁与透光平底）
    if (isGlass && depthFactor > 0.04F) {
        glDepthMask(GL_FALSE);
        glCullFace(GL_FRONT);
        glUniform1i(trayU_.passMode, 1);
        glDrawArrays(GL_TRIANGLES, 0, trayVertexCount_);
    }

    // Pass 2: 底座正面可见面（开深度写 + GL_BACK 剔除，画正面侧壁与顶面）
    glDepthMask(GL_TRUE);
    glCullFace(GL_BACK);
    glUniform1i(trayU_.passMode, 0);
    glDrawArrays(GL_TRIANGLES, 0, trayVertexCount_);

    // ── Pass 3, 4, 5: Instanced 晶体方块（由远到近排序 + 单块焦散 + 双 Pass 透射） ─
    const std::size_t tileCount = std::min(scene.tiles.size(), TileStage3DScene::kMaxTiles);
    if (tileCount > 0) {
        sortOrder_.resize(tileCount);
        std::iota(sortOrder_.begin(), sortOrder_.end(), 0U);
        if (tileCount > 1U) {
            std::sort(sortOrder_.begin(), sortOrder_.end(), [&](std::size_t a, std::size_t b) {
                const auto& ta = scene.tiles[a];
                const auto& tb = scene.tiles[b];
                const float ax = (ta.u * 2.0F - 1.0F) * halfW - camPos.x;
                const float ay = ta.elevation * 0.5F - camPos.y;
                const float az = (ta.v * 2.0F - 1.0F) * halfH - camPos.z;
                const float bx = (tb.u * 2.0F - 1.0F) * halfW - camPos.x;
                const float by = tb.elevation * 0.5F - camPos.y;
                const float bz = (tb.v * 2.0F - 1.0F) * halfH - camPos.z;
                return (ax * ax + ay * ay + az * az) > (bx * bx + by * by + bz * bz);
            });
        }

        instanceScratch_.resize(tileCount * 24U);
        for (std::size_t i = 0; i < tileCount; ++i) {
            const auto& t = scene.tiles[sortOrder_[i]];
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
        const std::size_t bytes = instanceScratch_.size() * sizeof(float);
        if (bytes > instanceCapacityBytes_) {
            instanceCapacityBytes_ = bytes;
            glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(bytes), instanceScratch_.data(), GL_DYNAMIC_DRAW);
        } else {
            glBufferSubData(GL_ARRAY_BUFFER, 0, static_cast<GLsizeiptr>(bytes), instanceScratch_.data());
        }

        // Pass 3: 凸起晶体块下方彩色透光焦散（位于底座顶面，2D 自动隐藏）
        if (depthFactor > 0.04F) {
            glDepthMask(GL_FALSE);
            glDisable(GL_CULL_FACE);
            glUseProgram(tileCausticProgram_);
            glUniformMatrix4fv(tileCausticU_.viewProj, 1, GL_FALSE, viewProj.m.data());
            glUniformMatrix4fv(tileCausticU_.boardModel, 1, GL_FALSE, boardModel.m.data());
            glUniform2f(tileCausticU_.halfSize, halfW, halfH);
            glUniform1f(tileCausticU_.depthFactor, depthFactor);
            glUniform1f(tileCausticU_.isDark, scene.isDarkTheme);
            glUniform1f(tileCausticU_.isGlass, scene.isGlassTheme);
            glUniform2f(tileCausticU_.impulseTilt, scene.impulseTiltX, scene.impulseTiltZ);
            glBindVertexArray(tileCausticVao_);
            glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(tileCount));
        }

        // Pass 4 & 5: 单层闭合 90° 直壁晶体方块（双 Pass 透射）
        const bool hasAtlas = (atlasTex_ != 0 && atlasWidth_ > 0);
        glEnable(GL_CULL_FACE);
        glUseProgram(tileProgram_);
        glUniformMatrix4fv(tileU_.viewProj, 1, GL_FALSE, viewProj.m.data());
        glUniformMatrix4fv(tileU_.boardModel, 1, GL_FALSE, boardModel.m.data());
        glUniform2f(tileU_.halfSize, halfW, halfH);
        glUniform3f(tileU_.camPos, camPos.x, camPos.y, camPos.z);
        glUniform1f(tileU_.depthFactor, depthFactor);
        glUniform1f(tileU_.tiltRad, scene.tiltRad);
        glUniform2f(tileU_.impulseTilt, scene.impulseTiltX, scene.impulseTiltZ);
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

        // Pass 4: 方块背面透射（关深度写 + GL_FRONT 剔除，画内部远壁与透光平底，避开文字采样）
        if (isGlass && depthFactor > 0.04F) {
            glDepthMask(GL_FALSE);
            glCullFace(GL_FRONT);
            glUniform1i(tileU_.passMode, 1);
            glDrawElementsInstanced(GL_TRIANGLES, tileIndexCount_, GL_UNSIGNED_SHORT, nullptr, static_cast<GLsizei>(tileCount));
        }

        // Pass 5: 方块正面侧壁与纯平顶面（开深度写 + GL_BACK 剔除）
        glDepthMask(GL_TRUE);
        glCullFace(GL_BACK);
        glUniform1i(tileU_.passMode, 0);
        glDrawElementsInstanced(GL_TRIANGLES, tileIndexCount_, GL_UNSIGNED_SHORT, nullptr, static_cast<GLsizei>(tileCount));
        glDisable(GL_CULL_FACE);
    }

    // ── Pass 6: GPU spark / ember particles ─────────────────────────────────────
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
        glDisable(GL_CULL_FACE);
        glUseProgram(particleProgram_);
        glUniformMatrix4fv(particleU_.viewProj, 1, GL_FALSE, viewProj.m.data());
        glUniformMatrix4fv(particleU_.boardModel, 1, GL_FALSE, boardModel.m.data());
        glUniform1f(particleU_.viewportHeight, static_cast<float>(height));
        glBindVertexArray(particleVao_);
        glBindBuffer(GL_ARRAY_BUFFER, particleVbo_);
        const std::size_t pBytes = particleScratch_.size() * sizeof(float);
        if (pBytes > particleCapacityBytes_) {
            particleCapacityBytes_ = pBytes;
            glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(pBytes), particleScratch_.data(), GL_DYNAMIC_DRAW);
        } else {
            glBufferSubData(GL_ARRAY_BUFFER, 0, static_cast<GLsizeiptr>(pBytes), particleScratch_.data());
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
    glFrontFace(GL_CCW);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlTileStageRenderer::destroy() {
    if (boardCausticProgram_) glDeleteProgram(boardCausticProgram_);
    if (trayProgram_) glDeleteProgram(trayProgram_);
    if (tileCausticProgram_) glDeleteProgram(tileCausticProgram_);
    if (tileProgram_) glDeleteProgram(tileProgram_);
    if (particleProgram_) glDeleteProgram(particleProgram_);
    if (boardCausticVao_) glDeleteVertexArrays(1, &boardCausticVao_);
    if (boardCausticVbo_) glDeleteBuffers(1, &boardCausticVbo_);
    if (trayVao_) glDeleteVertexArrays(1, &trayVao_);
    if (trayVbo_) glDeleteBuffers(1, &trayVbo_);
    if (tileCausticVao_) glDeleteVertexArrays(1, &tileCausticVao_);
    if (tileCausticQuadVbo_) glDeleteBuffers(1, &tileCausticQuadVbo_);
    if (tileVao_) glDeleteVertexArrays(1, &tileVao_);
    if (tileVbo_) glDeleteBuffers(1, &tileVbo_);
    if (tileIbo_) glDeleteBuffers(1, &tileIbo_);
    if (instanceVbo_) glDeleteBuffers(1, &instanceVbo_);
    if (particleVao_) glDeleteVertexArrays(1, &particleVao_);
    if (particleVbo_) glDeleteBuffers(1, &particleVbo_);
    if (atlasTex_) glDeleteTextures(1, &atlasTex_);

    boardCausticProgram_ = trayProgram_ = tileCausticProgram_ = tileProgram_ = particleProgram_ = 0;
    boardCausticVao_ = boardCausticVbo_ = 0;
    trayVao_ = trayVbo_ = 0;
    trayVertexCount_ = 0;
    tileCausticVao_ = tileCausticQuadVbo_ = 0;
    tileVao_ = tileVbo_ = tileIbo_ = instanceVbo_ = 0;
    particleVao_ = particleVbo_ = 0;
    atlasTex_ = 0;
    tileIndexCount_ = 0;
    instanceCapacityBytes_ = 0;
    particleCapacityBytes_ = 0;
    uploadedAtlasRev_ = 0;
    atlasWidth_ = 0;
    atlasHeight_ = 0;
    sortOrder_.clear();
    instanceScratch_.clear();
    particleScratch_.clear();
    initialized_ = false;
}

}  // namespace onebox::android
