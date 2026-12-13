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
import kotlin.math.abs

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

/** 卡片配色循环:次要色 → 第三色 → 主色 → 中性面板。 */
private const val CARD_COLOR_CYCLE = 4

/**
 * 亮/暗模式下所有卡片共用的 HCT 色阶参数（人眼感知等距）：
 * - 统一 Chroma 和 Tone，确保多彩卡片跨色相明度/鲜艳度齐平；
 * - 亮暗模式的内容色都走同一色阶，避免 M3（尤其 Spec2025）不同槽位文字一黑一彩或一鲜一灰；
 * - HCT Chroma 低于 [ACHROMATIC_CHROMA] 视为无彩色，灰主题与近白中性面自然保持纯灰。
 */
private const val LIGHT_CARD_CONTAINER_CHROMA = 30f
private const val LIGHT_CARD_CONTAINER_TONE = 80f
private const val LIGHT_CARD_CONTENT_CHROMA = 44f
private const val LIGHT_CARD_CONTENT_TONE = 30f
private const val DARK_CARD_CONTAINER_CHROMA = 24f
private const val DARK_CARD_CONTAINER_TONE = 30f
private const val DARK_CARD_CONTENT_CHROMA = 24f
private const val DARK_CARD_CONTENT_TONE = 88f
private const val ACHROMATIC_CHROMA = 8f
private val HARMONIC_FOURTH_HUE_OFFSETS = floatArrayOf(-50f, 50f, 90f, -90f)

private fun normalizeInHct(
    color: Color,
    chroma: Float,
    tone: Float,
): Color {
    if (color == Color.Transparent || color == Color.Unspecified) return color
    val hct = FloatArray(3)
    ColorUtils.colorToM3HCT(color.toArgb(), hct)
    val targetChroma = if (hct[1] < ACHROMATIC_CHROMA) 0f else chroma
    return Color(ColorUtils.M3HCTToColor(hct[0], targetChroma, tone))
}

private fun uniformCardColorsFromHue(
    hue: Float,
    isAchromatic: Boolean,
    isLight: Boolean,
): Pair<Color, Color> {
    val container = Color(
        ColorUtils.M3HCTToColor(
            hue,
            if (isAchromatic) 0f else if (isLight) LIGHT_CARD_CONTAINER_CHROMA else DARK_CARD_CONTAINER_CHROMA,
            if (isLight) LIGHT_CARD_CONTAINER_TONE else DARK_CARD_CONTAINER_TONE,
        )
    )
    val content = Color(
        ColorUtils.M3HCTToColor(
            hue,
            if (isAchromatic) 0f else if (isLight) LIGHT_CARD_CONTENT_CHROMA else DARK_CARD_CONTENT_CHROMA,
            if (isLight) LIGHT_CARD_CONTENT_TONE else DARK_CARD_CONTENT_TONE,
        )
    )
    return container to content
}

private fun uniformCardColors(
    seed: Color,
    isLight: Boolean,
): Pair<Color, Color> {
    val hct = FloatArray(3)
    ColorUtils.colorToM3HCT(seed.toArgb(), hct)
    return uniformCardColorsFromHue(
        hue = hct[0],
        isAchromatic = hct[1] < ACHROMATIC_CHROMA,
        isLight = isLight,
    )
}

/**
 * 计算第 4 槽卡片的配色：
 * - 背景容器本身有色（如锐紫四色全紫、云线浅紫底、自定义彩色第 4 色）→ 直接用它的色相；
 * - 纯灰/单色主题（主色本身无彩）→ 保持干净素灰；
 * - 有色主题但背景为中性灰（千色千面、品牌色、樱花粉等）→ 从主色色环旁挑选与前 3 槽最不撞色的
 *   和谐邻近色相，按同一 HCT 色阶生成第 4 张淡彩卡，避免网格里出现突兀灰洞。
 */
private fun fourthSlotCardColors(
    surfaceSeed: Color,
    primaryContainer: Color,
    secondaryContainer: Color,
    tertiaryContainer: Color,
    isLight: Boolean,
): Pair<Color, Color> {
    val surfaceHct = FloatArray(3)
    ColorUtils.colorToM3HCT(surfaceSeed.toArgb(), surfaceHct)
    if (surfaceHct[1] >= ACHROMATIC_CHROMA) {
        return uniformCardColorsFromHue(surfaceHct[0], isAchromatic = false, isLight = isLight)
    }

    val primaryHct = FloatArray(3)
    ColorUtils.colorToM3HCT(primaryContainer.toArgb(), primaryHct)
    if (primaryHct[1] < ACHROMATIC_CHROMA) {
        return uniformCardColorsFromHue(surfaceHct[0], isAchromatic = true, isLight = isLight)
    }

    val secondaryHct = FloatArray(3)
    val tertiaryHct = FloatArray(3)
    ColorUtils.colorToM3HCT(secondaryContainer.toArgb(), secondaryHct)
    ColorUtils.colorToM3HCT(tertiaryContainer.toArgb(), tertiaryHct)
    val usedHues = buildList(3) {
        add(primaryHct[0])
        if (secondaryHct[1] >= ACHROMATIC_CHROMA) add(secondaryHct[0])
        if (tertiaryHct[1] >= ACHROMATIC_CHROMA) add(tertiaryHct[0])
    }

    var bestHue = (primaryHct[0] + HARMONIC_FOURTH_HUE_OFFSETS[0] + 360f) % 360f
    var bestMinDistance = -1f
    for (offset in HARMONIC_FOURTH_HUE_OFFSETS) {
        val candidate = (primaryHct[0] + offset + 360f) % 360f
        var minDist = 360f
        for (used in usedHues) {
            val raw = abs(candidate - used)
            val dist = if (raw > 180f) 360f - raw else raw
            if (dist < minDist) minDist = dist
        }
        if (minDist > bestMinDistance) {
            bestMinDistance = minDist
            bestHue = candidate
        }
    }
    return uniformCardColorsFromHue(bestHue, isAchromatic = false, isLight = isLight)
}

@Composable
private fun uniformCardTint(color: Color): Color {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return remember(color, isLight) {
        normalizeInHct(
            color = color,
            chroma = if (isLight) LIGHT_CARD_CONTAINER_CHROMA else DARK_CARD_CONTAINER_CHROMA,
            tone = if (isLight) LIGHT_CARD_CONTAINER_TONE else DARK_CARD_CONTAINER_TONE,
        )
    }
}

@Composable
private fun uniformCardContentColor(color: Color): Color {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return remember(color, isLight) {
        normalizeInHct(
            color = color,
            chroma = if (isLight) LIGHT_CARD_CONTENT_CHROMA else DARK_CARD_CONTENT_CHROMA,
            tone = if (isLight) LIGHT_CARD_CONTENT_TONE else DARK_CARD_CONTENT_TONE,
        )
    }
}

object TonalCardPaletteDefaults {
    val containerStyle = GlassStyle.Thin
    val accentStyle = GlassStyle.Medium
    val contentSpacing = 8.dp

    val shape: Shape
        @Composable get() = MaterialTheme.shapes.large

    val contentPadding: Dp
        @Composable get() = AppTheme.dimens.cardContentPadding

    /** 只保留 HCT 色相，色度与明度收到内容卡同一档。个人中心的统计卡、图标底都走这里。 */
    @Composable
    fun tonedContainer(color: Color): Color = uniformCardTint(color)

    /** 亮暗模式下把内容色统一收到同一 HCT 色阶，保证图标与文字视觉重量一致。 */
    @Composable
    fun tonedContent(color: Color): Color = uniformCardContentColor(color)

    /** 横排和网格共用同一个四色顺序，由各自容器色经统一 HCT 色阶生成底色与内容色。 */
    @Composable
    fun forIndex(index: Int): TonalCardPalette {
        val colors = MaterialTheme.colorScheme
        val isLight = colors.surface.luminance() > 0.5f
        val colorIndex = Math.floorMod(index, CARD_COLOR_CYCLE)
        val (containerColor, contentColor) = if (colorIndex == 3) {
            val surfaceSeed = colors.surfaceContainer
            val primary = colors.primaryContainer
            val secondary = colors.secondaryContainer
            val tertiary = colors.tertiaryContainer
            remember(surfaceSeed, primary, secondary, tertiary, isLight) {
                fourthSlotCardColors(
                    surfaceSeed = surfaceSeed,
                    primaryContainer = primary,
                    secondaryContainer = secondary,
                    tertiaryContainer = tertiary,
                    isLight = isLight,
                )
            }
        } else {
            val seed = when (colorIndex) {
                0 -> colors.secondaryContainer
                1 -> colors.tertiaryContainer
                else -> colors.primaryContainer
            }
            remember(seed, isLight) {
                uniformCardColors(seed = seed, isLight = isLight)
            }
        }
        val actionContainerColor = colors.surfaceContainer
        return remember(actionContainerColor, containerColor, contentColor) {
            TonalCardPalette(
                containerColor = containerColor,
                iconContentColor = contentColor,
                iconContainerColor = containerColor,
                actionContainerColor = actionContainerColor,
                actionContentColor = contentColor,
                tagBackgroundColor = containerColor,
                // 卡内文字/元信息严格分三阶：标题 100%、简介 72%、底部标签与辅文图标 68%，避免抢标题焦点
                tagTextColor = contentColor.copy(alpha = 0.68f),
                titleColor = contentColor,
                descriptionColor = contentColor.copy(alpha = 0.72f),
                supportingContentColor = contentColor.copy(alpha = 0.68f),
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
