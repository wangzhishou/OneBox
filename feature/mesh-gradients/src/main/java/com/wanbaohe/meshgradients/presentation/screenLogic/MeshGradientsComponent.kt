/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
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

package com.wanbaohe.meshgradients.presentation.screenLogic

import android.graphics.Bitmap
import android.net.Uri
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
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.remote.RemoteResources
import com.t8rin.imagetoolbox.core.domain.remote.RemoteResourcesDownloadProgress
import com.t8rin.imagetoolbox.core.domain.remote.RemoteResourcesStore
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.saving.model.onSuccess
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

class MeshGradientsComponent @AssistedInject constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val fileController: FileController,
    private val imageCompressor: ImageCompressor<Bitmap>,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val imageGetter: ImageGetter<Bitmap>,
    dispatchersHolder: DispatchersHolder,
    remoteResourcesStore: RemoteResourcesStore,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _meshGradientUris = mutableStateOf(emptyList<Uri>())
    val meshGradientUris by _meshGradientUris

    private val _selectedIndex = mutableIntStateOf(0)
    val selectedIndex by _selectedIndex

    val selectedUri: Uri?
        get() = meshGradientUris.getOrNull(selectedIndex)

    private val _previewBitmap = mutableStateOf<Bitmap?>(null)
    val previewBitmap by _previewBitmap

    private val _imageFormat = mutableStateOf<ImageFormat>(ImageFormat.Png.Lossless)
    val imageFormat by _imageFormat

    private val _quality = mutableStateOf<Quality>(Quality.Base())
    val quality by _quality

    private val _isSaving = mutableStateOf(false)
    val isSaving by _isSaving

    private val _meshGradientDownloadProgress: MutableState<RemoteResourcesDownloadProgress?> =
        mutableStateOf(null)
    val meshGradientDownloadProgress by _meshGradientDownloadProgress

    private var savingJob: Job? by smartJob {
        _isSaving.update { false }
    }

    private var previewJob: Job? by smartJob()

    init {
        componentScope.launch {
            delay(200)
            val resources = remoteResourcesStore
                .getResources(
                    name = RemoteResources.MESH_GRADIENTS,
                    forceUpdate = true,
                    onDownloadRequest = {
                        remoteResourcesStore.downloadResources(
                            name = RemoteResources.MESH_GRADIENTS,
                            onProgress = { _meshGradientDownloadProgress.value = it },
                            onFailure = {},
                            downloadOnlyNewData = true,
                        )
                    },
                )

            val uris = resources?.list?.map { it.uri.toUri() } ?: emptyList()
            _meshGradientUris.value = uris
            if (uris.isNotEmpty()) {
                selectIndex(0)
            }
        }
    }

    fun selectIndex(index: Int) {
        if (index !in meshGradientUris.indices) return
        _selectedIndex.intValue = index
        val uri = meshGradientUris[index]
        previewJob = componentScope.launch {
            _isImageLoading.value = true
            try {
                _previewBitmap.value = imageGetter.getImage(
                    data = uri.toString(),
                    originalSize = false,
                )
            } finally {
                _isImageLoading.value = false
            }
        }
    }

    fun setImageFormat(format: ImageFormat) {
        _imageFormat.value = format
    }

    fun setQuality(quality: Quality) {
        _quality.value = quality
    }

    fun saveSelected(
        oneTimeSaveLocationUri: String?,
        onComplete: (SaveResult) -> Unit,
    ) {
        val uri = selectedUri ?: return
        savingJob = componentScope.launch {
            _isSaving.value = true
            try {
                val bitmap = imageGetter.getImage(data = uri.toString(), originalSize = true)
                val result = if (bitmap != null) {
                    fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = ImageInfo(
                                width = bitmap.width,
                                height = bitmap.height,
                                imageFormat = imageFormat,
                                quality = quality,
                            ),
                            originalUri = uri.toString(),
                            sequenceNumber = null,
                            data = imageCompressor.compress(
                                image = bitmap,
                                imageFormat = imageFormat,
                                quality = quality,
                            ),
                        ),
                        keepOriginalMetadata = false,
                        oneTimeSaveLocationUri = oneTimeSaveLocationUri,
                    )
                } else {
                    SaveResult.Error.Exception(Throwable("Failed to load mesh gradient"))
                }
                onComplete(result.onSuccess(::registerSave))
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun cacheSelected(
        onComplete: (Uri) -> Unit,
    ) {
        val uri = selectedUri ?: return
        savingJob = componentScope.launch {
            _isSaving.value = true
            try {
                val bitmap = imageGetter.getImage(data = uri.toString(), originalSize = true)
                if (bitmap != null) {
                    shareProvider.cacheImage(
                        image = bitmap,
                        imageInfo = ImageInfo(
                            width = bitmap.width,
                            height = bitmap.height,
                            imageFormat = imageFormat,
                            quality = quality,
                        ),
                    )?.toUri()?.let(onComplete)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun shareSelected(onComplete: () -> Unit) {
        val uri = selectedUri ?: return
        shareImages(uriList = listOf(uri), onComplete = onComplete)
    }

    fun shareImages(
        uriList: List<Uri>,
        onComplete: () -> Unit,
    ) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            try {
                shareProvider.shareImages(
                    uris = uriList.map { it.toString() },
                    imageLoader = {
                        imageGetter.getImage(it)?.run {
                            image to imageInfo.copy(imageFormat = imageFormat, quality = quality)
                        }
                    },
                    onProgressChange = {},
                )
                onComplete()
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun cancelSaving() {
        savingJob?.cancel()
        savingJob = null
        _isSaving.value = false
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): MeshGradientsComponent
    }
}
