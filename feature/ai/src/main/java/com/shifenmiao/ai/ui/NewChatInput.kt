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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.shifenmiao.core.R
import com.shifenmiao.ai.R as AiR
import com.shifenmiao.model.ai.AIChatMode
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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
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
import com.t8rin.imagetoolbox.core.resources.icons.Fullscreen
import com.t8rin.imagetoolbox.core.resources.icons.DeleteSweep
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
    onSendMessage: () -> Unit = {},
    onImagePreview: (Uri) -> Unit = {}
) {

    val inputState = chatInputComponent.chatInputState.collectAsState()
    val isEnableReasoning = AIChatStorage.isEnableReasoning.collectAsState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()
    var showUnavailableEngineDialog by remember { mutableStateOf(false) }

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

    val isMorePanelOpen = inputState.value.inputMore
    val containerShape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    val containerColor = MaterialTheme.colorScheme.surfaceContainer
    val motionScheme = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = chatUIState.pageState != PageState.INITIALIZING,
        enter = fadeIn(motionScheme.defaultEffectsSpec()),
        exit = fadeOut(motionScheme.defaultEffectsSpec())
    ) {
        Column(
            modifier = modifier
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 8.dp)
                .fillMaxWidth(),
        ) {
            // 附件预览条
            AttachmentPreviewRow(
                chatInputComponent = chatInputComponent,
                onImagePreview = onImagePreview,
                modifier = Modifier.padding(horizontal = 0.dp, vertical = 0.dp)
            )
            // 已选系统提示词 chip
            SelectedSystemPromptChip(
                chatInputComponent = chatInputComponent,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            // 整体容器：输入框 + 展开面板一体化背景
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .then(
                        if (isMorePanelOpen) Modifier
                            .glassBackground(
                                color = containerColor,
                                shape = containerShape
                            )
                        else Modifier
                    )
            ) {
                StandardInputSection(
                    conversation = conversation.value,
                    chatUIState = chatUIState,
                    eventHandler = eventHandler,
                    chatInputComponent = chatInputComponent,
                )

                AnimatedVisibility(
                    visible = isMorePanelOpen,
                    enter = fadeIn(motionScheme.defaultEffectsSpec()) +
                        expandVertically(motionScheme.defaultSpatialSpec()),
                    exit = fadeOut(motionScheme.defaultEffectsSpec()) +
                        shrinkVertically(motionScheme.defaultSpatialSpec()),
                ) {
                    MoreInputSection(
                        appComponent = appComponent,
                        chatInputComponent = chatInputComponent,
                        chatMode = chatMode,
                        onChatModeSelected = onChatModeSelected,
                        showChatModeSelector = conversation.value.supportsChatModeSelection(),
                        modeSelectionEnabled = !chatUIState.chatActive,
                        isChatMode = conversation.value.resolveChatMode(chatMode) == com.shifenmiao.model.ai.AIChatMode.CHAT,
                        enabledToolCount = enabledToolCount,
                        onShowToolCenter = onShowToolCenter
                    )
                }
            }
        }
    }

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
    chatUIState: ChatUIState,
    eventHandler: ChatInputEventHandler,
    chatInputComponent: ChatInputComponent,
) {
    val inputState = chatInputComponent.chatInputState.collectAsState()
    val hasAttachments by remember(inputState.value.attachedMedia) {
        derivedStateOf { inputState.value.attachedMedia.isNotEmpty() }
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
    val showVoice = textEmpty && !hasAttachments && voiceInputEnabled
    // 文本为空且无附件时,发送按钮切换为语音输入;识别结果回填输入框并补换行,
    // 首段也带结尾换行(短文本不折行时靠它顶出第二行进入多行态),
    // 多行态底部栏另有语音按钮可继续续说,每段识别结果独立成行(发送时整体 trim)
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
    // 语音按钮仅在 voiceInputEnabled 时可见;海外走系统语音识别,国内 provider=iflytek 走讯飞大模型识别面板
    var showVoiceSheet by remember { mutableStateOf(false) }
    val startVoiceInput = rememberVoiceInputLauncher(
        onResult = backfillRecognizedText,
        onShowIflytekSheet = { showVoiceSheet = true }
    )
    val voiceRecognizer = remember {
        EntryPointAccessors.fromApplication(
            context,
            VoiceRecognizerEntryPoint::class.java
        ).voiceRecognizer()
    }
    NewTextInputField(
        inputState = inputState,
        conversation = conversation,
        onValueChange = { text, start, end ->
            chatInputComponent.onInputValueChange(text, start, end)
        },
        leadingIcon = {
            // 左侧 + / X：展开更多面板时才带底，形状跟着组件圆角。
            val inputMore = inputState.value.inputMore
            GlassIconButton(
                onClick = { chatInputComponent.toggleInputMore() },
                showBackground = inputMore,
                style = GlassStyle.Medium,
                glassBorderWidth = 0.dp,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Icon(
                    imageVector = if (inputMore) {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose
                    } else {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add
                    },
                    contentDescription = if (inputMore) {
                        stringResource(R.string.close)
                    } else {
                        stringResource(R.string.nav_add)
                    },
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        // 单行：仅显示发送/语音按钮
        singleLineTrailing = {
            ActionButton(
                isLoading = isLoading,
                showVoice = showVoice,
                sendDisabled = sendDisabled,
                onSend = eventHandler.sendMessage,
                onCancel = eventHandler.cancelFetch,
                onVoiceInput = startVoiceInput,
            )
        },
        // 多行：底部 action bar — (清空) | 全屏 | (语音) | 发送
        multilineBottomActions = {
            Row(
                modifier = Modifier
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showClear && !isLoading) {
                    SmallIconBtn(
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.DeleteSweep,
                        contentDescription = stringResource(R.string.clear),
                        onClick = { chatInputComponent.clearInputText() }
                    )
                }
                SmallIconBtn(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Fullscreen,
                    contentDescription = stringResource(R.string.create_ai_agent_expand),
                    onClick = eventHandler.toggleExpand
                )
                // 已有文本时单行态的语音入口会被发送按钮顶替,多行态保留语音按钮,
                // 用户可分段续说,识别结果换行追加到输入框末尾
                if (voiceInputEnabled && !showVoice && !isLoading) {
                    SmallIconBtn(
                        icon = LineEditorIcons.Voice,
                        contentDescription = stringResource(R.string.ai_input_voice),
                        onClick = startVoiceInput
                    )
                }
                ActionButton(
                    isLoading = isLoading,
                    showVoice = showVoice,
                    sendDisabled = sendDisabled,
                    onSend = eventHandler.sendMessage,
                    onCancel = eventHandler.cancelFetch,
                    onVoiceInput = startVoiceInput,
                )
            }
        }
    )

    // 讯飞大模型识别录音面板(provider=iflytek 时由语音按钮触发)
    VoiceInputSheet(
        visible = showVoiceSheet,
        recognizer = voiceRecognizer,
        onResult = backfillRecognizedText,
        onDismiss = { showVoiceSheet = false }
    )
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
        is AttachmentProcessingState.PROCESSING -> MaterialTheme.colorScheme.primary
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
    showVoice: Boolean,
    sendDisabled: Boolean,
    onSend: () -> Unit,
    onCancel: () -> Unit,
    onVoiceInput: () -> Unit,
) {
    val iconSize = 24.dp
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
        // 没有文字时改成语音，点一下唤起识别。
        showVoice -> ActionButtonSpec(
            icon = LineEditorIcons.Voice,
            description = stringResource(R.string.ai_input_voice),
            onClick = onVoiceInput,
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
