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

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ToggleButtonElevation
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButtonColors
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

/**
 * 基于 Material 3 1.5 稳定版 [ToggleButton] 封装的毛玻璃切换按钮。
 *
 * - 保留 48dp 最小触控热区，视觉随 [shapes] 与主题圆角同步形变
 * - 状态切换色彩走 [MaterialTheme.motionScheme.fastEffectsSpec]
 */
@Composable
fun GlassToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shapes: ToggleButtonShapes = ToggleButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
    colors: ToggleButtonColors = ToggleButtonDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ),
    elevation: ToggleButtonElevation? = ToggleButtonDefaults.elevation(defaultElevation = 0.dp),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
    interactionSource: MutableInteractionSource? = null,
    style: GlassStyle = if (checked) GlassStyle.Medium else GlassStyle.Regular,
    glassBorderWidth: Dp = 0.9.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val settingsState = LocalSettingsState.current
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val targetContainer = when {
        !enabled -> colors.disabledContainerColor
        checked -> colors.checkedContainerColor
        else -> colors.containerColor
    }
    val targetContent = when {
        !enabled -> colors.disabledContentColor
        checked -> colors.checkedContentColor
        else -> colors.contentColor
    }
    val animatedContainerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = colorSpec,
        label = "GlassToggleButtonContainerColor",
    )
    val animatedContentColor by animateColorAsState(
        targetValue = targetContent,
        animationSpec = colorSpec,
        label = "GlassToggleButtonContentColor",
    )
    val animatedShape = shapeByInteraction(
        shape = if (checked) shapes.checkedShape else shapes.shape,
        pressedShape = shapes.pressedShape,
        interactionSource = resolvedInteractionSource,
        enabled = enabled,
    )

    if (!settingsState.isGlassAlphaEnabled) {
        ToggleButton(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            shapes = ToggleButtonShapes(
                shape = animatedShape,
                pressedShape = shapes.pressedShape,
                checkedShape = shapes.checkedShape,
            ),
            colors = colors.copy(
                containerColor = flatGlassContainerColor(
                    color = animatedContainerColor,
                    style = style,
                ),
                checkedContainerColor = flatGlassContainerColor(
                    color = animatedContainerColor,
                    style = style,
                ),
            ),
            elevation = elevation,
            border = border,
            contentPadding = contentPadding,
            interactionSource = resolvedInteractionSource,
            content = content,
        )
        return
    }

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) {
        LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
            ToggleButton(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.glassControlStyle(
                    style = style,
                    shape = animatedShape,
                    color = animatedContainerColor,
                    borderWidth = border?.width ?: glassBorderWidth,
                    enabled = enabled,
                ),
                enabled = enabled,
                shapes = ToggleButtonShapes(
                    shape = animatedShape,
                    pressedShape = shapes.pressedShape,
                    checkedShape = shapes.checkedShape,
                ),
                colors = ToggleButtonDefaults.colors(
                    containerColor = Color.Transparent,
                    contentColor = animatedContentColor,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = colors.disabledContentColor,
                    checkedContainerColor = Color.Transparent,
                    checkedContentColor = animatedContentColor,
                ),
                elevation = ToggleButtonDefaults.elevation(defaultElevation = 0.dp),
                border = null,
                contentPadding = contentPadding,
                interactionSource = resolvedInteractionSource,
                content = content,
            )
        }
    }
}

/**
 * 基于 Material 3 1.5 [FilledIconToggleButton] 封装的毛玻璃图标切换按钮。
 */
@Composable
fun GlassIconToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ThemeCorners(50),
    checkedShape: Shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
    pressedShape: Shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
    colors: IconToggleButtonColors = IconButtonDefaults.filledIconToggleButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ),
    interactionSource: MutableInteractionSource? = null,
    style: GlassStyle = if (checked) GlassStyle.Medium else GlassStyle.Regular,
    glassBorderWidth: Dp = 0.9.dp,
    content: @Composable () -> Unit,
) {
    val settingsState = LocalSettingsState.current
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val targetContainer = when {
        !enabled -> colors.disabledContainerColor
        checked -> colors.checkedContainerColor
        else -> colors.containerColor
    }
    val targetContent = when {
        !enabled -> colors.disabledContentColor
        checked -> colors.checkedContentColor
        else -> colors.contentColor
    }
    val animatedContainerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = colorSpec,
        label = "GlassIconToggleButtonContainerColor",
    )
    val animatedContentColor by animateColorAsState(
        targetValue = targetContent,
        animationSpec = colorSpec,
        label = "GlassIconToggleButtonContentColor",
    )
    val animatedShape = shapeByInteraction(
        shape = if (checked) checkedShape else shape,
        pressedShape = pressedShape,
        interactionSource = resolvedInteractionSource,
        enabled = enabled,
    )

    if (!settingsState.isGlassAlphaEnabled) {
        FilledIconToggleButton(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            shape = animatedShape,
            colors = colors.copy(
                containerColor = flatGlassContainerColor(
                    color = animatedContainerColor,
                    style = style,
                ),
                checkedContainerColor = flatGlassContainerColor(
                    color = animatedContainerColor,
                    style = style,
                ),
            ),
            interactionSource = resolvedInteractionSource,
            content = content,
        )
        return
    }

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
    ) {
        LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
            FilledIconToggleButton(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.glassControlStyle(
                    style = style,
                    shape = animatedShape,
                    color = animatedContainerColor,
                    borderWidth = glassBorderWidth,
                    enabled = enabled,
                ),
                enabled = enabled,
                shape = animatedShape,
                colors = IconButtonDefaults.filledIconToggleButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = animatedContentColor,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = colors.disabledContentColor,
                    checkedContainerColor = Color.Transparent,
                    checkedContentColor = animatedContentColor,
                ),
                interactionSource = resolvedInteractionSource,
                content = content,
            )
        }
    }
}
