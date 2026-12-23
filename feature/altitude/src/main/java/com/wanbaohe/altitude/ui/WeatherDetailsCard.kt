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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAir
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRain
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSpeedTest
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSunny
import com.t8rin.imagetoolbox.core.resources.icons.line.LineThermostat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWaterDrop
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.weather.domain.model.AirQuality
import com.wanbaohe.core.weather.domain.model.WeatherInfo

/**
 * 气象指标矩阵（2×3）+ 空气质量内嵌区，不再拆成零散卡片
 */
@Composable
internal fun WeatherDetailsCard(
    weather: WeatherInfo,
    modifier: Modifier = Modifier,
    air: AirQuality? = null,
) {
    val showAir = air != null && (air.aqi.isNotBlank() || air.category.isNotBlank())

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
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricCell(
                    icon = Icons.Outlined.LineAir,
                    label = stringResource(CoreR.string.altitude_wind),
                    value = weather.windSpeed.ifEmpty { "--" },
                    unit = "km/h",
                    sub = weather.windDir.ifEmpty { null },
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    icon = Icons.Outlined.LineWaterDrop,
                    label = stringResource(CoreR.string.altitude_humidity),
                    value = weather.humidity.ifEmpty { "--" },
                    unit = "%",
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    icon = Icons.Outlined.LineVisibility,
                    label = stringResource(CoreR.string.altitude_visibility),
                    value = weather.vis.ifEmpty { "--" },
                    unit = "km",
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricCell(
                    icon = Icons.Outlined.LineSpeedTest,
                    label = stringResource(CoreR.string.altitude_pressure),
                    value = weather.pressure.ifEmpty { "--" },
                    unit = "hPa",
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    icon = Icons.Outlined.LineThermostat,
                    label = stringResource(CoreR.string.altitude_dew_point),
                    value = weather.dew.ifEmpty { "--" },
                    unit = "°C",
                    modifier = Modifier.weight(1f),
                )
                if (weather.uvIndex.isNotBlank()) {
                    MetricCell(
                        icon = Icons.Outlined.LineSunny,
                        label = stringResource(CoreR.string.altitude_uv_index),
                        value = weather.uvIndex,
                        unit = "",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    MetricCell(
                        icon = Icons.Outlined.LineRain,
                        label = stringResource(CoreR.string.altitude_precipitation),
                        value = weather.precip.ifEmpty { "0.0" },
                        unit = "mm",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (showAir) {
                air?.let { safeAir ->
                    Spacer(Modifier.height(22.dp))
                    AirQualityFooter(air = safeAir)
                }
            }
        }
    }
}

@Composable
private fun AirQualityFooter(air: AirQuality) {
    val aqiValue = air.aqi.toFloatOrNull() ?: 0f
    val progress = (aqiValue / 300f).coerceIn(0f, 1f)
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(CoreR.string.altitude_air_quality),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurfaceVariant,
            )
            Text(
                text = listOf(air.aqi, air.category).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface,
            )
        }
        if (air.aqi.isNotBlank()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
            ) {
                val r = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.16f),
                    size = size,
                    cornerRadius = r,
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(colorScheme.tertiary, colorScheme.primary)),
                    size = Size((size.width * progress).coerceAtLeast(size.height), size.height),
                    cornerRadius = r,
                )
            }
        }
        if (air.advice.isNotBlank()) {
            Text(
                text = air.advice,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MetricCell(
    icon: ImageVector,
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = " $unit",
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 1.dp),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        if (sub != null) {
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
