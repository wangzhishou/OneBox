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

package com.shifenmiao.ai.agent.tool.builtin.browser

import com.shifenmiao.ai.R
import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.interfaces.browser.BrowserAutomationService
import com.shifenmiao.interfaces.browser.BrowserExportFormat
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.shifenmiao.model.jsonStringOf
import org.json.JSONObject
import javax.inject.Inject

/**
 * 将当前内置浏览器打开的网页导出为本地文件（高清无损 PNG 长图或静默矢量 PDF）。
 *
 * 与 [BrowserScreenshotTool] 的区别：
 * - `browser_screenshot` 压缩为 WebP 供多模态模型视觉查看，不负责落盘导出；
 * - `browser_export_page` 将完整网页导出为本地 PNG 或 PDF 文件并返回路径与元数据。
 */
class BrowserExportPageTool @Inject constructor(
    private val automationService: BrowserAutomationService,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "browser_export_page"

    override val description: String =
        textProvider.raw(R.raw.agent_tool_description_browser_export_page)

    override val title: String =
        textProvider.string(R.string.agent_tool_browser_export_page_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_browser_export_page_summary)

    override val category: ToolCategory = ToolCategory.NETWORK

    override val keywords: List<String> =
        textProvider.array(R.array.agent_tool_browser_export_page_keywords)

    override val examples: List<String> =
        textProvider.array(R.array.agent_tool_browser_export_page_examples)

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val maxResultLength: Int = 2048

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "format" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_browser_export_page_param_format),
                enum = listOf("png", "pdf"),
            ),
            "full_page" to ToolParameterProperty(
                type = "boolean",
                description = textProvider.string(R.string.agent_tool_browser_export_page_param_full_page),
            ),
            "file_name" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_browser_export_page_param_file_name),
            ),
        ),
        required = listOf("format"),
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        if (!automationService.isAvailable.value) {
            return AgentToolResult(
                content = textProvider.string(R.string.agent_tool_browser_not_available),
                isError = true,
            )
        }
        return try {
            val json = if (arguments.isBlank()) JSONObject() else JSONObject(arguments)
            val formatRaw = json.optString("format", "").trim().lowercase()
            val format = when (formatRaw) {
                "png" -> BrowserExportFormat.PNG
                "pdf" -> BrowserExportFormat.PDF
                else -> return AgentToolResult(
                    content = textProvider.string(
                        R.string.agent_tool_browser_export_page_invalid_format,
                        formatRaw,
                    ),
                    isError = true,
                )
            }
            val fullPage = json.optBoolean("full_page", true)
            val fileName = json.optString("file_name", "").trim().takeIf { it.isNotEmpty() }

            val result = automationService.exportCurrentPage(
                format = format,
                fullPage = fullPage,
                fileName = fileName,
            )
            if (!result.success) {
                return AgentToolResult(
                    content = result.errorMessage
                        ?: textProvider.string(R.string.agent_tool_browser_export_page_failed),
                    isError = true,
                )
            }

            val payload = linkedMapOf<String, Any?>(
                "tool" to name,
                "success" to true,
                "format" to result.format.extension,
                "mime_type" to result.format.mimeType,
                "file_name" to result.fileName,
                "file_path" to result.filePath,
                "file_uri" to result.fileUri,
                "size_bytes" to result.sizeBytes,
                "url" to result.url,
                "title" to result.title,
            )
            if (result.width > 0 && result.height > 0) {
                payload["width"] = result.width
                payload["height"] = result.height
            }

            AgentToolResult(
                content = jsonStringOf(payload),
                isError = false,
            )
        } catch (e: Exception) {
            AgentToolResult(
                content = e.message ?: textProvider.string(R.string.agent_tool_browser_export_page_failed),
                isError = true,
            )
        }
    }
}
