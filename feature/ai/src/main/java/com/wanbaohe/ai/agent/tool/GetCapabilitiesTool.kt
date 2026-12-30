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

package com.wanbaohe.ai.agent.tool

import com.shifenmiao.ai.R
import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolExecutionContext
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.ai.agent.tool.AppNavigationCatalogRepository
import com.shifenmiao.ai.agent.tool.ContextAwareAgentTool
import com.shifenmiao.ai.skill.SkillRepository
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.wanbaohe.ai.agent.capability.CapabilityMapProvider
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import javax.inject.Inject

/**
 * Implicit self-awareness tool returning live OneBox capabilities (tools, screens, skills).
 *
 * Built from live in-memory registries so the overview is always accurate for the active
 * build flavor and conversation tool policy, with optional compact A2UI card guidance.
 */
class GetCapabilitiesTool @Inject constructor(
    private val capabilityMapProvider: CapabilityMapProvider,
    private val appNavigationCatalogRepository: AppNavigationCatalogRepository,
    private val skillRepository: SkillRepository,
    private val textProvider: AgentToolTextProvider,
) : AgentTool, ContextAwareAgentTool {

    companion object {
        const val TOOL_NAME = "get_capabilities"
        private const val MAX_TOOLS_OVERVIEW = 8
        private const val MAX_TOOLS_DETAIL = 25
        private const val MAX_SCREENS = 10
    }

    override val name: String = TOOL_NAME

    override val description: String =
        "Inspect live OneBox capabilities (executable tools by category, app screens, enabled skills). " +
            "Call this when the user asks what you/OneBox can do or wants to explore a category."

    override val title: String =
        textProvider.string(R.string.agent_tool_get_capabilities_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_get_capabilities_summary)

    override val category: ToolCategory = ToolCategory.SYSTEM

    override val visibleToUser: Boolean = false

    override val isDiscoveryTool: Boolean = true

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val maxResultLength: Int = 8192

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "category" to ToolParameterProperty(
                type = "string",
                enum = ToolCategory.entries.map { it.name.lowercase() },
                description = "Optional category filter to list detailed tools for a single domain.",
            ),
            "include_screens" to ToolParameterProperty(
                type = "boolean",
                description = "Include sample navigable app screens with deeplinks (default true).",
            ),
        ),
        required = emptyList(),
    )

    override suspend fun execute(arguments: String): AgentToolResult =
        execute(arguments, AgentToolExecutionContext())

    override suspend fun execute(
        arguments: String,
        context: AgentToolExecutionContext,
    ): AgentToolResult {
        return runCatching {
            val params = if (arguments.isBlank()) Params() else AppJson.decodeFromString<Params>(arguments)
            val filterCategory = params.category?.trim()?.lowercase()?.let { raw ->
                ToolCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            }
            val includeScreens = params.includeScreens ?: true

            val grouped = capabilityMapProvider.buildCategoryIndex(context.disabledToolNames)
            val selectedGroups = if (filterCategory != null) {
                mapOf(filterCategory to grouped[filterCategory].orEmpty())
            } else {
                grouped
            }

            val perDomainLimit = if (filterCategory != null) MAX_TOOLS_DETAIL else MAX_TOOLS_OVERVIEW
            val domains = selectedGroups.entries
                .filter { it.value.isNotEmpty() }
                .map { (cat, tools) ->
                    DomainCapability(
                        category = cat.name.lowercase(),
                        count = tools.size,
                        tools = tools.take(perDomainLimit).map { item ->
                            ToolBrief(
                                name = item.name,
                                title = item.title.ifBlank { item.name },
                                summary = item.summary.take(60).takeIf { it.isNotBlank() },
                            )
                        },
                    )
                }

            val screens = if (includeScreens) {
                val categoryKeywords = if (filterCategory != null) {
                    selectedGroups[filterCategory].orEmpty()
                        .asSequence()
                        .flatMap { item ->
                            sequenceOf(item.title) + item.keywords.asSequence().take(2)
                        }
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .take(6)
                        .toList()
                } else {
                    emptyList()
                }
                appNavigationCatalogRepository.searchTargets(
                    query = "",
                    keywords = categoryKeywords,
                    limit = MAX_SCREENS,
                ).mapNotNull { entry ->
                    val link = entry.deeplink.trim()
                    if (link.isBlank()) null else ScreenBrief(title = entry.title, deeplink = link)
                }
            } else {
                emptyList()
            }

            val enabledSkills = skillRepository.skills.value
                .filter { it.enabled }
                .map { it.name }

            val response = CapabilityOverviewResponse(
                totalTools = grouped.values.sumOf { it.size },
                domains = domains,
                sampleScreens = screens.takeIf { it.isNotEmpty() },
                skills = enabledSkills.takeIf { it.isNotEmpty() },
                presentationHint = "Group capabilities concisely in the user's language into direct actions vs openable [Title](deeplink) screens. " +
                    "Optionally append a compact ```a2ui block with 3-4 one-tap Button actions: " +
                    "{\"components\":[{\"id\":\"root\",\"component\":\"Column\",\"spacing\":8,\"children\":[\"b1\",\"b2\"]}," +
                    "{\"id\":\"b1\",\"component\":\"Button\",\"label\":\"...\",\"variant\":\"tonal\",\"action\":{\"event\":{\"name\":\"submit\",\"wantResponse\":true,\"context\":{\"prompt\":\"...\"}}}}]}",
            )

            AgentToolResult(
                content = AppJson.encodeToString(response),
                isError = false,
            )
        }.getOrElse { error ->
            AgentToolResult(
                content = "Failed to inspect capabilities: ${error.message ?: "unknown error"}",
                isError = true,
            )
        }
    }

    @Serializable
    private data class Params(
        val category: String? = null,
        @SerialName("include_screens")
        val includeScreens: Boolean? = null,
    )

    @Serializable
    private data class CapabilityOverviewResponse(
        val totalTools: Int,
        val domains: List<DomainCapability>,
        val sampleScreens: List<ScreenBrief>? = null,
        val skills: List<String>? = null,
        val presentationHint: String,
    )

    @Serializable
    private data class DomainCapability(
        val category: String,
        val count: Int,
        val tools: List<ToolBrief>,
    )

    @Serializable
    private data class ToolBrief(
        val name: String,
        val title: String,
        val summary: String? = null,
    )

    @Serializable
    private data class ScreenBrief(
        val title: String,
        val deeplink: String,
    )
}
