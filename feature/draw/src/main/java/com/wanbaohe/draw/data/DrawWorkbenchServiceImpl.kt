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

package com.wanbaohe.draw.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import com.t8rin.imagetoolbox.core.data.image.utils.drawBitmap
import com.t8rin.imagetoolbox.core.data.utils.safeConfig
import com.t8rin.imagetoolbox.core.data.utils.toSoftware
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImageScaler
import com.t8rin.imagetoolbox.core.domain.image.ImageTransformer
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.core.filters.domain.FilterProvider
import com.t8rin.imagetoolbox.core.filters.domain.model.Filter
import com.wanbaohe.core.domain.image.ImageMemoryBudget
import com.wanbaohe.core.ui.widget.editor.DrawBrushRegistry
import com.wanbaohe.core.ui.widget.editor.DrawBrushRenderContext
import com.wanbaohe.draw.domain.DrawBrush
import com.wanbaohe.draw.domain.DrawCanvasSource
import com.wanbaohe.draw.domain.DrawElement
import com.wanbaohe.draw.domain.DrawWorkbenchService
import com.wanbaohe.draw.domain.LoadedDrawImage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

internal class DrawWorkbenchServiceImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val imageGetter: ImageGetter<Bitmap>,
    private val imageScaler: ImageScaler<Bitmap>,
    private val imageTransformer: ImageTransformer<Bitmap>,
    private val filterProvider: FilterProvider<Bitmap>,
    private val memoryBudget: ImageMemoryBudget,
    private val brushRegistry: DrawBrushRegistry,
    dispatchersHolder: DispatchersHolder,
) : DrawWorkbenchService, DispatchersHolder by dispatchersHolder {

    override val maxWorkingPixels: Long
        get() = memoryBudget.maxWorkingPixels

    override val maxRenderSide: Int
        get() = memoryBudget.maxRenderSide

    override fun canRender(width: Int, height: Int): Boolean =
        memoryBudget.canRender(width, height)

    override fun clampToBudget(width: Int, height: Int): IntegerSize =
        memoryBudget.clampToBudget(width, height)

    override fun previewSize(width: Int, height: Int): IntegerSize =
        memoryBudget.previewSize(width, height)

    override suspend fun loadBaseImage(uri: Uri): Result<LoadedDrawImage> = withContext(ioDispatcher) {
        runCatching {
            val rawBounds = decodeUriBounds(uri)
            val data = imageGetter.getImage(
                uri = uri.toString(),
                originalSize = false,
            ) ?: error("Could not decode image: $uri")
            coroutineContext.ensureActive()

            val scaledPreview = ensureSoftwareBitmap(
                imageScaler.scaleUntilCanShow(data.image) ?: data.image
            )
            val maxPreview = memoryBudget.previewSize(scaledPreview.width, scaledPreview.height)
            val finalPreview = if (
                scaledPreview.width > maxPreview.width || scaledPreview.height > maxPreview.height
            ) {
                Bitmap.createScaledBitmap(scaledPreview, maxPreview.width, maxPreview.height, true)
            } else {
                scaledPreview
            }

            // 以原图未缩放边界结合预览方向推算真实输出分辨率（仅需一次解码）
            val orientedOriginal = resolveOrientedBounds(rawBounds, finalPreview)
            LoadedDrawImage(
                uri = uri,
                previewBitmap = finalPreview,
                originalWidth = orientedOriginal.width,
                originalHeight = orientedOriginal.height,
                imageFormat = data.imageInfo.imageFormat,
            )
        }
    }

    override suspend fun renderElement(
        element: DrawElement,
        targetCanvas: Canvas,
        canvasSize: IntegerSize,
        compositeSnapshot: () -> Bitmap,
    ) {
        val renderContext = DrawBrushRenderContext(
            targetCanvas = targetCanvas,
            canvasSize = canvasSize,
            compositeSnapshot = compositeSnapshot,
        )
        when (element) {
            is DrawElement.Ink -> {
                brushRegistry.render(
                    strategyId = DrawBrush.strategyIdForInk(element.stroke.brush),
                    context = renderContext,
                    payload = element.stroke,
                )
            }

            is DrawElement.Plugin -> {
                brushRegistry.render(
                    strategyId = element.strategyId,
                    context = renderContext,
                    payload = element.pathPaint,
                )
            }
        }
    }

    override suspend fun applyFilters(
        bitmap: Bitmap,
        filters: List<Filter<*>>,
    ): Bitmap? = withContext(defaultDispatcher) {
        if (filters.isEmpty()) return@withContext bitmap
        imageTransformer.transform(
            image = bitmap,
            transformations = filters.map(filterProvider::filterToTransformation),
        )?.toSoftware()
    }

    override suspend fun renderExportBitmap(
        source: DrawCanvasSource,
        elements: List<DrawElement>,
    ): Result<Bitmap> = withContext(defaultDispatcher) {
        runCatching {
            val baseBitmap: Bitmap = when (source) {
                is DrawCanvasSource.Blank -> {
                    memoryBudget.requireCanRender(source.width, source.height)
                    createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).apply {
                        setHasAlpha(true)
                        source.backgroundColorArgb?.let(::eraseColor)
                    }
                }

                is DrawCanvasSource.Image -> {
                    val targetSize = if (memoryBudget.canRender(source.width, source.height)) {
                        IntegerSize(source.width, source.height)
                    } else {
                        memoryBudget.clampToBudget(source.width, source.height)
                    }
                    memoryBudget.requireCanRender(targetSize.width, targetSize.height)
                    val loaded = if (
                        targetSize.width == source.width && targetSize.height == source.height
                    ) {
                        imageGetter.getImage(data = source.uri.toString(), originalSize = true)
                    } else {
                        imageGetter.getImage(data = source.uri.toString(), size = targetSize)
                    } ?: error("Could not load source image for export")
                    ensureSoftwareBitmap(loaded)
                }
            }

            coroutineContext.ensureActive()
            val canvasSize = IntegerSize(baseBitmap.width, baseBitmap.height)
            if (elements.isEmpty()) {
                return@runCatching baseBitmap
            }

            val strokesOverlay = createBitmap(
                width = canvasSize.width,
                height = canvasSize.height,
                config = Bitmap.Config.ARGB_8888,
            ).apply { setHasAlpha(true) }

            val overlayCanvas = Canvas(strokesOverlay)
            val snapshotProvider: () -> Bitmap = {
                createBitmap(
                    width = canvasSize.width,
                    height = canvasSize.height,
                    config = baseBitmap.safeConfig.toSoftware(),
                ).applyCanvas {
                    drawBitmap(baseBitmap)
                    drawBitmap(strokesOverlay)
                }
            }

            for (element in elements) {
                coroutineContext.ensureActive()
                renderElement(
                    element = element,
                    targetCanvas = overlayCanvas,
                    canvasSize = canvasSize,
                    compositeSnapshot = snapshotProvider,
                )
            }

            val output = createBitmap(
                width = canvasSize.width,
                height = canvasSize.height,
                config = Bitmap.Config.ARGB_8888,
            ).apply {
                setHasAlpha(true)
                applyCanvas {
                    drawBitmap(baseBitmap)
                    drawBitmap(strokesOverlay)
                }
            }
            strokesOverlay.recycle()
            output
        }
    }

    private fun decodeUriBounds(uri: Uri): IntegerSize? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(stream, null, options)
            if (options.outWidth > 0 && options.outHeight > 0) {
                IntegerSize(options.outWidth, options.outHeight)
            } else {
                null
            }
        }
    }.getOrNull()

    private fun resolveOrientedBounds(
        rawBounds: IntegerSize?,
        preview: Bitmap,
    ): IntegerSize {
        if (rawBounds == null) return IntegerSize(preview.width, preview.height)
        val previewRatio = preview.width.toFloat() / preview.height.coerceAtLeast(1)
        val rawRatio = rawBounds.width.toFloat() / rawBounds.height.coerceAtLeast(1)
        val swappedRatio = rawBounds.height.toFloat() / rawBounds.width.coerceAtLeast(1)
        return if (abs(swappedRatio - previewRatio) + 0.02f < abs(rawRatio - previewRatio)) {
            IntegerSize(rawBounds.height, rawBounds.width)
        } else {
            rawBounds
        }
    }

    private fun ensureSoftwareBitmap(bitmap: Bitmap): Bitmap {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap.toSoftware()
        } else {
            bitmap
        }
    }
}
