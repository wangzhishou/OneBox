package com.wanbaohe.express.di

import com.wanbaohe.express.data.remote.ExpressApiService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ExpressNetworkModule {

    @Provides
    @Singleton
    fun provideExpressApiService(@Named("DefaultRetrofit") retrofit: Retrofit): ExpressApiService =
        retrofit.create(ExpressApiService::class.java)
}
