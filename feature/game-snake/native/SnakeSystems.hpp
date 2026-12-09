#pragma once

#include "SnakeComponents.hpp"
#include "onebox/core/EngineContext.hpp"

namespace onebox::snake {

SnakeState* state(EngineContext& context);
const SnakeState* state(const EngineContext& context);

Vec2 gridToWorld(GridCoord coord);
bool isOppositeDirection(Direction a, Direction b);
bool enqueueDirection(SnakeState& gameState, Direction direction);
void handlePointerDown(EngineContext& context, float normalizedX, float normalizedY);
void handlePointerMove(EngineContext& context, float normalizedX, float normalizedY);
void handlePointerUp(EngineContext& context);

void rebuildOccupancy(SnakeState& gameState);
bool spawnFood(SnakeState& gameState);
void spawnBonusFood(SnakeState& gameState);
void reviveSnake(EngineContext& context);
void applyPalette(EngineContext& context);
void syncRenderEntities(EngineContext& context);

void snakeTickSystem(EngineContext& context, float deltaSeconds);
void snakeRenderSystem(EngineContext& context, float deltaSeconds);
void snakeCameraSystem(EngineContext& context, float deltaSeconds);
void snakeSnapshotSystem(EngineContext& context, float deltaSeconds);

}  // namespace onebox::snake
