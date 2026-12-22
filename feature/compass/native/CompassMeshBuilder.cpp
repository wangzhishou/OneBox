#include "CompassMeshBuilder.hpp"

#include <algorithm>
#include <cmath>

namespace onebox::compass {
namespace {

constexpr float kTau = 6.28318530717958647692F;

}  // namespace

Rgb mixRgb(const Rgb& a, const Rgb& b, float t) {
    const float k = std::clamp(t, 0.0F, 1.0F);
    return {
        a[0] + (b[0] - a[0]) * k,
        a[1] + (b[1] - a[1]) * k,
        a[2] + (b[2] - a[2]) * k,
    };
}

Rgb scaleRgb(const Rgb& c, float s) {
    return {
        std::clamp(c[0] * s, 0.0F, 1.0F),
        std::clamp(c[1] * s, 0.0F, 1.0F),
        std::clamp(c[2] * s, 0.0F, 1.0F),
    };
}

CompassMeshBuilder::CompassMeshBuilder(
    std::vector<CompassVertex3D>& vertices,
    std::vector<std::uint32_t>& indices
)
    : vertices_(vertices), indices_(indices) {}

std::uint32_t CompassMeshBuilder::pushVertex(
    const Vec3& pos,
    const Vec3& normal,
    float u,
    float v,
    const CompassMaterial& mat
) {
    const auto idx = static_cast<std::uint32_t>(vertices_.size());
    const Vec3 n = normal.normalized();
    vertices_.push_back(CompassVertex3D{
        pos.x, pos.y, pos.z,
        n.x, n.y, n.z,
        u, v,
        mat.color[0], mat.color[1], mat.color[2],
        mat.roughness, mat.metallic, mat.useTexture,
    });
    return idx;
}

void CompassMeshBuilder::pushTri(std::uint32_t a, std::uint32_t b, std::uint32_t c) {
    indices_.push_back(a);
    indices_.push_back(b);
    indices_.push_back(c);
}

void CompassMeshBuilder::pushQuad(
    const Vec3& p0,
    const Vec3& p1,
    const Vec3& p2,
    const Vec3& p3,
    const Vec3& normal,
    const CompassMaterial& mat
) {
    const auto i0 = pushVertex(p0, normal, 0.0F, 0.0F, mat);
    const auto i1 = pushVertex(p1, normal, 1.0F, 0.0F, mat);
    const auto i2 = pushVertex(p2, normal, 1.0F, 1.0F, mat);
    const auto i3 = pushVertex(p3, normal, 0.0F, 1.0F, mat);
    pushTri(i0, i1, i2);
    pushTri(i0, i2, i3);
}

void CompassMeshBuilder::addBox(const Vec3& c, const Vec3& h, const CompassMaterial& mat) {
    // +Y
    pushQuad({c.x - h.x, c.y + h.y, c.z - h.z}, {c.x + h.x, c.y + h.y, c.z - h.z},
             {c.x + h.x, c.y + h.y, c.z + h.z}, {c.x - h.x, c.y + h.y, c.z + h.z}, {0, 1, 0}, mat);
    // -Y
    pushQuad({c.x - h.x, c.y - h.y, c.z + h.z}, {c.x + h.x, c.y - h.y, c.z + h.z},
             {c.x + h.x, c.y - h.y, c.z - h.z}, {c.x - h.x, c.y - h.y, c.z - h.z}, {0, -1, 0}, mat);
    // +Z
    pushQuad({c.x - h.x, c.y - h.y, c.z + h.z}, {c.x - h.x, c.y + h.y, c.z + h.z},
             {c.x + h.x, c.y + h.y, c.z + h.z}, {c.x + h.x, c.y - h.y, c.z + h.z}, {0, 0, 1}, mat);
    // -Z
    pushQuad({c.x + h.x, c.y - h.y, c.z - h.z}, {c.x + h.x, c.y + h.y, c.z - h.z},
             {c.x - h.x, c.y + h.y, c.z - h.z}, {c.x - h.x, c.y - h.y, c.z - h.z}, {0, 0, -1}, mat);
    // +X
    pushQuad({c.x + h.x, c.y - h.y, c.z + h.z}, {c.x + h.x, c.y + h.y, c.z + h.z},
             {c.x + h.x, c.y + h.y, c.z - h.z}, {c.x + h.x, c.y - h.y, c.z - h.z}, {1, 0, 0}, mat);
    // -X
    pushQuad({c.x - h.x, c.y - h.y, c.z - h.z}, {c.x - h.x, c.y + h.y, c.z - h.z},
             {c.x - h.x, c.y + h.y, c.z + h.z}, {c.x - h.x, c.y - h.y, c.z + h.z}, {-1, 0, 0}, mat);
}

void CompassMeshBuilder::addCylinder(
    const Vec3& center,
    float radiusTop,
    float radiusBottom,
    float height,
    int slices,
    const CompassMaterial& mat
) {
    const float yTop = center.y + height * 0.5F;
    const float yBot = center.y - height * 0.5F;
    const auto topCenter = pushVertex({center.x, yTop, center.z}, {0, 1, 0}, 0.5F, 0.5F, mat);
    const auto botCenter = pushVertex({center.x, yBot, center.z}, {0, -1, 0}, 0.5F, 0.5F, mat);

    for (int i = 0; i < slices; ++i) {
        const float a0 = kTau * static_cast<float>(i) / static_cast<float>(slices);
        const float a1 = kTau * static_cast<float>(i + 1) / static_cast<float>(slices);
        const float c0 = std::cos(a0), s0 = std::sin(a0);
        const float c1 = std::cos(a1), s1 = std::sin(a1);

        const Vec3 t0{center.x + radiusTop * c0, yTop, center.z + radiusTop * s0};
        const Vec3 t1{center.x + radiusTop * c1, yTop, center.z + radiusTop * s1};
        const Vec3 b0{center.x + radiusBottom * c0, yBot, center.z + radiusBottom * s0};
        const Vec3 b1{center.x + radiusBottom * c1, yBot, center.z + radiusBottom * s1};

        // Top cap
        const auto it0 = pushVertex(t0, {0, 1, 0}, 0.5F, 0.5F, mat);
        const auto it1 = pushVertex(t1, {0, 1, 0}, 0.5F, 0.5F, mat);
        pushTri(topCenter, it1, it0);

        // Bottom cap
        const auto ib0 = pushVertex(b0, {0, -1, 0}, 0.5F, 0.5F, mat);
        const auto ib1 = pushVertex(b1, {0, -1, 0}, 0.5F, 0.5F, mat);
        pushTri(botCenter, ib0, ib1);

        // Side
        const float slope = (radiusBottom - radiusTop) / std::max(0.001F, height);
        const Vec3 n0 = Vec3{c0, slope, s0}.normalized();
        const Vec3 n1 = Vec3{c1, slope, s1}.normalized();
        const auto st0 = pushVertex(t0, n0, 0, 0, mat);
        const auto st1 = pushVertex(t1, n1, 0, 0, mat);
        const auto sb0 = pushVertex(b0, n0, 0, 0, mat);
        const auto sb1 = pushVertex(b1, n1, 0, 0, mat);
        pushTri(st0, st1, sb1);
        pushTri(st0, sb1, sb0);
    }
}

void CompassMeshBuilder::addAnnulusRing(
    float yTop,
    float yBottom,
    float innerR,
    float outerR,
    int slices,
    const CompassMaterial& mat,
    bool knurledOuter
) {
    const float bevel = std::min(0.035F, (outerR - innerR) * 0.25F);
    for (int i = 0; i < slices; ++i) {
        const float a0 = kTau * static_cast<float>(i) / static_cast<float>(slices);
        const float a1 = kTau * static_cast<float>(i + 1) / static_cast<float>(slices);
        const float c0 = std::cos(a0), s0 = std::sin(a0);
        const float c1 = std::cos(a1), s1 = std::sin(a1);

        const float knurl0 = knurledOuter ? (1.0F + 0.012F * std::sin(a0 * 48.0F)) : 1.0F;
        const float knurl1 = knurledOuter ? (1.0F + 0.012F * std::sin(a1 * 48.0F)) : 1.0F;

        const float oR0 = outerR * knurl0;
        const float oR1 = outerR * knurl1;
        const float oTop0 = (outerR - bevel) * knurl0;
        const float oTop1 = (outerR - bevel) * knurl1;

        // Top flat ring
        const auto ti0 = pushVertex({innerR * c0, yTop, innerR * s0}, {0, 1, 0}, 0, 0, mat);
        const auto ti1 = pushVertex({innerR * c1, yTop, innerR * s1}, {0, 1, 0}, 0, 0, mat);
        const auto to0 = pushVertex({oTop0 * c0, yTop, oTop0 * s0}, {0, 1, 0}, 0, 0, mat);
        const auto to1 = pushVertex({oTop1 * c1, yTop, oTop1 * s1}, {0, 1, 0}, 0, 0, mat);
        pushTri(ti0, to0, to1);
        pushTri(ti0, to1, ti1);

        // Outer top chamfer
        const Vec3 chN0 = Vec3{c0 * 0.72F, 0.70F, s0 * 0.72F}.normalized();
        const Vec3 chN1 = Vec3{c1 * 0.72F, 0.70F, s1 * 0.72F}.normalized();
        const auto ct0 = pushVertex({oTop0 * c0, yTop, oTop0 * s0}, chN0, 0, 0, mat);
        const auto ct1 = pushVertex({oTop1 * c1, yTop, oTop1 * s1}, chN1, 0, 0, mat);
        const auto cb0 = pushVertex({oR0 * c0, yTop - bevel, oR0 * s0}, chN0, 0, 0, mat);
        const auto cb1 = pushVertex({oR1 * c1, yTop - bevel, oR1 * s1}, chN1, 0, 0, mat);
        pushTri(ct0, cb0, cb1);
        pushTri(ct0, cb1, ct1);

        // Outer vertical wall
        const auto w0 = pushVertex({oR0 * c0, yTop - bevel, oR0 * s0}, {c0, 0, s0}, 0, 0, mat);
        const auto w1 = pushVertex({oR1 * c1, yTop - bevel, oR1 * s1}, {c1, 0, s1}, 0, 0, mat);
        const auto wb0 = pushVertex({oR0 * c0, yBottom, oR0 * s0}, {c0, 0, s0}, 0, 0, mat);
        const auto wb1 = pushVertex({oR1 * c1, yBottom, oR1 * s1}, {c1, 0, s1}, 0, 0, mat);
        pushTri(w0, wb0, wb1);
        pushTri(w0, wb1, w1);

        // Inner vertical wall (inward facing)
        const auto iw0 = pushVertex({innerR * c0, yTop, innerR * s0}, {-c0, 0, -s0}, 0, 0, mat);
        const auto iw1 = pushVertex({innerR * c1, yTop, innerR * s1}, {-c1, 0, -s1}, 0, 0, mat);
        const auto iwb0 = pushVertex({innerR * c0, yBottom, innerR * s0}, {-c0, 0, -s0}, 0, 0, mat);
        const auto iwb1 = pushVertex({innerR * c1, yBottom, innerR * s1}, {-c1, 0, -s1}, 0, 0, mat);
        pushTri(iw0, iw1, iwb1);
        pushTri(iw0, iwb1, iwb0);

        // Bottom cap
        const auto bi0 = pushVertex({innerR * c0, yBottom, innerR * s0}, {0, -1, 0}, 0, 0, mat);
        const auto bi1 = pushVertex({innerR * c1, yBottom, innerR * s1}, {0, -1, 0}, 0, 0, mat);
        const auto bo0 = pushVertex({oR0 * c0, yBottom, oR0 * s0}, {0, -1, 0}, 0, 0, mat);
        const auto bo1 = pushVertex({oR1 * c1, yBottom, oR1 * s1}, {0, -1, 0}, 0, 0, mat);
        pushTri(bi0, bi1, bo1);
        pushTri(bi0, bo1, bo0);
    }
}

void CompassMeshBuilder::addTexturedSteppedDisk(
    float outerR,
    float texRadius,
    float baseY,
    const std::vector<std::pair<float, float>>& profileRings,
    int slices,
    const CompassMaterial& mat
) {
    if (profileRings.empty()) return;
    // Center vertex
    const float centerY = profileRings.front().second;
    const auto centerIdx = pushVertex({0.0F, centerY, 0.0F}, {0, 1, 0}, 0.5F, 0.5F, mat);

    const float invDia = 1.0F / (2.0F * texRadius);
    auto makeUv = [&](float x, float z) -> std::pair<float, float> {
        return {0.5F + x * invDia, 0.5F + z * invDia};
    };

    // Build concentric stepped rings from center outward
    for (std::size_t r = 0; r < profileRings.size(); ++r) {
        const float rInner = (r == 0) ? 0.0F : profileRings[r - 1].first;
        const float yInner = (r == 0) ? centerY : profileRings[r - 1].second;
        const float rOuter = profileRings[r].first;
        const float yOuter = profileRings[r].second;

        for (int i = 0; i < slices; ++i) {
            const float a0 = kTau * static_cast<float>(i) / static_cast<float>(slices);
            const float a1 = kTau * static_cast<float>(i + 1) / static_cast<float>(slices);
            const float c0 = std::cos(a0), s0 = std::sin(a0);
            const float c1 = std::cos(a1), s1 = std::sin(a1);

            const float xOut0 = rOuter * c0, zOut0 = rOuter * s0;
            const float xOut1 = rOuter * c1, zOut1 = rOuter * s1;
            const auto [uOut0, vOut0] = makeUv(xOut0, zOut0);
            const auto [uOut1, vOut1] = makeUv(xOut1, zOut1);

            if (r == 0) {
                const auto v0 = pushVertex({xOut0, yOuter, zOut0}, {0, 1, 0}, uOut0, vOut0, mat);
                const auto v1 = pushVertex({xOut1, yOuter, zOut1}, {0, 1, 0}, uOut1, vOut1, mat);
                pushTri(centerIdx, v1, v0);
            } else {
                const float xIn0 = rInner * c0, zIn0 = rInner * s0;
                const float xIn1 = rInner * c1, zIn1 = rInner * s1;
                const auto [uIn0, vIn0] = makeUv(xIn0, zIn0);
                const auto [uIn1, vIn1] = makeUv(xIn1, zIn1);

                // Calculate ring slope normal for crisp light catch on stepped bezels
                const float dr = std::max(0.0001F, rOuter - rInner);
                const float dy = yOuter - yInner;
                const Vec3 n0 = Vec3{-c0 * dy, dr, -s0 * dy}.normalized();
                const Vec3 n1 = Vec3{-c1 * dy, dr, -s1 * dy}.normalized();

                const auto vi0 = pushVertex({xIn0, yInner, zIn0}, n0, uIn0, vIn0, mat);
                const auto vi1 = pushVertex({xIn1, yInner, zIn1}, n1, uIn1, vIn1, mat);
                const auto vo0 = pushVertex({xOut0, yOuter, zOut0}, n0, uOut0, vOut0, mat);
                const auto vo1 = pushVertex({xOut1, yOuter, zOut1}, n1, uOut1, vOut1, mat);
                pushTri(vi0, vo0, vo1);
                pushTri(vi0, vo1, vi1);
            }
        }
    }

    // Solid metallic underside + outer rim wall
    CompassMaterial rimMat = mat;
    rimMat.useTexture = 0.0F;
    rimMat.metallic = 0.72F;
    rimMat.roughness = 0.28F;
    const float topEdgeY = profileRings.back().second;
    const auto botCenter = pushVertex({0.0F, baseY, 0.0F}, {0, -1, 0}, 0.5F, 0.5F, rimMat);
    for (int i = 0; i < slices; ++i) {
        const float a0 = kTau * static_cast<float>(i) / static_cast<float>(slices);
        const float a1 = kTau * static_cast<float>(i + 1) / static_cast<float>(slices);
        const float c0 = std::cos(a0), s0 = std::sin(a0);
        const float c1 = std::cos(a1), s1 = std::sin(a1);

        const auto wt0 = pushVertex({outerR * c0, topEdgeY, outerR * s0}, {c0, 0, s0}, 0, 0, rimMat);
        const auto wt1 = pushVertex({outerR * c1, topEdgeY, outerR * s1}, {c1, 0, s1}, 0, 0, rimMat);
        const auto wb0 = pushVertex({outerR * c0, baseY, outerR * s0}, {c0, 0, s0}, 0, 0, rimMat);
        const auto wb1 = pushVertex({outerR * c1, baseY, outerR * s1}, {c1, 0, s1}, 0, 0, rimMat);
        pushTri(wt0, wb0, wb1);
        pushTri(wt0, wb1, wt1);

        const auto b0 = pushVertex({outerR * c0, baseY, outerR * s0}, {0, -1, 0}, 0, 0, rimMat);
        const auto b1 = pushVertex({outerR * c1, baseY, outerR * s1}, {0, -1, 0}, 0, 0, rimMat);
        pushTri(botCenter, b0, b1);
    }
}

void CompassMeshBuilder::addDiamondNeedle(
    float yBase,
    float halfLength,
    float halfWidth,
    float ridgeHeight,
    const CompassMaterial& northMat,
    const CompassMaterial& southMat,
    const CompassMaterial& capMat,
    bool redPointsSouth
) {
    // 4-facet pitched diamond needle: -Z is North (12 o'clock), +Z is South (6 o'clock)
    const CompassMaterial& negZMat = redPointsSouth ? southMat : northMat;
    const CompassMaterial& posZMat = redPointsSouth ? northMat : southMat;

    const Vec3 tipNegZ{0.0F, yBase + ridgeHeight * 0.15F, -halfLength};
    const Vec3 tipPosZ{0.0F, yBase + ridgeHeight * 0.15F, halfLength};
    const Vec3 left{ -halfWidth, yBase, 0.0F};
    const Vec3 right{ halfWidth, yBase, 0.0F};
    const Vec3 ridge{0.0F, yBase + ridgeHeight, 0.0F};
    const Vec3 bottom{0.0F, yBase - ridgeHeight * 0.35F, 0.0F};

    auto pushFacet = [&](const Vec3& a, const Vec3& b, const Vec3& c, const CompassMaterial& m) {
        const Vec3 e1 = b - a;
        const Vec3 e2 = c - a;
        const Vec3 n{
            e1.y * e2.z - e1.z * e2.y,
            e1.z * e2.x - e1.x * e2.z,
            e1.x * e2.y - e1.y * e2.x,
        };
        const auto ia = pushVertex(a, n, 0, 0, m);
        const auto ib = pushVertex(b, n, 0, 0, m);
        const auto ic = pushVertex(c, n, 0, 0, m);
        pushTri(ia, ib, ic);
    };

    // -Z half (North end)
    pushFacet(ridge, left, tipNegZ, negZMat);
    pushFacet(ridge, tipNegZ, right, negZMat);
    pushFacet(bottom, tipNegZ, left, negZMat);
    pushFacet(bottom, right, tipNegZ, negZMat);

    // +Z half (South end)
    pushFacet(ridge, tipPosZ, left, posZMat);
    pushFacet(ridge, right, tipPosZ, posZMat);
    pushFacet(bottom, left, tipPosZ, posZMat);
    pushFacet(bottom, tipPosZ, right, posZMat);

    // Central jewel / brass bearing cap
    addCylinder({0.0F, yBase + ridgeHeight * 0.62F, 0.0F}, halfWidth * 0.92F, halfWidth * 1.15F, ridgeHeight * 1.15F, 24, capMat);
}

// ─── 传统风水罗盘（外方内圆） ────────────────────────────────────────────────

void CompassMeshBuilder::buildLuopanHousing(const CompassThemePalette& theme) {
    // 漆木方盘主色（深红檀木/黑曜木，随深浅色微调）
    const Rgb woodBase = theme.isDark > 0.5F
        ? mixRgb({0.20F, 0.09F, 0.07F}, theme.surfaceContainer, 0.25F)
        : mixRgb({0.28F, 0.13F, 0.09F}, theme.surfaceContainer, 0.18F);
    const Rgb brassBase = mixRgb({0.84F, 0.67F, 0.34F}, theme.tertiary, 0.28F);
    const Rgb threadRed = mixRgb({0.94F, 0.20F, 0.16F}, theme.errorAccent, 0.35F);

    CompassMaterial woodMat{woodBase, 0.40F, 0.08F, 0.0F};
    CompassMaterial brassMat{brassBase, 0.24F, 0.84F, 0.0F};
    CompassMaterial threadMat{threadRed, 0.30F, 0.15F, 0.0F};

    // 1. 外方盘四边（中间留出圆形凹槽，半径 1.48，方盘半边 1.72）
    const float halfS = 1.72F;
    const float wellR = 1.50F;
    const float yTop = 0.09F;
    const float yBot = -0.24F;
    constexpr int kSegs = 64;

    // 底托方板（托住整个内盘）
    addBox({0.0F, yBot + 0.045F, 0.0F}, {halfS, 0.045F, halfS}, woodMat);

    // 方盘上表面：从圆形内缘 wellR 连向方形外缘 halfS，带真实厚度与外侧壁
    for (int i = 0; i < kSegs; ++i) {
        const float a0 = kTau * static_cast<float>(i) / static_cast<float>(kSegs);
        const float a1 = kTau * static_cast<float>(i + 1) / static_cast<float>(kSegs);
        const float c0 = std::cos(a0), s0 = std::sin(a0);
        const float c1 = std::cos(a1), s1 = std::sin(a1);

        auto squareEdge = [&](float c, float s) -> std::pair<float, float> {
            const float m = std::max(std::abs(c), std::abs(s));
            return {halfS * c / m, halfS * s / m};
        };
        const auto [sx0, sz0] = squareEdge(c0, s0);
        const auto [sx1, sz1] = squareEdge(c1, s1);

        const float ix0 = wellR * c0, iz0 = wellR * s0;
        const float ix1 = wellR * c1, iz1 = wellR * s1;

        // 上表面（外方内圆）
        const auto vi0 = pushVertex({ix0, yTop, iz0}, {0, 1, 0}, 0, 0, woodMat);
        const auto vi1 = pushVertex({ix1, yTop, iz1}, {0, 1, 0}, 0, 0, woodMat);
        const auto vo0 = pushVertex({sx0, yTop, sz0}, {0, 1, 0}, 0, 0, woodMat);
        const auto vo1 = pushVertex({sx1, yTop, sz1}, {0, 1, 0}, 0, 0, woodMat);
        pushTri(vi0, vo0, vo1);
        pushTri(vi0, vo1, vi1);

        // 内圆凹槽壁（面向圆心）
        const auto iw0 = pushVertex({ix0, yTop, iz0}, {-c0, 0, -s0}, 0, 0, brassMat);
        const auto iw1 = pushVertex({ix1, yTop, iz1}, {-c1, 0, -s1}, 0, 0, brassMat);
        const auto iwb0 = pushVertex({ix0, yBot + 0.08F, iz0}, {-c0, 0, -s0}, 0, 0, brassMat);
        const auto iwb1 = pushVertex({ix1, yBot + 0.08F, iz1}, {-c1, 0, -s1}, 0, 0, brassMat);
        pushTri(iw0, iw1, iwb1);
        pushTri(iw0, iwb1, iwb0);

        // 方盘外侧立壁
        const Vec3 outN = (std::abs(c0 + c1) > std::abs(s0 + s1))
            ? Vec3{(c0 + c1) > 0 ? 1.0F : -1.0F, 0.0F, 0.0F}
            : Vec3{0.0F, 0.0F, (s0 + s1) > 0 ? 1.0F : -1.0F};
        const auto ow0 = pushVertex({sx0, yTop, sz0}, outN, 0, 0, woodMat);
        const auto ow1 = pushVertex({sx1, yTop, sz1}, outN, 0, 0, woodMat);
        const auto owb0 = pushVertex({sx0, yBot, sz0}, outN, 0, 0, woodMat);
        const auto owb1 = pushVertex({sx1, yBot, sz1}, outN, 0, 0, woodMat);
        pushTri(ow0, owb0, owb1);
        pushTri(ow0, owb1, ow1);
    }

    // 2. 四角包铜装饰片（经典中式罗盘工艺细节）
    constexpr std::array<std::pair<float, float>, 4> corners{{
        {-1.0F, -1.0F}, {1.0F, -1.0F}, {1.0F, 1.0F}, {-1.0F, 1.0F},
    }};
    for (const auto& [cx, cz] : corners) {
        addBox({cx * (halfS - 0.14F), yTop + 0.012F, cz * (halfS - 0.14F)}, {0.16F, 0.016F, 0.16F}, brassMat);
    }

    // 3. 12 点方向正北红铜瞄准三角标
    addBox({0.0F, yTop + 0.025F, -(halfS - 0.09F)}, {0.055F, 0.025F, 0.10F}, threadMat);

    // 4. 四个铜质穿线柱 + 悬空 3D 红色天心十道鱼丝线
    const float postY = yTop + 0.055F;
    const float threadY = yTop + 0.072F;
    const float postR = halfS - 0.08F;
    addCylinder({0.0F, postY, -postR}, 0.036F, 0.042F, 0.09F, 16, brassMat);
    addCylinder({0.0F, postY, postR}, 0.036F, 0.042F, 0.09F, 16, brassMat);
    addCylinder({-postR, postY, 0.0F}, 0.036F, 0.042F, 0.09F, 16, brassMat);
    addCylinder({postR, postY, 0.0F}, 0.036F, 0.042F, 0.09F, 16, brassMat);

    // 悬空红线（高出盘面 ~0.12 单位，转动倾斜时与下方刻度形成强烈视差！）
    addBox({0.0F, threadY, 0.0F}, {0.012F, 0.008F, postR}, threadMat);
    addBox({0.0F, threadY, 0.0F}, {postR, 0.008F, 0.012F}, threadMat);
}

void CompassMeshBuilder::buildLuopanDial(const CompassThemePalette& theme) {
    const Rgb brassBase = mixRgb({0.84F, 0.68F, 0.36F}, theme.tertiary, 0.25F);
    CompassMaterial dialMat{brassBase, 0.30F, 0.38F, 1.0F};

    // 阶梯式同心环剖面：深凹天池(0..0.64) -> 八卦/九星/二十八宿/二十四山微阶梯 -> 刻度外缘(1.46)
    const std::vector<std::pair<float, float>> profile{
        {0.58F, -0.045F},  // 天池底部凹槽
        {0.64F,  0.032F},  // 天池内沿斜坡
        {0.92F,  0.036F},  // 八卦 & 九星环
        {0.94F,  0.048F},  // 轻微浮雕台阶
        {1.24F,  0.052F},  // 二十八宿 & 二十四山环
        {1.26F,  0.064F},  // 外刻度环台阶
        {1.46F,  0.064F},  // 内盘外缘
    };
    addTexturedSteppedDisk(1.46F, 1.46F, -0.14F, profile, 72, dialMat);

    // 天池外围精致细铜圈
    CompassMaterial brassRing{brassBase, 0.22F, 0.88F, 0.0F};
    addAnnulusRing(0.056F, 0.015F, 0.625F, 0.655F, 48, brassRing, false);
}

void CompassMeshBuilder::buildLuopanNeedle(const CompassThemePalette& theme) {
    const Rgb redTip = mixRgb({0.90F, 0.18F, 0.16F}, theme.errorAccent, 0.35F);
    const Rgb silverTail = mixRgb({0.82F, 0.84F, 0.88F}, theme.onSurface, 0.25F);
    const Rgb brassCap = mixRgb({0.88F, 0.72F, 0.38F}, theme.tertiary, 0.30F);

    CompassMaterial redMat{redTip, 0.24F, 0.42F, 0.0F};
    CompassMaterial silverMat{silverTail, 0.22F, 0.82F, 0.0F};
    CompassMaterial capMat{brassCap, 0.18F, 0.90F, 0.0F};

    // 罗盘天池磁针：朱红针尖指南 (+Z)，银色针尾指北 (-Z)
    addDiamondNeedle(-0.008F, 0.48F, 0.058F, 0.036F, redMat, silverMat, capMat, true);
}

// ─── 经典精密指南针（拉丝金属表壳） ──────────────────────────────────────────

void CompassMeshBuilder::buildClassicHousing(const CompassThemePalette& theme) {
    const Rgb metalOuter = theme.isDark > 0.5F
        ? mixRgb({0.36F, 0.40F, 0.48F}, theme.primaryContainer, 0.35F)
        : mixRgb({0.68F, 0.72F, 0.78F}, theme.surfaceContainer, 0.28F);
    const Rgb metalInner = mixRgb(metalOuter, theme.primary, 0.22F);
    const Rgb redLubber = mixRgb({0.92F, 0.22F, 0.20F}, theme.errorAccent, 0.35F);

    CompassMaterial bezelMat{metalOuter, 0.24F, 0.86F, 0.0F};
    CompassMaterial innerBezelMat{metalInner, 0.20F, 0.90F, 0.0F};
    CompassMaterial lubberMat{redLubber, 0.28F, 0.30F, 0.0F};

    // 1. 主滚花金属表壳外环
    addAnnulusRing(0.18F, -0.22F, 1.46F, 1.66F, 72, bezelMat, true);
    // 2. 内斜切金属亮边圈
    addAnnulusRing(0.14F, 0.02F, 1.41F, 1.47F, 72, innerBezelMat, false);
    // 3. 底盖金属盘
    addCylinder({0.0F, -0.18F, 0.0F}, 1.64F, 1.56F, 0.08F, 64, bezelMat);

    // 4. 12 点方向立体红宝石准线标
    addBox({0.0F, 0.195F, -1.53F}, {0.045F, 0.028F, 0.12F}, lubberMat);
    // 3/6/9 点精致金属刻钉
    addBox({1.55F, 0.190F, 0.0F}, {0.06F, 0.018F, 0.025F}, innerBezelMat);
    addBox({-1.55F, 0.190F, 0.0F}, {0.06F, 0.018F, 0.025F}, innerBezelMat);
    addBox({0.0F, 0.190F, 1.55F}, {0.025F, 0.018F, 0.06F}, innerBezelMat);
}

void CompassMeshBuilder::buildClassicDial(const CompassThemePalette& theme) {
    const Rgb dialTint = theme.isDark > 0.5F
        ? mixRgb({0.14F, 0.16F, 0.22F}, theme.surfaceContainer, 0.40F)
        : mixRgb({0.95F, 0.96F, 0.98F}, theme.surfaceContainer, 0.20F);
    CompassMaterial dialMat{dialTint, 0.36F, 0.16F, 1.0F};

    // 微碟形精密仪表盘面（外缘微翘，中心平坦）
    const std::vector<std::pair<float, float>> profile{
        {0.35F, 0.000F},
        {1.05F, 0.008F},
        {1.34F, 0.026F},
        {1.43F, 0.042F},
    };
    addTexturedSteppedDisk(1.43F, 1.43F, -0.13F, profile, 72, dialMat);
}

void CompassMeshBuilder::buildClassicNeedle(const CompassThemePalette& theme) {
    const Rgb northRed = mixRgb({0.92F, 0.22F, 0.20F}, theme.errorAccent, 0.35F);
    const Rgb southSilver = theme.isDark > 0.5F
        ? mixRgb({0.78F, 0.82F, 0.88F}, theme.onSurface, 0.30F)
        : mixRgb({0.54F, 0.58F, 0.65F}, theme.onSurface, 0.20F);
    const Rgb rubyCap = mixRgb(theme.primary, {0.95F, 0.85F, 0.65F}, 0.45F);

    CompassMaterial northMat{northRed, 0.22F, 0.38F, 0.0F};
    CompassMaterial southMat{southSilver, 0.20F, 0.85F, 0.0F};
    CompassMaterial capMat{rubyCap, 0.16F, 0.88F, 0.0F};

    // 经典指南针磁针：红色棱面指北 (-Z)，银色棱面指南 (+Z)
    addDiamondNeedle(0.055F, 0.96F, 0.115F, 0.068F, northMat, southMat, capMat, false);
}

}  // namespace onebox::compass
