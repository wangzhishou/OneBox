package com.wanbaohe.constellation.data

import com.wanbaohe.core.interfaces.constellation.BirthSkyProfile
import com.wanbaohe.core.interfaces.constellation.ConstellationService
import com.wanbaohe.core.interfaces.constellation.ConstellationStageMode
import com.wanbaohe.core.interfaces.constellation.MansionProfile
import com.wanbaohe.core.interfaces.constellation.SkySystem
import com.wanbaohe.core.interfaces.constellation.SynastryReport
import com.wanbaohe.core.interfaces.constellation.ZodiacProfile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultConstellationService @Inject constructor() : ConstellationService {

    override val zodiacs: List<ZodiacProfile> = ConstellationCatalog.zodiacs
    override val mansions: List<MansionProfile> = ConstellationCatalog.mansions

    override fun zodiacByIndex(index: Int): ZodiacProfile {
        val wrapped = ((index % zodiacs.size) + zodiacs.size) % zodiacs.size
        return zodiacs[wrapped]
    }

    override fun zodiacByKeyOrName(query: String): ZodiacProfile? =
        ConstellationCatalog.zodiacByKeyOrName(query)

    override fun zodiacForDate(month: Int, day: Int): ZodiacProfile =
        ConstellationCatalog.zodiacForDate(month, day)

    override fun mansionByIndex(index: Int): MansionProfile {
        val wrapped = ((index % mansions.size) + mansions.size) % mansions.size
        return mansions[wrapped]
    }

    override fun computeBirthSky(year: Int, month: Int, day: Int, hour: Int): BirthSkyProfile =
        BirthSkyCalculator.compute(year, month, day, hour)

    override fun computeSynastry(primaryIndex: Int, partnerIndex: Int): SynastryReport =
        ConstellationCatalog.computeSynastry(primaryIndex, partnerIndex)

    override fun buildDeepLink(
        signKey: String,
        partnerKey: String?,
        mode: ConstellationStageMode,
        system: SkySystem,
        mansionIndex: Int?,
    ): String = buildString {
        append("onebox://screen/Constellation?sign=").append(signKey)
        if (!partnerKey.isNullOrBlank()) append("&partner=").append(partnerKey)
        append("&mode=").append(mode.name.lowercase())
        if (system == SkySystem.EASTERN_MANSIONS) append("&system=mansions")
        if (mansionIndex != null) append("&mansion=").append(mansionIndex)
    }
}
