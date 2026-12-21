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

package com.wanbaohe.voicestudio.component

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.shifenmiao.core.R
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.model.activity.ActivityCategory
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.video.WavAudioExtractor
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

class StudioFiles @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storage: AppStorageRegistry,
    private val extractor: WavAudioExtractor,
    private val log: ActivityLogRecorder,
) {
    private val resolver get() = context.contentResolver

    suspend fun transcribe(uri: Uri, progress: (Int) -> Unit, run: suspend (File) -> Unit) =
        withContext(Dispatchers.IO) {
            require(uri.scheme == "content" || uri.scheme == "file")
            val dir = storage.prepare(StorageDirectory.SPEECH_TEMP)
            // 预留 WAV 临时文件(~20MB) + 端侧 Whisper 解包缓存(~42MB) + 余量
            if (dir.usableSpace <= MAX_MS * 32 + MODEL_UNPACK_RESERVE_BYTES) {
                throw InsufficientStorageException()
            }
            val size = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
            if (size != null && size > MAX_FILE_BYTES) {
                throw FileTooLargeException()
            }
            val file = File.createTempFile("stt-", ".wav", dir)
            val job = currentCoroutineContext()
            try {
                extractor.extractToWav(uri, file, 0, null, 0, 0, { !job.isActive }, progress, MAX_MS)
                if (job.isActive) run(file)
            } finally {
                file.delete()
            }
        }

    suspend fun export(uri: Uri, path: String?, text: String) = withContext(Dispatchers.IO) {
        requireNotNull(resolver.openOutputStream(uri, "wt")).use { output ->
            if (path == null) output.write(text.toByteArray())
            else File(path).inputStream().use { it.copyTo(output) }
        }
        try {
            val title = context.getString(R.string.voice_studio_title)
            val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
            val summary = if (path == null) {
                text.trim().replace('\n', ' ').take(48).ifBlank { title }
            } else {
                name ?: title
            }
            log.record(
                category = if (path == null) ActivityCategory.FILE_CONVERT else ActivityCategory.AUDIO_EDIT,
                title = name ?: title,
                appTitle = title,
                description = summary,
                screenRoute = Screen.VoiceStudio().id.toString(),
            )
        } catch (error: Exception) {
            android.util.Log.w("VoiceStudio", "Activity log unavailable", error)
        }
        Unit
    }

    suspend fun share(path: String?, text: String) {
        val send = withContext(Dispatchers.IO) {
            Intent(Intent.ACTION_SEND).apply {
                if (path == null) {
                    val bytes = text.toByteArray()
                    if (bytes.size > MAX_SHARE_TEXT_BYTES) {
                        val dir = storage.prepare(StorageDirectory.SHARE_STAGING)
                        cleanupStaleShares(dir)
                        val file = File(dir, "voice-studio-${System.currentTimeMillis()}.txt")
                        file.writeBytes(bytes)
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } else {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                } else {
                    val file = File(path)
                    require(file.isFile)
                    val ext = file.extension.lowercase()
                    type = when (ext) {
                        "wav" -> "audio/wav"
                        "ogg" -> "audio/ogg"
                        "m4a", "aac" -> "audio/mp4"
                        else -> "audio/mpeg"
                    }
                    putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun cleanupStaleShares(dir: File) {
        val cutoff = System.currentTimeMillis() - SHARE_TTL_MS
        dir.listFiles()?.forEach { file ->
            if (file.name.startsWith("voice-studio-") && file.lastModified() < cutoff) {
                file.delete()
            }
        }
    }

    companion object {
        const val MAX_MS = 10 * 60_000L
        private const val MAX_FILE_BYTES = 256L * 1024 * 1024
        private const val MODEL_UNPACK_RESERVE_BYTES = 64L * 1024 * 1024
        private const val MAX_SHARE_TEXT_BYTES = 100_000
        private const val SHARE_TTL_MS = 60 * 60_000L
    }
}

internal class InsufficientStorageException : IllegalStateException("Insufficient storage space")
internal class FileTooLargeException : IllegalArgumentException("File exceeds size limit")
