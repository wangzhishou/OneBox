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

package com.shifenmiao.common.image

import android.graphics.Bitmap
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 公共 OpenCV 5.1 ORB + RANSAC 单应矩阵图像对齐器，供 image-stacking 与 compare 复用。
 *
 * 所有 native Mat 构造均置于 try 块内并在 finally 中安全释放，防止 Release 下
 * native 初始化失败直接抛未捕获 UnsatisfiedLinkError 或造成 native 内存泄漏。
 */
object OpenCvImageAligner {

    private const val MIN_GOOD_MATCHES = 10
    private const val MIN_INLIER_RATIO = 0.25

    /**
     * 将 [target] 透视对齐到 [reference] 的像素坐标系下；失败返回 null。
     *
     * @param maxDetectDim 特征提取时的最大缩放边长（默认 800）
     * @param borderReplicate true 时边缘采用 [Core.BORDER_REPLICATE]（适合堆栈合成），
     *                        false 时采用透明填充 [Core.BORDER_CONSTANT]（适合双图对比）
     */
    fun alignToReference(
        reference: Bitmap,
        target: Bitmap,
        maxDetectDim: Int = 800,
        borderReplicate: Boolean = true,
    ): Bitmap? {
        if (reference.width <= 0 || reference.height <= 0 || target.width <= 0 || target.height <= 0) {
            return null
        }

        val refScale = min(1.0, maxDetectDim.toDouble() / max(reference.width, reference.height))
        val tgtScale = min(1.0, maxDetectDim.toDouble() / max(target.width, target.height))

        var refRgba: Mat? = null
        var tgtRgba: Mat? = null
        var refGray: Mat? = null
        var tgtGray: Mat? = null
        var refSmall: Mat? = null
        var tgtSmall: Mat? = null
        var emptyMask: Mat? = null
        var kpRef: MatOfKeyPoint? = null
        var kpTgt: MatOfKeyPoint? = null
        var descRef: Mat? = null
        var descTgt: Mat? = null
        var matches: MatOfDMatch? = null
        var srcPts: MatOfPoint2f? = null
        var dstPts: MatOfPoint2f? = null
        var homography: Mat? = null
        var rawHomography: Mat? = null
        var mask: Mat? = null
        var warped: Mat? = null

        try {
            refRgba = Mat()
            tgtRgba = Mat()
            refGray = Mat()
            tgtGray = Mat()
            refSmall = Mat()
            tgtSmall = Mat()
            emptyMask = Mat()
            kpRef = MatOfKeyPoint()
            kpTgt = MatOfKeyPoint()
            descRef = Mat()
            descTgt = Mat()
            matches = MatOfDMatch()
            srcPts = MatOfPoint2f()
            dstPts = MatOfPoint2f()
            homography = Mat()
            mask = Mat()
            warped = Mat()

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
            orb.detectAndCompute(refSmall, emptyMask, kpRef, descRef)
            orb.detectAndCompute(tgtSmall, emptyMask, kpTgt, descTgt)

            if (descRef.empty() || descTgt.empty() || kpRef.rows() < MIN_GOOD_MATCHES || kpTgt.rows() < MIN_GOOD_MATCHES) {
                return null
            }

            val matcher = BFMatcher.create(Core.NORM_HAMMING, true)
            matcher.match(descTgt, descRef, matches)

            val sorted: List<DMatch> = matches.toList().sortedBy { it.distance }
            if (sorted.size < MIN_GOOD_MATCHES) return null

            val maxDist = (sorted.first().distance * 2.5f).coerceAtLeast(38f)
            val good = sorted.filter { it.distance <= maxDist }.take(120)
            if (good.size < MIN_GOOD_MATCHES) return null

            val kpRefArr = kpRef.toArray()
            val kpTgtArr = kpTgt.toArray()

            val srcList = ArrayList<Point>(good.size)
            val dstList = ArrayList<Point>(good.size)
            for (m in good) {
                if (m.queryIdx !in kpTgtArr.indices || m.trainIdx !in kpRefArr.indices) continue
                val pTgt = kpTgtArr[m.queryIdx].pt
                val pRef = kpRefArr[m.trainIdx].pt
                srcList.add(Point(pTgt.x / tgtScale, pTgt.y / tgtScale))
                dstList.add(Point(pRef.x / refScale, pRef.y / refScale))
            }
            if (srcList.size < MIN_GOOD_MATCHES) return null

            srcPts.fromList(srcList)
            dstPts.fromList(dstList)

            rawHomography = Geometry.findHomography(srcPts, dstPts, Geometry.RANSAC, 5.0, mask)
            if (rawHomography.empty()) {
                return null
            }
            rawHomography.copyTo(homography)

            val inliers = Core.countNonZero(mask)
            if (inliers < 8 || inliers.toDouble() / srcList.size < MIN_INLIER_RATIO) return null

            if (!isValidHomography(homography, target.width, target.height, reference.width, reference.height)) {
                return null
            }

            val borderMode = if (borderReplicate) Core.BORDER_REPLICATE else Core.BORDER_CONSTANT
            val borderValue = if (borderReplicate) Scalar(0.0, 0.0, 0.0, 255.0) else Scalar(0.0, 0.0, 0.0, 0.0)

            Imgproc.warpPerspective(
                tgtRgba,
                warped,
                homography,
                Size(reference.width.toDouble(), reference.height.toDouble()),
                Imgproc.INTER_LINEAR,
                borderMode,
                borderValue,
            )

            val out = Bitmap.createBitmap(reference.width, reference.height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(warped, out)
            return out
        } catch (_: Throwable) {
            return null
        } finally {
            rawHomography?.release()
            refRgba?.release()
            tgtRgba?.release()
            refGray?.release()
            tgtGray?.release()
            refSmall?.release()
            tgtSmall?.release()
            emptyMask?.release()
            kpRef?.release()
            kpTgt?.release()
            descRef?.release()
            descTgt?.release()
            matches?.release()
            srcPts?.release()
            dstPts?.release()
            homography?.release()
            mask?.release()
            warped?.release()
        }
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
