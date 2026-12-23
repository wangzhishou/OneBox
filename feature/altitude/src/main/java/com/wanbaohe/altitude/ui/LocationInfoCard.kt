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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.weather.domain.model.CityInfo
import kotlin.math.abs

/**
 * 位置观测元数据：坐标 / 时区 / UTC 偏移三列精简排布
 * 主屏幕无框融入天际脚注，详情弹窗内包在玻璃容器中
 */
@Suppress("UNNECESSARY_SAFE_CALL", "KotlinRedundantDiagnosticSuppress")
@Composable
internal fun LocationInfoCard(
    cityInfo: CityInfo,
    modifier: Modifier = Modifier,
    frameless: Boolean = false,
) {
    val timeZoneText = safeText { cityInfo.tz }.ifEmpty { "--" }
    val utcOffsetText = safeText { cityInfo.utcOffset }.ifEmpty { "--" }
    val coordinateText = formatCoordinate(cityInfo.lat, cityInfo.lon)

    val cells: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MetaCell(
                label = stringResource(CoreR.string.altitude_coordinates),
                value = coordinateText,
                modifier = Modifier.weight(1.35f),
            )
            MetaCell(
                label = stringResource(CoreR.string.altitude_timezone),
                value = timeZoneText,
                modifier = Modifier.weight(1.15f),
            )
            MetaCell(
                label = stringResource(CoreR.string.altitude_utc_offset),
                value = utcOffsetText,
                modifier = Modifier.weight(0.75f),
            )
        }
    }

    if (frameless) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            cells()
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
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                cells()
            }
        }
    }
}

@Composable
private fun MetaCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

private fun formatCoordinate(lat: Double, lon: Double): String {
    val latDirection = if (lat >= 0) "N" else "S"
    val lonDirection = if (lon >= 0) "E" else "W"
    return "%.2f°%s, %.2f°%s".format(abs(lat), latDirection, abs(lon), lonDirection)
}

private fun safeText(provider: () -> String): String =
    runCatching(provider).getOrNull().orEmpty()
