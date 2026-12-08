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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteForever
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.noisemeter.domain.AWeightingFilter
import com.wanbaohe.noisemeter.domain.NoiseMeterRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.shifenmiao.core.R as CoreR

private val historyTimeFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat =
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
}

/**
 * 历史测量记录底部弹窗。
 * 顶部聚合展示近期对比均值/最高峰值，下方为可点击生成报告图的历史会话列表。
 */
@Composable
internal fun NoiseHistorySheet(
    visible: Boolean,
    records: List<NoiseMeterRecord>,
    onDismiss: () -> Unit,
    onOpenReport: (NoiseMeterRecord) -> Unit,
    onDeleteRecord: (Long) -> Unit,
    onClearAll: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { onDismiss() },
        dragHandle = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 10.dp)
                        .align(Alignment.CenterHorizontally)
                        .size(width = 32.dp, height = 4.dp)
                        .clip(ThemeCorners(2.dp))
                        .background(colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(CoreR.string.noise_meter_history_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (records.isNotEmpty()) {
                        TextButton(onClick = onClearAll) {
                            Text(
                                text = stringResource(CoreR.string.noise_meter_clear_all),
                                color = colorScheme.error,
                            )
                        }
                    }
                }
            }
        },
        sheetContent = {
            if (records.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineHistory,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = stringResource(CoreR.string.noise_meter_history_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val overallAvg = remember(records) {
                    AWeightingFilter.energyAverageDb(records.map { it.avgDb })
                }
                val overallPeak = remember(records) {
                    records.maxOfOrNull { it.maxDb } ?: 0f
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 540.dp)
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // 近期记录汇总对比卡（2 条及以上更有对比价值）
                    if (records.size >= 2) {
                        item(key = "summary_header", contentType = "summary") {
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = ThemeCorners(18.dp),
                                style = GlassStyle.Regular,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    SummaryStatColumn(
                                        label = stringResource(CoreR.string.noise_meter_history_count),
                                        value = "${records.size}",
                                    )
                                    SummaryStatColumn(
                                        label = stringResource(CoreR.string.noise_meter_metric_avg),
                                        value = "${formatDbOneDecimal(overallAvg)} dB",
                                    )
                                    SummaryStatColumn(
                                        label = stringResource(CoreR.string.noise_meter_metric_peak),
                                        value = "${formatDbOneDecimal(overallPeak)} dB",
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = records,
                        key = { it.id },
                        contentType = { "record" },
                    ) { record ->
                        NoiseHistoryRecordCard(
                            record = record,
                            onClick = { onOpenReport(record) },
                            onDelete = { onDeleteRecord(record.id) },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun SummaryStatColumn(
    label: String,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun NoiseHistoryRecordCard(
    record: NoiseMeterRecord,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val visual = record.levelBand.visualColors(colorScheme)
    val timeText = remember(record.recordedAt) {
        historyTimeFormatter.get()?.format(Date(record.recordedAt)).orEmpty()
    }
    val unit = record.weightingMode.unitLabel

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThemeCorners(18.dp))
            .clickable(onClick = onClick),
        shape = ThemeCorners(18.dp),
        style = GlassStyle.Regular,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassSurface(
                        shape = ThemeCorners(50),
                        style = GlassStyle.Thin,
                        color = visual.containerColor,
                    ) {
                        Text(
                            text = record.sceneTag.ifBlank {
                                stringResource(record.levelBand.statusLabelRes())
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = visual.contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Text(
                        text = "$timeText · ${formatDurationMmSs(record.durationSeconds)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colorScheme.onSurfaceVariant,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    GlassIconButton(
                        onClick = onClick,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineShare,
                            contentDescription = stringResource(CoreR.string.noise_meter_action_report),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    GlassIconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineDeleteForever,
                            contentDescription = stringResource(CoreR.string.delete),
                            tint = colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // 均值 / 最低 / 峰值 + 迷你波形
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.width(116.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = formatDbOneDecimal(record.avgDb),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = visual.accentColor,
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = unit,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    Text(
                        text = "${formatDbInt(record.minDb)}–${formatDbInt(record.maxDb)} $unit",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colorScheme.onSurfaceVariant,
                    )
                }

                if (record.samples.isNotEmpty()) {
                    NoiseWaveBarChart(
                        bars = record.samples,
                        thresholdDb = record.thresholdDb,
                        normalBarColor = colorScheme.primary,
                        exceedBarColor = colorScheme.error,
                        gridColor = colorScheme.onSurfaceVariant.copy(alpha = 0.12f),
                        placeholderColor = colorScheme.surfaceContainerHighest,
                        slotCount = record.samples.size.coerceIn(12, 40),
                        showThresholdLine = false,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                    )
                }
            }

            if (record.note.isNotBlank()) {
                Text(
                    text = record.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
