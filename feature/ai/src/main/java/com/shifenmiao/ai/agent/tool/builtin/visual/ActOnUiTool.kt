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
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.shifenmiao.model.automation.AIAction
import com.shifenmiao.model.automation.AutomationResult
import com.wanbaohe.visual.automation.service.VisualAutomationService
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

/**
 * act_on_ui - 在底层业务界面上执行单个触摸/输入动作。
 *
 * 关键升级：
 * - 自动收起竖屏 AI 聊天浮层并等待确认弹窗退场完毕，避免点击被遮罩吞掉；
 * - 支持按 Set-of-Mark `elementId` 精确点中元素中心，也支持坐标 + 平板分栏偏移映射；
 * - 完整支持 Jetpack Compose `TextFieldState`、`WebView` 与传统 `EditText` 输入（含 `clearFirst`/`submit`）；
 * - 风险分级确认：滑动/等待免确认，普通点击在任务会话内一次性授权，高危操作（支付/删除/发送等）始终强制确认；
 * - 动作后自动执行画面 Diff 校验，回传 `ui_changed` 与当前页面状态，防止模型重复点击无效位置。
 */
@Singleton
class ActOnUiTool @Inject constructor(
    private val service: VisualAutomationService,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "act_on_ui"

    override val description: String =
        textProvider.raw(R.raw.agent_tool_description_act_on_ui)

    override val title: String =
        textProvider.string(R.string.agent_tool_act_on_ui_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_act_on_ui_summary)

    override val keywords: List<String> =
        textProvider.array(R.array.agent_tool_act_on_ui_keywords)

    override val examples: List<String> =
        textProvider.array(R.array.agent_tool_act_on_ui_examples)

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.DANGEROUS

    override val requiresConfirmation: Boolean = true

    override fun shouldRequireConfirmation(arguments: String): Boolean {
        val actionJson = extractActionJson(arguments)
        val action = AIAction.parse(actionJson)
        if (action is AIAction.Error) return false
        return service.shouldRequireConfirmation(action)
    }

    override val parallelizable: Boolean = false

    override val maxResultLength: Int = 1024

    override val parametersSchema = ToolParameters(
        type = "object",
        properties = mapOf(
            "action" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(
                    R.string.agent_tool_act_on_ui_param_action
                )
            ),
        ),
        required = listOf("action"),
    )

    override val confirmationTitle: String =
        textProvider.string(R.string.agent_tool_act_on_ui_title)

    override val confirmationToolPresentation: String =
        textProvider.string(R.string.agent_tool_act_on_ui_summary)

    override suspend fun execute(arguments: String): AgentToolResult {
        val actionJson = extractActionJson(arguments)
        val action = AIAction.parse(actionJson)
        if (action is AIAction.Error) {
            return AgentToolResult(
                content = textProvider.string(
                    R.string.agent_tool_act_on_ui_parse_failed,
                    action.message,
                ),
                isError = true,
            )
        }

        val report = service.executeActionWithReport(
            action = action,
            autoHideChatOverlay = true,
            verifyScreenChange = true,
        )
        return when (val result = report.result) {
            is AutomationResult.Success -> {
                val base = textProvider.string(
                    R.string.agent_tool_act_on_ui_success,
                    describeAction(action),
                )
                val details = buildString {
                    append(base)
                    if (report.resolvedTarget.isNotBlank()) {
                        append("\ntarget: ").append(report.resolvedTarget)
                    }
                    if (action !is AIAction.Wait && action !is AIAction.Done) {
                        append("\nui_changed: ").append(report.uiChanged)
                        if (!report.uiChanged) {
                            append(" (screen did not visibly change; consider scrolling, checking another element, or re-taking screenshot_ui)")
                        }
                    }
                    if (report.screenName.isNotBlank()) {
                        append("\nscreen: ").append(report.screenName)
                    }
                    if (!report.browserUrl.isNullOrBlank()) {
                        append("\nbrowser_url: ").append(report.browserUrl)
                    }
                }
                AgentToolResult(content = details)
            }
            is AutomationResult.Failure -> AgentToolResult(
                content = textProvider.string(
                    R.string.agent_tool_act_on_ui_failed,
                    result.message,
                ),
                isError = true,
            )
        }
    }

    /**
     * 兼容 LLM 两种常见写法：
     * 1. 直接把 JSON 对象作为 `action` 参数传入：{"action":"wait",...}
     * 2. 把 JSON 对象字符串化后再作为 `action` 参数传入：{"action":"{\"action\":\"wait\",...}"}
     */
    private fun extractActionJson(arguments: String): String {
        val trimmed = arguments.trim()
        if (!trimmed.startsWith("{")) return trimmed
        return runCatching {
            val root = AppJson.parseToJsonElement(trimmed)
            if (root !is JsonObject) return@runCatching trimmed
            val actionElement = root["action"]
            when {
                actionElement == null -> trimmed
                actionElement is JsonObject -> actionElement.toString()
                actionElement is JsonPrimitive && actionElement.isString -> {
                    val actionString = actionElement.content.trim()
                    if (actionString.startsWith("{")) actionString else trimmed
                }
                else -> trimmed
            }
        }.getOrDefault(trimmed)
    }

    private fun describeAction(action: AIAction): String = when (action) {
        is AIAction.Click -> action.elementId?.let { "click(#$it)" } ?: "click(${action.x}, ${action.y})"
        is AIAction.LongPress -> action.elementId?.let { "long_press(#$it) ${action.durationMs}ms" }
            ?: "long_press(${action.x}, ${action.y}) ${action.durationMs}ms"
        is AIAction.Swipe -> "swipe(${action.fromX},${action.fromY}) -> (${action.toX},${action.toY})"
        is AIAction.InputText -> buildString {
            append("input_text(")
            action.elementId?.let { append("#$it, ") }
            append(action.text)
            if (action.submit) append(", submit=true")
            append(")")
        }
        is AIAction.GoBack -> "go_back"
        is AIAction.Wait -> "wait ${action.durationMs}ms"
        is AIAction.Done -> "done(${action.message})"
        is AIAction.Error -> "error(${action.message})"
    }
}
