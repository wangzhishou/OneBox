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

package com.shifenmiao.ai.request

import com.shifenmiao.ai.context.TokenEstimator
import com.shifenmiao.core.R
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.unified.LlmStreamEvent
import com.shifenmiao.model.ai.unified.LlmTurnRequest
import com.shifenmiao.model.channel.OnDeviceAiCapabilities
import com.wanbaohe.common.localmodel.LocalLlmDevicePolicy
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

class LocalOnDeviceAdapter @Inject constructor(
    private val onDeviceLlmService: OnDeviceLlmService,
) : LlmProviderAdapter {

    override val protocol: AiRequestProtocol = AiRequestProtocol.LOCAL_ON_DEVICE

    override fun streamTurn(
        conversation: Conversation,
        request: LlmTurnRequest,
    ): Flow<LlmStreamEvent> = flow {
        if (!OnDeviceAiCapabilities.fromFlavor().isLocalChatSupported) {
            emit(LlmStreamEvent.Error(errorMessage = ON_DEVICE_LLM_UNSUPPORTED_ERROR))
            return@flow
        }

        val modelName = request.model
        when (val prepared = onDeviceLlmService.prepare(modelName)) {
            is LocalLlmPrepareResult.Failure -> {
                emit(LlmStreamEvent.Error(errorMessage = prepared.error.toLocalizedMessage()))
                return@flow
            }

            is LocalLlmPrepareResult.Success -> Unit
        }

        emit(
            LlmStreamEvent.ResponseStarted(
                responseId = "local-${UUID.randomUUID()}",
                model = modelName,
            )
        )

        val sessionId = "local-session-${conversation.id}"
        val model = conversation.engine.model
        val tools = LocalToolProtocol(request.tools)
        val window = LocalLlmDevicePolicy.recommendedContextWindowTokens(
            context = AppContext.getContext(),
            requested = model.contextWindowTokens,
        )
        val messages = tools.messages(request.messages, window)
        val maxTokens = if (messages !== request.messages && window > 0) {
            val remaining = window - TokenEstimator.estimateMessages(messages) - 64
            if (remaining <= 0) {
                emit(LlmStreamEvent.Error(errorMessage = LocalLlmError.ContextTooLong.toLocalizedMessage()))
                return@flow
            }
            minOf(model.maxTokens.takeIf { it > 0 } ?: remaining, remaining)
        } else model.maxTokens
        val generateRequest = OnDeviceLlmRequest(
            sessionId = sessionId,
            modelId = modelName,
            messages = messages,
            temperature = model.temperature,
            topP = model.topP,
            maxTokens = maxTokens,
        )

        val parser = LocalThinkParser { event -> tools.accept(event)?.let { emit(it) } }
        try {
            onDeviceLlmService.generate(generateRequest).collect { event ->
                var finishReason = (event as? LocalLlmGenerateEvent.Completed)?.finishReason
                if (event !is LocalLlmGenerateEvent.Token) {
                    parser.finish()
                    if (event is LocalLlmGenerateEvent.Completed) {
                        val result = tools.finish(finishReason == null || finishReason == "stop") {
                            LlmStreamEvent.Error(errorMessage = AppContext.getString(R.string.ai_local_invalid_tool_call))
                        }
                        if (result != null) emit(result)
                        if (result is LlmStreamEvent.Error) return@collect
                        if (result is LlmStreamEvent.ToolCallDeltaEvent) finishReason = "tool_calls"
                    }
                }
                when (event) {
                    is LocalLlmGenerateEvent.Token -> parser.append(event.text)
                    is LocalLlmGenerateEvent.Completed -> emit(
                        LlmStreamEvent.Completed(finishReason = finishReason)
                    )

                    is LocalLlmGenerateEvent.Failed -> emit(
                        LlmStreamEvent.Error(errorMessage = event.message)
                    )
                }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { onDeviceLlmService.cancel(sessionId) }
            throw e
        }
    }
}

fun LocalLlmError.toLocalizedMessage(): String = when (this) {
    LocalLlmError.ModelFileMissing -> AppContext.getString(R.string.ai_local_llm_error_model_missing)
    LocalLlmError.UnsupportedAbi -> AppContext.getString(R.string.ai_local_llm_error_unsupported_abi)
    LocalLlmError.NotEnoughMemory -> AppContext.getString(R.string.ai_local_llm_error_not_enough_memory)
    LocalLlmError.RuntimeLoadFailed -> AppContext.getString(R.string.ai_local_llm_error_runtime_load_failed)
    LocalLlmError.ContextTooLong -> AppContext.getString(R.string.ai_local_llm_error_context_too_long)
    LocalLlmError.GenerationCancelled -> AppContext.getString(R.string.ai_local_llm_error_generation_cancelled)
    is LocalLlmError.Unknown -> message
}

/** 只识别回复开头的思考块，保留正文中引用的标签。 */
internal class LocalThinkParser(private val send: suspend (LlmStreamEvent) -> Unit) {
    private enum class Phase { START, THINKING, ANSWER }

    private var phase = Phase.START
    private var pending = ""
    private var trimAnswer = false

    suspend fun append(delta: String) {
        var text = pending + delta
        pending = ""
        if (phase == Phase.START) {
            val start = text.trimStart()
            if (start.length < OPEN.length && OPEN.startsWith(start)) {
                pending = text
                return
            }
            if (start.startsWith(OPEN)) {
                phase = Phase.THINKING
                text = start.drop(OPEN.length)
            } else {
                phase = Phase.ANSWER
            }
        }
        if (phase == Phase.THINKING) {
            val end = text.indexOf(CLOSE)
            if (end < 0) {
                // 仅暂存可能跨 token 的闭合标签前缀。
                val last = text.lastIndexOf('<')
                if (last >= 0 && text.length - last < CLOSE.length && CLOSE.startsWith(text.substring(last))) {
                    pending = text.substring(last)
                    text = text.take(last)
                }
                if (text.isNotEmpty()) send(LlmStreamEvent.ReasoningDelta(text))
                return
            }
            if (end > 0) send(LlmStreamEvent.ReasoningDelta(text.take(end)))
            phase = Phase.ANSWER
            trimAnswer = true
            text = text.drop(end + CLOSE.length)
        }
        if (trimAnswer) {
            text = text.trimStart('\r', '\n')
            trimAnswer = text.isEmpty()
        }
        if (text.isNotEmpty()) send(LlmStreamEvent.TextDelta(text))
    }

    suspend fun finish() {
        if (pending.isEmpty()) return
        if (phase == Phase.THINKING) send(LlmStreamEvent.ReasoningDelta(pending))
        else send(LlmStreamEvent.TextDelta(pending))
        pending = ""
    }

    private companion object {
        const val OPEN = "<think>"
        const val CLOSE = "</think>"
    }
}
