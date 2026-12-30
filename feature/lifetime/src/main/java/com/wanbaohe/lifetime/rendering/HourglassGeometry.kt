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

package com.wanbaohe.lifetime.rendering

import androidx.compose.ui.graphics.Path
import kotlin.math.min

// A 240 × 276 optical frame. The same cubic defines both walls and the volume samples.
internal object HourglassGeometry {
    const val center = 120f
    const val neck = 134f
    const val floor = 242f
    private const val steps = 192
    private val radius = FloatArray(steps + 1)
    private val depth = FloatArray(steps + 1)
    private val volume = FloatArray(steps + 1)

    init {
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val s = 1 - t
            radius[i] = 2f + 61f * t * t * (3 - 2 * t)
            depth[i] = 3 * s * s * t * 29 + 3 * s * t * t * 42 + t * t * t * 108
            if (i > 0) {
                val r = (radius[i] + radius[i - 1]) / 2
                volume[i] = volume[i - 1] + r * r * (depth[i] - depth[i - 1])
            }
        }
    }

    // Leave headroom in the upper chamber. Integrate cross sections, not screen height.
    private class Level(fraction: Float) {
        private val target = volume.last() * fraction.coerceIn(0f, 1f)
        val index = volume.binarySearch(target).let { if (it < 0) -it - 1 else it }.coerceAtLeast(1)
        private val ratio = (target - volume[index - 1]) / (volume[index] - volume[index - 1])

        fun sample(values: FloatArray) = values[index - 1] + (values[index] - values[index - 1]) * ratio
    }

    val shell = Path().apply {
        moveTo(54f, 26f)
        cubicTo(54f, 92f, 116f, 105f, 116f, neck)
        cubicTo(116f, 163f, 54f, 176f, 54f, floor)
        cubicTo(54f, 258f, 186f, 258f, 186f, floor)
        cubicTo(186f, 176f, 124f, 163f, 124f, neck)
        cubicTo(124f, 105f, 186f, 92f, 186f, 26f)
        cubicTo(186f, 10f, 54f, 10f, 54f, 26f)
        close()
    }

    class Fill(progress: Float) {
        private val top = Level(.68f * (1 - progress))
        val surface = neck - top.sample(depth)
        val width = top.sample(radius)
        val upper = Path().apply {
            moveTo(center - width, surface)
            for (i in top.index - 1 downTo 0) lineTo(center - radius[i], neck - depth[i])
            for (i in 0 until top.index) lineTo(center + radius[i], neck - depth[i])
            lineTo(center + width, surface)
            close()
        }

        // A small pile grows in radius first. Once it reaches the walls, reserve the
        // cone's mean height (h/3) in the filled volume below its rim.
        private val equivalentHeight = floor - neck - Level(1f - .68f * progress).sample(depth)
        private val height = min(23f, 23f * Math.cbrt((equivalentHeight / (23f / 3)).toDouble()).toFloat())
        private val edge = floor - (equivalentHeight - height / 3).coerceAtLeast(0f)
        private val base = depth.binarySearch(edge - neck).let {
            (if (it < 0) -it - 1 else it).coerceAtMost(steps)
        }
        private val half = min(radius[base], 63f * height / 23)
        val peak = edge - height
        val lower = Path().apply {
            moveTo(center - half, edge)
            cubicTo(center - half * .6f, edge - height * .2f, center - half * .28f, peak, center, peak)
            cubicTo(center + half * .28f, peak, center + half * .6f, edge - height * .2f, center + half, edge)
            if (edge < floor) {
                for (i in base..steps) lineTo(center + radius[i], neck + depth[i])
            }
            cubicTo(center + half, floor + 9f, center - half, floor + 9f, center - half, floor)
            if (edge < floor) {
                for (i in steps downTo base) lineTo(center - radius[i], neck + depth[i])
            }
            close()
        }
    }
}
