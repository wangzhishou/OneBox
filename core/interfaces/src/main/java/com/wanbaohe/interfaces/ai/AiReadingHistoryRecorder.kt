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
 */

package com.wanbaohe.interfaces.ai

/**
 * 通用 AI 浮层 / 单轮解读历史记录条目。
 *
 * 供任意业务模块（如 3D 星座、3D 十二生肖、后续新增的 AI 浮动解读层）在流式或同步解读成功后，
 * 统一归档到「AI 历史中心」与 ActivityLog，无需各自直碰 Room/DAO。
 */
data class AiReadingHistoryRecord(
    /** 模块归属徽标（写入 Conversation.appTitle，并在提问为空时作兜底标题），如「星语解读 · 摩羯座」或「十二生肖 · 龙」。 */
    val title: String,
    /** 用户提问或快捷指令文本（在历史列表中作为提问内容展示）。 */
    val question: String,
    /** 清理后的最终 AI 回答正文（Markdown）。 */
    val answer: String,
    /** 可选的系统提示词，便于后续回溯上下文。 */
    val systemPrompt: String = "",
    /** 可选的深度思考内容。 */
    val reasoningContent: String = "",
    /** 实际执行的引擎名；为空时回退当前默认引擎。 */
    val engineName: String? = null,
    /** 实际执行的模型名；为空时回退所选引擎默认模型。 */
    val modelName: String? = null,
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0,
    /** 可选的自定义会话 ID；为空时每次生成新 UUID。 */
    val conversationId: String? = null,
    /** 是否在落库后异步调用摘要服务优化会话标题。 */
    val generateSummaryTitle: Boolean = true,
)

/**
 * 通用 AI 浮层解读历史归档服务（依赖倒置接口）。
 */
interface AiReadingHistoryRecorder {
    /**
     * 将一次完成的 AI 解读写入「AI 历史中心」并记录 ActivityLog。
     *
     * @return 成功落库时返回 conversationId；内容为空或异常时静默返回 null，不阻断主流程。
     */
    suspend fun record(entry: AiReadingHistoryRecord): String?

    /**
     * 后台异步归档（不阻塞调用方收尾 loading 状态，适合在流式回调结束时调用）。
     */
    fun recordAsync(entry: AiReadingHistoryRecord)
}
