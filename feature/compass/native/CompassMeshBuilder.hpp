#pragma once

#include <array>
#include <cstdint>
#include <vector>

#include "onebox/core/Components.hpp"

namespace onebox::compass {

using Rgb = std::array<float, 3>;

struct CompassThemePalette {
    Rgb primary{0.44F, 0.68F, 1.00F};
    Rgb primaryContainer{0.18F, 0.30F, 0.54F};
    Rgb secondary{0.64F, 0.56F, 0.96F};
    Rgb tertiary{0.92F, 0.72F, 0.38F};
    Rgb surfaceContainer{0.16F, 0.18F, 0.24F};
    Rgb onSurface{0.94F, 0.95F, 0.98F};
    Rgb errorAccent{0.88F, 0.26F, 0.24F};
    float isDark = 1.0F;
};

struct CompassMaterial {
    Rgb color{1.0F, 1.0F, 1.0F};
    float roughness = 0.35F;
    float metallic = 0.20F;
    float useTexture = 0.0F;
};

Rgb mixRgb(const Rgb& a, const Rgb& b, float t);
Rgb scaleRgb(const Rgb& c, float s);

/**
 * 3D 指南针 & 传统风水罗盘程序化几何构建器
 */
class CompassMeshBuilder {
public:
    CompassMeshBuilder(std::vector<CompassVertex3D>& vertices, std::vector<std::uint32_t>& indices);

    // ─── 传统罗盘（外方内圆漆木地盘 + 阶梯铜盘 + 天心十道 + 天池磁针） ───
    void buildLuopanHousing(const CompassThemePalette& theme);
    void buildLuopanDial(const CompassThemePalette& theme);
    void buildLuopanNeedle(const CompassThemePalette& theme);

    // ─── 经典指南针（拉丝金属表壳 + 滚花侧壁 + 12点准线 + 立体磁针） ─────
    void buildClassicHousing(const CompassThemePalette& theme);
    void buildClassicDial(const CompassThemePalette& theme);
    void buildClassicNeedle(const CompassThemePalette& theme);

private:
    std::uint32_t pushVertex(const Vec3& pos, const Vec3& normal, float u, float v, const CompassMaterial& mat);
    void pushTri(std::uint32_t a, std::uint32_t b, std::uint32_t c);
    void pushQuad(const Vec3& p0, const Vec3& p1, const Vec3& p2, const Vec3& p3, const Vec3& normal, const CompassMaterial& mat);

    void addBox(const Vec3& center, const Vec3& halfSize, const CompassMaterial& mat);
    void addCylinder(const Vec3& center, float radiusTop, float radiusBottom, float height, int slices, const CompassMaterial& mat);
    void addAnnulusRing(
        float yTop,
        float yBottom,
        float innerR,
        float outerR,
        int slices,
        const CompassMaterial& mat,
        bool knurledOuter = false
    );
    void addTexturedSteppedDisk(
        float outerR,
        float texRadius,
        float baseY,
        const std::vector<std::pair<float, float>>& profileRings,
        int slices,
        const CompassMaterial& mat
    );
    void addDiamondNeedle(
        float yBase,
        float halfLength,
        float halfWidth,
        float ridgeHeight,
        const CompassMaterial& northMat,
        const CompassMaterial& southMat,
        const CompassMaterial& capMat,
        bool redPointsSouth
    );

    std::vector<CompassVertex3D>& vertices_;
    std::vector<std::uint32_t>& indices_;
};

}  // namespace onebox::compass
