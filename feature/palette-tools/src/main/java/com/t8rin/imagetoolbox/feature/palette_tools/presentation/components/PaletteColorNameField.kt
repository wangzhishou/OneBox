/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.t8rin.imagetoolbox.feature.palette_tools.presentation.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.R
import com.wanbaohe.core.ui.theme.inverse
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.text.RoundedTextFieldColors
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem



@Composable
internal fun PaletteColorNameField(
    value: String,
    onValueChange: (String) -> Unit,
    shape: Shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
    colors: TextFieldColors = RoundedTextFieldColors(
        isError = false,
        unfocusedIndicatorColor = MaterialTheme.colorScheme.outlineVariant
            .copy(0.5f)
    ),
    modifier: Modifier = Modifier
) {
    var isFocused by remember {
        mutableStateOf(false)
    }
    val textFieldState = rememberTextFieldState(initialText = value)
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { current ->
            if (current != latestValue) latestOnValueChange(current)
        }
    }
    LaunchedEffect(value) {
        if (value != textFieldState.text.toString()) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    BasicTextField(
        state = textFieldState,
        textStyle = LocalTextStyle.current.copy(
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textColor(
                enabled = true,
                isError = false,
                focused = true
            )
        ),
        modifier = modifier
            .background(
                color = colors.containerColor(
                    enabled = true,
                    isError = false,
                    focused = isFocused
                ),
                shape = shape
            )
            .border(
                width = animateDpAsState(
                    if (isFocused) 2.dp else 1.dp
                ).value,
                color = if (isFocused) {
                    colors.focusedIndicatorColor
                } else {
                    colors.unfocusedIndicatorColor
                },
                shape = shape
            )
            .onFocusChanged { isFocused = it.isFocused },
        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
        cursorBrush = SolidColor(colors.focusedIndicatorColor),
        decorator = { inner ->
            Box(
                modifier = Modifier.padding(
                    horizontal = 16.dp,
                    vertical = 8.dp
                )
            ) {
                inner()
                if (textFieldState.text.isEmpty()) {
                    Text(
                        text = stringResource(id = R.string.color_name),
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    )
}