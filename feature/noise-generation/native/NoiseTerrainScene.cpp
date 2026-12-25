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
constexpr float kHeightScale = 1.78F;
constexpr float kDefaultYaw = 0.58F;
constexpr float kDefaultPitch = 0.66F;
constexpr float kDefaultDistance = 8.4F;
constexpr float kMorphDuration = 0.42F;

enum class NoiseTerrainCommand : std::uint32_t {
    UploadHeights = 256,   // int32 width, int32 height, uint8[w*h] normalized height
    SetCamera = 257,       // float[3]: yawRad, pitchRad, distance
    SetTheme = 258,        // float[16]: primary, secondary, tertiary, surface, onSurface RGB + isDark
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
    bool cameraMoving = true;
    float morphElapsed = kMorphDuration;

    float currentYaw = kDefaultYaw;
    float currentPitch = kDefaultPitch;
    float currentDistance = kDefaultDistance;
    float targetYaw = kDefaultYaw;
    float targetPitch = kDefaultPitch;
    float targetDistance = kDefaultDistance;

    std::array<float, kCellCount> fromHeights{};
    std::array<float, kCellCount> toHeights{};
    std::array<float, kCellCount> currentHeights{};
    std::array<float, kCellCount> worldHeights{};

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
    return smoothstep(0.0F, 0.15F, std::min(std::min(u, 1.0F - u), std::min(v, 1.0F - v)));
}

void rebuildTerrainMesh(NoiseTerrainState& st, NoiseTerrain3DScene& scene) {
    const float span = kHalfExtent * 2.0F;
    const float cellSize = span / static_cast<float>(kN - 1);

    for (int row = 0; row < kN; ++row) {
        for (int col = 0; col < kN; ++col) {
            const std::size_t idx = static_cast<std::size_t>(row * kN + col);
            const float h = std::clamp(st.currentHeights[idx], 0.0F, 1.0F);
            st.currentHeights[idx] = h;
            st.worldHeights[idx] = h * kHeightScale * edgeTaper(row, col);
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
            const float dx = (st.worldHeights[static_cast<std::size_t>(row * kN + right)]
                - st.worldHeights[static_cast<std::size_t>(row * kN + left)]) / (static_cast<float>(right - left) * cellSize);
            const float dz = (st.worldHeights[static_cast<std::size_t>(bottom * kN + col)]
                - st.worldHeights[static_cast<std::size_t>(top * kN + col)]) / (static_cast<float>(bottom - top) * cellSize);
            const float invLen = 1.0F / std::sqrt(dx * dx + 1.0F + dz * dz);

            auto& vertex = scene.vertices[idx];
            vertex.x = (u * 2.0F - 1.0F) * kHalfExtent;
            vertex.y = kBaseY + st.worldHeights[idx];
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

void buildIndices(NoiseTerrain3DScene& scene) {
    scene.indices.clear();
    scene.indices.reserve(static_cast<std::size_t>((kN - 1) * (kN - 1) * 6));
    for (int row = 0; row < kN - 1; ++row) {
        for (int col = 0; col < kN - 1; ++col) {
            const std::uint32_t i0 = static_cast<std::uint32_t>(row * kN + col);
            const std::uint32_t i1 = i0 + 1U;
            const std::uint32_t i2 = i0 + static_cast<std::uint32_t>(kN);
            const std::uint32_t i3 = i2 + 1U;
            scene.indices.insert(scene.indices.end(), {i0, i2, i1, i1, i2, i3});
        }
    }
}

void updateCameraAndMotes(NoiseTerrainState& st, NoiseTerrain3DScene& scene, float time) {
    const float horizontal = std::cos(st.currentPitch) * st.currentDistance;
    scene.cameraTarget = {0.0F, 0.04F, 0.0F};
    scene.cameraPos = {
        std::sin(st.currentYaw) * horizontal,
        scene.cameraTarget.y + std::sin(st.currentPitch) * st.currentDistance,
        std::cos(st.currentYaw) * horizontal,
    };

    scene.moteCount = static_cast<std::uint32_t>(st.moteSeeds.size());
    for (std::size_t i = 0; i < st.moteSeeds.size(); ++i) {
        const auto& s = st.moteSeeds[i];
        const float angle = s.angle + time * s.angularSpeed;
        auto& m = scene.motes[i];
        m.x = std::cos(angle) * s.radius;
        m.z = std::sin(angle) * s.radius;
        m.y = s.height + std::sin(time * 0.8F + s.bobPhase) * 0.14F;
        m.size = s.size;
        m.alpha = s.alpha;
    }
}

void applyInitialState(NoiseTerrainState& st, NoiseTerrain3DScene& scene) {
    for (int row = 0; row < kN; ++row) {
        for (int col = 0; col < kN; ++col) {
            const float u = static_cast<float>(col) / static_cast<float>(kN - 1);
            const float v = static_cast<float>(row) / static_cast<float>(kN - 1);
            const float wave = 0.5F + 0.24F * std::sin(u * 7.2F + 0.8F) * std::cos(v * 6.1F - 0.5F)
                + 0.14F * std::sin((u + v) * 13.0F);
            st.toHeights[static_cast<std::size_t>(row * kN + col)] = std::clamp(wave, 0.0F, 1.0F);
        }
    }
    st.fromHeights = st.toHeights;
    st.currentHeights = st.toHeights;

    for (std::size_t i = 0; i < st.moteSeeds.size(); ++i) {
        auto& s = st.moteSeeds[i];
        s.radius = 0.65F + hash01(static_cast<std::uint32_t>(i * 11U + 3U)) * 2.35F;
        s.angle = hash01(static_cast<std::uint32_t>(i * 11U + 4U)) * kPi * 2.0F;
        s.height = 0.15F + hash01(static_cast<std::uint32_t>(i * 11U + 5U)) * 2.25F;
        s.angularSpeed = (hash01(static_cast<std::uint32_t>(i * 11U + 6U)) - 0.5F) * 0.12F;
        s.bobPhase = hash01(static_cast<std::uint32_t>(i * 11U + 7U)) * kPi * 2.0F;
        s.size = 0.042F + hash01(static_cast<std::uint32_t>(i * 11U + 8U)) * 0.042F;
        s.alpha = 0.16F + hash01(static_cast<std::uint32_t>(i * 11U + 9U)) * 0.24F;
    }

    scene.vertices.resize(kCellCount);
    rebuildTerrainMesh(st, scene);
    buildIndices(scene);
    updateCameraAndMotes(st, scene, 0.0F);
    scene.geometryRevision += 1;
}

class NoiseTerrainScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.audioEnabled = false;
        context.supportsIdle = true;
        context.maxFps = 60.0F;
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
            const float ddist = st.targetDistance - st.currentDistance;
            st.currentYaw += dyaw * camT;
            st.currentPitch += dpitch * camT;
            st.currentDistance += ddist * camT;
            st.cameraMoving = std::abs(dyaw) > 0.0008F || std::abs(dpitch) > 0.0008F || std::abs(ddist) > 0.0015F;
            if (!st.cameraMoving) {
                st.currentYaw = st.targetYaw;
                st.currentPitch = st.targetPitch;
                st.currentDistance = st.targetDistance;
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

            const bool active = st.morphing || st.cameraMoving || st.themeMoving;
            if (active) scene.time += step;
            if (geometryChanged) {
                rebuildTerrainMesh(st, scene);
                scene.geometryRevision += 1;
            }
            updateCameraAndMotes(st, scene, scene.time);

            scene.isDarkTheme = st.isDark;
            scene.primaryColor = {st.primary.r, st.primary.g, st.primary.b, 1.0F};
            scene.secondaryColor = {st.secondary.r, st.secondary.g, st.secondary.b, 1.0F};
            scene.tertiaryColor = {st.tertiary.r, st.tertiary.g, st.tertiary.b, 1.0F};
            scene.surfaceColor = {st.surface.r, st.surface.g, st.surface.b, 1.0F};
            scene.onSurfaceColor = {st.onSurface.r, st.onSurface.g, st.onSurface.b, 1.0F};

            ctx.maxFps = active ? 60.0F : 30.0F;
            if (!active) ctx.idle = true;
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
            if (!st.morphing && !st.cameraMoving && !st.themeMoving) {
                context.idle = true;
            } else {
                context.idle = false;
            }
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
        auto& scene = scenes.front();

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
                scene.geometryRevision += 1;
                if (!st.paused) context.idle = false;
                break;
            }
            case NoiseTerrainCommand::SetCamera: {
                if (size < 12) return;
                float v[3]{};
                std::memcpy(v, data, sizeof(v));
                st.targetYaw = v[0];
                st.targetPitch = std::clamp(v[1], 0.20F, 1.32F);
                st.targetDistance = std::clamp(v[2], 4.2F, 12.0F);
                if (!st.paused) context.idle = false;
                break;
            }
            case NoiseTerrainCommand::SetTheme: {
                if (size < 64) return;
                float v[16]{};
                std::memcpy(v, data, sizeof(v));
                st.targetPrimary = {v[0], v[1], v[2]};
                st.targetSecondary = {v[3], v[4], v[5]};
                st.targetTertiary = {v[6], v[7], v[8]};
                st.targetSurface = {v[9], v[10], v[11]};
                st.targetOnSurface = {v[12], v[13], v[14]};
                st.targetIsDark = v[15];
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
                if (!st.paused) context.idle = false;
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
