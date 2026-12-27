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
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/** All geometry, including hit testing, uses the same 1080-unit artboard. */
internal class StudyLayout(image: Bitmap, val study: Study) {
    val width = 1080f
    private val inset = if (study.layout == Layout.MAT) 68f else 0f
    private val photoRatio = image.height.toFloat() / image.width
    val heading = study.title.isNotBlank() || study.subtitle.isNotBlank()
    val columns = when {
        study.layout == Layout.CARDS -> when (val count = study.samples.size) {
            6 -> 3
            7, 8 -> 4
            else -> count.coerceAtLeast(1)
        }
        study.ratio == Ratio.SQUARE && study.samples.size > 4 -> 2
        study.ratio == Ratio.PORTRAIT && study.samples.size > 6 -> 2
        else -> 1
    }
    val cellHeight = if (study.layout == Layout.CARDS) 158f else 92f
    val footerHeight = if (study.layout == Layout.STRIP) 118f
        else 116f + cellHeight * ceil(study.samples.size.toFloat() / columns)
    val showHeadingOnPhoto = heading && study.layout == Layout.JOURNAL &&
        width * photoRatio >= 290f && (study.ratio.widthOverHeight?.let { width / it - footerHeight } ?: 290f) >= 290f
    val titleSpace = if (heading && !showHeadingOnPhoto) 168f else 0f
    val height = study.ratio.widthOverHeight?.let { width / it }
        ?: (photoRatio * (width - 2 * inset) + inset + footerHeight + titleSpace).coerceIn(560f, 4320f)
    val footer = height - footerHeight
    val photo = run {
        val top = inset + titleSpace
        val areaHeight = (footer - top).coerceAtLeast(1f)
        val w = min(width - inset * 2, areaHeight / photoRatio)
        val h = w * photoRatio
        val l = (width - w) / 2
        val t = top + (areaHeight - h) / 2
        RectF(l, t, l + w, t + h)
    }
    val cellWidth = (width - 104f) / columns
    val rowsTop = footer + 82f
    fun centerX(p: Sample) = photo.left + p.x * photo.width()
    fun centerY(p: Sample) = photo.top + p.y * photo.height()

    fun rowAt(x: Float, y: Float): Int? {
        if (study.layout == Layout.STRIP || y < rowsTop || x !in 52f..width - 52f) return null
        val index = ((y - rowsTop) / cellHeight).toInt() * columns + ((x - 52f) / cellWidth).toInt()
        return index.takeIf { it in study.samples.indices }
    }

    fun outputSize(requestedWidth: Int): Pair<Int, Int> {
        val w = min(requestedWidth, (4608 * width / height).toInt())
        return w to (w * height / width).roundToInt()
    }
}

/** Paper and ink belong to the artwork. Activity theme changes never recolour a saved photo. */
internal class StudyRenderer(
    private val source: StudySource,
    private val study: Study,
) {
    val layout = StudyLayout(source.image, study)
    private val paper = when (study.paper) {
        Paper.AUTO -> source.edge.color
        Paper.DARK -> tintedPaper(Color.BLACK, .15f)
        Paper.LIGHT -> tintedPaper(Color.WHITE, .065f)
    }
    private val feather = source.edge.feather.takeIf { study.paper == Paper.AUTO }
    private val extension = RectF(layout.photo).apply {
        top = bottom
        bottom += 72f
    }
    private val ink = if (ColorUtils.calculateContrast(Color.WHITE, paper) >=
        ColorUtils.calculateContrast(Color.BLACK, paper)) Color.WHITE else Color.BLACK
    private val muted = ColorUtils.blendARGB(ink, paper, .24f)
        .takeIf { ColorUtils.calculateContrast(it, paper) >= 4.5 } ?: ink
    private val selection = ColorUtils.blendARGB(paper, ink, .13f)
    private val selectedInk = if (ColorUtils.calculateContrast(ink, selection) >= 4.5) ink
        else if (ink == Color.WHITE) Color.BLACK else Color.WHITE

    private fun tintedPaper(base: Int, amount: Float): Int {
        val tint = source.palette.firstOrNull() ?: return base
        return ColorUtils.blendARGB(base, ColorUtils.setAlphaComponent(tint, 255), amount)
    }

    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val mono = Typeface.MONOSPACE
    private val heading = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    private val italic = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
    private val marks = List(study.samples.size) { RectF() }
    private val titleBounds = RectF()
    private var titleShade: android.graphics.RadialGradient? = null
    private val photoPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val swatchOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = ColorUtils.blendARGB(paper, ink, .36f)
    }
    private val needsOutline = study.samples.map { ColorUtils.calculateContrast(it.argb, paper) < 1.35 }
    private val labels = study.percentages.map { "$it%" }

    fun render(width: Int): Bitmap {
        val (w, h) = layout.outputSize(width)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(w / layout.width, h / layout.height)
        draw(canvas)
        return bitmap
    }

    fun draw(canvas: Canvas, selected: Int = -1, moving: Sample? = null) = with(layout) {
        paint.color = paper
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, width, height, paint)
        feather?.let { canvas.drawBitmap(it, null, extension, photoPaint) }
        canvas.drawBitmap(source.image, null, photo, photoPaint)
        titleBounds.setEmpty()
        if (heading) drawHeading(canvas)
        if (study.marks != Marks.NONE) drawMarks(canvas, selected, moving)
        drawFooter(canvas, selected, moving)
    }

    private fun text(
        canvas: Canvas, value: String, x: Float, baseline: Float, size: Float,
        color: Int, font: Typeface = mono, maxWidth: Float = Float.MAX_VALUE,
    ) {
        paint.style = Paint.Style.FILL
        paint.typeface = font
        paint.textSize = size
        paint.color = color
        val line = if (paint.measureText(value) <= maxWidth) value
            else TextUtils.ellipsize(value, paint, maxWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(line, x, baseline, paint)
    }

    private fun drawHeading(canvas: Canvas) = with(layout) {
        val overlay = showHeadingOnPhoto
        val top = if (overlay) photo.top + 26f else 12f
        val x = 54f
        val color = if (overlay) Color.WHITE else ink
        val words = this@StudyRenderer.study.title.trim()
        val split = overlay && photo.height() > 730f && words.length <= 18 && words.count { it == ' ' } == 1
        val size = if (split) 112f else 78f
        val first = if (split) words.substringBefore(' ') else words
        val line = if (split) words.substringAfter(' ') else ""
        val caption = this@StudyRenderer.study.subtitle.trim()
        val bottom = top + (if (first.isEmpty()) 0f else size) + (if (split) 102f else 0f) +
            (if (caption.isEmpty()) 0f else 56f) + 20f
        if (overlay) {
            paint.typeface = this@StudyRenderer.heading
            paint.textSize = size
            val extent = maxOf(paint.measureText(first), paint.measureText(line), caption.length * 34f)
            titleBounds.set(0f, photo.top, (extent + 108f).coerceAtMost(width), bottom + 24f)
            val radius = maxOf(titleBounds.width(), titleBounds.height()) * 1.65f
            paint.shader = titleShade ?: android.graphics.RadialGradient(
                0f, photo.top, radius,
                Color.argb(200, 0, 0, 0), Color.TRANSPARENT, android.graphics.Shader.TileMode.CLAMP
            ).also { shade ->
                // The title scrim must reach zero opacity before the sampled edge.
                if (radius > photo.height()) {
                    shade.setLocalMatrix(Matrix().apply {
                        setScale(1f, photo.height() / radius, 0f, photo.top)
                    })
                }
                titleShade = shade
            }
            canvas.drawRect(0f, photo.top, width, photo.bottom, paint)
            paint.shader = null
        }
        if (first.isNotEmpty()) text(canvas, first, x, top + size, size, color, this@StudyRenderer.heading, width - x * 2)
        if (split) text(canvas, line, x, top + size + 102f, size, color, italic, width - x * 2)
        if (caption.isNotEmpty()) text(canvas, caption, x, bottom - 20f, 34f, color, mono, width - x * 2)
    }

    private fun drawMarks(canvas: Canvas, selected: Int, moving: Sample?) = with(layout) {
        for (mark in marks) mark.setEmpty()
        study.samples.forEachIndexed { index, original ->
            val point = if (index == selected && moving != null) moving else original
            val x = centerX(point)
            val y = centerY(point)
            val active = index == selected
            paint.style = Paint.Style.STROKE
            paint.color = Color.BLACK
            paint.strokeWidth = 8f
            canvas.drawCircle(x, y, if (active) 33f else 20f, paint)
            paint.strokeWidth = 4.5f
            paint.color = Color.WHITE
            canvas.drawCircle(x, y, if (active) 33f else 20f, paint)
            paint.style = Paint.Style.FILL
            if (study.marks == Marks.HEX || active) {
                val tag = marks[index]
                if (locateTag(tag, x, y, if (point.hex.length == 7) 174f else 212f, index, selected, moving)) {
                    paint.color = Color.argb(207, 0, 0, 0)
                    canvas.drawRoundRect(tag, 27f, 27f, paint)
                    text(canvas, point.hex, tag.left + 18f, tag.top + 39f, 32f, Color.WHITE)
                }
            }
        }
    }

    private fun locateTag(tag: RectF, x: Float, y: Float, w: Float, index: Int, selected: Int, moving: Sample?): Boolean {
        for (side in 0..3) {
            val left = when (side) {
                0 -> x + 42f
                1 -> x - w - 42f
                else -> x - w * .5f
            }
            val top = when (side) {
                2 -> y - 96f
                3 -> y + 40f
                else -> y - 28f
            }
            tag.set(left, top, left + w, top + 56f)
            if (left < 10f || tag.right > layout.width - 10f || top < 8f || tag.bottom > layout.footer - 6f) continue
            if (RectF.intersects(tag, titleBounds) || (0 until index).any { RectF.intersects(tag, marks[it]) }) continue
            if (study.samples.indices.none { i ->
                val point = if (i == selected && moving != null) moving else study.samples[i]
                val px = layout.centerX(point)
                val py = layout.centerY(point)
                px > left - 30f && px < tag.right + 30f && py > top - 30f && py < tag.bottom + 30f
            }) return true
        }
        tag.setEmpty()
        return false
    }

    private fun drawFooter(canvas: Canvas, selected: Int, moving: Sample?) = with(layout) {
        val strip = study.layout == Layout.STRIP
        val stripBottom = footer + if (strip) 90f else 62f
        var start = 52f
        study.samples.forEachIndexed { i, original ->
            val point = if (i == selected && moving != null) moving else original
            val end = start + study.percentages[i] * (width - 104f) / 100f
            val outline = if (i == selected && moving != null) {
                ColorUtils.calculateContrast(point.argb, paper) < 1.35
            } else needsOutline[i]
            paint.color = point.argb
            canvas.drawRect(start, footer + 28f, end, stripBottom, paint)
            if (outline && end > start) {
                canvas.drawRect(start, footer + 28f, end, stripBottom, swatchOutline)
            }
            start = end
            if (!strip) {
                val left = 52f + i % columns * cellWidth
                val top = rowsTop + i / columns * cellHeight
                val card = study.layout == Layout.CARDS
                val textColor = if (selected == i) selectedInk else ink
                val detailColor = if (selected == i) selectedInk else muted
                if (selected == i) {
                    paint.color = selection
                    canvas.drawRoundRect(left - 10f, top, left + cellWidth - 2f, top + cellHeight, 16f, 16f, paint)
                }
                paint.color = point.argb
                val right = if (card) left + cellWidth - 16f else left + 68f
                canvas.drawRoundRect(left, top + 12f, right, top + 80f, 13f, 13f, paint)
                if (outline) canvas.drawRoundRect(left, top + 12f, right, top + 80f, 13f, 13f, swatchOutline)
                if (card) {
                    text(canvas, point.hex, left, top + 126f, if (columns == 5) 32f else 34f, textColor)
                } else if (columns == 2) {
                    text(canvas, point.hex, left + 86f, top + 41f, 37f, textColor)
                    text(canvas, point.rgb, left + 86f, top + 77f, 27f, detailColor)
                    text(canvas, labels[i], left + 358f, top + 41f, 33f, textColor)
                } else {
                    text(canvas, point.hex, left + 100f, top + 59f, 41f, textColor)
                    text(canvas, point.rgb, left + 360f, top + 58f, 33f, detailColor)
                    paint.textSize = 38f
                    text(canvas, labels[i], width - 52f - paint.measureText(labels[i]), top + 58f, 38f, textColor)
                }
            }
        }
    }
}
