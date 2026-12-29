/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.textcard.data.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.text.TextPaint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import com.shifenmiao.model.editor.LayerTransform
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.settings.domain.SettingsManager
import com.wanbaohe.core.ui.widget.editor.drawEditorShape
import com.wanbaohe.core.ui.widget.editor.renderEditorStrokesBitmap
import com.wanbaohe.core.ui.widget.modifier.PointData
import com.wanbaohe.core.ui.widget.modifier.drawMeshGradient
import com.wanbaohe.textcard.domain.TextCardExportRenderer
import com.wanbaohe.textcard.domain.model.BackgroundSpec
import com.wanbaohe.textcard.domain.model.CanvasSpec
import com.wanbaohe.textcard.domain.model.ContentInsets
import com.wanbaohe.textcard.domain.model.ElementTransform
import com.wanbaohe.textcard.domain.model.LongImageMode
import com.wanbaohe.textcard.domain.model.NineSliceMiddleMode
import com.wanbaohe.textcard.domain.model.TextBlock
import com.wanbaohe.textcard.domain.model.TextCardAnnotation
import com.wanbaohe.textcard.domain.model.TextCardAnnotationType
import com.wanbaohe.textcard.domain.model.TextCardRenderState
import com.wanbaohe.textcard.domain.model.isDarkSurface
import com.wanbaohe.textcard.domain.render.CardLayout
import com.wanbaohe.textcard.domain.render.MESH_RESOLUTION
import com.wanbaohe.textcard.domain.render.NineSliceGeometry
import com.wanbaohe.textcard.domain.render.NineSliceLayout
import com.wanbaohe.textcard.domain.render.toPointPairs
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.ceil
import kotlin.math.roundToInt

class AndroidTextCardExportRenderer @Inject internal constructor(
    @ApplicationContext private val context: Context,
    private val imageGetter: ImageGetter<Bitmap>,
    private val dispatchersHolder: DispatchersHolder,
    private val settingsManager: SettingsManager,
) : TextCardExportRenderer {

    override suspend fun render(state: TextCardRenderState): Bitmap = renderScaled(state, 1f)

    override suspend fun renderThumbnail(state: TextCardRenderState, maxSide: Int): Bitmap {
        val longest = maxOf(state.canvas.width, state.canvas.height).coerceAtLeast(1)
        val scale = (maxSide.coerceAtLeast(1).toFloat() / longest).coerceAtMost(1f)
        return renderScaled(state, scale)
    }

    private suspend fun renderScaled(
        state: TextCardRenderState,
        scale: Float,
    ): Bitmap {
        val width = (state.canvas.width * scale).roundToInt().coerceAtLeast(1)
        val baseHeight = (state.canvas.height * scale).roundToInt().coerceAtLeast(1)

        val markdownBitmaps = mutableMapOf<String, Bitmap>()
        if (state.contentMode == com.wanbaohe.textcard.domain.model.TextCardContentMode.Markdown) {
            state.textBlocks.forEach { block ->
                if (block.content.isNotBlank() &&
                    block.id.startsWith(com.wanbaohe.textcard.domain.model.TextCardDocument.ROLE_BODY)
                ) {
                    val contentWidth = (width * block.widthRatio).toInt().coerceAtLeast(1)
                    val isDark = state.background.isDarkForMarkdown(block.color)
                    ComposeMarkdownBlockRasterizer.rasterize(
                        block = block,
                        canvasWidth = width,
                        contentWidth = contentWidth,
                        isDarkBackground = isDark,
                        settings = settingsManager.settingsState.value,
                    )?.let { bmp ->
                        markdownBitmaps[block.id] = bmp
                    }
                }
            }
        }

        val isContinuousLongImage = state.textBlocks.any { it.id.contains("_long_") }
        val finalHeight = if (isContinuousLongImage && markdownBitmaps.isNotEmpty()) {
            val paddingBottom = (baseHeight * state.contentInsets.bottom)
                .coerceAtMost(baseHeight * 0.3f)
            val maxContentBottom = state.textBlocks.maxOfOrNull { block ->
                val top = width * block.baseTopRatio
                val blockHeight = markdownBitmaps[block.id]?.height?.toFloat()
                    ?: block.createTextLayout(
                        width,
                        (width * block.widthRatio).toInt().coerceAtLeast(1),
                    ).height.toFloat()
                top + blockHeight
            } ?: 0f
            val needed = ceil(maxContentBottom + paddingBottom).toInt()
            val maxPixelsHeight = (
                com.wanbaohe.textcard.domain.model.TextCardDocument.MAX_LONG_IMAGE_PIXELS /
                    width.toLong().coerceAtLeast(1L)
                ).toInt()
            needed.coerceIn(
                minOf(baseHeight, width),
                minOf(
                    com.wanbaohe.textcard.domain.model.TextCardDocument.MAX_LONG_IMAGE_SIDE,
                    maxPixelsHeight,
                ).coerceAtLeast(1),
            )
        } else {
            baseHeight
        }

        return try {
            withContext(dispatchersHolder.defaultDispatcher) {
                val bitmap = Bitmap.createBitmap(width, finalHeight, Bitmap.Config.ARGB_8888)
                try {
                    val canvas = Canvas(bitmap)
                    val isDarkSurface = state.background.isDarkSurface()
                    canvas.drawColor(
                        if (isDarkSurface) CardLayout.PAPER_OBSIDIAN_COLOR.toInt()
                        else CardLayout.CARD_BASE_COLOR.toInt()
                    )
                    val outputState = state.copy(canvas = CanvasSpec.Custom(width, finalHeight))
                    if (state.backgroundVisible) {
                        drawBackground(canvas, outputState, width, finalHeight)
                        PaperTexturePainter.drawArchetypeOrnaments(
                            canvas = canvas,
                            archetype = outputState.archetype,
                            width = width.toFloat(),
                            height = finalHeight.toFloat(),
                            insets = outputState.contentInsets,
                            accentColor = outputState.accentColor,
                            isDark = isDarkSurface,
                            textBlocks = outputState.textBlocks,
                        )
                    }
                    outputState.textBlocks.forEach { block ->
                        val rasterized = markdownBitmaps[block.id]
                        if (rasterized != null) {
                            drawRasterizedBlock(
                                canvas = canvas,
                                block = block,
                                bitmap = rasterized,
                                width = width,
                                height = finalHeight,
                                insets = outputState.contentInsets,
                                bodyExtraLeftRatio = outputState.archetype.bodyLeftExtraInset,
                            )
                        } else {
                            drawTextBlock(
                                canvas,
                                block,
                                width,
                                finalHeight,
                                outputState.contentInsets,
                                bodyExtraLeftRatio = outputState.archetype.bodyLeftExtraInset,
                            )
                        }
                    }
                    outputState.annotations.forEach { annotation ->
                        drawAnnotation(canvas, annotation, width, finalHeight)
                    }
                    bitmap
                } catch (failure: Throwable) {
                    bitmap.recycle()
                    throw failure
                }
            }
        } finally {
            markdownBitmaps.values.forEach { it.recycle() }
        }
    }

    private fun drawRasterizedBlock(
        canvas: Canvas,
        block: TextBlock,
        bitmap: Bitmap,
        width: Int,
        height: Int,
        insets: ContentInsets,
        bodyExtraLeftRatio: Float = 0f,
    ) {
        val extraLeft = if (block.id.startsWith(com.wanbaohe.textcard.domain.model.TextCardDocument.ROLE_BODY)) {
            width * bodyExtraLeftRatio
        } else 0f
        val leftInset = (width * insets.left).coerceAtMost(width * 0.3f) + extraLeft
        val left = leftInset + block.offsetX * width
        val top = width * block.baseTopRatio + block.offsetY * height
        canvas.save()
        canvas.translate(left, top)
        canvas.applyElementTransform(block, bitmap.width.toFloat(), bitmap.height.toFloat())
        canvas.drawBitmap(bitmap, 0f, 0f, BitmapPaint)
        canvas.restore()
    }

    private suspend fun drawBackground(
        canvas: Canvas,
        state: TextCardRenderState,
        width: Int,
        height: Int,
    ) {
        val alpha = (state.backgroundOpacity.coerceIn(0f, 1f) * 255).toInt()
        if (alpha == 0) return
        val checkpoint = canvas.saveLayerAlpha(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            alpha,
        )
        when (val background = state.background) {
            BackgroundSpec.None -> Unit
            is BackgroundSpec.Paper -> PaperTexturePainter.draw(
                canvas = canvas,
                context = context,
                kind = background.kind,
                width = width.toFloat(),
                height = height.toFloat(),
            )
            is BackgroundSpec.Gradient -> {
                drawGradient(canvas, background, width, height)
                PaperTexturePainter.drawFilmGrainOverlay(
                    canvas = canvas,
                    context = context,
                    width = width.toFloat(),
                    height = height.toFloat(),
                    isDark = background.isDarkSurface(),
                )
            }
            is BackgroundSpec.Image -> drawImageBackground(canvas, background, width, height)
            is BackgroundSpec.Stationery -> drawStationeryBackground(
                canvas,
                background,
                width,
                height,
            )
        }
        canvas.restoreToCount(checkpoint)
    }

    private fun drawGradient(
        canvas: Canvas,
        gradient: BackgroundSpec.Gradient,
        width: Int,
        height: Int,
    ) {
        val imageBitmap = ImageBitmap(width, height)
        val androidBitmap = imageBitmap.asAndroidBitmap()
        try {
            val composeCanvas = androidx.compose.ui.graphics.Canvas(imageBitmap)
            composeCanvas.drawMeshGradient(
                pointData = PointData(
                    points = gradient.toPointPairs(),
                    stepsX = MESH_RESOLUTION,
                    stepsY = MESH_RESOLUTION,
                ),
                size = Size(width.toFloat(), height.toFloat()),
                alpha = 1f,
            )
            canvas.drawBitmap(androidBitmap, 0f, 0f, BitmapPaint)
        } finally {
            androidBitmap.recycle()
        }
    }

    private suspend fun drawImageBackground(
        canvas: Canvas,
        image: BackgroundSpec.Image,
        width: Int,
        height: Int,
    ) {
        val source = imageGetter.getImage(data = image.uri, size = maxOf(width, height)) ?: return
        val scale = maxOf(
            width.toFloat() / source.width,
            height.toFloat() / source.height,
        ) * CardLayout.BACKGROUND_IMAGE_OVERSCAN
        val drawWidth = source.width * scale
        val drawHeight = source.height * scale
        val shiftX = image.offsetX * width
        val shiftY = image.offsetY * height
        val dest = RectF(
            (width - drawWidth) / 2f + shiftX,
            (height - drawHeight) / 2f + shiftY,
            (width + drawWidth) / 2f + shiftX,
            (height + drawHeight) / 2f + shiftY,
        )
        canvas.drawBitmap(source, null, dest, BitmapPaint)
    }

    private suspend fun drawStationeryBackground(
        canvas: Canvas,
        stationery: BackgroundSpec.Stationery,
        width: Int,
        height: Int,
    ) {
        val source = imageGetter.getImage(
            data = stationery.localPath ?: stationery.imageUrl,
            size = maxOf(width, height),
        ) ?: return
        val nineSlice = stationery.nineSlice
        if (stationery.usesNineSlice && nineSlice != null) {
            val sliceLayout = NineSliceGeometry.compute(
                srcWidth = source.width,
                srcHeight = source.height,
                dstWidth = width.toFloat(),
                dstHeight = height.toFloat(),
                spec = nineSlice,
            )
            if (sliceLayout != null) {
                drawNineSliceBitmap(
                    canvas = canvas,
                    source = source,
                    layout = sliceLayout,
                    middleMode = nineSlice.middleMode,
                    dstWidth = width.toFloat(),
                    dstHeight = height.toFloat(),
                )
                return
            }
        }
        if (stationery.longImageMode == LongImageMode.Tile) {
            val scale = width.toFloat() / source.width
            val tileHeight = source.height * scale
            var top = 0f
            while (top < height) {
                canvas.drawBitmap(
                    source,
                    null,
                    RectF(0f, top, width.toFloat(), top + tileHeight),
                    BitmapPaint,
                )
                top += tileHeight
            }
            return
        }
        val scale = maxOf(width.toFloat() / source.width, height.toFloat() / source.height)
        val drawWidth = source.width * scale
        val drawHeight = source.height * scale
        canvas.drawBitmap(
            source,
            null,
            RectF(
                (width - drawWidth) / 2f,
                (height - drawHeight) / 2f,
                (width + drawWidth) / 2f,
                (height + drawHeight) / 2f,
            ),
            BitmapPaint,
        )
    }

    private fun drawTextBlock(
        canvas: Canvas,
        block: TextBlock,
        width: Int,
        height: Int,
        insets: ContentInsets,
        bodyExtraLeftRatio: Float = 0f,
    ) {
        if (block.content.isBlank()) return
        val extraLeft = if (block.id.startsWith(com.wanbaohe.textcard.domain.model.TextCardDocument.ROLE_BODY)) {
            width * bodyExtraLeftRatio
        } else 0f
        val leftInset = (width * insets.left).coerceAtMost(width * 0.3f) + extraLeft
        val maxContentWidth = (width * block.widthRatio).toInt().coerceAtLeast(1)
        val left = leftInset + block.offsetX * width
        val top = width * block.baseTopRatio + block.offsetY * height
        val paint = block.createTextPaint(width)
        var layoutWidthUsed = maxContentWidth
        var layout = block.createTextLayout(width, layoutWidthUsed, paint)
        val contentWidth = if (block.widthManuallySet) {
            maxContentWidth
        } else {
            val maxLineWidth = (0 until layout.lineCount).maxOf { layout.getLineWidth(it) }
            val wrappedWidth = ceil(maxLineWidth).toInt().coerceAtLeast(1)
            if (wrappedWidth < maxContentWidth) {
                layoutWidthUsed = wrappedWidth
                layout = block.createTextLayout(width, layoutWidthUsed, paint)
            }
            wrappedWidth
        }
        val boxHeight = maxOf(layout.height.toFloat(), block.heightRatio * height)
        canvas.save()
        canvas.translate(left, top)
        canvas.applyElementTransform(block, contentWidth.toFloat(), boxHeight)
        if (block.backgroundColor != 0L) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = block.backgroundColor.toInt()
            }
            for (line in 0 until layout.lineCount) {
                canvas.drawRect(
                    layout.getLineLeft(line),
                    layout.getLineTop(line).toFloat(),
                    layout.getLineRight(line),
                    layout.getLineBottom(line).toFloat(),
                    bgPaint,
                )
            }
        }
        if (block.outlineWidthRatio > 0f) {
            val strokePaint = TextPaint(paint).apply {
                color = block.outlineColor.toInt()
                style = Paint.Style.STROKE
                strokeWidth = block.outlineWidthRatio * width
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }
            block.createTextLayout(width, layoutWidthUsed, strokePaint).draw(canvas)
        }
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawAnnotation(
        canvas: Canvas,
        annotation: TextCardAnnotation,
        width: Int,
        height: Int,
    ) {
        if (!annotation.transform.visible) return
        val checkpoint = canvas.saveLayerAlpha(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            (annotation.transform.alpha.coerceIn(0f, 1f) * 255).toInt(),
        )
        canvas.applyAnnotationTransform(annotation.transform, width, height)
        when (val type = annotation.type) {
            is TextCardAnnotationType.Text -> drawTextAnnotation(canvas, type.block, width)
            is TextCardAnnotationType.Draw -> {
                val layerBitmap = renderEditorStrokesBitmap(type.strokes, width, height)
                try {
                    canvas.drawBitmap(
                        layerBitmap,
                        null,
                        RectF(-width / 2f, -height / 2f, width / 2f, height / 2f),
                        BitmapPaint,
                    )
                } finally {
                    layerBitmap.recycle()
                }
            }
            is TextCardAnnotationType.Shape -> {
                drawEditorShape(canvas, type.spec, width.toFloat(), height.toFloat())
            }
        }
        canvas.restoreToCount(checkpoint)
    }

    private fun drawTextAnnotation(canvas: Canvas, block: TextBlock, width: Int) {
        val contentWidth = width * block.widthRatio
        val layoutWidth = contentWidth.toInt().coerceAtLeast(1)
        val layout = block.createTextLayout(width, layoutWidth)
        canvas.translate(-contentWidth / 2f, -layout.height / 2f)
        if (block.backgroundColor != 0L) {
            val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = block.backgroundColor.toInt()
            }
            for (line in 0 until layout.lineCount) {
                canvas.drawRect(
                    layout.getLineLeft(line),
                    layout.getLineTop(line).toFloat(),
                    layout.getLineRight(line),
                    layout.getLineBottom(line).toFloat(),
                    backgroundPaint,
                )
            }
        }
        if (block.outlineWidthRatio > 0f) {
            val outlinePaint = TextPaint(layout.paint).apply {
                color = block.outlineColor.toInt()
                style = Paint.Style.STROKE
                strokeWidth = block.outlineWidthRatio * width
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }
            block.createTextLayout(width, layoutWidth, outlinePaint).draw(canvas)
        }
        layout.draw(canvas)
    }

    private fun Canvas.applyAnnotationTransform(
        transform: LayerTransform,
        width: Int,
        height: Int,
    ) {
        translate(transform.centerX * width, transform.centerY * height)
        if (transform.rotation != 0f) rotate(transform.rotation)
        if (transform.scale != 1f) scale(transform.scale, transform.scale)
        if (transform.flipHorizontal) scale(-1f, 1f)
        if (transform.flipVertical) scale(1f, -1f)
    }

    private fun Canvas.applyElementTransform(
        transform: ElementTransform,
        contentWidth: Float,
        contentHeight: Float,
    ) {
        if (transform.rotation == 0f && transform.scale == 1f) return
        val centerX = contentWidth / 2f
        val centerY = contentHeight / 2f
        translate(centerX, centerY)
        if (transform.rotation != 0f) rotate(transform.rotation)
        if (transform.scale != 1f) scale(transform.scale, transform.scale)
        translate(-centerX, -centerY)
    }

    private fun drawNineSliceBitmap(
        canvas: Canvas,
        source: Bitmap,
        layout: NineSliceLayout,
        middleMode: NineSliceMiddleMode,
        dstWidth: Float,
        dstHeight: Float,
    ) {
        if (layout.srcTopHeight > 0 && layout.dstTopHeight > 0f) {
            canvas.drawBitmap(
                source,
                Rect(0, 0, layout.srcWidth, layout.srcTopHeight),
                RectF(0f, 0f, dstWidth, layout.dstTopHeight),
                BitmapPaint,
            )
        }
        if (layout.hasMiddle) {
            val srcMiddle = Rect(0, layout.srcMiddleTop, layout.srcWidth, layout.srcMiddleBottom)
            when (middleMode) {
                NineSliceMiddleMode.Stretch -> {
                    canvas.drawBitmap(
                        source,
                        srcMiddle,
                        RectF(0f, layout.dstMiddleTop, dstWidth, layout.dstMiddleBottom),
                        BitmapPaint,
                    )
                }
                NineSliceMiddleMode.Tile -> {
                    val checkpoint = canvas.save()
                    canvas.clipRect(0f, layout.dstMiddleTop, dstWidth, layout.dstMiddleBottom)
                    var top = layout.dstMiddleTop
                    while (top < layout.dstMiddleBottom) {
                        canvas.drawBitmap(
                            source,
                            srcMiddle,
                            RectF(0f, top, dstWidth, top + layout.middleTileHeight),
                            BitmapPaint,
                        )
                        top += layout.middleTileHeight
                    }
                    canvas.restoreToCount(checkpoint)
                }
            }
        }
        if (layout.srcBottomTop < layout.srcHeight && layout.dstBottomHeight > 0f) {
            canvas.drawBitmap(
                source,
                Rect(0, layout.srcBottomTop, layout.srcWidth, layout.srcHeight),
                RectF(0f, layout.dstMiddleBottom, dstWidth, dstHeight),
                BitmapPaint,
            )
        }
    }

    private companion object {
        val BitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }
}
