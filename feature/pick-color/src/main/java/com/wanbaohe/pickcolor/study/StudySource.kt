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
import androidx.palette.graphics.Palette
import com.t8rin.imagetoolbox.core.domain.model.ColorPalette
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal enum class Layout { JOURNAL, STRIP, CARDS, MAT }
internal enum class Paper { AUTO, DARK, LIGHT }
internal enum class Marks { HEX, DOT, NONE }
internal enum class Ratio(val widthOverHeight: Float?) {
    AUTO(null), PORTRAIT(3f / 4), STORY(9f / 16), SQUARE(1f)
}

internal data class Sample(
    val x: Float,
    val y: Float,
    val argb: Int,
    val locked: Boolean = false,
) {
    val hex = "#" + argb.toHexString(HexFormat.UpperCase).let {
        if (Color.alpha(argb) == 255) it.substring(2) else it
    }
    val rgb = "RGB  ${Color.red(argb)}  ${Color.green(argb)}  ${Color.blue(argb)}"
}

internal data class Study(
    val samples: List<Sample>,
    val percentages: List<Int>,
    val count: Int = 5,
    val title: String = "",
    val subtitle: String = "",
    val layout: Layout = Layout.JOURNAL,
    val paper: Paper = Paper.AUTO,
    val marks: Marks = Marks.HEX,
    val ratio: Ratio = Ratio.AUTO,
)

/** Coordinates always refer to the oriented source, never to a preview or a cropped view. */
internal class StudySource(
    val image: Bitmap,
    val palette: List<Int>,
    val automatic: List<Sample>,
    private val pixels: List<Lab>,
    val edge: PaperEdge,
) {
    fun at(x: Float, y: Float): Sample? {
        val col = (x * image.width).toInt().coerceIn(0, image.width - 1)
        val row = (y * image.height).toInt().coerceIn(0, image.height - 1)
        val color = image.getPixel(col, row)
        if (Color.alpha(color) == 0) return null
        return Sample((col + .5f) / image.width, (row + .5f) / image.height, color)
    }

    fun generate(count: Int = 5, seeds: List<Sample> = emptyList()): Study {
        val picked = seeds.toMutableList()
        for (point in automatic) {
            if (picked.size >= count) break
            if (picked.none { it.argb == point.argb }) picked.add(point)
        }
        picked.sortByDescending { Lab.of(it.argb).l }
        return Study(picked, percentages(picked), count)
    }

    // Largest remainders keep whole percentages and the strip in agreement.
    fun percentages(samples: List<Sample>): List<Int> {
        if (samples.isEmpty()) return emptyList()
        val centers = samples.map { Lab.of(it.argb) }
        val totals = IntArray(samples.size)
        for (pixel in pixels) {
            var nearest = 0
            var distance = Float.MAX_VALUE
            for (i in centers.indices) {
                val d = pixel.distance(centers[i])
                if (d < distance) {
                    nearest = i
                    distance = d
                }
            }
            totals[nearest]++
        }
        val result = totals.map { it * 100 / pixels.size }.toMutableList()
        val order = totals.indices.sortedByDescending { totals[it] * 100 % pixels.size }
        repeat(100 - result.sum()) { result[order[it]]++ }
        return result
    }
}

/** Oklab in sRGB. Convert the small sampling grid once, outside the gesture path. */
internal class Lab(val l: Float, private val a: Float, private val b: Float) {
    fun distance(other: Lab): Float {
        val dl = l - other.l
        val da = a - other.a
        val db = b - other.b
        return dl * dl + da * da + db * db
    }

    val chroma get() = sqrt(a * a + b * b)

    companion object {
        private val linear = FloatArray(256) { value ->
            val v = value / 255f
            if (v <= .04045f) v / 12.92f else ((v + .055f) / 1.055f).pow(2.4f)
        }

        fun of(argb: Int): Lab {
            val r = linear[Color.red(argb)]
            val g = linear[Color.green(argb)]
            val b = linear[Color.blue(argb)]
            val l = cbrt(.41222147f * r + .53633254f * g + .05144599f * b)
            val m = cbrt(.21190350f * r + .68069955f * g + .10739696f * b)
            val s = cbrt(.08830246f * r + .28171884f * g + .62997870f * b)
            return Lab(
                .21045426f * l + .79361779f * m - .00407205f * s,
                1.9779985f * l - 2.4285922f * m + .4505937f * s,
                .02590404f * l + .78277177f * m - .80867577f * s
            )
        }
    }
}

internal class ColorStudyService @Inject constructor() {
    private class Candidate(val lab: Lab, val population: Int)

    fun analyze(bitmap: Bitmap): StudySource {
        val scale = minOf(1f, 180f / max(bitmap.width, bitmap.height))
        val w = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val grid = IntArray(w * h)
        val xs = FloatArray(grid.size)
        val ys = FloatArray(grid.size)
        val row = IntArray(bitmap.width)
        var size = 0

        fun sample(x: Int, y: Int) {
            if (Color.alpha(row[x]) == 0) return
            xs[size] = (x + .5f) / bitmap.width
            ys[size] = (y + .5f) / bitmap.height
            grid[size++] = row[x]
        }

        // Read actual source pixels. Resampling a bitmap can shift a marker across a sharp edge.
        for (j in 0 until h) {
            val y = ((j + .5f) * bitmap.height / h).toInt()
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (i in 0 until w) sample(((i + .5f) * bitmap.width / w).toInt(), y)
        }
        if (size == 0) {
            // Very sparse transparent artwork can fall entirely between grid lines.
            scan@ for (y in 0 until bitmap.height) {
                bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
                for (x in row.indices) {
                    sample(x, y)
                    if (size == grid.size) break@scan
                }
            }
        }
        if (size == 0) return StudySource(bitmap, emptyList(), emptyList(), emptyList(), PaperEdge.empty)
        val edge = PaperEdge.read(bitmap, row)
        val pixels = List(size) { Lab.of(grid[it]) }
        val compact = Bitmap.createBitmap(grid, size, 1, Bitmap.Config.ARGB_8888)
        val candidates = try {
            Palette.from(compact).clearFilters().resizeBitmapArea(-1)
                .maximumColorCount(ColorPalette.MAX_COLORS).generate().swatches
                .sortedByDescending { it.population }
                .map { Candidate(Lab.of(it.rgb), it.population) }
        } finally {
            compact.recycle()
        }
        val chosen = choose(candidates)
        val penalty = FloatArray(size) { i ->
            val x = xs[i]
            val y = ys[i]
            val edge = max(0f, .1f - minOf(minOf(x, y), minOf(1f - x, 1f - y)))
            edge * .035f + (if (y < .25f && x < .65f) .0012f else 0f) +
                (abs(x - .5f) + abs(y - .5f)) * .00008f
        }
        val anchors = mutableMapOf<Candidate, Sample>()
        for (target in chosen + (candidates - chosen.toSet())) {
            var best = Float.MAX_VALUE
            var index = 0
            for (i in pixels.indices) {
                val cost = pixels[i].distance(target.lab) + penalty[i]
                if (cost < best) {
                    best = cost
                    index = i
                }
            }
            anchors[target] = Sample(xs[index], ys[index], grid[index])
            // Prefer separated markers within similarly coloured regions.
            if (target in chosen) {
                for (i in pixels.indices) {
                    val dx = (xs[i] - xs[index]) * w / max(w, h)
                    val dy = (ys[i] - ys[index]) * h / max(w, h)
                    val overlap = max(0f, 1f - (dx * dx + dy * dy) / .042f)
                    penalty[i] += .009f * overlap * overlap
                }
            }
        }
        return StudySource(
            image = bitmap,
            palette = candidates.map { anchors.getValue(it).argb }.distinct(),
            automatic = chosen.map { anchors.getValue(it) },
            pixels = pixels,
            edge = edge
        )
    }

    private fun choose(candidates: List<Candidate>): List<Candidate> {
        val first = candidates.firstOrNull() ?: return emptyList()
        val selected = mutableListOf(first)
        while (selected.size < 8) {
            val next = candidates.maxByOrNull { candidate ->
                val distance = selected.minOf { it.lab.distance(candidate.lab) }
                val weight = sqrt(candidate.population.toFloat() / first.population)
                distance * (.25f + weight + candidate.lab.chroma)
            } ?: break
            if (selected.any { it.lab.distance(next.lab) < .0009f }) break
            selected.add(next)
        }
        return selected
    }
}
