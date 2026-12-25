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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.*
import com.wanbaohe.boardgame.R as B
import com.wanbaohe.boardgame.ui.OfflineEngineInlineBanner
import com.wanbaohe.boardgame.ui.OfflineEngineManageCard
import com.wanbaohe.boardgame.model.BoardGameAction
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.model.BoardGameSideOption
import com.wanbaohe.boardgame.ui.*
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.weiqi.domain.*
import com.wanbaohe.weiqi.router.WeiqiRouterComponent

@Composable
internal fun PlayActions(component: WeiqiRouterComponent, match: Match, show: (Panel) -> Unit) {
    val immersive = LocalBoardGameImmersiveModeState.current
    val enabled = !component.busy
    val selfPlay = match.mode == Mode.AI_VS_AI && match.playing
    val paused = component.selfPlayPaused
    val canUndo = match.historyTarget(-1) != null
    ActionBar(
        listOf(
            BoardGameAction(Icons.Outlined.LineFullscreen, stringResource(B.string.boardgame_fullscreen),
                immersive != null, immersive?.isImmersive == true) { immersive?.toggle() },
            if (selfPlay) BoardGameAction(
                if (paused) Icons.Outlined.LinePlay else Icons.Outlined.LinePauseBars,
                stringResource(if (paused) B.string.boardgame_resume_action else B.string.boardgame_replay_pause),
                enabled, selected = !paused,
            ) { component.toggleSelfPlay() }
            else BoardGameAction(
                Icons.Outlined.LineFrontHand,
                stringResource(R.string.weiqi_pass),
                enabled && match.playing && !match.computerTurn,
            ) { component.tap(PASS) },
            BoardGameAction(Icons.Outlined.LineUndo, stringResource(B.string.boardgame_undo), enabled && canUndo) { component.undoRedo(-1) },
            if (selfPlay) BoardGameAction(Icons.Outlined.LineChevronRight, stringResource(R.string.weiqi_next),
                enabled && paused) { component.stepSelfPlay() }
            else BoardGameAction(Icons.Outlined.LineRedo, stringResource(B.string.boardgame_redo),
                enabled && match.historyTarget(1) != null) { component.undoRedo(1) },
            BoardGameAction(Icons.Outlined.LineMore, stringResource(B.string.boardgame_more), enabled) { show(Panel.MORE) },
        ),
        Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun Preparation(component: WeiqiRouterComponent, show: (Panel) -> Unit) {
    val settings = component.settings
    val nextSize = boardSizes[(boardSizes.indexOf(settings.size) + 1) % boardSizes.size]
    ActionBar(
        listOf(
            BoardGameAction(Icons.Outlined.LinePlay, stringResource(B.string.boardgame_start_play), selected = true) {
                component.start()
            },
            BoardGameAction(Icons.Outlined.LineGrid4x4, "${settings.size} × ${settings.size}") {
                component.configure(settings.copy(size = nextSize))
            },
            BoardGameAction(Icons.Outlined.LineGridOn, stringResource(B.string.boardgame_setup_action)) {
                component.edit(component.startingPosition)
            },
            BoardGameAction(Icons.Outlined.LineTune, stringResource(
                when (settings.mode) {
                    Mode.LOCAL -> B.string.boardgame_mode_local
                    Mode.AI_VS_AI -> R.string.weiqi_ai_vs_ai
                    else -> B.string.boardgame_mode_ai
                },
            )) { show(Panel.OPTIONS) },
            BoardGameAction(Icons.Outlined.LineMore, stringResource(B.string.boardgame_more)) { show(Panel.NEW) },
        ),
        Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun SettingsScreen(component: WeiqiRouterComponent) {
    val settings = component.settings
    val cardShape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BoardAppearanceSection(kind = BoardGameKind.WEIQI)
        OfflineEngineManageCard(
            engineName = component.localEngine.title,
            packaged = component.isLocalEnginePackaged,
            weights = component.localEngine.weights,
        )
        GlassSurface(Modifier.fillMaxWidth(), style = GlassStyle.Medium, shape = cardShape) {
            Column(
                Modifier.padding(AppTheme.dimens.cardContentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ChoiceRow(
                    stringResource(R.string.weiqi_input), Input.entries, settings.input,
                    { stringResource(when (it) {
                        Input.TAP -> R.string.weiqi_tap
                        Input.DRAG -> R.string.weiqi_drag
                    }) },
                ) { component.configure(settings.copy(input = it)) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ThemeCorners(OneBoxDesignSystem.smallRadius))
                        .clickable(role = Role.Switch) { component.configure(settings.copy(sound = !settings.sound)) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(B.string.boardgame_settings_sound_title),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    GlassSwitch(settings.sound, { component.configure(settings.copy(sound = it)) })
                }
            }
        }
        GlassSurface(Modifier.fillMaxWidth(), style = GlassStyle.Medium, shape = cardShape) {
            Column(
                Modifier.padding(AppTheme.dimens.cardContentPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.weiqi_new_game), style = MaterialTheme.typography.titleMedium)
                GameOptions(component)
            }
        }
    }
}

@Composable
internal fun GameOptions(component: WeiqiRouterComponent) {
    val s = component.settings
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChoiceRow(
            stringResource(R.string.weiqi_size), boardSizes, s.size, { it.toString() + " × " + it },
        ) { component.configure(s.copy(size = it)) }
        ChoiceRow(
            stringResource(R.string.weiqi_mode), Mode.entries, s.mode,
            { mode ->
                when (mode) {
                    Mode.LOCAL -> stringResource(B.string.boardgame_mode_local)
                    Mode.AI_VS_AI -> stringResource(R.string.weiqi_ai_vs_ai)
                    else -> stringResource(B.string.boardgame_player_you) + " · " + colorName(requireNotNull(mode.ai).opponent())
                }
            },
        ) { component.configure(s.copy(mode = it)) }
        if (s.mode != Mode.LOCAL) {
            ChoiceRow(
                stringResource(R.string.weiqi_engine), Engine.entries, s.engine,
                { if (it == Engine.LOCAL) stringResource(R.string.weiqi_ai) else stringResource(R.string.weiqi_katago) },
            ) { component.configure(s.copy(engine = it)) }
            if (s.engine == Engine.KATAGO) {
                val localEngineState by component.engineState.collectAsState()
                OfflineEngineInlineBanner(
                    engineName = component.localEngine.title,
                    packaged = component.isLocalEnginePackaged,
                    state = localEngineState,
                    totalBytes = component.localEngine.weights.bytes,
                    onDownload = component.localEngine.weights::startDownload,
                    onCancel = component.localEngine.weights::cancelDownload,
                )
                ChoiceRow(
                    stringResource(R.string.weiqi_difficulty), Difficulty.entries, s.difficulty,
                    { stringResource(when (it) {
                        Difficulty.EASY -> R.string.weiqi_easy
                        Difficulty.NORMAL -> R.string.weiqi_normal
                        Difficulty.HARD -> R.string.weiqi_hard
                    }) },
                ) { component.configure(s.copy(difficulty = it)) }
            }
        }
        ChoiceRow(
            stringResource(R.string.weiqi_handicap), listOf(0) + (2..9), s.handicap, { it.toString() },
        ) { component.configure(s.copy(handicap = it, komi = if (it > 0) .5 else 7.5)) }
        ChoiceRow(
            stringResource(R.string.weiqi_komi), (listOf(0.0, .5, 5.5, 6.5, 7.5) + s.komi).distinct(),
            s.komi, { it.toString() },
        ) { component.configure(s.copy(komi = it)) }
    }
}

@Composable
private fun <T> ChoiceRow(
    title: String, values: List<T>, selected: T, name: @Composable (T) -> String, choose: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            values.forEach { value ->
                GlassFilterChip(selected == value, { choose(value) }, label = { Text(name(value)) })
            }
        }
    }
}

@Composable
internal fun SetupScreen(component: WeiqiRouterComponent, draft: Position) {
    var tool by remember { mutableStateOf(BLACK) }
    Stage(
        header = {
            BoardGameSetupHeader(
                title = stringResource(R.string.weiqi_next),
                sides = listOf(BLACK, WHITE).map { color ->
                    BoardGameSideOption(
                        colorName(color), if (color == BLACK) Color.Black else Color.White,
                        draft.turn == color,
                    ) { component.edit(draft.copy(turn = color)) }
                },
            )
        },
        controls = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(BLACK, WHITE, EMPTY).forEach { color ->
                        val label = when (color) {
                            BLACK -> B.string.boardgame_setup_place_black
                            WHITE -> B.string.boardgame_setup_place_white
                            else -> B.string.boardgame_setup_erase
                        }
                        BoardGamePaletteItem(color == tool, { tool = color }, Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (color != EMPTY) {
                                    Box(Modifier.size(22.dp)) { StoneDisc(color == BLACK) }
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoardGamePillButton(stringResource(B.string.boardgame_setup_clear), { component.edit(Position(draft.size)) },
                        Modifier.weight(1f), compact = true)
                    BoardGamePillButton(stringResource(B.string.boardgame_setup_apply), component::applySetup,
                        Modifier.weight(1f), primary = true, compact = true)
                }
            }
        },
    ) {
        IntersectionBoard(
            draft.size, draft.stones, { point ->
                component.edit(draft.edit(point, if (draft.stones[point] == tool) EMPTY else tool))
            }, flipped = component.flipped, pointLabel = draft::coordinate,
        )
    }
}
