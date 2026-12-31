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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWaterDrop
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.weather.domain.model.DailyOutlook
import com.wanbaohe.core.weather.domain.model.LifeIndex
import com.wanbaohe.core.weather.domain.model.PlaceWeather
import com.wanbaohe.core.weather.domain.model.WeatherAlertItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val isoDateParser = ThreadLocal.withInitial {
    SimpleDateFormat("yyyy-MM-dd", Locale.US)
}
private val todayDateFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("yyyy-MM-dd", Locale.US)
}

/**
 * 天气看板：3 块职责清晰的厚玻璃面板 + 生活指数胶囊流，消灭卡片套卡片
 * 1. 实况 + 分钟级降水 + 逐时曲线（WeatherCard）
 * 2. 逐日预报温度区间条（DailyForecastCard）
 * 3. 气象指标矩阵 + 空气质量整合（WeatherDetailsCard）
 */
@Composable
internal fun WeatherBoard(
    place: PlaceWeather,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        place.alerts.forEach { alert ->
            AlertBanner(alert)
        }

        WeatherCard(
            weather = place.current,
            hourly = place.hourly,
            minutelySummary = place.minutelySummary,
        )

        if (place.daily.isNotEmpty()) {
            DailyForecastCard(place.daily)
        }

        WeatherDetailsCard(
            weather = place.current,
            air = place.air,
        )

        if (place.indices.isNotEmpty()) {
            LifeIndexRow(place.indices)
        }

        Text(
            text = stringResource(CoreR.string.altitude_weather_source),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AlertBanner(alert: WeatherAlertItem) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(22.dp),
        colors = tintedGlassCardColors(MaterialTheme.colorScheme.errorContainer),
        borderWidth = 0.dp,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                text = alert.headline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            if (alert.instruction.isNotBlank()) {
                Text(
                    text = alert.instruction,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun DailyForecastCard(days: List<DailyOutlook>) {
    val weekMin = remember(days) {
        days.mapNotNull { it.tempMin.toFloatOrNull() }.minOrNull() ?: 0f
    }
    val weekMax = remember(days) {
        days.mapNotNull { it.tempMax.toFloatOrNull() }.maxOrNull() ?: (weekMin + 1f)
    }
    val weekRange = remember(weekMin, weekMax) { (weekMax - weekMin).coerceAtLeast(1f) }
    val todayDate = remember { todayDateFormatter.get()?.format(Date()).orEmpty() }
    val locale = LocalConfiguration.current.locales[0]
    val weekdayFormatter = remember(locale) { SimpleDateFormat("EEE", locale) }
    val todayLabel = stringResource(CoreR.string.activity_log_today)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(28.dp),
        style = GlassStyle.Regular,
        containerAlpha = 0.42f,
        borderWidth = 0.dp,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(CoreR.string.altitude_daily),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${weekMin.toInt()}° — ${weekMax.toInt()}°",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            days.forEach { day ->
                val isToday = day.date.take(10) == todayDate
                val dayLabel = if (isToday) {
                    todayLabel
                } else {
                    formatWeekday(day.date, weekdayFormatter)
                }
                DailyRow(
                    day = day,
                    dayLabel = dayLabel,
                    isToday = isToday,
                    weekMin = weekMin,
                    weekRange = weekRange,
                )
            }
        }
    }
}

@Composable
private fun DailyRow(
    day: DailyOutlook,
    dayLabel: String,
    isToday: Boolean,
    weekMin: Float,
    weekRange: Float,
) {
    val colorScheme = MaterialTheme.colorScheme
    val numberStyle = MaterialTheme.typography.bodyMedium.copy(
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
    )
    val precipRaw = day.precipProbability.takeIf { it.isNotBlank() && it != "0" }
    val lowVal = day.tempMin.toFloatOrNull() ?: weekMin
    val highVal = day.tempMax.toFloatOrNull() ?: (weekMin + weekRange)
    val startFrac = ((lowVal - weekMin) / weekRange).coerceIn(0f, 1f)
    val endFrac = ((highVal - weekMin) / weekRange).coerceIn(startFrac, 1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = dayLabel,
            modifier = Modifier.width(58.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isToday) colorScheme.onPrimaryContainer else colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier.width(78.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = weatherIcon(day.iconDay),
                contentDescription = day.textDay,
                tint = colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
            if (precipRaw != null) {
                Icon(
                    imageVector = Icons.Outlined.LineWaterDrop,
                    contentDescription = null,
                    tint = colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(10.dp),
                )
                Text(
                    text = "$precipRaw%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colorScheme.onTertiaryContainer,
                    maxLines = 1,
                )
            }
        }

        Text(
            text = "${formatDailyTemp(day.tempMin)}°",
            modifier = Modifier.width(36.dp),
            style = numberStyle,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
        )

        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(5.dp)
                .padding(horizontal = 10.dp),
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.16f),
                size = size,
                cornerRadius = radius,
            )
            val barStart = size.width * startFrac
            val barWidth = (size.width * (endFrac - startFrac)).coerceAtLeast(size.height)
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(colorScheme.primary, colorScheme.tertiary)),
                topLeft = Offset(barStart, 0f),
                size = Size(barWidth.coerceAtMost(size.width - barStart), size.height),
                cornerRadius = radius,
            )
        }

        Text(
            text = "${formatDailyTemp(day.tempMax)}°",
            modifier = Modifier.width(36.dp),
            style = numberStyle.copy(fontWeight = FontWeight.SemiBold),
            color = colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

@Composable
private fun LifeIndexRow(indices: List<LifeIndex>) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 4.dp),
    ) {
        items(
            items = indices,
            key = { "${it.name}_${it.category}" },
            contentType = { "life_index" },
        ) { index ->
            GlassSurface(
                shape = ThemeCorners(16.dp),
                style = GlassStyle.Regular,
                borderWidth = 0.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = index.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = index.category,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

private fun formatDailyTemp(raw: String): String =
    raw.toFloatOrNull()?.let { kotlin.math.round(it).toInt().toString() } ?: raw.ifEmpty { "--" }

private fun formatWeekday(date: String, formatter: SimpleDateFormat): String {
    if (date.length < 10) return date
    return runCatching {
        val parsed = isoDateParser.get()?.parse(date.take(10)) ?: return date
        formatter.format(parsed)
    }.getOrDefault(date)
}
