package com.wanbaohe.constellation.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

internal data class ConstellationSharePosterSpec(
    val title: String,
    val subtitle: String,
    val badgeTop: String,
    val metaLine: String,
    val quote: String?,
    val footerBrand: String,
    val bgTopColor: Color,
    val bgBottomColor: Color,
    val cardColor: Color,
    val accentColor: Color,
    val titleColor: Color,
    val bodyColor: Color,
)

/**
 * 将 3D 星空实时渲染帧与星象/合盘/星宿/AI 星语合成为 3:4 深空分享海报。
 */
internal object ConstellationSharePosterRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1440

    fun render(stageFrame: Bitmap?, spec: ConstellationSharePosterSpec): Bitmap {
        val output = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, HEIGHT.toFloat(),
                spec.bgTopColor.toArgb(),
                spec.bgBottomColor.toArgb(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        if (stageFrame != null && !stageFrame.isRecycled && stageFrame.width > 0 && stageFrame.height > 0) {
            val scale = maxOf(WIDTH.toFloat() / stageFrame.width, HEIGHT.toFloat() / stageFrame.height)
            val drawW = (stageFrame.width * scale).toInt()
            val drawH = (stageFrame.height * scale).toInt()
            val left = (WIDTH - drawW) / 2
            val top = (HEIGHT - drawH) / 2
            val src = Rect(0, 0, stageFrame.width, stageFrame.height)
            val dst = Rect(left, top, left + drawW, top + drawH)
            canvas.drawBitmap(stageFrame, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        }

        // 底部柔和暗角，让文字卡片在星海之上保持高对比度
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, HEIGHT * 0.56f, 0f, HEIGHT.toFloat(),
                0x00000000,
                0xCC060916.toInt(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, HEIGHT * 0.56f, WIDTH.toFloat(), HEIGHT.toFloat(), scrimPaint)

        if (spec.badgeTop.isNotBlank()) {
            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = spec.accentColor.toArgb()
                textSize = 32f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val textW = badgeTextPaint.measureText(spec.badgeTop)
            val padH = 38f
            val pillW = textW + padH * 2
            val pillRect = RectF((WIDTH - pillW) / 2f, 64f, (WIDTH + pillW) / 2f, 130f)
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = spec.cardColor.toArgb()
            }
            canvas.drawRoundRect(pillRect, 33f, 33f, pillPaint)
            val fm = badgeTextPaint.fontMetrics
            val baseline = pillRect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(spec.badgeTop, pillRect.left + padH, baseline, badgeTextPaint)
        }

        val hasQuote = !spec.quote.isNullOrBlank()
        val cardTop = if (hasQuote) 1010f else 1084f
        val cardRect = RectF(64f, cardTop, WIDTH - 64f, HEIGHT - 72f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.cardColor.toArgb()
        }
        canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)

        var cursorY = cardRect.top + 64f
        val innerLeft = cardRect.left + 48f
        val innerWidth = (cardRect.width() - 96f).toInt()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.titleColor.toArgb()
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(spec.title, innerLeft, cursorY, titlePaint)
        cursorY += 46f

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.accentColor.toArgb()
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(spec.subtitle, innerLeft, cursorY, subPaint)
        cursorY += 42f

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.bodyColor.toArgb()
            textSize = 27f
        }
        canvas.drawText(spec.metaLine, innerLeft, cursorY, metaPaint)
        cursorY += 26f

        val quoteText = spec.quote?.trim().orEmpty()
        if (quoteText.isNotEmpty()) {
            val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = spec.titleColor.toArgb()
                textSize = 27f
            }
            val cleanQuote = quoteText.replace("\n", " ").take(76)
            val layout = StaticLayout.Builder.obtain(cleanQuote, 0, cleanQuote.length, quotePaint, innerWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(innerLeft, cursorY)
            layout.draw(canvas)
            canvas.restore()
        }

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.bodyColor.toArgb()
            textSize = 24f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(spec.footerBrand, cardRect.right - 44f, cardRect.bottom - 28f, brandPaint)

        return output
    }
}
