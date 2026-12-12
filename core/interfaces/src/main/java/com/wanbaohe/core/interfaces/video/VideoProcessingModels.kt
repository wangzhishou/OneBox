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

package com.wanbaohe.core.interfaces.video

import androidx.compose.runtime.Immutable

@Immutable
data class VideoMetadata(
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int = 0,
    val frameRate: Float = 30f,
    val bitrateBps: Long = 0L,
    val videoCodec: String = "",
    val audioCodec: String = "",
    val audioBitrateBps: Int = 128_000,
    val audioSampleRate: Int = 44_100,
    val audioChannelCount: Int = 2,
    val hasAudio: Boolean = true,
) {
    val displayWidth: Int
        get() = if (rotationDegrees % 180 != 0) height else width

    val displayHeight: Int
        get() = if (rotationDegrees % 180 != 0) width else height
}

enum class VideoCompressPreset {
    CHAT_FAST,
    HD_SAVER,
    TARGET_SIZE,
    CUSTOM,
}

enum class VideoResolutionCap(val shortEdgePx: Int?) {
    ORIGINAL(null),
    P1080(1080),
    P720(720),
    P480(480),
}

enum class VideoFrameRateCap(val fps: Int?) {
    ORIGINAL(null),
    FPS_30(30),
    FPS_24(24),
}

enum class VideoCodecOption(val mimeType: String) {
    H264("video/avc"),
    H265("video/hevc"),
}

@Immutable
data class VideoExportSpec(
    val preset: VideoCompressPreset = VideoCompressPreset.CHAT_FAST,
    val targetSizeMb: Double? = null,
    val resolutionCap: VideoResolutionCap = VideoResolutionCap.P720,
    val frameRateCap: VideoFrameRateCap = VideoFrameRateCap.FPS_30,
    val codec: VideoCodecOption = VideoCodecOption.H264,
    val muteAudio: Boolean = false,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long? = null,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val outputFileName: String? = null,
) {
    val normalizedRotationDegrees: Int
        get() = ((rotationDegrees % 360) + 360) % 360

    val hasTransformOrTrim: Boolean
        get() = hasTransformOrTrim(sourceDurationMs = 0L)

    fun hasEffectiveTrim(sourceDurationMs: Long): Boolean {
        if (trimStartMs > 0L) return true
        val end = trimEndMs ?: return false
        return sourceDurationMs <= 0L || end < sourceDurationMs - 100L
    }

    fun hasTransformOrTrim(sourceDurationMs: Long): Boolean {
        return hasEffectiveTrim(sourceDurationMs) ||
            normalizedRotationDegrees != 0 ||
            flipHorizontal ||
            muteAudio
    }
}

enum class AudioOutputFormat(
    val extension: String,
    val mimeType: String,
) {
    M4A("m4a", "audio/mp4"),
    WAV("wav", "audio/wav"),
}

@Immutable
data class AudioExtractSpec(
    val format: AudioOutputFormat = AudioOutputFormat.M4A,
    val bitrateKbps: Int = 192,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long? = null,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val outputFileName: String? = null,
)

@Immutable
data class VideoEstimateResult(
    val estimatedBytes: Long,
    val targetVideoBitrateBps: Int,
    val effectiveResolutionCap: VideoResolutionCap,
    val autoDowngradedResolution: Boolean,
    val alreadyUnderTarget: Boolean,
    val alreadyCompact: Boolean = false,
)

enum class VideoProcessingErrorCode {
    UNSUPPORTED_CODEC,
    INSUFFICIENT_STORAGE,
    SOURCE_UNAVAILABLE,
    NO_AUDIO_TRACK,
    INVALID_TRIM_RANGE,
    CANCELLED,
    UNKNOWN,
}

@Immutable
data class VideoProcessingResult(
    val outputUri: String,
    val displayName: String,
    val savingPath: String,
    val mimeType: String,
    val isAudio: Boolean,
    val originalSizeBytes: Long,
    val outputSizeBytes: Long,
    val durationMs: Long,
    val width: Int = 0,
    val height: Int = 0,
    val usedCodec: String = "",
    val fallbackToH264: Boolean = false,
    val usedFastTransmux: Boolean = false,
    val elapsedMs: Long = 0L,
    val isPureCompression: Boolean = false,
) {
    val savedRatioPercent: Int
        get() = if (originalSizeBytes > 0L && outputSizeBytes < originalSizeBytes) {
            (((originalSizeBytes - outputSizeBytes) * 100L) / originalSizeBytes).toInt().coerceIn(0, 99)
        } else {
            0
        }

    val grewRatioPercent: Int
        get() = if (originalSizeBytes > 0L && outputSizeBytes > originalSizeBytes) {
            (((outputSizeBytes - originalSizeBytes) * 100L) / originalSizeBytes).toInt().coerceAtLeast(1)
        } else {
            0
        }

    val isLargerThanOriginal: Boolean
        get() = !isAudio && originalSizeBytes > 0L && outputSizeBytes >= originalSizeBytes
}

sealed interface VideoTaskState {
    data object Preparing : VideoTaskState

    @Immutable
    data class Progress(
        val percent: Int,
        val elapsedMs: Long,
        val estimatedRemainingMs: Long? = null,
    ) : VideoTaskState

    data object Saving : VideoTaskState

    @Immutable
    data class Success(val result: VideoProcessingResult) : VideoTaskState

    @Immutable
    data class Failed(
        val code: VideoProcessingErrorCode,
        val message: String,
    ) : VideoTaskState

    data object Cancelled : VideoTaskState
}
