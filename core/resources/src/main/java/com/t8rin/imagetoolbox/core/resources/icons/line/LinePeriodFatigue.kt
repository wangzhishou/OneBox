/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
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
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons

val Icons.Outlined.LinePeriodFatigue: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LinePeriodFatigue",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = addPathNodes("""M 6.35 8.65 C 6.07 8.34 5.95 8.01 5.95 7.58 Q 5.95 5.75 5.95 4.05 C 5.95 3.12 6.64 2.4 7.57 2.4 Q 14.39 2.4 16.25 2.4 C 16.72 2.4 17.14 2.57 17.46 2.92 C 17.68 3.18 17.85 3.53 17.87 3.89 Q 17.87 4.02 17.87 4.02 A 0.03 0.03 87.8 0 0 17.88 4.03 C 18.03 4.05 18.34 4.02 18.52 4.06 Q 19.02 4.18 19.19 4.66 Q 19.24 4.81 19.24 5.14 Q 19.24 5.84 19.24 6.51 Q 19.24 6.82 19.19 6.97 C 19.06 7.35 18.72 7.58 18.32 7.58 Q 18.1 7.57 17.88 7.58 A 0.02 0.02 0 0 0 17.87 7.6 Q 17.87 8.14 17.56 8.57 A 0.02 0.02 0 0 0 17.56 8.6 Q 17.97 8.98 18.22 9.33 Q 18.89 10.28 18.9 11.44 Q 18.9 11.73 18.92 11.83 A 0.02 0.02 0 0 0 18.93 11.85 C 19.71 11.92 20.23 12.52 20.24 13.3 Q 20.24 13.77 20.23 13.94 Q 20.2 14.42 19.88 14.79 Q 19.48 15.25 18.8 15.26 A 0.02 0.02 0 0 0 18.78 15.28 C 18.61 16.11 18.29 16.98 17.9 17.73 Q 17.03 19.34 15.63 20.38 C 14.13 21.48 12.21 21.9 10.4 21.37 C 7.63 20.56 5.8 18.02 5.23 15.28 A 0.03 0.03 84.1 0 0 5.2 15.26 C 4.38 15.26 3.79 14.64 3.76 13.83 Q 3.76 13.75 3.76 13.28 Q 3.76 13.01 3.86 12.76 Q 4.15 12.03 4.93 11.86 Q 4.96 11.86 5.08 11.85 A 0.02 0.02 0 0 0 5.1 11.82 Q 5.1 11.65 5.1 11.34 C 5.14 10.29 5.58 9.41 6.35 8.69 A 0.03 0.03 0 0 0 6.35 8.65 Z M 17.3 3.97 A 1.01 1.01 0 0 0 16.3 2.96 L 7.54 2.96 A 1.01 1.01 0 0 0 6.53 3.97 L 6.53 7.63 A 1.01 1.01 0 0 0 7.54 8.63 L 16.3 8.63 A 1.01 1.01 0 0 0 17.3 7.63 L 17.3 3.97 Z M 17.87 4.62 L 17.87 6.99 A 0.03 0.03 0 0 0 17.9 7.02 L 18.32 7.02 A 0.37 0.35 90 0 0 18.67 6.65 L 18.67 4.96 A 0.37 0.35 90 0 0 18.32 4.59 L 17.9 4.59 A 0.03 0.03 0 0 0 17.87 4.62 Z M 17.1 8.98 Q 16.72 9.21 16.21 9.21 Q 11.79 9.2 7.61 9.2 Q 7.15 9.2 6.83 9.04 A 0.03 0.03 37.3 0 0 6.8 9.04 Q 5.86 9.88 5.69 11.1 C 5.65 11.39 5.68 11.79 5.66 12.05 C 5.66 12.23 5.65 12.34 5.49 12.4 Q 5.45 12.43 5.25 12.43 Q 5.07 12.41 5.01 12.43 Q 4.47 12.56 4.35 13.08 C 4.32 13.26 4.34 13.48 4.34 13.66 C 4.32 14.07 4.46 14.44 4.85 14.62 C 5.01 14.7 5.19 14.7 5.37 14.68 C 5.57 14.65 5.71 14.71 5.75 14.93 Q 5.75 14.97 5.78 15.09 Q 6.12 16.77 7.03 18.14 C 8.18 19.83 9.99 21.05 12.08 21.02 C 13.84 21.01 15.46 20.05 16.57 18.69 C 17.44 17.61 18 16.33 18.25 14.97 C 18.29 14.76 18.38 14.65 18.61 14.68 C 18.86 14.7 19.06 14.7 19.27 14.56 Q 19.63 14.33 19.66 13.86 Q 19.66 13.83 19.66 13.43 Q 19.66 13.16 19.62 13.01 C 19.51 12.66 19.22 12.43 18.83 12.41 C 18.7 12.41 18.57 12.44 18.48 12.38 Q 18.34 12.3 18.34 12.15 C 18.34 11.68 18.35 11.39 18.31 11.06 Q 18.13 9.82 17.14 8.98 A 0.03 0.03 49.9 0 0 17.1 8.98 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 9.74 7.17 A 0.66 0.66 0 0 1 9.1 7.82 L 8.01 7.82 A 0.66 0.66 0 0 1 7.35 7.17 L 7.34 4.5 A 0.66 0.66 0 0 1 7.99 3.85 L 9.09 3.85 A 0.66 0.66 0 0 1 9.74 4.49 L 9.74 7.17 Z M 9.2 4.5 A 0.12 0.12 0 0 0 9.07 4.4 L 8.01 4.4 A 0.12 0.12 0 0 0 7.9 4.5 L 7.9 7.15 A 0.12 0.12 0 0 0 8.01 7.28 L 9.07 7.28 A 0.12 0.12 0 0 0 9.2 7.15 L 9.2 4.5 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 8.78 14 C 9.26 14 9.71 13.78 9.99 13.4 Q 10.06 13.28 10.13 13.26 C 10.37 13.16 10.6 13.36 10.52 13.62 Q 10.49 13.69 10.35 13.86 C 9.96 14.32 9.39 14.56 8.78 14.56 C 8.18 14.56 7.61 14.32 7.22 13.86 Q 7.08 13.69 7.05 13.62 C 6.97 13.37 7.2 13.17 7.43 13.26 Q 7.49 13.28 7.58 13.4 C 7.84 13.78 8.31 14 8.78 14 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 15.22 14.56 C 14.61 14.56 14.04 14.32 13.65 13.86 Q 13.51 13.69 13.48 13.62 C 13.4 13.36 13.63 13.16 13.87 13.26 Q 13.94 13.28 14.01 13.4 C 14.29 13.78 14.74 14 15.22 14 C 15.69 14 16.14 13.78 16.42 13.4 Q 16.51 13.28 16.56 13.26 C 16.8 13.17 17.03 13.37 16.95 13.62 Q 16.92 13.69 16.78 13.86 C 16.39 14.32 15.82 14.56 15.22 14.56 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
