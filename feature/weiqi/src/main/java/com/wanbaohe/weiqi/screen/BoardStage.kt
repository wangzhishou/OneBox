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

package com.wanbaohe.weiqi.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.boardgame.R as B
import com.wanbaohe.boardgame.engine.EngineWeights
import com.wanbaohe.boardgame.model.PlayerBarData
import com.wanbaohe.boardgame.ui.*
import com.wanbaohe.weiqi.domain.*
import com.wanbaohe.weiqi.router.Tab
import com.wanbaohe.weiqi.router.WeiqiRouterComponent

/** 横向宽屏把操作区放在棋盘旁边，避免高度被按钮和玩家栏挤占。 */
@Composable
internal fun Stage(
    header: @Composable () -> Unit,
    controls: @Composable () -> Unit,
    board: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(vertical = 8.dp),
    ) {
        if (maxWidth > maxHeight && maxWidth >= 520.dp) {
            Row(Modifier.fillMaxSize().padding(horizontal = AppTheme.dimens.pageHorizontal), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center, content = board)
                Column(
                    Modifier.widthIn(max = 380.dp).fillMaxWidth(.44f).align(Alignment.CenterVertically)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { header(); controls() }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.padding(horizontal = AppTheme.dimens.pageHorizontal)) { header() }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center, content = board)
                Column(Modifier.padding(horizontal = AppTheme.dimens.pageHorizontal)) { controls() }
            }
        }
    }
}

@Composable
internal fun colorName(color: Char) = stringResource(
    if (color == BLACK) B.string.boardgame_side_black else B.string.boardgame_side_white,
)

@Composable
internal fun playerName(mode: Mode, side: Char) = stringResource(
    when {
        mode == Mode.AI_VS_AI || side == mode.ai -> B.string.boardgame_player_ai
        mode.ai != null -> B.string.boardgame_player_you
        side == BLACK -> B.string.boardgame_player_local_black
        else -> B.string.boardgame_player_local_white
    },
)

@Composable
internal fun resultLabel(result: String): String {
    if (result.isEmpty()) return ""
    if (result == "0") return stringResource(B.string.boardgame_game_over_draw)
    val winner = stringResource(if (result.startsWith('B')) B.string.boardgame_game_over_black else B.string.boardgame_game_over_white)
    val reason = result.substringAfter('+', "")
    return when {
        reason.startsWith('R') -> winner + " · " + stringResource(B.string.boardgame_resign_result)
        reason.isEmpty() -> winner
        else -> winner + " +" + reason
    }
}

@Composable
private fun Players(
    position: Position,
    mode: Mode,
    ply: Int,
    active: Boolean,
    fallback: Boolean,
    onChange: (() -> Unit)?,
    onSwapSides: (() -> Unit)? = null,
    localEnginePackaged: Boolean = false,
    localEngineInstalled: Boolean = false,
) {
    @Composable
    fun player(side: Char): PlayerBarData {
        val captures = if (side == BLACK) position.blackCaptures else position.whiteCaptures
        val isAiSide = mode == Mode.AI_VS_AI || side == mode.ai
        val detail = when {
            position.last == PASS && side != position.turn -> stringResource(R.string.weiqi_pass)
            active && isAiSide && side == position.turn -> stringResource(B.string.boardgame_thinking)
            fallback && isAiSide -> stringResource(R.string.weiqi_local_fallback)
            else -> stringResource(R.string.weiqi_captures, captures)
        }
        val statusBadge = when {
            !isAiSide || !localEnginePackaged -> ""
            localEngineInstalled -> stringResource(B.string.boardgame_player_offline_badge)
            else -> stringResource(B.string.boardgame_player_cloud_badge)
        }
        return PlayerBarData(
            name = playerName(mode, side),
            subtitle = stringResource(R.string.weiqi_point, colorName(side), detail),
            indicatorColor = if (side == BLACK) Color.Black else Color.White,
            isActiveTurn = active && position.turn == side,
            onClick = onChange,
            actionLabel = if (onChange == null) "" else stringResource(B.string.boardgame_tab_settings),
            statusBadge = statusBadge,
            statusBadgeEmphasized = isAiSide && localEnginePackaged && !localEngineInstalled,
        )
    }
    PlayersBar(
        top = player(BLACK), bottom = player(WHITE),
        vsLabel = if (ply == 0) stringResource(B.string.boardgame_vs_short) else ply.toString(),
        turnLabel = stringResource(R.string.weiqi_next), modifier = Modifier.fillMaxWidth(),
        emphasizeVs = onSwapSides != null,
        onVsClick = onSwapSides,
        vsActionLabel = stringResource(if (onSwapSides != null) B.string.boardgame_swap_sides else B.string.boardgame_vs_short),
    )
}

@Composable
internal fun PlayScreen(component: WeiqiRouterComponent, show: (Panel) -> Unit) {
    val match = component.game
    val position = match?.position ?: remember(component.settings, component.practice) { component.startingPosition }
    val mode = match?.mode ?: component.settings.mode
    val counting = match?.counting == true
    val score = remember(match) {
        if (match != null && match.counting) match.score() else null
    }
    val canTouch = match != null && match.result.isEmpty() && !component.busy && !match.computerTurn
    val black = colorName(BLACK)
    val white = colorName(WHITE)
    Stage(
        header = {
            val running = match?.playing == true && !(mode == Mode.AI_VS_AI && component.selfPlayPaused)
            val localEngineState by component.engineState.collectAsState()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Players(
                    position, mode, match?.cursor ?: 0, running, component.engineFallback,
                    if (match == null) ({ show(Panel.OPTIONS) }) else null,
                    onSwapSides = if (match == null && (mode == Mode.HUMAN_BLACK || mode == Mode.HUMAN_WHITE)) {
                        component::swapPreparationSides
                    } else null,
                    localEnginePackaged = component.isLocalEnginePackaged,
                    localEngineInstalled = localEngineState is EngineWeights.InstallState.Installed,
                )
                if (component.engineFallback) {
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
            }
        },
        controls = {
            when {
                match == null -> Preparation(component, show)
                component.aiSaveFailed -> BoardGamePillButton(
                    stringResource(R.string.button_retry), component::retryOpponent, Modifier.fillMaxWidth(),
                )
                score != null -> Scoring(component, score, show)
                else -> PlayActions(component, match, show)
            }
        },
    ) {
        Box(Modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
            IntersectionBoard(
                lines = position.size, stones = position.stones,
                onPoint = if (canTouch) component::tap else null,
                flipped = if (match == null) mode == Mode.HUMAN_WHITE else component.flipped,
                last = position.last?.takeIf { it >= 0 && !counting },
                turn = position.turn.takeUnless { counting },
                drag = !counting && component.settings.input == Input.DRAG,
                dead = match?.dead.orEmpty(), territory = score?.territory,
                pointLabel = { point ->
                    position.coordinate(point) + when (position.stones[point]) {
                        BLACK -> " " + black
                        WHITE -> " " + white
                        else -> ""
                    }
                },
            )
            when {
                match == null -> BoardStartOverlay(stringResource(B.string.boardgame_start_play), component::start)
                match.result.isNotEmpty() && component.showResult -> BoardGameOverOverlay(
                    resultTitle = resultLabel(match.result),
                    headerEmoji = when {
                        match.result == "0" -> "🤝"
                        // 人机模式人类落败时不替 AI 庆祝。
                        match.result.first() == mode.ai -> "🏁"
                        else -> "🎉 🏆 🎉"
                    },
                    restartLabel = stringResource(B.string.boardgame_game_over_play_again),
                    reviewLabel = stringResource(B.string.boardgame_game_over_review),
                    backLabel = stringResource(B.string.boardgame_game_over_back),
                    onRestart = { component.prepare(match.frames.first()) },
                    onReview = { component.select(Tab.ANALYSIS) },
                    onBack = { component.prepare() },
                    dismissLabel = stringResource(B.string.boardgame_close),
                    onDismiss = { component.showResult = false },
                )
                match.result.isNotEmpty() -> BoardResultBadge(resultLabel(match.result), { component.showResult = true })
            }
        }
    }
}

@Composable
private fun Scoring(component: WeiqiRouterComponent, score: Score, show: (Panel) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            colorName(BLACK) + " " + score.black + "   ·   " + colorName(WHITE) + " " + score.white +
                "   ·   " + resultLabel(score.result),
            Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall,
        )
        Text(
            stringResource(R.string.weiqi_dead), Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (component.game?.engine == Engine.KATAGO) {
                BoardGamePillButton(stringResource(R.string.weiqi_dead_ai), component::suggestDead,
                    Modifier.weight(1f), compact = true, enabled = !component.busy)
            }
            BoardGamePillButton(stringResource(R.string.clear), { component.count(reset = true) },
                Modifier.weight(1f), compact = true, enabled = !component.busy)
            BoardGamePillButton(stringResource(B.string.boardgame_resume_action), { component.count(resume = true) },
                Modifier.weight(1f), compact = true, enabled = !component.busy)
            BoardGamePillButton(stringResource(R.string.weiqi_count), { show(Panel.RESULT) },
                Modifier.weight(1f), primary = true, compact = true, enabled = !component.busy)
        }
    }
}
