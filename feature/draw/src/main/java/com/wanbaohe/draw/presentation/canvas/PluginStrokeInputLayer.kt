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

package com.wanbaohe.draw.presentation.canvas

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.geometry.takeOrElse
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.toBitmap
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.core.domain.model.Pt
import com.t8rin.imagetoolbox.core.utils.toTypeface
import com.t8rin.imagetoolbox.feature.draw.data.utils.drawRepeatedBitmapOnPath
import com.t8rin.imagetoolbox.feature.draw.data.utils.drawRepeatedTextOnPath
import com.t8rin.imagetoolbox.feature.draw.domain.DrawLineStyle
import com.t8rin.imagetoolbox.feature.draw.domain.DrawMode
import com.t8rin.imagetoolbox.feature.draw.domain.DrawPathMode
import com.t8rin.imagetoolbox.feature.draw.presentation.components.UiPathPaint
import com.t8rin.imagetoolbox.feature.draw.presentation.components.utils.PathHelper
import com.t8rin.imagetoolbox.feature.draw.presentation.components.utils.floodFill
import com.t8rin.imagetoolbox.feature.draw.presentation.components.utils.transformationsForMode
import com.wanbaohe.draw.data.strategies.buildShaderClipPaint
import com.wanbaohe.draw.data.strategies.toCanvasPathEffect
import com.wanbaohe.draw.presentation.screenLogic.DrawComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import android.graphics.Paint as NativePaint
import android.graphics.Path as NativePath

/**
 * 可插拔笔刷策略与形状/橡皮擦实时输入预览层：
 * - 所有实时绘制均在 Compose DrawScope 内完成（不在组合函数体中操作 Canvas）；
 * - 隐私模糊 / 马赛克 / 自定义滤镜在 pointer DOWN 时于后台计算一次滤波预览图，
 *   拖拽期间通过 [BitmapShader] 零分配以 60fps+ 实时绘制；
 * - 遇到多指缩放手势时自动取消当前单指草稿，不留残笔。
 */
@Composable
internal fun PluginStrokeInputLayer(
    component: DrawComponent,
    canvasSize: IntegerSize,
    enabled: Boolean,
    captureSnapshot: () -> Bitmap?,
    onLiveErasePathChanged: (Path?, Float) -> Unit,
    onPointerPositionChanged: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val effectiveDrawMode = component.selectedBrush.toEffectiveDrawMode()
    val drawColorWithAlpha = component.drawColor.copy(alpha = component.alpha)
    val isEraser = component.isEraser
    val strokeWidth = component.strokeWidth
    val brushSoftness = component.brushSoftness
    val drawPathMode = component.drawPathMode
    val drawLineStyle = component.drawLineStyle

    val latestDrawMode by rememberUpdatedState(effectiveDrawMode)
    val latestDrawColor by rememberUpdatedState(drawColorWithAlpha)
    val latestIsEraser by rememberUpdatedState(isEraser)
    val latestStrokeWidth by rememberUpdatedState(strokeWidth)
    val latestBrushSoftness by rememberUpdatedState(brushSoftness)
    val latestDrawPathMode by rememberUpdatedState(drawPathMode)
    val latestDrawLineStyle by rememberUpdatedState(drawLineStyle)
    val latestCanvasSize by rememberUpdatedState(canvasSize)
    val latestCaptureSnapshot by rememberUpdatedState(captureSnapshot)

    var activePath by remember { mutableStateOf<Path?>(null) }
    var activeTick by remember { mutableIntStateOf(0) }
    var effectPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var effectPreviewJob by remember { mutableStateOf<Job?>(null) }

    // 贴图印章笔刷：提前异步解码单张印章位图并复用，避免 DrawScope 期间查盘/重复创建
    var stampBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(effectiveDrawMode, strokeWidth, canvasSize) {
        val imageMode = effectiveDrawMode as? DrawMode.Image
        if (imageMode == null) {
            stampBitmap = null
        } else {
            val targetPx = strokeWidth.toPx(canvasSize).roundToInt().coerceAtLeast(8)
            stampBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val request = ImageRequest.Builder(context)
                        .data(imageMode.imageData)
                        .size(targetPx)
                        .build()
                    context.imageLoader.execute(request).image?.toBitmap()
                }.getOrNull()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            effectPreviewJob?.cancel()
            effectPreviewBitmap?.let { if (!it.isRecycled) it.recycle() }
            effectPreviewBitmap = null
            onLiveErasePathChanged(null, 0f)
        }
    }

    // 预构建普通/霓虹/文字实时预览 Paint（仅参数变化时重建）
    val livePaint = remember(
        effectiveDrawMode,
        drawColorWithAlpha,
        strokeWidth,
        brushSoftness,
        drawPathMode,
        drawLineStyle,
        canvasSize,
        isEraser,
    ) {
        buildLivePreviewPaint(
            context = context,
            drawMode = effectiveDrawMode,
            drawColor = drawColorWithAlpha,
            strokeWidth = strokeWidth,
            brushSoftness = brushSoftness,
            drawPathMode = drawPathMode,
            drawLineStyle = drawLineStyle,
            canvasSize = canvasSize,
        )
    }

    val effectShaderPaint = remember(effectPreviewBitmap, strokeWidth, drawPathMode, canvasSize) {
        effectPreviewBitmap?.takeIf { !it.isRecycled }?.let { bmp ->
            buildShaderClipPaint(
                filteredBitmap = bmp,
                strokeWidthPx = drawPathMode.convertStrokeWidth(strokeWidth, canvasSize),
                drawPathMode = drawPathMode,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (!enabled) Modifier
                else Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Main,
                        )
                        if (down.isConsumed) return@awaitEachGesture

                        val downPos = down.position
                        var currentPos = downPos
                        var previousPos = downPos
                        val mode = latestDrawMode
                        val pathMode = latestDrawPathMode
                        val eraser = latestIsEraser
                        val sizeSnapshot = latestCanvasSize
                        val strokeW = latestStrokeWidth
                        val softness = latestBrushSoftness
                        val color = latestDrawColor
                        val lineStyle = latestDrawLineStyle

                        var workingPath = Path().apply { moveTo(downPos.x, downPos.y) }
                        var baseArrowPath = NativePath(workingPath.asAndroidPath()).asComposePath()
                        var cancelledByMultiTouch = false

                        val eraseStrokePx = strokeW.toPx(sizeSnapshot).coerceAtLeast(1f)
                        activePath = workingPath
                        activeTick++
                        onPointerPositionChanged(downPos)
                        if (eraser) {
                            onLiveErasePathChanged(workingPath, eraseStrokePx)
                        }

                        // 若为 PathEffect，在落笔瞬间后台算一次滤波图供拖拽零分配预览
                        if (!eraser && mode is DrawMode.PathEffect) {
                            effectPreviewJob?.cancel()
                            val snapshot = latestCaptureSnapshot()
                            if (snapshot != null) {
                                effectPreviewJob = scope.launch {
                                    val filtered = component.applyFilters(
                                        bitmap = snapshot,
                                        filters = transformationsForMode(mode, sizeSnapshot),
                                    )
                                    snapshot.recycle()
                                    effectPreviewBitmap?.let { if (!it.isRecycled) it.recycle() }
                                    effectPreviewBitmap = filtered
                                    activeTick++
                                }
                            }
                        }

                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            if (event.changes.count { it.pressed } >= 2 ||
                                event.changes.any { it.isConsumed }
                            ) {
                                cancelledByMultiTouch = true
                                break
                            }

                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            if (!change.pressed) {
                                currentPos = change.position
                                break
                            }

                            val pos = change.position
                            currentPos = pos
                            change.consume()
                            onPointerPositionChanged(pos)

                            val helper = PathHelper(
                                drawDownPosition = downPos,
                                currentDrawPosition = pos,
                                onPathChange = { workingPath = it },
                                strokeWidth = strokeW,
                                canvasSize = sizeSnapshot,
                                drawPathMode = pathMode,
                                isEraserOn = eraser,
                            )

                            helper.drawPath(
                                currentDrawPath = workingPath,
                                onDrawFreeArrow = {
                                    if (previousPos.isUnspecified && pos.isSpecified) {
                                        workingPath = Path().apply { moveTo(pos.x, pos.y) }
                                        baseArrowPath = NativePath(workingPath.asAndroidPath()).asComposePath()
                                        previousPos = pos
                                    } else if (previousPos.isSpecified && pos.isSpecified) {
                                        workingPath = NativePath(baseArrowPath.asAndroidPath()).asComposePath()
                                        workingPath.quadraticTo(
                                            previousPos.x,
                                            previousPos.y,
                                            (previousPos.x + pos.x) / 2f,
                                            (previousPos.y + pos.y) / 2f,
                                        )
                                        previousPos = pos
                                        baseArrowPath = NativePath(workingPath.asAndroidPath()).asComposePath()
                                        drawArrowsIfNeeded(workingPath)
                                    }
                                },
                                onBaseDraw = {
                                    if (previousPos.isSpecified && pos.isSpecified) {
                                        workingPath.quadraticTo(
                                            previousPos.x,
                                            previousPos.y,
                                            (previousPos.x + pos.x) / 2f,
                                            (previousPos.y + pos.y) / 2f,
                                        )
                                    }
                                    previousPos = pos
                                },
                            )

                            activePath = workingPath
                            activeTick++
                            if (eraser) {
                                onLiveErasePathChanged(
                                    NativePath(workingPath.asAndroidPath()).asComposePath(),
                                    eraseStrokePx,
                                )
                            }
                        }

                        onPointerPositionChanged(Offset.Unspecified)

                        if (cancelledByMultiTouch) {
                            activePath = null
                            activeTick++
                            onLiveErasePathChanged(null, 0f)
                            return@awaitEachGesture
                        }

                        // 泛洪填充在抬笔时放后台线程计算，避免阻塞 UI 线程
                        if (!eraser && pathMode is DrawPathMode.FloodFill) {
                            activePath = null
                            activeTick++
                            val snapshot = latestCaptureSnapshot()
                            if (snapshot != null) {
                                val clampedOffset = Offset(
                                    x = (currentPos.x / sizeSnapshot.width.coerceAtLeast(1) * snapshot.width)
                                        .coerceIn(0f, (snapshot.width - 1).coerceAtLeast(0).toFloat()),
                                    y = (currentPos.y / sizeSnapshot.height.coerceAtLeast(1) * snapshot.height)
                                        .coerceIn(0f, (snapshot.height - 1).coerceAtLeast(0).toFloat()),
                                )
                                scope.launch {
                                    component.setProcessingEffect(true)
                                    val filledPath = withContext(Dispatchers.Default) {
                                        snapshot.asImageBitmap().floodFill(
                                            offset = clampedOffset,
                                            tolerance = pathMode.tolerance,
                                        )
                                    }
                                    val snapshotSize = IntegerSize(snapshot.width, snapshot.height)
                                    snapshot.recycle()
                                    component.setProcessingEffect(false)
                                    if (filledPath != null) {
                                        component.addPluginStroke(
                                            UiPathPaint(
                                                path = filledPath,
                                                strokeWidth = strokeW,
                                                brushSoftness = softness,
                                                drawColor = color,
                                                isErasing = false,
                                                drawMode = mode,
                                                canvasSize = snapshotSize,
                                                drawPathMode = pathMode,
                                                drawLineStyle = lineStyle,
                                            )
                                        )
                                    }
                                }
                            }
                            return@awaitEachGesture
                        }

                        // 几何/直线模式零距离轻触不写入空白历史元素
                        val isDragShapeMode = !eraser &&
                            pathMode !is DrawPathMode.Free &&
                            pathMode !is DrawPathMode.Lasso &&
                            pathMode !is DrawPathMode.Spray &&
                            pathMode !is DrawPathMode.PointingArrow &&
                            pathMode !is DrawPathMode.DoublePointingArrow
                        if (isDragShapeMode && (currentPos - downPos).getDistance() < 1f) {
                            activePath = null
                            activeTick++
                            onLiveErasePathChanged(null, 0f)
                            effectPreviewJob?.cancel()
                            effectPreviewBitmap?.let { if (!it.isRecycled) it.recycle() }
                            effectPreviewBitmap = null
                            return@awaitEachGesture
                        }

                        val finishHelper = PathHelper(
                            drawDownPosition = downPos,
                            currentDrawPosition = currentPos,
                            onPathChange = { workingPath = it },
                            strokeWidth = strokeW,
                            canvasSize = sizeSnapshot,
                            drawPathMode = pathMode,
                            isEraserOn = eraser,
                        )
                        finishHelper.drawPath(
                            currentDrawPath = null,
                            onDrawFreeArrow = {
                                workingPath = NativePath(baseArrowPath.asAndroidPath()).asComposePath()
                                val measure = PathMeasure().apply { setPath(workingPath, false) }
                                val lastPt = measure.getPosition(measure.length)
                                if (!lastPt.isSpecified) {
                                    workingPath.moveTo(currentPos.x, currentPos.y)
                                }
                                workingPath.lineTo(currentPos.x, currentPos.y)
                                drawArrowsIfNeeded(workingPath)
                            },
                            onBaseDraw = {
                                val measure = PathMeasure().apply { setPath(workingPath, false) }
                                val lastPt = measure.getPosition(measure.length).takeOrElse { currentPos }
                                workingPath.moveTo(lastPt.x, lastPt.y)
                                if (measure.length == 0f && lastPt == currentPos) {
                                    // 避免零长度段在方头/虚线/模糊模式下被 Skia 跳过渲染
                                    workingPath.lineTo(currentPos.x + 0.1f, currentPos.y + 0.1f)
                                } else {
                                    workingPath.lineTo(currentPos.x, currentPos.y)
                                }
                            },
                        )

                        val finalCopy = NativePath(workingPath.asAndroidPath()).asComposePath()
                        component.addPluginStroke(
                            UiPathPaint(
                                path = finalCopy,
                                strokeWidth = strokeW,
                                brushSoftness = softness,
                                drawColor = color,
                                isErasing = eraser,
                                drawMode = mode,
                                canvasSize = sizeSnapshot,
                                drawPathMode = pathMode,
                                drawLineStyle = lineStyle,
                            )
                        )

                        activePath = null
                        activeTick++
                        onLiveErasePathChanged(null, 0f)
                        effectPreviewJob?.cancel()
                        effectPreviewBitmap?.let { if (!it.isRecycled) it.recycle() }
                        effectPreviewBitmap = null
                    }
                }
            )
    ) {
        if (!isEraser) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_VARIABLE")
                val tick = activeTick
                val path = activePath ?: return@Canvas
                val androidPath = path.asAndroidPath()

                drawIntoCanvas { composeCanvas ->
                    val native = composeCanvas.nativeCanvas
                    when (effectiveDrawMode) {
                        is DrawMode.PathEffect -> {
                            val shaderPaint = effectShaderPaint
                            if (shaderPaint != null) {
                                native.drawPath(androidPath, shaderPaint)
                            } else {
                                // 滤波图尚未完成前的轻量半透明占位轮廓
                                native.drawPath(androidPath, livePaint)
                            }
                        }

                        is DrawMode.SpotHeal -> {
                            native.drawPath(androidPath, livePaint)
                        }

                        is DrawMode.Text -> {
                            if (effectiveDrawMode.isRepeated) {
                                native.drawRepeatedTextOnPath(
                                    text = effectiveDrawMode.text,
                                    path = androidPath,
                                    paint = livePaint,
                                    interval = effectiveDrawMode.repeatingInterval.toPx(canvasSize),
                                )
                            } else {
                                native.drawTextOnPath(effectiveDrawMode.text, androidPath, 0f, 0f, livePaint)
                            }
                        }

                        is DrawMode.Image -> {
                            val stamp = stampBitmap
                            if (stamp != null && !stamp.isRecycled) {
                                native.drawRepeatedBitmapOnPath(
                                    bitmap = stamp,
                                    path = androidPath,
                                    paint = livePaint,
                                    interval = effectiveDrawMode.repeatingInterval.toPx(canvasSize),
                                )
                            }
                        }

                        else -> {
                            native.drawPath(androidPath, livePaint)
                        }
                    }
                }
            }
        }
    }
}

private fun buildLivePreviewPaint(
    context: android.content.Context,
    drawMode: DrawMode,
    drawColor: Color,
    strokeWidth: Pt,
    brushSoftness: Pt,
    drawPathMode: DrawPathMode,
    drawLineStyle: DrawLineStyle,
    canvasSize: IntegerSize,
): NativePaint {
    val stroke = drawPathMode.convertStrokeWidth(strokeWidth, canvasSize).coerceAtLeast(1f)
    if (drawMode is DrawMode.SpotHeal) {
        return Paint().apply {
            if (drawPathMode.isFilled) {
                style = PaintingStyle.Fill
            } else {
                style = PaintingStyle.Stroke
                this.strokeWidth = stroke
                strokeCap = if (drawPathMode.isSharpEdge) StrokeCap.Square else StrokeCap.Round
                strokeJoin = StrokeJoin.Round
            }
            color = Color.Red.copy(alpha = 0.45f)
        }.nativePaint
    }

    if (drawMode is DrawMode.PathEffect) {
        return Paint().apply {
            if (drawPathMode.isFilled) {
                style = PaintingStyle.Fill
            } else {
                style = PaintingStyle.Stroke
                this.strokeWidth = stroke
                strokeCap = if (drawPathMode.isSharpEdge) StrokeCap.Square else StrokeCap.Round
                strokeJoin = StrokeJoin.Round
            }
            color = Color.Gray.copy(alpha = 0.35f)
        }.nativePaint
    }

    return Paint().apply {
        if (drawMode !is DrawMode.Text && drawMode !is DrawMode.Image) {
            pathEffect = drawLineStyle.toCanvasPathEffect(
                canvasSize = canvasSize,
                strokeWidth = stroke,
                context = context,
            )
        }
        if (drawMode !is DrawMode.Text) {
            if (drawPathMode.isFilled) {
                style = PaintingStyle.Fill
            } else {
                style = PaintingStyle.Stroke
                this.strokeWidth = stroke
                if (drawMode is DrawMode.Highlighter || drawPathMode.isSharpEdge) {
                    strokeCap = StrokeCap.Square
                } else {
                    strokeCap = StrokeCap.Round
                    strokeJoin = StrokeJoin.Round
                }
            }
        }
        color = drawColor
        alpha = drawColor.alpha
    }.nativePaint.apply {
        if (drawMode is DrawMode.Neon) {
            this.color = Color.White.toArgb()
            val glow = brushSoftness.toPx(canvasSize).coerceAtLeast(1f)
            setShadowLayer(glow, 0f, 0f, drawColor.copy(alpha = 0.85f).toArgb())
        } else if (brushSoftness.value > 0f) {
            val blur = brushSoftness.toPx(canvasSize)
            if (blur > 0f) {
                maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            }
        }
        if (drawMode is DrawMode.Text) {
            isAntiAlias = true
            textSize = stroke
            typeface = drawMode.font.toTypeface()
        }
    }
}
