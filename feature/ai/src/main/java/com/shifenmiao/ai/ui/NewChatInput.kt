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

package com.shifenmiao.ai.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.shifenmiao.ai.chat.NewTextInputField
import com.shifenmiao.ai.component.AIChatComponent
import com.shifenmiao.ai.logic.ChatInputComponent
import com.shifenmiao.common.di.VoiceRecognizerEntryPoint
import com.shifenmiao.common.voice.ui.VoiceInputSheet
import com.shifenmiao.common.voice.ui.rememberVoiceInputEnabled
import com.shifenmiao.common.voice.ui.rememberVoiceInputLauncher
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.ai.providerAccentColor
import com.shifenmiao.common.ui.ai.providerBrandIcon
import com.shifenmiao.core.R
import com.shifenmiao.ai.R as AiR
import com.shifenmiao.model.ai.AIChatMode
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiModel
import com.shifenmiao.model.ai.AttachmentProcessingState
import com.shifenmiao.model.ai.ChatInputEventHandler
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.ProcessingStep
import com.shifenmiao.model.ai.resolveChatMode
import com.shifenmiao.model.ai.supportsChatModeSelection
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.state.ChatUIState
import com.shifenmiao.model.state.PageState
import com.shifenmiao.storage.AIChatStorage
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.domain.content.safeGetType
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.t8rin.imagetoolbox.core.settings.presentation.model.PicturePickerMode
import com.wanbaohe.base.ui.icon.IconRegistry
import com.wanbaohe.core.ui.utils.content_pickers.FileType
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.content_pickers.rememberFolderPicker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassInputChip
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.icons.LineEditorIcons
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.ArrowUpward
import com.t8rin.imagetoolbox.core.data.workspace.ActiveWorkspaceInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose



@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NewChatInput(
    modifier: Modifier = Modifier,
    chatUIState: ChatUIState,
    conversation: State<Conversation>,
    aiChatComponent: AIChatComponent,
    appComponent: AppComponent,
    chatInputComponent: ChatInputComponent,
    chatMode: AIChatMode,
    onChatModeSelected: (AIChatMode) -> Unit,
    enabledToolCount: Int = 0,
    onShowToolCenter: () -> Unit = {},
    onOpenFileBrowser: (Uri?) -> Unit = {},
    onSendMessage: () -> Unit = {},
    onImagePreview: (Uri) -> Unit = {}
) {

    val inputState = chatInputComponent.chatInputState.collectAsState()
    val isEnableReasoning = AIChatStorage.isEnableReasoning.collectAsState()
    val currentAIModel by appComponent.aiEngineManager.currentAIModel.collectAsState()
    val currentAIEngine by appComponent.aiEngineManager.currentAIEngine.collectAsState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()
    var showUnavailableEngineDialog by remember { mutableStateOf(false) }
    var showWorkspaceSheet by remember { mutableStateOf(false) }
    val activeWorkspace by chatInputComponent.activeWorkspace.collectAsState()
    val recentWorkspaceFolders by chatInputComponent.recentWorkspaceFolders.collectAsState(initial = emptyList())
    val defaultWorkspace = remember(activeWorkspace) { chatInputComponent.defaultWorkspaceInfo() }
    val isAgentMode = conversation.value.resolveChatMode(chatMode) != AIChatMode.CHAT
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                chatInputComponent.refreshWorkspaceStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 将文件/相册/拍照 launcher 提升到常驻作用域，避免关闭「+」BottomSheet 时反注册导致丢回调
    val imagePicker = rememberFilePicker(
        type = FileType.Multiple,
        mimeType = MimeType.UploadImage
    ) { uris ->
        uris.forEach { uri ->
            val mimeType = context.contentResolver.safeGetType(uri) ?: "image/*"
            chatInputComponent.addAttachment(uri, mimeType)
        }
    }
    val filePicker = rememberFilePicker(
        type = FileType.Single,
        mimeType = MimeType.All
    ) { uris ->
        uris.forEach { uri ->
            val mimeType = context.contentResolver.safeGetType(uri) ?: "application/octet-stream"
            chatInputComponent.addAttachment(uri, mimeType)
        }
    }
    val cameraImagePicker = rememberImagePicker(picker = Picker.Single) { uris ->
        uris.forEach { uri ->
            val mimeType = context.contentResolver.safeGetType(uri) ?: "image/*"
            chatInputComponent.addAttachment(uri, mimeType)
        }
    }
    val workspaceFolderPicker = rememberFolderPicker(
        onFailure = {},
        onSuccess = { uri ->
            chatInputComponent.selectWorkspaceFolder(uri)
        }
    )

    val eventHandler = remember(
        chatUIState,
        conversation.value,
        inputState,
        aiChatComponent,
        chatInputComponent
    ) {
        ChatInputEventHandler(
            sendMessage = {
                if (!conversation.value.engine.hasAvailableChatRoute()) {
                    showUnavailableEngineDialog = true
                } else {
                    ActionUtils.userAIChatInputCheck(conversation.value) {
                        onSendMessage()
                        aiChatComponent.startChatWithStreaming(
                            messageContent = inputState.value.inputText,
                            attachments = inputState.value.attachedMedia,
                            enableReasoning = conversation.value.engine.model.canReasoning && isEnableReasoning.value,
                            systemPromptOverride = inputState.value.selectedSystemPromptText
                                ?.takeIf { it.isNotBlank() },
                            onNext = {
                                chatInputComponent.clearInputText()
                                // 不在这里清空附件，等处理完成后再清空
                            }
                        )
                        coroutineScope.launch {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                        }
                    }
                }
            },
            cancelFetch = {
                aiChatComponent.requestCancelFetch()
            },
            toggleExpand = {
                chatInputComponent.toggleExpand(!inputState.value.isExpanded)
            }
        )
    }

    val isMoreSheetOpen = inputState.value.inputMore
    val openMoreSheet: () -> Unit = remember(chatInputComponent, keyboardController, focusManager) {
        {
            focusManager.clearFocus()
            keyboardController?.hide()
            chatInputComponent.toggleInputMore()
        }
    }
    val motionScheme = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = chatUIState.pageState != PageState.INITIALIZING,
        enter = fadeIn(motionScheme.defaultEffectsSpec()),
        exit = fadeOut(motionScheme.defaultEffectsSpec())
    ) {
        Box(
            modifier = modifier
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 8.dp)
                .fillMaxWidth()
                .imePadding(),
        ) {
            StandardInputSection(
                conversation = conversation.value,
                currentEngine = currentAIEngine,
                currentModel = currentAIModel,
                chatUIState = chatUIState,
                eventHandler = eventHandler,
                chatInputComponent = chatInputComponent,
                isAgentMode = isAgentMode,
                activeWorkspace = activeWorkspace,
                onWorkspaceClick = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    chatInputComponent.refreshWorkspaceStatus()
                    showWorkspaceSheet = true
                },
                onOpenMoreSheet = openMoreSheet,
                onImagePreview = onImagePreview,
            )
        }
    }

    // 「+」更多能力面板使用公用带标题与右上角关闭按钮的 EnhancedModalBottomSheet
    EnhancedModalBottomSheet(
        visible = isMoreSheetOpen,
        onDismiss = { visible ->
            if (!visible) chatInputComponent.hideInputMore()
        },
        title = stringResource(R.string.draw_more_options),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            MoreInputSection(
                appComponent = appComponent,
                chatInputComponent = chatInputComponent,
                chatMode = chatMode,
                onChatModeSelected = onChatModeSelected,
                showChatModeSelector = conversation.value.supportsChatModeSelection(),
                modeSelectionEnabled = !chatUIState.chatActive,
                isChatMode = conversation.value.resolveChatMode(chatMode) == AIChatMode.CHAT,
                enabledToolCount = enabledToolCount,
                onShowToolCenter = {
                    chatInputComponent.hideInputMore()
                    onShowToolCenter()
                },
                onShowWorkspaceSelector = {
                    chatInputComponent.hideInputMore()
                    chatInputComponent.refreshWorkspaceStatus()
                    showWorkspaceSheet = true
                },
                onPickImage = {
                    chatInputComponent.hideInputMore()
                    imagePicker.pickFile()
                },
                onTakePhoto = {
                    chatInputComponent.hideInputMore()
                    cameraImagePicker.pickImageWithMode(
                        picker = Picker.Single,
                        picturePickerMode = PicturePickerMode.CameraCapture
                    )
                },
                onPickFile = {
                    chatInputComponent.hideInputMore()
                    filePicker.pickFile()
                },
                onDismissSheet = { chatInputComponent.hideInputMore() },
            )
        }
    }

    WorkspaceSelectorSheet(
        visible = showWorkspaceSheet,
        activeWorkspace = activeWorkspace,
        defaultWorkspace = defaultWorkspace,
        recentFolders = recentWorkspaceFolders,
        inspectUri = chatInputComponent::inspectWorkspaceUri,
        onSelectDefault = {
            chatInputComponent.resetWorkspaceToDefault()
            showWorkspaceSheet = false
        },
        onSelectRecent = { entity, info ->
            showWorkspaceSheet = false
            if (info.hasWriteAccess) {
                chatInputComponent.selectWorkspaceFolder(entity.uri.toUri())
            } else {
                workspaceFolderPicker.pickFolder()
            }
        },
        onPickNewFolder = {
            showWorkspaceSheet = false
            workspaceFolderPicker.pickFolder()
        },
        onOpenFileBrowser = {
            showWorkspaceSheet = false
            onOpenFileBrowser(activeWorkspace.uri.toUri())
        },
        onDismiss = { showWorkspaceSheet = false },
    )

    // 全屏写作态：用 ModalBottomSheet 占满屏幕
    if (inputState.value.isExpanded) {
        FullScreenChatInputSheet(
            chatInputComponent = chatInputComponent,
            chatUIState = chatUIState,
            eventHandler = eventHandler,
        )
    }

    if (showUnavailableEngineDialog) {
        val engine = conversation.value.engine
        val isOverseas = FlavorType.fromName().isOverseas
        val modelName = engine.model.title.ifBlank { engine.model.name }
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showUnavailableEngineDialog = false },
            title = {
                Text(text = stringResource(R.string.ai_chat_engine_unavailable_dialog_title))
            },
            text = {
                Text(
                    text = stringResource(
                        if (isOverseas) {
                            R.string.ai_chat_engine_unavailable_dialog_message_overseas
                        } else {
                            R.string.ai_chat_engine_unavailable_dialog_message
                        },
                        modelName
                    )
                )
            },
            confirmButton = {
                OnePrimaryButton(
                    text = stringResource(
                        if (isOverseas) {
                            R.string.ai_chat_engine_unavailable_configure_token
                        } else {
                            R.string.ai_chat_engine_unavailable_configure_connection
                        }
                    ),
                    onClick = {
                        showUnavailableEngineDialog = false
                        appComponent.showAIChatSettings(
                            Screen.AISettings.Type.EngineDetail(
                                engineName = engine.name,
                                requestProtocol = engine.requestProtocol.name,
                            )
                        )
                    }
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(R.string.ai_chat_engine_unavailable_switch_model),
                    onClick = {
                        showUnavailableEngineDialog = false
                        chatInputComponent.showModelPicker()
                    }
                )
            }
        )
    }
}

@Composable
private fun StandardInputSection(
    conversation: Conversation,
    currentEngine: AiEngine,
    currentModel: AiModel,
    chatUIState: ChatUIState,
    eventHandler: ChatInputEventHandler,
    chatInputComponent: ChatInputComponent,
    isAgentMode: Boolean,
    activeWorkspace: ActiveWorkspaceInfo,
    onWorkspaceClick: () -> Unit,
    onOpenMoreSheet: () -> Unit,
    onImagePreview: (Uri) -> Unit,
) {
    val inputState = chatInputComponent.chatInputState.collectAsState()
    val hasAttachments by remember(inputState.value.attachedMedia) {
        derivedStateOf { inputState.value.attachedMedia.isNotEmpty() }
    }
    val hasSelectedPrompt by remember(inputState.value.selectedSystemPromptTitle) {
        derivedStateOf { !inputState.value.selectedSystemPromptTitle.isNullOrBlank() }
    }
    val textEmpty by remember(inputState.value.inputText) {
        derivedStateOf { inputState.value.inputText.isEmpty() }
    }
    val showClear by remember(inputState.value.inputText) {
        derivedStateOf { inputState.value.inputText.length >= MIN_CHARS_FOR_CLEAR }
    }
    val isLoading = chatUIState.chatActive
    val attachmentsReady by remember(inputState.value.attachedMedia) {
        derivedStateOf { chatInputComponent.areAttachmentsReady() }
    }
    val sendDisabled = (textEmpty && !hasAttachments) || (hasAttachments && !attachmentsReady)
    val voiceInputEnabled = rememberVoiceInputEnabled()
    val context = LocalContext.current
    val backfillRecognizedText: (String) -> Unit = remember(chatInputComponent) {
        { recognized ->
            val current = chatInputComponent.chatInputState.value.inputText
            val base = when {
                current.isBlank() -> ""
                current.endsWith("\n") -> current
                else -> "$current\n"
            }
            chatInputComponent.onInputTextChange("$base$recognized\n")
        }
    }
    var showVoiceSheet by remember { mutableStateOf(false) }
    val startVoiceInput = rememberVoiceInputLauncher(
        onResult = backfillRecognizedText,
        onShowVoiceSheet = { showVoiceSheet = true }
    )
    val voiceRecognizer = remember {
        EntryPointAccessors.fromApplication(
            context,
            VoiceRecognizerEntryPoint::class.java
        ).voiceRecognizer()
    }
    val modelTitle = currentModel.title.ifBlank { currentModel.name }

    NewTextInputField(
        inputState = inputState,
        conversation = conversation,
        forceExpanded = hasAttachments || hasSelectedPrompt,
        onValueChange = { text, start, end ->
            chatInputComponent.onInputValueChange(text, start, end)
        },
        // 未聚焦紧凑单行：左语音（如有） + 中占位输入 + 右 `+`（生成中显示停止）
        singleLineLeading = if (voiceInputEnabled && !isLoading) {
            {
                GlassIconButton(
                    onClick = startVoiceInput,
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = LineEditorIcons.Voice,
                        contentDescription = stringResource(R.string.ai_input_voice),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        } else {
            null
        },
        singleLineTrailing = {
            if (isLoading) {
                ActionButton(
                    isLoading = true,
                    sendDisabled = false,
                    onSend = eventHandler.sendMessage,
                    onCancel = eventHandler.cancelFetch,
                )
            } else {
                GlassIconButton(
                    onClick = onOpenMoreSheet,
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.nav_add),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
        // 两行展开态顶部：Agent 模式下左侧展示工作目录胶囊，右侧为「清空图标 + 放大图标」；有附件或提示词时内嵌其下
        expandedTopContent = { lineCount ->
            val showTopActionRow = isAgentMode || lineCount >= 2 || showClear
            if (showTopActionRow || hasAttachments || hasSelectedPrompt) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showTopActionRow) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (isAgentMode) {
                                WorkspaceIndicatorPill(
                                    workspace = activeWorkspace,
                                    onClick = onWorkspaceClick,
                                )
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (!textEmpty && !isLoading) {
                                    Box(
                                        modifier = Modifier
                                            .clip(ThemeCorners(999.dp))
                                            .clickable { chatInputComponent.clearInputText() }
                                            .padding(6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeleteOutline,
                                            contentDescription = stringResource(R.string.clear),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                if (lineCount >= 2 || showClear || isAgentMode) {
                                    Box(
                                        modifier = Modifier
                                            .clip(ThemeCorners(999.dp))
                                            .clickable(onClick = eventHandler.toggleExpand)
                                            .padding(6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFullscreen,
                                            contentDescription = stringResource(R.string.create_ai_agent_expand),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (hasAttachments) {
                        AttachmentPreviewRow(
                            chatInputComponent = chatInputComponent,
                            onImagePreview = onImagePreview,
                        )
                    }
                    if (hasSelectedPrompt) {
                        SelectedSystemPromptChip(
                            chatInputComponent = chatInputComponent,
                        )
                    }
                }
            }
        },
        // 两行展开态底部左侧：语音 + 当前模型切换胶囊
        expandedBottomLeading = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (voiceInputEnabled && !isLoading) {
                    SmallIconBtn(
                        icon = LineEditorIcons.Voice,
                        contentDescription = stringResource(R.string.ai_input_voice),
                        onClick = startVoiceInput,
                    )
                }
                CompactModelSelectorPill(
                    modelTitle = modelTitle,
                    providerValue = currentModel.provider.value,
                    fallbackIconName = currentEngine.iconName,
                    onClick = {
                        chatInputComponent.showModelPicker()
                    },
                )
            }
        },
        // 两行展开态底部右侧：仅保留 `+` 与 发送/停止，保证底部宽松不挤压模型名
        expandedBottomTrailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                GlassIconButton(
                    onClick = onOpenMoreSheet,
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.nav_add),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
                ActionButton(
                    isLoading = isLoading,
                    sendDisabled = sendDisabled,
                    onSend = eventHandler.sendMessage,
                    onCancel = eventHandler.cancelFetch,
                )
            }
        },
    )

    // 云端语音识别录音面板(由语音按钮触发)
    VoiceInputSheet(
        visible = showVoiceSheet,
        recognizer = voiceRecognizer,
        onResult = backfillRecognizedText,
        onDismiss = { showVoiceSheet = false }
    )
}

@Composable
private fun CompactModelSelectorPill(
    modelTitle: String,
    providerValue: String,
    fallbackIconName: String,
    onClick: () -> Unit,
) {
    val brandIcon = providerBrandIcon(providerValue)
    val accent = providerAccentColor(providerValue) ?: MaterialTheme.colorScheme.primary
    val shape = ThemeCorners(999.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (brandIcon != null) {
            Icon(
                imageVector = brandIcon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
        } else {
            val fallback = IconRegistry.resolve(fallbackIconName)
            if (fallback != null) {
                Icon(
                    imageVector = fallback,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Text(
            text = modelTitle,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 200.dp),
        )
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
            contentDescription = stringResource(R.string.ai_chat_model_select),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
        )
    }
}

@Composable
private fun SmallIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    GlassIconButton(
        onClick = onClick,
        showBackground = false,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SelectedSystemPromptChip(
    chatInputComponent: ChatInputComponent,
    modifier: Modifier = Modifier
) {
    val inputState = chatInputComponent.chatInputState.collectAsState()
    val title = inputState.value.selectedSystemPromptTitle
    val hasPrompt = !title.isNullOrBlank()
    val motionScheme = MaterialTheme.motionScheme

    AnimatedVisibility(
        visible = hasPrompt,
        enter = fadeIn(motionScheme.defaultEffectsSpec()) +
            expandVertically(motionScheme.defaultSpatialSpec()),
        exit = fadeOut(motionScheme.defaultEffectsSpec()) +
            shrinkVertically(motionScheme.defaultSpatialSpec()),
        modifier = modifier
    ) {
        GlassInputChip(
            selected = true,
            onClick = { chatInputComponent.clearSystemPrompt() },
            label = {
                Text(
                    text = stringResource(R.string.ai_system_prompt_selected_label) + (title ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingIcon = {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                    contentDescription = stringResource(R.string.clear),
                    modifier = Modifier.size(16.dp),
                )
            },
            glassSelectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        )
    }
}

@Composable
private fun AttachmentPreviewRow(
    chatInputComponent: ChatInputComponent,
    onImagePreview: (Uri) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val inputState = chatInputComponent.chatInputState.collectAsState()
    val media = inputState.value.attachedMedia
    if (media.isEmpty()) return

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(media, key = { it.uri.toString() }) { item ->
            AttachmentItem(
                item = item,
                onRemove = { chatInputComponent.removeAttachment(item.uri) },
                onPreview = { onImagePreview(chatInputComponent.getPreviewUri(item)) }
            )
        }
    }
}

@Composable
private fun AttachmentItem(
    item: com.shifenmiao.model.ai.AttachedMedia,
    onRemove: () -> Unit,
    onPreview: () -> Unit = {}
) {
    val backgroundColor = when (item.processingState) {
        is AttachmentProcessingState.ERROR -> MaterialTheme.colorScheme.errorContainer
        is AttachmentProcessingState.COMPLETED -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val itemTitleColor = when (item.processingState) {
        is AttachmentProcessingState.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        is AttachmentProcessingState.COMPLETED -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val itemSubColor = when (item.processingState) {
        is AttachmentProcessingState.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        is AttachmentProcessingState.COMPLETED -> MaterialTheme.colorScheme.onPrimaryContainer
        is AttachmentProcessingState.PROCESSING -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val stateText = getStateText(item)
    val isImage = item.mimeType.startsWith("image/") || item.isImage

    // 统一左右布局：左侧缩略图/图标 + 右侧文字 + 删除按钮
    GlassCard(
        onClick = onPreview,
        modifier = Modifier.widthIn(max = 260.dp),
        style = if (item.processingState is AttachmentProcessingState.ERROR) {
            GlassStyle.Medium
        } else {
            GlassStyle.Regular
        },
        shape = ThemeCorners(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = backgroundColor,
            contentColor = itemTitleColor,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isImage) {
                // 图片缩略图 48dp
                val imageModel = remember(item) {
                    item.localPath?.let { path ->
                        val file = java.io.File(path)
                        if (file.exists()) file else null
                    } ?: item.thumbnailBase64?.takeIf { it.isNotBlank() }
                    ?: item.localContent?.takeIf { it.isNotBlank() }
                    ?: item.uri
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                ) {
                    AsyncImage(
                        model = imageModel,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // 处理中/错误覆盖层
                    when (item.processingState) {
                        is AttachmentProcessingState.PROCESSING -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                GlassCircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.inverseOnSurface,
                                )
                            }
                        }

                        is AttachmentProcessingState.ERROR -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.inverseOnSurface,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        else -> {}
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            // 文件名 + 状态
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        spacing = MarqueeSpacing(32.dp),
                        velocity = 30.dp,
                        repeatDelayMillis = 1000
                    ),
                    text = item.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = itemTitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
                Text(
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        spacing = MarqueeSpacing(32.dp),
                        velocity = 30.dp,
                        repeatDelayMillis = 1000
                    ),
                    text = stateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = itemSubColor,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
            GlassIconButton(
                onClick = onRemove,
                showBackground = false,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                    contentDescription = stringResource(R.string.delete),
                    tint = itemTitleColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun getStateText(media: com.shifenmiao.model.ai.AttachedMedia): String {
    val state = media.processingState
    return when (state) {
        is AttachmentProcessingState.IDLE -> {
            val isImage = media.mimeType.startsWith("image/") || media.isImage
            if (isImage) {
                // 图片：提示将压缩优化，显示原图大小作为参考
                val sizeKB = media.size / 1024
                val sizeText = if (sizeKB > 1024) {
                    "${"%.1f".format(sizeKB / 1024.0)}MB"
                } else {
                    "${sizeKB}KB"
                }
                // 估算压缩后大小（原图 * 0.3 系数）和 tokens
                val estimatedCompressedKB = (media.size * 3 / 10) / 1024
                val estimatedTokens = ((estimatedCompressedKB * 1024 * 4 / 3) / 4).toInt()
                stringResource(
                    AiR.string.ai_chat_attachment_idle_image,
                    sizeText,
                    estimatedCompressedKB,
                    estimatedTokens
                )
            } else {
                val sizeKB = media.size / 1024
                val sizeText = if (sizeKB > 1024) {
                    "${"%.1f".format(sizeKB / 1024.0)}MB"
                } else {
                    "${sizeKB}KB"
                }
                val estimatedTokens = ((media.size * 4 / 3) / 4).toInt()
                stringResource(AiR.string.ai_chat_attachment_idle_file, sizeText, estimatedTokens)
            }
        }

        is AttachmentProcessingState.PROCESSING -> {
            when (state.step) {
                ProcessingStep.CHECKING -> stringResource(AiR.string.ai_chat_attachment_checking)
                ProcessingStep.RESIZING -> stringResource(AiR.string.ai_chat_attachment_resizing)
                ProcessingStep.CONVERTING -> stringResource(AiR.string.ai_chat_attachment_converting)
                ProcessingStep.COMPRESSING -> stringResource(AiR.string.ai_chat_attachment_compressing)
                ProcessingStep.ENCODING -> stringResource(AiR.string.ai_chat_attachment_encoding)
                ProcessingStep.UPLOADING -> stringResource(AiR.string.ai_chat_attachment_uploading)
            }
        }

        is AttachmentProcessingState.COMPLETED -> {
            val sizeKB = state.processedSize / 1024
            val processedSizeText = if (sizeKB > 1024) {
                "${"%.1f".format(sizeKB / 1024.0)}MB"
            } else {
                "${sizeKB}KB"
            }
            // 估算 tokens
            val estimatedTokens = ((state.processedSize * 4 / 3) / 4).toInt()
            "✓ ${processedSizeText} · ~${estimatedTokens}tokens"
        }

        is AttachmentProcessingState.ERROR ->
            stringResource(AiR.string.ai_chat_attachment_error, state.message)
    }
}

@Composable
private fun ActionButton(
    modifier: Modifier = Modifier,
    isLoading: Boolean,
    sendDisabled: Boolean,
    onSend: () -> Unit,
    onCancel: () -> Unit,
) {
    val iconSize = 22.dp
    val neutralContainer = MaterialTheme.colorScheme.surfaceContainer
    val neutralContent = MaterialTheme.colorScheme.onSurfaceVariant
    val (icon, description, onClick, enabled, containerColor, contentColor) = when {
        isLoading -> ActionButtonSpec(
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStop,
            description = stringResource(R.string.ai_duel_stop),
            onClick = onCancel,
            enabled = true,
            containerColor = neutralContainer,
            contentColor = neutralContent,
        )
        else -> ActionButtonSpec(
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ArrowUpward,
            description = stringResource(R.string.ai_chat_send),
            onClick = onSend,
            enabled = !sendDisabled,
            containerColor = if (sendDisabled) {
                neutralContainer
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            contentColor = if (sendDisabled) {
                neutralContent.copy(alpha = 0.38f)
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            },
        )
    }
    GlassIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = GlassStyle.Dense,
        glassBorderWidth = 0.dp,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = neutralContainer,
            disabledContentColor = neutralContent.copy(alpha = 0.38f),
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(iconSize),
        )
    }
}

private data class ActionButtonSpec(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val description: String,
    val onClick: () -> Unit,
    val enabled: Boolean,
    val containerColor: Color,
    val contentColor: Color,
)
