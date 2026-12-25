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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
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
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.model.GameCardData
import com.wanbaohe.boardgame.model.GameCardLabels
import com.wanbaohe.boardgame.model.GameCardPlayer
import com.wanbaohe.boardgame.ui.GameCard
import com.wanbaohe.boardgame.ui.MiniBoardThumbnail
import com.wanbaohe.xiangqi.R
import com.wanbaohe.xiangqi.component.XiangqiLibraryComponent
import com.wanbaohe.xiangqi.data.XiangqiGameSummary
import com.wanbaohe.xiangqi.domain.model.GameMode
import com.wanbaohe.xiangqi.domain.model.GameStatus
import com.wanbaohe.xiangqi.domain.model.PlayerType
import com.wanbaohe.xiangqi.presentation.displayNames
import com.wanbaohe.xiangqi.presentation.localizedGameResultText

@Composable
fun XiangqiLibraryScreen(
    component: XiangqiLibraryComponent,
    modifier: Modifier = Modifier,
    showChrome: Boolean = true,
) {
    val libraryTitle = stringResource(R.string.xiangqi_library_title)
    val content: @Composable (Modifier) -> Unit = { contentModifier ->
        XiangqiLibraryContent(component = component, modifier = contentModifier)
    }
    if (showChrome) {
        BaseScreen(title = libraryTitle, onGoBack = component.onGoBack) {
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

    val labels = GameCardLabels(
        renameTitle = stringResource(R.string.xiangqi_rename_game),
        renameHint = stringResource(R.string.xiangqi_rename_hint),
        deleteConfirmTitle = stringResource(R.string.xiangqi_delete_confirm_title),
        deleteConfirmMessage = stringResource(R.string.xiangqi_delete_confirm_message),
        confirm = stringResource(R.string.xiangqi_confirm),
        cancel = stringResource(R.string.xiangqi_cancel),
        renameContentDescription = stringResource(R.string.xiangqi_rename_game),
        deleteContentDescription = stringResource(R.string.xiangqi_delete_game),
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
        items(component.games, key = { it.id }, contentType = { "xiangqi_game_card" }) { item ->
            var showOrigin by remember(item.id) { mutableStateOf(false) }
            val origin = item.origin
            GameCard(
                data = item.toCardData(),
                labels = labels,
                onContinue = {
                    if (item.status.isFinished()) component.openAnalysis(item.id)
                    else component.openGame(item.id)
                },
                onAnalysis = { component.openAnalysis(item.id) },
                onDelete = { component.deleteGame(item.id) },
                onRename = { newTitle -> component.renameGame(item.id, newTitle) },
                sourceLabel = origin?.let { stringResource(R.string.xiangqi_setup_source) + ": " + it.title }.orEmpty(),
                onShowSource = if (origin != null) ({ showOrigin = true }) else null,
                thumbnail = {
                    MiniBoardThumbnail(
                        kind = BoardGameKind.XIANGQI,
                        seed = item.id.hashCode(),
                    )
                },
            )
            if (showOrigin && origin != null) {
                XiangqiOriginDialog(
                    origin = origin,
                    onContinueSource = { showOrigin = false; component.openSourceGame(origin.gameId) },
                    onDismiss = { showOrigin = false },
                )
            }
        }
    }
}

@Composable
private fun XiangqiGameSummary.toCardData(): GameCardData {
    val isLocal = mode == GameMode.LOCAL_PVP
    val modeText = if (origin != null) stringResource(R.string.xiangqi_setup_practice) else when (mode) {
        GameMode.LOCAL_PVP -> stringResource(R.string.xiangqi_mode_local)
        GameMode.ONLINE_PVP -> stringResource(R.string.xiangqi_mode_online)
        GameMode.LLM_VS_LLM -> stringResource(R.string.xiangqi_mode_ai_vs_ai)
        GameMode.HUMAN_VS_LLM -> stringResource(R.string.xiangqi_mode_ai)
    }
    val redName = when {
        redPlayerType == PlayerType.LLM ->
            redAiConfig?.displayNames()?.let { (service, model) -> model.ifBlank { service } }
                ?: stringResource(R.string.xiangqi_player_ai)
        isLocal -> stringResource(R.string.xiangqi_player_local_red)
        else -> stringResource(R.string.xiangqi_player_you)
    }
    val blackName = when {
        blackPlayerType == PlayerType.LLM ->
            blackAiConfig?.displayNames()?.let { (service, model) -> model.ifBlank { service } }
                ?: stringResource(R.string.xiangqi_player_ai)
        isLocal -> stringResource(R.string.xiangqi_player_local_black)
        else -> stringResource(R.string.xiangqi_player_you)
    }
    return GameCardData(
        title = title,
        statusText = when (status) {
            GameStatus.NOT_STARTED -> stringResource(R.string.xiangqi_library_status_not_started)
            GameStatus.PAUSED -> stringResource(R.string.xiangqi_library_status_paused)
            GameStatus.PLAYING, GameStatus.CHECK -> stringResource(R.string.xiangqi_library_status_in_progress)
            else -> stringResource(R.string.xiangqi_library_status_game_over)
        },
        modeBadge = modeText,
        updatedAt = updatedAt,
        firstPlayer = GameCardPlayer(
            badge = stringResource(R.string.xiangqi_side_red),
            name = redName,
            badgeColor = MaterialTheme.colorScheme.error,
            badgeBackground = MaterialTheme.colorScheme.errorContainer,
            badgeBorder = MaterialTheme.colorScheme.error,
        ),
        secondPlayer = GameCardPlayer(
            badge = stringResource(R.string.xiangqi_side_black),
            name = blackName,
            badgeColor = MaterialTheme.colorScheme.onSurface,
            badgeBackground = MaterialTheme.colorScheme.surfaceContainerHigh,
            badgeBorder = MaterialTheme.colorScheme.outlineVariant,
        ),
        vsLabel = stringResource(R.string.xiangqi_vs_short),
        plyCountText = pluralStringResource(R.plurals.xiangqi_ply_count, plyCount, plyCount),
        resultText = localizedGameResultText(resultText),
        actionLabel = stringResource(
            if (status.isFinished()) R.string.xiangqi_library_open_analysis else R.string.xiangqi_library_review,
        ),
    )
}

private fun GameStatus.isFinished(): Boolean = when (this) {
    GameStatus.RED_WINS, GameStatus.BLACK_WINS, GameStatus.DRAW, GameStatus.RESIGNED -> true
    else -> false
}
