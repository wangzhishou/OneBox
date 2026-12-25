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
 */

package com.wanbaohe.poem.screen

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavoriteFilled
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.wanbaohe.base.ui.ClearHistoryConfirmDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.poem.R
import com.wanbaohe.poem.model.Poem
import com.wanbaohe.poem.model.dynastySealText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 线程局部复用日期格式器（禁止在 LazyColumn 组合路径高频创建 SimpleDateFormat） */
private val poemDateFormatZh = ThreadLocal.withInitial {
    SimpleDateFormat("M月d日", Locale.SIMPLIFIED_CHINESE)
}
private val poemDateFormatEn = ThreadLocal.withInitial {
    SimpleDateFormat("MMM d", Locale.ENGLISH)
}

private fun formatPoemDate(timestamp: Long): String {
    val formatter = if (Locale.getDefault().language == Locale.CHINESE.language) {
        poemDateFormatZh.get()
    } else {
        poemDateFormatEn.get()
    }
    return formatter?.format(Date(timestamp)).orEmpty()
}

/**
 * 可复用足迹历史与珍藏列表（手机品鉴底抽屉、Pad 右侧青玉书案及独立弹层共用）。
 * 支持「只看收藏」筛选与一键清空非收藏历史。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PoemHistoryListContent(
    history: List<Poem>,
    currentPoemId: Long?,
    favoritesOnly: Boolean,
    onToggleFavoritesOnly: () -> Unit,
    onSelect: (Long) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showClearConfirm = remember { mutableStateOf(false) }
    val filtered = remember(history, favoritesOnly) {
        if (favoritesOnly) history.filter { it.isFavorite } else history
    }
    val cacheWindow = remember { LazyLayoutCacheWindow(ahead = 120.dp, behind = 80.dp) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            GlassFilterChip(
                selected = favoritesOnly,
                onClick = onToggleFavoritesOnly,
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (favoritesOnly) {
                                Icons.Outlined.LineFavoriteFilled
                            } else {
                                Icons.Outlined.LineFavorite
                            },
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(text = stringResource(R.string.poem_favorites_only))
                    }
                },
            )
            if (history.isNotEmpty()) {
                IconButton(onClick = { showClearConfirm.value = true }) {
                    Icon(
                        imageVector = Icons.Outlined.LineClear,
                        contentDescription = stringResource(R.string.poem_clear_history),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Text(
                text = stringResource(R.string.poem_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                textAlign = TextAlign.Center,
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                cacheWindow = cacheWindow,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(
                    items = filtered,
                    key = { it.id },
                    contentType = { "poem_history_row" },
                ) { poem ->
                    PoemHistoryRow(
                        poem = poem,
                        selected = poem.id == currentPoemId,
                        onClick = { onSelect(poem.id) },
                    )
                }
            }
        }
    }

    ClearHistoryConfirmDialog(
        showDialog = showClearConfirm,
        onConfirm = onClear,
        message = stringResource(R.string.poem_clear_history_confirm),
        confirmButtonText = stringResource(R.string.poem_confirm),
        dismissButtonText = stringResource(R.string.poem_cancel),
    )
}

/** 独立历史弹层包装（保留供外部需要独立唤起时使用） */
@Composable
fun PoemHistorySheet(
    visible: Boolean,
    history: List<Poem>,
    currentPoemId: Long?,
    favoritesOnly: Boolean = false,
    onToggleFavoritesOnly: () -> Unit = {},
    onSelect: (Long) -> Unit,
    onClear: () -> Unit,
    onDismiss: (Boolean) -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .navigationBarsPadding()
                .padding(horizontal = AppTheme.dimens.pageHorizontal)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.poem_history_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            PoemHistoryListContent(
                history = history,
                currentPoemId = currentPoemId,
                favoritesOnly = favoritesOnly,
                onToggleFavoritesOnly = onToggleFavoritesOnly,
                onSelect = onSelect,
                onClear = onClear,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            )
        }
    }
}

/** 历史行：朝代小印 + 诗名 + 作者·日期；当前项高亮 */
@Composable
private fun PoemHistoryRow(
    poem: Poem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val dateLabel = remember(poem.createdAt) { formatPoemDate(poem.createdAt) }
    val sealText = remember(poem.dynasty) { poem.dynastySealText() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassBackground(
                style = if (selected) GlassStyle.Medium else GlassStyle.Thin,
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PoemCinnabarSeal(
            text = sealText,
            filled = poem.isFavorite,
            size = 20.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = poem.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOf(poem.author, poem.dynasty, dateLabel)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
