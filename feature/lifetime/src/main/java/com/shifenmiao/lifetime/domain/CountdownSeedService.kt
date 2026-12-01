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

package com.shifenmiao.lifetime.domain

import com.shifenmiao.database.FeatureDatabase
import com.shifenmiao.database.lifetime.entity.LifetimeSeedStateEntity
import com.shifenmiao.lifetime.data.CountdownEventRepository
import com.shifenmiao.lifetime.data.holiday.HolidayProvider
import com.shifenmiao.lifetime.data.holiday.PresetHoliday
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 倒数日种子服务：
 * - 首次进入当前语言库时插入 [HolidayProvider] 给出的未来 [withinDays] 天节日
 * - 幂等：播种标记存在 FeatureDatabase 库内表 `lifetime_seed_state`，与按语言分库的作用域天然对齐；
 *   切语言新建空库会自动重新播种，同库内用户删光节日后不会复活
 */
@Singleton
class CountdownSeedService @Inject constructor(
    private val database: FeatureDatabase,
    private val repository: CountdownEventRepository,
    private val holidayProvider: HolidayProvider,
) {
    private val seedStateDao = database.lifetimeSeedStateDao()
    private val seedMutex = Mutex()

    suspend fun seedIfNeeded(
        now: LocalDate = LocalDate.now(),
        withinDays: Long = DEFAULT_LOOKAHEAD_DAYS,
    ) = seedMutex.withLock {
        if (seedStateDao.isSeeded(SEED_KEY_COUNTDOWN_PRESETS)) return@withLock
        // 老库升级上来时库里已有预置节日，直接补标记，避免重复插入
        if (repository.getPresetCountdownsCount() > 0) {
            seedStateDao.markSeeded(LifetimeSeedStateEntity(seedKey = SEED_KEY_COUNTDOWN_PRESETS))
            return@withLock
        }
        val presets = holidayProvider.upcomingHolidays(now, withinDays)
        if (presets.isEmpty()) return@withLock
        repository.insertPresets(presets.map { it.toEntity() })
        seedStateDao.markSeeded(LifetimeSeedStateEntity(seedKey = SEED_KEY_COUNTDOWN_PRESETS))
    }

    companion object {
        const val DEFAULT_LOOKAHEAD_DAYS = 90L
        private const val SEED_KEY_COUNTDOWN_PRESETS = "countdown_presets"
    }
}

private fun PresetHoliday.toEntity() = com.shifenmiao.database.lifetime.entity.CountdownEventEntity(
    name = name,
    iconKey = iconKey,
    targetDate = targetDate?.toEpochDay(),
    isLunarTarget = isLunar,
    lunarMonth = lunarMonth,
    lunarDay = lunarDay,
    note = null,
    color = null,
    sortOrder = sortOrder,
    isPreset = true,
    isFromHoliday = true,
    createdAt = System.currentTimeMillis(),
)
