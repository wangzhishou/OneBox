/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.shifenmiao.online.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.shifenmiao.core.R
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.wanbaohe.base.ui.empty.EmptyStateGuide
import com.wanbaohe.base.ui.empty.EmptyStateGuideAction
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAgent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoAwesomeMosaic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCodeEditor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePrompt

@Composable
fun HomeEmptyState(
    listType: ListItemType,
    onManualCreate: () -> Unit,
    onAiCreate: () -> Unit,
    modifier: Modifier = Modifier,
    showAiCreate: Boolean = true,
) {
    val typeName = listTypeDisplayName(listType)
    EmptyStateGuide(
        icon = listTypeIcon(listType),
        title = stringResource(R.string.home_empty_title, typeName),
        description = null,
        actions = buildList {
            add(
                EmptyStateGuideAction(
                    icon = Icons.Outlined.Edit,
                    title = stringResource(R.string.home_create_manual),
                    onClick = onManualCreate,
                )
            )
            if (showAiCreate) {
                add(
                    EmptyStateGuideAction(
                        icon = Icons.Outlined.LineAiChat,
                        title = stringResource(R.string.home_create_with_ai),
                        onClick = onAiCreate,
                    )
                )
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun listTypeDisplayName(listType: ListItemType): String = stringResource(
    when (listType) {
        ListItemType.NOTE -> R.string.record_tab_title
        ListItemType.NORMAL -> R.string.home_tab_tools
        ListItemType.AGENT -> R.string.type_agent
        ListItemType.PROMPT -> R.string.type_prompt
        ListItemType.HTML -> R.string.home_tab_web_title
        else -> R.string.placeholder_empty_title
    }
)

private fun listTypeIcon(listType: ListItemType): ImageVector = when (listType) {
    ListItemType.NOTE -> Icons.Outlined.LineNote
    ListItemType.AGENT -> Icons.Outlined.LineAgent
    ListItemType.PROMPT -> Icons.Outlined.LinePrompt
    ListItemType.HTML -> Icons.Outlined.LineCodeEditor
    else -> Icons.Outlined.LineAutoAwesomeMosaic
}

/**
 * 各 tab「AI 创建」按钮的点击行为：
 * - 笔记/网址：跳助手 Tab 开新会话，并预填各自独立的预填词（ai_prefill_note / ai_prefill_bookmark）；
 * - 应用：跳助手 Tab 开新会话(无专属预填词)；
 * - 提示词：跳手动编辑器，AI 起草在编辑器内按需开启；
 * - 其余类型走 [fallback]。
 */
@Composable
fun aiCreateActionFor(
    listType: ListItemType,
    onNavigator: (Screen) -> Unit,
    fallback: () -> Unit,
): () -> Unit {
    val chatTitle = stringResource(R.string.ai_chat_title)
    val noteFillIn = stringResource(R.string.ai_prefill_note)
    val webFillIn = stringResource(R.string.ai_prefill_bookmark)
    return when (listType) {
        // 带非空 title 会触发 startGuidedConversation:清空历史 + 新会话 id;
        // template 只预填到输入框,不自动发送
        ListItemType.NOTE, ListItemType.HTML -> {
            {
                onNavigator(
                    Screen.AITabChatScreen(
                        Conversation(
                            entryType = AIConversationEntryType.ASSISTANT,
                            title = chatTitle,
                            template = if (listType == ListItemType.NOTE) noteFillIn else webFillIn,
                        )
                    )
                )
            }
        }

        ListItemType.NORMAL -> {
            {
                onNavigator(
                    Screen.AITabChatScreen(
                        Conversation(
                            entryType = AIConversationEntryType.ASSISTANT,
                            title = chatTitle,
                        )
                    )
                )
            }
        }

        ListItemType.PROMPT -> {
            { onNavigator(Screen.EditPromptItem()) }
        }

        else -> fallback
    }
}
