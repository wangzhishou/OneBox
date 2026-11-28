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

package com.wanbaohe.aiassistant.component

import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.robot.AssistantAvatarRegistry
import com.shifenmiao.storage.AIChatStorage
import com.shifenmiao.storage.AppSharedStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.aiassistant.data.DailyWhisperRepository
import com.wanbaohe.aiassistant.model.AIAssistantTab
import com.wanbaohe.aiassistant.model.DailyWhisper
import com.wanbaohe.aiassistant.model.WhisperMood
import com.wanbaohe.aiassistant.service.DailyWhisperService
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

data class AIAssistantHubUiState(
    val selectedTab: AIAssistantTab = AIAssistantTab.WHISPER,
    val selectedMood: WhisperMood = WhisperMood.WARM,
    val history: List<DailyWhisper> = emptyList(),
    val showFavoritesOnly: Boolean = false,
    val isGenerating: Boolean = false,
    val streamingText: String? = null,
    val errorMessage: String? = null,
    val activeAvatarName: String = AssistantAvatarRegistry.activeRenderer.displayName,
) {
    val displayedHistory: List<DailyWhisper>
        get() = if (showFavoritesOnly) history.filter { it.isFavorite } else history

    val latestWhisper: DailyWhisper?
        get() = history.firstOrNull()
}

class AIAssistantHubComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    @Assisted private val appComponent: AppComponent,
    @Assisted initialTab: AIAssistantTab,
    private val repository: DailyWhisperRepository,
    private val service: DailyWhisperService,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(AIAssistantHubUiState(selectedTab = initialTab))
    val uiState: StateFlow<AIAssistantHubUiState> = _uiState.asStateFlow()

    // ── 悬浮助手控制开关 ──────────────────────────────────────────────
    val isDisableRobot: StateFlow<Boolean> = AppSharedStorage.isDisableRobot
    val isShakeToWakeEnabled: StateFlow<Boolean> = AppSharedStorage.isEnableSensor

    // ── AI 功能开关（从原 AIFeatureSettings 完整迁入） ──────────────────
    val isConversationTitleSummaryEnabled: StateFlow<Boolean> =
        AIChatStorage.isEnableConversationTitleSummary
    val isExpandedReasoningChat: StateFlow<Boolean> =
        AppSharedStorage.isExpandedReasoningChat
    val isExpandedPrompt: StateFlow<Boolean> =
        AppSharedStorage.isExpandedPrompt
    val isExpandedToolCall: StateFlow<Boolean> =
        AppSharedStorage.isExpandedToolCall
    val maxAgentIterations: StateFlow<Int> =
        AIChatStorage.maxAgentIterations
    val maxAgentIterationsRange: IntRange =
        AIChatStorage.MIN_MAX_AGENT_ITERATIONS..AIChatStorage.MAX_MAX_AGENT_ITERATIONS
    val isContextCompactionEnabled: StateFlow<Boolean> =
        AIChatStorage.isEnableContextCompaction

    init {
        componentScope.launch {
            repository.history.collect { list ->
                _uiState.update { it.copy(history = list) }
            }
        }
    }

    fun selectTab(tab: AIAssistantTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun updateShowFloatingRobot(show: Boolean) {
        appComponent.setDisableRobot(!show)
    }

    fun updateShakeToWakeEnabled(enabled: Boolean) {
        AppSharedStorage.saveIsEnableSensor(enabled)
        if (enabled) {
            appComponent.registerShakeListener()
        } else {
            appComponent.unregisterShakeListener()
        }
    }

    fun updateConversationTitleSummaryEnabled(enabled: Boolean) {
        AIChatStorage.saveIsEnableConversationTitleSummary(enabled)
    }

    fun updateExpandedReasoningChat(enabled: Boolean) {
        AppSharedStorage.saveIsExpandedReasoningChat(enabled)
    }

    fun updateExpandedPrompt(enabled: Boolean) {
        AppSharedStorage.saveIsExpandedPrompt(enabled)
    }

    fun updateExpandedToolCall(enabled: Boolean) {
        AppSharedStorage.saveIsExpandedToolCall(enabled)
    }

    fun updateMaxAgentIterations(value: Int) {
        AIChatStorage.saveMaxAgentIterations(value)
    }

    fun updateContextCompactionEnabled(enabled: Boolean) {
        AIChatStorage.saveIsEnableContextCompaction(enabled)
    }

    fun selectMood(mood: WhisperMood) {
        _uiState.update { it.copy(selectedMood = mood) }
    }

    fun toggleFavoritesFilter() {
        _uiState.update { it.copy(showFavoritesOnly = !it.showFavoritesOnly) }
    }

    fun selectAvatarSkin(id: String) {
        if (AssistantAvatarRegistry.select(id)) {
            _uiState.update {
                it.copy(activeAvatarName = AssistantAvatarRegistry.activeRenderer.displayName)
            }
        }
    }

    fun generateNewWhisper() {
        if (_uiState.value.isGenerating) return
        val mood = _uiState.value.selectedMood
        componentScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    streamingText = "",
                    errorMessage = null,
                )
            }
            service.generateWhisper(
                mood = mood,
                onDelta = { partial ->
                    _uiState.update { it.copy(streamingText = partial) }
                },
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingText = null,
                        errorMessage = null,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingText = null,
                        errorMessage = err.message ?: "生成失败，请稍后重试",
                    )
                }
            }
        }
    }

    fun toggleFavorite(id: String) {
        repository.toggleFavorite(id)
    }

    fun deleteWhisper(id: String) {
        repository.delete(id)
    }

    fun clearNonFavoriteHistory() {
        repository.clearHistory(keepFavorites = true)
    }

    fun openTextCard(whisper: DailyWhisper) {
        val text = "${whisper.content}\n\n— OneBox AI · ${whisper.dateKey}"
        onNavigate(Screen.TextCard(initialText = text))
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
            appComponent: AppComponent,
            initialTab: AIAssistantTab = AIAssistantTab.WHISPER,
        ): AIAssistantHubComponent
    }
}
