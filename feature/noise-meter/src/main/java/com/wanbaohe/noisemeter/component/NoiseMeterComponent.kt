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

package com.wanbaohe.noisemeter.component

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.interfaces.singleton.AppContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.review.ReviewPromptTrigger
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.noisemeter.data.downsampleSamples
import com.wanbaohe.noisemeter.domain.AWeightingFilter
import com.wanbaohe.noisemeter.domain.NoiseLevelBand
import com.wanbaohe.noisemeter.domain.NoiseMeterRecord
import com.wanbaohe.noisemeter.domain.NoiseMeterService
import com.wanbaohe.noisemeter.domain.NoiseMeterSettings
import com.wanbaohe.noisemeter.domain.NoiseReportSaveOutcome
import com.wanbaohe.noisemeter.domain.NoiseResponseMode
import com.wanbaohe.noisemeter.domain.NoiseSample
import com.wanbaohe.noisemeter.domain.NoiseWeightingMode
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.ln
import kotlin.math.log10
import com.shifenmiao.core.R as CoreR

/**
 * 噪音检测页面唯一状态源。
 */
@Immutable
data class NoiseMeterUiState(
    val permissionGranted: Boolean = false,
    val isMeasuring: Boolean = false,
    val isPaused: Boolean = false,
    val micError: String? = null,
    val isUnprocessedSource: Boolean = false,

    // 实时与本次会话统计
    val currentDb: Float? = null,
    val minDb: Float? = null,
    val avgDb: Float? = null,
    val maxDb: Float? = null,
    val durationSeconds: Int = 0,
    val exceedSeconds: Int = 0,
    /** 最近 60 秒每秒一根柱子的实时分贝序列（最多 60 条） */
    val recentWaveBars: List<Float> = emptyList(),

    // 设置与历史
    val settings: NoiseMeterSettings = NoiseMeterSettings(),
    val history: List<NoiseMeterRecord> = emptyList(),

    // 弹窗状态
    val showSettingsSheet: Boolean = false,
    val showHistorySheet: Boolean = false,
    val showSaveDialog: Boolean = false,
    val showClearAllDialog: Boolean = false,
    val pendingDeleteId: Long? = null,
    /** 当前预览/导出的报告对象（可来自本次会话或任意历史记录） */
    val reportPreviewRecord: NoiseMeterRecord? = null,
    val isSavingReport: Boolean = false,
) {
    val currentBand: NoiseLevelBand
        get() = NoiseLevelBand.fromDb(currentDb ?: 0f)

    val isExceedingThreshold: Boolean
        get() = (currentDb ?: 0f) >= settings.alertThresholdDb

    val hasSessionData: Boolean
        get() = currentDb != null && durationSeconds >= 1
}

/** 一次性 UI 副作用事件（震动提醒等） */
sealed interface NoiseMeterEffect {
    data object VibrateAlert : NoiseMeterEffect
}

/**
 * 噪音检测 Decompose Component。
 * 负责驱动实时采样、声能量等效均值（Leq）累积、60 秒柱状队列、超标预警节流与历史/报告闭环。
 */
class NoiseMeterComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val service: NoiseMeterService,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(
        NoiseMeterUiState(settings = service.settingsFlow.value)
    )
    val uiState: StateFlow<NoiseMeterUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<NoiseMeterEffect>(extraBufferCapacity = 4)
    val effects: SharedFlow<NoiseMeterEffect> = _effects.asSharedFlow()

    private var captureJob: Job? = null
    private var shouldResumeOnForeground: Boolean = false

    // 本次会话累积器（纯内存基本类型，避免列表无限增长）
    private var sampleCount: Long = 0L
    private var sumLinearEnergy: Double = 0.0
    private var sessionMinDb: Float = Float.POSITIVE_INFINITY
    private var sessionMaxDb: Float = Float.NEGATIVE_INFINITY
    private var activeAccumulatedMs: Long = 0L
    private var exceedAccumulatedMs: Long = 0L
    private var lastSampleTimestampMs: Long = 0L
    private var lastAlertVibrateMs: Long = 0L

    // 按秒聚合的实时柱状槽位
    private var currentSecondBucketStartMs: Long = 0L
    private var currentSecondBucketPeakDb: Float = 0f
    private val sessionSamples = ArrayList<Float>(128)
    private val recentBars = ArrayDeque<Float>(MAX_WAVE_BARS + 2)

    init {
        service.settingsFlow
            .onEach { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
            .launchIn(componentScope)

        service.observeHistory()
            .onEach { records ->
                _uiState.update { it.copy(history = records) }
            }
            .catch { }
            .launchIn(componentScope)
    }

    // ─── 生命周期与权限 ────────────────────────────────────────────────────

    fun onPermissionStatusChanged(granted: Boolean, autoStart: Boolean) {
        _uiState.update { it.copy(permissionGranted = granted) }
        if (!granted) {
            stopCaptureInternal(keepPausedState = false)
            return
        }
        if (autoStart && !_uiState.value.isPaused && captureJob == null) {
            startCapture()
        }
    }

    /** 页面切到前台时调用：仅当用户未手动暂停且已授权时恢复采集 */
    fun onForegroundResumed(permissionGranted: Boolean) {
        _uiState.update { it.copy(permissionGranted = permissionGranted) }
        if (!permissionGranted) {
            stopCaptureInternal(keepPausedState = false)
            return
        }
        if (shouldResumeOnForeground && !_uiState.value.isPaused) {
            shouldResumeOnForeground = false
            startCapture()
        } else if (captureJob == null && !_uiState.value.isPaused && _uiState.value.currentDb == null) {
            // 首次已授权进入页面，打开即测
            startCapture()
        }
    }

    /** 页面退到后台或锁屏时立即释放 AudioRecord，绝不后台占麦 */
    fun onBackgroundPaused() {
        if (captureJob != null) {
            shouldResumeOnForeground = true
            stopCaptureInternal(keepPausedState = true)
        }
    }

    // ─── 核心操控 ──────────────────────────────────────────────────────────

    fun togglePauseResume() {
        val state = _uiState.value
        if (!state.permissionGranted) return
        if (state.isMeasuring) {
            shouldResumeOnForeground = false
            stopCaptureInternal(keepPausedState = true)
            _uiState.update { it.copy(isPaused = true, isMeasuring = false) }
        } else {
            _uiState.update { it.copy(isPaused = false, micError = null) }
            startCapture()
        }
    }

    fun resetSession() {
        resetAccumulators()
        val wasMeasuring = _uiState.value.isMeasuring
        _uiState.update {
            it.copy(
                currentDb = null,
                minDb = null,
                avgDb = null,
                maxDb = null,
                durationSeconds = 0,
                exceedSeconds = 0,
                recentWaveBars = emptyList(),
                micError = null,
                isPaused = if (wasMeasuring) false else it.isPaused,
            )
        }
        if (!wasMeasuring && _uiState.value.permissionGranted && !_uiState.value.isPaused) {
            startCapture()
        }
    }

    // ─── 设置修改 ──────────────────────────────────────────────────────────

    fun openSettings() { _uiState.update { it.copy(showSettingsSheet = true) } }
    fun dismissSettings() { _uiState.update { it.copy(showSettingsSheet = false) } }

    fun setCalibrationOffset(offsetDb: Float) {
        service.updateSettings { it.copy(calibrationOffsetDb = offsetDb) }
    }

    fun resetCalibration() {
        service.updateSettings { it.copy(calibrationOffsetDb = 0f) }
    }

    fun setWeightingMode(mode: NoiseWeightingMode) {
        service.updateSettings { it.copy(weightingMode = mode) }
    }

    fun setResponseMode(mode: NoiseResponseMode) {
        service.updateSettings { it.copy(responseMode = mode) }
    }

    fun setAlertThreshold(thresholdDb: Float) {
        service.updateSettings { it.copy(alertThresholdDb = thresholdDb) }
    }

    fun setVibrateOnExceed(enabled: Boolean) {
        service.updateSettings { it.copy(vibrateOnExceed = enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        service.updateSettings { it.copy(keepScreenOn = enabled) }
    }

    // ─── 历史记录与保存 ────────────────────────────────────────────────────

    fun openHistory() { _uiState.update { it.copy(showHistorySheet = true) } }
    fun dismissHistory() { _uiState.update { it.copy(showHistorySheet = false) } }

    fun openSaveDialog() {
        if (!_uiState.value.hasSessionData) return
        _uiState.update { it.copy(showSaveDialog = true) }
    }

    fun dismissSaveDialog() { _uiState.update { it.copy(showSaveDialog = false) } }

    fun saveCurrentSession(sceneTag: String, note: String) {
        val snapshot = buildCurrentSessionRecord(sceneTag = sceneTag.trim(), note = note.trim())
            ?: return
        _uiState.update { it.copy(showSaveDialog = false) }
        componentScope.launch(ioDispatcher) {
            service.saveRecord(snapshot)
            AppToastHost.showToast(AppContext.getString(CoreR.string.noise_meter_record_saved))
        }
    }

    fun requestDeleteRecord(id: Long) {
        _uiState.update { it.copy(pendingDeleteId = id) }
    }

    fun confirmDeleteRecord() {
        val id = _uiState.value.pendingDeleteId ?: return
        _uiState.update { state ->
            state.copy(
                pendingDeleteId = null,
                reportPreviewRecord = state.reportPreviewRecord?.takeUnless { it.id == id },
            )
        }
        componentScope.launch(ioDispatcher) {
            service.deleteRecord(id)
            AppToastHost.showToast(AppContext.getString(CoreR.string.noise_meter_record_deleted))
        }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(pendingDeleteId = null) }
    }

    fun showClearAllDialog() { _uiState.update { it.copy(showClearAllDialog = true) } }
    fun dismissClearAllDialog() { _uiState.update { it.copy(showClearAllDialog = false) } }

    fun confirmClearAll() {
        _uiState.update {
            it.copy(
                showClearAllDialog = false,
                reportPreviewRecord = null,
            )
        }
        componentScope.launch(ioDispatcher) {
            service.clearHistory()
        }
    }

    // ─── 检测报告预览、保存相册与分享 ─────────────────────────────────────

    fun openCurrentSessionReport() {
        val record = buildCurrentSessionRecord(sceneTag = "", note = "") ?: return
        _uiState.update { it.copy(reportPreviewRecord = record) }
    }

    fun openRecordReport(record: NoiseMeterRecord) {
        _uiState.update {
            it.copy(
                showHistorySheet = false,
                reportPreviewRecord = record,
            )
        }
    }

    fun dismissReportPreview() {
        _uiState.update { it.copy(reportPreviewRecord = null) }
    }

    fun saveReportBitmap(bitmap: Bitmap) {
        val record = _uiState.value.reportPreviewRecord ?: return
        if (_uiState.value.isSavingReport) return
        _uiState.update { it.copy(isSavingReport = true) }
        val summaryTitle = buildString {
            append(AppContext.getString(CoreR.string.noise_meter_report_title))
            if (record.sceneTag.isNotBlank()) {
                append(" · ").append(record.sceneTag)
            }
            append(" · ")
            append(String.format(Locale.US, "%.1f %s", record.avgDb, record.weightingMode.unitLabel))
        }
        componentScope.launch {
            val outcome = service.saveReportImage(bitmap = bitmap, summaryTitle = summaryTitle)
            _uiState.update { it.copy(isSavingReport = false) }
            when (outcome) {
                is NoiseReportSaveOutcome.Gallery -> {
                    AppToastHost.showFileSuccessToast(
                        uri = outcome.uri,
                        message = AppContext.getString(
                            CoreR.string.noise_meter_report_saved_gallery,
                            outcome.relativePath,
                        ),
                        trigger = ReviewPromptTrigger.SAVE_SUCCESS,
                    )
                }
                is NoiseReportSaveOutcome.AppStorage -> {
                    AppToastHost.showFileSuccessToast(
                        uri = null,
                        message = AppContext.getString(
                            CoreR.string.noise_meter_report_saved_app,
                            outcome.relativePath,
                        ),
                        trigger = ReviewPromptTrigger.SAVE_SUCCESS,
                    )
                }
                is NoiseReportSaveOutcome.Failed -> {
                    AppToastHost.showToast(
                        AppContext.getString(CoreR.string.noise_meter_report_save_failed)
                    )
                }
            }
        }
    }

    fun shareReportBitmap(bitmap: Bitmap) {
        componentScope.launch {
            service.shareReportImage(bitmap = bitmap)
        }
    }

    // ─── 私有实现 ──────────────────────────────────────────────────────────

    private fun startCapture() {
        if (captureJob != null) return
        lastSampleTimestampMs = 0L
        currentSecondBucketStartMs = 0L
        currentSecondBucketPeakDb = 0f

        _uiState.update { it.copy(isMeasuring = true, isPaused = false, micError = null) }

        captureJob = service.observeRealtimeSamples()
            .onEach { sample -> handleSample(sample) }
            .catch { error ->
                captureJob = null
                _uiState.update {
                    it.copy(
                        isMeasuring = false,
                        isPaused = true,
                        micError = error.message ?: AppContext.getString(CoreR.string.noise_meter_mic_error),
                    )
                }
            }
            .launchIn(componentScope)
    }

    private fun stopCaptureInternal(keepPausedState: Boolean) {
        captureJob?.cancel()
        captureJob = null
        lastSampleTimestampMs = 0L
        _uiState.update { state ->
            state.copy(
                isMeasuring = false,
                isPaused = if (keepPausedState) state.isPaused else false,
            )
        }
    }

    private fun handleSample(sample: NoiseSample) {
        val now = sample.timestampMs
        val deltaMs = if (lastSampleTimestampMs > 0L) {
            (now - lastSampleTimestampMs).coerceIn(0L, 500L)
        } else {
            100L
        }
        lastSampleTimestampMs = now

        val db = sample.db
        val peakCandidate = maxOf(db, sample.instantDb)

        sampleCount++
        sumLinearEnergy += kotlin.math.exp(ln(10.0) * (db.toDouble() / 10.0))
        if (db < sessionMinDb) sessionMinDb = db
        if (peakCandidate > sessionMaxDb) sessionMaxDb = peakCandidate

        activeAccumulatedMs += deltaMs

        val settings = _uiState.value.settings
        val exceeded = db >= settings.alertThresholdDb
        if (exceeded) {
            exceedAccumulatedMs += deltaMs
            if (settings.vibrateOnExceed && now - lastAlertVibrateMs >= VIBRATE_COOLDOWN_MS) {
                lastAlertVibrateMs = now
                _effects.tryEmit(NoiseMeterEffect.VibrateAlert)
            }
        }

        // 每秒归档一根柱子进入 60 秒实时波形与会话缩略点
        if (currentSecondBucketStartMs == 0L) {
            currentSecondBucketStartMs = now
            currentSecondBucketPeakDb = db
        } else {
            if (db > currentSecondBucketPeakDb) {
                currentSecondBucketPeakDb = db
            }
            if (now - currentSecondBucketStartMs >= 1000L) {
                pushWaveBar(currentSecondBucketPeakDb)
                currentSecondBucketStartMs = now
                currentSecondBucketPeakDb = db
            }
        }

        val leqAvg = if (sampleCount > 0L && sumLinearEnergy > 0.0) {
            (10.0 * log10(sumLinearEnergy / sampleCount.toDouble()))
                .toFloat()
                .let { if (it.isFinite()) it.coerceIn(0f, 120f) else db }
        } else {
            db
        }

        val previewBars = if (recentBars.isEmpty()) {
            listOf(db)
        } else {
            recentBars.toList()
        }

        _uiState.update { state ->
            state.copy(
                isMeasuring = true,
                micError = null,
                isUnprocessedSource = sample.isUnprocessedSource,
                currentDb = db,
                minDb = if (sessionMinDb.isFinite()) sessionMinDb else db,
                avgDb = leqAvg,
                maxDb = if (sessionMaxDb.isFinite()) sessionMaxDb else peakCandidate,
                durationSeconds = (activeAccumulatedMs / 1000L).toInt(),
                exceedSeconds = (exceedAccumulatedMs / 1000L).toInt(),
                recentWaveBars = previewBars,
            )
        }
    }

    private fun pushWaveBar(db: Float) {
        recentBars.addLast(db)
        while (recentBars.size > MAX_WAVE_BARS) {
            recentBars.removeFirst()
        }
        sessionSamples.add(db)
        // 控制内存上限：超过 600 秒自动降采样压缩为 120 点
        if (sessionSamples.size > 600) {
            val compacted = downsampleSamples(sessionSamples, maxPoints = 120)
            sessionSamples.clear()
            sessionSamples.addAll(compacted)
        }
    }

    private fun resetAccumulators() {
        sampleCount = 0L
        sumLinearEnergy = 0.0
        sessionMinDb = Float.POSITIVE_INFINITY
        sessionMaxDb = Float.NEGATIVE_INFINITY
        activeAccumulatedMs = 0L
        exceedAccumulatedMs = 0L
        lastSampleTimestampMs = 0L
        currentSecondBucketStartMs = 0L
        currentSecondBucketPeakDb = 0f
        sessionSamples.clear()
        recentBars.clear()
    }

    private fun buildCurrentSessionRecord(sceneTag: String, note: String): NoiseMeterRecord? {
        val state = _uiState.value
        val current = state.currentDb ?: return null
        val samples = when {
            sessionSamples.isNotEmpty() -> downsampleSamples(sessionSamples, maxPoints = 60)
            state.recentWaveBars.isNotEmpty() -> state.recentWaveBars
            else -> listOf(current)
        }
        val avg = state.avgDb ?: AWeightingFilter.energyAverageDb(samples)
        return NoiseMeterRecord(
            recordedAt = System.currentTimeMillis(),
            durationSeconds = state.durationSeconds.coerceAtLeast(1),
            avgDb = avg,
            minDb = state.minDb ?: current,
            maxDb = state.maxDb ?: current,
            exceedSeconds = state.exceedSeconds,
            thresholdDb = state.settings.alertThresholdDb,
            weightingMode = state.settings.weightingMode,
            sceneTag = sceneTag,
            note = note,
            samples = samples,
        )
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
        ): NoiseMeterComponent
    }

    private companion object {
        const val MAX_WAVE_BARS = 60
        const val VIBRATE_COOLDOWN_MS = 3000L
    }
}
