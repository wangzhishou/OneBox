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
import com.t8rin.imagetoolbox.feature.zip.domain.ArchiveUnavailableException
import com.t8rin.imagetoolbox.feature.zip.domain.EncryptedArchiveException
import com.t8rin.imagetoolbox.feature.zip.domain.ZipArchive
import com.t8rin.imagetoolbox.feature.zip.domain.ZipArchiveEntry
import com.t8rin.imagetoolbox.feature.zip.domain.ZipProgress
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.PasswordRequiredException
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.IOException
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/**
 * 7z 浏览与解压：目录只在打开时扫描一次并关闭句柄，解压时再按需打开顺序读取。
 */
internal class SevenZArchive private constructor(
    private val context: Context,
    override val name: String,
    private val tempFile: File,
    override val entries: List<ZipArchiveEntry>,
    private val entriesByPath: Map<String, ZipArchiveEntry>,
    override val archiveSize: Long,
    private val ioDispatcher: CoroutineContext
) : ZipArchive {

    override val totalSize: Long = entries.filterNot { it.isDirectory }.sumOf { it.size }

    // 7z 不暴露单条目压缩大小，用整包大小近似压缩比
    override val totalCompressedSize: Long =
        if (totalSize > 0L) archiveSize.coerceAtMost(totalSize) else 0L

    private val fileEntries: List<ZipArchiveEntry> = entries.filterNot { it.isDirectory }

    private val rootFolderName: String =
        ArchiveExtractionHelper.stripArchiveRootName(name).ifBlank { "archive" }

    @Volatile
    private var closed = false

    override suspend fun extractAll(
        destinationTreeUri: String,
        onProgress: (ZipProgress) -> Unit
    ): String {
        ensureAvailable()
        return withContext(ioDispatcher) {
            try {
                ArchiveExtractionHelper.extractAllToFolder(
                    context = context,
                    destinationTreeUri = destinationTreeUri,
                    rootFolderName = rootFolderName,
                    totalBytes = totalSize,
                    totalFiles = fileEntries.size,
                    onProgress = onProgress
                ) { session ->
                    SevenZFile.builder().setFile(tempFile).get().use { sz ->
                        val seenPaths = mutableSetOf<String>()
                        var fileIndex = 0
                        while (true) {
                            coroutineContext.ensureActive()
                            val current = sz.nextEntry ?: break
                            if (current.isDirectory) continue
                            val path = ArchiveExtractionHelper.normalizedEntryPath(current.name.orEmpty())
                            if (path.isBlank() || path.endsWith("/") || !seenPaths.add(path)) continue
                            val entry = entriesByPath[path] ?: continue

                            sz.getInputStream(current).use { input ->
                                session.writeEntry(entry, fileIndex++) { output, onBytes ->
                                    ArchiveExtractionHelper.copyWithProgress(input, output, onBytes)
                                }
                            }
                        }
                    }
                }
            } catch (e: PasswordRequiredException) {
                throw EncryptedArchiveException()
            }
        }
    }

    override suspend fun extractEntry(
        entry: ZipArchiveEntry,
        destinationUri: String,
        onProgress: (ZipProgress) -> Unit
    ) {
        ensureAvailable()
        withContext(ioDispatcher) {
            try {
                ArchiveExtractionHelper.extractToDocument(
                    context = context,
                    destinationUri = destinationUri,
                    totalBytes = entry.size.coerceAtLeast(0L),
                    onProgress = onProgress
                ) { output, onBytes ->
                    var found = false
                    SevenZFile.builder().setFile(tempFile).get().use { sz ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val current = sz.nextEntry ?: break
                            val path = ArchiveExtractionHelper.normalizedEntryPath(current.name.orEmpty())
                            if (path != entry.path) continue
                            found = true
                            if (!current.isDirectory) {
                                sz.getInputStream(current).use { input ->
                                    ArchiveExtractionHelper.copyWithProgress(input, output, onBytes)
                                }
                            }
                            break
                        }
                    }
                    if (!found) throw IOException("Entry not found: ${entry.path}")
                }
            } catch (e: PasswordRequiredException) {
                throw EncryptedArchiveException()
            }
        }
    }

    override fun close() {
        closed = true
        runCatching { tempFile.delete() }
    }

    private fun ensureAvailable() {
        if (closed || !tempFile.exists()) throw ArchiveUnavailableException()
    }

    companion object {
        suspend fun open(
            context: Context,
            name: String,
            tempFile: File,
            ioDispatcher: CoroutineContext
        ): SevenZArchive = withContext(ioDispatcher) {
            val entriesByPath = linkedMapOf<String, ZipArchiveEntry>()
            try {
                SevenZFile.builder().setFile(tempFile).get().use { sz ->
                    for (rawEntry in sz.entries) {
                        coroutineContext.ensureActive()
                        val path = ArchiveExtractionHelper.normalizedEntryPath(rawEntry.name.orEmpty())
                        if (path.isBlank() || ArchiveExtractionHelper.isHiddenArchiveEntry(path)) {
                            continue
                        }
                        val isDirectory = rawEntry.isDirectory || path.endsWith("/")
                        entriesByPath[path] = ZipArchiveEntry(
                            path = path,
                            size = rawEntry.size.coerceAtLeast(0L),
                            compressedSize = 0L,
                            lastModified = if (rawEntry.hasLastModifiedDate) {
                                rawEntry.lastModifiedDate?.time ?: 0L
                            } else {
                                0L
                            },
                            isDirectory = isDirectory,
                            mimeType = if (isDirectory) null else ArchiveExtractionHelper.mimeTypeOf(path)
                        )
                    }
                }
            } catch (e: PasswordRequiredException) {
                tempFile.delete()
                throw EncryptedArchiveException()
            } catch (t: Throwable) {
                tempFile.delete()
                throw t
            }

            SevenZArchive(
                context = context,
                name = name,
                tempFile = tempFile,
                entries = ArchiveExtractionHelper.sortEntries(entriesByPath.values),
                entriesByPath = entriesByPath,
                archiveSize = tempFile.length(),
                ioDispatcher = ioDispatcher
            )
        }
    }
}
