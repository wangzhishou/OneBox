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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smarttoolfactory.colordetector.parser.ColorNameParser
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.wanbaohe.colortools.R
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.colortools.domain.WcagContrastResult
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.color_picker.LargeColorBlock
import com.wanbaohe.core.ui.widget.enhanced.hapticsClickable
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.glass.glassThin

@Composable
internal fun ColorInfo(
    selectedColor: Color,
    onColorChange: (Color) -> Unit,
) {
    val hexText = remember(selectedColor) {
        ColorSpaceConverter.formatHexWithAlpha(selectedColor)
    }
    val parsedName = remember(selectedColor) {
        if (selectedColor.alpha == 0f) null else ColorNameParser.parseColorName(selectedColor)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                .heightIn(min = 80.dp)
                .fillMaxWidth()
        )
        ColorInfoDisplay(
            value = selectedColor,
            onValueChange = onColorChange,
            onCopy = {
                Clipboard.copy(
                    text = it,
                    message = CoreR.string.color_copied
                )
            }
        )
        DeveloperCodeSnippetRow(selectedColor = selectedColor)
        WcagContrastCard(selectedColor = selectedColor)
    }
}

@Composable
private fun DeveloperCodeSnippetRow(
    selectedColor: Color
) {
    val cssText = remember(selectedColor) { ColorSpaceConverter.formatCssRgba(selectedColor) }
    val composeText = remember(selectedColor) { ColorSpaceConverter.formatComposeColor(selectedColor) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CodeCopyPill(
            label = "CSS",
            value = cssText,
            modifier = Modifier.weight(1f)
        )
        CodeCopyPill(
            label = "Compose",
            value = composeText,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CodeCopyPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = modifier
            .clip(shape)
            .glassThin(shape = shape)
            .hapticsClickable {
                Clipboard.copy(
                    text = value,
                    message = CoreR.string.color_copied
                )
            }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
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
    val shape = MaterialTheme.shapes.medium

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .glassRegular(shape = shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.color_tools_wcag_contrast),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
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
                text = "$label · ${result.formattedRatio}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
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
