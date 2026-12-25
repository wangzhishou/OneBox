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

package com.wanbaohe.minesweeper.screen

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.wanbaohe.engine.android.tilestage.GlTileAtlas
import com.wanbaohe.engine.android.tilestage.bakeTextGlyphAtlas
import com.wanbaohe.minesweeper.logic.Cell
import kotlin.math.cos
import kotlin.math.sin

const val GLYPH_FLAG_INDEX = 8
const val GLYPH_MINE_INDEX = 9
const val GLYPH_WRONG_FLAG_INDEX = 10

fun mixStageColor(a: Color, b: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = 1f
    )
}

fun numberColor(count: Int, isDark: Boolean): Color = when (count) {
    1 -> if (isDark) Color(0xFF7FB3FF) else Color(0xFF1D5FD6)
    2 -> if (isDark) Color(0xFF5CD699) else Color(0xFF18864B)
    3 -> if (isDark) Color(0xFFFF7A85) else Color(0xFFD93848)
    4 -> if (isDark) Color(0xFFB699FF) else Color(0xFF6D3FD1)
    5 -> if (isDark) Color(0xFFFFB066) else Color(0xFFC2610A)
    6 -> if (isDark) Color(0xFF4FE0EB) else Color(0xFF0E8794)
    7 -> if (isDark) Color(0xFFFF8FCC) else Color(0xFFC22E7D)
    else -> if (isDark) Color(0xFFCFD8DC) else Color(0xFF455A64)
}

fun createKeycapGlyphAtlas(): GlTileAtlas {
    val glyphs = List(16) { index -> if (index < 8) (index + 1).toString() else "" }
    return bakeTextGlyphAtlas(
        glyphs = glyphs,
        cols = 4,
        rows = 4,
        atlasSizePx = 512,
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD),
        customDrawer = { canvas, index, cellSize, paint ->
            when (index) {
                GLYPH_FLAG_INDEX -> {
                    drawFlagGlyph(canvas, cellSize * 0.5f, cellSize * 0.5f, cellSize, paint)
                    true
                }
                GLYPH_MINE_INDEX -> {
                    drawMineGlyph(canvas, cellSize * 0.5f, cellSize * 0.5f, cellSize, paint)
                    true
                }
                GLYPH_WRONG_FLAG_INDEX -> {
                    drawWrongFlagGlyph(canvas, cellSize * 0.5f, cellSize * 0.5f, cellSize, paint)
                    true
                }
                else -> false
            }
        }
    )
}

private fun drawFlagGlyph(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    size: Float,
    paint: Paint
) {
    val white = android.graphics.Color.WHITE
    paint.reset()
    paint.isAntiAlias = true
    paint.color = white
    paint.style = Paint.Style.FILL

    paint.alpha = 150
    canvas.drawOval(
        RectF(
            cx - size * 0.26f,
            cy + size * 0.23f,
            cx + size * 0.26f,
            cy + size * 0.33f
        ),
        paint
    )
    paint.alpha = 255

    paint.style = Paint.Style.STROKE
    paint.strokeWidth = size * 0.06f
    paint.strokeCap = Paint.Cap.ROUND
    canvas.drawLine(
        cx - size * 0.12f,
        cy - size * 0.30f,
        cx - size * 0.12f,
        cy + size * 0.27f,
        paint
    )
    canvas.drawCircle(cx - size * 0.12f, cy - size * 0.31f, size * 0.04f, Paint(paint).apply {
        style = Paint.Style.FILL
    })

    paint.style = Paint.Style.FILL
    val path = Path().apply {
        moveTo(cx - size * 0.09f, cy - size * 0.27f)
        quadTo(
            cx + size * 0.08f,
            cy - size * 0.31f,
            cx + size * 0.25f,
            cy - size * 0.19f
        )
        lineTo(cx + size * 0.16f, cy - size * 0.11f)
        lineTo(cx + size * 0.25f, cy - size * 0.02f)
        quadTo(
            cx + size * 0.06f,
            cy + size * 0.03f,
            cx - size * 0.09f,
            cy - size * 0.04f
        )
        close()
    }
    canvas.drawPath(path, paint)
}

private fun drawMineGlyph(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    size: Float,
    paint: Paint
) {
    paint.reset()
    paint.isAntiAlias = true
    paint.color = android.graphics.Color.WHITE
    paint.style = Paint.Style.STROKE
    paint.strokeCap = Paint.Cap.ROUND
    paint.strokeWidth = size * 0.075f

    for (i in 0 until 8) {
        val angle = (Math.PI / 4.0 * i)
        val inner = size * 0.18f
        val outer = size * 0.35f
        canvas.drawLine(
            (cx + cos(angle) * inner).toFloat(),
            (cy + sin(angle) * inner).toFloat(),
            (cx + cos(angle) * outer).toFloat(),
            (cy + sin(angle) * outer).toFloat(),
            paint
        )
    }

    paint.style = Paint.Style.FILL
    canvas.drawCircle(cx, cy, size * 0.245f, paint)
    canvas.drawRect(
        cx - size * 0.055f,
        cy - size * 0.31f,
        cx + size * 0.055f,
        cy - size * 0.22f,
        paint
    )
}

private fun drawWrongFlagGlyph(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    size: Float,
    paint: Paint
) {
    paint.reset()
    paint.isAntiAlias = true
    paint.color = android.graphics.Color.WHITE
    paint.style = Paint.Style.STROKE
    paint.strokeCap = Paint.Cap.ROUND
    paint.strokeWidth = size * 0.105f
    val d = size * 0.22f
    canvas.drawLine(cx - d, cy - d, cx + d, cy + d, paint)
    canvas.drawLine(cx - d, cy + d, cx + d, cy - d, paint)
}

fun renderBoardShareBitmap(
    board: List<List<Cell>>,
    colorScheme: ColorScheme,
    isDark: Boolean
): android.graphics.Bitmap {
    val rows = board.size.coerceAtLeast(1)
    val cols = board.firstOrNull()?.size?.coerceAtLeast(1) ?: 1
    val cellPx = 96f
    val gapPx = 10f
    val padPx = 36f
    val width = (padPx * 2 + cols * cellPx + (cols - 1) * gapPx).toInt()
    val height = (padPx * 2 + rows * cellPx + (rows - 1) * gapPx).toInt()
    val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.color = colorScheme.surface.toArgb()
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    paint.color = colorScheme.surfaceContainerLow.toArgb()
    canvas.drawRoundRect(8f, 8f, width - 8f, height - 8f, 36f, 36f, paint)

    val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = cellPx * 0.56f
    }
    val fm = capPaint.fontMetrics
    val baselineOffset = -(fm.ascent + fm.descent) * 0.5f
    val radius = cellPx * 0.20f
    val unrevealedA = mixStageColor(colorScheme.primaryContainer, colorScheme.surfaceContainerHigh, 0.25f)
    val unrevealedB = mixStageColor(colorScheme.secondaryContainer, colorScheme.surfaceContainerHigh, 0.25f)
    val wellColor = mixStageColor(colorScheme.surfaceContainer, colorScheme.primaryContainer, 0.14f)

    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val cell = board.getOrNull(r)?.getOrNull(c) ?: continue
            val left = padPx + c * (cellPx + gapPx)
            val top = padPx + r * (cellPx + gapPx)
            val rect = RectF(left, top, left + cellPx, top + cellPx)
            val cx = left + cellPx * 0.5f
            val cy = top + cellPx * 0.5f

            when {
                cell.isWrongFlag -> {
                    paint.color = mixStageColor(colorScheme.errorContainer, colorScheme.error, 0.2f).toArgb()
                    canvas.drawRoundRect(rect, radius, radius, paint)
                    drawWrongFlagGlyph(canvas, cx, cy, cellPx * 0.82f, paint)
                }
                cell.isRevealed && cell.isMine -> {
                    paint.color = (if (cell.isDetonatedMine) {
                        mixStageColor(colorScheme.errorContainer, colorScheme.error, 0.22f)
                    } else {
                        mixStageColor(colorScheme.surfaceContainer, colorScheme.errorContainer, 0.6f)
                    }).toArgb()
                    canvas.drawRoundRect(rect, radius, radius, paint)
                    drawMineGlyph(canvas, cx, cy, cellPx * 0.82f, paint)
                }
                cell.isRevealed -> {
                    paint.color = wellColor.toArgb()
                    canvas.drawRoundRect(rect, radius, radius, paint)
                    if (cell.neighborMines in 1..8) {
                        capPaint.color = numberColor(cell.neighborMines, isDark).toArgb()
                        canvas.drawText(cell.neighborMines.toString(), cx, cy + baselineOffset, capPaint)
                    }
                }
                cell.isFlagged -> {
                    paint.color = mixStageColor(colorScheme.tertiaryContainer, colorScheme.tertiary, 0.28f).toArgb()
                    canvas.drawRoundRect(rect, radius, radius, paint)
                    drawFlagGlyph(canvas, cx, cy, cellPx * 0.82f, paint)
                }
                else -> {
                    paint.color = (if ((r + c) % 2 == 0) unrevealedA else unrevealedB).toArgb()
                    canvas.drawRoundRect(rect, radius, radius, paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2.5f
                    paint.color = colorScheme.outlineVariant.toArgb()
                    canvas.drawRoundRect(rect, radius, radius, paint)
                    paint.style = Paint.Style.FILL
                }
            }
        }
    }
    return bitmap
}
