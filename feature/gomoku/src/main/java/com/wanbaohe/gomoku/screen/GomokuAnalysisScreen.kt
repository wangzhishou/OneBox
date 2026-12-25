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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.ui.BoardGameAdaptiveStage
import com.wanbaohe.boardgame.ui.LocalBoardGameWideLandscape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalIconButton
import com.wanbaohe.gomoku.R
import com.wanbaohe.gomoku.application.dto.NotationRow
import com.wanbaohe.gomoku.application.dto.NotationRows
import com.wanbaohe.gomoku.application.dto.PlyRecord
import com.wanbaohe.gomoku.component.GomokuAnalysisComponent
import com.wanbaohe.gomoku.data.TextExportLabels
import com.wanbaohe.gomoku.presentation.localizedGameResultText
import com.wanbaohe.gomoku.ui.board.GomokuBoard
import com.wanbaohe.boardgame.ui.AnalysisActionsMenu
import com.wanbaohe.boardgame.export.BoardGameGifExportDialog
import com.wanbaohe.boardgame.export.BoardReplaySnapshot
import com.wanbaohe.boardgame.export.prepareBoardReplayExport
import com.wanbaohe.gomoku.presentation.GomokuGifPosition
import com.wanbaohe.gomoku.presentation.toGifReplaySnapshot
import com.wanbaohe.gomoku.domain.model.GameMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMemory
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSkipNext
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSkipPrevious

@Composable
fun GomokuAnalysisScreen(
    component: GomokuAnalysisComponent,
    modifier: Modifier = Modifier,
    showChrome: Boolean = true,
) {
    val state = component.uiState
    var exportDialog by remember { mutableStateOf(false) }
    var gifSnapshot by remember(component.gameId) { mutableStateOf<BoardReplaySnapshot<GomokuGifPosition>?>(null) }
    val gifTitle = state.title.ifBlank { stringResource(R.string.gomoku_export_header) }
    val blackLabel = stringResource(BoardGameR.string.boardgame_side_black)
    val whiteLabel = stringResource(BoardGameR.string.boardgame_side_white)
    var showOrigin by remember { mutableStateOf(false) }
    val exportLabels = TextExportLabels(
        header = stringResource(R.string.gomoku_export_header),
        titleLabel = stringResource(R.string.gomoku_export_title_label),
        initialFenLabel = stringResource(R.string.gomoku_export_initial_fen_label),
        resultLabel = stringResource(R.string.gomoku_export_result_label),
        sourceLabel = stringResource(R.string.gomoku_setup_source),
    )
    // 结果文案在 UI 层本地化后传给导出，导出层不依赖 Android 资源。
    // 用落库的 resultText（整局恒定），不是回放进度推出来的盘面状态。
    val resultText = localizedGameResultText(state.resultText)

    val content: @Composable (Modifier) -> Unit = { contentModifier ->
        GomokuAnalysisContent(
            component = component,
            modifier = contentModifier,
            onExport = { exportDialog = true },
            onGenerateGif = {
                component.stopAutoPlay()
                gifSnapshot = prepareBoardReplayExport {
                    component.uiState.toGifReplaySnapshot(gifTitle, resultText, blackLabel, whiteLabel)
                }
            },
            resultText = resultText,
            onShowOrigin = { showOrigin = true },
        )
    }

    if (showChrome) {
        BaseScreen(
            title = state.title.ifBlank { stringResource(R.string.gomoku_analysis_title) },
            onGoBack = component.onGoBack,
        ) {
            content(Modifier.fillMaxSize())
        }
    } else {
        content(modifier)
    }

    if (exportDialog) {
        ExportDialog(
            exportContent = state.exportContent,
            onExportFen = component::exportFen,
            onExportJson = component::exportJson,
            onExportText = { component.exportText(exportLabels, resultText) },
            onDismiss = {
                exportDialog = false
                component.dismissExport()
            },
        )
    }
    gifSnapshot?.let { snapshot ->
        BoardGameGifExportDialog(
            snapshot = snapshot,
            exporter = component.gifExporter,
            filenamePrefix = "gomoku",
            onDismiss = { gifSnapshot = null },
        ) { frame, boardModifier ->
            GomokuBoard(
                boardState = frame.position.boardState,
                selectedPoint = null,
                candidateTargets = emptySet(),
                onCellTap = { _, _ -> },
                modifier = boardModifier,
                lastMove = frame.position.lastMove,
                forExport = true,
            )
        }
    }
    state.origin?.let { origin ->
        if (showOrigin) GomokuOriginDialog(origin,
            { showOrigin = false; component.openSourceGame() }, { showOrigin = false })
    }
}

@Composable
private fun GomokuAnalysisContent(
    component: GomokuAnalysisComponent,
    modifier: Modifier,
    onExport: () -> Unit,
    onGenerateGif: () -> Unit,
    resultText: String,
    onShowOrigin: () -> Unit,
) {
    val state = component.uiState
    val rows = remember(state.plies) { NotationRows.of(state.plies) }
    val listState = rememberLazyListState()

    // 自动播放/跳转时把当前手滚进可视区
    LaunchedEffect(state.currentPly, rows.size) {
        val index = rows.indexOfFirst { row ->
            row.black?.ply == state.currentPly || row.white?.ply == state.currentPly
        }
        if (index >= 0) listState.animateScrollToItem(index)
    }

    val moveLedger: @Composable (Modifier) -> Unit = { ledgerMod ->
        GlassSurface(
            modifier = ledgerMod,
            style = GlassStyle.Medium,
            borderWidth = 0.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                AnalysisPanelHeader(
                    moveCount = state.plies.size,
                    isSoundOn = state.isSoundOn,
                    onToggleSound = component::toggleSound,
                    onExport = onExport,
                    onGenerateGif = onGenerateGif,
                    onReturnToGame = component::openCurrentGame,
                    onPractice = if (state.mode == GameMode.ONLINE_PVP) null else component::practiceFromHere,
                    onShowOrigin = onShowOrigin.takeIf { state.origin != null },
                    isLoaded = state.isLoaded,
                    canPractice = component.canPracticeFromHere,
                )

                if (rows.isEmpty()) {
                    Text(
                        text = stringResource(R.string.gomoku_no_history),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 8.dp,
                            vertical = 8.dp,
                        ),
                    ) {
                        items(rows, key = { it.turn }) { row ->
                            NotationRowItem(
                                row = row,
                                currentPly = state.currentPly,
                                onPlyClick = component::goToPly,
                            )
                        }
                    }
                }
            }
        }
    }

    BoardGameAdaptiveStage(
        modifier = modifier,
        boardKind = BoardGameKind.GOMOKU,
        header = {
            if (resultText.isNotBlank()) {
                Text(
                    text = resultText,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        companionMiddle = {
            moveLedger(Modifier.fillMaxWidth().weight(1f))
        },
        controls = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ReplayControls(
                    isAutoPlaying = state.isAutoPlaying,
                    onStart = component::goToStart,
                    onPrev = component::goPrev,
                    onToggleAutoPlay = component::toggleAutoPlay,
                    onNext = component::goNext,
                    onEnd = component::goToEnd,
                )
                if (!LocalBoardGameWideLandscape.current) {
                    moveLedger(Modifier.fillMaxWidth().heightIn(max = 220.dp))
                }
            }
        },
    ) {
        GomokuBoard(state.boardState, null, emptySet(), { _, _ -> })
    }
}

/**
 * 面板标题栏。
 *
 * 导出入口必须固定在**滚动容器之外**：放在着法表内部时，长棋谱会把它推出屏幕，
 * 用户得先滚到底再滚回来才能导出。
 */
@Composable
private fun AnalysisPanelHeader(
    moveCount: Int,
    isSoundOn: Boolean,
    onToggleSound: () -> Unit,
    onExport: () -> Unit,
    onGenerateGif: () -> Unit,
    onReturnToGame: () -> Unit,
    onPractice: (() -> Unit)?,
    onShowOrigin: (() -> Unit)?,
    isLoaded: Boolean,
    canPractice: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.gomoku_analysis_panel_title),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = pluralStringResource(BoardGameR.plurals.boardgame_ply_count, moveCount, moveCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(max = 72.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            GlassTonalIconButton(onClick = onToggleSound) {
                Icon(
                    imageVector = if (isSoundOn) {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVolumeUp
                    } else {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVolumeOff
                    },
                    contentDescription = stringResource(
                        if (isSoundOn) R.string.gomoku_analysis_sound_on else R.string.gomoku_analysis_sound_off,
                    ),
                    modifier = Modifier.size(18.dp),
                )
            }
            AnalysisActionsMenu(
                returnLabel = stringResource(BoardGameR.string.boardgame_analysis_back_to_game),
                practiceLabel = stringResource(BoardGameR.string.boardgame_practice_from_here),
                exportLabel = stringResource(BoardGameR.string.boardgame_export),
                onReturnToGame = onReturnToGame,
                onPractice = onPractice,
                onExport = onExport,
                onGenerateGif = onGenerateGif,
                enabled = isLoaded,
                practiceEnabled = canPractice,
                sourceLabel = stringResource(R.string.gomoku_setup_source),
                onShowSource = onShowOrigin,
            )
        }
    }
}

/**
 * 一行着法。黑/白两列各自可点，点击跳到该手（打谱动线）。
 */
@Composable
private fun NotationRowItem(
    row: NotationRow,
    currentPly: Int,
    onPlyClick: (Int) -> Unit,
) {
    val isBlackActive = row.black?.ply == currentPly
    val isWhiteActive = row.white?.ply == currentPly

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isBlackActive || isWhiteActive) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                } else {
                    Color.Transparent
                },
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${row.turn}.",
            modifier = Modifier.weight(0.15f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        MoveCell(
            ply = row.black,
            isActive = isBlackActive,
            activeColor = MaterialTheme.colorScheme.onPrimaryContainer,
            idleColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.425f),
            onPlyClick = onPlyClick,
        )
        MoveCell(
            ply = row.white,
            isActive = isWhiteActive,
            activeColor = MaterialTheme.colorScheme.onPrimaryContainer,
            idleColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.weight(0.425f),
            onPlyClick = onPlyClick,
        )
    }
}

@Composable
private fun MoveCell(
    ply: PlyRecord?,
    isActive: Boolean,
    activeColor: Color,
    idleColor: Color,
    modifier: Modifier,
    onPlyClick: (Int) -> Unit,
) {
    Text(
        text = ply?.displayText() ?: "...",
        modifier = modifier.then(
            if (ply != null) Modifier.clickable { onPlyClick(ply.ply) } else Modifier,
        ),
        color = if (isActive) activeColor else idleColor,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
        ),
    )
}

private fun PlyRecord.displayText(): String = moveCn.ifBlank { moveUcci }

@Composable
private fun ReplayControls(
    isAutoPlaying: Boolean,
    onStart: () -> Unit,
    onPrev: () -> Unit,
    onToggleAutoPlay: () -> Unit,
    onNext: () -> Unit,
    onEnd: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 首/尾用「竖线+三角」的 skip 图标：语义明确（跳到两端，不是逐手）
        GlassTonalIconButton(onClick = onStart) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSkipPrevious,
                contentDescription = stringResource(BoardGameR.string.boardgame_replay_to_start),
                // 该图标路径几乎铺满 24 视口（y 1.3-22.7），与 chevron/播放三角并排时
                // 显得大一圈。**在调用处**缩放而不是改图标本身：LineSkipPrevious/Next
                // 是全局共享图标，还被 core/ui 的图标选择器（ImageVectorMap）列出，
                // 改全局会影响全 App 其它用到它的地方。
                modifier = Modifier.scale(SKIP_ICON_SCALE),
            )
        }
        // 单步用 chevron：比"无竖线的 skip"更轻，且与首/尾不混淆
        GlassTonalIconButton(onClick = onPrev) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronLeft,
                contentDescription = stringResource(BoardGameR.string.boardgame_replay_prev),
            )
        }
        GlassTonalIconButton(
            onClick = onToggleAutoPlay,
            modifier = Modifier.size(52.dp),
        ) {
            Icon(
                // 纯三角播放键，无外圈：外层按钮本身就是圆形玻璃底，
                // 再套一个圆形图标会变成"圆套圆"
                imageVector = if (isAutoPlaying) com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePauseBars else com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePlay,
                contentDescription = stringResource(
                    if (isAutoPlaying) BoardGameR.string.boardgame_replay_pause else BoardGameR.string.boardgame_replay_auto_play,
                ),
                modifier = Modifier.size(28.dp),
            )
        }
        GlassTonalIconButton(onClick = onNext) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronRight,
                contentDescription = stringResource(BoardGameR.string.boardgame_replay_next),
            )
        }
        GlassTonalIconButton(onClick = onEnd) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSkipNext,
                contentDescription = stringResource(BoardGameR.string.boardgame_replay_to_end),
                modifier = Modifier.scale(SKIP_ICON_SCALE),
            )
        }
    }
}

/**
 * 首/尾 skip 图标的局部缩放。
 *
 * 这两个图标在 24 视口里纵向铺满（1.3~22.7），而相邻的 chevron 与播放三角
 * 只占约 12~14 单位，并排时 skip 会显得大一圈。缩到 ~78% 让留白与其它键一致。
 *
 * 只在调用处缩放、不改图标本体：它们被 core/ui 的图标选择器全局引用。
 */
private const val SKIP_ICON_SCALE = 0.78f
