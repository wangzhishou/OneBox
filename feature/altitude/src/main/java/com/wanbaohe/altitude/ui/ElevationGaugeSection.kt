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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.ArrowUpward
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDownward
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGpsFixed
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocationOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinus
import com.wanbaohe.altitude.component.AltitudeUiState
import com.wanbaohe.altitude.domain.AltitudeSource
import com.wanbaohe.altitude.domain.AltitudeUnit
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin

private const val DIAL_START_ANGLE = 144f
private const val DIAL_SWEEP_ANGLE = 252f

/**
 * 沉浸式海拔 Hero 仪表：
 * - 精密发丝刻度环（60 格细分 + 主刻度）悬浮于大气天空之上，无笨重粗弧与灰底徽章
 * - 数字与单位同基线排布，收窄数字动画重组范围
 * - 支持点击表盘切换 m / ft，兼容历史详情弹窗的卡片模式
 */
@Composable
internal fun ElevationGaugeSection(
    state: AltitudeUiState,
    modifier: Modifier = Modifier,
    frameless: Boolean = false,
    onToggleUnit: (() -> Unit)? = null,
    onRequestLocation: (() -> Unit)? = null,
    locationAccessPermanentlyDenied: Boolean = false,
    dialSize: Dp = 228.dp,
) {
    val content: @Composable () -> Unit = {
        ElevationHeroContent(
            state = state,
            onToggleUnit = onToggleUnit,
            onRequestLocation = onRequestLocation,
            locationAccessPermanentlyDenied = locationAccessPermanentlyDenied,
            dialSize = dialSize,
        )
    }

    if (frameless) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    } else {
        GlassCard(
            modifier = modifier.fillMaxWidth(),
            shape = ThemeCorners(28.dp),
            style = GlassStyle.Regular,
            containerAlpha = 0.42f,
            borderWidth = 0.dp,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
    }
}

@Composable
private fun ElevationHeroContent(
    state: AltitudeUiState,
    onToggleUnit: (() -> Unit)?,
    onRequestLocation: (() -> Unit)?,
    locationAccessPermanentlyDenied: Boolean,
    dialSize: Dp,
) {
    val colorScheme = MaterialTheme.colorScheme
    val safeAltitudeMeters = state.currentAltitudeMeters?.takeIf { it.isFinite() }

    val clampedAltitude = (safeAltitudeMeters ?: 0f).coerceAtLeast(0f)
    val targetProgress = remember(clampedAltitude) {
        (ln(clampedAltitude + 1f) / ln(9001f)).let {
            if (it.isFinite()) it.coerceIn(0f, 1f) else 0f
        }
    }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 900),
        label = "gauge_progress",
    )

    val cityName = state.cityInfo?.let { runCatching { it.name }.getOrNull().orEmpty() }.orEmpty()
    val regionName = state.cityInfo?.let {
        val adm1 = runCatching { it.adm1 }.getOrNull().orEmpty()
        val adm2 = runCatching { it.adm2 }.getOrNull().orEmpty()
        when {
            adm2.isNotBlank() && adm2 != cityName -> adm2
            adm1.isNotBlank() && adm1 != cityName -> adm1
            else -> ""
        }
    }.orEmpty()

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (cityName.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineLocationOn,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (regionName.isNotBlank()) "$cityName · $regionName" else cityName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        val dialClickModifier = if (onToggleUnit != null) {
            Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleUnit,
            )
        } else {
            Modifier
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(dialSize)
                .then(dialClickModifier),
        ) {
            PrecisionAltitudeDial(
                progress = progress,
                hasValue = safeAltitudeMeters != null,
                modifier = Modifier.fillMaxSize(),
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 34.dp),
            ) {
                Text(
                    text = stringResource(CoreR.string.altitude_elevation).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.sp,
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        AnimatedAltitudeNumber(
                            targetMeters = safeAltitudeMeters,
                            unit = state.unit,
                            modifier = Modifier.widthIn(max = 142.dp),
                        )
                        if (safeAltitudeMeters != null) {
                            Text(
                                text = state.unit.suffix,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                TrendInlineBadge(trendBadge = state.trendBadge)
            }

            if (state.altitudeSource != null) {
                val sourceText = when (state.altitudeSource) {
                    AltitudeSource.GPS -> stringResource(CoreR.string.altitude_source_gps)
                    AltitudeSource.BAROMETER -> stringResource(CoreR.string.altitude_source_barometer)
                }
                val sourceLine = remember(sourceText, state.accuracyMeters) {
                    val acc = (state.accuracyMeters * 10f).roundToInt() / 10f
                    "$sourceText · ±$acc m"
                }
                Text(
                    text = sourceLine,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp),
                )
            }
        }

        if (onRequestLocation != null && !state.locationPermissionGranted) {
            Spacer(Modifier.height(14.dp))
            GlassTonalButton(
                onClick = onRequestLocation,
                borderWidth = 0.dp,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineGpsFixed,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (locationAccessPermanentlyDenied) {
                            CoreR.string.altitude_open_settings
                        } else {
                            CoreR.string.altitude_grant_permission
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun PrecisionAltitudeDial(
    progress: Float,
    hasValue: Boolean,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surface

    Canvas(modifier = modifier) {
        val ringRadius = size.minDimension / 2f - 7.dp.toPx()
        val center = Offset(size.width / 2f, size.height / 2f)
        val ringTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
        val ringSize = Size(ringRadius * 2f, ringRadius * 2f)

        // 顶部基准三角（12 点方向的仪器基准索引）
        val triTipY = center.y - ringRadius - 1.5.dp.toPx()
        val triBaseY = triTipY - 6.5.dp.toPx()
        drawPath(
            path = Path().apply {
                moveTo(center.x, triTipY)
                lineTo(center.x - 4.2.dp.toPx(), triBaseY)
                lineTo(center.x + 4.2.dp.toPx(), triBaseY)
                close()
            },
            color = primary,
        )

        // 细发线外环轨道
        drawArc(
            color = trackColor,
            startAngle = DIAL_START_ANGLE,
            sweepAngle = DIAL_SWEEP_ANGLE,
            useCenter = false,
            topLeft = ringTopLeft,
            size = ringSize,
            style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round),
        )

        // 60 格精密刻度（每 5 格长刻度），位于环内侧
        val tickCount = 60
        for (i in 0..tickCount) {
            val frac = i.toFloat() / tickCount
            val angleRad = (DIAL_START_ANGLE + DIAL_SWEEP_ANGLE * frac) * (PI / 180.0)
            val isMajor = i % 5 == 0
            val tickOuter = ringRadius - 5.dp.toPx()
            val tickInner = tickOuter - if (isMajor) 9.dp.toPx() else 4.5.dp.toPx()
            val active = hasValue && frac <= progress + 0.002f
            val startPt = Offset(
                center.x + (tickInner * cos(angleRad)).toFloat(),
                center.y + (tickInner * sin(angleRad)).toFloat(),
            )
            val endPt = Offset(
                center.x + (tickOuter * cos(angleRad)).toFloat(),
                center.y + (tickOuter * sin(angleRad)).toFloat(),
            )
            drawLine(
                color = if (active) primary else trackColor,
                start = startPt,
                end = endPt,
                strokeWidth = if (isMajor) 1.6.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // 主进度细弧 + 环心端点指针
        val activeSweep = (DIAL_SWEEP_ANGLE * progress).coerceAtLeast(if (hasValue) 2.5f else 0f)
        if (activeSweep > 0f) {
            drawArc(
                brush = Brush.linearGradient(listOf(primary, tertiary)),
                startAngle = DIAL_START_ANGLE,
                sweepAngle = activeSweep,
                useCenter = false,
                topLeft = ringTopLeft,
                size = ringSize,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )

            val markerAngle = (DIAL_START_ANGLE + activeSweep) * (PI / 180.0)
            val markerCenter = Offset(
                center.x + (ringRadius * cos(markerAngle)).toFloat(),
                center.y + (ringRadius * sin(markerAngle)).toFloat(),
            )
            drawCircle(color = primary, radius = 5.dp.toPx(), center = markerCenter)
            drawCircle(color = surfaceColor, radius = 2.dp.toPx(), center = markerCenter)
        }
    }
}

@Composable
private fun AnimatedAltitudeNumber(
    targetMeters: Float?,
    unit: AltitudeUnit,
    modifier: Modifier = Modifier,
) {
    val animatedMeters by animateFloatAsState(
        targetValue = targetMeters ?: 0f,
        animationSpec = tween(durationMillis = 800),
        label = "altitude_num_anim",
    )
    val wholeUnits = unit.fromMeters(animatedMeters).roundToInt()
    val displayValue = remember(wholeUnits, targetMeters == null) {
        if (targetMeters == null) "--" else wholeUnits.toString()
    }

    Text(
        text = displayValue,
        modifier = modifier,
        style = MaterialTheme.typography.displayLarge.copy(
            fontSize = 62.sp,
            fontWeight = FontWeight.Light,
            fontFeatureSettings = "tnum",
            letterSpacing = (-2).sp,
        ),
        color = if (targetMeters != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(
            minFontSize = 32.sp,
            maxFontSize = 62.sp,
        ),
    )
}

@Composable
private fun TrendInlineBadge(trendBadge: String) {
    val (icon, label, color) = when (trendBadge) {
        "ASCENDING" -> Triple(
            Icons.Outlined.ArrowUpward,
            stringResource(CoreR.string.altitude_ascending),
            MaterialTheme.colorScheme.primary,
        )
        "DESCENDING" -> Triple(
            Icons.Outlined.LineArrowDownward,
            stringResource(CoreR.string.altitude_descending),
            MaterialTheme.colorScheme.tertiary,
        )
        else -> Triple(
            Icons.Outlined.LineMinus,
            stringResource(CoreR.string.altitude_level),
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.Medium,
        )
    }
}
