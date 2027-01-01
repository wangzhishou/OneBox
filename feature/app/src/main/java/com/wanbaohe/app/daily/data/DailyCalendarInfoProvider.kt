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

package com.wanbaohe.app.daily.data

import com.wanbaohe.app.daily.model.DailyCalendarInfo
import com.wanbaohe.calendar.data.CalendarFestivalResolver
import com.wanbaohe.calendar.data.LunarCalendarCalculator
import com.wanbaohe.calendar.data.YiJiCalculator
import com.wanbaohe.core.interfaces.calendar.CalendarRegionService
import com.wanbaohe.core.interfaces.calendar.RegionalCalendar
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

@Singleton
class DailyCalendarInfoProvider @Inject constructor(private val regions: dagger.Lazy<CalendarRegionService>) {
    fun observe(dates: Flow<LocalDate>) = combine(dates, regions.get().calendars, ::getInfo)

    private fun getInfo(date: LocalDate, calendar: RegionalCalendar): DailyCalendarInfo {
        val lunar = if (calendar.chineseAlmanac) {
            LunarCalendarCalculator.solarToLunar(date.year, date.monthValue, date.dayOfMonth)
        } else null
        val yiJi = lunar?.let { YiJiCalculator.getYiJi(date.year, date.monthValue, date.dayOfMonth) }
        val festival = CalendarFestivalResolver.events(calendar, date).firstOrNull()
        return DailyCalendarInfo(
            date = date, calendar = calendar,
            lunarMonth = lunar?.month, lunarDay = lunar?.day, isLeapMonth = lunar?.isLeapMonth == true,
            festivalName = festival?.name, festivalType = festival?.type,
            yiItems = yiJi?.yi.orEmpty().take(2), jiItems = yiJi?.ji.orEmpty().take(2),
        )
    }
}
