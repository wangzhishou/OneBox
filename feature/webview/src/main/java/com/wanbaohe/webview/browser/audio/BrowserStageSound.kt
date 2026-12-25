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
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.webview.browser.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 浏览器程序化微音效引擎（0 KB 音频资源）。
 *
 * 采用「光学镜片 × 精密机械微声」配方：
 * - 单线程后台预合成 44.1kHz PCM，主线程零阻塞；
 * - 复用持久化 `AudioTrack.MODE_STATIC` 声道池，零常驻音频渲染线程；
 * - 自动检测网页/系统媒体播放（`AudioManager.isMusicActive`）并静默退让，绝不打断视频/听歌。
 */
enum class BrowserSoundCue {
    TAP,
    TAB_TICK,
    TAB_OPEN,
    TAB_CLOSE,
    TAB_UNDO,
    PAGE_SETTLED,
    BOOKMARK_ADD,
    BOOKMARK_REMOVE,
    READER_TOGGLE,
    PRIVACY_TOGGLE,
    SHUTTER,
}

class BrowserStageSound(context: Context) {

    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val executor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        LinkedBlockingQueue(),
    )

    private val tracks = arrayOfNulls<AudioTrack>(VOICE_COUNT)
    private val lastPlayByCue = LongArray(BrowserSoundCue.entries.size)
    private var voiceCursor = 0
    private var samples: Array<ShortArray>? = null

    @Volatile
    private var enabled: Boolean = true

    @Volatile
    private var active: Boolean = true

    @Volatile
    private var released: Boolean = false

    init {
        executor.execute {
            if (released) return@execute
            val built = Array(BrowserSoundCue.entries.size) { idx ->
                synthesizeCue(BrowserSoundCue.entries[idx])
            }
            samples = built
            for (slot in 0 until VOICE_COUNT) {
                tracks[slot] = createStaticTrack(MAX_SAMPLES)
            }
            if (released) releaseTracksLocked()
        }
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        if (!value) stopAllQuietly()
    }

    fun setActive(value: Boolean) {
        active = value
        if (!value) stopAllQuietly()
    }

    fun play(cue: BrowserSoundCue, pan: Float = 0f) {
        if (!enabled || !active || released) return
        // 网页正在播视频/音乐时自动静默退让
        if (audioManager?.isMusicActive == true) return
        val now = SystemClock.uptimeMillis()
        val minGap = if (cue == BrowserSoundCue.TAB_TICK) 38L else 65L
        val last = lastPlayByCue[cue.ordinal]
        if (now - last < minGap) return
        lastPlayByCue[cue.ordinal] = now
        if (executor.queue.size >= MAX_PENDING) return
        val clampedPan = pan.coerceIn(-1f, 1f)
        try {
            executor.execute {
                if (!enabled || !active || released) return@execute
                playOnAudioThread(cue, clampedPan)
            }
        } catch (_: RejectedExecutionException) {
            // Releasing concurrently
        }
    }

    fun release() {
        if (released) return
        released = true
        enabled = false
        active = false
        try {
            executor.execute { releaseTracksLocked() }
            executor.shutdown()
        } catch (_: RejectedExecutionException) {
            // Already shutting down
        }
    }

    private fun stopAllQuietly() {
        if (released) return
        try {
            executor.execute {
                for (slot in 0 until VOICE_COUNT) {
                    val t = tracks[slot] ?: continue
                    try {
                        if (t.playState != AudioTrack.PLAYSTATE_STOPPED) t.stop()
                    } catch (_: Throwable) {
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun playOnAudioThread(cue: BrowserSoundCue, pan: Float) {
        val bank = samples ?: return
        val pcm = bank[cue.ordinal]
        val slot = voiceCursor % VOICE_COUNT
        voiceCursor = (voiceCursor + 1) % VOICE_COUNT
        val track = tracks[slot] ?: return

        try {
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
            val written = track.write(pcm, 0, pcm.size)
            if (written <= 0) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (track.reloadStaticData() != AudioTrack.SUCCESS) {
                    track.setPlaybackHeadPosition(0)
                }
            } else {
                track.setPlaybackHeadPosition(0)
            }
            val gain = (gainForCue(cue) * (1f - abs(pan) * 0.12f)).coerceIn(0f, 1f)
            track.setVolume(gain)
            track.play()
        } catch (_: Throwable) {
        }
    }

    private fun createStaticTrack(maxSamples: Int): AudioTrack? {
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
                .setBufferSizeInBytes(maxSamples * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return null

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            try {
                track.release()
            } catch (_: Throwable) {
            }
            return null
        }
        return track
    }

    private fun releaseTracksLocked() {
        for (slot in 0 until VOICE_COUNT) {
            val t = tracks[slot] ?: continue
            tracks[slot] = null
            try {
                if (t.state == AudioTrack.STATE_INITIALIZED && t.playState != AudioTrack.PLAYSTATE_STOPPED) {
                    t.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                t.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun gainForCue(cue: BrowserSoundCue): Float = when (cue) {
        BrowserSoundCue.TAP -> 0.11f
        BrowserSoundCue.TAB_TICK -> 0.10f
        BrowserSoundCue.TAB_OPEN -> 0.12f
        BrowserSoundCue.TAB_CLOSE -> 0.12f
        BrowserSoundCue.TAB_UNDO -> 0.12f
        BrowserSoundCue.PAGE_SETTLED -> 0.08f
        BrowserSoundCue.BOOKMARK_ADD -> 0.14f
        BrowserSoundCue.BOOKMARK_REMOVE -> 0.10f
        BrowserSoundCue.READER_TOGGLE -> 0.13f
        BrowserSoundCue.PRIVACY_TOGGLE -> 0.13f
        BrowserSoundCue.SHUTTER -> 0.14f
    }

    private fun synthesizeCue(cue: BrowserSoundCue): ShortArray = when (cue) {
        BrowserSoundCue.TAP -> synthGlassTap(freqHz = 1650.0, durationMs = 38, decay = 135.0)
        BrowserSoundCue.TAB_TICK -> synthBandpassTick(centerHz = 2400f, durationMs = 24, seed = 11L)
        BrowserSoundCue.TAB_OPEN -> synthSweepWhoosh(startHz = 920f, endHz = 2250f, durationMs = 88, seed = 23L)
        BrowserSoundCue.TAB_CLOSE -> synthSweepWhoosh(startHz = 2100f, endHz = 840f, durationMs = 92, seed = 37L)
        BrowserSoundCue.TAB_UNDO -> synthSweepWhoosh(startHz = 860f, endHz = 2050f, durationMs = 84, seed = 41L)
        BrowserSoundCue.PAGE_SETTLED -> synthTwoToneBell(f1 = 523.25, f2 = 783.99, gapMs = 26, durationMs = 120)
        BrowserSoundCue.BOOKMARK_ADD -> synthTwoToneBell(f1 = 587.33, f2 = 739.99, gapMs = 24, durationMs = 138)
        BrowserSoundCue.BOOKMARK_REMOVE -> synthPitchGlide(startHz = 493.88, endHz = 392.0, durationMs = 76)
        BrowserSoundCue.READER_TOGGLE -> synthPaperBrush(durationMs = 112, seed = 73L)
        BrowserSoundCue.PRIVACY_TOGGLE -> synthWarmLock(freqHz = 310.0, durationMs = 68)
        BrowserSoundCue.SHUTTER -> synthOpticalShutter(durationMs = 90, seed = 97L)
    }

    private fun synthGlassTap(freqHz: Double, durationMs: Int, decay: Double): ShortArray {
        val n = (SAMPLE_RATE * durationMs / 1000).coerceAtMost(MAX_SAMPLES)
        val out = FloatArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = smoothAttack(t, 0.0018) * exp(-t * decay)
            val s = sin(TWO_PI * freqHz * t) + 0.24 * sin(TWO_PI * freqHz * 2.01 * t) * exp(-t * decay * 1.4)
            out[i] = (s * env).toFloat()
        }
        return normalizeToPcm(out)
    }

    private fun synthBandpassTick(centerHz: Float, durationMs: Int, seed: Long): ShortArray {
        val n = (SAMPLE_RATE * durationMs / 1000).coerceAtMost(MAX_SAMPLES)
        val out = FloatArray(n)
        val rng = Random(seed)
        var low = 0f
        var band = 0f
        val f = (2f * sin(PI.toFloat() * centerHz / SAMPLE_RATE)).coerceAtMost(0.92f)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val noise = rng.nextFloat() * 2f - 1f
            low += f * band
            val high = noise - low - 0.32f * band
            band += f * high
            val env = smoothAttack(t.toDouble(), 0.0012).toFloat() * exp(-t * 170f)
            val ping = sin(TWO_PI * centerHz * t).toFloat() * 0.25f * exp(-t * 210f)
            out[i] = band * env * 1.8f + ping
        }
        return normalizeToPcm(out)
    }

    private fun synthSweepWhoosh(startHz: Float, endHz: Float, durationMs: Int, seed: Long): ShortArray {
        val n = (SAMPLE_RATE * durationMs / 1000).coerceAtMost(MAX_SAMPLES)
        val out = FloatArray(n)
        val rng = Random(seed)
        var low = 0f
        var band = 0f
        for (i in 0 until n) {
            val progress = i.toFloat() / n
            val t = i.toFloat() / SAMPLE_RATE
            val hz = startHz + (endHz - startHz) * progress
            val f = (2f * sin(PI.toFloat() * hz / SAMPLE_RATE)).coerceAtMost(0.92f)
            val noise = rng.nextFloat() * 2f - 1f
            low += f * band
            val high = noise - low - 0.58f * band
            band += f * high
            val body = sin(PI.toFloat() * progress).coerceAtLeast(0f)
            val env = smoothAttack(t.toDouble(), 0.008).toFloat() * (body * body)
            out[i] = band * env
        }
        return normalizeToPcm(out)
    }

    private fun synthTwoToneBell(f1: Double, f2: Double, gapMs: Int, durationMs: Int): ShortArray {
        val n = (SAMPLE_RATE * durationMs / 1000).coerceAtMost(MAX_SAMPLES)
        val gapSamples = SAMPLE_RATE * gapMs / 1000
        val out = FloatArray(n)
        for (i in 0 until n) {
            val t1 = i.toDouble() / SAMPLE_RATE
            val e1 = smoothAttack(t1, 0.003) * exp(-t1 * 32.0)
            var s = (sin(TWO_PI * f1 * t1) * 0.78 + sin(TWO_PI * f1 * 2.0 * t1) * 0.22) * e1
            if (i >= gapSamples) {
                val t2 = (i - gapSamples).toDouble() / SAMPLE_RATE
                val e2 = smoothAttack(t2, 0.003) * exp(-t2 * 26.0)
                s += (sin(TWO_PI * f2 * t2) * 0.75 + sin(TWO_PI * f2 * 2.0 * t2) * 0.25) * e2 * 0.92
            }
            val tail = ((n - 1 - i).toDouble() / (SAMPLE_RATE * 0.015)).coerceIn(0.0, 1.0)
            out[i] = (s * tail).toFloat()
        }
        return normalizeToPcm(out)
    }

    private fun synthPitchGlide(startHz: Double, endHz: Double, durationMs: Int): ShortArray {
        val n = (SAMPLE_RATE * durationMs / 1000).coerceAtMost(MAX_SAMPLES)
        val out = FloatArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val progress = i.toDouble() / n
            val t = i.toDouble() / SAMPLE_RATE
            val hz = startHz + (endHz - startHz) * progress
            phase += TWO_PI * hz / SAMPLE_RATE
            val env = smoothAttack(t, 0.004) * exp(-t * 36.0)
            out[i] = (sin(phase) * env).toFloat()
        }
        return normalizeToPcm(out)
    }

    private fun synthPaperBrush(durationMs: Int, seed: Long): ShortArray {
        val n = (SAMPLE_RATE * durationMs / 1000).coerceAtMost(MAX_SAMPLES)
        val out = FloatArray(n)
        val rng = Random(seed)
        var low = 0f
        var band = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val progress = i.toFloat() / n
            val hz = 2400f - 1050f * progress
            val f = (2f * sin(PI.toFloat() * hz / SAMPLE_RATE)).coerceAtMost(0.92f)
            val noise = rng.nextFloat() * 2f - 1f
            low += f * band
            val high = noise - low - 0.64f * band
            band += f * high
            val body = sin(PI.toFloat() * progress).coerceAtLeast(0f)
            val tap = if (t < 0.032f) sin(TWO_PI * 190.0 * t).toFloat() * exp(-t / 0.008f) * 0.22f else 0f
            out[i] = band * smoothAttack(t.toDouble(), 0.010).toFloat() * (body * body) * 2.0f + tap
        }
        return normalizeToPcm(out)
    }

    private fun synthWarmLock(freqHz: Double, durationMs: Int): ShortArray {
        val n = (SAMPLE_RATE * durationMs / 1000).coerceAtMost(MAX_SAMPLES)
        val out = FloatArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = smoothAttack(t, 0.0025) * exp(-t * 58.0)
            val body = sin(TWO_PI * freqHz * t) * 0.85 + sin(TWO_PI * freqHz * 1.5 * t) * 0.15 * exp(-t * 95.0)
            out[i] = (body * env).toFloat()
        }
        return normalizeToPcm(out)
    }

    private fun synthOpticalShutter(durationMs: Int, seed: Long): ShortArray {
        val n = (SAMPLE_RATE * durationMs / 1000).coerceAtMost(MAX_SAMPLES)
        val out = FloatArray(n)
        val rng = Random(seed)
        val chimeStart = SAMPLE_RATE * 18 / 1000
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            var s = 0.0
            if (i < chimeStart) {
                val clickEnv = exp(-t * 280.0)
                s += (rng.nextDouble() * 2.0 - 1.0) * clickEnv * 0.7
            }
            if (i >= chimeStart) {
                val tc = (i - chimeStart).toDouble() / SAMPLE_RATE
                val chimeEnv = smoothAttack(tc, 0.002) * exp(-tc * 45.0)
                s += (sin(TWO_PI * 1318.51 * tc) * 0.72 + sin(TWO_PI * 1975.53 * tc) * 0.28) * chimeEnv
            }
            out[i] = s.toFloat()
        }
        return normalizeToPcm(out)
    }

    private fun smoothAttack(t: Double, attackSec: Double): Double {
        val x = (t / attackSec).coerceIn(0.0, 1.0)
        return x * x * (3.0 - 2.0 * x)
    }

    private fun normalizeToPcm(raw: FloatArray): ShortArray {
        var peak = 0.001f
        for (v in raw) peak = maxOf(peak, abs(v))
        val scale = 0.90f / peak
        return ShortArray(raw.size) { i ->
            (raw[i] * scale * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val MAX_SAMPLES = 7000 // ~158ms ceiling
        private const val VOICE_COUNT = 4
        private const val MAX_PENDING = 6
        private const val TWO_PI = 2.0 * PI
    }
}
