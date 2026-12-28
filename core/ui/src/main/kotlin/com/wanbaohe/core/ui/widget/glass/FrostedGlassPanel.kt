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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.effect
import com.kyant.backdrop.effects.lens

/**
 * 通透漫射磨砂玻璃面板（日/夜间双态 + Material 3 主题色自适应，直接采样页面真实背景）：
 * 1. 面板外侧双层柔和浮起投影（ClipOp.Difference 仅绘于形状外侧，玻璃内部绝不发灰）；
 * 2. 开启液态玻璃时对真实页面背景做大半径实时 GPU Backdrop 柔焦模糊 + 轻微色彩提饱和 + API 33+ 边缘微折射；
 * 3. 日间清透乳白微霜 / 夜间深邃熏黑微光 + 主题色相融合 + 左上斜向镜面柔光；
 * 4. 细腻定向高光描边（左上亮沿 → 右下微光沿）。
 */
@Composable
fun FrostedGlassPanel(
    shape: Shape,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 24.dp,
    borderWidth: Dp = 1.15.dp,
    refractionEnabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.42f
    val backdrop = LocalGlassBackdrop.current

    val blurSpec = remember(blurRadius) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            BlurRadiusSpec.radialGradient(
                startRadius = blurRadius * 0.85f,
                endRadius = blurRadius,
            )
        } else {
            BlurRadiusSpec.uniform(blurRadius * 0.85f)
        }
    }

    val shadowModifier = remember(shape, isDark, scheme.scrim, scheme.primary) {
        Modifier.frostedOuterShadow(
            shape = shape,
            isDark = isDark,
            shadowTint = if (isDark) Color.Black else lerp(scheme.scrim, scheme.primary, 0.24f),
        )
    }

    val backdropModifier = if (backdrop != null && blurRadius > 0.dp) {
        Modifier.drawPlainBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                if (size != Size.Unspecified && size.minDimension > 0f) {
                    colorControls(
                        brightness = 0.0f,
                        contrast = if (isDark) 1.06f else 1.05f,
                        saturation = if (isDark) 1.16f else 1.22f,
                    )
                    effect(
                        blurSpec.createRenderEffect(
                            size = size,
                            density = this,
                        ),
                    )
                    if (refractionEnabled &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        shape is CornerBasedShape
                    ) {
                        val refractionHeight = 6.dp.toPx().coerceAtMost(size.minDimension / 6f)
                        val refractionAmount = 12.dp.toPx().coerceAtMost(size.minDimension / 4f)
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
        ).clip(shape)
    } else {
        Modifier.clip(shape)
    }

    val hasLiveBlur = backdrop != null
    val surfaceModifier = Modifier.frostedGlassVeil(
        shape = shape,
        isDark = isDark,
        hasLiveBlur = hasLiveBlur,
        surfaceContainerLowest = scheme.surfaceContainerLowest,
        surfaceContainerLow = scheme.surfaceContainerLow,
        surfaceContainerHigh = scheme.surfaceContainerHigh,
        primary = scheme.primary,
        primaryContainer = scheme.primaryContainer,
        tertiary = scheme.tertiary,
        onSurface = scheme.onSurface,
        borderWidth = borderWidth,
    )

    Box(
        modifier = modifier
            .then(shadowModifier)
            .then(backdropModifier)
            .then(surfaceModifier),
        propagateMinConstraints = true,
        content = content,
    )
}

private fun Modifier.frostedOuterShadow(
    shape: Shape,
    isDark: Boolean,
    shadowTint: Color,
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val cardPath = Path().apply { addOutline(outline) }

    val ambientPaint = Paint().apply {
        nativePaint.apply {
            isAntiAlias = true
            color = shadowTint.copy(alpha = if (isDark) 0.40f else 0.14f).toArgb()
            maskFilter = BlurMaskFilter(
                if (isDark) 20.dp.toPx() else 18.dp.toPx(),
                BlurMaskFilter.Blur.NORMAL,
            )
        }
    }
    val contactPaint = Paint().apply {
        nativePaint.apply {
            isAntiAlias = true
            color = shadowTint.copy(alpha = if (isDark) 0.28f else 0.08f).toArgb()
            maskFilter = BlurMaskFilter(6.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
        }
    }
    val ambientOffsetY = if (isDark) 7.dp.toPx() else 6.dp.toPx()
    val contactOffsetY = 2.dp.toPx()

    onDrawBehind {
        drawIntoCanvas { canvas ->
            canvas.save()
            canvas.clipPath(cardPath, ClipOp.Difference)
            canvas.save()
            canvas.translate(0f, ambientOffsetY)
            canvas.drawPath(cardPath, ambientPaint)
            canvas.restore()
            canvas.save()
            canvas.translate(0f, contactOffsetY)
            canvas.drawPath(cardPath, contactPaint)
            canvas.restore()
            canvas.restore()
        }
    }
}

private fun Modifier.frostedGlassVeil(
    shape: Shape,
    isDark: Boolean,
    hasLiveBlur: Boolean,
    surfaceContainerLowest: Color,
    surfaceContainerLow: Color,
    surfaceContainerHigh: Color,
    primary: Color,
    primaryContainer: Color,
    tertiary: Color,
    onSurface: Color,
    borderWidth: Dp,
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)

    // 1. 主磨砂微霜层：极薄白纱，保留背景原有渐变层次不抹平
    val frostTop = if (isDark) {
        lerp(surfaceContainerHigh, Color(0xFF14181F), 0.60f).copy(alpha = if (hasLiveBlur) 0.22f else 0.28f)
    } else {
        Color.White.copy(alpha = if (hasLiveBlur) 0.10f else 0.14f)
    }
    val frostBottom = if (isDark) {
        lerp(surfaceContainerLow, Color(0xFF0B0E14), 0.60f).copy(alpha = if (hasLiveBlur) 0.28f else 0.34f)
    } else {
        lerp(Color.White, surfaceContainerLowest, 0.35f).copy(alpha = if (hasLiveBlur) 0.06f else 0.10f)
    }
    val frostBrush = Brush.verticalGradient(colors = listOf(frostTop, frostBottom))

    // 2. 对角主题微光晕染：四角淡主题色呼吸，中段透明窗口完整透出后方真实背景
    val themeWashBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to primary.copy(alpha = if (isDark) 0.20f else (if (hasLiveBlur) 0.14f else 0.16f)),
            0.44f to Color.Transparent,
            0.68f to Color.Transparent,
            1.0f to tertiary.copy(alpha = if (isDark) 0.16f else (if (hasLiveBlur) 0.12f else 0.15f)),
        ),
        start = Offset.Zero,
        end = Offset(size.width, size.height),
    )

    // 3. 左上斜向窗光玻璃反光层（克制不洗白）
    val sheenBrush = Brush.linearGradient(
        colorStops = if (isDark) {
            arrayOf(
                0.0f to lerp(Color.White, primaryContainer, 0.25f).copy(alpha = 0.09f),
                0.36f to Color.Transparent,
                0.78f to Color.Transparent,
                1.0f to lerp(Color.White, tertiary, 0.30f).copy(alpha = 0.05f),
            )
        } else {
            arrayOf(
                0.0f to Color.White.copy(alpha = 0.22f),
                0.36f to Color.Transparent,
                0.78f to Color.Transparent,
                1.0f to Color.White.copy(alpha = 0.09f),
            )
        },
        start = Offset.Zero,
        end = Offset(size.width, size.height),
    )

    // 4. 精致定向玻璃倒角高光描边（内缩半线宽避免裁切发虚）
    val rimWidthPx = if (borderWidth > 0.dp) borderWidth.toPx().coerceAtLeast(1f) else 0f
    val rimInset = rimWidthPx / 2f
    val rimOutline = if (rimWidthPx > 0f) {
        shape.createOutline(
            Size((size.width - rimWidthPx).coerceAtLeast(1f), (size.height - rimWidthPx).coerceAtLeast(1f)),
            layoutDirection,
            this,
        )
    } else null
    val rimBrush = if (rimWidthPx > 0f) {
        Brush.linearGradient(
            colorStops = if (isDark) {
                arrayOf(
                    0.0f to lerp(Color.White, primaryContainer, 0.28f).copy(alpha = 0.44f),
                    0.36f to Color.White.copy(alpha = 0.12f),
                    0.72f to Color.White.copy(alpha = 0.09f),
                    1.0f to lerp(Color.White, tertiary, 0.26f).copy(alpha = 0.26f),
                )
            } else {
                arrayOf(
                    0.0f to Color.White.copy(alpha = 0.94f),
                    0.38f to Color.White.copy(alpha = 0.36f),
                    0.72f to Color.White.copy(alpha = 0.28f),
                    1.0f to lerp(Color.White, primary, 0.22f).copy(alpha = 0.56f),
                )
            },
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
    } else null
    val rimStroke = if (rimWidthPx > 0f) Stroke(width = rimWidthPx) else null

    // 内侧玻璃厚度折射细线（浅色背景上勾勒玻璃轮廓，避免白 rim 融入白背景而显形不足）
    val innerLineInset = rimWidthPx + 1.6.dp.toPx()
    val innerLineWidth = 0.9.dp.toPx()
    val innerLineOutline = shape.createOutline(
        Size(
            (size.width - innerLineInset * 2f).coerceAtLeast(1f),
            (size.height - innerLineInset * 2f).coerceAtLeast(1f),
        ),
        layoutDirection,
        this,
    )
    val innerLineColor = if (isDark) Color.White.copy(alpha = 0.14f) else onSurface.copy(alpha = 0.12f)
    val innerLineStroke = Stroke(width = innerLineWidth)

    onDrawWithContent {
        drawOutline(outline = outline, brush = themeWashBrush)
        drawOutline(outline = outline, brush = frostBrush)
        drawOutline(outline = outline, brush = sheenBrush)
        drawContent()
        translate(innerLineInset, innerLineInset) {
            drawOutline(outline = innerLineOutline, color = innerLineColor, style = innerLineStroke)
        }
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
