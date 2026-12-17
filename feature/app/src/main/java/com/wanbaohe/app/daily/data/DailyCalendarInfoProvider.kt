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
import com.wanbaohe.calendar.data.FestivalType
import com.wanbaohe.calendar.data.LunarCalendarCalculator
import com.wanbaohe.calendar.data.YiJiCalculator
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 纯本地万年历摘要提供器：基于 [LunarCalendarCalculator] 与 [YiJiCalculator] 计算结构化农历、
 * 节气/节日与宜忌 Canonical Key。与语言无关，主线程安全且内置按日缓存；展示层实时本地化。
 */
@Singleton
class DailyCalendarInfoProvider @Inject constructor() {

    private val cache = ConcurrentHashMap<Long, DailyCalendarInfo>()

    fun getInfo(date: LocalDate): DailyCalendarInfo {
        val epochDay = date.toEpochDay()
        cache[epochDay]?.let { return it }

        val lunar = LunarCalendarCalculator.solarToLunar(date.year, date.monthValue, date.dayOfMonth)
        val yiji = YiJiCalculator.getYiJi(date.year, date.monthValue, date.dayOfMonth)

        val (festivalName, festivalType) = when {
            !lunar.solarTerm.isNullOrBlank() -> lunar.solarTerm to FestivalType.SolarTerm
            !lunar.lunarFestival.isNullOrBlank() -> lunar.lunarFestival to FestivalType.LunarFestival
            !lunar.solarFestival.isNullOrBlank() -> lunar.solarFestival to FestivalType.SolarFestival
            !lunar.legalHolidayName.isNullOrBlank() -> lunar.legalHolidayName to FestivalType.LegalHoliday
            else -> null to null
        }

        val info = DailyCalendarInfo(
            date = date,
            lunarMonth = lunar.month,
            lunarDay = lunar.day,
            isLeapMonth = lunar.isLeapMonth,
            festivalName = festivalName,
            festivalType = festivalType,
            yiItems = yiji.yi.filter { it.isNotBlank() }.take(2),
            jiItems = yiji.ji.filter { it.isNotBlank() }.take(2),
        )
        if (cache.size > 128) {
            cache.clear()
        }
        cache[epochDay] = info
        return info
    }
}
