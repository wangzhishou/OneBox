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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.compactGridColumns
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader

/** 「最近使用」分组标题：不可折叠，整行点击（含右侧箭头）跳转「最近访问」页。 */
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
            .padding(horizontal = 12.dp)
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

/** 多列模式下「最近使用」仍按标准网格样式（Grid）排布，复用全局网格卡片与列距。 */
@Composable
internal fun HomeRecentGrid(
    items: List<ItemWithCategoriesAndStats>,
    content: @Composable (Int, ItemWithCategoriesAndStats, Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val baseSettings = LocalSettingsState.current
    val gridSettings = remember(baseSettings) {
        if (baseSettings.itemListStyle == ItemListStyle.Grid) {
            baseSettings
        } else {
            baseSettings.copy(itemListStyle = ItemListStyle.Grid)
        }
    }
    val gap = AppTheme.dimens.contentGap
    CompositionLocalProvider(LocalSettingsState provides gridSettings) {
        BoxWithConstraints(modifier.fillMaxWidth()) {
            val columns = compactGridColumns(maxWidth, gap)
            val cellWidth = ((maxWidth + gap) / columns - gap).coerceAtLeast(0.dp)
            val cellModifier = Modifier.width(cellWidth)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                for (start in items.indices step columns) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        for (index in start until minOf(start + columns, items.size)) {
                            content(index, items[index], cellModifier)
                        }
                    }
                }
            }
        }
    }
}
