/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.ImageVector.Builder
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons

/**
 * 「更多」图标：三个竖排实心点，24×24 画布内圆心 (12, 6/12/18)、半径 2。
 *
 * 全项目取这个图标的地方（笔记/提示词卡片的右上角、浏览器底栏、WebView 顶栏、
 * 物品分类图标，以及图标注册表里 "MoreVert" 这个 key）都写的是
 * `Icons.Outlined.LineMore`，这里名字与签名保持不变、只换里面的矢量内容：
 * 从三个空心圈改成三个实心点，笔画重量与 2dp 的返回箭头对齐。
 *
 * 这里的 Black 只是着色占位，实际颜色由调用点 tint 覆盖，默认继承主题 onSurfaceVariant。
 */
val Icons.Outlined.LineMore: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineMore",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = addPathNodes(
            "M 12 4 C 13.1046 4 14 4.8954 14 6 C 14 7.1046 13.1046 8 12 8 " +
                "C 10.8954 8 10 7.1046 10 6 C 10 4.8954 10.8954 4 12 4 Z " +
                "M 12 10 C 13.1046 10 14 10.8954 14 12 C 14 13.1046 13.1046 14 12 14 " +
                "C 10.8954 14 10 13.1046 10 12 C 10 10.8954 10.8954 10 12 10 Z " +
                "M 12 16 C 13.1046 16 14 16.8954 14 18 C 14 19.1046 13.1046 20 12 20 " +
                "C 10.8954 20 10 19.1046 10 18 C 10 16.8954 10.8954 16 12 16 Z"
        ),
        fill = SolidColor(Color.Black),
    ).build()
}
