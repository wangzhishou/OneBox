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

package com.shifenmiao.common.ai

import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.ai.AnthropicMessage
import com.shifenmiao.model.ai.AnthropicMessagesRequest
import com.shifenmiao.model.ai.AnthropicMessagesResponse
import com.shifenmiao.model.ai.AuthType
import com.shifenmiao.model.ai.ChatCompletionChunk
import com.shifenmiao.model.ai.ChatCompletionRequest
import com.shifenmiao.model.ai.ChunkChoice
import com.shifenmiao.model.ai.ContentBlock
import com.shifenmiao.model.ai.ContentItem
import com.shifenmiao.model.ai.ImageSource
import com.shifenmiao.model.ai.ImageUrl
import com.shifenmiao.model.ai.Message
import com.shifenmiao.model.ai.RequestMessage
import com.shifenmiao.model.ai.RoleType
import com.shifenmiao.model.ai.StreamOptions
import com.shifenmiao.model.ai.Usage
import com.shifenmiao.model.ai.openai.responses.ResponsesApiContentItem
import com.shifenmiao.model.ai.openai.responses.ResponsesApiInputItem
import com.shifenmiao.model.ai.openai.responses.ResponsesApiRequest
import com.shifenmiao.network.AiRequestUrlResolver
import com.shifenmiao.network.api.AnthropicCompatibleService
import com.shifenmiao.network.api.OpenAICompatibleService
import com.shifenmiao.network.api.OpenAIWithApiKeyService
import com.shifenmiao.network.api.OwnProxyAIService
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Response
import retrofit2.awaitResponse
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AIPromptClient internal constructor(
    private val openAICompatibleService: OpenAICompatibleService,
    private val ownProxyAIService: OwnProxyAIService,
    private val openAIWithApiKeyService: OpenAIWithApiKeyService,
    private val anthropicCompatibleService: AnthropicCompatibleService,
    private val resolveRequestUrl: (AiEngine) -> String,
) {
    @Inject
    constructor(
        openAICompatibleService: OpenAICompatibleService,
        ownProxyAIService: OwnProxyAIService,
        openAIWithApiKeyService: OpenAIWithApiKeyService,
        anthropicCompatibleService: AnthropicCompatibleService,
    ) : this(
        openAICompatibleService, ownProxyAIService, openAIWithApiKeyService, anthropicCompatibleService,
        AiRequestUrlResolver::resolveRequestUrl,
    )

    data class StreamSseEvent(
        val textDelta: String? = null,
        val reasoningDelta: String? = null,
        val usage: Usage? = null,
        val isTerminal: Boolean = false,
        val isStreamEnd: Boolean = false,
        val errorMessage: String? = null,
    )

    data class StreamConsumeResult(
        val content: String,
        val totalTokens: Int,
        val reachedTerminal: Boolean,
        val errorMessage: String? = null,
    )

    class StreamSseParser(private val protocol: AiRequestProtocol) {
        private var anthropicInputTokens = 0
        private var anthropicOutputTokens = 0

        fun consumeStream(
            reader: java.io.BufferedReader,
            onDelta: (String) -> Unit = {},
            onReasoningDelta: (String) -> Unit = {},
            onUsage: (Usage) -> Unit = {},
            checkActive: () -> Unit = {},
        ): StreamConsumeResult {
            val content = StringBuilder()
            val reasoning = StringBuilder()
            var totalTokens = 0
            var errorMessage: String? = null
            var reachedTerminal = false

            while (true) {
                checkActive()
                val line = reader.readLine() ?: break
                val event = parseLine(line) ?: continue
                event.usage?.takeIf { it.totalTokens > 0 }?.let {
                    onUsage(it)
                    totalTokens = it.totalTokens
                }
                if (event.errorMessage != null) {
                    errorMessage = event.errorMessage
                    break
                }
                if (!event.reasoningDelta.isNullOrEmpty()) {
                    reasoning.append(event.reasoningDelta)
                    onReasoningDelta(reasoning.toString())
                }
                if (!event.textDelta.isNullOrEmpty()) {
                    content.append(event.textDelta)
                    onDelta(content.toString())
                }
                if (event.isTerminal) {
                    reachedTerminal = true
                }
                if (event.isStreamEnd) {
                    reachedTerminal = true
                    break
                }
            }

            return StreamConsumeResult(
                content = content.toString(),
                totalTokens = totalTokens,
                reachedTerminal = reachedTerminal,
                errorMessage = errorMessage,
            )
        }

        fun parseLine(line: String): StreamSseEvent? {
            val trimmed = line.trim().trimStart('\uFEFF')
            if (!trimmed.startsWith("data:", ignoreCase = true)) return null
            val payload = trimmed.substring("data:".length).trim()
            if (payload.isEmpty()) return null
            if (payload.equals("[DONE]", ignoreCase = true)) {
                return StreamSseEvent(isTerminal = true, isStreamEnd = true)
            }
            val json = runCatching { AppJson.parseToJsonElement(payload) as? JsonObject }
                .getOrNull() ?: return null

            val error = json["error"]
            if (error != null && error != JsonNull) {
                val message = (error as? JsonObject)?.string("message") ?: error.toString()
                return StreamSseEvent(errorMessage = message, isTerminal = true, isStreamEnd = true)
            }

            // Some app proxies return the normalized OpenAI SSE envelope even for native protocols.
            if ("choices" in json || "error_code" in json || "error_msg" in json ||
                protocol == AiRequestProtocol.OPENAI_COMPATIBLE || protocol == AiRequestProtocol.OWN_PROXY
            ) {
                val chunk = runCatching { AppJson.decodeFromJsonElement<ChatCompletionChunk>(json) }
                    .getOrNull() ?: return null
                if (chunk.errorCode != 0 || chunk.errorMsg.isNotBlank()) {
                    return StreamSseEvent(
                        errorMessage = chunk.errorMsg.ifBlank { "API error code: ${chunk.errorCode}" },
                        isTerminal = true,
                        isStreamEnd = true,
                    )
                }
                val choice = chunk.choices.firstOrNull()
                val usage = chunk.usage?.takeIf { it.totalTokens > 0 }
                val hasFinishReason = !choice?.finishReason.isNullOrBlank()
                val isTerminal = chunk.isEnd || hasFinishReason
                val reasoningDelta = choice?.delta?.reasoningContent?.takeIf { it.isNotEmpty() }
                    ?: choice?.message?.reasoningContent?.takeIf { choice.delta == null && it.isNotEmpty() }
                val textDelta = choice?.delta?.content?.takeIf { it.isNotEmpty() }
                    ?: choice?.message?.content?.takeIf { choice.delta == null && it.isNotEmpty() }
                return StreamSseEvent(
                    textDelta = textDelta,
                    reasoningDelta = reasoningDelta,
                    usage = usage,
                    isTerminal = isTerminal,
                    isStreamEnd = chunk.isEnd && !hasFinishReason,
                )
            }

            return when (protocol) {
                AiRequestProtocol.ANTHROPIC_COMPATIBLE -> parseAnthropicSse(json)
                AiRequestProtocol.RESPONSES_COMPATIBLE -> parseResponsesSse(json)
                else -> null
            }
        }

        private fun parseAnthropicSse(json: JsonObject): StreamSseEvent? {
            return when (json.string("type")) {
                "message_start" -> {
                    val usage = ((json["message"] as? JsonObject)?.get("usage") as? JsonObject)
                    if (usage != null) {
                        anthropicInputTokens = usage.int("input_tokens")
                    }
                    null
                }

                "content_block_delta" -> {
                    val delta = json["delta"] as? JsonObject ?: return null
                    when (delta.string("type")) {
                        "text_delta" -> delta.string("text")
                            ?.takeIf { it.isNotEmpty() }
                            ?.let { StreamSseEvent(textDelta = it) }

                        "thinking_delta" -> delta.string("thinking")
                            ?.takeIf { it.isNotEmpty() }
                            ?.let { StreamSseEvent(reasoningDelta = it) }

                        else -> null
                    }
                }

                "message_delta" -> {
                    val usageObj = json["usage"] as? JsonObject
                    if (usageObj != null) {
                        anthropicOutputTokens = usageObj.int("output_tokens")
                    }
                    val total = anthropicInputTokens + anthropicOutputTokens
                    val usage = if (total > 0) {
                        Usage(
                            promptTokens = anthropicInputTokens,
                            completionTokens = anthropicOutputTokens,
                            totalTokens = total,
                        )
                    } else {
                        null
                    }
                    val stopReason = (json["delta"] as? JsonObject)?.string("stop_reason")
                    StreamSseEvent(usage = usage, isTerminal = !stopReason.isNullOrBlank())
                }

                "message_stop" -> {
                    val total = anthropicInputTokens + anthropicOutputTokens
                    val usage = if (total > 0) {
                        Usage(
                            promptTokens = anthropicInputTokens,
                            completionTokens = anthropicOutputTokens,
                            totalTokens = total,
                        )
                    } else {
                        null
                    }
                    StreamSseEvent(usage = usage, isTerminal = true, isStreamEnd = true)
                }

                else -> null
            }
        }

        private fun parseResponsesSse(json: JsonObject): StreamSseEvent? {
            return when (json.string("type")) {
                "response.output_text.delta" -> json.string("delta")
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { StreamSseEvent(textDelta = it) }

                "response.reasoning_text.delta",
                "response.reasoning_summary_text.delta" -> json.string("delta")
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { StreamSseEvent(reasoningDelta = it) }

                "response.completed" -> {
                    val responseObj = json["response"] as? JsonObject ?: json
                    val usageObj = responseObj["usage"] as? JsonObject
                    val usage = usageObj?.let {
                        val inputTokens = it.int("input_tokens")
                        val outputTokens = it.int("output_tokens")
                        val totalTokens = (it["total_tokens"] as? JsonPrimitive)?.intOrNull
                            ?: (inputTokens + outputTokens)
                        if (totalTokens > 0) {
                            Usage(
                                promptTokens = inputTokens,
                                completionTokens = outputTokens,
                                totalTokens = totalTokens,
                            )
                        } else {
                            null
                        }
                    }
                    StreamSseEvent(usage = usage, isTerminal = true, isStreamEnd = true)
                }

                "response.failed",
                "response.incomplete" -> {
                    val responseObj = json["response"] as? JsonObject ?: json
                    val errorMsg = (responseObj["error"] as? JsonObject)?.string("message")
                        ?: responseObj["incomplete_details"]?.toString()
                        ?: "Response ${json.string("type")}"
                    StreamSseEvent(errorMessage = errorMsg, isTerminal = true, isStreamEnd = true)
                }

                else -> null
            }
        }
    }

    fun createStreamingCall(
        engine: AiEngine,
        input: String,
        systemPrompt: String,
        includeUsage: Boolean = false,
    ): Call<ResponseBody> = createCall(
        engine = engine,
        input = input,
        systemPrompt = systemPrompt,
        streaming = true,
        includeUsage = includeUsage,
    )

    suspend fun execute(
        engine: AiEngine,
        input: String,
        systemPrompt: String,
        imageUrls: List<String> = emptyList(),
    ): Response<ResponseBody> {
        return createCall(
            engine = engine,
            input = input,
            systemPrompt = systemPrompt,
            imageUrls = imageUrls,
            streaming = false,
            includeUsage = false,
        ).awaitResponse()
    }

    private fun createCall(
        engine: AiEngine,
        input: String,
        systemPrompt: String,
        imageUrls: List<String> = emptyList(),
        streaming: Boolean,
        includeUsage: Boolean,
    ): Call<ResponseBody> {
        val url = resolveRequestUrl(engine)
        val direct = AiRequestUrlResolver.shouldUseDirectRequest(engine)
        return when (engine.requestProtocol) {
            AiRequestProtocol.ANTHROPIC_COMPATIBLE -> {
                val userContent: Any = if (imageUrls.isEmpty()) {
                    input
                } else {
                    buildList {
                        if (input.isNotBlank()) add(ContentBlock(type = "text", text = input))
                        imageUrls.forEach { add(imageUrlToAnthropicBlock(it)) }
                    }
                }
                val request = AnthropicMessagesRequest(
                    model = engine.model.name,
                    system = systemPrompt.takeIf { it.isNotBlank() },
                    messages = listOf(AnthropicMessage(RoleType.USER.value, userContent)),
                    stream = streaming,
                )
                if (direct) {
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
                            request = request,
                            authorization = authorization,
                        )
                    } else {
                        anthropicCompatibleService.messagesNoStreaming(
                            url = url,
                            apiKey = apiKey,
                            request = request,
                            authorization = authorization,
                        )
                    }
                } else {
                    if (streaming) {
                        ownProxyAIService.messagesWithStreaming(url = url, request = request)
                    } else {
                        ownProxyAIService.messagesNoStreaming(url = url, request = request)
                    }
                }
            }
            AiRequestProtocol.RESPONSES_COMPATIBLE -> {
                val userParts = buildList {
                    if (imageUrls.isEmpty() || input.isNotBlank()) {
                        add(ResponsesApiContentItem.InputText(text = input))
                    }
                    imageUrls.forEach { add(ResponsesApiContentItem.InputImage(imageUrl = it)) }
                }
                val request = ResponsesApiRequest(
                    model = engine.model.name,
                    input = buildList {
                        if (systemPrompt.isNotBlank()) {
                            add(
                                ResponsesApiInputItem.Message(
                                    role = RoleType.SYSTEM.value,
                                    content = listOf(ResponsesApiContentItem.InputText(text = systemPrompt)),
                                )
                            )
                        }
                        add(ResponsesApiInputItem.Message(role = RoleType.USER.value, content = userParts))
                    },
                    stream = streaming,
                )
                when {
                    !direct -> if (streaming) {
                        ownProxyAIService.responsesWithStreaming(url = url, request = request)
                    } else {
                        ownProxyAIService.responsesNoStreaming(url = url, request = request)
                    }
                    engine.authType == AuthType.API_KEY -> {
                        val apiKey = AiRequestUrlResolver.resolveApiKey(engine).orEmpty()
                        if (streaming) {
                            openAIWithApiKeyService.responsesWithStreaming(
                                url = url, apiKey = apiKey, responsesApiRequest = request,
                            )
                        } else {
                            openAIWithApiKeyService.responsesNoStreaming(
                                url = url, apiKey = apiKey, responsesApiRequest = request,
                            )
                        }
                    }
                    else -> {
                        val authorization = AiRequestUrlResolver.resolveAuthorizationHeader(engine)
                        if (streaming) {
                            openAICompatibleService.responsesWithStreaming(
                                url = url, authorization = authorization, responsesApiRequest = request,
                            )
                        } else {
                            openAICompatibleService.responsesNoStreaming(
                                url = url, authorization = authorization, responsesApiRequest = request,
                            )
                        }
                    }
                }
            }
            AiRequestProtocol.OPENAI_COMPATIBLE, AiRequestProtocol.OWN_PROXY -> {
                val userMessage = if (imageUrls.isEmpty()) {
                    RequestMessage.createTextMessage(role = RoleType.USER.value, text = input)
                } else {
                    RequestMessage.createMultiContentMessage(
                        role = RoleType.USER.value,
                        contentItems = listOf(ContentItem.TextContent(text = input)) +
                            imageUrls.map { ContentItem.ImageContent(imageUrl = ImageUrl(url = it)) },
                    )
                }
                val chatMessages = buildList {
                    if (systemPrompt.isNotBlank()) {
                        add(RequestMessage.createTextMessage(role = RoleType.SYSTEM.value, text = systemPrompt))
                    }
                    add(userMessage)
                }
                val request = ChatCompletionRequest(
                    model = engine.model.name,
                    messages = chatMessages,
                    stream = streaming,
                    streamOptions = if (streaming && includeUsage) StreamOptions(includeUsage = true) else null,
                )
                when {
                    !direct -> if (streaming) {
                        ownProxyAIService.chatWithStreaming(url = url, chatCompletionRequest = request)
                    } else {
                        ownProxyAIService.chatNoStreaming(url = url, chatCompletionRequest = request)
                    }
                    engine.authType == AuthType.API_KEY -> {
                        val apiKey = AiRequestUrlResolver.resolveApiKey(engine).orEmpty()
                        if (streaming) {
                            openAIWithApiKeyService.chatWithStreaming(
                                url = url, apiKey = apiKey, chatCompletionRequest = request,
                            )
                        } else {
                            openAIWithApiKeyService.chatNoStreaming(
                                url = url, apiKey = apiKey, chatCompletionRequest = request,
                            )
                        }
                    }
                    else -> {
                        val authorization = AiRequestUrlResolver.resolveAuthorizationHeader(engine)
                        if (streaming) {
                            openAICompatibleService.chatWithStreaming(
                                url = url, authorization = authorization, chatCompletionRequest = request,
                            )
                        } else {
                            openAICompatibleService.chatNoStreaming(
                                url = url, authorization = authorization, chatCompletionRequest = request,
                            )
                        }
                    }
                }
            }
            AiRequestProtocol.JEV, AiRequestProtocol.PIKAFISH, AiRequestProtocol.LOCAL_ON_DEVICE ->
                error("Unsupported prompt protocol: ${engine.requestProtocol}")
        }
    }

    private fun imageUrlToAnthropicBlock(imageUrl: String): ContentBlock {
        val imageSource = if (imageUrl.startsWith("data:")) {
            val commaIndex = imageUrl.indexOf(',')
            if (commaIndex > 0) {
                val mediaType = imageUrl.substring(5, commaIndex).removeSuffix(";base64")
                ImageSource(
                    type = "base64",
                    mediaType = mediaType,
                    data = imageUrl.substring(commaIndex + 1),
                )
            } else {
                ImageSource(type = "url", url = imageUrl)
            }
        } else {
            ImageSource(type = "url", url = imageUrl)
        }
        return ContentBlock(type = "image", source = imageSource)
    }

    fun decodeResponse(body: String, protocol: AiRequestProtocol): ChatCompletionChunk {
        val json = AppJson.parseToJsonElement(body).jsonObject
        val error = json["error"]
        if (error != null && error != JsonNull) {
            return ChatCompletionChunk(errorCode = 1, errorMsg = (error as? JsonObject)?.string("message") ?: error.toString())
        }
        // Some app proxies return the normalized chat envelope for native protocols.
        if ("choices" in json || "error_code" in json || "error_msg" in json ||
            protocol == AiRequestProtocol.OPENAI_COMPATIBLE || protocol == AiRequestProtocol.OWN_PROXY
        ) {
            return AppJson.decodeFromJsonElement(json)
        }
        return when (protocol) {
            AiRequestProtocol.ANTHROPIC_COMPATIBLE -> {
                val response = AppJson.decodeFromJsonElement<AnthropicMessagesResponse>(json)
                val text = response.content.filter { it.type == "text" }.mapNotNull { it.text }.joinToString("")
                normalizedChunk(text, response.usage?.let {
                    Usage(promptTokens = it.inputTokens, completionTokens = it.outputTokens, totalTokens = it.inputTokens + it.outputTokens)
                })
            }
            AiRequestProtocol.RESPONSES_COMPATIBLE -> {
                val status = json.string("status")
                if (status != null && status != "completed") {
                    return ChatCompletionChunk(errorCode = 1, errorMsg = "Response $status: ${json["incomplete_details"] ?: ""}")
                }
                val output = json["output"] as? JsonArray ?: throw SerializationException("Missing response output")
                val text = output.filterIsInstance<JsonObject>().filter { it.string("type") == "message" }
                    .flatMap { (it["content"] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty() }
                    .filter { it.string("type") == "output_text" }.mapNotNull { it.string("text") }.joinToString("")
                val usage = (json["usage"] as? JsonObject)?.let {
                    val inputTokens = it.int("input_tokens")
                    val outputTokens = it.int("output_tokens")
                    Usage(promptTokens = inputTokens, completionTokens = outputTokens,
                        totalTokens = (it["total_tokens"] as? JsonPrimitive)?.intOrNull ?: inputTokens + outputTokens)
                }
                normalizedChunk(text, usage)
            }
            else -> error("Unsupported prompt protocol: $protocol")
        }
    }

    private fun normalizedChunk(text: String, usage: Usage?): ChatCompletionChunk =
        if (text.isBlank()) ChatCompletionChunk(errorCode = 1, errorMsg = "Empty response content")
        else ChatCompletionChunk(choices = listOf(ChunkChoice(message = Message(role = RoleType.ASSISTANT.value, content = text))), usage = usage)
}

private fun JsonObject.string(key: String): String? =
    (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonObject.int(key: String): Int = (get(key) as? JsonPrimitive)?.intOrNull ?: 0
