#pragma once

#include <array>
#include <cstdint>
#include <vector>

#include "onebox/math/Math3D.hpp"

namespace onebox::constellation {

struct CatalogStar {
    float raDeg;      // 赤经 (0..360 deg)
    float decDeg;     // 赤纬 (-90..+90 deg)
    float mag;        // 视星等 (越小越亮)
    float bv;         // B-V 色指数 (-0.3 蓝白 -> +1.8 红巨星)
    float distanceLy; // 真实距离（光年），用于 3D 光年纵深视差
};

struct StarEdge {
    std::uint8_t a;
    std::uint8_t b;
};

struct ConstellationDef {
    std::uint8_t id;
    std::uint8_t element;  // 0=Fire, 1=Earth, 2=Air, 3=Water (或四象: 0=青龙, 1=玄武, 2=白虎, 3=朱雀)
    float centerRaDeg;
    float centerDecDeg;
    const CatalogStar* stars;
    std::uint8_t starCount;
    const StarEdge* edges;
    std::uint8_t edgeCount;
};

constexpr std::uint8_t kZodiacCount = 12;
constexpr std::uint8_t kMansionCount = 28;

const ConstellationDef& zodiacDef(int index);
const ConstellationDef& mansionDef(int index);

// 赤道坐标转单位天球方向向量（Y 为天北极，X 指向春分点 RA=0）
Vec3 raDecToUnitDir(float raDeg, float decDeg);

// 根据 depthFactor (0=天球平面投影, 1=真实光年对数纵深) 计算恒星 3D 世界坐标
Vec3 starWorldPosition(const CatalogStar& star, float baseRadius, float depthFactor);

// B-V 色指数转恒星真实色温 RGB
std::array<float, 3> bvToRgb(float bv);

// 元素/四象主题星云调色板（Primary / Secondary / Tertiary）
struct NebulaPalette {
    std::array<float, 4> primary;
    std::array<float, 4> secondary;
    std::array<float, 4> tertiary;
    std::array<float, 3> lineColor;
};

NebulaPalette zodiacElementPalette(int element);
NebulaPalette fourSymbolPalette(int symbol);
NebulaPalette aiMoodPalette(int moodId);

}  // namespace onebox::constellation
