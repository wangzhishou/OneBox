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
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.*
import com.wanbaohe.boardgame.R as B
import com.wanbaohe.boardgame.model.*
import com.wanbaohe.boardgame.ui.*
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.weiqi.data.Analysis
import com.wanbaohe.weiqi.data.Summary
import com.wanbaohe.weiqi.domain.*
import com.wanbaohe.weiqi.router.WeiqiRouterComponent
import kotlinx.coroutines.delay

@Composable
private fun EmptyBoardPage(label: Int, show: (Panel) -> Unit) {
    Column(
        Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
        BoardGamePillButton(stringResource(R.string.weiqi_new_game), { show(Panel.NEW) }, primary = true)
        BoardGamePillButton(stringResource(R.string.weiqi_sgf), { show(Panel.IMPORT) })
    }
}

@Composable
internal fun AnalysisScreen(component: WeiqiRouterComponent, show: (Panel) -> Unit) {
    val match = component.game ?: return EmptyBoardPage(B.string.boardgame_empty_analyze_title, show)
    val ply = component.ply
    val frame = match.frames[ply]
    val immersive = LocalBoardGameImmersiveModeState.current
    var auto by remember(match.id) { mutableStateOf(false) }
    var analyzing by remember(match.id) { mutableStateOf(false) }
    val results = remember(match) { mutableStateMapOf<Int, Analysis>() }
    val analysis = if (analyzing) results[ply] else null
    val territory = remember(analysis, frame) {
        analysis?.territory?.mapIndexed { i, owner -> if (frame.stones[i] == EMPTY) owner else EMPTY }?.joinToString("")
    }
    var showNumbers by remember(match.id) { mutableStateOf(false) }
    val moveNumbers = remember(match, ply, showNumbers) {
        if (!showNumbers) emptyMap() else buildMap {
            for (i in 1..ply) {
                val p = match.frames[i].last ?: continue
                if (p >= 0 && frame.stones[p] != EMPTY) put(p, i)
            }
        }
    }
    val showFinalScore = ply == match.cursor && (match.counting ||
        (match.result.isNotEmpty() && !match.result.substringAfter('+', "").startsWith('R')))
    val finalScore = remember(match, showFinalScore) {
        if (showFinalScore) match.score() else null
    }
    val cache = remember { LazyLayoutCacheWindow(aheadFraction = .5f, behindFraction = .3f) }
    val list = rememberLazyListState()
    LaunchedEffect(ply, auto) {
        list.scrollToItem((ply - 1).coerceAtLeast(0))
        if (auto && ply < match.cursor) {
            delay(850)
            component.seek(ply + 1)
        } else auto = false
    }
    fun seek(index: Int) {
        auto = false
        component.seek(index)
    }
    Stage(
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                GlassIconButton(onClick = { immersive?.toggle() }) {
                    IconLabel(Icons.Outlined.LineFullscreen, B.string.boardgame_fullscreen)
                }
                Text(
                    text = ply.toString() + " / " + match.cursor + "  " + resultLabel(match.result),
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                GlassIconButton(
                    onClick = { auto = false; analyzing = !analyzing },
                    style = if (analyzing) GlassStyle.Medium else GlassStyle.Regular,
                ) { IconLabel(Icons.Outlined.LineAreaChart, R.string.weiqi_cloud) }
                GlassIconButton(
                    onClick = { showNumbers = !showNumbers },
                    style = if (showNumbers) GlassStyle.Medium else GlassStyle.Regular,
                    colors = if (showNumbers) {
                        IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    } else {
                        IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                ) {
                    IconLabel(Icons.Outlined.LineNumbers, R.string.weiqi_move_numbers)
                }
                GlassIconButton(onClick = { auto = false; show(Panel.EXPORT) }) {
                    IconLabel(Icons.Outlined.LineDownload, B.string.boardgame_export)
                }
                GlassIconButton(onClick = { auto = false; show(Panel.MORE) }) {
                    IconLabel(Icons.Outlined.LineMore, B.string.boardgame_more)
                }
            }
        },
        controls = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (analyzing) AnalysisPanel(component, match, results, ::seek)
                LazyRow(state = list, cacheWindow = cache, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(match.cursor + 1, key = { it }, contentType = { "move" }) { index ->
                        val position = match.frames[index]
                        val mark = when (val point = position.last) {
                            PASS -> stringResource(R.string.weiqi_pass)
                            null -> stringResource(B.string.boardgame_export_initial_position)
                            else -> position.coordinate(point)
                        }
                        GlassFilterChip(index == ply, { seek(index) }, label = {
                            val prefix = if (index > 0) index.toString() + " " + colorName(position.turn.opponent()) + " " else ""
                            Text(prefix + mark)
                        })
                    }
                }
                ActionBar(
                    listOf(
                        BoardGameAction(Icons.Outlined.LineSkipPrevious, stringResource(B.string.boardgame_replay_to_start), ply > 0) { seek(0) },
                        BoardGameAction(Icons.Outlined.LineChevronLeft, stringResource(B.string.boardgame_replay_prev), ply > 0) { seek(ply - 1) },
                        BoardGameAction(
                            if (auto) Icons.Outlined.LinePauseBars else Icons.Outlined.LinePlay,
                            stringResource(if (auto) B.string.boardgame_replay_pause else B.string.boardgame_replay_auto_play),
                            match.cursor > 0, auto,
                        ) {
                            if (!auto && ply == match.cursor) component.seek(0)
                            auto = !auto
                        },
                        BoardGameAction(Icons.Outlined.LineChevronRight, stringResource(B.string.boardgame_replay_next), ply < match.cursor) { seek(ply + 1) },
                        BoardGameAction(Icons.Outlined.LineSkipNext, stringResource(B.string.boardgame_replay_to_end), ply < match.cursor) { seek(match.cursor) },
                    ), Modifier.fillMaxWidth(),
                )
            }
        },
    ) {
        IntersectionBoard(
            lines = frame.size,
            stones = frame.stones,
            onPoint = null,
            flipped = component.flipped,
            last = frame.last?.takeIf { it >= 0 && !showFinalScore },
            dead = if (showFinalScore) match.dead else emptySet(),
            territory = territory ?: finalScore?.territory,
            candidates = remember(analysis) { analysis?.candidates?.filter { it != PASS }?.toSet().orEmpty() },
            moveNumbers = moveNumbers,
        )
    }
}

@Composable
private fun IconLabel(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int) {
    androidx.compose.material3.Icon(icon, stringResource(label))
}

@Composable
internal fun HistoryScreen(component: WeiqiRouterComponent, show: (Panel) -> Unit) {
    val games by component.history.collectAsState(initial = emptyList())
    if (games.isEmpty()) return EmptyBoardPage(B.string.boardgame_empty_library_title, show)
    var export by remember { mutableStateOf<Match?>(null) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    export?.let { snapshot ->
        WeiqiDialogs(component, panel, snapshot) {
            panel = it
            if (it == null) export = null
        }
    }
    val labels = GameCardLabels(
        stringResource(B.string.boardgame_rename_game), stringResource(B.string.boardgame_rename_hint),
        stringResource(B.string.boardgame_delete_confirm_title), stringResource(B.string.boardgame_delete_confirm_message),
        stringResource(B.string.boardgame_confirm), stringResource(B.string.boardgame_cancel),
        stringResource(B.string.boardgame_rename_game), stringResource(B.string.boardgame_delete_game),
    )
    val cache = remember { LazyLayoutCacheWindow(aheadFraction = .5f, behindFraction = .3f) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 320.dp),
        cacheWindow = cache,
        contentPadding = PaddingValues(horizontal = AppTheme.dimens.pageHorizontal, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(games, key = { it.id }, contentType = { "game" }) { game ->
            GameCard(
                data = game.card(), labels = labels,
                onContinue = { component.open(game.id, game.result.isNotEmpty()) },
                onAnalysis = { component.open(game.id, true) },
                onDelete = { component.delete(game) },
                onRename = { component.rename(game.id, it) },
                onShare = { component.openForExport(game.id) { export = it; panel = Panel.EXPORT } },
                shareContentDescription = stringResource(B.string.boardgame_export_share),
                thumbnail = {
                    MiniBoardThumbnail(
                        kind = BoardGameKind.WEIQI,
                        lines = game.size,
                        seed = game.id.hashCode(),
                    )
                },
            )
        }
    }
}

@Composable
internal fun gameTitle(title: String, size: Int): String =
    title.ifBlank { stringResource(R.string.weiqi_title) + " · " + size + " × " + size }

@Composable
private fun Summary.card(): GameCardData {
    val colors = MaterialTheme.colorScheme
    @Composable
    fun player(color: Char) = GameCardPlayer(
        badge = colorName(color), name = playerName(mode, color),
        badgeColor = if (color == BLACK) Color.White else Color.Black,
        badgeBackground = if (color == BLACK) Color.Black else Color.White,
        badgeBorder = colors.outlineVariant,
    )
    return GameCardData(
        title = gameTitle(title, size),
        statusText = stringResource(if (result.isEmpty()) B.string.boardgame_library_status_in_progress else B.string.boardgame_library_status_game_over),
        modeBadge = stringResource(if (mode == Mode.LOCAL) B.string.boardgame_mode_local else B.string.boardgame_mode_ai),
        updatedAt = updatedAt, firstPlayer = player(BLACK), secondPlayer = player(WHITE),
        vsLabel = stringResource(B.string.boardgame_vs_short),
        plyCountText = pluralStringResource(B.plurals.boardgame_ply_count, ply, ply), resultText = resultLabel(result),
        actionLabel = stringResource(B.string.boardgame_library_open_analysis),
    )
}
