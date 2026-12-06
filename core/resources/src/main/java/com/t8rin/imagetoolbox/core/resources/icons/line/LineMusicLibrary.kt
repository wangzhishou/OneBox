/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work (upstream package name retained)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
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

/** 音乐库：单卡片 + 叠层线 + 八分音符，24dp 网格 / 1.5f 描边，与 Line 体系一致。 */
val Icons.Outlined.LineMusicLibrary: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineMusicLibrary",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(
            "M 7.5 4.5 H 16.5" +
                "M 6 7.5 H 18 A 1.5 1.5 0 0 1 19.5 9 V 18 A 1.5 1.5 0 0 1 18 19.5 H 6" +
                " A 1.5 1.5 0 0 1 4.5 18 V 9 A 1.5 1.5 0 0 1 6 7.5 Z" +
                "M 10.5 16.95 V 11.25 L 14.4 10.2 V 15.9"
        ),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.5f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).addPath(
        pathData = addPathNodes(
            "M 9.15 16.2 A 1.35 1.2 0 1 1 9.15 18.6 A 1.35 1.2 0 1 1 9.15 16.2 Z" +
                "M 13.05 15.15 A 1.35 1.2 0 1 1 13.05 17.55 A 1.35 1.2 0 1 1 13.05 15.15 Z"
        ),
        fill = SolidColor(Color.Black),
    ).build()
}
