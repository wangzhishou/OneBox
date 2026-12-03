/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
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

package com.shifenmiao.core.icons

import androidx.compose.runtime.Composable
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview


@Preview
@Composable
private fun VectorPreview() {
    Image(QQ, null)
}

private var _Qq: ImageVector? = null

public val QQ: ImageVector
    get() {
        if (_Qq != null) {
            return _Qq!!
        }
        _Qq = ImageVector.Builder(
            name = "Qq",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color(0xFFFFFFFF)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(2f, 12f)
                curveTo(2f, 6.477f, 6.477f, 2f, 12f, 2f)
                curveTo(17.523f, 2f, 22f, 6.477f, 22f, 12f)
                curveTo(22f, 17.523f, 17.523f, 22f, 12f, 22f)
                curveTo(6.477f, 22f, 2f, 17.523f, 2f, 12f)
                close()
            }
            path(
                fill = SolidColor(Color(0xFFE48013)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(16.403f, 17.781f)
                curveTo(16.326f, 18.389f, 15.333f, 18.764f, 14.186f, 18.618f)
                curveTo(13.039f, 18.472f, 12.171f, 17.86f, 12.249f, 17.251f)
                curveTo(12.326f, 16.642f, 13.319f, 16.267f, 14.466f, 16.414f)
                curveTo(15.614f, 16.56f, 16.481f, 17.172f, 16.403f, 17.781f)
                moveTo(7.746f, 17.722f)
                curveTo(7.836f, 18.332f, 8.868f, 18.723f, 10.051f, 18.595f)
                curveTo(11.235f, 18.467f, 12.12f, 17.868f, 12.03f, 17.258f)
                curveTo(11.94f, 16.648f, 10.907f, 16.257f, 9.724f, 16.385f)
                curveTo(8.541f, 16.513f, 7.654f, 17.112f, 7.746f, 17.722f)
            }
            path(
                fill = SolidColor(Color(0xFF000000)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(16.301f, 9.786f)
                curveTo(16.301f, 12.061f, 14.442f, 13.906f, 12.149f, 13.906f)
                curveTo(9.857f, 13.906f, 7.998f, 12.061f, 7.998f, 9.786f)
                curveTo(7.998f, 7.511f, 9.857f, 5.667f, 12.149f, 5.667f)
                curveTo(14.442f, 5.667f, 16.301f, 7.511f, 16.301f, 9.786f)
            }
            path(
                fill = SolidColor(Color(0xFFF5A519)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(7.709f, 17.6f)
                curveTo(7.8f, 18.211f, 8.831f, 18.601f, 10.015f, 18.474f)
                curveTo(11.198f, 18.345f, 12.084f, 17.747f, 11.994f, 17.136f)
                curveTo(11.904f, 16.526f, 10.871f, 16.135f, 9.688f, 16.263f)
                curveTo(8.504f, 16.391f, 7.618f, 16.99f, 7.709f, 17.6f)
                moveTo(16.45f, 17.633f)
                curveTo(16.373f, 18.242f, 15.38f, 18.617f, 14.233f, 18.471f)
                curveTo(13.086f, 18.325f, 12.218f, 17.712f, 12.296f, 17.103f)
                curveTo(12.373f, 16.495f, 13.366f, 16.12f, 14.513f, 16.266f)
                curveTo(15.661f, 16.412f, 16.528f, 17.024f, 16.45f, 17.633f)
            }
            path(
                fill = SolidColor(Color(0xFF000000)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(16.093f, 14.349f)
                curveTo(16.093f, 16.192f, 14.3f, 17.686f, 12.088f, 17.686f)
                curveTo(9.876f, 17.686f, 8.083f, 16.192f, 8.083f, 14.349f)
                curveTo(8.083f, 12.506f, 9.876f, 11.012f, 12.088f, 11.012f)
                curveTo(14.3f, 11.012f, 16.093f, 12.506f, 16.093f, 14.349f)
            }
            path(
                fill = SolidColor(Color(0xFF000000)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(8.739f, 13.685f)
                curveTo(8.151f, 14.859f, 7.228f, 15.602f, 6.954f, 15.456f)
                curveTo(6.592f, 15.263f, 6.504f, 14.077f, 7.093f, 12.904f)
                curveTo(7.682f, 11.731f, 8.631f, 10.979f, 9.086f, 11.207f)
                curveTo(9.539f, 11.435f, 9.327f, 12.512f, 8.739f, 13.685f)
                moveTo(15.5f, 13.833f)
                curveTo(16.038f, 14.9f, 16.813f, 15.727f, 17.145f, 15.654f)
                curveTo(17.412f, 15.596f, 17.603f, 14.349f, 17.113f, 13.154f)
                curveTo(16.616f, 11.94f, 15.713f, 11.068f, 15.258f, 11.296f)
                curveTo(14.804f, 11.524f, 14.909f, 12.662f, 15.5f, 13.833f)
            }
            path(
                fill = SolidColor(Color(0xFFFFFFFF)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(9.15f, 12.252f)
                curveTo(8.903f, 12.76f, 8.761f, 13.336f, 8.761f, 13.949f)
                curveTo(8.761f, 15.971f, 10.285f, 17.611f, 12.164f, 17.611f)
                curveTo(14.044f, 17.611f, 15.567f, 15.971f, 15.567f, 13.949f)
                curveTo(15.567f, 13.353f, 15.432f, 12.792f, 15.198f, 12.295f)
                curveTo(13.466f, 13.178f, 10.294f, 12.53f, 9.15f, 12.252f)
                moveTo(11.864f, 8.837f)
                curveTo(11.864f, 9.386f, 11.5f, 9.831f, 11.051f, 9.831f)
                curveTo(10.602f, 9.831f, 10.239f, 9.386f, 10.239f, 8.837f)
                curveTo(10.239f, 8.287f, 10.602f, 7.842f, 11.051f, 7.842f)
                curveTo(11.5f, 7.842f, 11.864f, 8.287f, 11.864f, 8.837f)
                moveTo(14.197f, 8.842f)
                curveTo(14.197f, 9.391f, 13.833f, 9.837f, 13.384f, 9.837f)
                curveTo(12.936f, 9.837f, 12.572f, 9.391f, 12.572f, 8.842f)
                curveTo(12.572f, 8.293f, 12.936f, 7.847f, 13.384f, 7.847f)
                curveTo(13.833f, 7.847f, 14.197f, 8.293f, 14.197f, 8.842f)
            }
            path(
                fill = SolidColor(Color(0xFFF5A519)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(12.291f, 10.109f)
                curveTo(11.16f, 10.109f, 10.172f, 10.373f, 9.623f, 10.767f)
                curveTo(9.761f, 11.091f, 10.176f, 11.343f, 10.583f, 11.577f)
                curveTo(11.075f, 11.86f, 11.882f, 12.051f, 12.289f, 12.051f)
                curveTo(12.664f, 12.051f, 13.592f, 11.798f, 14.093f, 11.471f)
                curveTo(14.446f, 11.241f, 14.818f, 11.038f, 14.953f, 10.763f)
                curveTo(14.404f, 10.371f, 13.419f, 10.109f, 12.291f, 10.109f)
            }
            path(
                fill = SolidColor(Color(0xFF000000)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(11.738f, 8.842f)
                curveTo(11.738f, 9.19f, 11.51f, 9.472f, 11.23f, 9.472f)
                curveTo(10.949f, 9.472f, 10.722f, 9.19f, 10.722f, 8.842f)
                curveTo(10.722f, 8.494f, 10.949f, 8.212f, 11.23f, 8.212f)
                curveTo(11.51f, 8.212f, 11.738f, 8.494f, 11.738f, 8.842f)
            }
            path(
                fill = SolidColor(Color(0xFFFFFFFF)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(11.548f, 8.699f)
                curveTo(11.548f, 8.839f, 11.453f, 8.953f, 11.335f, 8.953f)
                curveTo(11.218f, 8.953f, 11.122f, 8.839f, 11.122f, 8.699f)
                curveTo(11.122f, 8.559f, 11.218f, 8.445f, 11.335f, 8.445f)
                curveTo(11.453f, 8.445f, 11.548f, 8.559f, 11.548f, 8.699f)
            }
            path(
                fill = SolidColor(Color(0xFF000000)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(12.987f, 9.006f)
                curveTo(12.939f, 9.006f, 12.897f, 8.971f, 12.888f, 8.923f)
                curveTo(12.883f, 8.893f, 12.88f, 8.861f, 12.88f, 8.829f)
                curveTo(12.88f, 8.563f, 13.069f, 8.346f, 13.301f, 8.346f)
                curveTo(13.532f, 8.346f, 13.721f, 8.563f, 13.721f, 8.829f)
                curveTo(13.721f, 8.852f, 13.72f, 8.875f, 13.717f, 8.897f)
                curveTo(13.71f, 8.952f, 13.659f, 8.99f, 13.605f, 8.984f)
                curveTo(13.55f, 8.977f, 13.512f, 8.927f, 13.518f, 8.872f)
                curveTo(13.52f, 8.858f, 13.521f, 8.843f, 13.521f, 8.829f)
                curveTo(13.521f, 8.673f, 13.422f, 8.546f, 13.301f, 8.546f)
                curveTo(13.179f, 8.546f, 13.08f, 8.673f, 13.08f, 8.829f)
                curveTo(13.08f, 8.849f, 13.082f, 8.869f, 13.085f, 8.888f)
                curveTo(13.095f, 8.943f, 13.059f, 8.994f, 13.004f, 9.004f)
                curveTo(12.998f, 9.005f, 12.993f, 9.006f, 12.987f, 9.006f)
            }
            path(
                fill = SolidColor(Color(0xFF8A3322)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(10.024f, 10.603f)
                curveTo(10.024f, 10.603f, 10.649f, 11.138f, 11.223f, 11.298f)
                curveTo(11.895f, 11.484f, 12.866f, 11.396f, 13.234f, 11.273f)
                curveTo(13.903f, 11.048f, 14.614f, 10.564f, 14.614f, 10.564f)
                curveTo(14.614f, 10.564f, 13.986f, 11.045f, 13.338f, 11.469f)
                curveTo(13.012f, 11.681f, 12.656f, 11.984f, 11.905f, 11.822f)
                curveTo(11.715f, 11.781f, 11.374f, 11.55f, 11.266f, 11.487f)
                curveTo(10.711f, 11.166f, 10.154f, 10.732f, 10.024f, 10.603f)
            }
            path(
                fill = SolidColor(Color(0xFFD42E19)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(10.713f, 13.454f)
                verticalLineTo(15.266f)
                curveTo(10.713f, 15.266f, 9.965f, 15.62f, 9.294f, 14.98f)
                curveTo(9.037f, 14.735f, 9.432f, 12.992f, 9.432f, 12.992f)
                lineTo(10.713f, 13.454f)
                close()
            }
            path(
                fill = SolidColor(Color(0xFFB82C22)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(9.33f, 13.104f)
                lineTo(10.703f, 14.203f)
                curveTo(10.703f, 14.203f, 10.726f, 13.516f, 10.696f, 13.32f)
                curveTo(10.666f, 13.125f, 9.33f, 13.007f, 9.33f, 13.007f)
            }
            path(
                fill = SolidColor(Color(0xFFD42E19)),
                fillAlpha = 1.0f,
                stroke = null,
                strokeAlpha = 1.0f,
                strokeLineWidth = 1.0f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                strokeLineMiter = 1.0f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(12.291f, 13.763f)
                curveTo(10.563f, 13.763f, 8.935f, 13.149f, 7.649f, 12.024f)
                curveTo(7.617f, 11.997f, 7.627f, 11.909f, 7.627f, 11.909f)
                curveTo(7.627f, 11.909f, 7.676f, 11.718f, 7.758f, 11.26f)
                curveTo(7.816f, 10.939f, 7.946f, 10.546f, 8.015f, 10.546f)
                curveTo(8.059f, 10.583f, 8.112f, 10.631f, 8.164f, 10.68f)
                curveTo(8.258f, 10.768f, 8.35f, 10.859f, 8.38f, 10.888f)
                curveTo(9.444f, 11.884f, 10.824f, 12.43f, 12.291f, 12.43f)
                curveTo(13.751f, 12.43f, 15.135f, 11.884f, 16.2f, 10.89f)
                curveTo(16.208f, 10.882f, 16.439f, 11.181f, 16.543f, 11.486f)
                curveTo(16.654f, 11.812f, 16.766f, 12.166f, 16.664f, 12.247f)
                curveTo(15.422f, 13.229f, 13.894f, 13.763f, 12.291f, 13.763f)
            }
        }.build()
        return _Qq!!
    }

