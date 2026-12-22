package com.wanbaohe.online.home

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.CompactSetting
import com.shifenmiao.core.R
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.model.ListItemType
import com.shifenmiao.common.components.compactGridColumns
import com.shifenmiao.online.ui.CatalogItemBatch
import com.shifenmiao.online.ui.itemGridContentPadding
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
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader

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

// 分组含跨行标题和动态增减的内容。使用规则网格，避免瀑布流按列保留过期索引。
@Composable
internal fun HomeSectionGrid(
    listType: ListItemType,
    style: ItemListStyle,
    sections: List<HomeSection>,
    actions: List<HomeAction>,
    content: @Composable (Int, ItemWithCategoriesAndStats) -> Unit,
) {
    val state = rememberLazyGridState()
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gap = AppTheme.dimens.contentGap
        val width = (maxWidth - AppTheme.dimens.pageHorizontal * 2).coerceAtLeast(0.dp)
        val columns = if (style == ItemListStyle.Capsule) 1 else compactGridColumns(width, gap)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = state,
            cacheWindow = cacheWindow,
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
            contentPadding = itemGridContentPadding(),
        ) {
            homeSections(
                sections = sections,
                actions = actions,
                style = style,
                collapsed = collapsed,
                onToggle = { key -> collapsed = if (key in collapsed) collapsed - key else collapsed + key },
                content = content,
            )
        }
    }
}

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
    collapsed: List<String>,
    onToggle: (String) -> Unit,
    content: @Composable (Int, ItemWithCategoriesAndStats) -> Unit,
) {
    fun section(
        key: String,
        count: Int,
        title: @Composable () -> String,
        itemKey: (Int) -> String,
        itemContent: @Composable (Int) -> Unit,
    ) {
        if (count == 0) return
        val expanded = key !in collapsed
        item(key = key, contentType = "section", span = { GridItemSpan(maxLineSpan) }) {
            HomeSectionHeader(title(), expanded, modifier = catalogItemAnimation(), onToggle = { onToggle(key) })
        }
        if (expanded) {
            // 胶囊按批换行和移动，避免给每颗胶囊单独创建动画图层。
            val batch = if (style == ItemListStyle.Capsule) 24 else 1
            items(
                count = (count + batch - 1) / batch,
                key = { itemKey(it * batch) },
                contentType = { style },
            ) { group ->
                Box(modifier = catalogItemAnimation()) {
                    CatalogItemBatch(group * batch, batch, count, itemKey, itemContent)
                }
            }
        }
    }

    for (group in sections) {
        section(
            key = group.key,
            count = group.items.size,
            title = { group.category?.name ?: stringResource(R.string.home_catalog_pinned) },
            itemKey = { "${group.key}_item_${group.items[it].value.item.id}" },
        ) { index ->
            val entry = group.items[index]
            content(entry.index, entry.value)
        }
    }
    section(
        key = "home_actions",
        count = actions.size,
        title = { stringResource(R.string.home_catalog_actions) },
        itemKey = { "home_action_${actions[it].title}" },
    ) { index ->
        val action = actions[index]
        CompactSetting(
            title = stringResource(action.title),
            icon = action.icon(),
            themeIndex = index,
            modifier = Modifier,
            onClick = action.onClick,
        )
    }
}

@Composable
private fun HomeSectionHeader(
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
            .padding(horizontal = 10.dp, vertical = 4.dp),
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
