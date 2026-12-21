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

// ─── 3D 球面星云 + 银河带背景（随 3D 相机/陀螺仪真实视差转动） ──────────────────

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

    // 银河平面倾斜角 (~62.8 deg)
    vec3 galNormal = normalize(vec3(0.28, 0.84, -0.46));
    float galDist = abs(dot(dir, galNormal));
    float milkyWayBand = exp(-galDist * galDist * 14.0);

    float slowT = uTime * 0.035;
    float cloudA = fbm(dir * 2.6 + vec3(slowT, -slowT * 0.6, 0.4));
    float cloudB = fbm(dir * 4.8 - vec3(slowT * 0.5, 0.8, slowT * 0.7));
    float rift = smoothstep(0.32, 0.72, cloudB);

    // 深空基底 + 星云层次
    vec3 col = uBgColor.rgb;
    float radialVignette = 1.0 - 0.25 * clamp(dot(vNdc, vNdc), 0.0, 1.4);
    col *= radialVignette;

    // 银河尘埃光带
    float milkyGlow = milkyWayBand * (0.28 + 0.72 * cloudA) * (1.0 - 0.42 * rift);
    col += mix(uPrimary.rgb, uTertiary.rgb, cloudB) * milkyGlow * 0.26 * uIntensity;

    // 大尺度属性星云（随火/土/风/水或 AI 情绪切换）
    float nebMask1 = smoothstep(0.42, 0.86, cloudA) * (0.45 + 0.55 * milkyWayBand);
    float nebMask2 = smoothstep(0.48, 0.88, cloudB) * (0.35 + 0.65 * (1.0 - galDist));
    col += uPrimary.rgb * nebMask1 * 0.22 * uIntensity;
    col += uSecondary.rgb * nebMask2 * 0.19 * uIntensity;
    col += uTertiary.rgb * (nebMask1 * nebMask2) * 0.28 * uIntensity;

    // 跃迁时的柔和径向星芒
    if (uWarp > 0.01) {
        float r = length(vNdc);
        float angle = atan(vNdc.y, vNdc.x);
        float streak = pow(0.5 + 0.5 * sin(angle * 28.0 + uTime * 9.0), 4.0);
        float warpGlow = smoothstep(0.18, 1.15, r) * streak * uWarp;
        col += mix(uPrimary.rgb, vec3(0.88, 0.94, 1.0), 0.55) * warpGlow * 0.26;
    }

    fragColor = vec4(clamp(col, 0.0, 1.35), 1.0);
}
)";

// ─── 3D 发光星点（真实色温 + 体积核晕 + 光学四芒衍射 + 自然闪烁） ─────────────────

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
    float twinkle = 0.84 + 0.16 * sin(uTime * (1.8 + fract(aTwinklePhase) * 2.4) + aTwinklePhase * 6.28318);
    float perspSize = (aSize * uPixelScale) / w;
    float warpBoost = 1.0 + uWarp * 0.22;
    gl_PointSize = clamp(perspSize * warpBoost, 1.5, 96.0);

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

out vec4 fragColor;

void main() {
    vec2 p = gl_PointCoord * 2.0 - 1.0;
    float r2 = dot(p, p);
    if (r2 > 1.0) discard;
    float r = sqrt(r2);

    // 热白恒星核心 + 指数光晕
    float core = exp(-r2 * 18.0);
    float halo = exp(-r * 4.2) * 0.72;
    float outer = pow(max(0.0, 1.0 - r), 2.6) * 0.24;

    // 亮主星专属四芒星光衍射（十字星芒）
    float spikes = 0.0;
    if (vSpike > 0.01) {
        float sx = exp(-abs(p.y) * 24.0) * exp(-abs(p.x) * 3.1);
        float sy = exp(-abs(p.x) * 24.0) * exp(-abs(p.y) * 3.1);
        // 轻微 45 度次级星芒
        vec2 pr = vec2(p.x + p.y, p.x - p.y) * 0.7071;
        float sd = (exp(-abs(pr.y) * 30.0) * exp(-abs(pr.x) * 5.2)
                  + exp(-abs(pr.x) * 30.0) * exp(-abs(pr.y) * 5.2)) * 0.35;
        spikes = (sx + sy + sd) * vSpike * 0.85;
    }

    vec3 hotCoreColor = mix(vColor, vec3(1.0, 0.99, 0.96), 0.78);
    vec3 col = hotCoreColor * core * 1.45 + vColor * (halo + outer + spikes);
    col *= vBrightness;

    float alpha = clamp((core + halo + outer + spikes) * vBrightness, 0.0, 1.0);
    fragColor = vec4(col, alpha);
}
)";

// ─── 3D 发光星座连线 & 黄道星环 ──────────────────────────────────────────────

constexpr const char* kLineVert = R"(#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec4 aColor;

uniform mat4 uViewProj;

out vec4 vColor;

void main() {
    gl_Position = uViewProj * vec4(aPos, 1.0);
    vColor = aColor;
}
)";

constexpr const char* kLineFrag = R"(#version 300 es
precision highp float;

in vec4 vColor;
out vec4 fragColor;

void main() {
    // Premultiplied additive glow
    fragColor = vec4(vColor.rgb * vColor.a, vColor.a);
}
)";

// ─── 3D 动态引力粒子流（合盘能量桥 / 跃迁流光） ────────────────────────────────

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
    float pulse = 0.72 + 0.28 * sin(uTime * 3.8 + aPhase * 6.28318);
    gl_PointSize = clamp((aSize * uPixelScale) / w, 2.0, 44.0);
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
    nebBgColorLoc_ = glGetUniformLocation(nebulaProgram_, "uBgColor");
    nebPrimaryLoc_ = glGetUniformLocation(nebulaProgram_, "uPrimary");
    nebSecondaryLoc_ = glGetUniformLocation(nebulaProgram_, "uSecondary");
    nebTertiaryLoc_ = glGetUniformLocation(nebulaProgram_, "uTertiary");

    starViewProjLoc_ = glGetUniformLocation(starProgram_, "uViewProj");
    starTimeLoc_ = glGetUniformLocation(starProgram_, "uTime");
    starPixelScaleLoc_ = glGetUniformLocation(starProgram_, "uPixelScale");
    starWarpLoc_ = glGetUniformLocation(starProgram_, "uWarp");

    lineViewProjLoc_ = glGetUniformLocation(lineProgram_, "uViewProj");

    partViewProjLoc_ = glGetUniformLocation(particleProgram_, "uViewProj");
    partTimeLoc_ = glGetUniformLocation(particleProgram_, "uTime");
    partPixelScaleLoc_ = glGetUniformLocation(particleProgram_, "uPixelScale");

    glGenVertexArrays(1, &emptyVao_);
    setupStarPointVao(starVao_, starVbo_);
    setupStarPointVao(particleVao_, particleVbo_);

    glGenVertexArrays(1, &lineVao_);
    glGenBuffers(1, &lineVbo_);
    glBindVertexArray(lineVao_);
    glBindBuffer(GL_ARRAY_BUFFER, lineVbo_);
    constexpr GLsizei lineStride = static_cast<GLsizei>(sizeof(StarLine3D));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<const void*>(offsetof(StarLine3D, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 4, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<const void*>(offsetof(StarLine3D, r)));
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
    lineVertexCount_ = static_cast<GLsizei>(scene.lines.size());
    glBindBuffer(GL_ARRAY_BUFFER, lineVbo_);
    if (!scene.lines.empty()) {
        glBufferData(
            GL_ARRAY_BUFFER,
            static_cast<GLsizeiptr>(scene.lines.size() * sizeof(StarLine3D)),
            scene.lines.data(),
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

    // 1. 3D 射线星云与银河背景
    if (!scene.transparentBackground) {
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
        glUniform4fv(nebBgColorLoc_, 1, scene.bgColor.data());
        glUniform4fv(nebPrimaryLoc_, 1, scene.nebulaPrimary.data());
        glUniform4fv(nebSecondaryLoc_, 1, scene.nebulaSecondary.data());
        glUniform4fv(nebTertiaryLoc_, 1, scene.nebulaTertiary.data());
        glBindVertexArray(emptyVao_);
        glDrawArrays(GL_TRIANGLES, 0, 3);
    }

    const Mat4 view = Mat4::lookAt(scene.cameraPos, scene.cameraTarget, up);
    const Mat4 proj = Mat4::perspective(fovRad, aspect, 0.25F, 260.0F);
    const Mat4 viewProj = proj * view;
    const float pixelScale = static_cast<float>(std::min(width, height)) * 0.44F / tanHalfFov;

    // 启用 Additive Blending 配合 GlRenderer 现成双 Pass Bloom 呈现绝佳星空发光层次
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_ONE, GL_ONE, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    // 2. 3D 星座连线 / 黄道星环 / 引力轴线
    if (lineVertexCount_ > 0) {
        glUseProgram(lineProgram_);
        glUniformMatrix4fv(lineViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glLineWidth(2.4F);
        glBindVertexArray(lineVao_);
        glDrawArrays(GL_LINES, 0, lineVertexCount_);
    }

    // 3. 3D 恒星（色温 + 核晕 + 四芒衍射星芒）
    if (starCount_ > 0) {
        glUseProgram(starProgram_);
        glUniformMatrix4fv(starViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform1f(starTimeLoc_, scene.time);
        glUniform1f(starPixelScaleLoc_, pixelScale);
        glUniform1f(starWarpLoc_, scene.warpFactor);
        glBindVertexArray(starVao_);
        glDrawArrays(GL_POINTS, 0, starCount_);
    }

    // 4. 3D 动态引力粒子流（合盘共振桥 / 星云旋流 / 跃迁粒子）
    if (particleCount_ > 0) {
        glUseProgram(particleProgram_);
        glUniformMatrix4fv(partViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform1f(partTimeLoc_, scene.time);
        glUniform1f(partPixelScaleLoc_, pixelScale);
        glBindVertexArray(particleVao_);
        glDrawArrays(GL_POINTS, 0, particleCount_);
    }

    // 恢复渲染器默认状态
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
