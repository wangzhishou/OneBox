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
import androidx.compose.runtime.Immutable
import com.wanbaohe.poem.R

/** 印章形态：方印 / 椭圆闲章 */
enum class PoemSealShape(
    val storageKey: String,
    @param:StringRes val labelRes: Int,
) {
    SQUARE("square", R.string.poem_seal_shape_square),
    OVAL("oval", R.string.poem_seal_shape_oval);

    companion object {
        fun fromKey(key: String?): PoemSealShape =
            entries.firstOrNull { it.storageKey == key } ?: SQUARE
    }
}

/** 印泥色泽：朱砂 / 石青 / 墨玉 */
enum class PoemSealInk(
    val storageKey: String,
    @param:StringRes val labelRes: Int,
) {
    CINNABAR("cinnabar", R.string.poem_seal_ink_cinnabar),
    MINERAL_BLUE("mineral_blue", R.string.poem_seal_ink_blue),
    INK_JADE("ink_jade", R.string.poem_seal_ink_jade);

    companion object {
        fun fromKey(key: String?): PoemSealInk =
            entries.firstOrNull { it.storageKey == key } ?: CINNABAR
    }
}

/**
 * 私人闲章配置（持久化至 MMKV）：
 * - [customText] 为空时默认自动展示当前诗词朝代印（如「唐」「宋」）；
 * - 填入 1~4 字（如「清欢」「墨韵」「竹窗闲客」）后，主诗卷与导出海报同步加盖私人印章。
 */
@Immutable
data class PoemSealConfig(
    val customText: String = "",
    val shape: PoemSealShape = PoemSealShape.SQUARE,
    val ink: PoemSealInk = PoemSealInk.CINNABAR,
    /** 收藏时是否默认反白实印（白文）；false 则保持朱文空心细框 */
    val preferSolidWhenFavorited: Boolean = true,
) {
    val isCustomized: Boolean
        get() = customText.isNotBlank()

    fun resolveDisplayText(fallbackDynastySeal: String): String {
        val clean = customText.trim().take(4)
        return clean.ifBlank { fallbackDynastySeal }
    }

    companion object {
        /** 精选雅致闲章预设 */
        val presets: List<String> = listOf(
            "清欢",
            "墨韵",
            "静观",
            "听雨",
            "松风",
            "素心",
            "山月",
            "知音",
        )
    }
}
