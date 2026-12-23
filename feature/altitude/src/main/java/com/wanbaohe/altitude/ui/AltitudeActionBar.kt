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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.wanbaohe.altitude.domain.AltitudeUnit
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.weather.domain.model.WeatherInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CLOCK_IN_TEXT = Regex("""(\d{4})-(\d{2})-(\d{2})[ T](\d{2}:\d{2})""")
private val todayFormatterThreadLocal = ThreadLocal.withInitial {
    SimpleDateFormat("yyyy-MM-dd", Locale.US)
}

/**
 * 观测时间 + 更新时间信息（轻量单行脚注，参与分享海报）
 */
@Composable
internal fun ObservationTimeBar(
    weather: WeatherInfo?,
    modifier: Modifier = Modifier,
) {
    if (weather == null) return
    val observation = remember(weather.obsTime) { displayClock(weather.obsTime) }
    val updated = remember(weather.updateTime) { displayClock(weather.updateTime) }
    if (observation.isBlank() && updated.isBlank()) return

    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dotColor = MaterialTheme.colorScheme.primary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(modifier = Modifier.size(5.dp)) {
            drawCircle(color = dotColor)
        }
        if (observation.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${stringResource(CoreR.string.altitude_observation)} $observation",
                style = labelStyle,
                color = labelColor,
            )
        }
        if (observation.isNotBlank() && updated.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "·",
                style = labelStyle,
                color = labelColor,
            )
        }
        if (updated.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${stringResource(CoreR.string.altitude_updated)} $updated",
                style = labelStyle,
                color = labelColor,
            )
        }
    }
}

private fun displayClock(raw: String): String {
    val value = raw.trim()
    if (value.isEmpty()) return ""
    val match = CLOCK_IN_TEXT.find(value) ?: return value.takeLast(5)
    val date = "${match.groupValues[1]}-${match.groupValues[2]}-${match.groupValues[3]}"
    val clock = match.groupValues[4]
    val today = todayFormatterThreadLocal.get()?.format(Date()).orEmpty()
    return if (date == today) clock else "${match.groupValues[2]}-${match.groupValues[3]} $clock"
}

/**
 * 就近海拔操作栏：m / ft 分段胶囊 + 保存记录按钮，无需滚到底部才能保存峰值
 */
@Composable
internal fun ActionButtonsBar(
    onSaveRecord: () -> Unit,
    modifier: Modifier = Modifier,
    unit: AltitudeUnit = AltitudeUnit.METERS,
    onToggleUnit: (() -> Unit)? = null,
    saveEnabled: Boolean = true,
    compact: Boolean = false,
) {
    FlexBox(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        config = {
            wrap(FlexWrap.Wrap)
            justifyContent(FlexJustifyContent.End)
            alignItems(FlexAlignItems.Center)
            columnGap(if (compact) 8.dp else 10.dp)
            rowGap(8.dp)
        },
    ) {
        if (onToggleUnit != null) {
            UnitSegmentedPill(
                unit = unit,
                onToggleUnit = onToggleUnit,
                compact = compact,
            )
        }

        GlassButton(
            onClick = onSaveRecord,
            enabled = saveEnabled,
            borderWidth = 0.dp,
            containerAlpha = 0.75f,
            contentPadding = if (compact) {
                PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            } else {
                androidx.compose.material3.ButtonDefaults.ContentPadding
            },
        ) {
            Icon(
                imageVector = Icons.Outlined.LineSave,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(CoreR.string.altitude_save_record),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun UnitSegmentedPill(
    unit: AltitudeUnit,
    onToggleUnit: () -> Unit,
    compact: Boolean,
) {
    GlassSurface(
        shape = CircleShape,
        style = GlassStyle.Dense,
        borderWidth = 0.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(3.dp),
        ) {
            UnitSegment(
                label = AltitudeUnit.METERS.suffix,
                selected = unit == AltitudeUnit.METERS,
                onClick = { if (unit != AltitudeUnit.METERS) onToggleUnit() },
                compact = compact,
            )
            UnitSegment(
                label = AltitudeUnit.FEET.suffix,
                selected = unit == AltitudeUnit.FEET,
                onClick = { if (unit != AltitudeUnit.FEET) onToggleUnit() },
                compact = compact,
            )
        }
    }
}

@Composable
private fun UnitSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    compact: Boolean,
) {
    val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val fgColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 13.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fgColor,
        )
    }
}
