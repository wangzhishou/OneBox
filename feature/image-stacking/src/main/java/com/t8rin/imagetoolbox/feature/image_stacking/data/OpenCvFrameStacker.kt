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

package com.t8rin.imagetoolbox.feature.image_stacking.data

import android.graphics.Bitmap
import com.shifenmiao.common.image.OpenCvImageAligner
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackingMode
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.Arrays
import kotlin.math.max
import kotlin.math.min

/**
 * Memory-conscious computational photo stacking engine
 * (median passersby removal, streaming mean denoise/slow shutter, streaming max light trails, streaming min darken),
 * delegating handheld alignment to the shared [OpenCvImageAligner].
 */
internal object OpenCvFrameStacker {

    fun alignToReference(reference: Bitmap, target: Bitmap): Bitmap {
        return OpenCvImageAligner.alignToReference(
            reference = reference,
            target = target,
            maxDetectDim = 800,
            borderReplicate = true,
        ) ?: target
    }

    /**
     * Streaming accumulator for Mean, Max (Light Trails), and Min (Darken) modes.
     * Avoids holding all N full-resolution Bitmaps in RAM simultaneously.
     */
    internal class StreamingAccumulator(
        private val width: Int,
        private val height: Int,
        private val mode: StackingMode,
    ) {
        private val totalPixels = width * height
        private val rSum = if (mode == StackingMode.DENOISE_AVERAGE) IntArray(totalPixels) else null
        private val gSum = if (mode == StackingMode.DENOISE_AVERAGE) IntArray(totalPixels) else null
        private val bSum = if (mode == StackingMode.DENOISE_AVERAGE) IntArray(totalPixels) else null
        private val extremePixels = if (mode == StackingMode.LIGHT_TRAILS || mode == StackingMode.DARKEN) {
            IntArray(totalPixels) {
                if (mode == StackingMode.LIGHT_TRAILS) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        } else null
        private val rowBuf = IntArray(width)
        private var count = 0

        suspend fun addFrame(frame: Bitmap) {
            count++
            when (mode) {
                StackingMode.DENOISE_AVERAGE -> {
                    val rs = rSum!!
                    val gs = gSum!!
                    val bs = bSum!!
                    for (y in 0 until height) {
                        if (y % 64 == 0) currentCoroutineContext().ensureActive()
                        frame.getPixels(rowBuf, 0, width, 0, y, width, 1)
                        val rowOffset = y * width
                        for (x in 0 until width) {
                            val px = rowBuf[x]
                            val idx = rowOffset + x
                            rs[idx] += (px ushr 16) and 0xFF
                            gs[idx] += (px ushr 8) and 0xFF
                            bs[idx] += px and 0xFF
                        }
                    }
                }
                StackingMode.LIGHT_TRAILS -> {
                    val acc = extremePixels!!
                    for (y in 0 until height) {
                        if (y % 64 == 0) currentCoroutineContext().ensureActive()
                        frame.getPixels(rowBuf, 0, width, 0, y, width, 1)
                        val rowOffset = y * width
                        for (x in 0 until width) {
                            val px = rowBuf[x]
                            val idx = rowOffset + x
                            val cur = acc[idx]
                            val r = max((cur ushr 16) and 0xFF, (px ushr 16) and 0xFF)
                            val g = max((cur ushr 8) and 0xFF, (px ushr 8) and 0xFF)
                            val b = max(cur and 0xFF, px and 0xFF)
                            acc[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                        }
                    }
                }
                StackingMode.DARKEN -> {
                    val acc = extremePixels!!
                    for (y in 0 until height) {
                        if (y % 64 == 0) currentCoroutineContext().ensureActive()
                        frame.getPixels(rowBuf, 0, width, 0, y, width, 1)
                        val rowOffset = y * width
                        for (x in 0 until width) {
                            val px = rowBuf[x]
                            val idx = rowOffset + x
                            val cur = acc[idx]
                            val r = min((cur ushr 16) and 0xFF, (px ushr 16) and 0xFF)
                            val g = min((cur ushr 8) and 0xFF, (px ushr 8) and 0xFF)
                            val b = min(cur and 0xFF, px and 0xFF)
                            acc[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                        }
                    }
                }
                else -> Unit
            }
        }

        fun build(): Bitmap {
            val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val n = count.coerceAtLeast(1)
            when (mode) {
                StackingMode.DENOISE_AVERAGE -> {
                    val rs = rSum!!
                    val gs = gSum!!
                    val bs = bSum!!
                    for (y in 0 until height) {
                        val rowOffset = y * width
                        for (x in 0 until width) {
                            val idx = rowOffset + x
                            rowBuf[x] = (0xFF shl 24) or
                                ((rs[idx] / n) shl 16) or
                                ((gs[idx] / n) shl 8) or
                                (bs[idx] / n)
                        }
                        out.setPixels(rowBuf, 0, width, 0, y, width, 1)
                    }
                }
                StackingMode.LIGHT_TRAILS, StackingMode.DARKEN -> {
                    val acc = extremePixels!!
                    for (y in 0 until height) {
                        out.setPixels(acc, y * width, width, 0, y, width, 1)
                    }
                }
                else -> Unit
            }
            return out
        }
    }

    /**
     * Median stacking across aligned frames with cooperative coroutine cancellation.
     */
    suspend fun stackMedianFrames(frames: List<Bitmap>): Bitmap {
        require(frames.isNotEmpty())
        if (frames.size == 1) return frames.first()

        val width = frames.first().width
        val height = frames.first().height
        val n = frames.size
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        val rowBuffers = Array(n) { IntArray(width) }
        val outRow = IntArray(width)
        val rBuf = IntArray(n)
        val gBuf = IntArray(n)
        val bBuf = IntArray(n)
        val mid = n / 2

        for (y in 0 until height) {
            if (y % 32 == 0) currentCoroutineContext().ensureActive()
            for (f in 0 until n) {
                frames[f].getPixels(rowBuffers[f], 0, width, 0, y, width, 1)
            }
            for (x in 0 until width) {
                for (f in 0 until n) {
                    val px = rowBuffers[f][x]
                    rBuf[f] = (px ushr 16) and 0xFF
                    gBuf[f] = (px ushr 8) and 0xFF
                    bBuf[f] = px and 0xFF
                }
                Arrays.sort(rBuf)
                Arrays.sort(gBuf)
                Arrays.sort(bBuf)
                val r = if (n % 2 == 1) rBuf[mid] else (rBuf[mid - 1] + rBuf[mid]) / 2
                val g = if (n % 2 == 1) gBuf[mid] else (gBuf[mid - 1] + gBuf[mid]) / 2
                val b = if (n % 2 == 1) bBuf[mid] else (bBuf[mid - 1] + bBuf[mid]) / 2
                outRow[x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            out.setPixels(outRow, 0, width, 0, y, width, 1)
        }
        return out
    }
}
