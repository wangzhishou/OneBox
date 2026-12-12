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

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * 基于 Media3 [BaseAudioProcessor] 的 PCM 16-bit 淡入/淡出处理器。
 */
@UnstableApi
internal class FadeAudioProcessor(
    private val totalDurationMs: Long,
    private val fadeInMs: Long,
    private val fadeOutMs: Long,
) : BaseAudioProcessor() {

    private var processedFrames: Long = 0L

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (fadeInMs <= 0L && fadeOutMs <= 0L) {
            return AudioFormat.NOT_SET
        }
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioFormat.NOT_SET
        }
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        processedFrames = 0L
    }

    override fun onReset() {
        processedFrames = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val encoding = inputAudioFormat.encoding
        val bytesPerSample = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_FLOAT -> 4
            else -> return
        }
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val bytesPerFrame = channels * bytesPerSample
        val totalFrames = ((totalDurationMs * sampleRate) / 1000L).coerceAtLeast(1L)
        val fadeInFrames = (fadeInMs * sampleRate) / 1000L
        val fadeOutFrames = (fadeOutMs * sampleRate) / 1000L
        val fadeOutStartFrame = (totalFrames - fadeOutFrames).coerceAtLeast(0L)

        val outBuffer = replaceOutputBuffer(remaining)
        val frameCount = remaining / bytesPerFrame
        for (f in 0 until frameCount) {
            val currentFrame = processedFrames + f
            var gain = 1.0f
            if (fadeInFrames > 0L && currentFrame < fadeInFrames) {
                gain *= (currentFrame.toFloat() / fadeInFrames.toFloat()).coerceIn(0f, 1f)
            }
            if (fadeOutFrames > 0L && currentFrame >= fadeOutStartFrame) {
                val remainFrames = (totalFrames - currentFrame).coerceAtLeast(0L)
                gain *= (remainFrames.toFloat() / fadeOutFrames.toFloat()).coerceIn(0f, 1f)
            }
            if (encoding == C.ENCODING_PCM_FLOAT) {
                for (c in 0 until channels) {
                    val sample = inputBuffer.float
                    outBuffer.putFloat((sample * gain).coerceIn(-1f, 1f))
                }
            } else {
                for (c in 0 until channels) {
                    val sample = inputBuffer.short
                    val scaled = (sample * gain).roundToInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    outBuffer.putShort(scaled.toShort())
                }
            }
        }
        while (inputBuffer.hasRemaining()) {
            outBuffer.put(inputBuffer.get())
        }
        processedFrames += frameCount
        outBuffer.flip()
    }
}
