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

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * 轻量级无损 WAV 提取器（MediaExtractor + MediaCodec PCM 解码 + 标准 44 字节 RIFF/WAV 头）。
 * 支持时间区间截取、淡入/淡出、进度上报与取消中断。
 */
@Singleton
class WavAudioExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    fun extractToWav(
        inputUri: Uri,
        outputFile: File,
        trimStartMs: Long,
        trimEndMs: Long?,
        fadeInMs: Long,
        fadeOutMs: Long,
        isCancelled: () -> Boolean,
        onProgress: (Int) -> Unit,
        speechLimitMs: Long? = null,
    ): Long {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var raf: RandomAccessFile? = null

        try {
            extractor.setDataSource(context, inputUri, null)
            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || trackFormat == null) {
                throw NoAudioTrackException()
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Missing audio MIME type")
            val trackDurationUs = if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) {
                trackFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }
            val speech = speechLimitMs?.let { limit ->
                if (trackDurationUs > limit * 1000L) throw AudioTooLongException(limit)
                SpeechPcm(limit)
            }
            val startUs = trimStartMs.coerceAtLeast(0L) * 1000L
            val endUs = trimEndMs?.let { it * 1000L } ?: trackDurationUs.takeIf { it > 0L } ?: Long.MAX_VALUE
            val effectiveDurationUs = (endUs - startUs).coerceAtLeast(1_000L)

            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            var sampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                44_100
            }
            var channelCount = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                2
            }
            var pcmEncoding = if (trackFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                trackFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(trackFormat, null, null, 0)
            codec.start()

            raf = RandomAccessFile(outputFile, "rw")
            raf.setLength(0L)
            // 先占位 44 字节 WAV 头
            raf.write(ByteArray(44))

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var totalPcmBytes = 0L
            var lastReportedPercent = -1

            while (!outputDone) {
                if (isCancelled()) {
                    throw InterruptedException("WAV extraction cancelled")
                }

                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000L)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        val sampleTimeUs = extractor.sampleTime
                        if (sampleSize < 0 || sampleTimeUs > endUs) {
                            codec.queueInputBuffer(
                                inIndex,
                                0,
                                0,
                                0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                inIndex,
                                0,
                                sampleSize,
                                sampleTimeUs,
                                extractor.sampleFlags,
                            )
                            extractor.advance()
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }

                    outIndex >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIndex)
                        if (outBuf != null && bufferInfo.size > 0) {
                            val ptsUs = bufferInfo.presentationTimeUs
                            if (ptsUs >= startUs && ptsUs <= endUs) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val rawChunk = ByteArray(bufferInfo.size)
                                outBuf.get(rawChunk)
                                val pcm16Chunk = convertToPcm16(rawChunk, pcmEncoding)
                                if (fadeInMs > 0L || fadeOutMs > 0L) {
                                    applyFadePcm16(
                                        pcm = pcm16Chunk,
                                        ptsUs = ptsUs,
                                        startUs = startUs,
                                        endUs = endUs,
                                        sampleRate = sampleRate,
                                        channelCount = channelCount,
                                        fadeInUs = fadeInMs * 1000L,
                                        fadeOutUs = fadeOutMs * 1000L,
                                    )
                                }
                                val output = speech?.convert(pcm16Chunk, sampleRate, channelCount) ?: pcm16Chunk
                                raf.write(output)
                                totalPcmBytes += output.size
                            }
                            if (endUs != Long.MAX_VALUE) {
                                val pct = (((ptsUs - startUs).coerceAtLeast(0L) * 100L) / effectiveDurationUs)
                                    .toInt().coerceIn(0, 99)
                                if (pct != lastReportedPercent) {
                                    lastReportedPercent = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (speech != null) {
                require(totalPcmBytes > 0)
                sampleRate = 16_000
                channelCount = 1
            }
            // 回填标准 RIFF/WAV 头
            writeWavHeader(
                raf = raf,
                totalAudioBytes = totalPcmBytes,
                sampleRate = sampleRate,
                channels = channelCount,
                bitsPerSample = 16,
            )
            onProgress(100)
            return ((totalPcmBytes * 1000L) / (sampleRate.toLong() * channelCount * 2L).coerceAtLeast(1L))
        } finally {
            runCatching { raf?.close() }
            runCatching {
                codec?.stop()
                codec?.release()
            }
            runCatching { extractor.release() }
        }
    }

    private fun applyFadePcm16(
        pcm: ByteArray,
        ptsUs: Long,
        startUs: Long,
        endUs: Long,
        sampleRate: Int,
        channelCount: Int,
        fadeInUs: Long,
        fadeOutUs: Long,
    ) {
        val bytesPerFrame = (channelCount * 2).coerceAtLeast(2)
        val frames = pcm.size / bytesPerFrame
        val bb = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        for (f in 0 until frames) {
            val frameUs = ptsUs + (f * 1_000_000L) / sampleRate.coerceAtLeast(1)
            val elapsedUs = (frameUs - startUs).coerceAtLeast(0L)
            var gain = 1.0f
            if (fadeInUs > 0L && elapsedUs < fadeInUs) {
                gain *= (elapsedUs.toFloat() / fadeInUs.toFloat()).coerceIn(0f, 1f)
            }
            if (fadeOutUs > 0L && endUs != Long.MAX_VALUE) {
                val remainUs = (endUs - frameUs).coerceAtLeast(0L)
                if (remainUs < fadeOutUs) {
                    gain *= (remainUs.toFloat() / fadeOutUs.toFloat()).coerceIn(0f, 1f)
                }
            }
            if (gain < 0.999f) {
                for (c in 0 until channelCount) {
                    val offset = f * bytesPerFrame + c * 2
                    val sample = bb.getShort(offset)
                    val scaled = (sample * gain).roundToInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    bb.putShort(offset, scaled.toShort())
                }
            }
        }
    }

    private fun convertToPcm16(rawBytes: ByteArray, pcmEncoding: Int): ByteArray = when (pcmEncoding) {
        AudioFormat.ENCODING_PCM_FLOAT -> convertFloatToPcm16(rawBytes)
        AudioFormat.ENCODING_PCM_8BIT -> convert8BitToPcm16(rawBytes)
        21 /* ENCODING_PCM_24BIT_PACKED */ -> convert24BitToPcm16(rawBytes)
        22 /* ENCODING_PCM_32BIT */ -> convert32BitToPcm16(rawBytes)
        else -> rawBytes
    }

    private fun convert8BitToPcm16(rawBytes: ByteArray): ByteArray {
        val outBytes = ByteArray(rawBytes.size * 2)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (b in rawBytes) {
            val signed = ((b.toInt() and 0xFF) - 128) shl 8
            outBuf.putShort(signed.toShort())
        }
        return outBytes
    }

    private fun convert24BitToPcm16(rawBytes: ByteArray): ByteArray {
        val sampleCount = rawBytes.size / 3
        val outBytes = ByteArray(sampleCount * 2)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            val offset = i * 3
            val mid = rawBytes[offset + 1].toInt() and 0xFF
            val high = rawBytes[offset + 2].toInt()
            val pcm16 = (high shl 8) or mid
            outBuf.putShort(pcm16.toShort())
        }
        return outBytes
    }

    private fun convert32BitToPcm16(rawBytes: ByteArray): ByteArray {
        val sampleCount = rawBytes.size / 4
        val inBuf = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN)
        val outBytes = ByteArray(sampleCount * 2)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            outBuf.putShort((inBuf.int shr 16).toShort())
        }
        return outBytes
    }

    private fun convertFloatToPcm16(floatBytes: ByteArray): ByteArray {
        val sampleCount = floatBytes.size / 4
        val inBuf = ByteBuffer.wrap(floatBytes).order(ByteOrder.LITTLE_ENDIAN)
        val outBytes = ByteArray(sampleCount * 2)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            val sample = inBuf.float.coerceIn(-1f, 1f)
            val pcm16 = (sample * Short.MAX_VALUE).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            outBuf.putShort(pcm16.toShort())
        }
        return outBytes
    }

    private fun writeWavHeader(
        raf: RandomAccessFile,
        totalAudioBytes: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
    ) {
        val byteRate = sampleRate.toLong() * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val totalDataLen = totalAudioBytes + 36L
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate.toInt())
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray())
            putInt(totalAudioBytes.toInt())
        }.array()
        raf.seek(0L)
        raf.write(header)
    }
}

class NoAudioTrackException : IllegalStateException("Source media has no audio track")

class AudioTooLongException(val limitMs: Long) : IllegalArgumentException("Audio exceeds limit: ${limitMs}ms")
