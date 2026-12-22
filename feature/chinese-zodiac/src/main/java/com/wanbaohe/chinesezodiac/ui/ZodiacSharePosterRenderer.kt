package com.wanbaohe.chinesezodiac.ui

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

internal data class ZodiacSharePosterSpec(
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
 * 将透明 3D 萌兽实时帧与干支/合盘/AI 金句信息合成 3:4 高清分享海报。
 */
internal object ZodiacSharePosterRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1440

    fun render(stageFrame: Bitmap?, spec: ZodiacSharePosterSpec): Bitmap {
        val output = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        // 1. 柔和主题渐变底
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, HEIGHT.toFloat(),
                spec.bgTopColor.toArgb(),
                spec.bgBottomColor.toArgb(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        // 2. 居中的 3D 实时渲染帧（保持纵横比裁剪铺陈）
        if (stageFrame != null && !stageFrame.isRecycled && stageFrame.width > 0 && stageFrame.height > 0) {
            val destTop = 120
            val destBottom = 1080
            val destHeight = destBottom - destTop
            val scale = minOf(WIDTH.toFloat() / stageFrame.width, destHeight.toFloat() / stageFrame.height) * 1.15f
            val drawW = (stageFrame.width * scale).toInt()
            val drawH = (stageFrame.height * scale).toInt()
            val left = (WIDTH - drawW) / 2
            val top = destTop + (destHeight - drawH) / 2
            val src = Rect(0, 0, stageFrame.width, stageFrame.height)
            val dst = Rect(left, top, left + drawW, top + drawH)
            canvas.drawBitmap(stageFrame, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        }

        // 3. 顶部干支/关系胶囊标签
        if (spec.badgeTop.isNotBlank()) {
            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = spec.accentColor.toArgb()
                textSize = 36f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val textW = badgeTextPaint.measureText(spec.badgeTop)
            val padH = 42f
            val pillW = textW + padH * 2
            val pillRect = RectF((WIDTH - pillW) / 2f, 64f, (WIDTH + pillW) / 2f, 134f)
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = spec.cardColor.toArgb()
            }
            canvas.drawRoundRect(pillRect, 35f, 35f, pillPaint)
            val fm = badgeTextPaint.fontMetrics
            val baseline = pillRect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(spec.badgeTop, pillRect.left + padH, baseline, badgeTextPaint)
        }

        // 4. 底部信息玻璃卡
        val hasQuote = !spec.quote.isNullOrBlank()
        val cardTop = if (hasQuote) 1010f else 1080f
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
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(spec.title, innerLeft, cursorY, titlePaint)
        cursorY += 48f

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.accentColor.toArgb()
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(spec.subtitle, innerLeft, cursorY, subPaint)
        cursorY += 44f

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.bodyColor.toArgb()
            textSize = 28f
        }
        canvas.drawText(spec.metaLine, innerLeft, cursorY, metaPaint)
        cursorY += 28f

        val quoteText = spec.quote?.trim().orEmpty()
        if (quoteText.isNotEmpty()) {
            val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = spec.titleColor.toArgb()
                textSize = 28f
            }
            val cleanQuote = quoteText.replace("\n", " ").take(72)
            val layout = StaticLayout.Builder.obtain(cleanQuote, 0, cleanQuote.length, quotePaint, innerWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(innerLeft, cursorY)
            layout.draw(canvas)
            canvas.restore()
        }

        // 5. 右下角轻量品牌署名
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.bodyColor.toArgb()
            textSize = 24f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(spec.footerBrand, cardRect.right - 44f, cardRect.bottom - 28f, brandPaint)

        return output
    }
}
