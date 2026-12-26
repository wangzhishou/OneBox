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
 */

package com.wanbaohe.online.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.PushPin
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavoriteFilled
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMessage
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.shifenmiao.online.component.ItemListComponent
import com.shifenmiao.online.ui.primaryCategoryOrder
import com.shifenmiao.online.ui.rememberItemCardActions
import com.wanbaohe.base.ui.card.CardDropdownMenu
import com.wanbaohe.base.ui.card.TonalCardIcon
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.base.ui.icon.BuildCustomIcon
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

/**
 * 首页「最近常用星轨条（QuickResumeRibbon）」：
 * 轻巧横排胶囊，直接复用用户最近点击记录，一触直达高频工具/智能体，无记录时自动隐藏零占位。
 */
@Composable
internal fun HomeQuickResumeRibbon(
    items: List<ItemWithCategoriesAndStats>,
    onItemClick: (ItemWithCategoriesAndStats) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    // 单行极简星轨条：将「最近」微标内联至首项，省去纵向双行占位，与顶部 Tab 形成紧致视觉韵律。
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 4.dp),
    ) {
        item(key = "home_recent_label", contentType = "home_recent_label") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(start = 2.dp, end = 2.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                )
                Text(
                    text = stringResource(CoreR.string.home_recent_ribbon_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.74f),
                    maxLines = 1,
                )
            }
        }

        itemsIndexed(
            items = items,
            key = { _, row -> "recent_${row.item.id}" },
            contentType = { _, _ -> "home_recent_pill" },
        ) { idx, row ->
            val palette = TonalCardPaletteDefaults.forIndex(idx)
            val shape = ThemeCorners(12.dp)
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.96f else 1f,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "recent_pill_scale",
            )

            Row(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .heightIn(min = 34.dp)
                    .clip(shape)
                    .glassBackground(
                        style = GlassStyle.Regular,
                        shape = shape,
                        color = palette.containerColor,
                        borderWidth = 0.dp,
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true),
                    ) {
                        onItemClick(row)
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val iconKey = row.item.iconName?.takeIf { it.isNotEmpty() } ?: row.item.title
                BuildCustomIcon(
                    iconName = iconKey,
                    fallbackName = row.item.title,
                    modifier = Modifier.size(15.dp),
                    tint = palette.iconContentColor,
                )
                Text(
                    text = row.item.title,
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = palette.titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 置顶焦点 Bento 宽幅卡：
 * 当用户在「卡片」视图下存在置顶条目时，首枚置顶条目以整行横向聚焦卡呈现，
 * 一宽一窄打破均质双列瓷砖墙，建立杂志级视觉节奏。
 */
@Composable
internal fun PinnedSpotlightBentoCard(
    itemListComponent: ItemListComponent,
    itemWithStats: ItemWithCategoriesAndStats,
    index: Int,
    onClick: () -> Unit,
    onCategoryClick: ((Int?) -> Unit)? = null,
    onCommentClick: (() -> Unit)? = null,
    onDeleteRequest: ((itemId: Int, itemTitle: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val item = itemWithStats.item
    val palette = TonalCardPaletteDefaults.forIndex(0)
    var showMenu by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "pinned_bento_scale",
    )
    val interactiveShape = shapeByInteraction(
        shape = TonalCardPaletteDefaults.shape,
        pressedShape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
        interactionSource = interactionSource,
        enabled = true,
    )
    val lockedPreview = stringResource(CoreR.string.item_locked_preview)
    val description = if (itemWithStats.requiresAuth) lockedPreview else item.description
    // 与标准卡片完全一致的跨语言稳定主分类排序
    val primaryCategory = remember(itemWithStats.categories) {
        itemWithStats.categories.minWithOrNull(primaryCategoryOrder)
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 92.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .glassBackground(
                    style = GlassStyle.Regular,
                    shape = interactiveShape,
                    color = palette.containerColor,
                    borderWidth = 0.dp,
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true),
                    onClick = onClick,
                    onLongClick = { showMenu = true },
                )
                .padding(horizontal = AppTheme.dimens.cardContentPadding, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TonalCardIcon(
                palette = palette,
                size = 44.dp,
                iconSize = 24.dp,
            ) { iconMod, tint ->
                BuildCustomIcon(
                    iconName = item.iconName?.takeIf { it.isNotEmpty() } ?: item.title,
                    fallbackName = item.title,
                    modifier = iconMod,
                    tint = tint,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = palette.supportingContentColor,
                    )
                    if (itemWithStats.requiresAuth) {
                        Icon(
                            imageVector = Icons.Outlined.LineLock,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = palette.supportingContentColor,
                        )
                    }
                    if (itemWithStats.isFavorited) {
                        Icon(
                            imageVector = Icons.Outlined.LineFavoriteFilled,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = palette.supportingContentColor,
                        )
                    }
                    val categoryClickable = onCategoryClick != null && primaryCategory != null
                    Text(
                        text = primaryCategory?.name ?: stringResource(CoreR.string.home_catalog_pinned),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.supportingContentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (categoryClickable) {
                            Modifier
                                .clip(ThemeCorners(6.dp))
                                .clickable {
                                    onCategoryClick.invoke(primaryCategory?.id)
                                }
                        } else {
                            Modifier
                        },
                    )
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMediumEmphasized.copy(lineHeight = 20.sp),
                    color = palette.titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (description.isNotBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                        color = palette.descriptionColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(ThemeCorners(50))
                    .glassBackground(
                        style = GlassStyle.Thin,
                        shape = ThemeCorners(50),
                        color = palette.iconContainerColor,
                        borderWidth = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = palette.iconContentColor,
                )
            }
        }

        if (showMenu) {
            // 完整复用标准卡片全部操作；评论项在下方统一追加一条，onCommentClick 传 null 避免重复出现。
            val fullActions = rememberItemCardActions(
                itemListComponent = itemListComponent,
                itemWithStats = itemWithStats,
                resolvedPalette = palette,
                index = index,
                compact = true,
                commentCount = item.commentCount,
                onCommentClick = null,
                onDeleteRequest = onDeleteRequest,
            )
            CardDropdownMenu(onDismiss = { showMenu = false }) { dismiss ->
                fullActions.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.contentDescription) },
                        leadingIcon = { Icon(action.icon, contentDescription = null) },
                        onClick = {
                            dismiss()
                            action.onClick()
                        },
                    )
                }
                if (onCommentClick != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(CoreR.string.comments_title)) },
                        leadingIcon = { Icon(Icons.Outlined.LineMessage, contentDescription = null) },
                        onClick = {
                            dismiss()
                            onCommentClick()
                        },
                    )
                }
            }
        }
    }
}
