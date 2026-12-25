/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.poem.model

import androidx.annotation.StringRes
import com.wanbaohe.poem.R

/** 诗词阅读排版模式 */
enum class PoemDisplayMode(
    val storageKey: String,
    @param:StringRes val labelRes: Int,
    @param:StringRes val shortLabelRes: Int,
) {
    /** 清赏模式（默认）：无框居中、悬挂标点、精致留白 */
    EDITORIAL("editorial", R.string.poem_mode_editorial, R.string.poem_mode_short_editorial),
    /** 长卷竖排模式：右起宣纸竖排、可横向拖曳浏览 */
    VERTICAL_SCROLL("vertical_scroll", R.string.poem_mode_vertical, R.string.poem_mode_short_vertical),
    /** 习字临摹模式：淡墨/朱砂虚线米字格，点字聚焦 */
    CALLIGRAPHY_GRID("calligraphy_grid", R.string.poem_mode_grid, R.string.poem_mode_short_grid);

    fun next(): PoemDisplayMode = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromKey(key: String?): PoemDisplayMode =
            entries.firstOrNull { it.storageKey == key } ?: EDITORIAL
    }
}

/** 品鉴面板 / Pad 右侧青玉书案页签 */
enum class PoemStudyTab(@param:StringRes val labelRes: Int) {
    INSIGHT(R.string.poem_tab_insight),
    TRANSLATION(R.string.poem_tab_translation),
    HISTORY(R.string.poem_tab_history),
    SEARCH(R.string.poem_tab_search),
}

/**
 * 智能标题拆解：自动识别词牌/曲牌与长副题（如《圣药王·脚又滑…》或《水调歌头·明月几时有》），
 * 防止超长词曲标题撑爆首屏、喧宾夺主。
 */
data class PoemTitleParts(
    /** 词牌 / 曲牌微徽章（可空） */
    val cipai: String?,
    /** 主标题或副题正文 */
    val mainTitle: String,
    /** 是否长标题（用于自动收缩字号与字距） */
    val isLongTitle: Boolean,
)

fun Poem.parseTitleParts(): PoemTitleParts {
    val raw = title.trim()
    val separators = charArrayOf('·', '・', '•', '—')
    val sepIndex = raw.indexOfFirst { it in separators }
    if (sepIndex in 1..6 && sepIndex < raw.lastIndex) {
        val prefix = raw.substring(0, sepIndex).trim()
        val rest = raw.substring(sepIndex + 1).trim()
        if (prefix.isNotEmpty() && rest.isNotEmpty()) {
            return PoemTitleParts(
                cipai = prefix,
                mainTitle = rest,
                isLongTitle = rest.length > 8,
            )
        }
    }
    return PoemTitleParts(
        cipai = null,
        mainTitle = raw,
        isLongTitle = raw.length > 8,
    )
}

/** 提炼朝代印章短字（如 "唐"、"宋"、"元"、"先秦"） */
fun Poem.dynastySealText(): String {
    val clean = dynasty.trim()
        .removeSuffix("代")
        .removeSuffix("朝")
    return when {
        clean.isBlank() -> "诗"
        clean.length <= 2 -> clean
        else -> clean.take(2)
    }
}
