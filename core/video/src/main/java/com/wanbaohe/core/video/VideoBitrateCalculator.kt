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

import com.wanbaohe.core.interfaces.video.AudioExtractSpec
import com.wanbaohe.core.interfaces.video.AudioOutputFormat
import com.wanbaohe.core.interfaces.video.VideoCodecOption
import com.wanbaohe.core.interfaces.video.VideoCompressPreset
import com.wanbaohe.core.interfaces.video.VideoEstimateResult
import com.wanbaohe.core.interfaces.video.VideoExportSpec
import com.wanbaohe.core.interfaces.video.VideoMetadata
import com.wanbaohe.core.interfaces.video.VideoResolutionCap
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * 纯本地视频码率反推与体积预估器。
 *
 * 目标体积算法预留容器封装 + 硬件编码器 VBR 波动综合余量（9%），
 * 并在码率低于清晰度底线时自动联动降档分辨率。
 */
object VideoBitrateCalculator {

    private const val CONTAINER_AND_VBR_OVERHEAD = 0.09
    private const val MIN_VIDEO_BITRATE_BPS = 250_000
    private const val DEFAULT_AUDIO_BITRATE_BPS = 128_000

    private const val FLOOR_1080P_H264_BPS = 1_800_000
    private const val FLOOR_720P_H264_BPS = 800_000

    fun effectiveDurationMs(metadata: VideoMetadata, trimStartMs: Long, trimEndMs: Long?): Long {
        val total = metadata.durationMs.coerceAtLeast(100L)
        val start = trimStartMs.coerceIn(0L, (total - 100L).coerceAtLeast(0L))
        val end = (trimEndMs ?: total).coerceIn((start + 100L).coerceAtMost(total), total)
        return (end - start).coerceAtLeast(100L)
    }

    fun estimateVideo(
        metadata: VideoMetadata,
        spec: VideoExportSpec,
    ): VideoEstimateResult {
        val durationSec = effectiveDurationMs(metadata, spec.trimStartMs, spec.trimEndMs) / 1000.0
        val audioBitrate = if (spec.muteAudio || !metadata.hasAudio) {
            0
        } else {
            metadata.audioBitrateBps.takeIf { it in 32_000..320_000 } ?: DEFAULT_AUDIO_BITRATE_BPS
        }

        val sourceShortEdge = min(metadata.displayWidth, metadata.displayHeight).coerceAtLeast(240)
        val requestedCap = capNotUpscaling(spec.resolutionCap, sourceShortEdge)

        val hasTransformOrTrim = spec.hasTransformOrTrim(metadata.durationMs)
        val targetSizeMb = spec.targetSizeMb
        if (spec.preset == VideoCompressPreset.TARGET_SIZE && targetSizeMb != null && targetSizeMb > 0.0) {
            val targetBytes = (targetSizeMb * 1024.0 * 1024.0).roundToLong()
            val alreadyUnder = !hasTransformOrTrim &&
                metadata.sizeBytes in 1L..targetBytes

            val totalTargetBps = ((targetBytes * 8.0 * (1.0 - CONTAINER_AND_VBR_OVERHEAD)) / durationSec)
            val rawVideoBitrate = (totalTargetBps - audioBitrate).roundToInt()
            val targetVideoBitrate = rawVideoBitrate.coerceAtLeast(MIN_VIDEO_BITRATE_BPS)

            val hevcFactor = if (spec.codec == VideoCodecOption.H265) 0.72 else 1.0
            val floor1080 = (FLOOR_1080P_H264_BPS * hevcFactor).roundToInt()
            val floor720 = (FLOOR_720P_H264_BPS * hevcFactor).roundToInt()

            val effectiveCap = when {
                targetVideoBitrate < floor720 && shortEdgeOf(requestedCap, sourceShortEdge) > 480 -> VideoResolutionCap.P480
                targetVideoBitrate < floor1080 && shortEdgeOf(requestedCap, sourceShortEdge) > 720 -> VideoResolutionCap.P720
                else -> requestedCap
            }
            val downgraded = effectiveCap != requestedCap
            val estimatedBytes = if (alreadyUnder) {
                metadata.sizeBytes
            } else {
                (((targetVideoBitrate.toDouble() + audioBitrate) * durationSec / 8.0) /
                    (1.0 - CONTAINER_AND_VBR_OVERHEAD)).roundToLong()
                    .coerceAtLeast(64 * 1024L)
            }
            return VideoEstimateResult(
                estimatedBytes = estimatedBytes,
                targetVideoBitrateBps = targetVideoBitrate,
                effectiveResolutionCap = effectiveCap,
                autoDowngradedResolution = downgraded,
                alreadyUnderTarget = alreadyUnder,
            )
        }

        val shortEdge = shortEdgeOf(requestedCap, sourceShortEdge)
        val baseBitrate = when {
            shortEdge >= 1080 -> 4_200_000
            shortEdge >= 720 -> 2_200_000
            else -> 1_100_000
        }
        val codecFactor = if (spec.codec == VideoCodecOption.H265) 0.72 else 1.0
        val fpsFactor = when (spec.frameRateCap.fps) {
            24 -> 0.88
            30 -> 0.96
            else -> 1.0
        }
        val sourceVideoBitrate = (metadata.bitrateBps - audioBitrate).coerceAtLeast(0L)
        var targetVideoBitrate = (baseBitrate * codecFactor * fpsFactor).roundToInt()
            .coerceAtLeast(MIN_VIDEO_BITRATE_BPS)

        if (sourceVideoBitrate > 0L && targetVideoBitrate > sourceVideoBitrate) {
            targetVideoBitrate = sourceVideoBitrate.toInt().coerceAtLeast(MIN_VIDEO_BITRATE_BPS)
        }

        val estimatedBytes = (((targetVideoBitrate.toDouble() + audioBitrate) * durationSec / 8.0) /
            (1.0 - CONTAINER_AND_VBR_OVERHEAD))
            .roundToLong()
            .coerceAtLeast(64 * 1024L)
        val alreadyCompact = !hasTransformOrTrim &&
            metadata.sizeBytes > 0L &&
            estimatedBytes >= (metadata.sizeBytes * 0.95).roundToLong()

        return VideoEstimateResult(
            estimatedBytes = estimatedBytes,
            targetVideoBitrateBps = targetVideoBitrate,
            effectiveResolutionCap = requestedCap,
            autoDowngradedResolution = false,
            alreadyUnderTarget = false,
            alreadyCompact = alreadyCompact,
        )
    }

    fun shouldUseFastAudioTransmux(
        metadata: VideoMetadata,
        spec: AudioExtractSpec,
    ): Boolean {
        if (spec.format != AudioOutputFormat.M4A) return false
        val hasFade = spec.fadeInMs > 0L || spec.fadeOutMs > 0L
        if (hasFade) return false
        val isAacInput = metadata.audioCodec.equals("audio/mp4a-latm", ignoreCase = true)
        if (!isAacInput) return false
        val requestedBps = spec.bitrateKbps.coerceIn(64, 320) * 1000
        val sourceBps = metadata.audioBitrateBps
        // 仅当目标码率不低于源 AAC 码率时走无损直封装；显式选更低码率时走重编码生效
        return sourceBps <= 0 || requestedBps >= sourceBps - 16_000
    }

    fun estimateAudioBytes(
        metadata: VideoMetadata,
        spec: AudioExtractSpec,
    ): Long {
        val durationSec = effectiveDurationMs(metadata, spec.trimStartMs, spec.trimEndMs) / 1000.0
        return when (spec.format) {
            AudioOutputFormat.M4A -> {
                val requestedBps = spec.bitrateKbps.coerceIn(64, 320) * 1000
                val effectiveBps = if (shouldUseFastAudioTransmux(metadata, spec) && metadata.audioBitrateBps > 0) {
                    min(requestedBps, metadata.audioBitrateBps)
                } else {
                    requestedBps
                }.toDouble()
                ((effectiveBps * durationSec / 8.0) * 1.03).roundToLong().coerceAtLeast(8 * 1024L)
            }

            AudioOutputFormat.WAV -> {
                val sampleRate = metadata.audioSampleRate.takeIf { it in 8_000..96_000 } ?: 44_100
                val channels = metadata.audioChannelCount.coerceIn(1, 2)
                (sampleRate.toLong() * channels * 2L * durationSec).roundToLong() + 44L
            }
        }
    }

    private fun capNotUpscaling(
        requested: VideoResolutionCap,
        sourceShortEdge: Int,
    ): VideoResolutionCap {
        val capPx = requested.shortEdgePx ?: return VideoResolutionCap.ORIGINAL
        return if (sourceShortEdge <= capPx) VideoResolutionCap.ORIGINAL else requested
    }

    private fun shortEdgeOf(cap: VideoResolutionCap, sourceShortEdge: Int): Int {
        return cap.shortEdgePx?.let { min(it, sourceShortEdge) } ?: sourceShortEdge
    }
}
