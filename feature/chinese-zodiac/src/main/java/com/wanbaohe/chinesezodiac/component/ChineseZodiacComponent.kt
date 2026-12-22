package com.wanbaohe.chinesezodiac.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.chinesezodiac.ai.ChineseZodiacAiService
import com.wanbaohe.chinesezodiac.data.ZodiacTiltSensorSource
import com.wanbaohe.chinesezodiac.model.ChineseZodiacInitParams
import com.wanbaohe.chinesezodiac.model.ChineseZodiacUiState
import com.wanbaohe.chinesezodiac.model.ZodiacAiDirectorCue
import com.wanbaohe.chinesezodiac.model.ZodiacAiDirectorStatus
import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacService
import com.wanbaohe.core.interfaces.chinesezodiac.WuXingElement
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode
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
private const val CMD_ORBIT_DELTA = 257
private const val CMD_GYRO_TILT = 258
private const val CMD_SET_THEME = 259
private const val CMD_AI_DIRECTOR_CUE = 260
private const val CMD_SET_AUDIO_ENABLED = 261
private const val CMD_RESET_CAMERA = 262
private const val CMD_TRIGGER_INTERACT = 263

/**
 * 十二生肖 3D 干支浑天仪主组件：
 * 协调原生 OpenGL ES 3.0 萌酷 3D 生肖引擎、干支立春查询、三合六合六冲 3D 法阵、双人合盘与 AI 反向控屏。
 */
class ChineseZodiacComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted initParams: ChineseZodiacInitParams,
    dispatchersHolder: DispatchersHolder,
    private val service: ChineseZodiacService,
    private val aiService: ChineseZodiacAiService,
    private val tiltSource: ZodiacTiltSensorSource,
) : BaseComponent(dispatchersHolder, componentContext) {

    val engineController: EngineController = EngineController("chinese_zodiac")

    private val _uiState: MutableStateFlow<ChineseZodiacUiState>
    val uiState: StateFlow<ChineseZodiacUiState>

    private var tiltJob: Job? = null
    private var aiJob: Job? = null

    init {
        val now = Calendar.getInstance()
        val nowYear = now.get(Calendar.YEAR)
        val initYearInfo = when {
            initParams.year != null -> service.computeByYear(initParams.year)
            !initParams.zodiacKey.isNullOrBlank() -> {
                val p = service.zodiacByKeyOrName(initParams.zodiacKey)
                service.computeByYear(p?.sampleYears?.lastOrNull() ?: nowYear)
            }
            else -> service.computeBySolarDate(
                nowYear,
                now.get(Calendar.MONTH) + 1,
                now.get(Calendar.DAY_OF_MONTH),
            )
        }
        val initZodiac = initParams.zodiacKey?.let(service::zodiacByKeyOrName) ?: initYearInfo.zodiac
        val initPartner = initParams.partnerKey?.let(service::zodiacByKeyOrName)
            ?: service.zodiacByIndex(initZodiac.sanHeIndices.first())
        val initMode = when (initParams.modeKey?.lowercase()) {
            "relations", "array", "sanhe" -> ZodiacStageMode.RELATIONS
            "synastry", "match" -> ZodiacStageMode.SYNASTRY
            "timeline", "calendar" -> ZodiacStageMode.TIMELINE
            else -> if (!initParams.partnerKey.isNullOrBlank()) ZodiacStageMode.SYNASTRY else ZodiacStageMode.STAGE
        }
        val initSynastry = service.computeSynastry(initZodiac.index, initPartner.index, initYearInfo.naYinElement)

        _uiState = MutableStateFlow(
            ChineseZodiacUiState(
                mode = initMode,
                activeZodiac = initZodiac,
                partnerZodiac = initPartner,
                yearInfo = initYearInfo,
                activeElement = initYearInfo.naYinElement,
                synastry = initSynastry,
            )
        )
        uiState = _uiState.asStateFlow()

        pushStateToNative(_uiState.value)
        startTiltStream()

        lifecycle.doOnDestroy {
            tiltJob?.cancel()
            aiJob?.cancel()
            engineController.close()
        }
    }

    val allZodiacs get() = service.zodiacs

    fun setPaused(paused: Boolean) {
        engineController.setPaused(paused)
        if (paused) {
            tiltJob?.cancel()
            tiltJob = null
        } else {
            startTiltStream()
        }
    }

    fun selectZodiac(index: Int) {
        val profile = service.zodiacByIndex(index)
        val currentYear = _uiState.value.yearInfo.effectiveYear
        // 尽量找距离当前选中年份最近的该生肖年份，让干支和纳音五行同步刷新
        val nearestYear = findNearestYearForZodiac(profile.index, currentYear)
        val yearInfo = service.computeByYear(nearestYear)
        val next = _uiState.value.copy(
            activeZodiac = profile,
            yearInfo = yearInfo,
            activeElement = yearInfo.naYinElement,
            synastry = service.computeSynastry(profile.index, _uiState.value.partnerZodiac.index, yearInfo.naYinElement),
        )
        _uiState.value = next
        pushStateToNative(next)
    }

    fun selectPartnerZodiac(index: Int) {
        val partner = service.zodiacByIndex(index)
        val cur = _uiState.value
        val next = cur.copy(
            partnerZodiac = partner,
            synastry = service.computeSynastry(cur.activeZodiac.index, partner.index, cur.activeElement),
            synastryPickerVisible = false,
            mode = ZodiacStageMode.SYNASTRY,
        )
        _uiState.value = next
        pushStateToNative(next)
    }

    fun swapSynastryPair() {
        val cur = _uiState.value
        val nextYear = findNearestYearForZodiac(cur.partnerZodiac.index, cur.yearInfo.effectiveYear)
        val nextYearInfo = service.computeByYear(nextYear)
        val next = cur.copy(
            activeZodiac = cur.partnerZodiac,
            partnerZodiac = cur.activeZodiac,
            yearInfo = nextYearInfo,
            activeElement = nextYearInfo.naYinElement,
            synastry = service.computeSynastry(cur.partnerZodiac.index, cur.activeZodiac.index, nextYearInfo.naYinElement),
        )
        _uiState.value = next
        pushStateToNative(next)
    }

    fun selectYear(year: Int) {
        val info = service.computeByYear(year)
        val cur = _uiState.value
        val next = cur.copy(
            activeZodiac = info.zodiac,
            yearInfo = info,
            activeElement = info.naYinElement,
            synastry = service.computeSynastry(info.zodiac.index, cur.partnerZodiac.index, info.naYinElement),
        )
        _uiState.value = next
        pushStateToNative(next)
    }

    fun applySolarBirthDate(year: Int, month: Int, day: Int) {
        val info = service.computeBySolarDate(year, month, day)
        val cur = _uiState.value
        val next = cur.copy(
            activeZodiac = info.zodiac,
            yearInfo = info,
            activeElement = info.naYinElement,
            synastry = service.computeSynastry(info.zodiac.index, cur.partnerZodiac.index, info.naYinElement),
            birthPickerVisible = false,
        )
        _uiState.value = next
        pushStateToNative(next)
    }

    fun setMode(mode: ZodiacStageMode) {
        if (_uiState.value.mode == mode) return
        val next = _uiState.value.copy(mode = mode)
        _uiState.value = next
        pushStateToNative(next)
    }

    fun toggleRelationFlag(flag: Int) {
        val cur = _uiState.value
        val next = when (flag) {
            1 -> cur.copy(showSanHe = !cur.showSanHe)
            2 -> cur.copy(showLiuHe = !cur.showLiuHe)
            4 -> cur.copy(showLiuChong = !cur.showLiuChong)
            else -> cur
        }
        _uiState.value = next
        pushStateToNative(next)
    }

    fun selectElementParticle(element: WuXingElement) {
        val next = _uiState.value.copy(activeElement = element)
        _uiState.value = next
        pushStateToNative(next)
    }

    fun toggleAudio() {
        val enabled = !_uiState.value.audioEnabled
        _uiState.update { it.copy(audioEnabled = enabled) }
        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(if (enabled) 1 else 0)
        engineController.dispatchPayload(CMD_SET_AUDIO_ENABLED, buf.array())
    }

    fun orbit3D(deltaYaw: Float, deltaPitch: Float, zoomFactor: Float) {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(deltaYaw)
            .putFloat(deltaPitch)
            .putFloat(zoomFactor)
        engineController.dispatchPayload(CMD_ORBIT_DELTA, buf.array())
    }

    fun resetCamera() {
        engineController.dispatchPayload(CMD_RESET_CAMERA, ByteArray(0))
    }

    fun triggerMascotInteract() {
        engineController.dispatchPayload(CMD_TRIGGER_INTERACT, ByteArray(0))
    }

    fun updateThemePayload(payload: ByteArray) {
        engineController.dispatchPayload(CMD_SET_THEME, payload)
    }

    fun updateSnapshot(@Suppress("UNUSED_PARAMETER") snapshot: EngineSnapshot) = Unit

    fun setBirthPickerVisible(visible: Boolean) {
        _uiState.update { it.copy(birthPickerVisible = visible) }
    }

    fun setSynastryPickerVisible(visible: Boolean) {
        _uiState.update { it.copy(synastryPickerVisible = visible) }
    }

    fun setDetailSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(detailSheetVisible = visible) }
    }

    fun setAiSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(aiSheetVisible = visible) }
    }

    fun askAiGuide(question: String, directorLabels: Map<String, String>) {
        aiService.runWithAccessGate("chinese_zodiac_3d_ai") {
            aiJob?.cancel()
            val snapshotState = _uiState.value
            _uiState.update {
                it.copy(
                    aiSheetVisible = true,
                    aiLoading = true,
                    aiError = null,
                    aiText = "",
                    directorStatus = null,
                )
            }
            aiJob = componentScope.launch {
                val result = aiService.streamReading(
                    question = question,
                    mode = snapshotState.mode,
                    activeZodiac = snapshotState.activeZodiac,
                    partnerZodiac = snapshotState.partnerZodiac,
                    yearInfo = snapshotState.yearInfo,
                    synastry = snapshotState.synastry,
                    onCleanText = { clean ->
                        _uiState.update { it.copy(aiText = clean) }
                    },
                    onDirectorCue = { cue ->
                        applyDirectorCue(cue, directorLabels)
                    },
                )
                result.onSuccess { finalText ->
                    _uiState.update { it.copy(aiLoading = false, aiText = finalText) }
                }.onFailure { err ->
                    _uiState.update { it.copy(aiLoading = false, aiError = err.message ?: "AI error") }
                }
            }
        }
    }

    private fun applyDirectorCue(cue: ZodiacAiDirectorCue, labels: Map<String, String>) {
        val labelKey = when (cue) {
            is ZodiacAiDirectorCue.FocusZodiac -> {
                selectZodiac(cue.index)
                "focus"
            }
            is ZodiacAiDirectorCue.SwitchMode -> {
                setMode(cue.mode)
                "mode"
            }
            ZodiacAiDirectorCue.EnergyBurst -> {
                sendDirectorCmd(0, 0)
                "burst"
            }
            ZodiacAiDirectorCue.SpinShowcase -> {
                sendDirectorCmd(1, 0)
                "spin"
            }
            ZodiacAiDirectorCue.PulseRelations -> {
                sendDirectorCmd(2, 0)
                "relations"
            }
            ZodiacAiDirectorCue.CheerJump -> {
                sendDirectorCmd(3, 0)
                "cheer"
            }
        }
        val text = labels[labelKey]
        if (!text.isNullOrBlank()) {
            _uiState.update {
                it.copy(directorStatus = ZodiacAiDirectorStatus(text, System.currentTimeMillis()))
            }
        }
    }

    private fun sendDirectorCmd(cueType: Int, param: Int) {
        val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(cueType)
            .putInt(param)
        engineController.dispatchPayload(CMD_AI_DIRECTOR_CUE, buf.array())
    }

    private fun pushStateToNative(state: ChineseZodiacUiState) {
        val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(state.mode.ordinal)
            .putInt(state.activeZodiac.index)
            .putInt(state.partnerZodiac.index)
            .putInt(state.activeElement.nativeIndex)
            .putInt(state.relationMask)
            .putInt(state.synastry.overallScore)
        engineController.dispatchPayload(CMD_SET_STATE, buf.array())
    }

    private fun startTiltStream() {
        tiltJob?.cancel()
        tiltJob = componentScope.launch {
            tiltSource.tiltFlow().collectLatest { (tx, ty) ->
                val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
                    .putFloat(tx)
                    .putFloat(ty)
                engineController.dispatchPayload(CMD_GYRO_TILT, buf.array())
            }
        }
    }

    private fun findNearestYearForZodiac(targetIndex: Int, anchorYear: Int): Int {
        val curBranch = ((anchorYear - 4) % 12 + 12) % 12
        var delta = (targetIndex - curBranch + 12) % 12
        if (delta > 6) delta -= 12
        return (anchorYear + delta).coerceIn(1900, 2100)
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            initParams: ChineseZodiacInitParams,
        ): ChineseZodiacComponent
    }
}
