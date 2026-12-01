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

package com.wanbaohe.interfaces.blessing

import kotlinx.coroutines.flow.Flow

/**
 * 祈福墙核心服务接口（无 UI 依赖，供 UI 层与 AI Agent 复用）。
 *
 * @see com.wanbaohe.blessingwall.service.BlessingService
 */
interface BlessingWallService {

    /** 返回当前本地日期（yyyy-MM-dd）。 */
    fun todayString(): String

    /** 为指定祈福主题计数 +1（使用 BlessingType.key，如 "woodenFish"）。 */
    suspend fun blessByKey(typeKey: String)

    /** 保存或清空指定日期的心愿。 */
    suspend fun saveWishByKey(
        typeKey: String,
        content: String,
        date: String = todayString(),
        actorType: String = "USER",
    )

    /** 保存自定义标题与副标题快照（留空表示恢复默认）。 */
    suspend fun saveTabCustomizationByKey(
        typeKey: String,
        title: String,
        subtitle: String,
        actorType: String = "USER",
    )

    /** 观察今日各主题祈福次数（key 为 BlessingType.key）。 */
    fun observeTodayCountsByKey(): Flow<Map<String, Int>>

    /** 观察今天生效的心愿（key 为 BlessingType.key）。 */
    fun observeEffectiveWishesByKey(): Flow<Map<String, String>>
}
