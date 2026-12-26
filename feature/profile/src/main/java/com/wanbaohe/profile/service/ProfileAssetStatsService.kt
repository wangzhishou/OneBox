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

package com.wanbaohe.profile.service

import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.activity.repository.ActivityLogRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * 个人中心资产统计 Service：
 * - 收口数据库读取逻辑，避免 ProfileScreen UI 层直接触碰 DAO；
 * - 收藏计数与 `FavoritesHubComponent` 共享同一可见性过滤口径（渠道白名单 + 隐藏条目过滤），
 *   确保个人中心卡片数字与进入「我的收藏」后的条目总数严格一致。
 */
@Singleton
class ProfileAssetStatsService @Inject constructor(
    private val appDatabase: AppDatabase,
    private val activityLogRepository: ActivityLogRepository,
) {
    fun observeVisibleFavoritedCount(): Flow<Int> =
        appDatabase.itemEntityDao().getFavoritedItems()
            .map { items ->
                items.count { entry ->
                    BaseUtils.isShowByIdString(entry.item.miniProgramId) &&
                        !BaseUtils.isHiddenId(entry.item.id)
                }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    fun observeRecentActivityCount(): Flow<Int> =
        activityLogRepository.observeCount()
            .distinctUntilChanged()
}
