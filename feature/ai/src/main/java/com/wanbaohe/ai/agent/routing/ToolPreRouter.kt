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

package com.wanbaohe.ai.agent.routing

import com.shifenmiao.ai.agent.tool.AgentToolRegistry
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turn-0 deterministic pre-router.
 *
 * Runs locally (<5ms) on the user's message to silently pre-attach high-confidence tools
 * into Turn-1 `tools`, eliminating an extra `discover_tools` round-trip for common actions
 * while keeping Turn-1 lean for casual Q&A.
 */
interface ToolPreRouter {
    fun selectInitialTools(
        userQuery: String,
        disabledToolNames: Set<String> = emptySet(),
        maxTools: Int = DEFAULT_MAX_TOOLS,
    ): List<String>

    companion object {
        const val DEFAULT_MAX_TOOLS = 6
    }
}

@Singleton
class DefaultToolPreRouter @Inject constructor(
    private val agentToolRegistry: AgentToolRegistry,
    private val queryMatcher: ToolQueryMatcher,
) : ToolPreRouter {

    override fun selectInitialTools(
        userQuery: String,
        disabledToolNames: Set<String>,
        maxTools: Int,
    ): List<String> {
        val trimmed = userQuery.trim()
        if (trimmed.length < 2 || maxTools <= 0) return emptyList()

        val candidates = agentToolRegistry.getVisibleTools()
            .asSequence()
            .filterNot { it.isDiscoveryTool }
            .filterNot { it.name in disabledToolNames }
            .filterNot { it.name == "ask_user" }
            // Never silently pre-attach dangerous or confirmation-gated tools on Turn-0;
            // the LLM should discover them explicitly when genuinely needed.
            .filterNot { it.riskLevel == ToolRiskLevel.DANGEROUS || it.requiresConfirmation }
            .toList()

        if (candidates.isEmpty()) return emptyList()

        val matches = queryMatcher.rankByQuery(
            tools = candidates,
            rawQuery = trimmed,
            limit = maxTools,
            minScore = MIN_CONFIDENCE_SCORE,
        ).filter { it.strongConceptHits >= 1 }
        if (matches.isEmpty()) return emptyList()

        val directNames = matches.map { it.tool.name }
        return agentToolRegistry.resolveDependencies(directNames)
            .filterNot { it in disabledToolNames }
            .take(maxTools + MAX_DEPENDENCY_OVERFLOW)
    }

    private companion object {
        /** Requires strong non-inflated concept signal so casual Q&A gets zero extra schemas. */
        const val MIN_CONFIDENCE_SCORE = 5.5
        const val MAX_DEPENDENCY_OVERFLOW = 2
    }
}
