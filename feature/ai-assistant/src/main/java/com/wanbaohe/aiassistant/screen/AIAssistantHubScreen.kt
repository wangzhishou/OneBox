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

package com.wanbaohe.aiassistant.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.robot.ActiveAssistantAvatar
import com.shifenmiao.common.robot.AssistantAvatarRegistry
import com.shifenmiao.common.robot.RobotMotion
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBuild
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompress
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFeatures
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMessage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRecordVoiceOver
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRobot
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettingsSuggest
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextCard
import com.wanbaohe.aiassistant.R
import com.wanbaohe.aiassistant.component.AIAssistantHubComponent
import com.wanbaohe.aiassistant.component.AIAssistantHubUiState
import com.wanbaohe.aiassistant.model.AIAssistantTab
import com.wanbaohe.aiassistant.model.DailyWhisper
import com.wanbaohe.aiassistant.model.WhisperMood
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassScrollEffectScope
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxGroupDivider
import com.wanbaohe.core.ui.widget.system.OneBoxLeadingIconBadge
import com.wanbaohe.core.ui.widget.system.OneBoxNumberStepperField
import com.wanbaohe.core.ui.widget.system.OneBoxSectionCard
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import kotlinx.coroutines.flow.StateFlow

@Composable
fun AIAssistantHubScreen(component: AIAssistantHubComponent) {
    val uiState by component.uiState.collectAsState()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, component) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                component.onResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BaseScreen(
        title = stringResource(R.string.ai_assistant_hub_title),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        supportGlassEffect = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                AnimatedContent(
                    targetState = uiState.selectedTab,
                    transitionSpec = {
                        val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                        (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 5 * direction })
                            .togetherWith(
                                fadeOut(tween(180)) + slideOutHorizontally(tween(260)) { -it / 5 * direction }
                            )
                    },
                    label = "ai_assistant_hub_tab",
                ) { tab ->
                    when (tab) {
                        AIAssistantTab.WHISPER -> AssistantWhisperTab(
                            uiState = uiState,
                            streamingTextFlow = component.streamingText,
                            component = component,
                        )

                        AIAssistantTab.SETTINGS -> AssistantSettingsTab(
                            component = component,
                        )
                    }
                }
            }

            AIAssistantBottomBar(
                selectedTab = uiState.selectedTab,
                onSelectTab = component::selectTab,
            )
        }
    }
}

@Composable
private fun AIAssistantBottomBar(
    selectedTab: AIAssistantTab,
    onSelectTab: (AIAssistantTab) -> Unit,
) {
    val whisperLabel = stringResource(R.string.ai_assistant_tab_whisper)
    val settingsLabel = stringResource(R.string.ai_assistant_tab_settings)
    val items = remember(whisperLabel, settingsLabel) {
        listOf(
            BottomNavItem(
                id = AIAssistantTab.WHISPER.name,
                label = whisperLabel,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic,
                contentDescription = whisperLabel,
            ),
            BottomNavItem(
                id = AIAssistantTab.SETTINGS.name,
                label = settingsLabel,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFeatures,
                contentDescription = settingsLabel,
            ),
        )
    }

    BottomNavigationBar(
        items = items,
        selectedItemId = selectedTab.name,
        onItemClick = { clicked ->
            val target = AIAssistantTab.entries.firstOrNull { it.name == clicked.id }
                ?: return@BottomNavigationBar
            onSelectTab(target)
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Tab 1：AI 物语（角色横滑换肤 + 每日一句生成与历史记录）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun AssistantWhisperTab(
    uiState: AIAssistantHubUiState,
    streamingTextFlow: StateFlow<String?>,
    component: AIAssistantHubComponent,
) {
    val listState = rememberLazyListState()

    GlassScrollEffectScope(isScrolling = listState.isScrollInProgress) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = AppTheme.dimens.pageHorizontal,
                vertical = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "hero_stage", contentType = "hero") {
                WhisperHeroCard(
                    latestWhisper = uiState.latestWhisper,
                    streamingTextFlow = streamingTextFlow,
                    isGenerating = uiState.isGenerating,
                    errorMessage = uiState.errorMessage,
                    onSelectAvatarSkin = component::selectAvatarSkin,
                    onGenerate = component::generateNewWhisper,
                    onShareCard = component::openTextCard,
                    onChatAbout = component::chatAboutWhisper,
                )
            }

            item(key = "mood_chips", contentType = "mood_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WhisperMood.entries.forEach { mood ->
                        GlassFilterChip(
                            selected = uiState.selectedMood == mood,
                            onClick = { component.selectMood(mood) },
                            label = { Text(text = stringResource(mood.labelRes)) },
                            style = GlassStyle.Regular,
                        )
                    }
                }
            }

            item(key = "history_header", contentType = "history_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            CoreR.string.ai_whisper_history_title,
                            uiState.displayedHistory.size,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassFilterChip(
                            selected = uiState.showFavoritesOnly,
                            onClick = component::toggleFavoritesFilter,
                            label = { Text(stringResource(CoreR.string.ai_whisper_filter_favorites)) },
                            style = GlassStyle.Regular,
                        )
                        if (uiState.history.any { !it.isFavorite }) {
                            GlassTextButton(onClick = component::clearNonFavoriteHistory) {
                                Text(stringResource(CoreR.string.ai_whisper_clear_non_favorites))
                            }
                        }
                    }
                }
            }

            if (uiState.displayedHistory.isEmpty()) {
                item(key = "history_empty", contentType = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (uiState.showFavoritesOnly) {
                                stringResource(CoreR.string.ai_whisper_empty_favorites)
                            } else {
                                stringResource(CoreR.string.ai_whisper_empty_all)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                items(
                    items = uiState.displayedHistory,
                    key = { it.id },
                    contentType = { "whisper_history_item" },
                ) { item ->
                    WhisperHistoryCard(
                        item = item,
                        onToggleFavorite = { component.toggleFavorite(item.id) },
                        onChatAbout = { component.chatAboutWhisper(item) },
                        onShareCard = { component.openTextCard(item) },
                        onDelete = { component.deleteWhisper(item.id) },
                    )
                }
            }

            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Tab 2：设置（悬浮助手显示/跨 App 悬浮窗/摇一摇 + 原 AI 功能开关全部配置）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun AssistantSettingsTab(
    component: AIAssistantHubComponent,
) {
    val isDisableRobot by component.isDisableRobot.collectAsState()
    val isSystemRobotRunning by component.isSystemFloatingRobotRunning.collectAsState()
    val hasOverlayPermission by component.hasOverlayPermission.collectAsState()
    val isShakeToWakeEnabled by component.isShakeToWakeEnabled.collectAsState()
    val isConversationTitleSummaryEnabled by component.isConversationTitleSummaryEnabled.collectAsState()
    val isExpandedReasoningChat by component.isExpandedReasoningChat.collectAsState()
    val isExpandedPrompt by component.isExpandedPrompt.collectAsState()
    val isExpandedToolCall by component.isExpandedToolCall.collectAsState()
    val maxAgentIterations by component.maxAgentIterations.collectAsState()
    val isContextCompactionEnabled by component.isContextCompactionEnabled.collectAsState()
    val scrollState = rememberScrollState()

    GlassScrollEffectScope(isScrolling = scrollState.isScrollInProgress) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = OneBoxDesignSystem.screenPadding),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.blockSpacing),
        ) {
            Spacer(modifier = Modifier.height(OneBoxDesignSystem.microSpacing))

            // 1. 悬浮助手控制：App 内显示 / 跨 App 悬浮窗（互斥） / 摇一摇
            OneBoxSectionCard {
                OneBoxSectionHeader(
                    title = stringResource(R.string.ai_assistant_robot_section_title),
                    supporting = stringResource(R.string.ai_assistant_robot_section_desc),
                )
                AssistantToggleRow(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRobot,
                    title = stringResource(R.string.ai_assistant_show_robot_title),
                    description = stringResource(R.string.ai_assistant_show_robot_desc),
                    checked = !isDisableRobot && !isSystemRobotRunning,
                    onCheckedChange = component::updateShowFloatingRobot,
                )
                if (component.isSystemFloatingRobotSupported) {
                    OneBoxGroupDivider()
                    AssistantToggleRow(
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFeatures,
                        title = stringResource(CoreR.string.ai_assistant_system_robot_title),
                        description = if (hasOverlayPermission) {
                            stringResource(CoreR.string.ai_assistant_system_robot_desc)
                        } else {
                            stringResource(CoreR.string.ai_assistant_system_robot_need_permission)
                        },
                        checked = isSystemRobotRunning,
                        onCheckedChange = component::updateSystemFloatingRobot,
                    )
                }
                OneBoxGroupDivider()
                AssistantToggleRow(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic,
                    title = stringResource(R.string.ai_assistant_shake_wake_title),
                    description = stringResource(R.string.ai_assistant_shake_wake_desc),
                    checked = isShakeToWakeEnabled,
                    onCheckedChange = component::updateShakeToWakeEnabled,
                )
            }

            // 2. 对话偏好开关（原 AI 功能开关）
            OneBoxSectionCard {
                OneBoxSectionHeader(
                    title = stringResource(R.string.ai_assistant_toggle_section_title),
                    supporting = stringResource(R.string.ai_assistant_toggle_section_desc),
                )
                AssistantToggleRow(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRobot,
                    title = stringResource(R.string.ai_assistant_title_summary_toggle_title),
                    description = stringResource(R.string.ai_assistant_title_summary_toggle_desc),
                    checked = isConversationTitleSummaryEnabled,
                    onCheckedChange = component::updateConversationTitleSummaryEnabled,
                )
                OneBoxGroupDivider()
                AssistantToggleRow(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRecordVoiceOver,
                    title = stringResource(R.string.ai_assistant_reasoning_expand_toggle_title),
                    description = stringResource(R.string.ai_assistant_reasoning_expand_toggle_desc),
                    checked = isExpandedReasoningChat,
                    onCheckedChange = component::updateExpandedReasoningChat,
                )
                OneBoxGroupDivider()
                AssistantToggleRow(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMessage,
                    title = stringResource(R.string.ai_assistant_prompt_expand_toggle_title),
                    description = stringResource(R.string.ai_assistant_prompt_expand_toggle_desc),
                    checked = isExpandedPrompt,
                    onCheckedChange = component::updateExpandedPrompt,
                )
                OneBoxGroupDivider()
                AssistantToggleRow(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBuild,
                    title = stringResource(R.string.ai_assistant_tool_call_expand_toggle_title),
                    description = stringResource(R.string.ai_assistant_tool_call_expand_toggle_desc),
                    checked = isExpandedToolCall,
                    onCheckedChange = component::updateExpandedToolCall,
                )
            }

            // 3. Agent 执行配置
            OneBoxSectionCard {
                OneBoxSectionHeader(
                    title = stringResource(R.string.ai_assistant_agent_section_title),
                    supporting = stringResource(R.string.ai_assistant_agent_section_desc),
                )
                AssistantStepperRow(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettingsSuggest,
                    title = stringResource(R.string.ai_assistant_max_iterations_title),
                    description = stringResource(
                        R.string.ai_assistant_max_iterations_desc,
                        component.maxAgentIterationsRange.first,
                        component.maxAgentIterationsRange.last,
                    ),
                    value = maxAgentIterations,
                    valueRange = component.maxAgentIterationsRange,
                    onValueChange = component::updateMaxAgentIterations,
                    decrementContentDescription = stringResource(
                        R.string.ai_assistant_max_iterations_decrement
                    ),
                    incrementContentDescription = stringResource(
                        R.string.ai_assistant_max_iterations_increment
                    ),
                )
                OneBoxGroupDivider()
                AssistantToggleRow(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCompress,
                    title = stringResource(R.string.ai_assistant_context_compaction_toggle_title),
                    description = stringResource(R.string.ai_assistant_context_compaction_toggle_desc),
                    checked = isContextCompactionEnabled,
                    onCheckedChange = component::updateContextCompactionEnabled,
                )
            }

            Spacer(modifier = Modifier.height(OneBoxDesignSystem.sectionSpacing))
        }
    }
}

@Composable
private fun AssistantToggleRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneBoxLeadingIconBadge(icon = icon)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.microSpacing),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        GlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            thumbContent = {
                if (checked) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            },
            colors = AppTheme.colors.switchColors(),
        )
    }
}

@Composable
private fun AssistantStepperRow(
    icon: ImageVector,
    title: String,
    description: String,
    value: Int,
    valueRange: IntRange,
    onValueChange: (Int) -> Unit,
    decrementContentDescription: String,
    incrementContentDescription: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneBoxLeadingIconBadge(icon = icon)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.microSpacing),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OneBoxNumberStepperField(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            decrementContentDescription = decrementContentDescription,
            incrementContentDescription = incrementContentDescription,
        )
    }
}

@Composable
private fun WhisperHeroCard(
    latestWhisper: DailyWhisper?,
    streamingTextFlow: StateFlow<String?>,
    isGenerating: Boolean,
    errorMessage: String?,
    onSelectAvatarSkin: (String) -> Unit,
    onGenerate: () -> Unit,
    onShareCard: (DailyWhisper) -> Unit,
    onChatAbout: (DailyWhisper) -> Unit,
) {
    val avatars = remember { AssistantAvatarRegistry.all() }
    val initialIndex = remember(avatars) {
        avatars.indexOfFirst { it.id == AssistantAvatarRegistry.activeRenderer.id }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { avatars.size },
    )

    // 左右滑动停稳后立即切换全局助手皮肤
    LaunchedEffect(pagerState, avatars) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val selected = avatars.getOrNull(page) ?: return@collect
            if (selected.id != AssistantAvatarRegistry.activeRenderer.id) {
                onSelectAvatarSkin(selected.id)
            }
        }
    }

    val avatarMotion = when {
        isGenerating -> RobotMotion.Streaming
        latestWhisper != null -> RobotMotion.Waving
        else -> RobotMotion.Idle
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        style = GlassStyle.Regular,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp),
            ) { page ->
                val renderer = avatars[page]
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    ActiveAssistantAvatar(
                        motion = if (page == pagerState.currentPage) avatarMotion else RobotMotion.Idle,
                        renderer = renderer,
                        modifier = Modifier.size(116.dp),
                    )
                }
            }

            if (avatars.size > 1) {
                val activeAvatar = avatars.getOrNull(pagerState.currentPage)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    avatars.forEachIndexed { index, _ ->
                        val isSelected = index == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (isSelected) 18.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                        )
                    }
                }
                if (activeAvatar != null) {
                    Text(
                        text = stringResource(activeAvatar.displayNameRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            WhisperHeroMessageText(
                streamingTextFlow = streamingTextFlow,
                isGenerating = isGenerating,
                latestWhisper = latestWhisper,
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassTonalButton(
                    onClick = onGenerate,
                    enabled = !isGenerating,
                    shape = ThemeCorners(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = GlassStyle.Medium,
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                    Text(
                        text = if (latestWhisper == null) {
                            stringResource(CoreR.string.ai_whisper_action_first)
                        } else {
                            stringResource(CoreR.string.ai_whisper_action_more)
                        },
                    )
                }

                if (latestWhisper != null && !isGenerating) {
                    IconButton(onClick = { onChatAbout(latestWhisper) }) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiChat,
                            contentDescription = stringResource(CoreR.string.ai_whisper_action_chat),
                        )
                    }
                    IconButton(onClick = { onShareCard(latestWhisper) }) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTextCard,
                            contentDescription = stringResource(CoreR.string.ai_whisper_action_share_card),
                        )
                    }
                }
            }
        }
    }
}

/** 局部订阅流式文本，将 token 高频重组限制在这一段文字内部 */
@Composable
private fun WhisperHeroMessageText(
    streamingTextFlow: StateFlow<String?>,
    isGenerating: Boolean,
    latestWhisper: DailyWhisper?,
) {
    val streamingText by streamingTextFlow.collectAsState()
    val displayText = when {
        !streamingText.isNullOrBlank() -> streamingText.orEmpty()
        isGenerating -> stringResource(CoreR.string.ai_whisper_generating)
        latestWhisper != null -> latestWhisper.content
        else -> stringResource(CoreR.string.ai_whisper_placeholder)
    }

    Text(
        text = displayText,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun WhisperHistoryCard(
    item: DailyWhisper,
    onToggleFavorite: () -> Unit,
    onChatAbout: () -> Unit,
    onShareCard: () -> Unit,
    onDelete: () -> Unit,
) {
    val resolvedMood = remember(item.moodTag) { WhisperMood.fromStoredTag(item.moodTag) }
    val moodDisplayLabel = resolvedMood?.let { stringResource(it.labelRes) } ?: item.moodTag

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        style = GlassStyle.Thin,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = moodDisplayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                    Text(
                        text = item.dateKey,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = stringResource(CoreR.string.ai_whisper_action_favorite),
                            tint = if (item.isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onChatAbout, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiChat,
                            contentDescription = stringResource(CoreR.string.ai_whisper_action_chat),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onShareCard, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTextCard,
                            contentDescription = stringResource(CoreR.string.ai_whisper_action_share_card),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(CoreR.string.ai_whisper_action_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
