/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.core.crop

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.wanbaohe.core.crop.model.CropMaskSpec
import com.wanbaohe.core.crop.model.CropSpec
import com.wanbaohe.core.crop.model.NormalizedPoint
import com.wanbaohe.core.crop.model.NormalizedRect
import com.wanbaohe.core.crop.model.PerspectiveQuad
import com.wanbaohe.core.crop.ui.composeShape
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

class ImageCropService @Inject constructor(
    private val imageGetter: ImageGetter<Bitmap>,
    private val memoryBudget: CropMemoryBudget,
    dispatchersHolder: DispatchersHolder,
) : DispatchersHolder by dispatchersHolder {

    suspend fun createPreview(image: Bitmap): Bitmap = withContext(defaultDispatcher) {
        val scale = min(1f, 2048f / max(image.width, image.height))
        if (scale == 1f) return@withContext image
        ensureActive()
        Bitmap.createScaledBitmap(
            image,
            (image.width * scale).roundToInt().coerceAtLeast(1),
            (image.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
    }

    suspend fun loadMask(uri: String, width: Int, height: Int): Bitmap = withContext(defaultDispatcher) {
        requireNotNull(
            imageGetter.getImage(
                data = uri,
                size = IntegerSize(width, height),
            ),
        ) { "Cannot load image mask" }
    }

    suspend fun apply(image: Bitmap, spec: CropSpec): Bitmap = withContext(defaultDispatcher) {
        validate(image, spec)
        memoryBudget.requireCanRender(image.width, image.height)
        ensureActive()
        val transformed = transform(image, spec)
        ensureActive()
        val cropped = if (spec.perspectiveQuad != null) {
            perspectiveCrop(transformed, spec.perspectiveQuad)
        } else {
            rectangularCrop(transformed, spec.cropRect, spec.aspectRatio)
        }
        if (transformed !== image && transformed !== cropped) transformed.recycle()
        ensureActive()
        if (spec.mask == CropMaskSpec.Rect) return@withContext cropped
        val masked = applyMask(cropped, spec.mask)
        if (cropped !== image && cropped !== masked) cropped.recycle()
        masked
    }

    private fun validate(image: Bitmap, spec: CropSpec) {
        require(!image.isRecycled) { "Cannot crop a recycled bitmap" }
        require(spec.freeRotation.isFinite() && spec.freeRotation in -45f..45f) {
            "Invalid rotation"
        }
        require(spec.aspectRatio == null || (spec.aspectRatio.isFinite() && spec.aspectRatio > 0f)) {
            "Invalid aspect ratio"
        }
        val crop = spec.cropRect
        require(crop.isValid()) { "Invalid crop rectangle" }
        spec.perspectiveQuad?.points()?.forEach { point ->
            require(point.x.isFinite() && point.y.isFinite() &&
                point.x in -4f..5f && point.y in -4f..5f
            ) { "Invalid perspective quad" }
        }
        if (spec.mask is CropMaskSpec.PresetShape) spec.mask.composeShape()
    }

    private fun transform(image: Bitmap, spec: CropSpec): Bitmap {
        val steps = (spec.rotationSteps % 4 + 4) % 4
        val degrees = steps * 90f + spec.freeRotation
        if (degrees == 0f && !spec.flipHorizontal && !spec.flipVertical) return image
        val matrix = Matrix().apply {
            postScale(
                if (spec.flipHorizontal) -1f else 1f,
                if (spec.flipVertical) -1f else 1f,
                image.width / 2f,
                image.height / 2f,
            )
            postRotate(degrees)
        }
        val bounds = RectF(0f, 0f, image.width.toFloat(), image.height.toFloat())
        matrix.mapRect(bounds)
        memoryBudget.requireCanRender(
            bounds.width().roundToInt().coerceAtLeast(1),
            bounds.height().roundToInt().coerceAtLeast(1),
        )
        return Bitmap.createBitmap(image, 0, 0, image.width, image.height, matrix, true)
    }

    private fun rectangularCrop(image: Bitmap, crop: NormalizedRect, aspectRatio: Float?): Bitmap {
        var left = (crop.left * image.width).roundToInt().coerceIn(0, image.width - 1)
        var top = (crop.top * image.height).roundToInt().coerceIn(0, image.height - 1)
        var right = (crop.right * image.width).roundToInt().coerceIn(left + 1, image.width)
        var bottom = (crop.bottom * image.height).roundToInt().coerceIn(top + 1, image.height)
        if (aspectRatio != null) {
            val width = right - left
            val height = bottom - top
            if (width.toFloat() / height > aspectRatio) {
                val adjustedWidth = (height * aspectRatio).roundToInt().coerceIn(1, width)
                left += (width - adjustedWidth) / 2
                right = left + adjustedWidth
            } else {
                val adjustedHeight = (width / aspectRatio).roundToInt().coerceIn(1, height)
                top += (height - adjustedHeight) / 2
                bottom = top + adjustedHeight
            }
        }
        memoryBudget.requireCanRender(right - left, bottom - top)
        if (left == 0 && top == 0 && right == image.width && bottom == image.height) return image
        return Bitmap.createBitmap(image, left, top, right - left, bottom - top)
    }

    private fun perspectiveCrop(image: Bitmap, quad: PerspectiveQuad): Bitmap {
        val sourcePoints = quad.points()
        val top = distance(sourcePoints[0], sourcePoints[1], image.width, image.height)
        val bottom = distance(sourcePoints[3], sourcePoints[2], image.width, image.height)
        val left = distance(sourcePoints[0], sourcePoints[3], image.width, image.height)
        val right = distance(sourcePoints[1], sourcePoints[2], image.width, image.height)
        val outputWidth = max(top, bottom).roundToInt().coerceAtLeast(1)
        val outputHeight = max(left, right).roundToInt().coerceAtLeast(1)
        memoryBudget.requireCanRender(outputWidth, outputHeight)
        val src = FloatArray(8)
        sourcePoints.forEachIndexed { index, point ->
            src[index * 2] = point.x * image.width
            src[index * 2 + 1] = point.y * image.height
        }
        val dst = floatArrayOf(
            0f, 0f,
            outputWidth.toFloat(), 0f,
            outputWidth.toFloat(), outputHeight.toFloat(),
            0f, outputHeight.toFloat(),
        )
        val matrix = Matrix()
        require(matrix.setPolyToPoly(src, 0, dst, 0, 4)) { "Perspective quad is degenerate" }
        val output = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
        Canvas(output).drawBitmap(
            image,
            matrix,
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
        )
        return output
    }

    private suspend fun applyMask(image: Bitmap, mask: CropMaskSpec): Bitmap {
        memoryBudget.requireCanRender(image.width, image.height)
        val maskBitmap = if (mask is CropMaskSpec.ImageMask) {
            loadMask(mask.uri, image.width, image.height)
        } else null
        val path = if (maskBitmap == null) mask.toAndroidPath(image.width, image.height) else null
        val output = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val checkpoint = canvas.saveLayer(0f, 0f, image.width.toFloat(), image.height.toFloat(), Paint())
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (maskBitmap != null) {
            canvas.drawBitmap(
                maskBitmap,
                null,
                RectF(0f, 0f, image.width.toFloat(), image.height.toFloat()),
                maskPaint,
            )
        } else {
            canvas.drawPath(requireNotNull(path), maskPaint)
        }
        val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(image, 0f, 0f, imagePaint)
        canvas.restoreToCount(checkpoint)
        return output
    }

    private fun CropMaskSpec.toAndroidPath(width: Int, height: Int): Path {
        val shape = requireNotNull(composeShape())
        return when (val outline = shape.createOutline(
            Size(width.toFloat(), height.toFloat()),
            LayoutDirection.Ltr,
            Density(1f),
        )) {
            is Outline.Generic -> outline.path.asAndroidPath()
            is Outline.Rectangle -> Path().apply {
                addRect(
                    outline.rect.left,
                    outline.rect.top,
                    outline.rect.right,
                    outline.rect.bottom,
                    Path.Direction.CW,
                )
            }
            is Outline.Rounded -> Path().apply {
                val rect = outline.roundRect
                addRoundRect(
                    rect.left,
                    rect.top,
                    rect.right,
                    rect.bottom,
                    floatArrayOf(
                        rect.topLeftCornerRadius.x, rect.topLeftCornerRadius.y,
                        rect.topRightCornerRadius.x, rect.topRightCornerRadius.y,
                        rect.bottomRightCornerRadius.x, rect.bottomRightCornerRadius.y,
                        rect.bottomLeftCornerRadius.x, rect.bottomLeftCornerRadius.y,
                    ),
                    Path.Direction.CW,
                )
            }
        }
    }

    private fun NormalizedRect.isValid() = left.isFinite() && top.isFinite() &&
        right.isFinite() && bottom.isFinite() &&
        left >= 0f && top >= 0f && right <= 1f && bottom <= 1f && width > 0f && height > 0f

    private fun distance(first: NormalizedPoint, second: NormalizedPoint, width: Int, height: Int): Float {
        val dx = (second.x - first.x) * width
        val dy = (second.y - first.y) * height
        return sqrt(dx * dx + dy * dy)
    }
}
