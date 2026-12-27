#include "GlBlessingRenderer.hpp"
#include "BlessingArtifactShader.hpp"
#include "BlessingWealthBurst.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdio>
#include <initializer_list>

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxBlessingGL";
constexpr double kMaxRenderPixels = 1'200'000.0;
constexpr float kMinRenderScale = 0.50F;

GLuint compileShaderParts(GLenum type, std::initializer_list<const char*> sources) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, static_cast<GLsizei>(sources.size()), sources.begin(), nullptr);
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

GLuint linkProgram(std::initializer_list<const char*> vertex, std::initializer_list<const char*> fragment) {
    GLuint vert = compileShaderParts(GL_VERTEX_SHADER, vertex);
    GLuint frag = compileShaderParts(GL_FRAGMENT_SHADER, fragment);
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

// ── Pass 1: Premultiplied-Alpha 2.5D Theme Glow & Touch Ripples ──
constexpr const char* kBlessingBackdropFrag = R"(#version 300 es
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform vec2 uHeroCenter;
uniform float uHeroRadius;
uniform float uCharge;
uniform float uPulse;
uniform float uIsDark;
uniform float uSuppressRipples;

uniform vec4 uPrimary;
uniform vec4 uTertiary;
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

void main() {
    float aspect = uResolution.x / max(1.0, uResolution.y);
    vec2 uv = vUv;
    vec2 delta = vec2((uv.x - uHeroCenter.x) * aspect, uv.y - uHeroCenter.y);
    // A single low-opacity pool of reflected light. Leave the theme visible at the edges.
    float pulseScale = uSuppressRipples > 0.5 ? 0.03 : 0.12;
    float radius = uHeroRadius * min(aspect, 0.54) * (1.0 + pulseScale * uPulse);
    float falloff = exp(-dot(delta, delta) / max(0.00001, radius * radius));
    float accAlpha = falloff * (mix(0.10, 0.14, uIsDark) + 0.09 * uCharge);
    vec3 accColor = mix(uPrimary.rgb, uTertiary.rgb, 0.42) * accAlpha;

    // Incense and the God of Wealth use the same slots for their own effects.
    if (uSuppressRipples < 0.5) {
        vec3 rippleCol = clampLuma(mix(uAccent.rgb, uPrimary.rgb, 0.75), mix(0.56, 0.78, uIsDark));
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
            float r1 = exp(-pow(abs(d - radius1) / w, 2.0));
            float r2 = exp(-pow(abs(d - radius2) / (w * 1.15), 2.0)) * 0.52;
            float ripAlpha = (r1 + r2) * env * mix(0.32, 0.44, uIsDark) * clamp(rip.w, 0.5, 1.8);
            accColor += rippleCol * ripAlpha;
            accAlpha += ripAlpha;
        }
    }

    // Clamp strictly for Premultiplied Alpha stability (rgb <= alpha <= 0.88)
    float outAlpha = clamp(accAlpha, 0.0, mix(0.62, 0.78, uIsDark));
    vec3 outRgb = min(clamp(accColor, 0.0, 1.0), vec3(outAlpha));
    fragColor = vec4(outRgb, outAlpha);
}
)";

// ── Pass 2: GPU Instanced Procedural Bokeh / Lotus Petal / Starlight / Curling Smoke Wisp Particles ──
constexpr const char* kBlessingParticleVert = R"(#version 300 es
precision highp float;

uniform vec2 uResolution;
uniform vec4 uDataA[56]; // x, y, depth, size
uniform vec4 uDataB[56]; // rotation, alpha, kind, tintMix (or lifeFrac for incense smoke)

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

    if (vKind >= 2.5) {
        // 3: Multi-lobed swirling sandalwood incense smoke wisp (natural curling cloud, never a flat dot!)
        float swirl = 0.65 * (1.0 - r);
        float cs = cos(swirl);
        float sn = sin(swirl);
        vec2 q = vec2(p.x * cs - p.y * sn, p.x * sn + p.y * cs);
        // Three softly offset wispy curl lobes
        float lobe1 = exp(-dot(q - vec2(-0.18, 0.08), q - vec2(-0.18, 0.08)) * 4.6);
        float lobe2 = exp(-dot(q - vec2(0.22, -0.10), q - vec2(0.22, -0.10)) * 5.2) * 0.82;
        float lobe3 = exp(-dot(q - vec2(0.04, 0.24), q - vec2(0.04, 0.24)) * 5.8) * 0.68;
        float core = exp(-r * r * 2.5) * 0.45;
        float curlMod = 0.82 + 0.18 * sin(q.x * 5.2 + q.y * 4.4);
        float wisp = clamp((lobe1 * 0.68 + lobe2 * 0.52 + lobe3 * 0.42 + core) * curlMod, 0.0, 1.0);
        float edgeFade = 1.0 - smoothstep(0.55, 1.0, r);
        float smokeAlpha = wisp * edgeFade * vAlpha * mix(0.68, 0.78, uIsDark);
        if (smokeAlpha < 0.004) discard;

        // Authentic sandalwood incense hue: clean warm smoky pearl-taupe in Light Mode, luminous silver-ivory in Dark Mode
        vec3 lightSmoke = mix(vec3(0.54, 0.50, 0.47), vec3(0.66, 0.63, 0.61), vTintMix);
        vec3 darkSmoke = mix(vec3(0.92, 0.88, 0.82), vec3(0.78, 0.80, 0.84), vTintMix);
        // Subtle warm ember glow at the very birth of each smoke puff
        float emberBirth = (1.0 - smoothstep(0.0, 0.28, vTintMix)) * 0.26;
        vec3 col = mix(lightSmoke, darkSmoke, uIsDark);
        col = mix(col, vec3(0.98, 0.76, 0.46), emberBirth);
        fragColor = vec4(col * smokeAlpha, smokeAlpha);
        return;
    }

    float mask = 0.0;
    if (vKind < 0.5) {
        // 0: Soft glowing bokeh / golden dust mote
        float blur = mix(0.45, 0.16, vDepth);
        mask = (1.0 - smoothstep(blur, 1.0, r)) * (0.65 + 0.35 * exp(-r * r * 5.0));
    } else if (vKind < 1.5) {
        // 1: Delicate tapered lotus petal SDF
        vec2 q = vec2(p.x * 1.55, p.y);
        float petal = length(q - vec2(0.0, 0.12 * (1.0 - abs(p.x))));
        mask = (1.0 - smoothstep(0.32, 0.92, petal)) * smoothstep(-0.95, -0.15, p.y);
    } else {
        // 2: Soft four-point starlight sparkle
        float ax = abs(p.x);
        float ay = abs(p.y);
        float spike = exp(-ax * 7.0 - ay * 1.9) + exp(-ay * 7.0 - ax * 1.9);
        float core = exp(-r * r * 9.0);
        mask = clamp(spike * 0.55 + core * 0.85, 0.0, 1.0) * (1.0 - smoothstep(0.75, 1.0, r));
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

    backdropProgram_ = linkProgram({kFullscreenVert}, {kBlessingBackdropFrag});
    particleProgram_ = linkProgram({kBlessingParticleVert}, {kBlessingParticleFrag});
    if (!backdropProgram_ || !particleProgram_) {
        destroy();
        return false;
    }

    glGenVertexArrays(1, &emptyVao_);

    bdResolutionLoc_ = glGetUniformLocation(backdropProgram_, "uResolution");
    bdHeroCenterLoc_ = glGetUniformLocation(backdropProgram_, "uHeroCenter");
    bdHeroRadiusLoc_ = glGetUniformLocation(backdropProgram_, "uHeroRadius");
    bdChargeLoc_ = glGetUniformLocation(backdropProgram_, "uCharge");
    bdPulseLoc_ = glGetUniformLocation(backdropProgram_, "uPulse");
    bdIsDarkLoc_ = glGetUniformLocation(backdropProgram_, "uIsDark");
    bdSuppressRipplesLoc_ = glGetUniformLocation(backdropProgram_, "uSuppressRipples");
    bdPrimaryLoc_ = glGetUniformLocation(backdropProgram_, "uPrimary");
    bdTertiaryLoc_ = glGetUniformLocation(backdropProgram_, "uTertiary");
    bdAccentLoc_ = glGetUniformLocation(backdropProgram_, "uAccent");
    bdRipplesLoc_ = glGetUniformLocation(backdropProgram_, "uRipples");

    ptResolutionLoc_ = glGetUniformLocation(particleProgram_, "uResolution");
    ptIsDarkLoc_ = glGetUniformLocation(particleProgram_, "uIsDark");
    ptPrimaryLoc_ = glGetUniformLocation(particleProgram_, "uPrimary");
    ptTertiaryLoc_ = glGetUniformLocation(particleProgram_, "uTertiary");
    ptAccentLoc_ = glGetUniformLocation(particleProgram_, "uAccent");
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
    char header[64];
    std::snprintf(header, sizeof(header), "#version 300 es\n#define ARTIFACT_ID %d\n", artifactId);
    slot.program = linkProgram({kFullscreenVert}, {header, kBlessingGeometry, kBlessingArtifactSdfFragBody});
    if (slot.program == 0) return nullptr;
    if (artifactId == Blessing3DScene::kWealthGod) {
        constexpr const char* version = "#version 300 es\n";
        burstProgram_ = linkProgram({version, kBlessingGeometry, kWealthBurstVert},
                                    {version, kBlessingGeometry, kWealthBurstFrag});
        if (burstProgram_) {
            burstStageLoc_ = glGetUniformLocation(burstProgram_, "uStage");
            burstDataLoc_ = glGetUniformLocation(burstProgram_, "uBurst");
            burstLayerLoc_ = glGetUniformLocation(burstProgram_, "uLayerSeed");
        }
    }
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
    slot.primaryLoc = glGetUniformLocation(slot.program, "uPrimary");
    slot.secondaryLoc = glGetUniformLocation(slot.program, "uSecondary");
    slot.tertiaryLoc = glGetUniformLocation(slot.program, "uTertiary");
    slot.accentLoc = glGetUniformLocation(slot.program, "uAccent");
    slot.ripplesLoc = glGetUniformLocation(slot.program, "uRipples");
    return &slot;
}

void GlBlessingRenderer::drawWealthBurst(const Blessing3DScene& scene, float aspect, bool foreground) {
    if (!burstProgram_ || scene.staticMode > 0.5F) return;
    bool bound = false;
    for (std::size_t i = 0; i < scene.ripples.size(); ++i) {
        const auto& burst = scene.ripples[i];
        if (burst[2] < 0.0F || burst[3] <= 0.0F) continue;
        if (!bound) {
            const float focus = std::min(aspect, 0.54F);
            glUseProgram(burstProgram_);
            glUniform4f(burstStageLoc_, scene.heroCenterX, scene.heroCenterY, focus / aspect, focus);
            bound = true;
        }
        const bool charged = burst[3] > 1.35F;
        const int ingots = foreground ? (charged ? 80 : 48) : (charged ? 56 : 32);
        glUniform4fv(burstDataLoc_, 1, burst.data());
        glUniform2f(burstLayerLoc_, foreground ? 1.0F : 0.0F, static_cast<float>(i));
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, ingots * 4);
    }
}

void GlBlessingRenderer::draw(const Blessing3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized() || width <= 0 || height <= 0) return;

    const double rawPixels = static_cast<double>(width) * static_cast<double>(height);
    const float scale = (rawPixels > kMaxRenderPixels)
        ? std::max(kMinRenderScale, static_cast<float>(std::sqrt(kMaxRenderPixels / rawPixels)))
        : 1.0F;
    const int renderW = std::max(1, static_cast<int>(std::round(width * scale)));
    const int renderH = std::max(1, static_cast<int>(std::round(height * scale)));
    const float aspect = static_cast<float>(renderW) / static_cast<float>(renderH);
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

    std::array<float, Blessing3DScene::kMaxRipples * 4> rippleData{};
    for (std::size_t i = 0; i < Blessing3DScene::kMaxRipples; ++i) {
        rippleData[i * 4 + 0] = scene.ripples[i][0];
        rippleData[i * 4 + 1] = scene.ripples[i][1];
        rippleData[i * 4 + 2] = scene.ripples[i][2];
        rippleData[i * 4 + 3] = scene.ripples[i][3];
    }

    // Pass 1: Sanctuary backdrop & halo alcove (Premultiplied Alpha)
    const bool wealth = scene.artifactId == Blessing3DScene::kWealthGod;
    const float suppressRipples = (scene.artifactId == 1 || wealth) ? 1.0F : 0.0F;
    glUseProgram(backdropProgram_);
    glUniform2f(bdResolutionLoc_, static_cast<float>(renderW), static_cast<float>(renderH));
    glUniform2f(bdHeroCenterLoc_, scene.heroCenterX, scene.heroCenterY);
    glUniform1f(bdHeroRadiusLoc_, scene.heroRadius);
    glUniform1f(bdChargeLoc_, scene.chargeLevel);
    glUniform1f(bdPulseLoc_, scene.pulseGlow);
    glUniform1f(bdIsDarkLoc_, scene.isDarkTheme);
    glUniform1f(bdSuppressRipplesLoc_, suppressRipples);
    glUniform4fv(bdPrimaryLoc_, 1, scene.primaryColor.data());
    glUniform4fv(bdTertiaryLoc_, 1, scene.tertiaryColor.data());
    glUniform4fv(bdAccentLoc_, 1, scene.accentColor.data());
    glUniform4fv(bdRipplesLoc_, static_cast<GLsizei>(Blessing3DScene::kMaxRipples), rippleData.data());

    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    // Pass 2: 3D SDF sculpture
    if (scene.artifactId >= 0 && scene.artifactId < kArtifactCount) {
        if (auto* art = ensureArtifactProgram(scene.artifactId)) {
            glEnable(GL_BLEND);
            glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            if (wealth) drawWealthBurst(scene, aspect, false);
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
            glUniform4fv(art->primaryLoc, 1, scene.primaryColor.data());
            glUniform4fv(art->secondaryLoc, 1, scene.secondaryColor.data());
            glUniform4fv(art->tertiaryLoc, 1, scene.tertiaryColor.data());
            glUniform4fv(art->accentLoc, 1, scene.accentColor.data());
            if (art->ripplesLoc >= 0) {
                glUniform4fv(art->ripplesLoc, static_cast<GLsizei>(Blessing3DScene::kMaxRipples), rippleData.data());
            }
            glDrawArrays(GL_TRIANGLES, 0, 3);
            if (wealth) drawWealthBurst(scene, aspect, true);
        }
    }

    // Pass 3: Instanced particles / rising incense smoke wisps (Premultiplied Alpha blend)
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

        std::array<float, Blessing3DScene::kMaxParticles * 4> dataA{};
        std::array<float, Blessing3DScene::kMaxParticles * 4> dataB{};
        const float focus = std::min(aspect, 0.54F);
        const bool isIncenseStage = (scene.artifactId == 1 || scene.archetype == 2);
        for (GLsizei i = 0; i < count; ++i) {
            const auto& p = scene.particles[static_cast<std::size_t>(i)];
            const auto idx = static_cast<std::size_t>(i) * 4;
            if (isIncenseStage && p.kind >= 2.5F) {
                // Convert focus-normalized offsets anchored to the 3D censer into exact screen UVs
                const float uvX = scene.heroCenterX + p.x * (focus / std::max(0.01F, aspect));
                const float uvY = scene.heroCenterY + p.y * focus;
                dataA[idx + 0] = uvX;
                dataA[idx + 1] = uvY;
                dataA[idx + 2] = p.depth;
                dataA[idx + 3] = p.size * focus;

                dataB[idx + 0] = p.rotation;
                dataB[idx + 1] = p.alpha;
                dataB[idx + 2] = p.kind;
                dataB[idx + 3] = p.tintMix;
            } else {
                dataA[idx + 0] = p.x;
                dataA[idx + 1] = p.y;
                dataA[idx + 2] = p.depth;
                dataA[idx + 3] = p.size * 0.5F * focus;

                dataB[idx + 0] = p.rotation;
                dataB[idx + 1] = p.alpha;
                dataB[idx + 2] = p.kind;
                dataB[idx + 3] = p.tintMix;
                // Fine dust beyond the silhouette, leaving the grain and inlay unobstructed.
                const float dx = (p.x - scene.heroCenterX) * aspect / focus;
                const float dy = (p.y - scene.heroCenterY) / focus;
                dataB[idx + 1] *= std::clamp((dx * dx + dy * dy - 0.18F) * 9.0F, 0.0F, 1.0F);
            }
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
    if (burstProgram_ != 0) glDeleteProgram(burstProgram_);
    if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
    for (auto& slot : artifactPrograms_) {
        if (slot.program != 0) glDeleteProgram(slot.program);
        slot = {};
    }
    if (stageFbo_ != 0) glDeleteFramebuffers(1, &stageFbo_);
    if (stageTex_ != 0) glDeleteTextures(1, &stageTex_);
    emptyVao_ = 0;
    backdropProgram_ = particleProgram_ = burstProgram_ = 0;
    stageFbo_ = stageTex_ = 0;
    stageWidth_ = stageHeight_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
