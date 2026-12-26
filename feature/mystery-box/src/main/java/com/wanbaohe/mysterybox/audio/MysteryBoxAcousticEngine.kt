package com.wanbaohe.mysterybox.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure-code stereo procedural audio synthesizer for the Mystery Box (奇匣) stage.
 * Zero bundled audio files: synthesizes ceramic/wood casket knock, harmonic charge swell,
 * mechanical hinge click + lid whoosh, crystal reveal chime, and pentatonic reward arpeggio
 * at 44.1 kHz with a lightweight 4-channel Freeverb tail and automatic idle sleep.
 */
class MysteryBoxAcousticEngine {

    private val running = AtomicBoolean(false)
    private val muted = AtomicBoolean(false)
    private val lock = ReentrantLock()
    private val voices = ArrayList<Voice>(24)
    private val idleFrames = AtomicInteger(0)

    @Volatile
    private var audioThread: Thread? = null

    @Volatile
    private var audioTrack: AudioTrack? = null

    fun setMuted(isMuted: Boolean) {
        muted.set(isMuted)
        if (isMuted) {
            lock.withLock { voices.clear() }
        }
    }

    /** Soft ceramic/lacquer tap when inspecting or knocking the closed casket. */
    fun playTapKnock(intensity: Float = 0.7f) {
        if (muted.get()) return
        val amp = intensity.coerceIn(0.25f, 1.0f)
        enqueue {
            // Warm resonant box body knock (two inharmonic modes + short filtered transient)
            voices += Voice.Modal(freq = 215f, amp = 0.28f * amp, decay = 18.0f, pan = -0.06f)
            voices += Voice.Modal(freq = 512f, amp = 0.16f * amp, decay = 26.0f, pan = 0.06f)
            voices += Voice.NoiseBurst(amp = 0.10f * amp, decay = 55.0f, cutoff = 0.35f, pan = 0f)
        }
    }

    /** Rising glass-harmonic hum while drawing / charging the box. */
    fun playChargePulse() {
        if (muted.get()) return
        enqueue {
            voices += Voice.Glide(
                startFreq = 329.63f, // E4
                endFreq = 493.88f,   // B4
                amp = 0.18f,
                durationSec = 0.42f,
                pan = -0.10f,
            )
            voices += Voice.Glide(
                startFreq = 659.25f, // E5
                endFreq = 987.77f,   // B5
                amp = 0.10f,
                durationSec = 0.42f,
                pan = 0.10f,
            )
        }
    }

    /** Hinged lid unlatch click + crystalline reveal chime (plus golden arpeggio if points > 0). */
    fun playReveal(rewardPoints: Int) {
        if (muted.get()) return
        enqueue {
            // 1. Crisp magnetic clasp unlatch + airy lid sweep
            voices += Voice.Modal(freq = 310f, amp = 0.22f, decay = 24.0f, pan = 0f)
            voices += Voice.NoiseBurst(amp = 0.14f, decay = 12.0f, cutoff = 0.18f, pan = 0f)

            // 2. Crystalline reveal chord (C5 - G5 - B5)
            val baseDelay = 0.06f
            voices += Voice.Bell(freq = 523.25f, amp = 0.22f, decay = 3.2f, delaySec = baseDelay, pan = -0.18f)
            voices += Voice.Bell(freq = 783.99f, amp = 0.18f, decay = 3.6f, delaySec = baseDelay + 0.045f, pan = 0.14f)
            voices += Voice.Bell(freq = 987.77f, amp = 0.14f, decay = 4.0f, delaySec = baseDelay + 0.09f, pan = -0.06f)

            // 3. Lucky reward shimmer arpeggio (D6 - E6 - G6) when points are won
            if (rewardPoints > 0) {
                val boost = if (rewardPoints >= 15) 1.15f else 0.95f
                voices += Voice.Bell(freq = 1174.66f, amp = 0.15f * boost, decay = 3.8f, delaySec = 0.16f, pan = 0.22f)
                voices += Voice.Bell(freq = 1318.51f, amp = 0.15f * boost, decay = 3.5f, delaySec = 0.24f, pan = -0.22f)
                voices += Voice.Bell(freq = 1567.98f, amp = 0.17f * boost, decay = 2.8f, delaySec = 0.33f, pan = 0.08f)
            }
        }
    }

    /** Crisp confirmation sparkle when points are claimed on "立即体验". */
    fun playClaimSparkle() {
        if (muted.get()) return
        enqueue {
            voices += Voice.Bell(freq = 880.0f, amp = 0.18f, decay = 5.5f, delaySec = 0f, pan = -0.12f)
            voices += Voice.Bell(freq = 1318.51f, amp = 0.20f, decay = 4.2f, delaySec = 0.055f, pan = 0.12f)
        }
    }

    fun release() {
        running.set(false)
        val t = audioThread
        audioThread = null
        try {
            t?.join(150)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        releaseTrack()
        lock.withLock { voices.clear() }
    }

    private fun enqueue(block: () -> Unit) {
        lock.withLock {
            if (voices.size > 20) {
                voices.subList(0, voices.size - 16).clear()
            }
            block()
            idleFrames.set(0)
        }
        ensureStarted()
    }

    private fun ensureStarted() {
        if (running.compareAndSet(false, true)) {
            val thread = Thread(::renderLoop, "MysteryBoxAcoustic").apply {
                isDaemon = true
                priority = Thread.NORM_PRIORITY + 1
            }
            audioThread = thread
            thread.start()
        }
    }

    private fun renderLoop() {
        val sampleRate = SAMPLE_RATE
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(CHUNK_FRAMES * 4)

        val track = try {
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
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            running.set(false)
            return
        }

        audioTrack = track
        try {
            track.play()
        } catch (_: Throwable) {
            releaseTrack()
            running.set(false)
            return
        }

        val pcm = ShortArray(CHUNK_FRAMES * 2)
        val reverbL = SimpleFreeverb(offset = 0)
        val reverbR = SimpleFreeverb(offset = 23)
        val active = ArrayList<Voice>(24)
        var rng = 0x5EED1234

        while (running.get()) {
            lock.withLock {
                if (voices.isNotEmpty()) {
                    active.addAll(voices)
                    voices.clear()
                }
            }

            if (active.isEmpty()) {
                val idle = idleFrames.addAndGet(CHUNK_FRAMES)
                if (idle > MAX_IDLE_FRAMES) {
                    // Auto-sleep after reverb tail decays completely
                    break
                }
            } else {
                idleFrames.set(0)
            }

            val isMuted = muted.get()
            for (i in 0 until CHUNK_FRAMES) {
                var dryL = 0f
                var dryR = 0f

                if (!isMuted && active.isNotEmpty()) {
                    var idx = active.size - 1
                    while (idx >= 0) {
                        val v = active[idx]
                        rng = rng * 1664525 + 1013904223
                        val white = ((rng ushr 9).toFloat() / 8388608f) - 1f
                        val sample = v.nextSample(INV_SAMPLE_RATE, white)
                        if (v.done) {
                            active.removeAt(idx)
                        } else if (sample != 0f) {
                            val pan = v.pan
                            dryL += sample * (0.5f - pan * 0.5f)
                            dryR += sample * (0.5f + pan * 0.5f)
                        }
                        idx--
                    }
                }

                val wetL = reverbL.process(dryL)
                val wetR = reverbR.process(dryR)

                val outL = tanh((dryL * 0.82f + wetL * 0.24f).toDouble()).toFloat()
                val outR = tanh((dryR * 0.82f + wetR * 0.24f).toDouble()).toFloat()

                pcm[i * 2] = (outL * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                pcm[i * 2 + 1] = (outR * 32767f).toInt().coerceIn(-32767, 32767).toShort()
            }

            val written = try {
                track.write(pcm, 0, pcm.size)
            } catch (_: Throwable) {
                -1
            }
            if (written < 0) break
        }

        releaseTrack()
        running.set(false)
    }

    private fun releaseTrack() {
        val t = audioTrack
        audioTrack = null
        try {
            t?.pause()
            t?.flush()
            t?.stop()
            t?.release()
        } catch (_: Throwable) {
            // Ignore audio teardown race
        }
    }

    private sealed class Voice(val pan: Float) {
        var done: Boolean = false
        abstract fun nextSample(dt: Float, whiteNoise: Float): Float

        class Modal(
            private val freq: Float,
            private val amp: Float,
            private val decay: Float,
            pan: Float,
        ) : Voice(pan) {
            private var t = 0f
            private var phase = 0.0

            override fun nextSample(dt: Float, whiteNoise: Float): Float {
                val env = exp((-t * decay).toDouble()).toFloat()
                if (env < 0.0006f) {
                    done = true
                    return 0f
                }
                val s = sin(phase).toFloat() * env * amp
                phase += 2.0 * PI * freq * dt
                t += dt
                return s
            }
        }

        class Bell(
            private val freq: Float,
            private val amp: Float,
            private val decay: Float,
            private var delaySec: Float,
            pan: Float,
        ) : Voice(pan) {
            private var t = 0f
            private var phase1 = 0.0
            private var phase2 = 0.0

            override fun nextSample(dt: Float, whiteNoise: Float): Float {
                if (delaySec > 0f) {
                    delaySec -= dt
                    return 0f
                }
                val attack = (t / 0.008f).coerceIn(0f, 1f)
                val env = exp((-t * decay).toDouble()).toFloat()
                if (t > 0.02f && env < 0.0005f) {
                    done = true
                    return 0f
                }
                val overtoneEnv = exp((-t * decay * 2.4f).toDouble()).toFloat()
                val s = (sin(phase1).toFloat() + 0.34f * sin(phase2).toFloat() * overtoneEnv) * attack * env * amp
                phase1 += 2.0 * PI * freq * dt
                phase2 += 2.0 * PI * (freq * 2.756f) * dt
                t += dt
                return s
            }
        }

        class Glide(
            private val startFreq: Float,
            private val endFreq: Float,
            private val amp: Float,
            private val durationSec: Float,
            pan: Float,
        ) : Voice(pan) {
            private var t = 0f
            private var phase = 0.0

            override fun nextSample(dt: Float, whiteNoise: Float): Float {
                if (t >= durationSec) {
                    done = true
                    return 0f
                }
                val progress = (t / durationSec).coerceIn(0f, 1f)
                val freq = startFreq + (endFreq - startFreq) * progress * progress
                val env = sin(progress * PI).toFloat()
                val s = sin(phase).toFloat() * env * amp
                phase += 2.0 * PI * freq * dt
                t += dt
                return s
            }
        }

        class NoiseBurst(
            private val amp: Float,
            private val decay: Float,
            private val cutoff: Float,
            pan: Float,
        ) : Voice(pan) {
            private var t = 0f
            private var lp = 0f

            override fun nextSample(dt: Float, whiteNoise: Float): Float {
                val env = exp((-t * decay).toDouble()).toFloat()
                if (env < 0.0008f) {
                    done = true
                    return 0f
                }
                lp += cutoff * (whiteNoise - lp)
                t += dt
                return lp * env * amp
            }
        }
    }

    private class SimpleFreeverb(offset: Int) {
        private val comb1 = Comb(1116 + offset, 0.72f, 0.28f)
        private val comb2 = Comb(1188 + offset, 0.70f, 0.28f)
        private val comb3 = Comb(1277 + offset, 0.68f, 0.28f)
        private val comb4 = Comb(1356 + offset, 0.66f, 0.28f)
        private val ap1 = AllPass(225 + offset)
        private val ap2 = AllPass(556 + offset)

        fun process(input: Float): Float {
            val sum = comb1.process(input) + comb2.process(input) + comb3.process(input) + comb4.process(input)
            return ap2.process(ap1.process(sum * 0.25f))
        }

        private class Comb(size: Int, private val feedback: Float, private val damp: Float) {
            private val buf = FloatArray(size)
            private var idx = 0
            private var store = 0f

            fun process(input: Float): Float {
                val out = buf[idx]
                store = out * (1f - damp) + store * damp
                buf[idx] = input + store * feedback
                idx = (idx + 1) % buf.size
                return out
            }
        }

        private class AllPass(size: Int) {
            private val buf = FloatArray(size)
            private var idx = 0

            fun process(input: Float): Float {
                val bufOut = buf[idx]
                val out = -input + bufOut
                buf[idx] = input + bufOut * 0.5f
                idx = (idx + 1) % buf.size
                return out
            }
        }
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val INV_SAMPLE_RATE = 1f / SAMPLE_RATE
        const val CHUNK_FRAMES = 512
        const val MAX_IDLE_FRAMES = SAMPLE_RATE * 2 // Auto-sleep after 2s of silence
    }
}
