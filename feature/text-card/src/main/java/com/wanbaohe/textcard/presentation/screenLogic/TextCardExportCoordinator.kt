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
 */

package com.wanbaohe.textcard.presentation.screenLogic

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.net.toUri
import com.shifenmiao.common.creation.BackgroundHandoffBus
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.utils.appContext
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.core.ui.widget.other.ToastDuration
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.data.service.DefaultTextCardService
import com.wanbaohe.textcard.domain.TextCardExportRenderer
import com.wanbaohe.textcard.domain.TextCardExportService
import com.wanbaohe.textcard.domain.model.BackgroundSpec
import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.model.TextCardOutputMode
import com.wanbaohe.textcard.domain.model.withAnnotations
import com.wanbaohe.textcard.domain.render.TextCardLayout
import com.wanbaohe.textcard.domain.render.TextCardLayoutEngine
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * 导出、分享与背景高级编辑协调器：与 [DefaultTextCardService] 复用统一的导出日志口径。
 */
internal class TextCardExportCoordinator(
    private val scope: CoroutineScope,
    private val defaultDispatcher: CoroutineContext,
    private val exportRenderer: TextCardExportRenderer,
    private val exportService: TextCardExportService,
    private val textCardService: DefaultTextCardService,
    private val layoutEngine: TextCardLayoutEngine,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val backgroundHandoffBus: BackgroundHandoffBus,
    private val document: () -> TextCardDocument,
    private val layout: () -> TextCardLayout?,
    private val currentPage: () -> Int,
    private val requireDownloadedStationery: suspend (TextCardDocument) -> TextCardDocument,
    private val onBackgroundFromHandoff: (BackgroundSpec.Image) -> Unit,
    private val onNavigate: (Screen) -> Unit,
    private val onRegisterSave: () -> Unit,
) {

    private val _isSaving = mutableStateOf(false)
    val isSaving: Boolean by _isSaving

    private val _isPreparingHandoff = mutableStateOf(false)
    val isPreparingHandoff: Boolean by _isPreparingHandoff

    private var handoffJob: Job? = null
    private var activeHandoffId: String? = null
    private var exportJob: Job? by smartJob {
        _isSaving.update { false }
    }

    fun observeHandoff() {
        scope.launch {
            backgroundHandoffBus.result.collect { result ->
                val requestId = activeHandoffId
                if (requestId != null && result?.id == requestId) {
                    val uri = backgroundHandoffBus.consumeResult(requestId)
                    activeHandoffId = null
                    if (uri != null) onBackgroundFromHandoff(BackgroundSpec.Image(uri))
                }
            }
        }
        scope.launch {
            backgroundHandoffBus.request.collect { request ->
                if (request == null && backgroundHandoffBus.result.value == null) {
                    activeHandoffId = null
                }
            }
        }
    }

    fun saveCard(currentPageOnly: Boolean = false) {
        val snapshot = document()
        if (_isSaving.value || !snapshot.hasContent) return
        val pageIndices = snapshot.exportPageIndices(currentPage(), currentPageOnly)
        exportJob = scope.launch {
            _isSaving.value = true
            try {
                val exportDocument = requireDownloadedStationery(snapshot)
                val currentLayout = withContext(defaultDispatcher) {
                    layoutEngine.layout(exportDocument).withAnnotations(exportDocument)
                }
                val result = exportService.export(exportDocument, currentLayout, pageIndices)
                if (result.saved.isNotEmpty()) {
                    val first = result.saved.first()
                    textCardService.recordExportLog(result, actorType = "USER")
                    AppToastHost.showFileSuccessToast(
                        uri = first.uri.takeIf(String::isNotBlank)?.toUri(),
                        message = textCardService.formatSaveOutcomeMessage(result),
                    )
                    AppToastHost.showConfetti()
                    onRegisterSave()
                }
                if (result.saved.isEmpty() && !result.errorMessage.isNullOrBlank()) {
                    AppToastHost.showFailureToast(result.errorMessage)
                } else if (result.failedPages.isNotEmpty()) {
                    AppToastHost.showToast(
                        message = appContext.getString(
                            R.string.textcard_export_partial_failure,
                            result.failedPages.size,
                        ),
                        icon = Icons.Outlined.LineInfo,
                        duration = ToastDuration.Long,
                    )
                } else if (result.saved.isEmpty()) {
                    AppToastHost.showToast(
                        message = appContext.getString(R.string.textcard_save_failed),
                        icon = Icons.Outlined.LineInfo,
                        duration = ToastDuration.Short,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                AppToastHost.showFailureToast(error)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun shareCard(currentPageOnly: Boolean = false) {
        val snapshot = document()
        if (_isSaving.value || !snapshot.hasContent) return
        val pageIndices = snapshot.exportPageIndices(currentPage(), currentPageOnly)
        exportJob = scope.launch {
            _isSaving.value = true
            try {
                val exportDocument = requireDownloadedStationery(snapshot)
                val currentLayout = withContext(defaultDispatcher) {
                    layoutEngine.layout(exportDocument).withAnnotations(exportDocument)
                }
                exportService.share(exportDocument, currentLayout, pageIndices)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                AppToastHost.showFailureToast(appContext.getString(R.string.textcard_share_failed))
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun cancelSaving() {
        exportJob = null
    }

    fun startBackgroundHandoff() {
        if (_isPreparingHandoff.value || activeHandoffId != null) return
        val snapshot = document()
        handoffJob?.cancel()
        handoffJob = scope.launch {
            _isPreparingHandoff.value = true
            try {
                val state = withContext(defaultDispatcher) {
                    layoutEngine.layout(snapshot).pages.first().copy(textBlocks = emptyList())
                }
                val rendered = withContext(defaultDispatcher) { exportRenderer.render(state) }
                val uri = try {
                    shareProvider.cacheImage(
                        image = rendered,
                        imageInfo = ImageInfo(
                            width = rendered.width,
                            height = rendered.height,
                            imageFormat = ImageFormat.Png.Lossless,
                        ),
                    ) ?: error("Could not cache the background")
                } finally {
                    rendered.recycle()
                }
                val request = BackgroundHandoffBus.Request(
                    id = UUID.randomUUID().toString(),
                    width = snapshot.canvas.width,
                    height = snapshot.canvas.height,
                )
                activeHandoffId = request.id
                backgroundHandoffBus.begin(request)
                onNavigate(Screen.MarkupLayers(uri = uri.toUri(), handoffId = request.id))
            } catch (cancelled: CancellationException) {
                activeHandoffId = null
                throw cancelled
            } catch (error: Throwable) {
                activeHandoffId = null
                AppToastHost.showFailureToast(error)
            } finally {
                _isPreparingHandoff.value = false
            }
        }
    }

    suspend fun renderExportEstimate(): Bitmap? {
        val currentLayout = layout() ?: return null
        val state = if (document().outputMode == TextCardOutputMode.LongImage &&
            !document().requiresStitchedLongImage
        ) {
            currentLayout.longImage ?: currentLayout.pages.getOrNull(currentPage())
        } else {
            currentLayout.pages.getOrNull(currentPage()) ?: currentLayout.pages.firstOrNull()
        }
        return state?.let { exportRenderer.renderThumbnail(it, maxSide = 512) }
    }

    private fun TextCardDocument.exportPageIndices(
        currentPage: Int,
        currentPageOnly: Boolean,
    ): Set<Int>? = if (currentPageOnly && outputMode == TextCardOutputMode.Pages) {
        setOf(currentPage)
    } else null
}
