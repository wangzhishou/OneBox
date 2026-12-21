package com.wanbaohe.online.home

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.shifenmiao.online.ui.catalogItems
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCategory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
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

internal fun LazyStaggeredGridScope.homeSections(
    sections: List<HomeSection>,
    actions: List<HomeAction>,
    style: ItemListStyle,
    collapsed: List<String>,
    onToggle: (String) -> Unit,
    content: @Composable LazyStaggeredGridItemScope.(Int, ItemWithCategoriesAndStats) -> Unit,
) {
    fun section(
        key: String,
        count: Int,
        title: @Composable () -> String,
        itemKey: (Int) -> String,
        itemContent: @Composable LazyStaggeredGridItemScope.(Int) -> Unit,
    ) {
        if (count == 0) return
        val expanded = key !in collapsed
        item(key = key, contentType = "section", span = StaggeredGridItemSpan.FullLine) {
            HomeSectionHeader(title(), expanded, onToggle = { onToggle(key) })
        }
        if (expanded) {
            catalogItems(
                count = count,
                capsuleBatchSize = 24,
                style = style,
                itemKey = itemKey,
                content = itemContent,
            )
        }
    }

    for (group in sections) {
        section(
            key = group.key,
            count = group.items.size,
            title = { group.category?.name ?: stringResource(R.string.home_catalog_pinned) },
            itemKey = { "home_item_${group.items[it].item.id}" },
        ) { index -> content(index, group.items[index]) }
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
private fun HomeSectionHeader(title: String, expanded: Boolean, onToggle: () -> Unit) {
    val action = stringResource(if (expanded) R.string.home_catalog_collapse else R.string.expand)
    OneBoxSectionHeader(
        title = title,
        titleColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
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
            Text(action, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Icon(
                if (expanded) Icons.Outlined.LineExpandLess else Icons.Outlined.LineExpandMore,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
