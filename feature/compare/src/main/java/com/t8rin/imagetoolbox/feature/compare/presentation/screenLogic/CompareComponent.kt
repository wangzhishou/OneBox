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
 */

package com.t8rin.imagetoolbox.feature.compare.presentation.screenLogic

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import coil3.transform.Transformation
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.common.di.OpenCVInitializer
import com.shifenmiao.common.image.OpenCvImageAligner
import com.t8rin.imagetoolbox.core.data.image.utils.drawBitmap
import com.t8rin.imagetoolbox.core.data.utils.asDomain
import com.t8rin.imagetoolbox.core.data.utils.safeConfig
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.ImageTransformer
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.transformation.GenericTransformation
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.ImageUtils.createScaledBitmap
import com.wanbaohe.core.ui.utils.helper.toCoil
import com.wanbaohe.core.ui.utils.state.update
import com.t8rin.imagetoolbox.feature.compare.presentation.components.CompareType
import com.t8rin.imagetoolbox.feature.compare.presentation.components.PixelByPixelCompareState
import com.t8rin.imagetoolbox.feature.compare.presentation.components.model.CompareData
import com.t8rin.imagetoolbox.feature.compare.presentation.components.model.CompareEntry
import com.t8rin.imagetoolbox.feature.compare.presentation.components.model.ifNotEmpty
import com.t8rin.opencv_tools.image_comparison.ImageDiffTool
import com.t8rin.opencv_tools.image_comparison.model.ComparisonType
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class CompareAlignStatus {
    Idle,
    Aligning,
    Aligned,
    Failed,
}

class CompareComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialComparableUris: Pair<Uri, Uri>?,
    @Assisted val onGoBack: () -> Unit,
    private val openCVInitializer: OpenCVInitializer,
    private val imageCompressor: ImageCompressor<Bitmap>,
    private val imageTransformer: ImageTransformer<Bitmap>,
    private val imageGetter: ImageGetter<Bitmap>,
    private val fileController: FileController,
    private val shareProvider: ImageShareProvider<Bitmap>,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    init {
        debounce {
            initialComparableUris?.let {
                updateUris(
                    uris = it,
                    onFailure = {},
                )
            }
        }
    }

    private val _compareProgress: MutableState<Float> = mutableFloatStateOf(50f)
    val compareProgress by _compareProgress

    fun setCompareProgress(progress: Float) {
        _compareProgress.update { progress }
    }

    private val _tapShowSecond: MutableState<Boolean> = mutableStateOf(false)
    val tapShowSecond: Boolean by _tapShowSecond

    fun toggleTapImage() {
        _tapShowSecond.value = !_tapShowSecond.value
    }

    private val _holdShowSecond: MutableState<Boolean> = mutableStateOf(false)
    val holdShowSecond: Boolean by _holdShowSecond

    fun setHoldShowSecond(value: Boolean) {
        if (_holdShowSecond.value != value) _holdShowSecond.value = value
    }

    private val _lensPosition: MutableState<Offset> = mutableStateOf(Offset(0.5f, 0.5f))
    val lensPosition: Offset by _lensPosition

    fun setLensPosition(value: Offset) {
        _lensPosition.value = Offset(value.x.coerceIn(0.04f, 0.96f), value.y.coerceIn(0.04f, 0.96f))
    }

    private val _lensZoom: MutableState<Float> = mutableFloatStateOf(2f)
    val lensZoom: Float by _lensZoom

    fun setLensZoom(value: Float) {
        _lensZoom.value = value
    }

    // Pending A/B slots for independent picking before both images are ready
    private val _slotAUri: MutableState<Uri?> = mutableStateOf(null)
    val slotAUri: Uri? by _slotAUri

    private val _slotBUri: MutableState<Uri?> = mutableStateOf(null)
    val slotBUri: Uri? by _slotBUri

    private val _rawBitmapData: MutableState<CompareData?> = mutableStateOf(null)
    private val _alignedSecondBitmap: MutableState<Bitmap?> = mutableStateOf(null)

    private val _autoAlignEnabled: MutableState<Boolean> = mutableStateOf(false)
    val autoAlignEnabled: Boolean by _autoAlignEnabled

    private val _alignStatus: MutableState<CompareAlignStatus> = mutableStateOf(CompareAlignStatus.Idle)
    val alignStatus: CompareAlignStatus by _alignStatus

    val bitmapData: CompareData?
        get() {
            val raw = _rawBitmapData.value ?: return null
            val aligned = _alignedSecondBitmap.value
            return if (_autoAlignEnabled.value && aligned != null && raw.second != null) {
                raw.copy(second = raw.second.copy(image = aligned))
            } else {
                raw
            }
        }

    private val _rotation: MutableState<Float> = mutableFloatStateOf(0f)
    val rotation by _rotation

    private val _compareType: MutableState<CompareType> = mutableStateOf(CompareType.Slide)
    val compareType by _compareType

    private val _pixelByPixelCompareState: MutableState<PixelByPixelCompareState> = mutableStateOf(
        PixelByPixelCompareState.Default
    )
    val pixelByPixelCompareState: PixelByPixelCompareState by _pixelByPixelCompareState

    private val _exportFormat: MutableState<ImageFormat> = mutableStateOf(ImageFormat.Png.Lossless)
    val exportFormat: ImageFormat by _exportFormat

    private val _exportQuality: MutableState<Int> = mutableStateOf(95)
    val exportQuality: Int by _exportQuality

    fun updateExportConfig(config: ImageExportConfig) {
        _exportFormat.value = config.format
        _exportQuality.value = config.quality
    }

    fun updatePixelByPixelCompareState(state: PixelByPixelCompareState) {
        _pixelByPixelCompareState.update { state }
    }

    private var alignJob: Job? by smartJob {
        if (_alignStatus.value == CompareAlignStatus.Aligning) {
            _alignStatus.value = CompareAlignStatus.Idle
        }
    }

    private var loadJob: Job? by smartJob {
        _isImageLoading.update { false }
    }

    private var rotateJob: Job? by smartJob {
        _isImageLoading.update { false }
    }

    fun toggleAutoAlign(enabled: Boolean) {
        if (!enabled) {
            alignJob?.cancel()
            _autoAlignEnabled.value = false
            if (_alignStatus.value == CompareAlignStatus.Aligning) {
                _alignStatus.value = CompareAlignStatus.Idle
            }
            return
        }

        val raw = _rawBitmapData.value ?: return
        val first = raw.first?.image ?: return
        val second = raw.second?.image ?: return

        if (_alignedSecondBitmap.value != null) {
            _autoAlignEnabled.value = true
            _alignStatus.value = CompareAlignStatus.Aligned
            return
        }

        alignJob = componentScope.launch {
            _alignStatus.value = CompareAlignStatus.Aligning
            val aligned = withContext(defaultDispatcher) {
                if (!openCVInitializer.ensureInitialized()) return@withContext null
                OpenCvImageAligner.alignToReference(
                    reference = first,
                    target = second,
                    maxDetectDim = 960,
                    borderReplicate = false,
                )
            }
            if (aligned != null) {
                _alignedSecondBitmap.value = aligned
                _autoAlignEnabled.value = true
                _alignStatus.value = CompareAlignStatus.Aligned
            } else {
                _autoAlignEnabled.value = false
                _alignStatus.value = CompareAlignStatus.Failed
            }
        }
    }

    fun rotate() {
        rotateJob = componentScope.launch {
            _rawBitmapData.value?.ifNotEmpty { first, second ->
                _isImageLoading.value = true
                clearAlignment()
                val rotated = with(imageTransformer) {
                    CompareData(
                        first = first.copy(
                            image = rotate(image = first.image, degrees = 90f)
                        ),
                        second = second.copy(
                            image = rotate(image = second.image, degrees = 90f)
                        )
                    )
                }
                _rotation.value = (_rotation.value + 90f) % 360f
                _lensPosition.value = Offset(0.5f, 0.5f)
                _rawBitmapData.value = rotated
                _isImageLoading.value = false
            }
        }
    }

    fun swap() {
        rotateJob = componentScope.launch {
            _isImageLoading.value = true
            val wasAligned = _autoAlignEnabled.value
            clearAlignment()
            val oldA = _slotAUri.value
            _slotAUri.value = _slotBUri.value
            _slotBUri.value = oldA
            _rawBitmapData.value = _rawBitmapData.value?.swap()
            _isImageLoading.value = false
            if (wasAligned) toggleAutoAlign(true)
        }
    }

    fun updateFirstUri(uri: Uri, onFailure: () -> Unit = {}) {
        val currentSecondUri = _rawBitmapData.value?.second?.uri ?: _slotBUri.value
        if (currentSecondUri != null) {
            updateUris(uri to currentSecondUri, onFailure)
        } else {
            _slotAUri.value = uri
        }
    }

    fun updateSecondUri(uri: Uri, onFailure: () -> Unit = {}) {
        val currentFirstUri = _rawBitmapData.value?.first?.uri ?: _slotAUri.value
        if (currentFirstUri != null) {
            updateUris(currentFirstUri to uri, onFailure)
        } else {
            _slotBUri.value = uri
        }
    }

    fun handlePickedUris(uris: List<Uri>, onFailure: () -> Unit = {}) {
        when {
            uris.size >= 2 -> updateUris(uris[0] to uris[1], onFailure)
            uris.size == 1 -> {
                if (_slotAUri.value == null && _rawBitmapData.value == null) {
                    updateFirstUri(uris[0], onFailure)
                } else {
                    updateSecondUri(uris[0], onFailure)
                }
            }
        }
    }

    fun updateUris(
        uris: Pair<Uri, Uri>,
        onFailure: () -> Unit,
    ) {
        // Cancel any previous in-flight decode and commit URIs + Bitmaps atomically on success
        loadJob = componentScope.launch {
            _isImageLoading.value = true
            val firstBmp = getBitmapByUri(uris.first)
            val secondBmp = getBitmapByUri(uris.second)
            if (firstBmp == null || secondBmp == null) {
                _isImageLoading.value = false
                onFailure()
            } else {
                clearAlignment()
                _slotAUri.value = uris.first
                _slotBUri.value = uris.second
                _rawBitmapData.value = CompareData(
                    first = CompareEntry(
                        uri = uris.first,
                        image = firstBmp
                    ),
                    second = CompareEntry(
                        uri = uris.second,
                        image = secondBmp
                    )
                )
                _lensPosition.value = Offset(0.5f, 0.5f)
                _holdShowSecond.value = false
                setCompareProgress(
                    if (compareType == CompareType.PixelByPixel) 4f
                    else 50f
                )
                _isImageLoading.value = false
            }
        }
    }

    private fun clearAlignment() {
        alignJob?.cancel()
        _alignedSecondBitmap.value = null
        _autoAlignEnabled.value = false
        _alignStatus.value = CompareAlignStatus.Idle
    }

    private suspend fun getBitmapByUri(
        uri: Uri
    ): Bitmap? = imageGetter.getImage(
        data = uri.toString(),
        size = 4000
    )

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving: Boolean by _isSaving

    private var savingJob: Job? by smartJob {
        _isImageLoading.update { false }
        _isSaving.update { false }
    }

    fun shareBitmap(
        imageFormat: ImageFormat = _exportFormat.value,
        onComplete: () -> Unit
    ) {
        savingJob = componentScope.launch {
            _isImageLoading.value = true
            _isSaving.value = true
            getResultImage()?.let {
                shareProvider.shareImage(
                    image = it,
                    imageInfo = ImageInfo(
                        imageFormat = imageFormat,
                        quality = Quality.Base(_exportQuality.value).coerceIn(imageFormat),
                        width = it.width,
                        height = it.height
                    ),
                    onComplete = onComplete
                )
            } ?: onComplete()
            _isImageLoading.value = false
            _isSaving.value = false
        }
    }

    fun saveBitmap(
        imageFormat: ImageFormat = _exportFormat.value,
        oneTimeSaveLocationUri: String?,
        onComplete: (saveResult: SaveResult) -> Unit
    ) {
        savingJob = componentScope.launch {
            _isImageLoading.value = true
            _isSaving.value = true
            getResultImage()?.let { localBitmap ->
                val info = ImageInfo(
                    imageFormat = imageFormat,
                    quality = Quality.Base(_exportQuality.value).coerceIn(imageFormat),
                    width = localBitmap.width,
                    height = localBitmap.height
                )
                onComplete(
                    fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = info,
                            originalUri = "",
                            sequenceNumber = null,
                            data = imageCompressor.compressAndTransform(
                                image = localBitmap,
                                imageInfo = info
                            )
                        ),
                        keepOriginalMetadata = false,
                        oneTimeSaveLocationUri = oneTimeSaveLocationUri
                    )
                )
            }
            _isImageLoading.value = false
            _isSaving.value = false
        }
    }

    private fun Bitmap.overlay(
        overlay: Bitmap,
        percent: Float
    ): Bitmap = overlay.copy(overlay.safeConfig, true)
        .apply { setHasAlpha(true) }
        .applyCanvas {
            runCatching {
                val image = createScaledBitmap(
                    width = width,
                    height = height
                )
                val clipW = (image.width * percent / 100f).roundToInt().coerceIn(1, image.width)
                drawBitmap(
                    Bitmap.createBitmap(image, 0, 0, clipW, image.height)
                )
            }
        }

    private fun getOverlappedImage(): Bitmap? {
        return bitmapData?.ifNotEmpty { before, after ->
            before.image.overlay(
                overlay = after.image,
                percent = compareProgress
            )
        }
    }

    private fun getSideBySideImage(): Bitmap? {
        return bitmapData?.ifNotEmpty { before, after ->
            val targetH = maxOf(before.image.height, after.image.height).coerceAtLeast(1)
            val leftScaled = if (before.image.height != targetH && before.image.height > 0) {
                val w = (before.image.width.toFloat() * targetH / before.image.height).roundToInt().coerceAtLeast(1)
                before.image.createScaledBitmap(width = w, height = targetH)
            } else {
                before.image
            }
            val rightScaled = if (after.image.height != targetH && after.image.height > 0) {
                val w = (after.image.width.toFloat() * targetH / after.image.height).roundToInt().coerceAtLeast(1)
                after.image.createScaledBitmap(width = w, height = targetH)
            } else {
                after.image
            }
            createBitmap(
                width = leftScaled.width + rightScaled.width,
                height = targetH,
                config = Bitmap.Config.ARGB_8888
            ).applyCanvas {
                drawBitmap(leftScaled, 0f, 0f)
                drawBitmap(rightScaled, leftScaled.width.toFloat(), 0f)
            }
        }
    }

    private fun getTransparencyImage(): Bitmap? {
        return bitmapData?.ifNotEmpty { before, after ->
            val base = before.image.copy(Bitmap.Config.ARGB_8888, true)
            val topScaled = if (after.image.width != base.width || after.image.height != base.height) {
                after.image.createScaledBitmap(width = base.width, height = base.height)
            } else {
                after.image
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                alpha = (compareProgress.coerceIn(0f, 100f) / 100f * 255f).roundToInt()
            }
            base.applyCanvas {
                drawBitmap(topScaled, 0f, 0f, paint)
            }
        }
    }

    private fun getTapImage(): Bitmap? {
        return bitmapData?.ifNotEmpty { before, after ->
            if (_tapShowSecond.value || _holdShowSecond.value) after.image else before.image
        }
    }

    fun getExportDimensions(): Pair<Int, Int>? {
        return bitmapData?.ifNotEmpty { before, after ->
            when (compareType) {
                CompareType.SideBySide -> {
                    val targetH = maxOf(before.image.height, after.image.height).coerceAtLeast(1)
                    val leftH = before.image.height.coerceAtLeast(1)
                    val rightH = after.image.height.coerceAtLeast(1)
                    val leftW = (before.image.width.toFloat() * targetH / leftH).roundToInt().coerceAtLeast(1)
                    val rightW = (after.image.width.toFloat() * targetH / rightH).roundToInt().coerceAtLeast(1)
                    (leftW + rightW) to targetH
                }
                CompareType.Tap -> {
                    val chosen = if (_tapShowSecond.value || _holdShowSecond.value) after.image else before.image
                    chosen.width to chosen.height
                }
                CompareType.Slide -> after.image.width to after.image.height
                CompareType.Lens -> before.image.width to before.image.height
                else -> before.image.width to before.image.height
            }
        }
    }

    private fun getLensImage(): Bitmap? {
        return bitmapData?.ifNotEmpty { before, after ->
            val out = before.image.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = android.graphics.Canvas(out)
            val bw = out.width.toFloat()
            val bh = out.height.toFloat()
            val cx = bw * _lensPosition.value.x
            val cy = bh * _lensPosition.value.y
            val radius = minOf(bw, bh) * 0.2f
            val path = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val dstRect = android.graphics.RectF(0f, 0f, bw, bh)
            val magnify = _lensZoom.value
            fun drawMagnified(src: Bitmap, clipLeftHalf: Boolean) {
                canvas.save()
                canvas.clipPath(path)
                if (clipLeftHalf) canvas.clipRect(0f, 0f, cx, bh)
                canvas.translate(cx, cy)
                canvas.scale(magnify, magnify)
                canvas.translate(-cx, -cy)
                canvas.drawBitmap(src, null, dstRect, paint)
                canvas.restore()
            }
            drawMagnified(after.image, false)
            drawMagnified(before.image, true)
            canvas.drawLine(
                cx, cy - radius, cx, cy + radius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    strokeWidth = (minOf(bw, bh) * 0.004f).coerceAtLeast(2f)
                }
            )
            canvas.drawCircle(
                cx, cy, radius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (minOf(bw, bh) * 0.007f).coerceAtLeast(3f)
                    color = android.graphics.Color.WHITE
                }
            )
            out
        }
    }

    private suspend fun getResultImage(): Bitmap? = withContext(defaultDispatcher) {
        coroutineScope {
            when (compareType) {
                CompareType.PixelByPixel -> imageTransformer.transform(
                    image = bitmapData?.first?.image ?: return@coroutineScope null,
                    transformations = listOf(createPixelByPixelTransformation().asDomain())
                )
                CompareType.Slide -> getOverlappedImage()
                CompareType.SideBySide -> getSideBySideImage()
                CompareType.Transparency -> getTransparencyImage()
                CompareType.Tap -> getTapImage()
                CompareType.Lens -> getLensImage()
            }
        }
    }

    private val _exportPreviewBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val exportPreviewBitmap: Bitmap? by _exportPreviewBitmap

    private var previewJob: Job? by smartJob {}

    fun prepareExportPreview() {
        previewJob = componentScope.launch {
            _exportPreviewBitmap.value = withContext(defaultDispatcher) {
                when (compareType) {
                    CompareType.PixelByPixel -> bitmapData?.first?.image
                    CompareType.Slide -> getOverlappedImage()
                    CompareType.SideBySide -> getSideBySideImage()
                    CompareType.Transparency -> getTransparencyImage()
                    CompareType.Tap -> getTapImage()
                    CompareType.Lens -> getLensImage()
                }
            }
        }
    }

    fun clearExportPreview() {
        previewJob?.cancel()
        _exportPreviewBitmap.value = null
    }

    fun cancelSaving() {
        savingJob?.cancel()
        savingJob = null
        loadJob?.cancel()
        _isImageLoading.value = false
        _isSaving.value = false
        _holdShowSecond.value = false
    }

    fun setCompareType(value: CompareType) {
        val prev = _compareType.value
        _compareType.update { value }
        if (value == CompareType.PixelByPixel && prev != CompareType.PixelByPixel) {
            setCompareProgress(4f)
        } else if (prev == CompareType.PixelByPixel && value != CompareType.PixelByPixel) {
            setCompareProgress(50f)
        }
    }

    fun cacheCurrentImage(
        imageFormat: ImageFormat = _exportFormat.value,
        onComplete: (Uri) -> Unit
    ) {
        savingJob = componentScope.launch {
            _isImageLoading.value = true
            _isSaving.value = true
            getResultImage()?.let {
                shareProvider.cacheImage(
                    image = it,
                    imageInfo = ImageInfo(
                        imageFormat = imageFormat,
                        width = it.width,
                        height = it.height
                    )
                )
            }?.let { uri ->
                onComplete(uri.toUri())
            }
            _isImageLoading.value = false
            _isSaving.value = false
        }
    }

    fun createPixelByPixelTransformation(): Transformation =
        GenericTransformation<Bitmap> { first ->
            if (!openCVInitializer.ensureInitialized()) return@GenericTransformation first
            val mappedType = when (pixelByPixelCompareState.comparisonType) {
                com.t8rin.imagetoolbox.feature.compare.presentation.components.ComparisonType.SSIM -> ComparisonType.SSIM
                com.t8rin.imagetoolbox.feature.compare.presentation.components.ComparisonType.AE -> ComparisonType.AE
                com.t8rin.imagetoolbox.feature.compare.presentation.components.ComparisonType.MAE -> ComparisonType.MAE
                com.t8rin.imagetoolbox.feature.compare.presentation.components.ComparisonType.NCC -> ComparisonType.NCC
                com.t8rin.imagetoolbox.feature.compare.presentation.components.ComparisonType.PSNR -> ComparisonType.PSNR
                com.t8rin.imagetoolbox.feature.compare.presentation.components.ComparisonType.RMSE -> ComparisonType.RMSE
            }
            ImageDiffTool.highlightDifferences(
                input = first,
                other = bitmapData?.second?.image
                    ?: return@GenericTransformation first,
                comparisonType = mappedType,
                highlightColor = pixelByPixelCompareState.highlightColor.toArgb(),
                threshold = compareProgress
            )
        }.toCoil()

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialComparableUris: Pair<Uri, Uri>?,
            onGoBack: () -> Unit,
        ): CompareComponent
    }

}
