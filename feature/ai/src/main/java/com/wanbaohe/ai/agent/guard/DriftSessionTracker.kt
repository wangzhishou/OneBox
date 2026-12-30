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

import com.shifenmiao.model.ModelProvider.AppJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

enum class DriftOutcomeKind {
    SUCCESS,
    USER_REJECTED,
    PERMISSION_DENIED,
    LOGIN_REQUIRED,
    VALIDATION_ERROR,
    EXECUTION_ERROR,
}

/**
 * Per-turn runtime state tracked by [AgentDriftGuard].
 *
 * Stored inside [com.shifenmiao.ai.agent.AgentLoopSessionState] so parallel conversations
 * never contaminate each other and every new user turn starts clean.
 */
class DriftSessionTracker {

    data class CallStats(
        val successCalls: Int = 0,
        val validationErrorCalls: Int = 0,
        val executionErrorCalls: Int = 0,
        val lastOutcome: DriftOutcomeKind? = null,
    )

    private val exactCallStats = ConcurrentHashMap<String, CallStats>()
    private val consecutiveErrorsByTool = ConcurrentHashMap<String, AtomicInteger>()
    private val userBoundaryRefusalsByTool = ConcurrentHashMap<String, DriftOutcomeKind>()
    private val consecutiveDiscoveryOnlyIterations = AtomicInteger(0)

    @Volatile
    private var lastObservedIteration: Int = -1

    @Volatile
    private var sawNonDiscoveryInCurrentIteration: Boolean = false

    fun reset() {
        exactCallStats.clear()
        consecutiveErrorsByTool.clear()
        userBoundaryRefusalsByTool.clear()
        consecutiveDiscoveryOnlyIterations.set(0)
        lastObservedIteration = -1
        sawNonDiscoveryInCurrentIteration = false
    }

    fun onIterationStarted(iteration: Int, isDiscoveryTool: Boolean) {
        synchronized(this) {
            if (iteration != lastObservedIteration) {
                if (lastObservedIteration >= 0) {
                    if (sawNonDiscoveryInCurrentIteration) {
                        consecutiveDiscoveryOnlyIterations.set(0)
                    } else {
                        consecutiveDiscoveryOnlyIterations.incrementAndGet()
                    }
                }
                lastObservedIteration = iteration
                sawNonDiscoveryInCurrentIteration = !isDiscoveryTool
            } else if (!isDiscoveryTool) {
                sawNonDiscoveryInCurrentIteration = true
            }
        }
    }

    fun exactStats(toolName: String, rawArguments: String): CallStats {
        return exactCallStats[buildSignature(toolName, rawArguments)] ?: CallStats()
    }

    fun consecutiveErrors(toolName: String): Int {
        return consecutiveErrorsByTool[toolName]?.get() ?: 0
    }

    fun userBoundaryRefusal(toolName: String): DriftOutcomeKind? {
        return userBoundaryRefusalsByTool[toolName]
    }

    fun discoveryStallStreak(): Int = consecutiveDiscoveryOnlyIterations.get()

    fun recordOutcome(
        toolName: String,
        rawArguments: String,
        outcome: DriftOutcomeKind,
        isDiscoveryTool: Boolean,
    ) {
        when (outcome) {
            DriftOutcomeKind.USER_REJECTED,
            DriftOutcomeKind.PERMISSION_DENIED,
            DriftOutcomeKind.LOGIN_REQUIRED -> {
                userBoundaryRefusalsByTool[toolName] = outcome
            }

            DriftOutcomeKind.SUCCESS -> {
                consecutiveErrorsByTool[toolName]?.set(0)
                val signature = buildSignature(toolName, rawArguments)
                exactCallStats.compute(signature) { _, prev ->
                    val current = prev ?: CallStats()
                    current.copy(
                        successCalls = current.successCalls + 1,
                        lastOutcome = outcome,
                    )
                }
            }

            DriftOutcomeKind.VALIDATION_ERROR -> {
                consecutiveErrorsByTool
                    .computeIfAbsent(toolName) { AtomicInteger(0) }
                    .incrementAndGet()
                val signature = buildSignature(toolName, rawArguments)
                exactCallStats.compute(signature) { _, prev ->
                    val current = prev ?: CallStats()
                    current.copy(
                        validationErrorCalls = current.validationErrorCalls + 1,
                        lastOutcome = outcome,
                    )
                }
            }

            DriftOutcomeKind.EXECUTION_ERROR -> {
                consecutiveErrorsByTool
                    .computeIfAbsent(toolName) { AtomicInteger(0) }
                    .incrementAndGet()
                val signature = buildSignature(toolName, rawArguments)
                exactCallStats.compute(signature) { _, prev ->
                    val current = prev ?: CallStats()
                    current.copy(
                        executionErrorCalls = current.executionErrorCalls + 1,
                        lastOutcome = outcome,
                    )
                }
            }
        }

        if (!isDiscoveryTool) {
            synchronized(this) {
                sawNonDiscoveryInCurrentIteration = true
            }
        }
    }

    fun canonicalSignature(toolName: String, rawArguments: String): String =
        canonicalSignatureOf(toolName, rawArguments)

    private fun buildSignature(toolName: String, rawArguments: String): String =
        canonicalSignatureOf(toolName, rawArguments)

    companion object {
        fun canonicalSignatureOf(toolName: String, rawArguments: String): String {
            val canonical = runCatching {
                val element = AppJson.parseToJsonElement(rawArguments.trim().ifEmpty { "{}" })
                canonicalizeJson(element).toString()
            }.getOrElse { rawArguments.trim() }
            return "$toolName::$canonical"
        }

        private fun canonicalizeJson(element: JsonElement): JsonElement = when (element) {
            is JsonObject -> JsonObject(
                element.entries
                    .sortedBy { it.key }
                    .associate { (k, v) -> k to canonicalizeJson(v) }
            )
            is JsonArray -> JsonArray(element.map(::canonicalizeJson))
            else -> element
        }
    }
}
