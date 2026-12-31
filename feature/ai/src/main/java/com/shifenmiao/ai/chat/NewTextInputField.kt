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

package com.shifenmiao.ai.chat

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.ai.ChatInputState
import com.shifenmiao.model.ai.Conversation
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners


/**
 * 聊天输入框：
 * - 未聚焦且无内容/附件时为紧凑单行胶囊（左语音 + 占位输入 + 右 `+`/停止）；
 * - 聚焦、输入文本、添加附件或选中系统提示词后平滑展开为两行圆角卡片：
 *   顶部内嵌附件/提示词、第 1 行为全宽多行输入区、第 2 行为操作工具栏（左语音+模型胶囊 / 右辅助+加号+发送）。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NewTextInputField(
    conversation: Conversation,
    inputState: State<ChatInputState>,
    onValueChange: (text: String, selectionStart: Int, selectionEnd: Int) -> Unit = { _, _, _ -> },
    /** 存在附件或系统提示词等外部状态时，保持两行展开态 */
    forceExpanded: Boolean = false,
    /** 单行胶囊左侧图标（如语音按钮） */
    singleLineLeading: (@Composable () -> Unit)? = null,
    /** 单行胶囊右侧图标（如 `+` 或停止按钮） */
    singleLineTrailing: (@Composable () -> Unit)? = null,
    /** 两行展开态顶部内嵌区域（如多行时清空/全屏顶栏、附件缩略图、已选系统提示词 chip），回传当前行数 */
    expandedTopContent: (@Composable (lineCount: Int) -> Unit)? = null,
    /** 两行展开态底部工具栏左侧（如语音 + 当前模型切换胶囊） */
    expandedBottomLeading: (@Composable () -> Unit)? = null,
    /** 两行展开态底部工具栏右侧（如 `+` + 发送/停止） */
    expandedBottomTrailing: (@Composable () -> Unit)? = null,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }
    var isFocused by remember { mutableStateOf(false) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    var lineCount by remember { mutableIntStateOf(1) }

    // 使用 Compose TextFieldState 与外部 [ChatInputState] 双向同步，
    // 只把真正来自外部的变化写回编辑器，避免回放自身编辑打断输入法组词。
    val externalText = inputState.value.inputText
    val externalSelection = TextRange(
        inputState.value.cursorStart.coerceIn(0, externalText.length),
        inputState.value.cursorEnd.coerceIn(0, externalText.length),
    )
    val fieldState = remember {
        TextFieldState(initialText = externalText, initialSelection = externalSelection)
    }
    val lastSynced = remember {
        mutableStateOf(externalText to externalSelection)
    }

    LaunchedEffect(externalText, externalSelection) {
        val externalPair = externalText to externalSelection
        if (externalPair != lastSynced.value) {
            lastSynced.value = externalPair
            val currentText = fieldState.text.toString()
            if (currentText != externalText || fieldState.selection != externalSelection) {
                fieldState.edit {
                    if (currentText != externalText) replace(0, length, externalText)
                    selection = externalSelection
                }
            }
        }
    }

    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() to fieldState.selection }.collect { currentPair ->
            if (currentPair != lastSynced.value) {
                lastSynced.value = currentPair
                currentOnValueChange(
                    currentPair.first,
                    currentPair.second.start,
                    currentPair.second.end,
                )
            }
        }
    }

    // 软键盘收起时同步清除焦点：有草稿/附件时保持两行展开，空内容时平滑回落为单行胶囊
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    var hadImeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(isImeVisible, isFocused) {
        if (isImeVisible && isFocused) {
            hadImeVisible = true
        } else if (!isImeVisible && hadImeVisible) {
            hadImeVisible = false
            if (isFocused) {
                focusManager.clearFocus()
            }
        }
    }

    val isExpanded = isFocused || fieldState.text.isNotBlank() || forceExpanded
    val shape = ThemeCorners(if (isExpanded) 22.dp else 28.dp)
    val glassStyle = if (isExpanded) GlassStyle.Medium else GlassStyle.Regular
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant
    val inputTextStyle = MaterialTheme.typography.bodyLarge.copy(
        color = MaterialTheme.colorScheme.onSurface
    )
    val motionScheme = MaterialTheme.motionScheme

    BasicTextField(
        state = fieldState,
        modifier = Modifier
            .focusRequester(focusRequester)
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (!state.isFocused && fieldState.text.isNotEmpty() && fieldState.text.isBlank()) {
                    fieldState.edit { replace(0, length, "") }
                }
            }
            .fillMaxWidth(),
        textStyle = inputTextStyle,
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 6),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
        interactionSource = interactionSource,
        onTextLayout = { getResult ->
            val newLineCount = getResult()?.lineCount?.coerceAtLeast(1) ?: 1
            if (newLineCount != lineCount) lineCount = newLineCount
        },
        decorator = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassBackground(
                        style = glassStyle,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = shape,
                    )
                    .animateContentSize(animationSpec = motionScheme.fastSpatialSpec())
                    .then(
                        if (isExpanded) {
                            Modifier.padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 8.dp)
                        } else {
                            Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        }
                    )
            ) {
                val showPlaceholder = fieldState.text.isEmpty() && conversation.placeholder.isNotEmpty()
                // 保持 innerTextField 始终位于同一组合节点路径（禁止放进 if/else 双分支），
                // 否则聚焦触发单行→两行切换时会重建 innerTextField 导致光标与输入会话丢失。
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isExpanded && expandedTopContent != null) {
                        expandedTopContent(lineCount)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (isExpanded) 34.dp else 44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isExpanded) {
                            if (singleLineLeading != null) {
                                Box(modifier = Modifier.padding(end = 2.dp)) { singleLineLeading() }
                            } else {
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                        }
                        key("stable_inner_text_field") {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(
                                        horizontal = if (isExpanded) 2.dp else 0.dp,
                                        vertical = if (isExpanded) 2.dp else 8.dp,
                                    ),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (showPlaceholder) {
                                    Text(
                                        text = conversation.placeholder,
                                        style = inputTextStyle,
                                        color = placeholderColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                ProvideTextStyle(value = inputTextStyle) { innerTextField() }
                            }
                        }
                        if (!isExpanded && singleLineTrailing != null) {
                            Box(modifier = Modifier.padding(start = 2.dp)) { singleLineTrailing() }
                        }
                    }
                    if (isExpanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                expandedBottomLeading?.invoke()
                            }
                            Box(contentAlignment = Alignment.CenterEnd) {
                                expandedBottomTrailing?.invoke()
                            }
                        }
                    }
                }
            }
        }
    )
}
