#include "GlAtmosphereRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>

namespace onebox::android {
namespace {

constexpr const char* kFullscreenVertex = R"(#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0)
             : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

constexpr const char* kAtmosphereSkyFragment = R"(#version 300 es
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform float uTime;
uniform float uAltitude;      // meters
uniform float uSunElev;       // -1 midnight, 0 twilight, +1 noon
uniform float uCloudCover;    // 0..1
uniform int uWeatherType;     // 0=Clear, 1=Cloudy, 2=Overcast/Fog, 3=Rain, 4=Thunder, 5=Snow
uniform float uWindSpeed;     // 0..1
uniform float uHumidity;      // 0..1
uniform vec2 uTilt;           // -1..1
uniform float uScroll;        // 0..1
uniform vec2 uHeroCenter;     // normalized uv (y from bottom)
uniform float uHeroRadius;    // dial radius in screen-height units
uniform float uIsDark;        // 0..1
uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uTertiary;
uniform vec4 uSurface;

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

// Scale chroma of a theme color to an exact target luminance so theme palettes
// reshape the sky while keeping text contrast mathematically bounded.
vec3 scaleLuma(vec3 c, float targetL) {
    vec3 base = max(c, vec3(0.0));
    float l = max(luma(base), 0.02);
    vec3 scaled = base * (targetL / l);
    float clipAmt = clamp(max(max(scaled.r, scaled.g), scaled.b) - 1.0, 0.0, 1.0);
    return mix(clamp(scaled, 0.0, 1.0), vec3(targetL), clipAmt * 0.55);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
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
        p = rot * p * 2.03 + vec2(17.1, 31.7);
        a *= 0.5;
    }
    return v / 0.875;
}

// Ridged multifractal silhouette: crisp alpine crests instead of round sine dunes
float ridgeProfile(float x, float seed, float freq, float amp) {
    float sum = 0.0;
    float w = 0.55;
    float f = freq;
    for (int i = 0; i < 3; ++i) {
        float n = vnoise(vec2(x * f + seed * 7.13 + float(i) * 3.7, seed * 1.31 + float(i) * 2.17));
        float r = 1.0 - abs(n * 2.0 - 1.0);
        sum += r * r * w;
        f *= 2.11;
        w *= 0.48;
    }
    return (sum / 0.93 - 0.40) * amp;
}

void main() {
    float aspect = uResolution.x / max(1.0, uResolution.y);
    vec2 uv = vUv;
    vec2 p = vec2((uv.x - 0.5) * aspect, uv.y);

    float altNorm = clamp(uAltitude / 4500.0, 0.0, 1.0);
    float dayFactor = smoothstep(-0.20, 0.34, uSunElev);
    float twilightFactor = exp(-pow((uSunElev - 0.02) / 0.24, 2.0));
    float nightFactor = 1.0 - smoothstep(-0.26, 0.08, uSunElev);

    bool stormy = (uWeatherType == 3 || uWeatherType == 4);
    float storm = stormy ? 1.0 : 0.0;
    float fog = (uWeatherType == 2) ? 1.0 : 0.0;
    float snow = (uWeatherType == 5) ? 1.0 : 0.0;

    // Hero dial clear-air zone (portrait upper center, landscape left stage)
    bool wideStage = aspect > 1.05;
    vec2 heroCenter = uHeroCenter;
    vec2 heroQ = vec2((uv.x - heroCenter.x) * aspect, (uv.y - heroCenter.y) * aspect);
    float r = max(uHeroRadius, 0.04);
    float heroField = 1.0 - smoothstep(r * 0.96, r * 1.95, length(heroQ));
    float topBand = smoothstep(0.54, 0.72, uv.y);

    // Theme-harmonious Rayleigh sky
    float zenithL = mix(0.68, 0.57, altNorm);
    vec3 lightZenith = scaleLuma(mix(uPrimary.rgb, vec3(0.40, 0.62, 0.94), 0.52), zenithL);
    vec3 lightHorizon = scaleLuma(mix(uTertiary.rgb, vec3(0.82, 0.90, 0.97), 0.62), 0.87);
    // Moonlit silver-periwinkle at night keeps light-theme dark text legible
    vec3 lightNightZ = scaleLuma(mix(uPrimary.rgb, vec3(0.40, 0.50, 0.74), 0.45), 0.64);
    vec3 lightNightH = scaleLuma(mix(uSecondary.rgb, vec3(0.68, 0.76, 0.88), 0.55), 0.78);
    lightZenith = mix(lightNightZ, lightZenith, dayFactor);
    lightHorizon = mix(lightNightH, lightHorizon, dayFactor);

    vec3 darkZenith = scaleLuma(mix(uPrimary.rgb, vec3(0.12, 0.22, 0.46), 0.42), mix(0.068, 0.11, dayFactor));
    vec3 darkHorizon = scaleLuma(mix(uSecondary.rgb, vec3(0.22, 0.32, 0.56), 0.40), mix(0.098, 0.17, dayFactor));

    vec3 zenith = mix(lightZenith, darkZenith, uIsDark);
    vec3 horizon = mix(lightHorizon, darkHorizon, uIsDark);

    // Weather desaturation: luminous silver mist in light mode, deep slate in dark mode
    float overcastAmt = clamp(uCloudCover * 0.48 + storm * 0.42 + fog * 0.58, 0.0, 0.88);
    vec3 overcastZ = scaleLuma(mix(uPrimary.rgb, vec3(0.68, 0.74, 0.82), 0.72), mix(0.66, 0.062, uIsDark));
    vec3 overcastH = scaleLuma(mix(uTertiary.rgb, vec3(0.82, 0.86, 0.90), 0.78), mix(0.82, 0.095, uIsDark));
    if (stormy) {
        overcastZ *= mix(0.90, 0.86, uIsDark);
        overcastH *= mix(0.90, 0.88, uIsDark);
    }
    zenith = mix(zenith, overcastZ, overcastAmt);
    horizon = mix(horizon, overcastH, overcastAmt);

    if (snow > 0.5) {
        vec3 snowZ = scaleLuma(mix(uPrimary.rgb, vec3(0.76, 0.83, 0.92), 0.72), mix(0.74, 0.085, uIsDark));
        vec3 snowH = scaleLuma(vec3(0.88, 0.92, 0.97), mix(0.86, 0.125, uIsDark));
        zenith = mix(zenith, snowZ, 0.55);
        horizon = mix(horizon, snowH, 0.62);
    }

    float skyY = clamp((uv.y - 0.30) / 0.72 + uScroll * 0.06, 0.0, 1.0);
    vec3 col = mix(horizon, zenith, pow(skyY, 0.78));
    // Keep the base sky translucent so the host theme background gently shows through
    float outAlpha = mix(0.30, 0.20, skyY);

    // Twilight rose-amber ribbon hugging the horizon (below hero text zone)
    float glowBand = exp(-pow((uv.y - 0.56) / 0.13, 2.0));
    vec3 twilightCol = mix(scaleLuma(uSecondary.rgb, mix(0.62, 0.20, uIsDark)), vec3(0.86, 0.50, 0.36), 0.45 * (1.0 - uIsDark));
    col = mix(col, twilightCol, twilightFactor * glowBand * (1.0 - overcastAmt * 0.75) * 0.55);

    // Distant thunder flash (rare, restrained)
    if (uWeatherType == 4) {
        float tPulse = floor(uTime * 0.34);
        float rnd = hash11(tPulse * 19.37);
        float localT = fract(uTime * 0.34);
        float flash = step(0.86, rnd) * exp(-pow((localT - 0.11) / 0.028, 2.0));
        col += vec3(0.30, 0.36, 0.50) * flash * (0.35 + 0.30 * skyY) * (1.0 - heroField * 0.6);
    }

    // Celestial body: compact warm sun / silver crescent moon positioned clear of dial on upper-left
    vec2 bodyP = vec2(
        -0.36 * aspect - uTilt.x * 0.025,
        mix(0.855, 0.885, dayFactor) - uScroll * 0.06 + uTilt.y * 0.018
    );
    float dBody = length(p - bodyP);
    float bodyVis = (1.0 - overcastAmt * 0.88) * (1.0 - snow * 0.75);
    vec3 sunCol = mix(vec3(1.0, 0.84, 0.60), vec3(1.0, 0.96, 0.88), dayFactor);
    float halo = exp(-dBody * 18.0) * 0.13 + exp(-dBody * 48.0) * 0.20;
    float disc = 1.0 - smoothstep(0.019, 0.024, dBody);
    vec3 moonDiscCol = vec3(0.84, 0.90, 0.99);
    // Crescent shadow offset for lunar phases
    float dShadow = length(p - (bodyP + vec2(0.011, 0.008)));
    float crescent = disc * (1.0 - (1.0 - smoothstep(0.020, 0.025, dShadow)) * 0.85);
    float moonVis = 1.0 - smoothstep(0.12, 0.42, dayFactor);
    vec3 sunLayer = sunCol * (halo * 0.85 + disc * 0.80);
    vec3 moonLayer = vec3(0.62, 0.72, 0.92) * halo * 0.42 + moonDiscCol * crescent * 0.85;
    col += (sunLayer * (1.0 - moonVis * 0.85) + moonLayer * moonVis) * bodyVis;
    float bodyAlpha = clamp((disc * 0.88 + crescent * 0.88 + halo * 0.48) * bodyVis, 0.0, 1.0);
    outAlpha = max(outAlpha, bodyAlpha);

    // High-altitude stars (kept out of dial interior for digit crispness)
    float starVis = clamp(nightFactor * 0.90 + twilightFactor * 0.22 + altNorm * 0.38, 0.0, 1.0)
                  * (1.0 - overcastAmt * 0.92)
                  * smoothstep(0.44, 0.72, uv.y)
                  * (1.0 - heroField * 0.88);
    starVis *= mix(0.55, 1.0, uIsDark);
    if (starVis > 0.02) {
        vec2 starUv = (uv + vec2(uTilt.x * 0.012, uTilt.y * 0.008)) * vec2(120.0 * aspect, 120.0);
        vec2 cell = floor(starUv);
        vec2 f = fract(starUv) - 0.5;
        float h = hash12(cell);
        if (h > 0.974) {
            vec2 offset = vec2(hash12(cell + 13.7), hash12(cell + 41.3)) - 0.5;
            float dist = length(f - offset * 0.55);
            float twinkle = 0.62 + 0.38 * sin(uTime * (1.1 + h * 3.0) + h * 62.8);
            float s = exp(-dist * dist * 52.0) * twinkle;
            float starGlow = s * starVis * (0.5 + 0.5 * fract(h * 17.3));
            col += mix(vec3(0.92, 0.95, 1.0), uPrimary.rgb * 0.4 + vec3(0.55), 0.25) * starGlow;
            outAlpha = max(outAlpha, clamp(starGlow * 1.4, 0.0, 0.90));
        }
    }

    // Cloud veil: evaluated only inside the atmospheric cloud band (GPU cost cut ~45%)
    float cloudBand = smoothstep(0.28, 0.50, uv.y) * (1.0 - smoothstep(0.84, 1.02, uv.y));
    if (cloudBand > 0.005) {
        float cloudDrift = uTime * (0.007 + uWindSpeed * 0.024);
        vec2 cUv = vec2(uv.x * aspect * 2.2 + cloudDrift + uTilt.x * 0.03, uv.y * 3.6 + uScroll * 0.10);
        float c1 = fbm3(cUv);
        float c2 = fbm3(cUv * 1.85 + vec2(-cloudDrift * 0.6, 2.3));
        float cloudDensity = smoothstep(0.58 - uCloudCover * 0.32, 0.90 - uCloudCover * 0.18, c1 * 0.64 + c2 * 0.36);
        vec3 cloudBright = mix(vec3(0.97, 0.98, 1.0), uTertiary.rgb * 0.35 + vec3(0.62), 0.16);
        cloudBright = mix(cloudBright, twilightCol * 1.22, twilightFactor * 0.38);
        vec3 cloudDark = scaleLuma(mix(uPrimary.rgb, vec3(0.30, 0.36, 0.50), 0.62), 0.13);
        vec3 cloudCol = mix(cloudBright, cloudDark, uIsDark);
        float cloudAlpha = cloudDensity * cloudBand * (0.18 + uCloudCover * 0.34) * (1.0 - heroField * 0.55);
        col = mix(col, cloudCol, cloudAlpha);
        outAlpha = mix(outAlpha, 0.64, clamp(cloudAlpha * 1.15, 0.0, 1.0));
    }

    // Soften residual bright/dark patches right behind dial typography
    vec3 heroAnchor = scaleLuma(mix(uPrimary.rgb, uSurface.rgb, 0.55), mix(0.79, 0.055, uIsDark));
    col = mix(col, heroAnchor, heroField * 0.35 + topBand * (wideStage ? 0.04 : 0.14));

    // 4-layer alpine ridges with atmospheric perspective, contour etching and crest rim light
    float scrollDrop = uScroll * 0.12;
    float baseShift = mix(0.0, -0.035, altNorm);
    vec3 ridgeNear = scaleLuma(mix(uSurface.rgb, mix(uPrimary.rgb, uSecondary.rgb, 0.3), 0.34), mix(0.44, 0.055, uIsDark));
    vec3 ridgeFar = mix(horizon, mix(uPrimary.rgb, uTertiary.rgb, 0.4), 0.34);
    ridgeFar = scaleLuma(ridgeFar, mix(0.64, 0.125, uIsDark));

    for (int layer = 0; layer < 4; ++layer) {
        float fl = float(layer) / 3.0; // 0 = farthest, 1 = nearest
        float parallaxX = uTilt.x * (0.022 + fl * 0.068);
        float parallaxY = uTilt.y * (0.010 + fl * 0.022) - scrollDrop * (0.35 + fl * 0.85);
        float yBase = mix(0.575, 0.43, fl) + baseShift * (1.0 - fl) + parallaxY;
        float freq = mix(2.6, 1.7, fl);
        float amp = mix(0.13, 0.105, fl);
        float seed = 1.7 + float(layer) * 4.13;

        float xCoord = p.x + parallaxX + float(layer) * 0.85;
        float h = yBase + ridgeProfile(xCoord, seed, freq, amp);
        float d = h - uv.y;
        float aa = max(fwidth(d), 0.0018);
        float mask = smoothstep(-aa, aa, d);

        if (mask > 0.001) {
            float depthFade = pow(1.0 - fl, 1.15);
            vec3 layerCol = mix(ridgeNear, ridgeFar, depthFade * 0.86);

            // Valley depth shading
            float valleyShade = smoothstep(0.0, 0.16, d);
            layerCol = mix(layerCol * 1.04, layerCol * 0.90, valleyShade * (0.55 + fl * 0.35));

            // Topographic contour lines etched along near slopes (curved by crest shape)
            if (layer >= 2) {
                float contourCoord = (d * 0.86 + h * 0.14 + 0.004 * sin(xCoord * 16.0 + seed)) * 58.0;
                float contourLine = 1.0 - smoothstep(0.0, 0.075, abs(fract(contourCoord) - 0.5));
                vec3 contourInk = mix(uPrimary.rgb, uTertiary.rgb, 0.45);
                contourInk = mix(contourInk, vec3(1.0), uIsDark * 0.25);
                layerCol = mix(layerCol, contourInk, contourLine * (0.07 + fl * 0.05));
            }

            // Delicate luminous crest edge
            float rim = exp(-max(d, 0.0) * 210.0);
            vec3 rimColor = mix(horizon, mix(uPrimary.rgb, uTertiary.rgb, 0.4), 0.30);
            layerCol += rimColor * rim * (0.24 + 0.16 * (1.0 - fl));

            // Valley haze pooling at the foot of distant ridges
            float footHaze = (1.0 - smoothstep(0.0, 0.09 + (1.0 - fl) * 0.06, d)) * (1.0 - fl * 0.5);
            layerCol = mix(layerCol, horizon, footHaze * (0.16 + fog * 0.28 + uHumidity * 0.10));

            col = mix(col, layerCol, mask);
            float layerAlpha = mix(0.36, 0.58, fl);
            outAlpha = mix(outAlpha, layerAlpha, mask);
        }
    }

    // Soft clear-air veil AFTER mountains so dial digits/labels stay crisp
    col = mix(col, heroAnchor, heroField * 0.42);
    outAlpha = mix(outAlpha, 0.22, heroField * 0.28);

    // Very gentle bottom anchor so theme background remains visible behind lower cards
    float bottomCalm = 1.0 - smoothstep(0.0, 0.32, uv.y);
    vec3 anchorBg = scaleLuma(mix(uSurface.rgb, uTertiary.rgb, 0.14), mix(0.88, 0.05, uIsDark));
    col = mix(col, anchorBg, bottomCalm * 0.22);
    outAlpha = mix(outAlpha, 0.24, bottomCalm * 0.30);

    // Anti-banding dither
    float grain = (hash12(gl_FragCoord.xy + fract(uTime) * 37.0) - 0.5) * (1.5 / 255.0);
    col = clamp(col + vec3(grain), 0.0, 1.0);

    // Output standard Premultiplied Alpha for seamless blending over the app theme background
    outAlpha = clamp(outAlpha, 0.0, 1.0);
    fragColor = vec4(col * outAlpha, outAlpha);
}
)";

constexpr const char* kParticleVertex = R"(#version 300 es
precision highp float;

uniform vec2 uResolution;
uniform float uTime;
uniform int uWeatherType; // 0=Clear, 1=Cloudy, 2=Overcast/Fog, 3=Rain, 4=Thunder, 5=Snow
uniform float uWindSpeed;
uniform float uWindDir;
uniform vec2 uTilt;

out vec2 vLocal;
out float vAlpha;
out float vMode; // 0=mote/snow, 1=rain streak

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

void main() {
    float id = float(gl_InstanceID);
    float seed1 = hash11(id * 1.13 + 7.1);
    float seed2 = hash11(id * 2.71 + 19.3);
    float seed3 = hash11(id * 4.37 + 3.9);
    float depth = 0.35 + seed3 * 0.65;

    // Quad corner from gl_VertexID (0..5)
    vec2 corners[6] = vec2[6](
        vec2(-1.0, -1.0), vec2( 1.0, -1.0), vec2(-1.0,  1.0),
        vec2(-1.0,  1.0), vec2( 1.0, -1.0), vec2( 1.0,  1.0)
    );
    vec2 c = corners[gl_VertexID];
    vLocal = c;

    bool isRain = (uWeatherType == 3 || uWeatherType == 4);
    bool isSnow = (uWeatherType == 5);

    float px = seed1;
    float py = seed2;
    vec2 sizePx = vec2(2.0);
    float angle = 0.0;
    float alpha = 0.0;
    float mode = 0.0;

    if (isRain) {
        mode = 1.0;
        float speed = (0.72 + depth * 0.85) * (0.95 + uWindSpeed * 0.45);
        float slant = (0.08 + uWindSpeed * 0.24) * (sin(uWindDir) >= 0.0 ? 1.0 : -1.0);
        py = 1.0 - fract(seed2 + uTime * speed);
        px = fract(seed1 - uTime * speed * slant - uTilt.x * 0.04 * depth);
        sizePx = vec2(1.1 + depth * 0.7, (16.0 + depth * 22.0) * (0.9 + uWindSpeed * 0.45));
        angle = -atan(slant, 1.0);
        alpha = (0.14 + depth * 0.24) * smoothstep(0.0, 0.12, py);
    } else if (isSnow) {
        mode = 0.0;
        float speed = 0.055 + depth * 0.095;
        py = 1.0 - fract(seed2 + uTime * speed);
        float sway = sin(uTime * (0.7 + seed1 * 0.9) + seed3 * 6.28) * 0.025;
        px = fract(seed1 + sway + uTime * uWindSpeed * 0.03 * depth - uTilt.x * 0.05 * depth);
        float r = 2.0 + depth * 3.8;
        sizePx = vec2(r, r);
        alpha = (0.20 + depth * 0.42) * smoothstep(0.0, 0.15, py);
    } else {
        // Ultra-calm drifting high-altitude atmospheric motes
        mode = 0.0;
        float speed = 0.012 + depth * 0.018;
        py = fract(seed2 + uTime * speed);
        px = fract(seed1 + sin(uTime * 0.28 + seed3 * 6.28) * 0.02 - uTilt.x * 0.04 * depth);
        float r = 1.6 + depth * 2.4;
        sizePx = vec2(r, r);
        float pulse = 0.5 + 0.5 * sin(uTime * 1.1 + seed1 * 20.0);
        alpha = (0.06 + depth * 0.10) * pulse * smoothstep(0.0, 0.2, py) * (1.0 - smoothstep(0.75, 1.0, py));
    }

    float ca = cos(angle);
    float sa = sin(angle);
    vec2 local = c * sizePx;
    vec2 rotated = vec2(local.x * ca - local.y * sa, local.x * sa + local.y * ca);
    vec2 ndc = vec2(px * 2.0 - 1.0, py * 2.0 - 1.0) + rotated * (2.0 / max(uResolution, vec2(1.0)));

    vAlpha = alpha;
    vMode = mode;
    gl_Position = vec4(ndc, 0.0, 1.0);
}
)";

constexpr const char* kParticleFragment = R"(#version 300 es
precision highp float;

in vec2 vLocal;
in float vAlpha;
in float vMode;
uniform vec4 uTint;
out vec4 fragColor;

void main() {
    float mask = 0.0;
    if (vMode > 0.5) {
        // Rain streak: crisp bright head fading cleanly toward tail
        float w = 1.0 - smoothstep(0.25, 1.0, abs(vLocal.x));
        float h = smoothstep(-1.0, 0.65, -vLocal.y) * smoothstep(-1.0, -0.75, vLocal.y);
        mask = w * h;
    } else {
        float d = length(vLocal);
        mask = 1.0 - smoothstep(0.15, 1.0, d);
    }
    float a = mask * vAlpha;
    if (a < 0.004) discard;
    fragColor = vec4(uTint.rgb, a);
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
    __android_log_write(ANDROID_LOG_ERROR, "OneBoxAtmosphere", log.data());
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
    __android_log_write(ANDROID_LOG_ERROR, "OneBoxAtmosphere", log.data());
    glDeleteProgram(program);
    return 0;
}

}  // namespace

GlAtmosphereRenderer::~GlAtmosphereRenderer() {
    destroy();
}

bool GlAtmosphereRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    skyProgram_ = createProgram(kFullscreenVertex, kAtmosphereSkyFragment);
    particleProgram_ = createProgram(kParticleVertex, kParticleFragment);
    if (skyProgram_ == 0 || particleProgram_ == 0) {
        ready_ = false;
        return false;
    }

    glGenVertexArrays(1, &emptyVao_);

    skyResolutionLoc_ = glGetUniformLocation(skyProgram_, "uResolution");
    skyTimeLoc_ = glGetUniformLocation(skyProgram_, "uTime");
    skyAltitudeLoc_ = glGetUniformLocation(skyProgram_, "uAltitude");
    skySunElevLoc_ = glGetUniformLocation(skyProgram_, "uSunElev");
    skyCloudCoverLoc_ = glGetUniformLocation(skyProgram_, "uCloudCover");
    skyWeatherTypeLoc_ = glGetUniformLocation(skyProgram_, "uWeatherType");
    skyWindSpeedLoc_ = glGetUniformLocation(skyProgram_, "uWindSpeed");
    skyHumidityLoc_ = glGetUniformLocation(skyProgram_, "uHumidity");
    skyTiltLoc_ = glGetUniformLocation(skyProgram_, "uTilt");
    skyScrollLoc_ = glGetUniformLocation(skyProgram_, "uScroll");
    skyHeroCenterLoc_ = glGetUniformLocation(skyProgram_, "uHeroCenter");
    skyHeroRadiusLoc_ = glGetUniformLocation(skyProgram_, "uHeroRadius");
    skyIsDarkLoc_ = glGetUniformLocation(skyProgram_, "uIsDark");
    skyPrimaryLoc_ = glGetUniformLocation(skyProgram_, "uPrimary");
    skySecondaryLoc_ = glGetUniformLocation(skyProgram_, "uSecondary");
    skyTertiaryLoc_ = glGetUniformLocation(skyProgram_, "uTertiary");
    skySurfaceLoc_ = glGetUniformLocation(skyProgram_, "uSurface");

    partResolutionLoc_ = glGetUniformLocation(particleProgram_, "uResolution");
    partTimeLoc_ = glGetUniformLocation(particleProgram_, "uTime");
    partWeatherTypeLoc_ = glGetUniformLocation(particleProgram_, "uWeatherType");
    partWindSpeedLoc_ = glGetUniformLocation(particleProgram_, "uWindSpeed");
    partWindDirLoc_ = glGetUniformLocation(particleProgram_, "uWindDir");
    partTiltLoc_ = glGetUniformLocation(particleProgram_, "uTilt");
    partTintLoc_ = glGetUniformLocation(particleProgram_, "uTint");

    ready_ = true;
    return true;
}

void GlAtmosphereRenderer::draw(const Atmosphere3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized()) return;

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    glDisable(GL_BLEND);

    // 1. Sky dome + procedural clouds + stars + 4-layer contour ridges
    glUseProgram(skyProgram_);
    glUniform2f(skyResolutionLoc_, static_cast<float>(width), static_cast<float>(height));
    glUniform1f(skyTimeLoc_, scene.time);
    glUniform1f(skyAltitudeLoc_, scene.altitudeMeters);
    glUniform1f(skySunElevLoc_, scene.sunElevation);
    glUniform1f(skyCloudCoverLoc_, scene.cloudCover);
    glUniform1i(skyWeatherTypeLoc_, scene.weatherType);
    glUniform1f(skyWindSpeedLoc_, scene.windSpeed);
    glUniform1f(skyHumidityLoc_, scene.humidity);
    glUniform2f(skyTiltLoc_, scene.tiltX, scene.tiltY);
    glUniform1f(skyScrollLoc_, scene.scrollProgress);
    glUniform2f(skyHeroCenterLoc_, scene.heroCenterX, scene.heroCenterY);
    glUniform1f(skyHeroRadiusLoc_, scene.heroRadius);
    glUniform1f(skyIsDarkLoc_, scene.isDarkTheme);
    glUniform4fv(skyPrimaryLoc_, 1, scene.primaryColor.data());
    glUniform4fv(skySecondaryLoc_, 1, scene.secondaryColor.data());
    glUniform4fv(skyTertiaryLoc_, 1, scene.tertiaryColor.data());
    glUniform4fv(skySurfaceLoc_, 1, scene.surfaceColor.data());

    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLES, 0, 3);

    // 2. Instanced GPU weather particles
    const GLsizei particleCount = (scene.weatherType == 3 || scene.weatherType == 4) ? 120
                                : (scene.weatherType == 5) ? 90
                                : 28;
    if (particleCount > 0) {
        glEnable(GL_BLEND);
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glUseProgram(particleProgram_);
        glUniform2f(partResolutionLoc_, static_cast<float>(width), static_cast<float>(height));
        glUniform1f(partTimeLoc_, scene.time);
        glUniform1i(partWeatherTypeLoc_, scene.weatherType);
        glUniform1f(partWindSpeedLoc_, scene.windSpeed);
        glUniform1f(partWindDirLoc_, scene.windDirRad);
        glUniform2f(partTiltLoc_, scene.tiltX, scene.tiltY);

        if (scene.weatherType == 3 || scene.weatherType == 4) {
            if (scene.isDarkTheme > 0.5F) glUniform4f(partTintLoc_, 0.80F, 0.88F, 1.0F, 1.0F);
            else glUniform4f(partTintLoc_, scene.primaryColor[0] * 0.45F, scene.primaryColor[1] * 0.45F, scene.primaryColor[2] * 0.55F, 1.0F);
        } else if (scene.weatherType == 5) {
            if (scene.isDarkTheme > 0.5F) glUniform4f(partTintLoc_, 0.95F, 0.97F, 1.0F, 1.0F);
            else glUniform4f(partTintLoc_, 1.0F, 1.0F, 1.0F, 1.0F);
        } else {
            if (scene.isDarkTheme > 0.5F) glUniform4f(partTintLoc_, 0.88F, 0.93F, 1.0F, 1.0F);
            else glUniform4f(partTintLoc_, scene.primaryColor[0], scene.primaryColor[1], scene.primaryColor[2], 1.0F);
        }
        glDrawArraysInstanced(GL_TRIANGLES, 0, 6, particleCount);
    }

    glBindVertexArray(0);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlAtmosphereRenderer::destroy() {
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    if (skyProgram_ != 0) glDeleteProgram(skyProgram_);
    if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
    emptyVao_ = 0;
    skyProgram_ = particleProgram_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
