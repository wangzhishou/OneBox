package com.wanbaohe.chinesezodiac.data

import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacProfile
import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacService
import com.wanbaohe.core.interfaces.chinesezodiac.SexagenaryYearInfo
import com.wanbaohe.core.interfaces.chinesezodiac.WuXingElement
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacSynastryReport
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultChineseZodiacService @Inject constructor() : ChineseZodiacService {

    override val zodiacs: List<ChineseZodiacProfile> = ChineseZodiacCatalog.profiles

    override fun zodiacByIndex(index: Int): ChineseZodiacProfile =
        zodiacs[((index % 12) + 12) % 12]

    override fun zodiacByKeyOrName(query: String): ChineseZodiacProfile? =
        ChineseZodiacCatalog.resolve(query)

    override fun computeByYear(year: Int): SexagenaryYearInfo =
        ChineseZodiacCatalog.computeByYear(year)

    override fun computeBySolarDate(year: Int, month: Int, day: Int): SexagenaryYearInfo =
        ChineseZodiacCatalog.computeBySolarDate(year, month, day)

    override fun computeSynastry(
        primaryIndex: Int,
        partnerIndex: Int,
        primaryElement: WuXingElement?,
        partnerElement: WuXingElement?,
    ): ZodiacSynastryReport = ChineseZodiacCatalog.computeSynastry(
        primaryIndex = primaryIndex,
        partnerIndex = partnerIndex,
        primaryElement = primaryElement,
        partnerElement = partnerElement,
    )

    override fun buildDeepLink(
        zodiacKey: String?,
        partnerKey: String?,
        mode: ZodiacStageMode,
        year: Int?,
    ): String {
        val params = buildList {
            if (!zodiacKey.isNullOrBlank()) add("zodiac=${encode(zodiacKey)}")
            if (!partnerKey.isNullOrBlank()) add("partner=${encode(partnerKey)}")
            if (mode != ZodiacStageMode.STAGE) add("mode=${encode(mode.name.lowercase())}")
            if (year != null) add("year=$year")
        }
        return if (params.isEmpty()) {
            "onebox://screen/ChineseZodiac"
        } else {
            "onebox://screen/ChineseZodiac?${params.joinToString("&")}"
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
