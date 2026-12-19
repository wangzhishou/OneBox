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

package com.wanbaohe.gomoku.screen

import com.wanbaohe.boardgame.R as BoardGameR
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.storage.RemoteConfigStorage
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.utils.ActionUtils
import com.wanbaohe.gomoku.R
import com.wanbaohe.gomoku.component.GomokuLibraryComponent
import com.wanbaohe.gomoku.di.GomokuOnlineEntryPoint
import com.wanbaohe.gomoku.domain.model.Side
import dagger.hilt.android.EntryPointAccessors
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGroup
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRobot
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePsychology
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScience
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUploadFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistoryEdu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import androidx.compose.ui.platform.LocalContext
import com.wanbaohe.boardgame.ui.accentTextButtonColors

@Composable
fun NewGameDropMenu(
    component: GomokuLibraryComponent,
    modifier: Modifier = Modifier,
    label: String? = null,
    openAbove: Boolean = false,
    trigger: (@Composable (onClick: () -> Unit) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    var importFen by remember { mutableStateOf(false) }
    var importJson by remember { mutableStateOf(false) }
    var showOnlineMatch by remember { mutableStateOf(false) }
    val onNavigate = component.onNavigate
    val aiChatTitle = stringResource(com.shifenmiao.core.R.string.ai_chat_title)
    val aiCreateFallback = stringResource(com.shifenmiao.core.R.string.ai_chat_quick_start_20)

    val localTitle = stringResource(BoardGameR.string.boardgame_mode_local)
    val aiTitle = stringResource(BoardGameR.string.boardgame_mode_ai)
    val aiVsAiTitle = stringResource(R.string.gomoku_mode_ai_vs_ai)
    val importedGameTitle = stringResource(BoardGameR.string.boardgame_imported_game_title)
    val importedFenTitle = stringResource(R.string.gomoku_imported_fen_title)

    Box(modifier = modifier) {
        val rotation by animateFloatAsState(
            targetValue = if (expanded) 45f else 0f,
            animationSpec = tween(300),
            label = "menu_rotation",
        )
        if (trigger != null) {
            trigger { expanded = !expanded }
        } else if (label != null) {
            TextButton(onClick = { expanded = !expanded }, colors = accentTextButtonColors()) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else GlassIconButton(onClick = { expanded = !expanded }) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                contentDescription = stringResource(R.string.gomoku_more_modes),
                modifier = Modifier.rotate(rotation),
            )
        }

        EnhancedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            // 锚定整个触发区域(底栏胶囊用 weight 撑宽,默认只量到左上角 48dp)
            modifier = Modifier.matchParentSize(),
            expandUp = openAbove,
            maxWidth = 220.dp,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                MenuItem(
                    label = stringResource(R.string.gomoku_new_local_game),
                    icon = {
                        Icon(
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistoryEdu,
                            null,
                            Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        expanded = false
                        component.createLocalGame(localTitle)
                    },
                )
                MenuItem(
                    label = stringResource(R.string.gomoku_new_ai_as_black),
                    icon = {
                        Icon(
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRobot,
                            null,
                            Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        expanded = false
                        component.startAiGame(aiTitle, Side.BLACK)
                    },
                )
                MenuItem(
                    label = stringResource(R.string.gomoku_new_ai_as_white),
                    icon = {
                        Icon(
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePsychology,
                            null,
                            Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        expanded = false
                        component.startAiGame(aiTitle, Side.WHITE)
                    },
                )
                MenuItem(
                    label = stringResource(R.string.gomoku_new_ai_vs_ai),
                    icon = {
                        Icon(
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScience,
                            null,
                            Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        expanded = false
                        component.startAiVsAiGame(aiVsAiTitle)
                    },
                )

                Spacer(modifier = Modifier.height(4.dp))

                MenuItem(
                    label = stringResource(R.string.gomoku_new_online_game),
                    icon = {
                        Icon(
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGroup,
                            null,
                            Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        expanded = false
                        ActionUtils.showLogin(source = "gomoku_online") {
                            showOnlineMatch = true
                        }
                    },
                )

                MenuItem(
                    label = stringResource(R.string.gomoku_new_ai_create),
                    icon = {
                        Icon(
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic,
                            null,
                            Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        expanded = false
                        val prompts = RemoteConfigStorage.getRemoteConfig().chatQuickStartPrompts
                        onNavigate(
                            Screen.AITabChatScreen(
                                Conversation(
                                    entryType = AIConversationEntryType.ASSISTANT,
                                    title = aiChatTitle,
                                    template = prompts?.getOrNull(19)?.takeIf { it.isNotBlank() }
                                        ?: aiCreateFallback,
                                )
                            )
                        )
                    },
                )

                Spacer(modifier = Modifier.height(4.dp))

                MenuItem(
                    label = stringResource(R.string.gomoku_import_fen),
                    icon = {
                        Icon(
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUploadFile,
                            null,
                            Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        expanded = false
                        // 纯本地能力，不加登录门控（与「本地双人」口径一致）
                        importFen = true
                    },
                )
                MenuItem(
                    label = stringResource(R.string.gomoku_import_json),
                    icon = {
                        Icon(
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUploadFile,
                            null,
                            Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        expanded = false
                        importJson = true
                    },
                )
            }
        }
    }

    if (importFen) {
        GomokuImportDialog(
            title = stringResource(BoardGameR.string.boardgame_import_dialog_title),
            hint = stringResource(R.string.gomoku_import_hint_fen),
            onDismiss = { importFen = false },
            onConfirm = { text ->
                component.importFen("", text, importedFenTitle)
                importFen = false
            },
        )
    }

    if (importJson) {
        GomokuImportDialog(
            title = stringResource(BoardGameR.string.boardgame_import_dialog_title),
            hint = stringResource(R.string.gomoku_import_hint_json),
            onDismiss = { importJson = false },
            onConfirm = { text ->
                component.importJson("", text, importedGameTitle)
                importJson = false
            },
        )
    }

    if (showOnlineMatch) {
        val context = LocalContext.current
        val entryPoint = remember {
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                GomokuOnlineEntryPoint::class.java,
            )
        }
        val onlinePlay = remember { entryPoint.gomokuOnlinePlayUseCase() }

        OnlineMatchScreen(
            onlinePlay = onlinePlay,
            onDismiss = { showOnlineMatch = false },
            onMatchReady = { roomId, mySide, opponentName, opponentAvatarUrl, initialFen ->
                showOnlineMatch = false
                component.createOnlineGame(roomId, mySide, opponentName, opponentAvatarUrl, initialFen)
            },
        )
    }

}

@Composable
private fun MenuItem(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon()
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
