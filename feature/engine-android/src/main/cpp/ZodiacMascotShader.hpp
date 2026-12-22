#pragma once

namespace onebox::android {

/**
 * 十二生肖萌兽 SDF 片元着色器：大头幼态比例，头、耳、手、尾由骨架姿态独立驱动。
 *
 * 模型空间 y = -0.86 为落脚面，挤压与重心摆动都以它为支点，脚底不会离开台座。
 */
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
uniform float uPixel; // 单位距离处一个像素的宽度
uniform float uTime;
uniform float uIsDark;

uniform vec4 uKeyLight;
uniform vec4 uRimLight;
uniform vec4 uAmbient;
uniform vec4 uShadow;

uniform int uMascotId;
uniform vec3 uOrigin;
uniform vec4 uTransform; // x = yawRad, y = scale, z = squash, w = blink
uniform vec4 uAnim;      // x = energyGlow, y = animPhase, z = earSwing, w = tailWag
uniform vec4 uPose;      // x = 左手抬起, y = 右手抬起, z = 张嘴, w = 重心侧倾
uniform vec2 uGaze;
uniform mat3 uHead;      // 身体空间 → 头部空间

uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uAccent;
uniform vec4 uCream;
uniform vec4 uInk;

out vec4 fragColor;

// 材质编号
const float BODY = 1.0;
const float WOOL = 2.0;
const float DEEP = 3.0;
const float EYE = 4.0;
const float GOLD = 5.0;
const float NOSE = 6.0;
const float SCARF = 7.0;
const float GEM = 8.0;
const float HEAD = 9.0;
const float PROP = 10.0;
const float INNER = 11.0;
const float LEAF = 12.0;

const float BLEND = 0.09; // 最大融合半径，超出包围球这一距离的零件不影响结果
const float FLOOR = -0.86;
const vec3 NECK = vec3(0.0, -0.13, 0.0);
const vec3 EYE_POS = vec3(0.266, 0.236, 0.434);
const vec3 KEY_DIR = vec3(-0.53, 0.83, 0.62);

// ─── 雕刻原语 ───────────────────────────────────────────────────────────────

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
    return length(vec2(length(p.xz) - t.x, p.y)) - t.y;
}

// 二次贝塞尔曲线，返回 (到中心线距离, 曲线参数)。尾巴由此得到连续弧度。
vec2 sdCurve(vec3 p, vec3 a, vec3 b, vec3 c) {
    vec3 u = b - a;
    vec3 v = a - 2.0 * b + c;
    vec3 d = a - p;
    float kk = 1.0 / dot(v, v);
    float kx = kk * dot(u, v);
    float ky = kk * (2.0 * dot(u, u) + dot(d, v)) / 3.0;
    float kz = kk * dot(d, u);
    float m = ky - kx * kx;
    float q = kx * (2.0 * kx * kx - 3.0 * ky) + kz;
    float disc = q * q + 4.0 * m * m * m;
    vec2 t;
    if (disc >= 0.0) {
        vec2 x = (vec2(1.0, -1.0) * sqrt(disc) - q) * 0.5;
        vec2 w = sign(x) * pow(abs(x), vec2(1.0 / 3.0));
        t = vec2(clamp(w.x + w.y - kx, 0.0, 1.0));
    } else {
        float z = sqrt(-m);
        float w = acos(clamp(q / (m * z * 2.0), -1.0, 1.0)) / 3.0;
        t = clamp(vec2(2.0 * cos(w), -1.7320508 * sin(w) - cos(w)) * z - kx, 0.0, 1.0);
    }
    vec3 e = d + (2.0 * u + v * t.x) * t.x;
    vec3 g = d + (2.0 * u + v * t.y) * t.y;
    vec2 best = dot(e, e) < dot(g, g) ? vec2(dot(e, e), t.x) : vec2(dot(g, g), t.y);
    return vec2(sqrt(best.x), best.y);
}

float sdTail(vec3 p, vec3 a, vec3 b, vec3 c, float r1, float r2) {
    vec2 d = sdCurve(p, a, b, c);
    return d.x - mix(r1, r2, d.y);
}

vec2 opU(vec2 a, vec2 b) {
    return a.x < b.x ? a : b;
}

vec2 opSmoothU(vec2 a, vec2 b, float k) {
    return vec2(smin(a.x, b.x, k), a.x < b.x ? a.y : b.y);
}

// 绕根部摆动，耳朵和角都以此挂接。正角度向内收。
vec3 hinge(vec3 p, vec3 root, float angle) {
    p -= root;
    p.xy = rot2(angle) * p.xy;
    return p;
}

// 内凹的耳廓。凹面单独分配材质，耳朵摆动时粉色内耳始终贴合。
vec2 scoopedEar(float shell, float scoop, float k) {
    // 椭球距离在球心附近不连续，截断后遮蔽采样才不会在耳窝里留下暗缝。
    scoop = max(scoop, -0.045);
    return vec2(smax(shell, -scoop, k), -scoop > shell - 0.004 ? INNER : HEAD);
}

// ─── 共用素体 ───────────────────────────────────────────────────────────────

bool holdsProp() {
    return uMascotId == 0 || uMascotId == 4 || uMascotId == 8;
}

bool isHoofed() {
    return uMascotId == 1 || uMascotId == 6 || uMascotId == 7;
}

// 饱满的颅顶加两团下坠的脸颊，形成麻薯脸。
float headShape(vec3 h, vec3 hs) {
    float cranium = sdEllipsoid(h - vec3(0.0, 0.345, -0.01), vec3(0.562, 0.478, 0.495));
    float cheek = sdEllipsoid(hs - vec3(0.235, 0.160, 0.110), vec3(0.330, 0.255, 0.318));
    return smin(cranium, cheek, 0.14);
}

float torsoShape(vec3 p) {
    return sdRoundCone(p, vec3(0.0, -0.535, -0.03), vec3(0.0, -0.20, 0.0), 0.322, 0.215);
}

vec3 footSpace(vec3 s) {
    vec3 q = s - vec3(0.228, -0.708, 0.262);
    q.xz = rot2(-0.30) * q.xz;
    return q;
}

vec3 pawTarget(float side) {
    float raise = side > 0.0 ? uPose.y : uPose.x;
    if (holdsProp()) return vec3(0.168, -0.445 + 0.05 * max(uPose.x, uPose.y), 0.335);
    float wave = sin(uTime * 13.0) * 0.045 * raise;
    return mix(vec3(0.338, -0.475, 0.190), vec3(0.585 + wave, -0.055, 0.225), raise);
}

float limbs(vec3 p, vec3 s) {
    float foot = sdEllipsoid(footSpace(s), vec3(0.142, 0.150, 0.162));
    float arm = sdRoundCone(s, vec3(0.215, -0.265, 0.035), pawTarget(p.x), 0.082, 0.104);
    return min(foot, arm);
}

vec2 addFace(vec3 hs, vec2 res) {
    vec3 ep = hs - EYE_POS;
    ep.xz = rot2(-0.40) * ep.xz;
    // 用弧形眼睑裁眼球，闭眼时留下一道上扬的笑眼。
    float eye = sdEllipsoid(ep, vec3(0.102, 0.127, 0.046));
    // 眼睑厚度沿眼型向两端收窄，半闭时仍是圆润的弧形。
    float taper = sqrt(clamp(1.0 - ep.x * ep.x / 0.0112, 0.06, 1.0));
    float lid = abs(ep.y + 5.2 * ep.x * ep.x * uTransform.w - 0.018 * uTransform.w)
        - mix(0.140, 0.013, uTransform.w) * mix(1.0, taper, min(1.0, uTransform.w * 4.0));
    return opU(res, vec2(smax(eye, lid, 0.013), EYE));
}

vec2 addNose(vec3 h, vec2 res, float z) {
    vec3 q = h - vec3(0.0, 0.190, z);
    q.x *= 1.0 - 5.0 * q.y;
    return opU(res, vec2(sdEllipsoid(q, vec3(0.050, 0.034, 0.034)), NOSE));
}

vec2 addScarf(vec3 p, vec2 res) {
    vec3 q = p - vec3(0.0, -0.172, 0.012);
    q.yz = rot2(-0.12) * q.yz;
    res = opU(res, vec2(sdTorus(q, vec2(0.250, 0.056)), SCARF));
    // 铃铛随耳朵弹簧的速度轻晃。丑牛佩大铃。
    float r = uMascotId == 1 ? 0.098 : 0.072;
    vec3 b = q - vec3(uAnim.z * 0.10, -0.045 - r * 0.45, 0.300);
    float bell = sdSphere(b, r);
    bell = max(bell, -(max(abs(b.y + 0.012) - 0.007, 0.0) + (r * 0.90 - length(b))));
    return opU(res, vec2(bell, GOLD));
}

float woolBumps(vec3 p) {
    return 0.021 * sin(p.x * 15.0) * sin(p.y * 15.0 + 0.6) * sin(p.z * 15.0 + 0.9);
}

)" R"(
// ─── 十二生肖 ───────────────────────────────────────────────────────────────

float gEar; // 每帧一次，由 main 写入

vec2 mapMascot(vec3 p) {
    float t = uTime + uAnim.y;
    float wag = uAnim.w;
    float ear = gEar;

    vec3 h = uHead * (p - NECK) + NECK;
    vec3 hs = vec3(abs(h.x), h.yz);
    vec3 s = vec3(abs(p.x), p.yz);

    // 分区包围球。远处直接返回保守距离；近处只计算可能影响结果的头饰或尾巴、道具。
    float crownBound = length(h - vec3(0.0, uMascotId == 3 ? 0.66 : 0.52, -0.04)) - 0.88;
    float figureBound = min(crownBound, length(p - vec3(0.0, -0.45, 0.0)) - 0.96);
    if (figureBound > 0.12) return vec2(figureBound, 0.0);
    float rearBound = length(p - vec3(uMascotId == 9 ? 0.0 : 0.20, -0.50, -0.04)) - (uMascotId == 9 ? 0.86 : 0.76);

    vec2 res = vec2(headShape(h, hs), HEAD);
    float torso = torsoShape(p);

    if (uMascotId == 5) {
        // 巳蛇：两圈软糯的盘身，上圈略偏，颈部呈 S 形。
        vec3 upper = p - vec3(-0.030, -0.425, -0.010);
        upper.xy = rot2(0.12) * upper.xy;
        float coil = sdTorus(upper, vec2(0.225, 0.158));
        coil = smin(coil, sdTorus(p - vec3(0.0, -0.690, 0.0), vec2(0.372, 0.170)), 0.035);
        coil = smin(coil, sdEllipsoid(p - vec3(0.0, -0.62, 0.0), vec3(0.30, 0.20, 0.30)), 0.04);
        float tail = sdTail(p, vec3(0.34, -0.700, 0.10), vec3(0.74, -0.760, 0.15), vec3(0.720 + wag * 0.4, -0.330, 0.13), 0.130, 0.018);
        float neck = sdRoundCone(p, vec3(0.0, -0.05, -0.02), vec3(0.150, -0.330, -0.05), 0.205, 0.165);
        res = opSmoothU(res, vec2(smin(smin(coil, tail, 0.08), neck, 0.10), BODY), 0.09);

        if (crownBound > res.x + BLEND) return res;
        vec3 c = hinge(h, vec3(0.0, 0.795, 0.06), -0.10);
        float a = atan(c.x, c.z);
        float spike = 0.055 + 0.050 * cos(a * 5.0);
        float ring = max(abs(length(c.xz) - 0.135 - 0.10 * c.y) - 0.012, abs(c.y - spike * 0.5) - spike * 0.5 - 0.028);
        res = opU(res, vec2(ring * 0.62, GOLD));
        res = opU(res, vec2(sdSphere(c - vec3(0.0, 0.030, 0.146), 0.030), GEM));

        // 舌尖一伸一缩。
        float flick = 0.05 * smoothstep(0.55, 0.95, sin(t * 1.7)) * (0.8 + 0.2 * sin(t * 21.0));
        res = opU(res, vec2(sdRoundCone(h, vec3(0.0, 0.088, 0.40), vec3(0.0, 0.060, 0.475 + flick), 0.024, 0.017), NOSE));
        return addFace(hs, res);
    }

    if (uMascotId == 7) torso += 1.5 * woolBumps(p) - 0.030;
    if (uMascotId == 9) {
        // 酉鸡：蛋形身体，双翅代替手臂。
        torso = sdEllipsoid(p - vec3(0.0, -0.475, -0.01), vec3(0.345, 0.372, 0.330));
        float side = p.x > 0.0 ? uPose.y : uPose.x;
        vec3 w = hinge(s, vec3(0.270, -0.290, 0.02), 0.32 + side * (1.45 + 0.35 * sin(uTime * 15.0)));
        float wing = sdEllipsoid(w - vec3(0.040, -0.130, 0.0), vec3(0.078, 0.190, 0.135));
        wing = smin(wing, sdEllipsoid(w - vec3(0.052, -0.265, -0.045), vec3(0.050, 0.090, 0.080)), 0.04);
        res = opSmoothU(res, vec2(torso, BODY), 0.05);
        res = opSmoothU(res, vec2(wing, DEEP), 0.03);
        vec3 f = s - vec3(0.165, -0.800, 0.270);
        f.xz = rot2(-0.25) * f.xz;
        float foot = sdEllipsoid(f, vec3(0.095, 0.058, 0.125));
        foot = smin(foot, sdSphere(vec3(abs(f.x), f.yz) - vec3(0.062, -0.012, 0.098), 0.042), 0.03);
        res = opU(res, vec2(foot, NOSE));
    } else {
        float limb = limbs(p, s);
        float skin = uMascotId == 7 && torso < limb ? WOOL : BODY;
        res = opSmoothU(res, vec2(smin(torso, limb, 0.042), skin), 0.045);
    }

    bool top = crownBound < res.x + BLEND;
    bool rear = rearBound < res.x + BLEND;
    // 头部再以平面分区：crest 为额头以上的角、冠、发，face 为前半脸的口鼻与眼睛。
    bool crest = 0.52 - h.y < res.x + BLEND;
    bool face = top && 0.18 - h.z < res.x + BLEND;

    if (uMascotId == 0) {
        // 子鼠：一对大圆耳，抱着奶酪。
        if (top) {
            vec3 e = hinge(hs, vec3(0.360, 0.640, -0.03), -0.12 + ear);
            e -= vec3(0.115, 0.125, 0.0);
            e.xz = rot2(-0.18) * e.xz;
            float shell = sdEllipsoid(e, vec3(0.262, 0.262, 0.082));
            float scoop = sdEllipsoid(e - vec3(0.0, -0.005, 0.105), vec3(0.205, 0.205, 0.088));
            res = opSmoothU(res, scoopedEar(shell, scoop, 0.022), 0.05);
            if (face) res = addNose(h, res, 0.478);
        }
        if (rear) {
            vec3 c = p - vec3(0.0, -0.430 + 0.05 * max(uPose.x, uPose.y), 0.425);
            c.xy = rot2(-0.16) * c.xy;
            vec3 q = abs(c);
            float cheese = max(q.z - 0.050, max(q.x * 0.866 + c.y * 0.5, -c.y) - 0.066) - 0.030;
            cheese = smax(cheese, -sdSphere(c - vec3(-0.042, -0.040, 0.092), 0.034), 0.008);
            cheese = smax(cheese, -sdSphere(c - vec3(0.050, -0.018, 0.090), 0.025), 0.008);
            cheese = smax(cheese, -sdSphere(c - vec3(0.004, 0.056, 0.088), 0.021), 0.008);
            res = opU(res, vec2(cheese, PROP));

            float tail = sdTail(p, vec3(0.0, -0.700, -0.27), vec3(0.820, -0.880, -0.34), vec3(0.610 + wag, -0.260, -0.04), 0.046, 0.024);
            res = opSmoothU(res, vec2(tail, INNER), 0.03);
        }
    } else if (uMascotId == 1) {
        // 丑牛：宽口鼻、短胖角、侧伸耳。
        if (top) {
            float muzzle = sdEllipsoid(h - vec3(0.0, 0.098, 0.375), vec3(0.265, 0.158, 0.170));
            res = opSmoothU(res, vec2(muzzle, HEAD), 0.06);
            vec3 e = hinge(hs, vec3(0.490, 0.470, -0.02), -0.18 + ear);
            float shell = sdEllipsoid(e - vec3(0.130, 0.0, 0.0), vec3(0.178, 0.094, 0.070));
            float scoop = sdEllipsoid(e - vec3(0.145, -0.004, 0.075), vec3(0.128, 0.060, 0.058));
            res = opSmoothU(res, scoopedEar(shell, scoop, 0.016), 0.05);
            if (crest) {
                float horn = sdRoundCone(hs, vec3(0.265, 0.735, 0.0), vec3(0.405, 0.860, 0.030), 0.090, 0.066);
                horn = smin(horn, sdRoundCone(hs, vec3(0.405, 0.860, 0.030), vec3(0.390, 1.010, 0.055), 0.066, 0.030), 0.05);
                res = opSmoothU(res, vec2(horn, GOLD), 0.012);
                float tuft = sdRoundCone(h, vec3(0.0, 0.800, 0.10), vec3(-0.075, 0.700, 0.365), 0.095, 0.042);
                tuft = smin(tuft, sdRoundCone(h, vec3(0.03, 0.800, 0.10), vec3(0.090, 0.735, 0.330), 0.085, 0.036), 0.025);
                res = opSmoothU(res, vec2(tuft, DEEP), 0.02);
            }
        }
        if (rear) {
            float tail = sdTail(p, vec3(0.05, -0.580, -0.30), vec3(0.420, -0.360, -0.44), vec3(0.500 + wag * 1.1, -0.560, -0.36), 0.036, 0.028);
            res = opSmoothU(res, vec2(tail, BODY), 0.03);
            res = opSmoothU(res, vec2(sdEllipsoid(p - vec3(0.525 + wag * 1.1, -0.610, -0.35), vec3(0.066, 0.092, 0.064)), DEEP), 0.02);
        }
    } else if (uMascotId == 2) {
        // 寅虎：圆耳、鼓腮、粗尾。
        if (top) {
            vec3 e = hinge(hs, vec3(0.335, 0.690, -0.02), -0.10 + ear) - vec3(0.050, 0.070, 0.0);
            float shell = sdEllipsoid(e, vec3(0.168, 0.168, 0.085));
            float scoop = sdEllipsoid(e - vec3(0.0, -0.010, 0.098), vec3(0.120, 0.120, 0.078));
            res = opSmoothU(res, scoopedEar(shell, scoop, 0.020), 0.05);
            res = opSmoothU(res, vec2(sdEllipsoid(hs - vec3(0.078, 0.122, 0.405), vec3(0.112, 0.088, 0.092)), HEAD), 0.035);
            if (face) res = addNose(h, res, 0.496);
        }
        if (rear) {
            float tail = sdTail(p, vec3(0.05, -0.660, -0.25), vec3(0.700, -0.900, -0.28), vec3(0.655 + wag, -0.230, -0.14), 0.080, 0.084);
            res = opSmoothU(res, vec2(tail, BODY), 0.04);
        }
    } else if (uMascotId == 3) {
        // 卯兔：左耳直立，右耳从中段折下。
        if (top) {
            vec3 e = hinge(h, vec3(-0.185, 0.740, -0.02), 0.13 - ear);
            float shell = sdEllipsoid(e - vec3(0.0, 0.270, 0.0), vec3(0.122, 0.340, 0.078));
            float scoop = sdEllipsoid(e - vec3(0.0, 0.265, 0.086), vec3(0.078, 0.262, 0.064));
            res = opSmoothU(res, scoopedEar(shell, scoop, 0.018), 0.05);
            vec3 g = hinge(h, vec3(0.185, 0.740, -0.02), -0.20 + ear);
            shell = sdEllipsoid(g - vec3(0.0, 0.170, 0.0), vec3(0.120, 0.240, 0.078));
            scoop = sdEllipsoid(g - vec3(0.0, 0.140, 0.086), vec3(0.076, 0.180, 0.064));
            vec2 folded = scoopedEar(shell, scoop, 0.018);
            vec3 f = g - vec3(0.015, 0.330, 0.030);
            f.xy = rot2(-2.05 + ear * 1.6) * f.xy;
            folded = opSmoothU(folded, vec2(sdEllipsoid(f - vec3(0.0, 0.130, 0.030), vec3(0.108, 0.200, 0.066)), HEAD), 0.05);
            res = opSmoothU(res, folded, 0.05);
            res = opSmoothU(res, vec2(sdEllipsoid(hs - vec3(0.066, 0.126, 0.418), vec3(0.092, 0.074, 0.078)), HEAD), 0.035);
            if (face) res = addNose(h, res, 0.488);
        }
        if (rear) {
            vec3 k = p - vec3(wag * 0.25, -0.560, -0.400);
            res = opSmoothU(res, vec2(sdSphere(k, 0.140) + woolBumps(k * 1.3), WOOL), 0.03);
        }
    } else if (uMascotId == 4) {
        // 辰龙：坐姿小龙。嫩角、软鬃、短须，抱着龙珠。
        if (top) {
            float muzzle = sdEllipsoid(h - vec3(0.0, 0.105, 0.395), vec3(0.218, 0.128, 0.150));
            muzzle = smin(muzzle, sdSphere(hs - vec3(0.088, 0.190, 0.475), 0.048), 0.04);
            res = opSmoothU(res, vec2(muzzle, HEAD), 0.05);
            vec3 e = hinge(hs, vec3(0.500, 0.480, -0.04), -0.62 + ear);
            float shell = sdEllipsoid(e - vec3(0.020, 0.135, 0.0), vec3(0.090, 0.190, 0.058));
            float scoop = sdEllipsoid(e - vec3(0.018, 0.120, 0.062), vec3(0.055, 0.130, 0.046));
            res = opSmoothU(res, scoopedEar(shell, scoop, 0.014), 0.04);

            if (crest) {
                float horn = sdRoundCone(hs, vec3(0.210, 0.740, -0.02), vec3(0.315, 1.010, -0.05), 0.070, 0.044);
                horn = smin(horn, sdRoundCone(hs, vec3(0.315, 1.010, -0.05), vec3(0.270, 1.140, -0.05), 0.044, 0.028), 0.03);
                horn = smin(horn, sdRoundCone(hs, vec3(0.275, 0.905, -0.04), vec3(0.440, 0.985, 0.0), 0.044, 0.028), 0.03);
                res = opSmoothU(res, vec2(horn, GOLD), 0.012);
            }
            if (h.z + 0.10 < res.x + BLEND || crest) {
                float mane = sdRoundCone(h, vec3(0.0, 0.790, 0.06), vec3(0.045 - ear * 0.3, 0.985, 0.03), 0.105, 0.022);
                mane = smin(mane, sdRoundCone(h, vec3(0.0, 0.780, -0.10), vec3(0.0, 0.930, -0.32), 0.125, 0.030), 0.03);
                mane = smin(mane, sdRoundCone(h, vec3(0.0, 0.560, -0.38), vec3(0.0, 0.620, -0.64), 0.130, 0.028), 0.03);
                mane = smin(mane, sdRoundCone(h, vec3(0.0, 0.280, -0.42), vec3(0.0, 0.280, -0.66), 0.115, 0.026), 0.03);
                mane = min(mane, sdRoundCone(hs, vec3(0.500, 0.235, -0.10), vec3(0.690, 0.250 + ear * 0.3, -0.18), 0.092, 0.024));
                mane = min(mane, sdRoundCone(hs, vec3(0.470, 0.085, -0.10), vec3(0.625, 0.040 + ear * 0.3, -0.18), 0.080, 0.022));
                res = opSmoothU(res, vec2(mane, DEEP), 0.025);
            }
            if (face) {
                vec3 w = hs;
                w.y -= 0.130 + 0.95 * (w.x - 0.36) * (w.x - 0.36) + sin(t * 2.4) * 0.05 * max(w.x - 0.2, 0.0);
                res = opU(res, vec2(sdRoundCone(w, vec3(0.175, 0.0, 0.490), vec3(0.610, 0.0, 0.420), 0.019, 0.009) * 0.86, GOLD));
            }
        }
        if (rear) {
            float tail = sdTail(p, vec3(0.05, -0.660, -0.22), vec3(0.740, -0.880, -0.18), vec3(0.690 + wag * 0.6, -0.440, -0.08), 0.155, 0.044);
            res = opSmoothU(res, vec2(tail, BODY), 0.05);
            res = opSmoothU(res, vec2(sdRoundCone(p, vec3(0.0, -0.420, -0.26), vec3(0.0, -0.370, -0.45), 0.080, 0.022), DEEP), 0.025);
            vec3 plume = hinge(p, vec3(0.700 + wag * 0.7, -0.440, -0.08), -0.15 + wag);
            float flame = sdRoundCone(plume, vec3(0.0), vec3(0.015, 0.165, 0.0), 0.076, 0.016);
            flame = smin(flame, sdRoundCone(plume, vec3(-0.02, 0.0, 0.0), vec3(-0.095, 0.095, 0.0), 0.056, 0.014), 0.025);
            res = opSmoothU(res, vec2(flame, DEEP), 0.02);

            vec3 orb = p - vec3(0.0, -0.400 + 0.05 * max(uPose.x, uPose.y), 0.440);
            res = opU(res, vec2(sdSphere(orb, 0.132), GEM));
        }
    } else if (uMascotId == 6) {
        // 午马：柔长口鼻、蓬松刘海与鬃毛。
        if (top) {
            float muzzle = sdEllipsoid(h - vec3(0.0, 0.085, 0.385), vec3(0.212, 0.150, 0.195));
            res = opSmoothU(res, vec2(muzzle, HEAD), 0.09);
            vec3 e = hinge(hs, vec3(0.270, 0.735, -0.02), -0.10 + ear);
            float shell = sdEllipsoid(e - vec3(0.0, 0.110, 0.0), vec3(0.090, 0.185, 0.066));
            float scoop = sdEllipsoid(e - vec3(0.0, 0.095, 0.070), vec3(0.055, 0.130, 0.052));
            res = opSmoothU(res, scoopedEar(shell, scoop, 0.014), 0.04);

            if (h.z + 0.27 < res.x + BLEND || crest) {
                float mane = sdRoundCone(h, vec3(0.010, 0.835, 0.06), vec3(-0.130, 0.665, 0.400), 0.120, 0.046);
                mane = smin(mane, sdRoundCone(h, vec3(0.040, 0.830, 0.06), vec3(0.085, 0.700, 0.390), 0.110, 0.042), 0.03);
                mane = smin(mane, sdEllipsoid(h - vec3(0.0, 0.830, -0.120), vec3(0.140, 0.120, 0.170)), 0.04);
                mane = smin(mane, sdEllipsoid(h - vec3(0.0, 0.660, -0.370), vec3(0.145, 0.170, 0.150)), 0.03);
                mane = smin(mane, sdEllipsoid(h - vec3(0.0, 0.400, -0.490), vec3(0.140, 0.170, 0.125)), 0.03);
                mane = smin(mane, sdEllipsoid(h - vec3(0.0, 0.130, -0.440), vec3(0.125, 0.160, 0.115)), 0.03);
                res = opSmoothU(res, vec2(mane, DEEP), 0.03);
            }
        }
        if (rear) {
            vec2 strand = sdCurve(p, vec3(0.040, -0.500, -0.280), vec3(0.540, -0.080, -0.480), vec3(0.580 + wag, -0.720, -0.360));
            float tail = (strand.x - 0.040 - 0.078 * sin(3.0 * strand.y)) * 0.90;
            res = opSmoothU(res, vec2(tail, DEEP), 0.03);
        }
    } else if (uMascotId == 7) {
        // 未羊：云朵卷毛帽，螺旋小角，垂耳。
        if (top) {
            if (h.z + 0.08 < res.x + BLEND || crest) {
                float cloud = sdSphere(h - vec3(0.0, 0.790, 0.165), 0.165);
                cloud = smin(cloud, sdSphere(hs - vec3(0.195, 0.745, 0.150), 0.148), 0.03);
                cloud = smin(cloud, sdSphere(hs - vec3(0.355, 0.625, 0.080), 0.140), 0.03);
                cloud = smin(cloud, sdSphere(hs - vec3(0.150, 0.850, -0.055), 0.165), 0.03);
                cloud = smin(cloud, sdSphere(hs - vec3(0.330, 0.680, -0.170), 0.200), 0.03);
                cloud = smin(cloud, sdSphere(hs - vec3(0.180, 0.630, -0.350), 0.205), 0.03);
                cloud = smin(cloud, sdSphere(hs - vec3(0.330, 0.390, -0.300), 0.215), 0.03);
                cloud = smin(cloud, sdSphere(hs - vec3(0.140, 0.300, -0.410), 0.185), 0.03);
                res = opSmoothU(res, vec2(cloud, WOOL), 0.018);
            }
            if (0.40 - hs.x < res.x + BLEND) {
                float horn = sdTail(hs, vec3(0.420, 0.640, 0.02), vec3(0.720, 0.800, -0.10), vec3(0.680, 0.450, 0.0), 0.092, 0.070);
                horn = smin(horn, sdTail(hs, vec3(0.680, 0.450, 0.0), vec3(0.655, 0.270, 0.050), vec3(0.625, 0.400, 0.190), 0.070, 0.034), 0.045);
                res = opU(res, vec2(horn, GOLD));
            }
            vec3 e = hinge(hs, vec3(0.490, 0.270, 0.12), -0.62 + ear);
            res = opSmoothU(res, vec2(sdEllipsoid(e - vec3(0.105, 0.0, 0.0), vec3(0.138, 0.072, 0.056)), HEAD), 0.03);
            res = opSmoothU(res, vec2(sdEllipsoid(hs - vec3(0.062, 0.124, 0.415), vec3(0.092, 0.074, 0.078)), HEAD), 0.035);
            if (face) res = addNose(h, res, 0.486);
        }
        if (rear) {
            res = opSmoothU(res, vec2(sdSphere(p - vec3(wag * 0.3, -0.570, -0.385), 0.120), WOOL), 0.03);
        }
    } else if (uMascotId == 8) {
        // 申猴：招风耳、额前金箍、怀抱寿桃。
        if (top) {
            vec3 e = hinge(hs, vec3(0.540, 0.300, -0.03), ear * 0.8) - vec3(0.090, 0.0, 0.0);
            e.xz = rot2(-0.25) * e.xz;
            float shell = sdEllipsoid(e, vec3(0.158, 0.172, 0.075));
            float scoop = sdEllipsoid(e - vec3(0.005, -0.004, 0.086), vec3(0.112, 0.124, 0.070));
            res = opSmoothU(res, scoopedEar(shell, scoop, 0.018), 0.05);

            if (crest) {
                vec3 c = h - vec3(0.0, 0.600, -0.015);
                c.yz = rot2(-0.08) * c.yz;
                float band = length(vec2(length(c.xz * vec2(1.0, 1.15)) - 0.486, c.y)) - 0.027;
                vec3 curl = vec3(abs(c.x) - 0.052, c.y - 0.040, c.z - 0.428);
                band = smin(band, length(vec2(length(curl.xy) - 0.042, curl.z)) - 0.021, 0.012);
                res = opU(res, vec2(band * 0.92, GOLD));

                float tuft = sdRoundCone(h, vec3(0.0, 0.790, 0.02), vec3(0.055 - ear * 0.3, 0.925, 0.05), 0.072, 0.024);
                tuft = smin(tuft, sdRoundCone(h, vec3(-0.02, 0.790, 0.02), vec3(-0.080 - ear * 0.3, 0.890, 0.05), 0.066, 0.022), 0.025);
                res = opSmoothU(res, vec2(tuft, HEAD), 0.04);
            }
            if (face) res = addNose(h, res, 0.478);
        }
        if (rear) {
            vec3 k = p - vec3(0.0, -0.420 + 0.05 * max(uPose.x, uPose.y), 0.435);
            float peach = sdSphere(vec3(abs(k.x) - 0.022, k.y, k.z), 0.124);
            peach = smin(peach, sdRoundCone(k, vec3(0.0, 0.050, 0.0), vec3(0.014, 0.150, 0.0), 0.080, 0.016), 0.05);
            res = opU(res, vec2(peach, PROP));
            vec3 l = vec3(abs(k.x) - 0.092, k.y + 0.088, k.z - 0.065);
            l.xy = rot2(0.45) * l.xy;
            res = opU(res, vec2(sdEllipsoid(l, vec3(0.082, 0.034, 0.026)), LEAF));

            vec3 a = vec3(0.640 + wag * 0.5, -0.420, -0.26);
            float tail = sdTail(p, vec3(0.05, -0.640, -0.26), vec3(0.660, -0.820, -0.34), a, 0.054, 0.046);
            tail = smin(tail, sdTail(p, a, a + vec3(-0.010, 0.270, 0.02), a + vec3(-0.190, 0.140, 0.03), 0.046, 0.038), 0.01);
            res = opSmoothU(res, vec2(tail, BODY), 0.04);
        }
    } else if (uMascotId == 9) {
        // 酉鸡：三瓣软冠、小尖喙、肉垂与扇形尾羽。
        if (top) {
            if (crest) {
                float comb = sdSphere(h - vec3(0.0, 0.830, 0.150), 0.088);
                comb = smin(comb, sdEllipsoid(h - vec3(0.0, 0.900, 0.010), vec3(0.082, 0.130, 0.105)), 0.03);
                comb = smin(comb, sdSphere(h - vec3(0.0, 0.835, -0.135), 0.092), 0.03);
                res = opSmoothU(res, vec2(comb, SCARF), 0.02);
            }
            if (face) {
                float open = uPose.z * 0.045;
                float beak = sdRoundCone(h, vec3(0.0, 0.185, 0.430), vec3(0.0, 0.165 + open * 0.4, 0.575), 0.078, 0.022);
                float jaw = sdRoundCone(h, vec3(0.0, 0.145, 0.430), vec3(0.0, 0.125 - open, 0.530), 0.060, 0.020);
                res = opSmoothU(res, vec2(min(beak, jaw), NOSE), 0.012);
                res = opSmoothU(res, vec2(sdEllipsoid(hs - vec3(0.038, 0.035, 0.462), vec3(0.040, 0.066, 0.034)), SCARF), 0.012);
            }
        }
        if (rear) {
            vec3 f = p - vec3(wag * 0.4, -0.470, -0.290);
            vec3 fs = vec3(abs(f.x), f.yz);
            float plume = sdRoundCone(f, vec3(0.0), vec3(0.0, 0.310, -0.290), 0.076, 0.088);
            plume = min(plume, sdRoundCone(fs, vec3(0.02, 0.0, 0.0), vec3(0.200, 0.235, -0.260), 0.070, 0.080));
            plume = min(plume, sdRoundCone(fs, vec3(0.03, -0.02, 0.0), vec3(0.330, 0.085, -0.210), 0.062, 0.070));
            res = opSmoothU(res, vec2(plume, DEEP), 0.03);
        }
    } else if (uMascotId == 10) {
        // 戌狗：水滴垂耳、翘卷尾。
        if (top) {
            vec3 e = hinge(hs, vec3(0.455, 0.640, 0.06), 0.42 + ear * 1.4) - vec3(0.060, -0.225, 0.03);
            e.xz = rot2(-0.62) * e.xz;
            e.x *= 1.0 + 0.9 * e.y;
            float flop = sdEllipsoid(e, vec3(0.138, 0.265, 0.078)) * 0.9;
            res = opSmoothU(res, vec2(flop, DEEP), 0.025);
            float muzzle = sdEllipsoid(h - vec3(0.0, 0.110, 0.395), vec3(0.178, 0.112, 0.132));
            res = opSmoothU(res, vec2(muzzle, HEAD), 0.05);
            if (face) res = addNose(h, res, 0.532);
        }
        if (rear) {
            float tail = sdTail(p, vec3(0.03, -0.620, -0.26), vec3(0.640, -0.700, -0.46), vec3(0.480 + wag * 1.4, -0.230, -0.30), 0.082, 0.058);
            res = opSmoothU(res, vec2(tail, BODY), 0.04);
        }
    } else {
        // 亥猪：软折耳、圆拱鼻、小卷尾。
        if (top) {
            vec3 e = hinge(hs, vec3(0.350, 0.690, 0.02), -0.42 + ear);
            e.yz = rot2(-0.30) * e.yz;
            e.x *= 1.0 + 1.5 * e.y;
            float shell = sdEllipsoid(e - vec3(0.0, 0.080, 0.0), vec3(0.158, 0.180, 0.066));
            float scoop = sdEllipsoid(e - vec3(0.0, 0.070, 0.070), vec3(0.105, 0.125, 0.054));
            vec2 flap = scoopedEar(shell, scoop, 0.016);
            res = opSmoothU(res, vec2(flap.x * 0.85, flap.y), 0.045);

            float snout = sdEllipsoid(h - vec3(0.0, 0.160, 0.445), vec3(0.150, 0.110, 0.108));
            snout = smax(snout, h.z - 0.528, 0.030);
            snout = smax(snout, -sdEllipsoid(hs - vec3(0.052, 0.163, 0.530), vec3(0.023, 0.036, 0.030)), 0.010);
            res = opSmoothU(res, vec2(snout, NOSE), 0.022);
        }
        if (rear) {
            vec3 k = p - vec3(0.0, -0.540, -0.390);
            float a = k.z * 26.0 + wag * 8.0;
            k.xy -= 0.050 * vec2(cos(a), sin(a));
            float tail = max(length(k.xy) - 0.028, abs(k.z) - 0.110);
            res = opSmoothU(res, vec2(tail * 0.60, NOSE), 0.025);
        }
    }

    if (rear) res = addScarf(p, res);
    return face ? addFace(hs, res) : res;
}

)" R"(
// ─── 法线、遮蔽与软阴影 ─────────────────────────────────────────────────────

vec3 calcNormal(vec3 p) {
    const float e = 0.0022;
    const vec2 k = vec2(1.0, -1.0);
    return normalize(
        k.xyy * mapMascot(p + k.xyy * e).x +
        k.yyx * mapMascot(p + k.yyx * e).x +
        k.yxy * mapMascot(p + k.yxy * e).x +
        k.xxx * mapMascot(p + k.xxx * e).x
    );
}

float calcAO(vec3 p, vec3 n) {
    float occ = 0.0;
    float weight = 1.0;
    for (int i = 0; i < 3; ++i) {
        float d = 0.03 + 0.060 * float(i);
        occ += (d - mapMascot(p + d * n).x) * weight;
        weight *= 0.68;
    }
    return clamp(1.0 - 3.1 * occ, 0.0, 1.0);
}

float calcSoftShadow(vec3 ro, vec3 rd) {
    float res = 1.0;
    float t = 0.035;
    for (int i = 0; i < 12; ++i) {
        float d = mapMascot(ro + rd * t).x;
        res = min(res, 0.5 + 0.5 * d / (0.13 * t));
        if (res < 0.0 || t > 1.3) break;
        t += clamp(d * 0.8, 0.026, 0.22);
    }
    res = max(res, 0.0);
    return res * res * (3.0 - 2.0 * res);
}

// ─── 釉下彩绘。只在射线命中后执行，不进入步进与阴影采样。 ───────────────────

float oval(vec2 p, vec2 r) {
    return 1.0 - smoothstep(0.93, 1.07, length(p / r));
}

float softOval(vec2 p, vec2 r) {
    return 1.0 - smoothstep(0.70, 1.15, length(p / r));
}

float diamond(vec2 p, vec2 r) {
    vec2 d = abs(p / r);
    return 1.0 - smoothstep(0.88, 1.08, d.x + d.y);
}

const vec3 ROSE = vec3(1.0, 0.47, 0.50);

vec3 inkGlaze() {
    return mix(uInk.rgb, uSecondary.rgb, 0.30);
}

vec3 paintBody(vec3 p) {
    vec3 s = vec3(abs(p.x), p.yz);
    vec3 color = mix(uPrimary.rgb, uSecondary.rgb, 0.22 * smoothstep(0.05, 0.50, -p.z));
    if (uMascotId == 5) {
        // 腹带沿颈部延伸到下圈盘身，外侧点缀菱纹。
        color = mix(color, uCream.rgb, smoothstep(-0.735, -0.775, p.y));
        float a = atan(p.x, p.z + 1e-4) * (14.0 / 6.2831853);
        float scale = diamond(vec2(fract(a) - 0.5, p.y + 0.655), vec2(0.30, 0.050)) * smoothstep(0.42, 0.47, length(p.xz));
        float upper = diamond(vec2(fract(a * 0.72) - 0.5, p.y + 0.395), vec2(0.28, 0.042)) * smoothstep(0.30, 0.34, length(p.xz)) * step(length(p.xz), 0.46);
        return mix(color, uAccent.rgb, max(scale, upper) * step(p.x, 0.58));
    }

    // 肚皮只画在躯干上，不沾到手脚。
    float torso = uMascotId == 9 ? 0.0 : torsoShape(p);
    float onTorso = 1.0 - smoothstep(0.012, 0.030, torso);
    if (p.z > 0.0) {
        float belly = oval(p.xy - vec2(0.0, -0.520), vec2(0.215, 0.250)) * onTorso;
        vec3 tone = uCream.rgb;
        if (uMascotId == 4) tone = mix(uCream.rgb, uAccent.rgb, 0.22 + 0.45 * smoothstep(0.75, 0.98, sin(p.y * 62.0)));
        color = mix(color, tone, belly);
    }
    if (uMascotId == 9) return color;

    // 脚掌肉垫与蹄。
    vec3 f = footSpace(s);
    if (length(f / vec3(0.142, 0.150, 0.162)) < 1.12 && f.z > 0.0) {
        if (isHoofed()) {
            color = mix(color, uSecondary.rgb, smoothstep(0.062, 0.076, f.z));
        } else {
            vec3 pink = mix(ROSE, uCream.rgb, 0.36);
            float sole = oval(f.xy, vec2(0.112, 0.118));
            float pad = oval(f.xy + vec2(0.0, 0.030), vec2(0.054, 0.043));
            pad = max(pad, oval(f.xy - vec2(0.0, 0.064), vec2(0.021, 0.026)));
            pad = max(pad, oval(vec2(abs(f.x) - 0.054, f.y - 0.040), vec2(0.020, 0.025)));
            color = mix(mix(color, uCream.rgb, sole), pink, pad);
        }
    }
    // 手尖：蹄类深色，其余为白手套。
    float hand = length(s - pawTarget(p.x));
    float glove = (1.0 - smoothstep(0.108, 0.120, hand)) * smoothstep(0.02, 0.035, torso);
    if (isHoofed()) color = mix(color, uSecondary.rgb, glove * smoothstep(0.010, 0.030, length(s - vec3(0.215, -0.265, 0.035)) - 0.270));
    else if (uMascotId == 2 || uMascotId == 10) color = mix(color, uCream.rgb, glove * smoothstep(0.0, 0.02, length(s - vec3(0.215, -0.265, 0.035)) - 0.265));

    if (uMascotId == 2) {
        // 尾环、背纹。
        float ring = smoothstep(0.10, 0.45, sin(p.y * 38.0 + 1.0)) * step(0.42, p.x) * step(p.z, -0.05);
        float back = smoothstep(0.25, 0.55, sin(p.y * 36.0)) * smoothstep(-0.12, -0.20, p.z) * step(torso, 0.02) * smoothstep(0.30, 0.24, s.x);
        color = mix(color, inkGlaze(), max(ring, back));
    }
    if (uMascotId == 1) {
        color = mix(color, uSecondary.rgb, oval(p.zy - vec2(-0.12, -0.42), vec2(0.150, 0.170)) * step(0.16, -p.x) * onTorso);
    }
    if (uMascotId == 4 && p.z < 0.12) {
        color = mix(color, uCream.rgb, 0.6 * smoothstep(-0.775, -0.815, p.y));
    }
    return color;
}

vec3 paintHead(vec3 h) {
    vec3 hs = vec3(abs(h.x), h.yz);
    vec2 uv = hs.xy;
    vec3 milk = uCream.rgb;
    vec3 ink = inkGlaze();
    vec3 color = mix(uPrimary.rgb, uSecondary.rgb, 0.16 * smoothstep(0.55, 0.95, h.y) + 0.20 * smoothstep(0.10, 0.60, -h.z));

    if (uMascotId == 2) {
        // 头顶与两颊的虎纹绕到脑后。
        float side = oval(vec2(hs.z + 0.02, abs(hs.y - 0.300) - 0.075), vec2(0.300, 0.026)) * step(0.36, hs.x);
        float crown = oval(vec2(hs.x, abs(hs.z + 0.26) - 0.075), vec2(0.180, 0.028)) * step(0.5, h.y);
        color = mix(color, ink, max(side, crown));
    }
    if (h.z <= 0.0) return color;
    vec3 plain = color;

    float mask = 0.0;
    bool wide = uMascotId == 1 || uMascotId == 4 || uMascotId == 6 || uMascotId == 5;
    if (uMascotId == 8) {
        mask = max(oval(uv - vec2(0.190, 0.265), vec2(0.232, 0.218)), oval(uv - vec2(0.0, 0.095), vec2(0.345, 0.165)));
    } else if (uMascotId == 2) {
        // 「王」字额纹。
        vec2 f = uv - vec2(0.0, 0.560);
        float bars = max(oval(f, vec2(0.072, 0.019)), oval(f - vec2(0.0, 0.070), vec2(0.112, 0.021)));
        bars = max(bars, max(oval(f + vec2(0.0, 0.066), vec2(0.098, 0.020)), oval(f, vec2(0.019, 0.092))));
        color = mix(color, ink, bars);
        mask = max(oval(uv - vec2(0.075, 0.108), vec2(0.150, 0.110)), oval(uv - vec2(0.255, 0.418), vec2(0.066, 0.034)));
    } else if (uMascotId == 1) {
        // 眼斑比蹄色浅一档，闭眼时笑眼线仍可辨。
        color = mix(color, mix(uSecondary.rgb, uPrimary.rgb, 0.34), oval(h.xy - vec2(-0.285, 0.330), vec2(0.180, 0.235)));
        color = mix(color, milk, oval(uv - vec2(0.0, 0.500), vec2(0.085, 0.260)));
        color = mix(color, mix(ROSE, milk, 0.66), oval(uv - vec2(0.0, 0.090), vec2(0.262, 0.146)));
    } else if (uMascotId == 6) {
        color = mix(color, milk, oval(uv - vec2(0.0, 0.330), vec2(0.066, 0.330)));
        mask = oval(uv - vec2(0.0, 0.080), vec2(0.232, 0.150));
    } else if (uMascotId == 4) {
        float crest = max(diamond(uv - vec2(0.0, 0.560), vec2(0.056, 0.098)), diamond(uv - vec2(0.092, 0.548), vec2(0.032, 0.050)));
        color = mix(color, uAccent.rgb, crest);
        mask = max(oval(uv - vec2(0.0, 0.085), vec2(0.212, 0.120)), oval(vec2(uv.x - 0.245, uv.y - 0.415 - 0.22 * (uv.x - 0.245)), vec2(0.066, 0.022)));
    } else if (uMascotId == 5) {
        mask = 1.0 - smoothstep(0.092, 0.112, uv.y - 0.16 * uv.x * uv.x);
    } else if (uMascotId == 10) {
        color = mix(color, uSecondary.rgb, oval(h.xy - vec2(0.275, 0.270), vec2(0.158, 0.200)));
        mask = max(oval(uv - vec2(0.0, 0.095), vec2(0.198, 0.122)), oval(uv - vec2(0.0, 0.440), vec2(0.058, 0.300)));
        mask = max(mask, oval(uv - vec2(0.235, 0.430), vec2(0.046, 0.027)));
    } else if (uMascotId == 0 || uMascotId == 3 || uMascotId == 7) {
        mask = oval(uv - vec2(0.052, 0.116), vec2(0.128, 0.098));
    }
    color = mix(color, milk, mask);

    // 腮红与两道害羞线。
    vec2 b = uv - vec2(0.405, 0.112);
    float blush = 1.0 - smoothstep(0.15, 1.15, length(b / vec2(0.105, 0.068)));
    color = mix(color, ROSE, blush * (uMascotId == 11 ? 0.72 : 0.60));

    if (uMascotId == 1 || uMascotId == 6) {
        color = mix(color, mix(ink, ROSE, 0.25), oval(uv - vec2(0.088, uMascotId == 1 ? 0.150 : 0.140), vec2(0.022, 0.029)));
    }
    if (uMascotId == 4) color = mix(color, ink, oval(uv - vec2(0.088, 0.196), vec2(0.015, 0.019)));

    if (uMascotId != 9) {
        // 嘴：闭合时为 ω 或弧线，开心时张开露出小舌。
        float top = uMascotId == 11 ? 0.040 : (wide ? 0.070 : 0.132);
        if (uMascotId == 5) top = 0.120;
        vec2 m = uv - vec2(wide || uMascotId == 11 ? 0.0 : 0.040, top);
        float radius = wide ? 0.066 : 0.040;
        float line = (1.0 - smoothstep(0.006, 0.013, abs(length(m) - radius))) * (1.0 - smoothstep(-0.006, 0.006, m.y));
        float open = uPose.z;
        vec2 o = uv - vec2(0.0, top - (wide || uMascotId == 11 ? 0.012 : 0.034));
        float gape = oval(o, vec2(0.052 + 0.014 * open, 0.004 + 0.076 * open)) * (1.0 - smoothstep(-0.004, 0.004, o.y));
        gape *= smoothstep(0.05, 0.25, open);
        float tongue = oval(o + vec2(0.0, 0.074 * open), vec2(0.040, 0.034));
        color = mix(color, ink, line * (1.0 - gape));
        color = mix(color, mix(vec3(0.52, 0.10, 0.16), vec3(1.0, 0.50, 0.54), tongue), gape);
    }
    return mix(plain, color, smoothstep(0.0, 0.14, h.z));
}

vec3 paintProp(vec3 p) {
    if (uMascotId == 0) return vec3(1.0, 0.80, 0.27);
    float ripe = smoothstep(-0.52, -0.27, p.y - 0.05 * max(uPose.x, uPose.y));
    vec3 peach = mix(vec3(1.0, 0.90, 0.72), vec3(1.0, 0.47, 0.52), ripe);
    return peach * (1.0 - 0.16 * (1.0 - smoothstep(0.004, 0.016, abs(p.x))));
}

// ─── 软胶质感：暖色明暗交界、同色系暗部、绒面边缘光 ─────────────────────────

vec3 shadeEye(vec3 h, float rim, float strip) {
    vec2 uv = (h.xy - vec2(sign(h.x) * EYE_POS.x, EYE_POS.y)) / vec2(0.102, 0.127);
    vec2 look = uGaze * vec2(0.16, 0.12);
    vec2 q = uv - look;
    vec3 iris = mix(uSecondary.rgb, uAccent.rgb, 0.45) * 1.08;
    float glow = oval(q + vec2(0.0, 0.20), vec2(0.86, 0.80)) * smoothstep(0.20, -0.85, q.y);
    vec3 color = mix(uInk.rgb, iris, glow * 0.82);
    color = mix(color, uInk.rgb, oval(q + vec2(0.0, 0.02), vec2(0.46, 0.50)) * 0.85);
    float spark = oval(uv - vec2(-0.27, 0.38) - look * 0.4, vec2(0.300, 0.265));
    spark = max(spark, oval(uv - vec2(0.33, -0.36) - look * 0.4, vec2(0.135, 0.118)) * 0.92);
    spark = max(spark, oval(uv - vec2(0.24, 0.52) - look * 0.4, vec2(0.085, 0.075)) * 0.80);
    color += 0.08 * strip + rim * 0.10;
    return mix(mix(color, vec3(1.0), spark), uInk.rgb, smoothstep(0.35, 0.8, uTransform.w));
}

vec3 shadeMaterial(vec3 p, vec3 N, vec3 V, float id, float ao, float visibility) {
    vec3 L = normalize(KEY_DIR);
    vec3 R = reflect(-V, N);
    float edge = 1.0 - clamp(dot(N, V), 0.0, 1.0);
    float rim = edge * edge;
    float ndl = dot(N, L);
    float spec = clamp(dot(N, normalize(L + V)), 0.0, 1.0);
    vec3 light = mix(vec3(1.0), uKeyLight.rgb, 0.5);
    vec3 edgeLight = mix(uRimLight.rgb, vec3(1.0, 0.98, 0.96), 0.66);
    float strip = smoothstep(0.70, 0.96, R.x) * smoothstep(-0.65, 0.25, R.y);
    vec3 h = uHead * (p - NECK) + NECK;

    if (id == EYE) return shadeEye(h, rim, strip);
    if (id == GOLD) {
        float band = smoothstep(-0.30, 0.02, R.y) - smoothstep(0.02, 0.28, R.y);
        vec3 gold = mix(uAccent.rgb * vec3(0.84, 0.62, 0.42), uAccent.rgb * 1.06, clamp(0.66 + 0.38 * R.y - 0.40 * band, 0.0, 1.0));
        gold += vec3(0.24, 0.22, 0.18) * (smoothstep(0.35, 0.75, R.y) + 0.5 * rim + strip * 0.6);
        return gold * mix(0.62, 1.0, ao) + 0.75 * pow(spec, 48.0) * light + 0.15 * uAnim.x;
    }
    if (id == GEM) {
        float depth = clamp(0.5 - 0.6 * R.y, 0.0, 1.0);
        vec3 jewel = mix(uPrimary.rgb * vec3(0.55, 0.72, 0.92), mix(uPrimary.rgb, vec3(1.0), 0.45), depth);
        jewel += uAccent.rgb * 0.22 * smoothstep(0.3, 1.0, sin(uTime * 1.6 + p.y * 14.0 + p.x * 9.0));
        return jewel * (0.92 + 0.28 * uAnim.x) + edgeLight * rim * 0.62 + light * pow(spec, 80.0) + 0.38 * strip;
    }

    vec3 base = uPrimary.rgb;
    float gloss = 1.0;
    if (id == BODY) base = paintBody(p);
    else if (id == HEAD) base = paintHead(h);
    else if (id == WOOL) { base = mix(uCream.rgb, vec3(1.0, 0.97, 0.92), 0.5); gloss = 0.15; }
    else if (id == DEEP) base = mix(uSecondary.rgb, uPrimary.rgb, 0.14);
    else if (id == INNER) base = mix(ROSE, uCream.rgb, 0.40);
    else if (id == SCARF) base = vec3(0.95, 0.24, 0.27);
    else if (id == PROP) base = paintProp(p);
    else if (id == LEAF) base = vec3(0.42, 0.76, 0.40);
    else if (id == NOSE) {
        gloss = 2.2;
        base = mix(uInk.rgb, uSecondary.rgb, 0.12);
        if (uMascotId == 9) { base = vec3(1.0, 0.60, 0.16); gloss = 1.0; }
        if (uMascotId == 3 || uMascotId == 5) base = vec3(1.0, 0.44, 0.52);
        if (uMascotId == 11) { base = mix(uPrimary.rgb, ROSE, 0.55); gloss = 1.0; }
    }

    // 暗部取自身的饱和色，避免背光发灰。
    vec3 ambientTint = mix(vec3(1.0), mix(uShadow.rgb, uAmbient.rgb, 0.5 + 0.5 * N.y), 0.10);
    vec3 shade = base * mix(base, vec3(0.97, 0.79, 0.86), 0.66) * mix(0.80, 0.98, 0.5 + 0.5 * N.y) * ambientTint;
    float lit = smoothstep(-0.50, 0.80, ndl) * mix(0.30, 1.0, visibility);
    vec3 color = mix(shade, base * light * 1.03, lit);
    // 软胶透光在明暗交界处泛出暖色。
    color += base * vec3(0.20, 0.055, 0.035) * lit * (1.0 - lit) * 1.7;
    color *= mix(mix(base, vec3(1.0), 0.25) * vec3(0.62, 0.50, 0.56), vec3(1.0), ao);
    float fuzz = rim * edge * (0.45 + 0.55 * N.y * step(0.0, N.y)) * mix(0.36, 0.60, uIsDark);
    color += edgeLight * fuzz * ao;
    color += gloss * light * visibility * (0.075 * pow(spec, 9.0) + 0.085 * pow(spec, 70.0));
    return color + base * 0.10 * uAnim.x;
}

void main() {
    vec3 rd = normalize(
        uCamForward +
        vNdc.x * uAspect * uTanHalfFov * uCamRight +
        vNdc.y * uTanHalfFov * uCamUp
    );

    // 耳朵除惯性外，每隔几秒各自抖一下。
    float beat = uTime + uAnim.y;
    gEar = uAnim.z + pow(max(0.0, sin(beat * 0.83)), 40.0) * sin(beat * 24.0) * 0.10;

    // 世界 → 模型：平移、偏航，再以落脚面为支点还原侧倾与挤压。
    float scale = max(uTransform.y, 0.1);
    float breath = sin(uTime * 2.3 + uAnim.y) * 0.010;
    float squash = uTransform.z + breath;
    vec3 stretch = vec3(1.0 - squash * 0.52, 1.0 + squash, 1.0 - squash * 0.52);
    float lean = uPose.w;
    mat2 invYaw = rot2(-uTransform.x);

    vec3 ro = (uCamPos - uOrigin) / scale;
    ro.xz = invYaw * ro.xz;
    ro.y -= FLOOR;
    ro.x -= lean * ro.y;
    ro /= stretch;
    ro.y += FLOOR;
    vec3 dir = rd;
    dir.xz = invYaw * dir.xz;
    dir.x -= lean * dir.y;
    dir = normalize(dir / stretch);

    vec3 lo = vec3(-0.88, -0.90, -0.88);
    vec3 hi = vec3(0.88, uMascotId == 3 ? 1.44 : 1.22, 0.74);
    vec3 invDir = 1.0 / mix(vec3(1e-7), dir, greaterThan(abs(dir), vec3(1e-7)));
    vec3 a = (lo - ro) * invDir;
    vec3 b = (hi - ro) * invDir;
    vec3 enter = min(a, b);
    vec3 leave = max(a, b);
    float tNear = max(0.02, max(enter.x, max(enter.y, enter.z)));
    float tFar = min(leave.x, min(leave.y, leave.z));
    if (tNear > tFar) discard;

    // 步进时记录擦边最近点。未命中但不足一像素的射线按覆盖率输出，得到平滑轮廓。
    float t = tNear;
    float nearest = 1e5;
    float tNearest = tNear;
    bool found = false;
    bool escaped = false;
    vec2 hit = vec2(0.0);
    for (int i = 0; i < 72; ++i) {
        hit = mapMascot(ro + dir * t);
        float pixel = t * uPixel;
        float cone = hit.x / pixel;
        if (cone < nearest) {
            nearest = cone;
            tNearest = t;
        }
        if (hit.x < max(0.0014, pixel * 0.35)) {
            found = true;
            break;
        }
        // 掠射光线至少前进一像素，不在轮廓外缘空耗步数。
        t += max(hit.x * 0.92, pixel);
        if (t > tFar) {
            escaped = true;
            break;
        }
    }
    float coverage = 1.0;
    if (!found) {
        // 步数耗尽说明光线仍困在夹缝里，落到最近表面，避免透出背景。
        coverage = escaped ? 1.0 - smoothstep(0.35, 1.45, nearest) : 1.0 - smoothstep(4.0, 8.0, nearest);
        if (coverage < 0.02) discard;
        t = tNearest;
        hit = mapMascot(ro + dir * t);
    }

    vec3 local = ro + dir * t;
    vec3 normalLocal = calcNormal(local);

    vec3 offset = vec3(local.x, local.y - FLOOR, local.z) * stretch;
    offset.x += lean * offset.y;
    offset.y += FLOOR;
    offset.xz = rot2(uTransform.x) * offset.xz;
    vec3 world = uOrigin + offset * scale;
    vec4 clip = uViewProj * vec4(world, 1.0);
    gl_FragDepth = clip.z / max(clip.w, 1e-5) * 0.5 + 0.5;

    vec3 N = normalLocal / stretch;
    N.y -= lean * N.x;
    N.xz = rot2(uTransform.x) * N.xz;
    N = normalize(N);
    vec3 V = normalize(uCamPos - world);

    vec3 lightLocal = KEY_DIR;
    lightLocal.xz = invYaw * lightLocal.xz;
    lightLocal.x -= lean * lightLocal.y;
    lightLocal = normalize(lightLocal / stretch);

    bool glassy = hit.y == EYE || hit.y == GEM;
    float ao = glassy ? 1.0 : calcAO(local, normalLocal);
    float visibility = 1.0;
    // 背光面本就处于暗部，无需再追踪阴影。
    if (!glassy && hit.y != GOLD && dot(normalLocal, lightLocal) > -0.5) {
        visibility = calcSoftShadow(local + normalLocal * 0.02, lightLocal);
    }
    vec3 color = shadeMaterial(local, N, V, hit.y, ao, visibility);
    fragColor = vec4(clamp(color, 0.0, 1.0) * coverage, coverage);
}
)";

}  // namespace onebox::android
