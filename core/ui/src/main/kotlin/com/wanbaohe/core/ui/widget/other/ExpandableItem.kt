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

package com.wanbaohe.core.ui.widget.other

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.hapticsCombinedClickable
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.animateContentSizeNoClip
import com.wanbaohe.core.ui.widget.modifier.container
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
fun ExpandableItem(
    modifier: Modifier = Modifier,
    visibleContent: @Composable RowScope.(Boolean) -> Unit,
    expandableContent: @Composable ColumnScope.(Boolean) -> Unit,
    initialState: Boolean = false,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    shape: Shape = OneBoxDesignSystem.sectionCardShape,
    pressedShape: Shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
    color: Color = Color.Unspecified,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    canExpand: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    expansionIconContainerColor: Color = Color.Transparent
) {
    val animatedShape = shapeByInteraction(
        shape = shape,
        pressedShape = pressedShape,
        interactionSource = interactionSource
    )
    val spatialSizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    val effectsAlphaSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Column(
        modifier = Modifier
            .then(modifier)
            .container(
                color = color,
                resultPadding = 0.dp,
                shape = animatedShape
            )
            .animateContentSizeNoClip(
                animationSpec = spatialSizeSpec
            )
    ) {
        var expanded by rememberSaveable(initialState) { mutableStateOf(initialState) }
        val rotation by animateFloatAsState(
            targetValue = if (expanded) 180f else 0f,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "expandableItemRotation",
        )
        Row(
            modifier = Modifier
                .clip(animatedShape)
                .hapticsCombinedClickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onLongClick = onLongClick
                ) {
                    if (canExpand) {
                        expanded = !expanded
                    }
                    onClick()
                }
                .padding(OneBoxDesignSystem.compactSpacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(Modifier.weight(1f)) {
                visibleContent(expanded)
            }
            if (canExpand) {
                EnhancedIconButton(
                    containerColor = expansionIconContainerColor,
                    onClick = { expanded = !expanded }
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
                        contentDescription = stringResource(com.shifenmiao.core.R.string.expand),
                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize).rotate(rotation),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        BoxAnimatedVisibility(
            visible = expanded,
            enter = fadeIn(effectsAlphaSpec) + expandVertically(spatialSizeSpec),
            exit = fadeOut(effectsAlphaSpec) + shrinkVertically(spatialSizeSpec)
        ) {
            Column(verticalArrangement = verticalArrangement) {
                Spacer(modifier = Modifier.height(OneBoxDesignSystem.compactSpacing))
                expandableContent(expanded)
                Spacer(modifier = Modifier.height(OneBoxDesignSystem.compactSpacing))
            }
        }
    }
}