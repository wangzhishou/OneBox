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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

data class DonutChartSlice(
    val value: Float,
    val color: Color,
    val label: String = ""
)

@Composable
fun DonutExpenseChart(
    slices: List<DonutChartSlice>,
    modifier: Modifier = Modifier,
    chartSize: Dp = 180.dp,
    strokeWidth: Dp = 24.dp,
    centerText: String = "",
    centerLabel: String = "",
    sliceGapDegrees: Float = 2.5f,
    selectedIndex: Int? = null,
    onSliceSelected: ((Int?) -> Unit)? = null,
) {
    val total = slices.sumOf { it.value.toDouble() }.toFloat().takeIf { it > 0f } ?: 1f
    val hasSelection = selectedIndex != null && selectedIndex in slices.indices
    val nonZeroCount = slices.count { it.value > 0f }
    val effectiveGap = if (nonZeroCount > 1) sliceGapDegrees.coerceIn(0f, 6f) else 0f

    val tapModifier = if (onSliceSelected != null && slices.isNotEmpty()) {
        Modifier.pointerInput(slices, total, strokeWidth, selectedIndex) {
            detectTapGestures { offset ->
                val center = Offset(size.width / 2f, size.height / 2f)
                val dx = offset.x - center.x
                val dy = offset.y - center.y
                val dist = hypot(dx, dy)
                val outerRadius = min(size.width, size.height) / 2f
                val innerRadius = (outerRadius - strokeWidth.toPx() * 1.45f).coerceAtLeast(0f)
                if (dist in innerRadius..outerRadius) {
                    var angle = (atan2(dy, dx) * 180f / PI.toFloat()) + 90f
                    if (angle < 0f) angle += 360f
                    var acc = 0f
                    var hitIndex: Int? = null
                    slices.forEachIndexed { index, slice ->
                        val sweep = (slice.value.coerceAtLeast(0f) / total) * 360f
                        if (angle in acc..(acc + sweep) && slice.value > 0f) {
                            hitIndex = index
                        }
                        acc += sweep
                    }
                    onSliceSelected(if (hitIndex == selectedIndex) null else hitIndex)
                } else {
                    onSliceSelected(null)
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(chartSize)
            .then(tapModifier),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseStrokePx = strokeWidth.toPx()
            val expandOffsetPx = if (hasSelection) 4.dp.toPx() else 0f
            val inset = baseStrokePx / 2f + expandOffsetPx + 2.dp.toPx()
            val arcSize = (size.minDimension - inset * 2f).coerceAtLeast(1f)
            val baseTopLeft = Offset(
                x = (size.width - arcSize) / 2f,
                y = (size.height - arcSize) / 2f
            )

            var startAngle = -90f
            slices.forEachIndexed { index, slice ->
                val rawSweep = (slice.value.coerceAtLeast(0f) / total) * 360f
                if (rawSweep <= 0f) return@forEachIndexed

                val isSelected = hasSelection && index == selectedIndex
                val gap = effectiveGap.coerceAtMost(rawSweep * 0.45f)
                val sweep = (rawSweep - gap).coerceAtLeast(0.5f)
                val sliceStart = startAngle + gap / 2f
                val midAngleRad = ((sliceStart + sweep / 2f) * PI / 180.0)
                val shift = if (isSelected) expandOffsetPx else 0f
                val rect = Rect(
                    offset = Offset(
                        x = baseTopLeft.x + (cos(midAngleRad) * shift).toFloat(),
                        y = baseTopLeft.y + (sin(midAngleRad) * shift).toFloat(),
                    ),
                    size = Size(arcSize, arcSize)
                )
                val stroke = Stroke(
                    width = if (isSelected) baseStrokePx + 2.dp.toPx() else baseStrokePx,
                    cap = StrokeCap.Butt,
                )
                val alpha = if (hasSelection && !isSelected) 0.38f else 1f

                drawArc(
                    color = slice.color.copy(alpha = slice.color.alpha * alpha),
                    startAngle = sliceStart,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = stroke,
                    topLeft = rect.topLeft,
                    size = rect.size
                )
                startAngle += rawSweep
            }
        }

        if (centerText.isNotBlank() || centerLabel.isNotBlank()) {
            Column(
                modifier = Modifier.padding(horizontal = strokeWidth + 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (centerLabel.isNotBlank()) {
                    Text(
                        text = centerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (centerText.isNotBlank()) {
                    Text(
                        text = centerText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
