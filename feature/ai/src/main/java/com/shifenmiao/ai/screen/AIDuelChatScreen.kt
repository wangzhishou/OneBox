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

import com.wanbaohe.core.ui.widget.glass.GlassIconButton

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.rememberSelectionState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.shifenmiao.ai.component.AIDuelChatComponent
import com.shifenmiao.ai.component.LocalAiMarkdownSelectionItems
import com.shifenmiao.ai.component.ChatLoadingIndicator
import com.shifenmiao.ai.component.RobotReasoningContent
import com.shifenmiao.ai.component.RobotReasoningHeader
import com.shifenmiao.ai.component.UserMessageFooter
import com.shifenmiao.ai.model.AIDuelConfig
import com.shifenmiao.ai.model.DuelSpeaker
import com.shifenmiao.ai.model.MessageUiModel
import com.shifenmiao.ai.ui.AIChatBottom
import com.shifenmiao.ai.ui.AIContentNotice
import com.shifenmiao.ai.ui.AIUsageBar
import com.shifenmiao.ai.ui.AIDuelPersonaHistoryPickerBottomSheet
import com.shifenmiao.ai.ui.AIPromptsPickerBottomSheet
import com.wanbaohe.base.ui.CustomChatCard
import com.wanbaohe.base.ui.DisableContainer
import com.wanbaohe.base.ui.icon.LetterIcon
import com.shifenmiao.base.provider.LocalDataDraftHelper
import com.shifenmiao.common.ai.report.AiContentReportDialog
import com.shifenmiao.common.components.text.TextSelectionMenuContainer
import com.shifenmiao.common.components.text.defaultTextSelectionMenuItems
import com.shifenmiao.common.handle.LocalUrlNavigator
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ai.AIModelsPickerBottomSheet
import com.shifenmiao.common.ui.rememberMarkdownCodeActions
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.model.webview.WebViewParams
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.shifenmiao.model.state.PageState
import com.shifenmiao.model.state.LocalChatUIState
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.helper.scrollToContentStart
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.widget.dialogs.ExitBackHandler
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCardSegment
import com.wanbaohe.core.ui.widget.glass.GlassLoadingIndicator
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassCardSegment
import com.wanbaohe.core.ui.widget.glass.flatGlassCardSegment
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.markdown.LocalMarkdownSelectionGroup
import com.wanbaohe.markdown.MarkdownSelectionGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import java.io.File
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Fullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapVert
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinus
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


// 提示词输入框字数上限
private const val PERSONA_MAX_CHARS = 800
// 开场白/场景输入框字数上限
private const val SCENE_MAX_CHARS = 200
// 头像压缩后的最长边像素
private const val AVATAR_MAX_SIZE_PX = 512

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
            title = conversation.title.ifBlank {
                stringResource(id = R.string.ai_duel_chat_title)
            },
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

    val roleNameA = remember { mutableStateOf(duelConfig.roleNameA) }
    val roleNameB = remember { mutableStateOf(duelConfig.roleNameB) }
    val personaA = remember { mutableStateOf(duelConfig.personaA) }
    val personaB = remember { mutableStateOf(duelConfig.personaB) }
    val avatarA = remember { mutableStateOf(duelConfig.avatarA) }
    val avatarB = remember { mutableStateOf(duelConfig.avatarB) }
    val maxRounds = remember { mutableIntStateOf(duelConfig.maxRounds) }
    val scene = remember { mutableStateOf(duelConfig.scene) }
    val expandedRole = remember { mutableStateOf<DuelSpeaker?>(null) }
    val showAdvanced = remember { mutableStateOf(false) }
    val pickingModelRole = remember { mutableStateOf<DuelSpeaker?>(null) }
    val showModelPicker = remember { mutableStateOf(false) }
    val pickingPromptRole = remember { mutableStateOf<DuelSpeaker?>(null) }
    val showPromptPicker = remember { mutableStateOf(false) }
    val selectedPromptGroupId = remember { mutableIntStateOf(0) }
    val showPersonaHistoryPicker = remember { mutableStateOf(false) }
    val pickingPersonaHistoryRole = remember { mutableStateOf<DuelSpeaker?>(null) }
    val showRoleNameHistoryPicker = remember { mutableStateOf(false) }
    val pickingRoleNameHistoryRole = remember { mutableStateOf<DuelSpeaker?>(null) }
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

    val lastAppliedConfig = remember { mutableStateOf(duelConfig) }

    // 切会话时强制回填；同一会话内的异步配置变化只回填“用户没动过”的字段，
    // 避免引擎异步补全时把刚输入的话题/名字/人设盖掉。
    LaunchedEffect(conversation.id) {
        lastAppliedConfig.value = duelConfig
        roleNameA.value = duelConfig.roleNameA
        roleNameB.value = duelConfig.roleNameB
        personaA.value = duelConfig.personaA
        personaB.value = duelConfig.personaB
        avatarA.value = duelConfig.avatarA
        avatarB.value = duelConfig.avatarB
        maxRounds.intValue = duelConfig.maxRounds
        scene.value = duelConfig.scene
    }

    LaunchedEffect(duelConfig) {
        val applied = lastAppliedConfig.value
        if (duelConfig == applied) return@LaunchedEffect
        if (roleNameA.value == applied.roleNameA) roleNameA.value = duelConfig.roleNameA
        if (roleNameB.value == applied.roleNameB) roleNameB.value = duelConfig.roleNameB
        if (personaA.value == applied.personaA) personaA.value = duelConfig.personaA
        if (personaB.value == applied.personaB) personaB.value = duelConfig.personaB
        if (avatarA.value == applied.avatarA) avatarA.value = duelConfig.avatarA
        if (avatarB.value == applied.avatarB) avatarB.value = duelConfig.avatarB
        if (maxRounds.intValue == applied.maxRounds) maxRounds.intValue = duelConfig.maxRounds
        if (scene.value == applied.scene) scene.value = duelConfig.scene
        lastAppliedConfig.value = duelConfig
    }

    LaunchedEffect(duelState.running) {
        if (duelState.running) return@LaunchedEffect
        snapshotFlow {
            AIDuelConfig(
                roleNameA = roleNameA.value,
                roleNameB = roleNameB.value,
                personaA = personaA.value,
                personaB = personaB.value,
                avatarA = avatarA.value,
                avatarB = avatarB.value,
                maxRounds = maxRounds.intValue,
                scene = scene.value,
                engineA = duelConfig.engineA,
                engineB = duelConfig.engineB,
                promptIdA = duelConfig.promptIdA,
                promptIdB = duelConfig.promptIdB,
                promptNameA = duelConfig.promptNameA,
                promptNameB = duelConfig.promptNameB,
                sessionState = duelConfig.sessionState,
            )
        }
            .debounce(300L)
            .drop(1)
            .distinctUntilChanged()
            .collectLatest { duelChatComponent.updateDraftConfig(it) }
    }

    // Determine whether to show inline config (empty messages & not running & not showing a replayed conversation)
    val showInlineConfig =
        messageUiModels.isEmpty() && !duelState.running && !conversation.showLastMessage

    // 交换位置：对调 A/B 的全部配置（角色 A 固定先发言，交换后即换先手）
    val onSwapRoles = {
        duelChatComponent.updateDraftConfig(
            duelConfig.copy(
                roleNameA = roleNameB.value,
                roleNameB = roleNameA.value,
                personaA = personaB.value,
                personaB = personaA.value,
                avatarA = avatarB.value,
                avatarB = avatarA.value,
                engineA = duelConfig.engineB,
                engineB = duelConfig.engineA,
                promptIdA = duelConfig.promptIdB,
                promptIdB = duelConfig.promptIdA,
                promptNameA = duelConfig.promptNameB,
                promptNameB = duelConfig.promptNameA,
            )
        )
    }

    // 清掉人设/所选提示词，回到内置默认人设；如果角色名是选提示词时自动带出的，一起还原成 A/B。
    val onResetPersona: (DuelSpeaker) -> Unit = { role ->
        val current = duelConfig
        if (role == DuelSpeaker.A) {
            val autoName = current.promptNameA.isNotBlank() &&
                roleNameA.value.trim() == current.promptNameA.trim()
            personaA.value = ""
            if (autoName) roleNameA.value = ""
            duelChatComponent.updateDraftConfig(
                current.copy(
                    personaA = "",
                    promptIdA = 0,
                    promptNameA = "",
                    roleNameA = if (autoName) "" else roleNameA.value,
                )
            )
        } else {
            val autoName = current.promptNameB.isNotBlank() &&
                roleNameB.value.trim() == current.promptNameB.trim()
            personaB.value = ""
            if (autoName) roleNameB.value = ""
            duelChatComponent.updateDraftConfig(
                current.copy(
                    personaB = "",
                    promptIdB = 0,
                    promptNameB = "",
                    roleNameB = if (autoName) "" else roleNameB.value,
                )
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        if (showInlineConfig) {
            // Inline config panel (scrollable)
            DuelInlineConfigPanel(
                modifier = Modifier.weight(1f),
                duelConfig = duelConfig,
                duelState = duelState,
                roleNameA = roleNameA,
                roleNameB = roleNameB,
                personaA = personaA,
                personaB = personaB,
                avatarA = avatarA,
                avatarB = avatarB,
                maxRounds = maxRounds,
                scene = scene,
                expandedRole = expandedRole,
                showAdvanced = showAdvanced,
                pickingModelRole = pickingModelRole,
                showModelPicker = showModelPicker,
                pickingPromptRole = pickingPromptRole,
                showPromptPicker = showPromptPicker,
                showPersonaHistoryPicker = showPersonaHistoryPicker,
                pickingPersonaHistoryRole = pickingPersonaHistoryRole,
                showRoleNameHistoryPicker = showRoleNameHistoryPicker,
                pickingRoleNameHistoryRole = pickingRoleNameHistoryRole,
                onResetPersona = onResetPersona,
                onSwapRoles = onSwapRoles,
            )
        } else {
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
                onShare = shareDuelChat,
            )
        }
        val showShare = messageUiModels.isNotEmpty() && !duelState.running
        if (duelState.hasError) {
            DuelErrorBanner(message = duelState.errorMessage)
        }
        DuelStatusBar(
            duelConfig = duelConfig,
            duelState = duelState,
            showInlineConfig = showInlineConfig,
            showShare = showShare,
            onStartDuel = {
                duelChatComponent.startDuel(
                    config = AIDuelConfig(
                        roleNameA = roleNameA.value,
                        roleNameB = roleNameB.value,
                        personaA = personaA.value,
                        personaB = personaB.value,
                        avatarA = avatarA.value,
                        avatarB = avatarB.value,
                        maxRounds = maxRounds.intValue,
                        scene = scene.value,
                        engineA = duelConfig.engineA,
                        engineB = duelConfig.engineB,
                        promptIdA = duelConfig.promptIdA,
                        promptIdB = duelConfig.promptIdB,
                        promptNameA = duelConfig.promptNameA,
                        promptNameB = duelConfig.promptNameB,
                    )
                )
            },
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

    // Picker bottom sheets (always available)
    if (!conversation.showLastMessage) {
        DuelPickerBottomSheets(
            appComponent = appComponent,
            duelChatComponent = duelChatComponent,
            duelConfig = duelConfig,
            roleNameA = roleNameA,
            roleNameB = roleNameB,
            personaA = personaA,
            personaB = personaB,
            pickingModelRole = pickingModelRole,
            showModelPicker = showModelPicker,
            pickingPromptRole = pickingPromptRole,
            showPromptPicker = showPromptPicker,
            selectedPromptGroupId = selectedPromptGroupId,
            showPersonaHistoryPicker = showPersonaHistoryPicker,
            pickingPersonaHistoryRole = pickingPersonaHistoryRole,
            showRoleNameHistoryPicker = showRoleNameHistoryPicker,
            pickingRoleNameHistoryRole = pickingRoleNameHistoryRole,
        )
    }
}

// ──────────────────────────────────────────────────────────────
//  Inline config panel — shown when no messages
// ──────────────────────────────────────────────────────────────

@Composable
private fun DuelInlineConfigPanel(
    modifier: Modifier = Modifier,
    duelConfig: AIDuelConfig,
    duelState: com.shifenmiao.ai.model.AIDuelState,
    roleNameA: MutableState<String>,
    roleNameB: MutableState<String>,
    personaA: MutableState<String>,
    personaB: MutableState<String>,
    avatarA: MutableState<String>,
    avatarB: MutableState<String>,
    maxRounds: MutableState<Int>,
    scene: MutableState<String>,
    expandedRole: MutableState<DuelSpeaker?>,
    showAdvanced: MutableState<Boolean>,
    pickingModelRole: MutableState<DuelSpeaker?>,
    showModelPicker: MutableState<Boolean>,
    pickingPromptRole: MutableState<DuelSpeaker?>,
    showPromptPicker: MutableState<Boolean>,
    showPersonaHistoryPicker: MutableState<Boolean>,
    pickingPersonaHistoryRole: MutableState<DuelSpeaker?>,
    showRoleNameHistoryPicker: MutableState<Boolean>,
    pickingRoleNameHistoryRole: MutableState<DuelSpeaker?>,
    onResetPersona: (DuelSpeaker) -> Unit,
    onSwapRoles: () -> Unit,
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = AppTheme.dimens.paddingNormal)
            .padding(top = AppTheme.dimens.paddingNormal),
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingNormal)
    ) {
        // ── Page header ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = AppTheme.dimens.paddingSmall,
                    vertical = AppTheme.dimens.paddingSmall
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(R.string.ai_duel_config_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.ai_duel_quick_start_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ── Optional scene / opening line ──
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Thin,
            shape = MaterialTheme.shapes.medium,
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppTheme.dimens.paddingNormal),
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall)
            ) {
                Text(
                    text = stringResource(R.string.ai_duel_scene_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                GlassOutlinedTextField(
                    value = scene.value,
                    onValueChange = { scene.value = it.take(SCENE_MAX_CHARS) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.ai_duel_scene_hint)) },
                    minLines = 1,
                    maxLines = 3,
                )
            }
        }

        // ── Role A ──
        DuelRoleSummaryCard(
            speaker = DuelSpeaker.A,
            roleName = roleNameA,
            persona = personaA,
            avatar = avatarA,
            duelConfig = duelConfig,
            expanded = expandedRole.value == DuelSpeaker.A,
            onToggle = {
                expandedRole.value = if (expandedRole.value == DuelSpeaker.A) null else DuelSpeaker.A
            },
            onResetPersona = { onResetPersona(DuelSpeaker.A) },
        )
        if (expandedRole.value == DuelSpeaker.A) {
            DuelRoleConfigSection(
                speaker = DuelSpeaker.A,
                roleName = roleNameA,
                persona = personaA,
                avatar = avatarA,
                duelConfig = duelConfig,
                duelState = duelState,
                pickingModelRole = pickingModelRole,
                showModelPicker = showModelPicker,
                pickingPromptRole = pickingPromptRole,
                showPromptPicker = showPromptPicker,
                showPersonaHistoryPicker = showPersonaHistoryPicker,
                pickingPersonaHistoryRole = pickingPersonaHistoryRole,
                showRoleNameHistoryPicker = showRoleNameHistoryPicker,
                pickingRoleNameHistoryRole = pickingRoleNameHistoryRole,
                onResetPersona = { onResetPersona(DuelSpeaker.A) },
            )
        }

        // ── Role B ──
        DuelRoleSummaryCard(
            speaker = DuelSpeaker.B,
            roleName = roleNameB,
            persona = personaB,
            avatar = avatarB,
            duelConfig = duelConfig,
            expanded = expandedRole.value == DuelSpeaker.B,
            onToggle = {
                expandedRole.value = if (expandedRole.value == DuelSpeaker.B) null else DuelSpeaker.B
            },
            onResetPersona = { onResetPersona(DuelSpeaker.B) },
        )
        if (expandedRole.value == DuelSpeaker.B) {
            DuelRoleConfigSection(
                speaker = DuelSpeaker.B,
                roleName = roleNameB,
                persona = personaB,
                avatar = avatarB,
                duelConfig = duelConfig,
                duelState = duelState,
                pickingModelRole = pickingModelRole,
                showModelPicker = showModelPicker,
                pickingPromptRole = pickingPromptRole,
                showPromptPicker = showPromptPicker,
                showPersonaHistoryPicker = showPersonaHistoryPicker,
                pickingPersonaHistoryRole = pickingPersonaHistoryRole,
                showRoleNameHistoryPicker = showRoleNameHistoryPicker,
                pickingRoleNameHistoryRole = pickingRoleNameHistoryRole,
                onResetPersona = { onResetPersona(DuelSpeaker.B) },
            )
        }

        // ── Advanced settings (collapsed by default) ──
        GlassTonalButton(
            onClick = { showAdvanced.value = !showAdvanced.value },
            modifier = Modifier.fillMaxWidth(),
            enabled = !duelState.running,
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTune,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(AppTheme.dimens.paddingSmall))
            Text(text = stringResource(R.string.ai_duel_advanced))
        }

        if (showAdvanced.value) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                style = GlassStyle.Thin,
                shape = MaterialTheme.shapes.medium,
                borderWidth = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppTheme.dimens.paddingNormal),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.ai_duel_rounds),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        GlassIconButton(
                            enabled = !duelState.running && maxRounds.value > 1,
                            onClick = { maxRounds.value = (maxRounds.value - 1).coerceAtLeast(1) },
                            showBackground = false,
                        ) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMinus,
                                contentDescription = stringResource(R.string.ai_duel_decrease_rounds),
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = maxRounds.value.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        GlassIconButton(
                            enabled = !duelState.running && maxRounds.value < 50,
                            onClick = { maxRounds.value = (maxRounds.value + 1).coerceAtMost(50) },
                            showBackground = false,
                        ) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                                contentDescription = stringResource(R.string.ai_duel_increase_rounds),
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.ai_duel_max_rounds_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ── Swap roles（角色 A 固定先发言，交换位置即换先手）──
            GlassTonalButton(
                onClick = onSwapRoles,
                enabled = !duelState.running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSwapVert,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(AppTheme.dimens.paddingSmall))
                Text(text = stringResource(R.string.ai_duel_swap_roles))
            }
        }

        Spacer(modifier = Modifier.height(AppTheme.dimens.paddingSmall))
    }
}

@Composable
private fun DuelRoleSummaryCard(
    speaker: DuelSpeaker,
    roleName: MutableState<String>,
    persona: MutableState<String>,
    avatar: MutableState<String>,
    duelConfig: AIDuelConfig,
    expanded: Boolean,
    onToggle: () -> Unit,
    onResetPersona: () -> Unit,
) {
    val roleTitle = if (speaker == DuelSpeaker.A) {
        stringResource(R.string.ai_duel_role_a)
    } else {
        stringResource(R.string.ai_duel_role_b)
    }
    val defaultPersona = stringResource(
        if (speaker == DuelSpeaker.A) {
            R.string.ai_duel_default_persona_a
        } else {
            R.string.ai_duel_default_persona_b
        }
    )
    val displayName = roleName.value.trim().ifBlank {
        stringResource(
            if (speaker == DuelSpeaker.A) R.string.ai_duel_speaker_a else R.string.ai_duel_speaker_b
        )
    }
    val engine = if (speaker == DuelSpeaker.A) duelConfig.engineA else duelConfig.engineB
    val modelName = engine?.model?.title?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.ai_duel_model_default)
    val personaPreview = persona.value.trim().ifBlank { defaultPersona }
    val isDefaultPersona = persona.value.isBlank()
    val promptName = if (speaker == DuelSpeaker.A) duelConfig.promptNameA else duelConfig.promptNameB
    val hasCustomPersona = persona.value.isNotBlank() || promptName.isNotBlank()
    val containerColor = if (speaker == DuelSpeaker.A) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val letterTint = if (speaker == DuelSpeaker.A) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !expanded) { onToggle() },
        shape = MaterialTheme.shapes.large,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppTheme.dimens.paddingNormal),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall),
            verticalAlignment = Alignment.Top
        ) {
            DuelRoleAvatar(
                avatarPath = avatar.value,
                fallbackName = displayName,
                containerColor = containerColor,
                letterTint = letterTint,
                modifier = Modifier.size(48.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = roleTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (speaker == DuelSpeaker.A) {
                        Box(
                            modifier = Modifier
                                .background(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ai_duel_first_speaker_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = modelName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isDefaultPersona) {
                        stringResource(R.string.ai_duel_default_persona_preview, personaPreview)
                    } else {
                        personaPreview
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!expanded && hasCustomPersona) {
                    GlassTextButton(
                        onClick = onResetPersona,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.ai_duel_reset_persona),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            GlassTextButton(onClick = onToggle) {
                Text(
                    text = stringResource(
                        if (expanded) R.string.ai_duel_done_editing else R.string.ai_duel_edit_role
                    )
                )
            }
        }
    }
}

@Composable
private fun DuelRoleConfigSection(
    speaker: DuelSpeaker,
    roleName: MutableState<String>,
    persona: MutableState<String>,
    avatar: MutableState<String>,
    duelConfig: AIDuelConfig,
    duelState: com.shifenmiao.ai.model.AIDuelState,
    pickingModelRole: MutableState<DuelSpeaker?>,
    showModelPicker: MutableState<Boolean>,
    pickingPromptRole: MutableState<DuelSpeaker?>,
    showPromptPicker: MutableState<Boolean>,
    showPersonaHistoryPicker: MutableState<Boolean>,
    pickingPersonaHistoryRole: MutableState<DuelSpeaker?>,
    showRoleNameHistoryPicker: MutableState<Boolean>,
    pickingRoleNameHistoryRole: MutableState<DuelSpeaker?>,
    onResetPersona: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val roleTitle = if (speaker == DuelSpeaker.A) {
        stringResource(R.string.ai_duel_role_a)
    } else {
        stringResource(R.string.ai_duel_role_b)
    }
    val roleNameLabel = if (speaker == DuelSpeaker.A) {
        stringResource(R.string.ai_duel_role_name_a_label)
    } else {
        stringResource(R.string.ai_duel_role_name_b_label)
    }
    val promptName =
        if (speaker == DuelSpeaker.A) duelConfig.promptNameA else duelConfig.promptNameB
    val engine = if (speaker == DuelSpeaker.A) duelConfig.engineA else duelConfig.engineB
    val modelDisplayName = engine?.model?.title?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.ai_duel_model_default)
    val avatarContainerColor = if (speaker == DuelSpeaker.A) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val avatarLetterTint = if (speaker == DuelSpeaker.A) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }

    // 点击头像从相册选图，压缩后存到 filesDir/duel_avatars/，路径写入 avatar 状态
    val imagePicker = rememberImagePicker(onSuccess = { uri: Uri ->
        coroutineScope.launch(Dispatchers.IO) {
            val path = saveDuelAvatar(context, uri, speaker, avatar.value)
            if (path != null) avatar.value = path
        }
    })
    // 大面积编辑提示词弹窗开关
    val showExpandEditor = remember { mutableStateOf(false) }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        borderWidth = 0.dp,
        // 卡片底色与头像同色系（A=primary / B=tertiary），玻璃效果调淡
        colors = CardDefaults.cardColors(containerColor = avatarContainerColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppTheme.dimens.paddingNormal),
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall)
        ) {
            // ── Card header: 头像 + 角色标题（A 卡带“先发言”标记）──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DuelRoleAvatar(
                    avatarPath = avatar.value,
                    fallbackName = roleName.value.trim().ifBlank {
                        stringResource(
                            if (speaker == DuelSpeaker.A) {
                                R.string.ai_duel_speaker_a
                            } else {
                                R.string.ai_duel_speaker_b
                            }
                        )
                    },
                    containerColor = avatarContainerColor,
                    letterTint = avatarLetterTint,
                    modifier = Modifier
                        .size(56.dp)
                        .clickable(enabled = !duelState.running) { imagePicker.pickImage() }
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = roleTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (speaker == DuelSpeaker.A) {
                        Box(
                            modifier = Modifier
                                .background(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ai_duel_first_speaker_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                GlassTextButton(
                    enabled = !duelState.running,
                    onClick = {
                        pickingPromptRole.value = speaker
                        showPromptPicker.value = true
                    }
                ) {
                    Text(
                        text = stringResource(R.string.ai_duel_choose_prompt),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // ── Role name ──
            GlassOutlinedTextField(
                value = roleName.value,
                onValueChange = { roleName.value = it },
                enabled = !duelState.running,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(roleNameLabel) },
                placeholder = { Text(stringResource(R.string.ai_duel_role_name_optional_hint)) },
                trailingIcon = {
                    GlassIconButton(
                        enabled = !duelState.running,
                        onClick = {
                            pickingRoleNameHistoryRole.value = speaker
                            showRoleNameHistoryPicker.value = true
                        },
                        showBackground = false,
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
                            contentDescription = stringResource(R.string.ai_duel_choose_history_role_name),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                singleLine = true,
            )

            // ── Model selection row ──
            GlassSurface(
                onClick = {
                    if (!duelState.running) {
                        pickingModelRole.value = speaker
                        showModelPicker.value = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !duelState.running,
                style = GlassStyle.Thin,
                shape = MaterialTheme.shapes.medium,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = AppTheme.dimens.paddingNormal,
                            vertical = 14.dp
                        ),
                    horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTune,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.ai_duel_model_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = modelDisplayName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ── Persona / prompt: 标签行（历史入口）──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ai_duel_persona_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                GlassIconButton(
                    enabled = !duelState.running,
                    onClick = {
                        pickingPersonaHistoryRole.value = speaker
                        showPersonaHistoryPicker.value = true
                    },
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
                        contentDescription = stringResource(R.string.ai_duel_choose_history_prompt),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (persona.value.isNotBlank() || promptName.isNotBlank()) {
                    GlassTextButton(
                        onClick = onResetPersona,
                        enabled = !duelState.running,
                    ) {
                        Text(
                            text = stringResource(R.string.ai_duel_reset_persona),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            // ── Persona / prompt: 输入框 ──
            GlassOutlinedTextField(
                value = persona.value,
                onValueChange = { persona.value = it.take(PERSONA_MAX_CHARS) },
                enabled = !duelState.running,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.ai_duel_persona_hint)) },
                minLines = 3,
                maxLines = 5,
            )
            Text(
                text = stringResource(R.string.ai_duel_persona_optional_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // ── 已选提示词 + 字数统计 + 放大编辑：独立一行，两端与输入框边缘对齐 ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (promptName.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.ai_duel_selected_prompt, promptName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(
                        R.string.ai_duel_persona_counter,
                        persona.value.length,
                        PERSONA_MAX_CHARS
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Fullscreen,
                    contentDescription = stringResource(R.string.edit_prompt),
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(16.dp)
                        // 图标字形在 24dp 视口内自带约 2dp 右内边距，右移补偿使其视觉右缘与输入框右边框贴齐
                        .offset(x = 1.5.dp)
                        .clickable(enabled = !duelState.running) {
                            showExpandEditor.value = true
                        },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // 大面积查看/编辑提示词弹窗
    if (showExpandEditor.value) {
        DuelPersonaExpandEditorDialog(
            roleTitle = roleTitle,
            persona = persona,
            onDismiss = { showExpandEditor.value = false }
        )
    }
}

// 全屏提示词编辑弹窗：更大面积查看和编辑当前角色的提示词
@Composable
private fun DuelPersonaExpandEditorDialog(
    roleTitle: String,
    persona: MutableState<String>,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // 不透明背景，避免下层聊天内容透过来干扰编辑
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(AppTheme.dimens.paddingNormal)
                // 同聊天输入：IME 与导航栏取并集，避免键盘打开时多出导航栏高度
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppTheme.dimens.paddingNormal),
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.paddingSmall)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.edit_prompt) + " · " + roleTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = stringResource(
                            R.string.ai_duel_persona_counter,
                            persona.value.length,
                            PERSONA_MAX_CHARS
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GlassOutlinedTextField(
                    value = persona.value,
                    onValueChange = { persona.value = it.take(PERSONA_MAX_CHARS) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    placeholder = { Text(stringResource(R.string.ai_duel_persona_hint)) },
                )
                GlassTonalButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.done))
                }
            }
        }
    }
}

// 角色头像：已设置头像文件则圆形裁剪显示图片，否则回退首字母 LetterIcon
@Composable
private fun DuelRoleAvatar(
    avatarPath: String,
    fallbackName: String,
    containerColor: Color,
    letterTint: Color,
    modifier: Modifier = Modifier,
) {
    val avatarFile = remember(avatarPath) {
        avatarPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(color = containerColor, shape = CircleShape)
    ) {
        if (avatarFile != null) {
            AsyncImage(
                model = avatarFile,
                contentDescription = fallbackName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LetterIcon(
                name = fallbackName,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                tint = letterTint.copy(0.12f),
                showOutline = false
            )
        }
    }
}

// 把选中的头像图压缩（最长边 ≤512px JPEG）保存到 filesDir/duel_avatars/，返回绝对路径；失败返回 null
private fun saveDuelAvatar(
    context: Context,
    uri: Uri,
    speaker: DuelSpeaker,
    oldPath: String
): String? {
    return runCatching {
        val source = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input)
        } ?: return null
        val longestSide = maxOf(source.width, source.height)
        val bitmap = if (longestSide > AVATAR_MAX_SIZE_PX) {
            val scale = AVATAR_MAX_SIZE_PX.toFloat() / longestSide
            Bitmap.createScaledBitmap(
                source,
                (source.width * scale).toInt().coerceAtLeast(1),
                (source.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            source
        }
        val dir = File(context.filesDir, "duel_avatars").apply { mkdirs() }
        // 文件名带时间戳，避免 Coil 按路径命中旧缓存；替换后尽力删除旧文件
        val file = File(dir, "avatar_${speaker.name.lowercase()}_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        if (oldPath.isNotBlank() && oldPath != file.absolutePath) {
            runCatching { File(oldPath).delete() }
        }
        file.absolutePath
    }.getOrNull()
}

// ────────────────────────────���─────────────────────────────────
//  Status bar — fixed at bottom
// ──────────────────────────────────────────────────────────────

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
    showInlineConfig: Boolean,
    showShare: Boolean,
    onStartDuel: () -> Unit,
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

        showInlineConfig -> ""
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
        borderWidth = 0.5.dp,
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
                    !showInlineConfig &&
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
                        showInlineConfig -> onStartDuel
                        else -> onResume
                    },
                ) {
                    Text(
                        text = when {
                            duelState.hasError -> stringResource(R.string.ai_duel_retry)
                            duelState.running && duelState.pauseRequested ->
                                stringResource(R.string.ai_duel_pausing)
                            duelState.running -> stringResource(R.string.ai_duel_pause)
                            showInlineConfig -> stringResource(R.string.ai_duel_start)
                            else -> stringResource(R.string.ai_duel_resume)
                        }
                    )
                }
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────
//  Picker bottom sheets (model, prompt, history)
// ──────────────────────────────────────────────────────────────

@Composable
private fun DuelPickerBottomSheets(
    appComponent: AppComponent,
    duelChatComponent: AIDuelChatComponent,
    duelConfig: AIDuelConfig,
    roleNameA: MutableState<String>,
    roleNameB: MutableState<String>,
    personaA: MutableState<String>,
    personaB: MutableState<String>,
    pickingModelRole: MutableState<DuelSpeaker?>,
    showModelPicker: MutableState<Boolean>,
    pickingPromptRole: MutableState<DuelSpeaker?>,
    showPromptPicker: MutableState<Boolean>,
    selectedPromptGroupId: MutableState<Int>,
    showPersonaHistoryPicker: MutableState<Boolean>,
    pickingPersonaHistoryRole: MutableState<DuelSpeaker?>,
    showRoleNameHistoryPicker: MutableState<Boolean>,
    pickingRoleNameHistoryRole: MutableState<DuelSpeaker?>,
) {
    val onNavigate = LocalOnNavigate.current
    val modelRole = pickingModelRole.value ?: DuelSpeaker.A
    val selectedEngine = if (modelRole == DuelSpeaker.A) duelConfig.engineA else duelConfig.engineB
    val selectedEngineName = selectedEngine?.identityKey().orEmpty()
    val selectedModelName = selectedEngine?.model?.name.orEmpty()
    val allEngines by duelChatComponent.allEngines.collectAsState()
    val modelsByProvider by duelChatComponent.modelsByProvider.collectAsState()
    AIModelsPickerBottomSheet(
        visible = showModelPicker.value,
        allEngines = allEngines,
        modelsByProvider = modelsByProvider,
        selectedEngineName = selectedEngineName,
        selectedModelName = selectedModelName,
        onSelected = { engine, _ ->
            val updated = if (modelRole == DuelSpeaker.A) {
                duelConfig.copy(engineA = engine)
            } else {
                duelConfig.copy(engineB = engine)
            }
            duelChatComponent.updateDraftConfig(updated)
            showModelPicker.value = false
            pickingModelRole.value = null
        },
        onDismiss = {
            showModelPicker.value = false
            pickingModelRole.value = null
        }
    )

    val promptCategories by duelChatComponent.promptCategories.collectAsState()
    val prompts by duelChatComponent.promptListFlow(selectedPromptGroupId.value)
        .collectAsState(initial = emptyList())

    val personaHistoryItems = remember { mutableStateOf<List<String>>(emptyList()) }
    val roleNameHistoryItems = remember { mutableStateOf<List<String>>(emptyList()) }

    BackHandler(
        enabled = showRoleNameHistoryPicker.value ||
                showPersonaHistoryPicker.value ||
                showPromptPicker.value ||
                showModelPicker.value
    ) {
        when {
            showRoleNameHistoryPicker.value -> {
                showRoleNameHistoryPicker.value = false
                pickingRoleNameHistoryRole.value = null
            }

            showPersonaHistoryPicker.value -> {
                showPersonaHistoryPicker.value = false
                pickingPersonaHistoryRole.value = null
            }

            showPromptPicker.value -> {
                showPromptPicker.value = false
                pickingPromptRole.value = null
            }

            showModelPicker.value -> {
                showModelPicker.value = false
                pickingModelRole.value = null
            }
        }
    }

    LaunchedEffect(showPersonaHistoryPicker.value, pickingPersonaHistoryRole.value) {
        if (!showPersonaHistoryPicker.value) return@LaunchedEffect
        val role = pickingPersonaHistoryRole.value ?: DuelSpeaker.A
        personaHistoryItems.value = duelChatComponent.loadPersonaHistory(role)
    }

    LaunchedEffect(showRoleNameHistoryPicker.value, pickingRoleNameHistoryRole.value) {
        if (!showRoleNameHistoryPicker.value) return@LaunchedEffect
        val role = pickingRoleNameHistoryRole.value ?: DuelSpeaker.A
        roleNameHistoryItems.value = duelChatComponent.loadRoleNameHistory(role)
    }

    AIPromptsPickerBottomSheet(
        visible = showPromptPicker.value,
        categories = promptCategories,
        selectedCategoryId = selectedPromptGroupId.value,
        prompts = prompts,
        onCategorySelected = { selectedPromptGroupId.value = it },
        onPromptSelected = { prompt ->
            val role = pickingPromptRole.value ?: DuelSpeaker.A
            val promptText = prompt.prompt ?: ""
            val promptTitle = prompt.title ?: ""
            if (role == DuelSpeaker.A) {
                personaA.value = promptText
                if (roleNameA.value.isBlank()) roleNameA.value = promptTitle
            } else {
                personaB.value = promptText
                if (roleNameB.value.isBlank()) roleNameB.value = promptTitle
            }
            duelChatComponent.applyPromptToRole(role, prompt)
            showPromptPicker.value = false
            pickingPromptRole.value = null
        },
        onCreatePrompt = {
            val targetRole = pickingPromptRole.value ?: DuelSpeaker.A
            showPromptPicker.value = false
            pickingPromptRole.value = null
            onNavigate(
                Screen.EditPromptItem(
                    onResult = { result ->
                        val prompt = result.extra?.get("promptEntity") as? PromptEntity
                        if (prompt != null) {
                            duelChatComponent.applyPromptToRole(targetRole, prompt)
                        }
                    }
                )
            )
        },
        onDismiss = {
            showPromptPicker.value = false
            pickingPromptRole.value = null
        },
    )

    val roleNameHistoryRoleText =
        if ((pickingRoleNameHistoryRole.value ?: DuelSpeaker.A) == DuelSpeaker.A) {
            stringResource(R.string.ai_duel_role_a)
        } else {
            stringResource(R.string.ai_duel_role_b)
        }
    AIDuelPersonaHistoryPickerBottomSheet(
        visible = showRoleNameHistoryPicker.value,
        title = stringResource(
            R.string.ai_duel_choose_history_role_name_title_format,
            roleNameHistoryRoleText
        ),
        items = roleNameHistoryItems.value,
        onSelected = { roleName ->
            val normalized = roleName.trim()
            val role = pickingRoleNameHistoryRole.value ?: DuelSpeaker.A
            val updated = if (role == DuelSpeaker.A) {
                roleNameA.value = normalized
                duelConfig.copy(roleNameA = normalized)
            } else {
                roleNameB.value = normalized
                duelConfig.copy(roleNameB = normalized)
            }
            duelChatComponent.updateDraftConfig(updated)
            showRoleNameHistoryPicker.value = false
            pickingRoleNameHistoryRole.value = null
        },
        onDismiss = {
            showRoleNameHistoryPicker.value = false
            pickingRoleNameHistoryRole.value = null
        }
    )

    val personaHistoryRoleText =
        if ((pickingPersonaHistoryRole.value ?: DuelSpeaker.A) == DuelSpeaker.A) {
            stringResource(R.string.ai_duel_role_a)
        } else {
            stringResource(R.string.ai_duel_role_b)
        }
    AIDuelPersonaHistoryPickerBottomSheet(
        visible = showPersonaHistoryPicker.value,
        title = stringResource(
            R.string.ai_duel_choose_history_prompt_title_format,
            personaHistoryRoleText
        ),
        items = personaHistoryItems.value,
        onSelected = { persona ->
            val role = pickingPersonaHistoryRole.value ?: DuelSpeaker.A
            val updated = if (role == DuelSpeaker.A) {
                personaA.value = persona
                duelConfig.copy(personaA = persona, promptIdA = 0, promptNameA = "")
            } else {
                personaB.value = persona
                duelConfig.copy(personaB = persona, promptIdB = 0, promptNameB = "")
            }
            duelChatComponent.updateDraftConfig(updated)
            showPersonaHistoryPicker.value = false
            pickingPersonaHistoryRole.value = null
        },
        onDismiss = {
            showPersonaHistoryPicker.value = false
            pickingPersonaHistoryRole.value = null
        }
    )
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
    onShare: () -> Unit,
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
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                state = lazyListState,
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
                    key = { _, item -> item.id }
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
                                onShare = onShare,
                            )
                        },
                        onUserVerticalSpace = { userSpace ->
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(userSpace.height)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            )
                        },
                        onUserLoading = {
                            ChatLoadingIndicator(
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        },
                        onUserReasoningContent = { reasoningContent, listener ->
                            RobotReasoningContent(
                                reasoningContent = reasoningContent.toRobotReasoningContent(),
                                codeActions = listener,
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                leftLine = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.48f)
                            )
                        },
                        onUserReasoningHeader = { reasoningHeader ->
                            RobotReasoningHeader(
                                reasoningHeader = reasoningHeader.toRobotReasoningHeader(),
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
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
                                onShare = onShare,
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
    onShare: () -> Unit,
) {
    if (!footer.showActions) {
        UserMessageFooter(footer)
        return
    }

    DuelMessageActionBar(
        message = footer.messageEntity.copy(answer = footer.messageEntity.question),
        showTokens = false,
        isHuman = true,
        duelChatComponent = duelChatComponent,
        appComponent = appComponent,
        onShare = onShare,
    )
}

@Composable
private fun DuelRobotMessageFooter(
    footer: MessageUiModel.RobotContainerFooter,
    duelChatComponent: AIDuelChatComponent,
    appComponent: AppComponent,
    onShare: () -> Unit,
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
        duelChatComponent = duelChatComponent,
        appComponent = appComponent,
        onShare = onShare,
    )
}

@Composable
private fun DuelMessageActionBar(
    message: MessageEntity,
    showTokens: Boolean,
    isHuman: Boolean,
    duelChatComponent: AIDuelChatComponent,
    appComponent: AppComponent,
    onShare: () -> Unit,
) {
    val localNavigator = LocalUrlNavigator.current
    val dataDraftHelper = LocalDataDraftHelper.current
    val noteScope = rememberCoroutineScope()
    var showAiContentReport by remember { mutableStateOf(false) }
    // 操作栏是消息卡片最后一段：底色与玻璃管线必须跟着所属消息走，
    // 否则角色 A(primaryContainer 玻璃)的消息下面会接一条中性色条，像贴错了卡片。
    val containerColor = if (isHuman) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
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
            onDelete = duelChatComponent::deleteMessage,
            onShare = { onShare() },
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
private fun DuelRobotFooter() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 15.dp)
            .height(12.dp)
            .flatGlassCardSegment(
                segment = GlassCardSegment.Bottom,
                shape = ThemeCorners(0.dp, 0.dp, OneBoxDesignSystem.mediumRadius, OneBoxDesignSystem.mediumRadius),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            )
    )
}

@Composable
private fun DuelUserMessageHeader(
    userContainerHeader: MessageUiModel.UserContainerHeader,
    avatarPath: String,
) {
    Spacer(
        modifier = Modifier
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
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
        if (showRoleAvatar) {
            Spacer(modifier = Modifier.size(8.dp))
            DuelRoleAvatar(
                avatarPath = avatarPath,
                fallbackName = userContainerHeader.modelName,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                letterTint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(32.dp)
            )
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
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            )
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(0.dp, 6.dp),
    ) {
        val showRoleAvatar = robotContainerHeader.modelSubtitle.isNotBlank()
        if (showRoleAvatar) {
            DuelRoleAvatar(
                avatarPath = avatarPath,
                fallbackName = robotContainerHeader.modelName,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                letterTint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
        }
        Column {
            Text(
                text = robotContainerHeader.modelName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
