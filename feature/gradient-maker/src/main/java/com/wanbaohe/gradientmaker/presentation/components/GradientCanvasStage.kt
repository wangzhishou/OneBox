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

package com.wanbaohe.gradientmaker.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.theme.inverseByLuma
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.detectSwipes
import com.wanbaohe.core.ui.widget.modifier.meshGradient
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.wanbaohe.gradientmaker.domain.GradientType
import com.wanbaohe.gradientmaker.presentation.screenLogic.GradientMakerComponent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

const val DEVICE_FRAME_OFF = 0
const val DEVICE_FRAME_PHONE = 1
const val DEVICE_FRAME_PAD = 2

private val STAGE_CORNER_SHAPE = RoundedCornerShape(26.dp)

@Composable
internal fun GradientCanvasStage(
    component: GradientMakerComponent,
    deviceFrameMode: Int,
    transitionFromBrush: ShaderBrush?,
    transitionKey: Int,
    onCanvasEmptyTap: () -> Unit,
    onAngleDragTick: () -> Unit,
    onInsertStopAt: (Offset, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isMeshMode = component.isMeshMode
    val showMeshHandles = component.showMeshHandles
    val showOriginal = component.showOriginal
    val hasOverlayImage = component.hasOverlayImage
    val canSwipeImages = component.uris.size > 1
    val swipeEnabled = hasOverlayImage && canSwipeImages && (!isMeshMode || !showMeshHandles)

    val contourColor = Color.White

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(canvasSize) {
        if (canvasSize.width > 1 && canvasSize.height > 1) {
            component.setPreviewSize(Size(canvasSize.width.toFloat(), canvasSize.height.toFloat()))
        }
    }

    val transitionProgress = remember { Animatable(1f) }
    var activeFromBrush by remember { mutableStateOf<ShaderBrush?>(null) }
    LaunchedEffect(transitionKey) {
        if (transitionKey == 0 || transitionFromBrush == null) return@LaunchedEffect
        activeFromBrush = transitionFromBrush
        transitionProgress.snapTo(0f)
        transitionProgress.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        activeFromBrush = null
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .then(
                if (swipeEnabled) {
                    Modifier.detectSwipes(
                        onSwipeRight = component::selectLeftUri,
                        onSwipeLeft = component::selectRightUri,
                    )
                } else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        val availWidth = maxWidth
        val availHeight = maxHeight
        val targetAspect = if (hasOverlayImage) {
            component.imageAspectRatio.coerceIn(0.15f, 6f)
        } else null

        val (stageW, stageH) = if (targetAspect != null) {
            val containerAspect = if (availHeight.value > 0f) availWidth.value / availHeight.value else 1f
            if (targetAspect >= containerAspect) {
                availWidth to (availWidth / targetAspect)
            } else {
                (availHeight * targetAspect) to availHeight
            }
        } else {
            availWidth to availHeight
        }

        Box(
            modifier = Modifier
                .size(width = stageW, height = stageH)
                .clip(STAGE_CORNER_SHAPE),
            contentAlignment = Alignment.Center,
        ) {
            if (hasOverlayImage) {
                Picture(
                    model = component.selectedUri,
                    modifier = Modifier.fillMaxSize(),
                    shape = STAGE_CORNER_SHAPE,
                    size = 1500,
                )
            }

            if (isMeshMode) {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .meshGradient(
                            points = component.meshGradientState.points,
                            resolutionX = component.meshResolutionX,
                            resolutionY = component.meshResolutionY,
                            alpha = if (showOriginal) 0f else component.gradientAlpha,
                        )
                )
                if (showMeshHandles && !showOriginal) {
                    MeshDirectEditOverlay(
                        meshGradientState = component.meshGradientState,
                        selectedNode = component.selectedMeshNode,
                        onNodeSelected = { row, col ->
                            component.selectMeshNode(row, col)
                        },
                        onNodeMoved = component::updateMeshNodePosition,
                        onEmptyTap = onCanvasEmptyTap,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { onCanvasEmptyTap() })
                            }
                    )
                }
            } else {
                StandardLivingField(
                    component = component,
                    deviceFrameMode = deviceFrameMode,
                    overlayAlpha = when {
                        showOriginal -> 0f
                        hasOverlayImage -> component.gradientAlpha
                        else -> 1f
                    },
                    activeFromBrush = activeFromBrush,
                    transitionProgress = transitionProgress.value,
                    contourColor = contourColor,
                    onSizeChangedPx = { canvasSize = it },
                    onCanvasEmptyTap = onCanvasEmptyTap,
                    onAngleDragTick = onAngleDragTick,
                    onInsertStopAt = onInsertStopAt,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun StandardLivingField(
    component: GradientMakerComponent,
    deviceFrameMode: Int,
    overlayAlpha: Float,
    activeFromBrush: ShaderBrush?,
    transitionProgress: Float,
    contourColor: Color,
    onSizeChangedPx: (IntSize) -> Unit,
    onCanvasEmptyTap: () -> Unit,
    onAngleDragTick: () -> Unit,
    onInsertStopAt: (Offset, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnEmptyTap by rememberUpdatedState(onCanvasEmptyTap)
    val latestOnAngleTick by rememberUpdatedState(onAngleDragTick)
    val onInsertExternal by rememberUpdatedState(onInsertStopAt)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val touchSlopPx = with(density) { 10.dp.toPx() }
    val multiTouchSlopPx = with(density) { 36.dp.toPx() }
    val ringStrokePx = with(density) { 1.dp.toPx() }

    val currentBrush = component.brush
    val solidFallback = SolidColor(MaterialTheme.colorScheme.surfaceContainerLow)
    val fallbackColor = component.colorStops.firstOrNull()?.second ?: MaterialTheme.colorScheme.primary

    var dragReadout by remember { mutableStateOf<String?>(null) }
    var insertFlash by remember { mutableStateOf<Pair<Offset, Float>?>(null) }
    val insertPulse = remember { Animatable(1f) }

    val latestAngle by rememberUpdatedState(component.angle)
    val latestType by rememberUpdatedState(component.gradientType)
    val latestCenter by rememberUpdatedState(component.centerFriction)
    val latestRadius by rememberUpdatedState(component.radiusFriction)

    val insertAtPoint: (Offset, Float) -> Unit = { pt, f ->
        insertFlash = pt to f
        onInsertExternal(pt, f)
    }

    LaunchedEffect(insertFlash) {
        if (insertFlash != null) {
            insertPulse.snapTo(0f)
            insertPulse.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            insertFlash = null
        }
    }

    SoundEffectOnInteraction(enabled = false) {
        val canvasDesc = stringResource(CoreRes.string.ui_gradient_stage_canvas_desc)
        Box(
            modifier = modifier.semantics { contentDescription = canvasDesc },
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged(onSizeChangedPx)
                    .pointerInput(Unit) {
                        var lastTapTime = 0L
                        var lastTapPos = Offset.Zero
                        var pendingSingleTap: Job? = null

                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val startPos = firstDown.position
                            val startTime = firstDown.uptimeMillis
                            val angleAtStart = latestAngle
                            var maxPointers = 1
                            var maxSpread = 0f
                            var dragging = false
                            var lastAngleNotified = angleAtStart

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    val upTime = event.changes.maxOfOrNull { it.uptimeMillis } ?: startTime
                                    val elapsed = upTime - startTime
                                    val lastPos = event.changes.firstOrNull()?.position ?: startPos
                                    if (maxPointers >= 2) {
                                        pendingSingleTap?.cancel()
                                        if (elapsed < 450L && maxSpread < multiTouchSlopPx * 3f) {
                                            val w = size.width.toFloat().coerceAtLeast(1f)
                                            val h = size.height.toFloat().coerceAtLeast(1f)
                                            val f = computeStopFraction(
                                                point = Offset(
                                                    (startPos.x.coerceIn(0f, w)),
                                                    (startPos.y.coerceIn(0f, h)),
                                                ),
                                                size = Size(w, h),
                                                type = latestType,
                                                angle = angleAtStart,
                                                center = latestCenter,
                                                radius = latestRadius,
                                            )
                                            insertAtPoint(startPos, f)
                                        }
                                    } else if (!dragging && elapsed < 320L) {
                                        val now = lastPos
                                        val sinceLast = System.currentTimeMillis() - lastTapTime
                                        if (sinceLast < 320L && hypot(now.x - lastTapPos.x, now.y - lastTapPos.y) < multiTouchSlopPx) {
                                            pendingSingleTap?.cancel()
                                            lastTapTime = 0L
                                            val w = size.width.toFloat().coerceAtLeast(1f)
                                            val h = size.height.toFloat().coerceAtLeast(1f)
                                            val f = computeStopFraction(
                                                point = Offset(now.x.coerceIn(0f, w), now.y.coerceIn(0f, h)),
                                                size = Size(w, h),
                                                type = latestType,
                                                angle = angleAtStart,
                                                center = latestCenter,
                                                radius = latestRadius,
                                            )
                                            insertAtPoint(now, f)
                                        } else {
                                            lastTapTime = System.currentTimeMillis()
                                            lastTapPos = now
                                            pendingSingleTap?.cancel()
                                            pendingSingleTap = scope.launch {
                                                delay(330L)
                                                latestOnEmptyTap.invoke()
                                            }
                                        }
                                    }
                                    dragReadout = null
                                    break
                                }

                                maxPointers = maxOf(maxPointers, pressed.size)
                                if (pressed.size >= 2) {
                                    val a = pressed[0].position
                                    val b = pressed[1].position
                                    maxSpread = maxOf(maxSpread, hypot(a.x - b.x, a.y - b.y))
                                }

                                val main = pressed[0]
                                if (!dragging && hypot(main.position.x - startPos.x, main.position.y - startPos.y) > touchSlopPx) {
                                    dragging = true
                                }
                                if (dragging && maxPointers == 1) {
                                    main.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    when (latestType) {
                                        GradientType.Linear -> {
                                            val nextAngle = (angleAtStart + (main.position.x - startPos.x) * 0.45f)
                                                .mod(360f)
                                            component.updateLinearAngle(nextAngle)
                                            if (abs(nextAngle - lastAngleNotified) >= 6f) {
                                                lastAngleNotified = nextAngle
                                                latestOnAngleTick.invoke()
                                            }
                                            dragReadout = "${nextAngle.roundToInt()}°"
                                        }

                                        GradientType.Radial -> {
                                            val nx = (main.position.x / w).coerceIn(0f, 1f)
                                            val ny = (main.position.y / h).coerceIn(0f, 1f)
                                            component.setRadialProperties(Offset(nx, ny), latestRadius)
                                            dragReadout = "${(nx * 100).roundToInt()}% · ${(ny * 100).roundToInt()}%"
                                        }

                                        GradientType.Sweep -> {
                                            val nx = (main.position.x / w).coerceIn(0f, 1f)
                                            val ny = (main.position.y / h).coerceIn(0f, 1f)
                                            component.setRadialProperties(Offset(nx, ny), latestRadius)
                                            dragReadout = "${(nx * 100).roundToInt()}% · ${(ny * 100).roundToInt()}%"
                                        }
                                    }
                                }
                            }
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val targetBrush = currentBrush ?: solidFallback

                if (activeFromBrush != null && transitionProgress < 1f) {
                    drawRect(brush = activeFromBrush, alpha = overlayAlpha)
                    drawRect(brush = targetBrush, alpha = (overlayAlpha * transitionProgress).coerceIn(0f, 1f))
                } else {
                    drawRect(brush = targetBrush, alpha = overlayAlpha)
                }

                drawContourTexture(contourColor, ringStrokePx)

                if (deviceFrameMode != DEVICE_FRAME_OFF) {
                    val ratio = if (deviceFrameMode == DEVICE_FRAME_PHONE) 19.5f / 9f else 16f / 10f
                    var fw = w
                    var fh = fw / ratio
                    if (fh > h * 0.92f) {
                        fh = h * 0.92f
                        fw = fh * ratio
                    }
                    val left = (w - fw) / 2f
                    val top = (h - fh) / 2f
                    val scrim = Color.Black.copy(alpha = 0.22f)
                    drawRect(scrim, Offset.Zero, Size(w, top))
                    drawRect(scrim, Offset(0f, top + fh), Size(w, h - top - fh))
                    drawRect(scrim, Offset(0f, top), Size(left, fh))
                    drawRect(scrim, Offset(left + fw, top), Size(w - left - fw, fh))
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.35f),
                        topLeft = Offset(left, top),
                        size = Size(fw, fh),
                        cornerRadius = CornerRadius(36f, 36f),
                        style = Stroke(width = ringStrokePx * 5f),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.88f),
                        topLeft = Offset(left, top),
                        size = Size(fw, fh),
                        cornerRadius = CornerRadius(36f, 36f),
                        style = Stroke(width = ringStrokePx * 1.6f),
                    )
                }

                insertFlash?.let { (center, _) ->
                    val p = insertPulse.value
                    drawCircle(
                        color = Color.White.copy(alpha = (1f - p) * 0.85f),
                        radius = (18f + p * 64f),
                        center = center,
                        style = Stroke(width = ringStrokePx * 3f),
                    )
                    drawCircle(
                        color = fallbackColor.copy(alpha = 1f - p * 0.5f),
                        radius = (1f - p) * 16f + 4f,
                        center = center,
                    )
                }
            }

            dragReadout?.let { readout ->
                GlassSurface(
                    style = GlassStyle.Medium,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp),
                ) {
                    Text(
                        text = readout,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            if (deviceFrameMode != DEVICE_FRAME_OFF) {
                GlassSurface(
                    style = GlassStyle.Medium,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, bottom = 10.dp),
                ) {
                    Text(
                        text = if (deviceFrameMode == DEVICE_FRAME_PHONE) "19.5:9" else "16:10",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

private fun computeStopFraction(
    point: Offset,
    size: Size,
    type: GradientType,
    angle: Float,
    center: Offset,
    radius: Float,
): Float = when (type) {
    GradientType.Linear -> {
        val (start, end) = linearGradientEndpoints(size, angle)
        val dx = end.x - start.x
        val dy = end.y - start.y
        val denom = (dx * dx + dy * dy).coerceAtLeast(1f)
        (((point.x - start.x) * dx + (point.y - start.y) * dy) / denom).coerceIn(0f, 1f)
    }

    GradientType.Radial -> {
        val cx = size.width * center.x
        val cy = size.height * center.y
        val r = (size.width.coerceAtLeast(size.height) / 2f * radius).coerceAtLeast(1f)
        (hypot(point.x - cx, point.y - cy) / r).coerceIn(0f, 1f)
    }

    GradientType.Sweep -> {
        val cx = size.width * center.x
        val cy = size.height * center.y
        val deg = Math.toDegrees(atan2(point.y - cy, point.x - cx).toDouble()).toFloat()
        ((deg + 360f) % 360f) / 360f
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawContourTexture(
    tint: Color,
    strokePx: Float,
) {
    val w = size.width
    val h = size.height
    val textureColor = tint.copy(alpha = 0.055f)
    val path = Path()
    for (i in 0 until 5) {
        val base = h * (0.18f + i * 0.17f)
        path.reset()
        path.moveTo(0f, base)
        path.cubicTo(w * 0.28f, base - h * 0.11f, w * 0.68f, base + h * 0.13f, w, base - h * 0.04f)
        drawPath(path, color = textureColor, style = Stroke(width = strokePx))
    }
}

@Composable
private fun MeshDirectEditOverlay(
    meshGradientState: UiMeshGradientState,
    selectedNode: Pair<Int, Int>,
    onNodeSelected: (row: Int, col: Int) -> Unit,
    onNodeMoved: (row: Int, col: Int, newOffset: Offset) -> Unit,
    onEmptyTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 28.dp.toPx() }
    val normalRadiusPx = with(density) { 10.dp.toPx() }
    val selectedRadiusPx = with(density) { 14.dp.toPx() }
    val ringStrokePx = with(density) { 2.5.dp.toPx() }
    val lineStrokePx = with(density) { 1.dp.toPx() }

    val latestState by rememberUpdatedState(meshGradientState)
    val latestOnSelected by rememberUpdatedState(onNodeSelected)
    val latestOnMoved by rememberUpdatedState(onNodeMoved)
    val latestOnEmptyTap by rememberUpdatedState(onEmptyTap)

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { tapOffset ->
                    val hit = findNearestNode(
                        points = latestState.points,
                        canvasWidth = size.width.toFloat(),
                        canvasHeight = size.height.toFloat(),
                        target = tapOffset,
                        maxDistance = hitRadiusPx,
                    )
                    if (hit != null) {
                        latestOnSelected(hit.first, hit.second)
                    } else {
                        latestOnEmptyTap.invoke()
                    }
                }
            }
            .pointerInput(Unit) {
                var draggingCell: Pair<Int, Int>? = null
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val hit = findNearestNode(
                            points = latestState.points,
                            canvasWidth = size.width.toFloat(),
                            canvasHeight = size.height.toFloat(),
                            target = startOffset,
                            maxDistance = hitRadiusPx,
                        )
                        draggingCell = hit
                        if (hit != null) {
                            latestOnSelected(hit.first, hit.second)
                        }
                    },
                    onDrag = { change, _ ->
                        val cell = draggingCell ?: return@detectDragGestures
                        change.consume()
                        val (row, col) = cell
                        val posInChange = change.position
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val height = size.height.toFloat().coerceAtLeast(1f)
                        val updated = Offset(
                            x = (posInChange.x / width).coerceIn(0f, 1f),
                            y = (posInChange.y / height).coerceIn(0f, 1f),
                        )
                        latestOnMoved(row, col, updated)
                    },
                    onDragEnd = { draggingCell = null },
                    onDragCancel = { draggingCell = null },
                )
            }
    ) {
        val rows = meshGradientState.points
        if (rows.isEmpty()) return@Canvas

        val lineColor = Color.White.copy(alpha = 0.24f)
        for (r in rows.indices) {
            val row = rows[r]
            for (c in row.indices) {
                val p = Offset(row[c].first.x * size.width, row[c].first.y * size.height)
                if (c + 1 < row.size) {
                    val right = Offset(row[c + 1].first.x * size.width, row[c + 1].first.y * size.height)
                    drawLine(color = lineColor, start = p, end = right, strokeWidth = lineStrokePx)
                }
                if (r + 1 < rows.size && c < rows[r + 1].size) {
                    val down = Offset(rows[r + 1][c].first.x * size.width, rows[r + 1][c].first.y * size.height)
                    drawLine(color = lineColor, start = p, end = down, strokeWidth = lineStrokePx)
                }
            }
        }

        var selectedDrawParams: Triple<Offset, Color, Color>? = null
        for (r in rows.indices) {
            val row = rows[r]
            for (c in row.indices) {
                val (normOffset, color) = row[c]
                val center = Offset(normOffset.x * size.width, normOffset.y * size.height)
                val inverseColor = color.inverseByLuma()
                if (selectedNode.first == r && selectedNode.second == c) {
                    selectedDrawParams = Triple(center, color, inverseColor)
                } else {
                    drawCircle(color = Color.Black.copy(alpha = 0.28f), radius = normalRadiusPx + ringStrokePx, center = center)
                    drawCircle(color = color, radius = normalRadiusPx, center = center)
                    drawCircle(color = inverseColor.copy(alpha = 0.85f), radius = normalRadiusPx, center = center, style = Stroke(width = ringStrokePx * 0.7f))
                }
            }
        }

        selectedDrawParams?.let { (center, color, inverseColor) ->
            drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = selectedRadiusPx + ringStrokePx * 1.6f, center = center)
            drawCircle(color = inverseColor, radius = selectedRadiusPx + ringStrokePx, center = center)
            drawCircle(color = color, radius = selectedRadiusPx - ringStrokePx * 0.4f, center = center)
            drawCircle(color = inverseColor, radius = selectedRadiusPx * 0.24f, center = center)
        }
    }
}

private fun findNearestNode(
    points: List<List<Pair<Offset, Color>>>,
    canvasWidth: Float,
    canvasHeight: Float,
    target: Offset,
    maxDistance: Float,
): Pair<Int, Int>? {
    var bestCell: Pair<Int, Int>? = null
    var bestDist = maxDistance
    for (r in points.indices) {
        val row = points[r]
        for (c in row.indices) {
            val pt = row[c].first
            val px = pt.x * canvasWidth
            val py = pt.y * canvasHeight
            val dist = hypot(px - target.x, py - target.y)
            if (dist <= bestDist) {
                bestDist = dist
                bestCell = r to c
            }
        }
    }
    return bestCell
}
