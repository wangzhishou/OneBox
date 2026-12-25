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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreenExit
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.ui.BoardGameAdaptiveStage
import com.wanbaohe.boardgame.ui.VerticalPlayersPanel
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.utils.BaseUtils
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRedo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.wanbaohe.core.ui.utils.capturable.CaptureController
import com.wanbaohe.core.ui.utils.capturable.capturable
import com.wanbaohe.core.ui.utils.capturable.rememberCaptureController
import com.wanbaohe.core.ui.utils.provider.LocalImageShareProvider
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.boardgame.R as BoardGameR
import com.wanbaohe.boardgame.model.BoardGameAction
import com.wanbaohe.boardgame.model.PlayerBarData
import com.wanbaohe.boardgame.ui.ActionBar
import com.wanbaohe.boardgame.ui.BoardGameOverOverlay
import com.wanbaohe.boardgame.ui.BoardGameToolButton
import com.wanbaohe.boardgame.ui.BoardResultBadge
import com.wanbaohe.boardgame.ui.BoardStartOverlay
import com.wanbaohe.boardgame.ui.LocalBoardGameImmersiveModeState
import com.wanbaohe.boardgame.ui.PlayersBar
import com.wanbaohe.gomoku.R
import com.wanbaohe.gomoku.application.dto.GameAiPlayerConfig
import com.wanbaohe.gomoku.application.port.outbound.MoveDecision
import com.wanbaohe.gomoku.component.GomokuGameComponent
import com.wanbaohe.gomoku.component.GomokuGameUiState
import com.wanbaohe.gomoku.data.TextExportLabels
import com.wanbaohe.gomoku.domain.Notation
import com.wanbaohe.gomoku.domain.model.ConnectionState
import com.wanbaohe.gomoku.domain.model.GameMode
import com.wanbaohe.gomoku.domain.model.GameStatus
import com.wanbaohe.gomoku.domain.model.PlayerType
import com.wanbaohe.gomoku.domain.model.Side
import com.wanbaohe.gomoku.presentation.localizedGameResultText
import com.wanbaohe.boardgame.engine.EngineWeights
import com.wanbaohe.boardgame.ui.OfflineEngineInlineBanner
import com.wanbaohe.gomoku.ui.GomokuOpponentPicker
import com.wanbaohe.gomoku.ui.board.GomokuBoard
import kotlinx.coroutines.launch
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.boardgame.ui.accentTextButtonColors
import com.wanbaohe.boardgame.ui.dangerTextButtonColors
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn

@Composable
fun GomokuGameScreen(component: GomokuGameComponent, modifier: Modifier = Modifier, showChrome: Boolean = true) {
    val state = component.uiState
    val setup = component.setupDraft
    if (setup != null) {
        GomokuSetupScreen(
            setup, component::updateSetup, component::cancelSetup, component::finishSetup,
            modifier = modifier,
            busy = state.isUpdating,
            preservesOriginal = state.status != GameStatus.NOT_STARTED,
            bottomSide = state.humanOrBottomSide(),
        )
        return
    }
    var exportDialog by remember { mutableStateOf(false) }
    var pickingSide by remember { mutableStateOf<Side?>(null) }
    var showOrigin by remember { mutableStateOf(false) }
    val exportLabels = TextExportLabels(
        stringResource(R.string.gomoku_export_header),
        stringResource(R.string.gomoku_export_title_label),
        stringResource(R.string.gomoku_export_initial_fen_label),
        stringResource(R.string.gomoku_export_result_label),
        stringResource(R.string.gomoku_setup_source),
    )
    val resultText = localizedGameResultText(state.status)
    val capture = rememberCaptureController()
    val scope = rememberCoroutineScope()
    val shareProvider = LocalImageShareProvider.current
    var isCapturing by remember { mutableStateOf(false) }
    fun shareScreenshot() {
        scope.launch {
            isCapturing = true
            runCatching {
                withFrameNanos { }
                withFrameNanos { }
                val bitmap = capture.bitmap()
                shareProvider.shareImage(
                    ImageInfo(width = bitmap.width, height = bitmap.height, imageFormat = ImageFormat.Png.Lossless, originalUri = "gomoku_screenshot"),
                    bitmap,
                ) { isCapturing = false }
            }.onFailure { isCapturing = false }
        }
    }
    val content: @Composable (Modifier) -> Unit = { contentModifier ->
        GameContent(component, contentModifier, capture, isCapturing, { exportDialog = true }, { pickingSide = it }, { showOrigin = true })
    }
    if (showChrome) {
        BaseScreen(title = state.title.ifBlank { stringResource(R.string.gomoku_game_title) }, onGoBack = component.onGoBack) {
            content(Modifier.fillMaxSize())
        }
    } else content(modifier)

    if (exportDialog) {
        ExportDialog(state.exportContent, component::exportFen, component::exportJson,
            { component.exportText(exportLabels, resultText) },
            { exportDialog = false; component.dismissExport() },
            onShareImage = ::shareScreenshot, isSharingImage = isCapturing)
    }
    if (component.showResignConfirm) {
        ConfirmDialog(BoardGameR.string.boardgame_resign_confirm_title, BoardGameR.string.boardgame_resign_confirm_message,
            component::resign, { component.showResignConfirm = false }, danger = true)
    }
    if (component.showRestartConfirm) {
        ConfirmDialog(R.string.gomoku_restart_confirm_title, R.string.gomoku_restart_confirm_message,
            component::restart, { component.showRestartConfirm = false })
    }
    if (component.showStandardGameConfirm) {
        ConfirmDialog(R.string.gomoku_empty_game, R.string.gomoku_empty_game_confirm,
            component::prepareStandardGame, { component.showStandardGameConfirm = false })
    }
    if (component.showRenameDialog) {
        var title by remember { mutableStateOf(state.title) }
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { component.showRenameDialog = false },
            title = { Text(stringResource(BoardGameR.string.boardgame_rename_game)) },
            text = { GlassOutlinedTextField(value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(BoardGameR.string.boardgame_rename_hint)) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { component.renameGame(title) }, enabled = title.isNotBlank(), colors = accentTextButtonColors()) {
                Text(stringResource(BoardGameR.string.boardgame_confirm)) } },
            dismissButton = { TextButton(onClick = { component.showRenameDialog = false }, colors = accentTextButtonColors()) { Text(stringResource(BoardGameR.string.boardgame_cancel)) } },
        )
    }
    pickingSide?.let { side ->
        val engines by component.allAiEngines.collectAsState()
        val models by component.modelsByProvider.collectAsState()
        GomokuOpponentPicker(
            component.localEngine,
            component.savedAiConfig(side) ?: GameAiPlayerConfig.capture(component.currentSourceForSide(side), component.currentEngineForSide(side)),
            component.currentEngineForSide(side), engines, models,
            { component.switchAiSourceForSide(side, it) },
            { engine, model -> component.switchAiModelForSide(side, engine, model) },
            { pickingSide = null },
        )
    }
    state.origin?.let { origin ->
        if (showOrigin) GomokuOriginDialog(origin, { showOrigin = false; component.openSourceGame() }, { showOrigin = false })
    }
}

@Composable
private fun ConfirmDialog(
    title: Int,
    message: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
) {
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(message)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = if (danger) dangerTextButtonColors() else accentTextButtonColors(),
            ) { Text(stringResource(BoardGameR.string.boardgame_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, colors = accentTextButtonColors()) { Text(stringResource(BoardGameR.string.boardgame_cancel)) } },
    )
}

@Composable
private fun GameContent(
    component: GomokuGameComponent,
    modifier: Modifier,
    capture: CaptureController,
    isCapturing: Boolean,
    onExport: () -> Unit,
    onPickAi: (Side) -> Unit,
    onShowOrigin: () -> Unit,
) {
    val state = component.uiState
    val lastMove = state.history.firstOrNull { it.ply == state.currentPly }?.let { Notation.parse(it.moveUcci) }
    val resultText = localizedGameResultText(state.status)
    val fallback = state.history.firstOrNull { it.ply == state.currentPly && MoveDecision.isLocalFallback(it.aiReason) }
    val disconnected = state.mode == GameMode.ONLINE_PVP && state.onlineConnectionState in
        setOf(ConnectionState.OPPONENT_DISCONNECTED, ConnectionState.ERROR)
    val localEngineState by component.engineState.collectAsState()
    BoardGameAdaptiveStage(
        modifier = modifier,
        boardKind = BoardGameKind.GOMOKU,
        captureModifier = Modifier.capturable(capture),
        hideQuickBar = isCapturing,
        header = {
            GomokuPlayersRow(
                state, onPickAi, Modifier.fillMaxWidth(),
                onShowOrigin = if (state.origin != null) onShowOrigin else null,
                localEnginePackaged = component.isLocalEnginePackaged,
                localEngineInstalled = localEngineState is EngineWeights.InstallState.Installed,
            )
        },
        companionHeader = {
            GomokuPlayersRow(
                state, onPickAi, Modifier.fillMaxWidth(),
                onShowOrigin = if (state.origin != null) onShowOrigin else null,
                localEnginePackaged = component.isLocalEnginePackaged,
                localEngineInstalled = localEngineState is EngineWeights.InstallState.Installed,
                vertical = true,
            )
        },
        companionMiddle = {
            GomokuLiveMovesCompanionCard(
                state = state,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        },
        controls = {
            GameControls(component, onExport, onShowOrigin)
        },
        boardOverlay = if (state.errorMessage.isNotBlank() || fallback != null || disconnected) {
            {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    style = GlassStyle.Regular,
                    shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                    borderWidth = 0.dp,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (state.errorMessage.isNotBlank()) {
                            Text(
                                stringResource(
                                    when (state.errorMessage) {
                                        "AI_OPPONENT_UNAVAILABLE" -> R.string.gomoku_ai_opponent_unavailable
                                        "GAME_MISSING" -> BoardGameR.string.boardgame_game_missing
                                        else -> R.string.gomoku_ai_failed
                                    },
                                ),
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall,
                            )
                            Row(Modifier.fillMaxWidth()) {
                                TextButton(
                                    onClick = component::retryAiMove, modifier = Modifier.weight(1f),
                                    enabled = state.status == GameStatus.PLAYING && !state.isUpdating,
                                    colors = accentTextButtonColors(),
                                ) {
                                    Text(stringResource(R.string.gomoku_retry_ai), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (state.playerTypeFor(state.boardState.sideToMove) == PlayerType.LLM) {
                                    TextButton(onClick = { onPickAi(state.boardState.sideToMove) }, modifier = Modifier.weight(1f), colors = accentTextButtonColors()) {
                                        Text(stringResource(R.string.gomoku_change_opponent), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                TextButton(onClick = component::dismissError, modifier = Modifier.weight(1f), colors = accentTextButtonColors()) {
                                    Text(stringResource(BoardGameR.string.boardgame_close), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        if (fallback != null) {
                            Text(
                                stringResource(R.string.gomoku_ai_local_fallback_title), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OfflineEngineInlineBanner(
                                engineName = component.localEngine.title,
                                packaged = component.isLocalEnginePackaged,
                                state = localEngineState,
                                totalBytes = component.localEngine.weights.bytes,
                                onDownload = component.localEngine.weights::startDownload,
                                onCancel = component.localEngine.weights::cancelDownload,
                                compact = true,
                            )
                        }
                        if (disconnected) {
                            Text(
                                stringResource(R.string.gomoku_signaling_disconnected), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }
        } else null,
    ) {
        Box(contentAlignment = Alignment.Center) {
            GomokuBoard(
                state.boardState, state.interaction.selectedPoint, state.interaction.candidateTargets,
                component::onCellTap, bottomSide = state.humanOrBottomSide(), lastMove = lastMove,
                forExport = isCapturing,
            )
            if (!state.isLoaded) CircularProgressIndicator()
            if (state.isLoaded && (state.status == GameStatus.NOT_STARTED || state.status == GameStatus.PAUSED)) {
                BoardStartOverlay(
                    stringResource(
                        if (state.isUpdating) R.string.gomoku_starting
                        else if (state.status == GameStatus.PAUSED) BoardGameR.string.boardgame_resume_action else BoardGameR.string.boardgame_start_play,
                    ),
                    component::start,
                )
            }
            if (resultText.isNotBlank() && component.showGameOverOverlay) {
                BoardGameOverOverlay(
                    resultTitle = resultText,
                    restartLabel = stringResource(BoardGameR.string.boardgame_game_over_play_again),
                    reviewLabel = stringResource(BoardGameR.string.boardgame_game_over_review),
                    backLabel = stringResource(BoardGameR.string.boardgame_game_over_back),
                    onRestart = component::restart,
                    onReview = component::openAnalysis,
                    onBack = component.onGoBack,
                    emphasizeResult = state.status != GameStatus.DRAW,
                    resultColor = gameOverTitleColor(state.status, state.winnerSide),
                    dismissLabel = stringResource(BoardGameR.string.boardgame_close),
                    onDismiss = { component.showGameOverOverlay = false },
                )
            }
            if (resultText.isNotBlank() && !component.showGameOverOverlay) {
                BoardResultBadge(
                    label = resultText,
                    onClick = { component.showGameOverOverlay = true },
                    accentColor = gameOverTitleColor(state.status, state.winnerSide),
                )
            }
        }
    }
}

@Composable
private fun GomokuLiveMovesCompanionCard(
    state: GomokuGameUiState,
    modifier: Modifier = Modifier,
) {
    val visible = remember(state.history, state.currentPly) {
        state.history.filter { it.ply <= state.currentPly }
    }
    GlassSurface(
        modifier = modifier,
        style = GlassStyle.Regular,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(BoardGameR.string.boardgame_live_moves),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${visible.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (visible.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.gomoku_no_history),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val pairs = remember(visible) { visible.chunked(2) }
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    pairs.forEachIndexed { idx, pair ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${idx + 1}.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(28.dp),
                            )
                            Text(
                                text = pair.getOrNull(0)?.moveUcci.orEmpty().uppercase(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = pair.getOrNull(1)?.moveUcci.orEmpty().uppercase(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun GomokuGameUiState.humanOrBottomSide(): Side = when (mode) {
    GameMode.HUMAN_VS_LLM -> if (blackPlayerType == PlayerType.HUMAN) Side.BLACK else Side.WHITE
    GameMode.ONLINE_PVP -> onlineMySide
    else -> Side.BLACK
}

internal fun GomokuGameUiState.playerTypeFor(side: Side): PlayerType =
    if (side == Side.BLACK) blackPlayerType else whitePlayerType

@Composable
internal fun GomokuPlayersRow(
    state: GomokuGameUiState,
    onPickAiFor: (Side) -> Unit,
    modifier: Modifier = Modifier,
    emphasizeVs: Boolean = false,
    onShowOrigin: (() -> Unit)? = null,
    onSwapSides: (() -> Unit)? = null,
    localEnginePackaged: Boolean = false,
    localEngineInstalled: Boolean = false,
    vertical: Boolean = false,
) {
    val login = LocalLoginState.current
    val humanName = if (login.isLogin) {
        BaseUtils.getDisplayName(login.nickname, login.username).ifBlank { stringResource(BoardGameR.string.boardgame_player_you) }
    } else {
        stringResource(BoardGameR.string.boardgame_player_you)
    }
    val rightSide = state.humanOrBottomSide()
    val topData = gomokuPlayerData(state, rightSide.opposite(), humanName, login.avatar.orEmpty(), login.isLogin, onPickAiFor, localEnginePackaged, localEngineInstalled)
    val bottomData = gomokuPlayerData(state, rightSide, humanName, login.avatar.orEmpty(), login.isLogin, onPickAiFor, localEnginePackaged, localEngineInstalled)
    val vsLabel = stringResource(BoardGameR.string.boardgame_vs_short)
    val turnLabel = stringResource(R.string.gomoku_turn_badge)
    val onVsClick = onShowOrigin ?: onSwapSides
    val vsActionLabel = stringResource(
        when {
            onShowOrigin != null -> R.string.gomoku_setup_source
            onSwapSides != null -> BoardGameR.string.boardgame_swap_sides
            else -> BoardGameR.string.boardgame_vs_short
        },
    )
    if (vertical) {
        VerticalPlayersPanel(
            top = topData,
            bottom = bottomData,
            vsLabel = vsLabel,
            turnLabel = turnLabel,
            modifier = modifier,
            emphasizeVs = emphasizeVs,
            onVsClick = onVsClick,
            vsActionLabel = vsActionLabel,
        )
    } else {
        PlayersBar(
            top = topData,
            bottom = bottomData,
            vsLabel = vsLabel,
            turnLabel = turnLabel,
            modifier = modifier,
            emphasizeVs = emphasizeVs,
            onVsClick = onVsClick,
            vsActionLabel = vsActionLabel,
        )
    }
}

@Composable
private fun gomokuPlayerData(
    state: GomokuGameUiState, side: Side, humanName: String, humanAvatar: String,
    humanIsLoggedIn: Boolean, onPickAi: (Side) -> Unit,
    localEnginePackaged: Boolean = false,
    localEngineInstalled: Boolean = false,
): PlayerBarData {
    val type = state.playerTypeFor(side)
    val sideName = stringResource(if (side == Side.BLACK) BoardGameR.string.boardgame_side_black else BoardGameR.string.boardgame_side_white)
    val active = state.isLoaded && state.status == GameStatus.PLAYING && state.boardState.sideToMove == side
    val namedHuman = type == PlayerType.HUMAN && state.mode in setOf(GameMode.HUMAN_VS_LLM, GameMode.ONLINE_PVP)
    val name = when (type) {
        PlayerType.LLM -> (if (side == Side.BLACK) state.blackAiServiceName else state.whiteAiServiceName)
            .ifBlank { stringResource(BoardGameR.string.boardgame_player_ai) }
        PlayerType.REMOTE -> state.onlineOpponentName.ifBlank { stringResource(R.string.gomoku_player_remote) }
        PlayerType.HUMAN -> if (namedHuman) humanName else sideName
    }
    val detail = when {
        active && type == PlayerType.LLM && state.isAiThinking -> stringResource(BoardGameR.string.boardgame_thinking)
        active && type == PlayerType.HUMAN -> stringResource(R.string.gomoku_turn_badge)
        type == PlayerType.LLM -> if (side == Side.BLACK) state.blackAiModelName else state.whiteAiModelName
        else -> ""
    }
    val statusBadge = when {
        type != PlayerType.LLM || !localEnginePackaged -> ""
        localEngineInstalled -> stringResource(BoardGameR.string.boardgame_player_offline_badge)
        else -> stringResource(BoardGameR.string.boardgame_player_cloud_badge)
    }
    return PlayerBarData(
        name = name, subtitle = if (detail.isBlank()) sideName else "$sideName · $detail",
        avatarUrl = if (namedHuman) humanAvatar else if (type == PlayerType.REMOTE) state.onlineOpponentAvatarUrl else "",
        indicatorColor = if (side == Side.BLACK) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        isActiveTurn = active,
        onClick = if (type == PlayerType.LLM && state.isLoaded && !state.isUpdating) ({ onPickAi(side) }) else null,
        actionLabel = stringResource(R.string.gomoku_change_opponent),
        avatarIsLoggedIn = !namedHuman || humanIsLoggedIn,
        statusBadge = statusBadge,
        statusBadgeEmphasized = type == PlayerType.LLM && localEnginePackaged && !localEngineInstalled,
    )
}

/** 终局标题按胜方身份色:黑方 -> onSurface,白方 -> onSurfaceVariant(与双方条圆点一致) */
@Composable
private fun gameOverTitleColor(status: GameStatus, winnerSide: String): Color {
    val winner = when (status) {
        GameStatus.BLACK_WINS -> Side.BLACK
        GameStatus.WHITE_WINS -> Side.WHITE
        GameStatus.RESIGNED -> Side.entries.firstOrNull { it.name.equals(winnerSide, ignoreCase = true) }
        else -> null
    }
    return when (winner) {
        Side.BLACK -> MaterialTheme.colorScheme.onSurface
        Side.WHITE -> MaterialTheme.colorScheme.onSurfaceVariant
        null -> Color.Unspecified
    }
}

@Composable
private fun GameControls(component: GomokuGameComponent, onExport: () -> Unit, onShowOrigin: () -> Unit) {
    val state = component.uiState
    val immersive = LocalBoardGameImmersiveModeState.current
    var more by remember { mutableStateOf(false) }
    val enabled = state.isLoaded && !state.isUpdating
    ActionBar(
        actions = listOf(
            BoardGameAction(
                icon = if (immersive?.isImmersive == true) com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFullscreenExit
                else com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFullscreen,
                contentDescription = stringResource(BoardGameR.string.boardgame_fullscreen),
                enabled = immersive != null,
                selected = immersive?.isImmersive == true,
                onClick = { immersive?.toggle() },
            ),
            BoardGameAction(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGridOn,
                contentDescription = stringResource(BoardGameR.string.boardgame_setup_action),
                enabled = component.canSetup,
                onClick = component::beginSetup,
            ),
            BoardGameAction(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUndo,
                contentDescription = stringResource(BoardGameR.string.boardgame_undo),
                enabled = component.canUndo,
                onClick = component::undo,
            ),
            BoardGameAction(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRedo,
                contentDescription = stringResource(BoardGameR.string.boardgame_redo),
                enabled = component.canRedo,
                onClick = component::redo,
            ),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.weight(1f)) {
            BoardGameToolButton(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore,
                label = stringResource(BoardGameR.string.boardgame_more),
                onClick = { more = true },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
            // 底部工具栏入口:向上展开;锚定整个 weight 单元格,箭头对准按钮中心
            EnhancedDropdownMenu(
                expanded = more,
                onDismissRequest = { more = false },
                modifier = Modifier.matchParentSize(),
                expandUp = true,
            ) {
                DropdownMenuItem(text = { Text(stringResource(BoardGameR.string.boardgame_library_open_analysis), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { more = false; component.openAnalysis() })
                DropdownMenuItem(text = { Text(stringResource(BoardGameR.string.boardgame_export), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { more = false; onExport() })
                DropdownMenuItem(text = { Text(stringResource(BoardGameR.string.boardgame_same_position), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { more = false; component.showRestartConfirm = true })
                if (state.mode != GameMode.ONLINE_PVP) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.gomoku_empty_game), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = { more = false; component.showStandardGameConfirm = true })
                }
                if (state.origin != null) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.gomoku_setup_source), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = { more = false; onShowOrigin() })
                }
                DropdownMenuItem(text = { Text(stringResource(BoardGameR.string.boardgame_rename_game), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { more = false; component.showRenameDialog = true })
                if (state.status == GameStatus.PLAYING && state.mode != GameMode.LLM_VS_LLM) {
                    DropdownMenuItem(text = { Text(stringResource(BoardGameR.string.boardgame_resign_confirm_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = { more = false; component.showResignConfirm = true })
                }
            }
        }
    }
}
