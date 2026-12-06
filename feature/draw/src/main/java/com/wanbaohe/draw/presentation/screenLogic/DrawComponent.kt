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

package com.wanbaohe.draw.presentation.screenLogic

import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.childContext
import com.shifenmiao.model.canvas.CreationCanvasSpec
import com.shifenmiao.model.editor.BrushType
import com.shifenmiao.model.editor.DrawStroke
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.core.domain.model.Pt
import com.t8rin.imagetoolbox.core.domain.model.coerceIn
import com.t8rin.imagetoolbox.core.domain.model.pt
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.saving.restoreObject
import com.t8rin.imagetoolbox.core.domain.saving.saveObject
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.t8rin.imagetoolbox.core.filters.domain.model.Filter
import com.t8rin.imagetoolbox.core.filters.presentation.widget.FilterTemplateCreationSheetComponent
import com.t8rin.imagetoolbox.core.filters.presentation.widget.addFilters.AddFiltersSheetComponent
import com.t8rin.imagetoolbox.core.settings.domain.SettingsProvider
import com.t8rin.imagetoolbox.feature.draw.domain.DrawLineStyle
import com.t8rin.imagetoolbox.feature.draw.domain.DrawMode
import com.t8rin.imagetoolbox.feature.draw.domain.DrawPathMode
import com.t8rin.imagetoolbox.feature.draw.presentation.components.UiPathPaint
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.core.ui.widget.modifier.HelperGridParams
import com.wanbaohe.draw.domain.DrawBrush
import com.wanbaohe.draw.domain.DrawCanvasSource
import com.wanbaohe.draw.domain.DrawElement
import com.wanbaohe.draw.domain.DrawHistoryStack
import com.wanbaohe.draw.domain.DrawOnBackgroundParams
import com.wanbaohe.draw.domain.DrawWorkbenchService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

/**
 * 画笔绘制（Draw）工作台核心组件：
 * - 进入即创建可用画布（带图直接加载底图，无图直接进入空白画布，无前置选择页）；
 * - 统一管理原生 androidx.ink 笔刷与可插拔策略笔刷、快照式撤销/重做历史、内存预算与导出。
 */
class DrawComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUri: Uri?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val fileController: FileController,
    private val imageCompressor: ImageCompressor<Bitmap>,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val settingsProvider: SettingsProvider,
    private val workbenchService: DrawWorkbenchService,
    dispatchersHolder: DispatchersHolder,
    addFiltersSheetComponentFactory: AddFiltersSheetComponent.Factory,
    filterTemplateCreationSheetComponentFactory: FilterTemplateCreationSheetComponent.Factory,
) : BaseComponent(dispatchersHolder, componentContext) {

    val addFiltersSheetComponent: AddFiltersSheetComponent = addFiltersSheetComponentFactory(
        componentContext = componentContext.childContext(key = "addFiltersDraw")
    )

    val filterTemplateCreationSheetComponent: FilterTemplateCreationSheetComponent =
        filterTemplateCreationSheetComponentFactory(
            componentContext = componentContext.childContext(
                key = "filterTemplateCreationSheetComponentDraw"
            )
        )

    private val history = DrawHistoryStack()

    private val _canvasSource: MutableState<DrawCanvasSource> = mutableStateOf(
        DrawCanvasSource.Blank(
            width = CreationCanvasSpec.PORTRAIT.width,
            height = CreationCanvasSpec.PORTRAIT.height,
            backgroundColorArgb = Color.White.toArgb(),
        )
    )
    val canvasSource: DrawCanvasSource by _canvasSource

    private val _baseImageBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val baseImageBitmap: Bitmap? by _baseImageBitmap

    private val _sourceVersion = mutableLongStateOf(1L)
    val sourceVersion: Long by _sourceVersion

    private val _elements: MutableState<List<DrawElement>> = mutableStateOf(emptyList())
    val elements: List<DrawElement> by _elements

    private val _canUndo: MutableState<Boolean> = mutableStateOf(false)
    val canUndo: Boolean by _canUndo

    private val _canRedo: MutableState<Boolean> = mutableStateOf(false)
    val canRedo: Boolean by _canRedo

    val canClear: Boolean get() = elements.isNotEmpty()

    private fun syncHistoryFlags() {
        _elements.value = history.current
        _canUndo.value = history.canUndo
        _canRedo.value = history.canRedo
    }

    private val _selectedBrush: MutableState<DrawBrush> =
        mutableStateOf(DrawBrush.Ink(BrushType.Pen))
    val selectedBrush: DrawBrush by _selectedBrush

    private val _drawColor: MutableState<Color> = mutableStateOf(Color.Black)
    val drawColor: Color by _drawColor

    private val _strokeWidth: MutableState<Pt> = mutableStateOf(16.pt)
    val strokeWidth: Pt by _strokeWidth

    private val _alpha = mutableFloatStateOf(1f)
    val alpha: Float by _alpha

    private val _brushSoftness: MutableState<Pt> = mutableStateOf(0.pt)
    val brushSoftness: Pt by _brushSoftness

    private val _isEraser: MutableState<Boolean> = mutableStateOf(false)
    val isEraser: Boolean by _isEraser

    private val _isPanMode: MutableState<Boolean> = mutableStateOf(false)
    val isPanMode: Boolean by _isPanMode

    private val _drawPathMode: MutableState<DrawPathMode> = mutableStateOf(DrawPathMode.Free)
    val drawPathMode: DrawPathMode by _drawPathMode

    private val _drawLineStyle: MutableState<DrawLineStyle> = mutableStateOf(DrawLineStyle.None)
    val drawLineStyle: DrawLineStyle by _drawLineStyle

    private val _helperGridParams: MutableState<HelperGridParams> =
        mutableStateOf(HelperGridParams())
    val helperGridParams: HelperGridParams by _helperGridParams

    private val _workspaceDarkBg: MutableState<Boolean> = mutableStateOf(false)
    val workspaceDarkBg: Boolean by _workspaceDarkBg

    private val _colorPickerBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val colorPickerBitmap: Bitmap? by _colorPickerBitmap

    private val _isProcessingEffect: MutableState<Boolean> = mutableStateOf(false)
    val isProcessingEffect: Boolean by _isProcessingEffect

    private val _imageFormat: MutableState<ImageFormat> = mutableStateOf(ImageFormat.Default)
    val imageFormat: ImageFormat by _imageFormat

    private val _quality: MutableState<Quality> = mutableStateOf(Quality.Base())
    val quality: Quality by _quality

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving: Boolean by _isSaving

    private val _saveExif: MutableState<Boolean> = mutableStateOf(false)
    val saveExif: Boolean by _saveExif

    val maxWorkingPixels: Long get() = workbenchService.maxWorkingPixels
    val maxRenderSide: Int get() = workbenchService.maxRenderSide

    /** 当前是否直走共享 androidx.ink 硬件低延迟管线 */
    val useNativeInk: Boolean
        get() = selectedBrush.shouldUseNativeInk(
            isEraser = isEraser,
            pathMode = drawPathMode,
            lineStyle = drawLineStyle,
            softnessPt = brushSoftness.value,
        )

    private var savingJob: Job? by smartJob { _isSaving.update { false } }
    private var loadingJob: Job? by smartJob { _isImageLoading.update { false } }
    private var gridSaveJob: Job? by smartJob()
    private var userModifiedCanvas = false

    init {
        componentScope.launch {
            val settingsState = settingsProvider.getSettingsState()
            _strokeWidth.update { settingsState.defaultDrawLineWidth.pt }
            _drawColor.update { Color(settingsState.defaultDrawColor.colorInt) }
            _drawPathMode.update { DrawPathMode.fromOrdinal(settingsState.defaultDrawPathMode) }
        }
        componentScope.launch {
            val params = fileController.restoreObject<HelperGridParams>() ?: HelperGridParams()
            _helperGridParams.update { params }
        }
        if (initialUri != null) {
            importImage(
                uri = initialUri,
                keepStrokes = false,
                onFailure = AppToastHost::showFailureToast,
            )
        } else {
            componentScope.launch {
                val saved = fileController.restoreObject<DrawOnBackgroundParams>()
                if (saved != null && !userModifiedCanvas && elements.isEmpty()) {
                    val safeSize = workbenchService.clampToBudget(
                        width = saved.width.coerceAtLeast(MIN_CANVAS_SIDE),
                        height = saved.height.coerceAtLeast(MIN_CANVAS_SIDE),
                    )
                    val bgArgb = saved.color.takeIf { it != 0 }
                    _canvasSource.value = DrawCanvasSource.Blank(
                        width = safeSize.width,
                        height = safeSize.height,
                        backgroundColorArgb = bgArgb,
                    )
                    if (bgArgb == null) {
                        _imageFormat.value = ImageFormat.Png.Lossless
                    }
                    _sourceVersion.longValue++
                }
            }
        }
    }

    fun canRenderSize(width: Int, height: Int): Boolean =
        width >= MIN_CANVAS_SIDE && height >= MIN_CANVAS_SIDE &&
            workbenchService.canRender(width, height)

    fun selectBrush(brush: DrawBrush) {
        val previous = selectedBrush
        _selectedBrush.value = brush
        _isEraser.value = false
        _isPanMode.value = false

        // 切换笔刷时按笔刷特性同步合理默认值
        when (brush) {
            is DrawBrush.Ink -> {
                if (brush.brushType == BrushType.Marker &&
                    (previous !is DrawBrush.Ink || previous.brushType != BrushType.Marker)
                ) {
                    _alpha.floatValue = DEFAULT_HIGHLIGHTER_ALPHA
                } else if (brush.brushType != BrushType.Marker &&
                    previous is DrawBrush.Ink && previous.brushType == BrushType.Marker
                ) {
                    _alpha.floatValue = 1f
                }
                if (previous is DrawBrush.Plugin && previous.mode is DrawMode.Neon) {
                    _brushSoftness.value = 0.pt
                }
                if (!brush.capabilities.supportsSoftness) {
                    _brushSoftness.value = 0.pt
                }
                _strokeWidth.value = strokeWidth.coerceIn(2.pt, 100.pt)
            }

            is DrawBrush.Plugin -> {
                when (brush.mode) {
                    is DrawMode.Neon -> {
                        if (brushSoftness.value <= 0f) _brushSoftness.value = 35.pt
                    }

                    is DrawMode.Image -> {
                        _strokeWidth.value = strokeWidth.coerceIn(10.pt, 120.pt)
                        if (drawPathMode !in allowedPathModesFor(brush, drawLineStyle)) {
                            _drawPathMode.value = DrawPathMode.Free
                        }
                    }

                    is DrawMode.Text -> {
                        if (drawPathMode !in allowedPathModesFor(brush, drawLineStyle)) {
                            _drawPathMode.value = DrawPathMode.Free
                        }
                    }

                    is DrawMode.PathEffect, is DrawMode.SpotHeal -> {
                        if (drawLineStyle !is DrawLineStyle.None) {
                            _drawLineStyle.value = DrawLineStyle.None
                        }
                    }

                    else -> Unit
                }
                if (!brush.capabilities.supportsSoftness ||
                    (brush.mode !is DrawMode.Neon &&
                        previous is DrawBrush.Plugin && previous.mode is DrawMode.Neon)
                ) {
                    _brushSoftness.value = 0.pt
                }
            }
        }
    }

    fun updatePluginMode(mode: DrawMode) {
        selectBrush(DrawBrush.Plugin(mode))
    }

    fun updateDrawColor(color: Color) {
        _drawColor.value = color
        _isEraser.value = false
        _isPanMode.value = false
    }

    fun updateStrokeWidth(width: Pt) {
        val range = if (isEraser) 2f..100f else selectedBrush.capabilities.strokeWidthRange
        _strokeWidth.value = width.coerceIn(range.start.pt, range.endInclusive.pt)
    }

    fun updateAlpha(value: Float) {
        _alpha.floatValue = value.coerceIn(0.05f, 1f)
    }

    fun updateBrushSoftness(softness: Pt) {
        _brushSoftness.value = softness.coerceIn(0.pt, 100.pt)
    }

    fun toggleEraser() {
        val next = !isEraser
        _isEraser.value = next
        if (next) _isPanMode.value = false
    }

    fun setEraser(enabled: Boolean) {
        _isEraser.value = enabled
        if (enabled) _isPanMode.value = false
    }

    fun togglePanMode() {
        _isPanMode.value = !isPanMode
    }

    fun updateDrawPathMode(mode: DrawPathMode) {
        _drawPathMode.value = mode
        _isEraser.value = false
        _isPanMode.value = false
    }

    fun updateDrawLineStyle(style: DrawLineStyle) {
        _drawLineStyle.value = style
        _isEraser.value = false
        _isPanMode.value = false
        if (style !is DrawLineStyle.None) {
            val current = selectedBrush
            if (current is DrawBrush.Plugin && !current.capabilities.supportsLineStyle) {
                _selectedBrush.value = DrawBrush.Ink(BrushType.Pen)
            }
            val allowedPaths = allowedPathModesFor(selectedBrush, style)
            if (drawPathMode !in allowedPaths) {
                _drawPathMode.value = DrawPathMode.Free
            }
        }
    }

    fun addInkStrokes(strokes: List<DrawStroke>) {
        if (strokes.isEmpty()) return
        userModifiedCanvas = true
        val newElements = strokes.map { DrawElement.Ink(stroke = it) }
        history.appendAll(newElements)
        syncHistoryFlags()
        registerChanges()
    }

    fun addPluginStroke(pathPaint: UiPathPaint) {
        userModifiedCanvas = true
        val strategyId = if (pathPaint.isErasing) {
            DrawBrush.ID_ERASER
        } else {
            DrawBrush.strategyIdForMode(pathPaint.drawMode)
        }
        val element = DrawElement.Plugin(
            strategyId = strategyId,
            pathPaint = pathPaint,
        )
        history.append(element)
        syncHistoryFlags()
        registerChanges()
    }

    fun undo() {
        if (!history.canUndo) return
        history.undo()
        syncHistoryFlags()
        if (elements.isEmpty() && !userModifiedCanvas) {
            registerChangesCleared()
        } else {
            registerChanges()
        }
    }

    fun redo() {
        if (!history.canRedo) return
        history.redo()
        syncHistoryFlags()
        registerChanges()
    }

    fun clearDrawing() {
        if (!history.canClear) return
        history.clear()
        syncHistoryFlags()
        registerChanges()
    }

    fun importImage(
        uri: Uri,
        keepStrokes: Boolean,
        onFailure: (Throwable) -> Unit = AppToastHost::showFailureToast,
    ) {
        loadingJob = componentScope.launch {
            _isImageLoading.value = true
            workbenchService.loadBaseImage(uri)
                .onSuccess { loaded ->
                    userModifiedCanvas = true
                    _baseImageBitmap.value = loaded.previewBitmap
                    _canvasSource.value = DrawCanvasSource.Image(
                        uri = loaded.uri,
                        width = loaded.originalWidth,
                        height = loaded.originalHeight,
                    )
                    _imageFormat.value = loaded.imageFormat
                    if (!keepStrokes) {
                        history.reset()
                        syncHistoryFlags()
                        registerChangesCleared()
                    } else if (elements.isNotEmpty()) {
                        registerChanges()
                    }
                    _sourceVersion.longValue++
                }
                .onFailure { error ->
                    onFailure(error)
                }
            _isImageLoading.value = false
        }
    }

    fun applyBlankCanvas(
        width: Int,
        height: Int,
        backgroundColorArgb: Int?,
        keepStrokes: Boolean = true,
    ): Boolean {
        if (!canRenderSize(width, height)) return false
        userModifiedCanvas = true
        _baseImageBitmap.value = null
        _canvasSource.value = DrawCanvasSource.Blank(
            width = width,
            height = height,
            backgroundColorArgb = backgroundColorArgb,
        )
        if (backgroundColorArgb == null && !imageFormat.canAlpha) {
            _imageFormat.value = ImageFormat.Png.Lossless
        }
        if (!keepStrokes) {
            history.reset()
            syncHistoryFlags()
            registerChangesCleared()
        } else if (elements.isNotEmpty()) {
            registerChanges()
        }
        _sourceVersion.longValue++
        persistBackgroundParams(width, height, backgroundColorArgb ?: 0)
        return true
    }

    fun updateBackgroundColor(backgroundColorArgb: Int?) {
        val current = canvasSource
        userModifiedCanvas = true
        _baseImageBitmap.value = null
        val targetSize = if (workbenchService.canRender(current.width, current.height)) {
            IntegerSize(current.width, current.height)
        } else {
            workbenchService.clampToBudget(current.width, current.height)
        }
        _canvasSource.value = DrawCanvasSource.Blank(
            width = targetSize.width,
            height = targetSize.height,
            backgroundColorArgb = backgroundColorArgb,
        )
        if (backgroundColorArgb == null && !imageFormat.canAlpha) {
            _imageFormat.value = ImageFormat.Png.Lossless
        }
        _sourceVersion.longValue++
        registerChanges()
        persistBackgroundParams(targetSize.width, targetSize.height, backgroundColorArgb ?: 0)
    }

    private fun persistBackgroundParams(width: Int, height: Int, colorArgb: Int) {
        componentScope.launch {
            fileController.saveObject(
                DrawOnBackgroundParams(
                    width = width,
                    height = height,
                    color = colorArgb,
                )
            )
        }
    }

    fun setProcessingEffect(processing: Boolean) {
        _isProcessingEffect.value = processing
    }

    fun setColorPickerPreview(bitmap: Bitmap?) {
        _colorPickerBitmap.value = bitmap
    }

    fun clearColorPickerPreview() {
        _colorPickerBitmap.value = null
    }

    fun toggleWorkspaceDarkBg() {
        _workspaceDarkBg.value = !workspaceDarkBg
    }

    fun updateHelperGridParams(params: HelperGridParams) {
        _helperGridParams.value = params
        gridSaveJob = componentScope.launch {
            delay(200)
            fileController.saveObject(params)
        }
    }

    fun toggleHelperGridQuick() {
        updateHelperGridParams(helperGridParams.copy(enabled = !helperGridParams.enabled))
    }

    fun setImageFormat(format: ImageFormat) {
        _imageFormat.value = format
        _quality.value = quality.coerceIn(format)
    }

    fun setQuality(nextQuality: Quality) {
        _quality.value = nextQuality.coerceIn(imageFormat)
    }

    fun setSaveExif(keep: Boolean) {
        _saveExif.value = keep
    }

    suspend fun renderElementToCanvas(
        element: DrawElement,
        targetCanvas: Canvas,
        canvasSize: IntegerSize,
        compositeSnapshot: () -> Bitmap,
    ) = workbenchService.renderElement(
        element = element,
        targetCanvas = targetCanvas,
        canvasSize = canvasSize,
        compositeSnapshot = compositeSnapshot,
    )

    suspend fun applyFilters(
        bitmap: Bitmap,
        filters: List<Filter<*>>,
    ): Bitmap? = workbenchService.applyFilters(bitmap, filters)

    fun saveBitmap(
        oneTimeSaveLocationUri: String?,
        onComplete: (SaveResult) -> Unit,
    ) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            val sourceUriString = (canvasSource as? DrawCanvasSource.Image)?.uri?.toString().orEmpty()
            workbenchService.renderExportBitmap(canvasSource, elements)
                .onSuccess { exported ->
                    val info = ImageInfo(
                        originalUri = sourceUriString,
                        imageFormat = imageFormat,
                        quality = quality,
                        width = exported.width,
                        height = exported.height,
                    )
                    val result = fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = info,
                            originalUri = sourceUriString,
                            sequenceNumber = null,
                            data = imageCompressor.compressAndTransform(
                                image = exported,
                                imageInfo = info,
                            ),
                        ),
                        keepOriginalMetadata = saveExif && canvasSource is DrawCanvasSource.Image,
                        oneTimeSaveLocationUri = oneTimeSaveLocationUri,
                    ).onSuccess(::registerSave)
                    onComplete(result)
                }
                .onFailure(AppToastHost::showFailureToast)
            _isSaving.value = false
        }
    }

    fun shareBitmap(onComplete: () -> Unit) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            val sourceUriString = (canvasSource as? DrawCanvasSource.Image)?.uri?.toString().orEmpty()
            workbenchService.renderExportBitmap(canvasSource, elements)
                .onSuccess { exported ->
                    shareProvider.shareImage(
                        image = exported,
                        imageInfo = ImageInfo(
                            originalUri = sourceUriString,
                            imageFormat = imageFormat,
                            quality = quality,
                            width = exported.width,
                            height = exported.height,
                        ),
                        onComplete = onComplete,
                    )
                }
                .onFailure(AppToastHost::showFailureToast)
            _isSaving.value = false
        }
    }

    fun cacheCurrentImage(onComplete: (Uri) -> Unit) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            val sourceUriString = (canvasSource as? DrawCanvasSource.Image)?.uri?.toString().orEmpty()
            workbenchService.renderExportBitmap(canvasSource, elements)
                .onSuccess { exported ->
                    shareProvider.cacheImage(
                        image = exported,
                        imageInfo = ImageInfo(
                            originalUri = sourceUriString,
                            imageFormat = imageFormat,
                            quality = quality,
                            width = exported.width,
                            height = exported.height,
                        ),
                    )?.let { uri -> onComplete(uri.toUri()) }
                }
                .onFailure(AppToastHost::showFailureToast)
            _isSaving.value = false
        }
    }

    fun cancelSaving() {
        savingJob?.cancel()
        savingJob = null
        _isSaving.value = false
    }

    companion object {
        const val MIN_CANVAS_SIDE = 16
        private const val DEFAULT_HIGHLIGHTER_ALPHA = 0.4f

        fun allowedPathModesFor(
            brush: DrawBrush,
            lineStyle: DrawLineStyle,
        ): List<DrawPathMode> {
            val outlinedModes = listOf(
                DrawPathMode.OutlinedRect(),
                DrawPathMode.OutlinedOval,
                DrawPathMode.OutlinedTriangle,
                DrawPathMode.OutlinedPolygon(),
                DrawPathMode.OutlinedStar(),
            )
            val isTextOrImage = brush is DrawBrush.Plugin &&
                (brush.mode is DrawMode.Text || brush.mode is DrawMode.Image)
            if (isTextOrImage) {
                return listOf(DrawPathMode.Free, DrawPathMode.Line) + outlinedModes
            }
            return when (lineStyle) {
                DrawLineStyle.None -> DrawPathMode.entries
                !is DrawLineStyle.Stamped<*> -> listOf(
                    DrawPathMode.Free,
                    DrawPathMode.Line,
                    DrawPathMode.LinePointingArrow(),
                    DrawPathMode.PointingArrow(),
                    DrawPathMode.DoublePointingArrow(),
                    DrawPathMode.DoubleLinePointingArrow(),
                ) + outlinedModes

                else -> listOf(DrawPathMode.Free, DrawPathMode.Line) + outlinedModes
            }
        }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUri: Uri?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): DrawComponent
    }
}

private val ImageFormat.canAlpha: Boolean
    get() = this !is ImageFormat.Jpg && this !is ImageFormat.Jpeg && this !is ImageFormat.Bmp
