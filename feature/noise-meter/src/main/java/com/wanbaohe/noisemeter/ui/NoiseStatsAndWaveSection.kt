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

package com.wanbaohe.noisemeter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWarning
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.noisemeter.component.NoiseMeterUiState
import com.shifenmiao.core.R as CoreR

/**
 * 本次测量三格核心统计卡（最低 / 平均 / 峰值）。
 */
@Composable
internal fun NoiseSessionMetricsRow(
    state: NoiseMeterUiState,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val unit = state.settings.weightingMode.unitLabel
    val peakExceeded = (state.maxDb ?: 0f) >= state.settings.alertThresholdDb

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MetricTile(
            label = stringResource(CoreR.string.noise_meter_metric_min),
            value = formatDbOneDecimal(state.minDb),
            unit = unit,
            valueColor = colorScheme.onTertiaryContainer,
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            label = stringResource(CoreR.string.noise_meter_metric_avg),
            value = formatDbOneDecimal(state.avgDb),
            unit = unit,
            valueColor = colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            label = stringResource(CoreR.string.noise_meter_metric_peak),
            value = formatDbOneDecimal(state.maxDb),
            unit = unit,
            valueColor = if (peakExceeded) colorScheme.error else colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    unit: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        shape = ThemeCorners(18.dp),
        style = GlassStyle.Regular,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = valueColor,
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }
    }
}

/**
 * 60 秒实时滚动柱状声波卡片 + 超标警戒虚线与累计超标提示。
 */
@Composable
internal fun NoiseRealtimeWaveCard(
    bars: List<Float>,
    thresholdDb: Float,
    exceedSeconds: Int,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val normalBarColor = colorScheme.primary
    val exceedBarColor = colorScheme.error
    val gridColor = colorScheme.onSurfaceVariant.copy(alpha = 0.16f)
    val placeholderColor = colorScheme.surfaceContainerHighest

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = ThemeCorners(20.dp),
        style = GlassStyle.Regular,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(CoreR.string.noise_meter_wave_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                )
                if (exceedSeconds > 0) {
                    GlassSurface(
                        shape = ThemeCorners(50),
                        style = GlassStyle.Thin,
                        color = colorScheme.errorContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineWarning,
                                contentDescription = null,
                                tint = colorScheme.onErrorContainer,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = stringResource(
                                    CoreR.string.noise_meter_exceed_duration,
                                    formatDurationMmSs(exceedSeconds),
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colorScheme.onErrorContainer,
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(
                            CoreR.string.noise_meter_alert_line_label,
                            thresholdDb.toInt(),
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            NoiseWaveBarChart(
                bars = bars,
                thresholdDb = thresholdDb,
                normalBarColor = normalBarColor,
                exceedBarColor = exceedBarColor,
                gridColor = gridColor,
                placeholderColor = placeholderColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(CoreR.string.noise_meter_wave_axis_start),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(CoreR.string.noise_meter_wave_axis_now),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * 可复用的分贝柱状图 Canvas（同时用于主屏实时 60 秒流、历史卡片与报告卡片）。
 */
@Composable
internal fun NoiseWaveBarChart(
    bars: List<Float>,
    thresholdDb: Float,
    normalBarColor: Color,
    exceedBarColor: Color,
    gridColor: Color,
    placeholderColor: Color,
    modifier: Modifier = Modifier,
    slotCount: Int = 60,
    showThresholdLine: Boolean = true,
) {
    Canvas(modifier = modifier) {
        val chartHeight = size.height
        val chartWidth = size.width
        if (chartWidth <= 0f || chartHeight <= 0f) return@Canvas

        // 参考水平线（30 / 60 / 90 dB）
        for (refDb in listOf(30f, 60f, 90f)) {
            val y = chartHeight * (1f - (refDb / 120f))
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(chartWidth, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        // 柱状条（右对齐，最新采样在最右侧，模拟向左滚动）
        val slots = slotCount.coerceAtLeast(1)
        val gap = (chartWidth / slots * 0.34f).coerceIn(1.2.dp.toPx(), 4.dp.toPx())
        val barWidth = ((chartWidth - gap * (slots - 1)) / slots).coerceAtLeast(1.5.dp.toPx())
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        val visible = if (bars.size > slots) bars.takeLast(slots) else bars
        val startIndex = slots - visible.size

        for (i in 0 until slots) {
            val x = i * (barWidth + gap)
            val dataIdx = i - startIndex
            if (dataIdx < 0) {
                val stubH = 4.dp.toPx()
                drawRoundRect(
                    color = placeholderColor,
                    topLeft = Offset(x, chartHeight - stubH),
                    size = Size(barWidth, stubH),
                    cornerRadius = corner,
                )
            } else {
                val db = visible[dataIdx].coerceIn(0f, 120f)
                val barH = (chartHeight * (db / 120f)).coerceAtLeast(4.dp.toPx())
                val color = if (db >= thresholdDb) exceedBarColor else normalBarColor
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, chartHeight - barH),
                    size = Size(barWidth, barH),
                    cornerRadius = corner,
                )
            }
        }

        // 警戒阈值虚线
        if (showThresholdLine) {
            val thresholdY = chartHeight * (1f - (thresholdDb.coerceIn(0f, 120f) / 120f))
            drawLine(
                color = exceedBarColor.copy(alpha = 0.72f),
                start = Offset(0f, thresholdY),
                end = Offset(chartWidth, thresholdY),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
            )
        }
    }
}
