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

package com.wanbaohe.core.ui.widget.modifier

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.settings.domain.model.ShapeType

/**
 * 主题里的组件圆角缩放。由 [com.wanbaohe.core.ui.theme.ImageToolboxTheme] 写入，
 * [ThemeCorners] 在绘制时读取，所以文件级常量和数据类默认值也能跟着滑杆变化。
 */
internal object CornerRadiusScale {
    var type: ShapeType by mutableStateOf(ShapeType.Rounded())
}

/**
 * 与 [androidx.compose.foundation.shape.RoundedCornerShape] 相同的构造方式，
 * 但圆角会乘上当前的组件圆角缩放，并沿用切角 / 平滑 / 超椭圆这套形状。
 * 缩放为 0 时退回直角。
 */
fun ThemeCorners(corner: CornerSize): CornerBasedShape = ThemeCorners(corner, corner, corner, corner)

fun ThemeCorners(size: Dp): CornerBasedShape = ThemeCorners(CornerSize(size))

fun ThemeCorners(size: Float): CornerBasedShape = ThemeCorners(CornerSize(size))

fun ThemeCorners(percent: Int): CornerBasedShape = ThemeCorners(CornerSize(percent))

fun ThemeCorners(
    topStart: Dp = 0.dp,
    topEnd: Dp = 0.dp,
    bottomEnd: Dp = 0.dp,
    bottomStart: Dp = 0.dp,
): CornerBasedShape = ThemeCorners(
    topStart = CornerSize(topStart),
    topEnd = CornerSize(topEnd),
    bottomEnd = CornerSize(bottomEnd),
    bottomStart = CornerSize(bottomStart),
)

fun ThemeCorners(
    topStart: Float = 0f,
    topEnd: Float = 0f,
    bottomEnd: Float = 0f,
    bottomStart: Float = 0f,
): CornerBasedShape = ThemeCorners(
    topStart = CornerSize(topStart),
    topEnd = CornerSize(topEnd),
    bottomEnd = CornerSize(bottomEnd),
    bottomStart = CornerSize(bottomStart),
)

fun ThemeCorners(
    topStartPercent: Int = 0,
    topEndPercent: Int = 0,
    bottomEndPercent: Int = 0,
    bottomStartPercent: Int = 0,
): CornerBasedShape = ThemeCorners(
    topStart = CornerSize(topStartPercent),
    topEnd = CornerSize(topEndPercent),
    bottomEnd = CornerSize(bottomEndPercent),
    bottomStart = CornerSize(bottomStartPercent),
)

fun ThemeCorners(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
): CornerBasedShape = ThemeCornersShape(topStart, topEnd, bottomEnd, bottomStart)

private class ThemeCornersShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        // 这里拿到的是未缩放的像素半径，再交给 AutoCornersShape 乘上当前缩放并套用形状。
        val type = CornerRadiusScale.type
        return AutoCornersShape(
            topStart = CornerSize(topStart),
            topEnd = CornerSize(topEnd),
            bottomEnd = CornerSize(bottomEnd),
            bottomStart = CornerSize(bottomStart),
            shapesType = type,
        ).createOutline(size, layoutDirection, Density(1f))
    }

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): CornerBasedShape = ThemeCornersShape(topStart, topEnd, bottomEnd, bottomStart)
}
