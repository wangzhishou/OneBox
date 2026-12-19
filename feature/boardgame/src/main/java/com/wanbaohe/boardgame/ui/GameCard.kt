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
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowForwardIos
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.boardgame.model.GameCardData
import com.wanbaohe.boardgame.model.GameCardLabels
import com.wanbaohe.boardgame.model.GameCardPlayer
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import java.text.DateFormat
import java.util.Date
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * 棋谱库历史对局卡片,棋种无关。
 * 点卡片 = 继续对局/进入复盘(由 [onContinue] 语义决定),右下角入口 = 复盘/回放。
 * 重命名/删除确认弹窗内聚在卡片里,文案由 [labels] 传入。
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
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    GlassSurface(
        modifier = modifier.fillMaxWidth().clickable { onContinue() },
        style = GlassStyle.Medium,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f), ThemeCorners(4.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), ThemeCorners(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = data.modeBadge.uppercase(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp)
                    )
                }
                Text(
                    text = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(data.updatedAt)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PlayerBadge(player = data.firstPlayer)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp)
                ) {
                    Box(modifier = Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)))))
                    Text(data.vsLabel, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp))
                    Box(modifier = Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), Color.Transparent))))
                }

                PlayerBadge(player = data.secondPlayer)
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(text = data.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = data.statusText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // 副标题：找局时最先看的两项信息——手数与结果。缺了它们，列表里全是"已结束"。
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = data.plyCountText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (data.resultText.isNotBlank()) {
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = data.resultText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (onShowSource != null && sourceLabel.isNotBlank()) {
                TextButton(onClick = onShowSource, modifier = Modifier.fillMaxWidth(), colors = accentTextButtonColors()) {
                    Text(
                        text = sourceLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)))
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: edit + delete icons
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val subtleTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                    IconButton(onClick = { showRenameDialog = true }) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = labels.renameContentDescription,
                            tint = subtleTint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = labels.deleteContentDescription,
                            tint = subtleTint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (onShare != null) {
                        IconButton(onClick = onShare) {
                            Icon(
                                Icons.Outlined.LineShare,
                                contentDescription = shareContentDescription,
                                tint = subtleTint,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Right: analysis link
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { onAnalysis() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = data.actionLabel,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Icon(Icons.Outlined.LineArrowForwardIos, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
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
                TextButton(onClick = {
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
private fun PlayerBadge(
    player: GameCardPlayer,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.widthIn(max = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 圆只表示执子颜色。Black / White / Schwarz 这类词塞不进 40dp,会裁成 Blac。
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(player.badgeBackground, CircleShape)
                .border(1.dp, player.badgeBorder, CircleShape),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = player.name,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = player.badge,
            color = player.badgeColor,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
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
