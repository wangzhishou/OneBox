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

package com.wanbaohe.dailywhisper.screen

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.robot.ActiveAssistantAvatar
import com.shifenmiao.common.robot.AssistantAvatarRegistry
import com.shifenmiao.common.robot.RobotMotion
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextCard
import com.wanbaohe.dailywhisper.component.DailyWhisperComponent
import com.wanbaohe.dailywhisper.model.DailyWhisper
import com.wanbaohe.dailywhisper.model.WhisperMood

@Composable
fun DailyWhisperScreen(component: DailyWhisperComponent) {
    val uiState by component.uiState.collectAsState()

    BaseScreen(
        title = "AI 每日物语",
        onGoBack = component.onGoBack,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = AppTheme.dimens.pageHorizontal,
                vertical = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. 顶部助手舞台（支持左右滑动切换皮肤）与今日物语主卡
            item(key = "hero_stage") {
                WhisperHeroCard(
                    latestWhisper = uiState.latestWhisper,
                    streamingText = uiState.streamingText,
                    isGenerating = uiState.isGenerating,
                    errorMessage = uiState.errorMessage,
                    onSelectAvatarSkin = component::selectAvatarSkin,
                    onGenerate = component::generateNewWhisper,
                    onShareCard = { whisper -> component.openTextCard(whisper) },
                )
            }

            // 2. 风格选择行
            item(key = "mood_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WhisperMood.entries.forEach { mood ->
                        FilterChip(
                            selected = uiState.selectedMood == mood,
                            onClick = { component.selectMood(mood) },
                            label = { Text(text = mood.label) },
                        )
                    }
                }
            }

            // 3. 历史记录标题栏
            item(key = "history_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "历史物语（${uiState.displayedHistory.size}）",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = uiState.showFavoritesOnly,
                            onClick = component::toggleFavoritesFilter,
                            label = { Text("仅看收藏") },
                        )
                        if (uiState.history.any { !it.isFavorite }) {
                            TextButton(onClick = component::clearNonFavoriteHistory) {
                                Text("清理非收藏")
                            }
                        }
                    }
                }
            }

            // 4. 历史物语时间线
            if (uiState.displayedHistory.isEmpty()) {
                item(key = "history_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (uiState.showFavoritesOnly) "还没有收藏的物语" else "点击上方按钮，听听 AI 今天最想对你说的话 ✨",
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
                ) { item ->
                    WhisperHistoryCard(
                        item = item,
                        onToggleFavorite = { component.toggleFavorite(item.id) },
                        onShareCard = { component.openTextCard(item) },
                        onDelete = { component.deleteWhisper(item.id) },
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun WhisperHeroCard(
    latestWhisper: DailyWhisper?,
    streamingText: String?,
    isGenerating: Boolean,
    errorMessage: String?,
    onSelectAvatarSkin: (String) -> Unit,
    onGenerate: () -> Unit,
    onShareCard: (DailyWhisper) -> Unit,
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 左右滑动即可切换角色皮肤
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

            // 当前皮肤名称 + 圆点指示器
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
                Text(
                    text = "${activeAvatar?.displayName.orEmpty()} · 左右滑动切换形象",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val displayText = when {
                !streamingText.isNullOrBlank() -> streamingText
                isGenerating -> "正在酝酿今天最想说的话…"
                latestWhisper != null -> latestWhisper.content
                else -> "嗨！点下面按钮，让我对你说一句今天专属的话吧。"
            }

            Text(
                text = displayText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onGenerate,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                    Text(text = if (latestWhisper == null) "听听今天的话" else "再说一句")
                }

                if (latestWhisper != null && !isGenerating) {
                    IconButton(onClick = { onShareCard(latestWhisper) }) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTextCard,
                            contentDescription = "制作图文卡片",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhisperHistoryCard(
    item: DailyWhisper,
    onToggleFavorite: () -> Unit,
    onShareCard: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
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
                        text = item.moodTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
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
                            contentDescription = "收藏",
                            tint = if (item.isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onShareCard, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTextCard,
                            contentDescription = "生成卡片",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "删除",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
