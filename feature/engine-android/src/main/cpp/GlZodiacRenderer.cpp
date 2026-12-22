#include "GlZodiacRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstddef>

#include "ZodiacMascotShader.hpp"
#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxZodiac3D";
constexpr float kDegToRad = 3.14159265358979323846F / 180.0F;

GLuint compileShader(GLenum type, const char* source) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &source, nullptr);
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
    GLuint vert = compileShader(GL_VERTEX_SHADER, vertSrc);
    GLuint frag = compileShader(GL_FRAGMENT_SHADER, fragSrc);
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

// ─── 1. 干支浑天罗盘 3D 实体着色器 ────────────────────────────────────────────

constexpr const char* kZodiacMeshVertex = R"(#version 300 es
precision highp float;

layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec3 aColor;
layout(location=3) in vec3 aMat; // x = roughness, y = emissive, z = rimStrength

uniform mat4 uViewProj;

out vec3 vWorldPos;
out vec3 vNormal;
out vec3 vBaseColor;
out float vRoughness;
out float vEmissive;
out float vRimStrength;

void main() {
    vWorldPos = aPos;
    vNormal = normalize(aNormal);
    vBaseColor = aColor;
    vRoughness = aMat.x;
    vEmissive = aMat.y;
    vRimStrength = aMat.z;
    gl_Position = uViewProj * vec4(aPos, 1.0);
}
)";

constexpr const char* kZodiacMeshFragment = R"(#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec3 vBaseColor;
in float vRoughness;
in float vEmissive;
in float vRimStrength;

uniform vec3 uCameraPos;
uniform float uTime;
uniform float uIsDark;
uniform vec4 uKeyLightColor;
uniform vec4 uRimLightColor;
uniform vec4 uAmbientTint;
uniform vec4 uShadowTint;
uniform vec2 uContact; // x = half spacing, y = lift

out vec4 fragColor;

void main() {
    vec3 N = normalize(vNormal);
    if (!gl_FrontFacing) N = -N;
    vec3 V = normalize(uCameraPos - vWorldPos);

    vec3 L1 = normalize(vec3(0.45, 0.85, 0.55));
    vec3 L2 = normalize(vec3(-0.72, 0.32, 0.42));

    float NdotL1 = dot(N, L1);
    float wrapDiffuse = clamp((NdotL1 + 0.45) / 1.45, 0.0, 1.0);
    float fillDiffuse = max(dot(N, L2), 0.0) * 0.35;

    float hemi = N.y * 0.5 + 0.5;
    vec3 hemiEnv = mix(uShadowTint.rgb, uAmbientTint.rgb, hemi);

    vec3 H1 = normalize(L1 + V);
    float gloss = mix(64.0, 14.0, clamp(vRoughness, 0.05, 1.0));
    float spec = pow(max(dot(N, H1), 0.0), gloss) * mix(0.65, 0.12, clamp(vRoughness, 0.0, 1.0));

    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.8);
    float shimmer = 0.90 + 0.10 * sin(vWorldPos.x * 3.0 + vWorldPos.z * 3.0 - uTime * 2.0);
    vec3 rimGlow = uRimLightColor.rgb * fresnel * mix(0.32, 0.85, uIsDark) * vRimStrength * shimmer;

    vec3 baseLit = vBaseColor * (
        hemiEnv * mix(0.55, 0.46, uIsDark) +
        uKeyLightColor.rgb * (wrapDiffuse * 0.72) +
        uRimLightColor.rgb * (fillDiffuse * 0.40)
    );

    vec3 emissiveColor = vBaseColor * vEmissive * mix(0.52, 1.15, uIsDark);
    vec3 finalColor = baseLit + spec * uKeyLightColor.rgb + rimGlow + emissiveColor;
    // 台座上的柔影随弹跳而变淡。只遮蔽朝上的盘面，保留金属边缘的高光。
    vec2 delta = vec2(abs(vWorldPos.x) - uContact.x, vWorldPos.z - 0.065);
    float footprint = exp(-dot(delta,delta) * (6.8 - 2.4 * uContact.y));
    float contact = footprint * smoothstep(0.72,0.98,N.y) * (0.56 - 0.31*uContact.y);
    finalColor *= 1.0 - contact;
    fragColor = vec4(max(finalColor, vec3(0.0)), 1.0);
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

// ─── 3. 抗锯齿 3D 能量法阵线带着色器 ─────────────────────────────────────────

constexpr const char* kZodiacLineVertex = R"(#version 300 es
precision highp float;

layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aOtherPos;
layout(location=2) in vec4 aColor;
layout(location=3) in vec2 aSideWidth;

uniform mat4 uViewProj;
uniform vec2 uViewport;
uniform float uPixelRatio;

out vec4 vColor;
out float vEdge;

void main() {
    vec4 clipA = uViewProj * vec4(aPos, 1.0);
    vec4 clipB = uViewProj * vec4(aOtherPos, 1.0);

    vec2 ndcA = clipA.xy / max(abs(clipA.w), 0.0001);
    vec2 ndcB = clipB.xy / max(abs(clipB.w), 0.0001);
    vec2 screenDir = (ndcB - ndcA) * uViewport;
    float len = length(screenDir);
    vec2 dir = len > 0.0001 ? (screenDir / len) : vec2(1.0, 0.0);
    vec2 normal = vec2(-dir.y, dir.x);

    float halfWidthPx = max(1.15, abs(aSideWidth.y) * uPixelRatio * 0.55);
    vec2 offsetNdc = normal * (aSideWidth.x * halfWidthPx * 2.0 / uViewport);

    gl_Position = clipA;
    gl_Position.xy += offsetNdc * clipA.w;
    vColor = aColor;
    // 末端顶点交换了 aPos 与 aOtherPos，插值边距须保持同向。
    vEdge = aSideWidth.x * sign(aSideWidth.y);
}
)";

constexpr const char* kZodiacLineFragment = R"(#version 300 es
precision highp float;

in vec4 vColor;
in float vEdge;

out vec4 fragColor;

void main() {
    float dist = abs(vEdge);
    float core = exp(-dist * dist * 5.2);
    float halo = exp(-dist * dist * 1.45) * 0.55;
    float alpha = clamp((core + halo) * vColor.a, 0.0, 1.0);
    vec3 col = vColor.rgb * (0.85 + core * 0.65);
    fragColor = vec4(col * alpha, alpha);
}
)";

// ─── 4. 五行灵气 3D 粒子着色器 ───────────────────────────────────────────────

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

    meshProgram_ = linkProgram(kZodiacMeshVertex, kZodiacMeshFragment);
    mascotProgram_ = linkProgram(kFullscreenVert, kZodiacMascotSdfFragment);
    lineProgram_ = linkProgram(kZodiacLineVertex, kZodiacLineFragment);
    particleProgram_ = linkProgram(kZodiacParticleVertex, kZodiacParticleFragment);
    if (!meshProgram_ || !mascotProgram_ || !lineProgram_ || !particleProgram_) {
        destroy();
        return false;
    }

    meshViewProjLoc_ = glGetUniformLocation(meshProgram_, "uViewProj");
    meshCameraPosLoc_ = glGetUniformLocation(meshProgram_, "uCameraPos");
    meshTimeLoc_ = glGetUniformLocation(meshProgram_, "uTime");
    meshIsDarkLoc_ = glGetUniformLocation(meshProgram_, "uIsDark");
    meshKeyLightColorLoc_ = glGetUniformLocation(meshProgram_, "uKeyLightColor");
    meshRimLightColorLoc_ = glGetUniformLocation(meshProgram_, "uRimLightColor");
    meshAmbientTintLoc_ = glGetUniformLocation(meshProgram_, "uAmbientTint");
    meshContactLoc_ = glGetUniformLocation(meshProgram_, "uContact");
    meshShadowTintLoc_ = glGetUniformLocation(meshProgram_, "uShadowTint");

    mascotViewProjLoc_ = glGetUniformLocation(mascotProgram_, "uViewProj");
    mascotCamPosLoc_ = glGetUniformLocation(mascotProgram_, "uCamPos");
    mascotCamForwardLoc_ = glGetUniformLocation(mascotProgram_, "uCamForward");
    mascotCamRightLoc_ = glGetUniformLocation(mascotProgram_, "uCamRight");
    mascotCamUpLoc_ = glGetUniformLocation(mascotProgram_, "uCamUp");
    mascotTanHalfFovLoc_ = glGetUniformLocation(mascotProgram_, "uTanHalfFov");
    mascotAspectLoc_ = glGetUniformLocation(mascotProgram_, "uAspect");
    mascotTimeLoc_ = glGetUniformLocation(mascotProgram_, "uTime");
    mascotIsDarkLoc_ = glGetUniformLocation(mascotProgram_, "uIsDark");
    mascotKeyLightLoc_ = glGetUniformLocation(mascotProgram_, "uKeyLight");
    mascotRimLightLoc_ = glGetUniformLocation(mascotProgram_, "uRimLight");
    mascotAmbientLoc_ = glGetUniformLocation(mascotProgram_, "uAmbient");
    mascotShadowLoc_ = glGetUniformLocation(mascotProgram_, "uShadow");
    mascotIdLoc_ = glGetUniformLocation(mascotProgram_, "uMascotId");
    mascotOriginLoc_ = glGetUniformLocation(mascotProgram_, "uOrigin");
    mascotTransformLoc_ = glGetUniformLocation(mascotProgram_, "uTransform");
    mascotAnimLoc_ = glGetUniformLocation(mascotProgram_, "uAnim");
    mascotPoseLoc_ = glGetUniformLocation(mascotProgram_, "uPose");
    mascotGazeLoc_ = glGetUniformLocation(mascotProgram_, "uGaze");
    mascotHeadLoc_ = glGetUniformLocation(mascotProgram_, "uHead");
    mascotPixelLoc_ = glGetUniformLocation(mascotProgram_, "uPixel");
    mascotPrimaryLoc_ = glGetUniformLocation(mascotProgram_, "uPrimary");
    mascotSecondaryLoc_ = glGetUniformLocation(mascotProgram_, "uSecondary");
    mascotAccentLoc_ = glGetUniformLocation(mascotProgram_, "uAccent");
    mascotCreamLoc_ = glGetUniformLocation(mascotProgram_, "uCream");
    mascotInkLoc_ = glGetUniformLocation(mascotProgram_, "uInk");

    lineViewProjLoc_ = glGetUniformLocation(lineProgram_, "uViewProj");
    lineViewportLoc_ = glGetUniformLocation(lineProgram_, "uViewport");
    linePixelRatioLoc_ = glGetUniformLocation(lineProgram_, "uPixelRatio");

    partViewProjLoc_ = glGetUniformLocation(particleProgram_, "uViewProj");
    partTimeLoc_ = glGetUniformLocation(particleProgram_, "uTime");
    partPixelScaleLoc_ = glGetUniformLocation(particleProgram_, "uPixelScale");
    partIsDarkLoc_ = glGetUniformLocation(particleProgram_, "uIsDark");

    glGenVertexArrays(1, &emptyVao_);

    // Mesh VAO/VBO/IBO
    glGenVertexArrays(1, &meshVao_);
    glGenBuffers(1, &meshVbo_);
    glGenBuffers(1, &meshIbo_);
    glBindVertexArray(meshVao_);
    glBindBuffer(GL_ARRAY_BUFFER, meshVbo_);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, meshIbo_);
    constexpr GLsizei meshStride = static_cast<GLsizei>(sizeof(ZodiacVertex3D));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, meshStride, reinterpret_cast<void*>(offsetof(ZodiacVertex3D, px)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, meshStride, reinterpret_cast<void*>(offsetof(ZodiacVertex3D, nx)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 3, GL_FLOAT, GL_FALSE, meshStride, reinterpret_cast<void*>(offsetof(ZodiacVertex3D, r)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 3, GL_FLOAT, GL_FALSE, meshStride, reinterpret_cast<void*>(offsetof(ZodiacVertex3D, roughness)));

    // Line VAO/VBO
    glGenVertexArrays(1, &lineVao_);
    glGenBuffers(1, &lineVbo_);
    glBindVertexArray(lineVao_);
    glBindBuffer(GL_ARRAY_BUFFER, lineVbo_);
    constexpr GLsizei lineStride = static_cast<GLsizei>(12 * sizeof(float));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<void*>(0));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<void*>(3 * sizeof(float)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 4, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<void*>(6 * sizeof(float)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 2, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<void*>(10 * sizeof(float)));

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

void GlZodiacRenderer::uploadMesh(const Zodiac3DScene& scene) {
    if (scene.meshRevision == uploadedMeshRev_) return;
    uploadedMeshRev_ = scene.meshRevision;
    meshIndexCount_ = static_cast<GLsizei>(scene.meshIndices.size());
    if (scene.meshVertices.empty() || scene.meshIndices.empty()) {
        meshIndexCount_ = 0;
        return;
    }
    glBindBuffer(GL_ARRAY_BUFFER, meshVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.meshVertices.size() * sizeof(ZodiacVertex3D)),
        scene.meshVertices.data(),
        GL_DYNAMIC_DRAW
    );
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, meshIbo_);
    glBufferData(
        GL_ELEMENT_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.meshIndices.size() * sizeof(std::uint32_t)),
        scene.meshIndices.data(),
        GL_DYNAMIC_DRAW
    );
}

void GlZodiacRenderer::uploadLines(const Zodiac3DScene& scene) {
    if (scene.linesRevision == uploadedLinesRev_) return;
    uploadedLinesRev_ = scene.linesRevision;
    const std::size_t segCount = scene.lines.size() / 2;
    if (segCount == 0) {
        lineVertexCount_ = 0;
        return;
    }
    lineExpanded_.clear();
    lineExpanded_.reserve(segCount * 6 * 12);

    auto pushVert = [this](const ZodiacLine3D& v, const ZodiacLine3D& other, float side, float edge) {
        lineExpanded_.push_back(v.x);
        lineExpanded_.push_back(v.y);
        lineExpanded_.push_back(v.z);
        lineExpanded_.push_back(other.x);
        lineExpanded_.push_back(other.y);
        lineExpanded_.push_back(other.z);
        lineExpanded_.push_back(v.r);
        lineExpanded_.push_back(v.g);
        lineExpanded_.push_back(v.b);
        lineExpanded_.push_back(v.a);
        lineExpanded_.push_back(side);
        lineExpanded_.push_back(v.width * edge);
    };

    for (std::size_t i = 0; i < segCount; ++i) {
        const auto& a = scene.lines[i * 2];
        const auto& b = scene.lines[i * 2 + 1];
        pushVert(a, b, -1.0F, 1.0F);
        pushVert(a, b, 1.0F, 1.0F);
        pushVert(b, a, -1.0F, -1.0F);
        pushVert(a, b, 1.0F, 1.0F);
        pushVert(b, a, 1.0F, -1.0F);
        pushVert(b, a, -1.0F, -1.0F);
    }

    lineVertexCount_ = static_cast<GLsizei>(segCount * 6);
    glBindBuffer(GL_ARRAY_BUFFER, lineVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(lineExpanded_.size() * sizeof(float)),
        lineExpanded_.data(),
        GL_DYNAMIC_DRAW
    );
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

void GlZodiacRenderer::draw(const Zodiac3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized()) return;

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);

    uploadMesh(scene);
    uploadLines(scene);
    uploadParticles(scene);

    const float aspect = static_cast<float>(width) / static_cast<float>(std::max(1, height));
    // 窄屏按宽度保留取景空间，网格与 SDF 射线共用同一个投影。
    const float tanHalfFov = std::tan(scene.fovDegrees * kDegToRad * 0.5F)
        * std::max(1.0F, 0.48F / std::max(aspect, 0.01F));
    const float fovRad = 2.0F * std::atan(tanHalfFov);
    const Mat4 proj = Mat4::perspective(fovRad, aspect, 0.15F, 60.0F);
    const Mat4 view = Mat4::lookAt(scene.cameraPos, scene.cameraTarget, scene.cameraUp);
    const Mat4 viewProj = proj * view;

    // 1. 干支浑天罗盘 3D 实体（清空深度缓冲，保持全透明背景）
    glEnable(GL_DEPTH_TEST);
    glDepthFunc(GL_LEQUAL);
    glDepthMask(GL_TRUE);
    glClear(GL_DEPTH_BUFFER_BIT);
    glDisable(GL_BLEND);
    glEnable(GL_CULL_FACE);
    glCullFace(GL_BACK);
    glFrontFace(GL_CCW);

    if (meshIndexCount_ > 0) {
        glUseProgram(meshProgram_);
        glUniformMatrix4fv(meshViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform3f(meshCameraPosLoc_, scene.cameraPos.x, scene.cameraPos.y, scene.cameraPos.z);
        glUniform1f(meshTimeLoc_, scene.time);
        glUniform1f(meshIsDarkLoc_, scene.isDarkTheme);
        glUniform4fv(meshKeyLightColorLoc_, 1, scene.keyLightColor.data());
        glUniform4fv(meshRimLightColorLoc_, 1, scene.rimLightColor.data());
        glUniform4fv(meshAmbientTintLoc_, 1, scene.ambientTint.data());
        glUniform2f(meshContactLoc_, std::abs(scene.mascots[0].position.x), std::min(1.0F, scene.mascots[0].lift * 4.0F));
        glUniform4fv(meshShadowTintLoc_, 1, scene.shadowTint.data());
        glBindVertexArray(meshVao_);
        glDrawElements(GL_TRIANGLES, meshIndexCount_, GL_UNSIGNED_INT, nullptr);
    }

    // 2. 生肖 SDF，写入片元深度。
    const std::uint32_t mascotCount = std::min<std::uint32_t>(scene.mascotCount, Zodiac3DScene::kMaxMascots);
    if (mascotCount > 0) {
        glDisable(GL_CULL_FACE);
        glEnable(GL_DEPTH_TEST);
        glDepthFunc(GL_LEQUAL);
        glDepthMask(GL_TRUE);
        // 轮廓像素按覆盖率输出预乘色。
        glEnable(GL_BLEND);
        glBlendFuncSeparate(GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

        const Vec3 camFwd = normalize3({
            scene.cameraTarget.x - scene.cameraPos.x,
            scene.cameraTarget.y - scene.cameraPos.y,
            scene.cameraTarget.z - scene.cameraPos.z,
        });
        const Vec3 camRight = normalize3(cross3(camFwd, scene.cameraUp));
        const Vec3 camUp = normalize3(cross3(camRight, camFwd));

        glUseProgram(mascotProgram_);
        glUniformMatrix4fv(mascotViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform3f(mascotCamPosLoc_, scene.cameraPos.x, scene.cameraPos.y, scene.cameraPos.z);
        glUniform3f(mascotCamForwardLoc_, camFwd.x, camFwd.y, camFwd.z);
        glUniform3f(mascotCamRightLoc_, camRight.x, camRight.y, camRight.z);
        glUniform3f(mascotCamUpLoc_, camUp.x, camUp.y, camUp.z);
        glUniform1f(mascotTanHalfFovLoc_, tanHalfFov);
        glUniform1f(mascotAspectLoc_, aspect);
        glUniform1f(mascotPixelLoc_, 2.0F * tanHalfFov / static_cast<float>(std::max(1, height)));
        glUniform1f(mascotTimeLoc_, scene.time);
        glUniform1f(mascotIsDarkLoc_, scene.isDarkTheme);
        glUniform4fv(mascotKeyLightLoc_, 1, scene.keyLightColor.data());
        glUniform4fv(mascotRimLightLoc_, 1, scene.rimLightColor.data());
        glUniform4fv(mascotAmbientLoc_, 1, scene.ambientTint.data());
        glUniform4fv(mascotShadowLoc_, 1, scene.shadowTint.data());

        glBindVertexArray(emptyVao_);
        for (std::uint32_t i = 0; i < mascotCount; ++i) {
            const auto& m = scene.mascots[i];
            glUniform1i(mascotIdLoc_, m.zodiacIndex);
            glUniform3f(mascotOriginLoc_, m.position.x, m.position.y + m.lift, m.position.z);
            glUniform4f(mascotTransformLoc_, m.yawRad, m.scale, m.squash, m.blink);
            glUniform4f(mascotAnimLoc_, m.energyGlow, m.animPhase, m.earSwing, m.tailWag);
            glUniform4f(mascotPoseLoc_, m.leftPaw, m.rightPaw, m.mouth, m.lean);
            glUniform2f(mascotGazeLoc_, m.gazeX, m.gazeY);
            glUniformMatrix3fv(mascotHeadLoc_, 1, GL_FALSE, headFromBody(m).data());
            glUniform4fv(mascotPrimaryLoc_, 1, m.primaryColor.data());
            glUniform4fv(mascotSecondaryLoc_, 1, m.secondaryColor.data());
            glUniform4fv(mascotAccentLoc_, 1, m.accentColor.data());
            glUniform4fv(mascotCreamLoc_, 1, m.creamColor.data());
            glUniform4fv(mascotInkLoc_, 1, m.inkColor.data());
            glDrawArrays(GL_TRIANGLES, 0, 3);
        }
    }

    // 3. 透明能量法阵线带 & 五行灵气粒子（开启深度测试、关闭深度写入，预乘透明融合）
    glDisable(GL_CULL_FACE);
    glDepthMask(GL_FALSE);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    const float pixelRatio = std::max(1.0F, static_cast<float>(std::min(width, height)) / 420.0F);
    if (lineVertexCount_ > 0) {
        glUseProgram(lineProgram_);
        glUniformMatrix4fv(lineViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform2f(lineViewportLoc_, static_cast<float>(width), static_cast<float>(height));
        glUniform1f(linePixelRatioLoc_, pixelRatio);
        glBindVertexArray(lineVao_);
        glDrawArrays(GL_TRIANGLES, 0, lineVertexCount_);
    }

    if (particleCount_ > 0) {
        glUseProgram(particleProgram_);
        glUniformMatrix4fv(partViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform1f(partTimeLoc_, scene.time);
        glUniform1f(partPixelScaleLoc_, static_cast<float>(std::min(width, height)) * 0.22F);
        glUniform1f(partIsDarkLoc_, scene.isDarkTheme);
        glBindVertexArray(particleVao_);
        glDrawArrays(GL_POINTS, 0, particleCount_);
    }

    // 恢复默认渲染状态
    glBindVertexArray(0);
    glDepthMask(GL_TRUE);
    glDisable(GL_DEPTH_TEST);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlZodiacRenderer::destroy() {
    if (meshProgram_ != 0) glDeleteProgram(meshProgram_);
    if (mascotProgram_ != 0) glDeleteProgram(mascotProgram_);
    if (lineProgram_ != 0) glDeleteProgram(lineProgram_);
    if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    if (meshVbo_ != 0) glDeleteBuffers(1, &meshVbo_);
    if (meshIbo_ != 0) glDeleteBuffers(1, &meshIbo_);
    if (meshVao_ != 0) glDeleteVertexArrays(1, &meshVao_);
    if (lineVbo_ != 0) glDeleteBuffers(1, &lineVbo_);
    if (lineVao_ != 0) glDeleteVertexArrays(1, &lineVao_);
    if (particleVbo_ != 0) glDeleteBuffers(1, &particleVbo_);
    if (particleVao_ != 0) glDeleteVertexArrays(1, &particleVao_);
    meshProgram_ = mascotProgram_ = lineProgram_ = particleProgram_ = 0;
    emptyVao_ = meshVbo_ = meshIbo_ = meshVao_ = 0;
    lineVbo_ = lineVao_ = 0;
    particleVbo_ = particleVao_ = 0;
    meshIndexCount_ = lineVertexCount_ = particleCount_ = 0;
    uploadedMeshRev_ = uploadedLinesRev_ = uploadedParticlesRev_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
