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

package com.wanbaohe.app.daily.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.shifenmiao.database.item.entity.ItemWithCategories
import com.shifenmiao.model.money.AppCurrency
import com.wanbaohe.bookkeeping.model.BookkeepingRecordType
import com.wanbaohe.calendar.data.FestivalType
import java.time.LocalDate

enum class DailyViewMode {
    GROUPED,
    TIMELINE,
}

enum class DailyTimeScope {
    SINGLE_DAY,
    ALL_RECENT,
}

enum class DailyFilterType {
    ALL,
    NOTES,
    HABITS,
    TODOS,
    BOOKKEEPING,
    HEALTH,
    LIFETIME,
}

@Immutable
data class DailyCalendarInfo(
    val date: LocalDate,
    val calendar: com.wanbaohe.core.interfaces.calendar.RegionalCalendar,
    val lunarMonth: Int?,
    val lunarDay: Int?,
    val isLeapMonth: Boolean,
    val festivalName: String?,
    val festivalType: FestivalType?,
    val yiItems: List<String>,
    val jiItems: List<String>,
)

@Immutable
data class DailyHabitItem(
    val id: String,
    val name: String,
    val iconKey: String,
    val isChecked: Boolean,
    val checkedAt: Long?,
)

@Immutable
data class DailyTodoItem(
    val id: String,
    val categoryId: String?,
    val title: String,
    val note: String?,
    val dueDateMillis: Long?,
    val hasDueTime: Boolean,
    val isCompleted: Boolean,
    val completedAt: Long?,
    val priority: Int,
    val isStarred: Boolean,
    val isOverdue: Boolean,
    val anchorMillis: Long,
)

@Immutable
data class DailyScheduleItem(
    val id: String,
    val title: String,
    val location: String?,
    val startMillis: Long,
    val endMillis: Long,
    val isAllDay: Boolean,
    val linkedTaskId: String?,
)

@Immutable
data class DailyBookkeepingItem(
    val id: String,
    val categoryName: String,
    val categoryIconKey: String?,
    val type: BookkeepingRecordType,
    val amountCents: Long,
    val note: String?,
    val happenedAt: Long,
)

@Immutable
data class DailyBookkeepingSummary(
    val expenseCents: Long = 0L,
    val incomeCents: Long = 0L,
    val records: List<DailyBookkeepingItem> = emptyList(),
)

@Immutable
data class DailyHealthItem(
    val id: String,
    val typeKey: String,
    @param:StringRes val titleRes: Int?,
    val valueText: String,
    val unit: String?,
    val note: String?,
    val happenedAt: Long,
    val isWeight: Boolean,
)

@Immutable
data class DailyWeightOverview(
    val latestValue: Float? = null,
    val latestText: String? = null,
    val latestMillis: Long? = null,
    val selectedDayText: String? = null,
    val deltaFromPrevious: Float? = null,
    val hasRecordOnSelectedDay: Boolean = false,
)

@Immutable
data class DailyNoteItem(
    val itemId: Int,
    val title: String,
    val preview: String,
    val categoryNames: List<String>,
    val updatedAt: Long,
    val requiresAuth: Boolean,
    val rawItem: ItemWithCategories,
)

@Immutable
data class DailyCountdownItem(
    val id: Long,
    val name: String,
    val isPreset: Boolean = false,
    val iconKey: String,
    val daysUntil: Long,
    val isToday: Boolean,
    val isPast: Boolean,
    val nextOccurrence: LocalDate?,
)

@Immutable
data class DailyExpiringItem(
    val id: String,
    val name: String,
    val daysLeft: Long,
    val isExpired: Boolean,
    val isToday: Boolean,
)

enum class DailyTimelineKind {
    HABIT,
    TODO,
    SCHEDULE,
    BOOKKEEPING,
    HEALTH,
    NOTE,
    LIFETIME,
}

@Immutable
data class DailyTimelineEntry(
    val stableId: String,
    val kind: DailyTimelineKind,
    val epochDay: Long,
    val timestampMillis: Long,
    val title: String,
    val subtitle: String? = null,
    val highlightText: String? = null,
    val isCompleted: Boolean = false,
    val isPositiveHighlight: Boolean = false,
    val isNegativeHighlight: Boolean = false,
    val habitId: String? = null,
    val todoItem: DailyTodoItem? = null,
    val noteItem: DailyNoteItem? = null,
    val bookkeepingRecordId: String? = null,
    val healthTypeKey: String? = null,
    val countdownId: Long? = null,
    val isPresetCountdown: Boolean = false,
    val scheduleStartMillis: Long? = null,
)

@Immutable
data class DailyUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val timeScope: DailyTimeScope = DailyTimeScope.SINGLE_DAY,
    val viewMode: DailyViewMode = DailyViewMode.GROUPED,
    val filterType: DailyFilterType = DailyFilterType.ALL,
    val calendarInfo: DailyCalendarInfo? = null,
    val currency: AppCurrency = AppCurrency.default,
    val activeEpochDays: Set<Long> = emptySet(),
    val habits: List<DailyHabitItem> = emptyList(),
    val habitsDoneCount: Int = 0,
    val todos: List<DailyTodoItem> = emptyList(),
    val schedules: List<DailyScheduleItem> = emptyList(),
    val bookkeeping: DailyBookkeepingSummary = DailyBookkeepingSummary(),
    val weightOverview: DailyWeightOverview = DailyWeightOverview(),
    val healthRecords: List<DailyHealthItem> = emptyList(),
    val notes: List<DailyNoteItem> = emptyList(),
    val bannerCountdowns: List<DailyCountdownItem> = emptyList(),
    val countdowns: List<DailyCountdownItem> = emptyList(),
    val expiringItems: List<DailyExpiringItem> = emptyList(),
    val timelineEntries: List<DailyTimelineEntry> = emptyList(),
    val isLoaded: Boolean = false,
)
