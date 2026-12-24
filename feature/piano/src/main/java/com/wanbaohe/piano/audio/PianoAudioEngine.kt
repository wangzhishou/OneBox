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

package com.wanbaohe.piano.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import com.wanbaohe.piano.model.PianoTheory
import com.wanbaohe.piano.model.PianoTimbre
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Low-latency, zero-allocation polyphonic DSP synthesizer built on [AudioTrack].
 *
 * Supports 4 distinct acoustic/electronic timbres (Grand Piano, Electric Piano,
 * Music Box, Analog Pad), velocity sensitivity, sustain tail hold, lightweight
 * Schroeder comb reverb, metronome woodblock pulse, and a lock-free oscilloscope
 * snapshot buffer for live visual feedback.
 */
class PianoAudioEngine {

    private val lifecycleLock = Any()
    private val running = AtomicBoolean(false)
    @Volatile
    private var generation: Long = 0L
    @Volatile
    private var activeTrack: AudioTrack? = null
    private var audioThread: Thread? = null

    @Volatile
    var timbre: PianoTimbre = PianoTimbre.GRAND

    @Volatile
    var reverbAmount: Float = 0.28f

    @Volatile
    var sustainEnabled: Boolean = false
        set(value) {
            field = value
            if (!value) {
                releaseSustainedVoices()
            }
        }

    // Lock-free command ring buffer (power-of-two capacity)
    private val cmdMask = 255
    private val cmdType = IntArray(cmdMask + 1) // 1=on, 2=off, 3=metronome, 4=allOff
    private val cmdMidi = IntArray(cmdMask + 1)
    private val cmdVel = FloatArray(cmdMask + 1)
    @Volatile
    private var cmdWrite = 0
    @Volatile
    private var cmdRead = 0

    // Pre-allocated voice pool (only accessed on audio thread)
    private val voices = Array(MAX_VOICES) { Voice() }

    // Pre-allocated stereo-like parallel comb reverb buffers
    private val comb1 = FloatArray(COMB_LEN_1)
    private val comb2 = FloatArray(COMB_LEN_2)
    private val comb3 = FloatArray(COMB_LEN_3)
    private val comb4 = FloatArray(COMB_LEN_4)
    private var combIdx1 = 0
    private var combIdx2 = 0
    private var combIdx3 = 0
    private var combIdx4 = 0
    private var combLp1 = 0f
    private var combLp2 = 0f
    private var combLp3 = 0f
    private var combLp4 = 0f

    // Simple metronome click state (audio thread only)
    private var clickSamplesLeft = 0
    private var clickPhase = 0.0
    private var clickFreq = 1200.0
    private var clickGain = 0f

    // Oscilloscope buffer for UI Canvas (single-writer audio thread, lock-free reads)
    val waveformBuffer = FloatArray(WAVEFORM_SIZE)
    @Volatile
    var waveformPeak: Float = 0f
        private set
    private var waveIdx = 0
    private var waveDecimate = 0

    // Per-note decaying energy snapshot for harmonic stage visuals (MIDI 0..127)
    val noteEnergy = FloatArray(128)

    fun start() {
        synchronized(lifecycleLock) {
            if (running.get() && audioThread?.isAlive == true) return
            audioThread?.let { old ->
                if (old.isAlive) {
                    runCatching { activeTrack?.pause() }
                    runCatching { activeTrack?.flush() }
                    runCatching { old.join(600L) }
                }
            }
            // Discard stale queued commands (e.g. ALL_OFF from rotation pause) and reset voices
            cmdRead = cmdWrite
            for (v in voices) {
                v.active = false
                v.env = 0f
                v.sustained = false
                v.stage = STAGE_RELEASE
            }
            val gen = ++generation
            running.set(true)
            val thread = Thread({ renderLoop(gen) }, "OneBoxPianoAudio-$gen")
            thread.isDaemon = true
            audioThread = thread
            thread.start()
        }
    }

    fun stop() {
        val threadToJoin: Thread?
        synchronized(lifecycleLock) {
            generation++
            running.set(false)
            threadToJoin = audioThread
            runCatching { activeTrack?.pause() }
            runCatching { activeTrack?.flush() }
        }
        if (threadToJoin != null) {
            try {
                threadToJoin.join(600L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        synchronized(lifecycleLock) {
            if (audioThread === threadToJoin) {
                audioThread = null
            }
            cmdRead = cmdWrite
        }
        noteEnergy.fill(0f)
        waveformPeak = 0f
        waveformBuffer.fill(0f)
    }

    fun noteOn(midi: Int, velocity: Float) {
        if (midi !in 0..127) return
        if (!running.get() || audioThread?.isAlive != true) {
            start()
        }
        val vel = velocity.coerceIn(0.18f, 1.0f)
        noteEnergy[midi] = maxOf(noteEnergy[midi], vel)
        enqueue(CMD_NOTE_ON, midi, vel)
    }

    fun noteOff(midi: Int) {
        if (midi !in 0..127) return
        enqueue(CMD_NOTE_OFF, midi, 0f)
    }

    fun allNotesOff() {
        enqueue(CMD_ALL_OFF, 0, 0f)
    }

    fun triggerMetronome(accent: Boolean) {
        enqueue(CMD_METRONOME, if (accent) 1 else 0, if (accent) 0.52f else 0.34f)
    }

    private fun releaseSustainedVoices() {
        enqueue(CMD_RELEASE_SUSTAIN, 0, 0f)
    }

    private fun enqueue(type: Int, midi: Int, vel: Float) {
        val nextWrite = (cmdWrite + 1) and cmdMask
        if (nextWrite == cmdRead) return // drop gracefully if queue saturated
        val idx = cmdWrite
        cmdType[idx] = type
        cmdMidi[idx] = midi
        cmdVel[idx] = vel
        cmdWrite = nextWrite
    }

    private fun drainCommands() {
        while (cmdRead != cmdWrite) {
            val idx = cmdRead
            val type = cmdType[idx]
            val midi = cmdMidi[idx]
            val vel = cmdVel[idx]
            cmdRead = (cmdRead + 1) and cmdMask

            when (type) {
                CMD_NOTE_ON -> allocateVoice(midi, vel)
                CMD_NOTE_OFF -> releaseVoice(midi)
                CMD_METRONOME -> {
                    clickSamplesLeft = (SAMPLE_RATE * 0.045f).toInt()
                    clickPhase = 0.0
                    clickFreq = if (midi == 1) 1480.0 else 980.0
                    clickGain = vel
                }
                CMD_ALL_OFF -> {
                    for (v in voices) {
                        v.stage = STAGE_RELEASE
                        v.sustained = false
                    }
                }
                CMD_RELEASE_SUSTAIN -> {
                    for (v in voices) {
                        if (v.active && v.sustained) {
                            v.sustained = false
                            v.stage = STAGE_RELEASE
                        }
                    }
                }
            }
        }
    }

    private fun allocateVoice(midi: Int, velocity: Float) {
        var target: Voice? = null
        // 1. Retrigger existing voice for the same pitch cleanly
        for (v in voices) {
            if (v.active && v.midi == midi) {
                target = v
                break
            }
        }
        // 2. Find inactive voice
        if (target == null) {
            for (v in voices) {
                if (!v.active) {
                    target = v
                    break
                }
            }
        }
        // 3. Voice-steal quietest/oldest voice
        if (target == null) {
            var lowest = Float.MAX_VALUE
            var oldest = voices[0]
            for (v in voices) {
                val score = v.env + if (v.stage == STAGE_RELEASE) -1f else 0f
                if (score < lowest) {
                    lowest = score
                    oldest = v
                }
            }
            target = oldest
        }

        val freq = PianoTheory.frequencyHz(midi)
        val activeTimbre = timbre
        val isRetrigger = target.active && target.midi == midi
        target.active = true
        target.midi = midi
        target.velocity = velocity
        target.timbre = activeTimbre
        target.freq = freq
        target.phaseInc = TWO_PI * freq / SAMPLE_RATE
        // Keep phase continuous on fast retrigger to avoid click, while dipping env so rapid taps attack clearly
        if (isRetrigger) {
            target.env = minOf(target.env, 0.20f)
        } else if (target.env < 0.02f) {
            target.phase = 0.0
            target.phase2 = 0.0
        }
        target.ageSamples = 0
        target.sustained = false
        target.stage = STAGE_ATTACK
    }

    private fun releaseVoice(midi: Int) {
        for (v in voices) {
            if (v.active && v.midi == midi && v.stage != STAGE_RELEASE) {
                if (sustainEnabled) {
                    v.sustained = true
                } else {
                    v.stage = STAGE_RELEASE
                }
            }
        }
    }

    private fun buildTrack(trackBufferBytes: Int, lowLatency: Boolean): AudioTrack? {
        val builder = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(trackBufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)

        if (lowLatency && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }
        return runCatching { builder.build() }.getOrNull()
    }

    private fun renderLoop(gen: Long) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        var track: AudioTrack? = null
        try {
            val minBufBytes = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(BUFFER_FRAMES * 2)
            val trackBufferBytes = maxOf(minBufBytes, BUFFER_FRAMES * 4)

            // Try low-latency AudioTrack first; fall back cleanly to standard mode after rapid rotation
            track = buildTrack(trackBufferBytes, lowLatency = true)
                ?.takeIf { it.state == AudioTrack.STATE_INITIALIZED }
                ?: buildTrack(trackBufferBytes, lowLatency = false)
                    ?.takeIf { it.state == AudioTrack.STATE_INITIALIZED }
                ?: return

            if (!running.get() || generation != gen) return
            activeTrack = track

            val pcmBuffer = ShortArray(BUFFER_FRAMES)
            track.play()
            while (running.get() && generation == gen) {
                drainCommands()

                val revWet = reverbAmount.coerceIn(0f, 0.75f)
                val revGain = revWet * 0.42f
                var peak = 0f

                for (i in 0 until BUFFER_FRAMES) {
                    var dry = 0f
                    var activeCount = 0

                    for (v in voices) {
                        if (!v.active) continue
                        activeCount++
                        dry += renderVoiceSample(v)
                    }

                    // Metronome woodblock click
                    if (clickSamplesLeft > 0) {
                        val t = clickSamplesLeft.toFloat() / (SAMPLE_RATE * 0.045f)
                        val env = t * t
                        dry += (sin(clickPhase) * env * clickGain).toFloat()
                        clickPhase += TWO_PI * clickFreq / SAMPLE_RATE
                        clickSamplesLeft--
                    }

                    // Gentle headroom scaling when playing big chords
                    if (activeCount > 4) {
                        dry *= 0.85f
                    }

                    // Parallel damped comb reverb (zero allocation)
                    val outReverb = if (revGain > 0.001f) {
                        val r1 = processComb(comb1, combIdx1, dry, 0.76f, 0.32f) { combIdx1 = it }
                        val r2 = processComb(comb2, combIdx2, dry, 0.74f, 0.34f) { combIdx2 = it }
                        val r3 = processComb(comb3, combIdx3, dry, 0.78f, 0.30f) { combIdx3 = it }
                        val r4 = processComb(comb4, combIdx4, dry, 0.72f, 0.36f) { combIdx4 = it }
                        (r1 + r2 + r3 + r4) * 0.25f
                    } else {
                        0f
                    }

                    // Warm analog soft limiter
                    val mixed = tanh((dry + outReverb * revGain) * 1.12).toFloat()
                    val absVal = if (mixed >= 0f) mixed else -mixed
                    if (absVal > peak) peak = absVal

                    pcmBuffer[i] = (mixed * 32767f).toInt().coerceIn(-32768, 32767).toShort()

                    // Decimate oscilloscope feed (~172 Hz update rate into 128-sample ring buffer)
                    waveDecimate++
                    if (waveDecimate >= 3) {
                        waveDecimate = 0
                        waveformBuffer[waveIdx] = mixed
                        waveIdx = (waveIdx + 1) and (WAVEFORM_SIZE - 1)
                    }
                }

                // Update visual peak smoothly
                waveformPeak = if (peak > waveformPeak) peak else waveformPeak * 0.84f

                // Decay note energy map gently for the harmonic resonance canvas
                for (m in 36..96) {
                    val e = noteEnergy[m]
                    if (e > 0.004f) {
                        noteEnergy[m] = e * 0.968f
                    } else if (e != 0f) {
                        noteEnergy[m] = 0f
                    }
                }

                track.write(pcmBuffer, 0, pcmBuffer.size)
            }
        } catch (_: Throwable) {
            // Audio device disconnect or lifecycle interrupt — fail cleanly so start() can recover
        } finally {
            if (track != null) {
                if (activeTrack === track) activeTrack = null
                runCatching { track.stop() }
                runCatching { track.release() }
            }
            synchronized(lifecycleLock) {
                if (generation == gen) {
                    running.set(false)
                }
            }
        }
    }

    private inline fun processComb(
        buf: FloatArray,
        idx: Int,
        input: Float,
        feedback: Float,
        damp: Float,
        updateIdx: (Int) -> Unit,
    ): Float {
        val output = buf[idx]
        val lp = when {
            buf === comb1 -> {
                val v = output * (1f - damp) + combLp1 * damp
                combLp1 = v
                v
            }
            buf === comb2 -> {
                val v = output * (1f - damp) + combLp2 * damp
                combLp2 = v
                v
            }
            buf === comb3 -> {
                val v = output * (1f - damp) + combLp3 * damp
                combLp3 = v
                v
            }
            else -> {
                val v = output * (1f - damp) + combLp4 * damp
                combLp4 = v
                v
            }
        }
        buf[idx] = input + lp * feedback
        val next = idx + 1
        updateIdx(if (next >= buf.size) 0 else next)
        return output
    }

    private fun renderVoiceSample(v: Voice): Float {
        val tSec = v.ageSamples.toDouble() / SAMPLE_RATE
        val inc = v.phaseInc
        val p = v.phase
        val p2 = v.phase2

        // Update envelope
        when (v.stage) {
            STAGE_ATTACK -> {
                val atkRate = when (v.timbre) {
                    PianoTimbre.GRAND -> 0.0048f
                    PianoTimbre.ELECTRIC -> 0.0036f
                    PianoTimbre.MUSIC_BOX -> 0.0090f
                    PianoTimbre.PAD -> 0.00028f
                }
                v.env += atkRate
                if (v.env >= 1f) {
                    v.env = 1f
                    v.stage = STAGE_DECAY
                }
            }
            STAGE_DECAY -> {
                val decayFactor = when (v.timbre) {
                    PianoTimbre.GRAND -> 0.99986f - (v.midi - 60) * 0.0000018f
                    PianoTimbre.ELECTRIC -> 0.99990f
                    PianoTimbre.MUSIC_BOX -> 0.99984f
                    PianoTimbre.PAD -> 0.99996f
                }
                v.env *= decayFactor.coerceIn(0.99950f, 0.99997f)
                if (v.env < 0.0008f) {
                    v.active = false
                    return 0f
                }
            }
            STAGE_RELEASE -> {
                val relFactor = when (v.timbre) {
                    PianoTimbre.GRAND -> 0.99915f
                    PianoTimbre.ELECTRIC -> 0.99925f
                    PianoTimbre.MUSIC_BOX -> 0.99945f
                    PianoTimbre.PAD -> 0.99972f
                }
                v.env *= relFactor
                if (v.env < 0.0008f) {
                    v.active = false
                    return 0f
                }
            }
        }

        val sample = when (v.timbre) {
            PianoTimbre.GRAND -> {
                val brightness = (0.35 + v.velocity * 0.65) * exp(-tSec * 2.2)
                val h1 = sin(p) * 0.62
                val h2 = sin(p * 2.001) * 0.24 * brightness
                val h3 = sin(p * 3.004) * 0.12 * brightness * exp(-tSec * 1.4)
                val h4 = sin(p * 4.010) * 0.055 * brightness * exp(-tSec * 3.0)
                // Soft felt hammer strike transient
                val hammer = if (tSec < 0.018) sin(p * 5.2) * (1.0 - tSec / 0.018) * 0.08 * v.velocity else 0.0
                (h1 + h2 + h3 + h4 + hammer) * 0.58
            }

            PianoTimbre.ELECTRIC -> {
                // Warm Rhodes-inspired FM tine + mellow fundamental
                val modIdx = 1.65 * v.velocity * exp(-tSec * 5.0)
                val mod = sin(p * 14.0) * modIdx * 0.18
                val body = sin(p + mod) * 0.68
                val warmth = sin(p * 2.0) * 0.16 * exp(-tSec * 2.4)
                val bell = sin(p * 7.0) * 0.07 * exp(-tSec * 7.5) * v.velocity
                (body + warmth + bell) * 0.56
            }

            PianoTimbre.MUSIC_BOX -> {
                val fundamental = sin(p) * 0.58
                val sparkle1 = sin(p * 2.756) * 0.22 * exp(-tSec * 3.2)
                val sparkle2 = sin(p * 5.404) * 0.12 * exp(-tSec * 6.5)
                (fundamental + sparkle1 + sparkle2) * 0.54
            }

            PianoTimbre.PAD -> {
                // Gentle detuned dual-oscillator swell
                val o1 = sin(p) * 0.45
                val o2 = sin(p2) * 0.42
                val sub = sin(p * 0.5) * 0.18
                val air = sin(p * 2.0) * 0.08
                (o1 + o2 + sub + air) * 0.48
            }
        }

        v.phase = (p + inc) % TWO_PI
        v.phase2 = (p2 + inc * 1.0055) % TWO_PI
        v.ageSamples++

        return (sample * v.env * v.velocity).toFloat()
    }

    private class Voice {
        var active = false
        var midi = 60
        var velocity = 0.8f
        var timbre = PianoTimbre.GRAND
        var freq = 261.63
        var phase = 0.0
        var phase2 = 0.0
        var phaseInc = 0.0
        var env = 0f
        var stage = STAGE_RELEASE
        var sustained = false
        var ageSamples = 0
    }

    companion object {
        const val SAMPLE_RATE = 44100
        const val WAVEFORM_SIZE = 128
        private const val BUFFER_FRAMES = 256
        private const val MAX_VOICES = 32
        private const val TWO_PI = 2.0 * PI

        private const val CMD_NOTE_ON = 1
        private const val CMD_NOTE_OFF = 2
        private const val CMD_METRONOME = 3
        private const val CMD_ALL_OFF = 4
        private const val CMD_RELEASE_SUSTAIN = 5

        private const val STAGE_ATTACK = 0
        private const val STAGE_DECAY = 1
        private const val STAGE_RELEASE = 2

        private const val COMB_LEN_1 = 1557
        private const val COMB_LEN_2 = 1617
        private const val COMB_LEN_3 = 1491
        private const val COMB_LEN_4 = 1422
    }
}
