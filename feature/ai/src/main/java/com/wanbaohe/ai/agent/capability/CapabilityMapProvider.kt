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

package com.wanbaohe.ai.agent.capability

import com.shifenmiao.ai.agent.tool.AgentToolRegistry
import com.shifenmiao.model.ai.tool.ToolCatalogItem
import com.shifenmiao.model.ai.tool.ToolCategory
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates a compact, live English capability map from the in-memory tool registry.
 *
 * Single source of truth: automatically reflects flavor isolation, newly added tools,
 * and per-conversation disabled tools without manual prompt maintenance.
 */
interface CapabilityMapProvider {
    fun buildCompactMap(disabledToolNames: Set<String> = emptySet()): String
    fun buildCategoryIndex(disabledToolNames: Set<String> = emptySet()): Map<ToolCategory, List<ToolCatalogItem>>
}

@Singleton
class DefaultCapabilityMapProvider @Inject constructor(
    private val agentToolRegistry: AgentToolRegistry,
) : CapabilityMapProvider {

    override fun buildCategoryIndex(
        disabledToolNames: Set<String>,
    ): Map<ToolCategory, List<ToolCatalogItem>> {
        val visible = agentToolRegistry.getVisibleTools()
        if (visible.isEmpty()) return emptyMap()
        return visible.asSequence()
            .filterNot { it.isDiscoveryTool }
            .filterNot { it.name in disabledToolNames }
            .sortedWith(compareBy<ToolCatalogItem> { it.sortOrder }.thenBy { it.name })
            .groupBy { it.category }
    }

    override fun buildCompactMap(disabledToolNames: Set<String>): String {
        val grouped = buildCategoryIndex(disabledToolNames)
        if (grouped.isEmpty()) return ""

        val totalCount = grouped.values.sumOf { it.size }
        val discoveryHint = if ("discover_tools" !in disabledToolNames) {
            "call discover_tools by keywords/category, or get_capabilities when user asks what you can do"
        } else {
            "call get_capabilities when user asks what you can do"
        }
        return buildString {
            appendLine("OneBox live tool domains ($totalCount tools; $discoveryHint):")
            for (category in CATEGORY_ORDER) {
                val tools = grouped[category].orEmpty()
                if (tools.isEmpty()) continue
                val samples = tools.take(MAX_SAMPLES_PER_CATEGORY).joinToString(", ") { it.name }
                val suffix = if (tools.size > MAX_SAMPLES_PER_CATEGORY) ", +${tools.size - MAX_SAMPLES_PER_CATEGORY}" else ""
                append("- ")
                append(category.name.lowercase())
                append('(')
                append(tools.size)
                append("): ")
                append(samples)
                appendLine(suffix)
            }
        }.trimEnd()
    }

    private companion object {
        const val MAX_SAMPLES_PER_CATEGORY = 6

        val CATEGORY_ORDER = listOf(
            ToolCategory.BUSINESS,
            ToolCategory.IMAGE,
            ToolCategory.MEDIA,
            ToolCategory.FILE,
            ToolCategory.NETWORK,
            ToolCategory.KNOWLEDGE,
            ToolCategory.DEVICE,
            ToolCategory.SYSTEM,
            ToolCategory.FORM,
            ToolCategory.PROMPT,
        )
    }
}
