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

package com.wanbaohe.ai.agent.plan

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class TaskPlanStep(
    val title: String,
    val status: String,
)

data class TaskPlanState(
    val goal: String,
    val steps: List<TaskPlanStep>,
    val notes: List<String> = emptyList(),
) {
    fun toCompactAnchor(): String {
        return buildString {
            appendLine("[Active Task Plan]")
            append("Goal: ")
            appendLine(goal)
            steps.forEachIndexed { index, step ->
                val marker = when (step.status.lowercase()) {
                    "done", "completed" -> "[x]"
                    "in_progress", "running" -> "[>]"
                    "blocked", "failed" -> "[!]"
                    else -> "[ ]"
                }
                append("- ")
                append(marker)
                append(' ')
                append(index + 1)
                append(". ")
                appendLine(step.title)
            }
            if (notes.isNotEmpty()) {
                append("Facts: ")
                append(notes.joinToString("; "))
            }
        }.trimEnd()
    }
}

/**
 * In-memory per-conversation task plan scratchpad.
 *
 * Holds lightweight multi-step goals so [com.shifenmiao.ai.component.AgentLoopRunner]
 * can anchor the active plan in recency position and resist context drift/compaction.
 */
@Singleton
class TaskPlanStore @Inject constructor() {

    private val plans = ConcurrentHashMap<String, TaskPlanState>()

    fun update(conversationId: String?, state: TaskPlanState) {
        plans[resolveKey(conversationId)] = state
    }

    fun get(conversationId: String?): TaskPlanState? = plans[resolveKey(conversationId)]

    fun clear(conversationId: String?) {
        plans.remove(resolveKey(conversationId))
    }

    fun formatAnchor(conversationId: String?): String? {
        val state = get(conversationId) ?: return null
        if (state.goal.isBlank() && state.steps.isEmpty()) return null
        return state.toCompactAnchor()
    }

    private fun resolveKey(conversationId: String?): String =
        conversationId?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_KEY

    private companion object {
        const val DEFAULT_KEY = "__ephemeral_plan__"
    }
}
