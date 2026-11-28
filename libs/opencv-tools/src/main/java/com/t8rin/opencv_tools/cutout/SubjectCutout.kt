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

package com.t8rin.opencv_tools.cutout

import android.graphics.Bitmap
import com.t8rin.opencv_tools.utils.OpenCV
import com.t8rin.opencv_tools.utils.toBitmap
import com.t8rin.opencv_tools.utils.toMat
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 本地离线主体抠图引擎（基于 OpenCV 原生 C++ GrabCut + 形态学去噪 + 边缘柔化）。
 * 零 GMS 依赖、零额外包体积，适用于 Google Play 及国内全部渠道离线运行。
 */
object SubjectCutout : OpenCV() {

    /**
     * 对输入 [image] 进行离线前景主体分割并输出透明背景 ARGB_8888 位图。
     *
     * @param image 输入位图
     * @param normalizedRect 可选的前景参考框 (left, top, right, bottom in 0..1)，为空时自动取中心前景区域
     * @param iterations GrabCut 迭代次数（默认 4 次，兼顾精度与速度）
     * @param maxWorkingSide GrabCut 内部计算长边上限（像素），抠出遮罩后再上采样回原图分辨率
     */
    fun removeBackground(
        image: Bitmap,
        normalizedRect: FloatArray? = null,
        iterations: Int = 4,
        maxWorkingSide: Int = 512,
    ): Bitmap {
        val fullRgba = image.toMat()
        val workingRgba = Mat()
        val workingRgb = Mat()
        val mask = Mat()
        val bgModel = Mat()
        val fgModel = Mat()
        val binaryMask = Mat()
        val cleanedMask = Mat()
        val fullAlpha = Mat()
        val result = Mat()
        val channels = ArrayList<Mat>(4)
        var kernel: Mat? = null

        try {
            val origW = fullRgba.cols()
            val origH = fullRgba.rows()
            val longest = max(origW, origH).coerceAtLeast(1)
            val scale = if (longest > maxWorkingSide) {
                maxWorkingSide.toDouble() / longest.toDouble()
            } else {
                1.0
            }
            val workW = (origW * scale).roundToInt().coerceAtLeast(16)
            val workH = (origH * scale).roundToInt().coerceAtLeast(16)

            if (scale < 1.0) {
                Imgproc.resize(
                    fullRgba,
                    workingRgba,
                    Size(workW.toDouble(), workH.toDouble()),
                    0.0,
                    0.0,
                    Imgproc.INTER_AREA
                )
            } else {
                fullRgba.copyTo(workingRgba)
            }
            Imgproc.cvtColor(workingRgba, workingRgb, Imgproc.COLOR_RGBA2RGB)

            // 构造前景 ROI：未传框时默认留出 6% 外边距作为背景先验
            val rect = buildForegroundRect(workW, workH, normalizedRect)
            mask.create(workH, workW, CvType.CV_8UC1)
            mask.setTo(Scalar(Imgproc.GC_BGD.toDouble()))

            Imgproc.grabCut(
                workingRgb,
                mask,
                rect,
                bgModel,
                fgModel,
                iterations.coerceIn(1, 8),
                Imgproc.GC_INIT_WITH_RECT
            )

            // 前景像素 (GC_FGD=1, GC_PR_FGD=3) → 255，其余 → 0
            val fgd = Mat()
            val prFgd = Mat()
            try {
                Core.compare(mask, Scalar(Imgproc.GC_FGD.toDouble()), fgd, Core.CMP_EQ)
                Core.compare(mask, Scalar(Imgproc.GC_PR_FGD.toDouble()), prFgd, Core.CMP_EQ)
                Core.bitwise_or(fgd, prFgd, binaryMask)
            } finally {
                fgd.release()
                prFgd.release()
            }

            // 形态学闭运算填补前景细小空洞 + 开运算去除背景孤立噪点
            kernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(5.0, 5.0))
            Imgproc.morphologyEx(binaryMask, cleanedMask, Imgproc.MORPH_CLOSE, kernel)
            Imgproc.morphologyEx(cleanedMask, cleanedMask, Imgproc.MORPH_OPEN, kernel)

            // 上采样回原图分辨率并进行轻微高斯柔化消除锯齿
            Imgproc.resize(
                cleanedMask,
                fullAlpha,
                Size(origW.toDouble(), origH.toDouble()),
                0.0,
                0.0,
                Imgproc.INTER_LINEAR
            )
            val blurSize = (max(origW, origH) / 400).coerceIn(1, 3) * 2 + 1
            Imgproc.GaussianBlur(
                fullAlpha,
                fullAlpha,
                Size(blurSize.toDouble(), blurSize.toDouble()),
                0.0
            )

            // 合成透明背景 RGBA（若原图本身已有透明区域，则取交集）
            Core.split(fullRgba, channels)
            if (channels.size == 4) {
                Core.min(channels[3], fullAlpha, channels[3])
            } else {
                channels.add(fullAlpha.clone())
            }
            Core.merge(channels, result)
            return result.toBitmap()
        } finally {
            channels.forEach { it.release() }
            kernel?.release()
            fullRgba.release()
            workingRgba.release()
            workingRgb.release()
            mask.release()
            bgModel.release()
            fgModel.release()
            binaryMask.release()
            cleanedMask.release()
            fullAlpha.release()
            result.release()
        }
    }

    private fun buildForegroundRect(
        width: Int,
        height: Int,
        normalizedRect: FloatArray?,
    ): Rect {
        val left: Int
        val top: Int
        val right: Int
        val bottom: Int
        if (normalizedRect != null && normalizedRect.size == 4) {
            left = (normalizedRect[0] * width).roundToInt().coerceIn(1, max(1, width - 2))
            top = (normalizedRect[1] * height).roundToInt().coerceIn(1, max(1, height - 2))
            right = (normalizedRect[2] * width).roundToInt().coerceIn(left + 1, width - 1)
            bottom = (normalizedRect[3] * height).roundToInt().coerceIn(top + 1, height - 1)
        } else {
            val marginX = max(2, (width * 0.06f).roundToInt())
            val marginY = max(2, (height * 0.06f).roundToInt())
            left = min(marginX, width / 4)
            top = min(marginY, height / 4)
            right = max(left + 2, width - left)
            bottom = max(top + 2, height - top)
        }
        return Rect(left, top, (right - left).coerceAtLeast(2), (bottom - top).coerceAtLeast(2))
    }
}
