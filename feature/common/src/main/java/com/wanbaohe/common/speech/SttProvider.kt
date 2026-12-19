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

package com.wanbaohe.common.speech

import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SttEvent
import com.wanbaohe.model.speech.SttInputSource
import com.wanbaohe.model.speech.SttProviderDescriptor
import kotlinx.coroutines.flow.Flow

/**
 * 语音转文字（STT）引擎抽象，与 `TTSProvider` 对称。
 *
 * 所有引擎通过 Hilt `@IntoSet` 注入 [SttProviderRegistry]，
 * 上层业务（语音工坊、AI 聊天、翻译等）无需感知底层实现差异。
 */
interface SttProvider {
    val descriptor: SttProviderDescriptor

    /** 当前引擎是否需要经过应用代理（仅代理路线受登录与积分门控）。 */
    fun isProxyRoute(): Boolean = false

    /** 检查当前引擎在当前设备与渠道下的可用状态。 */
    suspend fun checkStatus(): SpeechEngineStatus

    /** 启动一次识别会话，返回流式事件。 */
    fun recognize(
        sessionId: String,
        input: SttInputSource,
    ): Flow<SttEvent>

    /** 主动结束实时录音并等待最终结果。 */
    suspend fun finish(sessionId: String)

    /** 立即取消当前会话并释放资源。 */
    suspend fun cancel(sessionId: String)
}
