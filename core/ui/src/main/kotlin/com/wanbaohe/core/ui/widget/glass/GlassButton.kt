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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * 毛玻璃风格按钮(Glass Button) —— 两模式自动适配：
 *
 * 1. **Glassmorphism 开启** → 半透明底色 + 渐变描边（Liquid Glass 增强由内部自动处理）
 * 2. **均关闭** → 退化为标准 M3 [Button]
 *
 * @param onClick        点击回调
 * @param modifier       可选修饰符
 * @param enabled        是否可用
 * @param shape          按钮形状，默认随主题圆角缩放
 * @param pressedShape   按压态形变目标形状，同样随主题圆角缩放到 0dp 矩形
 * @param color          玻璃色调
 * @param contentColor   内容（文字/图标）颜色
 * @param containerAlpha Glassmorphism 模式下容器透明度，默认 0.34f
 * @param borderWidth    描边宽度，默认 0 dp
 * @param colors         完全自定义 [ButtonColors]；传入后 [color]/[contentColor]/[containerAlpha] 将被忽略
 * @param border         完全自定义 [BorderStroke]
 * @param elevation      按钮阴影
 * @param contentPadding 内容内边距
 * @param interactionSource 交互源
 * @param content        按钮内容（RowScope）
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = AutoCornersShape(OneBoxDesignSystem.mediumRadius),
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    containerAlpha: Float = 0.34f,
    borderWidth: Dp = 0.dp,
    colors: ButtonColors? = null,
    border: BorderStroke? = null,
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    pressedShape: Shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
    content: @Composable RowScope.() -> Unit,
) {
    val settingsState = LocalSettingsState.current
    val animatedShape = shapeByInteraction(
        shape = shape,
        pressedShape = pressedShape,
        interactionSource = interactionSource,
        enabled = enabled,
    )

    // ── 毛玻璃关闭 → 标准 M3 Button ──
    if (!settingsState.isGlassAlphaEnabled) {
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = animatedShape,
            colors = colors ?: ButtonDefaults.buttonColors(
                // 关闭玻璃只是不画模糊/高光/描边,底色浓淡与玻璃态一致
                containerColor = flatGlassContainerColor(color = color),
                contentColor = contentColor,
            ),
            elevation = elevation,
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content,
        )
        return
    }

    // ── 毛玻璃开启 → 统一玻璃样式（内部自动增强 Liquid Glass） ──
    val resolvedContainerColor = colors.containerColor(enabled = enabled).takeIfSpecifiedOrElse(color)
    val resolvedContentColor = colors.contentColor(enabled = enabled).takeIfSpecifiedOrElse(contentColor)
    val disabledContentColor = colors.contentColor(enabled = false).takeIfSpecifiedOrElse(
        contentColor.copy(alpha = 0.38f),
    )

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) {
        LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
            Button(
                onClick = onClick,
                modifier = Modifier.glassControlStyle(
                    style = GlassStyle.Regular,
                    backgroundAlpha = containerAlpha,
                    shape = animatedShape,
                    borderWidth = borderWidth,
                    color = resolvedContainerColor,
                    enabled = enabled,
                ),
                enabled = enabled,
                shape = animatedShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = resolvedContentColor,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = disabledContentColor,
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                border = null,
                contentPadding = contentPadding,
                interactionSource = interactionSource,
                content = content,
            )
        }
    }
}

@Stable
private fun ButtonColors?.containerColor(enabled: Boolean): Color = when {
    this == null -> Color.Unspecified
    enabled -> containerColor
    else -> disabledContainerColor
}

@Stable
private fun ButtonColors?.contentColor(enabled: Boolean): Color = when {
    this == null -> Color.Unspecified
    enabled -> contentColor
    else -> disabledContentColor
}

private fun Color.takeIfSpecifiedOrElse(fallback: Color): Color {
    return if (this != Color.Unspecified && this != Color.Transparent) this else fallback
}
