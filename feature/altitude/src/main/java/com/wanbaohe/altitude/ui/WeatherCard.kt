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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSunny
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWaterDrop
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.weather.domain.model.HourlyForecast
import com.wanbaohe.core.weather.domain.model.WeatherInfo
import com.weather.icons.QWeatherIcons
import com.weather.icons.getIconByCode

private val HourlySlotWidth = 64.dp

/**
 * 实况与逐时温度曲线一体面板（无描边厚玻璃 + 曲线与逐时列像素级对齐）
 */
@Composable
internal fun WeatherCard(
    weather: WeatherInfo,
    hourly: List<HourlyForecast> = emptyList(),
    modifier: Modifier = Modifier,
    minutelySummary: String = "",
) {
    val colorScheme = MaterialTheme.colorScheme
    val primary = colorScheme.primary

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = ThemeCorners(28.dp),
        style = GlassStyle.Regular,
        containerAlpha = 0.42f,
        borderWidth = 0.dp,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = weather.temp.ifEmpty { "--" },
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 58.sp,
                                fontWeight = FontWeight.Light,
                                fontFeatureSettings = "tnum",
                                letterSpacing = (-2).sp,
                            ),
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = "°",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Light,
                            ),
                            color = primary,
                            modifier = Modifier.padding(top = 5.dp),
                        )
                    }
                    Text(
                        text = weather.text.ifEmpty { "--" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            CoreR.string.altitude_feels_like,
                            weather.feelsLike.ifEmpty { "--" },
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Icon(
                    imageVector = weatherIcon(weather.icon),
                    contentDescription = weather.text,
                    tint = primary,
                    modifier = Modifier
                        .padding(start = 16.dp)
                        .size(54.dp),
                )
            }

            if (minutelySummary.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineWaterDrop,
                        contentDescription = null,
                        tint = colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = minutelySummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (hourly.isNotEmpty()) {
                HourlyTemperatureCurveSection(hourly = hourly)
            }
        }
    }
}

@Composable
private fun HourlyTemperatureCurveSection(hourly: List<HourlyForecast>) {
    val colorScheme = MaterialTheme.colorScheme
    val primary = colorScheme.primary
    val tertiary = colorScheme.tertiary
    val onSurface = colorScheme.onSurface
    val onSurfaceVariant = colorScheme.onSurfaceVariant

    val temps = remember(hourly) {
        hourly.map { it.temp.toFloatOrNull() ?: 0f }
    }
    val minTemp = remember(temps) { temps.minOrNull() ?: 0f }
    val maxTemp = remember(temps) { temps.maxOrNull() ?: 1f }
    val tempRange = remember(minTemp, maxTemp) { (maxTemp - minTemp).coerceAtLeast(1f) }

    val scrollState = rememberScrollState()
    val count = hourly.size
    val stripWidth = HourlySlotWidth * count
    val nowLabel = stringResource(CoreR.string.altitude_now)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(CoreR.string.altitude_hourly_forecast),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = onSurfaceVariant,
            )
            if (temps.size >= 2) {
                Text(
                    text = "${maxTemp.toInt()}° / ${minTemp.toInt()}°",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = onSurfaceVariant,
                )
            }
        }

        Column(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .padding(horizontal = 16.dp),
        ) {
            if (count >= 2) {
                Canvas(
                    modifier = Modifier
                        .width(stripWidth)
                        .height(46.dp),
                ) {
                    val slotPx = HourlySlotWidth.toPx()
                    val padY = 6.dp.toPx()
                    val usableH = (size.height - padY * 2).coerceAtLeast(1f)
                    val pts = List(count) { i ->
                        val norm = ((temps[i] - minTemp) / tempRange).coerceIn(0f, 1f)
                        Offset((i + 0.5f) * slotPx, padY + (1f - norm) * usableH)
                    }

                    val linePath = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 1 until count) {
                            val prev = pts[i - 1]
                            val curr = pts[i]
                            val midX = (prev.x + curr.x) * 0.5f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }
                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(pts.last().x, size.height)
                        lineTo(pts.first().x, size.height)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            listOf(primary.copy(alpha = 0.18f), Color.Transparent),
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

                    drawCircle(
                        color = primary.copy(alpha = 0.18f),
                        radius = 7.dp.toPx(),
                        center = pts.first(),
                    )
                    drawCircle(
                        color = primary,
                        radius = 3.dp.toPx(),
                        center = pts.first(),
                    )
                }
            }

            Row(modifier = Modifier.width(stripWidth)) {
                hourly.forEachIndexed { index, slot ->
                    val isCurrent = index == 0
                    val textColor = if (isCurrent) primary else onSurface
                    val subColor = if (isCurrent) primary else onSurfaceVariant
                    val precipRaw = slot.precipProbability.takeIf { it.isNotBlank() && it != "0" }

                    Column(
                        modifier = Modifier
                            .width(HourlySlotWidth)
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (isCurrent) nowLabel else slot.time,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = subColor,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Icon(
                            imageVector = weatherIcon(slot.icon),
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = "${slot.temp}°",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (precipRaw != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineWaterDrop,
                                        contentDescription = null,
                                        tint = tertiary,
                                        modifier = Modifier.size(10.dp),
                                    )
                                    Text(
                                        text = "$precipRaw%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = tertiary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun weatherTint(iconCode: String): Color {
    val scheme = MaterialTheme.colorScheme
    val code = iconCode.toIntOrNull() ?: return scheme.primaryContainer
    return when {
        code == 302 || code == 303 || code == 304 -> scheme.tertiaryContainer
        code in 300..399 -> scheme.secondaryContainer
        code in 400..499 -> scheme.tertiaryContainer
        code == 104 || code in 500..599 -> scheme.surfaceContainer
        else -> scheme.primaryContainer
    }
}

internal fun weatherIcon(code: String): ImageVector =
    QWeatherIcons.getIconByCode(code) ?: Icons.Outlined.LineSunny
