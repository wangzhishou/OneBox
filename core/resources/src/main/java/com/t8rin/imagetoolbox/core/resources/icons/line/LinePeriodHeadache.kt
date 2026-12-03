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

val Icons.Outlined.LinePeriodHeadache: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LinePeriodHeadache",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = addPathNodes("""M 6.09 4.98 Q 5.35 4.44 4.64 3.92 C 4.44 3.77 4.56 3.46 4.81 3.5 Q 4.87 3.51 4.96 3.58 Q 6.22 4.49 6.69 4.85 C 6.83 4.94 6.81 5.17 6.64 5.25 Q 6.15 5.48 5.78 5.64 A 0.01 0.01 49.3 0 0 5.78 5.65 Q 6.26 5.95 6.9 6.35 Q 7.02 6.43 7.06 6.49 C 7.14 6.64 7.01 6.82 6.82 6.81 C 6.76 6.81 6.69 6.75 6.62 6.71 Q 5.48 6.02 5.15 5.79 C 5.05 5.73 5.03 5.56 5.12 5.46 Q 5.15 5.41 5.26 5.37 Q 5.66 5.19 6.09 5 A 0.01 0.01 0 0 0 6.09 4.98 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.58f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 17.92 4.98 A 0.01 0.01 0 0 0 17.92 5 Q 18.35 5.19 18.75 5.37 Q 18.85 5.41 18.89 5.46 C 18.97 5.56 18.96 5.73 18.85 5.79 Q 18.52 6.02 17.38 6.71 C 17.32 6.75 17.25 6.81 17.19 6.81 C 17 6.82 16.87 6.64 16.95 6.49 Q 16.97 6.43 17.1 6.35 Q 17.74 5.95 18.22 5.65 A 0.01 0.01 -49.3 0 0 18.22 5.64 Q 17.86 5.48 17.36 5.25 C 17.2 5.17 17.18 4.94 17.32 4.85 Q 17.79 4.49 19.03 3.58 Q 19.14 3.51 19.2 3.5 C 19.44 3.46 19.56 3.77 19.36 3.92 Q 18.65 4.44 17.92 4.98 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.58f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 6.33 14.72 C 6.35 14.6 6.3 14.53 6.18 14.5 Q 6.12 14.49 5.79 14.46 Q 5.72 14.45 5.55 14.39 C 5.11 14.21 4.92 13.75 5.12 13.29 Q 5.19 13.14 5.31 12.97 Q 5.74 12.36 6.2 11.73 C 6.38 11.49 6.57 11.23 6.56 10.93 Q 6.54 10.5 6.54 10.44 Q 6.55 9.75 6.75 9.17 Q 7.09 8.14 7.84 7.35 C 7.94 7.26 8.07 7.12 8.18 7.02 Q 9.14 6.21 10.37 5.87 C 11.58 5.54 12.87 5.57 14.07 5.96 Q 15.2 6.34 16.06 7.18 Q 16.99 8.09 17.44 9.27 C 18.04 10.84 17.84 12.7 17.02 14.15 C 16.86 14.43 16.65 14.73 16.41 15.05 Q 16.08 15.49 15.92 15.77 Q 15.59 16.38 15.57 17.01 C 15.57 17.39 15.6 17.79 15.64 18.19 Q 15.69 18.65 15.83 20.17 Q 15.84 20.31 15.82 20.37 C 15.73 20.55 15.48 20.55 15.39 20.38 Q 15.38 20.34 15.37 20.25 Q 15.18 18.3 15.17 18.18 Q 15.11 17.57 15.11 17.11 Q 15.11 16.36 15.43 15.71 Q 15.58 15.39 15.79 15.1 Q 16.19 14.55 16.32 14.36 C 17.12 13.25 17.45 11.86 17.28 10.51 C 17.18 9.69 16.84 8.91 16.36 8.23 Q 15.32 6.78 13.65 6.32 C 12.51 5.99 11.23 6.05 10.09 6.44 C 9.68 6.58 9.23 6.81 8.86 7.07 Q 8.26 7.51 7.82 8.1 C 7.33 8.77 7.02 9.59 7 10.41 C 7 10.56 7.01 10.75 7.02 10.92 C 7.03 11.3 6.87 11.6 6.65 11.89 Q 5.89 12.97 5.61 13.35 Q 5.58 13.39 5.53 13.51 C 5.45 13.71 5.54 13.88 5.74 13.96 Q 5.89 14.01 6.04 14.03 C 6.25 14.04 6.44 14.07 6.59 14.19 C 6.87 14.41 6.78 14.84 6.75 15.15 Q 6.74 15.31 6.81 15.45 C 6.91 15.62 6.96 15.79 6.96 15.97 Q 6.96 16.61 6.97 16.79 Q 7.01 17.42 7.55 17.71 Q 7.78 17.81 8.12 17.85 C 8.51 17.89 9.01 17.84 9.4 17.85 C 9.62 17.86 9.9 17.99 10.06 18.16 Q 10.24 18.35 10.31 18.58 Q 10.34 18.72 10.34 19.08 Q 10.34 19.36 10.34 20.2 Q 10.34 20.32 10.32 20.36 Q 10.22 20.53 10.03 20.49 C 9.9 20.45 9.88 20.34 9.88 20.2 Q 9.88 19.14 9.87 18.88 C 9.87 18.54 9.64 18.31 9.3 18.31 C 8.59 18.31 7.85 18.43 7.21 18.04 C 6.68 17.72 6.5 17.18 6.5 16.58 Q 6.51 16.21 6.5 15.96 Q 6.5 15.84 6.42 15.67 Q 6.33 15.53 6.32 15.5 Q 6.28 15.32 6.29 15.19 Q 6.32 14.79 6.33 14.72 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.58f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 4.17 8.53 Q 4.36 8.58 5.42 8.85 Q 5.58 8.9 5.61 8.94 C 5.73 9.02 5.73 9.2 5.61 9.29 C 5.54 9.35 5.47 9.35 5.38 9.31 Q 4.69 9.15 3.64 8.87 C 3.5 8.83 3.44 8.69 3.49 8.56 Q 3.5 8.51 3.58 8.43 Q 4.23 7.84 4.25 7.8 A 0.01 0 -31.7 0 0 4.25 7.8 Q 4.27 7.8 4.27 7.79 A 0.01 0.01 -80.4 0 0 4.25 7.79 Q 3.38 7.57 2.67 7.41 Q 2.52 7.36 2.47 7.33 C 2.32 7.19 2.43 6.88 2.67 6.93 Q 3.83 7.2 4.79 7.45 C 4.93 7.48 5 7.62 4.95 7.77 Q 4.93 7.81 4.83 7.9 Q 4.64 8.06 4.17 8.51 A 0.01 0.01 0 0 0 4.17 8.53 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.58f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 19.82 8.53 A 0.01 0.01 0 0 0 19.83 8.52 Q 19.35 8.06 19.16 7.9 Q 19.08 7.81 19.05 7.77 C 19.01 7.62 19.08 7.48 19.22 7.45 Q 20.17 7.2 21.34 6.93 C 21.56 6.88 21.69 7.19 21.53 7.33 Q 21.49 7.38 21.32 7.41 Q 20.63 7.57 19.75 7.79 A 0.01 0.01 80.4 0 0 19.74 7.79 Q 19.74 7.8 19.74 7.8 A 0.01 0 31.7 0 0 19.74 7.8 Q 19.78 7.84 20.43 8.44 Q 20.51 8.51 20.52 8.56 C 20.57 8.69 20.51 8.83 20.37 8.87 Q 19.31 9.15 18.63 9.33 C 18.53 9.35 18.46 9.35 18.38 9.29 C 18.27 9.2 18.27 9.02 18.38 8.94 Q 18.43 8.9 18.58 8.85 Q 19.63 8.58 19.82 8.53 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.58f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 9.17 11.86 C 9.51 11.86 9.83 11.73 10.09 11.5 C 10.31 11.31 10.61 11.64 10.4 11.84 C 10.08 12.15 9.63 12.32 9.17 12.32 C 8.72 12.32 8.27 12.15 7.95 11.84 C 7.74 11.64 8.05 11.31 8.26 11.5 C 8.51 11.73 8.84 11.86 9.17 11.86 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.58f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
