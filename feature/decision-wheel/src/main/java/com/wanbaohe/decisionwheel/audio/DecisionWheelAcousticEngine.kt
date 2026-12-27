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

package com.wanbaohe.decisionwheel.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * 决策转盘纯代码立体声物理声学合成引擎（0 音频文件、0 网络延迟、16 复音 + 4 通道 Freeverb）。
 *
 * 继承项目「金石 / 木磬」同源音色家族：
 * - [playPegTick]：按真实过钉角速度实时调制——高速清脆短促、中速温润木/黄铜共鸣、
 *   最后数颗临界钉厚实清透，注入微量音高与声像人性化抖动；
 * - [playManualDetent]：手指慢拨盘面时的瑞士表冠“滴答”微音；
 * - [playHubPress]：按下中心精工轴盖时的轻脆微锁声；
 * - [playRevealChime]：停稳揭晓的双拍频磬铃 C6 + 暖三/五度泛音 + 极柔低频底托；
 * - 无声 1.5s 自动休眠释放 AudioTrack，退后台零耗电。
 */
internal class DecisionWheelAcousticEngine {

    @Volatile
    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value && !released) {
                enqueue(CMD_ALL_OFF, 0f, 0)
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

    private val cmdKind = IntArray(CMD_CAPACITY)
    private val cmdSpeed = FloatArray(CMD_CAPACITY)
    private val cmdSector = IntArray(CMD_CAPACITY)

    @Volatile
    private var cmdWrite = 0

    @Volatile
    private var cmdRead = 0

    private val voices = Array(MAX_VOICES) { idx ->
        Voice((0x9E3779B9.toInt() xor (idx * 2654435761.toInt())).let { if (it == 0) 1 else it })
    }
    private val pcmBuffer = ShortArray(BUFFER_FRAMES * 2)
    private var rngState: Int = 0x51A7BEEF.toInt()

    // 4-channel stereo Freeverb comb reverb for quiet room air
    private val combBufL = arrayOf(
        FloatArray(1116), FloatArray(1188), FloatArray(1277), FloatArray(1356),
    )
    private val combBufR = arrayOf(
        FloatArray(1139), FloatArray(1211), FloatArray(1300), FloatArray(1379),
    )
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)
    private val combLpL = FloatArray(4)
    private val combLpR = FloatArray(4)

    fun playPegTick(angularSpeedRadSec: Float, sectorIndex: Int) {
        if (!enabled || released || paused) return
        enqueue(CMD_PEG_TICK, angularSpeedRadSec.coerceIn(0.2f, 40f), sectorIndex)
        ensureStarted()
    }

    fun playManualDetent(sectorIndex: Int) {
        if (!enabled || released || paused) return
        enqueue(CMD_MANUAL_DETENT, 1f, sectorIndex)
        ensureStarted()
    }

    fun playHubPress() {
        if (!enabled || released || paused) return
        enqueue(CMD_HUB_PRESS, 1f, 0)
        ensureStarted()
    }

    fun playRevealChime() {
        if (!enabled || released || paused) return
        enqueue(CMD_REVEAL, 1f, 0)
        ensureStarted()
    }

    fun pause() {
        paused = true
        stopEngine()
    }

    fun resume() {
        if (released) return
        paused = false
    }

    fun release() {
        if (released) return
        released = true
        enabled = false
        stopEngine()
    }

    private fun enqueue(kind: Int, speed: Float, sector: Int) {
        synchronized(commandLock) {
            val write = cmdWrite
            val next = (write + 1) and CMD_MASK
            if (next == cmdRead) return
            cmdKind[write] = kind
            cmdSpeed[write] = speed
            cmdSector[write] = sector
            cmdWrite = next
        }
    }

    private fun ensureStarted() {
        synchronized(lifecycleLock) {
            if (released || paused) return
            if (running && audioThread?.isAlive == true) return
            running = true
            val gen = ++generation
            val thread = Thread({ renderLoop(gen) }, "WheelAcoustic-$gen").apply {
                isDaemon = true
            }
            audioThread = thread
            thread.start()
        }
    }

    private fun stopEngine() {
        val threadToStop: Thread?
        synchronized(lifecycleLock) {
            running = false
            generation++
            threadToStop = audioThread
            audioThread = null
            activeTrack?.let { t ->
                runCatching {
                    t.pause()
                    t.flush()
                    t.stop()
                }
            }
        }
        if (threadToStop != null && threadToStop !== Thread.currentThread()) {
            runCatching { threadToStop.join(250L) }
        }
        synchronized(commandLock) {
            cmdRead = cmdWrite
        }
    }

    private fun renderLoop(myGen: Long) {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
        val track = createAudioTrack() ?: run {
            synchronized(lifecycleLock) {
                if (generation == myGen) {
                    running = false
                    audioThread = null
                }
            }
            return
        }
        synchronized(lifecycleLock) {
            if (!running || generation != myGen || released || paused) {
                runCatching { track.release() }
                return
            }
            activeTrack = track
        }

        resetReverbState()
        for (v in voices) v.active = false

        var idleFrames = 0
        try {
            track.play()
            while (running && generation == myGen && !released && !paused) {
                drainCommands()
                val hasActiveVoice = renderBlock()
                val written = track.write(pcmBuffer, 0, pcmBuffer.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) break

                if (hasActiveVoice) {
                    idleFrames = 0
                } else {
                    idleFrames += BUFFER_FRAMES
                    if (idleFrames >= IDLE_SLEEP_FRAMES) break
                }
            }
        } catch (_: Throwable) {
            // Ignore AudioTrack teardown race
        } finally {
            synchronized(lifecycleLock) {
                if (activeTrack === track) activeTrack = null
                if (generation == myGen) {
                    running = false
                    audioThread = null
                }
            }
            runCatching {
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.pause()
                    track.flush()
                    track.stop()
                }
            }
            runCatching { track.release() }
        }
    }

    private fun createAudioTrack(): AudioTrack? = runCatching {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(BUFFER_FRAMES * 4)
        val builder = AudioTrack.Builder()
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
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }
        builder.build().takeIf { it.state == AudioTrack.STATE_INITIALIZED }
    }.getOrNull()

    private fun drainCommands() {
        while (cmdRead != cmdWrite) {
            val idx = cmdRead
            val kind = cmdKind[idx]
            val speed = cmdSpeed[idx]
            val sector = cmdSector[idx]
            cmdRead = (idx + 1) and CMD_MASK

            when (kind) {
                CMD_ALL_OFF -> for (v in voices) v.fadeOut()
                CMD_PEG_TICK -> triggerPegTick(speed, sector)
                CMD_MANUAL_DETENT -> triggerManualDetent(sector)
                CMD_HUB_PRESS -> triggerHubPress()
                CMD_REVEAL -> triggerRevealChime()
            }
        }
    }

    private fun nextRand01(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        return ((x ushr 8) and 0xFFFFFF) / 16777215f
    }

    private fun triggerPegTick(angularSpeedRadSec: Float, sector: Int) {
        // Normalize speed: 0 = final suspenseful crawl, 1 = fast spin
        val fast = ((angularSpeedRadSec - 1.5f) / 16f).coerceIn(0f, 1f)
        val jitter = 0.985f + nextRand01() * 0.030f
        val pan = ((sector % 5) - 2) * 0.045f + (nextRand01() - 0.5f) * 0.04f

        // Fast = crisper, shorter, slightly higher; Slow = fuller warm wood/brass body with presence
        val baseFreq = (760f + fast * 210f) * jitter
        val bodyDecay = 0.042f - fast * 0.024f
        val bodyGain = (0.36f - fast * 0.14f) * (0.94f + nextRand01() * 0.12f)

        allocVoice().init(
            kind = VOICE_PEG_BODY,
            freq = baseFreq,
            harmonic2 = 2.31f,
            harmonic3 = 3.94f,
            durationSec = bodyDecay * 3.4f,
            decaySec = bodyDecay,
            gain = bodyGain,
            pan = pan,
            reverbSend = 0.18f + (1f - fast) * 0.18f,
        )

        // Short tactile flapper scrape transient
        allocVoice().init(
            kind = VOICE_NOISE_CLICK,
            freq = 3200f + fast * 2200f,
            harmonic2 = 1f,
            harmonic3 = 1f,
            durationSec = 0.016f,
            decaySec = 0.0032f,
            gain = 0.16f + (1f - fast) * 0.08f,
            pan = pan,
            reverbSend = 0.10f,
        )
    }

    private fun triggerManualDetent(sector: Int) {
        val jitter = 0.988f + nextRand01() * 0.024f
        val pan = ((sector % 3) - 1) * 0.06f
        allocVoice().init(
            kind = VOICE_PEG_BODY,
            freq = 1180f * jitter,
            harmonic2 = 2.42f,
            harmonic3 = 4.10f,
            durationSec = 0.045f,
            decaySec = 0.011f,
            gain = 0.22f,
            pan = pan,
            reverbSend = 0.14f,
        )
    }

    private fun triggerHubPress() {
        allocVoice().init(
            kind = VOICE_PEG_BODY,
            freq = 340f,
            harmonic2 = 2.15f,
            harmonic3 = 3.80f,
            durationSec = 0.075f,
            decaySec = 0.018f,
            gain = 0.28f,
            pan = 0f,
            reverbSend = 0.18f,
        )
    }

    private fun triggerRevealChime() {
        // Stereo beating stone/bronze chime (C6 1046.5 Hz + 1047.9 Hz) matching OneBox chime family
        allocVoice().init(
            kind = VOICE_CHIME,
            freq = 1046.5f,
            harmonic2 = 2.76f,
            harmonic3 = 5.38f,
            durationSec = 1.45f,
            decaySec = 0.42f,
            gain = 0.30f,
            pan = -0.16f,
            reverbSend = 0.56f,
        )
        allocVoice().init(
            kind = VOICE_CHIME,
            freq = 1047.9f,
            harmonic2 = 2.76f,
            harmonic3 = 5.38f,
            durationSec = 1.45f,
            decaySec = 0.42f,
            gain = 0.28f,
            pan = 0.16f,
            reverbSend = 0.56f,
        )
        // Warm major-third overtone (E6) delayed slightly for a graceful reveal bloom
        allocVoice().init(
            kind = VOICE_CHIME,
            freq = 1318.51f,
            harmonic2 = 2.04f,
            harmonic3 = 3.02f,
            durationSec = 1.10f,
            decaySec = 0.36f,
            gain = 0.17f,
            pan = 0.08f,
            reverbSend = 0.60f,
            delayFrames = (SAMPLE_RATE * 0.085f).toInt(),
        )
        // Soft sub-octave warm foundation (C3 + C4)
        allocVoice().init(
            kind = VOICE_SUB_WARM,
            freq = 261.63f,
            harmonic2 = 0.5f,
            harmonic3 = 1.5f,
            durationSec = 0.72f,
            decaySec = 0.22f,
            gain = 0.18f,
            pan = 0f,
            reverbSend = 0.30f,
        )
    }

    private fun allocVoice(): Voice {
        for (v in voices) {
            if (!v.active) return v
        }
        var best = voices[0]
        for (i in 1 until voices.size) {
            if (voices[i].remaining < best.remaining) best = voices[i]
        }
        return best
    }

    private fun resetReverbState() {
        for (i in 0 until 4) {
            combBufL[i].fill(0f)
            combBufR[i].fill(0f)
            combIdxL[i] = 0
            combIdxR[i] = 0
            combLpL[i] = 0f
            combLpR[i] = 0f
        }
    }

    private fun renderBlock(): Boolean {
        var anyActive = false
        for (f in 0 until BUFFER_FRAMES) {
            var dryL = 0f
            var dryR = 0f
            var wetInL = 0f
            var wetInR = 0f

            for (v in voices) {
                if (!v.active) continue
                anyActive = true
                if (v.delayFrames > 0) {
                    v.delayFrames--
                    continue
                }
                val s = v.nextSample()
                val sl = s * v.gainL
                val sr = s * v.gainR
                dryL += sl
                dryR += sr
                wetInL += sl * v.reverbSend
                wetInR += sr * v.reverbSend
            }

            var revL = 0f
            var revR = 0f
            for (k in 0 until 4) {
                val bL = combBufL[k]
                val iL = combIdxL[k]
                val outL = bL[iL]
                val lpL = outL * 0.72f + combLpL[k] * 0.28f
                combLpL[k] = lpL
                bL[iL] = wetInL + lpL * 0.70f
                combIdxL[k] = if (iL + 1 >= bL.size) 0 else iL + 1
                revL += outL

                val bR = combBufR[k]
                val iR = combIdxR[k]
                val outR = bR[iR]
                val lpR = outR * 0.72f + combLpR[k] * 0.28f
                combLpR[k] = lpR
                bR[iR] = wetInR + lpR * 0.70f
                combIdxR[k] = if (iR + 1 >= bR.size) 0 else iR + 1
                revR += outR
            }

            val mixL = dryL + revL * 0.14f
            val mixR = dryR + revR * 0.14f
            val outL = tanh(mixL.toDouble() * 1.15).toFloat() * 0.90f
            val outR = tanh(mixR.toDouble() * 1.15).toFloat() * 0.90f

            val idx = f shl 1
            pcmBuffer[idx] = (outL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            pcmBuffer[idx + 1] = (outR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return anyActive
    }

    private class Voice(private var noiseState: Int) {
        var active = false
        var kind = 0
        var delayFrames = 0
        var age = 0
        var totalFrames = 1
        var gain = 0f
        var gainL = 0.7f
        var gainR = 0.7f
        var reverbSend = 0.2f

        private var phase1 = 0.0
        private var phase2 = 0.0
        private var phase3 = 0.0
        private var inc1 = 0.0
        private var inc2 = 0.0
        private var inc3 = 0.0
        private var decay1 = 1f
        private var decay2 = 1f
        private var decay3 = 1f
        private var env1 = 1f
        private var env2 = 1f
        private var env3 = 1f
        private var bpLow = 0f
        private var bpBand = 0f
        private var bpFreq = 0.2f

        val remaining: Int get() = (totalFrames - age).coerceAtLeast(0)

        fun init(
            kind: Int,
            freq: Float,
            harmonic2: Float,
            harmonic3: Float,
            durationSec: Float,
            decaySec: Float,
            gain: Float,
            pan: Float,
            reverbSend: Float,
            delayFrames: Int = 0,
        ) {
            this.active = true
            this.kind = kind
            this.delayFrames = delayFrames
            this.age = 0
            this.totalFrames = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(64)
            this.gain = gain
            this.reverbSend = reverbSend

            val angle = (pan.coerceIn(-0.85f, 0.85f) + 1f) * (PI * 0.25)
            this.gainL = cos(angle).toFloat()
            this.gainR = sin(angle).toFloat()

            phase1 = 0.0
            phase2 = 0.0
            phase3 = 0.0
            inc1 = TWO_PI * freq / SAMPLE_RATE
            inc2 = TWO_PI * (freq * harmonic2) / SAMPLE_RATE
            inc3 = TWO_PI * (freq * harmonic3) / SAMPLE_RATE

            val d = decaySec.coerceAtLeast(0.002f)
            decay1 = exp(-1.0 / (d * SAMPLE_RATE)).toFloat()
            decay2 = exp(-1.0 / (d * 0.62 * SAMPLE_RATE)).toFloat()
            decay3 = exp(-1.0 / (d * 0.38 * SAMPLE_RATE)).toFloat()
            env1 = 1f
            env2 = 1f
            env3 = 1f
            bpLow = 0f
            bpBand = 0f
            bpFreq = (2.0 * sin(PI * freq.coerceIn(200f, 10000f) / SAMPLE_RATE)).toFloat().coerceAtMost(0.65f)
        }

        fun fadeOut() {
            if (!active) return
            totalFrames = (age + 480).coerceAtMost(totalFrames)
        }

        fun nextSample(): Float {
            if (age >= totalFrames) {
                active = false
                return 0f
            }
            val attack = if (age < 44) age / 44f else 1f
            val tailFade = if (totalFrames - age < 220) (totalFrames - age) / 220f else 1f

            val raw = when (kind) {
                VOICE_PEG_BODY -> {
                    val s = sin(phase1).toFloat() * env1 +
                        0.42f * sin(phase2).toFloat() * env2 +
                        0.18f * sin(phase3).toFloat() * env3
                    phase1 += inc1; phase2 += inc2; phase3 += inc3
                    s
                }
                VOICE_NOISE_CLICK -> {
                    var x = noiseState
                    x = x xor (x shl 13)
                    x = x xor (x ushr 17)
                    x = x xor (x shl 5)
                    noiseState = x
                    val white = x.toFloat() * 4.6566129e-10f
                    bpLow += bpFreq * bpBand
                    val high = white - bpLow - 0.55f * bpBand
                    bpBand += bpFreq * high
                    bpBand * env1
                }
                VOICE_CHIME -> {
                    val s = sin(phase1).toFloat() * env1 +
                        0.36f * sin(phase2).toFloat() * env2 +
                        0.16f * sin(phase3).toFloat() * env3
                    phase1 += inc1; phase2 += inc2; phase3 += inc3
                    s
                }
                else -> { // VOICE_SUB_WARM
                    val s = sin(phase1).toFloat() * env1 * 0.65f +
                        sin(phase2).toFloat() * env1 * 0.50f
                    phase1 += inc1; phase2 += inc2
                    s
                }
            }

            env1 *= decay1
            env2 *= decay2
            env3 *= decay3
            age++
            return raw * attack * tailFade * gain
        }
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val TWO_PI = PI * 2.0
        const val BUFFER_FRAMES = 256
        const val MAX_VOICES = 16
        const val CMD_CAPACITY = 128
        const val CMD_MASK = CMD_CAPACITY - 1
        const val IDLE_SLEEP_FRAMES = (SAMPLE_RATE * 1.5f).toInt()

        const val CMD_ALL_OFF = 0
        const val CMD_PEG_TICK = 1
        const val CMD_MANUAL_DETENT = 2
        const val CMD_HUB_PRESS = 3
        const val CMD_REVEAL = 4

        const val VOICE_PEG_BODY = 0
        const val VOICE_NOISE_CLICK = 1
        const val VOICE_CHIME = 2
        const val VOICE_SUB_WARM = 3
    }
}
