/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.survive30s.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.arkivanov.essenty.lifecycle.doOnStop
import com.shifenmiao.storage.RemoteConfigStorage
import com.tencent.mmkv.MMKV
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.common.points.GamePointsAction
import com.wanbaohe.common.points.GamePointsManager
import com.wanbaohe.common.reward.GameRewardSessionManager
import com.wanbaohe.core.ui.review.ReviewPromptHost
import com.wanbaohe.core.ui.review.ReviewPromptTrigger
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.engine.android.EngineCommands
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.EngineSnapshot
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Survive30sComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted("onGoBack") val onGoBack: () -> Unit,
    @Assisted("onNavigateToAdWatch") val onNavigateToAdWatch: (() -> Unit)?,
    dispatchersHolder: DispatchersHolder,
    private val gameRewardSession: GameRewardSessionManager,
) : BaseComponent(dispatchersHolder, componentContext) {

    val engineController = EngineController(GAME_ID)

    private val mkv by lazy { MMKV.mmkvWithID("survive30s") }
    private val _uiState = MutableStateFlow(
        Survive30sUiState(
            bestTime = loadBestTime(),
            soundMuted = loadSoundMuted(),
            maxRevives = GamePointsManager.survive30sMaxRevives(),
            reviveCost = GamePointsManager.costFor(GamePointsAction.SURVIVE30S_REVIVE),
            reviveMinSeconds = GamePointsManager.survive30sReviveMinSeconds(),
        )
    )
    val uiState = _uiState.asStateFlow()
    private var reviveInFlight = false
    private var awaitingResetSnapshot = false
    private var awaitingResetFrames = 0
    private var lastViewportKey = ""
    private val dragPayloadBuffer = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)

    init {
        dispatchMute(_uiState.value.soundMuted)
        componentContext.lifecycle.doOnStop {
            GamePointsManager.flushPending()
        }
        componentContext.lifecycle.doOnDestroy {
            engineController.close()
            GamePointsManager.flushPending()
        }
    }

    fun updateViewport(width: Float, height: Float, safeTopNorm: Float, safeBottomNorm: Float) {
        if (width <= 0f || height <= 0f) return
        val key = "${width.toInt()}x${height.toInt()}:${(safeTopNorm * 1000).toInt()}:${(safeBottomNorm * 1000).toInt()}"
        if (key == lastViewportKey) return
        lastViewportKey = key
        _uiState.update { it.copy(canvasWidth = width, canvasHeight = height) }
        val payload = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(width)
            putFloat(height)
            putFloat(safeTopNorm)
            putFloat(safeBottomNorm)
        }
        engineController.dispatch(GAME_COMMAND_VIEWPORT, payload.array())
    }

    fun startGame() {
        reviveInFlight = false
        awaitingResetSnapshot = true
        awaitingResetFrames = 0
        _uiState.update {
            it.copy(
                gameState = GameState.PLAYING,
                elapsedSec = 0f,
                shieldCount = 0,
                nearMissCount = 0,
                nearMissCharge = 0,
                dangerLevel = 0f,
                invincibleSec = 0f,
                phase = SurvivalPhase.Warmup,
                isNewRecord = false,
                revivesUsed = 0,
                maxRevives = GamePointsManager.survive30sMaxRevives(),
                reviveCost = GamePointsManager.costFor(GamePointsAction.SURVIVE30S_REVIVE),
                reviveMinSeconds = GamePointsManager.survive30sReviveMinSeconds(),
            )
        }
        engineController.dispatch(EngineCommands.RESET)
        componentScope.launch {
            gameRewardSession.start(source = REWARD_SOURCE, bindingKey = REWARD_SOURCE)
        }
    }

    fun revive() {
        if (!_uiState.value.canRevive || reviveInFlight) return
        GamePointsManager.spend(
            action = GamePointsAction.SURVIVE30S_REVIVE,
            canProceed = { _uiState.value.canRevive && !reviveInFlight },
        ) {
            reviveInFlight = true
            awaitingResetSnapshot = false
            _uiState.update { it.copy(revivesUsed = it.revivesUsed + 1) }
            engineController.dispatch(GAME_COMMAND_REVIVE)
        }
    }

    fun pauseGame() {
        if (_uiState.value.gameState != GameState.PLAYING) return
        awaitingResetSnapshot = false
        engineController.setPaused(true)
    }

    fun resumeGame() {
        if (_uiState.value.gameState != GameState.PAUSED) return
        engineController.setPaused(false)
    }

    fun toggleSoundMuted() {
        val nextMuted = !_uiState.value.soundMuted
        saveSoundMuted(nextMuted)
        _uiState.update { it.copy(soundMuted = nextMuted) }
        dispatchMute(nextMuted)
    }

    fun updateOverlayDim(dimmed: Boolean) {
        val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(if (dimmed) 1f else 0f)
        }
        engineController.dispatch(GAME_COMMAND_OVERLAY_DIM, payload.array())
    }

    fun onDragStart() {
        engineController.dispatch(EngineCommands.POINTER_DOWN)
    }

    fun onDragDelta(dxPx: Float, dyPx: Float) {
        dragPayloadBuffer.clear()
        dragPayloadBuffer.putFloat(dxPx)
        dragPayloadBuffer.putFloat(dyPx)
        engineController.dispatch(GAME_COMMAND_DRAG_DELTA, dragPayloadBuffer.array())
    }

    fun onDragEnd() {
        engineController.dispatch(EngineCommands.POINTER_UP)
    }

    fun updateTheme(colors: SurviveThemeColors) {
        val payload = ByteBuffer.allocate(THEME_PAYLOAD_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(colors.primaryContainer)
            putInt(colors.onPrimaryContainer)
            putInt(colors.secondaryContainer)
            putInt(colors.onSecondaryContainer)
            putInt(colors.tertiaryContainer)
            putInt(colors.onTertiaryContainer)
            putInt(colors.neutralContainer)
            putInt(colors.onNeutralContainer)
            putInt(colors.errorContainer)
            putInt(colors.onErrorContainer)
            putInt(colors.player)
            putInt(colors.surface)
            putFloat(if (colors.isDarkTheme) 1f else 0f)
        }
        engineController.dispatch(GAME_COMMAND_THEME, payload.array())
    }

    fun updateSnapshot(snapshot: EngineSnapshot) {
        val previous = _uiState.value
        val gameState = GameState.entries.getOrElse(snapshot.integers[0]) { GameState.IDLE }
        // 仅忽略紧随 RESET 前残留的旧 IDLE 快照；任何非 IDLE 态或超 15 帧自动解锁，避免单向死锁
        if (awaitingResetSnapshot) {
            if (gameState == GameState.IDLE && ++awaitingResetFrames <= 15) return
            awaitingResetSnapshot = false
            awaitingResetFrames = 0
        }
        if (gameState != GameState.GAME_OVER) {
            reviveInFlight = false
        }
        val elapsed = snapshot.floats[0]
        val isNewTerminalState = gameState != previous.gameState
        val beatRecord = isNewTerminalState &&
            (gameState == GameState.GAME_OVER || gameState == GameState.WIN) &&
            elapsed > previous.bestTime &&
            elapsed >= 0.1f
        val bestTime = if (beatRecord) {
            saveBestTime(elapsed)
            elapsed
        } else {
            previous.bestTime
        }
        _uiState.update {
            it.copy(
                gameState = gameState,
                elapsedSec = elapsed,
                bestTime = bestTime,
                isNewRecord = if (beatRecord) true else it.isNewRecord,
                shieldCount = snapshot.integers[1],
                nearMissCount = snapshot.integers[2],
                nearMissCharge = snapshot.integers[3],
                dangerLevel = snapshot.floats[1],
                invincibleSec = snapshot.floats[2],
                phase = SurvivalPhase.entries.getOrElse(snapshot.integers[4]) { SurvivalPhase.Warmup },
            )
        }

        if (isNewTerminalState && gameState == GameState.WIN) {
            onWin()
        }
    }

    private fun onWin() {
        GamePointsManager.flushPending()
        val state = _uiState.value
        val winPoints = RemoteConfigStorage.getRemoteConfig().survive30sWinPoints ?: DEFAULT_WIN_POINTS
        val proofPayload = buildString {
            append("survive30s|")
            append("elapsed=").append((state.elapsedSec * 100f).toInt()).append('|')
            append("nearMiss=").append(state.nearMissCount).append('|')
            append("shield=").append(state.shieldCount).append('|')
            append("danger=").append((state.dangerLevel * 100f).toInt()).append('|')
            append("invincible=").append((state.invincibleSec * 100f).toInt())
        }
        gameRewardSession.claim(
            source = REWARD_SOURCE,
            bindingKey = REWARD_SOURCE,
            points = winPoints,
            desc = "Survive 30s clear reward",
            proofPayload = proofPayload,
            showToast = true,
        )
        ReviewPromptHost.notifySuccess(ReviewPromptTrigger.GAME_WIN)
    }

    private fun dispatchMute(muted: Boolean) {
        val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(if (muted) 1 else 0)
        }
        engineController.dispatch(GAME_COMMAND_MUTE, payload.array())
    }

    private fun loadBestTime(): Float = mkv.decodeFloat("best_time", 0f)

    private fun saveBestTime(time: Float) = mkv.encode("best_time", time)

    private fun loadSoundMuted(): Boolean = mkv.decodeBool("sound_muted", false)

    private fun saveSoundMuted(muted: Boolean) = mkv.encode("sound_muted", muted)

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            @Assisted("onGoBack") onGoBack: () -> Unit,
            @Assisted("onNavigateToAdWatch") onNavigateToAdWatch: (() -> Unit)?,
        ): Survive30sComponent
    }

    companion object {
        private const val GAME_ID = "survive30s"
        private const val REWARD_SOURCE = "survive_30s_game"
        private const val DEFAULT_WIN_POINTS = 100
        private const val GAME_COMMAND_THEME = 257
        private const val GAME_COMMAND_REVIVE = GAME_COMMAND_THEME + 1
        private const val GAME_COMMAND_VIEWPORT = GAME_COMMAND_THEME + 2
        private const val GAME_COMMAND_DRAG_DELTA = GAME_COMMAND_THEME + 3
        private const val GAME_COMMAND_MUTE = GAME_COMMAND_THEME + 4
        private const val GAME_COMMAND_OVERLAY_DIM = GAME_COMMAND_THEME + 5
        private const val THEME_PAYLOAD_BYTES = 52
    }
}
