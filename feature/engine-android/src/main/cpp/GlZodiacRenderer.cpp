#include "GlZodiacRenderer.hpp"

#include <android/log.h>

#include <algorithm>
#include <cmath>
#include <cstddef>

#include "onebox/math/Math3D.hpp"

namespace onebox::android {
namespace {

constexpr const char* kLogTag = "OneBoxZodiac3D";
constexpr float kDegToRad = 3.14159265358979323846F / 180.0F;

GLuint compileShader(GLenum type, const char* source) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &source, nullptr);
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

// ─── 1. 干支浑天罗盘 3D 实体着色器 ────────────────────────────────────────────

constexpr const char* kZodiacMeshVertex = R"(#version 300 es
precision highp float;

layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec3 aColor;
layout(location=3) in vec3 aMat; // x = roughness, y = emissive, z = rimStrength

uniform mat4 uViewProj;

out vec3 vWorldPos;
out vec3 vNormal;
out vec3 vBaseColor;
out float vRoughness;
out float vEmissive;
out float vRimStrength;

void main() {
    vWorldPos = aPos;
    vNormal = normalize(aNormal);
    vBaseColor = aColor;
    vRoughness = aMat.x;
    vEmissive = aMat.y;
    vRimStrength = aMat.z;
    gl_Position = uViewProj * vec4(aPos, 1.0);
}
)";

constexpr const char* kZodiacMeshFragment = R"(#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec3 vBaseColor;
in float vRoughness;
in float vEmissive;
in float vRimStrength;

uniform vec3 uCameraPos;
uniform float uTime;
uniform float uIsDark;
uniform vec4 uKeyLightColor;
uniform vec4 uRimLightColor;
uniform vec4 uAmbientTint;
uniform vec4 uShadowTint;
uniform vec2 uContact; // x = half spacing, y = lift

out vec4 fragColor;

void main() {
    vec3 N = normalize(vNormal);
    if (!gl_FrontFacing) N = -N;
    vec3 V = normalize(uCameraPos - vWorldPos);

    vec3 L1 = normalize(vec3(0.45, 0.85, 0.55));
    vec3 L2 = normalize(vec3(-0.72, 0.32, 0.42));

    float NdotL1 = dot(N, L1);
    float wrapDiffuse = clamp((NdotL1 + 0.45) / 1.45, 0.0, 1.0);
    float fillDiffuse = max(dot(N, L2), 0.0) * 0.35;

    float hemi = N.y * 0.5 + 0.5;
    vec3 hemiEnv = mix(uShadowTint.rgb, uAmbientTint.rgb, hemi);

    vec3 H1 = normalize(L1 + V);
    float gloss = mix(64.0, 14.0, clamp(vRoughness, 0.05, 1.0));
    float spec = pow(max(dot(N, H1), 0.0), gloss) * mix(0.65, 0.12, clamp(vRoughness, 0.0, 1.0));

    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.8);
    float shimmer = 0.90 + 0.10 * sin(vWorldPos.x * 3.0 + vWorldPos.z * 3.0 - uTime * 2.0);
    vec3 rimGlow = uRimLightColor.rgb * fresnel * mix(0.32, 0.85, uIsDark) * vRimStrength * shimmer;

    vec3 baseLit = vBaseColor * (
        hemiEnv * mix(0.55, 0.46, uIsDark) +
        uKeyLightColor.rgb * (wrapDiffuse * 0.72) +
        uRimLightColor.rgb * (fillDiffuse * 0.40)
    );

    vec3 emissiveColor = vBaseColor * vEmissive * mix(0.52, 1.15, uIsDark);
    vec3 finalColor = baseLit + spec * uKeyLightColor.rgb + rimGlow + emissiveColor;
    // 台座上的柔影随弹跳而变淡。只遮蔽朝上的盘面，保留金属边缘的高光。
    vec2 delta = vec2(abs(vWorldPos.x) - uContact.x, vWorldPos.z - 0.065);
    float footprint = exp(-dot(delta,delta) * (6.8 - 2.4 * uContact.y));
    float contact = footprint * smoothstep(0.72,0.98,N.y) * (0.56 - 0.31*uContact.y);
    finalColor *= 1.0 - contact;
    fragColor = vec4(max(finalColor, vec3(0.0)), 1.0);
}
)";

// ─── 2. GPU 实时 3D SDF 潮玩手办雕刻着色器（零接缝有机平滑融合 + 精确深度） ───

constexpr const char* kFullscreenVert = R"(#version 300 es
precision highp float;
out vec2 vNdc;
void main() {
    vec2 pos = gl_VertexID == 0 ? vec2(-1.0, -1.0) : (gl_VertexID == 1 ? vec2(3.0, -1.0) : vec2(-1.0, 3.0));
    vNdc = pos;
    gl_Position = vec4(pos, 0.0, 1.0);
}
)";

constexpr const char* kZodiacMascotSdfFragment = R"(#version 300 es
precision highp float;

in vec2 vNdc;

uniform mat4 uViewProj;
uniform vec3 uCamPos;
uniform vec3 uCamForward;
uniform vec3 uCamRight;
uniform vec3 uCamUp;
uniform float uTanHalfFov;
uniform float uAspect;
uniform float uTime;
uniform float uIsDark;

uniform vec4 uKeyLight;
uniform vec4 uRimLight;
uniform vec4 uAmbient;
uniform vec4 uShadow;

uniform int uMascotId;
uniform vec3 uOrigin;
uniform vec4 uTransform; // x = yawRad, y = scale, z = bounce, w = blink
uniform vec4 uAnim;      // x = energyGlow, y = animPhase

uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uAccent;
uniform vec4 uCream;
uniform vec4 uInk;

out vec4 fragColor;

// ─── 基础 SDF 雕刻原语与平滑布尔运算 ─────────────────────────────────────────

float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float smax(float a, float b, float k) {
    return -smin(-a, -b, k);
}

mat2 rot2(float a) {
    float c = cos(a);
    float s = sin(a);
    return mat2(c, -s, s, c);
}

float sdSphere(vec3 p, float r) {
    return length(p) - r;
}

float sdEllipsoid(vec3 p, vec3 r) {
    float k0 = length(p / r);
    float k1 = length(p / (r * r));
    return k0 * (k0 - 1.0) / max(k1, 1e-4);
}

float sdCapsule(vec3 p, vec3 a, vec3 b, float r) {
    vec3 pa = p - a;
    vec3 ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-5), 0.0, 1.0);
    return length(pa - ba * h) - r;
}

float sdRoundCone(vec3 p, vec3 a, vec3 b, float r1, float r2) {
    vec3 ba = b - a;
    float l2 = dot(ba, ba);
    float rr = r1 - r2;
    float a2 = l2 - rr * rr;
    float il2 = 1.0 / max(l2, 1e-5);
    vec3 pa = p - a;
    float y = dot(pa, ba);
    float z = y - l2;
    vec3 xp = pa * l2 - ba * y;
    float x2 = dot(xp, xp);
    float y2 = y * y * l2;
    float z2 = z * z * l2;
    float k = sign(rr) * rr * rr * x2;
    if (sign(z) * a2 * z2 > k) return sqrt(x2 + z2) * il2 - r2;
    if (sign(y) * a2 * y2 < k) return sqrt(x2 + y2) * il2 - r1;
    return (sqrt(x2 * a2 * il2) + y * rr) * il2 - r1;
}

float sdTorus(vec3 p, vec2 t) {
    vec2 q = vec2(length(p.xz) - t.x, p.y);
    return length(q) - t.y;
}

// 1 主釉，2 白瓷，3 深釉，4 眼睛，5 金饰，6 鼻喙，7 珊瑚，8 宝珠
vec2 opU(vec2 a, vec2 b) {
    return a.x < b.x ? a : b;
}

vec2 opSmoothU(vec2 a, vec2 b, float k) {
    float h = clamp(0.5 + 0.5 * (b.x - a.x) / k, 0.0, 1.0);
    float d = mix(b.x, a.x, h) - k * h * (1.0 - h);
    float m = (a.x < b.x) ? a.y : b.y;
    return vec2(d, m);
}

// 上窄下宽的脸型，眼鼻与脸颊共享局部坐标。
float headShape(vec3 p, float headY, vec3 radius) {
    vec3 q = p - vec3(0.0, headY, 0.0);
    q.x *= 1.0 + 0.32 * q.y;
    return sdEllipsoid(q, radius);
}

float seatedBody(vec3 p, float t) {
    vec3 q = vec3(abs(p.x), p.y, p.z);
    float torso = sdRoundCone(p, vec3(0.0, -0.46, -0.05), vec3(0.0, -0.12, 0.0), 0.34, 0.26);
    vec3 foot = q - vec3(0.218, -0.666, 0.21);
    foot.yz = rot2(0.62) * foot.yz;
    float d = smin(torso, sdEllipsoid(foot, vec3(0.156, 0.145, 0.204)), 0.038);
    if (uMascotId == 9) return d;
    float wave = sin(t * 2.6) * 0.023;
    vec3 paw = uMascotId == 0 ? vec3(0.165, -0.38, 0.345) : vec3(0.32, -0.43 + wave, 0.215);
    float arm = sdRoundCone(q, vec3(0.285, -0.21, 0.04), paw, 0.101, 0.118);
    return smin(d, arm, 0.045);
}

const vec3 keyDirection = vec3(-0.53, 0.83, 0.62);
const vec3 eyeCenter = vec3(0.211, 0.369, 0.397);

vec2 addFace(vec3 q, vec2 base, float noseZ) {
    vec3 ep = q - eyeCenter;
    ep.xz = rot2(-0.36) * ep.xz;
    // 用弧形眼睑裁眼球。直接压扁椭球会使远处的距离估计也趋近零，产生横向阴影。
    float eye = sdEllipsoid(ep, vec3(0.085, 0.099, 0.052));
    float lid = abs(ep.y + 3.0 * ep.x * ep.x * uTransform.w) - mix(0.115, 0.011, uTransform.w);
    eye = smax(eye, lid, 0.013);
    base = opU(base, vec2(eye, 4.0));
    if (noseZ > 0.0) {
        vec3 np = q - vec3(0.0, 0.302, noseZ);
        np.x *= 1.0 - 5.0 * np.y;
        base = opU(base, vec2(sdEllipsoid(np, vec3(0.052, 0.036, 0.035)), 6.0));
    }
    return base;
}

vec2 addCollar(vec3 p, vec2 res) {
    vec3 q = p - vec3(0.0, -0.098, 0.0);
    q.yz = rot2(-0.14) * q.yz;
    res = opU(res, vec2(sdTorus(q, vec2(0.283, 0.060)), 7.0));
    vec3 pendant = q - vec3(0.0, -0.055, 0.34);
    res = opU(res, vec2(sdEllipsoid(pendant, vec3(0.088, 0.088, 0.041)), 5.0));
    return opU(res, vec2(sdSphere(pendant - vec3(0.0, 0.0, 0.033), 0.047), 8.0));
}

vec2 mapMascot(vec3 p) {
    float t = uTime + uAnim.y;
    float wiggle = sin(t * 3.0) * 0.05;
    float wag = sin(t * 4.2) * 0.10;
    vec3 sym = vec3(abs(p.x), p.y, p.z);

    // 辰龙。短吻、分叉角、鬃鳍和沿弧线向上收尖的须。
    if (uMascotId == 4) {
        float head = headShape(p, 0.40, vec3(0.525, 0.43, 0.45));
        float muzzle = sdEllipsoid(p - vec3(0.0, 0.249, 0.39), vec3(0.218, 0.136, 0.147));
        float body = smin(head, muzzle, 0.065);
        vec3 a = vec3(0.04, 0.10, -0.06);
        vec3 b = vec3(0.28, -0.22, -0.14);
        vec3 c = vec3(-0.26, -0.52, -0.10);
        float neck = sdRoundCone(p, a, b, 0.236, 0.225);
        neck = smin(neck, sdRoundCone(p, b, c, 0.225, 0.195), 0.13);
        vec3 coil = p - vec3(0.0, -0.659, 0.0);
        coil.z *= 1.15;
        float tail = sdTorus(coil, vec2(0.369, 0.153 - 0.043 * p.x));
        tail = smin(tail, sdRoundCone(p, vec3(0.36, -0.66, 0.0), vec3(0.65, -0.47 + wiggle, 0.0), 0.13, 0.02), 0.08);
        body = smin(body, smin(neck, tail, 0.12), 0.11);
        float paw = sdRoundCone(sym, vec3(0.16, 0.018, 0.06), vec3(0.205, -0.18, 0.37), 0.079, 0.095);
        body = smin(body, paw, 0.05);
        float ear = sdRoundCone(sym, vec3(0.415, 0.54, -0.04), vec3(0.65, 0.716 + wiggle, -0.12), 0.117, 0.022);
        vec2 res = vec2(smin(body, ear, 0.04), 1.0);

        float horn = sdRoundCone(sym, vec3(0.20, 0.69, -0.04), vec3(0.362, 1.12, -0.11), 0.080, 0.022);
        float fork = sdRoundCone(sym, vec3(0.28, 0.91, -0.07), vec3(0.51, 1.0, 0.0), 0.047, 0.015);
        res = opU(res, vec2(smin(horn, fork, 0.045), 5.0));
        float mane = sdRoundCone(p, vec3(0.0, 0.738, 0.035), vec3(0.0, 0.952, -0.235), 0.137, 0.016);
        mane = min(mane, sdRoundCone(sym, vec3(0.405, 0.34, -0.05), vec3(0.68, 0.45, -0.17), 0.132, 0.012));
        mane = min(mane, sdRoundCone(sym, vec3(0.36, 0.215, -0.09), vec3(0.59, 0.19, -0.19), 0.125, 0.014));
        res = opSmoothU(res, vec2(mane, 3.0), 0.032);

        vec3 w = sym;
        w.y -= 0.17 + 1.32 * (w.x - 0.395) * (w.x - 0.395) + wiggle * w.x;
        float whisker = sdRoundCone(w, vec3(0.15, 0.0, 0.462), vec3(0.705, 0.0, 0.32), 0.027, 0.008);
        res = opU(res, vec2(whisker, 5.0));

        vec3 orb = p - vec3(0.0, -0.235 + cos(t * 2.0) * 0.019, 0.45);
        res = opU(res, vec2(sdSphere(orb, 0.172), 8.0));
        orb.xy = rot2(0.4 + 0.18 * sin(t)) * orb.xy;
        orb.yz = rot2(0.30) * orb.yz;
        res = opU(res, vec2(sdTorus(orb, vec2(0.221, 0.013)), 5.0));
        return addFace(sym, res, 0.0);
    }

    // 巳蛇。上下两圈略微错开。
    if (uMascotId == 5) {
        float head = headShape(p, 0.39, vec3(0.514, 0.399, 0.45));
        float neck = sdRoundCone(p, vec3(0.0, 0.09, 0.0), vec3(0.228, -0.228, -0.037), 0.206, 0.177);
        vec3 upper = p - vec3(-0.038, -0.397, 0.0);
        upper.xy = rot2(0.18) * upper.xy;
        float coil = sdTorus(upper, vec2(0.25, 0.168));
        coil = smin(coil, sdTorus(p + vec3(0.0, 0.66, 0.0), vec2(0.392, 0.158)), 0.04);
        coil = smin(coil, sdRoundCone(p, vec3(-0.42, -0.675, 0.0), vec3(-0.66, -0.36 + wiggle, 0.0), 0.114, 0.018), 0.09);
        vec2 res = vec2(smin(head, smin(neck, coil, 0.12), 0.14), 1.0);

        // 头顶精致发光三尖小皇冠
        vec3 cp = p - vec3(0.0, 0.78, 0.03);
        float crownBase = sdTorus(cp, vec2(0.14, 0.028));
        float spireMid = sdRoundCone(cp, vec3(0.0, 0.0, 0.12), vec3(0.0, 0.14, 0.13), 0.038, 0.012);
        float spireSide = sdRoundCone(vec3(abs(cp.x), cp.y, cp.z), vec3(0.11, 0.0, 0.06), vec3(0.14, 0.10, 0.07), 0.032, 0.010);
        float crown = smin(crownBase, min(spireMid, spireSide), 0.025);
        res = opU(res, vec2(crown, 5.0));

        // 俏皮小粉舌尖
        float tOut = 0.45 + 0.03 * sin(t * 4.5);
        float tongue = sdCapsule(p, vec3(0.0, 0.23, 0.40), vec3(0.0, 0.19, tOut + 0.08), 0.022);
        res = opSmoothU(res, vec2(tongue, 6.0), 0.01);

        return addFace(sym, res, 0.0);
    }

    float head = headShape(p, 0.38, vec3(0.525, 0.45, 0.45));
    vec2 res = vec2(smin(head, seatedBody(p, t), 0.055), 1.0);
    float noseZ = 0.443;

    if (uMascotId == 0) {
        // 子鼠。耳廓内凹，双手托珠。
        vec3 ep = sym - vec3(0.41, 0.72, -0.02);
        ep.xy = rot2(-0.22 + wiggle * 0.5) * ep.xy;
        float outerEar = sdEllipsoid(ep, vec3(0.26, 0.26, 0.12));
        float innerScoop = sdEllipsoid(ep - vec3(0.0, 0.0, 0.108), vec3(0.18, 0.18, 0.073));
        float ear = smax(outerEar, -innerScoop, 0.035);
        res.x = smin(res.x, ear, 0.09);

        float pearl = sdEllipsoid(p - vec3(0.0, -0.408, 0.423), vec3(0.145, 0.125, 0.13));
        res = opU(res, vec2(pearl, 8.0));

        vec3 tp = p - vec3(0.265, -0.32, -0.34);
        tp.z += 0.20 * tp.x;
        float radius = 0.297 + wag * 0.27;
        float tail = sdTorus(tp.xzy, vec2(radius, 0.028));
        tail = max(tail, -tp.x);
        float root = sdCapsule(tp, vec3(0.0, -radius, 0.0), vec3(-0.17, -0.23, 0.0), 0.028);
        tail = min(tail, min(root, sdSphere(tp - vec3(0.0, radius, 0.0), 0.028)));
        res = opSmoothU(res, vec2(tail, 3.0), 0.03);
    } else if (uMascotId == 1) {
        // 丑牛
        float muzzle = sdEllipsoid(p - vec3(0.0, 0.21, 0.36), vec3(0.27, 0.17, 0.18));
        res.x = smin(res.x, muzzle, 0.10);
        // 侧伸圆萌牛耳
        float ear = sdRoundCone(sym, vec3(0.40, 0.49, -0.02), vec3(0.62, 0.43 + wiggle, 0.0), 0.082, 0.048);
        res.x = smin(res.x, ear, 0.08);
        // 优雅弯月玉角
        float h1 = sdRoundCone(sym, vec3(0.24, 0.68, 0.02), vec3(0.45, 0.86, 0.06), 0.078, 0.052);
        float h2 = sdRoundCone(sym, vec3(0.45, 0.86, 0.06), vec3(0.37, 1.05, 0.09), 0.052, 0.020);
        res = opSmoothU(res, vec2(smin(h1, h2, 0.06), 5.0), 0.04);
        // 精致鎏金小鼻环
        vec3 np = p - vec3(0.0, 0.128, 0.53);
        np.yz = rot2(1.57) * np.yz;
        float ring = sdTorus(np, vec2(0.075, 0.020));
        res = opU(res, vec2(ring, 5.0));
        // 额头一撮呆萌卷毛
        float tuft = sdEllipsoid(p - vec3(0.0, 0.77, 0.12), vec3(0.11, 0.09, 0.10));
        res = opSmoothU(res, vec2(tuft, 3.0), 0.05);
        noseZ = 0.0;
    } else if (uMascotId == 2) {
        // 寅虎。圆耳、弯尾，额纹在着色阶段绘制。
        vec3 ep = sym - vec3(0.35, 0.72, -0.02);
        float outerEar = sdEllipsoid(ep, vec3(0.165, 0.165, 0.09));
        float innerEar = sdEllipsoid(ep - vec3(0.0, 0.0, 0.07), vec3(0.10, 0.10, 0.06));
        res.x = smin(res.x, smax(outerEar, -innerEar, 0.025), 0.07);

        vec3 tp = p - vec3(0.125, -0.21, -0.251);
        tp.z += 0.36 * tp.x;
        float tail = sdTorus(tp.xzy, vec2(0.38 + wag * 0.28, 0.069));
        tail = max(tail, max(-tp.x, tp.y));
        float tip = sdSphere(tp - vec3(0.38 + wag * 0.28, 0.0, 0.0), 0.069);
        res.x = smin(res.x, min(tip, tail), 0.04);
    } else if (uMascotId == 3) {
        // 卯兔。左耳直立，右耳前折。
        // 左耳高高微弧翘起
        float leftE = sdRoundCone(p, vec3(-0.18, 0.70, 0.0), vec3(-0.26 - wiggle * 0.4, 1.28, 0.04), 0.125, 0.088);
        float leftScoop = sdRoundCone(p, vec3(-0.18, 0.76, 0.085), vec3(-0.25 - wiggle * 0.4, 1.22, 0.115), 0.070, 0.048);
        leftE = smax(leftE, -leftScoop, 0.028);

        // 右耳从中段向前折。
        float rightUp = sdRoundCone(p, vec3(0.18, 0.70, 0.0), vec3(0.27 + wiggle * 0.3, 1.08, 0.04), 0.125, 0.095);
        float rightTip = sdRoundCone(p, vec3(0.27 + wiggle * 0.3, 1.08, 0.04), vec3(0.50 + wiggle * 0.4, 0.90, 0.18), 0.095, 0.078);
        float rightE = smin(rightUp, rightTip, 0.08);
        float rightScoop = sdRoundCone(p, vec3(0.19, 0.76, 0.085), vec3(0.27 + wiggle * 0.3, 1.02, 0.115), 0.066, 0.046);
        rightE = smax(rightE, -rightScoop, 0.025);

        res.x = smin(res.x, min(leftE, rightE), 0.10);

        // 背后超蓬松棉球兔尾
        float tail = sdSphere(p - vec3(0.0, -0.48, -0.44), 0.165);
        res = opSmoothU(res, vec2(tail, 2.0), 0.06);
    } else if (uMascotId == 6) {
        // 午马
        float muzzle = sdEllipsoid(p - vec3(0.0, 0.23, 0.37), vec3(0.22, 0.15, 0.21));
        res.x = smin(res.x, muzzle, 0.12);
        // 竖直精致小马耳（带柔美内凹槽）
        float ear = sdRoundCone(sym, vec3(0.23, 0.70, 0.0), vec3(0.32, 1.04 + wiggle * 0.4, 0.03), 0.088, 0.030);
        float earScoop = sdRoundCone(sym, vec3(0.23, 0.74, 0.065), vec3(0.30, 0.98 + wiggle * 0.4, 0.075), 0.046, 0.018);
        res.x = smin(res.x, smax(ear, -earScoop, 0.022), 0.08);

        // 前额刘海和鬃毛。
        float bang = sdRoundCone(p, vec3(0.0, 0.77, 0.14), vec3(0.14, 0.66, 0.35), 0.11, 0.045);
        float m1 = sdRoundCone(p, vec3(0.0, 0.78, -0.02), vec3(0.0, 0.68, -0.34), 0.135, 0.085);
        float m2 = sdRoundCone(p, vec3(0.0, 0.56, -0.26), vec3(0.0, 0.32, -0.46), 0.13, 0.075);
        float m3 = sdRoundCone(p, vec3(0.0, 0.24, -0.36), vec3(0.0, -0.04, -0.48), 0.115, 0.06);
        float mane = smin(bang, smin(m1, smin(m2, m3, 0.10), 0.10), 0.09);
        res = opSmoothU(res, vec2(mane, 3.0), 0.05);

        // 飞扬流线大马尾
        float tail = sdRoundCone(p, vec3(0.0, -0.44, -0.34), vec3(wag, -0.32, -0.66), 0.095, 0.115);
        tail = smin(tail, sdRoundCone(p, vec3(wag, -0.32, -0.66), vec3(wag * 1.4, -0.60, -0.76), 0.110, 0.032), 0.08);
        res = opSmoothU(res, vec2(tail, 3.0), 0.06);
        noseZ = 0.0;
    } else if (uMascotId == 7) {
        // 未羊
        float cloud = sdSphere(p - vec3(0.0, 0.80, 0.14), 0.165);
        cloud = smin(cloud, sdSphere(sym - vec3(0.15, 0.77, 0.12), 0.135), 0.055);
        cloud = smin(cloud, sdSphere(sym - vec3(0.24, 0.70, 0.04), 0.115), 0.055);
        cloud = smin(cloud, sdSphere(p - vec3(0.0, 0.83, -0.02), 0.160), 0.060);
        res = opSmoothU(res, vec2(cloud, 2.0), 0.035);

        vec3 hp = sym - vec3(0.48, 0.615, 0.0);
        float horn = sdTorus(hp.xzy, vec2(0.155, 0.082 + 0.13 * hp.y));
        float curl = sdSphere(hp - vec3(0.0, -0.045, 0.07), 0.086);
        res = opSmoothU(res, vec2(smin(horn, curl, 0.035), 5.0), 0.035);

        // 软萌小垂耳
        float ear = sdRoundCone(sym, vec3(0.41, 0.41, 0.04), vec3(0.59, 0.295, 0.10), 0.087, 0.065);
        res.x = smin(res.x, ear, 0.06);
        float tail = sdSphere(p - vec3(0.0, -0.48, -0.40), 0.13);
        res = opSmoothU(res, vec2(tail, 2.0), 0.05);
    } else if (uMascotId == 8) {
        // 申猴
        vec3 ep = sym - vec3(0.54, 0.38, -0.02);
        float outerEar = sdEllipsoid(ep, vec3(0.165, 0.185, 0.085));
        float innerEar = sdEllipsoid(ep - vec3(0.0, 0.0, 0.065), vec3(0.105, 0.12, 0.055));
        res.x = smin(res.x, smax(outerEar, -innerEar, 0.028), 0.07);

        // 悬浮发光齐天金箍 + 额心星辉宝石
        vec3 hp = p - vec3(0.0, 0.86 + sin(t * 2.8) * 0.02, 0.02);
        hp.yz = rot2(0.12) * hp.yz;
        float circlet = sdTorus(hp, vec2(0.31, 0.030));
        float jewel = sdEllipsoid(hp - vec3(0.0, 0.02, 0.31), vec3(0.062, 0.078, 0.052));
        res = opU(res, vec2(smin(circlet, jewel, 0.025), 5.0));

        vec3 tp = p - vec3(0.42 + wag * 0.32, -0.298, -0.37);
        float curl = sdTorus(tp.xzy, vec2(0.19, 0.042));
        curl = max(curl, min(-tp.x, -tp.y));
        float end = sdCapsule(tp, vec3(-0.19, 0.0, 0.0), vec3(-0.12, -0.078, 0.0), 0.041);
        float stem = sdRoundCone(p, vec3(0.0, -0.55, -0.26), vec3(0.42 + wag * 0.32, -0.488, -0.37), 0.06, 0.042);
        res.x = smin(res.x, smin(stem, min(curl, end), 0.025), 0.06);
    } else if (uMascotId == 9) {
        // 酉鸡
        float c1 = sdEllipsoid(p - vec3(0.0, 0.83, 0.14), vec3(0.078, 0.145, 0.105));
        float c2 = sdEllipsoid(p - vec3(0.0, 0.88, -0.01), vec3(0.082, 0.175, 0.115));
        float c3 = sdEllipsoid(p - vec3(0.0, 0.80, -0.15), vec3(0.075, 0.135, 0.100));
        float comb = smin(c1, smin(c2, c3, 0.07), 0.07);
        res = opSmoothU(res, vec2(comb, 7.0), 0.04);

        // 圆润可爱小喙
        float beak = sdRoundCone(p, vec3(0.0, 0.29, 0.40), vec3(0.0, 0.25, 0.56), 0.078, 0.024);
        res = opSmoothU(res, vec2(beak, 6.0), 0.02);

        // 振翅小萌翼
        float flap = sin(t * 4.5) * 0.08;
        float wing = sdEllipsoid(sym - vec3(0.338, -0.32 + flap, 0.025), vec3(0.11, 0.22, 0.14));
        res = opSmoothU(res, vec2(wing, 3.0), 0.07);

        // 三片扇形高翘尾羽
        float fMid = sdRoundCone(p, vec3(0.0, -0.44, -0.34), vec3(0.0, -0.065, -0.61), 0.079, 0.090);
        float fSide = sdRoundCone(sym, vec3(0.04, -0.44, -0.34), vec3(0.26, -0.14, -0.60), 0.070, 0.080);
        res = opSmoothU(res, vec2(smin(fMid, fSide, 0.06), 3.0), 0.06);
        noseZ = 0.0;
    } else if (uMascotId == 10) {
        // 戌狗
        float ear = sdRoundCone(sym, vec3(0.405, 0.602, 0.115), vec3(0.553 + wiggle * 0.35, 0.198, 0.186), 0.13, 0.145);
        res = opSmoothU(res, vec2(ear, 3.0), 0.035);
        float muzzle = sdEllipsoid(p - vec3(0.0, 0.24, 0.37), vec3(0.19, 0.13, 0.15));
        res.x = smin(res.x, muzzle, 0.09);
        float tail = sdRoundCone(p, vec3(0.0, -0.48, -0.34), vec3(wag * 1.5, -0.18, -0.56), 0.072, 0.052);
        res.x = smin(res.x, tail, 0.07);
        noseZ = 0.50;
    } else {
        // 亥猪
        vec3 ep = sym - vec3(0.411, 0.692, 0.14);
        ep.yz = rot2(0.45) * ep.yz;
        ep.xy = rot2(-0.32 + wiggle * 0.4) * ep.xy;
        float ear = sdEllipsoid(ep, vec3(0.20, 0.15, 0.072));
        res.x = smin(res.x, ear, 0.08);

        // 超高辨识度椭圆大猪鼻 + 精致凹雕双鼻孔
        float snout = sdEllipsoid(p - vec3(0.0, 0.25, 0.45), vec3(0.185, 0.125, 0.115));
        float nostril = sdEllipsoid(sym - vec3(0.062, 0.255, 0.545), vec3(0.028, 0.042, 0.035));
        snout = smax(snout, -nostril, 0.014);
        res = opSmoothU(res, vec2(snout, 6.0), 0.05);

        // 背后小卷卷猪尾
        vec3 tp = p - vec3(0.0, -0.44, -0.376);
        tp.yz = rot2(1.45) * tp.yz;
        float tail = sdTorus(tp, vec2(0.078, 0.028));
        res = opSmoothU(res, vec2(tail, 6.0), 0.04);
        noseZ = 0.0;
    }

    return addFace(sym, addCollar(p, res), noseZ);
}

// ─── 四面体法线（仅 4 次 SDF 采样，精准极速） ─────────────────────────────────

vec3 calcNormal(vec3 p) {
    const float h = 0.0022;
    const vec2 k = vec2(1.0, -1.0);
    return normalize(
        k.xyy * mapMascot(p + k.xyy * h).x +
        k.yyx * mapMascot(p + k.yyx * h).x +
        k.yxy * mapMascot(p + k.yxy * h).x +
        k.xxx * mapMascot(p + k.xxx * h).x
    );
}

// ─── 实时 SDF 环境光遮蔽（让眼窝、下巴、耳根自然立体！） ───────────────────────

float calcAO(vec3 p, vec3 n) {
    float occ = 0.0;
    float sca = 1.0;
    for (int i = 0; i < 4; ++i) {
        float h = 0.03 + 0.11 * float(i) / 3.0;
        float d = mapMascot(p + h * n).x;
        occ += (h - d) * sca;
        sca *= 0.68;
    }
    return clamp(1.0 - 3.5 * occ, 0.25, 1.0);
}

// ─── 实时柔和软阴影 ──────────────────────────────────────────────────────────

float calcSoftShadow(vec3 ro, vec3 rd) {
    float res = 1.0;
    float t = 0.018;
    for (int i = 0; i < 10; ++i) {
        float h = mapMascot(ro + rd * t).x;
        res = min(res, 6.5 * h / t);
        t += clamp(h, 0.022, 0.20);
        if (res < 0.05 || t > 1.8) break;
    }
    return clamp(res, 0.22, 1.0);
}

// 只在射线命中后绘制釉下纹样，避免把纹饰带入步进、法线及阴影采样。
float oval(vec2 p, vec2 r) {
    return 1.0 - smoothstep(0.93, 1.07, length(p / r));
}

float diamond(vec2 p, vec2 r) {
    vec2 d = abs(p / r);
    return 1.0 - smoothstep(0.9, 1.1, d.x + d.y);
}

vec3 paintedGlaze(vec3 p) {
    vec3 q = vec3(abs(p.x), p.yz);
    vec3 milk = uCream.rgb;
    vec3 ink = mix(uInk.rgb, uSecondary.rgb, 0.23);
    vec3 rose = vec3(1.0, 0.46, 0.49);
    float wash = smoothstep(0.38, 0.92, p.y) * 0.46 + smoothstep(0.12, 0.6, -p.z) * 0.27;
    vec3 color = mix(uPrimary.rgb, uSecondary.rgb, wash);
    if (p.y < 0.0) {
        if (uMascotId == 4 || uMascotId == 5) {
            float band = (1.0 - smoothstep(-0.68, -0.55, p.y)) * smoothstep(0.26, 0.41, p.z);
            color = mix(color, milk, band);
            float angle = atan(p.x, p.z + 0.0001);
            float scale = diamond(vec2(fract(angle * (16.0 / 6.2831853)) - 0.5, p.y + 0.59), vec2(0.32, 0.048));
            scale *= smoothstep(0.38, 0.43, length(p.xz));
            color = mix(color, uAccent.rgb, scale);
        } else if (p.z > 0.0) {
            float belly = oval(p.xy + vec2(0.0, 0.445), vec2(0.235, 0.273));
            color = mix(color, milk, belly * smoothstep(0.11, 0.22, p.z));
            if (p.y < -0.48 && p.z > 0.25) {
                vec2 foot = q.xy - vec2(0.218, -0.625);
                float sole = oval(foot, vec2(0.109, 0.102)) * smoothstep(0.27, 0.32, p.z);
                color = mix(color, milk, sole);
                float pad = oval(foot + vec2(0.0, 0.033), vec2(0.06, 0.046));
                float toes = oval(vec2(abs(foot.x) - 0.043, foot.y - 0.044), vec2(0.025, 0.03));
                bool hoof = uMascotId == 1 || uMascotId == 6 || uMascotId == 7;
                if (hoof || uMascotId == 9) {
                    color = mix(color, uSecondary.rgb, sole);
                } else {
                    color = mix(color, mix(rose, milk, 0.35), max(toes, pad) * sole);
                }
            }
        }
        if (uMascotId == 2 && p.z < -0.3 && p.x > 0.29) {
            color = mix(color, ink, smoothstep(-0.15, 0.28, cos(42.0*(p.y+0.21))));
        }
        return color;
    }

    if (uMascotId == 0 || uMascotId == 2 || uMascotId == 8) {
        vec2 c = uMascotId == 8 ? vec2(0.54, 0.38) : vec2(uMascotId == 0 ? 0.41 : 0.35, 0.72);
        float r = uMascotId == 0 ? 0.182 : 0.107;
        float ear = oval(q.xy - c, vec2(r)) * (1.0 - smoothstep(0.07, 0.115, p.z));
        color = mix(color, mix(rose, milk, 0.32), ear * smoothstep(-0.02, 0.015, p.z));
    }
    if (uMascotId == 3 || uMascotId == 6 || uMascotId == 11) {
        float ear = smoothstep(0.70, 0.89, p.y) * smoothstep(0.0, 0.065, p.z);
        if (uMascotId == 11) ear = smoothstep(0.316, 0.5, q.x) * smoothstep(0.5, 0.68, q.y);
        color = mix(color, mix(rose, milk, 0.32), ear);
    }
    if (q.z <= 0.0) return color;
    vec3 unpainted = color;

    // 各生肖的脸谱、额纹与口鼻。
    vec2 uv = q.xy;
    float muzzle = oval(uv - vec2(0.047, 0.244), vec2(0.119, 0.098));
    if (uMascotId == 8) {
        muzzle = max(oval(uv - vec2(0.174, 0.398), vec2(0.22, 0.202)),
                     oval(uv - vec2(0.0, 0.255), vec2(0.327, 0.175)));
    } else if (uMascotId == 2) {
        vec2 f = uv - vec2(0.0, 0.624);
        float bars = max(oval(f, vec2(0.094, 0.022)), oval(vec2(f.x, abs(f.y)-0.076), vec2(0.128, 0.023)));
        float stripe = oval(vec2(q.x - 0.51, abs(q.y - 0.366 - 0.29 * (q.x - 0.42)) - 0.063), vec2(0.153, 0.032));
        color = mix(color, ink, max(stripe, max(bars, oval(f, vec2(0.023, 0.105)))));
        muzzle = oval(uv - vec2(0.068, 0.225), vec2(0.151, 0.112));
    } else if (uMascotId == 1 || uMascotId == 6 || uMascotId == 4) {
        if (uMascotId == 1) {
            float spot = oval(p.xy - vec2(-0.288, 0.52), vec2(0.197, 0.227));
            color = mix(color, uSecondary.rgb, spot);
        }
        if (uMascotId == 6) {
            color = mix(color, milk, diamond(uv - vec2(0.0, 0.49), vec2(0.079, 0.19)));
        }
        if (uMascotId == 4) {
            float crest = diamond(uv - vec2(0.0, 0.632), vec2(0.077, 0.121));
            float fin = diamond(uv - vec2(0.108, 0.598 + q.x * 0.28), vec2(0.040, 0.056));
            color = mix(color, uAccent.rgb, max(crest, fin));
            color = mix(color, milk, oval(vec2(q.x-0.2, q.y-0.51-0.32*(q.x-0.2)), vec2(0.081, 0.024)));
        }
        muzzle = oval(uv - vec2(0.0, 0.211), vec2(uMascotId == 1 ? 0.269 : 0.213, 0.139));
    } else if (uMascotId == 5 || uMascotId == 9 || uMascotId == 11) {
        muzzle = uMascotId == 5 ? 1.0 - smoothstep(0.23, 0.26, q.y + q.x * 0.13) : 0.0;
    } else if (uMascotId == 10) {
        muzzle = max(oval(uv - vec2(0.0, 0.221), vec2(0.224, 0.132)),
                     oval(uv - vec2(0.209, 0.523), vec2(0.056, 0.027)));
    }
    color = mix(color, milk, muzzle);
    float blush = length((uv - vec2(0.327, 0.251)) / vec2(0.102, 0.062));
    color = mix(color, rose, (1.0 - smoothstep(0.22, 1.12, blush)) * 0.56);
    if (uMascotId == 1 || uMascotId == 6 || uMascotId == 4) {
        float nostril = oval(uv - vec2(0.084, 0.278), vec2(0.023, 0.028));
        color = mix(color, ink, nostril);
    }
    if (uMascotId != 9 && uMascotId != 11 && uMascotId != 1) {
        bool wide = uMascotId == 4 || uMascotId == 5 || uMascotId == 6;
        vec2 m = uv - (wide ? vec2(0.0, 0.318) : vec2(0.043, 0.27));
        float smile = abs(length(m) - (wide ? 0.119 : 0.043));
        float line = (1.0 - smoothstep(0.006, 0.014, smile)) * (1.0 - smoothstep(-0.004, 0.008, m.y + (wide ? 0.076 : 0.0)));
        color = mix(color, ink, line);
    }
    return mix(unpainted, color, smoothstep(0.0, 0.17, q.z));
}

vec3 shadeMaterial(vec3 p, vec3 N, vec3 V, float id, float ao, float visibility) {
    vec3 L = normalize(keyDirection);
    vec3 R = reflect(-V, N);
    float edge = 1.0 - clamp(dot(N, V), 0.0, 1.0);
    float rim = edge * edge;
    float key = clamp(0.54 + 0.53 * dot(N, L), 0.0, 1.0);
    float spec = clamp(dot(N, normalize(L+V)), 0.0, 1.0);
    vec3 light = mix(vec3(1.0), uKeyLight.rgb, 0.5);
    vec3 tint = mix(uShadow.rgb, uAmbient.rgb, 0.5+0.5*N.y);
    vec3 bounce = mix(vec3(0.87, 0.88, 1.0), tint, 0.22);
    vec3 edgeLight = mix(uRimLight.rgb, vec3(0.92, 1.0, 1.0), 0.61);
    float strip = smoothstep(0.70, 0.96, R.x) * smoothstep(-0.65, 0.25, R.y);

    if (id == 4.0) {
        // 同方向的双眼眼神光，随眨眼一起收窄。
        vec2 uv = vec2(p.x - sign(p.x)*eyeCenter.x, p.y - eyeCenter.y);
        uv /= vec2(0.085, 0.099);
        float iris = oval(uv - vec2(0.0, -0.29), vec2(0.82, 0.64)) * smoothstep(0.14, 0.85, -uv.y);
        float spark = oval(uv - vec2(-0.24, 0.34), vec2(0.262, 0.229));
        spark += oval(uv - vec2(0.28, -0.33), vec2(0.113, 0.098)) * 0.86;
        vec3 glass = uInk.rgb + mix(uPrimary.rgb, uAccent.rgb, 0.32)*iris*0.70;
        glass += 0.17*strip + rim*edgeLight*0.22 + pow(spec, 55.0)*0.15;
        return mix(mix(glass, vec3(1.0), spark), uInk.rgb, uTransform.w);
    }
    if (id == 5.0) {
        // 金属反射棚顶、深色地平线和底部暖反光。
        float band = smoothstep(-0.25, 0.04, R.y) - smoothstep(0.04, 0.19, R.y);
        vec3 gold = mix(uAccent.rgb * vec3(0.73, 0.51, 0.32), uAccent.rgb, 0.57 + 0.4*R.y - 0.58*band);
        gold += vec3(0.26, 0.34, 0.51)*(smoothstep(0.32, 0.62, R.y) + 0.6*rim + strip);
        return gold * ao + pow(spec, 48.0) * light + 0.20*uAnim.x;
    }
    if (id == 8.0) {
        vec3 jewel = mix(uSecondary.rgb, uPrimary.rgb, smoothstep(-0.73, 0.88, -R.y));
        float glow = smoothstep(0.22, 1.0, -R.y);
        return jewel * (0.79+0.25*uAnim.x) + vec3(0.7, 1.0, 1.0)*(glow*0.5+rim*0.72)
            + light*pow(spec, 86.0) + 0.45*strip;
    }

    vec3 base = uPrimary.rgb;
    if (id == 1.0) base = paintedGlaze(p);
    if (id == 2.0) base = uCream.rgb;
    if (id == 3.0) base = uSecondary.rgb;
    if (id == 6.0) {
        base = uInk.rgb;
        if (uMascotId == 9) base = vec3(1.0, 0.46, 0.06);
        if (uMascotId == 3 || uMascotId == 11 || uMascotId == 5) base = vec3(1.0, 0.38, 0.48);
    }
    if (id == 7.0) base = vec3(0.90, 0.16, 0.22);

    vec3 diffuse = base * (bounce*0.55 + light*0.60*key*mix(0.42, 1.0, visibility));
    float silk = 0.10*pow(spec, 10.0) + 0.09*pow(spec, 88.0);
    vec3 sheen = silk*light*visibility + (strip*0.14 + rim*mix(0.29, 0.52, uIsDark))*edgeLight;
    return (diffuse + sheen) * ao;
}

void main() {
    // 1. 生成世界空间相机射线
    vec3 rd = normalize(
        uCamForward +
        vNdc.x * uAspect * uTanHalfFov * uCamRight +
        vNdc.y * uTanHalfFov * uCamUp
    );
    vec3 ro = uCamPos;

    // 2. 变换到萌兽局部空间（含呼吸挤压与弹性跳跃）
    float yaw = uTransform.x;
    float sc = max(uTransform.y, 0.1);
    float bounce = uTransform.z;
    float breath = sin(uTime * 2.5 + uAnim.y) * 0.018;
    vec3 origin = uOrigin + vec3(0.0, sin(uTime * 2.0 + uAnim.y) * 0.04 + bounce * 0.22, 0.0);

    vec3 localRo = (ro - origin) / sc;
    vec3 localRd = rd;
    mat2 invYaw = rot2(-yaw);
    localRo.xz = invYaw * localRo.xz;
    localRd.xz = invYaw * localRd.xz;
    // 微妙弹性拉伸
    vec3 stretch = vec3(1.0 - bounce * 0.05, 1.0 + breath + bounce * 0.10, 1.0 - bounce * 0.05);
    localRo /= stretch;
    localRd = normalize(localRd / stretch);

    // 3. 在形变后的模型空间做盒相交，长耳兔单独留高。收紧双人模式的空白步进区域。
    vec3 lo = vec3(-0.78, -0.89, -0.86);
    vec3 hi = vec3(0.78, uMascotId == 3 ? 1.41 : 1.18, 0.72);
    vec3 invDir = 1.0 / mix(vec3(1e-7), localRd, greaterThan(abs(localRd), vec3(1e-7)));
    vec3 a = (lo - localRo) * invDir;
    vec3 b = (hi - localRo) * invDir;
    vec3 enter = min(a, b);
    vec3 leave = max(a, b);
    float tNear = max(0.02, max(enter.x, max(enter.y, enter.z)));
    float tFar = min(leave.x, min(leave.y, leave.z));
    if (tNear > tFar) discard;

    // 4. SDF 光线步进（最高 54 步，命中即停）
    float t = tNear;
    vec2 hit = vec2(10.0, 0.0);
    bool found = false;
    for (int i = 0; i < 54; ++i) {
        vec3 p = localRo + localRd * t;
        hit = mapMascot(p);
        if (hit.x < 0.0022) {
            found = true;
            break;
        }
        t += hit.x * 0.92;
        if (t > tFar) break;
    }
    if (!found) discard;

    vec3 hitLocal = localRo + localRd * t;
    vec3 normalLocal = calcNormal(hitLocal);

    // 5. 写入世界空间深度，与星盘和粒子共用深度测试。
    vec3 worldOffset = hitLocal * stretch;
    worldOffset.xz = rot2(yaw) * worldOffset.xz;
    vec3 hitWorld = origin + worldOffset * sc;

    vec4 clipPos = uViewProj * vec4(hitWorld, 1.0);
    float ndcDepth = clipPos.z / max(clipPos.w, 1e-5);
    gl_FragDepth = ndcDepth * 0.5 + 0.5;

    vec3 N = normalLocal / stretch;
    N.xz = rot2(yaw) * N.xz;
    N = normalize(N);
    vec3 V = normalize(uCamPos - hitWorld);

    vec3 localLight = keyDirection;
    localLight.xz = invYaw * localLight.xz;
    float ao = (hit.y == 4.0 || hit.y == 8.0) ? 1.0 : calcAO(hitLocal, normalLocal);
    float shadow = 1.0;
    if (hit.y != 4.0 && hit.y != 5.0 && hit.y != 8.0) {
        shadow = calcSoftShadow(hitLocal + normalLocal * 0.012, normalize(localLight / stretch));
    }
    fragColor = vec4(shadeMaterial(hitLocal, N, V, hit.y, ao, shadow), 1.0);
}
)";

// ─── 3. 抗锯齿 3D 能量法阵线带着色器 ─────────────────────────────────────────

constexpr const char* kZodiacLineVertex = R"(#version 300 es
precision highp float;

layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aOtherPos;
layout(location=2) in vec4 aColor;
layout(location=3) in vec2 aSideWidth;

uniform mat4 uViewProj;
uniform vec2 uViewport;
uniform float uPixelRatio;

out vec4 vColor;
out float vEdge;

void main() {
    vec4 clipA = uViewProj * vec4(aPos, 1.0);
    vec4 clipB = uViewProj * vec4(aOtherPos, 1.0);

    vec2 ndcA = clipA.xy / max(abs(clipA.w), 0.0001);
    vec2 ndcB = clipB.xy / max(abs(clipB.w), 0.0001);
    vec2 screenDir = (ndcB - ndcA) * uViewport;
    float len = length(screenDir);
    vec2 dir = len > 0.0001 ? (screenDir / len) : vec2(1.0, 0.0);
    vec2 normal = vec2(-dir.y, dir.x);

    float halfWidthPx = max(1.15, abs(aSideWidth.y) * uPixelRatio * 0.55);
    vec2 offsetNdc = normal * (aSideWidth.x * halfWidthPx * 2.0 / uViewport);

    gl_Position = clipA;
    gl_Position.xy += offsetNdc * clipA.w;
    vColor = aColor;
    // 末端顶点交换了 aPos 与 aOtherPos，插值边距须保持同向。
    vEdge = aSideWidth.x * sign(aSideWidth.y);
}
)";

constexpr const char* kZodiacLineFragment = R"(#version 300 es
precision highp float;

in vec4 vColor;
in float vEdge;

out vec4 fragColor;

void main() {
    float dist = abs(vEdge);
    float core = exp(-dist * dist * 5.2);
    float halo = exp(-dist * dist * 1.45) * 0.55;
    float alpha = clamp((core + halo) * vColor.a, 0.0, 1.0);
    vec3 col = vColor.rgb * (0.85 + core * 0.65);
    fragColor = vec4(col * alpha, alpha);
}
)";

// ─── 4. 五行灵气 3D 粒子着色器 ───────────────────────────────────────────────

constexpr const char* kZodiacParticleVertex = R"(#version 300 es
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
    float pulse = 0.78 + 0.22 * sin(uTime * 3.1 + aParams.z);
    float ptSize = (aParams.x * uPixelScale / depth) * (0.88 + 0.12 * pulse);
    gl_PointSize = clamp(ptSize, 2.5, 58.0);
    vColor = aColor;
    vBrightness = aParams.y * pulse;
    vShapeMode = aParams.w;
}
)";

constexpr const char* kZodiacParticleFragment = R"(#version 300 es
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
        float core = exp(-r * r * 7.5);
        float halo = exp(-r * r * 2.1) * 0.52;
        shape = core + halo;
    } else if (vShapeMode < 1.5) {
        float core = exp(-r * r * 8.5);
        float spikeX = exp(-abs(p.y) * 10.5) * exp(-abs(p.x) * 2.6);
        float spikeY = exp(-abs(p.x) * 10.5) * exp(-abs(p.y) * 2.6);
        shape = core + (spikeX + spikeY) * 0.65;
    } else {
        float band = (r - 0.58) * 6.5;
        float ring = exp(-band * band);
        float center = exp(-r * r * 12.0) * 0.35;
        shape = ring + center;
    }

    float edgeFade = 1.0 - smoothstep(0.72, 1.0, r);
    float alpha = clamp(shape * edgeFade * vBrightness * mix(0.76, 1.0, uIsDark), 0.0, 1.0);
    vec3 brightBase = mix(mix(vColor, vec3(1.0), 0.28), vColor * 1.38, uIsDark);
    vec3 col = brightBase + vec3(0.32) * exp(-r * r * 12.0);
    fragColor = vec4(col * alpha, alpha);
}
)";

Vec3 normalize3(const Vec3& v) {
    const float len = std::sqrt(v.x * v.x + v.y * v.y + v.z * v.z);
    if (len < 1e-6F) return {0.0F, 0.0F, -1.0F};
    return {v.x / len, v.y / len, v.z / len};
}

Vec3 cross3(const Vec3& a, const Vec3& b) {
    return {a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x};
}

}  // namespace

GlZodiacRenderer::~GlZodiacRenderer() {
    destroy();
}

bool GlZodiacRenderer::ensureInitialized() {
    if (initialized_) return ready_;
    initialized_ = true;

    meshProgram_ = linkProgram(kZodiacMeshVertex, kZodiacMeshFragment);
    mascotProgram_ = linkProgram(kFullscreenVert, kZodiacMascotSdfFragment);
    lineProgram_ = linkProgram(kZodiacLineVertex, kZodiacLineFragment);
    particleProgram_ = linkProgram(kZodiacParticleVertex, kZodiacParticleFragment);
    if (!meshProgram_ || !mascotProgram_ || !lineProgram_ || !particleProgram_) {
        destroy();
        return false;
    }

    meshViewProjLoc_ = glGetUniformLocation(meshProgram_, "uViewProj");
    meshCameraPosLoc_ = glGetUniformLocation(meshProgram_, "uCameraPos");
    meshTimeLoc_ = glGetUniformLocation(meshProgram_, "uTime");
    meshIsDarkLoc_ = glGetUniformLocation(meshProgram_, "uIsDark");
    meshKeyLightColorLoc_ = glGetUniformLocation(meshProgram_, "uKeyLightColor");
    meshRimLightColorLoc_ = glGetUniformLocation(meshProgram_, "uRimLightColor");
    meshAmbientTintLoc_ = glGetUniformLocation(meshProgram_, "uAmbientTint");
    meshContactLoc_ = glGetUniformLocation(meshProgram_, "uContact");
    meshShadowTintLoc_ = glGetUniformLocation(meshProgram_, "uShadowTint");

    mascotViewProjLoc_ = glGetUniformLocation(mascotProgram_, "uViewProj");
    mascotCamPosLoc_ = glGetUniformLocation(mascotProgram_, "uCamPos");
    mascotCamForwardLoc_ = glGetUniformLocation(mascotProgram_, "uCamForward");
    mascotCamRightLoc_ = glGetUniformLocation(mascotProgram_, "uCamRight");
    mascotCamUpLoc_ = glGetUniformLocation(mascotProgram_, "uCamUp");
    mascotTanHalfFovLoc_ = glGetUniformLocation(mascotProgram_, "uTanHalfFov");
    mascotAspectLoc_ = glGetUniformLocation(mascotProgram_, "uAspect");
    mascotTimeLoc_ = glGetUniformLocation(mascotProgram_, "uTime");
    mascotIsDarkLoc_ = glGetUniformLocation(mascotProgram_, "uIsDark");
    mascotKeyLightLoc_ = glGetUniformLocation(mascotProgram_, "uKeyLight");
    mascotRimLightLoc_ = glGetUniformLocation(mascotProgram_, "uRimLight");
    mascotAmbientLoc_ = glGetUniformLocation(mascotProgram_, "uAmbient");
    mascotShadowLoc_ = glGetUniformLocation(mascotProgram_, "uShadow");
    mascotIdLoc_ = glGetUniformLocation(mascotProgram_, "uMascotId");
    mascotOriginLoc_ = glGetUniformLocation(mascotProgram_, "uOrigin");
    mascotTransformLoc_ = glGetUniformLocation(mascotProgram_, "uTransform");
    mascotAnimLoc_ = glGetUniformLocation(mascotProgram_, "uAnim");
    mascotPrimaryLoc_ = glGetUniformLocation(mascotProgram_, "uPrimary");
    mascotSecondaryLoc_ = glGetUniformLocation(mascotProgram_, "uSecondary");
    mascotAccentLoc_ = glGetUniformLocation(mascotProgram_, "uAccent");
    mascotCreamLoc_ = glGetUniformLocation(mascotProgram_, "uCream");
    mascotInkLoc_ = glGetUniformLocation(mascotProgram_, "uInk");

    lineViewProjLoc_ = glGetUniformLocation(lineProgram_, "uViewProj");
    lineViewportLoc_ = glGetUniformLocation(lineProgram_, "uViewport");
    linePixelRatioLoc_ = glGetUniformLocation(lineProgram_, "uPixelRatio");

    partViewProjLoc_ = glGetUniformLocation(particleProgram_, "uViewProj");
    partTimeLoc_ = glGetUniformLocation(particleProgram_, "uTime");
    partPixelScaleLoc_ = glGetUniformLocation(particleProgram_, "uPixelScale");
    partIsDarkLoc_ = glGetUniformLocation(particleProgram_, "uIsDark");

    glGenVertexArrays(1, &emptyVao_);

    // Mesh VAO/VBO/IBO
    glGenVertexArrays(1, &meshVao_);
    glGenBuffers(1, &meshVbo_);
    glGenBuffers(1, &meshIbo_);
    glBindVertexArray(meshVao_);
    glBindBuffer(GL_ARRAY_BUFFER, meshVbo_);
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, meshIbo_);
    constexpr GLsizei meshStride = static_cast<GLsizei>(sizeof(ZodiacVertex3D));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, meshStride, reinterpret_cast<void*>(offsetof(ZodiacVertex3D, px)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, meshStride, reinterpret_cast<void*>(offsetof(ZodiacVertex3D, nx)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 3, GL_FLOAT, GL_FALSE, meshStride, reinterpret_cast<void*>(offsetof(ZodiacVertex3D, r)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 3, GL_FLOAT, GL_FALSE, meshStride, reinterpret_cast<void*>(offsetof(ZodiacVertex3D, roughness)));

    // Line VAO/VBO
    glGenVertexArrays(1, &lineVao_);
    glGenBuffers(1, &lineVbo_);
    glBindVertexArray(lineVao_);
    glBindBuffer(GL_ARRAY_BUFFER, lineVbo_);
    constexpr GLsizei lineStride = static_cast<GLsizei>(12 * sizeof(float));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<void*>(0));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<void*>(3 * sizeof(float)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 4, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<void*>(6 * sizeof(float)));
    glEnableVertexAttribArray(3);
    glVertexAttribPointer(3, 2, GL_FLOAT, GL_FALSE, lineStride, reinterpret_cast<void*>(10 * sizeof(float)));

    // Particle VAO/VBO
    glGenVertexArrays(1, &particleVao_);
    glGenBuffers(1, &particleVbo_);
    glBindVertexArray(particleVao_);
    glBindBuffer(GL_ARRAY_BUFFER, particleVbo_);
    constexpr GLsizei partStride = static_cast<GLsizei>(sizeof(ZodiacParticle3D));
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 3, GL_FLOAT, GL_FALSE, partStride, reinterpret_cast<void*>(offsetof(ZodiacParticle3D, x)));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 3, GL_FLOAT, GL_FALSE, partStride, reinterpret_cast<void*>(offsetof(ZodiacParticle3D, r)));
    glEnableVertexAttribArray(2);
    glVertexAttribPointer(2, 4, GL_FLOAT, GL_FALSE, partStride, reinterpret_cast<void*>(offsetof(ZodiacParticle3D, size)));

    glBindVertexArray(0);
    ready_ = true;
    return true;
}

void GlZodiacRenderer::uploadMesh(const Zodiac3DScene& scene) {
    if (scene.meshRevision == uploadedMeshRev_) return;
    uploadedMeshRev_ = scene.meshRevision;
    meshIndexCount_ = static_cast<GLsizei>(scene.meshIndices.size());
    if (scene.meshVertices.empty() || scene.meshIndices.empty()) {
        meshIndexCount_ = 0;
        return;
    }
    glBindBuffer(GL_ARRAY_BUFFER, meshVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.meshVertices.size() * sizeof(ZodiacVertex3D)),
        scene.meshVertices.data(),
        GL_DYNAMIC_DRAW
    );
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, meshIbo_);
    glBufferData(
        GL_ELEMENT_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.meshIndices.size() * sizeof(std::uint32_t)),
        scene.meshIndices.data(),
        GL_DYNAMIC_DRAW
    );
}

void GlZodiacRenderer::uploadLines(const Zodiac3DScene& scene) {
    if (scene.linesRevision == uploadedLinesRev_) return;
    uploadedLinesRev_ = scene.linesRevision;
    const std::size_t segCount = scene.lines.size() / 2;
    if (segCount == 0) {
        lineVertexCount_ = 0;
        return;
    }
    lineExpanded_.clear();
    lineExpanded_.reserve(segCount * 6 * 12);

    auto pushVert = [this](const ZodiacLine3D& v, const ZodiacLine3D& other, float side, float edge) {
        lineExpanded_.push_back(v.x);
        lineExpanded_.push_back(v.y);
        lineExpanded_.push_back(v.z);
        lineExpanded_.push_back(other.x);
        lineExpanded_.push_back(other.y);
        lineExpanded_.push_back(other.z);
        lineExpanded_.push_back(v.r);
        lineExpanded_.push_back(v.g);
        lineExpanded_.push_back(v.b);
        lineExpanded_.push_back(v.a);
        lineExpanded_.push_back(side);
        lineExpanded_.push_back(v.width * edge);
    };

    for (std::size_t i = 0; i < segCount; ++i) {
        const auto& a = scene.lines[i * 2];
        const auto& b = scene.lines[i * 2 + 1];
        pushVert(a, b, -1.0F, 1.0F);
        pushVert(a, b, 1.0F, 1.0F);
        pushVert(b, a, -1.0F, -1.0F);
        pushVert(a, b, 1.0F, 1.0F);
        pushVert(b, a, 1.0F, -1.0F);
        pushVert(b, a, -1.0F, -1.0F);
    }

    lineVertexCount_ = static_cast<GLsizei>(segCount * 6);
    glBindBuffer(GL_ARRAY_BUFFER, lineVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(lineExpanded_.size() * sizeof(float)),
        lineExpanded_.data(),
        GL_DYNAMIC_DRAW
    );
}

void GlZodiacRenderer::uploadParticles(const Zodiac3DScene& scene) {
    if (scene.particlesRevision == uploadedParticlesRev_) return;
    uploadedParticlesRev_ = scene.particlesRevision;
    particleCount_ = static_cast<GLsizei>(scene.particles.size());
    if (scene.particles.empty()) return;
    glBindBuffer(GL_ARRAY_BUFFER, particleVbo_);
    glBufferData(
        GL_ARRAY_BUFFER,
        static_cast<GLsizeiptr>(scene.particles.size() * sizeof(ZodiacParticle3D)),
        scene.particles.data(),
        GL_DYNAMIC_DRAW
    );
}

void GlZodiacRenderer::draw(const Zodiac3DScene& scene, GLuint sceneFramebuffer, int width, int height) {
    if (!ensureInitialized()) return;

    glBindFramebuffer(GL_FRAMEBUFFER, sceneFramebuffer);
    glViewport(0, 0, width, height);

    uploadMesh(scene);
    uploadLines(scene);
    uploadParticles(scene);

    const float aspect = static_cast<float>(width) / static_cast<float>(std::max(1, height));
    // 窄屏按宽度保留取景空间，网格与 SDF 射线共用同一个投影。
    const float tanHalfFov = std::tan(scene.fovDegrees * kDegToRad * 0.5F)
        * std::max(1.0F, 0.48F / std::max(aspect, 0.01F));
    const float fovRad = 2.0F * std::atan(tanHalfFov);
    const Mat4 proj = Mat4::perspective(fovRad, aspect, 0.15F, 60.0F);
    const Mat4 view = Mat4::lookAt(scene.cameraPos, scene.cameraTarget, scene.cameraUp);
    const Mat4 viewProj = proj * view;

    // 1. 干支浑天罗盘 3D 实体（清空深度缓冲，保持全透明背景）
    glEnable(GL_DEPTH_TEST);
    glDepthFunc(GL_LEQUAL);
    glDepthMask(GL_TRUE);
    glClear(GL_DEPTH_BUFFER_BIT);
    glDisable(GL_BLEND);
    glEnable(GL_CULL_FACE);
    glCullFace(GL_BACK);
    glFrontFace(GL_CCW);

    if (meshIndexCount_ > 0) {
        glUseProgram(meshProgram_);
        glUniformMatrix4fv(meshViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform3f(meshCameraPosLoc_, scene.cameraPos.x, scene.cameraPos.y, scene.cameraPos.z);
        glUniform1f(meshTimeLoc_, scene.time);
        glUniform1f(meshIsDarkLoc_, scene.isDarkTheme);
        glUniform4fv(meshKeyLightColorLoc_, 1, scene.keyLightColor.data());
        glUniform4fv(meshRimLightColorLoc_, 1, scene.rimLightColor.data());
        glUniform4fv(meshAmbientTintLoc_, 1, scene.ambientTint.data());
        glUniform2f(meshContactLoc_, std::abs(scene.mascots[0].position.x), scene.mascots[0].bounce);
        glUniform4fv(meshShadowTintLoc_, 1, scene.shadowTint.data());
        glBindVertexArray(meshVao_);
        glDrawElements(GL_TRIANGLES, meshIndexCount_, GL_UNSIGNED_INT, nullptr);
    }

    // 2. 生肖 SDF，写入片元深度。
    const std::uint32_t mascotCount = std::min<std::uint32_t>(scene.mascotCount, Zodiac3DScene::kMaxMascots);
    if (mascotCount > 0) {
        glDisable(GL_CULL_FACE);
        glEnable(GL_DEPTH_TEST);
        glDepthFunc(GL_LEQUAL);
        glDepthMask(GL_TRUE);
        glDisable(GL_BLEND);

        const Vec3 camFwd = normalize3({
            scene.cameraTarget.x - scene.cameraPos.x,
            scene.cameraTarget.y - scene.cameraPos.y,
            scene.cameraTarget.z - scene.cameraPos.z,
        });
        const Vec3 camRight = normalize3(cross3(camFwd, scene.cameraUp));
        const Vec3 camUp = normalize3(cross3(camRight, camFwd));

        glUseProgram(mascotProgram_);
        glUniformMatrix4fv(mascotViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform3f(mascotCamPosLoc_, scene.cameraPos.x, scene.cameraPos.y, scene.cameraPos.z);
        glUniform3f(mascotCamForwardLoc_, camFwd.x, camFwd.y, camFwd.z);
        glUniform3f(mascotCamRightLoc_, camRight.x, camRight.y, camRight.z);
        glUniform3f(mascotCamUpLoc_, camUp.x, camUp.y, camUp.z);
        glUniform1f(mascotTanHalfFovLoc_, tanHalfFov);
        glUniform1f(mascotAspectLoc_, aspect);
        glUniform1f(mascotTimeLoc_, scene.time);
        glUniform1f(mascotIsDarkLoc_, scene.isDarkTheme);
        glUniform4fv(mascotKeyLightLoc_, 1, scene.keyLightColor.data());
        glUniform4fv(mascotRimLightLoc_, 1, scene.rimLightColor.data());
        glUniform4fv(mascotAmbientLoc_, 1, scene.ambientTint.data());
        glUniform4fv(mascotShadowLoc_, 1, scene.shadowTint.data());

        glBindVertexArray(emptyVao_);
        for (std::uint32_t i = 0; i < mascotCount; ++i) {
            const auto& m = scene.mascots[i];
            glUniform1i(mascotIdLoc_, m.zodiacIndex);
            glUniform3f(mascotOriginLoc_, m.position.x, m.position.y, m.position.z);
            glUniform4f(mascotTransformLoc_, m.yawRad, m.scale, m.bounce, m.blink);
            glUniform4f(mascotAnimLoc_, m.energyGlow, m.animPhase, 0.0F, 0.0F);
            glUniform4fv(mascotPrimaryLoc_, 1, m.primaryColor.data());
            glUniform4fv(mascotSecondaryLoc_, 1, m.secondaryColor.data());
            glUniform4fv(mascotAccentLoc_, 1, m.accentColor.data());
            glUniform4fv(mascotCreamLoc_, 1, m.creamColor.data());
            glUniform4fv(mascotInkLoc_, 1, m.inkColor.data());
            glDrawArrays(GL_TRIANGLES, 0, 3);
        }
    }

    // 3. 透明能量法阵线带 & 五行灵气粒子（开启深度测试、关闭深度写入，预乘透明融合）
    glDisable(GL_CULL_FACE);
    glDepthMask(GL_FALSE);
    glEnable(GL_BLEND);
    glBlendFuncSeparate(GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);

    const float pixelRatio = std::max(1.0F, static_cast<float>(std::min(width, height)) / 420.0F);
    if (lineVertexCount_ > 0) {
        glUseProgram(lineProgram_);
        glUniformMatrix4fv(lineViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform2f(lineViewportLoc_, static_cast<float>(width), static_cast<float>(height));
        glUniform1f(linePixelRatioLoc_, pixelRatio);
        glBindVertexArray(lineVao_);
        glDrawArrays(GL_TRIANGLES, 0, lineVertexCount_);
    }

    if (particleCount_ > 0) {
        glUseProgram(particleProgram_);
        glUniformMatrix4fv(partViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
        glUniform1f(partTimeLoc_, scene.time);
        glUniform1f(partPixelScaleLoc_, static_cast<float>(std::min(width, height)) * 0.22F);
        glUniform1f(partIsDarkLoc_, scene.isDarkTheme);
        glBindVertexArray(particleVao_);
        glDrawArrays(GL_POINTS, 0, particleCount_);
    }

    // 恢复默认渲染状态
    glBindVertexArray(0);
    glDepthMask(GL_TRUE);
    glDisable(GL_DEPTH_TEST);
    glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
}

void GlZodiacRenderer::destroy() {
    if (meshProgram_ != 0) glDeleteProgram(meshProgram_);
    if (mascotProgram_ != 0) glDeleteProgram(mascotProgram_);
    if (lineProgram_ != 0) glDeleteProgram(lineProgram_);
    if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    if (meshVbo_ != 0) glDeleteBuffers(1, &meshVbo_);
    if (meshIbo_ != 0) glDeleteBuffers(1, &meshIbo_);
    if (meshVao_ != 0) glDeleteVertexArrays(1, &meshVao_);
    if (lineVbo_ != 0) glDeleteBuffers(1, &lineVbo_);
    if (lineVao_ != 0) glDeleteVertexArrays(1, &lineVao_);
    if (particleVbo_ != 0) glDeleteBuffers(1, &particleVbo_);
    if (particleVao_ != 0) glDeleteVertexArrays(1, &particleVao_);
    meshProgram_ = mascotProgram_ = lineProgram_ = particleProgram_ = 0;
    emptyVao_ = meshVbo_ = meshIbo_ = meshVao_ = 0;
    lineVbo_ = lineVao_ = 0;
    particleVbo_ = particleVao_ = 0;
    meshIndexCount_ = lineVertexCount_ = particleCount_ = 0;
    uploadedMeshRev_ = uploadedLinesRev_ = uploadedParticlesRev_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
