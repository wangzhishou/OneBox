#include "GlMysteryBoxRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>

namespace onebox::android {
namespace {

constexpr const char* kFullscreenVert = R"(#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0) : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

constexpr const char* kBackdropFrag = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform vec2 uResolution;
uniform vec2 uHeroCenter;
uniform float uHeroRadius;
uniform float uCharge;
uniform float uPulse;
uniform float uReward;
uniform float uIsDark;
uniform vec3 uPrimary;
uniform vec3 uTertiary;
uniform vec4 uRipples[4];
out vec4 fragColor;

void main() {
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    vec2 delta = (vUv - uHeroCenter) * vec2(aspect, 1.0);
    float dist = length(delta);

    vec3 haloTint = mix(uPrimary, uTertiary, 0.35 + 0.55 * uReward);
    float rad = max(uHeroRadius, 0.18);
    float halo = exp(-(dist * dist) / (rad * rad * (1.35 + uCharge * 0.45))) * (0.20 + 0.16 * uPulse + 0.18 * uCharge + 0.15 * uReward);

    // Subtle charge convergence ring
    float ringR = mix(rad * 1.45, rad * 0.82, uCharge);
    float ring = exp(-pow((dist - ringR) / 0.016, 2.0)) * uCharge * 0.42;

    // Touch / open ripples
    float rippleAcc = 0.0;
    for (int i = 0; i < 4; ++i) {
        vec4 rp = uRipples[i];
        if (rp.z >= 0.0 && rp.z < 1.6) {
            vec2 rd = (vUv - rp.xy) * vec2(aspect, 1.0);
            float rDist = length(rd);
            float waveR = rp.z * 0.42;
            float fade = (1.0 - rp.z / 1.6);
            fade = fade * fade;
            rippleAcc += exp(-pow((rDist - waveR) / 0.022, 2.0)) * fade * rp.w * 0.28;
        }
    }

    float darkBoost = mix(0.72, 1.08, uIsDark);
    float alpha = clamp((halo + ring + rippleAcc) * darkBoost, 0.0, 0.56);
    vec3 col = clamp(mix(haloTint, vec3(1.0), 0.22 * (ring + rippleAcc)), 0.0, 1.0);
    fragColor = vec4(col * alpha, alpha);
}
)";

// Pure-code 3D SDF sculpted hinged mystery casket + floating inner prism crystal
constexpr const char* kBoxSdfFrag = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform vec2 uResolution;
uniform float uTime;
uniform float uYaw;
uniform float uPitch;
uniform float uLidOpen;
uniform float uCharge;
uniform float uSquash;
uniform float uPulse;
uniform float uReward;
uniform vec2 uHeroCenter;
uniform float uIsDark;
uniform vec3 uPrimary;
uniform vec3 uSecondary;
uniform vec3 uTertiary;
uniform vec3 uSurface;
out vec4 fragColor;

mat2 rot2(float a) {
    float c = cos(a);
    float s = sin(a);
    return mat2(c, -s, s, c);
}

float sdRoundBox(vec3 p, vec3 b, float r) {
    vec3 q = abs(p) - b;
    return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0) - r;
}

float sdOctahedron(vec3 p, float s) {
    p = abs(p);
    return (p.x + p.y + p.z - s) * 0.57735027;
}

// Returns vec2(signedDistance, materialId)
// mat 1: main ceramic/mineral casket body
// mat 2: brushed metallic seam / clasp accent
// mat 3: luminous inner crystal prism
vec2 mapScene(vec3 p) {
    // Tactile squash/stretch & charge vibration
    float vib = sin(uTime * 42.0) * 0.012 * uCharge;
    p.x += vib;
    float sy = 1.0 + uSquash;
    float sxz = 1.0 - uSquash * 0.5;
    p = vec3(p.x / sxz, p.y / sy, p.z / sxz);

    // Gentle hover breathing
    p.y -= sin(uTime * 1.9) * 0.025 + uCharge * 0.035;

    // 1. Lower casket body with hollowed interior cavity
    vec3 bodyP = p - vec3(0.0, -0.10, 0.0);
    float outerBody = sdRoundBox(bodyP, vec3(0.36, 0.22, 0.36), 0.065);
    float innerCavity = sdRoundBox(bodyP - vec3(0.0, 0.14, 0.0), vec3(0.28, 0.18, 0.28), 0.035);
    float body = max(outerBody, -innerCavity);

    // Subtle vertical ribbon band around the casket body
    float bandX = sdRoundBox(bodyP, vec3(0.055, 0.226, 0.372), 0.015);
    float bandZ = sdRoundBox(bodyP, vec3(0.372, 0.226, 0.055), 0.015);
    float bodyAccent = max(min(bandX, bandZ), -innerCavity);

    // 2. Hinged upper lid rotating around back edge (0, 0.18, -0.38)
    vec3 hinge = vec3(0.0, 0.18, -0.38);
    vec3 lidP = p - hinge;
    float openAngle = uLidOpen * 1.72;
    lidP.yz = rot2(openAngle) * lidP.yz;
    lidP += hinge;
    vec3 lidLocal = lidP - vec3(0.0, 0.24, 0.0);
    float lid = sdRoundBox(lidLocal, vec3(0.38, 0.075, 0.38), 0.052);
    float lidBandX = sdRoundBox(lidLocal, vec3(0.058, 0.082, 0.390), 0.014);
    float lidBandZ = sdRoundBox(lidLocal, vec3(0.390, 0.082, 0.058), 0.014);
    float lidAccent = min(lidBandX, lidBandZ);

    // Front diamond clasp emblem on seam
    vec3 claspP = lidP - vec3(0.0, 0.175, 0.425);
    claspP.xy = rot2(0.785398) * claspP.xy;
    float clasp = sdRoundBox(claspP, vec3(0.065, 0.065, 0.025), 0.012);

    vec2 res = vec2(min(body, lid), 1.0);
    float accentD = min(min(bodyAccent, lidAccent), clasp);
    if (accentD < res.x) {
        res = vec2(accentD, 2.0);
    }

    // 3. Floating inner crystal prism rising as lid opens
    float crystalVis = smoothstep(0.08, 0.95, uLidOpen);
    if (crystalVis > 0.01) {
        vec3 crP = p - vec3(0.0, mix(0.02, 0.36, crystalVis) + sin(uTime * 2.8) * 0.025, 0.02);
        crP.xz = rot2(uTime * 1.35) * crP.xz;
        crP.xy = rot2(0.32 * sin(uTime * 1.1)) * crP.xy;
        float crystal = sdOctahedron(crP, 0.17 * crystalVis);
        if (crystal < res.x) {
            res = vec2(crystal, 3.0);
        }
    }

    return res;
}

vec3 calcNormal(vec3 p) {
    const vec2 e = vec2(0.0025, -0.0025);
    return normalize(
        e.xyy * mapScene(p + e.xyy).x +
        e.yyx * mapScene(p + e.yyx).x +
        e.yxy * mapScene(p + e.yxy).x +
        e.xxx * mapScene(p + e.xxx).x
    );
}

void main() {
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    // Normalize by shorter viewport axis so the 3D casket never clips on narrow portrait phones
    float minDim = min(uResolution.x, uResolution.y);
    vec2 uv = (vUv - uHeroCenter) * (uResolution / max(minDim, 1.0));

    // Framed to ~52-58% of viewport short edge with headroom for open lid & floating crystal
    float scaleFactor = aspect > 1.15 ? 1.82 : 1.68;
    vec2 p2 = uv * scaleFactor;

    vec3 ro = vec3(0.0, 0.34, 2.75);
    vec3 rd = normalize(vec3(p2, -2.15));

    // Apply user drag / turntable orbit rotation to ray
    mat2 rPitch = rot2(uPitch);
    mat2 rYaw = rot2(uYaw);
    ro.yz = rPitch * ro.yz;
    rd.yz = rPitch * rd.yz;
    ro.xz = rYaw * ro.xz;
    rd.xz = rYaw * rd.xz;

    // Raymarch 3D SDF casket
    float t = 0.0;
    float matId = -1.0;
    float minGlowDist = 10.0;
    for (int i = 0; i < 64; ++i) {
        vec3 pos = ro + rd * t;
        vec2 h = mapScene(pos);
        // Track proximity to casket interior for soft volumetric glow beam
        float beamDist = length(pos.xz) + max(0.0, -pos.y + 0.02) * 1.8;
        minGlowDist = min(minGlowDist, beamDist);
        if (h.x < 0.0018) {
            matId = h.y;
            break;
        }
        t += h.x * 0.85;
        if (t > 5.2) break;
    }

    // Soft grounded shadow plane at y = -0.52
    vec4 outColor = vec4(0.0);
    if (rd.y < -0.01) {
        float tp = (-0.52 - ro.y) / rd.y;
        if (tp > 0.0 && tp < 6.0) {
            vec3 sp = ro + rd * tp;
            float sd = length(sp.xz * vec2(1.0, 1.0));
            float sh = exp(-(sd * sd) / 0.30) * (uIsDark > 0.5 ? 0.34 : 0.18);
            vec3 shCol = uIsDark > 0.5 ? mix(uSurface * 0.18, vec3(0.01, 0.02, 0.04), 0.78) : mix(uPrimary * 0.26, vec3(0.08, 0.10, 0.16), 0.65);
            outColor = vec4(shCol * sh, sh);
        }
    }

    if (matId > 0.5) {
        vec3 pos = ro + rd * t;
        vec3 N = calcNormal(pos);
        vec3 V = -rd;

        vec3 keyDir = normalize(vec3(-0.45, 0.88, 0.55));
        vec3 fillDir = normalize(vec3(0.70, 0.35, 0.45));
        vec3 rimDir = normalize(vec3(0.15, 0.45, -0.88));

        float keyDiff = max(dot(N, keyDir), 0.0);
        float fillDiff = max(dot(N, fillDir), 0.0);
        float rimDiff = max(dot(N, rimDir), 0.0);
        float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);

        // Theme-harmonized satin mineral ceramic & brushed accent palette
        vec3 bodyBase = uIsDark > 0.5
            ? mix(uSurface * 1.25 + vec3(0.06), mix(uSecondary, uPrimary, 0.35), 0.36)
            : mix(uSurface * 0.94, uSecondary, 0.44);
        vec3 accentBase = mix(uPrimary, uTertiary, 0.38 + 0.56 * uReward);
        vec3 crystalBase = mix(uPrimary * 1.22 + vec3(0.18), uTertiary * 1.28 + vec3(0.22), 0.40 + 0.55 * uReward);

        vec3 albedo = bodyBase;
        float specPow = 46.0;
        float specInt = 0.32;
        vec3 emissive = vec3(0.0);

        if (matId > 1.5 && matId < 2.5) {
            albedo = accentBase;
            specPow = 76.0;
            specInt = 0.62;
            emissive = accentBase * (0.12 + 0.35 * uCharge + 0.25 * uPulse + 0.22 * uReward);
        } else if (matId >= 2.5) {
            albedo = crystalBase;
            specPow = 96.0;
            specInt = 0.88;
            emissive = crystalBase * (0.48 + 0.35 * uReward + 0.25 * uPulse);
        } else {
            // Subtle warm inner glow on casket interior when lid opens
            float insideGlow = smoothstep(0.32, 0.08, length(pos.xz)) * smoothstep(-0.22, 0.10, pos.y) * uLidOpen;
            emissive = mix(uPrimary, uTertiary, 0.45 + 0.50 * uReward) * insideGlow * 0.38;
        }

        vec3 halfKey = normalize(keyDir + V);
        float spec = pow(max(dot(N, halfKey), 0.0), specPow) * specInt;

        float hemi = N.y * 0.5 + 0.5;
        vec3 amb = mix(
            uIsDark > 0.5 ? vec3(0.14, 0.16, 0.22) : vec3(0.42, 0.44, 0.50),
            uIsDark > 0.5 ? vec3(0.34, 0.38, 0.46) : vec3(0.64, 0.67, 0.72),
            hemi
        );

        vec3 lit = albedo * (amb * 0.58 + vec3(1.0, 0.985, 0.96) * keyDiff * 0.46 + vec3(0.86, 0.92, 1.0) * fillDiff * 0.20)
            + vec3(1.0, 0.99, 0.97) * spec
            + mix(uPrimary, uTertiary, 0.45 + 0.45 * uReward) * (fresnel * (0.30 + 0.25 * uCharge) + rimDiff * 0.12)
            + emissive;

        vec3 rgb = clamp(lit, 0.0, 1.0);
        outColor = vec4(rgb, 1.0);
    }

    // Soft upward volumetric light bloom when lid opens
    float beamStrength = smoothstep(0.05, 0.85, uLidOpen);
    if (beamStrength > 0.01) {
        float beam = exp(-minGlowDist * minGlowDist * 5.2) * beamStrength * (0.28 + 0.24 * uReward + 0.18 * uPulse);
        vec3 beamCol = clamp(mix(uPrimary, uTertiary, 0.45 + 0.50 * uReward) + vec3(0.18), 0.0, 1.0);
        float ba = clamp(beam, 0.0, 0.65);
        outColor.rgb = clamp(outColor.rgb + beamCol * ba, 0.0, 1.0);
        outColor.a = clamp(outColor.a + ba * (1.0 - outColor.a), 0.0, 1.0);
        outColor.rgb = min(outColor.rgb, vec3(outColor.a));
    }

    fragColor = outColor;
}
)";

constexpr const char* kParticleVert = R"(#version 300 es
precision highp float;
uniform vec2 uResolution;
uniform vec4 uDataA[56];
uniform vec4 uDataB[56];
out vec2 vLocal;
out float vAlpha;
out float vKind;
out float vTintMix;

void main() {
    int idx = gl_InstanceID;
    vec4 a = uDataA[idx]; // x, y, depth, size
    vec4 b = uDataB[idx]; // rot, alpha, kind, tintMix

    vec2 corner;
    if (gl_VertexID == 0) corner = vec2(-1.0, -1.0);
    else if (gl_VertexID == 1) corner = vec2( 1.0, -1.0);
    else if (gl_VertexID == 2) corner = vec2(-1.0,  1.0);
    else if (gl_VertexID == 3) corner = vec2(-1.0,  1.0);
    else if (gl_VertexID == 4) corner = vec2( 1.0, -1.0);
    else corner = vec2( 1.0,  1.0);

    float c = cos(b.x);
    float s = sin(b.x);
    vec2 rotated = vec2(corner.x * c - corner.y * s, corner.x * s + corner.y * c);

    float aspect = uResolution.x / max(uResolution.y, 1.0);
    vec2 sizeClip = vec2(a.w / max(aspect, 0.5), a.w) * 2.0;
    vec2 centerClip = a.xy * 2.0 - 1.0;

    gl_Position = vec4(centerClip + rotated * sizeClip, 0.0, 1.0);
    vLocal = corner;
    vAlpha = b.y;
    vKind = b.z;
    vTintMix = b.w;
}
)";

constexpr const char* kParticleFrag = R"(#version 300 es
precision highp float;
in vec2 vLocal;
in float vAlpha;
in float vKind;
in float vTintMix;
uniform float uIsDark;
uniform vec3 uPrimary;
uniform vec3 uTertiary;
uniform float uReward;
out vec4 fragColor;

void main() {
    vec2 p = vLocal;
    float mask = 0.0;
    if (vKind > 1.5) {
        // Crisp 4-point star sparkle
        float ax = abs(p.x);
        float ay = abs(p.y);
        float star = max(exp(-ax * 7.5) * exp(-ay * 2.2), exp(-ay * 7.5) * exp(-ax * 2.2));
        float core = exp(-dot(p, p) * 6.5);
        mask = clamp(star * 0.85 + core * 0.65, 0.0, 1.0);
    } else if (vKind > 0.5) {
        // Faceted diamond shard
        float d = abs(p.x) + abs(p.y);
        mask = 1.0 - smoothstep(0.45, 0.82, d);
    } else {
        // Soft bokeh mote
        float r = length(p);
        mask = (1.0 - smoothstep(0.15, 0.95, r));
        mask *= mask;
    }

    float alpha = clamp(mask * vAlpha * mix(0.75, 1.05, uIsDark), 0.0, 0.92);
    if (alpha < 0.004) discard;
    vec3 col = mix(uPrimary, uTertiary, clamp(vTintMix * 0.65 + uReward * 0.55, 0.0, 1.0));
    col = clamp(mix(col, vec3(1.0), 0.30), 0.0, 1.0);
    fragColor = vec4(col * alpha, alpha);
}
)";

GLuint compileShader(GLenum type, const char* src) {
    const GLuint s = glCreateShader(type);
    glShaderSource(s, 1, &src, nullptr);
    glCompileShader(s);
    GLint ok = GL_FALSE;
    glGetShaderiv(s, GL_COMPILE_STATUS, &ok);
    if (ok == GL_TRUE) return s;
    std::array<char, 1024> log{};
    glGetShaderInfoLog(s, log.size(), nullptr, log.data());
    __android_log_write(ANDROID_LOG_ERROR, "OneBoxMysteryBox", log.data());
    glDeleteShader(s);
    return 0;
}

GLuint linkProgram(const char* vertSrc, const char* fragSrc) {
    const GLuint v = compileShader(GL_VERTEX_SHADER, vertSrc);
    const GLuint f = compileShader(GL_FRAGMENT_SHADER, fragSrc);
    if (v == 0 || f == 0) {
        if (v != 0) glDeleteShader(v);
        if (f != 0) glDeleteShader(f);
        return 0;
    }
    const GLuint p = glCreateProgram();
    glAttachShader(p, v);
    glAttachShader(p, f);
    glLinkProgram(p);
    glDeleteShader(v);
    glDeleteShader(f);
    GLint ok = GL_FALSE;
    glGetProgramiv(p, GL_LINK_STATUS, &ok);
    if (ok == GL_TRUE) return p;
    std::array<char, 1024> log{};
    glGetProgramInfoLog(p, log.size(), nullptr, log.data());
    __android_log_write(ANDROID_LOG_ERROR, "OneBoxMysteryBox", log.data());
    glDeleteProgram(p);
    return 0;
}

}  // namespace

GlMysteryBoxRenderer::~GlMysteryBoxRenderer() {
    destroy();
}

bool GlMysteryBoxRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    backdropProgram_ = linkProgram(kFullscreenVert, kBackdropFrag);
    boxProgram_ = linkProgram(kFullscreenVert, kBoxSdfFrag);
    particleProgram_ = linkProgram(kParticleVert, kParticleFrag);
    if (backdropProgram_ == 0 || boxProgram_ == 0 || particleProgram_ == 0) {
        destroy();
        initialized_ = true;
        ready_ = false;
        return false;
    }

    glGenVertexArrays(1, &emptyVao_);

    bdResolutionLoc_ = glGetUniformLocation(backdropProgram_, "uResolution");
    bdHeroCenterLoc_ = glGetUniformLocation(backdropProgram_, "uHeroCenter");
    bdHeroRadiusLoc_ = glGetUniformLocation(backdropProgram_, "uHeroRadius");
    bdChargeLoc_ = glGetUniformLocation(backdropProgram_, "uCharge");
    bdPulseLoc_ = glGetUniformLocation(backdropProgram_, "uPulse");
    bdRewardLoc_ = glGetUniformLocation(backdropProgram_, "uReward");
    bdIsDarkLoc_ = glGetUniformLocation(backdropProgram_, "uIsDark");
    bdPrimaryLoc_ = glGetUniformLocation(backdropProgram_, "uPrimary");
    bdTertiaryLoc_ = glGetUniformLocation(backdropProgram_, "uTertiary");
    bdRipplesLoc_ = glGetUniformLocation(backdropProgram_, "uRipples");

    bxResolutionLoc_ = glGetUniformLocation(boxProgram_, "uResolution");
    bxTimeLoc_ = glGetUniformLocation(boxProgram_, "uTime");
    bxYawLoc_ = glGetUniformLocation(boxProgram_, "uYaw");
    bxPitchLoc_ = glGetUniformLocation(boxProgram_, "uPitch");
    bxLidOpenLoc_ = glGetUniformLocation(boxProgram_, "uLidOpen");
    bxChargeLoc_ = glGetUniformLocation(boxProgram_, "uCharge");
    bxSquashLoc_ = glGetUniformLocation(boxProgram_, "uSquash");
    bxPulseLoc_ = glGetUniformLocation(boxProgram_, "uPulse");
    bxRewardLoc_ = glGetUniformLocation(boxProgram_, "uReward");
    bxHeroCenterLoc_ = glGetUniformLocation(boxProgram_, "uHeroCenter");
    bxIsDarkLoc_ = glGetUniformLocation(boxProgram_, "uIsDark");
    bxPrimaryLoc_ = glGetUniformLocation(boxProgram_, "uPrimary");
    bxSecondaryLoc_ = glGetUniformLocation(boxProgram_, "uSecondary");
    bxTertiaryLoc_ = glGetUniformLocation(boxProgram_, "uTertiary");
    bxSurfaceLoc_ = glGetUniformLocation(boxProgram_, "uSurface");

    ptResolutionLoc_ = glGetUniformLocation(particleProgram_, "uResolution");
    ptIsDarkLoc_ = glGetUniformLocation(particleProgram_, "uIsDark");
    ptPrimaryLoc_ = glGetUniformLocation(particleProgram_, "uPrimary");
    ptTertiaryLoc_ = glGetUniformLocation(particleProgram_, "uTertiary");
    ptRewardLoc_ = glGetUniformLocation(particleProgram_, "uReward");
    ptDataALoc_ = glGetUniformLocation(particleProgram_, "uDataA");
    ptDataBLoc_ = glGetUniformLocation(particleProgram_, "uDataB");

    ready_ = true;
    return true;
}

void GlMysteryBoxRenderer::ensureInternalTarget(int targetW, int targetH) {
    if (stageFbo_ != 0 && stageWidth_ == targetW && stageHeight_ == targetH) return;
    if (stageFbo_ != 0) glDeleteFramebuffers(1, &stageFbo_);
    if (stageTex_ != 0) glDeleteTextures(1, &stageTex_);
    stageWidth_ = targetW;
    stageHeight_ = targetH;

    glGenTextures(1, &stageTex_);
    glBindTexture(GL_TEXTURE_2D, stageTex_);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, stageWidth_, stageHeight_, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);

    glGenFramebuffers(1, &stageFbo_);
    glBindFramebuffer(GL_FRAMEBUFFER, stageFbo_);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, stageTex_, 0);
}

void GlMysteryBoxRenderer::draw(
    const MysteryBox3DScene& scene,
    GLuint sceneFramebuffer,
    int width,
    int height
) {
    if (width <= 0 || height <= 0 || !ensureInitialized()) return;

    // 1.2M pixel internal clamp for buttery 60/120fps on high-DPI phones and Pads
    constexpr float kMaxPixels = 1200000.0F;
    const float pixels = static_cast<float>(width) * static_cast<float>(height);
    const float scale = (pixels > kMaxPixels) ? std::sqrt(kMaxPixels / pixels) : 1.0F;
    const int renderW = std::max(1, static_cast<int>(std::round(width * scale)));
    const int renderH = std::max(1, static_cast<int>(std::round(height * scale)));
    const bool useOffscreen = (renderW < width || renderH < height);

    GLuint targetFbo = sceneFramebuffer;
    if (useOffscreen) {
        ensureInternalTarget(renderW, renderH);
        targetFbo = stageFbo_;
    }

    glBindFramebuffer(GL_FRAMEBUFFER, targetFbo);
    glViewport(0, 0, renderW, renderH);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    if (useOffscreen) {
        glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        glClear(GL_COLOR_BUFFER_BIT);
    }

    glEnable(GL_BLEND);
    glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    glBindVertexArray(emptyVao_);

    // Pass 1: Soft halo, charge ring & ripples
    glUseProgram(backdropProgram_);
    glUniform2f(bdResolutionLoc_, static_cast<float>(renderW), static_cast<float>(renderH));
    glUniform2f(bdHeroCenterLoc_, scene.heroCenterX, scene.heroCenterY);
    glUniform1f(bdHeroRadiusLoc_, scene.heroRadius);
    glUniform1f(bdChargeLoc_, scene.chargeLevel);
    glUniform1f(bdPulseLoc_, scene.pulseGlow);
    glUniform1f(bdRewardLoc_, scene.rewardGlow);
    glUniform1f(bdIsDarkLoc_, scene.isDarkTheme);
    glUniform3f(bdPrimaryLoc_, scene.primaryColor[0], scene.primaryColor[1], scene.primaryColor[2]);
    glUniform3f(bdTertiaryLoc_, scene.tertiaryColor[0], scene.tertiaryColor[1], scene.tertiaryColor[2]);
    std::array<float, 16> rippleData{};
    for (std::size_t i = 0; i < MysteryBox3DScene::kMaxRipples; ++i) {
        rippleData[i * 4 + 0] = scene.ripples[i][0];
        rippleData[i * 4 + 1] = scene.ripples[i][1];
        rippleData[i * 4 + 2] = scene.ripples[i][2];
        rippleData[i * 4 + 3] = scene.ripples[i][3];
    }
    glUniform4fv(bdRipplesLoc_, 4, rippleData.data());
    glDrawArrays(GL_TRIANGLES, 0, 3);

    // Pass 2: 3D SDF Sculpted Mystery Box
    glUseProgram(boxProgram_);
    glUniform2f(bxResolutionLoc_, static_cast<float>(renderW), static_cast<float>(renderH));
    glUniform1f(bxTimeLoc_, scene.time);
    glUniform1f(bxYawLoc_, scene.yawRad);
    glUniform1f(bxPitchLoc_, scene.pitchRad);
    glUniform1f(bxLidOpenLoc_, scene.lidOpen);
    glUniform1f(bxChargeLoc_, scene.chargeLevel);
    glUniform1f(bxSquashLoc_, scene.squash);
    glUniform1f(bxPulseLoc_, scene.pulseGlow);
    glUniform1f(bxRewardLoc_, scene.rewardGlow);
    glUniform2f(bxHeroCenterLoc_, scene.heroCenterX, scene.heroCenterY);
    glUniform1f(bxIsDarkLoc_, scene.isDarkTheme);
    glUniform3f(bxPrimaryLoc_, scene.primaryColor[0], scene.primaryColor[1], scene.primaryColor[2]);
    glUniform3f(bxSecondaryLoc_, scene.secondaryColor[0], scene.secondaryColor[1], scene.secondaryColor[2]);
    glUniform3f(bxTertiaryLoc_, scene.tertiaryColor[0], scene.tertiaryColor[1], scene.tertiaryColor[2]);
    glUniform3f(bxSurfaceLoc_, scene.surfaceColor[0], scene.surfaceColor[1], scene.surfaceColor[2]);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    // Pass 3: GPU Instanced Bokeh / Prism / Star Particles
    const std::uint32_t pCount = std::min<std::uint32_t>(scene.particleCount, MysteryBox3DScene::kMaxParticles);
    if (pCount > 0U) {
        std::array<float, MysteryBox3DScene::kMaxParticles * 4> dataA{};
        std::array<float, MysteryBox3DScene::kMaxParticles * 4> dataB{};
        for (std::uint32_t i = 0; i < pCount; ++i) {
            const auto& p = scene.particles[i];
            dataA[i * 4 + 0] = p.x;
            dataA[i * 4 + 1] = p.y;
            dataA[i * 4 + 2] = p.depth;
            dataA[i * 4 + 3] = p.size;
            dataB[i * 4 + 0] = p.rotation;
            dataB[i * 4 + 1] = p.alpha;
            dataB[i * 4 + 2] = p.kind;
            dataB[i * 4 + 3] = p.tintMix;
        }
        glUseProgram(particleProgram_);
        glUniform2f(ptResolutionLoc_, static_cast<float>(renderW), static_cast<float>(renderH));
        glUniform1f(ptIsDarkLoc_, scene.isDarkTheme);
        glUniform3f(ptPrimaryLoc_, scene.primaryColor[0], scene.primaryColor[1], scene.primaryColor[2]);
        glUniform3f(ptTertiaryLoc_, scene.tertiaryColor[0], scene.tertiaryColor[1], scene.tertiaryColor[2]);
        glUniform1f(ptRewardLoc_, scene.rewardGlow);
        glUniform4fv(ptDataALoc_, static_cast<GLsizei>(MysteryBox3DScene::kMaxParticles), dataA.data());
        glUniform4fv(ptDataBLoc_, static_cast<GLsizei>(MysteryBox3DScene::kMaxParticles), dataB.data());
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, static_cast<GLsizei>(pCount));
    }

    if (useOffscreen) {
        glBindFramebuffer(GL_READ_FRAMEBUFFER, stageFbo_);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, sceneFramebuffer);
        glBlitFramebuffer(0, 0, renderW, renderH, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_LINEAR);
        glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
        glViewport(0, 0, width, height);
    }

    glBindVertexArray(0);
}

void GlMysteryBoxRenderer::destroy() {
    if (stageFbo_ != 0) glDeleteFramebuffers(1, &stageFbo_);
    if (stageTex_ != 0) glDeleteTextures(1, &stageTex_);
    if (backdropProgram_ != 0) glDeleteProgram(backdropProgram_);
    if (boxProgram_ != 0) glDeleteProgram(boxProgram_);
    if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    stageFbo_ = stageTex_ = 0;
    stageWidth_ = stageHeight_ = 0;
    backdropProgram_ = boxProgram_ = particleProgram_ = emptyVao_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
