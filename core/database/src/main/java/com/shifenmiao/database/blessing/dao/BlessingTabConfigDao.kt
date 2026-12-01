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

package com.shifenmiao.database.blessing.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.shifenmiao.database.blessing.entity.BlessingTabConfigEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlessingTabConfigDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entity: BlessingTabConfigEntity)

    @Query(
        """
        SELECT c.* FROM blessing_tab_config c
        INNER JOIN (
            SELECT type, MAX(date) AS max_date
            FROM blessing_tab_config
            WHERE date <= :targetDate
            GROUP BY type
        ) latest ON c.type = latest.type AND c.date = latest.max_date
        """
    )
    fun observeEffectiveAt(targetDate: String): Flow<List<BlessingTabConfigEntity>>

    @Query("SELECT * FROM blessing_tab_config WHERE date <= :endDate ORDER BY date ASC")
    fun observeUpToDate(endDate: String): Flow<List<BlessingTabConfigEntity>>
}
