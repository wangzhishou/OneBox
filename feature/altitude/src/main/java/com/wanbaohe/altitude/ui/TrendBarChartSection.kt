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

package com.wanbaohe.altitude.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.wanbaohe.altitude.domain.AltitudeUnit
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

/**
 * 海拔变化趋势面积曲线（平滑 Bézier + 主题渐变 + 区间数值标尺）
 */
@Composable
internal fun TrendBarChartSection(
    points: List<Float>,
    modifier: Modifier = Modifier,
    unit: AltitudeUnit = AltitudeUnit.METERS,
) {
    if (points.size < 2) return

    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val minVal = remember(points) { points.min() }
    val maxVal = remember(points) { points.max() }
    val range = remember(minVal, maxVal) { (maxVal - minVal).coerceAtLeast(1f) }
    val sampleData = remember(points) {
        if (points.size <= 32) points
        else {
            val step = (points.size - 1).toFloat() / 31f
            List(32) { i -> points[(i * step).toInt().coerceIn(points.indices)] }
        }
    }
    val rangeLabel = remember(minVal, maxVal, unit) {
        "%.0f–%.0f %s".format(unit.fromMeters(minVal), unit.fromMeters(maxVal), unit.suffix)
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = ThemeCorners(28.dp),
        style = GlassStyle.Regular,
        containerAlpha = 0.42f,
        borderWidth = 0.dp,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(CoreR.string.altitude_trend),
                    style = MaterialTheme.typography.labelMedium,
                    color = onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = rangeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = onSurfaceVariant,
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                val count = sampleData.size
                if (count < 2) return@Canvas
                val vPad = 6.dp.toPx()
                val usableH = (size.height - vPad * 2).coerceAtLeast(1f)
                val stepX = size.width / (count - 1).toFloat()

                val coords = List(count) { i ->
                    val norm = ((sampleData[i] - minVal) / range).coerceIn(0f, 1f)
                    Offset(
                        x = i * stepX,
                        y = vPad + (1f - norm) * usableH,
                    )
                }

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until count) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val midX = (prev.x + curr.x) * 0.5f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }

                val areaPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, size.height)
                    lineTo(coords.first().x, size.height)
                    close()
                }

                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(primary.copy(alpha = 0.22f), primary.copy(alpha = 0.0f)),
                    ),
                )

                drawPath(
                    path = linePath,
                    brush = Brush.horizontalGradient(listOf(primary, tertiary)),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                val last = coords.last()
                drawCircle(color = primary.copy(alpha = 0.20f), radius = 6.5.dp.toPx(), center = last)
                drawCircle(color = primary, radius = 3.dp.toPx(), center = last)
            }
        }
    }
}
