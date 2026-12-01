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
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.wanbaohe.blessingwall.model.BlessingType
import com.wanbaohe.blessingwall.model.BlessingWallOrder
import com.wanbaohe.blessingwall.service.BlessingService
import com.wanbaohe.blessingwall.service.BlessingSoundService
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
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

    init {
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

    fun selectType(type: BlessingType) {
        soundService.stopBlessingAudio()
        if (!isHistoryMode) {
            soundService.saveLastSelectedTypeKey(type.key)
        }
        _uiState.update {
            it.copy(
                selectedType = type,
                lastSelectedType = if (isHistoryMode) it.lastSelectedType else type,
            )
        }
    }

    fun exitDetail() {
        soundService.stopBlessingAudio()
        if (startedDirectlyInDetail) {
            onGoBack()
        } else {
            _uiState.update { it.copy(selectedType = null) }
        }
    }

    fun stopAudio() {
        soundService.stopBlessingAudio()
    }

    fun toggleSoundEnabled() {
        soundService.setSoundEnabled(!soundEnabled.value)
    }

    /** 分享专属祈福海报，并记录活动日志。 */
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

    fun onBless(type: BlessingType, spokenText: String) {
        if (isHistoryMode) return
        if (type == BlessingType.WOODEN_FISH) {
            soundService.playWoodenFish()
        } else {
            componentScope.launch { soundService.playBlessingAudio(type, spokenText) }
        }
        componentScope.launch(ioDispatcher) {
            blessingService.bless(type)
        }
    }

    fun saveWish(type: BlessingType, content: String, displayTitle: String) {
        // 历史模式保持与计数一致的只读语义；非历史模式动态取当天日期避免跨午夜写入昨天
        if (isHistoryMode) return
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
        soundService.stopBlessingAudio()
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
}

private fun parseDateOrToday(date: String?, blessingService: BlessingService): String {
    val today = blessingService.todayString()
    if (date.isNullOrBlank()) return today
    return runCatching {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val parsed = LocalDate.parse(date, formatter)
        val todayDate = LocalDate.parse(today, formatter)
        // 未来日期不允许进入历史只读态，统一回退今天
        if (parsed.isAfter(todayDate)) today else parsed.format(formatter)
    }.getOrDefault(today)
}
