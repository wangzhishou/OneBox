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
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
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
import com.t8rin.dynamic.theme.ColorTuple
import com.t8rin.dynamic.theme.LocalDynamicThemeState
import com.t8rin.dynamic.theme.PaletteStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.theme.GUARD_CONTAINER_MAX_CHROMA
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

/** 单独传色的控件沿用原有色阶，避免改变导航、分段按钮等控件的选中态。 */
private const val LIGHT_CARD_CONTAINER_CHROMA = 30f
private const val LIGHT_CARD_CONTAINER_TONE = 80f
private const val LIGHT_CARD_CONTENT_CHROMA = 44f
private const val LIGHT_CARD_CONTENT_TONE = 30f
private const val DARK_CARD_CONTAINER_CHROMA = 24f
private const val DARK_CARD_CONTAINER_TONE = 30f
private const val DARK_CARD_CONTENT_CHROMA = 24f
private const val DARK_CARD_CONTENT_TONE = 88f
private const val ACHROMATIC_CHROMA = 8f

/**
 * 三色轮换（主色 / 次要色 / 第三色）：遵循「90% 清透呼吸底 × 10% 聚焦色点」原则：
 * - 大面积卡面保留主题色相但收拢至极轻透空气感微染，避免浅色下整屏粉雾发闷；
 * - 图标微光底座与线性图标承接完整三色韵律，让第一眼既通透干净又有辨识度。
 */
private const val CYCLE_LIGHT_CONTAINER_MIN_CHROMA = 6f
private const val CYCLE_LIGHT_CONTAINER_MAX_CHROMA = 12f
private const val CYCLE_LIGHT_CONTAINER_TONE = 95f
private const val CYCLE_LIGHT_ICON_BG_MIN_CHROMA = 26f
private const val CYCLE_LIGHT_ICON_BG_MAX_CHROMA = 42f
private const val CYCLE_LIGHT_ICON_BG_TONE = 86f
private const val CYCLE_LIGHT_CONTENT_MIN_CHROMA = 34f
private const val CYCLE_LIGHT_CONTENT_MAX_CHROMA = 50f
private const val CYCLE_LIGHT_CONTENT_TONE = 34f
private const val CYCLE_DARK_CONTAINER_MIN_CHROMA = 12f
private const val CYCLE_DARK_CONTAINER_MAX_CHROMA = 20f
private const val CYCLE_DARK_CONTAINER_TONE = 24f
private const val CYCLE_DARK_ICON_BG_MIN_CHROMA = 18f
private const val CYCLE_DARK_ICON_BG_MAX_CHROMA = 28f
private const val CYCLE_DARK_ICON_BG_TONE = 34f
private const val CYCLE_DARK_CONTENT_MIN_CHROMA = 22f
private const val CYCLE_DARK_CONTENT_MAX_CHROMA = 34f
private const val CYCLE_DARK_CONTENT_TONE = 90f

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

private fun harmonizeInHct(
    color: Color,
    minChroma: Float,
    maxChroma: Float,
    tone: Float,
): Color {
    if (color == Color.Transparent || color == Color.Unspecified) return color
    val hct = FloatArray(3)
    ColorUtils.colorToM3HCT(color.toArgb(), hct)
    val isAchromatic = (color.red == color.green && color.green == color.blue) || hct[1] < ACHROMATIC_CHROMA
    val targetChroma = if (isAchromatic) 0f else hct[1].coerceIn(minChroma, maxChroma)
    return Color(ColorUtils.M3HCTToColor(hct[0], targetChroma, tone))
}

private data class CardColors(val container: Color, val content: Color)

/** 保留原始种子的色相与低色度。 */
private fun Color.cardColors(isLight: Boolean): CardColors {
    val hct = FloatArray(3)
    ColorUtils.colorToM3HCT(toArgb(), hct)
    // 中性灰在 HCT 下也可能带少量色度，黑白灰保持 RGB 等通道。
    val chroma = if (red == green && green == blue) 0f else hct[1]
    fun atTone(maxChroma: Float, tone: Float) =
        Color(ColorUtils.M3HCTToColor(hct[0], chroma.coerceAtMost(maxChroma), tone))

    return CardColors(
        container = atTone(GUARD_CONTAINER_MAX_CHROMA, if (isLight) 90f else 30f),
        content = atTone(LIGHT_CARD_CONTENT_CHROMA, if (isLight) 30f else 90f),
    )
}

private fun ColorTuple.cardColors(isLight: Boolean, adjustedScheme: ColorScheme?): List<CardColors?>? {
    // 反色、色觉辅助或非默认对比度应沿用处理后的配色，单色主题仍共用主色容器。
    if (adjustedScheme != null) {
        if (primary != secondary || primary != tertiary) return null
        val pair = CardColors(adjustedScheme.primaryContainer, adjustedScheme.onPrimaryContainer)
        return List(3) { pair }
    }
    val first = primary.cardColors(isLight)
    fun resolve(seed: Color?) = if (seed == primary) first else seed?.cardColors(isLight)
    return listOf(first, resolve(secondary), resolve(tertiary))
}

/** 仅按主色、次要色、第三色三槽循环，与主题编辑器的前景三色严格对应，双列网格自然交错。 */
private class TonalCardCycle(
    val scheme: ColorScheme,
    private val custom: List<CardColors?>? = null,
    private val preserveContrast: Boolean = false,
    val fixedSlot: Int? = null,
) {
    private val isLight = scheme.surface.luminance() > 0.5f

    private fun buildPalette(
        background: Color,
        iconBackground: Color,
        foreground: Color,
    ): TonalCardPalette {
        // 常规模式正文走纯正高对比中性墨色（onSurface / onSurfaceVariant），色相聚焦在图标与卡面空气感微染；
        // 高对比/反色/色觉辅助模式保留前景配对色以确保无障碍可读性。
        val title = if (preserveContrast) foreground else scheme.onSurface
        val description = if (preserveContrast) foreground else scheme.onSurfaceVariant
        val supporting = if (preserveContrast) foreground else scheme.onSurfaceVariant
        return TonalCardPalette(
            containerColor = background,
            iconContentColor = foreground,
            iconContainerColor = iconBackground,
            actionContainerColor = scheme.surfaceContainer,
            actionContentColor = foreground,
            tagBackgroundColor = iconBackground,
            tagTextColor = supporting,
            titleColor = title,
            descriptionColor = description,
            supportingContentColor = supporting,
            accentColor = foreground,
        )
    }

    private fun palette(
        index: Int,
        fallbackContainer: Color,
        fallbackContent: Color,
    ): TonalCardPalette {
        val pair = custom?.get(index)
        val rawBg = pair?.container ?: fallbackContainer
        val rawFg = pair?.content ?: fallbackContent
        val background = if (preserveContrast) {
            rawBg
        } else {
            harmonizeInHct(
                color = rawBg,
                minChroma = if (isLight) CYCLE_LIGHT_CONTAINER_MIN_CHROMA else CYCLE_DARK_CONTAINER_MIN_CHROMA,
                maxChroma = if (isLight) CYCLE_LIGHT_CONTAINER_MAX_CHROMA else CYCLE_DARK_CONTAINER_MAX_CHROMA,
                tone = if (isLight) CYCLE_LIGHT_CONTAINER_TONE else CYCLE_DARK_CONTAINER_TONE,
            )
        }
        val iconBackground = if (preserveContrast) {
            rawBg
        } else {
            harmonizeInHct(
                color = rawBg,
                minChroma = if (isLight) CYCLE_LIGHT_ICON_BG_MIN_CHROMA else CYCLE_DARK_ICON_BG_MIN_CHROMA,
                maxChroma = if (isLight) CYCLE_LIGHT_ICON_BG_MAX_CHROMA else CYCLE_DARK_ICON_BG_MAX_CHROMA,
                tone = if (isLight) CYCLE_LIGHT_ICON_BG_TONE else CYCLE_DARK_ICON_BG_TONE,
            )
        }
        val foreground = if (preserveContrast) {
            rawFg
        } else {
            harmonizeInHct(
                color = rawFg,
                minChroma = if (isLight) CYCLE_LIGHT_CONTENT_MIN_CHROMA else CYCLE_DARK_CONTENT_MIN_CHROMA,
                maxChroma = if (isLight) CYCLE_LIGHT_CONTENT_MAX_CHROMA else CYCLE_DARK_CONTENT_MAX_CHROMA,
                tone = if (isLight) CYCLE_LIGHT_CONTENT_TONE else CYCLE_DARK_CONTENT_TONE,
            )
        }
        return buildPalette(background, iconBackground, foreground)
    }

    private val palettes: Array<TonalCardPalette> = with(scheme) {
        arrayOf(
            palette(0, primaryContainer, onPrimaryContainer),
            palette(1, secondaryContainer, onSecondaryContainer),
            palette(2, tertiaryContainer, onTertiaryContainer),
        )
    }

    fun atSlot(index: Int) = palettes[Math.floorMod(index, palettes.size)]
    operator fun get(index: Int) = atSlot(fixedSlot ?: index)
}

private val LocalTonalCardCycle = compositionLocalOf<TonalCardCycle?> { null }

@Composable
internal fun ProvideTonalCardPalettes(content: @Composable () -> Unit) {
    val settings = LocalSettingsState.current
    val scheme = MaterialTheme.colorScheme
    val isAdjusted = settings.isInvertThemeColors ||
        settings.colorBlindType != null ||
        settings.themeContrastLevel != 0.0
    // 与主题编辑器保持一致，单种子风格的其余三色由主题派生。
    val custom = if (!settings.isDynamicColors && settings.themeStyle == PaletteStyle.TonalSpot) {
        val seeds = LocalDynamicThemeState.current.colorTuple.value
        val adjustedScheme = scheme.takeIf { isAdjusted }
        // 主题过渡会逐帧产生新 scheme，原色到 HCT 的转换只在种子或日夜模式改变时执行。
        val isLight = !settings.isNightMode
        remember(seeds, isLight, adjustedScheme) { seeds.cardColors(isLight, adjustedScheme) }
    } else null
    val slot = settings.cardColorMode.slot
    val cycle = remember(scheme, custom, isAdjusted, slot) {
        TonalCardCycle(scheme, custom, preserveContrast = isAdjusted, fixedSlot = slot)
    }
    CompositionLocalProvider(LocalTonalCardCycle provides cycle, content = content)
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
    val accentStyle = GlassStyle.Thick
    val contentSpacing = 8.dp

    val shape: Shape
        @Composable get() = MaterialTheme.shapes.large

    val contentPadding: Dp
        @Composable get() = AppTheme.dimens.cardContentPadding

    /** 为单独传色的图标底座和选中态统一色阶。 */
    @Composable
    fun tonedContainer(color: Color): Color = uniformCardTint(color)

    /** 亮暗模式下把内容色统一收到同一 HCT 色阶，保证图标与文字视觉重量一致。 */
    @Composable
    fun tonedContent(color: Color): Color = uniformCardContentColor(color)

    @Composable
    private fun currentCycle(): TonalCardCycle {
        val scheme = MaterialTheme.colorScheme
        val cycle = LocalTonalCardCycle.current
        if (cycle != null && cycle.scheme === scheme) return cycle
        val slot = cycle?.fixedSlot
        return remember(scheme, slot) { TonalCardCycle(scheme, fixedSlot = slot) }
    }

    @Composable
    fun forIndex(index: Int): TonalCardPalette = currentCycle()[index]

    /** Expose all theme colors to the picker even when a single slot is in use. */
    @Composable
    fun previewSlot(index: Int): TonalCardPalette = currentCycle().atSlot(index)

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

/**
 * 内容卡共用的轻量化图标落位：
 * 去掉旧版厚重 `GlassStyle.Thick` + 描边的双重方盒套娃，改用柔和无框浅晕圆座，
 * 既与外层三色卡片柔和融为一体，又能让 22dp 线性图标在第一眼干净跳出。
 */
@Composable
fun TonalCardIcon(
    palette: TonalCardPalette,
    size: Dp = 34.dp,
    iconSize: Dp = 20.dp,
    content: @Composable (Modifier, Color) -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .glassBackground(
                style = GlassStyle.Regular,
                shape = com.wanbaohe.core.ui.widget.modifier.ThemeCorners(11.dp),
                color = palette.iconContainerColor,
                borderWidth = 0.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content(Modifier.size(iconSize), palette.iconContentColor)
    }
}
