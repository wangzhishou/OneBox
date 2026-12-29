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

package com.wanbaohe.boardgame.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 棋类通用程序化音效类型：完全由本地 PCM 波形实时合成，零网络依赖、零外链资源。
 */
enum class BoardGameSoundCue {
    /** 云子/石子落木盘（五子棋） */
    STONE_MOVE,
    /** 实木棋子落盘（中国象棋 / 国际象棋） */
    WOOD_MOVE,
    /** 吃子双木撞击（中国象棋 / 国际象棋） */
    CAPTURE,
    /** 将军提示（铜磬双音） */
    CHECK,
    /** 胜负终局 / 绝杀（明朗五声上行和弦） */
    WIN,
    /** 和棋（平和收束双音） */
    DRAW,
}

/**
 * 零网络、零外部音频资源的棋类程序化音效合成与播放器。
 *
 * - 仅常驻按需生成的轻量 PCM [ShortArray]（全部 6 个 cue 合计 < 150 KB）；
 * - 静态 [AudioTrack]（`MODE_STATIC`）按需创建，连续空闲 [IDLE_RELEASE_MS] 后自动释放，
 *   不长期占用系统 AudioFlinger 混音轨；
 * - [play] / [stopAll] 均为非阻塞调用，防抖与轨生命周期全部串行在单后台线程中，零竞态。
 */
@Singleton
class BoardGameSoundSynthesizer @Inject constructor() {

    private val executor = ScheduledThreadPoolExecutor(1).apply {
        setKeepAliveTime(30L, TimeUnit.SECONDS)
        allowCoreThreadTimeOut(true)
        removeOnCancelPolicy = true
    }

    private val pcmCache = arrayOfNulls<ShortArray>(BoardGameSoundCue.entries.size)
    private val tracks = arrayOfNulls<AudioTrack>(BoardGameSoundCue.entries.size)
    private val lastPlayMs = LongArray(BoardGameSoundCue.entries.size)
    private val pendingPlays = AtomicInteger(0)
    private var idleReleaseTask: ScheduledFuture<*>? = null

    fun play(cue: BoardGameSoundCue) {
        if (pendingPlays.incrementAndGet() > MAX_PENDING) {
            pendingPlays.decrementAndGet()
            return
        }
        try {
            executor.execute {
                try {
                    playLocked(cue)
                } finally {
                    pendingPlays.decrementAndGet()
                }
            }
        } catch (_: RejectedExecutionException) {
            pendingPlays.decrementAndGet()
        }
    }

    fun stopAll() {
        try {
            executor.execute {
                tracks.forEach { track ->
                    try {
                        if (track != null && track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                            track.stop()
                        }
                    } catch (_: Throwable) {
                    }
                }
                scheduleIdleReleaseLocked()
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun playLocked(cue: BoardGameSoundCue) {
        val now = SystemClock.uptimeMillis()
        if (now - lastPlayMs[cue.ordinal] < MIN_GAP_MS) return
        lastPlayMs[cue.ordinal] = now

        val track = ensureTrackLocked(cue) ?: return
        try {
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            if (track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                track.stop()
            }
            track.reloadStaticData()
            track.setVolume(gainFor(cue))
            track.play()
        } catch (_: Throwable) {
        }
        scheduleIdleReleaseLocked()
    }

    private fun scheduleIdleReleaseLocked() {
        idleReleaseTask?.cancel(false)
        idleReleaseTask = try {
            executor.schedule(
                { releaseAllTracksLocked() },
                IDLE_RELEASE_MS,
                TimeUnit.MILLISECONDS,
            )
        } catch (_: RejectedExecutionException) {
            null
        }
    }

    private fun releaseAllTracksLocked() {
        idleReleaseTask = null
        tracks.indices.forEach { i ->
            val track = tracks[i] ?: return@forEach
            tracks[i] = null
            try {
                if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
            } catch (_: Throwable) {
            }
            try {
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun ensureTrackLocked(cue: BoardGameSoundCue): AudioTrack? {
        tracks[cue.ordinal]?.let { existing ->
            if (existing.state == AudioTrack.STATE_INITIALIZED) return existing
            try {
                existing.release()
            } catch (_: Throwable) {
            }
            tracks[cue.ordinal] = null
        }
        val pcm = pcmCache[cue.ordinal] ?: synthesize(cue).also { pcmCache[cue.ordinal] = it }
        val created = createStaticTrack(pcm)
        tracks[cue.ordinal] = created
        return created
    }

    private fun createStaticTrack(pcm: ShortArray): AudioTrack? {
        val track = runCatching {
            AudioTrack.Builder()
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
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return null

        val written = runCatching { track.write(pcm, 0, pcm.size) }.getOrDefault(-1)
        if (written != pcm.size || track.state != AudioTrack.STATE_INITIALIZED) {
            try {
                track.release()
            } catch (_: Throwable) {
            }
            return null
        }
        return track
    }

    private fun gainFor(cue: BoardGameSoundCue): Float = when (cue) {
        BoardGameSoundCue.STONE_MOVE -> 0.62f
        BoardGameSoundCue.WOOD_MOVE -> 0.65f
        BoardGameSoundCue.CAPTURE -> 0.72f
        BoardGameSoundCue.CHECK -> 0.56f
        BoardGameSoundCue.WIN -> 0.52f
        BoardGameSoundCue.DRAW -> 0.48f
    }

    private fun synthesize(cue: BoardGameSoundCue): ShortArray {
        val durationSec = when (cue) {
            BoardGameSoundCue.STONE_MOVE -> 0.085f
            BoardGameSoundCue.WOOD_MOVE -> 0.105f
            BoardGameSoundCue.CAPTURE -> 0.145f
            BoardGameSoundCue.CHECK -> 0.28f
            BoardGameSoundCue.WIN -> 0.44f
            BoardGameSoundCue.DRAW -> 0.34f
        }
        val count = (SAMPLE_RATE * durationSec).toInt()
        val out = FloatArray(count)
        when (cue) {
            BoardGameSoundCue.STONE_MOVE -> fillStoneMove(out)
            BoardGameSoundCue.WOOD_MOVE -> fillWoodMove(out)
            BoardGameSoundCue.CAPTURE -> fillCapture(out)
            BoardGameSoundCue.CHECK -> fillCheck(out)
            BoardGameSoundCue.WIN -> fillWin(out)
            BoardGameSoundCue.DRAW -> fillDraw(out)
        }
        // 末尾 10ms 淡出防爆音
        val fadeSamples = (SAMPLE_RATE * 0.010f).toInt().coerceAtMost(count)
        for (i in (count - fadeSamples) until count) {
            out[i] *= (count - i).toFloat() / fadeSamples
        }
        return ShortArray(count) { i ->
            (out[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    /** 云子/蛤石落本榧：干脆石击瞬态 + 中高频清亮泛音 + 温润木底共鸣 */
    private fun fillStoneMove(out: FloatArray) {
        val rng = Random(20260101L)
        var lp = 0f
        for (i in out.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            lp += 0.35f * (white - lp)
            val click = (white - lp) * 0.55 * exp(-t * 360.0)
            val body = sin(TWO_PI * 940.0 * t) * 0.42 * exp(-t * 82.0) +
                sin(TWO_PI * 2380.0 * t) * 0.28 * exp(-t * 145.0) +
                sin(TWO_PI * 305.0 * t) * 0.24 * exp(-t * 58.0)
            val attack = (i / (SAMPLE_RATE * 0.0008)).coerceIn(0.0, 1.0)
            out[i] = ((click + body) * attack).toFloat()
        }
    }

    /** 实木棋子落盘“笃”声：饱满木腔基频 + 柔和木击瞬态 */
    private fun fillWoodMove(out: FloatArray) {
        val rng = Random(20260102L)
        var lp = 0f
        for (i in out.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            lp += 0.22f * (white - lp)
            val knock = lp * 0.65 * exp(-t * 210.0)
            val wood = sin(TWO_PI * 245.0 * t) * 0.45 * exp(-t * 52.0) +
                sin(TWO_PI * 545.0 * t) * 0.36 * exp(-t * 78.0) +
                sin(TWO_PI * 1380.0 * t) * 0.16 * exp(-t * 135.0)
            val attack = (i / (SAMPLE_RATE * 0.0012)).coerceIn(0.0, 1.0)
            out[i] = ((knock + wood) * attack).toFloat()
        }
    }

    /** 吃子：两段紧贴的实木碰撞，更有分量 */
    private fun fillCapture(out: FloatArray) {
        val rng = Random(20260103L)
        val hit2 = (SAMPLE_RATE * 0.022f).toInt()
        var lp = 0f
        for (i in out.indices) {
            val t1 = i.toDouble() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            lp += 0.24f * (white - lp)
            val first = (
                lp * 0.55 * exp(-t1 * 230.0) +
                    sin(TWO_PI * 420.0 * t1) * 0.36 * exp(-t1 * 70.0) +
                    sin(TWO_PI * 1180.0 * t1) * 0.22 * exp(-t1 * 125.0)
                ) * (i / (SAMPLE_RATE * 0.001)).coerceIn(0.0, 1.0)
            val second = if (i >= hit2) {
                val t2 = (i - hit2).toDouble() / SAMPLE_RATE
                (
                    lp * 0.65 * exp(-t2 * 195.0) +
                        sin(TWO_PI * 195.0 * t2) * 0.48 * exp(-t2 * 44.0) +
                        sin(TWO_PI * 465.0 * t2) * 0.32 * exp(-t2 * 64.0) +
                        sin(TWO_PI * 1240.0 * t2) * 0.16 * exp(-t2 * 115.0)
                    ) * ((i - hit2) / (SAMPLE_RATE * 0.0012)).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            out[i] = (first * 0.68 + second * 0.82).toFloat()
        }
    }

    /** 将军：沉稳铜磬双音警示 */
    private fun fillCheck(out: FloatArray) {
        val step2 = (SAMPLE_RATE * 0.055f).toInt()
        for (i in out.indices) {
            val t1 = i.toDouble() / SAMPLE_RATE
            val bell1 = (
                sin(TWO_PI * 528.0 * t1) * 0.50 * exp(-t1 * 13.0) +
                    sin(TWO_PI * 1056.0 * t1) * 0.16 * exp(-t1 * 22.0) +
                    sin(TWO_PI * 1584.0 * t1) * 0.08 * exp(-t1 * 32.0)
                ) * (i / (SAMPLE_RATE * 0.003)).coerceIn(0.0, 1.0)
            val bell2 = if (i >= step2) {
                val t2 = (i - step2).toDouble() / SAMPLE_RATE
                (
                    sin(TWO_PI * 792.0 * t2) * 0.48 * exp(-t2 * 11.5) +
                        sin(TWO_PI * 1584.0 * t2) * 0.14 * exp(-t2 * 20.0)
                    ) * ((i - step2) / (SAMPLE_RATE * 0.003)).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            out[i] = (bell1 * 0.72 + bell2 * 0.72).toFloat()
        }
    }

    /** 终局/绝杀：明朗五声上行三音和弦 (C5 -> E5 -> G5) */
    private fun fillWin(out: FloatArray) {
        val notes = listOf(
            0 to 523.25,
            (SAMPLE_RATE * 0.075f).toInt() to 659.25,
            (SAMPLE_RATE * 0.155f).toInt() to 783.99,
        )
        for (i in out.indices) {
            var sum = 0.0
            for ((start, freq) in notes) {
                if (i < start) continue
                val t = (i - start).toDouble() / SAMPLE_RATE
                val attack = ((i - start) / (SAMPLE_RATE * 0.005)).coerceIn(0.0, 1.0)
                val tone = sin(TWO_PI * freq * t) * 0.42 * exp(-t * 8.5) +
                    sin(TWO_PI * freq * 2.0 * t) * 0.11 * exp(-t * 16.0)
                sum += tone * attack
            }
            out[i] = sum.toFloat()
        }
    }

    /** 和棋：平和下行双音收束 (D5 -> A4) */
    private fun fillDraw(out: FloatArray) {
        val notes = listOf(
            0 to 587.33,
            (SAMPLE_RATE * 0.095f).toInt() to 440.00,
        )
        for (i in out.indices) {
            var sum = 0.0
            for ((start, freq) in notes) {
                if (i < start) continue
                val t = (i - start).toDouble() / SAMPLE_RATE
                val attack = ((i - start) / (SAMPLE_RATE * 0.005)).coerceIn(0.0, 1.0)
                val tone = sin(TWO_PI * freq * t) * 0.44 * exp(-t * 9.5) +
                    sin(TWO_PI * freq * 2.0 * t) * 0.09 * exp(-t * 18.0)
                sum += tone * attack
            }
            out[i] = sum.toFloat()
        }
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val MIN_GAP_MS = 35L
        const val IDLE_RELEASE_MS = 45_000L
        const val MAX_PENDING = 8
        const val TWO_PI = 2.0 * PI
    }
}
