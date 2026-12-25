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
 * 氛围谐波线性图标（24×24 基准，1.5f 线宽，双层交织谐波曲线）。
 */
val Icons.Outlined.LineSynthWave: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineSynthWave",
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
            // 主谐波丝带 (x: 2.8..21.2, y: 5.5..18.5)
            moveTo(2.8f, 12.0f)
            curveTo(5.6f, 5.2f, 9.2f, 5.2f, 12.0f, 12.0f)
            curveTo(14.8f, 18.8f, 18.4f, 18.8f, 21.2f, 12.0f)
            // 相位偏移次谐波
            moveTo(2.8f, 14.6f)
            curveTo(6.0f, 10.0f, 9.2f, 10.0f, 12.0f, 14.0f)
            curveTo(14.8f, 18.0f, 18.0f, 15.2f, 21.2f, 9.4f)
        }
    }.build()
}
