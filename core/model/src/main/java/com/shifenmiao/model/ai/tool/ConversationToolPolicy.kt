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

package com.shifenmiao.model.ai.tool

import kotlinx.serialization.Serializable

/**
 * 工具在当前会话中的三态策略：
 * - [AUTO]：自动按需（默认），不占首轮 schema，Agent 可经 discover_tools 按需发现并调用
 * - [PINNED]：常驻首轮，首轮直接发送给模型（受 [ConversationToolPolicy.MAX_PINNED_TOOLS] 上限保护）
 * - [DISABLED]：已禁用，彻底从首轮、工具发现与运行时执行守卫中屏蔽
 */
enum class ToolPolicyMode {
    AUTO,
    PINNED,
    DISABLED,
}

/**
 * 会话级工具策略。
 *
 * - [selectedToolNames]：常驻首轮发送给模型的工具集合（Pin）
 * - [disabledToolNames]：明确禁止发现与执行的工具黑名单（Block）
 * - 未出现在两者的可见工具处于「自动按需」态，可由 Agent 动态发现
 */
@Serializable
data class ConversationToolPolicy(
    val selectedToolNames: List<String> = emptyList(),
    val disabledToolNames: List<String> = emptyList(),
) {
    companion object {
        /** 常驻首轮工具上限，防止全选导致上下文与 token 开销失控 */
        const val MAX_PINNED_TOOLS = 15
    }
}
