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
 * 八音盒线性图标（24×24 基准，1.5f 线宽，琴盒机身 + 上方发条/音符）。
 */
val Icons.Outlined.LineMusicBox: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineMusicBox",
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
            // 底部八音盒方匣 (x: 4.0..20.0, y: 10.5..20.5)
            moveTo(6.0f, 10.5f)
            lineTo(18.0f, 10.5f)
            curveTo(19.1f, 10.5f, 20.0f, 11.4f, 20.0f, 12.5f)
            lineTo(20.0f, 18.5f)
            curveTo(20.0f, 19.6f, 19.1f, 20.5f, 18.0f, 20.5f)
            lineTo(6.0f, 20.5f)
            curveTo(4.9f, 20.5f, 4.0f, 19.6f, 4.0f, 18.5f)
            lineTo(4.0f, 12.5f)
            curveTo(4.0f, 11.4f, 4.9f, 10.5f, 6.0f, 10.5f)
            close()
            // 盒身音筒滚轴线与梳齿
            moveTo(7.5f, 14.2f)
            lineTo(16.5f, 14.2f)
            moveTo(9.0f, 14.2f)
            lineTo(9.0f, 17.5f)
            moveTo(12.0f, 14.2f)
            lineTo(12.0f, 17.5f)
            moveTo(15.0f, 14.2f)
            lineTo(15.0f, 17.5f)
            // 上方发条柄杆
            moveTo(12.0f, 10.5f)
            lineTo(12.0f, 5.2f)
            moveTo(9.0f, 5.2f)
            curveTo(9.0f, 3.8f, 10.5f, 3.2f, 12.0f, 4.8f)
            curveTo(13.5f, 3.2f, 15.0f, 3.8f, 15.0f, 5.2f)
            curveTo(15.0f, 6.6f, 13.5f, 7.0f, 12.0f, 5.5f)
            curveTo(10.5f, 7.0f, 9.0f, 6.6f, 9.0f, 5.2f)
        }
    }.build()
}
