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

package com.wanbaohe.ai.agent.di

import com.shifenmiao.ai.agent.tool.AgentTool
import com.wanbaohe.ai.agent.capability.CapabilityMapProvider
import com.wanbaohe.ai.agent.capability.DefaultCapabilityMapProvider
import com.wanbaohe.ai.agent.guard.AgentDriftRule
import com.wanbaohe.ai.agent.guard.ConsecutiveErrorDriftRule
import com.wanbaohe.ai.agent.guard.DiscoveryStallDriftRule
import com.wanbaohe.ai.agent.guard.DuplicateCallDriftRule
import com.wanbaohe.ai.agent.guard.UserBoundaryDriftRule
import com.wanbaohe.ai.agent.routing.DefaultToolPreRouter
import com.wanbaohe.ai.agent.routing.DefaultToolSynonymExpander
import com.wanbaohe.ai.agent.routing.ToolPreRouter
import com.wanbaohe.ai.agent.routing.ToolSynonymExpander
import com.wanbaohe.ai.agent.tool.GetCapabilitiesTool
import com.wanbaohe.ai.agent.tool.UpdateTaskPlanTool
import com.wanbaohe.ai.agent.validation.SchemaToolArgumentsValidator
import com.wanbaohe.ai.agent.validation.ToolArgumentsValidator
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import dagger.multibindings.IntoSet
import dagger.multibindings.StringKey
import javax.inject.Singleton

/**
 * Hilt bindings for Agent P0/P1 reliability & capability upgrades:
 * - Live capability map provider
 * - Pre-execution schema argument validator
 * - Pluggable runtime anti-drift rules (@IntoSet)
 * - Turn-0 deterministic pre-router & synonym expander
 * - Implicit self-awareness & task-plan tools (@IntoMap)
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class AgentUpgradeModule {

    @Binds
    @Singleton
    abstract fun bindCapabilityMapProvider(
        impl: DefaultCapabilityMapProvider,
    ): CapabilityMapProvider

    @Binds
    @Singleton
    abstract fun bindToolArgumentsValidator(
        impl: SchemaToolArgumentsValidator,
    ): ToolArgumentsValidator

    @Binds
    @Singleton
    abstract fun bindToolSynonymExpander(
        impl: DefaultToolSynonymExpander,
    ): ToolSynonymExpander

    @Binds
    @Singleton
    abstract fun bindToolPreRouter(
        impl: DefaultToolPreRouter,
    ): ToolPreRouter

    @Binds
    @IntoSet
    abstract fun bindUserBoundaryRule(rule: UserBoundaryDriftRule): AgentDriftRule

    @Binds
    @IntoSet
    abstract fun bindDuplicateCallRule(rule: DuplicateCallDriftRule): AgentDriftRule

    @Binds
    @IntoSet
    abstract fun bindConsecutiveErrorRule(rule: ConsecutiveErrorDriftRule): AgentDriftRule

    @Binds
    @IntoSet
    abstract fun bindDiscoveryStallRule(rule: DiscoveryStallDriftRule): AgentDriftRule

    @Binds
    @IntoMap
    @StringKey(GetCapabilitiesTool.TOOL_NAME)
    abstract fun bindGetCapabilitiesTool(tool: GetCapabilitiesTool): AgentTool

    @Binds
    @IntoMap
    @StringKey(UpdateTaskPlanTool.TOOL_NAME)
    abstract fun bindUpdateTaskPlanTool(tool: UpdateTaskPlanTool): AgentTool
}
