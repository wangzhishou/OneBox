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

package com.wanbaohe.textcard.domain.model

import androidx.annotation.StringRes
import com.wanbaohe.textcard.R

/**
 * 出版级图文卡片版式骨架（纯几何 + 矢量装饰，0 KB 资源增量，预览与导出双端同构）。
 * 通过复用现有 [TextCardDocument.templateId] 持久化，完全向后兼容历史草稿。
 */
enum class CardArchetype(
    val id: String,
    @param:StringRes val labelRes: Int,
    val defaultInsets: ContentInsets,
    val opticalVerticalCenter: Boolean,
    val bodyLeftExtraInset: Float = 0f,
    val defaultAlignment: CardTextAlignment = CardTextAlignment.Left,
    val defaultLineSpacing: Float = 1.58f,
    val defaultLetterSpacing: Float = 0.025f,
) {
    /** 经典信笺：宽松四周留白 + 顶底发丝饰线 */
    EditorialLetter(
        id = "editorial_letter",
        labelRes = R.string.textcard_archetype_letter,
        defaultInsets = ContentInsets(top = 0.105f, bottom = 0.10f, left = 0.10f, right = 0.10f),
        opticalVerticalCenter = false,
        defaultAlignment = CardTextAlignment.Left,
        defaultLineSpacing = 1.58f,
        defaultLetterSpacing = 0.025f,
    ),

    /** 语录海报：黄金视觉重心居中 + 淡雅超大装饰引号 + 底部短横线 */
    QuotePoster(
        id = "quote_poster",
        labelRes = R.string.textcard_archetype_quote,
        defaultInsets = ContentInsets(top = 0.12f, bottom = 0.11f, left = 0.115f, right = 0.115f),
        opticalVerticalCenter = true,
        defaultAlignment = CardTextAlignment.Left,
        defaultLineSpacing = 1.62f,
        defaultLetterSpacing = 0.03f,
    ),

    /** 书摘专栏：左侧印色细竖线引文栏 + 宽松阅读行距 */
    BookExcerpt(
        id = "book_excerpt",
        labelRes = R.string.textcard_archetype_excerpt,
        defaultInsets = ContentInsets(top = 0.115f, bottom = 0.105f, left = 0.105f, right = 0.105f),
        opticalVerticalCenter = true,
        bodyLeftExtraInset = 0.034f,
        defaultAlignment = CardTextAlignment.Left,
        defaultLineSpacing = 1.66f,
        defaultLetterSpacing = 0.03f,
    ),

    /** 手账横笺：配合纸面横线节奏的装订留白与双线眉标 */
    RuledNotebook(
        id = "ruled_notebook",
        labelRes = R.string.textcard_archetype_notebook,
        defaultInsets = ContentInsets(top = 0.10f, bottom = 0.095f, left = 0.095f, right = 0.095f),
        opticalVerticalCenter = false,
        defaultAlignment = CardTextAlignment.Left,
        defaultLineSpacing = 1.52f,
        defaultLetterSpacing = 0.02f,
    ),

    /** 画廊卡纸：内嵌极细博物馆画框 + 宽阔四周留白 */
    GalleryMat(
        id = "gallery_mat",
        labelRes = R.string.textcard_archetype_gallery,
        defaultInsets = ContentInsets(top = 0.135f, bottom = 0.13f, left = 0.13f, right = 0.13f),
        opticalVerticalCenter = true,
        defaultAlignment = CardTextAlignment.Left,
        defaultLineSpacing = 1.6f,
        defaultLetterSpacing = 0.025f,
    ),

    /** 暗夜诗签：双层细线古典内框 + 居中诗意行距 */
    MidnightPoem(
        id = "midnight_poem",
        labelRes = R.string.textcard_archetype_poem,
        defaultInsets = ContentInsets(top = 0.14f, bottom = 0.135f, left = 0.125f, right = 0.125f),
        opticalVerticalCenter = true,
        defaultAlignment = CardTextAlignment.Center,
        defaultLineSpacing = 1.78f,
        defaultLetterSpacing = 0.045f,
    );

    companion object {
        fun fromId(id: String?): CardArchetype = when (id) {
            EditorialLetter.id, "quote_gradient", null, "" -> EditorialLetter
            QuotePoster.id -> QuotePoster
            BookExcerpt.id -> BookExcerpt
            RuledNotebook.id -> RuledNotebook
            GalleryMat.id -> GalleryMat
            MidnightPoem.id -> MidnightPoem
            else -> EditorialLetter
        }
    }
}

/**
 * 策展「纸 × 版式 × 墨色」一键精选套系，让用户点一下即得出版级第一眼质感。
 */
data class EditorialPreset(
    val id: String,
    @param:StringRes val labelRes: Int,
    val archetype: CardArchetype,
    val background: BackgroundSpec,
    val titleColor: Long,
    val bodyColor: Long,
    val secondaryColor: Long,
    val accentColor: Long,
    val isDark: Boolean,
)

object EditorialPresets {
    val all: List<EditorialPreset> by lazy {
        listOf(
            EditorialPreset(
                id = "xuan_letter",
                labelRes = R.string.textcard_preset_xuan_letter,
                archetype = CardArchetype.EditorialLetter,
                background = BackgroundSpec.Paper(PaperKind.Letter),
                titleColor = 0xFF1A1816,
                bodyColor = 0xFF24211E,
                secondaryColor = 0xFF6E685F,
                accentColor = 0xFFB84A39,
                isDark = false,
            ),
            EditorialPreset(
                id = "warm_film_quote",
                labelRes = R.string.textcard_preset_warm_quote,
                archetype = CardArchetype.QuotePoster,
                background = GradientPresets.all[1],
                titleColor = 0xFF231C18,
                bodyColor = 0xFF2D2520,
                secondaryColor = 0xFF75675F,
                accentColor = 0xFFC46D4E,
                isDark = false,
            ),
            EditorialPreset(
                id = "midnight_vinyl",
                labelRes = R.string.textcard_preset_midnight_poem,
                archetype = CardArchetype.MidnightPoem,
                background = BackgroundSpec.Paper(PaperKind.Colorful),
                titleColor = 0xFFF3EFE6,
                bodyColor = 0xFFE8E4DC,
                secondaryColor = 0xFF9C978E,
                accentColor = 0xFFC9A86A,
                isDark = true,
            ),
            EditorialPreset(
                id = "kraft_excerpt",
                labelRes = R.string.textcard_preset_kraft_excerpt,
                archetype = CardArchetype.BookExcerpt,
                background = BackgroundSpec.Paper(PaperKind.Kraft),
                titleColor = 0xFF261A11,
                bodyColor = 0xFF332419,
                secondaryColor = 0xFF6B533F,
                accentColor = 0xFF9E6B3B,
                isDark = false,
            ),
            EditorialPreset(
                id = "celadon_notebook",
                labelRes = R.string.textcard_preset_ruled_note,
                archetype = CardArchetype.RuledNotebook,
                background = BackgroundSpec.Paper(PaperKind.Lined),
                titleColor = 0xFF1A2625,
                bodyColor = 0xFF23302E,
                secondaryColor = 0xFF5A6E6B,
                accentColor = 0xFF4A7868,
                isDark = false,
            ),
            EditorialPreset(
                id = "nocturne_pine",
                labelRes = R.string.textcard_preset_nocturne_gallery,
                archetype = CardArchetype.GalleryMat,
                background = GradientPresets.all[4],
                titleColor = 0xFFEDF2EE,
                bodyColor = 0xFFDEE7E1,
                secondaryColor = 0xFF97ACA2,
                accentColor = 0xFFA8C6B4,
                isDark = true,
            ),
        )
    }

    fun accentFor(background: BackgroundSpec): Long = when (background) {
        is BackgroundSpec.Paper -> when (background.kind) {
            PaperKind.Letter -> 0xFFB84A39
            PaperKind.Kraft -> 0xFF9E6B3B
            PaperKind.Lined -> 0xFF4A7868
            PaperKind.Grid -> 0xFF4B607A
            PaperKind.Colorful -> 0xFFC9A86A
        }
        is BackgroundSpec.Gradient -> if (background.isDarkSurface()) 0xFFC9A86A else 0xFF8C6B5D
        is BackgroundSpec.Stationery -> if (background.isDark) 0xFFC9A86A else 0xFF9E6B3B
        else -> 0xFF5C6B73
    }
}

/**
 * 策展墨水色盘：取代刺眼荧光默认色板，按纸张深浅动态置顶最佳对比墨色（WCAG AA >= 4.5:1）。
 */
object EditorialInkPalettes {
    val lightPaperInks: List<Long> = listOf(
        0xFF22201E, // 松烟墨
        0xFF141416, // 纯徽墨
        0xFF2B1F16, // 焙煎褐
        0xFF1D2B2A, // 深青黛
        0xFF21314A, // 靛青蓝
        0xFF5C564E, // 淡墨灰
        0xFFA63E32, // 朱砂印
        0xFF9E6B3B, // 鎏古铜
        0xFF3E6657, // 竹影绿
        0xFF6B4C6E, // 烟紫灰
        0xFF2347A3, // 克莱因蓝
        0xFFF6F3EC, // 暖纸白（用于深色相册图）
    )

    val darkPaperInks: List<Long> = listOf(
        0xFFECEAE4, // 月牙白
        0xFFFFFFFF, // 纯雪白
        0xFFF3E7D3, // 暖羊皮
        0xFFD8E4DE, // 雾青白
        0xFFC9A86A, // 暗香金
        0xFFA8A39A, // 银雾灰
        0xFFE3A694, // 陶土粉
        0xFF9BB8D3, // 霜天蓝
        0xFFA4C6B1, // 玉竹青
        0xFFD4B5C8, // 藕荷灰
        0xFFE5C487, // 琥珀金
        0xFF22201E, // 松烟墨（用于局部亮底）
    )

    fun forBackground(background: BackgroundSpec): List<Long> =
        if (background.isDarkSurface()) darkPaperInks else lightPaperInks
}
