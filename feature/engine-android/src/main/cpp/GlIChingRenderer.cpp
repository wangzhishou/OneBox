#include "GlIChingRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cstddef>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxIChing3D";
constexpr float kDegToRad = 3.14159265358979323846F / 180.0F;
constexpr double kMaxRenderPixels = 1'500'000.0;
constexpr float kMinRenderScale = 0.45F;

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
out vec2 vNdc;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0) : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    vNdc = pos;
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

// ─── 1. 合一八卦案盘 + 6 段起卦进度弧 + 触地声波涟漪 + 柔和接触阴影 ──────────────

constexpr const char* kAltarFloorVert = R"(#version 300 es
precision highp float;
uniform mat4 uViewProj;
uniform vec4 uPlane; // x=floorY, y=halfExtent, z=time, w=isDark
out vec2 vWorldXZ;
void main() {
    vec2 uv = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 2.0 - 1.0;
    vec2 xz = uv * uPlane.y;
    vWorldXZ = xz;
    gl_Position = uViewProj * vec4(xz.x, uPlane.x, xz.y, 1.0);
}
)";

constexpr const char* kAltarFloorFrag = R"(#version 300 es
precision highp float;
in vec2 vWorldXZ;

uniform vec4 uPlane;       // x=floorY, y=halfExtent, z=time, w=isDark
uniform vec2 uProgress;    // x=completedLines(0..6), y=revealProgress(0..1)
uniform vec4 uPrimary;
uniform vec4 uTertiary;
uniform vec4 uOnSurface;
uniform vec4 uCoinShadow0; // x, z, radius, alpha
uniform vec4 uCoinShadow1;
uniform vec4 uCoinShadow2;
uniform vec3 uRipple0;     // x, z, ageSeconds
uniform vec3 uRipple1;
uniform vec3 uRipple2;

out vec4 fragColor;

float evalShadow(vec2 p, vec4 sh) {
    vec2 d = (p - sh.xy) / max(sh.z, 0.05);
    float d2 = dot(d, d);
    if (d2 > 1.0) return 0.0;
    float soft = exp(-d2 * 3.8) * 0.44 + exp(-d2 * 11.5) * 0.46;
    return soft * (1.0 - smoothstep(0.58, 1.0, d2)) * sh.w;
}

float evalRipple(vec2 p, vec3 rip) {
    if (rip.z < 0.0 || rip.z > 1.30) return 0.0;
    float t = rip.z / 1.30;
    float radius = 0.28 + t * 1.95;
    float dist = abs(length(p - rip.xy) - radius);
    float ring = exp(-dist * dist * 120.0);
    float fade = (1.0 - t) * (1.0 - t) * smoothstep(0.0, 0.06, t);
    return ring * fade;
}

void main() {
    vec2 p = vWorldXZ;
    float r = length(p);
    float isDark = uPlane.w;
    float time = uPlane.z;
    float completed = uProgress.x;
    float reveal = uProgress.y;

    // 1. 极克制八卦案盘刻环（浅色如素宣淡墨，深色如玄石微金）
    float outerFade = 1.0 - smoothstep(2.55, 3.35, r);
    float innerRing = 1.0 - smoothstep(0.008, 0.022, abs(r - 1.72));
    float outerRing = 1.0 - smoothstep(0.010, 0.026, abs(r - 2.38));

    // 八方位短刻度线
    float ang = atan(p.y, p.x); // -pi..pi
    float sector = abs(fract((ang + 0.392699) / 0.785398) - 0.5) * 0.785398;
    float tickArc = 1.0 - smoothstep(0.008, 0.018, sector * max(r, 0.2));
    float tickRad = smoothstep(2.14, 2.18, r) * (1.0 - smoothstep(2.33, 2.37, r));
    float ticks = tickArc * tickRad;

    float etchAlpha = (innerRing * 0.55 + outerRing * 0.80 + ticks * 0.90)
        * outerFade * mix(0.11, 0.16, isDark);
    vec3 etchCol = mix(uOnSurface.rgb, uPrimary.rgb, 0.32);

    // 2. 盘周 6 段起卦进度光弧（自正下方顺时针逐爻点亮）
    float normAng = fract((ang + 1.5707963) / 6.2831853); // 0..1
    float segF = normAng * 6.0;
    float segIdx = floor(segF);
    float segLocal = fract(segF);
    float segGap = smoothstep(0.035, 0.075, segLocal) * (1.0 - smoothstep(0.925, 0.965, segLocal));
    float arcBand = 1.0 - smoothstep(0.018, 0.042, abs(r - 2.06));
    float arcGlowBand = exp(-pow((r - 2.06) * 14.0, 2.0)) * 0.45;
    float litMask = (segIdx < completed - 0.5) ? 1.0 : 0.0;
    float slotMask = (completed > 0.5 || reveal > 0.01) ? 1.0 : 0.0;

    float pulse = 0.88 + 0.12 * sin(time * 2.6 + segIdx * 0.8);
    float revealBoost = 1.0 + reveal * 0.85;
    float progressAlpha = (arcBand * 0.85 + arcGlowBand) * segGap * litMask * pulse * revealBoost
        * mix(0.46, 0.68, isDark);
    float unlitSlotAlpha = arcBand * segGap * (1.0 - litMask) * slotMask * mix(0.07, 0.11, isDark);
    vec3 progressCol = mix(uPrimary.rgb, uTertiary.rgb, 0.25 + 0.35 * reveal);

    // 3. 触地声波涟漪 + 成卦总涟漪
    float ripSum = evalRipple(p, uRipple0) + evalRipple(p, uRipple1) + evalRipple(p, uRipple2);
    if (reveal > 0.01) {
        float revRadius = 0.40 + reveal * 2.55;
        float revDist = abs(r - revRadius);
        ripSum += exp(-revDist * revDist * 45.0) * (1.0 - reveal) * 1.15;
    }
    float ripAlpha = clamp(ripSum, 0.0, 1.0) * mix(0.28, 0.46, isDark);
    vec3 ripCol = mix(uPrimary.rgb, uTertiary.rgb, 0.48);

    // 4. 三枚铜钱接触阴影
    float sh0 = evalShadow(p, uCoinShadow0);
    float sh1 = evalShadow(p, uCoinShadow1);
    float sh2 = evalShadow(p, uCoinShadow2);
    float shadowAlpha = clamp(sh0 + sh1 + sh2, 0.0, 0.72);
    vec3 shadowCol = uOnSurface.rgb * vec3(0.18, 0.18, 0.24);

    // 预乘 Alpha 合成（案盘刻线 → 进度光弧 → 涟漪 → 接触阴影叠压）
    vec3 outRgb = etchCol * (etchAlpha + unlitSlotAlpha)
        + progressCol * progressAlpha
        + ripCol * ripAlpha;
    float outA = clamp(etchAlpha + unlitSlotAlpha + progressAlpha + ripAlpha, 0.0, 1.0);

    // 阴影叠在案盘之上，让铜钱投影真实压住底纹
    outRgb = outRgb * (1.0 - shadowAlpha) + shadowCol * shadowAlpha;
    outA = shadowAlpha + outA * (1.0 - shadowAlpha);

    if (outA < 0.002) discard;
    fragColor = vec4(clamp(outRgb, 0.0, 1.0), clamp(outA, 0.0, 1.0));
}
)";

// ─── 2. 纯代码 3D SDF PBR 缎面器物铜钱着色器（微砂法线 + Crevice AO + 正反分阶）─

constexpr const char* kCoinSdfFrag = R"(#version 300 es
precision highp float;

in vec2 vNdc;

uniform mat4 uViewProj;
uniform vec3 uCamPos;
uniform vec3 uCamForward;
uniform vec3 uCamRight;
uniform vec3 uCamUp;
uniform float uTanHalfFov;
uniform float uAspect;
uniform float uPixel;
uniform float uIsDark;

uniform vec3 uOrigin;
uniform mat3 uInvRot;       // 世界到铜钱局部空间的旋转逆矩阵
uniform vec4 uParams;       // x=scale, y=emblem(0..2), z=glowBoost, w=squash

uniform vec4 uPrimary;
uniform vec4 uPrimaryContainer;
uniform vec4 uOnPrimaryContainer;
uniform vec4 uSecondary;
uniform vec4 uSecondaryContainer;
uniform vec4 uOnSecondaryContainer;
uniform vec4 uTertiary;
uniform vec4 uTertiaryContainer;
uniform vec4 uOnTertiaryContainer;
uniform vec4 uSurfaceContainer;
uniform vec4 uOnSurface;

out vec4 fragColor;

vec3 toLinear(vec3 srgb) {
    return pow(max(srgb, vec3(0.0)), vec3(2.2));
}

vec3 toSrgb(vec3 lin) {
    return pow(max(lin, vec3(0.0)), vec3(1.0 / 2.2));
}

// 轻量 3D 哈希噪声：用于微米级铸铜/青瓷砂感法线扰动（零纹理体积）
float hash31(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float valueNoise3D(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash31(i + vec3(0.0, 0.0, 0.0));
    float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
    float nx00 = mix(n000, n100, f.x);
    float nx10 = mix(n010, n110, f.x);
    float nx01 = mix(n001, n101, f.x);
    float nx11 = mix(n011, n111, f.x);
    return mix(mix(nx00, nx10, f.y), mix(nx01, nx11, f.y), f.z);
}

float sdBox2D(vec2 p, vec2 b) {
    vec2 q = abs(p) - b;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0);
}

float sdSegment2D(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
    return length(pa - ba * h);
}

// 正面经卦浮雕高度（0..1）
float frontReliefMask(vec2 xz, int emblem) {
    float mask = 0.0;
    float ys[3] = float[3](0.41, 0.52, 0.63);
    // 乾(0): 1,1,1 | 坤(1): 0,0,0 | 离(2): 1,0,1
    bool isYang0 = (emblem != 1);
    bool isYang1 = (emblem == 0);
    bool isYang2 = (emblem != 1);
    bool lines[3] = bool[3](isYang0, isYang1, isYang2);

    vec2 p = vec2(abs(xz.x), abs(xz.y));
    for (int i = 0; i < 3; ++i) {
        float y = ys[i];
        float dBar;
        if (lines[i]) {
            dBar = sdSegment2D(p, vec2(0.0, y), vec2(0.24, y)) - 0.028;
        } else {
            dBar = sdSegment2D(p, vec2(0.068, y), vec2(0.24, y)) - 0.028;
        }
        mask = max(mask, 1.0 - smoothstep(-0.008, 0.012, dBar));
    }

    // 左右圆润星点（正面一眼辨认）
    float dDot = length(vec2(abs(xz.x) - 0.50, xz.y)) - 0.052;
    mask = max(mask, 1.0 - smoothstep(-0.008, 0.012, dDot));
    return mask;
}

// 背面轻盈水波云弧浮雕（0..1）
float backReliefMask(vec2 xz) {
    float r = length(xz);
    float ang = atan(xz.y, xz.x);
    float sector = abs(fract((ang + 0.785398) / 1.570796) - 0.5) * 1.570796;
    float arcMask = 1.0 - smoothstep(0.36, 0.48, sector);
    float ring1 = 1.0 - smoothstep(0.018, 0.036, abs(r - 0.45));
    float ring2 = 1.0 - smoothstep(0.018, 0.036, abs(r - 0.59));
    return max(ring1, ring2) * arcMask;
}

// 铜钱局部空间 SDF：返回 (distance, materialId, creviceAO)
vec3 mapCoinDetail(vec3 p) {
    float scale = uParams.x;
    float squash = uParams.w;
    vec3 q = p / max(scale, 0.1);
    q.xz /= (1.0 - squash * 0.45);
    q.y /= (1.0 + squash);

    float r = length(q.xz);
    float halfH = 0.122;
    float bevel = 0.044;

    // 1. 圆润倒角钱体（圆柱）
    vec2 cyl = abs(vec2(r, q.y)) - vec2(0.86 - bevel, halfH - bevel);
    float dBody = length(max(cyl, 0.0)) + min(max(cyl.x, cyl.y), 0.0) - bevel;

    // 2. 内凹钱面（保留宽润外郭与方孔内郭）
    float outerWall = smoothstep(0.74, 0.67, r);
    float innerWall = smoothstep(0.24, 0.30, max(abs(q.x), abs(q.z)));
    float inFace = outerWall * innerWall;
    float recess = 0.028 * inFace;

    // 3. 正反面微浮雕
    int emblem = int(uParams.y + 0.5);
    float frontM = (q.y > 0.0) ? frontReliefMask(q.xz, emblem) * inFace : 0.0;
    float backM = (q.y < 0.0) ? backReliefMask(q.xz) * inFace : 0.0;
    float relief = (frontM * 0.024 + backM * 0.017);

    float dSculpted = dBody + recess - relief;

    // 4. 真实穿透方孔（带轻微圆角倒角）
    float dHole2D = sdBox2D(q.xz, vec2(0.205)) - 0.024;
    float dCoin = max(dSculpted, -dHole2D);

    // 解析式 Crevice AO：凹槽边界、方孔内壁、浮雕根部自然压暗增强雕刻纵深
    float wallCrevice = 4.0 * outerWall * (1.0 - outerWall) + 4.0 * innerWall * (1.0 - innerWall);
    float reliefEdge = 4.0 * frontM * (1.0 - frontM) + 4.0 * backM * (1.0 - backM);
    float ao = 1.0 - clamp(wallCrevice * 0.22 + reliefEdge * 0.16, 0.0, 0.34);

    float matId = 0.0;
    if (-dHole2D > dSculpted - 0.014) {
        matId = 5.0; // 方孔内壁
        ao *= 0.72;
    } else if (frontM > 0.35 && q.y > 0.02) {
        matId = 3.0; // 正面浮雕
    } else if (backM > 0.35 && q.y < -0.02) {
        matId = 4.0; // 背面浮雕
    } else if (inFace > 0.45 && abs(q.y) > 0.03) {
        matId = (q.y > 0.0) ? 1.0 : 2.0; // 正/反面钱底
    }

    return vec3(dCoin * scale * 0.85, matId, ao);
}

vec3 calcNormal(vec3 p) {
    vec2 e = vec2(0.0028, -0.0028);
    return normalize(
        e.xyy * mapCoinDetail(p + e.xyy).x +
        e.yyx * mapCoinDetail(p + e.yyx).x +
        e.yxy * mapCoinDetail(p + e.yxy).x +
        e.xxx * mapCoinDetail(p + e.xxx).x
    );
}

// 简化 Cook-Torrance GGX 镜面反射项
float ggxSpec(vec3 N, vec3 V, vec3 L, float roughness) {
    vec3 H = normalize(V + L);
    float NdotH = max(dot(N, H), 0.0);
    float NdotV = max(dot(N, V), 0.001);
    float NdotL = max(dot(N, L), 0.001);
    float a = roughness * roughness;
    float a2 = a * a;
    float denom = NdotH * NdotH * (a2 - 1.0) + 1.0;
    float D = a2 / (3.14159265 * denom * denom + 0.0001);
    float k = (roughness + 1.0) * (roughness + 1.0) * 0.125;
    float Gv = NdotV / (NdotV * (1.0 - k) + k);
    float Gl = NdotL / (NdotL * (1.0 - k) + k);
    return (D * Gv * Gl) / (4.0 * NdotV * NdotL + 0.001);
}

void main() {
    vec3 rayDir = normalize(
        uCamForward +
        uCamRight * (vNdc.x * uAspect * uTanHalfFov) +
        uCamUp * (vNdc.y * uTanHalfFov)
    );

    vec3 roLocal = uInvRot * (uCamPos - uOrigin);
    vec3 rdLocal = normalize(uInvRot * rayDir);

    float boundR = 0.96 * uParams.x;
    float b = dot(roLocal, rdLocal);
    float c = dot(roLocal, roLocal) - boundR * boundR;
    float h = b * b - c;
    if (h < 0.0) discard;
    float sqrtH = sqrt(h);
    float tMin = max(0.05, -b - sqrtH);
    float tMax = -b + sqrtH;
    if (tMax < tMin) discard;

    float t = tMin;
    float matId = 0.0;
    float creviceAo = 1.0;
    bool hit = false;
    for (int i = 0; i < 44; ++i) {
        vec3 p = roLocal + rdLocal * t;
        vec3 res = mapCoinDetail(p);
        float d = res.x;
        matId = res.y;
        creviceAo = res.z;
        if (d < 0.0014) {
            hit = true;
            break;
        }
        t += max(d, 0.004);
        if (t > tMax) break;
    }
    if (!hit) discard;

    vec3 hitLocal = roLocal + rdLocal * t;
    vec3 nLocal = calcNormal(hitLocal);

    // 微米级铸造砂面法线扰动（钱面略细、背面略粗，消除光滑塑料感）
    vec3 grainCoord = hitLocal * 28.0;
    float g0 = valueNoise3D(grainCoord);
    float gx = valueNoise3D(grainCoord + vec3(0.35, 0.0, 0.0)) - g0;
    float gz = valueNoise3D(grainCoord + vec3(0.0, 0.0, 0.35)) - g0;
    float grainStrength = (matId > 1.5 && matId < 2.5) ? 0.032 : 0.020;
    nLocal = normalize(nLocal + vec3(gx, 0.0, gz) * grainStrength);

    mat3 rotToWorld = transpose(uInvRot);
    vec3 hitWorld = uOrigin + rotToWorld * hitLocal;
    vec3 N = normalize(rotToWorld * nLocal);
    vec3 V = normalize(uCamPos - hitWorld);

    vec4 clip = uViewProj * vec4(hitWorld, 1.0);
    gl_FragDepth = clamp((clip.z / clip.w) * 0.5 + 0.5, 0.0, 1.0);

    // 转换到线性空间做 PBR 混色，杜绝浅色发粉塑料感
    vec3 linPrimary = toLinear(uPrimary.rgb);
    vec3 linPrimaryCont = toLinear(uPrimaryContainer.rgb);
    vec3 linOnPrimaryCont = toLinear(uOnPrimaryContainer.rgb);
    vec3 linSecondary = toLinear(uSecondary.rgb);
    vec3 linSecondaryCont = toLinear(uSecondaryContainer.rgb);
    vec3 linOnSecondaryCont = toLinear(uOnSecondaryContainer.rgb);
    vec3 linTertiary = toLinear(uTertiary.rgb);
    vec3 linTertiaryCont = toLinear(uTertiaryContainer.rgb);
    vec3 linOnTertiaryCont = toLinear(uOnTertiaryContainer.rgb);
    vec3 linSurfaceCont = toLinear(uSurfaceContainer.rgb);
    vec3 linOnSurface = toLinear(uOnSurface.rgb);

    // 参考主列表卡片三色轮换：三枚铜钱分别取 Primary / Secondary / Tertiary 主题三色槽位
    int emblemIdx = int(uParams.y + 0.5);
    vec3 coinAccent = (emblemIdx == 0) ? linPrimary : ((emblemIdx == 1) ? linSecondary : linTertiary);
    vec3 coinBg = (emblemIdx == 0) ? linPrimaryCont : ((emblemIdx == 1) ? linSecondaryCont : linTertiaryCont);
    vec3 coinFg = (emblemIdx == 0) ? linOnPrimaryCont : ((emblemIdx == 1) ? linOnSecondaryCont : linOnTertiaryCont);

    // 温润器物基底：正面呈现各钱专属主题缎面釉色，背面压暗为哑光古铜包浆（一眼分清正反）
    vec3 warmGoldHint = vec3(0.76, 0.60, 0.34);
    vec3 patinaHint = vec3(0.30, 0.28, 0.25);

    vec3 rimCol = mix(mix(coinBg, coinAccent, uIsDark > 0.5 ? 0.46 : 0.34), warmGoldHint, 0.12);
    vec3 frontFaceCol = mix(mix(coinBg, coinAccent, uIsDark > 0.5 ? 0.24 : 0.16), warmGoldHint, 0.08);
    vec3 backFaceCol = mix(mix(coinBg * 0.50, coinAccent * 0.62, uIsDark > 0.5 ? 0.42 : 0.34), patinaHint, 0.30);
    vec3 frontGlyphCol = mix(coinFg, mix(coinAccent, warmGoldHint, 0.18), uIsDark > 0.5 ? 0.36 : 0.24);
    vec3 backGlyphCol = mix(coinFg, linOnSurface, 0.42);
    vec3 holeWallCol = mix(coinBg * 0.55, linOnSurface, uIsDark > 0.5 ? 0.34 : 0.48);

    vec3 albedo = rimCol;
    float roughness = 0.28;
    float metallic = 0.48;
    if (matId > 4.5) {
        albedo = holeWallCol;
        roughness = 0.62;
        metallic = 0.18;
    } else if (matId > 3.5) {
        albedo = backGlyphCol;
        roughness = 0.46;
        metallic = 0.30;
    } else if (matId > 2.5) {
        albedo = frontGlyphCol;
        roughness = 0.24;
        metallic = 0.62;
    } else if (matId > 1.5) {
        albedo = backFaceCol;
        roughness = 0.56;
        metallic = 0.22;
    } else if (matId > 0.5) {
        albedo = frontFaceCol;
        roughness = 0.32;
        metallic = 0.42;
    }

    // 柔和三点工作室布光
    vec3 keyDir = normalize(vec3(-0.36, 0.88, 0.46));
    vec3 fillDir = normalize(vec3(0.68, 0.36, 0.60));
    vec3 rimDir = normalize(vec3(0.12, 0.44, -0.88));

    float keyNdotL = max(dot(N, keyDir), 0.0);
    float fillNdotL = max(dot(N, fillDir), 0.0);
    float rimNdotL = max(dot(N, rimDir), 0.0);

    vec3 F0 = mix(vec3(0.04), albedo, metallic);
    float NdotV = max(dot(N, V), 0.0);
    vec3 F = F0 + (vec3(1.0) - F0) * pow(1.0 - NdotV, 5.0);
    vec3 kD = (vec3(1.0) - F) * (1.0 - metallic * 0.68);

    float specKey = ggxSpec(N, V, keyDir, roughness);
    float specFill = ggxSpec(N, V, fillDir, min(0.75, roughness + 0.18));

    // 半球环境漫反射 + 柔和环境高光
    float hemi = N.y * 0.5 + 0.5;
    vec3 skyAmb = mix(vec3(0.92, 0.94, 0.98), coinBg, 0.26);
    vec3 groundAmb = mix(linSurfaceCont, coinBg, 0.32) * (uIsDark > 0.5 ? 0.58 : 0.82);
    vec3 ambient = mix(groundAmb, skyAmb, hemi) * (uIsDark > 0.5 ? 0.46 : 0.58);

    vec3 keyCol = vec3(1.0, 0.98, 0.94) * 1.18;
    vec3 fillCol = mix(vec3(0.86, 0.91, 1.0), coinBg, 0.32) * 0.42;
    vec3 rimColLight = mix(vec3(0.95), coinAccent, 0.40) * 0.30;

    vec3 direct = (kD * albedo / 3.14159265 + F * specKey * 0.42) * keyCol * keyNdotL
        + (kD * albedo / 3.14159265 + F * specFill * 0.24) * fillCol * fillNdotL
        + (kD * albedo / 3.14159265) * rimColLight * rimNdotL;

    float fresnelRim = pow(1.0 - NdotV, 3.2);
    vec3 rimGlow = coinAccent * fresnelRim * (uIsDark > 0.5 ? 0.36 : 0.18);

    vec3 linColor = (albedo * ambient + direct * 2.35) * creviceAo + rimGlow;

    // 落桌/互动瞬间微光脉冲
    linColor += coinAccent * uParams.z * (0.12 + 0.24 * fresnelRim);

    // 柔和 Filmic 色调压缩 + sRGB 还原
    linColor = linColor / (linColor + vec3(0.55)) * 1.48;
    vec3 color = clamp(toSrgb(linColor), 0.0, 1.0);

    float edgeSoft = smoothstep(0.0, 0.16, NdotV);
    float alpha = mix(0.88, 1.0, edgeSoft);
    fragColor = vec4(color * alpha, alpha);
}
)";

// ─── 3. 主题星芒粒子着色器 ───────────────────────────────────────────────────

constexpr const char* kParticleVert = R"(#version 300 es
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
    float pulse = 0.80 + 0.20 * sin(uTime * 3.4 + aParams.z);
    gl_PointSize = clamp((aParams.x * uPixelScale / depth) * pulse, 2.5, 48.0);
    vColor = aColor;
    vBrightness = aParams.y * pulse;
    vShapeMode = aParams.w;
}
)";

constexpr const char* kParticleFrag = R"(#version 300 es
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
        shape = exp(-r * r * 7.5) + exp(-r * r * 2.2) * 0.45;
    } else {
        float core = exp(-r * r * 8.5);
        float spikeX = exp(-abs(p.y) * 10.0) * exp(-abs(p.x) * 2.6);
        float spikeY = exp(-abs(p.x) * 10.0) * exp(-abs(p.y) * 2.6);
        shape = core + (spikeX + spikeY) * 0.62;
    }
    float edgeFade = 1.0 - smoothstep(0.72, 1.0, r);
    float alpha = clamp(shape * edgeFade * vBrightness * mix(0.78, 1.0, uIsDark), 0.0, 1.0);
    vec3 col = mix(mix(vColor, vec3(1.0), 0.26), vColor * 1.32, uIsDark) + vec3(0.28) * exp(-r * r * 12.0);
    fragColor = vec4(clamp(col, 0.0, 1.0) * alpha, alpha);
}
)";

constexpr const char* kBlitFrag = R"(#version 300 es
precision mediump float;
in vec2 vNdc;
uniform sampler2D uTexture;
out vec4 fragColor;
void main() {
    fragColor = texture(uTexture, vNdc * 0.5 + 0.5);
}
)";

struct ScissorRect {
    int x = 0;
    int y = 0;
    int width = 0;
    int height = 0;
    bool visible = false;
};

std::array<float, 9> quatToInvMat3(const Quat& q) {
    const Quat n = q.normalized().conjugate();
    const float xx = n.x * n.x;
    const float yy = n.y * n.y;
    const float zz = n.z * n.z;
    const float xy = n.x * n.y;
    const float xz = n.x * n.z;
    const float yz = n.y * n.z;
    const float wx = n.w * n.x;
    const float wy = n.w * n.y;
    const float wz = n.w * n.z;
    return {
        1.0F - 2.0F * (yy + zz), 2.0F * (xy + wz),        2.0F * (xz - wy),
        2.0F * (xy - wz),        1.0F - 2.0F * (xx + zz), 2.0F * (yz + wx),
        2.0F * (xz + wy),        2.0F * (yz - wx),        1.0F - 2.0F * (xx + yy),
    };
}

ScissorRect computeCoinScissor(
    const IChingCoinDesc& coin,
    const Mat4& viewProj,
    int renderWidth,
    int renderHeight
) {
    const float r = 0.98F * std::max(coin.scale, 0.1F);
    float minX = 1e9F;
    float maxX = -1e9F;
    float minY = 1e9F;
    float maxY = -1e9F;
    for (int sx = -1; sx <= 1; sx += 2) {
        for (int sy = -1; sy <= 1; sy += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                const float wx = coin.position.x + static_cast<float>(sx) * r;
                const float wy = coin.position.y + static_cast<float>(sy) * r;
                const float wz = coin.position.z + static_cast<float>(sz) * r;
                const float cx = viewProj.m[0] * wx + viewProj.m[4] * wy + viewProj.m[8] * wz + viewProj.m[12];
                const float cy = viewProj.m[1] * wx + viewProj.m[5] * wy + viewProj.m[9] * wz + viewProj.m[13];
                const float cw = viewProj.m[3] * wx + viewProj.m[7] * wy + viewProj.m[11] * wz + viewProj.m[15];
                if (cw <= 0.05F) return {0, 0, renderWidth, renderHeight, true};
                minX = std::min(minX, cx / cw);
                maxX = std::max(maxX, cx / cw);
                minY = std::min(minY, cy / cw);
                maxY = std::max(maxY, cy / cw);
            }
        }
    }
    if (maxX < -1.0F || minX > 1.0F || maxY < -1.0F || minY > 1.0F) {
        return {0, 0, 0, 0, false};
    }
    const int pad = 4;
    const int x0 = std::clamp(static_cast<int>(std::floor((minX * 0.5F + 0.5F) * renderWidth)) - pad, 0, renderWidth);
    const int x1 = std::clamp(static_cast<int>(std::ceil((maxX * 0.5F + 0.5F) * renderWidth)) + pad, 0, renderWidth);
    const int y0 = std::clamp(static_cast<int>(std::floor((minY * 0.5F + 0.5F) * renderHeight)) - pad, 0, renderHeight);
    const int y1 = std::clamp(static_cast<int>(std::ceil((maxY * 0.5F + 0.5F) * renderHeight)) + pad, 0, renderHeight);
    if (x1 <= x0 || y1 <= y0) return {0, 0, 0, 0, false};
    return {x0, y0, x1 - x0, y1 - y0, true};
}

}  // namespace

GlIChingRenderer::~GlIChingRenderer() {
    destroy();
}

bool GlIChingRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    floorProgram_ = linkProgram(kAltarFloorVert, kAltarFloorFrag);
    coinProgram_ = linkProgram(kFullscreenVert, kCoinSdfFrag);
    particleProgram_ = linkProgram(kParticleVert, kParticleFrag);
    if (!floorProgram_ || !coinProgram_ || !particleProgram_) {
        destroy();
        initialized_ = true;
        ready_ = false;
        return false;
    }

    floorViewProjLoc_ = glGetUniformLocation(floorProgram_, "uViewProj");
    floorPlaneLoc_ = glGetUniformLocation(floorProgram_, "uPlane");
    floorProgressLoc_ = glGetUniformLocation(floorProgram_, "uProgress");
    floorPrimaryLoc_ = glGetUniformLocation(floorProgram_, "uPrimary");
    floorTertiaryLoc_ = glGetUniformLocation(floorProgram_, "uTertiary");
    floorOnSurfaceLoc_ = glGetUniformLocation(floorProgram_, "uOnSurface");
    floorCoinShadow0Loc_ = glGetUniformLocation(floorProgram_, "uCoinShadow0");
    floorCoinShadow1Loc_ = glGetUniformLocation(floorProgram_, "uCoinShadow1");
    floorCoinShadow2Loc_ = glGetUniformLocation(floorProgram_, "uCoinShadow2");
    floorRipple0Loc_ = glGetUniformLocation(floorProgram_, "uRipple0");
    floorRipple1Loc_ = glGetUniformLocation(floorProgram_, "uRipple1");
    floorRipple2Loc_ = glGetUniformLocation(floorProgram_, "uRipple2");

    coinViewProjLoc_ = glGetUniformLocation(coinProgram_, "uViewProj");
    coinCamPosLoc_ = glGetUniformLocation(coinProgram_, "uCamPos");
    coinCamForwardLoc_ = glGetUniformLocation(coinProgram_, "uCamForward");
    coinCamRightLoc_ = glGetUniformLocation(coinProgram_, "uCamRight");
    coinCamUpLoc_ = glGetUniformLocation(coinProgram_, "uCamUp");
    coinTanHalfFovLoc_ = glGetUniformLocation(coinProgram_, "uTanHalfFov");
    coinAspectLoc_ = glGetUniformLocation(coinProgram_, "uAspect");
    coinPixelLoc_ = glGetUniformLocation(coinProgram_, "uPixel");
    coinIsDarkLoc_ = glGetUniformLocation(coinProgram_, "uIsDark");
    coinOriginLoc_ = glGetUniformLocation(coinProgram_, "uOrigin");
    coinInvRotLoc_ = glGetUniformLocation(coinProgram_, "uInvRot");
    coinParamsLoc_ = glGetUniformLocation(coinProgram_, "uParams");
    coinPrimaryLoc_ = glGetUniformLocation(coinProgram_, "uPrimary");
    coinPrimaryContLoc_ = glGetUniformLocation(coinProgram_, "uPrimaryContainer");
    coinOnPrimaryContLoc_ = glGetUniformLocation(coinProgram_, "uOnPrimaryContainer");
    coinSecondaryLoc_ = glGetUniformLocation(coinProgram_, "uSecondary");
    coinSecondaryContLoc_ = glGetUniformLocation(coinProgram_, "uSecondaryContainer");
    coinOnSecondaryContLoc_ = glGetUniformLocation(coinProgram_, "uOnSecondaryContainer");
    coinTertiaryLoc_ = glGetUniformLocation(coinProgram_, "uTertiary");
    coinTertiaryContLoc_ = glGetUniformLocation(coinProgram_, "uTertiaryContainer");
    coinOnTertiaryContLoc_ = glGetUniformLocation(coinProgram_, "uOnTertiaryContainer");
    coinSurfaceContLoc_ = glGetUniformLocation(coinProgram_, "uSurfaceContainer");
    coinOnSurfaceLoc_ = glGetUniformLocation(coinProgram_, "uOnSurface");

    partViewProjLoc_ = glGetUniformLocation(particleProgram_, "uViewProj");
    partTimeLoc_ = glGetUniformLocation(particleProgram_, "uTime");
    partPixelScaleLoc_ = glGetUniformLocation(particleProgram_, "uPixelScale");
    partIsDarkLoc_ = glGetUniformLocation(particleProgram_, "uIsDark");

    glGenVertexArrays(1, &emptyVao_);
    glGenVertexArrays(1, &particleVao_);
    glGenBuffers(1, &particleVbo_);
    glBindVertexArray(particleVao_);
    glBindBuffer(GL_ARRAY_BUFFER, particleVbo_);
    constexpr GLsizei stride = static_cast<GLsizei>(sizeof(IChingParticle3D));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(offsetof(IChingParticle3D, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(offsetof(IChingParticle3D, r)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 4, GL_FLOAT, GL_FALSE, stride, reinterpret_cast<void*>(offsetof(IChingParticle3D, size)));
    glBindVertexArray(0);

    ready_ = true;
    return true;
}

bool GlIChingRenderer::ensureOffscreenTarget(int width, int height) {
    if (width <= 0 || height <= 0) return false;
    if (blitProgram_ == 0) {
        blitProgram_ = linkProgram(kFullscreenVert, kBlitFrag);
        if (blitProgram_ == 0) return false;
        blitTexLoc_ = glGetUniformLocation(blitProgram_, "uTexture");
    }
    if (offscreenFbo_ != 0 && offscreenWidth_ == width && offscreenHeight_ == height) return true;

    destroyOffscreenTarget();
    glGenTextures(1, &offscreenColorTex_);
    glBindTexture(GL_TEXTURE_2D, offscreenColorTex_);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glBindTexture(GL_TEXTURE_2D, 0);

    glGenRenderbuffers(1, &offscreenDepthRb_);
    glBindRenderbuffer(GL_RENDERBUFFER, offscreenDepthRb_);
    glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT24, width, height);
    glBindRenderbuffer(GL_RENDERBUFFER, 0);

    glGenFramebuffers(1, &offscreenFbo_);
    glBindFramebuffer(GL_FRAMEBUFFER, offscreenFbo_);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, offscreenColorTex_, 0);
    glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, offscreenDepthRb_);
    const GLenum status = glCheckFramebufferStatus(GL_FRAMEBUFFER);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    if (status != GL_FRAMEBUFFER_COMPLETE) {
        destroyOffscreenTarget();
        return false;
    }
    offscreenWidth_ = width;
    offscreenHeight_ = height;
    return true;
}

void GlIChingRenderer::destroyOffscreenTarget() {
    if (offscreenFbo_ != 0) glDeleteFramebuffers(1, &offscreenFbo_);
    if (offscreenColorTex_ != 0) glDeleteTextures(1, &offscreenColorTex_);
    if (offscreenDepthRb_ != 0) glDeleteRenderbuffers(1, &offscreenDepthRb_);
    offscreenFbo_ = 0;
    offscreenColorTex_ = 0;
    offscreenDepthRb_ = 0;
    offscreenWidth_ = 0;
    offscreenHeight_ = 0;
}

void GlIChingRenderer::uploadParticles(const IChing3DScene& scene) {
    if (scene.particlesRevision == uploadedParticlesRev_) return;
    uploadedParticlesRev_ = scene.particlesRevision;
    particleCount_ = static_cast<GLsizei>(scene.particles.size());
    if (scene.particles.empty()) return;
    glBindBuffer(GL_ARRAY_BUFFER, particleVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.particles.size() * sizeof(IChingParticle3D)),
        scene.particles.data(),
        GL_DYNAMIC_DRAW
    );
}

void GlIChingRenderer::draw(const IChing3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized()) return;

    const int safeWidth = std::max(1, width);
    const int safeHeight = std::max(1, height);
    int renderWidth = safeWidth;
    int renderHeight = safeHeight;
    bool useScaledTarget = false;

    const double totalPixels = static_cast<double>(safeWidth) * static_cast<double>(safeHeight);
    if (totalPixels > kMaxRenderPixels) {
        const float scale = std::clamp(
            static_cast<float>(std::sqrt(kMaxRenderPixels / totalPixels)),
            kMinRenderScale,
            1.0F
        );
        const int scaledW = std::max(1, static_cast<int>(std::lround(safeWidth * scale)));
        const int scaledH = std::max(1, static_cast<int>(std::lround(safeHeight * scale)));
        if ((scaledW < safeWidth || scaledH < safeHeight) && ensureOffscreenTarget(scaledW, scaledH)) {
            renderWidth = scaledW;
            renderHeight = scaledH;
            useScaledTarget = true;
        }
    } else if (offscreenFbo_ != 0) {
        destroyOffscreenTarget();
    }

    const GLuint targetFbo = useScaledTarget ? offscreenFbo_ : sceneFramebuffer;
    glBindFramebuffer(GL_FRAMEBUFFER, targetFbo);
    glViewport(0, 0, renderWidth, renderHeight);

    uploadParticles(scene);

    const float aspect = static_cast<float>(safeWidth) / static_cast<float>(safeHeight);
    const float tanHalfFov = std::tan(scene.fovDegrees * kDegToRad * 0.5F)
        * std::max(1.0F, 0.56F / std::max(aspect, 0.01F));
    const float fovRad = 2.0F * std::atan(tanHalfFov);
    const Mat4 proj = Mat4::perspective(fovRad, aspect, 0.15F, 50.0F);
    const Mat4 view = Mat4::lookAt(scene.cameraPos, scene.cameraTarget, scene.cameraUp);
    const Mat4 viewProj = proj * view;

    glDepthMask(GL_TRUE);
    if (useScaledTarget) {
        glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
    } else {
        glClear(GL_DEPTH_BUFFER_BIT);
    }
    glDisable(GL_CULL_FACE);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    // 1. 合一八卦案盘 + 6 段进度弧 + 触地涟漪 + 三枚接触阴影（单次 DrawCall）
    glDisable(GL_DEPTH_TEST);
    glUseProgram(floorProgram_);
    glUniformMatrix4fv(floorViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
    glUniform4f(floorPlaneLoc_, scene.floorY, 3.6F, scene.time, scene.isDarkTheme);
    glUniform2f(floorProgressLoc_, static_cast<float>(scene.completedLines), scene.revealProgress);
    glUniform4fv(floorPrimaryLoc_, 1, scene.primaryColor.data());
    glUniform4fv(floorTertiaryLoc_, 1, scene.tertiaryColor.data());
    glUniform4fv(floorOnSurfaceLoc_, 1, scene.onSurfaceColor.data());

    const GLint shadowLocs[3] = {floorCoinShadow0Loc_, floorCoinShadow1Loc_, floorCoinShadow2Loc_};
    const GLint rippleLocs[3] = {floorRipple0Loc_, floorRipple1Loc_, floorRipple2Loc_};
    for (std::uint32_t i = 0; i < IChing3DScene::kCoinCount; ++i) {
        const auto& c = scene.coins[i];
        const float heightAbove = std::max(0.0F, c.position.y - scene.floorY - 0.12F);
        const float airborne = std::clamp(heightAbove / 2.2F, 0.0F, 1.0F);
        glUniform4f(
            shadowLocs[i],
            c.position.x + 0.06F * heightAbove,
            c.position.z + 0.09F * heightAbove,
            c.scale * (1.06F + 0.40F * airborne),
            (1.0F - 0.62F * airborne) * (scene.isDarkTheme > 0.5F ? 0.54F : 0.32F)
        );
        glUniform3f(rippleLocs[i], scene.ripples[i][0], scene.ripples[i][1], scene.ripples[i][2]);
    }
    glBindVertexArray(emptyVao_);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);

    // 2. 三枚 3D SDF PBR 立体古钱（带 glScissor 裁剪与深度写入）
    glEnable(GL_DEPTH_TEST);
    glDepthFunc(GL_LEQUAL);
    glEnable(GL_SCISSOR_TEST);

    const Vec3 camFwd = (scene.cameraTarget - scene.cameraPos).normalized();
    const Vec3 camRight = camFwd.cross(scene.cameraUp).normalized();
    const Vec3 camUp = camRight.cross(camFwd).normalized();
    const float pixelScale = 2.0F * tanHalfFov / static_cast<float>(renderHeight);

    glUseProgram(coinProgram_);
    glUniformMatrix4fv(coinViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
    glUniform3f(coinCamPosLoc_, scene.cameraPos.x, scene.cameraPos.y, scene.cameraPos.z);
    glUniform3f(coinCamForwardLoc_, camFwd.x, camFwd.y, camFwd.z);
    glUniform3f(coinCamRightLoc_, camRight.x, camRight.y, camRight.z);
    glUniform3f(coinCamUpLoc_, camUp.x, camUp.y, camUp.z);
    glUniform1f(coinTanHalfFovLoc_, tanHalfFov);
    glUniform1f(coinAspectLoc_, aspect);
    glUniform1f(coinPixelLoc_, pixelScale);
    glUniform1f(coinIsDarkLoc_, scene.isDarkTheme);
    glUniform4fv(coinPrimaryLoc_, 1, scene.primaryColor.data());
    glUniform4fv(coinPrimaryContLoc_, 1, scene.primaryContainerColor.data());
    glUniform4fv(coinOnPrimaryContLoc_, 1, scene.onPrimaryContainerColor.data());
    glUniform4fv(coinSecondaryLoc_, 1, scene.secondaryColor.data());
    glUniform4fv(coinSecondaryContLoc_, 1, scene.secondaryContainerColor.data());
    glUniform4fv(coinOnSecondaryContLoc_, 1, scene.onSecondaryContainerColor.data());
    glUniform4fv(coinTertiaryLoc_, 1, scene.tertiaryColor.data());
    glUniform4fv(coinTertiaryContLoc_, 1, scene.tertiaryContainerColor.data());
    glUniform4fv(coinOnTertiaryContLoc_, 1, scene.onTertiaryContainerColor.data());
    glUniform4fv(coinSurfaceContLoc_, 1, scene.surfaceContainerColor.data());
    glUniform4fv(coinOnSurfaceLoc_, 1, scene.onSurfaceColor.data());

    glBindVertexArray(emptyVao_);
    for (std::uint32_t i = 0; i < IChing3DScene::kCoinCount; ++i) {
        const auto& c = scene.coins[i];
        const ScissorRect scissor = computeCoinScissor(c, viewProj, renderWidth, renderHeight);
        if (!scissor.visible) continue;
        glScissor(scissor.x, scissor.y, scissor.width, scissor.height);
        glUniform3f(coinOriginLoc_, c.position.x, c.position.y, c.position.z);
        const auto invRot = quatToInvMat3(c.orientation);
        glUniformMatrix3fv(coinInvRotLoc_, 1, GL_FALSE, invRot.data());
        glUniform4f(coinParamsLoc_, c.scale, static_cast<float>(c.emblemIndex), c.glowBoost, c.squash);
        glDrawArrays(GL_TRIANGLES, 0, 3);
    }
    glDisable(GL_SCISSOR_TEST);

    // 3. 落桌/互动星芒粒子
    glEnable(GL_DEPTH_TEST);
    glDepthMask(GL_FALSE);
    if (particleCount_ > 0) {
        glUseProgram(particleProgram_);
        glUniformMatrix4fv(partViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform1f(partTimeLoc_, scene.time);
        glUniform1f(partPixelScaleLoc_, static_cast<float>(std::min(renderWidth, renderHeight)) * 0.20F);
        glUniform1f(partIsDarkLoc_, scene.isDarkTheme);
        glBindVertexArray(particleVao_);
        glDrawArrays(GL_POINTS, 0, particleCount_);
    }

    // 4. 高分屏缩放回写
    if (useScaledTarget) {
        glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
        glViewport(0, 0, safeWidth, safeHeight);
        glDisable(GL_DEPTH_TEST);
        glDepthMask(GL_FALSE);
        glEnable(GL_BLEND);
        glBlendFuncSeparate(GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glUseProgram(blitProgram_);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, offscreenColorTex_);
        glUniform1i(blitTexLoc_, 0);
        glBindVertexArray(emptyVao_);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        glBindTexture(GL_TEXTURE_2D, 0);
    }

    glBindVertexArray(0);
    glDepthMask(GL_TRUE);
    glDisable(GL_DEPTH_TEST);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlIChingRenderer::destroy() {
    destroyOffscreenTarget();
    if (floorProgram_ != 0) glDeleteProgram(floorProgram_);
    if (coinProgram_ != 0) glDeleteProgram(coinProgram_);
    if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
    if (blitProgram_ != 0) glDeleteProgram(blitProgram_);
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    if (particleVbo_ != 0) glDeleteBuffers(1, &particleVbo_);
    if (particleVao_ != 0) glDeleteVertexArrays(1, &particleVao_);
    floorProgram_ = coinProgram_ = particleProgram_ = blitProgram_ = 0;
    emptyVao_ = particleVbo_ = particleVao_ = 0;
    particleCount_ = 0;
    uploadedParticlesRev_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
