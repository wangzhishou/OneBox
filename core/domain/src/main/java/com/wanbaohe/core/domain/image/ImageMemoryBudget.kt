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

package com.wanbaohe.core.domain.image

import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import javax.inject.Inject
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 图像画布与导出的内存预算守护（跨模块共享：图片创作 / 画笔绘制等统一使用）。
 */
class ImageMemoryBudget @Inject constructor() {

    val maxWorkingPixels: Long
        get() = min(Runtime.getRuntime().maxMemory() / 32L, MAX_WORKING_PIXELS_CAP)

    val maxRenderSide: Int
        get() = MAX_RENDER_SIDE

    fun canRender(width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0) return false
        val pixels = width.toLong() * height
        return pixels <= maxWorkingPixels && maxOf(width, height) <= MAX_RENDER_SIDE
    }

    fun requireCanRender(width: Int, height: Int) {
        require(width > 0 && height > 0) { "Image dimensions must be positive" }
        val pixels = width.toLong() * height
        if (pixels > maxWorkingPixels || maxOf(width, height) > MAX_RENDER_SIDE) {
            throw ImageRenderLimitException(width, height, maxWorkingPixels)
        }
    }

    /**
     * 等比缩放尺寸使其严格落入内存预算与单边上限内（常用于默认/恢复画布兜底）。
     */
    fun clampToBudget(width: Int, height: Int): IntegerSize {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val sideScale = min(1.0, MAX_RENDER_SIDE.toDouble() / maxOf(safeW, safeH))
        val pixels = safeW.toDouble() * safeH
        val pixelScale = if (pixels > maxWorkingPixels) {
            sqrt(maxWorkingPixels.toDouble() / pixels)
        } else {
            1.0
        }
        val scale = min(sideScale, pixelScale)
        return IntegerSize(
            width = (safeW * scale).roundToInt().coerceAtLeast(1),
            height = (safeH * scale).roundToInt().coerceAtLeast(1),
        )
    }

    fun previewSize(width: Int, height: Int): IntegerSize {
        require(width > 0 && height > 0) { "Image dimensions must be positive" }
        val scale = min(1.0, PREVIEW_SIDE.toDouble() / maxOf(width, height))
        return IntegerSize(
            width = (width * scale).roundToInt().coerceAtLeast(1),
            height = (height * scale).roundToInt().coerceAtLeast(1),
        )
    }

    companion object {
        private const val PREVIEW_SIDE = 2048
        private const val MAX_RENDER_SIDE = 16_384
        private const val MAX_WORKING_PIXELS_CAP = 24_000_000L
    }
}

class ImageRenderLimitException(
    val width: Int,
    val height: Int,
    val maxPixels: Long,
) : IllegalArgumentException(
    "The ${width}x$height image exceeds this device's processing budget. " +
        "Choose a smaller export resolution."
)
