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

package com.t8rin.imagetoolbox.feature.image_stitch.data

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfDouble
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * OpenCV-based vertical overlap detector for consecutive mobile screenshots.
 *
 * Skips fixed system status bars / navigation bars and uses normalized cross-correlation
 * ([Imgproc.TM_CCOEFF_NORMED]) on downscaled grayscale strips to find the optimal
 * vertical overlap height in original pixel coordinates.
 */
internal object ScreenshotOverlapDetector {

    data class SeamMatch(
        val overlapPx: Int,
        val topCropPx: Int,
        val confidence: Double,
    )

    private const val WORKING_WIDTH = 360
    private const val MIN_CONFIDENCE = 0.78
    private const val MIN_TEMPLATE_STDDEV = 6.0

    fun detectVerticalOverlap(topBmp: Bitmap, bottomBmp: Bitmap): SeamMatch {
        if (topBmp.width <= 0 || topBmp.height <= 0 || bottomBmp.width <= 0 || bottomBmp.height <= 0) {
            return SeamMatch(0, 0, 0.0)
        }
        // Only match screenshots with comparable widths (within 8%)
        val widthDiffRatio = abs(topBmp.width - bottomBmp.width).toFloat() /
            maxOf(topBmp.width, bottomBmp.width).toFloat()
        if (widthDiffRatio > 0.08f) {
            return SeamMatch(0, 0, 0.0)
        }

        // Track separate vertical scale factors in case widths differ slightly
        val topScale = min(1.0, WORKING_WIDTH.toDouble() / topBmp.width.toDouble())
        val topW = (topBmp.width * topScale).roundToInt().coerceAtLeast(32)
        val topH = (topBmp.height * topScale).roundToInt().coerceAtLeast(32)

        val botScale = topW.toDouble() / bottomBmp.width.toDouble()
        val botW = topW
        val botH = (bottomBmp.height * botScale).roundToInt().coerceAtLeast(32)

        var topRgba: Mat? = null
        var botRgba: Mat? = null
        var topGray: Mat? = null
        var botGray: Mat? = null
        var topSmall: Mat? = null
        var botSmall: Mat? = null
        var result: Mat? = null
        var templateMat: Mat? = null
        var searchMat: Mat? = null
        var mean: MatOfDouble? = null
        var stddev: MatOfDouble? = null

        try {
            topRgba = Mat()
            botRgba = Mat()
            topGray = Mat()
            botGray = Mat()
            topSmall = Mat()
            botSmall = Mat()
            result = Mat()

            Utils.bitmapToMat(topBmp, topRgba)
            Utils.bitmapToMat(bottomBmp, botRgba)

            Imgproc.cvtColor(topRgba, topGray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.cvtColor(botRgba, botGray, Imgproc.COLOR_RGBA2GRAY)

            Imgproc.resize(topGray, topSmall, Size(topW.toDouble(), topH.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
            Imgproc.resize(botGray, botSmall, Size(botW.toDouble(), botH.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)

            // Horizontal inner ROI avoids scrollbar / edge-gesture indicators on left/right edges
            val xMargin = (topW * 0.06).roundToInt()
            val roiW = (topW - xMargin * 2).coerceAtLeast(16)

            // Skip fixed top header (status bar / app bar) on bottom screenshot
            val headerSkip = (botH * 0.14).roundToInt().coerceIn(8, botH / 3)
            val footerSkip = (topH * 0.08).roundToInt().coerceIn(4, topH / 4)
            val templateH = (botH * 0.12).roundToInt().coerceIn(20, 96)

            if (headerSkip + templateH >= botH - footerSkip) {
                return SeamMatch(0, 0, 0.0)
            }

            // Search in the lower 75% of the top image (excluding fixed bottom nav bar)
            val searchTop = (topH * 0.20).roundToInt()
            val searchBottom = (topH - footerSkip).coerceAtLeast(searchTop + templateH + 1)
            val searchH = searchBottom - searchTop
            if (searchH <= templateH) {
                return SeamMatch(0, 0, 0.0)
            }

            val templateRect = Rect(xMargin, headerSkip, roiW, templateH)
            val searchRect = Rect(xMargin, searchTop, roiW, searchH)

            templateMat = Mat(botSmall, templateRect)
            searchMat = Mat(topSmall, searchRect)
            mean = MatOfDouble()
            stddev = MatOfDouble()

            // Reject nearly blank/solid-color template strips to avoid false matches
            Core.meanStdDev(templateMat, mean, stddev)
            val sd = stddev.toArray().firstOrNull() ?: 0.0
            if (sd < MIN_TEMPLATE_STDDEV) {
                return SeamMatch(0, 0, 0.0)
            }

            Imgproc.matchTemplate(searchMat, templateMat, result, Imgproc.TM_CCOEFF_NORMED)
            val mmr = Core.minMaxLoc(result)
            val confidence = mmr.maxVal

            if (confidence < MIN_CONFIDENCE) {
                return SeamMatch(0, 0, confidence)
            }

            val matchedTopY = searchTop + mmr.maxLoc.y
            // Convert each image's row offset using its own scale factor
            val topRemainingOrig = ((topH - matchedTopY) / topScale).roundToInt()
            val botHeaderOrig = (headerSkip / botScale).roundToInt()
            val overlapOrig = (topRemainingOrig + botHeaderOrig)
                .coerceIn(0, (min(topBmp.height, bottomBmp.height) * 0.85).roundToInt())

            val topCropOrig = botHeaderOrig.coerceIn(0, overlapOrig)

            return SeamMatch(
                overlapPx = overlapOrig,
                topCropPx = topCropOrig,
                confidence = confidence,
            )
        } catch (_: Throwable) {
            return SeamMatch(0, 0, 0.0)
        } finally {
            templateMat?.release()
            searchMat?.release()
            mean?.release()
            stddev?.release()
            topRgba?.release()
            botRgba?.release()
            topGray?.release()
            botGray?.release()
            topSmall?.release()
            botSmall?.release()
            result?.release()
        }
    }
}
