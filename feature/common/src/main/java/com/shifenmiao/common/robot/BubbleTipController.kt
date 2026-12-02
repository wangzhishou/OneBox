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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.utils.appContext
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

private const val COMPLETION_HINT_DURATION_MILLIS = 2600L

@Composable
fun rememberBubbleTipState(): BubbleTipState {
    val completedMessage = remember {
        appContext.getString(R.string.robot_bubble_completed)
    }

    return remember(completedMessage) {
        BubbleTipState(completedMessage = completedMessage)
    }
}

/**
 * 助手气泡状态机：
 * 不再展示硬编码“点我”引导文案，仅承载真实语义内容（AI 每日物语、时段问候、剪贴板洞察、AI 完成提示）。
 */
class BubbleTipState(
    private val completedMessage: String,
) {
    var isVisible by mutableStateOf(false)
        private set

    var currentMessage by mutableStateOf("")
        private set

    var currentAction by mutableStateOf<(() -> Unit)?>(null)
        private set

    fun markUserClicked() {
        hide()
    }

    suspend fun showCompletedHint(onClick: (() -> Unit)? = null) {
        currentMessage = completedMessage
        currentAction = onClick
        isVisible = true
        delay(COMPLETION_HINT_DURATION_MILLIS.milliseconds)
        hide()
    }

    /** 展示由 [AssistantTipProvider] 插件产出的自定义消息（如 AI 每日物语、剪贴板洞察） */
    suspend fun showCustomMessage(message: AssistantBubbleMessage) {
        if (message.text.isBlank()) return
        currentMessage = message.text
        currentAction = message.onClick
        isVisible = true
        delay(message.durationMillis.coerceAtLeast(1800L).milliseconds)
        hide()
    }

    fun hide() {
        isVisible = false
        currentAction = null
    }
}
