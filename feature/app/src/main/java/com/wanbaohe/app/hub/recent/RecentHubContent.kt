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

package com.wanbaohe.app.hub.recent

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.shifenmiao.base.manager.DeleteConfirmationManager
import com.shifenmiao.base.provider.LocalDataDraftHelper
import com.shifenmiao.common.components.SectionTheme
import com.shifenmiao.common.components.sectionGradient
import com.shifenmiao.common.components.sectionIconColor
import com.shifenmiao.common.components.sectionIconContainerColor
import com.shifenmiao.common.handle.LocalUrlNavigator
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.model.activity.ActivityLogEntry
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.DeleteSweep
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.wanbaohe.app.hub.HubHostMode
import com.wanbaohe.app.navigation.ActivityLogNavigator
import com.wanbaohe.base.ui.AdvancedDeleteConfirmDialog
import com.wanbaohe.base.ui.ClearHistoryConfirmDialog
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.base.ui.icon.BuildCustomIcon
import com.wanbaohe.com.string.TimeFormatter
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.text.HtmlText
import com.wanbaohe.core.ui.widget.timeline.TimelineRail
import com.wanbaohe.core.ui.widget.timeline.TimelineRowLayout
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private val TemporalDualPaneMinWidth = 840.dp
private val TimelineItemGap = 8.dp
private val TimelineTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * 「时光琥珀 · Temporal Ribbon」双宿最近访问主体：
 * - 上段：跨模块高频接力带（「刚刚打开」，轻盈不霸屏）；
 * - 下段：6 域语义色阶时光足迹时间线（支持日期章节眉标、产物缩略图微预览、左滑删除、点击精准还原现场）；
 * - Pad 宽屏（≥ 840dp）自动切入 36% / 64% 双栏时空工作台。
 */
@Composable
fun RecentHubContent(
    component: RecentHubComponent,
    hostMode: HubHostMode,
    isActive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(component, isActive) {
        if (isActive) {
            component.activate()
        }
    }

    val recentVisits by component.recentVisits.collectAsState()
    val selectedGroup by component.selectedGroup.collectAsState()
    val searchQuery by component.searchQuery.collectAsState()
    val activityLogItems = component.activityLogFlow.collectAsLazyPagingItems()
    val onNavigate = LocalOnNavigate.current
    val pagePad = AppTheme.dimens.pageHorizontal
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

    val showDeleteDialog = remember { mutableStateOf(false) }
    val selectedLogEntry = remember { mutableStateOf<ActivityLogEntry?>(null) }
    val showClearHistoryDialog = remember { mutableStateOf(false) }

    val requestDelete: (ActivityLogEntry) -> Unit = { entry ->
        selectedLogEntry.value = entry
        showDeleteDialog.value = true
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useDualPane = maxWidth >= TemporalDualPaneMinWidth

        if (useDualPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = pagePad),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.contentGap),
            ) {
                // 左栏（36%）：全域高频接力 2 列紧凑微卡 + 领域垂直筛选轨
                LazyColumn(
                    cacheWindow = cacheWindow,
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (recentVisits.isNotEmpty()) {
                        item(key = "pad_recent_visits_header", contentType = "section_header") {
                            OneBoxSectionHeader(
                                title = stringResource(CoreR.string.hub_recent_quick_resume_title),
                            )
                        }
                        itemsIndexed(
                            items = recentVisits.chunked(2),
                            key = { idx, row -> "pad_resume_row_${row.first().item.id}_$idx" },
                            contentType = { _, _ -> "resume_row" },
                        ) { rowIdx, row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                QuickResumePillCard(
                                    item = row[0],
                                    colorIndex = rowIdx * 2,
                                    onClick = { component.handleVisitClick(row[0], onNavigate) },
                                    modifier = Modifier.weight(1f),
                                )
                                if (row.size > 1) {
                                    QuickResumePillCard(
                                        item = row[1],
                                        colorIndex = rowIdx * 2 + 1,
                                        onClick = { component.handleVisitClick(row[1], onNavigate) },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    item(key = "pad_group_header", contentType = "section_header") {
                        OneBoxSectionHeader(
                            title = stringResource(CoreR.string.hub_recent_filter_domain),
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(
                        items = RecentActivityGroup.entries,
                        key = { "pad_group_${it.slug}" },
                        contentType = { "pad_group_item" },
                    ) { group ->
                        val selected = group == selectedGroup
                        val scheme = MaterialTheme.colorScheme
                        GlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ThemeCorners(14.dp))
                                .clickable { component.selectGroup(group) },
                            shape = ThemeCorners(14.dp),
                            style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                            color = if (selected) scheme.primaryContainer else scheme.surfaceContainer,
                            borderWidth = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(group.labelRes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(scheme.onPrimaryContainer, CircleShape),
                                    )
                                }
                            }
                        }
                    }
                }

                // 右栏（64%）：时光足迹轴
                LazyColumn(
                    cacheWindow = cacheWindow,
                    modifier = Modifier
                        .weight(0.64f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(TimelineItemGap),
                ) {
                    timelineSectionHeaderItem(
                        showClearAction = activityLogItems.itemCount > 0,
                        onClearClick = { showClearHistoryDialog.value = true },
                    )
                    timelineEntriesItems(
                        activityLogItems = activityLogItems,
                        isFiltered = selectedGroup != RecentActivityGroup.ALL || searchQuery.isNotBlank(),
                        onDeleteRequested = requestDelete,
                    )
                }
            }
        } else {
            LazyColumn(
                cacheWindow = cacheWindow,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = if (hostMode == HubHostMode.HOME_TAB) 6.dp else 8.dp,
                    bottom = 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(TimelineItemGap),
            ) {
                // ── 段 1：刚刚打开（轻盈单行横向接力带） ──
                if (recentVisits.isNotEmpty() && searchQuery.isBlank()) {
                    item(key = "recent_resume_header", contentType = "section_header") {
                        OneBoxSectionHeader(
                            title = stringResource(CoreR.string.hub_recent_quick_resume_title),
                            modifier = Modifier.padding(horizontal = pagePad),
                        )
                    }
                    item(key = "recent_resume_strip", contentType = "resume_strip") {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = pagePad),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(
                                items = recentVisits,
                                key = { _, item -> "resume_${item.item.id}" },
                                contentType = { _, _ -> "resume_card" },
                            ) { idx, item ->
                                QuickResumePillCard(
                                    item = item,
                                    colorIndex = idx,
                                    onClick = { component.handleVisitClick(item, onNavigate) },
                                    modifier = Modifier.widthIn(min = 148.dp, max = 200.dp),
                                )
                            }
                        }
                    }
                    item(key = "recent_resume_gap", contentType = "spacer") {
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                // ── 段 2：时光足迹（区段头 + 6 域筛选胶囊 + 时间线） ──
                item(key = "timeline_header_wrap", contentType = "section_header") {
                    TimelineSectionHeader(
                        showClearAction = activityLogItems.itemCount > 0,
                        onClearClick = { showClearHistoryDialog.value = true },
                        modifier = Modifier.padding(horizontal = pagePad),
                    )
                }
                item(key = "timeline_domain_filters", contentType = "domain_filters") {
                    ActivityDomainFilterRail(
                        selectedGroup = selectedGroup,
                        onSelectGroup = component::selectGroup,
                        horizontalPadding = pagePad,
                    )
                }
                timelineEntriesItems(
                    activityLogItems = activityLogItems,
                    isFiltered = selectedGroup != RecentActivityGroup.ALL || searchQuery.isNotBlank(),
                    horizontalPadding = pagePad,
                    onDeleteRequested = requestDelete,
                )
            }
        }
    }

    ClearHistoryConfirmDialog(
        showDialog = showClearHistoryDialog,
        onConfirm = component::clearAll,
    )

    if (showDeleteDialog.value) {
        AdvancedDeleteConfirmDialog(
            operationType = DeleteConfirmationManager.OperationType.HISTORY_ITEM,
            showDialog = showDeleteDialog,
            onConfirm = {
                selectedLogEntry.value?.let(component::deleteEntry)
            },
            title = stringResource(CoreR.string.ai_chat_delete_title),
            message = stringResource(CoreR.string.ai_chat_delete_message),
        )
    }
}

private fun LazyListScope.timelineSectionHeaderItem(
    showClearAction: Boolean,
    onClearClick: () -> Unit,
) {
    item(key = "pad_timeline_header", contentType = "section_header") {
        TimelineSectionHeader(
            showClearAction = showClearAction,
            onClearClick = onClearClick,
        )
    }
}

private fun LazyListScope.timelineEntriesItems(
    activityLogItems: LazyPagingItems<ActivityLogEntry>,
    isFiltered: Boolean,
    horizontalPadding: androidx.compose.ui.unit.Dp = 0.dp,
    onDeleteRequested: (ActivityLogEntry) -> Unit,
) {
    if (activityLogItems.itemCount > 0) {
        items(
            count = activityLogItems.itemCount,
            key = { index ->
                activityLogItems.peek(index)?.let { "timeline_${it.id}" }
                    ?: "timeline_placeholder_$index"
            },
            contentType = { "timeline_entry" },
        ) { index ->
            val entry = activityLogItems[index]
            if (entry != null) {
                val previous = if (index > 0) activityLogItems.peek(index - 1) else null
                val next = if (index < activityLogItems.itemCount - 1) {
                    activityLogItems.peek(index + 1)
                } else {
                    null
                }
                val isFirstInDay = previous == null || !isSameDay(previous.createdAt, entry.createdAt)
                val isLastInDay = next == null || !isSameDay(next.createdAt, entry.createdAt)
                EditorialTimelineItem(
                    entry = entry,
                    showDateHeader = isFirstInDay,
                    isFirstInDay = isFirstInDay,
                    isLastInDay = isLastInDay,
                    onDeleteRequested = { onDeleteRequested(entry) },
                    modifier = Modifier.padding(horizontal = horizontalPadding),
                )
            }
        }
    } else if (activityLogItems.loadState.refresh is LoadState.NotLoading) {
        item(key = "timeline_empty", contentType = "timeline_empty") {
            EmptyTimelineCard(
                isFiltered = isFiltered,
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
        }
    }
}

@Composable
private fun TimelineSectionHeader(
    showClearAction: Boolean,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OneBoxSectionHeader(
        title = stringResource(CoreR.string.hub_recent_timeline_title),
        modifier = modifier.fillMaxWidth(),
        trailing = if (showClearAction) {
            {
                GlassTextButton(
                    onClick = onClearClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(CoreR.string.clear_history),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }
            }
        } else {
            null
        },
    )
}

@Composable
private fun ActivityDomainFilterRail(
    selectedGroup: RecentActivityGroup,
    onSelectGroup: (RecentActivityGroup) -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp,
) {
    val scheme = MaterialTheme.colorScheme
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = RecentActivityGroup.entries,
            key = { it.slug },
            contentType = { "domain_chip" },
        ) { group ->
            val selected = group == selectedGroup
            GlassSurface(
                modifier = Modifier
                    .clip(ThemeCorners(50))
                    .clickable { onSelectGroup(group) },
                shape = ThemeCorners(50),
                style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                color = if (selected) scheme.primaryContainer else scheme.surfaceContainer,
                borderWidth = 0.dp,
            ) {
                Text(
                    text = stringResource(group.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickResumePillCard(
    item: ItemWithCategoriesAndStats,
    colorIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = TonalCardPaletteDefaults.forIndex(colorIndex)
    val entity = item.item
    val relativeTime = if (item.clickTime.time > 0L) {
        TimeFormatter.formatRelativeTime(item.clickTime)
    } else {
        ""
    }

    GlassSurface(
        modifier = modifier
            .clip(ThemeCorners(16.dp))
            .clickable(onClick = onClick),
        shape = ThemeCorners(16.dp),
        style = GlassStyle.Regular,
        color = palette.containerColor,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .glassBackground(
                        style = GlassStyle.Medium,
                        shape = ThemeCorners(11.dp),
                        color = palette.iconContainerColor,
                        borderWidth = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                BuildCustomIcon(
                    iconName = entity.iconName?.ifBlank { entity.title } ?: entity.title,
                    modifier = Modifier.size(18.dp),
                    tint = palette.iconContentColor,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entity.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (relativeTime.isNotEmpty()) {
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.supportingContentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialTimelineItem(
    entry: ActivityLogEntry,
    showDateHeader: Boolean,
    isFirstInDay: Boolean,
    isLastInDay: Boolean,
    onDeleteRequested: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = remember(entry.category) { RecentActivityGroup.semanticThemeFor(entry.category) }
    val timeText = remember(entry.createdAt.time) {
        Instant.ofEpochMilli(entry.createdAt.time)
            .atZone(ZoneId.systemDefault())
            .format(TimelineTimeFormatter)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (showDateHeader) {
            EditorialDayHeader(date = entry.createdAt)
        }
        TimelineRowLayout(
            rail = {
                TimelineRail(
                    timeText = timeText,
                    isFirstInDay = isFirstInDay,
                    isLastInDay = isLastInDay,
                    itemGap = TimelineItemGap,
                )
            },
            card = {
                ActivityLogSwipeCard(
                    entry = entry,
                    theme = theme,
                    onDeleteRequested = onDeleteRequested,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, top = 3.dp, bottom = 3.dp),
                )
            },
        )
    }
}

@Composable
private fun EditorialDayHeader(date: Date) {
    val locale = LocalConfiguration.current.locales[0]
    val todayLabel = stringResource(CoreR.string.activity_log_today)
    val yesterdayLabel = stringResource(CoreR.string.activity_log_yesterday)
    val (primaryLabel, secondaryDate) = remember(date.time, locale, todayLabel, yesterdayLabel) {
        val zone = ZoneId.systemDefault()
        val targetDay = Instant.ofEpochMilli(date.time).atZone(zone).toLocalDate()
        val today = LocalDate.now(zone)
        val sameYear = targetDay.year == today.year
        val isZh = locale.language == Locale.CHINESE.language
        val pattern = when {
            isZh && sameYear -> "M月d日"
            isZh -> "yyyy年M月d日"
            else -> DateFormat.getBestDateTimePattern(locale, if (sameYear) "MMMd" else "yMMMd")
        }
        val formattedDate = targetDay.format(DateTimeFormatter.ofPattern(pattern, locale))
        when (targetDay) {
            today -> todayLabel to formattedDate
            today.minusDays(1) -> yesterdayLabel to formattedDate
            else -> formattedDate to null
        }
    }

    Row(
        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
        )
        Text(
            text = primaryLabel,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (secondaryDate != null) {
            Text(
                text = secondaryDate,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActivityLogSwipeCard(
    entry: ActivityLogEntry,
    theme: SectionTheme,
    onDeleteRequested: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val onNavigate = LocalOnNavigate.current
    val dataDraftHelper = LocalDataDraftHelper.current
    val logScope = rememberCoroutineScope()
    val shape = ThemeCorners(16.dp)
    val containerColor = sectionGradient(theme)
    val dismissState = rememberSwipeToDismissBoxState()

    SwipeToDismissBox(
        modifier = modifier,
        state = dismissState,
        onDismiss = { dismissValue ->
            if (dismissValue == SwipeToDismissBoxValue.EndToStart ||
                dismissValue == SwipeToDismissBoxValue.StartToEnd
            ) {
                onDeleteRequested()
                logScope.launch { dismissState.reset() }
            }
        },
        backgroundContent = {
            val direction = dismissState.dismissDirection
            if (direction == SwipeToDismissBoxValue.EndToStart ||
                direction == SwipeToDismissBoxValue.StartToEnd
            ) {
                val alignment = if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .glassBackground(
                            style = GlassStyle.Medium,
                            shape = shape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            borderWidth = 0.dp,
                        )
                        .padding(horizontal = 20.dp),
                    contentAlignment = alignment,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(CoreR.string.delete),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        content = {
            GlassCard(
                onClick = {
                    logScope.launch {
                        ActivityLogNavigator.resolve(entry, dataDraftHelper)?.let(onNavigate)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                style = GlassStyle.Thin,
                colors = CardDefaults.cardColors(
                    containerColor = containerColor,
                    contentColor = tintedGlassContentColor(containerColor),
                ),
            ) {
                ActivityLogEditorialContent(
                    entry = entry,
                    theme = theme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppTheme.dimens.cardContentPadding),
                )
            }
        },
    )
}

@Composable
private fun ActivityLogEditorialContent(
    entry: ActivityLogEntry,
    theme: SectionTheme,
    modifier: Modifier = Modifier,
) {
    val localUrlNavigator = LocalUrlNavigator.current
    val context = LocalContext.current
    val topLabel = entry.appTitle.trim()
    var rowTitle = entry.title.trim()
    if (rowTitle.isEmpty() && entry.description.isBlank()) {
        rowTitle = topLabel.ifEmpty { stringResource(CoreR.string.record_tab_title) }
    }
    val contentColor = tintedGlassContentColor(sectionGradient(theme))
    val iconTint = sectionIconColor(theme)
    val thumbUri = entry.thumbnailUri?.trim()?.takeIf { it.isNotEmpty() }

    Column(modifier = modifier) {
        if (topLabel.isNotEmpty() && topLabel != rowTitle) {
            Text(
                text = topLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .glassRegular(
                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                        color = sectionIconContainerColor(theme),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = RecentActivityGroup.iconFor(entry.category),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = iconTint,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (rowTitle.isNotEmpty()) {
                    Text(
                        text = rowTitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (entry.description.isNotBlank()) {
                    HtmlText(
                        html = entry.description,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        hyperlinkStyle = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                        ),
                        onHyperlinkClick = { localUrlNavigator.navigate(it) },
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 2,
                        enableAutoLinkify = false,
                    )
                }
            }
            if (thumbUri != null) {
                val request = remember(thumbUri, context) {
                    ImageRequest.Builder(context)
                        .data(thumbUri)
                        .size(128)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ThemeCorners(12.dp)),
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.LineChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyTimelineCard(
    isFiltered: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 200.dp)
            .glassBackground(
                style = GlassStyle.Thin,
                shape = ThemeCorners(20.dp),
                color = scheme.surfaceContainer,
                borderWidth = 0.dp,
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .glassBackground(
                        style = GlassStyle.Regular,
                        shape = CircleShape,
                        color = scheme.secondaryContainer,
                        borderWidth = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = scheme.onSecondaryContainer,
                )
            }
            Text(
                text = stringResource(
                    if (isFiltered) CoreR.string.hub_recent_empty_filtered else CoreR.string.ai_history_empty
                ),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(
                    if (isFiltered) {
                        CoreR.string.hub_recent_empty_filtered_sub
                    } else {
                        CoreR.string.hub_recent_empty_subtitle
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun isSameDay(a: Date, b: Date): Boolean {
    val zone = ZoneId.systemDefault()
    val da = Instant.ofEpochMilli(a.time).atZone(zone).toLocalDate()
    val db = Instant.ofEpochMilli(b.time).atZone(zone).toLocalDate()
    return da == db
}
