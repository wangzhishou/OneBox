/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.colortools.presentation.stage

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.colortools.presentation.audio.ColorStageSound
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private const val DEFAULT_CAMERA_YAW = -32f
private const val DEFAULT_CAMERA_PITCH = 27f
private const val DEFAULT_CAMERA_ZOOM = 1f

private class StageCameraState {
    var yaw by mutableFloatStateOf(DEFAULT_CAMERA_YAW)
    var pitch by mutableFloatStateOf(DEFAULT_CAMERA_PITCH)
    var zoom by mutableFloatStateOf(DEFAULT_CAMERA_ZOOM)
}

private class InertiaJobHolder {
    var job: Job? = null
    var resetJob: Job? = null
}

private class SolidFrameBuffers(mesh: ColorSolidMesh) {
    val screenPositions = FloatArray(mesh.vertexCount * 2)
    val litColors = IntArray(mesh.vertexCount)
    val visibleIndices = ShortArray(mesh.triangles.size)
    val baseRed = IntArray(mesh.vertexCount)
    val baseGreen = IntArray(mesh.vertexCount)
    val baseBlue = IntArray(mesh.vertexCount)

    init {
        check(screenPositions.size == mesh.vertexCount * 2)
        check(litColors.size == mesh.vertexCount)
        for (i in 0 until mesh.vertexCount) {
            val color = mesh.baseColors[i]
            baseRed[i] = (color ushr 16) and 0xFF
            baseGreen[i] = (color ushr 8) and 0xFF
            baseBlue[i] = color and 0xFF
        }
    }
}

private class SolidMeshRenderer(
    val mesh: ColorSolidMesh
) {
    val buffers = SolidFrameBuffers(mesh)
    val paint = AndroidPaint().apply {
        color = android.graphics.Color.WHITE
        style = AndroidPaint.Style.FILL
    }
}

@Composable
internal fun ColorSolidStage(
    selectedColor: Color,
    onColorPicked: (Color) -> Unit,
    sound: ColorStageSound,
    modifier: Modifier = Modifier
) {
    var mode by rememberSaveable { mutableStateOf(ColorSolidMode.HSV_CYLINDER) }
    var soundEnabled by rememberSaveable { mutableStateOf(true) }
    val camera = remember { StageCameraState() }
    val inertiaHolder = remember { InertiaJobHolder() }
    val scope = rememberCoroutineScope()
    val mesh = remember(mode) { ColorSolidGeometry.buildMesh(mode) }
    val renderer = remember(mesh) { SolidMeshRenderer(mesh) }
    val animatedMarkerColor = animateColorAsState(
        targetValue = selectedColor,
        animationSpec = tween(durationMillis = 200),
        label = "color_solid_marker"
    )
    val hsvScratch = remember { FloatArray(3) }
    val hslScratch = remember { FloatArray(3) }
    val markerPoint = remember { FloatArray(2) }
    val floorPoint = remember { FloatArray(2) }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 7f)) }

    val density = LocalDensity.current
    val densityValue = density.density
    var canvasHeightPx by remember { mutableFloatStateOf(0f) }
    // overlay 实测高度只在 draw / pointerInput 阶段读取，避免测量回写触发整棵重组。
    val topOverlayHeightPx = remember { mutableFloatStateOf(0f) }
    val bottomOverlayHeightPx = remember { mutableFloatStateOf(0f) }

    val isCompactStage by remember(densityValue) {
        derivedStateOf {
            ColorSolidGeometry.isCompactStageHeight(canvasHeightPx, densityValue)
        }
    }
    val showStageHint by remember(densityValue) {
        derivedStateOf {
            ColorSolidGeometry.showsStageHint(canvasHeightPx, densityValue)
        }
    }
    val showBottomHex by remember(densityValue) {
        derivedStateOf {
            ColorSolidGeometry.showsBottomHex(canvasHeightPx, densityValue)
        }
    }
    val floorStrokeWidth = with(density) { 1.dp.toPx() }
    val dashStrokeWidth = with(density) { 1.5.dp.toPx() }

    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val themePrimary = MaterialTheme.colorScheme.primary
    val themeSecondary = MaterialTheme.colorScheme.secondary

    val haptic = LocalHapticFeedback.current
    val latestOnColorPicked by rememberUpdatedState(onColorPicked)
    val latestSelectedAlpha by rememberUpdatedState(selectedColor.alpha)

    LaunchedEffect(soundEnabled) {
        sound.setEnabled(soundEnabled)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, sound) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> sound.setActive(true)
                Lifecycle.Event.ON_STOP -> sound.setActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        sound.setActive(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            inertiaHolder.job?.cancel()
            inertiaHolder.resetJob?.cancel()
        }
    }

    fun resetCameraView() {
        inertiaHolder.job?.cancel()
        inertiaHolder.resetJob?.cancel()
        inertiaHolder.resetJob = scope.launch {
            val startYaw = camera.yaw
            val deltaYaw = ((DEFAULT_CAMERA_YAW - startYaw + 540f) % 360f) - 180f
            val startPitch = camera.pitch
            val startZoom = camera.zoom
            var startFrameNanos = -1L
            while (true) {
                val frameNanos = withFrameNanos { it }
                if (startFrameNanos < 0L) startFrameNanos = frameNanos
                val progress = ((frameNanos - startFrameNanos) / 300_000_000f).coerceIn(0f, 1f)
                val eased = 1f - (1f - progress) * (1f - progress) * (1f - progress)
                camera.yaw = startYaw + deltaYaw * eased
                camera.pitch = startPitch + (DEFAULT_CAMERA_PITCH - startPitch) * eased
                camera.zoom = startZoom + (DEFAULT_CAMERA_ZOOM - startZoom) * eased
                if (progress >= 1f) break
            }
            camera.yaw = ((camera.yaw % 360f) + 360f) % 360f
        }
    }

    GlassSurface(
        modifier = modifier,
        style = GlassStyle.Thin,
        shape = MaterialTheme.shapes.extraLarge,
        borderWidth = 0.dp
    ) {
        // GlassSurface 内部 propagateMinConstraints=true；标准内层 Box 恢复普通包裹测量与准确 align。
        Box(modifier = Modifier.fillMaxSize()) {
            SoundEffectOnInteraction(enabled = false) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { canvasHeightPx = it.height.toFloat() }
                        .pointerInput(mode, densityValue) {
                            awaitEachGesture {
                                inertiaHolder.job?.cancel()
                                inertiaHolder.resetJob?.cancel()
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var totalPanDistance = 0f
                                var multiTouch = false
                                var pendingPan = Offset.Zero
                                var pendingZoom = 1f
                                var velocityYaw = 0f
                                var velocityPitch = 0f
                                var lastTimeNanos = System.nanoTime()
                                val touchSlop = viewConfiguration.touchSlop

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount > 1) multiTouch = true

                                    val pan = event.calculatePan()
                                    val zoomChange = event.calculateZoom()
                                    pendingPan += pan
                                    pendingZoom *= zoomChange
                                    totalPanDistance += pan.getDistance()

                                    val nowNanos = System.nanoTime()
                                    val dtSeconds = ((nowNanos - lastTimeNanos) / 1_000_000_000f).coerceAtLeast(0.004f)
                                    lastTimeNanos = nowNanos

                                    if (multiTouch || totalPanDistance > touchSlop) {
                                        val yawDelta = pendingPan.x * 0.36f
                                        val pitchDelta = pendingPan.y * 0.3f
                                        camera.yaw = (camera.yaw + yawDelta) % 360f
                                        camera.pitch = (camera.pitch + pitchDelta).coerceIn(-68f, 74f)
                                        if (abs(pendingZoom - 1f) > 0.001f) {
                                            camera.zoom = (camera.zoom * pendingZoom).coerceIn(0.75f, 1.45f)
                                        }
                                        if (!multiTouch) {
                                            val instantYaw = yawDelta / dtSeconds
                                            val instantPitch = pitchDelta / dtSeconds
                                            velocityYaw = velocityYaw * 0.55f + instantYaw * 0.45f
                                            velocityPitch = velocityPitch * 0.55f + instantPitch * 0.45f
                                        } else {
                                            velocityYaw = 0f
                                            velocityPitch = 0f
                                        }
                                        pendingPan = Offset.Zero
                                        pendingZoom = 1f
                                        event.changes.forEach { change -> if (change.pressed) change.consume() }
                                    }

                                    if (pressedCount == 0) {
                                        val endPosition = event.changes
                                            .firstOrNull { it.id == down.id }
                                            ?.position
                                            ?: down.position
                                        if (!multiTouch && totalPanDistance <= touchSlop) {
                                            val canvasH = size.height.toFloat()
                                            val canvasW = size.width.toFloat()
                                            val topReservePx = ColorSolidGeometry.resolveTopReservePx(
                                                canvasH,
                                                topOverlayHeightPx.floatValue,
                                                densityValue
                                            )
                                            val bottomReservePx = ColorSolidGeometry.resolveBottomReservePx(
                                                canvasH,
                                                bottomOverlayHeightPx.floatValue,
                                                densityValue
                                            )
                                            val hit = ColorSolidGeometry.pick(
                                                screenX = endPosition.x,
                                                screenY = endPosition.y,
                                                widthPx = canvasW,
                                                heightPx = canvasH,
                                                topReservePx = topReservePx,
                                                bottomReservePx = bottomReservePx,
                                                yawDeg = camera.yaw,
                                                pitchDeg = camera.pitch,
                                                zoom = camera.zoom,
                                                mode = mode
                                            )
                                            if (hit != null) {
                                                val picked = when (mode) {
                                                    ColorSolidMode.HSV_CYLINDER -> {
                                                        val argb = android.graphics.Color.HSVToColor(
                                                            floatArrayOf(hit[3], hit[4], hit[5])
                                                        )
                                                        Color(argb).copy(alpha = latestSelectedAlpha)
                                                    }

                                                    ColorSolidMode.HSL_DOUBLE_CONE -> {
                                                        val argb = ColorUtils.HSLToColor(
                                                            floatArrayOf(hit[3], hit[4], hit[5])
                                                        )
                                                        Color(argb).copy(alpha = latestSelectedAlpha)
                                                    }
                                                }
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                sound.playColor(picked)
                                                latestOnColorPicked(picked)
                                            }
                                        } else if (!multiTouch) {
                                            val startYawVelocity = velocityYaw.coerceIn(-360f, 360f)
                                            val startPitchVelocity = velocityPitch.coerceIn(-240f, 240f)
                                            if (abs(startYawVelocity) > 18f || abs(startPitchVelocity) > 18f) {
                                                inertiaHolder.job = scope.launch {
                                                    var previousFrame = withFrameNanos { it }
                                                    var yawVelocity = startYawVelocity
                                                    var pitchVelocity = startPitchVelocity
                                                    while (abs(yawVelocity) > 8f || abs(pitchVelocity) > 8f) {
                                                        val frame = withFrameNanos { it }
                                                        val dt = ((frame - previousFrame) / 1_000_000_000f)
                                                            .coerceIn(0.001f, 0.05f)
                                                        previousFrame = frame
                                                        camera.yaw = (camera.yaw + yawVelocity * dt) % 360f
                                                        val nextPitch = (camera.pitch + pitchVelocity * dt).coerceIn(-68f, 74f)
                                                        if (nextPitch != camera.pitch + pitchVelocity * dt) {
                                                            pitchVelocity = 0f
                                                        }
                                                        camera.pitch = nextPitch
                                                        val damping = exp(-5.8 * dt).toFloat()
                                                        yawVelocity *= damping
                                                        pitchVelocity *= damping
                                                    }
                                                }
                                            }
                                        }
                                        break
                                    }
                                }
                            }
                        }
                ) {
                    val width = size.width
                    val height = size.height
                    if (width <= 0f || height <= 0f) return@Canvas

                    val yawDeg = camera.yaw
                    val pitchDeg = camera.pitch
                    val zoom = camera.zoom
                    val yawRad = yawDeg * PI / 180.0
                    val pitchRad = pitchDeg * PI / 180.0
                    val cy = cos(yawRad).toFloat()
                    val sy = sin(yawRad).toFloat()
                    val cp = cos(pitchRad).toFloat()
                    val sp = sin(pitchRad).toFloat()
                    val topReservePx = ColorSolidGeometry.resolveTopReservePx(
                        height,
                        topOverlayHeightPx.floatValue,
                        densityValue
                    )
                    val bottomReservePx = ColorSolidGeometry.resolveBottomReservePx(
                        height,
                        bottomOverlayHeightPx.floatValue,
                        densityValue
                    )
                    val scale = ColorSolidGeometry.scaleFor(
                        width,
                        height,
                        topReservePx,
                        bottomReservePx,
                        zoom
                    )
                    val centerX = ColorSolidGeometry.centerXPx(width)
                    val centerY = ColorSolidGeometry.centerYPx(height, topReservePx, bottomReservePx)

                    drawCircle(
                        color = themePrimary,
                        radius = scale * 1.12f,
                        center = Offset(centerX, centerY),
                        alpha = 0.06f
                    )
                    drawCircle(
                        color = themeSecondary,
                        radius = scale * 0.84f,
                        center = Offset(centerX, centerY),
                        alpha = 0.05f
                    )

                    ColorSolidGeometry.projectTo(
                        modelX = 0f,
                        modelY = -0.5f,
                        modelZ = 0f,
                        widthPx = width,
                        heightPx = height,
                        topReservePx = topReservePx,
                        bottomReservePx = bottomReservePx,
                        yawDeg = yawDeg,
                        pitchDeg = pitchDeg,
                        zoom = zoom,
                        out = floorPoint
                    )
                    drawOval(
                        color = themeSecondary,
                        topLeft = Offset(floorPoint[0] - scale, floorPoint[1] - scale * abs(sp)),
                        size = Size(scale * 2f, scale * 2f * abs(sp)),
                        alpha = 0.24f,
                        style = Stroke(width = floorStrokeWidth)
                    )

                    val positions = mesh.positions
                    val normals = mesh.normals
                    val screenPositions = renderer.buffers.screenPositions
                    val litColors = renderer.buffers.litColors

                    for (vertex in 0 until mesh.vertexCount) {
                        val p = vertex * 3
                        val x = positions[p]
                        val y = positions[p + 1]
                        val z = positions[p + 2]
                        val x1 = cy * x + sy * z
                        val z1 = -sy * x + cy * z
                        val yView = cp * y - sp * z1

                        val spIndex = vertex * 2
                        screenPositions[spIndex] = centerX + x1 * scale
                        screenPositions[spIndex + 1] = centerY - yView * scale

                        val nx = normals[p]
                        val ny = normals[p + 1]
                        val nz = normals[p + 2]
                        val nx1 = cy * nx + sy * nz
                        val nz1 = -sy * nx + cy * nz
                        val nyView = cp * ny - sp * nz1
                        val nzView = sp * ny + cp * nz1

                        val diffuse = (nx1 * -0.351f + nyView * 0.482f + nzView * 0.803f)
                            .coerceIn(0f, 1f)
                        val shade = 0.68f + 0.32f * diffuse
                        val r = (renderer.buffers.baseRed[vertex] * shade).toInt().coerceIn(0, 255)
                        val g = (renderer.buffers.baseGreen[vertex] * shade).toInt().coerceIn(0, 255)
                        val b = (renderer.buffers.baseBlue[vertex] * shade).toInt().coerceIn(0, 255)
                        litColors[vertex] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }

                    var visibleIndexCount = 0
                    val triangles = mesh.triangles
                    val faceNormals = mesh.faceNormals
                    val visibleIndices = renderer.buffers.visibleIndices
                    for (triangle in 0 until mesh.triangleCount) {
                        val faceOffset = triangle * 3
                        val fnx = faceNormals[faceOffset]
                        val fny = faceNormals[faceOffset + 1]
                        val fnz = faceNormals[faceOffset + 2]
                        val nz1 = -sy * fnx + cy * fnz
                        val rotatedNormalZ = sp * fny + cp * nz1
                        if (rotatedNormalZ > 0f) {
                            val indexOffset = triangle * 3
                            visibleIndices[visibleIndexCount] = triangles[indexOffset].toShort()
                            visibleIndices[visibleIndexCount + 1] = triangles[indexOffset + 1].toShort()
                            visibleIndices[visibleIndexCount + 2] = triangles[indexOffset + 2].toShort()
                            visibleIndexCount += 3
                        }
                    }
                    check(visibleIndexCount % 3 == 0)

                    drawContext.canvas.nativeCanvas.drawVertices(
                        AndroidCanvas.VertexMode.TRIANGLES,
                        screenPositions.size,
                        screenPositions,
                        0,
                        null,
                        0,
                        litColors,
                        0,
                        visibleIndices,
                        0,
                        visibleIndexCount,
                        renderer.paint
                    )

                    val markerArgb = animatedMarkerColor.value.toArgb()
                    val modelX: Float
                    val modelY: Float
                    val modelZ: Float
                    when (mode) {
                        ColorSolidMode.HSV_CYLINDER -> {
                            android.graphics.Color.colorToHSV(markerArgb, hsvScratch)
                            val rad = hsvScratch[0] * PI / 180.0
                            val radius = hsvScratch[1]
                            modelX = radius * cos(rad).toFloat()
                            modelY = hsvScratch[2] - 0.5f
                            modelZ = radius * sin(rad).toFloat()
                        }

                        ColorSolidMode.HSL_DOUBLE_CONE -> {
                            ColorUtils.colorToHSL(markerArgb, hslScratch)
                            val lightness = hslScratch[2]
                            val chroma = hslScratch[1] * (1f - abs(2f * lightness - 1f))
                            val rad = hslScratch[0] * PI / 180.0
                            modelX = chroma * cos(rad).toFloat()
                            modelY = lightness - 0.5f
                            modelZ = chroma * sin(rad).toFloat()
                        }
                    }

                    ColorSolidGeometry.projectTo(
                        modelX = modelX,
                        modelY = modelY,
                        modelZ = modelZ,
                        widthPx = width,
                        heightPx = height,
                        topReservePx = topReservePx,
                        bottomReservePx = bottomReservePx,
                        yawDeg = yawDeg,
                        pitchDeg = pitchDeg,
                        zoom = zoom,
                        out = markerPoint
                    )
                    ColorSolidGeometry.projectTo(
                        modelX = modelX,
                        modelY = -0.5f,
                        modelZ = modelZ,
                        widthPx = width,
                        heightPx = height,
                        topReservePx = topReservePx,
                        bottomReservePx = bottomReservePx,
                        yawDeg = yawDeg,
                        pitchDeg = pitchDeg,
                        zoom = zoom,
                        out = floorPoint
                    )

                    drawLine(
                        color = themePrimary,
                        start = Offset(markerPoint[0], markerPoint[1]),
                        end = Offset(floorPoint[0], floorPoint[1]),
                        strokeWidth = dashStrokeWidth,
                        cap = StrokeCap.Round,
                        pathEffect = dashEffect,
                        alpha = 0.6f
                    )
                    drawCircle(
                        color = Color(markerArgb),
                        radius = scale * 0.17f,
                        center = Offset(markerPoint[0], markerPoint[1]),
                        alpha = 0.1f
                    )
                    drawCircle(
                        color = Color(markerArgb),
                        radius = scale * 0.105f,
                        center = Offset(markerPoint[0], markerPoint[1]),
                        alpha = 0.18f
                    )
                    drawCircle(
                        color = Color.Black,
                        radius = with(density) { 13.dp.toPx() },
                        center = Offset(markerPoint[0], markerPoint[1]),
                        alpha = 0.38f
                    )
                    drawCircle(
                        color = Color.White,
                        radius = with(density) { 11.5.dp.toPx() },
                        center = Offset(markerPoint[0], markerPoint[1])
                    )
                    drawCircle(
                        color = animatedMarkerColor.value.copy(alpha = 1f),
                        radius = with(density) { 8.5.dp.toPx() },
                        center = Offset(markerPoint[0], markerPoint[1])
                    )
                }
            }

            val hsvLabel = stringResource(CoreR.string.hsv)
            val hslLabel = stringResource(CoreR.string.ui_color_stage_hsl)
            val hsvDescription = stringResource(CoreR.string.ui_color_stage_hsv_cylinder)
            val hslDescription = stringResource(CoreR.string.ui_color_stage_hsl_double_cone)
            val soundIcon = if (soundEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff
            val soundDescription = stringResource(
                if (soundEnabled) CoreR.string.ui_color_stage_sound_on
                else CoreR.string.ui_color_stage_sound_off
            )
            val resetDescription = stringResource(CoreR.string.ui_color_stage_reset_view)
            val hexText = ColorSpaceConverter.formatHexWithAlpha(selectedColor)
            val chipHeight = if (isCompactStage) 28.dp else 32.dp
            val actionButtonSize = if (isCompactStage) 28.dp else 32.dp

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { topOverlayHeightPx.floatValue = it.height.toFloat() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 10.dp,
                            end = 10.dp,
                            top = if (isCompactStage) 4.dp else 8.dp,
                            bottom = if (isCompactStage) 2.dp else 4.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.wrapContentWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            Triple(ColorSolidMode.HSV_CYLINDER, hsvLabel, hsvDescription),
                            Triple(ColorSolidMode.HSL_DOUBLE_CONE, hslLabel, hslDescription)
                        ).forEach { (item, label, description) ->
                            val selected = mode == item
                            GlassSurface(
                                onClick = { mode = item },
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 58.dp)
                                    .height(chipHeight),
                                shape = CircleShape,
                                style = GlassStyle.Regular,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                borderWidth = 0.dp
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp)
                                            .semantics { contentDescription = description }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassSurface(
                            onClick = ::resetCameraView,
                            modifier = Modifier.size(actionButtonSize),
                            shape = CircleShape,
                            style = GlassStyle.Regular,
                            borderWidth = 0.dp
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.LineRestartAlt,
                                    contentDescription = resetDescription,
                                    modifier = Modifier.size(if (isCompactStage) 15.dp else 17.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        GlassSurface(
                            onClick = { soundEnabled = !soundEnabled },
                            modifier = Modifier.size(actionButtonSize),
                            shape = CircleShape,
                            style = GlassStyle.Regular,
                            borderWidth = 0.dp
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = soundIcon,
                                    contentDescription = soundDescription,
                                    modifier = Modifier.size(if (isCompactStage) 15.dp else 17.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (showStageHint) {
                    Text(
                        text = stringResource(CoreR.string.ui_color_stage_gesture_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 3.dp)
                    )
                }
            }

            if (showBottomHex) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { bottomOverlayHeightPx.floatValue = it.height.toFloat() },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(modifier = Modifier.padding(bottom = 6.dp)) {
                        GlassSurface(
                            onClick = {
                                Clipboard.copy(
                                    text = hexText,
                                    message = CoreR.string.color_copied
                                )
                            },
                            shape = CircleShape,
                            style = GlassStyle.Regular,
                            borderWidth = 0.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = 14.dp,
                                    vertical = if (isCompactStage) 3.dp else 5.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = hexText,
                                    style = if (isCompactStage) {
                                        MaterialTheme.typography.labelMedium
                                    } else {
                                        MaterialTheme.typography.labelLarge
                                    },
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Outlined.LineCopy,
                                    contentDescription = stringResource(CoreR.string.copy),
                                    modifier = Modifier.size(14.dp),
                                    tint = themePrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
