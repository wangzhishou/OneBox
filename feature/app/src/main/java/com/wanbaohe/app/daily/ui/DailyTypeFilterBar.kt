/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.app.daily.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.app.daily.model.DailyFilterType
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassStyle

private data class DailyFilterChipItem(
    val type: DailyFilterType,
    @param:StringRes val labelRes: Int,
)

private val FilterChipItems = listOf(
    DailyFilterChipItem(DailyFilterType.ALL, CoreR.string.daily_filter_all),
    DailyFilterChipItem(DailyFilterType.NOTES, CoreR.string.daily_filter_notes),
    DailyFilterChipItem(DailyFilterType.HABITS, CoreR.string.daily_filter_habits),
    DailyFilterChipItem(DailyFilterType.TODOS, CoreR.string.daily_filter_todos),
    DailyFilterChipItem(DailyFilterType.BOOKKEEPING, CoreR.string.daily_filter_bookkeeping),
    DailyFilterChipItem(DailyFilterType.HEALTH, CoreR.string.daily_filter_health),
    DailyFilterChipItem(DailyFilterType.LIFETIME, CoreR.string.daily_filter_lifetime),
)

@Composable
internal fun DailyTypeFilterBar(
    selectedFilter: DailyFilterType,
    onSelectFilter: (DailyFilterType) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = AppTheme.dimens.pageHorizontal),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = FilterChipItems,
            key = { it.type.name },
            contentType = { "daily_filter_chip" },
        ) { chip ->
            val selected = chip.type == selectedFilter
            GlassFilterChip(
                selected = selected,
                onClick = { onSelectFilter(chip.type) },
                label = {
                    Text(
                        text = stringResource(chip.labelRes),
                        style = if (selected) {
                            MaterialTheme.typography.labelMediumEmphasized
                        } else {
                            MaterialTheme.typography.labelMedium
                        },
                        maxLines = 1,
                    )
                },
                glassContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                glassSelectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                style = GlassStyle.Regular,
                selectedSurfaceStyle = GlassStyle.Thick,
                glassBorderWidth = 0.dp,
            )
        }
    }
}
