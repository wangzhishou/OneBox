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

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.GenericScrollableTabRow
import com.shifenmiao.model.HomeTabKey
import com.shifenmiao.model.ListItemType
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilterAlt
import kotlinx.coroutines.CoroutineScope
import com.shifenmiao.core.R as CoreR

sealed interface HomeTabKind {
    data object Text : HomeTabKind
    data class ListByType(val listType: ListItemType) : HomeTabKind
    data class Blog(val blogType: Int) : HomeTabKind
}

data class HomeTab(
    val key: HomeTabKey,
    @StringRes val titleRes: Int,
    val kind: HomeTabKind,
    /** 该 tab 下方是否有二级分类 chip 行；玩法页没有分类数据，不显示漏斗入口。 */
    val hasCategoryFilter: Boolean = true,
)

data class ChipFilter(
    val categoryId: Int?,
    val name: String,
    /** 分类的 Strapi v5 documentId；同步过滤传它（本地自增 id 不是服务端 id）。 */
    val documentId: String? = null,
)

internal val homeTabs: List<HomeTab> = listOf(
    HomeTab(
        key = HomeTabKey.TEXT,
        titleRes = CoreR.string.daily_tab_title,
        kind = HomeTabKind.Text,
        hasCategoryFilter = false,
    ),
    HomeTab(
        key = HomeTabKey.APP,
        titleRes = CoreR.string.home_tab_tools,
        kind = HomeTabKind.ListByType(ListItemType.NORMAL),
    ),
    HomeTab(
        key = HomeTabKey.AGENT,
        titleRes = CoreR.string.type_agent,
        kind = HomeTabKind.ListByType(ListItemType.AGENT),
    ),
    HomeTab(
        key = HomeTabKey.PROMPT,
        titleRes = CoreR.string.type_prompt,
        kind = HomeTabKind.ListByType(ListItemType.PROMPT),
    ),
    HomeTab(
        key = HomeTabKey.WEB,
        titleRes = CoreR.string.home_tab_web_title,
        kind = HomeTabKind.ListByType(ListItemType.HTML),
    ),
    HomeTab(
        key = HomeTabKey.BLOG,
        titleRes = CoreR.string.playground,
        kind = HomeTabKind.Blog(blogType = 2),
        hasCategoryFilter = false,
    ),
)

@Composable
fun HomeTabRow(
    pagerState: PagerState,
    tabs: List<HomeTab>,
    coroutineScope: CoroutineScope,
    onToggleCategoryFilter: () -> Unit,
    filterExpanded: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    GenericScrollableTabRow(
        pagerState = pagerState,
        items = tabs,
        coroutineScope = coroutineScope,
        indicatorHeight = 32.dp,
        trailingContent = trailingContent,
        modifier = Modifier.padding(end = AppTheme.dimens.pageHorizontal),
        edgePadding = AppTheme.dimens.pageHorizontal,
        indicatorShape = MaterialTheme.shapes.large,
        getTitle = { tab -> stringResource(id = tab.titleRes) },
        onReselectCurrentTab = onToggleCategoryFilter,
        getSelectedTrailingIcon = { tab ->
            if (tab.hasCategoryFilter) Icons.Outlined.LineFilterAlt else null
        },
        selectedTrailingIconContentDescription = stringResource(CoreR.string.home_category_filter),
        selectedTrailingIconTintAlpha = if (filterExpanded) 1f else 0.55f,
    )
}
