#pragma once

#include <array>
#include <cstdint>

#include "onebox/core/Command.hpp"
#include "onebox/core/Components.hpp"
#include "onebox/ecs/Registry.hpp"
#include "onebox/math/Vec2.hpp"

namespace onebox::snake {

inline constexpr float kWorldWidth = 720.0F;
inline constexpr float kWorldHeight = 1280.0F;

inline constexpr int kGridCols = 18;
inline constexpr int kGridRows = 24;
inline constexpr int kMaxCells = kGridCols * kGridRows;  // 432
inline constexpr int kInitialSnakeLength = 4;
inline constexpr int kMilestoneTargetLength = 35;

inline constexpr float kCellSize = 35.0F;
inline constexpr float kBoardWidth = static_cast<float>(kGridCols) * kCellSize;   // 630
inline constexpr float kBoardHeight = static_cast<float>(kGridRows) * kCellSize;  // 840
inline constexpr float kBoardLeft = (kWorldWidth - kBoardWidth) * 0.5F;           // 45
inline constexpr float kBoardTop = 184.0F;                                        // bottom = 1024
inline constexpr float kBoardCenterX = kBoardLeft + kBoardWidth * 0.5F;           // 360
inline constexpr float kBoardCenterY = kBoardTop + kBoardHeight * 0.5F;           // 604

inline constexpr int kBorderTileCount = (kGridCols + kGridRows) * 2 + 4;  // 88

inline constexpr std::uint32_t kGameCommandBase = static_cast<std::uint32_t>(CommonCommand::GameSpecific);
inline constexpr std::uint32_t kGameCommandStart = kGameCommandBase;
inline constexpr std::uint32_t kGameCommandTheme = kGameCommandBase + 1U;
inline constexpr std::uint32_t kGameCommandSetMode = kGameCommandBase + 2U;
inline constexpr std::uint32_t kGameCommandDirection = kGameCommandBase + 3U;
inline constexpr std::uint32_t kGameCommandRevive = kGameCommandBase + 4U;
inline constexpr std::uint32_t kGameCommandConfig = kGameCommandBase + 5U;
inline constexpr std::uint32_t kGameCommandSetSpeed = kGameCommandBase + 6U;

enum class SnakePhase : std::uint32_t {
    Ready = 0,
    Playing = 1,
    Paused = 2,
    GameOver = 3,
    Victory = 4,
};

enum class SnakeMode : std::uint32_t {
    Classic = 0,
    Wrap = 1,
};

enum class SnakeSpeed : std::uint32_t {
    Slow = 0,
    Normal = 1,
    Fast = 2,
};

enum class Direction : std::uint8_t {
    Up = 0,
    Right = 1,
    Down = 2,
    Left = 3,
};

struct GridCoord {
    std::int16_t x = 0;
    std::int16_t y = 0;

    bool operator==(const GridCoord& other) const {
        return x == other.x && y == other.y;
    }
    bool operator!=(const GridCoord& other) const {
        return !(*this == other);
    }
};

struct SnakePalette {
    std::array<float, 4> border{0.78F, 0.80F, 0.84F, 1.0F};
    std::array<float, 4> borderInk{0.25F, 0.27F, 0.32F, 1.0F};
    std::array<float, 4> primaryContainer{0.84F, 0.90F, 1.0F, 1.0F};
    std::array<float, 4> onPrimaryContainer{0.10F, 0.20F, 0.42F, 1.0F};
    std::array<float, 4> secondaryContainer{0.86F, 0.94F, 0.90F, 1.0F};
    std::array<float, 4> onSecondaryContainer{0.10F, 0.32F, 0.22F, 1.0F};
    std::array<float, 4> tertiaryContainer{0.96F, 0.88F, 0.92F, 1.0F};
    std::array<float, 4> onTertiaryContainer{0.42F, 0.14F, 0.28F, 1.0F};
    std::array<float, 4> neutralContainer{0.92F, 0.93F, 0.95F, 1.0F};
    std::array<float, 4> onNeutralContainer{0.26F, 0.28F, 0.32F, 1.0F};
    std::array<float, 4> errorContainer{0.98F, 0.86F, 0.86F, 1.0F};
    std::array<float, 4> errorInk{0.82F, 0.22F, 0.22F, 1.0F};
    std::array<float, 4> onErrorContainer{0.45F, 0.10F, 0.10F, 1.0F};
    std::array<float, 4> primaryAccent{0.20F, 0.42F, 0.85F, 1.0F};
    std::array<float, 4> secondaryAccent{0.18F, 0.56F, 0.42F, 1.0F};
    std::array<float, 4> tertiaryAccent{0.84F, 0.34F, 0.44F, 1.0F};
};

// 固定层级预分配实体池，确保所有 GlowRender 严格按从底到顶绘制（避免 swap-and-pop 错层）
struct RenderPool {
    std::array<Entity, kBorderTileCount> borderTiles{};
    std::array<std::uint8_t, kBorderTileCount> borderKinds{};  // 0=Horizontal, 1=Vertical, 2=Corner
    std::array<Entity, kMaxCells> boardTiles{};

    Entity foodHalo = kInvalidEntity;
    Entity foodCore = kInvalidEntity;

    Entity bonusHalo = kInvalidEntity;
    Entity bonusCore = kInvalidEntity;

    // 蛇身节点与节间连接条按“尾 -> 头”索引渲染
    std::array<Entity, kMaxCells> bodyConnectors{};
    std::array<Entity, kMaxCells> bodyNodes{};
    Entity wrapTailGhost = kInvalidEntity;
    Entity wrapHeadGhost = kInvalidEntity;

    Entity headShieldHalo = kInvalidEntity;
    Entity headNode = kInvalidEntity;
    Entity leftEyeWhite = kInvalidEntity;
    Entity rightEyeWhite = kInvalidEntity;
    Entity leftPupil = kInvalidEntity;
    Entity rightPupil = kInvalidEntity;
};

struct SnakeState {
    SnakePhase phase = SnakePhase::Ready;
    SnakeMode mode = SnakeMode::Classic;
    SnakeSpeed speed = SnakeSpeed::Normal;
    bool awaitingInitialStart = true;

    std::uint32_t score = 0;
    std::uint32_t foodsEaten = 0;
    std::uint32_t combo = 1;
    float comboTimer = 0.0F;
    float elapsedSeconds = 0.0F;

    // 蛇身序列：segments[0] 为蛇头，segments[length - 1] 为蛇尾
    std::array<GridCoord, kMaxCells> segments{};
    std::array<GridCoord, kMaxCells> prevSegments{};
    int length = kInitialSnakeLength;
    int prevLength = kInitialSnakeLength;
    std::array<std::uint8_t, kMaxCells> occupancy{};

    Direction direction = Direction::Up;
    Direction prevDirection = Direction::Up;
    std::array<Direction, 2> inputQueue{};
    int inputQueueSize = 0;

    // 步进计时与死亡宽限（Coyote Time）
    float stepAccumulator = 0.0F;
    float graceTimer = 0.0F;
    bool inGraceWindow = false;
    bool grewLastStep = false;

    // 食物与连击惊喜金果
    GridCoord food{};
    float foodSpawnAnim = 1.0F;
    bool bonusActive = false;
    GridCoord bonusFood{};
    float bonusTimer = 0.0F;
    float bonusSpawnAnim = 1.0F;
    int foodsSinceBonus = 0;

    // 动效与保护期
    float eatPulseTimer = 0.0F;
    float invincibleTimer = 0.0F;
    float reviveHoldTimer = 0.0F;
    float cameraTrauma = 0.0F;

    // 手势状态
    bool pointerActive = false;
    Vec2 pointerAnchor{};
    float viewAspect = 9.0F / 16.0F;

    // 音频与触觉状态
    bool soundMuted = false;
    std::uint32_t hapticSequence = 0;
    float hapticStrength = 0.0F;

    // RNG
    std::uint32_t randomState = 0x9E3779B9U;

    SnakePalette palette{};
    RenderPool pool{};
};

}  // namespace onebox::snake
