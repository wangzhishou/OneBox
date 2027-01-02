/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work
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

package com.wanbaohe.feature.zip.data.archive

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.t8rin.imagetoolbox.feature.zip.domain.ZipArchiveEntry
import com.t8rin.imagetoolbox.feature.zip.domain.ZipProgress
import kotlinx.coroutines.ensureActive
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlin.coroutines.coroutineContext

/**
 * 各格式压缩包共用的路径清洗、SAF 目录/文件创建与带进度的流拷贝工具。
 */
internal object ArchiveExtractionHelper {

    const val COPY_BUFFER_SIZE = 64 * 1024
    const val PROGRESS_INTERVAL_MS = 80L

    private val COMPOUND_EXTENSIONS = listOf(".tar.gz", ".tar.bz2", ".tar.xz", ".tar.lzma")

    fun normalizedEntryPath(rawName: String): String {
        val unified = rawName.replace('\\', '/')
        val trailingSlash = unified.endsWith('/')
        val segments = unified.split('/')
        if (segments.any { it == ".." }) return ""
        val cleaned = segments.filter { it.isNotEmpty() && it != "." }
        if (cleaned.isEmpty()) return ""
        val joined = cleaned.joinToString("/")
        return if (trailingSlash) "$joined/" else joined
    }

    fun isHiddenArchiveEntry(path: String): Boolean {
        val normalized = path.trimEnd('/')
        return normalized == "__MACOSX" ||
            normalized.startsWith("__MACOSX/") ||
            normalized.substringAfterLast('/') == ".DS_Store"
    }

    fun mimeTypeOf(path: String): String? {
        val extension = path.substringAfterLast('.', "").lowercase()
        if (extension.isBlank()) return null
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
    }

    fun stripArchiveRootName(archiveName: String): String {
        val lowerName = archiveName.lowercase()
        for (suffix in COMPOUND_EXTENSIONS) {
            if (lowerName.endsWith(suffix) && archiveName.length > suffix.length) {
                return archiveName.substring(0, archiveName.length - suffix.length)
            }
        }
        return archiveName.substringBeforeLast('.', archiveName)
    }

    suspend fun copyWithProgress(
        input: InputStream,
        output: OutputStream,
        onBytesCopied: (Long) -> Unit
    ) {
        val buffer = ByteArray(COPY_BUFFER_SIZE)
        while (true) {
            coroutineContext.ensureActive()
            val read = input.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            output.write(buffer, 0, read)
            onBytesCopied(read.toLong())
        }
    }

    fun ensureDirectory(
        parentPath: String,
        root: DocumentFile,
        directories: MutableMap<String, DocumentFile>
    ): DocumentFile {
        if (parentPath.isBlank()) return root

        var current = root
        var accumulatedPath = ""
        parentPath.split('/').filter { it.isNotBlank() }.forEach { segment ->
            accumulatedPath = if (accumulatedPath.isBlank()) {
                segment
            } else {
                "$accumulatedPath/$segment"
            }
            current = directories.getOrPut(accumulatedPath) {
                current.findFile(segment)?.takeIf { it.isDirectory }
                    ?: current.createDirectory(segment)
                    ?: throw IOException("Unable to create folder $segment")
            }
        }
        return current
    }

    fun createUniqueDirectory(parent: DocumentFile, preferredName: String): DocumentFile? {
        val safeName = preferredName.replace('/', '_').replace('\\', '_').ifBlank { "archive" }
        if (parent.findFile(safeName) == null) {
            parent.createDirectory(safeName)?.let { return it }
        }

        // 每次解压都落到新文件夹，避免重复解压时新旧文件混在同一目录里
        var index = 1
        while (index < 100) {
            val candidate = "$safeName ($index)"
            if (parent.findFile(candidate) == null) {
                parent.createDirectory(candidate)?.let { return it }
            }
            index++
        }
        return null
    }

    fun createUniqueFile(
        parent: DocumentFile,
        preferredName: String,
        mimeType: String?
    ): DocumentFile? {
        val safeName = preferredName.ifBlank { "file" }
        val mime = mimeType ?: "application/octet-stream"
        if (parent.findFile(safeName) == null) {
            parent.createFile(mime, safeName)?.let { file ->
                renameToDesiredName(file, safeName)
                return file
            }
        }

        val base = safeName.substringBeforeLast('.', safeName)
        val extension = safeName.substringAfterLast('.', "")
        var index = 1
        while (index < 1000) {
            val candidate = if (extension.isBlank()) {
                "$base ($index)"
            } else {
                "$base ($index).$extension"
            }
            if (parent.findFile(candidate) == null) {
                parent.createFile(mime, candidate)?.let { file ->
                    renameToDesiredName(file, candidate)
                    return file
                }
            }
            index++
        }
        return null
    }

    fun renameToDesiredName(file: DocumentFile, desiredName: String) {
        if (file.name != desiredName) {
            runCatching { file.renameTo(desiredName) }
        }
    }

    fun deleteRecursively(document: DocumentFile) {
        runCatching {
            document.listFiles().forEach { child ->
                if (child.isDirectory) deleteRecursively(child) else child.delete()
            }
        }
        runCatching { document.delete() }
    }

    fun deleteDocumentQuietly(context: Context, uri: Uri) {
        runCatching { DocumentFile.fromSingleUri(context, uri)?.delete() }
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
        runCatching { context.contentResolver.delete(uri, null, null) }
    }

    fun sortEntries(entries: Collection<ZipArchiveEntry>): List<ZipArchiveEntry> {
        return entries.sortedWith(
            compareBy<ZipArchiveEntry> { !it.isDirectory }
                .thenBy { it.path.lowercase() }
        )
    }

    /**
     * 在目标 SAF 目录下新建以压缩包命名的子文件夹并执行解压；
     * 取消或失败时把已经解出来的半成品目录整个删掉。
     */
    suspend fun extractAllToFolder(
        context: Context,
        destinationTreeUri: String,
        rootFolderName: String,
        totalBytes: Long,
        totalFiles: Int,
        onProgress: (ZipProgress) -> Unit,
        block: suspend (FolderExtractionSession) -> Unit
    ): String {
        val tree = DocumentFile.fromTreeUri(context, destinationTreeUri.toUri())
            ?: throw IOException("Unable to open destination folder")
        val root = createUniqueDirectory(tree, rootFolderName)
            ?: throw IOException("Unable to create destination folder")
        val session = FolderExtractionSession(
            context = context,
            root = root,
            reporter = ProgressReporter(totalBytes, totalFiles, onProgress)
        )

        var completed = false
        try {
            block(session)
            session.reportFinished(totalFiles)
            completed = true
            return root.uri.toString()
        } finally {
            if (!completed) deleteRecursively(root)
        }
    }

    /**
     * 把单个条目写入 SAF 目标文件，取消或失败时删除半成品目标文件。
     */
    suspend fun extractToDocument(
        context: Context,
        destinationUri: String,
        totalBytes: Long,
        onProgress: (ZipProgress) -> Unit,
        block: suspend (OutputStream, (Long) -> Unit) -> Unit
    ) {
        val reporter = ProgressReporter(totalBytes, 1, onProgress)
        val uri = destinationUri.toUri()
        var completed = false
        try {
            context.contentResolver.openOutputStream(uri, "w")?.use { rawOutput ->
                BufferedOutputStream(rawOutput).use { output ->
                    block(output) { copied ->
                        reporter.addBytes(copied)
                        reporter.report(doneFiles = 0)
                    }
                }
            } ?: throw IOException("Unable to write $destinationUri")
            reporter.report(doneFiles = 1, force = true)
            completed = true
        } finally {
            if (!completed) deleteDocumentQuietly(context, uri)
        }
    }
}

internal class FolderExtractionSession(
    private val context: Context,
    private val root: DocumentFile,
    private val reporter: ProgressReporter
) {
    private val directories = mutableMapOf("" to root)

    suspend fun writeEntry(
        entry: ZipArchiveEntry,
        index: Int,
        write: suspend (OutputStream, (Long) -> Unit) -> Unit
    ) {
        val parent = ArchiveExtractionHelper.ensureDirectory(entry.parentPath, root, directories)
        val target = ArchiveExtractionHelper.createUniqueFile(parent, entry.name, entry.mimeType)
            ?: throw IOException("Unable to create ${entry.name}")

        context.contentResolver.openOutputStream(target.uri)?.use { rawOutput ->
            BufferedOutputStream(rawOutput).use { output ->
                write(output) { copied ->
                    reporter.addBytes(copied)
                    reporter.report(doneFiles = index)
                }
            }
        } ?: throw IOException("Unable to write ${entry.name}")

        reporter.report(doneFiles = index + 1, force = true)
    }

    fun reportFinished(totalFiles: Int) {
        reporter.report(doneFiles = totalFiles, force = true)
    }
}

internal class ProgressReporter(
    private val totalBytes: Long,
    private val totalFiles: Int,
    private val onProgress: (ZipProgress) -> Unit
) {
    private var doneBytes = 0L
    private var lastReportedAt = 0L

    init {
        onProgress(ZipProgress(totalBytes = totalBytes, totalFiles = totalFiles))
    }

    fun addBytes(copied: Long) {
        doneBytes += copied
    }

    fun report(doneFiles: Int, force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (force || now - lastReportedAt >= ArchiveExtractionHelper.PROGRESS_INTERVAL_MS) {
            lastReportedAt = now
            onProgress(
                ZipProgress(
                    doneBytes = doneBytes,
                    totalBytes = totalBytes,
                    doneFiles = doneFiles,
                    totalFiles = totalFiles
                )
            )
        }
    }
}
