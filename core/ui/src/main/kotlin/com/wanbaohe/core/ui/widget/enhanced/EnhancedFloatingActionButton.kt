/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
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
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.wanbaohe.core.ui.theme.mixedContainer
import com.wanbaohe.core.ui.theme.onMixedContainer
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.containerFabBorder
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction

@Composable
fun EnhancedFloatingActionButton(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    type: EnhancedFloatingActionButtonType = LocalFABType.current,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = contentColor(containerColor),
    interactionSource: MutableInteractionSource? = remember { MutableInteractionSource() },
    content: @Composable RowScope.() -> Unit
) {
    val spatialDpSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Dp>()
    val effectsColorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val width by animateDpAsState(
        targetValue = type.width,
        animationSpec = spatialDpSpec,
        label = "enhancedFabWidth",
    )
    val height by animateDpAsState(
        targetValue = type.height,
        animationSpec = spatialDpSpec,
        label = "enhancedFabHeight",
    )
    val animatedContainerColor by animateColorAsState(
        targetValue = containerColor,
        animationSpec = effectsColorSpec,
        label = "enhancedFabContainerColor",
    )
    val animatedContentColor by animateColorAsState(
        targetValue = contentColor,
        animationSpec = effectsColorSpec,
        label = "enhancedFabContentColor",
    )
    val haptics = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val realInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val enabled = onClick != null || onLongClick != null

    val shape = shapeByInteraction(
        shape = type.shape(),
        pressedShape = AutoCornersShape(max(width, height) / 8),
        interactionSource = realInteractionSource,
        enabled = enabled,
    )

    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
    ) {
        LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
            if (onLongClick == null) {
                FloatingActionButton(
                    onClick = {
                        if (onClick != null) {
                            onClick()
                            focus.clearFocus()
                            haptics.press()
                        }
                    },
                    modifier = Modifier
                        .sizeIn(minWidth = width, minHeight = height)
                        .containerFabBorder(
                            shape = shape,
                            autoElevation = 0.dp
                        ),
                    elevation = FloatingActionButtonDefaults.bottomAppBarFabElevation(),
                    contentColor = animatedContentColor,
                    shape = shape,
                    containerColor = animatedContainerColor,
                    interactionSource = realInteractionSource,
                    content = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            content = content
                        )
                    }
                )
            } else {
                Surface(
                    modifier = Modifier
                        .sizeIn(minWidth = width, minHeight = height)
                        .containerFabBorder(
                            shape = shape,
                            autoElevation = 0.dp
                        )
                        .clip(shape)
                        .combinedClickable(
                            interactionSource = realInteractionSource,
                            indication = LocalIndication.current,
                            enabled = enabled,
                            role = Role.Button,
                            onClick = {
                                if (onClick != null) {
                                    onClick()
                                    focus.clearFocus()
                                    haptics.press()
                                }
                            },
                            onLongClick = {
                                onLongClick()
                                focus.clearFocus()
                                haptics.longPress()
                            },
                        ),
                    shape = shape,
                    color = animatedContainerColor,
                    contentColor = animatedContentColor,
                    shadowElevation = 0.dp,
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides animatedContentColor,
                        LocalTextStyle provides MaterialTheme.typography.labelLarge,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                content = content,
                            )
                        }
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


sealed class EnhancedFloatingActionButtonType(
    val width: Dp,
    val height: Dp,
    val shape: @Composable () -> Shape
) {
    constructor(
        size: Dp,
        shape: @Composable () -> Shape
    ) : this(
        width = size,
        height = size,
        shape = shape
    )

    data object Small : EnhancedFloatingActionButtonType(
        size = 40.dp,
        shape = { ShapeDefaults.small }
    )

    data object Primary : EnhancedFloatingActionButtonType(
        size = 56.dp,
        shape = { ShapeDefaults.default }
    )

    /**
     * 紧凑方钮：48×48 圆角方形，用于底部操作栏里成组出现的
     * "icon + 背景容器" 按钮（选图 / 保存 / 分享 / 原图…）。
     */
    data object Compact : EnhancedFloatingActionButtonType(
        size = 48.dp,
        shape = { ShapeDefaults.small }
    )

    data object SecondaryHorizontal : EnhancedFloatingActionButtonType(
        width = 42.dp,
        height = 56.dp,
        shape = { ShapeDefaults.circle }
    )

    data object SecondaryVertical : EnhancedFloatingActionButtonType(
        width = 56.dp,
        height = 42.dp,
        shape = { ShapeDefaults.circle }
    )

    data object Large : EnhancedFloatingActionButtonType(
        size = 96.dp,
        shape = { ShapeDefaults.extremeLarge }
    )

    class Custom(
        size: Dp,
        shape: Shape
    ) : EnhancedFloatingActionButtonType(
        size = size,
        shape = { shape }
    )
}

val LocalFABType = compositionLocalOf<EnhancedFloatingActionButtonType> {
    EnhancedFloatingActionButtonType.Primary
}

@Composable
fun ProvideFABType(
    type: EnhancedFloatingActionButtonType,
    content: @Composable () -> Unit
) {
    LocalFABType.ProvidesValue(
        value = type,
        content = content
    )
}