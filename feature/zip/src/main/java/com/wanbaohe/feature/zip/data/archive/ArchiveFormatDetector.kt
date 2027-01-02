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

import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.lzma.LZMACompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream

internal enum class ArchiveFormat {
    ZIP,
    SEVEN_Z,
    TAR,
    TAR_GZ,
    TAR_BZ2,
    TAR_XZ,
    TAR_LZMA,
    GZ,
    BZ2,
    XZ,
    LZMA,
    RAR,
}

internal object ArchiveFormatDetector {

    val SUPPORTED_EXTENSIONS = setOf(
        "zip", "7z", "tar", "gz", "bz2", "xz", "lzma", "tgz", "tbz", "tbz2", "txz", "rar"
    )

    val SUPPORTED_MIME_TYPES = setOf(
        "application/zip",
        "application/x-zip-compressed",
        "application/x-7z-compressed",
        "application/x-tar",
        "application/gzip",
        "application/x-gzip",
        "application/x-bzip2",
        "application/x-xz",
        "application/x-lzma",
        "application/x-rar-compressed",
        "application/vnd.rar"
    )

    private val USTAR_MAGIC = intArrayOf(0x75, 0x73, 0x74, 0x61, 0x72)

    fun isSupportedArchive(displayName: String, mimeType: String?): Boolean {
        val extension = displayName.substringAfterLast('.', "").lowercase()
        val normalizedMime = mimeType?.lowercase()?.substringBefore(';')?.trim()
        return extension in SUPPORTED_EXTENSIONS || normalizedMime in SUPPORTED_MIME_TYPES
    }

    fun detect(file: File, displayName: String, mimeType: String?): ArchiveFormat? {
        val lowerName = displayName.lowercase()
        val rawHeader = readHeadBytes(file, 512)

        if (rawHeader != null && rawHeader.isNotEmpty()) {
            when {
                matchesMagic(rawHeader, 0x50, 0x4B, 0x03, 0x04) ||
                    matchesMagic(rawHeader, 0x50, 0x4B, 0x05, 0x06) ||
                    matchesMagic(rawHeader, 0x50, 0x4B, 0x07, 0x08) -> return ArchiveFormat.ZIP

                matchesMagic(rawHeader, 0x37, 0x7A, 0xBC, 0xAF, 0x27, 0x1C) -> return ArchiveFormat.SEVEN_Z

                matchesMagic(rawHeader, 0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x00) ||
                    matchesMagic(rawHeader, 0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01, 0x00) ->
                    return ArchiveFormat.RAR

                matchesMagic(rawHeader, 0x1F, 0x8B) -> {
                    val peek = peekDecompressed(file) { stream -> GzipCompressorInputStream(stream) }
                    return if (isTarHeader(peek) || lowerName.endsWith(".tar.gz") || lowerName.endsWith(".tgz")) {
                        ArchiveFormat.TAR_GZ
                    } else {
                        ArchiveFormat.GZ
                    }
                }

                matchesMagic(rawHeader, 0x42, 0x5A, 0x68) -> {
                    val peek = peekDecompressed(file) { stream -> BZip2CompressorInputStream(stream) }
                    return if (
                        isTarHeader(peek) ||
                        lowerName.endsWith(".tar.bz2") ||
                        lowerName.endsWith(".tbz") ||
                        lowerName.endsWith(".tbz2")
                    ) {
                        ArchiveFormat.TAR_BZ2
                    } else {
                        ArchiveFormat.BZ2
                    }
                }

                matchesMagic(rawHeader, 0xFD, 0x37, 0x7A, 0x58, 0x5A, 0x00) -> {
                    val peek = peekDecompressed(file) { stream -> XZCompressorInputStream(stream) }
                    return if (
                        isTarHeader(peek) ||
                        lowerName.endsWith(".tar.xz") ||
                        lowerName.endsWith(".txz")
                    ) {
                        ArchiveFormat.TAR_XZ
                    } else {
                        ArchiveFormat.XZ
                    }
                }

                isTarHeader(rawHeader) -> return ArchiveFormat.TAR
            }
        }

        return detectBySuffix(file, lowerName) ?: detectByMime(mimeType)
    }

    private fun detectBySuffix(file: File, lowerName: String): ArchiveFormat? {
        return when {
            lowerName.endsWith(".tar.lzma") -> ArchiveFormat.TAR_LZMA
            lowerName.endsWith(".lzma") -> {
                val peek = peekDecompressed(file) { stream -> LZMACompressorInputStream(stream) }
                if (isTarHeader(peek)) ArchiveFormat.TAR_LZMA else ArchiveFormat.LZMA
            }
            lowerName.endsWith(".tar") -> ArchiveFormat.TAR
            lowerName.endsWith(".zip") -> ArchiveFormat.ZIP
            lowerName.endsWith(".7z") -> ArchiveFormat.SEVEN_Z
            lowerName.endsWith(".rar") -> ArchiveFormat.RAR
            lowerName.endsWith(".tar.gz") || lowerName.endsWith(".tgz") -> ArchiveFormat.TAR_GZ
            lowerName.endsWith(".tar.bz2") || lowerName.endsWith(".tbz") || lowerName.endsWith(".tbz2") ->
                ArchiveFormat.TAR_BZ2
            lowerName.endsWith(".tar.xz") || lowerName.endsWith(".txz") -> ArchiveFormat.TAR_XZ
            lowerName.endsWith(".gz") -> ArchiveFormat.GZ
            lowerName.endsWith(".bz2") -> ArchiveFormat.BZ2
            lowerName.endsWith(".xz") -> ArchiveFormat.XZ
            else -> null
        }
    }

    private fun detectByMime(mimeType: String?): ArchiveFormat? {
        return when (mimeType?.lowercase()?.substringBefore(';')?.trim()) {
            "application/zip", "application/x-zip-compressed" -> ArchiveFormat.ZIP
            "application/x-7z-compressed" -> ArchiveFormat.SEVEN_Z
            "application/x-tar" -> ArchiveFormat.TAR
            "application/gzip", "application/x-gzip" -> ArchiveFormat.GZ
            "application/x-bzip2" -> ArchiveFormat.BZ2
            "application/x-xz" -> ArchiveFormat.XZ
            "application/x-lzma" -> ArchiveFormat.LZMA
            "application/x-rar-compressed", "application/vnd.rar" -> ArchiveFormat.RAR
            else -> null
        }
    }

    fun isTarHeader(header: ByteArray): Boolean {
        if (header.size < 263) return false
        for (i in USTAR_MAGIC.indices) {
            if ((header[257 + i].toInt() and 0xFF) != USTAR_MAGIC[i]) return false
        }
        return true
    }

    private fun matchesMagic(header: ByteArray, vararg magic: Int): Boolean {
        if (header.size < magic.size) return false
        for (i in magic.indices) {
            if ((header[i].toInt() and 0xFF) != magic[i]) return false
        }
        return true
    }

    private fun readHeadBytes(file: File, maxBytes: Int): ByteArray? {
        return runCatching {
            BufferedInputStream(file.inputStream()).use { input -> readUpTo(input, maxBytes) }
        }.getOrNull()
    }

    private fun peekDecompressed(file: File, opener: (InputStream) -> InputStream): ByteArray {
        return runCatching {
            BufferedInputStream(file.inputStream()).use { fileStream ->
                opener(fileStream).use { compressed -> readUpTo(compressed, 512) }
            }
        }.getOrDefault(ByteArray(0))
    }

    private fun readUpTo(input: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(maxBytes)
        var offset = 0
        while (offset < maxBytes) {
            val read = input.read(buffer, offset, maxBytes - offset)
            if (read <= 0) break
            offset += read
        }
        return if (offset == maxBytes) buffer else buffer.copyOf(offset)
    }
}
