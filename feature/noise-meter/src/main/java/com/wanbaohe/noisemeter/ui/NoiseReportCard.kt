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

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGraphicEq
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.core.ui.utils.capturable.capturable
import com.wanbaohe.core.ui.utils.capturable.rememberCaptureController
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.noisemeter.domain.NoiseMeterRecord
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.shifenmiao.core.R as CoreR

private val reportDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
}

/**
 * 噪音检测报告预览、保存相册与系统分享底部弹窗。
 * 使用 capturable 渲染高清晰度检测卡片，确保导出图完整包含时间、极值、波形与评级。
 */
@Composable
internal fun NoiseReportPreviewSheet(
    record: NoiseMeterRecord?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSaveImage: (Bitmap) -> Unit,
    onShareImage: (Bitmap) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    EnhancedModalBottomSheet(
        visible = record != null,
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
                Text(
                    text = stringResource(CoreR.string.noise_meter_report_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
        },
        sheetContent = {
            record ?: return@EnhancedModalBottomSheet
            val captureController = rememberCaptureController()
            val scope = rememberCoroutineScope()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 可截取为 PNG 报告图的独立卡片区域（不透明底色防止导出黑底/透明底）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .capturable(captureController)
                        .background(colorScheme.surface)
                        .padding(10.dp),
                ) {
                    NoiseReportCardContent(record = record)
                }

                // 底部操作按钮：保存相册 + 分享图片
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassTonalButton(
                        onClick = {
                            scope.launch {
                                onSaveImage(captureController.bitmap())
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(CoreR.string.noise_meter_report_save_image),
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    GlassButton(
                        onClick = {
                            scope.launch {
                                onShareImage(captureController.bitmap())
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineShare,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(CoreR.string.noise_meter_report_share_image),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun NoiseReportCardContent(record: NoiseMeterRecord) {
    val colorScheme = MaterialTheme.colorScheme
    val band = record.levelBand
    val visual = band.visualColors(colorScheme)
    val unit = record.weightingMode.unitLabel
    val timeText = remember(record.recordedAt) {
        reportDateFormatter.get()?.format(Date(record.recordedAt)).orEmpty()
    }

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(22.dp),
        style = GlassStyle.None,
        color = colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 报告卡头部：标题 + 时间 + 场景标签
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineGraphicEq,
                        contentDescription = null,
                        tint = visual.accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(CoreR.string.noise_meter_report_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (record.sceneTag.isNotBlank()) {
                    GlassSurface(
                        shape = ThemeCorners(50),
                        style = GlassStyle.None,
                        color = colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = record.sceneTag,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // 核心均分贝 + 评级胶囊
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = ThemeCorners(18.dp),
                style = GlassStyle.None,
                color = visual.containerColor,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(CoreR.string.noise_meter_metric_avg),
                            style = MaterialTheme.typography.labelMedium,
                            color = visual.contentColor.copy(alpha = 0.8f),
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = formatDbOneDecimal(record.avgDb),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = visual.contentColor,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = unit,
                                style = MaterialTheme.typography.titleSmall,
                                color = visual.contentColor.copy(alpha = 0.85f),
                                modifier = Modifier.padding(bottom = 7.dp),
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(band.statusLabelRes()),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = visual.contentColor,
                        )
                        Text(
                            text = stringResource(band.titleRes()),
                            style = MaterialTheme.typography.bodySmall,
                            color = visual.contentColor.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            // 关键四项指标（最低 / 峰值 / 时长 / 超标时长）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReportStatBox(
                    label = stringResource(CoreR.string.noise_meter_metric_min),
                    value = "${formatDbOneDecimal(record.minDb)} $unit",
                    modifier = Modifier.weight(1f),
                )
                ReportStatBox(
                    label = stringResource(CoreR.string.noise_meter_metric_peak),
                    value = "${formatDbOneDecimal(record.maxDb)} $unit",
                    highlightError = record.maxDb >= record.thresholdDb,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReportStatBox(
                    label = stringResource(CoreR.string.noise_meter_report_duration),
                    value = formatDurationMmSs(record.durationSeconds),
                    modifier = Modifier.weight(1f),
                )
                ReportStatBox(
                    label = stringResource(
                        CoreR.string.noise_meter_report_exceed_label,
                        record.thresholdDb.toInt(),
                    ),
                    value = formatDurationMmSs(record.exceedSeconds),
                    highlightError = record.exceedSeconds > 0,
                    modifier = Modifier.weight(1f),
                )
            }

            // 波形趋势回放
            if (record.samples.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(CoreR.string.noise_meter_report_wave_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                    NoiseWaveBarChart(
                        bars = record.samples,
                        thresholdDb = record.thresholdDb,
                        normalBarColor = colorScheme.primary,
                        exceedBarColor = colorScheme.error,
                        gridColor = colorScheme.onSurfaceVariant.copy(alpha = 0.16f),
                        placeholderColor = colorScheme.surfaceContainerHighest,
                        slotCount = record.samples.size.coerceIn(16, 60),
                        showThresholdLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(86.dp),
                    )
                }
            }

            if (record.note.isNotBlank()) {
                Text(
                    text = record.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            // 底部轻量水印
            Text(
                text = stringResource(CoreR.string.noise_meter_report_footer),
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
private fun ReportStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlightError: Boolean = false,
) {
    val colorScheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = modifier,
        shape = ThemeCorners(14.dp),
        style = GlassStyle.None,
        color = colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = if (highlightError) colorScheme.error else colorScheme.onSurface,
            )
        }
    }
}
