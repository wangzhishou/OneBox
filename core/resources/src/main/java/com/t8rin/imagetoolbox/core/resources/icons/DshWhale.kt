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

package com.t8rin.imagetoolbox.core.resources.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.ImageVector.Builder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons

/**
 * DSH(DeepSeek Harness)鲸鱼 logo:截自官方 wordmark 的鲸鱼 path
 * (在 24x24 viewport 内原坐标已居中,y 3.5~20.5),tint 交给调用方。
 */
val Icons.Rounded.DshWhale: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    Builder(
        name = "Rounded.DshWhale",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(21.79f, 5.87f)
            curveTo(21.57f, 5.77f, 21.49f, 5.97f, 21.36f, 6.07f)
            curveTo(21.31f, 6.1f, 21.28f, 6.14f, 21.24f, 6.18f)
            curveTo(20.93f, 6.51f, 20.57f, 6.73f, 20.1f, 6.7f)
            curveTo(19.41f, 6.67f, 18.82f, 6.88f, 18.3f, 7.41f)
            curveTo(18.19f, 6.76f, 17.82f, 6.37f, 17.26f, 6.12f)
            curveTo(16.97f, 5.99f, 16.67f, 5.86f, 16.47f, 5.58f)
            curveTo(16.32f, 5.38f, 16.28f, 5.15f, 16.21f, 4.93f)
            curveTo(16.17f, 4.8f, 16.12f, 4.66f, 15.97f, 4.65f)
            curveTo(15.8f, 4.62f, 15.73f, 4.76f, 15.67f, 4.87f)
            curveTo(15.41f, 5.34f, 15.31f, 5.87f, 15.32f, 6.41f)
            curveTo(15.34f, 7.6f, 15.85f, 8.56f, 16.85f, 9.23f)
            curveTo(16.96f, 9.31f, 17f, 9.39f, 16.96f, 9.5f)
            curveTo(16.89f, 9.73f, 16.81f, 9.97f, 16.74f, 10.2f)
            curveTo(16.69f, 10.35f, 16.62f, 10.38f, 16.46f, 10.31f)
            curveTo(15.91f, 10.09f, 15.43f, 9.74f, 15.02f, 9.33f)
            curveTo(14.3f, 8.64f, 13.65f, 7.88f, 12.85f, 7.28f)
            curveTo(12.66f, 7.14f, 12.47f, 7.01f, 12.27f, 6.89f)
            curveTo(11.45f, 6.09f, 12.38f, 5.44f, 12.6f, 5.36f)
            curveTo(12.82f, 5.28f, 12.68f, 5f, 11.95f, 5f)
            curveTo(11.23f, 5.01f, 10.56f, 5.25f, 9.71f, 5.57f)
            curveTo(9.59f, 5.62f, 9.46f, 5.66f, 9.33f, 5.68f)
            curveTo(8.55f, 5.54f, 7.75f, 5.51f, 6.92f, 5.6f)
            curveTo(5.35f, 5.78f, 4.09f, 6.52f, 3.17f, 7.79f)
            curveTo(2.06f, 9.31f, 1.8f, 11.04f, 2.12f, 12.85f)
            curveTo(2.46f, 14.75f, 3.43f, 16.33f, 4.92f, 17.56f)
            curveTo(6.47f, 18.83f, 8.26f, 19.46f, 10.29f, 19.34f)
            curveTo(11.52f, 19.27f, 12.9f, 19.1f, 14.45f, 17.79f)
            curveTo(14.85f, 17.99f, 15.25f, 18.07f, 15.93f, 18.13f)
            curveTo(16.46f, 18.17f, 16.96f, 18.1f, 17.36f, 18.01f)
            curveTo(17.96f, 17.88f, 17.93f, 17.32f, 17.7f, 17.22f)
            curveTo(15.91f, 16.38f, 16.3f, 16.72f, 15.94f, 16.44f)
            curveTo(16.86f, 15.36f, 18.25f, 13.45f, 18.68f, 10.83f)
            curveTo(18.72f, 10.54f, 18.77f, 10.14f, 18.77f, 9.9f)
            curveTo(18.77f, 9.76f, 18.8f, 9.71f, 18.96f, 9.69f)
            curveTo(19.41f, 9.64f, 19.85f, 9.52f, 20.25f, 9.29f)
            curveTo(21.41f, 8.66f, 21.88f, 7.62f, 22f, 6.36f)
            curveTo(22.01f, 6.17f, 21.99f, 5.98f, 21.79f, 5.87f)
            close()
            moveTo(11.65f, 17.14f)
            curveTo(9.91f, 15.77f, 9.06f, 15.32f, 8.71f, 15.34f)
            curveTo(8.39f, 15.35f, 8.45f, 15.73f, 8.51f, 15.98f)
            curveTo(8.59f, 16.22f, 8.69f, 16.38f, 8.83f, 16.59f)
            curveTo(8.92f, 16.73f, 8.99f, 16.93f, 8.73f, 17.09f)
            curveTo(8.17f, 17.44f, 7.19f, 16.98f, 7.15f, 16.95f)
            curveTo(6.02f, 16.29f, 5.07f, 15.41f, 4.4f, 14.2f)
            curveTo(3.76f, 13.04f, 3.38f, 11.79f, 3.32f, 10.47f)
            curveTo(3.3f, 10.14f, 3.39f, 10.03f, 3.71f, 9.97f)
            curveTo(4.14f, 9.9f, 4.57f, 9.88f, 4.99f, 9.94f)
            curveTo(6.77f, 10.2f, 8.28f, 10.99f, 9.55f, 12.25f)
            curveTo(10.27f, 12.96f, 10.82f, 13.83f, 11.38f, 14.65f)
            curveTo(11.99f, 15.54f, 12.63f, 16.39f, 13.45f, 17.09f)
            curveTo(13.74f, 17.33f, 13.97f, 17.51f, 14.19f, 17.65f)
            curveTo(13.52f, 17.73f, 12.41f, 17.74f, 11.65f, 17.14f)
            lineTo(11.65f, 17.14f)
            close()
            moveTo(12.48f, 11.77f)
            curveTo(12.48f, 11.63f, 12.59f, 11.52f, 12.74f, 11.52f)
            curveTo(12.77f, 11.52f, 12.8f, 11.52f, 12.82f, 11.53f)
            curveTo(12.86f, 11.55f, 12.89f, 11.56f, 12.92f, 11.6f)
            curveTo(12.97f, 11.64f, 13f, 11.7f, 13f, 11.77f)
            curveTo(13f, 11.92f, 12.88f, 12.03f, 12.74f, 12.03f)
            curveTo(12.59f, 12.03f, 12.48f, 11.92f, 12.48f, 11.77f)
            close()
            moveTo(15.07f, 13.1f)
            curveTo(14.91f, 13.17f, 14.74f, 13.23f, 14.58f, 13.23f)
            curveTo(14.34f, 13.25f, 14.06f, 13.14f, 13.91f, 13.02f)
            curveTo(13.69f, 12.83f, 13.52f, 12.73f, 13.45f, 12.39f)
            curveTo(13.43f, 12.25f, 13.45f, 12.03f, 13.47f, 11.9f)
            curveTo(13.52f, 11.63f, 13.46f, 11.45f, 13.27f, 11.3f)
            curveTo(13.12f, 11.17f, 12.91f, 11.13f, 12.69f, 11.13f)
            curveTo(12.62f, 11.13f, 12.54f, 11.1f, 12.49f, 11.06f)
            curveTo(12.39f, 11.02f, 12.31f, 10.91f, 12.39f, 10.77f)
            curveTo(12.41f, 10.73f, 12.52f, 10.61f, 12.55f, 10.6f)
            curveTo(12.85f, 10.42f, 13.19f, 10.47f, 13.51f, 10.6f)
            curveTo(13.8f, 10.73f, 14.02f, 10.94f, 14.34f, 11.25f)
            curveTo(14.66f, 11.63f, 14.72f, 11.74f, 14.91f, 12.02f)
            curveTo(15.05f, 12.24f, 15.19f, 12.47f, 15.28f, 12.73f)
            curveTo(15.34f, 12.88f, 15.27f, 13.02f, 15.07f, 13.1f)
            close()
        }
    }.build()
}
