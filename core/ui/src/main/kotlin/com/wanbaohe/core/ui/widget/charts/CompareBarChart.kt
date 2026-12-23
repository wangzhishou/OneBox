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

package com.wanbaohe.core.ui.widget.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class BarChartEntry(
    val label: String,
    val value: Float,
)

@Composable
fun CompareBarChart(
    entries: List<BarChartEntry>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 180.dp,
    barColor: Color,
    showAverageLine: Boolean = true,
    maxLabels: Int = 7,
) {
    val max = remember(entries) {
        entries.maxOfOrNull { it.value }?.takeIf { it > 0f } ?: 1f
    }
    val average = remember(entries) {
        val nonZero = entries.filter { it.value > 0f }
        if (nonZero.size >= 3) nonZero.map { it.value }.average().toFloat() else 0f
    }
    val axisColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    val labelIndices = remember(entries.size, maxLabels) {
        if (entries.size <= maxLabels) {
            entries.indices.toSet()
        } else {
            val step = (entries.size - 1).toFloat() / (maxLabels - 1).coerceAtLeast(1)
            (0 until maxLabels).map { i -> (i * step).toInt().coerceIn(0, entries.lastIndex) }.toSet()
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
        ) {
            val count = entries.size.coerceAtLeast(1)
            val widthPerItem = size.width / count
            val barWidth = (widthPerItem * 0.56f).coerceAtMost(28.dp.toPx()).coerceAtLeast(2.dp.toPx())
            val bottom = size.height
            val usableHeight = size.height * 0.88f

            drawLine(
                color = axisColor,
                start = Offset(0f, bottom),
                end = Offset(size.width, bottom),
                strokeWidth = 1.dp.toPx()
            )

            if (showAverageLine && average > 0f) {
                val avgY = bottom - (average / max) * usableHeight
                drawLine(
                    color = barColor.copy(alpha = 0.35f),
                    start = Offset(0f, avgY),
                    end = Offset(size.width, avgY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect,
                )
            }

            entries.forEachIndexed { index, entry ->
                if (entry.value <= 0f) return@forEachIndexed
                val xCenter = widthPerItem * (index + 0.5f)
                val barHeight = ((entry.value / max) * usableHeight).coerceAtLeast(3.dp.toPx())
                val isPeak = entry.value == max
                val radius = (barWidth / 2f).coerceAtMost(6.dp.toPx()).coerceAtMost(barHeight / 2f)

                drawRoundRect(
                    color = if (isPeak) barColor else barColor.copy(alpha = 0.65f),
                    topLeft = Offset(xCenter - barWidth / 2f, bottom - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(radius, radius),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            entries.forEachIndexed { index, entry ->
                if (index in labelIndices) {
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
