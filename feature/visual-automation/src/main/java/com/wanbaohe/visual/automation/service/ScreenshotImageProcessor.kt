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

package com.wanbaohe.visual.automation.service

import android.graphics.Bitmap
import com.t8rin.logger.makeLog
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * UI 截图专用图片处理器。
 *
 * ## 与聊天附件管道的关键差异
 *
 * 聊天附件(`FileAnalyzer.processBitmap`)会按 1920px 上限缩放尺寸,因为用户上传的照片
 * 可能是 4K/8K,扔给 LLM 是浪费 token,LLM 看 UI 元素也完全不影响。
 *
 * 但 UI 自动化截图**不能缩尺寸**:
 * - 截图目的是让 AI 根据截图给出**像素坐标**或 Set-of-Mark 编号，保留原始宽高可避免二次缩放误差；
 * - 密集图标、小按钮与编号徽标在原分辨率下识别率更高。
 *
 * 磁盘缓存统一落 [StorageDirectory.UI_AUTOMATION_SCREENSHOTS]（经 [AppStorageRegistry] 管理）。
 */
@Singleton
class ScreenshotImageProcessor @Inject constructor(
    private val storageRegistry: AppStorageRegistry,
) {
    companion object {
        const val DISABLED_MAX_DIMENSION = Int.MAX_VALUE

        const val DEFAULT_TARGET_SIZE_BYTES = 1024L * 1024L // 1MB
        const val DEFAULT_WEBP_QUALITY = 80
        const val MIN_WEBP_QUALITY = 20
        const val QUALITY_STEP = 10
        const val THUMBNAIL_MAX_EDGE = 200
        const val THUMBNAIL_QUALITY = 60
    }

    data class Output(
        /** WebP data URI, e.g. data:image/webp;base64,xxxx */
        val dataUri: String,
        /** 仅 base64,不含 data URI 前缀 */
        val base64: String,
        val mimeType: String = "image/webp",
        val processedSize: Long,
        /** 输出图宽高(若 [preserveOriginalDimension] 为 true 则与输入相同) */
        val processedWidth: Int,
        val processedHeight: Int,
        val cachedFilePath: String?,
        val thumbnailBase64: String?,
    )

    fun process(
        bitmap: Bitmap,
        name: String = "screenshot_${System.currentTimeMillis()}",
        originalSize: Long = 0L,
        targetSizeBytes: Long = DEFAULT_TARGET_SIZE_BYTES,
        initialQuality: Int = DEFAULT_WEBP_QUALITY,
        preserveOriginalDimension: Boolean = true,
        maxDimension: Int = DISABLED_MAX_DIMENSION,
    ): Output {
        val originalWidth = bitmap.width
        val originalHeight = bitmap.height

        val resized = if (!preserveOriginalDimension &&
            (originalWidth > maxDimension || originalHeight > maxDimension)
        ) {
            val scaled = scaleBitmap(bitmap, maxDimension)
            if (scaled !== bitmap) bitmap.recycle()
            scaled
        } else {
            bitmap
        }

        val processedWidth = resized.width
        val processedHeight = resized.height

        var webpBytes = encodeWebP(resized, initialQuality)
        var currentQuality = initialQuality
        while (webpBytes.size > targetSizeBytes && currentQuality > MIN_WEBP_QUALITY) {
            currentQuality -= QUALITY_STEP
            webpBytes = encodeWebP(resized, currentQuality)
        }

        val base64 = android.util.Base64.encodeToString(webpBytes, android.util.Base64.NO_WRAP)
        val thumbnailBase64 = generateThumbnailBase64(resized)
        val cachedFilePath = saveToCache(webpBytes, name)

        if (!resized.isRecycled) resized.recycle()

        return Output(
            dataUri = "data:image/webp;base64,$base64",
            base64 = base64,
            processedSize = webpBytes.size.toLong(),
            processedWidth = processedWidth,
            processedHeight = processedHeight,
            cachedFilePath = cachedFilePath,
            thumbnailBase64 = thumbnailBase64,
        )
    }

    private fun encodeWebP(bitmap: Bitmap, quality: Int): ByteArray {
        val output = ByteArrayOutputStream()
        @Suppress("DEPRECATION")
        bitmap.compress(Bitmap.CompressFormat.WEBP, quality, output)
        return output.toByteArray()
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val ratio = maxDimension.toFloat() / maxOf(bitmap.width, bitmap.height)
        val newWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    private fun generateThumbnailBase64(source: Bitmap): String? {
        return try {
            val ratio = THUMBNAIL_MAX_EDGE.toFloat() / maxOf(source.width, source.height)
            val needsScale = ratio < 1f
            val thumb = if (needsScale) {
                val w = (source.width * ratio).toInt().coerceAtLeast(1)
                val h = (source.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(source, w, h, true)
            } else {
                source
            }
            try {
                val bytes = encodeWebP(thumb, THUMBNAIL_QUALITY)
                "data:image/webp;base64,${android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)}"
            } finally {
                if (thumb !== source) thumb.recycle()
            }
        } catch (e: Exception) {
            makeLog { "ScreenshotImageProcessor thumbnail failed: ${e.message}" }
            null
        }
    }

    private fun saveToCache(bytes: ByteArray, originalName: String): String? {
        return try {
            val cacheDir = storageRegistry.dir(StorageDirectory.UI_AUTOMATION_SCREENSHOTS, createIfMissing = true)
            val fileName = "${System.currentTimeMillis()}_${originalName.substringBeforeLast(".")}.webp"
            val file = File(cacheDir, fileName)
            file.writeBytes(bytes)
            file.absolutePath
        } catch (e: Exception) {
            makeLog { "ScreenshotImageProcessor saveToCache failed: ${e.message}" }
            null
        }
    }
}
