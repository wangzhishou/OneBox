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

package com.t8rin.imagetoolbox.feature.image_stacking.presentation.screenLogic

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.shifenmiao.common.image.ImageBoundsReader
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.model.BlendingMode
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.t8rin.imagetoolbox.feature.image_stacking.domain.ImageStacker
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackImage
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackingMode
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackingParams
import com.t8rin.imagetoolbox.feature.image_stacking.domain.toStackImage
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

class ImageStackingComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUris: List<Uri>?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    @ApplicationContext private val context: Context,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val imageStacker: ImageStacker<Bitmap>,
    private val imageGetter: ImageGetter<Bitmap>,
    private val fileController: FileController,
    private val imageCompressor: ImageCompressor<Bitmap>,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    init {
        debounce {
            initialUris?.let(::updateUris)
        }
    }

    private val _stackImages: MutableState<List<StackImage>> = mutableStateOf(emptyList())
    val stackImages by _stackImages

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving by _isSaving

    private val _previewBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val previewBitmap: Bitmap? by _previewBitmap

    private val _originalBaseBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val originalBaseBitmap: Bitmap? by _originalBaseBitmap

    private val _baseOriginalSize: MutableState<IntegerSize?> = mutableStateOf(null)
    val baseOriginalSize: IntegerSize? by _baseOriginalSize

    private val _stackingParams: MutableState<StackingParams> =
        mutableStateOf(StackingParams.Default)
    val stackingParams by _stackingParams

    private val _imageInfo = mutableStateOf(ImageInfo(imageFormat = ImageFormat.Png.Lossless))
    val imageInfo by _imageInfo

    private val _imageByteSize: MutableState<Int?> = mutableStateOf(null)
    val imageByteSize by _imageByteSize

    private val _done: MutableState<Int> = mutableIntStateOf(0)
    val done by _done

    fun applyStartPreset(mode: StackingMode, autoAlign: Boolean) {
        _stackingParams.update {
            it.copy(mode = mode, autoAlign = autoAlign)
        }
    }

    fun setStackingMode(mode: StackingMode) {
        if (_stackingParams.value.mode == mode) return
        _stackingParams.update { it.copy(mode = mode) }
        calculatePreview()
    }

    fun toggleAutoAlign(enabled: Boolean) {
        if (_stackingParams.value.autoAlign == enabled) return
        _stackingParams.update { it.copy(autoAlign = enabled) }
        calculatePreview()
    }

    fun applyEqualAlphaToAll() {
        val count = stackImages.size
        if (count == 0) return
        _stackImages.update { list ->
            list.mapIndexed { idx, img ->
                // Classic progressive averaging weight: 1 / (idx + 1)
                img.copy(alpha = 1f / (idx + 1).toFloat())
            }
        }
        calculatePreview()
    }

    fun applyBlendingModeToAll(blendingMode: BlendingMode) {
        if (stackImages.isEmpty()) return
        _stackImages.update { list ->
            list.mapIndexed { idx, img ->
                if (idx == 0) img else img.copy(blendingMode = blendingMode)
            }
        }
        calculatePreview()
    }

    fun updateUris(uris: List<Uri>) {
        _stackImages.value = uris.map { it.toString().toStackImage() }
        if (uris.isNotEmpty()) {
            loadOriginalBase(uris.first())
            calculatePreview()
        } else {
            _originalBaseBitmap.value = null
            _baseOriginalSize.value = null
            _previewBitmap.value = null
        }
    }

    private var originalBaseJob: Job? by smartJob {}

    private fun loadOriginalBase(uri: Uri) {
        originalBaseJob = componentScope.launch {
            _baseOriginalSize.value = withContext(ioDispatcher) {
                ImageBoundsReader.readOriginalSize(context, uri.toString())
            }
            _originalBaseBitmap.value = imageGetter.getImage(
                data = uri.toString(),
                size = 1280
            )
        }
    }

    fun moveImage(fromIndex: Int, toIndex: Int) {
        val list = _stackImages.value.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        _stackImages.value = list
        if (fromIndex == 0 || toIndex == 0) {
            list.firstOrNull()?.let { loadOriginalBase(it.uri.toUri()) }
        }
        calculatePreview()
    }

    fun setAsBaseFrame(index: Int) {
        moveImage(index, 0)
    }

    fun setImageFormat(imageFormat: ImageFormat) {
        _imageInfo.value = _imageInfo.value.copy(imageFormat = imageFormat)
        calculatePreview()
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

    private var calculationPreviewJob: Job? by smartJob {
        _isImageLoading.update { false }
    }

    private fun calculatePreview() {
        calculationPreviewJob = componentScope.launch {
            delay(250L)
            _isImageLoading.value = true
            stackImages.takeIf { it.isNotEmpty() }?.let {
                registerChanges()
                imageStacker.stackImagesPreview(
                    stackImages = stackImages,
                    stackingParams = stackingParams,
                    imageFormat = imageInfo.imageFormat,
                    quality = imageInfo.quality,
                    onGetByteCount = {
                        _imageByteSize.update { it }
                    }
                ).let { image ->
                    _previewBitmap.value = image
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
            imageStacker.stackImages(
                stackImages = stackImages,
                stackingParams = stackingParams,
                onFailure = {
                    onComplete(SaveResult.Error.Exception(it))
                },
                onProgress = {
                    _done.value = it
                }
            )?.let { image ->
                val targetInfo = ImageInfo(
                    height = image.height,
                    width = image.width,
                    quality = imageInfo.quality,
                    imageFormat = imageInfo.imageFormat
                )
                onComplete(
                    fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = targetInfo,
                            metadata = null,
                            originalUri = "Stacked",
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
            imageStacker.stackImages(
                stackImages = stackImages,
                stackingParams = stackingParams,
                onProgress = {
                    _done.value = it
                },
                onFailure = {}
            )?.let { image ->
                val targetInfo = ImageInfo(
                    height = image.height,
                    width = image.width,
                    quality = imageInfo.quality,
                    imageFormat = imageInfo.imageFormat
                )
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
        _imageInfo.value = _imageInfo.value.copy(quality = quality)
        calculatePreview()
    }

    fun cancelSaving() {
        savingJob?.cancel()
        savingJob = null
        _isSaving.value = false
    }

    fun addUrisToEnd(uris: List<Uri>) {
        val wasEmpty = _stackImages.value.isEmpty()
        _stackImages.update { list ->
            list + uris.map { it.toString().toStackImage() }.filter { it !in list }
        }
        if (wasEmpty && _stackImages.value.isNotEmpty()) {
            loadOriginalBase(_stackImages.value.first().uri.toUri())
        }
        calculatePreview()
    }

    fun removeImageAt(index: Int) {
        val list = _stackImages.value.toMutableList()
        if (index !in list.indices) return
        list.removeAt(index)
        // Keep the remaining single image instead of wiping the whole screen
        _stackImages.value = list
        if (list.isEmpty()) {
            _previewBitmap.value = null
            _originalBaseBitmap.value = null
            _baseOriginalSize.value = null
        } else {
            loadOriginalBase(list.first().uri.toUri())
            calculatePreview()
        }
    }

    fun cacheCurrentImage(onComplete: (Uri) -> Unit) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            _done.value = 0
            imageStacker.stackImages(
                stackImages = stackImages,
                stackingParams = stackingParams,
                onProgress = {
                    _done.value = it
                },
                onFailure = {}
            )?.let { image ->
                val targetInfo = ImageInfo(
                    height = image.height,
                    width = image.width,
                    quality = imageInfo.quality,
                    imageFormat = imageInfo.imageFormat
                )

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

    fun updateParams(newParams: StackingParams) {
        _stackingParams.update { newParams }
        calculatePreview()
    }

    fun updateStackImage(
        value: StackImage,
        index: Int,
        onFailure: (Throwable) -> Unit
    ) {
        val list = stackImages.toMutableList()
        runCatching {
            list[index] = value
            _stackImages.update { list }
        }.onFailure(onFailure)

        calculatePreview()
    }

    fun reorderUris(uris: List<Uri>) {
        if (stackImages.map { it.uri } != uris.map { it.toString() }) {
            _stackImages.update { stack ->
                val stackOrder = uris.map { it.toString() }
                val data = stack.associateBy { it.uri }
                val leftStack = stack.filter { it.uri !in stackOrder }
                (leftStack + stackOrder.mapNotNull { data[it] }).distinct()
            }
            _stackImages.value.firstOrNull()?.let { loadOriginalBase(it.uri.toUri()) }
            calculatePreview()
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
        ): ImageStackingComponent
    }

}
