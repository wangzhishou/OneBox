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

package com.wanbaohe.lifetime.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.lifetime.R
import com.shifenmiao.lifetime.domain.model.CountdownStatus
import com.shifenmiao.lifetime.util.localizedPresetEventName
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
fun CountdownEventCard(
    status: CountdownStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val event = status.event
    val accent = when {
        status.isToday -> MaterialTheme.colorScheme.onTertiaryContainer
        status.isPast -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val (value, unit) = countdownRelativeValue(status)

    LifeEntryCard(
        iconKey = event.iconKey,
        fallbackName = event.name,
        title = localizedPresetEventName(event.name, event.isPreset),
        value = value,
        unit = unit,
        dateLabel = formatDateWithWeekday(status.nextOccurrence),
        accent = accent,
        onClick = onClick,
        modifier = modifier,
        badge = if (event.isFromHoliday) {
            { HolidayBadge() }
        } else {
            null
        },
    )
}

@Composable
private fun countdownRelativeValue(status: CountdownStatus): Pair<String, String?> {
    val days = status.daysUntil
    return when {
        status.nextOccurrence == null -> "—" to null
        status.isToday -> stringResource(R.string.lifetime_status_today) to null
        status.isPast -> days.toString() to stringResource(R.string.lifetime_unit_days_past)
        days == 1L -> stringResource(R.string.lifetime_status_tomorrow) to null
        days == 2L -> stringResource(R.string.lifetime_status_day_after_tomorrow) to null
        else -> days.toString() to stringResource(R.string.lifetime_unit_days_until)
    }
}

@Composable
private fun HolidayBadge() {
    val container = MaterialTheme.colorScheme.tertiaryContainer
    val onContainer = MaterialTheme.colorScheme.onTertiaryContainer
    GlassSurface(
        style = GlassStyle.Thin,
        shape = OneBoxDesignSystem.chipShape,
        color = container,
        borderWidth = 0.dp,
    ) {
        Text(
            text = stringResource(R.string.lifetime_countdown_holiday_badge),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = onContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
