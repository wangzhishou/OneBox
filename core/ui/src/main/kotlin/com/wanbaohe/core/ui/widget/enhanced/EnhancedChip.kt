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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.theme.DisabledAlpha
import com.wanbaohe.core.ui.utils.provider.LocalContainerShape
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.container
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
fun EnhancedChip(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(6.dp),
    selectedColor: Color,
    selectedContentColor: Color = MaterialTheme.colorScheme.contentColorFor(selectedColor),
    unselectedColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurface,
    shape: Shape = OneBoxDesignSystem.chipShape,
    pressedShape: Shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
    interactionSource: MutableInteractionSource? = null,
    defaultMinSize: Dp = 36.dp,
    enabled: Boolean = true,
    label: @Composable () -> Unit
) {
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val color by animateColorAsState(
        targetValue = if (selected) selectedColor else unselectedColor,
        animationSpec = colorSpec,
        label = "enhancedChipContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) selectedContentColor else unselectedContentColor,
        animationSpec = colorSpec,
        label = "enhancedChipContentColor",
    )

    val realInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val resultShape = shapeByInteraction(
        shape = shape,
        pressedShape = pressedShape,
        interactionSource = realInteractionSource,
        enabled = enabled && onClick != null,
    )

    CompositionLocalProvider(
        LocalTextStyle provides MaterialTheme.typography.labelLargeEmphasized.copy(
            color = contentColor
        ),
        LocalContentColor provides contentColor,
        LocalContainerShape provides null
    ) {
        Box(
            modifier = modifier
                .defaultMinSize(defaultMinSize, defaultMinSize)
                .alpha(if (enabled) 1f else DisabledAlpha)
                .container(
                    color = color,
                    resultPadding = 0.dp,
                    shape = resultShape
                )
                .then(
                    onClick?.let {
                        Modifier
                            .semantics {
                                this.selected = selected
                                this.role = Role.Checkbox
                            }
                            .hapticsClickable(
                                indication = LocalIndication.current,
                                interactionSource = realInteractionSource,
                                enabled = enabled,
                                onClick = it
                            )
                    } ?: Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                label()
            }
        }
    }
}