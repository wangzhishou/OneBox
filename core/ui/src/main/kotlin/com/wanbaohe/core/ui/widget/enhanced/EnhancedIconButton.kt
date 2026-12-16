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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.theme.mixedContainer
import com.wanbaohe.core.ui.theme.onMixedContainer
import com.wanbaohe.core.ui.theme.outlineVariant
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassControlStyle
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction

@Composable
fun EnhancedIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    containerColor: Color = Color.Transparent,
    contentColor: Color = contentColor(containerColor),
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant(onTopOf = containerColor),
    shape: Shape = IconButtonDefaults.smallRoundShape,
    pressedShape: Shape = IconButtonDefaults.smallPressedShape,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    forceMinimumInteractiveComponentSize: Boolean = true,
    enableAutoShadowAndBorder: Boolean = containerColor != Color.Transparent,
    content: @Composable () -> Unit
) {
    val settingsState = LocalSettingsState.current
    val haptics = LocalHapticFeedback.current
    val animatedShape = shapeByInteraction(
        shape = shape,
        pressedShape = pressedShape,
        interactionSource = interactionSource,
        enabled = enabled,
    )
    val isGlassActive = settingsState.isGlassAlphaEnabled && containerColor != Color.Transparent
    val resolvedContainerColor = if (isGlassActive) Color.Transparent else containerColor
    val iconColors = IconButtonDefaults.iconButtonColors(
        contentColor = contentColor,
        containerColor = resolvedContainerColor,
    )
    val resolvedBorder = if (isGlassActive) {
        null
    } else {
        BorderStroke(
            width = animateDpAsState(
                targetValue = if (enableAutoShadowAndBorder) settingsState.borderWidth else 0.dp,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            ).value,
            color = animateColorAsState(
                targetValue = if (enableAutoShadowAndBorder) borderColor else Color.Transparent,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            ).value,
        )
    }
    val glassModifier = if (isGlassActive) {
        Modifier.glassControlStyle(
            style = GlassStyle.Regular,
            shape = animatedShape,
            color = containerColor,
            borderWidth = if (enableAutoShadowAndBorder) settingsState.borderWidth else 0.dp,
            enabled = enabled,
        )
    } else {
        Modifier
    }

    // 外层保留 48dp 触控排布空间，内层置 Dp.Unspecified 让视觉图标按钮保持 40dp 且玻璃不外溢。
    Box(
        modifier = if (forceMinimumInteractiveComponentSize) {
            modifier.minimumInteractiveComponentSize()
        } else {
            modifier
        },
        contentAlignment = Alignment.Center,
    ) {
        LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
            if (onLongClick == null) {
                OutlinedIconButton(
                    onClick = {
                        onClick()
                        haptics.press()
                    },
                    modifier = glassModifier,
                    shape = animatedShape,
                    colors = iconColors,
                    enabled = enabled,
                    border = resolvedBorder,
                    interactionSource = interactionSource,
                    content = content,
                )
            } else {
                Surface(
                    modifier = Modifier
                        .size(40.dp)
                        .then(glassModifier)
                        .clip(animatedShape)
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            enabled = enabled,
                            role = Role.Button,
                            onClick = {
                                onClick()
                                haptics.press()
                            },
                            onLongClick = {
                                onLongClick()
                                haptics.longPress()
                            },
                        ),
                    shape = animatedShape,
                    color = if (enabled) iconColors.containerColor else iconColors.disabledContainerColor,
                    contentColor = if (enabled) iconColors.contentColor else iconColors.disabledContentColor,
                    border = resolvedBorder,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        content()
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