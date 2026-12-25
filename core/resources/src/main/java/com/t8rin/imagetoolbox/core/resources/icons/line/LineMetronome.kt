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

package com.t8rin.imagetoolbox.core.resources.icons.line

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.ImageVector.Builder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons

/**
 * 节拍器线性图标（24×24 基准，1.5f 线宽，三角机身 + 倾斜摆锤）。
 */
val Icons.Outlined.LineMetronome: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineMetronome",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // 梯形节拍器主体 (x: 4.5..19.5, y: 3.0..21.0)
            moveTo(9.2f, 3.0f)
            lineTo(14.8f, 3.0f)
            curveTo(15.5f, 3.0f, 16.0f, 3.5f, 16.2f, 4.2f)
            lineTo(19.3f, 19.2f)
            curveTo(19.5f, 20.2f, 18.8f, 21.0f, 17.8f, 21.0f)
            lineTo(6.2f, 21.0f)
            curveTo(5.2f, 21.0f, 4.5f, 20.2f, 4.7f, 19.2f)
            lineTo(7.8f, 4.2f)
            curveTo(8.0f, 3.5f, 8.5f, 3.0f, 9.2f, 3.0f)
            close()
            // 下方挡板横线
            moveTo(5.8f, 16.5f)
            lineTo(18.2f, 16.5f)
            // 中央摆杆向右上方倾斜
            moveTo(12.0f, 16.5f)
            lineTo(15.8f, 6.2f)
        }
        // 摆锤滑块圆点
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(14.5f, 8.2f)
            arcTo(1.35f, 1.35f, 0f, isMoreThanHalf = true, isPositiveArc = true, 14.49f, 8.2f)
            close()
        }
    }.build()
}
