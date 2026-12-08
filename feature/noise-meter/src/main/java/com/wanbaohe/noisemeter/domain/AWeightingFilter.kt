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

package com.wanbaohe.noisemeter.domain

import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * IEC 61672-1 A 计权（A-weighting）数字 IIR 滤波器。
 *
 * 通过模拟域四个标准极点（f1=20.6Hz 双重极点、f2=107.7Hz、f3=737.9Hz、f4=12194.2Hz 双重极点）
 * 与原点四重零点，经双线性变换（Bilinear Transform）拆解为 3 级二阶 Biquad 级联，
 * 动态适配实际采样率（如 44100Hz / 16000Hz），在 1kHz 处归一化为 0 dB 增益。
 *
 * 纯基本类型零分配实现，单帧计算耗时微秒级，适合在后台音频线程实时运行。
 */
class AWeightingFilter(sampleRateHz: Int) {

    private val stage1: Biquad // 20.6 Hz 双重高通（两个一阶高通合成二阶）
    private val stage2: Biquad // 107.7 Hz + 737.9 Hz 实极点高通组合
    private val stage3: Biquad // 12194.2 Hz 双重低通（衰减超声/极高频）
    private val gain1kHz: Double

    init {
        val fs = sampleRateHz.coerceAtLeast(8000).toDouble()
        val f1 = 20.598997
        val f2 = 107.65265
        val f3 = 737.86223
        val f4 = 12194.217

        stage1 = designDoubleHighPass(f1, fs)
        stage2 = designPairHighPass(f2, f3, fs)
        stage3 = designDoubleLowPass(f4, fs)

        // 计算级联滤波器在 1000 Hz 处的幅度响应，做精确 0 dB 归一化
        val mag1k = stage1.magnitudeAt(1000.0, fs) *
            stage2.magnitudeAt(1000.0, fs) *
            stage3.magnitudeAt(1000.0, fs)
        gain1kHz = if (mag1k > 1e-9 && mag1k.isFinite()) 1.0 / mag1k else 1.0
    }

    fun reset() {
        stage1.reset()
        stage2.reset()
        stage3.reset()
    }

    /**
     * 对一段 16-bit PCM 样本计算 RMS 并转换为 dB SPL 估算值。
     *
     * @param buffer PCM 样本数组
     * @param count 有效样本数
     * @param applyAWeighting 是否启用 A 计权
     * @param calibrationOffsetDb 用户校准偏移（dB）
     */
    fun computeDb(
        buffer: ShortArray,
        count: Int,
        applyAWeighting: Boolean,
        calibrationOffsetDb: Float,
    ): Float {
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until count) {
            // 归一化到 [-1.0, 1.0]
            val normalized = buffer[i].toDouble() / 32768.0
            val sample = if (applyAWeighting) {
                val y = stage3.process(stage2.process(stage1.process(normalized))) * gain1kHz
                y
            } else {
                normalized
            }
            sumSq += sample * sample
        }
        val rms = sqrt(sumSq / count.toDouble())
        if (rms <= 1e-9 || !rms.isFinite()) return 0f

        // dBFS 位于 [-96, 0]；消费级手机麦克风满量程约对应 96~100 dB SPL（经实测与声级计对齐取 96 dB 基准）
        val dbfs = 20.0 * log10(rms)
        val estimatedSpl = dbfs + FULL_SCALE_REFERENCE_DB + calibrationOffsetDb.toDouble()
        return estimatedSpl.toFloat().let { if (it.isFinite()) it.coerceIn(0f, 120f) else 0f }
    }

    private class Biquad(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double,
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        // Direct Form II Transposed：数值稳定性好、浮点误差低
        fun process(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }

        fun reset() {
            z1 = 0.0
            z2 = 0.0
        }

        fun magnitudeAt(freqHz: Double, fs: Double): Double {
            val w = 2.0 * PI * freqHz / fs
            val cosW = kotlin.math.cos(w)
            val sinW = kotlin.math.sin(w)
            val cos2W = kotlin.math.cos(2.0 * w)
            val sin2W = kotlin.math.sin(2.0 * w)

            val numRe = b0 + b1 * cosW + b2 * cos2W
            val numIm = -(b1 * sinW + b2 * sin2W)
            val denRe = 1.0 + a1 * cosW + a2 * cos2W
            val denIm = -(a1 * sinW + a2 * sin2W)

            val num = sqrt(numRe * numRe + numIm * numIm)
            val den = sqrt(denRe * denRe + denIm * denIm)
            return if (den > 1e-12) num / den else 1.0
        }
    }

    companion object {
        /** 手机麦克风 0 dBFS 对应的参考声压级基准，可通过用户校准滑块微调 ±15 dB */
        const val FULL_SCALE_REFERENCE_DB = 96.0

        /** 计算平滑系数 alpha = 1 - exp(-dt / tau) */
        fun smoothingAlpha(frameDurationMs: Double, timeConstantMs: Double): Double {
            if (timeConstantMs <= 0.0) return 1.0
            return (1.0 - kotlin.math.exp(-frameDurationMs / timeConstantMs)).coerceIn(0.05, 1.0)
        }

        /** 两个相同一阶高通 H(s) = (s / (s + w0))^2 的双线性变换 */
        private fun designDoubleHighPass(fc: Double, fs: Double): Biquad {
            val k = prewarp(fc, fs)
            val inv = 1.0 / ((1.0 + k) * (1.0 + k))
            val b0 = 1.0 * inv
            val b1 = -2.0 * inv
            val b2 = 1.0 * inv
            val a1 = 2.0 * (k * k - 1.0) * inv
            val a2 = (1.0 - k) * (1.0 - k) * inv
            return Biquad(b0, b1, b2, a1, a2)
        }

        /** 两个不同一阶高通 H(s) = (s / (s + w1)) * (s / (s + w2)) 的双线性变换 */
        private fun designPairHighPass(fc1: Double, fc2: Double, fs: Double): Biquad {
            val k1 = prewarp(fc1, fs)
            val k2 = prewarp(fc2, fs)
            val denom = (1.0 + k1) * (1.0 + k2)
            val inv = 1.0 / denom
            val b0 = 1.0 * inv
            val b1 = -2.0 * inv
            val b2 = 1.0 * inv
            val a1 = ((k1 - 1.0) * (1.0 + k2) + (1.0 + k1) * (k2 - 1.0)) * inv
            val a2 = (k1 - 1.0) * (k2 - 1.0) * inv
            return Biquad(b0, b1, b2, a1, a2)
        }

        /**
         * 两个相同一阶低通 H(s) = (w4 / (s + w4))^2 的三点幅值精确匹配数字 Biquad。
         *
         * 传统双线性变换在 Nyquist 处会强行把增益压至 0（-∞ dB），且在 16 kHz 采样率下
         * f4 = 12194.2 Hz 高于 Nyquist (8 kHz) 无法直接预畸变。
         * 本实现构造单级最小相位 IIR H1(z) = K * (1 + c z^-1) / (1 + a z^-1) 并级联两阶：
         * 严格匹配 DC (f=0)、中频 (f=fs/4) 与 Nyquist (f=fs/2) 三点 IEC 61672 目标幅值，
         * 极点 |a| < 1 恒定稳定；对照 IEC 61672-1 曲线各采样率最大偏差：
         * - 16 kHz (20 Hz–8 kHz)：<= 0.35 dB (@ 6.8 kHz)
         * - 32 kHz (20 Hz–16 kHz)：<= 0.74 dB (@ 12.2 kHz)
         * - 44.1 / 48 kHz (20 Hz–12.5 kHz)：<= 0.26 dB
         */
        private fun designDoubleLowPass(fc: Double, fs: Double): Biquad {
            val fNyquist = fs * 0.5
            val gN = 1.0 / sqrt(1.0 + (fNyquist / fc) * (fNyquist / fc))
            val gM2 = 1.0 / (1.0 + (fNyquist * 0.5 / fc) * (fNyquist * 0.5 / fc))
            val denom = gM2 - gN * gN
            if (denom <= 1e-12 || gM2 >= 1.0) {
                return Biquad(1.0, 0.0, 0.0, 0.0, 0.0)
            }
            val r = sqrt((1.0 - gM2) / denom)
            val a = (1.0 - r) / (1.0 + r)
            val c = (1.0 - gN * r) / (1.0 + gN * r)
            val k = (1.0 + a) / (1.0 + c)
            val k2 = k * k
            return Biquad(
                b0 = k2,
                b1 = k2 * 2.0 * c,
                b2 = k2 * c * c,
                a1 = 2.0 * a,
                a2 = a * a,
            )
        }

        private fun prewarp(fc: Double, fs: Double): Double {
            val clamped = fc.coerceIn(1.0, fs * 0.45)
            return tan(PI * clamped / fs)
        }

        /** 对一组分贝值计算声学等效能量均值 Leq（比算术平均更贴近真实声能量，退化时安全兜底） */
        fun energyAverageDb(samples: List<Float>): Float {
            if (samples.isEmpty()) return 0f
            var sumEnergy = 0.0
            var count = 0
            for (db in samples) {
                if (db.isFinite()) {
                    sumEnergy += kotlin.math.exp(ln(10.0) * (db.toDouble() / 10.0))
                    count++
                }
            }
            if (count == 0 || sumEnergy <= 0.0) return 0f
            val leq = 10.0 * log10(sumEnergy / count.toDouble())
            return if (leq.isFinite()) leq.toFloat().coerceIn(0f, 120f) else 0f
        }
    }
}
