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

/**
 * 诗词水墨意境分档（与原生 C++ `Poem3DScene::mood` 严格对齐 0..5）。
 * 本地纯规则推导（< 0.2ms，零 AI Token / 零网络开销），随诗切换驱动 OpenGL ES 3.0 画幕过渡。
 */
enum class PoemMood(
    val nativeId: Int,
    @param:StringRes val labelRes: Int,
    val sealGlyph: String,
) {
    SNOW(0, R.string.poem_mood_snow, "雪"),
    MOON_NIGHT(1, R.string.poem_mood_moon, "月"),
    SPRING_BLOSSOM(2, R.string.poem_mood_spring, "春"),
    MISTY_RAIN(3, R.string.poem_mood_rain, "雨"),
    FRONTIER_PEAK(4, R.string.poem_mood_frontier, "山"),
    ZEN_INK(5, R.string.poem_mood_zen, "墨"),
}

/** 意象雅集（飞花令快捷发现入口，点击即检索对应关键词并联动水墨氛围） */
data class PoemImageryCollection(
    val query: String,
    val sealGlyph: String,
    val title: String,
    val excerpt: String,
    val mood: PoemMood,
)

object PoemMoodAnalyzer {

    private val snowKeywords = charArrayOf('雪', '梅', '冰', '寒', '冻', '霜', '霰')
    private val moonKeywords = charArrayOf('月', '夜', '星', '眠', '孤', '更', '宵', '灯', '萤', '露')
    private val springKeywords = charArrayOf('春', '花', '桃', '柳', '燕', '杏', '芳', '蝶', '莺', '绿')
    private val rainKeywords = charArrayOf('雨', '江', '舟', '烟', '雾', '桥', '湖', '波', '渔', '溪', '水')
    private val frontierKeywords = charArrayOf('山', '峰', '漠', '云', '关', '塞', '河', '雁', '剑', '马', '铁')

    fun analyze(poem: Poem?): PoemMood {
        if (poem == null) return PoemMood.ZEN_INK
        val title = poem.title
        val body = poem.content.joinToString("")

        fun score(chars: CharArray): Int {
            var s = 0
            for (c in title) if (c in chars) s += 3
            for (c in body) if (c in chars) s += 1
            return s
        }

        val candidates = listOf(
            PoemMood.SNOW to score(snowKeywords) + (if (title.contains("梨花") || body.contains("梨花")) 2 else 0),
            PoemMood.MOON_NIGHT to score(moonKeywords),
            PoemMood.SPRING_BLOSSOM to score(springKeywords),
            PoemMood.MISTY_RAIN to score(rainKeywords),
            PoemMood.FRONTIER_PEAK to score(frontierKeywords),
        )
        val best = candidates.maxByOrNull { it.second }
        return if (best != null && best.second >= 2) best.first else PoemMood.ZEN_INK
    }

    /** 搜索页空闲态「意象雅集 / 飞花令」快捷入口 */
    val imageryCollections: List<PoemImageryCollection> = listOf(
        PoemImageryCollection("明月", "月", "明月", "明月松间照", PoemMood.MOON_NIGHT),
        PoemImageryCollection("飞雪", "雪", "飞雪", "千树万树梨花开", PoemMood.SNOW),
        PoemImageryCollection("春风", "春", "春风", "春风又绿江南岸", PoemMood.SPRING_BLOSSOM),
        PoemImageryCollection("江南", "雨", "江南", "日出江花红胜火", PoemMood.MISTY_RAIN),
        PoemImageryCollection("孤舟", "舟", "孤舟", "独钓寒江雪", PoemMood.MISTY_RAIN),
        PoemImageryCollection("梅花", "梅", "梅花", "暗香浮动月黄昏", PoemMood.SNOW),
        PoemImageryCollection("山川", "山", "山川", "会当凌绝顶", PoemMood.FRONTIER_PEAK),
        PoemImageryCollection("归去", "竹", "归隐", "采菊东篱下", PoemMood.ZEN_INK),
    )
}
