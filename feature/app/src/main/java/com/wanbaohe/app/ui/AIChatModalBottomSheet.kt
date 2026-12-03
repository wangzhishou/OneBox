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

package com.wanbaohe.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shifenmiao.ai.component.AIChatComponent
import com.shifenmiao.ai.screen.AIChatBody
import com.wanbaohe.base.ui.DisableContainer
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.state.PageState
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.ArrowBack
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import java.util.Date
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft

/**
 * 全局持久化 AI 聊天底部弹窗。
 *
 * [aiChatComponent] 由 [com.t8rin.imagetoolbox.feature.root.presentation.screenLogic.RootComponent]
 * 创建并持有，生命周期与 App 相同；本 Composable 仅是该 Component 状态的观察窗口，
 * 弹窗关闭后流式输出依然在后台进行。
 */
@Composable
fun AIChatModalBottomSheet(
    appComponent: AppComponent,
    aiChatComponent: AIChatComponent,
) {
    val chatUIState by aiChatComponent.chatUIState.collectAsState()
    val conversation by aiChatComponent.conversation.collectAsState()
    EnhancedModalBottomSheet(
        visible = true,
        onDismiss = {
            appComponent.hideAIChat()
        },
        title = when (conversation.entryType) {
            AIConversationEntryType.ASSISTANT -> stringResource(CoreR.string.ai_tab_chat_title)
            else -> conversation.title
        },
        // 持久化聊天弹层:不给关闭按钮(下滑/返回键/左侧历史返回即可退出),但保留拖动条
        showCloseButton = false,
        startContent = {
            if (!chatUIState.showHistory) {
                IconButton(onClick = {
                    aiChatComponent.showHistory()
                }) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        aiChatComponent.hideHistory()
                    }
                ) {
                    Icon(
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronLeft,
                        contentDescription = stringResource(CoreR.string.back_button)
                    )
                }
            }
        },
        endContent = {
            DisableContainer(
                enabled = chatUIState.pageState != PageState.INITIALIZING
            ) {
                Icon(
                    modifier = Modifier.clickable {
                        aiChatComponent.changeConversationId(Date().time.toString())
                    },
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAddAiChat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        enableBackHandler = false,
    ) {
        AIChatBody(
            appComponent = appComponent,
            aiChatComponent = aiChatComponent,
            onNavigate = { screen -> appComponent.onNavigate(screen) },
            showNavigationBarsPadding = true,
        )
    }
    BackHandler {
        if (chatUIState.showHistory) {
            aiChatComponent.hideHistory()
        } else {
            appComponent.hideAIChat()
        }
    }
}