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

package com.wanbaohe.core.ui.utils.content

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.shifenmiao.model.image.ImageViewerInfo
import com.shifenmiao.model.item.ItemEntityParams
import com.shifenmiao.model.webview.WebViewParams
import com.shifenmiao.model.webview.WebViewType
import com.t8rin.imagetoolbox.core.domain.content.ContentType
import com.t8rin.imagetoolbox.core.domain.content.ContentTypeResolver
import com.t8rin.imagetoolbox.core.domain.content.safeGetType
import com.t8rin.logger.makeLog
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.t8rin.imagetoolbox.core.utils.fileProviderAuthority
import java.io.File

/**
 * 内容路由器 — 给定一个 URI，统一决策最合适的打开方式。
 *
 * 这是整个 App 中**唯一的** "URI → 打开方式" 决策点。
 * 所有内部打开文件/文件夹/URI 的操作都应该通过此接口，
 * 禁止在业务层直接构造 Screen 来打开文件。
 *
 * 典型使用场景：
 * - 文件浏览器内文件点击
 * - 外部 Intent (ACTION_VIEW / SEND) 单文件处理
 * - DeepLink 中的 `onebox://action/open?uri=...`
 * - AI Agent 工具打开文件
 * - 任何需要"智能打开一个 URI"的地方
 */
/**
 * [ContentRouter.route] 遇到内部无法直接打开的文件时的兜底策略。
 */
enum class ContentFallback {
    /** 抛给系统应用选择器（排除本 App 防止死循环），适合文件浏览器内点击 */
    ExternalApp,

    /** 回退到内置文件浏览器定位所在目录，适合可定位目录的外部打开入口 */
    FileBrowser,

    /** 不做内部回退直接返回 false，交由调用方处理（例如外部分享入口弹工具选择面板） */
    None,
}

interface ContentRouter {

    /**
     * 将 URI 路由到最合适的打开方式。
     *
     * @param uri 目标 URI（文件、文件夹、content://、file:// 等）
     * @param context Context（用于外部打开时创建 Intent）
     * @param onNavigate 内部导航回调，由调用方提供（通常是 push Screen 到导航栈）
     * @param allSiblings 同目录下的所有 URI（用于图片浏览器的上下文，支持左右滑动浏览）
     * @param fallback 当内部无法直接打开时的兜底策略
     * @param mimeTypeHint 调用方已知的 MIME 类型（分享/打开 Intent 的 type），
     * 用于外部 content URI 无法反查文件名时的类型兜底。
     * @return 是否成功处理（true = 已路由，false = 未处理）
     */
    fun route(
        uri: Uri,
        context: Context,
        onNavigate: (Screen) -> Unit,
        allSiblings: List<Uri> = emptyList(),
        fallback: ContentFallback = ContentFallback.ExternalApp,
        mimeTypeHint: String? = null,
    ): Boolean

    fun route(
        uri: Uri,
        context: Context,
        onNavigate: (Screen) -> Unit,
        allSiblings: List<Uri> = emptyList(),
        fallbackToExternal: Boolean,
        mimeTypeHint: String? = null,
    ): Boolean = route(
        uri = uri,
        context = context,
        onNavigate = onNavigate,
        allSiblings = allSiblings,
        fallback = if (fallbackToExternal) ContentFallback.ExternalApp else ContentFallback.FileBrowser,
        mimeTypeHint = mimeTypeHint,
    )
}

private val SUPPORTED_ARCHIVE_EXTENSIONS = setOf(
    "zip", "7z", "tar", "gz", "bz2", "xz", "lzma", "tgz", "tbz", "tbz2", "txz", "rar"
)

private val SUPPORTED_ARCHIVE_MIME_TYPES = setOf(
    "application/zip",
    "application/x-zip-compressed",
    "application/x-7z-compressed",
    "application/x-tar",
    "application/gzip",
    "application/x-gzip",
    "application/x-bzip2",
    "application/x-xz",
    "application/x-lzma",
    "application/x-rar-compressed",
    "application/vnd.rar"
)

/**
 * 默认实现 — 根据 [ContentType] 分发到对应的 Screen 或外部应用。
 *
 * @param onFileOpened 可选的文件打开成功回调（仅非目录文件路由成功时触发），
 * 用于上层统一写入最近打开记录，避免 core/ui 直接依赖数据库模块。
 */
class DefaultContentRouter(
    private val contentTypeResolver: ContentTypeResolver,
    private val onFileOpened: ((Uri, Context) -> Unit)? = null,
) : ContentRouter {

    override fun route(
        uri: Uri,
        context: Context,
        onNavigate: (Screen) -> Unit,
        allSiblings: List<Uri>,
        fallback: ContentFallback,
        mimeTypeHint: String?,
    ): Boolean = runCatching {
        val contentType = contentTypeResolver.resolve(uri, context, mimeTypeHint)

        var shouldRecordFile = false
        val handled = when (contentType) {
            is ContentType.Image -> {
                openImageViewer(uri, allSiblings, onNavigate)
                shouldRecordFile = true
                true
            }

            is ContentType.Pdf -> {
                onNavigate(Screen.PdfTools(Screen.PdfTools.Type.Preview(pdfUri = uri)))
                shouldRecordFile = true
                true
            }

            is ContentType.Text -> {
                onNavigate(Screen.CodeEditor(initialUri = uri))
                shouldRecordFile = true
                true
            }

            is ContentType.Markdown -> {
                onNavigate(Screen.MarkdownEditor(initialUri = uri))
                shouldRecordFile = true
                true
            }

            is ContentType.Html -> {
                // 本地 HTML 统一走内置浏览器渲染，不再单独维护一个预览页
                onNavigate(
                    Screen.WebBrowser(
                        localUri = uri
                    )
                )
                shouldRecordFile = true
                true
            }

            is ContentType.Document -> {
                // Office / OpenDocument / RTF / EPUB：交给 file-viewer 模块的离线渲染页。
                // 具体用哪个页面由模块按后缀决定，这里只传 URI 与 MIME 兜底。
                onNavigate(
                    Screen.FileViewer(
                        uri = uri,
                        mimeType = contentType.mimeType
                    )
                )
                shouldRecordFile = true
                true
            }

            is ContentType.Audio -> {
                // 音频/视频统一走内置播放器：后台播放、通知栏控制都在那里
                onNavigate(
                    Screen.AudioPlayer(
                        uri = uri,
                        mimeType = contentType.mimeType,
                        playlist = allSiblings.map { it.toString() },
                    )
                )
                shouldRecordFile = true
                true
            }

            is ContentType.Video -> {
                onNavigate(
                    Screen.VideoPlayer(
                        uri = uri,
                        mimeType = contentType.mimeType,
                        playlist = allSiblings.map { it.toString() },
                    )
                )
                shouldRecordFile = true
                true
            }

            is ContentType.Directory -> {
                onNavigate(Screen.FileBrowser(initialUri = uri))
                true
            }

            is ContentType.Archive -> {
                val supported = contentType.extension in SUPPORTED_ARCHIVE_EXTENSIONS ||
                    contentType.mimeType in SUPPORTED_ARCHIVE_MIME_TYPES
                if (supported) {
                    onNavigate(Screen.ZipBrowser(uri = uri))
                    shouldRecordFile = true
                    true
                } else {
                    handleFallback(uri, context, onNavigate, fallback).also { opened ->
                        if (opened && fallback == ContentFallback.ExternalApp) shouldRecordFile = true
                    }
                }
            }

            is ContentType.Unknown -> {
                handleFallback(uri, context, onNavigate, fallback).also { opened ->
                    if (opened && fallback == ContentFallback.ExternalApp) shouldRecordFile = true
                }
            }
        }

        if (handled && shouldRecordFile) {
            onFileOpened?.invoke(uri, context)
        }
        handled
    }.onFailure { it.makeLog("ContentRouter") }.getOrDefault(false)

    private fun handleFallback(
        uri: Uri,
        context: Context,
        onNavigate: (Screen) -> Unit,
        fallback: ContentFallback,
    ): Boolean = when (fallback) {
        ContentFallback.ExternalApp -> openWithExternalApp(uri, context)
        ContentFallback.FileBrowser -> {
            onNavigate(Screen.FileBrowser(initialUri = uri))
            true
        }

        ContentFallback.None -> false
    }

    private fun openImageViewer(
        uri: Uri,
        allSiblings: List<Uri>,
        onNavigate: (Screen) -> Unit
    ) {
        // allSiblings 已由调用方预过滤为图片 URI（如 FileBrowserComponent），
        // 无需再跑 contentTypeResolver.resolve 做 N 次 I/O。
        val imageUris = allSiblings.ifEmpty { listOf(uri) }

        val uriStrings = imageUris.map { it.toString() }
        val currentIndex = uriStrings.indexOf(uri.toString()).coerceAtLeast(0)

        onNavigate(
            Screen.ImageViewer(
                imageViewerInfo = ImageViewerInfo(
                    images = uriStrings,
                    initialIndex = currentIndex
                )
            )
        )
    }

    private fun openWithExternalApp(uri: Uri, context: Context): Boolean {
        return try {
            val resolvedUri = resolveUriForExternalOpen(uri, context)
            val mimeType = context.contentResolver.safeGetType(resolvedUri) ?: "*/*"

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(resolvedUri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val chooserIntent = Intent.createChooser(intent, null).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                // 排除本 App 自身（release/debug 两个包名都排），
                // 避免用户又点回我们造成"打开 -> 弹选择器 -> 再打开"死循环
                val selfComponents = listOf(
                    ComponentName(context, "com.shifenmiao.app.AppActivity"),
                    ComponentName("com.shifenmiao.app", "com.shifenmiao.app.AppActivity"),
                    ComponentName("com.shifenmiao.app.debug", "com.shifenmiao.app.AppActivity")
                ).distinct()
                putParcelableArrayListExtra(
                    Intent.EXTRA_EXCLUDE_COMPONENTS,
                    ArrayList(selfComponents)
                )
            }
            context.startActivity(chooserIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 将 file:// URI 转换为 content:// URI（Android 7.0+ 要求）。
     * content:// URI 直接透传。
     */
    private fun resolveUriForExternalOpen(uri: Uri, context: Context): Uri {
        return when (uri.scheme) {
            "file" -> {
                val file = File(uri.path ?: return uri)
                if (!file.exists()) return uri
                try {
                    FileProvider.getUriForFile(
                        context,
                        context.fileProviderAuthority,
                        file
                    )
                } catch (_: Exception) {
                    uri
                }
            }

            else -> uri
        }
    }
}
