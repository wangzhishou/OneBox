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

package com.wanbaohe.blessingwall.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import com.wanbaohe.blessingwall.model.BlessingType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * 祈福墙纯代码物理声学合成引擎（0 音频文件、零网络延迟、16 复音 + 4 通道立体声混响）。
 *
 * 设计要点：
 * - 12 个祈福主题各有专属声学模型（木鱼双腔共振、青铜颂钵拍频、甘露水滴+白玉磬、古铜钱落盘、
 *   招财双铜铃、守护天使九和弦竖琴、丘比特暖弦风铃、四叶草露珠木琴、捕梦网气声风铃、
 *   琉璃釉瓷、许愿骨星尘八音盒、马蹄铁精铁轻叩）；
 * - 每次触发自动注入微小音高与力度人性化扰动，杜绝电子机械重复感；
 * - 支持触摸横坐标立体声声像（pan）、长按蓄力释放和弦、9/27/108 周期里程碑古磬余韵与可选极柔环境垫音；
 * - 无声 1.5s 后自动休眠释放 AudioTrack，退后台零耗电。
 */
internal class BlessingAcousticEngine {

    @Volatile
    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value && !released) {
                enqueue(CMD_ALL_OFF, 0, 0, 0f)
            }
        }

    @Volatile
    var ambientEnabled: Boolean = false
        set(value) {
            if (released) return
            field = value
            if (value && enabled && !paused) {
                ensureStarted()
            }
        }

    @Volatile
    private var ambientRootHz: Float = 146.83f // D3 default warm sanctuary drone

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

    // 无锁单消费者命令环形队列（容量 128）
    private val cmdKind = IntArray(CMD_CAPACITY)
    private val cmdType = IntArray(CMD_CAPACITY)
    private val cmdArg = IntArray(CMD_CAPACITY)
    private val cmdPan = FloatArray(CMD_CAPACITY)

    @Volatile
    private var cmdWrite = 0

    @Volatile
    private var cmdRead = 0

    // 预分配渲染状态（仅渲染线程访问，零每帧分配）
    private val voices = Array(MAX_VOICES) { idx ->
        Voice((0x9E3779B9.toInt() xor (idx * 2654435761.toInt())).let { if (it == 0) 1 else it })
    }
    private val pcmBuffer = ShortArray(BUFFER_FRAMES * 2)
    private var rngState: Int = 0x51A7BEEF.toInt()

    // 4 通道立体声 Freeverb 梳状混响（营造静室/古寺空间余韵）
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

    // 极柔环境垫音相位
    private val padPhaseL = DoubleArray(3)
    private val padPhaseR = DoubleArray(3)
    private var padGain = 0f
    private var padFrameCounter = 0L

    fun setThemeContext(type: BlessingType) {
        ambientRootHz = when (type) {
            BlessingType.WOODEN_FISH, BlessingType.INCENSE -> 146.83f // D3
            BlessingType.GUANYIN, BlessingType.HAMSA -> 164.81f       // E3
            BlessingType.WEALTH_GOD, BlessingType.LUCKY_CAT -> 130.81f // C3
            BlessingType.ANGEL, BlessingType.DREAMCATCHER -> 174.61f   // F3
            BlessingType.CUPID, BlessingType.CLOVER -> 196.00f         // G3
            BlessingType.WISHBONE, BlessingType.HORSESHOE -> 220.00f   // A3
        }
    }

    fun playTap(type: BlessingType, pan: Float = 0f, stepCount: Int = 0) {
        if (!enabled || released || paused) return
        enqueue(CMD_TAP, type.ordinal, stepCount, pan.coerceIn(-0.48f, 0.48f))
        ensureStarted()
    }

    fun playChannelRelease(type: BlessingType, pan: Float = 0f) {
        if (!enabled || released || paused) return
        enqueue(CMD_CHANNEL_RELEASE, type.ordinal, 0, pan.coerceIn(-0.48f, 0.48f))
        ensureStarted()
    }

    fun playMilestone(type: BlessingType, grand: Boolean) {
        if (!enabled || released || paused) return
        enqueue(CMD_MILESTONE, type.ordinal, if (grand) 2 else 1, 0f)
        ensureStarted()
    }

    fun playWishSeal() {
        if (!enabled || released || paused) return
        enqueue(CMD_WISH_SEAL, 0, 0, 0f)
        ensureStarted()
    }

    fun playSwitchSanctuary() {
        if (!enabled || released || paused) return
        enqueue(CMD_SWITCH, 0, 0, 0f)
        ensureStarted()
    }

    fun pause() {
        paused = true
        stopEngine()
    }

    fun resume() {
        if (released) return
        paused = false
        if (ambientEnabled && enabled) {
            ensureStarted()
        }
    }

    fun release() {
        if (released) return
        released = true
        enabled = false
        ambientEnabled = false
        stopEngine()
    }

    private fun enqueue(kind: Int, typeOrd: Int, arg: Int, pan: Float) {
        synchronized(commandLock) {
            val write = cmdWrite
            val next = (write + 1) and CMD_MASK
            if (next == cmdRead) return
            cmdKind[write] = kind
            cmdType[write] = typeOrd
            cmdArg[write] = arg
            cmdPan[write] = pan
            cmdWrite = next
        }
    }

    private fun ensureStarted() {
        synchronized(lifecycleLock) {
            if (released || paused) return
            if (running && audioThread?.isAlive == true) return
            running = true
            val gen = ++generation
            val thread = Thread({ renderLoop(gen) }, "BlessingAcoustic-$gen").apply {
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
            val track = activeTrack
            if (track != null) {
                runCatching {
                    track.pause()
                    track.flush()
                    track.stop()
                }
            }
        }
        if (threadToStop != null && threadToStop !== Thread.currentThread()) {
            runCatching { threadToStop.join(250L) }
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

                if (hasActiveVoice || (ambientEnabled && enabled) || padGain > 0.001f) {
                    idleFrames = 0
                } else {
                    idleFrames += BUFFER_FRAMES
                    if (idleFrames >= IDLE_SLEEP_FRAMES) break
                }
            }
        } catch (_: Throwable) {
            // AudioTrack 异常释放时静默退出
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
                    .setUsage(AudioAttributes.USAGE_GAME)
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
            val typeOrd = cmdType[idx]
            val arg = cmdArg[idx]
            val pan = cmdPan[idx]
            cmdRead = (idx + 1) and CMD_MASK

            val type = BlessingType.entries.getOrElse(typeOrd) { BlessingType.WOODEN_FISH }
            when (kind) {
                CMD_ALL_OFF -> {
                    for (v in voices) v.fadeOut()
                }
                CMD_TAP -> triggerThemeTap(type, pan, arg)
                CMD_CHANNEL_RELEASE -> triggerChannelRelease(type, pan)
                CMD_MILESTONE -> triggerMilestone(type, arg >= 2)
                CMD_WISH_SEAL -> triggerWishSeal()
                CMD_SWITCH -> triggerSwitchTick()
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

    private fun humanizePitch(): Float = 0.985f + nextRand01() * 0.030f
    private fun humanizeGain(): Float = 0.94f + nextRand01() * 0.12f

    private fun triggerThemeTap(type: BlessingType, pan: Float, step: Int) {
        val hp = humanizePitch()
        val hg = humanizeGain()
        when (type) {
            BlessingType.WOODEN_FISH -> {
                // 温润空腔木鱼：主木腔 415Hz + 二阶共振 1170Hz + 3ms 敲击瞬态
                allocVoice().init(
                    timbre = TIMBRE_WOODBLOCK,
                    freq = 415f * hp,
                    endFreq = 392f * hp,
                    harmonicRatio = 2.82f,
                    durationSec = 0.24f,
                    gain = 0.62f * hg,
                    pan = pan,
                    reverbSend = 0.34f,
                )
            }

            BlessingType.INCENSE -> {
                // 极柔微燃气声 + 青铜颂钵温润共鸣
                allocVoice().init(
                    timbre = TIMBRE_BREATH,
                    freq = 1200f,
                    endFreq = 650f,
                    harmonicRatio = 1f,
                    durationSec = 0.14f,
                    gain = 0.16f * hg,
                    pan = pan,
                    reverbSend = 0.35f,
                )
                val root = PENTATONIC_D[step.mod(5)] * 0.5f * hp
                allocVoice().init(
                    timbre = TIMBRE_SINGING_BOWL,
                    freq = root.coerceIn(220f, 392f),
                    endFreq = 0f,
                    harmonicRatio = 2.756f,
                    durationSec = 1.65f,
                    gain = 0.34f * hg,
                    pan = pan,
                    reverbSend = 0.68f,
                )
            }

            BlessingType.GUANYIN -> {
                // 净瓶甘露水滴 + 空灵白玉磬
                allocVoice().init(
                    timbre = TIMBRE_DROPLET,
                    freq = 760f * hp,
                    endFreq = 1520f * hp,
                    harmonicRatio = 1f,
                    durationSec = 0.075f,
                    gain = 0.26f * hg,
                    pan = pan,
                    reverbSend = 0.45f,
                )
                val note = PENTATONIC_D[(step + 2).mod(6)] * hp
                allocVoice().init(
                    timbre = TIMBRE_JADE_BELL,
                    freq = note,
                    endFreq = 0f,
                    harmonicRatio = 2.0f,
                    durationSec = 1.15f,
                    gain = 0.30f * hg,
                    pan = pan,
                    reverbSend = 0.62f,
                )
            }

            BlessingType.WEALTH_GOD -> {
                // 古铜钱清脆落盘 2 连弹 + 暖金微鸣
                allocVoice().init(
                    timbre = TIMBRE_COIN,
                    freq = 2420f * hp,
                    endFreq = 0f,
                    harmonicRatio = 1.58f,
                    durationSec = 0.36f,
                    gain = 0.30f * hg,
                    pan = (pan - 0.08f).coerceIn(-0.5f, 0.5f),
                    reverbSend = 0.42f,
                )
                allocVoice().init(
                    timbre = TIMBRE_COIN,
                    freq = 3180f * humanizePitch(),
                    endFreq = 0f,
                    harmonicRatio = 1.63f,
                    durationSec = 0.42f,
                    gain = 0.22f * hg,
                    pan = (pan + 0.10f).coerceIn(-0.5f, 0.5f),
                    reverbSend = 0.46f,
                    delayFrames = (SAMPLE_RATE * 0.022f).toInt(),
                )
            }

            BlessingType.LUCKY_CAT -> {
                // 招财双铜铃清脆摇摆
                allocVoice().init(
                    timbre = TIMBRE_JINGLE,
                    freq = 2880f * hp,
                    endFreq = 0f,
                    harmonicRatio = 1.012f,
                    durationSec = 0.46f,
                    gain = 0.26f * hg,
                    pan = pan,
                    reverbSend = 0.45f,
                )
                allocVoice().init(
                    timbre = TIMBRE_MARIMBA,
                    freq = PENTATONIC_C[step.mod(5)] * hp,
                    endFreq = 0f,
                    harmonicRatio = 4.0f,
                    durationSec = 0.32f,
                    gain = 0.24f * hg,
                    pan = pan,
                    reverbSend = 0.34f,
                )
            }

            BlessingType.ANGEL -> {
                // 守护天使竖琴九和弦轻拨
                val note = ANGEL_HARP_NOTES[step.mod(ANGEL_HARP_NOTES.size)] * hp
                allocVoice().init(
                    timbre = TIMBRE_HARP,
                    freq = note,
                    endFreq = 0f,
                    harmonicRatio = 2.0f,
                    durationSec = 1.25f,
                    gain = 0.32f * hg,
                    pan = pan,
                    reverbSend = 0.66f,
                )
            }

            BlessingType.CUPID -> {
                // 暖弓弦微震 + 水晶风铃甜美五度
                val note = CUPID_NOTES[step.mod(CUPID_NOTES.size)] * hp
                allocVoice().init(
                    timbre = TIMBRE_HARP,
                    freq = note * 0.5f,
                    endFreq = note * 0.506f,
                    harmonicRatio = 2.0f,
                    durationSec = 0.45f,
                    gain = 0.26f * hg,
                    pan = pan,
                    reverbSend = 0.40f,
                )
                allocVoice().init(
                    timbre = TIMBRE_JADE_BELL,
                    freq = note * 1.5f,
                    endFreq = 0f,
                    harmonicRatio = 2.0f,
                    durationSec = 0.85f,
                    gain = 0.22f * hg,
                    pan = (pan + 0.12f).coerceIn(-0.5f, 0.5f),
                    reverbSend = 0.58f,
                    delayFrames = (SAMPLE_RATE * 0.025f).toInt(),
                )
            }

            BlessingType.CLOVER -> {
                // 清晨露珠木琴
                val note = PENTATONIC_C[step.mod(6)] * hp
                allocVoice().init(
                    timbre = TIMBRE_MARIMBA,
                    freq = note,
                    endFreq = 0f,
                    harmonicRatio = 4.0f,
                    durationSec = 0.48f,
                    gain = 0.40f * hg,
                    pan = pan,
                    reverbSend = 0.44f,
                )
            }

            BlessingType.DREAMCATCHER -> {
                // 羽毛气流 + 玻璃风铃 2 音微摇
                allocVoice().init(
                    timbre = TIMBRE_BREATH,
                    freq = 1800f,
                    endFreq = 1100f,
                    harmonicRatio = 1f,
                    durationSec = 0.11f,
                    gain = 0.12f * hg,
                    pan = pan,
                    reverbSend = 0.40f,
                )
                val base = DREAM_CHIME_NOTES[step.mod(DREAM_CHIME_NOTES.size)] * hp
                allocVoice().init(
                    timbre = TIMBRE_JADE_BELL,
                    freq = base,
                    endFreq = 0f,
                    harmonicRatio = 2.756f,
                    durationSec = 1.05f,
                    gain = 0.24f * hg,
                    pan = (pan - 0.14f).coerceIn(-0.5f, 0.5f),
                    reverbSend = 0.65f,
                )
                allocVoice().init(
                    timbre = TIMBRE_JADE_BELL,
                    freq = base * 1.25f,
                    endFreq = 0f,
                    harmonicRatio = 2.756f,
                    durationSec = 0.92f,
                    gain = 0.18f * hg,
                    pan = (pan + 0.16f).coerceIn(-0.5f, 0.5f),
                    reverbSend = 0.65f,
                    delayFrames = (SAMPLE_RATE * 0.055f).toInt(),
                )
            }

            BlessingType.HAMSA -> {
                // 琉璃釉瓷清澈共鸣
                val note = PENTATONIC_D[step.mod(5)] * hp
                allocVoice().init(
                    timbre = TIMBRE_CERAMIC,
                    freq = note,
                    endFreq = 0f,
                    harmonicRatio = 2.756f,
                    durationSec = 0.68f,
                    gain = 0.36f * hg,
                    pan = pan,
                    reverbSend = 0.52f,
                )
            }

            BlessingType.WISHBONE -> {
                // 轻脆木骨轻叩 + 星尘八音盒
                allocVoice().init(
                    timbre = TIMBRE_WOODBLOCK,
                    freq = 640f * hp,
                    endFreq = 590f * hp,
                    harmonicRatio = 2.6f,
                    durationSec = 0.12f,
                    gain = 0.24f * hg,
                    pan = pan,
                    reverbSend = 0.28f,
                )
                val note = ANGEL_HARP_NOTES[step.mod(ANGEL_HARP_NOTES.size)] * 1.5f * hp
                allocVoice().init(
                    timbre = TIMBRE_JADE_BELL,
                    freq = note.coerceAtMost(2400f),
                    endFreq = 0f,
                    harmonicRatio = 2.0f,
                    durationSec = 0.85f,
                    gain = 0.24f * hg,
                    pan = pan,
                    reverbSend = 0.58f,
                    delayFrames = (SAMPLE_RATE * 0.018f).toInt(),
                )
            }

            BlessingType.HORSESHOE -> {
                // 精铁清亮轻叩
                val note = 1480f * hp
                allocVoice().init(
                    timbre = TIMBRE_COIN,
                    freq = note,
                    endFreq = 0f,
                    harmonicRatio = 2.12f,
                    durationSec = 0.52f,
                    gain = 0.32f * hg,
                    pan = pan,
                    reverbSend = 0.48f,
                )
            }
        }
    }

    private fun triggerChannelRelease(type: BlessingType, pan: Float) {
        val isEastern = type == BlessingType.WOODEN_FISH ||
            type == BlessingType.WEALTH_GOD ||
            type == BlessingType.GUANYIN ||
            type == BlessingType.INCENSE ||
            type == BlessingType.LUCKY_CAT
        val notes = if (isEastern) {
            floatArrayOf(293.66f, 440.00f, 587.33f, 880.00f)
        } else {
            floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f)
        }
        val timbre = if (isEastern) TIMBRE_SINGING_BOWL else TIMBRE_HARP
        notes.forEachIndexed { idx, hz ->
            allocVoice().init(
                timbre = timbre,
                freq = hz,
                endFreq = 0f,
                harmonicRatio = if (isEastern) 2.756f else 2.0f,
                durationSec = 1.9f - idx * 0.15f,
                gain = 0.24f - idx * 0.025f,
                pan = (pan + (idx - 1.5f) * 0.14f).coerceIn(-0.55f, 0.55f),
                reverbSend = 0.72f,
                delayFrames = (SAMPLE_RATE * idx * 0.065f).toInt(),
            )
        }
    }

    private fun triggerMilestone(type: BlessingType, grand: Boolean) {
        if (grand) {
            // 108 击 / 大圆满：深沉古寺铜磬 / 圣殿钟鸣
            allocVoice().init(
                timbre = TIMBRE_SINGING_BOWL,
                freq = if (type == BlessingType.WOODEN_FISH) 220.0f else 261.63f,
                endFreq = 0f,
                harmonicRatio = 2.756f,
                durationSec = 3.1f,
                gain = 0.42f,
                pan = 0f,
                reverbSend = 0.80f,
            )
            allocVoice().init(
                timbre = TIMBRE_JADE_BELL,
                freq = if (type == BlessingType.WOODEN_FISH) 440.0f else 523.25f,
                endFreq = 0f,
                harmonicRatio = 2.0f,
                durationSec = 2.4f,
                gain = 0.22f,
                pan = 0.18f,
                reverbSend = 0.75f,
                delayFrames = (SAMPLE_RATE * 0.09f).toInt(),
            )
        } else {
            // 9 / 27 击小圆满：清越泛音微鸣
            allocVoice().init(
                timbre = TIMBRE_JADE_BELL,
                freq = 880.0f,
                endFreq = 0f,
                harmonicRatio = 2.0f,
                durationSec = 1.35f,
                gain = 0.22f,
                pan = 0f,
                reverbSend = 0.66f,
            )
        }
    }

    private fun triggerWishSeal() {
        // 温润玉印落笺：低沉石印 + 澄澈玉磬
        allocVoice().init(
            timbre = TIMBRE_WOODBLOCK,
            freq = 165f,
            endFreq = 138f,
            harmonicRatio = 2.2f,
            durationSec = 0.16f,
            gain = 0.34f,
            pan = 0f,
            reverbSend = 0.32f,
        )
        allocVoice().init(
            timbre = TIMBRE_JADE_BELL,
            freq = 587.33f,
            endFreq = 0f,
            harmonicRatio = 2.0f,
            durationSec = 1.25f,
            gain = 0.26f,
            pan = 0f,
            reverbSend = 0.64f,
            delayFrames = (SAMPLE_RATE * 0.04f).toInt(),
        )
    }

    private fun triggerSwitchTick() {
        allocVoice().init(
            timbre = TIMBRE_CERAMIC,
            freq = 720f * humanizePitch(),
            endFreq = 0f,
            harmonicRatio = 2.756f,
            durationSec = 0.14f,
            gain = 0.12f,
            pan = 0f,
            reverbSend = 0.30f,
        )
    }

    private fun allocVoice(): Voice {
        for (v in voices) {
            if (!v.active) return v
        }
        // 窃取剩余生命最短的声部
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
        val targetPadGain = if (ambientEnabled && enabled) 0.042f else 0f
        val rootHz = ambientRootHz.toDouble()
        val padStep0 = TWO_PI * rootHz / SAMPLE_RATE
        val padStep1 = TWO_PI * (rootHz * 1.4983) / SAMPLE_RATE // pure fifth
        val padStep2 = TWO_PI * (rootHz * 2.002) / SAMPLE_RATE  // subtle detuned octave

        for (f in 0 until BUFFER_FRAMES) {
            var dryL = 0f
            var dryR = 0f
            var wetInL = 0f
            var wetInR = 0f

            for (i in voices.indices) {
                val v = voices[i]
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

            // 极柔静室环境垫音（可选）
            padGain += (targetPadGain - padGain) * 0.00035f
            if (padGain > 0.0002f) {
                val lfo = 0.78f + 0.22f * sin(padFrameCounter * 0.000018).toFloat()
                val pL = (sin(padPhaseL[0]) * 0.55 + sin(padPhaseL[1]) * 0.30 + sin(padPhaseL[2]) * 0.15).toFloat()
                val pR = (sin(padPhaseR[0]) * 0.55 + sin(padPhaseR[1]) * 0.30 + sin(padPhaseR[2]) * 0.15).toFloat()
                dryL += pL * padGain * lfo
                dryR += pR * padGain * lfo
                padPhaseL[0] = wrapTwoPi(padPhaseL[0] + padStep0)
                padPhaseL[1] = wrapTwoPi(padPhaseL[1] + padStep1)
                padPhaseL[2] = wrapTwoPi(padPhaseL[2] + padStep2)
                padPhaseR[0] = wrapTwoPi(padPhaseR[0] + padStep0 * 1.0018)
                padPhaseR[1] = wrapTwoPi(padPhaseR[1] + padStep1 * 0.9985)
                padPhaseR[2] = wrapTwoPi(padPhaseR[2] + padStep2 * 1.0022)
                padFrameCounter++
            }

            // 4 通道立体声 Freeverb 梳状混响
            var revL = 0f
            var revR = 0f
            for (c in 0 until 4) {
                val bufL = combBufL[c]
                val idxL = combIdxL[c]
                val outL = bufL[idxL]
                combLpL[c] = outL * 0.72f + combLpL[c] * 0.28f
                bufL[idxL] = wetInL + combLpL[c] * REVERB_FEEDBACK
                combIdxL[c] = if (idxL + 1 >= bufL.size) 0 else idxL + 1
                revL += outL

                val bufR = combBufR[c]
                val idxR = combIdxR[c]
                val outR = bufR[idxR]
                combLpR[c] = outR * 0.72f + combLpR[c] * 0.28f
                bufR[idxR] = wetInR + combLpR[c] * REVERB_FEEDBACK
                combIdxR[c] = if (idxR + 1 >= bufR.size) 0 else idxR + 1
                revR += outR
            }

            val mixL = tanh((dryL + revL * 0.16f).toDouble()).toFloat()
            val mixR = tanh((dryR + revR * 0.16f).toDouble()).toFloat()
            pcmBuffer[f * 2] = (mixL * 32000f).toInt().coerceIn(-32767, 32767).toShort()
            pcmBuffer[f * 2 + 1] = (mixR * 32000f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return anyActive
    }

    private class Voice(private var noiseSeed: Int) {
        var active = false
        var remaining = 0
        var total = 1
        var delayFrames = 0
        var timbre = TIMBRE_WOODBLOCK
        var startFreq = 440f
        var endFreq = 0f
        var harmonicRatio = 2f
        var gain = 0f
        var gainL = 1f
        var gainR = 1f
        var reverbSend = 0.4f
        private var phase = 0.0
        private var phase2 = 0.0
        private var lpNoise = 0f

        fun init(
            timbre: Int,
            freq: Float,
            endFreq: Float,
            harmonicRatio: Float,
            durationSec: Float,
            gain: Float,
            pan: Float,
            reverbSend: Float,
            delayFrames: Int = 0,
        ) {
            this.timbre = timbre
            this.startFreq = freq.coerceIn(60f, 9000f)
            this.endFreq = endFreq
            this.harmonicRatio = harmonicRatio
            this.total = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(64)
            this.remaining = this.total
            this.delayFrames = delayFrames.coerceAtLeast(0)
            this.gain = gain.coerceIn(0f, 0.9f)
            val panAngle = ((pan.coerceIn(-1f, 1f) * 0.5f + 0.5f) * (PI * 0.5)).toFloat()
            this.gainL = cos(panAngle)
            this.gainR = sin(panAngle)
            this.reverbSend = reverbSend.coerceIn(0f, 0.95f)
            this.phase = 0.0
            this.phase2 = 0.0
            this.lpNoise = 0f
            this.active = true
        }

        fun fadeOut() {
            val fadeFrames = (SAMPLE_RATE * 0.03f).toInt()
            if (remaining > fadeFrames) remaining = fadeFrames
        }

        private fun nextWhiteNoise(): Float {
            var x = noiseSeed
            x = x xor (x shl 13)
            x = x xor (x ushr 17)
            x = x xor (x shl 5)
            noiseSeed = x
            return x * (1f / 2147483648f)
        }

        fun nextSample(): Float {
            if (remaining <= 0) {
                active = false
                return 0f
            }
            val progress = 1f - remaining.toFloat() / total.toFloat()
            val freq = if (endFreq > 0f) {
                startFreq + (endFreq - startFreq) * progress * progress
            } else {
                startFreq
            }
            val step = TWO_PI * freq / SAMPLE_RATE
            val tailFade = (remaining.toFloat() / (SAMPLE_RATE * 0.025f)).coerceIn(0f, 1f)

            val raw = when (timbre) {
                TIMBRE_WOODBLOCK -> {
                    // 木鱼：极短木槌敲击瞬态 + 双空腔共振（主频 + 2.82x 二阶模）
                    val attack = (progress * 180f).coerceIn(0f, 1f)
                    val decay1 = exp(-progress * 9.5f)
                    val decay2 = exp(-progress * 18.0f)
                    val clickEnv = exp(-progress * 55.0f)
                    val n = nextWhiteNoise()
                    lpNoise += (n - lpNoise) * 0.24f
                    val body = sin(phase).toFloat() * 0.78f * decay1 +
                        sin(phase * harmonicRatio).toFloat() * 0.34f * decay2 +
                        lpNoise * 0.42f * clickEnv
                    body * attack * tailFade
                }

                TIMBRE_SINGING_BOWL -> {
                    // 青铜颂钵：慢起音 + 2.2Hz 呼吸拍频调制 + 2.756x 金属泛音
                    val attack = (progress * 28f).coerceIn(0f, 1f)
                    val decay = exp(-progress * 3.1f)
                    val shimmer = exp(-progress * 5.8f)
                    val beat = 0.86f + 0.14f * sin(phase2).toFloat()
                    phase2 = wrapTwoPi(phase2 + TWO_PI * 2.2 / SAMPLE_RATE)
                    val s = sin(phase).toFloat() * 0.72f * beat +
                        sin(phase * harmonicRatio).toFloat() * 0.24f * shimmer +
                        sin(phase * 5.404).toFloat() * 0.07f * exp(-progress * 10f)
                    s * attack * decay * tailFade
                }

                TIMBRE_JADE_BELL -> {
                    // 空灵白玉磬/风铃：清透基频 + 轻盈高次泛音
                    val attack = (progress * 110f).coerceIn(0f, 1f)
                    val decay = exp(-progress * 4.4f)
                    val shimmer = exp(-progress * 9.2f)
                    val s = sin(phase).toFloat() * 0.76f +
                        sin(phase * harmonicRatio).toFloat() * 0.20f * shimmer +
                        sin(phase * 3.01).toFloat() * 0.08f * shimmer
                    s * attack * decay * tailFade
                }

                TIMBRE_DROPLET -> {
                    // 净瓶甘露水滴：纯净抛物线上滑正弦
                    val attack = (progress * 32f).coerceIn(0f, 1f)
                    val decay = exp(-progress * 6.0f)
                    sin(phase).toFloat() * attack * decay * tailFade
                }

                TIMBRE_COIN -> {
                    // 古铜钱/精铁轻叩：高 Q 非谐金属双模 + 极脆触击
                    val attack = (progress * 240f).coerceIn(0f, 1f)
                    val decay = exp(-progress * 7.8f)
                    val s = sin(phase).toFloat() * 0.56f +
                        sin(phase * harmonicRatio).toFloat() * 0.34f * exp(-progress * 9.5f) +
                        sin(phase * 2.41).toFloat() * 0.16f * exp(-progress * 14f)
                    s * attack * decay * tailFade
                }

                TIMBRE_JINGLE -> {
                    // 招财双铜铃微颤拍频
                    val attack = (progress * 160f).coerceIn(0f, 1f)
                    val decay = exp(-progress * 6.5f)
                    val s = (sin(phase).toFloat() + sin(phase * harmonicRatio).toFloat()) * 0.45f +
                        sin(phase * 2.02).toFloat() * 0.14f * exp(-progress * 11f)
                    s * attack * decay * tailFade
                }

                TIMBRE_HARP -> {
                    // 温润竖琴拨弦：基频 + 递减谐波模拟拨弦亮度收暗
                    val attack = (progress * 130f).coerceIn(0f, 1f)
                    val decay = exp(-progress * 4.0f)
                    val s = sin(phase).toFloat() * 0.68f +
                        sin(phase * 2.0).toFloat() * 0.24f * exp(-progress * 6.5f) +
                        sin(phase * 3.0).toFloat() * 0.11f * exp(-progress * 11.0f)
                    s * attack * decay * tailFade
                }

                TIMBRE_MARIMBA -> {
                    // 清晨露珠木琴：饱满基频 + 极短 4x 敲击泛音
                    val attack = (progress * 120f).coerceIn(0f, 1f)
                    val decay = exp(-progress * 4.8f)
                    val strike = exp(-progress * 24.0f)
                    val s = sin(phase).toFloat() * 0.78f +
                        sin(phase * 2.0).toFloat() * 0.14f * exp(-progress * 9f) +
                        sin(phase * harmonicRatio).toFloat() * 0.24f * strike
                    s * attack * decay * tailFade
                }

                TIMBRE_CERAMIC -> {
                    // 琉璃釉瓷触击
                    val attack = (progress * 190f).coerceIn(0f, 1f)
                    val decay = exp(-progress * 7.2f)
                    val n = nextWhiteNoise()
                    lpNoise += (n - lpNoise) * 0.28f
                    val s = sin(phase).toFloat() * 0.64f +
                        sin(phase * harmonicRatio).toFloat() * 0.26f * exp(-progress * 13f) +
                        lpNoise * 0.22f * exp(-progress * 32f)
                    s * attack * decay * tailFade
                }

                TIMBRE_BREATH -> {
                    // 柔和气流/微燃香火噪声
                    val env = sin(progress * PI).toFloat()
                    val n = nextWhiteNoise()
                    lpNoise += (n - lpNoise) * 0.14f
                    lpNoise * env * tailFade
                }

                else -> sin(phase).toFloat() * exp(-progress * 5f) * tailFade
            }

            phase = wrapTwoPi(phase + step)
            remaining--
            if (remaining <= 0) active = false
            return raw * gain
        }
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val BUFFER_FRAMES = 512
        const val MAX_VOICES = 16
        const val CMD_CAPACITY = 128
        const val CMD_MASK = CMD_CAPACITY - 1
        const val IDLE_SLEEP_FRAMES = SAMPLE_RATE * 2
        const val REVERB_FEEDBACK = 0.76f
        const val TWO_PI = 2.0 * PI

        const val CMD_ALL_OFF = 0
        const val CMD_TAP = 1
        const val CMD_CHANNEL_RELEASE = 2
        const val CMD_MILESTONE = 3
        const val CMD_WISH_SEAL = 4
        const val CMD_SWITCH = 5

        const val TIMBRE_WOODBLOCK = 0
        const val TIMBRE_SINGING_BOWL = 1
        const val TIMBRE_JADE_BELL = 2
        const val TIMBRE_DROPLET = 3
        const val TIMBRE_COIN = 4
        const val TIMBRE_JINGLE = 5
        const val TIMBRE_HARP = 6
        const val TIMBRE_MARIMBA = 7
        const val TIMBRE_CERAMIC = 8
        const val TIMBRE_BREATH = 9

        // 五声音阶 D 大调（东方雅韵）
        val PENTATONIC_D = floatArrayOf(587.33f, 659.25f, 739.99f, 880.00f, 987.77f, 1174.66f)
        // 五声音阶 C 大调（清新明朗）
        val PENTATONIC_C = floatArrayOf(523.25f, 587.33f, 659.25f, 783.99f, 880.00f, 1046.50f)
        // 守护天使大九和弦竖琴音列
        val ANGEL_HARP_NOTES = floatArrayOf(523.25f, 659.25f, 783.99f, 987.77f, 1174.66f, 1318.51f)
        // 丘比特甜美水晶音列
        val CUPID_NOTES = floatArrayOf(587.33f, 739.99f, 880.00f, 1108.73f, 1174.66f)
        // 捕梦网星夜风铃音列
        val DREAM_CHIME_NOTES = floatArrayOf(698.46f, 880.00f, 1046.50f, 1318.51f, 1396.91f)

        fun wrapTwoPi(p: Double): Double = if (p >= TWO_PI) p - TWO_PI * kotlin.math.floor(p / TWO_PI) else p
    }
}
