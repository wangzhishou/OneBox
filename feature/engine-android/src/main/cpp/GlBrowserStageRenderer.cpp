#include "GlBrowserStageRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <vector>

namespace onebox::android {
namespace {

constexpr const char* kTag = "GlBrowserStage";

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

constexpr const char* kAmbientFrag = R"(#version 300 es
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform float uTime;
uniform float uMode;
uniform float uIsDark;
uniform float uIsGlass;
uniform float uPrivacy;
uniform float uTimeOfDay;
uniform float uFocusPulse;
uniform vec2 uTilt;
uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uTertiary;
uniform vec4 uSurface;
uniform vec4 uRipples[6];
uniform float uHasGrain;
uniform float uHasCaustic;
uniform sampler2D uGrainTex;
uniform sampler2D uCausticTex;

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

// Keep theme-derived optical hues within WCAG-safe luminance envelopes
vec3 safeLobeColor(vec3 c, float targetL, float chromaScale) {
    float l = max(luma(c), 0.02);
    vec3 normed = clamp(c * (targetL / l), 0.0, 1.0);
    return mix(vec3(targetL), normed, chromaScale);
}

float sampleCausticTile(vec2 localUv, int tileIndex) {
    if (uHasCaustic > 0.5) {
        vec2 c = clamp(localUv, 0.01, 0.99);
        float tx = float(tileIndex & 1);
        float ty = float((tileIndex >> 1) & 1);
        vec2 atlasUv = (vec2(tx, ty) + c) * 0.5;
        return texture(uCausticTex, atlasUv).r;
    }
    vec2 d = localUv * 2.0 - 1.0;
    float r2 = dot(d, d);
    return exp(-r2 * 2.4) * smoothstep(1.0, 0.15, sqrt(r2));
}

void main() {
    float aspect = uResolution.x / max(1.0, uResolution.y);
    vec2 uv = vUv;
    vec2 p = vec2((uv.x - 0.5) * aspect, uv.y - 0.5);

    // Subtle parallax shift from device gyroscope
    vec2 para = uTilt * vec2(0.055, 0.045);

    // Calm time-of-day modulation (warm dawn/dusk, crisp midday, deep night)
    float warmth = sin(clamp(uTimeOfDay, 0.0, 1.0) * 3.14159265);
    float drift = uTime * (0.14 - uMode * 0.05);

    // Base surface tone: softly tinted so theme harmony holds even over transparent glass
    vec3 baseCol = uSurface.rgb;
    vec3 privTint = mix(vec3(0.24, 0.30, 0.52), vec3(0.11, 0.14, 0.24), uIsDark);
    baseCol = mix(baseCol, mix(baseCol, privTint, 0.28), uPrivacy);

    float targetL1 = mix(0.76, 0.28, uIsDark);
    float targetL2 = mix(0.82, 0.23, uIsDark);
    float targetL3 = mix(0.79, 0.26, uIsDark);
    float chroma = mix(0.88, 0.92, uIsDark);

    vec3 col1 = safeLobeColor(mix(uPrimary.rgb, privTint * 1.6, uPrivacy * 0.65), targetL1, chroma);
    vec3 col2 = safeLobeColor(mix(uSecondary.rgb, uPrimary.rgb, uPrivacy * 0.4), targetL2, chroma * 0.95);
    vec3 col3 = safeLobeColor(mix(uTertiary.rgb, uSecondary.rgb, warmth * 0.35 + uPrivacy * 0.6), targetL3, chroma * 0.90);

    // 3 slow optical refraction lobes
    vec2 c1 = vec2(sin(drift * 0.85) * 0.26 * aspect - 0.16 * aspect, 0.20 + cos(drift * 0.63) * 0.10) + para * 1.2;
    vec2 c2 = vec2(cos(drift * 0.71) * 0.28 * aspect + 0.20 * aspect, -0.10 + sin(drift * 0.58) * 0.12) - para * 1.0;
    vec2 c3 = vec2(sin(drift * 0.52 + 2.1) * 0.22 * aspect, -0.28 + cos(drift * 0.49) * 0.09) + para * 0.75;

    float r1 = 0.92;
    float r2 = 0.98;
    float r3 = 0.84;

    float g1 = sampleCausticTile((p - c1) / r1 * 0.5 + 0.5, 0);
    float g2 = sampleCausticTile((p - c2) / r2 * 0.5 + 0.5, 1);
    float g3 = sampleCausticTile((p - c3) / r3 * 0.5 + 0.5, 2);

    // Delicate concentric optical lens arc centered behind the hero area
    float heroDist = length(p - vec2(0.0, 0.06) - para * 0.45);
    float lensArc = exp(-pow((heroDist - 0.36) / 0.065, 2.0)) * 0.22
                  + exp(-pow((heroDist - 0.62) / 0.10, 2.0)) * 0.12;

    // Gentle focus lens pull when user triggers search / opens a site
    float focusRing = 0.0;
    if (uFocusPulse > 0.005) {
        float distC = length(p);
        float targetR = mix(0.65, 0.05, 1.0 - uFocusPulse);
        focusRing = exp(-pow((distC - targetR) / 0.12, 2.0)) * uFocusPulse * 0.34;
    }

    // Touch refractive ripples
    float rippleGlow = 0.0;
    for (int i = 0; i < 6; ++i) {
        vec4 rp = uRipples[i];
        if (rp.z >= 0.0) {
            vec2 rpP = vec2((rp.x - 0.5) * aspect, rp.y - 0.5);
            float d = length(p - rpP);
            float radius = rp.z * 0.72;
            float ring = exp(-pow((d - radius) / 0.045, 2.0));
            float fade = (1.0 - smoothstep(0.0, 1.30, rp.z)) * rp.w;
            rippleGlow += ring * fade * 0.42;
        }
    }

    float lobeStrength = mix(0.62, 0.78, uIsDark) * mix(0.75, 1.0, uIsGlass);
    vec3 color = baseCol;
    color = mix(color, col1, clamp(g1 * lobeStrength, 0.0, 0.62));
    color = mix(color, col2, clamp(g2 * lobeStrength * 0.88, 0.0, 0.56));
    color = mix(color, col3, clamp(g3 * lobeStrength * 0.72, 0.0, 0.48));
    color = mix(color, col1, clamp(lensArc * mix(0.42, 0.65, uIsDark), 0.0, 0.30));

    // Subtle specular optical highlight for ripples & focus convergence
    vec3 specTint = mix(uPrimary.rgb, vec3(1.0), mix(0.45, 0.32, uIsDark));
    color += specTint * (rippleGlow + focusRing) * mix(0.58, 0.85, uIsDark);

    // Slight radial vignette in 3D Tab Gallery mode so floating cards pop crisply
    float radial = length(vec2((uv.x - 0.5) * 1.15, uv.y - 0.5));
    float vig = smoothstep(0.32, 0.96, radial) * uMode * mix(0.06, 0.22, uIsDark);
    color *= (1.0 - vig);

    // Subtle micro-grain dithering eliminates 8-bit gradient banding
    if (uHasGrain > 0.5) {
        vec2 grainUv = gl_FragCoord.xy / 128.0;
        float grain = texture(uGrainTex, grainUv).r - 0.5;
        color += vec3(grain * mix(0.020, 0.028, uIsDark));
    }

    // Keep GL backdrop fully transparent in glass mode so the user's OneBox theme/wallpaper shines through;
    // render only delicate specular focus/ripple highlights and a soft vignette behind 3D tab cards.
    if (uIsGlass > 0.5) {
        vec3 auraCol = mix(col1, specTint, 0.55);
        float auraAlpha = clamp((rippleGlow + focusRing) * 0.55 + vig * 0.35, 0.0, 0.32);
        fragColor = vec4(clamp(auraCol, 0.0, 1.0), auraAlpha);
    } else {
        fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
    }
}
)";

constexpr const char* kCardVert = R"(#version 300 es
precision highp float;

layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aUv;

uniform mat4 uViewProj;
uniform mat4 uModel;

out vec2 vUv;
out vec3 vNormal;

void main() {
    vUv = aUv;
    vec4 worldPos = uModel * vec4(aPos, 0.0, 1.0);
    vNormal = normalize(mat3(uModel) * vec3(0.0, 0.0, 1.0));
    gl_Position = uViewProj * worldPos;
}
)";

constexpr const char* kCardFrag = R"(#version 300 es
precision highp float;

in vec2 vUv;
in vec3 vNormal;
out vec4 fragColor;

uniform vec2 uCardSize;
uniform float uAlpha;
uniform float uGlow;
uniform float uThumbSlot;
uniform vec2 uAtlasGrid;
uniform float uHasAtlas;
uniform float uIsDark;
uniform vec4 uAccent;
uniform vec4 uSurface;
uniform vec2 uTilt;
uniform sampler2D uAtlasTex;
uniform sampler2D uGrainTex;
uniform float uHasGrain;

float sdRoundRect(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    // Expand quad generously for soft outer shadow + active aura without ever clipping at quad edge
    vec2 centered = (vUv - 0.5) * 1.24;
    float edgeFade = smoothstep(0.62, 0.52, max(abs(centered.x), abs(centered.y)));
    float aspect = uCardSize.x / max(0.001, uCardSize.y);
    vec2 halfExt = vec2(0.5 * aspect, 0.5);
    vec2 p = vec2(centered.x * aspect, centered.y);
    float radius = 0.075 * min(aspect, 1.0);

    float d = sdRoundRect(p, halfExt, radius);
    float aa = max(fwidth(d), 0.004);
    float cardMask = 1.0 - smoothstep(-aa, aa, d);

    // Soft ambient shadow slightly below card
    float dShadow = sdRoundRect(p - vec2(0.0, -0.020), halfExt * 0.99, radius * 1.15);
    float shadowAlpha = exp(-max(dShadow, 0.0) * 18.0) * mix(0.22, 0.44, uIsDark) * (1.0 - cardMask) * edgeFade;

    // Active tab luminous optical halo
    float auraAlpha = exp(-max(d, 0.0) * 22.0) * uGlow * 0.44 * (1.0 - cardMask) * edgeFade;

    if (cardMask <= 0.001 && shadowAlpha <= 0.002 && auraAlpha <= 0.002) {
        discard;
    }

    vec2 cardUv = centered + 0.5;
    vec3 cardCol = uSurface.rgb;

    // Header band occupies top 17% (Compose overlays crisp title/favicon/close right here)
    float headerLine = 0.83;
    float inHeader = smoothstep(headerLine - 0.008, headerLine + 0.008, cardUv.y);

    if (uHasAtlas > 0.5 && uThumbSlot >= -0.2) {
        int slot = int(floor(uThumbSlot + 0.5));
        int cols = max(1, int(uAtlasGrid.x));
        int rows = max(1, int(uAtlasGrid.y));
        int cx = slot % cols;
        int cy = slot / cols;
        // Map content area (0..0.83) smoothly into thumbnail UV (top-down flip)
        vec2 bodyUv = vec2(clamp(cardUv.x, 0.01, 0.99), clamp(1.0 - cardUv.y / headerLine, 0.01, 0.99));
        vec2 atlasUv = (vec2(float(cx), float(cy)) + bodyUv) / vec2(float(cols), float(rows));
        vec3 thumbCol = texture(uAtlasTex, atlasUv).rgb;
        cardCol = mix(thumbCol, mix(uSurface.rgb, uAccent.rgb, 0.14), inHeader);
    } else {
        // Architectural frosted optical placeholder when page has no snapshot yet
        vec3 tintSurface = mix(uSurface.rgb, uAccent.rgb, mix(0.10, 0.18, uIsDark));
        float grad = smoothstep(0.0, 1.0, cardUv.y);
        cardCol = mix(tintSurface, uSurface.rgb, grad * 0.65);

        // Minimal editorial skeleton bars inside body
        vec2 b = cardUv;
        float bar1 = smoothstep(0.012, 0.0, abs(b.y - 0.62) - 0.022) * step(0.10, b.x) * step(b.x, 0.66);
        float bar2 = smoothstep(0.012, 0.0, abs(b.y - 0.52) - 0.014) * step(0.10, b.x) * step(b.x, 0.86);
        float bar3 = smoothstep(0.012, 0.0, abs(b.y - 0.44) - 0.014) * step(0.10, b.x) * step(b.x, 0.78);
        float heroBox = step(0.10, b.x) * step(b.x, 0.90) * step(0.14, b.y) * step(b.y, 0.35);
        vec3 barCol = mix(uSurface.rgb, uAccent.rgb, mix(0.22, 0.34, uIsDark));
        cardCol = mix(cardCol, barCol, clamp((bar1 + bar2 * 0.7 + bar3 * 0.7) * 0.65 + heroBox * 0.32, 0.0, 0.75));
        cardCol = mix(cardCol, mix(uSurface.rgb, uAccent.rgb, 0.16), inHeader);
    }

    // Subtle frosted header gloss divider
    float divider = exp(-pow((cardUv.y - headerLine) / 0.004, 2.0)) * mix(0.10, 0.18, uIsDark);
    cardCol = mix(cardCol, mix(vec3(0.0), vec3(1.0), uIsDark), divider);

    // Directional Fresnel optical glass sheen responding to 3D normal + device tilt
    vec3 lightDir = normalize(vec3(-0.45 + uTilt.x * 0.5, 0.65 - uTilt.y * 0.4, 0.85));
    float ndl = clamp(dot(normalize(vNormal), lightDir), 0.0, 1.0);
    float diagSheen = pow(clamp(1.0 - length(cardUv - vec2(0.22 + uTilt.x * 0.12, 0.85)), 0.0, 1.0), 3.0);
    cardCol += vec3(1.0) * (diagSheen * 0.10 * ndl);

    // Crisp inner glass rim (top-left bright, bottom-right subtle)
    float rim = smoothstep(-0.016, -0.002, d) * cardMask;
    float rimGrad = clamp((1.0 - cardUv.x) * 0.5 + cardUv.y * 0.5, 0.0, 1.0);
    vec3 rimCol = mix(vec3(1.0), uAccent.rgb, uGlow * 0.65);
    float rimStrength = mix(mix(0.22, 0.62, rimGrad), 0.92, uGlow);
    cardCol = mix(cardCol, rimCol, rim * rimStrength * mix(0.55, 0.45, uIsDark));

    if (uHasGrain > 0.5) {
        float g = texture(uGrainTex, gl_FragCoord.xy / 128.0).r - 0.5;
        cardCol += vec3(g * 0.016);
    }

    vec3 outerCol = mix(vec3(0.0), uAccent.rgb, clamp(auraAlpha / max(0.001, shadowAlpha + auraAlpha), 0.0, 1.0));
    float outerAlpha = clamp(shadowAlpha + auraAlpha, 0.0, 1.0);
    vec3 finalCol = mix(outerCol, cardCol, cardMask);
    float finalAlpha = clamp(max(cardMask, outerAlpha) * uAlpha, 0.0, 1.0);
    fragColor = vec4(finalCol, finalAlpha);
}
)";

constexpr const char* kMoteVert = R"(#version 300 es
precision highp float;
layout(location = 0) in vec2 aPos;
layout(location = 1) in float aSize;
layout(location = 2) in vec4 aColor;
uniform float uAspect;
out vec4 vColor;
void main() {
    vColor = aColor;
    gl_Position = vec4(aPos.x / max(0.35, uAspect), aPos.y, 0.0, 1.0);
    gl_PointSize = aSize;
}
)";

constexpr const char* kMoteFrag = R"(#version 300 es
precision highp float;
in vec4 vColor;
out vec4 fragColor;
void main() {
    vec2 c = gl_PointCoord * 2.0 - 1.0;
    float r2 = dot(c, c);
    if (r2 > 1.0) discard;
    float a = exp(-r2 * 3.4) * vColor.a;
    fragColor = vec4(vColor.rgb, a);
}
)";

GLuint compileShader(GLenum type, const char* src) {
    GLuint s = glCreateShader(type);
    glShaderSource(s, 1, &src, nullptr);
    glCompileShader(s);
    GLint ok = 0;
    glGetShaderiv(s, GL_COMPILE_STATUS, &ok);
    if (!ok) {
        char log[512]{};
        glGetShaderInfoLog(s, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kTag, "Shader compile error: %s", log);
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
    GLint ok = 0;
    glGetProgramiv(prog, GL_LINK_STATUS, &ok);
    if (!ok) {
        char log[512]{};
        glGetProgramInfoLog(prog, sizeof(log), nullptr, log);
        __android_log_print(ANDROID_LOG_ERROR, kTag, "Program link error: %s", log);
        glDeleteProgram(prog);
        return 0;
    }
    return prog;
}

using Mat4 = std::array<float, 16>;

Mat4 mulMat4(const Mat4& a, const Mat4& b) {
    Mat4 r{};
    for (int col = 0; col < 4; ++col) {
        for (int row = 0; row < 4; ++row) {
            r[col * 4 + row] =
                a[0 * 4 + row] * b[col * 4 + 0] +
                a[1 * 4 + row] * b[col * 4 + 1] +
                a[2 * 4 + row] * b[col * 4 + 2] +
                a[3 * 4 + row] * b[col * 4 + 3];
        }
    }
    return r;
}

Mat4 perspectiveMat4(float fovRad, float aspect, float zNear, float zFar) {
    const float f = 1.0F / std::tan(fovRad * 0.5F);
    Mat4 m{};
    m[0] = f / std::max(0.35F, aspect);
    m[5] = f;
    m[10] = (zFar + zNear) / (zNear - zFar);
    m[11] = -1.0F;
    m[14] = (2.0F * zFar * zNear) / (zNear - zFar);
    return m;
}

Mat4 buildCardModel(const BrowserTabCard3D& c) {
    const float sx = c.width * c.scale * 1.24F;
    const float sy = c.height * c.scale * 1.24F;
    const float cx = std::cos(c.rotX), sxr = std::sin(c.rotX);
    const float cy = std::cos(c.rotY), syr = std::sin(c.rotY);
    const float cz = std::cos(c.rotZ), szr = std::sin(c.rotZ);

    // R = Rz * Ry * Rx
    const float r00 = cz * cy;
    const float r01 = cz * syr * sxr - szr * cx;
    const float r02 = cz * syr * cx + szr * sxr;
    const float r10 = szr * cy;
    const float r11 = szr * syr * sxr + cz * cx;
    const float r12 = szr * syr * cx - cz * sxr;
    const float r20 = -syr;
    const float r21 = cy * sxr;
    const float r22 = cy * cx;

    Mat4 m{};
    m[0] = r00 * sx; m[1] = r10 * sx; m[2] = r20 * sx; m[3] = 0.0F;
    m[4] = r01 * sy; m[5] = r11 * sy; m[6] = r21 * sy; m[7] = 0.0F;
    m[8] = r02;      m[9] = r12;      m[10] = r22;     m[11] = 0.0F;
    m[12] = c.x;     m[13] = c.y;     m[14] = c.z - 2.95F; m[15] = 1.0F;
    return m;
}

}  // namespace

GlBrowserStageRenderer::~GlBrowserStageRenderer() {
    destroy();
}

bool GlBrowserStageRenderer::ensureInitialized() {
    if (initialized_) return true;

    ambientProgram_ = linkProgram(kFullscreenVert, kAmbientFrag);
    cardProgram_ = linkProgram(kCardVert, kCardFrag);
    moteProgram_ = linkProgram(kMoteVert, kMoteFrag);
    if (!ambientProgram_ || !cardProgram_ || !moteProgram_) {
        destroy();
        return false;
    }

    glGenVertexArrays(1, &emptyVao_);

    const float quadVerts[] = {
        -0.5F, -0.5F, 0.0F, 0.0F,
         0.5F, -0.5F, 1.0F, 0.0F,
        -0.5F,  0.5F, 0.0F, 1.0F,
         0.5F,  0.5F, 1.0F, 1.0F,
    };
    glGenVertexArrays(1, &quadVao_);
    glGenBuffers(1, &quadVbo_);
    glBindVertexArray(quadVao_);
    glBindBuffer(GL_ARRAY_BUFFER, quadVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(quadVerts), quadVerts, GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), nullptr);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<const void*>(2 * sizeof(float)));

    glGenVertexArrays(1, &moteVao_);
    glGenBuffers(1, &moteVbo_);
    glBindVertexArray(moteVao_);
    glBindBuffer(GL_ARRAY_BUFFER, moteVbo_);
    glBufferData(GL_ARRAY_BUFFER, static_cast<GLsizeiptr>(BrowserStage3DScene::kMaxMotes * 7 * sizeof(float)), nullptr, GL_DYNAMIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 7 * sizeof(float), nullptr);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 1, GL_FLOAT, GL_FALSE, 7 * sizeof(float), reinterpret_cast<const void*>(2 * sizeof(float)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 4, GL_FLOAT, GL_FALSE, 7 * sizeof(float), reinterpret_cast<const void*>(3 * sizeof(float)));
    glBindVertexArray(0);

    ambResLoc_ = glGetUniformLocation(ambientProgram_, "uResolution");
    ambTimeLoc_ = glGetUniformLocation(ambientProgram_, "uTime");
    ambModeLoc_ = glGetUniformLocation(ambientProgram_, "uMode");
    ambIsDarkLoc_ = glGetUniformLocation(ambientProgram_, "uIsDark");
    ambIsGlassLoc_ = glGetUniformLocation(ambientProgram_, "uIsGlass");
    ambPrivacyLoc_ = glGetUniformLocation(ambientProgram_, "uPrivacy");
    ambTimeOfDayLoc_ = glGetUniformLocation(ambientProgram_, "uTimeOfDay");
    ambFocusPulseLoc_ = glGetUniformLocation(ambientProgram_, "uFocusPulse");
    ambTiltLoc_ = glGetUniformLocation(ambientProgram_, "uTilt");
    ambPrimaryLoc_ = glGetUniformLocation(ambientProgram_, "uPrimary");
    ambSecondaryLoc_ = glGetUniformLocation(ambientProgram_, "uSecondary");
    ambTertiaryLoc_ = glGetUniformLocation(ambientProgram_, "uTertiary");
    ambSurfaceLoc_ = glGetUniformLocation(ambientProgram_, "uSurface");
    ambRipplesLoc_ = glGetUniformLocation(ambientProgram_, "uRipples");
    ambHasGrainLoc_ = glGetUniformLocation(ambientProgram_, "uHasGrain");
    ambHasCausticLoc_ = glGetUniformLocation(ambientProgram_, "uHasCaustic");
    ambGrainTexLoc_ = glGetUniformLocation(ambientProgram_, "uGrainTex");
    ambCausticTexLoc_ = glGetUniformLocation(ambientProgram_, "uCausticTex");

    cardViewProjLoc_ = glGetUniformLocation(cardProgram_, "uViewProj");
    cardModelLoc_ = glGetUniformLocation(cardProgram_, "uModel");
    cardCardSizeLoc_ = glGetUniformLocation(cardProgram_, "uCardSize");
    cardAlphaLoc_ = glGetUniformLocation(cardProgram_, "uAlpha");
    cardGlowLoc_ = glGetUniformLocation(cardProgram_, "uGlow");
    cardThumbSlotLoc_ = glGetUniformLocation(cardProgram_, "uThumbSlot");
    cardAtlasGridLoc_ = glGetUniformLocation(cardProgram_, "uAtlasGrid");
    cardHasAtlasLoc_ = glGetUniformLocation(cardProgram_, "uHasAtlas");
    cardIsDarkLoc_ = glGetUniformLocation(cardProgram_, "uIsDark");
    cardAccentLoc_ = glGetUniformLocation(cardProgram_, "uAccent");
    cardSurfaceLoc_ = glGetUniformLocation(cardProgram_, "uSurface");
    cardTiltLoc_ = glGetUniformLocation(cardProgram_, "uTilt");
    cardAtlasTexLoc_ = glGetUniformLocation(cardProgram_, "uAtlasTex");
    cardGrainTexLoc_ = glGetUniformLocation(cardProgram_, "uGrainTex");
    cardHasGrainLoc_ = glGetUniformLocation(cardProgram_, "uHasGrain");

    moteAspectLoc_ = glGetUniformLocation(moteProgram_, "uAspect");

    initialized_ = true;
    return true;
}

void GlBrowserStageRenderer::uploadR8Texture(GLuint& tex, int w, int h, const std::uint8_t* data, bool repeat) {
    if (!tex) glGenTextures(1, &tex);
    glBindTexture(GL_TEXTURE_2D, tex);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_R8, w, h, 0, GL_RED, GL_UNSIGNED_BYTE, data);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    const GLint wrap = repeat ? GL_REPEAT : GL_CLAMP_TO_EDGE;
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, wrap);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, wrap);
    glBindTexture(GL_TEXTURE_2D, 0);
}

void GlBrowserStageRenderer::uploadRgbaTexture(GLuint& tex, int w, int h, const std::uint8_t* data) {
    if (!tex) glGenTextures(1, &tex);
    glBindTexture(GL_TEXTURE_2D, tex);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glBindTexture(GL_TEXTURE_2D, 0);
}

void GlBrowserStageRenderer::syncTextures(const BrowserStage3DScene& scene) {
    if (scene.grainRevision != uploadedGrainRev_ && !scene.grainR8.empty()) {
        uploadR8Texture(grainTex_, scene.grainWidth, scene.grainHeight, scene.grainR8.data(), true);
        uploadedGrainRev_ = scene.grainRevision;
    }
    if (scene.causticRevision != uploadedCausticRev_ && !scene.causticR8.empty()) {
        uploadR8Texture(causticTex_, scene.causticWidth, scene.causticHeight, scene.causticR8.data(), false);
        uploadedCausticRev_ = scene.causticRevision;
    }
    if (scene.thumbAtlasRevision != uploadedThumbRev_ && !scene.thumbAtlasRgba.empty()) {
        uploadRgbaTexture(thumbAtlasTex_, scene.thumbAtlasWidth, scene.thumbAtlasHeight, scene.thumbAtlasRgba.data());
        uploadedThumbRev_ = scene.thumbAtlasRevision;
    }
}

void GlBrowserStageRenderer::draw(const BrowserStage3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (width <= 0 || height <= 0) return;
    if (!ensureInitialized()) return;

    syncTextures(scene);

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);
    glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
    glClear(GL_COLOR_BUFFER_BIT);
    glDisable(GL_DEPTH_TEST);
    glEnable(GL_BLEND);
    glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

    // ── Pass 1: Fullscreen Optical Ambient Caustic Mesh ─────────────────
    glUseProgram(ambientProgram_);
    glUniform2f(ambResLoc_, static_cast<float>(width), static_cast<float>(height));
    glUniform1f(ambTimeLoc_, scene.time);
    glUniform1f(ambModeLoc_, scene.mode);
    glUniform1f(ambIsDarkLoc_, scene.isDarkTheme);
    glUniform1f(ambIsGlassLoc_, scene.isGlassTheme);
    glUniform1f(ambPrivacyLoc_, scene.privacyBlend);
    glUniform1f(ambTimeOfDayLoc_, scene.timeOfDay);
    glUniform1f(ambFocusPulseLoc_, scene.focusPulse);
    glUniform2f(ambTiltLoc_, scene.tiltX, scene.tiltY);
    glUniform4fv(ambPrimaryLoc_, 1, scene.primaryColor.data());
    glUniform4fv(ambSecondaryLoc_, 1, scene.secondaryColor.data());
    glUniform4fv(ambTertiaryLoc_, 1, scene.tertiaryColor.data());
    glUniform4fv(ambSurfaceLoc_, 1, scene.surfaceColor.data());

    float rippleBuf[BrowserStage3DScene::kMaxRipples * 4]{};
    for (std::size_t i = 0; i < BrowserStage3DScene::kMaxRipples; ++i) {
        rippleBuf[i * 4 + 0] = scene.ripples[i].x;
        rippleBuf[i * 4 + 1] = scene.ripples[i].y;
        rippleBuf[i * 4 + 2] = scene.ripples[i].age;
        rippleBuf[i * 4 + 3] = scene.ripples[i].strength;
    }
    glUniform4fv(ambRipplesLoc_, static_cast<GLsizei>(BrowserStage3DScene::kMaxRipples), rippleBuf);
    glUniform1f(ambHasGrainLoc_, grainTex_ ? 1.0F : 0.0F);
    glUniform1f(ambHasCausticLoc_, causticTex_ ? 1.0F : 0.0F);

    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, grainTex_);
    glUniform1i(ambGrainTexLoc_, 0);

    glActiveTexture(GL_TEXTURE1);
    glBindTexture(GL_TEXTURE_2D, causticTex_);
    glUniform1i(ambCausticTexLoc_, 1);

    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    // ── Pass 2: 3D Spatial Tab Deck Cards ───────────────────────────────
    if (scene.mode > 0.02F && !scene.cards.empty()) {
        const float aspect = static_cast<float>(width) / static_cast<float>(std::max(1, height));
        const Mat4 proj = perspectiveMat4(34.0F * 3.14159265F / 180.0F, aspect, 0.1F, 20.0F);

        // Sort back-to-front by depthZ for clean translucent glass alpha blending
        std::vector<std::size_t> order(scene.cards.size());
        for (std::size_t i = 0; i < order.size(); ++i) order[i] = i;
        std::sort(order.begin(), order.end(), [&](std::size_t a, std::size_t b) {
            return scene.cards[a].z < scene.cards[b].z;
        });

        glUseProgram(cardProgram_);
        glUniformMatrix4fv(cardViewProjLoc_, 1, GL_FALSE, proj.data());
        glUniform2f(cardAtlasGridLoc_, static_cast<float>(scene.thumbAtlasCols), static_cast<float>(scene.thumbAtlasRows));
        glUniform1f(cardHasAtlasLoc_, thumbAtlasTex_ ? 1.0F : 0.0F);
        glUniform1f(cardIsDarkLoc_, scene.isDarkTheme);
        glUniform4fv(cardSurfaceLoc_, 1, scene.surfaceColor.data());
        glUniform2f(cardTiltLoc_, scene.tiltX, scene.tiltY);
        glUniform1f(cardHasGrainLoc_, grainTex_ ? 1.0F : 0.0F);

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, thumbAtlasTex_);
        glUniform1i(cardAtlasTexLoc_, 0);

        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, grainTex_);
        glUniform1i(cardGrainTexLoc_, 1);

        glBindVertexArray(quadVao_);
        for (const std::size_t idx : order) {
            const auto& card = scene.cards[idx];
            const float a = card.alpha * scene.mode;
            if (a <= 0.01F) continue;
            const Mat4 model = buildCardModel(card);
            glUniformMatrix4fv(cardModelLoc_, 1, GL_FALSE, model.data());
            glUniform2f(cardCardSizeLoc_, card.width, card.height);
            glUniform1f(cardAlphaLoc_, a);
            glUniform1f(cardGlowLoc_, card.activeGlow);
            glUniform1f(cardThumbSlotLoc_, card.thumbSlot);
            glUniform4fv(cardAccentLoc_, 1, card.accentColor.data());
            glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        }
    }

    // ── Pass 3: Luminous Glass Dismissal Motes ──────────────────────────
    if (!scene.motes.empty()) {
        std::vector<float> buf;
        buf.reserve(scene.motes.size() * 7);
        for (const auto& m : scene.motes) {
            const float fade = std::clamp(m.life / std::max(0.01F, m.maxLife), 0.0F, 1.0F);
            buf.push_back(m.x);
            buf.push_back(m.y);
            buf.push_back(m.size * (0.6F + 0.5F * fade));
            buf.push_back(m.color[0]);
            buf.push_back(m.color[1]);
            buf.push_back(m.color[2]);
            buf.push_back(m.color[3] * fade * fade);
        }
        glUseProgram(moteProgram_);
        glUniform1f(moteAspectLoc_, static_cast<float>(width) / static_cast<float>(std::max(1, height)));
        glBindVertexArray(moteVao_);
        glBindBuffer(GL_ARRAY_BUFFER, moteVbo_);
        glBufferSubData(GL_ARRAY_BUFFER, 0, static_cast<GLsizeiptr>(buf.size() * sizeof(float)), buf.data());
        glDrawArrays(GL_POINTS, 0, static_cast<GLsizei>(scene.motes.size()));
    }

    glBindVertexArray(0);
    glUseProgram(0);
}

void GlBrowserStageRenderer::destroy() {
    if (ambientProgram_) { glDeleteProgram(ambientProgram_); ambientProgram_ = 0; }
    if (cardProgram_) { glDeleteProgram(cardProgram_); cardProgram_ = 0; }
    if (moteProgram_) { glDeleteProgram(moteProgram_); moteProgram_ = 0; }
    if (emptyVao_) { glDeleteVertexArrays(1, &emptyVao_); emptyVao_ = 0; }
    if (quadVao_) { glDeleteVertexArrays(1, &quadVao_); quadVao_ = 0; }
    if (quadVbo_) { glDeleteBuffers(1, &quadVbo_); quadVbo_ = 0; }
    if (moteVao_) { glDeleteVertexArrays(1, &moteVao_); moteVao_ = 0; }
    if (moteVbo_) { glDeleteBuffers(1, &moteVbo_); moteVbo_ = 0; }
    if (grainTex_) { glDeleteTextures(1, &grainTex_); grainTex_ = 0; }
    if (causticTex_) { glDeleteTextures(1, &causticTex_); causticTex_ = 0; }
    if (thumbAtlasTex_) { glDeleteTextures(1, &thumbAtlasTex_); thumbAtlasTex_ = 0; }
    uploadedGrainRev_ = 0;
    uploadedCausticRev_ = 0;
    uploadedThumbRev_ = 0;
    initialized_ = false;
}

}  // namespace onebox::android
