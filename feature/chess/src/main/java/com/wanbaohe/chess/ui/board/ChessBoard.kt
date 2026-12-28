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

package com.wanbaohe.chess.ui.board

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.model.BoardPalette
import com.wanbaohe.boardgame.model.rememberBoardPalette
import com.wanbaohe.boardgame.model.rememberBoardVisualConfig
import com.wanbaohe.boardgame.ui.BoardCameraProjection
import com.wanbaohe.boardgame.ui.BoardDrag
import com.wanbaohe.core.ui.widget.glass.FrostedGlassPanel
import com.wanbaohe.boardgame.ui.BoardShape
import com.wanbaohe.boardgame.ui.GlBoardGameStage
import com.wanbaohe.boardgame.ui.GlGlideEvent
import com.wanbaohe.boardgame.ui.GlImpactEvent
import com.wanbaohe.boardgame.ui.GlPieceSpec
import com.wanbaohe.boardgame.ui.bakeChessStauntonAtlas
import com.wanbaohe.boardgame.ui.drawBoardFocus
import com.wanbaohe.boardgame.ui.drawMoveHalo
import com.wanbaohe.boardgame.ui.drawPulsingDot
import com.wanbaohe.boardgame.ui.rememberAnimatedBoardDepth
import com.wanbaohe.boardgame.ui.rememberAnimatedBoardTilt
import com.wanbaohe.boardgame.ui.rememberBoardCueMotion
import com.wanbaohe.chess.domain.GameArbiter
import com.wanbaohe.chess.domain.model.BoardPoint
import com.wanbaohe.chess.domain.model.BoardState
import com.wanbaohe.chess.domain.model.Piece
import com.wanbaohe.chess.domain.model.PieceType
import com.wanbaohe.chess.domain.model.Side
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlin.math.floor
import kotlin.math.sin

// 保留用于纯文本导出/无障碍回退
internal fun Piece.glyph(): String = when (type) {
    PieceType.KING -> if (side == Side.WHITE) "♔\uFE0E" else "♚\uFE0E"
    PieceType.QUEEN -> if (side == Side.WHITE) "♕\uFE0E" else "♛\uFE0E"
    PieceType.ROOK -> if (side == Side.WHITE) "♖\uFE0E" else "♜\uFE0E"
    PieceType.BISHOP -> if (side == Side.WHITE) "♗\uFE0E" else "♝\uFE0E"
    PieceType.KNIGHT -> if (side == Side.WHITE) "♘\uFE0E" else "♞\uFE0E"
    PieceType.PAWN -> if (side == Side.WHITE) "♙\uFE0E" else "♟\uFE0E"
}

/**
 * 国际象棋棋盘（单 Canvas 高性能渲染 + 精雕 Staunton 矢量棋子 + 温润胡桃/枫木边框 + 滑行落子动效）。
 * 彻底淘汰系统 Unicode 字形与 64 嵌套 Box 节点。
 */
@Composable
fun ChessBoard(
    boardState: BoardState,
    selectedPoint: BoardPoint?,
    candidateTargets: Set<BoardPoint>,
    onCellTap: (file: Int, rank: Int) -> Unit,
    modifier: Modifier = Modifier,
    bottomSide: Side = Side.WHITE,
    checkNotice: String = "",
    lastMove: Pair<BoardPoint, BoardPoint>? = null,
    onPieceDrop: ((BoardPoint, BoardPoint) -> Unit)? = null,
    forExport: Boolean = false,
    dragTargets: ((BoardPoint) -> Set<BoardPoint>)? = null,
) {
    val visualConfig = rememberBoardVisualConfig(BoardGameKind.CHESS)
    val palette = rememberBoardPalette(BoardGameKind.CHESS, visualConfig.theme, forExport = forExport)
    val onTapLatest by rememberUpdatedState(onCellTap)
    val onDropLatest by rememberUpdatedState(onPieceDrop)
    val dragTargetsLatest by rememberUpdatedState(dragTargets)

    val moveAnim = remember { Animatable(1f) }
    LaunchedEffect(lastMove) {
        if (!forExport && lastMove != null) {
            moveAnim.snapTo(0f)
            moveAnim.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        } else {
            moveAnim.snapTo(1f)
        }
    }

    val coordPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }

    SoundEffectOnInteraction(enabled = false) {
        if (!forExport) {
            GlChessBoard(
                boardState = boardState,
                selectedPoint = selectedPoint,
                candidateTargets = candidateTargets,
                onCellTap = onTapLatest,
                modifier = modifier,
                bottomSide = bottomSide,
                checkNotice = checkNotice,
                lastMove = lastMove,
                onPieceDrop = onDropLatest,
                dragTargets = dragTargetsLatest,
                palette = palette,
                visualConfig = visualConfig,
            )
            return@SoundEffectOnInteraction
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(
                modifier = modifier,
                contentAlignment = Alignment.Center,
            ) {
                val boardSize = minOf(maxWidth, maxHeight).coerceAtLeast(1.dp)
                val density = LocalDensity.current
                BoxWithConstraints(Modifier.size(boardSize)) {
                    val framePx = with(density) { (if (forExport) 4.dp else 5.dp).toPx() }
                    val boardPx = constraints.maxWidth.toFloat()
                    val innerPx = (boardPx - framePx * 2f).coerceAtLeast(1f)
                    val cellPx = innerPx / BoardPoint.FILE_COUNT

                    val inCheckPoint = remember(boardState) {
                        if (GameArbiter.isInCheck(boardState, boardState.sideToMove)) {
                            GameArbiter.findKing(boardState, boardState.sideToMove)
                        } else null
                    }
                    var drag by remember(boardState, bottomSide) { mutableStateOf<BoardDrag<BoardPoint>?>(null) }
                    var dragPos by remember(boardState, bottomSide) { mutableStateOf<Offset?>(null) }

                    fun pointAt(offset: Offset): BoardPoint? {
                        val f = floor((offset.x - framePx) / cellPx).toInt()
                        val r = floor((offset.y - framePx) / cellPx).toInt()
                        if (f !in 0..7 || r !in 0..7) return null
                        return displayPointToBoardPoint(f, r, bottomSide)
                    }

                    val activePoint = drag?.from ?: selectedPoint
                    val targets = drag?.targets ?: candidateTargets
                    val motion = rememberBoardCueMotion(lastMove, activePoint)

                    val inputModifier = if (forExport) Modifier else Modifier
                        .pointerInput(boardState, bottomSide, cellPx, framePx) {
                            detectTapGestures { offset ->
                                pointAt(offset)?.let { onTapLatest(it.file, it.rank) }
                            }
                        }
                        .pointerInput(boardState, bottomSide, cellPx, framePx, onPieceDrop != null) {
                            if (onPieceDrop == null) return@pointerInput
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val from = pointAt(offset)?.takeIf { boardState.pieceAt(it) != null }
                                    drag = from?.let { BoardDrag.start(it, dragTargetsLatest) }
                                    dragPos = offset.takeIf { drag != null }
                                },
                                onDrag = { change, amount ->
                                    if (drag != null) {
                                        change.consume()
                                        dragPos = dragPos?.plus(amount)
                                    }
                                },
                                onDragEnd = {
                                    val from = drag?.from
                                    val to = dragPos?.let(::pointAt)
                                    drag = null
                                    dragPos = null
                                    if (from != null && to != null && from != to) {
                                        onDropLatest?.invoke(from, to)
                                    }
                                },
                                onDragCancel = {
                                    drag = null
                                    dragPos = null
                                },
                            )
                        }

                    val containerModifier = if (palette.isTranslucentGlass && !forExport) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxSize()
                            .then(
                                if (forExport) Modifier
                                else Modifier.shadow(10.dp, BoardShape, ambientColor = Color.Black.copy(alpha = 0.28f), spotColor = Color.Black.copy(alpha = 0.30f)),
                            )
                            .clip(BoardShape)
                            .background(palette.frameOuter)
                    }

                    val boardBody: @Composable () -> Unit = {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Canvas(modifier = Modifier.fillMaxSize().then(inputModifier)) {
                                // 外木框与内倒角（玻璃态仅保留克制内细框，让后景光晕连贯穿透整张盘面）
                                if (!palette.isTranslucentGlass || forExport) {
                                    drawRoundRect(
                                        color = palette.frameOuter,
                                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                    )
                                    drawRoundRect(
                                        color = palette.frameInnerBevel.copy(alpha = 0.55f),
                                        topLeft = Offset(framePx - 1f, framePx - 1f),
                                        size = Size(innerPx + 2f, innerPx + 2f),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                        style = Stroke(width = 1.2.dp.toPx()),
                                    )
                                } else {
                                    drawRoundRect(
                                        color = palette.gridLine.copy(alpha = 0.24f),
                                        topLeft = Offset(framePx - 0.5f, framePx - 0.5f),
                                        size = Size(innerPx + 1f, innerPx + 1f),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                        style = Stroke(width = 0.9.dp.toPx()),
                                    )
                                }

                                // 8×8 棋格 + 微木纹 + 格内角标坐标
                                coordPaint.textSize = (cellPx * 0.22f).coerceIn(8.5f * density.density, 12.5f * density.density)
                                val fm = coordPaint.fontMetrics
                                for (rank in 0 until BoardPoint.RANK_COUNT) {
                                    for (file in 0 until BoardPoint.FILE_COUNT) {
                                        val point = displayPointToBoardPoint(file, rank, bottomSide)
                                        val x = framePx + file * cellPx
                                        val y = framePx + rank * cellPx
                                        val isDarkSquare = (point.file + point.rank) % 2 == 0
                                        val baseSquare = if (isDarkSquare) palette.surfaceSecondary else palette.surfacePrimary

                                        drawRect(
                                            color = baseSquare,
                                            topLeft = Offset(x, y),
                                            size = Size(cellPx + 0.5f, cellPx + 0.5f),
                                        )

                                        // 细腻横向木纹条（仅木质主题）
                                        if (palette.woodGrainStrength > 0.05f && !forExport) {
                                            val grainA = (0.5f + 0.5f * sin((file * 3.1f + rank * 1.7f))) * palette.woodGrainStrength * 0.14f
                                            drawRect(
                                                color = Color.Black.copy(alpha = grainA),
                                                topLeft = Offset(x, y + cellPx * 0.24f),
                                                size = Size(cellPx, cellPx * 0.14f),
                                            )
                                            drawRect(
                                                color = Color.White.copy(alpha = grainA * 0.45f),
                                                topLeft = Offset(x, y + cellPx * 0.64f),
                                                size = Size(cellPx, cellPx * 0.11f),
                                            )
                                        }

                                        // 上一步 / 选中 / 将军温润着色
                                        if (point == lastMove?.first || point == lastMove?.second) {
                                            drawRect(
                                                color = palette.lastMoveAccent.copy(alpha = if (point == lastMove.second) 0.34f else 0.18f),
                                                topLeft = Offset(x, y),
                                                size = Size(cellPx, cellPx),
                                            )
                                        }
                                        if (point == activePoint) {
                                            drawRect(
                                                color = palette.selectionAccent.copy(alpha = 0.32f),
                                                topLeft = Offset(x, y),
                                                size = Size(cellPx, cellPx),
                                            )
                                        }
                                        if (point == inCheckPoint) {
                                            val pulse = if (forExport) 0.5f else motion.glow.coerceIn(0f, 1f)
                                            drawRect(
                                                color = palette.checkAccent.copy(alpha = 0.34f + 0.22f * pulse),
                                                topLeft = Offset(x, y),
                                                size = Size(cellPx, cellPx),
                                            )
                                        }

                                        // 格内极简角标（左列 1-8，底行 a-h；玻璃态用高对比墨色，实体态取反格色）
                                        val labelColor = if (palette.isTranslucentGlass && !forExport) {
                                            palette.coordInk
                                        } else if (isDarkSquare) {
                                            palette.surfacePrimary
                                        } else {
                                            palette.surfaceSecondary
                                        }
                                        coordPaint.color = labelColor.copy(alpha = 0.84f).toArgb()
                                        if (file == 0) {
                                            coordPaint.textAlign = Paint.Align.LEFT
                                            val rankText = "${point.rank + 1}"
                                            drawContext.canvas.nativeCanvas.drawText(
                                                rankText,
                                                x + cellPx * 0.08f,
                                                y + cellPx * 0.08f - fm.ascent,
                                                coordPaint,
                                            )
                                        }
                                        if (rank == 7) {
                                            coordPaint.textAlign = Paint.Align.RIGHT
                                            val fileText = "${'a' + point.file}"
                                            drawContext.canvas.nativeCanvas.drawText(
                                                fileText,
                                                x + cellPx * 0.92f,
                                                y + cellPx * 0.92f - fm.descent,
                                                coordPaint,
                                            )
                                        }
                                    }
                                }

                                // 候选落点与吃子提示
                                targets.forEach { point ->
                                    val df = if (bottomSide == Side.WHITE) point.file else 7 - point.file
                                    val dr = if (bottomSide == Side.WHITE) 7 - point.rank else point.rank
                                    val center = Offset(framePx + (df + 0.5f) * cellPx, framePx + (dr + 0.5f) * cellPx)
                                    if (boardState.pieceAt(point) == null) {
                                        drawPulsingDot(
                                            center = center,
                                            baseRadius = cellPx * 0.145f,
                                            color = palette.selectionAccent.copy(alpha = 0.72f),
                                            hint = if (forExport) 0.5f else motion.hint,
                                            edgeColor = Color.White.copy(alpha = 0.85f),
                                            edgeWidth = 1.2.dp.toPx(),
                                        )
                                    } else {
                                        drawBoardFocus(center, cellPx * 0.46f, palette.checkAccent, if (forExport) 1f else motion.turn, capture = true)
                                    }
                                }

                                // 选中焦环
                                activePoint?.let { sp ->
                                    val df = if (bottomSide == Side.WHITE) sp.file else 7 - sp.file
                                    val dr = if (bottomSide == Side.WHITE) 7 - sp.rank else sp.rank
                                    val center = Offset(framePx + (df + 0.5f) * cellPx, framePx + (dr + 0.5f) * cellPx)
                                    drawBoardFocus(center, cellPx * 0.47f, palette.selectionAccent, if (forExport) 1f else motion.turn)
                                }

                                // 渲染所有静止棋子（正在滑行的最后一手做抛物线插值）
                                val glideT = moveAnim.value
                                for (rank in 0 until BoardPoint.RANK_COUNT) {
                                    for (file in 0 until BoardPoint.FILE_COUNT) {
                                        val point = displayPointToBoardPoint(file, rank, bottomSide)
                                        if (point == drag?.from) continue
                                        val piece = boardState.pieceAt(point) ?: continue
                                        val destTL = Offset(framePx + file * cellPx, framePx + rank * cellPx)

                                        val drawTL = if (!forExport && glideT < 0.999f && lastMove != null && point == lastMove.second) {
                                            val sf = if (bottomSide == Side.WHITE) lastMove.first.file else 7 - lastMove.first.file
                                            val sr = if (bottomSide == Side.WHITE) 7 - lastMove.first.rank else lastMove.first.rank
                                            val startTL = Offset(framePx + sf * cellPx, framePx + sr * cellPx)
                                            val arcLift = 4f * glideT * (1f - glideT) * cellPx * 0.24f
                                            Offset(
                                                x = startTL.x + (destTL.x - startTL.x) * glideT,
                                                y = startTL.y + (destTL.y - startTL.y) * glideT - arcLift,
                                            )
                                        } else {
                                            destTL
                                        }
                                        val liftScale = if (!forExport && glideT < 0.999f && lastMove != null && point == lastMove.second) {
                                            1f + 0.08f * 4f * glideT * (1f - glideT)
                                        } else {
                                            1f
                                        }
                                        drawStauntonPiece(
                                            piece = piece,
                                            topLeft = drawTL,
                                            cellSize = cellPx,
                                            forExport = forExport,
                                            elevationScale = liftScale,
                                        )
                                    }
                                }

                                // 拖拽悬空棋子
                                val draggedFrom = drag?.from
                                val draggedPos = dragPos
                                if (draggedFrom != null && draggedPos != null) {
                                    boardState.pieceAt(draggedFrom)?.let { p ->
                                        drawStauntonPiece(
                                            piece = p,
                                            topLeft = Offset(draggedPos.x - cellPx * 0.5f, draggedPos.y - cellPx * 0.62f),
                                            cellSize = cellPx,
                                            forExport = false,
                                            elevationScale = 1.12f,
                                        )
                                    }
                                }
                            }

                            if (checkNotice.isNotBlank()) {
                                GlassSurface(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 8.dp),
                                    shape = ThemeCorners(999.dp),
                                    style = GlassStyle.Dense,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    borderWidth = 0.dp,
                                ) {
                                    Text(
                                        text = checkNotice,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (palette.isTranslucentGlass && !forExport) {
                        FrostedGlassPanel(
                            shape = BoardShape,
                            modifier = containerModifier,
                        ) { boardBody() }
                    } else {
                        Box(modifier = containerModifier) { boardBody() }
                    }
                }
            }
        }
    }
}

/** 棋盘坐标 → 显示坐标;bottomSide 为黑方时翻转视角(白方在底部是默认) */
internal fun displayPointToBoardPoint(displayFile: Int, displayRank: Int, bottomSide: Side): BoardPoint =
    if (bottomSide == Side.WHITE) {
        BoardPoint(displayFile, BoardPoint.RANK_COUNT - 1 - displayRank)
    } else {
        BoardPoint(BoardPoint.FILE_COUNT - 1 - displayFile, displayRank)
    }

private fun chessGlyphIndex(piece: Piece): Int {
    val base = if (piece.side == Side.WHITE) 0 else 6
    val offset = when (piece.type) {
        PieceType.KING -> 0
        PieceType.QUEEN -> 1
        PieceType.ROOK -> 2
        PieceType.BISHOP -> 3
        PieceType.KNIGHT -> 4
        PieceType.PAWN -> 5
    }
    return base + offset
}

private const val GL_CHESS_PAD = 0.018f

@Composable
private fun GlChessBoard(
    boardState: BoardState,
    selectedPoint: BoardPoint?,
    candidateTargets: Set<BoardPoint>,
    onCellTap: (file: Int, rank: Int) -> Unit,
    modifier: Modifier,
    bottomSide: Side,
    checkNotice: String,
    lastMove: Pair<BoardPoint, BoardPoint>?,
    onPieceDrop: ((BoardPoint, BoardPoint) -> Unit)?,
    dragTargets: ((BoardPoint) -> Set<BoardPoint>)?,
    palette: BoardPalette,
    visualConfig: com.wanbaohe.boardgame.model.BoardVisualConfig,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.42f
    val tiltRad = rememberAnimatedBoardTilt(visualConfig.viewMode)
    val depthFactor = rememberAnimatedBoardDepth(visualConfig.viewMode)
    val onCellTapLatest by rememberUpdatedState(onCellTap)
    val onPieceDropLatest by rememberUpdatedState(onPieceDrop)
    val dragTargetsLatest by rememberUpdatedState(dragTargets)
    val atlas = remember { bakeChessStauntonAtlas() }

    val span = 1f - GL_CHESS_PAD * 2f
    val cellWorld = (2f * span) / 8f
    val worldRadius = cellWorld * 0.455f

    val inCheckPoint = remember(boardState) {
        if (GameArbiter.isInCheck(boardState, boardState.sideToMove)) {
            GameArbiter.findKing(boardState, boardState.sideToMove)
        } else null
    }

    fun uvOf(point: BoardPoint): Offset {
        val df = if (bottomSide == Side.WHITE) point.file else 7 - point.file
        val dr = if (bottomSide == Side.WHITE) 7 - point.rank else point.rank
        return Offset(
            GL_CHESS_PAD + ((df + 0.5f) / 8f) * span,
            GL_CHESS_PAD + ((dr + 0.5f) / 8f) * span,
        )
    }

    var drag by remember(boardState, bottomSide) { mutableStateOf<BoardDrag<BoardPoint>?>(null) }
    var dragUv by remember(boardState, bottomSide) { mutableStateOf<Offset?>(null) }

    val piecesWithIndex = remember(boardState, bottomSide, selectedPoint, lastMove, drag, dragUv, worldRadius) {
        val list = ArrayList<GlPieceSpec>(32)
        var lastIdx = -1
        for (rank in 0 until BoardPoint.RANK_COUNT) {
            for (file in 0 until BoardPoint.FILE_COUNT) {
                val pt = displayPointToBoardPoint(file, rank, bottomSide)
                val piece = boardState.pieceAt(pt) ?: continue
                val isDragged = pt == drag?.from && dragUv != null
                val uv = if (isDragged) dragUv!! else uvOf(pt)
                val isSel = (drag == null && pt == selectedPoint) || isDragged
                if (pt == lastMove?.second) lastIdx = list.size
                list.add(
                    GlPieceSpec(
                        u = uv.x,
                        v = uv.y,
                        lift = when {
                            isDragged -> 0.14f
                            isSel -> 0.055f
                            else -> 0f
                        },
                        radius = worldRadius,
                        side = if (piece.side == Side.WHITE) 0 else 1,
                        glyphIndex = chessGlyphIndex(piece),
                        selected = isSel,
                        isLastMove = pt == lastMove?.second,
                    ),
                )
            }
        }
        list to lastIdx
    }

    var seq by remember { mutableIntStateOf(0) }
    var impactEvent by remember { mutableStateOf<GlImpactEvent?>(null) }
    var glideEvent by remember { mutableStateOf<GlGlideEvent?>(null) }
    var prevMove by remember { mutableStateOf(lastMove) }
    LaunchedEffect(lastMove, checkNotice) {
        if (lastMove != null && lastMove != prevMove) {
            val fromUv = uvOf(lastMove.first)
            val toUv = uvOf(lastMove.second)
            seq += 1
            val isCheck = checkNotice.isNotBlank()
            impactEvent = GlImpactEvent(
                seq = seq,
                u = toUv.x,
                v = toUv.y,
                isAlert = isCheck,
                playAudio = false,
                soundProfile = if (isCheck) 3 else 0,
            )
            if (piecesWithIndex.second >= 0) {
                glideEvent = GlGlideEvent(seq, fromUv.x, fromUv.y, toUv.x, toUv.y, piecesWithIndex.second)
            }
        }
        prevMove = lastMove
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
            val boardSize = minOf(maxWidth, maxHeight).coerceAtLeast(1.dp)
            BoxWithConstraints(Modifier.size(boardSize)) {
                val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val viewportAspect = w / h

                fun pointAt(offset: Offset): BoardPoint? {
                    val uv = BoardCameraProjection.screenToBoardUv(
                        nx = offset.x / w,
                        ny = offset.y / h,
                        viewportAspect = viewportAspect,
                        boardAspect = 1f,
                        tiltRad = tiltRad,
                    ) ?: return null
                    val f = floor(((uv.x - GL_CHESS_PAD) / span) * 8f).toInt()
                    val r = floor(((uv.y - GL_CHESS_PAD) / span) * 8f).toInt()
                    if (f !in 0..7 || r !in 0..7) return null
                    return displayPointToBoardPoint(f, r, bottomSide)
                }

                fun projectCueDisc(
                    uv: Offset,
                    radiusWorld: Float,
                    worldY: Float,
                ): BoardCameraProjection.ProjectedDisc = BoardCameraProjection.projectBoardDisc(
                    u = uv.x,
                    v = uv.y,
                    worldRadius = radiusWorld,
                    widthPx = w,
                    heightPx = h,
                    boardAspect = 1f,
                    tiltRad = tiltRad,
                    worldY = worldY,
                )

                val activePoint = drag?.from ?: selectedPoint
                val targets = drag?.targets ?: candidateTargets
                val motion = rememberBoardCueMotion(lastMove, activePoint)

                val inputMod = Modifier
                    .pointerInput(boardState, bottomSide, tiltRad, w, h) {
                        detectTapGestures { offset ->
                            pointAt(offset)?.let { onCellTapLatest(it.file, it.rank) }
                        }
                    }
                    .pointerInput(boardState, bottomSide, tiltRad, w, h, onPieceDrop != null) {
                        if (onPieceDrop == null) return@pointerInput
                        detectDragGestures(
                            onDragStart = { offset ->
                                val from = pointAt(offset)?.takeIf { boardState.pieceAt(it) != null }
                                drag = from?.let { BoardDrag.start(it, dragTargetsLatest) }
                                dragUv = if (drag != null) {
                                    BoardCameraProjection.screenToBoardUv(offset.x / w, offset.y / h, viewportAspect, 1f, tiltRad)
                                } else null
                            },
                            onDrag = { change, _ ->
                                if (drag != null) {
                                    change.consume()
                                    dragUv = BoardCameraProjection.screenToBoardUv(
                                        change.position.x / w,
                                        change.position.y / h,
                                        viewportAspect,
                                        1f,
                                        tiltRad,
                                    )
                                }
                            },
                            onDragEnd = {
                                val from = drag?.from
                                val endUv = dragUv
                                drag = null
                                dragUv = null
                                if (from != null && endUv != null) {
                                    val f = floor(((endUv.x - GL_CHESS_PAD) / span) * 8f).toInt()
                                    val r = floor(((endUv.y - GL_CHESS_PAD) / span) * 8f).toInt()
                                    if (f in 0..7 && r in 0..7) {
                                        val to = displayPointToBoardPoint(f, r, bottomSide)
                                        if (to != from) onPieceDropLatest?.invoke(from, to)
                                    }
                                }
                            },
                            onDragCancel = { drag = null; dragUv = null },
                        )
                    }

                GlBoardGameStage(
                    kind = BoardGameKind.CHESS,
                    gridCols = 8,
                    gridRows = 8,
                    boardAspect = 1f,
                    flipped = bottomSide == Side.BLACK,
                    palette = palette,
                    isDark = isDark,
                    visualConfig = visualConfig,
                    pieces = piecesWithIndex.first,
                    modifier = Modifier.fillMaxSize(),
                    tiltRad = tiltRad,
                    depthFactor = depthFactor,
                    atlas = atlas,
                    impactEvent = impactEvent,
                    glideEvent = glideEvent,
                ) {
                    Canvas(Modifier.fillMaxSize().then(inputMod)) {
                        val restingTopY = BoardCameraProjection.pieceTopY(
                            kind = BoardGameKind.CHESS,
                            worldRadius = worldRadius,
                            lift = 0f,
                            selected = false,
                            depthFactor = depthFactor,
                        )
                        inCheckPoint?.let { kp ->
                            val isSelKing = kp == activePoint
                            val kingY = if (isSelKing) {
                                BoardCameraProjection.pieceTopY(
                                    kind = BoardGameKind.CHESS,
                                    worldRadius = worldRadius,
                                    lift = 0.055f,
                                    selected = true,
                                    depthFactor = depthFactor,
                                )
                            } else restingTopY
                            val kingDisc = projectCueDisc(uvOf(kp), worldRadius * 1.12f, kingY)
                            drawBoardFocus(
                                center = kingDisc.center,
                                radius = kingDisc.rx,
                                color = palette.checkAccent,
                                turn = motion.turn,
                                capture = true,
                                radiusY = kingDisc.ry,
                            )
                        }
                        lastMove?.let { mv ->
                            val originDisc = projectCueDisc(uvOf(mv.first), worldRadius * 0.84f, 0.003f)
                            drawMoveHalo(
                                center = originDisc.center,
                                radius = originDisc.rx,
                                color = palette.lastMoveAccent,
                                glow = motion.glow,
                                strokeWidth = 1.3.dp.toPx(),
                                strong = false,
                                radiusY = originDisc.ry,
                            )
                            if (mv.second != activePoint) {
                                val hasPiece = boardState.pieceAt(mv.second) != null
                                val destDisc = projectCueDisc(
                                    uvOf(mv.second),
                                    worldRadius * 1.02f,
                                    if (hasPiece) restingTopY else 0.003f,
                                )
                                drawMoveHalo(
                                    center = destDisc.center,
                                    radius = destDisc.rx,
                                    color = palette.lastMoveAccent,
                                    glow = motion.glow,
                                    strokeWidth = 1.5.dp.toPx(),
                                    strong = true,
                                    radiusY = destDisc.ry,
                                )
                            }
                        }
                        activePoint?.let { pt ->
                            val isDraggingActive = pt == drag?.from && dragUv != null
                            val uv = if (isDraggingActive) dragUv!! else uvOf(pt)
                            val lift = if (isDraggingActive) 0.14f else 0.055f
                            val topY = BoardCameraProjection.pieceTopY(
                                kind = BoardGameKind.CHESS,
                                worldRadius = worldRadius,
                                lift = lift,
                                selected = true,
                                depthFactor = depthFactor,
                            )
                            val disc = projectCueDisc(uv, worldRadius * 1.12f, topY)
                            drawBoardFocus(
                                center = disc.center,
                                radius = disc.rx,
                                color = palette.selectionAccent,
                                turn = motion.turn,
                                radiusY = disc.ry,
                            )
                        }
                        targets.forEach { pt ->
                            val uv = uvOf(pt)
                            if (boardState.pieceAt(pt) == null) {
                                val dotDisc = projectCueDisc(uv, worldRadius * 0.34f, 0.003f)
                                drawPulsingDot(
                                    center = dotDisc.center,
                                    baseRadius = dotDisc.rx,
                                    color = palette.selectionAccent.copy(alpha = 0.80f),
                                    hint = motion.hint,
                                    edgeColor = Color.White.copy(alpha = 0.88f),
                                    edgeWidth = 1.4.dp.toPx(),
                                    baseRadiusY = dotDisc.ry,
                                )
                            } else {
                                val capDisc = projectCueDisc(uv, worldRadius * 1.08f, restingTopY)
                                drawBoardFocus(
                                    center = capDisc.center,
                                    radius = capDisc.rx,
                                    color = palette.checkAccent,
                                    turn = motion.turn,
                                    capture = true,
                                    radiusY = capDisc.ry,
                                )
                            }
                        }
                    }

                    if (checkNotice.isNotBlank()) {
                        GlassSurface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp),
                            shape = ThemeCorners(999.dp),
                            style = GlassStyle.Dense,
                            color = MaterialTheme.colorScheme.errorContainer,
                            borderWidth = 0.dp,
                        ) {
                            Text(
                                text = checkNotice,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
