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

package com.wanbaohe.textcard.data.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.annotation.DrawableRes
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.model.CardArchetype
import com.wanbaohe.textcard.domain.model.ContentInsets
import com.wanbaohe.textcard.domain.model.PaperKind
import com.wanbaohe.textcard.domain.model.TextBlock
import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.render.CardLayout
import kotlin.math.hypot

/**
 * 双端同构的物理纸张材质 + 胶片颗粒 + 出版级版式装饰渲染器。
 * 预览侧经 Compose `drawIntoCanvas { it.nativeCanvas }` 复用，导出侧直接调用，
 * 保证所见即所得 100% 像素一致。
 */
object PaperTexturePainter {

    fun draw(
        canvas: Canvas,
        context: Context,
        kind: PaperKind,
        width: Float,
        height: Float,
    ) {
        if (width <= 0f || height <= 0f) return
        when (kind) {
            PaperKind.Lined -> drawLined(canvas, context, width, height)
            PaperKind.Grid -> drawGrid(canvas, context, width, height)
            PaperKind.Kraft -> drawKraft(canvas, context, width, height)
            PaperKind.Letter -> drawLetter(canvas, context, width, height)
            PaperKind.Colorful -> drawObsidian(canvas, context, width, height)
        }
    }

    /** 兼容旧签名（无 Context 时退化为纯矢量纸面绘制） */
    fun draw(
        canvas: Canvas,
        kind: PaperKind,
        width: Float,
        height: Float,
    ) {
        if (width <= 0f || height <= 0f) return
        when (kind) {
            PaperKind.Lined -> drawLinedBase(canvas, width, height)
            PaperKind.Grid -> drawGridBase(canvas, width, height)
            PaperKind.Kraft -> drawKraftBase(canvas, width, height)
            PaperKind.Letter -> drawLetterBase(canvas, width, height)
            PaperKind.Colorful -> drawObsidianBase(canvas, width, height)
        }
    }

    /** 给 Mesh 渐变或暗底叠加极轻胶片颗粒，消除色带并赋予哑光印刷质感 */
    fun drawFilmGrainOverlay(
        canvas: Canvas,
        context: Context,
        width: Float,
        height: Float,
        isDark: Boolean,
        alpha: Float = if (isDark) 0.065f else 0.045f,
    ) {
        if (width <= 0f || height <= 0f || alpha <= 0f) return
        val shader = PaperTextureBitmaps.shader(context, R.drawable.tex_film_grain_128) ?: return
        val tileScale = (width / 540f).coerceIn(0.45f, 2.2f)
        val matrix = Matrix().apply { setScale(tileScale, tileScale) }
        shader.setLocalMatrix(matrix)
        val strength = alpha.coerceIn(0f, 1f)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            this.shader = shader
            this.alpha = 255
            if (isDark) {
                // SCREEN 模式下按 strength 缩放亮部颗粒，避免冲灰暗夜底色
                colorFilter = ColorMatrixColorFilter(
                    floatArrayOf(
                        strength, 0f, 0f, 0f, 0f,
                        0f, strength, 0f, 0f, 0f,
                        0f, 0f, strength, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            } else {
                // MULTIPLY 模式下保持 alpha=255，将灰度映射到 [(1-strength)*255..255] 不压暗纸色
                val offset = 255f * (1f - strength)
                colorFilter = ColorMatrixColorFilter(
                    floatArrayOf(
                        strength, 0f, 0f, 0f, offset,
                        0f, strength, 0f, 0f, offset,
                        0f, 0f, strength, 0f, offset,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
                xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            }
        }
        canvas.drawRect(0f, 0f, width, height, paint)
    }

    /**
     * 绘制出版级版式骨架装饰矢量（细饰线、大号淡雅引号、书摘竖线、博物馆画框、暗夜双框）。
     * 仅用纯几何与透明度，零包体占用，深浅底色自适应对比度。
     */
    fun drawArchetypeOrnaments(
        canvas: Canvas,
        archetype: CardArchetype,
        width: Float,
        height: Float,
        insets: ContentInsets,
        accentColor: Long,
        isDark: Boolean,
        textBlocks: List<TextBlock>,
        showOrnaments: Boolean = true,
    ) {
        if (!showOrnaments || width <= 0f || height <= 0f) return
        val strokeThin = (width * 0.0014f).coerceAtLeast(0.8f)
        val subtleInk = if (isDark) 0xFFFFFFFF.toInt() else 0xFF1F1C18.toInt()
        val accent = accentColor.toInt()

        when (archetype) {
            CardArchetype.EditorialLetter -> {
                val marginX = width * insets.left.coerceAtLeast(0.085f)
                val topY = height * (insets.top * 0.56f)
                val bottomY = height * (1f - insets.bottom * 0.52f)
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(subtleInk, if (isDark) 0.16f else 0.14f)
                    strokeWidth = strokeThin
                }
                canvas.drawLine(marginX, topY, width - marginX, topY, linePaint)
                // 顶部左侧极小印记短线段
                val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(accent, if (isDark) 0.72f else 0.65f)
                    strokeWidth = strokeThin * 2.2f
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawLine(marginX, topY, marginX + width * 0.075f, topY, accentPaint)
                canvas.drawLine(marginX, bottomY, width - marginX, bottomY, linePaint)
            }

            CardArchetype.QuotePoster -> {
                val bodyBlock = textBlocks.firstOrNull {
                    it.id.startsWith(TextCardDocument.ROLE_BODY) ||
                        it.id.startsWith(TextCardDocument.ROLE_TITLE)
                }
                val leftX = width * insets.left
                val quoteY = if (bodyBlock != null) {
                    (width * bodyBlock.baseTopRatio - width * 0.015f)
                        .coerceIn(height * 0.10f, height * 0.48f)
                } else {
                    height * 0.28f
                }
                val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(accent, if (isDark) 0.24f else 0.16f)
                    textSize = width * 0.22f
                    typeface = Typeface.SERIF
                }
                canvas.drawText("“", leftX - width * 0.018f, quoteY + width * 0.06f, quotePaint)
                // 底部短横线装饰
                val dashWidth = width * 0.09f
                val dashY = height * (1f - insets.bottom * 0.62f)
                val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(accent, if (isDark) 0.45f else 0.40f)
                    strokeWidth = strokeThin * 1.8f
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawLine(
                    (width - dashWidth) / 2f,
                    dashY,
                    (width + dashWidth) / 2f,
                    dashY,
                    dashPaint,
                )
            }

            CardArchetype.BookExcerpt -> {
                val bodyBlock = textBlocks.firstOrNull {
                    it.id.startsWith(TextCardDocument.ROLE_BODY)
                }
                val barX = width * insets.left
                val barTop = if (bodyBlock != null) {
                    (width * bodyBlock.baseTopRatio + width * 0.006f)
                        .coerceIn(height * 0.08f, height * 0.72f)
                } else {
                    height * insets.top
                }
                val barHeight = (height * 0.22f).coerceAtMost(height - barTop - height * insets.bottom)
                if (barHeight > width * 0.04f) {
                    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = withAlpha(accent, if (isDark) 0.68f else 0.58f)
                        strokeWidth = (width * 0.0042f).coerceAtLeast(2f)
                        strokeCap = Paint.Cap.ROUND
                    }
                    canvas.drawLine(barX, barTop, barX, barTop + barHeight, barPaint)
                }
            }

            CardArchetype.RuledNotebook -> {
                val marginX = width * insets.left.coerceAtLeast(CardLayout.PAPER_LINED_MARGIN_RATIO)
                val headerY = height * (insets.top * 0.62f)
                val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(accent, if (isDark) 0.42f else 0.36f)
                    strokeWidth = strokeThin * 1.6f
                }
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(subtleInk, if (isDark) 0.14f else 0.12f)
                    strokeWidth = strokeThin
                }
                canvas.drawLine(marginX, headerY, width - marginX, headerY, topPaint)
                canvas.drawLine(
                    marginX,
                    headerY + width * 0.008f,
                    width - marginX,
                    headerY + width * 0.008f,
                    subPaint,
                )
            }

            CardArchetype.GalleryMat -> {
                val inset = width * 0.062f
                val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(subtleInk, if (isDark) 0.18f else 0.15f)
                    style = Paint.Style.STROKE
                    strokeWidth = strokeThin * 1.15f
                }
                canvas.drawRect(inset, inset, width - inset, height - inset, framePaint)
                // 底边微弱策展小圆点
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(accent, if (isDark) 0.65f else 0.55f)
                }
                canvas.drawCircle(width / 2f, height - inset * 0.52f, width * 0.0045f, dotPaint)
            }

            CardArchetype.MidnightPoem -> {
                val outer = width * 0.052f
                val inner = width * 0.068f
                val radius = width * 0.012f
                val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(accent, if (isDark) 0.36f else 0.28f)
                    style = Paint.Style.STROKE
                    strokeWidth = strokeThin * 1.2f
                }
                val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(subtleInk, if (isDark) 0.14f else 0.12f)
                    style = Paint.Style.STROKE
                    strokeWidth = strokeThin * 0.85f
                }
                canvas.drawRoundRect(
                    RectF(outer, outer, width - outer, height - outer),
                    radius,
                    radius,
                    outerPaint,
                )
                canvas.drawRoundRect(
                    RectF(inner, inner, width - inner, height - inner),
                    radius * 0.7f,
                    radius * 0.7f,
                    innerPaint,
                )
            }
        }
    }

    // ---- 5 款重构物理纸张 ----

    private fun drawLined(canvas: Canvas, context: Context, width: Float, height: Float) {
        drawLinedBase(canvas, width, height)
        drawPaperTextureOverlay(
            canvas = canvas,
            context = context,
            resId = R.drawable.tex_paper_cotton_256,
            width = width,
            height = height,
            strength = 0.48f,
        )
        drawSoftVignette(canvas, width, height, edgeColor = 0xFF8C7B65.toInt(), alpha = 0.055f)
    }

    private fun drawLinedBase(canvas: Canvas, width: Float, height: Float) {
        canvas.drawColor(CardLayout.PAPER_LINED_BASE_COLOR.toInt())
        val marginX = width * CardLayout.PAPER_LINED_MARGIN_RATIO
        val spacing = width * CardLayout.PAPER_LINE_SPACING_RATIO
        val paint = strokePaint(CardLayout.PAPER_LINE_COLOR, width, factor = 0.0011f)
        var y = height * 0.12f
        val endY = height * 0.91f
        while (y <= endY) {
            canvas.drawLine(marginX, y, width - marginX, y, paint)
            y += spacing
        }
    }

    private fun drawGrid(canvas: Canvas, context: Context, width: Float, height: Float) {
        drawGridBase(canvas, width, height)
        drawPaperTextureOverlay(
            canvas = canvas,
            context = context,
            resId = R.drawable.tex_paper_linen_256,
            width = width,
            height = height,
            strength = 0.45f,
        )
        drawSoftVignette(canvas, width, height, edgeColor = 0xFF7D7B72.toInt(), alpha = 0.045f)
    }

    private fun drawGridBase(canvas: Canvas, width: Float, height: Float) {
        canvas.drawColor(CardLayout.PAPER_GRID_BASE_COLOR.toInt())
        val margin = width * 0.055f
        val spacing = width * CardLayout.PAPER_GRID_SPACING_RATIO
        val paint = strokePaint(CardLayout.PAPER_GRID_LINE_COLOR, width, factor = 0.00095f)
        var y = margin
        while (y <= height - margin) {
            canvas.drawLine(margin, y, width - margin, y, paint)
            y += spacing
        }
        var x = margin
        while (x <= width - margin) {
            canvas.drawLine(x, margin, x, height - margin, paint)
            x += spacing
        }
    }

    private fun drawKraft(canvas: Canvas, context: Context, width: Float, height: Float) {
        drawKraftBase(canvas, width, height)
        drawPaperTextureOverlay(
            canvas = canvas,
            context = context,
            resId = R.drawable.tex_paper_kraft_256,
            width = width,
            height = height,
            strength = 0.72f,
        )
        drawSoftVignette(canvas, width, height, edgeColor = 0xFF6B4E2E.toInt(), alpha = 0.11f)
    }

    private fun drawKraftBase(canvas: Canvas, width: Float, height: Float) {
        canvas.drawColor(CardLayout.PAPER_KRAFT_COLOR.toInt())
        // 温润中心浅光梯度，取代旧版生硬 1.2% 边框
        val centerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.45f,
                height * 0.38f,
                hypot(width, height) * 0.65f,
                intArrayOf(withAlpha(0xFFF3E2C6.toInt(), 0.32f), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width, height, centerGlow)
    }

    private fun drawLetter(canvas: Canvas, context: Context, width: Float, height: Float) {
        drawLetterBase(canvas, width, height)
        drawPaperTextureOverlay(
            canvas = canvas,
            context = context,
            resId = R.drawable.tex_paper_cotton_256,
            width = width,
            height = height,
            strength = 0.56f,
        )
        drawSoftVignette(canvas, width, height, edgeColor = 0xFF917F67.toInt(), alpha = 0.075f)
    }

    private fun drawLetterBase(canvas: Canvas, width: Float, height: Float) {
        canvas.drawColor(CardLayout.PAPER_LETTER_COLOR.toInt())
        // 极细柔暖纸边光泽，取消旧版红砖粗条
        val subtleGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.35f,
                height * 0.25f,
                hypot(width, height) * 0.72f,
                intArrayOf(withAlpha(0xFFFFFFFF.toInt(), 0.38f), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width, height, subtleGlow)
    }

    private fun drawObsidian(canvas: Canvas, context: Context, width: Float, height: Float) {
        drawObsidianBase(canvas, width, height)
        drawFilmGrainOverlay(
            canvas = canvas,
            context = context,
            width = width,
            height = height,
            isDark = true,
            alpha = 0.11f,
        )
    }

    private fun drawObsidianBase(canvas: Canvas, width: Float, height: Float) {
        canvas.drawColor(CardLayout.PAPER_OBSIDIAN_COLOR.toInt())
        // 顶部中心柔和画廊漫射光，呈现温润黑胶/暗宣质感
        val spotlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.5f,
                height * 0.32f,
                hypot(width, height) * 0.62f,
                intArrayOf(
                    CardLayout.PAPER_OBSIDIAN_GLOW_COLOR.toInt(),
                    CardLayout.PAPER_OBSIDIAN_COLOR.toInt(),
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width, height, spotlight)
    }

    private fun drawPaperTextureOverlay(
        canvas: Canvas,
        context: Context,
        @DrawableRes resId: Int,
        width: Float,
        height: Float,
        strength: Float,
    ) {
        val shader = PaperTextureBitmaps.shader(context, resId) ?: return
        val tileScale = (width / 620f).coerceIn(0.45f, 2.5f)
        val matrix = Matrix().apply { setScale(tileScale, tileScale) }
        shader.setLocalMatrix(matrix)
        val s = strength.coerceIn(0f, 1f)
        val offset = 255f * (1f - s)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            this.shader = shader
            // 必须保持 alpha = 255，否则 PorterDuff.MULTIPLY 会因预乘 alpha 将整张纸压成暗灰；
            // 通过 ColorMatrix 将纹理范围线性收敛到 [(1-s)*255..255]，既保原色亮度又呈现细腻纤维凹凸
            this.alpha = 255
            colorFilter = ColorMatrixColorFilter(
                floatArrayOf(
                    s, 0f, 0f, 0f, offset,
                    0f, s, 0f, 0f, offset,
                    0f, 0f, s, 0f, offset,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }
        canvas.drawRect(0f, 0f, width, height, paint)
    }

    private fun drawSoftVignette(
        canvas: Canvas,
        width: Float,
        height: Float,
        edgeColor: Int,
        alpha: Float,
    ) {
        val radius = hypot(width, height) * 0.56f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.5f,
                height * 0.48f,
                radius.coerceAtLeast(1f),
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, withAlpha(edgeColor, alpha)),
                floatArrayOf(0f, 0.66f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width, height, paint)
    }

    private fun strokePaint(color: Long, width: Float, factor: Float = 0.0011f) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toInt()
            style = Paint.Style.STROKE
            strokeWidth = (width * factor).coerceAtLeast(0.8f)
        }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255).toInt()
        return (color and 0x00FFFFFF) or (a shl 24)
    }
}
