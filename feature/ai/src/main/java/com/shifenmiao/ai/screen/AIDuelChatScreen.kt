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

package com.shifenmiao.ai.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.rememberSelectionState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.ai.component.AIDuelChatComponent
import com.shifenmiao.ai.component.ChatLoadingIndicator
import com.shifenmiao.ai.component.LocalAiMarkdownSelectionItems
import com.shifenmiao.ai.component.RobotReasoningContent
import com.shifenmiao.ai.component.RobotReasoningHeader
import com.shifenmiao.ai.model.AIDuelConfig
import com.shifenmiao.ai.model.DuelSpeaker
import com.shifenmiao.ai.model.MessageUiModel
import com.shifenmiao.ai.ui.AIChatBottom
import com.shifenmiao.ai.ui.AIContentNotice
import com.shifenmiao.ai.ui.AIUsageBar
import com.shifenmiao.base.provider.LocalDataDraftHelper
import com.shifenmiao.common.ai.report.AiContentReportDialog
import com.shifenmiao.common.components.text.TextSelectionMenuContainer
import com.shifenmiao.common.components.text.defaultTextSelectionMenuItems
import com.shifenmiao.common.handle.LocalUrlNavigator
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberMarkdownCodeActions
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.state.LocalChatUIState
import com.shifenmiao.model.state.PageState
import com.shifenmiao.model.webview.WebViewParams
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.ai.duel.DuelAvatar
import com.wanbaohe.ai.duel.DuelSetup
import com.wanbaohe.ai.duel.duelAvatarStyle
import com.wanbaohe.base.ui.CustomChatCard
import com.wanbaohe.base.ui.DisableContainer
import com.wanbaohe.base.ui.icon.LetterIcon
import com.wanbaohe.core.ui.utils.helper.scrollToContentStart
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.dialogs.ExitBackHandler
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCardSegment
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassLoadingIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.flatGlassCardSegment
import com.wanbaohe.core.ui.widget.glass.glassCardSegment
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.markdown.LocalMarkdownSelectionGroup
import com.wanbaohe.markdown.MarkdownSelectionGroup
import kotlinx.coroutines.launch


@Composable
fun AIDuelChatScreen(
    appComponent: AppComponent,
    duelChatComponent: AIDuelChatComponent
) {
    val chatUIState by duelChatComponent.chatUIState.collectAsState()
    val conversation by duelChatComponent.conversation.collectAsState()
    val messageUiModels by duelChatComponent.messageUiModels.collectAsState()
    val duelState by duelChatComponent.duelState.collectAsState()
    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val onNavigate = LocalOnNavigate.current
    val showScrollToTop by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex > 0
        }
    }

    CompositionLocalProvider(
        LocalChatUIState provides chatUIState,
    ) {
        // 与 DuelChatContent 一致：无消息且未运行时处于入口配置页
        val showInlineConfig =
            messageUiModels.isEmpty() && !duelState.running && !conversation.showLastMessage
        // 互聊进行中退出/新建的确认弹窗开关
        val showExitConfirm = remember { mutableStateOf(false) }
        val showNewConfirm = remember { mutableStateOf(false) }

        // 互聊进行中拦截返回键，先弹确认（遵循设置里的退出确认开关）
        ExitBackHandler(enabled = duelState.running && !chatUIState.showHistory) {
            showExitConfirm.value = true
        }

        BaseScreen(
            // 顶栏展示会话内容标题（话题 / 开场发言）；「A × B」只描述参与方，
            // 由历史 badge 与消息头像承担，避免把角色名当成整场对话的标题
            title = if (showInlineConfig || conversation.title.isBlank()) {
                stringResource(R.string.ai_duel_chat_title)
            } else conversation.title,
            actions = {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 历史入口始终可用（不随页面初始化置灰），跳转历史中心
                    if (!chatUIState.showHistory) {
                        GlassIconButton(onClick = {
                            onNavigate(Screen.AIHistoryCenter(initialFilter = AIConversationEntryType.DUEL))
                        }) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
                                contentDescription = null,
                            )
                        }
                    }
                    // 新建只在互聊会话页显示（入口配置页本身就是“新建”）
                    if (!chatUIState.showHistory && !showInlineConfig) {
                        DisableContainer(
                            enabled = chatUIState.pageState != PageState.INITIALIZING
                        ) {
                            GlassIconButton(
                                onClick = {
                                    if (duelState.running) {
                                        showNewConfirm.value = true
                                    } else {
                                        duelChatComponent.startNewConversation()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAddAiChat,
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                }
            },
            onGoBack = {
                when {
                    chatUIState.showHistory -> duelChatComponent.hideHistory()
                    duelState.running -> showExitConfirm.value = true
                    else -> appComponent.onGoBack()
                }
            },
            foreground = {
                if (!chatUIState.showHistory) {
                    AIChatBottom(
                        showTop = showScrollToTop
                    ) {
                        coroutineScope.launch { lazyListState.animateScrollToItem(0) }
                    }
                }
            },
            // 标题栏点击只回到首条内容；互聊列表是 reverseLayout，首条在最后一个 index
            onTitleClick = {
                coroutineScope.launch {
                    lazyListState.scrollToContentStart(reverseLayout = true)
                }
            },
            showNavigationBarsPadding = false
        ) {
            DuelChatContent(
                duelChatComponent = duelChatComponent,
                messageUiModels = messageUiModels,
                lazyListState = lazyListState,
                appComponent = appComponent,
                conversation = conversation,
            )
        }

        // 互聊进行中退出确认（复用公共退出确认弹窗，遵循设置开关）
        ExitWithoutSavingDialog(
            visible = showExitConfirm.value,
            onDismiss = { showExitConfirm.value = false },
            onExit = {
                duelChatComponent.stopDuel()
                appComponent.onGoBack()
            },
            title = stringResource(R.string.ai_duel_chat_title),
            text = stringResource(R.string.ai_duel_exit_confirm_message)
        )

        // 互聊进行中新建确认
        if (showNewConfirm.value) {
            EnhancedAlertDialog(
                visible = true,
                onDismissRequest = { showNewConfirm.value = false },
                confirmButton = {
                    GlassTextButton(
                        onClick = {
                            showNewConfirm.value = false
                            duelChatComponent.stopDuel()
                            duelChatComponent.startNewConversation()
                        }
                    ) {
                        Text(text = stringResource(R.string.button_confirm))
                    }
                },
                dismissButton = {
                    GlassTextButton(onClick = { showNewConfirm.value = false }) {
                        Text(text = stringResource(R.string.button_cancel))
                    }
                },
                text = {
                    Text(text = stringResource(R.string.ai_duel_new_confirm_message))
                }
            )
        }
    }
}

@Composable
private fun DuelChatContent(
    duelChatComponent: AIDuelChatComponent,
    messageUiModels: List<MessageUiModel>,
    lazyListState: LazyListState,
    appComponent: AppComponent,
    conversation: Conversation,
) {
    val duelConfig by duelChatComponent.duelConfig.collectAsState()
    val duelState by duelChatComponent.duelState.collectAsState()
    // 选区工具条的「做成文字卡片 / 存为笔记」需要页面级导航
    val onNavigate = LocalOnNavigate.current

    if (messageUiModels.isEmpty() && !duelState.running && !conversation.showLastMessage) {
        key(conversation.id) {
            DuelSetup(
                component = duelChatComponent,
                config = duelConfig,
                retry = duelState.hasError,
                error = { if (duelState.hasError) DuelErrorBanner(duelState.errorMessage) },
            )
        }
        return
    }

    val isExporting = remember { mutableStateOf(false) }
    val shareDuelChat = {
        isExporting.value = true
        duelChatComponent.exportDuelChatHistory { html, aIgcInfo ->
            isExporting.value = false
            appComponent.showWebView(
                WebViewParams(
                    baseUrl = UrlConstants.WEB_VIEW_BASE_URL,
                    htmlData = html,
                    enableSlowWholeDocumentDraw = true,
                    aIgcInfo = aIgcInfo
                )
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DuelMessagesList(
            modifier = Modifier.weight(1f),
            duelChatComponent = duelChatComponent,
            messageUiModels = messageUiModels,
            lazyListState = lazyListState,
            appComponent = appComponent,
            conversation = conversation,
            duelConfig = duelConfig,
            onNavigate = onNavigate,
            isDuelRunning = duelState.running,
        )
        val showShare = messageUiModels.isNotEmpty() && !duelState.running
        if (duelState.hasError) {
            DuelErrorBanner(message = duelState.errorMessage)
        }
        DuelStatusBar(
            duelConfig = duelConfig,
            duelState = duelState,
            showShare = showShare,
            onPause = duelChatComponent::stopDuel,
            onResume = duelChatComponent::resumeDuel,
            onWrapUp = duelChatComponent::wrapUpDuel,
            onRetry = duelChatComponent::retryDuel,
            onShare = shareDuelChat
        )
    }

    if (isExporting.value) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { isExporting.value = false },
            confirmButton = { },
            title = {
                Text(
                    text = stringResource(R.string.exporting_share),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    GlassLoadingIndicator()
                }
            }
        )
    }

}

@Composable
private fun DuelRoleAvatar(
    role: DuelSpeaker,
    value: String,
    fallbackName: String,
) {
    val style = duelAvatarStyle(role)
    DuelAvatar(
        role, value,
        Modifier.size(32.dp).clip(CircleShape).background(style.container),
    ) {
        LetterIcon(
            name = fallbackName,
            modifier = Modifier.fillMaxSize().padding(4.dp),
            tint = style.ink.copy(0.12f),
            showOutline = false,
        )
    }
}

@Composable
private fun DuelErrorBanner(
    message: String,
) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Thin,
        shape = ThemeCorners(0.dp),
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = AppTheme.dimens.paddingNormal,
                    vertical = AppTheme.dimens.paddingSmall
                ),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.ai_duel_error_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DuelStatusBar(
    duelConfig: AIDuelConfig,
    duelState: com.shifenmiao.ai.model.AIDuelState,
    showShare: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onWrapUp: () -> Unit,
    onRetry: () -> Unit,
    onShare: () -> Unit,
) {
    val speakerName = if (duelState.speaker == DuelSpeaker.A) {
        duelConfig.roleNameA.ifBlank {
            duelConfig.promptNameA.ifBlank { stringResource(R.string.ai_duel_speaker_a) }
        }
    } else {
        duelConfig.roleNameB.ifBlank {
            duelConfig.promptNameB.ifBlank { stringResource(R.string.ai_duel_speaker_b) }
        }
    }
    val statusText = when {
        duelState.hasError -> ""
        duelState.running -> stringResource(
            R.string.ai_duel_running_detail_format,
            duelState.batchRound.coerceAtLeast(1),
            duelState.batchTotal.coerceAtLeast(1),
            speakerName
        )

        duelState.phase == com.shifenmiao.ai.model.DuelPhase.ENDED -> {
            stringResource(R.string.ai_duel_ended_hint)
        }

        duelState.batchLimitReached -> stringResource(R.string.ai_duel_batch_finished)
        else -> stringResource(R.string.ai_duel_paused_hint)
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            // 底边只消费一次:键盘打开取 IME,关闭取导航栏,避免两层叠加
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        style = GlassStyle.Thin,
        shape = ThemeCorners(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 0.dp, bottomStart = 0.dp),
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = AppTheme.dimens.paddingNormal,
                    vertical = AppTheme.dimens.paddingSmall
                ),
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall)
        ) {
            if (statusText.isNotBlank() || duelState.totalTokens > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = statusText,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (duelState.totalTokens > 0) {
                        Text(
                            text = stringResource(R.string.ai_duel_tokens_format, duelState.totalTokens),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showShare) {
                    GlassIconButton(onClick = onShare, showBackground = false) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare,
                            contentDescription = stringResource(R.string.exporting_share),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                if (!duelState.hasError &&
                    !duelState.running &&
                    duelState.phase == com.shifenmiao.ai.model.DuelPhase.PAUSED
                ) {
                    GlassTextButton(onClick = onWrapUp) {
                        Text(text = stringResource(R.string.ai_duel_wrap_up))
                    }
                }
                GlassTonalButton(
                    enabled = !(duelState.running && duelState.pauseRequested),
                    onClick = when {
                        duelState.hasError -> onRetry
                        duelState.running -> onPause
                        else -> onResume
                    },
                ) {
                    Text(
                        text = when {
                            duelState.hasError -> stringResource(R.string.ai_duel_retry)
                            duelState.running && duelState.pauseRequested ->
                                stringResource(R.string.ai_duel_pausing)
                            duelState.running -> stringResource(R.string.ai_duel_pause)
                            else -> stringResource(R.string.ai_duel_resume)
                        }
                    )
                }
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────
//  Messages list
// ──────────────────────────────────────────────────────────────

@Composable
private fun DuelMessagesList(
    modifier: Modifier = Modifier,
    messageUiModels: List<MessageUiModel>,
    lazyListState: LazyListState,
    appComponent: AppComponent,
    conversation: Conversation,
    duelConfig: AIDuelConfig,
    onNavigate: (Screen) -> Unit,
    isDuelRunning: Boolean,
    duelChatComponent: AIDuelChatComponent,
) {
    val codeActions = rememberMarkdownCodeActions(appComponent = appComponent)
    // 与 AI 聊天共用同一套选区状态清理规则：切会话 / 开始互聊时收起工具条
    val selectionState = rememberSelectionState()
    LaunchedEffect(conversation.id) {
        selectionState.clear()
    }
    LaunchedEffect(isDuelRunning) {
        if (isDuelRunning) selectionState.clear()
    }

    val selectionItems = defaultTextSelectionMenuItems(
        appComponent = appComponent,
        onNavigate = onNavigate,
    )
    // 与 AI 聊天一致：互聊的两列/多条消息同屏，共享一个选区组，保证只有一份选区工具条。
    val markdownSelectionGroup = remember { MarkdownSelectionGroup() }
    CompositionLocalProvider(
        LocalAiMarkdownSelectionItems provides selectionItems,
        LocalMarkdownSelectionGroup provides markdownSelectionGroup,
    ) {
        // 全局复用组件：与 AI 聊天 / 博客详情 / 笔记详情完全一致的长按选区操作条
        TextSelectionMenuContainer(
            items = selectionItems,
            selectionState = selectionState,
            modifier = modifier,
        ) {
            val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                state = lazyListState,
                cacheWindow = cacheWindow,
                reverseLayout = true,
                contentPadding = PaddingValues(
                    horizontal = AppTheme.dimens.paddingNormal,
                    vertical = AppTheme.dimens.paddingSmall
                ),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                val fixedKeyPrefix = "duel_fixed_${conversation.id}_"
                if (messageUiModels.isNotEmpty()) {
                    item(key = "${fixedKeyPrefix}ai_content_notice") {
                        AIContentNotice(true)
                    }
                }
                itemsIndexed(
                    items = messageUiModels,
                    key = { _, item -> item.id },
                    contentType = { _, item -> item::class },
                ) { index, item ->
                    RenderChatMessageItem(
                        item = item,
                        index = index,
                        codeActions = codeActions,
                        onUserContainerHeader = {
                            DuelUserMessageHeader(
                                userContainerHeader = it,
                                avatarPath = duelConfig.avatarA,
                            )
                        },
                        onUserContainerFooter = { footer ->
                            DuelUserMessageFooter(
                                footer = footer,
                                duelChatComponent = duelChatComponent,
                                appComponent = appComponent,
                                isDuelRunning = isDuelRunning,
                            )
                        },
                        onUserVerticalSpace = { userSpace ->
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(userSpace.height)
                                    .glassCardSegment(
                                        segment = GlassCardSegment.Middle,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    )
                            )
                        },
                        onUserLoading = {
                            ChatLoadingIndicator(
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                useGlassSegment = true,
                            )
                        },
                        onUserReasoningContent = { reasoningContent, listener ->
                            RobotReasoningContent(
                                reasoningContent = reasoningContent.toRobotReasoningContent(),
                                codeActions = listener,
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                leftLine = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.48f),
                                useGlassSegment = true,
                            )
                        },
                        onUserReasoningHeader = { reasoningHeader ->
                            RobotReasoningHeader(
                                reasoningHeader = reasoningHeader.toRobotReasoningHeader(),
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                useGlassSegment = true,
                            )
                        },
                        onRobotContainerHeader = {
                            DuelRobotMessageHeader(
                                robotContainerHeader = it,
                                avatarPath = duelConfig.avatarB,
                            )
                        },
                        onRobotContainerFooter = { footer, _ ->
                            DuelRobotMessageFooter(
                                footer = footer,
                                duelChatComponent = duelChatComponent,
                                appComponent = appComponent,
                                isDuelRunning = isDuelRunning,
                            )
                        },
                        onRobotError = {}
                    )
                }

                if (messageUiModels.isEmpty()) {
                    item(key = "${fixedKeyPrefix}placeholder_message") {
                        CustomChatCard(
                            isHuman = false,
                            showAvatar = false
                        ) {
                            Column(
                                modifier = Modifier.padding(AppTheme.dimens.spaceNormal),
                                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spaceSmall)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.ai_duel_chat_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AppTheme.colors.getPrimaryTextColor()
                                )
                                Text(
                                    text = stringResource(id = R.string.ai_duel_chat_description),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = AppTheme.colors.getPrimaryTextColor()
                                )
                                Text(
                                    text = stringResource(id = R.string.ai_duel_placeholder_content),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppTheme.colors.getPrimaryTextColor()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────
//  Message header / footer composables
// ──────────────────────────────────────────────────────────────

@Composable
private fun DuelUserMessageFooter(
    footer: MessageUiModel.UserContainerFooter,
    duelChatComponent: AIDuelChatComponent,
    appComponent: AppComponent,
    isDuelRunning: Boolean,
) {
    val chatUIState = LocalChatUIState.current
    val isShowBar = footer.showActions || (chatUIState.showTokens && footer.showTokens)
    if (!isShowBar) {
        DuelUserFooter()
        return
    }

    DuelMessageActionBar(
        message = footer.messageEntity.copy(answer = footer.messageEntity.question),
        showTokens = chatUIState.showTokens && footer.showTokens,
        isHuman = true,
        isDuelRunning = isDuelRunning,
        duelChatComponent = duelChatComponent,
        appComponent = appComponent,
    )
}

@Composable
private fun DuelRobotMessageFooter(
    footer: MessageUiModel.RobotContainerFooter,
    duelChatComponent: AIDuelChatComponent,
    appComponent: AppComponent,
    isDuelRunning: Boolean,
) {
    val chatUIState = LocalChatUIState.current
    val isShowBar = footer.showActions || (chatUIState.showTokens && footer.showTokens)
    if (!isShowBar) {
        DuelRobotFooter()
        return
    }

    DuelMessageActionBar(
        message = footer.messageEntity,
        showTokens = chatUIState.showTokens && footer.showTokens,
        isHuman = false,
        isDuelRunning = isDuelRunning,
        duelChatComponent = duelChatComponent,
        appComponent = appComponent,
    )
}

@Composable
private fun DuelMessageActionBar(
    message: MessageEntity,
    showTokens: Boolean,
    isHuman: Boolean,
    isDuelRunning: Boolean,
    duelChatComponent: AIDuelChatComponent,
    appComponent: AppComponent,
) {
    val localNavigator = LocalUrlNavigator.current
    val dataDraftHelper = LocalDataDraftHelper.current
    val noteScope = rememberCoroutineScope()
    var showAiContentReport by remember { mutableStateOf(false) }
    // 操作栏是消息卡片最后一段：底色与玻璃管线必须跟着所属消息走，
    // 角色 B 与中段正文统一使用 surfaceContainer 消除拼接色差。
    val containerColor = if (isHuman) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (isHuman) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    }
    // 与 DuelUser/RobotMessageHeader 的 12dp 圆角对齐
    val barShape = ThemeCorners(0.dp, 0.dp, OneBoxDesignSystem.mediumRadius, OneBoxDesignSystem.mediumRadius)
    // 必须包在 Column 里：聊天列表是 reverseLayout，一个 item 若吐出两个相邻节点
    // （栏 + 间距），间距会被排到栏上方，消息与操作栏之间就多出一条约 4dp 的透明缝。
    Column(modifier = Modifier.fillMaxWidth()) {
        AIUsageBar(
            modifier = if (isHuman) {
                Modifier
                    .fillMaxWidth()
                    .glassCardSegment(
                        segment = GlassCardSegment.Bottom,
                        shape = barShape,
                        color = containerColor,
                    )
            } else {
                Modifier
                    .fillMaxWidth()
                    .flatGlassCardSegment(
                        segment = GlassCardSegment.Bottom,
                        shape = barShape,
                        color = containerColor,
                    )
            },
            message = message,
            showTokens = showTokens,
            contentColor = contentColor,
            // 互聊进行中禁止删除，防止破坏当前轮次上下文；底栏已提供整场分享，气泡内不再重复放分享图标
            onDelete = if (isDuelRunning) null else duelChatComponent::deleteMessage,
            onShare = null,
            onNoteAdd = {
                noteScope.launch {
                    val draftId = dataDraftHelper.createDraft(
                        draftType = ListItemType.NOTE.id,
                        data = message.answer
                    )
                    localNavigator.navigate(Screen.CreateNote(draftId = draftId))
                }
            },
            onCreateCard = {
                appComponent.onNavigate(Screen.TextCard(initialText = message.answer))
            },
            onReport = if (message.answer.isNotBlank()) {
                { showAiContentReport = true }
            } else {
                null
            },
        )
        Spacer(modifier = Modifier.height(4.dp))
    }

    if (showAiContentReport) {
        AiContentReportDialog(
            contentPreview = message.answer,
            onDismiss = { showAiContentReport = false },
            onSubmit = { reason, details ->
                duelChatComponent.submitAiContentReport(message, reason, details)
            },
        )
    }
}

@Composable
private fun DuelUserFooter() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .glassCardSegment(
                    segment = GlassCardSegment.Bottom,
                    shape = ThemeCorners(0.dp, 0.dp, OneBoxDesignSystem.mediumRadius, OneBoxDesignSystem.mediumRadius),
                    color = MaterialTheme.colorScheme.primaryContainer,
                )
        )
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun DuelRobotFooter() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .flatGlassCardSegment(
                    segment = GlassCardSegment.Bottom,
                    shape = ThemeCorners(0.dp, 0.dp, OneBoxDesignSystem.mediumRadius, OneBoxDesignSystem.mediumRadius),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                )
        )
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun DuelUserMessageHeader(
    userContainerHeader: MessageUiModel.UserContainerHeader,
    avatarPath: String,
) {
    Spacer(
        modifier = Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .height(12.dp)
            .glassCardSegment(
                segment = GlassCardSegment.Top,
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius, 0.dp, 0.dp, 0.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            )
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(0.dp, 6.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val showRoleAvatar = userContainerHeader.modelSubtitle.isNotBlank()
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = userContainerHeader.modelName,
                style = MaterialTheme.typography.labelMedium,
                color = if (showRoleAvatar) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (userContainerHeader.modelSubtitle.isNotBlank()) {
                Text(
                    text = userContainerHeader.modelSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (showRoleAvatar) {
            Spacer(modifier = Modifier.size(8.dp))
            DuelRoleAvatar(DuelSpeaker.A, avatarPath, userContainerHeader.modelName)
        }
    }
}

@Composable
private fun DuelRobotMessageHeader(
    robotContainerHeader: MessageUiModel.RobotContainerHeader,
    avatarPath: String,
) {
    Spacer(
        modifier = Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .height(12.dp)
            .flatGlassCardSegment(
                segment = GlassCardSegment.Top,
                shape = ThemeCorners(0.dp, OneBoxDesignSystem.mediumRadius, 0.dp, 0.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(0.dp, 6.dp),
    ) {
        val showRoleAvatar = robotContainerHeader.modelSubtitle.isNotBlank()
        if (showRoleAvatar) {
            DuelRoleAvatar(DuelSpeaker.B, avatarPath, robotContainerHeader.modelName)
            Spacer(modifier = Modifier.size(8.dp))
        }
        Column {
            Text(
                text = robotContainerHeader.modelName,
                style = MaterialTheme.typography.labelMedium,
                color = if (showRoleAvatar) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (robotContainerHeader.modelSubtitle.isNotBlank()) {
                Text(
                    text = robotContainerHeader.modelSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
