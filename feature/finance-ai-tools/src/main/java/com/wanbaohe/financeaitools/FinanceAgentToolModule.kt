package com.wanbaohe.financeaitools

import com.shifenmiao.ai.agent.tool.AgentTool
import com.wanbaohe.financeaitools.tools.LoanTrackerAgentTool
import com.wanbaohe.financeaitools.tools.MoneyNotesAgentTool
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey

@Module
@InstallIn(SingletonComponent::class)
object FinanceAgentToolModule {
    @Provides
    @IntoMap
    @StringKey("money_notes")
    fun provideMoneyNotesAgentTool(tool: MoneyNotesAgentTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("loan_tracker")
    fun provideLoanTrackerAgentTool(tool: LoanTrackerAgentTool): AgentTool = tool
}
