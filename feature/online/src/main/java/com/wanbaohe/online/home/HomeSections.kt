package com.wanbaohe.online.home

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.CompactItemGroup
import com.shifenmiao.common.components.CompactSetting
import com.shifenmiao.core.R
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.model.ListItemType
import com.shifenmiao.online.ui.CatalogItemBatch
import com.shifenmiao.online.ui.itemGridContentPadding
import com.shifenmiao.online.ui.itemGridSpec
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCategory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLaunchEntry
import com.t8rin.imagetoolbox.core.resources.icons.line.LineServerModels
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.wanbaohe.ads.InlineAdFormat
import com.wanbaohe.ads.InlineAdRequest
import com.wanbaohe.ads.rememberInlineAdsGate
import com.wanbaohe.ads.selectBottomAdSlotIndices
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal class HomeAction(
    @StringRes val title: Int,
    val icon: () -> ImageVector,
    val onClick: () -> Unit,
)

// 新建时在编辑器内选择分类，每个页面只提供一次入口。图标延迟到滑到页尾再取。
@Composable
internal fun rememberHomeActions(
    listType: ListItemType,
    onManageCategories: () -> Unit,
    onManualCreate: () -> Unit,
    onAiCreate: (() -> Unit)?,
): List<HomeAction> {
    val navigate = LocalOnNavigate.current
    return remember(listType, onManageCategories, onManualCreate, onAiCreate, navigate) {
        buildList {
            if (listType != ListItemType.NORMAL) {
                add(HomeAction(R.string.home_create_manual, { Icons.Outlined.LineAddCircleOutline }, onManualCreate))
                if (onAiCreate != null) {
                    add(HomeAction(R.string.home_create_with_ai, { Icons.Outlined.LineAiChat }, onAiCreate))
                }
            }
            add(HomeAction(R.string.reorderable_category, { Icons.Outlined.LineCategory }, onManageCategories))
            add(HomeAction(R.string.profile_item_dispaly, { Icons.Outlined.LineTune }) {
                navigate(Screen.DisplaySettings)
            })
            if (listType == ListItemType.NORMAL) {
                add(HomeAction(R.string.theme_settings_title, { Icons.Outlined.LineTheme }) {
                    navigate(Screen.ThemeSettings)
                })
                add(HomeAction(R.string.profile_start_entry, { Icons.Outlined.LineLaunchEntry }) {
                    navigate(Screen.StartEntrySettings)
                })
            } else if (listType == ListItemType.AGENT || listType == ListItemType.PROMPT) {
                add(HomeAction(R.string.profile_item_ai_service_and_models, { Icons.Outlined.LineServerModels }) {
                    navigate(Screen.AISettings())
                })
            }
        }
    }
}

/**
 * 首页统一分组容器：胶囊、图标网格、多列卡片共用同一个 [LazyVerticalGrid]、同一份收起状态与 Banner 广告位。
 * 切换展示形态时非胶囊项保持稳定 key，由 [Modifier.animateItem] 完成位移与淡入淡出过渡。
 */
@Composable
internal fun HomeSectionGrid(
    listType: ListItemType,
    style: ItemListStyle,
    sections: List<HomeSection>,
    actions: List<HomeAction>,
    recentItems: List<ItemWithCategoriesAndStats> = emptyList(),
    featuredItems: List<ItemWithCategoriesAndStats> = emptyList(),
    content: @Composable (Int, ItemWithCategoriesAndStats, Modifier) -> Unit,
) {
    val state = rememberLazyGridState()
    val hasRecent = recentItems.isNotEmpty()
    val hasFeatured = featuredItems.isNotEmpty()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var collapsed by rememberSaveable(listType.id) { mutableStateOf(emptyList<String>()) }
    val firstKey = sections.firstOrNull()?.key
    var previousKey by remember { mutableStateOf(firstKey) }
    SideEffect {
        // 贴顶时新出现的置顶组应直接可见，离开头部后由稳定 key 保持阅读位置。
        if (previousKey != firstKey && !state.isScrollInProgress &&
            state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0
        ) {
            state.requestScrollToItem(0)
        }
        previousKey = firstKey
    }

    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    val adGate = rememberInlineAdsGate(listType = listType)
    val adConfig = adGate.config
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gap = AppTheme.dimens.contentGap
        val gridSpec = itemGridSpec(style, maxWidth)
        val columns = gridSpec.columnCount
        val width = (maxWidth - AppTheme.dimens.pageHorizontal * 2).coerceAtLeast(0.dp)
        // 候选槽位 = 各展开分组之后 + 主列表最底部（快捷操作分组之后）；maxAds=1 落在最底部，
        // 多条广告从底部往上按 interval 间隔取位，不拆组内任何批次或网格行。
        val adSlotKeys = remember(sections, collapsed, adGate.enabled, adConfig) {
            if (!adGate.enabled || adConfig == null) {
                emptySet()
            } else {
                val keys = ArrayList<String>()
                val offsets = ArrayList<Int>()
                var cumulative = 0
                for (s in sections) {
                    if (s.key in collapsed || s.items.isEmpty()) continue
                    cumulative += s.items.size
                    keys.add("after_${s.key}")
                    offsets.add(cumulative)
                }
                keys.add(END_OF_LIST_AD_SLOT_KEY)
                offsets.add(cumulative)
                val chosen = selectBottomAdSlotIndices(offsets.toIntArray(), adConfig)
                chosen.mapTo(mutableSetOf()) { keys[it] }
            }
        }
        // 用户开始向下滑动、或列表本身较短接近底部时提前预加载 Banner，避免滑到底部才开始网络请求。
        LaunchedEffect(adGate.enabled, adGate.controller, adGate.unitId, adSlotKeys, width.value) {
            val controller = adGate.controller ?: return@LaunchedEffect
            val unitId = adGate.unitId ?: return@LaunchedEffect
            if (!adGate.enabled || adSlotKeys.isEmpty() || width.value <= 0f) return@LaunchedEffect
            snapshotFlow {
                val info = state.layoutInfo
                val scrolled = state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0
                val nearBottom = info.totalItemsCount > 0 && info.totalItemsCount <= info.visibleItemsInfo.size + 4
                scrolled || nearBottom
            }.first { it }
            // 优先预加载末尾带自动滚出的 end_of_list 槽位，再补齐其余分组槽位。
            val preloadKeys = buildList(MAX_HOME_SECTION_PRELOAD) {
                if (END_OF_LIST_AD_SLOT_KEY in adSlotKeys) add(END_OF_LIST_AD_SLOT_KEY)
                for (key in adSlotKeys) {
                    if (size >= MAX_HOME_SECTION_PRELOAD) break
                    if (key != END_OF_LIST_AD_SLOT_KEY) add(key)
                }
            }
            preloadKeys.forEach { slotKey ->
                controller.preload(
                    request = InlineAdRequest(
                        key = "home_banner_${listType.id}_${unitId}_$slotKey",
                        format = InlineAdFormat.BANNER,
                        unitId = unitId,
                        widthDp = width.value,
                        heightDp = 150f,
                        showVipPromo = adGate.showVipPromo,
                    ),
                    context = context,
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = state,
            cacheWindow = cacheWindow,
            modifier = Modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true }
                .testTag("home_catalog_${listType.id}"),
            horizontalArrangement = Arrangement.spacedBy(gap),
            // 垂直间距交给各内容行 top padding 与标题触控带内部留白控制，避免标题上下被叠加成等距
            verticalArrangement = Arrangement.spacedBy(0.dp),
            contentPadding = itemGridContentPadding(),
        ) {
            if (hasRecent) {
                val recentKey = "home_recent"
                val recentExpanded = recentKey !in collapsed
                item(
                    key = "home_section_recent_header_${listType.id}",
                    contentType = "section",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    HomeRecentSectionHeader(
                        expanded = recentExpanded,
                        modifier = catalogItemAnimation(),
                        onToggle = {
                            collapsed = if (recentExpanded) collapsed + recentKey else collapsed - recentKey
                        },
                    )
                }
                if (recentExpanded) {
                    when (style) {
                        ItemListStyle.Capsule -> item(
                            key = "home_recent_capsule_${listType.id}",
                            contentType = "home_recent_capsule",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            Box(modifier = catalogItemAnimation()) {
                                CompactItemGroup(count = recentItems.size) { index, _ ->
                                    content(index, recentItems[index], Modifier)
                                }
                            }
                        }
                        ItemListStyle.Columns -> item(
                            key = "home_recent_columns_${listType.id}",
                            contentType = "home_recent_columns",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            Box(modifier = catalogItemAnimation()) {
                                HomeHorizontalCardsRow(
                                    items = recentItems,
                                    cardWidth = (gridSpec.columnWidth - 20.dp).coerceAtLeast(120.dp),
                                    content = content,
                                )
                            }
                        }
                        ItemListStyle.Grid -> items(
                            count = recentItems.size,
                            key = { "home_recent_item_${recentItems[it].item.id}" },
                            contentType = { "home_recent_grid_item" },
                        ) { index ->
                            Box(
                                modifier = catalogItemAnimation()
                                    .padding(top = if (index < columns) 0.dp else gap),
                            ) {
                                content(index, recentItems[index], Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
            if (hasFeatured) {
                val featuredKey = "home_featured"
                val featuredExpanded = featuredKey !in collapsed
                item(
                    key = "home_section_featured_header_${listType.id}",
                    contentType = "section",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    HomeSectionHeader(
                        title = stringResource(R.string.favorite_featured_title),
                        expanded = featuredExpanded,
                        modifier = catalogItemAnimation(),
                        onToggle = {
                            collapsed = if (featuredExpanded) collapsed + featuredKey else collapsed - featuredKey
                        },
                    )
                }
                if (featuredExpanded) {
                    when (style) {
                        ItemListStyle.Capsule -> item(
                            key = "home_featured_capsule_${listType.id}",
                            contentType = "home_featured_capsule",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            Box(modifier = catalogItemAnimation()) {
                                CompactItemGroup(count = featuredItems.size) { index, _ ->
                                    content(index, featuredItems[index], Modifier)
                                }
                            }
                        }
                        ItemListStyle.Columns -> item(
                            key = "home_featured_columns_${listType.id}",
                            contentType = "home_featured_columns",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            Box(modifier = catalogItemAnimation()) {
                                HomeHorizontalCardsRow(
                                    items = featuredItems,
                                    cardWidth = (gridSpec.columnWidth - 20.dp).coerceAtLeast(120.dp),
                                    content = content,
                                )
                            }
                        }
                        ItemListStyle.Grid -> items(
                            count = featuredItems.size,
                            key = { "home_featured_item_${featuredItems[it].item.id}" },
                            contentType = { "home_featured_grid_item" },
                        ) { index ->
                            Box(
                                modifier = catalogItemAnimation()
                                    .padding(top = if (index < columns) 0.dp else gap),
                            ) {
                                content(index, featuredItems[index], Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
            homeSections(
                sections = sections,
                actions = actions,
                style = style,
                columns = columns,
                gap = gap,
                collapsed = collapsed,
                adSlotKeys = adSlotKeys,
                adContent = run {
                    val controller = adGate.controller
                    val unitId = adGate.unitId
                    if (adGate.enabled && controller != null && unitId != null) {
                        { slotKey: String ->
                            controller.Render(
                                request = InlineAdRequest(
                                    key = "home_banner_${listType.id}_${unitId}_$slotKey",
                                    format = InlineAdFormat.BANNER,
                                    unitId = unitId,
                                    widthDp = width.value,
                                    heightDp = 150f,
                                    showVipPromo = adGate.showVipPromo,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                onAdReady = if (slotKey == END_OF_LIST_AD_SLOT_KEY) {
                                    {
                                        if (!state.canScrollForward && !state.isScrollInProgress) {
                                            scope.launch {
                                                val expanded = withTimeoutOrNull(1_000L) {
                                                    snapshotFlow {
                                                        state.isScrollInProgress || state.canScrollForward
                                                    }.first { it }
                                                } ?: false
                                                if (!expanded || state.isScrollInProgress) return@launch
                                                val userScrolledDuringSettle = withTimeoutOrNull(220L) {
                                                    snapshotFlow { state.isScrollInProgress }.first { it }
                                                } == true
                                                if (userScrolledDuringSettle) return@launch
                                                val info = state.layoutInfo
                                                val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                                                val stillNearBottom = info.totalItemsCount > 0 &&
                                                    lastVisible >= info.totalItemsCount - 3
                                                if (!state.isScrollInProgress && state.canScrollForward && stillNearBottom) {
                                                    val revealPx = (info.viewportSize.height * 0.45f).coerceAtLeast(1f)
                                                    state.animateScrollBy(revealPx)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    null
                                },
                            )
                        }
                    } else {
                        null
                    }
                },
                onToggle = { key -> collapsed = if (key in collapsed) collapsed - key else collapsed + key },
                content = content,
            )
        }
    }
}

private const val END_OF_LIST_AD_SLOT_KEY = "end_of_list"
private const val MAX_HOME_SECTION_PRELOAD = 2

@Composable
private fun LazyGridItemScope.catalogItemAnimation(): Modifier {
    val motion = MaterialTheme.motionScheme
    return Modifier.animateItem(
        fadeInSpec = motion.defaultEffectsSpec(),
        placementSpec = motion.defaultSpatialSpec(),
        fadeOutSpec = motion.fastEffectsSpec(),
    )
}

private fun LazyGridScope.homeSections(
    sections: List<HomeSection>,
    actions: List<HomeAction>,
    style: ItemListStyle,
    columns: Int,
    gap: Dp,
    collapsed: List<String>,
    adSlotKeys: Set<String>,
    adContent: (@Composable (String) -> Unit)?,
    onToggle: (String) -> Unit,
    content: @Composable (Int, ItemWithCategoriesAndStats, Modifier) -> Unit,
) {
    for (group in sections) {
        val key = group.key
        val count = group.items.size
        if (count == 0) continue
        val expanded = key !in collapsed
        val title: @Composable () -> String = {
            group.category?.name ?: stringResource(R.string.home_catalog_pinned)
        }
        item(key = key, contentType = "section", span = { GridItemSpan(maxLineSpan) }) {
            HomeSectionHeader(title(), expanded, modifier = catalogItemAnimation(), onToggle = { onToggle(key) })
        }
        if (expanded) {
            // 胶囊按批换行和移动，避免给每颗胶囊单独创建动画图层。
            val batch = if (style == ItemListStyle.Capsule) 24 else 1
            items(
                count = (count + batch - 1) / batch,
                key = { "${group.key}_item_${group.items[it * batch].value.item.id}" },
                contentType = { if (batch == 1) "catalog_card" else "capsule_batch" },
            ) { groupIndex ->
                Box(
                    modifier = catalogItemAnimation()
                        .padding(top = if (groupIndex < columns) 0.dp else gap),
                ) {
                    CatalogItemBatch(
                        groupIndex * batch,
                        batch,
                        count,
                        { "${group.key}_item_${group.items[it].value.item.id}" },
                    ) { index ->
                        val entry = group.items[index]
                        content(
                            entry.index,
                            entry.value,
                            if (batch == 1) Modifier.fillMaxWidth() else Modifier,
                        )
                    }
                }
            }
            // 只在组与组之间插入广告；广告后面紧跟下一分组标题（maxLineSpan），Grid 不会留下半行空洞。
            val slotKey = "after_$key"
            if (slotKey in adSlotKeys && adContent != null) {
                item(
                    key = "home_section_ad_$slotKey",
                    contentType = "home_section_banner_ad",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    Box(modifier = Modifier.padding(top = gap)) {
                        adContent(slotKey)
                    }
                }
            }
        }
    }

    if (actions.isNotEmpty()) {
        val actionsExpanded = "home_actions" !in collapsed
        item(key = "home_actions", contentType = "section", span = { GridItemSpan(maxLineSpan) }) {
            HomeSectionHeader(
                title = stringResource(R.string.home_catalog_actions),
                expanded = actionsExpanded,
                modifier = catalogItemAnimation(),
                onToggle = { onToggle("home_actions") },
            )
        }
        if (actionsExpanded) {
            if (style == ItemListStyle.Capsule) {
                item(
                    key = "home_actions_capsule",
                    contentType = "home_actions_capsule",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    Box(modifier = catalogItemAnimation()) {
                        CompactItemGroup(count = actions.size) { index, mod ->
                            val action = actions[index]
                            CompactSetting(
                                title = stringResource(action.title),
                                icon = action.icon(),
                                themeIndex = index,
                                modifier = mod,
                                onClick = action.onClick,
                            )
                        }
                    }
                }
            } else {
                items(count = actions.size, key = { "home_action_${actions[it].title}" }) { index ->
                    val action = actions[index]
                    CompactSetting(
                        title = stringResource(action.title),
                        icon = action.icon(),
                        themeIndex = index,
                        modifier = Modifier.padding(top = if (index < columns) 0.dp else gap),
                        onClick = action.onClick,
                    )
                }
            }
        }
    }

    if (END_OF_LIST_AD_SLOT_KEY in adSlotKeys && adContent != null) {
        item(
            key = "home_section_ad_$END_OF_LIST_AD_SLOT_KEY",
            contentType = "home_section_banner_ad",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            Box(modifier = Modifier.padding(top = gap)) {
                adContent(END_OF_LIST_AD_SLOT_KEY)
            }
        }
    }
}

@Composable
internal fun HomeSectionHeader(
    title: String,
    expanded: Boolean,
    modifier: Modifier,
    onToggle: () -> Unit,
) {
    val rotation = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "HomeSectionArrow",
    )
    val action = stringResource(if (expanded) R.string.home_catalog_collapse else R.string.expand)
    OneBoxSectionHeader(
        title = title,
        titleColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClickLabel = action, onClick = onToggle)
            .semantics { heading() }
            .heightIn(min = 48.dp)
            // 48dp 触控带内文字偏下：标题距上组卡片约 26dp、距本组卡片约 12dp，符合 M3 分组亲密性
            .padding(top = 16.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(action, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(
                Icons.Outlined.LineExpandMore,
                contentDescription = null,
                modifier = Modifier.size(14.dp).graphicsLayer { rotationZ = rotation.value },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
