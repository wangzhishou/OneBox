package com.wanbaohe.constellation.data

import com.wanbaohe.core.interfaces.constellation.BrightStarSpec
import com.wanbaohe.core.interfaces.constellation.FourSymbol
import com.wanbaohe.core.interfaces.constellation.MansionProfile
import com.wanbaohe.core.interfaces.constellation.SynastryReport
import com.wanbaohe.core.interfaces.constellation.ZodiacElement
import com.wanbaohe.core.interfaces.constellation.ZodiacModality
import com.wanbaohe.core.interfaces.constellation.ZodiacProfile
import kotlin.math.abs
import kotlin.math.min

/**
 * 12 黄道星座与 28 东方星宿核心天文目录与合盘引擎（与 C++ StarCatalog 严格按索引一一对齐）。
 */
object ConstellationCatalog {

    val zodiacs: List<ZodiacProfile> = listOf(
        ZodiacProfile(
            index = 0, key = "aries", symbol = "♈",
            element = ZodiacElement.FIRE, modality = ZodiacModality.CARDINAL,
            rulingPlanetKey = "mars", startMonth = 3, startDay = 21, endMonth = 4, endDay = 19,
            alphaStar = BrightStarSpec(0, "hamal", "Hamal", "娄宿三", "α Ari", 2.00f, 66, "K2 III"),
            stars = listOf(
                BrightStarSpec(0, "hamal", "Hamal", "娄宿三", "α Ari", 2.00f, 66, "K2 III"),
                BrightStarSpec(1, "sheratan", "Sheratan", "娄宿一", "β Ari", 2.64f, 60, "A5 V"),
                BrightStarSpec(2, "mesarthim", "Mesarthim", "娄宿二", "γ Ari", 3.88f, 164, "A1p"),
                BrightStarSpec(3, "41_ari", "Bharani", "胃宿三", "41 Ari", 3.63f, 165, "B8 V"),
            ),
        ),
        ZodiacProfile(
            index = 1, key = "taurus", symbol = "♉",
            element = ZodiacElement.EARTH, modality = ZodiacModality.FIXED,
            rulingPlanetKey = "venus", startMonth = 4, startDay = 20, endMonth = 5, endDay = 20,
            alphaStar = BrightStarSpec(0, "aldebaran", "Aldebaran", "毕宿五", "α Tau", 0.85f, 65, "K5 III"),
            stars = listOf(
                BrightStarSpec(0, "aldebaran", "Aldebaran", "毕宿五", "α Tau", 0.85f, 65, "K5 III"),
                BrightStarSpec(1, "elnath", "Elnath", "五车五", "β Tau", 1.65f, 134, "B7 III"),
                BrightStarSpec(2, "tianguan", "Tianguan", "天关", "ζ Tau", 3.00f, 440, "B4 IIIp"),
                BrightStarSpec(6, "alcyone", "Alcyone", "昴宿六", "η Tau", 2.87f, 440, "B7 III"),
            ),
        ),
        ZodiacProfile(
            index = 2, key = "gemini", symbol = "♊",
            element = ZodiacElement.AIR, modality = ZodiacModality.MUTABLE,
            rulingPlanetKey = "mercury", startMonth = 5, startDay = 21, endMonth = 6, endDay = 21,
            alphaStar = BrightStarSpec(0, "pollux", "Pollux", "北河三", "β Gem", 1.14f, 34, "K0 III"),
            stars = listOf(
                BrightStarSpec(0, "pollux", "Pollux", "北河三", "β Gem", 1.14f, 34, "K0 III"),
                BrightStarSpec(1, "castor", "Castor", "北河二", "α Gem", 1.58f, 51, "A1 V"),
                BrightStarSpec(2, "alhena", "Alhena", "井宿三", "γ Gem", 1.93f, 109, "A0 IV"),
                BrightStarSpec(4, "mebsuta", "Mebsuta", "井宿五", "ε Gem", 2.98f, 840, "G8 Ib"),
            ),
        ),
        ZodiacProfile(
            index = 3, key = "cancer", symbol = "♋",
            element = ZodiacElement.WATER, modality = ZodiacModality.CARDINAL,
            rulingPlanetKey = "moon", startMonth = 6, startDay = 22, endMonth = 7, endDay = 22,
            alphaStar = BrightStarSpec(0, "tarf", "Tarf", "柳宿增十", "β Cnc", 3.52f, 290, "K4 III"),
            stars = listOf(
                BrightStarSpec(0, "tarf", "Tarf", "柳宿增十", "β Cnc", 3.52f, 290, "K4 III"),
                BrightStarSpec(1, "asellus_australis", "Asellus Australis", "鬼宿四", "δ Cnc", 3.94f, 136, "K0 III"),
                BrightStarSpec(2, "asellus_borealis", "Asellus Borealis", "鬼宿三", "γ Cnc", 4.66f, 181, "A1 IV"),
                BrightStarSpec(4, "acubens", "Acubens", "柳宿增三", "α Cnc", 4.25f, 173, "A5 m"),
            ),
        ),
        ZodiacProfile(
            index = 4, key = "leo", symbol = "♌",
            element = ZodiacElement.FIRE, modality = ZodiacModality.FIXED,
            rulingPlanetKey = "sun", startMonth = 7, startDay = 23, endMonth = 8, endDay = 22,
            alphaStar = BrightStarSpec(0, "regulus", "Regulus", "轩辕十四", "α Leo", 1.35f, 79, "B8 IV"),
            stars = listOf(
                BrightStarSpec(0, "regulus", "Regulus", "轩辕十四", "α Leo", 1.35f, 79, "B8 IV"),
                BrightStarSpec(1, "denebola", "Denebola", "五帝座一", "β Leo", 2.14f, 36, "A3 V"),
                BrightStarSpec(2, "algieba", "Algieba", "轩辕十二", "γ Leo", 2.01f, 130, "K1 III"),
                BrightStarSpec(6, "eta_leo", "Al Jabhah", "轩辕十三", "η Leo", 3.52f, 1270, "A0 Ib"),
            ),
        ),
        ZodiacProfile(
            index = 5, key = "virgo", symbol = "♍",
            element = ZodiacElement.EARTH, modality = ZodiacModality.MUTABLE,
            rulingPlanetKey = "mercury", startMonth = 8, startDay = 23, endMonth = 9, endDay = 22,
            alphaStar = BrightStarSpec(0, "spica", "Spica", "角宿一", "α Vir", 0.97f, 250, "B1 III"),
            stars = listOf(
                BrightStarSpec(0, "spica", "Spica", "角宿一", "α Vir", 0.97f, 250, "B1 III"),
                BrightStarSpec(1, "porrima", "Porrima", "太微左垣二", "γ Vir", 2.74f, 38, "F0 V"),
                BrightStarSpec(2, "vindemiatrix", "Vindemiatrix", "东次将", "ε Vir", 2.83f, 110, "G8 III"),
                BrightStarSpec(3, "heze", "Heze", "角宿二", "ζ Vir", 3.38f, 74, "A3 V"),
            ),
        ),
        ZodiacProfile(
            index = 6, key = "libra", symbol = "♎",
            element = ZodiacElement.AIR, modality = ZodiacModality.CARDINAL,
            rulingPlanetKey = "venus", startMonth = 9, startDay = 23, endMonth = 10, endDay = 23,
            alphaStar = BrightStarSpec(0, "zubeneschamali", "Zubeneschamali", "氐宿四", "β Lib", 2.61f, 185, "B8 V"),
            stars = listOf(
                BrightStarSpec(0, "zubeneschamali", "Zubeneschamali", "氐宿四", "β Lib", 2.61f, 185, "B8 V"),
                BrightStarSpec(1, "zubenelgenubi", "Zubenelgenubi", "氐宿一", "α Lib", 2.75f, 76, "A3 IV"),
                BrightStarSpec(2, "brachium", "Brachium", "折威七", "σ Lib", 3.29f, 288, "M3 III"),
                BrightStarSpec(3, "zubenelhakrabi", "Zubenelhakrabi", "氐宿三", "γ Lib", 3.91f, 163, "G8 III"),
            ),
        ),
        ZodiacProfile(
            index = 7, key = "scorpio", symbol = "♏",
            element = ZodiacElement.WATER, modality = ZodiacModality.FIXED,
            rulingPlanetKey = "pluto", startMonth = 10, startDay = 24, endMonth = 11, endDay = 22,
            alphaStar = BrightStarSpec(0, "antares", "Antares", "心宿二", "α Sco", 0.96f, 550, "M1.5 Iab"),
            stars = listOf(
                BrightStarSpec(0, "antares", "Antares", "心宿二", "α Sco", 0.96f, 550, "M1.5 Iab"),
                BrightStarSpec(1, "shaula", "Shaula", "尾宿八", "λ Sco", 1.63f, 570, "B2 IV"),
                BrightStarSpec(2, "sargas", "Sargas", "尾宿五", "θ Sco", 1.87f, 300, "F1 II"),
                BrightStarSpec(4, "larawag", "Larawag", "尾宿二", "ε Sco", 2.29f, 64, "K1 III"),
            ),
        ),
        ZodiacProfile(
            index = 8, key = "sagittarius", symbol = "♐",
            element = ZodiacElement.FIRE, modality = ZodiacModality.MUTABLE,
            rulingPlanetKey = "jupiter", startMonth = 11, startDay = 23, endMonth = 12, endDay = 21,
            alphaStar = BrightStarSpec(0, "kaus_australis", "Kaus Australis", "箕宿三", "ε Sgr", 1.85f, 143, "B9.5 III"),
            stars = listOf(
                BrightStarSpec(0, "kaus_australis", "Kaus Australis", "箕宿三", "ε Sgr", 1.85f, 143, "B9.5 III"),
                BrightStarSpec(1, "nunki", "Nunki", "斗宿四", "σ Sgr", 2.02f, 228, "B2.5 V"),
                BrightStarSpec(2, "ascella", "Ascella", "斗宿六", "ζ Sgr", 2.60f, 89, "A2 III"),
                BrightStarSpec(4, "kaus_media", "Kaus Media", "箕宿二", "δ Sgr", 2.70f, 348, "K3 III"),
            ),
        ),
        ZodiacProfile(
            index = 9, key = "capricorn", symbol = "♑",
            element = ZodiacElement.EARTH, modality = ZodiacModality.CARDINAL,
            rulingPlanetKey = "saturn", startMonth = 12, startDay = 22, endMonth = 1, endDay = 19,
            alphaStar = BrightStarSpec(0, "deneb_algedi", "Deneb Algedi", "垒壁阵四", "δ Cap", 2.87f, 39, "A7 m"),
            stars = listOf(
                BrightStarSpec(0, "deneb_algedi", "Deneb Algedi", "垒壁阵四", "δ Cap", 2.87f, 39, "A7 m"),
                BrightStarSpec(1, "dabih", "Dabih", "牛宿一", "β Cap", 3.08f, 328, "K0 II"),
                BrightStarSpec(2, "algedi", "Algedi", "牛宿二", "α² Cap", 3.58f, 109, "G8 III"),
                BrightStarSpec(6, "omega_cap", "Baten Algiedi", "天田二", "ω Cap", 4.11f, 630, "K4 III"),
            ),
        ),
        ZodiacProfile(
            index = 10, key = "aquarius", symbol = "♒",
            element = ZodiacElement.AIR, modality = ZodiacModality.FIXED,
            rulingPlanetKey = "uranus", startMonth = 1, startDay = 20, endMonth = 2, endDay = 18,
            alphaStar = BrightStarSpec(0, "sadalsuud", "Sadalsuud", "虚宿一", "β Aqr", 2.90f, 540, "G0 Ib"),
            stars = listOf(
                BrightStarSpec(0, "sadalsuud", "Sadalsuud", "虚宿一", "β Aqr", 2.90f, 540, "G0 Ib"),
                BrightStarSpec(1, "sadalmelik", "Sadalmelik", "危宿一", "α Aqr", 2.94f, 520, "G2 Ib"),
                BrightStarSpec(2, "skat", "Skat", "羽林军廿六", "δ Aqr", 3.27f, 160, "A3 V"),
                BrightStarSpec(6, "albali", "Albali", "女宿一", "ε Aqr", 3.77f, 208, "A1 V"),
            ),
        ),
        ZodiacProfile(
            index = 11, key = "pisces", symbol = "♓",
            element = ZodiacElement.WATER, modality = ZodiacModality.MUTABLE,
            rulingPlanetKey = "neptune", startMonth = 2, startDay = 19, endMonth = 3, endDay = 20,
            alphaStar = BrightStarSpec(0, "alrescha", "Alrescha", "外屏七", "α Psc", 3.82f, 151, "A0p"),
            stars = listOf(
                BrightStarSpec(0, "alrescha", "Alrescha", "外屏七", "α Psc", 3.82f, 151, "A0p"),
                BrightStarSpec(1, "kullat_nunu", "Alpherg", "右更二", "η Psc", 3.62f, 294, "G7 III"),
                BrightStarSpec(2, "gamma_psc", "Simmah", "霹雳二", "γ Psc", 3.70f, 138, "G9 III"),
                BrightStarSpec(10, "fumalsamakah", "Fumalsamakah", "霹雳一", "β Psc", 4.53f, 490, "B6 Ve"),
            ),
        ),
    )

    val mansions: List<MansionProfile> = listOf(
        // 东方青龙 0..6
        MansionProfile(0, "jiao", "角", "Jiǎo", FourSymbol.AZURE_DRAGON, "wood", "horn_dragon", "Spica", "角宿一", 250, 5),
        MansionProfile(1, "kang", "亢", "Kàng", FourSymbol.AZURE_DRAGON, "metal", "dragon", "κ Vir", "亢宿一", 223, 5),
        MansionProfile(2, "di", "氐", "Dī", FourSymbol.AZURE_DRAGON, "earth", "badger", "Zubenelgenubi", "氐宿一", 76, 6),
        MansionProfile(3, "fang", "房", "Fáng", FourSymbol.AZURE_DRAGON, "sun", "hare", "π Sco", "房宿一", 590, 7),
        MansionProfile(4, "xin", "心", "Xīn", FourSymbol.AZURE_DRAGON, "moon", "fox", "Antares", "心宿二", 550, 7),
        MansionProfile(5, "wei_tail", "尾", "Wěi", FourSymbol.AZURE_DRAGON, "fire", "tiger", "Shaula", "尾宿八", 570, 7),
        MansionProfile(6, "ji", "箕", "Jī", FourSymbol.AZURE_DRAGON, "water", "leopard", "Kaus Australis", "箕宿三", 143, 8),
        // 北方玄武 7..13
        MansionProfile(7, "dou", "斗", "Dǒu", FourSymbol.BLACK_TORTOISE, "wood", "unicorn", "Nunki", "斗宿四", 228, 8),
        MansionProfile(8, "niu", "牛", "Niú", FourSymbol.BLACK_TORTOISE, "metal", "ox", "Dabih", "牛宿一", 328, 9),
        MansionProfile(9, "nv", "女", "Nǚ", FourSymbol.BLACK_TORTOISE, "earth", "bat", "Albali", "女宿一", 208, 10),
        MansionProfile(10, "xu", "虚", "Xū", FourSymbol.BLACK_TORTOISE, "sun", "rat", "Sadalsuud", "虚宿一", 540, 10),
        MansionProfile(11, "wei_roof", "危", "Wēi", FourSymbol.BLACK_TORTOISE, "moon", "swallow", "Sadalmelik", "危宿一", 520, 10),
        MansionProfile(12, "shi", "室", "Shì", FourSymbol.BLACK_TORTOISE, "fire", "boar", "Markab", "室宿一", 133, 11),
        MansionProfile(13, "bi_wall", "壁", "Bì", FourSymbol.BLACK_TORTOISE, "water", "porcupine", "Algenib", "壁宿一", 390, 11),
        // 西方白虎 14..20
        MansionProfile(14, "kui", "奎", "Kuí", FourSymbol.WHITE_TIGER, "wood", "wolf", "Mirach", "奎宿九", 197, 11),
        MansionProfile(15, "lou", "娄", "Lóu", FourSymbol.WHITE_TIGER, "metal", "hound", "Sheratan", "娄宿一", 60, 0),
        MansionProfile(16, "wei_stomach", "胃", "Wèi", FourSymbol.WHITE_TIGER, "earth", "pheasant", "41 Ari", "胃宿三", 165, 0),
        MansionProfile(17, "mao", "昴", "Mǎo", FourSymbol.WHITE_TIGER, "sun", "rooster", "Alcyone", "昴宿六", 444, 1),
        MansionProfile(18, "bi_net", "毕", "Bì", FourSymbol.WHITE_TIGER, "moon", "raven", "Aldebaran", "毕宿五", 65, 1),
        MansionProfile(19, "zi", "觜", "Zī", FourSymbol.WHITE_TIGER, "fire", "monkey", "Meissa", "觜宿一", 1100, 1),
        MansionProfile(20, "shen", "参", "Shēn", FourSymbol.WHITE_TIGER, "water", "ape", "Betelgeuse", "参宿四", 548, 2),
        // 南方朱雀 21..27
        MansionProfile(21, "jing", "井", "Jǐng", FourSymbol.VERMILION_BIRD, "wood", "tapir", "Alhena", "井宿三", 109, 2),
        MansionProfile(22, "gui", "鬼", "Guǐ", FourSymbol.VERMILION_BIRD, "metal", "goat", "Asellus Australis", "鬼宿四", 136, 3),
        MansionProfile(23, "liu", "柳", "Liǔ", FourSymbol.VERMILION_BIRD, "earth", "roebuck", "δ Hya", "柳宿一", 160, 3),
        MansionProfile(24, "xing", "星", "Xīng", FourSymbol.VERMILION_BIRD, "sun", "horse", "Alphard", "星宿一", 177, 4),
        MansionProfile(25, "zhang", "张", "Zhāng", FourSymbol.VERMILION_BIRD, "moon", "deer", "λ Hya", "张宿二", 115, 4),
        MansionProfile(26, "yi", "翼", "Yì", FourSymbol.VERMILION_BIRD, "fire", "serpent", "Alkes", "翼宿一", 159, 5),
        MansionProfile(27, "zhen", "轸", "Zhěn", FourSymbol.VERMILION_BIRD, "water", "worm", "Gienah", "轸宿一", 154, 5),
    )

    private val aliasMap: Map<String, Int> = mapOf(
        "aries" to 0, "白羊" to 0, "白羊座" to 0, "牡羊" to 0, "牡羊座" to 0,
        "taurus" to 1, "金牛" to 1, "金牛座" to 1,
        "gemini" to 2, "双子" to 2, "双子座" to 2, "雙子" to 2, "雙子座" to 2,
        "cancer" to 3, "巨蟹" to 3, "巨蟹座" to 3,
        "leo" to 4, "狮子" to 4, "狮子座" to 4, "獅子" to 4, "獅子座" to 4,
        "virgo" to 5, "处女" to 5, "处女座" to 5, "處女" to 5, "處女座" to 5,
        "libra" to 6, "天秤" to 6, "天秤座" to 6, "天平" to 6, "天平座" to 6,
        "scorpio" to 7, "scorpius" to 7, "天蝎" to 7, "天蝎座" to 7, "天蠍" to 7, "天蠍座" to 7,
        "sagittarius" to 8, "射手" to 8, "射手座" to 8, "人马" to 8, "人马座" to 8,
        "capricorn" to 9, "capricornus" to 9, "摩羯" to 9, "摩羯座" to 9, "魔羯" to 9,
        "aquarius" to 10, "水瓶" to 10, "水瓶座" to 10, "宝瓶" to 10,
        "pisces" to 11, "双鱼" to 11, "双鱼座" to 11, "雙魚" to 11, "雙魚座" to 11,
    )

    fun zodiacByKeyOrName(query: String): ZodiacProfile? {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return null
        clean.toIntOrNull()?.let { idx ->
            if (idx in 0..11) return zodiacs[idx]
        }
        aliasMap[clean]?.let { return zodiacs[it] }
        return aliasMap.entries.firstOrNull { (k, _) -> clean.contains(k) }?.let { zodiacs[it.value] }
    }

    fun zodiacForDate(month: Int, day: Int): ZodiacProfile {
        val md = month * 100 + day
        val index = when {
            md in 321..419 -> 0
            md in 420..520 -> 1
            md in 521..621 -> 2
            md in 622..722 -> 3
            md in 723..822 -> 4
            md in 823..922 -> 5
            md in 923..1023 -> 6
            md in 1024..1122 -> 7
            md in 1123..1221 -> 8
            md >= 1222 || md <= 119 -> 9
            md in 120..218 -> 10
            else -> 11
        }
        return zodiacs[index]
    }

    /**
     * 基于经典相位几何（合相 0° / 六合 60° / 刑相 90° / 三合 120° / 对冲 180° / 半六合 30° / 梅花相 150°）
     * 与四象元素互动计算双人合盘共振分。
     */
    fun computeSynastry(primaryIndex: Int, partnerIndex: Int): SynastryReport {
        val a = ((primaryIndex % 12) + 12) % 12
        val b = ((partnerIndex % 12) + 12) % 12
        val diff = abs(a - b)
        val steps = min(diff, 12 - diff)
        val aspectDeg = steps * 30

        val (overall, chem, comm, emo, type) = when (steps) {
            0 -> listOf(86, 84, 88, 86, "conjunction")   // 同宫合相
            4 -> listOf(95, 96, 92, 95, "trine")         // 同元素三分相（最高谐振）
            2 -> listOf(89, 86, 93, 88, "sextile")       // 互补六分相
            6 -> listOf(83, 94, 78, 82, "opposition")    // 宿命对宫（强张力吸引）
            3 -> listOf(72, 82, 68, 70, "square")        // 四分张力相（碰撞成长）
            1 -> listOf(75, 72, 77, 76, "semisextile")   // 邻宫微调
            else -> listOf(74, 78, 71, 75, "quincunx")   // 梅花相（神秘磨合）
        }

        // 加入基于索引组合的微幅区分度，让不同星座对更真实自然
        val nudge = ((a * 7 + b * 11) % 5) - 2
        val clampedOverall = ((overall as Int) + nudge).coerceIn(64, 98)
        val clampedChem = ((chem as Int) + nudge).coerceIn(62, 99)
        val clampedComm = ((comm as Int) - nudge / 2).coerceIn(60, 98)
        val clampedEmo = ((emo as Int) + nudge / 2).coerceIn(62, 98)

        return SynastryReport(
            primaryIndex = a,
            partnerIndex = b,
            overallScore = clampedOverall,
            chemistryScore = clampedChem,
            communicationScore = clampedComm,
            emotionalScore = clampedEmo,
            aspectDegrees = aspectDeg,
            harmonicType = type as String,
        )
    }
}
