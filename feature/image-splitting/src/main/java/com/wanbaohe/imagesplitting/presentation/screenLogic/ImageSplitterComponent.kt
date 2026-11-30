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

package com.wanbaohe.imagesplitting.presentation.screenLogic

import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ShareProvider
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.saving.model.onSuccess
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.imagesplitting.domain.ImageSplitter
import com.wanbaohe.imagesplitting.domain.SplitParams
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job

class ImageSplitterComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUri: Uri?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val fileController: FileController,
    private val imageSplitter: ImageSplitter,
    private val shareProvider: ShareProvider,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    init {
        debounce {
            initialUri?.let(::updateUri)
        }
    }

    private val _uri = mutableStateOf<Uri?>(null)
    val uri by _uri

    private val _uris = mutableStateOf<List<Uri>>(emptyList())
    val uris by _uris

    private val _params: MutableState<SplitParams> = mutableStateOf(SplitParams.Default)
    val params: SplitParams by _params

    private val _syncedParams: MutableState<SplitParams?> = mutableStateOf(null)
    val isUrisSynced: Boolean
        get() = uri != null && _syncedParams.value == params && uris.isNotEmpty() && !isImageLoading

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving: Boolean by _isSaving

    private val _done: MutableState<Int> = mutableIntStateOf(0)
    val done by _done

    private fun updateUris() {
        val currentUri = uri ?: return
        val targetParams = params
        _syncedParams.value = null

        debouncedImageCalculation {
            val result = imageSplitter.split(
                imageUri = currentUri.toString(),
                params = targetParams
            ).map { it.toUri() }
            if (uri == currentUri && params == targetParams) {
                _uris.update { result }
                _syncedParams.value = targetParams
            }
        }
    }

    private suspend fun resolveLatestUris(targetParams: SplitParams): List<Uri> {
        val currentUri = uri ?: return emptyList()
        if (_syncedParams.value == targetParams && uris.isNotEmpty()) {
            return uris
        }
        val fresh = imageSplitter.split(
            imageUri = currentUri.toString(),
            params = targetParams
        ).map { it.toUri() }
        if (uri == currentUri && params == targetParams) {
            _uris.update { fresh }
            _syncedParams.value = targetParams
        }
        return fresh
    }

    fun updateUri(uri: Uri?) {
        _uri.value = null
        _uri.value = uri
        _uris.value = emptyList()
        _syncedParams.value = null
        updateUris()
    }

    fun updateParams(params: SplitParams) {
        if (params != this.params) {
            _params.update { params }
            registerChanges()
            updateUris()
        }
    }

    fun resetParams() {
        updateParams(SplitParams.Default)
    }

    fun updateExportConfig(config: ImageExportConfig) {
        val currentQuality = params.quality
        val updatedQuality = when {
            config.format is ImageFormat.Png.Lossy && currentQuality is Quality.PngLossy -> {
                currentQuality.copy(compressionLevel = config.quality)
            }
            (config.format is ImageFormat.Tif || config.format is ImageFormat.Tiff) &&
                currentQuality is Quality.Tiff -> {
                currentQuality.copy(compressionScheme = config.quality)
            }
            else -> Quality.Base(config.quality)
        }.coerceIn(config.format)
        updateParams(
            params.copy(
                imageFormat = config.format,
                quality = updatedQuality,
            )
        )
    }

    private var savingJob: Job? by smartJob {
        _isSaving.update { false }
    }

    fun saveBitmaps(
        oneTimeSaveLocationUri: String?,
        onComplete: (List<SaveResult>) -> Unit
    ) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            val targetParams = params
            val latestUris = resolveLatestUris(targetParams)
            val results = mutableListOf<SaveResult>()
            _done.value = 0
            latestUris.forEach { pieceUri ->
                results.add(
                    fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = ImageInfo(
                                imageFormat = targetParams.imageFormat,
                                quality = targetParams.quality,
                                originalUri = pieceUri.toString()
                            ),
                            metadata = null,
                            originalUri = pieceUri.toString(),
                            sequenceNumber = _done.value + 1,
                            data = fileController.readBytes(pieceUri.toString())
                        ),
                        keepOriginalMetadata = false,
                        oneTimeSaveLocationUri = oneTimeSaveLocationUri
                    )
                )

                _done.value += 1
            }
            onComplete(results.onSuccess(::registerSave))
            _isSaving.value = false
        }
    }

    fun shareBitmaps(onComplete: () -> Unit) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            _done.value = 0
            val latestUris = resolveLatestUris(params)
            shareProvider.shareUris(
                uris = latestUris.map { it.toString() }
            )
            onComplete()
            _isSaving.value = false
        }
    }

    fun cancelSaving() {
        savingJob?.cancel()
        savingJob = null
        _isSaving.value = false
    }

    fun cacheImages(
        onComplete: (List<Uri>) -> Unit
    ) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            _done.value = 0
            val latestUris = resolveLatestUris(params)
            onComplete(latestUris)
            _isSaving.value = false
        }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUris: Uri?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): ImageSplitterComponent
    }
}
