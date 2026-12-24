/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.iching.component

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.arkivanov.essenty.lifecycle.doOnStart
import com.arkivanov.essenty.lifecycle.doOnStop
import com.shifenmiao.base.audio.NetworkAudioPlayer
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.EngineSnapshot
import com.wanbaohe.iching.R
import com.wanbaohe.iching.data.IChingHistoryRecord
import com.wanbaohe.iching.data.IChingHistoryRepository
import com.wanbaohe.iching.data.IChingSoundSettings
import com.wanbaohe.iching.domain.HexagramGenerator
import com.wanbaohe.iching.domain.IChingInterpretationService
import com.wanbaohe.iching.domain.IChingTextLibrary
import com.wanbaohe.iching.model.DivinationResult
import com.wanbaohe.iching.model.HexagramLine
import com.wanbaohe.iching.model.InterpretationStyle
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val LINEAR_SHAKE_THRESHOLD = 11.5f
private const val SHAKE_COOLDOWN_MS = 1_100L
private const val TOSS_DURATION_MS = 920L
private const val QUICK_CAST_STEP_MS = 260L

/** 流式内容刷新到 UI 的最小间隔，避免逐字触发整页 Markdown 重组 */
private const val STREAM_UI_EMIT_INTERVAL_MS = 80L

/** 第六爻落定后,先让铜钱声落地再起磬声,两声叠一起会糊 */
private const val REVEAL_DELAY_MS = 320L

/** 第六爻成卦高潮过场时长（与 C++ 3D 舞台收束上浮 + 坛面全环波纹对齐） */
private const val REVEAL_CLIMAX_MS = 460L

/** 铜钱落桌时摇卦声淡出的时长,与铜钱声交叉着走,不要硬掐断 */
private const val SHAKE_FADE_OUT_MS = 220L

/** AI 解读积分来源标识 */
private const val AI_INTERPRET_SOURCE = "iching_ai_interpretation"

/** 积分预估余量倍数,与 BaseUtils.canConsumePoints 口径一致 */
private const val POINTS_ESTIMATE_MARGIN = 3

// 与 feature/iching-divination/native/IChingScene.cpp 中 IChingCommand 对齐
private const val CMD_SET_THEME = 256
private const val CMD_START_TOSS = 257
private const val CMD_SET_IDLE = 258
private const val CMD_SET_LANDED = 259
private const val CMD_ORBIT_DELTA = 260
private const val CMD_TRIGGER_NUDGE = 261
private const val CMD_SET_FRAMING = 262
private const val CMD_SET_AUDIO_ENABLED = 263
private const val CMD_START_REVEAL = 264

enum class IChingPage { CAST, RESULT }

sealed interface CastingStage {
    data object Idle : CastingStage

    /** 铜钱在空中翻转,completed 为已落定爻数,pendingCoins 为本爻即将落定的真实三枚正反 */
    data class Tossing(
        val completed: Int,
        val pendingCoins: List<Boolean>,
        val tossId: Int,
        val durationMs: Long = TOSS_DURATION_MS,
    ) : CastingStage

    /** 铜钱落地,显示已出爻,completed 为已出爻数 */
    data class Casting(val completed: Int) : CastingStage

    /** 第六爻落定后的 460ms 成卦高潮过场：HUD 淡出，三钱收束上浮，坛面六段光环全亮 */
    data class Revealing(val completed: Int = 6) : CastingStage

    data class Success(val result: DivinationResult) : CastingStage
    data class Error(val message: String) : CastingStage
}

data class IChingUiState(
    val page: IChingPage = IChingPage.CAST,
    val question: String = "",
    val stage: CastingStage = CastingStage.Idle,
    val lines: List<HexagramLine> = emptyList(),
    val result: DivinationResult? = null,
    val selectedStyle: InterpretationStyle = InterpretationStyle.CLASSICAL,
    val aiContent: String = "",
    /** 深度思考内容快照(仅展示不落库;成功后保留至重新起卦/重新生成) */
    val aiReasoning: String = "",
    val isGeneratingAI: Boolean = false,
    val aiError: String? = null,
    val currentRecordId: String? = null,
    /** AI 解读积分预估(与积分闸门口径一致),供按钮旁展示成本 */
    val aiPointsEstimate: Int = 0,
    val isQuickCasting: Boolean = false,
)

class IChingDivinationComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted initialRecordId: String?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted private val onNavigate: (Screen) -> Unit,
    @ApplicationContext private val appContext: Context,
    private val generator: HexagramGenerator,
    private val interpretationService: IChingInterpretationService,
    private val historyRepository: IChingHistoryRepository,
    private val textLibrary: IChingTextLibrary,
    private val soundSettings: IChingSoundSettings,
    private val activityLogRecorder: ActivityLogRecorder,
    private val audioPlayer: NetworkAudioPlayer,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    companion object {
        /**
         * 音效托管在 R2(bucket onebox-images 的 audio/iching/ 路径),国内海外同地址。
         * 合成脚本与源文件见 onebox-doc/audio/iching/。
         */
        private const val SOUND_BASE = "https://images.oneboxable.com/audio/iching"
        private const val SOUND_SHAKE = "$SOUND_BASE/shake.ogg"
        private const val SOUND_COIN = "$SOUND_BASE/coin.ogg"
        private const val SOUND_REVEAL = "$SOUND_BASE/reveal.ogg"
        private val ALL_SOUNDS = listOf(SOUND_SHAKE, SOUND_COIN, SOUND_REVEAL)
    }

    /** C++20 3D SDF 铜钱舞台控制器；若运行环境不支持原生库则优雅降级为 Compose 2D 铜钱 */
    val engineController: EngineController? = runCatching {
        EngineController("iching_divination")
    }.getOrNull()

    private val _uiState = MutableStateFlow(IChingUiState())
    val uiState = _uiState.asStateFlow()
    private val _soundEnabled = MutableStateFlow(soundSettings.isEnabled())
    val soundEnabled = _soundEnabled.asStateFlow()
    private var returnToPreviousScreen = initialRecordId != null
    private var initialLoadJob: Job? = null
    private var castingJob: Job? = null
    private var aiJob: Job? = null
    private var tossCounter = 0

    /** 当前卦象会话内各风格已生成的 AI 解读缓存(content, reasoning)，切换回已生成风格可秒切 */
    private val styleCache = mutableMapOf<InterpretationStyle, Pair<String, String>>()

    @Volatile
    private var isDestroyed = false

    @Volatile
    private var isQuestionFocused = false

    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val linearAccelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val fallbackAccelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gravity = FloatArray(3)
    private var gravityInitialized = false
    private var lastShakeMs = 0L
    private var sensorRegistered = false

    private val shakeListener = object : SensorEventListener {
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

        override fun onSensorChanged(event: SensorEvent) {
            if (isQuestionFocused || _uiState.value.page != IChingPage.CAST) return
            val linearForce = if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
                val (x, y, z) = event.values
                sqrt(x * x + y * y + z * z)
            } else {
                val alpha = 0.8f
                if (!gravityInitialized) {
                    gravity[0] = event.values[0]
                    gravity[1] = event.values[1]
                    gravity[2] = event.values[2]
                    gravityInitialized = true
                } else {
                    gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                    gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                    gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]
                }
                val lx = event.values[0] - gravity[0]
                val ly = event.values[1] - gravity[1]
                val lz = event.values[2] - gravity[2]
                sqrt(lx * lx + ly * ly + lz * lz)
            }
            val now = System.currentTimeMillis()
            if (linearForce > LINEAR_SHAKE_THRESHOLD && now - lastShakeMs > SHAKE_COOLDOWN_MS) {
                lastShakeMs = now
                startCasting()
            }
        }
    }

    init {
        dispatchAudioEnabled(_soundEnabled.value)
        componentScope.launch { textLibrary.warmUp() }
        componentScope.launch { ALL_SOUNDS.forEach { audioPlayer.warmUp(it) } }
        if (initialRecordId != null) {
            initialLoadJob = componentScope.launch {
                textLibrary.warmUp()
                val record = historyRepository.findOrLoad(initialRecordId)
                val result = record?.let { runCatching { it.toResult(generator) }.getOrNull() }
                if (result != null && record != null && !isDestroyed) {
                    val savedStyle = InterpretationStyle.entries.firstOrNull {
                        it.key == record.interpretationStyle
                    } ?: InterpretationStyle.CLASSICAL
                    var applied = false
                    _uiState.update { current ->
                        // 若用户在异步加载完成前已主动开始新起卦，则不覆盖当前状态
                        if (current.page != IChingPage.CAST ||
                            current.stage !is CastingStage.Idle ||
                            current.lines.isNotEmpty()
                        ) {
                            return@update current
                        }
                        applied = true
                        current.copy(
                            page = IChingPage.RESULT,
                            question = result.question,
                            stage = CastingStage.Success(result),
                            lines = result.lines,
                            result = result,
                            selectedStyle = savedStyle,
                            aiContent = record.aiContent,
                            currentRecordId = record.id,
                            aiPointsEstimate = estimatePoints(result),
                        )
                    }
                    if (applied) {
                        engineController?.setPaused(true)
                        styleCache.clear()
                        if (record.aiContent.isNotBlank()) {
                            styleCache[savedStyle] = record.aiContent to ""
                        }
                    }
                } else {
                    returnToPreviousScreen = false
                }
            }
        }
        componentContext.lifecycle.doOnStart {
            if (_uiState.value.page == IChingPage.CAST) {
                engineController?.setPaused(false)
            }
            if (!sensorRegistered) {
                val targetSensor = linearAccelerometer ?: fallbackAccelerometer
                targetSensor?.let {
                    gravityInitialized = false
                    sensorManager.registerListener(shakeListener, it, SensorManager.SENSOR_DELAY_GAME)
                    sensorRegistered = true
                }
            }
        }
        componentContext.lifecycle.doOnStop {
            engineController?.setPaused(true)
            sensorManager.unregisterListener(shakeListener)
            sensorRegistered = false
        }
        componentContext.lifecycle.doOnDestroy {
            isDestroyed = true
            initialLoadJob?.cancel()
            castingJob?.cancel()
            aiJob?.cancel()
            sensorManager.unregisterListener(shakeListener)
            audioPlayer.stopBackground()
            audioPlayer.stopEffect()
            engineController?.close()
        }
    }

    fun setEnginePaused(paused: Boolean) {
        engineController?.setPaused(paused)
    }

    fun updateThemePayload(payload: ByteArray) {
        engineController?.dispatchPayload(CMD_SET_THEME, payload)
    }

    fun updateFraming(offsetX: Float, offsetY: Float, distScale: Float) {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(offsetX)
            .putFloat(offsetY)
            .putFloat(distScale)
        engineController?.dispatchPayload(CMD_SET_FRAMING, buf.array())
    }

    fun orbit3D(deltaYaw: Float, deltaPitch: Float, zoomFactor: Float = 1f) {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(deltaYaw)
            .putFloat(deltaPitch)
            .putFloat(zoomFactor)
        engineController?.dispatchPayload(CMD_ORBIT_DELTA, buf.array())
    }

    fun nudge3D() {
        engineController?.dispatchPayload(CMD_TRIGGER_NUDGE, ByteArray(0))
    }

    fun onEngineSnapshot(@Suppress("UNUSED_PARAMETER") snapshot: EngineSnapshot) = Unit

    private fun dispatchStartToss(coins: List<Boolean>, durationMs: Long, completedLines: Int) {
        val buf = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(if (coins.getOrElse(0) { true }) 1 else 0)
            .putInt(if (coins.getOrElse(1) { true }) 1 else 0)
            .putInt(if (coins.getOrElse(2) { true }) 1 else 0)
            .putInt(durationMs.toInt())
            .putInt(completedLines)
        engineController?.dispatchPayload(CMD_START_TOSS, buf.array())
    }

    private fun dispatchLanded(coins: List<Boolean>, completedLines: Int) {
        val buf = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(if (coins.getOrElse(0) { true }) 1 else 0)
            .putInt(if (coins.getOrElse(1) { true }) 1 else 0)
            .putInt(if (coins.getOrElse(2) { true }) 1 else 0)
            .putInt(completedLines)
        engineController?.dispatchPayload(CMD_SET_LANDED, buf.array())
    }

    private fun dispatchIdle() {
        engineController?.dispatchPayload(CMD_SET_IDLE, ByteArray(0))
    }

    private fun dispatchStartReveal() {
        engineController?.dispatchPayload(CMD_START_REVEAL, ByteArray(0))
    }

    private fun dispatchAudioEnabled(enabled: Boolean) {
        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(if (enabled) 1 else 0)
        engineController?.dispatchPayload(CMD_SET_AUDIO_ENABLED, buf.array())
    }

    fun setQuestionFocused(focused: Boolean) {
        isQuestionFocused = focused
    }

    fun setQuestion(value: String) {
        if (value.length <= 100 && _uiState.value.stage is CastingStage.Idle) {
            _uiState.update { it.copy(question = value) }
        }
    }

    fun selectStyle(style: InterpretationStyle) {
        val state = _uiState.value
        if (state.isGeneratingAI || state.selectedStyle == style) return
        val cached = styleCache[style]
        if (cached != null) {
            _uiState.update {
                it.copy(
                    selectedStyle = style,
                    aiContent = cached.first,
                    aiReasoning = cached.second,
                    aiError = null,
                )
            }
            return
        }
        _uiState.update { it.copy(selectedStyle = style) }
        // 已有解读或处于错误态时，切换风格立即按新风格重新解读，避免点击无反馈
        if (state.result != null && (state.aiContent.isNotBlank() || state.aiError != null)) {
            generateAIInterpretation()
        }
    }

    fun editQuestion() {
        castingJob?.cancel()
        audioPlayer.stopBackground()
        dispatchIdle()
        _uiState.update {
            it.copy(
                stage = CastingStage.Idle,
                lines = emptyList(),
                isQuickCasting = false,
            )
        }
    }

    fun startCasting() {
        val state = _uiState.value
        if (state.stage is CastingStage.Tossing || state.stage is CastingStage.Revealing || state.lines.size >= 6 || state.isQuickCasting) return
        initialLoadJob?.cancel()
        castingJob?.cancel()
        castingJob = componentScope.launch {
            try {
                castSingleLine(durationMs = TOSS_DURATION_MS)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (throwable: Throwable) {
                _uiState.update {
                    it.copy(
                        stage = CastingStage.Error(
                            throwable.message?.takeIf(String::isNotBlank)
                                ?: appContext.getString(R.string.iching_cast_failed)
                        ),
                        isQuickCasting = false,
                    )
                }
            }
        }
    }

    fun quickCastAll() {
        val state = _uiState.value
        if (state.stage is CastingStage.Tossing || state.stage is CastingStage.Revealing || state.lines.size >= 6 || state.isQuickCasting) return
        initialLoadJob?.cancel()
        castingJob?.cancel()
        castingJob = componentScope.launch {
            try {
                _uiState.update { it.copy(isQuickCasting = true) }
                while (_uiState.value.lines.size < 6) {
                    castSingleLine(durationMs = 540L)
                    if (_uiState.value.lines.size < 6) {
                        delay(QUICK_CAST_STEP_MS)
                    }
                }
            } catch (cancelled: CancellationException) {
                _uiState.update { it.copy(isQuickCasting = false) }
                throw cancelled
            } catch (throwable: Throwable) {
                _uiState.update {
                    it.copy(
                        stage = CastingStage.Error(
                            throwable.message?.takeIf(String::isNotBlank)
                                ?: appContext.getString(R.string.iching_cast_failed)
                        ),
                        isQuickCasting = false,
                    )
                }
            }
        }
    }

    private suspend fun castSingleLine(durationMs: Long) {
        val nextLine = generator.tossLine()
        val currentTossId = ++tossCounter
        val completedBefore = _uiState.value.lines.size
        dispatchStartToss(nextLine.coins, durationMs, completedBefore)
        _uiState.update {
            it.copy(
                stage = CastingStage.Tossing(
                    completed = completedBefore,
                    pendingCoins = nextLine.coins,
                    tossId = currentTossId,
                    durationMs = durationMs,
                ),
                aiContent = "",
                aiReasoning = "",
                aiError = null,
            )
        }
        if (_soundEnabled.value) playSound(SOUND_SHAKE, isBackground = true)
        delay(durationMs)
        val lines = _uiState.value.lines + nextLine
        dispatchLanded(nextLine.coins, lines.size)
        _uiState.update { it.copy(lines = lines, stage = CastingStage.Casting(lines.size)) }
        audioPlayer.fadeOutBackground(SHAKE_FADE_OUT_MS)
        if (_soundEnabled.value) {
            playSound(SOUND_COIN)
            if (lines.size == 6) {
                playSound(SOUND_REVEAL, delayMillis = REVEAL_DELAY_MS)
            }
        }
        if (lines.size == 6) {
            val revealStartedAt = System.currentTimeMillis()
            dispatchStartReveal()
            _uiState.update { it.copy(stage = CastingStage.Revealing(6)) }
            textLibrary.warmUp()
            val result = generator.create(_uiState.value.question, lines)
            val record = IChingHistoryRecord.from(result)
            try {
                historyRepository.append(record)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // 落库失败不阻断结果页展示
            }
            styleCache.clear()
            recordActivityLog(record = record, result = result, actionType = "CAST")
            val remainingRevealMs = REVEAL_CLIMAX_MS - (System.currentTimeMillis() - revealStartedAt)
            if (remainingRevealMs > 0L) {
                delay(remainingRevealMs)
            }
            engineController?.setPaused(true)
            _uiState.update {
                it.copy(
                    page = IChingPage.RESULT,
                    stage = CastingStage.Success(result),
                    result = result,
                    currentRecordId = record.id,
                    aiPointsEstimate = estimatePoints(result),
                    isQuickCasting = false,
                )
            }
        }
    }

    private fun recordActivityLog(
        record: IChingHistoryRecord,
        result: DivinationResult,
        actionType: String,
    ) {
        componentScope.launch {
            val primaryText = textLibrary.hexagram(result.primary.number)
            val appTitle = appContext.getString(com.shifenmiao.core.R.string.iching_divination_title)
            val title = appContext.getString(R.string.iching_activity_cast_title, primaryText.name)
            val desc = result.question.ifBlank { primaryText.summary.ifBlank { primaryText.judgment } }
            activityLogRecorder.recordIChing(
                recordId = record.id,
                primaryNumber = result.primary.number,
                actionType = actionType,
                title = title,
                description = desc,
                appTitle = appTitle,
            )
        }
    }

    private fun playSound(url: String, isBackground: Boolean = false, delayMillis: Long = 0L) {
        componentScope.launch {
            runCatching {
                if (delayMillis > 0L) delay(delayMillis)
                if (isBackground) audioPlayer.playBackground(url) else audioPlayer.playEffect(url)
            }
        }
    }

    fun toggleSound() {
        val enabled = !_soundEnabled.value
        soundSettings.setEnabled(enabled)
        _soundEnabled.value = enabled
        dispatchAudioEnabled(enabled)
        if (!enabled) {
            audioPlayer.stopBackground()
            audioPlayer.stopEffect()
        }
    }

    fun generateAIInterpretation() {
        val state = _uiState.value
        val result = state.result ?: return
        if (state.isGeneratingAI) return
        val expectedRecordId = state.currentRecordId
        val style = state.selectedStyle
        withAiGate(result, expectedRecordId) {
            doGenerateAIInterpretation(result = result, style = style)
        }
    }

    fun stopAIInterpretation() {
        val state = _uiState.value
        if (!state.isGeneratingAI) return
        aiJob?.cancel()
        aiJob = null
        val partial = state.aiContent.trim()
        val recordId = state.currentRecordId
        val style = state.selectedStyle
        _uiState.update { it.copy(isGeneratingAI = false) }
        if (partial.isNotBlank() && recordId != null) {
            componentScope.launch {
                try {
                    historyRepository.updateAIContent(recordId, partial, style.key)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    // 落库失败不阻断界面状态
                }
            }
        }
    }

    private fun withAiGate(
        result: DivinationResult,
        expectedRecordId: String?,
        action: () -> Unit,
    ) {
        if (isDestroyed || !isCurrentResult(expectedRecordId, result)) return
        ActionUtils.ensureLoginAndCheckPoints(
            source = AI_INTERPRET_SOURCE,
            point = estimatePoints(result),
            onPointsFailure = {
                if (!isDestroyed) {
                    AppEventBus.emit(
                        MainClickEvent(
                            from = MainClickEventFrom.ICHING,
                            type = MainShowType.BUY_COFFEE,
                        )
                    )
                }
            },
            onSuccess = {
                if (!isDestroyed && isCurrentResult(expectedRecordId, result)) {
                    action()
                }
            },
        )
    }

    private fun estimatePoints(result: DivinationResult): Int =
        BaseUtils.tokenToPoints(
            StringUtils.calculateTokens(interpretationService.buildInput(result))
        ) * POINTS_ESTIMATE_MARGIN

    fun hexagramText(number: Int) = textLibrary.hexagram(number)

    fun trigramName(code: Int) = textLibrary.trigramName(code)

    val currentLocaleTag: String get() = textLibrary.currentLocaleTag

    private fun doGenerateAIInterpretation(result: DivinationResult, style: InterpretationStyle) {
        val recordId = _uiState.value.currentRecordId
        val previousContent = _uiState.value.aiContent
        aiJob?.cancel()
        aiJob = componentScope.launch {
            _uiState.update {
                it.copy(isGeneratingAI = true, aiError = null, aiContent = "", aiReasoning = "")
            }
            var lastContentEmitAt = 0L
            var lastReasoningEmitAt = 0L
            var latestReasoning = ""
            interpretationService.interpret(
                result = result,
                style = style,
                onDelta = { partial ->
                    if (isCurrentResult(recordId, result)) {
                        val now = System.currentTimeMillis()
                        if (now - lastContentEmitAt >= STREAM_UI_EMIT_INTERVAL_MS) {
                            lastContentEmitAt = now
                            _uiState.update { it.copy(aiContent = partial) }
                        }
                    }
                },
                onReasoningDelta = { partial ->
                    latestReasoning = partial
                    if (isCurrentResult(recordId, result)) {
                        val now = System.currentTimeMillis()
                        if (now - lastReasoningEmitAt >= STREAM_UI_EMIT_INTERVAL_MS) {
                            lastReasoningEmitAt = now
                            _uiState.update { it.copy(aiReasoning = partial) }
                        }
                    }
                },
            ).fold(
                onSuccess = { content ->
                    if (!isCurrentResult(recordId, result)) return@fold
                    styleCache[style] = content to latestReasoning
                    if (recordId != null) {
                        try {
                            historyRepository.updateAIContent(recordId, content, style.key)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Throwable) {
                            // 落库失败不阻断界面展示
                        }
                        val record = historyRepository.find(recordId)
                        if (record != null) {
                            recordActivityLog(record = record, result = result, actionType = "AI_INTERPRET")
                        }
                    }
                    _uiState.update {
                        it.copy(
                            aiContent = content,
                            aiReasoning = latestReasoning,
                            isGeneratingAI = false,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    if (!isCurrentResult(recordId, result)) return@fold
                    _uiState.update {
                        it.copy(
                            isGeneratingAI = false,
                            aiError = error.message?.takeIf(String::isNotBlank)
                                ?: appContext.getString(R.string.iching_ai_error),
                            aiContent = previousContent,
                            aiReasoning = "",
                        )
                    }
                },
            )
        }
    }

    fun buildShareText(result: DivinationResult, aiContent: String = _uiState.value.aiContent): String {
        val primary = textLibrary.hexagram(result.primary.number)
        val primaryGlyph = hexagramUnicodeSymbol(result.primary.number)
        return buildString {
            appendLine("$primaryGlyph ${appContext.getString(R.string.iching_hexagram_number, result.primary.number)} · ${primary.name}".trim())
            if (result.question.isNotBlank()) {
                appendLine("${appContext.getString(R.string.iching_question_label)}: ${result.question}")
            }
            if (primary.summary.isNotBlank()) {
                appendLine()
                appendLine(primary.summary)
            }
            if (primary.advice.isNotBlank()) {
                appendLine(primary.advice)
            }
            if (primary.judgment.isNotBlank()) {
                appendLine()
                appendLine(primary.judgment)
            }
            result.changed?.let { changed ->
                val changedText = textLibrary.hexagram(changed.number)
                val changedGlyph = hexagramUnicodeSymbol(changed.number)
                appendLine()
                appendLine("${appContext.getString(R.string.iching_changed_hexagram)}: $changedGlyph ${changedText.name}".trim())
            }
            if (aiContent.isNotBlank()) {
                appendLine()
                append(aiContent.trim())
            }
        }.trim()
    }

    private fun hexagramUnicodeSymbol(number: Int): String =
        if (number in 1..64) (0x4DC0 + (number - 1)).toChar().toString() else ""

    fun shareAsCard() {
        val state = _uiState.value
        val result = state.result ?: return
        onNavigate(Screen.TextCard(initialText = buildShareText(result, state.aiContent)))
    }

    fun askFollowUp() {
        val state = _uiState.value
        val result = state.result ?: return
        val primary = textLibrary.hexagram(result.primary.number)
        val excerpt = state.aiContent.trim().take(400)
        val contextPrompt = buildString {
            appendLine(interpretationService.buildInput(result))
            if (excerpt.isNotBlank()) {
                appendLine()
                append(excerpt)
                if (state.aiContent.trim().length > 400) append("…")
            }
        }
        onNavigate(
            Screen.AiChatScreen(
                conversation = Conversation(
                    title = appContext.getString(R.string.iching_followup_title, primary.name),
                    prompt = contextPrompt,
                    placeholder = appContext.getString(R.string.iching_question_hint),
                    entryType = AIConversationEntryType.CHAT,
                )
            )
        )
    }

    fun navigateToHistory() = onNavigate(Screen.IChingHistory)

    fun reset() {
        initialLoadJob?.cancel()
        castingJob?.cancel()
        aiJob?.cancel()
        styleCache.clear()
        audioPlayer.stopBackground()
        returnToPreviousScreen = false
        dispatchIdle()
        engineController?.setPaused(false)
        _uiState.update {
            it.copy(
                page = IChingPage.CAST,
                stage = CastingStage.Idle,
                lines = emptyList(),
                result = null,
                aiContent = "",
                aiReasoning = "",
                isGeneratingAI = false,
                aiError = null,
                currentRecordId = null,
                isQuickCasting = false,
            )
        }
    }

    fun back() {
        when (_uiState.value.page) {
            IChingPage.RESULT -> if (returnToPreviousScreen) onGoBack() else reset()
            IChingPage.CAST -> onGoBack()
        }
    }

    private fun isCurrentResult(recordId: String?, result: DivinationResult): Boolean {
        val state = _uiState.value
        return state.currentRecordId == recordId && state.result == result
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialRecordId: String?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): IChingDivinationComponent
    }
}
