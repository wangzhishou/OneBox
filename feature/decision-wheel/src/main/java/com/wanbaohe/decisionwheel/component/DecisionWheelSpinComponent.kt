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

package com.wanbaohe.decisionwheel.component

import android.content.Context
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.shifenmiao.database.decision_wheel.entity.WheelHistoryEntity
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import dagger.hilt.android.qualifiers.ApplicationContext
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.review.ReviewPromptHost
import com.wanbaohe.core.ui.review.ReviewPromptTrigger
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.widget.other.computeWheelSectorRanges
import com.wanbaohe.decisionwheel.audio.DecisionWheelAcousticEngine
import com.wanbaohe.decisionwheel.audio.DecisionWheelHaptics
import com.wanbaohe.decisionwheel.data.DecisionWheelPresetsProvider
import com.wanbaohe.decisionwheel.data.WheelRepository
import com.wanbaohe.decisionwheel.data.WheelSettingsHolder
import com.wanbaohe.decisionwheel.ui.DecisionWheelStageProtocol
import com.wanbaohe.decisionwheel.ui.WheelDialTextureBaker
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.EngineSnapshot
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.random.Random

/**
 * 转盘 Spin 主舞台状态
 */
@Immutable
data class DecisionWheelSpinUiState(
    val wheels: List<DecisionWheel> = emptyList(),
    val currentWheelId: String? = null,
    val isSpinning: Boolean = false,
    /** 已停稳的结果扇区下标；null 表示本次还没转过 */
    val settledIndex: Int? = null,
    val showResult: Boolean = false,
    /** 当前指针正下方或轻点检视的扇区下标（供舞台轻量浮标与 Pad 右舱高亮） */
    val pointerSectorIndex: Int? = null,
) {
    val currentWheel: DecisionWheel?
        get() = wheels.firstOrNull { it.id == currentWheelId } ?: wheels.firstOrNull()

    /** 可参与抽取的选项数（用于判定"全部抽完"） */
    val activeCount: Int
        get() = currentWheel?.options?.count { it.enabled && it.weight > 0f } ?: 0
}

/**
 * 转盘主舞台组件。
 *
 * 职责边界：
 * - 决定"转到哪个结果"（按权重抽样），并反算出对齐 12 点指针的目标角度 —— 结果唯一真相在这里；
 * - 持有 3D GLES 舞台控制器 [EngineController]、纯代码声学引擎 [DecisionWheelAcousticEngine]
 *   与速度耦合触觉引擎 [DecisionWheelHaptics]，实现过钉声音/弹簧拨片/线性马达三者样本级同步；
 * - 支持 Pad 右舱直接微调选项权重、启停与即时切盘，改权即刻重烘 3D 盘面与销钉。
 */
class DecisionWheelSpinComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted("onGoBack") private val onGoBack: () -> Unit,
    @Assisted("onOpenWheelList") private val onOpenWheelList: () -> Unit,
    @Assisted private val onNavigate: (SpinDestination) -> Unit,
    private val repository: WheelRepository,
    private val presetsProvider: DecisionWheelPresetsProvider,
    private val settingsHolder: WheelSettingsHolder,
    @ApplicationContext appContext: Context,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    val templates: List<DecisionWheelPresetsProvider.PresetDefinitionLocalized>
        get() = presetsProvider.presets()

    companion object {
        val SPIN_EASING: Easing = CubicBezierEasing(0.33f, 0f, 0.2f, 1f)
    }

    private val _uiState = MutableStateFlow(DecisionWheelSpinUiState())
    val uiState = _uiState.asStateFlow()

    val settings: StateFlow<WheelSettings> = settingsHolder.settings

    val history: StateFlow<List<WheelHistoryEntity>> = repository.observeAllHistory()
        .stateIn(componentScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val acousticEngine = DecisionWheelAcousticEngine()
    private val haptics = DecisionWheelHaptics(appContext)

    @Volatile
    private var stageController: EngineController? = null

    private var bakeJob: Job? = null
    private var lastPegSeq = -1
    private var lastSettledNonce = -1
    private var pendingWinnerIndex: Int? = null

    /**
     * 盘面当前角度（度，累积值）。
     */
    var rotationDeg: Float = 0f
        private set

    fun setRotation(value: Float) {
        rotationDeg = value
    }

    fun acquireStageController(): EngineController {
        stageController?.let { return it }
        return synchronized(this) {
            stageController ?: EngineController(DecisionWheelStageProtocol.GAME_ID).also {
                stageController = it
            }
        }
    }

    init {
        acousticEngine.enabled = settingsHolder.current().soundEnabled
        initWheel()
        observeWheels()
        observeSettings()
        componentContext.lifecycle.doOnDestroy {
            bakeJob?.cancel()
            acousticEngine.release()
            haptics.cancel()
            synchronized(this) {
                stageController?.close()
                stageController = null
            }
        }
    }

    private fun initWheel() {
        componentScope.launch {
            val wheels = repository.getAllWheels().firstOrNull().orEmpty()
            _uiState.update {
                val chosen = it.currentWheelId
                    ?: settingsHolder.currentLastWheelId()?.takeIf { savedId ->
                        wheels.any { w -> w.id == savedId }
                    }
                    ?: wheels.firstOrNull()?.id
                it.copy(
                    wheels = wheels,
                    currentWheelId = chosen
                )
            }
        }
    }

    private fun observeWheels() {
        componentScope.launch {
            repository.getAllWheels().collect { wheels ->
                _uiState.update {
                    val stillExists = wheels.any { w -> w.id == it.currentWheelId }
                    val fallbackId = settingsHolder.currentLastWheelId()
                        ?.takeIf { savedId -> wheels.any { w -> w.id == savedId } }
                        ?: wheels.firstOrNull()?.id
                    it.copy(
                        wheels = wheels,
                        currentWheelId = if (stillExists) it.currentWheelId else fallbackId
                    )
                }
                restoreRemovedIfDisabled()
            }
        }
    }

    private fun observeSettings() {
        componentScope.launch {
            settingsHolder.settings.collect { s ->
                acousticEngine.enabled = s.soundEnabled
                restoreRemovedIfDisabled()
            }
        }
    }

    private fun restoreRemovedIfDisabled() {
        if (settingsHolder.current().removeOnSpin) return
        val hasRemoved = _uiState.value.wheels.any { w -> w.options.any { !it.enabled } }
        if (hasRemoved) {
            componentScope.launch { repository.resetAllOptionsEnabled() }
        }
    }

    // ─── 3D 舞台同步与快照消费 ───────────────────────────────────────────────

    fun pauseSession() {
        stageController?.setPaused(true)
        acousticEngine.pause()
    }

    fun resumeSession() {
        stageController?.setPaused(false)
        acousticEngine.resume()
    }

    fun syncPlayback(staticMode: Boolean, paused: Boolean) {
        stageController?.let {
            DecisionWheelStageProtocol.sendPlayback(it, staticMode = staticMode, paused = paused)
        }
    }

    fun syncTheme(
        primary: Color,
        secondary: Color,
        tertiary: Color,
        surface: Color,
        onSurface: Color,
        isDark: Boolean,
    ) {
        stageController?.let {
            DecisionWheelStageProtocol.sendTheme(
                controller = it,
                primary = primary,
                secondary = secondary,
                tertiary = tertiary,
                surface = surface,
                onSurface = onSurface,
                isDark = isDark,
            )
        }
    }

    fun syncLayout(
        heroCenterX: Float,
        heroCenterYFromBottom: Float,
        heroScale: Float,
        pitchRad: Float = 0.36f,
        yawRad: Float = 0f,
        depthFactor: Float = 0.55f,
    ) {
        stageController?.let {
            DecisionWheelStageProtocol.sendLayout(
                controller = it,
                heroCenterX = heroCenterX,
                heroCenterYFromBottom = heroCenterYFromBottom,
                heroScale = heroScale,
                pitchRad = pitchRad,
                yawRad = yawRad,
                depthFactor = depthFactor,
            )
        }
    }

    fun syncTilt(tiltX: Float, tiltY: Float) {
        stageController?.let {
            DecisionWheelStageProtocol.sendTilt(it, tiltX, tiltY)
        }
    }

    fun orbit3D(deltaYawRad: Float, deltaPitchRad: Float) {
        if (settingsHolder.current().viewMode == WheelViewMode.MODE_2D) return
        stageController?.let {
            DecisionWheelStageProtocol.sendOrbitDelta(it, deltaYawRad, deltaPitchRad)
        }
    }

    fun resetViewPerspective(heroCenterX: Float, heroCenterYFromBottom: Float, heroScale: Float) {
        val mode = settingsHolder.current().viewMode
        syncLayout(
            heroCenterX = heroCenterX,
            heroCenterYFromBottom = heroCenterYFromBottom,
            heroScale = heroScale,
            pitchRad = mode.pitchRad,
            yawRad = 0f,
            depthFactor = mode.depthFactor,
        )
    }

    fun syncHubPress(pressDepth: Float) {
        stageController?.let {
            DecisionWheelStageProtocol.sendHubPress(it, pressDepth)
        }
    }

    fun syncDialTextureAndPegs(
        options: List<WheelOption>,
        isDark: Boolean,
        removedBaseColor: Color,
    ) {
        val controller = stageController ?: return
        if (options.size < 2) return
        val ranges = computeWheelSectorRanges(options.map { it.weight })
        DecisionWheelStageProtocol.sendPegs(controller, ranges.map { it.startOffsetDeg })

        bakeJob?.cancel()
        bakeJob = componentScope.launch {
            val payload = withContext(Dispatchers.Default) {
                WheelDialTextureBaker.bakeDialTexturePayload(
                    options = options,
                    isDark = isDark,
                    removedBaseColor = removedBaseColor,
                )
            }
            stageController?.let { ctrl ->
                DecisionWheelStageProtocol.uploadDialTexture(ctrl, payload)
                DecisionWheelStageProtocol.sendSnapAngle(ctrl, rotationDeg, clearHighlight = false)
            }
        }
    }

    fun sendDragDelta(deltaDeg: Float, isDragging: Boolean) {
        if (_uiState.value.isSpinning) return
        if (isDragging) {
            rotationDeg += deltaDeg
        }
        stageController?.let {
            DecisionWheelStageProtocol.sendDragDelta(it, deltaDeg, isDragging)
        }
    }

    fun highlightSector(index: Int?) {
        val options = _uiState.value.currentWheel?.options.orEmpty()
        val ranges = computeWheelSectorRanges(options.map { it.weight })
        val range = index?.let { ranges.getOrNull(it) }
        _uiState.update { it.copy(pointerSectorIndex = index) }
        stageController?.let { ctrl ->
            if (range != null) {
                DecisionWheelStageProtocol.sendHighlight(ctrl, true, range.startOffsetDeg, range.sweepDeg)
            } else {
                DecisionWheelStageProtocol.sendHighlight(ctrl, false, 0f, 0f)
            }
        }
    }

    /**
     * 消费 C++ 3D 引擎帧快照：
     * - 过钉事件（pegSeq 递增）→ 精确触发纯代码棘轮声 + 速度耦合线性马达；
     * - 停稳事件（settledNonce 递增）→ 精确落库历史 + 磬铃和弦 + 双击落锁触觉 + 原位结果卡。
     */
    fun onStageSnapshot(snapshot: EngineSnapshot) {
        val pegSeq = snapshot.integers[0]
        val sectorIndex = snapshot.integers[1]
        val settledNonce = snapshot.integers[3]
        val angleDeg = snapshot.floats[0]
        val speedRadSec = snapshot.floats[1]
        val isManualDrag = snapshot.floats[2] > 0.5f

        rotationDeg = angleDeg

        if (lastPegSeq < 0) {
            lastPegSeq = pegSeq
            lastSettledNonce = settledNonce
            return
        }

        if (pegSeq != lastPegSeq) {
            lastPegSeq = pegSeq
            val curSettings = settingsHolder.current()
            if (curSettings.soundEnabled) {
                if (isManualDrag) {
                    acousticEngine.playManualDetent(sectorIndex)
                } else {
                    acousticEngine.playPegTick(speedRadSec, sectorIndex)
                }
            }
            if (curSettings.hapticsEnabled) {
                haptics.tickForSpeed(speedRadSec, manualDrag = isManualDrag)
            }
            if (sectorIndex >= 0) {
                _uiState.update { it.copy(pointerSectorIndex = sectorIndex) }
            }
        }

        if (settledNonce != lastSettledNonce) {
            lastSettledNonce = settledNonce
            val winner = pendingWinnerIndex ?: snapshot.integers[4].takeIf { it >= 0 }
            pendingWinnerIndex = null
            if (winner != null) {
                onSpinSettled(winner)
            }
        }
    }

    // ─── 旋转核心真相 ────────────────────────────────────────────────────────

    fun planSpin(currentRotation: Float): SpinPlan? {
        val wheel = _uiState.value.currentWheel ?: return null
        val options = wheel.options
        if (options.size < 2) return null

        val winnerIndex = weightedIndex(options)
        if (winnerIndex < 0) return null

        val ranges = computeWheelSectorRanges(options.map { it.weight })
        val winnerRange = ranges.getOrNull(winnerIndex) ?: return null
        // 在命中扇区安全中段（±26% 宽度内）做自然微随机偏移，既绝不压销钉尖，又避免每次死板停在正中
        val safeJitter = (Random.nextFloat() - 0.5f) * winnerRange.sweepDeg * 0.52f
        val targetOffset = winnerRange.centerOffsetDeg + safeJitter
        val desired = (-targetOffset).mod(360f)
        val delta = (desired - currentRotation.mod(360f) + 360f).mod(360f)

        val duration = settingsHolder.current().spinDurationMillis
        val turns = (5 + Random.nextInt(4))
        val target = currentRotation + turns * 360f + delta

        return SpinPlan(
            winnerIndex = winnerIndex,
            targetRotation = target,
            durationMillis = duration,
            turns = turns
        )
    }

    /**
     * 启动一次 3D 物理旋转（由 C++ 120Hz 引擎驱动，停稳后经 [onStageSnapshot] 回调落库）。
     */
    fun triggerSpin(flingVelocityDegSec: Float = 0f): Boolean {
        if (_uiState.value.isSpinning) return false
        if (_uiState.value.activeCount < 2) return false
        val wheel = _uiState.value.currentWheel ?: return false
        val plan = planSpin(rotationDeg) ?: return false

        val boost = (abs(flingVelocityDegSec) / 900f).coerceIn(0f, 1.8f)
        val extraTurns = (boost * 2.5f).toInt()
        val targetRotation = plan.targetRotation + extraTurns * 360f
        val durationSec = (plan.durationMillis * (1f + boost * 0.22f)) / 1000f

        val ranges = computeWheelSectorRanges(wheel.options.map { it.weight })
        val winnerRange = ranges.getOrNull(plan.winnerIndex) ?: return false

        pendingWinnerIndex = plan.winnerIndex
        _uiState.update {
            it.copy(isSpinning = true, showResult = false, settledIndex = null)
        }

        if (settingsHolder.current().soundEnabled) {
            acousticEngine.playHubPress()
        }
        if (settingsHolder.current().hapticsEnabled) {
            haptics.hubClick()
        }

        stageController?.let { ctrl ->
            DecisionWheelStageProtocol.sendStartSpin(
                controller = ctrl,
                targetAngleDeg = targetRotation,
                durationSec = durationSec,
                winnerIndex = plan.winnerIndex,
                winnerStartDeg = winnerRange.startOffsetDeg,
                winnerSweepDeg = winnerRange.sweepDeg,
                boostFactor = boost,
            )
        }
        return true
    }

    private fun weightedIndex(options: List<WheelOption>): Int {
        val candidates = options.mapIndexedNotNull { index, option ->
            if (option.enabled && option.weight > 0f) index to option.weight.toDouble() else null
        }
        if (candidates.isEmpty()) return -1

        val total = candidates.sumOf { it.second }
        if (total <= 0.0) return candidates.random().first

        var r = Random.nextDouble() * total
        candidates.forEach { (index, weight) ->
            r -= weight
            if (r <= 0.0) return index
        }
        return candidates.last().first
    }

    fun onSpinSettled(winnerIndex: Int) {
        componentScope.launch {
            val wheel = _uiState.value.currentWheel ?: return@launch
            val option = wheel.options.getOrNull(winnerIndex) ?: return@launch

            repository.saveHistory(wheel.id, wheel.title, option)
            repository.updateWheelUsage(wheel.id)
            settingsHolder.setLastWheelId(wheel.id)

            if (settingsHolder.current().removeOnSpin) {
                repository.setOptionEnabled(option.id, false)
            }

            _uiState.update {
                it.copy(
                    isSpinning = false,
                    settledIndex = winnerIndex,
                    pointerSectorIndex = winnerIndex,
                    showResult = true
                )
            }

            ReviewPromptHost.notifySuccess(ReviewPromptTrigger.DECISION_WHEEL_SUCCESS)

            if (settingsHolder.current().soundEnabled) {
                acousticEngine.playRevealChime()
            }
            if (settingsHolder.current().hapticsEnabled) {
                haptics.settleConfirm()
            }
        }
    }

    fun cancelSpin() {
        pendingWinnerIndex = null
        if (_uiState.value.isSpinning) {
            _uiState.update { it.copy(isSpinning = false) }
            stageController?.let {
                DecisionWheelStageProtocol.sendSnapAngle(it, rotationDeg, clearHighlight = true)
            }
        }
    }

    fun dismissResult() {
        _uiState.update { it.copy(showResult = false) }
        stageController?.let {
            DecisionWheelStageProtocol.sendHighlight(it, false, 0f, 0f)
        }
    }

    fun restoreRemovedOptions() {
        val wheel = _uiState.value.currentWheel ?: return
        componentScope.launch { repository.resetOptionsEnabled(wheel.id) }
    }

    // ─── Pad 右舱快捷联动操作（实时调权 / 单项启停 / 历史清理） ──────────────

    fun adjustOptionWeight(optionId: String, delta: Float) {
        val wheel = _uiState.value.currentWheel ?: return
        val updated = wheel.options.map { opt ->
            if (opt.id == optionId) {
                opt.copy(weight = (opt.weight + delta).coerceIn(0.5f, 10f))
            } else opt
        }
        componentScope.launch {
            repository.updateWheel(wheel.copy(options = updated))
        }
    }

    fun setOptionEnabled(optionId: String, enabled: Boolean) {
        componentScope.launch {
            repository.setOptionEnabled(optionId, enabled)
        }
    }

    fun deleteHistory(historyId: Long) {
        componentScope.launch { repository.deleteHistory(historyId) }
    }

    fun toggleSound() {
        val cur = settingsHolder.current()
        val next = !cur.soundEnabled
        settingsHolder.update(cur.copy(soundEnabled = next))
        acousticEngine.enabled = next
        if (next) acousticEngine.playHubPress()
    }

    fun toggleRemoveOnSpin() {
        val cur = settingsHolder.current()
        settingsHolder.update(cur.copy(removeOnSpin = !cur.removeOnSpin))
    }

    fun cycleViewMode() {
        val modes = WheelViewMode.entries
        val cur = settingsHolder.current()
        val next = modes[(modes.indexOf(cur.viewMode) + 1) % modes.size]
        settingsHolder.update(cur.copy(viewMode = next))
    }

    /**
     * 在切换抽屉/右舱中直接选中预置模板：若库里已有同名转盘直接切过去，
     * 否则用 HCT 柔釉色自动落库并切换，保证切换列表与大厅完整一致。
     */
    fun selectTemplate(template: DecisionWheelPresetsProvider.PresetDefinitionLocalized) {
        componentScope.launch {
            val existing = _uiState.value.wheels.firstOrNull { it.title == template.title }
                ?: repository.getAllWheels().firstOrNull()?.firstOrNull { it.title == template.title }
            if (existing != null) {
                switchWheel(existing.id)
                return@launch
            }
            val backgrounds = ColorGenerator.generateHarmoniousWheelColors(
                baseColor = template.seedColor,
                count = template.options.size
            )
            val wheel = DecisionWheel(
                title = template.title,
                options = template.options.mapIndexed { i, name ->
                    WheelOption(
                        name = name,
                        color = backgrounds.getOrNull(i) ?: template.seedColor
                    )
                }
            )
            repository.saveWheel(wheel)
            switchWheel(wheel.id)
        }
    }

    // ─── 导航与设置 ─────────────────────────────────────────────────────────

    fun switchWheel(wheelId: String) {
        settingsHolder.setLastWheelId(wheelId)
        pendingWinnerIndex = null
        _uiState.update {
            it.copy(
                currentWheelId = wheelId,
                isSpinning = false,
                showResult = false,
                settledIndex = null,
                pointerSectorIndex = null
            )
        }
        stageController?.let {
            DecisionWheelStageProtocol.sendSnapAngle(it, rotationDeg, clearHighlight = true)
        }
    }

    fun updateSettings(settings: WheelSettings) {
        settingsHolder.update(settings)
    }

    fun goBack() = onGoBack()
    fun openWheelList() = onOpenWheelList()
    fun openEditor() = onNavigate(SpinDestination.Editor)
    fun openHistory() = onNavigate(SpinDestination.History)
    fun openSettings() = onNavigate(SpinDestination.Settings)

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            @Assisted("onGoBack") onGoBack: () -> Unit,
            @Assisted("onOpenWheelList") onOpenWheelList: () -> Unit,
            onNavigate: (SpinDestination) -> Unit
        ): DecisionWheelSpinComponent
    }
}
