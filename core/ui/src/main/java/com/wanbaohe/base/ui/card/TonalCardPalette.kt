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

package com.wanbaohe.base.ui.card

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground

@Immutable
enum class TonalCardVisualVariant {
    Default,
    Recommend,
    Highlighted,
}

@Immutable
data class TonalCardPalette(
    val containerColor: Color,
    val iconContentColor: Color,
    val iconContainerColor: Color,
    val actionContainerColor: Color,
    val actionContentColor: Color,
    val tagBackgroundColor: Color,
    val tagTextColor: Color,
    val titleColor: Color,
    val descriptionColor: Color,
    val supportingContentColor: Color,
    val accentColor: Color,
)

private const val LIGHT_CARD_SATURATION = 0.60f
private const val LIGHT_CARD_LUMINANCE = 0.56f
private const val DARK_CARD_SATURATION = 0.36f
private const val DARK_CARD_LIGHTNESS = 0.30f
private const val DARK_CARD_CONTENT_SATURATION = 0.32f
private const val DARK_CARD_CONTENT_LUMINANCE = 0.72f

/** 卡片配色循环:次要色 → 第三色 → 主色 → 中性面板。 */
private const val CARD_COLOR_CYCLE = 4

/** 循环里的中性槽位:容器取 surfaceContainerHigh,内容取 onSurfaceVariant。 */
private const val NEUTRAL_CARD_SLOT = 3

/** HSL 饱和度低于该值视为无彩色:灰主题保持中性,不往内容色里造色相。 */
private const val ACHROMATIC_SATURATION = 0.08f

@Composable
private fun uniformCardTint(color: Color): Color {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return remember(color, isLight) {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        hsl[1] = when {
            hsl[1] < ACHROMATIC_SATURATION -> 0f
            isLight -> LIGHT_CARD_SATURATION
            else -> DARK_CARD_SATURATION
        }
        hsl[2] = if (isLight) {
            lightnessForLuminance(hsl, LIGHT_CARD_LUMINANCE)
        } else {
            DARK_CARD_LIGHTNESS
        }
        Color(ColorUtils.HSLToColor(hsl))
    }
}

@Composable
private fun uniformCardContentColor(color: Color): Color {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return remember(color, isLight) {
        if (isLight) return@remember color
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        hsl[1] = if (hsl[1] < ACHROMATIC_SATURATION) 0f else DARK_CARD_CONTENT_SATURATION
        hsl[2] = lightnessForLuminance(hsl, DARK_CARD_CONTENT_LUMINANCE)
        Color(ColorUtils.HSLToColor(hsl))
    }
}

/**
 * 中性槽位(第 4 色)的文字/图标色。
 *
 * onSurfaceVariant 是 M3 的中性变体色:卡面已被 [uniformCardTint] 染成主题色相,
 * 文字却仍是低饱和的灰(主题紫下实测 #533F5E,S≈0.2),而强调槽位的 on*Container 是
 * 满饱和(#7100A5)。四色填成同一个值时,第 4 张卡会明显"掉队"。
 *
 * 卡面是彩色时直接沿用强调槽位那一份文字色 —— 和主色卡走同一个函数、同一份输入,
 * 四色一致时四张卡的文字/图标完全一致。不按卡面色相现算:surfaceContainerHigh 在
 * tone 90 上转 HSL 会偏 6° 色相,反而对不齐。卡面无彩色(灰主题/灰背景色)时保持
 * 原样,中性卡依旧是中性卡。
 */
@Composable
private fun neutralSlotContentColor(
    color: Color,
    containerColor: Color,
): Color {
    val accentContentColor = uniformCardContentColor(MaterialTheme.colorScheme.onPrimaryContainer)

    return remember(color, containerColor, accentContentColor) {
        val faceHsl = FloatArray(3)
        ColorUtils.colorToHSL(containerColor.toArgb(), faceHsl)
        if (faceHsl[1] < ACHROMATIC_SATURATION) color else accentContentColor
    }
}

private fun lightnessForLuminance(hsl: FloatArray, targetLuminance: Float): Float {
    var low = 0f
    var high = 1f
    repeat(12) {
        val middle = (low + high) / 2f
        hsl[2] = middle
        val luminance = Color(ColorUtils.HSLToColor(hsl)).luminance()
        if (luminance < targetLuminance) low = middle else high = middle
    }
    return (low + high) / 2f
}

object TonalCardPaletteDefaults {
    val containerStyle = GlassStyle.Thin
    val accentStyle = GlassStyle.Medium
    val contentSpacing = 8.dp

    val shape: Shape
        @Composable get() = MaterialTheme.shapes.large

    val contentPadding: Dp
        @Composable get() = AppTheme.dimens.cardContentPadding

    /** 只保留色相，饱和度和明度收到内容卡同一档。个人中心的统计卡、图标底都走这里。 */
    @Composable
    fun tonedContainer(color: Color): Color = uniformCardTint(color)

    /** 暗色下把内容色从高亮容器色收回到同一明度，避免图标发刺。 */
    @Composable
    fun tonedContent(color: Color): Color = uniformCardContentColor(color)

    /** 横排和网格共用同一个四色顺序，只保留主题色相，浓淡由统一色阶和 GlassStyle 控制。 */
    @Composable
    fun forIndex(index: Int): TonalCardPalette {
        val colors = MaterialTheme.colorScheme
        val colorIndex = Math.floorMod(index, CARD_COLOR_CYCLE)
        val (container, content) = when (colorIndex) {
            0 -> colors.secondaryContainer to colors.onSecondaryContainer
            1 -> colors.tertiaryContainer to colors.onTertiaryContainer
            2 -> colors.primaryContainer to colors.onPrimaryContainer
            else -> colors.surfaceContainerHigh to colors.onSurfaceVariant
        }
        val containerColor = uniformCardTint(container)
        // 中性槽位沿用强调槽位的文字色: 否则四色一致时第 4 张卡的文字还是灰的
        val contentColor = if (colorIndex == NEUTRAL_CARD_SLOT) {
            neutralSlotContentColor(content, containerColor)
        } else {
            uniformCardContentColor(content)
        }
        return remember(colors, container, content, containerColor, contentColor) {
            TonalCardPalette(
                containerColor = containerColor,
                iconContentColor = contentColor,
                iconContainerColor = containerColor,
                actionContainerColor = colors.surfaceContainer,
                actionContentColor = contentColor,
                tagBackgroundColor = containerColor,
                tagTextColor = contentColor,
                titleColor = contentColor,
                descriptionColor = contentColor,
                supportingContentColor = contentColor,
                accentColor = contentColor,
            )
        }
    }

    /**
     * 调色板颜色只负责色调, 不携带透明度 —— 这些颜色全部经玻璃管线
     * (glassBackground/GlassCard)渲染, 颜色自身 alpha 会被覆盖率公式丢弃,
     * 层次由 GlassStyle 阶梯表达。常规内容卡沿用小工具的次级主题色。
     */
    @Composable
    fun palette(
        variant: TonalCardVisualVariant,
        defaultContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
        defaultIconContentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
        defaultIconContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
        defaultTagBackgroundColor: Color = MaterialTheme.colorScheme.secondaryContainer,
        defaultTagTextColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
        defaultActionContainerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
        defaultActionContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    ): TonalCardPalette {
        val colorScheme = MaterialTheme.colorScheme

        return remember(
            variant,
            colorScheme,
            defaultContainerColor,
            defaultIconContentColor,
            defaultIconContainerColor,
            defaultTagBackgroundColor,
            defaultTagTextColor,
            defaultActionContainerColor,
            defaultActionContentColor,
        ) {
            when (variant) {
                TonalCardVisualVariant.Default -> {
                    TonalCardPalette(
                        containerColor = defaultContainerColor,
                        iconContentColor = defaultIconContentColor,
                        iconContainerColor = defaultIconContainerColor,
                        actionContainerColor = defaultActionContainerColor,
                        actionContentColor = defaultActionContentColor,
                        tagBackgroundColor = defaultTagBackgroundColor,
                        tagTextColor = defaultTagTextColor,
                        titleColor = colorScheme.onSurface,
                        descriptionColor = colorScheme.onSurfaceVariant,
                        supportingContentColor = colorScheme.outline,
                        accentColor = colorScheme.onPrimaryContainer,
                    )
                }

                TonalCardVisualVariant.Recommend -> {
                    TonalCardPalette(
                        containerColor = colorScheme.secondaryContainer,
                        iconContentColor = colorScheme.onSecondaryContainer,
                        iconContainerColor = colorScheme.secondaryContainer,
                        actionContainerColor = colorScheme.surfaceContainer,
                        actionContentColor = colorScheme.onSurfaceVariant,
                        tagBackgroundColor = colorScheme.secondaryContainer,
                        tagTextColor = colorScheme.onSecondaryContainer,
                        titleColor = colorScheme.onSurface,
                        descriptionColor = colorScheme.onSurfaceVariant,
                        supportingContentColor = colorScheme.onSecondaryContainer,
                        accentColor = colorScheme.onSecondaryContainer,
                    )
                }

                TonalCardVisualVariant.Highlighted -> {
                    TonalCardPalette(
                        containerColor = colorScheme.tertiaryContainer,
                        iconContentColor = colorScheme.onTertiaryContainer,
                        iconContainerColor = colorScheme.tertiaryContainer,
                        actionContainerColor = colorScheme.surfaceContainer,
                        actionContentColor = colorScheme.onSurface,
                        tagBackgroundColor = colorScheme.tertiaryContainer,
                        tagTextColor = colorScheme.onTertiaryContainer,
                        titleColor = colorScheme.onSurface,
                        descriptionColor = colorScheme.onSurfaceVariant,
                        supportingContentColor = colorScheme.onSurface,
                        accentColor = colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
    }
}

/** 内容卡共用的图标底座；插槽支持图标注册表和页面直接传入的 ImageVector。 */
@Composable
fun TonalCardIcon(
    palette: TonalCardPalette,
    content: @Composable (Modifier, Color) -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .glassBackground(
                style = TonalCardPaletteDefaults.accentStyle,
                shape = TonalCardPaletteDefaults.shape,
                color = palette.iconContainerColor,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content(Modifier.size(24.dp), palette.iconContentColor)
    }
}
