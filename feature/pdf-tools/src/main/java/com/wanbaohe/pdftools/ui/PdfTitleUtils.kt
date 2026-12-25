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

package com.wanbaohe.pdftools.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val CACHE_TIMESTAMP_PREFIX = Regex("^\\d{10,}_")

fun cleanPdfTitle(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    return trimmed.replace(CACHE_TIMESTAMP_PREFIX, "").ifBlank { trimmed }
}

@Composable
fun rememberPdfDisplayTitle(uri: Uri?, fallback: String): String {
    val context = LocalContext.current
    val resolved by produceState<String?>(initialValue = null, key1 = uri, key2 = context) {
        val target = uri ?: return@produceState
        value = withContext(Dispatchers.IO) {
            val fromProvider = runCatching {
                context.contentResolver.query(
                    target,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else {
                        null
                    }
                }
            }.getOrNull()
            cleanPdfTitle(fromProvider ?: target.lastPathSegment)
        }
    }
    return resolved ?: cleanPdfTitle(uri?.lastPathSegment) ?: fallback
}
