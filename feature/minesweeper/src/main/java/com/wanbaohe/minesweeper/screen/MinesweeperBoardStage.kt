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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.SoundEffectOnInteraction
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomOut
import com.wanbaohe.common.game.ProceduralGameAudio
import com.wanbaohe.common.game.GameSoundCue
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.engine.android.tilestage.GlTileImpulseEvent
import com.wanbaohe.engine.android.tilestage.GlTileParticleBurst
import com.wanbaohe.engine.android.tilestage.GlTileRippleEvent
import com.wanbaohe.engine.android.tilestage.GlTileSpec
import com.wanbaohe.engine.android.tilestage.GlTileStage
import com.wanbaohe.engine.android.tilestage.GlTileStageConfig
import com.wanbaohe.engine.android.tilestage.GlTileStagePalette
import com.wanbaohe.engine.android.tilestage.TileEaseMode
import com.wanbaohe.engine.android.tilestage.TileStageCameraProjection
import com.wanbaohe.engine.android.tilestage.TileStageViewMode
import com.wanbaohe.minesweeper.R
import com.wanbaohe.minesweeper.component.MinesweeperEvent
import com.wanbaohe.minesweeper.component.MinesweeperUiState
import com.wanbaohe.minesweeper.logic.Cell
import com.wanbaohe.minesweeper.logic.GameState
import com.wanbaohe.minesweeper.logic.chordPreviewNeighbors
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

@Composable
fun MinesweeperBoardStage(
    state: MinesweeperUiState,
    audio: ProceduralGameAudio,
    isWideLandscape: Boolean,
    onAdaptiveLayout: (widthDp: Float, heightDp: Float, wideLandscape: Boolean) -> Unit,
    onCellClick: (Int, Int) -> Unit,
    onCellLongClick: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    overlayContent: @Composable BoxScope.() -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val haptic = LocalHapticFeedback.current

    val rows = state.board.size.coerceAtLeast(1)
    val cols = state.board.firstOrNull()?.size?.coerceAtLeast(1) ?: 1
    val boardAspect = cols.toFloat() / rows.toFloat()

    val targetTilt = state.viewMode.tiltRad
    val animatedTilt by animateFloatAsState(targetValue = targetTilt, label = "stageTilt")
    val currentTilt by rememberUpdatedState(animatedTilt)

    val board by rememberUpdatedState(state.board)
    val gameState by rememberUpdatedState(state.gameState)
    val onTapCallback by rememberUpdatedState(onCellClick)
    val onLongClickCallback by rememberUpdatedState(onCellLongClick)
    val onLayoutCallback by rememberUpdatedState(onAdaptiveLayout)
    val audioState by rememberUpdatedState(audio)
    val soundEnabledState by rememberUpdatedState(state.soundEnabled)

    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var pressedCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var chordPreview by remember { mutableStateOf<Set<Pair<Int, Int>>>(emptySet()) }
    var waveAnimating by remember { mutableStateOf(false) }

    var rippleEvent by remember { mutableStateOf<GlTileRippleEvent?>(null) }
    var particleBurst by remember { mutableStateOf<GlTileParticleBurst?>(null) }
    var impulseEvent by remember { mutableStateOf<GlTileImpulseEvent?>(null) }

    val atlas = remember { createKeycapGlyphAtlas() }

    // Always render the 3D crystal acrylic stage (matching Decision Wheel & Board Games' default crystal glass style)
    val isGlass = true

    val palette = remember(colorScheme, isDark, isGlass) {
        val trayGlass = mixStageColor(
            colorScheme.surfaceContainerLow,
            colorScheme.primaryContainer,
            if (isDark) 0.54f else 0.68f
        )
        GlTileStagePalette(
            trayColor = trayGlass,
            trayBorderColor = if (isDark) colorScheme.primaryContainer else colorScheme.primary,
            slotColor = Color.Transparent,
            gridLineColor = Color.Transparent,
            accentColor = colorScheme.primary,
            isDarkTheme = isDark,
            isGlassTheme = isGlass
        )
    }

    val config = remember(cols, rows, boardAspect, animatedTilt) {
        GlTileStageConfig(
            cols = cols,
            rows = rows,
            boardAspect = boardAspect,
            tiltRad = animatedTilt,
            yawRad = 0f,
            trayPadding = 0.020f,
            trayCornerRadius = 0.065f,
            trayStyle = 0
        )
    }

    LaunchedEffect(state.lastEvent) {
        when (val event = state.lastEvent) {
            is MinesweeperEvent.Reveal -> {
                waveAnimating = true
                val u = (event.col + 0.5f) / cols
                val v = (event.row + 0.5f) / rows
                rippleEvent = GlTileRippleEvent(
                    seq = event.seq,
                    u = u,
                    v = v,
                    maxRadius = if (event.count >= 6) 0.68f else 0.36f,
                    color = colorScheme.primary
                )
                if (soundEnabledState) {
                    val pan = (u * 2f - 1f).coerceIn(-0.8f, 0.8f)
                    if (event.count > 1) {
                        audioState.play(GameSoundCue.Cascade(event.count, pan))
                    } else {
                        audioState.play(GameSoundCue.TileTap(pan))
                    }
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                delay(720L)
                waveAnimating = false
            }
            is MinesweeperEvent.Flag -> {
                waveAnimating = true
                val u = (event.col + 0.5f) / cols
                val v = (event.row + 0.5f) / rows
                rippleEvent = GlTileRippleEvent(
                    seq = event.seq,
                    u = u,
                    v = v,
                    maxRadius = 0.24f,
                    color = colorScheme.tertiary
                )
                if (soundEnabledState) {
                    val pan = (u * 2f - 1f).coerceIn(-0.8f, 0.8f)
                    audioState.play(GameSoundCue.Flag(placed = event.placed, pan = pan))
                }
                delay(360L)
                waveAnimating = false
            }
            is MinesweeperEvent.Explode -> {
                waveAnimating = true
                val u = (event.col + 0.5f) / cols
                val v = (event.row + 0.5f) / rows
                rippleEvent = GlTileRippleEvent(
                    seq = event.seq,
                    u = u,
                    v = v,
                    maxRadius = 0.9f,
                    color = colorScheme.error
                )
                particleBurst = GlTileParticleBurst(
                    seq = event.seq,
                    u = u,
                    v = v,
                    elevation = 0.06f,
                    speed = 1.65f,
                    size = 14f,
                    count = 36,
                    color = colorScheme.error
                )
                impulseEvent = GlTileImpulseEvent(
                    seq = event.seq,
                    tiltX = 0.06f,
                    tiltZ = -0.04f,
                    shakeStrength = 0.08f
                )
                if (soundEnabledState) {
                    audioState.play(
                        GameSoundCue.Impact(
                            heavy = true,
                            pan = (u * 2f - 1f).coerceIn(-0.8f, 0.8f)
                        )
                    )
                }
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                delay(760L)
                waveAnimating = false
            }
            is MinesweeperEvent.Win -> {
                waveAnimating = true
                rippleEvent = GlTileRippleEvent(
                    seq = event.seq,
                    u = 0.5f,
                    v = 0.5f,
                    maxRadius = 0.95f,
                    color = colorScheme.primary
                )
                particleBurst = GlTileParticleBurst(
                    seq = event.seq,
                    u = 0.5f,
                    v = 0.5f,
                    elevation = 0.08f,
                    speed = 1.5f,
                    size = 12f,
                    count = 32,
                    color = colorScheme.tertiary
                )
                if (soundEnabledState) {
                    audioState.play(GameSoundCue.Victory)
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                delay(600L)
                waveAnimating = false
            }
            is MinesweeperEvent.Reset -> {
                waveAnimating = false
                rippleEvent = null
                particleBurst = null
                impulseEvent = null
                zoom = 1f
                pan = Offset.Zero
                pressedCell = null
                chordPreview = emptySet()
            }
            null -> Unit
        }
    }

    LaunchedEffect(state.difficulty) {
        zoom = 1f
        pan = Offset.Zero
    }

    val tiles = remember(
        state.board,
        colorScheme,
        isDark,
        isGlass,
        pressedCell,
        chordPreview,
        waveAnimating,
        state.lastEvent
    ) {
        buildKeycapSpecs(
            board = state.board,
            isDark = isDark,
            isGlass = isGlass,
            surfaceColor = colorScheme.surfaceContainer,
            wellTint = colorScheme.primaryContainer,
            keycapA = colorScheme.primaryContainer,
            keycapB = colorScheme.secondaryContainer,
            keycapC = colorScheme.tertiaryContainer,
            tertiaryFill = mixStageColor(colorScheme.tertiaryContainer, colorScheme.tertiary, 0.28f),
            tertiaryAccent = colorScheme.tertiary,
            flagTint = colorScheme.error,
            errorColor = colorScheme.error,
            errorContainer = colorScheme.errorContainer,
            onErrorContainer = colorScheme.onErrorContainer,
            pressedCell = pressedCell,
            chordPreview = chordPreview,
            waveAnimating = waveAnimating,
            lastEvent = state.lastEvent
        )
    }

    SoundEffectOnInteraction(enabled = false) {
        BoxWithConstraints(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val slotWidth = maxWidth.value
            val slotHeight = maxHeight.value
            LaunchedEffect(slotWidth, slotHeight, isWideLandscape, state.difficulty) {
                onLayoutCallback(slotWidth, slotHeight, isWideLandscape)
            }

            Box(modifier = Modifier.fillMaxSize()) {
                GlTileStage(
                    config = config,
                    palette = palette,
                    tiles = tiles,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = pan.x
                            translationY = pan.y
                        },
                    atlas = atlas,
                    rippleEvent = rippleEvent,
                    particleBurst = particleBurst,
                    impulseEvent = impulseEvent,
                    tilesRevision = state.lastEvent?.seq ?: 0
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(cols, rows, boardAspect) {
                            val touchSlop = viewConfiguration.touchSlop
                            val longPressTimeout = viewConfiguration.longPressTimeoutMillis

                            fun clampPanFor(target: Offset, targetZoom: Float, w: Float, h: Float): Offset {
                                val maxX = (w * (targetZoom - 1f) * 0.5f).coerceAtLeast(0f)
                                val maxY = (h * (targetZoom - 1f) * 0.5f).coerceAtLeast(0f)
                                return Offset(
                                    x = target.x.coerceIn(-maxX, maxX),
                                    y = target.y.coerceIn(-maxY, maxY)
                                )
                            }

                            fun hitTest(pos: Offset): Pair<Int, Int>? {
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                if (w <= 1f || h <= 1f) return null
                                val localX = (pos.x - w * 0.5f - pan.x) / zoom + w * 0.5f
                                val localY = (pos.y - h * 0.5f - pan.y) / zoom + h * 0.5f
                                if (localX < 0f || localX > w || localY < 0f || localY > h) return null
                                val uv = TileStageCameraProjection.screenToBoardUv(
                                    nx = localX / w,
                                    ny = localY / h,
                                    viewportAspect = w / h,
                                    boardAspect = boardAspect,
                                    tiltRad = currentTilt,
                                    yawRad = 0f
                                ) ?: return null
                                if (uv.x !in 0f..1f || uv.y !in 0f..1f) return null
                                val c = (uv.x * cols).toInt().coerceIn(0, cols - 1)
                                val r = (uv.y * rows).toInt().coerceIn(0, rows - 1)
                                if (r !in board.indices || c !in board[r].indices) return null
                                return r to c
                            }

                            fun updatePressPreview(pos: Offset) {
                                if (gameState == GameState.WON || gameState == GameState.LOST) {
                                    pressedCell = null
                                    chordPreview = emptySet()
                                    return
                                }
                                val hit = hitTest(pos)
                                pressedCell = hit
                                chordPreview = if (hit != null) {
                                    chordPreviewNeighbors(board, hit.first, hit.second).toSet()
                                } else {
                                    emptySet()
                                }
                            }

                            fun clearPressPreview() {
                                pressedCell = null
                                chordPreview = emptySet()
                            }

                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downTime = System.currentTimeMillis()
                                var totalMove = 0f
                                var multiTouch = false
                                var longPressFired = false
                                var lastPos = down.position
                                updatePressPreview(down.position)

                                var keepGoing = true
                                while (keepGoing) {
                                    val remaining = (longPressTimeout - (System.currentTimeMillis() - downTime))
                                        .coerceAtLeast(1L)
                                    val event = if (!longPressFired && !multiTouch && totalMove <= touchSlop) {
                                        withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                    } else {
                                        awaitPointerEvent()
                                    }

                                    if (event == null) {
                                        longPressFired = true
                                        pressedCell?.let { (r, c) ->
                                            onLongClickCallback(r, c)
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        clearPressPreview()
                                    } else {
                                        val active = event.changes.filter { it.pressed }
                                        if (active.size >= 2) {
                                            multiTouch = true
                                            val z = event.calculateZoom()
                                            val p = event.calculatePan()
                                            if (abs(z - 1f) > 1e-4f || p.getDistance() > 0.5f) {
                                                val newZoom = (zoom * z).coerceIn(1f, 2.6f)
                                                zoom = newZoom
                                                pan = clampPanFor(
                                                    pan + p,
                                                    newZoom,
                                                    size.width.toFloat(),
                                                    size.height.toFloat()
                                                )
                                            }
                                            event.changes.forEach { it.consume() }
                                            clearPressPreview()
                                        } else if (active.size == 1) {
                                            val pos = active.first().position
                                            val delta = pos - lastPos
                                            lastPos = pos
                                            totalMove += delta.getDistance()
                                            if (!multiTouch && !longPressFired) {
                                                if (totalMove > touchSlop) {
                                                    clearPressPreview()
                                                } else {
                                                    updatePressPreview(pos)
                                                }
                                            }
                                            if (zoom > 1.02f && (multiTouch || totalMove > touchSlop)) {
                                                pan = clampPanFor(
                                                    pan + delta,
                                                    zoom,
                                                    size.width.toFloat(),
                                                    size.height.toFloat()
                                                )
                                                event.changes.forEach { it.consume() }
                                            }
                                        }

                                        keepGoing = event.changes.any { it.pressed }
                                        if (!keepGoing) {
                                            if (!multiTouch && !longPressFired && totalMove <= touchSlop) {
                                                val hit = hitTest(lastPos) ?: hitTest(down.position)
                                                if (hit != null) {
                                                    onTapCallback(hit.first, hit.second)
                                                }
                                            }
                                            clearPressPreview()
                                        }
                                    }
                                }
                            }
                        }
                )

                if (zoom > 1.05f) {
                    GlassTonalButton(
                        onClick = {
                            zoom = 1f
                            pan = Offset.Zero
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineZoomOut,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text(
                            text = stringResource(R.string.minesweeper_reset_zoom)
                        )
                    }
                }

                overlayContent()
            }
        }
    }
}

private fun buildKeycapSpecs(
    board: List<List<Cell>>,
    isDark: Boolean,
    isGlass: Boolean,
    surfaceColor: Color,
    wellTint: Color,
    keycapA: Color,
    keycapB: Color,
    keycapC: Color,
    tertiaryFill: Color,
    tertiaryAccent: Color,
    flagTint: Color,
    errorColor: Color,
    errorContainer: Color,
    onErrorContainer: Color,
    pressedCell: Pair<Int, Int>?,
    chordPreview: Set<Pair<Int, Int>>,
    waveAnimating: Boolean,
    lastEvent: MinesweeperEvent?
): List<GlTileSpec> {
    if (board.isEmpty()) return emptyList()
    val rows = board.size
    val cols = board.firstOrNull()?.size ?: return emptyList()
    if (cols == 0) return emptyList()
    val sizeU = 0.89f / cols
    val sizeV = 0.89f / rows
    // Height smoothly extrudes via depthFactor in kTileVert across 2D -> 2.5D -> 3D
    val elevScale = 1.32f
    // Translucent crystal top alpha target: 0.36..0.46 for raised caps, airy recessed panes for revealed cells
    val wellAlpha = if (isGlass) (if (isDark) 0.14f else 0.18f) else 0.82f
    val capAlpha = if (isGlass) (if (isDark) 0.38f else 0.42f) else 1f
    val flagAlpha = if (isGlass) (if (isDark) 0.43f else 0.45f) else 1f
    val alertAlpha = if (isGlass) 0.46f else 1f
    val wellFill = mixStageColor(surfaceColor, wellTint, 0.16f).copy(alpha = wellAlpha)
    val chordWellFill = mixStageColor(surfaceColor, tertiaryAccent, 0.24f).copy(alpha = if (isGlass) 0.30f else 0.86f)
    val detonatedFill = mixStageColor(errorContainer, errorColor, 0.24f).copy(alpha = alertAlpha)
    val revealedMineFill = mixStageColor(surfaceColor, errorContainer, 0.62f).copy(alpha = alertAlpha)
    val specs = ArrayList<GlTileSpec>(rows * cols)

    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val cell = board[r][c]
            val u = (c + 0.5f) / cols
            val v = (r + 0.5f) / rows
            val isPressed = pressedCell == (r to c)
            val isChordPreview = chordPreview.contains(r to c)

            when {
                cell.isWrongFlag -> {
                    specs.add(
                        GlTileSpec(
                            fromU = u,
                            fromV = v,
                            sizeU = sizeU,
                            sizeV = sizeV,
                            fromElevation = 0.044f * elevScale,
                            toElevation = 0.044f * elevScale,
                            cornerRadius = 0.16f,
                            glow = 0.32f,
                            specular = if (isGlass) 0.66f else 0.45f,
                            glyphIndex = GLYPH_WRONG_FLAG_INDEX,
                            fillColor = detonatedFill,
                            accentColor = errorColor,
                            glyphTint = errorColor.copy(alpha = 0.98f)
                        )
                    )
                }

                cell.isRevealed && cell.isMine -> {
                    val delay = (cell.revealWaveOrder.coerceAtLeast(0) * 0.022f).coerceAtMost(0.32f)
                    val animateWave = waveAnimating && cell.revealWaveOrder >= 0
                    val targetElev = (if (cell.isDetonatedMine) 0.028f else 0.014f) * elevScale
                    specs.add(
                        GlTileSpec(
                            fromU = u,
                            fromV = v,
                            sizeU = sizeU,
                            sizeV = sizeV,
                            fromElevation = if (animateWave) 0.052f * elevScale else targetElev,
                            toElevation = targetElev,
                            fromScale = if (animateWave) 0.78f else 1f,
                            toScale = 1f,
                            cornerRadius = 0.16f,
                            glow = if (cell.isDetonatedMine) 0.85f else 0.18f,
                            specular = if (cell.isDetonatedMine) 0.72f else 0.38f,
                            glyphIndex = GLYPH_MINE_INDEX,
                            delaySeconds = if (animateWave) delay else 0f,
                            durationSeconds = if (animateWave) 0.26f else 0f,
                            flipFromRad = if (animateWave) 0.25f else 0f,
                            easeMode = if (cell.isDetonatedMine) TileEaseMode.SpringPop else TileEaseMode.EaseOut,
                            fillColor = if (cell.isDetonatedMine) detonatedFill else revealedMineFill,
                            accentColor = errorColor,
                            glyphTint = onErrorContainer.copy(alpha = 0.98f)
                        )
                    )
                }

                cell.isRevealed -> {
                    val delay = (cell.revealWaveOrder.coerceAtLeast(0) * 0.022f).coerceAtMost(0.32f)
                    val animateWave = waveAnimating && cell.revealWaveOrder >= 0
                    val targetElev = if (isPressed) 0.0035f else 0.0055f
                    specs.add(
                        GlTileSpec(
                            fromU = u,
                            fromV = v,
                            sizeU = sizeU,
                            sizeV = sizeV,
                            fromElevation = if (animateWave) 0.052f * elevScale else targetElev,
                            toElevation = targetElev,
                            cornerRadius = 0.16f,
                            glow = if (isChordPreview) 0.16f else 0f,
                            specular = if (isGlass) 0.24f else 0.14f,
                            glyphIndex = if (cell.neighborMines in 1..8) cell.neighborMines - 1 else -1,
                            delaySeconds = if (animateWave) delay else 0f,
                            durationSeconds = if (animateWave) 0.24f else 0f,
                            flipFromRad = if (animateWave) 0.35f else 0f,
                            fillColor = if (isChordPreview) chordWellFill else wellFill,
                            accentColor = mixStageColor(surfaceColor, tertiaryAccent, 0.3f),
                            glyphTint = numberColor(cell.neighborMines, isDark).copy(alpha = 0.98f)
                        )
                    )
                }

                cell.isFlagged -> {
                    val popThisFlag = waveAnimating &&
                        lastEvent is MinesweeperEvent.Flag &&
                        lastEvent.placed &&
                        lastEvent.row == r &&
                        lastEvent.col == c
                    val sink = isPressed || isChordPreview
                    val elev = (if (sink) 0.018f else 0.052f) * elevScale
                    specs.add(
                        GlTileSpec(
                            fromU = u,
                            fromV = v,
                            sizeU = sizeU,
                            sizeV = sizeV,
                            fromElevation = elev,
                            toElevation = elev,
                            fromScale = if (popThisFlag) 0.7f else 1f,
                            toScale = 1f,
                            cornerRadius = 0.16f,
                            glow = 0.28f,
                            specular = if (isGlass) 0.78f else 0.58f,
                            glyphIndex = GLYPH_FLAG_INDEX,
                            durationSeconds = if (popThisFlag) 0.28f else 0f,
                            easeMode = TileEaseMode.SpringPop,
                            fillColor = tertiaryFill.copy(alpha = flagAlpha),
                            accentColor = tertiaryAccent,
                            glyphTint = flagTint.copy(alpha = 0.98f)
                        )
                    )
                }

                else -> {
                    val baseColor = when ((r + c) % 3) {
                        0 -> keycapA
                        1 -> keycapB
                        else -> keycapC
                    }
                    val sink = isPressed || isChordPreview
                    val targetElev = (if (sink) 0.018f else 0.048f) * elevScale
                    specs.add(
                        GlTileSpec(
                            fromU = u,
                            fromV = v,
                            sizeU = sizeU,
                            sizeV = sizeV,
                            fromElevation = targetElev,
                            toElevation = targetElev,
                            cornerRadius = 0.16f,
                            glow = if (isChordPreview) 0.18f else 0f,
                            specular = if (isGlass) 0.76f else 0.56f,
                            glyphIndex = -1,
                            delaySeconds = 0f,
                            durationSeconds = 0f,
                            fillColor = baseColor.copy(alpha = capAlpha),
                            accentColor = mixStageColor(baseColor, tertiaryAccent, 0.28f)
                        )
                    )
                }
            }
        }
    }
    return specs
}
