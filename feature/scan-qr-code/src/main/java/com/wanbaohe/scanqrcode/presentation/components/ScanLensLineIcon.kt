/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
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

package com.wanbaohe.scanqrcode.presentation.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.ImageVector.Builder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal val ScanLensLineIcon: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.ScanLensLine",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.Transparent),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4f, 8f)
            lineTo(4f, 4f)
            lineTo(8f, 4f)

            moveTo(16f, 4f)
            lineTo(20f, 4f)
            lineTo(20f, 8f)

            moveTo(4f, 16f)
            lineTo(4f, 20f)
            lineTo(8f, 20f)

            moveTo(16f, 20f)
            lineTo(20f, 20f)
            lineTo(20f, 16f)

            moveTo(12f, 7.2f)
            arcToRelative(4.8f, 4.8f, 0f, true, true, 0f, 9.6f)
            arcToRelative(4.8f, 4.8f, 0f, true, true, 0f, -9.6f)

            moveTo(12f, 10.4f)
            arcToRelative(1.6f, 1.6f, 0f, true, true, 0f, 3.2f)
            arcToRelative(1.6f, 1.6f, 0f, true, true, 0f, -3.2f)
        }
    }.build()
}
