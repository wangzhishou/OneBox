#include "GlDecisionWheelRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstddef>
#include <vector>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr GLenum kGlTextureMaxAnisotropyExt = 0x84FE;
constexpr GLenum kGlMaxTextureMaxAnisotropyExt = 0x84FF;

struct WheelVertex {
    float x, y, z;
    float nx, ny, nz;
    float u, v;
    float roughness;
    float metallic;
    float useTex;
};

constexpr const char* kBackdropVert = R"(#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0) : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

// Pure transparent backdrop: ZERO gray halo/shadow, only crisp theme ripples & settle sparks
constexpr const char* kBackdropFrag = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform vec2 uResolution;
uniform vec2 uHeroCenter;
uniform float uHeroScale;
uniform float uSettleGlow;
uniform vec3 uPrimary;
uniform vec3 uTertiary;
uniform vec4 uRipples[4];
uniform int uParticleCount;
uniform vec4 uParticlesA[32]; // xy, size, alpha
uniform vec4 uParticlesB[32]; // rot, tintMix, 0, 0
out vec4 fragColor;

void main() {
    float minDim = max(min(uResolution.x, uResolution.y), 1.0);
    float rad = 0.42 * clamp(uHeroScale, 0.6, 1.3);

    float rippleAcc = 0.0;
    for (int i = 0; i < 4; ++i) {
        vec4 rp = uRipples[i];
        if (rp.z >= 0.0 && rp.z < 1.25) {
            vec2 rd = (vUv - rp.xy) * (uResolution / minDim);
            float rDist = length(rd);
            float waveR = rad * 0.90 + rp.z * 0.30;
            float fade = 1.0 - rp.z / 1.25;
            fade = fade * fade;
            rippleAcc += exp(-pow((rDist - waveR) / 0.012, 2.0)) * fade * rp.w * 0.32;
        }
    }

    vec3 col = mix(uPrimary, uTertiary, 0.25 + 0.35 * uSettleGlow);
    float alpha = clamp(rippleAcc, 0.0, 0.42);

    vec3 sparkColor = vec3(0.0);
    float sparkAlpha = 0.0;
    int count = clamp(uParticleCount, 0, 32);
    for (int i = 0; i < count; ++i) {
        vec4 pa = uParticlesA[i];
        if (pa.w <= 0.005) continue;
        vec2 pd = (vUv - pa.xy) * (uResolution / minDim);
        float c = cos(uParticlesB[i].x);
        float s = sin(uParticlesB[i].x);
        vec2 rp = vec2(pd.x * c - pd.y * s, pd.x * s + pd.y * c);
        float sz = max(pa.z, 0.002);
        float dDiamond = (abs(rp.x) + abs(rp.y)) / sz;
        float dCore = length(rp) / (sz * 0.45);
        float shape = smoothstep(1.0, 0.15, dDiamond) * 0.72 + smoothstep(1.0, 0.0, dCore) * 0.45;
        float a = clamp(shape * pa.w, 0.0, 1.0);
        vec3 pc = mix(uPrimary, mix(uTertiary, vec3(1.0), 0.45), uParticlesB[i].y);
        sparkColor += pc * a;
        sparkAlpha = max(sparkAlpha, a);
    }

    vec3 finalCol = clamp(col * alpha + sparkColor * 0.85, 0.0, 1.0);
    float finalAlpha = clamp(alpha + sparkAlpha * 0.75, 0.0, 0.82);
    fragColor = vec4(finalCol, finalAlpha);
}
)";

constexpr const char* kMeshVert = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec2 aUv;
layout(location=3) in vec3 aMat; // x=roughness, y=metallic, z=useTexture

uniform mat4 uViewProj;
uniform mat4 uModel;
uniform float uDepthFactor; // 0.0 (2D flat) .. 0.55 (2.5D) .. 1.0 (3D sculpted)

out vec3 vLocalPos;
out vec3 vWorldPos;
out vec3 vWorldNormal;
out vec2 vUv;
out vec3 vMat;

void main() {
    vec3 scaledPos = vec3(aPos.x, aPos.y * mix(0.08, 1.0, uDepthFactor), aPos.z);
    vLocalPos = scaledPos;
    vec4 worldPos = uModel * vec4(scaledPos, 1.0);
    vWorldPos = worldPos.xyz;
    vec3 nScaled = normalize(vec3(aNormal.x * mix(0.15, 1.0, uDepthFactor), aNormal.y, aNormal.z * mix(0.15, 1.0, uDepthFactor)));
    vWorldNormal = normalize(mat3(uModel) * nScaled);
    vUv = aUv;
    vMat = aMat;
    gl_Position = uViewProj * worldPos;
}
)";

// Borderless, shadowless 2D / 2.5D / 3D precision wheel fragment shader:
// - ZERO outer gray border frame, ZERO dark cast shadows, ZERO murky Rim AO
// - 2D mode: pure luminous flat vector-like surface
// - 2.5D / 3D mode: clean beveled ceramic/acrylic slab thickness using each sector's own edge hue
constexpr const char* kMeshFrag = R"(#version 300 es
precision highp float;
in vec3 vLocalPos;
in vec3 vWorldPos;
in vec3 vWorldNormal;
in vec2 vUv;
in vec3 vMat;

uniform vec3 uCameraPos;
uniform vec3 uPrimary;
uniform vec3 uSurface;
uniform vec3 uOnSurface;
uniform vec2 uTilt;
uniform float uIsDark;
uniform float uHasTex;
uniform sampler2D uDialTex;
uniform vec3 uWinnerRange; // x=startRad, y=sweepRad, z=hasHighlight
uniform float uSettleGlow;
uniform float uSpinEnergy;
uniform float uDepthFactor;
uniform int uPartId; // 1=dial(top+side), 2=peg, 3=hub, 4=pointer

out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    vec3 N = normalize(vWorldNormal);
    vec3 V = normalize(uCameraPos - vWorldPos);
    float ndotv = max(dot(N, V), 0.0);
    float depth = clamp(uDepthFactor, 0.0, 1.0);

    float roughness = clamp(vMat.x, 0.12, 0.95);
    float metallic = clamp(vMat.y, 0.0, 1.0);
    float useTex = vMat.z * uHasTex;

    vec3 hubBase = mix(
        mix(uSurface, vec3(0.98, 0.98, 0.99), 0.72),
        mix(uSurface, uOnSurface, 0.14),
        uIsDark
    );
    vec3 pegBase = mix(
        mix(uPrimary, vec3(0.98, 0.98, 0.99), 0.62),
        mix(uPrimary, uOnSurface, 0.60),
        uIsDark
    );

    vec3 albedo = hubBase;
    float outAlpha = 0.88;
    bool isDialSkirt = false;

    if (uPartId == 1) {
        vec4 texSample = useTex > 0.5 ? texture(uDialTex, vUv) : vec4(uSurface, 0.74);
        albedo = texSample.rgb;
        isDialSkirt = (vLocalPos.y < -0.002 && depth > 0.05);
        if (isDialSkirt) {
            // Sector's own color wraps smoothly down the 3D cylinder wall (slightly richer translucent edge)
            float verticalGrad = smoothstep(-0.14, 0.0, vLocalPos.y);
            albedo *= mix(0.78, 0.94, verticalGrad);
            outAlpha = 0.82;
        } else {
            // Frosted-acrylic dial translucency (~0.74) with crisp ~0.97 alpha on baked text strokes
            outAlpha = clamp(texSample.a, 0.68, 0.98);
            if (depth > 0.08) {
                float grain = (hash12(floor(vUv * 420.0)) - 0.5) * 0.018 * depth;
                albedo = clamp(albedo + grain, 0.0, 1.0);
            }
        }
    } else if (uPartId == 2) {
        albedo = pegBase;
        outAlpha = 0.92;
    } else if (uPartId == 3) {
        // Minimal translucent frosted center cap with crisp play icon when idle
        outAlpha = 0.84;
        float hr = length(vLocalPos.xz);
        float innerRing = exp(-pow((hr - 0.135) / 0.007, 2.0)) * (0.20 + 0.45 * uSpinEnergy + 0.45 * uSettleGlow);
        albedo = mix(hubBase, uPrimary, clamp(innerRing * 0.65, 0.0, 0.75));
        if (abs(N.y) > 0.55) {
            vec2 tp = vLocalPos.xz;
            float tri = max(abs(tp.y) - (0.044 - tp.x) * 0.62, -tp.x - 0.030);
            float triMask = (1.0 - smoothstep(-0.003, 0.004, tri)) * (1.0 - smoothstep(0.02, 0.16, uSpinEnergy));
            albedo = mix(albedo, uPrimary, triMask * 0.88);
            outAlpha = mix(outAlpha, 0.96, triMask);
        }
    } else if (uPartId == 4) {
        // Crisp borderless pointer blade in theme primary + clean center rivet
        float pivotDist = length(vLocalPos.xz);
        float isPivot = 1.0 - smoothstep(0.024, 0.034, pivotDist);
        albedo = mix(uPrimary, mix(vec3(1.0), hubBase, 0.35), isPivot);
        outAlpha = 0.94;
    }

    // Winner sector luminous highlight (works cleanly in 2D, 2.5D, and 3D)
    float winnerGlow = 0.0;
    if (uPartId == 1 && !isDialSkirt && uWinnerRange.z > 0.01) {
        float radial = length(vLocalPos.xz);
        if (radial > 0.185 && radial < 0.995) {
            float ang = atan(vLocalPos.x, -vLocalPos.z);
            if (ang < 0.0) ang += 6.28318530718;
            float rel = mod(ang - uWinnerRange.x + 6.28318530718, 6.28318530718);
            if (rel <= uWinnerRange.y) {
                float edgeSoft = smoothstep(0.0, 0.022, rel) * smoothstep(0.0, 0.022, uWinnerRange.y - rel);
                winnerGlow = uWinnerRange.z * edgeSoft * (0.11 + 0.12 * uSettleGlow);
            }
        }
    }

    // Clean, shadowless directional + studio softbox shading scaled by depthFactor
    vec3 keyDir = normalize(vec3(-0.30 + uTilt.x * 0.42, 1.30, 0.42 + uTilt.y * 0.42));
    vec3 fillDir = normalize(vec3(0.58, 0.65, -0.45));
    vec3 H = normalize(keyDir + V);

    float keyDiff = max(dot(N, keyDir), 0.0);
    float fillDiff = max(dot(N, fillDir), 0.0);
    float shininess = mix(92.0, 18.0, roughness);
    float spec = pow(max(dot(N, H), 0.0), shininess) * mix(0.65, 0.12, roughness);
    float fresnel = pow(1.0 - ndotv, 3.0);

    float lightFactor = mix(0.86, 1.0, keyDiff * 0.78 + fillDiff * 0.22);
    vec3 lit3D = albedo * lightFactor
        + mix(vec3(1.0), albedo, metallic) * spec * (uPartId == 1 ? 0.30 : 0.72)
        + mix(uPrimary, vec3(1.0), 0.45) * fresnel * (isDialSkirt ? 0.26 : (uPartId == 1 ? 0.06 : 0.18));

    // Blend smoothly between pure flat 2D (depth=0) and luminous shadowless 2.5D/3D (depth=0.55..1.0)
    vec3 color = mix(albedo, lit3D, depth);
    if (winnerGlow > 0.001) {
        color = mix(color, mix(color + vec3(0.28), vec3(1.0), 0.30), clamp(winnerGlow * 1.6, 0.0, 0.38));
        outAlpha = mix(outAlpha, 0.90, clamp(winnerGlow * 1.6, 0.0, 0.5));
    }

    // Output premultiplied alpha so GlRenderer composites translucent glass cleanly over any App background
    vec3 clamped = clamp(color, 0.0, 1.0);
    fragColor = vec4(clamped * outAlpha, outAlpha);
}
)";

GLuint compileShader(GLenum type, const char* src) {
    GLuint s = glCreateShader(type);
    glShaderSource(s, 1, &src, nullptr);
    glCompileShader(s);
    GLint ok = GL_FALSE;
    glGetShaderiv(s, GL_COMPILE_STATUS, &ok);
    if (ok != GL_TRUE) {
        char log[512];
        glGetShaderInfoLog(s, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, "GlDecisionWheel", "Shader compile error: %s", log);
        glDeleteShader(s);
        return 0;
    }
    return s;
}

GLuint linkProgram(const char* vsSrc, const char* fsSrc) {
    GLuint vs = compileShader(GL_VERTEX_SHADER, vsSrc);
    GLuint fs = compileShader(GL_FRAGMENT_SHADER, fsSrc);
    if (!vs || !fs) {
        if (vs) glDeleteShader(vs);
        if (fs) glDeleteShader(fs);
        return 0;
    }
    GLuint prog = glCreateProgram();
    glAttachShader(prog, vs);
    glAttachShader(prog, fs);
    glLinkProgram(prog);
    glDeleteShader(vs);
    glDeleteShader(fs);
    GLint ok = GL_FALSE;
    glGetProgramiv(prog, GL_LINK_STATUS, &ok);
    if (ok != GL_TRUE) {
        char log[512];
        glGetProgramInfoLog(prog, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, "GlDecisionWheel", "Program link error: %s", log);
        glDeleteProgram(prog);
        return 0;
    }
    return prog;
}

Mat4 makeRotY(float rad) {
    const float c = std::cos(rad);
    const float s = std::sin(rad);
    Mat4 out{};
    out.m[0] = c;   out.m[8] = s;
    out.m[2] = -s;  out.m[10] = c;
    return out;
}

Mat4 makeTranslate(float x, float y, float z) {
    Mat4 out{};
    out.m[12] = x;
    out.m[13] = y;
    out.m[14] = z;
    return out;
}

void uploadMesh(
    const std::vector<WheelVertex>& verts,
    const std::vector<std::uint32_t>& indices,
    GLuint& vao,
    GLuint& vbo,
    GLuint& ibo,
    GLsizei& indexCount
) {
    glGenVertexArrays(1, &vao);
    glGenBuffers(1, &vbo);
    glGenBuffers(1, &ibo);
    glBindVertexArray(vao);
    glBindBuffer(GL_ARRAY_BUFFER, vbo);
    glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(verts.size() * sizeof(WheelVertex)), verts.data(), GL_STATIC_DRAW);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo);
    glBufferData(GL_ELEMENT_ARRAY_BUFFER, static_cast<GLsizeiptr>(indices.size() * sizeof(std::uint32_t)), indices.data(), GL_STATIC_DRAW);

    const GLsizei stride = static_cast<GLsizei>(sizeof(WheelVertex));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(WheelVertex, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(WheelVertex, nx)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 2, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(WheelVertex, u)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<const void*>(offsetof(WheelVertex, roughness)));

    glBindVertexArray(0);
    indexCount = static_cast<GLsizei>(indices.size());
}

void buildLatheRing(
    const std::vector<std::pair<float, float>>& profile,
    int segments,
    float roughness,
    float metallic,
    float useTex,
    std::vector<WheelVertex>& verts,
    std::vector<std::uint32_t>& indices
) {
    const std::uint32_t base = static_cast<std::uint32_t>(verts.size());
    const int ringCount = static_cast<int>(profile.size());
    for (int p = 0; p < ringCount; ++p) {
        const float r = profile[static_cast<std::size_t>(p)].first;
        const float y = profile[static_cast<std::size_t>(p)].second;
        const int prev = std::max(0, p - 1);
        const int next = std::min(ringCount - 1, p + 1);
        const float dr = profile[static_cast<std::size_t>(next)].first - profile[static_cast<std::size_t>(prev)].first;
        const float dy = profile[static_cast<std::size_t>(next)].second - profile[static_cast<std::size_t>(prev)].second;
        float nr = -dy;
        float ny = dr;
        const float len = std::sqrt(nr * nr + ny * ny);
        if (len > 1e-5F) {
            nr /= len;
            ny /= len;
        } else {
            nr = 0.0F;
            ny = 1.0F;
        }

        for (int s = 0; s <= segments; ++s) {
            const float a = (static_cast<float>(s) / static_cast<float>(segments)) * 2.0F * kPi;
            const float ca = std::cos(a);
            const float sa = std::sin(a);
            const float x = r * sa;
            const float z = -r * ca;
            // Sample just inside the dial rim (0.985) so each sector's clean color wraps down the 3D skirt
            const float uvR = std::min(r, 0.985F);
            const float u = 0.5F + (uvR * sa) * 0.5F;
            const float v = 0.5F + (-uvR * ca) * 0.5F;
            verts.push_back({x, y, z, nr * sa, ny, -nr * ca, u, v, roughness, metallic, useTex});
        }
    }

    const int stride = segments + 1;
    for (int p = 0; p < ringCount - 1; ++p) {
        for (int s = 0; s < segments; ++s) {
            const std::uint32_t i0 = base + static_cast<std::uint32_t>(p * stride + s);
            const std::uint32_t i1 = i0 + 1;
            const std::uint32_t i2 = i0 + static_cast<std::uint32_t>(stride);
            const std::uint32_t i3 = i2 + 1;
            indices.push_back(i0);
            indices.push_back(i2);
            indices.push_back(i1);
            indices.push_back(i1);
            indices.push_back(i2);
            indices.push_back(i3);
        }
    }
}

}  // namespace

GlDecisionWheelRenderer::~GlDecisionWheelRenderer() {
    destroy();
}

void GlDecisionWheelRenderer::destroyMesh(MeshBuffer& mesh) {
    if (mesh.ibo) glDeleteBuffers(1, &mesh.ibo);
    if (mesh.vbo) glDeleteBuffers(1, &mesh.vbo);
    if (mesh.vao) glDeleteVertexArrays(1, &mesh.vao);
    mesh = {};
}

void GlDecisionWheelRenderer::destroy() {
    destroyMesh(dialMesh_);
    destroyMesh(pegMesh_);
    destroyMesh(hubMesh_);
    destroyMesh(pointerMesh_);
    if (dialTexture_) {
        glDeleteTextures(1, &dialTexture_);
        dialTexture_ = 0;
    }
    if (emptyVao_) {
        glDeleteVertexArrays(1, &emptyVao_);
        emptyVao_ = 0;
    }
    if (backdropProgram_) {
        glDeleteProgram(backdropProgram_);
        backdropProgram_ = 0;
    }
    if (meshProgram_) {
        glDeleteProgram(meshProgram_);
        meshProgram_ = 0;
    }
    initialized_ = false;
    initFailed_ = false;
    hasDialTexture_ = false;
    uploadedTexRevision_ = 0;
}

void GlDecisionWheelRenderer::buildDialMesh() {
    std::vector<WheelVertex> verts;
    std::vector<std::uint32_t> indices;
    constexpr int kSegs = 96;
    constexpr float kMaxR = 1.00F;

    // 1. Razor-clean flat top dial face (0 .. 0.985)
    verts.push_back({0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.5F, 0.5F, 0.42F, 0.04F, 1.0F});
    const std::uint32_t rimStart = 1;
    for (int s = 0; s <= kSegs; ++s) {
        const float a = (static_cast<float>(s) / static_cast<float>(kSegs)) * 2.0F * kPi;
        const float sa = std::sin(a);
        const float ca = std::cos(a);
        const float x = kMaxR * sa;
        const float z = -kMaxR * ca;
        verts.push_back({x, 0.0F, z, 0.0F, 1.0F, 0.0F, 0.5F + x * 0.5F, 0.5F + z * 0.5F, 0.42F, 0.04F, 1.0F});
    }
    for (int s = 0; s < kSegs; ++s) {
        indices.push_back(0);
        indices.push_back(rimStart + static_cast<std::uint32_t>(s + 1));
        indices.push_back(rimStart + static_cast<std::uint32_t>(s));
    }

    // 2. Borderless beveled cylindrical slab skirt colored seamlessly by each sector's own edge hue
    const std::vector<std::pair<float, float>> skirtProfile = {
        {0.988F,  0.000F},
        {1.004F, -0.016F},
        {1.004F, -0.125F},
        {0.986F, -0.145F},
    };
    buildLatheRing(skirtProfile, kSegs, 0.30F, 0.14F, 1.0F, verts, indices);

    uploadMesh(verts, indices, dialMesh_.vao, dialMesh_.vbo, dialMesh_.ibo, dialMesh_.indexCount);
}

void GlDecisionWheelRenderer::buildPegMesh() {
    std::vector<WheelVertex> verts;
    std::vector<std::uint32_t> indices;
    const std::vector<std::pair<float, float>> profile = {
        {0.022F,  0.000F},
        {0.022F,  0.042F},
        {0.017F,  0.056F},
        {0.008F,  0.062F},
        {0.001F,  0.064F},
    };
    buildLatheRing(profile, 18, 0.20F, 0.72F, 0.0F, verts, indices);
    uploadMesh(verts, indices, pegMesh_.vao, pegMesh_.vbo, pegMesh_.ibo, pegMesh_.indexCount);
}

void GlDecisionWheelRenderer::buildHubMesh() {
    std::vector<WheelVertex> verts;
    std::vector<std::uint32_t> indices;
    // Clean, minimal borderless tactile center button flush over dial center
    const std::vector<std::pair<float, float>> profile = {
        {0.186F,  0.000F},
        {0.186F,  0.028F},
        {0.172F,  0.044F},
        {0.001F,  0.046F},
    };
    buildLatheRing(profile, 64, 0.28F, 0.18F, 0.0F, verts, indices);
    uploadMesh(verts, indices, hubMesh_.vao, hubMesh_.vbo, hubMesh_.ibo, hubMesh_.indexCount);
}

void GlDecisionWheelRenderer::buildPointerMesh() {
    std::vector<WheelVertex> verts;
    std::vector<std::uint32_t> indices;

    // Small minimal pivot cap
    const std::vector<std::pair<float, float>> bossProfile = {
        {0.044F, 0.010F},
        {0.044F, 0.072F},
        {0.032F, 0.084F},
        {0.001F, 0.086F},
    };
    buildLatheRing(bossProfile, 24, 0.24F, 0.45F, 0.0F, verts, indices);

    // Clean dual-bevel pointer blade pointing along +Z
    const auto addTri = [&](Vec3 a, Vec3 b, Vec3 c) {
        const Vec3 n = (b - a).cross(c - a).normalized();
        const std::uint32_t idx = static_cast<std::uint32_t>(verts.size());
        verts.push_back({a.x, a.y, a.z, n.x, n.y, n.z, 0.0F, 0.0F, 0.26F, 0.25F, 0.0F});
        verts.push_back({b.x, b.y, b.z, n.x, n.y, n.z, 0.0F, 0.0F, 0.26F, 0.25F, 0.0F});
        verts.push_back({c.x, c.y, c.z, n.x, n.y, n.z, 0.0F, 0.0F, 0.26F, 0.25F, 0.0F});
        indices.push_back(idx);
        indices.push_back(idx + 1);
        indices.push_back(idx + 2);
    };

    const Vec3 backTop{0.0F, 0.082F, -0.022F};
    const Vec3 ridgeMid{0.0F, 0.080F, 0.048F};
    const Vec3 tip{0.0F, 0.042F, 0.215F};
    const Vec3 leftWing{-0.056F, 0.054F, 0.022F};
    const Vec3 rightWing{0.056F, 0.054F, 0.022F};
    const Vec3 leftBot{-0.048F, 0.030F, 0.022F};
    const Vec3 rightBot{0.048F, 0.030F, 0.022F};
    const Vec3 tipBot{0.0F, 0.032F, 0.205F};

    addTri(backTop, leftWing, ridgeMid);
    addTri(backTop, ridgeMid, rightWing);
    addTri(ridgeMid, leftWing, tip);
    addTri(ridgeMid, tip, rightWing);
    addTri(leftWing, leftBot, tipBot);
    addTri(leftWing, tipBot, tip);
    addTri(rightWing, tip, tipBot);
    addTri(rightWing, tipBot, rightBot);

    uploadMesh(verts, indices, pointerMesh_.vao, pointerMesh_.vbo, pointerMesh_.ibo, pointerMesh_.indexCount);
}

bool GlDecisionWheelRenderer::ensureResources() {
    if (initialized_) return true;
    if (initFailed_) return false;

    backdropProgram_ = linkProgram(kBackdropVert, kBackdropFrag);
    meshProgram_ = linkProgram(kMeshVert, kMeshFrag);
    if (!backdropProgram_ || !meshProgram_) {
        initFailed_ = true;
        return false;
    }

    glGenVertexArrays(1, &emptyVao_);

    bdResolutionLoc_ = glGetUniformLocation(backdropProgram_, "uResolution");
    bdCenterLoc_ = glGetUniformLocation(backdropProgram_, "uHeroCenter");
    bdScaleLoc_ = glGetUniformLocation(backdropProgram_, "uHeroScale");
    bdSettleLoc_ = glGetUniformLocation(backdropProgram_, "uSettleGlow");
    bdPrimaryLoc_ = glGetUniformLocation(backdropProgram_, "uPrimary");
    bdTertiaryLoc_ = glGetUniformLocation(backdropProgram_, "uTertiary");
    bdRipplesLoc_ = glGetUniformLocation(backdropProgram_, "uRipples");
    bdParticleCountLoc_ = glGetUniformLocation(backdropProgram_, "uParticleCount");
    bdParticlesALoc_ = glGetUniformLocation(backdropProgram_, "uParticlesA");
    bdParticlesBLoc_ = glGetUniformLocation(backdropProgram_, "uParticlesB");

    mViewProjLoc_ = glGetUniformLocation(meshProgram_, "uViewProj");
    mModelLoc_ = glGetUniformLocation(meshProgram_, "uModel");
    mCameraPosLoc_ = glGetUniformLocation(meshProgram_, "uCameraPos");
    mPrimaryLoc_ = glGetUniformLocation(meshProgram_, "uPrimary");
    mSurfaceLoc_ = glGetUniformLocation(meshProgram_, "uSurface");
    mOnSurfaceLoc_ = glGetUniformLocation(meshProgram_, "uOnSurface");
    mTiltLoc_ = glGetUniformLocation(meshProgram_, "uTilt");
    mIsDarkLoc_ = glGetUniformLocation(meshProgram_, "uIsDark");
    mHasTexLoc_ = glGetUniformLocation(meshProgram_, "uHasTex");
    mDialTexLoc_ = glGetUniformLocation(meshProgram_, "uDialTex");
    mWinnerRangeLoc_ = glGetUniformLocation(meshProgram_, "uWinnerRange");
    mSettleGlowLoc_ = glGetUniformLocation(meshProgram_, "uSettleGlow");
    mSpinEnergyLoc_ = glGetUniformLocation(meshProgram_, "uSpinEnergy");
    mDepthFactorLoc_ = glGetUniformLocation(meshProgram_, "uDepthFactor");
    mPartIdLoc_ = glGetUniformLocation(meshProgram_, "uPartId");

    buildDialMesh();
    buildPegMesh();
    buildHubMesh();
    buildPointerMesh();

    initialized_ = true;
    return true;
}

void GlDecisionWheelRenderer::uploadDialTexture(const DecisionWheel3DScene& scene) {
    if (scene.dialTexRevision == 0 || scene.dialTexRevision == uploadedTexRevision_) return;
    if (scene.dialTexWidth == 0 || scene.dialTexHeight == 0) return;
    const std::size_t expected = static_cast<std::size_t>(scene.dialTexWidth) * scene.dialTexHeight * 4U;
    if (scene.dialTexRgba.size() < expected) return;

    if (!dialTexture_) {
        glGenTextures(1, &dialTexture_);
    }
    glBindTexture(GL_TEXTURE_2D, dialTexture_);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    glTexImage2D(
        GL_TEXTURE_2D,
        0,
        GL_RGBA8,
        static_cast<GLsizei>(scene.dialTexWidth),
        static_cast<GLsizei>(scene.dialTexHeight),
        0,
        GL_RGBA,
        GL_UNSIGNED_BYTE,
        scene.dialTexRgba.data()
    );
    glGenerateMipmap(GL_TEXTURE_2D);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);

    GLfloat maxAniso = 1.0F;
    glGetFloatv(kGlMaxTextureMaxAnisotropyExt, &maxAniso);
    if (maxAniso > 1.0F) {
        glTexParameterf(GL_TEXTURE_2D, kGlTextureMaxAnisotropyExt, std::min(maxAniso, 8.0F));
    }
    glBindTexture(GL_TEXTURE_2D, 0);

    uploadedTexRevision_ = scene.dialTexRevision;
    hasDialTexture_ = true;
}

void GlDecisionWheelRenderer::draw(
    const DecisionWheel3DScene& scene,
    GLuint sceneFramebuffer,
    int width,
    int height
) {
    if (width <= 0 || height <= 0) return;
    if (!ensureResources()) return;
    uploadDialTexture(scene);

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);

    // ─── Pass 1: Clean transparent ripples & settle sparks (ZERO shadow halo) ───
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    glEnable(GL_BLEND);
    glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    glUseProgram(backdropProgram_);
    glUniform2f(bdResolutionLoc_, static_cast<float>(width), static_cast<float>(height));
    glUniform2f(bdCenterLoc_, scene.heroCenterX, scene.heroCenterY);
    glUniform1f(bdScaleLoc_, scene.heroScale);
    glUniform1f(bdSettleLoc_, scene.settleGlow);
    glUniform3f(bdPrimaryLoc_, scene.primaryColor[0], scene.primaryColor[1], scene.primaryColor[2]);
    glUniform3f(bdTertiaryLoc_, scene.tertiaryColor[0], scene.tertiaryColor[1], scene.tertiaryColor[2]);

    std::array<float, DecisionWheel3DScene::kMaxRipples * 4> rippleData{};
    for (std::size_t i = 0; i < DecisionWheel3DScene::kMaxRipples; ++i) {
        rippleData[i * 4 + 0] = scene.ripples[i][0];
        rippleData[i * 4 + 1] = scene.ripples[i][1];
        rippleData[i * 4 + 2] = scene.ripples[i][2];
        rippleData[i * 4 + 3] = scene.ripples[i][3];
    }
    glUniform4fv(bdRipplesLoc_, static_cast<GLsizei>(DecisionWheel3DScene::kMaxRipples), rippleData.data());

    const std::uint32_t pCount = std::min<std::uint32_t>(scene.particleCount, DecisionWheel3DScene::kMaxParticles);
    glUniform1i(bdParticleCountLoc_, static_cast<GLint>(pCount));
    if (pCount > 0) {
        std::array<float, DecisionWheel3DScene::kMaxParticles * 4> pa{};
        std::array<float, DecisionWheel3DScene::kMaxParticles * 4> pb{};
        for (std::uint32_t i = 0; i < pCount; ++i) {
            const auto& p = scene.particles[i];
            pa[i * 4 + 0] = p.x;
            pa[i * 4 + 1] = p.y;
            pa[i * 4 + 2] = p.size;
            pa[i * 4 + 3] = p.alpha;
            pb[i * 4 + 0] = p.rotation;
            pb[i * 4 + 1] = p.tintMix;
        }
        glUniform4fv(bdParticlesALoc_, static_cast<GLsizei>(DecisionWheel3DScene::kMaxParticles), pa.data());
        glUniform4fv(bdParticlesBLoc_, static_cast<GLsizei>(DecisionWheel3DScene::kMaxParticles), pb.data());
    }

    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    // ─── Pass 2: Borderless, Shadowless 2D / 2.5D / 3D Wheel Assembly ──────────
    glEnable(GL_DEPTH_TEST);
    glDepthMask(GL_TRUE);
    glClear(GL_DEPTH_BUFFER_BIT);
    glDisable(GL_BLEND);
    glDisable(GL_CULL_FACE);

    const float aspect = static_cast<float>(width) / static_cast<float>(height);
    const float fovYRad = 32.0F * kPi / 180.0F;
    const float tanHalfFov = std::tan(fovYRad * 0.5F);
    const float minAxis = std::min(1.0F, aspect);
    // Tighter side padding (~12dp) for a larger, proportionally scaled wheel
    const float fitFraction = std::clamp(0.955F * scene.heroScale, 0.50F, 0.985F);
    const float camDist = (1.015F / fitFraction) / (tanHalfFov * minAxis);

    const float pitch = std::clamp(scene.pitchRad, 0.0F, 1.08F);
    const float yaw = std::clamp(scene.yawRad, -0.95F, 0.95F);
    const float sinP = std::sin(pitch);
    const float cosP = std::cos(pitch);
    const float sinY = std::sin(yaw);
    const float cosY = std::cos(yaw);
    const Vec3 camPos{
        sinY * camDist * sinP,
        cosP * camDist,
        cosY * camDist * sinP,
    };
    // Exact spherical tangent up-vector: singularity-free from 0° (2D) to 62° (3D) at any yaw
    const Vec3 camUp{-sinY * cosP, sinP, -cosY * cosP};
    Mat4 view = Mat4::lookAt(camPos, {0.0F, 0.0F, 0.0F}, camUp);
    Mat4 proj = Mat4::perspective(fovYRad, aspect, 0.25F, camDist + 12.0F);
    proj.m[8] = -(scene.heroCenterX * 2.0F - 1.0F);
    proj.m[9] = -(scene.heroCenterY * 2.0F - 1.0F);
    const Mat4 viewProj = proj * view;

    glUseProgram(meshProgram_);
    glUniformMatrix4fv(mViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
    glUniform3f(mCameraPosLoc_, camPos.x, camPos.y, camPos.z);
    glUniform3f(mPrimaryLoc_, scene.primaryColor[0], scene.primaryColor[1], scene.primaryColor[2]);
    glUniform3f(mSurfaceLoc_, scene.surfaceColor[0], scene.surfaceColor[1], scene.surfaceColor[2]);
    glUniform3f(mOnSurfaceLoc_, scene.onSurfaceColor[0], scene.onSurfaceColor[1], scene.onSurfaceColor[2]);
    glUniform2f(mTiltLoc_, scene.tiltX, scene.tiltY);
    glUniform1f(mIsDarkLoc_, scene.isDarkTheme);
    glUniform1f(mHasTexLoc_, hasDialTexture_ ? 1.0F : 0.0F);
    glUniform3f(mWinnerRangeLoc_, scene.winnerStartRad, scene.winnerSweepRad, scene.hasWinnerHighlight);
    glUniform1f(mSettleGlowLoc_, scene.settleGlow);
    glUniform1f(mSpinEnergyLoc_, scene.spinEnergy);
    glUniform1f(mDepthFactorLoc_, std::clamp(scene.depthFactor, 0.0F, 1.0F));

    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, hasDialTexture_ ? dialTexture_ : 0);
    glUniform1i(mDialTexLoc_, 0);

    const auto drawPart = [&](const MeshBuffer& mesh, const Mat4& model, int partId) {
        if (!mesh.vao || mesh.indexCount <= 0) return;
        glUniformMatrix4fv(mModelLoc_, 1, GL_FALSE, model.m.data());
        glUniform1i(mPartIdLoc_, partId);
        glBindVertexArray(mesh.vao);
        glDrawElements(GL_TRIANGLES, mesh.indexCount, GL_UNSIGNED_INT, nullptr);
    };

    // 1. Borderless rotating dial + seamless sector-colored 3D slab thickness
    const Mat4 dialModel = makeRotY(-scene.wheelAngleRad);
    drawPart(dialMesh_, dialModel, 1);

    // 2. Dynamic weighted rim pegs rotating in lockstep with dial
    const std::uint32_t pegs = std::min<std::uint32_t>(scene.pegCount, DecisionWheel3DScene::kMaxPegs);
    constexpr float kPegOrbit = 0.948F;
    for (std::uint32_t i = 0; i < pegs; ++i) {
        const float worldPegAngle = scene.pegAnglesRad[i] + scene.wheelAngleRad;
        const float px = kPegOrbit * std::sin(worldPegAngle);
        const float pz = -kPegOrbit * std::cos(worldPegAngle);
        drawPart(pegMesh_, makeTranslate(px, 0.0F, pz), 2);
    }

    // 3. Minimal borderless center hub cap
    const float hubDrop = -0.020F * std::clamp(scene.hubPressDepth, 0.0F, 1.0F);
    drawPart(hubMesh_, makeTranslate(0.0F, hubDrop, 0.0F), 3);

    // 4. Articulated 12 o'clock escapement pointer pivoting right at top rim
    const Mat4 pointerModel = makeTranslate(0.0F, 0.008F, -0.99F) * makeRotY(scene.pointerDeflectRad);
    drawPart(pointerMesh_, pointerModel, 4);

    glBindVertexArray(0);
    glBindTexture(GL_TEXTURE_2D, 0);
    glDisable(GL_DEPTH_TEST);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

}  // namespace onebox::android
