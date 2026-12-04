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
 */

package com.wanbaohe.draw.data.strategies

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StampedPathEffectStyle
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import com.shifenmiao.model.editor.DrawStroke
import com.t8rin.imagetoolbox.core.data.utils.density
import com.t8rin.imagetoolbox.core.data.utils.toSoftware
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImageTransformer
import com.t8rin.imagetoolbox.core.domain.model.ImageModel
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.core.domain.model.max
import com.t8rin.imagetoolbox.core.domain.transformation.Transformation
import com.t8rin.imagetoolbox.core.filters.domain.FilterProvider
import com.t8rin.imagetoolbox.core.filters.domain.model.Filter
import com.t8rin.imagetoolbox.core.filters.domain.model.createFilter
import com.t8rin.imagetoolbox.core.filters.domain.model.enums.SpotHealMode
import com.t8rin.imagetoolbox.core.resources.shapes.MaterialStarShape
import com.t8rin.imagetoolbox.core.utils.toTypeface
import com.t8rin.imagetoolbox.feature.draw.data.utils.drawRepeatedBitmapOnPath
import com.t8rin.imagetoolbox.feature.draw.data.utils.drawRepeatedTextOnPath
import com.t8rin.imagetoolbox.feature.draw.domain.DrawLineStyle
import com.t8rin.imagetoolbox.feature.draw.domain.DrawMode
import com.t8rin.imagetoolbox.feature.draw.domain.DrawPathMode
import com.t8rin.imagetoolbox.feature.draw.presentation.components.UiPathPaint
import com.wanbaohe.core.ui.utils.helper.toImageModel
import com.wanbaohe.core.ui.widget.editor.DrawBrushCapabilities
import com.wanbaohe.core.ui.widget.editor.DrawBrushCategory
import com.wanbaohe.core.ui.widget.editor.DrawBrushRenderContext
import com.wanbaohe.core.ui.widget.editor.DrawBrushStrategy
import com.wanbaohe.core.ui.widget.editor.EditorInkCanvasDrawer
import com.wanbaohe.draw.domain.DrawBrush
import kotlin.math.roundToInt
import android.graphics.Paint as NativePaint
import android.graphics.Path as NativePath

/**
 * 原生 androidx.ink 笔刷策略：与图片创作 / 图文卡片共享 [EditorInkCanvasDrawer]。
 */
internal class InkBrushStrategy(
    override val id: String,
    private val inkDrawer: EditorInkCanvasDrawer,
) : DrawBrushStrategy<DrawStroke> {

    override val category: DrawBrushCategory = DrawBrushCategory.INK
    override val usesNativeInk: Boolean = true
    override val capabilities: DrawBrushCapabilities = DrawBrushCapabilities(
        supportsColor = true,
        supportsAlpha = true,
        supportsStrokeWidth = true,
        supportsSoftness = id != DrawBrush.ID_INK_HIGHLIGHTER,
        supportsPathModes = true,
        supportsLineStyle = true,
    )

    override fun supports(payload: Any): Boolean = payload is DrawStroke

    override suspend fun render(
        context: DrawBrushRenderContext,
        payload: DrawStroke,
    ) {
        inkDrawer.drawStroke(
            canvas = context.targetCanvas,
            stroke = payload,
            targetWidth = context.canvasSize.width,
            targetHeight = context.canvasSize.height,
        )
    }
}

/**
 * 像素特效笔刷策略（隐私模糊 / 马赛克像素化 / 自定义滤镜）：
 * 基于 [BitmapShader] 直接沿路径/填充区域采样滤波图，避免旧实现全画布 copy + INVERSE_WINDING 的内存翻倍开销。
 */
internal class PathEffectBrushStrategy(
    override val id: String,
    private val imageTransformer: ImageTransformer<Bitmap>,
    private val filterProvider: FilterProvider<Bitmap>,
) : DrawBrushStrategy<UiPathPaint> {

    override val category: DrawBrushCategory = DrawBrushCategory.EFFECT
    override val capabilities: DrawBrushCapabilities = DrawBrushCapabilities(
        supportsColor = false,
        supportsAlpha = false,
        supportsStrokeWidth = true,
        supportsSoftness = false,
        supportsPathModes = true,
        supportsLineStyle = false,
        isAsyncEffect = true,
    )

    override fun supports(payload: Any): Boolean =
        payload is UiPathPaint && payload.drawMode is DrawMode.PathEffect && !payload.isErasing

    override suspend fun render(
        context: DrawBrushRenderContext,
        payload: UiPathPaint,
    ) {
        val mode = payload.drawMode as? DrawMode.PathEffect ?: return
        val transformations = buildEffectTransformations(context.canvasSize, mode, filterProvider)
        if (transformations.isEmpty()) return

        val snapshot = context.compositeSnapshot()
        val filtered = imageTransformer.transform(
            image = snapshot,
            transformations = transformations,
        )?.toSoftware() ?: return

        val scaledPath = payload.path.scalePathToCanvas(context.canvasSize, payload.canvasSize)
        val paint = buildShaderClipPaint(
            filteredBitmap = filtered,
            strokeWidthPx = payload.drawPathMode.convertStrokeWidth(payload.strokeWidth, context.canvasSize),
            drawPathMode = payload.drawPathMode,
        )
        context.targetCanvas.drawPath(scaledPath, paint)
    }
}

/**
 * 斑点修复（SpotHeal）可插拔笔刷策略：
 * 生成局部掩码后交由 Filter.SpotHeal 修复，再用 [BitmapShader] 精准贴回路径区域。
 */
internal class SpotHealBrushStrategy(
    private val imageTransformer: ImageTransformer<Bitmap>,
    private val filterProvider: FilterProvider<Bitmap>,
) : DrawBrushStrategy<UiPathPaint> {

    override val id: String = DrawBrush.ID_SPOT_HEAL
    override val category: DrawBrushCategory = DrawBrushCategory.EFFECT
    override val capabilities: DrawBrushCapabilities = DrawBrushCapabilities(
        supportsColor = false,
        supportsAlpha = false,
        supportsStrokeWidth = true,
        supportsSoftness = false,
        supportsPathModes = true,
        supportsLineStyle = false,
        isAsyncEffect = true,
    )

    override fun supports(payload: Any): Boolean =
        payload is UiPathPaint && payload.drawMode is DrawMode.SpotHeal && !payload.isErasing

    override suspend fun render(
        context: DrawBrushRenderContext,
        payload: UiPathPaint,
    ) {
        val mode = payload.drawMode as? DrawMode.SpotHeal ?: return
        val canvasSize = context.canvasSize
        val scaledPath = payload.path.scalePathToCanvas(canvasSize, payload.canvasSize)
        val strokePx = payload.drawPathMode.convertStrokeWidth(payload.strokeWidth, canvasSize)

        val maskPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            color = Color.White.toArgb()
            configureStrokeOrFill(payload.drawPathMode, strokePx, isHighlighter = false)
        }
        val maskBitmap = createBitmap(canvasSize.width, canvasSize.height).applyCanvas {
            drawColor(Color.Black.toArgb())
            drawPath(scaledPath, maskPaint)
        }

        val filter = filterProvider.filterToTransformation(
            createFilter<Pair<ImageModel, SpotHealMode>, Filter.SpotHeal>(
                Pair(maskBitmap.toImageModel(), mode.mode)
            )
        )

        val healed = imageTransformer.transform(
            image = context.compositeSnapshot(),
            transformations = listOf(filter),
        )?.toSoftware()
        maskBitmap.recycle()

        if (healed != null) {
            val paint = buildShaderClipPaint(
                filteredBitmap = healed,
                strokeWidthPx = strokePx,
                drawPathMode = payload.drawPathMode,
            )
            context.targetCanvas.drawPath(scaledPath, paint)
        }
    }
}

/**
 * 创意与矢量路径策略（霓虹 / 文字路径 / 贴图印章 / 几何形状 / 箭头 / 喷枪 / 泛洪填充 / 橡皮擦）。
 */
internal class VectorAndCreativeBrushStrategy(
    override val id: String,
    override val category: DrawBrushCategory,
    override val capabilities: DrawBrushCapabilities,
    private val context: Context,
    private val imageGetter: ImageGetter<Bitmap>,
) : DrawBrushStrategy<UiPathPaint> {

    override fun supports(payload: Any): Boolean = payload is UiPathPaint

    override suspend fun render(
        context: DrawBrushRenderContext,
        payload: UiPathPaint,
    ) {
        val canvasSize = context.canvasSize
        val stroke = payload.drawPathMode.convertStrokeWidth(payload.strokeWidth, canvasSize)
        val scaledPath = payload.path.scalePathToCanvas(canvasSize, payload.canvasSize)
        val drawMode = payload.drawMode
        val isErasing = payload.isErasing

        val paint = Paint().apply {
            if (isErasing) {
                blendMode = BlendMode.Clear
                style = PaintingStyle.Stroke
                this.strokeWidth = stroke
                strokeCap = StrokeCap.Round
                strokeJoin = StrokeJoin.Round
            } else {
                if (drawMode !is DrawMode.Text && drawMode !is DrawMode.Image) {
                    pathEffect = payload.drawLineStyle.toCanvasPathEffect(
                        canvasSize = canvasSize,
                        strokeWidth = stroke,
                        context = this@VectorAndCreativeBrushStrategy.context,
                    )
                }
                if (drawMode !is DrawMode.Text) {
                    if (payload.drawPathMode.isFilled) {
                        style = PaintingStyle.Fill
                    } else {
                        style = PaintingStyle.Stroke
                        this.strokeWidth = stroke
                        if (drawMode is DrawMode.Highlighter || payload.drawPathMode.isSharpEdge) {
                            strokeCap = StrokeCap.Square
                        } else {
                            strokeCap = StrokeCap.Round
                            strokeJoin = StrokeJoin.Round
                        }
                    }
                }
            }
            color = payload.drawColor
            alpha = payload.drawColor.alpha
        }.nativePaint.apply {
            if (drawMode is DrawMode.Neon && !isErasing) {
                this.color = Color.White.toArgb()
                val glowRadius = payload.brushSoftness.toPx(canvasSize).coerceAtLeast(1f)
                setShadowLayer(
                    glowRadius,
                    0f,
                    0f,
                    payload.drawColor.copy(alpha = 0.85f).toArgb(),
                )
            } else if (payload.brushSoftness.value > 0f) {
                val blurRadius = payload.brushSoftness.toPx(canvasSize)
                if (blurRadius > 0f) {
                    maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
                }
            }
            if (drawMode is DrawMode.Text && !isErasing) {
                isAntiAlias = true
                textSize = stroke
                typeface = drawMode.font.toTypeface()
            }
        }

        when {
            drawMode is DrawMode.Text && !isErasing -> {
                if (drawMode.isRepeated) {
                    context.targetCanvas.drawRepeatedTextOnPath(
                        text = drawMode.text,
                        path = scaledPath,
                        paint = paint,
                        interval = drawMode.repeatingInterval.toPx(canvasSize),
                    )
                } else {
                    context.targetCanvas.drawTextOnPath(drawMode.text, scaledPath, 0f, 0f, paint)
                }
            }

            drawMode is DrawMode.Image && !isErasing -> {
                imageGetter.getImage(
                    data = drawMode.imageData,
                    size = stroke.roundToInt().coerceAtLeast(4),
                )?.let { stampBitmap ->
                    context.targetCanvas.drawRepeatedBitmapOnPath(
                        bitmap = stampBitmap,
                        path = scaledPath,
                        paint = paint,
                        interval = drawMode.repeatingInterval.toPx(canvasSize),
                    )
                }
            }

            else -> {
                context.targetCanvas.drawPath(scaledPath, paint)
            }
        }
    }
}

internal fun buildEffectTransformations(
    canvasSize: IntegerSize,
    drawMode: DrawMode.PathEffect,
    filterProvider: FilterProvider<Bitmap>,
): List<Transformation<Bitmap>> = when (drawMode) {
    is DrawMode.PathEffect.PrivacyBlur -> listOf(
        createFilter<Float, Filter.NativeStackBlur>(
            drawMode.blurRadius.toFloat() / 1000f * max(canvasSize)
        )
    )

    is DrawMode.PathEffect.Pixelation -> listOf(
        createFilter<Float, Filter.NativeStackBlur>(
            20f / 1000f * max(canvasSize)
        ),
        createFilter<Float, Filter.Pixelation>(
            drawMode.pixelSize / 1000f * max(canvasSize)
        ),
    )

    is DrawMode.PathEffect.Custom -> drawMode.filter?.let(::listOf).orEmpty()
}.map(filterProvider::filterToTransformation)

internal fun buildShaderClipPaint(
    filteredBitmap: Bitmap,
    strokeWidthPx: Float,
    drawPathMode: DrawPathMode,
): NativePaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
    shader = BitmapShader(filteredBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    configureStrokeOrFill(drawPathMode, strokeWidthPx, isHighlighter = false)
}

internal fun NativePaint.configureStrokeOrFill(
    drawPathMode: DrawPathMode,
    strokeWidthPx: Float,
    isHighlighter: Boolean,
) {
    if (drawPathMode.isFilled) {
        style = NativePaint.Style.FILL
    } else {
        style = NativePaint.Style.STROKE
        strokeWidth = strokeWidthPx.coerceAtLeast(1f)
        if (isHighlighter || drawPathMode.isSharpEdge) {
            strokeCap = NativePaint.Cap.SQUARE
            strokeJoin = NativePaint.Join.MITER
        } else {
            strokeCap = NativePaint.Cap.ROUND
            strokeJoin = NativePaint.Join.ROUND
        }
    }
}

internal fun Path.scalePathToCanvas(
    currentSize: IntegerSize,
    oldSize: IntegerSize,
): NativePath {
    val result = NativePath(asAndroidPath())
    if (oldSize.width <= 0 || oldSize.height <= 0 || currentSize == oldSize) {
        return result
    }
    val sx = currentSize.width.toFloat() / oldSize.width.toFloat()
    val sy = currentSize.height.toFloat() / oldSize.height.toFloat()
    result.transform(Matrix().apply { setScale(sx, sy) })
    return result
}

internal fun DrawLineStyle.toCanvasPathEffect(
    canvasSize: IntegerSize,
    strokeWidth: Float,
    context: Context,
): PathEffect? = when (this) {
    is DrawLineStyle.Dashed -> PathEffect.dashPathEffect(
        intervals = floatArrayOf(
            size.toPx(canvasSize).coerceAtLeast(1f),
            (gap.toPx(canvasSize) + strokeWidth).coerceAtLeast(1f),
        ),
        phase = 0f,
    )

    DrawLineStyle.DotDashed -> PathEffect.dashPathEffect(
        intervals = floatArrayOf(
            (strokeWidth * 4f).coerceAtLeast(1f),
            (strokeWidth * 2f).coerceAtLeast(1f),
            (strokeWidth / 4f).coerceAtLeast(1f),
            (strokeWidth * 2f).coerceAtLeast(1f),
        ),
        phase = 0f,
    )

    is DrawLineStyle.Stamped<*> -> {
        fun Shape.toComposePath(): Path = Path().apply {
            addOutline(
                createOutline(
                    size = Size(strokeWidth, strokeWidth),
                    layoutDirection = LayoutDirection.Ltr,
                    density = context.density,
                )
            )
        }

        val stampedPath = when (shape) {
            is Shape -> shape.toComposePath()
            is NativePath -> shape.asComposePath()
            is Path -> shape
            null -> MaterialStarShape.toComposePath()
            else -> null
        }
        stampedPath?.let {
            PathEffect.stampedPathEffect(
                shape = it,
                advance = (spacing.toPx(canvasSize) + strokeWidth).coerceAtLeast(1f),
                phase = 0f,
                style = StampedPathEffectStyle.Morph,
            )
        }
    }

    is DrawLineStyle.ZigZag -> {
        val zigZagLineWidth = strokeWidth / heightRatio.coerceAtLeast(0.5f)
        val halfOffset = strokeWidth / 4f
        val zigZagPath = Path().apply {
            moveTo(0f, 0f)
            lineTo(strokeWidth / 2f, strokeWidth / 2f)
            lineTo(strokeWidth, 0f)
            lineTo(strokeWidth, zigZagLineWidth)
            lineTo(strokeWidth / 2f, strokeWidth / 2f + zigZagLineWidth)
            lineTo(0f, zigZagLineWidth)
            translate(Offset(-halfOffset, -halfOffset))
        }
        PathEffect.stampedPathEffect(
            shape = zigZagPath,
            advance = strokeWidth.coerceAtLeast(1f),
            phase = 0f,
            style = StampedPathEffectStyle.Morph,
        )
    }

    DrawLineStyle.None -> null
}
