package com.wanbaohe.constellation.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.constellation.ai.ConstellationAiService
import com.wanbaohe.constellation.data.SkyGyroSensorSource
import com.wanbaohe.constellation.model.AiDirectorCue
import com.wanbaohe.constellation.model.AiDirectorStatus
import com.wanbaohe.constellation.model.ConstellationInitParams
import com.wanbaohe.constellation.model.ConstellationUiState
import com.wanbaohe.core.interfaces.constellation.ConstellationService
import com.wanbaohe.core.interfaces.constellation.ConstellationStageMode
import com.wanbaohe.core.interfaces.constellation.SkySystem
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.EngineSnapshot
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val CMD_SET_STATE = 256
private const val CMD_SET_DEPTH = 257
private const val CMD_ORBIT_DELTA = 258
private const val CMD_GYRO_ATTITUDE = 259
private const val CMD_SET_BIRTH_PLANETS = 260
private const val CMD_AI_DIRECTOR_CUE = 261
private const val CMD_SET_AUDIO_ENABLED = 262
private const val CMD_RESET_CAMERA = 263
private const val CMD_SET_THEME = 264

/**
 * 全屏 C++ 3D 星座星空页面主组件：
 * 协调原生 OpenGL ES 3.0 星空引擎、陀螺仪寻星传感器、双人引力合盘、二十八星宿切换与 AI 反向控屏导演。
 */
class ConstellationComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted initParams: ConstellationInitParams,
    dispatchersHolder: DispatchersHolder,
    private val service: ConstellationService,
    private val aiService: ConstellationAiService,
    private val gyroSource: SkyGyroSensorSource,
) : BaseComponent(dispatchersHolder, componentContext) {

    val engineController: EngineController = EngineController("constellation")

    private val _uiState: MutableStateFlow<ConstellationUiState>
    val uiState: StateFlow<ConstellationUiState>

    private var gyroJob: Job? = null
    private var aiJob: Job? = null

    init {
        val now = Calendar.getInstance()
        val initialBirthSky = service.computeBirthSky(
            year = now.get(Calendar.YEAR),
            month = now.get(Calendar.MONTH) + 1,
            day = now.get(Calendar.DAY_OF_MONTH),
            hour = now.get(Calendar.HOUR_OF_DAY),
        )
        val initSign = initParams.signKey?.let(service::zodiacByKeyOrName)
            ?: service.zodiacByIndex(initialBirthSky.sunSignIndex)
        val initPartner = initParams.partnerKey?.let(service::zodiacByKeyOrName)
            ?: service.zodiacByIndex((initSign.index + 4) % 12)
        val initSystem = if (initParams.systemKey.equals("mansions", ignoreCase = true) ||
            initParams.systemKey.equals("eastern", ignoreCase = true)
        ) {
            SkySystem.EASTERN_MANSIONS
        } else {
            SkySystem.WESTERN_ZODIAC
        }
        val initMode = when (initParams.modeKey?.lowercase()) {
            "ring", "zodiac_ring" -> ConstellationStageMode.ZODIAC_RING
            "synastry", "match" -> ConstellationStageMode.SYNASTRY
            "gyro", "gyro_sky", "sky" -> ConstellationStageMode.GYRO_SKY
            else -> if (!initParams.partnerKey.isNullOrBlank()) {
                ConstellationStageMode.SYNASTRY
            } else {
                ConstellationStageMode.CONSTELLATION
            }
        }
        val initMansion = service.mansionByIndex(initParams.mansionIndex ?: initialBirthSky.mansionIndex)
        val initSynastry = service.computeSynastry(initSign.index, initPartner.index)

        _uiState = MutableStateFlow(
            ConstellationUiState(
                skySystem = initSystem,
                mode = initMode,
                activeSign = initSign,
                partnerSign = initPartner,
                activeMansion = initMansion,
                lockedSignIndex = initSign.index,
                lockedMansionIndex = initMansion.index,
                gyroAvailable = gyroSource.isAvailable(),
                birthSky = initialBirthSky,
                synastry = initSynastry,
            )
        )
        uiState = _uiState.asStateFlow()

        pushStateToNative(_uiState.value)
        pushBirthPlanetsToNative(initialBirthSky.planets.toFloatArray())
        pushDepthToNative(_uiState.value.depthFactor)
        if (initMode == ConstellationStageMode.GYRO_SKY) startGyroStream()

        lifecycle.doOnDestroy {
            gyroJob?.cancel()
            aiJob?.cancel()
            engineController.close()
        }
    }

    val allZodiacs get() = service.zodiacs
    val allMansions get() = service.mansions

    fun setPaused(paused: Boolean) {
        engineController.setPaused(paused)
        if (paused) {
            gyroJob?.cancel()
            gyroJob = null
        } else if (_uiState.value.mode == ConstellationStageMode.GYRO_SKY) {
            startGyroStream()
        }
    }

    fun selectSign(index: Int) {
        val sign = service.zodiacByIndex(index)
        val matchedMansion = service.mansions.firstOrNull { it.correspondingZodiacIndex == sign.index }
            ?: _uiState.value.activeMansion
        val next = _uiState.value.copy(
            activeSign = sign,
            activeMansion = matchedMansion,
            synastry = service.computeSynastry(sign.index, _uiState.value.partnerSign.index),
            focusedStarIndex = null,
        )
        _uiState.value = next
        pushStateToNative(next)
    }

    fun selectPartnerSign(index: Int) {
        val partner = service.zodiacByIndex(index)
        val next = _uiState.value.copy(
            partnerSign = partner,
            synastry = service.computeSynastry(_uiState.value.activeSign.index, partner.index),
            synastryPickerVisible = false,
            mode = ConstellationStageMode.SYNASTRY,
            skySystem = SkySystem.WESTERN_ZODIAC,
        )
        _uiState.value = next
        stopGyroStream()
        pushStateToNative(next)
    }

    fun swapSynastrySigns() {
        val cur = _uiState.value
        val next = cur.copy(
            activeSign = cur.partnerSign,
            partnerSign = cur.activeSign,
            synastry = service.computeSynastry(cur.partnerSign.index, cur.activeSign.index),
        )
        _uiState.value = next
        pushStateToNative(next)
    }

    fun selectMansion(index: Int) {
        val mansion = service.mansionByIndex(index)
        val next = _uiState.value.copy(
            skySystem = SkySystem.EASTERN_MANSIONS,
            activeMansion = mansion,
            activeSign = service.zodiacByIndex(mansion.correspondingZodiacIndex),
            focusedStarIndex = null,
        )
        _uiState.value = next
        pushStateToNative(next)
    }

    fun toggleSkySystem() {
        val cur = _uiState.value
        val nextSys = if (cur.skySystem == SkySystem.WESTERN_ZODIAC) {
            SkySystem.EASTERN_MANSIONS
        } else {
            SkySystem.WESTERN_ZODIAC
        }
        val nextMode = if (nextSys == SkySystem.EASTERN_MANSIONS && cur.mode == ConstellationStageMode.SYNASTRY) {
            ConstellationStageMode.CONSTELLATION
        } else {
            cur.mode
        }
        val next = cur.copy(skySystem = nextSys, mode = nextMode, focusedStarIndex = null)
        _uiState.value = next
        pushStateToNative(next)
    }

    fun setMode(mode: ConstellationStageMode) {
        val cur = _uiState.value
        if (mode == ConstellationStageMode.GYRO_SKY && !cur.gyroAvailable) return
        val nextSystem = if (mode == ConstellationStageMode.SYNASTRY || mode == ConstellationStageMode.ZODIAC_RING) {
            SkySystem.WESTERN_ZODIAC
        } else {
            cur.skySystem
        }
        val next = cur.copy(mode = mode, skySystem = nextSystem)
        _uiState.value = next
        if (mode == ConstellationStageMode.GYRO_SKY) {
            startGyroStream()
        } else {
            stopGyroStream()
        }
        pushStateToNative(next)
    }

    fun setDepthFactor(depth: Float) {
        val clamped = depth.coerceIn(0f, 1f)
        _uiState.update { it.copy(depthFactor = clamped) }
        pushDepthToNative(clamped)
    }

    fun orbit3D(deltaYaw: Float, deltaPitch: Float, zoomFactor: Float = 1f) {
        if (_uiState.value.mode == ConstellationStageMode.GYRO_SKY) return
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(deltaYaw)
            .putFloat(deltaPitch)
            .putFloat(zoomFactor)
        engineController.dispatch(CMD_ORBIT_DELTA, buf.array())
    }

    fun resetCamera() {
        engineController.dispatch(CMD_RESET_CAMERA)
    }

    fun updateThemePayload(payload: ByteArray) {
        engineController.dispatchPayload(CMD_SET_THEME, payload)
    }

    fun toggleAudio() {
        val enabled = !_uiState.value.audioEnabled
        _uiState.update { it.copy(audioEnabled = enabled) }
        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(if (enabled) 1 else 0)
        engineController.dispatch(CMD_SET_AUDIO_ENABLED, buf.array())
    }

    fun applyBirthDate(year: Int, month: Int, day: Int, hour: Int) {
        val sky = service.computeBirthSky(year, month, day, hour)
        val sunSign = service.zodiacByIndex(sky.sunSignIndex)
        val mansion = service.mansionByIndex(sky.mansionIndex)
        val next = _uiState.value.copy(
            birthSky = sky,
            activeSign = sunSign,
            activeMansion = mansion,
            synastry = service.computeSynastry(sunSign.index, _uiState.value.partnerSign.index),
            birthSheetVisible = false,
            mode = ConstellationStageMode.ZODIAC_RING,
            skySystem = SkySystem.WESTERN_ZODIAC,
        )
        _uiState.value = next
        stopGyroStream()
        pushBirthPlanetsToNative(sky.planets.toFloatArray())
        pushStateToNative(next)
    }

    fun setAiSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(aiSheetVisible = visible) }
        if (!visible) {
            dispatchAiCueToNative(AiDirectorCue.ClearMood)
        }
    }

    fun setBirthSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(birthSheetVisible = visible) }
    }

    fun setSynastryPickerVisible(visible: Boolean) {
        _uiState.update { it.copy(synastryPickerVisible = visible) }
    }

    fun focusStarManually(starIndex: Int) {
        dispatchAiCueToNative(AiDirectorCue.FocusStar(starIndex, ""))
    }

    fun triggerAiReading(question: String) {
        aiService.runWithAccessGate(source = "constellation_ai_oracle") {
            startAiReading(question)
        }
    }

    fun stopAiReading() {
        aiJob?.cancel()
        aiJob = null
        _uiState.update { it.copy(aiStreaming = false) }
    }

    private fun startAiReading(question: String) {
        aiJob?.cancel()
        val snap = _uiState.value
        _uiState.update {
            it.copy(
                aiSheetVisible = true,
                aiStreaming = true,
                aiAnswer = "",
                aiError = null,
                aiQuestion = question,
            )
        }
        aiJob = componentScope.launch {
            val result = aiService.streamReading(
                question = question,
                skySystem = snap.skySystem,
                mode = snap.mode,
                activeSign = snap.activeSign,
                partnerSign = snap.partnerSign,
                activeMansion = snap.activeMansion,
                birthSky = snap.birthSky,
                synastry = snap.synastry,
                onCleanText = { clean ->
                    _uiState.update { it.copy(aiAnswer = clean) }
                },
                onDirectorCue = { cue ->
                    applyDirectorCue(cue)
                },
            )
            result.onFailure { err ->
                _uiState.update { it.copy(aiStreaming = false, aiError = err.message ?: "AI error") }
            }.onSuccess { finalText ->
                _uiState.update { it.copy(aiStreaming = false, aiAnswer = finalText) }
            }
        }
    }

    private fun applyDirectorCue(cue: AiDirectorCue) {
        _uiState.update { state ->
            when (cue) {
                is AiDirectorCue.MorphDepth -> state.copy(
                    depthFactor = cue.targetDepth,
                    aiDirectorStatus = AiDirectorStatus(cue),
                )
                is AiDirectorCue.OrbitRing -> state.copy(
                    mode = ConstellationStageMode.ZODIAC_RING,
                    skySystem = SkySystem.WESTERN_ZODIAC,
                    aiDirectorStatus = AiDirectorStatus(cue),
                )
                else -> state.copy(aiDirectorStatus = AiDirectorStatus(cue))
            }
        }
        dispatchAiCueToNative(cue)
    }

    fun updateSnapshot(snapshot: EngineSnapshot) {
        val lockedSign = snapshot.integers[5].coerceIn(0, 11)
        val lockedMansion = snapshot.integers[6].coerceIn(0, 27)
        val lockedAngle = snapshot.floats[4]
        val cur = _uiState.value
        // 高亮随原生聚焦光环同步结束，手动点星不显示 AI 导演提示。
        val focus = snapshot.integers[7].takeIf {
            it != 999 && cur.mode == ConstellationStageMode.CONSTELLATION &&
                snapshot.integers[1] == cur.mode.ordinal && snapshot.integers[2] == cur.activeSign.index
        }
        if (cur.focusedStarIndex != focus) {
            _uiState.update { state ->
                state.copy(
                    focusedStarIndex = focus,
                    aiDirectorStatus = state.aiDirectorStatus?.takeUnless {
                        it.cue is AiDirectorCue.FocusStar && it.cue.starIndex != focus
                    },
                )
            }
        }
        if (cur.mode == ConstellationStageMode.GYRO_SKY) {
            if (cur.lockedSignIndex != lockedSign || cur.lockedMansionIndex != lockedMansion) {
                _uiState.update {
                    it.copy(
                        lockedSignIndex = lockedSign,
                        lockedMansionIndex = lockedMansion,
                        lockedAngleDeg = lockedAngle,
                    )
                }
            }
        }
    }

    private fun startGyroStream() {
        gyroJob?.cancel()
        gyroJob = componentScope.launch {
            gyroSource.observeAttitude().collectLatest { att ->
                val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
                    .putFloat(att.forwardX)
                    .putFloat(att.forwardY)
                    .putFloat(att.forwardZ)
                    .putFloat(att.upX)
                    .putFloat(att.upY)
                    .putFloat(att.upZ)
                engineController.dispatch(CMD_GYRO_ATTITUDE, buf.array())
            }
        }
    }

    private fun stopGyroStream() {
        gyroJob?.cancel()
        gyroJob = null
    }

    private fun pushStateToNative(state: ConstellationUiState) {
        val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(if (state.skySystem == SkySystem.EASTERN_MANSIONS) 1 else 0)
            .putInt(state.mode.ordinal)
            .putInt(state.activeSign.index)
            .putInt(state.partnerSign.index)
            .putInt(state.activeMansion.index)
            .putInt(state.synastry.overallScore)
        engineController.dispatch(CMD_SET_STATE, buf.array())
    }

    private fun pushDepthToNative(depth: Float) {
        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(depth)
        engineController.dispatch(CMD_SET_DEPTH, buf.array())
    }

    private fun pushBirthPlanetsToNative(longitudes: FloatArray) {
        val buf = ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until 7) {
            buf.putFloat(longitudes.getOrElse(i) { 0f })
        }
        engineController.dispatch(CMD_SET_BIRTH_PLANETS, buf.array())
    }

    private fun dispatchAiCueToNative(cue: AiDirectorCue) {
        val buf = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
        when (cue) {
            is AiDirectorCue.FocusStar -> buf.putInt(0).putInt(cue.starIndex).putFloat(0f).putFloat(0f)
            is AiDirectorCue.MorphDepth -> buf.putInt(1).putInt(0).putFloat(cue.targetDepth).putFloat(0f)
            is AiDirectorCue.SetMood -> buf.putInt(2).putInt(cue.moodId).putFloat(cue.energy).putFloat(0f)
            is AiDirectorCue.OrbitRing -> buf.putInt(3).putInt(0).putFloat(0f).putFloat(0f)
            is AiDirectorCue.SynastryPulse -> buf.putInt(4).putInt(0).putFloat(1f).putFloat(0f)
            is AiDirectorCue.EnergyBurst -> buf.putInt(5).putInt(0).putFloat(1f).putFloat(0f)
            is AiDirectorCue.ClearMood -> buf.putInt(6).putInt(0).putFloat(0.5f).putFloat(0f)
        }
        engineController.dispatch(CMD_AI_DIRECTOR_CUE, buf.array())
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            initParams: ConstellationInitParams,
        ): ConstellationComponent
    }
}
