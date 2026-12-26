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
 * 奇匣盲盒线性图标（24x24 视口，22x22 安全区，1.5f 圆角描边）：
 * 几何六角立体盒体 + 微启盒盖缝 + 顶部一点星芒。
 */
val Icons.Outlined.LineMysteryBox: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineMysteryBox",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        val strokeColor = SolidColor(Color.Black)
        // 外框六边形立方体
        path(
            stroke = strokeColor,
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 5.2f)
            lineTo(19.5f, 9.2f)
            lineTo(19.5f, 16.8f)
            lineTo(12f, 20.8f)
            lineTo(4.5f, 16.8f)
            lineTo(4.5f, 9.2f)
            close()
        }
        // 前棱 Y 字折线与盒盖缝
        path(
            stroke = strokeColor,
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4.5f, 9.2f)
            lineTo(12f, 13.2f)
            lineTo(19.5f, 9.2f)
            moveTo(12f, 13.2f)
            lineTo(12f, 20.8f)
        }
        // 盒盖顶面的四芒星光
        path(
            stroke = strokeColor,
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 1.8f)
            lineTo(12f, 3.6f)
            moveTo(8.3f, 3.1f)
            lineTo(9.3f, 4.1f)
            moveTo(15.7f, 3.1f)
            lineTo(14.7f, 4.1f)
        }
    }.build()
}
