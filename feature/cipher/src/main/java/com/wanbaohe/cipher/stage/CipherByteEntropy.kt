/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * You may obtain a copy of the Apache License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.cipher.stage

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ln

internal const val SAMPLE_LIMIT_BYTES: Int = 4096

internal data class CipherByteSample(
    val bytes: ByteArray,
    val sizeBytes: Long?,
    val entropy: Double,
)

internal suspend fun readCipherByteSample(
    resolver: ContentResolver,
    uri: Uri,
): CipherByteSample? = withContext(Dispatchers.IO) {
    val bytes = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(SAMPLE_LIMIT_BYTES)
            var offset = 0
            while (offset < SAMPLE_LIMIT_BYTES) {
                val read = input.read(buffer, offset, SAMPLE_LIMIT_BYTES - offset)
                if (read <= 0) break
                offset += read
            }
            if (offset == buffer.size) buffer else buffer.copyOf(offset)
        }
    }.getOrNull() ?: return@withContext null

    if (bytes.isEmpty()) {
        val size = queryFileSize(resolver, uri)
        return@withContext CipherByteSample(bytes = bytes, sizeBytes = size, entropy = 0.0)
    }

    val entropy = withContext(Dispatchers.Default) { shannonEntropy(bitsInput = bytes) }
    val size = queryFileSize(resolver, uri)
    CipherByteSample(bytes = bytes, sizeBytes = size, entropy = entropy)
}

internal suspend fun computeSampleEntropy(bytes: ByteArray): Double =
    withContext(Dispatchers.Default) {
        if (bytes.size <= SAMPLE_LIMIT_BYTES) shannonEntropy(bitsInput = bytes)
        else shannonEntropy(bitsInput = bytes, length = SAMPLE_LIMIT_BYTES)
    }

private fun queryFileSize(resolver: ContentResolver, uri: Uri): Long? {
    try {
        resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            val len = afd.length
            if (len > 0L) return len
        }
    } catch (_: Exception) {
    }
    try {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) {
                val size = cursor.getLong(index)
                if (size > 0L) return size
            }
        }
    } catch (_: Exception) {
    }
    return null
}

private fun shannonEntropy(bitsInput: ByteArray, length: Int = bitsInput.size): Double {
    if (length <= 0) return 0.0
    val counts = IntArray(256)
    for (i in 0 until length) {
        counts[bitsInput[i].toInt() and 0xFF]++
    }
    var entropy = 0.0
    val log2 = ln(2.0)
    for (count in counts) {
        if (count == 0) continue
        val p = count.toDouble() / length
        entropy -= p * (ln(p) / log2)
    }
    return entropy.coerceIn(0.0, 8.0)
}
