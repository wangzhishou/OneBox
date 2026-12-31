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

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBackspace
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBarChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGrid4x4
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePause
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSingleEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTimer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.wanbaohe.common.game.GameAdaptiveStage
import com.wanbaohe.common.game.transparentGameTopBarColors
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.engine.android.tilestage.GlTileParticleBurst
import com.wanbaohe.engine.android.tilestage.GlTileRippleEvent
import com.wanbaohe.engine.android.tilestage.GlTileSpec
import com.wanbaohe.engine.android.tilestage.GlTileStage
import com.wanbaohe.engine.android.tilestage.GlTileStageConfig
import com.wanbaohe.engine.android.tilestage.GlTileStagePalette
import com.wanbaohe.engine.android.tilestage.TileStageCameraProjection
import com.wanbaohe.engine.android.tilestage.TileStageViewMode
import com.wanbaohe.engine.android.tilestage.bakeTextGlyphAtlas
import com.wanbaohe.sudoku.R
import com.wanbaohe.sudoku.component.SudokuComponent
import com.wanbaohe.sudoku.component.SudokuFeedbackEvent
import com.wanbaohe.sudoku.component.SudokuUiState
import com.wanbaohe.sudoku.data.SudokuTimerMode
import com.wanbaohe.sudoku.logic.SudokuEngine
import kotlin.math.roundToInt

private const val SUDOKU_PALACE_GAP_UV = 0.016f
private const val SUDOKU_PALACE_SPAN_UV = (1f - 2f * SUDOKU_PALACE_GAP_UV) / 3f
private const val SUDOKU_CELL_SPAN_UV = SUDOKU_PALACE_SPAN_UV / 3f
private val SUDOKU_GLYPHS = (1..9).map { it.toString() }

private fun sudokuCellCenterUv(slotIndex: Int): Float {
    val clamped = slotIndex.coerceIn(0, 8)
    val palace = clamped / 3
    val inPalace = clamped % 3
    return palace * (SUDOKU_PALACE_SPAN_UV + SUDOKU_PALACE_GAP_UV) + (inPalace + 0.5f) * SUDOKU_CELL_SPAN_UV
}

private fun sudokuUvToSlot(coord: Float): Int {
    val step = SUDOKU_PALACE_SPAN_UV + SUDOKU_PALACE_GAP_UV
    val palace = ((coord + SUDOKU_PALACE_GAP_UV * 0.5f) / step).toInt().coerceIn(0, 2)
    val inPalace = ((coord - palace * step) / SUDOKU_CELL_SPAN_UV).toInt().coerceIn(0, 2)
    return palace * 3 + inPalace
}

private val GOLDEN_CAUSTIC = Color(0xFFFFD54F)

/**
 * 对局页: 透明顶栏 + GameAdaptiveStage(手机竖屏三段式 / Pad 横屏左盘右工作室台)。
 */
@Composable
fun SudokuGameContent(
    component: SudokuComponent,
    bottomInset: Dp = 0.dp
) {
    val state by component.uiState.collectAsState()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    BaseScreen(
        modifier = Modifier.padding(bottom = bottomInset),
        title = stringResource(R.string.sudoku_title),
        onGoBack = component::onTabBack,
        colors = transparentGameTopBarColors(),
        actions = {
            GlassIconButton(
                onClick = component::onHint,
                enabled = state.settings.hintEnabled
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineAutoFix,
                    contentDescription = stringResource(R.string.sudoku_hint)
                )
            }
            GlassIconButton(
                onClick = component::onUndo,
                enabled = state.undoDepth > 0
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineUndo,
                    contentDescription = stringResource(R.string.sudoku_undo)
                )
            }
            GameOverflowMenu(component = component)
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideLandscape = maxWidth >= 560.dp && maxWidth > maxHeight

            GameAdaptiveStage(
                modifier = Modifier
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { event -> handleSudokuKey(event, component) }
                    .focusable(),
                header = {
                    if (isWideLandscape) {
                        StudioDeckWidth {
                            InfoRow(state = state, onTimeCardClick = component::onTimeCardClick)
                        }
                    } else {
                        InfoRow(state = state, onTimeCardClick = component::onTimeCardClick)
                    }
                },
                companionContent = {
                    if (isWideLandscape) {
                        StudioDeckWidth(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StudioToolBar(state = state, component = component)
                                Text(
                                    text = "1–9  ·  N  ·  ⌫  ·  ↑ ↓ ← →  ·  Z  ·  H",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                },
                controls = {
                    if (isWideLandscape) {
                        StudioDeckWidth {
                            PadStudioDeck(state = state, component = component)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioToolBar(state = state, component = component)
                            PhoneNumberPad(state = state, component = component)
                        }
                    }
                },
                board = {
                    SudokuBoard(
                        state = state,
                        onCellClick = component::onCellSelected,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            )
        }
    }
}

@Composable
private fun StudioDeckWidth(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth()) {
            content()
        }
    }
}

private fun handleSudokuKey(
    event: androidx.compose.ui.input.key.KeyEvent,
    component: SudokuComponent
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return when (event.key) {
        Key.DirectionUp -> {
            component.onMoveSelection(-1, 0)
            true
        }
        Key.DirectionDown -> {
            component.onMoveSelection(1, 0)
            true
        }
        Key.DirectionLeft -> {
            component.onMoveSelection(0, -1)
            true
        }
        Key.DirectionRight -> {
            component.onMoveSelection(0, 1)
            true
        }
        Key.Backspace, Key.Delete -> {
            component.onErase()
            true
        }
        Key.N -> {
            component.toggleNotesMode()
            true
        }
        Key.Z -> {
            component.onUndo()
            true
        }
        Key.H -> {
            component.onHint()
            true
        }
        Key.V -> {
            component.cycleViewMode()
            true
        }
        Key.One, Key.NumPad1 -> digitKey(1, component)
        Key.Two, Key.NumPad2 -> digitKey(2, component)
        Key.Three, Key.NumPad3 -> digitKey(3, component)
        Key.Four, Key.NumPad4 -> digitKey(4, component)
        Key.Five, Key.NumPad5 -> digitKey(5, component)
        Key.Six, Key.NumPad6 -> digitKey(6, component)
        Key.Seven, Key.NumPad7 -> digitKey(7, component)
        Key.Eight, Key.NumPad8 -> digitKey(8, component)
        Key.Nine, Key.NumPad9 -> digitKey(9, component)
        else -> false
    }
}

private fun digitKey(digit: Int, component: SudokuComponent): Boolean {
    component.onDigitInput(digit)
    return true
}

@Composable
private fun GameOverflowMenu(component: SudokuComponent) {
    var showMenu by remember { mutableStateOf(false) }
    Box {
        GlassIconButton(onClick = { showMenu = true }) {
            Icon(
                imageVector = Icons.Outlined.LineMore,
                contentDescription = stringResource(R.string.sudoku_more)
            )
        }
        EnhancedDropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.sudoku_menu_restart)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.LineRestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = {
                    showMenu = false
                    component.onRestart()
                }
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.sudoku_menu_change_difficulty)) },
                onClick = {
                    showMenu = false
                    component.onChangeDifficulty()
                }
            )
        }
    }
}

// ─── 2D / 2.5D / 3D 光学棋盘 ────────────────────────────────────────────────

@Composable
private fun SudokuBoard(
    state: SudokuUiState,
    onCellClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    // Always render the 3D crystal acrylic stage (matching Decision Wheel & Board Games' default crystal glass style)
    val isGlassEnabled = true
    val isDarkTheme = colorScheme.surface.luminance() < 0.5f
    val viewMode = state.settings.viewMode
    val tiltRad by animateFloatAsState(
        targetValue = viewMode.tiltRad,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "sudokuTilt"
    )
    val currentTilt by rememberUpdatedState(tiltRad)
    val currentOnCellClick by rememberUpdatedState(onCellClick)

    val digitAtlas = remember {
        bakeTextGlyphAtlas(
            glyphs = SUDOKU_GLYPHS,
            cols = 3,
            rows = 3,
            atlasSizePx = 512
        )
    }

    val stageConfig = remember(tiltRad) {
        GlTileStageConfig(
            cols = 9,
            rows = 9,
            boardAspect = 1f,
            tiltRad = tiltRad,
            yawRad = 0f,
            trayPadding = 0.020f,
            trayCornerRadius = 0.065f,
            trayStyle = 1
        )
    }

    val stagePalette = remember(colorScheme, isGlassEnabled, isDarkTheme) {
        val trayGlass = lerp(
            colorScheme.surfaceContainerLow,
            colorScheme.primaryContainer,
            if (isDarkTheme) 0.54f else 0.68f
        )
        GlTileStagePalette(
            trayColor = trayGlass,
            trayBorderColor = if (isDarkTheme) colorScheme.primaryContainer else colorScheme.primary,
            slotColor = colorScheme.secondaryContainer.copy(alpha = if (isDarkTheme) 0.44f else 0.48f),
            gridLineColor = Color.Transparent,
            accentColor = colorScheme.primary,
            isDarkTheme = isDarkTheme,
            isGlassTheme = isGlassEnabled
        )
    }

    val tiles = remember(
        state.entries,
        state.puzzle,
        state.solution,
        state.selectedIndex,
        state.settings.autoCheck,
        colorScheme,
        isGlassEnabled,
        isDarkTheme
    ) {
        buildBoardTiles(state, colorScheme, isGlassEnabled, isDarkTheme)
    }

    var ripple by remember { mutableStateOf<GlTileRippleEvent?>(null) }
    var burst by remember { mutableStateOf<GlTileParticleBurst?>(null) }

    LaunchedEffect(state.lastEvent?.seq) {
        when (val event = state.lastEvent) {
            is SudokuFeedbackEvent.Error -> {
                ripple = GlTileRippleEvent(
                    seq = event.seq,
                    u = sudokuCellCenterUv(event.cellIndex % 9),
                    v = sudokuCellCenterUv(event.cellIndex / 9),
                    maxRadius = 0.34f,
                    color = colorScheme.error.copy(alpha = 0.92f)
                )
            }
            is SudokuFeedbackEvent.UnitComplete -> {
                val cells = event.cells.ifEmpty { listOf(event.cellIndex) }
                val u = cells.map { sudokuCellCenterUv(it % 9) }.average().toFloat()
                val v = cells.map { sudokuCellCenterUv(it / 9) }.average().toFloat()
                ripple = GlTileRippleEvent(
                    seq = event.seq,
                    u = u,
                    v = v,
                    maxRadius = 0.95f,
                    color = GOLDEN_CAUSTIC.copy(alpha = 0.96f)
                )
                burst = GlTileParticleBurst(
                    seq = event.seq,
                    u = u,
                    v = v,
                    elevation = 0.06f,
                    speed = 1.35f,
                    size = 12f,
                    count = 26,
                    color = GOLDEN_CAUSTIC
                )
            }
            is SudokuFeedbackEvent.Hint -> {
                ripple = GlTileRippleEvent(
                    seq = event.seq,
                    u = sudokuCellCenterUv(event.cellIndex % 9),
                    v = sudokuCellCenterUv(event.cellIndex / 9),
                    maxRadius = 0.26f,
                    color = colorScheme.primary.copy(alpha = 0.75f)
                )
            }
            is SudokuFeedbackEvent.Win -> {
                ripple = GlTileRippleEvent(
                    seq = event.seq,
                    u = 0.5f,
                    v = 0.5f,
                    maxRadius = 1.4f,
                    color = GOLDEN_CAUSTIC
                )
            }
            else -> Unit
        }
    }

    SoundEffectOnInteraction(enabled = false) {
        BoxWithConstraints(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val boardSide = minOf(maxWidth, maxHeight)
            val density = LocalDensity.current
            val squareSidePx = with(density) { boardSide.toPx() }

            Box(
                modifier = Modifier
                    .size(boardSide)
                    .align(Alignment.Center)
                    .pointerInput(Unit) {
                        detectTapGestures { pos ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            if (w <= 1f || h <= 1f) return@detectTapGestures
                            val uv = TileStageCameraProjection.screenToBoardUv(
                                nx = pos.x / w,
                                ny = pos.y / h,
                                viewportAspect = w / h,
                                boardAspect = 1f,
                                tiltRad = currentTilt,
                                yawRad = 0f
                            ) ?: return@detectTapGestures
                            if (uv.x !in -0.02f..1.02f || uv.y !in -0.02f..1.02f) return@detectTapGestures
                            val col = sudokuUvToSlot(uv.x.coerceIn(0f, 0.9999f))
                            val row = sudokuUvToSlot(uv.y.coerceIn(0f, 0.9999f))
                            currentOnCellClick(row * 9 + col)
                        }
                    }
            ) {
                GlTileStage(
                    config = stageConfig,
                    palette = stagePalette,
                    tiles = tiles,
                    atlas = digitAtlas,
                    modifier = Modifier.fillMaxSize(),
                    rippleEvent = ripple,
                    particleBurst = burst
                )

                // Candidate notes projected per-cell so they track accurately across 2D / 2.5D / 3D
                val entries = state.entries
                val notes = state.notes
                if (entries.size == SudokuEngine.BOARD_CELLS && notes.any { it != 0 }) {
                    val focusDigit = state.selectedIndex?.let { entries.getOrNull(it) }
                        ?.takeIf { it != 0 }
                        ?: state.lockedDigit
                    val halfCell = SUDOKU_CELL_SPAN_UV * 0.46f
                    for (index in 0 until SudokuEngine.BOARD_CELLS) {
                        if (entries[index] != 0) continue
                        val mask = notes.getOrElse(index) { 0 }
                        if (mask == 0) continue
                        val u = sudokuCellCenterUv(index % 9)
                        val v = sudokuCellCenterUv(index / 9)
                        val tl = TileStageCameraProjection.boardUvToScreen(
                            u = u - halfCell,
                            v = v - halfCell,
                            viewportAspect = 1f,
                            boardAspect = 1f,
                            tiltRad = tiltRad,
                            yawRad = 0f
                        )
                        val br = TileStageCameraProjection.boardUvToScreen(
                            u = u + halfCell,
                            v = v + halfCell,
                            viewportAspect = 1f,
                            boardAspect = 1f,
                            tiltRad = tiltRad,
                            yawRad = 0f
                        )
                        val cellW = ((br.x - tl.x) * squareSidePx).coerceAtLeast(1f)
                        val cellH = ((br.y - tl.y) * squareSidePx).coerceAtLeast(1f)
                        val noteFontSize = with(density) { (minOf(cellW, cellH) * 0.255f).toSp() }

                        Column(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (tl.x * squareSidePx).roundToInt(),
                                        (tl.y * squareSidePx).roundToInt()
                                    )
                                }
                                .size(
                                    width = with(density) { cellW.toDp() },
                                    height = with(density) { cellH.toDp() }
                                )
                                .padding(1.dp),
                            verticalArrangement = Arrangement.SpaceEvenly
                        ) {
                            for (noteRow in 0 until 3) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    for (noteCol in 0 until 3) {
                                        val digit = noteRow * 3 + noteCol + 1
                                        val noted = mask and (1 shl (digit - 1)) != 0
                                        Text(
                                            text = if (noted) digit.toString() else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = noteFontSize,
                                            lineHeight = noteFontSize * 1.05f,
                                            fontWeight = if (digit == focusDigit) FontWeight.Bold else FontWeight.Medium,
                                            color = if (digit == focusDigit) {
                                                colorScheme.primary
                                            } else {
                                                colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
                                            },
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.weight(1f)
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

private fun buildBoardTiles(
    state: SudokuUiState,
    colorScheme: androidx.compose.material3.ColorScheme,
    isGlassEnabled: Boolean,
    isDarkTheme: Boolean
): List<GlTileSpec> {
    val puzzle = state.puzzle
    val entries = state.entries
    if (puzzle.size != SudokuEngine.BOARD_CELLS || entries.size != SudokuEngine.BOARD_CELLS) {
        return emptyList()
    }
    val selected = state.selectedIndex
    val selectedEntry = selected?.let { entries.getOrNull(it) } ?: 0
    val tileSizeUv = SUDOKU_CELL_SPAN_UV * 0.90f
    // Height smoothly extrudes via depthFactor in kTileVert across 2D -> 2.5D -> 3D
    val elevScale = 1.32f
    val containerCycle = arrayOf(
        colorScheme.primaryContainer,
        colorScheme.secondaryContainer,
        colorScheme.tertiaryContainer
    )
    val accentCycle = arrayOf(
        colorScheme.primary,
        colorScheme.secondary,
        colorScheme.tertiary
    )

    return List(SudokuEngine.BOARD_CELLS) { index ->
        val row = index / 9
        val col = index % 9
        val palaceTone = (row / 3 + col / 3) % 3
        val palaceBase = containerCycle[palaceTone]
        val palaceAccent = accentCycle[palaceTone]
        val given = puzzle[index] != 0
        val entry = entries[index]
        val isSelected = selected == index
        val isError = state.settings.autoCheck && !given && entry != 0 &&
            state.solution.getOrNull(index)?.let { it != entry } == true
        val sameNumber = !isSelected && entry != 0 && selectedEntry != 0 && entry == selectedEntry
        val related = selected != null && isRelated(index, selected)

        val fill: Color
        val accent: Color
        val elevation: Float
        val glow: Float
        val specular: Float
        when {
            isSelected -> {
                fill = lerp(colorScheme.primaryContainer, colorScheme.primary, if (isDarkTheme) 0.24f else 0.20f)
                    .copy(alpha = if (isGlassEnabled) (if (isDarkTheme) 0.44f else 0.46f) else 0.98f)
                accent = colorScheme.primary
                elevation = 0.046f * elevScale
                glow = 0.30f
                specular = 0.78f
            }
            isError -> {
                fill = lerp(colorScheme.errorContainer, colorScheme.error, 0.18f)
                    .copy(alpha = if (isGlassEnabled) 0.45f else 0.96f)
                accent = colorScheme.error
                elevation = 0.040f * elevScale
                glow = 0.38f
                specular = 0.68f
            }
            sameNumber -> {
                fill = lerp(colorScheme.secondaryContainer, colorScheme.secondary, 0.18f)
                    .copy(alpha = if (isGlassEnabled) (if (isDarkTheme) 0.40f else 0.43f) else 0.92f)
                accent = colorScheme.secondary
                elevation = 0.034f * elevScale
                glow = 0.18f
                specular = 0.70f
            }
            related -> {
                fill = colorScheme.primaryContainer.copy(alpha = if (isGlassEnabled) (if (isDarkTheme) 0.32f else 0.36f) else 0.68f)
                accent = colorScheme.primary
                elevation = 0.022f * elevScale
                glow = 0.06f
                specular = 0.56f
            }
            given -> {
                fill = palaceBase.copy(
                    alpha = if (isGlassEnabled) (if (isDarkTheme) 0.35f else 0.39f) else 0.90f
                )
                accent = palaceAccent
                elevation = 0.026f * elevScale
                glow = 0f
                specular = 0.54f
            }
            else -> {
                fill = palaceBase.copy(
                    alpha = if (isGlassEnabled) (if (isDarkTheme) 0.14f else 0.18f) else 0.68f
                )
                accent = palaceAccent
                elevation = 0.0055f
                glow = 0f
                specular = 0.26f
            }
        }

        val glyphTint = when {
            isError -> colorScheme.error.copy(alpha = 0.98f)
            given -> colorScheme.onSurface.copy(alpha = 0.98f)
            else -> colorScheme.primary.copy(alpha = 0.98f)
        }

        val u = sudokuCellCenterUv(col)
        val v = sudokuCellCenterUv(row)
        GlTileSpec(
            fromU = u,
            fromV = v,
            toU = u,
            toV = v,
            sizeU = tileSizeUv,
            sizeV = tileSizeUv,
            fromElevation = elevation,
            toElevation = elevation,
            fromScale = 1f,
            toScale = 1f,
            cornerRadius = 0.15f,
            glow = glow,
            specular = specular,
            glyphIndex = if (entry in 1..9) entry - 1 else -1,
            alpha = 1f,
            fillColor = fill,
            accentColor = accent,
            glyphTint = glyphTint
        )
    }
}

/** 同行 / 同列 / 同宫。 */
private fun isRelated(index: Int, other: Int): Boolean {
    if (index == other) return false
    val row = index / 9
    val col = index % 9
    val otherRow = other / 9
    val otherCol = other % 9
    return row == otherRow || col == otherCol ||
        (row / 3 == otherRow / 3 && col / 3 == otherCol / 3)
}

// ─── 信息行 ────────────────────────────────────────────────────────────────

@Composable
private fun InfoRow(
    state: SudokuUiState,
    onTimeCardClick: () -> Unit
) {
    val filledCount = state.entries.count { it != 0 }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)
    ) {
        InfoCard(
            modifier = Modifier.weight(1f),
            palette = sudokuPalette(SudokuTint.PRIMARY),
            icon = Icons.Outlined.LineBarChart,
            label = stringResource(R.string.sudoku_stat_difficulty),
            value = difficultyLabel(state.difficulty)
        )
        InfoCard(
            modifier = Modifier.weight(1f),
            palette = sudokuPalette(SudokuTint.SECONDARY),
            icon = Icons.Outlined.LineGrid4x4,
            label = stringResource(R.string.sudoku_stat_filled),
            value = stringResource(R.string.sudoku_stat_filled_value, filledCount)
        )
        if (state.settings.timerMode != SudokuTimerMode.OFF) {
            val manual = state.settings.timerMode == SudokuTimerMode.MANUAL
            val timePalette = sudokuPalette(SudokuTint.TERTIARY)
            InfoCard(
                modifier = Modifier.weight(1f),
                palette = timePalette,
                icon = Icons.Outlined.LineTimer,
                label = stringResource(R.string.sudoku_stat_time),
                value = formatSudokuTime(state.elapsedSeconds),
                onClick = if (manual) onTimeCardClick else null,
                trailing = if (manual) {
                    {
                        Icon(
                            imageVector = if (state.timerRunning) {
                                Icons.Outlined.LinePause
                            } else {
                                Icons.Outlined.LinePlay
                            },
                            contentDescription = stringResource(
                                if (state.timerRunning) {
                                    R.string.sudoku_timer_pause
                                } else {
                                    R.string.sudoku_timer_start
                                }
                            ),
                            tint = timePalette.ink,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                } else null
            )
        }
    }
}

@Composable
private fun InfoCard(
    icon: ImageVector,
    label: String,
    value: String,
    palette: SudokuPalette,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val shape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    Row(
        modifier = modifier
            .glassBackground(style = GlassStyle.Thick, color = palette.tint, shape = shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .glassBackground(
                    style = GlassStyle.Thick,
                    color = palette.icon,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.tint,
                modifier = Modifier.size(13.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.ink.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
}

// ─── 工具栏与数字键盘 ──────────────────────────────────────────────────────

@Composable
private fun StudioToolBar(
    state: SudokuUiState,
    component: SudokuComponent
) {
    val eraseEnabled = state.selectedIndex?.let { index ->
        state.puzzle.getOrNull(index) == 0 &&
            (state.entries.getOrNull(index) != 0 || state.notes.getOrElse(index) { 0 } != 0)
    } == true

    SoundEffectOnInteraction(enabled = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ToolButton(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.LineSingleEdit,
            label = stringResource(R.string.sudoku_notes),
            enabled = true,
            active = state.notesMode,
            activeContentDescription = stringResource(R.string.sudoku_notes_on),
            inactiveContentDescription = stringResource(R.string.sudoku_notes_off),
            onClick = component::toggleNotesMode
        )
        ToolButton(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.LineBackspace,
            label = stringResource(R.string.sudoku_erase),
            enabled = eraseEnabled,
            active = false,
            onClick = component::onErase
        )
        ToolButton(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.LineUndo,
            label = stringResource(R.string.sudoku_undo),
            enabled = state.undoDepth > 0,
            active = false,
            onClick = component::onUndo
        )
        ToolButton(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.LineAutoFix,
            label = stringResource(R.string.sudoku_hint),
            enabled = state.settings.hintEnabled,
            active = false,
            onClick = component::onHint
        )
        ToolButton(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.LineMarkupLayers,
            label = state.settings.viewMode.label,
            enabled = true,
            active = state.settings.viewMode != TileStageViewMode.Mode2D,
            onClick = component::cycleViewMode
        )
    }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeContentDescription: String? = null,
    inactiveContentDescription: String? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val tint = if (active) colorScheme.primaryContainer else colorScheme.surfaceContainer
    val ink = if (active) {
        tintedGlassContentColor(tint)
    } else {
        colorScheme.onSurfaceVariant
    }
    val description = if (active) activeContentDescription else inactiveContentDescription

    Box(
        modifier = modifier
            .height(50.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .glassBackground(
                style = if (active) GlassStyle.Thick else GlassStyle.Regular,
                color = tint,
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
            )
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PhoneNumberPad(
    state: SudokuUiState,
    component: SudokuComponent
) {
    val digitCounts = remember(state.entries) {
        IntArray(10) { digit -> state.entries.count { it == digit } }
    }
    SoundEffectOnInteraction(enabled = false) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (digit in 1..9) {
                NumberKey(
                    modifier = Modifier.weight(1f),
                    digit = digit,
                    remaining = (9 - digitCounts[digit]).coerceAtLeast(0),
                    compact = true,
                    locked = state.lockedDigit == digit,
                    onClick = { component.onDigitInput(digit) },
                    onLongClick = { component.toggleDigitLock(digit) }
                )
            }
        }
    }
}

@Composable
private fun PadStudioDeck(
    state: SudokuUiState,
    component: SudokuComponent
) {
    val digitCounts = remember(state.entries) {
        IntArray(10) { digit -> state.entries.count { it == digit } }
    }
    SoundEffectOnInteraction(enabled = false) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = ThemeCorners(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (row in 0 until 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (col in 0 until 3) {
                            val digit = row * 3 + col + 1
                            NumberKey(
                                modifier = Modifier.weight(1f),
                                digit = digit,
                                remaining = (9 - digitCounts[digit]).coerceAtLeast(0),
                                compact = false,
                                locked = state.lockedDigit == digit,
                                onClick = { component.onDigitInput(digit) },
                                onLongClick = { component.toggleDigitLock(digit) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberKey(
    digit: Int,
    remaining: Int,
    compact: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val remainingLabel = stringResource(R.string.sudoku_remaining_count, remaining)
    val tint = when {
        locked -> colorScheme.primaryContainer
        digit % 3 == 1 -> colorScheme.surfaceContainer
        digit % 3 == 2 -> colorScheme.surfaceContainerHigh
        else -> colorScheme.surfaceContainerHighest
    }
    val keyHeight = if (compact) 56.dp else 58.dp

    GlassSurface(
        modifier = modifier
            .height(keyHeight)
            .alpha(if (remaining == 0) 0.4f else 1f),
        shape = ThemeCorners(if (compact) OneBoxDesignSystem.mediumRadius else 16.dp),
        color = tint,
        style = if (locked) GlassStyle.Thick else GlassStyle.Thin
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .semantics(mergeDescendants = true) { contentDescription = remainingLabel }
        ) {
            if (compact) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = digit.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (locked) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = remaining.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    text = digit.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (locked) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                    modifier = Modifier.align(Alignment.Center)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .glassBackground(
                            style = GlassStyle.Thick,
                            color = if (remaining == 0) {
                                colorScheme.surfaceContainerHighest
                            } else {
                                colorScheme.primaryContainer
                            },
                            shape = ThemeCorners(OneBoxDesignSystem.pillRadius)
                        )
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = remaining.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** MM:SS 格式化, 超过 99 分钟也不截断(分钟位自然变长)。 */
internal fun formatSudokuTime(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}
