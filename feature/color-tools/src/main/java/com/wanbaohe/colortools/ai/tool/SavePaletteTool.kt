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
import com.wanbaohe.colortools.domain.PaletteSaveResult
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import javax.inject.Inject

/**
 * AI Agent 工具：保存一组颜色为调色板（同名更新；统一委托 [ColorPaletteService]）。
 */
class SavePaletteTool @Inject constructor(
    private val paletteService: ColorPaletteService,
    textProvider: AgentToolTextProvider
) : BasePaletteTool(textProvider) {

    override val name: String = "palette_save"

    override val description: String =
        textProvider.raw(R.raw.agent_tool_description_palette_save)

    override val title: String =
        textProvider.string(R.string.agent_tool_palette_save_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_palette_save_summary)

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SENSITIVE

    // 同名 replace 可能覆盖用户已有配色方案，执行前由确认层把关
    override val requiresConfirmation: Boolean = true

    override val parallelizable: Boolean = false

    override val sortOrder: Int = 48

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "name" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(
                    R.string.agent_tool_palette_save_param_name
                )
            ),
            "colors" to ToolParameterProperty(
                type = "array",
                description = textProvider.string(
                    R.string.agent_tool_palette_save_param_colors
                ),
                items = ToolParameterProperty(type = "string")
            ),
            "mode" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(
                    R.string.agent_tool_palette_save_param_mode
                ),
                enum = listOf(MODE_REPLACE, MODE_APPEND)
            )
        ),
        required = listOf("name", "colors")
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        return runCatching {
            val params = parseArguments(arguments)
            val parsedColors = params.colors
                .orEmpty()
                .mapNotNull(PaletteToolSupport::parseHex)
            val mode = params.mode?.trim()?.lowercase(java.util.Locale.ROOT) ?: MODE_REPLACE
            val result = paletteService.savePaletteByName(
                rawName = params.name.orEmpty(),
                colors = parsedColors,
                append = mode == MODE_APPEND,
                actorType = ColorPaletteService.ACTOR_AGENT,
                source = ColorPaletteService.SOURCE_AGENT_SAVE
            )
            when (result) {
                PaletteSaveResult.InvalidName -> errorResult(
                    action = "save",
                    reasonCode = "missing_name",
                    message = textProvider.string(R.string.agent_tool_palette_save_missing_name)
                )

                PaletteSaveResult.EmptyColors -> errorResult(
                    action = "save",
                    reasonCode = "missing_colors",
                    message = textProvider.string(R.string.agent_tool_palette_save_missing_colors)
                )

                PaletteSaveResult.PaletteLimitReached -> errorResult(
                    action = "save",
                    reasonCode = "palette_limit",
                    message = textProvider.string(R.string.agent_tool_palette_save_too_many)
                )

                is PaletteSaveResult.Success -> successResult(
                    action = "save",
                    message = "",
                    extra = mapOf(
                        "created" to result.created,
                        "mode" to mode,
                        "requested_count" to result.requestedCount,
                        "added_count" to result.addedCount,
                        "truncated" to result.truncated,
                        "palette" to PaletteToolSupport.paletteJson(
                            palette = result.palette,
                            includeColors = true
                        ),
                        "deepLinks" to listOf(paletteDeepLink(paletteId = result.palette.id))
                    )
                )
            }
        }.getOrElse { failureResult(action = "save", error = it) }
    }

    private fun parseArguments(arguments: String): SaveParams {
        if (arguments.isBlank()) return SaveParams()
        return runCatching {
            AppJson.decodeFromString<SaveParams>(arguments)
        }.getOrDefault(SaveParams())
    }

    @Serializable
    private data class SaveParams(
        val name: String? = null,
        val colors: List<String>? = null,
        val mode: String? = null
    )

    private companion object {
        const val MODE_REPLACE = "replace"
        const val MODE_APPEND = "append"
    }
}
