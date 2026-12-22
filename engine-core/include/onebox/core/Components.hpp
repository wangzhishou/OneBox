#pragma once

#include <array>
#include <cstdint>
#include <vector>

#include "onebox/math/Math3D.hpp"
#include "onebox/math/Vec2.hpp"

namespace onebox {

struct Transform {
    Vec2 position{};
    float rotation = 0.0F;
};

struct Velocity {
    Vec2 value{};
};

struct RigidBody {
    bool dynamic = false;
    float gravityScale = 1.0F;
};

struct CircleCollider {
    float radius = 1.0F;
    float restitution = 0.9F;
    float friction = 0.0F;
    std::uint16_t layer = 1;
    std::uint16_t mask = 0xFFFFU;
    bool sensor = false;
};

struct BoxCollider {
    Vec2 halfSize{1.0F, 1.0F};
    float restitution = 0.9F;
    float friction = 0.0F;
    std::uint16_t layer = 1;
    std::uint16_t mask = 0xFFFFU;
    bool sensor = false;
};

enum class SdfShape : std::uint32_t {
    Circle = 0,
    RoundedBox = 1,
    SplitBrick = 2,
    ArmorBrick = 3,
    BombBrick = 4,
    EnlargeBrick = 5,
};

struct GlowRender {
    SdfShape shape = SdfShape::Circle;
    Vec2 size{1.0F, 1.0F};
    std::array<float, 4> color{1.0F, 1.0F, 1.0F, 1.0F};
    std::array<float, 4> accentColor{0.0F, 0.0F, 0.0F, 0.0F};
    float emissive = 0.0F;
    float sphericalShading = 0.0F;
};

struct Particle {
    float remaining = 0.0F;
    float lifetime = 0.0F;
};

struct Camera2D {
    Vec2 offset{};
    float trauma = 0.0F;
    std::array<float, 4> clearColor{0.004F, 0.007F, 0.025F, 1.0F};
    float toneMappingExposure = 1.12F;
    float bloomStrength = 1.0F;
    bool additiveBlending = true;
    bool alignWorldToTop = false;
    bool fillViewport = false;
};

struct Dice3DInstance {
    Vec3 position{0.0F, 0.55F, 0.0F};
    Quat orientation{};
    float scale = 1.1F;
    std::array<float, 4> bodyColor{0.97F, 0.96F, 0.93F, 1.0F};
    std::array<float, 4> pipColor{0.13F, 0.15F, 0.20F, 1.0F};
    std::array<float, 4> redPipColor{0.84F, 0.20F, 0.22F, 1.0F};
    float highlightBoost = 0.0F;
};

struct Dice3DScene {
    static constexpr std::size_t kMaxDice = 6;
    Vec3 cameraPos{0.0F, 11.2F, 4.8F};
    Vec3 cameraTarget{0.0F, 0.0F, 0.35F};
    float fovDegrees = 38.0F;
    std::array<float, 4> tableColor{0.95F, 0.95F, 0.97F, 1.0F};
    std::array<float, 4> accentColor{0.35F, 0.48F, 0.85F, 1.0F};
    float isDarkTheme = 0.0F;
    std::uint32_t diceCount = 0;
    std::array<Dice3DInstance, kMaxDice> dice{};
};

struct MathSurfaceVertex {
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;
    float nx = 0.0F;
    float ny = 1.0F;
    float nz = 0.0F;
    float u = 0.0F;
    float v = 0.0F;
    float scalar = 0.5F;
};

struct MathTubeVertex {
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;
    float nx = 0.0F;
    float ny = 1.0F;
    float nz = 0.0F;
    float t = 0.0F;
    float colorIndex = 0.0F;
};

struct MathCurve2DVertex {
    float x = 0.0F;
    float y = 0.0F;
    float nx = 0.0F;
    float ny = 1.0F;
    float side = 0.0F;
    float progress = 0.0F;
    float colorIndex = 0.0F;
};

struct MathLine3DVertex {
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float a = 1.0F;
};

struct MathPlotScene {
    static constexpr std::size_t kMaxCurveColors = 4;

    bool is3D = true;
    // 0 = Aurora (实体极光+细网格), 1 = Hologram (半透明全息发光), 2 = Wireframe (精密线框)
    std::uint32_t surfaceStyle = 0U;
    bool showGrid = true;
    bool showAxes = true;
    bool transparentBackground = true;
    float time = 0.0F;
    float isDarkTheme = 1.0F;

    // 动态跟随系统主题颜色
    std::array<float, 4> bgColor{0.05F, 0.06F, 0.10F, 1.0F};
    std::array<float, 4> surfaceColor{0.09F, 0.11F, 0.16F, 1.0F};
    std::array<float, 4> primaryColor{0.42F, 0.65F, 1.0F, 1.0F};
    std::array<float, 4> secondaryColor{0.58F, 0.48F, 0.96F, 1.0F};
    std::array<float, 4> tertiaryColor{0.24F, 0.84F, 0.78F, 1.0F};
    std::array<float, 4> gridColor{0.50F, 0.56F, 0.68F, 0.28F};
    std::array<float, 4> axisColor{0.82F, 0.86F, 0.95F, 0.80F};
    std::array<std::array<float, 4>, kMaxCurveColors> curveColors{{
        {0.42F, 0.65F, 1.0F, 1.0F},
        {0.24F, 0.84F, 0.78F, 1.0F},
        {0.88F, 0.52F, 0.92F, 1.0F},
        {0.96F, 0.72F, 0.34F, 1.0F},
    }};

    // 2D 相机：center2D 为视口中心世界坐标，halfExtentY2D 为半纵轴世界范围
    Vec2 center2D{0.0F, 0.0F};
    float halfExtentY2D = 5.5F;
    float gridStep2D = 1.0F;

    // 3D 相机
    Vec3 cameraPos{4.8F, 3.6F, 5.4F};
    Vec3 cameraTarget{0.0F, 0.0F, 0.0F};
    Vec3 cameraUp{0.0F, 1.0F, 0.0F};
    float fovDegrees = 42.0F;
    float gridPlaneY = -1.65F;
    float gridRadius = 6.5F;
    float surfaceGridDensityU = 24.0F;
    float surfaceGridDensityV = 24.0F;

    // 3D 曲面几何
    std::uint64_t surfaceRevision = 0;
    std::vector<MathSurfaceVertex> surfaceVertices;
    std::vector<std::uint32_t> surfaceIndices;

    // 3D 曲线管几何
    std::uint64_t tubeRevision = 0;
    std::vector<MathTubeVertex> tubeVertices;
    std::vector<std::uint32_t> tubeIndices;

    // 2D 发光曲线带几何
    std::uint64_t curve2DRevision = 0;
    std::vector<MathCurve2DVertex> curve2DVertices;
    std::vector<std::uint32_t> curve2DIndices;

    // 3D 辅助轴线几何
    std::uint64_t line3DRevision = 0;
    std::vector<MathLine3DVertex> line3DVertices;
};

struct StarPoint3D {
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float size = 1.0F;
    float brightness = 1.0F;
    float twinklePhase = 0.0F;
    float spikeStrength = 0.0F;
};

struct StarLine3D {
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float a = 1.0F;
    float width = 2.0F;
};

struct Starfield3DScene {
    Vec3 cameraPos{0.0F, 0.0F, 0.0F};
    Vec3 cameraTarget{0.0F, 0.0F, -1.0F};
    Vec3 cameraUp{0.0F, 1.0F, 0.0F};
    float fovDegrees = 52.0F;
    float time = 0.0F;
    float depthFactor = 0.0F;
    float warpFactor = 0.0F;
    float nebulaIntensity = 1.0F;
    float moodEnergy = 0.5F;
    float isDarkTheme = 1.0F;
    bool transparentBackground = false;

    std::array<float, 4> bgColor{0.014F, 0.018F, 0.048F, 1.0F};
    std::array<float, 4> nebulaPrimary{0.20F, 0.36F, 0.88F, 1.0F};
    std::array<float, 4> nebulaSecondary{0.62F, 0.25F, 0.78F, 1.0F};
    std::array<float, 4> nebulaTertiary{0.16F, 0.68F, 0.74F, 1.0F};
    std::array<float, 4> invertedCoreColor{1.0F, 0.99F, 0.96F, 1.0F};

    // 静态/半静态深空与星座主星
    std::uint64_t starsRevision = 0;
    std::vector<StarPoint3D> stars;

    // 3D 发光星座连线 / 黄道星环 / 引力连线（GL_LINES 顶点对）
    std::uint64_t linesRevision = 0;
    std::vector<StarLine3D> lines;

    // 动态 3D 粒子流（双人合盘引力桥 / 星云旋流 / 跃迁流光）
    std::uint64_t particlesRevision = 0;
    std::vector<StarPoint3D> particles;
};

struct ZodiacVertex3D {
    float px = 0.0F;
    float py = 0.0F;
    float pz = 0.0F;
    float nx = 0.0F;
    float ny = 1.0F;
    float nz = 0.0F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float roughness = 0.35F;
    float emissive = 0.0F;
    float rimStrength = 0.6F;
};

struct ZodiacLine3D {
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float a = 1.0F;
    float width = 2.5F;
};

struct ZodiacParticle3D {
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float size = 1.0F;
    float brightness = 1.0F;
    float phase = 0.0F;
    float shapeMode = 0.0F;
};

struct ZodiacMascotDesc {
    int zodiacIndex = 0;         // 0..11 鼠牛虎兔龙蛇马羊猴鸡狗猪
    Vec3 position{0.0F, 0.0F, 0.0F};
    float yawRad = 0.0F;
    float scale = 1.0F;
    float bounce = 0.0F;
    float blink = 0.0F;
    float energyGlow = 0.0F;
    float animPhase = 0.0F;
    std::array<float, 4> primaryColor{0.46F, 0.66F, 0.98F, 1.0F};
    std::array<float, 4> secondaryColor{0.68F, 0.56F, 0.94F, 1.0F};
    std::array<float, 4> accentColor{0.96F, 0.62F, 0.54F, 1.0F};
    std::array<float, 4> creamColor{0.97F, 0.96F, 0.99F, 1.0F};
    std::array<float, 4> inkColor{0.08F, 0.09F, 0.14F, 1.0F};
};

struct Zodiac3DScene {
    static constexpr std::uint32_t kMaxMascots = 2;

    Vec3 cameraPos{0.0F, 1.55F, 5.4F};
    Vec3 cameraTarget{0.0F, 0.15F, 0.0F};
    Vec3 cameraUp{0.0F, 1.0F, 0.0F};
    float fovDegrees = 42.0F;
    float time = 0.0F;
    float isDarkTheme = 1.0F;
    bool transparentBackground = true;

    std::array<float, 4> keyLightColor{1.0F, 0.98F, 0.95F, 1.0F};
    std::array<float, 4> rimLightColor{0.42F, 0.72F, 1.0F, 1.0F};
    std::array<float, 4> ambientTint{0.26F, 0.30F, 0.42F, 1.0F};
    std::array<float, 4> shadowTint{0.10F, 0.12F, 0.22F, 1.0F};

    std::uint32_t mascotCount = 0;
    std::array<ZodiacMascotDesc, kMaxMascots> mascots{};

    std::uint64_t meshRevision = 0;
    std::vector<ZodiacVertex3D> meshVertices;
    std::vector<std::uint32_t> meshIndices;

    std::uint64_t linesRevision = 0;
    std::vector<ZodiacLine3D> lines;

    std::uint64_t particlesRevision = 0;
    std::vector<ZodiacParticle3D> particles;
};

}  // namespace onebox
