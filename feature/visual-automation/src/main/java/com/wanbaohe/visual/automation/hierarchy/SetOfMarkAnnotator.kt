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

package com.wanbaohe.visual.automation.hierarchy

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

/**
 * Set-of-Mark（SoM）视觉标注器。
 *
 * 在截图副本上为提取出的可交互元素绘制细边框与高对比度编号徽标 `[1]..[N]`，
 * 使多模态模型既可直接输出 `elementId` 实现像素级精准点击，也能更准确地估算坐标。
 */
object SetOfMarkAnnotator {

    fun annotate(source: Bitmap, elements: List<UiElementNode>): Bitmap {
        if (elements.isEmpty()) return source.copy(Bitmap.Config.ARGB_8888, false)

        val annotated = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(annotated)
        val scale = (minOf(annotated.width, annotated.height) / 1080f).coerceIn(0.6f, 2.0f)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * scale
        }
        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val badgeOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * scale
            color = Color.WHITE
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val fontMetrics = textPaint.fontMetrics
        val badgeHeight = (fontMetrics.descent - fontMetrics.ascent) + 8f * scale
        val padH = 8f * scale
        val corner = 6f * scale

        val placedBadges = ArrayList<RectF>(elements.size)

        for (node in elements) {
            val rect = node.cropRelativeBounds
            if (rect.width() <= 0 || rect.height() <= 0) continue

            val color = colorForKind(node.kind)
            strokePaint.color = color
            badgeBgPaint.color = color

            val boxRect = RectF(
                rect.left.toFloat().coerceIn(1f, (annotated.width - 2).toFloat()),
                rect.top.toFloat().coerceIn(1f, (annotated.height - 2).toFloat()),
                rect.right.toFloat().coerceIn(2f, (annotated.width - 1).toFloat()),
                rect.bottom.toFloat().coerceIn(2f, (annotated.height - 1).toFloat()),
            )
            canvas.drawRoundRect(boxRect, corner, corner, strokePaint)

            val label = node.id.toString()
            val textWidth = textPaint.measureText(label)
            val badgeWidth = maxOf(badgeHeight, textWidth + padH * 2f)

            // 优先放元素左上角，若与已有徽标重叠则尝试右上/左下，避免遮挡编号
            val candidates = listOf(
                RectF(boxRect.left, boxRect.top - badgeHeight * 0.35f, boxRect.left + badgeWidth, boxRect.top + badgeHeight * 0.65f),
                RectF(boxRect.right - badgeWidth, boxRect.top - badgeHeight * 0.35f, boxRect.right, boxRect.top + badgeHeight * 0.65f),
                RectF(boxRect.left, boxRect.bottom - badgeHeight * 0.65f, boxRect.left + badgeWidth, boxRect.bottom + badgeHeight * 0.35f),
            ).map { candidate ->
                clampRect(candidate, annotated.width.toFloat(), annotated.height.toFloat())
            }

            val badgeRect = candidates.firstOrNull { candidate ->
                placedBadges.none { RectF.intersects(it, candidate) }
            } ?: candidates.first()

            placedBadges.add(badgeRect)
            canvas.drawRoundRect(badgeRect, corner, corner, badgeBgPaint)
            canvas.drawRoundRect(badgeRect, corner, corner, badgeOutlinePaint)

            val baselineY = badgeRect.centerY() - (fontMetrics.ascent + fontMetrics.descent) / 2f
            canvas.drawText(label, badgeRect.centerX(), baselineY, textPaint)
        }

        return annotated
    }

    private fun colorForKind(kind: UiElementKind): Int = when (kind) {
        UiElementKind.INPUT -> Color.argb(235, 25, 118, 210)      // 蓝：输入框
        UiElementKind.LINK -> Color.argb(235, 123, 31, 162)       // 紫：链接
        UiElementKind.TOGGLE -> Color.argb(235, 0, 137, 123)      // 青：开关/复选
        UiElementKind.SCROLLABLE -> Color.argb(220, 46, 125, 50)  // 绿：可滚动容器
        UiElementKind.BUTTON,
        UiElementKind.CLICKABLE -> Color.argb(235, 216, 67, 21)   // 橘红：按钮/点击项
    }

    private fun clampRect(rect: RectF, maxW: Float, maxH: Float): RectF {
        val w = rect.width()
        val h = rect.height()
        val left = rect.left.coerceIn(1f, (maxW - w - 1f).coerceAtLeast(1f))
        val top = rect.top.coerceIn(1f, (maxH - h - 1f).coerceAtLeast(1f))
        return RectF(left, top, left + w, top + h)
    }
}
