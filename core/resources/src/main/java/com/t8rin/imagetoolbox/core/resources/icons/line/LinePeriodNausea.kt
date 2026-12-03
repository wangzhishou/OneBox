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

val Icons.Outlined.LinePeriodNausea: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LinePeriodNausea",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = addPathNodes("""M 11.3 3.69 C 11.43 3.4 11.86 3.43 11.94 3.73 Q 11.95 3.79 11.95 3.88 Q 11.95 3.92 11.95 5.11 C 11.95 6.03 12.6 6.76 13.58 6.62 C 13.91 6.58 14.32 6.5 14.74 6.5 C 16.08 6.5 17.29 7.15 18.05 8.26 C 18.98 9.62 19.05 11.3 18.81 12.87 C 18.39 15.38 17.11 17.76 14.91 19.13 C 14.26 19.53 13.55 19.79 12.78 19.87 C 11.03 20.07 9.34 19.38 8.12 18.13 Q 7.69 17.7 7.61 17.62 C 7.18 17.19 6.5 17.19 6.16 17.72 C 5.93 18.09 5.88 18.56 5.88 18.99 Q 5.88 19.68 5.88 20.12 Q 5.88 20.24 5.85 20.3 C 5.77 20.58 5.4 20.58 5.27 20.35 Q 5.23 20.28 5.23 20.05 Q 5.23 18.84 5.24 18.75 C 5.27 18.26 5.36 17.79 5.63 17.37 C 6.11 16.64 7.05 16.46 7.79 16.94 C 7.94 17.03 8.12 17.19 8.25 17.34 Q 8.56 17.67 8.84 17.92 C 9.76 18.75 10.92 19.25 12.16 19.26 Q 13.2 19.27 14.13 18.82 C 15.38 18.2 16.41 17.12 17.09 15.9 Q 18.22 13.86 18.28 11.52 C 18.31 10.2 17.92 8.77 16.85 7.91 Q 15.91 7.13 14.64 7.15 Q 14.39 7.17 13.96 7.22 Q 13.58 7.28 13.46 7.28 C 13.07 7.3 12.71 7.24 12.37 7.05 C 11.77 6.72 11.4 6.15 11.3 5.47 Q 11.26 5.29 11.26 4.91 Q 11.26 4.16 11.26 3.93 Q 11.26 3.75 11.3 3.69 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 8.88 3.7 C 9.02 3.36 9.54 3.45 9.54 3.82 Q 9.55 4.32 9.55 5.34 Q 9.54 5.62 9.64 6.01 Q 9.89 6.98 10.58 7.73 Q 10.74 7.9 11.12 8.25 Q 11.77 8.83 11.96 9.66 Q 12.15 10.42 12 11.28 C 11.78 12.52 11.08 13.64 10 14.29 Q 9.33 14.69 8.59 14.74 Q 8.13 14.76 7.6 14.69 Q 7.35 14.66 7 14.66 Q 5.9 14.66 5.12 15.36 C 4.39 16.03 4.04 16.99 3.92 17.94 C 3.83 18.66 3.86 19.17 3.86 20.12 Q 3.86 20.25 3.84 20.29 C 3.71 20.64 3.21 20.56 3.21 20.17 Q 3.21 19.36 3.22 18.73 C 3.23 17.89 3.36 17.06 3.7 16.29 C 4.07 15.44 4.7 14.71 5.54 14.32 Q 6.26 13.98 7.1 14.01 Q 7.45 14.02 7.9 14.07 C 8.52 14.16 9.15 14.07 9.71 13.72 C 10.91 12.98 11.53 11.52 11.39 10.14 Q 11.3 9.28 10.69 8.73 Q 10.28 8.35 10.15 8.22 C 9.47 7.52 8.99 6.59 8.89 5.63 Q 8.85 5.35 8.86 4.81 Q 8.86 4.26 8.86 3.97 Q 8.85 3.78 8.88 3.7 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 2.41 11.3 C 2.37 11.17 2.44 11.04 2.55 10.96 C 2.91 10.7 3.12 10.32 3.17 9.89 Q 3.19 9.6 3.21 9.51 C 3.34 8.76 3.81 8.1 4.44 7.67 Q 4.51 7.64 4.6 7.6 C 4.87 7.48 5.12 7.73 4.98 8 Q 4.95 8.05 4.82 8.14 C 4.38 8.46 4 8.91 3.87 9.45 C 3.83 9.63 3.82 9.81 3.78 10.03 Q 3.66 10.91 2.97 11.4 Q 2.92 11.45 2.84 11.49 C 2.66 11.58 2.46 11.48 2.41 11.3 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 6 9.59 Q 5.42 10.06 5.32 10.83 C 5.28 11.17 5.27 11.39 5.15 11.7 Q 4.87 12.46 4.18 12.86 Q 4.13 12.9 4.04 12.93 C 3.88 12.98 3.7 12.87 3.66 12.72 C 3.62 12.56 3.71 12.46 3.86 12.37 Q 4.54 11.94 4.65 11.1 Q 4.72 10.61 4.74 10.52 Q 4.91 9.75 5.51 9.25 C 5.59 9.19 5.71 9.08 5.84 9.08 C 6.06 9.07 6.18 9.28 6.09 9.47 Q 6.07 9.52 6 9.59 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 11.74 13.3 C 11.66 13.17 11.73 13 11.85 12.93 Q 11.9 12.89 12.02 12.87 C 12.19 12.83 12.32 12.77 12.45 12.68 C 12.76 12.47 13.07 12.37 13.46 12.38 C 13.78 12.4 14.01 12.52 14.26 12.69 C 14.54 12.87 14.87 12.9 15.18 12.74 C 15.3 12.68 15.46 12.55 15.6 12.5 Q 16.26 12.21 16.9 12.61 Q 17.05 12.7 17.19 12.81 Q 17.2 12.82 17.37 12.89 Q 17.52 12.94 17.55 13.1 C 17.61 13.34 17.39 13.53 17.15 13.46 C 17.03 13.43 16.89 13.37 16.77 13.29 C 16.67 13.21 16.55 13.12 16.43 13.07 Q 16.12 12.94 15.8 13.1 C 15.7 13.15 15.57 13.25 15.46 13.32 Q 14.82 13.64 14.15 13.36 C 14.05 13.3 13.94 13.24 13.83 13.16 C 13.61 12.99 13.31 12.98 13.05 13.07 C 12.93 13.11 12.81 13.2 12.71 13.26 C 12.46 13.41 11.91 13.64 11.74 13.3 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 20.6 13.3 Q 20.8 13.29 20.89 13.49 C 21.11 13.93 21.13 14.48 20.98 14.97 Q 20.83 15.57 20.38 16 C 20.24 16.14 20.08 16.24 19.9 16.38 Q 19.33 16.8 19.22 17.51 Q 19.21 17.62 19.21 17.84 Q 19.21 18.02 19.18 18.07 C 19.11 18.24 18.9 18.31 18.74 18.19 C 18.61 18.11 18.61 17.97 18.6 17.83 C 18.57 17.01 18.92 16.31 19.59 15.86 C 19.9 15.64 20.15 15.4 20.3 15.05 Q 20.59 14.37 20.32 13.69 A 0.16 0.16 -57.6 0 1 20.3 13.64 Q 20.3 13.32 20.6 13.3 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 14.18 15.26 A 0.74 0.73 -177.9 0 1 14.95 14.56 A 0.74 0.73 -177.9 0 1 15.66 15.31 A 0.74 0.73 -177.9 0 1 14.9 16.01 A 0.74 0.73 -177.9 0 1 14.18 15.26 Z M 15.21 15.3 A 0.29 0.29 0 0 0 14.92 15.01 A 0.29 0.29 0 0 0 14.64 15.3 A 0.29 0.29 0 0 0 14.92 15.57 A 0.29 0.29 0 0 0 15.21 15.3 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 12.3 15.78 A 0.9 0.89 -5.6 0 1 11.49 16.74 A 0.9 0.89 -5.6 0 1 10.52 15.95 A 0.9 0.89 -5.6 0 1 11.33 14.99 A 0.9 0.89 -5.6 0 1 12.3 15.78 Z M 11.83 15.87 A 0.43 0.43 0 0 0 11.42 15.44 A 0.43 0.43 0 0 0 10.99 15.87 A 0.43 0.43 0 0 0 11.42 16.29 A 0.43 0.43 0 0 0 11.83 15.87 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 21.11 16.3 Q 21.26 16.14 21.45 16.24 C 21.71 16.34 21.57 16.85 21.49 17.04 Q 21.31 17.49 20.96 17.8 C 20.75 17.97 20.6 18.14 20.54 18.35 Q 20.43 18.66 20.46 18.97 Q 20.47 19.16 20.47 19.22 A 0.14 0.13 -39.5 0 1 20.47 19.27 Q 20.41 19.52 20.15 19.49 C 19.99 19.49 19.91 19.38 19.9 19.21 C 19.82 18.66 19.91 18.03 20.3 17.62 Q 20.37 17.55 20.55 17.4 Q 20.93 17.07 21.03 16.6 C 21.05 16.52 21.05 16.38 21.11 16.3 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 14.17 17.44 A 0.63 0.63 0 0 1 13.54 18.06 A 0.63 0.63 0 0 1 12.92 17.44 A 0.63 0.63 0 0 1 13.54 16.81 A 0.63 0.63 0 0 1 14.17 17.44 Z M 13.74 17.45 A 0.2 0.2 0 0 0 13.54 17.24 A 0.2 0.2 0 0 0 13.35 17.45 A 0.2 0.2 0 0 0 13.54 17.64 A 0.2 0.2 0 0 0 13.74 17.45 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
