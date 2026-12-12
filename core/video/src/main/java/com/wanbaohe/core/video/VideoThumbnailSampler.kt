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

package com.wanbaohe.core.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/**
 * 帧轨缩略图异步采样器。
 * 按 URI 哈希与帧数缓存至 [StorageDirectory.VIDEO_THUMBNAILS]，避免重复解码与主线程 IO。
 */
@Singleton
class VideoThumbnailSampler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageRegistry: AppStorageRegistry,
) {

    suspend fun sample(
        uri: Uri,
        count: Int = 10,
        targetHeightPx: Int = 96,
    ): List<String> = withContext(Dispatchers.IO) {
        val safeCount = count.coerceIn(4, 20)
        val cacheRoot = storageRegistry.prepare(StorageDirectory.VIDEO_THUMBNAILS)
        val fingerprint = resolveFingerprint(uri)
        val uriKey = md5Hex("${uri}_${fingerprint}_${safeCount}_${targetHeightPx}")
        val sessionDir = File(cacheRoot, uriKey).apply { mkdirs() }

        val existing = (0 until safeCount).map { File(sessionDir, "frame_$it.jpg") }
        if (existing.all { it.exists() && it.length() > 0L }) {
            return@withContext existing.map { it.absolutePath }
        }

        val results = mutableListOf<String>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(1_000L) ?: 1_000L
            val targetWidth = (targetHeightPx * 16) / 9

            for (index in 0 until safeCount) {
                coroutineContext.ensureActive()
                val fraction = if (safeCount == 1) 0.5 else index.toDouble() / (safeCount - 1)
                val timeUs = (durationMs * 1000.0 * fraction).toLong()
                    .coerceIn(0L, (durationMs - 50L).coerceAtLeast(0L) * 1000L)

                val frame: Bitmap? = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            targetWidth,
                            targetHeightPx,
                        )
                    } else {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?.let { raw ->
                                val scaled = Bitmap.createScaledBitmap(raw, targetWidth, targetHeightPx, true)
                                if (scaled !== raw) raw.recycle()
                                scaled
                            }
                    }
                }.getOrNull()

                if (frame != null) {
                    val outFile = File(sessionDir, "frame_$index.jpg")
                    runCatching {
                        FileOutputStream(outFile).use { fos ->
                            frame.compress(Bitmap.CompressFormat.JPEG, 78, fos)
                        }
                        results += outFile.absolutePath
                    }
                    frame.recycle()
                }
            }
        } catch (_: Exception) {
            // Return whatever frames were extracted
        } finally {
            runCatching { retriever.release() }
        }
        results
    }

    private fun resolveFingerprint(uri: Uri): String {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path
            if (!path.isNullOrBlank()) {
                val f = File(path)
                if (f.exists()) return "${f.length()}_${f.lastModified()}"
            }
        }
        var size = 0L
        var modified = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                    val modIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                    if (modIdx >= 0 && !cursor.isNull(modIdx)) modified = cursor.getLong(modIdx)
                }
            }
        }
        return "${size}_${modified}"
    }

    private fun md5Hex(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
