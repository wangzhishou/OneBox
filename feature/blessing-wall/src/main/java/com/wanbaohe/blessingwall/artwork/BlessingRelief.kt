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

package com.wanbaohe.blessingwall.artwork

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.ColorUtils
import kotlin.coroutines.coroutineContext
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

// Only the active detail page needs a relief. Thumbnails continue to use the original paths.
@Composable
internal fun rememberSvgRelief(
    document: ParsedSvgDocument?,
    scheme: ColorScheme,
    fillWhiteInlays: Boolean = false,
): ImageBitmap? {
    if (document == null || !LocalBlessingUseGlBackdrop.current) return null
    val primary = scheme.primary
    val dark = scheme.surface.luminance() < 0.5f
    return produceState<ImageBitmap?>(null, document, primary, dark, fillWhiteInlays) {
        value = withContext(Dispatchers.Default) {
            document.renderRelief(primary.toArgb(), dark, fillWhiteInlays)
        }
    }.value
}

private const val RESOLUTION = 640

// Shade once per palette. A broad convex silhouette and a smaller bevel on each colour
// boundary preserve fine faces, hands and fabric folds without rerasterising on every tap.
private suspend fun ParsedSvgDocument.renderRelief(
    tint: Int,
    dark: Boolean,
    fillWhiteInlays: Boolean,
): ImageBitmap {
    val n = RESOLUTION
    val bitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val scale = (n - 18f) / maxOf(viewBox.width, viewBox.height)
    canvas.translate(n * 0.5f, n * 0.5f)
    canvas.scale(scale, scale)
    canvas.translate(-viewBox.center.x, -viewBox.center.y)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    for (shape in shapes) {
        paint.color = shape.fillColor.toArgb()
        canvas.drawPath(shape.path.asAndroidPath(), paint)
    }
    val pixels = IntArray(n * n)
    bitmap.getPixels(pixels, 0, n, 0, 0, n, n)
    if (fillWhiteInlays) fillAngelInlays(pixels)
    val heights = FloatArray(pixels.size)
    val scratch = FloatArray(pixels.size)
    for (i in n until pixels.size - n) {
        val c = pixels[i]
        if (c ushr 24 == 0) continue
        heights[i] = 96f
        if (c == pixels[i - 1] && c == pixels[i + 1] && c == pixels[i - n] && c == pixels[i + n]) {
            scratch[i] = 42f
        }
    }
    coroutineContext.ensureActive()
    propagateDistance(heights)
    propagateDistance(scratch)
    for (i in heights.indices) {
        heights[i] = 3.0f * sqrt(heights[i]) + 1.08f * sqrt(scratch[i])
    }
    // Two separable box passes smooth medial ridges before taking the surface normals.
    repeat(2) {
        coroutineContext.ensureActive()
        blur(heights, scratch, 1, n)
        blur(scratch, heights, n, 1)
    }
    lightRelief(pixels, heights, tint, dark)
    // Feathered contact shadow only behind the silhouette, never a rectangular backing.
    coroutineContext.ensureActive()
    for (i in pixels.indices) scratch[i] = (pixels[i] ushr 24) / 255f
    blur(scratch, heights, 1, n)
    blur(heights, scratch, n, 1)
    for (i in 3 * n until pixels.size) {
        if (pixels[i] ushr 24 != 0) continue
        val alpha = (scratch[i - 3 * n] * 69f).toInt()
        pixels[i] = (alpha shl 24) or ((tint and 0x00fcfcfc) ushr 2)
    }
    bitmap.setPixels(pixels, 0, n, 0, 0, n, n)
    return bitmap.asImageBitmap()
}

private fun lightRelief(pixels: IntArray, heights: FloatArray, tint: Int, dark: Boolean) {
    val n = RESOLUTION
    for (i in n until pixels.size - n) {
        val c = pixels[i]
        if (c ushr 24 == 0) continue
        val x = (heights[i - 1] - heights[i + 1]) * 0.5f
        val y = (heights[i - n] - heights[i + n]) * 0.5f
        val z = 1f / sqrt(1f + x * x + y * y)
        val diffuse = ((0.76f - 0.42f * x - 0.50f * y) * z).coerceIn(0f, 1f)
        val half = ((0.94f - 0.218f * x - 0.26f * y) * z).coerceIn(0f, 1f)
        val fourth = half * half * half * half
        val gloss = fourth * fourth * fourth * fourth
        val pale = ((c and 255) / 255f).let { it * it }
        val shade = (if (dark) 0.56f else 0.60f) + 0.45f * diffuse - 0.067f * pale
        val edge = (1f - z) * (if (dark) 0.28f else 0.10f)
        val shine = gloss * (23f - 15f * pale)
        fun channel(shift: Int): Int {
            val pigment = (c ushr shift) and 255
            val reflection = (tint ushr shift) and 255
            return (pigment * shade + shine + edge * reflection).toInt().coerceIn(0, 255)
        }
        pixels[i] = (c and -0x1000000) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }
}

// The angel SVG uses white negative space for the feathers and robe. Fill only
// enclosed pockets below the halo. Exterior pixels must stay transparent.
private fun fillAngelInlays(pixels: IntArray) {
    val n = RESOLUTION
    val queue = IntArray(pixels.size)
    var start = 0
    var end = 0
    fun visit(i: Int) {
        if (i in pixels.indices && pixels[i] == 0) {
            pixels[i] = 1
            queue[end++] = i
        }
    }
    visit(0)
    while (start < end) {
        val i = queue[start++]
        visit(i - n)
        visit(i + n)
        visit(i - 1)
        visit(i + 1)
    }
    for (i in n until pixels.size - n) {
        if (pixels[i] == 1 || pixels[i] ushr 24 == 255) continue
        if (i / n < n / 7 && i % n in n / 3..2 * n / 3) continue
        // Back the anti-aliased interior edges too, without hardening the silhouette.
        if (pixels[i - 1] == 1 || pixels[i + 1] == 1 || pixels[i - n] == 1 || pixels[i + n] == 1) continue
        pixels[i] = ColorUtils.compositeColors(pixels[i], 0xfff6f4ef.toInt())
    }
    for (i in 0 until end) pixels[queue[i]] = 0
}

private fun propagateDistance(field: FloatArray) {
    val n = RESOLUTION
    for (step in intArrayOf(1, -1)) {
        val row = step * n
        val range = if (step > 0) n until field.size - n else field.size - n - 1 downTo n
        for (i in range) {
            if (field[i] == 0f) continue
            val axial = min(field[i - step], field[i - row]) + 1f
            val diagonal = min(field[i - row + step], field[i - row - step]) + 1.4142f
            field[i] = min(field[i], min(axial, diagonal))
        }
    }
}

private fun blur(src: FloatArray, dst: FloatArray, stride: Int, row: Int) {
    val radius = 5
    for (y in 0 until RESOLUTION) {
        var sum = 0f
        for (x in -radius until RESOLUTION) {
            val i = y * row + x * stride
            if (x + radius < RESOLUTION) sum += src[i + radius * stride]
            if (x > radius) sum -= src[i - (radius + 1) * stride]
            if (x >= 0) dst[i] = sum / (radius * 2 + 1)
        }
    }
}

internal fun Size.figureSize(onStage: Boolean, thumbnailHeight: Float = 0.64f): Float =
    if (onStage) min(width, height * 0.54f) * 0.85f else min(width * 0.98f, height * thumbnailHeight)

internal fun cachedFigure(
    document: ParsedSvgDocument?,
    relief: ImageBitmap?,
    left: Float,
    top: Float,
    size: Float,
): DrawScope.() -> Unit {
    if (relief != null) {
        val offset = IntOffset(left.roundToInt(), top.roundToInt())
        val extent = IntSize(size.roundToInt(), size.roundToInt())
        return { drawImage(relief, dstOffset = offset, dstSize = extent) }
    }
    val shapes = document?.buildCachedShapes(left, top, size, size).orEmpty()
    return { shapes.forEach { drawPath(path = it.path, color = it.fillColor) } }
}
