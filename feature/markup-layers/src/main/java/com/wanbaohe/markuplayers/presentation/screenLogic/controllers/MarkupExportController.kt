/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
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

package com.wanbaohe.markuplayers.presentation.screenLogic.controllers

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.net.toUri
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.data.recipe.MarkupExportEncoder
import com.wanbaohe.markuplayers.presentation.export.ExportResolution
import com.wanbaohe.markuplayers.presentation.export.ExportSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 导出、保存、分享与剪贴板缓存领域协作者。
 */
internal class MarkupExportController(
    private val scope: CoroutineScope,
    private val fileController: FileController,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val exportEncoder: MarkupExportEncoder,
    private val isSavingState: MutableState<Boolean>,
    private val renderResultBitmap: suspend () -> Bitmap?,
    private val onReportFailure: (Throwable) -> Unit,
    private val onRegisterSave: (SaveResult.Success) -> Unit,
    private val onRecordRecentAccess: (Uri, String?) -> Unit,
    private val onDocumentChanged: () -> Unit,
    private val onRegisterChanges: () -> Unit,
) {
    private val _imageFormat = mutableStateOf(ImageFormat.Default)
    val imageFormat: ImageFormat by _imageFormat

    private val _saveExif = mutableStateOf(false)
    val saveExif: Boolean by _saveExif

    private val _exportSettings = mutableStateOf(ExportSettings())
    val exportSettings: ExportSettings by _exportSettings

    var savingJob: Job? = null
        private set

    fun applyFromDocument(settings: ExportSettings, saveExif: Boolean) {
        _exportSettings.value = settings
        _imageFormat.value = settings.format
        _saveExif.value = saveExif
    }

    fun applyFormat(format: ImageFormat) {
        _imageFormat.value = format
        _exportSettings.value = _exportSettings.value.copy(format = format)
    }

    fun updateExportSettings(settings: ExportSettings) {
        if (settings == _exportSettings.value) return
        _exportSettings.value = settings
        _imageFormat.value = settings.format
        onDocumentChanged()
    }

    fun setImageFormat(format: ImageFormat) {
        _imageFormat.value = format
        onRegisterChanges()
    }

    fun setSaveExif(enabled: Boolean) {
        _saveExif.value = enabled
        onDocumentChanged()
    }

    fun resultImageInfo(bitmap: Bitmap): ImageInfo =
        _exportSettings.value.toImageInfo(bitmap.width, bitmap.height).copy(
            width = bitmap.width,
            height = bitmap.height
        )

    fun saveBitmap(
        sourceUri: String?,
        currentUri: Uri?,
        canOverwriteOriginal: Boolean,
        oneTimeSaveLocationUri: String?,
        onComplete: (SaveResult) -> Unit,
    ) {
        if (isSavingState.value) return
        savingJob = scope.launch {
            isSavingState.value = true
            val rendered = renderResultBitmap()
            if (rendered == null) {
                AppToastHost.showFailureToast(R.string.markup_export_failed_no_image)
                isSavingState.value = false
                return@launch
            }
            val settings = _exportSettings.value
            val encoded = try {
                exportEncoder.encodeForExport(
                    image = rendered,
                    settings = settings.copy(resolution = ExportResolution.Original)
                )
            } catch (cancellation: CancellationException) {
                isSavingState.value = false
                throw cancellation
            } catch (failure: Exception) {
                onReportFailure(failure)
                isSavingState.value = false
                return@launch
            }
            val imageInfo = encoded.imageInfo
            val overwrite = !settings.saveCopy && canOverwriteOriginal
            val saveResult = fileController.save(
                saveTarget = ImageSaveTarget(
                    imageInfo = imageInfo,
                    originalUri = if (overwrite) {
                        sourceUri.orEmpty()
                    } else {
                        currentUri?.toString().orEmpty()
                    },
                    sequenceNumber = null,
                    data = encoded.data,
                    overwriteOriginal = overwrite
                ),
                keepOriginalMetadata = _saveExif.value,
                oneTimeSaveLocationUri = oneTimeSaveLocationUri
            ).onSuccess(onRegisterSave)
            onComplete(saveResult)
            if (saveResult is SaveResult.Success) {
                saveResult.fileUri?.let { onRecordRecentAccess(it.toUri(), saveResult.fileName) }
                if (_exportSettings.value.shareAfterSave) {
                    shareProvider.shareImage(
                        image = rendered,
                        imageInfo = imageInfo,
                        onComplete = {}
                    )
                }
            }
            isSavingState.value = false
        }
    }

    fun shareBitmap(onComplete: () -> Unit) {
        if (isSavingState.value) return
        savingJob = scope.launch {
            isSavingState.value = true
            val rendered = renderResultBitmap()
            if (rendered == null) {
                AppToastHost.showFailureToast(R.string.markup_export_failed_no_image)
                isSavingState.value = false
                return@launch
            }
            shareProvider.shareImage(
                image = rendered,
                imageInfo = resultImageInfo(rendered),
                onComplete = onComplete
            )
            isSavingState.value = false
        }
    }

    fun cacheCurrentImage(onComplete: (Uri) -> Unit) {
        if (isSavingState.value) return
        savingJob = scope.launch {
            isSavingState.value = true
            val rendered = renderResultBitmap()
            if (rendered == null) {
                AppToastHost.showFailureToast(R.string.markup_export_failed_no_image)
                isSavingState.value = false
                return@launch
            }
            shareProvider.cacheImage(
                image = rendered,
                imageInfo = resultImageInfo(rendered)
            )?.let { uri ->
                onComplete(uri.toUri())
            }
            isSavingState.value = false
        }
    }

    fun cancelSaving() {
        savingJob?.cancel()
        savingJob = null
        isSavingState.value = false
    }
}
