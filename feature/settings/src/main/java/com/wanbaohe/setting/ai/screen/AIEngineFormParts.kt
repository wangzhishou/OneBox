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

package com.wanbaohe.setting.ai.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.ai.AuthType
import com.shifenmiao.model.ai.openai.OpenAIModelItem
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReplay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.wanbaohe.base.ui.ClearTextFieldTrailingIcon
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxListItem
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.settings.R
import com.shifenmiao.core.R as CoreR

/**
 * 双向同步到外部状态（如 Decompose StateFlow 草稿）的 [TextFieldState]。
 *
 * 用户键入经 [snapshotFlow] 同步给 [onValueChange]，并通过 `lastDispatched` 避免打字时被
 * 自身回弹覆写；外部重置/规范化/导入导致的 [value] 变更会自动刷新到输入框。
 */
@Composable
internal fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
    resetKey: Any? = Unit,
): TextFieldState {
    val state = remember(resetKey) { TextFieldState(value) }
    var lastDispatched by remember(resetKey) { mutableStateOf(value) }
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    LaunchedEffect(value, resetKey) {
        if (value != lastDispatched && state.text.toString() != value) {
            lastDispatched = value
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { current ->
            if (current != lastDispatched) {
                lastDispatched = current
                latestOnValueChange(current)
            }
        }
    }
    return state
}

// 可折叠分组头: 统一方案 A 分组标题 + 行尾旋转箭头, 整行可点; summary 用于收起时展示当前取值
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CollapsibleSectionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    leadingIcon: ImageVector? = null,
    summary: String? = null,
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "CollapsibleHeaderArrow",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThemeCorners(OneBoxDesignSystem.smallRadius))
            .clickable(onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(OneBoxDesignSystem.itemSpacing))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!summary.isNullOrBlank()) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
            contentDescription = null,
            modifier = Modifier
                .size(OneBoxDesignSystem.chevronSize)
                .rotate(arrowRotation),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 模型网格选择卡片:选中高亮(primaryContainer + 对勾) */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SelectGridCard(
    title: String,
    subtitle: String?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        onClick = onClick,
        modifier = modifier,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        style = if (isSelected) GlassStyle.Thick else GlassStyle.Medium,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = if (isSelected) {
                        MaterialTheme.typography.bodyMediumEmphasized
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }
            }
            if (isSelected) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
internal fun protocolLabel(protocol: AiRequestProtocol): String {
    return when (protocol) {
        AiRequestProtocol.OPENAI_COMPATIBLE -> stringResource(R.string.ai_engine_protocol_openai)
        AiRequestProtocol.RESPONSES_COMPATIBLE -> stringResource(R.string.ai_engine_protocol_responses)
        AiRequestProtocol.ANTHROPIC_COMPATIBLE -> stringResource(R.string.ai_engine_protocol_anthropic)
        AiRequestProtocol.OWN_PROXY -> stringResource(R.string.ai_engine_protocol_proxy)
        // 仅云端协议出现在本选择器；
        // LOCAL_ON_DEVICE 由独立的"本地模型管理"页处理（Phase 2）。
        AiRequestProtocol.LOCAL_ON_DEVICE -> stringResource(R.string.ai_engine_protocol_local_on_device)
        AiRequestProtocol.JEV -> stringResource(R.string.ai_engine_protocol_jev)
        AiRequestProtocol.PIKAFISH -> stringResource(R.string.ai_engine_protocol_pikafish)
    }
}

/**
 * 服务商模型选择弹窗（新增服务页用）：搜索 + 单选。
 *
 * 手输模型 ID 容易打错；拉一次列表后点一下即选中并关闭。加载/失败/空态都在弹窗内
 * 呈现，失败时可直接重试，不用退回页面再点一次按钮。
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ProviderModelsPickerDialog(
    models: List<OpenAIModelItem>,
    isLoading: Boolean,
    error: String?,
    selectedModelId: String,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSelect: (OpenAIModelItem) -> Unit,
) {
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    val filteredModels = remember(models, query) {
        val keyword = query.trim()
        if (keyword.isBlank()) models else models.filter { it.id.contains(keyword, ignoreCase = true) }
    }
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_engine_remote_models_picker_title)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isLoading && error == null && models.isNotEmpty()) {
                    OneBoxOutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        state = queryState,
                        label = { Text(stringResource(CoreR.string.search)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        leadingIcon = {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearch,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingIcon = {
                            ClearTextFieldTrailingIcon(
                                value = query,
                                onClear = { queryState.clearText() },
                            )
                        },
                    )
                }
                when {
                    isLoading -> Text(
                        text = stringResource(R.string.ai_engine_remote_models_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )

                    error != null -> Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.ai_engine_remote_models_load_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        if (error.isNotBlank()) {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OneSecondaryButton(
                            text = stringResource(R.string.ai_engine_remote_models_retry),
                            onClick = onRefresh,
                            leadingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineReplay,
                        )
                    }

                    filteredModels.isEmpty() -> Text(
                        text = stringResource(R.string.ai_engine_remote_models_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )

                    else -> LazyColumn(
                        cacheWindow = cacheWindow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(
                            items = filteredModels,
                            key = { it.id },
                            contentType = { "provider_model" },
                        ) { model ->
                            val metadata = listOf(model.ownedBy, model.obj)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            OneBoxListItem(
                                contained = true,
                                onClick = { onSelect(model) },
                                headlineContent = {
                                    Text(
                                        text = model.id,
                                        style = if (model.id == selectedModelId) {
                                            MaterialTheme.typography.bodyMediumEmphasized
                                        } else {
                                            MaterialTheme.typography.bodyMedium
                                        },
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                subtitle = if (metadata.isBlank()) {
                                    null
                                } else {
                                    {
                                        Text(
                                            text = metadata,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                },
                                trailingContent = if (model.id == selectedModelId) {
                                    {
                                        Icon(
                                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            OneSecondaryButton(
                text = stringResource(CoreR.string.button_cancel),
                onClick = onDismiss,
                leadingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
            )
        },
    )
}

@Composable
internal fun authTypeLabel(authType: AuthType): String {
    return when (authType) {
        AuthType.BEARER -> stringResource(R.string.ai_engine_auth_type_bearer)
        AuthType.API_KEY -> stringResource(R.string.ai_engine_auth_type_api_key)
        AuthType.NONE -> stringResource(R.string.ai_engine_auth_type_none)
    }
}
