/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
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

package com.wanbaohe.pickcolor.study

import android.graphics.Bitmap
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import dagger.Lazy
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal enum class Output { SAVE, SHARE, COPY, EDIT }

internal sealed interface ExportResult {
    data class Saved(val result: SaveResult) : ExportResult
    data class Cached(val uri: String) : ExportResult
    data object Shared : ExportResult
}

internal class StudyExportService @Inject constructor(
    private val compressor: Lazy<ImageCompressor<Bitmap>>,
    private val storage: Lazy<FileController>,
    private val sharing: Lazy<ImageShareProvider<Bitmap>>,
    private val dispatchers: DispatchersHolder,
) {
    suspend fun export(
        source: StudySource,
        study: Study,
        config: ImageExportConfig,
        width: Int,
        action: Output,
        directory: String?,
    ): ExportResult = withContext(dispatchers.defaultDispatcher) {
        val bitmap = StudyRenderer(source, study).render(width)
        try {
            val info = ImageInfo(
                width = bitmap.width, height = bitmap.height,
                imageFormat = config.format, quality = config.toQuality()
            )
            if (action == Output.SAVE) {
                val target = ImageSaveTarget(
                    imageInfo = info,
                    originalUri = "ColorStudy",
                    sequenceNumber = null,
                    overwriteOriginal = false,
                    data = compressor.get().compressAndTransform(bitmap, info)
                )
                ExportResult.Saved(storage.get().save(
                    saveTarget = target,
                    keepOriginalMetadata = false,
                    oneTimeSaveLocationUri = directory
                ))
            } else {
                val provider = sharing.get()
                val uri = checkNotNull(provider.cacheImage(bitmap, info))
                if (action == Output.SHARE) {
                    provider.shareUri(uri, info.imageFormat.mimeType) {}
                    ExportResult.Shared
                } else ExportResult.Cached(uri)
            }
        } finally {
            bitmap.recycle()
        }
    }
}
