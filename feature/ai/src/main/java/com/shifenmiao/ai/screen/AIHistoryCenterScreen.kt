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

import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.ai.component.AIHistoryCenterComponent
import com.shifenmiao.ai.model.AIHistoryItem
import com.shifenmiao.ai.ui.AiBottomSheetSearchField
import com.wanbaohe.base.ui.ConfirmDialog
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ai.EngineFilterChip
import com.shifenmiao.core.R
import com.shifenmiao.ai.R as AiR
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.state.PageState
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.widget.glass.GlassCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInsights
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRename

private val historyCenterDateFormat by lazy {
    SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
}

private val historyFilters = listOf(null) +
    AIConversationEntryType.entries.filterNot { it == AIConversationEntryType.QA }

@Composable
fun AIHistoryCenterScreen(
    appComponent: AppComponent,
    component: AIHistoryCenterComponent,
) {
    val pageState by component.pageState.collectAsState()
    val query by component.query.collectAsState()
    val selectedFilter by component.selectedFilter.collectAsState()
    val items by component.items.collectAsState()
    val onNavigate = LocalOnNavigate.current
    var renameTarget by remember { mutableStateOf<AIHistoryItem?>(null) }
    var renameValue by rememberSaveable { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<AIHistoryItem?>(null) }
    val showDeleteDialog = remember { mutableStateOf(false) }

    BaseScreen(
        title = stringResource(R.string.ai_history_center_title),
        onGoBack = appComponent.onGoBack,
        actions = {
            GlassIconButton(
                onClick = { onNavigate(Screen.TokenUsage) }
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInsights,
                    contentDescription = stringResource(R.string.profile_item_ai_usage)
                )
            }
        }
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 880.dp).fillMaxSize()) {
                AiBottomSheetSearchField(
                    value = query,
                    onValueChange = component::onQueryChange,
                    placeholder = stringResource(R.string.ai_history_search_hint),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 8.dp)
                )
                HistoryFilterRow(
                    selected = selectedFilter,
                    onSelected = component::onFilterChange
                )
                when (pageState) {
                    PageState.INITIALIZING -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    else -> {
                        if (items.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
                                        contentDescription = null,
                                        modifier = Modifier.size(32.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = stringResource(R.string.load_empty_toast),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(
                                    horizontal = AppTheme.dimens.pageHorizontal,
                                    vertical = 16.dp
                                )
                            ) {
                                items(items, key = { it.conversationId }) { item ->
                                    HistoryConversationCard(
                                        item = item,
                                        onClick = { component.openConversation(item, onNavigate) },
                                        onRename = {
                                            renameTarget = item
                                            renameValue = item.title
                                        },
                                        onDelete = {
                                            deleteTarget = item
                                            showDeleteDialog.value = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    EnhancedAlertDialog(
        visible = renameTarget != null,
        onDismissRequest = { renameTarget = null },
        title = {
            Text(text = stringResource(R.string.ai_history_rename_title))
        },
        text = {
            GlassOutlinedTextField(
                value = renameValue,
                onValueChange = { renameValue = it },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(text = stringResource(R.string.ai_history_rename_hint))
                }
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    renameTarget?.let {
                        component.renameConversation(it.conversationId, renameValue)
                    }
                    renameTarget = null
                }
            ) {
                Text(text = stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = { renameTarget = null }) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )

    if (showDeleteDialog.value && deleteTarget != null) {
        ConfirmDialog(
            title = stringResource(R.string.ai_chat_delete_title),
            message = stringResource(R.string.ai_history_delete_message),
            confirmButtonText = stringResource(R.string.button_confirm),
            dismissButtonText = stringResource(R.string.button_cancel),
            onConfirm = {
                deleteTarget?.let {
                    component.deleteConversation(it.conversationId)
                }
                deleteTarget = null
            },
            onDismiss = {
                deleteTarget = null
            },
            showDialog = showDeleteDialog,
            icon = {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                    contentDescription = null
                )
            }
        )
    }
}

@Composable
private fun HistoryFilterRow(
    selected: AIConversationEntryType?,
    onSelected: (AIConversationEntryType?) -> Unit,
) {
    val activeFilter = if (selected == AIConversationEntryType.QA) AIConversationEntryType.STREAM_QA else selected
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = historyFilters.indexOf(activeFilter).coerceAtLeast(0),
    )
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = AppTheme.dimens.pageHorizontal),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spaceSmall),
    ) {
        items(historyFilters, key = { it?.name ?: "all" }) { type ->
            EngineFilterChip(
                text = type?.label() ?: stringResource(R.string.ai_history_filter_all),
                isSelected = activeFilter == type,
                onClick = { onSelected(type) },
            )
        }
    }
}

@Composable
private fun HistoryConversationCard(
    item: AIHistoryItem,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val primaryTitle = item.primaryTitle()
    val subtitleLabel = item.appTitle.ifBlank { item.entryType.label() }
    val actionIconTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = primaryTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.preview,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (subtitleLabel.isNotBlank()) {
                        SubtitleBadge(
                            text = subtitleLabel,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Text(
                        text = historyCenterDateFormat.format(Date(item.lastActiveAt)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.ai_history_message_count, item.messageCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EnhancedIconButton(
                        onClick = onRename,
                        modifier = Modifier.size(32.dp),
                        forceMinimumInteractiveComponentSize = false
                    ) {
                        Icon(
                            modifier = Modifier.size(18.dp),
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRename,
                            contentDescription = stringResource(R.string.ai_history_rename_title),
                            tint = actionIconTint
                        )
                    }
                    EnhancedIconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp),
                        forceMinimumInteractiveComponentSize = false
                    ) {
                        Icon(
                            modifier = Modifier.size(18.dp),
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.delete),
                            tint = actionIconTint
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtitleBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun AIConversationEntryType.label(): String = when (this) {
    AIConversationEntryType.CHAT -> stringResource(R.string.ai_history_filter_chat)
    AIConversationEntryType.PROMPT -> stringResource(R.string.type_prompt)
    AIConversationEntryType.AGENT -> stringResource(R.string.type_agent)
    AIConversationEntryType.DUEL -> stringResource(R.string.ai_history_filter_duel)
    AIConversationEntryType.ASSISTANT -> stringResource(R.string.ai_history_filter_assistant)
    AIConversationEntryType.NOTE_EDIT -> stringResource(AiR.string.editor_history_note_edit)
    AIConversationEntryType.PROMPT_EDIT -> stringResource(AiR.string.editor_history_prompt_edit)
    else -> {
        stringResource(R.string.ai_stream_answer_title)
    }
}

@Composable
private fun AIHistoryItem.primaryTitle(): String = when {
    title.isNotBlank() -> title
    // 旧版互聊把「A × B」同时存进 appTitle，再用 appTitle 兜底会让大标题和 badge 重复
    entryType == AIConversationEntryType.DUEL -> stringResource(R.string.ai_duel_chat_title)
    else -> appTitle.ifBlank { entryType.label() }
}
