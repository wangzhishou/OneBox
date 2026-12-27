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

import android.graphics.BitmapFactory
import android.util.Base64
import com.shifenmiao.ai.R
import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.interfaces.browser.BrowserAutomationService
import com.shifenmiao.model.ai.AttachedMedia
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.shifenmiao.model.jsonStringOf
import com.wanbaohe.visual.automation.service.ScreenshotImageProcessor
import javax.inject.Inject

class BrowserScreenshotTool @Inject constructor(
    private val automationService: BrowserAutomationService,
    private val screenshotProcessor: ScreenshotImageProcessor,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "browser_screenshot"

    override val description: String =
        textProvider.raw(R.raw.agent_tool_description_browser_screenshot)

    override val title: String =
        textProvider.string(R.string.agent_tool_browser_screenshot_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_browser_screenshot_summary)

    override val category: ToolCategory = ToolCategory.NETWORK

    override val keywords: List<String> =
        textProvider.array(R.array.agent_tool_browser_screenshot_keywords)

    override val examples: List<String> =
        textProvider.array(R.array.agent_tool_browser_screenshot_examples)

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val maxResultLength: Int = 1024

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = emptyMap(),
        required = emptyList()
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        if (!automationService.isAvailable.value) {
            return AgentToolResult(
                content = textProvider.string(R.string.agent_tool_browser_not_available),
                isError = true
            )
        }
        return try {
            val pageInfo = automationService.getPageInfo()
            val rawPngBase64 = automationService.captureScreenshot()
            if (rawPngBase64.isNullOrBlank()) {
                return AgentToolResult(
                    content = textProvider.string(R.string.agent_tool_browser_screenshot_failed),
                    isError = true
                )
            }
            val pngBytes = Base64.decode(rawPngBase64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size)
                ?: return AgentToolResult(
                    content = textProvider.string(R.string.agent_tool_browser_screenshot_failed),
                    isError = true
                )

            val processed = screenshotProcessor.process(
                bitmap = bitmap,
                name = "browser_screenshot_${System.currentTimeMillis()}",
            )
            val attachment = AttachedMedia(
                uri = android.net.Uri.EMPTY,
                url = processed.dataUri,
                name = "browser_screenshot_${System.currentTimeMillis()}.webp",
                mimeType = processed.mimeType,
                localContent = processed.base64,
                localPath = processed.cachedFilePath,
                isImage = true,
                size = processed.processedSize,
            )

            AgentToolResult(
                content = jsonStringOf(
                    mapOf(
                        "tool" to name,
                        "success" to true,
                        "format" to "webp",
                        "width" to processed.processedWidth,
                        "height" to processed.processedHeight,
                        "size_bytes" to processed.processedSize,
                        "url" to (pageInfo?.url ?: ""),
                        "title" to (pageInfo?.title ?: ""),
                    )
                ),
                isError = false,
                multiModalAttachments = listOf(attachment),
            )
        } catch (e: Exception) {
            AgentToolResult(
                content = textProvider.string(
                    R.string.agent_tool_browser_screenshot_failed,
                ),
                isError = true
            )
        }
    }
}
