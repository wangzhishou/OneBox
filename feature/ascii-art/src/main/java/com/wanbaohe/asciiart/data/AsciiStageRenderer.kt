/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: ImageToolbox derivative, modified
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.asciiart.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.Typeface
import com.t8rin.ascii.Gradient
import com.t8rin.ascii.toMapper
import com.wanbaohe.asciiart.presentation.stage.AsciiColorMode
import com.wanbaohe.asciiart.presentation.stage.AsciiSampleGrid
import kotlin.math.roundToInt

internal object AsciiStageRenderer {

    const val MAX_GRID_COLS = 400
    private const val MAX_GRID_ROWS = 360
    private const val MAX_BITMAP_EDGE = 4096
    private const val MAX_BITMAP_PIXELS = 16_000_000

    fun sampleGrid(source: Bitmap, fontSize: Float): AsciiSampleGrid {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val rawCols = (w / fontSize.coerceIn(1f, 100f)).roundToInt().coerceIn(5, MAX_GRID_COLS)
        var cols = rawCols.coerceIn(5, minOf(MAX_GRID_COLS, w.coerceAtLeast(5)))
        var rows = (cols.toFloat() * h / w).roundToInt().coerceAtLeast(4)
        if (rows > MAX_GRID_ROWS) {
            cols = (cols * MAX_GRID_ROWS.toFloat() / rows).roundToInt().coerceAtLeast(5)
            rows = (cols.toFloat() * h / w).roundToInt().coerceIn(4, MAX_GRID_ROWS)
        }

        val scaled = downsampleTo(source, cols, rows)
        val pixels = IntArray(cols * rows)
        scaled.getPixels(pixels, 0, cols, 0, 0, cols, rows)
        if (scaled !== source) scaled.recycle()

        val luma = FloatArray(pixels.size)
        val colors = IntArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            luma[i] = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            colors[i] = Color.rgb(r, g, b)
        }
        return AsciiSampleGrid(
            cols = cols,
            rows = rows,
            luma = luma,
            colors = colors,
            sourceAspect = w.toFloat() / h.toFloat()
        )
    }

    fun buildLut(gradient: String): CharArray {
        val safe = gradient.ifEmpty { Gradient.NORMAL.value }
        val mapper = Gradient(safe).toMapper()
        return CharArray(256) { i ->
            mapper.mapToAscii(i / 255f).firstOrNull() ?: ' '
        }
    }

    fun mapCharacters(
        sample: AsciiSampleGrid,
        lut: CharArray,
        contrast: Float,
        invert: Boolean
    ): CharArray {
        val scale = 1f + (contrast.coerceIn(-50f, 50f) / 50f) * 1.2f
        val out = CharArray(sample.size)
        for (i in out.indices) {
            val raw = (sample.luma[i] - 0.5f) * scale + 0.5f
            val v = if (invert) 1f - raw else raw
            out[i] = lut[(v.coerceIn(0f, 1f) * 255f).roundToInt()]
        }
        return out
    }

    fun toPlainText(chars: CharArray, cols: Int, rows: Int): String {
        val sb = StringBuilder(rows * (cols + 1))
        for (r in 0 until rows) {
            if (r > 0) sb.append('\n')
            val offset = r * cols
            sb.append(chars, offset, cols)
        }
        return sb.toString()
    }

    fun previewCellSize(cols: Int): Int = (1280f / cols.coerceAtLeast(1)).coerceIn(3f, 10f).roundToInt()

    fun renderPreviewBitmap(
        sample: AsciiSampleGrid,
        chars: CharArray,
        colorMode: AsciiColorMode,
        inkColors: IntArray,
        cellPx: Int = previewCellSize(sample.cols)
    ): Bitmap = renderAsciiBitmap(
        sample = sample,
        chars = chars,
        colorMode = colorMode,
        inkColors = inkColors,
        cellW = cellPx,
        cellH = cellPx,
        backgroundArgb = Color.TRANSPARENT
    )

    fun renderAsciiBitmap(
        sample: AsciiSampleGrid,
        chars: CharArray,
        colorMode: AsciiColorMode,
        inkColors: IntArray,
        cellW: Int,
        cellH: Int,
        backgroundArgb: Int
    ): Bitmap {
        val effCellW = cellW.coerceIn(2, 64)
        val effCellH = cellH.coerceIn(2, 64)
        val outW = effCellW * sample.cols
        val outH = effCellH * sample.rows

        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        if (backgroundArgb != Color.TRANSPARENT) {
            canvas.drawColor(backgroundArgb)
        }

        fun isDitherBlock(ch: Char): Boolean = ch.code in 0x2580..0x259F

        val atlasChars = chars.filterNot { it == ' ' || isDitherBlock(it) }.toList().distinct().sorted()
        val atlas = if (atlasChars.isNotEmpty()) {
            Bitmap.createBitmap((atlasChars.size * effCellW).coerceAtLeast(1), effCellH, Bitmap.Config.ARGB_8888)
        } else {
            null
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = Typeface.MONOSPACE
            color = Color.WHITE
            textSize = effCellH * 1.12f
        }
        if (atlas != null) {
            val atlasCanvas = Canvas(atlas)
            val advance = textPaint.measureText("M")
            if (advance > 0.01f) {
                textPaint.textScaleX = (effCellW.toFloat() / advance).coerceIn(0.5f, 1.6f)
            }
            val fm = textPaint.fontMetrics
            val baseline = (effCellH - (fm.bottom - fm.top)) * 0.5f - fm.top
            atlasChars.forEachIndexed { index, ch ->
                atlasCanvas.drawText(ch.toString(), index * effCellW.toFloat(), baseline, textPaint)
            }
        }

        val lutIndex = HashMap<Char, Int>(atlasChars.size * 2)
        atlasChars.forEachIndexed { index, ch -> lutIndex[ch] = index }
        val filterCache = HashMap<Int, PorterDuffColorFilter>(512)
        val blockPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val srcRect = Rect(0, 0, effCellW, effCellH)
        val dstRect = Rect()
        val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        var pos = 0
        for (r in 0 until sample.rows) {
            val y0 = r * effCellH
            dstRect.top = y0
            dstRect.bottom = (y0 + effCellH).coerceAtMost(outH)
            for (c in 0 until sample.cols) {
                val ch = chars[pos]
                val x0 = c * effCellW
                if (x0 >= outW) {
                    pos++
                    continue
                }
                dstRect.left = x0
                dstRect.right = (x0 + effCellW).coerceAtMost(outW)
                val tintArgb = if (colorMode == AsciiColorMode.ThemeInk) {
                    val t = (1f - sample.luma[pos]).coerceIn(0f, 1f)
                    inkRampColor(inkColors, t)
                } else {
                    sample.colors[pos]
                }

                if (isDitherBlock(ch)) {
                    blockPaint.color = tintArgb
                    val wCell = dstRect.width()
                    val hCell = dstRect.height()
                    val halfW = dstRect.left + wCell / 2
                    val halfH = dstRect.top + hCell / 2
                    when (ch) {
                        '█' -> canvas.drawRect(dstRect, blockPaint)
                        '▓' -> {
                            canvas.drawRect(dstRect.left.toFloat(), dstRect.top.toFloat(), halfW.toFloat(), dstRect.bottom.toFloat(), blockPaint)
                            canvas.drawRect(halfW.toFloat(), dstRect.top.toFloat(), dstRect.right.toFloat(), halfH.toFloat(), blockPaint)
                            canvas.drawRect(halfW.toFloat(), halfH.toFloat(), dstRect.right.toFloat(), dstRect.bottom.toFloat(), blockPaint)
                        }
                        '▒' -> {
                            canvas.drawRect(dstRect.left.toFloat(), dstRect.top.toFloat(), halfW.toFloat(), halfH.toFloat(), blockPaint)
                            canvas.drawRect(halfW.toFloat(), halfH.toFloat(), dstRect.right.toFloat(), dstRect.bottom.toFloat(), blockPaint)
                        }
                        else -> {
                            // '░' and other light shade blocks -> one quadrant of 2x2 checker
                            canvas.drawRect(dstRect.left.toFloat(), dstRect.top.toFloat(), halfW.toFloat(), halfH.toFloat(), blockPaint)
                        }
                    }
                } else if (ch != ' ') {
                    val glyphIdx = lutIndex[ch] ?: 0
                    srcRect.left = glyphIdx * effCellW
                    srcRect.right = srcRect.left + effCellW
                    drawPaint.colorFilter = filterCache.getOrPut(tintArgb) {
                        PorterDuffColorFilter(tintArgb, PorterDuff.Mode.SRC_IN)
                    }
                    if (atlas != null) canvas.drawBitmap(atlas, srcRect, dstRect, drawPaint)
                }
                pos++
            }
        }
        atlas?.recycle()
        return result
    }

    suspend fun renderExportBitmap(
        sample: AsciiSampleGrid,
        chars: CharArray,
        colorMode: AsciiColorMode,
        inkColors: IntArray,
        targetWidth: Int,
        backgroundArgb: Int
    ): Bitmap {
        val cell = resolveExportCellPx(sample.cols, sample.rows, targetWidth)
        return renderAsciiBitmap(
            sample = sample,
            chars = chars,
            colorMode = colorMode,
            inkColors = inkColors,
            cellW = cell,
            cellH = cell,
            backgroundArgb = backgroundArgb
        )
    }

    fun naturalExportWidth(cols: Int): Int = (cols * 16).coerceIn(1280, 3200)

    fun resolveExportDimensions(cols: Int, rows: Int, requestedWidth: Int): Pair<Int, Int> {
        val cell = resolveExportCellPx(cols, rows, requestedWidth)
        return (cols * cell) to (rows * cell)
    }

    private fun resolveExportCellPx(cols: Int, rows: Int, requestedWidth: Int): Int {
        var cell = (requestedWidth.toFloat() / cols.coerceAtLeast(1)).roundToInt().coerceIn(2, 48)
        while (cell > 2 && (
                cols * cell > MAX_BITMAP_EDGE ||
                    rows * cell > MAX_BITMAP_EDGE ||
                    cols.toLong() * rows.toLong() * cell.toLong() * cell.toLong() > MAX_BITMAP_PIXELS
                )
        ) {
            cell--
        }
        return cell
    }

    private fun inkRampColor(colors: IntArray, t: Float): Int {
        if (colors.size < 3) return Color.rgb(40, 40, 50)
        val c0 = Color.valueOf(colors[2])
        val c1 = Color.valueOf(colors[1])
        val c2 = Color.valueOf(colors[0])
        return when {
            t < 0.5f -> blendColor(c0.red(), c0.green(), c0.blue(), c1.red(), c1.green(), c1.blue(), t * 2f)
            else -> blendColor(c1.red(), c1.green(), c1.blue(), c2.red(), c2.green(), c2.blue(), (t - 0.5f) * 2f)
        }
    }

    private fun blendColor(r0: Float, g0: Float, b0: Float, r1: Float, g1: Float, b1: Float, f: Float): Int {
        val t = f.coerceIn(0f, 1f)
        return Color.rgb(
            ((r0 + (r1 - r0) * t) * 255f).roundToInt().coerceIn(0, 255),
            ((g0 + (g1 - g0) * t) * 255f).roundToInt().coerceIn(0, 255),
            ((b0 + (b1 - b0) * t) * 255f).roundToInt().coerceIn(0, 255)
        )
    }

    private fun downsampleTo(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        var current = source
        var recycleCurrent = false
        while (current.width / 2 >= targetW && current.height / 2 >= targetH && current.width > targetW * 2) {
            val next = Bitmap.createScaledBitmap(current, (current.width / 2).coerceAtLeast(targetW), (current.height / 2).coerceAtLeast(targetH), true)
            if (recycleCurrent) current.recycle()
            current = next
            recycleCurrent = true
        }
        if (current.width == targetW && current.height == targetH) return current
        val out = Bitmap.createScaledBitmap(current, targetW, targetH, true)
        if (recycleCurrent && out !== current) current.recycle()
        return out
    }
}
