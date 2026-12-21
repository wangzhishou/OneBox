#include "GlStarfieldRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <cmath>
#include <cstddef>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr const char* kFullscreenVert = R"(#version 300 es
precision highp float;
out vec2 vNdc;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0)
             : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    vNdc = pos;
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

// ─── 3D 球面星云 + 银河带背景（深浅色主题自适应：深色发光星云 / 浅色清透星图水彩氛围） ───

constexpr const char* kNebulaFrag = R"(#version 300 es
precision highp float;
in vec2 vNdc;

uniform vec3 uCamForward;
uniform vec3 uCamRight;
uniform vec3 uCamUp;
uniform float uTanHalfFov;
uniform float uAspect;
uniform float uTime;
uniform float uIntensity;
uniform float uWarp;
uniform float uIsDark;
uniform float uTransparentBg;
uniform vec4 uBgColor;
uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uTertiary;

out vec4 fragColor;

float hash31(vec3 p) {
    p = fract(p * vec3(443.8975, 397.2973, 491.1871));
    p += dot(p.zxy, p.yxz + 19.19);
    return fract(p.x * p.y * p.z);
}

float noise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash31(i + vec3(0.0, 0.0, 0.0));
    float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
    float nx00 = mix(n000, n100, f.x);
    float nx10 = mix(n010, n110, f.x);
    float nx01 = mix(n001, n101, f.x);
    float nx11 = mix(n011, n111, f.x);
    float nxy0 = mix(nx00, nx10, f.y);
    float nxy1 = mix(nx01, nx11, f.y);
    return mix(nxy0, nxy1, f.z);
}

float fbm(vec3 p) {
    float v = 0.0;
    float a = 0.52;
    for (int i = 0; i < 4; ++i) {
        v += a * noise3(p);
        p = p * 2.05 + vec3(1.7, -1.3, 2.1);
        a *= 0.5;
    }
    return v;
}

void main() {
    vec3 dir = normalize(
        uCamForward
        + uCamRight * (vNdc.x * uAspect * uTanHalfFov)
        + uCamUp * (vNdc.y * uTanHalfFov)
    );

    vec3 galNormal = normalize(vec3(0.28, 0.84, -0.46));
    float galDist = abs(dot(dir, galNormal));
    float milkyWayBand = exp(-galDist * galDist * 13.0);

    float slowT = uTime * 0.035;
    float cloudA = fbm(dir * 2.6 + vec3(slowT, -slowT * 0.6, 0.4));
    float cloudB = fbm(dir * 4.8 - vec3(slowT * 0.5, 0.8, slowT * 0.7));
    float rift = smoothstep(0.32, 0.72, cloudB);

    float milkyGlow = milkyWayBand * (0.28 + 0.72 * cloudA) * (1.0 - 0.40 * rift);
    float nebMask1 = smoothstep(0.40, 0.86, cloudA) * (0.45 + 0.55 * milkyWayBand);
    float nebMask2 = smoothstep(0.46, 0.88, cloudB) * (0.35 + 0.65 * (1.0 - galDist));

    if (uTransparentBg > 0.5) {
        // 透明画布：仅绘制通透的 3D 银河/主题星云薄纱（Premultiplied Alpha），完全透出应用真实主题背景
        vec3 nebCol = mix(uPrimary.rgb, uTertiary.rgb, cloudB) * (milkyGlow * 0.55 + nebMask1 * 0.45)
                    + uSecondary.rgb * (nebMask2 * 0.42);
        float density = clamp(milkyGlow * 0.48 + nebMask1 * 0.36 + nebMask2 * 0.30, 0.0, 1.0);
        float maxAlpha = uIsDark > 0.5 ? 0.24 : 0.12;
        float alpha = clamp(density * maxAlpha * uIntensity, 0.0, maxAlpha);
        if (uWarp > 0.01) {
            float r = length(vNdc);
            float angle = atan(vNdc.y, vNdc.x);
            float streak = pow(0.5 + 0.5 * sin(angle * 28.0 + uTime * 9.0), 4.0);
            float warpA = clamp(smoothstep(0.18, 1.15, r) * streak * uWarp * 0.24, 0.0, 0.30);
            nebCol = mix(nebCol, mix(uPrimary.rgb, uSecondary.rgb, 0.45), warpA);
            alpha = clamp(alpha + warpA, 0.0, 0.42);
        }
        vec3 normCol = clamp(nebCol / max(density, 0.25), 0.0, 1.0);
        fragColor = vec4(normCol * alpha, alpha);
        return;
    }

    vec3 col = uBgColor.rgb;
    if (uIsDark > 0.5) {
        float radialVignette = 1.0 - 0.24 * clamp(dot(vNdc, vNdc), 0.0, 1.4);
        col *= radialVignette;
        col += mix(uPrimary.rgb, uTertiary.rgb, cloudB) * milkyGlow * 0.28 * uIntensity;
        col += uPrimary.rgb * nebMask1 * 0.24 * uIntensity;
        col += uSecondary.rgb * nebMask2 * 0.20 * uIntensity;
        col += uTertiary.rgb * (nebMask1 * nebMask2) * 0.28 * uIntensity;
    } else {
        // 浅色主题：基于主题色、互补色与三角色的柔和星图极光晕染（保持高对比通透感）
        float edgeTint = clamp(dot(vNdc, vNdc) * 0.14, 0.0, 0.22);
        col = mix(col, mix(uPrimary.rgb, uBgColor.rgb, 0.84), edgeTint);
        col = mix(col, mix(uPrimary.rgb, uTertiary.rgb, cloudB), clamp(milkyGlow * 0.18 * uIntensity, 0.0, 0.24));
        col = mix(col, uPrimary.rgb, clamp(nebMask1 * 0.12 * uIntensity, 0.0, 0.18));
        col = mix(col, uSecondary.rgb, clamp(nebMask2 * 0.10 * uIntensity, 0.0, 0.15));
        col = mix(col, uTertiary.rgb, clamp(nebMask1 * nebMask2 * 0.16 * uIntensity, 0.0, 0.20));
    }

    if (uWarp > 0.01) {
        float r = length(vNdc);
        float angle = atan(vNdc.y, vNdc.x);
        float streak = pow(0.5 + 0.5 * sin(angle * 28.0 + uTime * 9.0), 4.0);
        float warpGlow = smoothstep(0.18, 1.15, r) * streak * uWarp;
        if (uIsDark > 0.5) {
            col += mix(uPrimary.rgb, uSecondary.rgb, 0.45) * warpGlow * 0.28;
        } else {
            col = mix(col, uPrimary.rgb, clamp(warpGlow * 0.22, 0.0, 0.30));
        }
    }

    fragColor = vec4(clamp(col, 0.0, 1.35), 1.0);
}
)";

// ─── 3D 恒星着色器（深色发光恒星 / 浅色高对比星图宝石点+反色核） ────────────────

constexpr const char* kStarVert = R"(#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aColor;
layout(location = 2) in float aSize;
layout(location = 3) in float aBrightness;
layout(location = 4) in float aTwinklePhase;
layout(location = 5) in float aSpike;

uniform mat4 uViewProj;
uniform float uTime;
uniform float uPixelScale;
uniform float uWarp;

out vec3 vColor;
out float vBrightness;
out float vSpike;

void main() {
    vec4 clip = uViewProj * vec4(aPos, 1.0);
    gl_Position = clip;

    float w = max(clip.w, 0.25);
    float twinkle = 0.86 + 0.14 * sin(uTime * (1.8 + fract(aTwinklePhase) * 2.4) + aTwinklePhase * 6.28318);
    float perspSize = (aSize * uPixelScale) / w;
    float warpBoost = 1.0 + uWarp * 0.22;
    gl_PointSize = clamp(perspSize * warpBoost, 2.0, 96.0);

    vColor = aColor;
    vBrightness = aBrightness * twinkle;
    vSpike = aSpike;
}
)";

constexpr const char* kStarFrag = R"(#version 300 es
precision highp float;

in vec3 vColor;
in float vBrightness;
in float vSpike;

uniform float uIsDark;
uniform vec4 uCoreColor;

out vec4 fragColor;

void main() {
    vec2 p = gl_PointCoord * 2.0 - 1.0;
    float r2 = dot(p, p);
    if (r2 > 1.0) discard;
    float r = sqrt(r2);

    float core = exp(-r2 * 18.0);
    float halo = exp(-r * 4.2) * 0.72;
    float outer = pow(max(0.0, 1.0 - r), 2.6) * 0.24;

    float spikes = 0.0;
    if (vSpike > 0.01) {
        float sx = exp(-abs(p.y) * 24.0) * exp(-abs(p.x) * 3.1);
        float sy = exp(-abs(p.x) * 24.0) * exp(-abs(p.y) * 3.1);
        vec2 pr = vec2(p.x + p.y, p.x - p.y) * 0.7071;
        float sd = (exp(-abs(pr.y) * 30.0) * exp(-abs(pr.x) * 5.2)
                  + exp(-abs(pr.x) * 30.0) * exp(-abs(pr.y) * 5.2)) * 0.35;
        spikes = (sx + sy + sd) * vSpike * 0.88;
    }

    if (uIsDark > 0.5) {
        vec3 hotCore = mix(vColor, uCoreColor.rgb, 0.72);
        vec3 col = hotCore * core * 1.55 + vColor * (halo + outer + spikes);
        col *= vBrightness;
        float alpha = clamp((core + halo + outer + spikes) * vBrightness, 0.0, 1.0);
        fragColor = vec4(col, alpha);
    } else {
        // 浅色主题：更深邃饱满的主题色恒星核 + 清晰四芒衍射光晕（Premultiplied Alpha）
        float shapeA = clamp((core * 1.45 + halo * 0.78 + outer * 0.30 + spikes * 1.10) * clamp(vBrightness, 0.35, 1.35), 0.0, 1.0);
        vec3 deepCore = mix(vColor, uCoreColor.rgb, 0.42);
        vec3 col = mix(vColor, deepCore, clamp(core * 1.35, 0.0, 1.0));
        fragColor = vec4(col * shapeA, shapeA);
    }
}
)";

// ─── 3D 屏幕空间抗锯齿粗线段（绕过 GLES glLineWidth=1px 驱动上限，真加粗发光丝带） ───

constexpr const char* kLineVert = R"(#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aOther;
layout(location = 2) in vec4 aColor;
layout(location = 3) in float aSide;
layout(location = 4) in float aWidth;

uniform mat4 uViewProj;
uniform vec2 uViewport;
uniform float uPixelRatio;

out vec4 vColor;
out float vSide;

void main() {
    vec4 clipA = uViewProj * vec4(aPos, 1.0);
    vec4 clipB = uViewProj * vec4(aOther, 1.0);

    // 防止顶点在近裁剪面后方导致屏幕方向反转
    if (clipA.w < 0.08 && clipB.w < 0.08) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        vColor = vec4(0.0);
        vSide = 0.0;
        return;
    }

    float safeWA = max(clipA.w, 0.08);
    float safeWB = max(clipB.w, 0.08);
    vec2 ndcA = clipA.xy / safeWA;
    vec2 ndcB = clipB.xy / safeWB;

    vec2 screenDir = (ndcB - ndcA) * uViewport;
    float len = length(screenDir);
    float dirSign = aWidth >= 0.0 ? 1.0 : -1.0;
    vec2 dir = (len > 1e-4 ? (screenDir / len) : vec2(1.0, 0.0)) * dirSign;
    vec2 normalPx = vec2(-dir.y, dir.x);

    // 扩宽 0.75px 留给片元抗锯齿羽化边缘，线条纤细利落
    float halfWidthPx = max(abs(aWidth) * uPixelRatio * 0.5, 0.65) + 0.75;
    vec2 offsetNdc = (normalPx * aSide * halfWidthPx) / (uViewport * 0.5);

    gl_Position = vec4(clipA.xy + offsetNdc * clipA.w, clipA.z, clipA.w);
    vColor = aColor;
    vSide = aSide;
}
)";

constexpr const char* kLineFrag = R"(#version 300 es
precision highp float;

in vec4 vColor;
in float vSide;
out vec4 fragColor;

void main() {
    float edge = abs(vSide);
    float aa = 1.0 - smoothstep(0.52, 1.0, edge);
    float coreBoost = 1.0 + 0.22 * exp(-edge * edge * 6.0);
    float a = clamp(vColor.a * aa, 0.0, 1.0);
    vec3 col = clamp(vColor.rgb * coreBoost, 0.0, 1.0);
    fragColor = vec4(col * a, a);
}
)";

// ─── 3D 动态引力粒子流 ────────────────────────────────────────────────────────

constexpr const char* kParticleVert = R"(#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aColor;
layout(location = 2) in float aSize;
layout(location = 3) in float aBrightness;
layout(location = 4) in float aPhase;
layout(location = 5) in float aExtra;

uniform mat4 uViewProj;
uniform float uTime;
uniform float uPixelScale;

out vec3 vColor;
out float vAlpha;

void main() {
    vec4 clip = uViewProj * vec4(aPos, 1.0);
    gl_Position = clip;
    float w = max(clip.w, 0.35);
    float pulse = 0.74 + 0.26 * sin(uTime * 3.8 + aPhase * 6.28318);
    gl_PointSize = clamp((aSize * uPixelScale) / w, 2.2, 44.0);
    vColor = aColor;
    vAlpha = aBrightness * pulse;
}
)";

constexpr const char* kParticleFrag = R"(#version 300 es
precision highp float;

in vec3 vColor;
in float vAlpha;

uniform float uIsDark;

out vec4 fragColor;

void main() {
    vec2 p = gl_PointCoord * 2.0 - 1.0;
    float r2 = dot(p, p);
    if (r2 > 1.0) discard;
    float glow = exp(-r2 * 5.2);
    float core = exp(-r2 * 16.0);
    if (uIsDark > 0.5) {
        vec3 col = (vColor * glow + vec3(1.0) * core * 0.45) * vAlpha;
        fragColor = vec4(col, clamp(glow * vAlpha, 0.0, 1.0));
    } else {
        float a = clamp((glow * 0.78 + core * 0.35) * vAlpha, 0.0, 0.92);
        fragColor = vec4(vColor * a, a);
    }
}
)";

GLuint compileShader(GLenum type, const char* source) {
    const GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &source, nullptr);
    glCompileShader(shader);
    GLint compiled = 0;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &compiled);
    if (compiled == GL_TRUE) return shader;
    char log[512]{};
    glGetShaderInfoLog(shader, sizeof(log), nullptr, log);
    __android_log_print(ANDROID_LOG_ERROR, "GlStarfieldRenderer", "Shader compile failed: %s", log);
    glDeleteShader(shader);
    return 0;
}

GLuint linkProgram(const char* vertSrc, const char* fragSrc) {
    const GLuint vs = compileShader(GL_VERTEX_SHADER, vertSrc);
    const GLuint fs = compileShader(GL_FRAGMENT_SHADER, fragSrc);
    if (vs == 0 || fs == 0) {
        if (vs != 0) glDeleteShader(vs);
        if (fs != 0) glDeleteShader(fs);
        return 0;
    }
    const GLuint program = glCreateProgram();
    glAttachShader(program, vs);
    glAttachShader(program, fs);
    glLinkProgram(program);
    glDeleteShader(vs);
    glDeleteShader(fs);
    GLint linked = 0;
    glGetProgramiv(program, GL_LINK_STATUS, &linked);
    if (linked == GL_TRUE) return program;
    char log[512]{};
    glGetProgramInfoLog(program, sizeof(log), nullptr, log);
    __android_log_print(ANDROID_LOG_ERROR, "GlStarfieldRenderer", "Program link failed: %s", log);
    glDeleteProgram(program);
    return 0;
}

void setupStarPointVao(GLuint& vao, GLuint& vbo) {
    glGenVertexArrays(1, &vao);
    glGenBuffers(1, &vbo);
    glBindVertexArray(vao);
    glBindBuffer(GL_ARRAY_BUFFER, vbo);
    constexpr GLsizei stride = static_cast<GLsizei>(sizeof(StarPoint3D));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(StarPoint3D, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(StarPoint3D, r)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 1, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(StarPoint3D, size)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 1, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(StarPoint3D, brightness)));
    glEnableVertexAttribArray(4);
    glVertexAttribPointer(4, 1, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(StarPoint3D, twinklePhase)));
    glEnableVertexAttribArray(5);
    glVertexAttribPointer(5, 1, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(StarPoint3D, spikeStrength)));
    glBindVertexArray(0);
}

}  // namespace

GlStarfieldRenderer::~GlStarfieldRenderer() {
    destroy();
}

bool GlStarfieldRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    nebulaProgram_ = linkProgram(kFullscreenVert, kNebulaFrag);
    starProgram_ = linkProgram(kStarVert, kStarFrag);
    lineProgram_ = linkProgram(kLineVert, kLineFrag);
    particleProgram_ = linkProgram(kParticleVert, kParticleFrag);

    if (nebulaProgram_ == 0 || starProgram_ == 0 || lineProgram_ == 0 || particleProgram_ == 0) {
        destroy();
        initialized_ = true;
        ready_ = false;
        return false;
    }

    nebCamForwardLoc_ = glGetUniformLocation(nebulaProgram_, "uCamForward");
    nebCamRightLoc_ = glGetUniformLocation(nebulaProgram_, "uCamRight");
    nebCamUpLoc_ = glGetUniformLocation(nebulaProgram_, "uCamUp");
    nebTanHalfFovLoc_ = glGetUniformLocation(nebulaProgram_, "uTanHalfFov");
    nebAspectLoc_ = glGetUniformLocation(nebulaProgram_, "uAspect");
    nebTimeLoc_ = glGetUniformLocation(nebulaProgram_, "uTime");
    nebIntensityLoc_ = glGetUniformLocation(nebulaProgram_, "uIntensity");
    nebWarpLoc_ = glGetUniformLocation(nebulaProgram_, "uWarp");
    nebIsDarkLoc_ = glGetUniformLocation(nebulaProgram_, "uIsDark");
    nebTransparentLoc_ = glGetUniformLocation(nebulaProgram_, "uTransparentBg");
    nebBgColorLoc_ = glGetUniformLocation(nebulaProgram_, "uBgColor");
    nebPrimaryLoc_ = glGetUniformLocation(nebulaProgram_, "uPrimary");
    nebSecondaryLoc_ = glGetUniformLocation(nebulaProgram_, "uSecondary");
    nebTertiaryLoc_ = glGetUniformLocation(nebulaProgram_, "uTertiary");

    starViewProjLoc_ = glGetUniformLocation(starProgram_, "uViewProj");
    starTimeLoc_ = glGetUniformLocation(starProgram_, "uTime");
    starPixelScaleLoc_ = glGetUniformLocation(starProgram_, "uPixelScale");
    starWarpLoc_ = glGetUniformLocation(starProgram_, "uWarp");
    starIsDarkLoc_ = glGetUniformLocation(starProgram_, "uIsDark");
    starCoreColorLoc_ = glGetUniformLocation(starProgram_, "uCoreColor");

    lineViewProjLoc_ = glGetUniformLocation(lineProgram_, "uViewProj");
    lineViewportLoc_ = glGetUniformLocation(lineProgram_, "uViewport");
    linePixelRatioLoc_ = glGetUniformLocation(lineProgram_, "uPixelRatio");

    partViewProjLoc_ = glGetUniformLocation(particleProgram_, "uViewProj");
    partTimeLoc_ = glGetUniformLocation(particleProgram_, "uTime");
    partPixelScaleLoc_ = glGetUniformLocation(particleProgram_, "uPixelScale");
    partIsDarkLoc_ = glGetUniformLocation(particleProgram_, "uIsDark");

    glGenVertexArrays(1, &emptyVao_);
    setupStarPointVao(starVao_, starVbo_);
    setupStarPointVao(particleVao_, particleVbo_);

    glGenVertexArrays(1, &lineVao_);
    glGenBuffers(1, &lineVbo_);
    glBindVertexArray(lineVao_);
    glBindBuffer(GL_ARRAY_BUFFER, lineVbo_);
    // 每个展开顶点 12 floats: pos(3) + other(3) + color(4) + side(1) + width(1)
    constexpr GLsizei lineStride = static_cast<GLsizei>(12 * sizeof(float));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<const void*>(0));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<const void*>(3 * sizeof(float)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 4, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<const void*>(6 * sizeof(float)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 1, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<const void*>(10 * sizeof(float)));
    glEnableVertexAttribArray(4);
    glVertexAttribPointer(4, 1, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<const void*>(11 * sizeof(float)));
    glBindVertexArray(0);

    ready_ = true;
    return true;
}

void GlStarfieldRenderer::uploadStars(const Starfield3DScene& scene) {
    if (scene.starsRevision == uploadedStarsRev_) return;
    uploadedStarsRev_ = scene.starsRevision;
    starCount_ = static_cast<GLsizei>(scene.stars.size());
    glBindBuffer(GL_ARRAY_BUFFER, starVbo_);
    if (!scene.stars.empty()) {
        glBufferData(
            GL_ARRAY_BUFFER,
            static_cast<GLsizeiptr>(scene.stars.size() * sizeof(StarPoint3D)),
            scene.stars.data(),
            GL_DYNAMIC_DRAW
        );
    }
}

void GlStarfieldRenderer::uploadLines(const Starfield3DScene& scene) {
    if (scene.linesRevision == uploadedLinesRev_) return;
    uploadedLinesRev_ = scene.linesRevision;
    const std::size_t segCount = scene.lines.size() / 2;
    lineExpanded_.clear();
    lineExpanded_.reserve(segCount * 6 * 12);
    auto pushVert = [this](const StarLine3D& self, const StarLine3D& other, float side, float widthSigned) {
        lineExpanded_.insert(lineExpanded_.end(), {
            self.x, self.y, self.z,
            other.x, other.y, other.z,
            self.r, self.g, self.b, self.a,
            side, widthSigned,
        });
    };
    for (std::size_t i = 0; i + 1 < scene.lines.size(); i += 2) {
        const auto& a = scene.lines[i];
        const auto& b = scene.lines[i + 1];
        const float wa = std::max(a.width, 0.5F);
        const float wb = -std::max(b.width, 0.5F);
        // 2 triangles per segment: (a-, a+, b+), (a-, b+, b-)
        // B 端用负 width 翻转切线方向，保持 vSide 在左右两侧严格一致无扭转
        pushVert(a, b, -1.0F, wa);
        pushVert(a, b,  1.0F, wa);
        pushVert(b, a,  1.0F, wb);
        pushVert(a, b, -1.0F, wa);
        pushVert(b, a,  1.0F, wb);
        pushVert(b, a, -1.0F, wb);
    }
    lineVertexCount_ = static_cast<GLsizei>(segCount * 6);
    glBindBuffer(GL_ARRAY_BUFFER, lineVbo_);
    if (!lineExpanded_.empty()) {
        glBufferData(
            GL_ARRAY_BUFFER,
            static_cast<GLsizeiptr>(lineExpanded_.size() * sizeof(float)),
            lineExpanded_.data(),
            GL_DYNAMIC_DRAW
        );
    }
}

void GlStarfieldRenderer::uploadParticles(const Starfield3DScene& scene) {
    if (scene.particlesRevision == uploadedParticlesRev_) return;
    uploadedParticlesRev_ = scene.particlesRevision;
    particleCount_ = static_cast<GLsizei>(scene.particles.size());
    glBindBuffer(GL_ARRAY_BUFFER, particleVbo_);
    if (!scene.particles.empty()) {
        glBufferData(
            GL_ARRAY_BUFFER,
            static_cast<GLsizeiptr>(scene.particles.size() * sizeof(StarPoint3D)),
            scene.particles.data(),
            GL_STREAM_DRAW
        );
    }
}

void GlStarfieldRenderer::draw(const Starfield3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (width <= 0 || height <= 0 || !ensureInitialized()) return;

    uploadStars(scene);
    uploadLines(scene);
    uploadParticles(scene);

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);
    glDisable(GL_CULL_FACE);
    glDisable(GL_DEPTH_TEST);
    glDepthMask(GL_FALSE);

    const float aspect = static_cast<float>(width) / static_cast<float>(std::max(1, height));
    const float fovRad = std::clamp(scene.fovDegrees, 24.0F, 95.0F) * 0.0174532925F;
    const float tanHalfFov = std::tan(fovRad * 0.5F);

    const Vec3 forward = (scene.cameraTarget - scene.cameraPos).normalized();
    const Vec3 right = forward.cross(scene.cameraUp).normalized();
    const Vec3 up = right.cross(forward).normalized();

    // 1. 3D 射线星云与银河薄纱（透明模式输出 Premultiplied Alpha，完整透出 App 真实主题背景）
    glDisable(GL_BLEND);
    glUseProgram(nebulaProgram_);
    glUniform3f(nebCamForwardLoc_, forward.x, forward.y, forward.z);
    glUniform3f(nebCamRightLoc_, right.x, right.y, right.z);
    glUniform3f(nebCamUpLoc_, up.x, up.y, up.z);
    glUniform1f(nebTanHalfFovLoc_, tanHalfFov);
    glUniform1f(nebAspectLoc_, aspect);
    glUniform1f(nebTimeLoc_, scene.time);
    glUniform1f(nebIntensityLoc_, scene.nebulaIntensity);
    glUniform1f(nebWarpLoc_, scene.warpFactor);
    glUniform1f(nebIsDarkLoc_, scene.isDarkTheme);
    glUniform1f(nebTransparentLoc_, scene.transparentBackground ? 1.0F : 0.0F);
    glUniform4fv(nebBgColorLoc_, 1, scene.bgColor.data());
    glUniform4fv(nebPrimaryLoc_, 1, scene.nebulaPrimary.data());
    glUniform4fv(nebSecondaryLoc_, 1, scene.nebulaSecondary.data());
    glUniform4fv(nebTertiaryLoc_, 1, scene.nebulaTertiary.data());
    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    const Mat4 view = Mat4::lookAt(scene.cameraPos, scene.cameraTarget, up);
    const Mat4 proj = Mat4::perspective(fovRad, aspect, 0.25F, 260.0F);
    const Mat4 viewProj = proj * view;
    const float pixelScale = static_cast<float>(std::min(width, height)) * 0.44F / tanHalfFov;

    glEnable(GL_BLEND);
    if (scene.isDarkTheme > 0.5F) {
        // 深色主题：Additive 发光叠色，配合双 Pass Bloom
        glBlendFuncSeparate(GL_ONE, GL_ONE, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    } else {
        // 浅色主题：Premultiplied 正常混合，使主题色/互补色/三角色/反色星图清晰锐利不泛白
        glBlendFuncSeparate(GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    }

    // 2. 3D 屏幕空间抗锯齿粗星座连线 / 黄道星环 / 引力轴线
    if (lineVertexCount_ > 0) {
        glUseProgram(lineProgram_);
        glUniformMatrix4fv(lineViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform2f(lineViewportLoc_, static_cast<float>(width), static_cast<float>(height));
        const float pixelRatio = std::clamp(static_cast<float>(std::min(width, height)) / 420.0F, 1.0F, 4.0F);
        glUniform1f(linePixelRatioLoc_, pixelRatio);
        glBindVertexArray(lineVao_);
        glDrawArrays(GL_TRIANGLES, 0, lineVertexCount_);
    }

    // 3. 3D 恒星（主题色温融合 + 反色高对比核 + 四芒衍射星芒）
    if (starCount_ > 0) {
        glUseProgram(starProgram_);
        glUniformMatrix4fv(starViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform1f(starTimeLoc_, scene.time);
        glUniform1f(starPixelScaleLoc_, pixelScale);
        glUniform1f(starWarpLoc_, scene.warpFactor);
        glUniform1f(starIsDarkLoc_, scene.isDarkTheme);
        glUniform4fv(starCoreColorLoc_, 1, scene.invertedCoreColor.data());
        glBindVertexArray(starVao_);
        glDrawArrays(GL_POINTS, 0, starCount_);
    }

    // 4. 3D 动态引力粒子流（合盘双色共振桥 / 跃迁流光）
    if (particleCount_ > 0) {
        glUseProgram(particleProgram_);
        glUniformMatrix4fv(partViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform1f(partTimeLoc_, scene.time);
        glUniform1f(partPixelScaleLoc_, pixelScale);
        glUniform1f(partIsDarkLoc_, scene.isDarkTheme);
        glBindVertexArray(particleVao_);
        glDrawArrays(GL_POINTS, 0, particleCount_);
    }

    glBindVertexArray(0);
    glDepthMask(GL_TRUE);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlStarfieldRenderer::destroy() {
    if (nebulaProgram_ != 0) glDeleteProgram(nebulaProgram_);
    if (starProgram_ != 0) glDeleteProgram(starProgram_);
    if (lineProgram_ != 0) glDeleteProgram(lineProgram_);
    if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    if (starVao_ != 0) glDeleteVertexArrays(1, &starVao_);
    if (starVbo_ != 0) glDeleteBuffers(1, &starVbo_);
    if (lineVao_ != 0) glDeleteVertexArrays(1, &lineVao_);
    if (lineVbo_ != 0) glDeleteBuffers(1, &lineVbo_);
    if (particleVao_ != 0) glDeleteVertexArrays(1, &particleVao_);
    if (particleVbo_ != 0) glDeleteBuffers(1, &particleVbo_);

    nebulaProgram_ = 0;
    starProgram_ = 0;
    lineProgram_ = 0;
    particleProgram_ = 0;
    emptyVao_ = 0;
    starVao_ = 0;
    starVbo_ = 0;
    lineVao_ = 0;
    lineVbo_ = 0;
    particleVao_ = 0;
    particleVbo_ = 0;
    uploadedStarsRev_ = 0;
    uploadedLinesRev_ = 0;
    uploadedParticlesRev_ = 0;
    starCount_ = 0;
    lineVertexCount_ = 0;
    particleCount_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
