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

package com.shifenmiao.common.robot

import android.os.SystemClock
import androidx.compose.runtime.Immutable

/**
 * 助手气泡扩展消息：支持自定义文案、展示时长、联动肢体动作与点击行为。
 * 适用于天气播报、AI 每日物语（今天最想说的一句话）、待办提醒等扩展插件。
 */
@Immutable
data class AssistantBubbleMessage(
    val text: String,
    val durationMillis: Long = 3800L,
    val motion: RobotMotion? = null,
    val onClick: (() -> Unit)? = null,
)

/** 触发气泡插件时的上下文信息 */
@Immutable
data class AssistantTipContext(
    val isAtDefaultPosition: Boolean,
    val isOutsideChatView: Boolean,
)

/**
 * 可插拔的助手内容/动作提供者接口。
 * 以后接入“今日天气”、“AI 每日物语”、“定时提醒”等功能，只需实现该接口并注册到 [AssistantTipRegistry]。
 */
interface AssistantTipProvider {
    val id: String
    val priority: Int get() = 0
    suspend fun produce(context: AssistantTipContext): AssistantBubbleMessage?
}

/** 全局助手自定义提示词/动作插件注册表（内置全局冷却时间，防止拖拽松手后频繁弹气泡） */
object AssistantTipRegistry {
    private const val DEFAULT_COOLDOWN_MS = 30_000L

    private val providers = LinkedHashMap<String, AssistantTipProvider>()
    private var lastDeliveredElapsedMs: Long = 0L

    fun register(provider: AssistantTipProvider): () -> Unit {
        providers[provider.id] = provider
        // Activity 重建时，旧宿主退出不能移除新宿主刚注册的同名插件。
        return { providers.remove(provider.id, provider) }
    }

    fun unregister(id: String) {
        providers.remove(id)
    }

    /** 按优先级依次尝试获取一条可展示的自定义气泡消息 */
    suspend fun nextMessage(
        context: AssistantTipContext,
        minIntervalMillis: Long = DEFAULT_COOLDOWN_MS,
    ): AssistantBubbleMessage? {
        val now = SystemClock.elapsedRealtime()
        if (lastDeliveredElapsedMs > 0L && now - lastDeliveredElapsedMs < minIntervalMillis) {
            return null
        }

        val sorted = providers.values.sortedByDescending { it.priority }
        for (provider in sorted) {
            val msg = runCatching { provider.produce(context) }.getOrNull()
            if (msg != null && msg.text.isNotBlank()) {
                lastDeliveredElapsedMs = now
                return msg
            }
        }
        return null
    }
}
