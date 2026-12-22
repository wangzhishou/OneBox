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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.wanbaohe.calendar.data.CalendarDailyAlmanacProvider
import com.wanbaohe.calendar.data.CalendarUiState
import com.wanbaohe.calendar.ui.CalendarTab
import com.wanbaohe.calendar.ui.CalendarTabSkeleton
import com.wanbaohe.core.ui.utils.navigation.Screen

@Composable
fun CalendarViewScreen(component: CalendarViewComponent) {
    val state by component.uiState.collectAsState()

    val adaptedState = CalendarUiState(
        currentYear = state.currentYear,
        currentMonth = state.currentMonth,
        selectedDay = state.selectedDay,
        lunarDate = state.lunarDate,
        yiJi = state.yiJi,
        timeSlots = state.timeSlots,
        fotoData = state.fotoData,
        taoData = state.taoData,
        calendarDays = state.calendarDays,
        nextSolarTerm = state.nextSolarTerm,
        upcomingFestivalItems = state.upcomingFestivalItems,
        isDataReady = state.isDataReady,
    )

    if (!state.isDataReady) {
        CalendarTabSkeleton(modifier = Modifier.fillMaxSize())
    } else {
        CalendarTab(
            state = adaptedState,
            onSelectDate = component::selectDate,
            onPreviousMonth = component::previousMonth,
            onNextMonth = component::nextMonth,
            onReset = component::goToToday,
            onShare = {
                component.onNavigate(
                    Screen.CalendarShare(
                        year = state.currentYear,
                        month = state.currentMonth,
                        day = state.selectedDay,
                    )
                )
            },
            onOpenZodiac = { rawZodiac, year ->
                val key = CalendarDailyAlmanacProvider.resolveZodiacKey(rawZodiac)
                component.onNavigate(Screen.ChineseZodiac(zodiacKey = key, year = year))
            },
            onOpenConstellation = { rawConstellation ->
                val key = CalendarDailyAlmanacProvider.resolveConstellationKey(rawConstellation)
                component.onNavigate(Screen.Constellation(signKey = key))
            },
            onOpenMansion = { rawStar28 ->
                val mansionIdx = CalendarDailyAlmanacProvider.resolveMansionIndex(rawStar28)
                component.onNavigate(
                    Screen.Constellation(
                        systemKey = "mansions",
                        mansionIndex = mansionIdx,
                    )
                )
            },
            onOpenClashZodiac = { rawChong ->
                val key = CalendarDailyAlmanacProvider.resolveZodiacKey(rawChong)
                component.onNavigate(
                    Screen.ChineseZodiac(
                        zodiacKey = key,
                        modeKey = "relations",
                    )
                )
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
