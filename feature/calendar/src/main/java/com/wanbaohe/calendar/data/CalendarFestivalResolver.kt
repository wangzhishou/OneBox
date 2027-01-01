package com.wanbaohe.calendar.data

import android.util.LruCache
import androidx.compose.runtime.Immutable
import com.nlf.calendar.Solar
import com.wanbaohe.core.interfaces.calendar.CalendarRegion
import com.wanbaohe.core.interfaces.calendar.RegionalCalendar
import java.time.LocalDate
import java.time.YearMonth

@Immutable
data class DayFestival(val name: String, val type: FestivalType)

@Immutable
data class CalendarDayInfo(
    val date: LocalDate,
    val isCurrentMonth: Boolean,
    val isWeekend: Boolean,
    val workingWeekend: Boolean,
    val events: List<DayFestival>,
    val lunarMonth: Int?,
    val lunarDay: Int?,
    val isLeapMonth: Boolean,
)

/** Only the small, locale-independent lunar annotation is shared across profiles. */
object CalendarFestivalResolver {
    private data class Annotation(
        val month: Int, val day: Int, val term: String,
        val lunar: List<String>, val solar: List<String>,
    )

    private val annotations = object : LruCache<LocalDate, Annotation>(192) {
        override fun create(key: LocalDate): Annotation {
            val solar = Solar.fromYmd(key.year, key.monthValue, key.dayOfMonth)
            val lunar = solar.lunar
            return Annotation(lunar.month, lunar.day, lunar.jieQi, lunar.festivals, solar.festivals)
        }
    }

    fun lunarDay(date: LocalDate): Int = annotations.get(date).day

    fun events(calendar: RegionalCalendar, date: LocalDate): List<DayFestival> = buildList {
        val holiday = calendar.holiday(date)
        if (holiday != null && !holiday.workingWeekend) {
            add(DayFestival(holiday.name, if (holiday.publicHoliday) FestivalType.LegalHoliday else FestivalType.SolarFestival))
        }
        if (!calendar.chineseAlmanac) return@buildList
        val annotation = annotations.get(date)
        if (annotation.term.isNotBlank()) add(DayFestival(annotation.term, FestivalType.SolarTerm))
        // For CN, the public index already names the major lunar festivals.
        if (holiday == null || calendar.region != CalendarRegion.CN) {
            annotation.lunar.forEach { add(DayFestival(it, FestivalType.LunarFestival)) }
        }
        if (calendar.region == CalendarRegion.CN && holiday == null) {
            annotation.solar.forEach { add(DayFestival(it, FestivalType.SolarFestival)) }
        }
    }

    fun month(calendar: RegionalCalendar, month: YearMonth): List<CalendarDayInfo> {
        val first = month.atDay(1)
        val leading = (first.dayOfWeek.value - calendar.firstDay.value + 7) % 7
        val start = first.minusDays(leading.toLong())
        return List((leading + month.lengthOfMonth() + 6) / 7 * 7) { offset ->
            val date = start.plusDays(offset.toLong())
            val lunar = if (calendar.chineseAlmanac) annotations.get(date) else null
            CalendarDayInfo(
                date, date.monthValue == month.monthValue, calendar.isWeekend(date),
                calendar.holiday(date)?.workingWeekend == true, events(calendar, date),
                lunar?.month?.let { kotlin.math.abs(it) }, lunar?.day, (lunar?.month ?: 0) < 0,
            )
        }
    }

    fun upcoming(calendar: RegionalCalendar, start: LocalDate, days: Int = 90, limit: Int = 12) = buildList {
        for (offset in 0..days) {
            val date = start.plusDays(offset.toLong())
            val holiday = calendar.holiday(date)
            for (event in events(calendar, date)) {
                if (event.type == FestivalType.LegalHoliday && holiday != null) {
                    if (offset > 0 && holiday.isSubstitute) continue
                    if (offset > 0 && calendar.holiday(date.minusDays(1))?.name == event.name) continue
                }
                add(UpcomingFestivalItem(event.name, date, offset, event.type))
                if (size == limit) return@buildList
            }
        }
    }
}
