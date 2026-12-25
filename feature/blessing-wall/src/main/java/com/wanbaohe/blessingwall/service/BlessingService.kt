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

package com.wanbaohe.blessingwall.service

import android.content.Context
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.database.blessing.repo.BlessingRepository
import com.wanbaohe.blessingwall.R
import com.wanbaohe.blessingwall.model.BlessingTabCustomization
import com.wanbaohe.blessingwall.model.BlessingTabCustomizationSnapshot
import com.wanbaohe.blessingwall.model.BlessingType
import com.wanbaohe.blessingwall.model.DailyBlessingRecord
import com.wanbaohe.interfaces.blessing.BlessingWallService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlessingService @Inject constructor(
    private val repository: BlessingRepository,
    private val activityLogRecorder: ActivityLogRecorder,
    @ApplicationContext private val context: Context,
) : BlessingWallService {
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    override fun todayString(): String = LocalDate.now().format(dateFormatter)

    suspend fun bless(type: BlessingType, times: Int = 1) {
        val count = times.coerceIn(1, 10)
        val today = todayString()
        repeat(count) {
            repository.incrementCount(date = today, type = type.key)
        }
    }

    override suspend fun blessByKey(typeKey: String) {
        val type = BlessingType.fromKey(typeKey) ?: return
        bless(type)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTodayCounts(): Flow<Map<BlessingType, Int>> {
        return observeCurrentDate().flatMapLatest(::observeCounts)
    }

    override fun observeTodayCountsByKey(): Flow<Map<String, Int>> {
        return observeTodayCounts().map { map -> map.mapKeys { it.key.key } }
    }

    fun observeCounts(date: String): Flow<Map<BlessingType, Int>> {
        return repository.observeByDate(date).map { records ->
            val byKey = records.associateBy { it.type }
            BlessingType.entries.associateWith { type ->
                byKey[type.key]?.count ?: 0
            }
        }
    }

    fun observeMonthRecords(yearMonth: String): Flow<List<DailyBlessingRecord>> {
        val start = "$yearMonth-01"
        val end = "$yearMonth-31"
        return combine(
            repository.observeInDateRange(start, end),
            repository.observeWishesInDateRange(start, end),
        ) { records, wishes ->
            val recordsByDate = records.groupBy { it.date }
            val wishesByDate = wishes.filter { it.content.isNotBlank() }.groupBy { it.date }
            // 按祈福记录与非空心愿的日期并集聚合，避免“只写心愿未点祈福”的日期在记录页丢失
            val allDates = (recordsByDate.keys + wishesByDate.keys).sortedDescending()
            allDates.map { date ->
                val dayRecords = recordsByDate[date].orEmpty().associateBy { it.type }
                val dayWishes = wishesByDate[date].orEmpty().associateBy { it.type }
                DailyBlessingRecord(
                    date = date,
                    counts = BlessingType.entries.associateWith { type ->
                        dayRecords[type.key]?.count ?: 0
                    },
                    wishes = BlessingType.entries.associateWith { type ->
                        dayWishes[type.key]?.content.orEmpty()
                    },
                    total = dayRecords.values.sumOf { it.count },
                )
            }
        }
    }

    /**
     * 今天墙上的心愿：通过 SQL 查询每个主题当天或最近一条非空心愿，避免全表扫描。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeEffectiveWishes(): Flow<Map<BlessingType, String>> {
        return observeCurrentDate().flatMapLatest { today ->
            repository.observeEffectiveWishes(today).map { wishes ->
                val byKey = wishes.associateBy { it.type }
                BlessingType.entries.associateWith { type ->
                    byKey[type.key]?.content.orEmpty()
                }
            }
        }
    }

    override fun observeEffectiveWishesByKey(): Flow<Map<String, String>> {
        return observeEffectiveWishes().map { map -> map.mapKeys { it.key.key } }
    }

    fun observeWishes(date: String): Flow<Map<BlessingType, String>> {
        return repository.observeWishesByDate(date).map { wishes ->
            val byKey = wishes.associateBy { it.type }
            BlessingType.entries.associateWith { type ->
                byKey[type.key]?.content.orEmpty()
            }
        }
    }

    suspend fun saveWish(
        type: BlessingType,
        content: String,
        date: String = todayString(),
        actorType: String = "USER",
        displayTitle: String = "",
    ) {
        val trimmed = content.trim()
        repository.saveWish(
            date = date,
            type = type.key,
            content = trimmed,
        )
        if (trimmed.isNotEmpty()) {
            val appTitle = context.getString(R.string.blessing_wall_title)
            val title = displayTitle.ifBlank { appTitle }
            activityLogRecorder.recordBlessingWall(
                typeKey = type.key,
                date = date,
                actorType = actorType,
                actionType = "SAVE_WISH",
                title = title,
                description = trimmed,
                appTitle = appTitle,
            )
        }
    }

    override suspend fun saveWishByKey(
        typeKey: String,
        content: String,
        date: String,
        actorType: String,
    ) {
        val type = BlessingType.fromKey(typeKey) ?: return
        saveWish(type = type, content = content, date = date, actorType = actorType)
    }

    suspend fun recordPosterShared(
        type: BlessingType,
        date: String,
        displayTitle: String,
        wish: String,
    ) {
        val appTitle = context.getString(R.string.blessing_wall_title)
        activityLogRecorder.recordBlessingWall(
            typeKey = type.key,
            date = date,
            actorType = "USER",
            actionType = "SHARE_POSTER",
            title = displayTitle.ifBlank { appTitle },
            description = wish.ifBlank { context.getString(R.string.blessing_share) },
            appTitle = appTitle,
        )
    }

    fun observeTabCustomizationSnapshotsUpTo(
        endDate: String,
    ): Flow<List<BlessingTabCustomizationSnapshot>> {
        return repository.observeTabConfigsUpTo(endDate).map { configs ->
            configs.mapNotNull { config ->
                BlessingType.fromKey(config.type)?.let { type ->
                    BlessingTabCustomizationSnapshot(
                        date = config.date,
                        type = type,
                        title = config.title,
                        subtitle = config.subtitle,
                    )
                }
            }
        }
    }

    fun observeEffectiveTabCustomizations(
        date: String,
    ): Flow<Map<BlessingType, BlessingTabCustomization>> {
        return repository.observeEffectiveTabConfigs(date).map { configs ->
            configs.mapNotNull { config ->
                BlessingType.fromKey(config.type)?.let { type ->
                    type to BlessingTabCustomization(
                        title = config.title,
                        subtitle = config.subtitle,
                    )
                }
            }.toMap()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTodayEffectiveTabCustomizations(): Flow<Map<BlessingType, BlessingTabCustomization>> {
        return observeCurrentDate().flatMapLatest(::observeEffectiveTabCustomizations)
    }

    suspend fun saveTabCustomization(
        type: BlessingType,
        title: String,
        subtitle: String,
    ) {
        repository.saveTabConfig(
            date = todayString(),
            type = type.key,
            title = title.trim(),
            subtitle = subtitle.trim(),
        )
    }

    override suspend fun saveTabCustomizationByKey(
        typeKey: String,
        title: String,
        subtitle: String,
        actorType: String,
    ) {
        val type = BlessingType.fromKey(typeKey) ?: return
        saveTabCustomization(type = type, title = title, subtitle = subtitle)
    }

    private fun observeCurrentDate(): Flow<String> = flow {
        while (true) {
            emit(todayString())
            delay(millisUntilTomorrow())
        }
    }.distinctUntilChanged()

    private fun millisUntilTomorrow(): Long {
        val now = ZonedDateTime.now()
        val tomorrow = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        return Duration.between(now, tomorrow).toMillis().coerceAtLeast(1_000L)
    }
}
