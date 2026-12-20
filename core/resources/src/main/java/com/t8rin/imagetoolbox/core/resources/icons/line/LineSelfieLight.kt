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
 * 自拍补光灯线性图标（24×24 基准，1.5f 线宽，环形光源 + 居中人像轮廓）。
 */
val Icons.Outlined.LineSelfieLight: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineSelfieLight",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        // 居中补光环 (cx=12, cy=12, r=6.2)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 5.8f)
            arcTo(6.2f, 6.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 5.8f)
            close()
        }
        // 环内人像头部 (cx=12, cy=10.5, r=1.7)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 8.8f)
            arcTo(1.7f, 1.7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 8.8f)
            close()
        }
        // 环内人像肩弧
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(9.1f, 15.2f)
            curveTo(9.8f, 13.7f, 14.2f, 13.7f, 14.9f, 15.2f)
        }
        // 外圈 8 向光芒短线（边界 2.2..21.8，严格居中）
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 2.2f)
            lineTo(12f, 3.5f)
            moveTo(12f, 20.5f)
            lineTo(12f, 21.8f)
            moveTo(2.2f, 12f)
            lineTo(3.5f, 12f)
            moveTo(20.5f, 12f)
            lineTo(21.8f, 12f)
            moveTo(5.1f, 5.1f)
            lineTo(6.0f, 6.0f)
            moveTo(18.9f, 5.1f)
            lineTo(18.0f, 6.0f)
            moveTo(5.1f, 18.9f)
            lineTo(6.0f, 18.0f)
            moveTo(18.9f, 18.9f)
            lineTo(18.0f, 18.0f)
        }
    }.build()
}
