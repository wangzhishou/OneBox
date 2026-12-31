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

package com.wanbaohe.core.ui.widget.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.theme.ThemeDefaults
import com.t8rin.imagetoolbox.core.settings.domain.model.GradientBackgroundStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.theme.blend
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem



/**
 * 玻璃描边的**实际**可见度(装饰性描边用, 输入框走 [textFieldStrokeVisibility])。
 *
 * 描边存在的意义是"在花哨背景上把卡片边缘拉回来": 页面铺了渐变背景 / 自定义背景图时,
 * 卡片填充会和背景里的色块糊在一起, 需要一圈线定边界; 而页面只是纯色底时, 卡片靠填充色
 * 的明度差就已经分得清(实测中性卡片比页面暗 10.5/255, 彩色卡片 9.5), 再描一圈线只是
 * 把卡片"框起来", 显脏。
 *
 * 所以描边跟随背景层开关: 没有背景层就不画描边(此时滑杆值被忽略)。
 */
@Composable
internal fun effectiveGlassBorderAlpha(): Float {
    val settingsState = LocalSettingsState.current
    val hasBackdrop = settingsState.isMeshGradientBackgroundEnabled ||
        settingsState.customBackgroundImageUri != null
    if (!hasBackdrop) return 0f
    return settingsState.glassBorderAlpha.takeIf { it.isFinite() }
        ?.coerceIn(0f, 1f) ?: ThemeDefaults.DEFAULT_GLASS_BORDER_ALPHA
}


internal fun Color.withGlassBaseAlpha(glassBaseAlpha: Float): Color {
    if (this == Color.Unspecified || this == Color.Transparent) return this
    return copy(alpha = (alpha * glassBaseAlpha).coerceIn(0f, 1f))
}

@Composable
fun Modifier.glassBackground(
    style: GlassStyle = GlassStyle.Regular,
    shape: Shape = AutoCornersShape(OneBoxDesignSystem.mediumRadius),
    color: Color = Color.Unspecified,
    borderWidth: Dp = 1.dp,
    blurRadius: Dp = 24.dp,
): Modifier {
    val settingsState = LocalSettingsState.current
    if (!settingsState.isGlassAlphaEnabled || style == GlassStyle.None) {
        return fallbackGlassBackground(
            shape = shape,
            color = color,
            style = style,
        )
    }

    return glassSimpleStyle(
        style = style,
        shape = shape,
        color = color,
        borderWidth = borderWidth,
        blurRadius = blurRadius,
    )
}

@Composable
internal fun Modifier.glassSimpleStyle(
    style: GlassStyle = GlassStyle.Regular,
    backgroundAlpha: Float = style.backgroundAlpha,
    shape: Shape,
    color: Color = Color.Unspecified,
    borderWidth: Dp = 1.dp,
    blurRadius: Dp = 24.dp,
    showTopEdgeEffects: Boolean = true,
    showBottomEdgeEffects: Boolean = true,
    liquidOverride: Boolean? = null,
): Modifier {
    if (blurRadius < 0.dp) return this
    val isLiquidGlass = liquidOverride ?: LocalSettingsState.current.isLiquidGlassEnabled
    return glassMaterial(
        style = style,
        shape = shape,
        color = color,
        backgroundAlpha = backgroundAlpha,
        borderWidth = borderWidth,
        isLiquid = isLiquidGlass,
        blurRadius = blurRadius,
        showTopEdge = showTopEdgeEffects,
        showBottomEdge = showBottomEdgeEffects,
    )
}

@Composable
internal fun Modifier.glassControlStyle(
    style: GlassStyle = GlassStyle.Regular,
    backgroundAlpha: Float = (style.backgroundAlpha + 0.08f).coerceAtMost(1f),
    shape: Shape,
    color: Color = Color.Unspecified,
    borderWidth: Dp = 0.9.dp,
    enabled: Boolean = true,
    showTopEdge: Boolean = true,
    showInnerHighlight: Boolean = false,
): Modifier {
    return glassMaterial(
        style = style,
        shape = shape,
        color = color,
        backgroundAlpha = backgroundAlpha,
        borderWidth = if (showInnerHighlight) borderWidth.coerceAtLeast(1.1.dp) else borderWidth,
        isLiquid = LocalSettingsState.current.isLiquidGlassEnabled,
        blurRadius = 16.dp,
        isControl = true,
        enabled = enabled,
        showTopEdge = showTopEdge,
        showBottomEdge = true,
    )
}

/**
 * 玻璃关闭时的平涂底面。只用原来的容器色覆盖率，不跟开着时的白霜走；
 * 全局「卡片柔和阴影」在此路径同样生效。
 */
@Composable
internal fun Modifier.glassFlatSurface(
    shape: Shape,
    color: Color = Color.Unspecified,
    style: GlassStyle = GlassStyle.Regular,
    backgroundAlpha: Float = style.backgroundAlpha,
    isControl: Boolean = false,
    enabled: Boolean = true,
    contour: Boolean = true,
): Modifier {
    if (style == GlassStyle.Transparent || color == Color.Transparent) {
        return clip(shape).background(Color.Transparent, shape)
    }
    return flatAmbientShadow(
        shape = shape,
        isControl = isControl,
        enabled = enabled,
        contour = contour,
    ).clip(shape).background(
        color = flatGlassContainerColor(
            color = color,
            style = style,
            backgroundAlpha = backgroundAlpha,
            isControl = isControl,
        ),
        shape = shape,
    )
}

/**
 * 平涂底色的**颜色**版本 —— 给那些把颜色交给 M3 组件(Button/Chip/IconButton 的
 * `containerColor`)的降级分支复用,语义与 [glassFlatSurface] 完全一致:
 * 容器色按 GlassStyle 覆盖率压成一个颜色,不含模糊、高光与描边。
 * 不复用开玻璃时的白霜,否则关掉玻璃卡片也会被洗白。
 */
@Composable
internal fun flatGlassContainerColor(
    color: Color = Color.Unspecified,
    style: GlassStyle = GlassStyle.Regular,
    backgroundAlpha: Float = style.backgroundAlpha,
    isControl: Boolean = false,
): Color {
    // 透明 = 不画底(调用方用 Color.Transparent 表示"这个控件不要背景")。
    // 必须原样放行:blendARGB 会把透明当成黑色参与混色,洗出一块灰底。
    if (color == Color.Transparent) return Color.Transparent
    if (style == GlassStyle.Transparent) return Color.Transparent
    val settingsState = LocalSettingsState.current
    val colorScheme = MaterialTheme.colorScheme
    val glassBaseAlpha = settingsState.glassBaseAlpha.coerceIn(0f, 1f)
    // None = 明确不用玻璃、要一层实底(如分段按钮行的底板),不参与玻璃的覆盖率折算;
    // 未传色时落到默认中性底,避免把 Color.Unspecified 直接交给 background
    if (style == GlassStyle.None) {
        val solidBase = if (color != Color.Unspecified) color else colorScheme.surfaceContainer
        return solidBase.withGlassBaseAlpha(glassBaseAlpha)
    }
    val baseColor = if (color != Color.Unspecified) color else colorScheme.surfaceContainer
    val scaledBackgroundAlpha = (backgroundAlpha * glassBaseAlpha).coerceIn(0f, 1f)
    val isLight = colorScheme.surface.luminance() > 0.5f
    val isTintedSurface = color != Color.Unspecified
    val hasFullWallpaper = (settingsState.isMeshGradientBackgroundEnabled &&
        settingsState.gradientBackgroundStyle != GradientBackgroundStyle.Dusk) ||
        settingsState.customBackgroundImageUri != null
    val surface = colorScheme.surface
    val primaryContainer = colorScheme.primaryContainer
    val scrim = colorScheme.scrim
    return remember(
        baseColor,
        style,
        scaledBackgroundAlpha,
        glassBaseAlpha,
        isLight,
        isTintedSurface,
        hasFullWallpaper,
        isControl,
        surface,
        primaryContainer,
        scrim,
    ) {
        flatContainerCoverage(
            style = style,
            baseColor = baseColor,
            surface = surface,
            primaryContainer = primaryContainer,
            scrim = scrim,
            backgroundAlpha = scaledBackgroundAlpha,
            glassBaseAlpha = glassBaseAlpha,
            isLight = isLight,
            isTintedSurface = isTintedSurface,
            hasFullWallpaper = hasFullWallpaper,
            isControl = isControl,
        )
    }
}

private const val NEUTRAL_PLAIN_DEEPEN = 0.028f
private const val NEUTRAL_PLAIN_TINT_BOOST = 1.22f
private const val NEUTRAL_GLASS_MAX_CHANNEL_SPREAD = 12f

private fun Color.isNearNeutralGlass(): Boolean {
    val spread = (maxOf(red, green, blue) - minOf(red, green, blue)) * 255f
    return spread <= NEUTRAL_GLASS_MAX_CHANNEL_SPREAD
}

/**
 * 关玻璃时的平涂底色：
 * - 浅色有渐变/图片背景时，中性卡片提亮轻融主题色，与三色微染卡片（如「AI 设置」）保持同一清透空气感，不再用黑膜压灰；
 * - 浅色中性控件（未选中开关/滑杆/分段底槽/Chip）比卡片略实一档并带柔和主题色相，嵌入亮卡内部依然清晰；
 * - 浅色纯白底时保留克制分离度，确保无描边卡片边缘依然清晰可辨。
 */
private fun flatContainerCoverage(
    style: GlassStyle,
    baseColor: Color,
    surface: Color,
    primaryContainer: Color,
    scrim: Color,
    backgroundAlpha: Float,
    glassBaseAlpha: Float,
    isLight: Boolean,
    isTintedSurface: Boolean,
    hasFullWallpaper: Boolean,
    isControl: Boolean,
): Color {
    val isLightNeutral = isLight && baseColor.isNearNeutralGlass()
    val isDarkNeutral = !isLight && baseColor.isNearNeutralGlass()
    if (isLightNeutral && hasFullWallpaper) {
        if (isControl) {
            val controlFill = baseColor.blend(primaryContainer, 0.24f)
            val fillAlpha = (backgroundAlpha * 0.42f).coerceAtMost(1f)
            val tintAlpha = ((style.tintAlpha * 1.45f).coerceAtMost(0.42f) * glassBaseAlpha).coerceIn(0f, 1f)
            return controlFill.copy(alpha = tintAlpha).compositeOver(controlFill.copy(alpha = fillAlpha))
        }
        // 浅色壁纸上的中性卡片：纯白高光轻提亮 + 柔和主题微融，齐平「AI 设置」的清透亮感
        val airyCard = baseColor.blend(surface, 0.44f).blend(primaryContainer, 0.14f)
        val whiteMist = surface.copy(alpha = (0.34f * glassBaseAlpha).coerceIn(0f, 0.42f))
        val tintAlpha = ((style.tintAlpha * 1.25f).coerceAtMost(0.36f) * glassBaseAlpha).coerceIn(0f, 1f)
        return airyCard.copy(alpha = tintAlpha).compositeOver(whiteMist)
    }
    if (isDarkNeutral) {
        // 深色 M3 surfaceContainer 仅 Tone 12，薄叠加到 Tone 6 黑底上几乎不可见；
        // 卡片提亮到与三色卡（Tone 26）齐平，控件再高一阶以在深色卡内部清晰可辨。
        val lifted = if (isControl) {
            baseColor.blend(primaryContainer, 0.34f).blend(Color.White, 0.18f)
        } else {
            baseColor.blend(primaryContainer, 0.38f).blend(Color.White, 0.10f)
        }
        val fillAlpha = (backgroundAlpha * if (isControl) 0.56f else 0.48f).coerceAtMost(1f)
        val tintAlpha = ((style.tintAlpha * if (isControl) 1.75f else 1.56f)
            .coerceAtMost(if (isControl) 0.48f else 0.44f) * glassBaseAlpha).coerceIn(0f, 1f)
        return lifted.copy(alpha = tintAlpha).compositeOver(lifted.copy(alpha = fillAlpha))
    }
    val neutralPlainFill = if (isLightNeutral) {
        baseColor.blend(scrim, NEUTRAL_PLAIN_DEEPEN)
    } else {
        null
    }
    val flattenedBase = if (isTintedSurface) {
        neutralPlainFill ?: baseColor.blend(surface, if (isLight) 0.08f else 0.06f)
    } else {
        neutralPlainFill ?: baseColor.blend(surface, if (isLight) 0.26f else 0.20f)
    }
    val accent = if (isTintedSurface) {
        neutralPlainFill?.blend(primaryContainer, 0.16f)
            ?: baseColor.blend(primaryContainer, if (isLight) 0.16f else 0.10f)
    } else {
        neutralPlainFill?.blend(primaryContainer, 0.20f)
            ?: baseColor
                .blend(primaryContainer, if (isLight) 0.22f else 0.16f)
    }
    val fillColor = flattenedBase.copy(
        alpha = if (isTintedSurface) {
            (backgroundAlpha * 0.36f).coerceAtMost(1f)
        } else {
            (backgroundAlpha * 0.44f).coerceAtMost(1f)
        }
    )
    val tintAlpha = (when {
        isTintedSurface && isLight -> (style.tintAlpha * 1.48f).coerceAtMost(0.44f)
        isTintedSurface -> (style.tintAlpha * 1.54f).coerceAtMost(0.46f)
        isLight -> (style.tintAlpha * 1.05f).coerceAtMost(0.24f)
        else -> (style.tintAlpha * 1.08f).coerceAtMost(0.24f)
    } * glassBaseAlpha * if (neutralPlainFill != null) NEUTRAL_PLAIN_TINT_BOOST else 1f).coerceIn(0f, 1f)
    return accent.copy(alpha = tintAlpha).compositeOver(fillColor)
}

@Composable
private fun Modifier.fallbackGlassBackground(
    shape: Shape,
    color: Color,
    style: GlassStyle,
    contour: Boolean = true,
): Modifier {
    return glassFlatSurface(
        shape = shape,
        color = color,
        style = style,
        contour = contour,
    )
}

@Composable
fun Modifier.glassThin(
    shape: Shape = CircleShape,
    color: Color = Color.Unspecified,
    borderWidth: Dp = 0.9.dp,
    blurRadius: Dp = 16.dp,
): Modifier = glassBackground(
    style = GlassStyle.Thin,
    shape = shape,
    color = color,
    borderWidth = borderWidth,
    blurRadius = blurRadius,
)

@Composable
fun Modifier.glassRegular(
    shape: Shape = AutoCornersShape(OneBoxDesignSystem.mediumRadius),
    color: Color = Color.Unspecified,
    borderWidth: Dp = 0.9.dp,
    blurRadius: Dp = 24.dp,
): Modifier = glassBackground(
    style = GlassStyle.Regular,
    shape = shape,
    color = color,
    borderWidth = borderWidth,
    blurRadius = blurRadius,
)

@Composable
fun Modifier.glassMedium(
    shape: Shape = AutoCornersShape(16.dp),
    color: Color = Color.Unspecified,
    borderWidth: Dp = 0.95.dp,
    blurRadius: Dp = 28.dp,
): Modifier = glassBackground(
    style = GlassStyle.Medium,
    shape = shape,
    color = color,
    borderWidth = borderWidth,
    blurRadius = blurRadius,
)

@Composable
fun Modifier.glassThick(
    shape: Shape = AutoCornersShape(16.dp),
    color: Color = Color.Unspecified,
    borderWidth: Dp = 0.9.dp,
    blurRadius: Dp = 32.dp,
): Modifier = glassBackground(
    style = GlassStyle.Thick,
    shape = shape,
    color = color,
    borderWidth = borderWidth,
    blurRadius = blurRadius,
)

@Composable
fun Modifier.glassDense(
    shape: Shape = AutoCornersShape(16.dp),
    color: Color = Color.Unspecified,
    borderWidth: Dp = 1.dp,
    blurRadius: Dp = 32.dp,
): Modifier = glassBackground(
    style = GlassStyle.Dense,
    shape = shape,
    color = color,
    borderWidth = borderWidth,
    blurRadius = blurRadius,
)

@Composable
fun Modifier.glassTextField(
    style: GlassStyle = GlassStyle.Thin,
    shape: Shape = AutoCornersShape(percent = 50),
    color: Color = Color.Unspecified,
    borderWidth: Dp = 0.9.dp,
): Modifier {
    val settingsState = LocalSettingsState.current
    if (!settingsState.isGlassAlphaEnabled) {
        return fallbackGlassBackground(
            shape = shape,
            color = if (color != Color.Unspecified) color else MaterialTheme.colorScheme.surfaceContainer,
            style = style,
        )
    }

    return glassSimpleStyle(
        style = style,
        shape = shape,
        color = color,
        borderWidth = borderWidth,
    )
}

/**
 * Uniform translucent fill for lazy-list card segments, with highlights only on the outer contour.
 * Uses the glass palette and opacity settings without per-item reflections or depth gradients.
 */
@Composable
fun Modifier.flatGlassCardSegment(
    segment: GlassCardSegment,
    shape: Shape = segment.toShape(),
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    style: GlassStyle = GlassStyle.Thick,
    borderWidth: Dp = 0.7.dp,
): Modifier {
    val hasTop = segment == GlassCardSegment.Top || segment == GlassCardSegment.Solo
    val hasBottom = segment == GlassCardSegment.Bottom || segment == GlassCardSegment.Solo
    if (!LocalSettingsState.current.isGlassAlphaEnabled || style == GlassStyle.None ||
        style == GlassStyle.Transparent || color == Color.Transparent
    ) {
        return fallbackGlassBackground(
            shape = shape,
            color = color,
            style = style,
            contour = hasTop && hasBottom,
        )
    }
    return glassMaterial(
        style = style,
        shape = shape,
        color = color,
        backgroundAlpha = style.backgroundAlpha,
        borderWidth = if (hasTop && hasBottom) borderWidth else 0.dp,
        isLiquid = LocalSettingsState.current.isLiquidGlassEnabled,
        showTopEdge = hasTop,
        showBottomEdge = hasBottom,
    )
}

@Composable
fun Modifier.glassCardSegment(
    segment: GlassCardSegment,
    style: GlassStyle = GlassStyle.Thick,
    shape: Shape? = null,
    color: Color = Color.Unspecified,
    borderWidth: Dp = 0.9.dp,
    blurRadius: Dp = 24.dp,
): Modifier {
    val settingsState = LocalSettingsState.current
    val resolvedBorderWidth = when (segment) {
        GlassCardSegment.Solo -> borderWidth
        else -> 0.dp
    }
    val resolvedShape = shape ?: segment.toShape()
    val showTopEdgeEffects = segment == GlassCardSegment.Top || segment == GlassCardSegment.Solo
    val showBottomEdgeEffects =
        segment == GlassCardSegment.Bottom || segment == GlassCardSegment.Solo

    if (!settingsState.isGlassAlphaEnabled) {
        return fallbackGlassBackground(
            shape = resolvedShape,
            color = color,
            style = style,
            contour = showTopEdgeEffects && showBottomEdgeEffects,
        )
    }

    return glassSimpleStyle(
        style = style,
        shape = resolvedShape,
        color = color,
        borderWidth = resolvedBorderWidth,
        blurRadius = blurRadius,
        showTopEdgeEffects = showTopEdgeEffects,
        showBottomEdgeEffects = showBottomEdgeEffects,
    )
}
