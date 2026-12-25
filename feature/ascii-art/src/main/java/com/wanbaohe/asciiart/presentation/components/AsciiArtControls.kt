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

package com.wanbaohe.asciiart.presentation.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmarkBorder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoneOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInvertColors
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSimpleSettingsInteractor
import com.wanbaohe.asciiart.presentation.audio.AsciiStageSound
import com.wanbaohe.asciiart.presentation.screenLogic.AsciiArtComponent
import com.wanbaohe.asciiart.presentation.stage.AsciiColorMode
import com.wanbaohe.asciiart.presentation.stage.DefaultAsciiRampPresets
import com.wanbaohe.asciiart.presentation.stage.rampPreviewText
import com.wanbaohe.asciiart.presentation.stage.sanitizeAsciiGradient
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import kotlin.math.roundToInt

internal const val ASCII_TAB_STYLE = "ascii_style"
internal const val ASCII_TAB_TONE = "ascii_tone"

@Composable
internal fun AsciiArtControls(
    component: AsciiArtComponent,
    sound: AsciiStageSound,
    tab: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (tab == null || tab == ASCII_TAB_STYLE) {
            CharsetSection(component = component, sound = sound)
        }
        if (tab == null) {
            Spacer(Modifier.height(2.dp))
        }
        if (tab == null || tab == ASCII_TAB_TONE) {
            ToneSection(component = component, sound = sound)
        }
    }
}

@Composable
private fun CharsetSection(
    component: AsciiArtComponent,
    sound: AsciiStageSound
) {
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val interactor = LocalSimpleSettingsInteractor.current
    val customGradients = (LocalSettingsState.current.customAsciiGradients - DefaultAsciiRampPresets.map { it.gradient }.toSet())
        .sorted()

    val customState = rememberTextFieldState(initialText = component.gradient)
    val bringIntoView = remember { BringIntoViewRequester() }
    val applyCustom: () -> Unit = {
        val clean = sanitizeAsciiGradient(customState.text.toString())
        if (clean.length < 2) {
            AppToastHost.showToast(CoreRes.string.ui_ascii_stage_custom_too_short)
            sound.playError()
        } else {
            component.setGradient(clean)
            keyboardController?.hide()
            sound.playTick()
        }
    }

    Text(
        text = stringResource(CoreRes.string.gradient),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SoundEffectOnInteraction(enabled = false) {
            DefaultAsciiRampPresets.forEach { preset ->
                val selected = component.gradient == preset.gradient
                GlassFilterChip(
                    selected = selected,
                    onClick = {
                        component.setGradient(preset.gradient)
                        sound.playTick()
                    },
                    label = {
                        RampChipLabel(
                            title = stringResource(preset.labelRes),
                            ramp = preset.gradient,
                            selected = selected
                        )
                    },
                    border = null,
                    elevation = null
                )
            }
            customGradients.forEachIndexed { index, gradient ->
                val selected = component.gradient == gradient
                GlassFilterChip(
                    selected = selected,
                    onClick = {
                        component.setGradient(gradient)
                        sound.playTick()
                    },
                    label = {
                        RampChipLabel(
                            title = stringResource(CoreRes.string.ui_ascii_stage_preset_custom, index + 1),
                            ramp = gradient,
                            selected = selected
                        )
                    },
                    border = null,
                    elevation = null
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        GlassOutlinedTextField(
            state = customState,
            modifier = Modifier
                .weight(1f)
                .bringIntoViewRequester(bringIntoView)
                .onFocusChanged { focus ->
                    if (focus.isFocused) scope.launch { bringIntoView.bringIntoView() }
                },
            label = {
                Text(
                    text = stringResource(CoreRes.string.ui_ascii_stage_custom_label),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            lineLimits = TextFieldLineLimits.SingleLine,
            style = GlassStyle.Thin
        )
        GlassIconButton(
            onClick = applyCustom,
            modifier = Modifier.size(40.dp),
            style = GlassStyle.Regular,
            glassBorderWidth = 0.5.dp
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LineDoneOutline,
                contentDescription = stringResource(CoreRes.string.ui_ascii_stage_custom_apply),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        GlassIconButton(
            onClick = {
                val clean = sanitizeAsciiGradient(customState.text.toString())
                if (clean.length < 2) {
                    AppToastHost.showToast(CoreRes.string.ui_ascii_stage_custom_too_short)
                    sound.playError()
                } else {
                    scope.launch { interactor.toggleCustomAsciiGradient(clean) }
                    sound.playSuccess()
                }
            },
            modifier = Modifier.size(40.dp),
            style = GlassStyle.Thin,
            glassBorderWidth = 0.5.dp
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LineBookmarkBorder,
                contentDescription = stringResource(CoreRes.string.ui_ascii_stage_custom_save),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun RampChipLabel(
    title: String,
    ramp: String,
    selected: Boolean
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
        Text(
            text = rampPreviewText(ramp),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            lineHeight = 11.sp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun ToneSection(
    component: AsciiArtComponent,
    sound: AsciiStageSound
) {
    Text(
        text = stringResource(CoreRes.string.ui_ascii_stage_color_mapping),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
    SoundEffectOnInteraction(enabled = false) {
        GlassSegmentedButtonRow(
            options = AsciiColorMode.entries,
            selectedOption = component.colorMode,
            onOptionSelected = {
                component.setColorMode(it)
                sound.playTick()
            },
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(
                    text = stringResource(
                        if (it == AsciiColorMode.ThemeInk) CoreRes.string.ui_ascii_stage_mode_ink
                        else CoreRes.string.ui_ascii_stage_mode_color
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            rowStyle = GlassStyle.Thin,
            rowBorderWidth = 0.5.dp,
            buttonBorderWidth = 0.dp
        )
    }

    Spacer(Modifier.height(2.dp))

    SliderRow(
        title = stringResource(CoreRes.string.font_size),
        valueText = component.fontSize.roundToInt().toString(),
        value = component.fontSize,
        valueRange = 1f..100f,
        steps = 98,
        onValueChange = {
            component.setFontSize(it)
            sound.playTick()
        }
    )

    SliderRow(
        title = stringResource(CoreRes.string.ui_ascii_stage_contrast),
        valueText = component.contrast.roundToInt().let { if (it > 0) "+$it" else it.toString() },
        value = component.contrast,
        valueRange = -50f..50f,
        steps = 100,
        onValueChange = {
            component.setContrast(it)
            sound.playTick()
        }
    )

    SoundEffectOnInteraction(enabled = false) {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LineInvertColors,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(CoreRes.string.invert_colors),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(CoreRes.string.invert_colors_ascii_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            GlassSwitch(
                checked = component.isInvertImage,
                onCheckedChange = {
                    component.toggleIsInvertImage()
                    sound.playTick()
                }
            )
        }
    }
}

@Composable
private fun SliderRow(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary
            )
        }
        SoundEffectOnInteraction(enabled = false) {
            GlassCustomSlider(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                valueRange = valueRange,
                steps = steps
            )
        }
    }
}
