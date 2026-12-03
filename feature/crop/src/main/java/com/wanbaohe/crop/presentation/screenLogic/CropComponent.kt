/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: ImageToolbox derivative, modified
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.crop.presentation.screenLogic

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImageScaler
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.wanbaohe.core.crop.ImageCropService
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job

class CropComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUri: Uri?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val fileController: FileController,
    private val imageCompressor: ImageCompressor<Bitmap>,
    private val imageGetter: ImageGetter<Bitmap>,
    private val imageScaler: ImageScaler<Bitmap>,
    private val shareProvider: ImageShareProvider<Bitmap>,
    internal val imageCropService: ImageCropService,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    init {
        debounce {
            initialUri?.let { setUri(uri = it, onFailure = {}) }
        }
    }

    private val _uri = mutableStateOf(Uri.EMPTY)
    private var internalBitmap = mutableStateOf<Bitmap?>(null)
    private val _bitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val bitmap: Bitmap? by _bitmap
    private val _previewBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val previewBitmap: Bitmap? by _previewBitmap
    val isBitmapChanged get() = internalBitmap.value != _bitmap.value

    private val _imageFormat = mutableStateOf<ImageFormat>(ImageFormat.Png.Lossless)
    val imageFormat by _imageFormat

    private val _quality = mutableStateOf<Quality>(Quality.Base())
    val quality: Quality by _quality

    private val _keepExif = mutableStateOf(false)
    val keepExif: Boolean by _keepExif

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving: Boolean by _isSaving

    fun updateBitmap(bitmap: Bitmap?, newBitmap: Boolean = false) {
        componentScope.launch {
            _isImageLoading.value = true
            try {
                val scaled = imageScaler.scaleUntilCanShow(bitmap)
                if (newBitmap) internalBitmap.value = scaled
                _bitmap.value = scaled
                _previewBitmap.value = scaled?.let { imageCropService.createPreview(it) }
            } finally {
                _isImageLoading.value = false
            }
        }
    }

    fun setImageFormat(imageFormat: ImageFormat) {
        _imageFormat.value = imageFormat
        _quality.value = _quality.value.coerceIn(imageFormat)
    }

    fun setQuality(quality: Quality) {
        _quality.value = quality.coerceIn(imageFormat)
    }

    fun setKeepExif(keepExif: Boolean) {
        _keepExif.value = keepExif
    }

    private var savingJob: Job? by smartJob {
        _isSaving.update { false }
    }

    fun saveBitmap(oneTimeSaveLocationUri: String?, onComplete: (SaveResult) -> Unit) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            bitmap?.let { localBitmap ->
                val info = ImageInfo(
                    originalUri = _uri.value.toString(),
                    imageFormat = imageFormat,
                    quality = quality,
                    width = localBitmap.width,
                    height = localBitmap.height,
                )
                val byteArray = imageCompressor.compressAndTransform(
                    image = localBitmap,
                    imageInfo = info,
                )
                val decoded = imageGetter.getImage(data = byteArray)
                _bitmap.value = decoded
                _previewBitmap.value = decoded?.let { imageCropService.createPreview(it) }
                onComplete(
                    fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = info,
                            originalUri = _uri.value.toString(),
                            sequenceNumber = null,
                            data = byteArray,
                        ),
                        keepOriginalMetadata = keepExif,
                        oneTimeSaveLocationUri = oneTimeSaveLocationUri,
                    ),
                )
            }
            _isSaving.value = false
        }
    }

    fun resetBitmap() {
        updateBitmap(internalBitmap.value)
    }

    fun setUri(uri: Uri, onFailure: (Throwable) -> Unit) {
        _uri.value = uri
        imageGetter.getImageAsync(
            uri = uri.toString(),
            originalSize = true,
            onGetImage = {
                updateBitmap(it.image, true)
                setImageFormat(it.imageInfo.imageFormat)
            },
            onFailure = onFailure,
        )
    }

    fun shareBitmap(onComplete: () -> Unit) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            bitmap?.let { localBitmap ->
                shareProvider.shareImage(
                    imageInfo = ImageInfo(
                        originalUri = _uri.value.toString(),
                        imageFormat = imageFormat,
                        quality = quality,
                        width = localBitmap.width,
                        height = localBitmap.height,
                    ),
                    image = localBitmap,
                    onComplete = {
                        _isSaving.value = false
                        onComplete()
                    },
                )
            }
        }
    }


    fun cancelSaving() {
        _isSaving.value = false
        savingJob?.cancel()
        savingJob = null
    }

    fun cacheCurrentImage(onComplete: (Uri) -> Unit) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            bitmap?.let { image ->
                shareProvider.cacheImage(
                    image = image,
                    imageInfo = ImageInfo(
                        originalUri = _uri.value.toString(),
                        imageFormat = imageFormat,
                        quality = quality,
                        width = image.width,
                        height = image.height,
                    ),
                )?.let { uri -> onComplete(uri.toUri()) }
            }
            _isSaving.value = false
        }
    }

    fun getFormatForFilenameSelection(): ImageFormat = imageFormat

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUri: Uri?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): CropComponent
    }
}
