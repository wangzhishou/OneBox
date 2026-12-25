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

package com.wanbaohe.blessingwall.component

import android.graphics.Bitmap
import androidx.compose.material3.ColorScheme
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.wanbaohe.blessingwall.model.BlessingType
import com.wanbaohe.blessingwall.model.BlessingWallOrder
import com.wanbaohe.blessingwall.service.BlessingService
import com.wanbaohe.blessingwall.service.BlessingSoundService
import com.wanbaohe.blessingwall.ui.BlessingStageProtocol
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.engine.android.EngineController
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class BlessingWallComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted("date") date: String?,
    @Assisted("initialType") initialType: String?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val blessingService: BlessingService,
    private val soundService: BlessingSoundService,
    private val shareProvider: ImageShareProvider<Bitmap>,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    /** 当前展示的日期（yyyy-MM-dd）。传入非法日期或未来日期时回退到今天。 */
    val targetDate: String = parseDateOrToday(date, blessingService)

    /** 历史模式：展示过去日期的数据，页面只读。 */
    val isHistoryMode: Boolean = targetDate != blessingService.todayString()

    /** 是否通过深链或历史记录直接定位到了某个具体主题。 */
    val startedDirectlyInDetail: Boolean = isHistoryMode || !initialType.isNullOrBlank()

    private val initialSelectedType: BlessingType? = when {
        !initialType.isNullOrBlank() -> BlessingType.fromKey(initialType) ?: BlessingWallOrder.types().first()
        isHistoryMode -> BlessingWallOrder.types().first()
        else -> null
    }

    private val _uiState = MutableStateFlow(
        BlessingWallUiState(
            selectedType = initialSelectedType,
            lastSelectedType = soundService.getLastSelectedTypeKey()?.let { BlessingType.fromKey(it) },
        )
    )
    val uiState: StateFlow<BlessingWallUiState> = _uiState.asStateFlow()

    val soundEnabled: StateFlow<Boolean> = soundService.soundEnabled
    val ambientEnabled: StateFlow<Boolean> = soundService.ambientEnabled

    /** 懒初始化 OpenGL ES 3.0 静室舞台控制器：手机首页不创建 GL 实例，进入详情或 Pad 双栏时按需启动。 */
    @Volatile
    private var stageController: EngineController? = null

    fun acquireStageController(): EngineController {
        stageController?.let { return it }
        return synchronized(this) {
            stageController ?: EngineController(BlessingStageProtocol.GAME_ID).also {
                stageController = it
            }
        }
    }

    init {
        componentContext.lifecycle.doOnDestroy {
            soundService.stopBlessingAudio()
            synchronized(this) {
                stageController?.close()
                stageController = null
            }
        }

        val countsFlow = if (isHistoryMode) {
            blessingService.observeCounts(targetDate)
        } else {
            blessingService.observeTodayCounts()
        }
        val wishesFlow = if (isHistoryMode) {
            blessingService.observeWishes(targetDate)
        } else {
            blessingService.observeEffectiveWishes()
        }
        val customizationsFlow = if (isHistoryMode) {
            blessingService.observeEffectiveTabCustomizations(targetDate)
        } else {
            blessingService.observeTodayEffectiveTabCustomizations()
        }
        componentScope.launch {
            countsFlow.collect { counts ->
                _uiState.update { it.copy(todayCounts = counts) }
            }
        }
        componentScope.launch {
            wishesFlow.collect { wishes ->
                _uiState.update { it.copy(wishes = wishes) }
            }
        }
        componentScope.launch {
            customizationsFlow.collect { customizations ->
                _uiState.update { it.copy(tabCustomizations = customizations) }
            }
        }
        componentScope.launch {
            RemoteConfigStorage.rulesChanged.collect {
                val remoteTabTexts = RemoteConfigStorage.getRemoteConfig()
                    .blessingWallTabTexts
                    .orEmpty()
                    .mapNotNull { tabText ->
                        BlessingType.fromKey(tabText.type.orEmpty())?.let { it to tabText }
                    }
                    .toMap()
                _uiState.update { it.copy(remoteTabTexts = remoteTabTexts) }
            }
        }
    }

    fun selectType(type: BlessingType, playSwitchTick: Boolean = false) {
        val changed = _uiState.value.selectedType != type
        soundService.setActiveTheme(type)
        if (playSwitchTick && changed) {
            soundService.playSwitchSanctuary()
        }
        if (!isHistoryMode) {
            soundService.saveLastSelectedTypeKey(type.key)
        }
        _uiState.update {
            it.copy(
                selectedType = type,
                lastSelectedType = if (isHistoryMode) it.lastSelectedType else type,
            )
        }
        stageController?.let { BlessingStageProtocol.sendArchetype(it, type) }
    }

    fun exitDetail() {
        soundService.pauseAudio()
        if (startedDirectlyInDetail) {
            onGoBack()
        } else {
            _uiState.update { it.copy(selectedType = null) }
        }
    }

    fun pauseSession() {
        soundService.pauseAudio()
        stageController?.setPaused(true)
    }

    fun resumeSession() {
        soundService.resumeAudio()
        stageController?.setPaused(false)
    }

    fun stopAudio() {
        soundService.stopBlessingAudio()
    }

    fun toggleSoundEnabled() {
        soundService.setSoundEnabled(!soundEnabled.value)
    }

    fun toggleAmbientEnabled() {
        soundService.setAmbientEnabled(!ambientEnabled.value)
    }

    fun syncTheme(scheme: ColorScheme) {
        stageController?.let { BlessingStageProtocol.sendTheme(it, scheme) }
    }

    fun syncArchetype(type: BlessingType) {
        soundService.setActiveTheme(type)
        stageController?.let { BlessingStageProtocol.sendArchetype(it, type) }
    }

    fun syncStageState(
        heroCenterX: Float,
        heroCenterYFromBottom: Float,
        heroRadius: Float,
        chargeLevel: Float,
        ritualProgress: Float,
    ) {
        stageController?.let {
            BlessingStageProtocol.sendStageState(
                controller = it,
                heroCenterX = heroCenterX,
                heroCenterYFromBottom = heroCenterYFromBottom,
                heroRadius = heroRadius,
                chargeLevel = chargeLevel,
                ritualProgress = ritualProgress,
            )
        }
    }

    fun syncPlayback(staticMode: Boolean, paused: Boolean) {
        stageController?.let { BlessingStageProtocol.sendPlayback(it, staticMode, paused) }
    }

    fun triggerStageRipple(normX: Float, normYFromBottom: Float, strength: Float = 1.0f) {
        stageController?.let { BlessingStageProtocol.triggerRipple(it, normX, normYFromBottom, strength) }
    }

    fun orbitStage(deltaYawRad: Float, deltaPitchRad: Float) {
        stageController?.let { BlessingStageProtocol.sendOrbitDelta(it, deltaYawRad, deltaPitchRad) }
    }

    /** 分享专属祈福签，并记录活动日志。 */
    fun sharePosterBitmap(
        type: BlessingType,
        displayTitle: String,
        wish: String,
        bitmap: Bitmap,
        onComplete: () -> Unit = {},
    ) {
        val activeDate = if (isHistoryMode) targetDate else blessingService.todayString()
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
            launch(ioDispatcher) {
                blessingService.recordPosterShared(
                    type = type,
                    date = activeDate,
                    displayTitle = displayTitle,
                    wish = wish,
                )
            }
        }
    }

    /**
     * 触发祈福交互：
     * - [isChannelRelease] 为 false 时为轻敲 `+1`，true 时为长按蓄力祈愿 `+3`；
     * - 即时播放代码化物理器物音效（随触点横坐标微移立体声声像），并在 9 / 27 / 108 击触发周期共鸣。
     */
    fun onBless(
        type: BlessingType,
        touchNormX: Float = 0.5f,
        touchNormYFromBottom: Float = 0.5f,
        isChannelRelease: Boolean = false,
    ) {
        if (isHistoryMode) return
        val prevCount = _uiState.value.todayCounts[type] ?: 0
        val delta = if (isChannelRelease) CHANNEL_BLESS_DELTA else 1
        val nextCount = prevCount + delta
        val pan = ((touchNormX - 0.5f) * 0.9f).coerceIn(-0.45f, 0.45f)

        soundService.setActiveTheme(type)
        if (isChannelRelease) {
            soundService.playChannelRelease(type = type, pan = pan)
            triggerStageRipple(touchNormX, touchNormYFromBottom, strength = 1.75f)
        } else {
            soundService.playTap(type = type, pan = pan, stepCount = nextCount)
            triggerStageRipple(touchNormX, touchNormYFromBottom, strength = 1.0f)
        }

        // 周期仪式共鸣：108 击大圆满 / 27 击或 9 击小圆满
        val crossedGrand = (prevCount / GRAND_CYCLE) < (nextCount / GRAND_CYCLE)
        val crossedMinor = !crossedGrand && ((prevCount / MINOR_CYCLE) < (nextCount / MINOR_CYCLE))
        if (crossedGrand) {
            soundService.playMilestone(type = type, grand = true)
            triggerStageRipple(0.5f, 0.54f, strength = 1.95f)
        } else if (crossedMinor && !isChannelRelease) {
            soundService.playMilestone(type = type, grand = false)
        }

        componentScope.launch(ioDispatcher) {
            blessingService.bless(type = type, times = delta)
        }
    }

    /** 主动朗读心愿（由顶栏「更多」触发，不再于点击时自动播报）。 */
    fun speakWish(type: BlessingType, text: String) {
        if (text.isBlank()) return
        componentScope.launch {
            soundService.speakWish(type, text)
        }
    }

    fun saveWish(type: BlessingType, content: String, displayTitle: String) {
        if (isHistoryMode) return
        soundService.playWishSeal()
        triggerStageRipple(0.5f, 0.50f, strength = 1.35f)
        componentScope.launch(ioDispatcher) {
            blessingService.saveWish(
                type = type,
                content = content,
                date = blessingService.todayString(),
                actorType = "USER",
                displayTitle = displayTitle,
            )
        }
    }

    fun saveTabCustomization(type: BlessingType, title: String, subtitle: String) {
        if (isHistoryMode) return
        componentScope.launch(ioDispatcher) {
            blessingService.saveTabCustomization(
                type = type,
                title = title,
                subtitle = subtitle,
            )
        }
    }

    fun navigateToRecord() {
        soundService.pauseAudio()
        onNavigate(Screen.BlessingWallRecord)
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            @Assisted("date") date: String?,
            @Assisted("initialType") initialType: String?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): BlessingWallComponent
    }

    companion object {
        const val CHANNEL_BLESS_DELTA = 3
        const val MINOR_CYCLE = 9
        const val GRAND_CYCLE = 108
    }
}

private fun parseDateOrToday(date: String?, blessingService: BlessingService): String {
    val today = blessingService.todayString()
    if (date.isNullOrBlank()) return today
    return runCatching {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val parsed = LocalDate.parse(date, formatter)
        val todayDate = LocalDate.parse(today, formatter)
        if (parsed.isAfter(todayDate)) today else parsed.format(formatter)
    }.getOrDefault(today)
}
