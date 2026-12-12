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

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

internal data class SavedMediaFile(
    val uri: Uri,
    val displayName: String,
    val savingPath: String,
    val sizeBytes: Long,
)

/**
 * 将处理完成的视频/音频写入系统 MediaStore（Movies/OneBox 与 Music/OneBox）。
 */
@Singleton
class VideoMediaStoreSaver @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    internal fun saveVideo(tempFile: File, displayName: String, mimeType: String = "video/mp4"): SavedMediaFile {
        return saveInternal(
            tempFile = tempFile,
            displayName = displayName,
            mimeType = mimeType,
            isAudio = false,
        )
    }

    internal fun saveAudio(tempFile: File, displayName: String, mimeType: String): SavedMediaFile {
        return saveInternal(
            tempFile = tempFile,
            displayName = displayName,
            mimeType = mimeType,
            isAudio = true,
        )
    }

    private fun saveInternal(
        tempFile: File,
        displayName: String,
        mimeType: String,
        isAudio: Boolean,
    ): SavedMediaFile {
        val relativeDir = if (isAudio) {
            "${Environment.DIRECTORY_MUSIC}/OneBox"
        } else {
            "${Environment.DIRECTORY_MOVIES}/OneBox"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (isAudio) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Failed to create MediaStore entry for $displayName")
            try {
                resolver.openOutputStream(insertedUri)?.use { out ->
                    tempFile.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Failed to open output stream for $insertedUri")
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(insertedUri, doneValues, null, null)
                return SavedMediaFile(
                    uri = insertedUri,
                    displayName = displayName,
                    savingPath = "$relativeDir/$displayName",
                    sizeBytes = tempFile.length(),
                )
            } catch (error: Exception) {
                runCatching { resolver.delete(insertedUri, null, null) }
                throw error
            }
        } else {
            @Suppress("DEPRECATION")
            val baseDir = Environment.getExternalStoragePublicDirectory(
                if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
            )
            val targetDir = File(baseDir, "OneBox").apply { mkdirs() }
            val targetFile = File(targetDir, displayName)
            tempFile.copyTo(targetFile, overwrite = true)
            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf(mimeType),
                null,
            )
            return SavedMediaFile(
                uri = Uri.fromFile(targetFile),
                displayName = displayName,
                savingPath = "$relativeDir/$displayName",
                sizeBytes = targetFile.length(),
            )
        }
    }
}
