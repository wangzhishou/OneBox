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

import com.shifenmiao.ai.context.ContextWindowManager
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.ai.unified.LlmContentPart
import com.shifenmiao.model.ai.unified.LlmMessage
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 上下文预算服务。
 *
 * 统一委托 [ContextWindowManager] 做原子段裁剪（保留 system 与最新消息顺序、
 * 不拆断 assistant(tool_calls) + tool 配对），并在端侧非视觉模型上提前将图片
 * part 替换为文本占位，避免静默丢图。
 */
interface LlmContextBudgetService {
    suspend fun trimMessages(
        messages: List<LlmMessage>,
        contextWindowTokens: Int,
        reservedOutputTokens: Int,
        protocol: AiRequestProtocol,
        supportsVision: Boolean,
    ): List<LlmMessage>
}

@Singleton
class DefaultLlmContextBudgetService @Inject constructor() : LlmContextBudgetService {

    override suspend fun trimMessages(
        messages: List<LlmMessage>,
        contextWindowTokens: Int,
        reservedOutputTokens: Int,
        protocol: AiRequestProtocol,
        supportsVision: Boolean,
    ): List<LlmMessage> {
        if (contextWindowTokens <= 0) return messages

        // 不支持 vision 时把图片 part 替换为文本占位，避免静默丢图后语义断裂。
        val normalized = if (protocol == AiRequestProtocol.LOCAL_ON_DEVICE && !supportsVision) {
            messages.map { it.replaceNonTextWithPlaceholder() }
        } else {
            messages
        }

        return ContextWindowManager.fitToContextWindow(
            messages = normalized,
            contextWindowTokens = contextWindowTokens,
            maxOutputTokens = reservedOutputTokens.coerceAtLeast(0),
        )
    }

    private fun LlmMessage.replaceNonTextWithPlaceholder(): LlmMessage {
        if (parts.isEmpty()) return this
        val hasNonText = parts.any { it !is LlmContentPart.Text }
        if (!hasNonText) return this
        val replaced = parts.map { part ->
            when (part) {
                is LlmContentPart.Text -> part
                else -> LlmContentPart.Text("[图片]")
            }
        }
        return copy(parts = replaced)
    }
}
