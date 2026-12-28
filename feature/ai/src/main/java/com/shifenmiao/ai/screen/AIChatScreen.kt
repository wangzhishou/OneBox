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

package com.shifenmiao.ai.screen

import com.wanbaohe.core.ui.widget.glass.GlassIconButton

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.rememberSelectionState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.ai.a2ui.LocalA2uiRenderProvider
import com.shifenmiao.ai.a2ui.LocalA2uiSubmitHandler
import com.shifenmiao.ai.component.AIChatComponent
import com.shifenmiao.ai.component.LocalAiMarkdownSelectionItems
import com.shifenmiao.ai.component.AgentToolCallUIState
import com.shifenmiao.ai.component.ChatErrorMessage
import com.shifenmiao.ai.component.ChatLoadingIndicator
import com.shifenmiao.ai.component.RobotMessageFooter
import com.shifenmiao.ai.component.ToolCallHistoryCard
import com.shifenmiao.ai.logic.ChatInputComponent
import com.shifenmiao.ai.model.MessageUiModel
import com.shifenmiao.ai.ui.AIChatBottom
import com.shifenmiao.ai.ui.AIContentNotice
import com.shifenmiao.ai.ui.ByokLoadingHint
import com.shifenmiao.ai.ui.AIPromptsPickerBottomSheet
import com.shifenmiao.ai.ui.NewChatInput
import com.shifenmiao.ai.ui.PlaceHolderMessageCard
import com.shifenmiao.ai.ui.RecentQuestionsBottomSheet
import com.shifenmiao.ai.ui.ToolCenterBottomSheet
import com.shifenmiao.ai.ui.rememberUniqueMessageLazyKeys
import com.wanbaohe.base.ui.DisableContainer
import com.shifenmiao.common.components.text.TextSelectionMenuContainer
import com.shifenmiao.common.components.text.defaultTextSelectionMenuItems
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ai.AIModelsPickerBottomSheet
import com.shifenmiao.common.ui.rememberMarkdownCodeActions
import com.shifenmiao.core.R
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import com.shifenmiao.model.ai.AIChatMode
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.shifenmiao.model.ai.resolveChatMode
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.image.ImageViewerInfo
import com.shifenmiao.model.state.ChatUIState
import com.shifenmiao.model.state.LocalChatUIState
import com.shifenmiao.model.state.PageState
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.scrollToContentStart
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.markdown.LocalMarkdownSelectionGroup
import com.wanbaohe.markdown.MarkdownSelectionGroup
import com.t8rin.imagetoolbox.core.utils.getString
import kotlinx.coroutines.launch
import java.util.Date
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRadioChecked

@Composable
fun AIChatScreen(
    appComponent: AppComponent,
    aiChatComponent: AIChatComponent
) {
    val chatUIState by aiChatComponent.chatUIState.collectAsState()
    val conversation by aiChatComponent.conversation.collectAsState()
    val messageUiModels by aiChatComponent.messageUiModels.collectAsState()
    val showCancelConfirm by aiChatComponent.showCancelConfirmDialog.collectAsState()
    val isPromptOnly = conversation.entryType == AIConversationEntryType.PROMPT &&
        messageUiModels.isEmpty()
    // 提示词和消息列表的 index 0 含义不同，切换时不沿用上一份滚动位置。
    val lazyListState = key(conversation.id, isPromptOnly) { rememberLazyListState() }
    val coroutineScope = rememberCoroutineScope()
    val onNavigate = LocalOnNavigate.current
    val isAtBottom by remember(lazyListState) {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset == 0
        }
    }
    val showButton = messageUiModels.isNotEmpty() && !isAtBottom
    var hasUnseenNewMessage by remember(lazyListState) { mutableStateOf(false) }

    LaunchedEffect(lazyListState, messageUiModels.size, chatUIState.pageState) {
        if (messageUiModels.isNotEmpty() && chatUIState.pageState != PageState.INITIALIZING) {
            if (isAtBottom) {
                lazyListState.scrollToItem(0)
                hasUnseenNewMessage = false
            } else {
                hasUnseenNewMessage = true
            }
        }
    }
    LaunchedEffect(isAtBottom) {
        if (isAtBottom) hasUnseenNewMessage = false
    }
    CompositionLocalProvider(
        LocalChatUIState provides chatUIState,
    ) {
        BaseScreen(
            title = conversation.miniAppTitle(),
            actions = {
                if (!conversation.entryType.isEditor) DisableContainer(
                    enabled = chatUIState.pageState != PageState.INITIALIZING
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!chatUIState.showHistory) {
                            GlassIconButton(onClick = {
                                onNavigate(
                                    Screen.AIHistoryCenter(
                                        initialFilter = when (conversation.entryType) {
                                            AIConversationEntryType.PROMPT -> AIConversationEntryType.PROMPT
                                            AIConversationEntryType.AGENT -> AIConversationEntryType.AGENT
                                            AIConversationEntryType.DUEL -> AIConversationEntryType.DUEL
                                            AIConversationEntryType.ASSISTANT -> AIConversationEntryType.ASSISTANT
                                            else -> null
                                        }
                                    )
                                )
                            }) {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
                                    contentDescription = stringResource(R.string.history),
                                )
                            }
                        }

                        GlassIconButton(onClick = {
                            aiChatComponent.changeConversationId(Date().time.toString())
                        }) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAddAiChat,
                                contentDescription = stringResource(R.string.nav_add),
                            )
                        }
                    }
                }
            },
            onGoBack = {
                when {
                    chatUIState.showHistory -> {
                        aiChatComponent.hideHistory()
                    }

                    chatUIState.chatActive -> {
                        // AI 正在回复时返回：有已生成内容则弹确认弹窗，确认停止并落库后自动退出；
                        // 尚未收到任何内容时立即取消并退出页面
                        aiChatComponent.requestCancelFetch(
                            exitAfterCancel = true,
                            onCancelledImmediately = { appComponent.onGoBack() },
                        )
                    }

                    else -> {
                        appComponent.onGoBack()
                    }
                }
            },
            // 标题栏点击回到首条内容（提示词开头或最早的聊天消息）。
            onTitleClick = {
                coroutineScope.launch {
                    lazyListState.scrollToContentStart(reverseLayout = !isPromptOnly)
                }
            },
            foreground = {
                if (!chatUIState.showHistory) {
                    AnimatedVisibility(
                        visible = showButton && (chatUIState.chatActive || hasUnseenNewMessage),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 132.dp),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        NewMessageHintChip(
                            isStreaming = chatUIState.chatActive,
                            onClick = {
                                coroutineScope.launch {
                                    lazyListState.animateScrollToItem(0)
                                    hasUnseenNewMessage = false
                                }
                            }
                        )
                    }
                    AIChatBottom(
                        showTop = showButton
                    ) {
                        coroutineScope.launch {
                            lazyListState.animateScrollToItem(0)
                            hasUnseenNewMessage = false
                        }
                    }
                }
            }
        ) {
            ChatContent(
                chatUIState = chatUIState,
                messageUiModels = messageUiModels,
                lazyListState = lazyListState,
                appComponent = appComponent,
                aiChatComponent = aiChatComponent,
                onNavigate = onNavigate,
                isPromptOnly = isPromptOnly,
            )
        }

        // 取消确认弹窗：AI 正在回复时用户点击取消或返回
        CancelFetchConfirmDialog(
            visible = showCancelConfirm,
            onStop = { aiChatComponent.confirmCancelFetch(onExitRequested = { appComponent.onGoBack() }) },
            onDismiss = { aiChatComponent.dismissCancelConfirm() }
        )
    }
}

@Composable
fun ChatContent(
    chatUIState: ChatUIState,
    messageUiModels: List<MessageUiModel>,
    lazyListState: LazyListState,
    appComponent: AppComponent,
    aiChatComponent: AIChatComponent,
    onNavigate: (Screen) -> Unit,
    isPromptOnly: Boolean = false,
) {
    val conversation = aiChatComponent.conversation.collectAsState()
    val isEditorHistory = conversation.value.entryType.isEditor
    val chatInputComponent = aiChatComponent.chatInputComponent
    val inputState by chatInputComponent.chatInputState.collectAsState()

    // 提示词选择相关状态
    val selectedPromptCategoryId = remember { mutableStateOf(0) }
    val promptCategories by chatInputComponent.promptCategories.collectAsState()
    val prompts by chatInputComponent.promptListFlow(selectedPromptCategoryId.value)
        .collectAsState(initial = emptyList())

    // 最近问题相关状态
    val recentQuestions by chatInputComponent.recentQuestions.collectAsState()

    // 模型选择相关状态
    val currentAIModel by appComponent.aiEngineManager.currentAIModel.collectAsState()
    val currentAIEngine by appComponent.aiEngineManager.currentAIEngine.collectAsState()
    val toolCenterUiState by aiChatComponent.toolCenterUiState.collectAsState()
    val chatMode by aiChatComponent.chatMode.collectAsState()
    val isChatMode = conversation.value.resolveChatMode(chatMode) == com.shifenmiao.model.ai.AIChatMode.CHAT
    var showToolCenter by remember { mutableStateOf(false) }

    LaunchedEffect(isChatMode) {
        if (isChatMode) {
            showToolCenter = false
        } else if (!isEditorHistory) {
            aiChatComponent.refreshToolCenter()
        }
    }

    LaunchedEffect(showToolCenter, isChatMode) {
        if (showToolCenter && !isChatMode) {
            aiChatComponent.refreshToolCenter()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            if (!isEditorHistory && !currentAIEngine.hasAvailableChatRoute()) {
                UnavailableEngineBanner(
                    engine = currentAIEngine,
                    modifier = Modifier.padding(
                        horizontal = AppTheme.dimens.pageHorizontal,
                        vertical = 8.dp
                    ),
                    onSwitchModel = chatInputComponent::showModelPicker,
                    onConfigure = {
                        appComponent.showAIChatSettings(
                            Screen.AISettings.Type.EngineDetail(
                                engineName = currentAIEngine.name,
                                requestProtocol = currentAIEngine.requestProtocol.name,
                            )
                        )
                    }
                )
            }
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current
            LaunchedEffect(lazyListState.isScrollInProgress) {
                if (lazyListState.isScrollInProgress) {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
            }
            ChatMessagesList(
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(focusManager, keyboardController) {
                        detectTapGestures(
                            onTap = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        )
                    },
                chatUIState = chatUIState,
                chatInputComponent = chatInputComponent,
                messageUiModels = messageUiModels,
                lazyListState = lazyListState,
                appComponent = appComponent,
                aiChatComponent = aiChatComponent,
                conversation = conversation.value,
                onNavigate = onNavigate,
                isPromptOnly = isPromptOnly,
                onSuggestionClick = { suggestion ->
                    chatInputComponent.onInputTextChange(suggestion)
                }
            )
            if (!isEditorHistory) NewChatInput(
                chatUIState = chatUIState,
                conversation = conversation,
                aiChatComponent = aiChatComponent,
                appComponent = appComponent,
                chatInputComponent = chatInputComponent,
                chatMode = chatMode,
                onChatModeSelected = aiChatComponent::setChatMode,
                enabledToolCount = toolCenterUiState.pinnedToolNames.size,
                onShowToolCenter = {
                    showToolCenter = true
                },
                onOpenFileBrowser = { uri ->
                    onNavigate(Screen.FileBrowser(initialUri = uri))
                },
                onImagePreview = { uri ->
                    onNavigate(
                        Screen.ImageViewer(
                            imageViewerInfo = ImageViewerInfo(
                                images = listOf(uri.toString()),
                                initialIndex = 0
                            )
                        )
                    )
                }
            )
        }

        // 提示词选择底部弹窗
        AIPromptsPickerBottomSheet(
            visible = inputState.showPromptPicker,
            categories = promptCategories,
            selectedCategoryId = selectedPromptCategoryId.value,
            prompts = prompts,
            onCategorySelected = { selectedPromptCategoryId.value = it },
            onPromptSelected = { prompt ->
                // 将选中的提示词设置为系统提示词（注入发送而非填入输入框）
                chatInputComponent.selectSystemPrompt(
                    title = prompt.title,
                    promptText = prompt.prompt
                )
                chatInputComponent.hidePromptPicker()
            },
            onCreatePrompt = {
                chatInputComponent.hidePromptPicker()
                onNavigate(
                    Screen.EditPromptItem(
                        onResult = { result ->
                            val prompt = result.extra?.get("promptEntity") as? PromptEntity
                            if (prompt != null) {
                                chatInputComponent.selectSystemPrompt(
                                    title = prompt.title,
                                    promptText = prompt.prompt,
                                )
                            }
                        }
                    )
                )
            },
            onDismiss = {
                chatInputComponent.hidePromptPicker()
            }
        )

        // 最近问题选择底部弹窗
        RecentQuestionsBottomSheet(
            visible = inputState.showRecentPicker,
            questions = recentQuestions,
            onQuestionSelected = { question ->
                chatInputComponent.onInputTextChange(question)
                chatInputComponent.hideRecentPicker()
            },
            onDismiss = {
                chatInputComponent.hideRecentPicker()
            }
        )

        // 模型选择底部弹窗
        AIModelsPickerBottomSheet(
            visible = inputState.showModelPicker,
            allEngines = aiChatComponent.allEngines.collectAsState().value,
            modelsByProvider = aiChatComponent.modelsByProvider.collectAsState().value,
            selectedEngineName = currentAIEngine.identityKey(),
            selectedModelName = currentAIModel.name,
            onSelected = { engine, model ->
                appComponent.aiEngineManager.switchModel(engine, model)
                chatInputComponent.hideModelPicker()
            },
            onDismiss = {
                chatInputComponent.hideModelPicker()
            }
        )

        ToolCenterBottomSheet(
            visible = showToolCenter && !isChatMode,
            uiState = toolCenterUiState,
            onDismiss = { showToolCenter = false },
            onToolModeChange = { toolName, mode ->
                aiChatComponent.setToolMode(toolName, mode)
            },
            onToolsModeChange = { toolNames, mode ->
                aiChatComponent.setToolsMode(toolNames, mode)
            },
            onToggleMemory = { enabled ->
                aiChatComponent.setMemoryEnabled(enabled)
            },
            onToggleSkill = { enabled ->
                aiChatComponent.setSkillsEnabled(enabled)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatMessagesList(
    modifier: Modifier = Modifier,
    messageUiModels: List<MessageUiModel>,
    lazyListState: LazyListState,
    appComponent: AppComponent,
    aiChatComponent: AIChatComponent,
    chatUIState: ChatUIState,
    conversation: Conversation,
    onNavigate: (Screen) -> Unit,
    onSuggestionClick: (String) -> Unit,
    chatInputComponent: ChatInputComponent,
    isPromptOnly: Boolean = false,
) {
    val selectionState = rememberSelectionState()
    LaunchedEffect(conversation.id) {
        selectionState.clear()
    }
    LaunchedEffect(chatUIState.chatActive) {
        if (chatUIState.chatActive) selectionState.clear()
    }
    val codeActions = rememberMarkdownCodeActions(appComponent = appComponent)
    val agentToolCallStatus by aiChatComponent.agentToolCallStatus.collectAsState()
    val displayMessageUiModels = remember(messageUiModels, agentToolCallStatus) {
        messageUiModels.withLiveToolCallHistory(agentToolCallStatus)
    }
    val messageLazyKeys = rememberUniqueMessageLazyKeys(displayMessageUiModels)
    val selectionItems = defaultTextSelectionMenuItems(
        appComponent = appComponent,
        onNavigate = onNavigate,
    )
    // 每条消息各是一个 Markdown 文档、各有自己的选区；用一个共享 group 让它们互斥，
    // 同时 Markdown 开始选区时收起 Foundation 选区，避免层叠多个浮动工具条。
    // Foundation 一侧由 TextSelectionMenuContainer 自己登记，这里只管 Markdown 文档。
    val markdownSelectionGroup = remember { MarkdownSelectionGroup() }

    val isEditor = conversation.entryType.isEditor
    val a2uiSubmitHandler = remember(isEditor, selectionState, aiChatComponent) {
        { formData: String ->
            if (!isEditor) {
                selectionState.clear()
                aiChatComponent.startChatWithStreaming(formData)
            }
        }
    }

    CompositionLocalProvider(
        LocalA2uiRenderProvider provides aiChatComponent.a2uiRenderProvider,
        LocalA2uiSubmitHandler provides a2uiSubmitHandler,
        LocalAiMarkdownSelectionItems provides selectionItems,
        LocalMarkdownSelectionGroup provides markdownSelectionGroup,
    ) {
        TextSelectionMenuContainer(
            items = selectionItems,
            selectionState = selectionState,
            modifier = modifier,
        ) {
            val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = lazyListState,
                cacheWindow = cacheWindow,
                // The assistant welcome page reads top-down, even in a short split pane.
                reverseLayout = !isPromptOnly && (
                    conversation.entryType != AIConversationEntryType.ASSISTANT || displayMessageUiModels.isNotEmpty()
                ),
                contentPadding = PaddingValues(
                    horizontal = AppTheme.dimens.pageHorizontal,
                    vertical = AppTheme.dimens.paddingSmall
                ),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                val fixedKeyPrefix = "fixed_${conversation.id}_"
                if (displayMessageUiModels.isNotEmpty() && chatUIState.pageState != PageState.INITIALIZING) {
                    item(key = "${fixedKeyPrefix}ai_content_notice") {
                        AIContentNotice(
                            true,
                        )
                    }
                }
                itemsIndexed(
                    items = displayMessageUiModels,
                    key = { index, _ -> messageLazyKeys[index] },
                    contentType = { _, item -> item::class }
                ) { index, item ->
                    RenderChatMessageItem(
                        item = item,
                        index = index,
                        codeActions = codeActions,
                        // 等待气泡内附一行轻量引导，点击进「服务与模型」列表
                        // (先看清已有引擎再决定要不要新增，不直接跳到新增表单)；
                        // 回答返回后 Loading item 被替换，引导随之消失，不打断等待
                        onRobotLoading = {
                            ChatLoadingIndicator(
                                hint = {
                                    ByokLoadingHint(
                                        engine = conversation.engine,
                                        onClick = { onNavigate(Screen.AISettings()) }
                                    )
                                }
                            )
                        },
                        onRobotToolCallHistory = { historyItem ->
                            if (historyItem.isLive && agentToolCallStatus !is AgentToolCallUIState.Idle) {
                                ToolCallHistoryCard(
                                    agentToolCallStatus = agentToolCallStatus,
                                    onCancelTool = aiChatComponent::cancelCurrentTool,
                                    onContinueIteration = aiChatComponent::continueAgentLoop
                                )
                            } else {
                                ToolCallHistoryCard(toolCallsJson = historyItem.toolCallsJson)
                            }
                        },
                        onRobotContainerFooter = { footerItem, _ ->
                            RobotMessageFooter(
                                robotContainerFooter = footerItem,
                                aiChatComponent = aiChatComponent,
                                appComponent = appComponent
                            )
                        },
                        onRobotError = { errorItem ->
                            ChatErrorMessage(
                                appComponent = appComponent,
                                aiChatComponent = aiChatComponent,
                                robotError = errorItem,
                            )
                        }
                    )
                }
                if (displayMessageUiModels.isNotEmpty() && chatUIState.showMessageLimitNotice) {
                    item(key = "${fixedKeyPrefix}message_limit_notice") {
                        MessageLimitNoticeCard()
                    }
                }
                // 历史消息未加载完时，「暂时没有消息」不等于空会话。
                if (!conversation.entryType.isEditor && displayMessageUiModels.isEmpty() &&
                    (!isPromptOnly || chatUIState.pageState != PageState.INITIALIZING)
                ) {
                    item(key = "${fixedKeyPrefix}placeholder_message", contentType = "placeholder_message") {
                        PlaceHolderMessageCard(
                            conversation = conversation,
                            onSuggestionClick = onSuggestionClick,
                            onPushToRemote = {
                                aiChatComponent.pushPromptToRemote(
                                    onSuccess = {
                                        AppToastHost.showToast(
                                            getString(R.string.prompt_push_success)
                                        )
                                    },
                                    onFailure = { message ->
                                        AppToastHost.showToast(message)
                                    }
                                )
                            },
                            appComponent = appComponent,
                            aiChatComponent = aiChatComponent,
                            chatInputComponent = chatInputComponent
                        )
                    }
                }
            }
        }
    } // CompositionLocalProvider
}

@Composable
private fun UnavailableEngineBanner(
    engine: AiEngine,
    modifier: Modifier = Modifier,
    onSwitchModel: () -> Unit,
    onConfigure: () -> Unit,
) {
    val isOverseas = FlavorType.fromName().isOverseas
    val modelName = engine.model.title.ifBlank { engine.model.name }
    val providerName = engine.title.ifBlank { engine.name }
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        style = GlassStyle.Regular,
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKey,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = modelName,
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            if (isOverseas) {
                                R.string.ai_chat_engine_unavailable_banner_desc_overseas
                            } else {
                                R.string.ai_chat_engine_unavailable_banner_desc
                            },
                            providerName
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    alignItems(FlexAlignItems.Center)
                    justifyContent(FlexJustifyContent.End)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                val buttonTextAutoSize = TextAutoSize.StepBased(
                    minFontSize = 11.sp,
                    maxFontSize = 14.sp,
                    stepSize = 0.5.sp,
                )
                OneSecondaryButton(
                    text = stringResource(R.string.ai_chat_engine_unavailable_switch_model),
                    onClick = onSwitchModel,
                    modifier = Modifier.heightIn(min = 40.dp),
                    textAutoSize = buttonTextAutoSize,
                )
                OnePrimaryButton(
                    text = stringResource(
                        if (isOverseas) {
                            R.string.ai_chat_engine_unavailable_configure_token
                        } else {
                            R.string.ai_chat_engine_unavailable_configure_connection
                        }
                    ),
                    onClick = onConfigure,
                    modifier = Modifier.heightIn(min = 40.dp),
                    textAutoSize = buttonTextAutoSize,
                )
            }
        }
    }
}

@Composable
private fun NewMessageHintChip(
    isStreaming: Boolean,
    onClick: () -> Unit
) {
    GlassSurface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRadioChecked,
                contentDescription = null
            )
            Text(
                text = if (isStreaming) {
                    stringResource(R.string.ai_chat_jump_to_latest_streaming)
                } else {
                    stringResource(R.string.ai_chat_jump_to_latest_message)
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

private fun List<MessageUiModel>.withLiveToolCallHistory(
    agentToolCallStatus: AgentToolCallUIState
): List<MessageUiModel> {
    if (agentToolCallStatus is AgentToolCallUIState.Idle) return this

    val activeFooter = firstOrNull { it is MessageUiModel.RobotContainerFooter }
        as? MessageUiModel.RobotContainerFooter
        ?: return this
    val messageIdPrefix = activeFooter.id.removeSuffix("_footer")
    val liveHistoryId = "${messageIdPrefix}_tool_calls"

    var hasHistoryItem = false
    val modelsWithLiveFlag = map { item ->
        if (item is MessageUiModel.RobotToolCallHistory && item.id == liveHistoryId) {
            hasHistoryItem = true
            item.copy(isLive = true)
        } else {
            item
        }
    }
    if (hasHistoryItem) return modelsWithLiveFlag

    val liveHistoryItem = MessageUiModel.RobotToolCallHistory(
        id = liveHistoryId,
        toolCallsJson = "",
        isLive = true
    )
    val insertIndex = modelsWithLiveFlag.indexOfFirst {
        it is MessageUiModel.RobotContainerHeader && it.id == "${messageIdPrefix}_header"
    }.takeIf { it >= 0 } ?: (modelsWithLiveFlag.indexOf(activeFooter) + 1).coerceAtMost(modelsWithLiveFlag.size)

    return modelsWithLiveFlag.toMutableList().apply {
        add(insertIndex, liveHistoryItem)
    }
}



@Composable
private fun MessageLimitNoticeCard() {
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInfo,
                contentDescription = null,
                modifier = Modifier
                    .width(16.dp)
                    .height(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.ai_chat_message_limit_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * 取消确认弹窗：AI 正在回复时用户点击取消或返回时弹出。
 */
@Composable
internal fun CancelFetchConfirmDialog(
    visible: Boolean,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    EnhancedAlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.ai_chat_cancel_confirm_title))
        },
        text = {
            Text(
                text = stringResource(R.string.ai_chat_cancel_confirm_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            GlassTonalButton(
                onClick = onStop,
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) {
                Text(
                    text = stringResource(R.string.ai_chat_cancel_confirm_stop),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(R.string.ai_chat_cancel_confirm_cancel),
                onClick = onDismiss,
            )
        }
    )
}
