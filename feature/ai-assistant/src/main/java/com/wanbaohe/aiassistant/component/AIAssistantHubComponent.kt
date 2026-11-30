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
import com.shifenmiao.common.robot.SystemFloatingRobotController
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.model.ScreenParams
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.storage.AIChatStorage
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.utils.appContext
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
    val errorMessage: String? = null,
    val activeAvatarId: String = AssistantAvatarRegistry.activeRenderer.id,
    val helpDocumentId: String? = null,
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
    private val systemFloatingRobotController: SystemFloatingRobotController,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(
        AIAssistantHubUiState(
            selectedTab = initialTab,
            helpDocumentId = configuredHelpDocumentId(),
        )
    )
    val uiState: StateFlow<AIAssistantHubUiState> = _uiState.asStateFlow()

    /** 流式生成文本单独拆流，避免高频 token 刷新触发整页 LazyColumn 重组 */
    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    // ── 悬浮助手控制开关 ──────────────────────────────────────────────
    val isDisableRobot: StateFlow<Boolean> = AppSharedStorage.isDisableRobot
    val isShakeToWakeEnabled: StateFlow<Boolean> = AppSharedStorage.isEnableSensor
    val isSystemFloatingRobotSupported: Boolean = systemFloatingRobotController.isSupported
    val isSystemFloatingRobotRunning: StateFlow<Boolean> = systemFloatingRobotController.isRunning

    private val _hasOverlayPermission = MutableStateFlow(systemFloatingRobotController.hasOverlayPermission())
    val hasOverlayPermission: StateFlow<Boolean> = _hasOverlayPermission.asStateFlow()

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
        componentScope.launch {
            RemoteConfigStorage.rulesChanged.collect {
                val documentId = configuredHelpDocumentId()
                _uiState.update { it.copy(helpDocumentId = documentId) }
            }
        }
    }

    private fun configuredHelpDocumentId(): String? {
        val configured = RemoteConfigStorage.getRemoteConfig()
            .helpBlogDocumentIds
            ?.get(HELP_BLOG_KEY)
            ?.trim()
        return when {
            configured == null -> defaultHelpDocumentId()
            configured.isEmpty() -> null
            else -> configured
        }
    }

    private fun defaultHelpDocumentId(): String = if (FlavorType.fromName().isOverseas) {
        DEFAULT_OVERSEAS_HELP_DOCUMENT_ID
    } else {
        DEFAULT_DOMESTIC_HELP_DOCUMENT_ID
    }

    /** 页面恢复可见时：刷新悬浮窗权限状态，并在刚完成授权返回时自动拉起跨 App 悬浮窗 */
    fun onResume() {
        if (!isSystemFloatingRobotSupported) return
        _hasOverlayPermission.value = systemFloatingRobotController.hasOverlayPermission()
        if (systemFloatingRobotController.resumePendingEnableIfGranted()) {
            // 跨 App 悬浮窗开启时与 App 内悬浮助手互斥
            appComponent.setDisableRobot(true)
        }
    }

    fun selectTab(tab: AIAssistantTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun openHelp() {
        val documentId = _uiState.value.helpDocumentId ?: return
        onNavigate(
            Screen.BlogDetail(
                ScreenParams(documentId = documentId)
            )
        )
    }

    /** App 内与跨 App 悬浮助手互斥：开启 App 内助手时自动关闭跨 App 悬浮窗 */
    fun updateShowFloatingRobot(show: Boolean) {
        if (show && isSystemFloatingRobotRunning.value) {
            systemFloatingRobotController.setEnabled(false)
        }
        appComponent.setDisableRobot(!show)
    }

    /** 开启跨 App 悬浮窗时自动关闭 App 内悬浮助手，保持互斥 */
    fun updateSystemFloatingRobot(enabled: Boolean) {
        val started = systemFloatingRobotController.setEnabled(enabled)
        _hasOverlayPermission.value = systemFloatingRobotController.hasOverlayPermission()
        if (started) {
            appComponent.setDisableRobot(true)
        }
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
            _uiState.update { it.copy(activeAvatarId = id) }
        }
    }

    fun generateNewWhisper() {
        if (_uiState.value.isGenerating) return
        // 统一走全局 AI 准入闸门：BYOK 直连直接执行，自有代理未登录时拉起全局登录，登录成功后自动继续生成
        service.runWithAccessGate(source = LOGIN_SOURCE) {
            executeGenerateWhisper()
        }
    }

    private fun executeGenerateWhisper() {
        if (_uiState.value.isGenerating) return
        val mood = _uiState.value.selectedMood
        componentScope.launch {
            _streamingText.value = ""
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    errorMessage = null,
                )
            }
            service.generateWhisper(
                mood = mood,
                onDelta = { partial ->
                    _streamingText.value = partial
                },
            ).onSuccess {
                _streamingText.value = null
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { err ->
                _streamingText.value = null
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = err.message
                            ?: appContext.getString(CoreR.string.ai_whisper_error_default),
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

    fun chatAboutWhisper(whisper: DailyWhisper) {
        val prompt = appContext.getString(CoreR.string.ai_whisper_chat_prompt, whisper.content)
        onNavigate(
            Screen.AITabChatScreen(
                conversation = Conversation(
                    title = whisper.content.take(24),
                    template = prompt,
                    entryType = AIConversationEntryType.ASSISTANT,
                ),
            ),
        )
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

    companion object {
        private const val LOGIN_SOURCE = "daily_whisper"
        private const val HELP_BLOG_KEY = "AIAssistantHub"
        private const val DEFAULT_DOMESTIC_HELP_DOCUMENT_ID = "fhk8e3f7jtngr0ftzi7zrjv9"
        private const val DEFAULT_OVERSEAS_HELP_DOCUMENT_ID = "rw5t5j0behg5y4g8yj5yank6"
    }
}
