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

val Icons.Outlined.LinePeriodCramps: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LinePeriodCramps",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = addPathNodes("""M 6.2 15.49 A 0.01 0.01 0 0 0 6.18 15.5 C 6.01 16.71 6.08 17.95 6.29 19.14 Q 6.35 19.46 6.45 19.89 Q 6.49 20.05 6.46 20.11 C 6.43 20.2 6.35 20.28 6.26 20.29 Q 6.01 20.31 5.96 20.07 Q 5.91 19.91 5.8 19.34 Q 5.65 18.55 5.59 17.73 Q 5.47 15.98 5.88 14.36 Q 6.11 13.38 6.46 12.54 Q 6.68 12.02 7.02 11.19 Q 7.23 10.68 7.39 10.13 Q 7.72 8.96 7.58 7.76 Q 7.53 7.2 7.4 6.62 C 7.22 5.78 7.02 4.96 6.79 4.12 Q 6.76 3.98 6.76 3.93 C 6.8 3.7 7.09 3.63 7.22 3.82 C 7.28 3.87 7.28 3.94 7.3 4.02 Q 7.62 5.17 7.87 6.3 C 7.95 6.62 8.01 7.03 8.06 7.29 Q 8.15 7.93 8.15 8.53 C 8.15 9.38 7.95 10.21 7.65 11.02 C 7.38 11.73 7.07 12.37 6.81 13.07 A 0.02 0.02 0 0 0 6.83 13.1 Q 7.64 13.53 8.57 13.77 Q 12.25 14.79 15.88 13.64 Q 16.57 13.41 17.17 13.11 A 0.02 0.02 66.4 0 0 17.18 13.07 Q 17.07 12.8 16.89 12.37 C 16.57 11.63 16.32 11.05 16.13 10.38 Q 15.78 9.19 15.87 7.94 Q 15.93 7.24 16.11 6.44 Q 16.4 5.1 16.73 3.89 C 16.79 3.71 17 3.66 17.15 3.77 C 17.25 3.85 17.25 3.96 17.22 4.1 Q 17.16 4.3 16.83 5.62 Q 16.62 6.47 16.47 7.33 Q 16.22 8.79 16.62 10.19 C 16.84 10.98 17.24 11.83 17.52 12.51 C 18.15 14.05 18.48 15.67 18.41 17.32 Q 18.38 18.18 18.26 18.99 Q 18.18 19.44 18.04 20.05 C 17.95 20.44 17.44 20.31 17.53 19.94 Q 17.84 18.61 17.89 17.3 Q 17.93 16.45 17.8 15.52 A 0.01 0.01 80.6 0 0 17.79 15.5 C 16.32 15.75 14.93 16.38 13.81 17.36 Q 13.28 17.83 12.81 18.41 C 12.46 18.85 11.82 18.92 11.38 18.59 Q 11.29 18.52 11.1 18.3 Q 10.6 17.71 10.16 17.32 Q 9.04 16.35 7.63 15.87 Q 6.93 15.62 6.2 15.49 Z M 6.62 13.61 Q 6.42 14.22 6.27 14.96 A 0.01 0.01 0 0 0 6.28 14.98 Q 7.39 15.17 8.42 15.62 Q 9.79 16.21 10.85 17.25 Q 11.21 17.61 11.56 18.04 Q 11.66 18.16 11.72 18.2 C 11.89 18.3 12.11 18.3 12.27 18.2 Q 12.33 18.16 12.51 17.96 C 13.41 16.87 14.55 16.02 15.85 15.52 Q 16.75 15.15 17.7 14.98 A 0.01 0.01 -10.5 0 0 17.71 14.97 Q 17.58 14.26 17.36 13.61 A 0.01 0.01 -22.7 0 0 17.35 13.59 C 16.85 13.85 16.3 14.07 15.77 14.23 C 13.59 14.87 11.26 14.95 9.03 14.43 Q 7.99 14.19 7.05 13.79 Q 6.81 13.68 6.64 13.59 A 0.01 0.01 0 0 0 6.62 13.61 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 4.81 9.2 Q 5.32 9.52 5.73 9.8 Q 5.86 9.89 5.89 9.91 C 6.12 10.15 5.82 10.49 5.55 10.29 Q 5.41 10.21 4.41 9.55 Q 4.19 9.4 4.24 9.14 Q 4.25 9.07 4.34 8.95 Q 4.44 8.81 4.63 8.59 A 0.01 0.01 37.1 0 0 4.63 8.57 Q 4.29 8.35 3.81 8.02 C 3.57 7.85 3.72 7.48 4 7.55 Q 4.06 7.56 4.16 7.64 Q 4.58 7.91 4.9 8.13 Q 5.12 8.28 5.15 8.34 C 5.29 8.54 5.19 8.72 5.03 8.91 Q 5.01 8.94 4.81 9.17 A 0.01 0.01 -54.1 0 0 4.81 9.2 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 19.18 9.2 A 0.01 0.01 54 0 0 19.18 9.17 Q 18.99 8.94 18.98 8.91 C 18.81 8.72 18.71 8.54 18.84 8.34 Q 18.88 8.28 19.09 8.13 Q 19.43 7.91 19.84 7.64 Q 19.94 7.56 20 7.55 C 20.28 7.48 20.43 7.85 20.2 8.01 Q 19.7 8.35 19.37 8.57 A 0.01 0.01 -37.2 0 0 19.37 8.59 Q 19.57 8.81 19.66 8.95 Q 19.76 9.07 19.77 9.14 Q 19.8 9.4 19.59 9.55 Q 18.58 10.21 18.46 10.29 C 18.18 10.49 17.88 10.15 18.11 9.91 Q 18.13 9.89 18.28 9.8 Q 18.68 9.52 19.18 9.2 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 4.07 11.63 A 0.01 0.01 0 0 0 4.09 11.64 Q 4.64 11.51 5.01 11.43 C 5.34 11.36 5.46 11.85 5.1 11.94 Q 4.63 12.05 4.18 12.15 C 3.95 12.2 3.78 12.24 3.64 12.07 Q 3.55 11.97 3.55 11.79 Q 3.55 11.75 3.55 11.24 A 0.01 0.01 0 0 0 3.54 11.23 Q 3.07 11.36 2.81 11.43 C 2.68 11.48 2.56 11.49 2.47 11.39 C 2.36 11.27 2.38 11.1 2.5 11.01 Q 2.54 10.97 2.65 10.94 Q 3.3 10.77 3.57 10.69 Q 3.69 10.65 3.77 10.67 C 3.93 10.68 4.04 10.79 4.07 10.94 Q 4.08 10.98 4.08 11.16 Q 4.08 11.3 4.07 11.63 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 19.93 11.63 Q 19.92 11.29 19.92 11.16 Q 19.92 10.98 19.93 10.94 C 19.96 10.79 20.08 10.68 20.22 10.67 Q 20.3 10.65 20.43 10.69 Q 20.7 10.77 21.34 10.94 Q 21.45 10.97 21.5 11.01 C 21.62 11.1 21.64 11.27 21.52 11.38 C 21.43 11.49 21.32 11.48 21.19 11.43 Q 20.92 11.36 20.46 11.23 A 0.01 0.01 0 0 0 20.45 11.24 Q 20.46 11.75 20.45 11.79 Q 20.45 11.97 20.36 12.07 C 20.21 12.24 20.05 12.2 19.82 12.15 Q 19.36 12.05 18.9 11.94 C 18.54 11.85 18.65 11.36 18.99 11.43 Q 19.35 11.51 19.92 11.64 A 0.01 0.01 0 0 0 19.93 11.63 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 3.97 13.88 A 0.01 0.01 0 0 0 3.95 13.89 C 4.06 14.06 4.15 14.22 4.21 14.36 C 4.27 14.53 4.19 14.72 4.04 14.79 Q 3.51 15.08 3.08 15.28 Q 2.96 15.35 2.84 15.26 C 2.68 15.15 2.69 14.92 2.85 14.83 Q 3.38 14.55 3.65 14.43 A 0.01 0.01 62.2 0 0 3.65 14.41 Q 3.5 14.14 3.48 14.1 Q 3.37 13.91 3.37 13.81 Q 3.36 13.56 3.62 13.46 Q 4.5 13.11 4.58 13.09 C 4.9 12.97 5.08 13.44 4.72 13.58 Q 4.02 13.84 3.97 13.88 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 20.04 13.87 Q 19.98 13.84 19.27 13.58 C 18.91 13.45 19.09 12.97 19.42 13.09 Q 19.5 13.11 20.39 13.45 Q 20.65 13.55 20.64 13.81 Q 20.63 13.91 20.52 14.1 Q 20.49 14.14 20.35 14.41 A 0.01 0.01 0 0 0 20.36 14.42 Q 20.62 14.55 21.15 14.83 C 21.32 14.92 21.32 15.15 21.17 15.26 Q 21.04 15.35 20.92 15.28 Q 20.49 15.06 19.96 14.79 C 19.8 14.72 19.72 14.53 19.79 14.36 C 19.85 14.22 19.95 14.06 20.04 13.89 A 0.01 0.01 0 0 0 20.04 13.87 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 11.63 11.2 A 0.36 0.36 0 1 0 12.37 11.2 A 0.36 0.36 0 1 0 11.63 11.2 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.44f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
