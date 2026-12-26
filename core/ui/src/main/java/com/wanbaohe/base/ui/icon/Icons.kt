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

package com.wanbaohe.base.ui.icon

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 形状类型枚举
 */
private enum class IconShape {
    CIRCLE,           // 圆形
    ROUNDED_RECT,     // 圆角矩形
    HEXAGON,          // 六边形
    DIAMOND,          // 菱形
    SQUIRCLE,         // 超椭圆（iOS风格）
    OCTAGON           // 八边形
}

/**
 * 缓存的图标样式参数，基于name确定性生成
 */
private data class IconStyleParams(
    val shape: IconShape
)

/**
 * 基于字符串生成确定性样式参数
 */
private fun generateStyleParams(name: String): IconStyleParams {
    val hash = abs(name.hashCode())
    val shapes = IconShape.entries
    return IconStyleParams(
        shape = shapes[hash % shapes.size]
    )
}


/**
 * 缓存字符的墨水边界测量结果，避免重复计算
 */
private data class CharMeasureCache(
    val inkWidth: Float,
    val inkHeight: Float,
    val inkLeft: Float,
    val inkTop: Float
)

private val measureCache = mutableMapOf<String, CharMeasureCache>()
private val styleCache = mutableMapOf<String, IconStyleParams>()

private val monogramTypeface: android.graphics.Typeface by lazy {
    android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
}

private val cachePaint = android.graphics.Paint().apply {
    isAntiAlias = true
    textSize = 100f // 固定参考尺寸用于计算比例
    typeface = monogramTypeface
}
private val cacheBounds = android.graphics.Rect()

private fun getMeasureCache(char: String): CharMeasureCache {
    return measureCache.getOrPut(char) {
        synchronized(cachePaint) {
            cachePaint.getTextBounds(char, 0, char.length, cacheBounds)
            CharMeasureCache(
                inkWidth = cacheBounds.width().toFloat(),
                inkHeight = cacheBounds.height().toFloat(),
                inkLeft = cacheBounds.left.toFloat(),
                inkTop = cacheBounds.top.toFloat()
            )
        }
    }
}

private fun getStyleParams(name: String): IconStyleParams {
    return styleCache.getOrPut(name) { generateStyleParams(name) }
}

/**
 * 几何印章风（Monogram Seal）描边与淡底绘制：
 * 相比旧版单一细轮廓线，增加轻柔底面填充 + 精致圆角描边，
 * 让无自定义图标的智能体、提示词与网址卡片同样具备雕塑级精致感。
 */
private fun DrawScope.drawShapeSeal(
    shape: IconShape,
    color: Color,
    centerX: Float,
    centerY: Float,
    radius: Float,
    strokeWidth: Float
) {
    val fill = color.copy(alpha = 0.08f)
    val strokeColor = color.copy(alpha = 0.42f)
    val stroke = Stroke(width = strokeWidth)
    when (shape) {
        IconShape.CIRCLE -> {
            val r = radius - strokeWidth / 2
            drawCircle(color = fill, radius = r, center = Offset(centerX, centerY))
            drawCircle(
                color = strokeColor,
                radius = r,
                center = Offset(centerX, centerY),
                style = stroke
            )
        }

        IconShape.ROUNDED_RECT -> {
            val rectSize = radius * 1.82f - strokeWidth
            val cornerRadius = radius * 0.28f
            val topLeft = Offset(centerX - rectSize / 2, centerY - rectSize / 2)
            val rectDim = Size(rectSize, rectSize)
            drawRoundRect(color = fill, topLeft = topLeft, size = rectDim, cornerRadius = CornerRadius(cornerRadius))
            drawRoundRect(
                color = strokeColor,
                topLeft = topLeft,
                size = rectDim,
                cornerRadius = CornerRadius(cornerRadius),
                style = stroke
            )
        }

        IconShape.SQUIRCLE -> {
            val rectSize = radius * 1.82f - strokeWidth
            val cornerRadius = radius * 0.48f
            val topLeft = Offset(centerX - rectSize / 2, centerY - rectSize / 2)
            val rectDim = Size(rectSize, rectSize)
            drawRoundRect(color = fill, topLeft = topLeft, size = rectDim, cornerRadius = CornerRadius(cornerRadius))
            drawRoundRect(
                color = strokeColor,
                topLeft = topLeft,
                size = rectDim,
                cornerRadius = CornerRadius(cornerRadius),
                style = stroke
            )
        }

        IconShape.HEXAGON -> {
            val r = radius - strokeWidth / 2
            val path = Path().apply {
                for (i in 0 until 6) {
                    val angle = Math.toRadians((60.0 * i - 30)).toFloat()
                    val x = centerX + r * cos(angle)
                    val y = centerY + r * sin(angle)
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(path, fill)
            drawPath(path, strokeColor, style = stroke)
        }

        IconShape.DIAMOND -> {
            val r = radius - strokeWidth / 2
            val path = Path().apply {
                moveTo(centerX, centerY - r)
                lineTo(centerX + r, centerY)
                lineTo(centerX, centerY + r)
                lineTo(centerX - r, centerY)
                close()
            }
            drawPath(path, fill)
            drawPath(path, strokeColor, style = stroke)
        }

        IconShape.OCTAGON -> {
            val r = radius - strokeWidth / 2
            val path = Path().apply {
                for (i in 0 until 8) {
                    val angle = Math.toRadians((45.0 * i - 22.5)).toFloat()
                    val x = centerX + r * cos(angle)
                    val y = centerY + r * sin(angle)
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(path, fill)
            drawPath(path, strokeColor, style = stroke)
        }
    }
}


@Composable
fun LetterIcon(
    name: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    showOutline: Boolean = true
) {
    val nameStr = name ?: "?"
    val firstLetter = remember(nameStr) {
        nameStr.firstOrNull()?.let { char ->
            // 汉字不需要 uppercase
            if (char.code in 0x4E00..0x9FFF || char.code in 0x3400..0x4DBF) {
                char.toString()
            } else {
                char.uppercase()
            }
        } ?: "?"
    }

    val cache = remember(firstLetter) { getMeasureCache(firstLetter) }
    val styleParams = remember(nameStr) { getStyleParams(nameStr) }
    val primaryColor = MaterialTheme.colorScheme.onPrimaryContainer
    val drawColor = if (tint != Color.Unspecified) tint else primaryColor
    // 复用 Paint 实例，避免在滚动绘制路径逐帧创建临时对象
    val textPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            typeface = monogramTypeface
        }
    }

    Canvas(modifier = modifier) {
        val canvasWidth = size.width
        val canvasHeight = size.height

        if (canvasWidth <= 0 || canvasHeight <= 0 || cache.inkWidth <= 0 || cache.inkHeight <= 0) {
            return@Canvas
        }

        val centerX = canvasWidth / 2
        val centerY = canvasHeight / 2
        val radius = minOf(canvasWidth, canvasHeight) / 2 * 0.94f

        // 克制细印章线宽（约 1.2–1.4dp 等效）
        val strokeWidth = minOf(canvasWidth, canvasHeight) * 0.055f

        if (showOutline) {
            drawShapeSeal(
                shape = styleParams.shape,
                color = drawColor,
                centerX = centerX,
                centerY = centerY,
                radius = radius,
                strokeWidth = strokeWidth
            )
        }

        // 计算文字区域（根据形状调整比例，确保印章字形居中呼吸）
        val textAreaRatio = if (!showOutline) {
            0.72f
        } else {
            when (styleParams.shape) {
                IconShape.DIAMOND -> 0.42f
                IconShape.HEXAGON -> 0.50f
                IconShape.OCTAGON -> 0.52f
                else -> 0.54f
            }
        }

        val refSize = 100f
        val scaleX = canvasWidth / cache.inkWidth
        val scaleY = canvasHeight / cache.inkHeight
        val scale = minOf(scaleX, scaleY) * textAreaRatio
        val fontSize = refSize * scale

        val scaledInkWidth = cache.inkWidth * scale
        val scaledInkHeight = cache.inkHeight * scale
        val scaledInkLeft = cache.inkLeft * scale
        val scaledInkTop = cache.inkTop * scale

        val baselineY = (canvasHeight - scaledInkHeight) / 2f - scaledInkTop
        val drawX = (canvasWidth - scaledInkWidth) / 2f - scaledInkLeft

        textPaint.textSize = fontSize
        textPaint.color = drawColor.toArgb()
        drawContext.canvas.nativeCanvas.drawText(
            firstLetter,
            drawX,
            baselineY,
            textPaint
        )
    }
}


fun resolveOutlinedIcon(name: String): ImageVector? {
    return IconRegistry.resolve(name)
}

@Composable
fun IconOutlinedByName(
    name: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified
) {
    if (name == null) return
    val icon: ImageVector? = remember(name) { IconRegistry.resolve(name) }
    if (icon != null) {
        Icon(icon, "$name icon", modifier, tint)
    } else {
        LetterIcon(name, modifier, tint)
    }
}

@Composable
fun IconFilledByName(
    name: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified
) {
    if (name == null) return
    val icon: ImageVector? = remember(name) { IconRegistry.resolve(name) }
    if (icon != null) {
        Icon(icon, "$name icon", modifier, tint)
    } else {
        LetterIcon(name, modifier, tint)
    }
}

@Composable
fun BuildCustomIcon(
    iconName: String? = "null",
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    fallbackName: String? = null,
) {
    IconRegistry.resolve(iconName ?: "")?.let {
        Icon(it, contentDescription = "$iconName icon", modifier = modifier, tint = tint)
    } ?: LetterIcon(
        name = fallbackName?.takeIf { it.isNotEmpty() } ?: iconName,
        modifier = modifier,
        tint = tint,
    )
}

/**
 * 通用图标头像组件:玻璃背景容器 + 居中图标。
 *
 * @param iconName 图标名称;为 null/空时容器仍会渲染但不绘制图标。
 * @param size 容器宽高,默认 48dp。
 * @param shape 容器形状,圆形头像传 [androidx.compose.foundation.shape.CircleShape]。
 * @param iconSizeRatio 图标相对容器尺寸的比例。
 */
@Composable
fun IconAvatar(
    iconName: String?,
    fallbackName: String? = null,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    shape: Shape = ThemeCorners(16.dp),
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    tint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    glassStyle: GlassStyle = GlassStyle.Regular,
    iconSizeRatio: Float = 0.5f,
) {
    val effectiveName = iconName?.takeIf { it.isNotEmpty() }
        ?: fallbackName?.takeIf { it.isNotEmpty() }
        ?: ""

    Box(
        modifier = modifier
            .size(size)
            .glassBackground(
                style = glassStyle,
                shape = shape,
                color = containerColor,
            ),
        contentAlignment = Alignment.Center
    ) {
        BuildCustomIcon(
            iconName = effectiveName,
            modifier = Modifier.size(size * iconSizeRatio),
            tint = tint,
            fallbackName = fallbackName,
        )
    }
}

@Composable
fun AnimatedCardIcon(
    modifier: Modifier = Modifier,
    visible: Boolean,
    iconName: String,
    tint: Color = Color.Unspecified,
    size: Dp = 40.dp,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(200)),
        exit = fadeOut(animationSpec = tween(200))
    ) {
        BuildCustomIcon(
            modifier = modifier
                .size(size),
            iconName = iconName,
            tint = tint
        )
    }
}
