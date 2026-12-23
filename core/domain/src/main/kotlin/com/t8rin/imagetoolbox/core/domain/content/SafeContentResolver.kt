/*
 * OneBox is a free AI agent and toolbox for Android
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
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

package com.t8rin.imagetoolbox.core.domain.content

import android.content.ContentResolver
import android.net.Uri
import java.io.InputStream

/**
 * 外部 content:// URI 的安全读取扩展。
 *
 * 分享/选文件/历史记录带来的 URI 只有临时读权限(如 WhatsApp 媒体 provider),
 * 授权过期或被撤销后 query/getType/openInputStream 会抛 SecurityException。
 * 统一在这里归一为 null,交给调用方已有的空值/IO 异常分支处理,避免直接抛穿协程崩溃。
 */

fun ContentResolver.safeQueryString(uri: Uri, column: String): String? = runCatching {
    query(uri, arrayOf(column), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(column)
            if (index >= 0 && !cursor.isNull(index)) cursor.getString(index) else null
        } else {
            null
        }
    }
}.getOrNull()

fun ContentResolver.safeQueryLong(uri: Uri, column: String): Long? = runCatching {
    query(uri, arrayOf(column), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(column)
            if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else null
        } else {
            null
        }
    }
}.getOrNull()

fun ContentResolver.safeGetType(uri: Uri): String? =
    runCatching { getType(uri) }.getOrNull()

fun ContentResolver.safeOpenInputStream(uri: Uri): InputStream? =
    runCatching { openInputStream(uri) }.getOrNull()
