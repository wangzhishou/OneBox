/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.snake.component

import androidx.compose.runtime.Immutable

const val SNAKE_INITIAL_LENGTH = 4
const val SNAKE_MILESTONE_TARGET_LENGTH = 35
const val SNAKE_DEFAULT_MILESTONE_REWARD_POINTS = 100

enum class SnakePhase {
    Ready,
    Playing,
    Paused,
    GameOver,
    Victory,
}

enum class SnakeMode(val wireValue: Int) {
    Classic(0),
    Wrap(1),
    ;

    companion object {
        fun fromWire(value: Int): SnakeMode = entries.firstOrNull { it.wireValue == value } ?: Classic
    }
}

enum class SnakeSpeed(val wireValue: Int) {
    Slow(0),
    Normal(1),
    Fast(2),
    ;

    companion object {
        fun fromWire(value: Int): SnakeSpeed = entries.firstOrNull { it.wireValue == value } ?: Normal
    }
}

enum class SnakeDirection(val wireValue: Int) {
    Up(0),
    Right(1),
    Down(2),
    Left(3),
}

@Immutable
data class SnakeUiState(
    val score: Int = 0,
    val bestScoreClassic: Int = 0,
    val bestScoreWrap: Int = 0,
    val bestLength: Int = SNAKE_INITIAL_LENGTH,
    val length: Int = SNAKE_INITIAL_LENGTH,
    val foodsEaten: Int = 0,
    val combo: Int = 1,
    val comboProgress: Float = 0f,
    val bonusActive: Boolean = false,
    val bonusSeconds: Float = 0f,
    val invincibleSeconds: Float = 0f,
    val elapsedSeconds: Float = 0f,
    val phase: SnakePhase = SnakePhase.Ready,
    val mode: SnakeMode = SnakeMode.Classic,
    val speed: SnakeSpeed = SnakeSpeed.Normal,
    val awaitingInitialStart: Boolean = true,
    val soundMuted: Boolean = false,
    val showDpad: Boolean = false,
    val milestoneRewardPoints: Int = SNAKE_DEFAULT_MILESTONE_REWARD_POINTS,
    val milestoneClaimedInRun: Boolean = false,
    val justEarnedMilestoneReward: Boolean = false,
    val isNewBestScore: Boolean = false,
    val revivesUsed: Int = 0,
    val maxRevives: Int = 2,
    val reviveCost: Int = 15,
) {
    val currentModeBestScore: Int
        get() = when (mode) {
            SnakeMode.Classic -> bestScoreClassic
            SnakeMode.Wrap -> bestScoreWrap
        }

    val canRevive: Boolean
        get() = phase == SnakePhase.GameOver &&
            reviveCost > 0 &&
            revivesUsed < maxRevives &&
            score > 0

    val isLiveCanvasInteractive: Boolean
        get() = phase == SnakePhase.Playing || (phase == SnakePhase.Ready && !awaitingInitialStart)

    val milestoneProgress: Float
        get() = ((length - SNAKE_INITIAL_LENGTH).toFloat() /
            (SNAKE_MILESTONE_TARGET_LENGTH - SNAKE_INITIAL_LENGTH).toFloat()).coerceIn(0f, 1f)
}

@Immutable
data class SnakeThemeColors(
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
    val primaryAccent: Int,
    val secondaryAccent: Int,
    val tertiaryAccent: Int,
)
