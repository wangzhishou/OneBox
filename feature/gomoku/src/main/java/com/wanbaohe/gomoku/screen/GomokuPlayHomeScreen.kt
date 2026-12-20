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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.MoreHoriz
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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUploadFile
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.boardgame.R as BoardGameR
import com.wanbaohe.boardgame.ui.BoardCover
import com.wanbaohe.boardgame.ui.BoardGamePillButton
import com.wanbaohe.gomoku.R
import com.wanbaohe.gomoku.application.dto.engineSlotFor
import com.wanbaohe.gomoku.application.port.outbound.EngineSlot
import com.wanbaohe.gomoku.domain.SetupPositionValidator
import com.wanbaohe.gomoku.domain.model.Side
import com.wanbaohe.gomoku.router.screenLogic.GomokuRouterComponent
import com.wanbaohe.boardgame.engine.EngineWeights
import com.wanbaohe.gomoku.ui.GomokuOpponentPicker
import com.wanbaohe.gomoku.ui.board.GomokuBoard
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn

@Composable
fun GomokuPlayHomeScreen(component: GomokuRouterComponent, modifier: Modifier = Modifier) {
    val defaults by component.gomokuAiConfig.collectAsState()
    val working by component.currentAIEngine.collectAsState()
    val duelA by component.duelEngineA.collectAsState()
    val duelB by component.duelEngineB.collectAsState()
    val state = remember(component.preparation, defaults, working, duelA, duelB,
        component.isRestoringRecentGame, component.isStartingPreparation) { component.preparationUiState() }
    var pickingSide by remember { mutableStateOf<Side?>(null) }
    var showOrigin by remember { mutableStateOf(false) }
    var importFen by remember { mutableStateOf(false) }
    val onNavigate = LocalOnNavigate.current
    val aiChatTitle = stringResource(com.shifenmiao.core.R.string.ai_chat_title)
    val aiCreatePrefill = stringResource(com.shifenmiao.core.R.string.ai_prefill_gomoku)
    val setup = component.preparationSetupDraft
    if (setup != null) {
        GomokuSetupScreen(
            setup, component::updatePreparationSetup, component::cancelPreparationSetup, component::finishPreparationSetup,
            modifier = modifier,
            busy = state.isUpdating,
            bottomSide = state.humanOrBottomSide(),
        )
        return
    }
    val issue = remember(state.boardState) { SetupPositionValidator.validate(state.boardState) }
    Column(
        modifier = modifier.fillMaxSize().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val localEngineState by component.engineState.collectAsState()
        GomokuPlayersRow(
            state, { pickingSide = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            emphasizeVs = true,
            onShowOrigin = if (state.origin != null) ({ showOrigin = true }) else null,
            onSwapSides = if (component.canSwapPreparationSides) component::swapPreparationSides else null,
            localEnginePackaged = component.isLocalEnginePackaged,
            localEngineInstalled = localEngineState is EngineWeights.InstallState.Installed,
        )
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Box(contentAlignment = Alignment.Center) {
                GomokuBoard(state.boardState, null, emptySet(), { _, _ -> }, bottomSide = state.humanOrBottomSide())
                if (component.isRestoringRecentGame) {
                    CircularProgressIndicator()
                } else {
                    BoardCover {
                        BoardGamePillButton(
                            label = stringResource(
                                if (state.isUpdating) R.string.gomoku_starting else BoardGameR.string.boardgame_start_play,
                            ),
                            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePlay,
                            onClick = component::startPreparation,
                            enabled = state.isLoaded && !state.isUpdating && issue == null,
                            primary = true,
                        )
                    }
                }
            }
        }
        if (issue != null) {
            Text(setupIssueText(issue), maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp))
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val barEnabled = state.isLoaded && !state.isUpdating
            BoardGamePillButton(
                label = stringResource(BoardGameR.string.boardgame_setup_action),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGridOn,
                onClick = component::beginPreparationSetup,
                enabled = barEnabled,
                compact = true,
                modifier = Modifier.weight(1f),
            )
            BoardGamePillButton(
                label = stringResource(R.string.gomoku_bar_import),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUploadFile,
                onClick = { importFen = true },
                enabled = barEnabled,
                compact = true,
                modifier = Modifier.weight(1f),
            )
            BoardGamePillButton(
                label = stringResource(R.string.gomoku_bar_ai_create),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic,
                onClick = {
                    onNavigate(
                        Screen.AITabChatScreen(
                            Conversation(
                                entryType = AIConversationEntryType.ASSISTANT,
                                title = aiChatTitle,
                                template = aiCreatePrefill,
                            )
                        )
                    )
                },
                enabled = barEnabled,
                compact = true,
                modifier = Modifier.weight(1f),
            )
            NewGameDropMenu(
                component.libraryComponent, Modifier.weight(1f), openAbove = true,
                trigger = { onClick ->
                    BoardGamePillButton(
                        label = stringResource(BoardGameR.string.boardgame_more),
                        icon = Icons.Outlined.MoreHoriz,
                        onClick = onClick,
                        enabled = barEnabled,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            )
        }
    }
    pickingSide?.let { side ->
        val engines by component.allAiEngines.collectAsState()
        val models by component.modelsByProvider.collectAsState()
        val engine = when (component.preparation.setup.mode.engineSlotFor(side)) {
            EngineSlot.FAST -> working
            EngineSlot.DUEL_A -> duelA
            EngineSlot.DUEL_B -> duelB
        }
        GomokuOpponentPicker(
            component.localEngine,
            component.preparationAiConfig(side), engine, engines, models,
            { component.switchPreparationAi(side, it) },
            { selected, model -> component.switchPreparationModel(side, selected, model) },
            { pickingSide = null })
    }
    if (importFen) {
        val importedFenTitle = stringResource(R.string.gomoku_imported_fen_title)
        GomokuImportDialog(
            title = stringResource(BoardGameR.string.boardgame_import_dialog_title),
            hint = stringResource(R.string.gomoku_import_hint_fen),
            onDismiss = { importFen = false },
            onConfirm = { text ->
                component.libraryComponent.importFen("", text, importedFenTitle)
                importFen = false
            },
        )
    }
    state.origin?.let { origin ->
        if (showOrigin) GomokuOriginDialog(origin,
            { showOrigin = false; component.libraryComponent.openSourceGame(origin.gameId) }, { showOrigin = false })
    }
}
