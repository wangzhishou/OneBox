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

import android.net.Uri
import android.util.Base64

/**
 * 零依赖 Google Authenticator 导出码解码器（`otpauth-migration://offline?data=<base64>`）。
 *
 * 直接按 Protobuf Wire Format 解码 `MigrationPayload` -> `repeated OtpParameters`，
 * 无需引入 protobuf-javalite 运行时。
 */
object GoogleAuthMigrationParser {

    fun isMigrationUri(raw: String): Boolean {
        return raw.trim().startsWith("otpauth-migration://", ignoreCase = true)
    }

    fun parse(rawUri: String): Result<List<VaultOtpConfig>> = runCatching {
        val trimmed = rawUri.trim()
        require(isMigrationUri(trimmed)) { "Not an otpauth-migration URI" }

        val uri = Uri.parse(trimmed)
        val rawData = uri.getQueryParameter("data")
            ?: error("Missing data parameter in migration URI")

        // Uri.getQueryParameter 可能把未转义的 '+' 解析为空格，还原后再兼容标准/URL-safe Base64
        val normalizedBase64 = rawData.trim().replace(' ', '+')
        val bytes = decodeBase64Flexible(normalizedBase64)
        parseMigrationPayload(bytes)
    }

    private fun decodeBase64Flexible(input: String): ByteArray {
        val sanitized = input.replace('-', '+').replace('_', '/')
        val padLen = (4 - (sanitized.length % 4)) % 4
        val padded = sanitized + "=".repeat(padLen)
        return Base64.decode(padded, Base64.DEFAULT)
    }

    private fun parseMigrationPayload(data: ByteArray): List<VaultOtpConfig> {
        val reader = ProtoReader(data, 0, data.size)
        val result = mutableListOf<VaultOtpConfig>()

        while (!reader.isAtEnd) {
            val tag = reader.readVarint().toInt()
            val fieldNumber = tag ushr 3
            val wireType = tag and 0x07

            when {
                fieldNumber == 1 && wireType == WIRE_LENGTH_DELIMITED -> {
                    val length = reader.readVarint().toInt()
                    val subSlice = reader.readBytes(length)
                    parseOtpParameters(subSlice)?.let(result::add)
                }
                else -> reader.skipField(wireType)
            }
        }
        require(result.isNotEmpty()) { "No OTP entries found in migration payload" }
        return result
    }

    private fun parseOtpParameters(data: ByteArray): VaultOtpConfig? {
        val reader = ProtoReader(data, 0, data.size)
        var secretBytes: ByteArray? = null
        var name = ""
        var issuer = ""
        var algorithm = OtpAlgorithm.SHA1
        var digits = 6
        var type = OtpType.TOTP
        var counter = 0L

        while (!reader.isAtEnd) {
            val tag = reader.readVarint().toInt()
            val fieldNumber = tag ushr 3
            val wireType = tag and 0x07

            when (fieldNumber) {
                1 -> if (wireType == WIRE_LENGTH_DELIMITED) {
                    secretBytes = reader.readBytes(reader.readVarint().toInt())
                } else reader.skipField(wireType)

                2 -> if (wireType == WIRE_LENGTH_DELIMITED) {
                    name = reader.readBytes(reader.readVarint().toInt()).toString(Charsets.UTF_8)
                } else reader.skipField(wireType)

                3 -> if (wireType == WIRE_LENGTH_DELIMITED) {
                    issuer = reader.readBytes(reader.readVarint().toInt()).toString(Charsets.UTF_8)
                } else reader.skipField(wireType)

                4 -> if (wireType == WIRE_VARINT) {
                    algorithm = when (reader.readVarint().toInt()) {
                        2 -> OtpAlgorithm.SHA256
                        3 -> OtpAlgorithm.SHA512
                        else -> OtpAlgorithm.SHA1
                    }
                } else reader.skipField(wireType)

                5 -> if (wireType == WIRE_VARINT) {
                    digits = when (reader.readVarint().toInt()) {
                        2 -> 8
                        else -> 6
                    }
                } else reader.skipField(wireType)

                6 -> if (wireType == WIRE_VARINT) {
                    type = when (reader.readVarint().toInt()) {
                        1 -> OtpType.HOTP
                        else -> OtpType.TOTP
                    }
                } else reader.skipField(wireType)

                7 -> if (wireType == WIRE_VARINT) {
                    counter = reader.readVarint().coerceAtLeast(0L)
                } else reader.skipField(wireType)

                else -> reader.skipField(wireType)
            }
        }

        val secret = secretBytes?.takeIf { it.isNotEmpty() } ?: return null
        val encodedSecret = try {
            Base32Codec.encode(secret)
        } finally {
            secret.fill(0)
        }

        val trimmedName = name.trim()
        val colonIdx = trimmedName.indexOf(':')
        val parsedIssuer: String
        val parsedLabel: String
        if (colonIdx > 0 && issuer.isBlank()) {
            parsedIssuer = trimmedName.substring(0, colonIdx).trim()
            parsedLabel = trimmedName.substring(colonIdx + 1).trim()
        } else {
            parsedIssuer = issuer.trim()
            parsedLabel = trimmedName.removePrefix("$parsedIssuer:").trim()
        }

        return VaultOtpConfig(
            type = type,
            secretBase32 = encodedSecret,
            issuer = parsedIssuer,
            label = parsedLabel,
            algorithm = algorithm,
            digits = digits,
            periodSeconds = 30,
            counter = counter,
        )
    }

    private class ProtoReader(
        private val buffer: ByteArray,
        private var pos: Int,
        private val end: Int,
    ) {
        val isAtEnd: Boolean get() = pos >= end

        fun readVarint(): Long {
            var result = 0L
            var shift = 0
            while (pos < end && shift < 64) {
                val b = buffer[pos++].toInt()
                result = result or ((b and 0x7F).toLong() shl shift)
                if ((b and 0x80) == 0) return result
                shift += 7
            }
            error("Malformed protobuf varint")
        }

        fun readBytes(length: Int): ByteArray {
            require(length >= 0 && pos + length <= end) { "Protobuf length out of bounds: $length" }
            val out = buffer.copyOfRange(pos, pos + length)
            pos += length
            return out
        }

        fun skipField(wireType: Int) {
            when (wireType) {
                WIRE_VARINT -> readVarint()
                WIRE_64BIT -> advance(8)
                WIRE_LENGTH_DELIMITED -> advance(readVarint().toInt())
                WIRE_32BIT -> advance(4)
                else -> error("Unsupported protobuf wire type: $wireType")
            }
        }

        private fun advance(count: Int) {
            require(count >= 0 && pos + count <= end) { "Protobuf skip out of bounds: $count" }
            pos += count
        }
    }

    private const val WIRE_VARINT = 0
    private const val WIRE_64BIT = 1
    private const val WIRE_LENGTH_DELIMITED = 2
    private const val WIRE_32BIT = 5
}
