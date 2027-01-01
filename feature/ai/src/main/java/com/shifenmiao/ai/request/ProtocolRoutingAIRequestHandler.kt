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

import com.shifenmiao.model.parseLooseJsonObject
import com.shifenmiao.model.ModelProvider.AppJson
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import com.shifenmiao.ai.BuildConfig
import com.shifenmiao.ai.error.AiChatErrorFactory
import com.shifenmiao.ai.upload.AttachmentContentResolver
import com.shifenmiao.ai.utils.AiUtils
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.database.image.dao.ImageDao
import com.shifenmiao.model.ai.AnthropicAnySerializer
import com.shifenmiao.model.ai.AnthropicMessage
import com.shifenmiao.model.ai.AnthropicMessagesRequest
import com.shifenmiao.model.ai.AnthropicMessagesResponse
import com.shifenmiao.model.ai.AnthropicTool
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.ai.AuthType
import com.shifenmiao.model.ai.BaiduWebSearch
import com.shifenmiao.model.ai.ChatCompletionChunk
import com.shifenmiao.model.ai.ChatCompletionRequest
import com.shifenmiao.model.ai.ChunkChoice
import com.shifenmiao.model.ai.CompletionTokensDetails
import com.shifenmiao.model.ai.ContentBlock
import com.shifenmiao.model.ai.ContentItem
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.FunctionCall
import com.shifenmiao.model.ai.FunctionCallDelta
import com.shifenmiao.model.ai.ImageSource
import com.shifenmiao.model.ai.ImageUrl
import com.shifenmiao.model.ai.ListOrStringContent
import com.shifenmiao.model.ai.Message
import com.shifenmiao.model.ai.RequestMessage
import com.shifenmiao.model.ai.ReasoningOptions
import com.shifenmiao.model.ai.StreamOptions
import com.shifenmiao.model.ai.ThinkingOptions
import com.shifenmiao.model.ai.ToolCall
import com.shifenmiao.model.ai.RoleType
import com.shifenmiao.model.ai.ToolCallDelta
import com.shifenmiao.model.ai.ToolDefinition
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.Usage
import com.shifenmiao.model.ai.openai.responses.ResponsesApiContentItem
import com.shifenmiao.model.ai.openai.responses.ResponsesApiInputItem
import com.shifenmiao.model.ai.openai.responses.ResponsesApiRequest
import com.shifenmiao.model.ai.openai.responses.ResponsesWebSearchTool
import com.shifenmiao.model.ai.unified.LlmContentPart
import com.shifenmiao.model.ai.unified.LlmMessage
import com.shifenmiao.model.ai.unified.LlmStreamEvent
import com.shifenmiao.model.ai.unified.LlmTurnRequest
import com.shifenmiao.network.AiRequestUrlResolver
import com.shifenmiao.network.api.AnthropicCompatibleService
import com.shifenmiao.network.api.OpenAICompatibleService
import com.shifenmiao.network.api.OpenAIWithApiKeyService
import com.shifenmiao.network.api.OwnProxyAIService
import com.wanbaohe.ai.request.AiProviderCapabilities
import com.wanbaohe.ai.request.DirectChatProvider
import com.t8rin.logger.makeLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ClosedSendChannelException
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Call
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject

class ProtocolRoutingAIRequestHandler @Inject constructor(
    private val openAICompatibleService: OpenAICompatibleService,
    private val ownProxyAIService: OwnProxyAIService,
    private val openAIWithApiKeyService: OpenAIWithApiKeyService,
    private val anthropicCompatibleService: AnthropicCompatibleService,
    private val attachmentContentResolver: AttachmentContentResolver,
    private val imageDao: ImageDao,
) : AIRequestHandler {

    override fun startChatWithStreaming(
        conversation: Conversation,
        messageEntityList: List<MessageEntity>,
        enableWebSearch: Boolean,
        enableReasoning: Boolean,
        tools: List<ToolDefinition>?
    ): Flow<LlmStreamEvent> = flow {
        val request = AiUtils.buildTurnRequest(
            conversation = conversation,
            messageEntityList = messageEntityList,
            contentReader = { path -> attachmentContentResolver.readContentFromPath(path) },
            imageDao = imageDao,
            tools = tools,
            enableWebSearch = enableWebSearch,
            enableReasoning = enableReasoning
        )
        startChatWithDirectRequest(conversation, request).collect { emit(it) }
    }

    override fun startChatWithDirectRequest(
        conversation: Conversation,
        chatCompletionRequest: LlmTurnRequest
    ): Flow<LlmStreamEvent> {
        return when (conversation.engine.requestProtocol) {
            AiRequestProtocol.RESPONSES_COMPATIBLE -> {
                if (chatCompletionRequest.stream) {
                    handleResponsesStreamOperation(conversation, chatCompletionRequest).buffer(Channel.BUFFERED)
                } else {
                    handleResponsesNonStreamOperation(conversation, chatCompletionRequest).buffer(Channel.BUFFERED)
                }
            }

            else -> {
                val mappedRequest = mapToChatCompletionRequest(
                    request = chatCompletionRequest,
                    engine = conversation.engine
                )
                if (mappedRequest.stream) {
                    handleChatStreamOperation(conversation, mappedRequest).buffer(Channel.BUFFERED)
                } else {
                    handleChatNonStreamOperation(conversation, mappedRequest).buffer(Channel.BUFFERED)
                }
            }
        }
    }


    /**
     * Chat Completions / Anthropic 兼容协议继续走现有 chunk 解析，
     * 但在出口统一转换为 [LlmStreamEvent]，避免 UI/Agent Loop 再感知 provider 结构。
     */
    private fun handleChatStreamOperation(
        conversation: Conversation,
        chatCompletionRequest: ChatCompletionRequest
    ): Flow<LlmStreamEvent> = callbackFlow {
        val engine = conversation.engine
        val call = createChatCall(
            conversation = conversation,
            chatCompletionRequest = chatCompletionRequest,
            streaming = true
        )
        var responseBody: ResponseBody? = null
        var sawFinish = false
        var sawDone = false
        var sawError = false
        var sawContent = false
        var lastMeaningfulChunkWasUsageOnly = false
        var finishReason: String? = null
        var chunkCount = 0
        var emittedResponseId: String? = null
        val supportsUsageOnlyEof = engine.requestProtocol == AiRequestProtocol.OPENAI_COMPATIBLE ||
            engine.requestProtocol == AiRequestProtocol.OWN_PROXY

        val anthropicState = if (engine.requestProtocol == AiRequestProtocol.ANTHROPIC_COMPATIBLE) {
            AiUtils.createAnthropicStreamState()
        } else {
            null
        }

        var channelClosed = false
        try {
            val response = call.execute()
            if (!response.isSuccessful) {
                if (isActive) {
                    sendEvent(AiUtils.extractDetailedErrorInfo(response).toErrorEvent())
                }
                close()
                return@callbackFlow
            }
            responseBody = response.body()
            if (responseBody == null) {
                if (isActive) {
                    sendEvent(LlmStreamEvent.Error(errorMessage = "Empty response body"))
                }
                close()
                return@callbackFlow
            }
            try {
                responseBody.byteStream().bufferedReader().use { reader ->
                    while (isActive) {
                        val line = try {
                            reader.readLine() ?: break
                        } catch (e: IOException) {
                            if (!isActive) break
                            sawError = true
                            emitStreamBodyIOException(e, emittedResponseId, "chunkCount=$chunkCount")
                            break
                        }
                        val chunk = AiUtils.processStreamLineByProtocol(
                            line = line,
                            protocol = engine.requestProtocol,
                            anthropicState = anthropicState
                        ) ?: continue
                        chunkCount++
                        val hasFinish = chunk.choices.any { choice ->
                            (!choice.finishReason.isNullOrBlank() && choice.finishReason != "null") ||
                                choice.message != null
                        }
                        if (hasFinish) {
                            sawFinish = true
                            finishReason = chunk.choices.firstNotNullOfOrNull { choice ->
                                choice.finishReason?.takeIf { it.isNotBlank() && it != "null" }
                            } ?: finishReason
                        }
                        // [DONE] / message_stop 等协议级最后一帧(isEnd 但无 finishReason);
                        // finish_reason 帧不算最后一帧 —— 它后面通常还有一帧 usage, 必须继续读。
                        // 流内错误帧(errorCode != 0)绝不能标记 sawDone，避免退出后补发 Completed。
                        if (chunk.errorCode == 0 && chunk.isEnd && !hasFinish) sawDone = true
                        if (chunk.errorCode != 0) sawError = true
                        var chunkHasDelta = false
                        var chunkHasUsage = false
                        for (event in mapChatChunkToEvents(chunk, emittedResponseId)) {
                            // Completed 不在此处透传, 延迟到流末尾统一发出:
                            // finish 帧之后还有 usage 帧, 先发 Completed 会让消费方
                            // 把随后的 UsageUpdated 当作"流后事件"丢弃, token 统计失真。
                            if (event is LlmStreamEvent.Completed) continue
                            when (event) {
                                is LlmStreamEvent.ResponseStarted -> emittedResponseId = event.responseId
                                is LlmStreamEvent.Error -> sawError = true
                                is LlmStreamEvent.TextDelta,
                                is LlmStreamEvent.ReasoningDelta,
                                is LlmStreamEvent.ToolCallDeltaEvent -> {
                                    sawContent = true
                                    chunkHasDelta = true
                                }
                                is LlmStreamEvent.UsageUpdated -> chunkHasUsage = true
                                else -> Unit
                            }
                            if (!sendEvent(event)) {
                                channelClosed = true
                                break
                            }
                        }
                        if (chunkHasDelta) {
                            lastMeaningfulChunkWasUsageOnly = false
                        } else if (chunkHasUsage) {
                            lastMeaningfulChunkWasUsageOnly = true
                        }
                        if (channelClosed || sawError) break
                        if (sawDone) {
                            if (BuildConfig.DEBUG) {
                                "Stream end marker received, breaking read loop (chunkCount=$chunkCount)"
                                    .makeLog("ProtocolRoutingAIRequestHandler")
                            }
                            break
                        }
                    }
                }
                if (BuildConfig.DEBUG) {
                    "Stream read loop exited: chunkCount=$chunkCount sawFinish=$sawFinish " +
                        "sawDone=$sawDone lastMeaningfulChunkWasUsageOnly=$lastMeaningfulChunkWasUsageOnly " +
                        "sawError=$sawError isActive=$isActive"
                        .makeLog("ProtocolRoutingAIRequestHandler")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                if (isActive) {
                    sawError = true
                    emitStreamBodyIOException(e, emittedResponseId, "chunkCount=$chunkCount")
                }
            } catch (e: Exception) {
                if (isActive) {
                    sawError = true
                    sendEvent(AiUtils.handleStreamingError(e, "Error processing stream data").toErrorEvent())
                }
            }

            if (isActive && !channelClosed && !sawError) {
                // 兼容仅以尾帧 usage-only 结束、未发 finish_reason / [DONE] 的 OpenAI/代理供应商：
                // 中途收到 usage 不提前结束流，后续若有正文会重置该标记；仅在正常 EOF 且最后一有效帧为 usage-only 时视作完成。
                if (sawFinish || sawDone || (supportsUsageOnlyEof && sawContent && lastMeaningfulChunkWasUsageOnly)) {
                    if (BuildConfig.DEBUG) {
                        "Stream completed, emitting deferred Completed (chunkCount=$chunkCount)"
                            .makeLog("ProtocolRoutingAIRequestHandler")
                    }
                    sendEvent(
                        LlmStreamEvent.Completed(
                            responseId = emittedResponseId,
                            finishReason = finishReason
                        )
                    )
                } else {
                    // 流在未收到协议结束标记时被对端/中间层关闭,
                    // 已流出的内容不完整 —— 不能当作正常 Completed 收尾, 否则调用方
                    // 会把残缺内容当完整回答持久化/计费。发 StreamAborted 由上层决定重试或报错。
                    "Stream closed without end marker, emitting StreamAborted (chunkCount=$chunkCount)"
                        .makeLog("ProtocolRoutingAIRequestHandler")
                    sendEvent(LlmStreamEvent.StreamAborted(responseId = emittedResponseId))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            if (isActive) {
                sendEvent(AiUtils.handleStreamingError(t, "Error executing request").toErrorEvent())
            }
        }
        close()
        awaitClose {
            runCatching { call.cancel() }
            runCatching { responseBody?.close() }
        }
    }.buffer(STREAM_BUFFER_CAPACITY).flowOn(Dispatchers.IO)

    private fun handleChatNonStreamOperation(
        conversation: Conversation,
        chatCompletionRequest: ChatCompletionRequest
    ): Flow<LlmStreamEvent> = flow {
        val engine = conversation.engine
        val chunk = withContext(Dispatchers.IO) {
            val call = createChatCall(
                conversation = conversation,
                chatCompletionRequest = chatCompletionRequest,
                streaming = false
            )
            val response = call.execute()
            if (response.isSuccessful) {
                try {
                    val json = response.body()?.string()
                    json?.let {
                        if (engine.requestProtocol == AiRequestProtocol.ANTHROPIC_COMPATIBLE) {
                            AppJson.decodeFromString<AnthropicMessagesResponse>(it)
                                .toChatCompletionChunk()
                        } else {
                            AiUtils.transformChatCompletion(AppJson.decodeFromString<ChatCompletionChunk>(it))
                        }
                    }
                } catch (_: Exception) {
                    AiUtils.extractDetailedErrorInfo(response)
                }
            } else {
                AiUtils.extractDetailedErrorInfo(response)
            }
        }
        if (chunk != null) {
            // Gson 时代 json 为 null 会以平台类型裸奔 NPE;这里显式判空,解析失败走 catch 的错误事件
            mapChatChunkToEvents(chunk).forEach { emit(it) }
        }
    }

    /**
     * Responses API 单独建模：
     * - input / previous_response_id 与 Chat 不同
     * - SSE 事件是 event-first，不再是统一 chunk 结构
     */
    private fun handleResponsesStreamOperation(
        conversation: Conversation,
        request: LlmTurnRequest
    ): Flow<LlmStreamEvent> = callbackFlow {
        val call = createResponsesCall(conversation, request, streaming = true)
        var responseBody: ResponseBody? = null
        val toolStates = mutableMapOf<Int, ResponseToolState>()
        val contentStates = mutableMapOf<ResponseContentKey, StringBuilder>()

        var channelClosed = false
        var headersReceived = false
        var emittedResponseId: String? = null
        try {
            val response = call.execute()
            if (!response.isSuccessful) {
                val chunk = AiUtils.extractDetailedErrorInfo(response)
                if (isActive) {
                    sendEvent(
                        LlmStreamEvent.Error(
                            errorCode = chunk.errorCode,
                            errorCodeName = chunk.errorCodeName,
                            errorMessage = chunk.errorMsg,
                        )
                    )
                }
                close()
                return@callbackFlow
            }
            responseBody = response.body()
            if (responseBody == null) {
                if (isActive) {
                    sendEvent(LlmStreamEvent.Error(errorMessage = "Empty response body"))
                }
                close()
                return@callbackFlow
            }
            headersReceived = true

            var currentEvent: String? = null
            val dataBuffer = StringBuilder()
            var sawCompleted = false
            var sawError = false
            suspend fun flushEvent() {
                if (dataBuffer.isEmpty()) return
                val payload = dataBuffer.toString().trim()
                dataBuffer.clear()
                val events = parseResponsesSsePayload(payload, currentEvent, toolStates, contentStates)
                for (event in events) {
                    when (event) {
                        is LlmStreamEvent.ResponseStarted -> emittedResponseId = event.responseId
                        is LlmStreamEvent.Completed -> sawCompleted = true
                        is LlmStreamEvent.Error -> sawError = true
                        else -> Unit
                    }
                    if (!sendEvent(event)) {
                        channelClosed = true
                        break
                    }
                }
                currentEvent = null
            }

            responseBody.byteStream().bufferedReader().use { reader ->
                while (isActive && !channelClosed && !sawError) {
                    val line = reader.readLine() ?: break
                    when {
                        line.startsWith("event:") -> currentEvent = line.removePrefix("event:").trim()
                        line.startsWith("data:") -> dataBuffer.appendLine(line.removePrefix("data:").trim())
                        line.isBlank() -> flushEvent()
                    }
                }
                if (!channelClosed && !sawError) {
                    flushEvent()
                }
            }
            if (isActive && !channelClosed && !sawCompleted && !sawError) {
                "Responses stream closed without completion event, emitting StreamAborted"
                    .makeLog("ProtocolRoutingAIRequestHandler")
                sendEvent(LlmStreamEvent.StreamAborted(responseId = emittedResponseId))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            if (isActive) {
                if (headersReceived && t is IOException) {
                    emitStreamBodyIOException(t, emittedResponseId, "protocol=RESPONSES")
                } else {
                    sendEvent(LlmStreamEvent.Error(errorMessage = t.message ?: "Responses stream failed"))
                }
            }
        }
        close()
        awaitClose {
            runCatching { call.cancel() }
            runCatching { responseBody?.close() }
        }
    }.buffer(STREAM_BUFFER_CAPACITY).flowOn(Dispatchers.IO)

    /**
     * 向 callbackFlow 投递事件：缓冲未满时走非挂起 trySend，缓冲满时退化为挂起 send，
     * 确保增量、错误及终态事件（Completed / StreamAborted / Error）都不会因缓冲满而静默丢失。
     */
    private suspend fun ProducerScope<LlmStreamEvent>.emitStreamBodyIOException(
        error: IOException,
        responseId: String?,
        logContext: String = "",
    ) {
        if (error is SocketTimeoutException || AiChatErrorFactory.isOffline()) {
            sendEvent(AiUtils.handleStreamingError(error, "IO error while reading stream").toErrorEvent())
        } else {
            val detail = "${error.javaClass.simpleName}: ${error.message.orEmpty()}".trim()
            "Stream IO interrupted before end marker: $detail $logContext"
                .makeLog("ProtocolRoutingAIRequestHandler")
            sendEvent(LlmStreamEvent.StreamAborted(responseId = responseId, detail = detail))
        }
    }

    private suspend fun ProducerScope<LlmStreamEvent>.sendEvent(event: LlmStreamEvent): Boolean {
        val result = trySend(event)
        if (result.isSuccess) return true
        if (result.isClosed) return false
        return try {
            send(event)
            true
        } catch (_: ClosedSendChannelException) {
            false
        }
    }

    private fun handleResponsesNonStreamOperation(
        conversation: Conversation,
        request: LlmTurnRequest
    ): Flow<LlmStreamEvent> = flow {
        var body = ""
        val errorChunk = withContext(Dispatchers.IO) {
            val call = createResponsesCall(conversation, request, streaming = false)
            val response = call.execute()
            if (!response.isSuccessful) {
                AiUtils.extractDetailedErrorInfo(response)
            } else {
                body = response.body()?.string().orEmpty()
                null
            }
        }
        if (errorChunk != null) {
            emit(
                LlmStreamEvent.Error(
                    errorCode = errorChunk.errorCode,
                    errorCodeName = errorChunk.errorCodeName,
                    errorMessage = errorChunk.errorMsg,
                )
            )
            return@flow
        }
        parseResponsesResponse(body).forEach { emit(it) }
    }

    private fun createChatCall(
        conversation: Conversation,
        chatCompletionRequest: ChatCompletionRequest,
        streaming: Boolean
    ): Call<ResponseBody> {
        val engine = conversation.engine
        val url = AiRequestUrlResolver.resolveRequestUrl(engine)
        val useDirect = AiRequestUrlResolver.shouldUseDirectRequest(engine)

        return when (engine.requestProtocol) {
            AiRequestProtocol.ANTHROPIC_COMPATIBLE -> {
                val anthropicRequest = convertToAnthropicRequest(chatCompletionRequest)
                if (!useDirect) {
                    if (streaming) {
                        ownProxyAIService.messagesWithStreaming(url = url, request = anthropicRequest)
                    } else {
                        ownProxyAIService.messagesNoStreaming(url = url, request = anthropicRequest)
                    }
                } else {
                    val apiKey = if (engine.authType == AuthType.API_KEY) {
                        AiRequestUrlResolver.resolveApiKey(engine)
                    } else {
                        null
                    }
                    val authorization = AiRequestUrlResolver.resolveAuthorizationHeader(engine)
                    if (streaming) {
                        anthropicCompatibleService.messagesWithStreaming(
                            url = url,
                            apiKey = apiKey,
                            request = anthropicRequest,
                            authorization = authorization,
                        )
                    } else {
                        anthropicCompatibleService.messagesNoStreaming(
                            url = url,
                            apiKey = apiKey,
                            request = anthropicRequest,
                            authorization = authorization,
                        )
                    }
                }
            }
            AiRequestProtocol.OPENAI_COMPATIBLE -> {
                if (!useDirect) {
                    if (streaming) {
                        ownProxyAIService.chatWithStreaming(url = url, chatCompletionRequest = chatCompletionRequest)
                    } else {
                        ownProxyAIService.chatNoStreaming(url = url, chatCompletionRequest = chatCompletionRequest)
                    }
                } else {
                    when (engine.authType) {
                        AuthType.API_KEY -> {
                            val apiKey = AiRequestUrlResolver.resolveApiKey(engine) ?: ""
                            if (streaming) {
                                openAIWithApiKeyService.chatWithStreaming(url = url, apiKey = apiKey, chatCompletionRequest = chatCompletionRequest)
                            } else {
                                openAIWithApiKeyService.chatNoStreaming(url = url, apiKey = apiKey, chatCompletionRequest = chatCompletionRequest)
                            }
                        }
                        else -> {
                            val authorization = AiRequestUrlResolver.resolveAuthorizationHeader(engine)
                            if (streaming) {
                                openAICompatibleService.chatWithStreaming(url = url, authorization = authorization, chatCompletionRequest = chatCompletionRequest)
                            } else {
                                openAICompatibleService.chatNoStreaming(url = url, authorization = authorization, chatCompletionRequest = chatCompletionRequest)
                            }
                        }
                    }
                }
            }
            AiRequestProtocol.OWN_PROXY -> {
                if (streaming) {
                    ownProxyAIService.chatWithStreaming(url = url, chatCompletionRequest = chatCompletionRequest)
                } else {
                    ownProxyAIService.chatNoStreaming(url = url, chatCompletionRequest = chatCompletionRequest)
                }
            }
            AiRequestProtocol.RESPONSES_COMPATIBLE -> error("Responses API should be routed via createResponsesCall")
            // Jev 不是 chat 协议, 走 JevMoveChooser / JevService 链路, 不会到达 chat 路由。
            AiRequestProtocol.JEV -> error("JEV engine should be routed via JevMoveChooser, not ProtocolRoutingAIRequestHandler")
            // Pikafish 不是 chat 协议, 走 PikafishMoveChooser / XiangqiEngineService 链路。
            AiRequestProtocol.PIKAFISH -> error("PIKAFISH engine should be routed via PikafishMoveChooser, not ProtocolRoutingAIRequestHandler")
            // 端侧本地推理不走 HTTP；Gateway 已在更上层按 protocol 分流到 LocalOnDeviceAdapter，
            // 理论上不会到达此处。error() 是为了在出现回归 bug 时立刻暴露。
            AiRequestProtocol.LOCAL_ON_DEVICE -> error("Local on-device engine should be routed via LocalOnDeviceAdapter, not ProtocolRoutingAIRequestHandler")
        }
    }

    private fun createResponsesCall(
        conversation: Conversation,
        request: LlmTurnRequest,
        streaming: Boolean
    ): Call<ResponseBody> {
        val engine = conversation.engine
        val url = AiRequestUrlResolver.resolveRequestUrl(engine)
        val mappedRequest = mapToResponsesRequest(request, engine)
        if (!AiRequestUrlResolver.shouldUseDirectRequest(engine)) {
            return if (streaming) {
                ownProxyAIService.responsesWithStreaming(url = url, request = mappedRequest)
            } else {
                ownProxyAIService.responsesNoStreaming(url = url, request = mappedRequest)
            }
        }
        return when (engine.authType) {
            AuthType.API_KEY -> {
                val apiKey = AiRequestUrlResolver.resolveApiKey(engine) ?: ""
                if (streaming) {
                    openAIWithApiKeyService.responsesWithStreaming(url = url, apiKey = apiKey, responsesApiRequest = mappedRequest)
                } else {
                    openAIWithApiKeyService.responsesNoStreaming(url = url, apiKey = apiKey, responsesApiRequest = mappedRequest)
                }
            }
            else -> {
                val authorization = AiRequestUrlResolver.resolveAuthorizationHeader(engine)
                if (streaming) {
                    openAICompatibleService.responsesWithStreaming(url = url, authorization = authorization, responsesApiRequest = mappedRequest)
                } else {
                    openAICompatibleService.responsesNoStreaming(url = url, authorization = authorization, responsesApiRequest = mappedRequest)
                }
            }
        }
    }

    private fun mapToChatCompletionRequest(
        request: LlmTurnRequest,
        engine: AiEngine
    ): ChatCompletionRequest {
        val isProxyRoute = AiRequestUrlResolver.shouldUseProxyRequest(engine)
        val hasTools = !request.tools.isNullOrEmpty()
        val effectiveWebSearch = request.webSearchEnabled && AiProviderCapabilities.canUseNativeWebSearch(engine)

        var enableWebSearch: Boolean? = null
        var enableSearch: Boolean? = null
        var enableThinking: Boolean? = null
        var thinking: ThinkingOptions? = null
        var reasoning: ReasoningOptions? = null
        var reasoningEffort: String? = null
        var webSearch: BaiduWebSearch? = null

        if (isProxyRoute) {
            if (effectiveWebSearch) enableWebSearch = true
            if (request.reasoningEnabled) reasoning = ReasoningOptions(enabled = true)
        } else {
            when (AiProviderCapabilities.resolveDirectChatProvider(engine)) {
                DirectChatProvider.OPENAI,
                DirectChatProvider.GEMINI -> {
                    if (request.reasoningEnabled) reasoningEffort = "medium"
                }
                DirectChatProvider.OPENROUTER -> {
                    if (request.reasoningEnabled) reasoning = ReasoningOptions(enabled = true)
                }
                DirectChatProvider.QWEN -> {
                    if (effectiveWebSearch) enableSearch = true
                    if (engine.model.canReasoning) {
                        // 阿里云 DashScope 部分开源思考模型仅支持流式思考，非流式时必须显式置 false
                        enableThinking = request.reasoningEnabled && request.stream
                    }
                }
                DirectChatProvider.DEEPSEEK -> {
                    if (engine.model.canReasoning) {
                        thinking = when {
                            request.reasoningEnabled -> ThinkingOptions(type = "enabled")
                            !request.model.contains("reasoner", ignoreCase = true) -> ThinkingOptions(type = "disabled")
                            else -> null
                        }
                    }
                }
                DirectChatProvider.DOUBAO -> {
                    if (engine.model.canReasoning) {
                        thinking = ThinkingOptions(type = if (request.reasoningEnabled) "enabled" else "disabled")
                    }
                }
                DirectChatProvider.ZHIPU -> {
                    // 智谱部分新版 GLM 模型为强制思考，传 disabled 会报 1210，仅开启时显式传 enabled
                    if (request.reasoningEnabled && engine.model.canReasoning) {
                        thinking = ThinkingOptions(type = "enabled")
                    }
                }
                DirectChatProvider.BAIDU -> {
                    if (effectiveWebSearch) webSearch = BaiduWebSearch(enable = true)
                }
                DirectChatProvider.KIMI,
                DirectChatProvider.OTHER -> Unit
            }
        }

        return ChatCompletionRequest(
            model = request.model,
            stream = request.stream,
            streamOptions = if (request.stream) StreamOptions(includeUsage = true) else null,
            messages = buildChatCompletionMessages(request.messages, engine, hasTools),
            tools = request.tools,
            enableWebSearch = enableWebSearch,
            enableSearch = enableSearch,
            enableThinking = enableThinking,
            thinking = thinking,
            reasoning = reasoning,
            reasoningEffort = reasoningEffort,
            webSearch = webSearch,
        )
    }

    /**
     * 将统一消息序列转换为 Chat Completions 请求消息列表：
     * - tool 消息只保留标准字段（role / tool_call_id / 纯文本 content），不附带非标准 name；
     * - 工具返回的图片在连续 tool 结果之后合并为一条 user 多模态消息回传，
     *   避免 OpenAI Chat Completions 拒绝 tool 消息里的 image_url 且不破坏并行 tool_call 配对。
     */
    private fun buildChatCompletionMessages(
        messages: List<LlmMessage>,
        engine: AiEngine,
        hasTools: Boolean,
    ): List<RequestMessage> {
        val result = mutableListOf<RequestMessage>()
        val pendingToolImages = mutableListOf<ContentItem.ImageContent>()

        fun flushPendingToolImages() {
            if (pendingToolImages.isEmpty()) return
            result += RequestMessage.createMultiContentMessage(
                role = RoleType.USER.value,
                contentItems = buildList {
                    add(
                        ContentItem.TextContent(
                            text = "Images returned by the preceding tool call(s):"
                        )
                    )
                    addAll(pendingToolImages)
                }
            )
            pendingToolImages.clear()
        }

        for (message in messages) {
            if (message.role == RoleType.TOOL.value) {
                result += RequestMessage(
                    role = RoleType.TOOL.value,
                    content = ListOrStringContent.StringContent(message.textContent()),
                    toolCallId = message.toolCallId,
                )
                message.parts.filterIsInstance<LlmContentPart.ImageUrlPart>().forEach { imagePart ->
                    pendingToolImages += ContentItem.ImageContent(imageUrl = ImageUrl(url = imagePart.url))
                }
            } else {
                flushPendingToolImages()
                result += message.toRequestMessage().adjustReasoningContentForChatProvider(engine, hasTools)
            }
        }
        flushPendingToolImages()
        return result
    }

    private fun RequestMessage.adjustReasoningContentForChatProvider(
        engine: AiEngine,
        hasTools: Boolean,
    ): RequestMessage {
        if (role != RoleType.ASSISTANT.value) {
            return copy(reasoningContent = null)
        }

        val isAssistantToolCallMessage = !toolCalls.isNullOrEmpty()
        val isDeepSeek = AiProviderCapabilities.isDeepSeek(engine)

        // DeepSeek Thinking Mode 携带 tools 时要求所有历史 assistant 消息均回传 reasoning_content
        if (isDeepSeek && (hasTools || isAssistantToolCallMessage)) {
            return if (!reasoningContent.isNullOrBlank()) {
                this
            } else {
                copy(reasoningContent = "")
            }
        }

        if (!isAssistantToolCallMessage) {
            return copy(reasoningContent = null)
        }

        if (!AiProviderCapabilities.supportsChatReasoningContent(engine)) {
            return copy(reasoningContent = null)
        }

        return when {
            !reasoningContent.isNullOrBlank() -> this
            AiProviderCapabilities.isKimi(engine) -> copy(reasoningContent = "")
            else -> this
        }
    }

    private fun mapToResponsesRequest(
        request: LlmTurnRequest,
        engine: AiEngine
    ): ResponsesApiRequest {
        val effectiveWebSearch = request.webSearchEnabled && AiProviderCapabilities.canUseNativeWebSearch(engine)
        val tools = buildList<JsonObject> {
            request.tools?.forEach { tool ->
                add(tool.toResponsesToolJson())
            }
            if (effectiveWebSearch) {
                add(AppJson.encodeToJsonElement(ResponsesWebSearchTool()).jsonObject)
            }
        }.takeIf { it.isNotEmpty() }
        return ResponsesApiRequest(
            model = request.model,
            input = buildResponsesInputItems(request.messages),
            stream = request.stream,
            tools = tools,
            reasoning = if (request.reasoningEnabled) {
                ReasoningOptions()
            } else {
                null
            },
            previousResponseId = request.previousResponseId?.takeIf { it.isNotBlank() }
        )
    }

    private fun ToolDefinition.toResponsesToolJson(): JsonObject {
        return buildJsonObject {
            put("type", type)
            put("name", function.name)
            put("description", function.description)
            function.parameters?.let { put("parameters", AppJson.encodeToJsonElement(it)) }
        }
    }

    /**
     * 将统一消息序列转换为 Responses API input 列表。
     * 连续的工具结果消息会先集中输出所有 FunctionCallOutput，再把其中附带的图片以紧随其后的
     * user Message(InputImage) 透传给模型，兼顾并行工具调用的协议合法性与多模态回传。
     */
    private fun buildResponsesInputItems(messages: List<LlmMessage>): List<ResponsesApiInputItem> {
        val items = mutableListOf<ResponsesApiInputItem>()
        val pendingToolImages = mutableListOf<ResponsesApiContentItem.InputImage>()

        fun flushPendingToolImages() {
            if (pendingToolImages.isEmpty()) return
            items += ResponsesApiInputItem.Message(
                role = RoleType.USER.value,
                content = buildList {
                    add(
                        ResponsesApiContentItem.InputText(
                            text = "Images returned by the preceding tool call(s):"
                        )
                    )
                    addAll(pendingToolImages)
                }
            )
            pendingToolImages.clear()
        }

        for (message in messages) {
            if (message.role == RoleType.TOOL.value) {
                items += ResponsesApiInputItem.FunctionCallOutput(
                    callId = message.toolCallId ?: "",
                    output = message.textContent()
                )
                message.parts.filterIsInstance<LlmContentPart.ImageUrlPart>().forEach { imagePart ->
                    pendingToolImages += ResponsesApiContentItem.InputImage(imageUrl = imagePart.url)
                }
            } else {
                flushPendingToolImages()
                items += message.toResponsesInputItems()
            }
        }
        flushPendingToolImages()
        return items
    }

    private fun LlmMessage.toResponsesInputItems(): List<ResponsesApiInputItem> {
        if (role == RoleType.TOOL.value) {
            return listOf(
                ResponsesApiInputItem.FunctionCallOutput(
                    callId = toolCallId ?: "",
                    output = textContent()
                )
            )
        }

        val items = mutableListOf<ResponsesApiInputItem>()
        if (parts.isNotEmpty()) {
            val isAssistant = role == RoleType.ASSISTANT.value
            val contentItems = parts.mapNotNull { part ->
                when (part) {
                    is LlmContentPart.Text -> if (isAssistant) {
                        ResponsesApiContentItem.OutputText(text = part.text)
                    } else {
                        ResponsesApiContentItem.InputText(text = part.text)
                    }
                    is LlmContentPart.ImageUrlPart -> if (isAssistant) {
                        // Responses API 的 assistant 消息仅允许 output_text / refusal
                        null
                    } else {
                        ResponsesApiContentItem.InputImage(imageUrl = part.url)
                    }
                }
            }
            if (contentItems.isNotEmpty()) {
                items += ResponsesApiInputItem.Message(
                    role = role,
                    content = contentItems
                )
            }
        }
        if (toolCalls.isNotEmpty()) {
            items += toolCalls.map {
                ResponsesApiInputItem.FunctionCall(
                    callId = it.id,
                    name = it.function.name,
                    arguments = it.function.arguments
                )
            }
        }
        return items
    }

    private fun mapChatChunkToEvents(
        chunk: ChatCompletionChunk,
        emittedResponseId: String? = null
    ): List<LlmStreamEvent> {
        if (chunk.errorCode != 0) return listOf(chunk.toErrorEvent())
        val events = mutableListOf<LlmStreamEvent>()
        val responseId = chunk.id?.takeIf { it.isNotBlank() }
        if (responseId != null && responseId != emittedResponseId) {
            events += LlmStreamEvent.ResponseStarted(responseId = responseId, model = chunk.model)
        }
        chunk.usage?.takeIf { it.totalTokens > 0 }?.let { events += LlmStreamEvent.UsageUpdated(it) }
        if (!chunk.searchResults.isNullOrEmpty() || chunk.searchInfo?.searchResults?.isNotEmpty() == true) {
            events += LlmStreamEvent.SearchResultsEvent(chunk.searchResults, chunk.searchInfo)
        }
        val choice = chunk.choices.firstOrNull()
        choice?.delta?.toolCalls?.takeIf { it.isNotEmpty() }?.let {
            events += LlmStreamEvent.ToolCallDeltaEvent(it)
        }
        if (choice?.delta?.toolCalls == null) {
            choice?.message?.toolCalls?.takeIf { it.isNotEmpty() }?.let { toolCalls ->
                events += LlmStreamEvent.ToolCallDeltaEvent(toolCalls.mapIndexed { index, toolCall ->
                    ToolCallDelta(
                        index = index,
                        id = toolCall.id,
                        type = toolCall.type,
                        function = FunctionCallDelta(
                            name = toolCall.function.name,
                            arguments = toolCall.function.arguments
                        )
                    )
                })
            }
        }
        choice?.delta?.content?.takeIf { it.isNotEmpty() }?.let {
            events += LlmStreamEvent.TextDelta(it)
        } ?: choice?.message?.content?.takeIf { choice.delta == null && !it.isNullOrEmpty() }?.let {
            events += LlmStreamEvent.TextDelta(it)
        }
        choice?.delta?.reasoningContent?.takeIf { it.isNotEmpty() }?.let {
            events += LlmStreamEvent.ReasoningDelta(it)
        } ?: choice?.message?.reasoningContent?.takeIf { choice.delta == null && !it.isNullOrEmpty() }?.let {
            events += LlmStreamEvent.ReasoningDelta(it)
        }
        val isEnd = chunk.isEnd || choice?.message != null || (choice?.finishReason != null && choice.finishReason != "null")
        if (isEnd) {
            events += LlmStreamEvent.Completed(
                responseId = responseId,
                finishReason = choice?.finishReason
            )
        }
        return events
    }

    private fun parseResponsesSsePayload(
        payload: String,
        eventName: String?,
        toolStates: MutableMap<Int, ResponseToolState>,
        contentStates: MutableMap<ResponseContentKey, StringBuilder>
    ): List<LlmStreamEvent> {
        if (payload.isBlank() || payload == "[DONE]") return emptyList()
        val json = runCatching { AppJson.parseToJsonElement(payload).jsonObject }.getOrNull()
            ?: return listOf(LlmStreamEvent.Error(errorMessage = payload))
        val type = json.string("type") ?: eventName.orEmpty()
        return when (type) {
            "response.created", "response.in_progress" -> {
                val response = json.objectValue("response") ?: json
                val responseId = response.string("id").orEmpty()
                if (responseId.isBlank()) emptyList()
                else listOf(LlmStreamEvent.ResponseStarted(responseId = responseId, model = response.string("model")))
            }
            "response.output_text.delta" -> listOfNotNull(
                emitResponsesContentDelta(
                    outputIndex = json.intValue("output_index") ?: 0,
                    contentIndex = json.intValue("content_index") ?: 0,
                    contentType = type,
                    delta = json.string("delta").orEmpty(),
                    contentStates = contentStates
                )
            )
            "response.reasoning_text.delta" -> {
                listOfNotNull(
                    emitResponsesContentDelta(
                        outputIndex = json.intValue("output_index") ?: 0,
                        contentIndex = json.intValue("content_index") ?: json.intValue("summary_index") ?: 0,
                        contentType = type,
                        delta = json.string("delta").orEmpty(),
                        contentStates = contentStates
                    )
                )
            }
            "response.reasoning_summary_text.delta" -> {
                listOfNotNull(
                    emitResponsesContentDelta(
                        outputIndex = json.intValue("output_index") ?: 0,
                        contentIndex = json.intValue("summary_index") ?: json.intValue("content_index") ?: 0,
                        contentType = type,
                        delta = json.string("delta").orEmpty(),
                        contentStates = contentStates
                    )
                )
            }
            "response.output_text.done", "response.reasoning_text.done" -> {
                listOfNotNull(
                    emitResponsesContentSnapshot(
                        outputIndex = json.intValue("output_index") ?: 0,
                        contentIndex = json.intValue("content_index") ?: json.intValue("summary_index") ?: 0,
                        contentType = type,
                        text = json.string("text").orEmpty(),
                        contentStates = contentStates,
                        deduplicateAgainstState = true
                    )
                )
            }
            "response.reasoning_summary_text.done" -> {
                listOfNotNull(
                    emitResponsesContentSnapshot(
                        outputIndex = json.intValue("output_index") ?: 0,
                        contentIndex = json.intValue("summary_index") ?: json.intValue("content_index") ?: 0,
                        contentType = type,
                        text = json.string("text").orEmpty(),
                        contentStates = contentStates,
                        deduplicateAgainstState = true
                    )
                )
            }
            "response.reasoning_summary_part.added", "response.reasoning_summary_part.done" -> {
                val part = json.objectValue("part") ?: return emptyList()
                listOfNotNull(
                    emitResponsesContentSnapshot(
                        outputIndex = json.intValue("output_index") ?: 0,
                        contentIndex = json.intValue("summary_index") ?: json.intValue("content_index") ?: 0,
                        contentType = part.string("type"),
                        text = part.string("text").orEmpty(),
                        contentStates = contentStates,
                        deduplicateAgainstState = true
                    )
                )
            }
            "response.content_part.added", "response.content_part.done" -> {
                val part = json.objectValue("part") ?: return emptyList()
                listOfNotNull(
                    emitResponsesContentSnapshot(
                        outputIndex = json.intValue("output_index") ?: 0,
                        contentIndex = json.intValue("content_index") ?: 0,
                        contentType = part.string("type"),
                        text = part.string("text").orEmpty(),
                        contentStates = contentStates,
                        deduplicateAgainstState = true
                    )
                )
            }
            "response.output_item.added", "response.output_item.done" -> {
                val item = json.objectValue("item") ?: return emptyList()
                val index = json.intValue("output_index") ?: 0
                parseResponsesOutputItem(
                    item = item,
                    index = index,
                    toolStates = toolStates,
                    contentStates = contentStates,
                    deduplicateAgainstState = true
                )
            }
            "response.function_call_arguments.delta" -> {
                val index = json.intValue("output_index") ?: 0
                val state = toolStates.getOrPut(index) { ResponseToolState(index = index) }
                val delta = json.string("delta").orEmpty()
                if (delta.isNotEmpty()) state.arguments.append(delta)
                listOf(
                    LlmStreamEvent.ToolCallDeltaEvent(
                        listOf(
                            ToolCallDelta(
                                index = index,
                                id = state.callId.takeIf { it.isNotBlank() },
                                type = "function",
                                function = FunctionCallDelta(
                                    name = state.name.takeIf { it.isNotBlank() },
                                    arguments = delta
                                )
                            )
                        )
                    )
                )
            }
            "response.function_call_arguments.done" -> {
                val index = json.intValue("output_index") ?: 0
                val state = toolStates.getOrPut(index) { ResponseToolState(index = index) }
                val fullArguments = json.stringOrJson("arguments").orEmpty()
                val delta = when {
                    fullArguments.isBlank() -> ""
                    fullArguments.startsWith(state.arguments.toString()) -> {
                        fullArguments.removePrefix(state.arguments.toString())
                    }
                    state.arguments.isEmpty() -> fullArguments
                    else -> ""
                }
                if (delta.isEmpty()) {
                    emptyList()
                } else {
                    state.arguments.append(delta)
                    listOf(
                        LlmStreamEvent.ToolCallDeltaEvent(
                            listOf(
                                ToolCallDelta(
                                    index = index,
                                    id = state.callId.takeIf { it.isNotBlank() },
                                    type = "function",
                                    function = FunctionCallDelta(
                                        name = null,
                                        arguments = delta
                                    )
                                )
                            )
                        )
                    )
                }
            }
            "response.completed" -> {
                val response = json.objectValue("response") ?: json
                buildList {
                    response.string("id")?.takeIf { it.isNotBlank() }?.let {
                        add(LlmStreamEvent.ResponseStarted(responseId = it, model = response.string("model")))
                    }
                    response.objectValue("usage")?.toUsageEvent()?.let { add(it) }
                    response.arrayValue("output")?.forEachIndexed { index, element ->
                        if (element is JsonObject) {
                            addAll(
                                parseResponsesOutputItem(
                                    item = element,
                                    index = index,
                                    toolStates = toolStates,
                                    contentStates = contentStates,
                                    deduplicateAgainstState = true
                                )
                            )
                        }
                    }
                    add(
                        LlmStreamEvent.Completed(
                            responseId = response.string("id"),
                            finishReason = response.string("status") ?: "completed",
                            outputItemsJson = response.arrayValue("output")?.toString()
                        )
                    )
                }
            }
            "error", "response.failed", "response.incomplete" -> {
                val errorObj = json.objectValue("error")
                    ?: json.objectValue("response")?.objectValue("error")
                val message = errorObj?.string("message")
                    ?: json.string("message")
                    ?: payload
                listOf(
                    LlmStreamEvent.Error(
                        errorCode = 1,
                        errorCodeName = errorObj?.string("code").orEmpty(),
                        errorMessage = message,
                    )
                )
            }
            else -> emptyList()
        }
    }

    private fun parseResponsesResponse(body: String): List<LlmStreamEvent> {
        if (body.isBlank()) return listOf(LlmStreamEvent.Error(errorMessage = "Empty response body"))
        val json = runCatching { AppJson.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return listOf(LlmStreamEvent.Error(errorMessage = body))
        val events = mutableListOf<LlmStreamEvent>()
        val responseId = json.string("id")
        responseId?.takeIf { it.isNotBlank() }?.let {
            events += LlmStreamEvent.ResponseStarted(responseId = it, model = json.string("model"))
        }
        json.objectValue("usage")?.toUsageEvent()?.let { events += it }
        val toolStates = mutableMapOf<Int, ResponseToolState>()
        val contentStates = mutableMapOf<ResponseContentKey, StringBuilder>()
        json.arrayValue("output")?.forEachIndexed { index, element ->
            if (element is JsonObject) {
                events += parseResponsesOutputItem(
                    item = element,
                    index = index,
                    toolStates = toolStates,
                    contentStates = contentStates,
                    deduplicateAgainstState = false
                )
            }
        }
        events += LlmStreamEvent.Completed(
            responseId = responseId,
            finishReason = json.string("status") ?: "completed",
            outputItemsJson = json.arrayValue("output")?.toString()
        )
        return events
    }

    private fun parseResponsesOutputItem(
        item: JsonObject,
        index: Int,
        toolStates: MutableMap<Int, ResponseToolState>,
        contentStates: MutableMap<ResponseContentKey, StringBuilder>,
        deduplicateAgainstState: Boolean
    ): List<LlmStreamEvent> {
        return when (item.string("type")) {
            "message" -> {
                val content = item.arrayValue("content") ?: return emptyList()
                content.mapIndexedNotNull { contentIndex, child ->
                    val childObj = child as? JsonObject ?: return@mapIndexedNotNull null
                    emitResponsesContentSnapshot(
                        outputIndex = index,
                        contentIndex = contentIndex,
                        contentType = childObj.string("type"),
                        text = childObj.string("text").orEmpty(),
                        contentStates = contentStates,
                        deduplicateAgainstState = deduplicateAgainstState
                    )
                }
            }
            "function_call", "tool_call" -> {
                val state = toolStates.getOrPut(index) { ResponseToolState(index = index) }
                val callId = item.responseToolCallId().orEmpty()
                val callIdDelta = if (callId.isNotBlank() && state.callId.isBlank()) {
                    state.callId = callId
                    callId
                } else {
                    null
                }

                val fullName = item.string("name").orEmpty()
                val nameDelta = when {
                    fullName.isBlank() -> null
                    state.name.isBlank() -> {
                        state.name = fullName
                        fullName
                    }
                    fullName.startsWith(state.name) && fullName.length > state.name.length -> {
                        fullName.removePrefix(state.name).also { state.name = fullName }
                    }
                    else -> null
                }

                val fullArguments = item.stringOrJson("arguments").orEmpty()
                val argumentsDelta = when {
                    fullArguments.isBlank() -> null
                    fullArguments.startsWith(state.arguments.toString()) -> {
                        fullArguments.removePrefix(state.arguments.toString()).ifEmpty { null }
                    }
                    state.arguments.isEmpty() -> fullArguments
                    else -> null
                }

                argumentsDelta?.let { state.arguments.append(it) }

                if (callIdDelta == null && nameDelta == null && argumentsDelta == null) {
                    emptyList()
                } else {
                    listOf(
                        LlmStreamEvent.ToolCallDeltaEvent(
                            listOf(
                                ToolCallDelta(
                                    index = index,
                                    id = state.callId.takeIf { it.isNotBlank() },
                                    type = "function",
                                    function = FunctionCallDelta(
                                        name = nameDelta,
                                        arguments = argumentsDelta
                                    )
                                )
                            )
                        )
                    )
                }
            }
            "reasoning" -> {
                val summary = item.arrayValue("summary") ?: return emptyList()
                summary.mapIndexedNotNull { contentIndex, child ->
                    val obj = child as? JsonObject ?: return@mapIndexedNotNull null
                    emitResponsesContentSnapshot(
                        outputIndex = index,
                        contentIndex = contentIndex,
                        contentType = obj.string("type") ?: "reasoning_text",
                        text = obj.string("text").orEmpty(),
                        contentStates = contentStates,
                        deduplicateAgainstState = deduplicateAgainstState
                    )
                }
            }
            else -> emptyList()
        }
    }

    private fun emitResponsesContentDelta(
        outputIndex: Int,
        contentIndex: Int,
        contentType: String?,
        delta: String,
        contentStates: MutableMap<ResponseContentKey, StringBuilder>
    ): LlmStreamEvent? {
        val kind = contentType.toResponseContentKind() ?: return null
        if (delta.isEmpty()) return null
        val state = contentStates.getOrPut(ResponseContentKey(outputIndex, contentIndex, kind)) { StringBuilder() }
        state.append(delta)
        return kind.toEvent(delta)
    }

    private fun emitResponsesContentSnapshot(
        outputIndex: Int,
        contentIndex: Int,
        contentType: String?,
        text: String,
        contentStates: MutableMap<ResponseContentKey, StringBuilder>,
        deduplicateAgainstState: Boolean
    ): LlmStreamEvent? {
        val kind = contentType.toResponseContentKind() ?: return null
        if (text.isEmpty()) return null
        val state = contentStates.getOrPut(ResponseContentKey(outputIndex, contentIndex, kind)) { StringBuilder() }
        val delta = if (!deduplicateAgainstState) {
            text
        } else {
            when {
                state.isEmpty() -> text
                text.startsWith(state.toString()) -> text.removePrefix(state.toString())
                state.toString().startsWith(text) -> ""
                else -> ""
            }
        }
        if (delta.isEmpty()) return null
        state.append(delta)
        return kind.toEvent(delta)
    }

    private fun String?.toResponseContentKind(): ResponseContentKind? {
        return when (this) {
            "output_text", "input_text", "text", "response.output_text.delta", "response.output_text.done" -> ResponseContentKind.TEXT
            "summary_text", "reasoning_text", "reasoning_summary_text", "response.reasoning_text.delta", "response.reasoning_text.done", "response.reasoning_summary_text.delta", "response.reasoning_summary_text.done" -> ResponseContentKind.REASONING
            else -> null
        }
    }

    private fun ResponseContentKind.toEvent(text: String): LlmStreamEvent {
        return when (this) {
            ResponseContentKind.TEXT -> LlmStreamEvent.TextDelta(text)
            ResponseContentKind.REASONING -> LlmStreamEvent.ReasoningDelta(text)
        }
    }

    private fun JsonObject.toUsageEvent(): LlmStreamEvent.UsageUpdated? {
        val promptTokens = intValue("input_tokens") ?: intValue("prompt_tokens") ?: 0
        val completionTokens = intValue("output_tokens") ?: intValue("completion_tokens") ?: 0
        val totalTokens = intValue("total_tokens") ?: (promptTokens + completionTokens)
        if (totalTokens <= 0) return null

        val cachedTokens = objectValue("input_tokens_details")?.intValue("cached_tokens")
            ?: intValue("prompt_cache_hit_tokens")
            ?: 0
        val reasoningTokens = objectValue("output_tokens_details")?.intValue("reasoning_tokens")
            ?: objectValue("completion_tokens_details")?.intValue("reasoning_tokens")
            ?: 0
        return LlmStreamEvent.UsageUpdated(
            Usage(
                promptTokens = promptTokens,
                completionTokens = completionTokens,
                promptCacheHitTokens = cachedTokens,
                totalTokens = totalTokens,
                completionTokensDetails = reasoningTokens.takeIf { it > 0 }?.let {
                    CompletionTokensDetails(reasoningTokens = it)
                }
            )
        )
    }

    private fun ChatCompletionChunk.toErrorEvent(): LlmStreamEvent.Error {
        // 兜底: provider 通过 error_msg 字段(而非 finish_reason)下发风控拒绝的场景
        val gatewayAudit = errorCode == AiUtils.ERROR_CODE_GATEWAY_AUDIT_BLOCK ||
            errorCodeName == AiUtils.ERROR_CODE_NAME_GATEWAY_AUDIT_BLOCKED
        val contentFilter = !gatewayAudit &&
            (AiUtils.isContentFilterRejection(errorMsg) || errorCodeName == "CONTENT_FILTERED")
        return LlmStreamEvent.Error(
            errorCode = when {
                contentFilter -> AiUtils.ERROR_CODE_CONTENT_FILTER
                gatewayAudit -> AiUtils.ERROR_CODE_GATEWAY_AUDIT_BLOCK
                else -> errorCode
            },
            errorCodeName = when {
                contentFilter -> "CONTENT_FILTERED"
                gatewayAudit -> AiUtils.ERROR_CODE_NAME_GATEWAY_AUDIT_BLOCKED
                else -> errorCodeName
            },
            errorMessage = when {
                contentFilter -> AiUtils.contentFilterErrorMessage()
                errorMsg.isNotBlank() -> errorMsg
                gatewayAudit -> AiUtils.gatewayAuditBlockMessage()
                else -> "Unknown error"
            }
        )
    }

    private fun JsonObject.string(name: String): String? =
        (get(name) as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.stringOrJson(name: String): String? =
        get(name)?.takeIf { it !is JsonNull }?.let { element ->
            if (element is JsonPrimitive) element.content else element.toString()
        }

    private fun JsonObject.intValue(name: String): Int? =
        (get(name) as? JsonPrimitive)?.intOrNull

    private fun JsonObject.responseToolCallId(): String? =
        string("call_id")
            ?: string("tool_call_id")
            ?: string("id")

    private fun JsonObject.objectValue(name: String): JsonObject? =
        get(name) as? JsonObject

    private fun JsonObject.arrayValue(name: String): JsonArray? =
        get(name) as? JsonArray

    private data class ResponseToolState(
        val index: Int,
        var callId: String = "",
        var name: String = "",
        val arguments: StringBuilder = StringBuilder()
    )

    private data class ResponseContentKey(
        val outputIndex: Int,
        val contentIndex: Int,
        val kind: ResponseContentKind
    )

    private enum class ResponseContentKind {
        TEXT,
        REASONING
    }

    /**
     * 将 OpenAI ChatCompletionRequest 转换为 Anthropic MessagesRequest。
     *
     * 这里保留独立转换函数，而不是把 Anthropic 分支塞进统一模型本身，
     * 目的是让统一事件层保持 provider-agnostic，协议差异集中在 adapter 内部。
     */
    private fun convertToAnthropicRequest(
        request: ChatCompletionRequest
    ): AnthropicMessagesRequest {
        val systemMessage = request.messages
            .filter { it.role == RoleType.SYSTEM.value }
            .mapNotNull { msg -> extractTextContent(msg.content).takeIf { it.isNotBlank() } }
            .joinToString("\n\n")
            .takeIf { it.isNotBlank() }

        val anthropicTools = request.tools?.map { toolDef ->
            AnthropicTool(
                name = toolDef.function.name,
                description = toolDef.function.description,
                inputSchema = toolDef.function.parameters ?: ToolParameters()
            )
        }?.takeIf { it.isNotEmpty() }

        val otherMessages = mergeAnthropicSameRoleMessages(
            request.messages
                .filter { it.role != RoleType.SYSTEM.value }
                .flatMap { msg -> convertAnthropicMessage(msg) }
        )

        return AnthropicMessagesRequest(
            model = request.model,
            maxTokens = request.maxTokens ?: 4096,
            system = systemMessage,
            messages = otherMessages,
            stream = request.stream,
            temperature = request.temperature,
            topP = request.topP,
            tools = anthropicTools
        )
    }

    /**
     * 将单条 OpenAI RequestMessage 转换为 Anthropic 消息列表。
     *
     * 特殊处理：
     * - assistant + tool_calls → assistant 消息，content 包含 text + tool_use block
     * - tool 角色 → user 消息，content 为 tool_result block
     */
    private fun convertAnthropicMessage(msg: RequestMessage): List<AnthropicMessage> {
        val result = mutableListOf<AnthropicMessage>()

        when (msg.role) {
            RoleType.ASSISTANT.value -> {
                if (!msg.toolCalls.isNullOrEmpty()) {
                    val blocks = mutableListOf<ContentBlock>()
                    val textContent = extractTextContent(msg.content)
                    if (textContent.isNotBlank()) {
                        blocks.add(ContentBlock(type = "text", text = textContent))
                    }
                    for (tc in msg.toolCalls) {
                        val inputMap = parseLooseJsonObject(tc.function.arguments)
                        blocks.add(
                            ContentBlock(
                                type = "tool_use",
                                id = tc.id,
                                name = tc.function.name,
                                input = inputMap
                            )
                        )
                    }
                    result.add(
                        AnthropicMessage(
                            role = RoleType.ASSISTANT.value,
                            content = blocks
                        )
                    )
                } else {
                    val converted = convertContent(msg.content)
                    val hasContent = when (converted) {
                        is String -> converted.isNotBlank()
                        is List<*> -> converted.isNotEmpty()
                        else -> true
                    }
                    if (hasContent) {
                        result.add(
                            AnthropicMessage(
                                role = RoleType.ASSISTANT.value,
                                content = converted
                            )
                        )
                    }
                }
            }

            RoleType.TOOL.value -> {
                val imageBlocks = extractAnthropicImageBlocks(msg.content)
                val toolResultBlock = ContentBlock(
                    type = "tool_result",
                    toolUseId = msg.toolCallId ?: "",
                    toolContent = extractTextContent(msg.content).takeIf { it.isNotBlank() }
                        ?: if (imageBlocks.isEmpty()) "Done" else null
                )
                result.add(
                    AnthropicMessage(
                        role = RoleType.USER.value,
                        content = buildList {
                            add(toolResultBlock)
                            addAll(imageBlocks)
                        }
                    )
                )
            }

            "tool_calls" -> Unit

            else -> {
                val converted = convertContent(msg.content)
                val hasContent = when (converted) {
                    is String -> converted.isNotBlank()
                    is List<*> -> converted.isNotEmpty()
                    else -> true
                }
                if (hasContent) {
                    result.add(
                        AnthropicMessage(
                            role = msg.role,
                            content = converted
                        )
                    )
                }
            }
        }

        return result
    }

    /**
     * 合并相邻同 role 的消息。
     *
     * Anthropic 要求 messages 严格 user/assistant 交替,且 assistant 消息里的每个
     * tool_use 必须在"紧随其后的一条 user 消息"内找到对应 tool_result。一轮并行
     * 多个工具调用会产生多条连续 tool 消息,不合并时服务端 400:
     * "tool_use ids were found without tool_result blocks immediately after"。
     */
    private fun mergeAnthropicSameRoleMessages(messages: List<AnthropicMessage>): List<AnthropicMessage> {
        val merged = mutableListOf<AnthropicMessage>()
        for (msg in messages) {
            val last = merged.lastOrNull()
            if (last == null || last.role != msg.role) {
                merged.add(msg)
                continue
            }
            val combined = anthropicContentToBlocks(last.content) + anthropicContentToBlocks(msg.content)
            // Anthropic 要求 user 消息中所有 tool_result block 必须位于其它文本/图片 block 之前
            val blocks = if (msg.role == RoleType.USER.value) {
                val (toolResults, others) = combined.partition { it.type == "tool_result" }
                toolResults + others
            } else {
                combined
            }
            if (blocks.isEmpty()) {
                merged.removeAt(merged.lastIndex)
            } else {
                merged[merged.lastIndex] = AnthropicMessage(
                    role = msg.role,
                    content = blocks
                )
            }
        }
        return merged
    }

    private fun anthropicContentToBlocks(content: Any): List<ContentBlock> {
        return when (content) {
            is String -> {
                if (content.isBlank()) emptyList()
                else listOf(ContentBlock(type = "text", text = content))
            }
            is List<*> -> content.filterIsInstance<ContentBlock>()
            else -> emptyList()
        }
    }

    /**
     * Anthropic 非流式响应 → 统一 ChatCompletionChunk。
     *
     * tool_use block 映射为 message.tool_calls(finish_reason = tool_calls),
     * 让 Agent Loop 的非流式路径与流式路径走同一套 tool_call 判定。
     */
    private fun AnthropicMessagesResponse.toChatCompletionChunk(): ChatCompletionChunk {
        val text = content
            .filter { it.type == "text" }
            .mapNotNull { it.text }
            .joinToString("")
        val toolCalls = content
            .filter { it.type == "tool_use" }
            .map { block ->
                ToolCall(
                    id = block.id.orEmpty(),
                    type = "function",
                    function = FunctionCall(
                        name = block.name.orEmpty(),
                        arguments = anthropicInputToArguments(block.input)
                    )
                )
            }
        return ChatCompletionChunk(
            id = id,
            model = model,
            choices = listOf(
                ChunkChoice(
                    index = 0,
                    message = Message(
                        role = role,
                        content = text.ifEmpty { null },
                        toolCalls = toolCalls.takeIf { it.isNotEmpty() }
                    ),
                    finishReason = AiUtils.mapAnthropicStopReason(stopReason)
                )
            ),
            usage = usage?.let {
                Usage(
                    promptTokens = it.inputTokens,
                    completionTokens = it.outputTokens,
                    totalTokens = it.inputTokens + it.outputTokens
                )
            }
        )
    }

    private fun anthropicInputToArguments(input: Any?): String {
        return when (input) {
            null -> "{}"
            is String -> input
            is JsonElement -> input.toString()
            else -> runCatching {
                AppJson.encodeToJsonElement(AnthropicAnySerializer, input).toString()
            }.getOrDefault("{}")
        }
    }

    private fun extractTextContent(content: ListOrStringContent?): String {
        return when (content) {
            is ListOrStringContent.StringContent -> content.content
            is ListOrStringContent.ListContent -> {
                content.items.filterIsInstance<ContentItem.TextContent>()
                    .joinToString("\n") { it.text }
            }
            null -> ""
        }
    }

    private fun convertContent(content: ListOrStringContent?): Any {
        return when (content) {
            is ListOrStringContent.StringContent -> content.content
            is ListOrStringContent.ListContent -> {
                val blocks = mutableListOf<ContentBlock>()
                for (item in content.items) {
                    when (item) {
                        is ContentItem.TextContent -> {
                            if (item.text.isNotBlank()) {
                                blocks.add(ContentBlock(type = "text", text = item.text))
                            }
                        }

                        is ContentItem.ImageContent -> {
                            blocks.add(imageContentToAnthropicBlock(item))
                        }
                    }
                }
                blocks
            }

            null -> ""
        }
    }

    private fun extractAnthropicImageBlocks(content: ListOrStringContent?): List<ContentBlock> {
        val listContent = content as? ListOrStringContent.ListContent ?: return emptyList()
        return listContent.items.filterIsInstance<ContentItem.ImageContent>()
            .map(::imageContentToAnthropicBlock)
    }

    private fun imageContentToAnthropicBlock(item: ContentItem.ImageContent): ContentBlock {
        val imageUrl = item.imageUrl.url
        val imageSource = if (imageUrl.startsWith("data:")) {
            val commaIndex = imageUrl.indexOf(',')
            if (commaIndex > 0) {
                val header = imageUrl.substring(5, commaIndex)
                val mediaType = header.removeSuffix(";base64")
                val base64Data = imageUrl.substring(commaIndex + 1)
                ImageSource(type = "base64", mediaType = mediaType, data = base64Data)
            } else {
                ImageSource(type = "url", url = imageUrl)
            }
        } else {
            ImageSource(type = "url", url = imageUrl)
        }
        return ContentBlock(type = "image", source = imageSource)
    }

    companion object {
        /**
         * LLM 流式响应 Channel 缓冲容量。
         *
         * 使用有限缓冲避免生产者过快时内存无限增长。
         * 64 个元素对 LLM 流式输出足够（消费者通常能即时处理 UI 更新）。
         */
        const val STREAM_BUFFER_CAPACITY = 64
    }
}

