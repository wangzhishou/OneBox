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

package com.wanbaohe.ai.agent.guard

import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolCall
import com.shifenmiao.model.jsonStringOf
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pluggable runtime anti-drift rule evaluated before tool execution.
 * Add new rules via Hilt @IntoSet without modifying [AgentDriftGuard] or executor loops.
 */
interface AgentDriftRule {
    val priority: Int get() = 50
    fun evaluate(context: DriftEvaluationContext): DriftDecision?
}

data class DriftEvaluationContext(
    val toolCall: ToolCall,
    val iteration: Int,
    val isDiscoveryTool: Boolean,
    val isInteractiveTool: Boolean,
    val tracker: DriftSessionTracker,
)

sealed interface DriftDecision {
    data class Block(
        val reasonCode: String,
        val message: String,
        val hint: String,
        val isError: Boolean = true,
    ) : DriftDecision
}

/**
 * Evaluates all registered [AgentDriftRule] instances before a tool runs and updates
 * [DriftSessionTracker] after execution.
 */
@Singleton
class AgentDriftGuard @Inject constructor(
    private val rules: Set<@JvmSuppressWildcards AgentDriftRule>,
) {
    private val orderedRules: List<AgentDriftRule> by lazy {
        rules.sortedBy { it.priority }
    }

    fun evaluateBefore(context: DriftEvaluationContext): AgentToolResult? {
        context.tracker.onIterationStarted(
            iteration = context.iteration,
            isDiscoveryTool = context.isDiscoveryTool,
        )
        if (context.toolCall.function.name in EXEMPT_TOOLS) return null

        for (rule in orderedRules) {
            val decision = rule.evaluate(context)
            if (decision is DriftDecision.Block) {
                return AgentToolResult(
                    content = jsonStringOf(
                        mapOf(
                            "executed" to false,
                            "tool" to context.toolCall.function.name,
                            "reason_code" to decision.reasonCode,
                            "message" to decision.message,
                            "hint" to decision.hint,
                        )
                    ),
                    isError = decision.isError,
                )
            }
        }
        return null
    }

    fun recordAfter(
        toolCall: ToolCall,
        result: AgentToolResult,
        isDiscoveryTool: Boolean,
        tracker: DriftSessionTracker,
    ) {
        if (toolCall.function.name in EXEMPT_TOOLS) return
        val outcome = classifyOutcome(result)
        tracker.recordOutcome(
            toolName = toolCall.function.name,
            rawArguments = toolCall.function.arguments,
            outcome = outcome,
            isDiscoveryTool = isDiscoveryTool,
        )
    }

    private fun classifyOutcome(result: AgentToolResult): DriftOutcomeKind {
        val trimmed = result.content.trimStart()
        if (trimmed.startsWith("{")) {
            val obj = runCatching { AppJson.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
            if (obj != null) {
                val reasonCode = (obj["reason_code"] as? JsonPrimitive)?.contentOrNull
                when (reasonCode) {
                    "user_rejected" -> return DriftOutcomeKind.USER_REJECTED
                    "permission_denied" -> return DriftOutcomeKind.PERMISSION_DENIED
                    "login_required" -> return DriftOutcomeKind.LOGIN_REQUIRED
                }
                val errorCode = (obj["error_code"] as? JsonPrimitive)?.contentOrNull
                if (errorCode == "invalid_arguments" || errorCode == "invalid_json") {
                    return DriftOutcomeKind.VALIDATION_ERROR
                }
            }
        }
        return if (result.isError) DriftOutcomeKind.EXECUTION_ERROR else DriftOutcomeKind.SUCCESS
    }

    private companion object {
        val EXEMPT_TOOLS = setOf("ask_user", "update_task_plan")
    }
}

/**
 * Respects explicit user boundaries (confirmation rejection, permission denial, login gate).
 * Blocks any repeat attempt on the same tool in the current turn—even with modified arguments—
 * so the agent never harasses the user with repeated prompts or tries to bypass a refusal.
 */
class UserBoundaryDriftRule @Inject constructor() : AgentDriftRule {
    override val priority: Int = 5

    override fun evaluate(context: DriftEvaluationContext): DriftDecision? {
        val toolName = context.toolCall.function.name
        val refusal = context.tracker.userBoundaryRefusal(toolName) ?: return null
        return when (refusal) {
            DriftOutcomeKind.USER_REJECTED -> DriftDecision.Block(
                reasonCode = "user_rejected_repeat",
                message = "User already rejected confirmation for '$toolName' in this turn.",
                hint = "Do NOT retry or modify arguments to re-prompt. Respect the refusal and ask the user how they want to proceed.",
                isError = false,
            )

            DriftOutcomeKind.PERMISSION_DENIED -> DriftDecision.Block(
                reasonCode = "permission_denied_repeat",
                message = "Required permissions for '$toolName' were already denied in this turn.",
                hint = "Do NOT retry this tool. Explain the missing permission or offer an alternative path.",
                isError = false,
            )

            DriftOutcomeKind.LOGIN_REQUIRED -> DriftDecision.Block(
                reasonCode = "login_required_repeat",
                message = "Tool '$toolName' requires the user to log in first.",
                hint = "Do NOT retry this tool. Inform the user that login is required.",
                isError = false,
            )

            else -> null
        }
    }
}

/**
 * Blocks deterministic invalid-argument repeats immediately, allows 1 cross-turn retry for
 * transient runtime errors before blocking, and prevents redundant identical success loops.
 */
class DuplicateCallDriftRule @Inject constructor() : AgentDriftRule {
    override val priority: Int = 10

    override fun evaluate(context: DriftEvaluationContext): DriftDecision? {
        if (context.isInteractiveTool) return null
        val toolName = context.toolCall.function.name
        val stats = context.tracker.exactStats(
            toolName = toolName,
            rawArguments = context.toolCall.function.arguments,
        )
        if (stats.lastOutcome == DriftOutcomeKind.VALIDATION_ERROR && stats.validationErrorCalls >= 1) {
            return DriftDecision.Block(
                reasonCode = "duplicate_invalid_arguments",
                message = "Identical call to '$toolName' already failed schema validation.",
                hint = "Fix the missing or invalid fields per the previous schema error, or call ask_user if input is missing.",
            )
        }
        if (stats.lastOutcome == DriftOutcomeKind.EXECUTION_ERROR &&
            stats.executionErrorCalls >= MAX_IDENTICAL_EXECUTION_FAILURES
        ) {
            return DriftDecision.Block(
                reasonCode = "duplicate_failed_call",
                message = "Identical call to '$toolName' failed ${stats.executionErrorCalls} times.",
                hint = "Stop repeating the same call. Try a different strategy, fall back to discover_apps, or explain the error.",
            )
        }
        if (stats.successCalls >= MAX_IDENTICAL_SUCCESS_CALLS) {
            return DriftDecision.Block(
                reasonCode = "redundant_tool_call",
                message = "Identical call to '$toolName' already succeeded ${stats.successCalls} times this turn.",
                hint = "Reuse the earlier result and proceed to the next step or final answer.",
            )
        }
        return null
    }

    private companion object {
        const val MAX_IDENTICAL_EXECUTION_FAILURES = 2
        const val MAX_IDENTICAL_SUCCESS_CALLS = 2
    }
}

/** Circuit breaker when the same tool fails consecutively across retries/varying arguments. */
class ConsecutiveErrorDriftRule @Inject constructor() : AgentDriftRule {
    override val priority: Int = 20

    override fun evaluate(context: DriftEvaluationContext): DriftDecision? {
        val failures = context.tracker.consecutiveErrors(context.toolCall.function.name)
        if (failures >= MAX_CONSECUTIVE_ERRORS) {
            return DriftDecision.Block(
                reasonCode = "consecutive_tool_failures",
                message = "Tool '${context.toolCall.function.name}' failed $failures times in a row.",
                hint = "Stop retrying this tool. Fall back to discover_apps, ask_user, or explain the blocker clearly.",
            )
        }
        return null
    }

    private companion object {
        const val MAX_CONSECUTIVE_ERRORS = 3
    }
}

/** Prevents stalling in endless discovery-only rounds without executing an action. */
class DiscoveryStallDriftRule @Inject constructor() : AgentDriftRule {
    override val priority: Int = 30

    override fun evaluate(context: DriftEvaluationContext): DriftDecision? {
        if (!context.isDiscoveryTool) return null
        val streak = context.tracker.discoveryStallStreak()
        if (streak >= MAX_DISCOVERY_ONLY_STREAK) {
            return DriftDecision.Block(
                reasonCode = "discovery_stall",
                message = "Spent $streak consecutive rounds only calling discovery tools without executing an action.",
                hint = "Proceed with an already discovered tool, share found deeplinks, or state clearly if the capability is unavailable.",
            )
        }
        return null
    }

    private companion object {
        const val MAX_DISCOVERY_ONLY_STREAK = 2
    }
}
