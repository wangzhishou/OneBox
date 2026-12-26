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

package com.shifenmiao.online.screen

import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import com.shifenmiao.common.components.comments.CommentsHost
import com.shifenmiao.model.HomeTabKey
import com.shifenmiao.model.ListItemType
import com.shifenmiao.online.component.ItemListComponent
import com.shifenmiao.online.component.PlaygroundComponent
import com.t8rin.imagetoolbox.core.domain.performance.StartupTrace

@Composable
fun HomeContent(
    itemListComponent: ItemListComponent,
    playgroundComponent: PlaygroundComponent,
    onAiCreate: () -> Unit = {},
    initialTab: HomeTabKey? = null,
    dailyTabContent: (@Composable () -> Unit)? = null,
    selectTabRequest: Pair<Int, HomeTabKey>? = null,
    onActiveTabSupportsDensityChange: (Boolean) -> Unit = {},
) {
    val pagerState = rememberPagerState(
        initialPage = homeTabs.indexOfFirst { it.key == (initialTab ?: HomeTabKey.APP) }
            .coerceAtLeast(0),
        pageCount = { homeTabs.size },
    )
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage) {
        val page = pagerState.currentPage
        onActiveTabSupportsDensityChange(homeTabs.getOrNull(page)?.kind is HomeTabKind.ListByType)
    }

    LaunchedEffect(selectTabRequest) {
        val targetKey = selectTabRequest?.second ?: return@LaunchedEffect
        val targetIdx = homeTabs.indexOfFirst { it.key == targetKey }
        if (targetIdx >= 0 && targetIdx != pagerState.currentPage) {
            pagerState.animateScrollToPage(targetIdx)
        }
    }

    val showFilters = LocalSettingsState.current.itemListStyle == ItemListStyle.Columns
    var expandedFilterTabs by rememberSaveable { mutableStateOf(emptyList<Int>()) }

    fun setFilterExpanded(page: Int, expanded: Boolean) {
        if (expanded == (page in expandedFilterTabs)) return
        expandedFilterTabs = if (expanded) expandedFilterTabs + page else expandedFilterTabs - page
    }

    LaunchedEffect(Unit) {
        StartupTrace.markOnce("home_content_composed", "HomeContent.composed")
    }

    HomeTabRow(
        pagerState = pagerState,
        tabs = homeTabs,
        coroutineScope = coroutineScope,
        onToggleCategoryFilter = if (showFilters) {
            {
                val page = pagerState.currentPage
                setFilterExpanded(page, page !in expandedFilterTabs)
            }
        } else null,
        filterExpanded = pagerState.currentPage in expandedFilterTabs,
    )

    HorizontalPager(
        verticalAlignment = androidx.compose.ui.Alignment.Top,
        modifier = Modifier.fillMaxSize(),
        state = pagerState,
        // 默认 Pager 会预合成相邻页面；这里只合成当前可见的 6 个分类之一。
        beyondViewportPageCount = 0,
    ) { index ->
        when (val kind = homeTabs[index].kind) {
            HomeTabKind.Text -> {
                if (dailyTabContent != null) {
                    dailyTabContent()
                } else {
                    PagingDataItemScreen(
                        modifier = Modifier.fillMaxSize(),
                        itemListComponent = itemListComponent,
                        listType = ListItemType.NOTE,
                        onAiCreate = onAiCreate,
                        chipsExpanded = showFilters && index in expandedFilterTabs,
                        onChipsExpandedChange = { expanded -> setFilterExpanded(index, expanded) },
                    )
                }
            }
            is HomeTabKind.ListByType -> PagingDataItemScreen(
                modifier = Modifier.fillMaxSize(),
                itemListComponent = itemListComponent,
                listType = kind.listType,
                onAiCreate = onAiCreate,
                chipsExpanded = showFilters && index in expandedFilterTabs,
                onChipsExpandedChange = { expanded -> setFilterExpanded(index, expanded) },
            )
            is HomeTabKind.Blog -> PlaygroundScreen(
                playgroundComponent = playgroundComponent,
            )
        }
    }

    // 评论浮动层: 整个首页只挂这一个宿主.
    //
    // 之前它挂在 Pager 每一页的 ItemGrid 里, 而所有页共享同一个 ItemListComponent
    // (同一个 commentsSlot). 页面切换时 Compose 会同时合成相邻两页 (手势 / 动画期间
    // 还可能更久), 于是同一个 child 被两处渲染 → 每处都创建一个全屏 PopupLayout →
    // 一次点击弹出多层评论浮动层. 宿主体积小, 提到 Pager 外层后与页数彻底解耦.
    val commentsSlot by itemListComponent.commentsSlot.subscribeAsState()
    commentsSlot.child?.instance?.let { child ->
        CommentsHost(
            component = child.component,
            onDismissed = { itemListComponent.dismissComments(child.component) },
        )
    }
}
