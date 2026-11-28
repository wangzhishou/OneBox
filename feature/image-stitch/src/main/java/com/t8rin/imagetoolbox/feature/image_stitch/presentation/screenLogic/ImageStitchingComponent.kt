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

package com.t8rin.imagetoolbox.feature.image_stitch.presentation.screenLogic

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.saving.restoreObject
import com.t8rin.imagetoolbox.core.domain.saving.saveObject
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.t8rin.imagetoolbox.feature.image_stitch.domain.CombiningParams
import com.t8rin.imagetoolbox.feature.image_stitch.domain.ImageCombiner
import com.t8rin.imagetoolbox.feature.image_stitch.domain.SavableCombiningParams
import com.t8rin.imagetoolbox.feature.image_stitch.domain.StitchAlignment
import com.t8rin.imagetoolbox.feature.image_stitch.domain.StitchMode
import com.t8rin.imagetoolbox.feature.image_stitch.domain.toParams
import com.t8rin.imagetoolbox.feature.image_stitch.domain.toSavable
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlin.math.abs

class ImageStitchingComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUris: List<Uri>?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val fileController: FileController,
    private val imageCompressor: ImageCompressor<Bitmap>,
    private val imageCombiner: ImageCombiner<Bitmap>,
    private val imageGetter: ImageGetter<Bitmap>,
    private val shareProvider: ImageShareProvider<Bitmap>,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _imageSize: MutableState<IntegerSize> = mutableStateOf(IntegerSize(0, 0))
    val imageSize by _imageSize

    private val _uris = mutableStateOf<List<Uri>?>(null)
    val uris by _uris

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving: Boolean by _isSaving

    private val _previewBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val previewBitmap: Bitmap? by _previewBitmap

    private val _imageInfo = mutableStateOf(ImageInfo(imageFormat = ImageFormat.Png.Lossless))
    val imageInfo by _imageInfo

    private val _combiningParams: MutableState<CombiningParams> = mutableStateOf(CombiningParams())
    val combiningParams by _combiningParams

    // Default to 1.0f (100% original resolution) so long screenshots stay crisp
    private val _imageScale: MutableState<Float> = mutableFloatStateOf(1.0f)
    val imageScale by _imageScale

    private val _imageByteSize: MutableState<Int?> = mutableStateOf(null)
    val imageByteSize by _imageByteSize

    private val _done: MutableState<Int> = mutableIntStateOf(0)
    val done by _done

    private val _hasMatchingWidths: MutableState<Boolean> = mutableStateOf(false)
    val hasMatchingWidths: Boolean by _hasMatchingWidths

    private val _dismissedDedupBanner: MutableState<Boolean> = mutableStateOf(false)
    val dismissedDedupBanner: Boolean by _dismissedDedupBanner

    init {
        debounce {
            initialUris?.let(::updateUris)
        }

        componentScope.launch {
            fileController.restoreObject<SavableCombiningParams>()
                ?.toParams()
                ?.let { restored ->
                    if (uris.isNullOrEmpty()) {
                        updateCombiningParams(restored)
                    }
                }
        }
    }

    fun applyStartPreset(mode: StitchMode, autoDedup: Boolean) {
        updateCombiningParams(
            combiningParams.copy(
                stitchMode = mode,
                autoDedupOverlap = autoDedup && mode == StitchMode.Vertical,
                seamAdjustments = emptyList(),
            )
        )
    }

    fun dismissDedupBanner() {
        _dismissedDedupBanner.value = true
    }

    fun setImageFormat(imageFormat: ImageFormat) {
        _imageInfo.update { it.copy(imageFormat = imageFormat) }
        calculatePreview(true)
    }

    fun updateExportConfig(config: ImageExportConfig) {
        val updatedQuality = when {
            config.format is ImageFormat.Png.Lossy && imageInfo.quality is Quality.PngLossy -> {
                (imageInfo.quality as Quality.PngLossy).copy(compressionLevel = config.quality)
            }
            (config.format is ImageFormat.Tif || config.format is ImageFormat.Tiff) &&
                imageInfo.quality is Quality.Tiff -> {
                (imageInfo.quality as Quality.Tiff).copy(compressionScheme = config.quality)
            }
            else -> Quality.Base(config.quality)
        }.coerceIn(config.format)
        _imageInfo.update {
            it.copy(
                imageFormat = config.format,
                quality = updatedQuality,
            )
        }
    }

    fun updateUris(uris: List<Uri>?) {
        if (uris != _uris.value) {
            _uris.value = uris
            _dismissedDedupBanner.value = false
            _combiningParams.update { it.copy(seamAdjustments = emptyList()) }
            checkMatchingWidths(uris.orEmpty())
            calculatePreview(true)
        }
    }

    private fun checkMatchingWidths(list: List<Uri>) {
        if (list.size < 2) {
            _hasMatchingWidths.value = false
            return
        }
        componentScope.launch {
            val widths = list.take(4).mapNotNull { uri ->
                imageGetter.getImage(data = uri.toString(), size = 256)?.let { bmp ->
                    // Use aspect ratio / original dimensions check
                    bmp.width to bmp.height
                }
            }
            if (widths.size >= 2) {
                val baseW = widths.first().first
                val allPortraitAndSameWidth = widths.all { (w, h) ->
                    h > w && abs(w - baseW) <= maxOf(4, (baseW * 0.05f).toInt())
                }
                _hasMatchingWidths.value = allPortraitAndSameWidth
            } else {
                _hasMatchingWidths.value = false
            }
        }
    }

    private var calculationPreviewJob: Job? by smartJob {
        _isImageLoading.update { false }
    }

    private var previousParams: CombiningParams? = null

    private fun calculatePreview(force: Boolean = false) {
        if (previousParams == combiningParams && !force) return

        calculationPreviewJob = componentScope.launch {
            delay(250L)
            _isImageLoading.value = true
            val currentUris = uris.orEmpty()
            if (currentUris.isEmpty()) {
                _previewBitmap.value = null
                _imageSize.value = IntegerSize(0, 0)
                _imageByteSize.value = null
            } else {
                registerChanges()
                imageCombiner.createCombinedImagesPreview(
                    imageUris = currentUris.map { it.toString() },
                    combiningParams = combiningParams,
                    imageFormat = imageInfo.imageFormat,
                    quality = imageInfo.quality,
                    onGetByteCount = {
                        _imageByteSize.value = it
                    }
                ).let { (image, size) ->
                    _previewBitmap.value = image
                    _imageSize.value = size
                    previousParams = combiningParams
                }
            }
            _isImageLoading.value = false
        }
    }

    private var savingJob: Job? by smartJob {
        _isSaving.update { false }
    }

    fun saveBitmaps(
        oneTimeSaveLocationUri: String?,
        onComplete: (result: SaveResult) -> Unit,
    ) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            _done.value = 0
            imageCombiner.combineImages(
                imageUris = uris?.map { it.toString() } ?: emptyList(),
                combiningParams = combiningParams,
                imageScale = imageScale,
                onProgress = {
                    _done.value = it
                }
            ).let { (image, info) ->
                val targetInfo = info.copy(
                    quality = imageInfo.quality,
                    imageFormat = imageInfo.imageFormat
                )
                onComplete(
                    fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = targetInfo,
                            metadata = null,
                            originalUri = "Combined",
                            sequenceNumber = null,
                            data = imageCompressor.compressAndTransform(
                                image = image,
                                imageInfo = targetInfo
                            )
                        ),
                        keepOriginalMetadata = true,
                        oneTimeSaveLocationUri = oneTimeSaveLocationUri
                    ).onSuccess(::registerSave)
                )
            }
            _isSaving.value = false
        }
    }

    fun shareBitmap(onComplete: () -> Unit) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            _done.value = 0
            imageCombiner.combineImages(
                imageUris = uris?.map { it.toString() } ?: emptyList(),
                combiningParams = combiningParams,
                imageScale = imageScale,
                onProgress = {
                    _done.value = it
                }
            ).let {
                it.copy(
                    second = it.second.copy(
                        quality = imageInfo.quality,
                        imageFormat = imageInfo.imageFormat
                    )
                )
            }.let { (image, targetInfo) ->
                shareProvider.shareImage(
                    image = image,
                    imageInfo = targetInfo,
                    onComplete = onComplete
                )
            }
            _isSaving.value = false
        }
    }

    fun setQuality(quality: Quality) {
        _imageInfo.update { it.copy(quality = quality) }
        calculatePreview(true)
    }

    fun cancelSaving() {
        savingJob?.cancel()
        savingJob = null
        _isSaving.value = false
    }

    fun updateImageScale(newScale: Float) {
        _imageScale.value = newScale
        registerChanges()
    }

    fun setStitchMode(value: StitchMode) {
        // Preserve scaleSmallImagesToLarge instead of silently resetting it
        updateCombiningParams(
            combiningParams.copy(
                stitchMode = value,
                autoDedupOverlap = if (value == StitchMode.Vertical) {
                    combiningParams.autoDedupOverlap
                } else {
                    false
                },
            )
        )
        calculatePreview()
    }

    fun toggleAutoDedupOverlap(enabled: Boolean) {
        updateCombiningParams(
            combiningParams.copy(
                stitchMode = if (enabled) StitchMode.Vertical else combiningParams.stitchMode,
                autoDedupOverlap = enabled,
            )
        )
        calculatePreview()
    }

    fun updateSeamAdjustment(seamIndex: Int, deltaPx: Int) {
        val seamCount = ((uris?.size ?: 0) - 1).coerceAtLeast(0)
        if (seamIndex !in 0 until seamCount) return
        val updated = MutableList(seamCount) { i ->
            combiningParams.seamAdjustments.getOrNull(i) ?: 0
        }
        updated[seamIndex] = deltaPx
        _combiningParams.update { it.copy(seamAdjustments = updated) }
        calculatePreview()
    }

    fun resetSeamAdjustments() {
        _combiningParams.update { it.copy(seamAdjustments = emptyList()) }
        calculatePreview()
    }

    fun setFadingEdgesMode(mode: Int?) {
        updateCombiningParams(
            combiningParams.copy(fadingEdgesMode = mode)
        )
        calculatePreview()
    }

    fun updateImageSpacing(spacing: Int) {
        updateCombiningParams(
            combiningParams.copy(spacing = spacing)
        )
        calculatePreview()
    }

    fun toggleScaleSmallImagesToLarge(checked: Boolean) {
        updateCombiningParams(
            combiningParams.copy(scaleSmallImagesToLarge = checked)
        )
        calculatePreview()
    }

    fun updateBackgroundSelector(color: Int) {
        updateCombiningParams(
            combiningParams.copy(backgroundColor = color)
        )
        calculatePreview()
    }

    fun addUrisToEnd(newUris: List<Uri>) {
        val updated = _uris.value.orEmpty() + newUris.filter { it !in _uris.value.orEmpty() }
        _uris.value = updated
        checkMatchingWidths(updated)
        calculatePreview(true)
    }

    fun removeImageAt(index: Int) {
        val list = _uris.value?.toMutableList() ?: return
        if (index !in list.indices) return
        list.removeAt(index)
        // Keep the screen open even when 1 image remains so the user can add a replacement
        _uris.value = list.takeIf { it.isNotEmpty() }
        if (list.isEmpty()) {
            _previewBitmap.value = null
            _imageSize.value = IntegerSize(0, 0)
        }
        _combiningParams.update { it.copy(seamAdjustments = emptyList()) }
        checkMatchingWidths(list)
        calculatePreview(true)
    }

    fun cacheCurrentImage(onComplete: (Uri) -> Unit) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            _done.value = 0
            imageCombiner.combineImages(
                imageUris = uris?.map { it.toString() } ?: emptyList(),
                combiningParams = combiningParams,
                imageScale = imageScale,
                onProgress = {
                    _done.value = it
                }
            ).let {
                it.copy(
                    second = it.second.copy(
                        quality = imageInfo.quality,
                        imageFormat = imageInfo.imageFormat
                    )
                )
            }.let { (image, targetInfo) ->
                shareProvider.cacheImage(
                    image = image,
                    imageInfo = targetInfo
                )?.let { uri ->
                    onComplete(uri.toUri())
                }
            }
            _isSaving.value = false
        }
    }

    fun setStitchAlignment(stitchAlignment: StitchAlignment) {
        updateCombiningParams(combiningParams.copy(alignment = stitchAlignment))
        calculatePreview()
    }

    private fun updateCombiningParams(params: CombiningParams) {
        _combiningParams.update { params }
        componentScope.launch {
            fileController.saveObject(params.toSavable())
        }
    }

    fun getFormatForFilenameSelection(): ImageFormat = imageInfo.imageFormat

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUris: List<Uri>?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): ImageStitchingComponent
    }

}
