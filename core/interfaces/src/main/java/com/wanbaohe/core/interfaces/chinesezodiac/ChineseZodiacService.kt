package com.wanbaohe.core.interfaces.chinesezodiac

enum class ZodiacStageMode {
    STAGE,
    RELATIONS,
    SYNASTRY,
    TIMELINE,
}

enum class WuXingElement(val nativeIndex: Int) {
    WOOD(0),
    FIRE(1),
    EARTH(2),
    METAL(3),
    WATER(4),
}

enum class ZodiacRelationType {
    LIU_HE,
    SAN_HE,
    LIU_CHONG,
    XIANG_XING,
    XIANG_HAI,
    SAME,
    NEUTRAL,
}

data class ChineseZodiacProfile(
    val index: Int,
    val key: String,
    val earthlyBranch: String,
    val earthlyBranchPinyin: String,
    val fixedElement: WuXingElement,
    val isYang: Boolean,
    val doubleHourRange: String,
    val sanHeIndices: List<Int>,
    val liuHeIndex: Int,
    val liuChongIndex: Int,
    val xiangXingIndices: List<Int>,
    val xiangHaiIndex: Int,
    val luckyNumbers: List<Int>,
    val sampleYears: List<Int>,
)

data class SexagenaryYearInfo(
    val inputYear: Int,
    val effectiveYear: Int,
    val heavenlyStemIndex: Int,
    val heavenlyStem: String,
    val earthlyBranchIndex: Int,
    val earthlyBranch: String,
    val ganZhi: String,
    val zodiac: ChineseZodiacProfile,
    val stemElement: WuXingElement,
    val naYinKey: String,
    val naYinElement: WuXingElement,
    val liChunMonth: Int,
    val liChunDay: Int,
    val beforeLiChunAdjusted: Boolean,
)

data class ZodiacSynastryReport(
    val primary: ChineseZodiacProfile,
    val partner: ChineseZodiacProfile,
    val relationType: ZodiacRelationType,
    val overallScore: Int,
    val affinityScore: Int,
    val communicationScore: Int,
    val synergyScore: Int,
    val elementHarmony: String,
)

interface ChineseZodiacService {
    val zodiacs: List<ChineseZodiacProfile>

    fun zodiacByIndex(index: Int): ChineseZodiacProfile

    fun zodiacByKeyOrName(query: String): ChineseZodiacProfile?

    fun computeByYear(year: Int): SexagenaryYearInfo

    /** 按阳历年月日计算干支生肖（严格支持立春分界） */
    fun computeBySolarDate(year: Int, month: Int, day: Int): SexagenaryYearInfo

    fun computeSynastry(
        primaryIndex: Int,
        partnerIndex: Int,
        primaryElement: WuXingElement? = null,
        partnerElement: WuXingElement? = null,
    ): ZodiacSynastryReport

    fun buildDeepLink(
        zodiacKey: String? = null,
        partnerKey: String? = null,
        mode: ZodiacStageMode = ZodiacStageMode.STAGE,
        year: Int? = null,
    ): String
}
