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

package com.shifenmiao.marquee.screen.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

internal class MarqueeStageSound {
    enum class Event {
        MaterialSwitch,
        TrialBell,
        Pause,
        Resume,
        Palette,
        Detent,
    }

    private val executor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        LinkedBlockingQueue<Runnable>(32),
    )

    private val tracks = arrayOfNulls<AudioTrack>(VOICE_COUNT)
    private val busyUntilMs = LongArray(VOICE_COUNT)
    private var roundRobin = 0
    private var bank: Array<ShortArray>? = null

    @Volatile
    private var enabled = true

    @Volatile
    private var foreground = true

    @Volatile
    private var pureSilent = false

    @Volatile
    private var released = false

    init {
        executor.execute {
            if (released) return@execute
            bank = buildBank()
            val initial = bank ?: return@execute
            for (slot in 0 until VOICE_COUNT) {
                tracks[slot] = buildPersistentTrack(initial[slot % initial.size])
            }
            if (released) releaseAllTracksOnAudioThread()
        }
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        if (!value) enqueueStopAllVoices()
    }

    fun setForeground(value: Boolean) {
        foreground = value
        if (!value) enqueueStopAllVoices()
    }

    fun setPureSilent(value: Boolean) {
        pureSilent = value
        if (value) enqueueStopAllVoices()
    }

    fun play(event: Event) {
        if (!canPlay()) return
        val index = event.ordinal
        if (executor.queue.size >= MAX_PENDING_TASKS) return
        val submittedAtMs = SystemClock.uptimeMillis()
        try {
            executor.execute {
                if (!canPlay()) return@execute
                if (SystemClock.uptimeMillis() - submittedAtMs > STALE_TASK_MS) return@execute
                playOnAudioThread(index)
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    fun release() {
        if (released) return
        released = true
        enabled = false
        foreground = false
        try {
            executor.execute { releaseAllTracksOnAudioThread() }
            executor.shutdown()
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun canPlay(): Boolean = enabled && foreground && !pureSilent && !released

    private fun enqueueStopAllVoices() {
        if (released) return
        try {
            executor.execute { stopAllVoicesOnAudioThread() }
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun playOnAudioThread(index: Int) {
        val pcmBank = bank ?: return
        if (index !in pcmBank.indices) return
        var bestSlot = -1
        var earliest = Long.MAX_VALUE
        for (step in 0 until VOICE_COUNT) {
            val slot = (roundRobin + step) % VOICE_COUNT
            if (busyUntilMs[slot] < earliest) {
                earliest = busyUntilMs[slot]
                bestSlot = slot
            }
        }
        if (bestSlot < 0) return
        roundRobin = (bestSlot + 1) % VOICE_COUNT
        if (!prepareVoiceOnAudioThread(bestSlot, pcmBank[index])) return
        val track = tracks[bestSlot] ?: return
        try {
            track.play()
            busyUntilMs[bestSlot] = SystemClock.uptimeMillis() + SOUND_DURATION_MS
            Log.d(TAG, "AudioTrack started slot=$bestSlot event=$index id=${track.audioSessionId}")
        } catch (_: RuntimeException) {
            busyUntilMs[bestSlot] = 0L
            stopVoiceOnAudioThread(bestSlot)
        }
    }

    private fun prepareVoiceOnAudioThread(slot: Int, pcm: ShortArray): Boolean {
        val track = tracks[slot] ?: return false
        stopVoiceOnAudioThread(slot)
        if (!canPlay()) return false
        return try {
            if (track.state == AudioTrack.STATE_UNINITIALIZED) return false
            val written = track.write(pcm, 0, SAMPLE_FRAMES)
            if (written != SAMPLE_FRAMES || !canPlay()) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val reloadResult = try {
                    track.reloadStaticData()
                } catch (_: RuntimeException) {
                    -1
                }
                if (reloadResult != AudioTrack.SUCCESS) resetHeadPositionQuietly(track)
            } else {
                resetHeadPositionQuietly(track)
            }
            track.state == AudioTrack.STATE_INITIALIZED && canPlay()
        } catch (_: RuntimeException) {
            false
        }
    }

    private fun resetHeadPositionQuietly(track: AudioTrack) {
        try {
            track.setPlaybackHeadPosition(0)
        } catch (_: RuntimeException) {
        }
    }

    private fun buildPersistentTrack(initialPcm: ShortArray): AudioTrack? {
        val track = try {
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
        } catch (_: RuntimeException) {
            return null
        }

        val ready = try {
            track.state != AudioTrack.STATE_UNINITIALIZED &&
                track.write(initialPcm, 0, SAMPLE_FRAMES) == SAMPLE_FRAMES &&
                track.state == AudioTrack.STATE_INITIALIZED
        } catch (_: RuntimeException) {
            false
        }
        if (ready) {
            try {
                track.setVolume(DEFAULT_VOLUME)
            } catch (_: RuntimeException) {
            }
            return track
        }
        try {
            track.release()
        } catch (_: RuntimeException) {
        }
        return null
    }

    private fun stopAllVoicesOnAudioThread() {
        for (slot in 0 until VOICE_COUNT) stopVoiceOnAudioThread(slot)
    }

    private fun stopVoiceOnAudioThread(slot: Int) {
        busyUntilMs[slot] = 0L
        val track = tracks[slot] ?: return
        try {
            track.stop()
        } catch (_: RuntimeException) {
        }
    }

    private fun releaseAllTracksOnAudioThread() {
        for (slot in 0 until VOICE_COUNT) {
            stopVoiceOnAudioThread(slot)
            val track = tracks[slot] ?: continue
            tracks[slot] = null
            try {
                track.release()
            } catch (_: RuntimeException) {
            }
        }
        busyUntilMs.fill(0L)
    }

    private fun buildBank(): Array<ShortArray> = arrayOf(
        synthBell(listOf(987.77 to 0f, 1318.51 to 0.055f), decay = 13.0),
        synthBell(listOf(1046.5 to 0f, 1318.51 to 0.06f, 1567.98 to 0.12f), decay = 10.0),
        synthBell(listOf(659.25 to 0f, 523.25 to 0.065f), decay = 16.0),
        synthBell(listOf(523.25 to 0f, 659.25 to 0.06f), decay = 16.0),
        synthBell(listOf(587.33 to 0f, 880.0 to 0.035f), decay = 14.0),
        synthBell(listOf(1318.51 to 0f), decay = 28.0, gain = 0.6),
    )

    private fun synthBell(
        notes: List<Pair<Double, Float>>,
        decay: Double,
        gain: Double = 1.0,
    ): ShortArray {
        val pcm = ShortArray(SAMPLE_FRAMES)
        for (i in 0 until SAMPLE_FRAMES) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = sin((i.toDouble() / ATTACK_SAMPLES).coerceAtMost(1.0) * PI * 0.5)
            val tailFade = ((SAMPLE_FRAMES - 1 - i).toDouble() / TAIL_SAMPLES).coerceIn(0.0, 1.0)
            var sum = 0.0
            for ((freq, delaySec) in notes) {
                val localT = t - delaySec
                if (localT < 0.0) continue
                val localAttack = (localT / 0.004).coerceIn(0.0, 1.0)
                val env = localAttack * exp(-localT * decay)
                val omega = 2.0 * PI * freq / SAMPLE_RATE
                val sampleOffset = (delaySec * SAMPLE_RATE).toInt()
                val localIndex = i - sampleOffset
                sum += (
                    sin(omega * localIndex) +
                        0.24 * sin(2.0 * omega * localIndex) * exp(-localT * 18.0) +
                        0.10 * sin(3.0 * omega * localIndex) * exp(-localT * 26.0)
                    ) * env
            }
            val value = sum * attack * tailFade * gain * 0.62
            pcm[i] = (value.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }

    companion object {
        private const val TAG = "MarqueeStageSound"
        private const val SAMPLE_RATE = 44100
        private const val SAMPLE_FRAMES = 14112
        private const val SOUND_DURATION_MS = 320L
        private const val STALE_TASK_MS = 160L
        private const val MAX_PENDING_TASKS = 6
        private const val VOICE_COUNT = 6
        private const val ATTACK_SAMPLES = 176.4
        private const val TAIL_SAMPLES = 882.0
        private const val DEFAULT_VOLUME = 0.18f
    }
}
