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
import com.t8rin.imagetoolbox.feature.zip.domain.ZipArchive
import com.t8rin.imagetoolbox.feature.zip.domain.ZipArchiveEntry
import com.t8rin.imagetoolbox.feature.zip.domain.ZipProgress
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.lzma.LZMACompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/**
 * TAR 以及 .tar.gz / .tar.bz2 / .tar.xz / .tar.lzma 压缩包浏览与解压。
 * TAR 是流式格式，浏览与解压都按顺序读取 header / 数据。
 */
internal class TarArchive private constructor(
    private val context: Context,
    override val name: String,
    private val tempFile: File,
    private val format: ArchiveFormat,
    private val charset: Charset,
    override val entries: List<ZipArchiveEntry>,
    private val entriesByPath: Map<String, ZipArchiveEntry>,
    override val archiveSize: Long,
    private val ioDispatcher: CoroutineContext
) : ZipArchive {

    override val totalSize: Long = entries.filterNot { it.isDirectory }.sumOf { it.size }

    override val totalCompressedSize: Long =
        if (format == ArchiveFormat.TAR) totalSize else archiveSize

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
            ArchiveExtractionHelper.extractAllToFolder(
                context = context,
                destinationTreeUri = destinationTreeUri,
                rootFolderName = rootFolderName,
                totalBytes = totalSize,
                totalFiles = fileEntries.size,
                onProgress = onProgress
            ) { session ->
                openTarStream(charset).use { tis ->
                    val seenPaths = mutableSetOf<String>()
                    var fileIndex = 0
                    while (true) {
                        coroutineContext.ensureActive()
                        val current = tis.nextEntry ?: break
                        if (current.isDirectory) continue
                        val path = ArchiveExtractionHelper.normalizedEntryPath(current.name.orEmpty())
                        if (path.isBlank() || path.endsWith("/") || !seenPaths.add(path)) continue
                        val entry = entriesByPath[path] ?: continue

                        session.writeEntry(entry, fileIndex++) { output, onBytes ->
                            // tis 由外层统一关闭，read 到当前条目末尾会返回 -1
                            ArchiveExtractionHelper.copyWithProgress(tis, output, onBytes)
                        }
                    }
                }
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
            ArchiveExtractionHelper.extractToDocument(
                context = context,
                destinationUri = destinationUri,
                totalBytes = entry.size.coerceAtLeast(0L),
                onProgress = onProgress
            ) { output, onBytes ->
                var found = false
                openTarStream(charset).use { tis ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val current = tis.nextEntry ?: break
                        if (current.isDirectory) continue
                        val path = ArchiveExtractionHelper.normalizedEntryPath(current.name.orEmpty())
                        if (path != entry.path) continue
                        ArchiveExtractionHelper.copyWithProgress(tis, output, onBytes)
                        found = true
                        break
                    }
                }
                if (!found) throw IOException("Entry not found: ${entry.path}")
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

    private fun openTarStream(charset: Charset): TarArchiveInputStream {
        return TarArchiveInputStream(openDecompressedStream(tempFile, format), charset.name())
    }

    private data class ScanResult(
        val entriesByPath: Map<String, ZipArchiveEntry>,
        val hasBrokenNames: Boolean
    )

    companion object {
        suspend fun open(
            context: Context,
            name: String,
            tempFile: File,
            format: ArchiveFormat,
            ioDispatcher: CoroutineContext
        ): TarArchive = withContext(ioDispatcher) {
            try {
                val utf8Scan = scanHeaders(tempFile, format, Charsets.UTF_8)
                // commons-compress 对 UTF-8 解码失败会替换成 '?' 而非 '�'，
                // 因此同时用严格 UTF-8 decoder 校验原始 header 文件名字节，准确识别 GBK 包
                val needsGbk = utf8Scan.hasBrokenNames || hasNonUtf8HeaderNames(tempFile, format)
                val (scan, resolvedCharset) = if (needsGbk) {
                    val gbkCharset = Charset.forName("GBK")
                    val gbkScan = runCatching { scanHeaders(tempFile, format, gbkCharset) }.getOrNull()
                    if (gbkScan != null) gbkScan to gbkCharset else utf8Scan to Charsets.UTF_8
                } else {
                    utf8Scan to Charsets.UTF_8
                }

                TarArchive(
                    context = context,
                    name = name,
                    tempFile = tempFile,
                    format = format,
                    charset = resolvedCharset,
                    entries = ArchiveExtractionHelper.sortEntries(scan.entriesByPath.values),
                    entriesByPath = scan.entriesByPath,
                    archiveSize = tempFile.length(),
                    ioDispatcher = ioDispatcher
                )
            } catch (t: Throwable) {
                tempFile.delete()
                throw t
            }
        }

        private suspend fun scanHeaders(
            file: File,
            format: ArchiveFormat,
            charset: Charset
        ): ScanResult {
            val entriesByPath = linkedMapOf<String, ZipArchiveEntry>()
            var hasBrokenNames = false

            openDecompressedStream(file, format).use { stream ->
                TarArchiveInputStream(stream, charset.name()).use { tis ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val raw = tis.nextEntry ?: break
                        val rawName = raw.name.orEmpty()
                        if (rawName.contains('�')) hasBrokenNames = true

                        val path = ArchiveExtractionHelper.normalizedEntryPath(rawName)
                        if (path.isBlank() || ArchiveExtractionHelper.isHiddenArchiveEntry(path)) continue

                        val isDirectory = raw.isDirectory || path.endsWith("/")
                        entriesByPath[path] = ZipArchiveEntry(
                            path = path,
                            size = raw.size.coerceAtLeast(0L),
                            compressedSize = 0L,
                            lastModified = raw.modTime?.time ?: 0L,
                            isDirectory = isDirectory,
                            mimeType = if (isDirectory) null else ArchiveExtractionHelper.mimeTypeOf(path)
                        )
                    }
                }
            }
            return ScanResult(entriesByPath, hasBrokenNames)
        }

        private fun openDecompressedStream(file: File, format: ArchiveFormat): InputStream {
            val fileStream = BufferedInputStream(file.inputStream())
            return try {
                when (format) {
                    ArchiveFormat.TAR_GZ -> GzipCompressorInputStream(fileStream)
                    ArchiveFormat.TAR_BZ2 -> BZip2CompressorInputStream(fileStream)
                    ArchiveFormat.TAR_XZ -> XZCompressorInputStream(fileStream)
                    ArchiveFormat.TAR_LZMA -> LZMACompressorInputStream(fileStream)
                    else -> fileStream
                }
            } catch (t: Throwable) {
                runCatching { fileStream.close() }
                throw t
            }
        }

        /**
         * 顺序读取 512 字节 tar 头块，仅对文件名区域做严格 UTF-8 解码校验；
         * 遇到非 UTF-8（如 GBK）文件名立即返回 true。解析异常时保守返回 false。
         */
        private suspend fun hasNonUtf8HeaderNames(file: File, format: ArchiveFormat): Boolean {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            val block = ByteArray(512)

            return runCatching {
                val input = BufferedInputStream(openDecompressedStream(file, format))
                input.use {
                    while (true) {
                        coroutineContext.ensureActive()
                        if (!readFullBlock(input, block)) break
                        if (block.all { byte -> byte == 0.toByte() }) break

                        val size = parseOctalSize(block) ?: break
                        val typeFlag = block[156].toInt().toChar()
                        if (typeFlag != 'x' && typeFlag != 'g') {
                            var nameLen = 0
                            while (nameLen < 100 && block[nameLen] != 0.toByte()) nameLen++
                            if (nameLen > 0) {
                                val ok = runCatching {
                                    decoder.decode(ByteBuffer.wrap(block, 0, nameLen))
                                    true
                                }.getOrDefault(false)
                                if (!ok) return@use true
                            }
                        }

                        val dataBytes = ((size + 511L) / 512L) * 512L
                        var remaining = dataBytes
                        while (remaining > 0L) {
                            val skipped = input.skip(remaining)
                            if (skipped > 0L) {
                                remaining -= skipped
                            } else if (input.read() < 0) {
                                return@use false
                            } else {
                                remaining--
                            }
                        }
                    }
                    false
                }
            }.getOrDefault(false)
        }

        private fun readFullBlock(input: InputStream, block: ByteArray): Boolean {
            var offset = 0
            while (offset < block.size) {
                val read = input.read(block, offset, block.size - offset)
                if (read < 0) return false
                offset += read
            }
            return true
        }

        private fun parseOctalSize(block: ByteArray): Long? {
            val text = block.copyOfRange(124, 136)
                .takeWhile { it != 0.toByte() }
                .toByteArray()
                .toString(StandardCharsets.US_ASCII)
                .trim()
            if (text.isEmpty() || text.any { it !in '0'..'7' }) return null
            return text.toLongOrNull(8)
        }
    }
}
