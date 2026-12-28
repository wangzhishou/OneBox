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

package com.wanbaohe.decisionwheel.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.widget.other.computeWheelSectorRanges
import com.wanbaohe.decisionwheel.component.WheelOption
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 离线烘焙 3D 决策转盘 1024×1024 高分盘面纹理（RGBA8）。
 *
 * - 利用 Android 原生字体与抗锯齿 Canvas 一次性生成，旋转期每帧 0 CPU 文字重绘；
 * - 全量 21 种语言（中/英/日/韩/阿 RTL/泰等）刀锋锐利，0 额外字体库体积；
 * - 径向向心优雅排版，沿扇区角平分线排布在 [0.29R .. 0.87R]，充分利用半径长度；
 * - HCT 柔釉调和 + 极细刻槽分隔 + 已移除扇区斜纹低对比灰阶。
 */
internal object WheelDialTextureBaker {

    private const val TEX_SIZE = 1024

    fun bakeDialTexturePayload(
        options: List<WheelOption>,
        isDark: Boolean,
        removedBaseColor: Color,
    ): ByteArray {
        val bitmap = Bitmap.createBitmap(TEX_SIZE, TEX_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = TEX_SIZE * 0.5f
        val cy = TEX_SIZE * 0.5f
        val radius = TEX_SIZE * 0.5f
        // Overscan arc by 16px beyond circle radius so mipmapping near rim never bleeds transparent black
        val overscan = 16f
        val oval = RectF(-overscan, -overscan, TEX_SIZE + overscan, TEX_SIZE + overscan)

        val ranges = computeWheelSectorRanges(options.map { it.weight })

        val sectorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.0f
            color = if (isDark) 0x2EFFFFFF else 0x18000000
        }
        val hatchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.0f
            color = if (isDark) 0x22FFFFFF else 0x1A000000
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isSubpixelText = true
        }

        val removedArgb = removedBaseColor.toArgb()

        options.forEachIndexed { index, option ->
            val range = ranges.getOrNull(index) ?: return@forEachIndexed
            val startAngle = range.startOffsetDeg - 90f
            val sweepAngle = range.sweepDeg
            if (sweepAngle <= 0f) return@forEachIndexed

            val bgColor = if (option.enabled) {
                ColorGenerator.harmonizeSectorForTheme(option.color, isDark)
            } else {
                removedBaseColor
            }
            val bgArgb = if (option.enabled) bgColor.toArgb() else removedArgb
            // Crystal-glass translucency (~42% opacity) encoded cleanly in alpha channel
            // while radial text stays ~99% opaque so the 3D glass shader can distinguish ink from glass.
            val sectorAlpha = if (option.enabled) 108 else 80
            val bgTranslucent = (bgArgb and 0x00FFFFFF) or (sectorAlpha shl 24)

            // Subtle optical glaze radial gradient (pure theme hue preserved; slightly richer near outer crystal rim)
            val innerColor = ColorGenerator.changeM3HCT(bgColor, tone = if (isDark) 2.5f else 2.2f).toArgb()
            val edgeColor = ColorGenerator.changeM3HCT(bgColor, tone = if (isDark) -2.5f else -3.0f).toArgb()
            val innerTranslucent = (innerColor and 0x00FFFFFF) or (sectorAlpha shl 24)
            val edgeTranslucent = (edgeColor and 0x00FFFFFF) or (sectorAlpha shl 24)
            sectorPaint.shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(innerTranslucent, bgTranslucent, edgeTranslucent),
                floatArrayOf(0.0f, 0.65f, 1.0f),
                Shader.TileMode.CLAMP
            )
            canvas.drawArc(oval, startAngle, sweepAngle, true, sectorPaint)

            // Subtle diagonal matte hatch on removed options
            if (!option.enabled) {
                canvas.save()
                val clipPath = Path().apply {
                    moveTo(cx, cy)
                    arcTo(oval, startAngle, sweepAngle)
                    close()
                }
                canvas.clipPath(clipPath)
                val step = 28f
                var offset = -TEX_SIZE.toFloat()
                while (offset < TEX_SIZE * 2f) {
                    canvas.drawLine(offset, 0f, offset + TEX_SIZE, TEX_SIZE.toFloat(), hatchPaint)
                    offset += step
                }
                canvas.restore()
            }

            // Engraved hairline radial divider
            val startRad = Math.toRadians(startAngle.toDouble())
            canvas.drawLine(
                cx,
                cy,
                cx + radius * cos(startRad).toFloat(),
                cy + radius * sin(startRad).toFloat(),
                groovePaint
            )

            // Radial inward typography along sector bisector (high alpha for crisp contrast)
            val midAngleDeg = startAngle + sweepAngle * 0.5f
            val textColor = ColorGenerator.contentColorFor(bgColor)
            val textAlpha = if (option.enabled) 250 else 160
            textPaint.color = (textColor.toArgb() and 0x00FFFFFF) or (textAlpha shl 24)
            textPaint.isStrikeThruText = !option.enabled

            val innerR = radius * 0.30f
            val outerR = radius * 0.86f
            val radialSpan = outerR - innerR
            val centerR = (innerR + outerR) * 0.5f
            val arcAtMid = (sweepAngle / 360f * 2.0 * Math.PI * (radius * 0.54f)).toFloat()

            var textSizePx = min(52f, arcAtMid * 0.50f).coerceIn(22f, 52f)
            textPaint.textSize = textSizePx
            val minTextPx = 22f
            while (textSizePx > minTextPx && textPaint.measureText(option.name) > radialSpan) {
                textSizePx -= 2f
                textPaint.textSize = textSizePx
            }
            val displayLabel = ellipsize(option.name, textPaint, radialSpan)

            // Left half (midAngleDeg in 90°..270°): flip 180° so resting labels read naturally left-to-right
            val normMid = ((midAngleDeg % 360f) + 360f) % 360f
            val flipLeftHalf = normMid > 90f && normMid < 270f

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(midAngleDeg)
            if (flipLeftHalf) {
                canvas.rotate(180f)
            }
            val fm = textPaint.fontMetrics
            val baselineOffset = -(fm.ascent + fm.descent) * 0.5f
            val drawX = if (flipLeftHalf) -centerR else centerR
            canvas.drawText(displayLabel, drawX, baselineOffset, textPaint)
            canvas.restore()
        }

        return packRgbaPayload(bitmap).also { bitmap.recycle() }
    }

    private fun ellipsize(label: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || paint.measureText(label) <= maxWidth) return label
        val ellipsis = "…"
        val ew = paint.measureText(ellipsis)
        if (ew > maxWidth) return ellipsis
        var end = label.length
        while (end > 0 && paint.measureText(label, 0, end) + ew > maxWidth) {
            end--
        }
        return label.substring(0, end.coerceAtLeast(0)) + ellipsis
    }

    private fun packRgbaPayload(bitmap: Bitmap): ByteArray {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val out = ByteArray(8 + w * h * 4)
        ByteBuffer.wrap(out, 0, 8).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(w)
            putInt(h)
        }
        var dst = 8
        for (argb in pixels) {
            out[dst++] = ((argb ushr 16) and 0xFF).toByte()
            out[dst++] = ((argb ushr 8) and 0xFF).toByte()
            out[dst++] = (argb and 0xFF).toByte()
            out[dst++] = ((argb ushr 24) and 0xFF).toByte()
        }
        return out
    }
}
