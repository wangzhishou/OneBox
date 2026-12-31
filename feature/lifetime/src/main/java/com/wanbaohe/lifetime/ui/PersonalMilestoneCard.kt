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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shifenmiao.lifetime.R
import com.shifenmiao.lifetime.domain.model.MilestoneStatus

@Composable
fun PersonalMilestoneCard(
    status: MilestoneStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val milestone = status.milestone
    val accent = if (status.isReached) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
    val (value, unit) = milestoneRelativeValue(status)

    LifeEntryCard(
        iconKey = milestone.iconKey,
        fallbackName = milestone.name,
        title = milestone.name,
        value = value,
        unit = unit,
        dateLabel = formatDateWithWeekday(milestone.targetDate),
        accent = accent,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun milestoneRelativeValue(status: MilestoneStatus): Pair<String, String?> {
    val daysUntil = status.daysUntil
    val daysSince = status.daysSince
    return when {
        status.isReached && daysSince == 0L ->
            stringResource(R.string.lifetime_status_today) to null

        status.isReached && daysSince >= 365 ->
            (daysSince / 365).toString() to stringResource(R.string.lifetime_unit_years_past)

        status.isReached && daysSince >= 30 ->
            (daysSince / 30).toString() to stringResource(R.string.lifetime_unit_months_past)

        status.isReached ->
            daysSince.toString() to stringResource(R.string.lifetime_unit_days_past)

        daysUntil == 1L ->
            stringResource(R.string.lifetime_status_tomorrow) to null

        daysUntil == 2L ->
            stringResource(R.string.lifetime_status_day_after_tomorrow) to null

        daysUntil > 365 ->
            (daysUntil / 365).toString() to stringResource(R.string.lifetime_unit_years_until)

        daysUntil > 30 ->
            (daysUntil / 30).toString() to stringResource(R.string.lifetime_unit_months_until)

        else ->
            daysUntil.toString() to stringResource(R.string.lifetime_unit_days_until)
    }
}
