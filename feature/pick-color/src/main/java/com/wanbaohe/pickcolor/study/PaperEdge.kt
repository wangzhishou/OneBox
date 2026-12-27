/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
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

package com.wanbaohe.pickcolor.study

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import kotlin.math.roundToInt

/** An opaque paper colour and, only for a varied edge, a short transition under the photo. */
internal class PaperEdge private constructor(val color: Int, val feather: Bitmap?) {
    companion object {
        private const val ROWS = 32
        val empty = PaperEdge(Color.BLACK, null)

        fun read(image: Bitmap, row: IntArray): PaperEdge {
            for (y in image.height - 1 downTo 0) {
                image.getPixels(row, 0, image.width, 0, y, image.width, 1)
                var weight = 0L
                var red = 0L
                var green = 0L
                var blue = 0L
                for (pixel in row) {
                    val alpha = Color.alpha(pixel).toLong()
                    weight += alpha
                    red += Color.red(pixel) * alpha
                    green += Color.green(pixel) * alpha
                    blue += Color.blue(pixel) * alpha
                }
                if (weight == 0L) continue
                fun channel(sum: Long) = ((sum + weight / 2) / weight).toInt()
                val paper = Color.rgb(channel(red), channel(green), channel(blue))
                val blend = if (y == image.height - 1 && row.any { it != paper }) {
                    feather(row, paper)
                } else null
                return PaperEdge(paper, blend)
            }
            return empty
        }

        // Expand the horizontal averaging window with depth. Prefix sums keep the work linear
        // in image width and avoid stretching individual pixels into vertical streaks.
        private fun feather(row: IntArray, paper: Int): Bitmap {
            val width = row.size
            val red = IntArray(width + 1)
            val green = IntArray(width + 1)
            val blue = IntArray(width + 1)
            for (x in row.indices) {
                val pixel = ColorUtils.compositeColors(row[x], paper)
                red[x + 1] = red[x] + Color.red(pixel)
                green[x + 1] = green[x] + Color.green(pixel)
                blue[x + 1] = blue[x] + Color.blue(pixel)
            }
            val pixels = IntArray(width * ROWS)
            for (y in 0 until ROWS) {
                val t = y.toFloat() / (ROWS - 1)
                val radius = (width * t * (.05f + t * .45f)).roundToInt()
                val fade = t * t * (3f - 2f * t)
                for (x in row.indices) {
                    val start = maxOf(0, x - radius)
                    val end = minOf(width, x + radius + 1)
                    val count = end - start
                    val local = Color.rgb(
                        (red[end] - red[start]) / count,
                        (green[end] - green[start]) / count,
                        (blue[end] - blue[start]) / count
                    )
                    pixels[y * width + x] = ColorUtils.blendARGB(local, paper, fade)
                }
            }
            return Bitmap.createBitmap(pixels, width, ROWS, Bitmap.Config.ARGB_8888)
        }
    }
}
