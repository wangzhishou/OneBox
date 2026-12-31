package com.wanbaohe.pinball.component

const val PINBALL_MAX_LEVEL = 8
const val PINBALL_ALL_LEVELS_MASK = (1 shl PINBALL_MAX_LEVEL) - 1
const val PINBALL_DEFAULT_FULL_CLEAR_REWARD_POINTS = 100

enum class PinballPhase {
    Ready,
    Playing,
    Paused,
    GameOver,
    LevelComplete,
}

enum class PinballViewMode(val code: Int, val label: String) {
    Mode2D(0, "2D"),
    Mode25D(1, "2.5D"),
    Mode3D(2, "3D"),
    ;

    fun next(): PinballViewMode = when (this) {
        Mode2D -> Mode25D
        Mode25D -> Mode3D
        Mode3D -> Mode2D
    }

    companion object {
        fun fromCode(code: Int): PinballViewMode = entries.firstOrNull { it.code == code } ?: Mode2D
    }
}

data class PinballUiState(
    val score: Int = 0,
    val bestScore: Int = 0,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val lives: Int = 3,
    val remainingBricks: Int = 274,
    val totalBricks: Int = 274,
    val level: Int = 1,
    val levelElapsedSeconds: Int = 0,
    val phase: PinballPhase = PinballPhase.Ready,
    val awaitingInitialStart: Boolean = true,
    val soundMuted: Boolean = false,
    val viewMode: PinballViewMode = PinballViewMode.Mode2D,
    val fastForward: Boolean = false,
    val showFastForwardHint: Boolean = false,
    val comboProgress: Float = 0f,
    val ballCount: Int = 1,
    val enlargedBallCount: Int = 0,
    val enlargeSeconds: Float = 0f,
    val pierceSeconds: Float = 0f,
    val shieldCharges: Int = 1,
    val clearedLevelsMask: Int = 0,
    val totalLevelClears: Int = 0,
    val fullClearCount: Int = 0,
    val fullClearRewardPoints: Int = PINBALL_DEFAULT_FULL_CLEAR_REWARD_POINTS,
    val justEarnedFullClearReward: Boolean = false,
    val revivesUsed: Int = 0,
    val maxRevives: Int = 2,
    val reviveCost: Int = 15,
) {
    val canRevive: Boolean
        get() = phase == PinballPhase.GameOver && reviveCost > 0 && revivesUsed < maxRevives

    val isLiveCanvasInteractive: Boolean
        get() = phase == PinballPhase.Playing || phase == PinballPhase.Ready

    val clearedProgress: Float
        get() = if (totalBricks <= 0) 0f else (1f - remainingBricks.toFloat() / totalBricks.toFloat()).coerceIn(0f, 1f)

    val clearedLevelCount: Int
        get() = Integer.bitCount(clearedLevelsMask and PINBALL_ALL_LEVELS_MASK)

    fun isLevelCleared(level: Int): Boolean {
        if (level !in 1..PINBALL_MAX_LEVEL) return false
        return (clearedLevelsMask and (1 shl (level - 1))) != 0
    }
}

data class PinballThemeColors(
    val border: Int,
    val borderInk: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val tertiaryContainer: Int,
    val onTertiaryContainer: Int,
    val neutralContainer: Int,
    val onNeutralContainer: Int,
    val errorContainer: Int,
    val errorInk: Int,
    val onErrorContainer: Int,
    val ball: Int,
    val enlargedBall: Int,
    val paddle: Int,
    val surface: Int,
    val isDarkTheme: Boolean,
)
