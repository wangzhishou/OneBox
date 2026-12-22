/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.ai.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.ai.R as AiR
import com.shifenmiao.ai.component.ToolCenterUiState
import com.shifenmiao.common.ui.ai.providerAccentColor
import com.shifenmiao.common.ui.ai.providerBrandIcon
import com.shifenmiao.model.ai.AIChatMode
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiModel
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.storage.AIChatStorage
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBuild
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChatBubble
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMemory
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePsychology
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePublic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWarning
import com.wanbaohe.base.ui.icon.IconRegistry
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

/**
 * 聊天输入栏上方的紧凑运行态胶囊条：
 * 一眼展示当前模型、Chat/Agent 模式、工具/联网/思考/记忆状态，支持一键切换；
 * 当 Agent 模式下所选模型不支持 Function Calling 时，给出明确提示与切模型入口。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatRuntimeStatusBar(
    currentEngine: AiEngine,
    currentModel: AiModel,
    chatMode: AIChatMode,
    showModeToggle: Boolean,
    modeToggleEnabled: Boolean,
    isChatMode: Boolean,
    toolCenterUiState: ToolCenterUiState,
    onSwitchModel: () -> Unit,
    onToggleChatMode: () -> Unit,
    onOpenToolCenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEnableWebSearch by AIChatStorage.isEnableWebSearch.collectAsState()
    val isEnableReasoning by AIChatStorage.isEnableReasoning.collectAsState()
    val isLocalModel = currentEngine.requestProtocol == AiRequestProtocol.LOCAL_ON_DEVICE
    val supportsToolCalls = isLocalModel || currentModel.supportToolCalls
    val showUnsupportedToolsHint =
        !isChatMode && currentEngine.hasAvailableChatRoute() && !supportsToolCalls
    val motionScheme = MaterialTheme.motionScheme

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AnimatedVisibility(
            visible = showUnsupportedToolsHint,
            enter = fadeIn(motionScheme.defaultEffectsSpec()) +
                expandVertically(motionScheme.defaultSpatialSpec()),
            exit = fadeOut(motionScheme.fastEffectsSpec()) +
                shrinkVertically(motionScheme.fastSpatialSpec()),
        ) {
            UnsupportedToolsNoticeStrip(
                onSwitchModel = onSwitchModel,
                modifier = Modifier.padding(horizontal = AppTheme.dimens.pageHorizontal),
            )
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = AppTheme.dimens.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item(key = "status_model", contentType = "status_capsule") {
                val modelTitle = currentModel.title.ifBlank { currentModel.name }
                val brandIcon = providerBrandIcon(currentModel.provider.value)
                    ?: IconRegistry.resolve(currentEngine.iconName)
                    ?: Icons.Outlined.LineAiChat
                val brandTint = providerAccentColor(currentModel.provider.value)
                    ?: MaterialTheme.colorScheme.primary
                StatusCapsuleChip(
                    icon = brandIcon,
                    iconTint = brandTint,
                    label = modelTitle,
                    trailingIcon = Icons.Outlined.LineExpandMore,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    style = GlassStyle.Regular,
                    maxLabelWidth = 148.dp,
                    onClick = onSwitchModel,
                )
            }

            if (showModeToggle) {
                item(key = "status_mode", contentType = "status_capsule") {
                    val isAgent = chatMode == AIChatMode.AGENT
                    StatusCapsuleChip(
                        icon = if (isAgent) Icons.Outlined.LineAiChat else Icons.Outlined.LineChatBubble,
                        label = stringResource(
                            if (isAgent) AiR.string.ai_chat_mode_agent_title
                            else AiR.string.ai_chat_mode_chat_title
                        ),
                        containerColor = if (isAgent) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = if (isAgent) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = if (isAgent) GlassStyle.Medium else GlassStyle.Thin,
                        enabled = modeToggleEnabled,
                        onClick = onToggleChatMode,
                    )
                }
            }

            if (!isChatMode) {
                item(key = "status_tools", contentType = "status_capsule") {
                    val pinnedCount = toolCenterUiState.pinnedToolNames.size
                    val hasCustomPolicy = pinnedCount > 0 || toolCenterUiState.disabledToolNames.isNotEmpty()
                    val label = if (pinnedCount > 0) {
                        stringResource(AiR.string.ai_chat_status_tools_pinned, pinnedCount)
                    } else {
                        stringResource(AiR.string.ai_chat_status_tools_auto)
                    }
                    StatusCapsuleChip(
                        icon = Icons.Outlined.LineBuild,
                        label = label,
                        containerColor = if (hasCustomPolicy) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = if (hasCustomPolicy) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = if (hasCustomPolicy) GlassStyle.Medium else GlassStyle.Thin,
                        onClick = onOpenToolCenter,
                    )
                }
            }

            if (currentModel.canNetwork) {
                item(key = "status_web_search", contentType = "status_capsule") {
                    StatusCapsuleChip(
                        icon = Icons.Outlined.LinePublic,
                        label = stringResource(AiR.string.ai_chat_status_web_search),
                        containerColor = if (isEnableWebSearch) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = if (isEnableWebSearch) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = if (isEnableWebSearch) GlassStyle.Medium else GlassStyle.Thin,
                        onClick = { AIChatStorage.saveIsEnableWebSearch(!isEnableWebSearch) },
                    )
                }
            }

            if (currentModel.canReasoning) {
                item(key = "status_reasoning", contentType = "status_capsule") {
                    StatusCapsuleChip(
                        icon = Icons.Outlined.LinePsychology,
                        label = stringResource(AiR.string.ai_chat_status_reasoning),
                        containerColor = if (isEnableReasoning) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = if (isEnableReasoning) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = if (isEnableReasoning) GlassStyle.Medium else GlassStyle.Thin,
                        onClick = { AIChatStorage.saveIsEnableReasoning(!isEnableReasoning) },
                    )
                }
            }

            if (!isChatMode && toolCenterUiState.memoryGlobalEnabled) {
                item(key = "status_memory", contentType = "status_capsule") {
                    val active = toolCenterUiState.memoryEnabled
                    StatusCapsuleChip(
                        icon = Icons.Outlined.LineMemory,
                        label = stringResource(AiR.string.ai_chat_status_memory),
                        containerColor = if (active) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = if (active) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = if (active) GlassStyle.Medium else GlassStyle.Thin,
                        onClick = onOpenToolCenter,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UnsupportedToolsNoticeStrip(
    onSwitchModel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = ThemeCorners(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        style = GlassStyle.Medium,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineWarning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(AiR.string.ai_chat_agent_tools_unsupported_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            GlassTextButton(
                onClick = onSwitchModel,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Text(
                    text = stringResource(AiR.string.ai_chat_agent_switch_tool_model),
                    style = MaterialTheme.typography.labelMediumEmphasized,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusCapsuleChip(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    style: GlassStyle,
    onClick: () -> Unit,
    iconTint: Color = contentColor,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    maxLabelWidth: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified,
) {
    val shape = ThemeCorners(999.dp)
    Row(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .glassBackground(
                style = style,
                color = containerColor,
                shape = shape,
                borderWidth = 0.dp,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (maxLabelWidth != androidx.compose.ui.unit.Dp.Unspecified) {
                Modifier.widthIn(max = maxLabelWidth)
            } else {
                Modifier
            },
        )
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
