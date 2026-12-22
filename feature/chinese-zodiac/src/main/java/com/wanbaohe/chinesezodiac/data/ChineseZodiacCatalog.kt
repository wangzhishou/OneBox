package com.wanbaohe.chinesezodiac.data

import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacProfile
import com.wanbaohe.core.interfaces.chinesezodiac.SexagenaryYearInfo
import com.wanbaohe.core.interfaces.chinesezodiac.WuXingElement
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacRelationType
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacSynastryReport
import kotlin.math.floor

internal object ChineseZodiacCatalog {

    val heavenlyStems = listOf("甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸")
    val stemElements = listOf(
        WuXingElement.WOOD, WuXingElement.WOOD,
        WuXingElement.FIRE, WuXingElement.FIRE,
        WuXingElement.EARTH, WuXingElement.EARTH,
        WuXingElement.METAL, WuXingElement.METAL,
        WuXingElement.WATER, WuXingElement.WATER,
    )

    // 三十纳音五行（60 甲子两两一组）
    data class NaYinSpec(val key: String, val element: WuXingElement)

    val naYinTable = listOf(
        NaYinSpec("haizhongjin", WuXingElement.METAL),     // 甲子 乙丑 海中金
        NaYinSpec("luzhonghuo", WuXingElement.FIRE),       // 丙寅 丁卯 炉中火
        NaYinSpec("dalinmu", WuXingElement.WOOD),          // 戊辰 己巳 大林木
        NaYinSpec("lupangtu", WuXingElement.EARTH),        // 庚午 辛未 路旁土
        NaYinSpec("jianfengjin", WuXingElement.METAL),     // 壬申 癸酉 剑锋金
        NaYinSpec("shantouhuo", WuXingElement.FIRE),       // 甲戌 乙亥 山头火
        NaYinSpec("jianxiashui", WuXingElement.WATER),     // 丙子 丁丑 涧下水
        NaYinSpec("chengtoutu", WuXingElement.EARTH),      // 戊寅 己卯 城头土
        NaYinSpec("bailajin", WuXingElement.METAL),        // 庚辰 辛巳 白蜡金
        NaYinSpec("yangliumu", WuXingElement.WOOD),        // 壬午 癸未 杨柳木
        NaYinSpec("quanzhongshui", WuXingElement.WATER),   // 甲申 乙酉 泉中水
        NaYinSpec("wushangtu", WuXingElement.EARTH),       // 丙戌 丁亥 屋上土
        NaYinSpec("pilihuohuo", WuXingElement.FIRE),       // 戊子 己丑 霹雳火
        NaYinSpec("songbaimu", WuXingElement.WOOD),        // 庚寅 辛卯 松柏木
        NaYinSpec("changliushui", WuXingElement.WATER),    // 壬辰 癸巳 长流水
        NaYinSpec("shazhongjin", WuXingElement.METAL),     // 甲午 乙未 沙中金
        NaYinSpec("shanxiahuo", WuXingElement.FIRE),       // 丙申 丁酉 山下火
        NaYinSpec("pingdimu", WuXingElement.WOOD),         // 戊戌 己亥 平地木
        NaYinSpec("bishangtu", WuXingElement.EARTH),       // 庚子 辛丑 壁上土
        NaYinSpec("jinbojin", WuXingElement.METAL),        // 壬寅 癸卯 金箔金
        NaYinSpec("fudenghuo", WuXingElement.FIRE),        // 甲辰 乙巳 覆灯火
        NaYinSpec("tianheshui", WuXingElement.WATER),      // 丙午 丁未 天河水
        NaYinSpec("dayitu", WuXingElement.EARTH),          // 戊申 己酉 大驿土
        NaYinSpec("chaichuanjin", WuXingElement.METAL),    // 庚戌 辛亥 钗钏金
        NaYinSpec("sangzhemu", WuXingElement.WOOD),        // 壬子 癸丑 桑柘木
        NaYinSpec("daxishui", WuXingElement.WATER),        // 甲寅 乙卯 大溪水
        NaYinSpec("shazhongtu", WuXingElement.EARTH),      // 丙辰 丁巳 沙中土
        NaYinSpec("tianshanghuo", WuXingElement.FIRE),     // 戊午 己未 天上火
        NaYinSpec("shiliumu", WuXingElement.WOOD),         // 庚申 辛酉 石榴木
        NaYinSpec("dahaishui", WuXingElement.WATER),       // 壬戌 癸亥 大海水
    )

    val profiles: List<ChineseZodiacProfile> = listOf(
        ChineseZodiacProfile(
            index = 0, key = "rat", earthlyBranch = "子", earthlyBranchPinyin = "Zǐ",
            fixedElement = WuXingElement.WATER, isYang = true, doubleHourRange = "23:00–01:00",
            sanHeIndices = listOf(4, 8), liuHeIndex = 1, liuChongIndex = 6,
            xiangXingIndices = listOf(3), xiangHaiIndex = 7,
            luckyNumbers = listOf(2, 3), sampleYears = listOf(1984, 1996, 2008, 2020, 2032),
        ),
        ChineseZodiacProfile(
            index = 1, key = "ox", earthlyBranch = "丑", earthlyBranchPinyin = "Chǒu",
            fixedElement = WuXingElement.EARTH, isYang = false, doubleHourRange = "01:00–03:00",
            sanHeIndices = listOf(5, 9), liuHeIndex = 0, liuChongIndex = 7,
            xiangXingIndices = listOf(7, 10), xiangHaiIndex = 6,
            luckyNumbers = listOf(1, 4), sampleYears = listOf(1985, 1997, 2009, 2021, 2033),
        ),
        ChineseZodiacProfile(
            index = 2, key = "tiger", earthlyBranch = "寅", earthlyBranchPinyin = "Yín",
            fixedElement = WuXingElement.WOOD, isYang = true, doubleHourRange = "03:00–05:00",
            sanHeIndices = listOf(6, 10), liuHeIndex = 11, liuChongIndex = 8,
            xiangXingIndices = listOf(5, 8), xiangHaiIndex = 5,
            luckyNumbers = listOf(1, 3, 4), sampleYears = listOf(1986, 1998, 2010, 2022, 2034),
        ),
        ChineseZodiacProfile(
            index = 3, key = "rabbit", earthlyBranch = "卯", earthlyBranchPinyin = "Mǎo",
            fixedElement = WuXingElement.WOOD, isYang = false, doubleHourRange = "05:00–07:00",
            sanHeIndices = listOf(7, 11), liuHeIndex = 10, liuChongIndex = 9,
            xiangXingIndices = listOf(0), xiangHaiIndex = 4,
            luckyNumbers = listOf(3, 4, 6), sampleYears = listOf(1987, 1999, 2011, 2023, 2035),
        ),
        ChineseZodiacProfile(
            index = 4, key = "dragon", earthlyBranch = "辰", earthlyBranchPinyin = "Chén",
            fixedElement = WuXingElement.EARTH, isYang = true, doubleHourRange = "07:00–09:00",
            sanHeIndices = listOf(0, 8), liuHeIndex = 9, liuChongIndex = 10,
            xiangXingIndices = listOf(4), xiangHaiIndex = 3,
            luckyNumbers = listOf(1, 6, 7), sampleYears = listOf(1988, 2000, 2012, 2024, 2036),
        ),
        ChineseZodiacProfile(
            index = 5, key = "snake", earthlyBranch = "巳", earthlyBranchPinyin = "Sì",
            fixedElement = WuXingElement.FIRE, isYang = false, doubleHourRange = "09:00–11:00",
            sanHeIndices = listOf(1, 9), liuHeIndex = 8, liuChongIndex = 11,
            xiangXingIndices = listOf(2, 8), xiangHaiIndex = 2,
            luckyNumbers = listOf(2, 8, 9), sampleYears = listOf(1989, 2001, 2013, 2025, 2037),
        ),
        ChineseZodiacProfile(
            index = 6, key = "horse", earthlyBranch = "午", earthlyBranchPinyin = "Wǔ",
            fixedElement = WuXingElement.FIRE, isYang = true, doubleHourRange = "11:00–13:00",
            sanHeIndices = listOf(2, 10), liuHeIndex = 7, liuChongIndex = 0,
            xiangXingIndices = listOf(6), xiangHaiIndex = 1,
            luckyNumbers = listOf(2, 3, 7), sampleYears = listOf(1990, 2002, 2014, 2026, 2038),
        ),
        ChineseZodiacProfile(
            index = 7, key = "goat", earthlyBranch = "未", earthlyBranchPinyin = "Wèi",
            fixedElement = WuXingElement.EARTH, isYang = false, doubleHourRange = "13:00–15:00",
            sanHeIndices = listOf(3, 11), liuHeIndex = 6, liuChongIndex = 1,
            xiangXingIndices = listOf(1, 10), xiangHaiIndex = 0,
            luckyNumbers = listOf(2, 7), sampleYears = listOf(1991, 2003, 2015, 2027, 2039),
        ),
        ChineseZodiacProfile(
            index = 8, key = "monkey", earthlyBranch = "申", earthlyBranchPinyin = "Shēn",
            fixedElement = WuXingElement.METAL, isYang = true, doubleHourRange = "15:00–17:00",
            sanHeIndices = listOf(0, 4), liuHeIndex = 5, liuChongIndex = 2,
            xiangXingIndices = listOf(2, 5), xiangHaiIndex = 11,
            luckyNumbers = listOf(4, 9), sampleYears = listOf(1992, 2004, 2016, 2028, 2040),
        ),
        ChineseZodiacProfile(
            index = 9, key = "rooster", earthlyBranch = "酉", earthlyBranchPinyin = "Yǒu",
            fixedElement = WuXingElement.METAL, isYang = false, doubleHourRange = "17:00–19:00",
            sanHeIndices = listOf(1, 5), liuHeIndex = 4, liuChongIndex = 3,
            xiangXingIndices = listOf(9), xiangHaiIndex = 10,
            luckyNumbers = listOf(5, 7, 8), sampleYears = listOf(1993, 2005, 2017, 2029, 2041),
        ),
        ChineseZodiacProfile(
            index = 10, key = "dog", earthlyBranch = "戌", earthlyBranchPinyin = "Xū",
            fixedElement = WuXingElement.EARTH, isYang = true, doubleHourRange = "19:00–21:00",
            sanHeIndices = listOf(2, 6), liuHeIndex = 3, liuChongIndex = 4,
            xiangXingIndices = listOf(1, 7), xiangHaiIndex = 9,
            luckyNumbers = listOf(3, 4, 9), sampleYears = listOf(1994, 2006, 2018, 2030, 2042),
        ),
        ChineseZodiacProfile(
            index = 11, key = "pig", earthlyBranch = "亥", earthlyBranchPinyin = "Hài",
            fixedElement = WuXingElement.WATER, isYang = false, doubleHourRange = "21:00–23:00",
            sanHeIndices = listOf(3, 7), liuHeIndex = 2, liuChongIndex = 5,
            xiangXingIndices = listOf(11), xiangHaiIndex = 8,
            luckyNumbers = listOf(2, 5, 8), sampleYears = listOf(1995, 2007, 2019, 2031, 2043),
        ),
    )

    private val aliasMap: Map<String, Int> = mapOf(
        "rat" to 0, "mouse" to 0, "鼠" to 0, "子" to 0, "子鼠" to 0, "老鼠" to 0,
        "ox" to 1, "cow" to 1, "bull" to 1, "牛" to 1, "丑" to 1, "丑牛" to 1,
        "tiger" to 2, "虎" to 2, "寅" to 2, "寅虎" to 2, "老虎" to 2,
        "rabbit" to 3, "hare" to 3, "bunny" to 3, "兔" to 3, "卯" to 3, "卯兔" to 3, "兔子" to 3,
        "dragon" to 4, "loong" to 4, "龙" to 4, "龍" to 4, "辰" to 4, "辰龙" to 4,
        "snake" to 5, "serpent" to 5, "蛇" to 5, "巳" to 5, "巳蛇" to 5,
        "horse" to 6, "马" to 6, "馬" to 6, "午" to 6, "午马" to 6,
        "goat" to 7, "sheep" to 7, "ram" to 7, "羊" to 7, "未" to 7, "未羊" to 7,
        "monkey" to 8, "猴" to 8, "申" to 8, "申猴" to 8, "猴子" to 8,
        "rooster" to 9, "chicken" to 9, "cock" to 9, "鸡" to 9, "雞" to 9, "酉" to 9, "酉鸡" to 9,
        "dog" to 10, "狗" to 10, "犬" to 10, "戌" to 10, "戌狗" to 10,
        "pig" to 11, "boar" to 11, "猪" to 11, "豬" to 11, "亥" to 11, "亥猪" to 11,
    )

    fun resolve(query: String): ChineseZodiacProfile? {
        val norm = query.trim().lowercase()
        if (norm.isEmpty()) return null
        norm.toIntOrNull()?.let { num ->
            if (num in 0..11) return profiles[num]
            if (num in 1900..2100) return computeByYear(num).zodiac
        }
        aliasMap[norm]?.let { return profiles[it] }
        for ((alias, idx) in aliasMap) {
            if (norm.contains(alias)) return profiles[idx]
        }
        return null
    }

    /** 寿星公式精确计算阳历立春日期（2 月 3/4/5 日） */
    fun liChunDayOfFebruary(year: Int): Int {
        val y = year % 100
        val c = when {
            year < 2000 -> 4.6295
            year < 2100 -> 3.87
            else -> 4.15
        }
        val base = floor(y * 0.2422 + c).toInt() - floor((y - 1) / 4.0).toInt()
        // 特殊修正年份
        val adjusted = if (year == 2026) 4 else base
        return adjusted.coerceIn(3, 5)
    }

    fun computeByYear(year: Int): SexagenaryYearInfo {
        val safeYear = year.coerceIn(1900, 2100)
        return buildYearInfo(
            inputYear = safeYear,
            effectiveYear = safeYear,
            liChunDay = liChunDayOfFebruary(safeYear),
            beforeLiChun = false,
        )
    }

    fun computeBySolarDate(year: Int, month: Int, day: Int): SexagenaryYearInfo {
        val safeYear = year.coerceIn(1900, 2100)
        val safeMonth = month.coerceIn(1, 12)
        val safeDay = day.coerceIn(1, 31)
        val liChunDay = liChunDayOfFebruary(safeYear)
        val beforeLiChun = safeMonth < 2 || (safeMonth == 2 && safeDay < liChunDay)
        val effectiveYear = if (beforeLiChun) (safeYear - 1).coerceAtLeast(1900) else safeYear
        return buildYearInfo(
            inputYear = safeYear,
            effectiveYear = effectiveYear,
            liChunDay = liChunDay,
            beforeLiChun = beforeLiChun,
        )
    }

    private fun buildYearInfo(
        inputYear: Int,
        effectiveYear: Int,
        liChunDay: Int,
        beforeLiChun: Boolean,
    ): SexagenaryYearInfo {
        val stemIdx = ((effectiveYear - 4) % 10 + 10) % 10
        val branchIdx = ((effectiveYear - 4) % 12 + 12) % 12
        val cycle60 = ((effectiveYear - 4) % 60 + 60) % 60
        val naYin = naYinTable[cycle60 / 2]
        val profile = profiles[branchIdx]
        val stemChar = heavenlyStems[stemIdx]
        return SexagenaryYearInfo(
            inputYear = inputYear,
            effectiveYear = effectiveYear,
            heavenlyStemIndex = stemIdx,
            heavenlyStem = stemChar,
            earthlyBranchIndex = branchIdx,
            earthlyBranch = profile.earthlyBranch,
            ganZhi = "$stemChar${profile.earthlyBranch}",
            zodiac = profile,
            stemElement = stemElements[stemIdx],
            naYinKey = naYin.key,
            naYinElement = naYin.element,
            liChunMonth = 2,
            liChunDay = liChunDay,
            beforeLiChunAdjusted = beforeLiChun,
        )
    }

    fun computeSynastry(
        primaryIndex: Int,
        partnerIndex: Int,
        primaryElement: WuXingElement? = null,
        partnerElement: WuXingElement? = null,
    ): ZodiacSynastryReport {
        val a = profiles[((primaryIndex % 12) + 12) % 12]
        val b = profiles[((partnerIndex % 12) + 12) % 12]
        val elemA = primaryElement ?: a.fixedElement
        val elemB = partnerElement ?: b.fixedElement

        val relation = when {
            a.index == b.index -> ZodiacRelationType.SAME
            a.liuHeIndex == b.index -> ZodiacRelationType.LIU_HE
            b.index in a.sanHeIndices -> ZodiacRelationType.SAN_HE
            a.liuChongIndex == b.index -> ZodiacRelationType.LIU_CHONG
            b.index in a.xiangXingIndices -> ZodiacRelationType.XIANG_XING
            a.xiangHaiIndex == b.index -> ZodiacRelationType.XIANG_HAI
            else -> ZodiacRelationType.NEUTRAL
        }

        val (baseOverall, baseAff, baseComm, baseSyn) = when (relation) {
            ZodiacRelationType.LIU_HE -> Quad(95, 96, 94, 95)
            ZodiacRelationType.SAN_HE -> Quad(92, 90, 93, 95)
            ZodiacRelationType.SAME -> Quad(82, 85, 86, 78)
            ZodiacRelationType.NEUTRAL -> Quad(78, 76, 80, 77)
            ZodiacRelationType.XIANG_HAI -> Quad(64, 66, 62, 65)
            ZodiacRelationType.XIANG_XING -> Quad(61, 63, 58, 64)
            ZodiacRelationType.LIU_CHONG -> Quad(56, 60, 52, 58)
        }

        // 五行生克加权：相生 +4，比和 +2，相克 -4
        val elemDelta = when {
            isElementGenerating(elemA, elemB) || isElementGenerating(elemB, elemA) -> 4
            elemA == elemB -> 2
            isElementOvercoming(elemA, elemB) || isElementOvercoming(elemB, elemA) -> -4
            else -> 0
        }
        val elemHarmony = when {
            isElementGenerating(elemA, elemB) || isElementGenerating(elemB, elemA) -> "generating"
            elemA == elemB -> "resonant"
            isElementOvercoming(elemA, elemB) || isElementOvercoming(elemB, elemA) -> "balancing"
            else -> "complementary"
        }

        return ZodiacSynastryReport(
            primary = a,
            partner = b,
            relationType = relation,
            overallScore = (baseOverall + elemDelta).coerceIn(48, 99),
            affinityScore = (baseAff + elemDelta).coerceIn(45, 99),
            communicationScore = (baseComm + elemDelta).coerceIn(45, 99),
            synergyScore = (baseSyn + elemDelta).coerceIn(45, 99),
            elementHarmony = elemHarmony,
        )
    }

    private fun isElementGenerating(a: WuXingElement, b: WuXingElement): Boolean = when (a) {
        WuXingElement.WOOD -> b == WuXingElement.FIRE
        WuXingElement.FIRE -> b == WuXingElement.EARTH
        WuXingElement.EARTH -> b == WuXingElement.METAL
        WuXingElement.METAL -> b == WuXingElement.WATER
        WuXingElement.WATER -> b == WuXingElement.WOOD
    }

    private fun isElementOvercoming(a: WuXingElement, b: WuXingElement): Boolean = when (a) {
        WuXingElement.WOOD -> b == WuXingElement.EARTH
        WuXingElement.EARTH -> b == WuXingElement.WATER
        WuXingElement.WATER -> b == WuXingElement.FIRE
        WuXingElement.FIRE -> b == WuXingElement.METAL
        WuXingElement.METAL -> b == WuXingElement.WOOD
    }

    private data class Quad(val a: Int, val b: Int, val c: Int, val d: Int)
}
