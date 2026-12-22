#include "GlCompassRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstddef>
#include <cstring>
#include <vector>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr float kDegToRad = kPi / 180.0F;

// GL_EXT_texture_filter_anisotropic 常量（避免额外扩展头文件依赖）
constexpr GLenum kGlTextureMaxAnisotropyExt = 0x84FE;
constexpr GLenum kGlMaxTextureMaxAnisotropyExt = 0x84FF;

constexpr const char* kCompassMeshVertex = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec2 aUv;
layout(location=3) in vec3 aColor;
layout(location=4) in vec3 aMat; // x=roughness, y=metallic, z=useTexture

uniform mat4 uViewProj;
uniform mat4 uModel;

out vec3 vWorldPos;
out vec3 vWorldNormal;
out vec2 vUv;
out vec3 vColor;
out vec3 vMat;

void main() {
    vec4 worldPos = uModel * vec4(aPos, 1.0);
    vWorldPos = worldPos.xyz;
    vWorldNormal = normalize(mat3(uModel) * aNormal);
    vUv = aUv;
    vColor = aColor;
    vMat = aMat;
    gl_Position = uViewProj * worldPos;
}
)";

constexpr const char* kCompassMeshFragment = R"(#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vWorldNormal;
in vec2 vUv;
in vec3 vColor;
in vec3 vMat;

uniform vec3 uCameraPos;
uniform vec4 uKeyLightColor;
uniform vec4 uRimLightColor;
uniform vec4 uAmbientTint;
uniform vec2 uTilt;
uniform float uIsDark;
uniform int uMode;
uniform float uNeedleAngle;
uniform float uHasTex;
uniform sampler2D uDialTex;

out vec4 fragColor;

void main() {
    vec3 N = normalize(vWorldNormal);
    vec3 V = normalize(uCameraPos - vWorldPos);

    float useTex = vMat.z * uHasTex;
    vec4 texSample = useTex > 0.5 ? texture(uDialTex, vUv) : vec4(vColor, 1.0);
    vec3 albedo = mix(vColor, texSample.rgb, useTex);

    float roughness = clamp(vMat.x, 0.08, 0.95);
    float metallic = clamp(vMat.y, 0.0, 1.0);

    // 主光源方向随手机倾角微动，让铜盘、拉丝金属与磁针折面产生真实流动高光
    vec3 keyDir = normalize(vec3(-0.34 + uTilt.x * 0.42, 1.15, 0.46 + uTilt.y * 0.42));
    vec3 fillDir = normalize(vec3(0.66, 0.52, -0.50));
    vec3 rimDir = normalize(vec3(0.15, 0.35, -0.92));

    float keyDiff = max(dot(N, keyDir), 0.0);
    float fillDiff = max(dot(N, fillDir), 0.0);

    // 半球环境光
    float hemi = N.y * 0.5 + 0.5;
    vec3 skyAmb = uIsDark > 0.5
        ? mix(vec3(0.32, 0.36, 0.44), uAmbientTint.rgb * 1.45, 0.45)
        : mix(vec3(0.66, 0.68, 0.72), uAmbientTint.rgb * 1.15, 0.30);
    vec3 groundAmb = uIsDark > 0.5
        ? vec3(0.10, 0.11, 0.15)
        : vec3(0.34, 0.35, 0.38);
    vec3 ambient = mix(groundAmb, skyAmb, hemi);

    // 金属/电介质能量分配
    vec3 diffuseAlbedo = albedo * (1.0 - metallic * 0.65);
    vec3 specTint = mix(vec3(1.0), albedo, metallic);

    vec3 H = normalize(keyDir + V);
    vec3 Hfill = normalize(fillDir + V);
    float shininess = mix(96.0, 14.0, roughness);
    float specKey = pow(max(dot(N, H), 0.0), shininess) * mix(0.95, 0.18, roughness);
    float specFill = pow(max(dot(N, Hfill), 0.0), shininess * 0.5) * mix(0.28, 0.06, roughness);

    float ndotv = max(dot(N, V), 0.0);
    float fresnel = pow(1.0 - ndotv, 3.2);
    vec3 rimContrib = mix(uRimLightColor.rgb, specTint, metallic)
        * fresnel * (uIsDark > 0.5 ? 0.34 : 0.22);

    // 盘面解析软阴影：磁针投影 + 罗盘悬空天心十道红线投影
    float shadow = 1.0;
    if (useTex > 0.5) {
        vec2 shadowShift = vec2(keyDir.x, keyDir.z) * -0.055;
        vec2 p = vWorldPos.xz - shadowShift;

        // 磁针投影
        float c = cos(uNeedleAngle);
        float s = sin(uNeedleAngle);
        vec2 localN = vec2(p.x * c - p.y * s, p.x * s + p.y * c);
        float needleLen = (uMode == 0) ? 0.46 : 0.96;
        float needleHalfW = (uMode == 0) ? 0.065 : 0.115;
        float along = clamp(1.0 - abs(localN.y) / needleLen, 0.0, 1.0);
        float dNeedle = abs(localN.x) - needleHalfW * along;
        if (abs(localN.y) < needleLen) {
            float nMask = 1.0 - smoothstep(-0.015, 0.055, dNeedle);
            shadow *= (1.0 - nMask * 0.28);
        }

        // 罗盘天心十道红线在盘面上的细微投影（极强立体视差）
        if (uMode == 0) {
            vec2 lineShift = vec2(keyDir.x, keyDir.z) * -0.085;
            vec2 lp = vWorldPos.xz - lineShift;
            float dCross = min(abs(lp.x), abs(lp.y));
            float crossMask = 1.0 - smoothstep(0.004, 0.032, dCross);
            shadow *= (1.0 - crossMask * 0.22);
        }
    }

    // 表盘细微边缘环境光遮蔽（凹槽深度感）
    float radial = length(vWorldPos.xz);
    float rimAo = 1.0;
    if (useTex > 0.5) {
        float outerEdge = (uMode == 0) ? 1.46 : 1.44;
        rimAo = 1.0 - smoothstep(outerEdge - 0.14, outerEdge, radial) * 0.16;
    }

    vec3 lightSum = ambient * (uIsDark > 0.5 ? 0.72 : 0.86)
        + uKeyLightColor.rgb * keyDiff * (uIsDark > 0.5 ? 0.76 : 0.62) * shadow
        + vec3(0.88, 0.93, 1.0) * fillDiff * 0.22
        + uRimLightColor.rgb * max(dot(N, rimDir), 0.0) * 0.10;

    // 盘面贴图略微提亮抗变暗，保证深浅色下文字清晰易读
    vec3 color = diffuseAlbedo * lightSum * rimAo
        + specTint * uKeyLightColor.rgb * (specKey + specFill) * shadow
        + rimContrib;

    if (useTex > 0.5) {
        color = mix(color, albedo * (0.92 * rimAo * shadow + 0.08), uIsDark > 0.5 ? 0.24 : 0.34);
    }

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
)";

constexpr const char* kGlassDomeVertex = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;

uniform mat4 uViewProj;
uniform mat4 uModel;

out vec3 vLocalPos;
out vec3 vWorldPos;
out vec3 vWorldNormal;

void main() {
    vLocalPos = aPos;
    vec4 worldPos = uModel * vec4(aPos, 1.0);
    vWorldPos = worldPos.xyz;
    vWorldNormal = normalize(mat3(uModel) * aNormal);
    gl_Position = uViewProj * worldPos;
}
)";

constexpr const char* kGlassDomeFragment = R"(#version 300 es
precision highp float;
in vec3 vLocalPos;
in vec3 vWorldPos;
in vec3 vWorldNormal;

uniform vec3 uCameraPos;
uniform vec4 uKeyLightColor;
uniform vec4 uRimLightColor;
uniform vec4 uAccentColor;
uniform vec2 uTilt;
uniform float uIsDark;
uniform float uOpacity;
uniform float uShowBubble;
uniform vec2 uBubbleOffset;
uniform float uIsLevel;

out vec4 fragColor;

void main() {
    vec3 N = normalize(vWorldNormal);
    vec3 V = normalize(uCameraPos - vWorldPos);
    vec3 keyDir = normalize(vec3(-0.34 + uTilt.x * 0.55, 1.15, 0.46 + uTilt.y * 0.55));
    vec3 H = normalize(keyDir + V);

    float ndotv = max(dot(N, V), 0.0);
    float fresnel = pow(1.0 - ndotv, 2.8);
    float specSharp = pow(max(dot(N, H), 0.0), 120.0);
    float specBroad = pow(max(dot(N, H), 0.0), 18.0) * 0.14;

    // 蓝宝石弧面玻璃反光带
    vec3 glassColor = mix(uRimLightColor.rgb, vec3(1.0), 0.72) * (fresnel * 0.55 + specBroad)
        + uKeyLightColor.rgb * specSharp * 0.95;
    float alpha = clamp(uOpacity * (0.14 + fresnel * 0.85) + specSharp * 0.65 + specBroad * 0.30, 0.0, 0.78);

    // 经典指南针模式：中心 3D 液体水准气泡
    if (uShowBubble > 0.5) {
        vec2 p = vLocalPos.xz;
        // 中心水准参考环
        float refRing = abs(length(p) - 0.145);
        float refMask = 1.0 - smoothstep(0.004, 0.012, refRing);
        vec3 refCol = mix(vec3(0.85, 0.92, 1.0), uAccentColor.rgb, uIsLevel);
        glassColor = mix(glassColor, refCol, refMask * 0.65);
        alpha = max(alpha, refMask * 0.55);

        // 浮动的液体气泡
        vec2 d = p - uBubbleOffset;
        float r = length(d);
        float bubbleR = 0.095;
        if (r < bubbleR + 0.025) {
            float rim = 1.0 - smoothstep(bubbleR - 0.028, bubbleR + 0.008, r);
            float core = 1.0 - smoothstep(0.0, bubbleR, r);
            float bubbleRing = abs(r - bubbleR * 0.86);
            float edgeGlow = 1.0 - smoothstep(0.004, 0.022, bubbleRing);
            // 气泡顶部小高光点
            float glint = 1.0 - smoothstep(0.0, 0.036, length(d - vec2(-0.026, -0.026)));
            vec3 bCol = mix(
                mix(vec3(0.76, 0.94, 1.0), vec3(0.32, 0.92, 0.62), uIsLevel),
                vec3(1.0),
                glint * 0.85
            );
            float bAlpha = clamp(core * 0.24 + edgeGlow * 0.62 + glint * 0.85, 0.0, 0.88) * rim;
            glassColor = mix(glassColor, bCol, bAlpha);
            alpha = max(alpha, bAlpha);
        }
    }

    // 预乘 alpha 输出，避免透明混合黑边
    fragColor = vec4(clamp(glassColor * alpha, 0.0, alpha), alpha);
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
    __android_log_write(ANDROID_LOG_ERROR, "OneBoxCompass", log.data());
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
    __android_log_write(ANDROID_LOG_ERROR, "OneBoxCompass", log.data());
    glDeleteProgram(program);
    return 0;
}

Mat4 makeRotationY(float angleRad) {
    const float c = std::cos(angleRad);
    const float s = std::sin(angleRad);
    Mat4 r{};
    r.m = {
        c, 0.0F, -s, 0.0F,
        0.0F, 1.0F, 0.0F, 0.0F,
        s, 0.0F, c, 0.0F,
        0.0F, 0.0F, 0.0F, 1.0F,
    };
    return r;
}

Mat4 makeRotationX(float angleRad) {
    const float c = std::cos(angleRad);
    const float s = std::sin(angleRad);
    Mat4 r{};
    r.m = {
        1.0F, 0.0F, 0.0F, 0.0F,
        0.0F, c, s, 0.0F,
        0.0F, -s, c, 0.0F,
        0.0F, 0.0F, 0.0F, 1.0F,
    };
    return r;
}

Mat4 makeScaleTranslate(const Vec3& scale, const Vec3& translate) {
    Mat4 r{};
    r.m = {
        scale.x, 0.0F, 0.0F, 0.0F,
        0.0F, scale.y, 0.0F, 0.0F,
        0.0F, 0.0F, scale.z, 0.0F,
        translate.x, translate.y, translate.z, 1.0F,
    };
    return r;
}

}  // namespace

GlCompassRenderer::~GlCompassRenderer() {
    destroy();
}

bool GlCompassRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    meshProgram_ = createProgram(kCompassMeshVertex, kCompassMeshFragment);
    glassProgram_ = createProgram(kGlassDomeVertex, kGlassDomeFragment);
    if (meshProgram_ == 0 || glassProgram_ == 0) {
        ready_ = false;
        return false;
    }

    meshViewProjLoc_ = glGetUniformLocation(meshProgram_, "uViewProj");
    meshModelLoc_ = glGetUniformLocation(meshProgram_, "uModel");
    meshCameraPosLoc_ = glGetUniformLocation(meshProgram_, "uCameraPos");
    meshKeyLightColorLoc_ = glGetUniformLocation(meshProgram_, "uKeyLightColor");
    meshRimLightColorLoc_ = glGetUniformLocation(meshProgram_, "uRimLightColor");
    meshAmbientTintLoc_ = glGetUniformLocation(meshProgram_, "uAmbientTint");
    meshTiltLoc_ = glGetUniformLocation(meshProgram_, "uTilt");
    meshIsDarkLoc_ = glGetUniformLocation(meshProgram_, "uIsDark");
    meshModeLoc_ = glGetUniformLocation(meshProgram_, "uMode");
    meshNeedleAngleLoc_ = glGetUniformLocation(meshProgram_, "uNeedleAngle");
    meshHasTexLoc_ = glGetUniformLocation(meshProgram_, "uHasTex");
    meshDialTexLoc_ = glGetUniformLocation(meshProgram_, "uDialTex");

    glassViewProjLoc_ = glGetUniformLocation(glassProgram_, "uViewProj");
    glassModelLoc_ = glGetUniformLocation(glassProgram_, "uModel");
    glassCameraPosLoc_ = glGetUniformLocation(glassProgram_, "uCameraPos");
    glassKeyLightColorLoc_ = glGetUniformLocation(glassProgram_, "uKeyLightColor");
    glassRimLightColorLoc_ = glGetUniformLocation(glassProgram_, "uRimLightColor");
    glassAccentColorLoc_ = glGetUniformLocation(glassProgram_, "uAccentColor");
    glassTiltLoc_ = glGetUniformLocation(glassProgram_, "uTilt");
    glassIsDarkLoc_ = glGetUniformLocation(glassProgram_, "uIsDark");
    glassOpacityLoc_ = glGetUniformLocation(glassProgram_, "uOpacity");
    glassShowBubbleLoc_ = glGetUniformLocation(glassProgram_, "uShowBubble");
    glassBubbleOffsetLoc_ = glGetUniformLocation(glassProgram_, "uBubbleOffset");
    glassIsLevelLoc_ = glGetUniformLocation(glassProgram_, "uIsLevel");

    setupMeshAttributes(housingMesh_);
    setupMeshAttributes(dialMesh_);
    setupMeshAttributes(needleMesh_);
    buildGlassDomeMesh();

    ready_ = true;
    return true;
}

void GlCompassRenderer::setupMeshAttributes(MeshBuffers& mesh) {
    glGenVertexArrays(1, &mesh.vao);
    glGenBuffers(1, &mesh.vbo);
    glGenBuffers(1, &mesh.ibo);

    glBindVertexArray(mesh.vao);
    glBindBuffer(GL_ARRAY_BUFFER, mesh.vbo);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, mesh.ibo);

    constexpr GLsizei stride = static_cast<GLsizei>(sizeof(CompassVertex3D));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(offsetof(CompassVertex3D, px)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(offsetof(CompassVertex3D, nx)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 2, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(offsetof(CompassVertex3D, u)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(offsetof(CompassVertex3D, r)));
    glEnableVertexAttribArray(4);
    glVertexAttribPointer(4, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(offsetof(CompassVertex3D, roughness)));
    glBindVertexArray(0);
}

void GlCompassRenderer::uploadMesh(
    MeshBuffers& mesh,
    std::uint64_t revision,
    const std::vector<CompassVertex3D>& vertices,
    const std::vector<std::uint32_t>& indices
) {
    if (mesh.revision == revision) return;
    mesh.revision = revision;
    mesh.indexCount = static_cast<GLsizei>(indices.size());
    if (vertices.empty() || indices.empty()) return;

    glBindVertexArray(mesh.vao);
    glBindBuffer(GL_ARRAY_BUFFER, mesh.vbo);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(vertices.size() * sizeof(CompassVertex3D)),
        vertices.data(),
        GL_DYNAMIC_DRAW
    );
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, mesh.ibo);
    glBufferData(
        GL_ELEMENT_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(indices.size() * sizeof(std::uint32_t)),
        indices.data(),
        GL_DYNAMIC_DRAW
    );
    glBindVertexArray(0);
}

void GlCompassRenderer::destroyMesh(MeshBuffers& mesh) {
    if (mesh.ibo != 0) glDeleteBuffers(1, &mesh.ibo);
    if (mesh.vbo != 0) glDeleteBuffers(1, &mesh.vbo);
    if (mesh.vao != 0) glDeleteVertexArrays(1, &mesh.vao);
    mesh = {};
}

void GlCompassRenderer::uploadTextureIfNeeded(
    GLuint& texId,
    std::uint64_t& uploadedRev,
    std::uint64_t sceneRev,
    int width,
    int height,
    const std::vector<std::uint8_t>& rgba
) {
    if (sceneRev == 0 || sceneRev == uploadedRev) return;
    const std::size_t expectedBytes = static_cast<std::size_t>(width) * static_cast<std::size_t>(height) * 4U;
    if (width <= 0 || height <= 0 || rgba.size() < expectedBytes) return;

    if (texId == 0) {
        glGenTextures(1, &texId);
    }
    glBindTexture(GL_TEXTURE_2D, texId);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, rgba.data());
    glGenerateMipmap(GL_TEXTURE_2D);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);

    const char* exts = reinterpret_cast<const char*>(glGetString(GL_EXTENSIONS));
    if (exts && std::strstr(exts, "GL_EXT_texture_filter_anisotropic") != nullptr) {
        GLfloat maxAniso = 1.0F;
        glGetFloatv(kGlMaxTextureMaxAnisotropyExt, &maxAniso);
        glTexParameterf(GL_TEXTURE_2D, kGlTextureMaxAnisotropyExt, std::min(maxAniso, 8.0F));
    }
    glBindTexture(GL_TEXTURE_2D, 0);
    uploadedRev = sceneRev;
}

void GlCompassRenderer::buildGlassDomeMesh() {
    constexpr int kRings = 14;
    constexpr int kSlices = 56;
    std::vector<float> verts;
    std::vector<std::uint16_t> indices;
    verts.reserve((kRings + 1) * (kSlices + 1) * 6);
    indices.reserve(kRings * kSlices * 6);

    for (int r = 0; r <= kRings; ++r) {
        const float frac = static_cast<float>(r) / static_cast<float>(kRings);
        const float rad = frac;
        // 缓拱穹顶高度 y = 1 - r^2
        const float y = 1.0F - rad * rad;
        for (int s = 0; s <= kSlices; ++s) {
            const float phi = 2.0F * kPi * static_cast<float>(s) / static_cast<float>(kSlices);
            const float cp = std::cos(phi);
            const float sp = std::sin(phi);
            const float px = rad * cp;
            const float pz = rad * sp;
            // 法线沿 (2*rad*cp, 1.0, 2*rad*sp) 归一化（柔和曲率）
            const Vec3 n = Vec3{0.42F * px, 1.0F, 0.42F * pz}.normalized();
            verts.push_back(px);
            verts.push_back(y);
            verts.push_back(pz);
            verts.push_back(n.x);
            verts.push_back(n.y);
            verts.push_back(n.z);
        }
    }

    const int stride = kSlices + 1;
    for (int r = 0; r < kRings; ++r) {
        for (int s = 0; s < kSlices; ++s) {
            const auto v00 = static_cast<std::uint16_t>(r * stride + s);
            const auto v10 = static_cast<std::uint16_t>(v00 + 1);
            const auto v01 = static_cast<std::uint16_t>(v00 + stride);
            const auto v11 = static_cast<std::uint16_t>(v01 + 1);
            indices.push_back(v00);
            indices.push_back(v01);
            indices.push_back(v11);
            indices.push_back(v00);
            indices.push_back(v11);
            indices.push_back(v10);
        }
    }
    glassIndexCount_ = static_cast<GLsizei>(indices.size());

    glGenVertexArrays(1, &glassVao_);
    glGenBuffers(1, &glassVbo_);
    glGenBuffers(1, &glassIbo_);
    glBindVertexArray(glassVao_);
    glBindBuffer(GL_ARRAY_BUFFER, glassVbo_);
    glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(verts.size() * sizeof(float)), verts.data(), GL_STATIC_DRAW);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, glassIbo_);
    glBufferData(GL_ELEMENT_ARRAY_BUFFER, static_cast<GLsizeiptr>(indices.size() * sizeof(std::uint16_t)), indices.data(), GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, 6 * sizeof(float), nullptr);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, 6 * sizeof(float), reinterpret_cast<void*>(3 * sizeof(float)));
    glBindVertexArray(0);
}

void GlCompassRenderer::draw(const Compass3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized()) return;

    uploadMesh(housingMesh_, scene.housingRevision, scene.housingVertices, scene.housingIndices);
    uploadMesh(dialMesh_, scene.dialRevision, scene.dialVertices, scene.dialIndices);
    uploadMesh(needleMesh_, scene.needleRevision, scene.needleVertices, scene.needleIndices);

    uploadTextureIfNeeded(
        luopanTex_, uploadedLuopanTexRev_, scene.luopanTexRevision,
        scene.luopanTexWidth, scene.luopanTexHeight, scene.luopanTexRgba
    );
    uploadTextureIfNeeded(
        classicTex_, uploadedClassicTexRev_, scene.classicTexRevision,
        scene.classicTexWidth, scene.classicTexHeight, scene.classicTexRgba
    );

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);
    glEnable(GL_DEPTH_TEST);
    glDepthFunc(GL_LEQUAL);
    glDepthMask(GL_TRUE);
    glClear(GL_DEPTH_BUFFER_BIT);
    glDisable(GL_BLEND);
    glDisable(GL_CULL_FACE);

    const float aspect = static_cast<float>(width) / static_cast<float>(std::max(1, height));
    const float vHalfFov = scene.fovDegrees * kDegToRad * 0.5F;
    const float tanV = std::max(0.05F, std::tan(vHalfFov));
    const float tanH = std::max(0.05F, tanV * aspect);
    const float safeX = std::clamp(scene.safeScaleX, 0.25F, 0.98F);
    const float safeY = std::clamp(scene.safeScaleY, 0.25F, 0.98F);
    const float fitRadius = std::max(1.2F, scene.fitRadius);
    const float distV = fitRadius / (tanV * safeY);
    const float distH = fitRadius / (tanH * safeX);
    const float baseDist = std::max(distV, distH);
    const float dist = baseDist / std::clamp(scene.userZoom, 0.72F, 1.55F);

    Vec3 viewDir = scene.cameraPos - scene.cameraTarget;
    if (viewDir.length() < 1e-4F) {
        viewDir = Vec3{0.0F, 0.924F, 0.383F};
    } else {
        viewDir = viewDir.normalized();
    }
    const Vec3 fittedCameraPos = scene.cameraTarget + viewDir * dist;

    Mat4 ndcShift{};
    ndcShift.m = {
        1.0F, 0.0F, 0.0F, 0.0F,
        0.0F, 1.0F, 0.0F, 0.0F,
        0.0F, 0.0F, 1.0F, 0.0F,
        std::clamp(scene.safeOffsetX, -0.6F, 0.6F),
        std::clamp(scene.safeOffsetY, -0.6F, 0.6F),
        0.0F, 1.0F,
    };
    const Mat4 proj = Mat4::perspective(scene.fovDegrees * kDegToRad, aspect, 0.1F, 100.0F);
    const Mat4 view = Mat4::lookAt(fittedCameraPos, scene.cameraTarget, scene.cameraUp);
    const Mat4 viewProj = ndcShift * proj * view;

    // 切换表盘时的整体 3D 缩放与轻翻转矩阵
    const float sc = std::clamp(scene.transitionScale, 0.25F, 1.25F);
    const Mat4 rootTransform = makeRotationX(scene.transitionFlipRad) * makeScaleTranslate({sc, sc, sc}, {0.0F, 0.0F, 0.0F});
    const Mat4 housingModel = rootTransform;
    const Mat4 dialModel = rootTransform * makeRotationY(scene.dialAngleRad);
    const Mat4 needleModel = rootTransform * makeRotationY(scene.needleAngleRad);

    const GLuint activeTex = (scene.mode == 0) ? luopanTex_ : classicTex_;
    const float hasTex = (activeTex != 0) ? 1.0F : 0.0F;

    glUseProgram(meshProgram_);
    glUniformMatrix4fv(meshViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
    glUniform3f(meshCameraPosLoc_, fittedCameraPos.x, fittedCameraPos.y, fittedCameraPos.z);
    glUniform4fv(meshKeyLightColorLoc_, 1, scene.keyLightColor.data());
    glUniform4fv(meshRimLightColorLoc_, 1, scene.rimLightColor.data());
    glUniform4fv(meshAmbientTintLoc_, 1, scene.ambientTint.data());
    glUniform2f(meshTiltLoc_, scene.tiltX, scene.tiltY);
    glUniform1f(meshIsDarkLoc_, scene.isDarkTheme);
    glUniform1i(meshModeLoc_, scene.mode);
    glUniform1f(meshNeedleAngleLoc_, scene.needleAngleRad);
    glUniform1f(meshHasTexLoc_, hasTex);

    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, activeTex);
    glUniform1i(meshDialTexLoc_, 0);

    // 1. 固定外壳（罗盘方盘+天心十道 / 指南针表壳）
    if (housingMesh_.indexCount > 0) {
        glUniformMatrix4fv(meshModelLoc_, 1, GL_FALSE, housingModel.m.data());
        glBindVertexArray(housingMesh_.vao);
        glDrawElements(GL_TRIANGLES, housingMesh_.indexCount, GL_UNSIGNED_INT, nullptr);
    }

    // 2. 旋转表盘（带高清贴图）
    if (dialMesh_.indexCount > 0) {
        glUniformMatrix4fv(meshModelLoc_, 1, GL_FALSE, dialModel.m.data());
        glBindVertexArray(dialMesh_.vao);
        glDrawElements(GL_TRIANGLES, dialMesh_.indexCount, GL_UNSIGNED_INT, nullptr);
    }

    // 3. 3D 立体磁针与轴承帽
    if (needleMesh_.indexCount > 0) {
        glUniformMatrix4fv(meshModelLoc_, 1, GL_FALSE, needleModel.m.data());
        glBindVertexArray(needleMesh_.vao);
        glDrawElements(GL_TRIANGLES, needleMesh_.indexCount, GL_UNSIGNED_INT, nullptr);
    }

    // 4. 半透明拱形蓝宝石玻璃罩 + 3D 水平水准气泡
    if (glassIndexCount_ > 0 && scene.glassOpacity > 0.005F) {
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(GL_FALSE);

        const Mat4 glassModel = rootTransform * makeScaleTranslate(
            {scene.glassRadius, scene.glassDomeHeight, scene.glassRadius},
            {0.0F, scene.glassCenterY, 0.0F}
        );

        glUseProgram(glassProgram_);
        glUniformMatrix4fv(glassViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniformMatrix4fv(glassModelLoc_, 1, GL_FALSE, glassModel.m.data());
        glUniform3f(glassCameraPosLoc_, fittedCameraPos.x, fittedCameraPos.y, fittedCameraPos.z);
        glUniform4fv(glassKeyLightColorLoc_, 1, scene.keyLightColor.data());
        glUniform4fv(glassRimLightColorLoc_, 1, scene.rimLightColor.data());
        glUniform4fv(glassAccentColorLoc_, 1, scene.accentColor.data());
        glUniform2f(glassTiltLoc_, scene.tiltX, scene.tiltY);
        glUniform1f(glassIsDarkLoc_, scene.isDarkTheme);
        glUniform1f(glassOpacityLoc_, scene.glassOpacity);
        glUniform1f(glassShowBubbleLoc_, scene.showSpiritBubble);
        glUniform2f(glassBubbleOffsetLoc_, scene.bubbleOffsetX, scene.bubbleOffsetZ);
        glUniform1f(glassIsLevelLoc_, scene.isLevel);

        glBindVertexArray(glassVao_);
        glDrawElements(GL_TRIANGLES, glassIndexCount_, GL_UNSIGNED_SHORT, nullptr);
        glDepthMask(GL_TRUE);
    }

    // 恢复 2D 渲染状态
    glBindVertexArray(0);
    glBindTexture(GL_TEXTURE_2D, 0);
    glDisable(GL_DEPTH_TEST);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlCompassRenderer::destroy() {
    destroyMesh(housingMesh_);
    destroyMesh(dialMesh_);
    destroyMesh(needleMesh_);
    if (glassIbo_ != 0) glDeleteBuffers(1, &glassIbo_);
    if (glassVbo_ != 0) glDeleteBuffers(1, &glassVbo_);
    if (glassVao_ != 0) glDeleteVertexArrays(1, &glassVao_);
    if (luopanTex_ != 0) glDeleteTextures(1, &luopanTex_);
    if (classicTex_ != 0) glDeleteTextures(1, &classicTex_);
    if (meshProgram_ != 0) glDeleteProgram(meshProgram_);
    if (glassProgram_ != 0) glDeleteProgram(glassProgram_);
    glassIbo_ = glassVbo_ = glassVao_ = 0;
    glassIndexCount_ = 0;
    luopanTex_ = classicTex_ = 0;
    uploadedLuopanTexRev_ = uploadedClassicTexRev_ = 0;
    meshProgram_ = glassProgram_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
