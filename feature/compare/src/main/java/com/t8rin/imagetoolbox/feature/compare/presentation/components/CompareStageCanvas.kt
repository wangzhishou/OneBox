/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, derived from T8RIN ImageToolbox Compare screen
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.t8rin.imagetoolbox.feature.compare.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.transform.Transformation
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import androidx.compose.ui.platform.SoundEffectOnInteraction
import com.t8rin.imagetoolbox.feature.compare.presentation.audio.CompareCue
import com.t8rin.imagetoolbox.feature.compare.presentation.audio.CompareStageSound
import com.t8rin.imagetoolbox.feature.compare.presentation.components.model.CompareData
import com.t8rin.imagetoolbox.feature.compare.presentation.components.model.ifNotEmpty
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.Picture
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private data class DrawRect(
    val left: Float,
    val top: Float,
    val w: Float,
    val h: Float,
)

private fun fitRect(
    availW: Float,
    availH: Float,
    iw: Float,
    ih: Float,
    centerX: Float,
    centerY: Float,
    camScale: Float,
    camOffset: Offset,
): DrawRect {
    val fit = min(availW / iw, availH / ih).coerceAtLeast(0.0001f)
    val w = iw * fit * camScale
    val h = ih * fit * camScale
    return DrawRect(
        left = centerX + camOffset.x - w / 2f,
        top = centerY + camOffset.y - h / 2f,
        w = w,
        h = h,
    )
}

private fun DrawScope.drawFitImage(
    image: ImageBitmap,
    rect: DrawRect,
    alpha: Float = 1f,
    filter: FilterQuality = FilterQuality.Medium,
) {
    withTransform({
        translate(rect.left, rect.top)
        scale(rect.w / image.width, rect.h / image.height, pivot = Offset.Zero)
    }) {
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(image.width, image.height),
            alpha = alpha,
            filterQuality = filter,
        )
    }
}

private suspend fun PointerInputScope.awaitPinchCycle(onPinch: (pan: Offset, zoom: Float) -> Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val ev = awaitPointerEvent()
            val pressed = ev.changes.filter { it.pressed }
            if (pressed.size >= 2) {
                val a = pressed[0]
                val b = pressed[1]
                val prevDist = (a.previousPosition - b.previousPosition).getDistance()
                val dist = (a.position - b.position).getDistance()
                val zoom = if (prevDist > 1f) (dist / prevDist).coerceIn(0.5f, 2f) else 1f
                val prevCenter = (a.previousPosition + b.previousPosition) / 2f
                val center = (a.position + b.position) / 2f
                onPinch(center - prevCenter, zoom)
                pressed.forEach { if (it.positionChanged()) it.consume() }
            }
        } while (pressed.isNotEmpty())
    }
}

@Composable
internal fun CompareStageCanvas(
    compareType: CompareType,
    bitmapPair: CompareData,
    pixelByPixelCompareState: PixelByPixelCompareState,
    compareProgress: Float,
    onCompareProgressChange: (Float) -> Unit,
    isPortrait: Boolean,
    isLabelsEnabled: Boolean,
    createPixelByPixelTransformation: () -> Transformation,
    tapShowSecond: Boolean,
    holdShowSecond: Boolean,
    onToggleTapImage: () -> Unit,
    onHoldShowSecondChange: (Boolean) -> Unit,
    lensPosition: Offset,
    onLensPositionChange: (Offset) -> Unit,
    lensZoom: Float,
    sound: CompareStageSound,
    modifier: Modifier = Modifier,
    topInset: androidx.compose.ui.unit.Dp = 0.dp,
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
) {
    if (compareType == CompareType.PixelByPixel) {
        PixelByPixelPane(
            bitmapPair = bitmapPair,
            pixelByPixelCompareState = pixelByPixelCompareState,
            compareProgress = compareProgress,
            createPixelByPixelTransformation = createPixelByPixelTransformation,
            modifier = modifier,
        )
        return
    }

    bitmapPair.ifNotEmpty { beforeData, afterData ->
        val before = remember(beforeData.image) { beforeData.image.asImageBitmap() }
        val after = remember(afterData.image) { afterData.image.asImageBitmap() }
        val scope = rememberCoroutineScope()
        var camScale by remember { mutableFloatStateOf(1f) }
        var camOffset by remember { mutableStateOf(Offset.Zero) }
        var zoomJob: Job? by remember { mutableStateOf(null) }

        LaunchedEffect(beforeData.image, afterData.image) {
            camScale = 1f
            camOffset = Offset.Zero
        }

        val animateCamera: (Float, Offset) -> Unit = { targetScale, targetOffset ->
            zoomJob?.cancel()
            val fromScale = camScale
            val fromOffset = camOffset
            zoomJob = scope.launch {
                Animatable(0f).animateTo(1f, tween(250)) {
                    val t = value
                    camScale = fromScale + (targetScale - fromScale) * t
                    camOffset = Offset(
                        fromOffset.x + (targetOffset.x - fromOffset.x) * t,
                        fromOffset.y + (targetOffset.y - fromOffset.y) * t,
                    )
                }
            }
            sound.play(CompareCue.Tick)
        }
        val resetZoom: () -> Unit = { animateCamera(1f, Offset.Zero) }
        val toggleZoom: () -> Unit = {
            if (camScale > 1.2f) animateCamera(1f, Offset.Zero)
            else animateCamera(2.5f, Offset.Zero)
        }

        val applyPinch: (Offset, Float) -> Unit = { pan, zoom ->
            val next = (camScale * zoom).coerceIn(1f, 10f)
            camScale = next
            if (next > 1.001f || zoom != 1f) camOffset += pan
            if (next <= 1.001f) {
                camScale = 1f
                camOffset = Offset.Zero
            }
        }

        BoxWithConstraints(
            modifier = modifier
                .clip(RoundedCornerShape(20.dp))
                .clipToBounds(),
        ) {
            val density = LocalDensity.current
            val stageWpx = with(density) { maxWidth.toPx() }
            val stageHpx = with(density) { maxHeight.toPx() }
            val marginPx = with(density) { 6.dp.toPx() }
            val safeTopPx = with(density) { topInset.toPx() }
            val safeBottomPx = with(density) { bottomInset.toPx() }
            val safeW = (stageWpx - marginPx * 2f).coerceAtLeast(1f)
            val safeH = (stageHpx - safeTopPx - safeBottomPx - marginPx * 2f).coerceAtLeast(1f)
            val cx = stageWpx / 2f
            val cy = (safeTopPx + marginPx + safeH / 2f).coerceAtMost(stageHpx)
            val frac = compareProgress.coerceIn(0f, 100f) / 100f
            val currentProgress by rememberUpdatedState(compareProgress)

            val imageRect = fitRect(
                safeW, safeH,
                before.width.toFloat(), before.height.toFloat(),
                cx, cy, camScale, camOffset,
            )
            val imageRectB = fitRect(
                safeW, safeH,
                after.width.toFloat(), after.height.toFloat(),
                cx, cy, camScale, camOffset,
            )

            val gestureModifier = when (compareType) {
                CompareType.Slide -> Modifier.pointerInput(compareType, stageWpx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var lastX = down.position.x
                        do {
                            val ev = awaitPointerEvent()
                            val pressed = ev.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                val a = pressed[0]
                                val b = pressed[1]
                                val prevDist = (a.previousPosition - b.previousPosition).getDistance()
                                val dist = (a.position - b.position).getDistance()
                                val zoom = if (prevDist > 1f) (dist / prevDist).coerceIn(0.5f, 2f) else 1f
                                val prevCenter = (a.previousPosition + b.previousPosition) / 2f
                                val center = (a.position + b.position) / 2f
                                applyPinch(center - prevCenter, zoom)
                                pressed.forEach { if (it.positionChanged()) it.consume() }
                            } else if (pressed.size == 1) {
                                val p = pressed[0]
                                val dx = p.position.x - lastX
                                lastX = p.position.x
                                if (dx != 0f) {
                                    if (camScale > 1.01f) {
                                        applyPinch(Offset(dx, 0f), 1f)
                                    } else {
                                        onCompareProgressChange(
                                            (currentProgress + dx / stageWpx.coerceAtLeast(1f) * 100f).coerceIn(0f, 100f)
                                        )
                                    }
                                    p.consume()
                                }
                            }
                        } while (pressed.isNotEmpty())
                    }
                }
                CompareType.Lens -> {
                    val currentImageRect by rememberUpdatedState(imageRect)
                    Modifier
                        .pointerInput(compareType) {
                            awaitPinchCycle { pan, zoom -> applyPinch(pan, zoom) }
                        }
                        .pointerInput(compareType) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                fun moveLensTo(pos: Offset) {
                                    val r = currentImageRect
                                    if (r.w > 1f && r.h > 1f) {
                                        onLensPositionChange(
                                            Offset(
                                                ((pos.x - r.left) / r.w).coerceIn(0.04f, 0.96f),
                                                ((pos.y - r.top) / r.h).coerceIn(0.04f, 0.96f),
                                            )
                                        )
                                    }
                                }
                                moveLensTo(down.position)
                                do {
                                    val ev = awaitPointerEvent()
                                    val pressed = ev.changes.filter { it.pressed }
                                    if (pressed.size == 1) moveLensTo(pressed[0].position)
                                } while (pressed.isNotEmpty())
                            }
                        }
                }
                CompareType.Tap -> Modifier
                    .pointerInput(compareType) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val start = down.position
                            val res = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val pressed = ev.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) return@withTimeoutOrNull true
                                    if (pressed.size > 1) return@withTimeoutOrNull false
                                    if ((pressed[0].position - start).getDistance() > touchSlop) {
                                        return@withTimeoutOrNull false
                                    }
                                }
                            }
                            when (res) {
                                true -> {
                                    onToggleTapImage()
                                    sound.play(CompareCue.Tick)
                                }
                                null -> {
                                    onHoldShowSecondChange(true)
                                    sound.play(CompareCue.Hold)
                                    var up = false
                                    while (!up) {
                                        val ev = awaitPointerEvent()
                                        if (ev.changes.none { it.pressed }) up = true
                                    }
                                    onHoldShowSecondChange(false)
                                    sound.play(CompareCue.Hold)
                                }
                                else -> Unit
                            }
                        }
                    }
                    .pointerInput(compareType) {
                        awaitPinchCycle { pan, zoom -> applyPinch(pan, zoom) }
                    }
                else -> Modifier.pointerInput(compareType) {
                    awaitPinchCycle { pan, zoom -> applyPinch(pan, zoom) }
                }
            }

            val primaryColor = MaterialTheme.colorScheme.primary
            val surfaceLineColor = MaterialTheme.colorScheme.surface
            val onSurfaceIcon = MaterialTheme.colorScheme.onSurface
            val scrimColor = MaterialTheme.colorScheme.scrim
            val dividerCd = stringResource(CoreR.string.ui_compare_stage_curtain_handle)
            val resetZoomCd = stringResource(CoreR.string.ui_compare_stage_reset_zoom)
            val beforeLabel = stringResource(CoreR.string.ui_compare_stage_before)
            val afterLabel = stringResource(CoreR.string.ui_compare_stage_after)
            val zoomLevelText = stringResource(CoreR.string.ui_compare_stage_zoom_level, camScale)
            val lensFactorText = stringResource(CoreR.string.ui_compare_stage_zoom_factor, lensZoom.roundToInt())

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(gestureModifier),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    when (compareType) {
                        CompareType.Slide -> {
                            drawFitImage(after, imageRectB)
                            clipRect(left = 0f, top = 0f, right = size.width * frac, bottom = size.height) {
                                drawFitImage(before, imageRect)
                            }
                            val lineX = size.width * frac
                            val lineTop = (minOf(imageRect.top, imageRectB.top) - with(density) { 6.dp.toPx() }).coerceAtLeast(0f)
                            val lineBottom = (maxOf(imageRect.top + imageRect.h, imageRectB.top + imageRectB.h) + with(density) { 6.dp.toPx() }).coerceAtMost(size.height)
                            drawLine(
                                color = surfaceLineColor,
                                start = Offset(lineX, lineTop),
                                end = Offset(lineX, lineBottom),
                                strokeWidth = with(density) { 4.dp.toPx() },
                            )
                            drawLine(
                                color = primaryColor,
                                start = Offset(lineX, lineTop),
                                end = Offset(lineX, lineBottom),
                                strokeWidth = with(density) { 2.dp.toPx() },
                            )
                        }
                        CompareType.Lens -> {
                            drawFitImage(before, imageRect)
                            val lx = imageRect.left + lensPosition.x * imageRect.w
                            val ly = imageRect.top + lensPosition.y * imageRect.h
                            val radius = (min(size.width, size.height) * 0.2f).coerceIn(
                                with(density) { 56.dp.toPx() },
                                with(density) { 120.dp.toPx() },
                            )
                            val circle = Path().apply {
                                addOval(Rect(lx - radius, ly - radius, lx + radius, ly + radius))
                            }
                            val magB = DrawRect(
                                left = lx + (imageRectB.left - lx) * lensZoom,
                                top = ly + (imageRectB.top - ly) * lensZoom,
                                w = imageRectB.w * lensZoom,
                                h = imageRectB.h * lensZoom,
                            )
                            val magA = DrawRect(
                                left = lx + (imageRect.left - lx) * lensZoom,
                                top = ly + (imageRect.top - ly) * lensZoom,
                                w = imageRect.w * lensZoom,
                                h = imageRect.h * lensZoom,
                            )

                            clipPath(circle) {
                                drawFitImage(after, magB, filter = FilterQuality.None)
                            }
                            clipPath(circle) {
                                clipRect(left = lx - radius, top = ly - radius, right = lx, bottom = ly + radius) {
                                    drawFitImage(before, magA, filter = FilterQuality.None)
                                }
                            }
                            drawLine(
                                color = Color.White,
                                start = Offset(lx, ly - radius),
                                end = Offset(lx, ly + radius),
                                strokeWidth = with(density) { 1.5.dp.toPx() },
                            )
                            drawCircle(
                                color = scrimColor.copy(alpha = 0.28f),
                                radius = radius + 3.dp.toPx(),
                                center = Offset(lx, ly),
                                style = Stroke(width = 8.dp.toPx()),
                            )
                            drawCircle(
                                color = Color.White,
                                radius = radius,
                                center = Offset(lx, ly),
                                style = Stroke(width = 2.5.dp.toPx()),
                            )
                            drawArc(
                                color = primaryColor,
                                startAngle = 20f,
                                sweepAngle = 75f,
                                useCenter = false,
                                topLeft = Offset(lx - radius, ly - radius),
                                size = Size(radius * 2f, radius * 2f),
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                        CompareType.Tap -> {
                            drawFitImage(if (tapShowSecond || holdShowSecond) after else before, if (tapShowSecond || holdShowSecond) imageRectB else imageRect)
                        }
                        CompareType.SideBySide -> {
                            val halfW = if (isPortrait) safeW else safeW / 2f - 3.dp.toPx()
                            val halfH = if (isPortrait) safeH / 2f - 3.dp.toPx() else safeH
                            val leftCenterX = if (isPortrait) cx else marginPx + halfW / 2f
                            val rightCenterX = if (isPortrait) cx else cx + halfW / 2f + 3.dp.toPx()
                            val topCenterY = if (isPortrait) marginPx + halfH / 2f else cy
                            val bottomCenterY = if (isPortrait) cy + halfH / 2f + 3.dp.toPx() else cy
                            val rA = fitRect(halfW, halfH, before.width.toFloat(), before.height.toFloat(), leftCenterX, topCenterY, camScale, camOffset)
                            val rB = fitRect(halfW, halfH, after.width.toFloat(), after.height.toFloat(), rightCenterX, bottomCenterY, camScale, camOffset)
                            drawFitImage(before, rA)
                            drawFitImage(after, rB)
                        }
                        CompareType.Transparency -> {
                            drawFitImage(before, imageRect)
                            drawFitImage(after, imageRectB, alpha = compareProgress.coerceIn(0f, 100f) / 100f)
                        }
                    }
                }

                if (compareType == CompareType.Slide) {
                    val handleW = with(density) { 46.dp.toPx() }
                    val handleH = with(density) { 74.dp.toPx() }
                    GlassSurface(
                        style = GlassStyle.Medium,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .offset {
                                val maxCx = (stageWpx - handleW / 2f).coerceAtLeast(handleW / 2f)
                                val handleCx = (stageWpx * frac).coerceIn(handleW / 2f, maxCx)
                                IntOffset(
                                    (handleCx - handleW / 2f).roundToInt(),
                                    (cy - handleH / 2f).roundToInt(),
                                )
                            }
                            .width(46.dp)
                            .height(74.dp)
                            .semantics { contentDescription = dividerCd },
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Outlined.LineChevronLeft,
                                contentDescription = null,
                                tint = onSurfaceIcon,
                                modifier = Modifier
                                    .size(20.dp)
                                    .offset(x = (-9).dp),
                            )
                            Icon(
                                imageVector = Icons.Outlined.LineChevronRight,
                                contentDescription = null,
                                tint = onSurfaceIcon,
                                modifier = Modifier
                                    .size(20.dp)
                                    .offset(x = 9.dp),
                            )
                        }
                    }

                    if (isLabelsEnabled) {
                        ThinTagPill(
                            text = beforeLabel,
                            modifier = Modifier.offset {
                                val pad = with(density) { 8.dp.toPx() }
                                val w = with(density) { 74.dp.toPx() }
                                IntOffset(
                                    (imageRect.left + pad).roundToInt().coerceIn(4, (stageWpx - w - 4f).roundToInt().coerceAtLeast(4)),
                                    (imageRect.top + pad).roundToInt().coerceAtLeast(4),
                                )
                            },
                        )
                        ThinTagPill(
                            text = afterLabel,
                            modifier = Modifier.offset {
                                val pad = with(density) { 8.dp.toPx() }
                                val w = with(density) { 74.dp.toPx() }
                                IntOffset(
                                    (imageRect.left + imageRect.w - w - pad).roundToInt().coerceIn(4, (stageWpx - w - 4f).roundToInt().coerceAtLeast(4)),
                                    (imageRect.top + pad).roundToInt().coerceAtLeast(4),
                                )
                            },
                        )
                    }
                }

                if (compareType == CompareType.Lens) {
                    val radiusPx = min(stageWpx, stageHpx) * 0.2f
                    val clampedRadiusPx = radiusPx.coerceIn(
                        with(density) { 56.dp.toPx() },
                        with(density) { 120.dp.toPx() },
                    )
                    val lxPx = imageRect.left + lensPosition.x * imageRect.w
                    val lyPx = imageRect.top + lensPosition.y * imageRect.h
                    GlassSurface(
                        style = GlassStyle.Regular,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.offset {
                            val badgeW = with(density) { 52.dp.toPx() }
                            val badgeH = with(density) { 26.dp.toPx() }
                            val maxX = (stageWpx - badgeW).coerceAtLeast(0f)
                            val rawX = lxPx - badgeW / 2f
                            val rawY = lyPx + clampedRadiusPx + with(density) { 6.dp.toPx() }
                            IntOffset(
                                rawX.coerceIn(4f, maxX).roundToInt(),
                                rawY.coerceAtMost(stageHpx - badgeH - 4f).roundToInt(),
                            )
                        },
                    ) {
                        Box(
                            modifier = Modifier.size(width = 52.dp, height = 26.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = lensFactorText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                if (compareType == CompareType.Tap) {
                    val showingB = tapShowSecond || holdShowSecond
                    GlassSurface(
                        style = GlassStyle.Medium,
                        shape = CircleShape,
                        color = if (showingB) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (showingB) CoreR.string.ui_compare_stage_showing_b
                                else CoreR.string.ui_compare_stage_showing_a
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (showingB) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                if (compareType == CompareType.SideBySide && isLabelsEnabled) {
                    CompareLabel(
                        uri = beforeData.uri,
                        alignment = Alignment.TopStart,
                        enabled = true,
                        shape = RoundedCornerShape(14.dp),
                        badgeText = "A",
                        modifier = Modifier.padding(start = 12.dp, top = 12.dp),
                    )
                    CompareLabel(
                        uri = afterData.uri,
                        alignment = if (isPortrait) Alignment.BottomStart else Alignment.TopEnd,
                        enabled = true,
                        shape = RoundedCornerShape(14.dp),
                        badgeText = "B",
                        modifier = Modifier.padding(
                            start = if (isPortrait) 12.dp else 0.dp,
                            bottom = if (isPortrait) 12.dp else 0.dp,
                            top = if (isPortrait) 0.dp else 12.dp,
                            end = if (isPortrait) 0.dp else 12.dp,
                        ),
                    )
                }

                if (compareType == CompareType.Transparency && isLabelsEnabled) {
                    CompareLabel(
                        uri = beforeData.uri,
                        alignment = Alignment.TopStart,
                        enabled = true,
                        shape = RoundedCornerShape(14.dp),
                        badgeText = "A",
                        modifier = Modifier.padding(start = 12.dp, top = 12.dp),
                    )
                    CompareLabel(
                        uri = afterData.uri,
                        alignment = Alignment.BottomEnd,
                        enabled = true,
                        shape = RoundedCornerShape(14.dp),
                        badgeText = "B",
                        modifier = Modifier.padding(end = 12.dp, bottom = 12.dp),
                    )
                }

                if (compareType != CompareType.SideBySide) {
                    SoundEffectOnInteraction(enabled = false) {
                        Row(
                            modifier = Modifier.offset {
                                val pad = with(density) { 10.dp.toPx() }
                                val hBadge = with(density) { 44.dp.toPx() }
                                IntOffset(
                                    (imageRect.left + pad).roundToInt().coerceAtLeast(4),
                                    (imageRect.top + imageRect.h - hBadge).roundToInt().coerceIn(4, (stageHpx - 36.dp.toPx()).roundToInt().coerceAtLeast(4)),
                                )
                            },
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GlassSurface(
                                onClick = resetZoom,
                                style = GlassStyle.Thick,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.semantics { contentDescription = resetZoomCd },
                            ) {
                                Text(
                                    text = zoomLevelText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                            GlassIconButton(
                                onClick = toggleZoom,
                                style = GlassStyle.Regular,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineZoomIn,
                                    contentDescription = stringResource(CoreR.string.zoom),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinTagPill(text: String, modifier: Modifier = Modifier) {
    GlassSurface(
        style = GlassStyle.Thick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.width(74.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        )
    }
}

@Composable
private fun PixelByPixelPane(
    bitmapPair: CompareData,
    pixelByPixelCompareState: PixelByPixelCompareState,
    compareProgress: Float,
    createPixelByPixelTransformation: () -> Transformation,
    modifier: Modifier = Modifier,
) {
    var isLoading by remember { mutableStateOf(false) }
    val first = bitmapPair.first?.image
    val second = bitmapPair.second?.image

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        if (first != null) {
            var transformations by remember { mutableStateOf<List<Transformation>>(emptyList()) }
            LaunchedEffect(first, second, compareProgress, pixelByPixelCompareState) {
                delay(300.milliseconds)
                transformations = listOf(createPixelByPixelTransformation())
            }
            Picture(
                model = first,
                transformations = transformations,
                onSuccess = { isLoading = false },
                onLoading = { isLoading = true },
                contentDescription = null,
                contentScale = ContentScale.Inside,
                showTransparencyChecker = false,
                shimmerEnabled = false,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (isLoading && first != null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EnhancedLoadingIndicator()
            }
        }
    }
}
