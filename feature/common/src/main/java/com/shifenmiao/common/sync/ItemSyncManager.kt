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

package com.shifenmiao.common.sync

import com.shifenmiao.model.search.ItemKeywordDefaults
import androidx.room.withTransaction
import com.shifenmiao.base.utils.CoreUtils
import com.shifenmiao.common.BuildConfig
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.item.entity.Category
import com.shifenmiao.database.utils.DataBaseUtils
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.Source
import com.shifenmiao.model.channel.HiddenItemFilter
import com.shifenmiao.model.datasource.DataItemRemoteDataSource
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.logger.makeLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 统一负责条目与分类的增量同步。
 *
 * - 按 [ListItemType] + 分类 documentId 维度记录最后同步时间与同步状态。
 * - 分类与条目一起同步，保证 chips 与列表一致。
 * - 服务端下架（publishedAt 为空）的数据会被识别为删除并清理本地副本。
 * - 应用启动时的全量同步受 [SyncIntervalPolicy] 控制，避免频繁请求。
 * - 用户手动刷新通过 [ManualRefreshPolicy] 做会话内冷却。
 */
@Singleton
class ItemSyncManager @Inject constructor(
    private val appDatabase: AppDatabase,
    private val remoteDataSource: DataItemRemoteDataSource,
    dispatchersHolder: DispatchersHolder,
) {
    private val ioDispatcher = dispatchersHolder.ioDispatcher
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val syncStates = mutableMapOf<SyncKey, MutableStateFlow<SyncState>>()

    /**
     * 统一目录同步互斥锁：串行化读水位 → 网络拉取 → 单事务落库 → 推进水位的完整过程
     * （网络请求仍在 Room 事务外执行），彻底防止全量同步与单页同步交叉导致旧响应覆盖新数据。
     */
    private val catalogSyncMutex = Mutex()
    private val pageEnterInFlight = mutableSetOf<Int>()
    private val pageEnterRetryAfterMs = mutableMapOf<Int, Long>()
    private val appLaunchSyncCalled = AtomicBoolean(false)

    /**
     * 订阅指定 (listType, categoryDocumentId) 的同步状态。
     */
    fun syncStateFlow(
        listType: ListItemType,
        categoryDocumentId: String? = null,
    ): MutableStateFlow<SyncState> = synchronized(syncStates) {
        syncStates.getOrPut(SyncKey(listType.id, categoryDocumentId)) { MutableStateFlow(SyncState.Idle) }
    }

    private data class SyncKey(val listType: Int, val categoryDocumentId: String?)

    private data class CategorySyncPayload(
        val activeCategories: List<Category>,
        val deletedDocumentIds: List<String>,
        val serverTime: String?,
    )

    private data class ItemSyncPayload(
        val listType: ListItemType,
        val categoryDocumentId: String?,
        val items: List<com.shifenmiao.model.DataItem>,
        val serverTime: String?,
    )

    private data class SyncOutcome(
        val categoriesSynced: Boolean,
    )

    private companion object {
        /** 同步接口单页拉取条数：单次覆盖当前各 listType 全部条目，单 MySQL 事务返回，避免 OFFSET 跨页漂移。 */
        const val SYNC_PAGE_SIZE = 200

        /** 页面进入同步的默认冷却时间：1 天，可被 RemoteConfig 覆盖。 */
        const val DEFAULT_PAGE_ENTER_SYNC_COOLDOWN_MS = 24 * 60 * 60 * 1000L

        /** 进页同步失败/超时后的内存退避时长，避免断网时切 Tab 频繁重试，同时不消耗 24h 持久冷却。 */
        const val PAGE_ENTER_FAILURE_BACKOFF_MS = 30_000L

        /** 用户可见同步（下拉刷新/进页同步）的超时：断网时 TCP 连接可能长时间挂起不报错。 */
        const val VISIBLE_SYNC_TIMEOUT_MS = 10_000L
    }

    /**
     * 在后台触发指定列表类型的增量同步（会同步一次分类）。
     * 手动刷新场景，强制走网络。
     * 超时计时在获取 [catalogSyncMutex] 之后启动，避免排队等锁时提前超时并覆写正在运行同步的状态。
     */
    fun sync(listType: ListItemType, categoryDocumentId: String? = null) {
        scope.launch(ioDispatcher) {
            syncInternal(
                listType = listType,
                categoryDocumentId = categoryDocumentId,
                syncCategories = true,
                forceRefresh = true,
                timeoutMs = VISIBLE_SYNC_TIMEOUT_MS,
            )
        }
    }

    /**
     * 阻塞式同步指定列表类型。
     */
    suspend fun syncAndAwait(listType: ListItemType, categoryDocumentId: String? = null): Result<Unit> {
        return withContext(ioDispatcher) {
            syncInternal(listType, categoryDocumentId, syncCategories = true, forceRefresh = true).map { }
        }
    }

    /**
     * 应用启动时调用：在同步间隔到期时，同步分类一次，然后依次同步所有列表类型。
     * 重复调用会被忽略。
     *
     * App 版本升级后强制全量同步：服务端按 version_code 过滤条目，
     * 新版本才可见的条目其 updatedAt 可能早于本地水位线，增量同步拉不到，
     * 因此版本变化时先清空全部同步水位。
     */
    fun syncAllOnAppLaunch() {
        // 隐私政策弹窗还在时不许联网;同意后会由 AppComponent 补调本方法,故这里不能消耗去重标记
        if (CoreUtils.isShowPrivacyPolicyDialog()) return
        if (!appLaunchSyncCalled.compareAndSet(false, true)) return
        // 与同步间隔无关:老安装不重新同步时,也要立刻能用英文/别名搜到条目
        scope.launch(ioDispatcher) { backfillKeywordDefaultsIfNeeded() }
        val currentVersionCode = BuildConfig.VersionCode.toIntOrNull() ?: 0
        if (currentVersionCode > 0 &&
            AppSharedStorage.loadLastKnownVersionCode() != currentVersionCode
        ) {
            makeLog { "syncAllOnAppLaunch: version changed to $currentVersionCode, clear sync watermarks" }
            AppSharedStorage.saveLastKnownVersionCode(currentVersionCode)
            AppSharedStorage.clearSyncTimestamps()
        }
        if (!SyncIntervalPolicy.shouldSync()) {
            makeLog { "syncAllOnAppLaunch: skipped, within sync interval" }
            return
        }
        scope.launch(ioDispatcher) {
            syncAll(forceRefresh = true).onSuccess {
                AppSharedStorage.saveFullSyncLastAt(System.currentTimeMillis())
            }.getOrElse { error ->
                makeLog { "syncAllOnAppLaunch failed: ${error.message}" }
            }
        }
    }

    /**
     * 把本地兜底关键词写进还是空值的条目,只跑一次(MMKV 标记)。
     * CMS 后续填了 keywords 会在同步时覆盖;本方法不会覆盖已有非空值。
     * 另:每次启动都会先做一次历史默认词刷新(见 [ItemKeywordDefaults.stalePrevious]),
     * 让老安装在升级后也能立刻用上新增的搜索别名。
     */
    private suspend fun backfillKeywordDefaultsIfNeeded() {
        ItemKeywordDefaults.stalePrevious.forEach { (documentId, stale) ->
            val fresh = ItemKeywordDefaults.byDocumentId[documentId] ?: return@forEach
            runCatching {
                appDatabase.itemEntityDao().refreshStaleKeywordsForDocument(documentId, stale, fresh)
            }
        }
        if (AppSharedStorage.isItemKeywordDefaultsSeeded()) return
        runCatching {
            appDatabase.itemEntityDao().backfillKeywords(ItemKeywordDefaults.byDocumentId)
        }.onSuccess {
            AppSharedStorage.markItemKeywordDefaultsSeeded()
            makeLog { "keyword defaults backfilled: ${ItemKeywordDefaults.byDocumentId.size}" }
        }.onFailure { error ->
            makeLog { "keyword defaults backfill failed: ${error.message}" }
        }
    }

    /**
     * 进入列表页时触发一次增量同步（水位线协议，成本低，同时增量同步分类以防分类名与条目归属撕裂）。
     *
     * 冷却只按 listType 维度并持久化到 MMKV：切 chip 不触发，杀进程/冷启动
     * 也不会重复刷新；冷却时长由 RemoteConfig `pageEnterSyncIntervalSeconds`
     * 控制（默认 1 天），内容更新频率低时可在服务端调大。
     *
     * 仅在分类与条目全部同步成功后才持久化冷却时间戳；失败或超时只记短内存退避，
     * 不提前消耗默认 24 小时的进页同步机会。
     */
    fun syncOnPageEnter(listType: ListItemType) {
        // 同意隐私政策前首页已在后台组合,此处也必须先挡掉
        if (CoreUtils.isShowPrivacyPolicyDialog()) return
        val now = System.currentTimeMillis()
        if (now - AppSharedStorage.loadPageEnterSyncAt(listType.id) < getPageEnterCooldownMs()) return
        // 若已有同步（例如启动全量同步 syncAll）正在加载当前 listType，直接复用该同步结果，
        // 不排队重复拉取，也不消耗 24h 冷却。
        if (catalogSyncMutex.isLocked && syncStateFlow(listType, categoryDocumentId = null).value is SyncState.Loading) {
            return
        }
        val acquired = synchronized(pageEnterInFlight) {
            val retryAfter = pageEnterRetryAfterMs[listType.id] ?: 0L
            if (now < retryAfter || !pageEnterInFlight.add(listType.id)) {
                false
            } else {
                true
            }
        }
        if (!acquired) return
        scope.launch(ioDispatcher) {
            try {
                val result = syncInternal(
                    listType = listType,
                    categoryDocumentId = null,
                    syncCategories = true,
                    forceRefresh = true,
                    timeoutMs = VISIBLE_SYNC_TIMEOUT_MS,
                )
                val finishedAt = System.currentTimeMillis()
                val fullySucceeded = result.getOrNull()?.categoriesSynced == true
                if (fullySucceeded) {
                    AppSharedStorage.savePageEnterSyncAt(listType.id, finishedAt)
                    synchronized(pageEnterInFlight) {
                        pageEnterRetryAfterMs.remove(listType.id)
                    }
                } else {
                    synchronized(pageEnterInFlight) {
                        pageEnterRetryAfterMs[listType.id] = finishedAt + PAGE_ENTER_FAILURE_BACKOFF_MS
                    }
                }
            } finally {
                synchronized(pageEnterInFlight) {
                    pageEnterInFlight.remove(listType.id)
                }
            }
        }
    }

    private fun getPageEnterCooldownMs(): Long {
        val seconds = RemoteConfigStorage.getRemoteConfig().pageEnterSyncIntervalSeconds
        return if (seconds != null && seconds > 0) {
            seconds * 1000L
        } else {
            DEFAULT_PAGE_ENTER_SYNC_COOLDOWN_MS
        }
    }

    /**
     * 依次拉取分类与全部列表类型（Tools / Websites / Prompt / Agent）的完整分页，
     * 全部拉取成功后再通过单个 Room 事务原子落库，避免分页中断或跨 Tab 新旧混合态。
     * 统一受 [catalogSyncMutex] 保护；任一步骤异常、取消或事务失败时，统一恢复全部已进入 Loading 的列表状态。
     *
     * @param forceRefresh 是否强制走网络，绕过 HTTP 缓存。
     */
    suspend fun syncAll(forceRefresh: Boolean = false): Result<Unit> = withContext(ioDispatcher) {
        val listTypes = listOf(
            ListItemType.NORMAL,
            ListItemType.HTML,
            ListItemType.PROMPT,
            ListItemType.AGENT,
        )
        catalogSyncMutex.withLock {
            val loadingFlows = mutableListOf<MutableStateFlow<SyncState>>()
            try {
                CoreUtils.awaitPrivacyPolicyAccepted()
                val categoryPayload = fetchCategories(forceRefresh)
                val itemPayloads = listTypes.map { listType ->
                    val stateFlow = syncStateFlow(listType, categoryDocumentId = null)
                    stateFlow.value = SyncState.Loading(page = 1, totalPage = null)
                    loadingFlows += stateFlow
                    fetchAllItemPages(listType, categoryDocumentId = null, forceRefresh = forceRefresh)
                }
                val pendingDeletions = mergePendingCategoryDeletions(categoryPayload)
                var remainingPending: Set<String> = emptySet()
                appDatabase.withTransaction {
                    applyCategoryUpsertsInTransaction(categoryPayload)
                    itemPayloads.forEach { payload ->
                        applyItemsInTransaction(payload.items)
                    }
                    remainingPending = applyCategoryDeletionsInTransaction(pendingDeletions)
                }
                AppSharedStorage.savePendingCategoryDeletions(remainingPending)
                saveCategoriesWatermarkIfNewer(categoryPayload.serverTime)
                itemPayloads.forEach { payload ->
                    saveItemsWatermarkIfNewer(payload.listType, payload.categoryDocumentId, payload.serverTime)
                    syncStateFlow(payload.listType, payload.categoryDocumentId).value = SyncState.Success
                }
                Result.success(Unit)
            } catch (error: CancellationException) {
                loadingFlows.forEach { it.value = SyncState.Idle }
                throw error
            } catch (error: Throwable) {
                loadingFlows.forEach { it.value = SyncState.Error(error) }
                Result.failure(error)
            }
        }
    }

    private suspend fun syncInternal(
        listType: ListItemType,
        categoryDocumentId: String?,
        syncCategories: Boolean,
        forceRefresh: Boolean,
        timeoutMs: Long? = null,
    ): Result<SyncOutcome> {
        val stateFlow = syncStateFlow(listType, categoryDocumentId)
        return catalogSyncMutex.withLock {
            var markedLoading = false
            try {
                // 隐私政策未同意时阻塞，避免发出网络请求；同意后自动继续。
                CoreUtils.awaitPrivacyPolicyAccepted()
                stateFlow.value = SyncState.Loading(page = 1, totalPage = null)
                markedLoading = true

                // 超时仅计算拿到锁之后的实际网络拉取阶段，不把等锁时间算进 10 秒超时，
                // 且在锁内统一维护 stateFlow，不会踩踏并发运行的 syncAll 状态。
                val (categoryPayload, itemPayload) = if (timeoutMs != null) {
                    withTimeout(timeoutMs) {
                        fetchSingleTabPayloads(listType, categoryDocumentId, syncCategories, forceRefresh)
                    }
                } else {
                    fetchSingleTabPayloads(listType, categoryDocumentId, syncCategories, forceRefresh)
                }

                val pendingDeletions = mergePendingCategoryDeletions(categoryPayload)
                var remainingPending: Set<String> = emptySet()

                appDatabase.withTransaction {
                    categoryPayload?.let { applyCategoryUpsertsInTransaction(it) }
                    applyItemsInTransaction(itemPayload.items)
                    remainingPending = applyCategoryDeletionsInTransaction(pendingDeletions)
                }

                AppSharedStorage.savePendingCategoryDeletions(remainingPending)
                categoryPayload?.let { saveCategoriesWatermarkIfNewer(it.serverTime) }
                saveItemsWatermarkIfNewer(listType, categoryDocumentId, itemPayload.serverTime)
                stateFlow.value = SyncState.Success
                Result.success(SyncOutcome(categoriesSynced = !syncCategories || categoryPayload != null))
            } catch (_: TimeoutCancellationException) {
                val timeoutError = SyncTimeoutException()
                if (markedLoading) {
                    stateFlow.value = SyncState.Error(timeoutError)
                }
                Result.failure(timeoutError)
            } catch (error: CancellationException) {
                if (markedLoading) {
                    stateFlow.value = SyncState.Idle
                }
                throw error
            } catch (error: Throwable) {
                if (markedLoading) {
                    stateFlow.value = SyncState.Error(error)
                }
                Result.failure(error)
            }
        }
    }

    private suspend fun fetchSingleTabPayloads(
        listType: ListItemType,
        categoryDocumentId: String?,
        syncCategories: Boolean,
        forceRefresh: Boolean,
    ): Pair<CategorySyncPayload?, ItemSyncPayload> {
        // 分类请求偶发失败时记录日志但不阻断本次条目同步；
        // 拉取成功的分类与全部分页条目在同一个 Room 事务里原子落库。
        val categoryPayload = if (syncCategories) {
            runCatching {
                fetchCategories(forceRefresh)
            }.onFailure { error ->
                if (error is CancellationException) throw error
                makeLog { "syncCategories failed, continue syncing items: ${error.message}" }
            }.getOrNull()
        } else {
            null
        }
        val itemPayload = fetchAllItemPages(listType, categoryDocumentId, forceRefresh)
        return categoryPayload to itemPayload
    }

    private suspend fun fetchCategories(forceRefresh: Boolean): CategorySyncPayload {
        val lastSyncAt = AppSharedStorage.loadCategoriesLastSyncAt()
        val result = remoteDataSource.syncCategories(
            updatedAfter = SyncTimeUtils.formatTimestamp(lastSyncAt),
            forceRefresh = forceRefresh,
        )
        val now = System.currentTimeMillis()
        val activeCategories = mutableListOf<Category>()
        val deletedDocumentIds = mutableListOf<String>()
        result.data.data.forEach { category ->
            val documentId = category.documentId?.takeIf { it.isNotBlank() }
            val publishedAt = category.publishedAt
            // 服务端 /api/categories/sync 对已取消发布的分类下发 publishedAt = 0 作为删除信号。
            if (publishedAt != null && publishedAt <= 0L) {
                if (documentId != null) {
                    deletedDocumentIds += documentId
                }
                return@forEach
            }
            val name = category.name.takeIf { it.isNotBlank() } ?: return@forEach
            activeCategories += Category(
                id = 0,
                name = name,
                canEdit = category.canEdit,
                source = Source.REMOTE,
                updatedAt = now,
                documentId = documentId,
                sortOrder = category.order,
            )
        }
        return CategorySyncPayload(
            activeCategories = activeCategories,
            deletedDocumentIds = deletedDocumentIds,
            serverTime = result.serverTime,
        )
    }

    private suspend fun fetchAllItemPages(
        listType: ListItemType,
        categoryDocumentId: String?,
        forceRefresh: Boolean,
    ): ItemSyncPayload {
        val lastSyncAt = AppSharedStorage.loadItemsLastSyncAt(listType.id, categoryDocumentId)
        val stateFlow = syncStateFlow(listType, categoryDocumentId)
        val allItems = mutableListOf<com.shifenmiao.model.DataItem>()
        var page = 1
        var sawMultiplePages = false
        var expectedTotal: Int? = null
        var totalDrifted = false
        var endOfPaginationReached = false
        var firstPageServerTime: String? = null
        var lastServerTime: String? = null
        while (!endOfPaginationReached) {
            val result = remoteDataSource.syncDataItems(
                listType = listType.id,
                categoryDocumentId = categoryDocumentId,
                pageNumber = page,
                updatedAfter = SyncTimeUtils.formatTimestamp(lastSyncAt),
                pageSize = SYNC_PAGE_SIZE,
                forceRefresh = forceRefresh,
            )
            if (firstPageServerTime == null) {
                firstPageServerTime = result.serverTime
            }
            lastServerTime = result.serverTime
            val response = result.data
            val pagination = response.meta.pagination
            val totalPage = pagination.pageCount
            if (page > 1 || totalPage > 1) {
                sawMultiplePages = true
            }
            if (expectedTotal == null) {
                expectedTotal = pagination.total
            } else if (pagination.total != expectedTotal) {
                totalDrifted = true
            }
            stateFlow.value = SyncState.Loading(page, totalPage)
            allItems += response.data
            // 仅以 page >= totalPage（或 totalPage <= 0）判结束：服务端后置版本过滤可能导致中间某页返回空数组，
            // 不能因单页为空提前中断而跳过后续页面。
            endOfPaginationReached = totalPage <= 0 || page >= totalPage
            page++
        }
        // 多页拉取期间如果服务端发生并发增删（total 漂移）或 OFFSET 移动导致跨页重复返回同一条目，
        // 拒绝本次落库与水位推进；仅比较返回集合自身是否重复，不受服务端版本后置过滤条数差异影响。
        if (sawMultiplePages) {
            val uniqueKeys = allItems.mapTo(hashSetOf()) { item ->
                item.documentId?.takeIf { it.isNotBlank() } ?: "id:${item.id}"
            }
            if (totalDrifted || uniqueKeys.size != allItems.size) {
                throw SyncWindowDriftException(
                    "Sync window drifted for listType=${listType.id}: initialTotal=$expectedTotal, fetched=${allItems.size}, unique=${uniqueKeys.size}"
                )
            }
        }
        return ItemSyncPayload(
            listType = listType,
            categoryDocumentId = categoryDocumentId,
            items = allItems,
            // 多页时取第 1 页 serverTime 作为保守水位下界，确保分页期间新产生的变更在下次增量同步时不会被跳过。
            serverTime = firstPageServerTime ?: lastServerTime,
        )
    }

    /**
     * 合并历史暂缓清理的下架分类队列与本次新收到的下架信号；
     * 若某分类本次重新出现在活跃列表中（服务端重新发布），则立即移出待删队列。
     */
    private fun mergePendingCategoryDeletions(categoryPayload: CategorySyncPayload?): Set<String> {
        val pending = AppSharedStorage.loadPendingCategoryDeletions().toMutableSet()
        if (categoryPayload != null) {
            categoryPayload.deletedDocumentIds.forEach { pending += it }
            categoryPayload.activeCategories.forEach { active ->
                active.documentId?.takeIf { it.isNotBlank() }?.let { pending -= it }
            }
        }
        return pending
    }

    private suspend fun applyCategoryUpsertsInTransaction(payload: CategorySyncPayload) {
        if (payload.activeCategories.isEmpty()) return
        val dao = appDatabase.itemEntityDao()
        payload.activeCategories.forEach { category ->
            dao.upsertCategory(category = category, updateMetadata = true)
        }
    }

    /**
     * 尝试清理全部待删分类；返回仍有条目引用而未能删除的 document_id 集合，供后续同步继续延迟清理。
     */
    private suspend fun applyCategoryDeletionsInTransaction(pendingDocumentIds: Set<String>): Set<String> {
        if (pendingDocumentIds.isEmpty()) return emptySet()
        val dao = appDatabase.itemEntityDao()
        val remaining = linkedSetOf<String>()
        pendingDocumentIds.forEach { documentId ->
            if (!dao.deleteRemoteCategoryIfEmpty(documentId)) {
                remaining += documentId
            }
        }
        return remaining
    }

    private suspend fun applyItemsInTransaction(dataItems: List<com.shifenmiao.model.DataItem>) {
        if (dataItems.isEmpty()) return
        val itemDao = appDatabase.itemEntityDao()
        val itemDataDao = appDatabase.itemDataDao()
        dataItems.forEach { dataItem ->
            // 只删除远程条目；本地用户创建的内容（source = LOCAL）不受影响。
            // 渠道写死隐藏的条目（如 foss 的「广告看看看」）同样走删除分支，
            // 既不下发也清掉本地残留，避免旧版同步过的数据留在这条渠道上。
            if (dataItem.publishedAt.isNullOrBlank() || HiddenItemFilter.isHidden(dataItem.miniProgramId)) {
                // 同步主键 documentId 优先，空时降级数字 id（Go 下发的 tombstone 两种都带）
                itemDao.deleteItemByDocumentId(
                    documentId = dataItem.documentId,
                    remoteId = dataItem.id.takeIf { it > 0 },
                    source = Source.REMOTE,
                )
            } else {
                // item + categories + agent/prompt/data 资源统一写入，link 由 DAO 内部按 listType 决定。
                val itemWithRelation = DataBaseUtils.dataItemToItemWithRelation(dataItem)
                itemDao.insertItemWithCategoriesFromSync(itemWithRelation, itemDataDao)
            }
        }
    }

    private fun saveCategoriesWatermarkIfNewer(serverTime: String?) {
        val parsed = serverTime?.let { SyncTimeUtils.parseIsoTime(it) } ?: return
        if (parsed > AppSharedStorage.loadCategoriesLastSyncAt()) {
            AppSharedStorage.saveCategoriesLastSyncAt(parsed)
        }
    }

    private fun saveItemsWatermarkIfNewer(
        listType: ListItemType,
        categoryDocumentId: String?,
        serverTime: String?,
    ) {
        val parsed = serverTime?.let { SyncTimeUtils.parseIsoTime(it) } ?: return
        if (parsed > AppSharedStorage.loadItemsLastSyncAt(listType.id, categoryDocumentId)) {
            AppSharedStorage.saveItemsLastSyncAt(listType.id, categoryDocumentId, parsed)
        }
    }
}

/**
 * 同步状态机。
 */
sealed interface SyncState {
    data object Idle : SyncState
    data class Loading(val page: Int, val totalPage: Int?) : SyncState
    data object Success : SyncState
    data class Error(val cause: Throwable) : SyncState
}

/** 用户可见同步超时的标记异常, UI 据此展示"网络异常"提示。 */
class SyncTimeoutException : Exception()

/** 多页同步期间服务端发生并发写入导致窗口漂移时的可重试异常。 */
class SyncWindowDriftException(message: String) : Exception(message)
