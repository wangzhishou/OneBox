#include "GlPoemRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxPoemGL";
constexpr double kMaxRenderPixels = 1'200'000.0;
constexpr float kMinRenderScale = 0.50F;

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

// ── Pass 1: Song-Dynasty Ink-Wash Landscape + Xuan Paper Grain + Moon + Ripples ──
constexpr const char* kPoemBackdropFrag = R"(#version 300 es
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform float uTime;
uniform int uMood;
uniform int uPrevMood;
uniform float uMoodBlend;
uniform float uPagerOffset;
uniform float uScroll;
uniform vec2 uTilt;
uniform vec2 uHeroCenter;
uniform float uHeroRadius;
uniform float uRecitePulse;
uniform float uIsDark;

uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uTertiary;
uniform vec4 uSurface;
uniform vec4 uOnSurface;
uniform vec4 uRipples[4];

uniform float uHasXuan;
uniform float uHasAtlas;
uniform sampler2D uXuanTex;
uniform sampler2D uAtlasTex;

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

// Keep hue derived from the active MaterialTheme while strictly bounding luminance
// so Compose poetry text above always preserves >= 7:1 WCAG AAA contrast.
vec3 scaleLuma(vec3 c, float targetL) {
    vec3 base = max(c, vec3(0.0));
    float l = max(luma(base), 0.025);
    vec3 scaled = base * (targetL / l);
    float clipAmt = clamp(max(max(scaled.r, scaled.g), scaled.b) - 1.0, 0.0, 1.0);
    return mix(clamp(scaled, 0.0, 1.0), vec3(targetL), clipAmt * 0.55);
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
        p = rot * p * 2.04 + vec2(13.7, 29.3);
        a *= 0.5;
    }
    return v / 0.875;
}

float ridgeHeight(float x, float seed, float freq, float amp, float sharpness) {
    float sum = 0.0;
    float w = 0.56;
    float f = freq;
    for (int i = 0; i < 3; ++i) {
        float n = vnoise(vec2(x * f + seed * 6.17 + float(i) * 4.1, seed * 1.93 + float(i) * 2.3));
        float r = 1.0 - abs(n * 2.0 - 1.0);
        sum += pow(r, sharpness) * w;
        f *= 2.08;
        w *= 0.48;
    }
    return (sum / 0.94 - 0.36) * amp;
}

// Compute mood-specific parameters: (moonVis, waterVis, peakAmp, peakSharpness)
vec4 moodProfile(int m) {
    if (m == 0) return vec4(0.15, 0.08, 0.16, 2.2); // Snow: crisp cold ridges
    if (m == 1) return vec4(1.00, 0.25, 0.11, 1.7); // MoonNight: prominent serene moon
    if (m == 2) return vec4(0.05, 0.18, 0.10, 1.4); // SpringBlossom: soft rolling hills
    if (m == 3) return vec4(0.00, 1.00, 0.09, 1.5); // MistyRain: Jiangnan water reflection
    if (m == 4) return vec4(0.28, 0.00, 0.20, 2.5); // FrontierPeak: dramatic mountain range
    return vec4(0.12, 0.10, 0.11, 1.6);             // ZenInk: restrained Song scroll
}

vec3 moodInkTint(int m) {
    if (m == 0) return mix(uPrimary.rgb, vec3(0.55, 0.66, 0.80), 0.45);     // Frost indigo
    if (m == 1) return mix(uPrimary.rgb, vec3(0.30, 0.38, 0.60), 0.40);     // Night slate
    if (m == 2) return mix(uTertiary.rgb, uPrimary.rgb, 0.55);              // Warm spring mist
    if (m == 3) return mix(uSecondary.rgb, vec3(0.42, 0.56, 0.58), 0.48);   // Celadon rain
    if (m == 4) return mix(uTertiary.rgb, vec3(0.68, 0.54, 0.42), 0.42);    // Desert ochre ink
    return mix(uOnSurface.rgb, uPrimary.rgb, 0.32);                         // Pure pine-soot ink
}

void main() {
    float aspect = uResolution.x / max(1.0, uResolution.y);
    vec2 uv = vUv;
    float blend = smoothstep(0.0, 1.0, uMoodBlend);

    vec4 prof = mix(moodProfile(uPrevMood), moodProfile(uMood), blend);
    float moonVis = prof.x;
    float waterVis = prof.y;
    float peakAmp = prof.z;
    float peakSharp = prof.w;

    vec3 inkBase = mix(moodInkTint(uPrevMood), moodInkTint(uMood), blend);
    vec3 darkInk = scaleLuma(mix(inkBase, uOnSurface.rgb, 0.38), mix(0.24, 0.44, uIsDark));
    vec3 midInk  = scaleLuma(mix(inkBase, uPrimary.rgb, 0.28),   mix(0.42, 0.28, uIsDark));
    vec3 farInk  = scaleLuma(mix(inkBase, uSecondary.rgb, 0.32), mix(0.60, 0.18, uIsDark));
    vec3 mistCol = scaleLuma(mix(uSurface.rgb, inkBase, 0.18),   mix(0.93, 0.11, uIsDark));

    // Hero clear zone: gently pushes mist/mountains away from poem text center
    vec2 heroDelta = vec2((uv.x - uHeroCenter.x) * aspect, uv.y - uHeroCenter.y);
    float heroClear = 1.0 - smoothstep(uHeroRadius * 0.65, uHeroRadius * 1.65, length(heroDelta));

    // 1. Subtle atmospheric base wash + Xuan paper organic fiber grain
    float xuanSample = 0.5;
    if (uHasXuan > 0.5) {
        vec2 paperUv = uv * vec2(aspect, 1.0) * 2.4 + vec2(uPagerOffset * 0.12, uScroll * 0.15);
        xuanSample = texture(uXuanTex, paperUv).r;
    } else {
        xuanSample = fbm3(uv * vec2(aspect, 1.0) * 22.0);
    }
    float grainOffset = (xuanSample - 0.5) * mix(0.055, 0.036, uIsDark);

    vec3 washTop = scaleLuma(mix(uSurface.rgb, inkBase, 0.12), mix(0.91, 0.085, uIsDark));
    vec3 washBot = scaleLuma(mix(uSurface.rgb, uSecondary.rgb, 0.16), mix(0.86, 0.115, uIsDark));
    vec3 col = mix(washBot, washTop, smoothstep(0.0, 1.0, uv.y)) + vec3(grainOffset);
    float outAlpha = mix(0.18, 0.12, uv.y) + abs(grainOffset) * 1.4;

    // 2. Song-painting moon disc + soft mist halo (for MoonNight / Frontier / Snow)
    if (moonVis > 0.01) {
        vec2 moonCenter = vec2(uHeroCenter.x > 0.42 ? 0.78 : 0.44, 0.79)
            + vec2(uTilt.x * 0.014 - uPagerOffset * 0.025, uTilt.y * 0.010);
        vec2 md = vec2((uv.x - moonCenter.x) * aspect, uv.y - moonCenter.y);
        float mDist = length(md);
        float moonR = 0.058;
        float disc = 1.0 - smoothstep(moonR - 0.004, moonR + 0.008, mDist);
        float halo = exp(-mDist * mDist * 22.0) * 0.55 + exp(-mDist * mDist * 6.5) * 0.22;
        float cloudVeil = fbm3(vec2(uv.x * 3.8 + uTime * 0.018, uv.y * 5.2));
        float veilCut = smoothstep(0.45, 0.78, cloudVeil) * 0.35;
        vec3 moonCol = mix(
            scaleLuma(mix(uTertiary.rgb, vec3(0.98, 0.94, 0.85), 0.72), 0.95),
            scaleLuma(mix(uPrimary.rgb, vec3(0.92, 0.94, 1.0), 0.76), 0.86),
            uIsDark
        );
        float mAlpha = (disc * 0.58 + halo * 0.42) * (1.0 - veilCut) * moonVis * (1.0 - heroClear * 0.45);
        col = mix(col, moonCol, clamp(mAlpha, 0.0, 0.85));
        outAlpha = max(outAlpha, mAlpha * 0.82);
    }

    // 3. Three-layer parallax ink-wash mountain silhouettes (《千里江山》长卷视差)
    float baseLine = 0.16 - uScroll * 0.04;
    // Far mountain layer (0.22x parallax)
    float xFar = uv.x * aspect + uPagerOffset * 0.22 + uTilt.x * 0.022;
    float hFar = baseLine + 0.18 + ridgeHeight(xFar, 1.3, 1.45, peakAmp * 1.15, peakSharp);
    float farMask = 1.0 - smoothstep(hFar - 0.005, hFar + 0.014, uv.y);
    float farFade = smoothstep(baseLine - 0.04, hFar, uv.y);
    float farInkA = farMask * (0.18 + 0.24 * farFade) * (1.0 - heroClear * 0.48);

    // Mid mountain layer (0.52x parallax)
    float xMid = uv.x * aspect + uPagerOffset * 0.52 + uTilt.x * 0.045;
    float hMid = baseLine + 0.10 + ridgeHeight(xMid, 4.7, 1.95, peakAmp * 0.92, peakSharp * 0.95);
    float midMask = 1.0 - smoothstep(hMid - 0.004, hMid + 0.011, uv.y);
    float midFade = smoothstep(baseLine - 0.05, hMid, uv.y);
    float midInkA = midMask * (0.22 + 0.28 * midFade) * (1.0 - heroClear * 0.42);

    // Near ink bank (0.95x parallax)
    float xNear = uv.x * aspect + uPagerOffset * 0.95 + uTilt.x * 0.075;
    float hNear = baseLine + 0.025 + ridgeHeight(xNear, 9.2, 2.55, peakAmp * 0.62, peakSharp * 0.9);
    float nearMask = 1.0 - smoothstep(hNear - 0.003, hNear + 0.009, uv.y);
    float nearInkA = nearMask * 0.36 * (1.0 - heroClear * 0.26);

    // Flowing ink-mist band separating mountain strata
    float mistNoise = fbm3(vec2(uv.x * aspect * 2.2 + uTime * 0.014 + uPagerOffset * 0.35, uv.y * 4.5));
    float mistBand = exp(-pow((uv.y - (baseLine + 0.13)) / 0.095, 2.0)) * smoothstep(0.32, 0.82, mistNoise);

    // Composite mountains back-to-front with soft mist separation
    col = mix(col, farInk, farInkA);
    outAlpha = max(outAlpha, farInkA * 0.92);

    col = mix(col, mistCol, mistBand * 0.26);

    col = mix(col, midInk, midInkA);
    outAlpha = max(outAlpha, midInkA * 0.95);

    col = mix(col, darkInk, nearInkA);
    outAlpha = max(outAlpha, nearInkA * 0.98);

    // 4. Jiangnan water shimmer reflection (MistyRain / MoonNight)
    if (waterVis > 0.02 && uv.y < 0.24) {
        float waterBand = 1.0 - smoothstep(0.06, 0.24, uv.y);
        float wave = sin(uv.y * 95.0 - uTime * 1.6 + vnoise(vec2(uv.x * 8.0, uv.y * 12.0)) * 3.0);
        float shimmer = smoothstep(0.45, 0.96, wave) * waterBand * waterVis * mix(0.11, 0.16, uIsDark);
        vec3 shimmerCol = mix(mistCol, uPrimary.rgb, 0.25);
        col = mix(col, shimmerCol, shimmer);
        outAlpha = max(outAlpha, shimmer * 1.2);
    }

    // 5. Gentle recitation acoustic breath ring behind hero poem
    if (uRecitePulse > 0.01) {
        float pulseR = uHeroRadius * (0.85 + 0.28 * uRecitePulse);
        float ringDist = abs(length(heroDelta) - pulseR);
        float breathRing = exp(-ringDist * ringDist * 110.0) * uRecitePulse * mix(0.16, 0.22, uIsDark);
        vec3 breathCol = mix(uPrimary.rgb, uTertiary.rgb, 0.35);
        col = mix(col, breathCol, breathRing);
        outAlpha = max(outAlpha, breathRing * 1.15);
    }

    // 6. Touch Ink-Bloom Ripples & Cinnabar Seal Halo (uRipples[4])
    for (int i = 0; i < 4; ++i) {
        vec4 rip = uRipples[i];
        if (rip.z < 0.0 || rip.z > 2.2) continue;
        float t = rip.z / 2.2;
        bool isSeal = rip.w < 0.0;
        float amp = abs(rip.w);
        vec2 rd = vec2((uv.x - rip.x) * aspect, uv.y - rip.y);
        float dist = length(rd);
        float maxR = isSeal ? 0.36 : 0.30;
        float radius = 0.018 + pow(t, 0.62) * maxR;

        // Organic sumi-e edge feathering (sampled from ink blot quadrant or FBM)
        float edgeMod = 0.0;
        if (uHasAtlas > 0.5) {
            vec2 blotUv = clamp((rd / max(radius * 2.2, 0.01)) + 0.5, 0.0, 1.0) * vec2(0.5, 0.5);
            edgeMod = (texture(uAtlasTex, blotUv).r - 0.5) * 0.032;
        } else {
            edgeMod = (fbm3(rd * 14.0 + vec2(rip.z * 0.4)) - 0.5) * 0.026;
        }

        float dRing = abs(dist + edgeMod - radius);
        float ring = exp(-dRing * dRing * (isSeal ? 360.0 : 280.0));
        float innerWash = (1.0 - smoothstep(0.0, radius * 0.92, dist + edgeMod)) * (1.0 - t) * 0.38;
        float env = (1.0 - t) * (1.0 - t) * smoothstep(0.0, 0.07, t) * amp;

        float ripA = clamp((ring * 0.72 + innerWash) * env * mix(0.28, 0.42, uIsDark), 0.0, 0.55);
        vec3 ripCol = isSeal
            ? scaleLuma(mix(vec3(0.84, 0.24, 0.20), uTertiary.rgb, 0.32), mix(0.46, 0.58, uIsDark))
            : mix(darkInk, uPrimary.rgb, 0.30);

        col = mix(col, ripCol, ripA);
        outAlpha = max(outAlpha, ripA * 1.1);
    }

    // Extra cleanliness lock directly behind poem text
    outAlpha *= mix(1.0, 0.68, heroClear);
    fragColor = vec4(clamp(col, 0.0, 1.0), clamp(outAlpha, 0.04, 0.72));
}
)";

// ── Pass 2: Instanced Poetic Particles (Snow / Plum Petals / Bamboo Leaves / Rain) ──
constexpr const char* kPoemParticleVert = R"(#version 300 es
precision highp float;

uniform vec2 uResolution;
uniform vec4 uPartA[48]; // x, y, depth, size
uniform vec4 uPartB[48]; // rotation, alpha, spriteIndex, tintMix

out vec2 vLocalUv;
out float vAlpha;
out float vSprite;
out float vTintMix;
out vec2 vScreenUv;

void main() {
    const vec2 kQuad[6] = vec2[6](
        vec2(-0.5, -0.5), vec2(0.5, -0.5), vec2(0.5, 0.5),
        vec2(-0.5, -0.5), vec2(0.5, 0.5), vec2(-0.5, 0.5)
    );
    vec4 a = uPartA[gl_InstanceID];
    vec4 b = uPartB[gl_InstanceID];
    vec2 corner = kQuad[gl_VertexID];

    float sprite = b.z;
    vec2 scale = (sprite > 2.5)
        ? vec2(a.w * 0.14, a.w * 1.95) // rain streak
        : vec2(a.w * 1.45, a.w * 1.45);

    float cs = cos(b.x);
    float sn = sin(b.x);
    vec2 rot = vec2(corner.x * scale.x * cs - corner.y * scale.y * sn,
                    corner.x * scale.x * sn + corner.y * scale.y * cs);

    float aspect = uResolution.x / max(1.0, uResolution.y);
    vec2 posUv = a.xy + vec2(rot.x / aspect, rot.y);
    gl_Position = vec4(posUv * 2.0 - 1.0, 0.0, 1.0);

    vLocalUv = corner + 0.5;
    vAlpha = b.y;
    vSprite = sprite;
    vTintMix = b.w;
    vScreenUv = posUv;
}
)";

constexpr const char* kPoemParticleFrag = R"(#version 300 es
precision highp float;

in vec2 vLocalUv;
in float vAlpha;
in float vSprite;
in float vTintMix;
in vec2 vScreenUv;

uniform vec2 uResolution;
uniform float uIsDark;
uniform int uMood;
uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uTertiary;
uniform vec4 uOnSurface;
uniform vec2 uHeroCenter;
uniform float uHeroRadius;
uniform float uHasAtlas;
uniform sampler2D uAtlasTex;

out vec4 fragColor;

void main() {
    vec2 q = vLocalUv * 2.0 - 1.0;
    float mask = 0.0;

    if (vSprite > 2.5) {
        // Fine slanted rain streak
        float rx = 1.0 - smoothstep(0.15, 0.95, abs(q.x));
        float ry = smoothstep(-1.0, -0.1, q.y) * (1.0 - smoothstep(0.2, 1.0, q.y));
        mask = rx * ry;
    } else if (vSprite > 0.5 && uHasAtlas > 0.5) {
        // Sample 2x2 sumi-e atlas: bottom-left = plum petal (1), bottom-right = bamboo leaf (2)
        vec2 cellOrigin = (vSprite < 1.5) ? vec2(0.0, 0.5) : vec2(0.5, 0.5);
        vec2 atlasUv = cellOrigin + clamp(vLocalUv, 0.02, 0.98) * vec2(0.5, 0.5);
        mask = texture(uAtlasTex, atlasUv).r;
    } else if (vSprite > 1.5) {
        // Analytical tapered bamboo leaf fallback
        float d = length(vec2(q.x * 1.1, q.y * 2.9));
        mask = 1.0 - smoothstep(0.55, 0.96, d);
    } else if (vSprite > 0.5) {
        // Analytical organic plum petal fallback
        vec2 p = q * vec2(1.15, 1.45);
        float d = length(p - vec2(0.0, 0.08 * p.x * p.x));
        mask = 1.0 - smoothstep(0.42, 0.95, d);
    } else {
        // Soft radial snow / moonlight mote
        float d = length(q);
        mask = exp(-d * d * 4.8) * (1.0 - smoothstep(0.65, 1.0, d));
    }

    if (mask < 0.02) discard;

    // Attenuate alpha gently inside poem text hero zone so reading stays effortless
    float aspect = uResolution.x / max(1.0, uResolution.y);
    vec2 hd = vec2((vScreenUv.x - uHeroCenter.x) * aspect, vScreenUv.y - uHeroCenter.y);
    float heroFade = mix(0.28, 1.0, smoothstep(uHeroRadius * 0.55, uHeroRadius * 1.45, length(hd)));

    vec3 col;
    if (uMood == 0) {
        // Snow & sparse plum petals
        vec3 snowCol = mix(vec3(0.95, 0.97, 1.0), vec3(1.0), uIsDark);
        vec3 petalCol = mix(vec3(0.84, 0.34, 0.38), uTertiary.rgb, 0.45);
        col = (vSprite > 0.5) ? petalCol : mix(snowCol, uPrimary.rgb, 0.12 * (1.0 - uIsDark));
    } else if (uMood == 1) {
        // MoonNight luminous motes
        col = mix(uPrimary.rgb, vec3(0.98, 0.93, 0.76), 0.55 + 0.30 * vTintMix);
    } else if (uMood == 2) {
        // Spring petals
        vec3 warmPetal = mix(vec3(0.90, 0.54, 0.58), uTertiary.rgb, 0.52);
        col = mix(warmPetal, uPrimary.rgb, 0.20 * vTintMix);
    } else if (uMood == 3) {
        // Misty rain
        col = mix(uOnSurface.rgb, uPrimary.rgb, 0.42);
    } else {
        // Bamboo leaves / ink motes
        col = mix(uOnSurface.rgb, uPrimary.rgb, 0.35 + 0.25 * vTintMix);
    }

    float finalAlpha = mask * vAlpha * heroFade;
    if (finalAlpha < 0.004) discard;
    fragColor = vec4(clamp(col, 0.0, 1.0), clamp(finalAlpha, 0.0, 0.75));
}
)";

GLuint uploadR8Texture(GLuint existing, const std::vector<std::uint8_t>& pixels, int w, int h, bool repeat) {
    if (w <= 0 || h <= 0 || pixels.size() < static_cast<std::size_t>(w) * static_cast<std::size_t>(h)) {
        return existing;
    }
    GLuint tex = existing;
    if (tex == 0) {
        glGenTextures(1, &tex);
    }
    glBindTexture(GL_TEXTURE_2D, tex);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, repeat ? GL_REPEAT : GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, repeat ? GL_REPEAT : GL_CLAMP_TO_EDGE);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_R8, w, h, 0, GL_RED, GL_UNSIGNED_BYTE, pixels.data());
    glBindTexture(GL_TEXTURE_2D, 0);
    return tex;
}

}  // namespace

bool GlPoemRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    backdropProgram_ = linkProgram(kFullscreenVert, kPoemBackdropFrag);
    particleProgram_ = linkProgram(kPoemParticleVert, kPoemParticleFrag);
    if (backdropProgram_ == 0 || particleProgram_ == 0) {
        ready_ = false;
        return false;
    }

    glGenVertexArrays(1, &emptyVao_);

    bdResolutionLoc_ = glGetUniformLocation(backdropProgram_, "uResolution");
    bdTimeLoc_ = glGetUniformLocation(backdropProgram_, "uTime");
    bdMoodLoc_ = glGetUniformLocation(backdropProgram_, "uMood");
    bdPrevMoodLoc_ = glGetUniformLocation(backdropProgram_, "uPrevMood");
    bdMoodBlendLoc_ = glGetUniformLocation(backdropProgram_, "uMoodBlend");
    bdPagerOffsetLoc_ = glGetUniformLocation(backdropProgram_, "uPagerOffset");
    bdScrollLoc_ = glGetUniformLocation(backdropProgram_, "uScroll");
    bdTiltLoc_ = glGetUniformLocation(backdropProgram_, "uTilt");
    bdHeroCenterLoc_ = glGetUniformLocation(backdropProgram_, "uHeroCenter");
    bdHeroRadiusLoc_ = glGetUniformLocation(backdropProgram_, "uHeroRadius");
    bdRecitePulseLoc_ = glGetUniformLocation(backdropProgram_, "uRecitePulse");
    bdIsDarkLoc_ = glGetUniformLocation(backdropProgram_, "uIsDark");
    bdPrimaryLoc_ = glGetUniformLocation(backdropProgram_, "uPrimary");
    bdSecondaryLoc_ = glGetUniformLocation(backdropProgram_, "uSecondary");
    bdTertiaryLoc_ = glGetUniformLocation(backdropProgram_, "uTertiary");
    bdSurfaceLoc_ = glGetUniformLocation(backdropProgram_, "uSurface");
    bdOnSurfaceLoc_ = glGetUniformLocation(backdropProgram_, "uOnSurface");
    bdRipplesLoc_ = glGetUniformLocation(backdropProgram_, "uRipples");
    bdHasXuanLoc_ = glGetUniformLocation(backdropProgram_, "uHasXuan");
    bdHasAtlasLoc_ = glGetUniformLocation(backdropProgram_, "uHasAtlas");
    bdXuanTexLoc_ = glGetUniformLocation(backdropProgram_, "uXuanTex");
    bdAtlasTexLoc_ = glGetUniformLocation(backdropProgram_, "uAtlasTex");

    ptResolutionLoc_ = glGetUniformLocation(particleProgram_, "uResolution");
    ptIsDarkLoc_ = glGetUniformLocation(particleProgram_, "uIsDark");
    ptMoodLoc_ = glGetUniformLocation(particleProgram_, "uMood");
    ptPrimaryLoc_ = glGetUniformLocation(particleProgram_, "uPrimary");
    ptSecondaryLoc_ = glGetUniformLocation(particleProgram_, "uSecondary");
    ptTertiaryLoc_ = glGetUniformLocation(particleProgram_, "uTertiary");
    ptOnSurfaceLoc_ = glGetUniformLocation(particleProgram_, "uOnSurface");
    ptHeroCenterLoc_ = glGetUniformLocation(particleProgram_, "uHeroCenter");
    ptHeroRadiusLoc_ = glGetUniformLocation(particleProgram_, "uHeroRadius");
    ptHasAtlasLoc_ = glGetUniformLocation(particleProgram_, "uHasAtlas");
    ptAtlasTexLoc_ = glGetUniformLocation(particleProgram_, "uAtlasTex");
    ptDataALoc_ = glGetUniformLocation(particleProgram_, "uPartA");
    ptDataBLoc_ = glGetUniformLocation(particleProgram_, "uPartB");

    ready_ = true;
    return true;
}

void GlPoemRenderer::ensureInternalTarget(int targetW, int targetH) {
    if (inkFbo_ != 0 && inkWidth_ == targetW && inkHeight_ == targetH) return;
    if (inkFbo_ != 0) glDeleteFramebuffers(1, &inkFbo_);
    if (inkTex_ != 0) glDeleteTextures(1, &inkTex_);

    inkWidth_ = targetW;
    inkHeight_ = targetH;
    glGenFramebuffers(1, &inkFbo_);
    glGenTextures(1, &inkTex_);
    glBindTexture(GL_TEXTURE_2D, inkTex_);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, targetW, targetH, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);

    glBindFramebuffer(GL_FRAMEBUFFER, inkFbo_);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, inkTex_, 0);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glBindTexture(GL_TEXTURE_2D, 0);
}

void GlPoemRenderer::syncTextures(const Poem3DScene& scene) {
    if (scene.xuanRevision != xuanRevision_ && !scene.xuanPaperPixels.empty()) {
        xuanTex_ = uploadR8Texture(xuanTex_, scene.xuanPaperPixels, scene.xuanWidth, scene.xuanHeight, true);
        xuanRevision_ = scene.xuanRevision;
        hasXuanTex_ = (xuanTex_ != 0);
    }
    if (scene.inkAtlasRevision != inkAtlasRevision_ && !scene.inkAtlasPixels.empty()) {
        inkAtlasTex_ = uploadR8Texture(inkAtlasTex_, scene.inkAtlasPixels, scene.inkAtlasWidth, scene.inkAtlasHeight, false);
        inkAtlasRevision_ = scene.inkAtlasRevision;
        hasInkAtlas_ = (inkAtlasTex_ != 0);
    }
}

void GlPoemRenderer::draw(const Poem3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized() || width <= 0 || height <= 0) return;
    syncTextures(scene);

    // Resolution clamp (~1.2M pixels cap) keeps 3K Pads & QHD phones cool and silky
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
        targetFbo = inkFbo_;
    }

    glBindFramebuffer(GL_FRAMEBUFFER, targetFbo);
    glViewport(0, 0, renderW, renderH);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    glDisable(GL_BLEND);

    // 1. Ink-wash landscape + Xuan paper + Moon + Ripples
    glUseProgram(backdropProgram_);
    glUniform2f(bdResolutionLoc_, static_cast<float>(renderW), static_cast<float>(renderH));
    glUniform1f(bdTimeLoc_, scene.time);
    glUniform1i(bdMoodLoc_, scene.mood);
    glUniform1i(bdPrevMoodLoc_, scene.prevMood);
    glUniform1f(bdMoodBlendLoc_, scene.moodBlend);
    glUniform1f(bdPagerOffsetLoc_, scene.pagerOffset);
    glUniform1f(bdScrollLoc_, scene.scrollProgress);
    glUniform2f(bdTiltLoc_, scene.tiltX, scene.tiltY);
    glUniform2f(bdHeroCenterLoc_, scene.heroCenterX, scene.heroCenterY);
    glUniform1f(bdHeroRadiusLoc_, scene.heroRadius);
    glUniform1f(bdRecitePulseLoc_, scene.recitePulse);
    glUniform1f(bdIsDarkLoc_, scene.isDarkTheme);
    glUniform4fv(bdPrimaryLoc_, 1, scene.primaryColor.data());
    glUniform4fv(bdSecondaryLoc_, 1, scene.secondaryColor.data());
    glUniform4fv(bdTertiaryLoc_, 1, scene.tertiaryColor.data());
    glUniform4fv(bdSurfaceLoc_, 1, scene.surfaceColor.data());
    glUniform4fv(bdOnSurfaceLoc_, 1, scene.onSurfaceColor.data());

    std::array<float, Poem3DScene::kMaxRipples * 4> rippleData{};
    for (std::size_t i = 0; i < Poem3DScene::kMaxRipples; ++i) {
        rippleData[i * 4 + 0] = scene.ripples[i][0];
        rippleData[i * 4 + 1] = scene.ripples[i][1];
        rippleData[i * 4 + 2] = scene.ripples[i][2];
        rippleData[i * 4 + 3] = scene.ripples[i][3];
    }
    glUniform4fv(bdRipplesLoc_, static_cast<GLsizei>(Poem3DScene::kMaxRipples), rippleData.data());
    glUniform1f(bdHasXuanLoc_, hasXuanTex_ ? 1.0F : 0.0F);
    glUniform1f(bdHasAtlasLoc_, hasInkAtlas_ ? 1.0F : 0.0F);

    if (hasXuanTex_) {
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, xuanTex_);
        glUniform1i(bdXuanTexLoc_, 0);
    }
    if (hasInkAtlas_) {
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, inkAtlasTex_);
        glUniform1i(bdAtlasTexLoc_, 1);
    }

    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    // 2. Instanced poetic particles (hidden in static mode)
    const GLsizei count = (scene.staticMode > 0.5F)
        ? 0
        : static_cast<GLsizei>(std::min<std::uint32_t>(scene.particleCount, Poem3DScene::kMaxParticles));
    if (count > 0) {
        glEnable(GL_BLEND);
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glUseProgram(particleProgram_);
        glUniform2f(ptResolutionLoc_, static_cast<float>(renderW), static_cast<float>(renderH));
        glUniform1f(ptIsDarkLoc_, scene.isDarkTheme);
        glUniform1i(ptMoodLoc_, scene.mood);
        glUniform4fv(ptPrimaryLoc_, 1, scene.primaryColor.data());
        glUniform4fv(ptSecondaryLoc_, 1, scene.secondaryColor.data());
        glUniform4fv(ptTertiaryLoc_, 1, scene.tertiaryColor.data());
        glUniform4fv(ptOnSurfaceLoc_, 1, scene.onSurfaceColor.data());
        glUniform2f(ptHeroCenterLoc_, scene.heroCenterX, scene.heroCenterY);
        glUniform1f(ptHeroRadiusLoc_, scene.heroRadius);
        glUniform1f(ptHasAtlasLoc_, hasInkAtlas_ ? 1.0F : 0.0F);
        if (hasInkAtlas_) {
            glActiveTexture(GL_TEXTURE1);
            glBindTexture(GL_TEXTURE_2D, inkAtlasTex_);
            glUniform1i(ptAtlasTexLoc_, 1);
        }

        std::array<float, Poem3DScene::kMaxParticles * 4> dataA{};
        std::array<float, Poem3DScene::kMaxParticles * 4> dataB{};
        for (GLsizei i = 0; i < count; ++i) {
            const auto& p = scene.particles[static_cast<std::size_t>(i)];
            dataA[static_cast<std::size_t>(i) * 4 + 0] = p.x;
            dataA[static_cast<std::size_t>(i) * 4 + 1] = p.y;
            dataA[static_cast<std::size_t>(i) * 4 + 2] = p.depth;
            dataA[static_cast<std::size_t>(i) * 4 + 3] = p.size;

            dataB[static_cast<std::size_t>(i) * 4 + 0] = p.rotation;
            dataB[static_cast<std::size_t>(i) * 4 + 1] = p.alpha;
            dataB[static_cast<std::size_t>(i) * 4 + 2] = p.spriteIndex;
            dataB[static_cast<std::size_t>(i) * 4 + 3] = p.tintMix;
        }
        glUniform4fv(ptDataALoc_, count, dataA.data());
        glUniform4fv(ptDataBLoc_, count, dataB.data());
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, count);
    }

    if (useScaledTarget) {
        glBindFramebuffer(GL_READ_FRAMEBUFFER, inkFbo_);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, sceneFramebuffer);
        glBlitFramebuffer(0, 0, renderW, renderH, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_LINEAR);
        glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
        glViewport(0, 0, width, height);
    }

    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, 0);
    glBindVertexArray(0);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlPoemRenderer::destroy() {
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    if (backdropProgram_ != 0) glDeleteProgram(backdropProgram_);
    if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
    if (inkFbo_ != 0) glDeleteFramebuffers(1, &inkFbo_);
    if (inkTex_ != 0) glDeleteTextures(1, &inkTex_);
    if (xuanTex_ != 0) glDeleteTextures(1, &xuanTex_);
    if (inkAtlasTex_ != 0) glDeleteTextures(1, &inkAtlasTex_);
    emptyVao_ = 0;
    backdropProgram_ = particleProgram_ = 0;
    inkFbo_ = inkTex_ = xuanTex_ = inkAtlasTex_ = 0;
    inkWidth_ = inkHeight_ = 0;
    xuanRevision_ = inkAtlasRevision_ = 0;
    hasXuanTex_ = hasInkAtlas_ = false;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
