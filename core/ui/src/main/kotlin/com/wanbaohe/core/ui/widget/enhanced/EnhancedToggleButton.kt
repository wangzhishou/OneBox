/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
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

package com.wanbaohe.core.ui.widget.enhanced

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.flatGlassContainerColor
import com.wanbaohe.core.ui.widget.glass.glassControlStyle
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction

@Composable
fun EnhancedToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shapes: ToggleButtonShapes = ToggleButtonDefaults.shapesFor(ButtonDefaults.MinHeight),
    colors: ToggleButtonColors = ToggleButtonDefaults.colors(),
    elevation: Dp = 0.dp,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    val realInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val settingsState = LocalSettingsState.current
    val isGlassActive = settingsState.isGlassAlphaEnabled
    val glassStyle = if (checked) GlassStyle.Medium else GlassStyle.Regular
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()

    val animatedContainerColor by animateColorAsState(
        targetValue = colors.containerColor(enabled, checked),
        animationSpec = colorSpec,
        label = "enhancedToggleButtonContainerColor",
    )
    val animatedContentColor by animateColorAsState(
        targetValue = colors.contentColor(enabled, checked),
        animationSpec = colorSpec,
        label = "enhancedToggleButtonContentColor",
    )
    val buttonShape = shapeByInteraction(
        shape = if (checked) shapes.checkedShape else shapes.shape,
        pressedShape = shapes.pressedShape,
        interactionSource = realInteractionSource,
        enabled = enabled,
    )

    val haptics = LocalHapticFeedback.current
    val focus = LocalFocusManager.current

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) {
        LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
            val surfaceModifier = Modifier
                .semantics { role = Role.Checkbox }
                .then(
                    if (isGlassActive) {
                        Modifier.glassControlStyle(
                            style = glassStyle,
                            shape = buttonShape,
                            color = animatedContainerColor,
                            borderWidth = border?.width ?: 0.9.dp,
                            enabled = enabled,
                        )
                    } else {
                        Modifier
                    }
                )
            Surface(
                checked = checked,
                onCheckedChange = {
                    focus.clearFocus()
                    haptics.press()
                    onCheckedChange(it)
                },
                modifier = surfaceModifier,
                enabled = enabled,
                shape = buttonShape,
                color = when {
                    isGlassActive -> Color.Transparent
                    enabled -> flatGlassContainerColor(
                        color = animatedContainerColor,
                        style = glassStyle,
                    )
                    else -> animatedContainerColor
                },
                contentColor = animatedContentColor,
                shadowElevation = if (isGlassActive) 0.dp else elevation,
                border = if (isGlassActive) null else border,
                interactionSource = realInteractionSource
            ) {
                val mergedStyle = LocalTextStyle.current.merge(MaterialTheme.typography.labelLarge)

                CompositionLocalProvider(
                    LocalContentColor provides animatedContentColor,
                    LocalTextStyle provides mergedStyle
                ) {
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = ToggleButtonDefaults.MinHeight)
                            .padding(contentPadding),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        content = content
                    )
                }
            }
        }
    }
}

@Stable
private fun ToggleButtonColors.containerColor(enabled: Boolean, checked: Boolean): Color {
    return when {
        enabled && checked -> checkedContainerColor
        enabled && !checked -> containerColor
        else -> disabledContainerColor
    }
}

@Stable
private fun ToggleButtonColors.contentColor(enabled: Boolean, checked: Boolean): Color {
    return when {
        enabled && checked -> checkedContentColor
        enabled && !checked -> contentColor
        else -> disabledContentColor
    }
}