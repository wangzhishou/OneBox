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
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.ai.ChatInputState
import com.shifenmiao.model.ai.Conversation
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * 聊天输入框：单行时使用 Row 横排（leading + 文本 + trailing send）；
 * 当文本实际折行 ≥ 2 时切换为 Column 布局：文本占满整行宽度，
 * 操作按钮统一收纳到底部 action bar，避免左右图标和文本混排错位。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NewTextInputField(
    conversation: Conversation,
    inputState: State<ChatInputState>,
    onValueChange: (text: String, selectionStart: Int, selectionEnd: Int) -> Unit = { _, _, _ -> },
    leadingIcon: @Composable (() -> Unit)? = null,
    /** 单行模式下显示在右侧的图标（一般是发送按钮） */
    singleLineTrailing: @Composable (() -> Unit)? = null,
    /** 多行模式下显示在底部的操作栏（leading 已位于左下角，这里只放右侧 actions） */
    multilineBottomActions: (@Composable () -> Unit)? = null,
) {
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    val isInternalFocused by interactionSource.collectIsFocusedAsState()
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    var lineCount by remember { mutableIntStateOf(1) }
    // 多行模式带迟滞（hysteresis）：一旦进入多行就保持，直到文本清空才回到单行。
    // 否则单/多行布局下文本可用宽度不同，会在临界处反复切换，产生抖动动画。
    var stickyMultiline by remember { mutableStateOf(false) }
    val isMultiline = stickyMultiline || lineCount >= 2

    LaunchedEffect(lineCount) {
        if (lineCount >= 2) stickyMultiline = true
    }

    // 使用 Compose 1.13 TextFieldState 与外部 [ChatInputState] 双向同步，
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
        if (externalText.isEmpty()) stickyMultiline = false
    }

    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() to fieldState.selection }.collect { currentPair ->
            if (currentPair != lastSynced.value) {
                lastSynced.value = currentPair
                if (currentPair.first.isEmpty()) stickyMultiline = false
                currentOnValueChange(
                    currentPair.first,
                    currentPair.second.start,
                    currentPair.second.end,
                )
            }
        }
    }

    val shape = ThemeCorners(if (isMultiline) OneBoxDesignSystem.mediumRadius else 28.dp)
    val glassStyle = if (isInternalFocused) GlassStyle.Medium else GlassStyle.Regular
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant
    val inputTextStyle = MaterialTheme.typography.bodyLarge.copy(
        color = MaterialTheme.colorScheme.onSurface
    )
    val motionScheme = MaterialTheme.motionScheme
    BasicTextField(
        state = fieldState,
        modifier = Modifier
            .focusRequester(focusRequester)
            .fillMaxWidth(),
        textStyle = inputTextStyle,
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 6),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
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
                        if (isMultiline) Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                        else Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
            ) {
                val showPlaceholder = fieldState.text.isEmpty()
                        && conversation.placeholder.isNotEmpty()
                        && !isInternalFocused
                if (isMultiline) {
                    MultilineLayout(
                        innerTextField = innerTextField,
                        inputTextStyle = inputTextStyle,
                        leadingIcon = leadingIcon,
                        bottomActions = multilineBottomActions,
                        showPlaceholder = showPlaceholder,
                        placeholder = conversation.placeholder,
                        placeholderColor = placeholderColor
                    )
                } else {
                    SingleLineLayout(
                        innerTextField = innerTextField,
                        inputTextStyle = inputTextStyle,
                        leadingIcon = leadingIcon,
                        trailingIcon = singleLineTrailing,
                        showPlaceholder = showPlaceholder,
                        placeholder = conversation.placeholder,
                        placeholderColor = placeholderColor
                    )
                }
            }
        }
    )
}

@Composable
private fun SingleLineLayout(
    innerTextField: @Composable () -> Unit,
    inputTextStyle: TextStyle,
    leadingIcon: (@Composable () -> Unit)?,
    trailingIcon: (@Composable () -> Unit)?,
    showPlaceholder: Boolean,
    placeholder: String,
    placeholderColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leadingIcon?.let {
            Box(modifier = Modifier.padding(end = 2.dp)) { it() }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (showPlaceholder) {
                Text(
                    text = placeholder,
                    style = inputTextStyle,
                    color = placeholderColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ProvideTextStyle(value = inputTextStyle) { innerTextField() }
        }
        trailingIcon?.let {
            Box(modifier = Modifier.padding(start = 2.dp)) { it() }
        }
    }
}

@Composable
private fun MultilineLayout(
    innerTextField: @Composable () -> Unit,
    inputTextStyle: TextStyle,
    leadingIcon: (@Composable () -> Unit)?,
    bottomActions: (@Composable () -> Unit)?,
    showPlaceholder: Boolean,
    placeholder: String,
    placeholderColor: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 0.dp, vertical = 8.dp),
            contentAlignment = Alignment.TopStart
        ) {
            if (showPlaceholder) {
                Text(text = placeholder, style = inputTextStyle, color = placeholderColor)
            }
            ProvideTextStyle(value = inputTextStyle) { innerTextField() }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box { leadingIcon?.invoke() ?: Spacer(modifier = Modifier) }
            Box { bottomActions?.invoke() }
        }
    }
}