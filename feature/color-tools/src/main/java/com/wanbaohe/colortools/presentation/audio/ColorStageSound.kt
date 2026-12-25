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

package com.wanbaohe.colortools.presentation.audio

import android.graphics.Color as AndroidColor
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

internal class ColorStageSound {
    private val executor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        LinkedBlockingQueue<Runnable>()
    )

    // tracks、busyUntilMs 与 bank 游标只在单线程 executor 上读写；主线程从不碰 AudioTrack。
    private val tracks = arrayOfNulls<AudioTrack>(VOICE_COUNT)
    private val busyUntilMs = LongArray(VOICE_COUNT)
    private var chordBankIndex = 0
    private var singleTieBank = 0
    private var samples: Array<ShortArray>? = null

    @Volatile
    private var enabled = true

    @Volatile
    private var active = true

    @Volatile
    private var released = false

    init {
        executor.execute {
            if (released) return@execute
            samples = Array(PITCH_COUNT) { index ->
                synthesizePluck(pitchForScaleIndex(index)).copyOf(SAMPLE_FRAMES)
            }
            for (slot in 0 until VOICE_COUNT) {
                tracks[slot] = buildPersistentTrack(samples!![slot % PITCH_COUNT])
            }
            if (released) releaseAllTracksOnAudioThread()
        }
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        if (!value) enqueueStopAllVoices()
    }

    fun setActive(value: Boolean) {
        active = value
        if (!value) enqueueStopAllVoices()
    }

    fun playColor(color: Color) {
        if (!canPlay()) return
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(color.toArgb(), hsv)
        enqueuePlay(intArrayOf(pitchIndexForHue(hsv[0])), isSingle = true)
    }

    fun playHarmony(colors: List<Color>, clickedIndex: Int = 0) {
        if (!canPlay() || colors.isEmpty()) return
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(colors[clickedIndex.coerceIn(colors.indices)].toArgb(), hsv)
        val root = pitchIndexForHue(hsv[0])
        val degrees = if (colors.size == 2) CHORD_TWO else CHORD_THREE
        val indices = IntArray(degrees.size) { (root + degrees[it]) % PITCH_COUNT }
        enqueuePlay(indices, isSingle = indices.size == 1)
    }

    fun release() {
        if (released) return
        released = true
        enabled = false
        active = false
        try {
            executor.execute { releaseAllTracksOnAudioThread() }
            executor.shutdown()
        } catch (_: RejectedExecutionException) {
            // 已关闭时首末次 release 任务会负责清理。
        }
    }

    private fun canPlay(): Boolean = enabled && active && !released

    private fun enqueueStopAllVoices() {
        if (released) return
        try {
            executor.execute { stopAllVoicesOnAudioThread() }
        } catch (_: RejectedExecutionException) {
            // 页面释放期间拒绝新停止任务安全忽略。
        }
    }

    private fun enqueuePlay(indices: IntArray, isSingle: Boolean) {
        if (!canPlay()) return
        if (executor.queue.size >= MAX_PENDING_TASKS) return
        val pitchCount = indices.size.coerceAtMost(MAX_CHORD_VOICES)
        val pitches = IntArray(pitchCount) { indices[it] }
        val submittedAtMs = SystemClock.uptimeMillis()
        try {
            executor.execute {
                if (!canPlay()) return@execute
                if (isSingle && SystemClock.uptimeMillis() - submittedAtMs > STALE_SINGLE_TASK_MS) {
                    return@execute
                }
                playOnAudioThread(pitches, isSingle)
            }
        } catch (_: RejectedExecutionException) {
            // 释放与点击并发时不向已关闭池提交。
        }
    }

    private fun playOnAudioThread(pitches: IntArray, isSingle: Boolean) {
        val pcmSamples = samples ?: return
        if (pitches.isEmpty()) return

        if (isSingle) {
            val bank = leastBusyBank()
            val slot = leastBusySlotInBank(bank)
            if (prepareVoiceOnAudioThread(slot, pcmSamples[pitches[0]])) {
                playPreparedVoices(intArrayOf(slot), 1)
            }
            return
        }

        // 和弦严格轮流使用 bank A / bank B：连续两组和弦各占独立 3 个 voice，互不截断。
        val bank = chordBankIndex
        chordBankIndex = 1 - chordBankIndex
        val preparedSlots = IntArray(MAX_CHORD_VOICES)
        var preparedCount = 0
        for (extraOffset in pitches.size until BANK_SIZE) {
            stopVoiceOnAudioThread(bank * BANK_SIZE + extraOffset)
        }
        for (offset in pitches.indices) {
            val pitchIndex = pitches[offset].coerceIn(0 until PITCH_COUNT)
            val slot = bank * BANK_SIZE + offset
            if (prepareVoiceOnAudioThread(slot, pcmSamples[pitchIndex])) {
                preparedSlots[preparedCount++] = slot
            }
            if (!canPlay()) {
                stopPreparedVoices(preparedSlots, preparedCount)
                return
            }
        }
        playPreparedVoices(preparedSlots, preparedCount)
    }

    private fun playPreparedVoices(preparedSlots: IntArray, preparedCount: Int) {
        if (preparedCount == 0 || !canPlay()) {
            stopPreparedVoices(preparedSlots, preparedCount)
            return
        }
        val nowMs = SystemClock.uptimeMillis()
        for (i in 0 until preparedCount) {
            if (!canPlay()) {
                stopPreparedVoices(preparedSlots, preparedCount)
                return
            }
            val slot = preparedSlots[i]
            val track = tracks[slot] ?: continue
            try {
                track.play()
                busyUntilMs[slot] = nowMs + SOUND_DURATION_MS
            } catch (_: RuntimeException) {
                busyUntilMs[slot] = 0L
                stopVoiceOnAudioThread(slot)
            }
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

    private fun leastBusyBank(): Int {
        val nowMs = SystemClock.uptimeMillis()
        fun busyCount(bank: Int): Int {
            var count = 0
            for (offset in 0 until BANK_SIZE) {
                if (busyUntilMs[bank * BANK_SIZE + offset] > nowMs) count++
            }
            return count
        }
        val bankABusy = busyCount(0)
        val bankBBusy = busyCount(1)
        return when {
            bankABusy < bankBBusy -> 0
            bankBBusy < bankABusy -> 1
            else -> {
                val chosen = singleTieBank
                singleTieBank = 1 - singleTieBank
                chosen
            }
        }
    }

    private fun leastBusySlotInBank(bank: Int): Int {
        val base = bank * BANK_SIZE
        var bestSlot = base
        var earliest = busyUntilMs[base]
        for (offset in 1 until BANK_SIZE) {
            val slot = base + offset
            if (busyUntilMs[slot] < earliest) {
                earliest = busyUntilMs[slot]
                bestSlot = slot
            }
        }
        return bestSlot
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

    private fun stopPreparedVoices(slots: IntArray, count: Int) {
        for (i in 0 until count) stopVoiceOnAudioThread(slots[i])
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

    private fun pitchIndexForHue(hue: Float): Int {
        val normalized = ((hue % 360f) + 360f) % 360f
        return (normalized / 360f * PITCH_COUNT).toInt().coerceIn(0, PITCH_COUNT - 1)
    }

    private fun pitchForScaleIndex(index: Int): Double {
        val octave = index / PENTATONIC_OFFSETS.size
        val degree = index % PENTATONIC_OFFSETS.size
        val midi = BASE_MIDI + octave * 12 + PENTATONIC_OFFSETS[degree]
        return 440.0 * 2.0.pow((midi - 69).toDouble() / 12.0)
    }

    private fun synthesizePluck(frequencyHz: Double): ShortArray {
        val sampleCount = SAMPLE_FRAMES
        val attackSamples = (SAMPLE_RATE * 0.004).toInt()
        val pcm = ShortArray(sampleCount)
        val omega = 2.0 * PI * frequencyHz / SAMPLE_RATE
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / SAMPLE_RATE
            val envelope = if (i < attackSamples) {
                sin(i.toDouble() / attackSamples * PI * 0.5)
            } else {
                1.0
            }
            val tailFade = ((sampleCount - 1 - i).toDouble() / (SAMPLE_RATE * 0.025)).coerceIn(0.0, 1.0)
            val body = sin(omega * i) * exp(-t * 15.0)
            val second = sin(2.0 * omega * i + 0.18) * 0.26 * exp(-t * 31.0)
            val third = sin(3.0 * omega * i + 0.35) * 0.11 * exp(-t * 48.0)
            val value = (body + second + third) * envelope * tailFade * 0.68
            pcm[i] = (value.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val SAMPLE_FRAMES = 10584
        private const val SOUND_DURATION_MS = 240L
        private const val STALE_SINGLE_TASK_MS = 120L
        private const val MAX_PENDING_TASKS = 8
        private const val BANK_SIZE = 3
        private const val VOICE_COUNT = 6
        private const val MAX_CHORD_VOICES = 3
        private const val PITCH_COUNT = 15
        private const val BASE_MIDI = 48
        private const val DEFAULT_VOLUME = 0.17f
        private val PENTATONIC_OFFSETS = intArrayOf(0, 2, 4, 6, 9)
        private val CHORD_TWO = intArrayOf(0, 2)
        private val CHORD_THREE = intArrayOf(0, 2, 4)
    }
}
