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

package com.wanbaohe.app.daily.component

import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.common.handle.HandleEvent
import com.shifenmiao.common.handle.ItemResourceResolver
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.bookkeeping.model.BookkeepingRecordWithCategory
import com.shifenmiao.database.bookkeeping.repo.BookkeepingRepository
import com.shifenmiao.database.habit.entity.HabitCheckInEntity
import com.shifenmiao.database.habit.entity.HabitEntity
import com.shifenmiao.database.habit.repo.HabitRepository
import com.shifenmiao.database.household.entity.HouseholdItemEntity
import com.shifenmiao.database.household.repo.HouseholdRepository
import com.shifenmiao.database.item.entity.ItemWithCategories
import com.shifenmiao.database.item.entity.requiresAuth
import com.shifenmiao.database.marktodo.entity.MarkTodoTaskEntity
import com.shifenmiao.database.marktodo.repo.MarkTodoRepository
import com.shifenmiao.database.recordcenter.entity.HealthRecordEntity
import com.shifenmiao.database.recordcenter.repo.HealthRecordRepository
import com.shifenmiao.database.schedule.entity.ScheduleEventEntity
import com.shifenmiao.database.schedule.repo.ScheduleRepository
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.lifetime.data.CountdownEventRepository
import com.shifenmiao.lifetime.domain.CountdownCalculator
import com.shifenmiao.lifetime.domain.model.CountdownEvent
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.money.AppCurrency
import com.shifenmiao.model.money.MoneyFormat
import com.shifenmiao.model.todo.MarkTodoServiceInterface
import com.shifenmiao.model.todo.TaskInput
import com.shifenmiao.storage.AppSharedStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.resource.ResourceManager
import com.wanbaohe.app.daily.data.DailyCalendarInfoProvider
import com.wanbaohe.app.daily.model.DailyBookkeepingItem
import com.wanbaohe.app.daily.model.DailyBookkeepingSummary
import com.wanbaohe.app.daily.model.DailyCountdownItem
import com.wanbaohe.app.daily.model.DailyExpiringItem
import com.wanbaohe.app.daily.model.DailyFilterType
import com.wanbaohe.app.daily.model.DailyHabitItem
import com.wanbaohe.app.daily.model.DailyHealthItem
import com.wanbaohe.app.daily.model.DailyNoteItem
import com.wanbaohe.app.daily.model.DailyScheduleItem
import com.wanbaohe.app.daily.model.DailyTimeScope
import com.wanbaohe.app.daily.model.DailyTimelineEntry
import com.wanbaohe.app.daily.model.DailyTimelineKind
import com.wanbaohe.app.daily.model.DailyTodoItem
import com.wanbaohe.app.daily.model.DailyUiState
import com.wanbaohe.app.daily.model.DailyViewMode
import com.wanbaohe.app.daily.model.DailyWeightOverview
import com.wanbaohe.bookkeeping.model.BookkeepingRecordType
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.habittracker.model.HabitRepeat
import com.wanbaohe.habittracker.service.HabitService
import com.wanbaohe.recordcenter.model.RecordFieldsCodec
import com.wanbaohe.recordcenter.registry.RecordTypeCatalog
import com.wanbaohe.recordcenter.registry.definitions.WeightRecordType
import com.wanbaohe.recordcenter.screen.util.formatRecordValueParts
import com.wanbaohe.recordcenter.service.RecordCenterService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 首页「日常」Tab 聚合组件。
 *
 * 性能设计：
 * - 懒激活：仅当用户切到「日常」Tab 触发 [activate] 时才订阅数据库 Flow，不影响首页默认「工具」Tab 冷启动。
 * - 所有聚合计算与日期过滤均在 [Dispatchers.IO] 执行，主线程仅接收不可变 [DailyUiState]。
 * - 所有写操作统一委托给对应模块的 Service（[HabitService] / [MarkTodoServiceInterface] / [RecordCenterService]），
 *   自动保持校验、提醒和 ActivityLog 审计一致。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DailyHubComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    private val appDatabase: AppDatabase,
    private val habitRepository: HabitRepository,
    private val habitService: HabitService,
    private val markTodoRepository: MarkTodoRepository,
    private val markTodoService: MarkTodoServiceInterface,
    private val scheduleRepository: ScheduleRepository,
    private val bookkeepingRepository: BookkeepingRepository,
    private val healthRecordRepository: HealthRecordRepository,
    private val recordCenterService: RecordCenterService,
    private val recordTypeCatalog: RecordTypeCatalog,
    private val countdownEventRepository: CountdownEventRepository,
    private val countdownCalculator: CountdownCalculator,
    private val householdRepository: HouseholdRepository,
    private val calendarInfoProvider: DailyCalendarInfoProvider,
    resourceManager: ResourceManager,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext), ResourceManager by resourceManager {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private val _timeScope = MutableStateFlow(DailyTimeScope.SINGLE_DAY)
    private val _viewMode = MutableStateFlow(DailyViewMode.GROUPED)
    private val _filterType = MutableStateFlow(DailyFilterType.ALL)

    private val _uiState = MutableStateFlow(
        DailyUiState(
            selectedDate = _selectedDate.value,
            today = LocalDate.now(),
            calendarInfo = calendarInfoProvider.getInfo(_selectedDate.value),
            currency = AppSharedStorage.currency.value,
        )
    )
    val uiState: StateFlow<DailyUiState> = _uiState.asStateFlow()

    private val activated = AtomicBoolean(false)

    /** 切入「日常」Tab 时懒启动数据订阅，避免影响首页冷启动。 */
    fun activate() {
        if (!activated.compareAndSet(false, true)) return
        observeAggregatedDailyData()
    }

    // ── 视图控制 ──────────────────────────────────────────

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        _timeScope.value = DailyTimeScope.SINGLE_DAY
    }

    fun selectToday() {
        _selectedDate.value = LocalDate.now()
        _timeScope.value = DailyTimeScope.SINGLE_DAY
    }

    fun selectAllRecentScope() {
        _timeScope.value = DailyTimeScope.ALL_RECENT
        _viewMode.value = DailyViewMode.TIMELINE
    }

    fun toggleViewMode() {
        val next = when (_viewMode.value) {
            DailyViewMode.GROUPED -> DailyViewMode.TIMELINE
            DailyViewMode.TIMELINE -> {
                if (_timeScope.value == DailyTimeScope.ALL_RECENT) {
                    _timeScope.value = DailyTimeScope.SINGLE_DAY
                }
                DailyViewMode.GROUPED
            }
        }
        _viewMode.value = next
    }

    fun selectFilter(filter: DailyFilterType) {
        _filterType.value = filter
    }

    fun selectedDateAnchorMillis(): Long {
        val date = _selectedDate.value
        val zone = ZoneId.systemDefault()
        return if (date == LocalDate.now()) {
            System.currentTimeMillis()
        } else {
            date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
        }
    }

    // ── 原地写操作（经 Service 层落库并记审计日志） ──────────────

    fun toggleHabitCheckIn(habitId: String) {
        val targetEpochDay = _selectedDate.value.toEpochDay()
        val currentlyChecked = _uiState.value.habits.firstOrNull { it.id == habitId }?.isChecked == true
        componentScope.launch(Dispatchers.IO) {
            if (currentlyChecked) {
                habitService.uncheckIn(habitId = habitId, epochDay = targetEpochDay)
            } else {
                habitService.checkIn(
                    habitId = habitId,
                    epochDay = targetEpochDay,
                    actor = HabitService.ACTOR_USER,
                )
            }
        }
    }

    fun toggleTodoComplete(todo: DailyTodoItem) {
        componentScope.launch(Dispatchers.IO) {
            markTodoService.toggleTaskComplete(
                taskId = todo.id,
                isCompleted = !todo.isCompleted,
                taskTitle = todo.title,
                source = SOURCE_DAILY_UI,
            )
        }
    }

    fun quickAddTodo(
        title: String,
        priority: Int,
        onFinished: (Boolean) -> Unit = {},
    ) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) {
            onFinished(false)
            return
        }
        val dueMillis = selectedDateEndOfDayMillis(_selectedDate.value)
        componentScope.launch(Dispatchers.IO) {
            val result = markTodoService.createTask(
                input = TaskInput(
                    categoryId = null,
                    title = trimmed,
                    note = null,
                    dueDateMillis = dueMillis,
                    tags = emptyList(),
                    priority = priority.coerceIn(0, 2),
                    hasDueTime = false,
                ),
                source = SOURCE_DAILY_UI,
            )
            val ok = result.isSuccess
            if (ok) {
                ActionUtils.showToast(AppContext.getString(CoreR.string.daily_quick_todo_saved))
            }
            withContext(Dispatchers.Main) {
                onFinished(ok)
            }
        }
    }

    fun quickAddWeight(
        weightKg: Float,
        note: String?,
        onFinished: (Boolean) -> Unit = {},
    ) {
        val happenedAt = selectedDateAnchorMillis()
        componentScope.launch(Dispatchers.IO) {
            val result = recordCenterService.addRecord(
                typeKey = WeightRecordType.key,
                values = mapOf("value" to weightKg),
                happenedAt = happenedAt,
                note = note,
                actor = RecordCenterService.ACTOR_USER,
            )
            val ok = result.fold(
                onSuccess = {
                    val formatted = RecordFieldsCodec.formatValue(weightKg)
                    ActionUtils.showToast(
                        AppContext.getString(CoreR.string.daily_quick_weight_saved, formatted)
                    )
                    true
                },
                onFailure = {
                    ActionUtils.showToast(AppContext.getString(CoreR.string.daily_quick_weight_invalid))
                    false
                },
            )
            withContext(Dispatchers.Main) {
                onFinished(ok)
            }
        }
    }

    fun openNote(
        note: DailyNoteItem,
        onNavigate: (Screen) -> Unit,
    ) {
        componentScope.launch(Dispatchers.IO) {
            runCatching {
                appDatabase.itemEntityDao().recordClick(note.itemId, System.currentTimeMillis())
                val resource = ItemResourceResolver.resolve(
                    appDatabase = appDatabase,
                    itemId = note.itemId,
                    listType = note.rawItem.item.listType,
                )
                HandleEvent.handleCardClick(
                    context = AppContext.getContext(),
                    onNavigate = onNavigate,
                    itemWithRelation = note.rawItem,
                    resource = resource,
                )
            }.onFailure {
                ActionUtils.showToast(AppContext.getString(CoreR.string.need_update_new_version))
            }
        }
    }

    // ── 数据聚合管道 ──────────────────────────────────────────

    private fun observeAggregatedDailyData() {
        val controlsFlow: Flow<ControlSnapshot> = combine(
            _selectedDate,
            _timeScope,
            _viewMode,
            _filterType,
            AppSharedStorage.currency,
        ) { date, scope, viewMode, filter, currency ->
            ControlSnapshot(date, scope, viewMode, filter, currency)
        }

        // 查询窗口同时覆盖「选中日期所在的整月（含前后一周）」以及「最近 30 天」，
        // 保证切月选日与跨天时间轴均有准确数据与日历打点。
        val queryWindowFlow: Flow<DateWindow> = _selectedDate
            .map { selected -> computeQueryWindow(selected, LocalDate.now()) }
            .distinctUntilChanged()

        val habitsBundleFlow: Flow<HabitsBundle> = queryWindowFlow.flatMapLatest { window ->
            combine(
                habitRepository.observeHabits(),
                habitRepository.observeCheckInsBetween(window.startEpochDay, window.endEpochDay),
            ) { habits, checkIns ->
                HabitsBundle(habits, checkIns)
            }
        }

        val bookkeepingFlow: Flow<List<BookkeepingRecordWithCategory>> = queryWindowFlow.flatMapLatest { window ->
            bookkeepingRepository.observeRecordsInRange(window.startMillis, window.endMillis)
        }

        val healthBundleFlow: Flow<HealthBundle> = queryWindowFlow.flatMapLatest { window ->
            combine(
                healthRecordRepository.observeBetweenAllTypes(window.startMillis, window.endMillis),
                healthRecordRepository.observeByType(WeightRecordType.key),
            ) { rangeRecords, allWeights ->
                HealthBundle(rangeRecords, allWeights)
            }
        }

        val taskAndScheduleFlow: Flow<TaskScheduleBundle> = combine(
            markTodoRepository.observeAll(),
            scheduleRepository.observeEvents(),
        ) { tasks, schedules ->
            TaskScheduleBundle(tasks, schedules)
        }

        val notesInWindowFlow: Flow<List<ItemWithCategories>> = queryWindowFlow.flatMapLatest { window ->
            appDatabase.itemEntityDao().observeItemsByListTypeInRange(
                listType = ListItemType.NOTE.id,
                startMillis = window.startMillis,
                endMillis = window.endMillis,
            ).map { rows ->
                rows.filter { row ->
                    BaseUtils.isShowByIdString(row.item.miniProgramId) &&
                        !BaseUtils.isHiddenId(row.item.id)
                }
            }
        }

        val notesAndLifeFlow: Flow<NotesLifeBundle> = combine(
            notesInWindowFlow,
            countdownEventRepository.allCountdownsFlow,
            householdRepository.observeItems(),
        ) { notes, countdowns, householdItems ->
            NotesLifeBundle(notes, countdowns, householdItems)
        }

        val dataBundleFlow: Flow<AllDataBundle> = combine(
            habitsBundleFlow,
            taskAndScheduleFlow,
            bookkeepingFlow,
            healthBundleFlow,
            notesAndLifeFlow,
        ) { habits, taskSchedule, bookkeeping, health, notesLife ->
            AllDataBundle(
                habits = habits.habits,
                checkIns = habits.checkIns,
                tasks = taskSchedule.tasks,
                schedules = taskSchedule.schedules,
                bookkeepingRecords = bookkeeping,
                healthRecords = health.rangeRecords,
                allWeightRecords = health.allWeightRecords,
                notes = notesLife.notes,
                countdowns = notesLife.countdowns,
                householdItems = notesLife.householdItems,
            )
        }

        componentScope.launch {
            combine(controlsFlow, dataBundleFlow) { controls, data ->
                buildUiState(controls, data)
            }
                .flowOn(Dispatchers.IO)
                .collect { state ->
                    _uiState.value = state
                }
        }
    }

    private fun buildUiState(
        controls: ControlSnapshot,
        data: AllDataBundle,
    ): DailyUiState {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val selectedDate = controls.selectedDate
        val selectedEpochDay = selectedDate.toEpochDay()
        val dayStartMillis = selectedDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEndMillis = selectedDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        val recentStartEpochDay = today.minusDays(RECENT_TIMELINE_DAYS - 1L).toEpochDay()
        val recentStartMillis = today.minusDays(RECENT_TIMELINE_DAYS - 1L)
            .atStartOfDay(zone).toInstant().toEpochMilli()
        val recentEndMillis = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L

        val calendarInfo = calendarInfoProvider.getInfo(selectedDate)
        val habitById = data.habits.associateBy { it.id }

        // 1. 习惯打卡（选中日）
        val checkInsOnSelectedDay = data.checkIns
            .filter { it.dateEpochDay == selectedEpochDay }
            .associateBy { it.habitId }
        val dailyHabits = data.habits
            .filter { HabitRepeat.isDueOn(it, selectedEpochDay) || checkInsOnSelectedDay.containsKey(it.id) }
            .map { habit ->
                val checkIn = checkInsOnSelectedDay[habit.id]
                DailyHabitItem(
                    id = habit.id,
                    name = habit.name,
                    iconKey = habit.iconKey,
                    isChecked = checkIn != null,
                    checkedAt = checkIn?.checkedAt,
                )
            }
        val habitsDoneCount = dailyHabits.count { it.isChecked }

        // 2. 待办（选中日：到期/开始/完成在当天；查看今天时同时纳入已逾期未完成与无截止日期未完成项）
        val activeTasks = data.tasks.filter { it.deletedAt == null }
        val dailyTodos = activeTasks
            .mapNotNull { task -> mapTodoForSelectedDate(task, selectedDate, today, zone) }
            .sortedWith(
                compareBy<DailyTodoItem> { it.isCompleted }
                    .thenByDescending { it.isOverdue }
                    .thenByDescending { it.priority }
                    .thenBy { it.anchorMillis }
            )

        // 3. 日程（与选中日有交集）
        val dailySchedules = data.schedules
            .filter { it.startUtcMillis <= dayEndMillis && it.endUtcMillis >= dayStartMillis }
            .sortedBy { it.startUtcMillis }
            .map { event ->
                DailyScheduleItem(
                    id = event.id,
                    title = event.title,
                    location = event.location?.takeIf { it.isNotBlank() },
                    startMillis = event.startUtcMillis,
                    endMillis = event.endUtcMillis,
                    isAllDay = event.isAllDay,
                    linkedTaskId = event.linkedTaskId,
                )
            }

        // 4. 记账（选中日）
        val dayBookkeepingEntities = data.bookkeepingRecords
            .filter { it.happenedAt in dayStartMillis..dayEndMillis }
            .sortedByDescending { it.happenedAt }
        val dailyBookkeepingItems = dayBookkeepingEntities.map { it.toDailyItem() }
        val expenseCents = dayBookkeepingEntities
            .filter { !it.excludeFromStats && BookkeepingRecordType.fromCode(it.type) == BookkeepingRecordType.EXPENSE }
            .sumOf { it.amountCents }
        val incomeCents = dayBookkeepingEntities
            .filter { !it.excludeFromStats && BookkeepingRecordType.fromCode(it.type) == BookkeepingRecordType.INCOME }
            .sumOf { it.amountCents }
        val bookkeepingSummary = DailyBookkeepingSummary(
            expenseCents = expenseCents,
            incomeCents = incomeCents,
            records = dailyBookkeepingItems,
        )

        // 5. 体重与健康记录（体重重点展示最新值+涨跌+当日值；同时展示选中日全部健康测量）
        val sortedWeights = data.allWeightRecords.sortedByDescending { it.happenedAt }
        val weightOverview = buildWeightOverview(sortedWeights, dayStartMillis, dayEndMillis)
        val dayHealthRecords = data.healthRecords
            .filter { it.happenedAt in dayStartMillis..dayEndMillis }
            .sortedByDescending { it.happenedAt }
            .map { it.toDailyHealthItem() }

        // 6. 笔记（选中日创建或更新）
        val dayNotes = data.notes
            .filter { note ->
                val ts = maxOf(note.item.updatedAt, note.item.createdAt)
                ts in dayStartMillis..dayEndMillis
            }
            .map { it.toDailyNoteItem() }

        // 7. 时光倒数日（按选中日基准计算；排除 nextOccurrence == null 的待定项进入临近横幅）
        val allCountdowns = countdownCalculator.calculateAll(data.countdowns, selectedDate)
            .map { status ->
                DailyCountdownItem(
                    id = status.event.id,
                    name = status.event.name,
                    isPreset = status.event.isPreset,
                    iconKey = status.event.iconKey,
                    daysUntil = status.daysUntil,
                    isToday = status.isToday,
                    isPast = status.isPast,
                    nextOccurrence = status.nextOccurrence,
                )
            }
            .sortedBy { it.nextOccurrence == null }
        val bannerCountdowns = allCountdowns
            .filter { it.nextOccurrence != null && !it.isPast && (it.isToday || it.daysUntil <= 60L) }
            .take(3)

        // 8. 临期/已过期物品（仅 7 天内临期或已过期才提醒）
        val expiringItems = data.householdItems
            .mapNotNull { item -> mapExpiringItem(item, today, zone) }
            .sortedBy { it.daysLeft }
            .take(3)

        // 9. 活跃日期集合（用于周历条与月历打点）
        val activeDays = HashSet<Long>(64)
        data.checkIns.forEach { activeDays.add(it.dateEpochDay) }
        data.bookkeepingRecords.forEach { activeDays.add(millisToEpochDay(it.happenedAt, zone)) }
        data.healthRecords.forEach { activeDays.add(millisToEpochDay(it.happenedAt, zone)) }
        data.notes.forEach {
            activeDays.add(millisToEpochDay(maxOf(it.item.updatedAt, it.item.createdAt), zone))
        }
        activeTasks.forEach { task ->
            val anchor = task.completedAt ?: task.dueDate ?: task.startDate
            activeDays.add(millisToEpochDay(anchor, zone))
        }
        data.schedules.forEach { activeDays.add(millisToEpochDay(it.startUtcMillis, zone)) }

        // 10. 时间轴条目（支持「单日时间轴」与「近 30 天跨天时间轴」）
        val timelineEntries = buildTimelineEntries(
            scope = controls.timeScope,
            filter = controls.filterType,
            selectedDate = selectedDate,
            dayStartMillis = dayStartMillis,
            dayEndMillis = dayEndMillis,
            recentStartEpochDay = recentStartEpochDay,
            recentStartMillis = recentStartMillis,
            recentEndMillis = recentEndMillis,
            currency = controls.currency,
            habitById = habitById,
            checkIns = data.checkIns,
            tasks = activeTasks,
            schedules = data.schedules,
            bookkeepingRecords = data.bookkeepingRecords,
            healthRecords = data.healthRecords,
            notes = data.notes,
            countdowns = allCountdowns,
            zone = zone,
        )

        return DailyUiState(
            selectedDate = selectedDate,
            today = today,
            timeScope = controls.timeScope,
            viewMode = controls.viewMode,
            filterType = controls.filterType,
            calendarInfo = calendarInfo,
            currency = controls.currency,
            activeEpochDays = activeDays,
            habits = dailyHabits,
            habitsDoneCount = habitsDoneCount,
            todos = dailyTodos,
            schedules = dailySchedules,
            bookkeeping = bookkeepingSummary,
            weightOverview = weightOverview,
            healthRecords = dayHealthRecords,
            notes = dayNotes,
            bannerCountdowns = bannerCountdowns,
            countdowns = allCountdowns.take(6),
            expiringItems = expiringItems,
            timelineEntries = timelineEntries,
            isLoaded = true,
        )
    }

    private fun buildWeightOverview(
        sortedWeights: List<HealthRecordEntity>,
        dayStartMillis: Long,
        dayEndMillis: Long,
    ): DailyWeightOverview {
        val latest = sortedWeights.firstOrNull() ?: return DailyWeightOverview()
        val latestVal = RecordFieldsCodec.decode(latest.fieldsJson)["value"]
        val prevVal = sortedWeights.getOrNull(1)?.let { RecordFieldsCodec.decode(it.fieldsJson)["value"] }
        val delta = if (latestVal != null && prevVal != null) latestVal - prevVal else null

        val onSelectedDay = sortedWeights.firstOrNull { it.happenedAt in dayStartMillis..dayEndMillis }
        val selectedDayVal = onSelectedDay?.let { RecordFieldsCodec.decode(it.fieldsJson)["value"] }

        return DailyWeightOverview(
            latestValue = latestVal,
            latestText = latestVal?.let(RecordFieldsCodec::formatValue),
            latestMillis = latest.happenedAt,
            selectedDayText = selectedDayVal?.let(RecordFieldsCodec::formatValue),
            deltaFromPrevious = delta,
            hasRecordOnSelectedDay = selectedDayVal != null,
        )
    }

    private fun buildTimelineEntries(
        scope: DailyTimeScope,
        filter: DailyFilterType,
        selectedDate: LocalDate,
        dayStartMillis: Long,
        dayEndMillis: Long,
        recentStartEpochDay: Long,
        recentStartMillis: Long,
        recentEndMillis: Long,
        currency: AppCurrency,
        habitById: Map<String, HabitEntity>,
        checkIns: List<HabitCheckInEntity>,
        tasks: List<MarkTodoTaskEntity>,
        schedules: List<ScheduleEventEntity>,
        bookkeepingRecords: List<BookkeepingRecordWithCategory>,
        healthRecords: List<HealthRecordEntity>,
        notes: List<ItemWithCategories>,
        countdowns: List<DailyCountdownItem>,
        zone: ZoneId,
    ): List<DailyTimelineEntry> {
        val rangeStart = if (scope == DailyTimeScope.SINGLE_DAY) dayStartMillis else recentStartMillis
        val rangeEnd = if (scope == DailyTimeScope.SINGLE_DAY) dayEndMillis else recentEndMillis
        val selectedEpochDay = selectedDate.toEpochDay()
        val entries = mutableListOf<DailyTimelineEntry>()

        // 打卡
        if (filter == DailyFilterType.ALL || filter == DailyFilterType.HABITS) {
            checkIns
                .filter { c ->
                    if (scope == DailyTimeScope.SINGLE_DAY) {
                        c.dateEpochDay == selectedEpochDay
                    } else {
                        c.dateEpochDay >= recentStartEpochDay && c.dateEpochDay <= LocalDate.now().toEpochDay()
                    }
                }
                .forEach { checkIn ->
                    val habit = habitById[checkIn.habitId] ?: return@forEach
                    entries += DailyTimelineEntry(
                        stableId = "habit_${checkIn.id}",
                        kind = DailyTimelineKind.HABIT,
                        epochDay = checkIn.dateEpochDay,
                        timestampMillis = checkIn.checkedAt,
                        title = habit.name,
                        subtitle = AppContext.getString(CoreR.string.daily_timeline_habit_checked),
                        isCompleted = true,
                        habitId = habit.id,
                    )
                }
        }

        // 待办 & 日程
        if (filter == DailyFilterType.ALL || filter == DailyFilterType.TODOS) {
            tasks.forEach { task ->
                val anchor = task.completedAt ?: task.dueDate ?: task.startDate
                if (anchor in rangeStart..rangeEnd) {
                    val epochDay = millisToEpochDay(anchor, zone)
                    val today = LocalDate.now()
                    val taskDueDate = task.dueDate
                    val isOverdue = !task.isCompleted &&
                        taskDueDate != null &&
                        millisToLocalDate(taskDueDate, zone).isBefore(today)
                    val todoItem = DailyTodoItem(
                        id = task.id,
                        categoryId = task.categoryId,
                        title = task.title,
                        note = task.note,
                        dueDateMillis = task.dueDate,
                        hasDueTime = task.hasDueTime,
                        isCompleted = task.isCompleted,
                        completedAt = task.completedAt,
                        priority = task.priority,
                        isStarred = task.isStarred,
                        isOverdue = isOverdue,
                        anchorMillis = anchor,
                    )
                    entries += DailyTimelineEntry(
                        stableId = "todo_${task.id}",
                        kind = DailyTimelineKind.TODO,
                        epochDay = epochDay,
                        timestampMillis = anchor,
                        title = task.title,
                        subtitle = task.note?.takeIf { it.isNotBlank() }
                            ?: AppContext.getString(
                                if (task.isCompleted) CoreR.string.daily_timeline_todo_done
                                else CoreR.string.daily_timeline_todo_pending
                            ),
                        isCompleted = task.isCompleted,
                        todoItem = todoItem,
                    )
                }
            }
            schedules
                .filter { it.startUtcMillis in rangeStart..rangeEnd }
                .forEach { event ->
                    entries += DailyTimelineEntry(
                        stableId = "schedule_${event.id}",
                        kind = DailyTimelineKind.SCHEDULE,
                        epochDay = millisToEpochDay(event.startUtcMillis, zone),
                        timestampMillis = event.startUtcMillis,
                        title = event.title,
                        subtitle = event.location?.takeIf { it.isNotBlank() }
                            ?: if (event.isAllDay) AppContext.getString(CoreR.string.daily_schedule_all_day) else null,
                        scheduleStartMillis = event.startUtcMillis,
                    )
                }
        }

        // 记账
        if (filter == DailyFilterType.ALL || filter == DailyFilterType.BOOKKEEPING) {
            bookkeepingRecords
                .filter { it.happenedAt in rangeStart..rangeEnd }
                .forEach { rec ->
                    val type = BookkeepingRecordType.fromCode(rec.type)
                    val prefix = when (type) {
                        BookkeepingRecordType.EXPENSE -> "-"
                        BookkeepingRecordType.INCOME -> "+"
                        BookkeepingRecordType.EXCLUDED -> ""
                    }
                    val amountText = prefix + MoneyFormat.amount(rec.amountCents, currency)
                    val categoryLabel = rec.categoryName?.takeIf { it.isNotBlank() }
                        ?: AppContext.getString(CoreR.string.daily_quick_bookkeeping)
                    entries += DailyTimelineEntry(
                        stableId = "bk_${rec.id}",
                        kind = DailyTimelineKind.BOOKKEEPING,
                        epochDay = millisToEpochDay(rec.happenedAt, zone),
                        timestampMillis = rec.happenedAt,
                        title = categoryLabel,
                        subtitle = rec.note?.takeIf { it.isNotBlank() },
                        highlightText = amountText,
                        isPositiveHighlight = type == BookkeepingRecordType.INCOME,
                        isNegativeHighlight = type == BookkeepingRecordType.EXPENSE,
                        bookkeepingRecordId = rec.id,
                    )
                }
        }

        // 健康与体重
        if (filter == DailyFilterType.ALL || filter == DailyFilterType.HEALTH) {
            healthRecords
                .filter { it.happenedAt in rangeStart..rangeEnd }
                .forEach { rec ->
                    val item = rec.toDailyHealthItem()
                    val typeTitle = item.titleRes?.let { AppContext.getString(it) } ?: rec.type
                    val valueDisplay = if (item.unit != null) "${item.valueText} ${item.unit}" else item.valueText
                    entries += DailyTimelineEntry(
                        stableId = "health_${rec.id}",
                        kind = DailyTimelineKind.HEALTH,
                        epochDay = millisToEpochDay(rec.happenedAt, zone),
                        timestampMillis = rec.happenedAt,
                        title = typeTitle,
                        subtitle = item.note?.takeIf { it.isNotBlank() },
                        highlightText = valueDisplay,
                        healthTypeKey = rec.type,
                    )
                }
        }

        // 笔记
        if (filter == DailyFilterType.ALL || filter == DailyFilterType.NOTES) {
            notes.forEach { raw ->
                val ts = maxOf(raw.item.updatedAt, raw.item.createdAt)
                if (ts in rangeStart..rangeEnd) {
                    val noteItem = raw.toDailyNoteItem()
                    entries += DailyTimelineEntry(
                        stableId = "note_${raw.item.id}",
                        kind = DailyTimelineKind.NOTE,
                        epochDay = millisToEpochDay(ts, zone),
                        timestampMillis = ts,
                        title = noteItem.title,
                        subtitle = noteItem.preview.takeIf { it.isNotBlank() },
                        noteItem = noteItem,
                    )
                }
            }
        }

        // 时光（当日正逢纪念日/倒数日，或在时光筛选下展示）
        if (filter == DailyFilterType.ALL || filter == DailyFilterType.LIFETIME) {
            countdowns
                .filter { it.isToday }
                .forEach { cd ->
                    val noonMillis = selectedDate.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
                    entries += DailyTimelineEntry(
                        stableId = "countdown_${cd.id}_$selectedEpochDay",
                        kind = DailyTimelineKind.LIFETIME,
                        epochDay = selectedEpochDay,
                        timestampMillis = noonMillis,
                        title = cd.name,
                        subtitle = AppContext.getString(CoreR.string.daily_countdown_today),
                        countdownId = cd.id,
                        isPresetCountdown = cd.isPreset,
                    )
                }
        }

        return entries.sortedWith(
            compareByDescending<DailyTimelineEntry> { it.epochDay }
                .thenByDescending { it.timestampMillis }
        )
    }

    private fun mapTodoForSelectedDate(
        task: MarkTodoTaskEntity,
        selectedDate: LocalDate,
        today: LocalDate,
        zone: ZoneId,
    ): DailyTodoItem? {
        val dueDate = task.dueDate?.let { millisToLocalDate(it, zone) }
        val startDate = millisToLocalDate(task.startDate, zone)
        val completedDate = task.completedAt?.let { millisToLocalDate(it, zone) }

        val matchesSelectedDay = when {
            completedDate == selectedDate -> true
            dueDate == selectedDate -> true
            dueDate == null && startDate == selectedDate -> true
            // 查看「今天」时：把已逾期未完成和无截止日期的近期未完成项收纳进来，避免漏办
            selectedDate == today && !task.isCompleted && dueDate != null && dueDate.isBefore(today) -> true
            selectedDate == today && !task.isCompleted && dueDate == null -> true
            else -> false
        }
        if (!matchesSelectedDay) return null

        val isOverdue = !task.isCompleted && dueDate != null && dueDate.isBefore(today)
        val anchor = task.completedAt ?: task.dueDate ?: task.startDate
        return DailyTodoItem(
            id = task.id,
            categoryId = task.categoryId,
            title = task.title,
            note = task.note?.takeIf { it.isNotBlank() },
            dueDateMillis = task.dueDate,
            hasDueTime = task.hasDueTime,
            isCompleted = task.isCompleted,
            completedAt = task.completedAt,
            priority = task.priority,
            isStarred = task.isStarred,
            isOverdue = isOverdue,
            anchorMillis = anchor,
        )
    }

    private fun mapExpiringItem(
        item: HouseholdItemEntity,
        today: LocalDate,
        zone: ZoneId,
    ): DailyExpiringItem? {
        val expireAt = item.expireAt ?: return null
        val expireDate = millisToLocalDate(expireAt, zone)
        val daysLeft = ChronoUnit.DAYS.between(today, expireDate)
        if (daysLeft > EXPIRING_ALERT_DAYS) return null
        return DailyExpiringItem(
            id = item.id,
            name = item.name,
            daysLeft = daysLeft,
            isExpired = daysLeft < 0L,
            isToday = daysLeft == 0L,
        )
    }

    private fun BookkeepingRecordWithCategory.toDailyItem(): DailyBookkeepingItem {
        return DailyBookkeepingItem(
            id = id,
            categoryName = categoryName?.takeIf { it.isNotBlank() }
                ?: AppContext.getString(CoreR.string.daily_quick_bookkeeping),
            categoryIconKey = categoryIconKey,
            type = BookkeepingRecordType.fromCode(type),
            amountCents = amountCents,
            note = note?.takeIf { it.isNotBlank() },
            happenedAt = happenedAt,
        )
    }

    private fun HealthRecordEntity.toDailyHealthItem(): DailyHealthItem {
        val definition = recordTypeCatalog.byKey(type)
        val (valueText, unit) = if (definition != null) {
            formatRecordValueParts(definition, fieldsJson)
        } else {
            val firstVal = RecordFieldsCodec.decode(fieldsJson).values.firstOrNull()
            (firstVal?.let(RecordFieldsCodec::formatValue).orEmpty()) to null
        }
        return DailyHealthItem(
            id = id,
            typeKey = type,
            titleRes = definition?.titleRes,
            valueText = valueText,
            unit = unit,
            note = note?.takeIf { it.isNotBlank() },
            happenedAt = happenedAt,
            isWeight = type == WeightRecordType.key,
        )
    }

    private fun ItemWithCategories.toDailyNoteItem(): DailyNoteItem {
        val cleanPreview = item.description
            .replace(HTML_TAG_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
        return DailyNoteItem(
            itemId = item.id,
            title = item.title.ifBlank { AppContext.getString(CoreR.string.daily_quick_note) },
            preview = cleanPreview,
            categoryNames = categories.mapNotNull { it.name.takeIf(String::isNotBlank) }.take(2),
            updatedAt = maxOf(item.updatedAt, item.createdAt),
            requiresAuth = requiresAuth,
            rawItem = this,
        )
    }

    private fun computeQueryWindow(selected: LocalDate, today: LocalDate): DateWindow {
        val zone = ZoneId.systemDefault()
        val ym = YearMonth.from(selected)
        val monthStart = ym.atDay(1).minusDays(7)
        val monthEnd = ym.atEndOfMonth().plusDays(7)
        val recentStart = today.minusDays(RECENT_TIMELINE_DAYS.toLong())
        val recentEnd = today.plusDays(7)
        val start = if (monthStart.isBefore(recentStart)) monthStart else recentStart
        val end = if (monthEnd.isAfter(recentEnd)) monthEnd else recentEnd
        return DateWindow(
            startEpochDay = start.toEpochDay(),
            endEpochDay = end.toEpochDay(),
            startMillis = start.atStartOfDay(zone).toInstant().toEpochMilli(),
            endMillis = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L,
        )
    }

    private fun selectedDateEndOfDayMillis(date: LocalDate): Long {
        val zone = ZoneId.systemDefault()
        return date.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
    }

    private fun millisToLocalDate(millis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    private fun millisToEpochDay(millis: Long, zone: ZoneId): Long =
        millisToLocalDate(millis, zone).toEpochDay()

    private data class ControlSnapshot(
        val selectedDate: LocalDate,
        val timeScope: DailyTimeScope,
        val viewMode: DailyViewMode,
        val filterType: DailyFilterType,
        val currency: AppCurrency,
    )

    private data class DateWindow(
        val startEpochDay: Long,
        val endEpochDay: Long,
        val startMillis: Long,
        val endMillis: Long,
    )

    private data class HabitsBundle(
        val habits: List<HabitEntity>,
        val checkIns: List<HabitCheckInEntity>,
    )

    private data class TaskScheduleBundle(
        val tasks: List<MarkTodoTaskEntity>,
        val schedules: List<ScheduleEventEntity>,
    )

    private data class HealthBundle(
        val rangeRecords: List<HealthRecordEntity>,
        val allWeightRecords: List<HealthRecordEntity>,
    )

    private data class NotesLifeBundle(
        val notes: List<ItemWithCategories>,
        val countdowns: List<CountdownEvent>,
        val householdItems: List<HouseholdItemEntity>,
    )

    private data class AllDataBundle(
        val habits: List<HabitEntity>,
        val checkIns: List<HabitCheckInEntity>,
        val tasks: List<MarkTodoTaskEntity>,
        val schedules: List<ScheduleEventEntity>,
        val bookkeepingRecords: List<BookkeepingRecordWithCategory>,
        val healthRecords: List<HealthRecordEntity>,
        val allWeightRecords: List<HealthRecordEntity>,
        val notes: List<ItemWithCategories>,
        val countdowns: List<CountdownEvent>,
        val householdItems: List<HouseholdItemEntity>,
    )

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
        ): DailyHubComponent
    }

    /** Dagger 不支持直接 Lazy 注入 @AssistedFactory，通过轻量包装类保持冷启零解析。 */
    class FactoryHolder @Inject constructor(
        val factory: Factory,
    )

    companion object {
        private const val SOURCE_DAILY_UI = "ui:daily_hub"
        private const val RECENT_TIMELINE_DAYS = 30
        private const val EXPIRING_ALERT_DAYS = 7L
        private val HTML_TAG_REGEX = Regex("<[^>]+>")
        private val WHITESPACE_REGEX = Regex("\\s+")
    }
}
