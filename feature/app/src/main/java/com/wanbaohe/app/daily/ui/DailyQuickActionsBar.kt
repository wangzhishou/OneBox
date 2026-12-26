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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.lifetime.util.localizedPresetEventName
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAnalytics
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookkeeping
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCelebration
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoneAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHealing
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHourglass
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLifetime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchedule
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWarning
import com.wanbaohe.app.daily.model.DailyCountdownItem
import com.wanbaohe.app.daily.model.DailyExpiringItem
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

internal enum class DailyQuickAction(
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    WEIGHT(CoreR.string.daily_quick_weight, Icons.Outlined.LineAnalytics),
    NOTE(CoreR.string.daily_quick_note, Icons.Outlined.LineNote),
    TODO(CoreR.string.daily_quick_todo, Icons.Outlined.LineCheckCircleOutline),
    BOOKKEEPING(CoreR.string.daily_quick_bookkeeping, Icons.Outlined.LineBookkeeping),
    HABIT(CoreR.string.daily_quick_habit, Icons.Outlined.LineDoneAll),
    LIFETIME(CoreR.string.daily_quick_lifetime, Icons.Outlined.LineLifetime),
    SCHEDULE(CoreR.string.daily_quick_schedule, Icons.Outlined.LineSchedule),
    CALENDAR(CoreR.string.daily_quick_calendar, Icons.Outlined.LineCalendar),
    HEALTH(CoreR.string.daily_quick_health, Icons.Outlined.LineHealing),
}

private val QuickActionEntries = DailyQuickAction.entries

@Composable
internal fun DailyQuickActionsBar(
    onActionClick: (DailyQuickAction) -> Unit,
    modifier: Modifier = Modifier,
    wrapInFlow: Boolean = false,
) {
    if (wrapInFlow) {
        // Pad 双栏仪表盘左栏：采用 FlexBox 换行完整铺开 9 项快记胶囊，零横向裁切并均衡左栏视觉重心。
        FlexBox(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = AppTheme.dimens.pageHorizontal),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            QuickActionEntries.forEachIndexed { index, action ->
                DailyQuickActionPill(
                    action = action,
                    index = index,
                    onClick = { onActionClick(action) },
                )
            }
        }
        return
    }

    // 手机与单栏模式：单行轻巧「快记胶囊条」（36dp 高），显著抬升首屏今日习惯/待办/健康内容的可见面积。
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = AppTheme.dimens.pageHorizontal),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(
            items = QuickActionEntries,
            key = { _, action -> action.name },
            contentType = { _, _ -> "daily_quick_action" },
        ) { index, action ->
            DailyQuickActionPill(
                action = action,
                index = index,
                onClick = { onActionClick(action) },
            )
        }
    }
}

@Composable
private fun DailyQuickActionPill(
    action: DailyQuickAction,
    index: Int,
    onClick: () -> Unit,
) {
    val palette = TonalCardPaletteDefaults.forIndex(index)
    val pillShape = ThemeCorners(12.dp)
    Row(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(pillShape)
            .glassBackground(
                style = GlassStyle.Regular,
                shape = pillShape,
                color = palette.containerColor,
                borderWidth = 0.dp,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = action.icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = palette.iconContentColor,
        )
        Text(
            text = stringResource(action.labelRes),
            style = MaterialTheme.typography.labelMediumEmphasized,
            color = palette.titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 条件浮现横条：展示临期/过期物品提醒与临近时光倒数日；无条目时 0 高度不占位。
 */
@Composable
internal fun DailyHighlightsStrip(
    expiringItems: List<DailyExpiringItem>,
    countdowns: List<DailyCountdownItem>,
    onOpenHousehold: () -> Unit,
    onOpenCountdown: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (expiringItems.isEmpty() && countdowns.isEmpty()) return

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = AppTheme.dimens.pageHorizontal),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = expiringItems,
            key = { "exp_${it.id}" },
            contentType = { "daily_expiring_pill" },
        ) { item ->
            val shape = ThemeCorners(50)
            val containerColor = if (item.isExpired || item.isToday) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.tertiaryContainer
            }
            val contentColor = if (item.isExpired || item.isToday) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onTertiaryContainer
            }
            val label = when {
                item.isExpired -> stringResource(CoreR.string.daily_expiring_expired, item.name)
                item.isToday -> stringResource(CoreR.string.daily_expiring_today, item.name)
                else -> stringResource(CoreR.string.daily_expiring_days, item.name, item.daysLeft.toInt())
            }
            Row(
                modifier = Modifier
                    .clip(shape)
                    .glassBackground(
                        style = GlassStyle.Medium,
                        shape = shape,
                        color = containerColor,
                        borderWidth = 0.dp,
                    )
                    .clickable(onClick = onOpenHousehold)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineWarning,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = contentColor,
                )
                Text(
                    text = label,
                    style = if (item.isExpired || item.isToday) {
                        MaterialTheme.typography.labelMediumEmphasized
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        items(
            items = countdowns,
            key = { "cd_${it.id}" },
            contentType = { "daily_countdown_pill" },
        ) { cd ->
            val shape = ThemeCorners(50)
            val containerColor = if (cd.isToday) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            }
            val contentColor = if (cd.isToday) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            }
            val suffix = when {
                cd.nextOccurrence == null -> stringResource(CoreR.string.daily_countdown_date_tbd)
                cd.isToday -> stringResource(CoreR.string.daily_countdown_today)
                cd.isPast -> stringResource(CoreR.string.daily_countdown_days_passed, cd.daysUntil.toInt())
                else -> stringResource(CoreR.string.daily_countdown_days_left, cd.daysUntil.toInt())
            }
            Row(
                modifier = Modifier
                    .clip(shape)
                    .glassBackground(
                        style = GlassStyle.Regular,
                        shape = shape,
                        color = containerColor,
                        borderWidth = 0.dp,
                    )
                    .clickable { onOpenCountdown(cd.id) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = if (cd.isToday) Icons.Outlined.LineCelebration else Icons.Outlined.LineHourglass,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = contentColor,
                )
                val displayName = localizedPresetEventName(cd.name, cd.isPreset)
                Text(
                    text = "$displayName · $suffix",
                    style = if (cd.isToday) {
                        MaterialTheme.typography.labelMediumEmphasized
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
