package com.wanbaohe.core.interfaces.calendar

import androidx.compose.runtime.Immutable

/**
 * 单日历法快照：供十二生肖、星座、AI 每日物语等跨模块以依赖倒置方式消费，
 * 避免 feature 模块间产生横向编译依赖。
 */
@Immutable
data class DailyAlmanacSnapshot(
    val solarYear: Int,
    val solarMonth: Int,
    val solarDay: Int,
    val ganZhiYear: String,
    val ganZhiMonth: String,
    val ganZhiDay: String,
    val yearBranchIndex: Int,
    val dayBranchIndex: Int,
    val yearZodiacKey: String,
    val clashZodiacIndex: Int?,
    val clashRaw: String,
    val solarTerm: String,
    val mansionChar: String,
    val mansionIndex: Int?,
    val constellationKey: String,
    val yiList: List<String>,
    val jiList: List<String>,
)

interface DailyAlmanacProvider {
    fun snapshotFor(year: Int, month: Int, day: Int): DailyAlmanacSnapshot
    fun today(): DailyAlmanacSnapshot
}
