/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.pinball.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReplay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSpeedTest
import com.wanbaohe.common.game.GameTonalPalette
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.pinball.R
import com.wanbaohe.pinball.component.PINBALL_MAX_LEVEL
import com.wanbaohe.pinball.component.PinballPhase
import com.wanbaohe.pinball.component.PinballUiState
import com.wanbaohe.pinball.component.PinballViewMode
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val ConsoleLevelRows = (1..PINBALL_MAX_LEVEL).chunked(4)

@Composable
internal fun PinballPadConsole(
    isGameOverPanelVisible: Boolean,
    uiState: StateFlow<PinballUiState>,
    palette: GameTonalPalette,
    onLaunch: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onToggleFastForward: () -> Unit,
    onSelectViewMode: (PinballViewMode) -> Unit,
    onSelectLevel: (Int) -> Unit,
    modifier: Modifier = Modifier,
    stage: @Composable () -> Unit,
) {
    // Only action availability, not collisions or frame progress, invalidates the console shell.
    val controls = remember(uiState) {
        uiState.map { ConsoleControls(it.phase, it.fastForward, it.level) }.distinctUntilChanged()
    }
    val current by controls.collectAsState(
        initial = ConsoleControls(uiState.value.phase, uiState.value.fastForward, uiState.value.level),
    )
    BoxWithConstraints(modifier) {
        val gap = if (maxWidth < 720.dp) 8.dp else 20.dp
        val panelWidth = (maxWidth * 0.36f).coerceIn(232.dp, 340.dp)
        val short = maxHeight < 450.dp
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            Box(Modifier.weight(1f).fillMaxHeight()) { stage() }
            Column(
                modifier = Modifier.width(panelWidth).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (short) {
                        CompactScore(uiState, palette)
                    } else {
                        ConsoleScore(uiState, palette)
                        ConsoleLevels(uiState, palette, onSelectLevel)
                    }
                    ConsoleModes(uiState, palette, onSelectViewMode)
                    PinballActiveWhisper(uiState, palette, onToggleFastForward = null)
                    if (short && (current.phase == PinballPhase.Playing || current.phase == PinballPhase.Paused)) {
                        ConsoleProgress(uiState, palette)
                    } else if (short && current.phase != PinballPhase.Ready) {
                        val snapshot by uiState.collectAsState()
                        PinballLevelPicker(snapshot, palette, onSelectLevel, Modifier.fillMaxWidth())
                    }
                }
                if (current.phase != PinballPhase.GameOver || !isGameOverPanelVisible) {
                    ConsoleActions(
                        current, palette, onLaunch, onPause, onResume, onRestart, onToggleFastForward,
                        levelPicker = if (short && current.phase == PinballPhase.Ready) {
                            { modifier ->
                                val ready by uiState.collectAsState()
                                PinballLevelPicker(ready, palette, onSelectLevel, modifier)
                            }
                        } else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactScore(uiState: StateFlow<PinballUiState>, palette: GameTonalPalette) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PinballScore(uiState, palette, withStats = false)
        PinballStats(uiState, palette)
    }
}

private data class ConsoleControls(val phase: PinballPhase, val fastForward: Boolean, val level: Int)

@Composable
private fun ConsoleProgress(uiState: StateFlow<PinballUiState>, palette: GameTonalPalette) {
    val progress = remember(uiState) {
        uiState.distinctUntilChanged { a, b ->
            a.level == b.level && a.bestScore == b.bestScore &&
                a.remainingBricks == b.remainingBricks && a.totalBricks == b.totalBricks
        }
    }
    val state by progress.collectAsState(initial = uiState.value)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PinballLevelHeading(state, palette)
        GlassLinearProgressIndicator(
            progress = { state.clearedProgress },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = palette.onPrimaryContainer,
        )
    }
}

@Composable
private fun ConsoleScore(uiState: StateFlow<PinballUiState>, palette: GameTonalPalette) {
    val scores = remember(uiState) {
        uiState.distinctUntilChanged { a, b ->
            a.score == b.score && a.bestScore == b.bestScore && a.level == b.level &&
                a.remainingBricks == b.remainingBricks && a.totalBricks == b.totalBricks && a.lives == b.lives
        }
    }
    val state by scores.collectAsState(initial = uiState.value)
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Regular,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.pinball_level_option, state.level),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val lives = stringResource(R.string.pinball_level_lives, state.level, state.lives)
                Row(
                    modifier = Modifier.semantics { contentDescription = lives },
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    repeat(3) { idx ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx < state.lives) palette.onPrimaryContainer
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = state.score.toString(),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 36.sp),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (state.bestScore > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineMedal,
                            contentDescription = stringResource(R.string.pinball_best),
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = state.bestScore.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.pinball_bricks_remaining, state.remainingBricks),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${(state.clearedProgress * 100f).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = palette.onPrimaryContainer,
                    )
                }
                GlassLinearProgressIndicator(
                    progress = { state.clearedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = palette.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun ConsoleLevels(
    uiState: StateFlow<PinballUiState>,
    palette: GameTonalPalette,
    onSelectLevel: (Int) -> Unit,
) {
    val levels = remember(uiState) {
        uiState.distinctUntilChanged { a, b ->
            a.level == b.level && a.phase == b.phase && a.clearedLevelsMask == b.clearedLevelsMask
        }
    }
    val state by levels.collectAsState(initial = uiState.value)
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Regular,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.pinball_select_level),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${state.clearedLevelCount}/${PINBALL_MAX_LEVEL}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = palette.onPrimaryContainer,
                )
            }

            ConsoleLevelRows.forEach { rowLevels ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowLevels.forEach { level ->
                        val isCurrent = level == state.level
                        val isCleared = state.isLevelCleared(level)
                        val canSwitch = state.phase != PinballPhase.Playing
                        val desc = stringResource(R.string.pinball_level_option, level)
                        val tileTint = when {
                            isCurrent -> MaterialTheme.colorScheme.primaryContainer
                            isCleared -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        }
                        val contentTint = when {
                            isCurrent -> palette.onPrimaryContainer
                            isCleared -> palette.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        GlassButton(
                            onClick = { if (canSwitch) onSelectLevel(level) },
                            enabled = canSwitch,
                            contentPadding = PaddingValues(vertical = 4.dp),
                            color = tileTint,
                            contentColor = contentTint,
                            shape = MaterialTheme.shapes.medium,
                            borderWidth = 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .semantics { contentDescription = desc },
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                LevelBlueprintMiniature(
                                    level = level,
                                    tint = contentTint,
                                    modifier = Modifier.size(width = 28.dp, height = 22.dp),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = level.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                    )
                                    if (isCleared) {
                                        Icon(
                                            imageVector = Icons.Outlined.LineCheckCircleOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(11.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleModes(
    uiState: StateFlow<PinballUiState>,
    palette: GameTonalPalette,
    onSelectViewMode: (PinballViewMode) -> Unit,
) {
    val modes = remember(uiState) { uiState.map { it.viewMode }.distinctUntilChanged() }
    val modeSelected by modes.collectAsState(initial = uiState.value.viewMode)
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Regular,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PinballViewMode.entries.forEach { mode ->
                val selected = modeSelected == mode
                GlassButton(
                    onClick = { onSelectViewMode(mode) },
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    contentColor = if (selected) {
                        palette.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    shape = CircleShape,
                    borderWidth = 0.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp),
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsoleActions(
    controls: ConsoleControls,
    palette: GameTonalPalette,
    onLaunch: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onToggleFastForward: () -> Unit,
    levelPicker: (@Composable (Modifier) -> Unit)?,
) {
    val (phase, fastForward, level) = controls
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val isPlaying = phase == PinballPhase.Playing
        val isPaused = phase == PinballPhase.Paused
        GlassButton(
            onClick = {
                when {
                    isPlaying -> onPause()
                    isPaused -> onResume()
                    phase == PinballPhase.GameOver -> onRestart()
                    else -> onLaunch()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = palette.onPrimaryContainer,
            shape = CircleShape,
            borderWidth = 0.dp,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Outlined.LinePauseBars else Icons.Outlined.LinePlay,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(
                    when {
                        isPlaying -> R.string.pinball_pause
                        isPaused -> R.string.pinball_resume
                        phase == PinballPhase.GameOver -> R.string.pinball_restart
                        phase == PinballPhase.LevelComplete && level == PINBALL_MAX_LEVEL -> R.string.pinball_play_again_round
                        phase == PinballPhase.LevelComplete -> R.string.pinball_next_level
                        else -> R.string.pinball_launch
                    }
                ),
                style = MaterialTheme.typography.titleSmallEmphasized,
            )
        }

        if (phase == PinballPhase.GameOver) return@Column
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (levelPicker != null) {
                levelPicker(Modifier.weight(1f))
            } else {
                GlassTonalButton(
                    onClick = onToggleFastForward,
                    enabled = isPlaying,
                    color = if (fastForward) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (fastForward) {
                        palette.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    style = GlassStyle.Medium,
                    borderWidth = 0.dp,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineSpeedTest,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.pinball_fast_forward),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            GlassTonalButton(
                onClick = onRestart,
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                contentPadding = PaddingValues(horizontal = 8.dp),
                style = GlassStyle.Medium,
                borderWidth = 0.dp,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineReplay,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.pinball_restart),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
