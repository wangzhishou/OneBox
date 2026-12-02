/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.settings.data

import android.util.Log
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.settings.domain.model.FontType
import com.wanbaohe.core.settings.domain.model.DownloadableFont
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class FontFileDownloader @Inject constructor(
    private val storageRegistry: AppStorageRegistry,
    private val dispatchersHolder: DispatchersHolder,
) {

    private val fontsDir: File
        get() = storageRegistry.dir(StorageDirectory.DOWNLOADED_FONTS)
    private val indexFile: File
        get() = File(fontsDir, "downloaded.json")
    private val indexLock = Any()
    private var downloadedIdsCache: Set<String>? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    fun downloadedFont(font: DownloadableFont): FontType.File? {
        if (font.id !in readDownloadedIds()) return null
        val file = storageRegistry.resolveExistingFile(StorageDirectory.DOWNLOADED_FONTS, font.fileName)
        if (file != null && file.length() > 0) return FontType.File(file.absolutePath)
        removeDownloadedId(font.id)
        return null
    }

    suspend fun download(
        font: DownloadableFont,
        onProgress: (Float) -> Unit,
    ): Result<FontType.File> = withContext(dispatchersHolder.ioDispatcher) {
        storageRegistry.prepare(StorageDirectory.DOWNLOADED_FONTS)
        var lastFailure: Throwable = IllegalStateException("no mirror available")
        for (url in font.urls) {
            val result = downloadFrom(url, font, onProgress)
            if (result.isSuccess) return@withContext result
            lastFailure = result.exceptionOrNull() ?: lastFailure
            Log.w("FontFileDownloader", "mirror failed: $url", lastFailure)
        }
        Result.failure(lastFailure)
    }

    private fun downloadFrom(
        url: String,
        font: DownloadableFont,
        onProgress: (Float) -> Unit,
    ): Result<FontType.File> = runCatching {
        onProgress(0f)
        fontsDir.mkdirs()
        val target = File(fontsDir, font.fileName)
        check(target.canonicalFile.parentFile == fontsDir.canonicalFile) { "invalid font file name" }
        val temp = File(fontsDir, "${font.fileName}.part")
        val digest = font.sha256?.let { MessageDigest.getInstance("SHA-256") }

        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code}" }
            val body = response.body
            val total = body.contentLength()
            body.byteStream().use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var copied = 0L
                    var lastReportedProgress = 0f
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest?.update(buffer, 0, read)
                        copied += read
                        if (total > 0) {
                            val progress = (copied.toFloat() / total).coerceAtMost(1f)
                            if (progress - lastReportedProgress >= 0.01f || progress == 1f) {
                                lastReportedProgress = progress
                                onProgress(progress)
                            }
                        }
                    }
                }
            }
        }
        check(temp.length() > 0) { "empty font file" }
        font.sha256?.let { expected ->
            val actual = digest?.digest()?.toHexString()
            check(expected.equals(actual, ignoreCase = true)) { "font sha256 mismatch" }
        }
        if (target.exists()) target.delete()
        check(temp.renameTo(target)) { "rename failed" }

        addDownloadedId(font.id)
        onProgress(1f)
        FontType.File(target.absolutePath)
    }.onFailure {
        File(fontsDir, "${font.fileName}.part").delete()
    }

    private fun readDownloadedIds(): Set<String> {
        downloadedIdsCache?.let { return it }
        return synchronized(indexLock) {
            downloadedIdsCache?.let { return@synchronized it }
            val file = storageRegistry.resolveExistingFile(
                StorageDirectory.DOWNLOADED_FONTS,
                "downloaded.json"
            )
            val ids = file?.let {
                runCatching {
                    val array = JSONArray(it.readText())
                    (0 until array.length()).mapTo(mutableSetOf()) { index -> array.getString(index) }
                }.getOrDefault(emptySet())
            } ?: emptySet()
            downloadedIdsCache = ids
            ids
        }
    }

    private fun addDownloadedId(id: String) = synchronized(indexLock) {
        writeDownloadedIds(readDownloadedIds() + id)
    }

    private fun removeDownloadedId(id: String) = synchronized(indexLock) {
        writeDownloadedIds(readDownloadedIds() - id)
    }

    private fun writeDownloadedIds(ids: Set<String>) {
        fontsDir.mkdirs()
        runCatching { indexFile.writeText(JSONArray(ids.toList()).toString()) }
        downloadedIdsCache = ids
    }

    private fun ByteArray.toHexString(): String {
        val chars = CharArray(size * 2)
        val digits = "0123456789abcdef"
        forEachIndexed { index, byte ->
            val value = byte.toInt() and 0xff
            chars[index * 2] = digits[value ushr 4]
            chars[index * 2 + 1] = digits[value and 0x0f]
        }
        return String(chars)
    }
}
