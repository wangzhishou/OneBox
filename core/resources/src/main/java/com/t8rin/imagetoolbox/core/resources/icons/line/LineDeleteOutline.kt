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
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons

/**
 * 「删除 / 清空」线性垃圾桶图标（三竖线直桶身造型，取自快捷菜单图标组）。
 * 24×24 视口，1.5 等宽圆头描边，与 LineFullscreen 等线性图标对齐；
 * 属性名与签名保持不变，全局引用点零改动。
 */
val Icons.Outlined.LineDeleteOutline: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Outlined.LineDeleteOutline",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4.07f, 6.56f)
            lineTo(19.93f, 6.56f)
            moveTo(8.58f, 6.56f)
            lineTo(8.58f, 4.54f)
            curveTo(8.58f, 3.89f, 9.23f, 3.36f, 9.76f, 3.36f)
            lineTo(14.24f, 3.36f)
            curveTo(14.77f, 3.36f, 15.42f, 3.89f, 15.42f, 4.54f)
            lineTo(15.42f, 6.56f)
            moveTo(5.66f, 6.56f)
            lineTo(5.66f, 19.29f)
            curveTo(5.66f, 20.04f, 6.41f, 20.64f, 7.01f, 20.64f)
            lineTo(16.99f, 20.64f)
            curveTo(17.59f, 20.64f, 18.34f, 20.04f, 18.34f, 19.29f)
            lineTo(18.34f, 6.56f)
            moveTo(8.8f, 10.74f)
            lineTo(8.8f, 16.51f)
            moveTo(12f, 10.74f)
            lineTo(12f, 16.51f)
            moveTo(15.2f, 10.74f)
            lineTo(15.2f, 16.51f)
        }
    }.build()
}
