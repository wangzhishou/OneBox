package com.wanbaohe.core.interfaces.calendar

import androidx.compose.runtime.Immutable
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.flow.Flow

enum class CalendarRegion {
    CN, HK, TW, SG, JP, KR, IN, TH, VN, ID, PH,
    US, CA, GB, AU, DE, FR, ES, IT, PL, RU, UA, TR, EG, BR, MX,
}

@Immutable
data class CalendarHoliday(
    val name: String,
    val publicHoliday: Boolean,
    val workingWeekend: Boolean = false,
    val isSubstitute: Boolean = false,
)

/** A single immutable snapshot pins week rules, language, holidays and optional annotations together. */
@Immutable
data class RegionalCalendar(
    val selection: String,
    val country: String,
    val region: CalendarRegion?,
    val locale: Locale,
    val firstDay: DayOfWeek,
    val weekend: Set<DayOfWeek>,
    val chineseAlmanac: Boolean,
    val today: LocalDate,
    private val holidays: Map<LocalDate, CalendarHoliday>,
) {
    val followsSystem get() = selection == CalendarRegionService.SYSTEM
    fun holiday(date: LocalDate) = holidays[date]
    fun isWeekend(date: LocalDate) = date.dayOfWeek in weekend && holiday(date)?.workingWeekend != true
}

data class CalendarChange(val calendar: RegionalCalendar, val changed: Boolean, val unsupported: Boolean = false)

interface CalendarRegionService {
    val calendars: Flow<RegionalCalendar>
    suspend fun select(code: String, byAgent: Boolean = false): CalendarChange
    suspend fun setChineseAlmanac(enabled: Boolean, byAgent: Boolean = false): CalendarChange
    fun dayLabel(calendar: RegionalCalendar, date: LocalDate): String?
    fun lunarDayLabel(calendar: RegionalCalendar, date: LocalDate): String?

    companion object {
        const val SYSTEM = "SYSTEM"
        val choices = listOf(SYSTEM) + CalendarRegion.entries.map { it.name }
    }
}
