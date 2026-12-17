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

package com.wanbaohe.core.ui.widget.preferences

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.theme.DisabledAlpha
import com.wanbaohe.core.ui.utils.provider.ProvideContainerDefaults
import com.wanbaohe.core.ui.widget.enhanced.hapticsClickable
import com.wanbaohe.core.ui.widget.enhanced.hapticsCombinedClickable
import com.wanbaohe.core.ui.widget.icon_shape.IconShapeContainer
import com.wanbaohe.core.ui.widget.icon_shape.IconShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.container
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


@Composable
fun PreferenceItemOverload(
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    title: String,
    enabled: Boolean = true,
    subtitle: String? = null,
    startIcon: (@Composable () -> Unit)? = null,
    endIcon: (@Composable () -> Unit)? = null,
    badge: (@Composable RowScope.() -> Unit)? = null,
    shape: Shape = OneBoxDesignSystem.listRowShape,
    pressedShape: Shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
    color: Color = Color.Unspecified,
    contentColor: Color = contentColorFor(backgroundColor = color),
    overrideIconShapeContentColor: Boolean = false,
    resultModifier: Modifier = Modifier.padding(OneBoxDesignSystem.screenPadding),
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = OneBoxDesignSystem.compactSpacing),
    titleFontStyle: TextStyle = PreferenceItemDefaults.TitleFontStyle,
    titleMinLines: Int = 1,
    titleMaxLines: Int = Int.MAX_VALUE,
    subtitleMinLines: Int = 1,
    subtitleMaxLines: Int = Int.MAX_VALUE,
    onDisabledClick: (() -> Unit)? = null,
    drawStartIconContainer: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    bottomContent: (@Composable () -> Unit)? = null
) {
    CompositionLocalProvider(
        LocalSettingsState provides LocalSettingsState.current.let {
            if (!enabled) it.copy(
                drawContainerShadows = false
            ) else it
        }
    ) {
        val animatedShape = shapeByInteraction(
            shape = shape,
            pressedShape = pressedShape,
            interactionSource = interactionSource,
            enabled = enabled,
        )
        val contentAlpha = animateFloatAsState(
            targetValue = if (enabled) 1f else DisabledAlpha,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "preferenceItemEnabledAlpha",
        )
        Card(
            shape = animatedShape,
            modifier = modifier
                .container(
                    shape = animatedShape,
                    resultPadding = 0.dp,
                    color = color
                )
                .graphicsLayer {
                    val a = contentAlpha.value
                    alpha = a
                    clip = a != 1f
                },
            colors = CardDefaults.cardColors(
                containerColor = Color.Transparent,
                contentColor = contentColor
            )
        ) {
            Row(
                modifier = Modifier
                    .clip(animatedShape)
                    .then(
                        onClick
                            ?.let {
                                if (enabled) {
                                    Modifier.hapticsCombinedClickable(
                                        interactionSource = interactionSource,
                                        indication = LocalIndication.current,
                                        onClick = onClick,
                                        onLongClick = onLongClick
                                    )
                                } else {
                                    if (onDisabledClick != null) {
                                        Modifier.hapticsClickable(onClick = onDisabledClick)
                                    } else Modifier
                                }
                            } ?: Modifier
                    )
                    .then(resultModifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                startIcon?.let {
                    ProvideContainerDefaults(
                        color = color
                    ) {
                        Row {
                            IconShapeContainer(
                                enabled = drawStartIconContainer,
                                contentColor = if (overrideIconShapeContentColor) {
                                    Color.Unspecified
                                } else IconShapeDefaults.contentColor,
                                content = {
                                    startIcon()
                                }
                            )
                            Spacer(modifier = Modifier.width(OneBoxDesignSystem.screenPadding))
                        }
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .padding(end = OneBoxDesignSystem.screenPadding)
                ) {
                    Row {
                        AnimatedContent(
                            targetState = title,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            modifier = Modifier.weight(1f, fill = badge == null)
                        ) { title ->
                            Text(
                                text = title,
                                style = titleFontStyle,
                                minLines = titleMinLines,
                                maxLines = titleMaxLines
                            )
                        }
                        badge?.invoke(this)
                    }
                    AnimatedContent(
                        targetState = subtitle,
                        transitionSpec = { fadeIn() togetherWith fadeOut() }
                    ) { sub ->
                        sub?.let {
                            Column {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = sub,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Start,
                                    fontWeight = FontWeight.Normal,
                                    lineHeight = 14.sp,
                                    color = LocalContentColor.current.copy(alpha = 0.5f),
                                    minLines = subtitleMinLines,
                                    maxLines = subtitleMaxLines
                                )
                            }
                        }
                    }
                }
                ProvideContainerDefaults {
                    endIcon?.invoke()
                }
            }
            bottomContent?.invoke()
        }
    }
}