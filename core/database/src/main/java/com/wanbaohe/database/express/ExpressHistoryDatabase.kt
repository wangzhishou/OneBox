package com.wanbaohe.database.express

import androidx.room.Database
import androidx.room.RoomDatabase
import com.wanbaohe.database.express.dao.ExpressHistoryDao
import com.wanbaohe.database.express.entity.ExpressHistoryEntity

@Database(
    entities = [ExpressHistoryEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class ExpressHistoryDatabase : RoomDatabase() {

    abstract fun expressHistoryDao(): ExpressHistoryDao

    companion object {
        const val DB_NAME: String = "express_history.db"
        const val MAX_HISTORY: Int = 100
    }
}
