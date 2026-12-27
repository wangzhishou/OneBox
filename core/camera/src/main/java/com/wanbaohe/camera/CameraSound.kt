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

package com.wanbaohe.camera

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

internal enum class CameraSoundCue { SHUTTER, TICK, LENS, SUCCESS }

/**
 * 零音频资源的程序化相机音效：
 * 每个音色独占一条固定长度静态 AudioTrack（初始化时一次性写入 PCM，播放只 rewind + play），
 * 避免静态缓冲重写的 STATE_NO_STATIC_DATA 与旧尾音问题，也没有常驻循环音。
 */
internal class CameraSound(context: Context) {

    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val executor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        LinkedBlockingQueue(),
    )
    private val tracks = arrayOfNulls<AudioTrack>(CameraSoundCue.entries.size)
    private val lastPlayMs = LongArray(CameraSoundCue.entries.size)

    @Volatile
    private var released = false

    @Volatile
    private var active = true

    @Volatile
    var enabled: Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        private set

    init {
        executor.execute {
            CameraSoundCue.entries.forEach { cue ->
                val pcm = synthesizeFixed(cue)
                tracks[cue.ordinal] = createPreloadedTrack(pcm)
            }
            if (released) releaseTracksLocked()
        }
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()
        if (!value) stopAllQuietly()
    }

    fun setActive(value: Boolean) {
        active = value
        if (!value) stopAllQuietly()
    }

    fun play(cue: CameraSoundCue) {
        if (!enabled || !active || released) return
        if (audioManager?.isMusicActive == true) return
        val now = SystemClock.uptimeMillis()
        if (now - lastPlayMs[cue.ordinal] < MIN_GAP_MS) return
        lastPlayMs[cue.ordinal] = now
        if (executor.queue.size >= MAX_PENDING) return
        try {
            executor.execute {
                if (enabled && active && !released) playLocked(cue)
            }
        } catch (_: RejectedExecutionException) {
            // 并发释放时忽略本次短音
        }
    }

    fun release() {
        if (released) return
        released = true
        active = false
        try {
            executor.execute { releaseTracksLocked() }
            executor.shutdown()
        } catch (_: RejectedExecutionException) {
            // 已关闭
        }
    }

    private fun playLocked(cue: CameraSoundCue) {
        val track = tracks[cue.ordinal] ?: return
        try {
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
            track.setPlaybackHeadPosition(0)
            track.setVolume(gainFor(cue))
            track.play()
        } catch (_: Throwable) {
            // 音频设备异常不影响拍照主流程
        }
    }

    private fun stopAllQuietly() {
        if (released) return
        try {
            executor.execute {
                tracks.forEach { t ->
                    try {
                        if (t != null && t.playState != AudioTrack.PLAYSTATE_STOPPED) t.stop()
                    } catch (_: Throwable) {
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun createPreloadedTrack(pcm: ShortArray): AudioTrack? {
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return null

        val written = runCatching { track.write(pcm, 0, pcm.size) }.getOrDefault(-1)
        if (written != pcm.size || track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            return null
        }
        return track
    }

    private fun releaseTracksLocked() {
        tracks.indices.forEach { i ->
            val t = tracks[i] ?: return@forEach
            tracks[i] = null
            runCatching {
                if (t.playState != AudioTrack.PLAYSTATE_STOPPED) t.stop()
            }
            runCatching { t.release() }
        }
    }

    private fun gainFor(cue: CameraSoundCue): Float = when (cue) {
        CameraSoundCue.SHUTTER -> 0.32f
        CameraSoundCue.TICK -> 0.16f
        CameraSoundCue.LENS -> 0.18f
        CameraSoundCue.SUCCESS -> 0.22f
    }

    private fun synthesizeFixed(cue: CameraSoundCue): ShortArray {
        val out = FloatArray(BUFFER_SAMPLES)
        val limit = when (cue) {
            CameraSoundCue.SHUTTER -> (SAMPLE_RATE * 0.14f).toInt()
            CameraSoundCue.TICK -> (SAMPLE_RATE * 0.035f).toInt()
            CameraSoundCue.LENS -> (SAMPLE_RATE * 0.10f).toInt()
            CameraSoundCue.SUCCESS -> (SAMPLE_RATE * 0.21f).toInt()
        }
        when (cue) {
            CameraSoundCue.SHUTTER -> fillShutter(out, limit)
            CameraSoundCue.TICK -> fillTick(out, limit)
            CameraSoundCue.LENS -> fillLens(out, limit)
            CameraSoundCue.SUCCESS -> fillSuccess(out, limit)
        }
        // 末尾 8ms 淡出防爆音，其余位置已是 0（定长零填充）
        val fadeSamples = (SAMPLE_RATE * 0.008f).toInt()
        for (i in (limit - fadeSamples).coerceAtLeast(0) until limit) {
            val k = (limit - i).toFloat() / fadeSamples
            out[i] *= k
        }
        return ShortArray(BUFFER_SAMPLES) { i ->
            (out[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun fillShutter(out: FloatArray, limit: Int) {
        val rng = Random(20261227L)
        val curtain2 = (SAMPLE_RATE * 0.048f).toInt()
        var lp1 = 0f
        for (i in 0 until limit) {
            val t = i.toFloat() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            lp1 += 0.28f * (white - lp1)
            val highpass = white - lp1
            val snap1 = highpass * 0.9f * exp(-t * 260f) +
                sin(TWO_PI * 1650.0 * t).toFloat() * 0.32f * exp(-t * 190f) +
                sin(TWO_PI * 420.0 * t).toFloat() * 0.35f * exp(-t * 140f)
            val t2 = (i - curtain2).toFloat() / SAMPLE_RATE
            val snap2 = if (i >= curtain2) {
                (highpass * 0.7f * exp(-t2 * 290f) +
                    sin(TWO_PI * 1250.0 * t2).toFloat() * 0.26f * exp(-t2 * 220f)) * 0.85f
            } else {
                0f
            }
            val attack1 = (i / (SAMPLE_RATE * 0.0012f)).coerceIn(0f, 1f)
            out[i] = (snap1 * attack1 + snap2).coerceIn(-1f, 1f)
        }
    }

    private fun fillTick(out: FloatArray, limit: Int) {
        for (i in 0 until limit) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 155.0)
            out[i] = ((sin(TWO_PI * 2350.0 * t) * 0.65 * env +
                sin(TWO_PI * 1180.0 * t) * 0.25 * exp(-t * 220.0)) * env).toFloat()
        }
    }

    private fun fillLens(out: FloatArray, limit: Int) {
        var phase = 0.0
        for (i in 0 until limit) {
            val progress = i.toFloat() / limit
            val freq = 720.0 + 980.0 * progress
            phase += TWO_PI * freq / SAMPLE_RATE
            val env = sin(PI.toFloat() * progress).toFloat().let { it * it }
            out[i] = (sin(phase).toFloat() * 0.6f * env +
                sin(phase * 2.0).toFloat() * 0.18f * env)
        }
    }

    private fun fillSuccess(out: FloatArray, limit: Int) {
        val secondAt = (SAMPLE_RATE * 0.03f).toInt()
        for (i in 0 until limit) {
            val t = i.toFloat() / SAMPLE_RATE
            val e1 = sin(TWO_PI * 659.25 * t) * exp(-t * 22f) +
                0.22 * sin(TWO_PI * 1318.5 * t) * exp(-t * 34f)
            val t2 = (i - secondAt).toFloat() / SAMPLE_RATE
            val e2 = if (i >= secondAt) {
                (sin(TWO_PI * 987.77 * t2) * exp(-t2 * 20f) +
                    0.2 * sin(TWO_PI * 1975.54 * t2) * exp(-t2 * 30f)) * 0.75
            } else {
                0.0
            }
            val attack = (i / (SAMPLE_RATE * 0.003f)).coerceIn(0f, 1f)
            out[i] = ((e1 * 0.65 + e2 * 0.6) * attack).toFloat()
        }
    }

    private companion object {
        const val PREFS_NAME = "camera_optics_stage"
        const val KEY_SOUND_ENABLED = "sound_enabled"
        const val SAMPLE_RATE = 44100
        const val BUFFER_SAMPLES = SAMPLE_RATE * 220 / 1000
        const val MIN_GAP_MS = 45L
        const val MAX_PENDING = 8
        val TWO_PI = (2.0 * PI)
    }
}
