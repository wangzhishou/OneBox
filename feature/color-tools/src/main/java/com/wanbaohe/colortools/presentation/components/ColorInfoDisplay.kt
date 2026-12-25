/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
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

package com.wanbaohe.colortools.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.smarttoolfactory.colordetector.parser.ColorNameParser
import com.smarttoolfactory.colorpicker.util.hexRegexSingleChar
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import java.util.Locale

private enum class EditingField { HEX, RGB, HSV, HSL, CMYK, NAME }

@Composable
internal fun ColorInfoDisplay(
    value: Color,
    onValueChange: (Color) -> Unit,
    onCopy: (String) -> Unit
) {
    val formattedHex = remember(value) { ColorSpaceConverter.formatHexWithAlpha(value) }
    val formattedRgb = remember(value) { ColorSpaceConverter.formatRgb(value) }
    val formattedHsv = remember(value) { ColorSpaceConverter.formatHsv(value) }
    val formattedHsl = remember(value) { ColorSpaceConverter.formatHsl(value) }
    val formattedCmyk = remember(value) { ColorSpaceConverter.formatCmyk(value) }
    val transparentLabel = stringResource(CoreR.string.color_transparent)
    val formattedName = remember(value, transparentLabel) {
        if (value.alpha == 0f) transparentLabel else ColorNameParser.parseColorName(color = value)
    }

    var focusedField by remember { mutableStateOf<EditingField?>(null) }

    // 草稿不直接绑 remember(value)，仅在失焦或无焦点且外部颜色变更时同步格式化值，
    // 防止用户逐字输入时一命中合法前缀就被改写打断光标。
    var hexDraft by remember { mutableStateOf(formattedHex) }
    var rgbDraft by remember { mutableStateOf(formattedRgb) }
    var hsvDraft by remember { mutableStateOf(formattedHsv) }
    var hslDraft by remember { mutableStateOf(formattedHsl) }
    var cmykDraft by remember { mutableStateOf(formattedCmyk) }
    var nameDraft by remember { mutableStateOf(formattedName) }

    LaunchedEffect(formattedHex, focusedField) {
        if (focusedField != EditingField.HEX) hexDraft = formattedHex
    }
    LaunchedEffect(formattedRgb, focusedField) {
        if (focusedField != EditingField.RGB) rgbDraft = formattedRgb
    }
    LaunchedEffect(formattedHsv, focusedField) {
        if (focusedField != EditingField.HSV) hsvDraft = formattedHsv
    }
    LaunchedEffect(formattedHsl, focusedField) {
        if (focusedField != EditingField.HSL) hslDraft = formattedHsl
    }
    LaunchedEffect(formattedCmyk, focusedField) {
        if (focusedField != EditingField.CMYK) cmykDraft = formattedCmyk
    }
    LaunchedEffect(formattedName, focusedField) {
        if (focusedField != EditingField.NAME) nameDraft = formattedName
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val hexInputTransformation = remember {
                InputTransformation {
                    val raw = asCharSequence().toString()
                    val filtered = raw
                        .replace("#", "")
                        .filter { hexRegexSingleChar.matches(it.toString()) }
                        .uppercase(Locale.US)
                        .take(8)
                    if (filtered != raw) {
                        replace(0, length, filtered)
                    }
                }
            }
            ColorEditableField(
                label = "HEX",
                value = hexDraft.removePrefix("#"),
                copyValue = hexDraft,
                onCopy = onCopy,
                inputTransformation = hexInputTransformation,
                outputTransformation = OutputTransformation { insert(0, "#") },
                onValueChange = { rawInput ->
                    val cleaned = rawInput.replace("#", "").uppercase(Locale.US)
                    hexDraft = "#$cleaned"
                    // 实时输入仅在完整 6/8 位时提交，避免 3 位短写（如 1A7）提前展开打断输入
                    ColorSpaceConverter.parseHexToColor(cleaned, allowShorthand = false)
                        ?.let(onValueChange)
                },
                modifier = Modifier.weight(1f),
                onFocusChange = { focused ->
                    if (focused) {
                        focusedField = EditingField.HEX
                    } else {
                        if (focusedField == EditingField.HEX) focusedField = null
                        val parsed = ColorSpaceConverter.parseHexToColor(
                            hexDraft,
                            allowShorthand = true
                        )
                        if (parsed != null) {
                            onValueChange(parsed)
                            hexDraft = ColorSpaceConverter.formatHexWithAlpha(parsed)
                        } else {
                            hexDraft = formattedHex
                        }
                    }
                }
            )
            ColorEditableField(
                label = "RGB",
                value = rgbDraft,
                onValueChange = { newRgb ->
                    rgbDraft = newRgb
                    ColorSpaceConverter.parseRgb(newRgb, fallbackAlpha = value.alpha)?.let(onValueChange)
                },
                onCopy = onCopy,
                modifier = Modifier.weight(1f),
                onFocusChange = { focused ->
                    if (focused) {
                        focusedField = EditingField.RGB
                    } else {
                        if (focusedField == EditingField.RGB) focusedField = null
                        rgbDraft = formattedRgb
                    }
                }
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ColorEditableField(
                label = "HSV",
                value = hsvDraft,
                onValueChange = { newHsv ->
                    hsvDraft = newHsv
                    ColorSpaceConverter.parseHsv(newHsv, alpha = value.alpha)?.let(onValueChange)
                },
                onCopy = onCopy,
                modifier = Modifier.weight(1f),
                onFocusChange = { focused ->
                    if (focused) {
                        focusedField = EditingField.HSV
                    } else {
                        if (focusedField == EditingField.HSV) focusedField = null
                        hsvDraft = formattedHsv
                    }
                }
            )
            ColorEditableField(
                label = "HSL",
                value = hslDraft,
                onValueChange = { newHsl ->
                    hslDraft = newHsl
                    ColorSpaceConverter.parseHsl(newHsl, alpha = value.alpha)?.let(onValueChange)
                },
                onCopy = onCopy,
                modifier = Modifier.weight(1f),
                onFocusChange = { focused ->
                    if (focused) {
                        focusedField = EditingField.HSL
                    } else {
                        if (focusedField == EditingField.HSL) focusedField = null
                        hslDraft = formattedHsl
                    }
                }
            )
        }

        ColorEditableField(
            label = "CMYK",
            value = cmykDraft,
            onValueChange = { newCmyk ->
                cmykDraft = newCmyk
                ColorSpaceConverter.parseCmyk(newCmyk, alpha = value.alpha)?.let(onValueChange)
            },
            onCopy = onCopy,
            modifier = Modifier.fillMaxWidth(),
            onFocusChange = { focused ->
                if (focused) {
                    focusedField = EditingField.CMYK
                } else {
                    if (focusedField == EditingField.CMYK) focusedField = null
                    cmykDraft = formattedCmyk
                }
            }
        )

        ColorEditableField(
            label = stringResource(CoreR.string.name),
            value = nameDraft,
            onValueChange = { newName ->
                nameDraft = newName
                val query = newName.trim()
                if (query.isNotEmpty()) {
                    val matched = ColorNameParser.parseColorFromName(query)
                        .sortedBy { it.name.length }
                        .run {
                            find { it.name.equals(other = query, ignoreCase = true) }?.color
                                ?: firstOrNull()?.color
                        }
                    matched?.let { onValueChange(it.copy(alpha = value.alpha)) }
                }
            },
            onCopy = onCopy,
            modifier = Modifier.fillMaxWidth(),
            onFocusChange = { focused ->
                if (focused) {
                    focusedField = EditingField.NAME
                } else {
                    if (focusedField == EditingField.NAME) focusedField = null
                    nameDraft = formattedName
                }
            }
        )
    }
}

@Composable
private fun ColorEditableField(
    label: String,
    value: String,
    onFocusChange: (Boolean) -> Unit,
    copyValue: String = value,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    onValueChange: (String) -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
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

    val shape = MaterialTheme.shapes.medium
    val containerColor = if (isFocused) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (isFocused) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .padding(start = 14.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor
            )
            BasicTextField(
                state = textFieldState,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { onFocusChange(it.isFocused) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = contentColor,
                    fontFamily = FontFamily.Monospace,
                    textDirection = TextDirection.Ltr
                ),
                lineLimits = TextFieldLineLimits.SingleLine,
                inputTransformation = inputTransformation,
                outputTransformation = outputTransformation,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                interactionSource = interactionSource,
                cursorBrush = SolidColor(contentColor)
            )
        }
        EnhancedIconButton(
            onClick = { onCopy(copyValue) },
            containerColor = Color.Transparent
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = stringResource(CoreR.string.copy),
                modifier = Modifier.padding(4.dp)
            )
        }
    }
}
