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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.ui.MiniBoardThumbnail
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.wanbaohe.boardgame.model.GameCardData
import com.wanbaohe.boardgame.model.GameCardLabels
import com.wanbaohe.boardgame.model.GameCardPlayer
import com.wanbaohe.boardgame.ui.GameCard
import com.wanbaohe.gomoku.R
import com.wanbaohe.gomoku.component.GomokuLibraryComponent
import com.wanbaohe.gomoku.data.GomokuGameSummary
import com.wanbaohe.gomoku.domain.model.GameMode
import com.wanbaohe.gomoku.domain.model.GameStatus
import com.wanbaohe.gomoku.domain.model.PlayerType
import com.wanbaohe.gomoku.domain.model.GameOrigin
import com.wanbaohe.gomoku.presentation.displayNames
import com.wanbaohe.gomoku.presentation.localizedGameResultText

@Composable
fun GomokuLibraryScreen(
    component: GomokuLibraryComponent,
    modifier: Modifier = Modifier,
    showChrome: Boolean = true,
) {
    val libraryTitle = stringResource(R.string.gomoku_library_title)

    val content: @Composable (Modifier) -> Unit = { contentModifier ->
        GomokuLibraryContent(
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
private fun GomokuLibraryContent(
    component: GomokuLibraryComponent,
    modifier: Modifier,
) {
    var selectedOrigin by remember { mutableStateOf<GameOrigin?>(null) }
    if (component.games.isEmpty()) {
        GomokuEmptyQuickPanel(
            component = component,
            headline = stringResource(BoardGameR.string.boardgame_empty_library_title),
            subline = stringResource(R.string.gomoku_empty_library_message),
            modifier = modifier.fillMaxSize(),
        )
        return
    }

    val labels = GameCardLabels(
        renameTitle = stringResource(BoardGameR.string.boardgame_rename_game),
        renameHint = stringResource(BoardGameR.string.boardgame_rename_hint),
        deleteConfirmTitle = stringResource(BoardGameR.string.boardgame_delete_confirm_title),
        deleteConfirmMessage = stringResource(BoardGameR.string.boardgame_delete_confirm_message),
        confirm = stringResource(BoardGameR.string.boardgame_confirm),
        cancel = stringResource(BoardGameR.string.boardgame_cancel),
        renameContentDescription = stringResource(BoardGameR.string.boardgame_rename_game),
        deleteContentDescription = stringResource(BoardGameR.string.boardgame_delete_game),
    )

    val cache = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 320.dp),
        cacheWindow = cache,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = AppTheme.dimens.pageHorizontal,
            end = AppTheme.dimens.pageHorizontal,
            top = 12.dp,
            bottom = 84.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(component.games, key = { it.id }, contentType = { "gomoku_game_card" }) { item ->
            GameCard(
                data = item.toCardData(),
                labels = labels,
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
                sourceLabel = if (item.origin != null) stringResource(R.string.gomoku_setup_source) else "",
                onShowSource = item.origin?.let { origin -> { selectedOrigin = origin } },
                thumbnail = {
                    MiniBoardThumbnail(
                        kind = BoardGameKind.GOMOKU,
                        lines = 15,
                        seed = item.id.hashCode(),
                    )
                },
            )
        }
    }
    selectedOrigin?.let { origin ->
        GomokuOriginDialog(origin,
            { selectedOrigin = null; component.openSourceGame(origin.gameId) }, { selectedOrigin = null })
    }
}

@Composable
private fun GomokuGameSummary.toCardData(): GameCardData {
    val isLocal = mode == GameMode.LOCAL_PVP
    val modeText = when (mode) {
        GameMode.LOCAL_PVP -> stringResource(BoardGameR.string.boardgame_mode_local)
        GameMode.ONLINE_PVP -> stringResource(R.string.gomoku_mode_online)
        GameMode.LLM_VS_LLM -> stringResource(R.string.gomoku_mode_ai_vs_ai)
        GameMode.HUMAN_VS_LLM -> stringResource(BoardGameR.string.boardgame_mode_ai)
    }

    val blackName = when {
        blackPlayerType == PlayerType.LLM -> blackAiConfig?.displayNames()?.let {
            listOf(it.first, it.second).filter(String::isNotBlank).joinToString(" · ")
        }?.takeIf(String::isNotBlank) ?: stringResource(BoardGameR.string.boardgame_player_ai)
        blackPlayerType == PlayerType.REMOTE -> stringResource(R.string.gomoku_player_remote)
        isLocal -> stringResource(BoardGameR.string.boardgame_player_local_black)
        else -> stringResource(BoardGameR.string.boardgame_player_you)
    }
    val whiteName = when {
        whitePlayerType == PlayerType.LLM -> whiteAiConfig?.displayNames()?.let {
            listOf(it.first, it.second).filter(String::isNotBlank).joinToString(" · ")
        }?.takeIf(String::isNotBlank) ?: stringResource(BoardGameR.string.boardgame_player_ai)
        whitePlayerType == PlayerType.REMOTE -> stringResource(R.string.gomoku_player_remote)
        isLocal -> stringResource(BoardGameR.string.boardgame_player_local_white)
        else -> stringResource(BoardGameR.string.boardgame_player_you)
    }

    return GameCardData(
        title = title,
        statusText = when (status) {
            GameStatus.NOT_STARTED -> stringResource(R.string.gomoku_library_status_not_started)
            GameStatus.PAUSED -> stringResource(R.string.gomoku_library_status_paused)
            GameStatus.PLAYING -> stringResource(BoardGameR.string.boardgame_library_status_in_progress)
            else -> stringResource(BoardGameR.string.boardgame_library_status_game_over)
        },
        modeBadge = modeText,
        updatedAt = updatedAt,
        firstPlayer = GameCardPlayer(
            badge = stringResource(BoardGameR.string.boardgame_side_black),
            name = blackName,
            badgeColor = MaterialTheme.colorScheme.onSurface,
            badgeBackground = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            badgeBorder = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
        ),
        secondPlayer = GameCardPlayer(
            badge = stringResource(BoardGameR.string.boardgame_side_white),
            name = whiteName,
            badgeColor = MaterialTheme.colorScheme.onPrimaryContainer,
            badgeBackground = MaterialTheme.colorScheme.primaryContainer,
            badgeBorder = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
        ),
        vsLabel = stringResource(BoardGameR.string.boardgame_vs_short),
        plyCountText = pluralStringResource(BoardGameR.plurals.boardgame_ply_count, plyCount, plyCount),
        resultText = localizedGameResultText(resultText),
        // 进行中的局卡片点击就是进回放,"查看回放"在这里语义重叠,用「复盘」区分
        actionLabel = stringResource(
            if (status.isFinished()) {
                BoardGameR.string.boardgame_library_open_analysis
            } else {
                R.string.gomoku_library_review
            },
        ),
    )
}

/** 终局判定:只有这些状态点卡片时才按"复盘"处理。 */
private fun GameStatus.isFinished(): Boolean = when (this) {
    GameStatus.BLACK_WINS, GameStatus.WHITE_WINS, GameStatus.DRAW, GameStatus.RESIGNED -> true
    else -> false
}
