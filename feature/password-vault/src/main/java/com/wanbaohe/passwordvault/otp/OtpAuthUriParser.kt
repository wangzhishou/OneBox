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
import java.util.Locale

/**
 * 标准 Key URI Format (`otpauth://totp/...` 与 `otpauth://hotp/...`) 解析与序列化器。
 */
object OtpAuthUriParser {

    fun isOtpAuthUri(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.startsWith("otpauth://", ignoreCase = true)
    }

    fun parse(rawUri: String): Result<VaultOtpConfig> = runCatching {
        val trimmed = rawUri.trim()
        require(isOtpAuthUri(trimmed)) { "Not an otpauth URI" }

        val uri = Uri.parse(trimmed)
        val type = when (uri.host?.lowercase(Locale.US)) {
            "totp" -> OtpType.TOTP
            "hotp" -> OtpType.HOTP
            else -> error("Unsupported OTP type: ${uri.host}")
        }

        val rawSecret = uri.getQueryParameter("secret")
            ?: error("Missing secret parameter")
        val normalizedSecret = Base32Codec.normalize(rawSecret)
        require(Base32Codec.isValid(normalizedSecret)) { "Invalid Base32 secret" }

        val rawLabel = uri.path.orEmpty().removePrefix("/").trim()
        val labelIssuer: String
        val accountLabel: String
        val colonIndex = rawLabel.indexOf(':')
        if (colonIndex > 0) {
            labelIssuer = rawLabel.substring(0, colonIndex).trim()
            accountLabel = rawLabel.substring(colonIndex + 1).trim()
        } else {
            labelIssuer = ""
            accountLabel = rawLabel
        }

        val issuer = uri.getQueryParameter("issuer")?.trim().orEmpty().ifBlank { labelIssuer }
        val algorithm = when (uri.getQueryParameter("algorithm")?.trim()?.uppercase(Locale.US)) {
            "SHA256", "HMACSHA256" -> OtpAlgorithm.SHA256
            "SHA512", "HMACSHA512" -> OtpAlgorithm.SHA512
            else -> OtpAlgorithm.SHA1
        }
        val digits = uri.getQueryParameter("digits")?.toIntOrNull()?.takeIf { it == 6 || it == 8 } ?: 6
        val period = uri.getQueryParameter("period")?.toIntOrNull()?.takeIf { it > 0 } ?: 30
        val counter = uri.getQueryParameter("counter")?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L

        VaultOtpConfig(
            type = type,
            secretBase32 = normalizedSecret,
            issuer = issuer,
            label = accountLabel,
            algorithm = algorithm,
            digits = digits,
            periodSeconds = period,
            counter = counter,
        )
    }

    fun toUri(
        config: VaultOtpConfig,
        fallbackTitle: String = "",
        fallbackAccount: String = "",
    ): String {
        val host = when (config.type) {
            OtpType.TOTP -> "totp"
            OtpType.HOTP -> "hotp"
        }
        val issuer = config.issuer.trim().ifBlank { fallbackTitle.trim() }
        val account = config.label.trim().ifBlank { fallbackAccount.trim() }
        val labelSegment = when {
            issuer.isNotBlank() && account.isNotBlank() -> "$issuer:$account"
            account.isNotBlank() -> account
            issuer.isNotBlank() -> issuer
            else -> "OneBox"
        }

        val builder = Uri.Builder()
            .scheme("otpauth")
            .authority(host)
            .appendPath(labelSegment)
            .appendQueryParameter("secret", config.normalizedSecret)
        if (issuer.isNotBlank()) {
            builder.appendQueryParameter("issuer", issuer)
        }
        if (config.algorithm != OtpAlgorithm.SHA1) {
            builder.appendQueryParameter("algorithm", config.algorithm.uriValue)
        }
        if (config.digits != 6) {
            builder.appendQueryParameter("digits", config.digits.toString())
        }
        when (config.type) {
            OtpType.TOTP -> {
                if (config.periodSeconds != 30) {
                    builder.appendQueryParameter("period", config.periodSeconds.toString())
                }
            }
            OtpType.HOTP -> {
                builder.appendQueryParameter("counter", config.counter.toString())
            }
        }
        return builder.build().toString()
    }
}
