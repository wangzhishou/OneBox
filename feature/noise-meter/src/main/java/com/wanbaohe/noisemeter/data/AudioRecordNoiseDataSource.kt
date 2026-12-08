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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.noisemeter.data

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import com.wanbaohe.noisemeter.domain.AWeightingFilter
import com.wanbaohe.noisemeter.domain.NoiseMeterSettings
import com.wanbaohe.noisemeter.domain.NoiseSample
import com.wanbaohe.noisemeter.domain.NoiseWeightingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 原生 AudioRecord 实时声压级采集数据源。
 *
 * 设计要点：
 * - 优先使用 [MediaRecorder.AudioSource.UNPROCESSED]（绕过系统自动增益 AGC 与降噪压限），
 *   不支持的机型按 VOICE_RECOGNITION → MIC 自动降级；
 * - 仅在内存循环读取 16-bit PCM 帧计算 RMS + A 计权分贝，绝不保存任何原始音频；
 * - 协程取消后在 finally 块里同步 stop + release，确保不泄漏麦克风硬件。
 */
@Singleton
class AudioRecordNoiseDataSource @Inject constructor() {

    @SuppressLint("MissingPermission")
    fun sampleFlow(settingsFlow: StateFlow<NoiseMeterSettings>): Flow<NoiseSample> = flow {
        val candidate = openAudioRecord()
            ?: throw IllegalStateException("Unable to initialize AudioRecord")

        val recorder = candidate.recorder
        val sampleRate = candidate.sampleRate
        val frameSamples = (sampleRate * FRAME_DURATION_MS / 1000).coerceAtLeast(512)
        val buffer = ShortArray(frameSamples)
        val filter = AWeightingFilter(sampleRate)

        var smoothedDb: Double? = null
        var lastWeighting: NoiseWeightingMode? = null

        try {
            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw IllegalStateException("AudioRecord failed to enter RECORDING state")
            }

            while (currentCoroutineContext().isActive) {
                val read = recorder.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                if (read < 0) {
                    throw IllegalStateException("AudioRecord read error: $read")
                }
                if (read == 0) continue

                val settings = settingsFlow.value
                if (lastWeighting != settings.weightingMode) {
                    filter.reset()
                    lastWeighting = settings.weightingMode
                }

                val instantDb = filter.computeDb(
                    buffer = buffer,
                    count = read,
                    applyAWeighting = settings.weightingMode == NoiseWeightingMode.A_WEIGHTED,
                    calibrationOffsetDb = settings.calibrationOffsetDb,
                )

                val frameMs = read.toDouble() * 1000.0 / sampleRate.toDouble()
                val alpha = AWeightingFilter.smoothingAlpha(
                    frameDurationMs = frameMs,
                    timeConstantMs = settings.responseMode.timeConstantMs,
                )
                val previous = smoothedDb
                val nextSmoothed = if (previous == null) {
                    instantDb.toDouble()
                } else {
                    previous + alpha * (instantDb.toDouble() - previous)
                }
                smoothedDb = nextSmoothed

                emit(
                    NoiseSample(
                        db = nextSmoothed.toFloat().coerceIn(0f, 120f),
                        instantDb = instantDb,
                        timestampMs = System.currentTimeMillis(),
                        isUnprocessedSource = candidate.isUnprocessed,
                    )
                )
            }
        } finally {
            try {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                recorder.release()
            } catch (_: Throwable) {
            }
        }
    }.flowOn(Dispatchers.IO)

    private data class RecorderCandidate(
        val recorder: AudioRecord,
        val sampleRate: Int,
        val isUnprocessed: Boolean,
    )

    @SuppressLint("MissingPermission")
    private fun openAudioRecord(): RecorderCandidate? {
        val sources = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                add(MediaRecorder.AudioSource.UNPROCESSED to true)
            }
            add(MediaRecorder.AudioSource.VOICE_RECOGNITION to false)
            add(MediaRecorder.AudioSource.MIC to false)
        }
        val sampleRates = intArrayOf(48000, 44100, 32000, 16000)

        for ((source, isUnprocessed) in sources) {
            for (rate in sampleRates) {
                val minBuf = AudioRecord.getMinBufferSize(
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                if (minBuf <= 0) continue

                val frameBytes = (rate * FRAME_DURATION_MS / 1000) * 2
                val bufferSize = maxOf(minBuf * 2, frameBytes * 2)

                val recorder = runCatching {
                    AudioRecord(
                        source,
                        rate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferSize,
                    )
                }.getOrNull() ?: continue

                if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                    return RecorderCandidate(
                        recorder = recorder,
                        sampleRate = rate,
                        isUnprocessed = isUnprocessed,
                    )
                } else {
                    try {
                        recorder.release()
                    } catch (_: Throwable) {
                    }
                }
            }
        }
        return null
    }

    private companion object {
        /** 每帧 100ms（约 10fps 数据流），兼顾跟手响应与低 CPU 占用 */
        const val FRAME_DURATION_MS = 100
    }
}
