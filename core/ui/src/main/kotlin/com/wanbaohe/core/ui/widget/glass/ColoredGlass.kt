@file:Suppress("unused")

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

package com.wanbaohe.core.ui.widget.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * 普通透明彩色玻璃。
 *
 * 设计目标：轻薄、清透、低干扰，适合卡片、标签、工具栏等大面积 UI。
 * 液态玻璃开启时采页面背景做渐进模糊与边缘折射，关闭时保留普通半透明玻璃。
 */
@Composable
fun Modifier.coloredGlass(
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    style: GlassStyle = GlassStyle.Regular,
    shape: Shape = AutoCornersShape(16.dp),
    borderWidth: Dp = 0.9.dp,
    blurRadius: Dp = 24.dp,
): Modifier {
    if (!LocalSettingsState.current.isGlassAlphaEnabled || style == GlassStyle.None) {
        return coloredGlassFallback(
            shape = shape,
            color = color,
            style = style,
        )
    }

    return glassSimpleStyle(
        style = style,
        shape = shape,
        color = color,
        borderWidth = borderWidth,
        blurRadius = blurRadius,
    )
}

/**
 * 彩色液态玻璃。
 *
 * 设计目标：更明显的镜片边缘、彩色焦散和液态高光，适合浮层、强调卡片、选中态、底部面板。
 * 液态玻璃开启时使用背景模糊、边缘折射和高光描边，关闭时保留普通半透明玻璃。
 */
@Composable
fun Modifier.coloredLiquidGlass(
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    style: GlassStyle = GlassStyle.Medium,
    shape: Shape = AutoCornersShape(OneBoxDesignSystem.mediumRadius),
    borderWidth: Dp = 1.dp,
    blurRadius: Dp = 32.dp,
): Modifier {
    if (!LocalSettingsState.current.isGlassAlphaEnabled || style == GlassStyle.None) {
        return coloredGlassFallback(
            shape = shape,
            color = color,
            style = style,
        )
    }

    return glassSimpleStyle(
        style = style,
        shape = shape,
        color = color,
        borderWidth = borderWidth,
        blurRadius = blurRadius,
        liquidOverride = true,
    )
}

/**
 * 普通透明玻璃。默认不注入彩色色调，适合只需要背景透出和轻边缘的容器。
 */
@Composable
fun Modifier.transparentGlass(
    style: GlassStyle = GlassStyle.Regular,
    shape: Shape = AutoCornersShape(16.dp),
    borderWidth: Dp = 0.9.dp,
    blurRadius: Dp = 24.dp,
): Modifier = coloredGlass(
    color = Color.Unspecified,
    style = style,
    shape = shape,
    borderWidth = borderWidth,
    blurRadius = blurRadius,
)

@Composable
fun ColoredGlassSurface(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    style: GlassStyle = GlassStyle.Regular,
    shape: Shape = AutoCornersShape(16.dp),
    borderWidth: Dp = 0.9.dp,
    blurRadius: Dp = 24.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.coloredGlass(
            color = color,
            style = style,
            shape = shape,
            borderWidth = borderWidth,
            blurRadius = blurRadius,
        ),
        propagateMinConstraints = true,
        content = content,
    )
}

@Composable
fun ColoredLiquidGlassSurface(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    style: GlassStyle = GlassStyle.Medium,
    shape: Shape = AutoCornersShape(OneBoxDesignSystem.mediumRadius),
    borderWidth: Dp = 1.dp,
    blurRadius: Dp = 32.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.coloredLiquidGlass(
            color = color,
            style = style,
            shape = shape,
            borderWidth = borderWidth,
            blurRadius = blurRadius,
        ),
        propagateMinConstraints = true,
        content = content,
    )
}

@Composable
private fun Modifier.coloredGlassFallback(
    shape: Shape,
    color: Color,
    style: GlassStyle,
): Modifier = glassFlatSurface(
    shape = shape,
    color = color,
    style = style,
)


