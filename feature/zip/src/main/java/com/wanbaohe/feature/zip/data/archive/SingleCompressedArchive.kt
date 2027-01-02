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
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.lzma.LZMACompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/**
 * 单文件压缩流（.gz / .bz2 / .xz / .lzma）：对外表现为只有一个文件的压缩包。
 */
internal class SingleCompressedArchive private constructor(
    private val context: Context,
    override val name: String,
    private val tempFile: File,
    private val format: ArchiveFormat,
    private val innerEntry: ZipArchiveEntry,
    override val archiveSize: Long,
    private val ioDispatcher: CoroutineContext
) : ZipArchive {

    override val entries: List<ZipArchiveEntry> = listOf(innerEntry)
    override val totalSize: Long = innerEntry.size
    override val totalCompressedSize: Long = archiveSize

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
                totalFiles = 1,
                onProgress = onProgress
            ) { session ->
                openStream(tempFile, format).use { input ->
                    session.writeEntry(innerEntry, 0) { output, onBytes ->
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
    ) {
        ensureAvailable()
        withContext(ioDispatcher) {
            ArchiveExtractionHelper.extractToDocument(
                context = context,
                destinationUri = destinationUri,
                totalBytes = totalSize,
                onProgress = onProgress
            ) { output, onBytes ->
                openStream(tempFile, format).use { input ->
                    ArchiveExtractionHelper.copyWithProgress(input, output, onBytes)
                }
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
        // 打开时解压扫描上限 512 MB，避免超大压缩炸弹卡住目录加载
        private const val MAX_UNCOMPRESSED_SCAN_BYTES = 512L * 1024L * 1024L

        suspend fun open(
            context: Context,
            name: String,
            tempFile: File,
            format: ArchiveFormat,
            ioDispatcher: CoroutineContext
        ): SingleCompressedArchive = withContext(ioDispatcher) {
            var headerInnerName: String? = null
            var mtime = 0L
            val uncompressedSize: Long

            try {
                openStream(tempFile, format).use { stream ->
                    if (stream is GzipCompressorInputStream) {
                        val meta = stream.metaData
                        headerInnerName = sanitizeInnerName(decodeGzipFileName(meta.fileName))
                        mtime = meta.modificationTime.takeIf { it > 0L } ?: 0L
                    }

                    val buffer = ByteArray(ArchiveExtractionHelper.COPY_BUFFER_SIZE)
                    var counted = 0L
                    while (counted < MAX_UNCOMPRESSED_SCAN_BYTES) {
                        coroutineContext.ensureActive()
                        val toRead = minOf(
                            buffer.size.toLong(),
                            MAX_UNCOMPRESSED_SCAN_BYTES - counted
                        ).toInt()
                        val read = stream.read(buffer, 0, toRead)
                        if (read < 0) break
                        counted += read
                    }
                    uncompressedSize = counted
                }
            } catch (t: Throwable) {
                tempFile.delete()
                throw t
            }

            val fallbackName = name.substringBeforeLast('.', name)
            val innerName = headerInnerName ?: sanitizeInnerName(fallbackName) ?: "file"
            val archiveSize = tempFile.length()
            val entry = ZipArchiveEntry(
                path = innerName,
                size = uncompressedSize,
                compressedSize = archiveSize,
                lastModified = mtime,
                isDirectory = false,
                mimeType = ArchiveExtractionHelper.mimeTypeOf(innerName)
            )

            SingleCompressedArchive(
                context = context,
                name = name,
                tempFile = tempFile,
                format = format,
                innerEntry = entry,
                archiveSize = archiveSize,
                ioDispatcher = ioDispatcher
            )
        }

        /**
         * commons-compress 按 ISO-8859-1 读取 FNAME，且非 Latin-1 文件名写入时会被 URI 百分号编码；
         * 这里先还原原始字节，再做百分号解码与严格 UTF-8 解码，兼容 GNU gzip 原始 UTF-8 文件名。
         */
        private fun decodeGzipFileName(rawFileName: String?): String? {
            if (rawFileName.isNullOrBlank()) return null
            val headerBytes = rawFileName.toByteArray(Charsets.ISO_8859_1)
            val unescaped = if (headerBytes.contains('%'.code.toByte())) {
                percentDecode(headerBytes)
            } else {
                headerBytes
            }
            return decodeUtf8Strict(unescaped)
                ?: decodeUtf8Strict(headerBytes)
                ?: rawFileName
        }

        private fun percentDecode(bytes: ByteArray): ByteArray {
            val out = ByteArray(bytes.size)
            var i = 0
            var o = 0
            while (i < bytes.size) {
                if (bytes[i] == '%'.code.toByte() && i + 2 < bytes.size) {
                    val hi = hexDigit(bytes[i + 1])
                    val lo = hexDigit(bytes[i + 2])
                    if (hi >= 0 && lo >= 0) {
                        out[o++] = ((hi shl 4) or lo).toByte()
                        i += 3
                        continue
                    }
                }
                out[o++] = bytes[i]
                i++
            }
            return if (o == out.size) out else out.copyOf(o)
        }

        private fun hexDigit(b: Byte): Int {
            val c = b.toInt() and 0xFF
            return when (c) {
                in '0'.code..'9'.code -> c - '0'.code
                in 'a'.code..'f'.code -> c - 'a'.code + 10
                in 'A'.code..'F'.code -> c - 'A'.code + 10
                else -> -1
            }
        }

        private fun decodeUtf8Strict(bytes: ByteArray): String? = runCatching {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()

        private fun sanitizeInnerName(rawName: String?): String? {
            val base = rawName.orEmpty().replace('\\', '/').substringAfterLast('/').trim()
            if (base.isBlank() || base == "." || base == ".." || base.contains('/')) return null
            return base
        }

        private fun openStream(file: File, format: ArchiveFormat): InputStream {
            val fileStream = BufferedInputStream(file.inputStream())
            return try {
                when (format) {
                    ArchiveFormat.GZ -> GzipCompressorInputStream(fileStream)
                    ArchiveFormat.BZ2 -> BZip2CompressorInputStream(fileStream)
                    ArchiveFormat.XZ -> XZCompressorInputStream(fileStream)
                    ArchiveFormat.LZMA -> LZMACompressorInputStream(fileStream)
                    else -> fileStream
                }
            } catch (t: Throwable) {
                runCatching { fileStream.close() }
                throw t
            }
        }
    }
}
