package com.wanbaohe.pinball.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlexAlignContent
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.engine.android.surface.GameSurface
import com.wanbaohe.pinball.R
import com.wanbaohe.pinball.component.PINBALL_MAX_LEVEL
import com.wanbaohe.pinball.component.PinballComponent
import com.wanbaohe.pinball.component.PinballPhase
import com.wanbaohe.pinball.component.PinballThemeColors
import com.wanbaohe.pinball.component.PinballUiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.ceil

private val LevelRows = (1..PINBALL_MAX_LEVEL).chunked(4)

@Immutable
private data class PinballChromeState(
    val phase: PinballPhase = PinballPhase.Ready,
    val awaitingInitialStart: Boolean = true,
) {
    val isLiveCanvasInteractive: Boolean
        get() = phase == PinballPhase.Playing || (phase == PinballPhase.Ready && !awaitingInitialStart)
}

@Composable
fun PinballScreen(component: PinballComponent) {
    val chromeFlow = remember(component) {
        component.uiState
            .map { PinballChromeState(phase = it.phase, awaitingInitialStart = it.awaitingInitialStart) }
            .distinctUntilChanged()
    }
    val chrome by chromeFlow.collectAsState(initial = PinballChromeState())
    var isGameOverPanelVisible by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val colorScheme = MaterialTheme.colorScheme
    val showTopBarIconBackground = LocalSettingsState.current.isGlassAlphaEnabled
    val topBarIconColors = IconButtonDefaults.iconButtonColors(
        containerColor = colorScheme.primaryContainer,
        contentColor = if (showTopBarIconBackground) {
            colorScheme.onPrimaryContainer
        } else {
            colorScheme.onSurface
        },
    )
    LaunchedEffect(chrome.phase) {
        if (chrome.phase == PinballPhase.GameOver) isGameOverPanelVisible = true
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) component.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(
        colorScheme.surfaceContainer,
        colorScheme.primaryContainer,
        colorScheme.secondaryContainer,
        colorScheme.tertiaryContainer,
        colorScheme.onSecondaryContainer,
        colorScheme.error,
    ) {
        component.updateTheme(
            PinballThemeColors(
                border = colorScheme.surfaceContainer.toArgb(),
                primary = colorScheme.primaryContainer.toArgb(),
                secondary = colorScheme.secondaryContainer.toArgb(),
                tertiary = colorScheme.tertiaryContainer.toArgb(),
                onSecondary = colorScheme.onSecondaryContainer.toArgb(),
                error = colorScheme.error.toArgb(),
            )
        )
    }

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (chrome.isLiveCanvasInteractive) {
                    Modifier.systemGestureExclusion()
                } else {
                    Modifier
                }
            ),
        title = stringResource(R.string.pinball_title),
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
                    contentDescription = stringResource(R.string.pinball_back),
                    modifier = Modifier,
                )
            }
        },
        colors = topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        actions = {
            when {
                chrome.isLiveCanvasInteractive -> {
                    GlassIconButton(
                        onClick = component::pause,
                        modifier = Modifier.size(48.dp),
                        colors = topBarIconColors,
                        showBackground = showTopBarIconBackground,
                        glassBorderWidth = 0.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LinePauseBars,
                            contentDescription = stringResource(R.string.pinball_pause),
                            modifier = Modifier,
                        )
                    }
                }

                chrome.phase == PinballPhase.GameOver && !isGameOverPanelVisible -> {
                    GlassIconButton(
                        onClick = { isGameOverPanelVisible = true },
                        modifier = Modifier.size(48.dp),
                        colors = topBarIconColors,
                        showBackground = showTopBarIconBackground,
                        glassBorderWidth = 0.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.pinball_show_result),
                            modifier = Modifier,
                        )
                    }
                }
            }
        },
        background = {
            GameSurface(
                controller = component.engineController,
                modifier = Modifier.fillMaxSize(),
                onSnapshot = component::updateSnapshot,
                translucent = true,
            )
        },
        foreground = {
            GameHudContainer(
                uiState = component.uiState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        horizontal = AppTheme.dimens.pageHorizontal,
                        vertical = 12.dp,
                    ),
            )
            if (
                !chrome.isLiveCanvasInteractive &&
                (chrome.phase != PinballPhase.GameOver || isGameOverPanelVisible)
            ) {
                GameOverlayContainer(
                    uiState = component.uiState,
                    onLaunch = component::launch,
                    onResume = component::resume,
                    onRestart = component::restart,
                    onBack = component.onGoBack,
                    onSelectLevel = component::selectLevel,
                    onShowStage = { isGameOverPanelVisible = false },
                )
            }
        },
    )
    BackHandler {
        if (chrome.phase == PinballPhase.Playing) {
            component.pause()
        } else {
            component.onGoBack()
        }
    }
}

@Composable
private fun GameHudContainer(
    uiState: StateFlow<PinballUiState>,
    modifier: Modifier = Modifier,
) {
    val state by uiState.collectAsState()
    GameHud(state = state, modifier = modifier)
}

@Composable
private fun GameOverlayContainer(
    uiState: StateFlow<PinballUiState>,
    onLaunch: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    onSelectLevel: (Int) -> Unit,
    onShowStage: () -> Unit,
) {
    val state by uiState.collectAsState()
    GameOverlay(
        state = state,
        onLaunch = onLaunch,
        onResume = onResume,
        onRestart = onRestart,
        onBack = onBack,
        onSelectLevel = onSelectLevel,
        onShowStage = onShowStage,
    )
}

@Composable
private fun GameHud(state: PinballUiState, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.phase == PinballPhase.Ready && !state.awaitingInitialStart) {
                Text(
                    text = stringResource(R.string.pinball_aim_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            } else {
                if (state.ballCount > 1) {
                    Text(
                        text = stringResource(R.string.pinball_split_active, state.ballCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (state.enlargedBallCount > 0) {
                    Text(
                        text = stringResource(
                            R.string.pinball_enlarge_active,
                            ceil(state.enlargeSeconds).toInt(),
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 16.dp),
                    )
                }
                if (state.combo > 1) {
                    Text(
                        text = stringResource(R.string.pinball_combo, state.combo),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = state.score.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.pinball_score),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.pinball_level_lives, state.level, state.lives),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.pinball_bricks_remaining, state.remainingBricks),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (state.bestScore > 0) {
                    Text(
                        text = stringResource(R.string.pinball_best_value, state.bestScore),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        GlassLinearProgressIndicator(
            progress = { if (state.combo > 1) state.comboProgress else 0f },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
        )
    }
}

@Composable
private fun PowerUpLegend() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PowerUpLegendRow(
            color = MaterialTheme.colorScheme.secondaryContainer,
            text = stringResource(R.string.pinball_split_description),
        )
        PowerUpLegendRow(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            text = stringResource(R.string.pinball_enlarge_description),
        )
        PowerUpLegendRow(
            color = MaterialTheme.colorScheme.error,
            text = stringResource(R.string.pinball_armor_description),
        )
    }
}

@Composable
private fun PowerUpLegendRow(color: Color, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.size(12.dp).background(color, CircleShape))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LevelSelector(
    currentLevel: Int,
    onSelectLevel: (Int) -> Unit,
) {
    val activeSlot = ((currentLevel - 1).coerceAtLeast(0) % PINBALL_MAX_LEVEL) + 1
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.pinball_select_level),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.pinball_select_level_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        LevelRows.forEach { levels ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                levels.forEach { level ->
                    val isCurrent = level == activeSlot
                    val levelDescription = stringResource(R.string.pinball_level_option, level)
                    GlassButton(
                        onClick = { onSelectLevel(level) },
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = if (isCurrent) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        borderWidth = 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = levelDescription },
                    ) {
                        Text(
                            text = level.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameDialog(
    title: String,
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimary: () -> Unit,
    onBack: (() -> Unit)?,
    primaryContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    primaryContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    secondaryActions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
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
                    rowGap(12.dp)
                    justifyContent(FlexJustifyContent.End)
                    alignContent(FlexAlignContent.End)
                    alignItems(FlexAlignItems.Center)
                },
            ) {
                secondaryActions()
                if (onBack != null) {
                    PrimaryButton(
                        text = stringResource(R.string.pinball_back),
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
                }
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
private fun GameOverlay(
    state: PinballUiState,
    onLaunch: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    onSelectLevel: (Int) -> Unit,
    onShowStage: () -> Unit,
) {
    val title = when (state.phase) {
        PinballPhase.Ready -> stringResource(
            if (state.score == 0 && state.lives == 3) R.string.pinball_ready else R.string.pinball_ball_ready
        )
        PinballPhase.Paused -> stringResource(R.string.pinball_paused)
        PinballPhase.GameOver -> stringResource(R.string.pinball_game_over)
        PinballPhase.LevelComplete -> stringResource(R.string.pinball_level_complete)
        PinballPhase.Playing -> ""
    }
    val description = when (state.phase) {
        PinballPhase.Ready -> stringResource(
            if (state.score == 0 && state.lives == 3) {
                R.string.pinball_ready_description
            } else {
                R.string.pinball_ball_ready_description
            }
        )
        PinballPhase.Paused -> stringResource(R.string.pinball_paused_description)
        PinballPhase.LevelComplete -> stringResource(R.string.pinball_level_complete_description)
        else -> null
    }
    val primaryLabel = when (state.phase) {
        PinballPhase.Ready -> stringResource(R.string.pinball_launch)
        PinballPhase.Paused -> stringResource(R.string.pinball_resume)
        PinballPhase.GameOver -> stringResource(R.string.pinball_restart)
        PinballPhase.LevelComplete -> stringResource(R.string.pinball_next_level)
        PinballPhase.Playing -> ""
    }
    val primaryIcon = when (state.phase) {
        PinballPhase.GameOver -> Icons.Outlined.Refresh
        PinballPhase.LevelComplete -> Icons.Outlined.LineChevronRight
        else -> Icons.Outlined.LinePlay
    }
    val primaryAction = when (state.phase) {
        PinballPhase.Paused -> onResume
        PinballPhase.GameOver -> onRestart
        else -> onLaunch
    }
    GameDialog(
        title = title,
        primaryLabel = primaryLabel,
        primaryIcon = primaryIcon,
        onPrimary = primaryAction,
        onBack = if (state.phase == PinballPhase.Ready) null else onBack,
        secondaryActions = {
            when (state.phase) {
                PinballPhase.GameOver -> PrimaryButton(
                    text = stringResource(R.string.pinball_back_to_scene),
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

                PinballPhase.Paused -> PrimaryButton(
                    text = stringResource(R.string.pinball_restart),
                    onClick = onRestart,
                    modifier = Modifier.heightIn(min = 48.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )

                else -> Unit
            }
        },
        primaryContainerColor = if (state.phase == PinballPhase.GameOver) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        primaryContentColor = if (state.phase == PinballPhase.GameOver) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
    ) {
        if (description != null) {
            Text(
                text = description,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (state.phase == PinballPhase.Ready) PowerUpLegend()
        if (state.phase == PinballPhase.GameOver || state.phase == PinballPhase.LevelComplete) {
            Text(
                text = stringResource(R.string.pinball_score_value, state.score),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.pinball_best_value, state.bestScore),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LevelSelector(
            currentLevel = state.level,
            onSelectLevel = onSelectLevel,
        )
    }
}
