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

package com.wanbaohe.game2048.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.engine.android.tilestage.TileStageViewMode
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.common.game.GameAdaptiveStage
import com.wanbaohe.common.game.GameSoundCue
import com.wanbaohe.common.game.rememberProceduralGameAudio
import com.wanbaohe.common.game.transparentGameTopBarColors
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.game2048.R
import com.wanbaohe.game2048.component.Direction
import com.wanbaohe.game2048.component.Game2048Component
import com.wanbaohe.game2048.ui.GameBoard
import com.wanbaohe.game2048.ui.GameOverOverlay
import com.wanbaohe.game2048.ui.ScoreSection

@Composable
fun Game2048Screen(
    component: Game2048Component,
) {
    val state by component.uiState.collectAsState()
    val audio = rememberProceduralGameAudio(enabled = state.soundEnabled)
    val haptic = LocalHapticFeedback.current
    val isGlassEnabled = LocalSettingsState.current.isGlassAlphaEnabled
    val colorScheme = MaterialTheme.colorScheme

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(state.moveSeq) {
        if (state.moveSeq == 0 || state.lastDirection == null) return@LaunchedEffect
        if (state.highestMergedValue > 0) {
            val tier = (31 - Integer.numberOfLeadingZeros(state.highestMergedValue)).coerceIn(1, 15)
            val span = (state.boardSize - 1).coerceAtLeast(1).toFloat()
            val avgCol = if (state.mergedCoords.isNotEmpty()) {
                state.mergedCoords.map { it.second }.average().toFloat()
            } else {
                span * 0.5f
            }
            val pan = ((avgCol / span) * 2f - 1f).coerceIn(-1f, 1f) * 0.65f
            audio.play(GameSoundCue.Merge(tier = tier, pan = pan))
            if (state.highestMergedValue >= 512) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        } else {
            audio.play(GameSoundCue.Slide)
        }
    }

    LaunchedEffect(state.undoSeq) {
        if (state.undoSeq > 0) {
            audio.play(GameSoundCue.Erase)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(state.isWon, state.hasShownWinDialog) {
        if (state.isWon && !state.hasShownWinDialog) {
            audio.play(GameSoundCue.Victory)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    var previousGameOver by remember { mutableStateOf(state.isGameOver) }
    LaunchedEffect(state.isGameOver) {
        if (state.isGameOver && !previousGameOver) {
            audio.play(GameSoundCue.GameOver)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        previousGameOver = state.isGameOver
    }

    BaseScreen(
        title = stringResource(R.string.game_2048_title),
        onGoBack = component.onGoBack,
        colors = transparentGameTopBarColors(),
        modifier = Modifier.fillMaxSize(),
        actions = {
            SoundEffectOnInteraction(enabled = false) {
                GlassIconButton(
                    onClick = component::toggleSound,
                    showBackground = isGlassEnabled,
                ) {
                    Icon(
                        imageVector = if (state.soundEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
                        contentDescription = stringResource(
                            if (state.soundEnabled) R.string.game_2048_sound_on else R.string.game_2048_sound_off
                        ),
                    )
                }
                GlassIconButton(
                    onClick = component::undo,
                    enabled = state.canUndo,
                    showBackground = isGlassEnabled,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineUndo,
                        contentDescription = stringResource(R.string.game_2048_undo),
                    )
                }
                GlassIconButton(
                    onClick = component::newGame,
                    showBackground = isGlassEnabled,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineRestartAlt,
                        contentDescription = stringResource(R.string.game_2048_new_game),
                    )
                }
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (keyEvent.key) {
                        Key.DirectionUp, Key.W -> {
                            component.move(Direction.Up)
                            true
                        }

                        Key.DirectionDown, Key.S -> {
                            component.move(Direction.Down)
                            true
                        }

                        Key.DirectionLeft, Key.A -> {
                            component.move(Direction.Left)
                            true
                        }

                        Key.DirectionRight, Key.D -> {
                            component.move(Direction.Right)
                            true
                        }

                        Key.Z -> {
                            component.undo()
                            true
                        }

                        Key.R -> {
                            component.newGame()
                            true
                        }

                        Key.V -> {
                            component.cycleViewMode()
                            true
                        }

                        else -> false
                    }
                }
                .focusable(),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideLandscape = maxWidth >= 560.dp && maxWidth > maxHeight

                GameAdaptiveStage(
                    horizontalPadding = 12.dp,
                    header = {
                        ScoreSection(
                            currentScore = state.score,
                            bestScore = state.bestScore,
                            lastMergeScore = state.lastMergeScore,
                            scoreDeltaSeq = state.moveSeq,
                            maxTile = state.maxTile,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    companionContent = {
                        Box(modifier = Modifier.fillMaxSize()) {
                            GlassCard(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth(),
                                shape = ThemeCorners(20.dp),
                                style = GlassStyle.Regular,
                                borderWidth = 0.dp,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    BoardSizeSwitcher(
                                        currentSize = state.boardSize,
                                        onSizeChange = { size ->
                                            audio.play(GameSoundCue.TileTap())
                                            component.setBoardSize(size)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.game_2048_moves),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = state.movesCount.toString(),
                                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }

                                    Text(
                                        text = stringResource(R.string.game_2048_keyboard_hint),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    },
                    board = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            BoxWithConstraints(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                val side = minOf(maxWidth, maxHeight)
                                Box(
                                    modifier = Modifier.size(side),
                                ) {
                                    GameBoard(
                                        state = state,
                                        onSwipe = component::move,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    GameOverOverlay(
                                        isGameOver = state.isGameOver,
                                        isWon = state.isWon,
                                        hasShownWin = state.hasShownWinDialog,
                                        onNewGame = component::newGame,
                                        onContinue = component::dismissWinDialog,
                                        score = state.score,
                                        canUndo = state.canUndo,
                                        onUndo = component::undo,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                }
                            }
                        }
                    },
                    controls = {
                        if (isWideLandscape) {
                            SoundEffectOnInteraction(enabled = false) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    GlassButton(
                                        onClick = component::cycleViewMode,
                                        color = if (state.viewMode != TileStageViewMode.Mode2D) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                        contentColor = if (state.viewMode != TileStageViewMode.Mode2D) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        borderWidth = 0.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 46.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LineMarkupLayers,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = state.viewMode.label,
                                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }
                                    GlassButton(
                                        onClick = component::undo,
                                        enabled = state.canUndo,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        borderWidth = 0.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 46.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LineUndo,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.game_2048_undo),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }
                                    GlassButton(
                                        onClick = component::newGame,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        borderWidth = 0.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LineRestartAlt,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.game_2048_new_game),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        } else {
                            SoundEffectOnInteraction(enabled = false) {
                                GlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    style = GlassStyle.Regular,
                                    shape = ThemeCorners(22.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    borderWidth = 0.dp,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        BoardSizeSwitcher(
                                            currentSize = state.boardSize,
                                            onSizeChange = { size ->
                                                audio.play(GameSoundCue.TileTap())
                                                component.setBoardSize(size)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        GlassButton(
                                            onClick = component::cycleViewMode,
                                            color = if (state.viewMode != TileStageViewMode.Mode2D) {
                                                MaterialTheme.colorScheme.tertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            contentColor = if (state.viewMode != TileStageViewMode.Mode2D) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            shape = CircleShape,
                                            borderWidth = 0.dp,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 44.dp),
                                        ) {
                                            Text(
                                                text = state.viewMode.label,
                                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                            )
                                        }
                                        GlassButton(
                                            onClick = component::undo,
                                            enabled = state.canUndo,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            borderWidth = 0.dp,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 44.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.LineUndo,
                                                contentDescription = stringResource(R.string.game_2048_undo),
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        GlassButton(
                                            onClick = component::newGame,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            borderWidth = 0.dp,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 44.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.LineRestartAlt,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.game_2048_new_game),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun BoardSizeSwitcher(
    currentSize: Int,
    onSizeChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val options = listOf(
        4 to stringResource(R.string.game_2048_board_4x4),
        5 to stringResource(R.string.game_2048_board_5x5),
    )

    SoundEffectOnInteraction(enabled = false) {
        GlassSurface(
            modifier = modifier,
            style = GlassStyle.Regular,
            shape = ThemeCorners(14.dp),
            color = colorScheme.surfaceContainerHigh,
            borderWidth = 0.dp,
        ) {
            Row(modifier = Modifier.padding(3.dp)) {
                for ((size, label) in options) {
                    val selected = currentSize == size
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(ThemeCorners(11.dp))
                            .background(if (selected) colorScheme.primaryContainer else Color.Transparent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSizeChange(size) },
                            )
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
