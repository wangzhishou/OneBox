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
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.settings.domain.model

import android.content.Context
import androidx.annotation.StringRes
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.settings.BuildConfig

data class DownloadableFont(
    val id: String,
    @param:StringRes val nameRes: Int? = null,
    val urls: List<String> = emptyList(),
    val fileName: String,
    val approxSizeMb: Float? = null,
    val name: String? = null,
    val subtitle: String? = null,
    val previewText: String? = null,
    val previewImageUrl: String? = null,
    val badge: String? = null,
    val categoryIds: List<String> = emptyList(),
    val order: Int = 0,
    val sha256: String? = null,
)

data class FontCategory(
    val id: String,
    @param:StringRes val nameRes: Int? = null,
    val name: String? = null,
    val order: Int = 0,
)

data class FontCatalogSnapshot(
    val fonts: List<DownloadableFont>,
    val categories: List<FontCategory>,
)

fun DownloadableFont.displayName(context: Context): String =
    name?.takeIf { it.isNotBlank() }
        ?: nameRes?.let(context::getString)
        ?: id

fun FontCategory.displayName(context: Context): String =
    name?.takeIf { it.isNotBlank() }
        ?: nameRes?.let(context::getString)
        ?: id

object DownloadableFonts {

    private const val R2_FONT_BASE = "https://images.oneboxable.com/fonts"

    val categories: List<FontCategory> = listOf(
        FontCategory(
            id = "lxgw",
            nameRes = R.string.font_category_lxgw,
            order = 10,
        ),
        FontCategory(
            id = "noto",
            nameRes = R.string.font_category_noto,
            order = 20,
        ),
        FontCategory(
            id = "handwriting",
            nameRes = R.string.font_category_handwriting,
            order = 30,
        ),
        FontCategory(
            id = "multilingual",
            nameRes = R.string.font_category_multilingual,
            order = 40,
        ),
    )

    val all: List<DownloadableFont> = listOf(
        DownloadableFont(
            id = "noto_sans_sc",
            nameRes = R.string.font_noto_sans,
            urls = listOf(
                "https://cdn.jsdelivr.net/gh/google/fonts@main/ofl/notosanssc/NotoSansSC%5Bwght%5D.ttf",
                "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Sans/OTF/SimplifiedChinese/NotoSansCJKsc-Regular.otf"
            ),
            fileName = "NotoSansSC.ttf",
            approxSizeMb = 10f,
            categoryIds = listOf("noto"),
        ),
        DownloadableFont(
            id = "noto_serif_sc",
            nameRes = R.string.font_noto_serif,
            urls = listOf(
                "https://cdn.jsdelivr.net/npm/@expo-google-fonts/noto-serif-sc@0.4.3/400Regular/NotoSerifSC_400Regular.ttf",
                "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Serif/OTF/SimplifiedChinese/NotoSerifCJKsc-Regular.otf"
            ),
            fileName = "NotoSerifSC-Regular.ttf",
            approxSizeMb = 15f,
            categoryIds = listOf("noto"),
        ),
        DownloadableFont(
            id = "lxgw_wenkai",
            nameRes = R.string.font_lxgw,
            urls = listOf(
                "https://github.com/lxgw/LxgwWenKai/releases/latest/download/LXGWWenKai-Regular.ttf"
            ),
            fileName = "LXGWWenKai-Regular.ttf",
            approxSizeMb = 19f,
            categoryIds = listOf("lxgw"),
        ),
        DownloadableFont(
            id = "honglei_xingshu",
            nameRes = R.string.font_honglei_xingshu,
            fileName = "HongLeiXingShu.ttf",
            approxSizeMb = 9f,
            categoryIds = listOf("handwriting"),
        ),
        DownloadableFont(
            id = "jiangxi_zhuokai",
            nameRes = R.string.font_jiangxi_zhuokai,
            fileName = "JiangXiZhuoKai.ttf",
            approxSizeMb = 10f,
            categoryIds = listOf("handwriting"),
        ),
        DownloadableFont(
            id = "hanchan_shouzhuo",
            nameRes = R.string.font_hanchan_shouzhuo,
            fileName = "HanChanShouZhuo.ttf",
            approxSizeMb = 13f,
            categoryIds = listOf("handwriting"),
        ),
        DownloadableFont(
            id = "chenyuluoyan",
            nameRes = R.string.font_chenyuluoyan,
            urls = listOf(
                "https://github.com/Chenyu-otf/chenyuluoyan_thin/releases/latest/download/ChenYuluoyan-2.0-Thin.ttf"
            ),
            fileName = "ChenYuluoyan-2.0-Thin.ttf",
            approxSizeMb = 9f,
            categoryIds = listOf("handwriting"),
        ),
        DownloadableFont(
            id = "yozai",
            nameRes = R.string.font_yozai,
            urls = listOf(
                "https://github.com/lxgw/yozai-font/releases/latest/download/Yozai-Regular.ttf"
            ),
            fileName = "Yozai-Regular.ttf",
            approxSizeMb = 15f,
            categoryIds = listOf("handwriting"),
        ),
        DownloadableFont(
            id = "caveat",
            nameRes = R.string.font_caveat,
            urls = listOf(
                "https://cdn.jsdelivr.net/gh/google/fonts@main/ofl/caveat/Caveat%5Bwght%5D.ttf"
            ),
            fileName = "Caveat.ttf",
            approxSizeMb = 0.4f,
            categoryIds = listOf("handwriting", "multilingual"),
        ),
        DownloadableFont(
            id = "tajawal",
            nameRes = R.string.font_tajawal,
            urls = listOf(
                "https://cdn.jsdelivr.net/gh/google/fonts@main/ofl/tajawal/Tajawal-Regular.ttf"
            ),
            fileName = "Tajawal-Regular.ttf",
            approxSizeMb = 0.1f,
            categoryIds = listOf("multilingual"),
        ),
        DownloadableFont(
            id = "mukta",
            nameRes = R.string.font_mukta,
            urls = listOf(
                "https://cdn.jsdelivr.net/gh/google/fonts@main/ofl/mukta/Mukta-Regular.ttf"
            ),
            fileName = "Mukta-Regular.ttf",
            approxSizeMb = 0.4f,
            categoryIds = listOf("multilingual"),
        ),
        DownloadableFont(
            id = "sarabun",
            nameRes = R.string.font_sarabun,
            urls = listOf(
                "https://cdn.jsdelivr.net/gh/google/fonts@main/ofl/sarabun/Sarabun-Regular.ttf"
            ),
            fileName = "Sarabun-Regular.ttf",
            approxSizeMb = 0.1f,
            categoryIds = listOf("multilingual"),
        ),
        DownloadableFont(
            id = "noto_sans_jp",
            nameRes = R.string.font_noto_sans_jp,
            urls = listOf(
                "https://cdn.jsdelivr.net/gh/google/fonts@main/ofl/notosansjp/NotoSansJP%5Bwght%5D.ttf"
            ),
            fileName = "NotoSansJP.ttf",
            approxSizeMb = 9f,
            categoryIds = listOf("noto", "multilingual"),
        ),
        DownloadableFont(
            id = "noto_sans_kr",
            nameRes = R.string.font_noto_sans_kr,
            urls = listOf(
                "https://cdn.jsdelivr.net/gh/google/fonts@main/ofl/notosanskr/NotoSansKR%5Bwght%5D.ttf"
            ),
            fileName = "NotoSansKR.ttf",
            approxSizeMb = 10f,
            categoryIds = listOf("noto", "multilingual"),
        ),
    )

    fun byId(id: String): DownloadableFont? = all.find { it.id == id }

    fun DownloadableFont.urlsForCurrentFlavor(): List<String> {
        val r2Url = "$R2_FONT_BASE/$fileName"
        val ordered = if (BuildConfig.FLAVOR == "google" || BuildConfig.FLAVOR == "foss") {
            urls + r2Url
        } else {
            listOf(r2Url) + urls
        }
        return ordered.distinct()
    }
}
