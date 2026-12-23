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

package com.shifenmiao.ai.service

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.t8rin.imagetoolbox.core.data.utils.SafUriUtils
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * SAF（Storage Access Framework）目录树操作辅助类。
 *
 * 在无 MANAGE_EXTERNAL_STORAGE 的设备或渠道（如 Google Play / FOSS）上，
 * 当用户通过 `ACTION_OPEN_DOCUMENT_TREE` 授予了目录持久权限后，
 * `java.io.File` 仍会被分区存储拦截，需通过此类经由 `DocumentFile` / `ContentResolver`
 * 完成列目录、读写、创建、删除、重命名、复制和移动。
 */
internal object SafAgentFileHelper {

    fun resolveDocument(
        context: Context,
        treeUri: Uri,
        targetFile: File?,
        createMissingParents: Boolean = false,
    ): DocumentFile? {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        if (targetFile == null) return root
        val treeFile = SafUriUtils.treeUriToFileUri(treeUri)?.path?.let(::File) ?: return null
        val treePath = runCatching { treeFile.canonicalPath }.getOrDefault(treeFile.absolutePath)
            .trimEnd(File.separatorChar)
        val targetPath = runCatching { targetFile.canonicalPath }.getOrDefault(targetFile.absolutePath)
        if (targetPath == treePath) return root
        if (!targetPath.startsWith(treePath + File.separator)) return null

        val relativeSegments = targetPath.removePrefix(treePath + File.separator)
            .split(File.separatorChar)
            .filter { it.isNotBlank() }

        var current: DocumentFile = root
        for (segment in relativeSegments) {
            val next = current.findFile(segment)
                ?: if (createMissingParents) current.createDirectory(segment) else return null
            current = next ?: return null
        }
        return current
    }

    fun resolveOrCreateFile(
        context: Context,
        treeUri: Uri,
        targetFile: File,
        mimeType: String? = null,
    ): DocumentFile? {
        val parentFile = targetFile.parentFile ?: return null
        val parentDoc = resolveDocument(
            context = context,
            treeUri = treeUri,
            targetFile = parentFile,
            createMissingParents = true,
        ) ?: return null
        val existing = parentDoc.findFile(targetFile.name)
        if (existing != null) return existing
        return parentDoc.createFile(mimeType ?: "application/octet-stream", targetFile.name)
    }

    fun resolveOrCreateDirectory(
        context: Context,
        treeUri: Uri,
        targetFile: File,
    ): DocumentFile? {
        return resolveDocument(
            context = context,
            treeUri = treeUri,
            targetFile = targetFile,
            createMissingParents = true,
        )
    }

    fun listChildren(context: Context, treeUri: Uri, targetDir: File?): List<DocumentFile>? {
        val dirDoc = resolveDocument(context, treeUri, targetDir) ?: return null
        if (!dirDoc.isDirectory) return null
        return dirDoc.listFiles().toList()
    }

    fun readText(context: Context, doc: DocumentFile): String? {
        return runCatching {
            context.contentResolver.openInputStream(doc.uri)?.bufferedReader(StandardCharsets.UTF_8)?.use {
                it.readText()
            }
        }.getOrNull()
    }

    fun writeText(
        context: Context,
        doc: DocumentFile,
        content: String,
        append: Boolean = false,
    ): Boolean {
        val mode = if (append) "wa" else "wt"
        return runCatching {
            context.contentResolver.openOutputStream(doc.uri, mode)?.use { out ->
                out.write(content.toByteArray(StandardCharsets.UTF_8))
                out.flush()
            } != null
        }.recoverCatching {
            // 部分 Provider 不支持 "wt"，回退为 "w"
            if (!append) {
                context.contentResolver.openOutputStream(doc.uri, "w")?.use { out ->
                    out.write(content.toByteArray(StandardCharsets.UTF_8))
                    out.flush()
                } != null
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun copyDocumentContent(
        context: Context,
        sourceUri: Uri,
        targetDoc: DocumentFile,
    ): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                context.contentResolver.openOutputStream(targetDoc.uri, "wt")?.use { output ->
                    input.copyTo(output)
                } != null
            } ?: false
        }.getOrDefault(false)
    }

    fun displayPathOf(treeUri: Uri, targetFile: File?): String {
        if (targetFile != null) return targetFile.absolutePath
        return runCatching {
            if (DocumentsContract.isTreeUri(treeUri)) {
                DocumentsContract.getTreeDocumentId(treeUri).substringAfter(':')
            } else {
                treeUri.toString()
            }
        }.getOrDefault(treeUri.toString())
    }
}
