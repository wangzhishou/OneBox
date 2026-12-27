#pragma once

namespace onebox::android {

/**
 * 祈福墙纯代码 3D SDF 雕塑片元着色器（按 ARTIFACT_ID 特化懒编译，零贴图字节）：
 *   0 = 金线莲纹木鱼 + 挥敲木槌
 *   1 = 铜釉三足莲瓣香炉 + 三柱燃香
 *   2 = 德化白瓷招财猫 + 可摆动招财爪 + 暖金大判
 *   3 = 象牙白瓷镶金法蒂玛之手 + 深蓝琉璃守护眼
 *   4 = 翡翠琉璃四叶草 + 细金叶脉 + 中心晨露珍珠
 *   5 = 古金捕梦网 + 紫水晶月石核心 + 四羽与菱晶坠
 *   6 = 羊脂白玉镶金许愿骨 + 嵌饰四角星徽
 *   7 = 精铸暖金马蹄铁 + 翡翠四叶徽饰
 *   8 = 红袍财神 + 翡翠官帽与方孔钱帽翅 + 双手捧起的金元宝
 *
 * 性能与画质要点：
 * - `#define ZERO (min(uZero, 0))` 防止移动 GPU 编译器展开循环，编译耗时极低；
 * - 射线锥角覆盖率抗锯齿（`hit.x / pixel`），边缘如矢量般锐利平滑；
 * - 单 Pass 同时计算 3D PBR 器物材质 + 地面柔和接触阴影，Premultiplied Alpha 输出。
 */
constexpr const char* kBlessingArtifactSdfFragBody = R"(
precision highp float;

#ifndef ARTIFACT_ID
#define ARTIFACT_ID 0
#endif

in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform float uTime;
uniform float uYaw;
uniform float uPitch;
uniform float uTap;      // 0..1 互动动画时间线
uniform float uPulse;    // 0..1 点击/里程碑发光强度
uniform float uSquash;   // 受击弹性压扁量
uniform float uCharge;   // 0..1 长按蓄力祈愿进度
uniform float uIsDark;
uniform vec2 uHeroCenter;
uniform int uZero;
uniform vec4 uAccent;

#define ZERO (min(uZero, 0))

// 材质 ID
const float MAT_SANDALWOOD   = 1.0;
const float MAT_GOLD         = 2.0;
const float MAT_BRONZE      = 3.0;
const float MAT_PORCELAIN    = 4.0;
const float MAT_JADE         = 5.0;
const float MAT_CRIMSON      = 6.0;
const float MAT_ROSE         = 7.0;
const float MAT_EMBER        = 8.0;
const float MAT_SAPPHIRE     = 9.0;
const float MAT_AMETHYST     = 10.0;
const float MAT_PEARL        = 11.0;
const float MAT_IRIS         = 12.0;
const float MAT_STEM         = 13.0;
const float MAT_FEATHER      = 14.0;
const float MAT_ASH          = 15.0;
const float MAT_HANDLE       = 16.0;
const float MAT_PAW          = 17.0;
const float MAT_BELL         = 18.0;
const float MAT_COIN         = 19.0;

// ─── 3D SDF 基础原语 ──────────────────────────────────────────────────────────

mat2 rot2(float a) {
    float c = cos(a);
    float s = sin(a);
    return mat2(c, -s, s, c);
}

float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float smax(float a, float b, float k) {
    return -smin(-a, -b, k);
}

vec2 opU(vec2 a, vec2 b) {
    return a.x < b.x ? a : b;
}

float sdSphere(vec3 p, float r) {
    return length(p) - r;
}

float sdEllipsoid(vec3 p, vec3 r) {
    float k0 = length(p / r);
    float k1 = length(p / (r * r));
    return k0 * (k0 - 1.0) / max(k1, 1e-4);
}

float sdBox(vec3 p, vec3 b) {
    vec3 q = abs(p) - b;
    return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0);
}

float sdRoundBox(vec3 p, vec3 b, float r) {
    return sdBox(p, b) - r;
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
    return length(vec2(length(p.xz) - t.x, p.y)) - t.y;
}

float sdTorusXY(vec3 p, vec2 t) {
    return length(vec2(length(p.xy) - t.x, p.z)) - t.y;
}

float sdCappedTorusXY(vec3 p, vec2 sc, float ra, float rb) {
    p.x = abs(p.x);
    float k = (sc.y * p.x > sc.x * p.y) ? dot(p.xy, sc) : length(p.xy);
    return sqrt(max(0.0, dot(p, p) + ra * ra - 2.0 * ra * k)) - rb;
}

float sdCylinderY(vec3 p, float h, float r) {
    vec2 d = abs(vec2(length(p.xz), p.y)) - vec2(r, h);
    return min(max(d.x, d.y), 0.0) + length(max(d, 0.0));
}

float sdOctahedron(vec3 p, float s) {
    p = abs(p);
    return (p.x + p.y + p.z - s) * 0.57735027;
}

// ─── 3D 祈福雕塑 SDF 定义 ────────────────────────────────────────────────

uniform vec4 uPrimary;
uniform vec4 uSecondary;
uniform vec4 uTertiary;
#if ARTIFACT_ID == 1
uniform vec4 uRipples[4]; // .z = tap smoke surge age (0..2.65s), .w = strength
#endif

#if ARTIFACT_ID == 0
const vec3 fishCenter = vec3(-0.075, 0.038, 0.0);
const vec3 pivot = vec3(0.691, 0.380, 0.065);
mat2 malletFrame;

// A flared, curved slot tangent to the round sound hole, in the wood's local frame.
float soundHole(vec2 q) {
    q -= vec2(0.084, -0.014);
    float x = max(-q.x, 0.0);
    float slot = max(q.x, abs(q.y - x * (0.13 + 0.12 * x)) - 0.017 - 0.043 * x);
    return smin(slot, length(q) - 0.092, 0.041);
}

vec2 mapWoodenFish(vec3 p) {
    vec3 q = p - fishCenter;
    float shell = sdEllipsoid(q, vec3(0.507, 0.441, 0.475));
    // The carved loop is part of the same block. Leave a rounded bridge at its roots.
    vec3 loop = q - vec3(0.515, -0.008, 0.0);
    float grip = sdTorusXY(loop, vec2(0.173, 0.064));
    shell = smin(shell, grip, 0.066);
    shell = smax(shell, -(q.y + 0.381), 0.055);
    float chamber = sdEllipsoid(q, vec3(0.420, 0.350, 0.390));
    float opening = soundHole(q.xy);
    shell = smax(shell, -smin(chamber, opening, 0.028), 0.028);
    // A central baffle keeps bright wallpaper out of the sound hole.
    float baffle = sdEllipsoid(q - vec3(0.045, 0.0, 0.0), vec3(0.288, 0.354, 0.064));
    vec2 res = vec2(min(shell, baffle), MAT_SANDALWOOD);

    // Turned handle, brass collar and padded striker. The local X axis points to the grip.
    vec3 h = p - pivot;
    h.xy = malletFrame * h.xy;
    float shaft = sdCapsule(h, vec3(-0.672, 0.0, 0.0), vec3(0.0), 0.028);
    float gripEnd = sdCapsule(h, vec3(-0.216, 0.0, 0.0), vec3(0.0), 0.042);
    res = opU(res, vec2(smin(shaft, gripEnd, 0.015), MAT_HANDLE));
    float collar = sdCylinderY((h + vec3(0.575, 0.0, 0.0)).yxz, 0.030, 0.043) - 0.006;
    res = opU(res, vec2(collar, MAT_GOLD));
    float head = sdSphere(h + vec3(0.720, 0.0, 0.0), 0.112);
    return opU(res, vec2(head, MAT_PORCELAIN));
}
#elif ARTIFACT_ID == 2
float wave;
float bellOffset;
#elif ARTIFACT_ID == 3
float swing;
#elif ARTIFACT_ID == 4
vec3 cloverFrame(vec3 p) {
    p.y -= 0.05;
    p.xy = abs(rot2(sin(uTime * 1.4) * 0.032) * p.xy);
    p.xy = vec2(min(p.x, p.y), max(p.x, p.y));
    p.z -= p.y * (0.08 + sin(uTap * 3.14159) * 0.15) + 0.6 * p.x * p.x;
    return p;
}
#elif ARTIFACT_ID == 5
float strandIndex(vec3 q) {
    // Account for the common swing before folding so the tips stay in their sector.
    float swing = sin(uTap * 12.566) * (1.0 - uTap) * 0.086;
    return clamp(floor((q.x - (q.y + 0.34) * swing) / 0.177 + 0.5), -2.0, 2.0);
}

vec3 featherFrame(vec3 q, float i) {
    q.x -= i * 0.177;
    q.y += sqrt(0.422 * 0.422 - i * i * 0.177 * 0.177);
    float impulse = sin(uTap * 12.566) * (1.0 - uTap);
    q.xy = rot2(sin(uTime * 1.9 + i * 0.9) * 0.032 + impulse * 0.086) * q.xy;
    q.x -= i * 0.005 * sin(8.0 * q.y);
    return q;
}
#elif ARTIFACT_ID == 8
const float MAT_FACE = 20.0;
const float MAT_SKIN = 21.0;
const float MAT_HAIR = 22.0;
const float MAT_ROBE = 23.0;
const float MAT_HAT = 24.0;
const float MAT_INGOT = 25.0;
float offeringLift;

// Half-model coordinates (x >= 0). A curved brim follows the forehead.
vec2 wealthHat(vec3 p) {
    vec3 h = p - vec3(0.0, 0.508, -0.012);
    h.y -= 0.18 * h.z;
    float crown = sdCylinderY(h - vec3(0.0, 0.084, -0.026), 0.034, 0.128) - 0.093;
    float brim = sdCylinderY(h, 0.014, 0.213) - 0.086;
    vec2 res = vec2(min(crown, brim), MAT_HAT);
    float band = sdCylinderY(h + vec3(0.0, 0.076, 0.0), 0.008, 0.286) - 0.016;
    res = opU(res, vec2(band, MAT_GOLD));
    vec3 jade = h - vec3(0.0, -0.006, 0.297);
    res = opU(res, vec2(sdTorusXY(jade, vec2(0.063, 0.014)), MAT_GOLD));
    res = opU(res, vec2(sdEllipsoid(jade, vec3(0.057, 0.057, 0.035)), MAT_JADE));

    // The diamond-shaped holes pass all the way through the coins.
    vec3 c = p - vec3(0.438, 0.408, 0.0);
    float wing = sdCapsule(c, vec3(-0.184, 0.028, 0.0), vec3(-0.065, 0.0, 0.0), 0.022);
    float coin = sdCylinderY(c.xzy, 0.015, 0.083) - 0.009;
    coin = smax(coin, 0.030 - dot(abs(c.xy), vec2(0.7071)), 0.007);
    float lip = sdTorusXY(vec3(c.xy, abs(c.z) - 0.022), vec2(0.079, 0.009));
    return opU(res, vec2(min(wing, min(coin, lip)), MAT_COIN));
}

vec2 wealthHead(vec3 p) {
    vec3 q = p - vec3(0.0, 0.259, 0.012);
    float head = sdEllipsoid(q, vec3(0.286, 0.247, 0.262));
    float ear = sdEllipsoid(q - vec3(0.278, -0.010, 0.023), vec3(0.055, 0.100, 0.062));
    float nose = sdEllipsoid(q - vec3(0.0, -0.016, 0.257), vec3(0.038, 0.030, 0.033));
    vec2 res = vec2(smin(head, nose, 0.016), MAT_FACE);
    res = opU(res, vec2(ear, MAT_SKIN));
    float hair = sdEllipsoid(q + vec3(0.0, -0.032, 0.050), vec3(0.294, 0.265, 0.245));
    hair = smax(hair, q.z - 0.118 - q.y * 0.36, 0.017);
    res = opU(res, vec2(hair, MAT_HAIR));
    if (p.z + res.x < 0.12) return res;

    // The moustache curls down around the smile. A tapered beard rests on the collar.
    vec3 m = p - vec3(0.052, 0.138, 0.265);
    m.y += 0.009 * (1.0 - smoothstep(0.0, 0.053, p.x));
    m.z += min(2.55 * p.x * p.x, 0.038);
    float curl = length(max(m.xy, 0.0)) - 0.067;
    float moustache = length(vec3(curl, min(m.y + 0.047, 0.0), m.z))
                   - 0.006 - 0.018 * smoothstep(-0.047, 0.035, m.y);
    vec3 b = p - vec3(0.0, -0.007, 0.248);
    b.yz = mat2(0.8, 0.6, -0.6, 0.8) * b.yz;
    b.x -= 0.023 * smoothstep(-0.070, 0.045, b.y);
    float beard = sdEllipsoid(b, vec3(0.082, 0.124, 0.055));
    return opU(res, vec2(min(moustache * 0.79, beard), MAT_HAIR));
}

vec2 wealthRobe(vec3 p) {
    // Bell-shaped robe with a flat foot, rounded hem and gold collar.
    float r = length(p.xz);
    float robe = smax(r - 0.303 + 0.112 * p.y, abs(p.y + 0.300) - 0.362, 0.072);
    robe = smax(robe, length(vec2(r, max(p.y + 0.233, 0.0))) - 0.371, 0.080);
    vec2 res = vec2(robe, MAT_ROBE);
    float collar = length(vec2(r - 0.221 - 0.040 * p.z, p.y - 0.043 + 0.062 * p.z)) - 0.029;
    res = opU(res, vec2(collar, MAT_GOLD));
    if (p.z + res.x < -0.11) return res;

    // Both cuffs, hands and the ingot share the same lift so the grip never slips.
    p.y -= offeringLift;
    float sleeve = sdRoundCone(p, vec3(0.219, -0.117 - offeringLift, 0.038), vec3(0.312, -0.303, 0.174), 0.145, 0.164);
    vec3 cuff = p - vec3(0.289, -0.343, 0.327);
    cuff.xz = mat2(0.92, -0.392, 0.392, 0.92) * cuff.xz;
    cuff.xy = mat2(0.951, 0.309, -0.309, 0.951) * cuff.xy;
    float edge = length(vec2(cuff.x, 0.633 * cuff.y)) - 0.105;
    float flare = smax(edge, abs(cuff.z + 0.071) - 0.075, 0.045);
    float opening = smax(edge + 0.026, -cuff.z - 0.104, 0.040);
    sleeve = smax(smin(sleeve, flare, 0.036), -opening, 0.016);
    res = opU(res, vec2(sleeve, MAT_CRIMSON));
    if (p.z + res.x < 0.15) return res;
    float braid = length(vec2(edge + 0.013, cuff.z)) - 0.018;
    res = opU(res, vec2(braid, MAT_GOLD));

    vec3 palm = p - vec3(0.206, -0.275, 0.388);
    float wrist = sdCapsule(palm, vec3(0.069, -0.026, -0.158), vec3(0.049, -0.019, -0.069), 0.064);
    res = opU(res, vec2(wrist, palm.z > -0.056 ? MAT_GOLD : MAT_CRIMSON));
    float hand = sdCapsule(palm, vec3(0.047, -0.018, -0.068), vec3(0.002, -0.011, 0.009), 0.057);
    float thumb = sdCapsule(palm, vec3(0.023, 0.010, 0.017), vec3(-0.008, 0.045, 0.047), 0.027);
    float finger = clamp(floor((palm.y + 0.015) / 0.029 + 0.5), -1.0, 1.0);
    palm.y -= 0.029 * finger - 0.015;
    float fingers = sdCapsule(palm, vec3(0.023, 0.0, 0.026), vec3(-0.028, 0.0, 0.055), 0.020);
    res = opU(res, vec2(smin(smin(hand, thumb, 0.017), fingers, 0.012), MAT_SKIN));

    // Carve the upturned boat from a gold oval and set a separate dome in its well.
    vec3 g = p - vec3(0.0, -0.174, 0.382);
    float bowl = sdEllipsoid(g, vec3(0.245, 0.208, 0.149));
    float lip = (g.y + 0.038 - 1.95 * g.x * g.x) * 0.76;
    bowl = smax(bowl, lip, 0.018);
    float well = sdEllipsoid(g - vec3(0.0, 0.068, 0.0), vec3(0.225, 0.146, 0.128));
    bowl = smax(bowl, -well, 0.011);
    float dome = sdEllipsoid(g + vec3(0.0, 0.042, 0.0), vec3(0.134, 0.106, 0.103));
    return opU(res, vec2(min(bowl, dome), MAT_INGOT));
}
#endif

vec2 mapArtifact(vec3 p) {
#if ARTIFACT_ID == 0
    return mapWoodenFish(p);

#elif ARTIFACT_ID == 1
    // ── 1: 古铜釉三足莲瓣香炉 + 三柱燃香 ──
    vec3 bp = p - vec3(0.0, -0.22, 0.0);
    // 炉腹（饱满古雅微扁球体）+ 顶部微收炉口 + 雕金口沿
    float belly = sdEllipsoid(bp, vec3(0.50, 0.30, 0.50));
    float neck = sdCylinderY(bp - vec3(0.0, 0.20, 0.0), 0.09, 0.38);
    float body = smin(belly, neck, 0.09);
    // 莲瓣微浮雕（10 瓣对称）
    float petalAng = atan(bp.z, abs(bp.x) + 0.00001);
    float petalRelief = 0.014 * pow(0.5 + 0.5 * cos(petalAng * 10.0), 2.0)
        * smoothstep(-0.24, 0.02, bp.y) * (1.0 - smoothstep(0.08, 0.22, bp.y));
    body -= petalRelief;

    // 炉内凹腔与素白香灰
    float cavity = sdEllipsoid(bp - vec3(0.0, 0.30, 0.0), vec3(0.35, 0.14, 0.35));
    float vessel = smax(body, -cavity, 0.02);

    // 三足（120° 对称外撇稳立）
    float legs = 1e5;
    for (int i = ZERO; i < 3; ++i) {
        float a = float(i) * 2.0943951 + 0.5235988;
        vec3 dirXZ = vec3(cos(a), 0.0, sin(a));
        vec3 legTop = dirXZ * 0.28 + vec3(0.0, -0.20, 0.0);
        vec3 legBot = dirXZ * 0.371 + vec3(0.0, -0.394, 0.0);
        legs = min(legs, sdRoundCone(bp, legTop, legBot, 0.075, 0.048));
    }
    vessel = smin(vessel, legs, 0.05);

    // 双对称云耳
    vec3 ep = vec3(abs(bp.x), bp.y, bp.z);
    float ear = sdTorusXY(ep - vec3(0.49, 0.08, 0.0), vec2(0.125, 0.036));
    ear = max(ear, -(ep.x - 0.36));
    vessel = smin(vessel, ear, 0.035);

    vec2 res = vec2(vessel, MAT_BRONZE);

    // 口沿细金圈
    float rim = sdTorus(bp - vec3(0.0, 0.275, 0.0), vec2(0.39, 0.030));
    res = opU(res, vec2(rim, MAT_GOLD));

    // 素白香灰穹丘
    float ash = sdEllipsoid(bp - vec3(0.0, 0.22, 0.0), vec3(0.35, 0.065, 0.35));
    res = opU(res, vec2(ash, MAT_ASH));

    // 三柱细檀香 + 发光香火头
    float sticks = 1e5;
    float embers = 1e5;
    for (int i = ZERO; i < 3; ++i) {
        float ox = (float(i) - 1.0) * 0.125;
        float topY = 0.825;
        vec3 basePos = vec3(ox, 0.22, 0.0);
        vec3 tipPos = vec3(ox, topY, 0.0);
        sticks = min(sticks, sdCapsule(bp, basePos, tipPos, 0.017));
        embers = min(embers, sdSphere(bp - tipPos, 0.025 + uPulse * 0.008));
    }
    res = opU(res, vec2(sticks, MAT_SANDALWOOD));
    res = opU(res, vec2(embers, MAT_EMBER));
    return res;

#elif ARTIFACT_ID == 2
    // Calico beckoning cat. The lifted paw is on the viewer's left as in the thumbnail.
    vec3 cp = p + vec3(0.0, 0.018, 0.0);
    vec3 sym = vec3(abs(cp.x), cp.y, cp.z);
    float torso = sdEllipsoid(cp - vec3(0.0, -0.238, 0.0), vec3(0.406, 0.386, 0.334));
    float head = sdEllipsoid(cp - vec3(0.0, 0.297, 0.024), vec3(0.436, 0.312, 0.35));
    vec3 ear = sym - vec3(0.255, 0.486, 0.0);
    float outer = sdRoundCone(ear, vec3(0.0), vec3(0.079, 0.209, -0.018), 0.125, 0.040);
    float cat = smin(smin(torso, head, 0.075), outer, 0.04);
    cat = smin(cat, sdEllipsoid(sym - vec3(0.23, -0.537, 0.155), vec3(0.146, 0.106, 0.192)), 0.037);
    cat = smax(cat, -cp.y - 0.617, 0.024);
    vec2 res = vec2(cat, MAT_PORCELAIN);
    float inner = sdRoundCone(ear, vec3(0.012, 0.044, 0.064), vec3(0.073, 0.177, 0.026), 0.068, 0.022);
    res = opU(res, vec2(inner, MAT_ROSE));

    vec3 paw = cp - vec3(-0.315, -0.19, 0.112);
    paw.yz = rot2(wave) * paw.yz;
    float arm = sdCapsule(paw, vec3(0.0), vec3(-0.116, 0.43, 0.093), 0.084);
    float pad = sdEllipsoid(paw - vec3(-0.124, 0.444, 0.098), vec3(0.111, 0.10, 0.101));
    res = opU(res, vec2(smin(arm, pad, 0.042), MAT_PAW));

    float collar = sdTorus(cp - vec3(0.0, 0.034, 0.018), vec2(0.31, 0.036));
    res = opU(res, vec2(collar, MAT_CRIMSON));
    float bell = sdSphere(cp - vec3(bellOffset, -0.012, 0.368), 0.064);
    res = opU(res, vec2(bell, MAT_BELL));
    vec3 coin = cp - vec3(0.056, -0.307, 0.35);
    coin.xy = rot2(-0.23) * coin.xy;
    float plate = sdCylinderY(vec3(coin.x, coin.z, coin.y * 0.79), 0.023, 0.167) - 0.013;
    res = opU(res, vec2(plate, MAT_COIN));
    float hand = sdCapsule(cp, vec3(0.303, -0.132, 0.168), vec3(0.233, -0.161, 0.368), 0.091);
    return opU(res, vec2(hand, MAT_PAW));

#elif ARTIFACT_ID == 3
    // The five lobes share a single domed enamel face and a continuous metal bezel.
    vec2 q = vec2(abs(p.x), p.y - 0.015);
    float hand = length((q - vec2(0.0, 0.045)) * vec2(0.88, 1.0)) - 0.345;
    hand = smin(hand, length(q - vec2(0.0, clamp(q.y, 0.14, 0.563))) - 0.109, 0.026);
    hand = smin(hand, length(q - vec2(0.213, clamp(q.y, 0.13, 0.478))) - 0.098, 0.024);
    float t = clamp(dot(q - vec2(0.255, -0.066), vec2(2.05, 3.76)), 0.0, 1.0);
    float thumb = length(q - vec2(0.255, -0.066) - t * vec2(0.112, 0.205)) - 0.108;
    hand = smin(hand, thumb, 0.042);
    float slab = smax(hand, abs(p.z) - 0.073 + 0.095 * dot(q, q), 0.044);
    vec2 res = vec2(slab, hand > -0.026 ? MAT_GOLD : MAT_PORCELAIN);

    vec3 eye = vec3(q.x, p.y - 0.046, abs(p.z) - 0.066);
    float almond = length(vec2(eye.x, abs(eye.y) + 0.202)) - 0.292;
    float lens = smax(almond, abs(eye.z) - 0.018, 0.014);
    res = opU(res, vec2(lens, almond > -0.018 ? MAT_SAPPHIRE : MAT_PEARL));
    float iris = sdEllipsoid(eye, vec3(0.085, 0.081, 0.056));
    res = opU(res, vec2(iris, MAT_IRIS));

    if (p.y < -0.08 + res.x) {
        float idx = clamp(floor(q.x / 0.177 + 0.5), 0.0, 2.0);
        vec3 drop = p - vec3(sign(p.x) * idx * 0.177, -0.275 + idx * idx * 0.056, 0.0);
        drop.xy = rot2(swing + 0.043 * sin(2.0 * uTime + idx)) * drop.xy;
        float len = 0.332 - 0.023 * idx;
        float thread = length(vec3(drop.x, drop.y - clamp(drop.y, -len, 0.0), drop.z)) - 0.008;
        float beadIdx = clamp(floor(-drop.y / 0.074 + 0.5), 1.0, 3.0);
        float bead = length(drop + vec3(0.0, beadIdx * 0.074, 0.0)) - 0.027;
        float gem = beadIdx == 1.0 ? MAT_ROSE : (beadIdx == 2.0 ? MAT_SAPPHIRE : MAT_JADE);
        res = opU(res, vec2(thread, MAT_GOLD));
        res = opU(res, vec2(bead, gem));
        drop.y += len;
        if (idx == 0.0) {
            float pendant = sdCylinderY(drop.xzy, 0.020, 0.075) - 0.008;
            res = opU(res, vec2(pendant, length(drop.xy) > 0.069 ? MAT_GOLD : MAT_ROSE));
        } else {
            res = opU(res, vec2(sdOctahedron(drop * vec3(1.0, 0.63, 1.0), 0.041), MAT_GOLD));
        }
    }
    return res;

#elif ARTIFACT_ID == 4
    // Fold four heart-shaped leaves into one sector. Both faces carry the same veins.
    vec3 leaf = cloverFrame(p);
    float lobe = length(leaf.xy - vec2(0.119, 0.393)) - 0.155;
    float base = length(leaf.xy - vec2(0.0, clamp(leaf.y, 0.022, 0.317))) - 0.055 - 0.47 * leaf.y;
    float outline = smin(lobe, max(base, leaf.y - 0.403), 0.058);
    float leafZ = abs(leaf.z) - 0.05 + 0.48 * leaf.x * leaf.x;
    float blade = smax(outline, leafZ, 0.042);
    vec2 res = vec2(blade, outline > -0.014 ? MAT_GOLD : MAT_JADE);
    vec3 stem = p - vec3(0.0, 0.05, -0.085);
    stem.x += stem.y * (0.51 * stem.y + 0.11);
    float stalk = sdCapsule(stem, vec3(0.0), vec3(0.0, -0.709, 0.0), 0.024);
    res = opU(res, vec2(stalk * 0.85, MAT_STEM));
    vec3 center = p - vec3(0.0, 0.05, 0.047);
    res = opU(res, vec2(sdTorusXY(center, vec2(0.096, 0.015)), MAT_GOLD));
    return opU(res, vec2(sdSphere(center, 0.094), MAT_PEARL));

#elif ARTIFACT_ID == 5
    vec3 q = p - vec3(0.0, 0.196, 0.0);
    vec2 res = vec2(sdTorusXY(q, vec2(0.422, 0.027)), MAT_AMETHYST);
    float golden = sdTorusXY(q, vec2(0.393, 0.010));
    golden = min(golden, sdCapsule(q, vec3(0.0, 0.428, 0.0), vec3(0.0, 0.597, 0.0), 0.008));
    res = opU(res, vec2(sdSphere(q - vec3(0.0, 0.532, 0.0), 0.031), MAT_ROSE));
    if (q.y > -0.44 - res.x) {
        // Mirror eight curved sections of the woven web into a single octant.
        vec2 w = abs(q.xy);
        w = vec2(max(w.x,w.y), min(w.x,w.y));
        if (w.y > 0.414214 * w.x) w = vec2(w.x + w.y, w.x - w.y) * 0.707107;
        float arc = length(w - vec2(0.515, 0.0)) - 0.215;
        float inner = length(w - vec2(0.311, 0.129)) - 0.148;
        float web = length(vec2(min(abs(arc),abs(inner)), q.z)) - 0.006;
        web = max(web, length(q.xy) - 0.406);
        golden = min(golden, web);
        float knot = length(vec3(w - vec2(0.30, 0.0), q.z)) - 0.021;
        res = opU(res, vec2(knot, MAT_SAPPHIRE));
        vec3 moon = q - vec3(0.346, -0.112, 0.036);
        float crescent = max(length(moon.xy) - 0.090, 0.083 - length(moon.xy - vec2(0.038, 0.025)));
        golden = min(golden, smax(crescent, abs(moon.z) - 0.017, 0.014));
        res = opU(res, vec2(sdSphere(q, 0.107), MAT_AMETHYST));
        golden = min(golden, sdTorusXY(q, vec2(0.113, 0.012)));
        golden = min(golden, sdCapsule(q, vec3(0.0, -0.3, 0.0), vec3(0.0, 0.3, 0.0), 0.006));
    }
    res = opU(res, vec2(golden, MAT_GOLD));
    if (q.y < -0.14 + res.x) {
        // Fold to the closest strand before evaluating the bead and feather.
        float i = strandIndex(q);
        vec3 f = featherFrame(q, i);
        float len = i == 1.0 ? 0.386 : 0.182;
        float cord = length(vec3(f.x, f.y - clamp(f.y, -len, 0.0), f.z)) - 0.008;
        res = opU(res, vec2(cord, MAT_GOLD));
        res = opU(res, vec2(length(f + vec3(0.0, len * 0.32, 0.0)) - 0.028, MAT_ROSE));
        res = opU(res, vec2(length(f + vec3(0.0, len * 0.69, 0.0)) - 0.023, MAT_SAPPHIRE));
        if (i == 1.0) {
            f.y += len + 0.044;
            res = opU(res, vec2(sdOctahedron(f * vec3(1.0, 0.61, 1.0), 0.041), MAT_AMETHYST));
        } else {
            float h = i == 0.0 ? 0.214 : 0.184;
            f.y += h + 0.157;
            float vane = length(vec2(abs(f.x) + 0.24, f.y)) - length(vec2(0.24, h));
            float feather = smax(vane, abs(f.z) - 0.027 + 0.30 * abs(f.x), 0.025);
            res = opU(res, vec2(feather, MAT_FEATHER));
        }
    }
    return res;

#elif ARTIFACT_ID == 6
    // A swept, tapered ivory fork with rounded tips and a star set into its crown.
    float down = clamp(0.361 - p.y, 0.0, 0.87);
    float spread = 0.409 + 0.064 * sin(uTap * 9.425) * (1.0 - uTap);
    float x = down * (2.24 - 1.24 * down) * spread;
    vec3 arm = vec3(abs(p.x) - x, p.y - 0.361 + down, p.z);
    float radius = 0.091 - 0.028 * sin(down * 3.61) + 0.013 * smoothstep(0.78, 0.86, down);
    float fork = length(arm) - radius;
    float crown = sdCapsule(p, vec3(0.0, 0.31, 0.0), vec3(0.0, 0.53, 0.0), 0.114);
    float bone = smin(fork, crown, 0.083);
    float cuff = abs(down - 0.747);
    vec2 res = vec2(bone * 0.82, cuff < 0.022 || abs(p.z) < 0.019 ? MAT_GOLD : MAT_PEARL);
    vec3 setting = p - vec3(0.0, 0.332, 0.104);
    res = opU(res, vec2(sdTorusXY(setting, vec2(0.121, 0.014)), MAT_GOLD));
    res = opU(res, vec2(sdEllipsoid(setting, vec3(0.117, 0.117, 0.036)), MAT_PORCELAIN));
    vec2 star = abs(setting.xy);
    float rays = max(0.094 - length(star - 0.094), max(star.x, star.y) - 0.094);
    float crest = smax(rays, abs(setting.z - 0.035) - 0.013, 0.012);
    return opU(res, vec2(crest, MAT_GOLD));
#elif ARTIFACT_ID == 8
    vec3 q = vec3(abs(p.x), p.y, p.z);
    // The robe ends below 0.10 and the hat starts above 0.30. Limit the step
    // to the skipped region so even grazing rays cannot jump over a coin or cuff.
    vec2 res = q.y < 0.20 ? wealthRobe(q) : wealthHat(q);
    res.x = min(res.x, max(abs(q.y - 0.20) + 0.10, length(q.xz) - 0.55));
    if (q.y + res.x > -0.12 && q.y - res.x < 0.56) res = opU(res, wealthHead(q));
    return res;
#else
    // Forged U section, rounded heels, a recessed nail channel and three clover studs.
    vec3 q = vec3(abs(p.x), p.y - 0.067, p.z);
    float arc = sdCappedTorusXY(vec3(q.x, -q.y, q.z), vec2(0.6691, -0.7431), 0.476, 0.119);
    float shoe = smax(arc, abs(q.z) - 0.079, 0.048);
    vec3 end = q - vec3(0.319, 0.354, 0.0);
    end.xy = rot2(0.56) * end.xy;
    shoe = smax(shoe, min(end.y, q.y - 0.164), 0.015);
    shoe = smin(shoe, sdRoundBox(end, vec3(0.112, 0.034, 0.069), 0.026), 0.018);
    vec3 drill = q;
    if (q.y > 0.09) drill.xy = rot2(0.39) * q.xy;
    float hole = length(drill.xy - vec2(0.474, 0.0)) - 0.034;
    shoe = smax(shoe, -hole, 0.014);
    vec2 res = vec2(shoe, MAT_GOLD);
    vec3 stud = q - (q.x > 0.236 ? vec3(0.433, -0.197, 0.083) : vec3(0.0, -0.477, 0.083));
    vec3 leaf = vec3(abs(stud.xy) - vec2(0.037), stud.z);
    float clover = sdEllipsoid(leaf, vec3(0.044, 0.044, 0.033));
    res = opU(res, vec2(clover, MAT_JADE));
    return opU(res, vec2(sdSphere(stud - vec3(0.0, 0.0, 0.027), 0.016), MAT_GOLD));
#endif
}

vec3 calcNormal(vec3 p) {
    vec3 n = vec3(0.0);
    for (int i = ZERO; i < 4; ++i) {
        vec3 e = 0.5773 * (2.0 * vec3((((i + 3) >> 1) & 1), ((i >> 1) & 1), (i & 1)) - 1.0);
        n += e * mapArtifact(p + 0.0018 * e).x;
    }
    return normalize(n);
}

float calcAO(vec3 pos, vec3 nor) {
    float occ = 0.0;
    float sca = 1.0;
    for (int i = ZERO; i < 4; ++i) {
        float h = 0.025 + 0.075 * float(i);
        float d = mapArtifact(pos + h * nor).x;
        occ += (h - d) * sca;
        sca *= 0.68;
    }
    return clamp(1.0 - 2.4 * occ, 0.22, 1.0);
}

float calcSoftShadow(vec3 ro, vec3 rd) {
    float res = 1.0;
    float t = 0.04;
    for (int i = ZERO; i < 16; ++i) {
        float h = mapArtifact(ro + rd * t).x;
        res = min(res, 7.5 * h / max(t, 0.01));
        if (res < 0.08 || t > 1.45) break;
        t += clamp(h, 0.03, 0.16);
    }
    return clamp(res, 0.18, 1.0);
}

// Keep the hue of the active scheme while matching value across light and dark palettes.
vec3 dye(vec3 c, float value) {
    float luma = dot(c, vec3(0.213, 0.715, 0.072));
    return clamp(vec3(value) + (c - luma) * 1.25, 0.04, 1.0);
}

// Five pointed petals, mirrored on both faces of the resonator.
float lotusInlay(vec2 p) {
    p.x = abs(p.x);
    float core = length(vec2(p.x + 0.048, p.y - 0.058)) - 0.066;
    vec2 leaf = rot2(-0.69) * (p - vec2(0.023, 0.012));
    float inner = length(vec2(abs(leaf.x) + 0.052, leaf.y - 0.043)) - 0.066;
    leaf = rot2(-1.28) * (p - vec2(0.018, 0.0));
    float outer = length(vec2(abs(leaf.x) + 0.055, leaf.y - 0.043)) - 0.069;
    return min(abs(core) - 0.0036, min(inner, outer));
}

vec3 shadeArtifact(vec3 p, vec3 N, vec3 V, float matId, float ao, float shadow) {
    vec3 key = normalize(vec3(-0.52, 0.78, 0.65));
    vec3 R = reflect(-V, N);
    float facing = clamp(dot(N, V), 0.0, 1.0);
    float edge = pow(1.0 - facing, 3.0);
    float direct = smoothstep(-0.28, 1.0, dot(N, key)) * shadow;
    float fill = max(dot(N, normalize(vec3(0.85, 0.32, 0.38))), 0.0);
    vec3 bounce = mix(vec3(0.72), dye(uSecondary.rgb, 0.72), 0.38);
    vec3 light = mix(vec3(1.0, 0.91, 0.78), dye(uTertiary.rgb, 0.92), 0.38);
    vec3 rim = mix(vec3(0.86), dye(uPrimary.rgb, 0.86), 0.72);
    vec3 gold = mix(vec3(0.986, 0.644, 0.176), dye(uTertiary.rgb, 0.76), 0.24);

    // In dark schemes, reflect more of the theme in the polished edges.
    gold = mix(gold, dye(uPrimary.rgb, 0.74), 0.18 * uIsDark);
    float metal = matId == MAT_GOLD ? 1.0 : 0.0;
    float gloss = 0.0;
    float visibility = 1.0;
    vec3 base;
#if ARTIFACT_ID == 0
    if (matId == MAT_SANDALWOOD || matId == MAT_HANDLE) {
        vec3 q = p - fishCenter;
        if (matId == MAT_HANDLE) {
            q = p - pivot;
            q.xy = malletFrame * q.xy;
            float trim = min(abs(q.x + 0.217), abs(q.x + 0.022));
            metal = 1.0 - smoothstep(0.005, 0.009, trim);
        } else {
            // Recess darkens with depth, so the lip catches light but the cavity stays deep.
            float depth = length(q / vec3(0.507, 0.441, 0.475));
            visibility = mix(0.15, 1.0, smoothstep(0.79, 1.0, depth));
            float line = abs(soundHole(q.xy) - 0.046);
            float flower = lotusInlay(q.xy - vec2(0.045, 0.153));
            float inlay = min(line - 0.004, flower);
            metal = (1.0 - smoothstep(-0.002, 0.002, inlay)) * smoothstep(0.19, 0.27, abs(q.z));
        }
        // Growth rings cut through the volume. The grain follows the piece as it turns.
        float ring = length(q.yz + vec2(0.53, -0.14)) + 0.060 * q.x;
        ring += 0.014 * sin(8.0 * q.x + 5.0 * q.z) + 0.005 * sin(q.x * 19.0 - 11.0 * q.y);
        float phase = 102.0 * ring + 1.75 * sin(24.0 * ring + 3.0 * q.x);
        float grain = 0.5 + 0.5 * sin(phase);
        float pore = 0.5 + 0.5 * sin(phase * 3.7 + 1.5 * sin(31.0 * q.x));
        float stain = 0.94 + 0.065 * sin(phase * 0.23) - 0.155 * grain * grain * grain + 0.046 * pore;
        base = mix(vec3(0.68, 0.343, 0.098), dye(uTertiary.rgb, 0.39), 0.24);
        vec3 lacquer = mix(vec3(0.39, 0.135, 0.048), dye(uPrimary.rgb, 0.24), 0.36);
        base = mix(base, lacquer, uIsDark) * stain;
        gloss = 0.66 + 0.16 * grain + 0.22 * uIsDark;
    } else {
        // The felt has a neutral, diffuse bounce even with a saturated secondary colour.
        bounce = mix(vec3(0.77, 0.73, 0.71), bounce, 0.35);
        base = mix(vec3(0.96, 0.85, 0.72), bounce, 0.18);
        gloss = 0.13;
    }

#else
    // Local pigments preserve the identity of each object. The current theme supplies
    // the glaze, reflected light and colour of the metal and stone settings.
    vec3 enamel = dye(uPrimary.rgb, 0.56);
    vec3 tint = dye(uTertiary.rgb, 0.62);
    vec3 cream = mix(vec3(0.96, 0.887, 0.75), rim, 0.22 + 0.14 * uIsDark);
    vec3 ink = vec3(0.13, 0.065, 0.05);
    vec3 rose = mix(vec3(0.93, 0.35, 0.36), tint, 0.24);
    vec3 jade = mix(vec3(0.24, 0.65, 0.32), enamel, 0.19 + 0.13 * uIsDark);
    vec3 sapphire = mix(vec3(0.046, 0.31, 0.595), enamel, 0.25);
    vec3 lilac = mix(vec3(0.62, 0.423, 0.84), tint, 0.36);
    base = cream;
    gloss = 0.45;
    if (matId == MAT_PEARL) {
        base = mix(cream, vec3(0.975, 0.97, 0.96), 0.56);
        gloss = 0.76;
    } else if (matId == MAT_JADE || matId == MAT_STEM) {
        base = jade * (matId == MAT_STEM ? 0.68 : 1.0);
        gloss = 0.63;
    } else if (matId == MAT_AMETHYST) {
        base = lilac;
        gloss = 0.98;
    } else if (matId == MAT_ROSE) {
        base = rose;
    } else if (matId == MAT_SAPPHIRE) {
        base = sapphire;
        gloss = 0.91;
    } else if (matId == MAT_CRIMSON) {
        base = mix(vec3(0.79, 0.065, 0.036), tint, 0.125);
        gloss = 0.23;
    }
#if ARTIFACT_ID == 1
    if (matId == MAT_BRONZE) {
        base = mix(vec3(0.50, 0.238, 0.081), dye(uSecondary.rgb, 0.33), 0.23 + 0.19 * uIsDark);
        float line = min(abs(p.y + 0.387), abs(p.y + 0.414));
        float lotus = lotusInlay((p.xy + vec2(0.0, 0.296)) / 1.76);
        metal = max(1.0 - smoothstep(0.004, 0.009, line),
                    (1.0 - smoothstep(-0.002, 0.002, lotus)) * smoothstep(0.28, 0.37, abs(p.z)));
        gloss = 0.65;
    } else if (matId == MAT_SANDALWOOD) {
        base = mix(vec3(0.665, 0.325, 0.084), tint, 0.15);
        metal = 1.0 - smoothstep(0.009, 0.014, abs(p.y - 0.098));
        gloss = 0.14;
    } else if (matId == MAT_EMBER) {
        float flare = clamp(facing * facing + 0.08 * sin(6.5 * uTime) + uPulse * 0.48, 0.0, 1.0);
        return mix(vec3(1.0, 0.28, 0.04), vec3(1.0, 0.94, 0.42), flare);
    } else if (matId == MAT_ASH) {
        base = mix(vec3(0.76, 0.65, 0.52), bounce, 0.33);
        gloss = 0.0;
    }
#elif ARTIFACT_ID == 2
    vec3 cp = p + vec3(0.0, 0.018, 0.0);
    vec2 q = vec2(abs(cp.x), cp.y);
    vec3 orange = mix(vec3(0.98, 0.484, 0.089), tint, 0.15);
    vec3 cocoa = mix(vec3(0.27, 0.114, 0.043), ink, 0.23);
    if (matId == MAT_PORCELAIN) {
        float calico = length(q - vec2(0.322, 0.661)) - 0.255;
        calico = min(calico, length(q - vec2(0.398, -0.298)) - 0.133);
        base = mix(cream, cp.x < 0.0 ? orange : cocoa, 1.0 - smoothstep(-0.004, 0.004, calico));
        if (cp.z > 0.13 && cp.y > 0.1) {
            vec2 eye = q - vec2(0.144, 0.31);
            float blush = length((eye + vec2(-0.076, 0.071)) * vec2(0.58, 1.0));
            base = mix(base, rose, 0.52 * (1.0 - smoothstep(0.012, 0.059, blush)));
            float eyeLine = abs(eye.y - 0.019 + 5.4 * eye.x * eye.x);
            float face = max(eyeLine - 0.014, abs(eye.x) - 0.063);
            vec2 smile = q - vec2(0.047, 0.253);
            face = min(face, max(abs(length(smile) - 0.049) - 0.008, smile.y + 0.009));
            vec2 whisker = q - vec2(0.307, 0.265);
            float wh = abs(whisker.y - clamp(floor(whisker.y / 0.048 + 0.5), -1.0, 1.0)
                            * (0.048 + whisker.x * 0.165));
            face = min(face, max(wh - 0.005, abs(whisker.x) - 0.079));
            base = mix(base, ink, 1.0 - smoothstep(-0.0025, 0.0025, face));
            float nose = length((q - vec2(0.0, 0.255)) * vec2(0.72, 1.0));
            base = mix(base, rose, 1.0 - smoothstep(0.016, 0.022, nose));
            gloss *= smoothstep(0.0, 0.012, face);
        }
    }
    if (matId == MAT_PAW || (matId == MAT_PORCELAIN && cp.y < -0.47 && cp.z > 0.25)) {
        vec2 pad = q - vec2(0.23, -0.558);
        if (matId == MAT_PAW) {
            if (cp.x < 0.0) {
                vec3 moving = cp - vec3(-0.315, -0.19, 0.112);
                moving.yz = rot2(wave) * moving.yz;
                pad = moving.xy + vec2(0.124, -0.448);
            } else {
                pad = rot2(-0.69) * (cp.xy - vec2(0.231, -0.174));
            }
        }
        pad.x = abs(pad.x) - 0.022;
        float toe = max(abs(abs(pad.x) - 0.022) - 0.006, abs(pad.y) - 0.034);
        base = mix(base, rose, 1.0 - smoothstep(-0.002, 0.002, toe));
    }
    if (matId == MAT_BELL || matId == MAT_COIN) {
        vec2 coin = rot2(-0.23) * (cp.xy - vec2(0.056, -0.307));
        float engraving = min(abs(length(coin * vec2(1.0, 0.79)) - 0.145) - 0.004,
                              abs(abs(coin.x) + abs(coin.y) - 0.073) - 0.008);
        engraving = min(engraving, max(abs(abs(coin.y) - 0.116) - 0.005, abs(coin.x) - 0.052));
        if (matId == MAT_BELL) {
            vec2 bell = cp.xy - vec2(bellOffset, -0.012);
            engraving = min(abs(bell.y - 0.009) - 0.004, length(bell + vec2(0.0, 0.021)) - 0.012);
        }
        metal = 1.0;
        gold *= mix(0.33, 1.0, smoothstep(-0.002, 0.002, engraving));
    }
#elif ARTIFACT_ID == 3
    if (matId == MAT_IRIS) {
        vec2 iris = p.xy - vec2(0.0, 0.046);
        base = mix(ink, sapphire, smoothstep(0.035, 0.042, length(iris)));
        base += 0.74 * (1.0 - smoothstep(0.010, 0.015, length(iris - vec2(-0.025, 0.029))));
        gloss = 0.9;
    } else if (matId == MAT_PORCELAIN) {
        vec2 q = vec2(abs(p.x), p.y);
        float petal = length(vec2(q.x, (q.y - 0.043) * 1.46));
        float angle = atan(max(q.x, 0.00001), q.y - 0.043);
        float rays = 0.204 + 0.047 * pow(abs(cos(angle * 4.0)), 4.0);
        metal = (1.0 - smoothstep(rays, rays + 0.006, petal)) * smoothstep(0.172, 0.182, petal);
        vec2 flower = q - (q.x > 0.312 ? vec2(0.37, 0.157) : q.x > 0.11 ? vec2(0.213, 0.462) : vec2(0.0, 0.543));
        float size = 0.047 + 0.009 * cos(atan(flower.x, flower.y) * 5.0);
        vec3 paint = q.x > 0.11 && q.x < 0.312 ? sapphire : rose;
        base = mix(base, paint, 1.0 - smoothstep(size - 0.004, size, length(flower)));
        if (length(flower) < 0.016) metal = 1.0;
        if (q.x + abs(q.y - 0.377) * 0.63 < 0.039) base = sapphire;
    } else if (matId == MAT_ROSE && p.y < -0.48) {
        vec2 q = rot2(swing + 0.043 * sin(2.0 * uTime)) * (p.xy + vec2(0.0, 0.275));
        q.y += 0.332;
        if (length(q) < 0.037 + 0.009 * cos(atan(q.x, q.y) * 5.0)) base = cream;
    }
#elif ARTIFACT_ID == 4
    if (matId == MAT_JADE) {
        vec2 q = cloverFrame(p).xy;
        float midrib = max(q.x - 0.005, q.y - 0.436);
        float veins = max(abs(abs(q.y - q.x * 0.98 - 0.228) - 0.061) - 0.005, q.x - 0.112);
        metal = (1.0 - smoothstep(-0.002, 0.003, min(midrib, veins))) * 0.86;
        base *= 0.85 + 0.39 * q.y;
        base += vec3(0.075, 0.13, 0.033) * smoothstep(0.04, 0.18, q.x);
    }
#elif ARTIFACT_ID == 5
    if (matId == MAT_FEATHER) {
        float i = strandIndex(p - vec3(0.0, 0.196, 0.0));
        vec3 q = featherFrame(p - vec3(0.0, 0.196, 0.0), i);
        float ribs = 0.5 + 0.5 * sin((q.y - abs(q.x) * 1.55) * 164.0);
        base = mix(lilac, rose, abs(i) == 1.0 ? 0.74 : smoothstep(0.26, 0.74, -q.y) * 0.62);
        base *= 0.95 + 0.085 * ribs;
        metal = 0.74 * (1.0 - smoothstep(0.002, 0.006, abs(q.x)));
        gloss = 0.32;
    }
#elif ARTIFACT_ID == 7
    if (matId == MAT_GOLD) {
        vec2 q = vec2(abs(p.x), p.y - 0.067);
        float channel = abs(abs(length(q) - 0.476) - 0.071);
        if (q.y < 0.248) gold *= mix(0.48, 1.0, smoothstep(0.002, 0.009, channel));
    }
#elif ARTIFACT_ID == 8
    vec2 q = vec2(abs(p.x), p.y);
    gold = mix(vec3(1.0, 0.682, 0.157), gold, 0.20);
    if (matId == MAT_FACE || matId == MAT_SKIN) {
        base = vec3(1.0, 0.746, 0.543);
        gloss = 0.23;
        if (matId == MAT_FACE && p.z > 0.10) {
            vec2 eye = q - vec2(0.102, 0.290);
            float cheek = length((eye - vec2(0.061, -0.058)) * vec2(0.73, 1.0));
            base = mix(base, vec3(1.0, 0.339, 0.246), 0.64 * (1.0 - smoothstep(0.0, 0.060, cheek)));
            vec2 brow = eye - vec2(0.006, 0.068);
            float lid = length(vec2(max(abs(eye.x) - 0.031, 0.0), eye.y - 0.018 + 14.0 * eye.x * eye.x));
            float arch = length(vec2(max(abs(brow.x) - 0.035, 0.0), brow.y - 0.013 + 7.0 * brow.x * brow.x));
            float line = min(lid - 0.010, arch - 0.013 + 0.075 * brow.x);
            base = mix(ink, base, smoothstep(-0.002, 0.002, line));
            vec2 mouth = q - vec2(0.0, 0.158);
            float smile = max(length(mouth) - 0.054, mouth.y + 0.009 - 5.5 * mouth.x * mouth.x);
            vec3 lip = mix(vec3(1.0, 0.34, 0.29), vec3(0.71, 0.066, 0.056),
                           smoothstep(0.041, 0.045, length(mouth + vec2(0.0, 0.072))));
            base = mix(lip, base, smoothstep(-0.002, 0.002, smile));
        }
    } else if (matId == MAT_HAIR) {
        base = vec3(0.155, 0.104, 0.103);
        gloss = 0.29;
    } else if (matId == MAT_HAT || matId == MAT_ROBE || matId == MAT_CRIMSON) {
        base = vec3(0.925, 0.126, 0.089);
        gloss = 0.56;
        if (matId == MAT_ROBE) {
            float a = atan(max(q.x, 0.00001), p.z);
            vec2 scallop = vec2((fract(a * 1.910) - 0.5) * 0.191, q.y + 0.626);
            float arch = abs(length(scallop) - 0.074) - 0.008;
            float hem = min(arch, min(q.y + 0.611, abs(q.y + 0.507) - 0.004));
            // A matching coin embroidered on the back, framed by scalloped petals.
            vec2 crest = vec2((3.14159 - a) * 0.33, q.y + 0.225);
            float d = length(crest);
            float petals = 0.129 + 0.012 * cos(8.0 * atan(max(crest.x, 0.00001), crest.y));
            float coin = max(d - 0.090, 0.050 - crest.x - abs(crest.y));
            hem = min(hem, min(coin, abs(d - petals) - 0.006));
            metal = 1.0 - smoothstep(-0.002, 0.002, hem);
        } else if (matId == MAT_HAT) {
            vec2 h = vec2(atan(q.x, p.z + 0.012) * 0.29, q.y - 0.508 - 0.18 * (p.z + 0.012));
            float loop = abs(length(h - vec2(0.114, -0.039)) - 0.043) - 0.008;
            metal = 1.0 - smoothstep(-0.002, 0.002, min(loop, abs(h.y - 0.103) - 0.006));
        }
    } else if (matId == MAT_INGOT || matId == MAT_COIN) {
        metal = 1.0;
        if (matId == MAT_COIN) {
            vec2 c = q - vec2(0.438, 0.408);
            gold *= 0.80 + 0.20 * smoothstep(0.066, 0.073, length(c));
        }
    } else if (matId == MAT_JADE) {
        base = vec3(0.024, 0.58, 0.375);
        base += 0.74 * smoothstep(0.918, 0.998, dot(N, normalize(vec3(-0.28, 0.53, 0.8))));
        gloss = 1.0;
    }
    // Warm diffuse bounce keeps the face readable under the projecting brim.
    float skin = (matId == MAT_FACE || matId == MAT_SKIN) ? 1.0 : 0.0;
    bounce = mix(vec3(0.98, 0.77, 0.80), bounce, 0.22) * (1.0 + skin * 0.53);
    light = mix(vec3(1.0, 0.96, 0.91), light, 0.25);
    direct = smoothstep(-0.47, 1.0, dot(N, key)) * mix(0.33, 1.0, shadow) * (0.65 - 0.14 * skin);
    fill *= 0.68;
    ao = mix(1.0, ao, 0.78 - 0.32 * skin);
#endif
#endif

    // Broad softbox reflection over a satin finish, with a narrow secondary strip on the brass.
    float spec = max(dot(N, normalize(key + V)), 0.0);
    float strip = pow(max(dot(R, normalize(vec3(0.85, 0.36, -0.38))), 0.0), 18.0);
    vec3 diffuse = base * (bounce * mix(0.44, 0.33, uIsDark) + light * direct * 0.94 + bounce * fill * 0.32);
    vec3 sheen = light * shadow * (0.21 * pow(spec, 14.0) + 0.36 * pow(spec, mix(80.0, 170.0, uIsDark)));
    sheen += rim * (0.26 * strip + edge * 0.30);
    vec3 brass = gold * (0.91 + 0.26 * R.y + 0.18 * direct) + light * (strip + 0.34 * pow(spec, 38.0));
#if ARTIFACT_ID == 2
    if (matId == MAT_COIN) brass *= 1.34;
    if (matId == MAT_PORCELAIN || matId == MAT_PAW) diffuse += cream * 0.070 * (1.0 - direct);
#endif
    // Dark and bright reflected bands keep broad metal faces distinct from satin.
    brass *= 0.77 + 0.19 * smoothstep(-0.18, 0.05, R.y) + 0.16 * smoothstep(0.34, 0.49, R.y);
#if ARTIFACT_ID == 8
    // A low reflected softbox sweeps across the downward-facing front of the ingot.
    float low = pow(max(0.0, dot(R, normalize(vec3(-0.42, -0.67, 0.60)))), 7.0);
    brass = mix(brass, gold, 0.37) + vec3(0.37, 0.32, 0.14) * low;
    brass += vec3(0.12, 0.034, 0.0) * smoothstep(0.12, 0.94, -R.y);
    if (matId == MAT_INGOT) {
        float sweep = p.x + 0.38 * (p.y - offeringLift + 0.24) - 0.64 * (uTap - 0.5);
        brass += vec3(0.34, 0.31, 0.23) * sin(3.14159 * uTap) * (1.0 - smoothstep(0.0, 0.065, abs(sweep)));
    }
    diffuse += base * vec3(0.094, 0.064, 0.089) * (1.0 - direct) * facing;
#endif
    vec3 col = mix(diffuse + gloss * sheen, brass, metal);
    col += rim * edge * (0.18 + 0.24 * uIsDark + uCharge * 0.24);
    col += mix(gold, uAccent.rgb, 0.38) * (0.08 + 0.27 * metal) * (uPulse + uCharge);
    return clamp(col * ao * visibility, 0.0, 1.0);
}
void main() {
    float aspect = uResolution.x / max(1.0, uResolution.y);
    // 将 3D 舞台居中锚定于 heroCenter，确保手机与 Pad 布局完全一致
    vec2 pScreen = (vUv - uHeroCenter) * 2.0;
    pScreen.x *= aspect;

    // All cameras fit the same clear circle inside the overlay and allow a full orbit.
    const float bound = 0.94;
    float elevation = 0.29;
    float targetY = 0.0;
    float lensScale = 0.232;
    float floorY = -0.68;
    float shadowWidth = 0.45;
#if ARTIFACT_ID == 0
    elevation = 1.04;
    targetY = 0.175;
    lensScale = 0.249;
    floorY = -0.354;
    float strike = smoothstep(0.0, 0.22, uTap) * (1.0 - smoothstep(0.22, 0.88, uTap));
    malletFrame = rot2(mix(-0.518 + sin(uTime * 1.8) * 0.014, -0.279, strike));
#elif ARTIFACT_ID == 1
    elevation = 0.88;
    floorY = -0.66;
    lensScale = 0.246;
#elif ARTIFACT_ID == 2
    wave = sin(uTime * 2.4) * 0.12 + sin(uTap * 12.566) * 0.36 * (1.0 - uTap);
    bellOffset = sin(uTime * 3.0) * 0.018 - sin(uTap * 15.7) * 0.066 * (1.0 - uTap);
    targetY = 0.035;
    lensScale = 0.258;
    floorY = -0.636;
#elif ARTIFACT_ID == 3
    swing = sin(uTap * 12.566) * 0.18 * (1.0 - uTap);
    shadowWidth = 0.0;
#elif ARTIFACT_ID == 4
    lensScale = 0.217;
    shadowWidth = 0.24;
#elif ARTIFACT_ID == 5
    lensScale = 0.251;
    shadowWidth = 0.0;
#elif ARTIFACT_ID == 6
    lensScale = 0.207;
    floorY = -0.645;
#elif ARTIFACT_ID == 8
    offeringLift = 0.058 * sin(uTap * 3.14159) + 0.027 * uCharge;
    targetY = 0.025;
    lensScale = 0.254;
    floorY = -0.675;
    shadowWidth = 0.385;
#else
    lensScale = 0.204;
    floorY = -0.556;
    targetY = -0.023;
#endif
    vec3 roW = vec3(0.0, elevation, 3.65);
    vec3 target = vec3(0.0, targetY, 0.0);
    float tanHalfFov = lensScale / min(aspect, 0.54);
    vec3 fw = normalize(target - roW);
    vec3 rt = normalize(cross(fw, vec3(0.0, 1.0, 0.0)));
    vec3 up = cross(rt, fw);
    vec3 rdW = normalize(fw + pScreen.x * tanHalfFov * rt + pScreen.y * tanHalfFov * up);
    float pixelScale = (2.0 * tanHalfFov) / max(1.0, uResolution.y);

    float shadowAlpha = 0.0;
    if (shadowWidth > 0.0) {
        vec2 ground = pScreen * tanHalfFov * 3.75 - vec2(0.0, floorY - targetY);
        ground /= vec2(max(0.01, shadowWidth), 0.093);
        shadowAlpha = exp(-dot(ground, ground) * 1.35) * mix(0.27, 0.48, uIsDark);
    }

    float breathY = 0.0;
#if ARTIFACT_ID >= 3 && ARTIFACT_ID <= 6
    breathY = sin(uTime * 1.8) * 0.014 + uCharge * 0.012;
#endif
    float scale = 1.0 + uCharge * 0.018;
    vec3 stretch = vec3(1.0 - uSquash * 0.55, 1.0 + uSquash, 1.0 - uSquash * 0.55);

    mat2 invPitch = rot2(-uPitch);
    mat2 invYaw = rot2(-uYaw);

    vec3 ro = (roW - vec3(0.0, breathY, 0.0)) / scale;
    vec3 rd = rdW;
    ro.yz = invPitch * ro.yz;
    rd.yz = invPitch * rd.yz;
    ro.xz = invYaw * ro.xz;
    rd.xz = invYaw * rd.xz;
    ro /= stretch;
    rd = normalize(rd / stretch);

    // 球体快速早退（未命中器物包围球时直接只输出柔和接触阴影或烟缕）
    vec3 sCol = mix(vec3(0.28, 0.24, 0.22), vec3(0.02, 0.02, 0.04), uIsDark);
    float smokeFrontAlpha = 0.0;
    vec3 smokeFrontCol = vec3(0.0);
    float smokeBackAlpha = 0.0;
    vec3 smokeBackCol = vec3(0.0);
#if ARTIFACT_ID == 1
    // 3D 檀香袅袅青烟（模型空间，旋转香炉时烟缕跟随三柱燃香；点击时香头与炉口涌出舒卷浓烟！）
    vec3 smokeBaseCol = mix(
        mix(vec3(0.54, 0.50, 0.48), dye(uSecondary.rgb, 0.48), 0.16),
        mix(vec3(0.90, 0.87, 0.82), dye(uSecondary.rgb, 0.84), 0.18),
        uIsDark
    );
    vec3 emberWarmCol = vec3(1.00, 0.74, 0.42);
    float smokeDepthMin = 1e5;
    float smokeAcc = 0.0;
    float smokeWarmAcc = 0.0;

    // 1) 三柱香持续袅袅升腾的立体细烟（高度自然延展至 h = 0.72，柔化消散无截断）
    for (int i = ZERO; i < 3; ++i) {
        float fi = float(i);
        vec3 tip = vec3((fi - 1.0) * 0.125, 0.605, 0.0);
        float tP = dot(tip - ro, rd);
        vec3 v = ro + rd * tP - tip;
        float h = v.y;
        if (h > -0.01 && h < 0.74) {
            float nh = clamp(h / 0.74, 0.0, 1.0);
            float width = 0.011 + h * (0.088 + 0.024 * uPulse);
            float ph = h * 15.0 - 2.1 * uTime + fi * 1.9;
            float curlX = h * (0.115 * sin(ph) + 0.048 * sin(ph * 1.73 + 1.1));
            float curlZ = h * (0.075 * cos(ph * 0.92 + 0.7));
            float d = length(v.xz - vec2(curlX, curlZ)) / width;
            float fade = smoothstep(-0.01, 0.035, h) * (1.0 - smoothstep(0.24, 0.74, h));
            float plume = (0.34 + 0.18 * uPulse) * exp(-d * d * 1.35) * fade;
            if (plume > 0.002) {
                smokeAcc += plume * (1.0 - smokeAcc * 0.68);
                smokeWarmAcc += plume * (1.0 - smoothstep(0.0, 0.12, h)) * (0.32 + 0.45 * uPulse);
                smokeDepthMin = min(smokeDepthMin, tP);
            }
        }
    }

    // 2) 点击触发的 4 槽位舒卷涌烟波（三柱香头浓烟翻涌 + 香炉口氤氲檀烟缠绕上升）
    for (int k = ZERO; k < 4; ++k) {
        vec4 rip = uRipples[k];
        if (rip.z < 0.0 || rip.z > 2.65) continue;
        float age = rip.z;
        float life = clamp(age / 2.65, 0.0, 1.0);
        float env = smoothstep(0.0, 0.09, life) * (1.0 - smoothstep(0.40, 1.0, life));
        float str = clamp(rip.w, 0.75, 1.55);
        float fk = float(k);

        // 2a. 三柱燃香头涌出的舒卷烟团（沿螺旋曲线加速上浮并缓缓蓬松散开）
        for (int i = ZERO; i < 3; ++i) {
            float fi = float(i);
            float lag = fi * 0.055;
            float aLoc = max(0.0, age - lag);
            float rise = aLoc * 0.34 + 0.025;
            float swayPh = aLoc * 3.1 + fi * 2.1 + fk * 1.7;
            vec3 puffCenter = vec3(
                (fi - 1.0) * 0.125 + sin(swayPh) * (0.045 + rise * 0.19),
                0.605 + rise,
                cos(swayPh * 0.85) * (0.030 + rise * 0.12)
            );
            float tP = dot(puffCenter - ro, rd);
            vec3 diff = (ro + rd * tP) - puffCenter;
            // 纵向拉长呈袅袅云团，边缘带柔和波纹扰动
            float rad = 0.045 + life * 0.155;
            vec3 warped = diff;
            warped.x += sin(diff.y * 18.0 - uTime * 2.6 + fi) * rad * 0.24;
            warped.y *= 0.68;
            float d = length(warped) / rad;
            float puff = 0.56 * env * str * exp(-d * d * 1.55);
            if (puff > 0.002) {
                smokeAcc += puff * (1.0 - smokeAcc * 0.62);
                smokeWarmAcc += puff * (1.0 - smoothstep(0.0, 0.22, rise)) * 0.42;
                smokeDepthMin = min(smokeDepthMin, tP);
            }
        }

        // 2b. 香炉口香灰面氤氲升起的缠绕檀烟（环绕三柱香缓缓升腾）
        float rimRise = age * 0.24;
        float rimPh = age * 2.4 + fk * 2.3;
        vec3 rimCenter = vec3(
            sin(rimPh) * (0.095 + rimRise * 0.12),
            0.12 + rimRise,
            cos(rimPh * 0.9) * 0.075
        );
        float tR = dot(rimCenter - ro, rd);
        vec3 rDiff = (ro + rd * tR) - rimCenter;
        float rimRad = 0.135 + life * 0.175;
        rDiff.x += cos(rDiff.y * 14.0 - uTime * 2.2 + fk) * rimRad * 0.22;
        rDiff.y *= 0.72;
        float rdNorm = length(rDiff) / rimRad;
        float rimPuff = 0.34 * env * str * exp(-rdNorm * rdNorm * 1.65);
        if (rimPuff > 0.002) {
            smokeAcc += rimPuff * (1.0 - smokeAcc * 0.65);
            smokeDepthMin = min(smokeDepthMin, tR);
        }
    }

    float smokeFinalA = clamp(smokeAcc, 0.0, mix(0.74, 0.84, uIsDark));
    vec3 smokeFinalCol = mix(smokeBaseCol, emberWarmCol, clamp(smokeWarmAcc * 0.55, 0.0, 0.45));
    // 默认放于背景层；若命中香炉且烟点在更前方，稍后提升到前景层实现真 3D 环绕
    smokeBackAlpha = smokeFinalA;
    smokeBackCol = smokeFinalCol;
#endif
    float b = dot(ro, rd);
    float c = dot(ro, ro) - bound * bound;
    float disc = b * b - c;
    if (disc < 0.0) {
        vec3 bgRgb = sCol * shadowAlpha;
        float bgA = shadowAlpha;
        bgRgb = smokeBackCol * smokeBackAlpha + bgRgb * (1.0 - smokeBackAlpha);
        bgA = smokeBackAlpha + bgA * (1.0 - smokeBackAlpha);
        if (bgA > 0.004) {
            fragColor = vec4(min(bgRgb, vec3(bgA)), clamp(bgA, 0.0, 1.0));
            return;
        }
        discard;
    }

    float sqrtDisc = sqrt(disc);
    float tNear = max(0.05, -b - sqrtDisc);
    float tFar = -b + sqrtDisc;
    float t = tNear;
    float nearest = 1e5;
    float tNearest = tNear;
    vec2 hitNearest = vec2(0.0);
    bool found = false;
    bool escaped = false;
    vec2 hit = vec2(0.0);

    for (int i = ZERO; i < 64; ++i) {
        hit = mapArtifact(ro + rd * t);
        float px = t * pixelScale;
        float cone = hit.x / max(px, 1e-5);
        if (cone < nearest) {
            nearest = cone;
            tNearest = t;
            hitNearest = hit;
        }
        if (hit.x < max(0.0014, px * 0.35)) {
            found = true;
            break;
        }
        t += max(hit.x * 0.90, px);
        if (t > tFar) {
            escaped = true;
            break;
        }
    }

    float coverage = 1.0;
    if (!found) {
        coverage = escaped ? (1.0 - smoothstep(0.30, 1.35, nearest)) : (1.0 - smoothstep(3.5, 7.5, nearest));
        if (coverage < 0.02) {
            vec3 bgRgb = sCol * shadowAlpha;
            float bgA = shadowAlpha;
            bgRgb = smokeBackCol * smokeBackAlpha + bgRgb * (1.0 - smokeBackAlpha);
            bgA = smokeBackAlpha + bgA * (1.0 - smokeBackAlpha);
            if (bgA > 0.004) {
                fragColor = vec4(min(bgRgb, vec3(bgA)), clamp(bgA, 0.0, 1.0));
                return;
            }
            discard;
        }
        t = tNearest;
        hit = hitNearest;
    }

#if ARTIFACT_ID == 1
    if (smokeBackAlpha > 0.002 && smokeDepthMin < t) {
        smokeFrontAlpha = smokeBackAlpha;
        smokeFrontCol = smokeBackCol;
        smokeBackAlpha = 0.0;
    }
#endif

    vec3 localPos = ro + rd * t;
    vec3 nLocal = calcNormal(localPos);

    // 还原法线到世界空间进行一致的演播室三点布光
    vec3 N = nLocal / stretch;
    N.xz = rot2(uYaw) * N.xz;
    N.yz = rot2(uPitch) * N.yz;
    N = normalize(N);

    vec3 keyLocal = normalize(vec3(-0.52, 0.78, 0.65));
    keyLocal.yz = invPitch * keyLocal.yz;
    keyLocal.xz = invYaw * keyLocal.xz;
    keyLocal = normalize(keyLocal / stretch);

    float ao = calcAO(localPos, nLocal);
    float vis = (hit.y != MAT_EMBER && dot(nLocal, keyLocal) > -0.35)
        ? calcSoftShadow(localPos + nLocal * 0.022, keyLocal)
        : 1.0;

    vec3 shaded = shadeArtifact(localPos, N, -rdW, hit.y, ao, vis);

    // Premultiplied Alpha 层次合成：地面阴影 → 背面烟缕 → 器物本体 → 前景烟缕
    vec3 underRgb = sCol * shadowAlpha;
    float underA = shadowAlpha;
    underRgb = smokeBackCol * smokeBackAlpha + underRgb * (1.0 - smokeBackAlpha);
    underA = smokeBackAlpha + underA * (1.0 - smokeBackAlpha);

    vec3 outRgb = shaded * coverage + underRgb * (1.0 - coverage);
    float outA = coverage + underA * (1.0 - coverage);

    outRgb = smokeFrontCol * smokeFrontAlpha + outRgb * (1.0 - smokeFrontAlpha);
    outA = smokeFrontAlpha + outA * (1.0 - smokeFrontAlpha);
    fragColor = vec4(min(outRgb, vec3(outA)), clamp(outA, 0.0, 1.0));
}
)";

}  // namespace onebox::android
