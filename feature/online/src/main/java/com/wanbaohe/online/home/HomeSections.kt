package com.wanbaohe.online.home

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.PushPin
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCategory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLaunchEntry
import com.t8rin.imagetoolbox.core.resources.icons.line.LineServerModels
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.ads.InlineAdRequest
import com.wanbaohe.ads.rememberInlineAdsGate
import com.wanbaohe.ads.selectBottomAdSlotIndices
import com.wanbaohe.base.ui.card.GenericTonalCard
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.floatingPanelTint
import com.wanbaohe.core.ui.widget.enhanced.isOverlayGlassAvailable
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import kotlinx.coroutines.delay

internal class HomeAction(
    @StringRes val title: Int,
    @StringRes val description: Int,
    val iconName: String,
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
                add(
                    HomeAction(
                        title = R.string.home_create_manual,
                        description = R.string.home_action_desc_create_manual,
                        iconName = "AddCircle",
                        icon = { Icons.Outlined.LineAddCircleOutline },
                        onClick = onManualCreate,
                    )
                )
                if (onAiCreate != null) {
                    add(
                        HomeAction(
                            title = R.string.home_create_with_ai,
                            description = R.string.home_action_desc_create_ai,
                            iconName = "AiChatScreen",
                            icon = { Icons.Outlined.LineAiChat },
                            onClick = onAiCreate,
                        )
                    )
                }
            }
            add(
                HomeAction(
                    title = R.string.reorderable_category,
                    description = R.string.home_action_desc_category,
                    iconName = "Category",
                    icon = { Icons.Outlined.LineCategory },
                    onClick = onManageCategories,
                )
            )
            add(
                HomeAction(
                    title = R.string.profile_item_dispaly,
                    description = R.string.home_action_desc_display,
                    iconName = "Tune",
                    icon = { Icons.Outlined.LineTune },
                    onClick = { navigate(Screen.DisplaySettings) },
                )
            )
            if (listType == ListItemType.NORMAL) {
                add(
                    HomeAction(
                        title = R.string.theme_settings_title,
                        description = R.string.home_action_desc_theme,
                        iconName = "Palette",
                        icon = { Icons.Outlined.LineTheme },
                        onClick = { navigate(Screen.ThemeSettings) },
                    )
                )
                add(
                    HomeAction(
                        title = R.string.profile_start_entry,
                        description = R.string.home_action_desc_start_entry,
                        iconName = "LaunchEntry",
                        icon = { Icons.Outlined.LineLaunchEntry },
                        onClick = { navigate(Screen.StartEntrySettings) },
                    )
                )
            } else if (listType == ListItemType.AGENT || listType == ListItemType.PROMPT) {
                add(
                    HomeAction(
                        title = R.string.profile_item_ai_service_and_models,
                        description = R.string.home_action_desc_ai_service,
                        iconName = "ServerModels",
                        icon = { Icons.Outlined.LineServerModels },
                        onClick = { navigate(Screen.AISettings()) },
                    )
                )
            }
        }
    }
}

/**
 * 首页统一分组容器：胶囊、图标网格、多列卡片共用同一份收起状态与广告门控。
 * - 网格 ↔ 多列在同一 [LazyVerticalGrid] 内保持逐项稳定 key，由 [Modifier.animateItem] 平滑重排；
 * - 网格/多列 ↔ 胶囊因合批粒度（1 vs 24）不同，通过 [AnimatedContent] 做方向性微缩放淡入淡出，
 *   并通过 [LocalSettingsState] 锁定退场视图样式、同步可见分组锚点，避免首项变形与重影叠盖。
 */
@Composable
internal fun HomeSectionGrid(
    listType: ListItemType,
    style: ItemListStyle,
    sections: List<HomeSection>,
    actions: List<HomeAction>,
    recentItems: List<ItemWithCategoriesAndStats> = emptyList(),
    content: @Composable (Int, ItemWithCategoriesAndStats, Modifier, HomeCardRole) -> Unit,
) {
    val gridState = rememberLazyGridState()
    val capsuleState = rememberLazyGridState()
    val isCapsule = style == ItemListStyle.Capsule
    var lastNonCapsuleStyle by remember {
        mutableStateOf(if (isCapsule) ItemListStyle.Grid else style)
    }
    if (!isCapsule) {
        lastNonCapsuleStyle = style
    }
    val activeState = if (isCapsule) capsuleState else gridState
    val hasRecent = recentItems.isNotEmpty()
    val context = LocalContext.current
    var closed by rememberSaveable(listType.id) { mutableStateOf(emptyList<String>()) }
    var opened by rememberSaveable(listType.id) { mutableStateOf(emptyList<String>()) }
    // Never remove catalog entries or change their sort order. Only fold a fully repeated
    // group while its shortcuts are visible, and give an explicit user choice priority.
    val compactShortcuts = LocalSettingsState.current.compactHomeShortcuts
    val folded = remember(sections, closed, opened, style, compactShortcuts) {
        val pinned = sections.firstOrNull()?.takeIf { it.category == null }
        if (!compactShortcuts || style != ItemListStyle.Columns || pinned == null || pinned.key in closed) emptyList()
        else sections.mapNotNull { section ->
            section.key.takeIf {
                section.category != null && it !in opened && it !in closed &&
                    section.items.isNotEmpty() && section.items.all { entry -> entry.value.isPinned }
            }
        }
    }
    val collapsed = remember(closed, folded) { closed + folded }
    val firstKey = sections.firstOrNull()?.key
    var previousKey by remember { mutableStateOf(firstKey) }
    SideEffect {
        // 贴顶时新出现的置顶组应直接可见，离开头部后由稳定 key 保持阅读位置。
        if (previousKey != firstKey && !activeState.isScrollInProgress &&
            activeState.firstVisibleItemIndex == 0 && activeState.firstVisibleItemScrollOffset == 0
        ) {
            activeState.requestScrollToItem(0)
        }
        previousKey = firstKey
    }

    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    val adGate = rememberInlineAdsGate(listType = listType)
    val adConfig = adGate.config
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gap = AppTheme.dimens.contentGap
        val width = (maxWidth - AppTheme.dimens.pageHorizontal * 2).coerceAtLeast(0.dp)
        // 候选槽位按完整分组静态计算（不随个别分组折叠/展开重排），避免折叠某分类时广告位瞬移。
        val adSlotKeys = remember(sections, adGate.enabled, adConfig) {
            if (!adGate.enabled || adConfig == null) {
                emptySet()
            } else {
                val keys = ArrayList<String>()
                val offsets = ArrayList<Int>()
                var cumulative = 0
                for (s in sections) {
                    if (s.items.isEmpty()) continue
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
        val adSlotItemIndices = remember(
            adSlotKeys,
            adGate.enabled,
            style,
            hasRecent,
            recentItems.size,
            sections,
            actions.size,
            collapsed,
        ) {
            if (!adGate.enabled || adSlotKeys.isEmpty()) {
                emptyMap()
            } else {
                computeAdSlotItemIndices(
                    style = style,
                    hasRecent = hasRecent,
                    recentCount = recentItems.size,
                    sections = sections,
                    actionsCount = actions.size,
                    collapsed = collapsed,
                    adSlotKeys = adSlotKeys,
                )
            }
        }
        // 按滚动接近度按需预加载（避开冷启动首帧且绝不为未滑到底部的会话盲目拉取广告，兼顾流畅度与展示率/eCPM）。
        LaunchedEffect(
            adGate.enabled,
            adGate.controller,
            adGate.format,
            adGate.unitId,
            adSlotItemIndices,
            activeState,
            width.value,
        ) {
            val controller = adGate.controller ?: return@LaunchedEffect
            val unitId = adGate.unitId ?: return@LaunchedEffect
            if (!adGate.enabled || adSlotItemIndices.isEmpty() || width.value <= 0f) return@LaunchedEffect
            delay(HOME_AD_PRELOAD_SETTLE_DELAY_MS)
            val formatTag = adGate.format.name.lowercase()
            val preloaded = HashSet<String>(MAX_HOME_SECTION_PRELOAD)
            snapshotFlow {
                val layout = activeState.layoutInfo
                val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
                val visibleCount = layout.visibleItemsInfo.size
                lastVisible to visibleCount
            }.collect { (lastVisible, visibleCount) ->
                if (lastVisible < 0 || preloaded.size >= MAX_HOME_SECTION_PRELOAD) return@collect
                // 仅当距离广告槽 <= 1.5 屏（至少 6 个 grid 项）时触发预加载，滑到可见区前就绪。
                val leadItems = ((visibleCount.coerceAtLeast(4)) * 3 / 2).coerceAtLeast(6)
                for ((slotKey, itemIndex) in adSlotItemIndices) {
                    if (preloaded.size >= MAX_HOME_SECTION_PRELOAD) break
                    if (slotKey in preloaded) continue
                    if (itemIndex - lastVisible <= leadItems) {
                        preloaded.add(slotKey)
                        controller.preload(
                            request = InlineAdRequest(
                                key = "home_${formatTag}_${listType.id}_${unitId}_$slotKey",
                                format = adGate.format,
                                unitId = unitId,
                                widthDp = width.value,
                                heightDp = 150f,
                                showVipPromo = adGate.showVipPromo,
                            ),
                            context = context,
                        )
                    }
                }
            }
        }

        // 在网格/多列与胶囊之间切换时，将目标列表对齐到当前可见分组标题，避免跳丢阅读位置。
        var prevIsCapsule by remember { mutableStateOf(isCapsule) }
        LaunchedEffect(isCapsule) {
            if (prevIsCapsule != isCapsule) {
                val outgoing = if (isCapsule) gridState else capsuleState
                val incoming = if (isCapsule) capsuleState else gridState
                val anchor = resolveVisibleAnchorKey(outgoing, listType, sections)
                val targetIndex = findAnchorIndex(
                    anchorKey = anchor,
                    listType = listType,
                    style = style,
                    hasRecent = hasRecent,
                    recentCount = recentItems.size,
                    sections = sections,
                    actionsCount = actions.size,
                    collapsed = collapsed,
                    adSlotKeys = adSlotKeys,
                    hasAds = adGate.enabled && adGate.controller != null && adGate.unitId != null,
                )
                incoming.scrollToItem(targetIndex)
                prevIsCapsule = isCapsule
            }
        }

        val motion = MaterialTheme.motionScheme
        val baseSettings = LocalSettingsState.current
        AnimatedContent(
            targetState = isCapsule,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                if (targetState) {
                    // 网格/多列 -> 胶囊：旧卡片轻度收拢淡出，新胶囊微缩落位
                    (fadeIn(motion.defaultEffectsSpec()) +
                        scaleIn(initialScale = 1.03f, animationSpec = motion.defaultSpatialSpec()))
                        .togetherWith(
                            fadeOut(motion.fastEffectsSpec()) +
                                scaleOut(targetScale = 0.96f, animationSpec = motion.fastSpatialSpec()),
                        )
                        .using(SizeTransform(clip = false))
                } else {
                    // 胶囊 -> 网格/多列：旧胶囊微扩淡出，新卡片轻盈舒展进入
                    (fadeIn(motion.defaultEffectsSpec()) +
                        scaleIn(initialScale = 0.96f, animationSpec = motion.defaultSpatialSpec()))
                        .togetherWith(
                            fadeOut(motion.fastEffectsSpec()) +
                                scaleOut(targetScale = 1.03f, animationSpec = motion.fastSpatialSpec()),
                        )
                        .using(SizeTransform(clip = false))
                }
            },
            label = "HomeCatalogStyleTransition",
        ) { capsuleMode ->
            val paneStyle = if (capsuleMode) ItemListStyle.Capsule else lastNonCapsuleStyle
            val paneState = if (capsuleMode) capsuleState else gridState
            val gridSpec = itemGridSpec(paneStyle, maxWidth)
            val columns = gridSpec.columnCount
            val scopedSettings = remember(baseSettings, paneStyle) {
                if (baseSettings.itemListStyle == paneStyle) {
                    baseSettings
                } else {
                    baseSettings.copy(itemListStyle = paneStyle)
                }
            }
            CompositionLocalProvider(LocalSettingsState provides scopedSettings) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = paneState,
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
                        item(
                            key = "home_section_recent_header_${listType.id}",
                            contentType = "section",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            HomeRecentSectionHeader(
                                modifier = catalogItemAnimation(),
                                topPadding = 0.dp,
                            )
                        }
                        when (paneStyle) {
                            ItemListStyle.Capsule -> item(
                                key = "home_recent_capsule_${listType.id}",
                                contentType = "home_recent_capsule",
                                span = { GridItemSpan(maxLineSpan) },
                            ) {
                                Box(modifier = catalogItemAnimation()) {
                                    CompactItemGroup(count = recentItems.size) { index, _ ->
                                        content(index, recentItems[index], Modifier, HomeCardRole.Catalog)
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
                                        compact = compactShortcuts,
                                        cardWidth = gridSpec.columnWidth.coerceAtLeast(120.dp),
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
                                    content(index, recentItems[index], Modifier.fillMaxWidth(), HomeCardRole.Catalog)
                                }
                            }
                        }
                    }
                    homeSections(
                        sections = sections,
                        actions = actions,
                        compactFirstHeader = !hasRecent,
                        style = paneStyle,
                        columns = columns,
                        gap = gap,
                        collapsed = collapsed,
                        adSlotKeys = adSlotKeys,
                        adContent = run {
                            val controller = adGate.controller
                            val unitId = adGate.unitId
                            val formatTag = adGate.format.name.lowercase()
                            if (adGate.enabled && controller != null && unitId != null) {
                                { slotKey: String ->
                                    controller.Render(
                                        request = InlineAdRequest(
                                            key = "home_${formatTag}_${listType.id}_${unitId}_$slotKey",
                                            format = adGate.format,
                                            unitId = unitId,
                                            widthDp = width.value,
                                            heightDp = 150f,
                                            showVipPromo = adGate.showVipPromo,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            } else {
                                null
                            }
                        },
                        compactShortcuts = compactShortcuts,
                        folded = folded,
                        onToggle = { key ->
                            if (key in collapsed) {
                                closed = closed - key
                                opened = opened + key
                            } else {
                                opened = opened - key
                                closed = closed + key
                            }
                        },
                        content = content,
                    )
                }
            }
        }

        // 一次性非阻断微胶囊：帮新老用户优雅建立「长按卡片」心智，绝不与首启外观弹窗或机器人欢迎气泡撞车。
        HomeCardLongPressHintPill(
            listType = listType,
            isScrollInProgress = activeState.isScrollInProgress,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 14.dp),
        )
    }
}

@Composable
private fun HomeCardLongPressHintPill(
    listType: ListItemType,
    isScrollInProgress: Boolean,
    modifier: Modifier = Modifier,
) {
    val onboardingVersion by AppSharedStorage.onboardingAppearanceVersion.collectAsState()
    val hintFlags by AppSharedStorage.onboardingHintFlags.collectAsState()
    val appearanceDone = onboardingVersion >= AppSharedStorage.CURRENT_ONBOARDING_APPEARANCE_VERSION
    val cardLongPressHintShown = (hintFlags and AppSharedStorage.ONBOARDING_HINT_CARD_LONG_PRESS) != 0
    var startedDuringOnboarding by remember { mutableStateOf(!appearanceDone) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(listType, appearanceDone) {
        if (listType != ListItemType.NORMAL || !appearanceDone) {
            visible = false
            return@LaunchedEffect
        }
        if (AppSharedStorage.hasOnboardingHintShown(AppSharedStorage.ONBOARDING_HINT_CARD_LONG_PRESS)) {
            return@LaunchedEffect
        }
        val delayMs = if (startedDuringOnboarding && !AppSharedStorage.loadIsDisableRobot()) {
            LONG_PRESS_HINT_AFTER_ROBOT_DELAY_MS
        } else {
            LONG_PRESS_HINT_INITIAL_DELAY_MS
        }
        delay(delayMs)
        if (AppSharedStorage.hasOnboardingHintShown(AppSharedStorage.ONBOARDING_HINT_CARD_LONG_PRESS)) {
            return@LaunchedEffect
        }
        visible = true
        try {
            delay(LONG_PRESS_HINT_DURATION_MS)
        } finally {
            visible = false
            AppSharedStorage.markOnboardingHintShown(AppSharedStorage.ONBOARDING_HINT_CARD_LONG_PRESS)
        }
    }

    LaunchedEffect(visible, isScrollInProgress, cardLongPressHintShown) {
        if (visible && (isScrollInProgress || cardLongPressHintShown)) {
            visible = false
            AppSharedStorage.markOnboardingHintShown(AppSharedStorage.ONBOARDING_HINT_CARD_LONG_PRESS)
        }
    }

    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(motion.defaultEffectsSpec()) +
            slideInVertically(
                animationSpec = motion.defaultSpatialSpec(),
                initialOffsetY = { it / 2 },
            ),
        exit = fadeOut(motion.fastEffectsSpec()) +
            slideOutVertically(
                animationSpec = motion.fastSpatialSpec(),
                targetOffsetY = { it / 3 },
            ),
    ) {
        val pillShape = ThemeCorners(50)
        val glass = isOverlayGlassAvailable()
        val containerColor = MaterialTheme.colorScheme.surfaceContainer
        Surface(
            shape = pillShape,
            color = if (glass) androidx.compose.ui.graphics.Color.Transparent else containerColor,
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier
                    .then(
                        if (glass) Modifier.floatingPanelTint(pillShape, containerColor) else Modifier
                    )
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                )
                Text(
                    text = stringResource(R.string.home_card_long_press_pill_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f),
                    maxLines = 1,
                )
            }
        }
    }
}

private fun resolveVisibleAnchorKey(
    state: LazyGridState,
    listType: ListItemType,
    sections: List<HomeSection>,
): String? {
    if (state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0) return null
    val key = state.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? String ?: return null
    val recentHeaderKey = "home_section_recent_header_${listType.id}"
    if (key == recentHeaderKey || key.startsWith("home_recent_")) return recentHeaderKey
    if (key == "home_actions" || key.startsWith("home_action")) return "home_actions"
    if (key == "home_section_ad_$END_OF_LIST_AD_SLOT_KEY") return key
    for (s in sections) {
        if (key == s.key || key.startsWith("${s.key}_item_") || key == "home_section_ad_after_${s.key}") {
            return s.key
        }
    }
    return null
}

private fun findAnchorIndex(
    anchorKey: String?,
    listType: ListItemType,
    style: ItemListStyle,
    hasRecent: Boolean,
    recentCount: Int,
    sections: List<HomeSection>,
    actionsCount: Int,
    collapsed: List<String>,
    adSlotKeys: Set<String>,
    hasAds: Boolean,
): Int {
    if (anchorKey == null) return 0
    var idx = 0
    if (hasRecent) {
        val recentHeaderKey = "home_section_recent_header_${listType.id}"
        if (anchorKey == recentHeaderKey) return idx
        idx++
        idx += when (style) {
            ItemListStyle.Capsule, ItemListStyle.Columns -> 1
            ItemListStyle.Grid -> recentCount
        }
    }
    val batch = if (style == ItemListStyle.Capsule) 24 else 1
    for (s in sections) {
        val count = s.items.size
        if (count == 0) continue
        if (anchorKey == s.key) return idx
        idx++
        if (s.key !in collapsed) {
            idx += (count + batch - 1) / batch
            if (hasAds && "after_${s.key}" in adSlotKeys) idx++
        }
    }
    if (actionsCount > 0) {
        if (anchorKey == "home_actions") return idx
        idx++
        if ("home_actions" !in collapsed) {
            idx += if (style == ItemListStyle.Capsule) 1 else actionsCount
        }
    }
    if (hasAds && END_OF_LIST_AD_SLOT_KEY in adSlotKeys) {
        if (anchorKey == "home_section_ad_$END_OF_LIST_AD_SLOT_KEY") return idx
    }
    return 0
}

private fun computeAdSlotItemIndices(
    style: ItemListStyle,
    hasRecent: Boolean,
    recentCount: Int,
    sections: List<HomeSection>,
    actionsCount: Int,
    collapsed: List<String>,
    adSlotKeys: Set<String>,
): Map<String, Int> {
    val result = LinkedHashMap<String, Int>(adSlotKeys.size)
    var idx = 0
    if (hasRecent) {
        idx++
        idx += when (style) {
            ItemListStyle.Capsule, ItemListStyle.Columns -> 1
            ItemListStyle.Grid -> recentCount
        }
    }
    val batch = if (style == ItemListStyle.Capsule) 24 else 1
    for (s in sections) {
        val count = s.items.size
        if (count == 0) continue
        idx++
        if (s.key !in collapsed) {
            idx += (count + batch - 1) / batch
            val slotKey = "after_${s.key}"
            if (slotKey in adSlotKeys) {
                result[slotKey] = idx
                idx++
            }
        }
    }
    if (actionsCount > 0) {
        idx++
        if ("home_actions" !in collapsed) {
            idx += if (style == ItemListStyle.Capsule) 1 else actionsCount
        }
    }
    if (END_OF_LIST_AD_SLOT_KEY in adSlotKeys) {
        result[END_OF_LIST_AD_SLOT_KEY] = idx
    }
    return result
}

private const val END_OF_LIST_AD_SLOT_KEY = "end_of_list"
private const val MAX_HOME_SECTION_PRELOAD = 2
private const val HOME_AD_PRELOAD_SETTLE_DELAY_MS = 1_200L
private const val LONG_PRESS_HINT_INITIAL_DELAY_MS = 1_200L
private const val LONG_PRESS_HINT_AFTER_ROBOT_DELAY_MS = 7_200L
private const val LONG_PRESS_HINT_DURATION_MS = 4_500L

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
    compactFirstHeader: Boolean,
    style: ItemListStyle,
    columns: Int,
    gap: Dp,
    collapsed: List<String>,
    adSlotKeys: Set<String>,
    adContent: (@Composable (String) -> Unit)?,
    compactShortcuts: Boolean,
    folded: List<String>,
    onToggle: (String) -> Unit,
    content: @Composable (Int, ItemWithCategoriesAndStats, Modifier, HomeCardRole) -> Unit,
) {
    var isFirstGroup = true
    for (group in sections) {
        val key = group.key
        val count = group.items.size
        if (count == 0) continue
        val headerTopPadding = if (compactFirstHeader && isFirstGroup) 4.dp else gap
        val role = if (compactShortcuts && group.category == null && style == ItemListStyle.Columns) {
            HomeCardRole.Pinned
        } else HomeCardRole.Catalog
        isFirstGroup = false
        val expanded = key !in collapsed
        val title: @Composable () -> String = {
            group.category?.name ?: stringResource(R.string.home_catalog_pinned)
        }
        item(key = key, contentType = "section", span = { GridItemSpan(maxLineSpan) }) {
            HomeSectionHeader(
                title(),
                expanded,
                modifier = catalogItemAnimation(),
                onToggle = { onToggle(key) },
                topPadding = headerTopPadding,
                allPinned = key in folded,
            )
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
                            role,
                        )
                    }
                }
            }
            // 只在组与组之间插入广告；广告后面紧跟下一分组标题（maxLineSpan），Grid 不会留下半行空洞。
            val slotKey = "after_$key"
            if (slotKey in adSlotKeys && adContent != null) {
                item(
                    key = "home_section_ad_$slotKey",
                    contentType = "home_section_inline_ad",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    Box(modifier = catalogItemAnimation().padding(top = gap + 4.dp)) {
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
            when (style) {
                ItemListStyle.Capsule -> item(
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
                ItemListStyle.Columns -> items(
                    count = actions.size,
                    key = { "home_action_${actions[it].title}" },
                    contentType = { "home_action_card" },
                ) { index ->
                    val action = actions[index]
                    Box(
                        modifier = catalogItemAnimation()
                            .padding(top = if (index < columns) 0.dp else gap),
                    ) {
                        GenericTonalCard(
                            id = action.title,
                            palette = TonalCardPaletteDefaults.forIndex(index),
                            title = stringResource(action.title),
                            description = stringResource(action.description),
                            iconName = action.iconName,
                            maxTitleLines = 2,
                            onClick = action.onClick,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                ItemListStyle.Grid -> items(count = actions.size, key = { "home_action_${actions[it].title}" }) { index ->
                    val action = actions[index]
                    CompactSetting(
                        title = stringResource(action.title),
                        icon = action.icon(),
                        themeIndex = index,
                        modifier = catalogItemAnimation()
                            .padding(top = if (index < columns) 0.dp else gap),
                        onClick = action.onClick,
                    )
                }
            }
        }
    }

    if (END_OF_LIST_AD_SLOT_KEY in adSlotKeys && adContent != null) {
        item(
            key = "home_section_ad_$END_OF_LIST_AD_SLOT_KEY",
            contentType = "home_section_inline_ad",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            Box(modifier = catalogItemAnimation().padding(top = gap + 4.dp, bottom = 12.dp)) {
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
    topPadding: Dp = 16.dp,
    allPinned: Boolean = false,
) {
    val rotation = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "HomeSectionArrow",
    )
    val action = stringResource(if (expanded) R.string.home_catalog_collapse else R.string.expand)
    val trailingColor = MaterialTheme.colorScheme.primary
    OneBoxSectionHeader(
        title = title,
        titleColor = if (allPinned) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .padding(top = topPadding)
            .heightIn(min = 44.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClickLabel = action, onClick = onToggle)
            .padding(horizontal = 2.dp)
            .semantics { heading() },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (allPinned) stringResource(R.string.home_catalog_all_pinned) else action,
                style = MaterialTheme.typography.labelMedium,
                color = trailingColor,
            )
            Icon(
                Icons.Outlined.LineExpandMore,
                contentDescription = null,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize).graphicsLayer { rotationZ = rotation.value },
                tint = trailingColor,
            )
        }
    }
}
