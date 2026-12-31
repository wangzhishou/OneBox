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

import android.icu.text.ListFormatter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.shifenmiao.ai.R as AiR
import com.shifenmiao.ai.component.ToolCenterUiState
import com.shifenmiao.core.R
import com.shifenmiao.model.ai.tool.ToolCatalogItem
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolPolicyMode
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import java.util.Locale


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ToolCenterBottomSheet(
    visible: Boolean,
    uiState: ToolCenterUiState,
    onDismiss: () -> Unit,
    onToolModeChange: (String, ToolPolicyMode) -> Unit,
    onToolsModeChange: (List<String>, ToolPolicyMode) -> Unit,
    onToggleMemory: (Boolean) -> Unit,
    onToggleSkill: (Boolean) -> Unit
) {
    if (!visible) return

    val searchState = rememberTextFieldState()
    val searchQuery = searchState.text.toString()
    var selectedCategory by remember(uiState.allTools) { mutableStateOf<ToolCategory?>(null) }
    var pendingSystemToolDisable by remember { mutableStateOf<ToolCatalogItem?>(null) }
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

    val pinnedSet = remember(uiState.pinnedToolNames) { uiState.pinnedToolNames.toSet() }
    val disabledSet = remember(uiState.disabledToolNames) { uiState.disabledToolNames.toSet() }
    val systemSet = remember(uiState.systemToolNames) { uiState.systemToolNames.toSet() }
    val availableCategories = remember(uiState.allTools) {
        uiState.allTools.map { it.category }.distinct()
    }
    val sortedTools = remember(uiState.allTools, selectedCategory, searchQuery, pinnedSet, disabledSet, systemSet) {
        uiState.allTools
            .filter { tool ->
                val matchCategory = selectedCategory == null || tool.category == selectedCategory
                val matchQuery = searchQuery.isBlank() ||
                    tool.title.contains(searchQuery, ignoreCase = true) ||
                    tool.summary.contains(searchQuery, ignoreCase = true) ||
                    tool.keywords.any { it.contains(searchQuery, ignoreCase = true) }
                matchCategory && matchQuery
            }
            .sortedWith(
                compareBy<ToolCatalogItem> { tool ->
                    when {
                        tool.name in pinnedSet -> 0
                        tool.name in disabledSet -> 2
                        else -> 1
                    }
                }
                    .thenBy { if (it.name in systemSet) 0 else 1 }
                    .thenBy { it.sortOrder }
                    .thenBy { it.title }
            )
    }
    val resettableToolNames = remember(sortedTools, systemSet, pinnedSet, disabledSet) {
        sortedTools
            .filter { it.name !in systemSet && (it.name in pinnedSet || it.name in disabledSet) }
            .map { it.name }
    }
    val blockableToolNames = remember(sortedTools, systemSet, disabledSet) {
        sortedTools
            .filter { it.name !in systemSet && it.name !in disabledSet }
            .map { it.name }
    }
    val headerTitle = when {
        searchQuery.isNotBlank() -> stringResource(R.string.ai_tools_filtered)
        selectedCategory != null -> selectedCategory!!.displayName()
        else -> stringResource(R.string.ai_tools_all)
    }

    fun handleModeChange(tool: ToolCatalogItem, targetMode: ToolPolicyMode) {
        if (targetMode == ToolPolicyMode.DISABLED && tool.name in systemSet) {
            pendingSystemToolDisable = tool
        } else {
            onToolModeChange(tool.name, targetMode)
        }
    }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { onDismiss() },
        dragHandle = {
            AiBottomSheetHeader(
                title = stringResource(R.string.ai_tools_center_title),
                onClose = onDismiss
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(
                    min = AiBottomSheetDefaults.ContentMinHeight,
                    max = AiBottomSheetDefaults.ContentMaxHeight
                )
                .navigationBarsPadding()
                .padding(horizontal = AppTheme.dimens.pageHorizontal)
        ) {
            if (uiState.disabledSystemToolTitles.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassBackground(
                            style = GlassStyle.Medium,
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = ThemeCorners(12.dp),
                            borderWidth = 0.dp,
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    val formattedDisabledSystemTools = remember(uiState.disabledSystemToolTitles) {
                        ListFormatter.getInstance(Locale.getDefault())
                            .format(uiState.disabledSystemToolTitles)
                    }
                    Text(
                        text = stringResource(
                            R.string.ai_tools_system_tools_warning,
                            formattedDisabledSystemTools
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            Text(
                text = stringResource(
                    AiR.string.ai_tools_summary_three_state,
                    uiState.pinnedToolNames.size,
                    uiState.maxPinnedTools,
                    uiState.disabledToolNames.size,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (uiState.isLoading) {
                Spacer(modifier = Modifier.height(12.dp))
                GlassLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Spacer(modifier = Modifier.height(8.dp))
            // 会话级记忆/技能开关：内容区顶部（搜索框之前）。
            // 全局总开关关闭时行禁用并提示（不隐藏，便于定位"为何没生效"）。
            SessionSwitchRow(
                title = stringResource(AiR.string.ai_tools_session_memory),
                subtitle = if (uiState.memoryGlobalEnabled) {
                    stringResource(AiR.string.ai_tools_session_memory_hint)
                } else {
                    stringResource(AiR.string.ai_tools_session_global_off_hint)
                },
                checked = uiState.memoryEnabled && uiState.memoryGlobalEnabled,
                switchEnabled = uiState.memoryGlobalEnabled,
                onToggle = onToggleMemory
            )
            Spacer(modifier = Modifier.height(8.dp))
            SessionSwitchRow(
                title = stringResource(AiR.string.ai_tools_session_skills),
                subtitle = if (uiState.skillsGlobalEnabled) {
                    stringResource(AiR.string.ai_tools_session_skills_hint)
                } else {
                    stringResource(AiR.string.ai_tools_session_global_off_hint)
                },
                checked = uiState.skillsEnabled && uiState.skillsGlobalEnabled,
                switchEnabled = uiState.skillsGlobalEnabled,
                onToggle = onToggleSkill
            )
            Spacer(modifier = Modifier.height(12.dp))
            AiBottomSheetSearchField(
                state = searchState,
                modifier = Modifier.fillMaxWidth(),
                placeholder = stringResource(R.string.ai_tools_search_placeholder)
            )

            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "all_category", contentType = "category_chip") {
                    CategoryChip(
                        text = stringResource(R.string.ai_tools_category_all),
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null }
                    )
                }
                items(
                    items = availableCategories,
                    key = { it.name },
                    contentType = { "category_chip" },
                ) { category ->
                    CategoryChip(
                        text = category.displayName(),
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true),
                cacheWindow = cacheWindow,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (sortedTools.isNotEmpty()) {
                    item(key = "all_header", contentType = "section_header") {
                        SectionHeader(
                            title = headerTitle,
                            resetLabel = stringResource(AiR.string.ai_tools_reset_auto),
                            blockLabel = stringResource(AiR.string.ai_tools_block_group),
                            canReset = resettableToolNames.isNotEmpty(),
                            canBlock = blockableToolNames.isNotEmpty(),
                            onResetAll = {
                                if (resettableToolNames.isNotEmpty()) {
                                    onToolsModeChange(resettableToolNames, ToolPolicyMode.AUTO)
                                }
                            },
                            onBlockAll = {
                                if (blockableToolNames.isNotEmpty()) {
                                    onToolsModeChange(blockableToolNames, ToolPolicyMode.DISABLED)
                                }
                            },
                        )
                    }
                }

                items(
                    items = sortedTools,
                    key = { it.name },
                    contentType = { "tool_row" },
                ) { tool ->
                    val currentMode = when {
                        tool.name in disabledSet -> ToolPolicyMode.DISABLED
                        tool.name in pinnedSet -> ToolPolicyMode.PINNED
                        else -> ToolPolicyMode.AUTO
                    }
                    ToolRow(
                        tool = tool,
                        mode = currentMode,
                        isSystemTool = tool.name in systemSet,
                        onModeChange = { targetMode -> handleModeChange(tool, targetMode) }
                    )
                }

                if (sortedTools.isEmpty()) {
                    item(key = "empty_result", contentType = "empty") {
                        Text(
                            text = stringResource(R.string.ai_tools_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    pendingSystemToolDisable?.let { tool ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { pendingSystemToolDisable = null },
            title = {
                Text(text = stringResource(R.string.ai_tools_system_disable_confirm_title))
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.ai_tools_system_disable_confirm_message,
                        tool.title
                    )
                )
            },
            confirmButton = {
                OnePrimaryButton(
                    text = stringResource(R.string.button_confirm),
                    onClick = {
                        onToolModeChange(tool.name, ToolPolicyMode.DISABLED)
                        pendingSystemToolDisable = null
                    }
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(R.string.button_cancel),
                    onClick = { pendingSystemToolDisable = null }
                )
            }
        )
    }

}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SessionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    switchEnabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val shape = ThemeCorners(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassBackground(
                style = GlassStyle.Regular,
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            )
            .clip(shape)
            .toggleable(
                value = checked,
                role = Role.Switch,
                enabled = switchEnabled,
                onValueChange = onToggle
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmallEmphasized,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        GlassSwitch(
            checked = checked,
            enabled = switchEnabled,
            onCheckedChange = onToggle
        )
    }
}

@Composable
private fun CategoryChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    AiBottomSheetFilterChip(
        text = text,
        selected = selected,
        onClick = onClick
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SectionHeader(
    title: String,
    resetLabel: String,
    blockLabel: String,
    canReset: Boolean,
    canBlock: Boolean,
    onResetAll: () -> Unit,
    onBlockAll: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            GlassTextButton(
                onClick = onResetAll,
                enabled = canReset,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Text(text = resetLabel)
            }
            GlassTextButton(
                onClick = onBlockAll,
                enabled = canBlock,
                contentColor = MaterialTheme.colorScheme.error,
            ) {
                Text(text = blockLabel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolRow(
    tool: ToolCatalogItem,
    mode: ToolPolicyMode,
    isSystemTool: Boolean,
    onModeChange: (ToolPolicyMode) -> Unit
) {
    val shape = ThemeCorners(16.dp)
    val autoColor = MaterialTheme.colorScheme.secondaryContainer
    val pinnedColor = MaterialTheme.colorScheme.primaryContainer
    val disabledColor = MaterialTheme.colorScheme.errorContainer
    val selectedContentColor = when (mode) {
        ToolPolicyMode.AUTO -> MaterialTheme.colorScheme.onSecondaryContainer
        ToolPolicyMode.PINNED -> MaterialTheme.colorScheme.onPrimaryContainer
        ToolPolicyMode.DISABLED -> MaterialTheme.colorScheme.onErrorContainer
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassBackground(
                style = GlassStyle.Regular,
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = tool.title,
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = if (mode == ToolPolicyMode.DISABLED) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = tool.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlexBox(
                modifier = Modifier.weight(1f),
                config = {
                    wrap(FlexWrap.Wrap)
                    alignItems(FlexAlignItems.Center)
                    columnGap(6.dp)
                    rowGap(4.dp)
                },
            ) {
                if (isSystemTool) {
                    ToolTagBadge(
                        text = stringResource(R.string.ai_tool_system_required),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                RiskBadge(riskLevel = tool.riskLevel)
                if (tool.isInteractive) {
                    ToolTagBadge(
                        text = stringResource(R.string.ai_tool_interactive),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }

            GlassSegmentedButtonRow(
                options = ToolPolicyMode.entries,
                selectedOption = mode,
                onOptionSelected = onModeChange,
                hugContent = true,
                buttonHeight = 32.dp,
                rowStyle = GlassStyle.Thin,
                selectedStyle = GlassStyle.Medium,
                selectedColorForOption = { option ->
                    when (option) {
                        ToolPolicyMode.AUTO -> autoColor
                        ToolPolicyMode.PINNED -> pinnedColor
                        ToolPolicyMode.DISABLED -> disabledColor
                    }
                },
                selectedContentColor = selectedContentColor,
                rowBorderWidth = 0.dp,
                buttonBorderWidth = 0.dp,
                label = { option ->
                    Text(
                        text = stringResource(
                            when (option) {
                                ToolPolicyMode.AUTO -> AiR.string.ai_tools_mode_auto_short
                                ToolPolicyMode.PINNED -> AiR.string.ai_tools_mode_pinned_short
                                ToolPolicyMode.DISABLED -> AiR.string.ai_tools_mode_disabled_short
                            }
                        ),
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        maxLines = 1,
                    )
                }
            )
        }
    }
}

@Composable
private fun ToolCategory.displayName(): String {
    return when (this) {
        ToolCategory.SYSTEM -> stringResource(R.string.ai_tools_category_system)
        ToolCategory.DEVICE -> stringResource(R.string.ai_tools_category_device)
        ToolCategory.FORM -> stringResource(R.string.ai_tools_category_form)
        ToolCategory.FILE -> stringResource(R.string.ai_tools_category_file)
        ToolCategory.KNOWLEDGE -> stringResource(R.string.ai_tools_category_knowledge)
        ToolCategory.NETWORK -> stringResource(R.string.ai_tools_category_network)
        ToolCategory.BUSINESS -> stringResource(R.string.ai_tools_category_business)
        ToolCategory.IMAGE -> stringResource(R.string.ai_tools_category_image)
        ToolCategory.MEDIA -> stringResource(R.string.ai_tools_category_media)
        ToolCategory.PROMPT -> stringResource(R.string.ai_tools_category_prompt)
    }
}

@Composable
private fun RiskBadge(riskLevel: ToolRiskLevel) {
    val text = when (riskLevel) {
        ToolRiskLevel.SAFE -> stringResource(R.string.ai_tool_risk_safe)
        ToolRiskLevel.SENSITIVE -> stringResource(R.string.ai_tool_risk_sensitive)
        ToolRiskLevel.DANGEROUS -> stringResource(R.string.ai_tool_risk_dangerous)
    }
    val background = when (riskLevel) {
        ToolRiskLevel.SAFE -> MaterialTheme.colorScheme.primaryContainer
        ToolRiskLevel.SENSITIVE -> MaterialTheme.colorScheme.tertiaryContainer
        ToolRiskLevel.DANGEROUS -> MaterialTheme.colorScheme.errorContainer
    }
    val content = when (riskLevel) {
        ToolRiskLevel.SAFE -> MaterialTheme.colorScheme.onPrimaryContainer
        ToolRiskLevel.SENSITIVE -> MaterialTheme.colorScheme.onTertiaryContainer
        ToolRiskLevel.DANGEROUS -> MaterialTheme.colorScheme.onErrorContainer
    }

    ToolTagBadge(
        text = text,
        containerColor = background,
        contentColor = content,
    )
}

@Composable
private fun ToolTagBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Box(
        modifier = Modifier
            .glassBackground(
                style = GlassStyle.Medium,
                color = containerColor,
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                borderWidth = 0.dp,
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor
        )
    }
}
