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

package com.wanbaohe.calendar.ui

import android.content.Context
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.wanbaohe.calendar.R
import com.wanbaohe.calendar.data.CalendarDayInfo
import com.wanbaohe.calendar.data.ChineseHourSlot
import com.wanbaohe.calendar.data.FestivalType
import com.wanbaohe.calendar.data.LunarDate
import com.wanbaohe.calendar.data.TaoData
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/**
 * 万年历全量展示本地化引擎。
 *
 * 底层算法与 `lunar-java` 始终保留简体中文 Canonical Key，供图标映射、择日匹配、AI 工具与缓存复用；
 * 所有面向用户的展示文案（农历月日、五行生肖干支、节气节日与网格短名、每日宜忌、神煞、建除、
 * 二十八宿、纳音、彭祖百忌、冲煞、胎神、九星、佛历、道历、八字）统一经本类从 Android 原生
 * `calendar_l10n.xml` 资源查表，零主线程 IO；当前提供简中、繁中与英文完整词表，日语提供部分词表（首页摘要条与宜忌），其余未覆盖项及非中文语言回退英文。
 */
@Immutable
class CalendarLocalizer(
    private val resources: Resources,
    val locale: Locale,
) {
    val isChinese: Boolean = locale.language.equals("zh", ignoreCase = true)
    val isSimplifiedChinese: Boolean = isChinese &&
        !locale.script.equals("Hant", ignoreCase = true) &&
        locale.country.uppercase(Locale.ROOT) !in TRADITIONAL_REGIONS

    // 懒加载各类词表（从 mmap 的 resources.arsc 读取，无主线程磁盘 IO，按需分配）
    private val zodiacNames by lazy { resources.getStringArray(R.array.calendar_l10n_zodiac_animals) }
    private val constellationNames by lazy { resources.getStringArray(R.array.calendar_constellation_names) }
    private val solarTermNames by lazy { resources.getStringArray(R.array.calendar_l10n_solar_term_names) }
    private val solarTermShortNames by lazy { resources.getStringArray(R.array.calendar_solar_term_short_names) }
    private val elementNames by lazy { resources.getStringArray(R.array.calendar_elements) }
    private val stemLabels by lazy { resources.getStringArray(R.array.calendar_stem_labels) }
    private val lunarMonthNames by lazy { resources.getStringArray(R.array.calendar_lunar_month_names) }
    private val lunarMonthShortNames by lazy { resources.getStringArray(R.array.calendar_lunar_month_short_names) }
    private val lunarDayNames by lazy { resources.getStringArray(R.array.calendar_lunar_day_names) }
    private val festivalNames by lazy { resources.getStringArray(R.array.calendar_all_festival_names) }
    private val festivalShortNames by lazy { resources.getStringArray(R.array.calendar_all_festival_short_names) }
    private val directionNames by lazy { resources.getStringArray(R.array.calendar_directions) }
    private val jianChuNames by lazy { resources.getStringArray(R.array.calendar_jianchu_names) }
    private val star28Names by lazy { resources.getStringArray(R.array.calendar_star28_names) }
    private val naYinNames by lazy { resources.getStringArray(R.array.calendar_nayin_names) }
    private val pengZuGanNames by lazy { resources.getStringArray(R.array.calendar_pengzu_gan) }
    private val pengZuZhiNames by lazy { resources.getStringArray(R.array.calendar_pengzu_zhi) }
    private val tianShenNames by lazy { resources.getStringArray(R.array.calendar_tianshen_names) }
    private val nineStarNames by lazy { resources.getStringArray(R.array.calendar_ninestar_names) }
    private val taiShenPlaces by lazy { resources.getStringArray(R.array.calendar_taishen_places) }
    private val taiShenLocs by lazy { resources.getStringArray(R.array.calendar_taishen_locs) }
    private val shiShenNames by lazy { resources.getStringArray(R.array.calendar_shishen_names) }
    private val yiJiNames by lazy { resources.getStringArray(R.array.calendar_yiji_names) }
    private val shenShaNames by lazy { resources.getStringArray(R.array.calendar_shensha_names) }
    private val xiuSongs by lazy { resources.getStringArray(R.array.calendar_xiu_songs) }
    private val fotoNames by lazy { resources.getStringArray(R.array.calendar_foto_names) }
    private val fotoResults by lazy { resources.getStringArray(R.array.calendar_foto_results) }
    private val fotoRemarks by lazy { resources.getStringArray(R.array.calendar_foto_remarks) }
    private val fotoMemorials by lazy { resources.getStringArray(R.array.calendar_foto_memorials) }
    private val taoNames by lazy { resources.getStringArray(R.array.calendar_tao_names) }
    private val taoRemarks by lazy { resources.getStringArray(R.array.calendar_tao_remarks) }
    private val baziDaYunDescs by lazy { resources.getStringArray(R.array.calendar_bazi_dayun_descs) }
    private val baziFortuneTitles by lazy { resources.getStringArray(R.array.calendar_bazi_fortune_titles) }
    private val baziFortuneDescs by lazy { resources.getStringArray(R.array.calendar_bazi_fortune_descs) }
    private val baziMonthKeywords by lazy { resources.getStringArray(R.array.calendar_bazi_month_keywords) }
    private val baziMonthTags by lazy { resources.getStringArray(R.array.calendar_bazi_month_tags) }

    // ─── 农历月 / 日 / 网格 / 首页摘要 ──────────────────────────

    fun lunarMonthName(month: Int, isLeapMonth: Boolean = false): String {
        val base = lunarMonthNames.getOrElse((month - 1).coerceIn(0, 11)) { "" }
        return if (isLeapMonth) resources.getString(R.string.calendar_leap_month_fmt, base) else base
    }

    fun lunarMonthShortName(month: Int, isLeapMonth: Boolean = false): String {
        val base = lunarMonthShortNames.getOrElse((month - 1).coerceIn(0, 11)) { "" }
        return if (isLeapMonth) resources.getString(R.string.calendar_leap_month_fmt, base) else base
    }

    fun lunarDayName(day: Int): String =
        lunarDayNames.getOrElse((day - 1).coerceIn(0, 29)) { "" }

    fun lunarMonthDay(month: Int, day: Int, isLeapMonth: Boolean = false): String =
        resources.getString(
            R.string.calendar_lunar_month_day_inline,
            lunarMonthShortName(month, isLeapMonth),
            lunarDayName(day),
        )

    /** 首页日常页单行万年历摘要的紧凑农历日期。 */
    fun dailyStripLunarDate(month: Int, day: Int, isLeapMonth: Boolean = false): String {
        if (isChinese) {
            val prefix = resources.getString(R.string.lunar_label)
            return "$prefix${lunarMonthDay(month, day, isLeapMonth)}"
        }
        val resId = if (isLeapMonth) {
            R.string.calendar_lunar_daily_strip_leap_fmt
        } else {
            R.string.calendar_lunar_daily_strip_fmt
        }
        return resources.getString(resId, month, day)
    }

    /** 月历网格单元格副文本（优先节气/节日短名，普通日非中文用 M11 / 5，彻底避免省略号截断）。 */
    fun gridLunarLabel(dayInfo: CalendarDayInfo): String {
        dayInfo.events.firstOrNull()?.let {
            return if (it.type == FestivalType.SolarTerm) solarTermShort(it.name) else festivalShort(it.name)
        }
        val lunarDay = dayInfo.lunarDay ?: return ""
        val lunarMonth = dayInfo.lunarMonth ?: return ""
        if (isChinese) {
            return if (lunarDay == 1) {
                lunarMonthShortName(lunarMonth, dayInfo.isLeapMonth)
            } else {
                lunarDayName(lunarDay)
            }
        }
        return if (lunarDay == 1) {
            val resId = if (dayInfo.isLeapMonth) {
                R.string.calendar_lunar_compact_leap_month
            } else {
                R.string.calendar_lunar_compact_month
            }
            resources.getString(resId, lunarMonth)
        } else {
            resources.getString(R.string.calendar_lunar_compact_day, lunarDay)
        }
    }

    fun holidayBadge(): String = resources.getString(R.string.calendar_holiday_badge_rest)

    fun listSeparator(): String = resources.getString(R.string.calendar_list_separator)

    // ─── 干支（非中文统一使用「五行 + 生肖」，如 Metal Rat）─────────

    fun element(raw: String): String = lookup(raw.trim(), CalendarL10nKeys.ELEMENT, elementNames)

    fun zodiac(raw: String): String = lookup(raw.trim(), CalendarL10nKeys.ZODIAC, zodiacNames)

    fun constellation(raw: String): String =
        lookup(raw.trim().removeSuffix("座"), CalendarL10nKeys.CONSTELLATION, constellationNames)

    /** 天干展示名：中文返回原字（甲..癸），非中文返回阴阳五行（如 Yang Wood / Yin Metal）。 */
    fun stemLabel(gan: String): String {
        val clean = gan.trim()
        if (isChinese) return clean
        return lookup(clean, CalendarL10nKeys.STEM, stemLabels)
    }

    /** 地支展示名：中文返回原字（子..亥），非中文返回对应生肖（如 Rat / Horse）。 */
    fun branchLabel(zhi: String): String {
        val clean = zhi.trim()
        if (isChinese) return clean
        val idx = CalendarL10nKeys.BRANCH[clean] ?: return clean
        return zodiacNames.getOrElse(idx) { clean }
    }

    /** 60 甲子干支对：中文返回「庚子」，非中文返回「Metal Rat」。 */
    fun ganZhiPair(ganZhi: String): String {
        val clean = ganZhi.trim()
        if (clean.length < 2 || clean == "--") return clean
        if (isChinese) return clean
        val gan = clean.substring(0, 1)
        val zhi = clean.substring(1, 2)
        val elementIdx = GAN_ELEMENT_INDEX[gan] ?: return clean
        val zhiIdx = CalendarL10nKeys.BRANCH[zhi] ?: return clean
        val elementName = elementNames.getOrElse(elementIdx) { return clean }
        val animalName = zodiacNames.getOrElse(zhiIdx) { return clean }
        return resources.getString(R.string.calendar_ganzhi_pair_fmt, elementName, animalName)
    }

    fun ganZhiYear(ganZhi: String): String {
        val pair = ganZhiPair(ganZhi)
        if (pair.isBlank() || pair == "--") return pair
        return resources.getString(R.string.calendar_ganzhi_year_fmt, pair)
    }

    fun ganZhiMonth(ganZhi: String): String {
        val pair = ganZhiPair(ganZhi)
        if (pair.isBlank() || pair == "--") return pair
        return resources.getString(R.string.calendar_ganzhi_month_fmt, pair)
    }

    fun ganZhiDay(ganZhi: String): String {
        val pair = ganZhiPair(ganZhi)
        if (pair.isBlank() || pair == "--") return pair
        return resources.getString(R.string.calendar_ganzhi_day_fmt, pair)
    }

    fun ganZhiHour(ganZhi: String): String {
        val clean = ganZhi.trim()
        if (clean.isBlank() || clean == "--") return ""
        val pair = if (clean.length >= 2) ganZhiPair(clean) else branchLabel(clean)
        return resources.getString(R.string.calendar_ganzhi_hour_fmt, pair)
    }

    fun ganZhiSummary(monthGz: String, dayGz: String, hourGz: String): String {
        val m = ganZhiMonth(monthGz)
        val d = ganZhiDay(dayGz)
        val h = ganZhiHour(hourGz)
        return if (h.isNotBlank()) {
            resources.getString(R.string.calendar_ganzhi_summary_fmt, m, d, h)
        } else {
            listOf(m, d).filter { it.isNotBlank() }.joinToString(" · ")
        }
    }

    /** 十二时辰名（如「子」→「子时」/「Rat Hour」）。 */
    fun chineseHourName(slot: ChineseHourSlot): String =
        resources.getString(R.string.calendar_chinese_hour_fmt, branchLabel(slot.displayName))

    /** 十二时辰选择器标签（紧凑，不夹杂多余汉字）。 */
    fun chineseHourChipLabel(slot: ChineseHourSlot): String =
        if (isChinese) resources.getString(R.string.calendar_chinese_hour_fmt, slot.displayName)
        else branchLabel(slot.displayName)

    /** 由 24 小时制起时转本地化吉时名（供分享卡使用）。 */
    fun chineseHourNameForHour(hour: Int): String =
        chineseHourName(com.wanbaohe.calendar.data.getChineseHourSlot(hour))

    // ─── 节气 & 节日 ─────────────────────────────────────────────

    fun solarTerm(raw: String): String =
        lookup(raw.trim(), CalendarL10nKeys.SOLAR_TERM, solarTermNames)

    fun solarTermShort(raw: String): String {
        val clean = raw.trim()
        if (isSimplifiedChinese) return clean
        return lookup(clean, CalendarL10nKeys.SOLAR_TERM, solarTermShortNames)
    }

    fun festival(raw: String): String {
        val clean = normalizeFestivalKey(raw)
        if (isSimplifiedChinese) return raw.trim()
        CalendarL10nKeys.FESTIVAL[clean]?.let { idx ->
            return festivalNames.getOrElse(idx) { raw.trim() }
        }
        CalendarL10nKeys.SOLAR_TERM[clean]?.let { idx ->
            return solarTermNames.getOrElse(idx) { raw.trim() }
        }
        return raw.trim()
    }

    fun festivalShort(raw: String): String {
        val clean = normalizeFestivalKey(raw)
        if (isSimplifiedChinese) return compactChineseFestival(raw)
        CalendarL10nKeys.FESTIVAL[clean]?.let { idx ->
            return festivalShortNames.getOrElse(idx) { raw.trim() }
        }
        CalendarL10nKeys.SOLAR_TERM[clean]?.let { idx ->
            return solarTermShortNames.getOrElse(idx) { raw.trim() }
        }
        return if (isChinese) compactChineseFestival(raw) else raw.trim()
    }

    private fun compactChineseFestival(raw: String): String {
        val primary = raw.trim()
            .substringBefore(';')
            .substringBefore(" · ")
            .replace(Regex("（(补假|補假|补休|補休)）$"), "")
            .trim()
        return when (primary) {
            "农历除夕" -> "除夕"
            "農曆除夕" -> "除夕"
            "春节延长假期" -> "春节"
            "春節延長假期" -> "春節"
            else -> primary
        }
    }

    fun festivalName(name: String, type: FestivalType): String = when (type) {
        FestivalType.SolarTerm -> solarTerm(name)
        FestivalType.SolarFestival,
        FestivalType.LunarFestival,
        FestivalType.LegalHoliday -> festival(name)
    }

    private fun normalizeFestivalKey(raw: String): String {
        val trimmed = raw.trim()
        return FESTIVAL_ALIASES[trimmed] ?: trimmed
    }

    // ─── 黄历宜忌 & 择日 & 详情卡 ────────────────────────────────

    fun yiJi(raw: String): String {
        val clean = raw.trim()
        if (isSimplifiedChinese) return clean
        return lookup(clean, CalendarL10nKeys.YIJI, yiJiNames)
    }

    fun direction(raw: String): String {
        val clean = DIRECTION_ALIASES[raw.trim()] ?: raw.trim()
        if (isSimplifiedChinese) return raw.trim()
        return lookup(clean, CalendarL10nKeys.DIRECTION, directionNames)
    }

    fun jianChu(raw: String): String {
        val clean = raw.trim().removeSuffix("日")
        if (isSimplifiedChinese) return clean
        return lookup(clean, CalendarL10nKeys.JIANCHU, jianChuNames)
    }

    fun jianChuDay(raw: String): String {
        val name = jianChu(raw)
        if (name.isBlank()) return ""
        return resources.getString(R.string.calendar_jianchu_day_fmt, name)
    }

    fun star28(raw: String): String {
        val clean = raw.trim().removeSuffix("宿")
        if (isSimplifiedChinese) return clean
        return lookup(clean, CalendarL10nKeys.STAR28, star28Names)
    }

    fun star28Mansion(raw: String): String {
        val name = star28(raw)
        if (name.isBlank()) return ""
        return resources.getString(R.string.calendar_star28_fmt, name)
    }

    fun naYin(raw: String): String {
        val clean = NAYIN_ALIASES[raw.trim()] ?: raw.trim()
        if (isSimplifiedChinese) return raw.trim()
        return lookup(clean, CalendarL10nKeys.NAYIN, naYinNames)
    }

    fun pengZuGan(raw: String): String {
        val clean = PENGZU_ALIASES[raw.trim()] ?: raw.trim()
        if (isSimplifiedChinese) return raw.trim()
        return lookup(clean, CalendarL10nKeys.PENGZU_GAN, pengZuGanNames)
    }

    fun pengZuZhi(raw: String): String {
        val clean = PENGZU_ALIASES[raw.trim()] ?: raw.trim()
        if (isSimplifiedChinese) return raw.trim()
        return lookup(clean, CalendarL10nKeys.PENGZU_ZHI, pengZuZhiNames)
    }

    /** 解析冲煞描述（如「(壬申)猴」→ 非中文「Monkey (Water Monkey)」）。 */
    fun chongValue(raw: String): String {
        val clean = raw.trim().removePrefix("冲")
        if (clean.isBlank()) return ""
        if (isSimplifiedChinese) return clean
        CHONG_PAREN_FIRST.matchEntire(clean)?.let { m ->
            val gz = ganZhiPair(m.groupValues[1])
            val animal = zodiac(m.groupValues[2])
            return if (isChinese) "($gz)$animal"
            else resources.getString(R.string.calendar_chong_animal_ganzhi_fmt, animal, gz)
        }
        CHONG_ANIMAL_FIRST.matchEntire(clean)?.let { m ->
            val animal = zodiac(m.groupValues[1])
            val gz = ganZhiPair(m.groupValues[2])
            return if (isChinese) "$animal($gz)"
            else resources.getString(R.string.calendar_chong_animal_ganzhi_fmt, animal, gz)
        }
        if (clean in CalendarL10nKeys.ZODIAC) return zodiac(clean)
        if (clean.length == 2) return ganZhiPair(clean)
        return clean
    }

    fun chongFull(raw: String): String {
        val v = chongValue(raw)
        return if (v.isBlank()) "" else resources.getString(R.string.calendar_chong_fmt, v)
    }

    fun shaValue(raw: String): String {
        val clean = raw.trim().removePrefix("煞")
        if (clean.isBlank()) return ""
        return direction(clean)
    }

    fun shaFull(raw: String): String {
        val v = shaValue(raw)
        return if (v.isBlank()) "" else resources.getString(R.string.calendar_sha_fmt, v)
    }

    fun tianShen(raw: String): String {
        val clean = raw.trim()
        if (isSimplifiedChinese) return clean
        return lookup(clean, CalendarL10nKeys.TIANSHEN, tianShenNames)
    }

    fun tianShenType(raw: String): String = when (raw.trim()) {
        "黄道" -> resources.getString(R.string.calendar_tianshen_yellow_path)
        "黑道" -> resources.getString(R.string.calendar_tianshen_black_path)
        else -> raw.trim()
    }

    fun luck(raw: String): String = when (raw.trim()) {
        "吉" -> resources.getString(R.string.calendar_luck_auspicious)
        "凶" -> resources.getString(R.string.calendar_luck_inauspicious)
        else -> raw.trim()
    }

    fun shenSha(raw: String): String {
        val clean = raw.trim()
        if (isSimplifiedChinese) return clean
        return lookup(clean, CalendarL10nKeys.SHENSHA, shenShaNames)
    }

    fun nineStar(raw: String): String {
        val clean = raw.trim()
        if (isSimplifiedChinese) return clean
        return lookup(clean, CalendarL10nKeys.NINESTAR, nineStarNames)
    }

    fun taiShen(raw: String): String {
        val clean = raw.trim()
        if (clean.isBlank() || isSimplifiedChinese) return clean
        val parts = clean.split(WHITESPACE_REGEX).filter { it.isNotBlank() }
        if (parts.size == 2) {
            val place = lookup(parts[0], CalendarL10nKeys.TAISHEN_PLACE, taiShenPlaces)
            val loc = lookup(parts[1], CalendarL10nKeys.TAISHEN_LOC, taiShenLocs)
            return resources.getString(R.string.calendar_taishen_fmt, place, loc)
        }
        return lookup(clean, CalendarL10nKeys.TAISHEN_PLACE, taiShenPlaces)
    }

    // ─── 佛历 & 道历 ─────────────────────────────────────────────

    fun xiuWithLuck(xiu: String, luck: String): String {
        val s = star28(xiu)
        val l = luck(luck)
        return if (l.isNotBlank()) resources.getString(R.string.calendar_xiu_with_luck_fmt, s, l) else s
    }

    fun xiuSong(xiu: String, rawSong: String): String {
        if (isSimplifiedChinese) return rawSong
        val cleanXiu = xiu.trim().removeSuffix("宿")
        val idx = CalendarL10nKeys.STAR28[cleanXiu] ?: return rawSong
        return xiuSongs.getOrElse(idx) { rawSong }
    }

    fun fotoName(raw: String): String =
        if (isSimplifiedChinese) raw else lookup(raw.trim(), CalendarL10nKeys.FOTO_NAME, fotoNames)

    fun fotoResult(raw: String): String =
        if (isSimplifiedChinese) raw else lookup(raw.trim(), CalendarL10nKeys.FOTO_RESULT, fotoResults)

    fun fotoRemark(raw: String): String =
        if (isSimplifiedChinese) raw else lookup(raw.trim(), CalendarL10nKeys.FOTO_REMARK, fotoRemarks)

    fun fotoMemorial(raw: String): String =
        if (isSimplifiedChinese) raw else lookup(raw.trim(), CalendarL10nKeys.FOTO_MEMORIAL, fotoMemorials)

    fun taoName(raw: String): String =
        if (isSimplifiedChinese) raw else lookup(raw.trim(), CalendarL10nKeys.TAO_NAME, taoNames)

    fun taoRemark(raw: String): String =
        if (isSimplifiedChinese) raw else lookup(raw.trim(), CalendarL10nKeys.TAO_REMARK, taoRemarks)

    fun taoFullChronicle(tao: TaoData, lunar: LunarDate?, currentTimeSlotGz: String): String {
        if (isSimplifiedChinese && tao.fullString.isNotBlank()) return tao.fullString
        val yGz = lunar?.ganZhiYear?.takeIf { it.isNotBlank() }?.let { ganZhiYear(it) } ?: ""
        val mGz = lunar?.ganZhiMonth?.takeIf { it.isNotBlank() }?.let { ganZhiMonth(it) } ?: ""
        val dGz = lunar?.ganZhiDay?.takeIf { it.isNotBlank() }?.let { ganZhiDay(it) } ?: ""
        val md = lunarMonthDay(tao.month, tao.day, tao.isLeapMonth)
        val hGz = ganZhiHour(currentTimeSlotGz).ifBlank {
            chineseHourNameForHour(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
        }
        return resources.getString(R.string.calendar_tao_full_chronicle, tao.year, yGz, mGz, dGz, md, hGz)
    }

    fun eraDateFull(calendarTitle: String, year: Int, month: Int, day: Int, isLeapMonth: Boolean): String =
        resources.getString(
            R.string.calendar_era_date_full,
            calendarTitle,
            year,
            lunarMonthDay(month, day, isLeapMonth),
        )

    // ─── 八字 ────────────────────────────────────────────────────

    fun shiShen(raw: String): String =
        if (isSimplifiedChinese) raw else lookup(raw.trim(), CalendarL10nKeys.SHISHEN, shiShenNames)

    fun baziStrength(raw: String): String = when (raw.trim()) {
        "身强" -> resources.getString(R.string.strength_strong)
        "身弱" -> resources.getString(R.string.strength_weak)
        else -> raw.trim()
    }

    fun baziFavorable(raw: String): String {
        val clean = raw.trim()
        if (isSimplifiedChinese) return clean
        val body = clean.removePrefix("喜")
        if (body.length >= 2) {
            val e1 = element(body.substring(0, 1))
            val e2 = element(body.substring(1, 2))
            return resources.getString(R.string.calendar_bazi_favorable_fmt, e1, e2)
        }
        return clean
    }

    fun baziDayMaster(gan: String): String {
        val display = if (isChinese) {
            val wuxing = GAN_ELEMENT_INDEX[gan.trim()]?.let { elementNames.getOrElse(it) { "" } }.orEmpty()
            "${gan.trim()}$wuxing"
        } else {
            stemLabel(gan)
        }
        return resources.getString(R.string.calendar_day_master_fmt, display)
    }

    fun baziDaYunDesc(ganZhi: String): String {
        val idx = (ganZhi.hashCode() and 0x7fffffff) % baziDaYunDescs.size
        return baziDaYunDescs.getOrElse(idx) { "" }
    }

    fun baziFortuneTitle(templateIndex: Int, fallback: String): String =
        baziFortuneTitles.getOrElse(templateIndex.coerceIn(0, baziFortuneTitles.lastIndex)) { fallback }

    fun baziFortuneDesc(templateIndex: Int, fallback: String): String =
        baziFortuneDescs.getOrElse(templateIndex.coerceIn(0, baziFortuneDescs.lastIndex)) { fallback }

    fun baziMonthKeyword(templateIndex: Int, fallback: String): String =
        baziMonthKeywords.getOrElse(templateIndex.coerceIn(0, baziMonthKeywords.lastIndex)) { fallback }

    fun baziMonthTag(templateIndex: Int, fallback: String): String =
        baziMonthTags.getOrElse(templateIndex.coerceIn(0, baziMonthTags.lastIndex)) { fallback }

    fun baziCareerLevel(raw: String): String = when (raw.trim().uppercase(Locale.ROOT)) {
        "TOP" -> resources.getString(R.string.calendar_career_top)
        "GOOD" -> resources.getString(R.string.calendar_career_good)
        "FAIR" -> resources.getString(R.string.calendar_career_fair)
        else -> raw
    }

    // ─── 日期与星期（完全用 java.time 本地化） ───────────────────

    fun weekday(year: Int, month: Int, day: Int, short: Boolean = false): String {
        val date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return ""
        val style = if (short) TextStyle.SHORT else TextStyle.FULL
        return date.dayOfWeek.getDisplayName(style, locale)
    }

    fun monthName(month: Int): String =
        Month.of(month.coerceIn(1, 12)).getDisplayName(TextStyle.SHORT, locale)

    // ─── 分享卡辅助 ──────────────────────────────────────────────

    fun shareZodiacYear(zodiac: String): String =
        resources.getString(R.string.calendar_share_zodiac_year_fmt, zodiac(zodiac))

    fun shareLunarBanner(lunarPrefix: String, month: Int, day: Int, isLeapMonth: Boolean): String =
        resources.getString(
            R.string.calendar_share_lunar_banner_fmt,
            lunarPrefix,
            lunarMonthDay(month, day, isLeapMonth),
        )

    private fun lookup(key: String, indexMap: Map<String, Int>, labels: Array<String>): String {
        val idx = indexMap[key] ?: return key
        return labels.getOrElse(idx) { key }
    }

    companion object {
        private val TRADITIONAL_REGIONS = setOf("TW", "HK", "MO")
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val CHONG_PAREN_FIRST = Regex("\\((.{2})\\)(.)")
        private val CHONG_ANIMAL_FIRST = Regex("(.)\\((.{2})\\)")

        /** 十天干 → 五行下标（0=木, 1=火, 2=土, 3=金, 4=水） */
        private val GAN_ELEMENT_INDEX = mapOf(
            "甲" to 0, "乙" to 0,
            "丙" to 1, "丁" to 1,
            "戊" to 2, "己" to 2,
            "庚" to 3, "辛" to 3,
            "壬" to 4, "癸" to 4,
        )

        private val FESTIVAL_ALIASES = mapOf(
            "元旦节" to "元旦",
            "龙头节" to "龙抬头",
            "七夕节" to "七夕",
            "抗战胜利日" to "抗战胜利",
            "世界地球日" to "地球日",
            "世界环境日" to "环境日",
        )

        private val DIRECTION_ALIASES = mapOf(
            "北" to "正北",
            "东" to "正东",
            "南" to "正南",
            "西" to "正西",
            "中" to "中宫",
        )

        private val NAYIN_ALIASES = mapOf(
            "砂石金" to "沙中金",
        )

        private val PENGZU_ALIASES = mapOf(
            "壬不汲水更难提防" to "壬不泱水更难提防",
            "酉不宴客醉坐颠狂" to "酉不会客醉坐颠狂",
        )

        fun from(context: Context): CalendarLocalizer {
            val res = context.resources
            val locale = res.configuration.locales[0] ?: Locale.getDefault()
            return CalendarLocalizer(res, locale)
        }
    }
}

@Composable
fun rememberCalendarLocalizer(): CalendarLocalizer {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0] ?: Locale.getDefault()
    return remember(locale.toLanguageTag(), context.resources) {
        CalendarLocalizer(context.resources, locale)
    }
}
