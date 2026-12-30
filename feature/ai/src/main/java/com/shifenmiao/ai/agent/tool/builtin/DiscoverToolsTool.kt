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

package com.shifenmiao.ai.agent.tool.builtin

import com.shifenmiao.ai.R
import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolExecutionContext
import com.shifenmiao.ai.agent.tool.AgentToolRegistry
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.ai.agent.tool.ContextAwareAgentTool
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.wanbaohe.ai.agent.capability.CapabilityMapProvider
import com.wanbaohe.ai.agent.routing.ToolQueryMatcher
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/**
 * Tool discovery: searches executable AgentTools by bilingual keywords and/or category.
 *
 * Shares [ToolQueryMatcher] with Turn-0 pre-routing so colloquial terms and synonyms
 * resolve consistently, and returns nearby categories instead of an empty dead-end on zero hits.
 */
class DiscoverToolsTool @Inject constructor(
    private val agentToolRegistry: AgentToolRegistry,
    private val queryMatcher: ToolQueryMatcher,
    private val capabilityMapProvider: CapabilityMapProvider,
    private val textProvider: AgentToolTextProvider
) : AgentTool, ContextAwareAgentTool {

    override val name: String = "discover_tools"

    override val description: String =
        "Search available executable tools by keywords and/or category to load their schemas into the next turn. " +
            "Use discover_apps for navigable UI screens."

    override val title: String =
        textProvider.string(R.string.agent_tool_discover_tools_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_discover_tools_summary)

    override val category: ToolCategory = ToolCategory.SYSTEM

    override val keywords: List<String> =
        textProvider.array(R.array.agent_tool_discover_tools_keywords)

    override val examples: List<String> =
        textProvider.array(R.array.agent_tool_discover_tools_examples)

    override val bootstrap: Boolean = true

    override val visibleToUser: Boolean = true

    override val isDiscoveryTool: Boolean = true

    override val maxResultLength: Int = 8192

    override val requiresConfirmation: Boolean = false

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val sortOrder: Int = -100

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "keywords" to ToolParameterProperty(
                type = "array",
                items = ToolParameterProperty(type = "string"),
                description = "Keywords describing desired actions or intents (e.g. [\"compress\", \"image\", \"压缩\"]). Optional if category is set."
            ),
            "category" to ToolParameterProperty(
                type = "string",
                enum = ToolCategory.entries.map { it.name.lowercase() },
                description = "Optional tool category to browse or narrow search."
            ),
            "limit" to ToolParameterProperty(
                type = "integer",
                description = "Maximum number of tools to return (1-20, default 8)."
            )
        ),
        required = emptyList()
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        return execute(arguments, AgentToolExecutionContext())
    }

    override suspend fun execute(
        arguments: String,
        context: AgentToolExecutionContext
    ): AgentToolResult {
        return runCatching {
            val params = parseArguments(arguments)
            val keywords = params.keywords.orEmpty()
                .mapNotNull { it?.trim() }
                .filter { it.isNotEmpty() }
            val filterCategory = params.category?.trim()?.lowercase()?.let { raw ->
                ToolCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            }
            val limit = (params.limit ?: DEFAULT_LIMIT).coerceIn(1, MAX_LIMIT)

            val allTools = agentToolRegistry.getTools(includeHidden = false)
                .asSequence()
                .filterNot { it.isDiscoveryTool }
                .filterNot { it.name in context.disabledToolNames }
                .toList()

            val matched = queryMatcher.rankByKeywords(
                tools = allTools,
                keywords = keywords,
                category = filterCategory,
                limit = limit,
                minScore = if (keywords.isEmpty()) 0.0 else 0.01,
            )

            val toolNames = matched.map { it.tool.name }
            if (toolNames.isNotEmpty()) {
                // Return compact JSON array of tool names; full schemas are auto-attached next turn.
                AgentToolResult(
                    content = AppJson.encodeToString(toolNames),
                    isError = false
                )
            } else {
                val categoriesSummary = capabilityMapProvider
                    .buildCategoryIndex(context.disabledToolNames)
                    .entries
                    .filter { it.value.isNotEmpty() }
                    .joinToString(", ") { (cat, list) -> "${cat.name.lowercase()}(${list.size})" }
                val fallback = EmptyDiscoveryFallback(
                    matched = emptyList(),
                    availableCategories = categoriesSummary,
                    hint = "No exact tool matched. Browse a category above, try discover_apps for UI screens, or state clearly if unsupported.",
                )
                AgentToolResult(
                    content = AppJson.encodeToString(fallback),
                    isError = false
                )
            }
        }.getOrElse { error ->
            AgentToolResult(
                content = textProvider.string(
                    R.string.agent_tool_discover_tools_failed,
                    error.message ?: textProvider.string(R.string.agent_tool_unknown_error)
                ),
                isError = true
            )
        }
    }

    private fun parseArguments(arguments: String): DiscoverToolsParams {
        if (arguments.isBlank()) return DiscoverToolsParams()
        return AppJson.decodeFromString<DiscoverToolsParams>(arguments)
    }

    @Serializable
    private data class DiscoverToolsParams(
        val keywords: List<String?>? = null,
        val category: String? = null,
        val limit: Int? = null
    )

    @Serializable
    private data class EmptyDiscoveryFallback(
        val matched: List<String>,
        val availableCategories: String,
        val hint: String,
    )

    private companion object {
        const val DEFAULT_LIMIT = 8
        const val MAX_LIMIT = 20
    }
}
