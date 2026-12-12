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
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.videotools.ui

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import java.io.File

internal sealed interface OriginalDeletePlan {
    /** Android 11+ 标准 MediaStore（含由本地 Photo Picker URI 映射得到的 MediaStore URI），直接走系统删除确认弹窗。 */
    data class SystemMediaStoreDelete(val mediaStoreUri: Uri) : OriginalDeletePlan

    /** SAF DocumentProvider 且声明 FLAG_SUPPORTS_DELETE，走应用内确认后再调 DocumentsContract.deleteDocument。 */
    data class SafDocumentDelete(val documentUri: Uri) : OriginalDeletePlan

    /** Android 10 及以下或本地 file:// URI，走应用内确认后直接删除。 */
    data class DirectDelete(val uri: Uri) : OriginalDeletePlan

    /** 云相册 Photo Picker 或只读 Provider，无法删除，界面隐藏删除按钮。 */
    data object Unsupported : OriginalDeletePlan
}

/**
 * 解析视频输入 URI 的删除策略，解决 Android 13+ Photo Picker 只读 URI 直接删必败的问题。
 */
internal object VideoOriginalDeleteHelper {

    fun resolvePlan(context: Context, rawUri: Uri?): OriginalDeletePlan {
        if (rawUri == null) return OriginalDeletePlan.Unsupported

        if (rawUri.scheme == "file") {
            val path = rawUri.path
            return if (!path.isNullOrBlank() && File(path).canWrite()) {
                OriginalDeletePlan.DirectDelete(rawUri)
            } else {
                OriginalDeletePlan.Unsupported
            }
        }
        if (rawUri.scheme != "content") return OriginalDeletePlan.Unsupported

        // 1. MediaStore 或本地 Photo Picker URI
        if (rawUri.authority == MediaStore.AUTHORITY) {
            val targetMediaUri = resolveMediaStoreVideoUri(rawUri) ?: return OriginalDeletePlan.Unsupported
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                OriginalDeletePlan.SystemMediaStoreDelete(targetMediaUri)
            } else {
                OriginalDeletePlan.DirectDelete(targetMediaUri)
            }
        }

        // 2. SAF DocumentProvider URI（优先尝试通过 MediaStore.getMediaUri 映射为系统确认删除）
        if (DocumentsContract.isDocumentUri(context, rawUri)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val mapped = runCatching { MediaStore.getMediaUri(context, rawUri) }.getOrNull()
                if (mapped != null) {
                    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        OriginalDeletePlan.SystemMediaStoreDelete(mapped)
                    } else {
                        OriginalDeletePlan.DirectDelete(mapped)
                    }
                }
            }
            if (supportsDocumentDelete(context, rawUri)) {
                return OriginalDeletePlan.SafDocumentDelete(rawUri)
            }
            return OriginalDeletePlan.Unsupported
        }

        return OriginalDeletePlan.Unsupported
    }

    fun executeDirectOrSafDelete(context: Context, plan: OriginalDeletePlan): Boolean {
        return when (plan) {
            is OriginalDeletePlan.SafDocumentDelete -> runCatching {
                DocumentsContract.deleteDocument(context.contentResolver, plan.documentUri)
            }.getOrDefault(false)

            is OriginalDeletePlan.DirectDelete -> {
                if (plan.uri.scheme == "file") {
                    runCatching { File(plan.uri.path.orEmpty()).delete() }.getOrDefault(false)
                } else {
                    runCatching { context.contentResolver.delete(plan.uri, null, null) > 0 }
                        .getOrDefault(false)
                }
            }

            is OriginalDeletePlan.SystemMediaStoreDelete,
            OriginalDeletePlan.Unsupported -> false
        }
    }

    /**
     * 将本机 Photo Picker URI（`content://media/picker/.../photopicker/media/<id>` 等）
     * 还原为标准 `MediaStore.Video.Media.EXTERNAL_CONTENT_URI/<id>`；云相册 URI 返回 null。
     */
    private fun resolveMediaStoreVideoUri(uri: Uri): Uri? {
        val segments = uri.pathSegments
        val first = segments.firstOrNull() ?: return null
        if (first == "external" || first == "external_primary" || first == "internal") {
            return uri.lastPathSegment?.toLongOrNull()?.let { uri }
        }
        if (first == "picker" || first == "picker_get_content") {
            val isLocalPhotoPicker = segments.contains("com.android.providers.media.photopicker") ||
                (segments.size == 3 && segments.last().all { it.isDigit() })
            if (!isLocalPhotoPicker) return null
            val mediaId = uri.lastPathSegment?.toLongOrNull() ?: return null
            return ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, mediaId)
        }
        return null
    }

    private fun supportsDocumentDelete(context: Context, uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(DocumentsContract.Document.COLUMN_FLAGS),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) {
                    val flags = cursor.getInt(0)
                    (flags and DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0
                } else {
                    false
                }
            } ?: false
        }.getOrDefault(false)
    }
}
