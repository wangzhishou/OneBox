/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.snake.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlexAlignContent
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVideogame
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.common.game.GameTonalPalette
import com.wanbaohe.common.game.rememberGameTonalPalette
import com.wanbaohe.common.game.transparentGameTopBarColors
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.engine.android.surface.GameSurface
import com.wanbaohe.snake.R
import com.wanbaohe.snake.component.SNAKE_MILESTONE_TARGET_LENGTH
import com.wanbaohe.snake.component.SnakeComponent
import com.wanbaohe.snake.component.SnakeDirection
import com.wanbaohe.snake.component.SnakeMode
import com.wanbaohe.snake.component.SnakePhase
import com.wanbaohe.snake.component.SnakeSpeed
import com.wanbaohe.snake.component.SnakeThemeColors
import com.wanbaohe.snake.component.SnakeUiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.ceil
import com.shifenmiao.core.R as CoreR

@Immutable
private data class SnakeChromeState(
    val phase: SnakePhase = SnakePhase.Ready,
    val awaitingInitialStart: Boolean = true,
    val soundMuted: Boolean = false,
) {
    val isLiveCanvasInteractive: Boolean
        get() = phase == SnakePhase.Playing || (phase == SnakePhase.Ready && !awaitingInitialStart)
}

@Composable
fun SnakeScreen(component: SnakeComponent) {
    val infinite by component.infinite.collectAsState()
    if (infinite) {
        ArenaScreen(component)
        return
    }
    val chromeFlow = remember(component) {
        component.uiState
            .map {
                SnakeChromeState(
                    phase = it.phase,
                    awaitingInitialStart = it.awaitingInitialStart,
                    soundMuted = it.soundMuted,
                )
            }
            .distinctUntilChanged()
    }
    val chrome by chromeFlow.collectAsState(initial = SnakeChromeState())
    var isResultPanelVisible by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val colorScheme = MaterialTheme.colorScheme
    val visualPalette = rememberGameTonalPalette()
    val showTopBarIconBackground = LocalSettingsState.current.isGlassAlphaEnabled

    val topBarIconColors = IconButtonDefaults.iconButtonColors(
        containerColor = colorScheme.primaryContainer,
        contentColor = if (showTopBarIconBackground) {
            colorScheme.onPrimaryContainer
        } else {
            colorScheme.onSurface
        },
    )
    val mutedTopBarIconColors = IconButtonDefaults.iconButtonColors(
        containerColor = colorScheme.surfaceContainer,
        contentColor = colorScheme.onSurfaceVariant,
    )

    LaunchedEffect(chrome.phase) {
        if (chrome.phase == SnakePhase.GameOver || chrome.phase == SnakePhase.Victory) {
            isResultPanelVisible = true
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) component.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(visualPalette) {
        component.updateTheme(visualPalette.toSnakeThemeColors())
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideLandscape = maxWidth >= 560.dp && maxWidth > maxHeight

        BaseScreen(
            modifier = Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (keyEvent.key) {
                        Key.DirectionUp, Key.W -> {
                            component.sendDirection(SnakeDirection.Up)
                            true
                        }
                        Key.DirectionRight, Key.D -> {
                            component.sendDirection(SnakeDirection.Right)
                            true
                        }
                        Key.DirectionDown, Key.S -> {
                            component.sendDirection(SnakeDirection.Down)
                            true
                        }
                        Key.DirectionLeft, Key.A -> {
                            component.sendDirection(SnakeDirection.Left)
                            true
                        }
                        Key.Spacebar -> {
                            when (chrome.phase) {
                                SnakePhase.Playing -> component.pause()
                                SnakePhase.Paused -> component.resume()
                                else -> Unit
                            }
                            true
                        }
                        Key.Escape, Key.P -> {
                            when (chrome.phase) {
                                SnakePhase.Playing -> component.pause()
                                SnakePhase.Paused -> component.resume()
                                else -> return@onPreviewKeyEvent false
                            }
                            true
                        }
                        else -> false
                    }
                }
                .then(
                    if (chrome.isLiveCanvasInteractive) {
                        Modifier.systemGestureExclusion()
                    } else {
                        Modifier
                    }
                ),
            title = stringResource(R.string.snake_title),
            onGoBack = component.onGoBack,
            showNavigationBarsPadding = false,
            isBackHandler = false,
            navigationIcon = {
                GlassIconButton(
                    onClick = component.onGoBack,
                    modifier = Modifier.size(48.dp),
                    colors = topBarIconColors,
                    showBackground = showTopBarIconBackground,
                    glassBorderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineChevronLeft,
                        contentDescription = stringResource(R.string.snake_back),
                    )
                }
            },
            colors = transparentGameTopBarColors(),
            actions = {
                when {
                    chrome.isLiveCanvasInteractive -> {
                        SoundEffectOnInteraction(enabled = false) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GlassIconButton(
                                    onClick = component::toggleSoundMuted,
                                    modifier = Modifier.size(48.dp),
                                    colors = if (chrome.soundMuted) mutedTopBarIconColors else topBarIconColors,
                                    showBackground = showTopBarIconBackground,
                                    glassBorderWidth = 0.dp,
                                ) {
                                    Icon(
                                        imageVector = if (chrome.soundMuted) {
                                            Icons.Outlined.LineVolumeOff
                                        } else {
                                            Icons.Outlined.LineVolumeUp
                                        },
                                        contentDescription = stringResource(
                                            if (chrome.soundMuted) R.string.snake_sound_off else R.string.snake_sound_on
                                        ),
                                    )
                                }
                                GlassIconButton(
                                    onClick = component::pause,
                                    modifier = Modifier.size(48.dp),
                                    colors = topBarIconColors,
                                    showBackground = showTopBarIconBackground,
                                    glassBorderWidth = 0.dp,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LinePauseBars,
                                        contentDescription = stringResource(R.string.snake_pause),
                                    )
                                }
                            }
                        }
                    }

                    (chrome.phase == SnakePhase.GameOver || chrome.phase == SnakePhase.Victory) &&
                        !isResultPanelVisible -> {
                        GlassIconButton(
                            onClick = { isResultPanelVisible = true },
                            modifier = Modifier.size(48.dp),
                            colors = topBarIconColors,
                            showBackground = showTopBarIconBackground,
                            glassBorderWidth = 0.dp,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineRestartAlt,
                                contentDescription = stringResource(R.string.snake_show_result),
                            )
                        }
                    }
                }
            },
            background = {
                if (!isWideLandscape) {
                    GameSurface(
                        controller = component.engineController,
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { size ->
                                component.updateViewAspect(size.width, size.height)
                            },
                        onSnapshot = component::updateSnapshot,
                        translucent = true,
                        hapticsStrength = LocalSettingsState.current.hapticsStrength,
                    )
                }
            },
            content = {
                if (isWideLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            GameSurface(
                                controller = component.engineController,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onSizeChanged { size ->
                                        component.updateViewAspect(size.width, size.height)
                                    },
                                onSnapshot = component::updateSnapshot,
                                translucent = true,
                                hapticsStrength = LocalSettingsState.current.hapticsStrength,
                            )
                        }
                        ClassicLandscapeDock(
                            uiState = component.uiState,
                            palette = visualPalette,
                            isResultPanelVisible = isResultPanelVisible,
                            onStart = component::start,
                            onResume = component::resume,
                            onPause = component::pause,
                            onRestart = component::restart,
                            onRevive = component::revive,
                            onSelectMode = component::selectMode,
                            onSelectSpeed = component::selectSpeed,
                            onToggleSound = component::toggleSoundMuted,
                            onToggleDpad = component::toggleShowDpad,
                            onDirection = component::sendDirection,
                            switchGame = component::switchGame,
                            onShowStage = { isResultPanelVisible = false },
                            modifier = Modifier
                                .widthIn(min = 300.dp, max = 348.dp)
                                .fillMaxHeight()
                                .navigationBarsPadding(),
                        )
                    }
                }
            },
            foreground = {
                if (!isWideLandscape) {
                    SnakeHudContainer(
                        uiState = component.uiState,
                        palette = visualPalette,
                        onDirection = component::sendDirection,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                horizontal = AppTheme.dimens.pageHorizontal,
                                vertical = 10.dp,
                            ),
                    )
                    if (
                        !chrome.isLiveCanvasInteractive &&
                        ((chrome.phase != SnakePhase.GameOver && chrome.phase != SnakePhase.Victory) || isResultPanelVisible)
                    ) {
                        SnakeOverlayContainer(
                            uiState = component.uiState,
                            palette = visualPalette,
                            onStart = component::start,
                            onResume = component::resume,
                            onRestart = component::restart,
                            onRevive = component::revive,
                            onBack = component.onGoBack,
                            onSelectMode = component::selectMode,
                            onSelectSpeed = component::selectSpeed,
                            onToggleSound = component::toggleSoundMuted,
                            onToggleDpad = component::toggleShowDpad,
                            switchGame = component::switchGame,
                            onShowStage = { isResultPanelVisible = false },
                        )
                    }
                }
            },
        )
    }

    BackHandler {
        when {
            chrome.phase == SnakePhase.Playing -> component.pause()
            (chrome.phase == SnakePhase.GameOver || chrome.phase == SnakePhase.Victory) && !isResultPanelVisible -> {
                isResultPanelVisible = true
            }
            else -> component.onGoBack()
        }
    }
}

private fun GameTonalPalette.toSnakeThemeColors(): SnakeThemeColors = SnakeThemeColors(
    border = border.toArgb(),
    borderInk = borderInk.toArgb(),
    primaryContainer = primaryContainer.toArgb(),
    onPrimaryContainer = onPrimaryContainer.toArgb(),
    secondaryContainer = secondaryContainer.toArgb(),
    onSecondaryContainer = onSecondaryContainer.toArgb(),
    tertiaryContainer = tertiaryContainer.toArgb(),
    onTertiaryContainer = onTertiaryContainer.toArgb(),
    neutralContainer = neutralContainer.toArgb(),
    onNeutralContainer = onNeutralContainer.toArgb(),
    errorContainer = errorContainer.toArgb(),
    errorInk = errorInk.toArgb(),
    onErrorContainer = onErrorContainer.toArgb(),
    primaryAccent = primaryAccent.toArgb(),
    secondaryAccent = secondaryAccent.toArgb(),
    tertiaryAccent = tertiaryAccent.toArgb(),
)

@Composable
private fun SnakeHudContainer(
    uiState: StateFlow<SnakeUiState>,
    palette: GameTonalPalette,
    onDirection: (SnakeDirection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by uiState.collectAsState()
    SnakeHud(
        state = state,
        palette = palette,
        onDirection = onDirection,
        modifier = modifier,
    )
}

@Composable
private fun SnakeOverlayContainer(
    uiState: StateFlow<SnakeUiState>,
    palette: GameTonalPalette,
    onStart: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onRevive: () -> Unit,
    onBack: () -> Unit,
    onSelectMode: (SnakeMode) -> Unit,
    onSelectSpeed: (SnakeSpeed) -> Unit,
    onToggleSound: () -> Unit,
    onToggleDpad: () -> Unit,
    switchGame: () -> Unit,
    onShowStage: () -> Unit,
) {
    val state by uiState.collectAsState()
    SnakeOverlay(
        state = state,
        palette = palette,
        onStart = onStart,
        onResume = onResume,
        onRestart = onRestart,
        onRevive = onRevive,
        onBack = onBack,
        onSelectMode = onSelectMode,
        onSelectSpeed = onSelectSpeed,
        onToggleSound = onToggleSound,
        onToggleDpad = onToggleDpad,
        switchGame = switchGame,
        onShowStage = onShowStage,
    )
}

@Composable
private fun SnakeHud(
    state: SnakeUiState,
    palette: GameTonalPalette,
    onDirection: (SnakeDirection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.showDpad && state.isLiveCanvasInteractive) {
            SnakeDpad(
                onDirection = onDirection,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        SnakeStatusPills(state = state, modifier = Modifier.fillMaxWidth())

        // 底部精致玻璃数据卡片
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Thin,
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SnakeScoreSummary(state = state, palette = palette, compact = false)
            }
        }
    }
}

@Composable
private fun SnakeScoreSummary(
    state: SnakeUiState,
    palette: GameTonalPalette,
    compact: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                text = state.score.toString(),
                style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val modeLabel = stringResource(
                if (state.mode == SnakeMode.Wrap) R.string.snake_mode_wrap else R.string.snake_mode_classic
            )
            val speedLabel = stringResource(
                when (state.speed) {
                    SnakeSpeed.Slow -> R.string.snake_speed_slow
                    SnakeSpeed.Normal -> R.string.snake_speed_normal
                    SnakeSpeed.Fast -> R.string.snake_speed_fast
                }
            )
            Text(
                text = stringResource(R.string.snake_mode_speed_length_meta, modeLabel, speedLabel, state.length),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stringResource(R.string.snake_best_value, state.currentModeBestScore),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.snake_best_length_value, state.bestLength),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    val showingCombo = state.combo > 1
    GlassLinearProgressIndicator(
        progress = { if (showingCombo) state.comboProgress else state.milestoneProgress },
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp),
        color = if (showingCombo) palette.onTertiaryContainer else palette.primaryAccent,
    )
}

@Composable
private fun SnakeStatusPills(
    state: SnakeUiState,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.heightIn(min = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.invincibleSeconds > 0f) {
            StatusPill(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                icon = Icons.Outlined.LineShield,
                text = stringResource(R.string.snake_shield_active, ceil(state.invincibleSeconds).toInt()),
            )
        }
        if (state.bonusActive && state.bonusSeconds > 0f) {
            StatusPill(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                icon = Icons.Outlined.LineMedal,
                text = stringResource(R.string.snake_bonus_active, ceil(state.bonusSeconds).toInt()),
            )
        }
        if (state.combo > 1) {
            StatusPill(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                text = stringResource(R.string.snake_combo, state.combo),
            )
        } else if (state.milestoneRewardPoints > 0 && !state.milestoneClaimedInRun && state.phase == SnakePhase.Playing) {
            StatusPill(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                icon = Icons.Outlined.LineMedal,
                text = stringResource(R.string.snake_milestone_short, state.length, SNAKE_MILESTONE_TARGET_LENGTH),
            )
        } else if (state.milestoneClaimedInRun && state.phase == SnakePhase.Playing) {
            StatusPill(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                icon = Icons.Outlined.LineCheckCircleOutline,
                text = stringResource(R.string.snake_milestone_reached_short),
            )
        }
    }
}

@Composable
private fun ClassicLandscapeDock(
    uiState: StateFlow<SnakeUiState>,
    palette: GameTonalPalette,
    isResultPanelVisible: Boolean,
    onStart: () -> Unit,
    onResume: () -> Unit,
    onPause: () -> Unit,
    onRestart: () -> Unit,
    onRevive: () -> Unit,
    onSelectMode: (SnakeMode) -> Unit,
    onSelectSpeed: (SnakeSpeed) -> Unit,
    onToggleSound: () -> Unit,
    onToggleDpad: () -> Unit,
    onDirection: (SnakeDirection) -> Unit,
    switchGame: () -> Unit,
    onShowStage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    val isTerminal = state.phase == SnakePhase.GameOver || state.phase == SnakePhase.Victory

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Thin,
            shape = RoundedCornerShape(22.dp),
            color = colors.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                SnakeScoreSummary(state = state, palette = palette, compact = true)
            }
        }

        SnakeStatusPills(state = state, modifier = Modifier.fillMaxWidth())

        when {
            isTerminal && isResultPanelVisible -> {
                ResultStatsRow(state = state)
                if (state.justEarnedMilestoneReward && state.milestoneRewardPoints > 0) {
                    StatusPill(
                        containerColor = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer,
                        icon = Icons.Outlined.LineMedal,
                        text = stringResource(R.string.snake_milestone_reward_earned, state.milestoneRewardPoints),
                    )
                }
                SoundEffectOnInteraction(enabled = false) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.canRevive) {
                            GlassButton(
                                onClick = onRevive,
                                color = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer,
                                borderWidth = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 46.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineShield,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(CoreR.string.game_snake_revive_points, state.reviveCost))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassButton(
                                onClick = onRestart,
                                color = if (state.phase == SnakePhase.GameOver) colors.errorContainer else colors.primaryContainer,
                                contentColor = if (state.phase == SnakePhase.GameOver) colors.onErrorContainer else colors.onPrimaryContainer,
                                borderWidth = 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineRestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.snake_restart),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            GlassButton(
                                onClick = onShowStage,
                                color = colors.surfaceContainer,
                                contentColor = colors.onSurfaceVariant,
                                borderWidth = 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineVisibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.snake_review_board),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            isTerminal && !isResultPanelVisible -> {
                SoundEffectOnInteraction(enabled = false) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassButton(
                            onClick = onRestart,
                            color = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            borderWidth = 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineRestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.snake_restart), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            state.phase == SnakePhase.Playing -> {
                SoundEffectOnInteraction(enabled = false) {
                    GlassButton(
                        onClick = onPause,
                        color = colors.surfaceContainer,
                        contentColor = colors.onSurface,
                        borderWidth = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LinePauseBars,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.snake_pause))
                    }
                }
            }

            else -> {
                // Ready / Paused：不遮挡棋盘的右侧快捷出发控制区
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    style = GlassStyle.Thin,
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (state.phase == SnakePhase.Paused) R.string.snake_paused_title else R.string.snake_ready_title
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )
                        SoundEffectOnInteraction(enabled = false) {
                            GlassButton(
                                onClick = if (state.phase == SnakePhase.Paused) onResume else onStart,
                                color = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer,
                                borderWidth = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 46.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LinePlay,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    stringResource(
                                        if (state.phase == SnakePhase.Paused) R.string.snake_resume else R.string.snake_start
                                    )
                                )
                            }
                        }
                        if (state.phase == SnakePhase.Paused) {
                            SoundEffectOnInteraction(enabled = false) {
                                GlassButton(
                                    onClick = onRestart,
                                    color = colors.surfaceContainer,
                                    contentColor = colors.onSurfaceVariant,
                                    borderWidth = 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 42.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineRestartAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.snake_restart))
                                }
                            }
                        }
                    }
                }

                GameSwitch(false, switchGame)
                ModeSelector(selected = state.mode, onSelect = onSelectMode)
                SpeedSelector(selected = state.speed, onSelect = onSelectSpeed)
            }
        }

        QuickPreferenceRow(
            soundMuted = state.soundMuted,
            showDpad = state.showDpad,
            onToggleSound = onToggleSound,
            onToggleDpad = onToggleDpad,
        )

        if (state.showDpad && state.isLiveCanvasInteractive) {
            SnakeDpad(
                onDirection = onDirection,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                keySize = 48.dp,
                spacing = 22.dp,
            )
        }
    }
}

@Composable
private fun StatusPill(
    containerColor: Color,
    contentColor: Color,
    text: String,
    icon: ImageVector? = null,
) {
    GlassSurface(
        style = GlassStyle.Thin,
        shape = CircleShape,
        color = containerColor,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SnakeDpad(
    onDirection: (SnakeDirection) -> Unit,
    modifier: Modifier = Modifier,
    keySize: Dp = 52.dp,
    spacing: Dp = 44.dp,
) {
    SoundEffectOnInteraction(enabled = false) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DpadKey(
                icon = Icons.Outlined.LineKeyboardArrowUp,
                description = stringResource(R.string.snake_dir_up),
                onClick = { onDirection(SnakeDirection.Up) },
                keySize = keySize,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                DpadKey(
                    icon = Icons.Outlined.LineKeyboardArrowLeft,
                    description = stringResource(R.string.snake_dir_left),
                    onClick = { onDirection(SnakeDirection.Left) },
                    keySize = keySize,
                )
                DpadKey(
                    icon = Icons.Outlined.LineKeyboardArrowRight,
                    description = stringResource(R.string.snake_dir_right),
                    onClick = { onDirection(SnakeDirection.Right) },
                    keySize = keySize,
                )
            }
            DpadKey(
                icon = Icons.Outlined.LineKeyboardArrowDown,
                description = stringResource(R.string.snake_dir_down),
                onClick = { onDirection(SnakeDirection.Down) },
                keySize = keySize,
            )
        }
    }
}

@Composable
private fun DpadKey(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    keySize: Dp = 52.dp,
) {
    GlassButton(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        borderWidth = 0.dp,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .size(keySize)
            .semantics { contentDescription = description },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun ModeSelector(
    selected: SnakeMode,
    onSelect: (SnakeMode) -> Unit,
) {
    SoundEffectOnInteraction(enabled = false) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                style = GlassStyle.Thin,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ModeOptionButton(
                        label = stringResource(R.string.snake_mode_classic),
                        selected = selected == SnakeMode.Classic,
                        onClick = { onSelect(SnakeMode.Classic) },
                        modifier = Modifier.weight(1f),
                    )
                    ModeOptionButton(
                        label = stringResource(R.string.snake_mode_wrap),
                        selected = selected == SnakeMode.Wrap,
                        onClick = { onSelect(SnakeMode.Wrap) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Text(
                text = stringResource(
                    if (selected == SnakeMode.Wrap) R.string.snake_mode_wrap_hint else R.string.snake_mode_classic_hint
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ModeOptionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassButton(
        onClick = onClick,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        borderWidth = 0.dp,
        modifier = modifier.heightIn(min = 42.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SpeedSelector(
    selected: SnakeSpeed,
    onSelect: (SnakeSpeed) -> Unit,
) {
    SoundEffectOnInteraction(enabled = false) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Thin,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SpeedOptionButton(
                    label = stringResource(R.string.snake_speed_slow),
                    selected = selected == SnakeSpeed.Slow,
                    onClick = { onSelect(SnakeSpeed.Slow) },
                    modifier = Modifier.weight(1f),
                )
                SpeedOptionButton(
                    label = stringResource(R.string.snake_speed_normal),
                    selected = selected == SnakeSpeed.Normal,
                    onClick = { onSelect(SnakeSpeed.Normal) },
                    modifier = Modifier.weight(1f),
                )
                SpeedOptionButton(
                    label = stringResource(R.string.snake_speed_fast),
                    selected = selected == SnakeSpeed.Fast,
                    onClick = { onSelect(SnakeSpeed.Fast) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SpeedOptionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassButton(
        onClick = onClick,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        borderWidth = 0.dp,
        modifier = modifier.heightIn(min = 40.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickPreferenceRow(
    soundMuted: Boolean,
    showDpad: Boolean,
    onToggleSound: () -> Unit,
    onToggleDpad: () -> Unit,
) {
    SoundEffectOnInteraction(enabled = false) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassButton(
                onClick = onToggleSound,
                color = if (!soundMuted) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                contentColor = if (!soundMuted) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                borderWidth = 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (soundMuted) Icons.Outlined.LineVolumeOff else Icons.Outlined.LineVolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(if (soundMuted) R.string.snake_sound_off else R.string.snake_sound_on),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            GlassButton(
                onClick = onToggleDpad,
                color = if (showDpad) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                contentColor = if (showDpad) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                borderWidth = 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineVideogame,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(if (showDpad) R.string.snake_dpad_on else R.string.snake_dpad_off),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun FoodLegend(palette: GameTonalPalette) {
    val diamondPath = remember { Path() }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                drawCircle(
                    color = palette.tertiaryContainer,
                    radius = size.minDimension * 0.50f,
                )
                drawCircle(
                    color = palette.tertiaryAccent,
                    radius = size.minDimension * 0.34f,
                )
            }
            Text(
                text = stringResource(R.string.snake_food_legend),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                val radius = CornerRadius(size.minDimension * 0.24f)
                drawRoundRect(
                    color = palette.secondaryAccent,
                    cornerRadius = radius,
                )
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val halfDiag = size.minDimension * 0.27f
                diamondPath.reset()
                diamondPath.moveTo(cx, cy - halfDiag)
                diamondPath.lineTo(cx + halfDiag, cy)
                diamondPath.lineTo(cx, cy + halfDiag)
                diamondPath.lineTo(cx - halfDiag, cy)
                diamondPath.close()
                drawPath(path = diamondPath, color = palette.secondaryContainer)
                drawCircle(
                    color = palette.secondaryAccent,
                    radius = size.minDimension * 0.085f,
                    center = Offset(cx, cy),
                )
            }
            Text(
                text = stringResource(R.string.snake_bonus_legend),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ResultStatsRow(state: SnakeUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatTile(
            label = stringResource(R.string.snake_score_label),
            value = state.score.toString(),
            highlight = state.isNewBestScore,
            badge = if (state.isNewBestScore) stringResource(R.string.snake_new_best) else null,
            modifier = Modifier.weight(1f),
        )
        StatTile(
            label = stringResource(R.string.snake_length_label),
            value = state.length.toString(),
            modifier = Modifier.weight(1f),
        )
        StatTile(
            label = stringResource(R.string.snake_best_label),
            value = state.currentModeBestScore.toString(),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    badge: String? = null,
) {
    GlassSurface(
        modifier = modifier,
        style = GlassStyle.Thin,
        shape = RoundedCornerShape(16.dp),
        color = if (highlight) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (highlight) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
            Text(
                text = badge ?: label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun SnakeDialog(
    title: String,
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimary: () -> Unit,
    onBack: () -> Unit,
    onSystemBack: () -> Unit,
    primaryContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    primaryContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    secondaryActions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onSystemBack,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        },
        confirmButton = {
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(8.dp)
                    rowGap(10.dp)
                    justifyContent(FlexJustifyContent.End)
                    alignContent(FlexAlignContent.End)
                    alignItems(FlexAlignItems.Center)
                },
            ) {
                secondaryActions()
                PrimaryButton(
                    text = stringResource(R.string.snake_back),
                    onClick = onBack,
                    modifier = Modifier.heightIn(min = 48.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.LineChevronLeft,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                PrimaryButton(
                    text = primaryLabel,
                    onClick = onPrimary,
                    modifier = Modifier.heightIn(min = 48.dp),
                    containerColor = primaryContainerColor,
                    contentColor = primaryContentColor,
                    icon = {
                        Icon(
                            imageVector = primaryIcon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        },
    )
}

@Composable
private fun SnakeOverlay(
    state: SnakeUiState,
    palette: GameTonalPalette,
    onStart: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onRevive: () -> Unit,
    onBack: () -> Unit,
    onSelectMode: (SnakeMode) -> Unit,
    onSelectSpeed: (SnakeSpeed) -> Unit,
    onToggleSound: () -> Unit,
    onToggleDpad: () -> Unit,
    switchGame: () -> Unit,
    onShowStage: () -> Unit,
) {
    val isTerminal = state.phase == SnakePhase.GameOver || state.phase == SnakePhase.Victory
    val title = when (state.phase) {
        SnakePhase.Ready -> stringResource(R.string.snake_ready_title)
        SnakePhase.Paused -> stringResource(R.string.snake_paused_title)
        SnakePhase.GameOver -> stringResource(R.string.snake_game_over_title)
        SnakePhase.Victory -> stringResource(R.string.snake_victory_title)
        SnakePhase.Playing -> ""
    }
    val primaryLabel = when (state.phase) {
        SnakePhase.Ready -> stringResource(R.string.snake_start)
        SnakePhase.Paused -> stringResource(R.string.snake_resume)
        SnakePhase.GameOver, SnakePhase.Victory -> stringResource(R.string.snake_restart)
        SnakePhase.Playing -> ""
    }
    val primaryIcon = when (state.phase) {
        SnakePhase.GameOver, SnakePhase.Victory -> Icons.Outlined.LineRestartAlt
        else -> Icons.Outlined.LinePlay
    }
    val primaryAction = when (state.phase) {
        SnakePhase.Paused -> onResume
        SnakePhase.GameOver, SnakePhase.Victory -> onRestart
        else -> onStart
    }

    SnakeDialog(
        title = title,
        primaryLabel = primaryLabel,
        primaryIcon = primaryIcon,
        onPrimary = primaryAction,
        onBack = onBack,
        onSystemBack = if (state.phase == SnakePhase.Paused) onResume else onBack,
        primaryContainerColor = if (state.phase == SnakePhase.GameOver) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        primaryContentColor = if (state.phase == SnakePhase.GameOver) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        secondaryActions = {
            when (state.phase) {
                SnakePhase.GameOver, SnakePhase.Victory -> PrimaryButton(
                    text = stringResource(R.string.snake_review_board),
                    onClick = onShowStage,
                    modifier = Modifier.heightIn(min = 48.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.LineVisibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )

                SnakePhase.Paused -> PrimaryButton(
                    text = stringResource(R.string.snake_restart),
                    onClick = onRestart,
                    modifier = Modifier.heightIn(min = 48.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.LineRestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )

                else -> Unit
            }
        },
    ) {
        GameSwitch(false, switchGame)
        if (isTerminal) {
            ResultStatsRow(state = state)
            if (state.justEarnedMilestoneReward && state.milestoneRewardPoints > 0) {
                StatusPill(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    icon = Icons.Outlined.LineMedal,
                    text = stringResource(R.string.snake_milestone_reward_earned, state.milestoneRewardPoints),
                )
            }
        } else {
            Text(
                text = stringResource(
                    if (state.phase == SnakePhase.Paused) {
                        R.string.snake_paused_description
                    } else {
                        R.string.snake_ready_description
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (state.phase == SnakePhase.Ready) {
            FoodLegend(palette = palette)
            if (state.milestoneRewardPoints > 0) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    StatusPill(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        icon = Icons.Outlined.LineMedal,
                        text = stringResource(
                            R.string.snake_milestone_reward_hint,
                            SNAKE_MILESTONE_TARGET_LENGTH,
                            state.milestoneRewardPoints,
                        ),
                    )
                }
            }
        }

        if (state.canRevive) {
            PrimaryButton(
                text = stringResource(CoreR.string.game_snake_revive_points, state.reviveCost),
                onClick = onRevive,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.LineShield,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }

        ModeSelector(
            selected = state.mode,
            onSelect = onSelectMode,
        )

        SpeedSelector(
            selected = state.speed,
            onSelect = onSelectSpeed,
        )

        QuickPreferenceRow(
            soundMuted = state.soundMuted,
            showDpad = state.showDpad,
            onToggleSound = onToggleSound,
            onToggleDpad = onToggleDpad,
        )
    }
}
