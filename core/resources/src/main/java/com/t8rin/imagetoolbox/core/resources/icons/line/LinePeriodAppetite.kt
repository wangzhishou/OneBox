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

val Icons.Outlined.LinePeriodAppetite: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LinePeriodAppetite",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = addPathNodes("""M 20.66 2.4 C 20.95 2.42 21.22 2.66 21.23 2.95 Q 21.23 3.17 21.23 3.49 Q 21.23 19.56 21.23 19.64 C 21.23 19.97 21.23 20.28 21.14 20.59 C 20.99 21.08 20.6 21.46 20.08 21.57 C 19.63 21.66 19.14 21.54 18.8 21.23 C 18.38 20.88 18.25 20.33 18.27 19.78 Q 18.41 16.18 18.7 12.4 C 18.71 12.23 18.65 12.1 18.49 12 C 18 11.69 17.67 11.3 17.52 10.75 C 17.43 10.39 17.43 10.07 17.41 9.59 Q 17.4 8.41 17.55 7.25 Q 17.67 6.29 17.95 5.34 C 18.17 4.61 18.49 3.86 18.92 3.25 Q 19.02 3.1 19.18 2.95 Q 19.79 2.35 20.66 2.4 Z M 20.68 2.99 A 0.11 0.11 0 0 0 20.6 2.94 C 19.95 2.93 19.53 3.27 19.21 3.8 C 18.65 4.75 18.33 5.81 18.15 6.89 C 17.99 7.92 17.95 8.98 17.98 10.03 C 17.99 10.59 18.13 11.05 18.58 11.39 C 18.71 11.5 18.88 11.6 18.98 11.7 C 19.18 11.9 19.26 12.2 19.24 12.48 C 19.05 14.91 18.92 17.3 18.82 19.54 C 18.81 19.92 18.8 20.29 18.97 20.59 Q 19.14 20.9 19.45 21 C 19.83 21.12 20.23 21.03 20.47 20.72 C 20.64 20.51 20.68 20.17 20.68 19.89 Q 20.7 3.03 20.68 3.02 Q 20.68 3.01 20.68 2.99 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 3.38 2.97 A 0.01 0.01 0 0 0 3.36 2.98 Q 3.33 6.76 3.33 7.25 Q 3.32 7.7 3.37 7.91 Q 3.49 8.42 3.87 8.77 C 3.97 8.88 4.15 8.98 4.26 9.09 Q 4.72 9.52 4.77 10.19 Q 4.77 10.3 4.77 10.63 Q 4.59 16.7 4.5 19.81 C 4.5 20.05 4.51 20.29 4.62 20.51 C 4.98 21.26 6.09 21.24 6.4 20.44 C 6.49 20.2 6.48 19.97 6.48 19.64 Q 6.48 19.56 6.45 18.87 Q 6.36 15.29 6.25 10.36 Q 6.23 9.59 6.76 9.09 Q 6.78 9.08 7.02 8.88 Q 7.69 8.34 7.67 7.43 Q 7.66 5.98 7.63 2.99 A 0.03 0.03 -2.7 0 0 7.61 2.97 C 7.3 2.99 7.16 2.66 7.42 2.48 C 7.67 2.3 8.03 2.47 8.14 2.74 Q 8.18 2.85 8.2 3.14 Q 8.22 6.83 8.22 7.48 C 8.24 8.21 7.93 8.88 7.35 9.32 C 7.26 9.38 7.15 9.47 7.08 9.55 Q 6.79 9.88 6.8 10.3 Q 6.96 16.7 7.03 19.8 C 7.04 20.17 6.99 20.56 6.8 20.88 Q 6.52 21.34 6.05 21.51 C 5.56 21.69 4.95 21.61 4.54 21.27 C 4.12 20.92 3.95 20.4 3.96 19.86 Q 4.15 13.02 4.22 10.3 Q 4.23 9.89 3.95 9.55 Q 3.91 9.49 3.67 9.32 C 3.21 8.98 2.92 8.49 2.81 7.95 Q 2.76 7.7 2.77 7.11 Q 2.78 6.84 2.81 3.01 C 2.81 2.67 2.98 2.44 3.32 2.42 C 3.55 2.39 3.79 2.52 3.73 2.78 C 3.69 2.95 3.53 2.98 3.38 2.97 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 4.99 3.01 L 4.99 6.91 A 0.13 0.12 -39.1 0 1 4.98 6.93 Q 4.93 7.13 4.72 7.15 C 4.52 7.16 4.44 7 4.44 6.83 Q 4.44 4.57 4.44 2.87 Q 4.44 2.63 4.59 2.51 C 4.71 2.4 4.91 2.38 5.06 2.46 C 5.29 2.59 5.27 2.89 5.02 2.98 A 0.04 0.04 80.5 0 0 4.99 3.01 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 6.01 2.97 C 5.7 2.86 5.82 2.46 6.11 2.42 Q 6.41 2.38 6.53 2.62 Q 6.57 2.71 6.57 2.93 Q 6.57 4.1 6.57 6.88 C 6.57 7.24 6.02 7.24 6.02 6.84 Q 6.02 3.62 6.02 2.99 A 0.01 0.01 -79.5 0 0 6.01 2.97 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 12.95 4.23 C 13.11 4.23 13.22 4.29 13.34 4.41 Q 14.28 5.4 15.34 6.5 Q 15.51 6.69 15.54 6.77 C 15.65 7.05 15.45 7.33 15.14 7.33 Q 14.76 7.33 14.28 7.33 A 0.01 0.01 -0.5 0 0 14.27 7.36 Q 14.27 9.57 14.27 10.01 Q 14.27 10.23 14.24 10.31 C 14.16 10.52 13.97 10.68 13.73 10.68 Q 13.68 10.68 12.95 10.68 Q 12.23 10.68 12.16 10.68 C 11.93 10.68 11.73 10.52 11.65 10.31 Q 11.63 10.23 11.63 10.01 Q 11.63 9.57 11.63 7.36 A 0.01 0.01 0.5 0 0 11.61 7.33 Q 11.13 7.33 10.76 7.33 C 10.45 7.33 10.26 7.05 10.35 6.77 Q 10.39 6.69 10.55 6.5 Q 11.61 5.4 12.56 4.41 C 12.67 4.29 12.78 4.23 12.95 4.23 Z M 14.88 6.81 L 12.95 4.79 A 0.01 0.01 0 0 0 12.94 4.79 L 11.02 6.8 A 0.01 0.01 0 0 0 11.04 6.83 Q 11.47 6.83 11.91 6.83 Q 12.04 6.83 12.11 6.92 Q 12.16 6.99 12.15 7.15 Q 12.15 7.23 12.15 10.04 Q 12.15 10.11 12.15 10.12 A 0.05 0.05 0 0 0 12.2 10.18 L 13.7 10.18 A 0.04 0.04 0 0 0 13.74 10.15 Q 13.74 10.12 13.74 10.11 Q 13.76 9.75 13.74 7.11 C 13.74 6.88 13.85 6.83 14.08 6.83 Q 14.41 6.83 14.88 6.83 A 0 0 0 0 0 14.88 6.81 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 12.99 13.15 Q 13.7 13.15 13.7 13.15 C 14.01 13.16 14.27 13.4 14.27 13.73 Q 14.27 13.93 14.27 16.57 A 0.03 0.03 0 0 0 14.28 16.58 Q 14.94 16.59 15.06 16.58 Q 15.28 16.58 15.38 16.63 C 15.62 16.77 15.69 17.08 15.5 17.28 Q 13.97 18.91 13.34 19.58 Q 13.21 19.73 12.99 19.73 Q 12.79 19.73 12.66 19.58 Q 12.03 18.91 10.5 17.28 C 10.31 17.08 10.37 16.77 10.61 16.63 Q 10.71 16.58 10.94 16.58 Q 11.06 16.59 11.71 16.58 A 0.03 0.03 0 0 0 11.73 16.57 Q 11.73 13.93 11.73 13.73 C 11.73 13.4 11.97 13.16 12.3 13.15 Q 12.3 13.15 12.99 13.15 Z M 13.01 19.17 Q 13.01 19.17 13.01 19.17 A 0.01 0 4.1 0 0 13.01 19.15 L 14.91 17.12 A 0.01 0.01 0 0 0 14.91 17.1 Q 14.6 17.1 14 17.1 Q 13.86 17.1 13.8 17.01 Q 13.76 16.94 13.76 16.78 Q 13.76 15.76 13.76 13.79 C 13.76 13.73 13.77 13.67 13.69 13.67 Q 13.33 13.67 12.99 13.67 Q 12.66 13.67 12.31 13.67 C 12.23 13.67 12.24 13.73 12.24 13.79 Q 12.24 15.76 12.24 16.78 Q 12.24 16.94 12.2 17.01 Q 12.14 17.1 12 17.1 Q 11.4 17.1 11.09 17.1 A 0.01 0.01 0 0 0 11.09 17.13 L 12.99 19.15 A 0.01 0 -4.2 0 0 12.99 19.17 Q 12.99 19.17 13.01 19.17 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
