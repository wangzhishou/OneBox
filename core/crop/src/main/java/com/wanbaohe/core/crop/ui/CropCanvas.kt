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

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity

import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.crop.ImageCropService
import com.wanbaohe.core.crop.model.CropMaskSpec

import com.wanbaohe.core.crop.model.NormalizedRect
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CancellationException

@Composable
internal fun CropCanvas(
    bitmap: Bitmap,
    state: CropEditorState,
    colorFilter: ColorFilter?,
    imageCropService: ImageCropService?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier.clipToBounds().padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val bounds = rotatedBounds(bitmap.width.toFloat(), bitmap.height.toFloat(), state.totalDegrees)
        val fitScale = min(constraints.maxWidth / bounds.width, constraints.maxHeight / bounds.height)
        val boxSize = Size(bounds.width * fitScale, bounds.height * fitScale)
        val originalSize = Size(bitmap.width * fitScale, bitmap.height * fitScale)
        val requiredZoom = if (state.spec.perspectiveQuad == null) {
            minimumCropZoom(state.spec.cropRect, boxSize, originalSize, state.totalDegrees)
        } else 1f
        var maskBitmap by remember { mutableStateOf<Bitmap?>(null) }
        val currentMask = state.spec.mask
        LaunchedEffect(bitmap, currentMask, imageCropService) {
            maskBitmap = if (currentMask is CropMaskSpec.ImageMask && imageCropService != null) {
                try {
                    imageCropService.loadMask(
                        uri = currentMask.uri,
                        width = bitmap.width,
                        height = bitmap.height,
                    )
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Throwable) {
                    null
                }
            } else null
        }
        val image = remember(bitmap) { bitmap.asImageBitmap() }

        LaunchedEffect(requiredZoom, boxSize, state.totalDegrees) {
            if (state.zoom < requiredZoom) state.zoom = requiredZoom
            state.pan = constrainCropPan(
                state.pan,
                state.zoom,
                state.spec.cropRect,
                boxSize,
                originalSize,
                state.totalDegrees,
            )
        }
        LaunchedEffect(state.zoom, state.pan, state.spec.cropRect, boxSize) {
            state.outputCropRect = effectiveCropRect(state.spec.cropRect, state.zoom, state.pan, boxSize)
        }

        Box(
            modifier = Modifier
                .size(with(density) { boxSize.width.toDp() }, with(density) { boxSize.height.toDp() })
                .transparencyChecker(),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clipToBounds()
                    .imageMask(maskBitmap, state.spec.cropRect),
            ) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    colorFilter = colorFilter,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(
                            with(density) { originalSize.width.toDp() },
                            with(density) { originalSize.height.toDp() },
                        )
                        .graphicsLayer {
                            translationX = state.pan.x
                            translationY = state.pan.y
                            scaleX = state.zoom * if (state.spec.flipHorizontal) -1f else 1f
                            scaleY = state.zoom * if (state.spec.flipVertical) -1f else 1f
                            rotationZ = state.totalDegrees
                        },
                )
            }

            if (state.spec.perspectiveQuad != null) {
                CropPerspectiveOverlay(image = image, state = state, modifier = Modifier.matchParentSize())
            } else {
                CropOverlay(
                    state = state,
                    boxSize = boxSize,
                    originalSize = originalSize,
                    requiredZoom = requiredZoom,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
    }
}


private fun Modifier.imageMask(mask: Bitmap?, cropRect: NormalizedRect): Modifier {
    if (mask == null) return this
    val layerPaint = Paint()
    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    return drawWithContent {
        val canvas = drawContext.canvas.nativeCanvas
        val checkpoint = canvas.saveLayer(0f, 0f, size.width, size.height, layerPaint)
        drawContent()
        canvas.drawBitmap(
            mask,
            null,
            RectF(
                cropRect.left * size.width,
                cropRect.top * size.height,
                cropRect.right * size.width,
                cropRect.bottom * size.height,
            ),
            maskPaint,
        )
        canvas.restoreToCount(checkpoint)
    }
}

private enum class CropHandle {
    TopLeft, TopRight, BottomLeft, BottomRight, Top, Bottom, Left, Right, Move
}

@Composable
private fun CropOverlay(
    state: CropEditorState,
    boxSize: Size,
    originalSize: Size,
    requiredZoom: Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val touchSlop = with(density) { 28.dp.toPx() }
    val minSize = with(density) { 48.dp.toPx() }
    val scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.52f)
    val frameColor = MaterialTheme.colorScheme.surfaceBright
    val gridColor = MaterialTheme.colorScheme.surfaceBright.copy(alpha = 0.68f)
    val frameStroke = with(density) { 1.5.dp.toPx() }
    val gridStroke = with(density) { 0.5.dp.toPx() }
    val handleStroke = with(density) { 3.5.dp.toPx() }
    val handleLength = with(density) { 20.dp.toPx() }
    val currentBoxSize by rememberUpdatedState(boxSize)
    val currentOriginalSize by rememberUpdatedState(originalSize)
    val currentRequiredZoom by rememberUpdatedState(requiredZoom)

    Canvas(
        modifier = modifier.cropGestures(
            state = state,
            boxSize = { currentBoxSize },
            originalSize = { currentOriginalSize },
            requiredZoom = { currentRequiredZoom },
            touchSlop = touchSlop,
            minSize = minSize,
        ),
    ) {
        val crop = state.spec.cropRect
        val left = crop.left * size.width
        val top = crop.top * size.height
        val right = crop.right * size.width
        val bottom = crop.bottom * size.height
        val cropPath = state.spec.mask.composeShape()?.toPath(
            Rect(left, top, right, bottom),
            this,
        )
        if (cropPath == null) {
            drawRect(scrimColor, size = Size(size.width, top))
            drawRect(scrimColor, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
            drawRect(scrimColor, topLeft = Offset(0f, top), size = Size(left, bottom - top))
            drawRect(scrimColor, topLeft = Offset(right, top), size = Size(size.width - right, bottom - top))
        } else {
            val outside = Path().apply {
                addRect(Rect(0f, 0f, size.width, size.height))
                addPath(cropPath)
                fillType = PathFillType.EvenOdd
            }
            drawPath(outside, scrimColor)
        }

        for (index in 1..2) {
            val x = left + (right - left) * index / 3f
            val y = top + (bottom - top) * index / 3f
            drawLine(gridColor, Offset(x, top), Offset(x, bottom), gridStroke)
            drawLine(gridColor, Offset(left, y), Offset(right, y), gridStroke)
        }
        if (cropPath == null) {
            drawRect(
                frameColor,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                style = Stroke(frameStroke),
            )
        } else {
            drawPath(cropPath, frameColor, style = Stroke(frameStroke))
        }
        drawCornerHandle(Offset(left, top), 1f, 1f, handleLength, handleStroke, frameColor)
        drawCornerHandle(Offset(right, top), -1f, 1f, handleLength, handleStroke, frameColor)
        drawCornerHandle(Offset(left, bottom), 1f, -1f, handleLength, handleStroke, frameColor)
        drawCornerHandle(Offset(right, bottom), -1f, -1f, handleLength, handleStroke, frameColor)
        val centerX = (left + right) / 2f
        val centerY = (top + bottom) / 2f
        val bar = handleLength / 2f
        drawLine(frameColor, Offset(centerX - bar, top), Offset(centerX + bar, top), handleStroke)
        drawLine(frameColor, Offset(centerX - bar, bottom), Offset(centerX + bar, bottom), handleStroke)
        drawLine(frameColor, Offset(left, centerY - bar), Offset(left, centerY + bar), handleStroke)
        drawLine(frameColor, Offset(right, centerY - bar), Offset(right, centerY + bar), handleStroke)
    }
}

private fun Shape.toPath(bounds: Rect, density: DrawScope): Path {
    val outline = createOutline(bounds.size, density.layoutDirection, density)
    val path = when (outline) {
        is Outline.Generic -> outline.path
        is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
    }
    path.translate(bounds.topLeft)
    return path
}

private fun DrawScope.drawCornerHandle(
    corner: Offset,
    directionX: Float,
    directionY: Float,
    length: Float,
    strokeWidth: Float,
    color: androidx.compose.ui.graphics.Color,
) {
    drawLine(color, corner, Offset(corner.x + directionX * length, corner.y), strokeWidth)
    drawLine(color, corner, Offset(corner.x, corner.y + directionY * length), strokeWidth)
}

private fun Modifier.cropGestures(
    state: CropEditorState,
    boxSize: () -> Size,
    originalSize: () -> Size,
    requiredZoom: () -> Float,
    touchSlop: Float,
    minSize: Float,
): Modifier = pointerInput(state, touchSlop, minSize) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val handle = hitTestHandle(down.position, state.spec.cropRect, size, touchSlop)
        if (handle == null) {
            while (true) {
                val event = awaitPointerEvent()
                val gestureZoom = event.calculateZoom()
                val gesturePan = event.calculatePan()
                if (gestureZoom != 1f || gesturePan != Offset.Zero) {
                    state.zoom = (state.zoom * gestureZoom).coerceIn(requiredZoom(), 5f)
                    state.pan = constrainCropPan(
                        state.pan + gesturePan,
                        state.zoom,
                        state.spec.cropRect,
                        boxSize(),
                        originalSize(),
                        state.totalDegrees,
                    )
                    event.changes.forEach { change ->
                        if (change.positionChange() != Offset.Zero) change.consume()
                    }
                }
                if (event.changes.none { it.pressed }) break
            }
        } else {
            var transformImage = handle == CropHandle.Move && state.zoom > 1f
            while (true) {
                val event = awaitPointerEvent()
                if (handle == CropHandle.Move && event.changes.count { it.pressed } > 1) {
                    transformImage = true
                }
                if (transformImage) {
                    val gestureZoom = event.calculateZoom()
                    val gesturePan = event.calculatePan()
                    if (gestureZoom != 1f || gesturePan != Offset.Zero) {
                        state.zoom = (state.zoom * gestureZoom).coerceIn(requiredZoom(), 5f)
                        state.pan = constrainCropPan(
                            state.pan + gesturePan,
                            state.zoom,
                            state.spec.cropRect,
                            boxSize(),
                            originalSize(),
                            state.totalDegrees,
                        )
                        event.changes.forEach { change ->
                            if (change.positionChange() != Offset.Zero) change.consume()
                        }
                    }
                } else {
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (change.positionChange() != Offset.Zero) {
                        state.setCropRect(
                            rect = state.spec.cropRect.draggedBy(
                                handle = handle,
                                position = change.position,
                                delta = change.positionChange(),
                                boxSize = size,
                                minSize = minSize,
                                aspect = state.spec.aspectRatio,
                            ),
                            boxSize = boxSize(),
                        )
                        change.consume()
                    }
                }
                if (event.changes.none { it.pressed }) break
            }
        }
    }
}

private fun hitTestHandle(
    position: Offset,
    rect: NormalizedRect,
    boxSize: IntSize,
    slop: Float,
): CropHandle? {
    val left = rect.left * boxSize.width
    val top = rect.top * boxSize.height
    val right = rect.right * boxSize.width
    val bottom = rect.bottom * boxSize.height
    val corners = arrayOf(
        CropHandle.TopLeft to Offset(left, top),
        CropHandle.TopRight to Offset(right, top),
        CropHandle.BottomLeft to Offset(left, bottom),
        CropHandle.BottomRight to Offset(right, bottom),
    )
    corners.forEach { (handle, corner) ->
        if ((position - corner).getDistance() <= slop) return handle
    }
    val edges = arrayOf(
        CropHandle.Top to Offset((left + right) / 2f, top),
        CropHandle.Bottom to Offset((left + right) / 2f, bottom),
        CropHandle.Left to Offset(left, (top + bottom) / 2f),
        CropHandle.Right to Offset(right, (top + bottom) / 2f),
    )
    edges.forEach { (handle, edge) ->
        if ((position - edge).getDistance() <= slop) return handle
    }
    if (position.x in left..right && position.y in top..bottom) return CropHandle.Move
    return null
}

private fun Float.clampLower(lower: Float, upper: Float) = coerceIn(lower, upper.coerceAtLeast(lower))

private fun Float.clampUpper(lower: Float, upper: Float) = coerceIn(lower.coerceAtMost(upper), upper)

private fun NormalizedRect.draggedBy(
    handle: CropHandle,
    position: Offset,
    delta: Offset,
    boxSize: IntSize,
    minSize: Float,
    aspect: Float?,
): NormalizedRect {
    val boxWidth = boxSize.width.toFloat()
    val boxHeight = boxSize.height.toFloat()
    var left = left * boxWidth
    var top = top * boxHeight
    var right = right * boxWidth
    var bottom = bottom * boxHeight
    val minWidth = min(minSize, boxWidth)
    val minHeight = min(minSize, boxHeight)
    if (handle == CropHandle.Move) {
        val dx = delta.x.coerceIn(-left, boxWidth - right)
        val dy = delta.y.coerceIn(-top, boxHeight - bottom)
        left += dx
        right += dx
        top += dy
        bottom += dy
    } else if (aspect == null) {
        when (handle) {
            CropHandle.TopLeft -> {
                left = position.x.clampLower(0f, right - minWidth)
                top = position.y.clampLower(0f, bottom - minHeight)
            }
            CropHandle.TopRight -> {
                right = position.x.clampUpper(left + minWidth, boxWidth)
                top = position.y.clampLower(0f, bottom - minHeight)
            }
            CropHandle.BottomLeft -> {
                left = position.x.clampLower(0f, right - minWidth)
                bottom = position.y.clampUpper(top + minHeight, boxHeight)
            }
            CropHandle.BottomRight -> {
                right = position.x.clampUpper(left + minWidth, boxWidth)
                bottom = position.y.clampUpper(top + minHeight, boxHeight)
            }
            CropHandle.Top -> top = position.y.clampLower(0f, bottom - minHeight)
            CropHandle.Bottom -> bottom = position.y.clampUpper(top + minHeight, boxHeight)
            CropHandle.Left -> left = position.x.clampLower(0f, right - minWidth)
            CropHandle.Right -> right = position.x.clampUpper(left + minWidth, boxWidth)
            CropHandle.Move -> Unit
        }
    } else {
        val resized = resizeLocked(handle, position, left, top, right, bottom, boxWidth, boxHeight, minWidth, aspect)
        left = resized[0]
        top = resized[1]
        right = resized[2]
        bottom = resized[3]
    }
    return NormalizedRect(left / boxWidth, top / boxHeight, right / boxWidth, bottom / boxHeight)
}

private fun resizeLocked(
    handle: CropHandle,
    position: Offset,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    boxWidth: Float,
    boxHeight: Float,
    minWidth: Float,
    aspect: Float,
): FloatArray {
    when (handle) {
        CropHandle.TopLeft, CropHandle.TopRight, CropHandle.BottomLeft, CropHandle.BottomRight -> {
            val anchorX = if (handle == CropHandle.TopLeft || handle == CropHandle.BottomLeft) right else left
            val anchorY = if (handle == CropHandle.TopLeft || handle == CropHandle.TopRight) bottom else top
            val maxWidth = if (anchorX == right) anchorX else boxWidth - anchorX
            val maxHeight = if (anchorY == bottom) anchorY else boxHeight - anchorY
            val upper = min(maxWidth, maxHeight * aspect).coerceAtLeast(0f)
            val newWidth = max(abs(position.x - anchorX), abs(position.y - anchorY) * aspect)
                .clampLower(minWidth, upper)
            val newHeight = newWidth / aspect
            val newLeft = if (handle == CropHandle.TopLeft || handle == CropHandle.BottomLeft) anchorX - newWidth else anchorX
            val newTop = if (handle == CropHandle.TopLeft || handle == CropHandle.TopRight) anchorY - newHeight else anchorY
            return floatArrayOf(newLeft, newTop, newLeft + newWidth, newTop + newHeight)
        }
        else -> {
            val centerX = (left + right) / 2f
            val centerY = (top + bottom) / 2f
            val maxWidth = 2f * min(centerX, boxWidth - centerX)
            val maxHeight = 2f * min(centerY, boxHeight - centerY)
            val rawWidth: Float
            val rawHeight: Float
            when (handle) {
                CropHandle.Left -> {
                    rawWidth = right - position.x
                    rawHeight = rawWidth / aspect
                }
                CropHandle.Right -> {
                    rawWidth = position.x - left
                    rawHeight = rawWidth / aspect
                }
                CropHandle.Top -> {
                    rawHeight = bottom - position.y
                    rawWidth = rawHeight * aspect
                }
                CropHandle.Bottom -> {
                    rawHeight = position.y - top
                    rawWidth = rawHeight * aspect
                }
                else -> return floatArrayOf(left, top, right, bottom)
            }
            val newWidth = rawWidth.clampLower(minWidth, min(maxWidth, maxHeight * aspect))
            val newHeight = newWidth / aspect
            return floatArrayOf(centerX - newWidth / 2f, centerY - newHeight / 2f, centerX + newWidth / 2f, centerY + newHeight / 2f)
        }
    }
}
