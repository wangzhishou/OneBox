/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.shifenmiao.network.downloader

import com.wanbaohe.network.r2.R2DownloadUrlPolicy
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.util.Properties

const val DOWNLOAD_METADATA_SUFFIX = ".download-meta"

internal data class DownloadSource(
    val url: String,
    val entityTag: String? = null,
    val lastModified: String? = null,
) {
    val ifRangeValidator: String?
        get() = entityTag?.takeUnless { it.startsWith("W/") } ?: lastModified

    fun matches(response: Response): Boolean = when {
        entityTag != null -> response.header("ETag")?.trim() == entityTag
        lastModified != null -> response.header("Last-Modified")?.trim() == lastModified
        else -> true
    }

    companion object {
        fun from(url: String, response: Response): DownloadSource = DownloadSource(
            url = url,
            entityTag = response.header("ETag")?.trim()?.takeIf(String::isNotEmpty),
            lastModified = response.header("Last-Modified")?.trim()?.takeIf(String::isNotEmpty),
        )
    }
}

internal class DownloadSourceStore(destinationFile: File) {
    private val metadataFile = File(destinationFile.absolutePath + DOWNLOAD_METADATA_SUFFIX)
    private val pendingFile = File(metadataFile.absolutePath + PENDING_SUFFIX)

    fun read(): DownloadSource? {
        if (!metadataFile.isFile) return null
        return runCatching {
            val properties = Properties()
            metadataFile.inputStream().use(properties::load)
            DownloadSource(
                url = properties.getProperty(URL_KEY).takeUnless(String::isNullOrBlank)
                    ?: error("Missing download URL"),
                entityTag = properties.getProperty(ETAG_KEY)?.takeIf(String::isNotBlank),
                lastModified = properties.getProperty(LAST_MODIFIED_KEY)?.takeIf(String::isNotBlank),
            )
        }.getOrElse { DownloadSource(url = "") }
    }

    fun write(source: DownloadSource) {
        val properties = Properties().apply {
            setProperty(URL_KEY, source.url)
            source.entityTag?.let { setProperty(ETAG_KEY, it) }
            source.lastModified?.let { setProperty(LAST_MODIFIED_KEY, it) }
        }
        FileOutputStream(pendingFile).use { output ->
            properties.store(output, null)
            output.flush()
            output.fd.sync()
        }
        if (!pendingFile.renameTo(metadataFile)) {
            pendingFile.copyTo(metadataFile, overwrite = true)
            if (!pendingFile.delete()) pendingFile.deleteOnExit()
        }
    }

    fun delete() {
        metadataFile.delete()
        pendingFile.delete()
    }

    fun matches(url: String): Boolean = read()?.let {
        canonicalSourceUrl(it.url) == canonicalSourceUrl(url)
    } ?: true

    private fun canonicalSourceUrl(url: String): String =
        R2DownloadUrlPolicy.canonicalResourceUrl(url)

    private companion object {
        const val URL_KEY = "url"
        const val ETAG_KEY = "etag"
        const val LAST_MODIFIED_KEY = "lastModified"
        const val PENDING_SUFFIX = ".tmp"
    }
}
