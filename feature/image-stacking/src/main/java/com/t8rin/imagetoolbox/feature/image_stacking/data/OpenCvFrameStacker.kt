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
import com.t8rin.imagetoolbox.feature.image_stacking.domain.StackingMode
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.DMatch
import org.opencv.core.Mat
import org.opencv.core.MatOfDMatch
import org.opencv.core.MatOfKeyPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.features.BFMatcher
import org.opencv.features.ORB
import org.opencv.geometry.Geometry
import org.opencv.imgproc.Imgproc
import java.util.Arrays
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * OpenCV 5.1 handheld alignment + memory-conscious computational photo stacking engine
 * (median passersby removal, streaming mean denoise/slow shutter, streaming max light trails, streaming min darken).
 */
internal object OpenCvFrameStacker {

    private const val MAX_DETECT_DIM = 800
    private const val MIN_GOOD_MATCHES = 10
    private const val MIN_INLIER_RATIO = 0.25

    fun alignToReference(reference: Bitmap, target: Bitmap): Bitmap {
        if (reference.width <= 0 || reference.height <= 0 || target.width <= 0 || target.height <= 0) {
            return target
        }

        val refScale = min(1.0, MAX_DETECT_DIM.toDouble() / max(reference.width, reference.height))
        val tgtScale = min(1.0, MAX_DETECT_DIM.toDouble() / max(target.width, target.height))

        val refRgba = Mat()
        val tgtRgba = Mat()
        val refGray = Mat()
        val tgtGray = Mat()
        val refSmall = Mat()
        val tgtSmall = Mat()
        val kpRef = MatOfKeyPoint()
        val kpTgt = MatOfKeyPoint()
        val descRef = Mat()
        val descTgt = Mat()
        val matches = MatOfDMatch()
        val srcPts = MatOfPoint2f()
        val dstPts = MatOfPoint2f()
        val homography = Mat()
        val mask = Mat()
        val warped = Mat()

        try {
            Utils.bitmapToMat(reference, refRgba)
            Utils.bitmapToMat(target, tgtRgba)

            Imgproc.cvtColor(refRgba, refGray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.cvtColor(tgtRgba, tgtGray, Imgproc.COLOR_RGBA2GRAY)

            val refW = (reference.width * refScale).roundToInt().coerceAtLeast(32)
            val refH = (reference.height * refScale).roundToInt().coerceAtLeast(32)
            val tgtW = (target.width * tgtScale).roundToInt().coerceAtLeast(32)
            val tgtH = (target.height * tgtScale).roundToInt().coerceAtLeast(32)

            Imgproc.resize(refGray, refSmall, Size(refW.toDouble(), refH.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
            Imgproc.resize(tgtGray, tgtSmall, Size(tgtW.toDouble(), tgtH.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)

            val orb = ORB.create(1200)
            orb.detectAndCompute(refSmall, Mat(), kpRef, descRef)
            orb.detectAndCompute(tgtSmall, Mat(), kpTgt, descTgt)

            if (descRef.empty() || descTgt.empty() || kpRef.rows() < MIN_GOOD_MATCHES || kpTgt.rows() < MIN_GOOD_MATCHES) {
                return target
            }

            val matcher = BFMatcher.create(Core.NORM_HAMMING, true)
            matcher.match(descTgt, descRef, matches)

            val sorted: List<DMatch> = matches.toList().sortedBy { it.distance }
            if (sorted.size < MIN_GOOD_MATCHES) return target

            val maxDist = (sorted.first().distance * 2.5f).coerceAtLeast(38f)
            val good = sorted.filter { it.distance <= maxDist }.take(120)
            if (good.size < MIN_GOOD_MATCHES) return target

            val kpRefArr = kpRef.toArray()
            val kpTgtArr = kpTgt.toArray()

            val srcList = ArrayList<Point>(good.size)
            val dstList = ArrayList<Point>(good.size)
            for (m in good) {
                val pTgt = kpTgtArr[m.queryIdx].pt
                val pRef = kpRefArr[m.trainIdx].pt
                srcList.add(Point(pTgt.x / tgtScale, pTgt.y / tgtScale))
                dstList.add(Point(pRef.x / refScale, pRef.y / refScale))
            }
            srcPts.fromList(srcList)
            dstPts.fromList(dstList)

            val h = Geometry.findHomography(srcPts, dstPts, Geometry.RANSAC, 5.0, mask)
            if (h.empty()) {
                h.release()
                return target
            }
            h.copyTo(homography)
            h.release()

            val inliers = Core.countNonZero(mask)
            if (inliers < 8 || inliers.toDouble() / good.size < MIN_INLIER_RATIO) return target

            if (!isValidHomography(homography, target.width, target.height, reference.width, reference.height)) {
                return target
            }

            Imgproc.warpPerspective(
                tgtRgba,
                warped,
                homography,
                Size(reference.width.toDouble(), reference.height.toDouble()),
                Imgproc.INTER_LINEAR,
                Core.BORDER_REPLICATE,
                Scalar(0.0, 0.0, 0.0, 255.0)
            )

            val out = Bitmap.createBitmap(reference.width, reference.height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(warped, out)
            return out
        } catch (_: Throwable) {
            return target
        } finally {
            refRgba.release()
            tgtRgba.release()
            refGray.release()
            tgtGray.release()
            refSmall.release()
            tgtSmall.release()
            kpRef.release()
            kpTgt.release()
            descRef.release()
            descTgt.release()
            matches.release()
            srcPts.release()
            dstPts.release()
            homography.release()
            mask.release()
            warped.release()
        }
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

    private fun isValidHomography(
        h: Mat,
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int,
    ): Boolean {
        if (h.rows() != 3 || h.cols() != 3) return false
        val m = DoubleArray(9)
        h.get(0, 0, m)
        if (m.any { !it.isFinite() }) return false
        val h22 = m[8]
        if (abs(h22) < 1e-6) return false
        for (i in m.indices) m[i] /= h22

        val det = m[0] * m[4] - m[1] * m[3]
        if (det < 0.15 || det > 6.5) return false
        if (abs(m[6]) > 0.005 || abs(m[7]) > 0.005) return false

        val corners = arrayOf(
            0.0 to 0.0,
            srcW.toDouble() to 0.0,
            srcW.toDouble() to srcH.toDouble(),
            0.0 to srcH.toDouble(),
        ).map { (x, y) ->
            val w = m[6] * x + m[7] * y + 1.0
            if (w <= 0.1) return false
            ((m[0] * x + m[1] * y + m[2]) / w) to ((m[3] * x + m[4] * y + m[5]) / w)
        }

        var area2 = 0.0
        for (i in 0 until 4) {
            val (x1, y1) = corners[i]
            val (x2, y2) = corners[(i + 1) % 4]
            area2 += x1 * y2 - x2 * y1
        }
        val quadArea = area2 * 0.5
        val dstArea = dstW.toDouble() * dstH.toDouble()
        if (quadArea <= dstArea * 0.15 || quadArea > dstArea * 6.0) return false

        val minX = corners.minOf { it.first }
        val maxX = corners.maxOf { it.first }
        val minY = corners.minOf { it.second }
        val maxY = corners.maxOf { it.second }
        val overlapW = (min(maxX, dstW.toDouble()) - max(minX, 0.0)).coerceAtLeast(0.0)
        val overlapH = (min(maxY, dstH.toDouble()) - max(minY, 0.0)).coerceAtLeast(0.0)
        return (overlapW * overlapH) >= dstArea * 0.25
    }
}
