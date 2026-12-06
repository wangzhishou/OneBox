#pragma once

#include <array>
#include <cstdint>

#include "onebox/ecs/Registry.hpp"
#include "onebox/math/Vec2.hpp"

namespace onebox::survive30s {

enum class GamePhase : std::uint32_t { Idle = 0, Playing = 1, Paused = 2, GameOver = 3, Win = 4 };
enum class DifficultyPhase : std::uint32_t { Warmup = 0, Rush = 1, Storm = 2 };
enum class ObstacleType : std::uint32_t { TopFall = 0, BottomRise = 1, LeftFly = 2, RightFly = 3 };

enum SoundCode : std::uint32_t {
    SoundNone = 0,
    SoundGameOver = 1,
    SoundShieldBlock = 2,
    SoundNearMiss = 3,
    SoundShieldGain = 4,
    SoundPhaseChange = 5,
    SoundWin = 6,
};

struct SurvivePalette {
    std::array<float, 4> primaryContainer{0.78F, 0.82F, 0.98F, 1.0F};
    std::array<float, 4> onPrimaryContainer{0.16F, 0.24F, 0.48F, 1.0F};
    std::array<float, 4> secondaryContainer{0.80F, 0.84F, 0.92F, 1.0F};
    std::array<float, 4> onSecondaryContainer{0.24F, 0.28F, 0.40F, 1.0F};
    std::array<float, 4> tertiaryContainer{0.93F, 0.78F, 0.91F, 1.0F};
    std::array<float, 4> onTertiaryContainer{0.39F, 0.19F, 0.38F, 1.0F};
    std::array<float, 4> neutralContainer{0.88F, 0.89F, 0.92F, 1.0F};
    std::array<float, 4> onNeutralContainer{0.28F, 0.30F, 0.35F, 1.0F};
    std::array<float, 4> errorContainer{0.97F, 0.80F, 0.79F, 1.0F};
    std::array<float, 4> onErrorContainer{0.38F, 0.06F, 0.08F, 1.0F};
    std::array<float, 4> player{0.73F, 0.12F, 0.14F, 1.0F};
    std::array<float, 4> shield{0.78F, 0.82F, 0.98F, 1.0F};
};

struct SurviveState {
    Entity player = kInvalidEntity;
    Entity shieldRing = kInvalidEntity;
    GamePhase phase = GamePhase::Idle;
    DifficultyPhase difficulty = DifficultyPhase::Warmup;
    Vec2 playerTarget{360.0F, 1088.0F};
    float elapsedSeconds = 0.0F;
    float spawnSeconds = 0.0F;
    float invincibleSeconds = 0.0F;
    float dangerLevel = 0.0F;
    float nearMissSoundCooldown = 0.0F;
    std::uint32_t shieldCount = 0;
    std::uint32_t nearMissCount = 0;
    std::uint32_t nearMissCharge = 0;
    std::uint32_t soundSequence = 0;
    std::uint32_t soundCode = SoundNone;
    std::uint32_t hapticSequence = 0;
    float hapticStrength = 0.0F;
    std::uint32_t randomState = 1;
    SurvivePalette palette{};
};

struct Player {};
struct Obstacle {
    ObstacleType type = ObstacleType::TopFall;
    std::uint32_t colorIndex = 0;
    bool didNearMiss = false;
    bool didCollide = false;
};

struct CollisionTag {};

}  // namespace onebox::survive30s
