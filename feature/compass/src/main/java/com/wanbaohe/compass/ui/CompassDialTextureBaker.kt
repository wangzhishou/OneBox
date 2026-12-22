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

package com.wanbaohe.compass.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.wanbaohe.compass.ui.luopan.MANSIONS
import com.wanbaohe.compass.ui.luopan.MOUNTAINS
import com.wanbaohe.compass.ui.luopan.TRIGRAMS
import com.wanbaohe.compass.ui.luopan.mansionCenterAngle
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin

/**
 * 离线烘焙 3D 指南针 / 罗盘高分盘面纹理（1024×1024 RGBA8）。
 *
 * 利用 Android 原生字体与抗锯齿 Canvas 一次性生成高清盘面，
 * 上传至 C++ OpenGL ES 3.0 引擎（带 Mipmap + 各向异性过滤），
 * 避免在原生层引入中文字库，同时保证大倾角下文字依然锐利清晰。
 */
object CompassDialTextureBaker {

    private const val TEX_SIZE = 1024

    data class PaletteSnapshot(
        val primary: Color,
        val primaryContainer: Color,
        val secondary: Color,
        val tertiary: Color,
        val surfaceContainer: Color,
        val surfaceContainerLow: Color,
        val onSurface: Color,
        val onSurfaceVariant: Color,
        val outline: Color,
        val outlineVariant: Color,
        val errorAccent: Color,
        val isDark: Boolean,
    ) {
        fun toNativeThemePayload(): ByteArray {
            val buf = ByteBuffer.allocate(88).order(ByteOrder.LITTLE_ENDIAN)
            fun putRgb(c: Color) {
                buf.putFloat(c.red)
                buf.putFloat(c.green)
                buf.putFloat(c.blue)
            }
            putRgb(primary)
            putRgb(primaryContainer)
            putRgb(secondary)
            putRgb(tertiary)
            putRgb(surfaceContainer)
            putRgb(onSurface)
            putRgb(errorAccent)
            buf.putFloat(if (isDark) 1f else 0f)
            return buf.array()
        }

        companion object {
            fun fromColorScheme(cs: ColorScheme): PaletteSnapshot {
                val dark = cs.surface.luminance() < 0.5f
                return PaletteSnapshot(
                    primary = cs.primary,
                    primaryContainer = cs.primaryContainer,
                    secondary = cs.secondary,
                    tertiary = cs.tertiary,
                    surfaceContainer = cs.surfaceContainer,
                    surfaceContainerLow = cs.surfaceContainerLow,
                    onSurface = cs.onSurface,
                    onSurfaceVariant = cs.onSurfaceVariant,
                    outline = cs.outline,
                    outlineVariant = cs.outlineVariant,
                    errorAccent = cs.error,
                    isDark = dark,
                )
            }
        }
    }

    /** 烘焙罗经盘纹理（槽位 0） */
    fun bakeLuopanPayload(palette: PaletteSnapshot): ByteArray {
        val bitmap = Bitmap.createBitmap(TEX_SIZE, TEX_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = TEX_SIZE / 2f
        val cy = TEX_SIZE / 2f
        val r = TEX_SIZE / 2f

        // 仿古黄铜/玉瓷盘面渐变（深浅主题自适应，保持典雅对比度）
        val outerTone = if (palette.isDark) 0xFFD9B978.toInt() else 0xFFE6CC93.toInt()
        val midTone = if (palette.isDark) 0xFFC7A35D.toInt() else 0xFFD8BA79.toInt()
        val tianchiTone = if (palette.isDark) 0xFF1A1714.toInt() else 0xFF28221D.toInt()
        val inkMain = 0xFF1F160E.toInt()
        val inkSub = 0xFF423222.toInt()
        val redAccent = 0xFFB7241D.toInt()
        val lineGold = 0xFF6B5228.toInt()

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r,
                intArrayOf(outerTone, midTone, outerTone),
                floatArrayOf(0.42f, 0.74f, 1.0f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cy, r, bgPaint)

        // 深凹天池底色
        val tianchiR = r * 0.435f
        val tianchiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, tianchiR,
                intArrayOf(tianchiTone, 0xFF0E0C0A.toInt()),
                floatArrayOf(0.0f, 1.0f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cy, tianchiR, tianchiPaint)

        // 天池海底红线（南北基准线 + 北端双红点）
        val seabedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = redAccent
            strokeWidth = 3.2f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cy - tianchiR * 0.78f, cx, cy + tianchiR * 0.78f, seabedPaint)
        canvas.drawCircle(cx - 12f, cy - tianchiR * 0.62f, 5.5f, seabedPaint)
        canvas.drawCircle(cx + 12f, cy - tianchiR * 0.62f, 5.5f, seabedPaint)

        // 天池南北标记
        val polePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = r * 0.056f
        }
        polePaint.color = 0xFFE8D5A8.toInt()
        drawCenteredText(canvas, "北", cx, cy - tianchiR * 0.84f, polePaint)
        polePaint.color = 0xFFE84A3C.toInt()
        drawCenteredText(canvas, "南", cx, cy + tianchiR * 0.84f, polePaint)

        // 1. 分环细线
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineGold
            style = Paint.Style.STROKE
            strokeWidth = 2.4f
        }
        listOf(0.985f, 0.916f, 0.848f, 0.764f, 0.696f, 0.632f, 0.496f, 0.438f).forEach { frac ->
            canvas.drawCircle(cx, cy, r * frac, ringPaint)
        }

        // 2. 360° 精密刻度环
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
        }
        for (deg in 0 until 360) {
            val innerFrac = when {
                deg % 10 == 0 -> 0.922f
                deg % 5 == 0 -> 0.936f
                else -> 0.948f
            }
            tickPaint.strokeWidth = when {
                deg % 10 == 0 -> 3.0f
                deg % 5 == 0 -> 2.0f
                else -> 1.2f
            }
            tickPaint.color = if (deg == 0) redAccent else inkMain
            tickPaint.alpha = when {
                deg % 10 == 0 -> 240
                deg % 5 == 0 -> 185
                else -> 120
            }
            val rad = Math.toRadians(deg.toDouble())
            val sx = cx + (r * 0.968f * sin(rad)).toFloat()
            val sy = cy - (r * 0.968f * cos(rad)).toFloat()
            val ex = cx + (r * innerFrac * sin(rad)).toFloat()
            val ey = cy - (r * innerFrac * cos(rad)).toFloat()
            canvas.drawLine(sx, sy, ex, ey, tickPaint)
        }

        // 3. 周天度数（每 10°）
        val degTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = r * 0.036f
        }
        for (i in 0 until 36) {
            canvas.save()
            canvas.rotate(i * 10f, cx, cy)
            degTextPaint.color = if (i == 0) redAccent else inkMain
            drawCenteredText(canvas, "${i * 10}", cx, cy - r * 0.882f, degTextPaint)
            canvas.restore()
        }

        // 4. 二十四山环（格线 + 山名）
        val mountainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = r * 0.048f
        }
        for (i in MOUNTAINS.indices) {
            val rad = Math.toRadians(i * 15.0 - 7.5)
            canvas.drawLine(
                cx + (r * 0.848f * sin(rad)).toFloat(),
                cy - (r * 0.848f * cos(rad)).toFloat(),
                cx + (r * 0.764f * sin(rad)).toFloat(),
                cy - (r * 0.764f * cos(rad)).toFloat(),
                ringPaint,
            )
            canvas.save()
            canvas.rotate(i * 15f, cx, cy)
            // 子午卯酉四正用朱红突出
            mountainPaint.color = if (i % 6 == 0) redAccent else inkMain
            drawCenteredText(canvas, MOUNTAINS[i], cx, cy - r * 0.806f, mountainPaint)
            canvas.restore()
        }

        // 5. 二十八宿环
        val mansionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkSub
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textSize = r * 0.038f
        }
        MANSIONS.forEachIndexed { k, name ->
            canvas.save()
            canvas.rotate(mansionCenterAngle(k), cx, cy)
            drawCenteredText(canvas, name, cx, cy - r * 0.730f, mansionPaint)
            canvas.restore()
        }

        // 6. 洛书九星环
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkSub
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = r * 0.034f
        }
        TRIGRAMS.forEachIndexed { i, trigram ->
            canvas.save()
            canvas.rotate(i * 45f, cx, cy)
            drawCenteredText(canvas, trigram.star, cx, cy - r * 0.664f, starPaint)
            canvas.restore()
        }

        // 7. 后天八卦环（三爻卦象 + 卦名）
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMain
            style = Paint.Style.FILL
        }
        val trigramPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMain
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = r * 0.044f
        }
        val barLength = r * 0.132f
        val barThick = 6.5f
        val barStep = r * 0.026f
        TRIGRAMS.forEachIndexed { i, trigram ->
            canvas.save()
            canvas.rotate(i * 45f, cx, cy)
            trigram.lines.forEachIndexed { lineIdx, solid ->
                val y = cy - r * 0.588f + (lineIdx - 1) * barStep
                if (solid) {
                    canvas.drawRect(cx - barLength / 2f, y - barThick / 2f, cx + barLength / 2f, y + barThick / 2f, barPaint)
                } else {
                    val seg = barLength * 0.38f
                    canvas.drawRect(cx - barLength / 2f, y - barThick / 2f, cx - barLength / 2f + seg, y + barThick / 2f, barPaint)
                    canvas.drawRect(cx + barLength / 2f - seg, y - barThick / 2f, cx + barLength / 2f, y + barThick / 2f, barPaint)
                }
            }
            drawCenteredText(canvas, trigram.name, cx, cy - r * 0.526f, trigramPaint)
            canvas.restore()
        }

        return packTexturePayload(slot = 0, bitmap = bitmap).also { bitmap.recycle() }
    }

    /** 烘焙经典指南针纹理（槽位 1） */
    fun bakeClassicPayload(palette: PaletteSnapshot, directionLabels: List<String>): ByteArray {
        val bitmap = Bitmap.createBitmap(TEX_SIZE, TEX_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = TEX_SIZE / 2f
        val cy = TEX_SIZE / 2f
        val r = TEX_SIZE / 2f

        val bgCenter = if (palette.isDark) 0xFF1D2230.toInt() else 0xFFF7F8FC.toInt()
        val bgEdge = if (palette.isDark) 0xFF11141E.toInt() else 0xFFE5E9F2.toInt()
        val inkMain = palette.onSurface.toArgb()
        val inkSub = palette.onSurfaceVariant.toArgb()
        val accentRed = if (palette.isDark) 0xFFFF5252.toInt() else 0xFFD92B2B.toInt()
        val accentPrimary = palette.primary.toArgb()
        val ringColor = palette.outlineVariant.toArgb()

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r,
                intArrayOf(bgCenter, bgEdge),
                floatArrayOf(0.0f, 1.0f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cy, r, bgPaint)

        // 同心精密仪表细圈
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ringColor
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawCircle(cx, cy, r * 0.96f, ringPaint)
        canvas.drawCircle(cx, cy, r * 0.78f, ringPaint)
        canvas.drawCircle(cx, cy, r * 0.44f, ringPaint)

        // 精密十字细辅助线
        ringPaint.alpha = 90
        canvas.drawLine(cx, cy - r * 0.44f, cx, cy + r * 0.44f, ringPaint)
        canvas.drawLine(cx - r * 0.44f, cy, cx + r * 0.44f, cy, ringPaint)

        // 72 刻度（每 5°）
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 72) {
            val isMajor = i % 18 == 0
            val isMid = i % 6 == 0
            val innerFrac = when {
                isMajor -> 0.82f
                isMid -> 0.86f
                else -> 0.90f
            }
            tickPaint.strokeWidth = when {
                isMajor -> 5.5f
                isMid -> 3.4f
                else -> 2.0f
            }
            tickPaint.color = if (i == 0) accentRed else inkMain
            tickPaint.alpha = when {
                isMajor -> 245
                isMid -> 185
                else -> 110
            }
            val rad = Math.toRadians(i * 5.0)
            canvas.drawLine(
                cx + (r * 0.95f * sin(rad)).toFloat(),
                cy - (r * 0.95f * cos(rad)).toFloat(),
                cx + (r * innerFrac * sin(rad)).toFloat(),
                cy - (r * innerFrac * cos(rad)).toFloat(),
                tickPaint,
            )
        }

        // 每 30° 精密度数标签
        val degPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkSub
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = r * 0.044f
        }
        for (deg in 0 until 360 step 30) {
            if (deg % 90 == 0) continue
            canvas.save()
            canvas.rotate(deg.toFloat(), cx, cy)
            drawCenteredText(canvas, "$deg", cx, cy - r * 0.72f, degPaint)
            canvas.restore()
        }

        // 8 个本地化方位标签
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        directionLabels.take(8).forEachIndexed { idx, label ->
            val isNorth = idx == 0
            val isCardinal = idx % 2 == 0
            labelPaint.textSize = when {
                isNorth -> r * 0.115f
                isCardinal -> r * 0.088f
                else -> r * 0.056f
            }
            labelPaint.color = when {
                isNorth -> accentRed
                isCardinal -> accentPrimary
                else -> inkSub
            }
            val rad = Math.toRadians(idx * 45.0)
            val dist = if (isCardinal) r * 0.62f else r * 0.56f
            canvas.save()
            canvas.rotate(idx * 45f, cx, cy)
            drawCenteredText(canvas, label, cx, cy - dist, labelPaint)
            canvas.restore()
        }

        return packTexturePayload(slot = 1, bitmap = bitmap).also { bitmap.recycle() }
    }

    private fun drawCenteredText(canvas: Canvas, text: String, x: Float, y: Float, paint: Paint) {
        val fm = paint.fontMetrics
        val baseline = y - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, x, baseline, paint)
    }

    private fun packTexturePayload(slot: Int, bitmap: Bitmap): ByteArray {
        val w = bitmap.width
        val h = bitmap.height
        val pixelBytes = w * h * 4
        val buf = ByteBuffer.allocate(12 + pixelBytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(slot)
        buf.putInt(w)
        buf.putInt(h)
        bitmap.copyPixelsToBuffer(buf)
        return buf.array()
    }
}
