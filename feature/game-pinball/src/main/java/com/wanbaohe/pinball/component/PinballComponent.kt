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

    private val _uiState = MutableStateFlow(
        PinballUiState(
            bestScore = mkv.decodeInt(KEY_BEST_SCORE, 0),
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

            val next = current.copy(
                score = score,
                bestScore = bestScore,
                combo = snapshot.integers[1],
                lives = snapshot.integers[2],
                remainingBricks = snapshot.integers[3],
                level = level,
                phase = phase,
                awaitingInitialStart = snapshot.integers[8] != 0,
                comboProgress = snapshot.floats[0].coerceIn(0f, 1f),
                ballCount = snapshot.integers[6].coerceAtLeast(1),
                enlargedBallCount = snapshot.integers[7],
                enlargeSeconds = snapshot.floats[1].coerceAtLeast(0f),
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
                    // 本轮核销完成后为下一轮预签会话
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
            _uiState.updateAndGet { it.copy(revivesUsed = it.revivesUsed + 1) }
            engineController.dispatch(GAME_COMMAND_REVIVE)
        }
    }

    fun selectLevel(level: Int) {
        if (_uiState.value.phase == PinballPhase.Playing) return
        reviveInFlight = false
        _uiState.updateAndGet {
            it.copy(
                revivesUsed = 0,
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
        const val KEY_CLEARED_LEVELS_MASK = "cleared_levels_mask"
        const val KEY_TOTAL_LEVEL_CLEARS = "total_level_clears"
        const val KEY_FULL_CLEAR_COUNT = "full_clear_count"
        const val GAME_COMMAND_THEME = 257
        const val GAME_COMMAND_SELECT_LEVEL = GAME_COMMAND_THEME + 1
        const val GAME_COMMAND_REVIVE = GAME_COMMAND_SELECT_LEVEL + 1
        const val THEME_PAYLOAD_BYTES = 64
        const val LEVEL_PAYLOAD_BYTES = 4
    }
}
