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

package com.wanbaohe.visual.automation.ai

import android.content.Context
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.ChatCompletionChunk
import com.shifenmiao.model.ai.ChatCompletionRequest
import com.shifenmiao.model.ai.ContentItem
import com.shifenmiao.model.ai.ImageUrl
import com.shifenmiao.model.ai.RequestMessage
import com.shifenmiao.model.ai.RoleType
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.automation.AIAction
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.user.event.VerifyContactEvent
import com.shifenmiao.network.AiRequestUrlResolver
import com.shifenmiao.network.api.OpenAICompatibleService
import com.shifenmiao.network.api.OwnProxyAIService
import com.shifenmiao.storage.TokenStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.logger.makeLog
import com.wanbaohe.network.HttpErrorBodyParser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 视觉自动化 AI 客户端。
 *
 * 完整对齐项目 AI 门控与协程规范：
 * - 通过 [AIPromptExecutor.effectiveEngine] 自动把端侧模型回退到云端多模态引擎；
 * - 网络请求在 [DispatchersHolder.ioDispatcher] 异步执行且支持协程取消立即中止 HTTP 请求；
 * - 代理路由遵循「登录 → 联系方式核验 → 积分预检 → 成功后扣减 + 402/403 网关兜底」闭环，
 *   直连（BYOK）路由免登录免积分放行；
 * - 支持携带 Set-of-Mark 元素表与当前页面上下文（路由 / 浏览器 URL）。
 */
@Singleton
class VisualAIClient @Inject constructor(
    @ApplicationContext private val context: Context,
    private val aiPromptExecutor: AIPromptExecutor,
    private val openAICompatibleService: OpenAICompatibleService,
    private val ownProxyAIService: OwnProxyAIService,
    private val dispatchersHolder: DispatchersHolder,
) {

    companion object {
        private const val SYSTEM_PROMPT_RAW_RES =
            com.wanbaohe.visual.automation.R.raw.visual_automation_system_prompt
        private const val MULTIMODAL_FALLBACK_IMAGE_TOKENS = 800
        private const val BILLING_SOURCE = "visual_automation"
    }

    private val systemPrompt: String by lazy {
        context.resources.openRawResource(SYSTEM_PROMPT_RAW_RES)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
            .trim()
    }

    /**
     * 发送截图、可选 Set-of-Mark 元素目录与任务描述给多模态 AI，获取下一步操作。
     */
    suspend fun requestAction(
        imageDataUri: String,
        taskDescription: String,
        history: List<String> = emptyList(),
        elementsSummary: String = "",
        pageContextSummary: String = "",
    ): AIAction {
        val engine = resolveVisionEngine()
            ?: return AIAction.Error(context.getString(CoreR.string.ai_chat_engine_unavailable_toast))

        val promptText = buildPromptText(
            taskDescription = taskDescription,
            history = history,
            elementsSummary = elementsSummary,
            pageContextSummary = pageContextSummary,
            hasImage = true,
        )

        checkProxyGate(engine, promptText)?.let { blocked ->
            return AIAction.Error(blocked)
        }

        val contentItems = listOf(
            ContentItem.TextContent(text = promptText),
            ContentItem.ImageContent(imageUrl = ImageUrl(url = imageDataUri)),
        )
        val messages = listOf(
            RequestMessage.createTextMessage(role = RoleType.SYSTEM.value, text = systemPrompt),
            RequestMessage.createMultiContentMessage(role = RoleType.USER.value, contentItems = contentItems),
        )
        return executeDecisionRequest(
            engine = engine,
            messages = messages,
            promptText = promptText,
            hasImage = true,
        )
    }

    /**
     * 纯文本兜底模式（模型不支持图片时）。
     */
    suspend fun requestActionTextOnly(
        taskDescription: String,
        history: List<String> = emptyList(),
        elementsSummary: String = "",
        pageContextSummary: String = "",
    ): AIAction {
        val engine = resolveVisionEngine()
            ?: return AIAction.Error(context.getString(CoreR.string.ai_chat_engine_unavailable_toast))

        val promptText = buildPromptText(
            taskDescription = taskDescription,
            history = history,
            elementsSummary = elementsSummary,
            pageContextSummary = pageContextSummary,
            hasImage = false,
        )

        checkProxyGate(engine, promptText)?.let { blocked ->
            return AIAction.Error(blocked)
        }

        val messages = listOf(
            RequestMessage.createTextMessage(role = RoleType.SYSTEM.value, text = systemPrompt),
            RequestMessage.createTextMessage(role = RoleType.USER.value, text = promptText),
        )
        return executeDecisionRequest(
            engine = engine,
            messages = messages,
            promptText = promptText,
            hasImage = false,
        )
    }

    // ── 内部实现 ────────────────────────────────────────────────────────────

    private fun resolveVisionEngine(): AiEngine? =
        aiPromptExecutor.effectiveEngine()?.takeIf { it.name.isNotBlank() }

    private fun buildPromptText(
        taskDescription: String,
        history: List<String>,
        elementsSummary: String,
        pageContextSummary: String,
        hasImage: Boolean,
    ): String = buildString {
        appendLine("Task goal: $taskDescription")
        if (pageContextSummary.isNotBlank()) {
            appendLine("\nCurrent screen context:")
            appendLine(pageContextSummary)
        }
        if (elementsSummary.isNotBlank()) {
            appendLine("\nInteractive elements (Set-of-Mark IDs shown on screenshot):")
            appendLine(elementsSummary)
        }
        if (history.isNotEmpty()) {
            appendLine("\nAction history:")
            history.forEachIndexed { index, action ->
                appendLine("${index + 1}. $action")
            }
        }
        if (hasImage) {
            appendLine("\nAnalyze the screenshot and element list, then return the single next JSON action.")
        } else {
            appendLine("\nReturn the single next JSON action.")
        }
    }

    private fun checkProxyGate(engine: AiEngine, promptText: String): String? {
        if (!AiRequestUrlResolver.shouldUseProxyRequest(engine)) return null
        if (!TokenStorage.isLogin()) {
            return context.getString(CoreR.string.login_first)
        }
        if (!TokenStorage.isVerified()) {
            AppEventBus.emit(VerifyContactEvent(source = BILLING_SOURCE))
            return context.getString(CoreR.string.verify_contact_ai_desc)
        }
        if (!BaseUtils.canConsumePoints(promptText)) {
            AppEventBus.emit(
                MainClickEvent(from = MainClickEventFrom.AI_START_CHAT, type = MainShowType.BUY_COFFEE)
            )
            return context.getString(CoreR.string.no_points)
        }
        return null
    }

    private suspend fun executeDecisionRequest(
        engine: AiEngine,
        messages: List<RequestMessage>,
        promptText: String,
        hasImage: Boolean,
    ): AIAction = withContext(dispatchersHolder.ioDispatcher) {
        currentCoroutineContext().ensureActive()
        val request = ChatCompletionRequest(
            model = engine.model.name,
            messages = messages,
            stream = false,
        )

        val isProxyRoute = AiRequestUrlResolver.shouldUseProxyRequest(engine)
        val url = AiRequestUrlResolver.resolveRequestUrl(engine)
        val call: Call<ResponseBody> = if (AiRequestUrlResolver.shouldUseDirectRequest(engine)) {
            val authorization = AiRequestUrlResolver.resolveAuthorizationHeader(engine)
            openAICompatibleService.chatNoStreaming(
                url = url,
                authorization = authorization,
                chatCompletionRequest = request,
            )
        } else {
            ownProxyAIService.chatNoStreaming(
                url = url,
                chatCompletionRequest = request,
            )
        }

        try {
            val response = call.awaitCancellable()
            if (!response.isSuccessful) {
                val parsed = HttpErrorBodyParser.parse(response)
                makeLog { "VisualAIClient: HTTP ${parsed.statusCode} code=${parsed.code} msg=${parsed.message}" }
                if (parsed.isContactVerificationRequired) {
                    AppEventBus.emit(VerifyContactEvent(source = BILLING_SOURCE))
                } else if (parsed.isPointsInsufficient) {
                    AppEventBus.emit(
                        MainClickEvent(from = MainClickEventFrom.AI_START_CHAT, type = MainShowType.BUY_COFFEE)
                    )
                }
                return@withContext AIAction.Error(parsed.message)
            }

            val body = response.body()?.string()
            if (body.isNullOrBlank()) {
                return@withContext AIAction.Error("Empty response body")
            }

            val chunk = try {
                AppJson.decodeFromString<ChatCompletionChunk>(body)
            } catch (e: Exception) {
                makeLog { "VisualAIClient: JSON parse failed: ${e.message}" }
                return@withContext AIAction.Error("Failed to parse response: ${e.message}")
            }

            if (chunk.errorCode != 0 || chunk.errorMsg.isNotBlank()) {
                return@withContext AIAction.Error(
                    chunk.errorMsg.ifBlank { "API error code: ${chunk.errorCode}" }
                )
            }

            val content = chunk.choices.firstOrNull()?.message?.content.orEmpty()
            val action = AIAction.parse(content)

            if (isProxyRoute && action !is AIAction.Error) {
                chargeProxyPoints(
                    engine = engine,
                    totalTokens = chunk.usage?.totalTokens ?: 0,
                    promptText = promptText,
                    outputText = content,
                    hasImage = hasImage,
                )
            }
            action
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            currentCoroutineContext().ensureActive()
            makeLog { "VisualAIClient: Request failed: ${t.message}" }
            AIAction.Error("Request failed: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    private fun chargeProxyPoints(
        engine: AiEngine,
        totalTokens: Int,
        promptText: String,
        outputText: String,
        hasImage: Boolean,
    ) {
        val tokens = totalTokens.takeIf { it > 0 } ?: (
            StringUtils.calculateTokens(promptText) +
                StringUtils.calculateTokens(outputText) +
                if (hasImage) MULTIMODAL_FALLBACK_IMAGE_TOKENS else 0
            )
        if (tokens <= 0) return
        runCatching {
            BaseUtils.consumePoints(
                degree = BaseUtils.tokenToPoints(tokens, engine.model.basePoints),
                desc = "UI automation (${engine.model.name})",
                source = engine.model.name,
            )
        }
    }

    private suspend fun <T> Call<T>.awaitCancellable(): Response<T> =
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation {
                runCatching { cancel() }
            }
            enqueue(object : Callback<T> {
                override fun onResponse(call: Call<T>, response: Response<T>) {
                    if (cont.isActive) cont.resume(response)
                }

                override fun onFailure(call: Call<T>, t: Throwable) {
                    if (cont.isActive) cont.resumeWithException(t)
                }
            })
        }
}
