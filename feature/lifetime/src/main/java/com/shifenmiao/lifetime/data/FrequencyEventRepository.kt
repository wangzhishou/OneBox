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

package com.shifenmiao.lifetime.data

import com.shifenmiao.database.FeatureDatabase
import com.shifenmiao.database.lifetime.entity.FrequencyEventEntity
import com.shifenmiao.database.lifetime.entity.LifetimeSeedStateEntity
import com.shifenmiao.lifetime.domain.model.FrequencyEvent
import com.shifenmiao.lifetime.domain.model.FrequencyType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 频率事件仓库
 */
@Singleton
class FrequencyEventRepository @Inject constructor(
    private val database: FeatureDatabase,
) {
    private val dao = database.frequencyEventDao()
    private val seedStateDao = database.lifetimeSeedStateDao()
    private val seedMutex = Mutex()

    /**
     * 获取所有启用的事件（Flow）
     */
    val enabledEventsFlow: Flow<List<FrequencyEvent>> = dao.getAllEnabledEvents()
        .map { entities -> entities.map { it.toDomainModel() } }

    /**
     * 获取所有事件
     */
    val allEventsFlow: Flow<List<FrequencyEvent>> = dao.getAllEvents()
        .map { entities -> entities.map { it.toDomainModel() } }

    /**
     * 初始化预设事件（按当前语言库幂等播种，切换语言新建库时会自动重播，删除预置后不会复活）
     */
    suspend fun initializePresetEvents() = seedMutex.withLock {
        if (seedStateDao.isSeeded(SEED_KEY_FREQUENCY_PRESETS)) return@withLock
        if (dao.getPresetEventsCount() > 0) {
            seedStateDao.markSeeded(LifetimeSeedStateEntity(seedKey = SEED_KEY_FREQUENCY_PRESETS))
            return@withLock
        }
        val presetEvents = presetHolidayEvents() + listOf(
            // 日常活动（推荐的默认启用）
            FrequencyEventEntity(
                name = "吃饭",
                iconKey = "Restaurant",
                frequencyType = FrequencyType.DAILY.name,
                timesPerPeriod = 3,
                unit = "顿",
                sortOrder = 10,
                isPreset = true,
                isRecommended = true,
                isEnabled = true
            ),
            FrequencyEventEntity(
                name = "睡觉",
                iconKey = "Bedtime",
                frequencyType = FrequencyType.DAILY.name,
                timesPerPeriod = 1,
                unit = "次",
                sortOrder = 11,
                isPreset = true,
                isRecommended = true,
                isEnabled = true
            ),
            FrequencyEventEntity(
                name = "写日记",
                iconKey = "Edit",
                frequencyType = FrequencyType.DAILY.name,
                timesPerPeriod = 1,
                unit = "篇",
                sortOrder = 12,
                isPreset = true,
                isRecommended = false,
                isEnabled = false
            ),
            FrequencyEventEntity(
                name = "运动",
                iconKey = "FitnessCenter",
                frequencyType = FrequencyType.DAILY.name,
                timesPerPeriod = 2,
                unit = "公里",
                sortOrder = 13,
                isPreset = true,
                isRecommended = false,
                isEnabled = false
            ),
            FrequencyEventEntity(
                name = "看书",
                iconKey = "AutoStories",
                frequencyType = FrequencyType.WEEKLY.name,
                timesPerPeriod = 3,
                unit = "本",
                sortOrder = 20,
                isPreset = true,
                isRecommended = false,
                isEnabled = false
            ),
            FrequencyEventEntity(
                name = "看电影",
                iconKey = "Movie",
                frequencyType = FrequencyType.MONTHLY.name,
                timesPerPeriod = 2,
                unit = "部",
                sortOrder = 21,
                isPreset = true,
                isRecommended = false,
                isEnabled = false
            ),
            FrequencyEventEntity(
                name = "旅行",
                iconKey = "Flight",
                frequencyType = FrequencyType.YEARLY.name,
                timesPerPeriod = 2,
                unit = "次",
                sortOrder = 30,
                isPreset = true,
                isRecommended = false,
                isEnabled = false
            )
        )
        dao.insertEvents(presetEvents)
        seedStateDao.markSeeded(LifetimeSeedStateEntity(seedKey = SEED_KEY_FREQUENCY_PRESETS))
    }

    companion object {
        private const val SEED_KEY_FREQUENCY_PRESETS = "frequency_presets"
    }

    /**
     * 预置节日事件，按系统语言分流：
     * 中文用传统节日（春节/中秋/圣诞），非中文换成国际节日（圣诞/元旦/万圣节）
     */
    private fun presetHolidayEvents(): List<FrequencyEventEntity> {
        return if (Locale.getDefault().language == "zh") {
            listOf(
                // 传统节日（推荐，默认启用）
                FrequencyEventEntity(
                    name = "春节",
                    iconKey = "Celebration",
                    frequencyType = FrequencyType.YEARLY.name,
                    timesPerPeriod = 1,
                    unit = "次",
                    sortOrder = 1,
                    isPreset = true,
                    isRecommended = true,
                    isEnabled = true
                ),
                FrequencyEventEntity(
                    name = "中秋节",
                    iconKey = "Nightlight",
                    frequencyType = FrequencyType.YEARLY.name,
                    timesPerPeriod = 1,
                    unit = "次",
                    sortOrder = 2,
                    isPreset = true,
                    isRecommended = true,
                    isEnabled = true
                ),
                FrequencyEventEntity(
                    name = "圣诞节",
                    iconKey = "Star",
                    frequencyType = FrequencyType.YEARLY.name,
                    timesPerPeriod = 1,
                    unit = "次",
                    sortOrder = 3,
                    isPreset = true,
                    isRecommended = false,
                    isEnabled = false
                )
            )
        } else {
            listOf(
                // 国际节日（推荐的默认启用）
                FrequencyEventEntity(
                    name = "圣诞节",
                    iconKey = "Star",
                    frequencyType = FrequencyType.YEARLY.name,
                    timesPerPeriod = 1,
                    unit = "次",
                    sortOrder = 1,
                    isPreset = true,
                    isRecommended = true,
                    isEnabled = true
                ),
                FrequencyEventEntity(
                    name = "元旦",
                    iconKey = "Flag",
                    frequencyType = FrequencyType.YEARLY.name,
                    timesPerPeriod = 1,
                    unit = "次",
                    sortOrder = 2,
                    isPreset = true,
                    isRecommended = true,
                    isEnabled = true
                ),
                FrequencyEventEntity(
                    name = "万圣节",
                    iconKey = "Star",
                    frequencyType = FrequencyType.YEARLY.name,
                    timesPerPeriod = 1,
                    unit = "次",
                    sortOrder = 3,
                    isPreset = true,
                    isRecommended = false,
                    isEnabled = false
                )
            )
        }
    }

    /**
     * 添加事件
     */
    suspend fun addEvent(event: FrequencyEvent): Long {
        return dao.insertEvent(event.toEntity())
    }

    /**
     * 更新事件
     */
    suspend fun updateEvent(event: FrequencyEvent) {
        dao.updateEvent(event.toEntity())
    }

    /**
     * 删除事件
     */
    suspend fun deleteEvent(event: FrequencyEvent) {
        dao.deleteEvent(event.toEntity())
    }

    /**
     * 切换启用状态
     */
    suspend fun toggleEnabled(id: Long, isEnabled: Boolean) {
        dao.toggleEnabled(id, isEnabled)
    }
}

/**
 * Entity → Domain Model
 */
private fun FrequencyEventEntity.toDomainModel() = FrequencyEvent(
    id = id,
    name = name,
    iconKey = iconKey,
    frequencyType = FrequencyType.valueOf(frequencyType),
    timesPerPeriod = timesPerPeriod,
    unit = unit,
    specificDate = specificDate,
    sortOrder = sortOrder,
    color = color,
    isEnabled = isEnabled,
    isPreset = isPreset,
    isRecommended = isRecommended,
    createdAt = createdAt
)

private fun FrequencyEvent.toEntity() = FrequencyEventEntity(
    id = id,
    name = name,
    iconKey = iconKey,
    frequencyType = frequencyType.name,
    timesPerPeriod = timesPerPeriod,
    unit = unit,
    specificDate = specificDate,
    sortOrder = sortOrder,
    color = color,
    isEnabled = isEnabled,
    isPreset = isPreset,
    isRecommended = isRecommended,
    createdAt = createdAt
)

