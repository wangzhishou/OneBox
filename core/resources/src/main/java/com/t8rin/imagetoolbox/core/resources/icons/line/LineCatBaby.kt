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

/** 母婴分类：标准 1.5f 线性奶瓶轮廓（竖矩形光学框居中） */
val Icons.Outlined.LineCatBaby: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineCatBaby",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(
            "M 10.4 5.5 L 10.8 3.6 A 1.25 1.25 0 0 1 13.2 3.6 L 13.6 5.5 M 8.5 5.5 H 15.5 A 1 1 0 0 1 16.5 6.5 V 7.5 A 1 1 0 0 1 15.5 8.5 H 8.5 A 1 1 0 0 1 7.5 7.5 V 6.5 A 1 1 0 0 1 8.5 5.5 Z M 7.5 8.5 H 16.5 V 18.5 A 2.5 2.5 0 0 1 14 21 H 10 A 2.5 2.5 0 0 1 7.5 18.5 Z M 7.5 12 H 10.6 M 7.5 15 H 10.0 M 7.5 18 H 10.6"
        ),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.5f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}
