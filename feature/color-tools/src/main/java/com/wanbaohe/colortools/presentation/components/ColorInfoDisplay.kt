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

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import kotlinx.coroutines.delay
import java.util.Locale

private enum class EditingField { HEX, RGB, HSV, HSL, CMYK, NAME }

private data class ColorFieldSpec(
    val label: String,
    val value: String,
    val onFocusChange: (Boolean) -> Unit,
    val onValueChange: (String) -> Unit,
    val onCopy: (String) -> Unit,
    val copyValue: String = value,
    val inputTransformation: InputTransformation? = null,
    val outputTransformation: OutputTransformation? = null
)

@Composable
internal fun ColorInfoDisplay(
    value: Color,
    onValueChange: (Color) -> Unit,
    onCopy: (String) -> Unit,
    revealFocus: Boolean = false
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
    val hexOutputTransformation = remember { OutputTransformation { insert(0, "#") } }
    val hexLabel = "HEX"
    val nameLabel = stringResource(CoreR.string.name)

    val specs = listOf(
        ColorFieldSpec(
            label = hexLabel,
            value = hexDraft.removePrefix("#"),
            copyValue = hexDraft,
            onCopy = onCopy,
            inputTransformation = hexInputTransformation,
            outputTransformation = hexOutputTransformation,
            onValueChange = { rawInput ->
                val cleaned = rawInput.replace("#", "").uppercase(Locale.US)
                hexDraft = "#$cleaned"
                ColorSpaceConverter.parseHexToColor(cleaned, allowShorthand = false)
                    ?.let(onValueChange)
            },
            onFocusChange = { focused ->
                if (focused) {
                    focusedField = EditingField.HEX
                } else {
                    if (focusedField == EditingField.HEX) focusedField = null
                    val parsed = ColorSpaceConverter.parseHexToColor(hexDraft, allowShorthand = true)
                    if (parsed != null) {
                        onValueChange(parsed)
                        hexDraft = ColorSpaceConverter.formatHexWithAlpha(parsed)
                    } else {
                        hexDraft = formattedHex
                    }
                }
            }
        ),
        ColorFieldSpec(
            label = "RGB",
            value = rgbDraft,
            onValueChange = { newRgb ->
                rgbDraft = newRgb
                ColorSpaceConverter.parseRgb(newRgb, fallbackAlpha = value.alpha)?.let(onValueChange)
            },
            onCopy = onCopy,
            onFocusChange = { focused ->
                if (focused) {
                    focusedField = EditingField.RGB
                } else {
                    if (focusedField == EditingField.RGB) focusedField = null
                    rgbDraft = formattedRgb
                }
            }
        ),
        ColorFieldSpec(
            label = "HSV",
            value = hsvDraft,
            onValueChange = { newHsv ->
                hsvDraft = newHsv
                ColorSpaceConverter.parseHsv(newHsv, alpha = value.alpha)?.let(onValueChange)
            },
            onCopy = onCopy,
            onFocusChange = { focused ->
                if (focused) {
                    focusedField = EditingField.HSV
                } else {
                    if (focusedField == EditingField.HSV) focusedField = null
                    hsvDraft = formattedHsv
                }
            }
        ),
        ColorFieldSpec(
            label = "HSL",
            value = hslDraft,
            onValueChange = { newHsl ->
                hslDraft = newHsl
                ColorSpaceConverter.parseHsl(newHsl, alpha = value.alpha)?.let(onValueChange)
            },
            onCopy = onCopy,
            onFocusChange = { focused ->
                if (focused) {
                    focusedField = EditingField.HSL
                } else {
                    if (focusedField == EditingField.HSL) focusedField = null
                    hslDraft = formattedHsl
                }
            }
        ),
        ColorFieldSpec(
            label = "CMYK",
            value = cmykDraft,
            onValueChange = { newCmyk ->
                cmykDraft = newCmyk
                ColorSpaceConverter.parseCmyk(newCmyk, alpha = value.alpha)?.let(onValueChange)
            },
            onCopy = onCopy,
            onFocusChange = { focused ->
                if (focused) {
                    focusedField = EditingField.CMYK
                } else {
                    if (focusedField == EditingField.CMYK) focusedField = null
                    cmykDraft = formattedCmyk
                }
            }
        ),
        ColorFieldSpec(
            label = nameLabel,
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
            onFocusChange = { focused ->
                if (focused) {
                    focusedField = EditingField.NAME
                } else {
                    if (focusedField == EditingField.NAME) focusedField = null
                    nameDraft = formattedName
                }
            }
        )
    )

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val spacing = 6.dp
        val singleColumn = maxWidth < 360.dp
        val containerMaxWidth = maxWidth
        val twoColumnWidth = (((containerMaxWidth - spacing) / 2f) - 0.5.dp).coerceAtLeast(120.dp)
        // 固定顺序单一循环：单列/双列切换只改宽度，不移动 composable 位置，焦点与草稿实例不丢。
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(spacing)
                rowGap(spacing)
            }
        ) {
            specs.forEachIndexed { index, spec ->
                val itemWidth = if (index >= 4 || singleColumn) containerMaxWidth else twoColumnWidth
                ColorEditableField(
                    spec = spec,
                    revealFocus = revealFocus,
                    modifier = Modifier.width(itemWidth)
                )
            }
        }
    }
}

@Composable
private fun ColorEditableField(
    spec: ColorFieldSpec,
    revealFocus: Boolean,
    modifier: Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val textFieldState = rememberTextFieldState(initialText = spec.value)
    val latestValue by rememberUpdatedState(spec.value)
    val latestOnValueChange by rememberUpdatedState(spec.onValueChange)
    val latestOnFocusChange by rememberUpdatedState(spec.onFocusChange)
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    LaunchedEffect(isFocused, revealFocus) {
        if (isFocused) {
            delay(50L)
            bringIntoViewRequester.bringIntoView()
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { current ->
            if (current != latestValue) latestOnValueChange(current)
        }
    }
    LaunchedEffect(spec.value) {
        if (spec.value != textFieldState.text.toString()) {
            textFieldState.setTextAndPlaceCursorAtEnd(spec.value)
        }
    }

    val shape = MaterialTheme.shapes.medium
    val contentColor = if (isFocused) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    GlassSurface(
        modifier = modifier.bringIntoViewRequester(bringIntoViewRequester),
        style = if (isFocused) GlassStyle.Regular else GlassStyle.Thin,
        shape = shape,
        color = if (isFocused) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        borderWidth = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, end = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = spec.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor
                )
                BasicTextField(
                    state = textFieldState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focusState ->
                            latestOnFocusChange(focusState.isFocused)
                        },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = contentColor,
                        fontFamily = FontFamily.Monospace,
                        textDirection = TextDirection.Ltr
                    ),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    inputTransformation = spec.inputTransformation,
                    outputTransformation = spec.outputTransformation,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    interactionSource = interactionSource,
                    cursorBrush = SolidColor(contentColor)
                )
            }
            EnhancedIconButton(
                onClick = { spec.onCopy(spec.copyValue) },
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
}
