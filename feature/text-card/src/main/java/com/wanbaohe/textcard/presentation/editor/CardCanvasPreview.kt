@file:OptIn(ExperimentalFoundationApi::class)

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

package com.wanbaohe.textcard.presentation.editor

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.components.text.ColorSheet
import com.shifenmiao.common.components.text.MAX_SELECTION_SIZE_SCALE
import com.shifenmiao.common.components.text.MIN_SELECTION_SIZE_SCALE
import com.shifenmiao.common.components.text.QuickColorRow
import com.shifenmiao.common.components.text.SuppressSystemTextSelectionMenu
import com.shifenmiao.common.components.text.TextSelectionAction
import com.shifenmiao.common.components.text.TextSelectionToolbar
import com.shifenmiao.common.components.text.applySelectionStyle
import com.shifenmiao.common.components.text.copySelection
import com.shifenmiao.common.components.text.pasteAtSelection
import com.shifenmiao.common.components.text.rememberSelectionColorPickerState
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.settings.presentation.model.toUiFont
import com.t8rin.imagetoolbox.core.utils.toTypeface
import com.wanbaohe.core.ui.widget.enhanced.press
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.meshGradient
import com.wanbaohe.core.ui.widget.text.OutlineParams
import com.wanbaohe.core.ui.widget.text.OutlinedText
import com.wanbaohe.textcard.R
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.wanbaohe.textcard.domain.model.BackgroundSpec
import com.wanbaohe.textcard.domain.model.CardTextAlignment
import com.wanbaohe.textcard.domain.model.EditorialPresets
import com.wanbaohe.textcard.domain.model.LongImageMode
import com.wanbaohe.textcard.domain.model.NineSliceMiddleMode
import com.wanbaohe.textcard.domain.model.TextBlock
import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.model.TextCardRenderState
import com.wanbaohe.textcard.domain.model.TextCardRole
import com.wanbaohe.textcard.domain.model.TextCardSegment
import com.wanbaohe.textcard.domain.model.buildAnnotatedContent
import com.wanbaohe.textcard.domain.model.effectiveColorAt
import com.wanbaohe.textcard.domain.model.effectiveSizeScaleAt
import com.wanbaohe.textcard.domain.model.isDarkSurface
import com.wanbaohe.textcard.domain.model.isRangeEffectivelyBold
import com.wanbaohe.textcard.domain.model.isRangeEffectivelyItalic
import com.wanbaohe.textcard.domain.render.CardLayout
import com.wanbaohe.textcard.domain.render.MESH_RESOLUTION
import com.wanbaohe.textcard.domain.render.NineSliceGeometry
import com.wanbaohe.textcard.domain.render.toPointPairs
import com.wanbaohe.core.ui.widget.editor.EditorDrawOverlay
import com.wanbaohe.core.ui.widget.editor.EditorDrawSessionState
import com.wanbaohe.textcard.data.render.CardMarkdownBody
import com.wanbaohe.textcard.data.render.isDarkForMarkdown
import com.wanbaohe.textcard.presentation.screenLogic.CanvasTextEditSession
import com.wanbaohe.textcard.presentation.screenLogic.TextCardAnnotationEditor
import kotlin.math.roundToInt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune

@Composable
internal fun CardCanvasPreview(
    state: TextCardRenderState,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    interactive: Boolean = true,
    elevated: Boolean = interactive,
    liveDocument: TextCardDocument? = null,
    selectedRole: TextCardRole? = null,
    editingSession: CanvasTextEditSession? = null,
    editingState: TextFieldState? = null,
    annotationEditor: TextCardAnnotationEditor? = null,
    annotationEditingState: TextFieldState? = null,
    annotationDrawSession: EditorDrawSessionState? = null,
    onAnnotationEditingSync: () -> Unit = {},
    pageIndex: Int = 0,
    onSegmentTap: (TextCardSegment, Int) -> Unit = { _, _ -> },
    onSegmentEdit: (TextCardSegment, Int) -> Unit = { _, _ -> },
    onMarkdownEdit: () -> Unit = {},
    onSegmentTransform: (TextCardSegment, TextBlock) -> Unit = { _, _ -> },
    onGestureStart: () -> Unit = {},
    onGestureEnd: () -> Unit = {},
    onCanvasTap: () -> Unit = {},
    onBackgroundDrag: (Float, Float) -> Unit = { _, _ -> },
    onEditingSync: () -> Unit = {},
    onOpenStylePanel: () -> Unit = {},
    onClearSelectionStyles: () -> Unit = {},
    selectionToolbarVisible: Boolean = true,
) {
    val segments = state.segments.map { segment ->
        val source = liveDocument?.block(segment.role)
        if (source == null) segment else {
            segment.copy(
                block = segment.block.copy(
                    widthRatio = source.widthRatio,
                    widthManuallySet = source.widthManuallySet,
                    offsetX = source.offsetX,
                    offsetY = source.offsetY,
                    scale = source.scale,
                    rotation = source.rotation
                )
            )
        }
    }
    val segmentBlocks = segments.associate { it.block.id to it.block }
    val effectiveBg = liveDocument?.background ?: state.background
    val baseRenderState = state.copy(
        background = effectiveBg,
        backgroundOpacity = liveDocument?.backgroundOpacity ?: state.backgroundOpacity,
        archetype = liveDocument?.archetype ?: state.archetype,
        contentInsets = liveDocument?.effectiveContentInsets() ?: state.contentInsets,
        accentColor = EditorialPresets.accentFor(effectiveBg),
        textBlocks = state.textBlocks.map { segmentBlocks[it.id] ?: it },
        segments = segments,
        annotations = state.annotations.map { annotation ->
            liveDocument?.annotations?.firstOrNull { it.id == annotation.id } ?: annotation
        }
    )
    val needsEmptyBodySegment = liveDocument?.hasContent == false ||
        (editingSession?.role == TextCardRole.Body && editingSession.pageIndex == pageIndex &&
            state.segments.none { it.role == TextCardRole.Body })
    val emptyBodySegment = if (interactive && liveDocument != null && needsEmptyBodySegment) {
        liveDocument.emptyBodySegment()
    } else null
    val renderState = if (emptyBodySegment != null) {
        baseRenderState.copy(
            textBlocks = baseRenderState.textBlocks + emptyBodySegment.block,
            segments = baseRenderState.segments + emptyBodySegment,
        )
    } else baseRenderState
    val annotationMode = annotationEditor?.isActive == true
    val isMarkdownContinuousLongImage = renderState.contentMode ==
        com.wanbaohe.textcard.domain.model.TextCardContentMode.Markdown &&
        renderState.textBlocks.any { it.id.contains("_long_") }
    var measuredMarkdownBodyHeightPx by remember(renderState.contentMode, renderState.textBlocks) {
        mutableIntStateOf(0)
    }
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .let { base ->
                if (isMarkdownContinuousLongImage) base.fillMaxWidth()
                else base.aspectRatio(state.canvas.aspectRatio)
            }
    ) {
        val canvasWidthPx = constraints.maxWidth.toFloat()
        val estimatedHeightPx = (canvasWidthPx / state.canvas.aspectRatio).coerceAtLeast(1f)
        val canvasHeightPx = if (isMarkdownContinuousLongImage && measuredMarkdownBodyHeightPx > 0) {
            val bodyBlock = renderState.textBlocks.firstOrNull {
                it.id.startsWith(TextCardDocument.ROLE_BODY)
            }
            val bodyTopPx = bodyBlock?.let { canvasWidthPx * it.baseTopRatio }
                ?: (estimatedHeightPx * renderState.contentInsets.top)
            val bottomPadPx = (estimatedHeightPx * renderState.contentInsets.bottom)
                .coerceAtMost(estimatedHeightPx * 0.3f)
            maxOf(canvasWidthPx, bodyTopPx + measuredMarkdownBodyHeightPx + bottomPadPx)
        } else {
            if (isMarkdownContinuousLongImage) estimatedHeightPx else constraints.maxHeight.toFloat()
        }
        val cardShape = ThemeCorners(cornerRadius)
        val isStageDark = MaterialTheme.colorScheme.surface.luminance() < 0.4f
        var showCenterSnapGuide by remember { mutableStateOf(false) }
        val shadowModifier = if (elevated) {
            Modifier
                .dropShadow(cardShape) {
                    radius = if (isStageDark) 28.dp.toPx() else 26.dp.toPx()
                    offset = Offset(0f, if (isStageDark) 14.dp.toPx() else 12.dp.toPx())
                    color = if (isStageDark) Color.Black else Color(0xFF2B2218)
                    alpha = if (isStageDark) 0.42f else 0.11f
                }
                .dropShadow(cardShape) {
                    radius = if (isStageDark) 6.dp.toPx() else 5.dp.toPx()
                    offset = Offset(0f, 2.dp.toPx())
                    color = if (isStageDark) Color.Black else Color(0xFF1F1912)
                    alpha = if (isStageDark) 0.28f else 0.07f
                }
        } else {
            Modifier
        }
        val rimHighlightColor = if (isStageDark) {
            Color.White.copy(alpha = 0.11f)
        } else {
            Color.White.copy(alpha = 0.55f)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(with(density) { canvasHeightPx.toDp() })
                .then(shadowModifier)
                .clip(cardShape)
                .clipToBounds()
                .then(
                    if (elevated) Modifier.border(0.6.dp, rimHighlightColor, cardShape)
                    else Modifier
                )
                .pointerInput(interactive, annotationMode) {
                    if (interactive && annotationMode) {
                        detectTapGestures(onTap = { onCanvasTap() })
                    }
                }
        ) {
        BackgroundLayerContent(
            state = renderState,
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx,
            interactive = interactive,
            onBackgroundDrag = onBackgroundDrag,
            onGestureEnd = onGestureEnd,
            onCanvasTap = onCanvasTap,
            modifier = Modifier.fillMaxSize()
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCardArchetypeOrnaments(
                archetype = renderState.archetype,
                insets = renderState.contentInsets,
                accentColor = renderState.accentColor,
                isDark = renderState.background.isDarkSurface(),
                textBlocks = renderState.textBlocks,
            )
            if (showCenterSnapGuide) {
                val guideColor = Color(renderState.accentColor).copy(alpha = 0.55f)
                drawLine(
                    color = guideColor,
                    start = Offset(size.width / 2f, size.height * 0.06f),
                    end = Offset(size.width / 2f, size.height * 0.94f),
                    strokeWidth = 0.9.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                )
            }
        }
        renderState.textBlocks.forEach { block ->
            val segment = renderState.segments.firstOrNull { it.block.id == block.id }
            val isMarkdownBody = renderState.contentMode ==
                com.wanbaohe.textcard.domain.model.TextCardContentMode.Markdown &&
                (segment?.role == TextCardRole.Body ||
                    block.id.startsWith(TextCardDocument.ROLE_BODY))
            val isEditing = !isMarkdownBody &&
                segment != null &&
                editingSession?.block?.id == block.id &&
                editingSession.pageIndex == pageIndex &&
                editingState != null
            val placeholder = if (
                block.id == TextCardDocument.ROLE_BODY && liveDocument?.hasContent == false && !isEditing
            ) {
                stringResource(
                    if (renderState.contentMode ==
                        com.wanbaohe.textcard.domain.model.TextCardContentMode.Markdown
                    ) {
                        R.string.textcard_markdown_empty_hint
                    } else {
                        R.string.textcard_empty_text_hint
                    }
                )
            } else null
            if (block.content.isNotBlank() || isEditing || placeholder != null) {
                val extraLeftRatio = if (
                    segment?.role == TextCardRole.Body ||
                    block.id.startsWith(TextCardDocument.ROLE_BODY)
                ) {
                    renderState.archetype.bodyLeftExtraInset
                } else 0f
                CardTextElement(
                    block = block,
                    placeholder = placeholder,
                    segment = segment,
                    isMarkdownBody = isMarkdownBody,
                    isDarkBackground = renderState.background.isDarkForMarkdown(block.color),
                    isSelected = !annotationMode && interactive &&
                        segment != null && segment.role == selectedRole,
                    editingSession = editingSession.takeIf { isEditing },
                    editingState = editingState.takeIf { isEditing },
                    contentInsets = renderState.contentInsets,
                    extraLeftRatio = extraLeftRatio,
                    canvasWidthPx = canvasWidthPx,
                    canvasHeightPx = canvasHeightPx,
                    interactive = interactive && !annotationMode,
                    onSegmentTap = onSegmentTap,
                    onSegmentEdit = onSegmentEdit,
                    onMarkdownEdit = onMarkdownEdit,
                    onMarkdownHeightMeasured = { heightPx ->
                        if (isMarkdownContinuousLongImage && heightPx > 0) {
                            measuredMarkdownBodyHeightPx = heightPx
                        }
                    },
                    onSegmentTransform = onSegmentTransform,
                    onCenterSnapChange = { showCenterSnapGuide = it },
                    onGestureStart = onGestureStart,
                    onGestureEnd = {
                        showCenterSnapGuide = false
                        onGestureEnd()
                    },
                    onEditingSync = onEditingSync,
                    onOpenStylePanel = onOpenStylePanel,
                    onClearSelectionStyles = onClearSelectionStyles,
                    selectionToolbarVisible = selectionToolbarVisible
                )
            }
        }
        if (annotationEditor != null) {
            renderState.annotations.forEach { annotation ->
                this@BoxWithConstraints.CardAnnotationLayer(
                    annotation = annotation,
                    editor = annotationEditor,
                    editingState = annotationEditingState.takeIf {
                        annotationEditor.textEditId == annotation.id
                    },
                    canvasWidthPx = canvasWidthPx,
                    canvasHeightPx = canvasHeightPx,
                    interactive = interactive,
                    onEditingSync = onAnnotationEditingSync,
                    onOpenStylePanel = onOpenStylePanel,
                    onClearSelectionStyles = onClearSelectionStyles,
                    selectionToolbarVisible = selectionToolbarVisible,
                )
            }
        }
        annotationDrawSession?.let { session ->
            EditorDrawOverlay(
                session = session,
                canvasWidthPx = canvasWidthPx,
                canvasHeightPx = canvasHeightPx,
            )
        }
        }
    }
}

@Composable
private fun BackgroundLayerContent(
    state: TextCardRenderState,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    interactive: Boolean,
    onBackgroundDrag: (Float, Float) -> Unit,
    onGestureEnd: () -> Unit,
    onCanvasTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isImageBackground = state.background is BackgroundSpec.Image
    val baseFillColor = if (state.background.isDarkSurface()) {
        Color(CardLayout.PAPER_OBSIDIAN_COLOR)
    } else {
        Color(CardLayout.CARD_BASE_COLOR)
    }
    Box(
        modifier = modifier
            .background(baseFillColor)
            .then(if (interactive) Modifier.clickable(onClick = onCanvasTap) else Modifier)
            .pointerInput(interactive, isImageBackground, canvasWidthPx, canvasHeightPx) {
                if (!interactive || !isImageBackground) return@pointerInput
                detectDragGestures(
                    onDragEnd = onGestureEnd,
                    onDragCancel = onGestureEnd,
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onBackgroundDrag(
                            dragAmount.x / canvasWidthPx,
                            dragAmount.y / canvasHeightPx
                        )
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = state.backgroundOpacity.coerceIn(0f, 1f) }
        ) {
            when (val background = state.background) {
                BackgroundSpec.None -> Unit
                is BackgroundSpec.Paper -> Canvas(modifier = Modifier.fillMaxSize()) {
                    drawPaperTexture(background.kind, context)
                }
                is BackgroundSpec.Gradient -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .meshGradient(
                            points = background.toPointPairs(),
                            resolutionX = MESH_RESOLUTION,
                            resolutionY = MESH_RESOLUTION
                        )
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawFilmGrain(context, isDark = background.isDarkSurface())
                    }
                }
                is BackgroundSpec.Image -> Picture(
                    model = background.uri,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    showTransparencyChecker = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = CardLayout.BACKGROUND_IMAGE_OVERSCAN
                            scaleY = CardLayout.BACKGROUND_IMAGE_OVERSCAN
                            translationX = background.offsetX * canvasWidthPx
                            translationY = background.offsetY * canvasHeightPx
                        }
                )
                is BackgroundSpec.Stationery -> when {
                    background.usesNineSlice -> NineSliceStationeryBackground(
                        background = background,
                        modifier = Modifier.fillMaxSize(),
                    )
                    background.longImageMode == LongImageMode.Tile -> {
                        val tileHeightPx = canvasWidthPx *
                            background.nativeHeight.toFloat() / background.nativeWidth
                        val tileCount = kotlin.math.ceil(canvasHeightPx / tileHeightPx)
                            .toInt().coerceAtLeast(1)
                        Column(modifier = Modifier.fillMaxSize()) {
                            repeat(tileCount) {
                                Picture(
                                    model = background.previewModel,
                                    contentDescription = null,
                                    contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
                                    showTransparencyChecker = false,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(
                                            background.nativeWidth.toFloat() / background.nativeHeight
                                        ),
                                )
                            }
                        }
                    }
                    else -> Picture(
                        model = background.previewModel,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        showTransparencyChecker = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun NineSliceStationeryBackground(
    background: BackgroundSpec.Stationery,
    modifier: Modifier = Modifier,
) {
    val spec = background.nineSlice ?: return
    val context = LocalContext.current
    val imageBitmap by produceState<ImageBitmap?>(null, background.previewModel) {
        value = runCatching {
            val request = ImageRequest.Builder(context)
                .data(background.previewModel)
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(request)
            (result as? SuccessResult)?.image?.toBitmap()?.asImageBitmap()
        }.getOrNull()
    }
    val bitmap = imageBitmap
    if (bitmap == null) {
        Picture(
            model = background.previewModel,
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            showTransparencyChecker = false,
            modifier = modifier,
        )
        return
    }
    Canvas(modifier = modifier) {
        val layout = NineSliceGeometry.compute(
            srcWidth = bitmap.width,
            srcHeight = bitmap.height,
            dstWidth = size.width,
            dstHeight = size.height,
            spec = spec,
        ) ?: return@Canvas
        val dstW = size.width.roundToInt().coerceAtLeast(1)
        val dstH = size.height.roundToInt().coerceAtLeast(1)
        val dstTopH = layout.dstTopHeight.roundToInt()
        val dstMiddleTop = layout.dstMiddleTop.roundToInt()
        val dstMiddleBottom = layout.dstMiddleBottom.roundToInt()
        val dstBottomH = (dstH - dstMiddleBottom).coerceAtLeast(0)
        if (layout.srcTopHeight > 0 && dstTopH > 0) {
            drawImage(
                image = bitmap,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(layout.srcWidth, layout.srcTopHeight),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(dstW, dstTopH),
            )
        }
        if (layout.hasMiddle && dstMiddleBottom > dstMiddleTop) {
            val srcMiddleH = layout.srcMiddleBottom - layout.srcMiddleTop
            when (spec.middleMode) {
                NineSliceMiddleMode.Stretch -> drawImage(
                    image = bitmap,
                    srcOffset = IntOffset(0, layout.srcMiddleTop),
                    srcSize = IntSize(layout.srcWidth, srcMiddleH),
                    dstOffset = IntOffset(0, dstMiddleTop),
                    dstSize = IntSize(dstW, dstMiddleBottom - dstMiddleTop),
                )
                NineSliceMiddleMode.Tile -> {
                    val tileH = layout.middleTileHeight.roundToInt().coerceAtLeast(1)
                    clipRect(
                        left = 0f,
                        top = layout.dstMiddleTop,
                        right = size.width,
                        bottom = layout.dstMiddleBottom,
                    ) {
                        var top = dstMiddleTop
                        while (top < dstMiddleBottom) {
                            drawImage(
                                image = bitmap,
                                srcOffset = IntOffset(0, layout.srcMiddleTop),
                                srcSize = IntSize(layout.srcWidth, srcMiddleH),
                                dstOffset = IntOffset(0, top),
                                dstSize = IntSize(dstW, tileH),
                            )
                            top += tileH
                        }
                    }
                }
            }
        }
        if (layout.srcBottomTop < layout.srcHeight && dstBottomH > 0) {
            drawImage(
                image = bitmap,
                srcOffset = IntOffset(0, layout.srcBottomTop),
                srcSize = IntSize(layout.srcWidth, layout.srcHeight - layout.srcBottomTop),
                dstOffset = IntOffset(0, dstMiddleBottom),
                dstSize = IntSize(dstW, dstBottomH),
            )
        }
    }
}

@Composable
private fun CardTextElement(
    block: TextBlock,
    placeholder: String?,
    segment: TextCardSegment?,
    isMarkdownBody: Boolean = false,
    isDarkBackground: Boolean = false,
    isSelected: Boolean,
    editingSession: CanvasTextEditSession?,
    editingState: TextFieldState?,
    contentInsets: com.wanbaohe.textcard.domain.model.ContentInsets,
    extraLeftRatio: Float = 0f,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    interactive: Boolean,
    onSegmentTap: (TextCardSegment, Int) -> Unit,
    onSegmentEdit: (TextCardSegment, Int) -> Unit,
    onMarkdownEdit: () -> Unit = {},
    onMarkdownHeightMeasured: (Int) -> Unit = {},
    onSegmentTransform: (TextCardSegment, TextBlock) -> Unit,
    onCenterSnapChange: (Boolean) -> Unit = {},
    onGestureStart: () -> Unit,
    onGestureEnd: () -> Unit,
    onEditingSync: () -> Unit,
    onOpenStylePanel: () -> Unit,
    onClearSelectionStyles: () -> Unit,
    selectionToolbarVisible: Boolean,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    var localBlock by remember(block.id) { mutableStateOf(block) }
    var changing by remember(block.id) { mutableStateOf(false) }
    var wasCenterSnapped by remember(block.id) { mutableStateOf(false) }
    var boxSize by remember(block.id) { mutableStateOf(IntSize.Zero) }
    var elementCoordinates by remember(block.id) {
        mutableStateOf<LayoutCoordinates?>(null)
    }
    var textLayout by remember(block.id) { mutableStateOf<TextLayoutResult?>(null) }
    val isEditing = !isMarkdownBody && editingSession != null && editingState != null
    val currentBlock by rememberUpdatedState(localBlock)

    LaunchedEffect(block, changing) {
        if (!changing) localBlock = block
    }

    val paddingPx = (canvasWidthPx * contentInsets.left).coerceAtMost(canvasWidthPx * 0.3f) +
        canvasWidthPx * extraLeftRatio
    val leftPx = paddingPx + localBlock.offsetX * canvasWidthPx
    val topPx = canvasWidthPx * localBlock.baseTopRatio + localBlock.offsetY * canvasHeightPx
    val widthDp = with(density) { (canvasWidthPx * localBlock.widthRatio).toDp() }

    fun cursorFor(position: androidx.compose.ui.geometry.Offset): Int =
        textLayout?.getOffsetForPosition(position) ?: localBlock.content.length

    fun updateTransform(transformed: TextBlock) {
        localBlock = transformed
        segment?.let { onSegmentTransform(it, transformed) }
    }

    fun finishTransform() {
        if (!changing) return
        changing = false
        onGestureEnd()
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .width(widthDp)
            .onSizeChanged { boxSize = it }
            .onGloballyPositioned { elementCoordinates = it }
            .graphicsLayer {
                scaleX = localBlock.scale
                scaleY = localBlock.scale
                rotationZ = localBlock.rotation
            }
            .then(
                if (interactive && segment != null && !isEditing) {
                    Modifier
                        .pointerInput(block.id, isSelected, isMarkdownBody) {
                            detectTapGestures(
                                onDoubleTap = { position ->
                                    if (isMarkdownBody) {
                                        onMarkdownEdit()
                                    } else {
                                        onSegmentEdit(segment, cursorFor(position))
                                    }
                                },
                                onTap = { position ->
                                    if (isMarkdownBody) {
                                        if (isSelected || placeholder != null) {
                                            onMarkdownEdit()
                                        } else {
                                            onSegmentTap(segment, 0)
                                        }
                                    } else {
                                        onSegmentTap(segment, cursorFor(position))
                                    }
                                }
                            )
                        }
                        .pointerInput(block.id, isSelected, canvasWidthPx, canvasHeightPx) {
                            if (!isSelected) return@pointerInput
                            detectDragGestures(
                                onDragStart = {
                                    changing = true
                                    onGestureStart()
                                },
                                onDragEnd = ::finishTransform,
                                onDragCancel = ::finishTransform,
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val canvasDrag = dragAmount
                                        .rotateBy(currentBlock.rotation) * currentBlock.scale
                                    val rawOffsetX = (
                                        currentBlock.offsetX + canvasDrag.x / canvasWidthPx
                                        ).coerceIn(-1f, 1f)
                                    val snapped = kotlin.math.abs(rawOffsetX) < 0.014f
                                    if (snapped && !wasCenterSnapped) {
                                        haptics.press()
                                    }
                                    wasCenterSnapped = snapped
                                    onCenterSnapChange(snapped)
                                    updateTransform(
                                        currentBlock.copy(
                                            offsetX = if (snapped) 0f else rawOffsetX,
                                            offsetY = (
                                                currentBlock.offsetY + canvasDrag.y / canvasHeightPx
                                                ).coerceIn(-1f, 1f)
                                        )
                                    )
                                }
                            )
                        }
                } else Modifier
            )
    ) {
        if (isEditing) {
            InPlaceTextEditor(
                block = editingSession.block,
                baseSizePx = canvasWidthPx * editingSession.block.baseSizeRatio,
                state = editingState,
                onSync = onEditingSync,
                onOpenStylePanel = onOpenStylePanel,
                onClearSelectionStyles = onClearSelectionStyles,
                selectionToolbarVisible = selectionToolbarVisible,
                modifier = Modifier.fillMaxWidth()
            )
        } else if (isMarkdownBody && placeholder == null) {
            CardMarkdownBody(
                block = localBlock,
                baseSizePx = canvasWidthPx * localBlock.baseSizeRatio,
                canvasWidthPx = canvasWidthPx,
                isDarkBackground = isDarkBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { onMarkdownHeightMeasured(it.height) },
            )
        } else {
            CardText(
                block = localBlock,
                placeholder = placeholder,
                baseSizePx = canvasWidthPx * localBlock.baseSizeRatio,
                canvasWidthPx = canvasWidthPx,
                onTextLayout = { textLayout = it },
                modifier = Modifier.fillMaxWidth()
            )
        }
        EditorialSelectionBorder(
            isVisible = isSelected,
            scale = localBlock.scale,
            isDarkBackground = isDarkBackground,
            modifier = Modifier.matchParentSize(),
            cornerRadius = 6.dp,
            alphaScale = if (isEditing) 0.4f else 1f
        )
        if (isSelected && !isEditing && segment != null) {
            TextBlockTransformHandles(
                block = localBlock,
                boxSize = boxSize,
                elementCoordinates = elementCoordinates,
                canvasWidthPx = canvasWidthPx,
                canvasHeightPx = canvasHeightPx,
                onStart = {
                    changing = true
                    onGestureStart()
                },
                onChange = ::updateTransform,
                onEnd = ::finishTransform
            )
        }
    }
}

@Composable
internal fun InPlaceTextEditor(
    block: TextBlock,
    baseSizePx: Float,
    state: TextFieldState,
    onSync: () -> Unit,
    onOpenStylePanel: () -> Unit,
    onClearSelectionStyles: () -> Unit,
    selectionToolbarVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val selection = state.selection
    val hasSelection = !selection.collapsed
    // 快选色行 + 全屏取色面板:面板是 ModalSheet(decorView 图层),工具条是独立窗口,
    // 两者同时存在时窗口会盖住面板,所以取色时工具条收起、面板由工具条外面承接
    val colorPicker = rememberSelectionColorPickerState(state)

    LaunchedEffect(state) {
        colorPicker.collapseQuickColorRow()
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    SuppressSystemTextSelectionMenu {
        BasicTextField(
            state = state,
            textStyle = cardTextStyle(block, baseSizePx),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
            modifier = modifier
                .graphicsLayer { alpha = block.alpha.coerceIn(0f, 1f) }
                .focusRequester(focusRequester)
                .onGloballyPositioned { anchorBounds = it.boundsInWindow() }
        )
    }

    // 取色面板开着时工具条必须让位:它是独立窗口,会压在面板上面
    if (hasSelection && selectionToolbarVisible && !colorPicker.isSheetVisible) {
        val start = selection.min
        val end = selection.max
        val bold = block.isRangeEffectivelyBold(start, end)
        val italic = block.isRangeEffectivelyItalic(start, end)
        val currentColor = Color(block.effectiveColorAt(start, end))
        val currentSize = block.effectiveSizeScaleAt(start, end)

        val stepSize: (Boolean) -> Unit = { increase ->
            val next = (if (increase) currentSize * 1.15f else currentSize / 1.15f)
                .coerceIn(MIN_SELECTION_SIZE_SCALE, MAX_SELECTION_SIZE_SCALE)
            state.applySelectionStyle(
                style = SpanStyle(fontSize = next.em),
                onChanged = onSync
            )
        }
        val actions = listOf(
            TextSelectionAction(
                key = "bold",
                label = stringResource(R.string.textcard_bold),
                glyph = "B",
                selected = bold,
                onClick = {
                    state.applySelectionStyle(
                        style = SpanStyle(
                            fontWeight = if (bold) FontWeight.Normal else FontWeight.Bold
                        ),
                        onChanged = onSync
                    )
                }
            ),
            TextSelectionAction(
                key = "italic",
                label = stringResource(R.string.textcard_italic),
                glyph = "I",
                selected = italic,
                onClick = {
                    state.applySelectionStyle(
                        style = SpanStyle(
                            fontStyle = if (italic) FontStyle.Normal else FontStyle.Italic
                        ),
                        onChanged = onSync
                    )
                }
            ),
            TextSelectionAction(
                key = "color",
                label = stringResource(R.string.textcard_text_color),
                swatch = currentColor,
                selected = colorPicker.quickColorRowVisible,
                onClick = { colorPicker.toggleQuickColorRow() }
            ),
            TextSelectionAction(
                key = "size_down",
                label = stringResource(R.string.textcard_text_size_decrease),
                glyph = "A-",
                onClick = { stepSize(false) }
            ),
            TextSelectionAction(
                key = "size_up",
                label = stringResource(R.string.textcard_text_size_increase),
                glyph = "A+",
                onClick = { stepSize(true) }
            ),
            TextSelectionAction(
                key = "copy",
                label = stringResource(android.R.string.copy),
                icon = Icons.Rounded.ContentCopy,
                onClick = { state.copySelection(clipboard) }
            ),
            TextSelectionAction(
                key = "paste",
                label = stringResource(android.R.string.paste),
                icon = Icons.Outlined.LineContentPaste,
                onClick = { state.pasteAtSelection(clipboard, onSync) }
            ),
            TextSelectionAction(
                key = "clear",
                label = stringResource(R.string.textcard_clear_selection_style),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatClear,
                onClick = onClearSelectionStyles
            ),
            TextSelectionAction(
                key = "more",
                label = stringResource(R.string.textcard_text_settings),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTune,
                onClick = onOpenStylePanel
            )
        )

        TextSelectionToolbar(
            anchorBounds = anchorBounds,
            actions = actions,
            footer = if (colorPicker.quickColorRowVisible) {
                {
                    colorPicker.QuickColorRow(
                        value = currentColor,
                        onColorChange = { color ->
                            state.applySelectionStyle(
                                style = SpanStyle(color = color),
                                onChanged = onSync
                            )
                        },
                        allowAlpha = false
                    )
                }
            } else null
        )
    }

    // 全屏取色面板挂在工具条外面:面板显示期间工具条收起,面板才不会被独立窗口压住
    colorPicker.ColorSheet(
        onColorPicked = { color ->
            state.applySelectionStyle(
                style = SpanStyle(color = color),
                onChanged = onSync
            )
        },
        allowAlpha = false
    )
}

@Composable
internal fun CardText(
    block: TextBlock,
    placeholder: String? = null,
    baseSizePx: Float,
    canvasWidthPx: Float,
    onTextLayout: (TextLayoutResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    val outlineParams = if (block.outlineWidthRatio > 0f) {
        OutlineParams(
            color = Color(block.outlineColor),
            stroke = Stroke(
                width = block.outlineWidthRatio * canvasWidthPx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    } else null
    OutlinedText(
        text = placeholder?.let(::AnnotatedString) ?: block.buildAnnotatedContent(),
        outlineParams = outlineParams,
        style = cardTextStyle(block, baseSizePx),
        onTextLayout = onTextLayout,
        modifier = modifier.graphicsLayer {
            alpha = block.alpha.coerceIn(0f, 1f) * if (placeholder == null) 1f else 0.65f
        }
    )
}

@Composable
internal fun cardTextStyle(
    block: TextBlock,
    baseSizePx: Float,
): TextStyle {
    val density = LocalDensity.current
    val fontSize = with(density) { (baseSizePx * block.sizeScale).toSp() }
    val metrics = remember(
        block.font,
        block.isBold,
        block.isItalic,
        baseSizePx,
        block.sizeScale,
    ) {
        android.text.TextPaint().apply {
            textSize = baseSizePx * block.sizeScale
            val base = runCatching { block.font.toTypeface() }.getOrNull()
                ?: android.graphics.Typeface.DEFAULT
            val style = (if (block.isBold) android.graphics.Typeface.BOLD else 0) or
                (if (block.isItalic) android.graphics.Typeface.ITALIC else 0)
            typeface = if (style != 0) {
                android.graphics.Typeface.create(base, style)
            } else base
        }.fontMetrics
    }
    val lineHeight = with(density) {
        ((metrics.descent - metrics.ascent) * block.lineSpacingMultiplier).toSp()
    }
    return TextStyle(
        color = Color(block.color),
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = block.letterSpacingEm.em,
        fontFamily = block.font.toUiFont().fontFamily,
        fontWeight = if (block.isBold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (block.isItalic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = TextDecoration.combine(
            buildList {
                if (block.isUnderline) add(TextDecoration.Underline)
                if (block.isStrikethrough) add(TextDecoration.LineThrough)
            }
        ),
        background = if (block.backgroundColor != 0L) {
            Color(block.backgroundColor)
        } else Color.Unspecified,
        textAlign = when (block.alignment) {
            CardTextAlignment.Left -> TextAlign.Start
            CardTextAlignment.Center -> TextAlign.Center
            CardTextAlignment.Right -> TextAlign.End
            CardTextAlignment.Justify -> TextAlign.Justify
        }
    )
}

/**
 * 克制的编辑部细线选框（零 60fps 无限空转动画）：
 * 1dp 主色圆角细线 + 0.5dp 反差内描边，保证浅色宣纸与暗夜黑胶上都清晰却不抢戏。
 */
@Composable
private fun EditorialSelectionBorder(
    isVisible: Boolean,
    scale: Float,
    isDarkBackground: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 6.dp,
    alphaScale: Float = 1f,
) {
    val safeScale = scale.coerceAtLeast(0.01f)
    val alpha by animateFloatAsState(
        targetValue = if (isVisible) alphaScale else 0f,
        label = "editorialSelectionBorderAlpha",
    )
    if (alpha <= 0.01f) return
    val accent = MaterialTheme.colorScheme.onPrimaryContainer
    val contrastRing = if (isDarkBackground) Color.Black else Color.White
    Canvas(modifier = modifier) {
        val stroke = 1.1.dp.toPx() / safeScale
        val halo = 2.2.dp.toPx() / safeScale
        val corner = CornerRadius(cornerRadius.toPx() / safeScale)
        drawRoundRect(
            color = contrastRing.copy(alpha = 0.45f * alpha),
            cornerRadius = corner,
            style = Stroke(width = halo),
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.72f * alpha),
            cornerRadius = corner,
            style = Stroke(width = stroke),
        )
    }
}
