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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.crop.model.NormalizedPoint
import com.wanbaohe.core.crop.model.PerspectiveQuad
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
internal fun CropPerspectiveOverlay(
    image: ImageBitmap,
    state: CropEditorState,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val hitRadius = with(density) { 32.dp.toPx() }
    val pointRadius = with(density) { 7.dp.toPx() }
    val strokeWidth = with(density) { 2.dp.toPx() }
    val magnifierRadius = with(density) { 48.dp.toPx() }
    val frameColor = MaterialTheme.colorScheme.surfaceBright
    val accentColor = MaterialTheme.colorScheme.primary
    var activePoint by remember { mutableStateOf<NormalizedPoint?>(null) }
    var activePosition by remember { mutableStateOf<Offset?>(null) }

    Canvas(
        modifier = modifier.pointerInput(hitRadius, state.coercePointsToImage) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val quad = state.spec.perspectiveQuad ?: return@awaitEachGesture
                val index = quad.points().indices.minByOrNull { position ->
                    (quad.points()[position].toOffset(size.width, size.height) - down.position).getDistance()
                }?.takeIf { position ->
                    (quad.points()[position].toOffset(size.width, size.height) - down.position).getDistance() <= hitRadius
                } ?: return@awaitEachGesture
                activePoint = quad.points()[index]
                activePosition = down.position
                down.consume()
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val range = if (state.coercePointsToImage) 0f..1f else -0.25f..1.25f
                    val point = NormalizedPoint(
                        (change.position.x / size.width).coerceIn(range),
                        (change.position.y / size.height).coerceIn(range),
                    )
                    state.setPerspectiveQuad(quadWithPoint(state.spec.perspectiveQuad ?: quad, index, point))
                    activePoint = point
                    activePosition = change.position
                    change.consume()
                }
                activePoint = null
                activePosition = null
            }
        },
    ) {
        val quad = state.spec.perspectiveQuad ?: return@Canvas
        val points = quad.points().map { it.toOffset(size.width, size.height) }
        for (index in points.indices) {
            drawLine(
                color = frameColor,
                start = points[index],
                end = points[(index + 1) % points.size],
                strokeWidth = strokeWidth,
            )
        }
        points.forEach { point ->
            drawCircle(color = accentColor, radius = pointRadius, center = point)
            drawCircle(color = frameColor, radius = pointRadius, center = point, style = Stroke(strokeWidth))
        }
        val selected = activePoint
        val position = activePosition
        if (state.magnifierEnabled && selected != null && position != null) {
            val center = Offset(
                x = position.x.coerceIn(magnifierRadius, size.width - magnifierRadius),
                y = (position.y - magnifierRadius * 2.5f).coerceIn(
                    magnifierRadius,
                    size.height - magnifierRadius,
                ),
            )
            val clip = Path().apply {
                addOval(Rect(center.x - magnifierRadius, center.y - magnifierRadius, center.x + magnifierRadius, center.y + magnifierRadius))
            }
            val sourcePoint = selected.toSourcePoint(image.width, image.height, state)
            val sampleRadius = max(8, min(image.width, image.height) / 20)
            val srcLeft = (sourcePoint.x - sampleRadius).toInt().coerceIn(0, image.width - 1)
            val srcTop = (sourcePoint.y - sampleRadius).toInt().coerceIn(0, image.height - 1)
            val srcRight = (sourcePoint.x + sampleRadius).toInt().coerceIn(srcLeft + 1, image.width)
            val srcBottom = (sourcePoint.y + sampleRadius).toInt().coerceIn(srcTop + 1, image.height)
            clipPath(clip) {
                drawImage(
                    image = image,
                    srcOffset = IntOffset(srcLeft, srcTop),
                    srcSize = IntSize(srcRight - srcLeft, srcBottom - srcTop),
                    dstOffset = IntOffset(
                        (center.x - magnifierRadius).toInt(),
                        (center.y - magnifierRadius).toInt(),
                    ),
                    dstSize = IntSize((magnifierRadius * 2).toInt(), (magnifierRadius * 2).toInt()),
                )
            }
            drawCircle(color = frameColor, radius = magnifierRadius, center = center, style = Stroke(strokeWidth))
        }
    }
}

private fun quadWithPoint(quad: PerspectiveQuad, index: Int, point: NormalizedPoint) = when (index) {
    0 -> quad.copy(topLeft = point)
    1 -> quad.copy(topRight = point)
    2 -> quad.copy(bottomRight = point)
    else -> quad.copy(bottomLeft = point)
}

private fun NormalizedPoint.toOffset(width: Number, height: Number) =
    Offset(x * width.toFloat(), y * height.toFloat())

private fun NormalizedPoint.toSourcePoint(width: Int, height: Int, state: CropEditorState): Offset {
    val degrees = state.totalDegrees
    val bounds = rotatedBounds(width.toFloat(), height.toFloat(), degrees)
    val centered = Offset(x * bounds.width - bounds.width / 2f, y * bounds.height - bounds.height / 2f)
    val radians = Math.toRadians(-degrees.toDouble())
    val cosine = cos(radians).toFloat()
    val sine = sin(radians).toFloat()
    var sourceX = (centered.x * cosine - centered.y * sine + width / 2f) / width
    var sourceY = (centered.x * sine + centered.y * cosine + height / 2f) / height
    if (state.spec.flipHorizontal) sourceX = 1f - sourceX
    if (state.spec.flipVertical) sourceY = 1f - sourceY
    return Offset(sourceX.coerceIn(0f, 1f) * width, sourceY.coerceIn(0f, 1f) * height)
}
