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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWarning
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.noisemeter.component.NoiseMeterUiState
import com.wanbaohe.noisemeter.domain.NoiseLevelBand
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.shifenmiao.core.R as CoreR

/**
 * 实时半圆声压仪表盘卡片。
 *
 * - 0–120 dB 分段柔色圆弧 + 阻尼指针（Spring 动画跟手不抖动）+ 警戒阈值标记点；
 * - 中央超大等宽数字（fontFeatureSettings = "tnum"）防跳动；
 * - 下方实时联动场景胶囊；未授权时直接在卡片内呈现待机态与一键授权入口。
 */
@Composable
internal fun NoiseGaugeCard(
    state: NoiseMeterUiState,
    isPermanentlyDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val band = state.currentBand
    val bandVisual = band.visualColors(colorScheme)

    val animatedDb by animateFloatAsState(
        targetValue = (state.currentDb ?: 0f).coerceIn(0f, 120f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "noise_gauge_db",
    )
    val animatedAccent by animateColorAsState(
        targetValue = if (state.currentDb == null) colorScheme.onSurfaceVariant else bandVisual.accentColor,
        animationSpec = tween(durationMillis = 260),
        label = "noise_gauge_accent",
    )
    val animatedCapsuleContainer by animateColorAsState(
        targetValue = if (state.currentDb == null) colorScheme.surfaceContainerHigh else bandVisual.containerColor,
        animationSpec = tween(durationMillis = 260),
        label = "noise_capsule_bg",
    )
    val animatedCapsuleContent by animateColorAsState(
        targetValue = if (state.currentDb == null) colorScheme.onSurfaceVariant else bandVisual.contentColor,
        animationSpec = tween(durationMillis = 260),
        label = "noise_capsule_fg",
    )

    val calmColor = colorScheme.tertiary
    val moderateColor = colorScheme.primary
    val noisyColor = lerp(colorScheme.secondary, colorScheme.error, 0.45f)
    val dangerColor = colorScheme.error
    val tickColor = colorScheme.onSurfaceVariant
    val trackColor = colorScheme.surfaceContainerHighest

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = ThemeCorners(24.dp),
        style = GlassStyle.Regular,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 顶部轻量状态行：左侧计权+校准微标，右侧已测时长
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassSurface(
                        shape = ThemeCorners(50),
                        style = GlassStyle.Thin,
                        color = colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = state.settings.weightingMode.unitLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (state.settings.calibrationOffsetDb != 0f) {
                        val calText = String.format(
                            Locale.US,
                            "%+.1f dB",
                            state.settings.calibrationOffsetDb,
                        )
                        GlassSurface(
                            shape = ThemeCorners(50),
                            style = GlassStyle.Thin,
                            color = colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = calText,
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Text(
                    text = if (state.isPaused && state.permissionGranted) {
                        stringResource(CoreR.string.noise_meter_status_paused)
                    } else if (state.durationSeconds > 0) {
                        stringResource(
                            CoreR.string.noise_meter_elapsed_short,
                            formatDurationMmSs(state.durationSeconds),
                        )
                    } else {
                        stringResource(
                            CoreR.string.noise_meter_threshold_short,
                            state.settings.alertThresholdDb.toInt(),
                        )
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 半圆仪表盘画布
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(166.dp),
                ) {
                    val strokePx = 14.dp.toPx()
                    val padding = strokePx + 10.dp.toPx()
                    val radius = minOf(
                        (size.width - padding * 2f) / 2f,
                        size.height - padding,
                    ).coerceAtLeast(48f)

                    val center = Offset(size.width / 2f, size.height - 14.dp.toPx())
                    val arcTopLeft = Offset(center.x - radius, center.y - radius)
                    val arcSize = Size(radius * 2f, radius * 2f)

                    // 背景全弧轨道
                    drawArc(
                        color = trackColor,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )

                    // 4 段柔和色阶圆弧（0-45 / 45-70 / 70-85 / 85-120）
                    val segments = listOf(
                        Triple(0f, 45f, calmColor),
                        Triple(45f, 70f, moderateColor),
                        Triple(70f, 85f, noisyColor),
                        Triple(85f, 120f, dangerColor),
                    )
                    for ((startDb, endDb, segColor) in segments) {
                        val startAngle = 180f + (startDb / 120f) * 180f
                        val sweep = ((endDb - startDb) / 120f) * 180f
                        drawArc(
                            color = segColor.copy(alpha = 0.28f),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Butt),
                        )
                    }

                    // 实时活跃填充弧
                    val activeSweep = (animatedDb / 120f).coerceIn(0f, 1f) * 180f
                    if (activeSweep > 0.5f && state.currentDb != null) {
                        drawArc(
                            color = animatedAccent,
                            startAngle = 180f,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }

                    // 刻度线（每 10 dB 一格，每 30 dB 加长）
                    for (dbMark in 0..120 step 10) {
                        val angleRad = PI + (dbMark / 120.0) * PI
                        val isMajor = dbMark % 30 == 0
                        val innerR = radius - strokePx * 0.85f - (if (isMajor) 10.dp.toPx() else 5.dp.toPx())
                        val outerR = radius - strokePx * 0.85f
                        val start = Offset(
                            center.x + (cos(angleRad) * innerR).toFloat(),
                            center.y + (sin(angleRad) * innerR).toFloat(),
                        )
                        val end = Offset(
                            center.x + (cos(angleRad) * outerR).toFloat(),
                            center.y + (sin(angleRad) * outerR).toFloat(),
                        )
                        drawLine(
                            color = tickColor.copy(alpha = if (isMajor) 0.55f else 0.26f),
                            start = start,
                            end = end,
                            strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    // 警戒阈值标记点
                    val thresholdAngleRad = PI + (state.settings.alertThresholdDb.coerceIn(0f, 120f) / 120.0) * PI
                    val markerPos = Offset(
                        center.x + (cos(thresholdAngleRad) * radius).toFloat(),
                        center.y + (sin(thresholdAngleRad) * radius).toFloat(),
                    )
                    drawCircle(
                        color = dangerColor,
                        radius = 4.dp.toPx(),
                        center = markerPos,
                    )

                    // 阻尼指针
                    val pointerAngleRad = PI + (animatedDb / 120.0) * PI
                    val pointerLen = radius - strokePx * 1.15f
                    val pointerTip = Offset(
                        center.x + (cos(pointerAngleRad) * pointerLen).toFloat(),
                        center.y + (sin(pointerAngleRad) * pointerLen).toFloat(),
                    )
                    drawLine(
                        color = animatedAccent,
                        start = center,
                        end = pointerTip,
                        strokeWidth = 3.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = animatedAccent,
                        radius = 7.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = colorScheme.surface,
                        radius = 3.dp.toPx(),
                        center = center,
                    )
                }

                // 弧底左右两端 0 / 120 刻度字
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "0",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "120",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 中央超大等宽分贝读数
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = formatDbOneDecimal(if (state.currentDb != null) animatedDb else null),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = animatedAccent,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = state.settings.weightingMode.unitLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 权限未授予 / 异常 / 正常状态胶囊
            if (!state.permissionGranted) {
                Text(
                    text = if (isPermanentlyDenied) {
                        stringResource(CoreR.string.noise_meter_permission_denied_desc)
                    } else {
                        stringResource(CoreR.string.noise_meter_permission_idle_desc)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                GlassButton(
                    onClick = if (isPermanentlyDenied) onOpenAppSettings else onRequestPermission,
                    color = colorScheme.primaryContainer,
                    contentColor = colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineMic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isPermanentlyDenied) {
                                CoreR.string.noise_meter_open_settings
                            } else {
                                CoreR.string.noise_meter_start_with_permission
                            }
                        ),
                        fontWeight = FontWeight.Medium,
                    )
                }
            } else if (state.micError != null) {
                GlassSurface(
                    shape = ThemeCorners(50),
                    style = GlassStyle.Medium,
                    color = colorScheme.errorContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineWarning,
                            contentDescription = null,
                            tint = colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = state.micError,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onErrorContainer,
                        )
                    }
                }
            } else {
                // 正常态：动态环境状态 + 类比场景胶囊
                val statusText = if (state.currentDb == null) {
                    stringResource(CoreR.string.noise_meter_waiting_signal)
                } else {
                    stringResource(
                        CoreR.string.noise_meter_status_capsule,
                        stringResource(band.statusLabelRes()),
                        stringResource(band.titleRes()),
                    )
                }
                GlassSurface(
                    shape = ThemeCorners(50),
                    style = GlassStyle.Medium,
                    color = animatedCapsuleContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (state.isExceedingThreshold) {
                                Icons.Outlined.LineWarning
                            } else {
                                band.icon()
                            },
                            contentDescription = null,
                            tint = animatedCapsuleContent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = animatedCapsuleContent,
                        )
                    }
                }
            }
        }
    }
}
