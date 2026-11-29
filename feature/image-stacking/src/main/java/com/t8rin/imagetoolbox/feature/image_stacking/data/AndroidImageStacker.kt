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
 */

package com.t8rin.imagetoolbox.feature.image_stacking.data

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuffXfermode
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import com.shifenmiao.common.di.OpenCVInitializer
import com.t8rin.imagetoolbox.core.data.image.utils.drawBitmap
import com.t8rin.imagetoolbox.core.data.image.utils.toPorterDuffMode
import com.t8rin.imagetoolbox.core.data.utils.getSuitableConfig
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImagePreviewCreator
import com.t8rin.imagetoolbox.core.domain.image.ImageScaler
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.image.model.ResizeAnchor
import com.t8rin.imagetoolbox.core.domain.image.model.ResizeType
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.feature.image_stacking.domain.ImageStacker
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackImage
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackingMode
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackingParams
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt

internal class AndroidImageStacker @Inject constructor(
    private val openCVInitializer: OpenCVInitializer,
    private val imageGetter: ImageGetter<Bitmap>,
    private val imagePreviewCreator: ImagePreviewCreator<Bitmap>,
    private val imageScaler: ImageScaler<Bitmap>,
    dispatchersHolder: DispatchersHolder
) : DispatchersHolder by dispatchersHolder, ImageStacker<Bitmap> {

    private suspend fun stackComputational(
        stackImages: List<StackImage>,
        stackingParams: StackingParams,
        maxDimension: Int?,
        onFailure: (Throwable) -> Unit,
        onProgress: (Int) -> Unit,
    ): Bitmap? {
        if (stackImages.isEmpty()) {
            onFailure(IllegalArgumentException("No images to stack"))
            return null
        }

        // Guard peak memory for median stacking when many high-res frames are selected
        val effectiveMaxDim = when {
            maxDimension != null -> maxDimension
            stackingParams.mode == StackingMode.REMOVE_PASSERSBY && stackImages.size >= 5 -> 2560
            else -> null
        }

        val firstRaw = if (effectiveMaxDim != null) {
            imageGetter.getImage(
                data = stackImages.first().uri,
                size = effectiveMaxDim
            )
        } else {
            imageGetter.getImage(
                data = stackImages.first().uri,
                originalSize = true
            )
        } ?: run {
            onFailure(IllegalArgumentException("Failed to decode base image"))
            return null
        }

        val targetSize = if (stackingParams.size != null) {
            val requested = stackingParams.size
            if (effectiveMaxDim != null && max(requested.width, requested.height) > effectiveMaxDim) {
                val ratio = effectiveMaxDim.toFloat() / max(requested.width, requested.height).toFloat()
                IntegerSize(
                    width = (requested.width * ratio).roundToInt().coerceAtLeast(1),
                    height = (requested.height * ratio).roundToInt().coerceAtLeast(1),
                )
            } else {
                requested
            }
        } else {
            IntegerSize(firstRaw.width, firstRaw.height)
        }

        if (targetSize.width <= 0 || targetSize.height <= 0) {
            onFailure(IllegalArgumentException("Width and height must be > 0"))
            return null
        }

        val baseFrame = if (firstRaw.width != targetSize.width || firstRaw.height != targetSize.height) {
            imageScaler.scaleImage(
                image = firstRaw,
                width = targetSize.width,
                height = targetSize.height,
                resizeType = ResizeType.Explicit
            )
        } else {
            firstRaw
        }
        onProgress(1)

        if (stackImages.size == 1) return baseFrame

        val canAutoAlign = stackingParams.autoAlign && openCVInitializer.ensureInitialized()

        // Stream Mean / Max / Min frame-by-frame to keep peak memory at ~2 frames
        if (stackingParams.mode != StackingMode.REMOVE_PASSERSBY) {
            val accumulator = OpenCvFrameStacker.StreamingAccumulator(
                width = baseFrame.width,
                height = baseFrame.height,
                mode = stackingParams.mode,
            )
            accumulator.addFrame(baseFrame)

            for (i in 1 until stackImages.size) {
                currentCoroutineContext().ensureActive()
                val raw = if (effectiveMaxDim != null) {
                    imageGetter.getImage(data = stackImages[i].uri, size = effectiveMaxDim)
                } else {
                    imageGetter.getImage(data = stackImages[i].uri, originalSize = true)
                }
                if (raw != null) {
                    val normalized = if (raw.width != targetSize.width || raw.height != targetSize.height) {
                        imageScaler.scaleImage(
                            image = raw,
                            width = targetSize.width,
                            height = targetSize.height,
                            resizeType = ResizeType.Explicit
                        )
                    } else {
                        raw
                    }
                    val frame = if (canAutoAlign) {
                        OpenCvFrameStacker.alignToReference(reference = baseFrame, target = normalized)
                    } else {
                        normalized
                    }
                    accumulator.addFrame(frame)
                    if (frame !== normalized && !frame.isRecycled) frame.recycle()
                }
                onProgress(i + 1)
            }
            return accumulator.build()
        }

        // Median stacking (Remove Passersby)
        val alignedFrames = ArrayList<Bitmap>(stackImages.size)
        alignedFrames.add(baseFrame)

        for (i in 1 until stackImages.size) {
            currentCoroutineContext().ensureActive()
            val raw = if (effectiveMaxDim != null) {
                imageGetter.getImage(
                    data = stackImages[i].uri,
                    size = effectiveMaxDim
                )
            } else {
                imageGetter.getImage(
                    data = stackImages[i].uri,
                    originalSize = true
                )
            }
            if (raw != null) {
                val normalized = if (raw.width != targetSize.width || raw.height != targetSize.height) {
                    imageScaler.scaleImage(
                        image = raw,
                        width = targetSize.width,
                        height = targetSize.height,
                        resizeType = ResizeType.Explicit
                    )
                } else {
                    raw
                }
                val frame = if (canAutoAlign) {
                    OpenCvFrameStacker.alignToReference(reference = baseFrame, target = normalized)
                } else {
                    normalized
                }
                alignedFrames.add(frame)
            }
            onProgress(i + 1)
        }

        return OpenCvFrameStacker.stackMedianFrames(alignedFrames)
    }

    private suspend fun stackCustomLayers(
        stackImages: List<StackImage>,
        stackingParams: StackingParams,
        maxDimension: Int?,
        onFailure: (Throwable) -> Unit,
        onProgress: (Int) -> Unit,
    ): Bitmap? {
        val rawSize = stackingParams.size
            ?: stackImages.firstOrNull()?.uri?.let { uri ->
                if (maxDimension != null) {
                    imageGetter.getImage(data = uri, size = maxDimension)
                } else {
                    imageGetter.getImage(data = uri, originalSize = true)
                }
            }?.let {
                IntegerSize(it.width, it.height)
            } ?: IntegerSize(0, 0)

        val resultSize = if (maxDimension != null && max(rawSize.width, rawSize.height) > maxDimension) {
            val ratio = maxDimension.toFloat() / max(rawSize.width, rawSize.height).toFloat()
            IntegerSize(
                width = (rawSize.width * ratio).roundToInt().coerceAtLeast(1),
                height = (rawSize.height * ratio).roundToInt().coerceAtLeast(1),
            )
        } else {
            rawSize
        }

        if (resultSize.width <= 0 || resultSize.height <= 0) {
            onFailure(IllegalArgumentException("Width and height must be > 0"))
            return null
        }

        return createBitmap(
            width = resultSize.width,
            height = resultSize.height,
            config = getSuitableConfig()
        ).applyCanvas {
            val paint = Paint()

            stackImages.forEachIndexed { index, stackImage ->
                currentCoroutineContext().ensureActive()
                val decoded = if (maxDimension != null) {
                    imageGetter.getImage(data = stackImage.uri, size = maxDimension)
                } else {
                    imageGetter.getImage(data = stackImage.uri, originalSize = true)
                }
                val bitmap = decoded?.let { raw ->
                    val mutableBmp = if (!raw.isMutable || raw.config != Bitmap.Config.ARGB_8888) {
                        raw.copy(Bitmap.Config.ARGB_8888, true)
                    } else {
                        raw
                    }
                    mutableBmp.setHasAlpha(true)

                    val resizeType = when (stackImage.scale) {
                        StackImage.Scale.None -> null
                        StackImage.Scale.Fill -> ResizeType.Explicit
                        StackImage.Scale.Fit -> ResizeType.Flexible(ResizeAnchor.Min)
                        StackImage.Scale.FitWidth -> ResizeType.Flexible(ResizeAnchor.Width)
                        StackImage.Scale.FitHeight -> ResizeType.Flexible(ResizeAnchor.Height)
                        StackImage.Scale.Crop -> ResizeType.CenterCrop(0x00000000)
                    }

                    resizeType?.let {
                        imageScaler.scaleImage(
                            image = mutableBmp,
                            width = resultSize.width,
                            height = resultSize.height,
                            resizeType = resizeType
                        )
                    } ?: mutableBmp
                }
                paint.alpha = (stackImage.alpha * 255).toInt()
                paint.xfermode = PorterDuffXfermode(stackImage.blendingMode.toPorterDuffMode())

                bitmap?.let {
                    drawBitmap(
                        bitmap = it,
                        position = stackImage.position,
                        paint = paint
                    )
                }

                onProgress(index + 1)
            }
        }
    }

    override suspend fun stackImages(
        stackImages: List<StackImage>,
        stackingParams: StackingParams,
        onFailure: (Throwable) -> Unit,
        onProgress: (Int) -> Unit
    ): Bitmap? = withContext(defaultDispatcher) {
        if (stackingParams.mode != StackingMode.CUSTOM_LAYERS) {
            return@withContext stackComputational(
                stackImages = stackImages,
                stackingParams = stackingParams,
                maxDimension = null,
                onFailure = onFailure,
                onProgress = onProgress,
            )
        }

        stackCustomLayers(
            stackImages = stackImages,
            stackingParams = stackingParams,
            maxDimension = null,
            onFailure = onFailure,
            onProgress = onProgress,
        )
    }

    override suspend fun stackImagesPreview(
        stackImages: List<StackImage>,
        stackingParams: StackingParams,
        imageFormat: ImageFormat,
        quality: Quality,
        onGetByteCount: (Int) -> Unit
    ): Bitmap? = withContext(defaultDispatcher) {
        val image = if (stackingParams.mode != StackingMode.CUSTOM_LAYERS) {
            stackComputational(
                stackImages = stackImages,
                stackingParams = stackingParams,
                maxDimension = 1280,
                onFailure = {},
                onProgress = {},
            )
        } else {
            stackCustomLayers(
                stackImages = stackImages,
                stackingParams = stackingParams,
                maxDimension = 1280,
                onFailure = {},
                onProgress = {},
            )
        }

        image?.let { bmp ->
            val imageSize = IntegerSize(
                width = bmp.width,
                height = bmp.height
            )
            return@let imagePreviewCreator.createPreview(
                image = bmp,
                imageInfo = ImageInfo(
                    width = imageSize.width,
                    height = imageSize.height,
                    imageFormat = imageFormat,
                    quality = quality
                ),
                transformations = emptyList(),
                onGetByteCount = onGetByteCount
            )
        }
    }

}
