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
import com.wanbaohe.calendar.data.LunarCalendarCalculator
import com.wanbaohe.calendar.data.YiJiCalculator
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 纯本地万年历摘要提供器：基于 [LunarCalendarCalculator] 与 [YiJiCalculator] 计算农历、节气/节日与宜忌预览。
 * 纯内存查表，主线程安全且内置按日缓存。
 */
@Singleton
class DailyCalendarInfoProvider @Inject constructor() {

    private val cache = ConcurrentHashMap<Long, DailyCalendarInfo>()

    fun getInfo(date: LocalDate): DailyCalendarInfo {
        val epochDay = date.toEpochDay()
        cache[epochDay]?.let { return it }

        val lunar = LunarCalendarCalculator.solarToLunar(date.year, date.monthValue, date.dayOfMonth)
        val yiji = YiJiCalculator.getYiJi(date.year, date.monthValue, date.dayOfMonth)

        val monthName = LunarCalendarCalculator.normalizeLunarMonthName(
            monthName = lunar.monthName,
            isLeapMonth = lunar.isLeapMonth,
        )
        val lunarMonthDay = "$monthName${lunar.dayName}"
        val festivalOrTerm = lunar.solarTerm
            ?: lunar.lunarFestival
            ?: lunar.solarFestival
            ?: lunar.legalHolidayName

        val info = DailyCalendarInfo(
            date = date,
            lunarMonthDay = lunarMonthDay,
            festivalOrTerm = festivalOrTerm,
            yiPreview = yiji.yi.take(2).joinToString(" "),
            jiPreview = yiji.ji.take(2).joinToString(" "),
        )
        if (cache.size > 128) {
            cache.clear()
        }
        cache[epochDay] = info
        return info
    }
}
