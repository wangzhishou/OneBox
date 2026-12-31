/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.aiassistant.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavoriteFilled
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextCard
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassIconButton

@Composable
internal fun WhisperHistoryFilterMoreMenu(
    showFavoritesOnly: Boolean,
    canClearNonFavorites: Boolean,
    onToggleFavoritesFilter: () -> Unit,
    onClearNonFavoriteHistory: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        WhisperMoreButton(onClick = { expanded = true })

        EnhancedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.matchParentSize(),
        ) {
            WhisperHistoryMenuItem(
                label = stringResource(CoreR.string.ai_whisper_filter_favorites),
                icon = if (showFavoritesOnly) {
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavoriteFilled
                } else {
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite
                },
                contentColor = if (showFavoritesOnly) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                onClick = {
                    expanded = false
                    onToggleFavoritesFilter()
                },
            )
            if (canClearNonFavorites) {
                WhisperHistoryMenuItem(
                    label = stringResource(CoreR.string.ai_whisper_clear_non_favorites),
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeleteOutline,
                    contentColor = MaterialTheme.colorScheme.error,
                    onClick = {
                        expanded = false
                        onClearNonFavoriteHistory()
                    },
                )
            }
        }
    }
}

@Composable
internal fun WhisperHistoryMoreMenu(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onChatAbout: () -> Unit,
    onShareCard: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        WhisperMoreButton(onClick = { expanded = true })

        EnhancedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.matchParentSize(),
        ) {
            WhisperHistoryMenuItem(
                label = stringResource(
                    if (isFavorite) {
                        CoreR.string.cancel_favorite
                    } else {
                        CoreR.string.ai_whisper_action_favorite
                    }
                ),
                icon = if (isFavorite) {
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavoriteFilled
                } else {
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite
                },
                contentColor = if (isFavorite) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                onClick = {
                    expanded = false
                    onToggleFavorite()
                },
            )
            WhisperHistoryMenuItem(
                label = stringResource(CoreR.string.ai_whisper_action_chat),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiChat,
                onClick = {
                    expanded = false
                    onChatAbout()
                },
            )
            WhisperHistoryMenuItem(
                label = stringResource(CoreR.string.ai_whisper_action_share_card),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTextCard,
                onClick = {
                    expanded = false
                    onShareCard()
                },
            )
            WhisperHistoryMenuItem(
                label = stringResource(CoreR.string.ai_whisper_action_delete),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeleteOutline,
                contentColor = MaterialTheme.colorScheme.error,
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun WhisperMoreButton(onClick: () -> Unit) {
    GlassIconButton(
        onClick = onClick,
        modifier = Modifier.size(36.dp),
        showBackground = false,
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore,
            contentDescription = stringResource(CoreR.string.card_more_actions),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun WhisperHistoryMenuItem(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor,
            maxLines = 1,
        )
    }
}
