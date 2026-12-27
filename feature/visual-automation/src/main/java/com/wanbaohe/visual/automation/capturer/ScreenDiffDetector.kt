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

package com.wanbaohe.visual.automation.capturer

import android.graphics.Bitmap
import kotlin.math.abs

/**
 * 轻量画面变化检测器（16×16 灰度指纹 + 平均绝对差值 MAD）。
 *
 * 用于动作执行后的快速画面变更校验与死循环/停滞检测（Stall Detection），
 * 单次采样耗时 < 1ms，不分配大数组，避免主线程卡顿。
 */
object ScreenDiffDetector {

    private const val GRID_SIZE = 16

    /** 归一化亮度平均差超过该阈值即认为画面发生可见变化。 */
    const val DEFAULT_CHANGE_THRESHOLD = 0.015f

    /**
     * 对位图做 16×16 均匀采样，返回长度为 256 的亮度数组（0..255）。
     */
    fun computeFingerprint(bitmap: Bitmap): IntArray {
        val w = bitmap.width
        val h = bitmap.height
        val result = IntArray(GRID_SIZE * GRID_SIZE)
        if (w <= 0 || h <= 0 || bitmap.isRecycled) return result

        var idx = 0
        for (gy in 0 until GRID_SIZE) {
            val py = ((gy + 0.5f) * h / GRID_SIZE).toInt().coerceIn(0, h - 1)
            for (gx in 0 until GRID_SIZE) {
                val px = ((gx + 0.5f) * w / GRID_SIZE).toInt().coerceIn(0, w - 1)
                val pixel = bitmap.getPixel(px, py)
                val r = (pixel ushr 16) and 0xFF
                val g = (pixel ushr 8) and 0xFF
                val b = pixel and 0xFF
                result[idx++] = (r * 77 + g * 150 + b * 29) ushr 8
            }
        }
        return result
    }

    /**
     * 计算两帧指纹之间的归一化亮度平均绝对差（0f = 完全一致，1f = 黑白反转）。
     */
    fun diffScore(before: IntArray, after: IntArray): Float {
        val len = minOf(before.size, after.size)
        if (len == 0) return 1f
        var sum = 0L
        for (i in 0 until len) {
            sum += abs(before[i] - after[i])
        }
        return sum.toFloat() / (len * 255f)
    }

    fun hasVisibleChange(
        before: IntArray,
        after: IntArray,
        threshold: Float = DEFAULT_CHANGE_THRESHOLD,
    ): Boolean = diffScore(before, after) >= threshold

    /**
     * 判断位图是否几乎为纯色/空白帧（用于兜底识别软件绘制失败的黑屏/白屏）。
     */
    fun isUniformFrame(fingerprint: IntArray): Boolean {
        if (fingerprint.isEmpty()) return true
        val first = fingerprint[0]
        var maxDelta = 0
        for (i in 1 until fingerprint.size) {
            val d = abs(fingerprint[i] - first)
            if (d > maxDelta) maxDelta = d
        }
        return maxDelta <= 2
    }
}
