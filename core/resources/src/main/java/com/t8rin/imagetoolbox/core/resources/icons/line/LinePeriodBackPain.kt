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

val Icons.Outlined.LinePeriodBackPain: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LinePeriodBackPain",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = addPathNodes("""M 18.09 13.97 C 18 14.08 17.84 14.13 17.73 14.04 Q 17.59 13.94 17.61 13.75 Q 17.76 12.68 17.92 11.88 Q 18.07 11.16 18.38 9.71 Q 18.51 9.14 18.57 8.54 C 18.66 7.65 18.41 6.78 17.78 6.13 Q 17.45 5.81 17.04 5.57 Q 16.66 5.35 16.42 5.25 Q 16.4 5.25 15.26 4.74 C 14.84 4.55 14.42 4.28 14.08 3.94 Q 13.67 3.51 13.49 2.92 C 13.45 2.84 13.41 2.7 13.44 2.6 C 13.46 2.46 13.61 2.36 13.76 2.41 C 13.97 2.48 13.95 2.71 14.01 2.89 Q 14.22 3.38 14.59 3.71 Q 15 4.07 15.55 4.3 Q 16.56 4.75 16.72 4.81 C 17.17 5.03 17.66 5.31 18.02 5.65 Q 18.92 6.47 19.07 7.7 Q 19.14 8.18 19.07 8.77 C 18.99 9.3 18.89 9.81 18.77 10.37 Q 18.46 11.8 18.27 12.85 Q 18.2 13.24 18.14 13.78 Q 18.11 13.92 18.09 13.97 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 6.29 14.02 C 6.17 14.11 6 14.09 5.9 13.98 Q 5.86 13.93 5.85 13.79 C 5.76 13.06 5.62 12.26 5.45 11.55 Q 5.28 10.78 5.09 9.84 Q 4.99 9.35 4.93 8.79 Q 4.89 8.49 4.89 8.23 Q 4.88 6.87 5.75 5.9 C 6.08 5.54 6.5 5.24 6.93 5 C 7.53 4.69 8.25 4.43 8.74 4.18 C 9.32 3.91 9.81 3.5 10.05 2.89 Q 10.09 2.77 10.12 2.7 Q 10.13 2.56 10.17 2.51 C 10.29 2.33 10.59 2.38 10.64 2.61 Q 10.65 2.69 10.61 2.81 C 10.45 3.5 9.95 4.08 9.35 4.45 C 9 4.66 8.62 4.83 8.26 4.98 Q 7.74 5.19 7.29 5.41 C 6.71 5.7 6.16 6.09 5.83 6.65 Q 5.43 7.3 5.4 8.07 Q 5.39 8.52 5.48 9.04 Q 5.58 9.64 5.71 10.32 C 5.99 11.54 6.22 12.6 6.36 13.75 C 6.37 13.85 6.36 13.94 6.29 14.02 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 6.76 21.46 C 6.66 21.64 6.42 21.65 6.31 21.48 Q 6.27 21.43 6.27 21.28 Q 6.26 19.56 6.81 17.99 C 7.01 17.4 7.28 16.79 7.51 16.25 Q 7.74 15.68 7.89 15.06 Q 8.1 14.18 7.98 13.29 C 7.9 12.76 7.77 12.22 7.59 11.59 C 7.42 10.93 7.13 9.94 6.92 9.09 Q 6.88 8.95 6.88 8.9 C 6.93 8.62 7.32 8.59 7.39 8.88 C 7.46 9.1 7.52 9.36 7.57 9.56 Q 8 11.09 8.16 11.7 Q 8.33 12.29 8.44 12.9 Q 8.65 14.02 8.41 15.1 Q 8.26 15.79 7.98 16.48 Q 7.75 17 7.6 17.35 C 7.28 18.09 7.03 18.88 6.91 19.71 Q 6.8 20.38 6.8 21.23 Q 6.8 21.41 6.76 21.46 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 17.64 21.46 C 17.53 21.64 17.29 21.62 17.19 21.45 Q 17.17 21.4 17.17 21.21 Q 17.17 20.37 17.05 19.7 C 16.93 18.86 16.68 18.08 16.36 17.34 Q 16.21 16.99 16 16.46 Q 15.71 15.78 15.56 15.08 Q 15.33 14 15.55 12.88 Q 15.66 12.27 15.82 11.7 Q 15.99 11.09 16.42 9.56 C 16.48 9.36 16.53 9.1 16.59 8.87 C 16.67 8.59 17.07 8.62 17.1 8.89 Q 17.12 8.95 17.08 9.09 C 16.86 9.92 16.57 10.92 16.4 11.58 C 16.22 12.21 16.08 12.75 16 13.28 Q 15.87 14.16 16.08 15.05 Q 16.23 15.67 16.47 16.24 C 16.69 16.79 16.96 17.4 17.17 17.98 Q 17.7 19.56 17.68 21.26 Q 17.68 21.41 17.64 21.46 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 11.57 6.85 A 0.42 0.42 0 1 0 12.42 6.85 A 0.42 0.42 0 1 0 11.57 6.85 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 11.57 8.78 A 0.42 0.42 0 1 0 12.42 8.78 A 0.42 0.42 0 1 0 11.57 8.78 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 11.57 10.72 A 0.42 0.42 0 1 0 12.42 10.72 A 0.42 0.42 0 1 0 11.57 10.72 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 11.57 12.65 A 0.42 0.42 0 1 0 12.42 12.65 A 0.42 0.42 0 1 0 11.57 12.65 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 11.57 14.59 A 0.42 0.42 0 1 0 12.42 14.59 A 0.42 0.42 0 1 0 11.57 14.59 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 11.57 16.51 A 0.42 0.42 0 1 0 12.42 16.51 A 0.42 0.42 0 1 0 11.57 16.51 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = addPathNodes("""M 11.57 18.45 A 0.42 0.42 0 1 0 12.42 18.45 A 0.42 0.42 0 1 0 11.57 18.45 Z"""),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 0.36f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
