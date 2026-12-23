package com.wanbaohe.database.express.repo

import androidx.room.withTransaction
import com.wanbaohe.database.express.ExpressHistoryDatabase
import com.wanbaohe.database.express.dao.ExpressHistoryDao
import com.wanbaohe.database.express.entity.ExpressHistoryEntity
import com.wanbaohe.database.express.entity.ExpressHistorySummary
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExpressHistoryRepository @Inject constructor(
    private val database: ExpressHistoryDatabase,
    private val dao: ExpressHistoryDao,
) {

    fun observeSummaries(): Flow<List<ExpressHistorySummary>> = dao.observeSummaries()

    fun observeById(id: String): Flow<ExpressHistoryEntity?> = dao.observeById(id)

    suspend fun getById(id: String): ExpressHistoryEntity? = dao.getById(id)

    suspend fun saveSuccessSnapshot(entity: ExpressHistoryEntity) {
        database.withTransaction {
            val existing = dao.getById(entity.id)
            dao.upsert(
                entity.copy(
                    alias = existing?.alias,
                    phoneLast4 = entity.phoneLast4 ?: existing?.phoneLast4,
                    isPinned = existing?.isPinned ?: false,
                    createdAt = existing?.createdAt ?: entity.createdAt,
                    lastErrorCode = null,
                )
            )
            dao.trimToLimit(ExpressHistoryDatabase.MAX_HISTORY)
        }
    }

    suspend fun recordError(id: String, errorCode: String, queriedAt: Long) {
        dao.updateErrorState(id, errorCode, queriedAt)
    }

    suspend fun setPinned(id: String, pinned: Boolean) = dao.setPinned(id, pinned)

    suspend fun setAlias(id: String, alias: String?) = dao.setAlias(id, alias?.trim()?.take(30)?.ifEmpty { null })

    suspend fun deleteById(id: String) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()

    suspend fun getAllEntities(): List<ExpressHistoryEntity> = dao.getAll()

    suspend fun restoreEntities(items: List<ExpressHistoryEntity>) {
        if (items.isEmpty()) return
        database.withTransaction { items.forEach { dao.upsert(it) } }
    }
}
