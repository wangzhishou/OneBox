/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.core.ui.widget.enhanced.hapticsClickable

@Composable
internal fun ColorSwatchGrid(
    colors: List<Color>,
    roleLabels: List<String>,
    onColorClick: (Color, Int) -> Unit,
    onCopyColor: (Color) -> Unit,
    modifier: Modifier = Modifier,
    playCustomSound: Boolean = false,
    highlightedIndex: Int? = null
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val spacing = 8.dp
        val preferredColumns = when {
            maxWidth < 330.dp -> 2
            maxWidth < 560.dp -> 3
            maxWidth < 780.dp -> 4
            else -> 6
        }
        val columns = if (colors.size == 4 && maxWidth < 560.dp) {
            2
        } else {
            preferredColumns.coerceAtMost(colors.size.coerceAtLeast(1))
        }
        val itemWidth = ((maxWidth - spacing * (columns - 1)) / columns.toFloat())
            .coerceAtLeast(72.dp)

        SoundEffectOnInteraction(enabled = !playCustomSound) {
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(spacing)
                    rowGap(spacing)
                }
            ) {
                colors.forEachIndexed { index, color ->
                    ColorSwatchCard(
                        color = color,
                        roleLabel = roleLabels.getOrElse(index) { "" },
                        highlighted = highlightedIndex == index,
                        onClick = { onColorClick(color, index) },
                        onCopy = { onCopyColor(color) },
                        modifier = Modifier.width(itemWidth)
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchCard(
    color: Color,
    roleLabel: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    val swatchColor = remember(color) { color.copy(alpha = 1f) }
    val contentColor = remember(swatchColor) {
        val blackRatio = ColorSpaceConverter.calculateWcagContrast(Color.Black, swatchColor).ratio
        val whiteRatio = ColorSpaceConverter.calculateWcagContrast(Color.White, swatchColor).ratio
        if (blackRatio >= whiteRatio) Color.Black else Color.White
    }
    val hex = remember(color) { ColorSpaceConverter.formatHexWithAlpha(color) }

    Column(
        modifier = modifier
            .heightIn(min = 108.dp)
            .clip(shape)
            .background(swatchColor)
            .hapticsClickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = roleLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .hapticsClickable(onClick = onCopy),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineCopy,
                    contentDescription = stringResource(CoreR.string.copy),
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = hex,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (highlighted) {
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .heightIn(min = 3.dp)
                        .clip(CircleShape)
                        .background(contentColor)
                )
            }
        }
    }
}
