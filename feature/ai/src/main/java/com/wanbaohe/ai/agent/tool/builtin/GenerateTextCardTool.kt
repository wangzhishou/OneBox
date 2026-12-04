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
 */

package com.wanbaohe.ai.agent.tool.builtin

import com.shifenmiao.ai.R
import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.ai.agent.tool.ToolDeepLink
import com.shifenmiao.common.handle.navigation.AppNavigationRegistry
import com.shifenmiao.common.handle.navigation.AppNavigationTargetType
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.wanbaohe.interfaces.textcard.TextCardGenerateRequest
import com.wanbaohe.interfaces.textcard.TextCardService
import dagger.Lazy
import javax.inject.Inject
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/**
 * 图文卡片生成与信纸查询工具：
 * 薄适配 [TextCardService]，支持纯文本与 Markdown（含 LaTeX 公式、Mermaid/PlantUML 流程图、
 * 代码高亮、表格）自动排版分页或连续长图导出，结果自动写入活动日志（actorType = AGENT）。
 */
class GenerateTextCardTool @Inject constructor(
    private val textCardService: Lazy<TextCardService>,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "generate_text_card"

    override val description: String =
        textProvider.raw(R.raw.agent_tool_description_generate_text_card)

    override val title: String =
        textProvider.string(R.string.agent_tool_generate_text_card_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_generate_text_card_summary)

    override val category: ToolCategory = ToolCategory.IMAGE

    override val keywords: List<String> =
        textProvider.array(R.array.agent_tool_generate_text_card_keywords)

    override val examples: List<String> =
        textProvider.array(R.array.agent_tool_generate_text_card_examples)

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parallelizable: Boolean = false

    override val executionTimeoutMs: Long = 120_000L

    override val deepLinks: List<ToolDeepLink> = listOf(
        ToolDeepLink(
            uri = AppNavigationRegistry.buildStructuredDeeplink(
                targetType = AppNavigationTargetType.SCREEN,
                routeKey = "text_card",
            ),
            label = textProvider.string(R.string.agent_tool_generate_text_card_deeplink_label),
            guidance = textProvider.string(R.string.agent_tool_generate_text_card_deeplink_guidance),
            primary = true,
        )
    )

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "action" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_action),
                enum = listOf("generate", "list_stationery"),
            ),
            "body" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_body),
            ),
            "title" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_title),
            ),
            "author" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_author),
            ),
            "source" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_source),
            ),
            "is_markdown" to ToolParameterProperty(
                type = "boolean",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_is_markdown),
            ),
            "stationery_id" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_stationery_id),
            ),
            "long_image" to ToolParameterProperty(
                type = "boolean",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_long_image),
            ),
            "show_page_number" to ToolParameterProperty(
                type = "boolean",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_show_page_number),
            ),
            "export_format" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_export_format),
                enum = listOf("png", "jpg", "webp"),
            ),
            "export_quality" to ToolParameterProperty(
                type = "integer",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_export_quality),
            ),
            "refresh" to ToolParameterProperty(
                type = "boolean",
                description = textProvider.string(R.string.agent_tool_generate_text_card_param_refresh),
            ),
        ),
        required = emptyList(),
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        return try {
            val params = if (arguments.isBlank()) {
                GenerateTextCardParams()
            } else {
                AppJson.decodeFromString<GenerateTextCardParams>(arguments)
            }
            when (val action = params.action?.trim()?.lowercase()?.ifEmpty { "generate" } ?: "generate") {
                "list_stationery" -> listStationery(refresh = params.refresh == true)
                "generate" -> generateCard(params)
                else -> AgentToolResult(
                    content = textProvider.string(
                        R.string.agent_tool_unknown_action_with_options,
                        action,
                        "generate, list_stationery",
                    ),
                    isError = true,
                )
            }
        } catch (e: Exception) {
            AgentToolResult(
                content = textProvider.string(
                    R.string.agent_tool_generate_text_card_failed,
                    e.message ?: textProvider.string(R.string.agent_tool_unknown_error),
                ),
                isError = true,
            )
        }
    }

    private suspend fun listStationery(refresh: Boolean): AgentToolResult {
        val papers = textCardService.get().listStationery(refresh = refresh)
        val entries = papers.map { paper ->
            StationeryEntry(
                documentId = paper.documentId,
                title = paper.title,
                category = paper.category,
                categoryLabel = paper.categoryLabel,
                width = paper.width,
                height = paper.height,
                isDark = paper.isDark,
                longImageMode = paper.longImageMode,
            )
        }
        return AgentToolResult(
            content = AppJson.encodeToString(
                StationeryListResult(
                    count = entries.size,
                    stationery = entries,
                )
            )
        )
    }

    private suspend fun generateCard(params: GenerateTextCardParams): AgentToolResult {
        val body = params.body?.trim().orEmpty()
        val title = params.title?.trim().orEmpty()
        if (body.isEmpty() && title.isEmpty()) {
            return AgentToolResult(
                content = textProvider.string(R.string.agent_tool_generate_text_card_missing_content),
                isError = true,
            )
        }
        val useMarkdown = params.is_markdown ?: looksLikeMarkdown(body)
        val format = params.export_format?.trim()?.lowercase()?.takeIf {
            it in setOf("png", "jpg", "jpeg", "webp")
        } ?: "png"
        val quality = (params.export_quality ?: 90).coerceIn(10, 100)
        val request = TextCardGenerateRequest(
            body = body,
            title = title,
            author = params.author?.trim().orEmpty(),
            source = params.source?.trim().orEmpty(),
            stationeryId = params.stationery_id?.trim()?.takeIf { it.isNotEmpty() },
            longImage = params.long_image == true,
            showPageNumber = params.show_page_number != false,
            exportFormat = format,
            exportQuality = quality,
            isMarkdown = useMarkdown,
        )
        val result = textCardService.get().generateAndExport(
            request = request,
            actorType = "AGENT",
        )
        return AgentToolResult(
            content = AppJson.encodeToString(
                GenerateTextCardResult(
                    isMarkdown = useMarkdown,
                    outputMode = if (request.longImage) "long_image" else "pages",
                    usedStationeryTitle = result.usedStationeryTitle,
                    savedCount = result.savedFiles.size,
                    failedPages = result.failedPages,
                    savedFiles = result.savedFiles.map { file ->
                        ExportedCardFile(
                            page = file.page,
                            uri = file.uri,
                            fileName = file.fileName,
                            savingPath = file.savingPath,
                        )
                    },
                )
            ),
            isError = result.savedFiles.isEmpty() && result.failedPages.isNotEmpty(),
        )
    }

    private fun looksLikeMarkdown(text: String): Boolean {
        if (text.isBlank()) return false
        return text.contains("```") ||
            text.contains("$$") ||
            MarkdownHeadingRegex.containsMatchIn(text) ||
            MarkdownTableRegex.containsMatchIn(text)
    }

    @Serializable
    private data class GenerateTextCardParams(
        @SerialName("action") val action: String? = null,
        @SerialName("body") val body: String? = null,
        @SerialName("title") val title: String? = null,
        @SerialName("author") val author: String? = null,
        @SerialName("source") val source: String? = null,
        @SerialName("is_markdown") val is_markdown: Boolean? = null,
        @SerialName("stationery_id") val stationery_id: String? = null,
        @SerialName("long_image") val long_image: Boolean? = null,
        @SerialName("show_page_number") val show_page_number: Boolean? = null,
        @SerialName("export_format") val export_format: String? = null,
        @SerialName("export_quality") val export_quality: Int? = null,
        @SerialName("refresh") val refresh: Boolean? = null,
    )

    @Serializable
    private data class StationeryEntry(
        @SerialName("documentId") val documentId: String,
        @SerialName("title") val title: String,
        @SerialName("category") val category: String,
        @SerialName("categoryLabel") val categoryLabel: String,
        @SerialName("width") val width: Int,
        @SerialName("height") val height: Int,
        @SerialName("isDark") val isDark: Boolean,
        @SerialName("longImageMode") val longImageMode: String,
    )

    @Serializable
    private data class StationeryListResult(
        @SerialName("count") val count: Int,
        @SerialName("stationery") val stationery: List<StationeryEntry>,
    )

    @Serializable
    private data class ExportedCardFile(
        @SerialName("page") val page: Int,
        @SerialName("uri") val uri: String,
        @SerialName("fileName") val fileName: String,
        @SerialName("savingPath") val savingPath: String,
    )

    @Serializable
    private data class GenerateTextCardResult(
        @SerialName("isMarkdown") val isMarkdown: Boolean,
        @SerialName("outputMode") val outputMode: String,
        @SerialName("usedStationeryTitle") val usedStationeryTitle: String?,
        @SerialName("savedCount") val savedCount: Int,
        @SerialName("failedPages") val failedPages: List<Int>,
        @SerialName("savedFiles") val savedFiles: List<ExportedCardFile>,
    )

    private companion object {
        val MarkdownHeadingRegex = Regex("""(?m)^\s*#{1,6}\s+\S""")
        val MarkdownTableRegex = Regex("""(?m)^\|.+\|\s*\n\|[\s:|-]+\|""")
    }
}
