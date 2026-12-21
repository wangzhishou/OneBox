/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.text.codec

import com.wanbaohe.core.text.format.IndentStyle
import com.wanbaohe.core.text.format.JsonFormatter
import com.wanbaohe.core.text.format.TextFormatResult
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

enum class JwtExpirationStatus {
    VALID,
    EXPIRED,
    NOT_YET_VALID,
    NO_EXPIRY,
}

data class JwtClaimSummary(
    val algorithm: String?,
    val type: String?,
    val issuer: String?,
    val subject: String?,
    val audience: String?,
    val issuedAtFormatted: String?,
    val notBeforeFormatted: String?,
    val expiresAtFormatted: String?,
    val expirationStatus: JwtExpirationStatus,
    val issuedAtEpoch: Long? = null,
    val notBeforeEpoch: Long? = null,
    val expiresAtEpoch: Long? = null,
)

data class DecodedJwt(
    val headerJson: String,
    val payloadJson: String,
    val signatureBase64Url: String,
    val claims: JwtClaimSummary,
)

/**
 * 细粒度离线 JWT 解码与 HMAC（HS256/HS384/HS512）验签器。
 */
object JwtDecoder {

    private val timeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

    fun decode(
        rawToken: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowEpochSeconds: Long = Instant.now().epochSecond,
    ): Result<DecodedJwt> = runCatching {
        val token = rawToken.trim().removePrefix("Bearer ").removePrefix("bearer ").trim()
        val parts = token.split('.')
        require(parts.size == 2 || parts.size == 3) {
            "JWT must have 2 or 3 dot-separated segments"
        }

        val headerRaw = decodeBase64Url(parts[0])
        val payloadRaw = decodeBase64Url(parts[1])
        val signature = parts.getOrNull(2).orEmpty()

        val headerPretty = (JsonFormatter.format(headerRaw, IndentStyle.TWO_SPACES) as? TextFormatResult.Success)?.text
            ?: headerRaw
        val payloadPretty = (JsonFormatter.format(payloadRaw, IndentStyle.TWO_SPACES) as? TextFormatResult.Success)?.text
            ?: payloadRaw

        val headerObj = runCatching { Json.parseToJsonElement(headerRaw) as? JsonObject }.getOrNull()
        val payloadObj = runCatching { Json.parseToJsonElement(payloadRaw) as? JsonObject }.getOrNull()

        val iat = payloadObj.longClaim("iat")
        val nbf = payloadObj.longClaim("nbf")
        val exp = payloadObj.longClaim("exp")

        val status = when {
            nbf != null && nowEpochSeconds < nbf -> JwtExpirationStatus.NOT_YET_VALID
            exp != null && nowEpochSeconds >= exp -> JwtExpirationStatus.EXPIRED
            exp != null -> JwtExpirationStatus.VALID
            else -> JwtExpirationStatus.NO_EXPIRY
        }

        DecodedJwt(
            headerJson = headerPretty,
            payloadJson = payloadPretty,
            signatureBase64Url = signature,
            claims = JwtClaimSummary(
                algorithm = headerObj.stringClaim("alg"),
                type = headerObj.stringClaim("typ"),
                issuer = payloadObj.stringClaim("iss"),
                subject = payloadObj.stringClaim("sub"),
                audience = payloadObj?.get("aud")?.toString()?.trim('"'),
                issuedAtFormatted = iat?.let { formatEpoch(it, zoneId) },
                notBeforeFormatted = nbf?.let { formatEpoch(it, zoneId) },
                expiresAtFormatted = exp?.let { formatEpoch(it, zoneId) },
                expirationStatus = status,
                issuedAtEpoch = iat,
                notBeforeEpoch = nbf,
                expiresAtEpoch = exp,
            ),
        )
    }

    /**
     * 校验 HS256 / HS384 / HS512 签名；不支持的算法返回 failure。
     */
    fun verifyHmac(rawToken: String, secret: String): Result<Boolean> = runCatching {
        val token = rawToken.trim().removePrefix("Bearer ").removePrefix("bearer ").trim()
        val parts = token.split('.')
        require(parts.size == 3 && parts[2].isNotBlank()) { "Token does not contain a signature segment" }
        val headerObj = Json.parseToJsonElement(decodeBase64Url(parts[0])) as? JsonObject
        val alg = headerObj.stringClaim("alg")?.uppercase(Locale.ROOT)
        val macAlg = when (alg) {
            "HS256" -> "HmacSHA256"
            "HS384" -> "HmacSHA384"
            "HS512" -> "HmacSHA512"
            else -> throw UnsupportedOperationException("Only HS256/HS384/HS512 verification is supported (got ${alg ?: "unknown"})")
        }
        val mac = Mac.getInstance(macAlg)
        mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), macAlg))
        val expected = mac.doFinal("${parts[0]}.${parts[1]}".toByteArray(StandardCharsets.UTF_8))
        val actual = Base64.getUrlDecoder().decode(padBase64(parts[2]))
        MessageDigest.isEqual(expected, actual)
    }

    private fun decodeBase64Url(segment: String): String {
        val bytes = Base64.getUrlDecoder().decode(padBase64(segment))
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun padBase64(input: String): String {
        val rem = input.length % 4
        return if (rem == 0) input else input + "=".repeat(4 - rem)
    }

    private fun JsonObject?.stringClaim(key: String): String? =
        (this?.get(key) as? JsonPrimitive)?.content

    private fun JsonObject?.longClaim(key: String): Long? =
        (this?.get(key) as? JsonPrimitive)?.longOrNull

    private fun formatEpoch(epochSeconds: Long, zoneId: ZoneId): String =
        timeFormatter.format(Instant.ofEpochSecond(epochSeconds).atZone(zoneId))
}
