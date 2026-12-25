/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.gradientmaker.presentation.screenLogic

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.util.lerp
import androidx.core.net.toUri
import coil3.transform.Transformation
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.interfaces.logging.ImageSaveLogger
import com.t8rin.imagetoolbox.core.data.utils.toCoil
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportMetadataPolicy
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.saving.model.onSuccess
import com.t8rin.imagetoolbox.core.domain.transformation.GenericTransformation
import com.t8rin.imagetoolbox.core.domain.utils.ListUtils.leftFrom
import com.t8rin.imagetoolbox.core.domain.utils.ListUtils.rightFrom
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.utils.appContext
import com.t8rin.logger.makeLog
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.ImageUtils.safeAspectRatio
import com.wanbaohe.core.ui.utils.helper.SaveSuccessNotifier
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.gradientmaker.domain.GradientMaker
import com.wanbaohe.gradientmaker.domain.GradientType
import com.wanbaohe.gradientmaker.presentation.components.GradientPreset
import com.wanbaohe.gradientmaker.presentation.components.UiGradientState
import com.wanbaohe.gradientmaker.presentation.components.UiMeshGradientState
import com.wanbaohe.gradientmaker.presentation.components.generateMesh
import com.wanbaohe.gradientmaker.presentation.components.generateRandomPalette
import com.wanbaohe.gradientmaker.presentation.components.linearGradientEndpoints
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlin.math.roundToInt
import kotlin.random.Random

class GradientMakerComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUris: List<Uri>?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val fileController: FileController,
    private val imageCompressor: ImageCompressor<Bitmap>,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val imageGetter: ImageGetter<Bitmap>,
    private val gradientMaker: GradientMaker<Bitmap, ShaderBrush, Size, Color, TileMode, Offset>,
    private val imageSaveLogger: ImageSaveLogger,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    init {
        debounce {
            if (!initialUris.isNullOrEmpty()) {
                setUris(initialUris)
                _gradientAlpha.update { 0.5f }
            }
        }
    }

    private val _isMeshMode: MutableState<Boolean> = mutableStateOf(false)
    val isMeshMode: Boolean by _isMeshMode

    private val _showMeshHandles: MutableState<Boolean> = mutableStateOf(true)
    val showMeshHandles: Boolean by _showMeshHandles

    private val _selectedMeshNode: MutableState<Pair<Int, Int>> = mutableStateOf(0 to 0)
    val selectedMeshNode: Pair<Int, Int> by _selectedMeshNode

    private val _selectedColorStopIndex: MutableState<Int> = mutableIntStateOf(0)
    val selectedColorStopIndex: Int by _selectedColorStopIndex

    private val _showOriginal: MutableState<Boolean> = mutableStateOf(false)
    val showOriginal: Boolean by _showOriginal

    private var _gradientState = UiGradientState()
    val gradientState: UiGradientState get() = _gradientState

    private var _meshGradientState = UiMeshGradientState()
    val meshGradientState: UiMeshGradientState get() = _meshGradientState

    val meshResolutionX: Int get() = meshGradientState.resolutionX
    val meshResolutionY: Int get() = meshGradientState.resolutionY
    val meshPoints: List<List<Pair<Offset, Color>>> get() = meshGradientState.points

    val brush: ShaderBrush? get() = gradientState.brush
    val gradientType: GradientType get() = gradientState.gradientType
    val colorStops: List<Pair<Float, Color>> get() = gradientState.colorStops
    val tileMode: TileMode get() = gradientState.tileMode
    val angle: Float get() = gradientState.linearGradientAngle
    val centerFriction: Offset get() = gradientState.centerFriction
    val radiusFriction: Float get() = gradientState.radiusFriction

    private var _gradientAlpha: MutableState<Float> = mutableFloatStateOf(1f)
    val gradientAlpha: Float by _gradientAlpha

    private val _keepExif = mutableStateOf(false)
    val keepExif: Boolean by _keepExif

    private val _selectedUri = mutableStateOf(Uri.EMPTY)
    val selectedUri: Uri by _selectedUri

    private val _uris = mutableStateOf(emptyList<Uri>())
    val uris: List<Uri> by _uris

    val hasOverlayImage: Boolean get() = uris.isNotEmpty() && selectedUri != Uri.EMPTY

    private val _imageAspectRatio: MutableState<Float> = mutableFloatStateOf(1f)
    val imageAspectRatio: Float by _imageAspectRatio

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving: Boolean by _isSaving

    private val _imageFormat = mutableStateOf<ImageFormat>(ImageFormat.Png.Lossless)
    val imageFormat: ImageFormat by _imageFormat

    private val _exportQuality = mutableIntStateOf(100)
    val exportQuality: Int by _exportQuality

    private val _gradientSize: MutableState<IntegerSize> = mutableStateOf(IntegerSize(1080, 1080))
    val gradientSize: IntegerSize by _gradientSize

    private val _done: MutableState<Int> = mutableIntStateOf(0)
    val done: Int by _done

    private val _left: MutableState<Int> = mutableIntStateOf(-1)
    val left: Int by _left

    private var savingJob: Job? by smartJob {
        _isSaving.update { false }
    }

    val selectedMeshColor: Color
        get() {
            val (r, c) = selectedMeshNode
            return meshGradientState.points.getOrNull(r)?.getOrNull(c)?.second ?: Color.White
        }

    suspend fun createGradientBitmap(
        data: Any,
        integerSize: IntegerSize = gradientSize,
        useBitmapOriginalSizeIfAvailable: Boolean = false
    ): Bitmap? {
        return if (!hasOverlayImage) {
            if (isMeshMode) {
                gradientMaker.createMeshGradient(
                    integerSize = integerSize,
                    gradientState = meshGradientState
                )
            } else {
                gradientMaker.createGradient(
                    integerSize = integerSize,
                    gradientState = gradientState
                )
            }
        } else {
            imageGetter.getImage(
                data = data,
                originalSize = useBitmapOriginalSizeIfAvailable
            )?.let {
                if (isMeshMode) {
                    gradientMaker.createMeshGradient(
                        src = it,
                        gradientState = meshGradientState,
                        gradientAlpha = gradientAlpha
                    )
                } else {
                    gradientMaker.createGradient(
                        src = it,
                        gradientState = gradientState,
                        gradientAlpha = gradientAlpha
                    )
                }
            }
        }
    }

    fun setMeshMode(mesh: Boolean) {
        if (_isMeshMode.value == mesh) return
        _isMeshMode.value = mesh
        if (mesh) {
            ensureValidSelectedMeshNode()
        }
        registerChanges()
    }

    fun toggleMeshHandles() {
        _showMeshHandles.update { !it }
    }

    fun setShowMeshHandles(show: Boolean) {
        _showMeshHandles.value = show
    }

    fun selectMeshNode(row: Int, col: Int) {
        val rowCount = meshGradientState.points.size
        val colCount = meshGradientState.points.getOrNull(row)?.size ?: 0
        if (row in 0 until rowCount && col in 0 until colCount) {
            _selectedMeshNode.value = row to col
        }
    }

    fun updateMeshNodePosition(row: Int, col: Int, newOffset: Offset) {
        meshGradientState.updatePointPosition(row, col, newOffset)
        registerChanges()
    }

    fun updateSelectedMeshNodeColor(color: Color) {
        val (r, c) = selectedMeshNode
        meshGradientState.updatePointColor(r, c, color)
        registerChanges()
    }

    fun setMeshGridSize(size: Int) {
        val clamped = size.coerceIn(2, 6)
        if (clamped == meshGradientState.gridSize) return
        setResolution(lerp(4f, 16f, 2f / clamped))
        val existingPalette = meshGradientState.points.flatten().map { it.second }
        meshGradientState.points.apply {
            clear()
            addAll(generateMesh(size = clamped, palette = existingPalette.ifEmpty { null }))
        }
        ensureValidSelectedMeshNode()
        registerChanges()
    }

    fun resetMeshGrid() {
        meshGradientState.resetPositions()
        registerChanges()
    }

    fun randomizeMeshNodes() {
        meshGradientState.randomizePositions()
        registerChanges()
    }

    fun randomizePalette() {
        if (isMeshMode) {
            val size = meshGradientState.gridSize.coerceIn(2, 6)
            val palette = generateRandomPalette(size * size)
            meshGradientState.points.apply {
                clear()
                addAll(generateMesh(size = size, palette = palette))
            }
            ensureValidSelectedMeshNode()
        } else {
            val count = colorStops.size.coerceIn(2, 4)
            val palette = generateRandomPalette(count)
            gradientState.colorStops.apply {
                clear()
                palette.forEachIndexed { index, color ->
                    val stop = if (count == 1) 0f else index / (count - 1f)
                    add(stop to color)
                }
            }
            gradientState.linearGradientAngle = (Random.nextInt(0, 24) * 15).toFloat()
            _selectedColorStopIndex.value = 0
        }
        registerChanges()
    }

    internal fun applyGradientPreset(preset: GradientPreset) {
        gradientState.colorStops.apply {
            clear()
            val last = (preset.colors.size - 1).coerceAtLeast(1)
            preset.colors.forEachIndexed { index, color ->
                add((index.toFloat() / last) to color)
            }
        }
        gradientState.linearGradientAngle = preset.angle
        _selectedColorStopIndex.value = 0
        registerChanges()
    }

    internal fun applyMeshPreset(preset: GradientPreset) {
        val size = meshGradientState.gridSize.coerceIn(2, 6)
        meshGradientState.points.apply {
            clear()
            addAll(generateMesh(size = size, palette = preset.colors))
        }
        ensureValidSelectedMeshNode()
        registerChanges()
    }

    private fun ensureValidSelectedMeshNode() {
        val rows = meshGradientState.points.size
        val cols = meshGradientState.points.firstOrNull()?.size ?: 0
        val (r, c) = selectedMeshNode
        if (r !in 0 until rows || c !in 0 until cols) {
            _selectedMeshNode.value = 0 to 0
        }
    }

    fun selectColorStop(index: Int) {
        if (index in colorStops.indices) {
            _selectedColorStopIndex.value = index
        }
    }

    fun insertColorStop(position: Float, color: Color): Int {
        val clamped = position.coerceIn(0.01f, 0.99f)
        val list = gradientState.colorStops
        var insertAt = list.indexOfFirst { it.first > clamped }
        if (insertAt < 0) insertAt = list.size
        val safePos = if (list.any { kotlin.math.abs(it.first - clamped) < 0.004f }) {
            (clamped + 0.012f).coerceIn(0.01f, 0.99f)
        } else clamped
        list.add(insertAt, safePos to color)
        _selectedColorStopIndex.value = insertAt
        registerChanges()
        return insertAt
    }

    fun addColorStopInLargestGap(): Int {
        val sorted = colorStops.sortedBy { it.first }
        if (sorted.size < 2) return -1
        var bestStart = 0f
        var bestEnd = 1f
        for (i in 0 until sorted.lastIndex) {
            if (sorted[i + 1].first - sorted[i].first > bestEnd - bestStart) {
                bestStart = sorted[i].first
                bestEnd = sorted[i + 1].first
            }
        }
        val pos = if (bestEnd > bestStart) (bestStart + bestEnd) / 2f else 0.5f
        val sample = sampleColorAtFraction(pos)
        return insertColorStop(pos, sample)
    }

    fun sampleColorAtFraction(fraction: Float): Color {
        val t = fraction.coerceIn(0f, 1f)
        val s = if (gradientState.size.width > 1f && gradientState.size.height > 1f) {
            gradientState.size
        } else Size(540f, 540f)
        val point = when (gradientType) {
            GradientType.Linear -> {
                val (start, end) = linearGradientEndpoints(s, angle)
                Offset(start.x + (end.x - start.x) * t, start.y + (end.y - start.y) * t)
            }
            GradientType.Radial -> {
                val c = Offset(s.width * centerFriction.x, s.height * centerFriction.y)
                val r = s.width.coerceAtLeast(s.height) / 2f * radiusFriction
                Offset(c.x + r * t, c.y)
            }
            GradientType.Sweep -> {
                val c = Offset(s.width * centerFriction.x, s.height * centerFriction.y)
                val theta = (t * 2.0 * kotlin.math.PI).toFloat()
                val r = minOf(s.width, s.height) * 0.22f
                Offset(c.x + r * kotlin.math.cos(theta), c.y + r * kotlin.math.sin(theta))
            }
        }
        return sampleColorAtPoint(point)
    }

    fun sampleColorAtPoint(point: Offset): Color {
        val s = gradientState.size
        val fallback = colorStops.firstOrNull()?.second ?: Color.Gray
        if (s.width < 2f || s.height < 2f) return fallback
        val shader = gradientState.getBrush(s)?.createShader(s) ?: return fallback
        return runCatching {
            val px = point.x.coerceIn(0.5f, s.width - 1f)
            val py = point.y.coerceIn(0.5f, s.height - 1f)
            val bmp = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            val androidCanvas = android.graphics.Canvas(bmp)
            androidCanvas.translate(-px, -py)
            val paint = android.graphics.Paint().apply {
                this.shader = shader
                isAntiAlias = false
            }
            androidCanvas.drawRect(px - 1f, py - 1f, px + 1f, py + 1f, paint)
            Color(bmp.getPixel(0, 0)).also { bmp.recycle() }
        }.getOrDefault(fallback)
    }

    fun resetTransform() {
        gradientState.linearGradientAngle = 45f
        gradientState.centerFriction = Offset(0.5f, 0.5f)
        gradientState.radiusFriction = 0.5f
        registerChanges()
    }

    fun saveBitmaps(
        oneTimeSaveLocationUri: String?,
        onStandaloneGradientSaveResult: (SaveResult) -> Unit,
        onResult: (List<SaveResult>) -> Unit
    ) {
        savingJob = componentScope.launch {
            _left.value = -1
            _isSaving.value = true
            val quality = Quality.Base(exportQuality)
            if (!hasOverlayImage) {
                createGradientBitmap(
                    data = Unit,
                    useBitmapOriginalSizeIfAvailable = true
                )?.let { localBitmap ->
                    val imageInfo = ImageInfo(
                        imageFormat = imageFormat,
                        quality = quality,
                        width = localBitmap.width,
                        height = localBitmap.height
                    )
                    val saveResult = fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = imageInfo,
                            originalUri = "Gradient",
                            sequenceNumber = null,
                            data = imageCompressor.compressAndTransform(
                                image = localBitmap,
                                imageInfo = imageInfo
                            )
                        ),
                        keepOriginalMetadata = false,
                        oneTimeSaveLocationUri = oneTimeSaveLocationUri
                    ).onSuccess {
                        registerSave()
                    }
                    onStandaloneGradientSaveResult(saveResult)
                }
            } else {
                val results = mutableListOf<SaveResult>()
                _done.value = 0
                _left.value = uris.size
                uris.forEach { uri ->
                    createGradientBitmap(
                        data = uri,
                        useBitmapOriginalSizeIfAvailable = true
                    )?.let { localBitmap ->
                        val imageInfo = ImageInfo(
                            imageFormat = imageFormat,
                            quality = quality,
                            width = localBitmap.width,
                            height = localBitmap.height,
                            originalUri = uri.toString()
                        )
                        results.add(
                            fileController.save(
                                saveTarget = ImageSaveTarget(
                                    imageInfo = imageInfo,
                                    originalUri = uri.toString(),
                                    sequenceNumber = _done.value + 1,
                                    data = imageCompressor.compressAndTransform(
                                        image = localBitmap,
                                        imageInfo = imageInfo
                                    )
                                ),
                                keepOriginalMetadata = keepExif,
                                oneTimeSaveLocationUri = oneTimeSaveLocationUri
                            )
                        )
                    } ?: results.add(
                        SaveResult.Error.Exception(Throwable())
                    )
                    _done.value += 1
                }
                val successes = results.filterIsInstance<SaveResult.Success>()
                if (successes.isNotEmpty()) {
                    registerSave()
                    if (successes.size > 1) {
                        recordBatchSaveLog(successes)
                    }
                }
                onResult(results)
            }
            _isSaving.value = false
        }
    }

    private fun recordBatchSaveLog(successes: List<SaveResult.Success>) {
        val first = successes.first()
        componentScope.launch {
            runCatching {
                val fileName = first.fileName.orEmpty()
                val savingPath = first.savingPath.orEmpty()
                val fileUri = first.fileUri.orEmpty()
                val description = SaveSuccessNotifier.successMessage(
                    fileName = "${successes.size} ${appContext.getString(CoreRes.string.gradient_maker)}",
                    savingPath = savingPath,
                )
                imageSaveLogger.recordImageSave(
                    screenId = Screen.GradientMaker().id.toString(),
                    screenName = appContext.getString(CoreRes.string.gradient_maker),
                    description = description,
                    fileUri = fileUri,
                    fileName = fileName,
                    savePath = savingPath,
                )
            }.onFailure { it.makeLog("GradientMakerSaveLog") }
        }
    }

    fun shareBitmaps(onComplete: () -> Unit) {
        savingJob = componentScope.launch {
            _left.value = -1
            _isSaving.value = true
            val quality = Quality.Base(exportQuality)
            if (!hasOverlayImage) {
                createGradientBitmap(
                    data = Unit,
                    useBitmapOriginalSizeIfAvailable = true
                )?.let {
                    shareProvider.shareImage(
                        image = it,
                        imageInfo = ImageInfo(
                            imageFormat = imageFormat,
                            quality = quality,
                            width = it.width,
                            height = it.height
                        ),
                        onComplete = onComplete
                    )
                }
            } else {
                _done.value = 0
                _left.value = uris.size
                shareProvider.shareImages(
                    uris.map { it.toString() },
                    imageLoader = { uri ->
                        createGradientBitmap(
                            data = uri,
                            useBitmapOriginalSizeIfAvailable = true
                        )?.let {
                            it to ImageInfo(
                                width = it.width,
                                height = it.height,
                                imageFormat = imageFormat,
                                quality = quality
                            )
                        }
                    },
                    onProgressChange = {
                        if (it == -1) {
                            onComplete()
                            _isSaving.value = false
                            _done.value = 0
                        } else {
                            _done.value = it
                        }
                    }
                )
            }
            _isSaving.value = false
            _left.value = -1
        }
    }

    fun cancelSaving() {
        savingJob = null
        _isSaving.value = false
        _left.value = -1
    }

    fun updateHeight(value: Int) {
        _gradientSize.update { it.copy(height = value.coerceIn(0, 8192)) }
        registerChanges()
    }

    fun updateWidth(value: Int) {
        _gradientSize.update { it.copy(width = value.coerceIn(0, 8192)) }
        registerChanges()
    }

    fun updateGradientSize(size: IntegerSize) {
        _gradientSize.update {
            IntegerSize(
                width = size.width.coerceIn(1, 8192),
                height = size.height.coerceIn(1, 8192),
            )
        }
        registerChanges()
    }

    fun setGradientType(gradientType: GradientType) {
        gradientState.gradientType = gradientType
        registerChanges()
    }

    fun setPreviewSize(size: Size) {
        gradientState.size = size
    }

    fun setImageFormat(imageFormat: ImageFormat) {
        _imageFormat.update { imageFormat }
        registerChanges()
    }

    fun updateExportConfig(config: ImageExportConfig) {
        _imageFormat.update { config.format }
        _exportQuality.value = config.quality.coerceIn(10, 100)
        _keepExif.update { config.metadataPolicy == ImageExportMetadataPolicy.KeepAll }
        registerChanges()
    }

    fun updateLinearAngle(angle: Float) {
        gradientState.linearGradientAngle = angle.coerceIn(0f, 360f)
        registerChanges()
    }

    fun setRadialProperties(
        center: Offset,
        radius: Float
    ) {
        gradientState.centerFriction = Offset(
            x = center.x.coerceIn(0f, 1f),
            y = center.y.coerceIn(0f, 1f),
        )
        gradientState.radiusFriction = radius.coerceIn(0.05f, 1f)
        registerChanges()
    }

    fun setTileMode(tileMode: TileMode) {
        gradientState.tileMode = tileMode
        registerChanges()
    }

    fun setResolution(resolution: Float) {
        val value = resolution.roundToInt().coerceIn(1, 64)
        meshGradientState.resolutionX = value
        meshGradientState.resolutionY = value
        registerChanges()
    }

    fun addColorStop(
        pair: Pair<Float, Color>,
        isInitial: Boolean = false
    ) {
        gradientState.colorStops.add(pair)
        if (!isInitial) {
            _selectedColorStopIndex.value = gradientState.colorStops.lastIndex
            registerChanges()
        }
    }

    fun updateColorStop(
        index: Int,
        pair: Pair<Float, Color>
    ) {
        if (index !in gradientState.colorStops.indices) return
        gradientState.colorStops[index] = pair.copy()
        registerChanges()
    }

    fun removeColorStop(index: Int) {
        if (gradientState.colorStops.size > 2 && index in gradientState.colorStops.indices) {
            gradientState.colorStops.removeAt(index)
            _selectedColorStopIndex.value = selectedColorStopIndex.coerceIn(0, gradientState.colorStops.lastIndex)
            registerChanges()
        }
    }

    fun updateSelectedUri(uri: Uri) {
        componentScope.launch {
            _selectedUri.value = uri
            _isImageLoading.value = true
            imageGetter.getImageAsync(
                uri = uri.toString(),
                originalSize = false,
                onGetImage = { imageData ->
                    _imageAspectRatio.update {
                        imageData.image.safeAspectRatio
                    }
                    _isImageLoading.value = false
                    setImageFormat(imageData.imageInfo.imageFormat)
                },
                onFailure = {
                    _isImageLoading.value = false
                }
            )
        }
    }

    fun updateGradientAlpha(value: Float) {
        _gradientAlpha.update { value.coerceIn(0f, 1f) }
        registerChanges()
    }

    fun clearOverlayImages() {
        _uris.update { emptyList() }
        _selectedUri.update { Uri.EMPTY }
        _gradientAlpha.update { 1f }
        _showOriginal.update { false }
        registerChanges()
    }

    override fun resetState() {
        _gradientState = UiGradientState()
        _meshGradientState = UiMeshGradientState()
        _selectedColorStopIndex.value = 0
        _selectedMeshNode.value = 0 to 0
        _showMeshHandles.value = true
        _showOriginal.value = false
        if (hasOverlayImage) {
            _gradientAlpha.update { 0.5f }
        } else {
            _gradientAlpha.update { 1f }
            _gradientSize.update { IntegerSize(1080, 1080) }
        }
        registerChangesCleared()
    }

    fun updateUrisSilently(
        removedUri: Uri
    ) = componentScope.launch {
        val updated = uris.toMutableList().apply { remove(removedUri) }
        _uris.update { updated }
        if (updated.isEmpty()) {
            _selectedUri.update { Uri.EMPTY }
            _gradientAlpha.update { 1f }
            _showOriginal.update { false }
        } else if (selectedUri == removedUri) {
            val oldIndex = uris.indexOf(removedUri).coerceAtLeast(0)
            val next = updated.getOrNull(oldIndex) ?: updated.last()
            updateSelectedUri(next)
        }
    }

    fun setUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val wasEmpty = _uris.value.isEmpty()
        _uris.update { uris }
        uris.firstOrNull()?.let(::updateSelectedUri)
        if (wasEmpty) {
            _gradientAlpha.update { 0.5f }
        }
        registerChanges()
    }

    fun addUris(extraUris: List<Uri>) {
        if (extraUris.isEmpty()) return
        val wasEmpty = _uris.value.isEmpty()
        val merged = (_uris.value + extraUris).distinct()
        _uris.update { merged }
        if (wasEmpty) {
            merged.firstOrNull()?.let(::updateSelectedUri)
            _gradientAlpha.update { 0.5f }
        }
        registerChanges()
    }

    fun getGradientTransformation(): Transformation =
        GenericTransformation<Bitmap>(
            Triple(brush, meshPoints, isMeshMode)
        ) { input ->
            createGradientBitmap(
                data = input,
                useBitmapOriginalSizeIfAvailable = false
            ) ?: input
        }.toCoil()

    fun toggleKeepExif(value: Boolean) {
        _keepExif.update { value }
        registerChanges()
    }

    fun cacheCurrentImage(onComplete: (Uri) -> Unit) {
        _isSaving.value = false
        savingJob?.cancel()
        savingJob = componentScope.launch {
            _isSaving.value = true
            createGradientBitmap(
                data = selectedUri,
                useBitmapOriginalSizeIfAvailable = true
            )?.let { image ->
                shareProvider.cacheImage(
                    image = image,
                    imageInfo = ImageInfo(
                        imageFormat = imageFormat,
                        quality = Quality.Base(exportQuality),
                        width = image.width,
                        height = image.height
                    )
                )?.let { uri ->
                    onComplete(uri.toUri())
                }
            }
            _isSaving.value = false
        }
    }

    fun cacheImages(
        onComplete: (List<Uri>) -> Unit
    ) {
        savingJob = componentScope.launch {
            val list = mutableListOf<Uri>()
            _left.value = -1
            _isSaving.value = true
            val quality = Quality.Base(exportQuality)

            if (!hasOverlayImage) {
                createGradientBitmap(
                    data = Unit,
                    useBitmapOriginalSizeIfAvailable = true
                )?.let { localBitmap ->
                    val imageInfo = ImageInfo(
                        imageFormat = imageFormat,
                        quality = quality,
                        width = localBitmap.width,
                        height = localBitmap.height
                    )
                    shareProvider.cacheImage(
                        image = localBitmap,
                        imageInfo = imageInfo
                    )?.toUri()?.let(list::add)
                }
            } else {
                _done.value = 0
                _left.value = uris.size
                uris.forEach { uri ->
                    createGradientBitmap(
                        data = uri,
                        useBitmapOriginalSizeIfAvailable = true
                    )?.let { localBitmap ->
                        val imageInfo = ImageInfo(
                            imageFormat = imageFormat,
                            quality = quality,
                            width = localBitmap.width,
                            height = localBitmap.height,
                            originalUri = uri.toString()
                        )
                        shareProvider.cacheImage(
                            image = localBitmap,
                            imageInfo = imageInfo
                        )?.toUri()?.let(list::add)
                    }
                    _done.value += 1
                }
            }
            _isSaving.value = false
            onComplete(list)
        }
    }

    fun selectLeftUri() {
        uris
            .indexOf(selectedUri)
            .takeIf { it >= 0 }
            ?.let { uris.leftFrom(it) }
            ?.let(::updateSelectedUri)
    }

    fun selectRightUri() {
        uris
            .indexOf(selectedUri)
            .takeIf { it >= 0 }
            ?.let { uris.rightFrom(it) }
            ?.let(::updateSelectedUri)
    }

    fun setShowOriginal(value: Boolean) {
        _showOriginal.update { value }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUris: List<Uri>?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): GradientMakerComponent
    }
}
