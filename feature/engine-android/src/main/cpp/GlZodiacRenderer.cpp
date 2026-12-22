#include "GlZodiacRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <chrono>
#include <cmath>
#include <cstddef>

#include "ZodiacMascotShader.hpp"
#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxZodiac3D";
constexpr float kDegToRad = 3.14159265358979323846F / 180.0F;

constexpr std::array<const char*, GlZodiacRenderer::kZodiacCount> kMascotShaderHeaders{{
    "#version 300 es\n#define MASCOT_ID 0\n",
    "#version 300 es\n#define MASCOT_ID 1\n",
    "#version 300 es\n#define MASCOT_ID 2\n",
    "#version 300 es\n#define MASCOT_ID 3\n",
    "#version 300 es\n#define MASCOT_ID 4\n",
    "#version 300 es\n#define MASCOT_ID 5\n",
    "#version 300 es\n#define MASCOT_ID 6\n",
    "#version 300 es\n#define MASCOT_ID 7\n",
    "#version 300 es\n#define MASCOT_ID 8\n",
    "#version 300 es\n#define MASCOT_ID 9\n",
    "#version 300 es\n#define MASCOT_ID 10\n",
    "#version 300 es\n#define MASCOT_ID 11\n",
}};

GLuint compileShaderParts(GLenum type, const char* const* sources, GLsizei count) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, count, sources, nullptr);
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

GLuint linkProgramParts(const char* vertSrc, const char* const* fragParts, GLsizei fragPartCount) {
    const char* vertParts[1] = {vertSrc};
    GLuint vert = compileShaderParts(GL_VERTEX_SHADER, vertParts, 1);
    GLuint frag = compileShaderParts(GL_FRAGMENT_SHADER, fragParts, fragPartCount);
    if (!vert || !frag) {
        if (vert) glDeleteShader(vert);
        if (frag) glDeleteShader(frag);
        return 0;
    }
    GLuint program = glCreateProgram();
    glAttachShader(program, vert);
    glAttachShader(program, frag);
    glLinkProgram(program);
    glDeleteShader(vert);
    glDeleteShader(frag);
    GLint ok = 0;
    glGetProgramiv(program, GL_LINK_STATUS, &ok);
    if (!ok) {
        char log[1024]{};
        glGetProgramInfoLog(program, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Program link error: %s", log);
        glDeleteProgram(program);
        return 0;
    }
    return program;
}

GLuint linkProgram(const char* vertSrc, const char* fragSrc) {
    const char* fragParts[1] = {fragSrc};
    return linkProgramParts(vertSrc, fragParts, 1);
}

// ─── 1. 地面接触阴影 ─────────────────────────────────────────────────────────

constexpr const char* kZodiacShadowVertex = R"(#version 300 es
precision highp float;

uniform mat4 uViewProj;
uniform vec4 uPlacement; // xyz = 脚底中心, w = 半径

out vec2 vLocal;

void main() {
    vLocal = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 2.0 - 1.0;
    vec3 world = uPlacement.xyz + vec3(vLocal.x, 0.0, vLocal.y) * uPlacement.w;
    gl_Position = uViewProj * vec4(world, 1.0);
}
)";

constexpr const char* kZodiacShadowFragment = R"(#version 300 es
precision highp float;

in vec2 vLocal;
uniform vec4 uTint; // rgb = 阴影色, a = 浓度

out vec4 fragColor;

void main() {
    float d2 = dot(vLocal, vLocal);
    float soft = exp(-d2 * 4.2) * 0.42 + exp(-d2 * 13.0) * 0.46;
    float alpha = soft * (1.0 - smoothstep(0.55, 1.0, d2)) * uTint.a;
    fragColor = vec4(uTint.rgb * alpha, alpha);
}
)";

// ─── 2. 萌兽 SDF 全屏三角形，片元着色器见 ZodiacMascotShader.hpp ──────────────

constexpr const char* kFullscreenVert = R"(#version 300 es
precision highp float;
out vec2 vNdc;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0) : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    vNdc = pos;
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

// ─── 3. 互动迸发粒子着色器 ──────────────────────────────────────────────────

constexpr const char* kZodiacParticleVertex = R"(#version 300 es
precision highp float;

layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aColor;
layout(location=2) in vec4 aParams;

uniform mat4 uViewProj;
uniform float uTime;
uniform float uPixelScale;

out vec3 vColor;
out float vBrightness;
out float vShapeMode;

void main() {
    vec4 clip = uViewProj * vec4(aPos, 1.0);
    gl_Position = clip;
    float depth = max(clip.w, 0.35);
    float pulse = 0.78 + 0.22 * sin(uTime * 3.1 + aParams.z);
    float ptSize = (aParams.x * uPixelScale / depth) * (0.88 + 0.12 * pulse);
    gl_PointSize = clamp(ptSize, 2.5, 58.0);
    vColor = aColor;
    vBrightness = aParams.y * pulse;
    vShapeMode = aParams.w;
}
)";

constexpr const char* kZodiacParticleFragment = R"(#version 300 es
precision highp float;

in vec3 vColor;
in float vBrightness;
in float vShapeMode;

uniform float uIsDark;

out vec4 fragColor;

void main() {
    vec2 p = gl_PointCoord * 2.0 - 1.0;
    float r = length(p);
    if (r > 1.0) discard;

    float shape = 0.0;
    if (vShapeMode < 0.5) {
        float core = exp(-r * r * 7.5);
        float halo = exp(-r * r * 2.1) * 0.52;
        shape = core + halo;
    } else if (vShapeMode < 1.5) {
        float core = exp(-r * r * 8.5);
        float spikeX = exp(-abs(p.y) * 10.5) * exp(-abs(p.x) * 2.6);
        float spikeY = exp(-abs(p.x) * 10.5) * exp(-abs(p.y) * 2.6);
        shape = core + (spikeX + spikeY) * 0.65;
    } else {
        float band = (r - 0.58) * 6.5;
        float ring = exp(-band * band);
        float center = exp(-r * r * 12.0) * 0.35;
        shape = ring + center;
    }

    float edgeFade = 1.0 - smoothstep(0.72, 1.0, r);
    float alpha = clamp(shape * edgeFade * vBrightness * mix(0.76, 1.0, uIsDark), 0.0, 1.0);
    vec3 brightBase = mix(mix(vColor, vec3(1.0), 0.28), vColor * 1.38, uIsDark);
    vec3 col = brightBase + vec3(0.32) * exp(-r * r * 12.0);
    fragColor = vec4(col * alpha, alpha);
}
)";

constexpr const char* kZodiacBlitFragment = R"(#version 300 es
precision mediump float;

in vec2 vNdc;
uniform sampler2D uTexture;
out vec4 fragColor;

void main() {
    fragColor = texture(uTexture, vNdc * 0.5 + 0.5);
}
)";

// 平板等高分屏像素预算上限（约 200 万像素），超出时在 [0.65, 1.0] 内自适应降采样渲染再双线性合成。
constexpr double kMaxRenderPixels = 2'000'000.0;
constexpr float kMinRenderScale = 0.65F;

struct ScissorRect {
    int x = 0;
    int y = 0;
    int width = 0;
    int height = 0;
    bool visible = false;
};

ScissorRect computeMascotScissor(
    const ZodiacMascotDesc& m,
    float sceneTime,
    const Mat4& viewProj,
    int renderWidth,
    int renderHeight
) {
    constexpr float kFloor = -0.86F;
    constexpr float kPadLocal = 0.05F;
    constexpr int kPadPixels = 4;

    const int idx = ((m.zodiacIndex % 12) + 12) % 12;
    const float xs[2] = {-0.88F - kPadLocal, 0.88F + kPadLocal};
    const float ys[2] = {-0.90F - kPadLocal, (idx == 3 ? 1.44F : 1.22F) + kPadLocal};
    const float zs[2] = {-0.88F - kPadLocal, 0.74F + kPadLocal};

    const float scale = std::max(m.scale, 0.1F);
    const float breath = std::sin(sceneTime * 2.3F + m.animPhase) * 0.010F;
    const float squash = m.squash + breath;
    const float stretchXZ = 1.0F - squash * 0.52F;
    const float stretchY = 1.0F + squash;
    const float lean = m.lean;
    const float cy = std::cos(m.yawRad);
    const float sy = std::sin(m.yawRad);
    const float originX = m.position.x;
    const float originY = m.position.y + m.lift;
    const float originZ = m.position.z;

    float minNdcX = 1e9F;
    float maxNdcX = -1e9F;
    float minNdcY = 1e9F;
    float maxNdcY = -1e9F;

    for (float lx : xs) {
        for (float ly : ys) {
            for (float lz : zs) {
                float ox = lx * stretchXZ;
                float oy = (ly - kFloor) * stretchY;
                float oz = lz * stretchXZ;
                ox += lean * oy;
                oy += kFloor;
                const float rx = cy * ox + sy * oz;
                const float rz = -sy * ox + cy * oz;
                const float wx = originX + rx * scale;
                const float wy = originY + oy * scale;
                const float wz = originZ + rz * scale;

                const float cx = viewProj.m[0] * wx + viewProj.m[4] * wy + viewProj.m[8] * wz + viewProj.m[12];
                const float cY = viewProj.m[1] * wx + viewProj.m[5] * wy + viewProj.m[9] * wz + viewProj.m[13];
                const float cw = viewProj.m[3] * wx + viewProj.m[7] * wy + viewProj.m[11] * wz + viewProj.m[15];
                if (cw <= 0.05F) {
                    return {0, 0, renderWidth, renderHeight, true};
                }
                const float nx = cx / cw;
                const float ny = cY / cw;
                minNdcX = std::min(minNdcX, nx);
                maxNdcX = std::max(maxNdcX, nx);
                minNdcY = std::min(minNdcY, ny);
                maxNdcY = std::max(maxNdcY, ny);
            }
        }
    }

    if (maxNdcX < -1.0F || minNdcX > 1.0F || maxNdcY < -1.0F || minNdcY > 1.0F) {
        return {0, 0, 0, 0, false};
    }

    const int x0 = std::clamp(
        static_cast<int>(std::floor((minNdcX * 0.5F + 0.5F) * static_cast<float>(renderWidth))) - kPadPixels,
        0,
        renderWidth
    );
    const int x1 = std::clamp(
        static_cast<int>(std::ceil((maxNdcX * 0.5F + 0.5F) * static_cast<float>(renderWidth))) + kPadPixels,
        0,
        renderWidth
    );
    const int y0 = std::clamp(
        static_cast<int>(std::floor((minNdcY * 0.5F + 0.5F) * static_cast<float>(renderHeight))) - kPadPixels,
        0,
        renderHeight
    );
    const int y1 = std::clamp(
        static_cast<int>(std::ceil((maxNdcY * 0.5F + 0.5F) * static_cast<float>(renderHeight))) + kPadPixels,
        0,
        renderHeight
    );
    if (x1 <= x0 || y1 <= y0) return {0, 0, 0, 0, false};
    return {x0, y0, x1 - x0, y1 - y0, true};
}

Vec3 normalize3(const Vec3& v) {
    const float len = std::sqrt(v.x * v.x + v.y * v.y + v.z * v.z);
    if (len < 1e-6F) return {0.0F, 0.0F, -1.0F};
    return {v.x / len, v.y / len, v.z / len};
}

Vec3 cross3(const Vec3& a, const Vec3& b) {
    return {a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x};
}

// 头部旋转 Ry·Rx·Rz 的逆。按行写入即为列主序的转置。
std::array<float, 9> headFromBody(const ZodiacMascotDesc& m) {
    const float cy = std::cos(m.headYaw), sy = std::sin(m.headYaw);
    const float cx = std::cos(m.headPitch), sx = std::sin(m.headPitch);
    const float cz = std::cos(m.headRoll), sz = std::sin(m.headRoll);
    return {
        cy * cz + sy * sx * sz, sy * sx * cz - cy * sz, sy * cx,
        cx * sz, cx * cz, -sx,
        cy * sx * sz - sy * cz, sy * sz + cy * sx * cz, cy * cx,
    };
}

}  // namespace

GlZodiacRenderer::~GlZodiacRenderer() {
    destroy();
}

bool GlZodiacRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    shadowProgram_ = linkProgram(kZodiacShadowVertex, kZodiacShadowFragment);
    particleProgram_ = linkProgram(kZodiacParticleVertex, kZodiacParticleFragment);
    if (!shadowProgram_ || !particleProgram_) {
        if (shadowProgram_ != 0) glDeleteProgram(shadowProgram_);
        if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
        shadowProgram_ = particleProgram_ = 0;
        ready_ = false;
        return false;
    }

    shadowViewProjLoc_ = glGetUniformLocation(shadowProgram_, "uViewProj");
    shadowPlacementLoc_ = glGetUniformLocation(shadowProgram_, "uPlacement");
    shadowTintLoc_ = glGetUniformLocation(shadowProgram_, "uTint");

    partViewProjLoc_ = glGetUniformLocation(particleProgram_, "uViewProj");
    partTimeLoc_ = glGetUniformLocation(particleProgram_, "uTime");
    partPixelScaleLoc_ = glGetUniformLocation(particleProgram_, "uPixelScale");
    partIsDarkLoc_ = glGetUniformLocation(particleProgram_, "uIsDark");

    glGenVertexArrays(1, &emptyVao_);

    // Particle VAO/VBO
    glGenVertexArrays(1, &particleVao_);
    glGenBuffers(1, &particleVbo_);
    glBindVertexArray(particleVao_);
    glBindBuffer(GL_ARRAY_BUFFER, particleVbo_);
    constexpr GLsizei partStride = static_cast<GLsizei>(sizeof(ZodiacParticle3D));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, partStride, reinterpret_cast<void*>(offsetof(ZodiacParticle3D, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, partStride, reinterpret_cast<void*>(offsetof(ZodiacParticle3D, r)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 4, GL_FLOAT, GL_FALSE, partStride, reinterpret_cast<void*>(offsetof(ZodiacParticle3D, size)));

    glBindVertexArray(0);
    ready_ = true;
    return true;
}

const GlZodiacRenderer::MascotProgram* GlZodiacRenderer::ensureMascotProgram(int zodiacIndex) {
    const std::size_t idx = static_cast<std::size_t>(((zodiacIndex % 12) + 12) % 12);
    auto& slot = mascotPrograms_[idx];
    if (slot.attempted) return slot.program != 0 ? &slot : nullptr;
    slot.attempted = true;

    const auto start = std::chrono::steady_clock::now();
    const char* fragParts[2] = {kMascotShaderHeaders[idx], kZodiacMascotSdfFragmentBody};
    const GLuint program = linkProgramParts(kFullscreenVert, fragParts, 2);
    const double elapsedMs = std::chrono::duration<double, std::milli>(
        std::chrono::steady_clock::now() - start
    ).count();
    if (!program) {
        __android_log_print(
            ANDROID_LOG_ERROR, kLogTag, "Failed to link mascot #%zu shader (%.1f ms)", idx, elapsedMs
        );
        return nullptr;
    }
    __android_log_print(
        ANDROID_LOG_INFO, kLogTag, "Linked mascot #%zu shader in %.1f ms", idx, elapsedMs
    );

    slot.program = program;
    slot.viewProjLoc = glGetUniformLocation(program, "uViewProj");
    slot.camPosLoc = glGetUniformLocation(program, "uCamPos");
    slot.camForwardLoc = glGetUniformLocation(program, "uCamForward");
    slot.camRightLoc = glGetUniformLocation(program, "uCamRight");
    slot.camUpLoc = glGetUniformLocation(program, "uCamUp");
    slot.tanHalfFovLoc = glGetUniformLocation(program, "uTanHalfFov");
    slot.aspectLoc = glGetUniformLocation(program, "uAspect");
    slot.timeLoc = glGetUniformLocation(program, "uTime");
    slot.isDarkLoc = glGetUniformLocation(program, "uIsDark");
    slot.keyLightLoc = glGetUniformLocation(program, "uKeyLight");
    slot.rimLightLoc = glGetUniformLocation(program, "uRimLight");
    slot.ambientLoc = glGetUniformLocation(program, "uAmbient");
    slot.shadowLoc = glGetUniformLocation(program, "uShadow");
    slot.zeroLoc = glGetUniformLocation(program, "uZero");
    slot.originLoc = glGetUniformLocation(program, "uOrigin");
    slot.transformLoc = glGetUniformLocation(program, "uTransform");
    slot.animLoc = glGetUniformLocation(program, "uAnim");
    slot.poseLoc = glGetUniformLocation(program, "uPose");
    slot.gazeLoc = glGetUniformLocation(program, "uGaze");
    slot.headLoc = glGetUniformLocation(program, "uHead");
    slot.pixelLoc = glGetUniformLocation(program, "uPixel");
    slot.primaryLoc = glGetUniformLocation(program, "uPrimary");
    slot.secondaryLoc = glGetUniformLocation(program, "uSecondary");
    slot.accentLoc = glGetUniformLocation(program, "uAccent");
    slot.creamLoc = glGetUniformLocation(program, "uCream");
    slot.inkLoc = glGetUniformLocation(program, "uInk");
    return &slot;
}

void GlZodiacRenderer::uploadParticles(const Zodiac3DScene& scene) {
    if (scene.particlesRevision == uploadedParticlesRev_) return;
    uploadedParticlesRev_ = scene.particlesRevision;
    particleCount_ = static_cast<GLsizei>(scene.particles.size());
    if (scene.particles.empty()) return;
    glBindBuffer(GL_ARRAY_BUFFER, particleVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.particles.size() * sizeof(ZodiacParticle3D)),
        scene.particles.data(),
        GL_DYNAMIC_DRAW
    );
}

bool GlZodiacRenderer::ensureOffscreenTarget(int width, int height) {
    if (width <= 0 || height <= 0) return false;
    if (blitProgram_ == 0) {
        blitProgram_ = linkProgram(kFullscreenVert, kZodiacBlitFragment);
        if (blitProgram_ == 0) return false;
        blitTexLoc_ = glGetUniformLocation(blitProgram_, "uTexture");
    }
    if (offscreenFbo_ != 0 && offscreenWidth_ == width && offscreenHeight_ == height) {
        return true;
    }

    destroyOffscreenTarget();

    glGenTextures(1, &offscreenColorTex_);
    glBindTexture(GL_TEXTURE_2D, offscreenColorTex_);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glBindTexture(GL_TEXTURE_2D, 0);

    glGenRenderbuffers(1, &offscreenDepthRb_);
    glBindRenderbuffer(GL_RENDERBUFFER, offscreenDepthRb_);
    glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT24, width, height);
    glBindRenderbuffer(GL_RENDERBUFFER, 0);

    glGenFramebuffers(1, &offscreenFbo_);
    glBindFramebuffer(GL_FRAMEBUFFER, offscreenFbo_);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, offscreenColorTex_, 0);
    glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, offscreenDepthRb_);
    const GLenum status = glCheckFramebufferStatus(GL_FRAMEBUFFER);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);

    if (status != GL_FRAMEBUFFER_COMPLETE) {
        __android_log_print(
            ANDROID_LOG_WARN, kLogTag, "Offscreen zodiac target incomplete (0x%x), falling back to native", status
        );
        destroyOffscreenTarget();
        return false;
    }

    offscreenWidth_ = width;
    offscreenHeight_ = height;
    return true;
}

void GlZodiacRenderer::destroyOffscreenTarget() {
    if (offscreenFbo_ != 0) glDeleteFramebuffers(1, &offscreenFbo_);
    if (offscreenColorTex_ != 0) glDeleteTextures(1, &offscreenColorTex_);
    if (offscreenDepthRb_ != 0) glDeleteRenderbuffers(1, &offscreenDepthRb_);
    offscreenFbo_ = 0;
    offscreenColorTex_ = 0;
    offscreenDepthRb_ = 0;
    offscreenWidth_ = 0;
    offscreenHeight_ = 0;
}

void GlZodiacRenderer::draw(const Zodiac3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized()) return;

    const int safeWidth = std::max(1, width);
    const int safeHeight = std::max(1, height);
    int renderWidth = safeWidth;
    int renderHeight = safeHeight;
    bool useScaledTarget = false;

    const double totalPixels = static_cast<double>(safeWidth) * static_cast<double>(safeHeight);
    if (totalPixels > kMaxRenderPixels) {
        const float scale = std::clamp(
            static_cast<float>(std::sqrt(kMaxRenderPixels / totalPixels)),
            kMinRenderScale,
            1.0F
        );
        const int scaledW = std::max(1, static_cast<int>(std::lround(safeWidth * scale)));
        const int scaledH = std::max(1, static_cast<int>(std::lround(safeHeight * scale)));
        if ((scaledW < safeWidth || scaledH < safeHeight) && ensureOffscreenTarget(scaledW, scaledH)) {
            renderWidth = scaledW;
            renderHeight = scaledH;
            useScaledTarget = true;
        }
    } else if (offscreenFbo_ != 0) {
        destroyOffscreenTarget();
    }

    const GLuint targetFbo = useScaledTarget ? offscreenFbo_ : sceneFramebuffer;
    glBindFramebuffer(GL_FRAMEBUFFER, targetFbo);
    glViewport(0, 0, renderWidth, renderHeight);

    uploadParticles(scene);

    const float aspect = static_cast<float>(safeWidth) / static_cast<float>(safeHeight);
    // 窄屏按宽度保留取景空间，阴影与 SDF 射线共用同一个投影。
    const float tanHalfFov = std::tan(scene.fovDegrees * kDegToRad * 0.5F)
        * std::max(1.0F, 0.48F / std::max(aspect, 0.01F));
    const float fovRad = 2.0F * std::atan(tanHalfFov);
    const Mat4 proj = Mat4::perspective(fovRad, aspect, 0.15F, 60.0F);
    const Mat4 view = Mat4::lookAt(scene.cameraPos, scene.cameraTarget, scene.cameraUp);
    const Mat4 viewProj = proj * view;

    glDepthMask(GL_TRUE);
    if (useScaledTarget) {
        glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
    } else {
        glClear(GL_DEPTH_BUFFER_BIT);
    }
    glDisable(GL_CULL_FACE);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    const std::uint32_t mascotCount = std::min<std::uint32_t>(scene.mascotCount, Zodiac3DScene::kMaxMascots);

    // 1. 接触阴影垫在最底层，只混色不写深度；跳起时扩散变淡。
    glDisable(GL_DEPTH_TEST);
    glUseProgram(shadowProgram_);
    glUniformMatrix4fv(shadowViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
    glBindVertexArray(emptyVao_);
    for (std::uint32_t i = 0; i < mascotCount; ++i) {
        const auto& m = scene.mascots[i];
        const float airborne = std::min(1.0F, m.lift * 2.4F);
        glUniform4f(
            shadowPlacementLoc_, m.position.x, scene.floorY, m.position.z + 0.08F * m.scale,
            m.scale * (1.28F + 0.30F * airborne)
        );
        glUniform4f(
            shadowTintLoc_, scene.shadowTint[0] * 0.24F, scene.shadowTint[1] * 0.24F, scene.shadowTint[2] * 0.30F,
            (1.0F - 0.55F * airborne) * (0.62F + 0.30F * scene.isDarkTheme)
        );
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    }

    // 2. 生肖 SDF 写入片元深度，按萌兽屏幕包围盒做 glScissor 裁剪，跳过大面积空白像素。
    if (mascotCount > 0) {
        glEnable(GL_DEPTH_TEST);
        glDepthFunc(GL_LEQUAL);
        glEnable(GL_SCISSOR_TEST);

        const Vec3 camFwd = normalize3({
            scene.cameraTarget.x - scene.cameraPos.x,
            scene.cameraTarget.y - scene.cameraPos.y,
            scene.cameraTarget.z - scene.cameraPos.z,
        });
        const Vec3 camRight = normalize3(cross3(camFwd, scene.cameraUp));
        const Vec3 camUp = normalize3(cross3(camRight, camFwd));

        const float pixelScale = 2.0F * tanHalfFov / static_cast<float>(renderHeight);
        glBindVertexArray(emptyVao_);
        for (std::uint32_t i = 0; i < mascotCount; ++i) {
            const auto& m = scene.mascots[i];
            const ScissorRect scissor = computeMascotScissor(m, scene.time, viewProj, renderWidth, renderHeight);
            if (!scissor.visible) continue;

            const MascotProgram* prog = ensureMascotProgram(m.zodiacIndex);
            if (!prog) continue;

            glScissor(scissor.x, scissor.y, scissor.width, scissor.height);
            glUseProgram(prog->program);
            glUniformMatrix4fv(prog->viewProjLoc, 1, GL_FALSE, viewProj.m.data());
            glUniform3f(prog->camPosLoc, scene.cameraPos.x, scene.cameraPos.y, scene.cameraPos.z);
            glUniform3f(prog->camForwardLoc, camFwd.x, camFwd.y, camFwd.z);
            glUniform3f(prog->camRightLoc, camRight.x, camRight.y, camRight.z);
            glUniform3f(prog->camUpLoc, camUp.x, camUp.y, camUp.z);
            glUniform1f(prog->tanHalfFovLoc, tanHalfFov);
            glUniform1f(prog->aspectLoc, aspect);
            glUniform1f(prog->pixelLoc, pixelScale);
            glUniform1f(prog->timeLoc, scene.time);
            glUniform1f(prog->isDarkLoc, scene.isDarkTheme);
            glUniform4fv(prog->keyLightLoc, 1, scene.keyLightColor.data());
            glUniform4fv(prog->rimLightLoc, 1, scene.rimLightColor.data());
            glUniform4fv(prog->ambientLoc, 1, scene.ambientTint.data());
            glUniform4fv(prog->shadowLoc, 1, scene.shadowTint.data());
            glUniform1i(prog->zeroLoc, 0);
            glUniform3f(prog->originLoc, m.position.x, m.position.y + m.lift, m.position.z);
            glUniform4f(prog->transformLoc, m.yawRad, m.scale, m.squash, m.blink);
            glUniform4f(prog->animLoc, m.energyGlow, m.animPhase, m.earSwing, m.tailWag);
            glUniform4f(prog->poseLoc, m.leftPaw, m.rightPaw, m.mouth, m.lean);
            glUniform2f(prog->gazeLoc, m.gazeX, m.gazeY);
            glUniformMatrix3fv(prog->headLoc, 1, GL_FALSE, headFromBody(m).data());
            glUniform4fv(prog->primaryLoc, 1, m.primaryColor.data());
            glUniform4fv(prog->secondaryLoc, 1, m.secondaryColor.data());
            glUniform4fv(prog->accentLoc, 1, m.accentColor.data());
            glUniform4fv(prog->creamLoc, 1, m.creamColor.data());
            glUniform4fv(prog->inkLoc, 1, m.inkColor.data());
            glDrawArrays(GL_TRIANGLES, 0, 3);
        }
        glDisable(GL_SCISSOR_TEST);
    }

    // 3. 互动粒子（开启深度测试、关闭深度写入）
    glEnable(GL_DEPTH_TEST);
    glDepthMask(GL_FALSE);
    if (particleCount_ > 0) {
        glUseProgram(particleProgram_);
        glUniformMatrix4fv(partViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform1f(partTimeLoc_, scene.time);
        glUniform1f(partPixelScaleLoc_, static_cast<float>(std::min(renderWidth, renderHeight)) * 0.22F);
        glUniform1f(partIsDarkLoc_, scene.isDarkTheme);
        glBindVertexArray(particleVao_);
        glDrawArrays(GL_POINTS, 0, particleCount_);
    }

    // 4. 高分屏缩放合成回主场景 FBO（源纹理已是预乘 Alpha）
    if (useScaledTarget) {
        glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
        glViewport(0, 0, safeWidth, safeHeight);
        glDisable(GL_DEPTH_TEST);
        glDepthMask(GL_FALSE);
        glEnable(GL_BLEND);
        glBlendFuncSeparate(GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glUseProgram(blitProgram_);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, offscreenColorTex_);
        glUniform1i(blitTexLoc_, 0);
        glBindVertexArray(emptyVao_);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        glBindTexture(GL_TEXTURE_2D, 0);
    }

    // 恢复默认渲染状态
    glBindVertexArray(0);
    glDepthMask(GL_TRUE);
    glDisable(GL_DEPTH_TEST);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlZodiacRenderer::destroy() {
    destroyOffscreenTarget();
    if (shadowProgram_ != 0) glDeleteProgram(shadowProgram_);
    for (auto& slot : mascotPrograms_) {
        if (slot.program != 0) glDeleteProgram(slot.program);
        slot = {};
    }
    if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
    if (blitProgram_ != 0) glDeleteProgram(blitProgram_);
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    if (particleVbo_ != 0) glDeleteBuffers(1, &particleVbo_);
    if (particleVao_ != 0) glDeleteVertexArrays(1, &particleVao_);
    shadowProgram_ = particleProgram_ = blitProgram_ = 0;
    emptyVao_ = 0;
    particleVbo_ = particleVao_ = 0;
    particleCount_ = 0;
    uploadedParticlesRev_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
