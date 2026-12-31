/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.pinball.screen

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * 纯代码绘制的 8 关几何阵型微缩图（零位图依赖，一眼区分关卡结构）
 */
@Composable
internal fun LevelBlueprintMiniature(
    level: Int,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.4.dp.toPx())
        val softFill = tint.copy(alpha = 0.24f)
        val strong = tint.copy(alpha = 0.85f)
        when (level) {
            1 -> {
                // 光瀑圣殿：顶冠倒角 + 底部三道 V 型导流光廊
                val cols = 5
                val rows = 4
                val cellW = (w - 2f) / cols
                val cellH = (h - 2f) / rows
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        if (r == 0 && (c == 0 || c == cols - 1)) continue
                        if (r == rows - 1 && c == 2) continue
                        val highlight = (r == 1 && c == 2) || (r == 2 && (c == 1 || c == 3))
                        drawRoundRect(
                            color = if (highlight) strong else softFill,
                            topLeft = Offset(1f + c * cellW + 0.8f, 1f + r * cellH + 0.8f),
                            size = Size(cellW - 1.6f, cellH - 1.6f),
                            cornerRadius = CornerRadius(cellW * 0.24f),
                        )
                    }
                }
            }
            2 -> {
                // 静谧庭院：底部宽口围城
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h * 0.72f), CornerRadius(3f, 3f))
                drawLine(strong, Offset(2f, 2f), Offset(w - 2f, 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(2f, 2f), Offset(2f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(w - 2f, 2f), Offset(w - 2f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(2f, h - 2f), Offset(w * 0.32f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(w * 0.68f, h - 2f), Offset(w - 2f, h - 2f), 1.6.dp.toPx())
            }
            3 -> {
                // 绯紫拱门：偏右窄门堡垒
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h * 0.74f), CornerRadius(3f, 3f))
                drawLine(strong, Offset(2f, 2f), Offset(w - 2f, 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(2f, 2f), Offset(2f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(w - 2f, 2f), Offset(w - 2f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(2f, h - 2f), Offset(w * 0.56f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(w * 0.78f, h - 2f), Offset(w - 2f, h - 2f), 1.6.dp.toPx())
            }
            4 -> {
                // 双锁前厅：对称双锁孔
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h - 4f), CornerRadius(3f, 3f), style = stroke)
                drawLine(strong, Offset(w * 0.24f, h * 0.68f), Offset(w * 0.76f, h * 0.68f), 1.6.dp.toPx())
                drawCircle(strong, 2.2.dp.toPx(), Offset(w * 0.22f, h * 0.68f))
                drawCircle(strong, 2.2.dp.toPx(), Offset(w * 0.78f, h * 0.68f))
            }
            5 -> {
                // 折廊迷宫：三层错位回廊
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h * 0.45f), CornerRadius(2f, 2f))
                drawLine(strong, Offset(2f, h * 0.55f), Offset(w * 0.72f, h * 0.55f), 1.5.dp.toPx())
                drawLine(strong, Offset(w * 0.28f, h * 0.76f), Offset(w - 2f, h * 0.76f), 1.5.dp.toPx())
                drawLine(strong, Offset(2f, h * 0.96f), Offset(w * 0.60f, h * 0.96f), 1.5.dp.toPx())
            }
            6 -> {
                // 三叉秘库：中央竖道 + 两侧钩室
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h - 4f), CornerRadius(3f, 3f), style = stroke)
                drawLine(strong, Offset(w * 0.5f, h * 0.20f), Offset(w * 0.5f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(w * 0.24f, h * 0.36f), Offset(w * 0.24f, h * 0.72f), 1.5.dp.toPx())
                drawLine(strong, Offset(w * 0.76f, h * 0.36f), Offset(w * 0.76f, h * 0.72f), 1.5.dp.toPx())
                drawLine(strong, Offset(w * 0.24f, h * 0.72f), Offset(w * 0.76f, h * 0.72f), 1.5.dp.toPx())
            }
            7 -> {
                // 环形核心堡垒：同心圆穹顶
                val r = minOf(w, h) * 0.42f
                drawCircle(softFill, r * 0.72f, Offset(w * 0.5f, h * 0.5f))
                drawCircle(strong, r, Offset(w * 0.5f, h * 0.5f), style = stroke)
            }
            else -> {
                // 双城终章：外城 + 中央内堡
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h - 4f), CornerRadius(3f, 3f), style = stroke)
                drawRoundRect(strong, Offset(w * 0.30f, h * 0.22f), Size(w * 0.40f, h * 0.38f), CornerRadius(2f, 2f), style = stroke)
                drawLine(strong, Offset(2f, h * 0.80f), Offset(w * 0.40f, h * 0.80f), 1.5.dp.toPx())
                drawLine(strong, Offset(w * 0.60f, h * 0.80f), Offset(w - 2f, h * 0.80f), 1.5.dp.toPx())
            }
        }
    }
}
