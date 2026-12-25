#pragma once

namespace onebox::android {

/**
 * 祈福墙 8 枚纯代码 3D SDF 博物馆器物雕塑片元着色器（按 ARTIFACT_ID 0..7 特化懒编译，零贴图字节）：
 *   0 = 沉香木鱼 + 织锦蒲团 + 挥敲木槌
 *   1 = 宋韵汝窑青瓷三足莲瓣香炉 + 三柱燃香
 *   2 = 德化白瓷招财猫 + 可摆动招财爪 + 暖金大判
 *   3 = 象牙白瓷镶金法蒂玛之手 + 深蓝琉璃守护眼
 *   4 = 翡翠琉璃四叶草 + 细金叶脉 + 中心晨露珍珠
 *   5 = 古金捕梦网 + 紫水晶月石核心 + 3D 摇曳羽饰
 *   6 = 羊脂白玉镶金许愿骨 + 悬浮四角金星徽
 *   7 = 精铸暖金马蹄铁 + 翡翠四叶徽饰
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
const float MAT_CELADON      = 3.0;
const float MAT_PORCELAIN    = 4.0;
const float MAT_JADE         = 5.0;
const float MAT_CRIMSON      = 6.0;
const float MAT_SAFFRON      = 7.0;
const float MAT_EMBER        = 8.0;
const float MAT_SAPPHIRE     = 9.0;
const float MAT_AMETHYST     = 10.0;
const float MAT_PEARL        = 11.0;
const float MAT_INK          = 12.0;
const float MAT_TERRACOTTA   = 13.0;
const float MAT_FEATHER      = 14.0;
const float MAT_ASH          = 15.0;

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

vec2 opSmoothU(vec2 a, vec2 b, float k) {
    float d = smin(a.x, b.x, k);
    return vec2(d, a.x < b.x ? a.y : b.y);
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

// ─── 8 枚 3D 祈福器物 SDF 定义 ────────────────────────────────────────────────

vec2 mapArtifact(vec3 p) {
#if ARTIFACT_ID == 0
    // ── 0: 沉香木鱼 + 织锦蒲团 + 动态挥敲木槌 ──
    // 蒲团（底层，稳固托住木鱼）
    vec3 cp = p - vec3(0.0, -0.48, 0.0);
    float seam = sin(atan(cp.z, cp.x) * 8.0) * 0.008 * smoothstep(0.15, 0.55, length(cp.xz));
    float cushion = sdEllipsoid(cp, vec3(0.68, 0.16, 0.64)) + seam;
    float cushionRim = sdTorus(cp - vec3(0.0, 0.02, 0.0), vec2(0.56, 0.055));
    cushion = smin(cushion, cushionRim, 0.08);
    vec2 res = vec2(cushion, MAT_SAFFRON);

    // 木鱼本体（受击微压回弹）
    vec3 fp = p - vec3(-0.04, 0.02, 0.0);
    float body = sdEllipsoid(fp, vec3(0.56, 0.45, 0.48));
    // 顶部轻微弧形脊线 + 底部坐平
    float crown = sdEllipsoid(fp - vec3(0.0, 0.12, 0.0), vec3(0.45, 0.34, 0.42));
    body = smin(body, crown, 0.12);
    float flatBottom = -(fp.y + 0.36);
    body = smax(body, flatBottom, 0.06);

    // 鱼口镂空槽与两端圆孔（真实 3D 雕刻内腔）
    vec3 slitP = fp - vec3(-0.06, -0.04, 0.0);
    slitP.xy = rot2(-0.18) * slitP.xy;
    float slit = sdRoundBox(slitP - vec3(-0.14, 0.0, 0.0), vec3(0.42, 0.032, 0.52), 0.015);
    float cavityHole = sdCylinderY((slitP - vec3(0.18, 0.0, 0.0)).xzy, 0.55, 0.085);
    float hollow = smin(slit, cavityHole, 0.03);
    float innerDark = max(body + 0.015, hollow);
    float woodShell = smax(body, -hollow, 0.022);

    // 浅雕环纹装饰
    float ridge = abs(sdEllipsoid(fp - vec3(0.0, 0.02, 0.0), vec3(0.565, 0.455, 0.485))) - 0.006;
    float bandMask = abs(fp.y - 0.14) - 0.014;
    woodShell -= 0.005 * (1.0 - smoothstep(0.0, 0.018, abs(bandMask)));

    res = opU(res, vec2(woodShell, MAT_SANDALWOOD));
    res = opU(res, vec2(max(body + 0.06, -hollow + 0.04), MAT_INK));

    // 动态 3D 木鱼槌（待机悬浮，敲击瞬间急速挥落击打木鱼顶）
    float strike = 0.0;
    if (uTap > 0.001) {
        if (uTap < 0.24) {
            strike = sin((uTap / 0.24) * 1.5708);
        } else {
            float rt = clamp((uTap - 0.24) / 0.76, 0.0, 1.0);
            strike = (1.0 - rt) * (1.0 - rt);
        }
    }
    vec3 pivot = vec3(0.76, 0.12, 0.18);
    vec3 hp = p - pivot;
    float swingAngle = -0.36 + strike * 0.52 + sin(uTime * 1.8) * 0.03;
    hp.xy = rot2(swingAngle) * hp.xy;
    float handle = sdRoundCone(hp, vec3(0.02, -0.02, 0.0), vec3(-0.56, 0.34, -0.10), 0.026, 0.034);
    float head = sdSphere(hp - vec3(-0.58, 0.35, -0.10), 0.115);
    res = opU(res, vec2(handle, MAT_SANDALWOOD));
    res = opU(res, vec2(head, MAT_PORCELAIN));
    return res;

#elif ARTIFACT_ID == 1
    // ── 1: 宋代汝窑青瓷三足莲瓣香炉 + 三柱燃香 ──
    vec3 bp = p - vec3(0.0, -0.22, 0.0);
    // 炉腹（饱满古雅微扁球体）+ 顶部微收炉口 + 雕金口沿
    float belly = sdEllipsoid(bp, vec3(0.50, 0.30, 0.50));
    float neck = sdCylinderY(bp - vec3(0.0, 0.20, 0.0), 0.09, 0.38);
    float body = smin(belly, neck, 0.09);
    // 莲瓣微浮雕（10 瓣对称）
    float petalAng = atan(bp.z, bp.x);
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
        vec3 legTop = dirXZ * 0.26 + vec3(0.0, -0.20, 0.0);
        vec3 legBot = dirXZ * 0.34 + vec3(0.0, -0.44, 0.0);
        legs = min(legs, sdRoundCone(bp, legTop, legBot, 0.075, 0.048));
    }
    vessel = smin(vessel, legs, 0.05);

    // 双对称云耳
    vec3 ep = vec3(abs(bp.x), bp.y, bp.z);
    float ear = sdTorusXY(ep - vec3(0.49, 0.08, 0.0), vec2(0.125, 0.036));
    ear = max(ear, -(ep.x - 0.36));
    vessel = smin(vessel, ear, 0.035);

    vec2 res = vec2(vessel, MAT_CELADON);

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
        float topY = (i == 1) ? 0.86 : 0.80;
        vec3 basePos = vec3(ox, 0.22, 0.0);
        vec3 tipPos = vec3(ox * 1.15, topY, 0.0);
        sticks = min(sticks, sdCapsule(bp, basePos, tipPos, 0.017));
        embers = min(embers, sdSphere(bp - tipPos, 0.025 + uPulse * 0.008));
    }
    res = opU(res, vec2(sticks, MAT_SANDALWOOD));
    res = opU(res, vec2(embers, MAT_EMBER));
    return res;

#elif ARTIFACT_ID == 2
    // ── 2: 德化白瓷招财猫雕塑 + 可摆动招财爪 + 暖金大判 ──
    vec3 cp = p - vec3(0.0, -0.05, 0.0);
    // 圆润坐姿身体 + 饱满猫头
    float torso = sdEllipsoid(cp - vec3(0.0, -0.24, 0.0), vec3(0.42, 0.38, 0.38));
    float head = sdEllipsoid(cp - vec3(0.0, 0.28, 0.02), vec3(0.41, 0.34, 0.36));
    float cat = smin(torso, head, 0.12);

    // 对称尖猫耳（内凹耳廓）
    vec3 earP = vec3(abs(cp.x), cp.y, cp.z);
    float outerEar = sdRoundCone(earP, vec3(0.24, 0.50, 0.0), vec3(0.32, 0.72, -0.02), 0.11, 0.032);
    float innerScoop = sdRoundCone(earP, vec3(0.24, 0.52, 0.08), vec3(0.30, 0.67, 0.06), 0.065, 0.018);
    cat = smin(cat, outerEar, 0.05);
    cat = smax(cat, -innerScoop, 0.018);

    // 底部坐平
    cat = smax(cat, -(cp.y + 0.58), 0.05);

    // 左侧小短手怀抱大判
    float leftArm = sdCapsule(cp, vec3(-0.34, -0.10, 0.14), vec3(-0.18, -0.22, 0.34), 0.095);
    cat = smin(cat, leftArm, 0.05);

    // 右侧可动态挥摆的招财爪！
    float waveDeg = sin(uTime * 2.4) * 0.14 +
        (uTap > 0.001 ? sin(uTap * 12.566) * 0.42 * (1.0 - uTap * 0.25) : 0.0);
    vec3 sh = cp - vec3(0.34, -0.04, 0.10);
    sh.yz = rot2(waveDeg) * sh.yz;
    float rightArm = sdCapsule(sh, vec3(0.0, 0.0, 0.0), vec3(0.08, 0.34, 0.14), 0.092);
    cat = smin(cat, rightArm, 0.05);

    // 三花色釉分色（左耳橘棕 + 右耳深咖）
    float catMat = MAT_PORCELAIN;
    if (cp.y > 0.42 && cp.x < -0.10) catMat = MAT_TERRACOTTA;
    else if (cp.y > 0.42 && cp.x > 0.10) catMat = MAT_INK;
    vec2 res = vec2(cat, catMat);

    // 朱红丝绒项圈
    float collar = sdTorus(cp - vec3(0.0, -0.01, 0.02), vec2(0.315, 0.048));
    res = opU(res, vec2(collar, MAT_CRIMSON));

    // 金铃铛（随点击轻晃）
    float bellSwing = sin(uTime * 3.0) * 0.04 + (uTap > 0.001 ? -sin(uTap * 15.7) * 0.12 * (1.0 - uTap) : 0.0);
    float bell = sdSphere(cp - vec3(bellSwing, -0.09, 0.35), 0.072);
    res = opU(res, vec2(bell, MAT_GOLD));

    // 怀抱暖金大判金币
    vec3 coinP = cp - vec3(-0.08, -0.28, 0.37);
    coinP.xz = rot2(-0.18) * coinP.xz;
    float coin = sdEllipsoid(coinP, vec3(0.18, 0.23, 0.045));
    res = opU(res, vec2(coin, MAT_GOLD));

    // 精致笑眼与鼻尖点缀（微凸黑瓷釉）
    vec3 eyeP = vec3(abs(cp.x) - 0.15, cp.y - 0.31, cp.z - 0.33);
    float eyes = sdEllipsoid(eyeP, vec3(0.048, 0.022, 0.025));
    float nose = sdSphere(cp - vec3(0.0, 0.25, 0.37), 0.024);
    res = opU(res, vec2(eyes, MAT_INK));
    res = opU(res, vec2(nose, MAT_CRIMSON));
    return res;

#elif ARTIFACT_ID == 3
    // ── 3: 象牙白瓷镶金法蒂玛之手 + 深蓝琉璃守护眼 ──
    vec3 hp = p - vec3(0.0, -0.02, 0.0);
    // 对称五指玉掌
    float palm = sdEllipsoid(hp - vec3(0.0, -0.08, 0.0), vec3(0.37, 0.33, 0.105));
    float midFinger = sdCapsule(hp, vec3(0.0, 0.12, 0.0), vec3(0.0, 0.62, 0.0), 0.082);
    vec3 sym = vec3(abs(hp.x), hp.y, hp.z);
    float sideFinger = sdCapsule(sym, vec3(0.165, 0.08, 0.0), vec3(0.185, 0.49, 0.0), 0.075);
    float thumb = sdCapsule(sym, vec3(0.28, -0.10, 0.0), vec3(0.49, 0.12, 0.0), 0.068);
    float hand = smin(palm, midFinger, 0.06);
    hand = smin(hand, sideFinger, 0.055);
    hand = smin(hand, thumb, 0.06);
    // 厚度柔化压扁保持温润瓷牌感
    hand = smax(hand, abs(hp.z) - 0.095, 0.03);
    vec2 res = vec2(hand, MAT_PORCELAIN);

    // 金色立体外框包边（沿正面与背面微凸金圈）
    float rimSlice = abs(hp.z) - 0.032;
    float goldRim = max(abs(hand) - 0.015, rimSlice);
    res = opU(res, vec2(goldRim, MAT_GOLD));

    // 掌心深蓝琉璃守护之眼（金框 + 琉璃虹膜 + 深海瞳孔）
    vec3 ep = hp - vec3(0.0, -0.05, 0.085);
    float eyeGoldFrame = sdTorusXY(vec3(ep.x * 0.78, ep.y * 1.15, ep.z), vec2(0.135, 0.022));
    float iris = sdEllipsoid(ep - vec3(0.0, 0.0, 0.015), vec3(0.115, 0.088, 0.038));
    float pupil = sdSphere(ep - vec3(0.0, 0.0, 0.044), 0.042);
    res = opU(res, vec2(eyeGoldFrame, MAT_GOLD));
    res = opU(res, vec2(iris, MAT_SAPPHIRE));
    res = opU(res, vec2(pupil, MAT_INK));

    // 底部三枚随风轻摆的金珠流苏坠
    float swing = sin(uTime * 2.2) * 0.05 + (uTap > 0.001 ? sin(uTap * 12.56) * 0.14 * (1.0 - uTap) : 0.0);
    for (int i = ZERO; i < 3; ++i) {
        float ox = (float(i) - 1.0) * 0.22;
        float len = (i == 1) ? 0.25 : 0.19;
        vec3 tp = hp - vec3(ox, -0.38, 0.0);
        tp.xy = rot2(swing * (1.0 + float(i) * 0.18)) * tp.xy;
        float cord = sdCapsule(tp, vec3(0.0, 0.0, 0.0), vec3(0.0, -len, 0.0), 0.012);
        float bead = sdSphere(tp - vec3(0.0, -len - 0.035, 0.0), (i == 1) ? 0.058 : 0.042);
        res = opU(res, vec2(cord, MAT_GOLD));
        res = opU(res, vec2(bead, (i == 1) ? MAT_SAPPHIRE : MAT_GOLD));
    }
    return res;

#elif ARTIFACT_ID == 4
    // ── 4: 翡翠琉璃四叶草 + 细金叶脉 + 中心晨露珍珠 ──
    vec3 cp = p - vec3(0.0, 0.06, 0.0);
    float bloom = (uTap > 0.001) ? sin(uTap * 3.14159) * 0.18 : 0.0;
    float leaves = 1e5;
    float veins = 1e5;
    for (int i = ZERO; i < 4; ++i) {
        float ang = float(i) * 1.5707963 + 0.785398 + sin(uTime * 1.4) * 0.03;
        vec3 lp = cp;
        lp.xy = rot2(ang) * lp.xy;
        // 每片叶在 Z 方向轻微上翘成 3D 花杯弧度
        lp.yz = rot2(-0.18 - bloom * 0.5) * lp.yz;
        // 双瓣心形翡翠叶
        vec3 lobe1 = lp - vec3(-0.115, 0.34, 0.0);
        vec3 lobe2 = lp - vec3(0.115, 0.34, 0.0);
        float d1 = sdEllipsoid(lobe1, vec3(0.19, 0.22, 0.075));
        float d2 = sdEllipsoid(lobe2, vec3(0.19, 0.22, 0.075));
        float baseCone = sdRoundCone(lp, vec3(0.0, 0.04, 0.0), vec3(0.0, 0.28, 0.0), 0.055, 0.16);
        float leaf = smin(smin(d1, d2, 0.09), baseCone, 0.08);
        // 压薄边缘增强翡翠透光质感
        leaf = smax(leaf, abs(lp.z) - 0.068, 0.028);
        leaves = min(leaves, leaf);

        // 细金叶脉
        float vein = sdCapsule(lp, vec3(0.0, 0.06, 0.055), vec3(0.0, 0.34, 0.055), 0.013);
        veins = min(veins, vein);
    }

    // 优雅弧形叶柄
    float stem = sdRoundCone(cp, vec3(0.0, -0.02, -0.04), vec3(-0.10, -0.64, -0.09), 0.036, 0.024);
    leaves = smin(leaves, stem, 0.04);

    vec2 res = vec2(leaves, MAT_JADE);
    res = opU(res, vec2(veins, MAT_GOLD));

    // 中心古金托圈 + 晶莹晨露玉珠
    float bezel = sdTorusXY(cp - vec3(0.0, 0.0, 0.04), vec2(0.105, 0.024));
    float pearl = sdSphere(cp - vec3(0.0, 0.0, 0.07), 0.092 + bloom * 0.02);
    res = opU(res, vec2(bezel, MAT_GOLD));
    res = opU(res, vec2(pearl, MAT_PEARL));
    return res;

#elif ARTIFACT_ID == 5
    // ── 5: 古金捕梦网 + 紫水晶月石核心 + 3D 摇曳羽饰 ──
    vec3 dp = p - vec3(0.0, 0.20, 0.0);
    // 主古金圆环
    float hoop = sdTorusXY(dp, vec2(0.46, 0.038));
    // 8 根精致细金曼陀罗星网辐条 + 内环
    float web = sdTorusXY(dp, vec2(0.24, 0.011));
    for (int i = ZERO; i < 4; ++i) {
        vec3 wp = dp;
        wp.xy = rot2(float(i) * 0.785398) * wp.xy;
        web = min(web, sdCapsule(wp, vec3(-0.44, 0.0, 0.0), vec3(0.44, 0.0, 0.0), 0.009));
    }
    vec2 res = vec2(min(hoop, web), MAT_GOLD);

    // 中心悬浮切面紫水晶月石核心
    vec3 mp = dp;
    mp.xz = rot2(uTime * 0.8 + uTap * 3.14159) * mp.xz;
    float crystal = sdOctahedron(mp * vec3(1.1, 0.85, 1.1), 0.135);
    res = opU(res, vec2(crystal, MAT_AMETHYST));

    // 3 根 3D 雕塑羽毛垂饰（独立相位摇曳）
    float tapSwing = (uTap > 0.001) ? sin(uTap * 12.566) * 0.24 * (1.0 - uTap * 0.25) : 0.0;
    for (int i = ZERO; i < 3; ++i) {
        float fx = (float(i) - 1.0) * 0.30;
        float fy = (i == 1) ? -0.46 : -0.35;
        float flen = (i == 1) ? 0.42 : 0.32;
        vec3 fp = dp - vec3(fx, fy, 0.0);
        float sway = sin(uTime * 2.0 + float(i) * 1.2) * 0.08 + tapSwing * (1.0 + float(i) * 0.15);
        fp.xy = rot2(sway) * fp.xy;
        float cord = sdCapsule(fp, vec3(0.0, 0.0, 0.0), vec3(0.0, -0.14, 0.0), 0.009);
        float bead = sdSphere(fp - vec3(0.0, -0.11, 0.0), 0.032);
        vec3 featherCenter = fp - vec3(0.0, -0.14 - flen * 0.52, 0.0);
        float feather = sdEllipsoid(featherCenter, vec3(0.072, flen * 0.52, 0.022));
        res = opU(res, vec2(cord, MAT_GOLD));
        res = opU(res, vec2(bead, MAT_AMETHYST));
        res = opU(res, vec2(feather, MAT_FEATHER));
    }
    return res;

#elif ARTIFACT_ID == 6
    // ── 6: 羊脂白玉镶金许愿骨 + 悬浮四角金星徽 ──
    vec3 wp = p - vec3(0.0, -0.02, 0.0);
    float flex = (uTap > 0.001) ? sin(uTap * 9.4247) * (1.0 - uTap) * 0.065 : 0.0;
    vec3 sym = vec3(abs(wp.x), wp.y, wp.z);

    // 顶部玉冠节点 + 对称双弯玉臂 + 底部圆润玉节
    float crown = sdEllipsoid(wp - vec3(0.0, 0.48, 0.0), vec3(0.11, 0.15, 0.10));
    float upperArm = sdRoundCone(sym, vec3(0.02, 0.40, 0.0), vec3(0.24 + flex, 0.06, 0.0), 0.078, 0.064);
    float lowerArm = sdRoundCone(sym, vec3(0.24 + flex, 0.06, 0.0), vec3(0.34 + flex * 1.4, -0.44, 0.0), 0.064, 0.058);
    float knob = sdSphere(sym - vec3(0.35 + flex * 1.4, -0.48, 0.0), 0.095);
    float bone = smin(crown, upperArm, 0.07);
    bone = smin(bone, lowerArm, 0.09);
    bone = smin(bone, knob, 0.045);
    vec2 res = vec2(bone, MAT_PORCELAIN);

    // 古金腰箍环（两端与顶冠处）
    float collarTop = sdTorus(wp - vec3(0.0, 0.35, 0.0), vec2(0.092, 0.022));
    float collarTip = sdTorus(sym - vec3(0.32 + flex * 1.2, -0.35, 0.0), vec2(0.068, 0.018));
    res = opU(res, vec2(min(collarTop, collarTip), MAT_GOLD));

    // 叉口中央悬浮旋转的 3D 四角金星徽
    vec3 sp = wp - vec3(0.0, 0.04 + sin(uTime * 2.1) * 0.02, 0.0);
    sp.xz = rot2(uTime * 1.1 + uTap * 3.14159) * sp.xz;
    float starV = sdOctahedron(sp * vec3(1.8, 0.72, 1.8), 0.13);
    float starH = sdOctahedron(sp * vec3(0.72, 1.8, 1.8), 0.13);
    float star = smin(starV, starH, 0.02);
    res = opU(res, vec2(star, MAT_GOLD));
    return res;

#else
    // ── 7: 精铸暖金马蹄铁 + 翡翠四叶徽饰 ──
    vec3 hp = p - vec3(0.0, 0.02, 0.0);
    // 开口向上的厚实 U 型 3D 金弧（起点留出顶部开口）
    vec3 arcP = vec3(hp.x, -hp.y, hp.z);
    // sc = (sin(halfAngle), cos(halfAngle))，取 138° 形成经典开口向上马蹄铁
    float uArc = sdCappedTorusXY(arcP, vec2(0.6691, -0.7431), 0.46, 0.098);
    // 略压扁正面呈优雅锻造倒角
    uArc = smax(uArc, abs(hp.z) - 0.082, 0.025);

    // 顶部两端加厚蹄掌
    vec3 sym = vec3(abs(hp.x), hp.y, hp.z);
    vec3 tipP = sym - vec3(0.32, 0.35, 0.0);
    tipP.xy = rot2(-0.55) * tipP.xy;
    float heel = sdRoundBox(tipP, vec3(0.115, 0.055, 0.072), 0.026);
    float shoe = smin(uArc, heel, 0.025);

    // 两侧对称铆钉凹孔（6 枚真实 3D 雕刻钉孔）
    float holes = 1e5;
    for (int i = ZERO; i < 3; ++i) {
        float deg = -0.32 + float(i) * 0.32;
        vec3 hPos = vec3(cos(deg) * 0.46, sin(deg) * 0.46, 0.0);
        holes = min(holes, sdCylinderY((sym - hPos).xzy, 0.15, 0.026));
    }
    shoe = smax(shoe, -holes, 0.010);
    vec2 res = vec2(shoe, MAT_GOLD);

    // 底部翡翠幸运四叶徽饰
    vec3 clp = hp - vec3(0.0, -0.46, 0.075);
    float miniClover = 1e5;
    for (int i = ZERO; i < 4; ++i) {
        vec3 q = clp;
        q.xy = rot2(float(i) * 1.5707963 + 0.785398) * q.xy;
        miniClover = smin(miniClover, sdEllipsoid(q - vec3(0.0, 0.068, 0.0), vec3(0.048, 0.062, 0.028)), 0.018);
    }
    res = opU(res, vec2(miniClover, MAT_JADE));
    return res;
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

vec3 shadeArtifact(vec3 p, vec3 N, vec3 V, float matId, float ao, float shadow) {
    vec3 keyDir = normalize(vec3(-0.52, 0.78, 0.65));
    vec3 fillDir = normalize(vec3(0.68, 0.25, 0.45));
    vec3 rimDir = normalize(vec3(0.10, 0.55, -0.82));

    float ndl = max(dot(N, keyDir), 0.0);
    float fill = max(dot(N, fillDir), 0.0);
    float ndv = max(dot(N, V), 0.0);
    float fresnel = pow(1.0 - ndv, 3.2);

    vec3 H = normalize(keyDir + V);
    float specRaw = max(dot(N, H), 0.0);
    vec3 H2 = normalize(fillDir + V);
    float specFill = max(dot(N, H2), 0.0);

    vec3 albedo = vec3(0.85);
    float metallic = 0.0;
    float rough = 0.35;
    float sss = 0.0;
    vec3 emissive = vec3(0.0);

    if (matId == MAT_SANDALWOOD) {
        // 温润老山檀/花梨木 3D 流动木纹
        float grain = 0.5 + 0.5 * sin(p.y * 28.0 + sin(p.x * 9.0 + p.z * 7.0) * 1.4);
        albedo = mix(vec3(0.30, 0.14, 0.06), vec3(0.54, 0.29, 0.12), grain * 0.72);
        rough = 0.30;
        sss = 0.14;
    } else if (matId == MAT_GOLD) {
        albedo = vec3(0.95, 0.75, 0.30);
        metallic = 0.88;
        rough = 0.18;
    } else if (matId == MAT_CELADON) {
        // 宋代汝窑天青玉釉
        albedo = mix(vec3(0.46, 0.66, 0.61), vec3(0.36, 0.54, 0.52), clamp(-p.y * 0.8 + 0.4, 0.0, 1.0));
        rough = 0.14;
        sss = 0.22;
    } else if (matId == MAT_PORCELAIN) {
        albedo = vec3(0.97, 0.94, 0.88);
        rough = 0.18;
        sss = 0.22;
    } else if (matId == MAT_JADE) {
        albedo = vec3(0.28, 0.70, 0.45);
        rough = 0.15;
        sss = 0.55;
    } else if (matId == MAT_CRIMSON) {
        albedo = vec3(0.80, 0.16, 0.15);
        rough = 0.28;
        sss = 0.16;
    } else if (matId == MAT_SAFFRON) {
        float weave = 0.92 + 0.08 * sin(p.x * 46.0) * sin(p.z * 46.0);
        albedo = vec3(0.86, 0.58, 0.14) * weave;
        rough = 0.58;
    } else if (matId == MAT_EMBER) {
        albedo = vec3(0.86, 0.14, 0.05);
        emissive = vec3(1.10, 0.32, 0.06) * (1.1 + uPulse * 1.4 + sin(uTime * 5.0) * 0.18);
        rough = 0.48;
    } else if (matId == MAT_SAPPHIRE) {
        albedo = vec3(0.14, 0.48, 0.82);
        rough = 0.08;
        sss = 0.45;
        emissive = vec3(0.16, 0.52, 0.92) * (0.25 + uPulse * 0.55);
    } else if (matId == MAT_AMETHYST) {
        albedo = vec3(0.68, 0.48, 0.92);
        rough = 0.10;
        sss = 0.55;
        emissive = vec3(0.70, 0.52, 0.98) * (0.28 + uPulse * 0.60);
    } else if (matId == MAT_PEARL) {
        albedo = mix(vec3(0.98, 0.96, 0.93), vec3(0.86, 0.96, 0.92), fresnel * 0.55);
        rough = 0.09;
        sss = 0.30;
    } else if (matId == MAT_INK) {
        albedo = vec3(0.17, 0.11, 0.08);
        rough = 0.26;
    } else if (matId == MAT_TERRACOTTA) {
        albedo = vec3(0.88, 0.52, 0.22);
        rough = 0.22;
        sss = 0.15;
    } else if (matId == MAT_FEATHER) {
        albedo = mix(vec3(0.80, 0.68, 0.94), vec3(0.96, 0.72, 0.80), clamp(-p.y * 1.4, 0.0, 1.0));
        rough = 0.32;
        sss = 0.28;
    } else if (matId == MAT_ASH) {
        albedo = vec3(0.92, 0.87, 0.79);
        rough = 0.78;
    }

    vec3 keyCol = mix(vec3(1.00, 0.97, 0.92), vec3(1.00, 0.92, 0.78), uIsDark);
    vec3 fillCol = mix(vec3(0.82, 0.88, 0.98), vec3(0.55, 0.64, 0.86), uIsDark);
    vec3 rimCol = mix(vec3(1.00, 0.90, 0.70), uAccent.rgb * 1.35 + vec3(0.18), uIsDark);

    // 漫反射 + 饱和阴影（避免发灰发脏）
    vec3 shadowTint = albedo * mix(vec3(0.56, 0.52, 0.62), vec3(0.32, 0.28, 0.38), uIsDark);
    vec3 diffuse = mix(shadowTint, albedo * keyCol * 1.12, ndl * shadow)
        + albedo * fillCol * fill * 0.28;

    // 玉瓷/琉璃次表面透光
    float wrap = max(0.0, (dot(N, keyDir) + 0.5) / 1.5);
    diffuse += albedo * keyCol * wrap * (1.0 - ndl * 0.5) * sss * 0.52;

    // 金属/釉面双高光
    float shininess = mix(96.0, 14.0, rough);
    float specPower = pow(max(specRaw, 1e-4), shininess) * mix(0.95, 0.14, rough) * shadow;
    float specBroad = pow(max(specRaw, 1e-4), 12.0) * mix(0.32, 0.05, rough);
    float specSecondary = pow(max(specFill, 1e-4), shininess * 0.5) * 0.20;
    vec3 specCol = mix(vec3(1.0), albedo * 1.15, metallic);

    // 金属反射环境渐变
    vec3 R = reflect(-V, N);
    float envGrad = clamp(R.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 envCol = mix(vec3(0.45, 0.38, 0.34), vec3(1.00, 0.96, 0.88), envGrad);
    vec3 baseLit = mix(diffuse, albedo * envCol * (0.65 + 0.55 * ndl * shadow), metallic * 0.72);

    vec3 col = baseLit * ao
        + specCol * keyCol * (specPower + specBroad)
        + specCol * fillCol * specSecondary
        + rimCol * fresnel * (0.34 + 0.30 * uIsDark + uPulse * 0.28 + uCharge * 0.35) * ao
        + emissive
        + uAccent.rgb * (uPulse * 0.14 + uCharge * 0.16);

    // 柔和 Filmic 色调映射，保留高光细节
    col = col / (col + vec3(0.22)) * 1.18;
    return clamp(col, 0.0, 1.0);
}

void main() {
    float aspect = uResolution.x / max(1.0, uResolution.y);
    // 将 3D 舞台居中锚定于 heroCenter，确保手机与 Pad 布局完全一致
    vec2 pScreen = (vUv - uHeroCenter) * 2.0;
    pScreen.x *= aspect;

    // 透视相机（略微高位俯拍，展现博物馆展台器物感）
    float camDist = 2.85;
    vec3 roW = vec3(0.0, 0.16, camDist);
    vec3 target = vec3(0.0, -0.02, 0.0);
    vec3 fw = normalize(target - roW);
    vec3 rt = normalize(cross(fw, vec3(0.0, 1.0, 0.0)));
    vec3 up = cross(rt, fw);
    float tanHalfFov = 0.44;
    vec3 rdW = normalize(fw + pScreen.x * tanHalfFov * rt + pScreen.y * tanHalfFov * up);
    float pixelScale = (2.0 * tanHalfFov) / max(1.0, uResolution.y);

    // 1. 地面柔和接触阴影（虚拟展台 y = -0.68）
    float floorY = -0.68;
    float shadowAlpha = 0.0;
    if (rdW.y < -0.01) {
        float tFloor = (floorY - roW.y) / rdW.y;
        if (tFloor > 0.0 && tFloor < 9.0) {
            vec3 fp = roW + rdW * tFloor;
            float r2 = dot(fp.xz * vec2(1.15, 1.35), fp.xz * vec2(1.15, 1.35));
            shadowAlpha = exp(-r2 * 4.5) * mix(0.18, 0.34, uIsDark);
        }
    }

    // 2. 世界 → 器物局部空间（含悬浮呼吸、弹性压扁与 360° 拖转）
    float breathY = sin(uTime * 2.0) * 0.022 + uCharge * 0.035;
    float scale = 1.0 + uCharge * 0.045;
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

    // 球体快速早退（未命中器物包围球时直接只输出柔和接触阴影或 discard）
    float b = dot(ro, rd);
    float c = dot(ro, ro) - 1.18 * 1.18;
    float disc = b * b - c;
    if (disc < 0.0) {
        if (shadowAlpha > 0.005) {
            vec3 sCol = mix(vec3(0.28, 0.24, 0.22), vec3(0.02, 0.02, 0.04), uIsDark);
            fragColor = vec4(sCol * shadowAlpha, shadowAlpha);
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
            if (shadowAlpha > 0.005) {
                vec3 sCol = mix(vec3(0.28, 0.24, 0.22), vec3(0.02, 0.02, 0.04), uIsDark);
                fragColor = vec4(sCol * shadowAlpha, shadowAlpha);
                return;
            }
            discard;
        }
        t = tNearest;
        hit = hitNearest;
    }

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

    // 与地面接触阴影做 Premultiplied Alpha 融合
    vec3 sCol = mix(vec3(0.28, 0.24, 0.22), vec3(0.02, 0.02, 0.04), uIsDark);
    vec3 outRgb = shaded * coverage + sCol * shadowAlpha * (1.0 - coverage);
    float outA = coverage + shadowAlpha * (1.0 - coverage);
    fragColor = vec4(min(outRgb, vec3(outA)), clamp(outA, 0.0, 1.0));
}
)";

}  // namespace onebox::android
