/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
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

package com.t8rin.imagetoolbox.feature.zip.data

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.feature.zip.domain.ArchiveAccessDeniedException
import com.t8rin.imagetoolbox.feature.zip.domain.EncryptedArchiveException
import com.t8rin.imagetoolbox.feature.zip.domain.UnsupportedArchiveFormatException
import com.t8rin.imagetoolbox.feature.zip.domain.ZipArchive
import com.t8rin.imagetoolbox.feature.zip.domain.ZipArchiveEntry
import com.t8rin.imagetoolbox.feature.zip.domain.ZipManager
import com.t8rin.imagetoolbox.feature.zip.domain.ZipProgress
import com.t8rin.imagetoolbox.feature.zip.domain.ZipSourceFile
import com.wanbaohe.feature.zip.data.archive.ArchiveExtractionHelper
import com.wanbaohe.feature.zip.data.archive.ArchiveFormat
import com.wanbaohe.feature.zip.data.archive.ArchiveFormatDetector
import com.wanbaohe.feature.zip.data.archive.RarArchive
import com.wanbaohe.feature.zip.data.archive.SevenZArchive
import com.wanbaohe.feature.zip.data.archive.SingleCompressedArchive
import com.wanbaohe.feature.zip.data.archive.TarArchive
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import kotlin.coroutines.coroutineContext

internal class AndroidZipManager @Inject constructor(
    @ApplicationContext private val context: Context,
    dispatchersHolder: DispatchersHolder
) : DispatchersHolder by dispatchersHolder, ZipManager {

    override suspend fun describeSources(uris: List<String>): List<ZipSourceFile> =
        withContext(ioDispatcher) {
            uris.mapIndexed { index, raw ->
                val uri = raw.toUri()
                val resolvedName = resolveDisplayName(uri)
                val name = resolvedName ?: uri.lastPathSegment ?: "file_${index + 1}"
                ZipSourceFile(
                    uri = raw,
                    name = name,
                    size = resolveSize(uri),
                    extension = name.substringAfterLast('.', "").lowercase(),
                    mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                )
            }
        }

    override suspend fun compress(
        files: List<String>,
        destinationUri: String,
        onProgress: (ZipProgress) -> Unit
    ) = withContext(ioDispatcher) {
        if (files.isEmpty()) return@withContext

        val totalFiles = files.size
        val totalBytes = files.sumOf { resolveSize(it.toUri()) }
        var doneBytes = 0L
        var lastReportedAt = 0L

        fun report(doneFiles: Int, force: Boolean = false) {
            val now = SystemClock.elapsedRealtime()
            if (force || now - lastReportedAt >= ArchiveExtractionHelper.PROGRESS_INTERVAL_MS) {
                lastReportedAt = now
                onProgress(
                    ZipProgress(
                        doneBytes = if (totalBytes > 0L) doneBytes.coerceAtMost(totalBytes) else doneBytes,
                        totalBytes = totalBytes,
                        doneFiles = doneFiles,
                        totalFiles = totalFiles
                    )
                )
            }
        }

        onProgress(ZipProgress(totalBytes = totalBytes, totalFiles = totalFiles))

        var completed = false
        try {
            val usedNames = mutableSetOf<String>()
            context.contentResolver
                .openOutputStream(destinationUri.toUri(), "w")
                ?.use { rawOutput ->
                    ZipOutputStream(BufferedOutputStream(rawOutput)).use { output ->
                        files.forEachIndexed { index, rawUri ->
                            coroutineContext.ensureActive()

                            val uri = rawUri.toUri()
                            val sourceName = resolveDisplayName(uri) ?: "file_${index + 1}"
                            val entryName = uniqueEntryName(sourceName, usedNames)

                            context.contentResolver.openInputStream(uri)?.use { rawInput ->
                                output.putNextEntry(ZipEntry(entryName))
                                BufferedInputStream(rawInput).use { input ->
                                    ArchiveExtractionHelper.copyWithProgress(input, output) { copied ->
                                        doneBytes += copied
                                        report(doneFiles = index)
                                    }
                                }
                                output.closeEntry()
                            } ?: throw IOException("Unable to read $uri")

                            report(doneFiles = index + 1, force = true)
                        }
                    }
                } ?: throw IOException("Unable to write $destinationUri")

            report(doneFiles = totalFiles, force = true)
            completed = true
        } finally {
            // 取消/失败时把已经创建出来的半成品压缩包删掉
            if (!completed) ArchiveExtractionHelper.deleteDocumentQuietly(context, destinationUri.toUri())
        }
    }

    override suspend fun displayName(uri: String): String? = withContext(ioDispatcher) {
        resolveDisplayName(uri.toUri())
    }

    override suspend fun openArchive(
        uri: String,
        onProgress: (ZipProgress) -> Unit
    ): ZipArchive = withContext(ioDispatcher) {
        val archiveUri = uri.toUri()
        val displayName = resolveDisplayName(archiveUri) ?: "archive"
        val mimeType = runCatching { context.contentResolver.getType(archiveUri) }.getOrNull()

        cleanupCacheOnFirstUse()
        val tempFile = copyToCache(
            uri = archiveUri,
            totalBytes = resolveSize(archiveUri),
            onProgress = onProgress
        )
        try {
            when (val format = ArchiveFormatDetector.detect(tempFile, displayName, mimeType)) {
                null -> throw UnsupportedArchiveFormatException()
                ArchiveFormat.ZIP -> openZipArchive(displayName, tempFile)
                ArchiveFormat.SEVEN_Z ->
                    SevenZArchive.open(context, displayName, tempFile, ioDispatcher)
                ArchiveFormat.TAR,
                ArchiveFormat.TAR_GZ,
                ArchiveFormat.TAR_BZ2,
                ArchiveFormat.TAR_XZ,
                ArchiveFormat.TAR_LZMA ->
                    TarArchive.open(context, displayName, tempFile, format, ioDispatcher)
                ArchiveFormat.GZ,
                ArchiveFormat.BZ2,
                ArchiveFormat.XZ,
                ArchiveFormat.LZMA ->
                    SingleCompressedArchive.open(context, displayName, tempFile, format, ioDispatcher)
                ArchiveFormat.RAR ->
                    RarArchive.open(context, displayName, tempFile, ioDispatcher)
            }
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    private fun openZipArchive(displayName: String, tempFile: File): ZipArchive {
        var openedZip: ZipFile? = null
        try {
            val zipFile = openZipFile(tempFile)
            openedZip = zipFile
            val entriesByPath = linkedMapOf<String, Pair<ZipArchiveEntry, ZipEntry>>()

            zipFile.entries().toList().forEach { zipEntry ->
                val path = ArchiveExtractionHelper.normalizedEntryPath(zipEntry.name)
                if (path.isBlank() || ArchiveExtractionHelper.isHiddenArchiveEntry(path)) {
                    return@forEach
                }

                val isDirectory = zipEntry.isDirectory || path.endsWith("/")
                val entry = ZipArchiveEntry(
                    path = path,
                    size = zipEntry.size.coerceAtLeast(0L),
                    compressedSize = zipEntry.compressedSize.coerceAtLeast(0L),
                    lastModified = zipEntry.time,
                    isDirectory = isDirectory,
                    mimeType = if (isDirectory) null else ArchiveExtractionHelper.mimeTypeOf(path)
                )
                entriesByPath[path] = entry to zipEntry
            }

            val sortedEntries = ArchiveExtractionHelper.sortEntries(
                entriesByPath.values.map { it.first }
            )

            return AndroidZipArchive(
                name = displayName,
                tempFile = tempFile,
                zipFile = zipFile,
                entries = sortedEntries,
                entriesByPath = entriesByPath.mapValues { it.value.second },
                archiveSize = tempFile.length()
            )
        } catch (t: Throwable) {
            runCatching { openedZip?.close() }
            // Android 的 ZipFile 遇到传统加密条目会在构造时抛
            // ZipException("invalid CEN header (encrypted entry)")，这里转成可读的业务异常
            if (t is ZipException && t.message?.contains("encrypt", ignoreCase = true) == true) {
                throw EncryptedArchiveException()
            }
            throw t
        }
    }

    private suspend fun copyToCache(
        uri: Uri,
        totalBytes: Long,
        onProgress: (ZipProgress) -> Unit
    ): File {
        val cacheDirectory = File(context.cacheDir, ZIP_CACHE_DIRECTORY).apply { mkdirs() }
        val tempFile = File.createTempFile("archive_", ".bin", cacheDirectory)
        var copiedBytes = 0L
        var lastReportedAt = 0L

        fun report(force: Boolean = false) {
            val now = SystemClock.elapsedRealtime()
            if (force || now - lastReportedAt >= ArchiveExtractionHelper.PROGRESS_INTERVAL_MS) {
                lastReportedAt = now
                onProgress(
                    ZipProgress(
                        doneBytes = copiedBytes,
                        totalBytes = totalBytes
                    )
                )
            }
        }

        onProgress(ZipProgress(totalBytes = totalBytes))
        try {
            openArchiveInputStream(uri)?.use { input ->
                BufferedInputStream(input).use { buffered ->
                    BufferedOutputStream(tempFile.outputStream()).use { output ->
                        ArchiveExtractionHelper.copyWithProgress(buffered, output) { copied ->
                            copiedBytes += copied
                            report()
                        }
                    }
                }
            } ?: throw archiveReadFailure(uri)
            report(force = true)
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
        return tempFile
    }

    /**
     * file:// 直开无读权限时 openInputStream 会抛 SecurityException、返回 null，
     * 或把 EACCES 包成 FileNotFoundException("... Permission denied")，
     * 统一转成 [ArchiveAccessDeniedException]，页面据此走 SAF 授权引导而非笼统报错。
     */
    private fun openArchiveInputStream(uri: Uri): InputStream? {
        return try {
            context.contentResolver.openInputStream(uri)
        } catch (e: SecurityException) {
            throw if (uri.scheme == "file") ArchiveAccessDeniedException() else e
        } catch (e: FileNotFoundException) {
            throw if (uri.scheme == "file" && isFileAccessDenied(uri, e)) {
                ArchiveAccessDeniedException()
            } else e
        }
    }

    private fun isFileAccessDenied(uri: Uri, e: FileNotFoundException): Boolean {
        val message = e.message.orEmpty()
        if (message.contains("EACCES") || message.contains("Permission denied")) return true
        val file = uri.path?.let(::File) ?: return false
        return file.exists() && !file.canRead()
    }

    private fun archiveReadFailure(uri: Uri): Exception {
        return if (uri.scheme == "file") ArchiveAccessDeniedException()
        else IOException("Unable to read $uri")
    }

    /**
     * Java 的 ZipFile 在条目没有置 UTF-8 标志时默认按 UTF-8 解文件名。
     * Windows 资源管理器 / 老版 WinRAR / 7-Zip 常用 GBK 且不置标志，
     * 这里先按 UTF-8 打开，发现替换字符再退回 GBK 重开。
     */
    private fun openZipFile(file: File): ZipFile {
        val utf8Zip = ZipFile(file, Charsets.UTF_8)
        val hasBrokenNames = runCatching {
            utf8Zip.entries().toList().any { it.name.contains('�') }
        }.getOrDefault(false)

        if (!hasBrokenNames) return utf8Zip

        runCatching { utf8Zip.close() }
        return runCatching {
            ZipFile(file, Charset.forName("GBK"))
        }.getOrElse {
            ZipFile(file)
        }
    }

    /**
     * ZipEntry 不暴露加密标志，打开一次输入流来探测；
     * 传统加密条目会在 getInputStream 时直接抛 ZipException。
     */
    private fun isZipEntryEncrypted(zipFile: ZipFile, entry: ZipEntry): Boolean = runCatching {
        zipFile.getInputStream(entry).use { }
        false
    }.getOrElse { throwable ->
        throwable is ZipException &&
            throwable.message?.contains("encrypt", ignoreCase = true) == true
    }

    /**
     * 进程被强杀时 close() 不会执行，cacheDir 里会残留临时压缩包。
     * 每个进程第一次打开压缩包时清空一次；此时本进程还没有打开任何包，
     * 不会误删正在使用的缓存。
     */
    private fun cleanupCacheOnFirstUse() {
        synchronized(cacheLock) {
            if (cacheCleaned) return
            cacheCleaned = true
            runCatching {
                File(context.cacheDir, ZIP_CACHE_DIRECTORY)
                    .listFiles()
                    ?.forEach { it.delete() }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") {
            return uri.path?.substringAfterLast('/')?.let(Uri::decode)
        }
        // 目录树 URI（解压目标）在 OpenableColumns 里没有 DISPLAY_NAME，需按 tree 取
        if (runCatching { DocumentsContract.isTreeUri(uri) }.getOrDefault(false)) {
            runCatching { DocumentFile.fromTreeUri(context, uri)?.name }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }
        }
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index != -1 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull() ?: runCatching {
            DocumentFile.fromSingleUri(context, uri)?.name
        }.getOrNull()
    }

    private fun resolveSize(uri: Uri): Long {
        if (uri.scheme == "file") {
            return runCatching { File(uri.path!!).length() }.getOrDefault(0L)
        }
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index != -1 && cursor.moveToFirst() && !cursor.isNull(index)) {
                    cursor.getLong(index)
                } else null
            }
        }.getOrNull() ?: 0L
    }

    private fun uniqueEntryName(
        originalName: String,
        usedNames: MutableSet<String>
    ): String {
        val safeName = originalName.ifBlank { "file" }
        if (usedNames.add(safeName)) return safeName

        val base = safeName.substringBeforeLast('.', safeName)
        val extension = safeName.substringAfterLast('.', "")
        var index = 1
        while (true) {
            val candidate = if (extension.isBlank()) {
                "$base ($index)"
            } else {
                "$base ($index).$extension"
            }
            if (usedNames.add(candidate)) return candidate
            index++
        }
    }

    private inner class AndroidZipArchive(
        override val name: String,
        private val tempFile: File,
        private val zipFile: ZipFile,
        override val entries: List<ZipArchiveEntry>,
        private val entriesByPath: Map<String, ZipEntry>,
        override val archiveSize: Long
    ) : ZipArchive {

        override val totalSize: Long =
            entries.filterNot { it.isDirectory }.sumOf { it.size }

        override val totalCompressedSize: Long =
            entries.filterNot { it.isDirectory }.sumOf { it.compressedSize }

        private val fileEntries: List<ZipArchiveEntry> =
            entries.filterNot { it.isDirectory }

        private val rootFolderName: String =
            ArchiveExtractionHelper.stripArchiveRootName(name).ifBlank { "archive" }

        /**
         * 加密条目只会在解压时暴露，先探一遍再把整个解压拒掉，
         * 避免解到一半才失败、留下半成品。
         */
        private fun ensureNoEncryptedEntries() {
            val encrypted = fileEntries.any { item ->
                val zipEntry = entriesByPath[item.path] ?: return@any false
                isZipEntryEncrypted(zipFile, zipEntry)
            }
            if (encrypted) throw EncryptedArchiveException()
        }

        override suspend fun extractAll(
            destinationTreeUri: String,
            onProgress: (ZipProgress) -> Unit
        ): String = withContext(ioDispatcher) {
            // 有一个加密条目就整包拒绝，避免解出一半才报错
            ensureNoEncryptedEntries()

            ArchiveExtractionHelper.extractAllToFolder(
                context = context,
                destinationTreeUri = destinationTreeUri,
                rootFolderName = rootFolderName,
                totalBytes = totalSize,
                totalFiles = fileEntries.size,
                onProgress = onProgress
            ) { session ->
                fileEntries.forEachIndexed { index, entry ->
                    coroutineContext.ensureActive()

                    val zipEntry = entriesByPath[entry.path]
                        ?: return@forEachIndexed
                    zipFile.getInputStream(zipEntry).use { input ->
                        session.writeEntry(entry, index) { output, onBytes ->
                            ArchiveExtractionHelper.copyWithProgress(input, output, onBytes)
                        }
                    }
                }
            }
        }

        override suspend fun extractEntry(
            entry: ZipArchiveEntry,
            destinationUri: String,
            onProgress: (ZipProgress) -> Unit
        ) = withContext(ioDispatcher) {
            val zipEntry = entriesByPath[entry.path]
                ?: throw IOException("Entry not found: ${entry.path}")
            if (isZipEntryEncrypted(zipFile, zipEntry)) throw EncryptedArchiveException()

            ArchiveExtractionHelper.extractToDocument(
                context = context,
                destinationUri = destinationUri,
                totalBytes = entry.size.coerceAtLeast(0L),
                onProgress = onProgress
            ) { output, onBytes ->
                zipFile.getInputStream(zipEntry).use { input ->
                    ArchiveExtractionHelper.copyWithProgress(input, output, onBytes)
                }
            }
        }

        override fun close() {
            runCatching { zipFile.close() }
            tempFile.delete()
        }
    }

    private val cacheLock = Any()
    private var cacheCleaned = false

    private companion object {
        const val ZIP_CACHE_DIRECTORY = "zip_browser"
    }
}
