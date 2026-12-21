package com.wanbaohe.constellation.ai.tool

import com.shifenmiao.ai.agent.tool.AgentTool
import com.wanbaohe.constellation.data.DefaultConstellationService
import com.wanbaohe.core.interfaces.constellation.ConstellationService
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ConstellationServiceModule {
    @Binds
    @Singleton
    abstract fun bindConstellationService(impl: DefaultConstellationService): ConstellationService
}

@Module
@InstallIn(SingletonComponent::class)
object ConstellationToolModule {

    @Provides
    @IntoMap
    @StringKey("constellation_query")
    fun provideConstellationQueryTool(tool: ConstellationQueryTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("constellation_synastry")
    fun provideConstellationSynastryTool(tool: ConstellationSynastryTool): AgentTool = tool
}
