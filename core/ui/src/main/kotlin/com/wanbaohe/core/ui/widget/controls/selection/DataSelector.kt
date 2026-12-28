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

package com.wanbaohe.core.ui.widget.controls.selection

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignContent
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyHorizontalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.container
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.core.ui.widget.modifier.scaleOnTap
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.text.TitleItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun <T : Any> DataSelector(
    value: T,
    onValueChange: (T) -> Unit,
    entries: List<T>,
    title: String?,
    titleIcon: ImageVector?,
    itemContentText: @Composable (T) -> String,
    itemContentIcon: ((T, Boolean) -> ImageVector?)? = null,
    itemEqualityDelegate: (T, T) -> Boolean = { t, o -> t == o },
    spanCount: Int = 3,
    modifier: Modifier = Modifier,
    badgeContent: (@Composable RowScope.() -> Unit)? = null,
    shape: Shape = ShapeDefaults.large,
    containerColor: Color = Color.Unspecified,
    selectedItemColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    initialExpanded: Boolean = false,
    canExpand: Boolean = true,
    // 换行铺开（底层使用 FlexBox）；收起时单行横向滚动并将已选项置顶。
    wrapItems: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(8.dp),
    behaveAsContainer: Boolean = true,
    titlePadding: PaddingValues = PaddingValues(
        top = 12.dp,
        start = 12.dp,
        bottom = 8.dp
    ),
    itemLeadingContent: (@Composable (T, Boolean) -> Unit)? = null,
) {
    val realSpanCount = spanCount.coerceAtLeast(1)

    Column(
        modifier = modifier.then(
            if (behaveAsContainer) {
                Modifier.container(
                    shape = shape,
                    color = containerColor
                )
            } else Modifier
        )
    ) {
        var expanded by rememberSaveable(initialExpanded, realSpanCount, canExpand) {
            mutableStateOf(
                if (canExpand) initialExpanded && realSpanCount > 1 else true
            )
        }

        val showExpand = realSpanCount > 1 && canExpand
        val showTitle = badgeContent != null || title != null

        if (showExpand || showTitle) {
            Row {
                if (showTitle) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        title?.let {
                            TitleItem(
                                text = title,
                                icon = titleIcon,
                                modifier = Modifier
                                    .padding(
                                        top = titlePadding.calculateTopPadding(),
                                        start = titlePadding.calculateStartPadding(
                                            LocalLayoutDirection.current
                                        ),
                                        bottom = titlePadding.calculateBottomPadding()
                                    )
                                    .weight(1f, false)
                            )
                        }
                        badgeContent?.let {
                            val scope = rememberCoroutineScope()
                            val showConfetti: () -> Unit = {
                                scope.launch {
                                    AppToastHost.showConfetti()
                                }
                            }
                            Badge(
                                content = badgeContent,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .padding(bottom = titlePadding.calculateBottomPadding() + 4.dp)
                                    .scaleOnTap {
                                        showConfetti()
                                    }
                            )
                        }
                    }
                }

                if (showExpand) {
                    val rotation by animateFloatAsState(if (expanded) 180f else 0f)

                    EnhancedIconButton(
                        containerColor = Color.Transparent,
                        onClick = { expanded = !expanded }
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
                            contentDescription = stringResource(com.shifenmiao.core.R.string.expand),
                            modifier = Modifier.size(OneBoxDesignSystem.chevronSize).rotate(rotation)
                        )
                    }
                }
            }
        }

        if (wrapItems) {
            val isCollapsed = canExpand && !expanded
            val scrollState = rememberScrollState()
            val shownEntries = if (isCollapsed) {
                entries.pinSelectedFirst(value, itemEqualityDelegate)
            } else {
                entries
            }
            FlexBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isCollapsed) {
                            Modifier
                                .fadingEdges(scrollableState = scrollState, isVertical = false)
                                .horizontalScroll(scrollState)
                        } else Modifier
                    )
                    .padding(contentPadding)
                    .animateContentSize(),
                config = {
                    wrap(if (isCollapsed) FlexWrap.NoWrap else FlexWrap.Wrap)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                shownEntries.forEach { item ->
                    ChipItem(
                        item = item,
                        value = value,
                        onValueChange = onValueChange,
                        itemContentText = itemContentText,
                        itemContentIcon = itemContentIcon,
                        itemLeadingContent = itemLeadingContent,
                        itemEqualityDelegate = itemEqualityDelegate,
                        selectedItemColor = selectedItemColor
                    )
                }
            }
        } else if (canExpand) {
            val state = rememberLazyStaggeredGridState()

            LaunchedEffect(value, entries) {
                delay(300.milliseconds)
                val targetIndex = entries.indexOf(value).takeIf { it >= 0 } ?: 0
                if (state.layoutInfo.visibleItemsInfo.all { it.index != targetIndex }) {
                    state.scrollToItem(targetIndex)
                }
            }

            LazyHorizontalStaggeredGrid(
                verticalArrangement = Arrangement.spacedBy(
                    space = 8.dp,
                    alignment = Alignment.CenterVertically
                ),
                state = state,
                horizontalItemSpacing = 8.dp,
                rows = StaggeredGridCells.Adaptive(30.dp),
                modifier = Modifier
                    .heightIn(
                        max = animateDpAsState(
                            if (expanded) {
                                52.dp * realSpanCount - 8.dp * (realSpanCount - 1)
                            } else 52.dp
                        ).value
                    )
                    .fadingEdges(
                        scrollableState = state,
                        isVertical = false,
                        spanCount = realSpanCount
                    ),
                contentPadding = contentPadding
            ) {
                items(entries) { item ->
                    ChipItem(
                        item = item,
                        value = value,
                        onValueChange = onValueChange,
                        itemContentText = itemContentText,
                        itemContentIcon = itemContentIcon,
                        itemLeadingContent = itemLeadingContent,
                        itemEqualityDelegate = itemEqualityDelegate,
                        selectedItemColor = selectedItemColor
                    )
                }
            }
        } else {
            FlexBox(
                modifier = Modifier.padding(contentPadding),
                config = {
                    wrap(FlexWrap.Wrap)
                    rowGap(8.dp)
                    alignContent(FlexAlignContent.Center)
                    columnGap(8.dp)
                },
            ) {
                entries.forEach { item ->
                    ChipItem(
                        item = item,
                        value = value,
                        onValueChange = onValueChange,
                        itemContentText = itemContentText,
                        itemContentIcon = itemContentIcon,
                        itemLeadingContent = itemLeadingContent,
                        itemEqualityDelegate = itemEqualityDelegate,
                        selectedItemColor = selectedItemColor
                    )
                }
            }
        }
    }
}

private fun <T> List<T>.pinSelectedFirst(
    value: T,
    equals: (T, T) -> Boolean,
): List<T> {
    val index = indexOfFirst { equals(value, it) }
    if (index <= 0) return this
    return buildList(size) {
        add(this@pinSelectedFirst[index])
        for (i in indices) {
            if (i != index) add(this@pinSelectedFirst[i])
        }
    }
}

@Composable
private fun <T> ChipItem(
    item: T,
    value: T,
    onValueChange: (T) -> Unit,
    itemContentText: @Composable (T) -> String,
    itemContentIcon: ((T, Boolean) -> ImageVector?)?,
    itemLeadingContent: (@Composable (T, Boolean) -> Unit)?,
    itemEqualityDelegate: (T, T) -> Boolean,
    selectedItemColor: Color,
) {
    val selected by remember(item, value) {
        derivedStateOf {
            itemEqualityDelegate(value, item)
        }
    }
    EnhancedChip(
        selected = selected,
        onClick = {
            onValueChange(item)
        },
        selectedColor = selectedItemColor,
        contentPadding = PaddingValues(
            horizontal = 12.dp,
            vertical = 8.dp
        ),
        modifier = if (itemLeadingContent == null) Modifier.height(36.dp) else Modifier.heightIn(min = 36.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (itemLeadingContent != null) {
                itemLeadingContent(item, selected)
            } else AnimatedContent(
                targetState = itemContentIcon?.invoke(item, selected),
                contentKey = { it == null }
            ) { icon ->
                icon?.let {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp)
                    )
                }
            }
            Text(
                text = itemContentText(item)
            )
        }
    }
}
