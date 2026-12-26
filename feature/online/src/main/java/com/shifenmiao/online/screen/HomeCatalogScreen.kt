/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.shifenmiao.online.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.utils.NetWorkUtils
import com.shifenmiao.common.components.comments.commentUidForListType
import com.shifenmiao.common.handle.HandleEvent
import com.shifenmiao.common.sync.ManualRefreshPolicy
import com.shifenmiao.common.sync.SyncState
import com.shifenmiao.common.sync.SyncTimeoutException
import com.shifenmiao.core.R
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.reorderable.ReorderableType
import com.shifenmiao.online.component.ItemListComponent
import com.shifenmiao.online.ui.HomeEmptyState
import com.shifenmiao.online.ui.VerticalStaggeredCard
import com.shifenmiao.online.ui.aiCreateActionFor
import com.shifenmiao.online.ui.itemGridContentPadding
import com.shifenmiao.online.ui.itemGridSpec
import com.shifenmiao.theme.AppTheme
import kotlinx.coroutines.flow.combine
import com.t8rin.imagetoolbox.core.domain.performance.StartupTrace
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.DeleteConfirmDialog
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassPullToRefreshBox
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.online.home.HomeSectionGrid
import com.wanbaohe.online.home.rememberHomeActions
import kotlinx.coroutines.launch

/**
 * 首页目录列表：胶囊、网格、多列统一走 [HomeSectionGrid] 分组架构与目录数据源，
 * 仅在展示样式（胶囊/图标网格/多列卡片）之间切换。
 */
@Composable
fun HomeCatalogScreen(
    modifier: Modifier,
    itemListComponent: ItemListComponent,
    listType: ListItemType,
    onAiCreate: () -> Unit,
) {
    val listStyle = LocalSettingsState.current.itemListStyle
    val context = LocalContext.current
    val onNavigator = LocalOnNavigate.current
    val scope = rememberCoroutineScope()
    val deleteState = rememberDeleteState()

    val catalog by remember(itemListComponent, listType) {
        itemListComponent.observeHomeCatalog(listType)
    }.collectAsState(initial = null)
    val headerItems by remember(itemListComponent, listType) {
        combine(
            itemListComponent.observeRecentItems(listType),
            itemListComponent.observeFeaturedItems(),
        ) { recent, featured -> recent to featured }
    }.collectAsState(initial = null)
    val recentItems = headerItems?.first.orEmpty()
    val featuredItems = headerItems?.second.orEmpty()

    val itemCount = catalog?.itemCount ?: 0

    LaunchedEffect(listType.id) {
        itemListComponent.syncOnPageEnter(listType)
    }

    LaunchedEffect(itemCount) {
        if (itemCount > 0) {
            StartupTrace.markOnce(
                key = "paging_items_visible_${listType.id}",
                stage = "HomeCatalogScreen.items_visible listType=${listType.id} count=$itemCount",
            )
        }
    }

    var userRefreshTriggered by remember(listType.id) { mutableStateOf(false) }
    // 用户主动下拉刷新才需要失败提示; 与上面控制 spinner 的标记分开,
    // 因为 spinner 标记会被加载状态提前清掉, 不等同步结果。
    var manualRefreshFeedbackPending by remember(listType.id) { mutableStateOf(false) }
    val isLoading = catalog == null
    LaunchedEffect(isLoading) {
        if (!isLoading) {
            userRefreshTriggered = false
        }
    }
    val initialLoadInProgress = userRefreshTriggered && isLoading

    val refreshState by itemListComponent
        .refreshStateFlow(listType)
        .collectAsState()
    val isRefreshing = initialLoadInProgress || refreshState is SyncState.Loading
    val refreshFailedText = stringResource(R.string.ai_refresh_failed)
    val networkErrorText = stringResource(R.string.comment_network_error)
    val refreshCooldownText = stringResource(R.string.refresh_cooldown_hint)
    LaunchedEffect(refreshState) {
        val state = refreshState
        // 进页/启动时的后台同步失败一律静默: 列表读本地缓存、断网也能用,
        // 每次冷启动或进页都弹"网络异常"只会打扰用户(也容易被隐私合规检测判定为异常提示)。
        if (manualRefreshFeedbackPending) {
            if (state is SyncState.Error) {
                val raw = state.cause.message?.takeIf { it.isNotBlank() }
                val message = when {
                    state.cause is SyncTimeoutException -> networkErrorText
                    !NetWorkUtils.isNetworkValidated() -> networkErrorText
                    raw == null || raw.startsWith("Failed to ") -> refreshFailedText
                    else -> raw
                }
                AppToastHost.showToast(message)
            }
            if (state is SyncState.Error || state is SyncState.Success) {
                manualRefreshFeedbackPending = false
            }
        }
    }

    val createScreen = createScreenForListType(listType)
    val onManualCreate = { onNavigator(createScreen) }
    val onManageCategories = { onNavigator(Screen.Reorderable(type = ReorderableType.CATEGORY)) }
    val aiCreateAction = aiCreateActionFor(
        listType = listType,
        onNavigator = onNavigator,
        fallback = onAiCreate,
    )
    val showAiCreate = listType != ListItemType.AGENT && listType != ListItemType.PROMPT

    DeleteConfirmDialog(
        onDelete = {
            itemListComponent.deleteItem(deleteState.itemId)
            deleteState.dismiss()
        },
        showDeleteDialogState = deleteState.showDialog,
        message = stringResource(R.string.delete_item_confirm_message, deleteState.title),
    )

    val onOpenItem: (ItemWithCategoriesAndStats) -> Unit = { item ->
        itemListComponent.recordItemClick(item.item.id)
        scope.launch {
            val resource = itemListComponent.resolveResource(item.item)
            HandleEvent.handleCardClick(
                context = context,
                onNavigate = onNavigator,
                itemWithStats = item,
                resource = resource,
            )
        }
    }

    Column(modifier = modifier) {
        GlassPullToRefreshBox(
            modifier = Modifier.fillMaxWidth(),
            isRefreshing = isRefreshing,
            onRefresh = {
                if (ManualRefreshPolicy.canRefresh()) {
                    userRefreshTriggered = true
                    manualRefreshFeedbackPending = true
                    itemListComponent.refreshData(listType)
                    ManualRefreshPolicy.markRefreshed()
                } else {
                    AppToastHost.showToast(refreshCooldownText)
                }
            },
        ) {
            val loadedCatalog = catalog
            when {
                loadedCatalog == null || headerItems == null -> SkeletonItemGrid(listStyle)
                loadedCatalog.itemCount == 0 && featuredItems.isEmpty() -> HomeEmptyState(
                    listType = listType,
                    onManualCreate = onManualCreate,
                    onAiCreate = aiCreateAction,
                    showAiCreate = showAiCreate,
                )
                else -> HomeSectionGrid(
                    listType = listType,
                    style = listStyle,
                    sections = loadedCatalog.sections,
                    actions = rememberHomeActions(
                        listType = listType,
                        onManageCategories = onManageCategories,
                        onManualCreate = onManualCreate,
                        onAiCreate = aiCreateAction.takeIf { showAiCreate },
                    ),
                    recentItems = recentItems,
                    featuredItems = featuredItems,
                    content = { index, item, modifier ->
                        VerticalStaggeredCard(
                            index = index,
                            useHomeColorCycle = true,
                            modifier = modifier,
                            itemListComponent = itemListComponent,
                            itemWithStats = item,
                            maxTitleLines = 2,
                            commentCount = item.item.commentCount,
                            onCommentClick = item.item.documentId?.takeIf { it.isNotBlank() }?.let { documentId ->
                                {
                                    itemListComponent.showComments(
                                        documentId = documentId,
                                        itemTitle = item.item.title,
                                        uid = commentUidForListType(item.item.listType),
                                        localItemId = item.item.id,
                                    )
                                }
                            },
                            onClick = { onOpenItem(item) },
                            onDeleteRequest = deleteState::request,
                        )
                    },
                )
            }
        }
    }
}

private fun createScreenForListType(listType: ListItemType): Screen = when (listType) {
    ListItemType.AGENT -> Screen.CreateAIAgent()
    ListItemType.PROMPT -> Screen.EditPromptItem()
    ListItemType.HTML -> Screen.CreateHtml()
    else -> Screen.CreateNote()
}

@Composable
private fun SkeletonItemGrid(listStyle: ItemListStyle) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = itemGridSpec(listStyle, maxWidth).columnCount
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = false,
            horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.contentGap),
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.contentGap),
            contentPadding = itemGridContentPadding(),
        ) {
            items(
                count = 8,
                key = { "skeleton_$it" },
                contentType = { listStyle },
            ) { index ->
                when (listStyle) {
                    ItemListStyle.Columns -> SkeletonCard(seed = index)
                    ItemListStyle.Grid -> Box(
                        Modifier
                            .fillMaxWidth()
                            .height(96.dp)
                            .glassBackground(
                                style = GlassStyle.Thin,
                                shape = MaterialTheme.shapes.medium,
                                borderWidth = 0.dp,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            )
                    )
                    ItemListStyle.Capsule -> Box(
                        Modifier
                            .fillMaxWidth(0.45f)
                            .height(44.dp)
                            .glassBackground(
                                style = GlassStyle.Thin,
                                shape = ThemeCorners(50),
                                borderWidth = 0.dp,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun SkeletonCard(seed: Int) {
    val heights = listOf(200.dp, 204.dp, 204.dp, 208.dp, 200.dp, 204.dp)
    val shape = MaterialTheme.shapes.medium
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heights[seed % heights.size])
            .glassBackground(
                style = GlassStyle.Thin,
                shape = shape,
                borderWidth = 0.dp,
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .clip(shape)
            .padding(AppTheme.dimens.cardContentPadding),
        contentAlignment = Alignment.BottomStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .height(12.dp)
                .glassBackground(
                    style = GlassStyle.Regular,
                    shape = ThemeCorners(4.dp),
                    borderWidth = 0.dp,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                )
        )
    }
}

private class DeleteState {
    val showDialog = mutableStateOf(false)
    var itemId: Int = 0
    var title: String = ""

    fun request(itemId: Int, title: String) {
        this.itemId = itemId
        this.title = title
        showDialog.value = true
    }

    fun dismiss() {
        showDialog.value = false
    }
}

@Composable
private fun rememberDeleteState(): DeleteState = remember { DeleteState() }
