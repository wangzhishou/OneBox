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
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction

/**
 * 毛玻璃风格 [IconButton]（标准变体，无填充）—— 参数与 M3 对齐。
 *
 * 外层保留 M3 标准 `48dp` 最小触控热区（[minimumInteractiveComponentSize]），
 * 内部由底层 [IconButton] 渲染 `40dp` 容器。容器形状默认 [ThemeCorners]，
 * 跟着组件圆角缩放：100% 仍是圆形，0% 变成矩形。
 * - 在 `TopAppBar` 中相邻两个按钮自然形成 `8dp` 视觉间距；
 * - 靠边按钮的边缘距屏幕 `8dp`（`4dp` 顶栏内边距 + `4dp` 热区留白），`24dp` 图标本体距边缘 `16dp`。
 *
 * [showBackground] 为 false 时始终使用透明背景。
 */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    interactionSource: MutableInteractionSource? = null,
    style: GlassStyle = GlassStyle.Thin,
    showBackground: Boolean = true,
    glassBorderWidth: Dp = 0.75.dp,
    shape: Shape = ThemeCorners(50),
    pressedShape: Shape = shape,
    content: @Composable () -> Unit,
) {
    val settingsState = LocalSettingsState.current
    val resolvedContainerColor = colors.containerColor(enabled = enabled).takeIfSpecifiedOrElse(
        MaterialTheme.colorScheme.surfaceContainer,
    )
    @Suppress("NAME_SHADOWING")
    val interactionSource = interactionSource ?: remember { MutableInteractionSource() }
    val animatedShape = shapeByInteraction(
        shape = shape,
        pressedShape = pressedShape,
        interactionSource = interactionSource,
        enabled = enabled,
    )

    if (!settingsState.isGlassAlphaEnabled || !showBackground) {
        IconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = colors.copy(
                containerColor = if (showBackground) {
                    flatGlassContainerColor(
                        color = resolvedContainerColor,
                        style = style,
                    )
                } else {
                    Color.Transparent
                },
                disabledContainerColor = if (showBackground) {
                    colors.disabledContainerColor
                } else {
                    Color.Transparent
                },
            ),
            interactionSource = interactionSource,
            shape = animatedShape,
            content = content,
        )
        return
    }

    val resolvedContentColor = colors.contentColor(enabled = enabled)

    val glassModifier = if (enabled) {
        Modifier.glassSimpleStyle(
            style = style,
            backgroundAlpha = style.backgroundAlpha,
            shape = animatedShape,
            color = resolvedContainerColor,
            borderWidth = glassBorderWidth,
            blurRadius = 16.dp,
        )
    } else {
        Modifier.glassControlStyle(
            style = style,
            backgroundAlpha = style.backgroundAlpha,
            shape = animatedShape,
            color = resolvedContainerColor,
            borderWidth = glassBorderWidth,
            enabled = false,
        )
    }

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
    ) {
        LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
            IconButton(
                onClick = onClick,
                modifier = glassModifier,
                enabled = enabled,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = resolvedContentColor,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = colors.contentColor(enabled = false),
                ),
                interactionSource = interactionSource,
                shape = animatedShape,
                content = content,
            )
        }
    }
}

/**
 * 毛玻璃风格 [FilledIconButton]（实心填充）—— 参数与 M3 对齐。
 * 外层保留 M3 标准 `48dp` 最小触控热区，内层绘制 `40dp` 玻璃容器。
 */
@Composable
fun GlassFilledIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ThemeCorners(50),
    pressedShape: Shape = shape,
    colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ),
    interactionSource: MutableInteractionSource? = null,
    style: GlassStyle = GlassStyle.Medium,
    glassBorderWidth: Dp = 0.9.dp,
    content: @Composable () -> Unit,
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
        FilledIconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = animatedShape,
            colors = colors.copy(
                containerColor = flatGlassContainerColor(
                    color = colors.containerColor(enabled = enabled)
                )
            ),
            interactionSource = interactionSource,
            content = content,
        )
        return
    }

    val resolvedContentColor = colors.contentColor(enabled = enabled)
    val glassColor = colors.containerColor(enabled = enabled).takeIfSpecifiedOrElse(
        MaterialTheme.colorScheme.primaryContainer,
    )

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
    ) {
        LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
            FilledIconButton(
                onClick = onClick,
                modifier = Modifier.glassControlStyle(
                    style = style,
                    backgroundAlpha = (style.backgroundAlpha + 0.10f).coerceAtMost(1f),
                    shape = animatedShape,
                    color = glassColor,
                    borderWidth = glassBorderWidth,
                    enabled = enabled,
                ),
                enabled = enabled,
                shape = animatedShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = resolvedContentColor,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = colors.contentColor(enabled = false),
                ),
                interactionSource = interactionSource,
                content = content,
            )
        }
    }
}

/**
 * 毛玻璃风格 [OutlinedIconButton]（描边变体）—— 参数与 M3 对齐。
 * 外层保留 M3 标准 `48dp` 最小触控热区，内层绘制 `40dp` 玻璃容器。
 */
@Composable
fun GlassOutlinedIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ThemeCorners(50),
    pressedShape: Shape = shape,
    colors: IconButtonColors = IconButtonDefaults.outlinedIconButtonColors(),
    border: BorderStroke? = IconButtonDefaults.outlinedIconButtonBorder(enabled),
    interactionSource: MutableInteractionSource? = null,
    style: GlassStyle = GlassStyle.Regular,
    glassBorderWidth: Dp = 1.dp,
    content: @Composable () -> Unit,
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
        OutlinedIconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = animatedShape,
            colors = colors.copy(
                containerColor = flatGlassContainerColor(
                    color = colors.containerColor(enabled = enabled)
                )
            ),
            border = border,
            interactionSource = interactionSource,
            content = content,
        )
        return
    }

    val resolvedContentColor = colors.contentColor(enabled = enabled)
    val glassColor = colors.containerColor(enabled = enabled).takeIfSpecifiedOrElse(
        MaterialTheme.colorScheme.surfaceContainer,
    )

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
    ) {
        LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
            OutlinedIconButton(
                onClick = onClick,
                modifier = Modifier.glassControlStyle(
                    style = style,
                    backgroundAlpha = (style.backgroundAlpha + 0.03f).coerceAtMost(1f),
                    shape = animatedShape,
                    color = glassColor,
                    borderWidth = glassBorderWidth,
                    enabled = enabled,
                ),
                enabled = enabled,
                shape = animatedShape,
                colors = IconButtonDefaults.outlinedIconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = resolvedContentColor,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = colors.contentColor(enabled = false),
                ),
                border = null,
                interactionSource = interactionSource,
                content = content,
            )
        }
    }
}

private fun IconButtonColors.containerColor(enabled: Boolean): Color = if (enabled) {
    containerColor
} else {
    disabledContainerColor
}

private fun IconButtonColors.contentColor(enabled: Boolean): Color = if (enabled) {
    contentColor
} else {
    disabledContentColor
}

private fun Color.takeIfSpecifiedOrElse(fallback: Color): Color {
    return if (this != Color.Unspecified && this != Color.Transparent) this else fallback
}
