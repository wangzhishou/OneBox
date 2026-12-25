/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.t8rin.imagetoolbox.feature.compare.presentation.components.model

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class CompareFileMeta(
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val format: String,
)

private fun queryMeta(
    resolver: ContentResolver,
    uri: Uri,
    width: Int,
    height: Int,
): CompareFileMeta {
    var sizeBytes = -1L
    var format = ""
    var displayName = ""
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE, OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && !cursor.isNull(idx)) sizeBytes = cursor.getLong(idx)
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) displayName = cursor.getString(nameIdx)
            }
        }
    }
    if (sizeBytes <= 0L) {
        runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                sizeBytes = afd.length
            }
        }
    }
    runCatching {
        resolver.getType(uri)?.let { mime ->
            val subtype = mime.substringAfter('/', "").substringBefore('+', "")
            if (subtype.isNotBlank()) format = subtype.uppercase(Locale.ROOT)
        }
    }
    if (format.isBlank()) {
        val fromName = displayName.substringAfterLast('.', "").uppercase(Locale.ROOT)
        format = if (fromName.length in 2..4) fromName else ""
    }
    if (format.isBlank()) {
        val ext = (uri.lastPathSegment ?: "").substringAfterLast('.', "").uppercase(Locale.ROOT)
        format = if (ext.length in 2..4) ext else "IMG"
    }
    var srcW = 0
    var srcH = 0
    runCatching {
        resolver.openInputStream(uri)?.use { input ->
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, opts)
            srcW = opts.outWidth
            srcH = opts.outHeight
        }
    }
    return CompareFileMeta(
        width = if (srcW > 0) srcW else width,
        height = if (srcH > 0) srcH else height,
        sizeBytes = sizeBytes.coerceAtLeast(0L),
        format = format,
    )
}

@Composable
fun rememberCompareFileMeta(entry: CompareEntry?): CompareFileMeta? {
    val resolver = LocalContext.current.contentResolver
    val uri = entry?.uri
    val bitmap = entry?.image
    val state by produceState<CompareFileMeta?>(initialValue = null, uri, bitmap) {
        if (uri == null || bitmap == null) {
            value = null
        } else {
            value = withContext(Dispatchers.IO) {
                runCatching { queryMeta(resolver, uri, bitmap.width, bitmap.height) }
                    .getOrElse { CompareFileMeta(bitmap.width, bitmap.height, 0L, "IMG") }
            }
        }
    }
    return state
}
