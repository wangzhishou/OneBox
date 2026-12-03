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
import com.wanbaohe.core.crop.ui.composeShape
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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
        if (spec.mask is CropMaskSpec.PresetShape) spec.mask.composeShape()
        val cropped = CropBitmapRenderer.apply(
            image = image,
            spec = spec,
            memoryBudget = memoryBudget,
            context = defaultDispatcher,
        )
        ensureActive()
        if (spec.mask == CropMaskSpec.Rect) return@withContext cropped
        val masked = applyMask(cropped, spec.mask)
        if (cropped !== image && cropped !== masked) cropped.recycle()
        masked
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
}
