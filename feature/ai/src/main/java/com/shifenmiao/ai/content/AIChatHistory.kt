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

package com.shifenmiao.ai.content


import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.shifenmiao.ai.component.AIChatBaseComponent
import com.shifenmiao.base.components.ErrorItem
import com.shifenmiao.base.manager.DeleteConfirmationManager
import com.shifenmiao.core.R
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.wanbaohe.base.ui.AdvancedDeleteConfirmDialog
import com.wanbaohe.base.ui.loading.EmptyBox
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.system.OneBoxListItem
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AIChatHistory(
    aiChatBaseComponent: AIChatBaseComponent
) {
    val showDeleteDialog = remember { mutableStateOf(false) }
    val selectMessageEntity = remember {
        mutableStateOf<MessageEntity?>(null)
    }
    val shape = MaterialTheme.shapes.medium
    val historyMessageEntityList =
        aiChatBaseComponent.historyMessageEntityListFlow.collectAsLazyPagingItems()
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val dateFormatter = remember(locale) {
        val pattern = DateFormat.getBestDateTimePattern(locale, "yMMMd")
        DateTimeFormatter.ofPattern(pattern, locale)
    }
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        cacheWindow = cacheWindow,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(
            start = AppTheme.dimens.pageHorizontal,
            end = AppTheme.dimens.pageHorizontal,
            top = 8.dp,
            bottom = 16.dp
        ),
    ) {
        // 数据渲染
        items(
            count = historyMessageEntityList.itemCount,
            key = { index -> historyMessageEntityList.peek(index)?.id ?: index },
            contentType = { "chat_history_item" },
        ) { index ->
            val dataItem = historyMessageEntityList[index]
            if (dataItem != null) {
                val dismissState = rememberSwipeToDismissBoxState()
                SwipeToDismissBox(
                    state = dismissState,
                    onDismiss = { dismissValue ->
                        if (dismissValue == SwipeToDismissBoxValue.EndToStart ||
                            dismissValue == SwipeToDismissBoxValue.StartToEnd
                        ) {
                            selectMessageEntity.value = dataItem
                            showDeleteDialog.value = true
                        }
                        scope.launch { dismissState.reset() }
                    },
                    backgroundContent = {
                        val alignment = when (dismissState.dismissDirection) {
                            SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                            else -> Alignment.CenterEnd
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .glassBackground(
                                    style = GlassStyle.Medium,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = shape,
                                    borderWidth = 0.dp,
                                )
                                .padding(horizontal = 20.dp),
                            contentAlignment = alignment,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    },
                    content = {
                        HistoryItemContent(
                            dataItem = dataItem,
                            dateFormatter = dateFormatter,
                            shape = shape,
                            onClick = {
                                aiChatBaseComponent.loadHistoryById(dataItem.conversationId)
                            }
                        )
                    }
                )
            }
        }

        // 处理加载状态
        when (historyMessageEntityList.loadState.refresh) {
            is LoadState.Error -> {
                item(key = "refresh_error", contentType = "error") {
                    ErrorItem(
                        message = stringResource(R.string.ai_error_unknown),
                        onRetry = { historyMessageEntityList.retry() }
                    )
                }
            }
            is LoadState.Loading -> {
                item(key = "refresh_loading", contentType = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassCircularProgressIndicator()
                    }
                }
            }
            is LoadState.NotLoading -> {
                if (historyMessageEntityList.itemCount == 0) {
                    item(key = "empty_state", contentType = "empty") {
                        EmptyBox(
                            modifier = Modifier
                                .padding(16.dp)
                                .heightIn(200.dp)
                        )
                    }
                }
            }
        }

        // 处理底部加载更多状态
        when (historyMessageEntityList.loadState.append) {
            is LoadState.Error -> {
                item(key = "append_error", contentType = "error") {
                    ErrorItem(
                        message = stringResource(R.string.ai_error_unknown),
                        onRetry = { historyMessageEntityList.retry() }
                    )
                }
            }
            is LoadState.Loading -> {
                item(key = "append_loading", contentType = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassCircularProgressIndicator(modifier = Modifier.size(32.dp))
                    }
                }
            }
            else -> {}
        }
    }

    // 替换为高级删除确认对话框
    if (showDeleteDialog.value) {
        AdvancedDeleteConfirmDialog(
            operationType = DeleteConfirmationManager.OperationType.CHAT_MESSAGE,
            showDialog = showDeleteDialog,
            onConfirm = {
                selectMessageEntity.value?.let {
                    aiChatBaseComponent.deleteHistoryMessageEntity(it)
                }
            },
            title = stringResource(R.string.ai_chat_delete_title),
            message = stringResource(R.string.ai_chat_delete_message)
        )
    }
}

@Composable
private fun HistoryItemContent(
    dataItem: MessageEntity,
    dateFormatter: DateTimeFormatter,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit
) {
    val formattedDate = remember(dataItem.createdAt, dateFormatter) {
        dataItem.createdAt.toInstant().atZone(ZoneId.systemDefault()).format(dateFormatter)
    }
    OneBoxListItem(
        onClick = onClick,
        contained = true,
        shape = shape,
        headlineContent = {
            Text(
                text = dataItem.question,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        supportingContent = {
            Text(
                text = formattedDate,
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}
