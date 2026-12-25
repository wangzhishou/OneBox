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

package com.wanbaohe.survive30s.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.systemGestureExclusion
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReplay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.common.game.GameTonalPalette
import com.wanbaohe.common.game.rememberGameTonalPalette
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.EngineSnapshot
import com.wanbaohe.engine.android.surface.GameSurface
import com.wanbaohe.survive30s.R
import com.wanbaohe.survive30s.component.GameState
import com.wanbaohe.survive30s.component.Survive30sComponent
import com.wanbaohe.survive30s.component.SurviveThemeColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.hypot

@Immutable
private data class SurviveChromeState(
    val gameState: GameState = GameState.IDLE,
    val shieldCount: Int = 0,
    val soundMuted: Boolean = false,
)

@Composable
fun Survive30sScreen(
    component: Survive30sComponent,
) {
    // 仅收集低频外壳状态，避免 60Hz 计时/危险度刷新触发整页重组
    val chromeFlow = remember(component) {
        component.uiState.map {
            SurviveChromeState(
                gameState = it.gameState,
                shieldCount = it.shieldCount,
                soundMuted = it.soundMuted,
            )
        }.distinctUntilChanged()
    }
    val chrome by chromeFlow.collectAsState(initial = SurviveChromeState())
    val haptic = LocalHapticFeedback.current
    var previousGameState by remember { mutableStateOf(chrome.gameState) }
    var previousShieldCount by remember { mutableStateOf(chrome.shieldCount) }
    var isGameOverPanelVisible by remember { mutableStateOf(true) }

    val colorScheme = MaterialTheme.colorScheme
    val tonalPalette = rememberGameTonalPalette()
    val settingsState = LocalSettingsState.current
    val isGlassEnabled = settingsState.isGlassAlphaEnabled
    val isDarkTheme = colorScheme.surface.luminance() < 0.5f

    val topBarIconColors = IconButtonDefaults.iconButtonColors(
        containerColor = colorScheme.primaryContainer,
        contentColor = if (isGlassEnabled) {
            colorScheme.onPrimaryContainer
        } else {
            colorScheme.onSurface
        },
    )
    val mutedTopBarIconColors = IconButtonDefaults.iconButtonColors(
        containerColor = colorScheme.surfaceContainer,
        contentColor = colorScheme.onSurfaceVariant,
    )

    LaunchedEffect(chrome.gameState, chrome.shieldCount) {
        if (chrome.shieldCount > previousShieldCount) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        }
        if (chrome.gameState != previousGameState) {
            if (chrome.gameState == GameState.GAME_OVER) isGameOverPanelVisible = true
            when (chrome.gameState) {
                GameState.GAME_OVER -> haptic.performHapticFeedback(HapticFeedbackType.Reject)
                GameState.WIN -> {
                    haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
                    AppToastHost.showConfetti()
                }
                else -> Unit
            }
        }
        previousGameState = chrome.gameState
        previousShieldCount = chrome.shieldCount
    }

    LaunchedEffect(tonalPalette, colorScheme.surface, isDarkTheme) {
        component.updateTheme(
            tonalPalette.toSurviveThemeColors(
                surface = colorScheme.surface,
                isDarkTheme = isDarkTheme,
            )
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) component.pauseGame()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val density = LocalDensity.current
    val statusTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val topBarAllowancePx = with(density) { 64.dp.toPx() }
    val bottomBreathPx = with(density) { 12.dp.toPx() }
    val dragStartSlopPx = with(density) { 18.dp.toPx() }
    val currentGameState by rememberUpdatedState(chrome.gameState)
    var stageWidthPx by remember { mutableStateOf(0f) }
    var stageHeightPx by remember { mutableStateOf(0f) }

    LaunchedEffect(stageWidthPx, stageHeightPx, statusTopPx, navBottomPx) {
        if (stageWidthPx <= 0f || stageHeightPx <= 0f) return@LaunchedEffect
        val safeTop = ((statusTopPx + topBarAllowancePx) / stageHeightPx).coerceIn(0.06f, 0.28f)
        val safeBottom = ((navBottomPx + bottomBreathPx) / stageHeightPx).coerceIn(0.02f, 0.20f)
        component.updateViewport(stageWidthPx, stageHeightPx, safeTop, safeBottom)
    }

    val isResultOverlayCoveringStage = chrome.gameState == GameState.PAUSED ||
        chrome.gameState == GameState.WIN ||
        (chrome.gameState == GameState.GAME_OVER && isGameOverPanelVisible)
    LaunchedEffect(isResultOverlayCoveringStage) {
        component.updateOverlayDim(isResultOverlayCoveringStage)
    }

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (chrome.gameState == GameState.PLAYING) {
                    Modifier.systemGestureExclusion()
                } else {
                    Modifier
                }
            )
            .pointerInput(Unit) {
                var idleAccumX = 0f
                var idleAccumY = 0f
                var startedByDrag = false
                detectDragGestures(
                    onDragStart = {
                        idleAccumX = 0f
                        idleAccumY = 0f
                        startedByDrag = false
                        if (currentGameState == GameState.PLAYING) {
                            component.onDragStart()
                        }
                    },
                    onDragCancel = {
                        component.onDragEnd()
                    },
                    onDragEnd = {
                        component.onDragEnd()
                    },
                ) { change, dragAmount ->
                    when (currentGameState) {
                        GameState.PLAYING -> {
                            change.consume()
                            component.onDragDelta(dragAmount.x, dragAmount.y)
                        }
                        GameState.IDLE -> {
                            if (startedByDrag) {
                                change.consume()
                                component.onDragDelta(dragAmount.x, dragAmount.y)
                            } else {
                                idleAccumX += dragAmount.x
                                idleAccumY += dragAmount.y
                                if (hypot(idleAccumX, idleAccumY) >= dragStartSlopPx) {
                                    startedByDrag = true
                                    change.consume()
                                    component.startGame()
                                    component.onDragStart()
                                    component.onDragDelta(dragAmount.x, dragAmount.y)
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            },
        title = {
            if (chrome.gameState == GameState.PLAYING) {
                SurviveTopChronometer(
                    uiState = component.uiState,
                    palette = tonalPalette,
                )
            } else {
                Text(
                    text = stringResource(R.string.survive_30s_title),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    textAlign = TextAlign.Center,
                )
            }
        },
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        isBackHandler = false,
        navigationIcon = {
            GlassIconButton(
                onClick = component.onGoBack,
                modifier = Modifier.size(48.dp),
                colors = topBarIconColors,
                showBackground = isGlassEnabled,
                glassBorderWidth = 0.dp,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineChevronLeft,
                    contentDescription = stringResource(R.string.survive_30s_back),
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    onClick = component::toggleSoundMuted,
                    modifier = Modifier.size(48.dp),
                    colors = if (chrome.soundMuted) mutedTopBarIconColors else topBarIconColors,
                    showBackground = isGlassEnabled,
                    glassBorderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = if (chrome.soundMuted) {
                            Icons.Outlined.LineVolumeOff
                        } else {
                            Icons.Outlined.LineVolumeUp
                        },
                        contentDescription = stringResource(
                            if (chrome.soundMuted) R.string.survive_30s_unmute else R.string.survive_30s_mute,
                        ),
                    )
                }

                when {
                    chrome.gameState == GameState.PLAYING -> {
                        GlassIconButton(
                            onClick = component::pauseGame,
                            modifier = Modifier.size(48.dp),
                            colors = topBarIconColors,
                            showBackground = isGlassEnabled,
                            glassBorderWidth = 0.dp,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LinePauseBars,
                                contentDescription = stringResource(R.string.survive_30s_pause),
                            )
                        }
                    }

                    chrome.gameState == GameState.GAME_OVER && !isGameOverPanelVisible -> {
                        GlassIconButton(
                            onClick = { isGameOverPanelVisible = true },
                            modifier = Modifier.size(48.dp),
                            colors = topBarIconColors,
                            showBackground = isGlassEnabled,
                            glassBorderWidth = 0.dp,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineReplay,
                                contentDescription = stringResource(R.string.survive_30s_show_result),
                            )
                        }
                    }
                }
            }
        },
        backgroundImage = {
            Survive3DStage(
                controller = component.engineController,
                onSnapshot = component::updateSnapshot,
                onViewportChanged = { width, height ->
                    stageWidthPx = width
                    stageHeightPx = height
                },
                modifier = Modifier.fillMaxSize(),
            )
        },
        foreground = {
            if (chrome.gameState == GameState.PLAYING) {
                SurvivePhaseWhisper(
                    uiState = component.uiState,
                    palette = tonalPalette,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 68.dp),
                )
            }
            SurviveOverlayHost(
                component = component,
                gameState = chrome.gameState,
                isGameOverPanelVisible = isGameOverPanelVisible,
                palette = tonalPalette,
                onHideGameOverPanel = { isGameOverPanelVisible = false },
            )
        },
    )

    // 对局中系统返回只暂停不退出；查看定格现场时返回先呼回战报；其余态直接退出
    BackHandler {
        when {
            chrome.gameState == GameState.PLAYING -> component.pauseGame()
            chrome.gameState == GameState.GAME_OVER && !isGameOverPanelVisible -> isGameOverPanelVisible = true
            else -> component.onGoBack()
        }
    }
}

@Composable
private fun SurviveOverlayHost(
    component: Survive30sComponent,
    gameState: GameState,
    isGameOverPanelVisible: Boolean,
    palette: GameTonalPalette,
    onHideGameOverPanel: () -> Unit,
) {
    // 仅在非 PLAYING 态渲染浮层时才读取完整战绩快照，确保对局中零额外重组
    val showOverlay = gameState != GameState.PLAYING &&
        (gameState != GameState.GAME_OVER || isGameOverPanelVisible)

    AnimatedVisibility(
        visible = showOverlay,
        enter = fadeIn() + scaleIn(initialScale = 0.96f),
        exit = fadeOut() + scaleOut(targetScale = 0.96f),
    ) {
        val snapshot by component.uiState.collectAsState()
        when (gameState) {
            GameState.IDLE -> SurviveIdleOverlay(
                bestTime = snapshot.bestTime,
                palette = palette,
                onStart = component::startGame,
            )

            GameState.PAUSED -> SurvivePausedOverlay(
                elapsed = snapshot.elapsedSec,
                bestTime = snapshot.bestTime,
                phase = snapshot.phase,
                palette = palette,
                onResume = component::resumeGame,
                onRestart = component::startGame,
                onBack = component.onGoBack,
            )

            GameState.GAME_OVER -> SurviveGameOverOverlay(
                elapsed = snapshot.elapsedSec,
                bestTime = snapshot.bestTime,
                isNewRecord = snapshot.isNewRecord,
                nearMissCount = snapshot.nearMissCount,
                phase = snapshot.phase,
                canRevive = snapshot.canRevive,
                reviveCost = snapshot.reviveCost,
                palette = palette,
                onRevive = component::revive,
                onRestart = component::startGame,
                onBack = component.onGoBack,
                onShowStage = onHideGameOverPanel,
                onWatchAds = component.onNavigateToAdWatch,
            )

            GameState.WIN -> SurviveWinOverlay(
                nearMissCount = snapshot.nearMissCount,
                palette = palette,
                onRestart = component::startGame,
                onBack = component.onGoBack,
            )

            GameState.PLAYING -> Unit
        }
    }
}

@Composable
private fun Survive3DStage(
    controller: EngineController,
    onSnapshot: (EngineSnapshot) -> Unit,
    onViewportChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnViewportChanged by rememberUpdatedState(onViewportChanged)
    Box(
        modifier = modifier.onSizeChanged { size ->
            if (size.width > 0 && size.height > 0) {
                currentOnViewportChanged(size.width.toFloat(), size.height.toFloat())
            }
        },
    ) {
        GameSurface(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
            onSnapshot = onSnapshot,
            translucent = true,
            handleTouchInView = false,
            hapticsStrength = LocalSettingsState.current.hapticsStrength,
        )
    }
}

private fun GameTonalPalette.toSurviveThemeColors(
    surface: Color,
    isDarkTheme: Boolean,
): SurviveThemeColors = SurviveThemeColors(
    primaryContainer = primaryContainer.toArgb(),
    onPrimaryContainer = onPrimaryContainer.toArgb(),
    secondaryContainer = secondaryContainer.toArgb(),
    onSecondaryContainer = onSecondaryContainer.toArgb(),
    tertiaryContainer = tertiaryContainer.toArgb(),
    onTertiaryContainer = onTertiaryContainer.toArgb(),
    neutralContainer = neutralContainer.toArgb(),
    onNeutralContainer = onNeutralContainer.toArgb(),
    errorContainer = errorContainer.toArgb(),
    onErrorContainer = onErrorContainer.toArgb(),
    player = errorInk.toArgb(),
    surface = surface.toArgb(),
    isDarkTheme = isDarkTheme,
)
