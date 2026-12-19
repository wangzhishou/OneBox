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
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons

val Icons.Outlined.LineWeiqi: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    ImageVector.Builder("Outlined.LineWeiqi", 24.dp, 24.dp, 24f, 24f).apply {
        path(
            stroke = SolidColor(Color.Black), strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(3f, 3f)
            lineTo(21f, 3f)
            lineTo(21f, 21f)
            lineTo(3f, 21f)
            close()
            for (v in listOf(8f, 16f)) {
                moveTo(v, 3f)
                lineTo(v, v - 2.6f)
                moveTo(v, v + 2.6f)
                lineTo(v, 21f)
                moveTo(3f, v)
                lineTo(v - 2.6f, v)
                moveTo(v + 2.6f, v)
                lineTo(21f, v)
                moveTo(v - 2.6f, v)
                arcToRelative(2.6f, 2.6f, 0f, true, true, 5.2f, 0f)
                arcToRelative(2.6f, 2.6f, 0f, true, true, -5.2f, 0f)
            }
        }
    }.build()
}
