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

package com.wanbaohe.common.editor

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.shifenmiao.database.recent_access.entity.RecentAccessEntity
import java.io.File

/**
 * 编辑器观察共享最近文件表时的查询上限：避免与文件查看器、PDF、播放器共用 50 条截断后丢失更早的文档。
 */
const val EDITOR_RECENT_QUERY_LIMIT = 500

/**
 * 从最近访问记录中提取真实文件扩展名（小写、不含点）。
 *
 * 优先从 [RecentAccessEntity.pathHint] 与解码后的 [RecentAccessEntity.uri] 提取真实文件名扩展名，
 * 再回落到 [RecentAccessEntity.displayName]，避免 Markdown 以带版本号的文章标题（如 "Release 1.0"）
 * 作为显示名时被误判为未知扩展名。提供 [allowedExtensions] 时，优先命中白名单中的扩展名。
 */
fun RecentAccessEntity.resolveExtension(allowedExtensions: Set<String>? = null): String {
    val candidates = listOfNotNull(
        pathHint?.let(::extractExtension),
        runCatching { Uri.decode(uri) }.getOrDefault(uri).let(::extractExtension),
        extractExtension(displayName),
    )
    if (allowedExtensions != null) {
        candidates.firstOrNull { it in allowedExtensions }?.let { return it }
    }
    return candidates.firstOrNull().orEmpty()
}

/**
 * 探测目标 URI 当前是否可读。必须在 IO 线程调用。
 */
fun isEditorUriReadable(context: Context, uri: Uri): Boolean {
    if (uri.scheme.equals("file", ignoreCase = true)) {
        val path = uri.path ?: return false
        val file = File(path)
        return file.exists() && file.canRead()
    }
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
    }.getOrDefault(false)
}

/**
 * 尝试为 SAF 选中的 content:// URI 持久化读写权限，避免重启后最近文件失效。
 */
fun takePersistableEditorPermission(context: Context, uri: Uri) {
    if (!uri.scheme.equals("content", ignoreCase = true)) return
    val rwFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    val granted = runCatching {
        context.contentResolver.takePersistableUriPermission(uri, rwFlags)
        true
    }.getOrDefault(false)
    if (!granted) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }
}

private fun extractExtension(candidate: String): String? {
    val fileName = candidate
        .substringBefore('?')
        .substringBefore('#')
        .substringAfterLast('/')
        .substringAfterLast(':')
    if ('.' !in fileName) return null
    val ext = fileName.substringAfterLast('.').lowercase()
    return ext.takeIf { it.isNotBlank() && it.length <= 12 && it.all(Char::isLetterOrDigit) }
}
