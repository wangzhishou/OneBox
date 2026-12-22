#include "ZodiacMeshBuilder.hpp"

#include <algorithm>
#include <cmath>

namespace onebox::chinese_zodiac {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr float kTau = 6.28318530717958647692F;

Vec3 rotateEuler(const Vec3& v, const Vec3& euler) {
    const float cz = std::cos(euler.z);
    const float sz = std::sin(euler.z);
    Vec3 r{v.x * cz - v.y * sz, v.x * sz + v.y * cz, v.z};

    const float cx = std::cos(euler.x);
    const float sx = std::sin(euler.x);
    r = {r.x, r.y * cx - r.z * sx, r.y * sx + r.z * cx};

    const float cy = std::cos(euler.y);
    const float sy = std::sin(euler.y);
    return {r.x * cy + r.z * sy, r.y, -r.x * sy + r.z * cy};
}

Vec3 safeNorm(const Vec3& v) {
    const float len = std::sqrt(v.x * v.x + v.y * v.y + v.z * v.z);
    if (len < 1e-6F) return {0.0F, 1.0F, 0.0F};
    return {v.x / len, v.y / len, v.z / len};
}

}  // namespace

Rgb mixRgb(const Rgb& a, const Rgb& b, float t) {
    const float c = std::clamp(t, 0.0F, 1.0F);
    return {
        a[0] + (b[0] - a[0]) * c,
        a[1] + (b[1] - a[1]) * c,
        a[2] + (b[2] - a[2]) * c,
    };
}

Rgb scaleRgb(const Rgb& c, float s) {
    return {
        std::clamp(c[0] * s, 0.0F, 1.5F),
        std::clamp(c[1] * s, 0.0F, 1.5F),
        std::clamp(c[2] * s, 0.0F, 1.5F),
    };
}

ZodiacMeshBuilder::ZodiacMeshBuilder(
    std::vector<ZodiacVertex3D>& vertices,
    std::vector<std::uint32_t>& indices
) : vertices_(vertices), indices_(indices) {}

Vec3 ZodiacMeshBuilder::transformPoint(const Vec3& p, const Transform3D& local) const {
    Vec3 q{p.x * local.scale.x, p.y * local.scale.y, p.z * local.scale.z};
    q = rotateEuler(q, local.rotEuler);
    return {q.x + local.pos.x, q.y + local.pos.y, q.z + local.pos.z};
}

Vec3 ZodiacMeshBuilder::transformNormal(const Vec3& n, const Transform3D& local) const {
    Vec3 q{
        n.x / std::max(0.001F, std::abs(local.scale.x)),
        n.y / std::max(0.001F, std::abs(local.scale.y)),
        n.z / std::max(0.001F, std::abs(local.scale.z)),
    };
    return safeNorm(rotateEuler(q, local.rotEuler));
}

void ZodiacMeshBuilder::pushVertex(const Vec3& pos, const Vec3& normal, const Material& mat) {
    vertices_.push_back(ZodiacVertex3D{
        pos.x, pos.y, pos.z,
        normal.x, normal.y, normal.z,
        mat.color[0], mat.color[1], mat.color[2],
        mat.roughness,
        mat.emissive,
        mat.rimStrength,
    });
}

void ZodiacMeshBuilder::addEllipsoid(const Transform3D& tr, const Material& mat, int stacks, int slices) {
    const std::uint32_t base = static_cast<std::uint32_t>(vertices_.size());
    for (int i = 0; i <= stacks; ++i) {
        const float phi = kPi * static_cast<float>(i) / static_cast<float>(stacks);
        const float sinP = std::sin(phi);
        const float cosP = std::cos(phi);
        for (int j = 0; j <= slices; ++j) {
            const float theta = kTau * static_cast<float>(j) / static_cast<float>(slices);
            const Vec3 unit{sinP * std::cos(theta), cosP, sinP * std::sin(theta)};
            pushVertex(transformPoint(unit, tr), transformNormal(unit, tr), mat);
        }
    }
    const int stride = slices + 1;
    for (int i = 0; i < stacks; ++i) {
        for (int j = 0; j < slices; ++j) {
            const std::uint32_t a = base + static_cast<std::uint32_t>(i * stride + j);
            const std::uint32_t b = a + static_cast<std::uint32_t>(stride);
            const std::uint32_t c = b + 1;
            const std::uint32_t d = a + 1;
            indices_.push_back(a);
            indices_.push_back(d);
            indices_.push_back(b);
            indices_.push_back(d);
            indices_.push_back(c);
            indices_.push_back(b);
        }
    }
}

void ZodiacMeshBuilder::addTorus(
    const Transform3D& tr,
    float majorRadius,
    float minorRadius,
    const Material& mat,
    int majorSegs,
    int minorSegs
) {
    const std::uint32_t base = static_cast<std::uint32_t>(vertices_.size());
    for (int i = 0; i <= majorSegs; ++i) {
        const float u = kTau * static_cast<float>(i) / static_cast<float>(majorSegs);
        const float cu = std::cos(u);
        const float su = std::sin(u);
        for (int j = 0; j <= minorSegs; ++j) {
            const float v = kTau * static_cast<float>(j) / static_cast<float>(minorSegs);
            const float cv = std::cos(v);
            const float sv = std::sin(v);
            const float r = majorRadius + minorRadius * cv;
            const Vec3 p{r * cu, minorRadius * sv, r * su};
            const Vec3 n{cv * cu, sv, cv * su};
            pushVertex(transformPoint(p, tr), transformNormal(n, tr), mat);
        }
    }
    const int stride = minorSegs + 1;
    for (int i = 0; i < majorSegs; ++i) {
        for (int j = 0; j < minorSegs; ++j) {
            const std::uint32_t a = base + static_cast<std::uint32_t>(i * stride + j);
            const std::uint32_t b = a + static_cast<std::uint32_t>(stride);
            const std::uint32_t c = b + 1;
            const std::uint32_t d = a + 1;
            indices_.push_back(a);
            indices_.push_back(d);
            indices_.push_back(b);
            indices_.push_back(d);
            indices_.push_back(c);
            indices_.push_back(b);
        }
    }
}

void ZodiacMeshBuilder::addBeveledDisk(
    const Transform3D& tr,
    float radius,
    float height,
    float bevel,
    const Material& mat,
    int slices
) {
    const float halfH = height * 0.5F;
    const float b = std::min(bevel, std::min(radius * 0.45F, halfH * 0.85F));
    struct Profile {
        float r;
        float y;
        float nr;
        float ny;
    };
    const std::array<Profile, 6> profile{{
        {0.0F, halfH, 0.0F, 1.0F},
        {radius - b, halfH, 0.0F, 1.0F},
        {radius, halfH - b, 0.707F, 0.707F},
        {radius, -halfH + b, 0.707F, -0.707F},
        {radius - b, -halfH, 0.0F, -1.0F},
        {0.0F, -halfH, 0.0F, -1.0F},
    }};

    const std::uint32_t base = static_cast<std::uint32_t>(vertices_.size());
    for (const auto& prof : profile) {
        for (int s = 0; s <= slices; ++s) {
            const float theta = kTau * static_cast<float>(s) / static_cast<float>(slices);
            const float ct = std::cos(theta);
            const float st = std::sin(theta);
            const Vec3 p{prof.r * ct, prof.y, prof.r * st};
            const Vec3 n{prof.nr * ct, prof.ny, prof.nr * st};
            pushVertex(transformPoint(p, tr), transformNormal(n, tr), mat);
        }
    }
    const int stride = slices + 1;
    for (int p = 0; p < 5; ++p) {
        for (int s = 0; s < slices; ++s) {
            const std::uint32_t a = base + static_cast<std::uint32_t>(p * stride + s);
            const std::uint32_t bIdx = a + static_cast<std::uint32_t>(stride);
            const std::uint32_t c = bIdx + 1;
            const std::uint32_t d = a + 1;
            indices_.push_back(a);
            indices_.push_back(d);
            indices_.push_back(bIdx);
            indices_.push_back(d);
            indices_.push_back(c);
            indices_.push_back(bIdx);
        }
    }
}

void ZodiacMeshBuilder::addBox(const Transform3D& tr, const Material& mat) {
    struct Face {
        Vec3 n;
        std::array<Vec3, 4> corners;
    };
    const std::array<Face, 6> faces{{
        {{0, 0, 1}, {{{-0.5F, -0.5F, 0.5F}, {0.5F, -0.5F, 0.5F}, {0.5F, 0.5F, 0.5F}, {-0.5F, 0.5F, 0.5F}}}},
        {{0, 0, -1}, {{{0.5F, -0.5F, -0.5F}, {-0.5F, -0.5F, -0.5F}, {-0.5F, 0.5F, -0.5F}, {0.5F, 0.5F, -0.5F}}}},
        {{1, 0, 0}, {{{0.5F, -0.5F, 0.5F}, {0.5F, -0.5F, -0.5F}, {0.5F, 0.5F, -0.5F}, {0.5F, 0.5F, 0.5F}}}},
        {{-1, 0, 0}, {{{-0.5F, -0.5F, -0.5F}, {-0.5F, -0.5F, 0.5F}, {-0.5F, 0.5F, 0.5F}, {-0.5F, 0.5F, -0.5F}}}},
        {{0, 1, 0}, {{{-0.5F, 0.5F, 0.5F}, {0.5F, 0.5F, 0.5F}, {0.5F, 0.5F, -0.5F}, {-0.5F, 0.5F, -0.5F}}}},
        {{0, -1, 0}, {{{-0.5F, -0.5F, -0.5F}, {0.5F, -0.5F, -0.5F}, {0.5F, -0.5F, 0.5F}, {-0.5F, -0.5F, 0.5F}}}},
    }};
    for (const auto& f : faces) {
        const std::uint32_t base = static_cast<std::uint32_t>(vertices_.size());
        const Vec3 tn = transformNormal(f.n, tr);
        for (const auto& c : f.corners) {
            pushVertex(transformPoint(c, tr), tn, mat);
        }
        indices_.push_back(base + 0);
        indices_.push_back(base + 1);
        indices_.push_back(base + 2);
        indices_.push_back(base + 0);
        indices_.push_back(base + 2);
        indices_.push_back(base + 3);
    }
}

void ZodiacMeshBuilder::buildCelestialAstrolabe(
    const ZodiacThemePalette& palette,
    const AstrolabeAnimParams& anim
) {
    const float y0 = anim.yOffset;
    const float sc = anim.ringScale;

    const Rgb ringBase = palette.isDark > 0.5F
        ? mixRgb(palette.primaryContainer, palette.surfaceContainer, 0.35F)
        : mixRgb(palette.primaryContainer, {0.98F, 0.97F, 1.00F}, 0.42F);
    const Rgb ringRim = palette.primary;
    const Rgb accent = palette.tertiary;
    const Rgb sec = palette.secondary;

    const Material baseDiskMat{ringBase, 0.34F, 0.06F, 0.78F};
    const Material metalRingMat{ringRim, 0.18F, 0.24F, 1.15F};
    const Material gearMat{sec, 0.22F, 0.20F, 1.05F};
    const Material glowMat{accent, 0.12F, 0.72F, 1.35F};

    // 1. 中央玉石太极托盘底座
    addBeveledDisk({{0.0F, y0, 0.0F}, {0.0F, anim.innerAngleRad, 0.0F}, {sc, sc, sc}}, 0.94F, 0.11F, 0.035F, baseDiskMat, 36);
    addTorus({{0.0F, y0 + 0.055F * sc, 0.0F}, {0.0F, anim.innerAngleRad, 0.0F}, {sc, sc, sc}}, 0.90F, 0.024F, metalRingMat, 48, 8);

    // 2. 中环：十天干精密青铜齿轮环
    const float midR = 1.46F * sc;
    addTorus({{0.0F, y0 - 0.04F * sc, 0.0F}, {0.0F, anim.middleAngleRad, 0.0F}, {1.0F, 1.0F, 1.0F}}, midR, 0.038F * sc, gearMat, 56, 8);
    for (int i = 0; i < 10; ++i) {
        const float a = anim.middleAngleRad + kTau * static_cast<float>(i) / 10.0F;
        const float ca = std::cos(a);
        const float sa = std::sin(a);
        addBox(
            {{ca * (midR + 0.075F * sc), y0 - 0.04F * sc, sa * (midR + 0.075F * sc)},
             {0.0F, -a, 0.0F},
             {0.10F * sc, 0.050F * sc, 0.060F * sc}},
            (i % 2 == 0) ? metalRingMat : glowMat
        );
    }

    // 3. 外环：十二地支悬浮玉璧环 + 12 枚立体玉牌
    const float outerR = 2.08F * sc;
    addTorus({{0.0F, y0 - 0.08F * sc, 0.0F}, {0.0F, anim.outerAngleRad, 0.0F}, {1.0F, 1.0F, 1.0F}}, outerR, 0.034F * sc, metalRingMat, 64, 8);

    const int act = ((anim.activeIndex % 12) + 12) % 12;
    const int sanHeA = (act + 4) % 12;
    const int sanHeB = (act + 8) % 12;
    const int liuHe = (13 - act) % 12;
    const int liuChong = (act + 6) % 12;

    for (int i = 0; i < 12; ++i) {
        const float a = anim.outerAngleRad + kTau * static_cast<float>(i) / 12.0F;
        const float px = std::sin(a) * outerR;
        const float pz = std::cos(a) * outerR;

        const bool isActive = (i == act);
        const bool isPartner = (anim.stageMode == 2 && i == anim.partnerIndex);
        const bool isSanHe = (anim.stageMode == 1 && (anim.relationMask & 1) && (i == sanHeA || i == sanHeB));
        const bool isLiuHe = (anim.stageMode == 1 && (anim.relationMask & 2) && i == liuHe);
        const bool isLiuChong = (anim.stageMode == 1 && (anim.relationMask & 4) && i == liuChong);

        float lift = 0.0F;
        float plaqueScale = 1.0F;
        Material plaqueMat = baseDiskMat;
        Material gemMat = metalRingMat;

        if (isActive) {
            lift = 0.14F + std::sin(anim.time * 3.0F) * 0.025F;
            plaqueScale = 1.26F;
            plaqueMat = {palette.primary, 0.18F, 0.35F, 1.35F};
            gemMat = glowMat;
        } else if (isPartner || isSanHe || isLiuHe) {
            lift = 0.09F + std::sin(anim.time * 2.6F + static_cast<float>(i)) * 0.02F;
            plaqueScale = 1.15F;
            plaqueMat = {palette.tertiary, 0.20F, 0.32F, 1.25F};
            gemMat = glowMat;
        } else if (isLiuChong) {
            lift = 0.07F + std::sin(anim.time * 12.0F) * 0.012F;
            plaqueScale = 1.12F;
            plaqueMat = {mixRgb(palette.tertiary, {1.0F, 0.34F, 0.32F}, 0.45F), 0.20F, 0.42F, 1.30F};
            gemMat = {mixRgb(palette.tertiary, {1.0F, 0.42F, 0.36F}, 0.55F), 0.12F, 0.85F, 1.40F};
        }

        const float py = y0 + (-0.02F + lift) * sc;
        addBeveledDisk(
            {{px, py, pz}, {0.0F, a, 0.0F}, {plaqueScale * sc, plaqueScale * sc, plaqueScale * sc}},
            0.20F, 0.072F, 0.022F, plaqueMat, 14
        );
        addEllipsoid(
            {{px, py + 0.052F * plaqueScale * sc, pz}, {}, {0.064F * plaqueScale * sc, 0.045F * plaqueScale * sc, 0.064F * plaqueScale * sc}},
            gemMat, 7, 10
        );
    }

    // 4. 倾斜悬浮的浑天仪双外星环
    const float armillaryR = 2.52F * sc;
    addTorus(
        {{0.0F, y0 + 0.55F * sc, 0.0F}, {0.48F, anim.time * 0.22F, 0.32F}, {1.0F, 1.0F, 1.0F}},
        armillaryR, 0.015F * sc, metalRingMat, 64, 6
    );
    addTorus(
        {{0.0F, y0 + 0.55F * sc, 0.0F}, {-0.52F, -anim.time * 0.18F, -0.26F}, {1.0F, 1.0F, 1.0F}},
        armillaryR * 0.92F, 0.013F * sc, gearMat, 64, 6
    );
}

}  // namespace onebox::chinese_zodiac
