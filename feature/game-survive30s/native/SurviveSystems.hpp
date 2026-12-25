#pragma once

#include "SurviveComponents.hpp"
#include "onebox/core/EngineContext.hpp"

namespace onebox::survive30s {

inline constexpr float kGameDuration = 30.0F;
inline constexpr float kPlayerRadius = 0.072F;

inline constexpr std::uint32_t kGameCommandTheme = static_cast<std::uint32_t>(CommonCommand::GameSpecific) + 1;
inline constexpr std::uint32_t kGameCommandRevive = kGameCommandTheme + 1;
inline constexpr std::uint32_t kGameCommandViewport = kGameCommandTheme + 2;
inline constexpr std::uint32_t kGameCommandDragDelta = kGameCommandTheme + 3;
inline constexpr std::uint32_t kGameCommandMute = kGameCommandTheme + 4;
inline constexpr std::uint32_t kGameCommandOverlayDim = kGameCommandTheme + 5;

SurviveState* state(EngineContext& context);
void updateWorldBounds(SurviveState& gameState);
float computePxPerUnit(const SurviveState& gameState);
float playMinZ(const SurviveState& gameState);
float playMaxZ(const SurviveState& gameState);
Vec2 screenPxToWorld(const SurviveState& gameState, float pxX, float pxY);
void applyPalette(EngineContext& context);
void clearNearbyObstacles(EngineContext& context);
float random(SurviveState& state, float minimum = 0.0F, float maximum = 1.0F);
void pushAudio(
    EngineContext& context,
    float freq,
    float amp,
    float duration,
    AudioTimbre timbre = AudioTimbre::Bell,
    float pan = 0.0F,
    float endFreq = 0.0F
);
void fadeAudio(EngineContext& context);
void addRipple(SurviveState& gameState, Vec2 pos, float kind);
void addFilament(SurviveState& gameState, Vec2 a, Vec2 b);
void spawnBurstParticles(
    SurviveState& gameState,
    Vec2 origin,
    int count,
    float speedMin,
    float speedMax,
    float sizeMin,
    float sizeMax,
    const std::array<float, 4>& color,
    float kind,
    bool homeToPlayer = false
);
void initDemoOrbs(SurviveState& gameState);

void simulationSystem(EngineContext& context, float deltaSeconds);
void renderSceneSystem(EngineContext& context, float deltaSeconds);
void snapshotSystem(EngineContext& context, float deltaSeconds);

}  // namespace onebox::survive30s
