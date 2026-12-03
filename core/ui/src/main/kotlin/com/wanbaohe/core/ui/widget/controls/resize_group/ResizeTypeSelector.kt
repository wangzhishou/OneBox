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

package com.wanbaohe.core.ui.widget.controls.resize_group

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.domain.image.model.ResizeAnchor
import com.t8rin.imagetoolbox.core.domain.image.model.ResizeType
import com.t8rin.imagetoolbox.core.domain.model.ColorPalette
import com.t8rin.imagetoolbox.core.domain.model.Position
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.BlurCircular
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlurLinear
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlace
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.wanbaohe.core.ui.utils.state.derivedValueOf
import com.wanbaohe.core.ui.widget.buttons.SupportingButton
import com.wanbaohe.core.ui.widget.color_picker.ColorSelectionRow
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButtonGroup
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.container
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.core.ui.widget.saver.ColorSaver
import com.wanbaohe.core.ui.widget.text.TitleItem
import kotlin.math.roundToInt

private enum class ResizeSubPanelMode {
    None,
    Flexible,
    CropOrFit,
}

private enum class CropFitSubTab {
    Position,
    Blur,
    Color,
}

@Composable
fun ResizeTypeSelector(
    modifier: Modifier = Modifier,
    enabled: Boolean,
    value: ResizeType,
    onValueChange: (ResizeType) -> Unit,
    showHeader: Boolean = true,
) {
    var isSheetVisible by rememberSaveable { mutableStateOf(false) }
    var canvasColor by rememberSaveable(stateSaver = ColorSaver) {
        mutableStateOf(
            when (value) {
                is ResizeType.CenterCrop -> value.canvasColor?.let(::Color) ?: Color.Transparent
                is ResizeType.Fit -> value.canvasColor?.let(::Color) ?: Color.Transparent
                else -> Color.Transparent
            }
        )
    }
    var useBlurredBgInsteadOfColor by rememberSaveable {
        mutableStateOf(
            when (value) {
                is ResizeType.CenterCrop -> value.canvasColor == null
                is ResizeType.Fit -> value.canvasColor == null
                else -> true
            }
        )
    }
    var blurRadius by rememberSaveable {
        mutableIntStateOf(
            when (value) {
                is ResizeType.CenterCrop -> value.blurRadius
                is ResizeType.Fit -> value.blurRadius
                else -> 35
            }
        )
    }
    var position by rememberSaveable {
        mutableStateOf(
            when (value) {
                is ResizeType.CenterCrop -> value.position
                is ResizeType.Fit -> value.position
                else -> Position.Center
            }
        )
    }
    var activeSubTab by rememberSaveable { mutableStateOf(CropFitSubTab.Position) }

    LaunchedEffect(value) {
        when (value) {
            is ResizeType.CenterCrop -> {
                position = value.position
                blurRadius = value.blurRadius
                useBlurredBgInsteadOfColor = value.canvasColor == null
                value.canvasColor?.let { canvasColor = Color(it) }
            }

            is ResizeType.Fit -> {
                position = value.position
                blurRadius = value.blurRadius
                useBlurredBgInsteadOfColor = value.canvasColor == null
                value.canvasColor?.let { canvasColor = Color(it) }
            }

            else -> {
                canvasColor = Color.Transparent
                useBlurredBgInsteadOfColor = true
                blurRadius = 35
                position = Position.Center
                activeSubTab = CropFitSubTab.Position
            }
        }
    }

    fun buildCropOrFit(
        isFit: Boolean,
        targetColor: Color = canvasColor,
        targetBlur: Boolean = useBlurredBgInsteadOfColor,
        targetRadius: Int = blurRadius,
        targetPosition: Position = position,
    ): ResizeType {
        val resolvedCanvasColor = targetColor.toArgb().takeIf { !targetBlur }
        return if (isFit) {
            ResizeType.Fit(
                canvasColor = resolvedCanvasColor,
                blurRadius = targetRadius,
                position = targetPosition,
            )
        } else {
            ResizeType.CenterCrop(
                canvasColor = resolvedCanvasColor,
                blurRadius = targetRadius,
                position = targetPosition,
            )
        }
    }

    val emitCropOrFitUpdate: (Color, Boolean, Int, Position) -> Unit = { c, blur, radius, pos ->
        val isFit = value is ResizeType.Fit
        onValueChange(
            buildCropOrFit(
                isFit = isFit,
                targetColor = c,
                targetBlur = blur,
                targetRadius = radius,
                targetPosition = pos,
            )
        )
    }

    val subPanelMode = when (value) {
        is ResizeType.Flexible -> ResizeSubPanelMode.Flexible
        is ResizeType.CenterCrop, is ResizeType.Fit -> ResizeSubPanelMode.CropOrFit
        ResizeType.Explicit -> ResizeSubPanelMode.None
    }

    val containerModifier = if (showHeader) {
        modifier
            .fillMaxWidth()
            .container(shape = ShapeDefaults.extraLarge)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    } else {
        modifier.fillMaxWidth()
    }

    Column(
        modifier = containerModifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showHeader) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.resize_type),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.width(8.dp))
                SupportingButton(
                    onClick = { isSheetVisible = true },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EnhancedButtonGroup(
                modifier = Modifier.weight(1f),
                enabled = enabled,
                title = {},
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
                itemCount = ResizeType.entries.size,
                selectedIndex = derivedValueOf(value) {
                    ResizeType.entries.indexOfFirst { it::class.isInstance(value) }
                },
                onIndexChange = { index ->
                    onValueChange(
                        when (index) {
                            0 -> ResizeType.Explicit
                            1 -> ResizeType.Flexible
                            2 -> buildCropOrFit(isFit = false)
                            3 -> buildCropOrFit(isFit = true)
                            else -> ResizeType.Explicit
                        }
                    )
                },
                itemContent = {
                    Text(stringResource(ResizeType.entries[it].getTitle()))
                },
            )
            if (!showHeader) {
                SupportingButton(
                    onClick = { isSheetVisible = true },
                )
            }
        }

        AnimatedContent(
            targetState = subPanelMode,
            transitionSpec = {
                (fadeIn(tween(150)) togetherWith fadeOut(tween(100))).using(
                    SizeTransform(clip = true) { _, _ ->
                        spring(stiffness = Spring.StiffnessMediumLow)
                    }
                )
            },
            contentAlignment = Alignment.TopCenter,
            label = "resizeTypeSubPanel",
            modifier = Modifier.fillMaxWidth(),
        ) { mode ->
            when (mode) {
                ResizeSubPanelMode.None -> Box(Modifier.fillMaxWidth())

                ResizeSubPanelMode.Flexible -> {
                    val currentAnchor = (value as? ResizeType.Flexible)?.resizeAnchor
                        ?: ResizeAnchor.Default
                    FlexibleAnchorHorizontalStrip(
                        selectedAnchor = currentAnchor,
                        onSelect = { anchor ->
                            onValueChange(ResizeType.Flexible(anchor))
                        },
                    )
                }

                ResizeSubPanelMode.CropOrFit -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CropFitSubTabStrip(
                            activeSubTab = activeSubTab,
                            useBlurredBackground = useBlurredBgInsteadOfColor,
                            onSelectTab = { tab ->
                                activeSubTab = tab
                                when (tab) {
                                    CropFitSubTab.Blur -> {
                                        if (!useBlurredBgInsteadOfColor) {
                                            useBlurredBgInsteadOfColor = true
                                            emitCropOrFitUpdate(canvasColor, true, blurRadius, position)
                                        }
                                    }

                                    CropFitSubTab.Color -> {
                                        if (useBlurredBgInsteadOfColor) {
                                            useBlurredBgInsteadOfColor = false
                                            emitCropOrFitUpdate(canvasColor, false, blurRadius, position)
                                        }
                                    }

                                    CropFitSubTab.Position -> Unit
                                }
                            },
                        )

                        AnimatedContent(
                            targetState = activeSubTab,
                            transitionSpec = {
                                (fadeIn(tween(140)) togetherWith fadeOut(tween(90))).using(
                                    SizeTransform(clip = true) { _, _ ->
                                        spring(stiffness = Spring.StiffnessMediumLow)
                                    }
                                )
                            },
                            contentAlignment = Alignment.CenterStart,
                            label = "cropFitSubTabContent",
                            modifier = Modifier.fillMaxWidth(),
                        ) { tab ->
                            when (tab) {
                                CropFitSubTab.Position -> {
                                    PositionHorizontalStrip(
                                        value = position,
                                        onValueChange = { updated ->
                                            position = updated
                                            emitCropOrFitUpdate(
                                                canvasColor,
                                                useBlurredBgInsteadOfColor,
                                                blurRadius,
                                                updated,
                                            )
                                        },
                                    )
                                }

                                CropFitSubTab.Blur -> {
                                    CompactBlurRadiusRow(
                                        value = blurRadius,
                                        onValueChange = { updated ->
                                            blurRadius = updated
                                            useBlurredBgInsteadOfColor = true
                                            emitCropOrFitUpdate(canvasColor, true, updated, position)
                                        },
                                    )
                                }

                                CropFitSubTab.Color -> {
                                    ColorSelectionRow(
                                        defaultColors = defaultCanvasColors,
                                        allowAlpha = true,
                                        allowScroll = true,
                                        value = canvasColor,
                                        onValueChange = { updated ->
                                            canvasColor = updated
                                            useBlurredBgInsteadOfColor = false
                                            emitCropOrFitUpdate(updated, false, blurRadius, position)
                                        },
                                        contentPadding = PaddingValues(horizontal = 2.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    EnhancedModalBottomSheet(
        sheetContent = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ResizeType.entries.forEachIndexed { index, item ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .container(
                                shape = ShapeDefaults.byIndex(
                                    index = index,
                                    size = ResizeType.entries.size,
                                ),
                                resultPadding = 0.dp,
                            )
                    ) {
                        TitleItem(text = stringResource(item.getTitle()))
                        Text(
                            text = stringResource(item.getSubtitle()),
                            modifier = Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 16.dp,
                            ),
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
        },
        visible = isSheetVisible,
        onDismiss = { isSheetVisible = it },
        title = stringResource(R.string.resize_type),
    )
}

@Composable
private fun FlexibleAnchorHorizontalStrip(
    selectedAnchor: ResizeAnchor,
    onSelect: (ResizeAnchor) -> Unit,
) {
    val entries = remember { ResizeAnchor.entries }
    val scrollState = rememberScrollState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fadingEdges(scrollState)
            .horizontalScroll(scrollState),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlexBox(
            modifier = Modifier.padding(horizontal = 2.dp),
            config = {
                columnGap(6.dp)
            },
        ) {
            val selectedColor = MaterialTheme.colorScheme.secondaryContainer
            val selectedContentColor = tintedGlassContentColor(selectedColor)
            entries.forEach { anchor ->
                EnhancedChip(
                    selected = anchor == selectedAnchor,
                    onClick = { onSelect(anchor) },
                    selectedColor = selectedColor,
                    selectedContentColor = selectedContentColor,
                    unselectedColor = MaterialTheme.colorScheme.surfaceContainer,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    defaultMinSize = 34.dp,
                    modifier = Modifier.height(34.dp),
                ) {
                    Text(
                        text = anchor.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CropFitSubTabStrip(
    activeSubTab: CropFitSubTab,
    useBlurredBackground: Boolean,
    onSelectTab: (CropFitSubTab) -> Unit,
) {
    val scrollState = rememberScrollState()
    val positionLabel = stringResource(R.string.position)
    val blurLabel = stringResource(R.string.blur)
    val colorLabel = stringResource(R.string.color)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fadingEdges(scrollState)
            .horizontalScroll(scrollState),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlexBox(
            modifier = Modifier.padding(horizontal = 2.dp),
            config = {
                columnGap(6.dp)
            },
        ) {
            SubTabChip(
                label = positionLabel,
                icon = CoreIcons.Outlined.LinePlace,
                isActiveTab = activeSubTab == CropFitSubTab.Position,
                isActiveModeHint = false,
                onClick = { onSelectTab(CropFitSubTab.Position) },
            )
            SubTabChip(
                label = blurLabel,
                icon = CoreIcons.Outlined.LineBlurLinear,
                isActiveTab = activeSubTab == CropFitSubTab.Blur,
                isActiveModeHint = useBlurredBackground,
                onClick = { onSelectTab(CropFitSubTab.Blur) },
            )
            SubTabChip(
                label = colorLabel,
                icon = CoreIcons.Outlined.LineTheme,
                isActiveTab = activeSubTab == CropFitSubTab.Color,
                isActiveModeHint = !useBlurredBackground,
                onClick = { onSelectTab(CropFitSubTab.Color) },
            )
        }
    }
}

@Composable
private fun SubTabChip(
    label: String,
    icon: ImageVector,
    isActiveTab: Boolean,
    isActiveModeHint: Boolean,
    onClick: () -> Unit,
) {
    val highlighted = isActiveTab || isActiveModeHint
    val selectedColor = if (isActiveTab) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val selectedContentColor = tintedGlassContentColor(selectedColor)

    EnhancedChip(
        selected = highlighted,
        onClick = onClick,
        selectedColor = selectedColor,
        selectedContentColor = selectedContentColor,
        unselectedColor = MaterialTheme.colorScheme.surfaceContainer,
        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        defaultMinSize = 34.dp,
        modifier = Modifier.height(34.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isActiveTab) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PositionHorizontalStrip(
    value: Position,
    onValueChange: (Position) -> Unit,
) {
    val entries = remember { Position.entries }
    val initialIndex = remember(entries) {
        entries.indexOf(value).takeIf { it >= 0 } ?: 0
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    var ready by remember { mutableStateOf(false) }

    LaunchedEffect(value) {
        if (!ready) {
            ready = true
            return@LaunchedEffect
        }
        val targetIndex = entries.indexOf(value)
        if (targetIndex >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == targetIndex }) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    val selectedColor = MaterialTheme.colorScheme.tertiaryContainer
    val selectedContentColor = tintedGlassContentColor(selectedColor)

    LazyRow(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .fadingEdges(listState),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(
            items = entries,
            key = { it.name },
            contentType = { "position_chip" },
        ) { item ->
            EnhancedChip(
                selected = item == value,
                onClick = { onValueChange(item) },
                selectedColor = selectedColor,
                selectedContentColor = selectedContentColor,
                unselectedColor = MaterialTheme.colorScheme.surfaceContainer,
                unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                defaultMinSize = 36.dp,
                modifier = Modifier.height(36.dp),
            ) {
                Text(
                    text = item.translatedName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (item == value) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CompactBlurRadiusRow(
    value: Int,
    onValueChange: (Int) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 5f..100f,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = CoreIcons.Rounded.BlurCircular,
            contentDescription = stringResource(R.string.blur_radius),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        EnhancedSlider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 28.dp),
        )
    }
}

private val defaultCanvasColors: List<Color> by lazy {
    ColorPalette.DEFAULT_COLORS.map(::Color)
}

private val Position.translatedName: String
    @Composable
    get() = when (this) {
        Position.Center -> stringResource(id = R.string.center)
        Position.TopLeft -> stringResource(id = R.string.top_left)
        Position.TopRight -> stringResource(id = R.string.top_right)
        Position.BottomLeft -> stringResource(id = R.string.bottom_left)
        Position.BottomRight -> stringResource(id = R.string.bottom_right)
        Position.TopCenter -> stringResource(id = R.string.top_center)
        Position.CenterRight -> stringResource(id = R.string.center_right)
        Position.BottomCenter -> stringResource(id = R.string.bottom_center)
        Position.CenterLeft -> stringResource(id = R.string.center_left)
    }

private val ResizeAnchor.title: String
    @Composable
    get() = when (this) {
        ResizeAnchor.Min -> stringResource(R.string.min)
        ResizeAnchor.Max -> stringResource(R.string.max)
        ResizeAnchor.Width -> stringResource(R.string.width, "")
        ResizeAnchor.Height -> stringResource(R.string.height, "")
        ResizeAnchor.Default -> stringResource(R.string.basic, "")
    }

private fun ResizeType.getTitle(): Int = when (this) {
    is ResizeType.CenterCrop -> R.string.crop
    is ResizeType.Explicit -> R.string.explicit
    is ResizeType.Flexible -> R.string.flexible
    is ResizeType.Fit -> R.string.fit
}

private fun ResizeType.getSubtitle(): Int = when (this) {
    is ResizeType.CenterCrop -> R.string.crop_description
    is ResizeType.Explicit -> R.string.explicit_description
    is ResizeType.Flexible -> R.string.flexible_description
    is ResizeType.Fit -> R.string.fit_description
}
