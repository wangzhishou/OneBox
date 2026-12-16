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
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * 毛玻璃风格 TextButton —— 参数与 Material3 [TextButton] 完全对齐。
 *
 * - **Glassmorphism 开启** → 容器背景透明 + 自带 press 时玻璃高亮（通过 [color] 控制）
 * - **Glassmorphism 关闭** → 退化为标准 M3 [TextButton]
 *
 * @param style          毛玻璃浓度等级（影响 press 态背景）
 * @param color          press 时玻璃底色
 * @param contentColor   内容（文字）颜色
 */
@Composable
fun GlassTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = AutoCornersShape(OneBoxDesignSystem.mediumRadius),
    pressedShape: Shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    style: GlassStyle = GlassStyle.Thin,
    borderWidth: Dp = 0.dp,
    @Suppress("UNUSED_PARAMETER")
    blurRadius: Dp = 20.dp,
    colors: ButtonColors? = null,
    border: BorderStroke? = null,
    elevation: ButtonElevation? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val settingsState = LocalSettingsState.current
    @Suppress("NAME_SHADOWING")
    val interactionSource = interactionSource ?: remember { MutableInteractionSource() }
    val animatedShape = shapeByInteraction(
        shape = shape,
        pressedShape = pressedShape,
        interactionSource = interactionSource,
        enabled = enabled,
    )

    if (!settingsState.isGlassAlphaEnabled) {
        TextButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = animatedShape,
            colors = colors ?: ButtonDefaults.textButtonColors(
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

    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val resolvedContainerColor = colors.containerColor(enabled = enabled).takeIfSpecifiedOrElse(color)
    val resolvedContentColor = colors.contentColor(enabled = enabled).takeIfSpecifiedOrElse(contentColor)
    val disabledContentColor = colors.contentColor(enabled = false).takeIfSpecifiedOrElse(
        resolvedContentColor.copy(alpha = 0.38f),
    )
    // 保持 TextButton 低视觉权重：常态透明，按压或聚焦时再浮现轻玻璃高亮。
    val showGlassHighlight = enabled && (isPressed || isFocused)

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) {
        LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
            TextButton(
                onClick = onClick,
                modifier = if (showGlassHighlight) {
                    Modifier.glassControlStyle(
                        style = style,
                        backgroundAlpha = (style.backgroundAlpha + 0.02f).coerceAtMost(1f),
                        shape = animatedShape,
                        color = resolvedContainerColor,
                        borderWidth = borderWidth,
                        enabled = enabled,
                    )
                } else {
                    Modifier
                },
                enabled = enabled,
                shape = animatedShape,
                colors = ButtonDefaults.textButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = resolvedContentColor,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = disabledContentColor,
                ),
                elevation = null,
                border = border,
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
