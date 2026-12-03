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

val Icons.Outlined.LinePeriodBreastTender: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LinePeriodBreastTender",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = addPathNodes("""M 9.48 2.54 C 9.63 2.29 10 2.4 10 2.7 Q 9.99 2.96 9.99 3.27 Q 9.98 4.01 9.64 4.66 C 9.25 5.43 8.59 5.9 7.76 6.1 C 7.1 6.27 6.57 6.44 6.09 6.82 C 5.25 7.5 4.83 8.61 4.72 9.66 C 4.64 10.43 4.63 11.19 4.68 11.97 Q 4.73 12.76 4.83 13.33 Q 4.98 14.38 5.29 15.28 Q 5.63 16.22 5.69 16.4 Q 5.92 17.06 6.05 17.87 Q 6.21 18.8 6.22 19.72 Q 6.23 20.37 6.17 21.23 Q 6.16 21.42 6.13 21.48 C 5.99 21.66 5.69 21.62 5.63 21.4 Q 5.62 21.36 5.63 21.26 C 5.74 19.68 5.68 18.1 5.17 16.57 Q 5.07 16.26 4.83 15.58 Q 4.51 14.69 4.34 13.82 Q 4.21 13.03 4.14 11.99 Q 4.08 11.05 4.14 10.05 Q 4.19 9.3 4.36 8.67 Q 4.64 7.59 5.34 6.79 Q 5.94 6.1 6.83 5.8 C 7.18 5.69 7.53 5.62 7.85 5.51 Q 8.93 5.16 9.29 4.09 C 9.45 3.66 9.46 3.2 9.45 2.77 Q 9.43 2.61 9.48 2.54 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 14.24 2.41 C 14.4 2.38 14.52 2.47 14.57 2.62 A 0.12 0.12 39.1 0 1 14.57 2.66 C 14.56 3.14 14.56 3.64 14.72 4.09 Q 15.1 5.24 16.27 5.55 C 16.55 5.62 17 5.73 17.36 5.86 Q 18.13 6.16 18.69 6.78 Q 19.01 7.15 19.25 7.59 Q 19.47 8.03 19.6 8.44 C 19.82 9.19 19.89 10 19.89 10.81 C 19.89 11.01 19.63 11.12 19.47 11 Q 19.35 10.93 19.35 10.77 Q 19.35 10.1 19.28 9.45 C 19.17 8.59 18.84 7.75 18.27 7.11 C 17.88 6.7 17.39 6.43 16.85 6.27 Q 16.53 6.17 16.23 6.1 C 15.73 5.97 15.26 5.74 14.88 5.37 C 14.34 4.84 14.05 4.09 14.03 3.33 Q 14.02 3.11 14.02 2.72 Q 14.02 2.46 14.24 2.41 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 7.27 10.78 C 7.26 10.87 7.2 10.98 7.17 11.08 C 6.82 12.54 6.98 14.39 8.23 15.43 C 8.98 16.05 9.93 16.26 10.88 16.11 C 11.8 15.98 12.69 15.49 13.2 14.68 Q 13.25 14.6 13.38 14.57 C 13.56 14.54 13.72 14.68 13.71 14.87 Q 13.71 14.95 13.61 15.08 C 13.1 15.85 12.27 16.35 11.4 16.58 C 10.53 16.8 9.61 16.76 8.8 16.41 Q 7.64 15.93 7.03 14.84 C 6.41 13.76 6.37 12.44 6.58 11.23 Q 6.63 10.9 6.71 10.66 C 6.83 10.31 7.34 10.42 7.27 10.78 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 17.34 10.75 Q 17.5 10.59 17.7 10.71 A 0.12 0.11 -7.1 0 1 17.72 10.72 Q 18.64 11.63 18.98 12.79 Q 19.29 13.94 19.06 15.14 Q 18.81 16.41 17.89 17.41 Q 17.78 17.55 17.75 17.56 C 17.53 17.68 17.26 17.49 17.34 17.23 Q 17.36 17.2 17.46 17.09 Q 18.27 16.22 18.51 15.08 C 18.82 13.66 18.42 12.19 17.39 11.17 Q 17.28 11.06 17.27 11 Q 17.23 10.84 17.34 10.75 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 17.45 14.18 C 17.45 15.09 17.07 15.91 16.43 16.53 Q 16.34 16.62 16.2 16.59 C 16.04 16.57 15.93 16.4 15.98 16.25 Q 16 16.19 16.1 16.09 C 16.62 15.57 16.89 14.9 16.89 14.18 C 16.89 13.44 16.62 12.78 16.1 12.26 Q 16 12.15 15.98 12.11 C 15.93 11.95 16.04 11.78 16.2 11.76 Q 16.35 11.73 16.43 11.81 C 17.09 12.44 17.45 13.26 17.45 14.18 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 15.73 14.15 C 15.73 14.54 15.61 14.92 15.39 15.25 Q 15.29 15.37 15.23 15.43 A 0.13 0.13 9 0 1 15.21 15.45 C 14.98 15.56 14.75 15.42 14.79 15.16 Q 14.79 15.11 14.9 14.98 Q 15.19 14.62 15.19 14.16 Q 15.17 13.71 14.88 13.35 Q 14.78 13.21 14.78 13.15 C 14.74 12.91 14.97 12.77 15.19 12.88 A 0.13 0.13 -9.8 0 1 15.21 12.89 Q 15.28 12.96 15.38 13.08 C 15.61 13.39 15.73 13.78 15.73 14.15 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 8.35 21.48 C 8.22 21.67 7.92 21.62 7.85 21.4 Q 7.83 21.35 7.85 21.24 Q 7.89 20.91 7.93 20.2 Q 8 18.7 7.68 17.37 Q 7.63 17.18 7.65 17.12 C 7.69 16.99 7.83 16.91 7.98 16.93 C 8.11 16.96 8.18 17.06 8.22 17.2 Q 8.54 18.65 8.48 20.13 Q 8.46 20.6 8.4 21.25 Q 8.39 21.42 8.35 21.48 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 16.52 17.88 C 16.68 17.82 16.87 17.89 16.91 18.07 Q 16.92 18.12 16.91 18.26 C 16.71 19.23 16.74 20.25 16.86 21.25 Q 16.88 21.43 16.76 21.53 C 16.63 21.65 16.43 21.61 16.34 21.46 Q 16.3 21.41 16.29 21.28 Q 16.21 20.33 16.21 19.74 Q 16.21 18.92 16.36 18.11 C 16.38 18.01 16.43 17.93 16.52 17.88 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
