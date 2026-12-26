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
 */

package com.wanbaohe.app.daily.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shifenmiao.marktodo.components.QuickAddTodoSheet
import com.wanbaohe.app.daily.component.DailyHubComponent
import com.wanbaohe.app.daily.model.DailyFilterType
import com.wanbaohe.app.daily.model.DailyTimeScope
import com.wanbaohe.app.daily.model.DailyTimelineKind
import com.wanbaohe.app.daily.model.DailyViewMode
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen

private val DualPaneDashboardMinWidth = 820.dp

/**
 * 首页「日常」Tab 根视图：
 * - 懒激活 [DailyHubComponent]，切入本页才开始订阅各模块数据库 Flow；
 * - 手机与窄分屏保持精简 2 层单栏（今日时光卡 + 单行快记胶囊），大幅抬升正文可见区；
 * - Pad 宽画布（可用宽度 >= 820dp，例如收拢 AI 助手栏或超大屏）自动切入 42% / 58% 双栏仪表盘。
 */
@Composable
fun DailyTabScreen(
    component: DailyHubComponent,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(component) {
        component.activate()
    }

    val state by component.uiState.collectAsState()
    val onNavigate = LocalOnNavigate.current
    LaunchedEffect(component, onNavigate) {
        component.bindNavigate(onNavigate)
    }
    val listState = rememberLazyListState()
    val leftPaneState = rememberLazyListState()
    val rightPaneState = rememberLazyListState()
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

    var showQuickWeightSheet by remember { mutableStateOf(false) }

    val openQuickAddTodo: () -> Unit = { component.quickAddTodoComponent.open() }

    val handleQuickAction: (DailyQuickAction) -> Unit = { action ->
        when (action) {
            DailyQuickAction.WEIGHT -> showQuickWeightSheet = true
            DailyQuickAction.NOTE -> onNavigate(Screen.CreateNote())
            DailyQuickAction.TODO -> openQuickAddTodo()
            DailyQuickAction.BOOKKEEPING -> onNavigate(
                Screen.Bookkeeping(Screen.Bookkeeping.Type.AddRecord())
            )
            DailyQuickAction.HABIT -> onNavigate(Screen.HabitTracker())
            DailyQuickAction.LIFETIME -> onNavigate(Screen.LifeTime)
            DailyQuickAction.SCHEDULE -> onNavigate(
                Screen.Schedule(focusDateMillis = component.selectedDateAnchorMillis())
            )
            DailyQuickAction.CALENDAR -> {
                val d = state.selectedDate
                onNavigate(
                    Screen.Calendar(
                        Screen.Calendar.Type.CalendarView(d.year, d.monthValue, d.dayOfMonth)
                    )
                )
            }
            DailyQuickAction.HEALTH -> onNavigate(Screen.RecordCenter())
        }
    }

    val showTimeline = state.viewMode == DailyViewMode.TIMELINE ||
        state.timeScope == DailyTimeScope.ALL_RECENT

    val totalGoalUnits = state.habits.size + state.todos.size
    val doneGoalUnits = state.habitsDoneCount + state.todos.count { it.isCompleted }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // 仅在 ALL 视图且可用宽度 >= 820dp 时展开双栏仪表盘；单类筛选（如 Habits / Health / To-Do）
        // 自动切回整宽单栏，彻底避免一侧空白、另一侧误弹空态卡。
        val useDualPaneDashboard = maxWidth >= DualPaneDashboardMinWidth &&
            !showTimeline &&
            state.filterType == DailyFilterType.ALL

        if (useDualPaneDashboard) {
            Row(modifier = Modifier.fillMaxSize()) {
                // 左栏（42%）：今日时光卡 + 快记胶囊 + 习惯打卡 + 体重健康
                LazyColumn(
                    state = leftPaneState,
                    cacheWindow = cacheWindow,
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "daily_date_header", contentType = "daily_date_header") {
                        DailyDateHeader(
                            selectedDate = state.selectedDate,
                            today = state.today,
                            timeScope = state.timeScope,
                            viewMode = state.viewMode,
                            calendarInfo = state.calendarInfo,
                            activeEpochDays = state.activeEpochDays,
                            doneGoalCount = doneGoalUnits,
                            totalGoalCount = totalGoalUnits,
                            onSelectDate = component::selectDate,
                            onSelectToday = component::selectToday,
                            onSelectAllRecent = component::selectAllRecentScope,
                            onToggleViewMode = component::toggleViewMode,
                            onOpenCalendar = { date ->
                                onNavigate(
                                    Screen.Calendar(
                                        Screen.Calendar.Type.CalendarView(date.year, date.monthValue, date.dayOfMonth)
                                    )
                                )
                            },
                        )
                    }

                    item(key = "daily_quick_actions", contentType = "daily_quick_actions") {
                        DailyQuickActionsBar(
                            onActionClick = handleQuickAction,
                            wrapInFlow = true,
                        )
                    }

                    dailyGroupedSectionItems(
                        state = state,
                        paneScope = DailyPaneScope.LEFT,
                        onToggleHabit = component::toggleHabitCheckIn,
                        onOpenHabits = { onNavigate(Screen.HabitTracker()) },
                        onAddHabit = { onNavigate(Screen.HabitTracker(Screen.HabitTracker.Type.Edit())) },
                        onToggleTodo = component::toggleTodoComplete,
                        onOpenTodos = { onNavigate(Screen.MarkTodoRouter()) },
                        onOpenTodoDetail = { todo ->
                            onNavigate(
                                Screen.MarkTodoRouter(
                                    Screen.MarkTodoRouter.MarkTodoType.TodoDetail(
                                        taskId = todo.id,
                                        categoryId = todo.categoryId,
                                    )
                                )
                            )
                        },
                        onQuickAddTodo = openQuickAddTodo,
                        onOpenSchedule = { millis -> onNavigate(Screen.Schedule(focusDateMillis = millis)) },
                        onQuickAddWeight = { showQuickWeightSheet = true },
                        onOpenHealthType = { key ->
                            onNavigate(Screen.RecordCenter(Screen.RecordCenter.Type.RecordList(key)))
                        },
                        onOpenHealthHome = { onNavigate(Screen.RecordCenter()) },
                        onOpenBookkeeping = { onNavigate(Screen.Bookkeeping()) },
                        onAddBookkeeping = {
                            onNavigate(Screen.Bookkeeping(Screen.Bookkeeping.Type.AddRecord()))
                        },
                        onOpenNote = { note -> component.openNote(note, onNavigate) },
                        onCreateNote = { onNavigate(Screen.CreateNote()) },
                        onOpenLifetime = { onNavigate(Screen.LifeTime) },
                        onOpenCountdown = { id -> onNavigate(Screen.LifeTimeCountdownDetail(id)) },
                    )
                }

                // 右栏（58%）：临期/倒数横条 + 类型筛选 + 待办日程 + 账单 + 笔记 + 时光
                LazyColumn(
                    state = rightPaneState,
                    cacheWindow = cacheWindow,
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.expiringItems.isNotEmpty() || state.bannerCountdowns.isNotEmpty()) {
                        item(key = "daily_highlights", contentType = "daily_highlights") {
                            DailyHighlightsStrip(
                                expiringItems = state.expiringItems,
                                countdowns = state.bannerCountdowns,
                                onOpenHousehold = { onNavigate(Screen.HouseholdItems()) },
                                onOpenCountdown = { id -> onNavigate(Screen.LifeTimeCountdownDetail(id)) },
                            )
                        }
                    }

                    item(key = "daily_type_filter", contentType = "daily_type_filter") {
                        DailyTypeFilterBar(
                            selectedFilter = state.filterType,
                            onSelectFilter = component::selectFilter,
                        )
                    }

                    dailyGroupedSectionItems(
                        state = state,
                        paneScope = DailyPaneScope.RIGHT,
                        onToggleHabit = component::toggleHabitCheckIn,
                        onOpenHabits = { onNavigate(Screen.HabitTracker()) },
                        onAddHabit = { onNavigate(Screen.HabitTracker(Screen.HabitTracker.Type.Edit())) },
                        onToggleTodo = component::toggleTodoComplete,
                        onOpenTodos = { onNavigate(Screen.MarkTodoRouter()) },
                        onOpenTodoDetail = { todo ->
                            onNavigate(
                                Screen.MarkTodoRouter(
                                    Screen.MarkTodoRouter.MarkTodoType.TodoDetail(
                                        taskId = todo.id,
                                        categoryId = todo.categoryId,
                                    )
                                )
                            )
                        },
                        onQuickAddTodo = openQuickAddTodo,
                        onOpenSchedule = { millis -> onNavigate(Screen.Schedule(focusDateMillis = millis)) },
                        onQuickAddWeight = { showQuickWeightSheet = true },
                        onOpenHealthType = { key ->
                            onNavigate(Screen.RecordCenter(Screen.RecordCenter.Type.RecordList(key)))
                        },
                        onOpenHealthHome = { onNavigate(Screen.RecordCenter()) },
                        onOpenBookkeeping = { onNavigate(Screen.Bookkeeping()) },
                        onAddBookkeeping = {
                            onNavigate(Screen.Bookkeeping(Screen.Bookkeeping.Type.AddRecord()))
                        },
                        onOpenNote = { note -> component.openNote(note, onNavigate) },
                        onCreateNote = { onNavigate(Screen.CreateNote()) },
                        onOpenLifetime = { onNavigate(Screen.LifeTime) },
                        onOpenCountdown = { id -> onNavigate(Screen.LifeTimeCountdownDetail(id)) },
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                cacheWindow = cacheWindow,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "daily_date_header", contentType = "daily_date_header") {
                    DailyDateHeader(
                        selectedDate = state.selectedDate,
                        today = state.today,
                        timeScope = state.timeScope,
                        viewMode = state.viewMode,
                        calendarInfo = state.calendarInfo,
                        activeEpochDays = state.activeEpochDays,
                        doneGoalCount = doneGoalUnits,
                        totalGoalCount = totalGoalUnits,
                        onSelectDate = component::selectDate,
                        onSelectToday = component::selectToday,
                        onSelectAllRecent = component::selectAllRecentScope,
                        onToggleViewMode = component::toggleViewMode,
                        onOpenCalendar = { date ->
                            onNavigate(
                                Screen.Calendar(
                                    Screen.Calendar.Type.CalendarView(date.year, date.monthValue, date.dayOfMonth)
                                )
                            )
                        },
                    )
                }

                item(key = "daily_quick_actions", contentType = "daily_quick_actions") {
                    DailyQuickActionsBar(onActionClick = handleQuickAction)
                }

                if (state.expiringItems.isNotEmpty() || state.bannerCountdowns.isNotEmpty()) {
                    item(key = "daily_highlights", contentType = "daily_highlights") {
                        DailyHighlightsStrip(
                            expiringItems = state.expiringItems,
                            countdowns = state.bannerCountdowns,
                            onOpenHousehold = { onNavigate(Screen.HouseholdItems()) },
                            onOpenCountdown = { id -> onNavigate(Screen.LifeTimeCountdownDetail(id)) },
                        )
                    }
                }

                item(key = "daily_type_filter", contentType = "daily_type_filter") {
                    DailyTypeFilterBar(
                        selectedFilter = state.filterType,
                        onSelectFilter = component::selectFilter,
                    )
                }

                if (showTimeline) {
                    dailyTimelineSectionItems(
                        state = state,
                        onToggleHabit = component::toggleHabitCheckIn,
                        onToggleTodo = component::toggleTodoComplete,
                        onEntryClick = { entry ->
                            when (entry.kind) {
                                DailyTimelineKind.HABIT -> onNavigate(Screen.HabitTracker())
                                DailyTimelineKind.TODO -> {
                                    val todo = entry.todoItem
                                    if (todo != null) {
                                        onNavigate(
                                            Screen.MarkTodoRouter(
                                                Screen.MarkTodoRouter.MarkTodoType.TodoDetail(
                                                    taskId = todo.id,
                                                    categoryId = todo.categoryId,
                                                )
                                            )
                                        )
                                    } else {
                                        onNavigate(Screen.MarkTodoRouter())
                                    }
                                }
                                DailyTimelineKind.SCHEDULE -> onNavigate(
                                    Screen.Schedule(focusDateMillis = entry.scheduleStartMillis)
                                )
                                DailyTimelineKind.BOOKKEEPING -> onNavigate(Screen.Bookkeeping())
                                DailyTimelineKind.HEALTH -> {
                                    val key = entry.healthTypeKey
                                    if (!key.isNullOrBlank()) {
                                        onNavigate(
                                            Screen.RecordCenter(Screen.RecordCenter.Type.RecordList(key))
                                        )
                                    } else {
                                        onNavigate(Screen.RecordCenter())
                                    }
                                }
                                DailyTimelineKind.NOTE -> {
                                    entry.noteItem?.let { note -> component.openNote(note, onNavigate) }
                                }
                                DailyTimelineKind.LIFETIME -> {
                                    val id = entry.countdownId
                                    if (id != null) {
                                        onNavigate(Screen.LifeTimeCountdownDetail(id))
                                    } else {
                                        onNavigate(Screen.LifeTime)
                                    }
                                }
                            }
                        },
                    )
                } else {
                    dailyGroupedSectionItems(
                        state = state,
                        paneScope = DailyPaneScope.ALL,
                        onToggleHabit = component::toggleHabitCheckIn,
                        onOpenHabits = { onNavigate(Screen.HabitTracker()) },
                        onAddHabit = { onNavigate(Screen.HabitTracker(Screen.HabitTracker.Type.Edit())) },
                        onToggleTodo = component::toggleTodoComplete,
                        onOpenTodos = { onNavigate(Screen.MarkTodoRouter()) },
                        onOpenTodoDetail = { todo ->
                            onNavigate(
                                Screen.MarkTodoRouter(
                                    Screen.MarkTodoRouter.MarkTodoType.TodoDetail(
                                        taskId = todo.id,
                                        categoryId = todo.categoryId,
                                    )
                                )
                            )
                        },
                        onQuickAddTodo = openQuickAddTodo,
                        onOpenSchedule = { millis -> onNavigate(Screen.Schedule(focusDateMillis = millis)) },
                        onQuickAddWeight = { showQuickWeightSheet = true },
                        onOpenHealthType = { key ->
                            onNavigate(Screen.RecordCenter(Screen.RecordCenter.Type.RecordList(key)))
                        },
                        onOpenHealthHome = { onNavigate(Screen.RecordCenter()) },
                        onOpenBookkeeping = { onNavigate(Screen.Bookkeeping()) },
                        onAddBookkeeping = {
                            onNavigate(Screen.Bookkeeping(Screen.Bookkeeping.Type.AddRecord()))
                        },
                        onOpenNote = { note -> component.openNote(note, onNavigate) },
                        onCreateNote = { onNavigate(Screen.CreateNote()) },
                        onOpenLifetime = { onNavigate(Screen.LifeTime) },
                        onOpenCountdown = { id -> onNavigate(Screen.LifeTimeCountdownDetail(id)) },
                    )
                }
            }
        }
    }

    if (showQuickWeightSheet) {
        DailyQuickWeightSheet(
            latestWeightText = state.weightOverview.latestText,
            onSave = { weightKg, note ->
                component.quickAddWeight(weightKg, note) { success ->
                    if (success) showQuickWeightSheet = false
                }
            },
            onDismiss = { showQuickWeightSheet = false },
        )
    }

    QuickAddTodoSheet(
        component = component.quickAddTodoComponent,
        onAddCategory = {
            onNavigate(
                Screen.MarkTodoRouter(Screen.MarkTodoRouter.MarkTodoType.AddCategory())
            )
        },
    )
}
