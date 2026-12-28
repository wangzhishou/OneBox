package com.wanbaohe.database.express.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.wanbaohe.database.express.entity.ExpressHistoryEntity
import com.wanbaohe.database.express.entity.ExpressHistorySummary
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpressHistoryDao {

    @Query(
        """
        SELECT id, com, num, phone_last4, alias, is_pinned, state, status_code, is_check,
               latest_context, latest_time, cur_name, last_success_at, last_error_code
        FROM express_history
        ORDER BY is_pinned DESC, last_success_at DESC
        LIMIT 100
        """
    )
    fun observeSummaries(): Flow<List<ExpressHistorySummary>>

    @Query("SELECT * FROM express_history WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<ExpressHistoryEntity?>

    @Query("SELECT * FROM express_history")
    suspend fun getAll(): List<ExpressHistoryEntity>

    @Query("SELECT * FROM express_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ExpressHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ExpressHistoryEntity)

    @Query("UPDATE express_history SET is_pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE express_history SET alias = :alias WHERE id = :id")
    suspend fun setAlias(id: String, alias: String?)

    @Query("UPDATE express_history SET last_error_code = :errorCode, last_queried_at = :queriedAt WHERE id = :id")
    suspend fun updateErrorState(id: String, errorCode: String?, queriedAt: Long)

    @Query("DELETE FROM express_history WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM express_history")
    suspend fun clearAll()

    @Query(
        """
        DELETE FROM express_history WHERE id NOT IN (
            SELECT id FROM express_history ORDER BY is_pinned DESC, last_success_at DESC LIMIT :keep
        )
        """
    )
    suspend fun trimToLimit(keep: Int)
}
