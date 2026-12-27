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

package com.wanbaohe.webview.browser.engine

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import com.shifenmiao.webview.browser.BrowserDownloadItem
import com.shifenmiao.webview.browser.DownloadStatus
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * 浏览器统一文件下载管理器：
 * - HTTP(S) 标准下载走系统 `DownloadManager`（透传当前站点的 Cookie 与 User-Agent，零额外网络库体积）；
 * - `data:` / `blob:` 前端导出文件直接落盘至 `AppStorageRegistry(WORKSPACE_ROOT)/browser_downloads`；
 * - 图片保存（长按图片保存 / 传给 OneBox 编辑或 OCR）复用同一缓存目录。
 */
internal class BrowserDownloadManager(
    private val appContext: Context,
    private val storageRegistry: AppStorageRegistry,
) {
    fun downloadsDir(): File =
        File(storageRegistry.dir(StorageDirectory.WORKSPACE_ROOT), "browser_downloads").apply { mkdirs() }

    fun archivesDir(): File =
        File(storageRegistry.dir(StorageDirectory.WORKSPACE_ROOT), "browser_archives").apply { mkdirs() }

    fun imageStagingDir(): File =
        File(storageRegistry.dir(StorageDirectory.SHARE_STAGING), "browser_images").apply { mkdirs() }

    fun enqueueHttpDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
    ): BrowserDownloadItem? {
        var resolvedMime = mimeType?.trim().orEmpty()
        var resolvedDisposition = contentDisposition
        if (isGenericMime(resolvedMime) && resolvedDisposition.isNullOrBlank()) {
            val probed = probeHeadMetadata(url, userAgent)
            if (probed != null) {
                if (!probed.mimeType.isNullOrBlank() && !isGenericMime(probed.mimeType)) {
                    resolvedMime = probed.mimeType
                }
                if (!probed.contentDisposition.isNullOrBlank()) {
                    resolvedDisposition = probed.contentDisposition
                }
            }
        }
        if (isGenericMime(resolvedMime)) {
            inferMimeFromUrlPath(url)?.let { resolvedMime = it }
        }

        val effectiveMimeForGuess = resolvedMime.takeIf { !isGenericMime(it) }
        var guessedName = sanitizeFileName(
            URLUtil.guessFileName(url, resolvedDisposition, effectiveMimeForGuess)
                .ifBlank { "download_${System.currentTimeMillis()}" }
        )
        val effectiveMime = effectiveMimeForGuess ?: guessMimeFromFileName(guessedName)
        if (guessedName.endsWith(".bin", ignoreCase = true)) {
            val realExt = MimeTypeMap.getSingleton().getExtensionFromMimeType(effectiveMime)
            if (!realExt.isNullOrBlank()) {
                val stem = guessedName.removeSuffix(".bin").ifBlank { "download_${System.currentTimeMillis()}" }
                guessedName = "$stem.$realExt"
            }
        }

        val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return null
        val request = runCatching { DownloadManager.Request(Uri.parse(url)) }.getOrNull() ?: return null
        request.setTitle(guessedName)
        request.setMimeType(effectiveMime)
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        runCatching {
            val cookie = CookieManager.getInstance().getCookie(url)
            if (!cookie.isNullOrBlank()) request.addRequestHeader("Cookie", cookie)
        }
        if (!userAgent.isNullOrBlank()) {
            request.addRequestHeader("User-Agent", userAgent)
        }
        runCatching {
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "OneBox/$guessedName")
        }.onFailure {
            val fallbackFile = resolveUniqueFile(downloadsDir(), guessedName)
            request.setDestinationUri(Uri.fromFile(fallbackFile))
        }

        val downloadId = runCatching { dm.enqueue(request) }.getOrDefault(-1L)
        if (downloadId < 0L) return null

        val expectedPath = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "OneBox/$guessedName",
        ).absolutePath

        return BrowserDownloadItem(
            id = UUID.randomUUID().toString(),
            fileName = guessedName,
            url = url,
            mimeType = effectiveMime,
            filePath = expectedPath,
            sizeBytes = contentLength.coerceAtLeast(0L),
            status = DownloadStatus.DOWNLOADING,
            systemDownloadId = downloadId,
        )
    }

    fun saveDataUriToWorkspace(
        dataUri: String,
        suggestedName: String?,
        fallbackMime: String?,
    ): BrowserDownloadItem? {
        val commaIndex = dataUri.indexOf(',')
        if (commaIndex <= 0) return null
        val header = dataUri.substring(0, commaIndex)
        val payload = dataUri.substring(commaIndex + 1)
        val mime = header.removePrefix("data:").substringBefore(';').ifBlank { fallbackMime ?: "application/octet-stream" }
        val isBase64 = header.contains(";base64", ignoreCase = true)
        val bytes = runCatching {
            if (isBase64) Base64.decode(payload, Base64.DEFAULT)
            else Uri.decode(payload).toByteArray(Charsets.UTF_8)
        }.getOrNull() ?: return null

        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime).orEmpty()
        val baseName = sanitizeFileName(
            suggestedName?.takeIf { it.isNotBlank() }
                ?: "file_${System.currentTimeMillis()}${if (ext.isNotBlank()) ".$ext" else ""}"
        )
        val target = resolveUniqueFile(downloadsDir(), baseName)
        val ok = runCatching {
            FileOutputStream(target).use { it.write(bytes) }
            true
        }.getOrDefault(false)
        if (!ok) return null

        return BrowserDownloadItem(
            id = UUID.randomUUID().toString(),
            fileName = target.name,
            url = "data:$mime",
            mimeType = mime,
            filePath = target.absolutePath,
            sizeBytes = target.length(),
            status = DownloadStatus.COMPLETED,
        )
    }

    /**
     * 下载网页图片到分享暂存目录（用于直通 OneBox 图片编辑 / OCR / 系统分享）。
     */
    fun fetchImageToStaging(imageUrl: String, userAgent: String?): File? {
        if (imageUrl.startsWith("data:", ignoreCase = true)) {
            val item = saveDataUriToWorkspace(imageUrl, null, "image/png") ?: return null
            return File(item.filePath).takeIf { it.exists() }
        }
        return runCatching {
            val conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                if (!userAgent.isNullOrBlank()) setRequestProperty("User-Agent", userAgent)
                val cookie = runCatching { CookieManager.getInstance().getCookie(imageUrl) }.getOrNull()
                if (!cookie.isNullOrBlank()) setRequestProperty("Cookie", cookie)
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val mime = conn.contentType?.substringBefore(';')?.trim().orEmpty()
                val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                    ?: imageUrl.substringBefore('?').substringAfterLast('.', "").takeIf { it.length in 2..5 }
                    ?: "jpg"
                val file = resolveUniqueFile(imageStagingDir(), "web_img_${System.currentTimeMillis()}.$ext")
                conn.inputStream.use { input ->
                    FileOutputStream(file).use { output -> input.copyTo(output) }
                }
                file.takeIf { it.exists() && it.length() > 0L }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    fun resolveUniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, sanitizeFileName(fileName))
        if (!candidate.exists()) return candidate
        val dot = candidate.name.lastIndexOf('.')
        val stem = if (dot > 0) candidate.name.substring(0, dot) else candidate.name
        val ext = if (dot > 0) candidate.name.substring(dot) else ""
        var i = 1
        while (candidate.exists()) {
            candidate = File(dir, "${stem}_$i$ext")
            i++
        }
        return candidate
    }

    private fun sanitizeFileName(name: String): String =
        name.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80).ifBlank { "download_${System.currentTimeMillis()}" }

    private data class HeadMeta(
        val mimeType: String?,
        val contentDisposition: String?,
    )

    private fun isGenericMime(mime: String?): Boolean {
        val m = mime?.trim()?.lowercase().orEmpty()
        return m.isBlank() || m == "*/*" || m == "application/octet-stream" || m.endsWith("/*")
    }

    private fun probeHeadMetadata(url: String, userAgent: String?): HeadMeta? {
        return runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 3_000
                readTimeout = 3_000
                instanceFollowRedirects = true
                if (!userAgent.isNullOrBlank()) setRequestProperty("User-Agent", userAgent)
                val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
                if (!cookie.isNullOrBlank()) setRequestProperty("Cookie", cookie)
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                HeadMeta(
                    mimeType = conn.contentType?.substringBefore(';')?.trim(),
                    contentDisposition = conn.getHeaderField("Content-Disposition"),
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun inferMimeFromUrlPath(url: String): String? {
        val path = runCatching { URL(url).path.lowercase() }.getOrDefault("")
        val lastSeg = path.substringAfterLast('/')
        val ext = lastSeg.substringAfterLast('.', "").takeIf { it != lastSeg }
            ?: lastSeg.takeIf { it in KNOWN_SEGMENT_EXTENSIONS }
            ?: return null
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
    }

    private fun guessMimeFromFileName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }

    companion object {
        private val KNOWN_SEGMENT_EXTENSIONS = setOf(
            "png", "jpg", "jpeg", "webp", "gif", "svg", "avif", "bmp", "ico",
            "pdf", "zip", "rar", "7z", "tar", "gz", "apk", "mp4", "mp3", "wav", "txt", "json", "csv",
        )
    }
}
