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
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.graphics.drawscope.DrawScope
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
    val hasWallpaper = settings.isMeshGradientBackgroundEnabled ||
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
        hasWallpaper,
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
            borderSetting <= 0f && hasWallpaper -> 0f
            hasWallpaper -> borderSetting
            else -> 0.45f
        }.coerceIn(0f, 1f)
        val coverage = (backgroundAlpha / style.backgroundAlpha.coerceAtLeast(0.04f)).coerceIn(0.65f, 1.35f)
        val weight = styleWeight(style) * glassBaseAlpha * coverage * (if (isControl) 1.05f else 1f) *
            (if (enabled) 1f else 0.65f)
        val liquidScale = if (isLiquid) 0.84f else 1f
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
            isControl -> if (hasWallpaper) 0.05f else 0.03f
            isLight && hasWallpaper -> 0.10f
            isLight -> 0.05f
            hasWallpaper -> 0.12f
            else -> 0.06f
        }
        val hueMix = (hueRoom * hueBase * (1f + step * 0.35f)).coerceIn(0f, 0.16f)
        val hued = if (hueMix > 0.004f) lerp(base, surfaceTint, hueMix) else base
        val separated = when {
            step < 0.008f -> hued
            isLight -> lerp(hued, scrimColor, (step * 0.12f).coerceAtMost(0.02f))
            else -> lerp(hued, primaryContainer, (step * 0.24f).coerceAtMost(0.08f))
        }
        // 统一四层光学色阶模型（L0 画布 / L1 中性卡片 / L2 卡片内中性控件 / L3 彩色或选中态）：
        // - 浅色 L1 卡片：向上提亮为清透白霜，配合 L0 84%–87% 柔雾画布自然浮起；
        // - 浅色 L2 中性控件：不叠白霜，改用低透明 onSurface+surfaceTint 微沉底，彻底解决白卡内白胶囊顺色；
        // - 深色 L1/L2：摒弃沉闷黑霜，改用极薄微光白霜逐级提亮（L0 < L1 < L2 < L3），深色同样通透立体；
        // - L3 彩色/选中态：压低白霜并提升染色占比，保证跨主题色彩鲜活且文字高对比。
        val isNeutralCard = !isControl && hueRoom > 0.35f
        val isNeutralControl = isControl && hueRoom > 0.35f
        val frostStrength = when {
            isNeutralControl && isLight -> 0f
            isNeutralControl -> if (hasWallpaper) 0.11f else 0.09f
            isControl && isLight -> 0.18f
            isControl -> 0.04f
            // 浅色中性卡与彩色卡都先铺一层清透白霜托底，隔绝背景透色，让前景卡片干净亮起。
            isLight && hasWallpaper && isNeutralCard -> 0.78f
            isLight && hasWallpaper -> 0.56f
            isLight && plain && isNeutralCard -> 0.42f
            isLight && plain -> 0.24f
            isNeutralCard && hasWallpaper -> 0.10f
            isNeutralCard -> 0.08f
            else -> 0.04f
        }
        val frostAlpha = (frostStrength * weight * liquidScale).coerceIn(
            0f,
            when {
                isNeutralControl && isLight -> 0f
                isNeutralControl -> 0.14f
                isControl && isLight -> 0.22f
                isControl -> 0.08f
                isLight && hasWallpaper && isNeutralCard -> 0.84f
                isLight && hasWallpaper -> 0.62f
                isLight -> 0.46f
                isNeutralCard -> 0.13f
                else -> 0.08f
            },
        )
        val tintStrength = when {
            isNeutralControl && isLight && hasWallpaper -> 0.085f
            isNeutralControl && isLight -> 0.065f
            isNeutralControl && hasWallpaper -> 0.26f
            isNeutralControl -> 0.24f
            isControl && isLight && plain -> 0.58f
            isControl && isLight -> 0.58f
            isControl && plain -> 0.46f
            isControl -> 0.48f
            isLight && hasWallpaper && isNeutralCard -> 0.06f
            isLight && hasWallpaper -> 0.44f
            isLight && plain && isNeutralCard -> 0.14f
            isLight && plain -> 0.48f
            isNeutralCard && hasWallpaper -> 0.36f
            isNeutralCard -> 0.34f
            hasWallpaper -> 0.46f
            else -> 0.42f
        }
        val tintColorBase = if (isNeutralControl && isLight) {
            lerp(onSurface, surfaceTint, 0.28f)
        } else {
            separated
        }
        val rawTintAlpha = (tintStrength * weight * liquidScale).coerceIn(
            if (isNeutralControl && isLight) 0.045f else 0f,
            when {
                isNeutralControl && isLight -> 0.11f
                isNeutralControl -> 0.34f
                isControl && isLight -> 0.70f
                isControl -> 0.60f
                isLight && hasWallpaper && isNeutralCard -> 0.10f
                isLight && hasWallpaper -> 0.52f
                isLight -> 0.56f
                isNeutralCard -> 0.46f
                else -> 0.58f
            },
        )
        val tintAlpha = if (isNeutralControl && isLight) {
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
        // 定向镜面高光：浅色微沉控件改用极克制轮廓避免白卡内白边发虚，深色卡片与控件保持清晰微光边。
        val rimBase = when {
            isNeutralControl && isLight -> lerp(onSurface, surfaceTint, 0.30f)
            isLight -> lerp(Color.White, surfaceTint, 0.04f)
            else -> lerp(Color.White, primaryContainer, 0.16f)
        }
        val controlRimScale = if (isNeutralControl && isLight) 0.18f else 1f
        val rimTopLeft = rimBase.copy(
            alpha = (if (isLight) 0.96f else 0.40f) * rimStrength * controlRimScale,
        )
        val rimMid = rimBase.copy(
            alpha = (if (isLight) 0.32f else 0.12f) * rimStrength * controlRimScale,
        )
        val rimBottomRight = rimBase.copy(
            alpha = (if (isLight) 0.56f else 0.20f) * rimStrength * controlRimScale,
        )
        // 极柔扩散环境浮起影：受 drawContainerShadows 全局开关控制，带微微主题色温，
        // 仅绘于浅色独立卡片外侧，让白卡与彩卡在同一高度自然浮起。
        val ambientShadow = if (drawCardShadows && isLight && hasWallpaper && contour && enabled && !isControl) {
            lerp(scrimColor, surfaceTint, 0.24f).copy(alpha = 0.11f)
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
    ).veilGlass(shape = shape, veil = veil, clipToShape = false)
}

private fun Modifier.veilGlass(
    shape: Shape,
    veil: GlassVeil,
    clipToShape: Boolean = true,
): Modifier {
    val withShadow = if (veil.ambientShadow.alpha > 0f) {
        this.drawWithCache {
            // 过滤卡片内部的小图标底框（如 40dp 图标井），只给真正的大卡片/容器绘制浮起柔影。
            val shouldDrawShadow = size.minDimension >= 64.dp.toPx()
            if (!shouldDrawShadow) {
                return@drawWithCache onDrawBehind {}
            }
            val outline = shape.createOutline(size, layoutDirection, this)
            val cardPath = Path().apply { addOutline(outline) }
            val blurRadiusPx = 10.dp.toPx()
            val offsetYPx = 3.dp.toPx()
            val shadowPaint = Paint().apply {
                nativePaint.apply {
                    isAntiAlias = true
                    color = veil.ambientShadow.toArgb()
                    maskFilter = BlurMaskFilter(blurRadiusPx, BlurMaskFilter.Blur.NORMAL)
                }
            }
            onDrawBehind {
                drawIntoCanvas { canvas ->
                    canvas.save()
                    // 仅在卡片外侧绘制柔光投影，避免半透明玻璃内部发灰发脏。
                    canvas.clipPath(cardPath, ClipOp.Difference)
                    canvas.translate(0f, offsetYPx)
                    canvas.drawPath(cardPath, shadowPaint)
                    canvas.restore()
                }
            }
        }
    } else {
        this
    }
    return withShadow
        .let { if (clipToShape) it.clip(shape) else it }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            onDrawWithContent {
                if (veil.scrim.alpha > 0f) drawOutline(outline, veil.scrim)
                if (veil.frost.alpha > 0f) drawOutline(outline, veil.frost)
                if (veil.tint.alpha > 0f) drawOutline(outline, veil.tint)
                drawContent()
                drawGlassRim(shape, veil)
            }
        }
}

private fun DrawScope.drawGlassRim(shape: Shape, veil: GlassVeil) {
    if (veil.rimWidth <= 0.dp || veil.rimTopLeft.alpha <= 0f) return
    // 描边往里收半个线宽，整条线都落在裁切里面，避免被切掉一半后发虚。
    val stroke = veil.rimWidth.toPx().coerceAtLeast(1f)
    val inset = stroke / 2f
    val width = (size.width - stroke).coerceAtLeast(1f)
    val height = (size.height - stroke).coerceAtLeast(1f)
    val outline = shape.createOutline(Size(width, height), layoutDirection, this)
    val specularBrush = Brush.linearGradient(
        0.0f to veil.rimTopLeft,
        0.38f to veil.rimMid,
        0.72f to veil.rimMid,
        1.0f to veil.rimBottomRight,
        start = Offset.Zero,
        end = Offset(width, height),
    )
    translate(inset, inset) {
        drawOutline(
            outline = outline,
            brush = specularBrush,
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
