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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.marktodo.R as MarkTodoR
import com.shifenmiao.lifetime.util.localizedPresetEventName
import com.shifenmiao.model.money.AppCurrency
import com.shifenmiao.model.money.MoneyFormat
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.CheckCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAnalytics
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookkeeping
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCelebration
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckBoxBlank
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoneAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHealing
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHourglass
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLifetime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchedule
import kotlin.math.roundToInt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineToday
import com.wanbaohe.app.daily.model.DailyBookkeepingSummary
import com.wanbaohe.app.daily.model.DailyCountdownItem
import com.wanbaohe.app.daily.model.DailyFilterType
import com.wanbaohe.app.daily.model.DailyHabitItem
import com.wanbaohe.app.daily.model.DailyHealthItem
import com.wanbaohe.app.daily.model.DailyNoteItem
import com.wanbaohe.app.daily.model.DailyScheduleItem
import com.wanbaohe.app.daily.model.DailyTodoItem
import com.wanbaohe.app.daily.model.DailyUiState
import com.wanbaohe.app.daily.model.DailyWeightOverview
import com.wanbaohe.bookkeeping.model.BookkeepingRecordType
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.habittracker.model.HabitIcons
import com.wanbaohe.recordcenter.model.RecordFieldsCodec
import com.wanbaohe.recordcenter.registry.definitions.WeightRecordType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DailyTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

internal enum class DailyPaneScope {
    ALL,
    LEFT,
    RIGHT,
}

internal fun LazyListScope.dailyGroupedSectionItems(
    state: DailyUiState,
    onToggleHabit: (String) -> Unit,
    onOpenHabits: () -> Unit,
    onAddHabit: () -> Unit,
    onToggleTodo: (DailyTodoItem) -> Unit,
    onOpenTodos: () -> Unit,
    onOpenTodoDetail: (DailyTodoItem) -> Unit,
    onQuickAddTodo: () -> Unit,
    onOpenSchedule: (Long) -> Unit,
    onQuickAddWeight: () -> Unit,
    onOpenHealthType: (String) -> Unit,
    onOpenHealthHome: () -> Unit,
    onOpenBookkeeping: () -> Unit,
    onAddBookkeeping: () -> Unit,
    onOpenNote: (DailyNoteItem) -> Unit,
    onCreateNote: () -> Unit,
    onOpenLifetime: () -> Unit,
    onOpenCountdown: (Long) -> Unit,
    paneScope: DailyPaneScope = DailyPaneScope.ALL,
) {
    val filter = state.filterType
    val includeLeft = paneScope == DailyPaneScope.ALL || paneScope == DailyPaneScope.LEFT
    val includeRight = paneScope == DailyPaneScope.ALL || paneScope == DailyPaneScope.RIGHT
    val hasHabitsForFilter = (filter == DailyFilterType.ALL || filter == DailyFilterType.HABITS) &&
        state.habits.isNotEmpty()
    val hasTodoScheduleForFilter = (filter == DailyFilterType.ALL || filter == DailyFilterType.TODOS) &&
        (state.todos.isNotEmpty() || state.schedules.isNotEmpty())
    val hasWeightHealthForFilter = (filter == DailyFilterType.ALL &&
        (state.weightOverview.latestValue != null || state.healthRecords.isNotEmpty())) ||
        filter == DailyFilterType.HEALTH
    val hasBookkeepingForFilter = (filter == DailyFilterType.ALL || filter == DailyFilterType.BOOKKEEPING) &&
        state.bookkeeping.records.isNotEmpty()
    val hasNotesForFilter = (filter == DailyFilterType.ALL || filter == DailyFilterType.NOTES) &&
        state.notes.isNotEmpty()
    val hasLifetimeForFilter = (filter == DailyFilterType.LIFETIME && state.countdowns.isNotEmpty()) ||
        (filter == DailyFilterType.ALL && state.countdowns.any { it.isToday })

    val hasAnyGlobalSection = hasHabitsForFilter ||
        hasTodoScheduleForFilter ||
        hasWeightHealthForFilter ||
        hasBookkeepingForFilter ||
        hasNotesForFilter ||
        hasLifetimeForFilter

    val showHabits = includeLeft && hasHabitsForFilter
    val showTodoSchedule = includeRight && hasTodoScheduleForFilter
    val showWeightHealth = includeLeft && hasWeightHealthForFilter
    val showBookkeeping = includeRight && hasBookkeepingForFilter
    val showNotes = includeRight && hasNotesForFilter
    val showLifetime = includeRight && hasLifetimeForFilter

    var renderedSections = 0

    // 1. 习惯打卡（支持原地一键完成）
    if (showHabits) {
        renderedSections++
        item(key = "daily_card_habits", contentType = "daily_card_habits") {
            DailyHabitsCard(
                habits = state.habits,
                doneCount = state.habitsDoneCount,
                onToggleHabit = onToggleHabit,
                onOpenHabits = onOpenHabits,
                onAddHabit = onAddHabit,
            )
        }
    }

    // 2. 待办 · 日程（支持原地勾选完成 + 弹窗快添）
    if (showTodoSchedule) {
        renderedSections++
        item(key = "daily_card_todos", contentType = "daily_card_todos") {
            DailyTodoScheduleCard(
                todos = state.todos,
                schedules = state.schedules,
                onToggleTodo = onToggleTodo,
                onOpenTodos = onOpenTodos,
                onOpenTodoDetail = onOpenTodoDetail,
                onQuickAddTodo = onQuickAddTodo,
                onOpenSchedule = onOpenSchedule,
            )
        }
    }

    // 3. 体重 · 健康（高频体重一触快记 + 今日健康测量）
    if (showWeightHealth) {
        renderedSections++
        item(key = "daily_card_health", contentType = "daily_card_health") {
            DailyWeightHealthCard(
                weightOverview = state.weightOverview,
                healthRecords = state.healthRecords,
                onQuickAddWeight = onQuickAddWeight,
                onOpenHealthType = onOpenHealthType,
                onOpenHealthHome = onOpenHealthHome,
            )
        }
    }

    // 4. 今日账单（收支汇总 + 明细）
    if (showBookkeeping) {
        renderedSections++
        item(key = "daily_card_bookkeeping", contentType = "daily_card_bookkeeping") {
            DailyBookkeepingCard(
                summary = state.bookkeeping,
                currency = state.currency,
                onOpenBookkeeping = onOpenBookkeeping,
                onAddBookkeeping = onAddBookkeeping,
            )
        }
    }

    // 5. 当日笔记
    if (showNotes) {
        renderedSections++
        item(key = "daily_card_notes", contentType = "daily_card_notes") {
            DailyNotesCard(
                notes = state.notes,
                onOpenNote = onOpenNote,
                onCreateNote = onCreateNote,
            )
        }
    }

    // 6. 时光 · 倒数日
    if (showLifetime) {
        renderedSections++
        item(key = "daily_card_lifetime", contentType = "daily_card_lifetime") {
            DailyLifetimeCard(
                countdowns = state.countdowns,
                onOpenLifetime = onOpenLifetime,
                onOpenCountdown = onOpenCountdown,
            )
        }
    }

    // 当天无内容时只给一张极简清静卡片（基于全局 state 判断，彻底避免双栏筛选 Habits/Health 时右侧误弹空态卡）
    if (!hasAnyGlobalSection && state.isLoaded && includeRight) {
        item(key = "daily_card_empty", contentType = "daily_card_empty") {
            DailyQuietDayCard(
                onCreateNote = onCreateNote,
                onQuickAddTodo = onQuickAddTodo,
                onQuickAddWeight = onQuickAddWeight,
                onAddBookkeeping = onAddBookkeeping,
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════
//  1. 习惯打卡卡片
// ══════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DailyHabitsCard(
    habits: List<DailyHabitItem>,
    doneCount: Int,
    onToggleHabit: (String) -> Unit,
    onOpenHabits: () -> Unit,
    onAddHabit: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val totalCount = habits.size
    val targetProgress = if (totalCount > 0) doneCount.toFloat() / totalCount.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "habit_progress",
    )

    DailySectionContainer {
        DailySectionHeader(
            icon = Icons.Outlined.LineDoneAll,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            title = stringResource(CoreR.string.daily_section_habits),
            badgeText = if (totalCount > 0) {
                stringResource(CoreR.string.daily_habits_progress, doneCount, totalCount)
            } else {
                null
            },
            onHeaderClick = onOpenHabits,
            trailingAction = {
                DailyCardAddButton(onClick = onAddHabit)
            },
        )

        if (habits.isNotEmpty()) {
            GlassLinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(ThemeCorners(50)),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                trackColor = MaterialTheme.colorScheme.surfaceContainer,
                style = GlassStyle.Regular,
            )

            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                habits.forEach { habit ->
                    val pillShape = ThemeCorners(14.dp)
                    val containerColor = if (habit.isChecked) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    }
                    val contentColor = if (habit.isChecked) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }

                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .glassBackground(
                                style = if (habit.isChecked) GlassStyle.Thick else GlassStyle.Regular,
                                shape = pillShape,
                                color = containerColor,
                                borderWidth = 0.dp,
                            )
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleHabit(habit.id)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (habit.isChecked) {
                                Icons.Outlined.LineCheckCircleOutline
                            } else {
                                HabitIcons.iconFor(habit.iconKey)
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = contentColor,
                        )
                        Text(
                            text = habit.name,
                            style = dailyItemTitleStyle(),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════
//  2. 待办 · 日程卡片
// ══════════════════════════════════════════════════════════════

@Composable
private fun DailyTodoScheduleCard(
    todos: List<DailyTodoItem>,
    schedules: List<DailyScheduleItem>,
    onToggleTodo: (DailyTodoItem) -> Unit,
    onOpenTodos: () -> Unit,
    onOpenTodoDetail: (DailyTodoItem) -> Unit,
    onQuickAddTodo: () -> Unit,
    onOpenSchedule: (Long) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val pendingCount = todos.count { !it.isCompleted }
    val badgeText = when {
        todos.isEmpty() -> null
        pendingCount == 0 -> stringResource(CoreR.string.daily_todos_all_done)
        else -> stringResource(CoreR.string.daily_todos_remaining, pendingCount)
    }
    val visibleTodos = todos.take(MAX_VISIBLE_DAILY_TODOS)

    DailySectionContainer {
        DailySectionHeader(
            icon = Icons.Outlined.LineCheckCircleOutline,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
            title = stringResource(CoreR.string.daily_section_todo_schedule),
            badgeText = badgeText,
            onHeaderClick = onOpenTodos,
            trailingAction = {
                DailyCardAddButton(onClick = onQuickAddTodo)
            },
        )

        schedules.forEach { event ->
            val timeLabel = if (event.isAllDay) {
                stringResource(CoreR.string.daily_schedule_all_day)
            } else {
                formatMillisToTime(event.startMillis)
            }
            val titleStyle = dailyItemTitleStyle()
            val contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            val rowShape = ThemeCorners(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .glassBackground(
                        style = GlassStyle.Regular,
                        shape = rowShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        borderWidth = 0.dp,
                    )
                    .clickable { onOpenSchedule(event.startMillis) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineSchedule,
                    contentDescription = null,
                    modifier = dailyFirstLineCenterAligned(titleStyle)
                        .size(DailyCheckIconSize),
                    tint = contentColor.copy(alpha = 0.72f),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .alignBy(FirstBaseline),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = event.title,
                        style = titleStyle,
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!event.location.isNullOrBlank()) {
                        Text(
                            text = event.location,
                            style = dailyItemNoteStyle(),
                            color = contentColor.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = timeLabel,
                    style = dailyMetaLabelStyle(),
                    color = contentColor.copy(alpha = 0.72f),
                    maxLines = 1,
                    modifier = Modifier.alignBy(FirstBaseline),
                )
            }
        }

        visibleTodos.forEach { todo ->
            val rowShape = ThemeCorners(14.dp)
            val contentAlpha = dailyItemContentAlpha(todo.isCompleted)
            val titleStyle = dailyItemTitleStyle()
            val contentColor = MaterialTheme.colorScheme.onSurface
            val checkTint = when {
                todo.isCompleted -> contentColor.copy(alpha = dailyCheckAlpha(true))
                todo.priority >= 2 -> MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                else -> contentColor.copy(alpha = dailyCheckAlpha(false))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .glassBackground(
                        style = GlassStyle.Regular,
                        shape = rowShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        borderWidth = 0.dp,
                    )
                    .clickable { onOpenTodoDetail(todo) }
                    .padding(start = 6.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = dailyFirstLineCenterAligned(titleStyle)
                        .compactVerticalLayout(DailyCheckIconSize)
                        .size(DailyCheckTouchSize)
                        .clip(ThemeCorners(percent = 50))
                        .clickable(role = Role.Checkbox) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleTodo(todo)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (todo.isCompleted) {
                            Icons.Outlined.CheckCircle
                        } else {
                            Icons.Outlined.LineCheckBoxBlank
                        },
                        contentDescription = todo.title,
                        modifier = Modifier.size(DailyCheckIconSize),
                        tint = checkTint,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .alignBy(FirstBaseline),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = todo.title,
                        style = titleStyle,
                        color = contentColor.copy(alpha = contentAlpha),
                        textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else null,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!todo.note.isNullOrBlank()) {
                        Text(
                            text = todo.note,
                            style = dailyItemNoteStyle(),
                            color = contentColor.copy(alpha = dailyItemNoteAlpha(todo.isCompleted)),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (todo.isOverdue) {
                    Box(
                        modifier = dailyFirstLineCenterAligned(titleStyle)
                            .glassBackground(
                                style = GlassStyle.Medium,
                                shape = ThemeCorners(8.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                borderWidth = 0.dp,
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(CoreR.string.daily_todo_overdue),
                            style = dailyMetaLabelStyle(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1,
                        )
                    }
                } else if (todo.hasDueTime && todo.dueDateMillis != null) {
                    Row(
                        modifier = dailyFirstLineCenterAligned(titleStyle),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineAccessTime,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = contentColor.copy(alpha = 0.7f * contentAlpha),
                        )
                        Text(
                            text = formatMillisToTime(todo.dueDateMillis),
                            style = dailyMetaLabelStyle(),
                            color = contentColor.copy(alpha = 0.7f * contentAlpha),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (todos.size > visibleTodos.size) {
            Text(
                text = stringResource(
                    MarkTodoR.string.more_tasks_indicator,
                    todos.size - visibleTodos.size,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ThemeCorners(8.dp))
                    .clickable(onClick = onOpenTodos)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════
//  3. 体重 · 健康卡片（突出高频体重指标 + 原地快记）
// ══════════════════════════════════════════════════════════════

@Composable
private fun DailyWeightHealthCard(
    weightOverview: DailyWeightOverview,
    healthRecords: List<DailyHealthItem>,
    onQuickAddWeight: () -> Unit,
    onOpenHealthType: (String) -> Unit,
    onOpenHealthHome: () -> Unit,
) {
    DailySectionContainer {
        DailySectionHeader(
            icon = Icons.Outlined.LineHealing,
            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
            title = stringResource(CoreR.string.daily_section_weight_health),
            onHeaderClick = onOpenHealthHome,
            trailingAction = {
                GlassTonalButton(
                    onClick = onQuickAddWeight,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineAnalytics,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(CoreR.string.daily_weight_log_action),
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        maxLines = 1,
                    )
                }
            },
        )

        // 高频体重突出区
        val weightUnit = WeightRecordType.fields.first().unit
        val displayWeight = weightOverview.selectedDayText ?: weightOverview.latestText
        val weightRowShape = ThemeCorners(14.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(weightRowShape)
                .glassBackground(
                    style = GlassStyle.Regular,
                    shape = weightRowShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    borderWidth = 0.dp,
                )
                .clickable { onOpenHealthType("weight") }
                .padding(AppTheme.dimens.cardContentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(CoreR.string.daily_weight_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (!weightOverview.hasRecordOnSelectedDay && weightOverview.latestText != null) {
                        Box(
                            modifier = Modifier
                                .glassBackground(
                                    style = GlassStyle.Thick,
                                    shape = ThemeCorners(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    borderWidth = 0.dp,
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(CoreR.string.daily_weight_latest),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                if (displayWeight != null) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = displayWeight,
                            style = MaterialTheme.typography.headlineMediumEmphasized,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = weightUnit,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                } else {
                    Text(
                        text = stringResource(CoreR.string.daily_weight_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            // 较上次变化幅度胶囊
            val delta = weightOverview.deltaFromPrevious
            if (delta != null && kotlin.math.abs(delta) >= 0.01f) {
                val sign = if (delta > 0f) "+" else "-"
                val absFormatted = RecordFieldsCodec.formatStatsValue(kotlin.math.abs(delta))
                val deltaBg = if (delta <= 0f) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                }
                val deltaFg = if (delta <= 0f) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                }
                Box(
                    modifier = Modifier
                        .glassBackground(
                            style = GlassStyle.Thick,
                            shape = ThemeCorners(50),
                            color = deltaBg,
                            borderWidth = 0.dp,
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "$sign$absFormatted $weightUnit",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = deltaFg,
                        maxLines = 1,
                    )
                }
            }
        }

        // 当日其他健康测量（血压、血糖、心率、睡眠等）
        val otherRecords = healthRecords.filterNot { it.isWeight }
        if (otherRecords.isNotEmpty()) {
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                otherRecords.forEach { rec ->
                    val pillShape = ThemeCorners(12.dp)
                    val title = rec.titleRes?.let { stringResource(it) } ?: rec.typeKey
                    val valDisplay = if (rec.unit != null) "${rec.valueText} ${rec.unit}" else rec.valueText
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .glassBackground(
                                style = GlassStyle.Regular,
                                shape = pillShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                borderWidth = 0.dp,
                            )
                            .clickable { onOpenHealthType(rec.typeKey) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = title,
                            style = dailyItemNoteStyle(),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                            maxLines = 1,
                        )
                        Text(
                            text = valDisplay,
                            style = dailyItemTitleStyle().copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════
//  4. 账单卡片
// ══════════════════════════════════════════════════════════════

@Composable
private fun DailyBookkeepingCard(
    summary: DailyBookkeepingSummary,
    currency: AppCurrency,
    onOpenBookkeeping: () -> Unit,
    onAddBookkeeping: () -> Unit,
) {
    DailySectionContainer {
        DailySectionHeader(
            icon = Icons.Outlined.LineBookkeeping,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
            title = stringResource(CoreR.string.daily_section_bookkeeping),
            onHeaderClick = onOpenBookkeeping,
            trailingAction = {
                DailyCardAddButton(onClick = onAddBookkeeping)
            },
        )

        if (summary.expenseCents > 0L || summary.incomeCents > 0L) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (summary.expenseCents > 0L) {
                    Box(
                        modifier = Modifier
                            .glassBackground(
                                style = GlassStyle.Regular,
                                shape = ThemeCorners(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                borderWidth = 0.dp,
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(
                                CoreR.string.daily_bookkeeping_expense,
                                MoneyFormat.amount(summary.expenseCents, currency),
                            ),
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                        )
                    }
                }
                if (summary.incomeCents > 0L) {
                    Box(
                        modifier = Modifier
                            .glassBackground(
                                style = GlassStyle.Regular,
                                shape = ThemeCorners(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                borderWidth = 0.dp,
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(
                                CoreR.string.daily_bookkeeping_income,
                                MoneyFormat.amount(summary.incomeCents, currency),
                            ),
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        val visibleRecords = summary.records.take(5)
        visibleRecords.forEach { rec ->
            val sign = when (rec.type) {
                BookkeepingRecordType.EXPENSE -> "-"
                BookkeepingRecordType.INCOME -> "+"
                BookkeepingRecordType.EXCLUDED -> ""
            }
            val amountColor = when (rec.type) {
                BookkeepingRecordType.INCOME -> MaterialTheme.colorScheme.onPrimaryContainer
                BookkeepingRecordType.EXPENSE -> MaterialTheme.colorScheme.onSurface
                BookkeepingRecordType.EXCLUDED -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val rowShape = ThemeCorners(14.dp)
            val contentColor = MaterialTheme.colorScheme.onSurface
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .glassBackground(
                        style = GlassStyle.Regular,
                        shape = rowShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        borderWidth = 0.dp,
                    )
                    .clickable(onClick = onOpenBookkeeping)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = rec.categoryName,
                        style = dailyItemTitleStyle(),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!rec.note.isNullOrBlank()) {
                        Text(
                            text = rec.note,
                            style = dailyItemNoteStyle(),
                            color = contentColor.copy(alpha = dailyItemNoteAlpha()),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = sign + MoneyFormat.amount(rec.amountCents, currency),
                        style = dailyItemTitleStyle().copy(fontWeight = FontWeight.Medium),
                        color = amountColor,
                        maxLines = 1,
                    )
                    Text(
                        text = formatMillisToTime(rec.happenedAt),
                        style = dailyMetaLabelStyle(),
                        color = contentColor.copy(alpha = 0.65f),
                        maxLines = 1,
                    )
                }
            }
        }

        if (summary.records.size > visibleRecords.size) {
            Text(
                text = stringResource(
                    CoreR.string.daily_bookkeeping_more_count,
                    summary.records.size - visibleRecords.size,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                modifier = Modifier
                    .clip(ThemeCorners(8.dp))
                    .clickable(onClick = onOpenBookkeeping)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════
//  5. 当日笔记卡片
// ══════════════════════════════════════════════════════════════

@Composable
private fun DailyNotesCard(
    notes: List<DailyNoteItem>,
    onOpenNote: (DailyNoteItem) -> Unit,
    onCreateNote: () -> Unit,
) {
    DailySectionContainer {
        DailySectionHeader(
            icon = Icons.Outlined.LineNote,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            title = stringResource(CoreR.string.daily_section_notes),
            badgeText = notes.size.toString(),
            onHeaderClick = onCreateNote,
            trailingAction = {
                DailyCardAddButton(onClick = onCreateNote)
            },
        )

        notes.forEach { note ->
            val rowShape = ThemeCorners(14.dp)
            val contentColor = MaterialTheme.colorScheme.onSurface
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .glassBackground(
                        style = GlassStyle.Regular,
                        shape = rowShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        borderWidth = 0.dp,
                    )
                    .clickable { onOpenNote(note) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = note.title,
                        style = dailyItemTitleStyle(),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (note.requiresAuth) {
                        Icon(
                            imageVector = Icons.Outlined.LineLock,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = contentColor.copy(alpha = 0.65f),
                        )
                    }
                    Text(
                        text = formatMillisToTime(note.updatedAt),
                        style = dailyMetaLabelStyle(),
                        color = contentColor.copy(alpha = 0.65f),
                        maxLines = 1,
                    )
                }
                if (note.preview.isNotBlank() && !note.requiresAuth) {
                    Text(
                        text = note.preview,
                        style = dailyItemNoteStyle(),
                        color = contentColor.copy(alpha = dailyItemNoteAlpha()),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════
//  6. 时光 · 倒数日卡片
// ══════════════════════════════════════════════════════════════

@Composable
private fun DailyLifetimeCard(
    countdowns: List<DailyCountdownItem>,
    onOpenLifetime: () -> Unit,
    onOpenCountdown: (Long) -> Unit,
) {
    DailySectionContainer {
        DailySectionHeader(
            icon = Icons.Outlined.LineLifetime,
            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
            title = stringResource(CoreR.string.daily_section_lifetime),
            onHeaderClick = onOpenLifetime,
        )

        countdowns.forEach { cd ->
            val rowShape = ThemeCorners(14.dp)
            val badgeBg = if (cd.isToday) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            }
            val badgeFg = if (cd.isToday) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            }
            val statusText = when {
                cd.nextOccurrence == null -> stringResource(CoreR.string.daily_countdown_date_tbd)
                cd.isToday -> stringResource(CoreR.string.daily_countdown_today)
                cd.isPast -> stringResource(CoreR.string.daily_countdown_days_passed, cd.daysUntil.toInt())
                else -> stringResource(CoreR.string.daily_countdown_days_left, cd.daysUntil.toInt())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .glassBackground(
                        style = GlassStyle.Regular,
                        shape = rowShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        borderWidth = 0.dp,
                    )
                    .clickable { onOpenCountdown(cd.id) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (cd.isToday) Icons.Outlined.LineCelebration else Icons.Outlined.LineHourglass,
                    contentDescription = null,
                    modifier = Modifier.size(DailyCheckIconSize),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = localizedPresetEventName(cd.name, cd.isPreset),
                    style = dailyItemTitleStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .glassBackground(
                            style = GlassStyle.Thick,
                            shape = ThemeCorners(50),
                            color = badgeBg,
                            borderWidth = 0.dp,
                        )
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = statusText,
                        style = dailyMetaLabelStyle(),
                        color = badgeFg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════
//  7. 当日清静空态卡片
// ══════════════════════════════════════════════════════════════

@Composable
private fun DailyQuietDayCard(
    onCreateNote: () -> Unit,
    onQuickAddTodo: () -> Unit,
    onQuickAddWeight: () -> Unit,
    onAddBookkeeping: () -> Unit,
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
                .padding(horizontal = AppTheme.dimens.cardContentPadding, vertical = 24.dp),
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
                    imageVector = Icons.Outlined.LineToday,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = stringResource(CoreR.string.daily_empty_title),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(CoreR.string.daily_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                QuickStartActionChip(
                    label = stringResource(CoreR.string.daily_quick_weight),
                    onClick = onQuickAddWeight,
                )
                QuickStartActionChip(
                    label = stringResource(CoreR.string.daily_quick_note),
                    onClick = onCreateNote,
                )
                QuickStartActionChip(
                    label = stringResource(CoreR.string.daily_quick_todo),
                    onClick = onQuickAddTodo,
                )
                QuickStartActionChip(
                    label = stringResource(CoreR.string.daily_quick_bookkeeping),
                    onClick = onAddBookkeeping,
                )
            }
        }
    }
}

@Composable
private fun QuickStartActionChip(
    label: String,
    onClick: () -> Unit,
) {
    val shape = ThemeCorners(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .glassBackground(
                style = GlassStyle.Medium,
                shape = shape,
                color = MaterialTheme.colorScheme.primaryContainer,
                borderWidth = 0.dp,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMediumEmphasized,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
        )
    }
}

// ══════════════════════════════════════════════════════════════
//  共享分组容器与标题头（极简扁平：无外层卡片框与图标底框）
// ══════════════════════════════════════════════════════════════

@Composable
private fun DailySectionContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.pageHorizontal)
            // 分组之间靠顶距拉开：与组内 8dp 形成清晰归属感
            .padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

@Composable
private fun DailySectionHeader(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    badgeText: String? = null,
    onHeaderClick: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(ThemeCorners(12.dp))
                .clickable(onClick = onHeaderClick)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = iconTint,
            )
            Text(
                text = title,
                // 全应用统一分组标题基线：titleSmallEmphasized（14sp SemiBold）+ onSurfaceVariant
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!badgeText.isNullOrBlank()) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        trailingAction?.invoke()
    }
}

@Composable
private fun DailyCardAddButton(
    onClick: () -> Unit,
) {
    GlassIconButton(
        onClick = onClick,
        showBackground = false,
    ) {
        Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = stringResource(CoreR.string.nav_add),
            modifier = Modifier.size(18.dp),
        )
    }
}

internal val DailyCheckIconSize: Dp = 18.dp
private val DailyCheckTouchSize: Dp = 36.dp
private const val MAX_VISIBLE_DAILY_TODOS = 5
private const val DAILY_FIRST_LINE_GLYPH_CENTER_RATIO = 0.37f

/** 与待办事项卡片列表对齐的正文标题样式（14sp 常规体）。 */
@Composable
internal fun dailyItemTitleStyle(): TextStyle = MaterialTheme.typography.bodyMedium

/** 与待办事项卡片列表对齐的备注/副文案样式（11sp 淡色）。 */
@Composable
internal fun dailyItemNoteStyle(): TextStyle = MaterialTheme.typography.labelSmall

/** 与待办事项对齐的元信息小号字（时间、逾期、倒数日等，labelSmall × 0.85）。 */
@Composable
internal fun dailyMetaLabelStyle(): TextStyle =
    MaterialTheme.typography.labelSmall.copy(
        fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.85f,
    )

internal fun dailyItemContentAlpha(isCompleted: Boolean = false): Float =
    if (isCompleted) 0.45f else 1f

internal fun dailyItemNoteAlpha(isCompleted: Boolean = false): Float =
    0.55f * dailyItemContentAlpha(isCompleted)

internal fun dailyCheckAlpha(isCompleted: Boolean): Float =
    if (isCompleted) 0.45f else 0.68f

@Composable
internal fun RowScope.dailyFirstLineCenterAligned(
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
): Modifier {
    val glyphCenterAboveBaselinePx = with(LocalDensity.current) {
        textStyle.fontSize.toPx() * DAILY_FIRST_LINE_GLYPH_CENTER_RATIO
    }
    return modifier.alignBy { measured ->
        (measured.measuredHeight / 2f + glyphCenterAboveBaselinePx).roundToInt()
    }
}

private fun Modifier.compactVerticalLayout(reportedHeight: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val layoutHeight = reportedHeight.roundToPx().coerceAtMost(placeable.height)
        layout(placeable.width, layoutHeight) {
            placeable.placeRelative(0, (layoutHeight - placeable.height) / 2)
        }
    }

internal fun formatMillisToTime(millis: Long): String {
    return Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(DailyTimeFormatter)
}
