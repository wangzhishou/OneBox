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
 * 延音踏板线性图标（24×24 基准，1.5f 线宽，踏板底座 + 延伸踏舌）。
 */
val Icons.Outlined.LineSustainPedal: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineSustainPedal",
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
            // 上方踏板底座 (x: 6.2..17.8, y: 3.0..11.2)
            moveTo(8.2f, 3.0f)
            lineTo(15.8f, 3.0f)
            curveTo(16.9f, 3.0f, 17.8f, 3.9f, 17.8f, 5.0f)
            lineTo(17.8f, 10.2f)
            curveTo(17.8f, 11.3f, 16.9f, 12.2f, 15.8f, 12.2f)
            lineTo(8.2f, 12.2f)
            curveTo(7.1f, 12.2f, 6.2f, 11.3f, 6.2f, 10.2f)
            lineTo(6.2f, 5.0f)
            curveTo(6.2f, 3.9f, 7.1f, 3.0f, 8.2f, 3.0f)
            close()
            // 下方金属踏舌 (x: 9.5..14.5, y: 12.2..21.0)
            moveTo(9.8f, 12.2f)
            lineTo(9.4f, 18.6f)
            curveTo(9.3f, 20.0f, 10.5f, 21.0f, 12.0f, 21.0f)
            curveTo(13.5f, 21.0f, 14.7f, 20.0f, 14.6f, 18.6f)
            lineTo(14.2f, 12.2f)
            // 底座微刻横线
            moveTo(9.2f, 7.6f)
            lineTo(14.8f, 7.6f)
        }
    }.build()
}
