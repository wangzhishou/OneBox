#include "GlNoiseTerrainRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxNoiseTerrain3D";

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
        glGetShaderInfoLog(prog, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Program link error: %s", log);
        glDeleteProgram(prog);
        return 0;
    }
    return prog;
}

constexpr const char* kTerrainVert = R"(#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec3 aData;
uniform mat4 uViewProj;
out vec3 vWorldPos;
out vec3 vNormal;
out float vHeight;
out vec2 vUv;
void main() {
    vWorldPos = aPos;
    vNormal = aNormal;
    vHeight = aData.x;
    vUv = aData.yz;
    gl_Position = uViewProj * vec4(aPos, 1.0);
}
)";

constexpr const char* kTerrainFrag = R"(#version 300 es
precision highp float;
precision highp int;
in vec3 vWorldPos;
in vec3 vNormal;
in float vHeight;
in vec2 vUv;
out vec4 fragColor;

uniform vec3 uCamPos;
uniform float uIsDark;
uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uTertiary;
uniform vec4 uSurface;
uniform vec4 uOnSurface;

void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 L = normalize(vec3(-0.46, 0.84, 0.36));
    vec3 H = normalize(L + V);

    float h = clamp(vHeight, 0.0, 1.0);
    vec3 valley = mix(uSecondary.rgb, uSurface.rgb, mix(0.40, 0.16, uIsDark));
    vec3 mid = mix(uPrimary.rgb, uSecondary.rgb, 0.22);
    vec3 high = mix(uPrimary.rgb, uTertiary.rgb, 0.58);

    vec3 albedo = mix(valley, mid, smoothstep(0.06, 0.54, h));
    albedo = mix(albedo, high, smoothstep(0.50, 0.94, h));
    vec3 crestTint = mix(vec3(0.98, 0.95, 0.90), uTertiary.rgb, 0.42);
    albedo = mix(albedo, crestTint, smoothstep(0.84, 1.0, h) * 0.34);

    float slope = 1.0 - clamp(N.y, 0.0, 1.0);
    albedo = mix(albedo, uOnSurface.rgb, slope * mix(0.14, 0.24, uIsDark));

    float diff = max(dot(N, L), 0.0);
    float wrap = dot(N, L) * 0.5 + 0.5;
    vec3 skyAmbient = mix(uSurface.rgb * 0.88, uSecondary.rgb, 0.26);
    float ambientStrength = mix(0.44, 0.30, uIsDark);
    vec3 lit = albedo * (skyAmbient * ambientStrength + mix(uSecondary.rgb, vec3(1.0), 0.62) * (diff * 0.68 + wrap * 0.22));

    float spec = pow(max(dot(N, H), 0.0), 54.0) * mix(0.20, 0.15, uIsDark) * smoothstep(0.18, 0.8, h);
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.2) * 0.28;
    vec3 rimColor = mix(uTertiary.rgb, uPrimary.rgb, 0.35);

    float contourCoord = h * 18.0;
    float contourWidth = max(fwidth(contourCoord), 0.0008);
    float contourLine = 1.0 - min(abs(fract(contourCoord - 0.5) - 0.5) / contourWidth, 1.0);
    lit = mix(lit, uOnSurface.rgb, contourLine * mix(0.045, 0.065, uIsDark));

    lit += mix(vec3(1.0, 0.97, 0.92), uTertiary.rgb, 0.25) * spec;
    lit += rimColor * fresnel * smoothstep(0.12, 0.75, h);

    float peakGlow = smoothstep(0.86, 1.0, h) * (0.06 + 0.04 * sin(vWorldPos.x * 2.1 + vWorldPos.z * 1.7));
    lit += uTertiary.rgb * peakGlow;

    float camDist = length(vWorldPos - uCamPos);
    float distanceFog = smoothstep(7.8, 16.5, camDist) * 0.74;
    float lowMist = (1.0 - smoothstep(0.0, 0.34, h)) * 0.14;
    vec3 fogColor = mix(uSurface.rgb, uSecondary.rgb, 0.12);
    lit = mix(lit, fogColor, clamp(distanceFog + lowMist, 0.0, 0.86));

    fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
}
)";

constexpr const char* kGroundVert = R"(#version 300 es
precision highp float;
precision highp int;
uniform mat4 uViewProj;
uniform float uGroundY;
out vec2 vLocal;
void main() {
    const vec2 corners[6] = vec2[6](
        vec2(-1.0, -1.0), vec2(1.0, -1.0), vec2(-1.0, 1.0),
        vec2(-1.0, 1.0), vec2(1.0, -1.0), vec2(1.0, 1.0)
    );
    vec2 local = corners[gl_VertexID];
    vLocal = local;
    gl_Position = uViewProj * vec4(local.x * 3.5, uGroundY, local.y * 3.5, 1.0);
}
)";

constexpr const char* kGroundFrag = R"(#version 300 es
precision highp float;
precision highp int;
in vec2 vLocal;
out vec4 fragColor;

uniform float uIsDark;
uniform vec4 uPrimary;
uniform vec4 uSurface;
uniform vec4 uOnSurface;

void main() {
    float r = length(vLocal);
    if (r >= 1.0) discard;

    float shadow = exp(-r * r * 4.6) * mix(0.20, 0.44, uIsDark) * (1.0 - smoothstep(0.82, 1.0, r));

    vec2 gridCoord = vLocal * 3.5 / 0.42;
    vec2 grid = abs(fract(gridCoord - 0.5) - 0.5) / max(fwidth(gridCoord), vec2(0.0008));
    float line = 1.0 - min(min(grid.x, grid.y), 1.0);
    float gridAlpha = line * (1.0 - smoothstep(0.42, 0.88, r)) * mix(0.075, 0.11, uIsDark);

    float ringDist = abs(r - 0.635);
    float ring = 1.0 - smoothstep(0.0, fwidth(r) * 2.2 + 0.002, ringDist);
    float ringAlpha = ring * mix(0.10, 0.14, uIsDark) * (1.0 - smoothstep(0.78, 0.95, r));

    float alpha = clamp(shadow + gridAlpha + ringAlpha * (1.0 - shadow), 0.0, 0.65);
    vec3 color = mix(uOnSurface.rgb, uPrimary.rgb, ringAlpha / max(alpha, 0.001) * 0.55);
    fragColor = vec4(color, alpha);
}
)";

constexpr const char* kMoteVert = R"(#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec2 aMeta;
uniform mat4 uViewProj;
uniform float uPointScale;
out float vAlpha;
void main() {
    vec4 clip = uViewProj * vec4(aPos, 1.0);
    gl_Position = clip;
    gl_PointSize = clamp(aMeta.x * uPointScale / max(0.6, clip.w), 1.5, 11.0);
    vAlpha = aMeta.y;
}
)";

constexpr const char* kMoteFrag = R"(#version 300 es
precision highp float;
in float vAlpha;
out vec4 fragColor;
uniform float uIsDark;
uniform vec4 uPrimary;
uniform vec4 uTertiary;
void main() {
    vec2 p = gl_PointCoord * 2.0 - 1.0;
    float d2 = dot(p, p);
    if (d2 > 1.0) discard;
    float glow = exp(-d2 * 3.4) * (1.0 - d2);
    vec3 color = mix(uPrimary.rgb, uTertiary.rgb, 0.35);
    color = mix(color, vec3(1.0, 0.98, 0.94), mix(0.32, 0.55, uIsDark));
    fragColor = vec4(color, glow * vAlpha * mix(0.72, 1.0, uIsDark));
}
)";

}  // namespace

bool GlNoiseTerrainRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    terrainProgram_ = linkProgram(kTerrainVert, kTerrainFrag);
    groundProgram_ = linkProgram(kGroundVert, kGroundFrag);
    moteProgram_ = linkProgram(kMoteVert, kMoteFrag);
    if (!terrainProgram_ || !groundProgram_ || !moteProgram_) {
        ready_ = false;
        return false;
    }

    terrainU_.viewProj = glGetUniformLocation(terrainProgram_, "uViewProj");
    terrainU_.camPos = glGetUniformLocation(terrainProgram_, "uCamPos");
    terrainU_.isDark = glGetUniformLocation(terrainProgram_, "uIsDark");
    terrainU_.primary = glGetUniformLocation(terrainProgram_, "uPrimary");
    terrainU_.secondary = glGetUniformLocation(terrainProgram_, "uSecondary");
    terrainU_.tertiary = glGetUniformLocation(terrainProgram_, "uTertiary");
    terrainU_.surface = glGetUniformLocation(terrainProgram_, "uSurface");
    terrainU_.onSurface = glGetUniformLocation(terrainProgram_, "uOnSurface");

    groundU_.viewProj = glGetUniformLocation(groundProgram_, "uViewProj");
    groundU_.groundY = glGetUniformLocation(groundProgram_, "uGroundY");
    groundU_.isDark = glGetUniformLocation(groundProgram_, "uIsDark");
    groundU_.primary = glGetUniformLocation(groundProgram_, "uPrimary");
    groundU_.surface = glGetUniformLocation(groundProgram_, "uSurface");
    groundU_.onSurface = glGetUniformLocation(groundProgram_, "uOnSurface");

    moteU_.viewProj = glGetUniformLocation(moteProgram_, "uViewProj");
    moteU_.pointScale = glGetUniformLocation(moteProgram_, "uPointScale");
    moteU_.isDark = glGetUniformLocation(moteProgram_, "uIsDark");
    moteU_.primary = glGetUniformLocation(moteProgram_, "uPrimary");
    moteU_.tertiary = glGetUniformLocation(moteProgram_, "uTertiary");

    glGenVertexArrays(1, &terrainVao_);
    glGenBuffers(1, &terrainVbo_);
    glGenBuffers(1, &terrainIbo_);
    glBindVertexArray(terrainVao_);
    glBindBuffer(GL_ARRAY_BUFFER, terrainVbo_);
    constexpr GLsizei stride = static_cast<GLsizei>(9 * sizeof(float));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(0));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(3 * sizeof(float)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(6 * sizeof(float)));
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, terrainIbo_);

    glGenVertexArrays(1, &groundVao_);

    glGenVertexArrays(1, &moteVao_);
    glGenBuffers(1, &moteVbo_);
    glBindVertexArray(moteVao_);
    glBindBuffer(GL_ARRAY_BUFFER, moteVbo_);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, static_cast<GLsizei>(5 * sizeof(float)), reinterpret_cast<const void*>(0));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, static_cast<GLsizei>(5 * sizeof(float)), reinterpret_cast<const void*>(3 * sizeof(float)));

    glBindBuffer(GL_ARRAY_BUFFER, 0);
    glBindVertexArray(0);

    ready_ = true;
    return true;
}

void GlNoiseTerrainRenderer::uploadGeometry(const NoiseTerrain3DScene& scene) {
    if (scene.vertices.empty()) return;
    const bool indicesChanged = static_cast<GLsizei>(scene.indices.size()) != terrainIndexCount_;
    if (scene.geometryRevision == uploadedGeometryRevision_ && !indicesChanged) return;

    glBindVertexArray(terrainVao_);
    glBindBuffer(GL_ARRAY_BUFFER, terrainVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.vertices.size() * sizeof(NoiseTerrainVertex)),
        scene.vertices.data(),
        GL_DYNAMIC_DRAW
    );
    if (indicesChanged) {
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, terrainIbo_);
        glBufferData(
            GL_ELEMENT_ARRAY_BUFFER,
            static_cast<GLsizeiptr>(scene.indices.size() * sizeof(std::uint32_t)),
            scene.indices.data(),
            GL_STATIC_DRAW
        );
        terrainIndexCount_ = static_cast<GLsizei>(scene.indices.size());
    }
    uploadedGeometryRevision_ = scene.geometryRevision;
}

void GlNoiseTerrainRenderer::ensureMoteCapacity(std::size_t count) {
    const std::size_t floats = count * 5U;
    if (floats <= moteCapacityFloats_) return;
    moteCapacityFloats_ = std::max<std::size_t>(floats, 64U);
    glBindBuffer(GL_ARRAY_BUFFER, moteVbo_);
    glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(moteCapacityFloats_ * sizeof(float)), nullptr, GL_DYNAMIC_DRAW);
}

void GlNoiseTerrainRenderer::draw(const NoiseTerrain3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (width <= 0 || height <= 0 || scene.vertices.empty() || scene.indices.empty()) return;
    if (!ensureInitialized()) return;

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);
    glEnable(GL_DEPTH_TEST);
    glDepthFunc(GL_LEQUAL);
    glDepthMask(GL_TRUE);
    glClear(GL_DEPTH_BUFFER_BIT);
    glDisable(GL_CULL_FACE);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    const float aspect = static_cast<float>(width) / static_cast<float>(std::max(1, height));
    const float fovRad = scene.fovDegrees * (3.14159265358979323846F / 180.0F);
    const Mat4 proj = Mat4::perspective(fovRad, aspect, 0.2F, 60.0F);
    const Mat4 view = Mat4::lookAt(scene.cameraPos, scene.cameraTarget, scene.cameraUp);
    const Mat4 viewProj = proj * view;

    // 1. Soft contact shadow + faint reference grid disc below the relief
    glDepthMask(GL_FALSE);
    glUseProgram(groundProgram_);
    glUniformMatrix4fv(groundU_.viewProj, 1, GL_FALSE, viewProj.m.data());
    glUniform1f(groundU_.groundY, -0.595F);
    glUniform1f(groundU_.isDark, scene.isDarkTheme);
    glUniform4fv(groundU_.primary, 1, scene.primaryColor.data());
    glUniform4fv(groundU_.surface, 1, scene.surfaceColor.data());
    glUniform4fv(groundU_.onSurface, 1, scene.onSurfaceColor.data());
    glBindVertexArray(groundVao_);
    glDrawArrays(GL_TRIANGLES, 0, 6);

    // 2. Terrain heightfield with central-difference normals and theme palette
    glDepthMask(GL_TRUE);
    uploadGeometry(scene);
    glUseProgram(terrainProgram_);
    glUniformMatrix4fv(terrainU_.viewProj, 1, GL_FALSE, viewProj.m.data());
    glUniform3f(terrainU_.camPos, scene.cameraPos.x, scene.cameraPos.y, scene.cameraPos.z);
    glUniform1f(terrainU_.isDark, scene.isDarkTheme);
    glUniform4fv(terrainU_.primary, 1, scene.primaryColor.data());
    glUniform4fv(terrainU_.secondary, 1, scene.secondaryColor.data());
    glUniform4fv(terrainU_.tertiary, 1, scene.tertiaryColor.data());
    glUniform4fv(terrainU_.surface, 1, scene.surfaceColor.data());
    glUniform4fv(terrainU_.onSurface, 1, scene.onSurfaceColor.data());
    glBindVertexArray(terrainVao_);
    glDrawElements(GL_TRIANGLES, terrainIndexCount_, GL_UNSIGNED_INT, nullptr);

    // 3. Sparse procedural dust motes
    const std::uint32_t moteCount = std::min<std::uint32_t>(scene.moteCount, static_cast<std::uint32_t>(NoiseTerrain3DScene::kMaxMotes));
    if (moteCount > 0) {
        std::array<float, NoiseTerrain3DScene::kMaxMotes * 5U> moteData{};
        for (std::uint32_t i = 0; i < moteCount; ++i) {
            const auto& m = scene.motes[i];
            float* dst = moteData.data() + static_cast<std::size_t>(i) * 5U;
            dst[0] = m.x;
            dst[1] = m.y;
            dst[2] = m.z;
            dst[3] = m.size;
            dst[4] = m.alpha;
        }
        glDepthMask(GL_FALSE);
        glUseProgram(moteProgram_);
        glUniformMatrix4fv(moteU_.viewProj, 1, GL_FALSE, viewProj.m.data());
        const float pointScale = static_cast<float>(height) / (2.0F * std::tan(fovRad * 0.5F));
        glUniform1f(moteU_.pointScale, pointScale);
        glUniform1f(moteU_.isDark, scene.isDarkTheme);
        glUniform4fv(moteU_.primary, 1, scene.primaryColor.data());
        glUniform4fv(moteU_.tertiary, 1, scene.tertiaryColor.data());
        glBindVertexArray(moteVao_);
        ensureMoteCapacity(moteCount);
        glBufferSubData(GL_ARRAY_BUFFER, 0, static_cast<GLsizeiptr>(moteData.size() * sizeof(float)), moteData.data());
        glDrawArrays(GL_POINTS, 0, static_cast<GLsizei>(moteCount));
    }

    // Restore GL state expected by the shared render graph
    glDepthMask(GL_TRUE);
    glBindVertexArray(0);
    glDisable(GL_CULL_FACE);
    glDisable(GL_DEPTH_TEST);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlNoiseTerrainRenderer::destroy() {
    if (terrainProgram_) glDeleteProgram(terrainProgram_);
    if (groundProgram_) glDeleteProgram(groundProgram_);
    if (moteProgram_) glDeleteProgram(moteProgram_);
    if (terrainVao_) glDeleteVertexArrays(1, &terrainVao_);
    if (terrainVbo_) glDeleteBuffers(1, &terrainVbo_);
    if (terrainIbo_) glDeleteBuffers(1, &terrainIbo_);
    if (groundVao_) glDeleteVertexArrays(1, &groundVao_);
    if (moteVao_) glDeleteVertexArrays(1, &moteVao_);
    if (moteVbo_) glDeleteBuffers(1, &moteVbo_);

    terrainProgram_ = groundProgram_ = moteProgram_ = 0;
    terrainVao_ = terrainVbo_ = terrainIbo_ = 0;
    groundVao_ = 0;
    moteVao_ = moteVbo_ = 0;
    terrainIndexCount_ = 0;
    moteCapacityFloats_ = 0;
    uploadedGeometryRevision_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
