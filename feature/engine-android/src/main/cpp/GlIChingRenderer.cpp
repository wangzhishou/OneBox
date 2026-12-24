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

// ─── 1. 柔和地面接触阴影 ─────────────────────────────────────────────────────

constexpr const char* kShadowVert = R"(#version 300 es
precision highp float;
uniform mat4 uViewProj;
uniform vec4 uPlacement; // xyz = 阴影中心, w = 半径
out vec2 vLocal;
void main() {
    vLocal = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 2.0 - 1.0;
    vec3 world = uPlacement.xyz + vec3(vLocal.x, 0.0, vLocal.y) * uPlacement.w;
    gl_Position = uViewProj * vec4(world, 1.0);
}
)";

constexpr const char* kShadowFrag = R"(#version 300 es
precision highp float;
in vec2 vLocal;
uniform vec4 uTint;
out vec4 fragColor;
void main() {
    float d2 = dot(vLocal, vLocal);
    float soft = exp(-d2 * 4.0) * 0.45 + exp(-d2 * 12.0) * 0.45;
    float alpha = soft * (1.0 - smoothstep(0.55, 1.0, d2)) * uTint.a;
    fragColor = vec4(uTint.rgb * alpha, alpha);
}
)";

// ─── 2. 纯代码 3D SDF 温润釉瓷铜钱着色器（真实厚度 + 镂空方孔 + 浮雕卦纹）──────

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
uniform vec4 uTertiary;
uniform vec4 uSurfaceContainer;
uniform vec4 uOnSurface;

out vec4 fragColor;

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
    // 四向对称柔和波弧
    float sector = abs(fract((ang + 0.785398) / 1.570796) - 0.5) * 1.570796;
    float arcMask = 1.0 - smoothstep(0.36, 0.48, sector);
    float ring1 = 1.0 - smoothstep(0.018, 0.036, abs(r - 0.45));
    float ring2 = 1.0 - smoothstep(0.018, 0.036, abs(r - 0.59));
    return max(ring1, ring2) * arcMask;
}

// 铜钱局部空间 SDF：返回 (distance, materialId)
// materialId: 0=外郭/圆润边, 1=正面内凹钱面, 2=背面内凹钱面, 3=正面浮雕纹, 4=背面水波纹, 5=方孔内壁
vec2 mapCoin(vec3 p) {
    float scale = uParams.x;
    float squash = uParams.w;
    // 触地弹性形变
    vec3 q = p / max(scale, 0.1);
    q.xz /= (1.0 - squash * 0.45);
    q.y /= (1.0 + squash);

    float r = length(q.xz);
    float halfH = 0.118;
    float bevel = 0.044;

    // 1. 圆润倒角钱体（圆柱）
    vec2 cyl = abs(vec2(r, q.y)) - vec2(0.86 - bevel, halfH - bevel);
    float dBody = length(max(cyl, 0.0)) + min(max(cyl.x, cyl.y), 0.0) - bevel;

    // 2. 内凹钱面（保留宽润外郭与方孔内郭）
    float inFace = smoothstep(0.74, 0.67, r) * smoothstep(0.24, 0.30, max(abs(q.x), abs(q.z)));
    float recess = 0.026 * inFace;

    // 3. 正反面微浮雕
    int emblem = int(uParams.y + 0.5);
    float frontM = (q.y > 0.0) ? frontReliefMask(q.xz, emblem) * inFace : 0.0;
    float backM = (q.y < 0.0) ? backReliefMask(q.xz) * inFace : 0.0;
    float relief = (frontM * 0.022 + backM * 0.016);

    float dSculpted = dBody + recess - relief;

    // 4. 真实穿透方孔（带轻微圆角倒角）
    float dHole2D = sdBox2D(q.xz, vec2(0.205)) - 0.024;
    float dCoin = max(dSculpted, -dHole2D);

    // 判定材质区域
    float matId = 0.0;
    if (-dHole2D > dSculpted - 0.014) {
        matId = 5.0; // 方孔内壁
    } else if (frontM > 0.35 && q.y > 0.02) {
        matId = 3.0; // 正面浮雕
    } else if (backM > 0.35 && q.y < -0.02) {
        matId = 4.0; // 背面浮雕
    } else if (inFace > 0.45 && abs(q.y) > 0.03) {
        matId = (q.y > 0.0) ? 1.0 : 2.0; // 正/反面钱底
    }

    return vec2(dCoin * scale * 0.85, matId);
}

vec3 calcNormal(vec3 p) {
    vec2 e = vec2(0.0028, -0.0028);
    return normalize(
        e.xyy * mapCoin(p + e.xyy).x +
        e.yyx * mapCoin(p + e.yyx).x +
        e.yxy * mapCoin(p + e.yxy).x +
        e.xxx * mapCoin(p + e.xxx).x
    );
}

void main() {
    vec3 rayDir = normalize(
        uCamForward +
        uCamRight * (vNdc.x * uAspect * uTanHalfFov) +
        uCamUp * (vNdc.y * uTanHalfFov)
    );

    // 射线转到铜钱局部空间
    vec3 roLocal = uInvRot * (uCamPos - uOrigin);
    vec3 rdLocal = normalize(uInvRot * rayDir);

    // 球体包围盒快速剔除（半径 = 0.96 * scale）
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
    bool hit = false;
    for (int i = 0; i < 44; ++i) {
        vec3 p = roLocal + rdLocal * t;
        vec2 res = mapCoin(p);
        float d = res.x;
        matId = res.y;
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
    // 旋回世界空间做统一光影
    mat3 rotToWorld = transpose(uInvRot);
    vec3 hitWorld = uOrigin + rotToWorld * hitLocal;
    vec3 N = normalize(rotToWorld * nLocal);
    vec3 V = normalize(uCamPos - hitWorld);

    // 写入精确深度供三枚铜钱互相遮挡与粒子融合
    vec4 clip = uViewProj * vec4(hitWorld, 1.0);
    gl_FragDepth = clamp((clip.z / clip.w) * 0.5 + 0.5, 0.0, 1.0);

    // 100% 动态跟随 MaterialTheme.colorScheme 的温润釉瓷×缎面金属配色
    vec3 rimCol = mix(uPrimaryContainer.rgb, uPrimary.rgb, uIsDark > 0.5 ? 0.52 : 0.34);
    vec3 frontFaceCol = mix(uPrimaryContainer.rgb, mix(uPrimary.rgb, vec3(1.0), 0.38), uIsDark > 0.5 ? 0.34 : 0.22);
    vec3 backFaceCol = mix(uSecondaryContainer.rgb, uSecondary.rgb, uIsDark > 0.5 ? 0.42 : 0.30);
    vec3 frontGlyphCol = mix(uOnPrimaryContainer.rgb, uPrimary.rgb, uIsDark > 0.5 ? 0.32 : 0.22);
    vec3 backGlyphCol = mix(uOnSurface.rgb, uSecondary.rgb, 0.48);
    vec3 holeWallCol = mix(uSecondaryContainer.rgb, uOnSurface.rgb, uIsDark > 0.5 ? 0.28 : 0.42);

    vec3 albedo = rimCol;
    float shininess = 46.0;
    float specStrength = 0.42;
    if (matId > 4.5) {
        albedo = holeWallCol;
        shininess = 18.0;
        specStrength = 0.16;
    } else if (matId > 3.5) {
        albedo = backGlyphCol;
        shininess = 32.0;
        specStrength = 0.28;
    } else if (matId > 2.5) {
        albedo = frontGlyphCol;
        shininess = 56.0;
        specStrength = 0.46;
    } else if (matId > 1.5) {
        albedo = backFaceCol;
        shininess = 28.0;
        specStrength = 0.24;
    } else if (matId > 0.5) {
        albedo = frontFaceCol;
        shininess = 40.0;
        specStrength = 0.36;
    }

    // 三点柔和工作室光照（无刺眼黑边，温润通透）
    vec3 keyDir = normalize(vec3(-0.38, 0.88, 0.46));
    vec3 fillDir = normalize(vec3(0.66, 0.35, 0.62));
    vec3 rimDir = normalize(vec3(0.10, 0.45, -0.88));

    float keyDiff = max(dot(N, keyDir), 0.0);
    float fillDiff = max(dot(N, fillDir), 0.0);
    float rimDiff = max(dot(N, rimDir), 0.0);

    // 柔和半球环境光
    float hemi = N.y * 0.5 + 0.5;
    vec3 skyAmb = mix(vec3(0.96, 0.97, 1.0), uPrimaryContainer.rgb, 0.25);
    vec3 groundAmb = mix(uSurfaceContainer.rgb, uSecondaryContainer.rgb, 0.35) * (uIsDark > 0.5 ? 0.72 : 0.88);
    vec3 ambient = mix(groundAmb, skyAmb, hemi) * (uIsDark > 0.5 ? 0.58 : 0.68);

    // 温润釉面高光 + 主题边缘轮廓光
    vec3 halfKey = normalize(keyDir + V);
    vec3 halfFill = normalize(fillDir + V);
    float specKey = pow(max(dot(N, halfKey), 0.0), shininess) * specStrength;
    float specFill = pow(max(dot(N, halfFill), 0.0), 18.0) * 0.14;
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
    vec3 rimGlow = mix(uPrimary.rgb, uTertiary.rgb, 0.45) * fresnel * (uIsDark > 0.5 ? 0.55 : 0.34);

    // 局部自遮挡（方孔内壁与内凹处微暗增强立体感）
    float ao = (matId > 4.5) ? 0.76 : 1.0;

    vec3 lighting = ambient
        + vec3(1.0, 0.99, 0.97) * keyDiff * 0.62
        + mix(vec3(0.92, 0.95, 1.0), uPrimaryContainer.rgb, 0.30) * fillDiff * 0.24
        + mix(vec3(0.96), uTertiary.rgb, 0.35) * rimDiff * 0.14;

    vec3 color = albedo * lighting * ao
        + vec3(1.0, 0.99, 0.97) * (specKey + specFill)
        + rimGlow;

    // 落桌/互动瞬间的柔和微光脉冲
    color += mix(uPrimary.rgb, uTertiary.rgb, 0.5) * uParams.z * (0.14 + 0.22 * fresnel);

    // 柔和边缘抗锯齿
    float edgeSoft = smoothstep(0.0, 0.16, max(dot(N, V), 0.0));
    float alpha = mix(0.88, 1.0, edgeSoft);
    color = clamp(color, 0.0, 1.0);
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

// 四元数转世界->局部旋转矩阵（列主序 3x3，即 q.conjugate() 的旋转矩阵）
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

    shadowProgram_ = linkProgram(kShadowVert, kShadowFrag);
    coinProgram_ = linkProgram(kFullscreenVert, kCoinSdfFrag);
    particleProgram_ = linkProgram(kParticleVert, kParticleFrag);
    if (!shadowProgram_ || !coinProgram_ || !particleProgram_) {
        destroy();
        initialized_ = true;
        ready_ = false;
        return false;
    }

    shadowViewProjLoc_ = glGetUniformLocation(shadowProgram_, "uViewProj");
    shadowPlacementLoc_ = glGetUniformLocation(shadowProgram_, "uPlacement");
    shadowTintLoc_ = glGetUniformLocation(shadowProgram_, "uTint");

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
    coinTertiaryLoc_ = glGetUniformLocation(coinProgram_, "uTertiary");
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

    // 1. 地面柔和接触阴影（腾空越高越淡越宽）
    glDisable(GL_DEPTH_TEST);
    glUseProgram(shadowProgram_);
    glUniformMatrix4fv(shadowViewProjLoc_, 1, GL_FALSE, viewProj.m.data());
    glBindVertexArray(emptyVao_);
    for (std::uint32_t i = 0; i < IChing3DScene::kCoinCount; ++i) {
        const auto& c = scene.coins[i];
        const float heightAbove = std::max(0.0F, c.position.y - scene.floorY - 0.12F);
        const float airborne = std::clamp(heightAbove / 2.2F, 0.0F, 1.0F);
        glUniform4f(
            shadowPlacementLoc_,
            c.position.x + 0.06F * heightAbove,
            scene.floorY,
            c.position.z + 0.09F * heightAbove,
            c.scale * (1.05F + 0.38F * airborne)
        );
        glUniform4f(
            shadowTintLoc_,
            scene.onSurfaceColor[0] * 0.22F,
            scene.onSurfaceColor[1] * 0.22F,
            scene.onSurfaceColor[2] * 0.28F,
            (1.0F - 0.62F * airborne) * (scene.isDarkTheme > 0.5F ? 0.52F : 0.30F)
        );
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    }

    // 2. 三枚 3D SDF 立体古钱（带 glScissor 裁剪与深度写入）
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
    glUniform4fv(coinTertiaryLoc_, 1, scene.tertiaryColor.data());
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
    if (shadowProgram_ != 0) glDeleteProgram(shadowProgram_);
    if (coinProgram_ != 0) glDeleteProgram(coinProgram_);
    if (particleProgram_ != 0) glDeleteProgram(particleProgram_);
    if (blitProgram_ != 0) glDeleteProgram(blitProgram_);
    if (emptyVao_ != 0) glDeleteVertexArrays(1, &emptyVao_);
    if (particleVbo_ != 0) glDeleteBuffers(1, &particleVbo_);
    if (particleVao_ != 0) glDeleteVertexArrays(1, &particleVao_);
    shadowProgram_ = coinProgram_ = particleProgram_ = blitProgram_ = 0;
    emptyVao_ = particleVbo_ = particleVao_ = 0;
    particleCount_ = 0;
    uploadedParticlesRev_ = 0;
    initialized_ = false;
    ready_ = false;
}

}  // namespace onebox::android
