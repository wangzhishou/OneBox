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

import com.shifenmiao.model.ai.unified.LlmMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * 端侧本地 LLM 推理抽象。
 *
 * 仅 OnDeviceLlmService 及其会话管理实现依赖该接口，业务侧不接触具体 native 运行时。
 * 海外渠道绑定 LiteRtLmRuntime，国内渠道绑定无 native 依赖的降级实现。
 *
 * 实现约束（必读）：
 * - prepare / generate / cancel / releaseAll 必须在内部串行化（推荐用单线程 dispatcher
 *   + Mutex 包外层调用），避免同一 native 上下文被并发访问导致崩溃或 OOM。
 * - 同一时间只能持有一个 loaded modelId；切换模型前调用 releaseAll。
 * - native 推理循环未必响应协程取消，cancel() 必须显式打断 native 线程。
 */
interface LocalLlmRuntime {

    /** 当前已加载在内存中的 modelId，作为会话管理的单一真值来源。 */
    val loadedModelId: StateFlow<String?>

    /**
     * 当前内存中的引擎是否已满足目标模型及能力配置（例如 supportsAudio 启用状态）。
     * 默认仅比较 modelId，真实运行时须覆盖校验音频/视觉等影响 EngineConfig 的能力。
     */
    fun isPreparedFor(model: LocalLlmModelSpec): Boolean = loadedModelId.value == model.id

    /**
     * 准备 / 加载模型。
     * - 同一时间只允许加载一个本地模型，调用方需保证串行；
     * - 内部应使用单线程 dispatcher，避免与 generate 抢资源。
     * - 失败应返回 [LocalLlmPrepareResult.Failure]，由 Adapter 转成 [LlmStreamEvent.Error]。
     */
    suspend fun prepare(model: LocalLlmModelSpec): LocalLlmPrepareResult

    /**
     * 执行一次推理。返回的 Flow 至少包含：
     * - 0..N 个 [LocalLlmGenerateEvent.Token]
     * - 1 个 [LocalLlmGenerateEvent.Completed] 或 [LocalLlmGenerateEvent.Failed]
     */
    fun generate(request: LocalLlmGenerateRequest): Flow<LocalLlmGenerateEvent>

    /** 取消指定 session 的生成。native 推理循环未必响应协程取消，必须显式调用。 */
    suspend fun cancel(sessionId: String)

    /**
     * 释放当前加载模型的全部 native 资源。
     * 实现同一时刻只持有一个模型,故无需指定 modelId;
     * 主要调用方是内存压力(onTrimMemory)等保命路径,须保证任何时刻调用都安全(幂等)。
     */
    suspend fun releaseAll()
}

sealed interface LocalLlmPrepareResult {
    data class Success(val loadedModelId: String) : LocalLlmPrepareResult
    data class Failure(val error: LocalLlmError) : LocalLlmPrepareResult
}

/**
 * 端侧模型规格。独立于 [com.shifenmiao.model.ai.AiEngine]，
 * 避免污染云端协议的 URL / Path / API Key 字段。
 */
data class LocalLlmModelSpec(
    val id: String,
    val displayName: String,
    val modelPath: String,
    val tokenizerPath: String? = null,
    val chatTemplate: LocalChatTemplate = LocalChatTemplate.Generic,
    val backend: LocalLlmBackend = LocalLlmBackend.LLAMA_CPP,
    val contextWindowTokens: Int = 4096,
    val maxOutputTokens: Int = 1024,
    val quantization: String = "Q4_K_M",
    val estimatedMemoryMb: Int = 0,
    val supportsToolCalls: Boolean = false,
    val supportsVision: Boolean = false,
    val supportsAudio: Boolean = false,
)

/**
 * Chat template 抽象。设计要点：把 system / user / assistant 段以及
 * generation prompt、stop tokens 拆开，方便小模型（Qwen / Llama / Gemma）按需覆盖。
 */
sealed interface LocalChatTemplate {
    val systemPrefix: String
    val userPrefix: String
    val assistantPrefix: String
    val generationPrompt: String
    val stopTokens: List<String>

    /**
     * 将 LLM 消息列表渲染为单个 prompt 字符串，供 native runtime 一次性输入。
     *
     * 默认实现按 system / user / assistant 顺序拼接，每段以模板前缀 + 内容 + 段尾分隔符
     * 结束；末尾追加 [generationPrompt] 以提示模型开始生成。
     *
     * 子类覆盖：实现各自的 message 段格式（如 ChatML / Llama-3 / Gemma）。
     */
    fun render(messages: List<LlmMessage>): String {
        if (messages.isEmpty()) return generationPrompt
        val builder = StringBuilder()
        for (message in messages) {
            val text = message.textContent()
            when (message.role.lowercase()) {
                "system" -> builder.append(systemPrefix).append(text).append('\n')
                "user" -> builder.append(userPrefix).append(text).append('\n')
                "assistant" -> builder.append(assistantPrefix).append(text).append('\n')
                // TODO(Phase 4): Phase 1 本地模型 supportToolCalls = false，tool 消息不会到达。
                // Phase 4 启用 Prompt-based / 原生 tool calling 时，需按 ChatML / Llama-3 等模板
                // 包装 tool result（通常作为用户消息的一个 block，附 tool_call_id 与 name）。
                "tool" -> builder.append(userPrefix).append(text).append('\n')
                else -> builder.append(text).append('\n')
            }
        }
        builder.append(generationPrompt)
        return builder.toString()
    }

    data object Generic : LocalChatTemplate {
        override val systemPrefix: String = "<|system|>\n"
        override val userPrefix: String = "<|user|>\n"
        override val assistantPrefix: String = "<|assistant|>\n"
        override val generationPrompt: String = "<|assistant|>\n"
        override val stopTokens: List<String> = listOf("<|end|>", "<|endoftext|>")
    }

    data object Qwen25 : LocalChatTemplate {
        override val systemPrefix: String = "<|im_start|>system\n"
        override val userPrefix: String = "<|im_start|>user\n"
        override val assistantPrefix: String = "<|im_start|>assistant\n"
        override val generationPrompt: String = "<|im_start|>assistant\n"
        override val stopTokens: List<String> = listOf("<|im_end|>")
    }

    data object Llama3 : LocalChatTemplate {
        override val systemPrefix: String = "<|start_header_id|>system<|end_header_id|>\n\n"
        override val userPrefix: String = "<|start_header_id|>user<|end_header_id|>\n\n"
        override val assistantPrefix: String = "<|start_header_id|>assistant<|end_header_id|>\n\n"
        override val generationPrompt: String = "<|start_header_id|>assistant<|end_header_id|>\n\n"
        override val stopTokens: List<String> = listOf("<|eot_id|>")
    }
}

enum class LocalLlmBackend {
    LLAMA_CPP,
    MEDIAPIPE,
    ONNX_RUNTIME,
    MNN,
    EXECUTORCH,
}

data class LocalLlmGenerateRequest(
    val sessionId: String,
    val model: LocalLlmModelSpec,
    val messages: List<LlmMessage>,
    val temperature: Double = 0.7,
    val topP: Double = 0.9,
    val topK: Int = 40,
    val maxTokens: Int = 1024,
    val stop: List<String> = emptyList(),
    val audioFilePath: String? = null,
    val audioBytes: ByteArray? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LocalLlmGenerateRequest) return false
        return sessionId == other.sessionId &&
            model == other.model &&
            messages == other.messages &&
            temperature == other.temperature &&
            topP == other.topP &&
            topK == other.topK &&
            maxTokens == other.maxTokens &&
            stop == other.stop &&
            audioFilePath == other.audioFilePath &&
            audioBytes.contentEquals(other.audioBytes)
    }

    override fun hashCode(): Int {
        var result = sessionId.hashCode()
        result = 31 * result + model.hashCode()
        result = 31 * result + messages.hashCode()
        result = 31 * result + temperature.hashCode()
        result = 31 * result + topP.hashCode()
        result = 31 * result + topK
        result = 31 * result + maxTokens
        result = 31 * result + stop.hashCode()
        result = 31 * result + (audioFilePath?.hashCode() ?: 0)
        result = 31 * result + (audioBytes?.contentHashCode() ?: 0)
        return result
    }
}

sealed interface LocalLlmGenerateEvent {
    data class Token(val text: String) : LocalLlmGenerateEvent
    data class Completed(val finishReason: String? = null) : LocalLlmGenerateEvent
    data class Failed(val message: String) : LocalLlmGenerateEvent
}

sealed interface LocalLlmError {
    data object ModelFileMissing : LocalLlmError
    data object UnsupportedAbi : LocalLlmError
    data object NotEnoughMemory : LocalLlmError
    data object RuntimeLoadFailed : LocalLlmError
    data object ContextTooLong : LocalLlmError
    data object GenerationCancelled : LocalLlmError
    data class Unknown(val message: String) : LocalLlmError
}
