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

package com.wanbaohe.database.weiqi

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "weiqi_game")
data class WeiqiGame(
    @PrimaryKey val id: String,
    val title: String,
    val mode: String,
    val size: Int,
    val komi: Double,
    val handicap: Int,
    val initial: String,
    val firstTurn: String,
    val currentPly: Int,
    val counting: Boolean,
    val dead: String,
    val result: String,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "0") val rewardEligible: Boolean = false,
    @ColumnInfo(defaultValue = "'LOCAL'") val engine: String = "LOCAL",
    @ColumnInfo(defaultValue = "'NORMAL'") val difficulty: String = "NORMAL",
    @ColumnInfo(defaultValue = "0") val practice: Boolean = false,
)

@Entity(
    tableName = "weiqi_ply",
    primaryKeys = ["gameId", "ply"],
    foreignKeys = [ForeignKey(
        entity = WeiqiGame::class, parentColumns = ["id"], childColumns = ["gameId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class WeiqiPly(val gameId: String, val ply: Int, val point: Int)

data class WeiqiRecord(
    @Embedded val game: WeiqiGame,
    @Relation(parentColumn = "id", entityColumn = "gameId") val moves: List<WeiqiPly>,
)

@Dao
abstract class WeiqiDao {
    @Query("SELECT * FROM weiqi_game ORDER BY updatedAt DESC")
    abstract fun history(): Flow<List<WeiqiGame>>

    @Query("SELECT id FROM weiqi_game WHERE :unfinished = 0 OR result = '' ORDER BY updatedAt DESC LIMIT 1")
    abstract suspend fun recent(unfinished: Boolean): String?

    @Transaction
    @Query("SELECT * FROM weiqi_game WHERE id = :id")
    abstract suspend fun load(id: String): WeiqiRecord?

    @Upsert
    protected abstract suspend fun upsert(game: WeiqiGame)

    @Insert
    protected abstract suspend fun insert(plies: List<WeiqiPly>)

    @Query("DELETE FROM weiqi_ply WHERE gameId = :id AND ply >= :fromPly")
    protected abstract suspend fun truncate(id: String, fromPly: Int)

    /** 悔棋、重做只更新游标。改走时在同一事务里删除旧分支并插入新手。 */
    @Transaction
    open suspend fun save(game: WeiqiGame, changes: List<WeiqiPly>) {
        upsert(game)
        if (changes.isNotEmpty()) {
            truncate(game.id, changes.first().ply)
            insert(changes)
        }
    }

    @Query("UPDATE weiqi_game SET title = :title WHERE id = :id")
    abstract suspend fun rename(id: String, title: String)

    @Query("DELETE FROM weiqi_game WHERE id = :id")
    abstract suspend fun delete(id: String)
}
