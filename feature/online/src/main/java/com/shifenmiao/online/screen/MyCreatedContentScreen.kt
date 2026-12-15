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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.DeleteConfirmDialog
import com.wanbaohe.base.ui.card.PlaceholderCard
import com.shifenmiao.common.components.LocalArticleCard
import com.shifenmiao.common.handle.HandleEvent
import com.shifenmiao.common.handle.ItemResourceResolver
import com.shifenmiao.core.R
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.online.component.ItemListComponent
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun MyCreatedContentScreen(
    itemListComponent: ItemListComponent,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(itemListComponent) {
        itemListComponent.ensureMyCreatedItemsObserved()
    }

    val articleItems by itemListComponent.myArticleItems.collectAsState()
    val showDeleteDialog = remember { mutableStateOf(false) }
    val deleteTarget = remember { mutableStateOf<ItemWithCategoriesAndStats?>(null) }
    val onNavigate = LocalOnNavigate.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        cacheWindow = cacheWindow,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = AppTheme.dimens.pageHorizontal,
            end = AppTheme.dimens.pageHorizontal,
            top = 12.dp,
            bottom = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        if (articleItems.isNotEmpty()) {
            itemsIndexed(
                items = articleItems,
                key = { _, item -> "my_article_${item.item.id}" },
                contentType = { _, _ -> "local_article" },
            ) { index, item ->
                LocalArticleCard(
                    item = item,
                    themeIndex = index,
                    onClick = { openItem(scope, itemListComponent, context, onNavigate, item) },
                    onEditClick = { openItem(scope, itemListComponent, context, onNavigate, item) },
                    onDeleteClick = {
                        deleteTarget.value = item
                        showDeleteDialog.value = true
                    },
                )
            }
        } else {
            item(key = "my_content_empty", contentType = "my_content_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp)
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 200.dp, max = 320.dp)
                            .heightIn(min = 220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        PlaceholderCard(
                            onClick = { onNavigate(Screen.CreateNote()) },
                            title = stringResource(R.string.my_content_empty),
                            description = stringResource(R.string.my_content_empty_action_note),
                        )
                    }
                }
            }
        }
    }

    DeleteConfirmDialog(
        onDelete = {
            deleteTarget.value?.let { itemListComponent.deleteItem(it.item.id) }
            showDeleteDialog.value = false
            deleteTarget.value = null
        },
        showDeleteDialogState = showDeleteDialog,
        message = stringResource(
            R.string.delete_item_confirm_message,
            deleteTarget.value?.item?.title.orEmpty()
        )
    )
}

private fun openItem(
    scope: CoroutineScope,
    itemListComponent: ItemListComponent,
    context: android.content.Context,
    onNavigate: (com.wanbaohe.core.ui.utils.navigation.Screen) -> Unit,
    item: ItemWithCategoriesAndStats,
) {
    itemListComponent.recordItemClick(item.item.id)
    scope.launch {
        val resource = ItemResourceResolver.resolve(
            appDatabase = itemListComponent.appDatabase,
            itemId = item.item.id,
            listType = item.item.listType,
        )
        HandleEvent.handleCardClick(
            context = context,
            onNavigate = onNavigate,
            itemWithRelation = item.toItemWithCategories(),
            resource = resource,
        )
    }
}
