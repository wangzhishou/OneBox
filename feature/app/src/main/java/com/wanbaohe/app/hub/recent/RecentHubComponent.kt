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

package com.wanbaohe.app.hub.recent

import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.handle.HandleEvent
import com.shifenmiao.common.handle.ItemResourceResolver
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.activity.repository.ActivityLogRepository
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.model.activity.ActivityLogEntry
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 「最近访问」双宿组件（首页「最近」Tab 与个人中心 `Screen.RecentActivity` 共享）：
 * 1. 真正懒激活：在 [activate] 之前 [activityLogFlow] 不触发任何 SQLite 查询；
 * 2. 单条删除仅清理该条 `activity_log`，绝不连带销毁底层 AI 对话会话；
 * 3. 依赖 Room PagingSource 原生表变更刷新，删除条目后平滑原地更新不跳回页首。
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class RecentHubComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted initialGroupSlug: String = "",
    private val activityLogRepository: ActivityLogRepository,
    private val appDatabase: AppDatabase,
    resourceManager: ResourceManager,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext), ResourceManager by resourceManager {

    private val itemDao get() = appDatabase.itemEntityDao()
    private val activated = AtomicBoolean(false)
    private val activatedFlow = MutableStateFlow(false)

    private val _selectedGroup = MutableStateFlow(RecentActivityGroup.fromSlug(initialGroupSlug))
    val selectedGroup: StateFlow<RecentActivityGroup> = _selectedGroup.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _recentVisits = MutableStateFlow<List<ItemWithCategoriesAndStats>>(emptyList())
    val recentVisits: StateFlow<List<ItemWithCategoriesAndStats>> = _recentVisits.asStateFlow()

    private val _totalActivityCount = MutableStateFlow(0)
    val totalActivityCount: StateFlow<Int> = _totalActivityCount.asStateFlow()

    val activityLogFlow: Flow<PagingData<ActivityLogEntry>> = activatedFlow.flatMapLatest { active ->
        if (!active) {
            flowOf(PagingData.empty())
        } else {
            combine(
                _selectedGroup,
                _searchQuery.debounce(180L).distinctUntilChanged(),
            ) { group, query ->
                group to query
            }.flatMapLatest { (group, query) ->
                activityLogRepository.observePagedFiltered(
                    categories = group.categories.takeIf { it.isNotEmpty() },
                    query = query,
                )
            }
        }
    }.cachedIn(componentScope)

    fun activate() {
        if (!activated.compareAndSet(false, true)) return
        activatedFlow.value = true

        componentScope.launch {
            itemDao.getRecentClickedItems()
                .map { items ->
                    items
                        .filter {
                            BaseUtils.isShowByIdString(it.item.miniProgramId) &&
                                !BaseUtils.isHiddenId(it.item.id)
                        }
                        .take(12)
                }
                .flowOn(defaultDispatcher)
                .collect { _recentVisits.value = it }
        }

        componentScope.launch {
            activityLogRepository.observeCount()
                .distinctUntilChanged()
                .collect { _totalActivityCount.value = it }
        }
    }

    fun selectGroup(group: RecentActivityGroup) {
        _selectedGroup.value = group
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun handleVisitClick(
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

    /** 删除单条足迹记录（仅删除 activity_log 行，保留底层 AI 会话及业务数据）。 */
    fun deleteEntry(entry: ActivityLogEntry) {
        componentScope.launch(Dispatchers.IO) {
            activityLogRepository.deleteById(entry.id)
        }
    }

    fun clearAll() {
        componentScope.launch(Dispatchers.IO) {
            activityLogRepository.deleteAll()
        }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialGroupSlug: String = "",
        ): RecentHubComponent
    }

    class FactoryHolder @Inject constructor(
        val factory: Factory,
    )
}
