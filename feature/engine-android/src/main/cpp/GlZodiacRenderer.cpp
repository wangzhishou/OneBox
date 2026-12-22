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
    vec3 finalColor = min(baseLit + spec * uKeyLightColor.rgb + rimGlow + emissiveColor, vec3(mix(1.04, 1.85, uIsDark)));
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

float sdBox(vec3 p, vec3 b) {
    vec3 q = abs(p) - b;
    return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0);
}

// 材质编码:
// 1.0 = 主体潮玩玉瓷/丝绒   2.0 = 奶油柔色/肚皮/嘴套   3.0 = 强调色/耳朵/角/纹饰
// 4.0 = 黑曜石水灵大眼     5.0 = 发光赛博宝石/龙珠/金箍/王字  6.0 = 精致小鼻头/嘴喙

vec2 opU(vec2 a, vec2 b) {
    return a.x < b.x ? a : b;
}

vec2 opSmoothU(vec2 a, vec2 b, float k) {
    float h = clamp(0.5 + 0.5 * (b.x - a.x) / k, 0.0, 1.0);
    float d = mix(b.x, a.x, h) - k * h * (1.0 - h);
    float m = (a.x < b.x) ? a.y : b.y;
    return vec2(d, m);
}

// ─── 统一高颜值「麻薯娃娃脸 + 梨形盲盒身」骨架 ───────────────────────────────

float sdKawaiiHead(vec3 p, float headY, vec3 topR, float cheekSpread, float cheekR) {
    vec3 hp = p - vec3(0.0, headY, 0.0);
    float top = sdEllipsoid(hp - vec3(0.0, 0.05, 0.0), topR);
    // 软萌婴儿肥双颊：让脸型呈治愈梨形团子轮廓，而非死板圆球
    vec3 cp = vec3(abs(hp.x), hp.y, hp.z);
    float cheeks = sdEllipsoid(cp - vec3(cheekSpread, -0.09, 0.06), vec3(cheekR, cheekR * 0.86, cheekR * 0.92));
    float chin = sdEllipsoid(hp - vec3(0.0, -0.17, 0.14), vec3(topR.x * 0.58, 0.19, topR.z * 0.62));
    float d = smin(top, cheeks, 0.17);
    d = smin(d, chin, 0.15);
    return d;
}

float sdChibiBody(vec3 p, float bodyY, float t) {
    vec3 bp = p - vec3(0.0, bodyY, -0.02);
    // 坐姿梨形胖团子身
    float torso = sdRoundCone(bp, vec3(0.0, -0.20, 0.02), vec3(0.0, 0.25, 0.0), 0.39, 0.26);
    float hip = sdEllipsoid(bp - vec3(0.0, -0.22, 0.03), vec3(0.40, 0.28, 0.37));
    float d = smin(torso, hip, 0.16);

    // 软萌小短手（微抬轻摆，无缝融入肩膀！）
    float armWave = sin(t * 2.6 + uAnim.y) * 0.04;
    vec3 sp = vec3(abs(bp.x), bp.y, bp.z);
    float arm = sdRoundCone(sp, vec3(0.26, 0.16, 0.03), vec3(0.45, -0.02 + armWave, 0.17), 0.11, 0.095);
    d = smin(d, arm, 0.10);

    // 软乎乎向前微翘的小脚丫
    float foot = sdEllipsoid(sp - vec3(0.18, -0.43, 0.14), vec3(0.135, 0.10, 0.175));
    d = smin(d, foot, 0.07);
    return d;
}

// 精雕五官：柔和眼窝 + 黑曜石水灵萌眼 + 微笑 ω 猫嘴 + 精致小鼻头
vec2 addKawaiiFaceDetails(
    vec3 p,
    vec2 base,
    float headY,
    float eyeX,
    float eyeY,
    float eyeZ,
    float eyeRadius,
    float noseY,
    float noseZ,
    bool hasSmile,
    bool hasNose
) {
    vec3 hp = p - vec3(0.0, headY, 0.0);
    vec3 sym = vec3(abs(hp.x), hp.y, hp.z);

    // 1. 柔和微凹眼眶，让眼睛自然嵌进脸颊而不是生硬贴在表面
    float socket = sdEllipsoid(sym - vec3(eyeX, eyeY, eyeZ + 0.015), vec3(eyeRadius * 1.15, eyeRadius * 1.18, eyeRadius * 0.72));
    base.x = smax(base.x, -socket, 0.028);

    // 2. 俏皮 ω 微笑猫嘴（两段极精致对称凹弧）
    if (hasSmile) {
        vec3 mp = vec3(abs(hp.x) - 0.056, hp.y - (noseY - 0.075), hp.z - (noseZ - 0.015));
        float arc = abs(length(mp.xy) - 0.056) - 0.008;
        float cut = max(arc, mp.y - 0.008); // 只保留下半微笑圆弧
        float mouthGroove = length(vec2(max(cut, 0.0), mp.z)) - 0.016;
        base.x = smax(base.x, -mouthGroove, 0.014);
    }

    // 3. 镜面黑曜石大萌眼（支持眨眼压扁）
    float blink = clamp(uTransform.w, 0.0, 1.0);
    float eyeScaleY = max(0.16, 1.0 - blink * 0.84);
    float eye = sdEllipsoid(
        sym - vec3(eyeX, eyeY, eyeZ),
        vec3(eyeRadius * 0.94, eyeRadius * 1.08 * eyeScaleY, eyeRadius * 0.78)
    );
    vec2 res = opU(base, vec2(eye, 4.0));

    // 4. 精致圆润小鼻头
    if (hasNose) {
        float nose = sdEllipsoid(hp - vec3(0.0, noseY, noseZ), vec3(0.058, 0.042, 0.046));
        res = opSmoothU(res, vec2(nose, 6.0), 0.015);
    }

    return res;
}

// 潮流微发光能量小围巾/玉环领结
vec2 addTrendyCollar(vec3 p, vec2 res, float collarY) {
    vec3 cp = p - vec3(0.0, collarY, 0.0);
    vec3 rotCp = cp;
    rotCp.yz = rot2(0.12) * rotCp.yz;
    float scarf = sdTorus(rotCp, vec2(0.285, 0.052));
    // 正中精致发光小宝石吊坠
    float gem = sdEllipsoid(cp - vec3(0.0, -0.055, 0.31), vec3(0.068, 0.068, 0.048));
    res = opU(res, vec2(scarf, 3.0));
    res = opU(res, vec2(gem, 5.0));
    return res;
}

// ─── 十二生肖独家高精度 SDF 雕刻地图 ──────────────────────────────────────────

vec2 mapMascot(vec3 p) {
    float t = uTime + uAnim.y;
    float wiggle = sin(t * 3.0) * 0.05;
    float wag = sin(t * 4.2) * 0.10;
    vec3 sym = vec3(abs(p.x), p.y, p.z);

    // 4 = 辰龙：专属 S 形无接缝盘绕玉瓷神龙（零塑料拼接，超级可爱又酷！）
    if (uMascotId == 4) {
        float head = sdKawaiiHead(p, 0.42, vec3(0.45, 0.39, 0.44), 0.24, 0.25);
        // 微翘圆润小龙吻（无缝融入娃娃脸）
        float snout = sdEllipsoid(p - vec3(0.0, 0.30, 0.38), vec3(0.23, 0.15, 0.19));
        float body = smin(head, snout, 0.14);

        // S 形丝滑盘绕龙身（5 段平滑融合 RoundCone，绝无 Z-fighting！）
        vec3 n0 = vec3(0.0, 0.14, 0.00);
        vec3 n1 = vec3(0.32, -0.06, -0.14);
        vec3 n2 = vec3(0.22, -0.36, -0.24);
        vec3 n3 = vec3(-0.26, -0.52, -0.04);
        vec3 n4 = vec3(-0.32, -0.68, 0.28);
        vec3 n5 = vec3(0.16, -0.74, 0.38);
        float seg = sdRoundCone(p, n0, n1, 0.22, 0.20);
        seg = smin(seg, sdRoundCone(p, n1, n2, 0.20, 0.18), 0.14);
        seg = smin(seg, sdRoundCone(p, n2, n3, 0.18, 0.16), 0.14);
        seg = smin(seg, sdRoundCone(p, n3, n4, 0.16, 0.13), 0.13);
        seg = smin(seg, sdRoundCone(p, n4, n5, 0.13, 0.075), 0.12);
        body = smin(body, seg, 0.15);

        // 萌萌小龙爪抱胸前
        float paw = sdEllipsoid(sym - vec3(0.24, -0.04, 0.26), vec3(0.10, 0.085, 0.11));
        body = smin(body, paw, 0.08);

        // 小圆龙耳
        float ear = sdRoundCone(sym, vec3(0.36, 0.50, -0.05), vec3(0.56, 0.56 + wiggle, -0.14), 0.075, 0.025);
        body = smin(body, ear, 0.08);

        vec2 res = vec2(body, 1.0);

        // 水晶分叉玉鹿角（丝滑无缝）
        float antlerMain = sdRoundCone(sym, vec3(0.17, 0.72, -0.02), vec3(0.34, 1.12, -0.10), 0.062, 0.026);
        float antlerFork = sdRoundCone(sym, vec3(0.25, 0.90, -0.06), vec3(0.45, 0.99, 0.01), 0.040, 0.018);
        float antler = smin(antlerMain, antlerFork, 0.05);
        res = opSmoothU(res, vec2(antler, 3.0), 0.04);

        // 飘逸流光龙须
        float wWave = sin(t * 3.4) * 0.04;
        float whisker = sdRoundCone(sym, vec3(0.17, 0.29, 0.48), vec3(0.48, 0.23 + wWave, 0.36), 0.028, 0.012);
        res = opSmoothU(res, vec2(whisker, 5.0), 0.02);

        // 发光背脊小龙鳍
        float fin1 = sdEllipsoid(p - vec3(0.36, 0.04, -0.22), vec3(0.05, 0.09, 0.08));
        float fin2 = sdEllipsoid(p - vec3(0.30, -0.24, -0.32), vec3(0.05, 0.08, 0.08));
        float fin3 = sdEllipsoid(p - vec3(-0.18, -0.44, -0.16), vec3(0.05, 0.08, 0.08));
        float fins = min(fin1, min(fin2, fin3));
        res = opSmoothU(res, vec2(fins, 5.0), 0.03);

        // 悬浮在身前缓慢绕轨的璀璨龙珠 + 微型旋转光环
        vec3 orbPos = vec3(sin(t * 1.4) * 0.08, -0.26 + cos(t * 2.0) * 0.04, 0.56);
        float orb = sdSphere(p - orbPos, 0.145);
        vec3 rp = p - orbPos;
        rp.xy = rot2(t * 1.2) * rp.xy;
        rp.yz = rot2(0.75) * rp.yz;
        float orbRing = sdTorus(rp, vec2(0.22, 0.016));
        res = opU(res, vec2(min(orb, orbRing), 5.0));

        res = addKawaiiFaceDetails(p, res, 0.42, 0.185, 0.02, 0.41, 0.098, -0.07, 0.53, true, true);
        return res;
    }

    // 5 = 巳蛇：超级治愈的甜筒螺旋盘踞小灵蛇 + 迷你发光小皇冠
    if (uMascotId == 5) {
        float head = sdKawaiiHead(p, 0.36, vec3(0.45, 0.36, 0.44), 0.24, 0.24);
        // 双圈丝滑圆润螺旋盘身
        vec3 q0 = vec3(0.0, 0.14, 0.02);
        vec3 q1 = vec3(0.34, -0.08, 0.12);
        vec3 q2 = vec3(0.18, -0.28, -0.30);
        vec3 q3 = vec3(-0.34, -0.44, -0.14);
        vec3 q4 = vec3(-0.22, -0.58, 0.34);
        vec3 q5 = vec3(0.32, -0.66, 0.24);
        vec3 q6 = vec3(0.16, -0.72, -0.24);
        float coil = sdRoundCone(p, q0, q1, 0.21, 0.20);
        coil = smin(coil, sdRoundCone(p, q1, q2, 0.20, 0.19), 0.15);
        coil = smin(coil, sdRoundCone(p, q2, q3, 0.19, 0.18), 0.15);
        coil = smin(coil, sdRoundCone(p, q3, q4, 0.18, 0.16), 0.15);
        coil = smin(coil, sdRoundCone(p, q4, q5, 0.16, 0.13), 0.14);
        coil = smin(coil, sdRoundCone(p, q5, q6, 0.13, 0.07), 0.12);
        float body = smin(head, coil, 0.16);
        vec2 res = vec2(body, 1.0);

        // 头顶精致发光三尖小皇冠
        vec3 cp = p - vec3(0.0, 0.72, 0.03);
        float crownBase = sdTorus(cp, vec2(0.14, 0.028));
        float spireMid = sdRoundCone(cp, vec3(0.0, 0.0, 0.12), vec3(0.0, 0.14, 0.13), 0.038, 0.012);
        float spireSide = sdRoundCone(vec3(abs(cp.x), cp.y, cp.z), vec3(0.11, 0.0, 0.06), vec3(0.14, 0.10, 0.07), 0.032, 0.010);
        float crown = smin(crownBase, min(spireMid, spireSide), 0.025);
        res = opU(res, vec2(crown, 5.0));

        // 俏皮小粉舌尖
        float tOut = 0.45 + 0.03 * sin(t * 4.5);
        float tongue = sdCapsule(p, vec3(0.0, 0.23, 0.40), vec3(0.0, 0.19, tOut + 0.08), 0.022);
        res = opSmoothU(res, vec2(tongue, 6.0), 0.01);

        res = addKawaiiFaceDetails(p, res, 0.36, 0.19, 0.01, 0.41, 0.10, -0.07, 0.46, true, false);
        return res;
    }

    // ─── 其余 10 只生肖共享「黄金比例盲盒娃娃脸 + 梨形团子身」并各自精雕标志特征 ─
    float headY = 0.36;
    float headD = sdKawaiiHead(p, headY, vec3(0.46, 0.42, 0.44), 0.25, 0.26);
    float bodyD = sdChibiBody(p, -0.32, t);
    float mainD = smin(headD, bodyD, 0.13);

    vec2 res = vec2(mainD, 1.0);
    bool wantSmile = true;
    bool wantNose = true;
    float noseY = -0.08;
    float noseZ = 0.46;

    if (uMascotId == 0) {
        // 🐭 子鼠：超大圆润米奇耳（带软萌内耳凹槽）+ 怀抱发光金元宝灵珠 + 细卷灵尾
        vec3 ep = sym - vec3(0.41, 0.72, -0.02);
        ep.xy = rot2(-0.22 + wiggle * 0.5) * ep.xy;
        float outerEar = sdEllipsoid(ep, vec3(0.26, 0.26, 0.095));
        float innerScoop = sdEllipsoid(ep - vec3(0.0, 0.0, 0.085), vec3(0.18, 0.18, 0.065));
        float ear = smax(outerEar, -innerScoop, 0.035);
        res.x = smin(res.x, ear, 0.09);

        // 怀抱璀璨小金珠
        float pearl = sdEllipsoid(p - vec3(0.0, -0.26, 0.42), vec3(0.145, 0.125, 0.13));
        res = opU(res, vec2(pearl, 5.0));

        // 弯曲长鼠尾
        float tail = sdRoundCone(p, vec3(0.0, -0.52, -0.32), vec3(0.28 + wag, -0.44, -0.56), 0.048, 0.030);
        tail = smin(tail, sdRoundCone(p, vec3(0.28 + wag, -0.44, -0.56), vec3(0.42 + wag, -0.16, -0.46), 0.030, 0.018), 0.06);
        res = opSmoothU(res, vec2(tail, 3.0), 0.05);
    } else if (uMascotId == 1) {
        // 🐮 丑牛：优雅弯月双玉角 + 奶油大萌嘴套 + 精致鎏金小鼻环 + 侧伸小牛耳
        float muzzle = sdEllipsoid(p - vec3(0.0, 0.21, 0.36), vec3(0.27, 0.17, 0.18));
        res.x = smin(res.x, muzzle, 0.10);
        // 侧伸圆萌牛耳
        float ear = sdRoundCone(sym, vec3(0.40, 0.49, -0.02), vec3(0.62, 0.43 + wiggle, 0.0), 0.082, 0.048);
        res.x = smin(res.x, ear, 0.08);
        // 优雅弯月玉角
        float h1 = sdRoundCone(sym, vec3(0.24, 0.68, 0.02), vec3(0.45, 0.86, 0.06), 0.078, 0.052);
        float h2 = sdRoundCone(sym, vec3(0.45, 0.86, 0.06), vec3(0.37, 1.05, 0.09), 0.052, 0.020);
        res = opSmoothU(res, vec2(smin(h1, h2, 0.06), 2.0), 0.04);
        // 精致鎏金小鼻环
        vec3 np = p - vec3(0.0, 0.12, 0.51);
        np.yz = rot2(1.57) * np.yz;
        float ring = sdTorus(np, vec2(0.075, 0.020));
        res = opU(res, vec2(ring, 5.0));
        // 额头一撮呆萌卷毛
        float tuft = sdEllipsoid(p - vec3(0.0, 0.77, 0.12), vec3(0.11, 0.09, 0.10));
        res = opSmoothU(res, vec2(tuft, 3.0), 0.05);
        wantNose = false;
        noseY = -0.10;
        noseZ = 0.52;
    } else if (uMascotId == 2) {
        // 🐯 寅虎：圆萌虎耳 + 额头精致发光「王」字纹 + 粗圆傲娇大虎尾
        vec3 ep = sym - vec3(0.35, 0.72, -0.02);
        float outerEar = sdEllipsoid(ep, vec3(0.165, 0.165, 0.09));
        float innerEar = sdEllipsoid(ep - vec3(0.0, 0.0, 0.07), vec3(0.10, 0.10, 0.06));
        res.x = smin(res.x, smax(outerEar, -innerEar, 0.025), 0.07);

        // 额头立体微发光「王」字（贴合额头弧面，绝不突兀！）
        vec3 wp = p - vec3(0.0, 0.61, 0.405);
        wp.yz = rot2(-0.22) * wp.yz;
        float w1 = sdBox(wp - vec3(0.0, 0.068, 0.0), vec3(0.095, 0.016, 0.018)) - 0.008;
        float w2 = sdBox(wp - vec3(0.0, 0.0, 0.01), vec3(0.076, 0.015, 0.018)) - 0.008;
        float w3 = sdBox(wp - vec3(0.0, -0.068, 0.012), vec3(0.095, 0.016, 0.018)) - 0.008;
        float w4 = sdBox(wp - vec3(0.0, 0.0, 0.008), vec3(0.016, 0.072, 0.018)) - 0.008;
        float wang = min(min(w1, w2), min(w3, w4));
        res = opU(res, vec2(wang, 5.0));

        // 粗圆傲娇虎尾
        float tail = sdRoundCone(p, vec3(0.0, -0.50, -0.32), vec3(0.24 + wag, -0.34, -0.56), 0.072, 0.062);
        tail = smin(tail, sdRoundCone(p, vec3(0.24 + wag, -0.34, -0.56), vec3(0.30 + wag, -0.05, -0.50), 0.062, 0.052), 0.07);
        res.x = smin(res.x, tail, 0.07);
    } else if (uMascotId == 3) {
        // 🐰 卯兔：爆款左立右微折软萌大长兔耳（带柔美内耳凹槽）+ 超蓬松大棉球尾！
        // 左耳高高微弧翘起
        float leftE = sdRoundCone(p, vec3(-0.18, 0.70, 0.0), vec3(-0.26 - wiggle * 0.4, 1.28, 0.04), 0.125, 0.088);
        float leftScoop = sdRoundCone(p, vec3(-0.18, 0.76, 0.085), vec3(-0.25 - wiggle * 0.4, 1.22, 0.115), 0.070, 0.048);
        leftE = smax(leftE, -leftScoop, 0.028);

        // 右耳从半腰俏皮垂折（超级软萌！）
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
        // 🐴 午马：精致独角兽感 Q 萌小马 + 丝滑波浪流光鬃毛 + 竖直灵耳 + 飞扬马尾！
        float muzzle = sdEllipsoid(p - vec3(0.0, 0.23, 0.37), vec3(0.22, 0.15, 0.21));
        res.x = smin(res.x, muzzle, 0.12);
        // 竖直精致小马耳（带柔美内凹槽）
        float ear = sdRoundCone(sym, vec3(0.23, 0.70, 0.0), vec3(0.32, 1.04 + wiggle * 0.4, 0.03), 0.088, 0.030);
        float earScoop = sdRoundCone(sym, vec3(0.23, 0.74, 0.065), vec3(0.30, 0.98 + wiggle * 0.4, 0.075), 0.046, 0.018);
        res.x = smin(res.x, smax(ear, -earScoop, 0.022), 0.08);

        // 额头丝滑流光卷刘海 + 脑后三层波浪大鬃毛（超级飘逸！）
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
        noseY = -0.10;
        noseZ = 0.54;
    } else if (uMascotId == 7) {
        // 🐑 未羊：蓬松错落云朵卷毛头顶 + 饱满圆润螺旋大卷羊角 + 软萌垂耳！
        float cloud = sdSphere(p - vec3(0.0, 0.80, 0.14), 0.165);
        cloud = smin(cloud, sdSphere(sym - vec3(0.15, 0.77, 0.12), 0.135), 0.055);
        cloud = smin(cloud, sdSphere(sym - vec3(0.24, 0.70, 0.04), 0.115), 0.055);
        cloud = smin(cloud, sdSphere(p - vec3(0.0, 0.83, -0.02), 0.160), 0.060);
        res = opSmoothU(res, vec2(cloud, 2.0), 0.035);

        // 饱满圆润对称螺旋卷羊角
        float h1 = sdRoundCone(sym, vec3(0.28, 0.68, -0.02), vec3(0.49, 0.80, -0.06), 0.105, 0.088);
        float h2 = sdRoundCone(sym, vec3(0.49, 0.80, -0.06), vec3(0.58, 0.56, -0.08), 0.088, 0.072);
        float h3 = sdRoundCone(sym, vec3(0.58, 0.56, -0.08), vec3(0.48, 0.39, 0.08), 0.072, 0.048);
        float horn = smin(h1, smin(h2, h3, 0.055), 0.055);
        res = opSmoothU(res, vec2(horn, 3.0), 0.035);

        // 软萌小垂耳
        float ear = sdRoundCone(sym, vec3(0.41, 0.41, 0.04), vec3(0.54, 0.25, 0.08), 0.072, 0.052);
        res.x = smin(res.x, ear, 0.06);
        float tail = sdSphere(p - vec3(0.0, -0.48, -0.40), 0.13);
        res = opSmoothU(res, vec2(tail, 2.0), 0.05);
    } else if (uMascotId == 8) {
        // 🐵 申猴：大招风圆耳 + 悬浮发光齐天金箍（带璀璨额心宝石！）+ 卷曲俏皮猴尾
        vec3 ep = sym - vec3(0.48, 0.38, -0.02);
        float outerEar = sdEllipsoid(ep, vec3(0.165, 0.185, 0.085));
        float innerEar = sdEllipsoid(ep - vec3(0.0, 0.0, 0.065), vec3(0.105, 0.12, 0.055));
        res.x = smin(res.x, smax(outerEar, -innerEar, 0.028), 0.07);

        // 悬浮发光齐天金箍 + 额心星辉宝石
        vec3 hp = p - vec3(0.0, 0.80 + sin(t * 2.8) * 0.02, 0.02);
        hp.yz = rot2(0.12) * hp.yz;
        float circlet = sdTorus(hp, vec2(0.31, 0.030));
        float jewel = sdEllipsoid(hp - vec3(0.0, 0.02, 0.31), vec3(0.062, 0.078, 0.052));
        res = opU(res, vec2(smin(circlet, jewel, 0.025), 5.0));

        // 卷曲灵动猴尾
        float tail = sdRoundCone(p, vec3(0.0, -0.50, -0.32), vec3(0.30 + wag, -0.42, -0.56), 0.048, 0.040);
        tail = smin(tail, sdRoundCone(p, vec3(0.30 + wag, -0.42, -0.56), vec3(0.38 + wag, -0.08, -0.50), 0.040, 0.034), 0.06);
        tail = smin(tail, sdRoundCone(p, vec3(0.38 + wag, -0.08, -0.50), vec3(0.24 + wag, 0.02, -0.42), 0.034, 0.026), 0.05);
        res.x = smin(res.x, tail, 0.06);
    } else if (uMascotId == 9) {
        // 🐔 酉鸡：元气三瓣软萌鸡冠 + 圆润小尖喙 + 两侧贴身小萌翼 + 三片扇形翘尾羽！
        float c1 = sdEllipsoid(p - vec3(0.0, 0.83, 0.14), vec3(0.078, 0.145, 0.105));
        float c2 = sdEllipsoid(p - vec3(0.0, 0.88, -0.01), vec3(0.082, 0.175, 0.115));
        float c3 = sdEllipsoid(p - vec3(0.0, 0.80, -0.15), vec3(0.075, 0.135, 0.100));
        float comb = smin(c1, smin(c2, c3, 0.07), 0.07);
        res = opSmoothU(res, vec2(comb, 3.0), 0.04);

        // 圆润可爱小喙
        float beak = sdRoundCone(p, vec3(0.0, 0.29, 0.40), vec3(0.0, 0.25, 0.56), 0.078, 0.024);
        res = opSmoothU(res, vec2(beak, 6.0), 0.02);

        // 振翅小萌翼
        float flap = sin(t * 4.5) * 0.08;
        float wing = sdEllipsoid(sym - vec3(0.42, -0.26 + flap, -0.02), vec3(0.11, 0.22, 0.14));
        res = opSmoothU(res, vec2(wing, 3.0), 0.07);

        // 三片扇形高翘尾羽
        float fMid = sdRoundCone(p, vec3(0.0, -0.44, -0.34), vec3(0.0, -0.02, -0.68), 0.072, 0.048);
        float fSide = sdRoundCone(sym, vec3(0.04, -0.44, -0.34), vec3(0.24, -0.10, -0.64), 0.065, 0.042);
        res = opSmoothU(res, vec2(smin(fMid, fSide, 0.06), 3.0), 0.06);
        wantSmile = false;
        wantNose = false;
    } else if (uMascotId == 10) {
        // 🐶 戌狗：超治愈丝滑大垂耳 + 软萌小嘴套 + 欢快摇摆小翘尾！
        float ear = sdRoundCone(sym, vec3(0.36, 0.62, 0.02), vec3(0.50 + wiggle * 0.35, 0.18, 0.09), 0.125, 0.115);
        res.x = smin(res.x, ear, 0.10);
        float muzzle = sdEllipsoid(p - vec3(0.0, 0.24, 0.37), vec3(0.19, 0.13, 0.15));
        res.x = smin(res.x, muzzle, 0.09);
        float tail = sdRoundCone(p, vec3(0.0, -0.48, -0.34), vec3(wag * 1.5, -0.18, -0.56), 0.072, 0.052);
        res.x = smin(res.x, tail, 0.07);
        noseY = -0.07;
        noseZ = 0.50;
    } else {
        // 🐷 亥猪：软萌前折扇形大猪耳 + 无缝融出粉嫩椭圆猪鼻（带凹雕双鼻孔！）+ 螺旋卷尾
        vec3 ep = sym - vec3(0.40, 0.66, 0.08);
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
        vec3 tp = p - vec3(0.0, -0.44, -0.43);
        tp.yz = rot2(1.45) * tp.yz;
        float tail = sdTorus(tp, vec2(0.078, 0.028));
        res = opSmoothU(res, vec2(tail, 6.0), 0.04);
        wantNose = false;
        noseY = -0.14;
        noseZ = 0.47;
    }

    // 潮流微发光小围脖 & 宝石扣（给盲盒身加满高级设计感）
    res = addTrendyCollar(p, res, -0.02);

    // 精雕五官
    res = addKawaiiFaceDetails(p, res, headY, 0.185, 0.03, 0.415, 0.102, noseY, noseZ, wantSmile, wantNose);
    return res;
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
    return clamp(1.0 - 1.85 * occ, 0.25, 1.0);
}

// ─── 实时柔和软阴影 ──────────────────────────────────────────────────────────

float calcSoftShadow(vec3 ro, vec3 rd) {
    float res = 1.0;
    float t = 0.04;
    for (int i = 0; i < 16; ++i) {
        float h = mapMascot(ro + rd * t).x;
        res = min(res, 6.5 * h / t);
        t += clamp(h, 0.04, 0.22);
        if (res < 0.05 || t > 1.8) break;
    }
    return clamp(res, 0.22, 1.0);
}

// ─── 丝绒空气感喷绘配色（全量取材 MaterialTheme.colorScheme，绝不灰扑扑！） ───

void evalMaterial(
    vec3 p,
    vec3 n,
    float matId,
    out vec3 albedo,
    out float roughness,
    out float emissive,
    out float rimScale
) {
    // 温暖清透的奶油珠光底 + 纯正主题主色/辅色/强调色
    vec3 cream = uCream.rgb;
    vec3 pri = uPrimary.rgb;
    vec3 sec = uSecondary.rgb;
    vec3 acc = uAccent.rgb;
    vec3 blushTint = mix(acc, vec3(1.0, 0.56, 0.66), 0.45);

    roughness = 0.56; // 高级潮玩哑光丝绒陶瓷，无廉价塑料大白斑！
    emissive = 0.0;
    rimScale = 0.85;

    if (matId < 1.5) {
        // 主体：清透丝绒潮玩双色渐变（头顶到身底温柔晕染，像高端涂装手办）
        float gradY = smoothstep(-0.65, 0.78, p.y);
        albedo = mix(mix(pri, cream, 0.24), mix(pri, sec, 0.28), gradY);

        // 奶油白圆肚皮柔边喷涂（无生硬拼接边界）
        if (uMascotId != 4 && uMascotId != 5) {
            float bellyMask = 1.0 - smoothstep(0.18, 0.34, length((p - vec3(0.0, -0.34, 0.30)) * vec3(1.15, 0.92, 1.45)));
            albedo = mix(albedo, cream, bellyMask * 0.88);
        } else {
            // 龙与蛇的奶油腹侧柔和渐变
            float underbelly = smoothstep(0.10, 0.55, p.z) * smoothstep(0.15, -0.25, p.y);
            albedo = mix(albedo, cream, underbelly * 0.62);
        }

        // 申猴专属标志性桃心奶油脸罩喷绘
        if (uMascotId == 8) {
            vec3 fm = vec3(abs(p.x) - 0.14, p.y - 0.40, p.z - 0.38);
            float heartTop = 1.0 - smoothstep(0.15, 0.23, length(fm * vec3(1.0, 1.0, 1.6)));
            float heartBot = 1.0 - smoothstep(0.17, 0.26, length((p - vec3(0.0, 0.27, 0.40)) * vec3(0.82, 1.1, 1.5)));
            albedo = mix(albedo, cream, clamp(max(heartTop, heartBot), 0.0, 1.0) * 0.92);
        }

        // 寅虎专属脸颊渐变萌虎纹
        if (uMascotId == 2) {
            float cheekZone = smoothstep(0.24, 0.38, abs(p.x)) * (1.0 - smoothstep(0.12, 0.28, abs(p.y - 0.33))) * smoothstep(0.05, 0.25, p.z);
            float stripes = smoothstep(0.25, 0.72, sin(p.y * 52.0));
            albedo = mix(albedo, mix(sec, uInk.rgb, 0.38), cheekZone * stripes * 0.72);
        }

        // 丑牛可爱软萌奶牛花斑喷绘 + 奶油嘴套晕染
        if (uMascotId == 1) {
            float muzzleMask = 1.0 - smoothstep(0.18, 0.29, length((p - vec3(0.0, 0.21, 0.41)) * vec3(0.85, 1.15, 1.15)));
            albedo = mix(albedo, cream, muzzleMask * 0.94);
            float patchSpot = 1.0 - smoothstep(0.16, 0.23, length(p - vec3(-0.28, 0.56, 0.26)));
            albedo = mix(albedo, sec, patchSpot * 0.75);
        }

        // 戌狗标志性柴犬萌豆眉 + 奶油小嘴套
        if (uMascotId == 10) {
            float brow = 1.0 - smoothstep(0.042, 0.068, length(vec3(abs(p.x) - 0.16, p.y - 0.55, p.z - 0.38)));
            float muzzle = 1.0 - smoothstep(0.15, 0.24, length((p - vec3(0.0, 0.24, 0.41)) * vec3(0.95, 1.1, 1.2)));
            albedo = mix(albedo, cream, clamp(max(brow, muzzle), 0.0, 1.0) * 0.92);
        }

        // 鼠/兔/虎/马/猴 内耳柔和桃粉玉色渐变
        if (uMascotId == 0 || uMascotId == 3 || uMascotId == 2 || uMascotId == 6 || uMascotId == 8) {
            float earHeight = smoothstep(0.62, 0.88, p.y) * smoothstep(0.10, 0.25, abs(p.x)) * smoothstep(0.02, 0.10, p.z);
            albedo = mix(albedo, blushTint, earHeight * 0.65);
        }

        // 统一柔和空气感云朵腮红（直接喷涂在眼角斜下方，萌度爆表！）
        float headCenterY = (uMascotId == 4) ? 0.42 : 0.36;
        vec3 blushPos = vec3(abs(p.x) - 0.285, p.y - (headCenterY - 0.085), p.z - 0.355);
        float blush = 1.0 - smoothstep(0.055, 0.135, length(blushPos * vec3(0.88, 1.25, 1.1)));
        albedo = mix(albedo, blushTint, blush * 0.72);
    } else if (matId < 2.5) {
        // 温润羊脂奶油白（羊云朵毛、兔棉球尾、牛玉角）
        albedo = cream;
        roughness = 0.48;
        rimScale = 0.75;
    } else if (matId < 3.5) {
        // 主题强调色部件（龙角、马鬃毛、鸡冠、潮流能量围巾、螺旋羊角）
        float tip = smoothstep(0.15, 1.05, p.y);
        albedo = mix(sec, acc, 0.52 + tip * 0.35);
        roughness = 0.34;
        emissive = 0.12 + uAnim.x * 0.22;
        rimScale = 1.15;
    } else if (matId < 4.5) {
        // 镜面黑曜石水灵大眼（带底部星光虹膜反光 + 大小双颗月牙高光点！）
        float headCenterY = (uMascotId == 4) ? 0.42 : 0.36;
        vec3 ep = vec3(abs(p.x) - 0.185, p.y - (headCenterY + 0.03), p.z - 0.415);
        albedo = uInk.rgb * 0.35;
        // 瞳孔底部一抹主题霓虹星光虹膜反光
        float irisArc = smoothstep(-0.085, -0.025, ep.y) * (1.0 - smoothstep(-0.025, 0.02, ep.y)) * smoothstep(0.02, 0.075, ep.z);
        albedo += mix(pri, acc, 0.45) * irisArc * 0.65;

        // 左上大高光点 + 右下小星光点（让眼睛瞬间活起来！）
        float sideSign = p.x >= 0.0 ? 1.0 : -1.0;
        vec2 eyeUv = vec2((p.x - sideSign * 0.185), p.y - (headCenterY + 0.03));
        float bigSpark = 1.0 - smoothstep(0.024, 0.036, length(eyeUv - vec2(-0.028, 0.034)));
        float smallSpark = 1.0 - smoothstep(0.011, 0.020, length(eyeUv - vec2(0.026, -0.024)));
        float spark = clamp(bigSpark + smallSpark * 0.85, 0.0, 1.0) * smoothstep(0.01, 0.04, ep.z);
        albedo = mix(albedo, vec3(1.0), spark);
        roughness = 0.05;
        emissive = spark * 0.92;
        rimScale = 0.35;
    } else if (matId < 5.5) {
        // 赛博璀璨发光能量件（龙珠、齐天金箍、额头王字、小皇冠、金元宝、宝石扣）
        albedo = mix(acc, vec3(1.0, 0.96, 0.88), 0.25);
        roughness = 0.12;
        emissive = 0.52 + uAnim.x * 0.55;
        rimScale = 1.45;
    } else {
        // 精致软萌小鼻头 / 猪鼻 / 鸡喙 / 小舌头
        albedo = (uMascotId == 9) ? mix(acc, vec3(1.0, 0.74, 0.34), 0.45) : blushTint;
        roughness = 0.28;
        emissive = 0.08;
        rimScale = 0.65;
    }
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

    // 3. 解析包围球早退（约 75% 背景像素直接零开销跳过！）
    vec3 bsCenter = vec3(0.0, 0.10, 0.0);
    float bsRadius = 1.48;
    vec3 oc = localRo - bsCenter;
    float b = dot(oc, localRd);
    float c = dot(oc, oc) - bsRadius * bsRadius;
    float disc = b * b - c;
    if (disc < 0.0) discard;
    float sqrtDisc = sqrt(disc);
    float tNear = max(0.02, -b - sqrtDisc);
    float tFar = -b + sqrtDisc;
    if (tFar <= 0.02) discard;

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

    // 5. 还原世界空间点与法线，写入精确 gl_FragDepth（与浑天罗盘/粒子真 3D 遮挡穿插！）
    vec3 worldOffset = hitLocal * stretch;
    worldOffset.xz = rot2(yaw) * worldOffset.xz;
    vec3 hitWorld = origin + worldOffset * sc;

    vec4 clipPos = uViewProj * vec4(hitWorld, 1.0);
    float ndcDepth = clipPos.z / max(clipPos.w, 1e-5);
    gl_FragDepth = ndcDepth * 0.5 + 0.5;

    vec3 N = normalize(normalLocal / stretch);
    N.xz = rot2(yaw) * N.xz;
    N = normalize(N);
    vec3 V = normalize(uCamPos - hitWorld);

    // 6. 潮玩玉瓷 × 柔和影棚三点布光 + 真实 AO + 软阴影 + 玉石透光 SSS + 赛博边缘流光
    vec3 albedo;
    float roughness;
    float emissive;
    float rimScale;
    evalMaterial(hitLocal, normalLocal, hit.y, albedo, roughness, emissive, rimScale);

    vec3 L1 = normalize(vec3(0.42, 0.82, 0.62));
    vec3 L2 = normalize(vec3(-0.74, 0.26, 0.45));
    vec3 L1Local = L1;
    L1Local.xz = invYaw * L1Local.xz;

    float ao = calcAO(hitLocal, normalLocal);
    float shadow = calcSoftShadow(hitLocal + normalLocal * 0.015, normalize(L1Local));

    // 柔和包裹漫反射（绝无刺眼硬边界，呈现泡泡玛特软胶/羊脂玉温润质感）
    float ndl1 = dot(N, L1);
    float wrapDiff = clamp((ndl1 + 0.52) / 1.52, 0.0, 1.0);
    float fillDiff = max(dot(N, L2), 0.0) * 0.34;
    float hemi = N.y * 0.5 + 0.5;
    vec3 hemiEnv = mix(uShadow.rgb, uAmbient.rgb, hemi);

    // 哑光丝绒极柔光泽 vs 眼睛/宝石清漆锐利高光
    vec3 H1 = normalize(L1 + V);
    float shininess = mix(110.0, 8.0, clamp(roughness, 0.04, 1.0));
    float specAmt = pow(max(dot(N, H1), 0.0), shininess) * mix(0.95, 0.06, clamp(roughness, 0.0, 1.0));
    vec3 specular = uKeyLight.rgb * specAmt * shadow;

    // 玉石/软胶边缘透光（耳朵、龙角薄处迎光透出柔美暖光）
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.7);
    float sss = pow(clamp(dot(V, -L1 + N * 0.45), 0.0, 1.0), 2.5) * 0.24 * (1.0 - roughness * 0.35);
    vec3 sssCol = mix(albedo, uRimLight.rgb, 0.45) * sss;

    // 赛博霓虹主题边缘描边光（深色璀璨、浅色清透琉璃感）
    vec3 rimCol = mix(uRimLight.rgb, vec3(1.0), mix(0.28, 0.12, uIsDark)) * fresnel * mix(0.42, 0.88, uIsDark) * rimScale;

    vec3 lit = albedo * (
        hemiEnv * mix(0.56, 0.44, uIsDark) * ao +
        uKeyLight.rgb * wrapDiff * mix(0.76, 0.80, uIsDark) * mix(0.62, 1.0, shadow) +
        uRimLight.rgb * fillDiff * 0.42 * ao
    );

    vec3 glow = albedo * emissive * mix(0.72, 1.25, uIsDark);
    vec3 finalColor = lit + specular + sssCol + rimCol + glow;

    // 浅色模式精准控曝保持通透色彩，深色模式留 Bloom 余量
    float maxCap = mix(1.06, 1.85, uIsDark);
    finalColor = min(max(finalColor, vec3(0.0)), vec3(maxCap));
    fragColor = vec4(finalColor, 1.0);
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

    float halfWidthPx = max(1.15, aSideWidth.y * uPixelRatio * 0.55);
    vec2 offsetNdc = normal * (aSideWidth.x * halfWidthPx * 2.0 / uViewport);

    gl_Position = clipA;
    gl_Position.xy += offsetNdc * clipA.w;
    vColor = aColor;
    vEdge = aSideWidth.x;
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
        float ring = exp(-pow((r - 0.58) * 6.5, 2.0));
        float center = exp(-r * r * 12.0) * 0.35;
        shape = ring + center;
    }

    float edgeFade = smoothstep(1.0, 0.72, r);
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

    auto pushVert = [this](const ZodiacLine3D& v, const ZodiacLine3D& other, float side) {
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
        lineExpanded_.push_back(v.width);
    };

    for (std::size_t i = 0; i < segCount; ++i) {
        const auto& a = scene.lines[i * 2];
        const auto& b = scene.lines[i * 2 + 1];
        pushVert(a, b, -1.0F);
        pushVert(a, b, 1.0F);
        pushVert(b, a, -1.0F);
        pushVert(a, b, 1.0F);
        pushVert(b, a, 1.0F);
        pushVert(b, a, -1.0F);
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
    const float fovRad = scene.fovDegrees * kDegToRad;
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
        glUniform4fv(meshShadowTintLoc_, 1, scene.shadowTint.data());
        glBindVertexArray(meshVao_);
        glDrawElements(GL_TRIANGLES, meshIndexCount_, GL_UNSIGNED_INT, nullptr);
    }

    // 2. GPU 实时 3D SDF 潮玩手办雕刻（写入精确 gl_FragDepth，与罗盘星环完美前后穿插）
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
        const float tanHalfFov = std::tan(fovRad * 0.5F);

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
