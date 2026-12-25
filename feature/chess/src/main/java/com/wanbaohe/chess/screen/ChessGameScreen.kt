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

package com.wanbaohe.chess.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreenExit
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.ui.BoardGameAdaptiveStage
import com.wanbaohe.chess.ui.board.StauntonPieceGlyph
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import androidx.compose.ui.text.font.FontWeight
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
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRedo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.wanbaohe.core.ui.utils.capturable.CaptureController
import com.wanbaohe.core.ui.utils.capturable.capturable
import com.wanbaohe.core.ui.utils.capturable.rememberCaptureController
import com.wanbaohe.core.ui.utils.provider.LocalImageShareProvider
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.boardgame.model.BoardGameAction
import com.wanbaohe.boardgame.ui.ActionBar
import com.wanbaohe.boardgame.ui.BoardGameToolButton
import com.wanbaohe.boardgame.ui.BoardGameOverOverlay
import com.wanbaohe.boardgame.ui.BoardResultBadge
import com.wanbaohe.boardgame.ui.BoardStartOverlay
import com.wanbaohe.boardgame.ui.LocalBoardGameImmersiveModeState
import com.wanbaohe.boardgame.R as BoardGameR
import com.wanbaohe.chess.R
import com.wanbaohe.chess.application.port.outbound.MoveDecision
import com.wanbaohe.chess.component.ChessGameComponent
import com.wanbaohe.chess.component.ChessGameUiState
import com.wanbaohe.chess.data.TextExportLabels
import com.wanbaohe.chess.domain.Notation
import com.wanbaohe.chess.domain.model.ConnectionState
import com.wanbaohe.chess.domain.model.GameMode
import com.wanbaohe.chess.domain.model.GameStatus
import com.wanbaohe.chess.domain.model.Piece
import com.wanbaohe.chess.domain.model.Side
import com.wanbaohe.chess.presentation.localizedGameResultText
import com.wanbaohe.boardgame.engine.EngineWeights
import com.wanbaohe.boardgame.ui.OfflineEngineInlineBanner
import com.wanbaohe.chess.ui.ChessOpponentPicker
import com.wanbaohe.chess.ui.board.ChessBoard
import com.wanbaohe.chess.ui.board.glyph
import kotlinx.coroutines.launch
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.boardgame.ui.accentTextButtonColors
import com.wanbaohe.boardgame.ui.dangerTextButtonColors
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn

@Composable
fun ChessGameScreen(component: ChessGameComponent, modifier: Modifier = Modifier, showChrome: Boolean = true) {
    val state = component.uiState
    val draft = component.setupDraft
    if (draft != null) {
        val initial = state.status == GameStatus.NOT_STARTED && state.startedAt == 0L
        ChessSetupScreen(
            draft = draft,
            onDraftChange = component::updateSetup,
            onCancel = component::cancelSetup,
            onConfirm = component::finishSetup,
            modifier = modifier,
            busy = state.isUpdating,
            preservesOriginal = !initial,
            bottomSide = state.bottomSide(),
        )
        return
    }
    var exportDialog by remember { mutableStateOf(false) }
    var showOrigin by remember { mutableStateOf(false) }
    var pickingSide by remember { mutableStateOf<Side?>(null) }
    val exportLabels = TextExportLabels(
        stringResource(R.string.chess_export_header), stringResource(R.string.chess_export_title_label),
        stringResource(R.string.chess_export_initial_fen_label), stringResource(R.string.chess_export_result_label),
    )
    val resultText = localizedGameResultText(state.status)
    val capture = rememberCaptureController()
    val scope = rememberCoroutineScope()
    val shareProvider = LocalImageShareProvider.current
    var capturing by remember { mutableStateOf(false) }

    fun shareScreenshot() {
        scope.launch {
            capturing = true
            runCatching {
                withFrameNanos { }
                withFrameNanos { }
                val bitmap = capture.bitmap()
                shareProvider.shareImage(
                    ImageInfo(width = bitmap.width, height = bitmap.height, imageFormat = ImageFormat.Png.Lossless, originalUri = "chess_screenshot"),
                    bitmap,
                ) { capturing = false }
            }.onFailure { capturing = false }
        }
    }

    val content: @Composable (Modifier) -> Unit = {
        ChessGameContent(component, it, capture, capturing, { exportDialog = true }, { side -> pickingSide = side }, { showOrigin = true })
    }
    if (showChrome) {
        BaseScreen(
            title = state.title.ifBlank { stringResource(R.string.chess_game_title) },
            onGoBack = component.onGoBack,
        ) { content(Modifier.fillMaxSize()) }
    } else content(modifier)

    if (exportDialog) ExportDialog(
        exportContent = state.exportContent,
        onExportFen = component::exportFen,
        onExportJson = component::exportJson,
        onExportText = { component.exportText(exportLabels, resultText) },
        onDismiss = { exportDialog = false; component.dismissExport() },
        onShareImage = ::shareScreenshot,
        isSharingImage = capturing,
    )
    if (component.showResignConfirm) Confirmation(
        stringResource(R.string.chess_resign_confirm_title), stringResource(R.string.chess_resign_confirm_message),
        component::resign, { component.showResignConfirm = false },
        danger = true,
    )
    if (component.showRestartConfirm) Confirmation(
        stringResource(R.string.chess_restart_confirm_title), stringResource(R.string.chess_restart_confirm_message),
        component::restart, { component.showRestartConfirm = false },
    )
    if (component.showStandardGameConfirm) Confirmation(
        stringResource(R.string.chess_standard_game), stringResource(R.string.chess_standard_game_confirm),
        component::prepareStandardGame, { component.showStandardGameConfirm = false },
    )
    if (component.showRenameDialog) {
        var title by remember { mutableStateOf(state.title) }
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { component.showRenameDialog = false },
            title = { Text(stringResource(R.string.chess_rename_game)) },
            text = {
                GlassOutlinedTextField(
                    value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.chess_rename_hint)) }, singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = { component.renameGame(title) }, enabled = title.isNotBlank(), colors = accentTextButtonColors()) {
                    Text(stringResource(R.string.chess_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { component.showRenameDialog = false }, colors = accentTextButtonColors()) { Text(stringResource(R.string.chess_cancel)) }
            },
        )
    }
    val promotions = state.interaction.pendingPromotionMoves
    if (promotions.isNotEmpty()) EnhancedAlertDialog(
        visible = true,
        onDismissRequest = component::cancelPromotion,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(stringResource(R.string.chess_promotion_title)) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                promotions.forEach { move ->
                    val promoType = requireNotNull(move.promotion)
                    TextButton(
                        onClick = { component.commitPromotion(move) },
                        modifier = Modifier.weight(1f),
                        colors = accentTextButtonColors(),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            StauntonPieceGlyph(piece = Piece(move.piece.side, promoType), size = 38.dp)
                            Text(
                                text = promoType.name.take(1),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = component::cancelPromotion, colors = accentTextButtonColors()) { Text(stringResource(R.string.chess_cancel)) }
        },
    )
    pickingSide?.let { side ->
        val engines by component.allAiEngines.collectAsState()
        val models by component.modelsByProvider.collectAsState()
        ChessOpponentPicker(
            component.localEngine,
            config = component.gameAiConfigFor(side),
            workingEngine = component.currentEngineForSide(side),
            allEngines = engines,
            modelsByProvider = models,
            onSourceSelected = { component.switchAiSourceForSide(side, it) },
            onModelSelected = { engine, model -> component.switchAiModelForSide(side, engine, model) },
            onDismiss = { pickingSide = null },
        )
    }
    state.origin?.let { origin ->
        if (showOrigin) ChessOriginDialog(origin, { showOrigin = false; component.openSourceGame() }, { showOrigin = false })
    }
}

@Composable
private fun Confirmation(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
) {
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(title) }, text = { Text(message) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = if (danger) dangerTextButtonColors() else accentTextButtonColors(),
            ) { Text(stringResource(R.string.chess_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, colors = accentTextButtonColors()) { Text(stringResource(R.string.chess_cancel)) } },
    )
}

@Composable
private fun ChessGameContent(
    component: ChessGameComponent,
    modifier: Modifier,
    capture: CaptureController,
    isCapturing: Boolean,
    onExport: () -> Unit,
    onPickAiFor: (Side) -> Unit,
    onShowOrigin: () -> Unit,
) {
    val state = component.uiState
    val last = state.history.firstOrNull { it.ply == state.currentPly }
    val lastMove = last?.let { Notation.parseMove(it.moveUcci) }
    val fallback = last?.takeIf { MoveDecision.isLocalFallback(it.aiReason) }
    val disconnected = state.mode == GameMode.ONLINE_PVP &&
        state.onlineConnectionState in setOf(ConnectionState.OPPONENT_DISCONNECTED, ConnectionState.ERROR)
    val error = state.errorMessage.isNotBlank() && state.errorMessage != "AI_FALLBACK"

    val localEngineState by component.engineState.collectAsState()
    BoardGameAdaptiveStage(
        modifier = modifier,
        boardKind = BoardGameKind.CHESS,
        captureModifier = Modifier.capturable(capture),
        hideQuickBar = isCapturing,
        header = {
            ChessPlayersRow(
                state, onPickAiFor, onShowOrigin, Modifier.fillMaxWidth(),
                localEnginePackaged = component.isLocalEnginePackaged,
                localEngineInstalled = localEngineState is EngineWeights.InstallState.Installed,
            )
        },
        companionHeader = {
            ChessPlayersRow(
                state, onPickAiFor, onShowOrigin, Modifier.fillMaxWidth(),
                localEnginePackaged = component.isLocalEnginePackaged,
                localEngineInstalled = localEngineState is EngineWeights.InstallState.Installed,
                vertical = true,
            )
        },
        companionMiddle = {
            ChessLiveMovesCompanionCard(
                state = state,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        },
        controls = {
            GameActions(component, onExport)
        },
        boardOverlay = if (error || fallback != null || disconnected) {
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
                        if (error) {
                            Text(
                                state.errorMessage.takeUnless { it == "AI_ERROR" } ?: stringResource(R.string.chess_ai_error),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (state.mode == GameMode.HUMAN_VS_LLM || state.mode == GameMode.LLM_VS_LLM) {
                                    TextButton(onClick = component::retryAiMove, enabled = !state.isUpdating, modifier = Modifier.weight(1f), colors = accentTextButtonColors()) {
                                        Text(stringResource(R.string.chess_retry_ai), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    TextButton(onClick = { onPickAiFor(state.boardState.sideToMove) }, modifier = Modifier.weight(1f), colors = accentTextButtonColors()) {
                                        Text(stringResource(R.string.chess_player_change), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                TextButton(onClick = component::dismissError, modifier = Modifier.weight(1f), colors = accentTextButtonColors()) {
                                    Text(stringResource(R.string.chess_close), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        if (fallback != null) {
                            Text(stringResource(R.string.chess_ai_local_fallback_title), style = MaterialTheme.typography.labelMedium)
                            Text(
                                stringResource(
                                    R.string.chess_ai_local_fallback_message,
                                    fallback.aiReason.removePrefix(MoveDecision.LOCAL_FALLBACK_MARKER),
                                ),
                                style = MaterialTheme.typography.bodySmall,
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
                        if (disconnected) Text(
                            stringResource(R.string.chess_signaling_disconnected),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        } else null,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val compactHeight = maxHeight < 340.dp
            Box(contentAlignment = Alignment.Center) {
                ChessBoard(
                    boardState = state.boardState,
                    selectedPoint = state.interaction.selectedPoint,
                    candidateTargets = state.interaction.candidateTargets,
                    onCellTap = component::onCellTap,
                    bottomSide = state.bottomSide(),
                    checkNotice = if (state.status == GameStatus.CHECK) stringResource(R.string.chess_check) else "",
                    lastMove = lastMove,
                    dragTargets = component::dragTargets,
                    onPieceDrop = component::onPieceDrop,
                    forExport = isCapturing,
                )
                if (!state.isLoaded) CircularProgressIndicator()
                if (state.isLoaded && !state.isUpdating &&
                    (state.status == GameStatus.NOT_STARTED || state.status == GameStatus.PAUSED)
                ) BoardStartOverlay(
                    startLabel = stringResource(
                        if (state.status == GameStatus.PAUSED) R.string.chess_resume_action else R.string.chess_start_action,
                    ),
                    onStart = component::start,
                )
                if (compactHeight && state.status.isFinished() && component.showGameOverOverlay) {
                    CompactGameOverDialog(component, state)
                }
                if (!compactHeight && state.status.isFinished() && component.showGameOverOverlay) BoardGameOverOverlay(
                    resultTitle = localizedGameResultText(state.status),
                    resultSubtitle = stringResource(
                        when (state.status) {
                            GameStatus.WHITE_WINS -> R.string.chess_game_over_subtitle_white
                            GameStatus.BLACK_WINS -> R.string.chess_game_over_subtitle_black
                            GameStatus.DRAW -> R.string.chess_game_over_subtitle_draw
                            else -> R.string.chess_game_over_subtitle_resign
                        },
                    ),
                    emphasizeResult = state.status != GameStatus.DRAW,
                    resultColor = gameOverTitleColor(state.status, state.winnerSide),
                    restartLabel = stringResource(R.string.chess_game_over_play_again),
                    reviewLabel = stringResource(R.string.chess_game_over_review),
                    backLabel = stringResource(R.string.chess_game_over_back),
                    onRestart = component::restart,
                    onReview = component::openAnalysis,
                    onBack = component.onGoBack,
                    dismissLabel = stringResource(R.string.chess_setup_return),
                    onDismiss = component::dismissGameOverOverlay,
                )
                if (state.status.isFinished() && !component.showGameOverOverlay) {
                    BoardResultBadge(
                        label = localizedGameResultText(state.status),
                        onClick = component::reopenGameOverOverlay,
                        accentColor = gameOverTitleColor(state.status, state.winnerSide),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChessLiveMovesCompanionCard(
    state: ChessGameUiState,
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
                        text = stringResource(R.string.chess_no_history),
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
                                text = pair.getOrNull(0)?.let { it.moveCn.ifBlank { it.moveUcci } }.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = pair.getOrNull(1)?.let { it.moveCn.ifBlank { it.moveUcci } }.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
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
private fun CompactGameOverDialog(component: ChessGameComponent, state: ChessGameUiState) {
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = component::dismissGameOverOverlay,
        // 与竖屏的 BoardGameOverOverlay 卡片同底:弹层要实色,别让棋盘透上来
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(localizedGameResultText(state.status), color = gameOverTitleColor(state.status, state.winnerSide)) },
        text = {
            TextButton(onClick = component::restart, modifier = Modifier.fillMaxWidth(), colors = accentTextButtonColors()) {
                Text(stringResource(R.string.chess_game_over_play_again), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        confirmButton = {
            TextButton(onClick = component::openAnalysis, colors = accentTextButtonColors()) { Text(stringResource(R.string.chess_game_over_review)) }
        },
        dismissButton = {
            TextButton(onClick = component::dismissGameOverOverlay, colors = accentTextButtonColors()) { Text(stringResource(R.string.chess_setup_return)) }
        },
    )
}

@Composable
private fun GameActions(component: ChessGameComponent, onExport: () -> Unit) {
    val state = component.uiState
    val immersive = LocalBoardGameImmersiveModeState.current
    var more by remember { mutableStateOf(false) }
    ActionBar(
        modifier = Modifier.fillMaxWidth(),
        actions = listOf(
            BoardGameAction(
                icon = if (immersive?.isImmersive == true) com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFullscreenExit else com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFullscreen,
                contentDescription = stringResource(R.string.chess_fullscreen),
                enabled = immersive != null,
                selected = immersive?.isImmersive == true,
                onClick = { immersive?.toggle() },
            ),
            BoardGameAction(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGridOn,
                contentDescription = stringResource(R.string.chess_setup_action),
                enabled = component.canSetup,
                onClick = component::beginSetup,
            ),
            BoardGameAction(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUndo,
                contentDescription = stringResource(R.string.chess_undo),
                enabled = component.canUndo,
                onClick = component::undo,
            ),
            BoardGameAction(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRedo,
                contentDescription = stringResource(R.string.chess_redo),
                enabled = component.canRedo,
                onClick = component::redo,
            ),
        ),
    ) {
        Box(Modifier.weight(1f)) {
            BoardGameToolButton(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore,
                label = stringResource(BoardGameR.string.boardgame_more),
                onClick = { more = true },
                enabled = state.isLoaded && !state.isUpdating,
                modifier = Modifier.fillMaxWidth(),
            )
            // 底部工具栏入口:向上展开;锚定整个 weight 单元格,箭头对准按钮中心
            EnhancedDropdownMenu(
                expanded = more,
                onDismissRequest = { more = false },
                modifier = Modifier.matchParentSize(),
                expandUp = true,
            ) {
                @Composable
                fun action(label: Int, enabled: Boolean = true, click: () -> Unit) {
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) }, enabled = enabled,
                        onClick = { more = false; click() },
                    )
                }
                action(R.string.chess_analysis_title, click = component::openAnalysis)
                action(R.string.chess_export, click = onExport)
                action(R.string.chess_restart_confirm_title) { component.showRestartConfirm = true }
                if (state.mode != GameMode.ONLINE_PVP) action(R.string.chess_standard_game) { component.showStandardGameConfirm = true }
                if ((state.status == GameStatus.PLAYING || state.status == GameStatus.CHECK) && state.mode != GameMode.LLM_VS_LLM) {
                    action(R.string.chess_resign_confirm_title) { component.showResignConfirm = true }
                }
                action(R.string.chess_rename_game) { component.showRenameDialog = true }
                if (state.origin != null) action(R.string.chess_setup_continue_source, click = component::openSourceGame)
                if (state.status == GameStatus.PLAYING || state.status == GameStatus.CHECK) {
                    action(R.string.chess_pause_action) { component.pause() }
                }
            }
        }
    }
}

private fun GameStatus.isFinished(): Boolean =
    this == GameStatus.WHITE_WINS || this == GameStatus.BLACK_WINS || this == GameStatus.DRAW || this == GameStatus.RESIGNED
