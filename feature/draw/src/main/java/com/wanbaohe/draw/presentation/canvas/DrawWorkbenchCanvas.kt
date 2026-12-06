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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.magnifier
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.ImmersiveModeState
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as ResR
import com.t8rin.imagetoolbox.core.resources.icons.Eraser
import com.t8rin.imagetoolbox.core.resources.icons.Eyedropper
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFitScreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFrontHand
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRedo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomOut
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomOutMap
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorInkInputLayer
import com.wanbaohe.core.ui.widget.editor.EditorViewportState
import com.wanbaohe.core.ui.widget.editor.VerticalDraggable
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.drawHelperGrid
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import com.wanbaohe.draw.domain.DrawBrush
import com.wanbaohe.draw.domain.DrawCanvasSource
import com.wanbaohe.draw.presentation.screenLogic.DrawComponent
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Draw 工作台核心画布区（交互与视觉语言完全对齐图片创作 EditorCanvas）：
 * - 复用 [EditorViewportState] 统一双指捏合缩放/平移 + 单指拖动模式；
 * - 增量离屏 [DrawLayerBuffer] 实现 O(1) 追加提交，避免重组重放全历史；
 * - 默认自由画笔直走共享 [EditorInkInputLayer]（androidx.ink 硬件前缓冲），
 *   扩展笔刷/形状/填充/橡皮擦无缝切到 [PluginStrokeInputLayer]（DrawScope 零分配实时预览）；
 * - 顶部居中 [CollapsibleFloatingBar]（缩放 + 网格）+ 右侧 [VerticalDraggable] 浮动工具竖栏。
 */
@Composable
internal fun DrawWorkbenchCanvas(
    component: DrawComponent,
    immersiveModeState: ImmersiveModeState,
    onOpenEyedropper: (previewSnapshot: Bitmap?) -> Unit,
    onRegisterSnapshotProvider: ((() -> Bitmap?) -> Unit),
    modifier: Modifier = Modifier,
) {
    val viewport = remember { EditorViewportState() }
    val layerBuffer = remember { DrawLayerBuffer() }
    val settingsState = LocalSettingsState.current
    val density = LocalDensity.current

    val source = component.canvasSource
    val baseImage = component.baseImageBitmap
    val elements = component.elements
    val isPanMode = component.isPanMode

    var liveErasePath by remember { mutableStateOf<Path?>(null) }
    var liveEraseStrokePx by remember { mutableFloatStateOf(0f) }
    var activeLocalPointer by remember { mutableStateOf(Offset.Unspecified) }

    DisposableEffect(layerBuffer) {
        onDispose { layerBuffer.release() }
    }

    BoxWithConstraints(
        modifier = modifier.clipToBounds()
    ) {
        val containerWidthPx = constraints.maxWidth.toFloat()
        val containerHeightPx = constraints.maxHeight.toFloat()
        val padPx = with(density) { 16.dp.roundToPx() } * 2

        val sourceWidth = source.width.coerceAtLeast(1)
        val sourceHeight = source.height.coerceAtLeast(1)
        val fitScale = min(
            (constraints.maxWidth - padPx).coerceAtLeast(1) / sourceWidth.toFloat(),
            (constraints.maxHeight - padPx).coerceAtLeast(1) / sourceHeight.toFloat(),
        )
        val fittedSize = IntSize(
            width = (sourceWidth * fitScale).roundToInt().coerceAtLeast(1),
            height = (sourceHeight * fitScale).roundToInt().coerceAtLeast(1),
        )
        val fittedSourceScale = min(
            fittedSize.width / sourceWidth.toFloat(),
            fittedSize.height / sourceHeight.toFloat(),
        ).takeIf { it > 0f } ?: 1f

        val fittedIntegerSize = remember(fittedSize) {
            IntegerSize(width = fittedSize.width, height = fittedSize.height)
        }
        val bufferSize = remember(fittedSize) {
            IntegerSize(
                width = fittedSize.width.coerceIn(1, MAX_BUFFER_SIDE),
                height = fittedSize.height.coerceIn(1, MAX_BUFFER_SIDE),
            )
        }
        val latestIsPanMode by rememberUpdatedState(isPanMode)
        val latestContainerWidthPx by rememberUpdatedState(containerWidthPx)
        val latestContainerHeightPx by rememberUpdatedState(containerHeightPx)

        SideEffect {
            viewport.configure(
                layoutSize = Size(containerWidthPx, containerHeightPx),
                contentSize = fittedSize,
                actualSizeScale = 1f / fittedSourceScale,
            )
            onRegisterSnapshotProvider {
                layerBuffer.captureCompositeSnapshot(source, baseImage)
            }
        }

        LaunchedEffect(source.width, source.height) {
            viewport.fit()
        }

        LaunchedEffect(
            elements,
            bufferSize,
            source,
            baseImage,
            component.sourceVersion,
        ) {
            layerBuffer.sync(
                component = component,
                targetSize = bufferSize,
                source = source,
                baseImage = baseImage,
                sourceVersion = component.sourceVersion,
                elements = elements,
            )
        }

        // 放大镜：仅在非缩放模式、非原生 Ink（Ink 使用独立硬件浮层）且缩放 <= 3x 时启用
        val showMagnifier = settingsState.magnifierEnabled &&
            !isPanMode &&
            !component.useNativeInk &&
            viewport.scale <= 3f
        val magnifierOffsetPx = remember(activeLocalPointer, fittedSize, containerWidthPx, containerHeightPx, viewport.scale, viewport.offset) {
            if (!activeLocalPointer.isSpecified) {
                Offset.Unspecified
            } else {
                val centerX = containerWidthPx / 2f
                val centerY = containerHeightPx / 2f
                val localFromCanvasCenter = activeLocalPointer - Offset(
                    fittedSize.width / 2f,
                    fittedSize.height / 2f,
                )
                Offset(
                    x = centerX + viewport.offset.x + localFromCanvasCenter.x * viewport.scale,
                    y = centerY + viewport.offset.y + localFromCanvasCenter.y * viewport.scale,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showMagnifier) {
                        Modifier.magnifier(
                            sourceCenter = { magnifierOffsetPx },
                            magnifierCenter = {
                                if (magnifierOffsetPx.isSpecified) {
                                    magnifierOffsetPx - Offset(0f, 100.dp.toPx())
                                } else {
                                    Offset.Unspecified
                                }
                            },
                            size = DpSize(100.dp, 100.dp),
                            cornerRadius = 50.dp,
                            elevation = 2.dp,
                        )
                    } else {
                        Modifier
                    }
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var multiTouch = false
                        var moved = false
                        var accumulatedPan = Offset.Zero
                        while (true) {
                            val initial = awaitPointerEvent(PointerEventPass.Initial)
                            if (initial.changes.count { it.pressed } >= 2) {
                                multiTouch = true
                                viewport.applyGesture(
                                    pan = initial.calculatePan(),
                                    zoom = initial.calculateZoom(),
                                    focalPoint = initial.calculateCentroid(),
                                )
                            }
                            if (multiTouch) {
                                initial.changes.forEach { it.consume() }
                            }
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val consumed = event.changes.any { it.isConsumed }
                            if (!multiTouch && !consumed && latestIsPanMode) {
                                accumulatedPan += event.calculatePan()
                                if (accumulatedPan.getDistance() > viewConfiguration.touchSlop) {
                                    moved = true
                                }
                                if (moved) {
                                    viewport.applyGesture(
                                        pan = event.calculatePan(),
                                        zoom = 1f,
                                        focalPoint = Offset(
                                            latestContainerWidthPx / 2f,
                                            latestContainerHeightPx / 2f,
                                        ),
                                    )
                                    event.changes.forEach {
                                        if (it.positionChange() != Offset.Zero) it.consume()
                                    }
                                }
                            }
                            if (event.changes.none { it.pressed }) {
                                if (!multiTouch && !moved && !consumed && latestIsPanMode && immersiveModeState.isImmersive) {
                                    immersiveModeState.exitImmersive()
                                }
                                break
                            }
                        }
                    }
                }
                .graphicsLayer {
                    scaleX = viewport.scale
                    scaleY = viewport.scale
                    translationX = viewport.offset.x
                    translationY = viewport.offset.y
                },
            contentAlignment = Alignment.Center,
        ) {
            val canvasWidthDp = with(density) { fittedSize.width.toDp() }
            val canvasHeightDp = with(density) { fittedSize.height.toDp() }
            val baseImageBitmap = remember(baseImage) { baseImage?.asImageBitmap() }

            Box(
                modifier = Modifier
                    .size(width = canvasWidthDp, height = canvasHeightDp)
                    .shadow(elevation = 4.dp, shape = ShapeDefaults.extraSmall, clip = false)
                    .clip(ShapeDefaults.extraSmall)
                    .clipToBounds()
            ) {
                // 0. 透明棋盘格底
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .transparencyChecker()
                )

                // 1. 画布底层（纯色底或底图）
                Canvas(modifier = Modifier.matchParentSize()) {
                    when (source) {
                        is DrawCanvasSource.Blank -> {
                            source.backgroundColorArgb?.let { bgArgb ->
                                drawRect(color = Color(bgArgb))
                            }
                        }

                        is DrawCanvasSource.Image -> {
                            baseImageBitmap?.let { bmp ->
                                drawImage(
                                    image = bmp,
                                    dstOffset = IntOffset.Zero,
                                    dstSize = IntSize(
                                        size.width.roundToInt().coerceAtLeast(1),
                                        size.height.roundToInt().coerceAtLeast(1),
                                    ),
                                )
                            }
                        }
                    }
                }

                // 2. 已提交增量笔迹离屏层（橡皮擦拖拽期间实时 saveLayer 预览擦除）
                val layerPaint = remember { Paint() }
                Canvas(modifier = Modifier.matchParentSize()) {
                    @Suppress("UNUSED_VARIABLE")
                    val rev = layerBuffer.revision
                    val committed = layerBuffer.displayImageBitmap ?: return@Canvas
                    val dstSize = IntSize(
                        size.width.roundToInt().coerceAtLeast(1),
                        size.height.roundToInt().coerceAtLeast(1),
                    )
                    val erasePath = liveErasePath
                    if (erasePath != null) {
                        drawContext.canvas.withSaveLayer(size.toRect(), layerPaint) {
                            drawImage(
                                image = committed,
                                dstOffset = IntOffset.Zero,
                                dstSize = dstSize,
                            )
                            drawPath(
                                path = erasePath,
                                color = Color.Transparent,
                                style = Stroke(
                                    width = liveEraseStrokePx.coerceAtLeast(1f),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                                blendMode = BlendMode.Clear,
                            )
                        }
                    } else {
                        drawImage(
                            image = committed,
                            dstOffset = IntOffset.Zero,
                            dstSize = dstSize,
                        )
                    }
                }

                // 3. 实时输入层：基础画笔走共享 androidx.ink，其余策略走可插拔 DrawScope 输入层
                if (!isPanMode) {
                    val inkBrush = component.selectedBrush as? DrawBrush.Ink
                    if (component.useNativeInk && inkBrush != null) {
                        val inkWidthPx = component.strokeWidth.toPx(fittedIntegerSize).coerceAtLeast(2f)
                        EditorInkInputLayer(
                            brushType = inkBrush.brushType,
                            colorInt = component.drawColor.toArgb(),
                            widthPx = inkWidthPx,
                            alpha = component.alpha,
                            canvasWidthPx = fittedSize.width.toFloat(),
                            canvasHeightPx = fittedSize.height.toFloat(),
                            committedBatchId = layerBuffer.committedInkBatchId,
                            onStrokesFinished = { batchId, finished ->
                                layerBuffer.markPendingInkBatch(batchId)
                                component.addInkStrokes(finished)
                            },
                            modifier = Modifier.matchParentSize(),
                        )
                    } else {
                        PluginStrokeInputLayer(
                            component = component,
                            canvasSize = fittedIntegerSize,
                            enabled = true,
                            captureSnapshot = {
                                layerBuffer.captureCompositeSnapshot(source, baseImage)
                            },
                            onLiveErasePathChanged = { path, widthPx ->
                                liveErasePath = path
                                liveEraseStrokePx = widthPx
                            },
                            onPointerPositionChanged = { pos ->
                                activeLocalPointer = pos
                            },
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }

                // 4. 辅助网格
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawHelperGrid(component.helperGridParams)
                )
            }
        }

        // 顶部居中可折叠缩放胶囊（对齐图片创作 ZoomCapsule）
        var topBarExpanded by rememberSaveable { mutableStateOf(false) }
        AnimatedVisibility(
            visible = immersiveModeState.isUiVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
        ) {
            CollapsibleFloatingBar(
                expanded = topBarExpanded,
                onExpandedChange = { topBarExpanded = it },
                expandContentDescription = stringResource(CoreR.string.draw_toolbar_expand),
                collapseContentDescription = stringResource(CoreR.string.draw_toolbar_collapse),
            ) {
                DrawZoomCapsule(
                    viewport = viewport,
                    fittedSourceScale = fittedSourceScale,
                    gridEnabled = component.helperGridParams.enabled,
                    onToggleGrid = component::toggleHelperGridQuick,
                )
            }
        }

        // 右侧可垂直拖动快捷操作条（对齐图片创作 DrawFloatingBar / ToolRail）
        AnimatedVisibility(
            visible = immersiveModeState.isUiVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp),
        ) {
            VerticalDraggable(
                containerHeightPx = containerHeightPx,
                consumeTap = true,
            ) {
                DrawQuickActionRail(
                    isEraser = component.isEraser,
                    isPanMode = component.isPanMode,
                    canUndo = component.canUndo,
                    canRedo = component.canRedo,
                    canPickColor = component.selectedBrush.capabilities.supportsColor,
                    onToggleEraser = component::toggleEraser,
                    onTogglePan = component::togglePanMode,
                    onUndo = component::undo,
                    onRedo = component::redo,
                    onOpenEyedropper = {
                        onOpenEyedropper(layerBuffer.captureCompositeSnapshot(source, baseImage))
                    },
                )
            }
        }

        // 异步重特效处理时的轻量角标指示，不弹窗打断视野
        AnimatedVisibility(
            visible = component.isProcessingEffect,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .glassBackground(
                        style = GlassStyle.Medium,
                        shape = ShapeDefaults.circle,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    )
                    .padding(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun DrawZoomCapsule(
    viewport: EditorViewportState,
    fittedSourceScale: Float,
    gridEnabled: Boolean,
    onToggleGrid: () -> Unit,
) {
    val scale = viewport.scale
    val actualScale = 1f / fittedSourceScale
    val actualAvailable = actualScale in viewport.minScale..viewport.maxScale

    Row(verticalAlignment = Alignment.CenterVertically) {
        EnhancedIconButton(
            onClick = { viewport.zoomTo(scale - ZOOM_STEP) },
            enabled = scale > viewport.minScale,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineZoomOut,
                contentDescription = stringResource(CoreR.string.draw_zoom_out),
                modifier = Modifier.size(18.dp),
            )
        }
        EnhancedIconButton(
            onClick = viewport::fit,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineFitScreen,
                contentDescription = stringResource(ResR.string.fit),
                modifier = Modifier.size(18.dp),
            )
        }
        EnhancedIconButton(
            onClick = { viewport.zoomTo(actualScale) },
            enabled = actualAvailable,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineZoomOutMap,
                contentDescription = stringResource(CoreR.string.draw_zoom_actual),
                modifier = Modifier.size(18.dp),
            )
        }
        EnhancedIconButton(
            onClick = { viewport.zoomTo(scale + ZOOM_STEP) },
            enabled = scale < viewport.maxScale,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineZoomIn,
                contentDescription = stringResource(CoreR.string.draw_zoom_in),
                modifier = Modifier.size(18.dp),
            )
        }
        Box(
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .size(width = 1.dp, height = 18.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
        EnhancedIconButton(
            onClick = onToggleGrid,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = if (gridEnabled) Icons.Outlined.LineGridOn else Icons.Outlined.LineGridOff,
                contentDescription = stringResource(ResR.string.helper_grid),
                tint = if (gridEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun DrawQuickActionRail(
    isEraser: Boolean,
    isPanMode: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    canPickColor: Boolean,
    onToggleEraser: () -> Unit,
    onTogglePan: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenEyedropper: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .glassBackground(
                style = GlassStyle.Medium,
                shape = ShapeDefaults.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .padding(horizontal = 4.dp, vertical = 8.dp),
    ) {
        RailIconButton(
            icon = Icons.Rounded.Eraser,
            contentDescription = stringResource(CoreR.string.draw_eraser_mode),
            active = isEraser,
            onClick = onToggleEraser,
        )
        RailIconButton(
            icon = Icons.Outlined.LineUndo,
            contentDescription = stringResource(ResR.string.undo),
            enabled = canUndo,
            onClick = onUndo,
        )
        RailIconButton(
            icon = Icons.Outlined.LineRedo,
            contentDescription = stringResource(ResR.string.redo),
            enabled = canRedo,
            onClick = onRedo,
        )
        RailIconButton(
            icon = Icons.Outlined.LineFrontHand,
            contentDescription = stringResource(CoreR.string.draw_pan_mode),
            active = isPanMode,
            onClick = onTogglePan,
        )
        if (canPickColor) {
            RailIconButton(
                icon = Icons.Outlined.Eyedropper,
                contentDescription = stringResource(ResR.string.pipette),
                onClick = onOpenEyedropper,
            )
        }
    }
}

@Composable
private fun RailIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(ShapeDefaults.default)
            .background(
                if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
    }
}

private const val ZOOM_STEP = 0.25f
private const val MAX_BUFFER_SIDE = 2048
