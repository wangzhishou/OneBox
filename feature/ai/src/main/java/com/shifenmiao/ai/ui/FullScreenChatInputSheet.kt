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
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.icons.ArrowUpward
import com.t8rin.imagetoolbox.core.resources.icons.DeleteSweep
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose

/**
 * 全屏写作态：用 ModalBottomSheet 占满屏幕，提供更舒适的长文撰写体验。
 * 内容直接绑定到 ChatInputComponent 的输入文本，与主输入框双向同步；
 * 关闭后保留输入内容，由 [ChatInputComponent.toggleExpand] 控制可见性。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenChatInputSheet(
    chatInputComponent: ChatInputComponent,
    chatUIState: ChatUIState,
    eventHandler: ChatInputEventHandler,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val draft = remember(chatInputComponent) { ExpandedChatDraft(chatInputComponent) }

    LaunchedEffect(draft) {
        combine(
            snapshotFlow { draft.editorDraft() },
            chatInputComponent.chatInputState,
        ) { _, _ -> Unit }.collect { draft.sync() }
    }

    // Sheet 完全展开后再抢 IME：此时 sheet 的 window 已建立，IME 可无缝 handoff，
    // 避免先隐藏再重新弹出造成的闪动。
    LaunchedEffect(sheetState.currentValue) {
        if (sheetState.currentValue == SheetValue.Expanded) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    // 统一的关闭入口：先让 sheet 播完自身的下滑动画，再从父级移除组合，
    // 这样关闭时能看到明显的滑下 + 内容淡出效果。
    val dismiss: () -> Unit = {
        draft.sync()
        scope.launch {
            sheetState.hide()
            chatInputComponent.toggleExpand(false)
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            draft.sync()
            chatInputComponent.toggleExpand(false)
        },
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = null,
        shape = ThemeCorners(0.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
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
            enter = fadeIn(animationSpec = tween(durationMillis = 220, delayMillis = 120))
                    + slideInVertically(
                        animationSpec = tween(durationMillis = 240, delayMillis = 120),
                        initialOffsetY = { it / 18 }
                    ),
            exit = fadeOut(animationSpec = tween(durationMillis = 120))
                    + slideOutVertically(
                        animationSpec = tween(durationMillis = 120),
                        targetOffsetY = { it / 18 }
                    ),
        ) {
            // 顶部栏：仅右上角关闭按钮，更接近"全屏写作"页面的常见交互
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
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
                .padding(horizontal = 16.dp)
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                    ProvideTextStyle(value = textStyle) { innerTextField() }
                }
            )
        }

        // 底部操作栏：左侧字数统计 + 右侧（清空 / 发送）
        AnimatedVisibility(
            visible = contentVisible,
            enter = fadeIn(animationSpec = tween(durationMillis = 220, delayMillis = 200))
                    + slideInVertically(
                        animationSpec = tween(durationMillis = 240, delayMillis = 200),
                        initialOffsetY = { it / 4 }
                    ),
            exit = fadeOut(animationSpec = tween(durationMillis = 100)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (charCount > 0) charCount.toString() else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f)
                )
                if (charCount >= MIN_CHARS_FOR_CLEAR && !isLoading) {
                    // 只清空文本，保留全屏写作态（关闭由 X 负责）
                    IconButton(onClick = { chatInputComponent.clearInputText(keepExpanded = true) }) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.DeleteSweep,
                            contentDescription = stringResource(R.string.clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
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
    val size = 44.dp
    val iconSize = 26.dp
    val activeContainerColor = MaterialTheme.colorScheme.primaryContainer
    if (isLoading) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable(onClick = onCancel),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStop,
                contentDescription = stringResource(R.string.ai_duel_stop),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize)
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    if (textEmpty) MaterialTheme.colorScheme.surfaceContainer
                    else activeContainerColor
                )
                .clickable(enabled = !textEmpty, onClick = onSend),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ArrowUpward,
                contentDescription = stringResource(R.string.ai_chat_send),
                tint = if (textEmpty) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

internal const val MIN_CHARS_FOR_CLEAR = 20




