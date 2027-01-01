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

package com.wanbaohe.ai.request

import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiProvider
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.network.AiRequestUrlResolver

/**
 * 直连 Chat Completions 时的互斥厂商标识。
 * 通过唯一枚举值表达解析结果，杜绝多个厂商规则同时命中并下发冲突字段（如同时发出 enable_thinking 与 reasoning_effort）。
 */
internal enum class DirectChatProvider {
    OPENAI,
    OPENROUTER,
    DEEPSEEK,
    QWEN,
    KIMI,
    BAIDU,
    DOUBAO,
    GEMINI,
    ZHIPU,
    OTHER,
}

/**
 * 集中维护各云端厂商在直连 / 代理模式下的协议能力判断，
 * 供请求组装、上下文预算与聊天输入区开关可见性共用同一份真源。
 */
internal object AiProviderCapabilities {

    private val CHAT_REASONING_CONTENT_PROVIDERS = setOf(
        AiProvider.DeepSeek.value,
        AiProvider.Kimi.value,
        AiProvider.DouBao.value,
        AiProvider.QWen.value,
        AiProvider.ZhiPu.value,
        AiProvider.MinMax.value,
        AiProvider.Mimo.value,
        AiProvider.OpenRouter.value,
    )

    /**
     * 解析唯一的直连 Chat Completions 协议厂商。
     * 优先级：显式 requestUrl 域名（真实请求目标） > model.provider > engine.name。
     */
    fun resolveDirectChatProvider(engine: AiEngine): DirectChatProvider {
        resolveByRequestUrl(engine.requestUrl)?.let { return it }
        val declaredProvider = engine.model.provider.takeUnless { it == AiProvider.Default }
            ?: AiProvider.fromValue(engine.name)
        return when (declaredProvider) {
            AiProvider.OpenAi -> DirectChatProvider.OPENAI
            AiProvider.OpenRouter -> DirectChatProvider.OPENROUTER
            AiProvider.DeepSeek -> DirectChatProvider.DEEPSEEK
            AiProvider.QWen -> DirectChatProvider.QWEN
            AiProvider.Kimi -> DirectChatProvider.KIMI
            AiProvider.Baidu -> DirectChatProvider.BAIDU
            AiProvider.DouBao -> DirectChatProvider.DOUBAO
            AiProvider.Gemini -> DirectChatProvider.GEMINI
            AiProvider.ZhiPu -> DirectChatProvider.ZHIPU
            else -> DirectChatProvider.OTHER
        }
    }

    private fun resolveByRequestUrl(requestUrl: String): DirectChatProvider? {
        val url = requestUrl.trim().lowercase()
        if (url.isBlank()) return null
        return when {
            url.contains("openrouter.ai") -> DirectChatProvider.OPENROUTER
            url.contains("api.openai.com") -> DirectChatProvider.OPENAI
            url.contains("deepseek.com") -> DirectChatProvider.DEEPSEEK
            url.contains("dashscope") -> DirectChatProvider.QWEN
            url.contains("moonshot") -> DirectChatProvider.KIMI
            url.contains("qianfan.baidubce.com") -> DirectChatProvider.BAIDU
            url.contains("volces.com") -> DirectChatProvider.DOUBAO
            url.contains("generativelanguage.googleapis.com") -> DirectChatProvider.GEMINI
            url.contains("bigmodel.cn") || url.contains("api.z.ai") -> DirectChatProvider.ZHIPU
            else -> null
        }
    }

    fun isDeepSeek(engine: AiEngine): Boolean =
        resolveDirectChatProvider(engine) == DirectChatProvider.DEEPSEEK

    fun isKimi(engine: AiEngine): Boolean =
        resolveDirectChatProvider(engine) == DirectChatProvider.KIMI

    /**
     * 当前引擎是否在 Chat Completions 工具调用续轮中支持/需要透传 assistant.reasoning_content。
     * Responses / Anthropic / 本地模型均不发送该字段。
     */
    fun supportsChatReasoningContent(engine: AiEngine): Boolean {
        if (engine.requestProtocol != AiRequestProtocol.OPENAI_COMPATIBLE &&
            engine.requestProtocol != AiRequestProtocol.OWN_PROXY
        ) {
            return false
        }
        if (AiRequestUrlResolver.shouldUseProxyRequest(engine)) return true
        return when (resolveDirectChatProvider(engine)) {
            DirectChatProvider.DEEPSEEK,
            DirectChatProvider.KIMI,
            DirectChatProvider.QWEN,
            DirectChatProvider.DOUBAO,
            DirectChatProvider.ZHIPU,
            DirectChatProvider.OPENROUTER -> true
            DirectChatProvider.OPENAI,
            DirectChatProvider.GEMINI,
            DirectChatProvider.BAIDU -> false
            DirectChatProvider.OTHER -> {
                val providerName = engine.name.trim().lowercase()
                providerName in CHAT_REASONING_CONTENT_PROVIDERS ||
                    engine.model.provider.value in CHAT_REASONING_CONTENT_PROVIDERS
            }
        }
    }

    /**
     * DeepSeek Thinking Mode 携带 tools 时要求所有历史 assistant 消息均回传 reasoning_content。
     */
    fun requiresHistoryAssistantReasoningOnTools(engine: AiEngine): Boolean {
        if (engine.requestProtocol != AiRequestProtocol.OPENAI_COMPATIBLE &&
            engine.requestProtocol != AiRequestProtocol.OWN_PROXY
        ) {
            return false
        }
        return isDeepSeek(engine)
    }

    /**
     * 当前引擎的协议/厂商是否支持原生联网搜索参数（不含 Agent 工具箱里的 search_web 工具）。
     */
    fun supportsNativeWebSearch(engine: AiEngine): Boolean {
        return when (engine.requestProtocol) {
            AiRequestProtocol.RESPONSES_COMPATIBLE -> true
            AiRequestProtocol.OWN_PROXY -> true
            AiRequestProtocol.OPENAI_COMPATIBLE -> {
                AiRequestUrlResolver.shouldUseProxyRequest(engine) ||
                    when (resolveDirectChatProvider(engine)) {
                        DirectChatProvider.QWEN,
                        DirectChatProvider.BAIDU -> true
                        else -> false
                    }
            }
            AiRequestProtocol.ANTHROPIC_COMPATIBLE,
            AiRequestProtocol.LOCAL_ON_DEVICE,
            AiRequestProtocol.JEV,
            AiRequestProtocol.PIKAFISH -> false
        }
    }

    /**
     * 综合模型配置（canNetwork）与协议能力，决定 UI 开关可见性与请求侧是否下发原生联网参数。
     */
    fun canUseNativeWebSearch(engine: AiEngine): Boolean {
        return engine.model.canNetwork && supportsNativeWebSearch(engine)
    }
}
