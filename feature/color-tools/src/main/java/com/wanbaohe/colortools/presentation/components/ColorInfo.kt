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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smarttoolfactory.colordetector.parser.ColorNameParser
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.wanbaohe.colortools.R
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.colortools.domain.WcagContrastResult
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.color_picker.LargeColorBlock
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface

@Composable
internal fun ColorInfo(
    selectedColor: Color,
    onColorChange: (Color) -> Unit,
    inputFieldsFirst: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val sectionOrder = if (inputFieldsFirst) {
            listOf("fields", "hero")
        } else {
            listOf("hero", "fields")
        }
        // 单一 forEach 位置配合稳定 key：换位时复用输入卡实例，避免焦点被分支切换销毁。
        sectionOrder.forEach { section ->
            key(section) {
                when (section) {
                    "fields" -> ColorFieldsCard(
                        selectedColor = selectedColor,
                        onColorChange = onColorChange,
                        compact = inputFieldsFirst,
                        revealFocus = inputFieldsFirst
                    )

                    else -> ColorInfoHero(selectedColor = selectedColor)
                }
            }
        }

        DeveloperCodeSnippetRow(selectedColor = selectedColor)
        WcagContrastCard(selectedColor = selectedColor)
    }
}

@Composable
private fun ColorInfoHero(selectedColor: Color) {
    val hexText = remember(selectedColor) {
        ColorSpaceConverter.formatHexWithAlpha(selectedColor)
    }
    val parsedName = remember(selectedColor) {
        if (selectedColor.alpha == 0f) null else ColorNameParser.parseColorName(selectedColor)
    }
    LargeColorBlock(
        color = selectedColor,
        onClick = {
            Clipboard.copy(
                text = hexText,
                message = CoreR.string.color_copied
            )
        },
        primaryText = hexText,
        secondaryText = parsedName ?: stringResource(CoreR.string.color_transparent),
        modifier = Modifier
            .heightIn(min = 84.dp)
            .fillMaxWidth()
    )
}

@Composable
private fun ColorFieldsCard(
    selectedColor: Color,
    onColorChange: (Color) -> Unit,
    compact: Boolean,
    revealFocus: Boolean
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Thin,
        borderWidth = 0.dp,
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(if (compact) 6.dp else 10.dp)) {
            ColorInfoDisplay(
                value = selectedColor,
                onValueChange = onColorChange,
                onCopy = {
                    Clipboard.copy(
                        text = it,
                        message = CoreR.string.color_copied
                    )
                },
                revealFocus = revealFocus
            )
        }
    }
}

@Composable
private fun DeveloperCodeSnippetRow(
    selectedColor: Color
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val cssText = remember(selectedColor) { ColorSpaceConverter.formatCssRgba(selectedColor) }
        val composeText = remember(selectedColor) { ColorSpaceConverter.formatComposeColor(selectedColor) }
        val stacked = maxWidth < 360.dp

        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CodeCopyPill(label = "CSS", value = cssText, modifier = Modifier.fillMaxWidth())
                CodeCopyPill(label = "Compose", value = composeText, modifier = Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CodeCopyPill(label = "CSS", value = cssText, modifier = Modifier.weight(1f))
                CodeCopyPill(label = "Compose", value = composeText, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CodeCopyPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val shape = MaterialTheme.shapes.medium
    GlassSurface(
        onClick = {
            Clipboard.copy(
                text = value,
                message = CoreR.string.color_copied
            )
        },
        modifier = modifier,
        shape = shape,
        style = GlassStyle.Thin,
        borderWidth = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WcagContrastCard(
    selectedColor: Color
) {
    val onWhite = remember(selectedColor) {
        ColorSpaceConverter.calculateWcagContrast(selectedColor, Color.White)
    }
    val onBlack = remember(selectedColor) {
        ColorSpaceConverter.calculateWcagContrast(selectedColor, Color.Black)
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.color_tools_wcag_contrast),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WcagSampleColumn(
                    label = stringResource(R.string.color_tools_on_white),
                    sampleBg = Color.White,
                    sampleFg = selectedColor,
                    result = onWhite,
                    modifier = Modifier.weight(1f)
                )
                WcagSampleColumn(
                    label = stringResource(R.string.color_tools_on_black),
                    sampleBg = Color.Black,
                    sampleFg = selectedColor,
                    result = onBlack,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun WcagSampleColumn(
    label: String,
    sampleBg: Color,
    sampleFg: Color,
    result: WcagContrastResult,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(sampleBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Aa",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = sampleFg
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = result.formattedRatio,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WcagBadge(label = "AA", passed = result.passAaNormal)
            WcagBadge(label = "AAA", passed = result.passAaaNormal)
        }
    }
}

@Composable
private fun WcagBadge(
    label: String,
    passed: Boolean
) {
    val container = if (passed) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val content = if (passed) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }
    Text(
        text = if (passed) "$label ✓" else "$label ✕",
        style = MaterialTheme.typography.labelSmall,
        color = content,
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .background(container)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}
