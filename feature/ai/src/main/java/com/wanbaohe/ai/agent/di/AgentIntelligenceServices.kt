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

import com.wanbaohe.ai.agent.capability.CapabilityMapProvider
import com.wanbaohe.ai.agent.plan.TaskPlanStore
import com.wanbaohe.ai.agent.routing.ToolPreRouter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Facade bundle grouping runtime agent intelligence services so chat components
 * stay lean and extensible without constructor churn.
 */
@Singleton
class AgentIntelligenceServices @Inject constructor(
    val capabilityMapProvider: CapabilityMapProvider,
    val toolPreRouter: ToolPreRouter,
    val taskPlanStore: TaskPlanStore,
)
