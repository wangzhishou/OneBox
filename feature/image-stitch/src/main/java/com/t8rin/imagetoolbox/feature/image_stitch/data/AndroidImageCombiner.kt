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

package com.t8rin.imagetoolbox.feature.image_stitch.data

import android.graphics.Bitmap
import android.graphics.PorterDuff
import android.graphics.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import com.shifenmiao.common.di.OpenCVInitializer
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
import com.t8rin.imagetoolbox.feature.image_stitch.domain.CombiningParams
import com.t8rin.imagetoolbox.feature.image_stitch.domain.ImageCombiner
import com.t8rin.imagetoolbox.feature.image_stitch.domain.StitchAlignment
import com.t8rin.imagetoolbox.feature.image_stitch.domain.StitchMode
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.absoluteValue
import kotlin.math.max
import kotlin.math.min

internal class AndroidImageCombiner @Inject constructor(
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

    override suspend fun combineImages(
        imageUris: List<String>,
        combiningParams: CombiningParams,
        imageScale: Float,
        onProgress: (Int) -> Unit
    ): Pair<Bitmap, ImageInfo> = withContext(defaultDispatcher) {
        suspend fun getImageData(
            imagesUris: List<String>,
            isHorizontal: Boolean
        ): Pair<Bitmap, ImageInfo> {
            val useDedup = !isHorizontal &&
                combiningParams.stitchMode == StitchMode.Vertical &&
                combiningParams.autoDedupOverlap &&
                imagesUris.size >= 2

            if (useDedup) {
                // Ensure OpenCV is initialized via injected OpenCVInitializer
                openCVInitializer.hashCode()
                val loaded = imagesUris.mapNotNull { uri ->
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
                val plan = buildDedupPlan(scaledBitmaps, combiningParams)
                val bitmap = createBitmap(
                    width = plan.totalSize.width,
                    height = plan.totalSize.height,
                    config = getSuitableConfig()
                ).applyCanvas {
                    drawColor(Color.Transparent.toArgb(), PorterDuff.Mode.CLEAR)
                    drawColor(combiningParams.backgroundColor)

                    var currentBottom = 0
                    plan.bitmaps.forEachIndexed { i, bmp ->
                        val left = when (combiningParams.alignment) {
                            StitchAlignment.Start -> 0
                            StitchAlignment.Center -> (width - bmp.width) / 2
                            StitchAlignment.End -> width - bmp.width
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
                val outW = (plan.totalSize.width * imageScale).toInt().coerceAtLeast(1)
                val outH = (plan.totalSize.height * imageScale).toInt().coerceAtLeast(1)
                val finalBmp = if (imageScale >= 0.999f) bitmap else bitmap.createScaledBitmap(outW, outH)
                return finalBmp to ImageInfo(
                    width = outW,
                    height = outH,
                    imageFormat = ImageFormat.Png.Lossless
                )
            }

            val (size, images) = calculateCombinedImageDimensionsAndBitmaps(
                imageUris = imagesUris,
                isHorizontal = isHorizontal,
                scaleSmallImagesToLarge = combiningParams.scaleSmallImagesToLarge,
                imageSpacing = combiningParams.spacing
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

            val bitmap = createBitmap(
                width = size.width,
                height = size.height,
                config = getSuitableConfig()
            ).applyCanvas {
                drawColor(Color.Transparent.toArgb(), PorterDuff.Mode.CLEAR)
                drawColor(combiningParams.backgroundColor)

                var pos = 0
                for (i in bitmaps.indices) {
                    var bmp = bitmaps[i]

                    combiningParams.spacing.takeIf { it < 0 && combiningParams.fadingEdgesMode != null }
                        ?.let {
                            val space = combiningParams.spacing.absoluteValue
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
                            val filters = if (combiningParams.fadingEdgesMode == 0) {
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
                            top = when (combiningParams.alignment) {
                                StitchAlignment.Start -> 0f
                                StitchAlignment.Center -> (height - bmp.height) / 2f
                                StitchAlignment.End -> (height - bmp.height).toFloat()
                            }
                        )
                    } else {
                        drawBitmap(
                            bitmap = bmp,
                            left = when (combiningParams.alignment) {
                                StitchAlignment.Start -> 0f
                                StitchAlignment.Center -> (width - bmp.width) / 2f
                                StitchAlignment.End -> (width - bmp.width).toFloat()
                            },
                            top = pos.toFloat()
                        )
                    }
                    pos += if (isHorizontal) {
                        (bmp.width + combiningParams.spacing).coerceAtLeast(1)
                    } else (bmp.height + combiningParams.spacing).coerceAtLeast(1)

                    onProgress(i + 1)
                }
            }

            val outW = (size.width * imageScale).toInt().coerceAtLeast(1)
            val outH = (size.height * imageScale).toInt().coerceAtLeast(1)
            val finalBmp = if (imageScale >= 0.999f) bitmap else bitmap.createScaledBitmap(outW, outH)
            return finalBmp to ImageInfo(
                width = outW,
                height = outH,
                imageFormat = ImageFormat.Png.Lossless
            )
        }

        if (combiningParams.stitchMode.gridCellsCount().let { !(it == 0 || it > imageUris.size) }) {
            combineImages(
                imageUris = distributeImages(
                    images = imageUris,
                    cellCount = combiningParams.stitchMode.gridCellsCount()
                ).mapNotNull { images ->
                    val data = getImageData(
                        imagesUris = images,
                        isHorizontal = combiningParams.stitchMode.isHorizontal()
                    )
                    shareProvider.cacheImage(
                        image = data.first,
                        imageInfo = data.second
                    )
                },
                combiningParams = combiningParams.copy(
                    stitchMode = when (combiningParams.stitchMode) {
                        is StitchMode.Grid.Horizontal -> StitchMode.Vertical
                        else -> StitchMode.Horizontal
                    },
                    autoDedupOverlap = false,
                ),
                imageScale = imageScale,
                onProgress = onProgress
            )
        } else {
            getImageData(
                imagesUris = imageUris,
                isHorizontal = combiningParams.stitchMode.isHorizontal()
            )
        }
    }

    override suspend fun calculateCombinedImageDimensions(
        imageUris: List<String>,
        combiningParams: CombiningParams
    ): IntegerSize {
        if (combiningParams.stitchMode == StitchMode.Vertical &&
            combiningParams.autoDedupOverlap &&
            imageUris.size >= 2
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

        return if (combiningParams.stitchMode.gridCellsCount()
                .let { it == 0 || it > imageUris.size }
        ) {
            calculateCombinedImageDimensionsAndBitmaps(
                imageUris = imageUris,
                isHorizontal = combiningParams.stitchMode.isHorizontal(),
                scaleSmallImagesToLarge = combiningParams.scaleSmallImagesToLarge,
                imageSpacing = combiningParams.spacing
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
                    imageSpacing = combiningParams.spacing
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
    ): Pair<IntegerSize, List<Bitmap>> = withContext(defaultDispatcher) {
        var w = 0
        var h = 0
        var maxHeight = 0
        var maxWidth = 0
        val drawables = imageUris.mapNotNull { uri ->
            imageGetter.getImage(
                data = uri,
                originalSize = true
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

        combineImages(
            imageUris = imageUris,
            combiningParams = combiningParams,
            imageScale = 1f,
            onProgress = {}
        ).let { (image, imageInfo) ->
            val actualSize = IntegerSize(image.width, image.height)
            return@let imagePreviewCreator.createPreview(
                image = image,
                imageInfo = imageInfo.copy(
                    imageFormat = imageFormat,
                    quality = quality
                ),
                transformations = emptyList(),
                onGetByteCount = onGetByteCount
            ) withSize actualSize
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
