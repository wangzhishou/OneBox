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

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class TimestampUnit {
    SECONDS,
    MILLIS,
    MICROS,
    NANOS,
    DATE_STRING,
}

data class ParsedTimestamp(
    val detectedUnit: TimestampUnit,
    val epochSeconds: Long,
    val epochMillis: Long,
    val isoUtc: String,
    val localDateTime: String,
    val utcDateTime: String,
    val rfc1123: String,
    val zoneId: String,
)

/**
 * 细粒度时间戳与日期字符串双向解析器（支持秒/毫秒/微秒/纳秒/ISO-8601/常见日期格式）。
 */
object TimestampParser {

    private val localFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
    private val localMillisFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT)
    private val slashFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss", Locale.ROOT)
    private val rfc1123Formatter = DateTimeFormatter.RFC_1123_DATE_TIME

    fun now(zoneId: ZoneId = ZoneId.systemDefault()): ParsedTimestamp =
        fromInstant(Instant.now(), TimestampUnit.MILLIS, zoneId)

    fun parse(
        input: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Result<ParsedTimestamp> = runCatching {
        val trimmed = input.trim()
        require(trimmed.isNotEmpty()) { "Empty timestamp input" }

        val numeric = trimmed.toLongOrNull()
        if (numeric != null) {
            val absDigits = kotlin.math.abs(numeric).toString().length
            val (instant, unit) = when {
                absDigits <= 10 -> Instant.ofEpochSecond(numeric) to TimestampUnit.SECONDS
                absDigits <= 13 -> Instant.ofEpochMilli(numeric) to TimestampUnit.MILLIS
                absDigits <= 16 -> Instant.ofEpochSecond(
                    numeric / 1_000_000L,
                    (numeric % 1_000_000L) * 1_000L,
                ) to TimestampUnit.MICROS

                else -> Instant.ofEpochSecond(
                    numeric / 1_000_000_000L,
                    numeric % 1_000_000_000L,
                ) to TimestampUnit.NANOS
            }
            return@runCatching fromInstant(instant, unit, zoneId)
        }

        val instant = parseDateString(trimmed, zoneId)
            ?: throw IllegalArgumentException("Unrecognized timestamp or date format")
        fromInstant(instant, TimestampUnit.DATE_STRING, zoneId)
    }

    private fun parseDateString(text: String, zoneId: ZoneId): Instant? =
        tryInstant { Instant.parse(text) }
            ?: tryInstant { OffsetDateTime.parse(text).toInstant() }
            ?: tryInstant { ZonedDateTime.parse(text).toInstant() }
            ?: tryInstant { ZonedDateTime.parse(text, rfc1123Formatter).toInstant() }
            ?: tryInstant { LocalDateTime.parse(text, localMillisFormatter).atZone(zoneId).toInstant() }
            ?: tryInstant { LocalDateTime.parse(text, localFormatter).atZone(zoneId).toInstant() }
            ?: tryInstant { LocalDateTime.parse(text, slashFormatter).atZone(zoneId).toInstant() }
            ?: tryInstant { LocalDateTime.parse(text).atZone(zoneId).toInstant() }
            ?: tryInstant { LocalDate.parse(text).atStartOfDay(zoneId).toInstant() }

    private inline fun tryInstant(block: () -> Instant): Instant? =
        try {
            block()
        } catch (_: Exception) {
            null
        }

    private fun fromInstant(
        instant: Instant,
        unit: TimestampUnit,
        zoneId: ZoneId,
    ): ParsedTimestamp {
        val localZdt = instant.atZone(zoneId)
        val utcZdt = instant.atZone(ZoneOffset.UTC)
        return ParsedTimestamp(
            detectedUnit = unit,
            epochSeconds = instant.epochSecond,
            epochMillis = instant.toEpochMilli(),
            isoUtc = instant.toString(),
            localDateTime = localFormatter.format(localZdt),
            utcDateTime = localFormatter.format(utcZdt) + " UTC",
            rfc1123 = rfc1123Formatter.format(utcZdt),
            zoneId = zoneId.id,
        )
    }
}
