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

package com.wanbaohe.scanqrcode.presentation.screenLogic

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.model.QrType
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.utils.onResult
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.t8rin.imagetoolbox.core.filters.domain.FilterParamsInteractor
import com.t8rin.imagetoolbox.core.settings.domain.SettingsProvider
import com.t8rin.imagetoolbox.core.settings.domain.model.SettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.model.toUiFont
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.scanqrcode.domain.ImageBarcodeReader
import com.wanbaohe.scanqrcode.presentation.components.QrPreviewParams
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

class ScanQrCodeComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted initialQrCodeContent: String?,
    @Assisted uriToAnalyze: Uri?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val fileController: FileController,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val imageCompressor: ImageCompressor<Bitmap>,
    private val filterParamsInteractor: FilterParamsInteractor,
    private val imageBarcodeReader: ImageBarcodeReader,
    settingsProvider: SettingsProvider,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _params: MutableState<QrPreviewParams> = mutableStateOf(QrPreviewParams.Default)
    val params by _params

    private val _imageFormat: MutableState<ImageFormat> = mutableStateOf(ImageFormat.Png.Lossless)
    val imageFormat: ImageFormat by _imageFormat

    private val _quality: MutableState<Quality> = mutableStateOf(Quality.Base(100))
    val quality: Quality by _quality

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving by _isSaving

    private var savingJob: Job? by smartJob {
        _isSaving.update { false }
    }

    private var settingsState: SettingsState = SettingsState.Default

    private val _mayBeNotScannable = mutableStateOf(false)
    val mayBeNotScannable by _mayBeNotScannable

    private val _isSaveEnabled = mutableStateOf(false)
    val isSaveEnabled by _isSaveEnabled

    init {
        settingsProvider.settingsState.onEach { state ->
            settingsState = state
            _params.update {
                it.copy(
                    descriptionFont = settingsState.font.toUiFont()
                )
            }
        }.launchIn(componentScope)

        initialQrCodeContent?.let { content ->
            updateParams(
                params.copy(
                    content = QrType.Plain(content)
                )
            )
        }

        uriToAnalyze?.let(::readBarcodeFromImage)
    }

    fun setImageFormat(imageFormat: ImageFormat) {
        _imageFormat.update { imageFormat }
    }

    fun setQuality(quality: Quality) {
        _quality.update { quality }
    }

    fun saveBitmap(
        bitmap: Bitmap,
        oneTimeSaveLocationUri: String?,
        onComplete: (saveResult: SaveResult) -> Unit
    ) {
        savingJob = componentScope.launch {
            _isSaving.update { true }
            val imageInfo = ImageInfo(
                width = bitmap.width,
                height = bitmap.height,
                quality = quality,
                imageFormat = imageFormat
            )
            onComplete(
                fileController.save(
                    saveTarget = ImageSaveTarget(
                        imageInfo = imageInfo,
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
                ).onSuccess(::registerSave)
            )
            _isSaving.update { false }
        }
    }

    fun cacheBitmap(
        bitmap: Bitmap,
        onComplete: (Uri) -> Unit
    ) {
        savingJob = componentScope.launch {
            _isSaving.update { true }
            val imageInfo = ImageInfo(
                width = bitmap.width,
                height = bitmap.height,
                quality = quality,
                imageFormat = imageFormat
            )
            shareProvider.cacheImage(
                image = bitmap,
                imageInfo = imageInfo
            )?.let { uri ->
                onComplete(uri.toUri())
            }
            _isSaving.update { false }
        }
    }

    fun shareBitmap(
        bitmap: Bitmap,
        onComplete: () -> Unit
    ) {
        cacheBitmap(bitmap) { uri ->
            componentScope.launch {
                shareProvider.shareUri(
                    uri = uri.toString(),
                    onComplete = onComplete
                )
            }
        }
    }

    fun cancelSaving() {
        savingJob?.cancel()
        savingJob = null
        _isSaving.value = false
    }

    fun resetParams() {
        _params.update {
            QrPreviewParams.Default.copy(
                descriptionFont = settingsState.font.toUiFont()
            )
        }
        _mayBeNotScannable.value = false
        _isSaveEnabled.value = false
    }

    fun processFilterTemplateFromQrContent(
        onSuccess: (filterName: String, filtersCount: Int) -> Unit
    ) {
        componentScope.launch {
            if (filterParamsInteractor.isValidTemplateFilter(params.content.raw)) {
                filterParamsInteractor.addTemplateFilterFromString(
                    string = params.content.raw,
                    onSuccess = onSuccess,
                    onFailure = {}
                )
            }
        }
    }

    fun getFormatForFilenameSelection(): ImageFormat = imageFormat

    fun updateParams(params: QrPreviewParams) {
        val previous = _params.value
        val renderChanged = previous.content != params.content ||
            previous.type != params.type ||
            previous.qrParams != params.qrParams
        _params.update { params }
        if (params.content.raw.isEmpty() || renderChanged) {
            _mayBeNotScannable.value = false
            _isSaveEnabled.value = false
        }
    }

    fun readBarcodeFromImage(
        image: Any,
        onFailure: (Throwable) -> Unit = {}
    ) {
        componentScope.launch {
            imageBarcodeReader
                .readBarcode(image)
                .onSuccess { qrType ->
                    updateParams(
                        params.copy(
                            content = qrType
                        )
                    )
                }
                .onFailure(onFailure)
        }
    }

    /**
     * 仅校验当前已渲染码的可扫描性，不再反写覆盖用户正在编辑的 params.content。
     */
    suspend fun verifyScannability(
        image: Any?
    ) {
        _isSaveEnabled.value = image != null
        if (image == null) {
            _mayBeNotScannable.value = false
            return
        }

        imageBarcodeReader
            .readBarcode(image)
            .onResult { isSuccess ->
                _mayBeNotScannable.value = !isSuccess
            }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialQrCodeContent: String?,
            uriToAnalyze: Uri?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): ScanQrCodeComponent
    }
}
