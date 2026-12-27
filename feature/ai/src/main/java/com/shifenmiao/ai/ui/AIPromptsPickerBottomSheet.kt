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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.shifenmiao.database.item.entity.Category
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePrompt
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

/**
 * 提示词选择底部弹窗（重构版）
 *
 * 数据源从 Category + ChatPromptEntity (item 联表查询) 获取，
 * 替换原来的 Group + Prompt。
 *
 */
@Composable
fun AIPromptsPickerBottomSheet(
    visible: Boolean,
    categories: List<Category>,
    selectedCategoryId: Int,
    prompts: List<PromptEntity>,
    onCategorySelected: (Int) -> Unit,
    onPromptSelected: (PromptEntity) -> Unit,
    onCreatePrompt: () -> Unit,
    onDismiss: (Boolean) -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        dragHandle = {
            AiBottomSheetHeader(
                title = stringResource(R.string.ai_duel_choose_prompt),
                onClose = { onDismiss(true) }
            )
        }
    ) {
        val searchState = rememberTextFieldState()

        val visiblePrompts by remember(prompts) {
            derivedStateOf {
                prompts.filterNot { it.isSystemPreset() }
            }
        }

        val filteredPrompts by remember(visiblePrompts) {
            derivedStateOf {
                val query = searchState.text.toString()
                if (query.isBlank()) visiblePrompts
                else visiblePrompts.filter {
                    (it.title ?: "").contains(query, ignoreCase = true) ||
                            (it.description ?: "").contains(query, ignoreCase = true)
                }
            }
        }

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
            AiBottomSheetSearchField(
                state = searchState,
                modifier = Modifier.fillMaxWidth(),
                placeholder = stringResource(R.string.search_prompts_hint)
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = categories,
                    key = { it.id },
                    contentType = { "prompt_category" },
                ) { category ->
                    AiBottomSheetFilterChip(
                        text = category.name,
                        selected = selectedCategoryId == category.id,
                        onClick = { onCategorySelected(category.id) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (filteredPrompts.isEmpty()) {
                PromptEmptyState(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    hasSearchQuery = searchState.text.isNotBlank(),
                    onCreatePrompt = onCreatePrompt,
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        vertical = AppTheme.dimens.paddingSmall
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = filteredPrompts,
                        key = { it.id },
                        contentType = { "prompt_item" },
                    ) { prompt ->
                        ChatPromptGridItem(
                            prompt = prompt,
                            onClick = { onPromptSelected(prompt) }
                        )
                    }
                }
            }

            // 统一入口，智能创建在编辑器内按需开启。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = AppTheme.dimens.paddingSmall),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PromptCreateEntryCard(
                    modifier = Modifier.weight(1f),
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .glassBackground(
                                    style = GlassStyle.Medium,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = MaterialTheme.shapes.medium,
                                    borderWidth = 0.dp,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LinePrompt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    title = stringResource(R.string.ai_prompt_picker_create),
                    subtitle = stringResource(R.string.ai_prompt_picker_create_manual_sub),
                    onClick = onCreatePrompt
                )
            }
        }
    }
}

@Composable
private fun PromptEmptyState(
    modifier: Modifier = Modifier,
    hasSearchQuery: Boolean,
    onCreatePrompt: () -> Unit,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(
                    if (hasSearchQuery) {
                        R.string.ai_prompt_picker_empty_search
                    } else {
                        R.string.ai_prompt_picker_empty
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            GlassButton(onClick = onCreatePrompt) {
                Text(text = stringResource(R.string.ai_prompt_picker_create))
            }
        }
    }
}

// 提示词卡片：首字符图标 + 标题 + 描述 + 底部“使用”按钮
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChatPromptGridItem(
    prompt: PromptEntity,
    onClick: () -> Unit,
) {
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 168.dp)
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                val firstChar = prompt.title?.firstOrNull()?.toString()
                if (!firstChar.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .glassBackground(
                                style = GlassStyle.Medium,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.medium,
                                borderWidth = 0.dp,
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = firstChar,
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // 标题
                Text(
                    text = prompt.title ?: "",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // 描述
                if (!prompt.description.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = prompt.description.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 底部：右对齐的“使用”按钮（自适应内容宽度，上方留白）
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    GlassTonalButton(
                        onClick = onClick,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.use),
                            style = MaterialTheme.typography.labelMediumEmphasized,
                        )
                    }
                }
            }
        }
    }
}

// 底部创建入口卡片：图标 + 标题/副标题 + 右箭头
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PromptCreateEntryCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Outlined.LineKeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
