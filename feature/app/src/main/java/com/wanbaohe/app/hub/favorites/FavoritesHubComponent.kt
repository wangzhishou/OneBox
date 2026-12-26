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

package com.wanbaohe.app.hub.favorites

import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.handle.HandleEvent
import com.shifenmiao.common.handle.ItemResourceResolver
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.interfaces.singleton.AppContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.resource.ResourceManager
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 「我的收藏」双宿组件（首页「收藏」Tab 与个人中心 `Screen.Favorites` 共享同一状态源）：
 * - 真正懒激活 [activate]：嵌入首页 Pager 时仅当该页成为当前活跃页才订阅数据库，冷启动零查询开销；
 * - 解除原 `.take(10)` 截断，全量响应式聚合收藏 + 用户自建（`canEdit = 1`）；
 * - 取消收藏支持 3.5 秒无阻塞 Undo 撤销，撤销时精确恢复原 `updatedAt` 时间戳不扰动原排序。
 */
class FavoritesHubComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted initialScopeSlug: String = "",
    private val appDatabase: AppDatabase,
    resourceManager: ResourceManager,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext), ResourceManager by resourceManager {

    private val itemDao get() = appDatabase.itemEntityDao()
    private val activated = AtomicBoolean(false)

    private val selectedScope = MutableStateFlow(FavoriteScope.fromSlug(initialScopeSlug))
    private val sortOrder = MutableStateFlow(FavoriteSortOrder.RECENT)
    private val searchQuery = MutableStateFlow("")
    private val undoNotice = MutableStateFlow<UndoUnfavoriteNotice?>(null)

    private val _uiState = MutableStateFlow(
        FavoritesHubUiState(selectedScope = selectedScope.value)
    )
    val uiState: StateFlow<FavoritesHubUiState> = _uiState.asStateFlow()

    fun activate() {
        if (!activated.compareAndSet(false, true)) return

        val filtersFlow = combine(selectedScope, sortOrder, searchQuery, undoNotice) { scope, sort, query, undo ->
            FilterParams(scope, sort, query, undo)
        }

        componentScope.launch {
            combine(
                itemDao.getFavoritedItems(),
                itemDao.getEditableItems(),
                filtersFlow,
            ) { rawFavs, rawCreated, params ->
                buildUiState(rawFavs, rawCreated, params)
            }
                .flowOn(defaultDispatcher)
                .collect { next ->
                    _uiState.value = next
                }
        }
    }

    fun selectScope(scope: FavoriteScope) {
        selectedScope.value = scope
    }

    fun toggleSortOrder() {
        sortOrder.update {
            if (it == FavoriteSortOrder.RECENT) FavoriteSortOrder.MOST_USED else FavoriteSortOrder.RECENT
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun dismissUndoNotice() {
        undoNotice.value = null
    }

    fun unfavoriteWithUndo(item: ItemWithCategoriesAndStats) {
        val itemId = item.item.id
        val title = item.item.title
        val originalUpdatedAt = item.userState?.updatedAt?.takeIf { it > 0L }
            ?: item.item.updatedAt.takeIf { it > 0L }
            ?: System.currentTimeMillis()
        componentScope.launch(Dispatchers.IO) {
            itemDao.setFavorited(itemId, false, System.currentTimeMillis())
            undoNotice.value = UndoUnfavoriteNotice(
                itemId = itemId,
                title = title,
                originalUpdatedAt = originalUpdatedAt,
            )
        }
    }

    fun undoUnfavorite() {
        val target = undoNotice.value ?: return
        undoNotice.value = null
        componentScope.launch(Dispatchers.IO) {
            val existing = itemDao.getUserStateByItemId(target.itemId)
            if (existing != null) {
                // 恢复取消前的原始 updatedAt，确保条目精准回到原排序位而非被顶到首位
                itemDao.setFavorited(target.itemId, true, target.originalUpdatedAt)
            } else {
                itemDao.toggleFavorited(target.itemId, target.originalUpdatedAt)
            }
        }
    }

    fun togglePinned(itemId: Int) {
        componentScope.launch(Dispatchers.IO) {
            itemDao.togglePinned(itemId, System.currentTimeMillis())
        }
    }

    fun deleteCreatedItem(itemId: Int) {
        componentScope.launch(Dispatchers.IO) {
            runCatching {
                itemDao.deleteItemById(itemId)
            }
        }
    }

    fun handleItemClick(
        itemWithStats: ItemWithCategoriesAndStats,
        onNavigate: (Screen) -> Unit,
    ) {
        componentScope.launch(Dispatchers.IO) {
            runCatching {
                itemDao.recordClick(itemWithStats.item.id, System.currentTimeMillis())
                val resource = ItemResourceResolver.resolve(
                    appDatabase = appDatabase,
                    itemId = itemWithStats.item.id,
                    listType = itemWithStats.item.listType,
                )
                HandleEvent.handleCardClick(
                    context = AppContext.getContext(),
                    onNavigate = onNavigate,
                    itemWithStats = itemWithStats,
                    resource = resource,
                )
            }.onFailure {
                ActionUtils.showToast(AppContext.getString(CoreR.string.need_update_new_version))
            }
        }
    }

    private fun buildUiState(
        rawFavs: List<ItemWithCategoriesAndStats>,
        rawCreated: List<ItemWithCategoriesAndStats>,
        params: FilterParams,
    ): FavoritesHubUiState {
        val visibleFavs = rawFavs.filter { isItemVisible(it) }
        val visibleCreated = rawCreated.filter { isItemVisible(it) }

        val counts = LinkedHashMap<FavoriteScope, Int>()
        counts[FavoriteScope.ALL] = visibleFavs.size
        counts[FavoriteScope.TOOL] = visibleFavs.count { FavoriteScope.TOOL.matchesCatalogItem(it) }
        counts[FavoriteScope.AGENT] = visibleFavs.count { FavoriteScope.AGENT.matchesCatalogItem(it) }
        counts[FavoriteScope.PROMPT] = visibleFavs.count { FavoriteScope.PROMPT.matchesCatalogItem(it) }
        counts[FavoriteScope.WEB] = visibleFavs.count { FavoriteScope.WEB.matchesCatalogItem(it) }
        counts[FavoriteScope.NOTE] = visibleFavs.count { FavoriteScope.NOTE.matchesCatalogItem(it) }
        counts[FavoriteScope.OTHER] = visibleFavs.count { FavoriteScope.OTHER.matchesCatalogItem(it) }
        counts[FavoriteScope.CREATED] = visibleCreated.size

        val availableScopes = FavoriteScope.entries.filter { scope ->
            scope == FavoriteScope.ALL || scope == params.scope || (counts[scope] ?: 0) > 0
        }

        val q = params.query.trim().lowercase()
        val sourceItems = if (params.scope == FavoriteScope.CREATED) {
            visibleCreated
        } else {
            visibleFavs.filter { params.scope.matchesCatalogItem(it) }
        }
        val filteredItems = if (q.isEmpty()) {
            sourceItems
        } else {
            sourceItems.filter { item ->
                item.item.title.lowercase().contains(q) ||
                    item.item.description.lowercase().contains(q) ||
                    item.item.url.lowercase().contains(q)
            }
        }
        val sortedItems = when (params.sort) {
            FavoriteSortOrder.RECENT -> filteredItems.sortedWith(
                compareByDescending<ItemWithCategoriesAndStats> { it.isPinned }
                    .thenByDescending { it.userState?.updatedAt ?: it.item.updatedAt }
                    .thenBy { it.item.id }
            )
            FavoriteSortOrder.MOST_USED -> filteredItems.sortedWith(
                compareByDescending<ItemWithCategoriesAndStats> { it.isPinned }
                    .thenByDescending { it.clickCount }
                    .thenByDescending { it.clickTime.time }
                    .thenBy { it.item.id }
            )
        }

        val (pinned, regular) = sortedItems.partition { it.isPinned }

        return FavoritesHubUiState(
            isLoaded = true,
            selectedScope = params.scope,
            sortOrder = params.sort,
            searchQuery = params.query,
            availableScopes = availableScopes,
            scopeCounts = counts,
            pinnedItems = pinned,
            regularItems = regular,
            totalFavoritedCount = visibleFavs.size,
            totalCreatedCount = visibleCreated.size,
            undoNotice = params.undo,
        )
    }

    private fun isItemVisible(entry: ItemWithCategoriesAndStats): Boolean =
        BaseUtils.isShowByIdString(entry.item.miniProgramId) && !BaseUtils.isHiddenId(entry.item.id)

    private data class FilterParams(
        val scope: FavoriteScope,
        val sort: FavoriteSortOrder,
        val query: String,
        val undo: UndoUnfavoriteNotice?,
    )

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialScopeSlug: String = "",
        ): FavoritesHubComponent
    }

    class FactoryHolder @Inject constructor(
        val factory: Factory,
    )
}
