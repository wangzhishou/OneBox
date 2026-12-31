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

package com.wanbaohe.minesweeper.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiEvents
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlag
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreenExit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinesweeper
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTimer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTouchApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.common.game.GameAdaptiveStage
import com.wanbaohe.common.game.GameGlassOverlayCard
import com.wanbaohe.common.game.ImmersiveSystemBarsEffect
import com.wanbaohe.common.game.rememberProceduralGameAudio
import com.wanbaohe.common.game.transparentGameTopBarColors
import com.wanbaohe.core.ui.widget.enhanced.floatingPanelTint
import com.wanbaohe.core.ui.widget.enhanced.isOverlayGlassAvailable
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalIconButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.engine.android.tilestage.TileStageViewMode
import com.wanbaohe.minesweeper.R
import com.wanbaohe.minesweeper.component.MinesweeperComponent
import com.wanbaohe.minesweeper.logic.GameState
import com.wanbaohe.minesweeper.logic.MinesweeperDifficulty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MinesweeperScreen(
    component: MinesweeperComponent
) {
    val state by component.uiState.collectAsState()
    val immersiveState = rememberImmersiveModeState()
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val scope = rememberCoroutineScope()
    val audio = rememberProceduralGameAudio(enabled = state.soundEnabled, ambientBgmEnabled = false)

    ImmersiveSystemBarsEffect(enabled = immersiveState.isImmersive)

    val shareBoardSnapshot: () -> Unit = {
        val snapshotBoard = state.board
        scope.launch {
            val bitmap = withContext(Dispatchers.Default) {
                renderBoardShareBitmap(snapshotBoard, colorScheme, isDark)
            }
            component.shareBitmap(bitmap)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideLandscape = maxWidth >= 560.dp && maxWidth > maxHeight

        BaseScreen(
            title = stringResource(R.string.minesweeper_title),
            onGoBack = component.onGoBack,
            immersiveModeState = immersiveState,
            colors = transparentGameTopBarColors(),
            showNavigationBarsPadding = true,
            foreground = {
                val finished = state.gameState == GameState.WON || state.gameState == GameState.LOST
                ResultOverlay(
                    visible = finished,
                    isWon = state.gameState == GameState.WON,
                    seconds = state.timer,
                    bestSeconds = state.bestSeconds[state.difficulty],
                    isNewRecord = state.newRecord,
                    onRestart = component::resetGame,
                    onShare = shareBoardSnapshot
                )
            }
        ) {
            GameAdaptiveStage(
                modifier = Modifier.fillMaxSize(),
                horizontalPadding = 10.dp,
                showHeader = !immersiveState.isImmersive && immersiveState.isUiVisible,
                header = {
                    TelemetryHeader(
                        timer = state.timer,
                        minesLeft = state.minesLeft,
                        bestSeconds = state.bestSeconds[state.difficulty]
                    )
                },
                companionContent = {
                    CompanionDock(
                        difficulty = state.difficulty,
                        flagMode = state.flagMode,
                        viewMode = state.viewMode,
                        onDifficultyChange = component::setDifficulty,
                        onToggleFlagMode = component::toggleFlagMode,
                        onCycleViewMode = component::cycleViewMode
                    )
                },
                board = {
                    MinesweeperBoardStage(
                        state = state,
                        audio = audio,
                        isWideLandscape = isWideLandscape,
                        onAdaptiveLayout = component::applyAdaptiveLayout,
                        onCellClick = component::onCellClicked,
                        onCellLongClick = component::onCellLongClicked,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        ImmersiveBoardOverlay(
                            isImmersive = immersiveState.isImmersive,
                            timer = state.timer,
                            minesLeft = state.minesLeft,
                            onExitImmersive = immersiveState::exitImmersive,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }
                },
                controls = {
                    SoundEffectOnInteraction(enabled = false) {
                        GameControls(
                            difficulty = state.difficulty,
                            flagMode = state.flagMode,
                            soundEnabled = state.soundEnabled,
                            viewMode = state.viewMode,
                            immersive = immersiveState.isImmersive,
                            isWideLandscape = isWideLandscape,
                            onDifficultyChange = component::setDifficulty,
                            onToggleFlagMode = component::toggleFlagMode,
                            onToggleSound = component::toggleSound,
                            onCycleViewMode = component::cycleViewMode,
                            onToggleImmersive = immersiveState::toggle,
                            onRestart = component::resetGame,
                            onShare = shareBoardSnapshot
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun TelemetryHeader(
    timer: Int,
    minesLeft: Int,
    bestSeconds: Int?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TelemetryPill(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.LineTimer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            label = stringResource(R.string.minesweeper_time),
            value = formatSeconds(timer)
        )
        TelemetryPill(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.LineMinesweeper,
            iconTint = MaterialTheme.colorScheme.error,
            label = stringResource(R.string.minesweeper_mines_left),
            value = minesLeft.toString()
        )
        TelemetryPill(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.LineEmojiEvents,
            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
            label = stringResource(R.string.minesweeper_best_time),
            value = bestSeconds?.let(::formatSeconds) ?: "—"
        )
    }
}

@Composable
private fun TelemetryPill(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier,
        style = GlassStyle.Regular,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompanionDock(
    difficulty: MinesweeperDifficulty,
    flagMode: Boolean,
    viewMode: TileStageViewMode,
    onDifficultyChange: (MinesweeperDifficulty) -> Unit,
    onToggleFlagMode: () -> Unit,
    onCycleViewMode: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MinesweeperDifficulty.entries.forEach { item ->
                    DifficultyOptionRow(
                        difficulty = item,
                        selected = item == difficulty,
                        onClick = { onDifficultyChange(item) }
                    )
                }
            }
        }

        GlassTonalButton(
            onClick = onToggleFlagMode,
            modifier = Modifier.fillMaxWidth(),
            color = if (flagMode) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            contentColor = if (flagMode) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            },
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = if (flagMode) Icons.Outlined.LineFlag else Icons.Outlined.LineTouchApp,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(
                    if (flagMode) R.string.minesweeper_mode_flag else R.string.minesweeper_mode_dig
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        GlassTonalButton(
            onClick = onCycleViewMode,
            modifier = Modifier.fillMaxWidth(),
            color = if (viewMode != TileStageViewMode.Mode2D) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LineMarkupLayers,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = viewMode.label,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DifficultyOptionRow(
    difficulty: MinesweeperDifficulty,
    selected: Boolean,
    onClick: () -> Unit
) {
    GlassSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(14.dp),
        style = if (selected) GlassStyle.Medium else GlassStyle.Thin,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = difficultyLabel(difficulty),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val detail = when (difficulty) {
                MinesweeperDifficulty.ADAPTIVE -> "15.3%"
                MinesweeperDifficulty.BEGINNER -> "9×9 · 10"
                MinesweeperDifficulty.INTERMEDIATE -> "12×16 · 30"
                MinesweeperDifficulty.EXPERT -> "16×24 · 60"
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GameControls(
    difficulty: MinesweeperDifficulty,
    flagMode: Boolean,
    soundEnabled: Boolean,
    viewMode: TileStageViewMode,
    immersive: Boolean,
    isWideLandscape: Boolean,
    onDifficultyChange: (MinesweeperDifficulty) -> Unit,
    onToggleFlagMode: () -> Unit,
    onToggleSound: () -> Unit,
    onCycleViewMode: () -> Unit,
    onToggleImmersive: () -> Unit,
    onRestart: () -> Unit,
    onShare: () -> Unit
) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Regular,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!isWideLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MinesweeperDifficulty.entries.forEach { item ->
                        val selected = item == difficulty
                        GlassSurface(
                            onClick = { onDifficultyChange(item) },
                            shape = ThemeCorners(50),
                            style = if (selected) GlassStyle.Medium else GlassStyle.Thin,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ) {
                            Text(
                                text = difficultyCompactLabel(item),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isWideLandscape) {
                    Arrangement.SpaceEvenly
                } else {
                    Arrangement.spacedBy(2.dp)
                }
            ) {
                if (!isWideLandscape) {
                    GlassTonalButton(
                        onClick = onToggleFlagMode,
                        modifier = Modifier.weight(1f),
                        color = if (flagMode) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (flagMode) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (flagMode) Icons.Outlined.LineFlag else Icons.Outlined.LineTouchApp,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (flagMode) R.string.minesweeper_mode_flag else R.string.minesweeper_mode_dig
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                ControlIconButton(
                    onClick = onRestart,
                    icon = Icons.Outlined.LineRestartAlt,
                    contentDescription = stringResource(R.string.minesweeper_restart)
                )
                ControlIconButton(
                    onClick = onToggleSound,
                    icon = if (soundEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
                    contentDescription = stringResource(
                        if (soundEnabled) R.string.minesweeper_sound_on else R.string.minesweeper_sound_off
                    )
                )
                GlassButton(
                    onClick = onCycleViewMode,
                    color = if (viewMode != TileStageViewMode.Mode2D) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (viewMode != TileStageViewMode.Mode2D) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    shape = CircleShape,
                    borderWidth = 0.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Text(
                        text = viewMode.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                }
                ControlIconButton(
                    onClick = onToggleImmersive,
                    icon = if (immersive) Icons.Outlined.LineFullscreenExit else Icons.Outlined.LineFullscreen,
                    contentDescription = stringResource(
                        if (immersive) R.string.minesweeper_exit_fullscreen else R.string.minesweeper_fullscreen
                    ),
                    active = immersive
                )
                ControlIconButton(
                    onClick = onShare,
                    icon = Icons.Outlined.LineShare,
                    contentDescription = stringResource(R.string.minesweeper_share)
                )
            }
        }
    }
}

@Composable
private fun ControlIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false
) {
    GlassTonalIconButton(
        onClick = onClick,
        modifier = Modifier.size(40.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (active) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            contentColor = if (active) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ImmersiveBoardOverlay(
    isImmersive: Boolean,
    timer: Int,
    minesLeft: Int,
    onExitImmersive: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isImmersive,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val pillShape = ThemeCorners(50)
        val pillColor = MaterialTheme.colorScheme.surfaceContainerLow
        val useOverlayGlass = isOverlayGlassAvailable()
        Row(
            modifier = Modifier
                .padding(top = 10.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .then(
                        if (useOverlayGlass) {
                            Modifier.floatingPanelTint(pillShape, pillColor)
                        } else {
                            Modifier.background(pillColor, pillShape)
                        }
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ImmersiveStatValue(
                        icon = Icons.Outlined.LineTimer,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        value = formatSeconds(timer)
                    )
                    ImmersiveStatValue(
                        icon = Icons.Outlined.LineMinesweeper,
                        tint = MaterialTheme.colorScheme.error,
                        value = minesLeft.toString()
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .then(
                        if (useOverlayGlass) {
                            Modifier.floatingPanelTint(pillShape, pillColor)
                        } else {
                            Modifier.background(pillColor, pillShape)
                        }
                    )
                    .clickable(onClick = onExitImmersive)
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineFullscreenExit,
                    contentDescription = stringResource(R.string.minesweeper_exit_fullscreen),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ImmersiveStatValue(
    icon: ImageVector,
    tint: Color,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ResultOverlay(
    visible: Boolean,
    isWon: Boolean,
    seconds: Int,
    bestSeconds: Int?,
    isNewRecord: Boolean,
    onRestart: () -> Unit,
    onShare: () -> Unit
) {
    SoundEffectOnInteraction(enabled = false) {
        GameGlassOverlayCard(
            visible = visible,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Icon(
                imageVector = if (isWon) Icons.Outlined.LineEmojiEvents else Icons.Outlined.LineMinesweeper,
                contentDescription = null,
                tint = if (isWon) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = stringResource(if (isWon) R.string.minesweeper_won else R.string.minesweeper_lost),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.minesweeper_result_detail, seconds),
                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when {
                isWon && isNewRecord -> {
                    Text(
                        text = stringResource(R.string.minesweeper_new_record),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                bestSeconds != null -> {
                    Text(
                        text = stringResource(R.string.minesweeper_best_time) + " · " + formatSeconds(bestSeconds),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassButton(
                    onClick = onRestart,
                    containerAlpha = 0.78f,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineRestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.minesweeper_play_again))
                }
                GlassTonalButton(
                    onClick = onShare,
                    style = GlassStyle.Dense,
                    borderWidth = 0.dp,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineShare,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.minesweeper_share))
                }
            }
        }
    }
}

@Composable
private fun difficultyLabel(difficulty: MinesweeperDifficulty): String = stringResource(
    when (difficulty) {
        MinesweeperDifficulty.ADAPTIVE -> R.string.minesweeper_difficulty_adaptive
        MinesweeperDifficulty.BEGINNER -> R.string.minesweeper_difficulty_beginner
        MinesweeperDifficulty.INTERMEDIATE -> R.string.minesweeper_difficulty_intermediate
        MinesweeperDifficulty.EXPERT -> R.string.minesweeper_difficulty_expert
    }
)

@Composable
private fun difficultyCompactLabel(difficulty: MinesweeperDifficulty): String =
    difficulty.compactDimensionLabel ?: difficultyLabel(difficulty)

private fun formatSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val minutes = safe / 60
    val seconds = safe % 60
    val secStr = if (seconds < 10) "0$seconds" else seconds.toString()
    return "$minutes:$secStr"
}
