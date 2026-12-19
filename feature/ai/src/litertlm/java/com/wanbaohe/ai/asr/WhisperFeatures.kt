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

package com.wanbaohe.ai.asr

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.sin

/** Whisper Tiny 16 kHz 输入，400 点周期 Hann 窗、160 点步长、80 个 Slaney Mel 频带。 */
internal object WhisperFeatures {
    private const val WINDOW = 400
    private const val FRAMES = 3000
    private const val BANDS = 80
    private val hann = FloatArray(WINDOW) { (0.5 - 0.5 * cos(2 * PI * it / WINDOW)).toFloat() }
    private val cosine = FloatArray(WINDOW) { cos(2 * PI * it / WINDOW).toFloat() }
    private val sine = FloatArray(WINDOW) { sin(2 * PI * it / WINDOW).toFloat() }
    private val weights = run {
        val maxMel = 15 + 27 * ln(8.0) / ln(6.4)
        val edges = DoubleArray(BANDS + 2) {
            val mel = it * maxMel / (BANDS + 1)
            if (mel < 15) mel * 1000 / 15 else 1000 * exp((mel - 15) * ln(6.4) / 27)
        }
        Array(BANDS) { band ->
            val left = edges[band]
            val mid = edges[band + 1]
            val right = edges[band + 2]
            FloatArray(201) { bin ->
                val hz = bin * 40.0
                val gain = minOf((hz - left) / (mid - left), (right - hz) / (right - mid))
                (gain.coerceAtLeast(0.0) * 2 / (right - left)).toFloat()
            }
        }
    }

    fun extract(pcm: ShortArray): FloatArray {
        val features = FloatArray(FRAMES * BANDS) { -10f }
        val window = FloatArray(WINDOW)
        val power = FloatArray(201)
        val real = FloatArray(WINDOW)
        val imag = FloatArray(WINDOW)
        var peak = -10f
        for (frame in 0 until minOf(FRAMES, (pcm.size + 359) / 160)) {
            for (n in window.indices) {
                val index = kotlin.math.abs(frame * 160 + n - 200)
                window[n] = if (index < pcm.size) pcm[index] * hann[n] / 32768f else 0f
            }
            // 400 = 16 × 25，按相位分组做两级 DFT，避免逐频点遍历整窗。
            for (k in 0 until 16) for (j in 0 until 25) {
                var r = 0f
                var i = 0f
                for (n in 0 until 16) {
                    val phase = n * k % 16 * 25
                    val sample = window[n * 25 + j]
                    r += sample * cosine[phase]
                    i -= sample * sine[phase]
                }
                real[k * 25 + j] = r
                imag[k * 25 + j] = i
            }
            for (bin in power.indices) {
                var r = 0f
                var i = 0f
                val offset = bin % 16 * 25
                for (j in 0 until 25) {
                    val phase = j * bin % WINDOW
                    val c = cosine[phase]
                    val s = sine[phase]
                    r += real[offset + j] * c + imag[offset + j] * s
                    i += imag[offset + j] * c - real[offset + j] * s
                }
                power[bin] = r * r + i * i
            }
            for (band in weights.indices) {
                var sum = 0f
                for (bin in power.indices) sum += power[bin] * weights[band][bin]
                val value = log10(sum.coerceAtLeast(1e-10f))
                features[band * FRAMES + frame] = value
                peak = maxOf(peak, value)
            }
        }
        for (i in features.indices) features[i] = (maxOf(features[i], peak - 8f) + 4f) / 4f
        return features
    }
}
