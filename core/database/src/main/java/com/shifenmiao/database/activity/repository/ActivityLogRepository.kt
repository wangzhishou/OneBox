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

package com.shifenmiao.database.activity.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.database.activity.dao.ActivityLogDao
import com.shifenmiao.database.activity.entity.ActivityLogEntity
import com.shifenmiao.model.activity.ActivityCategory
import com.shifenmiao.model.activity.ActivityLogEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 活动日志数据仓库 — 唯一的读写入口。
 *
 * 所有 feature 模块通过 [ActivityLogRecorder]（门面）写入，
 * UI 层通过 [observePaged] / [observePagedByCategory] 读取。
 */
@Singleton
class ActivityLogRepository @Inject constructor(
    private val dao: ActivityLogDao
) {

    // ── 写入 ─────────────────────────────────────────

    /**
     * 记录一条活动日志。同 [ActivityLogEntry.dedupKey] 的旧记录会被覆盖。
     */
    suspend fun record(entry: ActivityLogEntry): Long {
        return dao.upsert(entry.toEntity())
    }

    // ── 读取 ─────────────────────────────────────────

    /**
     * 分页观察全部日志（按时间降序）。
     */
    fun observePaged(pageSize: Int = 20): Flow<PagingData<ActivityLogEntry>> {
        return Pager(
            // 关掉占位: 占位行先以 0 高度进列表, 数据库回填后 key 从 placeholder 换成真实 id,
            // LazyColumn 会把视口锚在旧行上, 发现页内容一长就不再停在顶部。
            config = PagingConfig(
                pageSize = pageSize,
                prefetchDistance = 2,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = { dao.pagingSource() }
        ).flow.map { pagingData -> pagingData.map { it.toDomain() } }
    }

    /**
     * 分页观察某一分类的日志。
     */
    fun observePagedByCategory(
        category: ActivityCategory,
        pageSize: Int = 20
    ): Flow<PagingData<ActivityLogEntry>> {
        return Pager(
            config = PagingConfig(
                pageSize = pageSize,
                prefetchDistance = 2,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = { dao.pagingSourceByCategory(category.name) }
        ).flow.map { pagingData -> pagingData.map { it.toDomain() } }
    }

    /**
     * 分页观察聚合分类 + 关键词联合筛选日志（全部关闭占位避免回填跳动）。
     */
    fun observePagedFiltered(
        categories: List<ActivityCategory>? = null,
        query: String = "",
        pageSize: Int = 20,
    ): Flow<PagingData<ActivityLogEntry>> {
        val trimmedQuery = query.trim()
        val categoryNames = categories?.map { it.name }?.takeIf { it.isNotEmpty() }
        return Pager(
            config = PagingConfig(
                pageSize = pageSize,
                prefetchDistance = 2,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = {
                when {
                    categoryNames != null && trimmedQuery.isNotEmpty() ->
                        dao.pagingSourceByCategoriesAndQuery(categoryNames, trimmedQuery)
                    categoryNames != null ->
                        dao.pagingSourceByCategories(categoryNames)
                    trimmedQuery.isNotEmpty() ->
                        dao.pagingSourceByQuery(trimmedQuery)
                    else ->
                        dao.pagingSource()
                }
            }
        ).flow.map { pagingData -> pagingData.map { it.toDomain() } }
    }

    /**
     * 响应式观察足迹总数。
     */
    fun observeCount(): Flow<Int> = dao.observeCount()

    // ── 删除 ─────────────────────────────────────────

    suspend fun deleteById(id: Long): Int = dao.deleteById(id)

    suspend fun deleteByDedupKey(dedupKey: String): Int = dao.deleteByDedupKey(dedupKey)


    suspend fun deleteByCategoryAndAnyPayloadContains(
        category: ActivityCategory,
        primaryPayloadFragment: String,
        secondaryPayloadFragment: String,
    ): Int {
        return dao.deleteByCategoryAndAnyPayloadContains(
            category = category.name,
            primaryPayloadFragment = primaryPayloadFragment,
            secondaryPayloadFragment = secondaryPayloadFragment,
        )
    }

    suspend fun deleteAll() = dao.deleteAll()

    // ── 查询 ─────────────────────────────────────────

    suspend fun getById(id: Long): ActivityLogEntry? = dao.getById(id)?.toDomain()

    suspend fun getByDedupKey(dedupKey: String): ActivityLogEntry? =
        dao.getByDedupKey(dedupKey)?.toDomain()

    /**
     * 查询某个 screenRoute 前缀下的最近记录。
     */
    suspend fun getRecentByScreenRoute(routePrefix: String, limit: Int = 20): List<ActivityLogEntry> =
        dao.getRecentByScreenRoute(routePrefix, limit).map { it.toDomain() }

    /**
     * 按 screenRoute 前缀 + 标题模糊搜索。
     */
    suspend fun searchByScreenRoute(routePrefix: String, query: String, limit: Int = 20): List<ActivityLogEntry> =
        dao.searchByScreenRoute(routePrefix, query, limit).map { it.toDomain() }
}

// ── Mapper ───────────────────────────────────────────

internal fun ActivityLogEntry.toEntity() = ActivityLogEntity(
    id = id,
    category = category.name,
    appTitle = appTitle,
    title = title,
    description = description,
    screenRoute = screenRoute,
    payload = payload,
    thumbnailUri = thumbnailUri,
    dedupKey = dedupKey,
    createdAt = createdAt
)

internal fun ActivityLogEntity.toDomain() = ActivityLogEntry(
    id = id,
    category = ActivityCategory.fromName(category),
    appTitle = appTitle,
    title = title,
    description = description,
    screenRoute = screenRoute,
    payload = payload,
    thumbnailUri = thumbnailUri,
    dedupKey = dedupKey,
    createdAt = createdAt
)

