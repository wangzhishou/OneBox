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

package com.wanbaohe.bookkeeping.screen.sheet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCategory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.wanbaohe.bookkeeping.R
import com.wanbaohe.bookkeeping.model.CategoriesGrouped
import com.wanbaohe.bookkeeping.screen.util.bookkeepingCategoryIcon
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.coloredGlass
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader

/**
 * 分类筛选/选择底部弹出表单：图标 + 分类名，玻璃色块无描边。
 */
@Composable
internal fun CategoryPickerSheet(
    title: String,
    grouped: CategoriesGrouped,
    showAllOption: Boolean = true,
    onSelectAll: () -> Unit,
    onSelectCategory: (id: String, name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = true,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TopAppBarDefaults.TopAppBarExpandedHeight),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp),
                ) {
                    Icon(Icons.Outlined.LineClose, contentDescription = stringResource(R.string.bookkeeping_close))
                }
            }
        },
        onDismiss = { if (!it) onDismiss() },
        sheetContent = {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 84.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 20.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showAllOption) {
                    item(key = "header_all", span = { GridItemSpan(maxLineSpan) }) {
                        CategorySectionHeader(title = stringResource(R.string.bookkeeping_filter_all))
                    }
                    item(key = "cell_all") {
                        CategoryCell(
                            name = stringResource(R.string.bookkeeping_filter_all),
                            icon = Icons.Outlined.LineCategory,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = onSelectAll,
                        )
                    }
                }

                if (grouped.expense.isNotEmpty()) {
                    item(key = "header_expense", span = { GridItemSpan(maxLineSpan) }) {
                        CategorySectionHeader(title = stringResource(R.string.bookkeeping_expense))
                    }
                    items(
                        items = grouped.expense,
                        key = { "exp_${it.id}" },
                        contentType = { "category_cell" },
                    ) { cat ->
                        CategoryCell(
                            name = cat.name,
                            icon = bookkeepingCategoryIcon(cat.iconKey),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = { onSelectCategory(cat.id, cat.name) },
                        )
                    }
                }

                if (grouped.income.isNotEmpty()) {
                    item(key = "header_income", span = { GridItemSpan(maxLineSpan) }) {
                        CategorySectionHeader(title = stringResource(R.string.bookkeeping_income))
                    }
                    items(
                        items = grouped.income,
                        key = { "inc_${it.id}" },
                        contentType = { "category_cell" },
                    ) { cat ->
                        CategoryCell(
                            name = cat.name,
                            icon = bookkeepingCategoryIcon(cat.iconKey),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = { onSelectCategory(cat.id, cat.name) },
                        )
                    }
                }

                if (grouped.excluded.isNotEmpty()) {
                    item(key = "header_excluded", span = { GridItemSpan(maxLineSpan) }) {
                        CategorySectionHeader(title = stringResource(R.string.bookkeeping_excluded))
                    }
                    items(
                        items = grouped.excluded,
                        key = { "exc_${it.id}" },
                        contentType = { "category_cell" },
                    ) { cat ->
                        CategoryCell(
                            name = cat.name,
                            icon = bookkeepingCategoryIcon(cat.iconKey),
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = { onSelectCategory(cat.id, cat.name) },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun CategorySectionHeader(title: String) {
    OneBoxSectionHeader(
        title = title,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
    )
}

@Composable
private fun CategoryCell(
    name: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val shape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(shape)
            .coloredGlass(
                color = containerColor,
                style = GlassStyle.Thin,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
