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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen

/** 「最近常用」分组标题：与分类分组共用同一 Header 与收起/展开交互，右侧箭头直达最近访问页。 */
@Composable
internal fun HomeRecentSectionHeader(
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    topPadding: Dp = 16.dp,
) {
    val navigate = LocalOnNavigate.current
    HomeSectionHeader(
        title = stringResource(CoreR.string.home_recent_ribbon_title),
        expanded = expanded,
        modifier = modifier,
        onToggle = onToggle,
        topPadding = topPadding,
        onMoreClick = { navigate(Screen.RecentActivity()) },
    )
}

/** 多列模式下的横滑卡片区（最近常用）：固定列宽，逐项复用下方标准卡片。 */
@Composable
internal fun HomeHorizontalCardsRow(
    items: List<ItemWithCategoriesAndStats>,
    cardWidth: Dp,
    content: @Composable (Int, ItemWithCategoriesAndStats, Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.contentGap),
        contentPadding = PaddingValues(end = 4.dp),
    ) {
        itemsIndexed(
            items = items,
            key = { _, row -> "${row.item.id}" },
            contentType = { _, _ -> "horizontal_card" },
        ) { index, row ->
            content(index, row, Modifier.width(cardWidth))
        }
    }
}
