/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.imagestitch.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import com.shifenmiao.common.di.OpenCVInitializer
import com.shifenmiao.common.image.ImageBoundsReader
import com.t8rin.imagetoolbox.core.data.image.utils.drawBitmap
import com.t8rin.imagetoolbox.core.data.utils.aspectRatio
import com.t8rin.imagetoolbox.core.data.utils.getSuitableConfig
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImagePreviewCreator
import com.t8rin.imagetoolbox.core.domain.image.ImageScaler
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.ImageTransformer
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.ImageWithSize
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.image.model.withSize
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.core.filters.domain.FilterProvider
import com.t8rin.imagetoolbox.core.filters.domain.model.Filter
import com.t8rin.imagetoolbox.core.filters.domain.model.createFilter
import com.t8rin.imagetoolbox.core.filters.domain.model.enums.FadeSide
import com.t8rin.imagetoolbox.core.filters.domain.model.params.SideFadeParams
import com.t8rin.imagetoolbox.core.settings.domain.SettingsProvider
import com.wanbaohe.imagestitch.domain.CombiningParams
import com.wanbaohe.imagestitch.domain.ImageCombiner
import com.wanbaohe.imagestitch.domain.StitchAlignment
import com.wanbaohe.imagestitch.domain.StitchMode
import com.wanbaohe.imagestitch.domain.StitchSeamStyle
import com.wanbaohe.imagestitch.domain.StitchDimensionMath
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.absoluteValue
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal class AndroidImageCombiner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val openCVInitializer: OpenCVInitializer,
    private val imageScaler: ImageScaler<Bitmap>,
    private val imageGetter: ImageGetter<Bitmap>,
    private val imageTransformer: ImageTransformer<Bitmap>,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val filterProvider: FilterProvider<Bitmap>,
    private val imagePreviewCreator: ImagePreviewCreator<Bitmap>,
    settingsProvider: SettingsProvider,
    dispatchersHolder: DispatchersHolder
) : DispatchersHolder by dispatchersHolder, ImageCombiner<Bitmap> {

    private val _settingsState = settingsProvider.settingsState
    private val settingsState get() = _settingsState.value

    private data class DedupPlan(
        val totalSize: IntegerSize,
        val bitmaps: List<Bitmap>,
        val seams: List<ScreenshotOverlapDetector.SeamMatch>,
    )

    private fun buildDedupPlan(
        bitmaps: List<Bitmap>,
        combiningParams: CombiningParams,
    ): DedupPlan {
        if (bitmaps.isEmpty()) {
            return DedupPlan(IntegerSize(1, 1), emptyList(), emptyList())
        }
        val maxW = bitmaps.maxOf { it.width }.coerceAtLeast(1)
        val seams = mutableListOf<ScreenshotOverlapDetector.SeamMatch>()
        var totalHeight = bitmaps[0].height
        for (i in 0 until bitmaps.lastIndex) {
            val raw = ScreenshotOverlapDetector.detectVerticalOverlap(bitmaps[i], bitmaps[i + 1])
            val userDelta = combiningParams.seamAdjustments.getOrNull(i) ?: 0
            val maxOverlap = (min(bitmaps[i].height, bitmaps[i + 1].height) * 0.85f).toInt()
            val adjustedOverlap = (raw.overlapPx + userDelta).coerceIn(0, maxOverlap)
            val adjustedTopCrop = raw.topCropPx.coerceIn(0, adjustedOverlap)
            seams.add(
                raw.copy(
                    overlapPx = adjustedOverlap,
                    topCropPx = adjustedTopCrop,
                )
            )
            totalHeight += (bitmaps[i + 1].height - adjustedOverlap).coerceAtLeast(1)
        }
        return DedupPlan(
            totalSize = IntegerSize(maxW, totalHeight.coerceAtLeast(1)),
            bitmaps = bitmaps,
            seams = seams,
        )
    }

    private suspend fun decodeImage(uri: String, maxInputDim: Int?): Bitmap? {
        return if (maxInputDim != null) {
            imageGetter.getImage(data = uri, size = maxInputDim)
        } else {
            imageGetter.getImage(data = uri, originalSize = true)
        }
    }

    override suspend fun combineImages(
        imageUris: List<String>,
        combiningParams: CombiningParams,
        imageScale: Float,
        onProgress: (Int) -> Unit
    ): Pair<Bitmap, ImageInfo> = combineImagesInternal(
        imageUris = imageUris,
        combiningParams = combiningParams,
        imageScale = imageScale,
        maxInputDim = null,
        maxCanvasDim = null,
        onProgress = onProgress,
    )

    /**
     * 统一拼接实现：
     * - 导出模式（[maxInputDim] = null, [maxCanvasDim] = null）：全尺寸原图拼接，
     *   返回的 [ImageInfo] 严格使用实际渲染的 `canvasW`/`canvasH`，防止压缩器重新放大；
     * - 预览模式（传入 [maxInputDim] 与 [maxCanvasDim]）：单遍限尺寸解码、单遍 OpenCV 去重，
     *   并在创建画布前按 [maxCanvasDim] 缩放画布尺寸，不先分配全尺寸大图；同时通过
     *   [onEstimatedExportSize] 回调真实 100% 导出尺寸（基于原始文件头分辨率推算）。
     */
    private suspend fun combineImagesInternal(
        imageUris: List<String>,
        combiningParams: CombiningParams,
        imageScale: Float,
        maxInputDim: Int?,
        maxCanvasDim: Int?,
        onEstimatedExportSize: ((IntegerSize) -> Unit)? = null,
        onProgress: (Int) -> Unit,
    ): Pair<Bitmap, ImageInfo> = withContext(defaultDispatcher) {
        suspend fun getImageData(
            imagesUris: List<String>,
            isHorizontal: Boolean,
            activeParams: CombiningParams,
        ): Pair<Bitmap, ImageInfo> {
            val isStripSeamDecorated = activeParams.stitchMode.gridCellsCount() == 0
            val spacingPx = activeParams.effectiveSpacingPx()
            val useDedup = !isHorizontal &&
                combiningParams.stitchMode == StitchMode.Vertical &&
                combiningParams.autoDedupOverlap &&
                imagesUris.size >= 2

            if (useDedup && openCVInitializer.ensureInitialized()) {
                val loadedPairs = imagesUris.mapNotNull { uri ->
                    decodeImage(uri = uri, maxInputDim = maxInputDim)?.let { bmp -> uri to bmp }
                }
                val loaded = loadedPairs.map { it.second }
                val maxWidth = loaded.maxOfOrNull { it.width } ?: 1
                val scaledBitmaps = loaded.map { image ->
                    if (combiningParams.scaleSmallImagesToLarge && image.width != maxWidth) {
                        image.upscale(isHorizontal = false, size = IntegerSize(maxWidth, image.height))
                    } else {
                        image
                    }
                }
                val plan = buildDedupPlan(scaledBitmaps, combiningParams)
                val rawW = plan.totalSize.width.coerceAtLeast(1)
                val rawH = plan.totalSize.height.coerceAtLeast(1)

                if (onEstimatedExportSize != null && loadedPairs.isNotEmpty()) {
                    val origBounds = loadedPairs.map { (uri, bmp) ->
                        ImageBoundsReader.readOriginalSize(context, uri) ?: IntegerSize(bmp.width, bmp.height)
                    }
                    val origMaxW = origBounds.maxOf { it.width }.coerceAtLeast(1)
                    val normalizedOrigHeights = origBounds.map { b ->
                        if (combiningParams.scaleSmallImagesToLarge && b.width != origMaxW && b.width > 0) {
                            (b.height.toFloat() * origMaxW / b.width.toFloat()).roundToInt().coerceAtLeast(1)
                        } else {
                            b.height.coerceAtLeast(1)
                        }
                    }
                    var estH = normalizedOrigHeights.first()
                    for (i in 0 until normalizedOrigHeights.lastIndex) {
                        val previewNextH = plan.bitmaps.getOrNull(i + 1)?.height?.coerceAtLeast(1) ?: 1
                        val overlapRatio = (plan.seams.getOrNull(i)?.overlapPx ?: 0).toFloat() / previewNextH.toFloat()
                        val estOverlap = (normalizedOrigHeights[i + 1] * overlapRatio).roundToInt()
                            .coerceIn(0, (normalizedOrigHeights[i + 1] * 0.85f).toInt())
                        estH += (normalizedOrigHeights[i + 1] - estOverlap).coerceAtLeast(1)
                    }
                    onEstimatedExportSize(IntegerSize(origMaxW, estH.coerceAtLeast(1)))
                }

                val effectiveScale = computeEffectiveCanvasScale(
                    rawW = rawW,
                    rawH = rawH,
                    imageScale = imageScale,
                    maxCanvasDim = maxCanvasDim,
                )
                val canvasW = (rawW * effectiveScale).toInt().coerceAtLeast(1)
                val canvasH = (rawH * effectiveScale).toInt().coerceAtLeast(1)

                val bitmap = createBitmap(
                    width = canvasW,
                    height = canvasH,
                    config = getSuitableConfig()
                ).applyCanvas {
                    drawColor(Color.Transparent.toArgb(), PorterDuff.Mode.CLEAR)
                    drawColor(combiningParams.backgroundColor)
                    if (effectiveScale < 0.999f) {
                        scale(effectiveScale, effectiveScale)
                    }

                    var currentBottom = 0
                    plan.bitmaps.forEachIndexed { i, bmp ->
                        val left = when (combiningParams.alignment) {
                            StitchAlignment.Start -> 0
                            StitchAlignment.Center -> (rawW - bmp.width) / 2
                            StitchAlignment.End -> rawW - bmp.width
                        }
                        if (i == 0) {
                            drawBitmap(bmp, left.toFloat(), 0f)
                            currentBottom = bmp.height
                        } else {
                            val seam = plan.seams[i - 1]
                            val srcTop = seam.topCropPx.coerceIn(0, (bmp.height - 1).coerceAtLeast(0))
                            val dstTop = (currentBottom - (seam.overlapPx - srcTop)).coerceAtLeast(0)
                            val drawH = (bmp.height - srcTop).coerceAtLeast(1)
                            val srcRect = Rect(0, srcTop, bmp.width, bmp.height)
                            val dstRect = Rect(left, dstTop, left + bmp.width, dstTop + drawH)
                            drawBitmap(bmp, srcRect, dstRect, null)
                            currentBottom = dstTop + drawH
                        }
                        onProgress(i + 1)
                    }
                }
                // ImageInfo 必须返回实际 bitmap 尺寸(canvasW/canvasH)，避免压缩器按 rawW/rawH 重新放大
                return bitmap to ImageInfo(
                    width = canvasW,
                    height = canvasH,
                    imageFormat = ImageFormat.Png.Lossless
                )
            }

            val (size, images) = calculateCombinedImageDimensionsAndBitmaps(
                imageUris = imagesUris,
                isHorizontal = isHorizontal,
                scaleSmallImagesToLarge = activeParams.scaleSmallImagesToLarge,
                imageSpacing = spacingPx,
                maxInputDim = maxInputDim,
            )

            val bitmaps = images.map { image ->
                if (
                    combiningParams.scaleSmallImagesToLarge && image.shouldUpscale(
                        isHorizontal = isHorizontal,
                        size = size
                    )
                ) {
                    image.upscale(isHorizontal, size)
                } else image
            }

            val rawW = size.width.coerceAtLeast(1)
            val rawH = size.height.coerceAtLeast(1)
            val effectiveScale = computeEffectiveCanvasScale(
                rawW = rawW,
                rawH = rawH,
                imageScale = imageScale,
                maxCanvasDim = maxCanvasDim,
            )
            val canvasW = (rawW * effectiveScale).toInt().coerceAtLeast(1)
            val canvasH = (rawH * effectiveScale).toInt().coerceAtLeast(1)

            val bitmap = createBitmap(
                width = canvasW,
                height = canvasH,
                config = getSuitableConfig()
            ).applyCanvas {
                drawColor(Color.Transparent.toArgb(), PorterDuff.Mode.CLEAR)
                drawColor(combiningParams.backgroundColor)
                if (effectiveScale < 0.999f) {
                    scale(effectiveScale, effectiveScale)
                }

                var pos = 0
                val placedSpans = mutableListOf<Pair<Int, Int>>()
                for (i in bitmaps.indices) {
                    var bmp = bitmaps[i]

                    spacingPx.takeIf { it < 0 && activeParams.fadingEdgesMode != null }
                        ?.let {
                            val space = spacingPx.absoluteValue
                            val bottomFilter = createFilter<SideFadeParams, Filter.SideFade>(
                                SideFadeParams.Absolute(
                                    side = if (isHorizontal) {
                                        FadeSide.End
                                    } else FadeSide.Bottom,
                                    size = space
                                )
                            )
                            val topFilter = createFilter<SideFadeParams, Filter.SideFade>(
                                SideFadeParams.Absolute(
                                    side = if (isHorizontal) {
                                        FadeSide.Start
                                    } else FadeSide.Top,
                                    size = space
                                )
                            )
                            val filters = if (activeParams.fadingEdgesMode == 0) {
                                when (i) {
                                    0 -> listOf()
                                    else -> listOf(topFilter)
                                }
                            } else {
                                when (i) {
                                    0 -> listOf(bottomFilter)
                                    bitmaps.lastIndex -> listOf(topFilter)
                                    else -> listOf(topFilter, bottomFilter)
                                }
                            }.map {
                                filterProvider.filterToTransformation(it)
                            }

                            imageTransformer.transform(bmp, filters)?.let { bmp = it }
                        }

                    if (isHorizontal) {
                        drawBitmap(
                            bitmap = bmp,
                            left = pos.toFloat(),
                            top = when (activeParams.alignment) {
                                StitchAlignment.Start -> 0f
                                StitchAlignment.Center -> (rawH - bmp.height) / 2f
                                StitchAlignment.End -> (rawH - bmp.height).toFloat()
                            }
                        )
                    } else {
                        drawBitmap(
                            bitmap = bmp,
                            left = when (activeParams.alignment) {
                                StitchAlignment.Start -> 0f
                                StitchAlignment.Center -> (rawW - bmp.width) / 2f
                                StitchAlignment.End -> (rawW - bmp.width).toFloat()
                            },
                            top = pos.toFloat()
                        )
                    }
                    placedSpans.add(pos to pos + (if (isHorizontal) bmp.width else bmp.height))
                    pos += if (isHorizontal) {
                        (bmp.width + spacingPx).coerceAtLeast(1)
                    } else (bmp.height + spacingPx).coerceAtLeast(1)

                    onProgress(i + 1)
                }
                if (isStripSeamDecorated) {
                    drawSeamDecorations(
                        canvas = this,
                        spans = placedSpans,
                        isHorizontal = isHorizontal,
                        crossSize = if (isHorizontal) height else width,
                        params = activeParams,
                    )
                }
            }

            return bitmap to ImageInfo(
                width = canvasW,
                height = canvasH,
                imageFormat = ImageFormat.Png.Lossless
            )
        }

        val stripParams = if (combiningParams.stitchMode.gridCellsCount() > 0) {
            combiningParams.copy(
                spacing = combiningParams.effectiveSpacingPx(),
                seamStyle = StitchSeamStyle.BREATHING,
            )
        } else combiningParams

        if (combiningParams.stitchMode.gridCellsCount().let { !(it == 0 || it > imageUris.size) }) {
            combineImagesInternal(
                imageUris = distributeImages(
                    images = imageUris,
                    cellCount = combiningParams.stitchMode.gridCellsCount()
                ).mapNotNull { images ->
                    val data = getImageData(
                        imagesUris = images,
                        isHorizontal = combiningParams.stitchMode.isHorizontal(),
                        activeParams = stripParams,
                    )
                    shareProvider.cacheImage(
                        image = data.first,
                        imageInfo = data.second
                    )
                },
                combiningParams = stripParams.copy(
                    stitchMode = when (combiningParams.stitchMode) {
                        is StitchMode.Grid.Horizontal -> StitchMode.Vertical
                        else -> StitchMode.Horizontal
                    },
                    autoDedupOverlap = false,
                ),
                imageScale = imageScale,
                maxInputDim = maxInputDim,
                maxCanvasDim = maxCanvasDim,
                onProgress = onProgress,
            )
        } else {
            getImageData(
                imagesUris = imageUris,
                isHorizontal = combiningParams.stitchMode.isHorizontal(),
                activeParams = stripParams,
            )
        }
    }

    private fun computeEffectiveCanvasScale(
        rawW: Int,
        rawH: Int,
        imageScale: Float,
        maxCanvasDim: Int?,
    ): Float {
        val base = imageScale.coerceIn(0.05f, 1f)
        if (maxCanvasDim == null) return base
        val maxSide = max(rawW, rawH).coerceAtLeast(1).toFloat()
        val capScale = min(1f, maxCanvasDim.toFloat() / maxSide)
        return min(base, capScale)
    }

    /**
     * 仅基于文件头尺寸（零像素内存分配）计算非去重模式下的真实 100% 导出尺寸。
     */
    private fun calculateBoundsOnlyDimensions(
        imageUris: List<String>,
        combiningParams: CombiningParams,
    ): IntegerSize? {
        val allBounds = imageUris.map { uri ->
            ImageBoundsReader.readOriginalSize(context, uri) ?: return null
        }
        return StitchDimensionMath.calculateDimensions(allBounds, combiningParams)
    }

    private fun distributeBounds(
        items: List<IntegerSize>,
        cellCount: Int,
    ): List<List<IntegerSize>> {
        val perCell = items.size / cellCount
        val rem = items.size % cellCount
        val counts = MutableList(cellCount) { perCell }
        for (i in 0 until rem) counts[i] += 1
        var offset = 0
        return counts.map { count ->
            items.subList(offset, offset + count).also { offset += count }
        }
    }

    override suspend fun calculateCombinedImageDimensions(
        imageUris: List<String>,
        combiningParams: CombiningParams
    ): IntegerSize {
        if (combiningParams.stitchMode == StitchMode.Vertical &&
            combiningParams.autoDedupOverlap &&
            imageUris.size >= 2 &&
            openCVInitializer.ensureInitialized()
        ) {
            val loaded = imageUris.mapNotNull { uri ->
                imageGetter.getImage(data = uri, originalSize = true)
            }
            val maxWidth = loaded.maxOfOrNull { it.width } ?: 1
            val scaledBitmaps = loaded.map { image ->
                if (combiningParams.scaleSmallImagesToLarge && image.width != maxWidth) {
                    image.upscale(isHorizontal = false, size = IntegerSize(maxWidth, image.height))
                } else {
                    image
                }
            }
            return buildDedupPlan(scaledBitmaps, combiningParams).totalSize
        }

        calculateBoundsOnlyDimensions(imageUris, combiningParams)?.let { return it }

        return if (combiningParams.stitchMode.gridCellsCount()
                .let { it == 0 || it > imageUris.size }
        ) {
            calculateCombinedImageDimensionsAndBitmaps(
                imageUris = imageUris,
                isHorizontal = combiningParams.stitchMode.isHorizontal(),
                scaleSmallImagesToLarge = combiningParams.scaleSmallImagesToLarge,
                imageSpacing = combiningParams.effectiveSpacingPx(),
                maxInputDim = null,
            ).first
        } else {
            val isHorizontalGrid = combiningParams.stitchMode.isHorizontal()
            var size = IntegerSize(0, 0)
            distributeImages(
                images = imageUris,
                cellCount = combiningParams.stitchMode.gridCellsCount()
            ).forEach { images ->
                calculateCombinedImageDimensionsAndBitmaps(
                    imageUris = images,
                    isHorizontal = !isHorizontalGrid,
                    scaleSmallImagesToLarge = combiningParams.scaleSmallImagesToLarge,
                    imageSpacing = combiningParams.effectiveSpacingPx(),
                    maxInputDim = null,
                ).first.let { newSize ->
                    size = if (isHorizontalGrid) {
                        size.copy(
                            height = size.height + newSize.height,
                            width = max(newSize.width, size.width)
                        )
                    } else {
                        size.copy(
                            height = max(newSize.height, size.height),
                            width = size.width + newSize.width,
                        )
                    }
                }
            }
            IntegerSize(
                width = size.width.coerceAtLeast(1),
                height = size.height.coerceAtLeast(1)
            )
        }
    }

    private suspend fun calculateCombinedImageDimensionsAndBitmaps(
        imageUris: List<String>,
        isHorizontal: Boolean,
        scaleSmallImagesToLarge: Boolean,
        imageSpacing: Int,
        maxInputDim: Int?,
    ): Pair<IntegerSize, List<Bitmap>> = withContext(defaultDispatcher) {
        var w = 0
        var h = 0
        var maxHeight = 0
        var maxWidth = 0
        val drawables = imageUris.mapNotNull { uri ->
            decodeImage(
                uri = uri,
                maxInputDim = maxInputDim,
            )?.apply {
                maxWidth = max(maxWidth, width)
                maxHeight = max(maxHeight, height)
            }
        }

        drawables.forEachIndexed { index, image ->
            val width = image.width
            val height = image.height

            val spacing = if (index != drawables.lastIndex) imageSpacing else 0

            if (scaleSmallImagesToLarge && image.shouldUpscale(
                    isHorizontal = isHorizontal,
                    size = IntegerSize(maxWidth, maxHeight)
                )
            ) {
                val targetHeight: Int
                val targetWidth: Int

                if (isHorizontal) {
                    targetHeight = maxHeight
                    targetWidth = (targetHeight * image.aspectRatio).toInt()
                } else {
                    targetWidth = maxWidth
                    targetHeight = (targetWidth / image.aspectRatio).toInt()
                }
                if (isHorizontal) {
                    w += (targetWidth + spacing).coerceAtLeast(1)
                } else {
                    h += (targetHeight + spacing).coerceAtLeast(1)
                }
            } else {
                if (isHorizontal) {
                    w += (width + spacing).coerceAtLeast(1)
                } else {
                    h += (height + spacing).coerceAtLeast(1)
                }
            }
        }

        if (isHorizontal) {
            h = maxHeight
        } else {
            w = maxWidth
        }

        IntegerSize(
            width = w.coerceAtLeast(1),
            height = h.coerceAtLeast(1)
        ) to drawables
    }

    private fun distributeImages(
        images: List<String>,
        cellCount: Int
    ): List<List<String>> {
        val imageCount = images.size
        val imagesPerRow = imageCount / cellCount
        val remainingImages = imageCount % cellCount

        val result = MutableList(cellCount) { imagesPerRow }

        for (i in 0 until remainingImages) {
            result[i] += 1
        }

        var offset = 0
        return result.map { count ->
            images.subList(
                fromIndex = offset,
                toIndex = offset + count
            ).also {
                offset += count
            }
        }
    }

    override suspend fun createCombinedImagesPreview(
        imageUris: List<String>,
        combiningParams: CombiningParams,
        imageFormat: ImageFormat,
        quality: Quality,
        onGetByteCount: (Int) -> Unit
    ): ImageWithSize<Bitmap?> = withContext(defaultDispatcher) {
        if (!settingsState.generatePreviews) {
            val imageSize = calculateCombinedImageDimensions(
                imageUris = imageUris,
                combiningParams = combiningParams
            )
            return@withContext null withSize imageSize
        }

        var dedupExportSize: IntegerSize? = null
        // 单遍限尺寸解码 + 直接按 <=3600px 画布分配；真实导出尺寸通过文件头尺寸单独计算，与预览图完全解耦
        combineImagesInternal(
            imageUris = imageUris,
            combiningParams = combiningParams,
            imageScale = 1f,
            maxInputDim = 1280,
            maxCanvasDim = 3600,
            onEstimatedExportSize = { dedupExportSize = it },
            onProgress = {},
        ).let { (image, imageInfo) ->
            val realExportSize = dedupExportSize
                ?: calculateBoundsOnlyDimensions(imageUris, combiningParams)
                ?: IntegerSize(imageInfo.width, imageInfo.height)
            return@let imagePreviewCreator.createPreview(
                image = image,
                imageInfo = imageInfo.copy(
                    width = image.width,
                    height = image.height,
                    imageFormat = imageFormat,
                    quality = quality,
                ),
                transformations = emptyList(),
                onGetByteCount = onGetByteCount
            ) withSize realExportSize
        }
    }

    private fun drawSeamDecorations(
        canvas: android.graphics.Canvas,
        spans: List<Pair<Int, Int>>,
        isHorizontal: Boolean,
        crossSize: Int,
        params: CombiningParams,
    ) {
        if (spans.size < 2 || crossSize <= 0) return
        if (params.seamStyle != StitchSeamStyle.FILM && params.seamStyle != StitchSeamStyle.LINE) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF()
        for (i in 0 until spans.lastIndex) {
            val gapStart = spans[i].second.toFloat()
            val gapEnd = spans[i + 1].first.toFloat()
            val gap = gapEnd - gapStart
            if (gap <= 0f) continue
            when (params.seamStyle) {
                StitchSeamStyle.FILM -> {
                    paint.style = Paint.Style.FILL
                    paint.color = params.seamBandColor
                    if (isHorizontal) {
                        rect.set(gapStart, 0f, gapEnd, crossSize.toFloat())
                    } else {
                        rect.set(0f, gapStart, crossSize.toFloat(), gapEnd)
                    }
                    canvas.drawRect(rect, paint)

                    paint.color = params.seamHoleColor
                    val bandThickness = gap
                    val holeThickness = bandThickness * 0.46f
                    val holeLength = holeThickness * 0.78f
                    val pitch = holeLength * 2.05f
                    val count = (crossSize.toFloat() / pitch).toInt().coerceAtLeast(1)
                    val spanUsed = (count - 1) * pitch + holeLength
                    val marginStart = ((crossSize - spanUsed) / 2f).coerceAtLeast(4f)
                    val bandCenter = (gapStart + gapEnd) / 2f
                    val rx = bandThickness * 0.12f
                    for (k in 0 until count) {
                        val alongStart = marginStart + k * pitch
                        if (alongStart + holeLength > crossSize - 2f) break
                        if (isHorizontal) {
                            rect.set(
                                bandCenter - holeThickness / 2f,
                                alongStart,
                                bandCenter + holeThickness / 2f,
                                alongStart + holeLength,
                            )
                        } else {
                            rect.set(
                                alongStart,
                                bandCenter - holeThickness / 2f,
                                alongStart + holeLength,
                                bandCenter + holeThickness / 2f,
                            )
                        }
                        canvas.drawRoundRect(rect, rx, rx, paint)
                    }
                }

                StitchSeamStyle.LINE -> {
                    paint.color = params.seamLineColor
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = (gap * 0.25f).coerceIn(1.5f, 6f)
                    val center = (gapStart + gapEnd) / 2f
                    if (isHorizontal) {
                        canvas.drawLine(center, crossSize * 0.02f, center, crossSize * 0.98f, paint)
                    } else {
                        canvas.drawLine(crossSize * 0.02f, center, crossSize * 0.98f, center, paint)
                    }
                }

            }
        }
    }

    private fun Bitmap.shouldUpscale(
        isHorizontal: Boolean,
        size: IntegerSize
    ): Boolean {
        return if (isHorizontal) this.height != size.height
        else this.width != size.width
    }

    private suspend fun Bitmap.upscale(
        isHorizontal: Boolean,
        size: IntegerSize
    ): Bitmap {
        return if (isHorizontal) {
            createScaledBitmap(
                width = (size.height * aspectRatio).toInt(),
                height = size.height
            )
        } else {
            createScaledBitmap(
                width = size.width,
                height = (size.width / aspectRatio).toInt()
            )
        }
    }

    private suspend fun Bitmap.createScaledBitmap(
        width: Int,
        height: Int
    ): Bitmap = imageScaler.scaleImage(
        image = this,
        width = width,
        height = height
    )

}
