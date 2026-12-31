#pragma once

#include <array>
#include <cstdint>
#include <vector>

#include "onebox/core/Command.hpp"
#include "onebox/core/Components.hpp"
#include "onebox/core/Snapshot.hpp"
#include "onebox/ecs/Registry.hpp"

namespace onebox::pinball {

inline constexpr float kClassicBallRadius = 11.5F;
inline constexpr float kClassicEnlargedBallRadius = 18.0F;
inline constexpr float kDenseBallRadius = 8.0F;
inline constexpr float kDenseEnlargedBallRadius = 10.5F;
inline constexpr float kEnlargeDurationSeconds = 12.0F;
inline constexpr float kPierceDurationSeconds = 6.5F;
inline constexpr float kPaddleBoostDurationSeconds = 10.0F;
inline constexpr std::size_t kMaxClassicBalls = 40;
inline constexpr std::size_t kMaxFirstLevelBalls = 44;
inline constexpr std::size_t kMaxDenseBalls = 48;
inline constexpr std::size_t kBallTrailPoints = 6;
inline constexpr std::size_t kMaxDelayedAudioNotes = 24;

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
    Laser = 5,
    Pierce = 6,
    Shield = 7,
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
    std::array<float, 4> surface{0.96F, 0.96F, 0.98F, 1.0F};
    float isDarkTheme = 0.0F;
};

struct SimPinballParticle {
    Vec2 position{};
    Vec2 velocity{};
    float size = 6.0F;
    float rotation = 0.0F;
    float angularVelocity = 0.0F;
    float age = 0.0F;
    float lifetime = 0.45F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float kind = 0.0F; // 0=glass shard diamond, 1=star spark
};

struct DelayedAudioNote {
    float delaySeconds = 0.0F;
    float frequency = 440.0F;
    float amplitude = 0.12F;
    float durationSeconds = 0.18F;
    float endFrequency = 0.0F;
    float pan = 0.0F;
    AudioTimbre timbre = AudioTimbre::Bell;
    bool active = false;
};

struct BrickVisual {
    std::array<float, 4> color;
    std::array<float, 4> accentColor;
};

struct PinballState {
    Entity sceneEntity = kInvalidEntity;
    Entity paddle = kInvalidEntity;
    Entity ball = kInvalidEntity;
    Phase phase = Phase::Ready;
    Phase phaseBeforePause = Phase::Ready;
    std::uint32_t score = 0;
    std::uint32_t combo = 0;
    std::uint32_t maxCombo = 0;
    std::uint32_t lives = 3;
    std::uint32_t level = 1;
    std::uint32_t remainingBricks = 0;
    std::uint32_t totalBricks = 0;
    std::uint32_t shieldCharges = 0;
    float shieldFlash = 0.0F;
    float shieldGraceSeconds = 0.0F;
    float paddleBoostSeconds = 0.0F;
    float basePaddleHalfWidth = 144.0F;
    float paddleTargetX = 360.0F;
    float paddleTilt = 0.0F;
    float paddleDipY = 0.0F;
    float paddleHitFlash = 0.0F;
    float paddleHitOffset = 0.0F;
    float aimAngle = 0.0F;
    bool aimingActive = false;
    bool awaitingInitialStart = true;
    bool soundMuted = false;
    bool fastForward = false;
    bool fullBleed = true;
    std::uint32_t viewMode = 0U; // 默认 0=2D（性能最优、极简锐利），支持 1=2.5D、2=3D
    float perspectiveAmount = 0.0F;
    float reliefAmount = 0.0F;
    float dynamicWorldMaxY = 1200.0F;
    float dynamicPaddleY = 1152.0F;
    float visualTime = 0.0F;
    float worldAgeSeconds = 0.0F;
    float levelElapsedSeconds = 0.0F;
    float overlayDim = 0.0F;
    float targetOverlayDim = 0.0F;
    float winProgress = 0.0F;
    float comboSeconds = 0.0F;
    float comboIntensity = 0.0F;
    float dangerPulse = 0.0F;
    float stallSeconds = 0.0F;
    float audioCooldown = 0.0F;
    float wallAudioCooldown = 0.0F;
    float hapticCooldown = 0.0F;
    float snapshotCooldown = 0.0F;
    std::uint32_t hapticSequence = 0;
    float hapticStrength = 0.0F;
    std::uint32_t lastComboMilestone = 0;

    // 真实视口尺寸与安全区（供渲染与触摸反算共享唯一投影公式）
    float viewportWidth = 720.0F;
    float viewportHeight = 1280.0F;
    float safeTopNorm = 0.10F;
    float safeBottomNorm = 0.12F;

    // 瞄准光束预览
    float aimActive = 0.0F;
    float aimOnPowerUp = 0.0F;
    float aimHitX = 360.0F;
    float aimHitY = 400.0F;
    std::uint32_t aimSegmentCount = 0;
    std::array<PinballAimSegment3D, Pinball3DScene::kMaxAimSegments> aimSegments{};

    // 焦散涟漪、十字棱光束、切面玻璃粒子与延迟琶音
    std::uint32_t rippleCursor = 0;
    std::array<PinballRipple3D, Pinball3DScene::kMaxRipples> ripples{};
    std::uint32_t laserCursor = 0;
    std::array<PinballLaserBeam3D, Pinball3DScene::kMaxLasers> lasers{};
    std::vector<SimPinballParticle> particles;
    std::array<DelayedAudioNote, kMaxDelayedAudioNotes> delayedNotes{};
    std::uint32_t randomState = 0x51C3A7E1U;

    PinballPalette palette{};
    std::array<BrickVisual, 3> tileColors{};
    float physicsHeightPx = 1000.0F;
    float splitCooldown = 0.0F;
    float paddleCooldown = 0.0F;
    float bombAudioCooldown = 0.0F;
    float laserAudioCooldown = 0.0F;
    StateSnapshot lastPublishedSnapshot{};
    bool hasPublishedSnapshot = false;
};

struct Ball {
    bool attached = true;
    float enlargeSeconds = 0.0F;
    float pierceSeconds = 0.0F;
    float flash = 0.0F;
    float trailSampleAccum = 0.0F;
    std::uint32_t trailCount = 0;
    std::array<Vec2, kBallTrailPoints> trail{};
};

struct Brick {
    int hitPoints = 1;
    int maxHitPoints = 1;
    std::uint32_t score = 100;
    BrickEffect effect = BrickEffect::Normal;
    std::uint8_t variant = 0;
    Vec2 visualSize{38.0F, 34.0F};
    float hitFlash = 0.0F;
    float appearDelay = 0.0F;
};

struct BorderBlock {
    Vec2 visualSize{38.0F, 34.0F};
    float appearDelay = 0.0F;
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
