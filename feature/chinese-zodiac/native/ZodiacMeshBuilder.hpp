#pragma once

#include <array>
#include <cstdint>
#include <vector>

#include "onebox/core/Components.hpp"

namespace onebox::chinese_zodiac {

using Rgb = std::array<float, 3>;

struct ZodiacThemePalette {
    Rgb primary{0.44F, 0.68F, 1.00F};
    Rgb onPrimary{0.05F, 0.12F, 0.25F};
    Rgb primaryContainer{0.18F, 0.30F, 0.54F};
    Rgb secondary{0.64F, 0.56F, 0.96F};
    Rgb secondaryContainer{0.26F, 0.22F, 0.44F};
    Rgb tertiary{0.96F, 0.64F, 0.48F};
    Rgb tertiaryContainer{0.46F, 0.24F, 0.18F};
    Rgb surfaceContainer{0.15F, 0.17F, 0.24F};
    Rgb onSurface{0.94F, 0.95F, 0.98F};
    float isDark = 1.0F;
};

struct AstrolabeAnimParams {
    float outerAngleRad = 0.0F;
    float middleAngleRad = 0.0F;
    float innerAngleRad = 0.0F;
    float time = 0.0F;
    int activeIndex = 0;
    int partnerIndex = 4;
    int stageMode = 0;       // 0=Stage, 1=Relations, 2=Synastry, 3=Timeline
    int relationMask = 0x7;  // bit0=SanHe, bit1=LiuHe, bit2=LiuChong
    float ringScale = 1.0F;
    float yOffset = -0.92F;

    float outerRadius() const { return 2.08F * ringScale; }
};

/**
 * 干支浑天罗盘 3D 网格构建器（三层机械齿比星环 + 12 枚地支悬浮玉璧牌）
 */
class ZodiacMeshBuilder {
public:
    ZodiacMeshBuilder(std::vector<ZodiacVertex3D>& vertices, std::vector<std::uint32_t>& indices);

    void buildCelestialAstrolabe(
        const ZodiacThemePalette& palette,
        const AstrolabeAnimParams& anim
    );

private:
    struct Material {
        Rgb color{1.0F, 1.0F, 1.0F};
        float roughness = 0.34F;
        float emissive = 0.0F;
        float rimStrength = 0.72F;
    };

    struct Transform3D {
        Vec3 pos{0.0F, 0.0F, 0.0F};
        Vec3 rotEuler{0.0F, 0.0F, 0.0F};
        Vec3 scale{1.0F, 1.0F, 1.0F};
    };

    Vec3 transformPoint(const Vec3& p, const Transform3D& local) const;
    Vec3 transformNormal(const Vec3& n, const Transform3D& local) const;
    void pushVertex(const Vec3& pos, const Vec3& normal, const Material& mat);

    void addEllipsoid(const Transform3D& tr, const Material& mat, int stacks, int slices);
    void addTorus(const Transform3D& tr, float majorRadius, float minorRadius, const Material& mat, int majorSegs, int minorSegs);
    void addBeveledDisk(const Transform3D& tr, float radius, float height, float bevel, const Material& mat, int slices);
    void addBox(const Transform3D& tr, const Material& mat);

    std::vector<ZodiacVertex3D>& vertices_;
    std::vector<std::uint32_t>& indices_;
};

Rgb mixRgb(const Rgb& a, const Rgb& b, float t);
Rgb scaleRgb(const Rgb& c, float s);

}  // namespace onebox::chinese_zodiac
