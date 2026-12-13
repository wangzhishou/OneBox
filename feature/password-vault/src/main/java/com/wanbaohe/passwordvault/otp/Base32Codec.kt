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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.passwordvault.otp

import java.util.Locale

/**
 * 纯 Kotlin RFC 4648 Base32 编解码器。
 *
 * 宽容处理现实中各网站颁发的非规范密钥（大小写混写、空格分组、短横线分隔、省略 `=` padding）。
 */
object Base32Codec {

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    private val DECODE_TABLE = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { index, ch ->
            this[ch.code] = index
        }
    }

    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when {
                ch.isWhitespace() || ch == '-' || ch == '=' -> continue
                else -> sb.append(ch.uppercaseChar())
            }
        }
        return sb.toString()
    }

    fun isValid(input: String): Boolean {
        val normalized = normalize(input)
        if (normalized.isEmpty()) return false
        for (ch in normalized) {
            val code = ch.code
            if (code >= DECODE_TABLE.size || DECODE_TABLE[code] < 0) return false
        }
        return (normalized.length * 5) / 8 > 0
    }

    fun decode(input: String): ByteArray {
        val normalized = normalize(input)
        require(normalized.isNotEmpty()) { "Base32 input is empty" }

        val outLength = (normalized.length * 5) / 8
        require(outLength > 0) { "Base32 input too short" }

        val output = ByteArray(outLength)
        var buffer = 0
        var bitsLeft = 0
        var outIndex = 0

        for (ch in normalized) {
            val code = ch.code
            val value = if (code < DECODE_TABLE.size) DECODE_TABLE[code] else -1
            require(value >= 0) { "Invalid Base32 character: $ch" }

            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                if (outIndex < output.size) {
                    output[outIndex++] = ((buffer ushr bitsLeft) and 0xFF).toByte()
                }
            }
        }
        return output
    }

    fun encode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder((bytes.size * 8 + 4) / 5)
        var buffer = 0
        var bitsLeft = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                bitsLeft -= 5
                sb.append(ALPHABET[(buffer ushr bitsLeft) and 0x1F])
            }
        }
        if (bitsLeft > 0) {
            sb.append(ALPHABET[(buffer shl (5 - bitsLeft)) and 0x1F])
        }
        return sb.toString().uppercase(Locale.US)
    }
}
