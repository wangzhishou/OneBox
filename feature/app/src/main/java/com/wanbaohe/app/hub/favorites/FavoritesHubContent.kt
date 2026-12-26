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

package com.wanbaohe.app.hub.favorites

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.manager.DeleteConfirmationManager
import com.shifenmiao.common.components.CapsuleBatchSize
import com.shifenmiao.common.components.CompactItem
import com.shifenmiao.common.components.CompactItemGroup
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.online.ui.itemGridSpec
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.PushPin
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavoriteFilled
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePinEnd
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSort
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.app.hub.HubHostMode
import com.wanbaohe.base.ui.AdvancedDeleteConfirmDialog
import com.wanbaohe.base.ui.card.CardAction
import com.wanbaohe.base.ui.card.GenericTonalCard
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.com.string.TimeFormatter
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import java.util.Date
import kotlinx.coroutines.delay

/**
 * 「私人策展画廊 · Curated Vault」双宿收藏主体：
 * - 无缝嵌入首页「收藏」Tab 与个人中心独立 [FavoritesScreen]；
 * - 响应全局 [ItemListStyle]（多列卡片 / 图标宫格 / 紧凑胶囊）与 Pad 容器真实宽度自适应；
 * - 置顶藏品独立微光展位 + 分域流式胶囊（自动隐藏空分域）+ 3.5 秒无阻塞 Undo 撤销条。
 */
@Composable
fun FavoritesHubContent(
    component: FavoritesHubComponent,
    hostMode: HubHostMode,
    isActive: Boolean = true,
    modifier: Modifier = Modifier,
    onExploreTools: (() -> Unit)? = null,
) {
    LaunchedEffect(component, isActive) {
        if (isActive) {
            component.activate()
        }
    }

    val state by component.uiState.collectAsState()
    val listStyle = LocalSettingsState.current.itemListStyle
    val onNavigate = LocalOnNavigate.current
    val pagePad = AppTheme.dimens.pageHorizontal
    val gap = AppTheme.dimens.contentGap
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

    val showDeleteCreatedDialog = remember { mutableStateOf(false) }
    val pendingDeleteItem = remember { mutableStateOf<ItemWithCategoriesAndStats?>(null) }

    // 取消收藏撤销条 3.5 秒后柔和收起
    LaunchedEffect(state.undoNotice?.itemId) {
        if (state.undoNotice != null) {
            delay(3500L)
            component.dismissUndoNotice()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部单行流式域筛选胶囊 + 排序切换（无多余标题/横幅，直达藏品）
            if (state.isLoaded && (state.totalFavoritedCount > 0 || state.totalCreatedCount > 0 || state.selectedScope != FavoriteScope.ALL)) {
                FavoriteScopeAndSortBar(
                    availableScopes = state.availableScopes,
                    selectedScope = state.selectedScope,
                    scopeCounts = state.scopeCounts,
                    sortOrder = state.sortOrder,
                    onSelectScope = component::selectScope,
                    onToggleSort = component::toggleSortOrder,
                    modifier = Modifier.padding(
                        top = if (hostMode == HubHostMode.HOME_TAB) 6.dp else 8.dp,
                        bottom = 6.dp,
                    ),
                )
            }

            if (!state.isLoaded) {
                FavoritesLoadingSkeleton(
                    style = listStyle,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else if (state.isEmptyInCurrentScope) {
                FavoritesEmptyGallery(
                    isSearching = state.searchQuery.isNotBlank(),
                    isCreatedScope = state.selectedScope == FavoriteScope.CREATED,
                    onExplore = onExploreTools,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = pagePad),
                )
            } else {
                val isCapsule = listStyle == ItemListStyle.Capsule
                val pinnedBatches = remember(state.pinnedItems, isCapsule) {
                    if (isCapsule) state.pinnedItems.chunked(CapsuleBatchSize) else emptyList()
                }
                val regularBatches = remember(state.regularItems, isCapsule) {
                    if (isCapsule) state.regularItems.chunked(CapsuleBatchSize) else emptyList()
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val gridSpec = itemGridSpec(listStyle, maxWidth)
                    val columns = gridSpec.columnCount
                    val motion = MaterialTheme.motionScheme

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        cacheWindow = cacheWindow,
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalArrangement = Arrangement.spacedBy(gap),
                        contentPadding = PaddingValues(
                            start = pagePad,
                            end = pagePad,
                            top = 4.dp,
                            bottom = 28.dp,
                        ),
                    ) {
                        // ── 1. 置顶藏品微光展位 ──
                        if (state.pinnedItems.isNotEmpty()) {
                            item(
                                key = "fav_section_pinned",
                                contentType = "section_header",
                                span = { GridItemSpan(maxLineSpan) },
                            ) {
                                OneBoxSectionHeader(
                                    title = stringResource(CoreR.string.hub_favorites_pinned_section),
                                    modifier = Modifier.padding(vertical = 2.dp),
                                )
                            }
                            if (isCapsule) {
                                itemsIndexed(
                                    items = pinnedBatches,
                                    key = { idx, batch -> "fav_pinned_capsule_${batch.first().item.id}_$idx" },
                                    contentType = { _, _ -> "capsule_batch" },
                                    span = { _, _ -> GridItemSpan(maxLineSpan) },
                                ) { _, batch ->
                                    CompactItemGroup(batch.size) { offset, cell ->
                                        val entry = batch[offset]
                                        key(entry.item.id) {
                                            FavoriteCompactTile(
                                                entry = entry,
                                                isCreatedScope = state.selectedScope == FavoriteScope.CREATED,
                                                modifier = cell,
                                                onClick = { component.handleItemClick(entry, onNavigate) },
                                                onTogglePin = { component.togglePinned(entry.item.id) },
                                                onUnfavorite = { component.unfavoriteWithUndo(entry) },
                                                onDeleteCreated = {
                                                    pendingDeleteItem.value = entry
                                                    showDeleteCreatedDialog.value = true
                                                },
                                            )
                                        }
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = state.pinnedItems,
                                    key = { _, entry -> "fav_pinned_${entry.item.id}" },
                                    contentType = { _, _ -> listStyle },
                                ) { index, entry ->
                                    FavoriteCatalogTile(
                                        entry = entry,
                                        index = index,
                                        style = listStyle,
                                        isCreatedScope = state.selectedScope == FavoriteScope.CREATED,
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = motion.fastEffectsSpec(),
                                            placementSpec = motion.defaultSpatialSpec(),
                                            fadeOutSpec = motion.fastEffectsSpec(),
                                        ),
                                        onClick = { component.handleItemClick(entry, onNavigate) },
                                        onTogglePin = { component.togglePinned(entry.item.id) },
                                        onUnfavorite = { component.unfavoriteWithUndo(entry) },
                                        onDeleteCreated = {
                                            pendingDeleteItem.value = entry
                                            showDeleteCreatedDialog.value = true
                                        },
                                    )
                                }
                            }
                        }

                        // ── 2. 全部 / 分域收藏展品 ──
                        if (state.regularItems.isNotEmpty()) {
                            if (state.pinnedItems.isNotEmpty()) {
                                item(
                                    key = "fav_section_all",
                                    contentType = "section_header",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    OneBoxSectionHeader(
                                        title = stringResource(
                                            if (state.selectedScope == FavoriteScope.CREATED) {
                                                CoreR.string.hub_favorites_scope_created
                                            } else {
                                                CoreR.string.hub_favorites_collection_section
                                            }
                                        ),
                                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                                    )
                                }
                            }
                            if (isCapsule) {
                                itemsIndexed(
                                    items = regularBatches,
                                    key = { idx, batch -> "fav_reg_capsule_${batch.first().item.id}_$idx" },
                                    contentType = { _, _ -> "capsule_batch" },
                                    span = { _, _ -> GridItemSpan(maxLineSpan) },
                                ) { _, batch ->
                                    CompactItemGroup(batch.size) { offset, cell ->
                                        val entry = batch[offset]
                                        key(entry.item.id) {
                                            FavoriteCompactTile(
                                                entry = entry,
                                                isCreatedScope = state.selectedScope == FavoriteScope.CREATED,
                                                modifier = cell,
                                                onClick = { component.handleItemClick(entry, onNavigate) },
                                                onTogglePin = { component.togglePinned(entry.item.id) },
                                                onUnfavorite = { component.unfavoriteWithUndo(entry) },
                                                onDeleteCreated = {
                                                    pendingDeleteItem.value = entry
                                                    showDeleteCreatedDialog.value = true
                                                },
                                            )
                                        }
                                    }
                                }
                            } else {
                                val indexOffset = state.pinnedItems.size
                                itemsIndexed(
                                    items = state.regularItems,
                                    key = { _, entry -> "fav_item_${entry.item.id}" },
                                    contentType = { _, _ -> listStyle },
                                ) { index, entry ->
                                    FavoriteCatalogTile(
                                        entry = entry,
                                        index = indexOffset + index,
                                        style = listStyle,
                                        isCreatedScope = state.selectedScope == FavoriteScope.CREATED,
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = motion.fastEffectsSpec(),
                                            placementSpec = motion.defaultSpatialSpec(),
                                            fadeOutSpec = motion.fastEffectsSpec(),
                                        ),
                                        onClick = { component.handleItemClick(entry, onNavigate) },
                                        onTogglePin = { component.togglePinned(entry.item.id) },
                                        onUnfavorite = { component.unfavoriteWithUndo(entry) },
                                        onDeleteCreated = {
                                            pendingDeleteItem.value = entry
                                            showDeleteCreatedDialog.value = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 取消收藏撤销玻璃浮条（防误点，无弹窗打断）
        AnimatedVisibility(
            visible = state.undoNotice != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = pagePad, vertical = 14.dp),
        ) {
            val notice = state.undoNotice
            if (notice != null) {
                GlassSurface(
                    shape = ThemeCorners(22.dp),
                    style = GlassStyle.Dense,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(CoreR.string.hub_favorites_removed_toast, notice.title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        GlassTonalButton(onClick = component::undoUnfavorite) {
                            Icon(
                                imageVector = Icons.Outlined.LineUndo,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(CoreR.string.hub_action_undo))
                        }
                    }
                }
            }
        }
    }

    if (showDeleteCreatedDialog.value) {
        AdvancedDeleteConfirmDialog(
            operationType = DeleteConfirmationManager.OperationType.FAVORITE_ITEM,
            showDialog = showDeleteCreatedDialog,
            onConfirm = {
                pendingDeleteItem.value?.let { component.deleteCreatedItem(it.item.id) }
            },
            title = stringResource(CoreR.string.ai_chat_delete_title),
            message = stringResource(
                CoreR.string.delete_item_confirm_message,
                pendingDeleteItem.value?.item?.title.orEmpty(),
            ),
        )
    }
}

@Composable
private fun FavoriteScopeAndSortBar(
    availableScopes: List<FavoriteScope>,
    selectedScope: FavoriteScope,
    scopeCounts: Map<FavoriteScope, Int>,
    sortOrder: FavoriteSortOrder,
    onSelectScope: (FavoriteScope) -> Unit,
    onToggleSort: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val pagePad = AppTheme.dimens.pageHorizontal

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = pagePad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LazyRow(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = pagePad, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(
                items = availableScopes,
                key = { it.slug },
                contentType = { "scope_chip" },
            ) { scope ->
                val selected = scope == selectedScope
                val count = scopeCounts[scope] ?: 0
                val labelText = stringResource(scope.labelRes)
                GlassSurface(
                    modifier = Modifier
                        .clip(ThemeCorners(50))
                        .clickable { onSelectScope(scope) },
                    shape = ThemeCorners(50),
                    style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                    color = if (selected) scheme.primaryContainer else scheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        if (count > 0) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (selected) {
                                    scheme.onPrimaryContainer
                                } else {
                                    scheme.onSurfaceVariant
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // 轻量化排序切换胶囊（按最近收藏 / 按常用频次）
        GlassSurface(
            modifier = Modifier
                .clip(ThemeCorners(50))
                .clickable(onClick = onToggleSort),
            shape = ThemeCorners(50),
            style = GlassStyle.Regular,
            color = scheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineSort,
                    contentDescription = stringResource(sortOrder.labelRes),
                    modifier = Modifier.size(15.dp),
                    tint = scheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(sortOrder.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FavoriteCatalogTile(
    entry: ItemWithCategoriesAndStats,
    index: Int,
    style: ItemListStyle,
    isCreatedScope: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onUnfavorite: () -> Unit,
    onDeleteCreated: () -> Unit,
) {
    if (style != ItemListStyle.Columns) {
        FavoriteCompactTile(
            entry = entry,
            isCreatedScope = isCreatedScope,
            modifier = modifier,
            onClick = onClick,
            onTogglePin = onTogglePin,
            onUnfavorite = onUnfavorite,
            onDeleteCreated = onDeleteCreated,
        )
        return
    }

    val palette = TonalCardPaletteDefaults.forIndex(index)
    val item = entry.item
    @Composable
    fun menuActions(): List<CardAction> {
        val pinLabel = stringResource(if (entry.isPinned) CoreR.string.unpin else CoreR.string.pin)
        val unfavoriteLabel = stringResource(CoreR.string.cancel_favorite)
        val deleteLabel = stringResource(CoreR.string.delete)
        val editLabel = stringResource(CoreR.string.edit)

        return remember(
            entry,
            isCreatedScope,
            pinLabel,
            unfavoriteLabel,
            deleteLabel,
            editLabel,
            onClick,
            onTogglePin,
            onUnfavorite,
            onDeleteCreated,
        ) {
            buildList {
                add(
                    CardAction(
                        icon = Icons.Outlined.PushPin,
                        contentDescription = pinLabel,
                        onClick = onTogglePin,
                    )
                )
                if (!isCreatedScope || entry.isFavorited) {
                    add(
                        CardAction(
                            icon = Icons.Outlined.LineFavoriteFilled,
                            contentDescription = unfavoriteLabel,
                            onClick = onUnfavorite,
                        )
                    )
                }
                if (isCreatedScope && entry.userState?.canEdit == true) {
                    add(
                        CardAction(
                            icon = Icons.Outlined.Edit,
                            contentDescription = editLabel,
                            onClick = onClick,
                        )
                    )
                    add(
                        CardAction(
                            icon = Icons.Outlined.Delete,
                            contentDescription = deleteLabel,
                            onClick = onDeleteCreated,
                        )
                    )
                }
            }
        }
    }

    val badges = remember(entry.isPinned) {
        if (entry.isPinned) listOf(Icons.Outlined.LinePinEnd) else emptyList()
    }
    val categoryName = entry.categories.firstOrNull()?.name.orEmpty()
    val metaText = when {
        entry.clickCount > 0 -> pluralStringResource(CoreR.plurals.favorite_usage_count, entry.clickCount, entry.clickCount)
        entry.clickTime.time > 0L -> TimeFormatter.formatRelativeTime(entry.clickTime)
        item.updatedAt > 0L -> TimeFormatter.formatRelativeTime(Date(item.updatedAt))
        else -> ""
    }

    GenericTonalCard(
        id = item.id,
        title = item.title,
        description = item.description,
        iconName = item.iconName?.ifBlank { item.title } ?: item.title,
        maxTitleLines = 2,
        modifier = modifier,
        palette = palette,
        actions = { menuActions() },
        statusBadges = badges,
        onClick = onClick,
        stateBar = { _, _ ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = categoryName.ifEmpty { metaText },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.supportingContentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (categoryName.isNotEmpty() && metaText.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.supportingContentColor,
                        maxLines = 1,
                    )
                }
            }
        },
    )
}

@Composable
private fun FavoriteCompactTile(
    entry: ItemWithCategoriesAndStats,
    isCreatedScope: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onUnfavorite: () -> Unit,
    onDeleteCreated: () -> Unit,
) {
    CompactItem(
        item = entry,
        modifier = modifier,
        menu = { dismiss ->
            DropdownMenuItem(
                text = { Text(stringResource(if (entry.isPinned) CoreR.string.unpin else CoreR.string.pin)) },
                leadingIcon = { Icon(Icons.Outlined.PushPin, contentDescription = null) },
                onClick = {
                    dismiss()
                    onTogglePin()
                },
            )
            if (!isCreatedScope || entry.isFavorited) {
                DropdownMenuItem(
                    text = { Text(stringResource(CoreR.string.cancel_favorite)) },
                    leadingIcon = { Icon(Icons.Outlined.LineFavoriteFilled, contentDescription = null) },
                    onClick = {
                        dismiss()
                        onUnfavorite()
                    },
                )
            }
            if (isCreatedScope && entry.userState?.canEdit == true) {
                DropdownMenuItem(
                    text = { Text(stringResource(CoreR.string.delete)) },
                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                    onClick = {
                        dismiss()
                        onDeleteCreated()
                    },
                )
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun FavoritesEmptyGallery(
    isSearching: Boolean,
    isCreatedScope: Boolean,
    onExplore: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 双层同心通透玻璃光晕（零位图，纯材质层级表达高级空态）
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .glassBackground(
                        style = GlassStyle.Thin,
                        shape = CircleShape,
                        color = scheme.primaryContainer,
                        borderWidth = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .glassBackground(
                            style = GlassStyle.Medium,
                            shape = CircleShape,
                            color = scheme.primaryContainer,
                            borderWidth = 0.dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineFavorite,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = scheme.onPrimaryContainer,
                    )
                }
            }

            Text(
                text = stringResource(
                    when {
                        isSearching -> CoreR.string.hub_favorites_empty_search
                        isCreatedScope -> CoreR.string.hub_favorites_empty_created
                        else -> CoreR.string.hub_favorites_empty_title
                    }
                ),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Text(
                text = stringResource(
                    when {
                        isSearching -> CoreR.string.hub_favorites_empty_search_sub
                        isCreatedScope -> CoreR.string.hub_favorites_empty_created_sub
                        else -> CoreR.string.hub_favorites_empty_subtitle
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (!isSearching && onExplore != null) {
                Spacer(modifier = Modifier.height(4.dp))
                GlassTonalButton(onClick = onExplore) {
                    Text(stringResource(CoreR.string.hub_favorites_explore_action))
                }
            }
        }
    }
}

@Composable
private fun FavoritesLoadingSkeleton(
    style: ItemListStyle,
    modifier: Modifier = Modifier,
) {
    val pagePad = AppTheme.dimens.pageHorizontal
    val gap = AppTheme.dimens.contentGap
    BoxWithConstraints(modifier = modifier) {
        val columns = itemGridSpec(style, maxWidth).columnCount
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
            contentPadding = PaddingValues(horizontal = pagePad, vertical = 8.dp),
        ) {
            items(
                count = 6,
                key = { "fav_skeleton_$it" },
                contentType = { "skeleton" },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (style == ItemListStyle.Columns) 160.dp else 88.dp)
                        .glassBackground(
                            style = GlassStyle.Thin,
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            borderWidth = 0.dp,
                        ),
                )
            }
        }
    }
}
