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
import com.shifenmiao.ai.agent.tool.ContextAwareAgentTool
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.wanbaohe.ai.agent.plan.TaskPlanState
import com.wanbaohe.ai.agent.plan.TaskPlanStep
import com.wanbaohe.ai.agent.plan.TaskPlanStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import javax.inject.Inject

/**
 * Implicit in-memory scratchpad tool for multi-step task anchoring (3+ tool calls).
 *
 * Keeps the active goal and step statuses pinned across follow-up turns even when
 * earlier tool results are truncated or compacted.
 */
class UpdateTaskPlanTool @Inject constructor(
    private val taskPlanStore: TaskPlanStore,
    private val textProvider: AgentToolTextProvider,
) : AgentTool, ContextAwareAgentTool {

    companion object {
        const val TOOL_NAME = "update_task_plan"
        private const val MAX_STEPS = 10
        private const val MAX_NOTES = 5
        private val ALLOWED_STATUSES = listOf("pending", "in_progress", "done", "blocked")
    }

    override val name: String = TOOL_NAME

    override val description: String =
        "Maintain a compact in-memory plan for complex multi-step tasks (3+ steps). " +
            "Update goal, step statuses, and key verified facts to stay aligned across turns."

    override val title: String =
        textProvider.string(R.string.agent_tool_update_task_plan_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_update_task_plan_summary)

    override val category: ToolCategory = ToolCategory.SYSTEM

    override val visibleToUser: Boolean = false

    override val parallelizable: Boolean = true

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "goal" to ToolParameterProperty(
                type = "string",
                description = "Concise one-line user goal.",
            ),
            "steps" to ToolParameterProperty(
                type = "array",
                description = "Ordered steps (max 10).",
                items = ToolParameterProperty(
                    type = "object",
                    properties = mapOf(
                        "title" to ToolParameterProperty(
                            type = "string",
                            description = "Short step description.",
                        ),
                        "status" to ToolParameterProperty(
                            type = "string",
                            enum = ALLOWED_STATUSES,
                            description = "Current step status.",
                        ),
                    ),
                    required = listOf("title", "status"),
                ),
            ),
            "notes" to ToolParameterProperty(
                type = "array",
                items = ToolParameterProperty(type = "string"),
                description = "Optional verified facts/IDs/paths to preserve across turns (max 5).",
            ),
        ),
        required = listOf("goal", "steps"),
    )

    override suspend fun execute(arguments: String): AgentToolResult =
        execute(arguments, AgentToolExecutionContext())

    override suspend fun execute(
        arguments: String,
        context: AgentToolExecutionContext,
    ): AgentToolResult {
        return runCatching {
            val params = AppJson.decodeFromString<Params>(arguments)
            val normalizedGoal = params.goal.trim().take(160)
            val normalizedSteps = params.steps
                .take(MAX_STEPS)
                .mapNotNull { step ->
                    val title = step.title.trim().take(100)
                    if (title.isEmpty()) return@mapNotNull null
                    val status = step.status.trim().lowercase().takeIf { it in ALLOWED_STATUSES } ?: "pending"
                    TaskPlanStep(title = title, status = status)
                }
            val normalizedNotes = params.notes.orEmpty()
                .map { it.trim().take(120) }
                .filter { it.isNotEmpty() }
                .take(MAX_NOTES)

            val state = TaskPlanState(
                goal = normalizedGoal,
                steps = normalizedSteps,
                notes = normalizedNotes,
            )
            taskPlanStore.update(context.conversationId, state)

            val doneCount = normalizedSteps.count { it.status == "done" }
            val nextStep = normalizedSteps.firstOrNull { it.status == "in_progress" }
                ?: normalizedSteps.firstOrNull { it.status == "pending" }

            AgentToolResult(
                content = AppJson.encodeToString(
                    Response(
                        ok = true,
                        done = doneCount,
                        total = normalizedSteps.size,
                        next = nextStep?.title,
                    )
                ),
                isError = false,
            )
        }.getOrElse { error ->
            AgentToolResult(
                content = "Failed to update task plan: ${error.message ?: "invalid input"}",
                isError = true,
            )
        }
    }

    @Serializable
    private data class Params(
        val goal: String,
        val steps: List<StepParam>,
        val notes: List<String>? = null,
    )

    @Serializable
    private data class StepParam(
        val title: String,
        val status: String,
    )

    @Serializable
    private data class Response(
        val ok: Boolean,
        val done: Int,
        val total: Int,
        val next: String? = null,
    )
}
