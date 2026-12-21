package com.wanbaohe.core.interfaces.constellation

enum class ZodiacElement { FIRE, EARTH, AIR, WATER }

enum class ZodiacModality { CARDINAL, FIXED, MUTABLE }

enum class FourSymbol { AZURE_DRAGON, BLACK_TORTOISE, WHITE_TIGER, VERMILION_BIRD }

enum class SkySystem { WESTERN_ZODIAC, EASTERN_MANSIONS }

enum class ConstellationStageMode { CONSTELLATION, ZODIAC_RING, SYNASTRY, GYRO_SKY }

data class BrightStarSpec(
    val index: Int,
    val code: String,
    val nameEn: String,
    val nameZh: String,
    val bayer: String,
    val magnitude: Float,
    val distanceLy: Int,
    val spectralClass: String,
)

data class ZodiacProfile(
    val index: Int,
    val key: String,
    val symbol: String,
    val element: ZodiacElement,
    val modality: ZodiacModality,
    val rulingPlanetKey: String,
    val startMonth: Int,
    val startDay: Int,
    val endMonth: Int,
    val endDay: Int,
    val alphaStar: BrightStarSpec,
    val stars: List<BrightStarSpec>,
)

data class MansionProfile(
    val index: Int,
    val key: String,
    val charZh: String,
    val pinyin: String,
    val symbol: FourSymbol,
    val sevenLuminaryKey: String,
    val beastKey: String,
    val determinantStarEn: String,
    val determinantStarZh: String,
    val distanceLy: Int,
    val correspondingZodiacIndex: Int,
)

data class PlanetaryPositions(
    val sunLonDeg: Float,
    val moonLonDeg: Float,
    val mercuryLonDeg: Float,
    val venusLonDeg: Float,
    val marsLonDeg: Float,
    val jupiterLonDeg: Float,
    val saturnLonDeg: Float,
) {
    fun toFloatArray(): FloatArray = floatArrayOf(
        sunLonDeg,
        moonLonDeg,
        mercuryLonDeg,
        venusLonDeg,
        marsLonDeg,
        jupiterLonDeg,
        saturnLonDeg,
    )
}

data class BirthSkyProfile(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val sunSignIndex: Int,
    val moonSignIndex: Int,
    val risingSignIndex: Int,
    val mansionIndex: Int,
    val lunarPhaseFraction: Float,
    val planets: PlanetaryPositions,
)

data class SynastryReport(
    val primaryIndex: Int,
    val partnerIndex: Int,
    val overallScore: Int,
    val chemistryScore: Int,
    val communicationScore: Int,
    val emotionalScore: Int,
    val aspectDegrees: Int,
    val harmonicType: String,
)

interface ConstellationService {
    val zodiacs: List<ZodiacProfile>
    val mansions: List<MansionProfile>

    fun zodiacByIndex(index: Int): ZodiacProfile
    fun zodiacByKeyOrName(query: String): ZodiacProfile?
    fun zodiacForDate(month: Int, day: Int): ZodiacProfile
    fun mansionByIndex(index: Int): MansionProfile
    fun computeBirthSky(year: Int, month: Int, day: Int, hour: Int = 12): BirthSkyProfile
    fun computeSynastry(primaryIndex: Int, partnerIndex: Int): SynastryReport
    fun buildDeepLink(
        signKey: String,
        partnerKey: String? = null,
        mode: ConstellationStageMode = ConstellationStageMode.CONSTELLATION,
        system: SkySystem = SkySystem.WESTERN_ZODIAC,
        mansionIndex: Int? = null,
    ): String
}
