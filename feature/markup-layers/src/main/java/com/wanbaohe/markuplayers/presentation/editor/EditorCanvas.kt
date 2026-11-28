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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.markuplayers.presentation.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons as MaterialIcons
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.ImmersiveModeState
import com.t8rin.imagetoolbox.core.filters.presentation.model.UiFilter
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRedo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomOut
import com.wanbaohe.core.ui.widget.editor.BoxResizeConfig
import com.wanbaohe.core.ui.widget.editor.EditorViewportState
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.domain.model.MarkupLayer
import com.wanbaohe.markuplayers.domain.model.NormalizedRect
import com.wanbaohe.markuplayers.presentation.components.EditBox
import com.wanbaohe.markuplayers.presentation.components.LayersFloatingPanel
import com.wanbaohe.markuplayers.presentation.draw.DrawFloatingBar
import com.wanbaohe.markuplayers.presentation.draw.DrawOverlay
import com.wanbaohe.markuplayers.presentation.draw.DrawSessionState
import com.wanbaohe.markuplayers.presentation.render.InPlaceTextLayerEditor
import com.wanbaohe.markuplayers.presentation.render.LayerPreviewRenderers
import com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent
import com.wanbaohe.markuplayers.presentation.screenLogic.controllers.partitionVisibleLayersAroundBase
import com.wanbaohe.markuplayers.presentation.tools.EditorTool
import com.wanbaohe.markuplayers.presentation.tools.EditorTools
import com.wanbaohe.markuplayers.presentation.tools.adjust.toColorMatrixValues
import com.wanbaohe.markuplayers.presentation.tools.ai.AiRectSelectOverlay
import com.wanbaohe.markuplayers.presentation.tools.filter.FilterPanel
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.min
import kotlin.math.roundToInt

/** 一组图层的实时渲染(按 z 序):背景上下两段各调用一次,与导出侧逐图层烘焙一致 */
@Composable
private fun BoxScope.EditorLayerStack(
    component: MarkupLayersComponent,
    layers: List<MarkupLayer>,
    drawMode: Boolean,
    aiRectSelect: Boolean,
    immersiveModeState: ImmersiveModeState,
    canvasScale: Float,
    selectionToolbarVisible: Boolean,
    onOpenTextStyle: () -> Unit,
    onEditTextLayer: (String) -> Unit,
    onSnapGuideUpdate: (SmartSnapResult?) -> Unit = {},
) {
    if (layers.isEmpty()) return
    BoxWithConstraints(
        modifier = Modifier.matchParentSize()
    ) {
        val layerCanvasWidth = constraints.maxWidth.toFloat()
        val layerCanvasHeight = constraints.maxHeight.toFloat()
        layers.forEach { layer ->
            key(layer.id) {
                val textType = layer.type as? LayerType.Text
                val onEditRequest = textType?.let { { onEditTextLayer(layer.id) } }
                val isTextEditing = layer.id == component.editSessionLayerId &&
                    component.editSessionInPlace
                EditBox(
                    transform = layer.transform,
                    isSelected = layer.id in component.selectedLayerIds &&
                        !drawMode && !aiRectSelect && !immersiveModeState.isImmersive,
                    showHandles = component.selectedLayerId == layer.id && !isTextEditing,
                    onSelect = { component.selectLayer(layer.id) },
                    onEditRequest = onEditRequest,
                    onDelete = if (!drawMode && !aiRectSelect && !isTextEditing) {
                        { component.removeLayer(layer.id) }
                    } else null,
                    onTransformStart = {
                        component.beginLayerTransformChange()
                        onSnapGuideUpdate(null)
                    },
                    onTransformChange = {
                        val snapped = computeSmartSnap(layer.id, it, component.layers)
                        onSnapGuideUpdate(snapped)
                        component.updateLayerTransformTransient(layer.id, snapped.transform)
                    },
                    onTransformEnd = {
                        val snapped = computeSmartSnap(layer.id, it, component.layers)
                        component.updateLayerTransformTransient(layer.id, snapped.transform)
                        onSnapGuideUpdate(null)
                        component.endLayerTransformChange()
                    },
                    canvasScale = canvasScale,
                    gesturesEnabled = !drawMode && !aiRectSelect &&
                        !immersiveModeState.isImmersive && !isTextEditing,
                    tapSelectable = !drawMode && !aiRectSelect && layer.type !is LayerType.Draw,
                    resizeConfig = textType?.takeIf {
                        !drawMode && !aiRectSelect && component.selectedLayerId == layer.id
                    }?.let {
                        BoxResizeConfig(
                            minWidthPx = layerCanvasWidth * 0.1f,
                            maxWidthPx = layerCanvasWidth,
                            minHeightPx = 1f,
                            maxHeightPx = layerCanvasHeight * 2f,
                            onResize = { newW, newH, newLeft, newTop ->
                                component.updateTextWidthRatioTransient(
                                    layer.id,
                                    newW / layerCanvasWidth
                                )
                                component.updateLayerTransformTransient(
                                    layer.id,
                                    layer.transform.copy(
                                        centerX = ((newLeft + newW / 2) / layerCanvasWidth)
                                            .coerceIn(0f, 1f),
                                        centerY = ((newTop + newH / 2) / layerCanvasHeight)
                                            .coerceIn(0f, 1f)
                                    )
                                )
                            },
                            onGestureStart = {
                                component.beginLayerTransformChange()
                            }
                        )
                    }
                ) {
                    val layerColorFilter = remember(layer.adjustments) {
                        if (layer.adjustments.isNeutral) null
                        else ColorFilter.colorMatrix(
                            ColorMatrix(layer.adjustments.toColorMatrixValues())
                        )
                    }
                    Box(
                        modifier = Modifier.then(
                            if (layerColorFilter != null) {
                                Modifier.graphicsLayer {
                                    compositingStrategy = CompositingStrategy.Offscreen
                                    colorFilter = layerColorFilter
                                }
                            } else Modifier
                        )
                    ) {
                        if (isTextEditing && textType != null) {
                            InPlaceTextLayerEditor(
                                type = textType,
                                canvasWidthPx = layerCanvasWidth,
                                onTextChange = { value, spans ->
                                    component.updateLayerInEditSession(layer.id) { current ->
                                        (current.type as? LayerType.Text)
                                            ?.let {
                                                current.copy(
                                                    type = it.copy(
                                                        text = value,
                                                        styleSpans = spans
                                                    )
                                                )
                                            }
                                            ?: current
                                    }
                                },
                                onCommit = {
                                    component.commitLayerEditSession()
                                    component.setActiveTool(null)
                                },
                                selectionToolbarVisible = selectionToolbarVisible,
                                onOpenStylePanel = onOpenTextStyle,
                                onContentWidthChanged = { deltaWidthPx ->
                                    component.shiftTextLayerAnchor(
                                        id = layer.id,
                                        deltaWidthPx = deltaWidthPx,
                                        canvasWidthPx = layerCanvasWidth
                                    )
                                }
                            )
                        } else {
                            LayerPreviewRenderers.Content(
                                layer = layer,
                                canvasWidthPx = layerCanvasWidth,
                                canvasHeightPx = layerCanvasHeight,
                                filteredBitmap = component.layerFilteredBitmap(layer)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditorCanvas(
    component: MarkupLayersComponent,
    immersiveModeState: ImmersiveModeState,
    drawSession: DrawSessionState?,
    sideBarVisible: Boolean,
    layersPanelVisible: Boolean,
    filterPanelVisible: Boolean,
    aiRectSelect: Boolean,
    aiRect: NormalizedRect,
    onAiRectChange: (NormalizedRect) -> Unit,
    onEditTextLayer: (String) -> Unit,
    onToolClick: (EditorTool) -> Unit,
    onOpenBrushSettings: () -> Unit,
    onAddImageLayer: () -> Unit,
    onExpandLayers: () -> Unit,
    onOpenFullFilterCatalog: () -> Unit,
    onOpenEffects: () -> Unit,
    onOpenMask: () -> Unit,
    onReplaceImageLayer: () -> Unit,
    onOpenTextStyle: () -> Unit,
    onRequestRasterize: (layerId: String, filter: UiFilter<*>) -> Unit,
    onReopenTextStyle: () -> Unit = {},
    textStyleSheetVisible: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val viewport = remember { EditorViewportState() }
    val drawMode = drawSession != null
    val localAiTarget = aiRectSelect && component.selectedLayer != null
    val canvasBitmap = if (localAiTarget) component.maskTargetBitmap else component.bitmap
    val canPanSingle = drawSession == null || drawSession.isPanMode
    val haptic = LocalHapticFeedback.current
    var activeSnapGuides by remember { mutableStateOf<SmartSnapResult?>(null) }
    var lastGuideSignature by remember { mutableStateOf("") }
    var compareSplitFraction by rememberSaveable { mutableFloatStateOf(0.5f) }
    val updateSnapGuides: (SmartSnapResult?) -> Unit = { snap ->
        activeSnapGuides = snap
        val sig = snap?.takeIf { it.hasActiveGuides }?.guideSignature.orEmpty()
        if (sig.isNotEmpty() && sig != lastGuideSignature) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastGuideSignature = sig
    }

    BoxWithConstraints(
        modifier = modifier.clipToBounds()
    ) {
        val containerHeightPx = constraints.maxHeight.toFloat()
        val containerWidthPx = constraints.maxWidth.toFloat()
        val density = LocalDensity.current
        val paddingPx = with(density) { 16.dp.roundToPx() } * 2
        val fittedSize = canvasBitmap?.let {
            val fit = min(
                (constraints.maxWidth - paddingPx).coerceAtLeast(1) / it.width.toFloat(),
                (constraints.maxHeight - paddingPx).coerceAtLeast(1) / it.height.toFloat()
            )
            IntSize(
                (it.width * fit).toInt().coerceAtLeast(1),
                (it.height * fit).toInt().coerceAtLeast(1)
            )
        } ?: IntSize.Zero
        val sourceSize = if (localAiTarget) {
            canvasBitmap?.let { IntSize(it.width, it.height) }
        } else component.sourceSize ?: canvasBitmap?.let { IntSize(it.width, it.height) }
        val fittedSourceScale = sourceSize?.let {
            min(fittedSize.width / it.width.toFloat(), fittedSize.height / it.height.toFloat())
        }?.takeIf { it > 0f } ?: 1f
        SideEffect {
            viewport.configure(
                layoutSize = Size(containerWidthPx, containerHeightPx),
                contentSize = fittedSize,
                actualSizeScale = 1f / fittedSourceScale
            )
        }
        LaunchedEffect(sourceSize, localAiTarget) { viewport.fit() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(aiRectSelect, canPanSingle, containerWidthPx, containerHeightPx) {
                    if (aiRectSelect) return@pointerInput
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
                                    focalPoint = initial.calculateCentroid()
                                )
                            }
                            if (multiTouch) initial.changes.forEach { it.consume() }
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val consumed = event.changes.any { it.isConsumed }
                            if (!multiTouch && !consumed && canPanSingle) {
                                accumulatedPan += event.calculatePan()
                                if (accumulatedPan.getDistance() > viewConfiguration.touchSlop) {
                                    moved = true
                                }
                                if (moved) {
                                    viewport.applyGesture(
                                        pan = event.calculatePan(),
                                        zoom = 1f,
                                        focalPoint = Offset(containerWidthPx / 2f, containerHeightPx / 2f)
                                    )
                                    event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
                                }
                            }
                            if (event.changes.none { it.pressed }) {
                                if (!multiTouch && !moved && !consumed && !drawMode && !component.isComparing) {
                                    if (immersiveModeState.isImmersive) immersiveModeState.exitImmersive()
                                    else component.selectLayer(null)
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
            contentAlignment = Alignment.Center
        ) {
            val bitmap = canvasBitmap
            if (bitmap != null) {
                val splitComparing = component.isComparing && component.originalPreviewBitmap != null && !localAiTarget
                val display = when {
                    localAiTarget -> bitmap
                    splitComparing -> component.filterPreviewBitmap ?: bitmap
                    else -> component.displayBitmap ?: bitmap
                }
                val imageBitmap = remember(display) { display.asImageBitmap() }
                val baseAdjustments = component.targetAdjustments.takeIf { component.selectedLayer == null } ?: component.baseAdjustments
                val baseColorFilter = remember(baseAdjustments, localAiTarget) {
                    if (baseAdjustments.isNeutral || localAiTarget) null
                    else ColorFilter.colorMatrix(ColorMatrix(baseAdjustments.toColorMatrixValues()))
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val fitScale = min(
                        constraints.maxWidth / bitmap.width.toFloat(),
                        constraints.maxHeight / bitmap.height.toFloat()
                    )
                    val canvasSize = IntSize(
                        width = (bitmap.width * fitScale).toInt().coerceAtLeast(1),
                        height = (bitmap.height * fitScale).toInt().coerceAtLeast(1)
                    )
                    val canvasWidthPx = canvasSize.width.toFloat()
                    val canvasHeightPx = canvasSize.height.toFloat()
                    val localDensity = LocalDensity.current

                    Box(
                        modifier = Modifier
                            .size(
                                width = with(localDensity) { canvasSize.width.toDp() },
                                height = with(localDensity) { canvasSize.height.toDp() }
                            )
                            .clipToBounds()
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .transparencyChecker()
                        )
                        val liveLayers = component.layers
                        val showLiveLayers = liveLayers.isNotEmpty() && !localAiTarget
                        val (belowBaseLayers, aboveBaseLayers) = partitionVisibleLayersAroundBase(
                            layers = liveLayers,
                            baseOrder = component.baseOrder,
                        )
                        if (showLiveLayers && belowBaseLayers.isNotEmpty()) {
                            EditorLayerStack(
                                component = component,
                                layers = belowBaseLayers,
                                drawMode = drawMode || splitComparing,
                                aiRectSelect = aiRectSelect,
                                immersiveModeState = immersiveModeState,
                                canvasScale = viewport.scale,
                                selectionToolbarVisible = !textStyleSheetVisible,
                                onOpenTextStyle = onReopenTextStyle,
                                onEditTextLayer = onEditTextLayer,
                                onSnapGuideUpdate = updateSnapGuides
                            )
                        }
                        val baseFilter = baseColorFilter
                        if (component.baseVisible || localAiTarget) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .drawBehind {
                                        val minScale = min(viewport.scale, 1f).coerceAtLeast(0.05f)
                                        val pad = (2f / minScale).roundToInt().coerceIn(2, 16)
                                        drawImage(
                                            image = imageBitmap,
                                            dstOffset = IntOffset(-pad, -pad),
                                            dstSize = IntSize(
                                                size.width.roundToInt() + pad * 2,
                                                size.height.roundToInt() + pad * 2
                                            ),
                                            colorFilter = baseFilter,
                                        )
                                    }
                            )
                        }
                        if (showLiveLayers && aboveBaseLayers.isNotEmpty()) {
                            EditorLayerStack(
                                component = component,
                                layers = aboveBaseLayers,
                                drawMode = drawMode || splitComparing,
                                aiRectSelect = aiRectSelect,
                                immersiveModeState = immersiveModeState,
                                canvasScale = viewport.scale,
                                selectionToolbarVisible = !textStyleSheetVisible,
                                onOpenTextStyle = onReopenTextStyle,
                                onEditTextLayer = onEditTextLayer,
                                onSnapGuideUpdate = updateSnapGuides
                            )
                        }
                        if (!splitComparing && !drawMode && !aiRectSelect) {
                            SmartGuidesOverlay(
                                snap = activeSnapGuides,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        if (drawSession != null && !component.isComparing) {
                            DrawOverlay(
                                session = drawSession,
                                canvasWidthPx = canvasWidthPx,
                                canvasHeightPx = canvasHeightPx
                            )
                        }
                        if (splitComparing) {
                            component.originalPreviewBitmap?.let { original ->
                                SplitCompareOverlay(
                                    originalBitmap = original,
                                    splitFraction = compareSplitFraction,
                                    onSplitChange = { compareSplitFraction = it },
                                    canvasWidthPx = canvasWidthPx,
                                    canvasHeightPx = canvasHeightPx,
                                    modifier = Modifier.matchParentSize()
                                )
                            }
                        }
                        if (aiRectSelect) {
                            AiRectSelectOverlay(
                                rect = aiRect,
                                onRectChange = onAiRectChange,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }
                }
            }
        }

        if (!drawMode && !aiRectSelect && immersiveModeState.isUiVisible) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
            ) {
                ZoomCapsule(
                    viewport = viewport,
                    fittedSourceScale = fittedSourceScale,
                    component = component
                )
                Spacer(Modifier.width(4.dp))
                CompareButton(component = component)
                if (component.editSessionLayerId != null && !textStyleSheetVisible) {
                    Spacer(Modifier.width(4.dp))
                    EnhancedIconButton(onClick = onReopenTextStyle) {
                        Icon(
                            imageVector = Icons.Outlined.LineText,
                            contentDescription = stringResource(R.string.markup_edit_text),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (drawSession != null) {
            DrawFloatingBar(
                session = drawSession,
                onOpenSettings = onOpenBrushSettings,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp)
            )
        }

        val selectedForQuickBar = component.selectedLayer
        val showQuickLayerBar = immersiveModeState.isUiVisible && !drawMode && !aiRectSelect &&
            !filterPanelVisible && !component.isComparing &&
            component.editSessionLayerId == null && selectedForQuickBar != null
        AnimatedVisibility(
            visible = showQuickLayerBar,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            selectedForQuickBar?.let { layer ->
                SelectedLayerActionBar(
                    layer = layer,
                    onEditText = { onEditTextLayer(layer.id) },
                    onOpenTextStyle = onOpenTextStyle,
                    onReplaceImage = onReplaceImageLayer,
                    onOpenMask = onOpenMask,
                    onCenterAlign = {
                        component.alignLayer(layer.id, horizontal = true, position = 0.5f)
                        component.alignLayer(layer.id, horizontal = false, position = 0.5f)
                    },
                    onFlipHorizontal = { component.flipLayer(layer.id, horizontal = true) },
                    onDuplicate = { component.duplicateLayer(layer.id) },
                    onToggleLock = { component.toggleLayerLocked(layer.id) },
                    onDelete = { component.removeLayer(layer.id) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = immersiveModeState.isUiVisible && !drawMode && filterPanelVisible && !component.isComparing,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            FilterPanel(
                component = component,
                onOpenFullCatalog = onOpenFullFilterCatalog,
                onOpenEffects = onOpenEffects,
                onRequestRasterize = onRequestRasterize,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        AnimatedVisibility(
            visible = immersiveModeState.isUiVisible && !drawMode && sideBarVisible && !component.isComparing,
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            VerticalDraggable(containerHeightPx = containerHeightPx) {
                EditorSideBar(
                    component = component,
                    onToolClick = onToolClick,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = immersiveModeState.isUiVisible && !drawMode && layersPanelVisible && !component.isComparing,
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            VerticalDraggable(
                containerHeightPx = containerHeightPx,
                consumeTap = true
            ) {
                LayersFloatingPanel(
                    component = component,
                    onAddText = {
                        component.beginTextEditSession()
                        component.setActiveTool(EditorTools.ID_TEXT)
                    },
                    onAddSticker = { EditorTools.byId(EditorTools.ID_STICKER)?.let(onToolClick) },
                    onAddImage = onAddImageLayer,
                    onExpand = onExpandLayers,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun VerticalDraggable(
    containerHeightPx: Float,
    modifier: Modifier = Modifier,
    consumeTap: Boolean = false,
    content: @Composable () -> Unit,
) {
    var offsetY by remember { mutableFloatStateOf(0f) }
    var contentHeightPx by remember { mutableIntStateOf(0) }
    Box(
        modifier = modifier
            .onSizeChanged { contentHeightPx = it.height }
            .offset { IntOffset(x = 0, y = offsetY.roundToInt()) }
            .pointerInput(consumeTap) {
                if (consumeTap) detectTapGestures { }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val limit = ((containerHeightPx - contentHeightPx) / 2f).coerceAtLeast(0f)
                    offsetY = (offsetY + dragAmount.y).coerceIn(-limit, limit)
                }
            }
    ) {
        content()
    }
}

@Composable
private fun ZoomCapsule(
    viewport: EditorViewportState,
    fittedSourceScale: Float,
    component: MarkupLayersComponent,
    modifier: Modifier = Modifier,
) {
    val scale = viewport.scale
    val actualScale = 1f / fittedSourceScale
    val actualAvailable = actualScale in viewport.minScale..viewport.maxScale
    val actualDescription = stringResource(
        if (actualAvailable) R.string.studio_zoom_actual_description
        else R.string.studio_zoom_actual_unavailable
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .glassBackground(
                style = GlassStyle.None,
                shape = ShapeDefaults.circle,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            )
            .padding(horizontal = 2.dp)
    ) {
        EnhancedIconButton(
            onClick = { viewport.zoomTo(scale - ZOOM_STEP) },
            enabled = scale > viewport.minScale,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LineZoomOut,
                contentDescription = stringResource(R.string.markup_zoom_out),
                modifier = Modifier.size(18.dp)
            )
        }
        EnhancedIconButton(
            onClick = viewport::fit,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = MaterialIcons.Outlined.FitScreen,
                contentDescription = stringResource(R.string.studio_zoom_fit_description),
                modifier = Modifier.size(18.dp)
            )
        }
        EnhancedIconButton(
            onClick = { viewport.zoomTo(actualScale) },
            enabled = actualAvailable,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = MaterialIcons.Outlined.ZoomOutMap,
                contentDescription = actualDescription,
                modifier = Modifier.size(18.dp)
            )
        }
        EnhancedIconButton(
            onClick = { viewport.zoomTo(scale + ZOOM_STEP) },
            enabled = scale < viewport.maxScale,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LineZoomIn,
                contentDescription = stringResource(R.string.markup_zoom_in),
                modifier = Modifier.size(18.dp)
            )
        }
        Box(
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .size(width = 1.dp, height = 18.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
        EnhancedIconButton(
            onClick = component::undo,
            enabled = component.canUndo,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LineUndo,
                contentDescription = stringResource(R.string.markup_undo),
                modifier = Modifier.size(18.dp)
            )
        }
        EnhancedIconButton(
            onClick = component::redo,
            enabled = component.canRedo,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LineRedo,
                contentDescription = stringResource(R.string.markup_redo),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CompareButton(component: MarkupLayersComponent) {
    val enabled = component.originalPreviewBitmap != null
    val description = stringResource(R.string.studio_compare)
    val previewState = stringResource(
        if (component.isComparing) R.string.studio_compare_original else R.string.studio_compare_edited
    )
    DisposableEffect(component) {
        onDispose { component.setComparing(false) }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .glassBackground(
                style = GlassStyle.None,
                shape = ShapeDefaults.circle,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            )
            .semantics {
                contentDescription = description
                stateDescription = previewState
                if (enabled) onClick {
                    component.setComparing(!component.isComparing)
                    true
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        val wasComparing = component.isComparing
                        component.setComparing(true)
                        val quickTap = withTimeoutOrNull(
                            viewConfiguration.longPressTimeoutMillis
                        ) { tryAwaitRelease() } != null
                        if (quickTap) {
                            if (wasComparing) component.setComparing(false)
                        } else {
                            tryAwaitRelease()
                            component.setComparing(false)
                        }
                    }
                )
            }
    ) {
        Icon(
            imageVector = Icons.Outlined.LineCompare,
            contentDescription = null,
            tint = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                component.isComparing -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(20.dp)
        )
    }
}

private const val ZOOM_STEP = 0.5f
