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
 * 电钢琴线性图标（24×24 基准，1.5f 线宽，合成器面板 + 琴键）。
 */
val Icons.Outlined.LineElectricPiano: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineElectricPiano",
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
            // 矩形圆角机身 (x: 3.0..21.0, y: 4.5..19.5)
            moveTo(5.0f, 4.5f)
            lineTo(19.0f, 4.5f)
            curveTo(20.1f, 4.5f, 21.0f, 5.4f, 21.0f, 6.5f)
            lineTo(21.0f, 17.5f)
            curveTo(21.0f, 18.6f, 20.1f, 19.5f, 19.0f, 19.5f)
            lineTo(5.0f, 19.5f)
            curveTo(3.9f, 19.5f, 3.0f, 18.6f, 3.0f, 17.5f)
            lineTo(3.0f, 6.5f)
            curveTo(3.0f, 5.4f, 3.9f, 4.5f, 5.0f, 4.5f)
            close()
            // 控制台与琴键分界线
            moveTo(3.0f, 11.2f)
            lineTo(21.0f, 11.2f)
            // 上方两个微调旋钮/滑轨标记
            moveTo(6.5f, 7.9f)
            lineTo(10.5f, 7.9f)
            moveTo(14.5f, 7.9f)
            lineTo(17.5f, 7.9f)
            // 下方琴键分隔
            moveTo(7.5f, 11.2f)
            lineTo(7.5f, 16.0f)
            moveTo(12.0f, 11.2f)
            lineTo(12.0f, 19.5f)
            moveTo(16.5f, 11.2f)
            lineTo(16.5f, 16.0f)
        }
    }.build()
}
