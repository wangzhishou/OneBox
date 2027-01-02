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
import com.t8rin.imagetoolbox.feature.zip.domain.UnsupportedArchiveCompressionException
import com.t8rin.imagetoolbox.feature.zip.domain.ZipArchive
import com.t8rin.imagetoolbox.feature.zip.domain.ZipArchiveEntry
import com.t8rin.imagetoolbox.feature.zip.domain.ZipProgress
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.Calendar
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/**
 * 纯 Kotlin 的 RAR 4.x / RAR 5.0 目录解析与未压缩（stored）条目提取。
 * 加密条目与压缩算法压缩的条目仅支持浏览，解压时分别抛出对应业务异常。
 */
internal class RarArchive private constructor(
    private val context: Context,
    override val name: String,
    private val tempFile: File,
    override val entries: List<ZipArchiveEntry>,
    private val entriesByPath: Map<String, RarEntryInfo>,
    override val archiveSize: Long,
    private val ioDispatcher: CoroutineContext
) : ZipArchive {

    override val totalSize: Long = entries.filterNot { it.isDirectory }.sumOf { it.size }

    override val totalCompressedSize: Long =
        entries.filterNot { it.isDirectory }.sumOf { it.compressedSize }

    private val fileEntries: List<RarEntryInfo> =
        entries.filterNot { it.isDirectory }.mapNotNull { entriesByPath[it.path] }

    private val rootFolderName: String =
        ArchiveExtractionHelper.stripArchiveRootName(name).ifBlank { "archive" }

    @Volatile
    private var closed = false

    override suspend fun extractAll(
        destinationTreeUri: String,
        onProgress: (ZipProgress) -> Unit
    ): String {
        ensureAvailable()
        // 先整体检查目标条目，避免解出一半才因不支持/加密而失败
        ensureExtractable(fileEntries)
        return withContext(ioDispatcher) {
            ArchiveExtractionHelper.extractAllToFolder(
                context = context,
                destinationTreeUri = destinationTreeUri,
                rootFolderName = rootFolderName,
                totalBytes = totalSize,
                totalFiles = fileEntries.size,
                onProgress = onProgress
            ) { session ->
                RandomAccessFile(tempFile, "r").use { raf ->
                    fileEntries.forEachIndexed { index, info ->
                        coroutineContext.ensureActive()
                        session.writeEntry(info.entry, index) { output, onBytes ->
                            copyStoredData(raf, info.dataOffset, info.packedSize, output, onBytes)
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
        val info = entriesByPath[entry.path]
            ?: throw IOException("Entry not found: ${entry.path}")
        ensureExtractable(listOf(info))

        withContext(ioDispatcher) {
            ArchiveExtractionHelper.extractToDocument(
                context = context,
                destinationUri = destinationUri,
                totalBytes = info.entry.size.coerceAtLeast(0L),
                onProgress = onProgress
            ) { output, onBytes ->
                RandomAccessFile(tempFile, "r").use { raf ->
                    copyStoredData(raf, info.dataOffset, info.packedSize, output, onBytes)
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

    private fun ensureExtractable(targets: List<RarEntryInfo>) {
        if (targets.any { it.isEncrypted }) throw EncryptedArchiveException()
        if (targets.any { it.compressionMethod != 0 }) throw UnsupportedArchiveCompressionException()
    }

    private suspend fun copyStoredData(
        raf: RandomAccessFile,
        dataOffset: Long,
        length: Long,
        output: OutputStream,
        onBytesCopied: (Long) -> Unit
    ) {
        raf.seek(dataOffset)
        var remaining = length.coerceAtLeast(0L)
        val buffer = ByteArray(ArchiveExtractionHelper.COPY_BUFFER_SIZE)
        while (remaining > 0L) {
            coroutineContext.ensureActive()
            val toRead = minOf(buffer.size.toLong(), remaining).toInt()
            val read = raf.read(buffer, 0, toRead)
            if (read < 0) throw EOFException("Unexpected end of stored RAR entry data")
            output.write(buffer, 0, read)
            remaining -= read
            onBytesCopied(read.toLong())
        }
    }

    private data class RarEntryInfo(
        val entry: ZipArchiveEntry,
        val dataOffset: Long,
        val packedSize: Long,
        val compressionMethod: Int,
        val isEncrypted: Boolean
    )

    companion object {
        private val RAR4_SIGNATURE = byteArrayOf(
            0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x00
        )
        private val RAR5_SIGNATURE = byteArrayOf(
            0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01, 0x00
        )

        suspend fun open(
            context: Context,
            name: String,
            tempFile: File,
            ioDispatcher: CoroutineContext
        ): RarArchive = withContext(ioDispatcher) {
            try {
                val infos = RandomAccessFile(tempFile, "r").use { raf ->
                    val head = readPrefix(raf, 8)
                    when {
                        startsWith(head, RAR5_SIGNATURE) -> parseRar5(raf, raf.length())
                        startsWith(head, RAR4_SIGNATURE) -> parseRar4(raf, raf.length())
                        else -> throw IOException("Invalid RAR signature")
                    }
                }
                val entriesByPath = LinkedHashMap<String, RarEntryInfo>()
                infos.forEach { info ->
                    if (info.entry.path !in entriesByPath) entriesByPath[info.entry.path] = info
                }

                RarArchive(
                    context = context,
                    name = name,
                    tempFile = tempFile,
                    entries = ArchiveExtractionHelper.sortEntries(entriesByPath.values.map { it.entry }),
                    entriesByPath = entriesByPath,
                    archiveSize = tempFile.length(),
                    ioDispatcher = ioDispatcher
                )
            } catch (t: Throwable) {
                tempFile.delete()
                throw t
            }
        }

        private fun readPrefix(raf: RandomAccessFile, count: Int): ByteArray {
            raf.seek(0)
            val buffer = ByteArray(count)
            var offset = 0
            while (offset < count) {
                val read = raf.read(buffer, offset, count - offset)
                if (read < 0) break
                offset += read
            }
            return if (offset == count) buffer else buffer.copyOf(offset)
        }

        private fun startsWith(source: ByteArray, prefix: ByteArray): Boolean {
            if (source.size < prefix.size) return false
            return prefix.indices.all { source[it] == prefix[it] }
        }

        private suspend fun parseRar5(raf: RandomAccessFile, fileLength: Long): List<RarEntryInfo> {
            val result = mutableListOf<RarEntryInfo>()
            raf.seek(RAR5_SIGNATURE.size.toLong())

            while (raf.filePointer + 5 <= fileLength) {
                coroutineContext.ensureActive()
                val blockStart = raf.filePointer
                skipFully(raf, 4) // headerCrc (uint32 LE)
                val headerSize = readVint(raf)
                val headerStart = raf.filePointer
                val headerEnd = headerStart + headerSize
                if (headerSize <= 0L || headerEnd > fileLength || headerEnd <= headerStart) break

                val headerType = readVint(raf, headerEnd)
                val headerFlags = readVint(raf, headerEnd)
                val extraAreaSize = if ((headerFlags and 0x01L) != 0L) readVint(raf, headerEnd) else 0L
                val dataSize = if ((headerFlags and 0x02L) != 0L) readVint(raf, headerEnd) else 0L
                val nextBlockOffset = headerEnd + dataSize

                when (headerType) {
                    4L -> throw EncryptedArchiveException() // 压缩包头部加密
                    5L -> return result // 压缩包结束块
                    2L -> {
                        val info = readRar5FileHeader(
                            raf = raf,
                            headerStart = headerStart,
                            headerEnd = headerEnd,
                            extraAreaSize = extraAreaSize,
                            dataSize = dataSize
                        )
                        if (info != null) result.add(info)
                    }
                }

                if (nextBlockOffset <= blockStart || nextBlockOffset > fileLength) break
                raf.seek(nextBlockOffset)
            }
            return result
        }

        private fun readRar5FileHeader(
            raf: RandomAccessFile,
            headerStart: Long,
            headerEnd: Long,
            extraAreaSize: Long,
            dataSize: Long
        ): RarEntryInfo? {
            val fieldsEnd = (headerEnd - extraAreaSize).coerceIn(headerStart, headerEnd)
            if (fieldsEnd < raf.filePointer) return null
            val fileFlags = readVint(raf, fieldsEnd)
            val unpackedSize = readVint(raf, fieldsEnd)
            readVint(raf, fieldsEnd) // attributes

            var mtime = 0L
            if ((fileFlags and 0x02L) != 0L) {
                mtime = readUInt32LE(raf, fieldsEnd) * 1000L
            }
            if ((fileFlags and 0x04L) != 0L) {
                if (raf.filePointer + 4L > fieldsEnd) return null
                skipFully(raf, 4) // data CRC32
            }

            val compressionInfo = readVint(raf, fieldsEnd)
            val method = ((compressionInfo shr 7) and 0x07L).toInt()
            readVint(raf, fieldsEnd) // hostOs

            val nameLen = readVint(raf, fieldsEnd)
            if (nameLen < 0L || nameLen > fieldsEnd - raf.filePointer || nameLen > Int.MAX_VALUE) {
                return null
            }
            val nameBytes = ByteArray(nameLen.toInt())
            raf.readFully(nameBytes)
            val rawName = String(nameBytes, StandardCharsets.UTF_8)

            val isEncrypted = hasEncryptionExtraRecord(raf, headerEnd, extraAreaSize)
            val isDirectory = (fileFlags and 0x01L) != 0L || rawName.endsWith("/") || rawName.endsWith('\\')
            val path = ArchiveExtractionHelper.normalizedEntryPath(rawName)
            if (path.isBlank() || ArchiveExtractionHelper.isHiddenArchiveEntry(path)) return null

            val packedSize = dataSize.coerceAtLeast(0L)
            return RarEntryInfo(
                entry = ZipArchiveEntry(
                    path = path,
                    size = unpackedSize.coerceAtLeast(0L),
                    compressedSize = packedSize,
                    lastModified = mtime,
                    isDirectory = isDirectory,
                    mimeType = if (isDirectory) null else ArchiveExtractionHelper.mimeTypeOf(path)
                ),
                dataOffset = headerEnd,
                packedSize = packedSize,
                compressionMethod = method,
                isEncrypted = isEncrypted
            )
        }

        private fun hasEncryptionExtraRecord(
            raf: RandomAccessFile,
            headerEnd: Long,
            extraAreaSize: Long
        ): Boolean {
            if (extraAreaSize <= 0L) return false
            val extraStart = headerEnd - extraAreaSize
            if (extraStart < 0L || extraStart >= headerEnd) return false

            return try {
                raf.seek(extraStart)
                while (raf.filePointer < headerEnd) {
                    val beforeRecord = raf.filePointer
                    val recSize = readVint(raf, headerEnd)
                    if (recSize <= 0L) break
                    val recDataStart = raf.filePointer
                    val recEnd = (recDataStart + recSize).coerceAtMost(headerEnd)
                    if (recDataStart >= recEnd) break
                    val recType = readVint(raf, recEnd)
                    if (recType == 0x01L) return true

                    val nextRecord = recDataStart + recSize
                    if (nextRecord <= beforeRecord || nextRecord > headerEnd) break
                    raf.seek(nextRecord)
                }
                false
            } catch (_: Exception) {
                false
            }
        }

        private suspend fun parseRar4(raf: RandomAccessFile, fileLength: Long): List<RarEntryInfo> {
            val result = mutableListOf<RarEntryInfo>()
            raf.seek(RAR4_SIGNATURE.size.toLong())

            while (raf.filePointer + 7 <= fileLength) {
                coroutineContext.ensureActive()
                val blockStart = raf.filePointer
                readUInt16LE(raf) // headCrc
                val headType = raf.readUnsignedByte()
                val headFlags = readUInt16LE(raf)
                val headSize = readUInt16LE(raf).toLong()
                val hasAddSize = (headFlags and 0x8000) != 0 || headType == 0x74
                val addSize = if (hasAddSize) readUInt32LE(raf) else 0L
                val headerEnd = blockStart + headSize
                if (headSize < 7L || headerEnd > fileLength) break

                var nextBlockOffset = headerEnd + addSize

                when (headType) {
                    0x73 -> {
                        // 主块：0x0080 表示加密了文件头
                        if ((headFlags and 0x0080) != 0) throw EncryptedArchiveException()
                    }
                    0x7B -> return result // 结束块
                    0x74 -> {
                        val (info, fileNextOffset) =
                            readRar4FileEntry(raf, headerEnd, headFlags, addSize) ?: (null to nextBlockOffset)
                        if (info != null) result.add(info)
                        if (fileNextOffset > blockStart && fileNextOffset <= fileLength) {
                            nextBlockOffset = fileNextOffset
                        }
                    }
                }

                if (nextBlockOffset <= blockStart || nextBlockOffset > fileLength) break
                raf.seek(nextBlockOffset)
            }
            return result
        }

        /** 返回 (条目信息, 下一块偏移)。 */
        private fun readRar4FileEntry(
            raf: RandomAccessFile,
            headerEnd: Long,
            headFlags: Int,
            packSizeLow: Long
        ): Pair<RarEntryInfo?, Long>? {
            // unpSize(4) + hostOs(1) + crc(4) + ftime(4) + unpVer(1) + method(1) + nameSize(2) + attr(4) = 21
            if (raf.filePointer + 21L > headerEnd) return null

            val unpSizeLow = readUInt32LE(raf)
            raf.readUnsignedByte() // hostOs
            skipFully(raf, 4) // fileCrc
            val ftime = readUInt32LE(raf)
            raf.readUnsignedByte() // unpVer
            val methodByte = raf.readUnsignedByte()
            val nameSize = readUInt16LE(raf).toLong()
            readUInt32LE(raf) // attr

            var packedSize = packSizeLow
            var unpackedSize = unpSizeLow
            if ((headFlags and 0x0100) != 0) { // LHD_LARGE
                if (raf.filePointer + 8L > headerEnd) return null
                val highPackSize = readUInt32LE(raf)
                val highUnpSize = readUInt32LE(raf)
                packedSize = (highPackSize shl 32) or packSizeLow
                unpackedSize = (highUnpSize shl 32) or unpSizeLow
            }

            val dataOffset = headerEnd
            val nextBlockOffset = dataOffset + packedSize
            if (nameSize > headerEnd - raf.filePointer || nameSize > Int.MAX_VALUE.toLong()) {
                return null to nextBlockOffset
            }
            val nameBytes = ByteArray(nameSize.toInt())
            raf.readFully(nameBytes)

            val rawName = decodeRar4Name(nameBytes, (headFlags and 0x0200) != 0)
            val path = ArchiveExtractionHelper.normalizedEntryPath(rawName)
            if (path.isBlank() || ArchiveExtractionHelper.isHiddenArchiveEntry(path)) {
                return null to nextBlockOffset
            }

            val isEncrypted = (headFlags and 0x0004) != 0
            val isDirectory = (headFlags and 0x00E0) == 0x00E0 || rawName.endsWith("/") || rawName.endsWith('\\')
            val validPackedSize = packedSize.coerceAtLeast(0L)

            val info = RarEntryInfo(
                entry = ZipArchiveEntry(
                    path = path,
                    size = unpackedSize.coerceAtLeast(0L),
                    compressedSize = validPackedSize,
                    lastModified = dosTimeToMillis(ftime),
                    isDirectory = isDirectory,
                    mimeType = if (isDirectory) null else ArchiveExtractionHelper.mimeTypeOf(path)
                ),
                dataOffset = dataOffset,
                packedSize = validPackedSize,
                compressionMethod = if (methodByte == 0x30) 0 else (methodByte - 0x30).coerceAtLeast(1),
                isEncrypted = isEncrypted
            )
            return info to nextBlockOffset
        }

        private fun decodeRar4Name(bytes: ByteArray, isUnicode: Boolean): String {
            val ansiPart = if (isUnicode) {
                val zeroIndex = bytes.indexOf(0)
                if (zeroIndex >= 0) bytes.copyOf(zeroIndex) else bytes
            } else {
                bytes
            }
            val utf8 = String(ansiPart, Charsets.UTF_8)
            return if (utf8.contains('�')) {
                runCatching { String(ansiPart, Charset.forName("GBK")) }.getOrDefault(utf8)
            } else {
                utf8
            }
        }

        private fun dosTimeToMillis(dosTime: Long): Long {
            if (dosTime <= 0L) return 0L
            return runCatching {
                val second = (dosTime and 0x1F) * 2
                val minute = (dosTime shr 5) and 0x3F
                val hour = (dosTime shr 11) and 0x1F
                val day = (dosTime shr 16) and 0x1F
                val month = (dosTime shr 21) and 0x0F
                val year = ((dosTime shr 25) and 0x7F) + 1980
                Calendar.getInstance().apply {
                    clear()
                    set(year.toInt(), (month - 1).toInt(), day.toInt(), hour.toInt(), minute.toInt(), second.toInt())
                }.timeInMillis
            }.getOrDefault(0L)
        }

        private fun skipFully(raf: RandomAccessFile, bytes: Int) {
            val next = raf.filePointer + bytes
            raf.seek(next)
        }

        private fun readVint(raf: RandomAccessFile, limit: Long = Long.MAX_VALUE): Long {
            var value = 0L
            var shift = 0
            while (shift < 64) {
                if (raf.filePointer >= limit) throw IOException("Unexpected end of RAR header")
                val byte = raf.read()
                if (byte < 0) throw EOFException("Unexpected EOF in RAR vint")
                value = value or ((byte and 0x7F).toLong() shl shift)
                if ((byte and 0x80) == 0) return value
                shift += 7
            }
            throw IOException("RAR vint is too long")
        }

        private fun readUInt16LE(raf: RandomAccessFile): Int {
            val b0 = raf.read()
            val b1 = raf.read()
            if ((b0 or b1) < 0) throw EOFException("Unexpected EOF reading uint16")
            return b0 or (b1 shl 8)
        }

        private fun readUInt32LE(raf: RandomAccessFile, limit: Long = Long.MAX_VALUE): Long {
            if (raf.filePointer + 4 > limit) throw IOException("Unexpected end of RAR header")
            val b0 = raf.read()
            val b1 = raf.read()
            val b2 = raf.read()
            val b3 = raf.read()
            if ((b0 or b1 or b2 or b3) < 0) throw EOFException("Unexpected EOF reading uint32")
            return (b0.toLong()) or (b1.toLong() shl 8) or (b2.toLong() shl 16) or (b3.toLong() shl 24)
        }
    }
}
