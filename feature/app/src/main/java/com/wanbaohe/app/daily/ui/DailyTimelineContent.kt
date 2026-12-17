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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.SectionTheme
import com.shifenmiao.common.components.sectionGradient
import com.shifenmiao.common.components.sectionIconColor
import com.shifenmiao.common.components.sectionIconContainerColor
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.lifetime.util.localizedPresetEventName
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookkeeping
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCelebration
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoneAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHealing
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRadioUnchecked
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchedule
import com.wanbaohe.app.daily.model.DailyFilterType
import com.wanbaohe.app.daily.model.DailyHabitItem
import com.wanbaohe.app.daily.model.DailyTimeScope
import com.wanbaohe.app.daily.model.DailyTimelineEntry
import com.wanbaohe.app.daily.model.DailyTimelineKind
import com.wanbaohe.app.daily.model.DailyTodoItem
import com.wanbaohe.app.daily.model.DailyUiState
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.timeline.TimelineRail
import com.wanbaohe.core.ui.widget.timeline.TimelineRowLayout
import com.wanbaohe.habittracker.model.HabitIcons
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DailyTimelineItemGap = 12.dp

internal fun LazyListScope.dailyTimelineSectionItems(
    state: DailyUiState,
    onToggleHabit: (String) -> Unit,
    onToggleTodo: (DailyTodoItem) -> Unit,
    onEntryClick: (DailyTimelineEntry) -> Unit,
) {
    // 单日时间轴顶部保留紧凑「待处理」胶囊栏，并严格遵循当前类型筛选
    if (state.timeScope == DailyTimeScope.SINGLE_DAY) {
        val filter = state.filterType
        val pendingHabits = if (filter == DailyFilterType.ALL || filter == DailyFilterType.HABITS) {
            state.habits.filterNot { it.isChecked }
        } else {
            emptyList()
        }
        val pendingTodos = if (filter == DailyFilterType.ALL || filter == DailyFilterType.TODOS) {
            state.todos.filterNot { it.isCompleted }.take(4)
        } else {
            emptyList()
        }
        if (pendingHabits.isNotEmpty() || pendingTodos.isNotEmpty()) {
            item(key = "daily_timeline_pending", contentType = "daily_timeline_pending") {
                DailyTimelinePendingBar(
                    pendingHabits = pendingHabits,
                    pendingTodos = pendingTodos,
                    onToggleHabit = onToggleHabit,
                    onToggleTodo = onToggleTodo,
                )
            }
        }
    }

    val entries = state.timelineEntries
    if (entries.isEmpty() && state.isLoaded) {
        item(key = "daily_timeline_empty", contentType = "daily_timeline_empty") {
            DailyTimelineEmptyCard(isAllRecent = state.timeScope == DailyTimeScope.ALL_RECENT)
        }
        return
    }

    itemsIndexed(
        items = entries,
        key = { _, entry -> entry.stableId },
        contentType = { _, _ -> "daily_timeline_entry" },
    ) { index, entry ->
        val prev = entries.getOrNull(index - 1)
        val next = entries.getOrNull(index + 1)
        val isFirstInDay = prev == null || prev.epochDay != entry.epochDay
        val isLastInDay = next == null || next.epochDay != entry.epochDay

        DailyTimelineItemRow(
            entry = entry,
            today = state.today,
            showDateHeader = isFirstInDay,
            isFirstInDay = isFirstInDay,
            isLastInDay = isLastInDay,
            onToggleTodo = onToggleTodo,
            onClick = { onEntryClick(entry) },
        )
    }
}

@Composable
private fun DailyTimelinePendingBar(
    pendingHabits: List<DailyHabitItem>,
    pendingTodos: List<DailyTodoItem>,
    onToggleHabit: (String) -> Unit,
    onToggleTodo: (DailyTodoItem) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.pageHorizontal),
        shape = ThemeCorners(16.dp),
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppTheme.dimens.cardContentPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(CoreR.string.daily_timeline_pending_title),
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                pendingHabits.forEach { habit ->
                    val shape = ThemeCorners(12.dp)
                    Row(
                        modifier = Modifier
                            .clip(shape)
                            .glassBackground(
                                style = GlassStyle.Medium,
                                shape = shape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                borderWidth = 0.dp,
                            )
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleHabit(habit.id)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = HabitIcons.iconFor(habit.iconKey),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = habit.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                }
                pendingTodos.forEach { todo ->
                    val shape = ThemeCorners(12.dp)
                    Row(
                        modifier = Modifier
                            .clip(shape)
                            .glassBackground(
                                style = GlassStyle.Medium,
                                shape = shape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                borderWidth = 0.dp,
                            )
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleTodo(todo)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineRadioUnchecked,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = todo.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyTimelineItemRow(
    entry: DailyTimelineEntry,
    today: LocalDate,
    showDateHeader: Boolean,
    isFirstInDay: Boolean,
    isLastInDay: Boolean,
    onToggleTodo: (DailyTodoItem) -> Unit,
    onClick: () -> Unit,
) {
    val theme = themeForTimelineKind(entry.kind)
    val timeText = formatMillisToTime(entry.timestampMillis)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.pageHorizontal),
    ) {
        if (showDateHeader) {
            OneBoxSectionHeader(
                title = formatDayGroupHeader(LocalDate.ofEpochDay(entry.epochDay), today),
                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
            )
        }

        TimelineRowLayout(
            rail = {
                TimelineRail(
                    timeText = timeText,
                    isFirstInDay = isFirstInDay,
                    isLastInDay = isLastInDay,
                    itemGap = DailyTimelineItemGap,
                    dotCenterY = 24.dp,
                )
            },
            card = {
                DailyTimelineCard(
                    entry = entry,
                    theme = theme,
                    onToggleTodo = onToggleTodo,
                    onClick = onClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp),
                )
            },
        )
    }
}

@Composable
private fun DailyTimelineCard(
    entry: DailyTimelineEntry,
    theme: SectionTheme,
    onToggleTodo: (DailyTodoItem) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val containerColor = sectionGradient(theme)
    val contentColor = tintedGlassContentColor(containerColor)
    val iconTint = sectionIconColor(theme)
    val shape = ThemeCorners(16.dp)

    GlassCard(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        style = GlassStyle.Thin,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppTheme.dimens.cardContentPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = labelForTimelineKind(entry.kind),
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val todoItem = entry.todoItem
                val iconBoxShape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
                Box(
                    modifier = Modifier
                        .then(
                            if (todoItem != null) Modifier.minimumInteractiveComponentSize()
                            else Modifier
                        )
                        .size(40.dp)
                        .clip(iconBoxShape)
                        .glassRegular(
                            shape = iconBoxShape,
                            color = sectionIconContainerColor(theme),
                        )
                        .then(
                            if (todoItem != null) {
                                Modifier.clickable(role = Role.Checkbox) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleTodo(todoItem)
                                }
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = iconForTimelineEntry(entry),
                        contentDescription = todoItem?.let { entry.title },
                        modifier = Modifier.size(20.dp),
                        tint = iconTint,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val isDoneTodo = entry.kind == DailyTimelineKind.TODO && entry.isCompleted
                    val displayTitle = if (entry.kind == DailyTimelineKind.LIFETIME) {
                        localizedPresetEventName(entry.title, entry.isPresetCountdown)
                    } else {
                        entry.title
                    }
                    Text(
                        text = displayTitle,
                        style = (if (isDoneTodo) {
                            MaterialTheme.typography.bodyLarge
                        } else {
                            MaterialTheme.typography.bodyLargeEmphasized
                        }).copy(
                            textDecoration = if (isDoneTodo) {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            },
                        ),
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!entry.subtitle.isNullOrBlank()) {
                        Text(
                            text = entry.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!entry.highlightText.isNullOrBlank()) {
                    Text(
                        text = entry.highlightText,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = when {
                            entry.isPositiveHighlight -> MaterialTheme.colorScheme.primary
                            entry.isNegativeHighlight -> contentColor
                            else -> contentColor
                        },
                        maxLines = 1,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.LineChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = contentColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyTimelineEmptyCard(
    isAllRecent: Boolean,
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.pageHorizontal),
        shape = ThemeCorners(16.dp),
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .glassBackground(
                        style = GlassStyle.Medium,
                        shape = ThemeCorners(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        borderWidth = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = stringResource(
                    if (isAllRecent) CoreR.string.daily_empty_timeline_title
                    else CoreR.string.daily_empty_title
                ),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    if (isAllRecent) CoreR.string.daily_empty_timeline_subtitle
                    else CoreR.string.daily_empty_subtitle
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun themeForTimelineKind(kind: DailyTimelineKind): SectionTheme = when (kind) {
    DailyTimelineKind.HABIT -> SectionTheme.PRIMARY
    DailyTimelineKind.TODO -> SectionTheme.SECONDARY
    DailyTimelineKind.SCHEDULE -> SectionTheme.TERTIARY
    DailyTimelineKind.BOOKKEEPING -> SectionTheme.SECONDARY
    DailyTimelineKind.HEALTH -> SectionTheme.TERTIARY
    DailyTimelineKind.NOTE -> SectionTheme.PRIMARY
    DailyTimelineKind.LIFETIME -> SectionTheme.SURFACE
}

private fun iconForTimelineEntry(entry: DailyTimelineEntry): ImageVector = when (entry.kind) {
    DailyTimelineKind.HABIT -> Icons.Outlined.LineDoneAll
    DailyTimelineKind.TODO -> if (entry.isCompleted) {
        Icons.Outlined.LineCheckCircleOutline
    } else {
        Icons.Outlined.LineRadioUnchecked
    }
    DailyTimelineKind.SCHEDULE -> Icons.Outlined.LineSchedule
    DailyTimelineKind.BOOKKEEPING -> Icons.Outlined.LineBookkeeping
    DailyTimelineKind.HEALTH -> Icons.Outlined.LineHealing
    DailyTimelineKind.NOTE -> Icons.Outlined.LineNote
    DailyTimelineKind.LIFETIME -> Icons.Outlined.LineCelebration
}

@Composable
private fun labelForTimelineKind(kind: DailyTimelineKind): String = when (kind) {
    DailyTimelineKind.HABIT -> stringResource(CoreR.string.daily_section_habits)
    DailyTimelineKind.TODO -> stringResource(CoreR.string.daily_quick_todo)
    DailyTimelineKind.SCHEDULE -> stringResource(CoreR.string.daily_quick_schedule)
    DailyTimelineKind.BOOKKEEPING -> stringResource(CoreR.string.daily_section_bookkeeping)
    DailyTimelineKind.HEALTH -> stringResource(CoreR.string.daily_section_weight_health)
    DailyTimelineKind.NOTE -> stringResource(CoreR.string.daily_section_notes)
    DailyTimelineKind.LIFETIME -> stringResource(CoreR.string.daily_section_lifetime)
}

@Composable
private fun formatDayGroupHeader(date: LocalDate, today: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val datePattern = if (locale.language == Locale.CHINESE.language) {
        if (date.year == today.year) "M月d日" else "yyyy年M月d日"
    } else {
        if (date.year == today.year) "MMM d" else "yyyy MMM d"
    }
    val dateText = date.format(DateTimeFormatter.ofPattern(datePattern, locale))
    return when (date) {
        today -> "${stringResource(CoreR.string.activity_log_today)} · $dateText"
        today.minusDays(1) -> "${stringResource(CoreR.string.activity_log_yesterday)} · $dateText"
        else -> dateText
    }
}
