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

namespace onebox {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr float kRippleLife = 0.9F;

enum class TileStageCommand : std::uint32_t {
    SetConfig = 256,        // int32[3] + float[5] = 32 bytes
    SetPalette = 257,       // float[22] = 88 bytes
    SetTiles = 258,         // int32[1] count + count * TileWire(128B)
    TriggerRipple = 259,    // float[7] = 28 bytes
    SpawnParticles = 260,   // float[9] + int32[1] = 40 bytes
    SetAtlas = 261,         // int32[4] + width*height*4 bytes
    TriggerImpulse = 262,   // float[3] = 12 bytes
    ClearFx = 263,          // 0 bytes
};

struct TileWire {
    float fromU, fromV, toU, toV;
    float sizeU, sizeV, fromElevation, toElevation;
    float fromScale, toScale, cornerRadius, glow;
    float specular, glyphIndex, delaySec, durationSec;
    float flipFrom, flipTo, alpha, easeMode;
    float fillR, fillG, fillB, fillA;
    float accentR, accentG, accentB, accentA;
    float glyphR, glyphG, glyphB, glyphA;
};
static_assert(sizeof(TileWire) == 128, "TileWire must be 32 floats = 128 bytes");

struct TileAnimSlot {
    TileWire wire{};
    float elapsed = 0.0F;
};

struct TileStageState {
    bool paused = false;
    float time = 0.0F;
    float idleTimer = 1.2F;
    std::uint32_t rngState = 0x8F3A2C19U;

    std::vector<TileAnimSlot> animTiles;
    int nextRippleSlot = 0;
    std::size_t particleCursor = 0;

    float impTiltX = 0.0F;
    float impTiltZ = 0.0F;
    float impVelX = 0.0F;
    float impVelZ = 0.0F;
    float shakeEnergy = 0.0F;

    float nextRandUnit() {
        rngState ^= rngState << 13;
        rngState ^= rngState >> 17;
        rngState ^= rngState << 5;
        return static_cast<float>(rngState & 0xFFFFU) / 65535.0F;
    }
};

float easeOutCubic(float t) {
    const float inv = 1.0F - t;
    return 1.0F - inv * inv * inv;
}

float easeOutBack(float t) {
    constexpr float c1 = 1.70158F;
    constexpr float c3 = c1 + 1.0F;
    const float u = t - 1.0F;
    return 1.0F + c3 * u * u * u + c1 * u * u;
}

float lerp(float a, float b, float t) {
    return a + (b - a) * t;
}

void applyTileWire(const TileWire& w, float elapsed, TileStageTile3D& out) {
    const float delay = std::max(w.delaySec, 0.0F);
    const float duration = std::max(w.durationSec, 0.0F);
    const float t = duration > 0.001F
        ? std::clamp((elapsed - delay) / duration, 0.0F, 1.0F)
        : 1.0F;
    const bool spring = w.easeMode >= 0.5F;
    const float ePos = spring ? easeOutBack(t) : easeOutCubic(t);
    const float eClean = easeOutCubic(t);

    out.u = lerp(w.fromU, w.toU, ePos);
    out.v = lerp(w.fromV, w.toV, ePos);
    out.sizeU = w.sizeU;
    out.sizeV = w.sizeV;
    out.elevation = lerp(w.fromElevation, w.toElevation, eClean);

    float scale = lerp(w.fromScale, w.toScale, ePos);
    if (spring && t > 0.0F && t < 1.0F) {
        // Spec pop-pulse accent: 1 + sin(t*pi) * 0.14 * (1 - t)
        scale *= 1.0F + std::sin(t * kPi) * 0.14F * (1.0F - t);
    }
    out.scale = std::max(scale, 0.0F);
    out.cornerRadius = w.cornerRadius;
    out.glow = w.glow;
    out.specular = w.specular;
    out.glyphIndex = w.glyphIndex;
    out.flipAngle = lerp(w.flipFrom, w.flipTo, eClean);
    out.alpha = w.alpha;

    out.fillColor = {w.fillR, w.fillG, w.fillB, w.fillA};
    out.accentColor = {w.accentR, w.accentG, w.accentB, w.accentA};
    out.glyphTint = {w.glyphR, w.glyphG, w.glyphB, w.glyphA};
}

class TileStageGame final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.audioEnabled = false;  // Kotlin ProceduralGameAudio owns audio cleanly
        context.supportsIdle = true;
        context.maxFps = 0.0F;         // SwappyGL 120Hz while active, 0% GPU when idle

        auto& registry = context.registry();
        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        cam.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        cam.bloomStrength = 0.0F;
        cam.toneMappingExposure = 0.0F;
        cam.additiveBlending = false;

        const Entity sceneEntity = registry.create();
        registry.add<TileStage3DScene>(sceneEntity);
        registry.add<TileStageState>(sceneEntity);

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<TileStageState>();
            auto& scenes = ctx.registry().pool<TileStage3DScene>();
            if (states.empty() || scenes.empty()) return;

            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) {
                ctx.idle = true;
                return;
            }

            st.time += dt;
            scene.time = st.time;
            bool animating = false;

            // 1. Per-tile slide / pop / elevation / flip interpolation
            const std::size_t tileCount = std::min(st.animTiles.size(), scene.tiles.size());
            for (std::size_t i = 0; i < tileCount; ++i) {
                auto& slot = st.animTiles[i];
                slot.elapsed += dt;
                const float duration = std::max(slot.wire.durationSec, 0.0F);
                const float endTime = std::max(slot.wire.delaySec, 0.0F) + duration;
                if (duration > 0.001F && slot.elapsed < endTime) animating = true;
                applyTileWire(slot.wire, slot.elapsed, scene.tiles[i]);
            }

            // 2. Caustic shockwave ripples
            for (auto& rip : scene.ripples) {
                if (rip.ageSeconds >= 0.0F) {
                    rip.ageSeconds += dt;
                    if (rip.ageSeconds > kRippleLife) {
                        rip.ageSeconds = -1.0F;
                    } else {
                        animating = true;
                    }
                }
            }

            // 3. Spark / ember particles with gravity, drag and soft tray bounce
            if (!scene.particles.empty()) {
                const float dragXZ = std::exp(-2.3F * dt);
                const float dragY = std::exp(-0.9F * dt);
                for (auto& p : scene.particles) {
                    p.life += dt;
                    p.vy -= 3.6F * dt;
                    p.vx *= dragXZ;
                    p.vz *= dragXZ;
                    p.vy *= dragY;
                    p.x += p.vx * dt;
                    p.y += p.vy * dt;
                    p.z += p.vz * dt;
                    if (p.y < 0.002F && p.vy < 0.0F) {
                        p.y = 0.002F;
                        p.vy = -p.vy * 0.32F;
                        p.vx *= 0.72F;
                        p.vz *= 0.72F;
                    }
                }
                scene.particles.erase(
                    std::remove_if(scene.particles.begin(), scene.particles.end(), [](const TileStageParticle3D& p) {
                        return p.life >= p.maxLife;
                    }),
                    scene.particles.end()
                );
                if (!scene.particles.empty()) animating = true;
            }

            // 4. Spring-damped board inertia tilt + camera shake impulse
            const float stiffness = 145.0F;
            const float damping = 12.5F;
            st.impVelX += (-stiffness * st.impTiltX - damping * st.impVelX) * dt;
            st.impVelZ += (-stiffness * st.impTiltZ - damping * st.impVelZ) * dt;
            st.impTiltX = std::clamp(st.impTiltX + st.impVelX * dt, -0.24F, 0.24F);
            st.impTiltZ = std::clamp(st.impTiltZ + st.impVelZ * dt, -0.24F, 0.24F);
            st.shakeEnergy *= std::exp(-11.0F * dt);

            if (std::abs(st.impTiltX) < 1e-4F && std::abs(st.impVelX) < 1e-4F &&
                std::abs(st.impTiltZ) < 1e-4F && std::abs(st.impVelZ) < 1e-4F && st.shakeEnergy < 1e-4F) {
                st.impTiltX = st.impTiltZ = st.impVelX = st.impVelZ = st.shakeEnergy = 0.0F;
            } else {
                animating = true;
            }
            scene.impulseTiltX = st.impTiltX;
            scene.impulseTiltZ = st.impTiltZ;
            scene.shakeX = std::sin(st.time * 61.0F) * st.shakeEnergy;
            scene.shakeZ = std::cos(st.time * 53.0F) * st.shakeEnergy;

            if (animating) {
                st.idleTimer = std::max(st.idleTimer, 0.12F);
            } else {
                st.idleTimer = std::max(0.0F, st.idleTimer - dt);
            }
            ctx.idle = (st.idleTimer <= 0.0F);
        });
    }

    void onStart(EngineContext&) override {}
    void onDetach(EngineContext&) override {}

    void onCommand(EngineContext& context, const Command& command) override {
        auto& states = context.registry().pool<TileStageState>();
        if (states.empty()) return;
        auto& st = states.front();
        switch (static_cast<CommonCommand>(command.type)) {
            case CommonCommand::Pause:
                st.paused = true;
                context.idle = true;
                break;
            case CommonCommand::Resume:
                st.paused = false;
                st.idleTimer = std::max(st.idleTimer, 0.5F);
                context.idle = false;
                break;
            default:
                break;
        }
    }

    void onPayload(
        EngineContext& context,
        std::uint32_t type,
        const std::uint8_t* data,
        std::size_t size
    ) override {
        auto& states = context.registry().pool<TileStageState>();
        auto& scenes = context.registry().pool<TileStage3DScene>();
        if (states.empty() || scenes.empty()) return;
        auto& st = states.front();
        auto& scene = scenes.front();

        auto wake = [&](float seconds) {
            st.idleTimer = std::max(st.idleTimer, seconds);
            context.idle = false;
        };

        switch (static_cast<TileStageCommand>(type)) {
            case TileStageCommand::SetConfig: {
                // int32[3] (cols, rows, trayStyle) + float[5] (boardAspect, tiltRad, yawRad, trayPadding, trayCornerRadius)
                if (size < 32) return;
                std::int32_t ints[3]{};
                float f[5]{};
                std::memcpy(ints, data, sizeof(ints));
                std::memcpy(f, data + 12, sizeof(f));
                scene.cols = std::clamp(ints[0], 1, 64);
                scene.rows = std::clamp(ints[1], 1, 64);
                scene.trayStyle = std::clamp(ints[2], 0, 1);
                scene.boardAspect = std::isfinite(f[0]) && f[0] > 0.01F ? f[0] : 1.0F;
                scene.tiltRad = std::isfinite(f[1]) ? f[1] : 0.08F;
                scene.yawRad = std::isfinite(f[2]) ? f[2] : 0.0F;
                scene.trayPadding = std::isfinite(f[3]) ? std::clamp(f[3], 0.0F, 0.25F) : 0.045F;
                scene.trayCornerRadius = std::isfinite(f[4]) ? std::clamp(f[4], 0.01F, 0.6F) : 0.09F;
                wake(0.25F);
                break;
            }
            case TileStageCommand::SetPalette: {
                // float[22]: 5 RGBA + isDarkTheme + isGlassTheme = 88 bytes
                if (size < 88) return;
                float f[22]{};
                std::memcpy(f, data, sizeof(f));
                auto colorAt = [&](int i) -> std::array<float, 4> {
                    return {f[i], f[i + 1], f[i + 2], f[i + 3]};
                };
                scene.trayColor = colorAt(0);
                scene.trayBorderColor = colorAt(4);
                scene.slotColor = colorAt(8);
                scene.gridLineColor = colorAt(12);
                scene.accentColor = colorAt(16);
                scene.isDarkTheme = f[20];
                scene.isGlassTheme = f[21];
                wake(0.35F);
                break;
            }
            case TileStageCommand::SetTiles: {
                if (size < 4) return;
                std::int32_t count = 0;
                std::memcpy(&count, data, 4);
                count = std::clamp(count, 0, static_cast<std::int32_t>(TileStage3DScene::kMaxTiles));
                const std::size_t bytesNeeded = 4U + static_cast<std::size_t>(count) * sizeof(TileWire);
                if (size < bytesNeeded) return;

                st.animTiles.resize(static_cast<std::size_t>(count));
                scene.tiles.resize(static_cast<std::size_t>(count));
                float maxDelay = 0.0F;
                float maxDuration = 0.0F;
                for (std::int32_t i = 0; i < count; ++i) {
                    auto& slot = st.animTiles[static_cast<std::size_t>(i)];
                    std::memcpy(&slot.wire, data + 4 + static_cast<std::size_t>(i) * sizeof(TileWire), sizeof(TileWire));
                    if (slot.wire.durationSec > 0.001F) {
                        slot.elapsed = 0.0F;
                        maxDelay = std::max(maxDelay, slot.wire.delaySec);
                        maxDuration = std::max(maxDuration, slot.wire.durationSec);
                    } else {
                        slot.elapsed = std::max(slot.wire.delaySec, 0.0F) + 1.0F;
                    }
                    applyTileWire(slot.wire, slot.elapsed, scene.tiles[static_cast<std::size_t>(i)]);
                }
                wake(maxDelay + maxDuration + 0.15F);
                break;
            }
            case TileStageCommand::TriggerRipple: {
                // float[7] = u, v, maxRadius, r, g, b, a (28 bytes)
                if (size < 28) return;
                float f[7]{};
                std::memcpy(f, data, sizeof(f));
                auto& rip = scene.ripples[static_cast<std::size_t>(st.nextRippleSlot)];
                st.nextRippleSlot = (st.nextRippleSlot + 1) % static_cast<int>(TileStage3DScene::kMaxRipples);
                rip.u = f[0];
                rip.v = f[1];
                rip.maxRadius = std::max(f[2], 0.05F);
                rip.ageSeconds = 0.0F;
                rip.color = {f[3], f[4], f[5], f[6]};
                wake(kRippleLife + 0.15F);
                break;
            }
            case TileStageCommand::SpawnParticles: {
                // float[9] (u, v, elevation, speed, size, r, g, b, a) + int32[1] count (40 bytes)
                if (size < 40) return;
                float f[9]{};
                std::int32_t count = 1;
                std::memcpy(f, data, sizeof(f));
                std::memcpy(&count, data + 36, 4);
                count = std::clamp(count, 1, 48);

                const float u = f[0];
                const float v = f[1];
                const float elev = std::max(f[2], 0.01F);
                const float speed = std::max(f[3], 0.05F);
                const float sizeBase = std::max(f[4], 1.0F);
                const float wx = (u * 2.0F - 1.0F) * scene.boardAspect;
                const float wz = v * 2.0F - 1.0F;

                for (int i = 0; i < count; ++i) {
                    const float angle = st.nextRandUnit() * 2.0F * kPi;
                    const float spd = speed * (0.32F + 0.68F * st.nextRandUnit());
                    TileStageParticle3D p{};
                    p.x = wx;
                    p.y = elev;
                    p.z = wz;
                    p.vx = std::cos(angle) * spd;
                    p.vz = std::sin(angle) * spd;
                    p.vy = speed * (0.45F + 0.85F * st.nextRandUnit());
                    p.life = 0.0F;
                    p.maxLife = 0.45F + 0.40F * st.nextRandUnit();
                    p.size = sizeBase * (0.70F + 0.60F * st.nextRandUnit());
                    p.color = {f[5], f[6], f[7], f[8]};

                    if (scene.particles.size() < TileStage3DScene::kMaxParticles) {
                        scene.particles.push_back(p);
                    } else {
                        scene.particles[st.particleCursor % TileStage3DScene::kMaxParticles] = p;
                        st.particleCursor = (st.particleCursor + 1U) % TileStage3DScene::kMaxParticles;
                    }
                }
                wake(1.05F);
                break;
            }
            case TileStageCommand::SetAtlas: {
                if (size < 16) return;
                std::int32_t hdr[4]{};
                std::memcpy(hdr, data, sizeof(hdr));
                const int w = hdr[0];
                const int h = hdr[1];
                const int cols = std::max(1, hdr[2]);
                const int rows = std::max(1, hdr[3]);
                if (w <= 0 || h <= 0 || w > 4096 || h > 4096) return;
                const std::size_t expected = static_cast<std::size_t>(w) * static_cast<std::size_t>(h) * 4U;
                if (size < 16U + expected) return;
                scene.atlasWidth = w;
                scene.atlasHeight = h;
                scene.atlasCols = cols;
                scene.atlasRows = rows;
                scene.atlasRgba.assign(data + 16, data + 16 + expected);
                scene.atlasRevision += 1;
                wake(0.35F);
                break;
            }
            case TileStageCommand::TriggerImpulse: {
                // float[3] = tiltX, tiltZ, shakeStrength (12 bytes)
                if (size < 12) return;
                float f[3]{};
                std::memcpy(f, data, sizeof(f));
                st.impVelX += f[0] * 18.0F;
                st.impVelZ += f[1] * 18.0F;
                st.shakeEnergy = std::min(0.10F, st.shakeEnergy + std::max(f[2], 0.0F) * 0.045F);
                wake(0.85F);
                break;
            }
            case TileStageCommand::ClearFx: {
                for (auto& rip : scene.ripples) rip.ageSeconds = -1.0F;
                scene.particles.clear();
                st.impTiltX = st.impTiltZ = st.impVelX = st.impVelZ = st.shakeEnergy = 0.0F;
                scene.impulseTiltX = scene.impulseTiltZ = 0.0F;
                scene.shakeX = scene.shakeZ = 0.0F;
                st.nextRippleSlot = 0;
                st.particleCursor = 0;
                wake(0.12F);
                break;
            }
            default:
                break;
        }
    }
};

const bool kTileStageRegistered = GameRegistry::registerGame("tile_stage_3d", [] {
    return std::make_unique<TileStageGame>();
});

}  // namespace
}  // namespace onebox
