/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.t8rin.imagetoolbox.core.resources.icons.line

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons

val Icons.Outlined.LineSnakeGame: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    ImageVector.Builder(
        name = "Outlined.LineSnakeGame",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        // 蜿蜒 S 形蛇身 + 向上张望的蛇头轮廓，居中落在 22×22 安全区内
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(19.5f, 19.5f)
            lineTo(8.5f, 19.5f)
            curveTo(5.74f, 19.5f, 3.5f, 17.26f, 3.5f, 14.5f)
            curveTo(3.5f, 11.74f, 5.74f, 9.5f, 8.5f, 9.5f)
            lineTo(13.5f, 9.5f)
            curveTo(15.43f, 9.5f, 17f, 7.93f, 17f, 6f)
            curveTo(17f, 4.9f, 16.1f, 4f, 15f, 4f)
            lineTo(10.5f, 4f)
            curveTo(8.57f, 4f, 7f, 5.57f, 7f, 7.5f)
        }
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(9f, 14.5f)
            lineTo(15.5f, 14.5f)
            curveTo(17.99f, 14.5f, 20f, 16.51f, 20f, 19f)
        }
        // 蛇头前方圆润果实
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(20.5f, 6.5f)
            arcTo(1.75f, 1.75f, 0f, true, true, 17f, 6.5f)
            arcTo(1.75f, 1.75f, 0f, true, true, 20.5f, 6.5f)
            close()
        }
        // 蛇头小眼点
        path(
            fill = SolidColor(Color.Black),
            stroke = null,
        ) {
            moveTo(14.7f, 6.0f)
            arcTo(0.8f, 0.8f, 0f, true, true, 13.1f, 6.0f)
            arcTo(0.8f, 0.8f, 0f, true, true, 14.7f, 6.0f)
            close()
        }
    }.build()
}
