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

package com.shifenmiao.database.habit.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.shifenmiao.database.habit.entity.HabitCheckInEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitCheckInDao {

    /** 冲突(同 habit+epochDay 已打卡)时忽略,返回 -1。 */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: HabitCheckInEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HabitCheckInEntity)

    @Query("SELECT * FROM habit_check_in WHERE date_epoch_day = :epochDay ORDER BY checked_at ASC")
    fun observeByDate(epochDay: Long): Flow<List<HabitCheckInEntity>>

    /** 日期范围 [startDay, endDay] 内的全部打卡,统计用。 */
    @Query("SELECT * FROM habit_check_in WHERE date_epoch_day BETWEEN :startDay AND :endDay ORDER BY date_epoch_day ASC, checked_at ASC")
    suspend fun getBetween(startDay: Long, endDay: Long): List<HabitCheckInEntity>

    /** 响应式监听日期范围 [startDay, endDay] 内的全部打卡(日常页周历/时间轴用)。 */
    @Query("SELECT * FROM habit_check_in WHERE date_epoch_day BETWEEN :startDay AND :endDay ORDER BY date_epoch_day DESC, checked_at DESC")
    fun observeBetween(startDay: Long, endDay: Long): Flow<List<HabitCheckInEntity>>

    @Query("DELETE FROM habit_check_in WHERE habit_id = :habitId AND date_epoch_day = :epochDay")
    suspend fun deleteByHabitAndDate(habitId: String, epochDay: Long)

    @Query("DELETE FROM habit_check_in WHERE habit_id = :habitId")
    suspend fun deleteByHabitId(habitId: String)
}
