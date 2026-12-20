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

package com.wanbaohe.wallpapersexport.presentation.screenLogic

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.core.R as OneBoxRes
import com.shifenmiao.model.image.ImageViewerInfo
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.saving.model.onSuccess
import com.t8rin.imagetoolbox.core.domain.utils.ListUtils.toggle
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.wallpapersexport.domain.BingWallpaperService
import com.wanbaohe.wallpapersexport.domain.WallpapersProvider
import com.wanbaohe.wallpapersexport.domain.model.BingWallpaperOrientation
import com.wanbaohe.wallpapersexport.domain.model.BingWallpapersState
import com.wanbaohe.wallpapersexport.domain.model.WallpapersResult
import com.wanbaohe.wallpapersexport.domain.model.filterByCategory
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import java.util.Locale

class WallpapersExportComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val fileController: FileController,
    private val imageGetter: ImageGetter<Bitmap>,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val imageCompressor: ImageCompressor<Bitmap>,
    private val wallpapersProvider: WallpapersProvider,
    private val bingWallpaperService: BingWallpaperService,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _imageFormat = mutableStateOf<ImageFormat>(ImageFormat.Png.Lossless)
    val imageFormat by _imageFormat

    private val _quality = mutableStateOf<Quality>(Quality.Base())
    val quality by _quality

    private val _wallpapersState: MutableState<WallpapersResult> =
        mutableStateOf(WallpapersResult.Loading)
    val wallpapersState: WallpapersResult by _wallpapersState

    private val _bingWallpapersState: MutableState<BingWallpapersState> =
        mutableStateOf(BingWallpapersState.Loading)
    val bingWallpapersState: BingWallpapersState by _bingWallpapersState

    private val _bingOrientation: MutableState<BingWallpaperOrientation> =
        mutableStateOf(BingWallpaperOrientation.PORTRAIT)
    val bingOrientation: BingWallpaperOrientation by _bingOrientation

    private val _bingCategoryId = mutableStateOf<String?>(null)
    val bingCategoryId: String? by _bingCategoryId

    private val _bingWallpapersRefreshing = mutableStateOf(false)
    val bingWallpapersRefreshing: Boolean by _bingWallpapersRefreshing

    private var bingWallpapersRequestId = 0L

    private val failedPortraitIds = mutableSetOf<String>()

    private var switchToLoading = true

    val wallpapers get() = (wallpapersState as? WallpapersResult.Success)?.wallpapers.orEmpty()

    private val _selectedImages: MutableState<List<Int>> = mutableStateOf(emptyList())
    val selectedImages: List<Int> by _selectedImages

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving by _isSaving

    private val _done: MutableState<Int> = mutableIntStateOf(0)
    val done by _done

    private val _left: MutableState<Int> = mutableIntStateOf(-1)
    val left by _left

    private var savingJob: Job? by smartJob {
        _isSaving.update { false }
    }

    private var wallpapersJob: Job? by smartJob()
    private var bingWallpapersJob: Job? by smartJob()

    fun loadBingWallpapers(
        locale: Locale,
        forceRefresh: Boolean = false,
    ) {
        val requestId = ++bingWallpapersRequestId
        val previousSuccess = _bingWallpapersState.value as? BingWallpapersState.Success
        _bingWallpapersRefreshing.update { previousSuccess != null }
        if (previousSuccess == null) {
            _bingWallpapersState.value = BingWallpapersState.Loading
        }
        bingWallpapersJob = componentScope.launch {
            try {
                bingWallpaperService.fetchRecentWallpapers(
                    locale = locale,
                    forceRefresh = forceRefresh,
                ).onSuccess { catalog ->
                    if (requestId == bingWallpapersRequestId) {
                        failedPortraitIds.clear()
                        if (catalog.categories.none { it.id == _bingCategoryId.value }) {
                            _bingCategoryId.update { null }
                        }
                        _bingWallpapersState.value = BingWallpapersState.Success(
                            wallpapers = catalog.wallpapers,
                            categories = catalog.categories,
                        )
                    }
                }.onFailure { error ->
                    if (requestId == bingWallpapersRequestId) {
                        if (previousSuccess == null) {
                            _bingWallpapersState.value = BingWallpapersState.Error(error.message)
                        } else {
                            AppToastHost.showFailureToast(OneBoxRes.string.bing_wallpapers_load_failed)
                        }
                    }
                }
            } finally {
                if (requestId == bingWallpapersRequestId) {
                    _bingWallpapersRefreshing.update { false }
                }
            }
        }
    }

    fun toggleBingOrientation() {
        _bingOrientation.update { current ->
            when (current) {
                BingWallpaperOrientation.PORTRAIT -> BingWallpaperOrientation.LANDSCAPE
                BingWallpaperOrientation.LANDSCAPE -> BingWallpaperOrientation.PORTRAIT
            }
        }
    }

    fun setBingCategory(categoryId: String?) {
        _bingCategoryId.update { categoryId }
    }

    fun markPortraitVariantFailed(wallpaperId: String) {
        failedPortraitIds.add(wallpaperId)
    }

    fun openBingWallpaperInViewer(wallpaperId: String) {
        val items = (bingWallpapersState as? BingWallpapersState.Success)
            ?.wallpapers
            .orEmpty()
            .filterByCategory(bingCategoryId)
        val index = items.indexOfFirst { it.id == wallpaperId }
        if (index < 0) return
        val urls = items.map { wallpaper ->
            wallpaper.fullUrl(
                orientation = bingOrientation,
                portraitFallback = wallpaper.id in failedPortraitIds,
            )
        }
        onNavigate(
            Screen.ImageViewer(
                imageViewerInfo = ImageViewerInfo(
                    images = urls,
                    initialIndex = index,
                )
            )
        )
    }

    fun loadWallpapers() {
        wallpapersJob = componentScope.launch {
            if (switchToLoading) _wallpapersState.value = WallpapersResult.Loading

            _wallpapersState.value = wallpapersProvider.getWallpapers().also { result ->
                val success = result is WallpapersResult.Success
                if (!success) {
                    _selectedImages.update { emptyList() }
                }
                if (switchToLoading && success) {
                    _selectedImages.update {
                        result.wallpapers.mapIndexedNotNull { index, wallpaper ->
                            index.takeIf { wallpaper.imageUri != null }
                        }
                    }
                }
                switchToLoading = !success
            }
        }
    }

    fun saveBitmaps(
        oneTimeSaveLocationUri: String?,
        onResult: (List<SaveResult>) -> Unit
    ) {
        savingJob = componentScope.launch {
            _isSaving.update { true }

            val results = mutableListOf<SaveResult>()
            val uris = wallpapers.mapIndexedNotNull { index, wallpaper ->
                wallpaper.imageUri?.takeIf { index in selectedImages }
            }

            _done.value = 0
            _left.value = uris.size

            uris.forEach { url ->
                imageGetter.getImage(data = url)?.let { bitmap ->
                    fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = ImageInfo(
                                width = bitmap.width,
                                height = bitmap.height,
                                imageFormat = imageFormat,
                                quality = quality
                            ),
                            originalUri = "_",
                            sequenceNumber = null,
                            data = imageCompressor.compress(
                                image = bitmap,
                                imageFormat = imageFormat,
                                quality = quality
                            )
                        ),
                        keepOriginalMetadata = false,
                        oneTimeSaveLocationUri = oneTimeSaveLocationUri
                    )
                }?.let(results::add) ?: results.add(
                    SaveResult.Error.Exception(Throwable())
                )
                _done.value++
            }
            onResult(results.onSuccess(::registerSave))
            _isSaving.update { false }
        }
    }

    fun performSharing(onComplete: () -> Unit) {
        cacheImages { uris ->
            componentScope.launch {
                shareProvider.shareUris(uris.map { it.toString() })
                onComplete()
            }
        }
    }

    fun cacheImages(
        onComplete: (List<Uri>) -> Unit
    ) {
        _isSaving.value = false
        savingJob?.cancel()
        savingJob = componentScope.launch {
            _isSaving.value = true

            val uris = wallpapers.mapIndexedNotNull { index, wallpaper ->
                wallpaper.imageUri?.takeIf { index in selectedImages }
            }

            _done.value = 0
            _left.value = uris.size

            onComplete(
                uris.mapNotNull {
                    val image = imageGetter.getImage(data = it) ?: return@mapNotNull null

                    shareProvider.cacheImage(
                        image = image,
                        imageInfo = ImageInfo(
                            width = image.width,
                            height = image.height,
                            imageFormat = imageFormat,
                            quality = quality
                        )
                    )?.toUri()
                }
            )
            _isSaving.value = false
        }
    }

    fun cancelSaving() {
        savingJob?.cancel()
        savingJob = null
        _isSaving.value = false
    }

    fun getFormatForFilenameSelection(): ImageFormat = imageFormat

    fun toggleSelection(position: Int) {
        _selectedImages.update { it.toggle(position) }
    }

    fun setImageFormat(imageFormat: ImageFormat) {
        _imageFormat.update { imageFormat }
    }

    fun setQuality(quality: Quality) {
        _quality.update { quality }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): WallpapersExportComponent
    }
}
