package com.wanbaohe.chinesezodiac.ui

import androidx.annotation.StringRes
import com.wanbaohe.chinesezodiac.R
import com.wanbaohe.core.interfaces.chinesezodiac.WuXingElement
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacRelationType
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode

@StringRes
internal fun zodiacNameRes(index: Int): Int = when (((index % 12) + 12) % 12) {
    0 -> R.string.cz_zodiac_rat
    1 -> R.string.cz_zodiac_ox
    2 -> R.string.cz_zodiac_tiger
    3 -> R.string.cz_zodiac_rabbit
    4 -> R.string.cz_zodiac_dragon
    5 -> R.string.cz_zodiac_snake
    6 -> R.string.cz_zodiac_horse
    7 -> R.string.cz_zodiac_goat
    8 -> R.string.cz_zodiac_monkey
    9 -> R.string.cz_zodiac_rooster
    10 -> R.string.cz_zodiac_dog
    else -> R.string.cz_zodiac_pig
}

@StringRes
internal fun zodiacTitleRes(index: Int): Int = when (((index % 12) + 12) % 12) {
    0 -> R.string.cz_title_rat
    1 -> R.string.cz_title_ox
    2 -> R.string.cz_title_tiger
    3 -> R.string.cz_title_rabbit
    4 -> R.string.cz_title_dragon
    5 -> R.string.cz_title_snake
    6 -> R.string.cz_title_horse
    7 -> R.string.cz_title_goat
    8 -> R.string.cz_title_monkey
    9 -> R.string.cz_title_rooster
    10 -> R.string.cz_title_dog
    else -> R.string.cz_title_pig
}

@StringRes
internal fun zodiacTraitsRes(index: Int): Int = when (((index % 12) + 12) % 12) {
    0 -> R.string.cz_traits_rat
    1 -> R.string.cz_traits_ox
    2 -> R.string.cz_traits_tiger
    3 -> R.string.cz_traits_rabbit
    4 -> R.string.cz_traits_dragon
    5 -> R.string.cz_traits_snake
    6 -> R.string.cz_traits_horse
    7 -> R.string.cz_traits_goat
    8 -> R.string.cz_traits_monkey
    9 -> R.string.cz_traits_rooster
    10 -> R.string.cz_traits_dog
    else -> R.string.cz_traits_pig
}

@StringRes
internal fun zodiacLoreRes(index: Int): Int = when (((index % 12) + 12) % 12) {
    0 -> R.string.cz_lore_rat
    1 -> R.string.cz_lore_ox
    2 -> R.string.cz_lore_tiger
    3 -> R.string.cz_lore_rabbit
    4 -> R.string.cz_lore_dragon
    5 -> R.string.cz_lore_snake
    6 -> R.string.cz_lore_horse
    7 -> R.string.cz_lore_goat
    8 -> R.string.cz_lore_monkey
    9 -> R.string.cz_lore_rooster
    10 -> R.string.cz_lore_dog
    else -> R.string.cz_lore_pig
}

@StringRes
internal fun wuXingNameRes(element: WuXingElement): Int = when (element) {
    WuXingElement.WOOD -> R.string.cz_element_wood
    WuXingElement.FIRE -> R.string.cz_element_fire
    WuXingElement.EARTH -> R.string.cz_element_earth
    WuXingElement.METAL -> R.string.cz_element_metal
    WuXingElement.WATER -> R.string.cz_element_water
}

@StringRes
internal fun relationTypeLabelRes(type: ZodiacRelationType): Int = when (type) {
    ZodiacRelationType.LIU_HE -> R.string.cz_relation_liuhe
    ZodiacRelationType.SAN_HE -> R.string.cz_relation_sanhe
    ZodiacRelationType.LIU_CHONG -> R.string.cz_relation_liuchong
    ZodiacRelationType.XIANG_XING -> R.string.cz_relation_xiangxing
    ZodiacRelationType.XIANG_HAI -> R.string.cz_relation_xianghai
    ZodiacRelationType.SAME -> R.string.cz_relation_same
    ZodiacRelationType.NEUTRAL -> R.string.cz_relation_neutral
}

@StringRes
internal fun stageModeLabelRes(mode: ZodiacStageMode): Int = when (mode) {
    ZodiacStageMode.STAGE -> R.string.cz_mode_stage
    ZodiacStageMode.RELATIONS -> R.string.cz_mode_relations
    ZodiacStageMode.SYNASTRY -> R.string.cz_mode_synastry
    ZodiacStageMode.TIMELINE -> R.string.cz_mode_timeline
}

@StringRes
internal fun naYinNameRes(key: String): Int = when (key) {
    "haizhongjin" -> R.string.cz_nayin_haizhongjin
    "luzhonghuo" -> R.string.cz_nayin_luzhonghuo
    "dalinmu" -> R.string.cz_nayin_dalinmu
    "lupangtu" -> R.string.cz_nayin_lupangtu
    "jianfengjin" -> R.string.cz_nayin_jianfengjin
    "shantouhuo" -> R.string.cz_nayin_shantouhuo
    "jianxiashui" -> R.string.cz_nayin_jianxiashui
    "chengtoutu" -> R.string.cz_nayin_chengtoutu
    "bailajin" -> R.string.cz_nayin_bailajin
    "yangliumu" -> R.string.cz_nayin_yangliumu
    "quanzhongshui" -> R.string.cz_nayin_quanzhongshui
    "wushangtu" -> R.string.cz_nayin_wushangtu
    "pilihuohuo" -> R.string.cz_nayin_pilihuohuo
    "songbaimu" -> R.string.cz_nayin_songbaimu
    "changliushui" -> R.string.cz_nayin_changliushui
    "shazhongjin" -> R.string.cz_nayin_shazhongjin
    "shanxiahuo" -> R.string.cz_nayin_shanxiahuo
    "pingdimu" -> R.string.cz_nayin_pingdimu
    "bishangtu" -> R.string.cz_nayin_bishangtu
    "jinbojin" -> R.string.cz_nayin_jinbojin
    "fudenghuo" -> R.string.cz_nayin_fudenghuo
    "tianheshui" -> R.string.cz_nayin_tianheshui
    "dayitu" -> R.string.cz_nayin_dayitu
    "chaichuanjin" -> R.string.cz_nayin_chaichuanjin
    "sangzhemu" -> R.string.cz_nayin_sangzhemu
    "daxishui" -> R.string.cz_nayin_daxishui
    "shazhongtu" -> R.string.cz_nayin_shazhongtu
    "tianshanghuo" -> R.string.cz_nayin_tianshanghuo
    "shiliumu" -> R.string.cz_nayin_shiliumu
    else -> R.string.cz_nayin_dahaishui
}
