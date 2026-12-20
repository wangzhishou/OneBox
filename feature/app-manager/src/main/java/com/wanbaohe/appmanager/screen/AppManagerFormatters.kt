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

package com.wanbaohe.appmanager.screen

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object AppManagerFormatters {

    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L * 1024L -> {
                String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
            }

            safe >= 1024L * 1024L -> {
                String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            }

            safe >= 1024L -> {
                String.format(Locale.US, "%.1f KB", safe / 1024.0)
            }

            else -> "$safe B"
        }
    }

    fun formatAlignment(alignmentBytes: Long): String {
        if (alignmentBytes <= 0L) return "—"
        return if (alignmentBytes % 1024L == 0L) {
            "${alignmentBytes / 1024L} KB"
        } else {
            "$alignmentBytes B"
        }
    }

    fun formatTimestamp(epochMillis: Long): String {
        if (epochMillis <= 0L) return "—"
        return runCatching {
            Instant.ofEpochMilli(epochMillis)
                .atZone(ZoneId.systemDefault())
                .format(dateTimeFormatter)
        }.getOrDefault("—")
    }
}
