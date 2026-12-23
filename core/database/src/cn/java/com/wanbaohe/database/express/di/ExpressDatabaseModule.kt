package com.wanbaohe.database.express.di

import android.content.Context
import androidx.room.Room
import com.wanbaohe.database.express.ExpressHistoryDatabase
import com.wanbaohe.database.express.dao.ExpressHistoryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ExpressDatabaseModule {

    @Provides
    @Singleton
    fun provideExpressHistoryDatabase(@ApplicationContext context: Context): ExpressHistoryDatabase =
        Room.databaseBuilder(context, ExpressHistoryDatabase::class.java, ExpressHistoryDatabase.DB_NAME)
            .build()

    @Provides
    fun provideExpressHistoryDao(database: ExpressHistoryDatabase): ExpressHistoryDao =
        database.expressHistoryDao()
}
