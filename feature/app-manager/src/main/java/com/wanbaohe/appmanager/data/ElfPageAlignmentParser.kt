/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.appmanager.data

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal data class ElfAlignmentResult(
    val isValidElf: Boolean,
    val is64Bit: Boolean,
    val minLoadAlignment: Long,
    val is16KbAligned: Boolean,
)

/**
 * 轻量级 ELF Header / Program Header 解析器，仅读取文件头与程序头表（通常 < 4KB），
 * 不读取整份 `.so` 内容，用于高效检测 Android 16KB 内存页对齐适配状态。
 */
internal object ElfPageAlignmentParser {

    private const val PAGE_16KB = 16384L
    private const val ELF_HEADER_SIZE_64 = 64
    private const val ELF_HEADER_SIZE_32 = 52
    private const val ELFCLASS32 = 1
    private const val ELFCLASS64 = 2
    private const val ELFDATA2LSB = 1
    private const val ELFDATA2MSB = 2
    private const val PT_LOAD = 1
    private const val MAX_PH_OFFSET = 1024 * 1024L
    private const val MAX_PH_NUM = 256
    private const val MAX_PH_ENT_SIZE = 256

    fun parse(input: InputStream): ElfAlignmentResult {
        val header = ByteArray(ELF_HEADER_SIZE_64)
        val headerRead = readFully(input, header, 0, ELF_HEADER_SIZE_64)
        if (headerRead < ELF_HEADER_SIZE_32) return invalid()

        // ELF Magic: 0x7F 'E' 'L' 'F'
        if (header[0] != 0x7F.toByte() ||
            header[1] != 'E'.code.toByte() ||
            header[2] != 'L'.code.toByte() ||
            header[3] != 'F'.code.toByte()
        ) {
            return invalid()
        }

        val elfClass = header[4].toInt() and 0xFF
        val elfData = header[5].toInt() and 0xFF
        val byteOrder = when (elfData) {
            ELFDATA2LSB -> ByteOrder.LITTLE_ENDIAN
            ELFDATA2MSB -> ByteOrder.BIG_ENDIAN
            else -> return invalid()
        }

        val is64Bit = when (elfClass) {
            ELFCLASS64 -> true
            ELFCLASS32 -> false
            else -> return invalid()
        }
        if (is64Bit && headerRead < ELF_HEADER_SIZE_64) return invalid()

        val headerBuf = ByteBuffer.wrap(header).order(byteOrder)
        val phOffset: Long
        val phEntSize: Int
        val phNum: Int

        if (is64Bit) {
            phOffset = headerBuf.getLong(32)
            phEntSize = headerBuf.getShort(54).toInt() and 0xFFFF
            phNum = headerBuf.getShort(56).toInt() and 0xFFFF
        } else {
            phOffset = headerBuf.getInt(28).toLong() and 0xFFFFFFFFL
            phEntSize = headerBuf.getShort(42).toInt() and 0xFFFF
            phNum = headerBuf.getShort(44).toInt() and 0xFFFF
        }

        if (phNum <= 0 || phNum > MAX_PH_NUM || phEntSize <= 0 || phEntSize > MAX_PH_ENT_SIZE) {
            return ElfAlignmentResult(
                isValidElf = true,
                is64Bit = is64Bit,
                minLoadAlignment = 0L,
                is16KbAligned = !is64Bit,
            )
        }
        if (phOffset < headerRead || phOffset > MAX_PH_OFFSET) {
            return ElfAlignmentResult(
                isValidElf = true,
                is64Bit = is64Bit,
                minLoadAlignment = 0L,
                is16KbAligned = !is64Bit,
            )
        }

        val toSkip = phOffset - headerRead
        if (toSkip > 0 && !skipExact(input, toSkip)) {
            return invalid(is64Bit)
        }

        val tableSize = phEntSize * phNum
        val phTable = ByteArray(tableSize)
        if (readFully(input, phTable, 0, tableSize) < tableSize) {
            return invalid(is64Bit)
        }

        val phBuf = ByteBuffer.wrap(phTable).order(byteOrder)
        var minAlign = Long.MAX_VALUE
        var hasLoadSegment = false
        var all16KbAligned = true

        for (index in 0 until phNum) {
            val base = index * phEntSize
            val pType = phBuf.getInt(base)
            if (pType != PT_LOAD) continue
            hasLoadSegment = true

            val pOffset: Long
            val pVaddr: Long
            val pAlign: Long
            if (is64Bit) {
                if (phEntSize < 56) return invalid(true)
                pOffset = phBuf.getLong(base + 8)
                pVaddr = phBuf.getLong(base + 16)
                pAlign = phBuf.getLong(base + 48)
            } else {
                if (phEntSize < 32) return invalid(false)
                pOffset = phBuf.getInt(base + 4).toLong() and 0xFFFFFFFFL
                pVaddr = phBuf.getInt(base + 8).toLong() and 0xFFFFFFFFL
                pAlign = phBuf.getInt(base + 28).toLong() and 0xFFFFFFFFL
            }

            if (pAlign in 1 until minAlign) {
                minAlign = pAlign
            }
            if (is64Bit) {
                val isPowerOfTwo = pAlign > 0L && (pAlign and (pAlign - 1L)) == 0L
                val alignOk = isPowerOfTwo &&
                    pAlign >= PAGE_16KB &&
                    ((pOffset and (PAGE_16KB - 1)) == (pVaddr and (PAGE_16KB - 1)))
                if (!alignOk) {
                    all16KbAligned = false
                }
            }
        }

        val resolvedMinAlign = if (hasLoadSegment && minAlign != Long.MAX_VALUE) minAlign else 0L
        return ElfAlignmentResult(
            isValidElf = true,
            is64Bit = is64Bit,
            minLoadAlignment = resolvedMinAlign,
            is16KbAligned = if (is64Bit) hasLoadSegment && all16KbAligned else true,
        )
    }

    private fun invalid(is64Bit: Boolean = false) = ElfAlignmentResult(
        isValidElf = false,
        is64Bit = is64Bit,
        minLoadAlignment = 0L,
        is16KbAligned = false,
    )

    private fun readFully(input: InputStream, buffer: ByteArray, offset: Int, length: Int): Int {
        var total = 0
        while (total < length) {
            val count = input.read(buffer, offset + total, length - total)
            if (count <= 0) break
            total += count
        }
        return total
    }

    private fun skipExact(input: InputStream, bytesToSkip: Long): Boolean {
        var remaining = bytesToSkip
        val scratch = ByteArray(1024)
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                val read = input.read(scratch, 0, minOf(remaining, scratch.size.toLong()).toInt())
                if (read <= 0) return false
                remaining -= read
            }
        }
        return true
    }
}
