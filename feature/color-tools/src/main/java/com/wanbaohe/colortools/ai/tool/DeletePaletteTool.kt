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

package com.wanbaohe.colortools.ai.tool

import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.wanbaohe.colortools.R
import com.wanbaohe.colortools.domain.ColorPaletteService
import com.wanbaohe.colortools.domain.PaletteDeleteResult
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import javax.inject.Inject

/**
 * AI Agent 工具：删除一组调色板（按名称或 id，统一委托 [ColorPaletteService]）。
 */
class DeletePaletteTool @Inject constructor(
    private val paletteService: ColorPaletteService,
    textProvider: AgentToolTextProvider
) : BasePaletteTool(textProvider) {

    override val name: String = "palette_delete"

    override val description: String =
        textProvider.raw(R.raw.agent_tool_description_palette_delete)

    override val title: String =
        textProvider.string(R.string.agent_tool_palette_delete_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_palette_delete_summary)

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SENSITIVE

    override val requiresConfirmation: Boolean = true

    override val parallelizable: Boolean = false

    override val sortOrder: Int = 49

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "name" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(
                    R.string.agent_tool_palette_delete_param_name
                )
            ),
            "id" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(
                    R.string.agent_tool_palette_delete_param_id
                )
            )
        )
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        return runCatching {
            val params = parseArguments(arguments)
            when (
                val result = paletteService.deletePalette(
                    id = params.id,
                    name = params.name,
                    actorType = ColorPaletteService.ACTOR_AGENT,
                    source = ColorPaletteService.SOURCE_AGENT_DELETE
                )
            ) {
                PaletteDeleteResult.MissingTarget -> errorResult(
                    action = "delete",
                    reasonCode = "missing_target",
                    message = textProvider.string(R.string.agent_tool_palette_delete_missing_target)
                )

                is PaletteDeleteResult.NotFound -> errorResult(
                    action = "delete",
                    reasonCode = "not_found",
                    message = textProvider.string(R.string.agent_tool_palette_delete_not_found),
                    validOptions = mapOf(
                        "names" to result.existingPalettes.map { it.name },
                        "ids" to result.existingPalettes.map { it.id }
                    )
                )

                is PaletteDeleteResult.Success -> successResult(
                    action = "delete",
                    message = textProvider.string(R.string.agent_tool_palette_delete_ok),
                    extra = mapOf(
                        "deleted_id" to result.deleted.id,
                        "deleted_name" to result.deleted.name,
                        "remaining" to result.remainingCount
                    )
                )
            }
        }.getOrElse { failureResult(action = "delete", error = it) }
    }

    private fun parseArguments(arguments: String): DeleteParams {
        if (arguments.isBlank()) return DeleteParams()
        return runCatching {
            AppJson.decodeFromString<DeleteParams>(arguments)
        }.getOrDefault(DeleteParams())
    }

    @Serializable
    private data class DeleteParams(
        val name: String? = null,
        val id: String? = null
    )
}
