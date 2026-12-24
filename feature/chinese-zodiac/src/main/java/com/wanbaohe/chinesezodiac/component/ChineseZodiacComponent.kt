package com.wanbaohe.chinesezodiac.component

import android.graphics.Bitmap
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.Lifecycle
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.wanbaohe.chinesezodiac.ai.ChineseZodiacAiService
import com.wanbaohe.chinesezodiac.data.ZodiacTiltSensorSource
import com.wanbaohe.chinesezodiac.model.ChineseZodiacInitParams
import com.wanbaohe.chinesezodiac.model.ChineseZodiacUiState
import com.wanbaohe.chinesezodiac.model.ZodiacAiDirectorCue
import com.wanbaohe.chinesezodiac.model.ZodiacAiDirectorStatus
import com.wanbaohe.core.interfaces.calendar.DailyAlmanacProvider
import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacService
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacRelationType
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode
import com.wanbaohe.core.interfaces.profile.LocalPersonalProfileStore
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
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
 * 十二生肖 3D 主组件：
 * 协调原生 3D 生肖引擎、干支立春查询、三合六合六冲关系、双人合盘、本地生辰档案、万年历联动与 AI 反向控屏。
 */
class ChineseZodiacComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    @Assisted initParams: ChineseZodiacInitParams,
    dispatchersHolder: DispatchersHolder,
    private val service: ChineseZodiacService,
    private val aiService: ChineseZodiacAiService,
    private val tiltSource: ZodiacTiltSensorSource,
    private val personalProfileStore: LocalPersonalProfileStore,
    private val dailyAlmanacProvider: DailyAlmanacProvider,
    private val shareProvider: ImageShareProvider<Bitmap>,
) : BaseComponent(dispatchersHolder, componentContext) {

    val engineController: EngineController = EngineController("chinese_zodiac")

    private val _uiState: MutableStateFlow<ChineseZodiacUiState>
    val uiState: StateFlow<ChineseZodiacUiState>

    private var tiltJob: Job? = null
    private var aiJob: Job? = null
    private var profileJob: Job? = null

    init {
        val now = Calendar.getInstance()
        val nowYear = now.get(Calendar.YEAR)
        val nowMonth = now.get(Calendar.MONTH) + 1
        val nowDay = now.get(Calendar.DAY_OF_MONTH)
        val nowHour = now.get(Calendar.HOUR_OF_DAY)
        val almanac = runCatching { dailyAlmanacProvider.today() }.getOrNull()
        val savedProfile = personalProfileStore.profile.value

        var initMonth = nowMonth
        var initDay = nowDay
        val initYearInfo = when {
            initParams.year != null -> service.computeByYear(initParams.year)
            !initParams.zodiacKey.isNullOrBlank() -> {
                val p = service.zodiacByKeyOrName(initParams.zodiacKey)
                service.computeByYear(p?.sampleYears?.lastOrNull() ?: nowYear)
            }
            savedProfile.hasBirthDate -> {
                initMonth = savedProfile.birthMonth!!
                initDay = savedProfile.birthDay!!
                service.computeBySolarDate(savedProfile.birthYear!!, initMonth, initDay)
            }
            else -> service.computeBySolarDate(nowYear, nowMonth, nowDay)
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
        val currentYearBranch = almanac?.yearBranchIndex ?: (((nowYear - 4) % 12 + 12) % 12)

        _uiState = MutableStateFlow(
            ChineseZodiacUiState(
                mode = initMode,
                activeZodiac = initZodiac,
                partnerZodiac = initPartner,
                yearInfo = initYearInfo,
                synastry = initSynastry,
                todayAlmanac = almanac,
                todayDayRelation = almanac?.let { service.computeSynastry(initZodiac.index, it.dayBranchIndex).relationType },
                currentYearBranchIndex = currentYearBranch,
                currentYearRelation = service.computeSynastry(initZodiac.index, currentYearBranch).relationType,
                hasSavedBirthProfile = savedProfile.hasBirthDate,
                currentDoubleHourBranch = doubleHourBranchFor(nowHour),
                birthMonth = initMonth,
                birthDay = initDay,
            )
        )
        uiState = _uiState.asStateFlow()

        pushStateToNative(_uiState.value)
        startTiltStream()
        observeProfileChanges()

        val lifecycleCallbacks = object : Lifecycle.Callbacks {
            override fun onPause() = setPaused(true)
            override fun onResume() = setPaused(false)
        }
        lifecycle.subscribe(lifecycleCallbacks)
        lifecycle.doOnDestroy {
            lifecycle.unsubscribe(lifecycleCallbacks)
            tiltJob?.cancel()
            aiJob?.cancel()
            profileJob?.cancel()
            engineController.close()
        }
    }

    val allZodiacs get() = service.zodiacs

    private fun observeProfileChanges() {
        profileJob = componentScope.launch {
            personalProfileStore.profile.collectLatest { p ->
                _uiState.update { it.copy(hasSavedBirthProfile = p.hasBirthDate) }
            }
        }
    }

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
        val nearestYear = findNearestYearForZodiac(profile.index, currentYear)
        val yearInfo = service.computeByYear(nearestYear)
        val cur = _uiState.value
        val next = cur.copy(
            activeZodiac = profile,
            yearInfo = yearInfo,
            synastry = service.computeSynastry(profile.index, cur.partnerZodiac.index, yearInfo.naYinElement),
            todayDayRelation = cur.todayAlmanac?.let { service.computeSynastry(profile.index, it.dayBranchIndex).relationType },
            currentYearRelation = service.computeSynastry(profile.index, cur.currentYearBranchIndex).relationType,
        )
        _uiState.value = next
        pushStateToNative(next)
    }

    fun selectPartnerZodiac(index: Int) {
        val partner = service.zodiacByIndex(index)
        val cur = _uiState.value
        val next = cur.copy(
            partnerZodiac = partner,
            synastry = service.computeSynastry(cur.activeZodiac.index, partner.index, cur.yearInfo.naYinElement),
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
            synastry = service.computeSynastry(cur.partnerZodiac.index, cur.activeZodiac.index, nextYearInfo.naYinElement),
            todayDayRelation = cur.todayAlmanac?.let { service.computeSynastry(cur.partnerZodiac.index, it.dayBranchIndex).relationType },
            currentYearRelation = service.computeSynastry(cur.partnerZodiac.index, cur.currentYearBranchIndex).relationType,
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
            synastry = service.computeSynastry(info.zodiac.index, cur.partnerZodiac.index, info.naYinElement),
            todayDayRelation = cur.todayAlmanac?.let { service.computeSynastry(info.zodiac.index, it.dayBranchIndex).relationType },
            currentYearRelation = service.computeSynastry(info.zodiac.index, cur.currentYearBranchIndex).relationType,
        )
        _uiState.value = next
        pushStateToNative(next)
    }

    fun applySolarBirthDate(year: Int, month: Int, day: Int, syncToProfile: Boolean = true) {
        if (syncToProfile) {
            personalProfileStore.updateBirth(year = year, month = month, day = day)
        }
        val info = service.computeBySolarDate(year, month, day)
        val cur = _uiState.value
        val next = cur.copy(
            activeZodiac = info.zodiac,
            yearInfo = info,
            synastry = service.computeSynastry(info.zodiac.index, cur.partnerZodiac.index, info.naYinElement),
            todayDayRelation = cur.todayAlmanac?.let { service.computeSynastry(info.zodiac.index, it.dayBranchIndex).relationType },
            currentYearRelation = service.computeSynastry(info.zodiac.index, cur.currentYearBranchIndex).relationType,
            birthPickerVisible = false,
            birthMonth = month,
            birthDay = day,
            hasSavedBirthProfile = personalProfileStore.profile.value.hasBirthDate,
        )
        _uiState.value = next
        pushStateToNative(next)
    }

    fun jumpToMyBirthProfile() {
        val p = personalProfileStore.profile.value
        if (p.hasBirthDate) {
            applySolarBirthDate(p.birthYear!!, p.birthMonth!!, p.birthDay!!, syncToProfile = false)
        } else {
            setBirthPickerVisible(true)
        }
    }

    fun toggleCompareCurrentYear() {
        _uiState.update { it.copy(compareCurrentYear = !it.compareCurrentYear) }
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

    /** 打开 AI 解读面板前先行门控：代理路由游客在进入面板时即引导登录，与 3D 星座保持一致。 */
    fun openAiPanel() {
        aiService.runWithAccessGate("chinese_zodiac_3d_ai") {
            setAiSheetVisible(true)
        }
    }

    fun stopAiReading() {
        aiJob?.cancel()
        aiJob = null
        _uiState.update { it.copy(aiLoading = false) }
    }

    /** 打开 AI 历史中心（定位到单轮解读分组） */
    fun openAiHistory() {
        onNavigate(Screen.AIHistoryCenter(initialFilter = AIConversationEntryType.STREAM_QA))
    }

    fun sharePoster(bitmap: Bitmap, onComplete: () -> Unit = {}) {
        componentScope.launch {
            shareProvider.shareImage(
                imageInfo = ImageInfo(
                    width = bitmap.width,
                    height = bitmap.height,
                    imageFormat = ImageFormat.Png.Lossless,
                ),
                image = bitmap,
                onComplete = onComplete,
            )
        }
    }

    /** 跳转到万年历今日黄历 */
    fun openCalendarToday() {
        val almanac = _uiState.value.todayAlmanac
        onNavigate(
            Screen.Calendar(
                type = Screen.Calendar.Type.CalendarView(
                    year = almanac?.solarYear ?: -1,
                    month = almanac?.solarMonth ?: -1,
                    day = almanac?.solarDay ?: -1,
                )
            )
        )
    }

    /** 带当前生辰/年份跳转到万年历生辰八字排盘 */
    fun openCalendarBaZi() {
        val cur = _uiState.value
        val saved = personalProfileStore.profile.value
        val useSaved = saved.hasBirthDate && saved.birthYear == cur.yearInfo.inputYear
        onNavigate(
            Screen.Calendar(
                type = Screen.Calendar.Type.BaZi(
                    year = cur.yearInfo.inputYear,
                    month = if (useSaved) saved.birthMonth!! else cur.birthMonth,
                    day = if (useSaved) saved.birthDay!! else cur.birthDay,
                    hour = if (useSaved) saved.birthHour ?: 12 else 12,
                )
            )
        )
    }

    /** 同生辰联动跳转到 3D 星座星空 */
    fun openConstellationStage() {
        val cur = _uiState.value
        val saved = personalProfileStore.profile.value
        val m = if (saved.hasBirthDate && saved.birthYear == cur.yearInfo.inputYear) saved.birthMonth!! else cur.birthMonth
        val d = if (saved.hasBirthDate && saved.birthYear == cur.yearInfo.inputYear) saved.birthDay!! else cur.birthDay
        val signKey = solarSignKey(m, d)
        onNavigate(
            Screen.Constellation(
                signKey = signKey,
                modeKey = "ring",
            )
        )
    }

    /** 带当前 3D 舞台上下文和 AI 回答，进入全局 AI 聊天继续深聊 */
    fun openAiFollowUpChat(title: String, hint: String) {
        val cur = _uiState.value
        val contextPrompt = buildString {
            appendLine("Chinese Zodiac 3D Context: ${cur.activeZodiac.key} (${cur.activeZodiac.earthlyBranch}), ${cur.yearInfo.effectiveYear} ${cur.yearInfo.ganZhi}, Na-Yin=${cur.yearInfo.naYinKey}.")
            if (cur.mode == ZodiacStageMode.SYNASTRY) {
                appendLine("Synastry Partner: ${cur.partnerZodiac.key} (${cur.partnerZodiac.earthlyBranch}), relation=${cur.synastry.relationType.name}, score=${cur.synastry.overallScore}/100.")
            }
            cur.todayAlmanac?.let {
                appendLine("Today Almanac: ${it.solarYear}-${it.solarMonth}-${it.solarDay} ${it.ganZhiDay}, Clash=${it.clashRaw}, SolarTerm=${it.solarTerm}.")
            }
            val excerpt = cur.aiText.trim().take(480)
            if (excerpt.isNotBlank()) {
                appendLine()
                append(excerpt)
                if (cur.aiText.trim().length > 480) append("…")
            }
        }
        onNavigate(
            Screen.AiChatScreen(
                conversation = Conversation(
                    title = title,
                    prompt = contextPrompt,
                    placeholder = hint,
                    entryType = AIConversationEntryType.CHAT,
                )
            )
        )
    }

    /** 将当前 AI 解读一键转入文图卡分享 */
    fun shareAiAsTextCard(headerLine: String) {
        val body = _uiState.value.aiText.trim()
        val text = buildString {
            appendLine(headerLine)
            if (body.isNotBlank()) {
                appendLine()
                append(body)
            }
        }.trim()
        onNavigate(Screen.TextCard(initialText = text))
    }

    fun askAiGuide(question: String, directorLabels: Map<String, String>, historyTitle: String = "") {
        aiService.runWithAccessGate("chinese_zodiac_3d_ai") {
            aiJob?.cancel()
            val snapshotState = _uiState.value
            val personalNote = personalProfileStore.profile.value.note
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
                    todayAlmanac = snapshotState.todayAlmanac,
                    personalNote = personalNote,
                    historyTitle = historyTitle,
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
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(state.mode.ordinal)
            .putInt(state.activeZodiac.index)
            .putInt(state.partnerZodiac.index)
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

    private fun doubleHourBranchFor(hour24: Int): Int = ((hour24 + 1) % 24) / 2

    private fun solarSignKey(month: Int, day: Int): String = when {
        (month == 3 && day >= 21) || (month == 4 && day <= 19) -> "aries"
        (month == 4 && day >= 20) || (month == 5 && day <= 20) -> "taurus"
        (month == 5 && day >= 21) || (month == 6 && day <= 21) -> "gemini"
        (month == 6 && day >= 22) || (month == 7 && day <= 22) -> "cancer"
        (month == 7 && day >= 23) || (month == 8 && day <= 22) -> "leo"
        (month == 8 && day >= 23) || (month == 9 && day <= 22) -> "virgo"
        (month == 9 && day >= 23) || (month == 10 && day <= 23) -> "libra"
        (month == 10 && day >= 24) || (month == 11 && day <= 22) -> "scorpio"
        (month == 11 && day >= 23) || (month == 12 && day <= 21) -> "sagittarius"
        (month == 12 && day >= 22) || (month == 1 && day <= 19) -> "capricorn"
        (month == 1 && day >= 20) || (month == 2 && day <= 18) -> "aquarius"
        else -> "pisces"
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
            initParams: ChineseZodiacInitParams,
        ): ChineseZodiacComponent
    }
}
