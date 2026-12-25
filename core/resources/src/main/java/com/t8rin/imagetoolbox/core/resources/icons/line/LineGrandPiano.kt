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
 * 三角钢琴线性图标（24×24 基准，1.5f 线宽，俯视琴身弧线 + 底部琴键）。
 */
val Icons.Outlined.LineGrandPiano: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineGrandPiano",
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
            // 三角钢琴俯视流线外框 (x: 3.5..20.5, y: 3.0..20.5)
            moveTo(3.5f, 19.0f)
            lineTo(3.5f, 7.2f)
            curveTo(3.5f, 4.4f, 5.8f, 3.0f, 8.6f, 3.0f)
            curveTo(11.8f, 3.0f, 13.0f, 5.5f, 14.5f, 8.0f)
            curveTo(15.8f, 10.2f, 17.5f, 10.6f, 19.0f, 11.4f)
            curveTo(20.0f, 11.9f, 20.5f, 12.8f, 20.5f, 14.0f)
            lineTo(20.5f, 19.0f)
            curveTo(20.5f, 19.9f, 19.8f, 20.5f, 19.0f, 20.5f)
            lineTo(5.0f, 20.5f)
            curveTo(4.2f, 20.5f, 3.5f, 19.9f, 3.5f, 19.0f)
            close()
            // 琴键分隔横线
            moveTo(3.5f, 15.2f)
            lineTo(20.5f, 15.2f)
            // 极简黑键刻度
            moveTo(8.0f, 15.2f)
            lineTo(8.0f, 18.2f)
            moveTo(12.0f, 15.2f)
            lineTo(12.0f, 18.2f)
            moveTo(16.0f, 15.2f)
            lineTo(16.0f, 18.2f)
        }
    }.build()
}
