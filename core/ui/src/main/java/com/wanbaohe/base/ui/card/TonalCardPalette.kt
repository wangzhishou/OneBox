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
import com.wanbaohe.core.ui.theme.blend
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

private data class CardColors(val container: Color, val content: Color)

/** 保留原始种子的色相与低色度。背景色生成卡片时不经过全局中性色板的降彩。 */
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
        if (primary != secondary || primary != tertiary || primary != surface) return null
        val pair = CardColors(adjustedScheme.primaryContainer, adjustedScheme.onPrimaryContainer)
        return List(4) { pair }
    }
    val first = primary.cardColors(isLight)
    fun resolve(seed: Color?) = if (seed == primary) first else seed?.cardColors(isLight)
    return listOf(first, resolve(secondary), resolve(tertiary), resolve(surface))
}

/** 顺序与主题编辑器一致。动态主题、缺省槽位和局部主题直接使用已生效的容器配对。 */
private class TonalCardCycle(
    val scheme: ColorScheme,
    private val custom: List<CardColors?>? = null,
) {
    private val supporting = scheme.onSurfaceVariant.blend(scheme.outline, 0.24f)
    private val supportingLuminance = supporting.luminance() + 0.05f

    // 用实色容器校验小字。对比不足时保留正文色，避免浅化后分类和评论难以辨认。
    private fun supportingColor(background: Color): Color {
        val base = background.luminance() + 0.05f
        val contrast = maxOf(base, supportingLuminance) / minOf(base, supportingLuminance)
        return if (contrast >= 4.5f) supporting else scheme.onSurfaceVariant
    }

    private fun palette(index: Int, container: Color, content: Color): TonalCardPalette {
        val pair = custom?.get(index)
        val background = pair?.container ?: container
        val foreground = pair?.content ?: content
        val metadata = supportingColor(background)
        return TonalCardPalette(
            containerColor = background,
            iconContentColor = foreground,
            iconContainerColor = background,
            actionContainerColor = scheme.surfaceContainer,
            actionContentColor = foreground,
            tagBackgroundColor = background,
            tagTextColor = metadata,
            titleColor = foreground,
            descriptionColor = scheme.onSurfaceVariant,
            supportingContentColor = metadata,
            accentColor = foreground,
        )
    }

    private val palettes = with(scheme) {
        arrayOf(
            palette(0, primaryContainer, onPrimaryContainer),
            palette(1, secondaryContainer, onSecondaryContainer),
            palette(2, tertiaryContainer, onTertiaryContainer),
            // 中性卡的标题和图标比正文更醒目，自定义第四色仍优先使用自己的前景色。
            palette(3, surfaceContainerHighest, onSurfaceVariant.blend(onSurface, 0.5f)),
        )
    }

    operator fun get(index: Int) = palettes[Math.floorMod(index, palettes.size)]
}

private val LocalTonalCardCycle = compositionLocalOf<TonalCardCycle?> { null }

@Composable
internal fun ProvideTonalCardPalettes(content: @Composable () -> Unit) {
    val settings = LocalSettingsState.current
    val scheme = MaterialTheme.colorScheme
    // 与主题编辑器保持一致，单种子风格的其余三色由主题派生。
    val custom = if (!settings.isDynamicColors && settings.themeStyle == PaletteStyle.TonalSpot) {
        val seeds = LocalDynamicThemeState.current.colorTuple.value
        val adjustedScheme = scheme.takeIf {
            settings.isInvertThemeColors || settings.colorBlindType != null || settings.themeContrastLevel != 0.0
        }
        // 主题过渡会逐帧产生新 scheme，原色到 HCT 的转换只在种子或日夜模式改变时执行。
        val isLight = !settings.isNightMode
        remember(seeds, isLight, adjustedScheme) { seeds.cardColors(isLight, adjustedScheme) }
    } else null
    val cycle = remember(scheme, custom) { TonalCardCycle(scheme, custom) }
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

    /** 列表只按位置读色，局部 MaterialTheme 和预览按自身配色回退。 */
    @Composable
    fun forIndex(index: Int): TonalCardPalette {
        val scheme = MaterialTheme.colorScheme
        val cycle = LocalTonalCardCycle.current
        if (cycle != null && cycle.scheme === scheme) return cycle[index]
        return remember(scheme) { TonalCardCycle(scheme) }[index]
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
