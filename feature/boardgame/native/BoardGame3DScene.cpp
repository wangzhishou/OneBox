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

namespace onebox::boardgame {
namespace {

enum class BoardCommand : std::uint32_t {
    // int32[4]: gameKind, gridCols, gridRows, flipped; float[4]: boardAspect, targetTiltRad, targetYawRad, depthFactor
    SetBoardConfig = 256,
    // float[59..71]: 14 RGBA colors (56 floats) + isDark + woodGrainStrength + isGlassTheme [+ 3 theme RGBA colors (12 floats)]
    SetPalette = 257,
    // int32[1] count + count * PieceWire(40 bytes)
    SetPieces = 258,
    // float[5]: winning(active,u0,v0,u1,v1)
    SetWinningLine = 259,
    // float[4]: u, v, isAlert, playAudio (0/1); int32[1]: soundProfile (0=wood, 1=stone, 2=capture, 3=check)
    TriggerImpact = 260,
    // int32[4]: width, height, cols, rows + raw RGBA bytes
    SetAtlas = 261,
    // float[4]: fromU, fromV, toU, toV; int32[1]: targetIndex (in pieces list)
    TriggerMoveGlide = 262,
};

struct PieceWire {
    float u;
    float v;
    float lift;
    float scale;
    float radius;
    std::int32_t side;
    std::int32_t glyphIndex;
    float alpha;
    float selected;
    float isLastMove;
};

struct BoardGameState {
    bool paused = false;
    float time = 0.0F;
    float idleTimer = 1.4F;
    std::uint32_t rngState = 0x9E3779B9U;

    float targetTiltRad = 0.055F;
    float targetYawRad = 0.0F;
    bool configInitialized = false;

    // 抛物线走子动画状态
    bool glideActive = false;
    float glideProgress = 1.0F;
    float glideFromU = 0.5F;
    float glideFromV = 0.5F;
    float glideToU = 0.5F;
    float glideToV = 0.5F;
    int glidePieceIndex = -1;

    int nextRippleSlot = 0;
    int hapticSeq = 0;

    float nextRandUnit() {
        rngState ^= rngState << 13;
        rngState ^= rngState >> 17;
        rngState ^= rngState << 5;
        return static_cast<float>(rngState & 0xFFFFU) / 65535.0F;
    }
};

void emitImpactAudio(EngineContext& ctx, BoardGameState& st, int soundProfile) {
    // 极克制物理建模木/石击声：2-3 组短促共鸣模态 + ±4% 自然频偏，零机械复读感
    const float jitter = 0.96F + 0.08F * st.nextRandUnit();
    auto& q = ctx.audioEvents();
    if (soundProfile == 1) {
        // 围棋/五子棋：清脆云子/蛤石落本榧“啪嗒”共鸣
        q.push({920.0F * jitter, 0.24F, 0.042F});
        q.push({2380.0F * jitter, 0.16F, 0.022F});
        q.push({310.0F * jitter, 0.12F, 0.055F});
    } else if (soundProfile == 2) {
        // 吃子：浑厚双木撞击
        q.push({420.0F * jitter, 0.30F, 0.068F});
        q.push({1180.0F * jitter, 0.18F, 0.032F});
        q.push({195.0F * jitter, 0.20F, 0.082F});
    } else if (soundProfile == 3) {
        // 将军：沉稳铜磬低鸣
        q.push({528.0F, 0.22F, 0.22F});
        q.push({792.0F, 0.12F, 0.18F});
    } else {
        // 象棋/国际象棋：温润实木落盘“笃”声
        q.push({540.0F * jitter, 0.26F, 0.055F});
        q.push({1420.0F * jitter, 0.14F, 0.024F});
        q.push({240.0F * jitter, 0.16F, 0.065F});
    }
}

class BoardGame3DGame final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.audioEnabled = true;
        context.supportsIdle = true;
        context.maxFps = 0.0F; // SwappyGL 120Hz when active, 0% GPU when idle!
        auto& registry = context.registry();

        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        cam.clearColor = {0.0F, 0.0F, 0.0F, 0.0F};
        // Bypass Reinhard tone-mapping compression so sunlit wood, ivory, and lacquer stay luminous & true-color
        cam.bloomStrength = 0.0F;
        cam.toneMappingExposure = 0.0F;

        const Entity sceneEntity = registry.create();
        registry.add<BoardGame3DScene>(sceneEntity);
        registry.add<BoardGameState>(sceneEntity);

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<BoardGameState>();
            auto& scenes = ctx.registry().pool<BoardGame3DScene>();
            if (states.empty() || scenes.empty()) return;

            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) {
                ctx.idle = true;
                return;
            }

            st.time += dt;
            scene.time = st.time;

            // 1. 相机倾角由 Kotlin 侧 animateFloatAsState 逐帧驱动，与 Compose 覆盖层投影 100% 帧级对齐
            bool animating = false;

            // 2. 抛物线走子插值
            if (st.glideActive) {
                st.glideProgress = std::min(1.0F, st.glideProgress + dt * 4.4F);
                const float t = st.glideProgress;
                const float eased = 1.0F - std::pow(1.0F - t, 3.0F);
                if (st.glidePieceIndex >= 0 &&
                    st.glidePieceIndex < static_cast<int>(scene.pieces.size())) {
                    auto& p = scene.pieces[static_cast<std::size_t>(st.glidePieceIndex)];
                    p.u = st.glideFromU + (st.glideToU - st.glideFromU) * eased;
                    p.v = st.glideFromV + (st.glideToV - st.glideFromV) * eased;
                    p.lift = 4.0F * t * (1.0F - t) * 0.20F;
                }
                if (st.glideProgress >= 1.0F) {
                    st.glideActive = false;
                    if (st.glidePieceIndex >= 0 &&
                        st.glidePieceIndex < static_cast<int>(scene.pieces.size())) {
                        scene.pieces[static_cast<std::size_t>(st.glidePieceIndex)].lift = 0.0F;
                    }
                } else {
                    animating = true;
                }
            }

            // 3. 声波涟漪推进
            for (auto& rip : scene.ripples) {
                if (rip.ageSeconds >= 0.0F) {
                    rip.ageSeconds += dt;
                    if (rip.ageSeconds > 0.95F) {
                        rip.ageSeconds = -1.0F;
                    } else {
                        animating = true;
                    }
                }
            }

            // 4. 自动休眠判定：无动效且计时归零即 0% GPU 休眠
            if (animating) {
                st.idleTimer = std::max(st.idleTimer, 0.35F);
            } else {
                st.idleTimer = std::max(0.0F, st.idleTimer - dt);
            }
            ctx.idle = (st.idleTimer <= 0.0F);
        });
    }

    void onStart(EngineContext&) override {}
    void onDetach(EngineContext&) override {}

    void onCommand(EngineContext& context, const Command& command) override {
        auto& states = context.registry().pool<BoardGameState>();
        if (states.empty()) return;
        auto& st = states.front();
        switch (static_cast<CommonCommand>(command.type)) {
            case CommonCommand::Pause:
                st.paused = true;
                context.idle = true;
                break;
            case CommonCommand::Resume:
                st.paused = false;
                st.idleTimer = 0.6F;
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
        auto& states = context.registry().pool<BoardGameState>();
        auto& scenes = context.registry().pool<BoardGame3DScene>();
        if (states.empty() || scenes.empty() || !data) return;
        auto& st = states.front();
        auto& scene = scenes.front();

        switch (static_cast<BoardCommand>(type)) {
            case BoardCommand::SetBoardConfig: {
                if (size < 28) return;
                std::int32_t ints[4]{};
                float floats[4]{0.0F, 0.0F, 0.0F, -1.0F};
                std::memcpy(ints, data, 16);
                std::memcpy(floats, data + 16, size >= 32 ? 16 : 12);
                scene.gameKind = std::clamp(ints[0], 0, 3);
                scene.gridCols = std::clamp(ints[1], 5, 19);
                scene.gridRows = std::clamp(ints[2], 5, 19);
                scene.flipped = ints[3] != 0 ? 1.0F : 0.0F;
                scene.boardAspect = std::clamp(floats[0], 0.65F, 1.5F);
                st.targetTiltRad = std::clamp(floats[1], 0.0F, 0.68F);
                st.targetYawRad = std::clamp(floats[2], -0.45F, 0.45F);
                scene.tiltRad = st.targetTiltRad;
                scene.yawRad = st.targetYawRad;
                scene.depthFactor = (floats[3] >= 0.0F)
                    ? std::clamp(floats[3], 0.0F, 1.0F)
                    : std::clamp(scene.tiltRad / 0.44F, 0.0F, 1.0F);
                st.configInitialized = true;
                st.idleTimer = 0.25F;
                context.idle = false;
                break;
            }
            case BoardCommand::SetPalette: {
                if (size < 59 * sizeof(float)) return;
                const auto* f = reinterpret_cast<const float*>(data);
                auto readColor = [&](int idx) -> std::array<float, 4> {
                    return {f[idx], f[idx + 1], f[idx + 2], f[idx + 3]};
                };
                scene.surfacePrimary = readColor(0);
                scene.surfaceSecondary = readColor(4);
                scene.frameOuter = readColor(8);
                scene.frameInnerBevel = readColor(12);
                scene.gridLine = readColor(16);
                scene.pieceLight = readColor(20);
                scene.pieceLightEdge = readColor(24);
                scene.pieceDark = readColor(28);
                scene.pieceDarkEdge = readColor(32);
                scene.redInk = readColor(36);
                scene.blackInk = readColor(40);
                scene.lastMoveAccent = readColor(44);
                scene.selectionAccent = readColor(48);
                scene.checkAccent = readColor(52);
                scene.isDarkTheme = f[56];
                scene.woodGrainStrength = f[57];
                scene.isGlassTheme = f[58];
                if (size >= 71 * sizeof(float)) {
                    scene.themePrimary = readColor(59);
                    scene.themeSurface = readColor(63);
                    scene.themeOnSurface = readColor(67);
                } else {
                    scene.themePrimary = scene.lastMoveAccent;
                    scene.themeSurface = scene.surfacePrimary;
                    scene.themeOnSurface = scene.gridLine;
                }
                st.idleTimer = 0.5F;
                context.idle = false;
                break;
            }
            case BoardCommand::SetPieces: {
                if (size < 4) return;
                std::int32_t count = 0;
                std::memcpy(&count, data, 4);
                count = std::clamp(count, 0, 400);
                if (size < 4 + static_cast<std::size_t>(count) * sizeof(PieceWire)) return;
                const auto* wire = reinterpret_cast<const PieceWire*>(data + 4);
                const std::size_t prevCount = scene.pieces.size();
                scene.pieces.resize(static_cast<std::size_t>(count));
                for (int i = 0; i < count; ++i) {
                    auto& dst = scene.pieces[static_cast<std::size_t>(i)];
                    dst.u = wire[i].u;
                    dst.v = wire[i].v;
                    dst.lift = wire[i].lift;
                    dst.scale = wire[i].scale;
                    dst.radius = wire[i].radius;
                    dst.side = wire[i].side;
                    dst.glyphIndex = wire[i].glyphIndex;
                    dst.alpha = wire[i].alpha;
                    dst.selected = wire[i].selected;
                    dst.isLastMove = wire[i].isLastMove;
                }
                // 防竞态：若滑行期间悔棋/快速落子改变了棋子总数或目标格不再匹配，立即中止旧滑行
                if (st.glideActive) {
                    const bool validIdx = st.glidePieceIndex >= 0 && st.glidePieceIndex < count;
                    const bool sameCount = prevCount == static_cast<std::size_t>(count);
                    const bool sameTarget = validIdx &&
                        std::fabs(scene.pieces[static_cast<std::size_t>(st.glidePieceIndex)].u - st.glideToU) < 0.002F &&
                        std::fabs(scene.pieces[static_cast<std::size_t>(st.glidePieceIndex)].v - st.glideToV) < 0.002F;
                    if (!validIdx || !sameCount || !sameTarget) {
                        st.glideActive = false;
                        st.glidePieceIndex = -1;
                    }
                }
                st.idleTimer = 0.45F;
                context.idle = false;
                break;
            }
            case BoardCommand::SetWinningLine: {
                if (size < 20) return;
                const auto* win = reinterpret_cast<const float*>(data);
                scene.winningActive = win[0];
                scene.winU0 = win[1];
                scene.winV0 = win[2];
                scene.winU1 = win[3];
                scene.winV1 = win[4];
                st.idleTimer = 0.45F;
                context.idle = false;
                break;
            }
            case BoardCommand::TriggerImpact: {
                if (size < 20) return;
                float f[4]{};
                std::int32_t soundProfile = 0;
                std::memcpy(f, data, 16);
                std::memcpy(&soundProfile, data + 16, 4);
                auto& rip = scene.ripples[static_cast<std::size_t>(st.nextRippleSlot)];
                st.nextRippleSlot = (st.nextRippleSlot + 1) % static_cast<int>(BoardGame3DScene::kMaxRipples);
                rip.u = f[0];
                rip.v = f[1];
                rip.ageSeconds = 0.0F;
                rip.isAlert = f[2];
                if (f[3] > 0.5F) {
                    emitImpactAudio(context, st, soundProfile);
                }
                // 同步轻震动脉冲
                ++st.hapticSeq;
                StateSnapshot snap = context.snapshots().read();
                snap.sequence += 1;
                snap.eventSequence = st.hapticSeq;
                snap.eventStrength = (soundProfile == 2 || soundProfile == 3) ? 0.85F : 0.48F;
                context.snapshots().publish(snap);
                st.idleTimer = 1.05F;
                context.idle = false;
                break;
            }
            case BoardCommand::SetAtlas: {
                if (size < 16) return;
                std::int32_t hdr[4]{};
                std::memcpy(hdr, data, 16);
                const int w = hdr[0];
                const int h = hdr[1];
                const int cols = std::max(1, hdr[2]);
                const int rows = std::max(1, hdr[3]);
                if (w <= 0 || h <= 0 || w > 2048 || h > 2048) return;
                const std::size_t expected = static_cast<std::size_t>(w) * static_cast<std::size_t>(h) * 4U;
                if (size < 16 + expected) return;
                scene.atlasWidth = w;
                scene.atlasHeight = h;
                scene.atlasCols = cols;
                scene.atlasRows = rows;
                scene.atlasRgba.assign(data + 16, data + 16 + expected);
                scene.atlasRevision += 1;
                st.idleTimer = 0.45F;
                context.idle = false;
                break;
            }
            case BoardCommand::TriggerMoveGlide: {
                if (size < 20) return;
                float coords[4]{};
                std::int32_t idx = -1;
                std::memcpy(coords, data, 16);
                std::memcpy(&idx, data + 16, 4);
                st.glideFromU = coords[0];
                st.glideFromV = coords[1];
                st.glideToU = coords[2];
                st.glideToV = coords[3];
                st.glidePieceIndex = idx;
                st.glideProgress = 0.0F;
                st.glideActive = true;
                st.idleTimer = 0.85F;
                context.idle = false;
                break;
            }
            default:
                break;
        }
    }
};

const bool kBoardGame3DRegistered = GameRegistry::registerGame("boardgame_3d", [] {
    return std::make_unique<BoardGame3DGame>();
});

}  // namespace
}  // namespace onebox::boardgame
