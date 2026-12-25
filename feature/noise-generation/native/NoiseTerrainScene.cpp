#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>
#include <vector>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::noisegeneration {
namespace {

constexpr int kN = NoiseTerrain3DScene::kGridSize;
constexpr std::size_t kCellCount = static_cast<std::size_t>(kN * kN);
constexpr float kPi = 3.14159265358979323846F;
constexpr float kHalfExtent = 2.18F;
constexpr float kBaseY = -0.58F;
constexpr float kHeightScale = 1.48F;
constexpr float kSkirtDepth = 0.36F;
constexpr float kBottomY = kBaseY - kSkirtDepth;
constexpr float kPeakY = kBaseY + kHeightScale;
constexpr float kFovDegrees = 36.0F;
constexpr float kDefaultYaw = 0.58F;
constexpr float kDefaultPitch = 0.62F;
constexpr float kDefaultZoom = 1.0F;
constexpr float kMorphDuration = 0.42F;
constexpr int kSettleIdleFrames = 2;

enum class NoiseTerrainCommand : std::uint32_t {
    UploadHeights = 256,   // int32 width, int32 height, uint8[w*h] normalized height
    SetCamera = 257,       // float[3]: yawRad, pitchRad, zoomMultiplier
    SetTheme = 258,        // float[16]: primary, secondary, tertiary, surface, onSurface RGB + isDark
    SetViewport = 259,     // float[3]: aspect(w/h), safeTopFrac, safeBottomFrac
};

struct Rgb {
    float r = 0.0F;
    float g = 0.0F;
    float b = 0.0F;
};

Rgb mixRgb(const Rgb& a, const Rgb& b, float t) {
    return {
        a.r + (b.r - a.r) * t,
        a.g + (b.g - a.g) * t,
        a.b + (b.b - a.b) * t,
    };
}

float colorDiff(const Rgb& a, const Rgb& b) {
    return std::max({std::abs(a.r - b.r), std::abs(a.g - b.g), std::abs(a.b - b.b)});
}

float smoothstep(float edge0, float edge1, float x) {
    const float t = std::clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
    return t * t * (3.0F - 2.0F * t);
}

float hash01(std::uint32_t x) {
    x ^= x >> 16U;
    x *= 0x7FEB352DU;
    x ^= x >> 15U;
    x *= 0x846CA68BU;
    x ^= x >> 16U;
    return static_cast<float>(x & 0x00FFFFFFU) / 16777215.0F;
}

struct MoteSeed {
    float radius = 1.0F;
    float angle = 0.0F;
    float height = 1.0F;
    float angularSpeed = 0.1F;
    float bobPhase = 0.0F;
    float size = 0.05F;
    float alpha = 0.3F;
};

struct NoiseTerrainState {
    bool paused = false;
    bool morphing = false;
    bool themeMoving = false;
    float morphElapsed = kMorphDuration;
    int idleGraceFrames = kSettleIdleFrames;

    float currentYaw = kDefaultYaw;
    float currentPitch = kDefaultPitch;
    float currentZoom = kDefaultZoom;
    float targetYaw = kDefaultYaw;
    float targetPitch = kDefaultPitch;
    float targetZoom = kDefaultZoom;

    float viewportAspect = 1.5F;
    float safeTopFrac = 0.15F;
    float safeBottomFrac = 0.12F;

    std::array<float, kCellCount> fromHeights{};
    std::array<float, kCellCount> toHeights{};
    std::array<float, kCellCount> currentHeights{};
    std::array<float, kCellCount> localReliefHeights{};

    Rgb primary{0.38F, 0.56F, 0.88F};
    Rgb secondary{0.50F, 0.58F, 0.82F};
    Rgb tertiary{0.86F, 0.58F, 0.42F};
    Rgb surface{0.96F, 0.96F, 0.98F};
    Rgb onSurface{0.10F, 0.11F, 0.14F};
    float isDark = 0.0F;

    Rgb targetPrimary{0.38F, 0.56F, 0.88F};
    Rgb targetSecondary{0.50F, 0.58F, 0.82F};
    Rgb targetTertiary{0.86F, 0.58F, 0.42F};
    Rgb targetSurface{0.96F, 0.96F, 0.98F};
    Rgb targetOnSurface{0.10F, 0.11F, 0.14F};
    float targetIsDark = 0.0F;
    bool themeInitialized = false;

    std::array<MoteSeed, NoiseTerrain3DScene::kMaxMotes> moteSeeds{};
};

float edgeTaper(int row, int col) {
    const float u = static_cast<float>(col) / static_cast<float>(kN - 1);
    const float v = static_cast<float>(row) / static_cast<float>(kN - 1);
    return smoothstep(0.0F, 0.13F, std::min(std::min(u, 1.0F - u), std::min(v, 1.0F - v)));
}

// 只更新顶面 0..kCellCount-1 顶点，裙边顶/底高度恒定（外圈 edgeTaper=0 贴合 kBaseY），无需重算。
void rebuildTopMesh(NoiseTerrainState& st, NoiseTerrain3DScene& scene) {
    const float span = kHalfExtent * 2.0F;
    const float cellSize = span / static_cast<float>(kN - 1);

    for (int row = 0; row < kN; ++row) {
        for (int col = 0; col < kN; ++col) {
            const std::size_t idx = static_cast<std::size_t>(row * kN + col);
            const float h = std::clamp(st.currentHeights[idx], 0.0F, 1.0F);
            st.currentHeights[idx] = h;
            st.localReliefHeights[idx] = h * kHeightScale * edgeTaper(row, col);
        }
    }

    for (int row = 0; row < kN; ++row) {
        const float v = static_cast<float>(row) / static_cast<float>(kN - 1);
        for (int col = 0; col < kN; ++col) {
            const float u = static_cast<float>(col) / static_cast<float>(kN - 1);
            const std::size_t idx = static_cast<std::size_t>(row * kN + col);
            const int left = std::max(0, col - 1);
            const int right = std::min(kN - 1, col + 1);
            const int top = std::max(0, row - 1);
            const int bottom = std::min(kN - 1, row + 1);
            const float dx = (st.localReliefHeights[static_cast<std::size_t>(row * kN + right)]
                - st.localReliefHeights[static_cast<std::size_t>(row * kN + left)]) / (static_cast<float>(right - left) * cellSize);
            const float dz = (st.localReliefHeights[static_cast<std::size_t>(bottom * kN + col)]
                - st.localReliefHeights[static_cast<std::size_t>(top * kN + col)]) / (static_cast<float>(bottom - top) * cellSize);
            const float invLen = 1.0F / std::sqrt(dx * dx + 1.0F + dz * dz);

            auto& vertex = scene.vertices[idx];
            vertex.x = (u * 2.0F - 1.0F) * kHalfExtent;
            vertex.y = kBaseY + st.localReliefHeights[idx];
            vertex.z = (v * 2.0F - 1.0F) * kHalfExtent;
            vertex.nx = -dx * invLen;
            vertex.ny = invLen;
            vertex.nz = -dz * invLen;
            vertex.height = st.currentHeights[idx];
            vertex.u = u;
            vertex.v = v;
        }
    }
}

// 纯程序化四边侧裙 + 底面封口，合成一个有厚度、有倒角明暗的地形标本块（0 贴图）。
void buildSkirtAndIndices(NoiseTerrain3DScene& scene) {
    scene.indices.clear();
    scene.indices.reserve(static_cast<std::size_t>((kN - 1) * (kN - 1) * 6 + (kN - 1) * 4 * 6 + 6));
    for (int row = 0; row < kN - 1; ++row) {
        for (int col = 0; col < kN - 1; ++col) {
            const std::uint32_t i0 = static_cast<std::uint32_t>(row * kN + col);
            const std::uint32_t i1 = i0 + 1U;
            const std::uint32_t i2 = i0 + static_cast<std::uint32_t>(kN);
            const std::uint32_t i3 = i2 + 1U;
            scene.indices.insert(scene.indices.end(), {i0, i2, i1, i1, i2, i3});
        }
    }

    auto appendQuad = [&](float x0, float z0, float x1, float z1, float nx, float nz, float marker) {
        const std::uint32_t base = static_cast<std::uint32_t>(scene.vertices.size());
        scene.vertices.push_back({x0, kBaseY, z0, nx, 0.0F, nz, marker, 0.0F, 1.0F});
        scene.vertices.push_back({x0, kBottomY, z0, nx, 0.0F, nz, marker, 0.0F, 0.0F});
        scene.vertices.push_back({x1, kBaseY, z1, nx, 0.0F, nz, marker, 1.0F, 1.0F});
        scene.vertices.push_back({x1, kBottomY, z1, nx, 0.0F, nz, marker, 1.0F, 0.0F});
        scene.indices.insert(scene.indices.end(), {base, base + 1U, base + 2U, base + 2U, base + 1U, base + 3U});
    };

    const float span = kHalfExtent * 2.0F;
    for (int i = 0; i < kN - 1; ++i) {
        const float t0 = static_cast<float>(i) / static_cast<float>(kN - 1);
        const float t1 = static_cast<float>(i + 1) / static_cast<float>(kN - 1);
        appendQuad(-kHalfExtent + span * t0, -kHalfExtent, -kHalfExtent + span * t1, -kHalfExtent, 0.0F, -1.0F, -1.0F);
        appendQuad(kHalfExtent, -kHalfExtent + span * t0, kHalfExtent, -kHalfExtent + span * t1, 1.0F, 0.0F, -1.0F);
        appendQuad(kHalfExtent - span * t0, kHalfExtent, kHalfExtent - span * t1, kHalfExtent, 0.0F, 1.0F, -1.0F);
        appendQuad(-kHalfExtent, kHalfExtent - span * t0, -kHalfExtent, kHalfExtent - span * t1, -1.0F, 0.0F, -1.0F);
    }

    const std::uint32_t b = static_cast<std::uint32_t>(scene.vertices.size());
    scene.vertices.push_back({-kHalfExtent, kBottomY, -kHalfExtent, 0.0F, -1.0F, 0.0F, -2.0F, 0.0F, 0.0F});
    scene.vertices.push_back({kHalfExtent, kBottomY, -kHalfExtent, 0.0F, -1.0F, 0.0F, -2.0F, 1.0F, 0.0F});
    scene.vertices.push_back({-kHalfExtent, kBottomY, kHalfExtent, 0.0F, -1.0F, 0.0F, -2.0F, 0.0F, 1.0F});
    scene.vertices.push_back({kHalfExtent, kBottomY, kHalfExtent, 0.0F, -1.0F, 0.0F, -2.0F, 1.0F, 1.0F});
    scene.indices.insert(scene.indices.end(), {b, b + 2U, b + 1U, b + 1U, b + 2U, b + 3U});
}

float computeFitDistance(const NoiseTerrainState& st) {
    const float fovRad = kFovDegrees * (kPi / 180.0F);
    const float tanY = std::tan(fovRad * 0.5F);
    const float tanX = tanY * std::clamp(st.viewportAspect, 0.35F, 6.0F);

    // 包围球中心与半径（含裙底与外圈对角线），保证任意 yaw/pitch 下整块地形都不出安全框。
    const float halfY = (kPeakY - kBottomY) * 0.5F;
    const float halfDiag = kHalfExtent * std::sqrt(2.0F);
    const float radius = std::sqrt(halfDiag * halfDiag + halfY * halfY) * 1.015F;

    const float halfNdcX = 0.84F;  // 左右各留约 8% 呼吸边距
    const float halfNdcY = std::clamp(1.0F - st.safeTopFrac - st.safeBottomFrac, 0.28F, 0.94F);
    const float tx = tanX * halfNdcX;
    const float ty = tanY * halfNdcY;
    const float dX = radius * std::sqrt(1.0F + 1.0F / (tx * tx));
    const float dY = radius * std::sqrt(1.0F + 1.0F / (ty * ty));
    return std::max(dX, dY);
}

void updateCameraAndMotes(NoiseTerrainState& st, NoiseTerrain3DScene& scene) {
    const float centerY = (kBottomY + kPeakY) * 0.5F;
    const float d = computeFitDistance(st) * st.currentZoom;
    const float cosPitch = std::cos(st.currentPitch);
    const float eye0x = std::sin(st.currentYaw) * cosPitch * d;
    const float eye0y = centerY + std::sin(st.currentPitch) * d;
    const float eye0z = std::cos(st.currentYaw) * cosPitch * d;

    // 未偏移光轴的前向 / 右向 / 上向基向量
    float fx = -eye0x;
    float fy = centerY - eye0y;
    float fz = -eye0z;
    const float rawFLen = std::sqrt(fx * fx + fy * fy + fz * fz);
    const float fLen = rawFLen > 1e-6F ? rawFLen : 1.0F;
    fx /= fLen; fy /= fLen; fz /= fLen;
    // right = normalize(f x worldUp), worldUp = (0,1,0)
    float rx = -fz;
    float rz = fx;
    const float rawRLen = std::sqrt(rx * rx + rz * rz);
    const float rLen = rawRLen > 1e-6F ? rawRLen : 1.0F;
    rx /= rLen; rz /= rLen;
    // up = right x f
    const float ux = 0.0F * fz - rz * fy;
    const float uy = rz * fx - rx * fz;
    const float uz = rx * fy - 0.0F * fx;

    // 将目标球心投影到安全框竖向中心 yCenterNdc = safeBottomFrac - safeTopFrac
    const float yCenterNdc = st.safeBottomFrac - st.safeTopFrac;
    const float shift = yCenterNdc * d * std::tan(kFovDegrees * (kPi / 180.0F) * 0.5F);

    scene.cameraTarget = {-ux * shift, centerY - uy * shift, -uz * shift};
    scene.cameraPos = {eye0x - ux * shift, eye0y - uy * shift, eye0z - uz * shift};

    scene.moteCount = static_cast<std::uint32_t>(st.moteSeeds.size());
    for (std::size_t i = 0; i < st.moteSeeds.size(); ++i) {
        const auto& s = st.moteSeeds[i];
        const float angle = s.angle + scene.time * s.angularSpeed;
        auto& m = scene.motes[i];
        m.x = std::cos(angle) * s.radius;
        m.z = std::sin(angle) * s.radius;
        m.y = s.height + std::sin(scene.time * 0.8F + s.bobPhase) * 0.12F;
        m.size = s.size;
        m.alpha = s.alpha;
    }
}

void applyInitialState(NoiseTerrainState& st, NoiseTerrain3DScene& scene) {
    for (int row = 0; row < kN; ++row) {
        for (int col = 0; col < kN; ++col) {
            const float u = static_cast<float>(col) / static_cast<float>(kN - 1);
            const float v = static_cast<float>(row) / static_cast<float>(kN - 1);
            const float wave = 0.5F + 0.22F * std::sin(u * 9.4F + 0.8F) * std::cos(v * 8.1F - 0.5F)
                + 0.12F * std::sin((u + v) * 17.0F);
            st.toHeights[static_cast<std::size_t>(row * kN + col)] = std::clamp(wave, 0.0F, 1.0F);
        }
    }
    st.fromHeights = st.toHeights;
    st.currentHeights = st.toHeights;

    scene.vertices.assign(kCellCount, NoiseTerrainVertex{});
    rebuildTopMesh(st, scene);
    buildSkirtAndIndices(scene);

    for (std::size_t i = 0; i < st.moteSeeds.size(); ++i) {
        auto& s = st.moteSeeds[i];
        s.radius = 0.65F + hash01(static_cast<std::uint32_t>(i * 11U + 3U)) * 2.3F;
        s.angle = hash01(static_cast<std::uint32_t>(i * 11U + 4U)) * kPi * 2.0F;
        s.height = 0.15F + hash01(static_cast<std::uint32_t>(i * 11U + 5U)) * 1.95F;
        s.angularSpeed = (hash01(static_cast<std::uint32_t>(i * 11U + 6U)) - 0.5F) * 0.12F;
        s.bobPhase = hash01(static_cast<std::uint32_t>(i * 11U + 7U)) * kPi * 2.0F;
        s.size = 0.04F + hash01(static_cast<std::uint32_t>(i * 11U + 8U)) * 0.04F;
        s.alpha = 0.15F + hash01(static_cast<std::uint32_t>(i * 11U + 9U)) * 0.22F;
    }

    updateCameraAndMotes(st, scene);
    scene.geometryRevision += 1;
}

void wakeForFrame(EngineContext& context, NoiseTerrainState& st) {
    st.idleGraceFrames = kSettleIdleFrames;
    if (!st.paused) context.idle = false;
}

class NoiseTerrainScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.audioEnabled = false;
        context.supportsIdle = true;
        context.maxFps = 60.0F;  // 仅启动读取一次，postPhysics 内不再误导性修改
        context.idle = false;

        auto& registry = context.registry();
        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        cam.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        cam.additiveBlending = false;
        cam.bloomStrength = 0.0F;
        cam.toneMappingExposure = 0.0F;

        const Entity sceneEntity = registry.create();
        auto& scene = registry.add<NoiseTerrain3DScene>(sceneEntity);
        scene.fovDegrees = kFovDegrees;
        scene.cameraTarget = {0.0F, (kBottomY + kPeakY) * 0.5F, 0.0F};
        auto& st = registry.add<NoiseTerrainState>(sceneEntity);
        applyInitialState(st, scene);

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<NoiseTerrainState>();
            auto& scenes = ctx.registry().pool<NoiseTerrain3DScene>();
            if (states.empty() || scenes.empty()) return;
            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) {
                ctx.idle = true;
                return;
            }

            const float step = std::min(dt, 0.05F);
            bool geometryChanged = false;

            if (st.morphing) {
                st.morphElapsed = std::min(kMorphDuration, st.morphElapsed + step);
                const float t = st.morphElapsed / kMorphDuration;
                const float eased = 1.0F - std::pow(1.0F - t, 3.0F);
                for (std::size_t i = 0; i < kCellCount; ++i) {
                    st.currentHeights[i] = st.fromHeights[i] + (st.toHeights[i] - st.fromHeights[i]) * eased;
                }
                st.morphing = st.morphElapsed < kMorphDuration;
                geometryChanged = true;
            }

            const float camT = 1.0F - std::exp(-step * 15.0F);
            const float dyaw = st.targetYaw - st.currentYaw;
            const float dpitch = st.targetPitch - st.currentPitch;
            const float dzoom = st.targetZoom - st.currentZoom;
            st.currentYaw += dyaw * camT;
            st.currentPitch += dpitch * camT;
            st.currentZoom += dzoom * camT;
            const bool cameraSmoothing = std::abs(dyaw) > 0.0005F
                || std::abs(dpitch) > 0.0005F || std::abs(dzoom) > 0.0008F;
            if (!cameraSmoothing) {
                st.currentYaw = st.targetYaw;
                st.currentPitch = st.targetPitch;
                st.currentZoom = st.targetZoom;
            }

            const float themeT = 1.0F - std::exp(-step * 7.0F);
            st.primary = mixRgb(st.primary, st.targetPrimary, themeT);
            st.secondary = mixRgb(st.secondary, st.targetSecondary, themeT);
            st.tertiary = mixRgb(st.tertiary, st.targetTertiary, themeT);
            st.surface = mixRgb(st.surface, st.targetSurface, themeT);
            st.onSurface = mixRgb(st.onSurface, st.targetOnSurface, themeT);
            st.isDark += (st.targetIsDark - st.isDark) * themeT;
            st.themeMoving = std::max({
                colorDiff(st.primary, st.targetPrimary),
                colorDiff(st.secondary, st.targetSecondary),
                colorDiff(st.tertiary, st.targetTertiary),
                colorDiff(st.surface, st.targetSurface),
                colorDiff(st.onSurface, st.targetOnSurface),
                std::abs(st.isDark - st.targetIsDark),
            }) > 0.002F;
            if (!st.themeMoving) {
                st.primary = st.targetPrimary;
                st.secondary = st.targetSecondary;
                st.tertiary = st.targetTertiary;
                st.surface = st.targetSurface;
                st.onSurface = st.targetOnSurface;
                st.isDark = st.targetIsDark;
            }

            const bool active = st.morphing || cameraSmoothing || st.themeMoving;
            if (active) scene.time += step;

            if (geometryChanged) rebuildTopMesh(st, scene);
            const Vec3 prevCam = scene.cameraPos;
            updateCameraAndMotes(st, scene);
            const bool viewportMoved = std::abs(scene.cameraPos.x - prevCam.x) > 1e-6F
                || std::abs(scene.cameraPos.y - prevCam.y) > 1e-6F
                || std::abs(scene.cameraPos.z - prevCam.z) > 1e-6F;

            if (geometryChanged) scene.geometryRevision += 1;

            scene.isDarkTheme = st.isDark;
            scene.primaryColor = {st.primary.r, st.primary.g, st.primary.b, 1.0F};
            scene.secondaryColor = {st.secondary.r, st.secondary.g, st.secondary.b, 1.0F};
            scene.tertiaryColor = {st.tertiary.r, st.tertiary.g, st.tertiary.b, 1.0F};
            scene.surfaceColor = {st.surface.r, st.surface.g, st.surface.b, 1.0F};
            scene.onSurfaceColor = {st.onSurface.r, st.onSurface.g, st.onSurface.b, 1.0F};

            // EngineAndroid 在每次 update 后必定执行一次 graph.execute + swap。
            // 收敛后先保持 2 个完整渲染帧不 idle，确保最终矩阵/网格已真正上屏，再进入 idle 睡眠。
            const bool frameActive = active || viewportMoved;
            if (frameActive) {
                st.idleGraceFrames = kSettleIdleFrames;
                ctx.idle = false;
            } else if (st.idleGraceFrames > 0) {
                st.idleGraceFrames -= 1;
                ctx.idle = false;
            } else {
                ctx.idle = true;
            }
        });
    }

    void onStart(EngineContext& context) override {
        (void)context;
    }

    void onCommand(EngineContext& context, const Command& command) override {
        auto& states = context.registry().pool<NoiseTerrainState>();
        if (states.empty()) return;
        auto& st = states.front();
        if (command.type == static_cast<std::uint32_t>(CommonCommand::Pause)) {
            st.paused = true;
            context.idle = true;
        } else if (command.type == static_cast<std::uint32_t>(CommonCommand::Resume)) {
            st.paused = false;
            wakeForFrame(context, st);
        }
    }

    void onDetach(EngineContext& context) override {
        (void)context;
    }

    void onPayload(EngineContext& context, std::uint32_t type, const std::uint8_t* data, std::size_t size) override {
        auto& states = context.registry().pool<NoiseTerrainState>();
        auto& scenes = context.registry().pool<NoiseTerrain3DScene>();
        if (states.empty() || scenes.empty() || !data) return;
        auto& st = states.front();

        switch (static_cast<NoiseTerrainCommand>(type)) {
            case NoiseTerrainCommand::UploadHeights: {
                if (size < 8) return;
                std::int32_t dims[2]{};
                std::memcpy(dims, data, sizeof(dims));
                if (dims[0] != kN || dims[1] != kN) return;
                if (size < 8 + kCellCount) return;
                for (std::size_t i = 0; i < kCellCount; ++i) {
                    st.fromHeights[i] = st.currentHeights[i];
                    st.toHeights[i] = static_cast<float>(data[8 + i]) / 255.0F;
                }
                st.morphElapsed = 0.0F;
                st.morphing = true;
                wakeForFrame(context, st);
                break;
            }
            case NoiseTerrainCommand::SetCamera: {
                if (size < 12) return;
                float v[3]{};
                std::memcpy(v, data, sizeof(v));
                for (float f : v) {
                    if (!std::isfinite(f)) return;
                }
                st.targetYaw = v[0];
                st.targetPitch = std::clamp(v[1], 0.20F, 1.32F);
                st.targetZoom = std::clamp(v[2], 0.70F, 1.75F);
                wakeForFrame(context, st);
                break;
            }
            case NoiseTerrainCommand::SetTheme: {
                if (size < 64) return;
                float v[16]{};
                std::memcpy(v, data, sizeof(v));
                for (float f : v) {
                    if (!std::isfinite(f)) return;
                }
                st.targetPrimary = {v[0], v[1], v[2]};
                st.targetSecondary = {v[3], v[4], v[5]};
                st.targetTertiary = {v[6], v[7], v[8]};
                st.targetSurface = {v[9], v[10], v[11]};
                st.targetOnSurface = {v[12], v[13], v[14]};
                st.targetIsDark = std::clamp(v[15], 0.0F, 1.0F);
                st.themeMoving = true;
                if (!st.themeInitialized) {
                    st.primary = st.targetPrimary;
                    st.secondary = st.targetSecondary;
                    st.tertiary = st.targetTertiary;
                    st.surface = st.targetSurface;
                    st.onSurface = st.targetOnSurface;
                    st.isDark = st.targetIsDark;
                    st.themeMoving = false;
                    st.themeInitialized = true;
                }
                wakeForFrame(context, st);
                break;
            }
            case NoiseTerrainCommand::SetViewport: {
                if (size < 12) return;
                float v[3]{};
                std::memcpy(v, data, sizeof(v));
                for (float f : v) {
                    if (!std::isfinite(f)) return;
                }
                if (v[0] <= 0.1F || v[0] > 10.0F) return;
                st.viewportAspect = v[0];
                st.safeTopFrac = std::clamp(v[1], 0.0F, 0.38F);
                st.safeBottomFrac = std::clamp(v[2], 0.0F, 0.38F);
                if (st.safeTopFrac + st.safeBottomFrac > 0.68F) {
                    const float scale = 0.68F / (st.safeTopFrac + st.safeBottomFrac);
                    st.safeTopFrac *= scale;
                    st.safeBottomFrac *= scale;
                }
                wakeForFrame(context, st);
                break;
            }
            default:
                break;
        }
    }
};

const bool kNoiseTerrainRegistered = GameRegistry::registerGame("noise_terrain_stage", [] {
    return std::make_unique<NoiseTerrainScene>();
});

}  // namespace
}  // namespace onebox::noisegeneration
