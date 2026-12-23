package com.wanbaohe.express.ai.tool

import com.shifenmiao.ai.agent.tool.AgentTool
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey

@Module
@InstallIn(SingletonComponent::class)
object ExpressToolModule {

    @Provides
    @IntoMap
    @StringKey("query_express")
    fun provideQueryExpressTool(tool: QueryExpressTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("list_express_history")
    fun provideListExpressHistoryTool(tool: ListExpressHistoryTool): AgentTool = tool
}
