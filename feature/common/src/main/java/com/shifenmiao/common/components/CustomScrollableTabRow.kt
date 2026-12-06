/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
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

package com.shifenmiao.common.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.wanbaohe.base.ui.tab.TabPosition
import com.wanbaohe.base.ui.tab.ScrollableTabRow
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.widget.glass.glassSelectedChrome
import com.wanbaohe.core.ui.widget.glass.glassThin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.ceil
import kotlin.math.floor

@Composable
fun <T> GenericScrollableTabRow(
    pagerState: PagerState,
    items: List<T>,
    coroutineScope: CoroutineScope,
    indicatorHeight: Dp = 40.dp,
    trailingContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    edgePadding: Dp = AppTheme.dimens.pageHorizontal,
    indicatorShape: Shape,
    iconSpacing: Dp = 4.dp,
    iconSize: Dp = 16.dp,
    getTitle: @Composable (T) -> String?,
    getIcon: @Composable (T) -> ImageVector? = { null },
    /** 再次点击已选中的 tab 时回调；为 null 时保持原来的 scrollToPage 行为。 */
    onReselectCurrentTab: (() -> Unit)? = null,
    /** 选中项文字后追加的图标；返回 null 表示该 tab 不展示。点击区域仍是整个 tab。 */
    getSelectedTrailingIcon: (T) -> ImageVector? = { null },
    selectedTrailingIconContentDescription: String? = null,
    /** 尾部图标的强调度：收起时调低、展开时给满，用来表达二级筛选的开合状态。 */
    selectedTrailingIconTintAlpha: Float = 1f,
) {
    val lastIndex = (items.size - 1).coerceAtLeast(0)
    val currentPage = pagerState.currentPage.coerceIn(0, lastIndex)
    val scrollPosition by remember(pagerState, lastIndex) {
        derivedStateOf {
            (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                .coerceIn(0f, lastIndex.toFloat())
        }
    }
    val isPagerScrolling by remember(pagerState) {
        derivedStateOf { pagerState.isScrollInProgress }
    }

    val horizontalPadding = 16.dp
    val verticalPadding = 2.dp
    val tabSpacing = 8.dp

    val unselectedBg = MaterialTheme.colorScheme.surfaceContainerLow
    val selectedBg = MaterialTheme.colorScheme.primaryContainer
    val selectedTextColor = TonalCardPaletteDefaults.tonedContent(selectedBg)
    val unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    ScrollableTabRow(
        modifier = modifier.padding(top = 0.dp, bottom = 8.dp),
        edgePadding = edgePadding,
        selectedTabIndex = currentPage,
        containerColor = Color.Transparent,
        divider = {},
        indicator = { tabPositions ->
            val highlightBounds = tabPositions.calculateHighlightBounds(
                scrollPosition = scrollPosition,
                tabSpacing = tabSpacing,
            )

            if (highlightBounds != null) {
                val animatedLeft by animateDpAsState(
                    targetValue = highlightBounds.left,
                    animationSpec = if (isPagerScrolling) {
                        snap()
                    } else {
                        spring(
                            dampingRatio = 0.78f,
                            stiffness = 650f,
                        )
                    },
                    label = "tabIndicatorLeft",
                )
                val animatedWidth by animateDpAsState(
                    targetValue = highlightBounds.width,
                    animationSpec = if (isPagerScrolling) {
                        snap()
                    } else {
                        spring(
                            dampingRatio = 0.82f,
                            stiffness = 700f,
                        )
                    },
                    label = "tabIndicatorWidth",
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(x = animatedLeft.roundToPx(), y = 0) }
                            .width(animatedWidth)
                            .height(indicatorHeight)
                            .glassSelectedChrome(
                                shape = indicatorShape,
                                color = selectedBg,
                            )
                            .clip(indicatorShape),
                    )
                }
            }
        },
        trailingContent = trailingContent,
    ) {
        items.forEachIndexed { index, item ->
            val isSelected = currentPage == index
            val selectionFraction = tabSelectionFraction(
                index = index,
                scrollPosition = scrollPosition,
            )
            val textColor = lerpColor(
                start = unselectedTextColor,
                stop = selectedTextColor,
                fraction = selectionFraction,
            )
            val iconProgress = selectedContentFraction(selectionFraction)
            val iconSlotWidth = lerp(0.dp, iconSize, iconProgress)
            val iconSpacerWidth = lerp(0.dp, iconSpacing, iconProgress)

            val interactionSource = remember { MutableInteractionSource() }
            val icon = getIcon(item)
            val trailingIcon = getSelectedTrailingIcon(item)
            // 尾部图标槽位会让选中项右侧显得空：随选中程度收窄右内边距、把图标拉近文字，
            // 让胶囊左右的视觉重量平衡，而不是给纯文字的等距 padding 再加一段图标宽。
            val trailingEndInset = if (trailingIcon != null) {
                lerp(0.dp, 4.dp, iconProgress)
            } else {
                0.dp
            }
            val trailingIconSpacerWidth = lerp(0.dp, 4.dp, iconProgress)

            Box(
                modifier = Modifier
                    .height(indicatorHeight)
                    .padding(start = if (index == 0) 0.dp else tabSpacing, end = tabSpacing)
                    .then(
                        // 选中时底色由背后的指示器提供，标签自己不再铺一层，字才能留在玻璃上面。
                        if (selectionFraction < 0.5f) {
                            Modifier.glassThin(shape = indicatorShape, color = unselectedBg)
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                    ) {
                        if (isSelected && onReselectCurrentTab != null) {
                            // 已选中项再点一次不切页，交给调用方做展开/收起二级筛选。
                            onReselectCurrentTab()
                        } else {
                            coroutineScope.launch {
                                if (index < items.size) {
                                    pagerState.animateScrollToPage(index)
                                }
                            }
                        }
                    }
                    .padding(
                        start = horizontalPadding,
                        end = horizontalPadding - trailingEndInset,
                        top = verticalPadding,
                        bottom = verticalPadding,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier
                                .width(iconSlotWidth)
                                .clipToBounds(),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (iconProgress > 0f) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = textColor.copy(alpha = iconProgress),
                                    modifier = Modifier.size(iconSize),
                                )
                            }
                        }
                        if (iconSpacerWidth > 0.dp) {
                            Spacer(modifier = Modifier.width(iconSpacerWidth))
                        }
                    }
                    val title = getTitle(item)
                    if (title != null) {
                        Text(
                            text = title,
                            style = if (isSelected) {
                                MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            } else {
                                MaterialTheme.typography.titleSmall
                            },
                            color = textColor,
                        )
                    }
                    if (trailingIcon != null && iconProgress > 0f) {
                        Spacer(modifier = Modifier.width(trailingIconSpacerWidth))
                        Box(
                            modifier = Modifier
                                .width(iconSlotWidth)
                                .clipToBounds(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = trailingIcon,
                                contentDescription = selectedTrailingIconContentDescription,
                                tint = textColor.copy(
                                    alpha = iconProgress * selectedTrailingIconTintAlpha,
                                ),
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class TabHighlightBounds(
    val left: Dp,
    val width: Dp,
)

private fun List<TabPosition>.calculateHighlightBounds(
    scrollPosition: Float,
    tabSpacing: Dp,
): TabHighlightBounds? {
    if (isEmpty()) return null

    val boundedPosition = scrollPosition.coerceIn(0f, lastIndex.toFloat())
    val startIndex = floor(boundedPosition).toInt().coerceIn(indices)
    val endIndex = ceil(boundedPosition).toInt().coerceIn(indices)
    val fraction = boundedPosition - startIndex

    val startBounds = this[startIndex].toHighlightBounds(index = startIndex, tabSpacing = tabSpacing)
    val endBounds = this[endIndex].toHighlightBounds(index = endIndex, tabSpacing = tabSpacing)

    return TabHighlightBounds(
        left = lerp(startBounds.left, endBounds.left, fraction),
        width = lerp(startBounds.width, endBounds.width, fraction),
    )
}

private fun TabPosition.toHighlightBounds(
    index: Int,
    tabSpacing: Dp,
): TabHighlightBounds {
    val startInset = if (index == 0) 0.dp else tabSpacing
    val adjustedWidth = width - startInset - tabSpacing

    return TabHighlightBounds(
        left = left + startInset,
        width = if (adjustedWidth > 0.dp) adjustedWidth else 0.dp,
    )
}

private fun tabSelectionFraction(
    index: Int,
    scrollPosition: Float,
): Float = (1f - (scrollPosition - index).absoluteValue.coerceIn(0f, 1f))

private fun selectedContentFraction(selectionFraction: Float): Float {
    val revealThreshold = 0.55f
    return ((selectionFraction - revealThreshold) / (1f - revealThreshold)).coerceIn(0f, 1f)
}


