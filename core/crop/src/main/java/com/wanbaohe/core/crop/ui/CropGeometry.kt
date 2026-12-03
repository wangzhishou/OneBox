/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.core.crop.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.wanbaohe.core.crop.model.NormalizedRect
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal fun rotatedBounds(width: Float, height: Float, degrees: Float): Size {
    val radians = Math.toRadians(degrees.toDouble())
    val cosine = abs(cos(radians)).toFloat()
    val sine = abs(sin(radians)).toFloat()
    return Size(width * cosine + height * sine, width * sine + height * cosine)
}

internal fun centeredCropRect(containerAspect: Float, aspect: Float): NormalizedRect {
    val width: Float
    val height: Float
    if (aspect <= containerAspect) {
        height = 1f
        width = aspect / containerAspect
    } else {
        width = 1f
        height = containerAspect / aspect
    }
    return NormalizedRect(
        left = (1f - width) / 2f,
        top = (1f - height) / 2f,
        right = (1f + width) / 2f,
        bottom = (1f + height) / 2f,
    )
}

internal fun minimumCropZoom(
    cropRect: NormalizedRect,
    boxSize: Size,
    originalSize: Size,
    degrees: Float,
): Float {
    val halfWidth = originalSize.width / 2f
    val halfHeight = originalSize.height / 2f
    if (halfWidth <= 0f || halfHeight <= 0f) return 1f
    var zoom = 1f
    cropRect.corners(boxSize).forEach { corner ->
        val point = rotate(corner - boxSize.center(), -degrees)
        zoom = max(zoom, abs(point.x) / halfWidth)
        zoom = max(zoom, abs(point.y) / halfHeight)
    }
    return (if (zoom > 1f) zoom * 1.003f else 1f).coerceAtMost(5f)
}

internal fun constrainCropPan(
    pan: Offset,
    zoom: Float,
    cropRect: NormalizedRect,
    boxSize: Size,
    originalSize: Size,
    degrees: Float,
): Offset {
    val unrotatedPan = rotate(pan, -degrees)
    val halfWidth = originalSize.width * zoom / 2f
    val halfHeight = originalSize.height * zoom / 2f
    var minX = Float.NEGATIVE_INFINITY
    var maxX = Float.POSITIVE_INFINITY
    var minY = Float.NEGATIVE_INFINITY
    var maxY = Float.POSITIVE_INFINITY
    cropRect.corners(boxSize).forEach { corner ->
        val point = rotate(corner - boxSize.center(), -degrees)
        minX = max(minX, point.x - halfWidth)
        maxX = min(maxX, point.x + halfWidth)
        minY = max(minY, point.y - halfHeight)
        maxY = min(maxY, point.y + halfHeight)
    }
    if (minX > maxX || minY > maxY) return Offset.Zero
    return rotate(
        Offset(
            x = unrotatedPan.x.coerceIn(minX, maxX),
            y = unrotatedPan.y.coerceIn(minY, maxY),
        ),
        degrees,
    )
}

internal fun effectiveCropRect(
    cropRect: NormalizedRect,
    zoom: Float,
    pan: Offset,
    boxSize: Size,
): NormalizedRect {
    if (zoom == 1f && pan == Offset.Zero) return cropRect
    val center = boxSize.center()
    val topLeft = (cropRect.topLeft(boxSize) - center - pan) / zoom + center
    val bottomRight = (cropRect.bottomRight(boxSize) - center - pan) / zoom + center
    val left = (topLeft.x / boxSize.width).coerceIn(0f, 1f)
    val top = (topLeft.y / boxSize.height).coerceIn(0f, 1f)
    val right = (bottomRight.x / boxSize.width).coerceIn(left, 1f)
    val bottom = (bottomRight.y / boxSize.height).coerceIn(top, 1f)
    return NormalizedRect(left, top, right, bottom)
}

private fun NormalizedRect.corners(size: Size) = listOf(
    topLeft(size),
    Offset(right * size.width, top * size.height),
    bottomRight(size),
    Offset(left * size.width, bottom * size.height),
)

private fun NormalizedRect.topLeft(size: Size) = Offset(left * size.width, top * size.height)

private fun NormalizedRect.bottomRight(size: Size) = Offset(right * size.width, bottom * size.height)

private fun Size.center() = Offset(width / 2f, height / 2f)

private fun rotate(point: Offset, degrees: Float): Offset {
    val radians = Math.toRadians(degrees.toDouble())
    val cosine = cos(radians).toFloat()
    val sine = sin(radians).toFloat()
    return Offset(point.x * cosine - point.y * sine, point.x * sine + point.y * cosine)
}
