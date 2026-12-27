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

package com.wanbaohe.boardgame.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSingleEdit
import com.wanbaohe.boardgame.model.GameCardData
import com.wanbaohe.boardgame.model.GameCardLabels
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.text.DateFormat
import java.util.Date

/**
 * 棋谱库历史对局卡片（无描边扁平化 + 左侧微缩棋盘快照）。
 */
@Composable
fun GameCard(
    data: GameCardData,
    labels: GameCardLabels,
    onContinue: () -> Unit,
    onAnalysis: () -> Unit,
    onDelete: () -> Unit,
    onRename: (String) -> Unit,
    modifier: Modifier = Modifier,
    sourceLabel: String = "",
    onShowSource: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    shareContentDescription: String = "",
    thumbnail: (@Composable () -> Unit)? = null,
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    val dateLabel = remember(data.updatedAt) {
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(data.updatedAt))
    }

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onContinue() },
        style = GlassStyle.Medium,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                thumbnail?.invoke()

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(ThemeCorners(999.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = data.modeBadge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = dateLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }

                    Text(
                        text = data.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    // 紧凑双人对阵行
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(data.firstPlayer.badgeColor),
                        )
                        Text(
                            text = data.firstPlayer.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(
                            text = data.vsLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(data.secondPlayer.badgeColor),
                        )
                        Text(
                            text = data.secondPlayer.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = data.plyCountText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = data.resultText.ifBlank { data.statusText },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (data.resultText.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (data.resultText.isNotBlank()) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (onShowSource != null && sourceLabel.isNotBlank()) {
                Text(
                    text = sourceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onShowSource),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val subtleTint = MaterialTheme.colorScheme.onSurfaceVariant
                    IconButton(onClick = { showRenameDialog = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.LineSingleEdit,
                            contentDescription = labels.renameContentDescription,
                            tint = subtleTint,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.LineDeleteOutline,
                            contentDescription = labels.deleteContentDescription,
                            tint = subtleTint,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    if (onShare != null) {
                        IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Outlined.LineShare,
                                contentDescription = shareContentDescription,
                                tint = subtleTint,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(ThemeCorners(999.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { onAnalysis() }
                        .heightIn(min = 34.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = data.actionLabel,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    )
                    Icon(
                        Icons.Outlined.LineKeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(labels.deleteConfirmTitle) },
            text = { Text(labels.deleteConfirmMessage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = dangerTextButtonColors(),
                ) {
                    Text(labels.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }, colors = accentTextButtonColors()) {
                    Text(labels.cancel)
                }
            },
        )
    }

    if (showRenameDialog) {
        RenameGameDialog(
            currentTitle = data.title,
            labels = labels,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newTitle ->
                showRenameDialog = false
                onRename(newTitle)
            },
        )
    }
}

@Composable
private fun RenameGameDialog(
    currentTitle: String,
    labels: GameCardLabels,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(currentTitle) }
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(labels.renameTitle) },
        text = {
            GlassOutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(labels.renameHint) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank(),
                colors = accentTextButtonColors(),
            ) {
                Text(labels.confirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = accentTextButtonColors()) {
                Text(labels.cancel)
            }
        },
    )
}
