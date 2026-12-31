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
 */

package com.wanbaohe.pdftools.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexBoxConfig
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.domain.model.ColorPalette
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.wanbaohe.core.ui.widget.color_picker.ColorPickerSheet
import com.wanbaohe.core.ui.widget.enhanced.hapticsClickable

@Composable
fun PdfTextColorSelector(
    value: Color,
    onValueChange: (Color) -> Unit,
    title: String,
    allowAlpha: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val presets = remember(allowAlpha) {
        val all = ColorPalette.DEFAULT_COLORS.map(::Color)
        if (allowAlpha) all else all.filter { it.alpha >= 1f }
    }
    var customSelected by remember(value, presets) {
        mutableStateOf(value !in presets)
    }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val customColor = if (customSelected) value else null

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 2.dp),
        )
        FlexBox(
            config = FlexBoxConfig {
                wrap(FlexWrap.Wrap)
                columnGap(10.dp)
                rowGap(10.dp)
                alignItems(FlexAlignItems.Center)
            },
        ) {
            val pickerBg = customColor ?: MaterialTheme.colorScheme.primaryContainer
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(pickerBg, CircleShape)
                    .border(
                        width = if (customSelected) 2.dp else 1.dp,
                        color = if (customSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        shape = CircleShape,
                    )
                    .hapticsClickable { showPicker = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineTheme,
                    contentDescription = title,
                    tint = when {
                        !customSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                        pickerBg.luminance() > 0.55f -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.surface
                    },
                    modifier = Modifier.size(22.dp),
                )
            }

            presets.forEach { color ->
                val isSelected = !customSelected && value.toArgb() == color.toArgb()
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(color, CircleShape)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = CircleShape,
                        )
                        .hapticsClickable {
                            customSelected = false
                            onValueChange(color.copy(if (allowAlpha) color.alpha else 1f))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = if (color.alpha < 1f || color.luminance() > 0.55f) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    ColorPickerSheet(
        visible = showPicker,
        onDismiss = { showPicker = false },
        color = customColor ?: value,
        onColorSelected = { picked ->
            val next = picked.copy(if (allowAlpha) picked.alpha else 1f)
            customSelected = true
            onValueChange(next)
        },
        allowAlpha = allowAlpha,
    )
}
