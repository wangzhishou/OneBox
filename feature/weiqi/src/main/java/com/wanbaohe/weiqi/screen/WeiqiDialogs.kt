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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.boardgame.R as B
import com.wanbaohe.boardgame.export.*
import com.wanbaohe.boardgame.ui.BoardGamePillButton
import com.wanbaohe.boardgame.ui.IntersectionBoard
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.*
import com.wanbaohe.weiqi.domain.*
import com.wanbaohe.weiqi.router.Tab
import com.wanbaohe.weiqi.router.WeiqiRouterComponent

internal enum class Panel { NEW, OPTIONS, MORE, RESIGN, RESULT, IMPORT, EXPORT, IMAGE, GIF, RENAME }

@Composable
internal fun WeiqiDialogs(c: WeiqiRouterComponent, panel: Panel?, show: (Panel?) -> Unit) {
    val match = c.game
    val dismiss = { show(null) }
    when (panel) {
        null -> Unit
        Panel.IMPORT -> ImportDialog(c, dismiss)
        Panel.RENAME -> if (match != null) RenameDialog(c, match, dismiss)
        Panel.RESIGN -> Confirm(
            stringResource(B.string.boardgame_resign_confirm_title),
            stringResource(B.string.boardgame_resign_confirm_message), dismiss, c::resign,
        )
        Panel.RESULT -> if (match != null) ScoreDialog(match, dismiss) { c.count() }
        Panel.GIF, Panel.IMAGE -> if (match != null) ReplayExport(c, match, panel == Panel.IMAGE, dismiss)
        else -> EnhancedModalBottomSheet(visible = true, onDismiss = { if (!it) dismiss() }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(AppTheme.dimens.pageHorizontal),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (panel) {
                    Panel.NEW -> {
                        MenuOption(R.string.new_add) { c.prepare(); show(Panel.OPTIONS) }
                        MenuOption(B.string.boardgame_setup_action) { c.prepare(); c.edit(c.startingPosition); dismiss() }
                        MenuOption(R.string.weiqi_sgf) { show(Panel.IMPORT) }
                        MenuOption(B.string.boardgame_tab_library) { c.select(Tab.HISTORY); dismiss() }
                    }
                    Panel.OPTIONS -> {
                        GameOptions(c)
                        BoardGamePillButton(stringResource(B.string.boardgame_start_play), { c.start(); dismiss() },
                            Modifier.fillMaxWidth(), primary = true)
                    }
                    Panel.MORE -> if (match == null) {
                        MenuOption(B.string.boardgame_tab_settings) { c.select(Tab.SETTINGS); dismiss() }
                    } else {
                        val review = c.tab == Tab.ANALYSIS
                        val position = if (review) match.frames[c.ply] else match.position
                        MenuOption(if (review) B.string.boardgame_analysis_back_to_game else B.string.boardgame_library_open_analysis) {
                            c.select(if (review) Tab.PLAY else Tab.ANALYSIS)
                            dismiss()
                        }
                        MenuOption(B.string.boardgame_export) { show(Panel.EXPORT) }
                        MenuOption(R.string.weiqi_flip) { c.flipped = !c.flipped; dismiss() }
                        if (review) MenuOption(B.string.boardgame_practice_from_here) { c.prepare(position); dismiss() }
                        MenuOption(B.string.boardgame_setup_action) { c.edit(position); dismiss() }
                        MenuOption(B.string.boardgame_same_position) { c.prepare(match.frames.first()); dismiss() }
                        MenuOption(B.string.boardgame_rename_game) { show(Panel.RENAME) }
                        if (!review && match.playing && !match.computerTurn) {
                            MenuOption(B.string.boardgame_resign_result) { show(Panel.RESIGN) }
                        }
                    }
                    Panel.EXPORT -> if (match != null) ExportActions(c, match, show)
                }
            }
        }
    }
}

@Composable
private fun MenuOption(label: Int, action: () -> Unit) {
    GlassTonalButton(onClick = action, modifier = Modifier.fillMaxWidth()) { Text(stringResource(label)) }
}

@Composable
private fun Confirm(title: String, message: String, dismiss: () -> Unit, accept: () -> Unit) {
    EnhancedAlertDialog(
        visible = true, onDismissRequest = dismiss,
        title = { Text(title) }, text = { Text(message) },
        confirmButton = { GlassTonalButton(onClick = { accept(); dismiss() }) { Text(stringResource(B.string.boardgame_confirm)) } },
        dismissButton = { GlassTextButton(onClick = dismiss) { Text(stringResource(B.string.boardgame_cancel)) } },
    )
}

@Composable
private fun ScoreDialog(match: Match, dismiss: () -> Unit, accept: () -> Unit) {
    val score = remember(match) { Rules.score(match.position, match.dead, match.komi) }
    val local = match.mode == Mode.LOCAL
    var agreed by remember(match) { mutableStateOf(emptySet<Char>()) }
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = dismiss,
        title = { Text(resultLabel(score.result)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.weiqi_komi) + " " + match.komi)
                for (side in listOf(BLACK, WHITE)) {
                    val value = if (side == BLACK) score.black else score.white
                    val label = colorName(side) + "  " + value
                    if (local) {
                        GlassFilterChip(
                            selected = side in agreed,
                            onClick = { agreed = if (side in agreed) agreed - side else agreed + side },
                            label = { Text(label + " · " + stringResource(B.string.boardgame_confirm)) },
                        )
                    } else Text(label)
                }
            }
        },
        confirmButton = {
            GlassTonalButton(enabled = !local || agreed.size == 2, onClick = { accept(); dismiss() }) {
                Text(stringResource(B.string.boardgame_confirm))
            }
        },
        dismissButton = { GlassTextButton(onClick = dismiss) { Text(stringResource(B.string.boardgame_cancel)) } },
    )
}

@Composable
private fun RenameDialog(c: WeiqiRouterComponent, match: Match, dismiss: () -> Unit) {
    val text = rememberTextFieldState(match.title)
    EnhancedAlertDialog(
        visible = true, onDismissRequest = dismiss,
        title = { Text(stringResource(B.string.boardgame_rename_game)) },
        text = {
            GlassOutlinedTextField(
                state = text, modifier = Modifier.fillMaxWidth(), lineLimits = TextFieldLineLimits.SingleLine,
                placeholder = { Text(stringResource(B.string.boardgame_rename_hint)) },
            )
        },
        confirmButton = {
            GlassTonalButton(enabled = text.text.isNotBlank(), onClick = {
                c.rename(match.id, text.text.toString())
                dismiss()
            }) { Text(stringResource(B.string.boardgame_confirm)) }
        },
        dismissButton = { GlassTextButton(onClick = dismiss) { Text(stringResource(B.string.boardgame_cancel)) } },
    )
}

@Composable
private fun ImportDialog(c: WeiqiRouterComponent, dismiss: () -> Unit) {
    val text = rememberTextFieldState()
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) c.importGame(uri, "", dismiss)
    }
    EnhancedAlertDialog(
        visible = true, onDismissRequest = { if (!c.busy) dismiss() },
        title = { Text(stringResource(R.string.weiqi_sgf)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassOutlinedTextField(
                    state = text, modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
                    placeholder = { Text(stringResource(R.string.draw_import_paste)) },
                )
                GlassTonalButton(onClick = { open.launch(arrayOf("*/*")) }, enabled = !c.busy) {
                    Text(stringResource(R.string.open_file))
                }
            }
        },
        confirmButton = {
            GlassTonalButton(
                onClick = { c.importGame(null, text.text.toString(), dismiss) },
                enabled = !c.busy && text.text.isNotBlank(),
            ) { Text(stringResource(B.string.boardgame_import_dialog_title)) }
        },
        dismissButton = { GlassTextButton(onClick = dismiss, enabled = !c.busy) { Text(stringResource(B.string.boardgame_cancel)) } },
    )
}

@Composable
private fun ExportActions(c: WeiqiRouterComponent, match: Match, show: (Panel?) -> Unit) {
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-go-sgf")) { uri ->
        if (uri != null) {
            c.export(match, uri)
            show(null)
        }
    }
    Text(stringResource(B.string.boardgame_export_dialog_title), style = MaterialTheme.typography.titleMedium)
    MenuOption(B.string.boardgame_export_generate_image) { show(Panel.IMAGE) }
    if (match.cursor > 0) MenuOption(B.string.boardgame_export_gif) { show(Panel.GIF) }
    GlassTonalButton(onClick = { save.launch("weiqi-" + match.id + ".sgf") }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(B.string.boardgame_export_save) + " · SGF")
    }
    GlassTonalButton(onClick = {
        Clipboard.copy(text = Sgf.write(match), message = B.string.boardgame_copied)
    }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(B.string.boardgame_copy_notation) + " · SGF") }
}

@Composable
private fun ReplayExport(c: WeiqiRouterComponent, match: Match, image: Boolean, dismiss: () -> Unit) {
    val black = colorName(BLACK)
    val white = colorName(WHITE)
    val pass = stringResource(R.string.weiqi_pass)
    val title = gameTitle(match.title, match.position.size)
    val result = resultLabel(match.result)
    val focus = if (c.tab == Tab.ANALYSIS) c.ply else match.cursor
    val snapshot = remember(match, image, focus, black, white, pass, title, result) {
        val moves = if (image) emptyList() else (1..match.cursor).map { index ->
            val before = match.frames[index - 1]
            val after = match.frames[index]
            val point = requireNotNull(after.last)
            val label = if (point == PASS) pass else before.coordinate(point)
            BoardReplayMove(index, before, after, label, label, if (before.turn == BLACK) black else white)
        }
        BoardReplaySnapshot(
            title, match.frames[if (image) focus else 0], moves, if (image) 0 else focus,
            if (image && focus != match.cursor) "" else result,
        )
    }
    BoardGameGifExportDialog(
        snapshot = snapshot, exporter = c.gifExporter, filenamePrefix = "weiqi", onDismiss = dismiss,
    ) { frame, modifier ->
        val position = frame.position
        IntersectionBoard(
            position.size, position.stones, null, modifier, flipped = c.flipped,
            last = position.last?.takeIf { it >= 0 }, forExport = true,
        )
    }
}
