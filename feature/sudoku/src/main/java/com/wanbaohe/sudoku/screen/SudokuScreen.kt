/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.sudoku.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBarChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGrid4x4
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.wanbaohe.common.game.GameSoundCue
import com.wanbaohe.common.game.rememberProceduralGameAudio
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.sudoku.R
import com.wanbaohe.sudoku.component.SudokuComponent
import com.wanbaohe.sudoku.component.SudokuFeedbackEvent
import com.wanbaohe.sudoku.component.SudokuGamePhase
import com.wanbaohe.sudoku.component.SudokuTab

/**
 * 数独外壳: 内容区 + 常驻底部 tab(游戏/统计/设置) + 全局程序化音效与禅意氛围 BGM。
 */
@Composable
fun SudokuScreen(
    component: SudokuComponent
) {
    val state by component.uiState.collectAsState()

    val audio = rememberProceduralGameAudio(
        enabled = state.settings.soundEnabled,
        ambientBgmEnabled = state.settings.bgmEnabled
    )
    val lastEvent = state.lastEvent
    LaunchedEffect(lastEvent?.seq) {
        when (val event = lastEvent) {
            is SudokuFeedbackEvent.Place -> audio.play(
                GameSoundCue.StonePlace(digit = event.digit, pan = cellAudioPan(event.cellIndex))
            )
            is SudokuFeedbackEvent.Note -> audio.play(GameSoundCue.NoteTick)
            is SudokuFeedbackEvent.Erase, is SudokuFeedbackEvent.Undo -> audio.play(GameSoundCue.Erase)
            is SudokuFeedbackEvent.Error -> audio.play(GameSoundCue.Error)
            is SudokuFeedbackEvent.Hint -> audio.play(GameSoundCue.UnitComplete(level = 1))
            is SudokuFeedbackEvent.UnitComplete -> audio.play(GameSoundCue.UnitComplete(level = event.level))
            is SudokuFeedbackEvent.Win -> audio.play(GameSoundCue.Victory)
            null -> Unit
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wideLandscape = maxWidth >= 560.dp && maxWidth > maxHeight
        val barHeight = if (wideLandscape) 56.dp else AppTheme.dimens.navigationHeight
        val bottomInset = barHeight +
            WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

        when (state.tab) {
            SudokuTab.GAME -> when (state.phase) {
                SudokuGamePhase.HOME -> SudokuHomeContent(
                    component = component,
                    bottomInset = bottomInset
                )

                SudokuGamePhase.PLAYING -> SudokuGameContent(
                    component = component,
                    bottomInset = bottomInset
                )

                SudokuGamePhase.COMPLETED -> SudokuCompleteContent(
                    component = component,
                    bottomInset = bottomInset
                )
            }

            SudokuTab.STATS -> SudokuStatsContent(
                component = component,
                bottomInset = bottomInset
            )

            SudokuTab.SETTINGS -> SudokuSettingsContent(
                component = component,
                bottomInset = bottomInset
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter
        ) {
            SudokuBottomBar(
                current = state.tab,
                onSelect = component::switchTab,
                modifier = if (wideLandscape) Modifier.widthIn(max = 360.dp) else Modifier,
                height = barHeight
            )
        }
    }
}

private fun cellAudioPan(cellIndex: Int): Float =
    ((cellIndex % 9) - 4) / 4f * 0.65f

@Composable
private fun SudokuBottomBar(
    current: SudokuTab,
    onSelect: (SudokuTab) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = AppTheme.dimens.navigationHeight
) {
    val tabs = listOf(
        SudokuTab.GAME to BottomNavItem(
            id = SudokuTab.GAME.ordinal.toString(),
            label = stringResource(R.string.sudoku_tab_game),
            icon = Icons.Outlined.LineGrid4x4
        ),
        SudokuTab.STATS to BottomNavItem(
            id = SudokuTab.STATS.ordinal.toString(),
            label = stringResource(R.string.sudoku_tab_stats),
            icon = Icons.Outlined.LineBarChart
        ),
        SudokuTab.SETTINGS to BottomNavItem(
            id = SudokuTab.SETTINGS.ordinal.toString(),
            label = stringResource(R.string.sudoku_tab_settings),
            icon = Icons.Outlined.LineSettings
        )
    )

    BottomNavigationBar(
        items = tabs.map { it.second },
        selectedItemId = current.ordinal.toString(),
        onItemClick = { item ->
            val index = item.id.toIntOrNull() ?: return@BottomNavigationBar
            onSelect(tabs.getOrNull(index)?.first ?: return@BottomNavigationBar)
        },
        modifier = modifier,
        height = height
    )
}
