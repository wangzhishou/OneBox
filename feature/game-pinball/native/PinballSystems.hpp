#pragma once

#include "PinballComponents.hpp"
#include "onebox/core/EngineContext.hpp"

namespace onebox::pinball {

inline constexpr float kWorldWidth = 720.0F;
inline constexpr float kWorldHeight = 1280.0F;
inline constexpr float kPlayfieldTopY = 126.0F;
inline constexpr float kWorldMinY = 108.0F;
inline constexpr float kWorldMaxY = 1176.0F;
inline constexpr float kPaddleY = 1130.0F;

inline constexpr std::uint32_t kGameCommandLaunch = static_cast<std::uint32_t>(CommonCommand::GameSpecific);
inline constexpr std::uint32_t kGameCommandTheme = kGameCommandLaunch + 1;
inline constexpr std::uint32_t kGameCommandSelectLevel = kGameCommandTheme + 1;
inline constexpr std::uint32_t kGameCommandRevive = kGameCommandSelectLevel + 1;
inline constexpr std::uint32_t kGameCommandViewport = kGameCommandRevive + 1;
inline constexpr std::uint32_t kGameCommandMute = kGameCommandViewport + 1;
inline constexpr std::uint32_t kGameCommandOverlayDim = kGameCommandMute + 1;
inline constexpr std::uint32_t kGameCommandSurfaceTheme = kGameCommandOverlayDim + 1;
inline constexpr std::uint32_t kGameCommandFastForward = kGameCommandSurfaceTheme + 1;
inline constexpr std::uint32_t kGameCommandPointerPx = kGameCommandFastForward + 1;
inline constexpr std::uint32_t kGameCommandPaddleNudge = kGameCommandPointerPx + 1;
inline constexpr std::uint32_t kGameCommandViewMode = kGameCommandPaddleNudge + 1;
inline constexpr std::uint32_t kMaxSelectableLevel = 8;

struct BrickVisual {
    std::array<float, 4> color{};
    std::array<float, 4> accentColor{};
};

struct PlayfieldProjection {
    float originPxX = 0.0F;
    float originPxY = 0.0F;
    float pxPerUnit = 1.0F;
};

PinballState* state(EngineContext& context);
void updateDynamicBounds(PinballState& gameState);
PlayfieldProjection computeProjection(const PinballState& gameState);
Vec2 screenPxToWorld(const PinballState& gameState, float pxX, float pxY);
BrickVisual resolveBrickVisual(const PinballPalette& palette, const Brick& brick, std::uint32_t level);
Entity addBall(EngineContext& context, Vec2 position, Vec2 velocity, float enlargeSeconds = 0.0F);
void applyPalette(EngineContext& context);
void resetBall(EngineContext& context);
void addRipple(PinballState& gameState, Vec2 pos, float kind);
void pushAudio(
    EngineContext& context,
    float freq,
    float amp,
    float duration,
    AudioTimbre timbre,
    float worldX,
    float endFreq = 0.0F
);
void scheduleAudio(
    PinballState& gameState,
    float delaySeconds,
    float freq,
    float amp,
    float duration,
    AudioTimbre timbre,
    float worldX,
    float endFreq = 0.0F
);
void fadeAudio(EngineContext& context);
void paddleControlSystem(EngineContext& context, float deltaSeconds);
void aimPreviewSystem(EngineContext& context, float deltaSeconds);
void paddleBounceSystem(EngineContext& context, float deltaSeconds);
void ballMotionSystem(EngineContext& context, float deltaSeconds);
void brickHitSystem(EngineContext& context, float deltaSeconds);
void brickCleanupSystem(EngineContext& context, float deltaSeconds);
void roundSystem(EngineContext& context, float deltaSeconds);
void pentatonicAudioSystem(EngineContext& context, float deltaSeconds);
void hapticsSystem(EngineContext& context, float deltaSeconds);
void cameraSystem(EngineContext& context, float deltaSeconds);
void renderSceneSystem(EngineContext& context, float deltaSeconds);
void snapshotSystem(EngineContext& context, float deltaSeconds);

}  // namespace onebox::pinball
