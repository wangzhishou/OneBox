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

package com.wanbaohe.core.ui.widget.text

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

object EditorUiDefaults {

    fun resolveScreenTitle(
        editTitle: String?,
        fallbackTitle: String,
        secondaryTitle: String? = null
    ): String = editTitle ?: secondaryTitle ?: fallbackTitle

    @Composable
    fun titleTextStyle(): TextStyle = MaterialTheme.typography.titleLarge.copy(
        color = MaterialTheme.colorScheme.onSurface,
        platformStyle = PlatformTextStyle(
            includeFontPadding = false
        )
    )

    @Composable
    fun titlePlaceholderTextStyle(): TextStyle = titleTextStyle().copy(
        color = MaterialTheme.colorScheme.outline
    )

    @Composable
    fun contentTextStyle(monospaced: Boolean = false): TextStyle {
        return MaterialTheme.typography.bodyMedium.copy(
            fontFamily = if (monospaced) FontFamily.Monospace else null,
            fontSize = if (monospaced) 14.sp else 15.sp,
            lineHeight = if (monospaced) 20.sp else 22.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun EditorTitleField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val textStyle = EditorUiDefaults.titleTextStyle()
    val density = LocalDensity.current
    val minHeight = with(density) {
        textStyle.lineHeight.toDp()
    }
    val textFieldState = rememberTextFieldState(initialText = value)
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { current ->
            val sanitized = current.replace("\n", " ")
            if (sanitized != latestValue) latestOnValueChange(sanitized)
        }
    }
    LaunchedEffect(value) {
        if (value != textFieldState.text.toString()) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }

    BasicTextField(
        state = textFieldState,
        inputTransformation = InputTransformation {
            for (i in 0 until length) {
                if (charAt(i) == '\n') replace(i, i + 1, " ")
            }
        },
        modifier = modifier.defaultMinSize(minHeight = minHeight),
        textStyle = textStyle,
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
        decorator = { innerTextField ->
            Box(
                modifier = Modifier.defaultMinSize(minHeight = minHeight),
                contentAlignment = Alignment.CenterStart
            ) {
                if (textFieldState.text.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = EditorUiDefaults.titlePlaceholderTextStyle()
                    )
                }
                innerTextField()
            }
        }
    )
}
