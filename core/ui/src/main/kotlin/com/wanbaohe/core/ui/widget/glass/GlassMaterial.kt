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

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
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
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import kotlin.math.abs

internal val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
// 使用 compositionLocalOf 替代 staticCompositionLocalOf：仅重组实际读取它的节点，
// 避免起滑/停滑时强制整棵列表子树全量重组。
private val LocalGlassScrolling = compositionLocalOf { false }

private fun Color.chroma(): Float {
    if (this == Color.Unspecified || this == Color.Transparent) return 0f
    return maxOf(red, green, blue) - minOf(red, green, blue)
}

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
    val inkIsDark = colorLum >= 0.5f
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
    val rim: Color,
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
    val hasWallpaper = settings.isMeshGradientBackgroundEnabled ||
        settings.customBackgroundImageUri != null
    val borderSetting = settings.glassBorderAlpha.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.2f
    val surface = scheme.surface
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
        hasWallpaper,
        borderSetting,
        surface,
        surfaceContainer,
        surfaceTint,
        scrimColor,
        primaryContainer,
    ) {
        val isLight = surface.luminance() > 0.5f
        val rimStrength = when {
            !enabled -> 0.4f
            !contour -> 0f
            borderSetting <= 0f && hasWallpaper -> 0f
            hasWallpaper -> borderSetting
            else -> 0.45f
        }.coerceIn(0f, 1f)
        val coverage = (backgroundAlpha / style.backgroundAlpha.coerceAtLeast(0.04f)).coerceIn(0.65f, 1.35f)
        val weight = styleWeight(style) * glassBaseAlpha * coverage * (if (isControl) 1.05f else 1f) *
            (if (enabled) 1f else 0.65f)
        val liquidScale = if (isLiquid) 0.82f else 1f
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
            isControl -> if (hasWallpaper) 0.04f else 0.02f
            isLight && hasWallpaper -> 0.12f
            isLight -> 0.05f
            hasWallpaper -> 0.10f
            else -> 0.04f
        }
        val hueMix = (hueRoom * hueBase * (1f + step * 0.35f)).coerceIn(0f, 0.16f)
        val hued = if (hueMix > 0.004f) lerp(base, surfaceTint, hueMix) else base
        val separated = when {
            step < 0.008f -> hued
            isLight -> lerp(hued, scrimColor, (step * 0.12f).coerceAtMost(0.02f))
            else -> lerp(hued, primaryContainer, (step * 0.22f).coerceAtMost(0.06f))
        }
        val frostStrength = when {
            isControl && isLight && plain -> 0.22f
            isControl && isLight -> 0.10f
            isControl && plain -> 0.16f
            isControl -> 0.10f
            isLight && hasWallpaper -> if (hueRoom > 0.35f) 0.12f else 0.08f
            isLight && plain -> 0.16f
            hasWallpaper -> 0.14f
            else -> 0.12f
        }
        val frostAlpha = (frostStrength * weight * liquidScale).coerceIn(
            0f,
            when {
                isControl && isLight -> 0.40f
                isLight && hasWallpaper -> 0.18f
                isLight -> 0.32f
                hasWallpaper -> 0.26f
                else -> 0.22f
            },
        )
        val tintStrength = when {
            isControl && hueRoom > 0.35f && hasWallpaper -> 0.16f
            isControl && hueRoom > 0.35f -> 0.08f
            isControl && isLight && plain -> 0.42f
            isControl && isLight -> 0.36f
            isControl && plain -> 0.32f
            isControl -> 0.28f
            isLight && hasWallpaper -> 0.40f
            isLight && plain -> if (hueRoom > 0.35f) 0.14f else 0.40f
            hasWallpaper -> 0.40f
            else -> 0.36f
        }
        val tintAlpha = chromaticContrastAlpha(
            hueRoom = hueRoom,
            colorLum = separated.luminance(),
            tintAlpha = (tintStrength * weight * liquidScale).coerceIn(
                0f,
                when {
                    isControl && isLight && plain -> 0.58f
                    isControl && isLight -> 0.56f
                    isControl -> 0.42f
                    isLight && hasWallpaper -> 0.54f
                    isLight -> 0.50f
                    hasWallpaper -> 0.54f
                    else -> 0.46f
                },
            ),
            frostAlpha = frostAlpha,
            isLight = isLight,
        )
        val rim = Color.White.copy(alpha = if (isLight) 0.42f else 0.10f)
        val frost = (if (isLight) Color.White else Color.Black).copy(alpha = frostAlpha)
        val scrimAlpha = when {
            !isLiquid -> 0f
            !enabled -> 0.05f
            isLight -> 0.08f
            else -> 0.16f
        } * glassBaseAlpha
        GlassVeil(
            scrim = (if (isLight) Color.White else Color.Black).copy(alpha = scrimAlpha),
            frost = frost,
            tint = if (tintAlpha > 0f) separated.copy(alpha = tintAlpha) else Color.Transparent,
            rimWidth = when {
                borderWidth <= 0.dp || rimStrength <= 0f -> 0.dp
                else -> borderWidth.coerceAtLeast(1.dp).coerceAtMost(1.25.dp)
            },
            rim = rim,
        )
    }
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
    if (style == GlassStyle.None) {
        val solid = if (color != Color.Unspecified) color else MaterialTheme.colorScheme.surfaceContainer
        return clip(shape).background(solid, shape)
    }
    // 关玻璃：只铺平涂底，不画高光边。分段选中条、滑杆、按钮都从这里走。
    val settings = LocalSettingsState.current
    if (!settings.isGlassAlphaEnabled) {
        return glassFlatSurface(
            shape = shape,
            color = color,
            style = style,
            backgroundAlpha = backgroundAlpha,
        )
    }
    val isLiquidEnabled = isLiquid && settings.isLiquidGlassEnabled
    val contour = showTopEdge && showBottomEdge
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
    if (isLiquidEnabled && !LocalGlassScrolling.current && blurRadius > 0.dp && backdrop != null) {
        return liquidGlassBackdrop(
            backdrop = backdrop,
            shape = shape,
            blurRadius = blurRadius,
            veil = veil,
        )
    }
    return veilGlass(shape, veil.copy(scrim = Color.Transparent))
}

@Composable
private fun Modifier.liquidGlassBackdrop(
    backdrop: LayerBackdrop,
    shape: Shape,
    blurRadius: Dp,
    veil: GlassVeil,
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
                colorControls(
                    brightness = if (isLight) 0.02f else -0.04f,
                    contrast = 0.96f,
                    saturation = if (isLight) 0.86f else 0.78f,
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
    ).veilGlass(shape = shape, veil = veil, clipToShape = false)
}

private fun Modifier.veilGlass(
    shape: Shape,
    veil: GlassVeil,
    clipToShape: Boolean = true,
): Modifier = (if (clipToShape) clip(shape) else this).drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    onDrawWithContent {
        if (veil.scrim.alpha > 0f) drawOutline(outline, veil.scrim)
        if (veil.frost.alpha > 0f) drawOutline(outline, veil.frost)
        if (veil.tint.alpha > 0f) drawOutline(outline, veil.tint)
        drawContent()
        drawGlassRim(shape, veil)
    }
}

private fun DrawScope.drawGlassRim(shape: Shape, veil: GlassVeil) {
    if (veil.rimWidth <= 0.dp || veil.rim.alpha <= 0f) return
    // 描边往里收半个线宽，整条线都落在裁切里面，避免被切掉一半后发虚。
    val stroke = veil.rimWidth.toPx().coerceAtLeast(1f)
    val inset = stroke / 2f
    val width = (size.width - stroke).coerceAtLeast(1f)
    val height = (size.height - stroke).coerceAtLeast(1f)
    val outline = shape.createOutline(Size(width, height), layoutDirection, this)
    translate(inset, inset) {
        drawOutline(
            outline = outline,
            color = veil.rim,
            style = Stroke(width = stroke),
        )
    }
}

/** 滚动期间将子树液态玻璃降级为透明材质，停止后恢复背景模糊与折射。 */
@Composable
fun GlassScrollEffectScope(
    isScrolling: Boolean,
    content: @Composable () -> Unit,
) {
    val settings = LocalSettingsState.current
    if (!settings.isGlassAlphaEnabled || !settings.isLiquidGlassEnabled) {
        content()
        return
    }
    val isParentScrolling = LocalGlassScrolling.current
    CompositionLocalProvider(
        LocalGlassScrolling provides (isParentScrolling || isScrolling),
        content = content,
    )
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
