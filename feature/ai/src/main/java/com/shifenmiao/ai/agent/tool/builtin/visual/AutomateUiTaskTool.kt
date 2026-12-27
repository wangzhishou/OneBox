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
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.ai.agent.tool.InteractiveAgentTool
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.shifenmiao.model.automation.AIAction
import com.shifenmiao.model.parseLooseJsonObject
import com.wanbaohe.visual.automation.service.AutomationTaskResult
import com.wanbaohe.visual.automation.service.AutomationTaskStatus
import com.wanbaohe.visual.automation.service.VisualAutomationService
import javax.inject.Inject
import javax.inject.Singleton

/**
 * automate_ui_task - 一键式 UI 自动化编排器。
 *
 * 运行时自动收起竖屏 AI 聊天浮层进入观战态，在顶部悬浮 HUD 展示实时步骤与一键急停按钮，
 * 循环执行 `PixelCopy + Set-of-Mark → 多模态决策 → 注入执行 + Diff 停滞检测`，
 * 命中高危操作时主动暂停交还用户，结束后按需恢复聊天面板。
 */
@Singleton
class AutomateUiTaskTool @Inject constructor(
    private val service: VisualAutomationService,
    private val textProvider: AgentToolTextProvider,
) : InteractiveAgentTool {

    override val name: String = "automate_ui_task"

    override val description: String =
        textProvider.raw(R.raw.agent_tool_description_automate_ui_task)

    override val title: String =
        textProvider.string(R.string.agent_tool_automate_ui_task_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_automate_ui_task_summary)

    override val keywords: List<String> =
        textProvider.array(R.array.agent_tool_automate_ui_task_keywords)

    override val examples: List<String> =
        textProvider.array(R.array.agent_tool_automate_ui_task_examples)

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.DANGEROUS

    override val requiresConfirmation: Boolean = true

    override val parallelizable: Boolean = false

    override val maxResultLength: Int = 4096

    override val confirmationTitle: String =
        textProvider.string(R.string.agent_tool_automate_ui_task_title)

    override val confirmationToolPresentation: String =
        textProvider.string(R.string.agent_tool_automate_ui_task_summary)

    override val parametersSchema = ToolParameters(
        type = "object",
        properties = mapOf(
            "taskDescription" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(
                    R.string.agent_tool_automate_ui_task_param_task_description
                )
            ),
            "maxSteps" to ToolParameterProperty(
                type = "integer",
                description = textProvider.string(
                    R.string.agent_tool_automate_ui_task_param_max_steps
                )
            ),
            "restoreChatOnFinish" to ToolParameterProperty(
                type = "boolean",
                description = textProvider.string(
                    R.string.agent_tool_automate_ui_task_param_restore_chat
                )
            ),
        ),
        required = listOf("taskDescription"),
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        val params = parseArgs(arguments)
        val taskDescription = params["taskDescription"] as? String
        if (taskDescription.isNullOrBlank()) {
            return AgentToolResult(
                content = "Missing required parameter: taskDescription",
                isError = true,
            )
        }
        val maxSteps = (params["maxSteps"] as? Number)?.toInt()?.coerceIn(1, 50) ?: 20
        val restoreChatOnFinish = (params["restoreChatOnFinish"] as? Boolean) ?: true

        return try {
            val result = service.runAutomationTask(
                taskDescription = taskDescription,
                maxSteps = maxSteps,
                restoreChatOnFinish = restoreChatOnFinish,
            )
            buildResult(result)
        } catch (t: Throwable) {
            AgentToolResult(
                content = "automate_ui_task failed: ${t.message ?: "unknown"}",
                isError = true,
            )
        }
    }

    private fun buildResult(result: AutomationTaskResult): AgentToolResult {
        val lastActionDescription = result.steps.lastOrNull()?.let { describeAction(it.action) }
            ?: "none"
        val content = when (result.status) {
            AutomationTaskStatus.COMPLETED -> textProvider.string(
                R.string.agent_tool_automate_ui_task_completed,
                result.steps.size,
                result.message.ifBlank { lastActionDescription },
            )
            AutomationTaskStatus.FAILED -> textProvider.string(
                R.string.agent_tool_automate_ui_task_failed,
                result.steps.size,
                result.message,
            )
            AutomationTaskStatus.STEP_LIMIT_REACHED -> textProvider.string(
                R.string.agent_tool_automate_ui_task_step_limit,
                result.steps.size,
                lastActionDescription,
            )
            AutomationTaskStatus.STOPPED_BY_USER -> textProvider.string(
                R.string.agent_tool_automate_ui_task_stopped,
                result.steps.size,
                lastActionDescription,
            )
        }
        val isError = result.status == AutomationTaskStatus.FAILED ||
            result.status == AutomationTaskStatus.STEP_LIMIT_REACHED
        return AgentToolResult(content = content, isError = isError)
    }

    private fun describeAction(action: AIAction): String = when (action) {
        is AIAction.Click -> action.elementId?.let { "click(#$it)" } ?: "click(${action.x}, ${action.y})"
        is AIAction.LongPress -> action.elementId?.let { "long_press(#$it) ${action.durationMs}ms" }
            ?: "long_press(${action.x}, ${action.y}) ${action.durationMs}ms"
        is AIAction.Swipe -> "swipe(${action.fromX},${action.fromY}) -> (${action.toX},${action.toY})"
        is AIAction.InputText -> "input_text(${action.text})"
        is AIAction.GoBack -> "go_back"
        is AIAction.Wait -> "wait ${action.durationMs}ms"
        is AIAction.Done -> "done(${action.message})"
        is AIAction.Error -> "error(${action.message})"
    }

    private fun parseArgs(arguments: String): Map<String, Any?> {
        if (arguments.isBlank() || arguments == "{}") return emptyMap()
        return parseLooseJsonObject(arguments)
    }
}
