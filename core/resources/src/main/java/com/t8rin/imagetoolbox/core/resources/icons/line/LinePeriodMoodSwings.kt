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

val Icons.Outlined.LinePeriodMoodSwings: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LinePeriodMoodSwings",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = addPathNodes("""M 14.98 9.69 A 0.01 0.01 0 0 0 15 9.7 C 16.12 9.62 17.24 9.88 18.21 10.46 C 20.64 11.93 21.64 14.95 20.71 17.63 C 20.16 19.2 19 20.48 17.48 21.15 C 16.05 21.77 14.4 21.75 12.99 21.09 C 11.66 20.49 10.6 19.41 9.97 18.07 C 9.46 16.97 9.3 15.78 9.5 14.58 A 0.03 0.03 0 0 0 9.47 14.55 Q 9 14.59 8.47 14.54 C 5.44 14.22 3 11.69 2.96 8.61 C 2.93 6.91 3.58 5.32 4.78 4.13 C 7.4 1.54 11.75 1.87 13.94 4.85 C 14.98 6.24 15.34 7.98 14.98 9.69 Z M 5.57 12.65 C 7.23 14.04 9.54 14.35 11.49 13.37 C 12.95 12.63 14.02 11.23 14.37 9.63 C 14.8 7.62 14.12 5.59 12.53 4.28 C 10.95 2.96 8.83 2.65 6.93 3.45 C 5.41 4.08 4.24 5.39 3.78 6.95 C 3.17 9.05 3.9 11.26 5.57 12.65 Z M 10.14 14.49 Q 9.87 15.92 10.31 17.21 C 11.22 19.89 14.07 21.67 16.88 20.72 C 18.55 20.14 19.8 18.73 20.26 17.02 C 20.63 15.63 20.44 14.15 19.74 12.91 C 18.76 11.17 16.87 10.1 14.84 10.33 A 0.04 0.04 0 0 0 14.8 10.36 Q 14.4 11.63 13.5 12.6 Q 12.19 14.05 10.15 14.48 A 0.03 0.03 -0.5 0 0 10.14 14.49 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 19.6 8.56 A 0.01 0.01 67.7 0 0 19.62 8.56 Q 19.69 8.49 20.11 8.07 Q 20.24 7.94 20.3 7.92 C 20.49 7.85 20.68 7.97 20.71 8.17 Q 20.73 8.34 20.6 8.47 Q 19.69 9.36 19.5 9.55 Q 19.35 9.7 19.15 9.66 Q 19.05 9.63 18.9 9.49 Q 18.28 8.89 17.81 8.44 A 0.23 0.21 6.5 0 1 17.78 8.39 C 17.58 8.07 17.98 7.74 18.25 7.99 Q 18.82 8.54 18.95 8.68 A 0.01 0.01 0 0 0 18.97 8.66 C 19.05 7.25 18.35 5.91 17.24 5.06 C 16.57 4.56 15.71 4.19 14.91 4.16 Q 14.77 4.16 14.71 4.12 C 14.46 3.95 14.56 3.56 14.87 3.55 Q 15.34 3.55 15.91 3.71 C 17.26 4.09 18.4 5.05 19.06 6.28 Q 19.62 7.35 19.6 8.56 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 9.01 11.03 C 9.9 11.03 10.8 10.59 11.19 9.73 C 11.28 9.53 11.61 9.51 11.72 9.72 Q 11.82 9.86 11.74 10.05 C 11.44 10.73 10.75 11.24 10.07 11.49 Q 9.56 11.66 9 11.66 Q 8.46 11.64 7.95 11.47 C 7.26 11.24 6.58 10.73 6.28 10.05 Q 6.21 9.86 6.29 9.7 C 6.42 9.51 6.73 9.52 6.83 9.73 C 7.22 10.57 8.12 11.03 9.01 11.03 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 4.24 15.36 A 0.01 0.01 -22.6 0 0 4.23 15.36 Q 3.86 15.73 3.73 15.86 Q 3.63 15.96 3.56 15.99 C 3.23 16.09 3.01 15.69 3.24 15.46 Q 4.25 14.46 4.3 14.42 Q 4.47 14.28 4.65 14.32 Q 4.74 14.35 4.9 14.49 Q 5.38 14.98 5.88 15.46 C 6.06 15.63 5.98 15.95 5.74 15.99 Q 5.58 16.02 5.45 15.9 Q 5.15 15.63 4.85 15.33 A 0 0 0 0 0 4.85 15.33 C 4.85 16.9 5.65 18.35 6.93 19.24 Q 8.02 19.98 9.33 20.08 Q 9.5 20.09 9.57 20.14 C 9.71 20.25 9.76 20.46 9.61 20.61 Q 9.53 20.69 9.43 20.71 Q 9.28 20.72 9.01 20.68 Q 7.67 20.51 6.56 19.74 C 5.12 18.73 4.25 17.13 4.24 15.36 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 15.31 16.47 C 16.3 16.47 17.17 17 17.64 17.87 Q 17.69 18 17.72 18.07 C 17.79 18.37 17.46 18.57 17.22 18.4 Q 17.18 18.37 17.11 18.21 C 16.78 17.51 16.08 17.09 15.31 17.09 C 14.54 17.09 13.86 17.51 13.53 18.21 Q 13.46 18.37 13.4 18.4 C 13.16 18.57 12.83 18.37 12.92 18.07 Q 12.95 18 13 17.87 C 13.47 17 14.34 16.47 15.31 16.47 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 6.26 7.18 A 0.67 0.67 0 1 0 7.62 7.18 A 0.67 0.67 0 1 0 6.26 7.18 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 10.44 7.18 A 0.67 0.67 0 1 0 11.78 7.18 A 0.67 0.67 0 1 0 10.44 7.18 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 12.88 14.46 A 0.67 0.67 0 1 0 14.22 14.46 A 0.67 0.67 0 1 0 12.88 14.46 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 16.67 14.46 A 0.67 0.67 0 1 0 18.01 14.46 A 0.67 0.67 0 1 0 16.67 14.46 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.38f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
