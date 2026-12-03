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

val Icons.Outlined.LinePeriodAcne: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LinePeriodAcne",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = addPathNodes("""M 5.37 11.23 A 0.01 0.01 -9 0 0 5.39 11.22 Q 5.29 10.82 5.22 10.45 C 5.05 9.57 5.05 8.65 5.25 7.75 C 5.65 6.05 6.65 4.52 8.11 3.54 C 9.4 2.68 10.99 2.32 12.55 2.42 C 13.98 2.51 15.29 2.99 16.38 3.88 C 17.68 4.94 18.54 6.48 18.81 8.11 Q 18.97 9.02 18.85 9.95 Q 18.77 10.66 18.61 11.22 A 0.01 0.01 0 0 0 18.62 11.23 Q 18.69 11.24 18.72 11.24 C 19.16 11.28 19.53 11.59 19.66 12.01 Q 19.77 12.35 19.77 12.7 C 19.77 13.12 19.69 13.55 19.52 13.94 C 19.24 14.56 18.73 15.01 18.02 14.97 A 0.01 0.01 0 0 0 18.01 14.97 C 17.85 16.39 17.25 17.75 16.41 18.9 Q 15.66 19.94 14.61 20.69 Q 14.06 21.09 13.44 21.33 Q 12.05 21.87 10.67 21.33 C 9.78 20.98 9.02 20.42 8.36 19.75 C 7.25 18.6 6.45 17.17 6.1 15.62 Q 6.02 15.27 6 14.97 A 0.01 0.01 0 0 0 5.98 14.96 C 5.18 15.04 4.63 14.41 4.39 13.72 Q 4.19 13.11 4.24 12.45 C 4.3 11.79 4.67 11.25 5.37 11.23 Z M 18.02 11.41 L 18.19 11.31 A 0.02 0.02 82.8 0 0 18.2 11.29 C 18.43 10.45 18.56 9.58 18.5 8.71 Q 18.47 8.2 18.32 7.64 Q 17.97 6.27 17.1 5.16 Q 16.82 4.79 16.42 4.41 C 16.27 4.27 16.07 4.11 15.86 3.97 C 14.69 3.11 13.25 2.71 11.79 2.77 C 10.4 2.83 9.09 3.26 8 4.09 C 6.77 5.02 5.94 6.39 5.61 7.91 C 5.36 9.04 5.48 10.19 5.79 11.29 A 0.02 0.02 -84.7 0 0 5.8 11.3 L 6.01 11.42 A 0 0 0 0 0 6.02 11.42 Q 6.13 10.73 6.56 10.18 C 7.36 9.13 8.72 8.76 9.96 8.41 C 10.62 8.22 11.3 8.01 11.99 7.72 Q 12.61 7.47 13.13 7.12 C 13.43 6.93 13.72 6.66 13.9 6.35 Q 13.95 6.25 14 6.24 C 14.11 6.18 14.24 6.2 14.27 6.32 Q 14.45 6.98 14.91 7.47 Q 15.12 7.71 15.28 7.83 C 15.43 7.96 15.67 8.14 15.9 8.29 Q 16.01 8.36 16.3 8.59 Q 16.64 8.82 16.94 9.12 Q 17.8 9.98 17.98 11.18 Q 17.99 11.29 18 11.4 A 0.01 0.01 0 0 0 18.02 11.41 Z M 14.02 6.82 C 13.69 7.22 13.25 7.53 12.79 7.77 Q 11.87 8.23 10.83 8.54 Q 10.14 8.76 9.53 8.93 Q 9.13 9.03 8.68 9.2 C 8.18 9.39 7.66 9.64 7.24 10 Q 6.38 10.75 6.35 11.88 Q 6.35 11.98 6.33 12.03 C 6.25 12.15 6.07 12.15 6.01 12.02 C 5.89 11.76 5.67 11.6 5.39 11.6 C 5.1 11.59 4.85 11.77 4.73 12.02 Q 4.62 12.25 4.61 12.51 Q 4.56 13.2 4.82 13.81 Q 4.96 14.11 5.17 14.31 C 5.34 14.47 5.6 14.61 5.84 14.6 Q 5.96 14.6 6 14.56 C 6.13 14.46 6.33 14.48 6.34 14.67 C 6.39 15.33 6.56 16.01 6.8 16.62 Q 7.38 18.14 8.5 19.34 C 9.14 20.02 9.9 20.61 10.75 20.95 C 11.43 21.23 12.16 21.31 12.88 21.12 C 13.6 20.92 14.29 20.51 14.86 20.01 Q 15.37 19.57 15.72 19.15 Q 16.88 17.8 17.39 16.09 Q 17.61 15.4 17.65 14.73 Q 17.67 14.6 17.7 14.56 C 17.79 14.48 17.88 14.48 17.99 14.55 Q 18.08 14.62 18.24 14.6 C 18.61 14.54 18.88 14.32 19.08 14 C 19.34 13.55 19.43 12.98 19.39 12.45 C 19.36 12.16 19.23 11.84 18.98 11.7 Q 18.55 11.46 18.17 11.77 Q 18.07 11.84 17.99 12.02 C 17.92 12.17 17.65 12.13 17.65 11.96 C 17.67 11.05 17.42 10.22 16.82 9.55 C 16.53 9.22 16.21 8.96 15.85 8.72 C 15.61 8.56 15.53 8.5 15.29 8.32 Q 14.93 8.05 14.62 7.72 C 14.37 7.44 14.19 7.16 14.05 6.82 A 0.01 0.01 0 0 0 14.02 6.82 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 9.23 13.51 C 8.73 13.51 8.25 13.35 7.89 12.99 Q 7.82 12.92 7.82 12.84 C 7.8 12.68 7.97 12.6 8.11 12.66 A 0.1 0.08 81.5 0 1 8.13 12.69 C 8.41 13 8.83 13.14 9.23 13.14 C 9.64 13.14 10.04 13 10.32 12.69 A 0.1 0.08 -81.6 0 1 10.34 12.66 C 10.49 12.59 10.65 12.68 10.64 12.84 Q 10.63 12.92 10.56 12.99 C 10.2 13.33 9.73 13.51 9.23 13.51 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 14.78 13.14 C 15.18 13.14 15.6 13 15.86 12.69 A 0.1 0.08 -81.5 0 1 15.9 12.66 C 16.04 12.6 16.2 12.68 16.19 12.84 Q 16.19 12.92 16.1 12.99 C 15.74 13.35 15.28 13.51 14.78 13.51 C 14.27 13.51 13.81 13.33 13.45 12.99 Q 13.37 12.92 13.37 12.84 C 13.35 12.68 13.51 12.6 13.65 12.66 A 0.1 0.08 81.6 0 1 13.69 12.69 C 13.96 13 14.37 13.14 14.78 13.14 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 11.98 15.56 Q 11.75 15.56 11.59 15.72 A 0.06 0.06 9.5 0 1 11.57 15.73 C 11.35 15.84 11.22 15.57 11.38 15.41 C 11.54 15.27 11.77 15.19 11.98 15.19 C 12.2 15.19 12.41 15.26 12.57 15.41 C 12.74 15.57 12.6 15.83 12.39 15.73 A 0.06 0.06 -9.8 0 1 12.36 15.72 Q 12.2 15.56 11.98 15.56 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 12 17.71 C 12.34 17.71 12.71 17.79 12.98 17.97 Q 13.13 18.05 13.04 18.22 A 0.07 0.07 81.2 0 1 13.03 18.24 C 12.95 18.33 12.85 18.31 12.76 18.26 C 12.54 18.12 12.27 18.08 12 18.08 C 11.73 18.08 11.47 18.12 11.25 18.26 C 11.16 18.31 11.06 18.33 10.98 18.24 A 0.07 0.07 -81.2 0 1 10.96 18.23 Q 10.88 18.05 11.01 17.97 C 11.3 17.79 11.67 17.71 12 17.71 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 13.01 9.7 A 0.36 0.36 0 1 0 13.71 9.7 A 0.36 0.36 0 1 0 13.01 9.7 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 11.2 10.85 A 0.35 0.35 0 1 0 11.9 10.85 A 0.35 0.35 0 1 0 11.2 10.85 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 7.7 15.32 A 0.33 0.33 0 1 0 8.37 15.32 A 0.33 0.33 0 1 0 7.7 15.32 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 15.65 15.41 A 0.35 0.35 0 1 0 16.35 15.41 A 0.35 0.35 0 1 0 15.65 15.41 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 14.82 17.2 A 0.33 0.33 0 1 0 15.48 17.2 A 0.33 0.33 0 1 0 14.82 17.2 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 13.81 19.31 A 0.33 0.33 0 1 0 14.48 19.31 A 0.33 0.33 0 1 0 13.81 19.31 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 9.61 19.32 A 0.33 0.33 0 1 0 10.28 19.32 A 0.33 0.33 0 1 0 9.61 19.32 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.52f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
