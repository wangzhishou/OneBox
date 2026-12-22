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

// 在天球方向上采样连续的三维噪声，镜头旋转时没有接缝或屏幕空间滑动。
constexpr const char* kNebulaFrag = R"(#version 300 es
precision highp float;
in vec2 vNdc;

uniform vec3 uCamForward;
uniform vec3 uCamRight;
uniform vec3 uCamUp;
uniform float uTanHalfFov;
uniform float uAspect;
uniform highp sampler3D uNoise;
uniform float uIntensity;
uniform float uWarp;
uniform vec4 uBgColor;
uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uTertiary;

out vec4 fragColor;

float noise3(vec3 p) {
    return texture(uNoise, p / 64.0).r - 0.5;
}

void main() {
    vec3 dir = normalize(uCamForward + (uCamRight * vNdc.x * uAspect + uCamUp * vNdc.y) * uTanHalfFov);
    vec3 p = dir * 3.2;
    vec3 bend = vec3(noise3(p), noise3(p + 17.3), noise3(p - 9.7));
    p += bend * 0.68;
    float cloud = 0.0;
    float amplitude = 1.0;
    for (int i = 0; i < 7; ++i) {
        cloud += noise3(p) * amplitude;
        p = p.yzx * 2.13 + vec3(1.7, -3.1, 2.7);
        amplitude *= 0.65;
    }
    float latitude = dot(dir, normalize(vec3(0.28, 0.84, -0.46)));
    float d = latitude + 0.14 * bend.x + cloud * 0.065;
    float band = exp(-d * d * 18.0);
    float filaments = exp(-abs(d + 0.12 * bend.z) * 13.0);
    float dust = smoothstep(-0.24, 0.40, cloud);
    float rift = exp(-abs(d - cloud * 0.15) * 42.0);
    float veil = (0.20 + 0.31 * band + 0.35 * filaments) * (0.12 + dust * dust);
    veil *= 1.0 - rift * 0.78;

    vec3 cool = mix(uPrimary.rgb, uTertiary.rgb, smoothstep(-0.28, 0.26, bend.y));
    vec3 tint = mix(cool, uSecondary.rgb, smoothstep(-0.18, 0.40, bend.z + 0.35 * cloud));
    vec3 color = uBgColor.rgb * vec3(0.35, 0.48, 0.95);
    color += vec3(0.014, 0.028, 0.085) * (1.0 + dust);
    color += (tint * tint * 0.58 + vec3(0.016, 0.05, 0.16)) * veil * uIntensity;
    color += cool * filaments * dust * dust * 0.15;
    // 银河带以外也保留一层稀薄的发射星云，避免小视场只剩大片纯色。
    float wisp = exp(-abs(cloud - bend.x - 0.14) * 7.0);
    color += (uTertiary.rgb * uTertiary.rgb) * (1.0 - band) * wisp * dust * 0.15 * uIntensity;
    float vignette = dot(vNdc, vNdc);
    color *= 1.0 - 0.42 * smoothstep(0.25, 1.85, vignette);
    color += uPrimary.rgb * uWarp * 0.12 * smoothstep(0.05, 1.1, vignette);
    fragColor = vec4(color, 1.0);
}
)";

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
uniform bool uBackground;

out vec3 vColor;
out float vBrightness;
out float vSpike;

void main() {
    vec4 clip = uViewProj * vec4(aPos, 1.0);
    gl_Position = clip;

    float pulse = sin(uTime * (0.9 + fract(aTwinklePhase) * 1.6) + aTwinklePhase * 6.28318);
    vColor = aColor;
    if (uBackground) {
        gl_PointSize = max(1.5, aSize * uPixelScale * 2.15);
        vBrightness = aBrightness * (0.94 + 0.14 * pulse);
    } else {
        // 点精灵包含光晕，星核只占中心一小部分。按深度衰减，避免远近星全被钳到同一尺寸。
        float scale = sqrt(30.0 / max(clip.w, 2.0));
        gl_PointSize = clamp(aSize * uPixelScale * 15.0 * scale * (1.0 + uWarp * 0.16), 3.0, 256.0);
        vBrightness = aBrightness * (0.96 + 0.04 * pulse);
    }
    vSpike = aSpike;
}
)";

constexpr const char* kStarFrag = R"(#version 300 es
precision highp float;

in vec3 vColor;
in float vBrightness;
in float vSpike;
uniform vec4 uCoreColor;
uniform bool uBackground;
out vec4 fragColor;

void main() {
    vec2 p = abs(gl_PointCoord * 2.0 - 1.0);
    float r2 = dot(p, p);
    if (uBackground) {
        float point = exp(-r2 * 5.5) * vBrightness;
        fragColor = vec4(vColor * point, point);
        return;
    }
    float r = sqrt(r2);
    float core = 1.0 - smoothstep(0.055, 0.13, r);
    float corona = 0.82 * exp(-r2 * 53.0) + 0.32 * exp(-r * 3.9);
    float rays = exp(-min(p.x, p.y) * 72.0) * exp(-r * 2.65);
    rays += 0.23 * exp(-abs(p.x - p.y) * 56.0 - r * 5.2);
    float glow = (corona + rays * vSpike * 1.5) * (1.0 - smoothstep(0.73, 1.0, r));
    vec3 light = mix(vColor * vColor, vColor, 0.16) * glow;
    light += mix(uCoreColor.rgb, vec3(1.0), 0.80) * core;
    fragColor = vec4(light * vBrightness, clamp((glow + core) * vBrightness, 0.0, 1.0));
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
    float halfWidthPx = max(abs(aWidth) * uPixelRatio * 0.5, 0.45) + 0.75;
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
    float aa = 1.0 - smoothstep(0.23, 1.0, edge);
    float a = vColor.a * aa;
    vec3 col = vColor.rgb;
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


out vec4 fragColor;

void main() {
    vec2 p = gl_PointCoord * 2.0 - 1.0;
    float r2 = dot(p, p);
    if (r2 > 1.0) discard;
    float glow = exp(-r2 * 5.2);
    float core = exp(-r2 * 16.0);
    vec3 col = (vColor * glow + vec3(1.0) * core * 0.45) * vAlpha;
    fragColor = vec4(col, clamp(glow * vAlpha, 0.0, 1.0));
}
)";

// 256 KiB 单通道纹理，硬件三线性插值替代逐片元计算每层噪声的 8 个哈希。
GLuint createNoiseTexture() {
    constexpr int side = 64;
    std::vector<GLubyte> data(side * side * side);
    std::uint32_t seed = 0x6b17ead3U;
    for (auto& value : data) {
        seed ^= seed << 13;
        seed ^= seed >> 17;
        seed ^= seed << 5;
        value = static_cast<GLubyte>(seed >> 24);
    }
    GLuint texture = 0;
    glGenTextures(1, &texture);
    glBindTexture(GL_TEXTURE_3D, texture);
    glTexImage3D(GL_TEXTURE_3D, 0, GL_R8, side, side, side, 0, GL_RED, GL_UNSIGNED_BYTE, data.data());
    glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glBindTexture(GL_TEXTURE_3D, 0);
    return texture;
}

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
    nebNoiseLoc_ = glGetUniformLocation(nebulaProgram_, "uNoise");
    nebIntensityLoc_ = glGetUniformLocation(nebulaProgram_, "uIntensity");
    nebWarpLoc_ = glGetUniformLocation(nebulaProgram_, "uWarp");
    nebBgColorLoc_ = glGetUniformLocation(nebulaProgram_, "uBgColor");
    nebPrimaryLoc_ = glGetUniformLocation(nebulaProgram_, "uPrimary");
    nebSecondaryLoc_ = glGetUniformLocation(nebulaProgram_, "uSecondary");
    nebTertiaryLoc_ = glGetUniformLocation(nebulaProgram_, "uTertiary");

    starViewProjLoc_ = glGetUniformLocation(starProgram_, "uViewProj");
    starTimeLoc_ = glGetUniformLocation(starProgram_, "uTime");
    starPixelScaleLoc_ = glGetUniformLocation(starProgram_, "uPixelScale");
    starWarpLoc_ = glGetUniformLocation(starProgram_, "uWarp");
    starBackgroundLoc_ = glGetUniformLocation(starProgram_, "uBackground");
    starCoreColorLoc_ = glGetUniformLocation(starProgram_, "uCoreColor");

    lineViewProjLoc_ = glGetUniformLocation(lineProgram_, "uViewProj");
    lineViewportLoc_ = glGetUniformLocation(lineProgram_, "uViewport");
    linePixelRatioLoc_ = glGetUniformLocation(lineProgram_, "uPixelRatio");

    partViewProjLoc_ = glGetUniformLocation(particleProgram_, "uViewProj");
    partTimeLoc_ = glGetUniformLocation(particleProgram_, "uTime");
    partPixelScaleLoc_ = glGetUniformLocation(particleProgram_, "uPixelScale");

    glGenVertexArrays(1, &emptyVao_);
    noiseTexture_ = createNoiseTexture();
    setupStarPointVao(backgroundVao_, backgroundVbo_);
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
    const float tanHalfFov = std::clamp(std::max(scene.framing.x / aspect, scene.framing.y), 0.14F, 1.65F);
    const float fovRad = 2.0F * std::atan(tanHalfFov);
    const float pixelRatio = std::clamp(static_cast<float>(std::min(width, height)) / 420.0F, 1.0F, 4.0F);

    const Vec3 forward = (scene.cameraTarget - scene.cameraPos).normalized();
    const Vec3 right = forward.cross(scene.cameraUp).normalized();
    const Vec3 up = right.cross(forward).normalized();

    // 1. 天球星云和远星共用方向与视角，忽略轨道相机位移。
    glDisable(GL_BLEND);
    glUseProgram(nebulaProgram_);
    glUniform3f(nebCamForwardLoc_, forward.x, forward.y, forward.z);
    glUniform3f(nebCamRightLoc_, right.x, right.y, right.z);
    glUniform3f(nebCamUpLoc_, up.x, up.y, up.z);
    glUniform1f(nebTanHalfFovLoc_, tanHalfFov);
    glUniform1f(nebAspectLoc_, aspect);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_3D, noiseTexture_);
    glUniform1i(nebNoiseLoc_, 0);
    glUniform1f(nebIntensityLoc_, scene.nebulaIntensity);
    glUniform1f(nebWarpLoc_, scene.warpFactor);
    glUniform4fv(nebBgColorLoc_, 1, scene.bgColor.data());
    glUniform4fv(nebPrimaryLoc_, 1, scene.nebulaPrimary.data());
    glUniform4fv(nebSecondaryLoc_, 1, scene.nebulaSecondary.data());
    glUniform4fv(nebTertiaryLoc_, 1, scene.nebulaTertiary.data());
    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    const Mat4 view = Mat4::lookAt(scene.cameraPos, scene.cameraTarget, up);
    const Mat4 proj = Mat4::perspective(fovRad, aspect, 0.25F, 260.0F);
    const Mat4 viewProj = proj * view;
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_ONE, GL_ONE, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    glUseProgram(starProgram_);
    glUniform1f(starTimeLoc_, scene.time);
    glUniform1f(starPixelScaleLoc_, pixelRatio);
    glUniform1f(starWarpLoc_, scene.warpFactor);
    glUniform4fv(starCoreColorLoc_, 1, scene.invertedCoreColor.data());
    if (backgroundCount_ == 0 && !scene.backgroundStars.empty()) {
        backgroundCount_ = static_cast<GLsizei>(scene.backgroundStars.size());
        glBindBuffer(GL_ARRAY_BUFFER, backgroundVbo_);
        glBufferData(GL_ARRAY_BUFFER, backgroundCount_ * sizeof(StarPoint3D),
                     scene.backgroundStars.data(), GL_STATIC_DRAW);
    }
    if (backgroundCount_ > 0) {
        const Mat4 sky = proj * Mat4::lookAt({}, forward, up);
        glUniformMatrix4fv(starViewProjLoc_, 1, GL_FALSE, sky.m.data());
        glUniform1i(starBackgroundLoc_, GL_TRUE);
        glBindVertexArray(backgroundVao_);
        glDrawArrays(GL_POINTS, 0, backgroundCount_);
    }

    // 2. 3D 屏幕空间抗锯齿粗星座连线 / 黄道星环 / 引力轴线
    if (lineVertexCount_ > 0) {
        glUseProgram(lineProgram_);
        glUniformMatrix4fv(lineViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform2f(lineViewportLoc_, static_cast<float>(width), static_cast<float>(height));
        glUniform1f(linePixelRatioLoc_, pixelRatio);
        glBindVertexArray(lineVao_);
        glDrawArrays(GL_TRIANGLES, 0, lineVertexCount_);
    }

    // 3. 3D 恒星（主题色温融合 + 反色高对比核 + 四芒衍射星芒）
    if (starCount_ > 0) {
        glUseProgram(starProgram_);
        glUniformMatrix4fv(starViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform1i(starBackgroundLoc_, GL_FALSE);
        glBindVertexArray(starVao_);
        glDrawArrays(GL_POINTS, 0, starCount_);
    }

    // 4. 3D 动态引力粒子流（合盘双色共振桥 / 跃迁流光）
    if (particleCount_ > 0) {
        glUseProgram(particleProgram_);
        glUniformMatrix4fv(partViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform1f(partTimeLoc_, scene.time);
        glUniform1f(partPixelScaleLoc_, pixelRatio * 280.0F);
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
    if (noiseTexture_ != 0) glDeleteTextures(1, &noiseTexture_);
    if (backgroundVao_ != 0) glDeleteVertexArrays(1, &backgroundVao_);
    if (backgroundVbo_ != 0) glDeleteBuffers(1, &backgroundVbo_);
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
    noiseTexture_ = 0;
    backgroundVao_ = 0;
    backgroundVbo_ = 0;
    backgroundCount_ = 0;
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
