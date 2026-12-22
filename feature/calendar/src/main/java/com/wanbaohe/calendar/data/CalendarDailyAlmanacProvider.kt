package com.wanbaohe.calendar.data

import com.wanbaohe.core.interfaces.calendar.DailyAlmanacProvider
import com.wanbaohe.core.interfaces.calendar.DailyAlmanacSnapshot
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 基于万年历底层引擎的跨模块今日历法提供者。
 * 通过 [DailyAlmanacProvider] 接口供十二生肖、星座与 AI 每日物语零耦合读取今日干支、节气、星宿与日冲。
 */
@Singleton
class CalendarDailyAlmanacProvider @Inject constructor() : DailyAlmanacProvider {

    override fun today(): DailyAlmanacSnapshot {
        val cal = Calendar.getInstance()
        return snapshotFor(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    override fun snapshotFor(year: Int, month: Int, day: Int): DailyAlmanacSnapshot {
        val lunar = LunarJavaBridge.solarToLunarDate(year, month, day)
            ?: LunarCalendarCalculator.solarToLunar(year, month, day)
        val yiJi = YiJiCalculator.getYiJi(year, month, day)

        val yearBranch = extractBranchIndex(lunar.ganZhiYear)
            ?: (((lunar.year - 4) % 12 + 12) % 12)
        val dayBranch = extractBranchIndex(lunar.ganZhiDay) ?: 0
        val clashIndex = resolveClashZodiacIndex(lunar.chong, dayBranch)
        val mansionChar = lunar.star28.trim().removeSuffix("宿").take(1)
        val mansionIndex = MANSION_CHARS.indexOf(mansionChar).takeIf { it >= 0 }

        return DailyAlmanacSnapshot(
            solarYear = year,
            solarMonth = month,
            solarDay = day,
            ganZhiYear = lunar.ganZhiYear,
            ganZhiMonth = lunar.ganZhiMonth,
            ganZhiDay = lunar.ganZhiDay,
            yearBranchIndex = yearBranch,
            dayBranchIndex = dayBranch,
            yearZodiacKey = ZODIAC_KEYS.getOrElse(yearBranch) { "dragon" },
            clashZodiacIndex = clashIndex,
            clashRaw = lunar.chong,
            solarTerm = lunar.solarTerm.orEmpty(),
            mansionChar = mansionChar,
            mansionIndex = mansionIndex,
            constellationKey = resolveConstellationKey(lunar.constellation),
            yiList = yiJi.yi.take(4),
            jiList = yiJi.ji.take(4),
        )
    }

    companion object {
        private const val BRANCH_CHARS = "子丑寅卯辰巳午未申酉戌亥"
        private const val ZODIAC_CHARS = "鼠牛虎兔龙蛇马羊猴鸡狗猪"
        private const val MANSION_CHARS = "角亢氐房心尾箕斗牛女虚危室壁奎娄胃昴毕觜参井鬼柳星张翼轸"
        private val ZODIAC_KEYS = listOf(
            "rat", "ox", "tiger", "rabbit", "dragon", "snake",
            "horse", "goat", "monkey", "rooster", "dog", "pig",
        )
        private val CONSTELLATION_MAP = mapOf(
            "白羊" to "aries",
            "金牛" to "taurus",
            "双子" to "gemini",
            "巨蟹" to "cancer",
            "狮子" to "leo",
            "处女" to "virgo",
            "天秤" to "libra",
            "天蝎" to "scorpio",
            "射手" to "sagittarius",
            "摩羯" to "capricorn",
            "水瓶" to "aquarius",
            "双鱼" to "pisces",
        )

        internal fun extractBranchIndex(ganZhi: String): Int? {
            if (ganZhi.isBlank()) return null
            val last = ganZhi.trim().last()
            val idx = BRANCH_CHARS.indexOf(last)
            return idx.takeIf { it >= 0 }
        }

        internal fun resolveZodiacKey(raw: String): String? {
            val clean = raw.trim()
            if (clean.isEmpty()) return null
            val animalIdx = ZODIAC_CHARS.indexOfFirst { clean.contains(it) }
            if (animalIdx >= 0) return ZODIAC_KEYS[animalIdx]
            val branchIdx = BRANCH_CHARS.indexOfFirst { clean.contains(it) }
            if (branchIdx >= 0) return ZODIAC_KEYS[branchIdx]
            return null
        }

        internal fun resolveClashZodiacIndex(chongRaw: String, dayBranchIndex: Int): Int {
            val clean = chongRaw.trim()
            val animalIdx = ZODIAC_CHARS.indexOfFirst { clean.contains(it) }
            if (animalIdx >= 0) return animalIdx
            return (dayBranchIndex + 6) % 12
        }

        internal fun resolveConstellationKey(raw: String): String {
            val clean = raw.trim().removeSuffix("座")
            return CONSTELLATION_MAP[clean] ?: "scorpio"
        }

        internal fun resolveMansionIndex(raw: String): Int? {
            val first = raw.trim().removeSuffix("宿").take(1)
            if (first.isEmpty()) return null
            return MANSION_CHARS.indexOf(first).takeIf { it >= 0 }
        }
    }
}
