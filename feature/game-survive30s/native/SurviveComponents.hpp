#pragma once

#include <array>
#include <cstdint>
#include <vector>

#include "onebox/core/Components.hpp"
#include "onebox/ecs/Registry.hpp"
#include "onebox/math/Vec2.hpp"

namespace onebox::survive30s {

enum class GamePhase : std::uint32_t { Idle = 0, Playing = 1, Paused = 2, GameOver = 3, Win = 4 };
enum class DifficultyPhase : std::uint32_t { Warmup = 0, Rush = 1, Storm = 2 };
enum class ObstacleType : std::uint32_t { TopFall = 0, BottomRise = 1, LeftFly = 2, RightFly = 3 };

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
    std::array<float, 4> player{0.78F, 0.16F, 0.20F, 1.0F};
    std::array<float, 4> surface{0.96F, 0.96F, 0.98F, 1.0F};
    float isDarkTheme = 0.0F;
};

struct ActiveObstacle {
    Vec2 position{};
    Vec2 velocity{};
    float radius = 0.06F;
    ObstacleType type = ObstacleType::TopFall;
    std::uint32_t colorIndex = 0;
    float style = 0.0F;
    float pulse = 0.0F;
    float alpha = 1.0F;
    bool didNearMiss = false;
    bool didCollide = false;
};

struct PendingObstacle {
    Vec2 entryPos{};
    Vec2 inwardNormal{};
    Vec2 velocity{};
    float radius = 0.06F;
    ObstacleType type = ObstacleType::TopFall;
    std::uint32_t colorIndex = 0;
    float style = 0.0F;
    float remaining = 0.25F;
    float duration = 0.25F;
};

struct SimParticle {
    Vec2 position{};
    Vec2 velocity{};
    float size = 0.02F;
    float age = 0.0F;
    float lifetime = 0.5F;
    float r = 1.0F;
    float g = 1.0F;
    float b = 1.0F;
    float kind = 0.0F;
    bool homeToPlayer = false;
};

struct IdleDemoOrb {
    float orbitRadius = 0.65F;
    float orbitTilt = 0.72F;
    float angle = 0.0F;
    float angularSpeed = 0.3F;
    float radius = 0.055F;
    std::uint32_t colorIndex = 0;
};

struct SurviveState {
    Entity sceneEntity = kInvalidEntity;
    GamePhase phase = GamePhase::Idle;
    DifficultyPhase difficulty = DifficultyPhase::Warmup;

    // 全屏视口与安全区（显式初始化标记，避免分辨率哨兵误判）
    bool viewportInitialized = false;
    float viewportWidth = 1080.0F;
    float viewportHeight = 2400.0F;
    float worldHalfW = 1.0F;
    float worldHalfH = 2.0F;
    float safeTopNorm = 0.11F;
    float safeBottomNorm = 0.04F;
    float overlayDim = 0.0F;
    float targetOverlayDim = 0.0F;

    // 玩家状态（全屏等比世界坐标：竖屏 x ∈ [-1, 1], z ∈ [-worldHalfH, worldHalfH]）
    Vec2 playerPos{0.0F, 0.56F};
    Vec2 playerTarget{0.0F, 0.56F};
    Vec2 playerVel{};
    bool pointerDown = false;
    float touchActive = 0.0F;

    // 节奏与计时
    float visualTime = 0.0F;
    float elapsedSeconds = 0.0F;
    float spawnSeconds = 0.0F;
    float invincibleSeconds = 0.0F;
    float dangerLevel = 0.0F;
    float nearMissSoundCooldown = 0.0F;
    float difficultyBlend = 0.0F;
    float phasePulse = 0.0F;
    float chargeFlash = 0.0F;
    float hitStopTimer = 0.0F;
    float cameraTrauma = 0.0F;
    float winProgress = 0.0F;
    float trailSampleAccum = 0.0F;
    float musicStepAccum = 0.0F;
    std::uint32_t musicStep = 0;
    int lastCountdownTick = 0;

    // 玩法计数
    std::uint32_t shieldCount = 0;
    std::uint32_t nearMissCount = 0;
    std::uint32_t nearMissCharge = 0;
    bool soundMuted = false;

    // 触觉与随机序列
    std::uint32_t hapticSequence = 0;
    float hapticStrength = 0.0F;
    std::uint32_t randomState = 1;

    SurvivePalette palette{};

    // 动态实体与 VFX 池
    std::vector<ActiveObstacle> obstacles;
    std::vector<PendingObstacle> pending;
    std::vector<SimParticle> particles;
    std::array<IdleDemoOrb, 6> demoOrbs{};
    std::array<SurviveTrailNode3D, Survive3DScene::kMaxTrail> trail{};
    std::uint32_t trailCount = 0;
    std::array<SurviveRipple3D, Survive3DScene::kMaxRipples> ripples{};
    std::uint32_t rippleCursor = 0;
    std::array<SurviveFilament3D, Survive3DScene::kMaxFilaments> filaments{};
    std::uint32_t filamentCursor = 0;
};

}  // namespace onebox::survive30s
