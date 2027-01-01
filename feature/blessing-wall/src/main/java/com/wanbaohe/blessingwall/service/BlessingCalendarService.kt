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

package com.wanbaohe.blessingwall.service

import com.wanbaohe.blessingwall.model.BlessingCalendarDayLabel
import com.wanbaohe.core.interfaces.calendar.CalendarRegionService
import com.wanbaohe.core.interfaces.calendar.RegionalCalendar
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

class BlessingCalendarService @Inject constructor(private val regions: CalendarRegionService) {
    val calendars = regions.calendars

    fun getMonthLabels(month: YearMonth, calendar: RegionalCalendar): Map<LocalDate, BlessingCalendarDayLabel> =
        buildMap {
            for (offset in -7..month.lengthOfMonth() + 6) {
                val date = month.atDay(1).plusDays(offset.toLong())
                val event = regions.dayLabel(calendar, date)
                val label = event ?: regions.lunarDayLabel(calendar, date) ?: continue
                put(date, BlessingCalendarDayLabel(
                    text = label, isHighlighted = event != null, isRestDay = calendar.holiday(date)?.publicHoliday == true,
                ))
            }
        }
}
