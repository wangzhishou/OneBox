/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.survive30s.component

import androidx.compose.runtime.Immutable

const val SURVIVE_GAME_DURATION = 30f

@Immutable
data class Survive30sUiState(
    val gameState: GameState = GameState.IDLE,
    val elapsedSec: Float = 0f,
    val bestTime: Float = 0f,
    val isNewRecord: Boolean = false,
    val shieldCount: Int = 0,
    val nearMissCount: Int = 0,
    val nearMissCharge: Int = 0,
    val dangerLevel: Float = 0f,
    val invincibleSec: Float = 0f,
    val phase: SurvivalPhase = SurvivalPhase.Warmup,
    val canvasWidth: Float = 0f,
    val canvasHeight: Float = 0f,
    val soundMuted: Boolean = false,
    val revivesUsed: Int = 0,
    val maxRevives: Int = 1,
    val reviveCost: Int = 20,
    val reviveMinSeconds: Int = 10,
) {
    val canRevive: Boolean
        get() = gameState == GameState.GAME_OVER &&
            reviveCost > 0 &&
            revivesUsed < maxRevives &&
            elapsedSec >= reviveMinSeconds
}

enum class SurvivalPhase {
    Warmup,
    Rush,
    Storm,
}

enum class GameState {
    IDLE,
    PLAYING,
    PAUSED,
    GAME_OVER,
    WIN,
}

@Immutable
data class SurviveThemeColors(
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val tertiaryContainer: Int,
    val onTertiaryContainer: Int,
    val neutralContainer: Int,
    val onNeutralContainer: Int,
    val errorContainer: Int,
    val onErrorContainer: Int,
    val player: Int,
    val surface: Int,
    val isDarkTheme: Boolean,
)
