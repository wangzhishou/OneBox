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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.blessingwall.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMeditation
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTouchApp
import com.wanbaohe.blessingwall.R

/**
 * 祈福主题单一配置源（Single Source of Truth）。
 *
 * 统一承载 12 个主题的文案、图标、瀑布流视觉比例与全屏流光字幕风格，
 * 避免在首页、详情页、记录页散落多份重复的 `when (type)` 映射。
 */
@Immutable
data class BlessingThemeSpec(
    val type: BlessingType,
    @DrawableRes val coverIconRes: Int,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    @StringRes val buttonTextRes: Int,
    @StringRes val statTitleRes: Int,
    val actionIcon: ImageVector,
    /** true 表示东方意境（全屏流光字幕采用古风竖排升腾光签），false 为现代星尘漂浮光幕。 */
    val isEasternStyle: Boolean,
    /** 瀑布流卡片视觉区的宽高比，营造错落有致的墙面节奏。 */
    val waterfallCoverAspectRatio: Float,
    /** 容器色调分组索引（0..3），统一映射 Material3 Container 色系。 */
    val paletteSlot: Int,
)

object BlessingThemeRegistry {

    private val specMap: Map<BlessingType, BlessingThemeSpec> = listOf(
        BlessingThemeSpec(
            type = BlessingType.WOODEN_FISH,
            coverIconRes = R.drawable.blessing_tab_wooden_fish,
            titleRes = R.string.blessing_tab_wooden_fish,
            subtitleRes = R.string.blessing_subtitle_wooden_fish,
            buttonTextRes = R.string.blessing_btn_wooden_fish,
            statTitleRes = R.string.blessing_stat_wooden_fish,
            actionIcon = Icons.Outlined.LineTouchApp,
            isEasternStyle = true,
            waterfallCoverAspectRatio = 0.88f,
            paletteSlot = 0,
        ),
        BlessingThemeSpec(
            type = BlessingType.WEALTH_GOD,
            coverIconRes = R.drawable.blessing_tab_wealth_god,
            titleRes = R.string.blessing_tab_wealth_god,
            subtitleRes = R.string.blessing_subtitle_wealth_god,
            buttonTextRes = R.string.blessing_btn_wealth_god,
            statTitleRes = R.string.blessing_stat_wealth_god,
            actionIcon = Icons.Outlined.LineMagic,
            isEasternStyle = true,
            waterfallCoverAspectRatio = 1.06f,
            paletteSlot = 1,
        ),
        BlessingThemeSpec(
            type = BlessingType.GUANYIN,
            coverIconRes = R.drawable.blessing_tab_guanyin,
            titleRes = R.string.blessing_tab_guanyin,
            subtitleRes = R.string.blessing_subtitle_guanyin,
            buttonTextRes = R.string.blessing_btn_guanyin,
            statTitleRes = R.string.blessing_stat_guanyin,
            actionIcon = Icons.Outlined.LineFavorite,
            isEasternStyle = true,
            waterfallCoverAspectRatio = 0.82f,
            paletteSlot = 2,
        ),
        BlessingThemeSpec(
            type = BlessingType.INCENSE,
            coverIconRes = R.drawable.blessing_tab_incense,
            titleRes = R.string.blessing_tab_incense,
            subtitleRes = R.string.blessing_subtitle_incense,
            buttonTextRes = R.string.blessing_btn_incense,
            statTitleRes = R.string.blessing_stat_incense,
            actionIcon = Icons.Outlined.LineMeditation,
            isEasternStyle = true,
            waterfallCoverAspectRatio = 1.02f,
            paletteSlot = 3,
        ),
        BlessingThemeSpec(
            type = BlessingType.HAMSA,
            coverIconRes = R.drawable.blessing_tab_hamsa,
            titleRes = R.string.blessing_tab_hamsa,
            subtitleRes = R.string.blessing_subtitle_hamsa,
            buttonTextRes = R.string.blessing_btn_hamsa,
            statTitleRes = R.string.blessing_stat_hamsa,
            actionIcon = Icons.Outlined.LineFavorite,
            isEasternStyle = false,
            waterfallCoverAspectRatio = 0.94f,
            paletteSlot = 0,
        ),
        BlessingThemeSpec(
            type = BlessingType.CUPID,
            coverIconRes = R.drawable.blessing_tab_cupid,
            titleRes = R.string.blessing_tab_cupid,
            subtitleRes = R.string.blessing_subtitle_cupid,
            buttonTextRes = R.string.blessing_btn_cupid,
            statTitleRes = R.string.blessing_stat_cupid,
            actionIcon = Icons.Outlined.LineFavorite,
            isEasternStyle = false,
            waterfallCoverAspectRatio = 0.84f,
            paletteSlot = 1,
        ),
        BlessingThemeSpec(
            type = BlessingType.CLOVER,
            coverIconRes = R.drawable.blessing_tab_clover,
            titleRes = R.string.blessing_tab_clover,
            subtitleRes = R.string.blessing_subtitle_clover,
            buttonTextRes = R.string.blessing_btn_clover,
            statTitleRes = R.string.blessing_stat_clover,
            actionIcon = Icons.Outlined.LineMagic,
            isEasternStyle = false,
            waterfallCoverAspectRatio = 1.08f,
            paletteSlot = 2,
        ),
        BlessingThemeSpec(
            type = BlessingType.ANGEL,
            coverIconRes = R.drawable.blessing_tab_angel,
            titleRes = R.string.blessing_tab_angel,
            subtitleRes = R.string.blessing_subtitle_angel,
            buttonTextRes = R.string.blessing_btn_angel,
            statTitleRes = R.string.blessing_stat_angel,
            actionIcon = Icons.Outlined.LineFavorite,
            isEasternStyle = false,
            waterfallCoverAspectRatio = 0.86f,
            paletteSlot = 3,
        ),
        BlessingThemeSpec(
            type = BlessingType.LUCKY_CAT,
            coverIconRes = R.drawable.blessing_tab_lucky_cat,
            titleRes = R.string.blessing_tab_lucky_cat,
            subtitleRes = R.string.blessing_subtitle_lucky_cat,
            buttonTextRes = R.string.blessing_btn_lucky_cat,
            statTitleRes = R.string.blessing_stat_lucky_cat,
            actionIcon = Icons.Outlined.LineMagic,
            isEasternStyle = true,
            waterfallCoverAspectRatio = 0.96f,
            paletteSlot = 0,
        ),
        BlessingThemeSpec(
            type = BlessingType.DREAMCATCHER,
            coverIconRes = R.drawable.blessing_tab_dreamcatcher,
            titleRes = R.string.blessing_tab_dreamcatcher,
            subtitleRes = R.string.blessing_subtitle_dreamcatcher,
            buttonTextRes = R.string.blessing_btn_dreamcatcher,
            statTitleRes = R.string.blessing_stat_dreamcatcher,
            actionIcon = Icons.Outlined.LineTouchApp,
            isEasternStyle = false,
            waterfallCoverAspectRatio = 0.84f,
            paletteSlot = 1,
        ),
        BlessingThemeSpec(
            type = BlessingType.WISHBONE,
            coverIconRes = R.drawable.blessing_tab_wishbone,
            titleRes = R.string.blessing_tab_wishbone,
            subtitleRes = R.string.blessing_subtitle_wishbone,
            buttonTextRes = R.string.blessing_btn_wishbone,
            statTitleRes = R.string.blessing_stat_wishbone,
            actionIcon = Icons.Outlined.LineMagic,
            isEasternStyle = false,
            waterfallCoverAspectRatio = 1.05f,
            paletteSlot = 2,
        ),
        BlessingThemeSpec(
            type = BlessingType.HORSESHOE,
            coverIconRes = R.drawable.blessing_tab_horseshoe,
            titleRes = R.string.blessing_tab_horseshoe,
            subtitleRes = R.string.blessing_subtitle_horseshoe,
            buttonTextRes = R.string.blessing_btn_horseshoe,
            statTitleRes = R.string.blessing_stat_horseshoe,
            actionIcon = Icons.Outlined.LineTouchApp,
            isEasternStyle = false,
            waterfallCoverAspectRatio = 0.98f,
            paletteSlot = 3,
        ),
    ).associateBy { it.type }

    fun specFor(type: BlessingType): BlessingThemeSpec = specMap.getValue(type)

    fun orderedSpecs(): List<BlessingThemeSpec> =
        BlessingWallOrder.types().map { specMap.getValue(it) }
}
