package com.wanbaohe.pinball.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.arkivanov.essenty.lifecycle.doOnStop
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.tencent.mmkv.MMKV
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
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PinballComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val gameRewardSession: GameRewardSessionManager,
) : BaseComponent(dispatchersHolder, componentContext) {
    val engineController = EngineController(GAME_ID)

    private val mkv by lazy { MMKV.mmkvWithID(MMKV_ID) }
    private var reviveInFlight = false
    private var lastViewportKey = ""
    private val pointerPayload = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
    private val nudgePayload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)

    private val _uiState = MutableStateFlow(
        PinballUiState(
            bestScore = mkv.decodeInt(KEY_BEST_SCORE, 0),
            soundMuted = mkv.decodeBool(KEY_SOUND_MUTED, false),
            viewMode = PinballViewMode.fromCode(mkv.decodeInt(KEY_VIEW_MODE, PinballViewMode.Mode2D.code)),
            clearedLevelsMask = mkv.decodeInt(KEY_CLEARED_LEVELS_MASK, 0) and PINBALL_ALL_LEVELS_MASK,
            totalLevelClears = mkv.decodeInt(KEY_TOTAL_LEVEL_CLEARS, 0),
            fullClearCount = mkv.decodeInt(KEY_FULL_CLEAR_COUNT, 0),
            fullClearRewardPoints = resolveRewardPoints(),
            maxRevives = GamePointsManager.pinballMaxRevives(),
            reviveCost = GamePointsManager.costFor(GamePointsAction.PINBALL_REVIVE),
        )
    )
    val uiState = _uiState.asStateFlow()

    init {
        dispatchMute(_uiState.value.soundMuted)
        dispatchViewMode(_uiState.value.viewMode)
        componentContext.lifecycle.doOnStop {
            GamePointsManager.flushPending()
        }
        componentContext.lifecycle.doOnDestroy {
            engineController.close()
            GamePointsManager.flushPending()
        }
        ensureRewardSession()
    }

    private fun ensureRewardSession() {
        componentScope.launch {
            gameRewardSession.ensureStarted(source = REWARD_SOURCE, bindingKey = REWARD_SOURCE)
        }
    }

    fun updateViewport(
        widthPx: Float,
        heightPx: Float,
        safeTopNorm: Float,
        safeBottomNorm: Float,
        fullBleed: Boolean,
        physicsHeightPx: Float,
    ) {
        if (widthPx <= 0f || heightPx <= 0f) return
        val key = "${widthPx.toInt()}x${heightPx.toInt()}:${(safeTopNorm * 1000).toInt()}:${(safeBottomNorm * 1000).toInt()}:$fullBleed:$physicsHeightPx"
        if (key == lastViewportKey) return
        lastViewportKey = key
        val payload = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(widthPx)
            putFloat(heightPx)
            putFloat(safeTopNorm)
            putFloat(safeBottomNorm)
            putFloat(if (fullBleed) 1f else 0f)
            putFloat(physicsHeightPx)
        }
        engineController.dispatch(GAME_COMMAND_VIEWPORT, payload.array())
    }

    fun setViewMode(mode: PinballViewMode) {
        if (_uiState.value.viewMode == mode) return
        mkv.encode(KEY_VIEW_MODE, mode.code)
        _uiState.update { it.copy(viewMode = mode) }
        dispatchViewMode(mode)
    }

    fun cycleViewMode() {
        setViewMode(_uiState.value.viewMode.next())
    }

    fun updateOverlayDim(dimmed: Boolean) {
        val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(if (dimmed) 1f else 0f)
        }
        engineController.dispatch(GAME_COMMAND_OVERLAY_DIM, payload.array())
    }

    fun toggleSoundMuted() {
        val nextMuted = !_uiState.value.soundMuted
        mkv.encode(KEY_SOUND_MUTED, nextMuted)
        _uiState.update { it.copy(soundMuted = nextMuted) }
        dispatchMute(nextMuted)
    }

    fun toggleFastForward() {
        setFastForward(!_uiState.value.fastForward)
    }

    fun setFastForward(enabled: Boolean) {
        if (_uiState.value.phase != PinballPhase.Playing && enabled) return
        _uiState.update { it.copy(fastForward = enabled) }
        val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(if (enabled) 1 else 0)
        }
        engineController.dispatch(GAME_COMMAND_FAST_FORWARD, payload.array())
    }

    fun onPointerPx(action: Int, xPx: Float, yPx: Float) {
        pointerPayload.clear()
        pointerPayload.putInt(action)
        pointerPayload.putFloat(xPx)
        pointerPayload.putFloat(yPx)
        engineController.dispatch(GAME_COMMAND_POINTER_PX, pointerPayload.array())
    }

    fun nudgePaddle(deltaWorldX: Float) {
        nudgePayload.clear()
        nudgePayload.putFloat(deltaWorldX)
        engineController.dispatch(GAME_COMMAND_PADDLE_NUDGE, nudgePayload.array())
    }

    fun updateSnapshot(snapshot: EngineSnapshot) {
        val phase = PinballPhase.entries.getOrElse(snapshot.integers[4]) { PinballPhase.Ready }
        val score = snapshot.integers[0]
        val level = snapshot.integers[5].coerceIn(1, PINBALL_MAX_LEVEL)
        val rewardPoints = resolveRewardPoints()

        if (phase != PinballPhase.GameOver) {
            reviveInFlight = false
        }
        val previous = _uiState.value
        val enteredGameOver = phase == PinballPhase.GameOver && previous.phase != PinballPhase.GameOver
        val updated = _uiState.updateAndGet { current ->
            val bestScore = maxOf(current.bestScore, score)
            val enteredLevelComplete =
                phase == PinballPhase.LevelComplete && current.phase != PinballPhase.LevelComplete
            var clearedMask = current.clearedLevelsMask
            var totalClears = current.totalLevelClears
            var fullClears = current.fullClearCount
            var earnedFullReward = if (phase == PinballPhase.LevelComplete) {
                current.justEarnedFullClearReward
            } else {
                false
            }

            if (enteredLevelComplete) {
                totalClears += 1
                clearedMask = (clearedMask or (1 shl (level - 1))) and PINBALL_ALL_LEVELS_MASK
                if (clearedMask == PINBALL_ALL_LEVELS_MASK) {
                    fullClears += 1
                    clearedMask = 0
                    earnedFullReward = rewardPoints > 0 &&
                        gameRewardSession.peekTicket(REWARD_SOURCE)?.source == REWARD_SOURCE
                }
            }

            val totalBricks = snapshot.integers[9].coerceAtLeast(snapshot.integers[3].coerceAtLeast(1))
            val next = current.copy(
                score = score,
                bestScore = bestScore,
                combo = snapshot.integers[1],
                maxCombo = snapshot.integers[13],
                lives = snapshot.integers[2],
                remainingBricks = snapshot.integers[3],
                totalBricks = totalBricks,
                level = level,
                levelElapsedSeconds = snapshot.integers[14].coerceAtLeast(0),
                phase = phase,
                awaitingInitialStart = snapshot.integers[8] != 0,
                fastForward = snapshot.integers[10] != 0,
                showFastForwardHint = snapshot.integers[11] != 0,
                comboProgress = snapshot.floats[0].coerceIn(0f, 1f),
                ballCount = snapshot.integers[6].coerceAtLeast(1),
                enlargedBallCount = snapshot.integers[7],
                enlargeSeconds = snapshot.floats[1].coerceAtLeast(0f),
                pierceSeconds = snapshot.floats[2].coerceAtLeast(0f),
                shieldCharges = snapshot.integers[12].coerceAtLeast(0),
                clearedLevelsMask = clearedMask,
                totalLevelClears = totalClears,
                fullClearCount = fullClears,
                fullClearRewardPoints = rewardPoints,
                justEarnedFullClearReward = earnedFullReward,
                revivesUsed = if (enteredLevelComplete) 0 else current.revivesUsed,
                maxRevives = if (enteredGameOver) GamePointsManager.pinballMaxRevives() else current.maxRevives,
                reviveCost = if (enteredGameOver) GamePointsManager.costFor(GamePointsAction.PINBALL_REVIVE) else current.reviveCost,
            )
            if (next == current) current else next
        }

        if (updated.bestScore != previous.bestScore) {
            mkv.encode(KEY_BEST_SCORE, updated.bestScore)
        }
        if (updated.totalLevelClears != previous.totalLevelClears) {
            mkv.encode(KEY_TOTAL_LEVEL_CLEARS, updated.totalLevelClears)
        }
        if (updated.clearedLevelsMask != previous.clearedLevelsMask) {
            mkv.encode(KEY_CLEARED_LEVELS_MASK, updated.clearedLevelsMask)
        }
        if (updated.fullClearCount != previous.fullClearCount) {
            mkv.encode(KEY_FULL_CLEAR_COUNT, updated.fullClearCount)
            onFullClearReward(rewardPoints)
        }
    }

    private fun resolveRewardPoints(): Int =
        RemoteConfigStorage.getRemoteConfig().boardGameWinRewardPoints
            ?: PINBALL_DEFAULT_FULL_CLEAR_REWARD_POINTS

    private fun onFullClearReward(points: Int) {
        GamePointsManager.flushPending()
        if (points > 0) {
            val state = _uiState.value
            val proofPayload = buildString {
                append("pinball|")
                append("score=").append(state.score).append('|')
                append("totalClears=").append(state.totalLevelClears).append('|')
                append("fullClears=").append(state.fullClearCount).append('|')
                append("lives=").append(state.lives).append('|')
                append("combo=").append(state.combo)
            }
            gameRewardSession.claim(
                source = REWARD_SOURCE,
                bindingKey = REWARD_SOURCE,
                points = points,
                desc = "Pinball 8-stage clear reward",
                proofPayload = proofPayload,
                showToast = true,
                onSuccess = {
                    ensureRewardSession()
                },
            )
        }
        ReviewPromptHost.notifySuccess(ReviewPromptTrigger.GAME_WIN)
    }

    fun launch() {
        ensureRewardSession()
        val phase = _uiState.value.phase
        if (phase == PinballPhase.GameOver || phase == PinballPhase.LevelComplete) {
            reviveInFlight = false
            _uiState.updateAndGet {
                it.copy(
                    revivesUsed = 0,
                    fastForward = false,
                    maxRevives = GamePointsManager.pinballMaxRevives(),
                    reviveCost = GamePointsManager.costFor(GamePointsAction.PINBALL_REVIVE),
                )
            }
        }
        engineController.dispatch(EngineCommands.GAME_SPECIFIC)
    }

    fun pause() = engineController.setPaused(true)

    fun resume() = engineController.setPaused(false)

    fun restart() {
        ensureRewardSession()
        reviveInFlight = false
        _uiState.updateAndGet {
            it.copy(
                revivesUsed = 0,
                fastForward = false,
                maxRevives = GamePointsManager.pinballMaxRevives(),
                reviveCost = GamePointsManager.costFor(GamePointsAction.PINBALL_REVIVE),
            )
        }
        engineController.dispatch(EngineCommands.RESET)
    }

    fun revive() {
        if (!_uiState.value.canRevive || reviveInFlight) return
        GamePointsManager.spend(
            action = GamePointsAction.PINBALL_REVIVE,
            canProceed = { _uiState.value.canRevive && !reviveInFlight },
        ) {
            reviveInFlight = true
            _uiState.updateAndGet { it.copy(revivesUsed = it.revivesUsed + 1, fastForward = false) }
            engineController.dispatch(GAME_COMMAND_REVIVE)
        }
    }

    fun selectLevel(level: Int) {
        if (_uiState.value.phase == PinballPhase.Playing) return
        reviveInFlight = false
        _uiState.updateAndGet {
            it.copy(
                revivesUsed = 0,
                fastForward = false,
                maxRevives = GamePointsManager.pinballMaxRevives(),
                reviveCost = GamePointsManager.costFor(GamePointsAction.PINBALL_REVIVE),
            )
        }
        val payload = ByteBuffer.allocate(LEVEL_PAYLOAD_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(level.coerceIn(1, PINBALL_MAX_LEVEL))
        }
        engineController.dispatch(GAME_COMMAND_SELECT_LEVEL, payload.array())
    }

    fun updateTheme(colors: PinballThemeColors) {
        val payload = ByteBuffer.allocate(THEME_PAYLOAD_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(colors.border)
            putInt(colors.borderInk)
            putInt(colors.primaryContainer)
            putInt(colors.onPrimaryContainer)
            putInt(colors.secondaryContainer)
            putInt(colors.onSecondaryContainer)
            putInt(colors.tertiaryContainer)
            putInt(colors.onTertiaryContainer)
            putInt(colors.neutralContainer)
            putInt(colors.onNeutralContainer)
            putInt(colors.errorContainer)
            putInt(colors.errorInk)
            putInt(colors.onErrorContainer)
            putInt(colors.ball)
            putInt(colors.enlargedBall)
            putInt(colors.paddle)
        }
        engineController.dispatch(GAME_COMMAND_THEME, payload.array())

        val surfacePayload = ByteBuffer.allocate(SURFACE_THEME_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(colors.surface)
            putFloat(if (colors.isDarkTheme) 1f else 0f)
        }
        engineController.dispatch(GAME_COMMAND_SURFACE_THEME, surfacePayload.array())
    }

    private fun dispatchMute(muted: Boolean) {
        val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(if (muted) 1 else 0)
        }
        engineController.dispatch(GAME_COMMAND_MUTE, payload.array())
    }

    private fun dispatchViewMode(mode: PinballViewMode) {
        val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(mode.code)
        }
        engineController.dispatch(GAME_COMMAND_VIEW_MODE, payload.array())
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
        ): PinballComponent
    }

    private companion object {
        const val GAME_ID = "pinball"
        const val REWARD_SOURCE = "pinball_game"
        const val MMKV_ID = "pinball"
        const val KEY_BEST_SCORE = "best_score"
        const val KEY_SOUND_MUTED = "sound_muted"
        const val KEY_VIEW_MODE = "view_mode"
        const val KEY_CLEARED_LEVELS_MASK = "cleared_levels_mask"
        const val KEY_TOTAL_LEVEL_CLEARS = "total_level_clears"
        const val KEY_FULL_CLEAR_COUNT = "full_clear_count"
        const val GAME_COMMAND_THEME = 257
        const val GAME_COMMAND_SELECT_LEVEL = GAME_COMMAND_THEME + 1
        const val GAME_COMMAND_REVIVE = GAME_COMMAND_SELECT_LEVEL + 1
        const val GAME_COMMAND_VIEWPORT = GAME_COMMAND_REVIVE + 1
        const val GAME_COMMAND_MUTE = GAME_COMMAND_VIEWPORT + 1
        const val GAME_COMMAND_OVERLAY_DIM = GAME_COMMAND_MUTE + 1
        const val GAME_COMMAND_SURFACE_THEME = GAME_COMMAND_OVERLAY_DIM + 1
        const val GAME_COMMAND_FAST_FORWARD = GAME_COMMAND_SURFACE_THEME + 1
        const val GAME_COMMAND_POINTER_PX = GAME_COMMAND_FAST_FORWARD + 1
        const val GAME_COMMAND_PADDLE_NUDGE = GAME_COMMAND_POINTER_PX + 1
        const val GAME_COMMAND_VIEW_MODE = GAME_COMMAND_PADDLE_NUDGE + 1
        const val THEME_PAYLOAD_BYTES = 64
        const val SURFACE_THEME_BYTES = 8
        const val LEVEL_PAYLOAD_BYTES = 4
    }
}
