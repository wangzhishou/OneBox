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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader

/** 「最近常用」分组标题：不可折叠，整行点击（含右侧箭头）跳转「最近访问」页。 */
@Composable
internal fun HomeRecentSectionHeader(
    modifier: Modifier = Modifier,
    topPadding: Dp = 16.dp,
) {
    val navigate = LocalOnNavigate.current
    val action = stringResource(CoreR.string.recent_activity_title)
    OneBoxSectionHeader(
        title = stringResource(CoreR.string.home_recent_ribbon_title),
        titleColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .padding(top = topPadding)
            .heightIn(min = 44.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClickLabel = action, onClick = { navigate(Screen.RecentActivity()) })
            .padding(horizontal = 8.dp)
            .semantics { heading() },
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(CoreR.string.see_all),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    Icons.Outlined.LineKeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        },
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
