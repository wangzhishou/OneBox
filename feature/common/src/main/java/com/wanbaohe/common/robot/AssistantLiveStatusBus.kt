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

package com.wanbaohe.common.robot

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import com.t8rin.imagetoolbox.core.settings.presentation.model.UiSettingsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 全局 AI 聊天实时进度快照，供应用内悬浮助手与跨 App 系统悬浮窗共同消费。
 */
@Immutable
data class AssistantLiveStatus(
    val isChatActive: Boolean = false,
    val isViewingChat: Boolean = false,
    val streamingMessage: String? = null,
    val completionToken: Int = 0,
) {
    /** AI 正在后台/非聊天页进行流式输出或工具调用 */
    val isActiveOutsideChat: Boolean
        get() = isChatActive && !isViewingChat
}

/**
 * 进程内单向状态总线：
 * - 同步 AI 聊天流式进度 / Agent 工具状态给跨 App `FloatingRobotService`；
 * - 同步当前 App 主题 `ColorScheme` 与 `UiSettingsState`，确保系统悬浮窗 Glass 菜单与气泡安全渲染且视觉一致。
 */
object AssistantLiveStatusBus {
    private val _status = MutableStateFlow(AssistantLiveStatus())
    val status: StateFlow<AssistantLiveStatus> = _status.asStateFlow()

    private val _activeColorScheme = MutableStateFlow<ColorScheme?>(null)
    val activeColorScheme: StateFlow<ColorScheme?> = _activeColorScheme.asStateFlow()

    private val _activeSettingsState = MutableStateFlow<UiSettingsState?>(null)
    val activeSettingsState: StateFlow<UiSettingsState?> = _activeSettingsState.asStateFlow()

    fun updateChatStatus(
        isChatActive: Boolean,
        isViewingChat: Boolean,
        streamingMessage: String?,
    ) {
        val prev = _status.value
        val finishedOutside = prev.isActiveOutsideChat && !isChatActive && !isViewingChat
        val nextToken = if (finishedOutside) prev.completionToken + 1 else prev.completionToken
        val next = AssistantLiveStatus(
            isChatActive = isChatActive,
            isViewingChat = isViewingChat,
            streamingMessage = if (isChatActive && !isViewingChat) streamingMessage else null,
            completionToken = nextToken,
        )
        if (next != prev) {
            _status.value = next
        }
    }

    fun updateColorScheme(colorScheme: ColorScheme) {
        if (_activeColorScheme.value != colorScheme) {
            _activeColorScheme.value = colorScheme
        }
    }

    fun updateSettingsState(settingsState: UiSettingsState) {
        if (_activeSettingsState.value != settingsState) {
            _activeSettingsState.value = settingsState
        }
    }
}
