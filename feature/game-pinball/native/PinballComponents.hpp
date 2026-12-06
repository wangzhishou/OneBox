#pragma once

#include <array>
#include <cstdint>

#include "onebox/core/Snapshot.hpp"
#include "onebox/ecs/Registry.hpp"

namespace onebox::pinball {

inline constexpr float kClassicBallRadius = 11.0F;
inline constexpr float kClassicEnlargedBallRadius = 17.5F;
inline constexpr float kDenseBallRadius = 8.0F;
inline constexpr float kDenseEnlargedBallRadius = 10.2F;
inline constexpr float kEnlargeDurationSeconds = 12.0F;
inline constexpr std::size_t kMaxClassicBalls = 48;
inline constexpr std::size_t kMaxFirstLevelBalls = 72;
inline constexpr std::size_t kMaxDenseBalls = 72;
inline constexpr std::size_t kAimDotCount = 15;

inline constexpr float defaultBallRadiusForLevel(std::uint32_t level) {
    return level >= 4U ? kDenseBallRadius : kClassicBallRadius;
}

inline constexpr float enlargedBallRadiusForLevel(std::uint32_t level) {
    return level >= 4U ? kDenseEnlargedBallRadius : kClassicEnlargedBallRadius;
}

inline constexpr std::size_t maxBallsForLevel(std::uint32_t level) {
    if (level == 1U) return kMaxFirstLevelBalls;
    return level >= 4U ? kMaxDenseBalls : kMaxClassicBalls;
}

enum class Phase : std::uint32_t {
    Ready = 0,
    Playing = 1,
    Paused = 2,
    GameOver = 3,
    LevelComplete = 4,
};

enum class BrickEffect : std::uint32_t {
    Normal = 0,
    Split = 1,
    Enlarge = 2,
    Armor = 3,
    Bomb = 4,
};

struct PinballPalette {
    std::array<float, 4> border{0.66F, 0.68F, 0.74F, 1.0F};
    std::array<float, 4> borderInk{0.30F, 0.32F, 0.38F, 1.0F};
    std::array<float, 4> primaryContainer{0.78F, 0.82F, 0.98F, 1.0F};
    std::array<float, 4> onPrimaryContainer{0.16F, 0.24F, 0.48F, 1.0F};
    std::array<float, 4> secondaryContainer{0.80F, 0.84F, 0.92F, 1.0F};
    std::array<float, 4> onSecondaryContainer{0.24F, 0.28F, 0.40F, 1.0F};
    std::array<float, 4> tertiaryContainer{0.93F, 0.78F, 0.91F, 1.0F};
    std::array<float, 4> onTertiaryContainer{0.39F, 0.19F, 0.38F, 1.0F};
    std::array<float, 4> neutralContainer{0.88F, 0.89F, 0.92F, 1.0F};
    std::array<float, 4> onNeutralContainer{0.28F, 0.30F, 0.35F, 1.0F};
    std::array<float, 4> errorContainer{0.97F, 0.80F, 0.79F, 1.0F};
    std::array<float, 4> errorInk{0.73F, 0.10F, 0.10F, 1.0F};
    std::array<float, 4> onErrorContainer{0.38F, 0.06F, 0.08F, 1.0F};
    std::array<float, 4> ball{0.16F, 0.24F, 0.48F, 1.0F};
    std::array<float, 4> enlargedBall{0.58F, 0.20F, 0.42F, 1.0F};
    std::array<float, 4> paddle{0.24F, 0.28F, 0.40F, 1.0F};
};

struct PinballState {
    Entity paddle = kInvalidEntity;
    Entity ball = kInvalidEntity;
    std::array<Entity, kAimDotCount> aimDots{};
    Phase phase = Phase::Ready;
    Phase phaseBeforePause = Phase::Ready;
    std::uint32_t score = 0;
    std::uint32_t combo = 0;
    std::uint32_t lives = 3;
    std::uint32_t level = 1;
    std::uint32_t remainingBricks = 0;
    float paddleTargetX = 360.0F;
    float aimAngle = 0.0F;
    bool aimingActive = false;
    bool awaitingInitialStart = true;
    float comboSeconds = 0.0F;
    float stallSeconds = 0.0F;
    float audioCooldown = 0.0F;
    std::uint32_t hapticSequence = 0;
    float hapticStrength = 0.0F;
    PinballPalette palette{};
    StateSnapshot lastPublishedSnapshot{};
    bool hasPublishedSnapshot = false;
};

struct Ball {
    bool attached = true;
    float enlargeSeconds = 0.0F;
};

struct Brick {
    int hitPoints = 1;
    int maxHitPoints = 1;
    std::uint32_t score = 100;
    BrickEffect effect = BrickEffect::Normal;
    std::uint8_t variant = 0;
};

struct Bumper {
    std::uint32_t score = 25;
};

struct PaddleControlTag {};
struct PaddleTag {};
struct BorderTag {};
struct BallMotionTag {};
struct BrickHitTag {};
struct RoundTag {};
struct PentatonicAudioTag {};
struct HapticsTag {};
struct CameraTag {};

}  // namespace onebox::pinball
