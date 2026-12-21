/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.snake.component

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

class SnakeComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    dispatchersHolder: DispatchersHolder,
    internal val audio: com.shifenmiao.base.audio.NetworkAudioPlayer,
    private val gameRewardSession: GameRewardSessionManager,
) : BaseComponent(dispatchersHolder, componentContext) {

    val engineController = EngineController(GAME_ID)

    private val mkv by lazy { MMKV.mmkvWithID(MMKV_ID) }
    internal val infinite = MutableStateFlow(true)
    internal var arena = newArena()
    internal var arenaBest = mkv.decodeInt("arenaBest", 0)

    private fun newArena(): Arena {
        val config = RemoteConfigStorage.getRemoteConfig().gamePointsConfig
        return Arena(
            (config?.snakeArenaTargetLength ?: 300).coerceAtLeast(15),
            (config?.snakeArenaRewardPoints ?: SNAKE_DEFAULT_MILESTONE_REWARD_POINTS).coerceAtLeast(0),
        )
    }

    internal fun restartArena() {
        arena = newArena()
        ensureRewardSession()
    }

    internal fun switchGame() {
        if (!infinite.value && uiState.value.phase == SnakePhase.Playing) pause()
        infinite.value = !infinite.value
        ensureRewardSession()
    }

    internal fun finishArena() {
        if (arena.score > arenaBest) {
            arenaBest = arena.score
            mkv.encode("arenaBest", arenaBest)
        }
    }

    internal fun checkGoal() {
        val run = arena
        if (run.reached || run.hero.length < run.goal) return
        run.reached = true
        val config = RemoteConfigStorage.getRemoteConfig().gamePointsConfig
        val points = minOf(run.points, config?.snakeArenaRewardPoints ?: SNAKE_DEFAULT_MILESTONE_REWARD_POINTS)
        onMilestoneReward(points, run)
    }

    private var classicRun = 0L
    private var reviveInFlight = false
    private var lastViewAspect = 9f / 16f

    private val initialMode = SnakeMode.fromWire(mkv.decodeInt(KEY_SELECTED_MODE, SnakeMode.Classic.wireValue))
    private val initialSpeed = SnakeSpeed.fromWire(mkv.decodeInt(KEY_SPEED_LEVEL, SnakeSpeed.Normal.wireValue))
    private val initialMuted = mkv.decodeBool(KEY_SOUND_MUTED, false)
    private val initialShowDpad = mkv.decodeBool(KEY_SHOW_DPAD, false)

    private val _uiState = MutableStateFlow(
        SnakeUiState(
            bestScoreClassic = mkv.decodeInt(KEY_BEST_SCORE_CLASSIC, 0),
            bestScoreWrap = mkv.decodeInt(KEY_BEST_SCORE_WRAP, 0),
            bestLength = mkv.decodeInt(KEY_BEST_LENGTH, SNAKE_INITIAL_LENGTH).coerceAtLeast(SNAKE_INITIAL_LENGTH),
            mode = initialMode,
            speed = initialSpeed,
            soundMuted = initialMuted,
            showDpad = initialShowDpad,
            milestoneRewardPoints = resolveRewardPoints(),
            maxRevives = GamePointsManager.snakeMaxRevives(),
            reviveCost = GamePointsManager.costFor(GamePointsAction.SNAKE_REVIVE),
        )
    )
    val uiState = _uiState.asStateFlow()

    init {
        if (initialMode != SnakeMode.Classic) {
            dispatchMode(initialMode)
        }
        if (initialSpeed != SnakeSpeed.Normal) {
            dispatchSpeed(initialSpeed)
        }
        dispatchConfig(soundMuted = initialMuted, viewAspect = lastViewAspect)

        componentContext.lifecycle.doOnStop {
            GamePointsManager.flushPending()
        }
        componentContext.lifecycle.doOnDestroy {
            engineController.close()
            GamePointsManager.flushPending()
        }
        ensureRewardSession()
    }

    private fun ensureRewardSession(source: String = if (infinite.value) ARENA_SOURCE else REWARD_SOURCE) {
        componentScope.launch {
            gameRewardSession.ensureStarted(source = source, bindingKey = source)
        }
    }

    fun updateSnapshot(snapshot: EngineSnapshot) {
        val score = snapshot.integers[0]
        val length = snapshot.integers[1].coerceAtLeast(SNAKE_INITIAL_LENGTH)
        val phase = SnakePhase.entries.getOrElse(snapshot.integers[2]) { SnakePhase.Ready }
        val mode = SnakeMode.fromWire(snapshot.integers[3])
        val combo = snapshot.integers[4].coerceAtLeast(1)
        val foodsEaten = snapshot.integers[5]
        val awaitingInitialStart = snapshot.integers[6] != 0
        val bonusActive = snapshot.integers[7] != 0
        val speed = SnakeSpeed.fromWire(snapshot.integers[9])
        val rewardPoints = resolveRewardPoints()

        if (phase != SnakePhase.GameOver) {
            reviveInFlight = false
        }

        val previous = _uiState.value
        val enteredGameOver = phase == SnakePhase.GameOver && previous.phase != SnakePhase.GameOver
        val enteredVictory = phase == SnakePhase.Victory && previous.phase != SnakePhase.Victory

        var shouldClaimMilestone = false
        val updated = _uiState.updateAndGet { current ->
            val bestClassic = if (mode == SnakeMode.Classic) maxOf(current.bestScoreClassic, score) else current.bestScoreClassic
            val bestWrap = if (mode == SnakeMode.Wrap) maxOf(current.bestScoreWrap, score) else current.bestScoreWrap
            val bestLen = maxOf(current.bestLength, length)
            val prevModeBest = when (mode) {
                SnakeMode.Classic -> current.bestScoreClassic
                SnakeMode.Wrap -> current.bestScoreWrap
            }
            val brokeRecordNow = score > 0 && score > prevModeBest

            val reachedMilestoneNow = !current.milestoneClaimedInRun &&
                (length >= SNAKE_MILESTONE_TARGET_LENGTH || phase == SnakePhase.Victory)
            val claimedInRun = current.milestoneClaimedInRun || reachedMilestoneNow
            shouldClaimMilestone = reachedMilestoneNow

            val next = current.copy(
                score = score,
                bestScoreClassic = bestClassic,
                bestScoreWrap = bestWrap,
                bestLength = bestLen,
                length = length,
                foodsEaten = foodsEaten,
                combo = combo,
                comboProgress = snapshot.floats[0].coerceIn(0f, 1f),
                bonusActive = bonusActive,
                bonusSeconds = snapshot.floats[1].coerceAtLeast(0f),
                invincibleSeconds = snapshot.floats[2].coerceAtLeast(0f),
                elapsedSeconds = snapshot.floats[3].coerceAtLeast(0f),
                phase = phase,
                mode = mode,
                speed = speed,
                awaitingInitialStart = awaitingInitialStart,
                milestoneRewardPoints = rewardPoints,
                milestoneClaimedInRun = claimedInRun,
                isNewBestScore = current.isNewBestScore || brokeRecordNow,
                maxRevives = if (enteredGameOver) GamePointsManager.snakeMaxRevives() else current.maxRevives,
                reviveCost = if (enteredGameOver) GamePointsManager.costFor(GamePointsAction.SNAKE_REVIVE) else current.reviveCost,
            )
            if (next == current) current else next
        }

        if (updated.bestScoreClassic != previous.bestScoreClassic) {
            mkv.encode(KEY_BEST_SCORE_CLASSIC, updated.bestScoreClassic)
        }
        if (updated.bestScoreWrap != previous.bestScoreWrap) {
            mkv.encode(KEY_BEST_SCORE_WRAP, updated.bestScoreWrap)
        }
        if (updated.bestLength != previous.bestLength) {
            mkv.encode(KEY_BEST_LENGTH, updated.bestLength)
        }
        if (shouldClaimMilestone) {
            onMilestoneReward(rewardPoints)
        } else if (enteredVictory) {
            ReviewPromptHost.notifySuccess(ReviewPromptTrigger.GAME_WIN)
        }
    }

    private fun resolveRewardPoints(): Int =
        RemoteConfigStorage.getRemoteConfig().gamePointsConfig?.snakeClassicRewardPoints?.coerceAtLeast(0)
            ?: SNAKE_DEFAULT_MILESTONE_REWARD_POINTS

    private fun onMilestoneReward(points: Int, run: Arena? = null) {
        GamePointsManager.flushPending()
        if (points > 0) {
            val state = _uiState.value
            val proofPayload = if (run != null) {
                "snake|mode=arena|score=${run.score}|length=${run.hero.length}|foods=${run.foods}|elapsed=${(run.elapsed*10).toInt()}"
            } else buildString {
                append("snake|")
                append("mode=").append(state.mode.name.lowercase()).append('|')
                append("score=").append(state.score).append('|')
                append("length=").append(state.length).append('|')
                append("foods=").append(state.foodsEaten).append('|')
                append("elapsed=").append((state.elapsedSeconds * 10f).toInt())
            }
            val source = if (run == null) REWARD_SOURCE else ARENA_SOURCE
            val runId = classicRun
            gameRewardSession.claim(
                source = source,
                bindingKey = source,
                points = points,
                desc = "Snake length milestone reward",
                proofPayload = proofPayload,
                showToast = true,
                onSuccess = {
                    if (run == null && classicRun == runId) {
                        _uiState.updateAndGet { it.copy(justEarnedMilestoneReward = true) }
                    }
                    ensureRewardSession(source)
                },
            )
        }
        ReviewPromptHost.notifySuccess(ReviewPromptTrigger.GAME_WIN)
    }

    fun start() {
        ensureRewardSession()
        val phase = _uiState.value.phase
        if (phase == SnakePhase.GameOver || phase == SnakePhase.Victory) {
            resetRunTracking()
        }
        engineController.dispatch(GAME_COMMAND_START)
    }

    fun pause() = engineController.setPaused(true)

    fun resume() = engineController.setPaused(false)

    fun restart() {
        ensureRewardSession()
        resetRunTracking()
        engineController.dispatch(EngineCommands.RESET)
    }

    fun revive() {
        if (!_uiState.value.canRevive || reviveInFlight) return
        GamePointsManager.spend(
            action = GamePointsAction.SNAKE_REVIVE,
            canProceed = { _uiState.value.canRevive && !reviveInFlight },
        ) {
            reviveInFlight = true
            _uiState.updateAndGet { it.copy(revivesUsed = it.revivesUsed + 1) }
            engineController.dispatch(GAME_COMMAND_REVIVE)
        }
    }

    fun selectMode(mode: SnakeMode) {
        if (_uiState.value.phase == SnakePhase.Playing) return
        if (_uiState.value.mode == mode) return
        mkv.encode(KEY_SELECTED_MODE, mode.wireValue)
        resetRunTracking()
        _uiState.updateAndGet { it.copy(mode = mode) }
        dispatchMode(mode)
    }

    fun selectSpeed(speed: SnakeSpeed) {
        if (_uiState.value.speed == speed) return
        mkv.encode(KEY_SPEED_LEVEL, speed.wireValue)
        _uiState.updateAndGet { it.copy(speed = speed) }
        dispatchSpeed(speed)
    }

    fun sendDirection(direction: SnakeDirection) {
        val payload = ByteBuffer.allocate(INT_PAYLOAD_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(direction.wireValue)
        }
        engineController.dispatch(GAME_COMMAND_DIRECTION, payload.array())
    }

    fun toggleSoundMuted() {
        val nextMuted = !_uiState.value.soundMuted
        mkv.encode(KEY_SOUND_MUTED, nextMuted)
        _uiState.updateAndGet { it.copy(soundMuted = nextMuted) }
        dispatchConfig(soundMuted = nextMuted, viewAspect = lastViewAspect)
    }

    fun toggleShowDpad() {
        val nextShow = !_uiState.value.showDpad
        mkv.encode(KEY_SHOW_DPAD, nextShow)
        _uiState.updateAndGet { it.copy(showDpad = nextShow) }
    }

    fun updateViewAspect(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        val aspect = width.toFloat() / height.toFloat()
        if (kotlin.math.abs(aspect - lastViewAspect) < 0.02f) return
        lastViewAspect = aspect
        dispatchConfig(soundMuted = _uiState.value.soundMuted, viewAspect = aspect)
    }

    fun updateTheme(colors: SnakeThemeColors) {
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
            putInt(colors.primaryAccent)
            putInt(colors.secondaryAccent)
            putInt(colors.tertiaryAccent)
        }
        engineController.dispatch(GAME_COMMAND_THEME, payload.array())
    }

    private fun resetRunTracking() {
        classicRun++
        reviveInFlight = false
        _uiState.updateAndGet {
            it.copy(
                revivesUsed = 0,
                milestoneClaimedInRun = false,
                justEarnedMilestoneReward = false,
                isNewBestScore = false,
                maxRevives = GamePointsManager.snakeMaxRevives(),
                reviveCost = GamePointsManager.costFor(GamePointsAction.SNAKE_REVIVE),
            )
        }
    }

    private fun dispatchMode(mode: SnakeMode) {
        val payload = ByteBuffer.allocate(INT_PAYLOAD_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(mode.wireValue)
        }
        engineController.dispatch(GAME_COMMAND_SET_MODE, payload.array())
    }

    private fun dispatchSpeed(speed: SnakeSpeed) {
        val payload = ByteBuffer.allocate(INT_PAYLOAD_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(speed.wireValue)
        }
        engineController.dispatch(GAME_COMMAND_SET_SPEED, payload.array())
    }

    private fun dispatchConfig(soundMuted: Boolean, viewAspect: Float) {
        val payload = ByteBuffer.allocate(CONFIG_PAYLOAD_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(if (soundMuted) 1 else 0)
            putFloat(viewAspect)
        }
        engineController.dispatch(GAME_COMMAND_CONFIG, payload.array())
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
        ): SnakeComponent
    }

    private companion object {
        const val GAME_ID = "snake"
        const val ARENA_SOURCE = "snake_arena_game"
        const val REWARD_SOURCE = "snake_game"
        const val MMKV_ID = "snake"
        const val KEY_BEST_SCORE_CLASSIC = "best_score_classic"
        const val KEY_BEST_SCORE_WRAP = "best_score_wrap"
        const val KEY_BEST_LENGTH = "best_length"
        const val KEY_SELECTED_MODE = "selected_mode"
        const val KEY_SPEED_LEVEL = "speed_level"
        const val KEY_SOUND_MUTED = "sound_muted"
        const val KEY_SHOW_DPAD = "show_dpad"

        const val GAME_COMMAND_START = EngineCommands.GAME_SPECIFIC
        const val GAME_COMMAND_THEME = GAME_COMMAND_START + 1
        const val GAME_COMMAND_SET_MODE = GAME_COMMAND_THEME + 1
        const val GAME_COMMAND_DIRECTION = GAME_COMMAND_SET_MODE + 1
        const val GAME_COMMAND_REVIVE = GAME_COMMAND_DIRECTION + 1
        const val GAME_COMMAND_CONFIG = GAME_COMMAND_REVIVE + 1
        const val GAME_COMMAND_SET_SPEED = GAME_COMMAND_CONFIG + 1

        const val INT_PAYLOAD_BYTES = 4
        const val CONFIG_PAYLOAD_BYTES = 8
        const val THEME_PAYLOAD_BYTES = 64
    }
}
