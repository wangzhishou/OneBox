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

package com.wanbaohe.app.app_screen

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.shifenmiao.base.manager.DeleteConfirmationManager
import com.shifenmiao.base.provider.LocalDataDraftHelper
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.wanbaohe.base.ui.AdvancedDeleteConfirmDialog
import com.wanbaohe.base.ui.ClearHistoryConfirmDialog
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.base.ui.icon.BuildCustomIcon
import com.shifenmiao.common.components.ClickInfoType
import com.shifenmiao.common.components.FeaturedCardLayout
import com.shifenmiao.common.components.FeaturedGrid
import com.shifenmiao.common.components.SectionTheme
import com.shifenmiao.common.components.sectionGradient
import com.shifenmiao.common.components.sectionIconColor
import com.shifenmiao.common.components.sectionIconContainerColor
import com.shifenmiao.common.components.sectionThemeForIndex
import com.shifenmiao.common.handle.LocalUrlNavigator
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.TopActions
import com.shifenmiao.core.R
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.model.activity.ActivityCategory
import com.shifenmiao.model.activity.ActivityLogEntry
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBarType
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.glassMedium
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.text.HtmlText
import com.wanbaohe.app.component.ActivityLogComponent
import com.wanbaohe.app.component.FavoriteComponent
import com.wanbaohe.app.navigation.ActivityLogNavigator
import com.wanbaohe.com.string.TimeFormatter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAgent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiDuelChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArchive
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAudioFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlog
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlessingWall
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookkeeping
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineColorTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStorage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkdownEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMovie
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOcrDocument
import com.t8rin.imagetoolbox.core.resources.icons.line.LineResizeConvert
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTeleprompter
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewList
import com.t8rin.imagetoolbox.core.resources.icons.line.LineXiangqi
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.t8rin.imagetoolbox.core.resources.icons.TaijiBagua
import com.t8rin.imagetoolbox.core.resources.icons.DeleteSweep
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.t8rin.imagetoolbox.core.resources.Icons
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


// ══════════════════════════════════════════════════════════════
//  分区 Key 前缀（用于顶部标题跟随）
// ══════════════════════════════════════════════════════════════
private const val KEY_FEATURED = "section_featured"
private const val KEY_MINE = "section_mine"
private const val KEY_FAVORITE = "section_favorite"
private const val KEY_RECENT = "section_recent"
private const val KEY_HISTORY = "section_history"

@Composable
fun FavoriteScreen(
    activityLogComponent: ActivityLogComponent,
    appComponent: AppComponent,
    favoriteComponent: FavoriteComponent
) {
    // 不用 rememberLazyListState: 它会把下标写进 saveable。
    // 操作记录回填把视口锚走之后,这个下标被存下来,下次进来就停在中部。
    val lazyListState = remember { LazyListState() }

    // 动态获取当前顶部可见的 Section 标题：避免在滚动每帧 map/toString 分配新列表
    val currentTitleRes by remember {
        derivedStateOf {
            var titleRes: Int? = null
            val visibleItems = lazyListState.layoutInfo.visibleItemsInfo
            for (i in visibleItems.indices) {
                val key = visibleItems[i].key as? String ?: continue
                val matched = when {
                    key.startsWith(KEY_RECENT) -> R.string.recent_visits
                    key.startsWith(KEY_FEATURED) -> R.string.favorite_featured_title
                    key.startsWith(KEY_MINE) -> R.string.favorite_mine_title
                    key.startsWith(KEY_FAVORITE) -> R.string.favorite
                    key.startsWith(KEY_HISTORY) -> R.string.ai_history
                    else -> null
                }
                if (matched != null) {
                    titleRes = matched
                    break
                }
            }
            titleRes ?: R.string.recent_visits
        }
    }

    BaseScreen(
        title = {
            AnimatedContent(targetState = currentTitleRes, label = "TitleAnimation") { titleRes ->
                Text(text = stringResource(id = titleRes))
            }
        },
        type = EnhancedTopAppBarType.Normal,
        onGoBack = { appComponent.onGoBack() },
        actions = {
            TopActions(appComponent)
        },
        navigationIcon = {},
        isShowDefaultActions = false,
        supportGlassEffect = true,
        showNavigationBarsPadding = false
    ) {
        ContentListSection(
            lazyListState = lazyListState,
            activityLogComponent = activityLogComponent,
            favoriteComponent = favoriteComponent
        )
    }
}

// ══════════════════════════════════════════════════════════════
//  主内容区（LazyColumn，共 5 个分区）
// ══════════════════════════════════════════════════════════════

@Composable
private fun ContentListSection(
    modifier: Modifier = Modifier,
    lazyListState: androidx.compose.foundation.lazy.LazyListState,
    activityLogComponent: ActivityLogComponent,
    favoriteComponent: FavoriteComponent
) {
    val recommended by favoriteComponent.recommendedFlow.collectAsState()
    val editableItems by favoriteComponent.editableFlow.collectAsState()
    val favoritedItems by favoriteComponent.favoritedFlow.collectAsState()
    val recentItems by favoriteComponent.recentClickedFlow.collectAsState()
    val activityLogItems = activityLogComponent.activityLogFlow.collectAsLazyPagingItems()
    val showDeleteDialog = remember { mutableStateOf(false) }
    val selectedLogEntry = remember { mutableStateOf<ActivityLogEntry?>(null) }
    val showDeleteMineDialog = remember { mutableStateOf(false) }
    val selectedMineItem = remember { mutableStateOf<ItemWithCategoriesAndStats?>(null) }
    val showClearHistoryDialog = remember { mutableStateOf(false) }
    val onNavigate = LocalOnNavigate.current
    val carouselCardLayout = FeaturedCardLayout.spacious()
    val favoritedRows = remember(favoritedItems) { favoritedItems.chunked(2) }
    val historyHeadId = if (activityLogItems.itemCount > 0) {
        activityLogItems.peek(0)?.id
    } else {
        null
    }
    val listStructure = "${recentItems.size}:${recommended.size}:${editableItems.size}:" +
        "${favoritedItems.size}:${activityLogItems.itemCount}:${historyHeadId ?: -1L}"
    val headPin = remember { DiscoverHeadPin() }
    val headFollow = remember(lazyListState) {
        DiscoverHeadFollowConnection(headPin) { lazyListState.isAtListHead() }
    }
    PinDiscoverListToHead(headPin, lazyListState, listStructure)

    LazyColumn(
        state = lazyListState,
        modifier = modifier
            .nestedScroll(headFollow)
            .padding(horizontal = AppTheme.dimens.pageHorizontal)
            .fillMaxSize(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(timelineItemGap, Alignment.Top)
    ) {
        // ── 1. 最近 Section ──
        if (recentItems.isNotEmpty()) {
            item(key = "${KEY_RECENT}_row", contentType = "featured_row") {
                FeaturedGrid(
                    items = recentItems,
                    clickInfo = ClickInfoType.TIME,
                    cardLayout = carouselCardLayout,
                    onItemClick = { item ->
                        favoriteComponent.handleItemClick(item, onNavigate)
                    }
                )
            }
            item(key = "${KEY_RECENT}_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
            }
        }

        // ── 2. 精选 Section ──
        if (recommended.isNotEmpty()) {
            item(key = KEY_FEATURED, contentType = "section_header") {
                SectionHeader(title = stringResource(R.string.favorite_featured_title))
            }
            item(key = "${KEY_FEATURED}_grid", contentType = "featured_row") {
                FeaturedGrid(
                    items = recommended,
                    clickInfo = ClickInfoType.COUNT,
                    cardLayout = carouselCardLayout,
                    onItemClick = { item ->
                        favoriteComponent.handleItemClick(item, onNavigate)
                    }
                )
            }
            item(key = "${KEY_FEATURED}_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
            }
        }

        // ── 3. 我的 Section ──
        if (editableItems.isNotEmpty()) {
            item(key = KEY_MINE, contentType = "section_header") {
                SectionHeader(title = stringResource(R.string.favorite_mine_title))
            }
            itemsIndexed(
                items = editableItems,
                key = { index, item -> "${KEY_MINE}_item_${item.item.id}_$index" },
                contentType = { _, _ -> "mine_item" }
            ) { index, item ->
                MineListItemCard(
                    itemWithCategories = item,
                    themeIndex = index,
                    onClick = {
                        favoriteComponent.handleItemClick(item, onNavigate)
                    },
                    onEdit = {
                        favoriteComponent.handleItemClick(item, onNavigate)
                    },
                    onDelete = {
                        selectedMineItem.value = item
                        showDeleteMineDialog.value = true
                    }
                )
                Spacer(modifier = Modifier.height(AppTheme.dimens.paddingSmall - timelineItemGap))
            }
            item(key = "${KEY_MINE}_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
            }
        }

        // ── 4. 收藏 Section（按行懒加载，避免大收藏列表一次性全量组合测量）──
        if (favoritedRows.isNotEmpty()) {
            item(key = KEY_FAVORITE, contentType = "section_header") {
                SectionHeader(title = stringResource(R.string.favorite))
            }
            itemsIndexed(
                items = favoritedRows,
                key = { rowIndex, row -> "${KEY_FAVORITE}_row_${row.first().item.id}_$rowIndex" },
                contentType = { _, _ -> "favorite_row" }
            ) { rowIndex, row ->
                val baseIndex = rowIndex * 2
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CompactGridItemCard(
                        item = row[0],
                        themeIndex = baseIndex,
                        modifier = Modifier.weight(1f),
                        onClick = { favoriteComponent.handleItemClick(row[0], onNavigate) }
                    )
                    if (row.size > 1) {
                        CompactGridItemCard(
                            item = row[1],
                            themeIndex = baseIndex + 1,
                            modifier = Modifier.weight(1f),
                            onClick = { favoriteComponent.handleItemClick(row[1], onNavigate) }
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
            item(key = "${KEY_FAVORITE}_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
            }
        }

        // ── 5. 历史记录 Section ──
        item(key = KEY_HISTORY, contentType = "section_header") {
            SectionHeader(
                stringResource(id = R.string.ai_history)
            ) {
                if (activityLogItems.itemCount > 0) {
                    GlassTextButton(
                        onClick = {
                            showClearHistoryDialog.value = true
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(id = R.string.clear_history),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (activityLogItems.itemCount > 0) {
            items(
                count = activityLogItems.itemCount,
                key = { index ->
                    activityLogItems.peek(index)?.let { "${KEY_HISTORY}_${it.id}" }
                        ?: "${KEY_HISTORY}_placeholder_$index"
                },
                contentType = { "history_item" }
            ) { index ->
                val entry = activityLogItems[index]
                if (entry != null) {
                    val previous = if (index > 0) activityLogItems.peek(index - 1) else null
                    val next = if (index < activityLogItems.itemCount - 1) {
                        activityLogItems.peek(index + 1)
                    } else null
                    val isFirstInDay = previous == null ||
                        !isSameDay(previous.createdAt, entry.createdAt)
                    val isLastInDay = next == null ||
                        !isSameDay(next.createdAt, entry.createdAt)
                    ActivityLogTimelineItem(
                        entry = entry,
                        themeIndex = index,
                        showDateHeader = isFirstInDay,
                        isFirstInDay = isFirstInDay,
                        isLastInDay = isLastInDay,
                        onDeleteRequested = {
                            selectedLogEntry.value = entry
                            showDeleteDialog.value = true
                        }
                    )
                }
            }
        } else if (activityLogItems.loadState.refresh is LoadState.NotLoading) {
            item(key = "${KEY_HISTORY}_empty", contentType = "history_empty") {
                EmptyHistoryPlaceholder()
            }
        }

        // 底部间距
        item(key = "bottom_spacer", contentType = "spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // 清空全部操作记录：不可逆，必须确认
    ClearHistoryConfirmDialog(
        showDialog = showClearHistoryDialog,
        onConfirm = activityLogComponent::clearAll
    )

    // 删除确认对话框
    if (showDeleteDialog.value) {
        AdvancedDeleteConfirmDialog(
            operationType = DeleteConfirmationManager.OperationType.HISTORY_ITEM,
            showDialog = showDeleteDialog,
            onConfirm = {
                selectedLogEntry.value?.let { activityLogComponent.deleteEntry(it) }
            },
            title = stringResource(R.string.ai_chat_delete_title),
            message = stringResource(R.string.ai_chat_delete_message)
        )
    }

    // "我的"删除确认对话框
    if (showDeleteMineDialog.value) {
        AdvancedDeleteConfirmDialog(
            operationType = DeleteConfirmationManager.OperationType.FAVORITE_ITEM,
            showDialog = showDeleteMineDialog,
            onConfirm = {
                selectedMineItem.value?.let { favoriteComponent.deleteItem(it.item.id) }
            },
            title = stringResource(R.string.ai_chat_delete_title),
            message = stringResource(
                R.string.delete_item_confirm_message,
                selectedMineItem.value?.item?.title.orEmpty()
            )
        )
    }
}

// ══════════════════════════════════════════════════════════════
//  分区标题
// ══════════════════════════════════════════════════════════════

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
        trailing?.invoke()
    }
}

// ══════════════════════════════════════════════════════════════
//  4. 收藏 — 紧凑双列卡片
// ══════════════════════════════════════════════════════════════

@Composable
private fun CompactGrid(
    items: List<ItemWithCategoriesAndStats>,
    onItemClick: (ItemWithCategoriesAndStats) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (i in items.indices step 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactGridItemCard(
                    item = items[i],
                    themeIndex = i,
                    modifier = Modifier.weight(1f),
                    onClick = { onItemClick(items[i]) }
                )
                if (i + 1 < items.size) {
                    CompactGridItemCard(
                        item = items[i + 1],
                        themeIndex = i + 1,
                        modifier = Modifier.weight(1f),
                        onClick = { onItemClick(items[i + 1]) }
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CompactGridItemCard(
    item: ItemWithCategoriesAndStats,
    themeIndex: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val theme = when (themeIndex % 4) {
        0 -> SectionTheme.TERTIARY
        1 -> SectionTheme.SECONDARY
        2 -> SectionTheme.PRIMARY
        else -> SectionTheme.SURFACE
    }
    val iconBgColor = sectionIconContainerColor(theme)
    val iconTint = sectionIconColor(theme)

    GlassCard(
        modifier = modifier,
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = ThemeCorners(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .glassMedium(
                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                        color = iconBgColor,
                    ),
                contentAlignment = Alignment.Center
            ) {
                val iconName = item.item.iconName?.ifEmpty { item.item.title }
                if (!iconName.isNullOrEmpty()) {
                    BuildCustomIcon(
                        iconName = iconName,
                        modifier = Modifier.size(20.dp),
                        tint = iconTint
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = item.item.title.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.clickCount > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = pluralStringResource(R.plurals.favorite_usage_count, item.clickCount, item.clickCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1
                    )
                } else if (item.item.updatedAt > 0L) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = TimeFormatter.formatRelativeTime(java.util.Date(item.item.updatedAt)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════
//  3. 我的 — 纵向列表卡片
// ══════════════════════════════════════════════════════════════

@Composable
private fun MineListItemCard(
    itemWithCategories: ItemWithCategoriesAndStats,
    themeIndex: Int,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val entity = itemWithCategories.item
    val theme = when (themeIndex % 4) {
        0 -> SectionTheme.TERTIARY
        1 -> SectionTheme.SECONDARY
        2 -> SectionTheme.PRIMARY
        else -> SectionTheme.SURFACE
    }
    val iconBgColor = sectionIconContainerColor(theme)
    val iconTint = sectionIconColor(theme)
    var expanded by remember { mutableStateOf(false) }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = ThemeCorners(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = AppTheme.dimens.cardContentPadding,
                    top = 12.dp,
                    end = AppTheme.dimens.paddingExtraSmall,
                    bottom = 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(AppTheme.dimens.cardIconSize)
                    .glassMedium(
                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                        color = iconBgColor,
                    ),
                contentAlignment = Alignment.Center
            ) {
                val iconName = entity.iconName?.ifEmpty { entity.title }
                BuildCustomIcon(
                    iconName = iconName,
                    modifier = Modifier.size(20.dp),
                    tint = iconTint
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall)
            ) {
                // 标题给两行:本地草稿/对话标题普遍偏长,单行截断会把「这条是什么」直接切掉
                Text(
                    text = entity.title.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall)
                ) {
                    Text(
                        modifier = Modifier.weight(1f, fill = false),
                        text = TimeFormatter.formatRelativeTime(
                            itemWithCategories.clickTime.takeIf { it.time > 0L }
                                ?: Date(entity.updatedAt)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (itemWithCategories.clickCount > 0) {
                        // 使用次数收成胶囊,和上方「精选」卡片里的次数标签同一套观感
                        Text(
                            modifier = Modifier
                                .glassBackground(
                                    style = GlassStyle.Thick,
                                    color = iconBgColor,
                                    shape = ThemeCorners(50)
                                )
                                .padding(
                                    horizontal = AppTheme.dimens.paddingSmall,
                                    vertical = AppTheme.dimens.paddingTooSmall
                                ),
                            text = pluralStringResource(
                                R.plurals.favorite_usage_count,
                                itemWithCategories.clickCount,
                                itemWithCategories.clickCount
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = iconTint,
                            maxLines = 1
                        )
                    }
                }
            }
            Box(
                modifier = Modifier.padding(start = AppTheme.dimens.paddingExtraSmall)
            ) {
                IconButton(onClick = { expanded = true }) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.card_more_actions),
                        modifier = Modifier.size(AppTheme.dimens.iconSmallSize),
                        tint = MaterialTheme.colorScheme.outline
                    )
                }
                EnhancedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.edit)) },
                        onClick = {
                            expanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete)) },
                        onClick = {
                            expanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════
//  5. 历史记录分区 — 时间线样式
// ══════════════════════════════════════════════════════════════

private val recordTimeFormat by lazy { SimpleDateFormat("HH:mm", Locale.getDefault()) }

/** 时间线左轨宽度、圆点中心坐标（相对左轨左上） */
private val railWidth = 52.dp
private val railDotSize = 8.dp
private val railLineX = 42.dp
private val railDotCenterY = 25.dp

/**
 * 时间线条目之间的间隔 —— 由上方 LazyColumn 的 Arrangement 统一留出。
 * 左轨连线只能画在自己条目内，间隔处会断开，所以同一天内要按这个值把线往下补一个间隔（见 [TimelineRail]）。
 */
private val timelineItemGap = 6.dp

@Composable
private fun ActivityLogTimelineItem(
    entry: ActivityLogEntry,
    themeIndex: Int,
    showDateHeader: Boolean,
    isFirstInDay: Boolean,
    isLastInDay: Boolean,
    onDeleteRequested: () -> Unit
) {
    // 与「精选」同一套轮换配色：每条记录一个色调, 只负责区分, 浓淡交给 GlassStyle 阶梯
    val theme = sectionThemeForIndex(themeIndex)
    val timeText = remember(entry.createdAt) { recordTimeFormat.format(entry.createdAt) }
    Column(modifier = Modifier.fillMaxWidth()) {
        if (showDateHeader) {
            Text(
                text = recordDayHeaderText(entry.createdAt),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
            )
        }
        // 自定义单次测量布局替代 Row(height(IntrinsicSize.Max))：先测右侧卡片，
        // 再以卡片精确高度测量左侧 TimelineRail，彻底消除每条记录的二次测量开销。
        TimelineRowLayout(
            rail = {
                TimelineRail(
                    timeText = timeText,
                    isFirstInDay = isFirstInDay,
                    isLastInDay = isLastInDay
                )
            },
            card = {
                ActivityLogCard(
                    entry = entry,
                    theme = theme,
                    onDeleteRequested = onDeleteRequested,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, top = 6.dp, bottom = 6.dp)
                )
            }
        )
    }
}

@Composable
private fun TimelineRowLayout(
    rail: @Composable () -> Unit,
    card: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        content = {
            rail()
            card()
        },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val railWidthPx = railWidth.roundToPx().coerceAtMost(constraints.maxWidth)
        val cardMaxWidth = (constraints.maxWidth - railWidthPx).coerceAtLeast(0)
        val cardPlaceable = measurables[1].measure(
            constraints.copy(minWidth = cardMaxWidth, maxWidth = cardMaxWidth, minHeight = 0)
        )
        val rowHeight = cardPlaceable.height
        val railPlaceable = measurables[0].measure(
            Constraints.fixed(railWidthPx, rowHeight)
        )
        layout(constraints.maxWidth, rowHeight) {
            railPlaceable.placeRelative(0, 0)
            cardPlaceable.placeRelative(railWidthPx, 0)
        }
    }
}

/** 左轨：时间文本 + 圆点 + 连接线（组内首/尾截断），整条轴用 outlineVariant 加一点透明度，不带记录色调 */
@Composable
private fun TimelineRail(
    timeText: String,
    isFirstInDay: Boolean,
    isLastInDay: Boolean
) {
    // 时间文本单独留 onSurfaceVariant：outlineVariant 那种明度压在 11sp 上会读不出来
    val railColor = MaterialTheme.colorScheme.onSurfaceVariant
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val dotColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
    Box(
        modifier = Modifier
            .width(railWidth)
            .fillMaxHeight()
            .drawBehind {
                val x = railLineX.toPx()
                val dotY = railDotCenterY.toPx()
                val stroke = 1.dp.toPx()
                // 条目之间的 timelineItemGap 是列表留的空档, 只画自己的高度会在空档里断成两截。
                // 用和列表同一个 roundToPx 把线段往下多画一个空档, 正好接上下一段; 只往一边补,
                // 两段既不重叠(重叠处半透明线会叠深一道), 也不留缝。
                val bridge = timelineItemGap.roundToPx().toFloat()
                if (!isFirstInDay) {
                    drawLine(lineColor, Offset(x, 0f), Offset(x, dotY), strokeWidth = stroke)
                }
                if (!isLastInDay) {
                    drawLine(lineColor, Offset(x, dotY), Offset(x, size.height + bridge), strokeWidth = stroke)
                }
            }
    ) {
        Text(
            text = timeText,
            style = MaterialTheme.typography.labelSmall,
            color = railColor,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = railWidth - railLineX + railDotSize / 2 + 4.dp, top = 16.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(
                    end = railWidth - railLineX - railDotSize / 2,
                    top = railDotCenterY - railDotSize / 2
                )
                .size(railDotSize)
                .background(dotColor, CircleShape)
        )
    }
}

@Composable
@Suppress("DEPRECATION")
private fun ActivityLogCard(
    entry: ActivityLogEntry,
    theme: SectionTheme,
    onDeleteRequested: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onNavigate = LocalOnNavigate.current
    val dataDraftHelper = LocalDataDraftHelper.current
    val logScope = rememberCoroutineScope()
    val shape = ThemeCorners(16.dp)
    val containerColor = sectionGradient(theme)

    SwipeToDismissBox(
        modifier = modifier,
        state = rememberSwipeToDismissBoxState(
            confirmValueChange = { dismissValue ->
                if (dismissValue == SwipeToDismissBoxValue.EndToStart
                    || dismissValue == SwipeToDismissBoxValue.StartToEnd
                ) {
                    onDeleteRequested()
                    false
                } else false
            }
        ),
        backgroundContent = {},
        content = {
            GlassCard(
                onClick = {
                    logScope.launch {
                        ActivityLogNavigator.resolve(entry, dataDraftHelper)?.let { screen ->
                            onNavigate(screen)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                // 比「我的」的 Regular 再淡一档：每条记录透出自己的色调，但只是浅浅一层
                style = GlassStyle.Thin,
                colors = CardDefaults.cardColors(
                    containerColor = containerColor,
                    contentColor = tintedGlassContentColor(containerColor)
                ),
            ) {
                ActivityLogCardContent(
                    entry = entry,
                    theme = theme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
    )
}

@Composable
private fun ActivityLogCardContent(
    entry: ActivityLogEntry,
    theme: SectionTheme,
    modifier: Modifier = Modifier
) {
    val localUrlNavigator = LocalUrlNavigator.current
    val topLabel = entry.appTitle.trim()
    var rowTitle = entry.title.trim()
    if (rowTitle.isEmpty() && entry.description.isBlank()) {
        rowTitle = topLabel.ifEmpty { stringResource(R.string.record_tab_title) }
    }
    // 有色调的玻璃底上不要用成对的 onColor 猜对比度，按混合后的有效底色取文字色
    val contentColor = tintedGlassContentColor(sectionGradient(theme))
    val iconTint = sectionIconColor(theme)

    Column(modifier = modifier) {
        if (topLabel.isNotEmpty() && topLabel != rowTitle) {
            Text(
                text = topLabel,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .glassRegular(
                        // 卡片是 Thin，图标井深一档到 Regular，色跟卡片同属一个色调
                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                        color = sectionIconContainerColor(theme),
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = recordCategoryIcon(entry.category),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = iconTint
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall)
            ) {
                if (rowTitle.isNotEmpty()) {
                    // 和「我的」一致:记录标题给两行,长标题不再一刀切
                    Text(
                        text = rowTitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (entry.description.isNotBlank()) {
                    HtmlText(
                        html = entry.description,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        hyperlinkStyle = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        onHyperlinkClick = { localUrlNavigator.navigate(it) },
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 4,
                        enableAutoLinkify = false
                    )
                }
            }
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronRight,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = contentColor.copy(alpha = 0.5f)
            )
        }
    }
}

/**
 * 各活动分类的图标。
 *
 * 操作记录每条记录按「精选」的轮换配色拿一个色调（PRIMARY/SECONDARY/TERTIARY/SURFACE），
 * 卡片用该色调的 container 走 GlassStyle.Thin，图标井深一档，图标用 onXContainer 上色；
 * 底色浓淡仍由 GlassStyle 阶梯决定，不要往 container 色里 copy(alpha = …)。
 */
private fun recordCategoryIcon(category: ActivityCategory): ImageVector = when (category) {
    ActivityCategory.AI_CHAT -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiChat
    ActivityCategory.AI_DUEL -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiDuelChat
    ActivityCategory.AI_AGENT -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAgent
    ActivityCategory.TRANSLATION -> com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Language
    ActivityCategory.IMAGE_EDIT -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImage
    ActivityCategory.FILE_CONVERT -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineResizeConvert
    ActivityCategory.ARCHIVE -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArchive
    ActivityCategory.NOTE_EDIT -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNote
    ActivityCategory.PROMPT_EDIT -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNote
    ActivityCategory.HTML_EDIT -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarkdownEdit
    ActivityCategory.AUDIO_EDIT -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAudioFile
    ActivityCategory.BLOG_POST -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlog
    ActivityCategory.OCR_DOCUMENT -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOcrDocument
    ActivityCategory.BOOKKEEPING -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBookkeeping
    ActivityCategory.RECORD_CENTER -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite
    ActivityCategory.TODO -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineViewList
    ActivityCategory.XIANGQI -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineXiangqi
    ActivityCategory.TELEPROMPTER -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTeleprompter
    ActivityCategory.HABIT -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCheckCircleOutline
    ActivityCategory.POEM -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBook
    ActivityCategory.HOUSEHOLD -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStorage
    ActivityCategory.PERIOD -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite
    ActivityCategory.COLOR_PALETTE -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineColorTools
    ActivityCategory.BLESSING_WALL -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlessingWall
    ActivityCategory.ICHING -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.TaijiBagua
    ActivityCategory.VIDEO_TOOLS -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMovie
    ActivityCategory.OTHER -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory
}

private fun isSameDay(a: Date, b: Date): Boolean {
    val zone = ZoneId.systemDefault()
    val da = Instant.ofEpochMilli(a.time).atZone(zone).toLocalDate()
    val db = Instant.ofEpochMilli(b.time).atZone(zone).toLocalDate()
    return da == db
}

/** 分组标题，如「今天 · 8月15日」「昨天 · 8月14日」「8月13日」 */
@Composable
private fun recordDayHeaderText(date: Date): String {
    val locale = LocalConfiguration.current.locales[0]
    val todayLabel = stringResource(R.string.activity_log_today)
    val yesterdayLabel = stringResource(R.string.activity_log_yesterday)
    return remember(date.time, locale, todayLabel, yesterdayLabel) {
        val zone = ZoneId.systemDefault()
        val targetDay = Instant.ofEpochMilli(date.time).atZone(zone).toLocalDate()
        val today = LocalDate.now(zone)
        val dayLabel = when (targetDay) {
            today -> todayLabel
            today.minusDays(1) -> yesterdayLabel
            else -> null
        }
        val sameYear = targetDay.year == today.year
        val isZh = locale.language == Locale.CHINESE.language
        val pattern = when {
            isZh && sameYear -> "M月d日"
            isZh -> "yyyy年M月d日"
            else -> DateFormat.getBestDateTimePattern(
                locale,
                if (sameYear) "MMMd" else "yMMMd",
            )
        }
        val dateText = SimpleDateFormat(pattern, locale).format(date)
        listOfNotNull(dayLabel, dateText).joinToString(" · ")
    }
}

/**
 * 发现页还停在顶部时，下一次测量钉在第 0 项。
 *
 * 最近 / 精选 / 我的和操作记录都是进页面后才从数据库回来的。
 * 这些条目有稳定 key，插到当前第一项前面时，LazyColumn 会把视口留在原来那一项上。
 * 内容一长，进页面就停在操作记录，而不是顶部。
 * 人已经滑离顶部后不再钉；滑回贴顶再恢复。
 */
@Composable
private fun PinDiscoverListToHead(
    pin: DiscoverHeadPin,
    listState: LazyListState,
    structure: String,
) {
    val scrolling = listState.isScrollInProgress
    SideEffect {
        if (scrolling) return@SideEffect
        val atHead = listState.isAtListHead()
        val first = pin.structure == null
        if (first) {
            pin.structure = structure
            pin.followsHead = atHead
            return@SideEffect
        }
        if (atHead) pin.followsHead = true
        val changed = pin.structure != structure
        pin.structure = structure
        if (!changed || !pin.followsHead) return@SideEffect
        // 贴顶时一次就能丢掉上次布局记住的 key；已经被锚走时要连调两次。
        listState.requestScrollToItem(0)
        listState.requestScrollToItem(0)
    }
}

private fun LazyListState.isAtListHead(): Boolean =
    firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

private class DiscoverHeadPin {
    var structure: String? = null
    var followsHead: Boolean = true
}

/** 手指滑离贴顶位置就停止跟随；滑回贴顶或惯性落在贴顶上再恢复。 */
private class DiscoverHeadFollowConnection(
    private val pin: DiscoverHeadPin,
    private val atHead: () -> Boolean,
) : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source == NestedScrollSource.UserInput && consumed != Offset.Zero) {
            pin.followsHead = atHead()
        }
        return Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        pin.followsHead = atHead()
        return Velocity.Zero
    }
}

@Composable
private fun EmptyHistoryPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .glassRegular(shape = ThemeCorners(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(id = R.string.ai_history_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            )
        }
    }
}
