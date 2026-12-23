package com.wanbaohe.express.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun shortTimeHm(raw: String): String =
    if (raw.length >= 16 && raw.getOrNull(4) == '-') raw.substring(11, 16) else raw.take(16)

fun shortDayMonth(raw: String): String =
    if (raw.length >= 10 && raw.getOrNull(4) == '-') raw.substring(5, 10) else raw.take(5)

fun stampDateText(rawTime: String, fallbackEpochMs: Long): String {
    val md = shortDayMonth(rawTime)
    if (md.length == 5 && md.getOrNull(2) == '-') return md.replace('-', '.')
    val date = runCatching {
        Instant.ofEpochMilli(fallbackEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
    }.getOrNull() ?: return ""
    return String.format(Locale.ROOT, "%02d.%02d", date.monthValue, date.dayOfMonth)
}

@Composable
fun rememberDayHeaderText(dayKey: String): String {
    val localeTag = Locale.getDefault().toLanguageTag()
    return remember(dayKey, localeTag) {
        val locale = Locale.getDefault()
        val label = runCatching {
            LocalDate.parse(dayKey).format(
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
            )
        }.getOrDefault(dayKey)
        label
    }
}

@Composable
fun rememberEpochTimeText(epochMs: Long): String {
    val localeTag = Locale.getDefault().toLanguageTag()
    return remember(epochMs, localeTag) {
        Instant.ofEpochMilli(epochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(Locale.getDefault()))
    }
}

fun isTodayKey(dayKey: String): Boolean = runCatching {
    LocalDate.parse(dayKey) == LocalDate.now()
}.getOrDefault(false)
