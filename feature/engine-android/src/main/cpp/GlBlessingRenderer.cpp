#include "GlBlessingRenderer.hpp"
#include "BlessingArtifactShader.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxBlessingGL";
constexpr double kMaxRenderPixels = 1'200'000.0;
constexpr float kMinRenderScale = 0.50F;

constexpr std::array<const char*, GlBlessingRenderer::kArtifactCount> kArtifactShaderHeaders{{
    "#version 300 es\n#define ARTIFACT_ID 0\n",
    "#version 300 es\n#define ARTIFACT_ID 1\n",
    "#version 300 es\n#define ARTIFACT_ID 2\n",
    "#version 300 es\n#define ARTIFACT_ID 3\n",
    "#version 300 es\n#define ARTIFACT_ID 4\n",
    "#version 300 es\n#define ARTIFACT_ID 5\n",
    "#version 300 es\n#define ARTIFACT_ID 6\n",
    "#version 300 es\n#define ARTIFACT_ID 7\n",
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

GLuint linkProgramParts(const char* vertSrc, const char* const* fragParts, GLsizei fragCount) {
    const char* vertParts[1] = {vertSrc};
    GLuint vert = compileShaderParts(GL_VERTEX_SHADER, vertParts, 1);
    GLuint frag = compileShaderParts(GL_FRAGMENT_SHADER, fragParts, fragCount);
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

constexpr const char* kFullscreenVert = R"(#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0)
             : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

// ── Pass 1: Premultiplied-Alpha 2.5D Sanctuary Atmosphere, Halo Alcove, Volumetric Rays, Curl Smoke & Ripples ──
constexpr const char* kBlessingBackdropFrag = R"(#version 300 es
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform float uTime;
uniform int uArchetype;
uniform int uPrevArchetype;
uniform float uBlend;
uniform vec2 uHeroCenter;
uniform float uHeroRadius;
uniform float uCharge;
uniform float uPulse;
uniform float uRitual;
uniform float uIsDark;

uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uTertiary;
uniform vec4 uSurface;
uniform vec4 uAccent;
uniform vec4 uRipples[4];

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

vec3 clampLuma(vec3 c, float targetL) {
    vec3 base = max(c, vec3(0.0));
    float l = max(luma(base), 0.03);
    vec3 scaled = base * (targetL / l);
    float over = clamp(max(max(scaled.r, scaled.g), scaled.b) - 1.0, 0.0, 1.0);
    return mix(clamp(scaled, 0.0, 1.0), vec3(targetL), over * 0.55);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm3(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);
    for (int i = 0; i < 3; ++i) {
        v += a * vnoise(p);
        p = rot * p * 2.03 + vec2(11.3, 27.1);
        a *= 0.5;
    }
    return v / 0.875;
}

// Profile: (rayStrength, smokeStrength, starryStrength, haloTightness)
vec4 archProfile(int a) {
    if (a == 1) return vec4(1.00, 0.10, 0.12, 1.00); // SacredHalo
    if (a == 2) return vec4(0.32, 1.00, 0.06, 0.90); // IncenseFlow
    if (a == 3) return vec4(0.28, 0.00, 1.00, 0.95); // StarryVeil
    return vec4(0.45, 0.16, 0.08, 1.05);             // ZenWood
}

void main() {
    float aspect = uResolution.x / max(1.0, uResolution.y);
    vec2 uv = vUv;
    float blend = smoothstep(0.0, 1.0, uBlend);
    vec4 prof = mix(archProfile(uPrevArchetype), archProfile(uArchetype), blend);

    float rayStrength = prof.x;
    float smokeStrength = prof.y;
    float starryStrength = prof.z;
    float haloTight = prof.w;

    vec2 delta = vec2((uv.x - uHeroCenter.x) * aspect, uv.y - uHeroCenter.y);
    float dist = length(delta);
    float angle = atan(delta.y, delta.x);
    float breath = 0.5 + 0.5 * sin(uTime * 1.15);

    // Harmonized palette strictly anchored to active MaterialTheme + theme accent
    vec3 warmTone = mix(uAccent.rgb, uTertiary.rgb, 0.35);
    vec3 coolTone = mix(uPrimary.rgb, uSecondary.rgb, 0.45);
    vec3 haloCol = clampLuma(mix(warmTone, coolTone, starryStrength * 0.42), mix(0.66, 0.56, uIsDark));
    vec3 rayCol  = clampLuma(mix(warmTone, vec3(1.0, 0.92, 0.72), 0.38), mix(0.76, 0.74, uIsDark));
    vec3 rippleCol = clampLuma(mix(uAccent.rgb, uPrimary.rgb, 0.25), mix(0.56, 0.78, uIsDark));

    vec3 accColor = vec3(0.0);
    float accAlpha = 0.0;

    // 1. Soft Sanctuary Halo Alcove behind the artwork:
    // Gives white/cream artworks (Guanyin, Angel, Wishbone) clean figure-ground depth in Light mode
    // without ever drawing a hard circle or clipped square box.
    float haloR = uHeroRadius * (1.28 + 0.05 * breath + uPulse * 0.16 - uCharge * 0.18) * haloTight;
    float coreAlcove = exp(-(dist * dist) / max(0.004, haloR * haloR * 0.52));
    float outerAura = exp(-(dist * dist) / max(0.01, haloR * haloR * 2.15));
    float alcoveAlpha = coreAlcove * mix(0.24, 0.34, uIsDark) + outerAura * mix(0.11, 0.16, uIsDark);
    alcoveAlpha *= (1.0 + uPulse * 0.32 + uCharge * 0.38);

    // In light mode, add a delicate warm-parchment / celadon contrast cushion inside the alcove
    vec3 alcoveRgb = mix(
        mix(haloCol, clampLuma(mix(uPrimary.rgb, warmTone, 0.55), 0.58), 0.40),
        haloCol,
        uIsDark
    );
    accColor += alcoveRgb * alcoveAlpha;
    accAlpha += alcoveAlpha;

    // 2. Subtle silk / Xuan-paper procedural micro-grain (gentle vignette, fades at edges)
    float grain = (fbm3(uv * vec2(aspect * 5.2, 5.2) + vec2(0.0, -uTime * 0.03)) - 0.5);
    float grainAlpha = abs(grain) * mix(0.055, 0.045, uIsDark) * (0.45 + outerAura * 0.55);
    vec3 grainCol = grain > 0.0 ? rayCol : coolTone;
    accColor += grainCol * grainAlpha;
    accAlpha += grainAlpha * 0.45;

    // 3. Volumetric Silk God Rays (smooth multi-frequency angular shafts, zero harsh lines)
    if (rayStrength > 0.01) {
        float rot = uTime * 0.09;
        float shaft1 = pow(0.5 + 0.5 * cos(angle * 7.0 + rot), 3.0);
        float shaft2 = pow(0.5 + 0.5 * cos(angle * 11.0 - rot * 0.72 + 1.3), 4.0);
        float radialMask = smoothstep(haloR * 0.18, haloR * 0.75, dist)
                         * (1.0 - smoothstep(haloR * 0.85, haloR * 2.45, dist));
        float rays = (shaft1 * 0.62 + shaft2 * 0.38) * radialMask * rayStrength;
        float rayAlpha = rays * (mix(0.13, 0.22, uIsDark) + uPulse * 0.16 + uCharge * 0.20);
        accColor += rayCol * rayAlpha;
        accAlpha += rayAlpha;
    }

    // 4. 2.5D Curl-Noise Fragrant Incense Smoke Ribbons (IncenseFlow & subtle ZenWood)
    if (smokeStrength > 0.01) {
        vec2 smokeUv = vec2((uv.x - uHeroCenter.x) * aspect, uv.y - (uHeroCenter.y - 0.06));
        float verticalMask = smoothstep(-0.04, 0.12, smokeUv.y) * (1.0 - smoothstep(0.32, 0.64, smokeUv.y));
        float rise = uTime * (0.28 + uPulse * 0.15);
        float curl1 = fbm3(vec2(smokeUv.x * 4.5, smokeUv.y * 3.6 - rise)) - 0.5;
        float curl2 = fbm3(vec2(smokeUv.x * 7.2 + curl1 * 1.4, smokeUv.y * 5.0 - rise * 1.25)) - 0.5;
        float band1 = exp(-pow((smokeUv.x + curl1 * 0.14) / (0.042 + smokeUv.y * 0.16), 2.0));
        float band2 = exp(-pow((smokeUv.x - 0.05 + curl2 * 0.12) / (0.035 + smokeUv.y * 0.14), 2.0)) * 0.72;
        float band3 = exp(-pow((smokeUv.x + 0.05 - curl2 * 0.11) / (0.035 + smokeUv.y * 0.14), 2.0)) * 0.72;
        float smoke = (band1 + band2 + band3) * verticalMask * smokeStrength;
        float smokeAlpha = clamp(smoke * mix(0.17, 0.30, uIsDark) * (1.0 + uPulse * 0.32), 0.0, 0.38);
        vec3 smokeCol = clampLuma(mix(uSurface.rgb, warmTone, 0.48), mix(0.76, 0.86, uIsDark));
        accColor += smokeCol * smokeAlpha;
        accAlpha += smokeAlpha;
    }

    // 5. Starry Veil soft nebula wave (for Western star-charm sanctuary themes)
    if (starryStrength > 0.01) {
        float neb = fbm3(vec2(uv.x * aspect * 2.4 + uTime * 0.04, uv.y * 2.4 - uTime * 0.03));
        float nebBand = smoothstep(0.42, 0.82, neb) * (1.0 - smoothstep(haloR * 0.25, haloR * 2.5, dist) * 0.35);
        float nebAlpha = nebBand * starryStrength * mix(0.11, 0.19, uIsDark);
        vec3 nebCol = clampLuma(mix(coolTone, uTertiary.rgb, neb), mix(0.68, 0.56, uIsDark));
        accColor += nebCol * nebAlpha;
        accAlpha += nebAlpha;
    }

    // 6. Delicate Ritual Sanctuary Ring (subtle golden aura ring + hold-to-channel converging light)
    float baseRingR = uHeroRadius * (1.08 - uCharge * 0.24);
    float ringDist = abs(dist - baseRingR);
    float ringWidth = mix(0.006, 0.014, uCharge);
    float ringGlow = exp(-(ringDist * ringDist) / (ringWidth * ringWidth * 2.2));
    float ringAlpha = ringGlow * (0.06 + uRitual * 0.07 + uPulse * 0.14 + uCharge * 0.36);
    accColor += rayCol * ringAlpha;
    accAlpha += ringAlpha;

    // 7. 4-Slot Touch-Point Fluid Ripples (expands directly from user's fingertip!)
    for (int i = 0; i < 4; ++i) {
        vec4 rip = uRipples[i];
        if (rip.z < 0.0) continue;
        float t = clamp(rip.z / 1.45, 0.0, 1.0);
        vec2 rd = vec2((uv.x - rip.x) * aspect, uv.y - rip.y);
        float d = length(rd);
        float radius1 = 0.03 + t * 0.58 * mix(0.85, 1.25, clamp(rip.w - 0.5, 0.0, 1.0));
        float radius2 = max(0.0, radius1 - 0.085);
        float env = (1.0 - t) * (1.0 - t) * smoothstep(0.0, 0.06, t);
        float w = 0.014 + t * 0.026;
        float r1 = exp(-pow((d - radius1) / w, 2.0));
        float r2 = exp(-pow((d - radius2) / (w * 1.15), 2.0)) * 0.52;
        float ripAlpha = (r1 + r2) * env * mix(0.32, 0.44, uIsDark) * clamp(rip.w, 0.5, 1.8);
        accColor += rippleCol * ripAlpha;
        accAlpha += ripAlpha;
    }

    // Clamp strictly for Premultiplied Alpha stability (rgb <= alpha <= 0.88)
    float outAlpha = clamp(accAlpha, 0.0, mix(0.62, 0.78, uIsDark));
    vec3 outRgb = min(clamp(accColor, 0.0, 1.0), vec3(outAlpha));
    fragColor = vec4(outRgb, outAlpha);
}
)";

// ── Pass 2: GPU Instanced Procedural Bokeh / Lotus Petal / Starlight / Smoke Wisp Particles ──
constexpr const char* kBlessingParticleVert = R"(#version 300 es
precision highp float;

uniform vec2 uResolution;
uniform vec4 uDataA[56]; // x, y, depth, size
uniform vec4 uDataB[56]; // rotation, alpha, kind, tintMix

out vec2 vLocal;
out float vAlpha;
out float vKind;
out float vTintMix;
out float vDepth;

void main() {
    const vec2 corners[6] = vec2[6](
        vec2(-1.0, -1.0), vec2(1.0, -1.0), vec2(1.0, 1.0),
        vec2(-1.0, -1.0), vec2(1.0, 1.0), vec2(-1.0, 1.0)
    );
    vec2 local = corners[gl_VertexID];
    vec4 a = uDataA[gl_InstanceID];
    vec4 b = uDataB[gl_InstanceID];

    float aspect = uResolution.x / max(1.0, uResolution.y);
    float c = cos(b.x);
    float s = sin(b.x);
    vec2 rot = vec2(local.x * c - local.y * s, local.x * s + local.y * c);
    vec2 halfSize = vec2(a.w / aspect, a.w);
    vec2 uvPos = a.xy + rot * halfSize;
    gl_Position = vec4(uvPos * 2.0 - 1.0, 0.0, 1.0);

    vLocal = local;
    vAlpha = b.y;
    vKind = b.z;
    vTintMix = b.w;
    vDepth = a.z;
}
)";

constexpr const char* kBlessingParticleFrag = R"(#version 300 es
precision highp float;

in vec2 vLocal;
in float vAlpha;
in float vKind;
in float vTintMix;
in float vDepth;

uniform float uIsDark;
uniform vec4 uPrimary;
uniform vec4 uTertiary;
uniform vec4 uAccent;

out vec4 fragColor;

void main() {
    vec2 p = vLocal;
    float r = length(p);
    if (r > 1.0) discard;

    float mask = 0.0;
    if (vKind < 0.5) {
        // 0: Soft glowing bokeh / golden dust mote
        float blur = mix(0.45, 0.16, vDepth);
        mask = smoothstep(1.0, blur, r) * (0.65 + 0.35 * exp(-r * r * 5.0));
    } else if (vKind < 1.5) {
        // 1: Delicate tapered lotus petal SDF
        vec2 q = vec2(p.x * 1.55, p.y);
        float petal = length(q - vec2(0.0, 0.12 * (1.0 - abs(p.x))));
        mask = smoothstep(0.92, 0.32, petal) * smoothstep(-0.95, -0.15, p.y);
    } else if (vKind < 2.5) {
        // 2: Soft four-point starlight sparkle
        float ax = abs(p.x);
        float ay = abs(p.y);
        float spike = exp(-ax * 7.0 - ay * 1.9) + exp(-ay * 7.0 - ax * 1.9);
        float core = exp(-r * r * 9.0);
        mask = clamp(spike * 0.55 + core * 0.85, 0.0, 1.0) * (1.0 - smoothstep(0.75, 1.0, r));
    } else {
        // 3: Soft incense smoke wisp
        mask = exp(-r * r * 2.8) * (1.0 - smoothstep(0.65, 1.0, r)) * 0.72;
    }

    float alpha = mask * vAlpha * mix(0.30, 0.62, uIsDark);
    if (alpha < 0.004) discard;

    vec3 baseCol = mix(uAccent.rgb, mix(uPrimary.rgb, uTertiary.rgb, vTintMix), 0.32);
    vec3 lightCol = clamp(mix(baseCol, vec3(1.0, 0.94, 0.78), 0.38) * 1.08, 0.0, 1.0);
    vec3 darkCol = min(baseCol * 1.22 + vec3(0.14), vec3(1.0));
    vec3 col = mix(lightCol, darkCol, uIsDark);
    // Premultiplied alpha output
    fragColor = vec4(col * alpha, alpha);
}
)";

}  // namespace

GlBlessingRenderer::~GlBlessingRenderer() {
    destroy();
}

bool GlBlessingRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    backdropProgram_ = linkProgram(kFullscreenVert, kBlessingBackdropFrag);
    particleProgram_ = linkProgram(kBlessingParticleVert, kBlessingParticleFrag);
    if (!backdropProgram_ || !particleProgram_) {
        destroy();
        return false;
    }

    glGenVertexArrays(1, &emptyVao_);

    bdResolutionLoc_ = glGetUniformLocation(backdropProgram_, "uResolution");
    bdTimeLoc_ = glGetUniformLocation(backdropProgram_, "uTime");
    bdArchetypeLoc_ = glGetUniformLocation(backdropProgram_, "uArchetype");
    bdPrevArchetypeLoc_ = glGetUniformLocation(backdropProgram_, "uPrevArchetype");
    bdBlendLoc_ = glGetUniformLocation(backdropProgram_, "uBlend");
    bdHeroCenterLoc_ = glGetUniformLocation(backdropProgram_, "uHeroCenter");
    bdHeroRadiusLoc_ = glGetUniformLocation(backdropProgram_, "uHeroRadius");
    bdChargeLoc_ = glGetUniformLocation(backdropProgram_, "uCharge");
    bdPulseLoc_ = glGetUniformLocation(backdropProgram_, "uPulse");
    bdRitualLoc_ = glGetUniformLocation(backdropProgram_, "uRitual");
    bdIsDarkLoc_ = glGetUniformLocation(backdropProgram_, "uIsDark");
    bdPrimaryLoc_ = glGetUniformLocation(backdropProgram_, "uPrimary");
    bdSecondaryLoc_ = glGetUniformLocation(backdropProgram_, "uSecondary");
    bdTertiaryLoc_ = glGetUniformLocation(backdropProgram_, "uTertiary");
    bdSurfaceLoc_ = glGetUniformLocation(backdropProgram_, "uSurface");
    bdAccentLoc_ = glGetUniformLocation(backdropProgram_, "uAccent");
    bdRipplesLoc_ = glGetUniformLocation(backdropProgram_, "uRipples");

    ptResolutionLoc_ = glGetUniformLocation(particleProgram_, "uResolution");
    ptIsDarkLoc_ = glGetUniformLocation(particleProgram_, "uIsDark");
    ptPrimaryLoc_ = glGetUniformLocation(particleProgram_, "uPrimary");
    ptTertiaryLoc_ = glGetUniformLocation(particleProgram_, "uTertiary");
    ptAccentLoc_ = glGetUniformLocation(particleProgram_, "uAccent");
    ptHeroCenterLoc_ = glGetUniformLocation(particleProgram_, "uHeroCenter");
    ptHeroRadiusLoc_ = glGetUniformLocation(particleProgram_, "uHeroRadius");
    ptDataALoc_ = glGetUniformLocation(particleProgram_, "uDataA");
    ptDataBLoc_ = glGetUniformLocation(particleProgram_, "uDataB");

    ready_ = true;
    return true;
}

void GlBlessingRenderer::ensureInternalTarget(int targetW, int targetH) {
    if (stageFbo_ != 0 && stageWidth_ == targetW && stageHeight_ == targetH) return;
    if (stageFbo_ != 0) glDeleteFramebuffers(1, &stageFbo_);
    if (stageTex_ != 0) glDeleteTextures(1, &stageTex_);

    glGenTextures(1, &stageTex_);
    glBindTexture(GL_TEXTURE_2D, stageTex_);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, targetW, targetH, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);

    glGenFramebuffers(1, &stageFbo_);
    glBindFramebuffer(GL_FRAMEBUFFER, stageFbo_);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, stageTex_, 0);
    glBindTexture(GL_TEXTURE_2D, 0);

    stageWidth_ = targetW;
    stageHeight_ = targetH;
}

GlBlessingRenderer::ArtifactProgram* GlBlessingRenderer::ensureArtifactProgram(int artifactId) {
    if (artifactId < 0 || artifactId >= kArtifactCount) return nullptr;
    auto& slot = artifactPrograms_[static_cast<std::size_t>(artifactId)];
    if (slot.attempted) return slot.program != 0 ? &slot : nullptr;
    slot.attempted = true;
    const char* fragParts[2] = {
        kArtifactShaderHeaders[static_cast<std::size_t>(artifactId)],
        kBlessingArtifactSdfFragBody,
    };
    slot.program = linkProgramParts(kFullscreenVert, fragParts, 2);
    if (slot.program == 0) return nullptr;
    slot.resolutionLoc = glGetUniformLocation(slot.program, "uResolution");
    slot.timeLoc = glGetUniformLocation(slot.program, "uTime");
    slot.yawLoc = glGetUniformLocation(slot.program, "uYaw");
    slot.pitchLoc = glGetUniformLocation(slot.program, "uPitch");
    slot.tapLoc = glGetUniformLocation(slot.program, "uTap");
    slot.pulseLoc = glGetUniformLocation(slot.program, "uPulse");
    slot.squashLoc = glGetUniformLocation(slot.program, "uSquash");
    slot.chargeLoc = glGetUniformLocation(slot.program, "uCharge");
    slot.isDarkLoc = glGetUniformLocation(slot.program, "uIsDark");
    slot.heroCenterLoc = glGetUniformLocation(slot.program, "uHeroCenter");
    slot.zeroLoc = glGetUniformLocation(slot.program, "uZero");
    slot.accentLoc = glGetUniformLocation(slot.program, "uAccent");
    return &slot;
}

void GlBlessingRenderer::draw(const Blessing3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized() || width <= 0 || height <= 0) return;

    const double rawPixels = static_cast<double>(width) * static_cast<double>(height);
    const float scale = (rawPixels > kMaxRenderPixels)
        ? std::max(kMinRenderScale, static_cast<float>(std::sqrt(kMaxRenderPixels / rawPixels)))
        : 1.0F;
    const int renderW = std::max(1, static_cast<int>(std::round(width * scale)));
    const int renderH = std::max(1, static_cast<int>(std::round(height * scale)));
    const bool useScaledTarget = (scale < 0.98F);
    GLuint targetFbo = sceneFramebuffer;
    if (useScaledTarget) {
        ensureInternalTarget(renderW, renderH);
        targetFbo = stageFbo_;
    }

    glBindFramebuffer(GL_FRAMEBUFFER, targetFbo);
    glViewport(0, 0, renderW, renderH);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    glDisable(GL_BLEND);

    // Pass 1: Sanctuary backdrop & halo alcove (Premultiplied Alpha)
    glUseProgram(backdropProgram_);
    glUniform2f(bdResolutionLoc_, static_cast<float>(renderW), static_cast<float>(renderH));
    glUniform1f(bdTimeLoc_, scene.time);
    glUniform1i(bdArchetypeLoc_, scene.archetype);
    glUniform1i(bdPrevArchetypeLoc_, scene.prevArchetype);
    glUniform1f(bdBlendLoc_, scene.archetypeBlend);
    glUniform2f(bdHeroCenterLoc_, scene.heroCenterX, scene.heroCenterY);
    glUniform1f(bdHeroRadiusLoc_, scene.heroRadius);
    glUniform1f(bdChargeLoc_, scene.chargeLevel);
    glUniform1f(bdPulseLoc_, scene.pulseGlow);
    glUniform1f(bdRitualLoc_, scene.ritualProgress);
    glUniform1f(bdIsDarkLoc_, scene.isDarkTheme);
    glUniform4fv(bdPrimaryLoc_, 1, scene.primaryColor.data());
    glUniform4fv(bdSecondaryLoc_, 1, scene.secondaryColor.data());
    glUniform4fv(bdTertiaryLoc_, 1, scene.tertiaryColor.data());
    glUniform4fv(bdSurfaceLoc_, 1, scene.surfaceColor.data());
    glUniform4fv(bdAccentLoc_, 1, scene.accentColor.data());

    std::array<float, Blessing3DScene::kMaxRipples * 4> rippleData{};
    for (std::size_t i = 0; i < Blessing3DScene::kMaxRipples; ++i) {
        rippleData[i * 4 + 0] = scene.ripples[i][0];
        rippleData[i * 4 + 1] = scene.ripples[i][1];
        rippleData[i * 4 + 2] = scene.ripples[i][2];
        rippleData[i * 4 + 3] = scene.ripples[i][3];
    }
    glUniform4fv(bdRipplesLoc_, static_cast<GLsizei>(Blessing3DScene::kMaxRipples), rippleData.data());

    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    // Pass 2: Pure-code 3D SDF Sculpted Vessel Artifact (Premultiplied Alpha over Pass 1)
    if (scene.artifactId >= 0 && scene.artifactId < kArtifactCount) {
        if (auto* art = ensureArtifactProgram(scene.artifactId)) {
            glEnable(GL_BLEND);
            glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            glUseProgram(art->program);
            glUniform2f(art->resolutionLoc, static_cast<float>(renderW), static_cast<float>(renderH));
            glUniform1f(art->timeLoc, scene.time);
            glUniform1f(art->yawLoc, scene.yawRad);
            glUniform1f(art->pitchLoc, scene.pitchRad);
            glUniform1f(art->tapLoc, scene.tapProgress);
            glUniform1f(art->pulseLoc, scene.pulseGlow);
            glUniform1f(art->squashLoc, scene.squash);
            glUniform1f(art->chargeLoc, scene.chargeLevel);
            glUniform1f(art->isDarkLoc, scene.isDarkTheme);
            glUniform2f(art->heroCenterLoc, scene.heroCenterX, scene.heroCenterY);
            glUniform1i(art->zeroLoc, 0);
            glUniform4fv(art->accentLoc, 1, scene.accentColor.data());
            glDrawArrays(GL_TRIANGLES, 0, 3);
        }
    }

    // Pass 3: Instanced particles (Premultiplied Alpha blend)
    const GLsizei count = (scene.staticMode > 0.5F)
        ? 0
        : static_cast<GLsizei>(std::min<std::uint32_t>(scene.particleCount, Blessing3DScene::kMaxParticles));
    if (count > 0) {
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glUseProgram(particleProgram_);
        glUniform2f(ptResolutionLoc_, static_cast<float>(renderW), static_cast<float>(renderH));
        glUniform1f(ptIsDarkLoc_, scene.isDarkTheme);
        glUniform4fv(ptPrimaryLoc_, 1, scene.primaryColor.data());
        glUniform4fv(ptTertiaryLoc_, 1, scene.tertiaryColor.data());
        glUniform4fv(ptAccentLoc_, 1, scene.accentColor.data());
        glUniform2f(ptHeroCenterLoc_, scene.heroCenterX, scene.heroCenterY);
        glUniform1f(ptHeroRadiusLoc_, scene.heroRadius);

        std::array<float, Blessing3DScene::kMaxParticles * 4> dataA{};
        std::array<float, Blessing3DScene::kMaxParticles * 4> dataB{};
        for (GLsizei i = 0; i < count; ++i) {
            const auto& p = scene.particles[static_cast<std::size_t>(i)];
            const auto idx = static_cast<std::size_t>(i) * 4;
            dataA[idx + 0] = p.x;
            dataA[idx + 1] = p.y;
            dataA[idx + 2] = p.depth;
            dataA[idx + 3] = p.size;

            dataB[idx + 0] = p.rotation;
            dataB[idx + 1] = p.alpha;
            dataB[idx + 2] = p.kind;
            dataB[idx + 3] = p.tintMix;
        }
        glUniform4fv(ptDataALoc_, count, dataA.data());
        glUniform4fv(ptDataBLoc_, count, dataB.data());
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, count);
    }

    if (useScaledTarget) {
        glBindFramebuffer(GL_READ_FRAMEBUFFER, stageFbo_);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, sceneFramebuffer);
        glBlitFramebuffer(0, 0, renderW, renderH, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_LINEAR);
        glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
        glViewport(0, 0, width, height);
    }

    glBindVertexArray(0);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlBlessingRenderer::destroy() {
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    if (backdropProgram_ != 0) glDeleteProgram(backdropProgram_);
    if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
    for (auto& slot : artifactPrograms_) {
        if (slot.program != 0) glDeleteProgram(slot.program);
        slot = {};
    }
    if (stageFbo_ != 0) glDeleteFramebuffers(1, &stageFbo_);
    if (stageTex_ != 0) glDeleteTextures(1, &stageTex_);
    emptyVao_ = 0;
    backdropProgram_ = particleProgram_ = 0;
    stageFbo_ = stageTex_ = 0;
    stageWidth_ = stageHeight_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
