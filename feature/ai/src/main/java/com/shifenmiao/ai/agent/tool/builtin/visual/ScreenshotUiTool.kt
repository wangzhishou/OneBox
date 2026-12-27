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

package com.shifenmiao.ai.agent.tool.builtin.visual

import com.shifenmiao.ai.R
import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.model.ai.AttachedMedia
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.shifenmiao.model.parseLooseJsonObject
import com.wanbaohe.visual.automation.service.ScreenshotSnapshot
import com.wanbaohe.visual.automation.service.VisualAutomationService
import javax.inject.Inject
import javax.inject.Singleton

/**
 * screenshot_ui - 穿透 AI 浮层截取底层业务屏幕，并附带 Set-of-Mark 可交互元素目录回传 LLM。
 *
 * - 默认穿透 AI 聊天浮层/确认弹窗/悬浮机器人，不会截到助手界面本身；
 * - 支持在截图副本上叠加 `[1]..[N]` Set-of-Mark 编号框（Compose Semantics + 原生 View + WebView DOM），
 *   并在文本结果里给出紧凑元素清单与当前路由/浏览器 URL，大幅提升后续 `act_on_ui` 精准度。
 *
 * 风险等级：SAFE。仅读屏，不需要用户确认。
 */
@Singleton
class ScreenshotUiTool @Inject constructor(
    private val service: VisualAutomationService,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "screenshot_ui"

    override val description: String =
        textProvider.raw(R.raw.agent_tool_description_screenshot_ui)

    override val title: String =
        textProvider.string(R.string.agent_tool_screenshot_ui_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_screenshot_ui_summary)

    override val keywords: List<String> =
        textProvider.array(R.array.agent_tool_screenshot_ui_keywords)

    override val examples: List<String> =
        textProvider.array(R.array.agent_tool_screenshot_ui_examples)

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parallelizable: Boolean = true

    override val maxResultLength: Int = 4096

    override val parametersSchema = ToolParameters(
        type = "object",
        properties = mapOf(
            "maxBase64Length" to ToolParameterProperty(
                type = "integer",
                description = textProvider.string(
                    R.string.agent_tool_screenshot_ui_param_max_base64_length
                )
            ),
            "annotateElements" to ToolParameterProperty(
                type = "boolean",
                description = textProvider.string(
                    R.string.agent_tool_screenshot_ui_param_annotate_elements
                )
            ),
            "hideChatOverlay" to ToolParameterProperty(
                type = "boolean",
                description = textProvider.string(
                    R.string.agent_tool_screenshot_ui_param_hide_chat_overlay
                )
            ),
        ),
        required = emptyList(),
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        val params = parseArgs(arguments)
        val maxBase64Length = (params["maxBase64Length"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val annotateElements = (params["annotateElements"] as? Boolean) ?: true
        val hideChatOverlay = (params["hideChatOverlay"] as? Boolean) ?: false

        val result = service.captureScreenshot(
            maxBase64Length = maxBase64Length,
            annotateElements = annotateElements,
            hideChatOverlay = hideChatOverlay,
        )
        return result.fold(
            onSuccess = { snapshot -> buildSuccess(snapshot, maxBase64Length, annotateElements) },
            onFailure = { e ->
                AgentToolResult(
                    content = textProvider.string(
                        R.string.agent_tool_screenshot_ui_failed,
                        e.message ?: "unknown"
                    ),
                    isError = true,
                )
            },
        )
    }

    private fun buildSuccess(
        snapshot: ScreenshotSnapshot,
        maxBase64Length: Int,
        annotateElements: Boolean,
    ): AgentToolResult {
        val sizeKb = (snapshot.processedSize / 1024).toInt()
        val finalText = buildString {
            append(
                textProvider.string(
                    R.string.agent_tool_screenshot_ui_success,
                    snapshot.screenSize.width,
                    snapshot.screenSize.height,
                    sizeKb,
                )
            )
            if (snapshot.screenName.isNotBlank()) {
                append("\nscreen: ").append(snapshot.screenName)
            }
            if (!snapshot.browserUrl.isNullOrBlank()) {
                append("\nbrowser_url: ").append(snapshot.browserUrl)
                if (!snapshot.browserTitle.isNullOrBlank()) {
                    append("\nbrowser_title: ").append(snapshot.browserTitle)
                }
            }
            if (snapshot.isLandscapeSplitPane) {
                val r = snapshot.cropRectInWindow
                append("\nlayout: split_pane_business_crop (${r.left},${r.top},${r.width()}x${r.height()})")
            }
            append("\ncapture_strategy: ").append(snapshot.captureStrategy.name.lowercase())
            if (snapshot.truncated) {
                append("\n")
                append(
                    textProvider.string(
                        R.string.agent_tool_screenshot_ui_truncated,
                        maxBase64Length,
                    )
                )
            }
            if (annotateElements && snapshot.elements.isNotEmpty()) {
                append("\ninteractive_elements (pass elementId in act_on_ui for exact center hit):")
                for (node in snapshot.elements) {
                    append("\n").append(node.toCompactPromptLine())
                }
            }
        }
        val attachment = AttachedMedia(
            uri = android.net.Uri.EMPTY,
            url = snapshot.dataUri,
            name = "screenshot_${System.currentTimeMillis()}.webp",
            mimeType = snapshot.mimeType,
            localContent = snapshot.base64Webp,
            localPath = snapshot.cachedFilePath,
            isImage = true,
            size = snapshot.processedSize,
        )
        return AgentToolResult(
            content = finalText,
            isError = false,
            multiModalAttachments = listOf(attachment),
        )
    }

    private fun parseArgs(arguments: String): Map<String, Any?> {
        if (arguments.isBlank() || arguments == "{}") return emptyMap()
        return parseLooseJsonObject(arguments)
    }
}
