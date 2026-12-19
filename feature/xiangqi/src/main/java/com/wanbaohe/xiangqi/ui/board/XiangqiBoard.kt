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

package com.wanbaohe.xiangqi.ui.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.boardgame.ui.BoardDrag
import com.wanbaohe.boardgame.ui.BoardShape
import com.wanbaohe.boardgame.ui.drawBoardFocus
import com.wanbaohe.boardgame.ui.drawMoveHalo
import com.wanbaohe.boardgame.ui.drawPulsingDot
import com.wanbaohe.boardgame.ui.rememberBoardCueMotion
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.xiangqi.domain.model.BoardPoint
import com.wanbaohe.xiangqi.domain.model.BoardState
import com.wanbaohe.xiangqi.domain.model.Piece
import com.wanbaohe.xiangqi.domain.model.PieceType
import com.wanbaohe.xiangqi.domain.model.Side
import kotlin.math.roundToInt

@Composable
fun XiangqiBoard(
    boardState: BoardState,
    selectedPoint: BoardPoint?,
    candidateTargets: Set<BoardPoint>,
    onCellTap: (file: Int, rank: Int) -> Unit,
    modifier: Modifier = Modifier,
    bottomSide: Side = Side.RED,
    riverNotice: String = "",
    lastMove: Pair<BoardPoint, BoardPoint>? = null,
    onPieceDrop: ((BoardPoint, BoardPoint) -> Unit)? = null,
    boardAspectRatio: Float = 9f / 10f,
    forExport: Boolean = false,
    dragTargets: ((BoardPoint) -> Set<BoardPoint>)? = null,
) {
    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(boardAspectRatio)
    ) {
        val boardMaxWidth = constraints.maxWidth
        val boardMaxHeight = constraints.maxHeight
        val density = androidx.compose.ui.platform.LocalDensity.current
        // 留白要装得下最外圈棋子的一半,否则大棋盘上边路棋子会被裁掉(见 xiangqiBoardPadding)。
        val paddingPx = xiangqiBoardPadding(
            basePaddingPx = minOf(
                with(density) { 28.dp.toPx() },
                boardMaxWidth / 18f,
                boardMaxHeight / 20f,
            ),
            boardWidthPx = boardMaxWidth.toFloat(),
            boardHeightPx = boardMaxHeight.toFloat(),
            marginPx = with(density) { 1.dp.toPx() },
        )
        var drag by remember(boardState, bottomSide, paddingPx) { mutableStateOf<BoardDrag<BoardPoint>?>(null) }
        var dragPosition by remember(boardState, bottomSide, paddingPx) { mutableStateOf<Offset?>(null) }
        val dropPiece by rememberUpdatedState(onPieceDrop)
        
        GlassSurface(
            shape = BoardShape,
            modifier = Modifier.fillMaxSize().pointerInput(boardState, bottomSide, paddingPx, onPieceDrop != null) {
                if (onPieceDrop == null || size.width == 0 || size.height == 0) return@pointerInput
                fun pointAt(offset: Offset): BoardPoint? {
                    val file = ((offset.x - paddingPx) / ((size.width - paddingPx * 2) / 8f)).roundToInt()
                    val rank = ((offset.y - paddingPx) / ((size.height - paddingPx * 2) / 9f)).roundToInt()
                    if (file !in 0..8 || rank !in 0..9) return null
                    return displayPointToBoardPoint(file, rank, bottomSide)
                }
                detectDragGestures(
                    onDragStart = { offset ->
                        drag = pointAt(offset)?.takeIf { boardState.pieceAt(it) != null }
                            ?.let { BoardDrag.start(it, dragTargets) }
                        dragPosition = offset.takeIf { drag != null }
                    },
                    onDrag = { change, amount ->
                        if (drag != null) {
                            change.consume()
                            dragPosition = dragPosition?.plus(amount)
                        }
                    },
                    onDragEnd = {
                        val from = drag?.from
                        val to = dragPosition?.let(::pointAt)
                        drag = null
                        dragPosition = null
                        if (from != null && to != null) dropPiece?.invoke(from, to)
                    },
                    onDragCancel = { drag = null; dragPosition = null },
                )
            },
            style = if (forExport) GlassStyle.None else GlassStyle.Medium,
            color = if (forExport) Color(0xFFF3E8CE) else Color.Unspecified,
        ) {
                val lineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (forExport) 0.65f else 0.3f)
                val strokeWidth = if (forExport) {
                    with(androidx.compose.ui.platform.LocalDensity.current) { 1.dp.toPx() }
                } else 2f

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val boardWidth = size.width - paddingPx * 2
                    val boardHeight = size.height - paddingPx * 2
                    val horizontalGap = boardHeight / 9f
                    val verticalGap = boardWidth / 8f

                // Draw horizontal lines
                for (rank in 0..9) {
                    val y = paddingPx + rank * horizontalGap
                    drawLine(
                        color = lineColor,
                        start = Offset(paddingPx, y),
                        end = Offset(size.width - paddingPx, y),
                        strokeWidth = strokeWidth,
                    )
                }

                // Draw vertical lines
                for (file in 0..8) {
                    val x = paddingPx + file * verticalGap
                    // Break vertical lines at the river (between rank 4 and 5), except for edge lines
                    if (file == 0 || file == 8) {
                        drawLine(
                            color = lineColor,
                            start = Offset(x, paddingPx),
                            end = Offset(x, size.height - paddingPx),
                            strokeWidth = strokeWidth,
                        )
                    } else {
                        // Top half
                        drawLine(
                            color = lineColor,
                            start = Offset(x, paddingPx),
                            end = Offset(x, paddingPx + 4 * horizontalGap),
                            strokeWidth = strokeWidth,
                        )
                        // Bottom half
                        drawLine(
                            color = lineColor,
                            start = Offset(x, paddingPx + 5 * horizontalGap),
                            end = Offset(x, size.height - paddingPx),
                            strokeWidth = strokeWidth,
                        )
                    }
                }

                // Draw Palaces (Diagonal lines)
                // Top Palace
                drawLine(
                    color = lineColor,
                    start = Offset(paddingPx + 3 * verticalGap, paddingPx),
                    end = Offset(paddingPx + 5 * verticalGap, paddingPx + 2 * horizontalGap),
                    strokeWidth = strokeWidth,
                )
                drawLine(
                    color = lineColor,
                    start = Offset(paddingPx + 5 * verticalGap, paddingPx),
                    end = Offset(paddingPx + 3 * verticalGap, paddingPx + 2 * horizontalGap),
                    strokeWidth = strokeWidth,
                )
                
                // Bottom Palace
                drawLine(
                    color = lineColor,
                    start = Offset(paddingPx + 3 * verticalGap, paddingPx + 7 * horizontalGap),
                    end = Offset(paddingPx + 5 * verticalGap, paddingPx + 9 * horizontalGap),
                    strokeWidth = strokeWidth,
                )
                drawLine(
                    color = lineColor,
                    start = Offset(paddingPx + 5 * verticalGap, paddingPx + 7 * horizontalGap),
                    end = Offset(paddingPx + 3 * verticalGap, paddingPx + 9 * horizontalGap),
                    strokeWidth = strokeWidth,
                )

                // 炮位与兵卒位传统十字星花标记
                val markGap = minOf(verticalGap, horizontalGap) * 0.10f
                val markLen = minOf(verticalGap, horizontalGap) * 0.18f
                val starIntersections = listOf(
                    1 to 2, 7 to 2, 1 to 7, 7 to 7,
                    0 to 3, 2 to 3, 4 to 3, 6 to 3, 8 to 3,
                    0 to 6, 2 to 6, 4 to 6, 6 to 6, 8 to 6,
                )
                starIntersections.forEach { (f, r) ->
                    val cx = paddingPx + f * verticalGap
                    val cy = paddingPx + r * horizontalGap
                    val sides = buildList {
                        if (f > 0) add(-1)
                        if (f < 8) add(1)
                    }
                    sides.forEach { dx ->
                        listOf(-1, 1).forEach { dy ->
                            val sx = cx + dx * markGap
                            val sy = cy + dy * markGap
                            drawLine(lineColor, Offset(sx, sy), Offset(sx + dx * markLen, sy), strokeWidth)
                            drawLine(lineColor, Offset(sx, sy), Offset(sx, sy + dy * markLen), strokeWidth)
                        }
                    }
                }

                // 楚河汉界（河界居中低对比度水印，避免干扰棋子识别）
                val riverCenterY = paddingPx + 4.5f * horizontalGap
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = lineColor.copy(alpha = if (forExport) 0.72f else 0.42f).toArgb()
                    textSize = minOf(horizontalGap * 0.56f, verticalGap * 0.65f)
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.SERIF
                }
                val fm = paint.fontMetrics
                val baseline = riverCenterY - (fm.ascent + fm.descent) / 2f
                val leftText = if (bottomSide == Side.RED) "楚 河" else "汉 界"
                val rightText = if (bottomSide == Side.RED) "汉 界" else "楚 河"
                drawContext.canvas.nativeCanvas.drawText(leftText, paddingPx + 2f * verticalGap, baseline, paint)
                drawContext.canvas.nativeCanvas.drawText(rightText, paddingPx + 6f * verticalGap, baseline, paint)
            }
            
            // Draw Pieces and interaction overlays
            Box(modifier = Modifier.fillMaxSize()) {
                val boardWidthPx = boardMaxWidth - paddingPx * 2
                val boardHeightPx = boardMaxHeight - paddingPx * 2
                val hGapPx = boardHeightPx / 9f
                val vGapPx = boardWidthPx / 8f
                for (displayRank in 0 until BoardPoint.RANK_COUNT) {
                    for (displayFile in 0 until BoardPoint.FILE_COUNT) {
                        val point = displayPointToBoardPoint(displayFile, displayRank, bottomSide)
                        val piece = boardState.pieceAt(point)
                        val isSelected = drag == null && point == selectedPoint
                        val isCandidate = point in candidateTargets
                        val isLastMoveFrom = point == lastMove?.first
                        val isLastMoveTo = point == lastMove?.second
                        
                        val diameter = xiangqiPieceDiameter(vGapPx, hGapPx)
                        val pieceSize = with(androidx.compose.ui.platform.LocalDensity.current) { diameter.toDp() }
                        
                        // Clickable area (centered on intersection)
                        Box(
                            modifier = Modifier
                                .absoluteOffset { IntOffset((paddingPx + displayFile * vGapPx - vGapPx / 2).roundToInt(), (paddingPx + displayRank * hGapPx - hGapPx / 2).roundToInt()) }
                                .size(with(androidx.compose.ui.platform.LocalDensity.current) { vGapPx.toDp() }, with(androidx.compose.ui.platform.LocalDensity.current) { hGapPx.toDp() })
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onCellTap(point.file, point.rank) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            // 对局里的闪烁和高光画在上层 Canvas;导出 GIF 时停在静止的一帧。
                            if (forExport) {
                                when {
                                    isLastMoveTo -> LastMoveRing(
                                        pieceSize = pieceSize,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f),
                                        width = 3.dp,
                                    )
                                    isLastMoveFrom -> LastMoveRing(
                                        pieceSize = pieceSize,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.35f),
                                        width = 2.dp,
                                    )
                                    isCandidate -> Box(
                                        modifier = Modifier
                                            .size(pieceSize * 0.4f)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                    )
                                }
                            }
                        }

                        // The Piece itself
                        if (piece != null && point != drag?.from) {
                            Box(
                                modifier = Modifier
                                    .absoluteOffset { IntOffset((paddingPx + displayFile * vGapPx - diameter / 2).roundToInt(), (paddingPx + displayRank * hGapPx - diameter / 2).roundToInt()) }
                                    .size(pieceSize)
                            ) {
                                PieceDisc(
                                    piece = piece,
                                    selected = isSelected,
                                    forExport = forExport,
                                )
                            }
                        }
                    }
                }
                val activePoint = drag?.from ?: selectedPoint
                val targets = drag?.targets ?: candidateTargets
                if (!forExport && (activePoint != null || targets.isNotEmpty() || lastMove != null)) {
                    XiangqiCueLayer(
                        boardState = boardState,
                        candidateTargets = targets,
                        lastMove = lastMove,
                        bottomSide = bottomSide,
                        paddingPx = paddingPx,
                        vGapPx = vGapPx,
                        hGapPx = hGapPx,
                        selectedPoint = activePoint,
                    )
                }
                val draggedPiece = drag?.from?.let(boardState::pieceAt)
                val position = dragPosition
                if (draggedPiece != null && position != null) {
                    val diameter = xiangqiPieceDiameter(vGapPx, hGapPx)
                    Box(
                        modifier = Modifier
                            .absoluteOffset { IntOffset((position.x - diameter / 2).roundToInt(), (position.y - diameter / 2).roundToInt()) }
                            .size(with(androidx.compose.ui.platform.LocalDensity.current) { diameter.toDp() }),
                    ) {
                        PieceDisc(draggedPiece, true)
                    }
                }
                if (riverNotice.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(ThemeCorners(999.dp))
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.45f),
                                shape = ThemeCorners(999.dp),
                            )
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = riverNotice,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun XiangqiCueLayer(
    boardState: BoardState,
    candidateTargets: Set<BoardPoint>,
    lastMove: Pair<BoardPoint, BoardPoint>?,
    bottomSide: Side,
    paddingPx: Float,
    vGapPx: Float,
    hGapPx: Float,
    selectedPoint: BoardPoint?,
) {
    val motion = rememberBoardCueMotion(lastMove, selectedPoint)
    val dotColor = MaterialTheme.colorScheme.tertiaryContainer
    val dotEdge = MaterialTheme.colorScheme.onTertiaryContainer
    val captureColor = MaterialTheme.colorScheme.error
    val focusColor = MaterialTheme.colorScheme.primary
    val haloColor = MaterialTheme.colorScheme.onPrimaryContainer
    Canvas(Modifier.fillMaxSize()) {
        val radius = xiangqiPieceDiameter(vGapPx, hGapPx) / 2f
        fun centerOf(point: BoardPoint): Offset {
            val (file, rank) = boardPointToDisplay(point, bottomSide)
            return Offset(paddingPx + file * vGapPx, paddingPx + rank * hGapPx)
        }
        selectedPoint?.let { drawBoardFocus(centerOf(it), radius, focusColor, motion.turn) }
        if (candidateTargets.isNotEmpty()) {
            val hint = motion.hint
            candidateTargets.forEach { point ->
                if (boardState.pieceAt(point) != null) {
                    drawBoardFocus(centerOf(point), radius, captureColor, motion.turn, capture = true)
                    return@forEach
                }
                drawPulsingDot(
                    center = centerOf(point),
                    baseRadius = radius * 0.42f,
                    color = dotColor,
                    hint = hint,
                    edgeColor = dotEdge,
                    edgeWidth = 1.5.dp.toPx(),
                )
            }
        }
        val move = lastMove ?: return@Canvas
        val glow = motion.glow
        val stroke = 1.15.dp.toPx()
        if (move.first !in candidateTargets) drawMoveHalo(centerOf(move.first), radius, haloColor, glow, stroke, strong = false)
        if (move.second != selectedPoint && move.second !in candidateTargets) drawMoveHalo(centerOf(move.second), radius, haloColor, glow, stroke, strong = true)
    }
}

private fun boardPointToDisplay(point: BoardPoint, bottomSide: Side): Pair<Int, Int> =
    if (bottomSide == Side.RED) {
        point.file to point.rank
    } else {
        BoardPoint.FILE_COUNT - 1 - point.file to BoardPoint.RANK_COUNT - 1 - point.rank
    }

private fun displayPointToBoardPoint(displayFile: Int, displayRank: Int, bottomSide: Side): BoardPoint =
    if (bottomSide == Side.RED) {
        BoardPoint(displayFile, displayRank)
    } else {
        BoardPoint(BoardPoint.FILE_COUNT - 1 - displayFile, BoardPoint.RANK_COUNT - 1 - displayRank)
    }

@Composable
private fun LastMoveRing(
    pieceSize: Dp,
    color: Color,
    width: Dp,
) {
    Box(
        modifier = Modifier
            .size(pieceSize * 1.12f)
            .clip(CircleShape)
            .border(width, color, CircleShape)
    )
}

@Composable
internal fun PieceDisc(
    piece: Piece,
    selected: Boolean,
    forExport: Boolean = false,
) {
    val isRed = piece.side == Side.RED
    val text = pieceLabel(piece)

    val primaryColor = MaterialTheme.colorScheme.onPrimaryContainer
    val secondaryColor = MaterialTheme.colorScheme.error
    val pieceColor = if (isRed) secondaryColor else MaterialTheme.colorScheme.onSurface
    val glowColor = if (isRed) secondaryColor else primaryColor

    val activeBorder = if (selected) primaryColor else MaterialTheme.colorScheme.outlineVariant
    val activeGlow = if (selected) primaryColor.copy(alpha = 0.6f) else Color.Transparent

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .shadow(if (forExport) 0.dp else if (selected) 8.dp else 4.dp, CircleShape, ambientColor = if (selected) activeGlow else Color.Black)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = activeBorder,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Inner glow for pieces
        if (!forExport) Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.radialGradient(colors = listOf(glowColor.copy(alpha = 0.2f), Color.Transparent)))
        )
        Text(
            text = text,
            color = pieceColor,
            fontWeight = FontWeight.Bold,
            fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { (maxWidth * .54f).toSp() },
        )
    }

}

internal fun pieceLabel(piece: Piece): String = when (piece.type) {
    PieceType.KING -> if (piece.side == Side.RED) "帅" else "将"
    PieceType.ADVISOR -> if (piece.side == Side.RED) "仕" else "士"
    PieceType.BISHOP -> if (piece.side == Side.RED) "相" else "象"
    PieceType.KNIGHT -> if (piece.side == Side.RED) "傌" else "馬"
    PieceType.ROOK -> if (piece.side == Side.RED) "俥" else "車"
    PieceType.CANNON -> if (piece.side == Side.RED) "炮" else "砲"
    PieceType.PAWN -> if (piece.side == Side.RED) "兵" else "卒"
}
