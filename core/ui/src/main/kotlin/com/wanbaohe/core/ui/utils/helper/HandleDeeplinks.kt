/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.core.ui.utils.helper

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.vector.ImageVector
import com.shifenmiao.model.image.ImageViewerInfo
import com.t8rin.imagetoolbox.core.domain.BackupFileExtension
import com.t8rin.imagetoolbox.core.domain.content.ContentType
import com.t8rin.imagetoolbox.core.domain.model.ExtraDataType
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.utils.appContext
import com.wanbaohe.core.ui.utils.content.ContentFallback
import com.wanbaohe.core.ui.utils.content.ContentRouter
import com.wanbaohe.core.ui.utils.helper.ContextUtils.getScreenExtra
import com.wanbaohe.core.ui.utils.helper.ContextUtils.getScreenOpeningShortcut
import com.wanbaohe.core.ui.utils.helper.IntentUtils.parcelable
import com.wanbaohe.core.ui.utils.helper.IntentUtils.parcelableArrayList
import com.wanbaohe.core.ui.utils.navigation.Screen

private val VIEW_OR_REVIEW_ACTIONS = setOf(
    Intent.ACTION_VIEW,
    "com.android.camera.action.REVIEW",
    "android.provider.action.REVIEW",
    "android.provider.action.REVIEW_SECURE",
)

private enum class MediaBatchKind {
    IMAGES,
    AUDIO,
    VIDEO,
    OTHER,
}

/**
 * 处理外部或本应用传入的 Deeplink / Share / View Intent。
 *
 * - 单文件（含单张图片、PDF、Office、Markdown、HTML、纯文本/代码、ZIP、音视频）统一委托给 [ContentRouter]
 *   直接进入对应内置页面；无法直接预览的类型回退到工具选择面板（[onGetUris]），避免静默失效。
 * - 多图分享弹工具选择面板，多音视频直接进播放器队列，其余多文件进压缩打包。
 * - 纯文本分享（无文件 URI）进文字卡片；若同时带有文件 URI 与说明文字，优先打开文件本身。
 */
fun Intent?.handleDeeplinks(
    context: Context,
    onStart: () -> Unit,
    onColdStart: () -> Unit,
    onShowToast: (message: String, icon: ImageVector) -> Unit,
    onNavigate: (Screen) -> Unit,
    onGetUris: (List<Uri>) -> Unit,
    onHasExtraDataType: (ExtraDataType) -> Unit,
    isHasUris: Boolean,
    onWantGithubReview: () -> Unit,
    isOpenEditInsteadOfPreview: Boolean,
    contentRouter: ContentRouter? = null,
) {
    if (this == null) return

    val intent = this

    onStart()

    if (intent.action == Intent.ACTION_BUG_REPORT) {
        onWantGithubReview()
        return
    }

    if (intent.getScreenOpeningShortcut(onNavigate)) return

    runCatching {
        val uris = intent.extractIncomingUris()
        // 部分浏览器/笔记 App 会往 EXTRA_TEXT 塞 SpannedString，用 getCharSequenceExtra 防 ClassCastException
        val sharedText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            ?.toString()
            ?.takeIf { it.isNotBlank() }

        if ((intent.type != null || uris.isNotEmpty() || sharedText != null) && !isHasUris) {
            onColdStart()
        }

        when {
            uris.size == 1 -> handleSingleUriIntent(
                intent = intent,
                uri = uris.first(),
                context = context,
                onNavigate = onNavigate,
                onGetUris = onGetUris,
                onHasExtraDataType = onHasExtraDataType,
                isOpenEditInsteadOfPreview = isOpenEditInsteadOfPreview,
                contentRouter = contentRouter,
            )

            uris.size > 1 -> handleMultipleUrisIntent(
                intent = intent,
                uris = uris,
                context = context,
                onNavigate = onNavigate,
                onGetUris = onGetUris,
                onHasExtraDataType = onHasExtraDataType,
                contentRouter = contentRouter,
            )

            sharedText != null -> {
                onHasExtraDataType(ExtraDataType.Text(sharedText))
            }

            intent.action == Intent.ACTION_SEND || intent.action == Intent.ACTION_SEND_MULTIPLE -> {
                if (intent.type != null) {
                    onShowToast(
                        appContext.getString(R.string.unsupported_type, intent.type),
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineError
                    )
                }
            }

            else -> Unit
        }
    }.onFailure {
        onShowToast(
            appContext.getString(R.string.something_went_wrong),
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineError
        )
    }
}

private fun handleSingleUriIntent(
    intent: Intent,
    uri: Uri,
    context: Context,
    onNavigate: (Screen) -> Unit,
    onGetUris: (List<Uri>) -> Unit,
    onHasExtraDataType: (ExtraDataType) -> Unit,
    isOpenEditInsteadOfPreview: Boolean,
    contentRouter: ContentRouter?,
) {
    if (intent.action == Intent.ACTION_SEND) {
        when (intent.getScreenExtra()) {
            is Screen.PickColorFromImage -> {
                onNavigate(Screen.PickColorFromImage(uri))
                return
            }

            is Screen.PaletteTools -> {
                onNavigate(Screen.PaletteTools(uri))
                return
            }

            is Screen.VoiceStudio -> {
                onNavigate(Screen.VoiceStudio(initialTab = "stt", initialUri = uri))
                return
            }

            else -> Unit
        }
    }

    val needsEditCheck = intent.action == Intent.ACTION_EDIT ||
        (intent.action in VIEW_OR_REVIEW_ACTIONS && isOpenEditInsteadOfPreview)
    if (needsEditCheck && classifySingleUriMediaKind(uri, context, intent.type) == MediaBatchKind.IMAGES) {
        onNavigate(Screen.MarkupLayers(uri))
        return
    }

    if (isBackupUri(uri, context, intent.type)) {
        onHasExtraDataType(ExtraDataType.Backup(uri.toString()))
        onGetUris(listOf(uri))
        return
    }

    if (contentRouter != null) {
        val handled = contentRouter.route(
            uri = uri,
            context = context,
            onNavigate = onNavigate,
            allSiblings = emptyList(),
            fallback = ContentFallback.None,
            mimeTypeHint = intent.type,
        )
        if (handled) return
    } else {
        if (classifySingleUriMediaKind(uri, context, intent.type) == MediaBatchKind.IMAGES) {
            onNavigate(
                Screen.ImageViewer(
                    ImageViewerInfo(
                        images = listOf(uri.toString()),
                        initialIndex = 0,
                    )
                )
            )
            return
        }
        if (intent.type?.contains("pdf", ignoreCase = true) == true) {
            onNavigate(Screen.PdfTools(Screen.PdfTools.Type.Preview(uri)))
            return
        }
    }

    // 无法直接内置预览的单文件（如 .rar/.7z/.bin/.apk 等）：弹工具选择面板兜底
    if (intent.type?.startsWith("audio/") == true) {
        onHasExtraDataType(ExtraDataType.Audio)
    } else {
        onHasExtraDataType(ExtraDataType.File)
    }
    onGetUris(listOf(uri))
}

private fun handleMultipleUrisIntent(
    intent: Intent,
    uris: List<Uri>,
    context: Context,
    onNavigate: (Screen) -> Unit,
    onGetUris: (List<Uri>) -> Unit,
    onHasExtraDataType: (ExtraDataType) -> Unit,
    contentRouter: ContentRouter?,
) {
    // 优先用 intent.type 直接短路（零 IPC）；仅泛类型时单次遍历并在出现混合类型时立即早停
    val batchKind = when {
        intent.type?.startsWith("image/") == true -> MediaBatchKind.IMAGES
        intent.type?.startsWith("audio/") == true -> MediaBatchKind.AUDIO
        intent.type?.startsWith("video/") == true -> MediaBatchKind.VIDEO
        else -> classifyMultipleUris(uris, context)
    }

    when {
        batchKind == MediaBatchKind.IMAGES && intent.action in VIEW_OR_REVIEW_ACTIONS -> {
            val images = uris.map { it.toString() }
            onNavigate(
                Screen.ImageViewer(
                    ImageViewerInfo(
                        images = images,
                        initialIndex = images.indexOf(intent.data?.toString()).coerceAtLeast(0),
                    )
                )
            )
        }

        batchKind == MediaBatchKind.IMAGES -> {
            if (intent.type?.contains("gif", ignoreCase = true) == true) {
                onHasExtraDataType(ExtraDataType.Gif)
            }
            onGetUris(uris)
        }

        batchKind == MediaBatchKind.AUDIO || batchKind == MediaBatchKind.VIDEO -> {
            val handled = contentRouter?.route(
                uri = uris.first(),
                context = context,
                onNavigate = onNavigate,
                allSiblings = uris,
                fallback = ContentFallback.None,
                mimeTypeHint = intent.type,
            ) == true
            if (!handled) {
                onHasExtraDataType(
                    if (batchKind == MediaBatchKind.AUDIO) ExtraDataType.Audio else ExtraDataType.File
                )
                onGetUris(uris)
            }
        }

        else -> {
            onNavigate(Screen.Zip(uris))
        }
    }
}

private fun classifyMultipleUris(
    uris: List<Uri>,
    context: Context,
): MediaBatchKind {
    var detected: MediaBatchKind? = null
    for (uri in uris) {
        val kind = classifySingleUriMediaKind(uri, context, mimeTypeHint = null)
        if (kind == MediaBatchKind.OTHER) return MediaBatchKind.OTHER
        if (detected == null) {
            detected = kind
        } else if (detected != kind) {
            return MediaBatchKind.OTHER
        }
    }
    return detected ?: MediaBatchKind.OTHER
}

private fun classifySingleUriMediaKind(
    uri: Uri,
    context: Context,
    mimeTypeHint: String?,
): MediaBatchKind {
    mediaKindFromMime(mimeTypeHint)?.let { return it }

    // 1. 优先从 URI 末段扩展名快速判定（零 IPC）
    val pathExt = extractPathExtension(uri)
    if (pathExt != null) {
        mediaKindFromExtension(pathExt)?.let { return it }
        if (uri.scheme != "content") return MediaBatchKind.OTHER
    }

    // 2. 查询 ContentResolver MIME
    val resolvedMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
    mediaKindFromMime(resolvedMime)?.let { return it }

    // 3. 仍无法确认时再查 DISPLAY_NAME 扩展名（最多 1 次 query）
    val displayExt = queryDisplayName(uri, context)
        ?.substringAfterLast('.', "")
        ?.lowercase()
        ?.takeIf { it.isNotBlank() && it.length <= 10 && !it.contains('/') }
    return displayExt?.let(::mediaKindFromExtension) ?: MediaBatchKind.OTHER
}

private fun mediaKindFromMime(mimeType: String?): MediaBatchKind? = when {
    mimeType == null -> null
    mimeType.startsWith("image/") -> MediaBatchKind.IMAGES
    mimeType.startsWith("audio/") -> MediaBatchKind.AUDIO
    mimeType.startsWith("video/") -> MediaBatchKind.VIDEO
    else -> null
}

private fun mediaKindFromExtension(ext: String): MediaBatchKind? = when (ext) {
    in ContentType.IMAGE_EXTENSIONS -> MediaBatchKind.IMAGES
    in ContentType.AUDIO_EXTENSIONS -> MediaBatchKind.AUDIO
    in ContentType.VIDEO_EXTENSIONS -> MediaBatchKind.VIDEO
    else -> null
}

/**
 * 零 IO 读取 ClipData 内的原始 URI，避免触发 [ClipData.clipList] 在主线程同步拷贝大文件到缓存。
 */
private fun ClipData?.rawUriList(): List<Uri> {
    if (this == null) return emptyList()
    return buildList(itemCount) {
        for (i in 0 until itemCount) {
            getItemAt(i).uri?.let(::add)
        }
    }
}

private fun Intent.extractIncomingUris(): List<Uri> {
    val clipUris = clipData.rawUriList()
    val raw = when (action) {
        Intent.ACTION_SEND -> listOfNotNull(
            parcelable<Uri>(Intent.EXTRA_STREAM) ?: clipUris.firstOrNull() ?: data
        )

        Intent.ACTION_SEND_MULTIPLE -> {
            parcelableArrayList<Uri>(Intent.EXTRA_STREAM)
                ?.filterNotNull()
                .orEmpty()
                .ifEmpty { clipUris }
                .ifEmpty { listOfNotNull(data) }
        }

        else -> {
            val dataUri = data
            if (clipUris.isNotEmpty()) {
                if (dataUri != null && dataUri !in clipUris) listOf(dataUri) + clipUris else clipUris
            } else {
                listOfNotNull(dataUri)
            }
        }
    }
    return raw.distinct()
}

private fun isBackupUri(uri: Uri, context: Context, mimeTypeHint: String?): Boolean {
    if (uri.toString().contains(BackupFileExtension, ignoreCase = true)) return true
    // 明确是图片/音视频/PDF/文档/文本时跳过 DISPLAY_NAME IPC
    val isSpecificNonBackupMime = !mimeTypeHint.isNullOrBlank() &&
        mimeTypeHint != "*/*" &&
        mimeTypeHint != "application/octet-stream"
    if (isSpecificNonBackupMime) return false
    val displayName = queryDisplayName(uri, context)
    return displayName?.contains(BackupFileExtension, ignoreCase = true) == true
}

private fun extractPathExtension(uri: Uri): String? = uri.lastPathSegment
    ?.substringBefore('?')
    ?.substringAfterLast('.', "")
    ?.lowercase()
    ?.takeIf { it.isNotBlank() && it.length <= 10 && !it.contains('/') }

private fun queryDisplayName(uri: Uri, context: Context): String? {
    if (uri.scheme != "content") return null
    return runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
