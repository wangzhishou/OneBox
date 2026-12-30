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

package com.wanbaohe.editexif.presentation.screenLogic

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImageScaler
import com.t8rin.imagetoolbox.core.domain.image.Metadata
import com.t8rin.imagetoolbox.core.domain.image.ShareProvider
import com.t8rin.imagetoolbox.core.domain.image.clearAllAttributes
import com.t8rin.imagetoolbox.core.domain.image.clearAttribute
import com.t8rin.imagetoolbox.core.domain.image.clearAttributes
import com.t8rin.imagetoolbox.core.domain.image.toMap
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.MetadataTag
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.FilenameCreator
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.utils.runSuspendCatching
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.editexif.presentation.ExifToolsTab
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

class EditExifComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUri: Uri?,
    @Assisted val initialUris: List<Uri>?,
    @Assisted val initialTab: ExifToolsTab,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val fileController: FileController,
    private val imageGetter: ImageGetter<Bitmap>,
    private val imageScaler: ImageScaler<Bitmap>,
    private val shareProvider: ShareProvider,
    private val filenameCreator: FilenameCreator,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    init {
        debounce {
            when (initialTab) {
                ExifToolsTab.EDIT -> {
                    (initialUri ?: initialUris?.firstOrNull())?.let(::setUri)
                }

                ExifToolsTab.DELETE -> {
                    val urisToLoad = initialUris?.takeIf { it.isNotEmpty() }
                        ?: initialUri?.let(::listOf)
                    urisToLoad?.let {
                        updateDeleteUris(
                            uris = it,
                            onFailure = {},
                        )
                    }
                }
            }
        }
    }

    // --- 编辑 EXIF（单图）状态 ---

    private val _exif: MutableState<Metadata?> = mutableStateOf(null)
    val exif by _exif

    private val _imageFormat: MutableState<ImageFormat> = mutableStateOf(ImageFormat.Default)
    val imageFormat by _imageFormat

    private val _uri: MutableState<Uri> = mutableStateOf(Uri.EMPTY)
    val uri: Uri by _uri

    // --- 批量删除 EXIF（多图）状态 ---

    private val _deleteUris = mutableStateOf<List<Uri>?>(null)
    val deleteUris by _deleteUris

    private val _deleteBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val deleteBitmap: Bitmap? by _deleteBitmap

    private val _deletePreviewBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val deletePreviewBitmap: Bitmap? by _deletePreviewBitmap

    private val _selectedDeleteUri: MutableState<Uri?> = mutableStateOf(null)
    val selectedDeleteUri by _selectedDeleteUri

    private val _selectedDeleteTags: MutableState<List<MetadataTag>> = mutableStateOf(emptyList())
    val selectedDeleteTags by _selectedDeleteTags

    private val _currentDeleteTags: MutableState<Set<MetadataTag>> = mutableStateOf(emptySet())
    val currentDeleteTags by _currentDeleteTags

    private val _done: MutableState<Int> = mutableIntStateOf(0)
    val done by _done

    // --- 共享保存状态 ---

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving by _isSaving

    private var savingJob: Job? by smartJob {
        _isSaving.update { false }
    }

    // --- 编辑 EXIF 操作 ---

    fun saveBitmap(
        oneTimeSaveLocationUri: String?,
        onComplete: (result: SaveResult) -> Unit,
    ) {
        savingJob = componentScope.launch {
            _isSaving.update { true }
            runSuspendCatching {
                imageGetter.getImage(uri.toString())
            }.getOrNull()?.let {
                val result = fileController.save(
                    ImageSaveTarget(
                        imageInfo = it.imageInfo,
                        originalUri = uri.toString(),
                        sequenceNumber = null,
                        metadata = exif,
                        data = ByteArray(0),
                        readFromUriInsteadOfData = true
                    ),
                    keepOriginalMetadata = false,
                    oneTimeSaveLocationUri = oneTimeSaveLocationUri
                )

                onComplete(result.onSuccess(::registerSave))
            }
            _isSaving.update { false }
        }
    }

    fun setUri(uri: Uri) {
        _uri.update { uri }
        componentScope.launch {
            imageGetter.getImage(uri.toString())?.let {
                _exif.value = it.metadata
                _imageFormat.value = it.imageInfo.imageFormat
            }
        }
    }

    fun shareBitmap(onComplete: () -> Unit) {
        cacheCurrentImage {
            componentScope.launch {
                shareProvider.shareUris(listOf(it.toString()))
                onComplete()
            }
        }
    }

    fun cacheCurrentImage(onComplete: (Uri) -> Unit) {
        savingJob = componentScope.launch {
            _isSaving.update { true }
            imageGetter.getImage(
                uri.toString()
            )?.let {
                shareProvider.cacheData(
                    writeData = { w ->
                        w.writeBytes(
                            fileController.readBytes(uri.toString())
                        )
                    },
                    filename = filenameCreator.constructImageFilename(
                        saveTarget = ImageSaveTarget(
                            imageInfo = it.imageInfo.copy(originalUri = uri.toString()),
                            originalUri = uri.toString(),
                            metadata = exif,
                            sequenceNumber = null,
                            data = ByteArray(0)
                        )
                    )
                )?.let { cachedUri ->
                    fileController.writeMetadata(
                        imageUri = cachedUri,
                        metadata = exif
                    )
                    onComplete(cachedUri.toUri())
                }
            }
            _isSaving.update { false }
        }
    }

    fun clearExif() {
        updateExif(_exif.value?.clearAllAttributes())
    }

    private fun updateExif(metadata: Metadata?) {
        _exif.update { metadata }
        registerChanges()
    }

    fun removeExifTag(tag: MetadataTag) {
        updateExif(_exif.value?.clearAttribute(tag))
    }

    fun updateExifByTag(
        tag: MetadataTag,
        value: String,
    ) {
        updateExif(_exif.value?.setAttribute(tag, value))
    }

    // --- 批量删除 EXIF 操作 ---

    /** 切换页签时把当前已选图片带入目标页签,避免双 tab 各自重复选图。 */
    fun carrySelectionTo(target: ExifToolsTab) {
        when (target) {
            ExifToolsTab.EDIT -> if (_uri.value == Uri.EMPTY) {
                (selectedDeleteUri ?: deleteUris?.firstOrNull())?.let(::setUri)
            }

            ExifToolsTab.DELETE -> if (deleteUris.isNullOrEmpty() && _uri.value != Uri.EMPTY) {
                updateDeleteUris(uris = listOf(_uri.value), onFailure = {})
            }
        }
    }

    fun updateDeleteUris(
        uris: List<Uri>?,
        onFailure: (Throwable) -> Unit
    ) {
        _deleteUris.value = null
        _deleteUris.value = uris
        uris?.firstOrNull()?.let {
            registerChanges()
            updateSelectedDeleteUri(it, onFailure)
        }
    }

    fun updateDeleteUrisSilently(removedUri: Uri) {
        componentScope.launch {
            val currentList = _deleteUris.value
            if (_selectedDeleteUri.value == removedUri) {
                val index = currentList?.indexOf(removedUri) ?: -1
                val nextUri = if (index == 0) {
                    currentList?.getOrNull(1)
                } else {
                    currentList?.getOrNull(index - 1)
                }
                if (nextUri != null) {
                    _selectedDeleteUri.value = nextUri
                    imageGetter.getImage(nextUri.toString(), originalSize = false)?.let {
                        _currentDeleteTags.value = it.metadata?.toMap()?.keys ?: emptySet()
                        _deleteBitmap.value = it.image
                    }
                } else {
                    _selectedDeleteUri.value = null
                    _deleteBitmap.value = null
                    _deletePreviewBitmap.value = null
                    _currentDeleteTags.value = emptySet()
                }
            }
            _deleteUris.value = currentList?.toMutableList()?.apply {
                remove(removedUri)
            }
        }
    }

    private fun updateDeleteBitmap(bitmap: Bitmap?) {
        componentScope.launch {
            _isImageLoading.value = true
            _deleteBitmap.value = bitmap
            _deletePreviewBitmap.value = imageScaler.scaleUntilCanShow(bitmap)
            delay(500)
            _isImageLoading.value = false
        }
    }

    fun updateSelectedDeleteUri(
        uri: Uri,
        onFailure: (Throwable) -> Unit = {}
    ) = componentScope.launch {
        _isImageLoading.value = true
        _selectedDeleteUri.value = uri
        imageGetter.getImageAsync(
            uri = uri.toString(),
            originalSize = false,
            onGetImage = {
                _currentDeleteTags.value = it.metadata?.toMap()?.keys ?: emptySet()
                updateDeleteBitmap(it.image)
            },
            onFailure = {
                _isImageLoading.value = false
                onFailure(it)
            }
        )
    }

    fun addDeleteTag(tag: MetadataTag) {
        if (tag in selectedDeleteTags) {
            _selectedDeleteTags.update { it - tag }
        } else {
            _selectedDeleteTags.update { it + tag }
        }
        registerChanges()
    }

    fun clearDeleteTags() {
        _selectedDeleteTags.update { emptyList() }
        registerChanges()
    }

    fun saveDeleteBitmaps(
        oneTimeSaveLocationUri: String?,
        onResult: (List<SaveResult>) -> Unit
    ) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            val results = mutableListOf<SaveResult>()
            _done.value = 0
            deleteUris?.forEach { targetUri ->
                runSuspendCatching {
                    imageGetter.getImage(targetUri.toString())
                }.getOrNull()?.let {
                    val metadata = if (selectedDeleteTags.isNotEmpty()) {
                        it.metadata?.clearAttributes(selectedDeleteTags)
                    } else null

                    results.add(
                        fileController.save(
                            ImageSaveTarget(
                                imageInfo = it.imageInfo,
                                originalUri = targetUri.toString(),
                                sequenceNumber = _done.value,
                                metadata = metadata,
                                data = ByteArray(0),
                                readFromUriInsteadOfData = true
                            ),
                            keepOriginalMetadata = false,
                            oneTimeSaveLocationUri = oneTimeSaveLocationUri
                        )
                    )
                } ?: results.add(
                    SaveResult.Error.Exception(Throwable())
                )

                _done.value += 1
            }
            if (results.isNotEmpty() && results.all { it is SaveResult.Success }) {
                registerSave()
            }
            onResult(results)
            _isSaving.value = false
        }
    }

    fun shareDeleteBitmaps(onComplete: () -> Unit) {
        _isSaving.update { true }
        cacheDeleteImages { uris ->
            savingJob = componentScope.launch {
                shareProvider.shareUris(uris.map(Uri::toString))
                onComplete()
                _isSaving.update { false }
            }
        }
    }

    fun cacheCurrentDeleteImage(onComplete: (Uri) -> Unit) {
        cacheDeleteImages(
            uris = listOfNotNull(selectedDeleteUri),
            onComplete = {
                if (it.isNotEmpty()) onComplete(it.first())
            }
        )
    }

    fun cacheDeleteImages(
        uris: List<Uri>? = this.deleteUris,
        onComplete: (List<Uri>) -> Unit
    ) {
        savingJob = componentScope.launch {
            _isSaving.value = true
            _done.value = 0
            val list = mutableListOf<Uri>()
            uris?.forEach { targetUri ->
                imageGetter.getImage(
                    targetUri.toString()
                )?.let {
                    val metadata = if (selectedDeleteTags.isNotEmpty()) {
                        it.metadata?.clearAttributes(selectedDeleteTags)
                    } else null

                    shareProvider.cacheData(
                        writeData = { w ->
                            w.writeBytes(
                                fileController.readBytes(targetUri.toString())
                            )
                        },
                        filename = filenameCreator.constructImageFilename(
                            saveTarget = ImageSaveTarget(
                                imageInfo = it.imageInfo.copy(originalUri = targetUri.toString()),
                                originalUri = targetUri.toString(),
                                sequenceNumber = done,
                                metadata = metadata,
                                data = ByteArray(0)
                            )
                        )
                    )?.let { cachedUri ->
                        fileController.writeMetadata(
                            imageUri = cachedUri,
                            metadata = metadata
                        )
                        list.add(cachedUri.toUri())
                    }
                }
                _done.value++
            }
            onComplete(list)
            _isSaving.value = false
        }
    }

    fun cancelSaving() {
        savingJob?.cancel()
        savingJob = null
        _isSaving.update { false }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUri: Uri?,
            initialUris: List<Uri>?,
            initialTab: ExifToolsTab,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): EditExifComponent
    }
}
