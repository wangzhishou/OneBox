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

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 纯 Kotlin RFC 4226 (HOTP) & RFC 6238 (TOTP) 一次性验证码生成器。
 *
 * 使用 JDK 原生 `javax.crypto.Mac`（HmacSHA1 / HmacSHA256 / HmacSHA512），零外部依赖。
 */
object OtpGenerator {

    private val DIGITS_POWER = intArrayOf(
        1,
        10,
        100,
        1_000,
        10_000,
        100_000,
        1_000_000,
        10_000_000,
        100_000_000,
    )

    fun generateHotp(
        secret: ByteArray,
        counter: Long,
        digits: Int = 6,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    ): String {
        val safeDigits = digits.coerceIn(6, 8)
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance(algorithm.macAlgorithm)
        mac.init(SecretKeySpec(secret, algorithm.macAlgorithm))
        val hash = mac.doFinal(counterBytes)

        val offset = hash[hash.lastIndex].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)

        val otp = binary % DIGITS_POWER[safeDigits]
        return otp.toString().padStart(safeDigits, '0')
    }

    fun generateSnapshot(
        config: VaultOtpConfig,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): OtpCodeSnapshot? {
        val secretBytes = runCatching { Base32Codec.decode(config.secretBase32) }.getOrNull()
            ?: return null
        return try {
            when (config.type) {
                OtpType.TOTP -> {
                    val period = config.periodSeconds.coerceAtLeast(1)
                    val nowSec = nowEpochMillis / 1000L
                    val step = Math.floorDiv(nowSec, period.toLong())
                    val code = generateHotp(secretBytes, step, config.digits, config.algorithm)
                    val nextCode = generateHotp(secretBytes, step + 1L, config.digits, config.algorithm)

                    val periodMillis = period * 1000L
                    val elapsedMillis = Math.floorMod(nowEpochMillis, periodMillis)
                    val remainingMillis = (periodMillis - elapsedMillis).coerceIn(0L, periodMillis)
                    val remainingSec = ((remainingMillis + 999L) / 1000L).toInt().coerceIn(1, period)
                    val progress = (remainingMillis.toFloat() / periodMillis.toFloat()).coerceIn(0f, 1f)

                    OtpCodeSnapshot(
                        code = code,
                        formattedCode = formatCode(code),
                        nextCode = nextCode,
                        formattedNextCode = formatCode(nextCode),
                        remainingSeconds = remainingSec,
                        periodSeconds = period,
                        progress = progress,
                        isExpiringSoon = remainingSec <= EXPIRING_SOON_THRESHOLD_SECONDS,
                    )
                }

                OtpType.HOTP -> {
                    val code = generateHotp(secretBytes, config.counter, config.digits, config.algorithm)
                    OtpCodeSnapshot(
                        code = code,
                        formattedCode = formatCode(code),
                        nextCode = null,
                        formattedNextCode = null,
                        remainingSeconds = 0,
                        periodSeconds = 0,
                        progress = 1f,
                        isExpiringSoon = false,
                    )
                }
            }
        } finally {
            secretBytes.fill(0)
        }
    }

    fun formatCode(code: String): String = when (code.length) {
        6 -> "${code.substring(0, 3)} ${code.substring(3)}"
        8 -> "${code.substring(0, 4)} ${code.substring(4)}"
        else -> code.chunked(3).joinToString(" ")
    }

    private const val EXPIRING_SOON_THRESHOLD_SECONDS = 5
}
