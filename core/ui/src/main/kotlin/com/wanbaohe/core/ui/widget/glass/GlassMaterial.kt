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

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.effect
import com.kyant.backdrop.effects.lens
import com.t8rin.imagetoolbox.core.settings.domain.model.GradientBackgroundStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import kotlin.math.abs

internal val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

private fun Color.chroma(): Float {
    if (this == Color.Unspecified || this == Color.Transparent) return 0f
    return maxOf(red, green, blue) - minOf(red, green, blue)
}

/** 浅色禁用态控件共用的微沉底色相：onSurface 轻融 surfaceTint，对齐 M3 禁用态。 */
internal fun neutralControlTint(onSurface: Color, surfaceTint: Color): Color =
    lerp(onSurface, surfaceTint, 0.28f)

/**
 * 浅色中性控件（未选中轨道/分段底槽/未选中 Chip/输入框静息底）的清透柔和底色：
 * 以 `surfaceContainer` 融入已过护栏的 `primaryContainer` 带来主题空气感微光，
 * 仅借极轻 6% `onSurface` 与外层白霜卡片拉开清晰层次，彻底摆脱黑灰发闷。
 */
internal fun softNeutralControlTint(
    surfaceContainer: Color,
    primaryContainer: Color,
    onSurface: Color,
): Color = lerp(lerp(surfaceContainer, primaryContainer, 0.26f), onSurface, 0.06f)

/**
 * 有色容器上的字是按实色配对的：底亮则字深，底暗则字浅。
 * 玻璃把实色摊到明暗相反的壁纸上时，底会翻面，字就糊进底里。
 * 中性卡片不走这里，仍按原来的薄覆盖。
 */
private fun chromaticContrastAlpha(
    hueRoom: Float,
    colorLum: Float,
    tintAlpha: Float,
    frostAlpha: Float,
    isLight: Boolean,
): Float {
    if (hueRoom >= 0.15f) return tintAlpha
    val backdropLum = if (isLight) 0.94f else 0.05f
    val frostLum = if (isLight) 1f else 0f
    val under = frostAlpha * frostLum + (1f - frostAlpha) * backdropLum
    if (abs(colorLum - under) < 0.22f) return tintAlpha
    // WCAG 暗/亮字分界在相对亮度 ≈ 0.179 (HCT Tone ≈ 50)；之前误用 0.5f (Tone ≈ 76)，
    // 会把 Spec2025 中等明度容器 (Tone 58–70, lum 0.25–0.45, 上方本是深字) 误判成白字深底，
    // 强行把 tintAlpha 顶到 0.92 变成扎眼实色块。
    val inkIsDark = colorLum >= 0.22f
    val floor = if (inkIsDark) 0.68f else 0.24f
    val shown = tintAlpha * colorLum + (1f - tintAlpha) * under
    val readable = if (inkIsDark) shown >= floor else shown <= floor
    if (readable) return tintAlpha
    val denom = colorLum - under
    if (abs(denom) < 0.08f) return tintAlpha
    return ((floor - under) / denom).coerceIn(tintAlpha, 0.92f)
}

private fun styleWeight(style: GlassStyle): Float = when (style) {
    GlassStyle.Thin -> 0.78f
    GlassStyle.Regular -> 1f
    GlassStyle.Medium -> 1.16f
    GlassStyle.Thick -> 1.34f
    GlassStyle.Dense -> 1.52f
    else -> 1f
}

@Immutable
internal data class GlassVeil(
    val scrim: Color,
    val frost: Color,
    val tint: Color,
    val rimWidth: Dp,
    val rimTopLeft: Color,
    val rimMid: Color,
    val rimBottomRight: Color,
    val ambientShadow: Color,
)

@Composable
internal fun glassVeil(
    color: Color,
    style: GlassStyle,
    backgroundAlpha: Float,
    isLiquid: Boolean,
    isControl: Boolean,
    enabled: Boolean,
    contour: Boolean,
    borderWidth: Dp,
): GlassVeil {
    val settings = LocalSettingsState.current
    val scheme = MaterialTheme.colorScheme
    val glassBaseAlpha = settings.glassBaseAlpha.coerceIn(0f, 1f)
    val hasBackdrop = settings.isMeshGradientBackgroundEnabled ||
        settings.customBackgroundImageUri != null
    // 「暮色山岚」只在顶栏区绘制山景，下方卡片区仍为纯净 surface；
    // 若按满屏彩色壁纸叠加高白霜，浅色玻璃卡片会在白底上被洗淡发隐。
    val hasFullWallpaper = (settings.isMeshGradientBackgroundEnabled &&
        settings.gradientBackgroundStyle != GradientBackgroundStyle.Dusk) ||
        settings.customBackgroundImageUri != null
    val drawCardShadows = settings.drawContainerShadows
    val borderSetting = settings.glassBorderAlpha.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.2f
    val surface = scheme.surface
    val onSurface = scheme.onSurface
    val surfaceContainer = scheme.surfaceContainer
    val surfaceTint = scheme.surfaceTint
    val scrimColor = scheme.scrim
    val primaryContainer = scheme.primaryContainer
    return remember(
        color,
        style,
        backgroundAlpha,
        isLiquid,
        isControl,
        enabled,
        contour,
        borderWidth,
        glassBaseAlpha,
        hasBackdrop,
        hasFullWallpaper,
        drawCardShadows,
        borderSetting,
        surface,
        onSurface,
        surfaceContainer,
        surfaceTint,
        scrimColor,
        primaryContainer,
    ) {
        val isLight = surface.luminance() > 0.5f
        val rimStrength = when {
            !enabled -> 0.4f
            !contour -> 0f
            borderSetting <= 0f && hasBackdrop -> 0f
            hasBackdrop -> borderSetting
            else -> 0.45f
        }.coerceIn(0f, 1f)
        val coverage = (backgroundAlpha / style.backgroundAlpha.coerceAtLeast(0.04f)).coerceIn(0.65f, 1.35f)
        val weight = styleWeight(style) * glassBaseAlpha * coverage * (if (isControl) 1.05f else 1f) *
            (if (enabled) 1f else 0.65f)
        val liquidScale = if (isLiquid) 0.84f else 1f
        val hasWallpaper = hasFullWallpaper
        val plain = !hasWallpaper
        val base = if (color == Color.Unspecified) surfaceContainer else color
        val hueRoom = ((0.10f - base.chroma()) / 0.10f).coerceIn(0f, 1f)
        val lift = abs(base.luminance() - surface.luminance())
        val step = if (hueRoom < 0.15f) {
            0f
        } else {
            (lift * if (isLight) 2.2f else 10f).coerceIn(0f, 1f)
        }
        val hueBase = when {
            isControl -> if (hasWallpaper) 0.16f else 0.10f
            isLight && hasWallpaper -> 0.24f
            isLight -> 0.14f
            hasWallpaper -> 0.18f
            else -> 0.10f
        }
        val hueMix = (hueRoom * hueBase * (1f + step * 0.35f)).coerceIn(0f, 0.28f)
        // 用已过 HCT 护栏的 primaryContainer（浅色亮柔、深色沉稳）融合主题色相，
        // 避免混入浅色 Tone 40 的暗色 surfaceTint 导致中性卡片发灰发闷。
        val hued = if (hueMix > 0.004f) lerp(base, primaryContainer, hueMix) else base
        val isDarkNeutralSurface = !isLight && hueRoom > 0.35f
        val separated = when {
            isDarkNeutralSurface && !isControl ->
                lerp(lerp(hued, primaryContainer, 0.32f), Color.White, 0.08f)
            step < 0.008f -> hued
            isLight && hasWallpaper -> hued
            isLight -> lerp(hued, scrimColor, (step * 0.08f).coerceAtMost(0.015f))
            else -> lerp(hued, primaryContainer, (step * 0.24f).coerceAtMost(0.08f))
        }
        // 卡片继承调用方传入的 M3 容器色；浅色壁纸模式下提高白霜占比让卡片清透提亮、贴近空气感微染卡片，
        // 纯色白底模式保持克制白霜并适度提高容器覆盖率以留出清晰层次差。
        // 浅色中性控件（未选中轨道/分段底槽/Chip）改用清透白霜 + 主题微融柔和底，告别黑灰发闷；
        // 禁用态控件严格对齐 M3 规范（onSurface @ 12%）。
        val isDisabledControl = isControl && !enabled
        val isNeutralControl = isControl && hueRoom > 0.35f
        val frostStrength = when {
            isDisabledControl && isLight -> 0f
            isDisabledControl -> 0.04f
            isNeutralControl && isLight -> if (hasWallpaper) 0.24f else 0.06f
            isNeutralControl -> if (hasWallpaper) 0.16f else 0.14f
            isControl && isLight -> 0.18f
            isControl -> 0.04f
            isLight && hasWallpaper -> if (hueRoom > 0.35f) 0.40f else 0.26f
            isLight && plain -> 0.06f
            hasWallpaper -> if (hueRoom > 0.35f) 0.16f else 0.14f
            else -> if (hueRoom > 0.35f) 0.14f else 0.12f
        }
        val frostAlpha = (frostStrength * weight * liquidScale).coerceIn(
            0f,
            when {
                isDisabledControl && isLight -> 0f
                isDisabledControl -> 0.06f
                isNeutralControl && isLight -> if (hasWallpaper) 0.30f else 0.10f
                isNeutralControl -> 0.20f
                isControl && isLight -> 0.22f
                isControl -> 0.08f
                isLight && hasWallpaper -> 0.46f
                isLight -> 0.12f
                hasWallpaper -> 0.26f
                else -> 0.22f
            },
        )
        val tintStrength = when {
            isDisabledControl -> 0.12f
            isNeutralControl && isLight && hasWallpaper -> 0.36f
            isNeutralControl && isLight -> 0.54f
            isNeutralControl && hasWallpaper -> 0.34f
            isNeutralControl -> 0.32f
            isControl && isLight && plain -> 0.58f
            isControl && isLight -> 0.58f
            isControl && plain -> 0.46f
            isControl -> 0.48f
            isLight && hasWallpaper -> if (hueRoom > 0.35f) 0.24f else 0.48f
            isLight && plain -> if (hueRoom > 0.35f) 0.64f else 0.56f
            hasWallpaper -> if (hueRoom > 0.35f) 0.46f else 0.40f
            else -> if (hueRoom > 0.35f) 0.42f else 0.36f
        }
        val tintColorBase = when {
            isDisabledControl && isLight -> neutralControlTint(onSurface, surfaceTint)
            isDisabledControl -> onSurface
            isNeutralControl && isLight -> softNeutralControlTint(
                surfaceContainer = surfaceContainer,
                primaryContainer = primaryContainer,
                onSurface = onSurface,
            )
            isNeutralControl -> lerp(lerp(separated, primaryContainer, 0.30f), Color.White, 0.14f)
            else -> separated
        }
        val rawTintAlpha = if (isDisabledControl) {
            (0.12f * glassBaseAlpha.coerceAtLeast(0.75f)).coerceIn(0.09f, 0.12f)
        } else {
            (tintStrength * weight * liquidScale).coerceIn(
                if (isNeutralControl && isLight) (if (hasWallpaper) 0.20f else 0.36f) else 0f,
                when {
                    isNeutralControl && isLight -> if (hasWallpaper) 0.52f else 0.68f
                    isNeutralControl -> 0.34f
                    isControl && isLight -> 0.70f
                    isControl -> 0.60f
                    isLight && hasWallpaper -> 0.62f
                    isLight -> 0.76f
                    hasWallpaper -> 0.54f
                    else -> 0.46f
                },
            )
        }
        val tintAlpha = if (isDisabledControl || (isNeutralControl && isLight)) {
            rawTintAlpha
        } else {
            chromaticContrastAlpha(
                hueRoom = hueRoom,
                colorLum = tintColorBase.luminance(),
                tintAlpha = rawTintAlpha,
                frostAlpha = frostAlpha,
                isLight = isLight,
            )
        }
        // 定向镜面高光：浅色中性控件回归洁净微光白边（不再画暗灰边），仅禁用态保留克制轮廓。
        val rimBase = when {
            isDisabledControl && isLight -> lerp(onSurface, surfaceTint, 0.30f)
            isNeutralControl && isLight -> lerp(Color.White, primaryContainer, 0.12f)
            isLight -> lerp(Color.White, primaryContainer, 0.08f)
            else -> lerp(Color.White, primaryContainer, 0.16f)
        }
        val controlRimScale = when {
            isDisabledControl && isLight -> 0.18f
            isNeutralControl && isLight -> 0.72f
            else -> 1f
        }
        val rimTopLeft = rimBase.copy(
            alpha = (if (isLight) 0.96f else 0.40f) * rimStrength * controlRimScale,
        )
        val rimMid = rimBase.copy(
            alpha = (if (isLight) 0.32f else 0.12f) * rimStrength * controlRimScale,
        )
        val rimBottomRight = rimBase.copy(
            alpha = (if (isLight) 0.56f else 0.20f) * rimStrength * controlRimScale,
        )
        // Deslopify 光学有色柔和投影：浅色提升主题色相融合度（0.42f）并略降不透明度，
        // 彻底告别发灰发脏的黑色单层投影，呈现通透瓷器感浮起层次。
        val ambientShadow = if (drawCardShadows && contour && enabled) {
            val alpha = when {
                isLight && isControl -> 0.10f
                isLight -> 0.13f
                isControl -> 0.16f
                else -> 0.20f
            }
            lerp(scrimColor, surfaceTint, if (isLight) 0.42f else 0.10f).copy(alpha = alpha)
        } else {
            Color.Transparent
        }
        // 浅色用纯净白霜，深色改用融入主色调的微光白霜（不再盖黑膜）
        val frostBase = if (isLight) {
            Color.White
        } else {
            lerp(Color.White, primaryContainer, 0.16f)
        }
        val frost = frostBase.copy(alpha = frostAlpha)
        val scrimAlpha = when {
            !isLiquid -> 0f
            !enabled -> 0.03f
            isLight -> 0.04f
            else -> 0.08f
        } * glassBaseAlpha
        GlassVeil(
            scrim = (if (isLight) Color.White else Color.Black).copy(alpha = scrimAlpha),
            frost = frost,
            tint = if (tintAlpha > 0f) tintColorBase.copy(alpha = tintAlpha) else Color.Transparent,
            rimWidth = when {
                borderWidth <= 0.dp || rimStrength <= 0f -> 0.dp
                else -> borderWidth.coerceAtLeast(1.dp).coerceAtMost(1.35.dp)
            },
            rimTopLeft = rimTopLeft,
            rimMid = rimMid,
            rimBottomRight = rimBottomRight,
            ambientShadow = ambientShadow,
        )
    }
}

/**
 * 平涂底面（关闭玻璃或 GlassStyle.None）共用的柔和环境投影颜色，
 * 让「卡片柔和阴影」在开启或关闭玻璃时都能生效。
 */
@Composable
internal fun flatAmbientShadowColor(
    isControl: Boolean = false,
    enabled: Boolean = true,
    contour: Boolean = true,
): Color {
    val settings = LocalSettingsState.current
    if (!settings.drawContainerShadows || !contour || !enabled) return Color.Transparent
    val scheme = MaterialTheme.colorScheme
    val surface = scheme.surface
    val scrimColor = scheme.scrim
    val surfaceTint = scheme.surfaceTint
    return remember(isControl, surface, scrimColor, surfaceTint) {
        val isLight = surface.luminance() > 0.5f
        val alpha = when {
            isLight && isControl -> 0.10f
            isLight -> 0.12f
            isControl -> 0.16f
            else -> 0.20f
        }
        lerp(scrimColor, surfaceTint, if (isLight) 0.42f else 0.10f).copy(alpha = alpha)
    }
}

@Composable
internal fun Modifier.flatAmbientShadow(
    shape: Shape,
    isControl: Boolean = false,
    enabled: Boolean = true,
    contour: Boolean = true,
): Modifier {
    val shadowColor = flatAmbientShadowColor(
        isControl = isControl,
        enabled = enabled,
        contour = contour,
    )
    return ambientShadow(shape, shadowColor)
}

@Composable
internal fun Modifier.glassMaterial(
    style: GlassStyle,
    shape: Shape,
    color: Color,
    backgroundAlpha: Float,
    borderWidth: Dp,
    isLiquid: Boolean,
    blurRadius: Dp = 24.dp,
    isControl: Boolean = false,
    enabled: Boolean = true,
    showTopEdge: Boolean = true,
    showBottomEdge: Boolean = true,
): Modifier {
    if (style == GlassStyle.Transparent || color == Color.Transparent) {
        return clip(shape)
    }
    val contour = showTopEdge && showBottomEdge
    if (style == GlassStyle.None) {
        val solid = if (color != Color.Unspecified) color else MaterialTheme.colorScheme.surfaceContainer
        // 阴影在裁切外面。调用方如果再在这一层之外 clip，柔影还是会被切掉。
        return flatAmbientShadow(
            shape = shape,
            isControl = isControl,
            enabled = enabled,
            contour = contour,
        ).clip(shape).background(solid, shape)
    }
    // 关玻璃：只铺平涂底，不画高光边；卡片柔和阴影仍随全局开关生效。
    val settings = LocalSettingsState.current
    if (!settings.isGlassAlphaEnabled) {
        return glassFlatSurface(
            shape = shape,
            color = color,
            style = style,
            backgroundAlpha = backgroundAlpha,
            isControl = isControl,
            enabled = enabled,
            contour = contour,
        )
    }
    val isLiquidEnabled = isLiquid && settings.isLiquidGlassEnabled
    val veil = glassVeil(
        color = color,
        style = style,
        backgroundAlpha = backgroundAlpha,
        isLiquid = isLiquidEnabled,
        isControl = isControl,
        enabled = enabled,
        contour = contour,
        borderWidth = borderWidth,
    )
    val backdrop = LocalGlassBackdrop.current
    val shadowed = ambientShadow(shape, veil.ambientShadow)
    if (isLiquidEnabled && blurRadius > 0.dp && backdrop != null) {
        return shadowed
            .liquidGlassBackdrop(
                backdrop = backdrop,
                shape = shape,
                blurRadius = blurRadius,
            )
            .veilGlass(shape = shape, veil = veil, clipToShape = false)
    }
    return shadowed.veilGlass(shape, veil.copy(scrim = Color.Transparent))
}

@Composable
private fun Modifier.liquidGlassBackdrop(
    backdrop: LayerBackdrop,
    shape: Shape,
    blurRadius: Dp,
): Modifier {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val blurRadiusSpec = remember(blurRadius) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            BlurRadiusSpec.radialGradient(
                startRadius = blurRadius * 0.45f,
                endRadius = blurRadius * 0.55f,
            )
        } else {
            BlurRadiusSpec.uniform(blurRadius * 0.5f)
        }
    }
    return drawPlainBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            if (size != Size.Unspecified && size.minDimension > 0f) {
                // 液态玻璃光学：浅色微提亮+微提饱和让穿过镜片的光感更晶莹，避免发灰发闷
                colorControls(
                    brightness = if (isLight) 0.04f else -0.02f,
                    contrast = 1.02f,
                    saturation = if (isLight) 1.08f else 1.04f,
                )
                effect(
                    blurRadiusSpec.createRenderEffect(
                        size = size,
                        density = this,
                    )
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    shape is CornerBasedShape
                ) {
                    val refractionHeight = 6.dp.toPx().coerceAtMost(size.minDimension / 4f)
                    val refractionAmount = 12.dp.toPx().coerceAtMost(size.minDimension / 2f)
                    if (refractionHeight > 0f && refractionAmount > 0f) {
                        lens(
                            refractionHeight = refractionHeight,
                            refractionAmount = refractionAmount,
                            depthEffect = true,
                            chromaticAberration = false,
                        )
                    }
                }
            }
        },
    )
}

/**
 * Deslopify 三层光学景深（极细冷色发丝轮廓 + 近距接触影 + 深层柔散环境光），
 * 全部画在形状外侧（ClipOp.Difference）且缓存在 drawWithCache 中，半透明玻璃内部零发灰。
 * 发丝级细条（短边 < 16dp）不画，避免分割线变成一圈光晕。
 */
private fun Modifier.ambientShadow(
    shape: Shape,
    shadowColor: Color,
): Modifier {
    if (shadowColor.alpha <= 0f) return this
    return drawWithCache {
        val minSide = size.minDimension.toDp()
        if (minSide < 16.dp) {
            return@drawWithCache onDrawBehind {}
        }
        val contactBlurPx: Float
        val contactOffsetYPx: Float
        val ambientBlurPx: Float
        val ambientOffsetYPx: Float
        val alphaScale: Float
        when {
            minSide >= 72.dp -> {
                contactBlurPx = 2.5.dp.toPx()
                contactOffsetYPx = 1.dp.toPx()
                ambientBlurPx = 16.dp.toPx()
                ambientOffsetYPx = 6.dp.toPx()
                alphaScale = 1f
            }
            minSide >= 40.dp -> {
                contactBlurPx = 2.dp.toPx()
                contactOffsetYPx = 0.8.dp.toPx()
                ambientBlurPx = 10.dp.toPx()
                ambientOffsetYPx = 3.dp.toPx()
                alphaScale = 0.86f
            }
            else -> {
                contactBlurPx = 1.5.dp.toPx()
                contactOffsetYPx = 0.5.dp.toPx()
                ambientBlurPx = 7.dp.toPx()
                ambientOffsetYPx = 2.dp.toPx()
                alphaScale = 0.72f
            }
        }
        val outline = shape.createOutline(size, layoutDirection, this)
        val cardPath = Path().apply { addOutline(outline) }
        val baseAlpha = shadowColor.alpha * alphaScale
        val contactPaint = Paint().apply {
            nativePaint.apply {
                isAntiAlias = true
                color = shadowColor.copy(alpha = (baseAlpha * 0.42f).coerceIn(0f, 1f)).toArgb()
                maskFilter = BlurMaskFilter(contactBlurPx, BlurMaskFilter.Blur.NORMAL)
            }
        }
        val ambientPaint = Paint().apply {
            nativePaint.apply {
                isAntiAlias = true
                color = shadowColor.copy(alpha = (baseAlpha * 0.68f).coerceIn(0f, 1f)).toArgb()
                maskFilter = BlurMaskFilter(ambientBlurPx, BlurMaskFilter.Blur.NORMAL)
            }
        }
        val hairlineStroke = Stroke(width = 1.dp.toPx())
        val hairlineColor = shadowColor.copy(alpha = (baseAlpha * 0.34f).coerceIn(0f, 0.06f))
        onDrawBehind {
            drawIntoCanvas { canvas ->
                canvas.save()
                // 只画在形状外侧，半透明玻璃内部不会发灰。
                canvas.clipPath(cardPath, ClipOp.Difference)
                canvas.save()
                canvas.translate(0f, ambientOffsetYPx)
                canvas.drawPath(cardPath, ambientPaint)
                canvas.restore()
                canvas.save()
                canvas.translate(0f, contactOffsetYPx)
                canvas.drawPath(cardPath, contactPaint)
                canvas.restore()
                canvas.restore()
            }
            // 极淡冷色外发丝线（等价于 Deslopify 0 0 0 1.6px #0161970a），白底上界定轮廓而不生硬
            drawOutline(outline = outline, color = hairlineColor, style = hairlineStroke)
        }
    }
}

private fun Modifier.veilGlass(
    shape: Shape,
    veil: GlassVeil,
    clipToShape: Boolean = true,
): Modifier {
    return this
        .let { if (clipToShape) it.clip(shape) else it }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val hasRim = veil.rimWidth > 0.dp && veil.rimTopLeft.alpha > 0f
            val rimStrokeWidth = if (hasRim) veil.rimWidth.toPx().coerceAtLeast(1f) else 0f
            val rimInset = rimStrokeWidth / 2f
            val rimOutline = if (hasRim) {
                // 描边往里收半个线宽，整条线都落在裁切里面，避免被切掉一半后发虚。
                val width = (size.width - rimStrokeWidth).coerceAtLeast(1f)
                val height = (size.height - rimStrokeWidth).coerceAtLeast(1f)
                shape.createOutline(Size(width, height), layoutDirection, this)
            } else {
                null
            }
            val rimBrush = if (hasRim) {
                val width = (size.width - rimStrokeWidth).coerceAtLeast(1f)
                val height = (size.height - rimStrokeWidth).coerceAtLeast(1f)
                Brush.linearGradient(
                    0.0f to veil.rimTopLeft,
                    0.38f to veil.rimMid,
                    0.72f to veil.rimMid,
                    1.0f to veil.rimBottomRight,
                    start = Offset.Zero,
                    end = Offset(width, height),
                )
            } else {
                null
            }
            val rimStroke = if (hasRim) Stroke(width = rimStrokeWidth) else null
            // 顶部极细天光内高光（借鉴 Deslopify .circle-core inset 顶部反光），增强物理玻璃纵深感
            val topSpecularBrush = if (hasRim && size.height >= 28.dp.toPx()) {
                val specularHeight = (size.height * 0.16f).coerceAtMost(14.dp.toPx())
                Brush.verticalGradient(
                    0.0f to veil.rimTopLeft.copy(alpha = (veil.rimTopLeft.alpha * 0.24f).coerceAtMost(0.18f)),
                    1.0f to Color.Transparent,
                    startY = 0f,
                    endY = specularHeight,
                )
            } else {
                null
            }

            onDrawWithContent {
                if (veil.scrim.alpha > 0f) drawOutline(outline, veil.scrim)
                if (veil.frost.alpha > 0f) drawOutline(outline, veil.frost)
                if (veil.tint.alpha > 0f) drawOutline(outline, veil.tint)
                if (topSpecularBrush != null) drawOutline(outline, topSpecularBrush)
                drawContent()
                if (rimOutline != null && rimBrush != null && rimStroke != null) {
                    translate(rimInset, rimInset) {
                        drawOutline(
                            outline = rimOutline,
                            brush = rimBrush,
                            style = rimStroke,
                        )
                    }
                }
            }
        }
}

/**
 * 液态玻璃开启时仅记录共享背景，前景组件内容不进入采样层，避免递归模糊文字与图标。
 */
@Composable
internal fun GlassBackdropFrame(
    modifier: Modifier = Modifier,
    backdrop: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val settings = LocalSettingsState.current
    val canRecordBackdrop = settings.isGlassAlphaEnabled &&
        settings.isLiquidGlassEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        LocalView.current.isHardwareAccelerated
    val glassBackdrop = if (canRecordBackdrop) rememberLayerBackdrop() else null
    CompositionLocalProvider(LocalGlassBackdrop provides glassBackdrop) {
        Box(modifier) {
            Box(
                modifier = Modifier.matchParentSize().then(
                    if (glassBackdrop != null) {
                        Modifier.layerBackdrop(glassBackdrop)
                    } else {
                        Modifier
                    }
                ),
                content = backdrop,
            )
            Box(Modifier.matchParentSize(), content = content)
        }
    }
}
