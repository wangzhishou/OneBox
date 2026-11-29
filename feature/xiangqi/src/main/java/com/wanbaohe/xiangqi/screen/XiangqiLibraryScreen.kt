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

package com.wanbaohe.xiangqi.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.xiangqi.R
import com.wanbaohe.xiangqi.component.XiangqiLibraryComponent
import com.wanbaohe.xiangqi.data.XiangqiGameSummary
import com.wanbaohe.xiangqi.domain.model.GameMode
import com.wanbaohe.xiangqi.domain.model.GameStatus
import com.wanbaohe.xiangqi.domain.model.PlayerType
import com.wanbaohe.xiangqi.presentation.localizedGameResultText
import com.wanbaohe.xiangqi.presentation.displayNames
import java.text.DateFormat
import java.util.Date
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowForwardIos
import com.wanbaohe.boardgame.ui.accentTextButtonColors
import com.wanbaohe.boardgame.ui.dangerTextButtonColors
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


@Composable
fun XiangqiLibraryScreen(
    component: XiangqiLibraryComponent,
    modifier: Modifier = Modifier,
    showChrome: Boolean = true,
) {
    val libraryTitle = stringResource(R.string.xiangqi_library_title)

    val content: @Composable (Modifier) -> Unit = { contentModifier ->
        XiangqiLibraryContent(
            component = component,
            modifier = contentModifier,
        )
    }

    if (showChrome) {
        BaseScreen(
            title = libraryTitle,
            onGoBack = component.onGoBack,
        ) {
            content(Modifier.fillMaxSize())
        }
    } else {
        content(modifier)
    }
}

@Composable
private fun XiangqiLibraryContent(
    component: XiangqiLibraryComponent,
    modifier: Modifier,
) {
    if (component.games.isEmpty()) {
        XiangqiEmptyQuickPanel(
            component = component,
            headline = stringResource(R.string.xiangqi_empty_library_title),
            subline = stringResource(R.string.xiangqi_empty_library_message),
            modifier = modifier.fillMaxSize(),
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(component.games, key = { it.id }) { item ->
            GameCard(
                item = item,
                // 已结束的局点卡片的本意是"复盘"，进行中的才是"继续下"
                onContinue = {
                    if (item.status.isFinished()) {
                        component.openAnalysis(item.id)
                    } else {
                        component.openGame(item.id)
                    }
                },
                onAnalysis = { component.openAnalysis(item.id) },
                onDelete = { component.deleteGame(item.id) },
                onRename = { newTitle -> component.renameGame(item.id, newTitle) },
                onContinueSource = { item.origin?.let { component.openSourceGame(it.gameId) } },
            )
        }
        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
}

@Composable
private fun GameCard(
    item: XiangqiGameSummary,
    onContinue: () -> Unit,
    onAnalysis: () -> Unit,
    onDelete: () -> Unit,
    onRename: (String) -> Unit,
    onContinueSource: () -> Unit,
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showOrigin by remember { mutableStateOf(false) }
    val isLocal = item.mode == GameMode.LOCAL_PVP
    val modeText = if (item.origin != null) stringResource(R.string.xiangqi_setup_practice) else when (item.mode) {
        GameMode.LOCAL_PVP -> stringResource(R.string.xiangqi_mode_local)
        GameMode.ONLINE_PVP -> stringResource(R.string.xiangqi_mode_online)
        GameMode.LLM_VS_LLM -> stringResource(R.string.xiangqi_mode_ai_vs_ai)
        GameMode.HUMAN_VS_LLM -> stringResource(R.string.xiangqi_mode_ai)
    }

    val redName = when {
        item.redPlayerType == PlayerType.LLM ->
            item.redAiConfig?.displayNames()?.let { (service, model) -> model.ifBlank { service } }
                ?: stringResource(R.string.xiangqi_player_ai)
        isLocal -> stringResource(R.string.xiangqi_player_local_red)
        else -> stringResource(R.string.xiangqi_player_you)
    }
    val blackName = when {
        item.blackPlayerType == PlayerType.LLM ->
            item.blackAiConfig?.displayNames()?.let { (service, model) -> model.ifBlank { service } }
                ?: stringResource(R.string.xiangqi_player_ai)
        isLocal -> stringResource(R.string.xiangqi_player_local_black)
        else -> stringResource(R.string.xiangqi_player_you)
    }

    GlassSurface(
        modifier = Modifier.fillMaxWidth().clickable { onContinue() },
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
                        text = modeText.uppercase(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp)
                    )
                }
                Text(
                    text = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(item.updatedAt)),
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
                SideMark(
                    label = stringResource(R.string.xiangqi_side_red),
                    name = redName,
                    color = MaterialTheme.colorScheme.error,
                    background = MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
                    border = MaterialTheme.colorScheme.error.copy(alpha = 0.3f),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp)
                ) {
                    Box(modifier = Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)))))
                    Text(stringResource(R.string.xiangqi_vs_short), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp))
                    Box(modifier = Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), Color.Transparent))))
                }

                SideMark(
                    label = stringResource(R.string.xiangqi_side_black),
                    name = blackName,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    background = MaterialTheme.colorScheme.primaryContainer,
                    border = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(text = item.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.height(4.dp))
            if (item.origin != null) {
                Text(
                    text = stringResource(R.string.xiangqi_setup_source) + ": " + item.origin.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.clickable { showOrigin = true },
                )
            }
            Text(
                text = when (item.status) {
                    GameStatus.NOT_STARTED -> stringResource(R.string.xiangqi_library_status_not_started)
                    GameStatus.PAUSED -> stringResource(R.string.xiangqi_library_status_paused)
                    GameStatus.PLAYING, GameStatus.CHECK -> stringResource(R.string.xiangqi_library_status_in_progress)
                    else -> stringResource(R.string.xiangqi_library_status_game_over)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // 副标题：找局时最先看的两项信息——手数与结果。缺了它们，列表里全是"已结束"。
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pluralStringResource(R.plurals.xiangqi_ply_count, item.plyCount, item.plyCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val resultText = localizedGameResultText(item.resultText)
                if (resultText.isNotBlank()) {
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = resultText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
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
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.xiangqi_rename_game),
                            tint = subtleTint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.xiangqi_delete_game),
                            tint = subtleTint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Right: analysis link
                Row(
                    modifier = Modifier.clickable { onAnalysis() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        // 进行中的局卡片点击就是进回放，"查看回放"在这里语义重叠，用「复盘」区分
                        text = stringResource(
                            if (item.status.isFinished()) {
                                R.string.xiangqi_library_open_analysis
                            } else {
                                R.string.xiangqi_library_review
                            },
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArrowForwardIos, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    val origin = item.origin
    if (showOrigin && origin != null) {
        XiangqiOriginDialog(
            origin = origin,
            onContinueSource = { showOrigin = false; onContinueSource() },
            onDismiss = { showOrigin = false },
        )
    }

    if (showDeleteConfirm) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.xiangqi_delete_confirm_title)) },
            text = { Text(stringResource(R.string.xiangqi_delete_confirm_message)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                },
                colors = dangerTextButtonColors(),
                ) {
                    Text(stringResource(R.string.xiangqi_confirm))
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDeleteConfirm = false }, colors = accentTextButtonColors()) {
                    Text(stringResource(R.string.xiangqi_cancel))
                }
            },
        )
    }

    if (showRenameDialog) {
        RenameGameDialog(
            currentTitle = item.title,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newTitle ->
                showRenameDialog = false
                onRename(newTitle)
            },
        )
    }
}

@Composable
private fun SideMark(
    label: String,
    name: String,
    color: Color,
    background: Color,
    border: Color,
) {
    Column(
        modifier = Modifier.widthIn(max = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(background, CircleShape)
                .border(1.dp, border, CircleShape),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = name,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = label,
            color = color,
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
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(currentTitle) }
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.xiangqi_rename_game)) },
        text = {
            GlassOutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.xiangqi_rename_hint)) },
                singleLine = true,
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank(),
                colors = accentTextButtonColors(),
            ) {
                Text(stringResource(R.string.xiangqi_confirm))
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss, colors = accentTextButtonColors()) {
                Text(stringResource(R.string.xiangqi_cancel))
            }
        },
    )
}

/** 终局判定：只有这些状态点卡片时才按"复盘"处理。 */
private fun GameStatus.isFinished(): Boolean = when (this) {
    GameStatus.RED_WINS, GameStatus.BLACK_WINS, GameStatus.DRAW, GameStatus.RESIGNED -> true
    else -> false
}
