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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.ai.AIConversationEntryType
import com.shifenmiao.model.ai.Conversation
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUploadFile
import com.wanbaohe.boardgame.R as BoardGameR
import com.wanbaohe.boardgame.engine.EngineWeights
import com.wanbaohe.boardgame.model.BoardGameAction
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.ui.ActionBar
import com.wanbaohe.boardgame.ui.BoardGameAdaptiveStage
import com.wanbaohe.boardgame.ui.BoardGameToolButton
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.xiangqi.R
import com.wanbaohe.xiangqi.application.dto.engineSlotFor
import com.wanbaohe.xiangqi.domain.SetupPositionValidator
import com.wanbaohe.xiangqi.domain.model.Side
import com.wanbaohe.xiangqi.router.screenLogic.XiangqiRouterComponent
import com.wanbaohe.xiangqi.ui.XiangqiOpponentPicker
import com.wanbaohe.xiangqi.ui.board.XiangqiBoard
import com.wanbaohe.xiangqi.ui.board.xiangqiBoardAspectRatio

@Composable
fun XiangqiPlayHomeScreen(component: XiangqiRouterComponent, modifier: Modifier = Modifier) {
    val defaults by component.xiangqiAiConfig.collectAsState()
    val workingModel by component.currentAIEngine.collectAsState()
    val duelA by component.duelEngineA.collectAsState()
    val duelB by component.duelEngineB.collectAsState()
    val localEngine by component.localEngineInstallState.collectAsState()
    val state = remember(component.preparation, defaults, workingModel, duelA, duelB, component.isRestoringRecentGame, component.isStartingPreparation) {
        component.preparationUiState()
    }
    var pickingSide by remember { mutableStateOf<Side?>(null) }
    var showOrigin by remember { mutableStateOf(false) }
    var importFen by remember { mutableStateOf(false) }
    val onNavigate = LocalOnNavigate.current
    val aiChatTitle = stringResource(com.shifenmiao.core.R.string.ai_chat_title)
    val aiCreatePrefill = stringResource(com.shifenmiao.core.R.string.ai_prefill_xiangqi)
    val setup = component.preparationSetupDraft

    if (setup != null) {
        XiangqiSetupScreen(
            draft = setup,
            onDraftChange = component::updatePreparationSetup,
            onCancel = component::cancelPreparationSetup,
            onConfirm = component::finishPreparationSetup,
            modifier = modifier,
        )
        return
    }

    val issue = remember(state.boardState) { SetupPositionValidator.validate(state.boardState) }
    val canStart = state.isLoaded && !state.isUpdating && issue == null && !component.isRestoringRecentGame
    val barEnabled = state.isLoaded && !state.isUpdating

    BoardGameAdaptiveStage(
        modifier = modifier,
        boardKind = BoardGameKind.XIANGQI,
        header = {
            XiangqiPlayersRow(
                state = state,
                onPickAiFor = { pickingSide = it },
                onShowOrigin = { showOrigin = true },
                onSwapSides = if (component.canSwapPreparationSides) component::swapPreparationSides else null,
                modifier = Modifier.fillMaxWidth(),
                localEnginePackaged = component.isLocalEnginePackaged,
                localEngineInstalled = localEngine is EngineWeights.InstallState.Installed,
            )
        },
        companionHeader = {
            XiangqiPlayersRow(
                state = state,
                onPickAiFor = { pickingSide = it },
                onShowOrigin = { showOrigin = true },
                onSwapSides = if (component.canSwapPreparationSides) component::swapPreparationSides else null,
                modifier = Modifier.fillMaxWidth(),
                localEnginePackaged = component.isLocalEnginePackaged,
                localEngineInstalled = localEngine is EngineWeights.InstallState.Installed,
                vertical = true,
            )
        },
        controls = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (issue != null) {
                    Text(
                        setupIssueText(issue),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                ActionBar(
                    modifier = Modifier.fillMaxWidth(),
                    actions = listOf(
                        BoardGameAction(
                            icon = Icons.Outlined.LinePlay,
                            contentDescription = stringResource(
                                if (state.isUpdating) R.string.xiangqi_setup_starting else R.string.xiangqi_start_play,
                            ),
                            enabled = canStart,
                            selected = canStart,
                            onClick = component::startPreparation,
                        ),
                        BoardGameAction(
                            icon = Icons.Outlined.LineGridOn,
                            contentDescription = stringResource(R.string.xiangqi_setup_action),
                            enabled = barEnabled,
                            onClick = component::beginPreparationSetup,
                        ),
                        BoardGameAction(
                            icon = Icons.Outlined.LineUploadFile,
                            contentDescription = stringResource(R.string.xiangqi_bar_import),
                            enabled = barEnabled,
                            onClick = { importFen = true },
                        ),
                        BoardGameAction(
                            icon = Icons.Outlined.LineMagic,
                            contentDescription = stringResource(R.string.xiangqi_bar_ai_create),
                            enabled = barEnabled,
                            onClick = {
                                onNavigate(
                                    Screen.AITabChatScreen(
                                        Conversation(
                                            entryType = AIConversationEntryType.ASSISTANT,
                                            title = aiChatTitle,
                                            template = aiCreatePrefill,
                                        ),
                                    ),
                                )
                            },
                        ),
                    ),
                ) {
                    NewGameDropMenu(
                        component = component.libraryComponent,
                        modifier = Modifier.weight(1f),
                        openAbove = true,
                        trigger = { openMenu ->
                            BoardGameToolButton(
                                icon = Icons.Outlined.LineMore,
                                label = stringResource(BoardGameR.string.boardgame_more),
                                onClick = openMenu,
                                enabled = barEnabled,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                    )
                }
            }
        },
    ) {
        // 去掉白雾遮罩，呈现通透实体名木棋盘；轻触盘面即可无缝开局
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val aspect = xiangqiBoardAspectRatio(maxWidth.value, maxHeight.value)
            Box(contentAlignment = Alignment.Center) {
                XiangqiBoard(
                    boardState = state.boardState,
                    selectedPoint = null,
                    candidateTargets = emptySet(),
                    onCellTap = { _, _ -> if (canStart) component.startPreparation() },
                    bottomSide = state.bottomSide(),
                    boardAspectRatio = aspect,
                )
                if (component.isRestoringRecentGame) {
                    CircularProgressIndicator()
                }
            }
        }
    }

    pickingSide?.let { side ->
        val engines by component.allAiEngines.collectAsState()
        val models by component.modelsByProvider.collectAsState()
        val engine = when (component.preparation.setup.mode.engineSlotFor(side)) {
            com.wanbaohe.xiangqi.application.port.outbound.EngineSlot.FAST -> workingModel
            com.wanbaohe.xiangqi.application.port.outbound.EngineSlot.DUEL_A -> duelA
            com.wanbaohe.xiangqi.application.port.outbound.EngineSlot.DUEL_B -> duelB
        }
        XiangqiOpponentPicker(
            config = component.preparationAiConfig(side),
            workingEngine = engine,
            allEngines = engines,
            modelsByProvider = models,
            localEnginePackaged = component.isLocalEnginePackaged,
            localEngineState = localEngine,
            onSourceSelected = { component.switchPreparationAi(side, it) },
            onModelSelected = { selectedEngine, model -> component.switchPreparationModel(side, selectedEngine, model) },
            onDismiss = { pickingSide = null },
            onDownloadLocalEngine = component::downloadLocalEngine,
            onCancelLocalEngineDownload = component::cancelLocalEngineDownload,
        )
    }
    if (importFen) {
        val importedFenTitle = stringResource(R.string.xiangqi_imported_fen_title)
        XiangqiImportDialog(
            title = stringResource(R.string.xiangqi_import_dialog_title),
            hint = stringResource(R.string.xiangqi_import_hint_fen),
            onDismiss = { importFen = false },
            onConfirm = { text ->
                component.libraryComponent.importFen("", text, importedFenTitle)
                importFen = false
            },
        )
    }
    val origin = state.origin
    if (showOrigin && origin != null) {
        XiangqiOriginDialog(
            origin = origin,
            onContinueSource = { showOrigin = false; component.libraryComponent.openSourceGame(origin.gameId) },
            onDismiss = { showOrigin = false },
        )
    }
}
