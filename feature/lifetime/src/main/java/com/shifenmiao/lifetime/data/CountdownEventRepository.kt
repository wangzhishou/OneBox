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

package com.shifenmiao.lifetime.data

import com.shifenmiao.database.FeatureDatabase
import com.shifenmiao.database.lifetime.dao.CountdownEventDao
import com.shifenmiao.database.lifetime.entity.CountdownEventEntity
import com.shifenmiao.lifetime.domain.model.CountdownEvent
import com.shifenmiao.database.lifetime.entity.LifetimeSeedStateEntity
import com.wanbaohe.core.interfaces.calendar.CalendarRegionService
import com.wanbaohe.core.interfaces.calendar.RegionalCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 倒数日仓库
 */
@Singleton
class CountdownEventRepository @Inject constructor(
    database: FeatureDatabase,
    private val regions: CalendarRegionService,
) {
    private val dao: CountdownEventDao = database.countdownEventDao()

    private val seedState = database.lifetimeSeedStateDao()

    // Virtual presets never enter Room until edited. Negative IDs leave SQLite auto IDs untouched.
    // Multi-day holidays share their first day's ID so dismissing day 1 suppresses days 2..N.
    private fun holidayFirstDay(calendar: RegionalCalendar, date: LocalDate, name: String): LocalDate {
        var first = date
        var steps = 0
        while (steps < 14 && calendar.holiday(first.minusDays(1))?.name == name) {
            first = first.minusDays(1)
            steps++
        }
        return first
    }

    private fun suggestions(calendar: RegionalCalendar, start: LocalDate): List<CountdownEvent> = buildList {
        val region = calendar.region
        if (region == null) {
            // Generic Gregorian fallback: keep New Year's Day (localized via PresetDisplayNames).
            val upper = start.plusDays(90L)
            for (year in listOf(start.year, start.year + 1)) {
                val jan1 = LocalDate.of(year, 1, 1)
                if (!jan1.isBefore(start) && !jan1.isAfter(upper)) {
                    add(
                        CountdownEvent(
                            id = -(GENERIC_COUNTRY_KEY * 1_000_000 + jan1.toEpochDay()),
                            name = "元旦",
                            targetDate = jan1,
                            iconKey = "Celebration",
                            isPreset = true,
                            isFromHoliday = true,
                            createdAt = 0L,
                        )
                    )
                }
            }
            return@buildList
        }
        val countryKey = region.name.fold(0L) { acc, char -> acc * 100 + char.code }
        val seenFirstDays = hashSetOf<LocalDate>()
        for (offset in 0L..90L) {
            val date = start.plusDays(offset)
            val holiday = calendar.holiday(date) ?: continue
            if (holiday.workingWeekend || holiday.isSubstitute) continue
            val firstDay = holidayFirstDay(calendar, date, holiday.name)
            if (!seenFirstDays.add(firstDay)) continue
            add(
                CountdownEvent(
                    id = -(countryKey * 1_000_000 + firstDay.toEpochDay()),
                    name = holiday.name,
                    targetDate = date,
                    iconKey = "Celebration",
                    isPreset = true,
                    isFromHoliday = true,
                    createdAt = 0L,
                )
            )
        }
    }

    class CountdownSnapshot internal constructor(
        private val personal: List<CountdownEvent>,
        private val hidden: Set<String>,
    ) {
        private val saved = personal.mapTo(hashSetOf()) { it.id }

        internal fun merge(holidays: List<CountdownEvent>) =
            personal + holidays.filterNot { it.id in saved || "holiday:${it.id}" in hidden }
    }

    val savedCountdowns = combine(dao.getAllCountdowns(), seedState.dismissedHolidays()) { rows, dismissed ->
        // Keep legacy presets with user notes, custom dates or names. Never delete old records.
        val personal = rows.filterNot { row ->
            row.isPreset && row.isFromHoliday && row.note == null && row.color == null &&
                (row.isLunarTarget || row.sortOrder.toLong() == row.targetDate) &&
                row.name in legacyHolidayNames
        }.map { it.toDomainModel() }
        CountdownSnapshot(personal, dismissed.toHashSet())
    }.flowOn(Dispatchers.Default)

    fun forDate(saved: CountdownSnapshot, calendar: RegionalCalendar, date: LocalDate) =
        saved.merge(suggestions(calendar, date))

    val allCountdownsFlow = combine(savedCountdowns, regions.calendars) { saved, calendar ->
        forDate(saved, calendar, calendar.today)
    }.flowOn(Dispatchers.Default)

    // A daily timeline can open a holiday outside today's 90-day window.
    fun observeCountdown(id: Long) = combine(savedCountdowns, regions.calendars) { saved, calendar ->
        val date = if (id < 0) LocalDate.ofEpochDay(-(id % 1_000_000)) else calendar.today
        forDate(saved, calendar, date).firstOrNull { it.id == id }
    }.flowOn(Dispatchers.Default)

    suspend fun addCountdown(event: CountdownEvent): Long {
        return dao.insertCountdown(event.toEntity())
    }

    suspend fun updateCountdown(event: CountdownEvent) {
        val personal = event.copy(isPreset = false, isFromHoliday = false)
        if (event.id < 0) dao.insertCountdown(personal.toEntity()) else dao.updateCountdown(personal.toEntity())
    }

    suspend fun deleteCountdown(event: CountdownEvent) = deleteCountdownById(event.id)

    suspend fun deleteCountdownById(id: Long) {
        if (id < 0) seedState.markSeeded(LifetimeSeedStateEntity(seedKey = "holiday:$id"))
        dao.deleteCountdownById(id)
    }

    suspend fun getCountdownById(id: Long): CountdownEvent? =
        observeCountdown(id).first()

    private val legacyHolidayNames by lazy {
        com.wanbaohe.calendar.data.LunarCalendarCalculator.SOLAR_FESTIVALS.values.toSet() +
            com.wanbaohe.calendar.data.LunarCalendarCalculator.LUNAR_FESTIVALS.values +
            setOf("母亲节", "父亲节", "万圣节", "感恩节", "黑色星期五", "跨年夜")
    }

    private companion object {
        const val GENERIC_COUNTRY_KEY = 9999L
    }
}

private fun CountdownEventEntity.toDomainModel() = CountdownEvent(
    id = id,
    name = name,
    iconKey = iconKey,
    targetDate = targetDate?.let { LocalDate.ofEpochDay(it) },
    isLunarTarget = isLunarTarget,
    lunarMonth = lunarMonth,
    lunarDay = lunarDay,
    note = note,
    color = color,
    sortOrder = sortOrder,
    isPreset = isPreset,
    isFromHoliday = isFromHoliday,
    createdAt = createdAt,
)

private fun CountdownEvent.toEntity() = CountdownEventEntity(
    id = id,
    name = name,
    iconKey = iconKey,
    targetDate = targetDate?.toEpochDay(),
    isLunarTarget = isLunarTarget,
    lunarMonth = lunarMonth,
    lunarDay = lunarDay,
    note = note,
    color = color,
    sortOrder = sortOrder,
    isPreset = isPreset,
    isFromHoliday = isFromHoliday,
    createdAt = createdAt,
)
