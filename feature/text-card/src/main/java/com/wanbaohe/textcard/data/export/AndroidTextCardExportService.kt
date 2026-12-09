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

package com.wanbaohe.textcard.data.export

import android.graphics.Bitmap
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.logger.makeLog
import com.wanbaohe.textcard.domain.SavedTextCardImage
import com.wanbaohe.textcard.domain.TextCardExportResult
import com.wanbaohe.textcard.domain.TextCardExportService
import com.wanbaohe.textcard.domain.TextCardExportRenderer
import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.model.TextCardExportFormat
import com.wanbaohe.textcard.domain.model.TextCardOutputMode
import com.wanbaohe.textcard.domain.model.TextCardRenderState
import com.wanbaohe.textcard.domain.model.withAnnotations
import com.wanbaohe.textcard.domain.render.TextCardLayout
import com.wanbaohe.textcard.domain.render.TextCardLayoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import javax.inject.Inject
import kotlin.coroutines.coroutineContext

class AndroidTextCardExportService @Inject internal constructor(
    private val exportRenderer: TextCardExportRenderer,
    private val imageCompressor: ImageCompressor<Bitmap>,
    private val fileController: FileController,
    private val shareProvider: ImageShareProvider<Bitmap>,
) : TextCardExportService {

    override suspend fun export(
        document: TextCardDocument,
        layout: TextCardLayout,
        pageIndices: Set<Int>?,
    ): TextCardExportResult {
        val annotatedLayout = layout.withAnnotations(document)
        val states = selectStates(document, annotatedLayout, pageIndices)
        val format = document.exportFormat.toImageFormat()
        val timestamp = System.currentTimeMillis()
        val saved = mutableListOf<SavedTextCardImage>()
        val failed = mutableListOf<Int>()
        var firstError: String? = null
        states.forEachIndexed { position, indexedState ->
            coroutineContext.ensureActive()
            val index = indexedState.index
            val page = index + 1
            try {
                val rendered = render(document, annotatedLayout, indexedState)
                try {
                    val imageInfo = ImageInfo(
                        width = rendered.width,
                        height = rendered.height,
                        quality = Quality.Base(document.exportQuality),
                        imageFormat = format,
                    )
                    val bytes = imageCompressor.compressAndTransform(rendered, imageInfo)
                    val result = fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = imageInfo,
                            originalUri = "text_card",
                            sequenceNumber = position.takeIf { states.size > 1 },
                            filename = "TextCard_${timestamp}_p${page.toString().padStart(2, '0')}",
                            data = bytes,
                        ),
                        keepOriginalMetadata = false,
                        oneTimeSaveLocationUri = null,
                    )
                    if (result is SaveResult.Success) {
                        saved += SavedTextCardImage(
                            page = page,
                            uri = result.fileUri.orEmpty(),
                            fileName = result.fileName.orEmpty(),
                            savingPath = result.savingPath.orEmpty(),
                        )
                    } else {
                        failed += page
                        if (firstError == null) {
                            firstError = (result as? SaveResult.Error.Exception)?.throwable?.message
                                ?: "Failed to save page $page"
                        }
                    }
                } finally {
                    rendered.recycle()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                failure.makeLog("TextCardExport")
                failed += page
                if (firstError == null) {
                    firstError = failure.message ?: failure::class.simpleName
                }
            }
        }
        return TextCardExportResult(
            saved = saved,
            failedPages = failed,
            errorMessage = firstError,
        )
    }

    override suspend fun share(
        document: TextCardDocument,
        layout: TextCardLayout,
        pageIndices: Set<Int>?,
    ) {
        val annotatedLayout = layout.withAnnotations(document)
        val states = selectStates(document, annotatedLayout, pageIndices)
        val format = document.exportFormat.toImageFormat()
        val timestamp = System.currentTimeMillis()
        val uris = states.map { indexedState ->
            coroutineContext.ensureActive()
            val rendered = render(document, annotatedLayout, indexedState)
            try {
                shareProvider.cacheImage(
                    image = rendered,
                    imageInfo = ImageInfo(
                        width = rendered.width,
                        height = rendered.height,
                        quality = Quality.Base(document.exportQuality),
                        imageFormat = format,
                    ),
                    filename = "TextCard_${timestamp}_p${indexedState.index + 1}",
                ) ?: error("Could not cache card for sharing")
            } finally {
                rendered.recycle()
            }
        }
        shareProvider.shareUris(uris)
    }

    private suspend fun render(
        document: TextCardDocument,
        layout: TextCardLayout,
        state: IndexedValue<TextCardRenderState>,
    ): Bitmap = if (document.outputMode == TextCardOutputMode.LongImage &&
        document.requiresStitchedLongImage
    ) {
        renderStitchedPages(layout.pages)
    } else {
        exportRenderer.render(state.value)
    }

    private suspend fun renderStitchedPages(pages: List<TextCardRenderState>): Bitmap {
        val width = pages.first().canvas.width
        val height = pages.sumOf { it.canvas.height }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = android.graphics.Canvas(bitmap)
            var offsetY = 0
            pages.forEach { page ->
                coroutineContext.ensureActive()
                val rendered = exportRenderer.render(page)
                try {
                    canvas.drawBitmap(rendered, 0f, offsetY.toFloat(), null)
                    offsetY += rendered.height
                } finally {
                    rendered.recycle()
                }
            }
            return bitmap
        } catch (failure: Throwable) {
            bitmap.recycle()
            throw failure
        }
    }

    private fun selectStates(
        document: TextCardDocument,
        layout: TextCardLayout,
        pageIndices: Set<Int>?,
    ) = when (document.outputMode) {
        TextCardOutputMode.Pages -> layout.pages
        TextCardOutputMode.LongImage -> if (document.requiresStitchedLongImage) {
            val height = layout.pages.sumOf { it.canvas.height }
            val width = layout.pages.firstOrNull()?.canvas?.width ?: 0
            if (height > TextCardDocument.MAX_LONG_IMAGE_SIDE ||
                width.toLong() * height > TextCardDocument.MAX_LONG_IMAGE_PIXELS
            ) {
                throw TextCardLayoutException.LongImageTooLarge(height)
            }
            layout.pages.take(1)
        } else {
            listOf(
                layout.longImage ?: throw TextCardLayoutException.LongImageTooLarge(
                    layout.longImageRequiredHeight ?: 0
                )
            )
        }
    }.withIndex().filter { indexed ->
        pageIndices == null || indexed.index in pageIndices
    }.also { selected ->
        check(selected.isNotEmpty()) { "There is no card page to export" }
    }
}

private fun TextCardExportFormat.toImageFormat(): ImageFormat = when (this) {
    TextCardExportFormat.Jpg -> ImageFormat.Jpg
    TextCardExportFormat.Png -> ImageFormat.Png.Lossless
    TextCardExportFormat.Webp -> ImageFormat.Webp.Lossy
}
