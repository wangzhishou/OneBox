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

package com.wanbaohe.core.video

import android.content.ContentUris
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.wanbaohe.core.interfaces.video.VideoMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VideoMetadataExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    suspend fun extract(uri: Uri): Result<VideoMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val (displayName, queriedSize) = queryNameAndSize(uri)
            val mimeType = context.contentResolver.getType(uri) ?: "video/mp4"

            var durationMs = 0L
            var width = 0
            var height = 0
            var rotation = 0
            var bitrate = 0L
            var hasAudio = false

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
                rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
                bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toLongOrNull() ?: 0L
                hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                    ?.equals("yes", ignoreCase = true) == true
            } finally {
                runCatching { retriever.release() }
            }

            var frameRate = 30f
            var videoCodec = ""
            var audioCodec = ""
            var audioBitrate = 128_000
            var audioSampleRate = 44_100
            var audioChannels = 2

            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val trackMime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (trackMime.startsWith("video/")) {
                        videoCodec = trackMime
                        if (width <= 0 && format.containsKey(MediaFormat.KEY_WIDTH)) {
                            width = format.getInteger(MediaFormat.KEY_WIDTH)
                        }
                        if (height <= 0 && format.containsKey(MediaFormat.KEY_HEIGHT)) {
                            height = format.getInteger(MediaFormat.KEY_HEIGHT)
                        }
                        if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                            frameRate = runCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }
                                .getOrElse {
                                    runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                                        .getOrDefault(30f)
                                }
                        }
                        if (durationMs <= 0L && format.containsKey(MediaFormat.KEY_DURATION)) {
                            durationMs = format.getLong(MediaFormat.KEY_DURATION) / 1000L
                        }
                    } else if (trackMime.startsWith("audio/")) {
                        hasAudio = true
                        audioCodec = trackMime
                        if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                            audioBitrate = format.getInteger(MediaFormat.KEY_BIT_RATE)
                        }
                        if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            audioSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            audioChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                }
            } catch (_: Exception) {
                // MediaMetadataRetriever results already populate core fields
            } finally {
                runCatching { extractor.release() }
            }

            val sizeBytes = queriedSize.takeIf { it > 0L } ?: resolveFileSizeFallback(uri)
            if (bitrate <= 0L && sizeBytes > 0L && durationMs > 0L) {
                bitrate = (sizeBytes * 8_000L) / durationMs
            }

            VideoMetadata(
                uri = uri.toString(),
                displayName = displayName,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                durationMs = durationMs.coerceAtLeast(0L),
                width = width.coerceAtLeast(0),
                height = height.coerceAtLeast(0),
                rotationDegrees = rotation,
                frameRate = frameRate.takeIf { it > 1f } ?: 30f,
                bitrateBps = bitrate.coerceAtLeast(0L),
                videoCodec = videoCodec,
                audioCodec = audioCodec,
                audioBitrateBps = audioBitrate.coerceAtLeast(32_000),
                audioSampleRate = audioSampleRate.coerceAtLeast(8_000),
                audioChannelCount = audioChannels.coerceIn(1, 2),
                hasAudio = hasAudio,
            )
        }
    }

    private fun queryNameAndSize(uri: Uri): Pair<String, Long> {
        if (uri.scheme == "file") {
            val file = File(uri.path.orEmpty())
            return (file.name.ifBlank { "video.mp4" }) to file.length()
        }
        var name = "video.mp4"
        var size = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        if (isNumericPickerDisplayName(name)) {
            resolveMediaStoreDisplayNameForPickerUri(uri)?.let { realName ->
                if (!isNumericPickerDisplayName(realName)) {
                    name = realName
                }
            }
        }
        return name to size
    }

    private fun resolveMediaStoreDisplayNameForPickerUri(uri: Uri): String? {
        if (uri.authority != MediaStore.AUTHORITY) return null
        val segments = uri.pathSegments
        val first = segments.firstOrNull() ?: return null
        if (first != "picker" && first != "picker_get_content") return null
        val isLocalPicker = segments.contains("com.android.providers.media.photopicker") ||
            (segments.size == 3 && segments.last().all { it.isDigit() })
        if (!isLocalPicker) return null
        val mediaId = uri.lastPathSegment?.toLongOrNull() ?: return null
        val mediaUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, mediaId)
        return runCatching {
            context.contentResolver.query(
                mediaUri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun isNumericPickerDisplayName(name: String): Boolean {
        val base = name.substringBeforeLast('.')
        return base.length >= 6 && base.all { it.isDigit() }
    }

    private fun resolveFileSizeFallback(uri: Uri): Long {
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
                ?.takeIf { it > 0L } ?: 0L
        }.getOrDefault(0L)
    }
}
