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

package com.wanbaohe.imageviewer.data

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import coil3.imageLoader
import com.t8rin.imagetoolbox.core.data.saving.io.StreamReadable
import com.t8rin.imagetoolbox.core.domain.content.safeGetType
import com.t8rin.imagetoolbox.core.domain.content.safeOpenInputStream
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ShareProvider
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.net.URL
import javax.inject.Inject

internal class ViewerImageService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val shareProvider: ShareProvider,
    private val dispatchers: DispatchersHolder,
) {
    suspend fun share(source: String) {
        val uri = contentUri(source)
        val type = withContext(dispatchers.ioDispatcher) {
            context.contentResolver.safeGetType(uri)?.takeIf { it.startsWith("image/") } ?: "image/*"
        }
        shareProvider.shareUri(uri.toString(), MimeType.Single(type)) {}
    }

    suspend fun openWallpaperPreview(source: String) {
        val uri = contentUri(source)
        val intent = withContext(dispatchers.ioDispatcher) {
            try {
                WallpaperManager.getInstance(context).getCropAndSetWallpaperIntent(uri)
            } catch (_: IllegalArgumentException) {
                // 部分桌面没有向 WallpaperManager 注册裁剪器，交由系统选择。
                Intent(WallpaperManager.ACTION_CROP_AND_SET_WALLPAPER)
                    .setDataAndType(uri, "image/*")
            }
        }
        withContext(dispatchers.uiDispatcher) {
            context.startActivity(
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    // 两个系统入口都只传可授权的 content URI。优先复用查看器已加载的原图，不转码。
    private suspend fun contentUri(source: String): Uri = withContext(dispatchers.ioDispatcher) {
        val uri = source.toUri()
        when (uri.scheme?.lowercase()) {
            "content" -> uri
            "http", "https" -> {
                context.imageLoader.diskCache?.openSnapshot(source)?.use { snapshot ->
                    snapshot.data.toFile().inputStream().use { cacheOriginal(source, it) }
                } ?: URL(source).openConnection().apply {
                    connectTimeout = 10_000
                    readTimeout = 20_000
                }.let { connection ->
                    connection.getInputStream().use { input ->
                        val mime = connection.contentType?.substringBefore(';')
                        require(mime == null || mime.startsWith("image/") || mime == "application/octet-stream")
                        cacheOriginal(source, input, mime)
                    }
                }
            }
            else -> {
                val fileUri = if (uri.scheme == null) Uri.fromFile(File(source)) else uri
                requireNotNull(context.contentResolver.safeOpenInputStream(fileUri)).use {
                    cacheOriginal(source, it)
                }
            }
        }
    }

    private suspend fun cacheOriginal(source: String, input: InputStream, mime: String? = null): Uri {
        val name = fileName(source)
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
        val filename = if (extension == null) name else name.substringBeforeLast('.') + "." + extension
        return shareProvider.cacheDataOrThrow(filename) { StreamReadable(input).copyTo(it) }.toUri()
    }

    fun fileName(imageUrl: String): String {
        val uri = imageUrl.toUri()
        val queryId = uri.getQueryParameter("id")?.substringAfterLast('/')?.trim()
        val candidate = when {
            !queryId.isNullOrBlank() && queryId.contains('.') -> queryId
            else -> uri.lastPathSegment?.trim()
        }
        val sanitized = candidate
            ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
            ?.takeIf {
                val extension = it.substringAfterLast('.', "").lowercase()
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)?.startsWith("image/") == true
            }
        return sanitized ?: "image_${System.currentTimeMillis()}.jpg"
    }
}
