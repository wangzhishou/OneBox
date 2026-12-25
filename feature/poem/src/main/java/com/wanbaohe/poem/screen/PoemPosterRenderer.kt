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

package com.wanbaohe.poem.screen

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.wanbaohe.poem.model.Poem
import com.wanbaohe.poem.model.dynastySealText
import com.wanbaohe.poem.model.parseTitleParts
import java.io.File

internal data class PoemPosterSpec(
    val poem: Poem,
    val appBrand: String,
    val customFontPath: String?,
    val surfaceColor: Color,
    val primaryContainerColor: Color,
    val onSurfaceColor: Color,
    val onSurfaceVariantColor: Color,
    val sealColor: Color,
    val isDark: Boolean,
)

/**
 * 诗笺海报合成器：将实时 OpenGL ES 3.0 水墨画幕截图与高清晰度衬线/书法诗卷、
 * 朱砂印章合成为 `1080×1620` 典藏级分享海报（运行在 Dispatchers.Default）。
 */
internal object PoemPosterRenderer {

    fun render(stageFrame: Bitmap?, spec: PoemPosterSpec): Bitmap {
        val width = 1080
        val height = 1620
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // 1. 柔和主题底渐变（确保无 OpenGL 帧或透明区域也有温润宣纸/玄墨底色）
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                spec.surfaceColor.toArgb(),
                spec.primaryContainerColor.toArgb(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. 居中裁切叠压实时 OpenGL ES 3.0 水墨画幕
        if (stageFrame != null && !stageFrame.isRecycled && stageFrame.width > 0 && stageFrame.height > 0) {
            val scale = maxOf(
                width.toFloat() / stageFrame.width,
                height.toFloat() / stageFrame.height,
            )
            val dx = (width - stageFrame.width * scale) * 0.5f
            val dy = (height - stageFrame.height * scale) * 0.5f
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(dx, dy)
            }
            canvas.drawBitmap(
                stageFrame,
                matrix,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true },
            )
        }

        // 3. 极轻宣纸呼吸柔光罩（保护文字清晰度）
        val veilColor = if (spec.isDark) 0x33000000 else 0x48FFFFFF
        canvas.drawColor(veilColor)

        val typeface = spec.customFontPath
            ?.let { path -> runCatching { File(path).takeIf { it.exists() }?.let { Typeface.createFromFile(it) } }.getOrNull() }
            ?: Typeface.SERIF

        val titleParts = spec.poem.parseTitleParts()
        val inkColor = spec.onSurfaceColor.toArgb()
        val subInkColor = spec.onSurfaceVariantColor.toArgb()
        val sealArgb = spec.sealColor.toArgb()

        val marginX = 112f
        val textWidth = (width - marginX * 2).toInt()
        var cursorY = 230f

        // 4. 词牌/曲牌微标
        if (!titleParts.cipai.isNullOrBlank()) {
            val cipaiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                color = subInkColor
                textSize = 34f
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.14f
            }
            canvas.drawText(titleParts.cipai, width / 2f, cursorY, cipaiPaint)
            cursorY += 56f
        }

        // 5. 自适应诗题
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            color = inkColor
            textSize = if (titleParts.isLongTitle) 54f else 72f
            letterSpacing = if (titleParts.isLongTitle) 0.04f else 0.16f
        }
        val titleLayout = StaticLayout.Builder
            .obtain(titleParts.mainTitle, 0, titleParts.mainTitle.length, titlePaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(12f, 1.15f)
            .setMaxLines(3)
            .build()
        canvas.save()
        canvas.translate(marginX, cursorY)
        titleLayout.draw(canvas)
        canvas.restore()
        cursorY += titleLayout.height + 36f

        // 6. 朝代·作者 + 朱砂印
        val authorText = listOf(spec.poem.dynasty, spec.poem.author)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
        val authorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = subInkColor
            textSize = 36f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.10f
        }
        if (authorText.isNotBlank()) {
            canvas.drawText(authorText, width / 2f, cursorY + 34f, authorPaint)
            cursorY += 92f
        }

        // 极细横线分隔
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subInkColor
            alpha = 72
            strokeWidth = 2f
        }
        canvas.drawLine(width / 2f - 54f, cursorY, width / 2f + 54f, cursorY, linePaint)
        cursorY += 72f

        // 7. 诗句正文（根据诗句行数自动微调字号，保证长律诗也能从容入画）
        val lines = splitPoemSegments(spec.poem).map { seg ->
            seg.cells.joinToString("") { it.char + it.trailing }
        }
        val bodyTextSize = when {
            lines.size > 10 -> 40f
            lines.size > 6 -> 46f
            else -> 54f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = inkColor
            textSize = bodyTextSize
            letterSpacing = 0.10f
        }
        val bodyText = lines.take(16).joinToString("\n")
        val bodyLayout = StaticLayout.Builder
            .obtain(bodyText, 0, bodyText.length, bodyPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(22f, 1.24f)
            .build()
        canvas.save()
        canvas.translate(marginX, cursorY)
        bodyLayout.draw(canvas)
        canvas.restore()
        cursorY += bodyLayout.height + 64f

        // 8. 底部朱砂小印（实心落印）
        val sealText = spec.poem.dynastySealText()
        val sealW = 62f
        val sealH = if (sealText.length > 1) 86f else 62f
        val sealLeft = width / 2f - sealW / 2f
        val sealTop = minOf(cursorY, height - 230f)
        val sealRect = RectF(sealLeft, sealTop, sealLeft + sealW, sealTop + sealH)
        canvas.drawRoundRect(
            sealRect,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sealArgb },
        )
        val sealTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            color = 0xFFFDF8F4.toInt()
            textSize = if (sealText.length > 1) 28f else 34f
            textAlign = Paint.Align.CENTER
        }
        if (sealText.length > 1) {
            canvas.drawText(sealText[0].toString(), sealRect.centerX(), sealRect.top + 36f, sealTextPaint)
            canvas.drawText(sealText[1].toString(), sealRect.centerX(), sealRect.top + 70f, sealTextPaint)
        } else {
            val fm = sealTextPaint.fontMetrics
            val baseline = sealRect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(sealText, sealRect.centerX(), baseline, sealTextPaint)
        }

        // 9. 极克制底栏品牌水印
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subInkColor
            alpha = 150
            textSize = 26f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
        }
        canvas.drawText(spec.appBrand, width / 2f, height - 74f, footerPaint)

        return out
    }
}
