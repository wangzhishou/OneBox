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

package com.wanbaohe.noisegeneration.presentation.stage

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 纯代码合成的轻量舞台音效：
 * - 4 个 MODE_STATIC AudioTrack 组成轮转拨弦池，各自预载一个柔和晶体泛音波形；
 * - 可选风声循环 buffer（带通棕/粉红噪声 + 首尾交叉淡化），默认关闭；
 * - 所有 AudioTrack 操作限定在同一个单线程执行器上，释放异步执行且不泄漏。
 *
 * 注意 AOSP 静态轨状态机：Builder.build() 后初始状态为 STATE_NO_STATIC_DATA(2)，
 * 只有完整 write(pcm) 成功（ret > 0）后框架才把状态切为 STATE_INITIALIZED(1)。
 */
internal class NoiseStageSound {
    private val closed = AtomicBoolean(false)
    private val executor = ScheduledThreadPoolExecutor(1) { runnable ->
        Thread(runnable, "noise-stage-audio").apply { isDaemon = true }
    }.apply {
        removeOnCancelPolicy = true
        setExecuteExistingDelayedTasksAfterShutdownPolicy(false)
    }
    private val synthScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var voices: Array<AudioTrack?> = arrayOfNulls(4)
    private var voiceCursor = 0
    private var windTrack: AudioTrack? = null
    private var windEnabled = false
    private var soundEnabled = true
    private var paused = false
    private var windVolume = 0.05f
    private var lastWindVolumeUpdateMs = 0L
    private var pendingWindUpdate: ScheduledFuture<*>? = null

    init {
        synthScope.launch {
            val plucks = PLUCK_FREQS.map(::synthesizePluck)
            val wind = synthesizeWindLoop()
            synthScope.cancel()
            post {
                if (closed.get()) return@post
                initTracks(plucks, wind)
            }
        }
    }

    private fun post(block: () -> Unit) {
        if (closed.get()) return
        runCatching { executor.execute(block) }
    }

    fun playPluck(pitchIndex: Int? = null) {
        post {
            if (closed.get() || !soundEnabled || paused) return@post
            val slot = (pitchIndex ?: voiceCursor).mod(4)
            val voice = voices.getOrNull(slot) ?: run {
                Log.w(TAG, "playPluck: voice $slot is not ready")
                return@post
            }
            if (voice.state != AudioTrack.STATE_INITIALIZED) {
                Log.w(TAG, "playPluck: voice $slot state=${voice.state}")
                return@post
            }
            try {
                if (voice.playState == AudioTrack.PLAYSTATE_PLAYING) voice.pause()
                if (voice.playState != AudioTrack.PLAYSTATE_STOPPED) voice.stop()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    if (voice.reloadStaticData() != AudioTrack.SUCCESS) {
                        voice.setPlaybackHeadPosition(0)
                    }
                } else {
                    voice.setPlaybackHeadPosition(0)
                }
                voice.play()
                voiceCursor = (slot + 1) % 4
            } catch (e: IllegalStateException) {
                Log.w(TAG, "playPluck failed on voice $slot", e)
            }
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        post {
            soundEnabled = enabled
            if (!enabled) stopWindLocked()
            else updateWindLocked()
        }
    }

    fun setWindEnabled(enabled: Boolean, frequency: Float) {
        post {
            windEnabled = enabled
            applyFrequencyLocked(frequency, force = true)
            updateWindLocked()
        }
    }

    fun updateWindFrequency(frequency: Float) {
        post {
            applyFrequencyLocked(frequency, force = false)
        }
    }

    fun setPaused(pausedValue: Boolean) {
        post {
            if (paused == pausedValue) return@post
            paused = pausedValue
            if (paused) stopWindLocked() else updateWindLocked()
        }
    }

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        synthScope.cancel()
        runCatching {
            executor.execute {
                pendingWindUpdate?.cancel(false)
                voices.forEach(::releaseTrack)
                voices = arrayOfNulls(4)
                releaseTrack(windTrack)
                windTrack = null
            }
        }
        executor.shutdown()
    }

    private fun initTracks(plucks: List<ShortArray>, wind: ShortArray) {
        if (closed.get()) return
        plucks.forEachIndexed { index, pcm ->
            if (!closed.get()) {
                voices[index] = createStaticTrack(pcm, isWind = false)
            }
        }
        if (!closed.get()) {
            windTrack = createStaticTrack(wind, isWind = true)
            if (windTrack == null) Log.w(TAG, "Wind AudioTrack unavailable; wind ambience disabled until retry")
        }
        updateWindLocked()
    }

    private fun createStaticTrack(pcm: ShortArray, isWind: Boolean): AudioTrack? {
        if (pcm.isEmpty()) return null
        val expectedBytes = pcm.size * 2
        var track: AudioTrack? = null
        try {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(
                    if (isWind) AudioAttributes.CONTENT_TYPE_MUSIC else AudioAttributes.CONTENT_TYPE_SONIFICATION
                )
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            // MODE_STATIC 的 bufferSizeInBytes 必须精确等于静态 PCM 总字节数（mono 16bit = 帧数×2）
            track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(expectedBytes)
                .build()

            // 新建静态轨允许 STATE_NO_STATIC_DATA(2)，尚未写入任何采样前绝不是 STATE_INITIALIZED(1)
            if (track.state == AudioTrack.STATE_UNINITIALIZED) {
                Log.w(TAG, "Static AudioTrack STATE_UNINITIALIZED, bytes=$expectedBytes, isWind=$isWind")
                track.release()
                return null
            }

            val written = track.write(pcm, 0, pcm.size)
            if (written != pcm.size || track.state != AudioTrack.STATE_INITIALIZED) {
                Log.w(TAG, "Static write mismatch: written=$written expected=${pcm.size}, state=${track.state}")
                track.release()
                return null
            }

            if (isWind) {
                val loopResult = track.setLoopPoints(0, pcm.size, -1)
                if (loopResult != AudioTrack.SUCCESS) {
                    Log.w(TAG, "Wind setLoopPoints failed: $loopResult, frames=${pcm.size}")
                    track.release()
                    return null
                }
                setTrackVolume(track, windVolume)
            }
            return track
        } catch (e: Throwable) {
            Log.w(TAG, "createStaticTrack exception (isWind=$isWind, bytes=$expectedBytes)", e)
            releaseTrack(track)
            return null
        }
    }

    private fun applyFrequencyLocked(frequency: Float, force: Boolean) {
        if (!frequency.isFinite()) return
        val normalized = (abs(frequency) / 0.5f).coerceIn(0f, 1f)
        windVolume = 0.10f + normalized * 0.14f
        if (!windEnabled || !soundEnabled || paused) return
        val now = SystemClock.elapsedRealtime()
        val elapsed = now - lastWindVolumeUpdateMs
        if (force || elapsed >= WIND_THROTTLE_MS) {
            pendingWindUpdate?.cancel(false)
            lastWindVolumeUpdateMs = now
            setWindVolume(windVolume)
        } else if (pendingWindUpdate == null) {
            val delayMs = WIND_THROTTLE_MS - elapsed
            pendingWindUpdate = executor.schedule({
                pendingWindUpdate = null
                if (!closed.get() && windEnabled && soundEnabled && !paused) {
                    lastWindVolumeUpdateMs = SystemClock.elapsedRealtime()
                    setWindVolume(windVolume)
                }
            }, delayMs, TimeUnit.MILLISECONDS)
        }
    }

    @Suppress("DEPRECATION")
    private fun setTrackVolume(track: AudioTrack, value: Float) {
        runCatching { track.setVolume(value) }
    }

    private fun setWindVolume(value: Float) {
        val track = windTrack ?: return
        if (track.state == AudioTrack.STATE_INITIALIZED) setTrackVolume(track, value)
    }

    private fun updateWindLocked() {
        if (!windEnabled || !soundEnabled || paused) {
            stopWindLocked()
            return
        }
        val track = windTrack ?: return
        if (track.state != AudioTrack.STATE_INITIALIZED) return
        try {
            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) track.play()
            setTrackVolume(track, windVolume)
            lastWindVolumeUpdateMs = SystemClock.elapsedRealtime()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Wind play failed", e)
        }
    }

    private fun stopWindLocked() {
        pendingWindUpdate?.cancel(false)
        pendingWindUpdate = null
        val track = windTrack ?: return
        runCatching {
            if (track.state == AudioTrack.STATE_INITIALIZED
                && track.playState != AudioTrack.PLAYSTATE_STOPPED
            ) {
                track.stop()
            }
        }
    }

    private fun releaseTrack(track: AudioTrack?) {
        if (track == null) return
        runCatching { if (track.state == AudioTrack.STATE_INITIALIZED && track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop() }
        runCatching { track.release() }
    }

    companion object {
        private const val TAG = "NoiseStageSound"
        private const val SAMPLE_RATE = 44100
        private const val WIND_THROTTLE_MS = 240L
        private val PLUCK_FREQS = floatArrayOf(523.25f, 659.25f, 783.99f, 587.33f)

        private fun synthesizePluck(freq: Float): ShortArray {
            val durationSec = 0.46f
            val count = (SAMPLE_RATE * durationSec).toInt()
            val out = ShortArray(count)
            val omega = 2.0 * PI * freq
            for (i in 0 until count) {
                val t = i / SAMPLE_RATE.toDouble()
                val attack = (t / 0.005).coerceAtMost(1.0)
                val wave = sin(omega * t) * exp(-t * 10.5) +
                    0.30 * sin(omega * 2.0 * t) * exp(-t * 17.0) +
                    0.14 * sin(omega * 3.0 * t) * exp(-t * 27.0)
                val tailFade = ((count - i) / (SAMPLE_RATE * 0.03)).coerceAtMost(1.0)
                val value = wave * attack * tailFade * 0.18
                out[i] = (value * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
            }
            return out
        }

        private fun synthesizeWindLoop(): ShortArray {
            val durationSec = 3.2f
            val count = (SAMPLE_RATE * durationSec).toInt()
            val random = Random(20261225)
            val pink = DoubleArray(count)
            var b0 = 0.0
            var b1 = 0.0
            var b2 = 0.0
            var brown = 0.0
            for (i in 0 until count) {
                val white = random.nextDouble(-1.0, 1.0)
                b0 = 0.99765 * b0 + white * 0.0990460
                b1 = 0.96300 * b1 + white * 0.2965164
                b2 = 0.57000 * b2 + white * 1.0526913
                pink[i] = b0 + b1 + b2 + white * 0.1848
                brown = (brown + white * 0.025).coerceIn(-1.0, 1.0) * 0.996
            }

            val omega = 2.0 * PI * 380.0 / SAMPLE_RATE
            val alpha = sin(omega) * 0.70710678
            val b0c = alpha
            val b2c = -alpha
            val a0 = 1.0 + alpha
            val a1 = -2.0 * cos(omega)
            val a2 = 1.0 - alpha
            var x1 = 0.0
            var x2 = 0.0
            var y1 = 0.0
            var y2 = 0.0
            val filtered = DoubleArray(count)
            for (i in 0 until count) {
                val x0 = pink[i] * 0.18 + brown * 0.8
                val y0 = (b0c * x0 + b2c * x2 - a1 * y1 - a2 * y2) / a0
                x2 = x1
                x1 = x0
                y2 = y1
                y1 = y0
                filtered[i] = y0
            }
            val fadeSamples = (SAMPLE_RATE * 0.25).toInt()
            val loopFrames = count - fadeSamples
            val out = ShortArray(loopFrames)
            var peak = 1e-6
            val mixed = DoubleArray(loopFrames)
            for (i in 0 until loopFrames) {
                val blended = if (i < fadeSamples) {
                    val t = i.toDouble() / fadeSamples
                    filtered[loopFrames + i] * (1.0 - t) + filtered[i] * t
                } else {
                    filtered[i]
                }
                mixed[i] = blended
                if (kotlin.math.abs(blended) > peak) peak = kotlin.math.abs(blended)
            }
            // 归一化后固定峰值幅度，配合 setVolume(0.10~0.24) 得到柔和可闻的环境风声
            val scale = 0.32 / peak
            for (i in 0 until loopFrames) {
                val value = mixed[i] * scale
                out[i] = (value * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
            }
            return out
        }
    }
}
