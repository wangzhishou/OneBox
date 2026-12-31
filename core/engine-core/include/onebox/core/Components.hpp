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
    std::uint16_t pierceMask = 0U;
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
    bool directToScreen = false;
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
    // 水平、垂直方向分别需要的半视角正切，渲染时根据实际宽高比取较大值。
    Vec2 framing{0.0F, 0.49F};
    float time = 0.0F;
    float warpFactor = 0.0F;
    float nebulaIntensity = 1.0F;

    std::array<float, 4> bgColor{0.014F, 0.018F, 0.048F, 1.0F};
    std::array<float, 4> nebulaPrimary{0.20F, 0.36F, 0.88F, 1.0F};
    std::array<float, 4> nebulaSecondary{0.62F, 0.25F, 0.78F, 1.0F};
    std::array<float, 4> nebulaTertiary{0.16F, 0.68F, 0.74F, 1.0F};
    std::array<float, 4> invertedCoreColor{1.0F, 0.99F, 0.96F, 1.0F};

    // 固定在天球上的远星仅初始化一次，与随镜头平移产生视差的近星分开。
    std::vector<StarPoint3D> backgroundStars;

    std::uint64_t starsRevision = 0;
    std::vector<StarPoint3D> stars;

    // 3D 发光星座连线 / 黄道星环 / 引力连线（GL_LINES 顶点对）
    std::uint64_t linesRevision = 0;
    std::vector<StarLine3D> lines;

    // 动态 3D 粒子流（双人合盘引力桥 / 星云旋流 / 跃迁流光）
    std::uint64_t particlesRevision = 0;
    std::vector<StarPoint3D> particles;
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
    float energyGlow = 0.0F;
    float animPhase = 0.0F;
    // 骨架姿态
    float lift = 0.0F;           // 离地高度（世界单位）
    float squash = 0.0F;         // 纵向形变，负为压扁
    float lean = 0.0F;
    float headYaw = 0.0F;
    float headPitch = 0.0F;      // 低头为正
    float headRoll = 0.0F;
    float gazeX = 0.0F;
    float gazeY = 0.0F;
    float leftPaw = 0.0F;        // 0 = 自然垂放, 1 = 高举
    float rightPaw = 0.0F;
    float mouth = 0.0F;
    float earSwing = 0.0F;
    float tailWag = 0.0F;
    float blink = 0.0F;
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

    float floorY = -0.917F;      // 接触阴影所在的地面高度

    std::uint64_t particlesRevision = 0;
    std::vector<ZodiacParticle3D> particles;
};

struct CompassVertex3D {
    float px = 0.0F;
    float py = 0.0F;
    float pz = 0.0F;
    float nx = 0.0F;
    float ny = 1.0F;
    float nz = 0.0F;
    float u = 0.0F;
    float v = 0.0F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float roughness = 0.35F;
    float metallic = 0.20F;
    float useTexture = 0.0F;
};

struct Compass3DScene {
    Vec3 cameraPos{0.0F, 5.2F, 2.3F};
    Vec3 cameraTarget{0.0F, 0.0F, 0.0F};
    Vec3 cameraUp{0.0F, 1.0F, 0.0F};
    float fovDegrees = 38.0F;
    float time = 0.0F;
    float isDarkTheme = 1.0F;
    bool transparentBackground = true;

    // 0 = Luopan (罗经盘), 1 = Classic Compass (指南针)
    int mode = 0;
    float dialAngleRad = 0.0F;
    float needleAngleRad = 0.0F;
    float tiltX = 0.0F;
    float tiltY = 0.0F;
    float transitionScale = 1.0F;
    float transitionFlipRad = 0.0F;

    // 视口安全区自适应取景（竖屏避开顶底栏，横屏避开右侧信息栏）
    float fitRadius = 2.08F;
    float userZoom = 1.0F;
    float safeScaleX = 0.90F;
    float safeScaleY = 0.56F;
    float safeOffsetX = 0.0F;
    float safeOffsetY = 0.06F;

    // 玻璃穹顶与水平气泡参数
    float glassRadius = 1.55F;
    float glassCenterY = 0.16F;
    float glassDomeHeight = 0.18F;
    float glassOpacity = 0.22F;
    float showSpiritBubble = 0.0F;
    float bubbleOffsetX = 0.0F;
    float bubbleOffsetZ = 0.0F;
    float isLevel = 0.0F;

    std::array<float, 4> keyLightColor{1.0F, 0.98F, 0.94F, 1.0F};
    std::array<float, 4> rimLightColor{0.48F, 0.74F, 1.0F, 1.0F};
    std::array<float, 4> ambientTint{0.28F, 0.32F, 0.42F, 1.0F};
    std::array<float, 4> accentColor{0.86F, 0.26F, 0.24F, 1.0F};

    // 1. 固定外壳（罗盘外方盘+天心十道 / 指南针金属表壳+12点准线）
    std::uint64_t housingRevision = 0;
    std::vector<CompassVertex3D> housingVertices;
    std::vector<std::uint32_t> housingIndices;

    // 2. 旋转表盘（罗盘阶梯圆盘 / 指南针刻度盘，带 UV 贴图）
    std::uint64_t dialRevision = 0;
    std::vector<CompassVertex3D> dialVertices;
    std::vector<std::uint32_t> dialIndices;

    // 3. 3D 立体磁针与轴承帽
    std::uint64_t needleRevision = 0;
    std::vector<CompassVertex3D> needleVertices;
    std::vector<std::uint32_t> needleIndices;

    // 离线烘焙的高清盘面纹理（槽位 0=罗盘，槽位 1=经典指南针）
    std::uint64_t luopanTexRevision = 0;
    int luopanTexWidth = 0;
    int luopanTexHeight = 0;
    std::vector<std::uint8_t> luopanTexRgba;

    std::uint64_t classicTexRevision = 0;
    int classicTexWidth = 0;
    int classicTexHeight = 0;
    std::vector<std::uint8_t> classicTexRgba;
};

struct Atmosphere3DScene {
    float time = 0.0F;
    float altitudeMeters = 0.0F;
    float sunElevation = 0.35F;
    float cloudCover = 0.25F;
    int weatherType = 0;
    float windSpeed = 0.15F;
    float windDirRad = 0.0F;
    float humidity = 0.50F;
    float tiltX = 0.0F;
    float tiltY = 0.0F;
    float scrollProgress = 0.0F;
    float heroCenterX = 0.5F;
    float heroCenterY = 0.77F;
    float heroRadius = 0.12F;
    float isDarkTheme = 1.0F;
    bool transparentBackground = false;

    std::array<float, 4> primaryColor{0.38F, 0.62F, 0.96F, 1.0F};
    std::array<float, 4> secondaryColor{0.52F, 0.48F, 0.88F, 1.0F};
    std::array<float, 4> tertiaryColor{0.28F, 0.78F, 0.76F, 1.0F};
    std::array<float, 4> surfaceColor{0.08F, 0.10F, 0.16F, 1.0F};
};

// ── 易经六爻 3D 纯代码 SDF 铜钱场景 ──
struct IChingCoinDesc {
    int emblemIndex = 0;  // 0=乾, 1=坤, 2=离
    Vec3 position{0.0F, 0.0F, 0.0F};
    Quat orientation{};
    float scale = 0.84F;
    float glowBoost = 0.0F;
    float squash = 0.0F;
};

struct IChingParticle3D {
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float size = 1.0F;
    float alpha = 1.0F;
    float spin = 0.0F;
    float shapeMode = 1.0F;
};

struct IChing3DScene {
    static constexpr std::size_t kCoinCount = 3;

    Vec3 cameraPos{0.0F, 4.6F, 5.2F};
    Vec3 cameraTarget{0.0F, -0.18F, 0.05F};
    Vec3 cameraUp{0.0F, 1.0F, 0.0F};
    float fovDegrees = 38.0F;
    float time = 0.0F;
    float floorY = -0.52F;
    float isDarkTheme = 0.0F;
    bool transparentBackground = true;
    int completedLines = 0;
    float revealProgress = 0.0F;
    std::array<std::array<float, 3>, kCoinCount> ripples{{
        {0.0F, 0.0F, -1.0F},
        {0.0F, 0.0F, -1.0F},
        {0.0F, 0.0F, -1.0F},
    }};

    std::array<float, 4> primaryColor{0.46F, 0.66F, 0.98F, 1.0F};
    std::array<float, 4> primaryContainerColor{0.82F, 0.89F, 1.00F, 1.0F};
    std::array<float, 4> onPrimaryContainerColor{0.08F, 0.14F, 0.28F, 1.0F};
    std::array<float, 4> secondaryColor{0.58F, 0.56F, 0.78F, 1.0F};
    std::array<float, 4> secondaryContainerColor{0.86F, 0.86F, 0.94F, 1.0F};
    std::array<float, 4> onSecondaryContainerColor{0.16F, 0.15F, 0.28F, 1.0F};
    std::array<float, 4> tertiaryColor{0.88F, 0.52F, 0.44F, 1.0F};
    std::array<float, 4> tertiaryContainerColor{0.97F, 0.84F, 0.80F, 1.0F};
    std::array<float, 4> onTertiaryContainerColor{0.28F, 0.11F, 0.08F, 1.0F};
    std::array<float, 4> surfaceContainerColor{0.93F, 0.94F, 0.97F, 1.0F};
    std::array<float, 4> onSurfaceColor{0.10F, 0.11F, 0.15F, 1.0F};

    std::array<IChingCoinDesc, kCoinCount> coins{};
    std::vector<IChingParticle3D> particles;
    std::uint64_t particlesRevision = 0;
};

// ── 电子琴 3D 程序化声学共鸣舞台场景 ──
struct Piano3DScene {
    static constexpr std::size_t kVisibleSlots = 25;
    static constexpr std::size_t kWaveSamples = 32;

    float time = 0.0F;
    float isDarkTheme = 0.0F;
    bool transparentBackground = true;

    int timbre = 0;       // 0=Grand, 1=Electric, 2=MusicBox, 3=Pad
    int prevTimbre = 0;
    float morphProgress = 1.0F;

    float sustain = 0.0F;
    float reverb = 0.28F;
    float peak = 0.0F;
    float stageBottom = 0.56F; // normalized Y from bottom where upper stage meets deck
    float visibleSemitones = 13.0F;

    std::array<float, 4> primaryColor{0.38F, 0.54F, 0.88F, 1.0F};
    std::array<float, 4> secondaryColor{0.52F, 0.50F, 0.78F, 1.0F};
    std::array<float, 4> tertiaryColor{0.76F, 0.48F, 0.42F, 1.0F};
    std::array<float, 4> surfaceColor{0.96F, 0.96F, 0.98F, 1.0F};
    std::array<float, 4> onSurfaceColor{0.10F, 0.11F, 0.14F, 1.0F};

    std::array<float, kVisibleSlots> slotEnergy{};
    std::array<float, kVisibleSlots> slotStrike{};
    std::array<float, kWaveSamples> waveform{};
};

// ── 棋类游戏统一 3D 器物棋台场景（象棋 / 国际象棋 / 围棋 / 五子棋）──
struct BoardPiece3D {
    float u = 0.5F;          // 棋盘平面归一化 X (0..1)
    float v = 0.5F;          // 棋盘平面归一化 Z (0..1)
    float lift = 0.0F;       // 离盘高度（世界单位，提子/抛物线落子）
    float scale = 1.0F;      // 半径微调缩放
    float radius = 0.045F;   // 棋盘归一化半径（相对半宽 1.0）
    int side = 0;            // 0 = 先手/黑/红, 1 = 后手/白/黑
    int glyphIndex = -1;     // 图集索引（-1 表示纯程序棋子如围棋/五子棋）
    float alpha = 1.0F;
    float selected = 0.0F;
    float isLastMove = 0.0F;
};

struct BoardRipple3D {
    float u = 0.5F;
    float v = 0.5F;
    float ageSeconds = -1.0F;
    float isAlert = 0.0F;    // 0 = 温润落子波纹, 1 = 将军朱砂警波
};

struct BoardGame3DScene {
    static constexpr std::size_t kMaxRipples = 4;

    int gameKind = 0;        // 0=Xiangqi, 1=Chess, 2=Weiqi, 3=Gomoku
    int gridCols = 9;        // 9 (Xiangqi), 8 (Chess), 9/13/19 (Weiqi), 15 (Gomoku)
    int gridRows = 10;       // 10 (Xiangqi), 8 (Chess), 9/13/19 (Weiqi), 15 (Gomoku)
    float boardAspect = 1.0F; // width / height
    float flipped = 0.0F;

    // 相机：2D 正俯 (tilt = 0, depth = 0) <-> 2.5D (tilt ~ 0.14, depth = 0.55) <-> 3D 桌台 (tilt ~ 0.44, depth = 1.0)
    float tiltRad = 0.0F;
    float yawRad = 0.0F;
    float depthFactor = 0.0F;
    float time = 0.0F;
    float isDarkTheme = 0.0F;
    float woodGrainStrength = 0.30F;
    float isGlassTheme = 0.0F;
    bool transparentBackground = true;

    std::array<float, 4> surfacePrimary{0.91F, 0.84F, 0.72F, 1.0F};
    std::array<float, 4> surfaceSecondary{0.87F, 0.77F, 0.62F, 1.0F};
    std::array<float, 4> frameOuter{0.61F, 0.46F, 0.30F, 1.0F};
    std::array<float, 4> frameInnerBevel{0.78F, 0.65F, 0.46F, 1.0F};
    std::array<float, 4> gridLine{0.30F, 0.20F, 0.12F, 0.80F};
    std::array<float, 4> pieceLight{0.97F, 0.94F, 0.88F, 1.0F};
    std::array<float, 4> pieceLightEdge{0.75F, 0.64F, 0.47F, 1.0F};
    std::array<float, 4> pieceDark{0.11F, 0.12F, 0.14F, 1.0F};
    std::array<float, 4> pieceDarkEdge{0.26F, 0.30F, 0.33F, 1.0F};
    std::array<float, 4> redInk{0.70F, 0.16F, 0.13F, 1.0F};
    std::array<float, 4> blackInk{0.12F, 0.17F, 0.20F, 1.0F};
    std::array<float, 4> lastMoveAccent{0.83F, 0.61F, 0.23F, 1.0F};
    std::array<float, 4> selectionAccent{0.20F, 0.52F, 0.36F, 1.0F};
    std::array<float, 4> checkAccent{0.80F, 0.20F, 0.16F, 1.0F};
    std::array<float, 4> themePrimary{0.42F, 0.58F, 0.92F, 1.0F};
    std::array<float, 4> themeSurface{0.96F, 0.97F, 0.99F, 1.0F};
    std::array<float, 4> themeOnSurface{0.12F, 0.14F, 0.18F, 1.0F};

    // 五子连珠高光连线（起点/终点归一化 UV；winningActive > 0.5 时生效）
    float winningActive = 0.0F;
    float winU0 = 0.0F;
    float winV0 = 0.0F;
    float winU1 = 0.0F;
    float winV1 = 0.0F;

    std::array<BoardRipple3D, kMaxRipples> ripples{};
    std::vector<BoardPiece3D> pieces;

    // 离线光栅化的清晰字形/Staunton 矢量图集（RGBA 4×4 网格，零 APK 贴图体积）
    std::uint64_t atlasRevision = 0;
    int atlasWidth = 0;
    int atlasHeight = 0;
    int atlasCols = 4;
    int atlasRows = 4;
    std::vector<std::uint8_t> atlasRgba;
};

// ── 古诗词 OpenGL ES 3.0 程序化水墨诗境画幕 ──
struct PoemInkParticle {
    float x = 0.0F;
    float y = 0.0F;
    float depth = 0.5F;
    float size = 0.02F;
    float rotation = 0.0F;
    float alpha = 0.5F;
    float spriteIndex = 0.0F; // 0=snow/mote, 1=petal, 2=bamboo leaf, 3=rain streak
    float tintMix = 0.0F;
};

struct Poem3DScene {
    static constexpr std::size_t kMaxRipples = 4;
    static constexpr std::size_t kMaxParticles = 48;

    float time = 0.0F;
    float isDarkTheme = 0.0F;
    bool transparentBackground = true;

    // 0=Snow, 1=MoonNight, 2=SpringBlossom, 3=MistyRain, 4=FrontierPeak, 5=ZenInk
    int mood = 5;
    int prevMood = 5;
    float moodBlend = 1.0F;

    float pagerOffset = 0.0F;
    float scrollProgress = 0.0F;
    float tiltX = 0.0F;
    float tiltY = 0.0F;
    float heroCenterX = 0.50F;
    float heroCenterY = 0.52F;
    float heroRadius = 0.28F;
    float recitePulse = 0.0F;
    float staticMode = 0.0F;

    std::array<float, 4> primaryColor{0.34F, 0.48F, 0.72F, 1.0F};
    std::array<float, 4> secondaryColor{0.48F, 0.54F, 0.68F, 1.0F};
    std::array<float, 4> tertiaryColor{0.76F, 0.42F, 0.36F, 1.0F};
    std::array<float, 4> surfaceColor{0.96F, 0.96F, 0.98F, 1.0F};
    std::array<float, 4> onSurfaceColor{0.10F, 0.11F, 0.14F, 1.0F};

    // {normX, normY(from bottom), ageSeconds(<0 inactive), strength(>0 ink, <0 cinnabar seal)}
    std::array<std::array<float, 4>, kMaxRipples> ripples{{
        {0.5F, 0.5F, -1.0F, 0.0F},
        {0.5F, 0.5F, -1.0F, 0.0F},
        {0.5F, 0.5F, -1.0F, 0.0F},
        {0.5F, 0.5F, -1.0F, 0.0F},
    }};

    std::uint32_t particleCount = 0;
    std::array<PoemInkParticle, kMaxParticles> particles{};

    std::vector<std::uint8_t> xuanPaperPixels;
    int xuanWidth = 0;
    int xuanHeight = 0;
    std::uint64_t xuanRevision = 0;

    std::vector<std::uint8_t> inkAtlasPixels;
    int inkAtlasWidth = 0;
    int inkAtlasHeight = 0;
    std::uint64_t inkAtlasRevision = 0;
};

// ── 坚持 30 秒 3D 光学重力星盘场景（Kinetic Glass Orrery）──
struct SurviveOrb3D {
    float x = 0.0F;
    float z = 0.0F;
    float radius = 0.06F;
    float vx = 0.0F;
    float vz = 0.0F;
    // 0=Warmup porcelain, 1=Rush metallic-ring, 2=Storm core-pulse, 3=Idle ambient, 4=Player gem
    float style = 0.0F;
    float pulse = 0.0F;
    float alpha = 1.0F;
    std::array<float, 4> color{0.80F, 0.84F, 0.94F, 1.0F};
    std::array<float, 4> accentColor{0.20F, 0.28F, 0.50F, 1.0F};
};

struct SurviveTrailNode3D {
    float x = 0.0F;
    float z = 0.0F;
    float radius = 0.04F;
    float alpha = 0.0F;
};

struct SurviveRipple3D {
    float x = 0.0F;
    float z = 0.0F;
    float ageSeconds = -1.0F;
    // 0=near-miss caustic, 1=shield shockwave, 2=phase sweep, 3=collision freeze ring
    float kind = 0.0F;
};

struct SurviveFilament3D {
    float x0 = 0.0F;
    float z0 = 0.0F;
    float x1 = 0.0F;
    float z1 = 0.0F;
    float alpha = 0.0F;
};

struct SurviveTelegraph3D {
    float x = 0.0F;
    float z = 0.0F;
    float nx = 0.0F;
    float nz = 1.0F;
    float intensity = 0.0F;
};

struct SurviveParticle3D {
    float x = 0.0F;
    float z = 0.0F;
    float size = 0.02F;
    float alpha = 1.0F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float kind = 0.0F; // 0=spark, 1=shard, 2=mote
};

struct Survive3DScene {
    static constexpr std::size_t kMaxRipples = 6;
    static constexpr std::size_t kMaxFilaments = 4;
    static constexpr std::size_t kMaxTelegraphs = 8;
    static constexpr std::size_t kMaxTrail = 18;

    float time = 0.0F;
    float progress = 0.0F;
    float dangerLevel = 0.0F;
    float invincibleRatio = 0.0F;
    float difficultyBlend = 0.0F;
    float phasePulse = 0.0F;
    float winProgress = 0.0F;
    float isDarkTheme = 0.0F;
    float overlayDim = 0.0F;
    bool transparentBackground = true;

    // 全屏等比世界半宽/半高（覆盖 100% 视口，无边框盒子）与顶部安全渐变区
    float worldHalfW = 1.0F;
    float worldHalfH = 2.0F;
    float dialCenterZ = -0.06F;
    float dialRadius = 0.72F;
    float topFeatherZ = -1.75F;

    float shakeX = 0.0F;
    float shakeZ = 0.0F;

    float playerX = 0.0F;
    float playerZ = 0.72F;
    float playerRadius = 0.072F;
    float playerVx = 0.0F;
    float playerVz = 0.0F;
    int shieldCount = 0;
    int nearMissCharge = 0;
    float chargeFlash = 0.0F;
    float touchActive = 0.0F;

    std::array<float, 4> primaryContainer{0.78F, 0.82F, 0.98F, 1.0F};
    std::array<float, 4> onPrimaryContainer{0.16F, 0.24F, 0.48F, 1.0F};
    std::array<float, 4> tertiaryContainer{0.93F, 0.78F, 0.91F, 1.0F};
    std::array<float, 4> onTertiaryContainer{0.39F, 0.19F, 0.38F, 1.0F};
    std::array<float, 4> onNeutralContainer{0.28F, 0.30F, 0.35F, 1.0F};
    std::array<float, 4> onErrorContainer{0.38F, 0.06F, 0.08F, 1.0F};
    std::array<float, 4> playerColor{0.78F, 0.16F, 0.20F, 1.0F};
    std::array<float, 4> surfaceColor{0.96F, 0.96F, 0.98F, 1.0F};

    std::uint32_t trailCount = 0;
    std::uint32_t rippleCount = 0;
    std::uint32_t telegraphCount = 0;
    std::array<SurviveTrailNode3D, kMaxTrail> trail{};
    std::array<SurviveRipple3D, kMaxRipples> ripples{};
    std::array<SurviveFilament3D, kMaxFilaments> filaments{};
    std::array<SurviveTelegraph3D, kMaxTelegraphs> telegraphs{};
    std::vector<SurviveOrb3D> orbs;
    std::vector<SurviveParticle3D> particles;
};

// ── 解压弹球 3D 折射琉璃弹台场景（Kinetic Prism Pinball）──
struct PinballBrick3D {
    float x = 0.0F;
    float y = 0.0F;
    float width = 24.0F;
    float height = 20.0F;
    float rotation = 0.0F;
    // 0=Normal, 1=Split, 2=Enlarge, 3=Armor, 4=Bomb, 5=Wall, 6=Paddle, 7=Laser, 8=Pierce, 9=Shield
    float kind = 0.0F;
    float crackLevel = 0.0F;  // 0=完好, 1=轻裂, 2=重裂（或挡板命中偏心 -1..+1）
    float hitFlash = 0.0F;    // 0..1 受击弹性与高光闪白
    float appear = 1.0F;      // 0..1 开场波浪浮现比例
    std::array<float, 4> color{0.80F, 0.84F, 0.94F, 1.0F};
    std::array<float, 4> accentColor{0.20F, 0.28F, 0.50F, 1.0F};
};

struct PinballBall3D {
    float x = 0.0F;
    float y = 0.0F;
    float radius = 11.0F;
    float vx = 0.0F;
    float vy = 0.0F;
    float enlargeRatio = 0.0F; // 0..1 变大剩余时长比例（>0 激活光学折射环）
    float pierceRatio = 0.0F;  // 0..1 穿透彗星剩余时长比例
    float flash = 0.0F;        // 0..1 撞击瞬态高光
    std::array<float, 4> color{0.20F, 0.30F, 0.58F, 1.0F};
    std::array<float, 4> accentColor{0.85F, 0.90F, 1.0F, 1.0F};
};

struct PinballLaserBeam3D {
    float x0 = 0.0F;
    float y0 = 0.0F;
    float x1 = 0.0F;
    float y1 = 0.0F;
    float ageSeconds = -1.0F;
    float durationSeconds = 0.30F;
    std::array<float, 4> color{0.42F, 0.72F, 1.0F, 1.0F};
};

struct PinballTrail3D {
    float x0 = 0.0F;
    float y0 = 0.0F;
    float x1 = 0.0F;
    float y1 = 0.0F;
    float radius = 8.0F;
    float alpha = 0.0F;
    std::array<float, 4> color{0.35F, 0.52F, 0.88F, 1.0F};
};

struct PinballRipple3D {
    float x = 0.0F;
    float y = 0.0F;
    float ageSeconds = -1.0F;
    // 0=brick caustic, 1=bomb shockwave, 2=combo/clear sweep, 3=paddle/wall impact
    float kind = 0.0F;
};

struct PinballParticle3D {
    float x = 0.0F;
    float y = 0.0F;
    float size = 6.0F;
    float rotation = 0.0F;
    float alpha = 1.0F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float kind = 0.0F; // 0=glass shard diamond, 1=star spark
};

struct PinballAimSegment3D {
    float x0 = 0.0F;
    float y0 = 0.0F;
    float x1 = 0.0F;
    float y1 = 0.0F;
    float alpha = 0.0F;
};

struct Pinball3DScene {
    static constexpr std::size_t kMaxRipples = 8;
    static constexpr std::size_t kMaxAimSegments = 2;
    static constexpr std::size_t kMaxLasers = 8;

    float time = 0.0F;
    float isDarkTheme = 0.0F;
    float overlayDim = 0.0F;
    float comboIntensity = 0.0F;
    float comboProgress = 0.0F;
    float dangerPulse = 0.0F;
    float winProgress = 0.0F;
    float fastForward = 0.0F;
    float shieldCharges = 0.0F; // >0 绘制底部柔光护盾光膜
    float shieldFlash = 0.0F;   // 0..1 护盾接球弹回闪光
    float perspectiveAmount = 0.0F; // 0=2D, 0.22=2.5D, 1.0=3D 透视倾斜
    float reliefAmount = 0.0F;      // 0=2D 扁平琉璃, 0.65=2.5D 浮雕厚边, 1.0=3D 立体厚晶块
    float fullBleed = 0.0F;          // 1.0=竖屏全出血贴边, 0.0=横屏左舞台精致留边
    bool transparentBackground = true;

    // 视口与逻辑弹台映射（与触摸坐标严格共享唯一变换）
    float worldMinY = 108.0F;
    float worldMaxY = 1152.0F;
    float worldWidth = 720.0F;
    float safeTopNorm = 0.10F;
    float safeBottomNorm = 0.12F;
    float shakeX = 0.0F;
    float shakeY = 0.0F;

    // 光学瞄准光束与落点靶心
    float aimActive = 0.0F;
    float aimOnPowerUp = 0.0F;
    float aimHitX = 360.0F;
    float aimHitY = 400.0F;
    std::uint32_t aimSegmentCount = 0;
    std::array<PinballAimSegment3D, kMaxAimSegments> aimSegments{};

    std::array<float, 4> primaryContainer{0.78F, 0.82F, 0.98F, 1.0F};
    std::array<float, 4> onPrimaryContainer{0.16F, 0.24F, 0.48F, 1.0F};
    std::array<float, 4> tertiaryContainer{0.93F, 0.78F, 0.91F, 1.0F};
    std::array<float, 4> onTertiaryContainer{0.39F, 0.19F, 0.38F, 1.0F};
    std::array<float, 4> onNeutralContainer{0.28F, 0.30F, 0.35F, 1.0F};
    std::array<float, 4> errorInk{0.78F, 0.16F, 0.20F, 1.0F};
    std::array<float, 4> surfaceColor{0.96F, 0.96F, 0.98F, 1.0F};

    std::uint32_t rippleCount = 0;
    std::array<PinballRipple3D, kMaxRipples> ripples{};
    std::uint32_t laserCount = 0;
    std::array<PinballLaserBeam3D, kMaxLasers> lasers{};
    std::vector<PinballBrick3D> bricks;
    std::vector<PinballBall3D> balls;
    std::vector<PinballTrail3D> trails;
    std::vector<PinballParticle3D> particles;
};

struct NoiseTerrainVertex {
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;
    float nx = 0.0F;
    float ny = 1.0F;
    float nz = 0.0F;
    float height = 0.0F;
    float u = 0.0F;
    float v = 0.0F;
};

struct NoiseTerrainMote {
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;
    float size = 0.03F;
    float alpha = 0.4F;
    float phase = 0.0F;
};

struct NoiseTerrain3DScene {
    static constexpr int kGridSize = 128;
    static constexpr std::size_t kMaxMotes = 32;

    Vec3 cameraPos{0.0F, 4.2F, 6.4F};
    Vec3 cameraTarget{0.0F, 0.05F, 0.0F};
    Vec3 cameraUp{0.0F, 1.0F, 0.0F};
    float fovDegrees = 38.0F;
    float time = 0.0F;
    float isDarkTheme = 0.0F;
    bool transparentBackground = true;

    std::array<float, 4> primaryColor{0.38F, 0.56F, 0.88F, 1.0F};
    std::array<float, 4> secondaryColor{0.50F, 0.58F, 0.82F, 1.0F};
    std::array<float, 4> tertiaryColor{0.86F, 0.58F, 0.42F, 1.0F};
    std::array<float, 4> surfaceColor{0.96F, 0.96F, 0.98F, 1.0F};
    std::array<float, 4> onSurfaceColor{0.10F, 0.11F, 0.14F, 1.0F};

    std::uint64_t geometryRevision = 0;
    std::vector<NoiseTerrainVertex> vertices;
    std::vector<std::uint32_t> indices;

    std::uint32_t moteCount = 0;
    std::array<NoiseTerrainMote, kMaxMotes> motes{};
};

struct TileStageTile3D {
    float u = 0.5F;             // normalized board X in [0..1]
    float v = 0.5F;             // normalized board Z in [0..1]
    float sizeU = 0.22F;        // tile width in normalized UV
    float sizeV = 0.22F;        // tile height in normalized UV
    float elevation = 0.03F;    // 3D height above tray (0.004 = recessed/flat, 0.045 = raised keycap/block)
    float scale = 1.0F;         // pop/pulse scale
    float cornerRadius = 0.18F; // normalized corner roundness (0.05..0.45)
    float glow = 0.0F;          // emissive highlight boost (0..1)
    float specular = 0.45F;     // bevel/top specular strength (0..1)
    float glyphIndex = -1.0F;   // < 0 = no glyph, >= 0 = cell index into RGBA atlas
    float flipAngle = 0.0F;     // radians around X/Y diagonal for flip wave (0 = upright)
    float alpha = 1.0F;
    std::array<float, 4> fillColor{0.92F, 0.93F, 0.96F, 1.0F};
    std::array<float, 4> accentColor{0.35F, 0.52F, 0.90F, 1.0F};
    std::array<float, 4> glyphTint{0.10F, 0.11F, 0.14F, 1.0F};
};

struct TileStageRipple3D {
    float u = 0.5F;
    float v = 0.5F;
    float ageSeconds = -1.0F;   // < 0 inactive
    float maxRadius = 0.55F;
    std::array<float, 4> color{0.42F, 0.65F, 1.0F, 1.0F};
};

struct TileStageParticle3D {
    float x = 0.0F;             // world X (-boardAspect..+boardAspect)
    float y = 0.05F;            // world Y (height)
    float z = 0.0F;             // world Z (-1..+1)
    float vx = 0.0F;
    float vy = 0.0F;
    float vz = 0.0F;
    float life = 0.0F;
    float maxLife = 0.5F;
    float size = 10.0F;
    std::array<float, 4> color{1.0F, 0.85F, 0.45F, 1.0F};
};

struct TileStage3DScene {
    static constexpr std::size_t kMaxTiles = 512;
    static constexpr std::size_t kMaxRipples = 8;
    static constexpr std::size_t kMaxParticles = 256;

    int cols = 4;
    int rows = 4;
    float boardAspect = 1.0F;       // width / height (cols / rows)
    float tiltRad = 0.08F;          // camera pitch: 0.03 (crisp 2.5D) .. 0.44 (tabletop 3D)
    float yawRad = 0.0F;
    float impulseTiltX = 0.0F;      // subtle board inertia tilt X (radians)
    float impulseTiltZ = 0.0F;      // subtle board inertia tilt Z (radians)
    float shakeX = 0.0F;
    float shakeZ = 0.0F;
    float time = 0.0F;
    float isDarkTheme = 0.0F;
    float isGlassTheme = 1.0F;
    float trayPadding = 0.045F;     // outer tray rim padding in UV units
    float trayCornerRadius = 0.09F;
    // 0 = clean recessed slots (2048/Minesweeper), 1 = 3x3 palace dividers (Sudoku)
    int trayStyle = 0;
    bool transparentBackground = true;

    std::array<float, 4> trayColor{0.93F, 0.94F, 0.97F, 0.86F};
    std::array<float, 4> trayBorderColor{0.76F, 0.78F, 0.86F, 0.90F};
    std::array<float, 4> slotColor{0.86F, 0.88F, 0.93F, 0.55F};
    std::array<float, 4> gridLineColor{0.42F, 0.46F, 0.56F, 0.40F};
    std::array<float, 4> accentColor{0.35F, 0.52F, 0.92F, 1.0F};

    std::array<TileStageRipple3D, kMaxRipples> ripples{};
    std::vector<TileStageTile3D> tiles;
    std::vector<TileStageParticle3D> particles;

    std::uint64_t atlasRevision = 0;
    int atlasWidth = 0;
    int atlasHeight = 0;
    int atlasCols = 4;
    int atlasRows = 4;
    std::vector<std::uint8_t> atlasRgba;
};

struct BrowserStageRipple {
    float x = 0.5F;
    float y = 0.5F;
    float age = -1.0F;
    float strength = 0.0F;
};

struct BrowserTabCard3D {
    float x = 0.0F;             // normalized stage X (-1..+1)
    float y = 0.0F;             // normalized stage Y (-1..+1)
    float z = 0.0F;             // depth offset (negative = further back)
    float width = 0.62F;        // card width in world units
    float height = 0.92F;       // card height in world units
    float rotX = 0.0F;          // pitch radians
    float rotY = 0.0F;          // yaw radians
    float rotZ = 0.0F;          // roll radians
    float scale = 1.0F;
    float alpha = 1.0F;
    float activeGlow = 0.0F;    // 0..1 active halo intensity
    float thumbSlot = -1.0F;    // < 0 = frosted placeholder, 0..11 = cell in 4x3 atlas
    std::array<float, 4> accentColor{0.36F, 0.52F, 0.88F, 1.0F};
};

struct BrowserStageMote {
    float x = 0.0F;
    float y = 0.0F;
    float vx = 0.0F;
    float vy = 0.0F;
    float life = 0.0F;
    float maxLife = 0.55F;
    float size = 8.0F;
    std::array<float, 4> color{0.55F, 0.72F, 1.0F, 1.0F};
};

struct BrowserStage3DScene {
    static constexpr std::size_t kMaxRipples = 6;
    static constexpr std::size_t kMaxCards = 16;
    static constexpr std::size_t kMaxMotes = 64;

    float time = 0.0F;
    float mode = 0.0F;          // 0 = optical ambient home, 1 = 3D spatial tab deck
    float isDarkTheme = 0.0F;
    float isGlassTheme = 1.0F;
    float privacyBlend = 0.0F;  // 0..1
    float timeOfDay = 0.35F;    // 0=dawn, 0.33=day, 0.66=dusk, 1.0=night
    float focusPulse = 0.0F;    // 0..1 optical focus convergence
    float tiltX = 0.0F;
    float tiltY = 0.0F;
    bool transparentBackground = true;

    std::array<float, 4> primaryColor{0.34F, 0.50F, 0.84F, 1.0F};
    std::array<float, 4> secondaryColor{0.46F, 0.54F, 0.72F, 1.0F};
    std::array<float, 4> tertiaryColor{0.76F, 0.48F, 0.56F, 1.0F};
    std::array<float, 4> surfaceColor{0.96F, 0.96F, 0.98F, 1.0F};
    std::array<float, 4> onSurfaceColor{0.10F, 0.11F, 0.14F, 1.0F};

    std::array<BrowserStageRipple, kMaxRipples> ripples{};
    std::vector<BrowserTabCard3D> cards;
    std::vector<BrowserStageMote> motes;

    // Optional R8 micro-textures (zero-cost fallback when empty)
    std::uint64_t grainRevision = 0;
    int grainWidth = 0;
    int grainHeight = 0;
    std::vector<std::uint8_t> grainR8;

    std::uint64_t causticRevision = 0;
    int causticWidth = 0;
    int causticHeight = 0;
    std::vector<std::uint8_t> causticR8;

    // Tab thumbnail RGBA atlas (4x3 grid of live WebView viewport snapshots)
    std::uint64_t thumbAtlasRevision = 0;
    int thumbAtlasWidth = 0;
    int thumbAtlasHeight = 0;
    int thumbAtlasCols = 4;
    int thumbAtlasRows = 3;
    std::vector<std::uint8_t> thumbAtlasRgba;
};

// ── 祈福墙 2.5D 静室光影舞台场景（Pocket Sanctuary Stage）──
struct BlessingParticle3D {
    float x = 0.0F;
    float y = 0.0F;
    float depth = 0.5F;       // 0.25..1.0 景深
    float size = 0.018F;
    float rotation = 0.0F;
    float alpha = 0.5F;
    float kind = 0.0F;        // 0=bokeh mote, 1=lotus/petal, 2=four-point star, 3=incense wisp
    float tintMix = 0.0F;
};

struct Blessing3DScene {
    static constexpr std::size_t kMaxParticles = 56;
    static constexpr std::size_t kMaxRipples = 4;
    static constexpr int kWealthGod = 8;
    static constexpr int kGuanyin = 9;
    static constexpr int kAngel = 10;
    static constexpr int kCupid = 11;
    static constexpr int kArtifactCount = kCupid + 1;

    static constexpr bool usesFigureMesh(int id) {
        return id >= kGuanyin && id <= kCupid;
    }

    float time = 0.0F;
    // 0=ZenWood, 1=SacredHalo, 2=IncenseFlow, 3=StarryVeil
    int archetype = 0;
    int prevArchetype = 0;
    float archetypeBlend = 1.0F;
    // -1 = no selection, otherwise the shader ID from BlessingStageProtocol.
    int artifactId = -1;
    float yawRad = 0.0F;
    float pitchRad = 0.16F;
    float tapProgress = 0.0F;     // 0..1 敲击/挥槌/招手/绽放 3D 部件动画时间线
    float squash = 0.0F;          // 受击弹性压扁/拉伸量
    float heroCenterX = 0.50F;
    float heroCenterY = 0.45F;
    float heroRadius = 0.26F;
    float chargeLevel = 0.0F;     // 0..1 长按蓄力祈愿进度
    float pulseGlow = 0.0F;       // 0..1 点击/里程碑光晕脉冲
    float ritualProgress = 0.0F;  // 0..1 周期祈愿进度
    float isDarkTheme = 0.0F;
    float staticMode = 0.0F;
    bool transparentBackground = true;

    std::array<float, 4> primaryColor{0.34F, 0.48F, 0.72F, 1.0F};
    std::array<float, 4> secondaryColor{0.48F, 0.54F, 0.68F, 1.0F};
    std::array<float, 4> tertiaryColor{0.82F, 0.60F, 0.34F, 1.0F};
    std::array<float, 4> surfaceColor{0.96F, 0.96F, 0.98F, 1.0F};
    std::array<float, 4> accentColor{0.88F, 0.68F, 0.30F, 1.0F};

    // (normX, normY from bottom, ageSec < 0 inactive, strength)
    // Incense uses these slots for smoke. Figures store launch yaw
    // and pitch in place of touch XY so airborne objects stay put during drags.
    std::array<std::array<float, 4>, kMaxRipples> ripples{};
    std::uint32_t particleCount = 0;
    std::array<BlessingParticle3D, kMaxParticles> particles{};
};

// ── 功能盲盒 3D 纯代码 SDF 奇匣舞台场景（Mystery Box Stage）──
struct MysteryBoxParticle3D {
    float x = 0.0F;
    float y = 0.0F;
    float depth = 0.5F;
    float size = 0.016F;
    float rotation = 0.0F;
    float alpha = 0.5F;
    float kind = 0.0F;     // 0=bokeh mote, 1=diamond prism, 2=four-point star
    float tintMix = 0.0F;
};

struct MysteryBox3DScene {
    static constexpr std::size_t kMaxParticles = 56;
    static constexpr std::size_t kMaxRipples = 4;

    float time = 0.0F;
    float yawRad = 0.0F;
    float pitchRad = 0.24F;
    float lidOpen = 0.0F;        // 0..1 盒盖沿后铰链掀开进度（支持微弹性过冲）
    float chargeLevel = 0.0F;    // 0..1 长按蓄力聚光进度
    float squash = 0.0F;         // 轻叩/启匣弹性形变
    float pulseGlow = 0.0F;      // 0..1 触点/开匣光晕脉冲
    float rewardGlow = 0.0F;     // 0..1 命中积分彩蛋时的暖金星芒强度
    float heroCenterX = 0.50F;
    float heroCenterY = 0.54F;
    float heroRadius = 0.28F;
    float isDarkTheme = 0.0F;
    float staticMode = 0.0F;
    bool transparentBackground = true;

    std::array<float, 4> primaryColor{0.34F, 0.48F, 0.72F, 1.0F};
    std::array<float, 4> secondaryColor{0.48F, 0.54F, 0.68F, 1.0F};
    std::array<float, 4> tertiaryColor{0.84F, 0.62F, 0.34F, 1.0F};
    std::array<float, 4> surfaceColor{0.96F, 0.96F, 0.98F, 1.0F};
    std::array<float, 4> accentColor{0.86F, 0.66F, 0.32F, 1.0F};

    // (normX, normY from bottom, ageSec < 0 inactive, strength)
    std::array<std::array<float, 4>, kMaxRipples> ripples{};
    std::uint32_t particleCount = 0;
    std::array<MysteryBoxParticle3D, kMaxParticles> particles{};
};

// ── 决策转盘 3D 精工机芯舞台场景（Decision Wheel Stage）──
struct DecisionWheelParticle3D {
    float x = 0.0F;
    float y = 0.0F;
    float size = 0.012F;
    float alpha = 0.0F;
    float rotation = 0.0F;
    float tintMix = 0.0F;
};

struct DecisionWheel3DScene {
    static constexpr std::size_t kMaxPegs = 32;
    static constexpr std::size_t kMaxRipples = 4;
    static constexpr std::size_t kMaxParticles = 32;

    float time = 0.0F;
    float wheelAngleRad = 0.0F;        // 顺时针盘面旋转角（弧度）
    float pointerDeflectRad = 0.0F;    // 12点拨片弹簧偏折角（弧度，正为向右摆）
    float hubPressDepth = 0.0F;        // 中心轴盖按压下陷 [0..1]
    float spinEnergy = 0.0F;           // 归一化旋转角速度 [0..1]
    float settleGlow = 0.0F;           // 停稳谐振光晕 [0..1]
    float winnerStartRad = 0.0F;       // 高亮扇区起点（盘面局部，顺时针自12点）
    float winnerSweepRad = 0.0F;       // 高亮扇区跨度
    float hasWinnerHighlight = 0.0F;   // 0..1

    float heroCenterX = 0.50F;
    float heroCenterY = 0.55F;
    float heroScale = 1.0F;
    float tiltX = 0.0F;
    float tiltY = 0.0F;
    float pitchRad = 0.36F;            // 0.0 (2D) / 0.36 (2.5D) / 0.68 (3D)
    float yawRad = 0.0F;
    float depthFactor = 0.55F;         // 0.0 (2D flat) / 0.55 (2.5D) / 1.0 (3D full depth)

    float isDarkTheme = 1.0F;
    float staticMode = 0.0F;
    bool transparentBackground = true;

    std::array<float, 4> primaryColor{0.46F, 0.62F, 0.96F, 1.0F};
    std::array<float, 4> secondaryColor{0.58F, 0.54F, 0.84F, 1.0F};
    std::array<float, 4> tertiaryColor{0.82F, 0.64F, 0.44F, 1.0F};
    std::array<float, 4> surfaceColor{0.16F, 0.17F, 0.22F, 1.0F};
    std::array<float, 4> onSurfaceColor{0.92F, 0.93F, 0.96F, 1.0F};

    std::uint32_t pegCount = 0;
    std::array<float, kMaxPegs> pegAnglesRad{};

    // 离线烘焙 1024×1024 RGBA8 盘面贴图（仅在选项/主题变化时递增 revision 上传）
    std::uint64_t dialTexRevision = 0;
    std::uint32_t dialTexWidth = 0;
    std::uint32_t dialTexHeight = 0;
    std::vector<std::uint8_t> dialTexRgba;

    std::array<std::array<float, 4>, kMaxRipples> ripples{};
    std::uint32_t particleCount = 0;
    std::array<DecisionWheelParticle3D, kMaxParticles> particles{};
};

}  // namespace onebox
