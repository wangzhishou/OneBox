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

package com.t8rin.imagetoolbox.core.filters.presentation.widget

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.filters.presentation.model.UiFilter
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.wanbaohe.core.ui.theme.outlineVariant
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.animateContentSizeNoClip
import com.wanbaohe.core.ui.widget.modifier.flatGlassContainer
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.value.ValueDialog
import com.wanbaohe.core.ui.widget.value.ValueText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExtension
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRemove
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDragHandle

@Composable
fun <T : Any> FilterItem(
    filter: UiFilter<T>,
    showDragHandle: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
    previewOnly: Boolean = false,
    onFilterChange: (value: Any) -> Unit,
    onCreateTemplate: (() -> Unit)?,
    backgroundColor: Color = Color.Unspecified,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    canHide: Boolean = true
) {
    var isControlsExpanded by rememberSaveable {
        mutableStateOf(true)
    }

    val isVisible = filter.isVisible

    if (!canHide && !isVisible) {
        SideEffect {
            filter.isVisible = true
        }
    }

    Box(
        modifier = Modifier.then(
            onLongPress?.let {
                Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = { it() }
                    )
                }
            } ?: Modifier
        )
    ) {
        Row(
            modifier = modifier
                .flatGlassContainer(color = backgroundColor, shape = shape)
                .animateContentSizeNoClip(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (previewOnly) 0.5f else 1f)
                    .then(
                        if (previewOnly) {
                            Modifier
                                .heightIn(max = 120.dp)
                                .fadingEdges(
                                    scrollableState = null,
                                    isVertical = true,
                                    length = 12.dp
                                )
                                .verticalScroll(rememberScrollState())
                        } else Modifier
                    )
            ) {
                var sliderValue by remember(filter) {
                    mutableFloatStateOf(
                        ((filter.value as? Number)?.toFloat()) ?: 0f
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!previewOnly) {
                        if (canHide) {
                            Box {
                                var showPopup by remember {
                                    mutableStateOf(false)
                                }

                                EnhancedIconButton(
                                    onClick = {
                                        showPopup = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore,
                                        contentDescription = "more"
                                    )
                                }

                                EnhancedDropdownMenu(
                                    expanded = showPopup,
                                    onDismissRequest = { showPopup = false },
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(IntrinsicSize.Max)
                                            .padding(horizontal = 8.dp)
                                    ) {
                                        EnhancedButton(
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = {
                                                onRemove()
                                                showPopup = false
                                            },
                                            shape = ShapeDefaults.top,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Icon(
                                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRemove,
                                                contentDescription = stringResource(R.string.create_template)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.remove))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        EnhancedButton(
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = {
                                                filter.isVisible = !isVisible
                                                onFilterChange(filter.value as Any)
                                                showPopup = false
                                            },
                                            shape = onCreateTemplate?.let {
                                                ShapeDefaults.center
                                            } ?: ShapeDefaults.bottom,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Icon(
                                                imageVector = if (isVisible) {
                                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibilityOff
                                                } else {
                                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibility
                                                },
                                                contentDescription = stringResource(R.string.remove)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                stringResource(
                                                    if (isVisible) R.string.hide
                                                    else R.string.show
                                                )
                                            )
                                        }
                                        onCreateTemplate?.let {
                                            Spacer(Modifier.height(4.dp))
                                            EnhancedButton(
                                                modifier = Modifier.fillMaxWidth(),
                                                onClick = {
                                                    onCreateTemplate()
                                                    showPopup = false
                                                },
                                                shape = ShapeDefaults.bottom,
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer
                                            ) {
                                                Icon(
                                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExtension,
                                                    contentDescription = stringResource(R.string.remove)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(stringResource(R.string.create_template))
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            EnhancedIconButton(
                                onClick = onRemove
                            ) {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRemove,
                                    contentDescription = stringResource(R.string.remove)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(filter.title),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .alpha(
                                    animateFloatAsState(if (isVisible) 1f else 0.5f).value
                                )
                                .padding(
                                    top = 8.dp,
                                    end = 8.dp,
                                    start = 16.dp,
                                    bottom = 8.dp
                                )
                                .fillMaxWidth(),
                            textDecoration = if (!isVisible) {
                                TextDecoration.LineThrough
                            } else null
                        )
                    }
                    if (!filter.value.isSingle() && !previewOnly) {
                        EnhancedIconButton(
                            onClick = {
                                isControlsExpanded = !isControlsExpanded
                            }
                        ) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
                                contentDescription = stringResource(com.shifenmiao.core.R.string.expand),
                                modifier = Modifier.size(OneBoxDesignSystem.chevronSize).rotate(
                                    animateFloatAsState(
                                        if (isControlsExpanded) 180f
                                        else 0f
                                    ).value
                                )
                            )
                        }
                    }
                    if (filter.value is Number) {
                        var showValueDialog by remember { mutableStateOf(false) }
                        ValueText(
                            value = sliderValue,
                            onClick = { showValueDialog = true }
                        )
                        ValueDialog(
                            roundTo = filter.paramsInfo[0].roundTo,
                            valueRange = filter.paramsInfo[0].valueRange,
                            valueState = sliderValue.toString(),
                            expanded = showValueDialog && !previewOnly,
                            onDismiss = { showValueDialog = false },
                            onValueUpdate = {
                                sliderValue = it
                                onFilterChange(it)
                            }
                        )
                    }
                }
                AnimatedVisibility(
                    visible = isControlsExpanded || filter.value.isSingle() || previewOnly
                ) {
                    FilterItemContent(
                        filter = filter,
                        onFilterChange = onFilterChange,
                        previewOnly = previewOnly
                    )
                }
            }
            if (showDragHandle) {
                Box(
                    modifier = Modifier
                        .height(if (filter.value is Unit) 32.dp else 64.dp)
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant())
                        .padding(start = 20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDragHandle,
                    contentDescription = stringResource(R.string.drag_handle_width),
                    modifier = Modifier
                        .size(48.dp)
                        .padding(12.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
        }
        if (previewOnly) {
            Surface(
                color = Color.Transparent,
                modifier = modifier.matchParentSize()
            ) {}
        }
    }
}

private fun Any?.isSingle(): Boolean = this is Number || this is Unit