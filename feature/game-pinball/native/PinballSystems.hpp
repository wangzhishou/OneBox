#pragma once

#include "PinballComponents.hpp"
#include "onebox/core/EngineContext.hpp"

namespace onebox::pinball {

inline constexpr float kWorldWidth = 720.0F;
inline constexpr float kWorldHeight = 1280.0F;
inline constexpr float kPlayfieldTopY = 126.0F;
inline constexpr float kPaddleY = 1104.0F;
inline constexpr std::uint32_t kGameCommandLaunch = static_cast<std::uint32_t>(CommonCommand::GameSpecific);
inline constexpr std::uint32_t kGameCommandTheme = kGameCommandLaunch + 1;
inline constexpr std::uint32_t kGameCommandSelectLevel = kGameCommandTheme + 1;
inline constexpr std::uint32_t kGameCommandRevive = kGameCommandSelectLevel + 1;
inline constexpr std::uint32_t kMaxSelectableLevel = 8;

struct BrickVisual {
    std::array<float, 4> color{};
    std::array<float, 4> accentColor{};
};

PinballState* state(EngineContext& context);
BrickVisual resolveBrickVisual(const PinballPalette& palette, const Brick& brick, std::uint32_t level);
SdfShape resolveBrickShape(const Brick& brick);
Entity addBall(EngineContext& context, Vec2 position, Vec2 velocity, float enlargeSeconds = 0.0F);
void applyPalette(EngineContext& context);
void resetBall(EngineContext& context);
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
void snapshotSystem(EngineContext& context, float deltaSeconds);

}  // namespace onebox::pinball
