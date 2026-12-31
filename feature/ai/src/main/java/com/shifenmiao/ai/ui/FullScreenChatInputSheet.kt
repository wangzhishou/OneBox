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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.shifenmiao.ai.logic.ChatInputComponent
import com.shifenmiao.core.R
import com.shifenmiao.model.ai.ChatInputEventHandler
import com.shifenmiao.model.ai.ChatInputState
import com.shifenmiao.model.state.ChatUIState
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import kotlinx.coroutines.flow.combine
import com.t8rin.imagetoolbox.core.resources.icons.ArrowUpward
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreenExit
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

/**
 * 全屏写作态：用 ModalBottomSheet 占满屏幕，提供更舒适的长文撰写体验。
 * 内容直接绑定到 ChatInputComponent 的输入文本，与主输入框双向同步；
 * 关闭后保留输入内容，由 [ChatInputComponent.toggleExpand] 控制可见性。
 */
@Composable
fun FullScreenChatInputSheet(
    chatInputComponent: ChatInputComponent,
    chatUIState: ChatUIState,
    eventHandler: ChatInputEventHandler,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val draft = remember(chatInputComponent) { ExpandedChatDraft(chatInputComponent) }

    LaunchedEffect(draft) {
        combine(
            snapshotFlow { draft.editorDraft() },
            chatInputComponent.chatInputState,
        ) { _, _ -> Unit }.collect { draft.sync() }
    }

    val dismiss: () -> Unit = {
        draft.sync()
        chatInputComponent.toggleExpand(false)
    }

    EnhancedModalBottomSheet(
        visible = true,
        onDismiss = { visible ->
            if (!visible) dismiss()
        },
        dragHandle = {},
    ) {
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
        FullScreenContent(
            chatInputComponent = chatInputComponent,
            fieldState = draft.fieldState,
            chatUIState = chatUIState,
            eventHandler = eventHandler,
            focusRequester = focusRequester,
            // 不主动 hide 键盘——让 IME 自然跟随下一个获取焦点的输入框，
            // 保证关闭时键盘不会先闪一下。
            onClose = dismiss,
            onSendAndClose = {
                draft.sync()
                eventHandler.sendMessage()
                dismiss()
            }
        )
    }
}

private data class DraftSelection(val text: String, val selection: TextRange)

private fun ChatInputState.draftSelection() = DraftSelection(
    inputText,
    TextRange(cursorStart.coerceIn(0, inputText.length), cursorEnd.coerceIn(0, inputText.length)),
)

private class ExpandedChatDraft(private val component: ChatInputComponent) {
    private var synced = component.chatInputState.value.draftSelection()
    val fieldState = TextFieldState(synced.text, synced.selection)

    fun editorDraft() = DraftSelection(fieldState.text.toString(), fieldState.selection)

    fun sync() {
        val componentDraft = component.chatInputState.value.draftSelection()
        val current = editorDraft()
        // 只把真正来自组件的变化写回编辑器，不回放自己的更新，以免打断输入法组词。
        if (componentDraft != synced) {
            synced = componentDraft
            if (current != componentDraft) {
                fieldState.edit {
                    if (current.text != componentDraft.text) replace(0, length, componentDraft.text)
                    selection = componentDraft.selection
                }
            }
        } else if (current != synced) {
            synced = current
            component.onInputValueChange(current.text, current.selection.start, current.selection.end)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FullScreenContent(
    chatInputComponent: ChatInputComponent,
    fieldState: TextFieldState,
    chatUIState: ChatUIState,
    eventHandler: ChatInputEventHandler,
    focusRequester: FocusRequester,
    onClose: () -> Unit,
    onSendAndClose: () -> Unit,
) {
    val inputState = chatInputComponent.chatInputState.collectAsState()
    val charCount = fieldState.text.length
    val isLoading = chatUIState.chatActive
    val motionScheme = MaterialTheme.motionScheme

    // 内容延迟淡入：让 sheet 先滑到位再显示文字与按钮，
    // 避免「输入框被放大」的视觉错觉
    var contentVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { contentVisible = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            // 底边只消费一次:键盘打开时取 IME,关闭时取系统导航栏,避免导航栏 + IME 叠加。
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
    ) {
        AnimatedVisibility(
            visible = contentVisible,
            enter = fadeIn(animationSpec = motionScheme.defaultEffectsSpec())
                    + slideInVertically(
                        animationSpec = motionScheme.defaultSpatialSpec(),
                        initialOffsetY = { it / 18 }
                    ),
            exit = fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                    + slideOutVertically(
                        animationSpec = motionScheme.fastSpatialSpec(),
                        targetOffsetY = { it / 18 }
                    ),
        ) {
            // 顶部栏：左上角「清空」 + 右上角「缩小收起」，与主输入框多行态保持镜像一致
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (charCount > 0 && !isLoading) {
                    Text(
                        text = stringResource(R.string.clear),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .clip(ThemeCorners(8.dp))
                            .clickable { chatInputComponent.clearInputText(keepExpanded = true) }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                GlassIconButton(
                    onClick = onClose,
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFullscreenExit,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // 中部：编辑器占满剩余空间。
        // 注意：这里**不**用 AnimatedVisibility 包裹——否则 BasicTextField 会
        // 延迟挂载，IME 会先失去目标再重新连接，产生闪动。
        val scrollState = rememberScrollState()
        val textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurface
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = AppTheme.dimens.pageHorizontal)
        ) {
            BasicTextField(
                state = fieldState,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                lineLimits = TextFieldLineLimits.MultiLine(),
                scrollState = scrollState,
                textStyle = textStyle,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
                decorator = { innerTextField ->
                    if (fieldState.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.create_ai_agent_expand),
                            style = textStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ProvideTextStyle(value = textStyle) { innerTextField() }
                }
            )
        }

        // 底部操作栏：左侧字数统计 + 右侧（清空 / 发送）
        AnimatedVisibility(
            visible = contentVisible,
            enter = fadeIn(animationSpec = motionScheme.defaultEffectsSpec())
                    + slideInVertically(
                        animationSpec = motionScheme.defaultSpatialSpec(),
                        initialOffsetY = { it / 4 }
                    ),
            exit = fadeOut(animationSpec = motionScheme.fastEffectsSpec()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (charCount > 0) charCount.toString() else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                FullScreenSendButton(
                    isLoading = isLoading,
                    textEmpty = charCount == 0
                            && inputState.value.attachedMedia.isEmpty(),
                    onSend = onSendAndClose,
                    onCancel = eventHandler.cancelFetch,
                )
            }
        }
    }
}

@Composable
private fun FullScreenSendButton(
    isLoading: Boolean,
    textEmpty: Boolean,
    onSend: () -> Unit,
    onCancel: () -> Unit,
) {
    val iconSize = 24.dp
    val neutralContainer = MaterialTheme.colorScheme.surfaceContainer
    val neutralContent = MaterialTheme.colorScheme.onSurfaceVariant
    if (isLoading) {
        GlassIconButton(
            onClick = onCancel,
            style = GlassStyle.Dense,
            glassBorderWidth = 0.dp,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = neutralContainer,
                contentColor = neutralContent,
            ),
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStop,
                contentDescription = stringResource(R.string.ai_duel_stop),
                modifier = Modifier.size(iconSize)
            )
        }
    } else {
        GlassIconButton(
            onClick = onSend,
            enabled = !textEmpty,
            style = GlassStyle.Dense,
            glassBorderWidth = 0.dp,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (textEmpty) neutralContainer else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (textEmpty) neutralContent.copy(alpha = 0.38f) else MaterialTheme.colorScheme.onPrimaryContainer,
                disabledContainerColor = neutralContainer,
                disabledContentColor = neutralContent.copy(alpha = 0.38f),
            ),
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ArrowUpward,
                contentDescription = stringResource(R.string.ai_chat_send),
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

internal const val MIN_CHARS_FOR_CLEAR = 20




