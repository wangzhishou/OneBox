package com.wanbaohe.constellation.data

import com.wanbaohe.core.interfaces.constellation.BirthSkyProfile
import com.wanbaohe.core.interfaces.constellation.PlanetaryPositions
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/**
 * 纯本地离线轻量天文历算引擎：
 * 根据公历年月日时推算儒略日（J2000）、七大天体黄经（用于 3D 黄道星环落位）、
 * 太阳星座、近似月亮星座、近似上升星座、月相与对应中国二十八星宿。
 */
object BirthSkyCalculator {

    private fun normalizeDeg(deg: Double): Double {
        var r = deg % 360.0
        if (r < 0.0) r += 360.0
        return r
    }

    /** 格里高利历转相对于 J2000.0 (2000-01-01 12:00 UTC) 的天数。 */
    private fun daysSinceJ2000(year: Int, month: Int, day: Int, hour: Int): Double {
        val y = if (month <= 2) year - 1 else year
        val m = if (month <= 2) month + 12 else month
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        val jd = floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + (hour / 24.0) + b - 1524.5
        return jd - 2451545.0
    }

    fun compute(year: Int, month: Int, day: Int, hour: Int = 12): BirthSkyProfile {
        val safeYear = year.coerceIn(1900, 2100)
        val safeMonth = month.coerceIn(1, 12)
        val safeDay = day.coerceIn(1, 31)
        val safeHour = hour.coerceIn(0, 23)
        val d = daysSinceJ2000(safeYear, safeMonth, safeDay, safeHour)

        // 太阳黄经（含一阶中心差，精度 ~0.01°）
        val sunMeanLon = normalizeDeg(280.460 + 0.9856474 * d)
        val sunMeanAnom = normalizeDeg(357.528 + 0.9856003 * d) * PI / 180.0
        val sunLon = normalizeDeg(sunMeanLon + 1.915 * sin(sunMeanAnom) + 0.020 * sin(2.0 * sunMeanAnom))

        // 月亮黄经（简明黄道模型，精度 ~1.5°）
        val moonMeanLon = normalizeDeg(218.316 + 13.176396 * d)
        val moonMeanAnom = normalizeDeg(134.963 + 13.064993 * d) * PI / 180.0
        val moonLon = normalizeDeg(moonMeanLon + 6.289 * sin(moonMeanAnom))

        // 五大行星近似平黄经（用于 3D 黄道星环可视化）
        val mercuryLon = normalizeDeg(252.251 + 4.09233445 * d)
        val venusLon = normalizeDeg(181.979 + 1.60213034 * d)
        val marsLon = normalizeDeg(355.433 + 0.52403295 * d)
        val jupiterLon = normalizeDeg(34.351 + 0.08309121 * d)
        val saturnLon = normalizeDeg(50.077 + 0.03345965 * d)

        val sunSignIndex = ConstellationCatalog.zodiacForDate(safeMonth, safeDay).index
        val moonSignIndex = (floor(moonLon / 30.0).toInt() % 12 + 12) % 12
        // 近似上升星座：日出时刻 (~6:00) 上升约合太阳，每 2 小时推进 1 宫
        val risingShift = floor(((safeHour - 6 + 24) % 24) / 2.0).toInt()
        val risingSignIndex = (sunSignIndex + risingShift) % 12

        // 月相比例 (0=新月, 0.5=满月)
        val phaseAngle = normalizeDeg(moonLon - sunLon)
        val lunarPhaseFraction = (phaseAngle / 360.0).toFloat()

        // 对应二十八星宿（以角宿起点 RA≈201° 为 0，沿黄道划分 28 宿）
        val mansionAngle = normalizeDeg(moonLon - 201.0)
        val mansionIndex = (floor(mansionAngle / (360.0 / 28.0)).toInt() % 28 + 28) % 28

        return BirthSkyProfile(
            year = safeYear,
            month = safeMonth,
            day = safeDay,
            hour = safeHour,
            sunSignIndex = sunSignIndex,
            moonSignIndex = moonSignIndex,
            risingSignIndex = risingSignIndex,
            mansionIndex = mansionIndex,
            lunarPhaseFraction = lunarPhaseFraction,
            planets = PlanetaryPositions(
                sunLonDeg = sunLon.toFloat(),
                moonLonDeg = moonLon.toFloat(),
                mercuryLonDeg = mercuryLon.toFloat(),
                venusLonDeg = venusLon.toFloat(),
                marsLonDeg = marsLon.toFloat(),
                jupiterLonDeg = jupiterLon.toFloat(),
                saturnLonDeg = saturnLon.toFloat(),
            ),
        )
    }
}
