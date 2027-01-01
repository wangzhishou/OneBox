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

package com.wanbaohe.calendar.calendar_view.screenLogic

import androidx.compose.runtime.Immutable
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.calendar.data.CalendarDayInfo
import com.wanbaohe.calendar.data.CalendarFestivalResolver

import com.wanbaohe.calendar.data.FotoData
import com.wanbaohe.calendar.data.LunarCalendarCalculator
import com.wanbaohe.calendar.data.TaoData
import com.wanbaohe.calendar.data.LunarDate
import com.wanbaohe.calendar.data.LunarJavaBridge
import com.wanbaohe.calendar.data.LunarTimeSlot
import com.wanbaohe.calendar.data.UpcomingFestivalItem
import com.wanbaohe.calendar.data.YiJi
import com.wanbaohe.calendar.data.YiJiCalculator
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.wanbaohe.core.interfaces.calendar.CalendarRegionService
import com.wanbaohe.core.interfaces.calendar.RegionalCalendar
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest

@Immutable
data class CalendarViewState(
    val date: LocalDate,
    val calendar: RegionalCalendar? = null,
    val calendarDays: List<CalendarDayInfo> = emptyList(),
    val upcomingFestivalItems: List<UpcomingFestivalItem> = emptyList(),
    val lunarDate: LunarDate? = null,
    val yiJi: YiJi = YiJi(),
    val timeSlots: List<LunarTimeSlot> = emptyList(),
    val fotoData: FotoData? = null,
    val taoData: TaoData? = null,
) {
    val currentYear get() = date.year
    val currentMonth get() = date.monthValue
    val selectedDay get() = date.dayOfMonth
}

class CalendarViewComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted("initialYear") private val initialYear: Int,
    @Assisted("initialMonth") private val initialMonth: Int,
    @Assisted("initialDay") private val initialDay: Int,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val regions: CalendarRegionService,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val selected = MutableStateFlow(
        runCatching {
            val today = LocalDate.now()
            val month = YearMonth.of(
                initialYear.takeIf { it in 1900..2100 } ?: today.year,
                initialMonth.takeIf { it in 1..12 } ?: today.monthValue,
            )
            month.atDay((initialDay.takeIf { it > 0 } ?: today.dayOfMonth).coerceAtMost(month.lengthOfMonth()))
        }.getOrElse { LocalDate.now() }
    )
    private val _uiState = MutableStateFlow(CalendarViewState(selected.value))
    val uiState = _uiState.asStateFlow()

    init {
        componentScope.launch {
            combine(selected, regions.calendars, ::Pair).collectLatest { (date, calendar) ->
                val previous = _uiState.value
                val month = YearMonth.from(date)
                val reuse = previous.calendar == calendar && YearMonth.from(previous.date) == month
                val y = date.year
                val m = date.monthValue
                val d = date.dayOfMonth
                // Publish the whole date card together so later rows never move the month grid.
                val base = withContext(defaultDispatcher) {
                    CalendarViewState(
                        date, calendar,
                        if (reuse) previous.calendarDays else CalendarFestivalResolver.month(calendar, month),
                        lunarDate = if (calendar.chineseAlmanac) LunarCalendarCalculator.solarToLunar(y, m, d) else null,
                        timeSlots = if (calendar.chineseAlmanac) LunarJavaBridge.getTimeSlots(y, m, d) else emptyList(),
                    )
                }
                _uiState.value = base
                val withUpcoming = withContext(defaultDispatcher) {
                    base.copy(upcomingFestivalItems = CalendarFestivalResolver.upcoming(calendar, date))
                }
                _uiState.value = withUpcoming
                if (!calendar.chineseAlmanac) return@collectLatest
                val details = withContext(defaultDispatcher) {
                    withUpcoming.copy(
                        yiJi = YiJiCalculator.getYiJi(y, m, d),
                    )
                }
                _uiState.value = details
                _uiState.value = withContext(defaultDispatcher) {
                    details.copy(fotoData = LunarJavaBridge.getFotoData(y, m, d), taoData = LunarJavaBridge.getTaoData(y, m, d))
                }
            }
        }
    }

    fun selectDate(date: LocalDate) {
        if (date.year in 1900..2100) selected.value = date
    }

    fun previousMonth() = selectDate(selected.value.minusMonths(1))
    fun nextMonth() = selectDate(selected.value.plusMonths(1))
    fun goToToday() = selectDate(LocalDate.now())

    fun selectRegion(code: String) {
        componentScope.launch { regions.select(code) }
    }

    fun setChineseAlmanac(enabled: Boolean) {
        componentScope.launch { regions.setChineseAlmanac(enabled) }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            @Assisted("initialYear") initialYear: Int = -1,
            @Assisted("initialMonth") initialMonth: Int = -1,
            @Assisted("initialDay") initialDay: Int = -1,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): CalendarViewComponent
    }
}
