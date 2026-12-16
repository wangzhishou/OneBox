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

package com.wanbaohe.core.ui.widget.enhanced

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.theme.mixedContainer
import com.wanbaohe.core.ui.theme.onMixedContainer
import com.wanbaohe.core.ui.theme.outlineVariant
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassControlStyle
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
fun EnhancedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = contentColor(containerColor),
    @Suppress("UNUSED_PARAMETER")
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant(onTopOf = containerColor),
    shape: Shape = AutoCornersShape(50),
    pressedShape: Shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    glassStyle: GlassStyle = GlassStyle.Regular,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable RowScope.() -> Unit
) {
    val settingsState = LocalSettingsState.current
    val haptics = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()

    val animatedShape = shapeByInteraction(
        shape = shape,
        pressedShape = pressedShape,
        interactionSource = interactionSource,
        enabled = enabled,
    )

    val disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val animatedContainerColor = animateColorAsState(
        targetValue = if (enabled) containerColor
        else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = colorSpec,
    ).value
    val animatedContentColor = animateColorAsState(
        targetValue = if (enabled) contentColor
        else MaterialTheme.colorScheme.onSurface.copy(0.38f),
        animationSpec = colorSpec,
    ).value
    val surfaceModifier = if (!enabled && !settingsState.isGlassAlphaEnabled) {
        Modifier
            .clip(animatedShape)
            .background(disabledContainerColor, animatedShape)
    } else {
        Modifier.glassControlStyle(
            style = glassStyle,
            shape = animatedShape,
            color = animatedContainerColor,
            borderWidth = settingsState.borderWidth,
            enabled = enabled,
        )
    }

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) {
        LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
            if (onLongClick == null) {
                OutlinedButton(
                    onClick = {
                        onClick()
                        focus.clearFocus()
                        haptics.press()
                    },
                    modifier = surfaceModifier,
                    shape = animatedShape,
                    colors = ButtonDefaults.buttonColors(
                        contentColor = animatedContentColor,
                        containerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        disabledContentColor = animatedContentColor,
                    ),
                    enabled = enabled,
                    border = null,
                    contentPadding = contentPadding,
                    interactionSource = interactionSource,
                    content = content
                )
            } else {
                // 使用原生 combinedClickable 同时保留无障碍点击与长按动作，避免 PressInteraction 劫持导致 TalkBack/键盘失效。
                Surface(
                    modifier = surfaceModifier
                        .defaultMinSize(
                            minWidth = ButtonDefaults.MinWidth,
                            minHeight = ButtonDefaults.MinHeight,
                        )
                        .clip(animatedShape)
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            enabled = enabled,
                            role = Role.Button,
                            onClick = {
                                onClick()
                                focus.clearFocus()
                                haptics.press()
                            },
                            onLongClick = {
                                onLongClick()
                                focus.clearFocus()
                                haptics.longPress()
                            },
                        ),
                    shape = animatedShape,
                    color = Color.Transparent,
                    contentColor = animatedContentColor,
                ) {
                    val mergedStyle = LocalTextStyle.current.merge(MaterialTheme.typography.labelLarge)
                    CompositionLocalProvider(
                        LocalContentColor provides animatedContentColor,
                        LocalTextStyle provides mergedStyle,
                    ) {
                        Row(
                            modifier = Modifier.padding(contentPadding),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            content = content,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun contentColor(
    backgroundColor: Color
) = MaterialTheme.colorScheme.contentColorFor(backgroundColor).takeOrElse {
    if (backgroundColor == MaterialTheme.colorScheme.mixedContainer) MaterialTheme.colorScheme.onMixedContainer
    else LocalContentColor.current
}