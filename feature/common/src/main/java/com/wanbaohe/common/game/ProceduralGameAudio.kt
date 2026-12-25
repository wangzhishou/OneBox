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

package com.wanbaohe.common.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

sealed interface GameSoundCue {
    /** Soft ceramic tile slide whoosh (2048) */
    data object Slide : GameSoundCue

    /** Ascending crystal marimba chime; tier 1..13 maps log2(value) (2048) */
    data class Merge(val tier: Int, val pan: Float = 0f) : GameSoundCue

    /** Crisp tactile ceramic/glass keycap tap (Minesweeper / UI) */
    data class TileTap(val pan: Float = 0f) : GameSoundCue

    /** Ascending harp/bell arpeggio proportional to revealed cells (Minesweeper) */
    data class Cascade(val count: Int, val pan: Float = 0f) : GameSoundCue

    /** Metallic pin click for flag placement or removal (Minesweeper) */
    data class Flag(val placed: Boolean, val pan: Float = 0f) : GameSoundCue

    /** Warm stone-on-slate placement (Sudoku) */
    data class StonePlace(val digit: Int = 5, val pan: Float = 0f) : GameSoundCue

    /** Ultra-light pencil tick for candidate note toggle (Sudoku) */
    data object NoteTick : GameSoundCue

    /** Soft brush erase / undo swoosh (Sudoku / 2048) */
    data object Erase : GameSoundCue

    /** Gentle muted low dissonance for mistake (Sudoku) */
    data object Error : GameSoundCue

    /** Crystalline harmonic chime for row/col/box completion or hint (Sudoku) */
    data class UnitComplete(val level: Int = 1) : GameSoundCue

    /** Snake Arena food pellet chime, pitch scales with combo */
    data class Pellet(val combo: Int = 1, val pan: Float = 0f) : GameSoundCue

    /** Snake Arena special prize pickup chord */
    data object PrizePickup : GameSoundCue

    /** Deep resonant impact + filtered burst (Minesweeper mine / Snake Arena kill) */
    data class Impact(val heavy: Boolean = true, val pan: Float = 0f) : GameSoundCue

    /** Rising harmonic energy pulse (Snake Arena shield rescue) */
    data object ShieldPulse : GameSoundCue

    /** Warm triumphant harmonic fanfare (Win / 2048 / Milestone) */
    data object Victory : GameSoundCue

    /** Gentle descending warm cadence (Game Over) */
    data object GameOver : GameSoundCue
}

class ProceduralGameAudio {

    @Volatile
    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value && !released) {
                enqueue(KIND_ALL_OFF, 0, 0f)
            }
        }

    private val lifecycleLock = Any()
    private val commandLock = Any()

    @Volatile
    private var running = false

    @Volatile
    private var generation = 0L

    @Volatile
    private var audioThread: Thread? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var paused = false

    @Volatile
    private var released = false

    @Volatile
    private var ambientBgmEnabled = false

    // Lock-free single-consumer command ring (capacity 128, power of two)
    private val cmdKind = IntArray(CMD_CAPACITY)
    private val cmdArg = IntArray(CMD_CAPACITY)
    private val cmdPan = FloatArray(CMD_CAPACITY)

    @Volatile
    private var cmdWrite = 0

    @Volatile
    private var cmdRead = 0

    // Pre-allocated render state (touched only by the active render thread)
    private val voices = Array(MAX_VOICES) { index ->
        Voice((0x9E3779B9.toInt() xor (index * 2654435761.toInt())).let { if (it == 0) 1 else it })
    }
    private val pcmBuffer = ShortArray(BUFFER_FRAMES * 2)

    private val combBufL = arrayOf(
        FloatArray(1557), FloatArray(1617), FloatArray(1491), FloatArray(1422),
    )
    private val combBufR = arrayOf(
        FloatArray(1589), FloatArray(1649), FloatArray(1519), FloatArray(1453),
    )
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)
    private val combLpL = FloatArray(4)
    private val combLpR = FloatArray(4)

    private val padPhaseL = DoubleArray(3)
    private val padPhaseR = DoubleArray(3)
    private var padSampleCount = 0L

    @Volatile
    private var ambientGain = 0f

    fun play(cue: GameSoundCue) {
        if (!enabled || released || paused) return
        when (cue) {
            is GameSoundCue.Slide -> enqueue(KIND_SLIDE, 0, 0f)
            is GameSoundCue.Merge -> enqueue(KIND_MERGE, cue.tier, cue.pan)
            is GameSoundCue.TileTap -> enqueue(KIND_TILE_TAP, 0, cue.pan)
            is GameSoundCue.Cascade -> enqueue(KIND_CASCADE, cue.count, cue.pan)
            is GameSoundCue.Flag -> enqueue(KIND_FLAG, if (cue.placed) 1 else 0, cue.pan)
            is GameSoundCue.StonePlace -> enqueue(KIND_STONE_PLACE, cue.digit, cue.pan)
            is GameSoundCue.NoteTick -> enqueue(KIND_NOTE_TICK, 0, 0f)
            is GameSoundCue.Erase -> enqueue(KIND_ERASE, 0, 0f)
            is GameSoundCue.Error -> enqueue(KIND_ERROR, 0, 0f)
            is GameSoundCue.UnitComplete -> enqueue(KIND_UNIT_COMPLETE, cue.level, 0f)
            is GameSoundCue.Pellet -> enqueue(KIND_PELLET, cue.combo, cue.pan)
            is GameSoundCue.PrizePickup -> enqueue(KIND_PRIZE_PICKUP, 0, 0f)
            is GameSoundCue.Impact -> enqueue(KIND_IMPACT, if (cue.heavy) 1 else 0, cue.pan)
            is GameSoundCue.ShieldPulse -> enqueue(KIND_SHIELD_PULSE, 0, 0f)
            is GameSoundCue.Victory -> enqueue(KIND_VICTORY, 0, 0f)
            is GameSoundCue.GameOver -> enqueue(KIND_GAME_OVER, 0, 0f)
        }
        ensureStarted()
    }

    fun setAmbientBgmEnabled(enabled: Boolean) {
        if (released) return
        ambientBgmEnabled = enabled
        if (enabled && !paused) {
            ensureStarted()
        }
    }

    fun pause() {
        paused = true
        stopEngine()
    }

    fun resume() {
        if (released) return
        paused = false
        if (ambientBgmEnabled) {
            ensureStarted()
        }
    }

    fun release() {
        if (released) return
        released = true
        enabled = false
        ambientBgmEnabled = false
        stopEngine()
    }

    private fun enqueue(kind: Int, arg: Int, pan: Float) {
        synchronized(commandLock) {
            val write = cmdWrite
            val next = (write + 1) and CMD_MASK
            if (next == cmdRead) return
            cmdKind[write] = kind
            cmdArg[write] = arg
            cmdPan[write] = pan
            cmdWrite = next
        }
    }

    private fun ensureStarted() {
        synchronized(lifecycleLock) {
            if (released || paused) return
            if (running && audioThread?.isAlive == true) return
            startLocked()
        }
    }

    private fun startLocked() {
        running = true
        val gen = ++generation
        val thread = Thread({ renderLoop(gen) }, "OneBoxGameAudio-$gen")
        thread.isDaemon = true
        audioThread = thread
        thread.start()
    }

    private fun stopEngine() {
        val threadToStop: Thread?
        synchronized(lifecycleLock) {
            running = false
            generation++
            threadToStop = audioThread
            audioThread = null
            val track = activeTrack
            if (track != null) {
                try {
                    track.pause()
                } catch (_: Throwable) {
                }
                try {
                    track.flush()
                } catch (_: Throwable) {
                }
            }
        }
        if (threadToStop != null && threadToStop !== Thread.currentThread()) {
            try {
                threadToStop.join(600L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        for (v in voices) {
            v.active = false
        }
        ambientGain = 0f
        synchronized(commandLock) {
            cmdRead = cmdWrite
        }
    }

    private fun buildTrack(bufferBytes: Int, lowLatency: Boolean): AudioTrack? {
        val candidate = try {
            val builder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (lowLatency && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }
            builder.build()
        } catch (_: Throwable) {
            null
        } ?: return null

        if (candidate.state != AudioTrack.STATE_INITIALIZED) {
            try {
                candidate.release()
            } catch (_: Throwable) {
            }
            return null
        }
        return candidate
    }

    private fun renderLoop(gen: Long) {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        } catch (_: Throwable) {
        }
        var track: AudioTrack? = null
        ambientGain = 0f
        try {
            val minBufBytes = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            val trackBufferBytes = maxOf(minBufBytes, BUFFER_FRAMES * 8)

            val chosen = buildTrack(trackBufferBytes, lowLatency = true)
                ?: buildTrack(trackBufferBytes, lowLatency = false)
            track = chosen
            if (chosen == null) return
            activeTrack = chosen

            if (!running || generation != gen || paused) return
            chosen.play()

            var idleSamples = 0L
            while (running && generation == gen && !paused) {
                drainCommands()

                for (i in 0 until BUFFER_FRAMES) {
                    var sfxL = 0f
                    var sfxR = 0f
                    for (v in voices) {
                        if (!v.active) continue
                        val sample = renderVoiceSample(v)
                        sfxL += sample * v.leftGain
                        sfxR += sample * v.rightGain
                    }

                    val targetAmbient = if (ambientBgmEnabled && !paused) AMBIENT_GAIN else 0f
                    ambientGain += (targetAmbient - ambientGain) * 0.00015f
                    if (targetAmbient == 0f && ambientGain < 0.0001f) ambientGain = 0f
                    var padL = 0f
                    var padR = 0f
                    if (ambientGain > 0f) {
                        val cycleAngle =
                            (padSampleCount % PAD_CYCLE_SAMPLES).toDouble() / PAD_CYCLE_SAMPLES.toDouble() * TWO_PI
                        val breath = 0.74 + 0.26 * sin(cycleAngle * 2.0)
                        val padScale = ambientGain * breath.toFloat()
                        for (layer in 0 until 3) {
                            val weight = (
                                0.5 + 0.5 * sin(cycleAngle - layer * (TWO_PI / 3.0))
                                ).toFloat() * 0.6666667f
                            val pl = padPhaseL[layer]
                            val pr = padPhaseR[layer]
                            val waveL = sin(pl) * 0.86 + sin(pl * 2.0) * 0.14
                            val waveR = sin(pr) * 0.86 + sin(pr * 2.0) * 0.14
                            padL += (waveL * weight).toFloat() * padScale
                            padR += (waveR * weight).toFloat() * padScale

                            var nextL = pl + PAD_INC_L[layer]
                            if (nextL >= TWO_PI) nextL -= TWO_PI
                            var nextR = pr + PAD_INC_R[layer]
                            if (nextR >= TWO_PI) nextR -= TWO_PI
                            padPhaseL[layer] = nextL
                            padPhaseR[layer] = nextR
                        }
                        padSampleCount++
                    }

                    val revL = runCombs(combBufL, combIdxL, combLpL, sfxL * 0.8f + sfxR * 0.2f)
                    val revR = runCombs(combBufR, combIdxR, combLpR, sfxR * 0.8f + sfxL * 0.2f)

                    val mixL = (sfxL + revL * 0.16f) + padL
                    val mixR = (sfxR + revR * 0.16f) + padR

                    val outL = tanh(mixL.toDouble() * 1.15).toFloat() * 0.88f
                    val outR = tanh(mixR.toDouble() * 1.15).toFloat() * 0.88f

                    val idx = i shl 1
                    pcmBuffer[idx] = (outL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    pcmBuffer[idx + 1] = (outR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                }

                chosen.write(pcmBuffer, 0, pcmBuffer.size)

                if (!anyVoiceActive() && !ambientBgmEnabled) {
                    idleSamples += BUFFER_FRAMES.toLong()
                    if (idleSamples > IDLE_SLEEP_SAMPLES) break
                } else {
                    idleSamples = 0L
                }
            }
        } catch (_: Throwable) {
            // Audio device disconnect or lifecycle interruption — next play() starts a fresh track
        } finally {
            if (activeTrack === track) activeTrack = null
            track?.let { t ->
                try {
                    t.pause()
                    t.flush()
                } catch (_: Throwable) {
                }
                try {
                    t.release()
                } catch (_: Throwable) {
                }
            }
            synchronized(lifecycleLock) {
                if (generation == gen) {
                    running = false
                    if (audioThread === Thread.currentThread()) audioThread = null
                    if (!paused && !released && (ambientBgmEnabled || cmdRead != cmdWrite)) {
                        startLocked()
                    }
                }
            }
        }
    }

    private fun runCombs(
        buffers: Array<FloatArray>,
        indices: IntArray,
        lowpass: FloatArray,
        input: Float,
    ): Float {
        var sum = 0f
        for (k in 0 until 4) {
            val buf = buffers[k]
            val idx = indices[k]
            val out = buf[idx]
            val lp = out * 0.68f + lowpass[k] * 0.32f
            lowpass[k] = lp
            buf[idx] = input + lp * 0.80f
            var next = idx + 1
            if (next >= buf.size) next = 0
            indices[k] = next
            sum += out
        }
        return sum * 0.25f
    }

    private fun drainCommands() {
        while (cmdRead != cmdWrite) {
            val idx = cmdRead
            val kind = cmdKind[idx]
            val arg = cmdArg[idx]
            val pan = cmdPan[idx]
            cmdRead = (idx + 1) and CMD_MASK

            if (kind == KIND_ALL_OFF) {
                for (v in voices) {
                    if (v.active) {
                        v.durationSamples = v.ageSamples + 900
                        v.fadeSamples = 900
                    }
                }
            } else {
                triggerCue(kind, arg, pan)
            }
        }
    }

    private fun anyVoiceActive(): Boolean {
        for (v in voices) {
            if (v.active) return true
        }
        return false
    }

    private fun allocateVoice(): Voice {
        for (v in voices) {
            if (!v.active) return v
        }
        var oldest = voices[0]
        var bestProgress = -1f
        for (v in voices) {
            val duration = if (v.durationSamples > 0) v.durationSamples else 1
            val progress = if (v.delaySamples > 0) -1f else v.ageSamples.toFloat() / duration.toFloat()
            if (progress > bestProgress) {
                bestProgress = progress
                oldest = v
            }
        }
        return oldest
    }

    private fun spawnNote(
        timbre: Int,
        freq: Double,
        delayMs: Int,
        pan: Float,
        gain: Float,
        durationMs: Int,
        attackMs: Int,
        decayRate: Double,
        variant: Int = 0,
        freqMul: Double = 1.0,
    ) {
        val v = allocateVoice()
        v.active = true
        v.timbre = timbre
        v.variant = variant
        v.delaySamples = delayMs.coerceAtLeast(0) * SAMPLE_RATE / 1000
        v.ageSamples = 0
        v.durationSamples = (durationMs.coerceAtLeast(10) * SAMPLE_RATE / 1000).coerceAtLeast(256)
        v.attackSamples = (attackMs.coerceAtLeast(1) * SAMPLE_RATE / 1000).coerceAtLeast(32)
        v.fadeSamples = minOf((SAMPLE_RATE * 0.06).toInt(), v.durationSamples / 3).coerceAtLeast(64)
        v.gain = gain
        v.decayRate = decayRate
        v.freqMul = freqMul
        v.phase = 0.0
        v.phase2 = 0.0
        v.phaseInc = TWO_PI * freq / SAMPLE_RATE
        v.phase2Inc = if (timbre == TIMBRE_ERROR) {
            v.phaseInc * 1.059463
        } else {
            v.phaseInc
        }
        v.fltLow = 0f
        v.fltBand = 0f

        val angle = (pan.coerceIn(-1f, 1f) + 1f) * (PI * 0.25)
        v.leftGain = cos(angle).toFloat()
        v.rightGain = sin(angle).toFloat()
    }

    private fun triggerCue(kind: Int, arg: Int, pan: Float) {
        when (kind) {
            KIND_SLIDE -> {
                spawnNote(
                    timbre = TIMBRE_SLIDE,
                    freq = 250.0,
                    delayMs = 0,
                    pan = 0f,
                    gain = 0.26f,
                    durationMs = 190,
                    attackMs = 12,
                    decayRate = 14.0,
                    freqMul = 0.99993,
                )
            }

            KIND_MERGE -> {
                val index = (arg - 1).coerceIn(0, 12)
                val freq = PENTATONIC_13[index]
                spawnNote(
                    timbre = TIMBRE_MARIMBA,
                    freq = freq,
                    delayMs = 0,
                    pan = pan,
                    gain = 0.34f,
                    durationMs = 1200,
                    attackMs = 3,
                    decayRate = 4.0,
                )
                if (arg >= 5) {
                    spawnNote(
                        timbre = TIMBRE_CRYSTAL,
                        freq = freq * 2.0,
                        delayMs = 20,
                        pan = pan,
                        gain = 0.09f,
                        durationMs = 900,
                        attackMs = 4,
                        decayRate = 5.0,
                    )
                }
            }

            KIND_TILE_TAP -> {
                spawnNote(
                    timbre = TIMBRE_CERAMIC,
                    freq = 1480.0,
                    delayMs = 0,
                    pan = pan,
                    gain = 0.30f,
                    durationMs = 95,
                    attackMs = 1,
                    decayRate = 52.0,
                )
            }

            KIND_CASCADE -> {
                val notes = arg.coerceIn(1, 8)
                val offset = if (arg >= 12) 4 else if (arg >= 6) 2 else 0
                for (i in 0 until notes) {
                    val freq = CASCADE_NOTES[(offset + i).coerceAtMost(CASCADE_NOTES.size - 1)]
                    spawnNote(
                        timbre = TIMBRE_HARP,
                        freq = freq,
                        delayMs = i * 42,
                        pan = pan,
                        gain = 0.24f,
                        durationMs = 1350,
                        attackMs = 4,
                        decayRate = 3.8,
                    )
                }
            }

            KIND_FLAG -> {
                if (arg != 0) {
                    spawnNote(
                        timbre = TIMBRE_CERAMIC,
                        freq = 2093.0,
                        delayMs = 0,
                        pan = pan,
                        gain = 0.26f,
                        durationMs = 145,
                        attackMs = 1,
                        decayRate = 32.0,
                        variant = 1,
                        freqMul = 1.00008,
                    )
                } else {
                    spawnNote(
                        timbre = TIMBRE_CERAMIC,
                        freq = 1760.0,
                        delayMs = 0,
                        pan = pan,
                        gain = 0.24f,
                        durationMs = 135,
                        attackMs = 1,
                        decayRate = 36.0,
                        variant = 2,
                        freqMul = 0.99990,
                    )
                }
            }

            KIND_STONE_PLACE -> {
                val freq = STONE_NOTES[(arg - 1).coerceIn(0, STONE_NOTES.size - 1)]
                spawnNote(
                    timbre = TIMBRE_STONE,
                    freq = freq,
                    delayMs = 0,
                    pan = pan,
                    gain = 0.32f,
                    durationMs = 260,
                    attackMs = 2,
                    decayRate = 17.0,
                )
            }

            KIND_NOTE_TICK -> {
                spawnNote(
                    timbre = TIMBRE_TICK,
                    freq = 2637.0,
                    delayMs = 0,
                    pan = 0f,
                    gain = 0.10f,
                    durationMs = 32,
                    attackMs = 1,
                    decayRate = 150.0,
                )
            }

            KIND_ERASE -> {
                spawnNote(
                    timbre = TIMBRE_BRUSH,
                    freq = 587.33,
                    delayMs = 0,
                    pan = 0f,
                    gain = 0.17f,
                    durationMs = 230,
                    attackMs = 20,
                    decayRate = 4.0,
                    freqMul = 0.99996,
                )
            }

            KIND_ERROR -> {
                spawnNote(
                    timbre = TIMBRE_ERROR,
                    freq = 185.0,
                    delayMs = 0,
                    pan = 0f,
                    gain = 0.24f,
                    durationMs = 460,
                    attackMs = 12,
                    decayRate = 8.0,
                )
            }

            KIND_UNIT_COMPLETE -> {
                val offset = (arg - 1).coerceIn(0, 2)
                spawnNote(TIMBRE_CRYSTAL, CHIME_NOTES[offset], 0, 0f, 0.22f, 1400, 3, 3.2)
                spawnNote(TIMBRE_CRYSTAL, CHIME_NOTES[offset + 2], 55, 0f, 0.22f, 1400, 3, 3.2)
                spawnNote(TIMBRE_CRYSTAL, CHIME_NOTES[offset + 3], 110, 0f, 0.24f, 1500, 3, 3.0)
                if (arg >= 3) {
                    spawnNote(TIMBRE_CRYSTAL, CHIME_NOTES[offset + 5], 165, 0f, 0.20f, 1600, 4, 2.9)
                }
            }

            KIND_PELLET -> {
                val index = (arg - 1).coerceIn(0, PELLET_NOTES.size - 1)
                spawnNote(
                    timbre = TIMBRE_CRYSTAL,
                    freq = PELLET_NOTES[index],
                    delayMs = 0,
                    pan = pan,
                    gain = 0.23f,
                    durationMs = 500,
                    attackMs = 2,
                    decayRate = 9.0,
                    freqMul = 1.00004,
                )
            }

            KIND_PRIZE_PICKUP -> {
                spawnNote(TIMBRE_CRYSTAL, 523.25, 0, -0.2f, 0.20f, 1300, 4, 3.4)
                spawnNote(TIMBRE_CRYSTAL, 659.25, 32, 0.2f, 0.20f, 1300, 4, 3.4)
                spawnNote(TIMBRE_CRYSTAL, 783.99, 64, -0.1f, 0.21f, 1400, 4, 3.3)
                spawnNote(TIMBRE_CRYSTAL, 1174.66, 96, 0.15f, 0.22f, 1500, 4, 3.2)
                spawnNote(TIMBRE_CRYSTAL, 1046.5, 132, 0f, 0.18f, 1600, 5, 2.8)
            }

            KIND_IMPACT -> {
                val heavy = arg != 0
                spawnNote(
                    timbre = TIMBRE_IMPACT,
                    freq = if (heavy) 115.0 else 165.0,
                    delayMs = 0,
                    pan = pan,
                    gain = if (heavy) 0.56f else 0.40f,
                    durationMs = if (heavy) 620 else 360,
                    attackMs = 2,
                    decayRate = if (heavy) 6.5 else 9.5,
                    variant = if (heavy) 1 else 0,
                    freqMul = if (heavy) 0.99985 else 0.99980,
                )
            }

            KIND_SHIELD_PULSE -> {
                spawnNote(TIMBRE_SHIELD, 523.25, 0, -0.15f, 0.22f, 950, 8, 4.2, freqMul = 1.000012)
                spawnNote(TIMBRE_SHIELD, 783.99, 70, 0.15f, 0.23f, 950, 8, 4.2, freqMul = 1.000012)
                spawnNote(TIMBRE_SHIELD, 1046.5, 140, 0f, 0.24f, 1050, 8, 4.0, freqMul = 1.000010)
            }

            KIND_VICTORY -> {
                // Warm sub-root + ascending pentatonic fanfare resolving into a bright major-add9 chord
                spawnNote(TIMBRE_RHODES, 130.81, 0, 0f, 0.22f, 1500, 10, 2.6)
                spawnNote(TIMBRE_MARIMBA, 523.25, 0, -0.2f, 0.26f, 1250, 3, 3.2)
                spawnNote(TIMBRE_MARIMBA, 659.25, 95, -0.1f, 0.26f, 1250, 3, 3.2)
                spawnNote(TIMBRE_MARIMBA, 783.99, 190, 0.1f, 0.27f, 1300, 3, 3.1)
                spawnNote(TIMBRE_MARIMBA, 1046.5, 285, 0.2f, 0.28f, 1500, 3, 2.8)
                spawnNote(TIMBRE_RHODES, 392.0, 400, -0.25f, 0.20f, 1700, 8, 2.6, variant = 1)
                spawnNote(TIMBRE_RHODES, 523.25, 400, 0f, 0.22f, 1700, 8, 2.6, variant = 1)
                spawnNote(TIMBRE_RHODES, 659.25, 400, 0.2f, 0.22f, 1700, 8, 2.6, variant = 1)
                spawnNote(TIMBRE_RHODES, 783.99, 400, 0.3f, 0.20f, 1700, 8, 2.6, variant = 1)
                spawnNote(TIMBRE_CRYSTAL, 1318.51, 410, 0f, 0.18f, 1700, 4, 2.8)
            }

            KIND_GAME_OVER -> {
                spawnNote(TIMBRE_RHODES, 440.0, 0, -0.1f, 0.24f, 1150, 8, 2.8)
                spawnNote(TIMBRE_RHODES, 392.0, 170, -0.05f, 0.24f, 1150, 8, 2.8)
                spawnNote(TIMBRE_RHODES, 329.63, 340, 0.05f, 0.24f, 1250, 8, 2.7)
                spawnNote(TIMBRE_RHODES, 261.63, 520, 0.1f, 0.25f, 1650, 10, 2.5)
            }

            else -> Unit
        }
    }

    private fun filterNoise(v: Voice, cutoffHz: Double, damping: Float): Float {
        var x = v.noiseState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        v.noiseState = x
        val white = x.toFloat() * 4.6566129e-10f

        val safeCutoff = cutoffHz.coerceIn(80.0, 12000.0)
        val f = (2.0 * sin(PI * safeCutoff * INV_SR)).toFloat().coerceAtMost(0.6f)
        v.fltLow += f * v.fltBand
        val high = white - v.fltLow - damping * v.fltBand
        v.fltBand += f * high
        return v.fltBand
    }

    private fun renderVoiceSample(v: Voice): Float {
        if (v.delaySamples > 0) {
            v.delaySamples--
            return 0f
        }
        if (v.ageSamples >= v.durationSamples) {
            v.active = false
            return 0f
        }

        val t = v.ageSamples.toDouble() * INV_SR
        val p = v.phase
        val sample: Double

        when (v.timbre) {
            TIMBRE_SLIDE -> {
                val cutoff = 650.0 + 750.0 * exp(-t * 14.0)
                val band = filterNoise(v, cutoff, 0.85f)
                sample = band.toDouble() * 1.35 + sin(p) * 0.30
            }

            TIMBRE_MARIMBA -> {
                sample = sin(p) * 0.74 +
                    sin(p * 2.0) * 0.12 * exp(-t * 8.0) +
                    sin(p * 3.98) * 0.20 * exp(-t * 22.0) +
                    sin(p * 9.2) * 0.06 * exp(-t * 55.0)
            }

            TIMBRE_CRYSTAL -> {
                val mod = sin(p * 2.0) * (1.35 * exp(-t * 6.5))
                sample = sin(p + mod) * 0.68 +
                    sin(p * 2.001) * 0.18 * exp(-t * 4.5) +
                    sin(p * 3.005) * 0.10 * exp(-t * 8.0)
            }

            TIMBRE_HARP -> {
                sample = sin(p) * 0.62 +
                    sin(p * 2.0) * 0.24 * exp(-t * 5.0) +
                    sin(p * 3.0) * 0.13 * exp(-t * 9.5) +
                    sin(p * 4.0) * 0.07 * exp(-t * 16.0) +
                    sin(p * 5.0) * 0.04 * exp(-t * 24.0)
            }

            TIMBRE_CERAMIC -> {
                val click = filterNoise(v, 3600.0, 0.6f).toDouble() * exp(-t * 240.0)
                val ratio = if (v.variant == 2) 2.65 else 2.756
                sample = sin(p) * 0.62 +
                    sin(p * ratio) * 0.24 * exp(-t * 65.0) +
                    sin(p * 5.404) * 0.12 * exp(-t * 120.0) +
                    click * 0.22
            }

            TIMBRE_STONE -> {
                val thudNoise = filterNoise(v, 900.0, 0.75f).toDouble() * exp(-t * 110.0)
                sample = sin(p) * 0.68 +
                    sin(p * 2.0) * 0.20 * exp(-t * 35.0) +
                    sin(p * 0.5) * 0.28 * exp(-t * 42.0) +
                    thudNoise * 0.35
            }

            TIMBRE_TICK -> {
                val noise = filterNoise(v, 3200.0, 0.7f)
                sample = noise.toDouble() * 0.85 + sin(p) * 0.22
            }

            TIMBRE_BRUSH -> {
                val remainingRatio = 1.0 - (v.ageSamples.toDouble() / v.durationSamples.toDouble())
                val cutoff = 650.0 + 1500.0 * remainingRatio * remainingRatio
                val noise = filterNoise(v, cutoff, 0.65f)
                sample = noise.toDouble() * 1.25 + sin(p) * 0.12
            }

            TIMBRE_ERROR -> {
                sample = sin(p) * 0.56 + sin(v.phase2) * 0.52 + sin(p * 0.5) * 0.18
            }

            TIMBRE_IMPACT -> {
                val heavy = v.variant == 1
                val cutoff = if (heavy) {
                    520.0 + 900.0 * exp(-t * 30.0)
                } else {
                    750.0 + 1200.0 * exp(-t * 38.0)
                }
                filterNoise(v, cutoff, 0.6f)
                val lowNoise = v.fltLow.toDouble()
                val noiseEnv = exp(-t * (if (heavy) 11.0 else 16.0))
                sample = sin(p) * 0.88 +
                    sin(p * 0.5) * 0.25 * exp(-t * 9.0) +
                    lowNoise * noiseEnv * (if (heavy) 2.2 else 1.5)
            }

            TIMBRE_RHODES -> {
                val modDepth = (if (v.variant == 1) 1.35 else 0.85) * exp(-t * 5.5)
                sample = sin(p + sin(p * 2.0) * modDepth) * 0.76 +
                    sin(p * 2.0) * 0.14 * exp(-t * 6.0) +
                    sin(p * 3.0) * 0.05 * exp(-t * 10.0)
            }

            else -> { // TIMBRE_SHIELD
                sample = sin(p) * 0.58 +
                    sin(p * 1.5) * (0.35 * exp(-t * 3.0)) +
                    sin(p * 2.0) * 0.20 * exp(-t * 5.0) +
                    sin(p * 2.5) * 0.12 * exp(-t * 6.0)
            }
        }

        val attackT = (v.ageSamples.toFloat() / v.attackSamples.toFloat()).coerceIn(0f, 1f)
        val attack = attackT * attackT * (3f - 2f * attackT)
        val remaining = v.durationSamples - v.ageSamples
        val release = if (remaining < v.fadeSamples) {
            (remaining.toFloat() / v.fadeSamples.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        val bodyEnv = if (v.timbre == TIMBRE_BRUSH) {
            val s = sin(PI * (v.ageSamples.toDouble() / v.durationSamples.toDouble())).toFloat()
            s * s
        } else {
            exp(-t * v.decayRate).toFloat()
        }

        v.phase = (p + v.phaseInc) % TWO_PI
        v.phase2 = (v.phase2 + v.phase2Inc) % TWO_PI
        v.phaseInc *= v.freqMul
        v.phase2Inc *= v.freqMul
        v.ageSamples++

        return sample.toFloat() * bodyEnv * attack * release * v.gain
    }

    private class Voice(noiseSeed: Int) {
        var active = false
        var timbre = 0
        var variant = 0
        var phase = 0.0
        var phase2 = 0.0
        var phaseInc = 0.0
        var phase2Inc = 0.0
        var freqMul = 1.0
        var delaySamples = 0
        var ageSamples = 0
        var durationSamples = 0
        var attackSamples = 1
        var fadeSamples = 1
        var gain = 0.3f
        var decayRate = 4.0
        var leftGain = 0.7071f
        var rightGain = 0.7071f
        var fltLow = 0f
        var fltBand = 0f
        var noiseState = noiseSeed
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val BUFFER_FRAMES = 256
        private const val MAX_VOICES = 24
        private const val CMD_CAPACITY = 128
        private const val CMD_MASK = CMD_CAPACITY - 1

        private const val TWO_PI = 2.0 * PI
        private const val INV_SR = 1.0 / SAMPLE_RATE
        private const val AMBIENT_GAIN = 0.045f
        private val IDLE_SLEEP_SAMPLES = (SAMPLE_RATE * 2.5).toLong()
        private const val PAD_CYCLE_SECONDS = 16L
        private val PAD_CYCLE_SAMPLES = SAMPLE_RATE.toLong() * PAD_CYCLE_SECONDS

        private val PAD_FREQS = doubleArrayOf(261.6256, 391.9954, 587.3295)
        private val PAD_INC_L = doubleArrayOf(
            TWO_PI * PAD_FREQS[0] * 0.9986 / SAMPLE_RATE,
            TWO_PI * PAD_FREQS[1] * 0.9986 / SAMPLE_RATE,
            TWO_PI * PAD_FREQS[2] * 0.9986 / SAMPLE_RATE,
        )
        private val PAD_INC_R = doubleArrayOf(
            TWO_PI * PAD_FREQS[0] * 1.0014 / SAMPLE_RATE,
            TWO_PI * PAD_FREQS[1] * 1.0014 / SAMPLE_RATE,
            TWO_PI * PAD_FREQS[2] * 1.0014 / SAMPLE_RATE,
        )

        private val PENTATONIC_13 = doubleArrayOf(
            261.63, 293.66, 329.63, 392.0, 440.0, 523.25, 587.33,
            659.25, 783.99, 880.0, 1046.5, 1174.66, 1318.51,
        )
        private val CASCADE_NOTES = doubleArrayOf(
            523.25, 587.33, 659.25, 783.99, 880.0,
            1046.5, 1174.66, 1318.51, 1567.98, 1760.0, 2093.0,
        )
        private val STONE_NOTES = doubleArrayOf(
            261.63, 293.66, 329.63, 392.0, 440.0, 523.25, 587.33, 659.25, 783.99,
        )
        private val CHIME_NOTES = doubleArrayOf(
            1046.5, 1174.66, 1318.51, 1567.98, 1760.0, 2093.0, 2349.32, 2637.02,
        )
        private val PELLET_NOTES = doubleArrayOf(
            523.25, 587.33, 659.25, 783.99, 880.0, 1046.5,
            1174.66, 1318.51, 1567.98, 1760.0, 2093.0, 2349.32,
        )

        private const val KIND_SLIDE = 1
        private const val KIND_MERGE = 2
        private const val KIND_TILE_TAP = 3
        private const val KIND_CASCADE = 4
        private const val KIND_FLAG = 5
        private const val KIND_STONE_PLACE = 6
        private const val KIND_NOTE_TICK = 7
        private const val KIND_ERASE = 8
        private const val KIND_ERROR = 9
        private const val KIND_UNIT_COMPLETE = 10
        private const val KIND_PELLET = 11
        private const val KIND_PRIZE_PICKUP = 12
        private const val KIND_IMPACT = 13
        private const val KIND_SHIELD_PULSE = 14
        private const val KIND_VICTORY = 15
        private const val KIND_GAME_OVER = 16
        private const val KIND_ALL_OFF = 17

        private const val TIMBRE_SLIDE = 1
        private const val TIMBRE_MARIMBA = 2
        private const val TIMBRE_CRYSTAL = 3
        private const val TIMBRE_HARP = 4
        private const val TIMBRE_CERAMIC = 5
        private const val TIMBRE_STONE = 6
        private const val TIMBRE_TICK = 7
        private const val TIMBRE_BRUSH = 8
        private const val TIMBRE_ERROR = 9
        private const val TIMBRE_IMPACT = 10
        private const val TIMBRE_RHODES = 11
        private const val TIMBRE_SHIELD = 12
    }
}

@Composable
fun rememberProceduralGameAudio(
    enabled: Boolean = true,
    ambientBgmEnabled: Boolean = false,
): ProceduralGameAudio {
    val audio = remember { ProceduralGameAudio() }

    LaunchedEffect(audio, enabled) {
        audio.enabled = enabled
    }
    LaunchedEffect(audio, ambientBgmEnabled) {
        audio.setAmbientBgmEnabled(ambientBgmEnabled)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, audio) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> audio.pause()
                Lifecycle.Event.ON_RESUME -> audio.resume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(audio) {
        onDispose {
            audio.release()
        }
    }

    return audio
}
