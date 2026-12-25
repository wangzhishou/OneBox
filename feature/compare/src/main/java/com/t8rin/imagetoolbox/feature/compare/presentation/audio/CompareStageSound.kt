/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.t8rin.imagetoolbox.feature.compare.presentation.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

internal enum class CompareCue { Switch, Tick, Hold, Success, Error }

internal class CompareStageSound {
    private val executor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        LinkedBlockingQueue()
    )
    private val tracks = arrayOfNulls<AudioTrack>(VOICE_COUNT)
    private val busyUntilMs = LongArray(VOICE_COUNT)
    private var cursor = 0
    private var pcmBank: Map<CompareCue, ShortArray>? = null
    private var lastPlayMs = 0L

    @Volatile
    private var active = true

    @Volatile
    private var released = false

    var soundEnabled by mutableStateOf(true)
        private set

    init {
        executor.execute {
            if (released) return@execute
            val built = buildBank()
            pcmBank = built
            for (slot in 0 until VOICE_COUNT) {
                tracks[slot] = buildPersistentTrack(built[CompareCue.Tick]!!)
            }
            if (released) releaseAllOnAudioThread()
        }
    }

    fun setEnabled(value: Boolean) {
        soundEnabled = value
        if (!value) stopAll()
        else play(CompareCue.Tick)
    }

    fun setActive(value: Boolean) {
        active = value
        if (!value) stopAll()
    }

    fun play(cue: CompareCue) {
        if (!canPlay()) return
        val now = SystemClock.uptimeMillis()
        if (now - lastPlayMs < MIN_INTERVAL_MS && cue != CompareCue.Success) return
        lastPlayMs = now
        try {
            executor.execute {
                if (!canPlay()) return@execute
                playOnAudioThread(cue)
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun canPlay(): Boolean = soundEnabled && active && !released

    private fun stopAll() {
        if (released) return
        try {
            executor.execute { stopAllOnAudioThread() }
        } catch (_: RejectedExecutionException) {
        }
    }

    fun release() {
        if (released) return
        released = true
        soundEnabled = false
        active = false
        try {
            executor.execute { releaseAllOnAudioThread() }
            executor.shutdown()
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun playOnAudioThread(cue: CompareCue) {
        val bank = pcmBank ?: return
        val pcm = bank[cue] ?: return
        val nowMs = SystemClock.uptimeMillis()
        var chosen = -1
        for (i in 0 until VOICE_COUNT) {
            val slot = (cursor + i) % VOICE_COUNT
            if (busyUntilMs[slot] <= nowMs) {
                chosen = slot
                break
            }
        }
        if (chosen < 0) chosen = cursor % VOICE_COUNT
        cursor = (chosen + 1) % VOICE_COUNT
        val track = tracks[chosen] ?: return
        try {
            track.stop()
            if (!canPlay() || track.state != AudioTrack.STATE_INITIALIZED) return
            val written = track.write(pcm, 0, SAMPLE_FRAMES)
            if (written != SAMPLE_FRAMES) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (track.reloadStaticData() != AudioTrack.SUCCESS) track.setPlaybackHeadPosition(0)
            } else {
                track.setPlaybackHeadPosition(0)
            }
            if (canPlay()) {
                track.play()
                busyUntilMs[chosen] = SystemClock.uptimeMillis() + CUE_DURATION_MS
            }
        } catch (_: RuntimeException) {
            busyUntilMs[chosen] = 0L
            runCatching { track.stop() }
        }
    }

    private fun stopAllOnAudioThread() {
        for (slot in 0 until VOICE_COUNT) {
            busyUntilMs[slot] = 0L
            runCatching { tracks[slot]?.stop() }
        }
    }

    private fun releaseAllOnAudioThread() {
        for (slot in 0 until VOICE_COUNT) {
            val t = tracks[slot]
            tracks[slot] = null
            if (t != null) {
                runCatching { if (t.playState != AudioTrack.PLAYSTATE_STOPPED) t.stop() }
                runCatching { t.release() }
            }
        }
        pcmBank = null
    }

    private fun buildPersistentTrack(initial: ShortArray): AudioTrack? {
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(SAMPLE_FRAMES * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return null

        val ready = runCatching {
            track.write(initial, 0, SAMPLE_FRAMES) == SAMPLE_FRAMES &&
                track.state == AudioTrack.STATE_INITIALIZED
        }.getOrDefault(false)
        if (ready) {
            runCatching { track.setVolume(0.28f) }
            return track
        }
        runCatching { track.release() }
        return null
    }

    private fun buildBank(): Map<CompareCue, ShortArray> = mapOf(
        CompareCue.Switch to synthesizeSwish(),
        CompareCue.Tick to synthesizeBell(listOf(1174.66f), 55, decay = 24f, gain = 0.42f),
        CompareCue.Hold to synthesizeBell(listOf(587.33f), 38, decay = 40f, gain = 0.34f),
        CompareCue.Success to synthesizeArpeggio(listOf(523.25f, 659.25f, 783.99f), 270),
        CompareCue.Error to synthesizeArpeggio(listOf(392.0f, 311.13f), 200),
    ).mapValues { it.value.copyOf(SAMPLE_FRAMES) }

    private fun synthesizeSwish(): ShortArray {
        val count = SAMPLE_RATE * 115 / 1000
        val random = Random(2026L)
        val out = FloatArray(count)
        var low = 0f
        var band = 0f
        var peak = 0.001f
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val p = i.toFloat() / count
            val centerFreq = 1900f - 650f * p
            val f = (2f * sin(PI.toFloat() * centerFreq / SAMPLE_RATE)).coerceAtMost(0.95f)
            val noise = random.nextFloat() * 2f - 1f
            low += f * band
            val high = noise - low - 0.6f * band
            band += f * high
            val env = sin(PI.toFloat() * p).coerceAtLeast(0f)
            val v = band * env * env * 2.4f
            out[i] = v
            peak = maxOf(peak, abs(v))
        }
        val pcm = ShortArray(count)
        for (i in 0 until count) pcm[i] = (out[i] / peak * 0.85f * Short.MAX_VALUE).toInt().toShort()
        return pcm
    }

    private fun synthesizeBell(
        freqs: List<Float>,
        durationMs: Int,
        decay: Float,
        gain: Float,
    ): ShortArray {
        val count = SAMPLE_RATE * durationMs / 1000
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val attack = (t / 0.004f).coerceIn(0f, 1f)
            var v = 0f
            for (f in freqs) {
                v += sin(2f * PI.toFloat() * f * t) + 0.25f * sin(4f * PI.toFloat() * f * t) * exp(-t * decay * 1.5f)
            }
            val value = v * attack * exp(-t * decay) * gain / freqs.size
            pcm[i] = (value * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return pcm
    }

    private fun synthesizeArpeggio(freqs: List<Float>, durationMs: Int): ShortArray {
        val count = SAMPLE_RATE * durationMs / 1000
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            var v = 0f
            for (idx in freqs.indices) {
                val start = idx * 0.038f
                if (t >= start) {
                    val localT = t - start
                    val attack = (localT / 0.006f).coerceIn(0f, 1f)
                    val env = attack * exp(-localT * 10f)
                    v += (sin(2f * PI.toFloat() * freqs[idx] * localT) +
                        0.2f * sin(4f * PI.toFloat() * freqs[idx] * localT)) * env * 0.3f
                }
            }
            pcm[i] = (v * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return pcm
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val CUE_DURATION_MS = 300L
        const val SAMPLE_FRAMES = SAMPLE_RATE * CUE_DURATION_MS.toInt() / 1000
        const val VOICE_COUNT = 6
        const val MIN_INTERVAL_MS = 35L
    }
}
