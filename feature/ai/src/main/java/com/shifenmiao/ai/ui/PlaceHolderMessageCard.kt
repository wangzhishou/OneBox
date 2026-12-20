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

package com.shifenmiao.ai.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanbaohe.markdown.OneBoxMarkdown
import com.shifenmiao.ai.component.AIChatComponent
import com.shifenmiao.ai.logic.ChatInputComponent
import com.shifenmiao.base.provider.LocalDataDraftHelper
import com.wanbaohe.base.ui.CustomChatCard
import com.wanbaohe.base.ui.card.TonalCardIcon
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.shifenmiao.base.utils.LoginUtils
import com.shifenmiao.common.components.SectionTheme
import com.shifenmiao.common.components.sectionGradient
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.core.R
import com.shifenmiao.database.data_draft.DataDraftHelper
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.Source
import com.shifenmiao.model.ai.AIChatMode
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.ai.resolveChatMode
import com.shifenmiao.model.ai.supportsChatModeSelection
import com.shifenmiao.model.remote.ChatQuickStartItem
import com.shifenmiao.model.remote.defaultChatQuickStartItems
import com.shifenmiao.model.remote.defaultChatQuickStartPrompts
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.storage.RemoteConfigStorage
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudUpload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.ScreenCallbackStatus
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.navigation.screenIconByModule
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.text.format.DateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

private const val CHAT_QUICK_START_VISIBLE_COUNT = 4
private const val CHAT_QUICK_START_REFRESH_THRESHOLD = 8
private const val QUICK_START_STAGGER_DELAY_MILLIS = 45L
private val QuickStartCardIconTextGap = 8.dp
private val QuickStartCardMinWidth = 152.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaceHolderMessageCard(
    conversation: Conversation,
    onSuggestionClick: (String) -> Unit = {},
    onPushToRemote: () -> Unit = {},
    appComponent: AppComponent,
    aiChatComponent: AIChatComponent,
    chatInputComponent: ChatInputComponent
) {
    val currentAIModel = appComponent.aiEngineManager.currentAIModel.collectAsState().value
    val chatMode by aiChatComponent.chatMode.collectAsState()
    val chatUIState by aiChatComponent.chatUIState.collectAsState()
    val promptCardState = aiChatComponent.promptCardState.collectAsState().value
    val promptBadgeLabel = if (promptCardState.isSystemPrompt) {
        stringResource(R.string.ai_prompt_badge_system)
    } else {
        null
    }
    when (conversation.entryType) {
        AIConversationEntryType.DUEL -> {
            CustomChatCard(
                isHuman = false,
                showAvatar = false
            ) {
                Column(
                    modifier = Modifier.padding(AppTheme.dimens.paddingNormal),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spaceSmall)
                ) {
                    Text(
                        text = stringResource(id = R.string.ai_duel_placeholder_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = AppTheme.colors.getPrimaryTextColor()
                    )
                    Text(
                        text = stringResource(id = R.string.ai_duel_placeholder_content),
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppTheme.colors.getPrimaryTextColor()
                    )
                    Spacer(modifier = Modifier.height(AppTheme.dimens.spaceNormal))
                    ChatSessionStatusBar(
                        currentModelTitle = currentAIModel.title.ifBlank { currentAIModel.name },
                        onModelClick = { chatInputComponent.showModelPicker() },
                    )
                }
            }
        }

        AIConversationEntryType.PROMPT -> {
            PromptWorkCard(
                message = conversation.prompt,
                promptId = conversation.promptId,
                promptBadgeLabel = promptBadgeLabel,
                updatedAtMillis = promptCardState.updatedAtMillis,
                isEditable = !promptCardState.isSystemPrompt &&
                        (promptCardState.source != Source.REMOTE || LoginUtils.isAdmin()),
                onPushToRemote = onPushToRemote,
                onPromptSaved = aiChatComponent::reloadEditedPrompt,
                emptyStateText = if (conversation.promptId != null) {
                    stringResource(R.string.ai_prompt_placeholder_loading_desc)
                } else {
                    stringResource(R.string.ai_prompt_placeholder_missing_desc)
                }
            )
        }

        else -> {
            // 外层 LazyColumn 的 contentPadding 已提供 pageHorizontal 水平边距(与标题栏/输入框一致),
            // 这里只保留垂直 padding,水平不再叠加,避免卡片比消息流内缩一档。
            // 欢迎卡、模式选择、快捷开始是同级内容块,间距只由这一层的 contentGap 负责。
            Column(
                modifier = Modifier.padding(vertical = AppTheme.dimens.paddingNormal),
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.contentGap)
            ) {
                // 欢迎语保留中性底，与下方轮换配色的快捷卡片区分。
                val greetingTint = sectionGradient(SectionTheme.SURFACE)
                val greetingContentColor = tintedGlassContentColor(greetingTint)
                GlassCard(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = greetingTint)
                ) {
                    Column(
                        modifier = Modifier.padding(AppTheme.dimens.cardContentPadding),
                        verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spaceSmall)
                    ) {
                        // 机器人图标独占一行: 标题里 12/14 语言自带 👋 emoji,
                        // 同行放图标会显得重复,长标题还会把 emoji 挤到下一行落单
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiChat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = stringResource(id = R.string.ai_chat_placeholder_title),
                            style = MaterialTheme.typography.titleSmallEmphasized,
                            color = greetingContentColor
                        )
                        Text(
                            text = stringResource(id = R.string.ai_chat_placeholder_content),
                            style = MaterialTheme.typography.bodyMedium,
                            color = greetingContentColor
                        )
                    }
                }

                if (conversation.supportsChatModeSelection()) {
                    ChatModeSelector(
                        currentMode = chatMode,
                        onModeSelected = aiChatComponent::setChatMode,
                        enabled = !chatUIState.chatActive,
                    )
                }

                val motionScheme = MaterialTheme.motionScheme
                AnimatedVisibility(
                    visible = conversation.resolveChatMode(chatMode) != AIChatMode.CHAT,
                    enter = fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) +
                        expandVertically(animationSpec = motionScheme.defaultSpatialSpec()),
                    exit = fadeOut(animationSpec = motionScheme.fastEffectsSpec()) +
                        shrinkVertically(animationSpec = motionScheme.fastSpatialSpec()),
                ) {
                    ChatQuickStartSection(
                        onSuggestionClick = onSuggestionClick
                    )
                }
            }
        }
    }
}

@Composable
private fun PromptWorkCard(
    message: String,
    promptId: Int?,
    promptBadgeLabel: String?,
    updatedAtMillis: Long?,
    isEditable: Boolean,
    onPromptSaved: (previousPromptId: Int, savedPromptId: Int) -> Unit,
    onPushToRemote: () -> Unit = {},
    emptyStateText: String,
) {
    val onNavigate = LocalOnNavigate.current
    val dataDraftHelper: DataDraftHelper = LocalDataDraftHelper.current
    val coroutineScope = rememberCoroutineScope()
    val expanded by AppSharedStorage.isExpandedPrompt.collectAsState()
    val toggleExpanded: () -> Unit = {
        if (message.isNotBlank()) {
            AppSharedStorage.saveIsExpandedPrompt(!expanded)
        }
    }
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val updatedAtText = remember(updatedAtMillis, locale) {
        updatedAtMillis?.takeIf { it > 0L }?.let { formatPromptUpdatedAt(it, locale) }
    }
    val collapsedMaxHeight = LocalWindowInfo.current.containerDpSize.height / 2

    CustomChatCard(
        isHuman = false,
        showAvatar = false,
        onClick = toggleExpanded
    ) {
        Column(
            modifier = Modifier
                .padding(AppTheme.dimens.paddingNormal)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spaceSmall)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (promptBadgeLabel != null) {
                    Text(
                        text = promptBadgeLabel,
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (updatedAtText != null) {
                    Text(
                        text = updatedAtText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (isEditable && promptId != null) {
                    CardActionIcon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.edit),
                        onClick = {
                            coroutineScope.launch {
                                // 历史 AI 草稿可能是结构化 JSON，编辑已保存提示词时直接按 ID 加载。
                                val draftId = dataDraftHelper.createDraft(
                                    draftType = ListItemType.PROMPT.id,
                                    relatedEntityId = promptId,
                                )
                                onNavigate(Screen.EditPromptItem(draftId = draftId, onResult = { result ->
                                    if (result.status == ScreenCallbackStatus.SAVED) {
                                        val savedPromptId = result.extra?.get("promptId") as? Int ?: promptId
                                        onPromptSaved(promptId, savedPromptId)
                                    }
                                }))
                            }
                        }
                    )
                }
                val showPushButton = LoginUtils.isAdmin()
                if (showPushButton && promptId != null) {
                    CardActionIcon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCloudUpload,
                        contentDescription = stringResource(R.string.prompt_push_to_remote),
                        onClick = onPushToRemote
                    )
                }
            }

            if (message.isBlank()) {
                Text(
                    text = emptyStateText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.getPrimaryTextColor()
                )
            } else {
                if (expanded) {
                    OneBoxMarkdown(markdown = message, enableScroll = false)
                } else {
                    val previewScrollState = rememberScrollState()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = collapsedMaxHeight)
                    ) {
                        Column(
                            modifier = Modifier.verticalScroll(
                                state = previewScrollState,
                                enabled = false
                            )
                        ) {
                            OneBoxMarkdown(markdown = message, enableScroll = false)
                        }
                        if (previewScrollState.maxValue > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                MaterialTheme.colorScheme.surfaceContainer
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)
                ) {
                    CardActionIcon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.copy),
                        onClick = { Clipboard.copy(message) }
                    )
                    CardActionIcon(
                        imageVector = if (expanded) com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandLess else com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
                        contentDescription = stringResource(
                            if (expanded) R.string.ai_reasoning_collapse else R.string.create_ai_agent_expand
                        ),
                        iconSize = 22.dp,
                        onClick = toggleExpanded
                    )
                }
            }
        }
    }
}

@Composable
private fun CardActionIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    iconSize: Dp = 18.dp,
    onClick: () -> Unit
) {
    GlassIconButton(
        onClick = onClick,
        modifier = modifier,
        showBackground = false,
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(iconSize)
        )
    }
}

private fun formatPromptUpdatedAt(timestamp: Long, locale: Locale): String {
    val pattern = DateFormat.getBestDateTimePattern(locale, "MMddHHmm")
    return Instant.ofEpochMilli(timestamp)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(pattern, locale))
}


@Composable
private fun ChatSessionStatusBar(
    currentModelTitle: String,
    onModelClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 0.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatusCapsule(
            modifier = Modifier.weight(1f),
            title = "",
            value = currentModelTitle,
            onClick = onModelClick
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatQuickStartSection(
    onSuggestionClick: (String) -> Unit
) {
    val remoteConfig = RemoteConfigStorage.getRemoteConfig()
    val starters = remoteConfig.chatQuickStartItems.toAvailableQuickStartItems(
        fallbackPrompts = remoteConfig.chatQuickStartPrompts,
        localFallback = defaultChatQuickStartItems()
    )
    var visibleStarters by remember(starters) {
        mutableStateOf(pickQuickStartItems(starters))
    }
    var refreshNonce by rememberSaveable(starters) {
        mutableIntStateOf(0)
    }
    val motionScheme = MaterialTheme.motionScheme
    val refreshRotation by animateFloatAsState(
        targetValue = refreshNonce * 180f,
        animationSpec = motionScheme.defaultSpatialSpec(),
        label = "ChatQuickStartRefreshRotation"
    )
    val showRefreshButton = starters.size > CHAT_QUICK_START_REFRESH_THRESHOLD
    val cardGap = AppTheme.dimens.contentGap
    val minCardWidth = QuickStartCardMinWidth * LocalDensity.current.fontScale.coerceAtLeast(1f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TonalCardPaletteDefaults.contentSpacing)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.ai_chat_quick_start_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (showRefreshButton) {
                GlassIconButton(
                    onClick = {
                        visibleStarters = pickQuickStartItems(
                            items = starters,
                            previous = visibleStarters
                        )
                        refreshNonce += 1
                    },
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.see_random),
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = refreshRotation },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        AnimatedContent(
            targetState = refreshNonce,
            transitionSpec = {
                // 新一轮卡片的入场动画由各项自身交错完成,这里只负责旧一轮的退出
                EnterTransition.None togetherWith (
                    fadeOut(animationSpec = motionScheme.fastEffectsSpec()) +
                        scaleOut(animationSpec = motionScheme.fastSpatialSpec(), targetScale = 0.96f)
                )
            },
            label = "ChatQuickStartSwitcher"
        ) { refreshRound ->
            val displayedStarters = remember(refreshRound, visibleStarters) {
                visibleStarters
            }
            val entranceSpec = motionScheme.defaultSpatialSpec<Float>()
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= minCardWidth * 2 + cardGap) 2 else 1
                Column(verticalArrangement = Arrangement.spacedBy(cardGap)) {
                    displayedStarters.chunked(columns).forEachIndexed { rowIndex, rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(cardGap)
                        ) {
                            rowItems.forEachIndexed { columnIndex, item ->
                                key(refreshRound, item.text) {
                                    val itemIndex = rowIndex * columns + columnIndex
                                    val entranceProgress = remember { Animatable(0f) }
                                    LaunchedEffect(Unit) {
                                        delay((QUICK_START_STAGGER_DELAY_MILLIS * itemIndex).milliseconds)
                                        entranceProgress.animateTo(
                                            targetValue = 1f,
                                            animationSpec = entranceSpec
                                        )
                                    }
                                    ChatQuickStartCard(
                                        item = item,
                                        themeIndex = itemIndex,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .graphicsLayer {
                                                alpha = entranceProgress.value
                                                val scale = 0.92f + 0.08f * entranceProgress.value
                                                scaleX = scale
                                                scaleY = scale
                                                translationY =
                                                    (1f - entranceProgress.value) * 12.dp.toPx()
                                            },
                                        onClick = { onSuggestionClick(item.text) }
                                    )
                                }
                            }
                            if (rowItems.size < columns) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatQuickStartCard(
    item: ChatQuickStartItem,
    themeIndex: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val moduleIcon = remember(item.module) { screenIconByModule(item.module) }
    val palette = TonalCardPaletteDefaults.forIndex(themeIndex)
    GlassCard(
        onClick = onClick,
        modifier = modifier,
        shape = TonalCardPaletteDefaults.shape,
        style = TonalCardPaletteDefaults.containerStyle,
        colors = CardDefaults.cardColors(
            containerColor = palette.containerColor,
            contentColor = palette.titleColor,
        ),
    ) {
        // 图标独占一行置顶: 文案拿满卡片宽度,长文案少折行;
        // 同行图标不再随文案长度上下漂移,网格阅读起点对齐
        Column(
            modifier = Modifier.padding(TonalCardPaletteDefaults.contentPadding),
            verticalArrangement = Arrangement.spacedBy(QuickStartCardIconTextGap)
        ) {
            TonalCardIcon(palette) { iconModifier, tint ->
                Icon(
                    imageVector = moduleIcon
                        ?: com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic,
                    contentDescription = null,
                    tint = tint,
                    modifier = iconModifier,
                )
            }
            Text(
                text = item.text,
                style = MaterialTheme.typography.bodySmall,
                color = palette.titleColor
            )
        }
    }
}

private fun List<ChatQuickStartItem>?.toAvailableQuickStartItems(
    fallbackPrompts: List<String>?,
    localFallback: List<ChatQuickStartItem>
): List<ChatQuickStartItem> {
    val normalizedItems = this.orEmpty()
        .map { it.copy(text = it.text.trim()) }
        .filter { it.text.isNotEmpty() }
        .distinct()

    if (normalizedItems.isNotEmpty()) {
        return normalizedItems
    }

    val normalizedPrompts = fallbackPrompts.toAvailableQuickStartPrompts(fallback = emptyList())
    // 旧字段的默认值就是本地化默认列表,等于默认列表说明服务端并未显式下发,
    // 此时应落到带 module 的 localFallback,否则兜底卡片永远拿不到模块图标
    val isLocalizedDefault = normalizedPrompts.isNotEmpty() &&
        normalizedPrompts == defaultChatQuickStartPrompts()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
    if (normalizedPrompts.isNotEmpty() && !isLocalizedDefault) {
        return normalizedPrompts.map { ChatQuickStartItem(text = it) }
    }

    return localFallback
        .map { it.copy(text = it.text.trim()) }
        .filter { it.text.isNotEmpty() }
        .distinct()
}

private fun List<String>?.toAvailableQuickStartPrompts(fallback: List<String>): List<String> {
    val normalizedPrompts = this.orEmpty()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()

    if (normalizedPrompts.isNotEmpty()) {
        return normalizedPrompts
    }

    return fallback
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
}

private fun pickQuickStartItems(
    items: List<ChatQuickStartItem>,
    previous: List<ChatQuickStartItem>? = null,
    visibleCount: Int = CHAT_QUICK_START_VISIBLE_COUNT
): List<ChatQuickStartItem> {
    // 候选数不超过展示槽位时，按配置原样全部展示，不丢弃也不打乱；
    // 按模块去重仅用于从更大候选池中随机抽样 visibleCount 条时避免同类撞车。
    if (items.size <= visibleCount) {
        return items
    }

    fun pickDistinctByModule(): List<ChatQuickStartItem> {
        val shuffled = items.shuffled()
        val picked = ArrayList<ChatQuickStartItem>(visibleCount)
        val seenModules = HashSet<String>(visibleCount)
        var hasGeneric = false

        for (item in shuffled) {
            if (picked.size >= visibleCount) break
            val key = item.module?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
            if (key == null) {
                if (!hasGeneric) {
                    hasGeneric = true
                    picked.add(item)
                }
            } else if (seenModules.add(key)) {
                picked.add(item)
            }
        }

        if (picked.size < visibleCount) {
            for (item in shuffled) {
                if (picked.size >= visibleCount) break
                if (item !in picked) {
                    picked.add(item)
                }
            }
        }
        return picked
    }

    var next = pickDistinctByModule()
    if (previous.isNullOrEmpty()) {
        return next
    }

    repeat(5) {
        if (next != previous) {
            return next
        }
        next = pickDistinctByModule()
    }

    return next
}

@Composable
private fun StatusCapsule(
    title: String? = null,
    value: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    GlassSurface(
        modifier = modifier,
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier
                .clip(MaterialTheme.shapes.large)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTune,
                contentDescription = null,
                tint = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
