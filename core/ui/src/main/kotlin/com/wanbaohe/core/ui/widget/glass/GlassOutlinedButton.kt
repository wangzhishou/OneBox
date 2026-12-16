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
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * 毛玻璃风格 OutlinedButton —— 参数与 Material3 [OutlinedButton] 完全对齐。
 *
 * - **Glassmorphism 开启** → 内部容器透明，由 [glassControlStyle] 接管玻璃描边/底色
 * - **Glassmorphism 关闭** → 退化为标准 M3 [OutlinedButton]
 *
 * @param style              毛玻璃浓度等级
 * @param color              玻璃底色（玻璃开启时作为容器色调）
 * @param contentColor       内容（文字/图标）颜色
 * @param borderWidth        描边宽度
 */
@Composable
fun GlassOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = AutoCornersShape(OneBoxDesignSystem.mediumRadius),
    pressedShape: Shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    style: GlassStyle = GlassStyle.Regular,
    borderWidth: Dp = 1.dp,
    @Suppress("UNUSED_PARAMETER")
    blurRadius: Dp = 20.dp,
    colors: ButtonColors? = null,
    border: BorderStroke? = null,
    elevation: ButtonElevation? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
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
        val resolvedBorder = border ?: if (borderWidth > 0.dp) {
            BorderStroke(
                width = borderWidth,
                color = if (enabled) {
                    MaterialTheme.colorScheme.outlineVariant
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                },
            )
        } else {
            null
        }
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = animatedShape,
            colors = colors ?: ButtonDefaults.outlinedButtonColors(
                containerColor = if (color == MaterialTheme.colorScheme.surface) {
                    Color.Transparent
                } else {
                    flatGlassContainerColor(color = color, style = style)
                },
                contentColor = contentColor,
            ),
            elevation = elevation,
            border = resolvedBorder,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content,
        )
        return
    }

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
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier.glassControlStyle(
                    style = style,
                    backgroundAlpha = (style.backgroundAlpha + 0.02f).coerceAtMost(1f),
                    shape = animatedShape,
                    color = resolvedContainerColor,
                    borderWidth = borderWidth,
                    enabled = enabled,
                ),
                enabled = enabled,
                shape = animatedShape,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = resolvedContentColor,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = disabledContentColor,
                ),
                elevation = null,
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
