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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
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
import com.wanbaohe.boardgame.ui.bakeXiangqiGlyphAtlas
import com.wanbaohe.boardgame.ui.drawBoardFocus
import com.wanbaohe.boardgame.ui.drawCraftBoardSurface
import com.wanbaohe.boardgame.ui.drawMoveHalo
import com.wanbaohe.boardgame.ui.drawPulsingDot
import com.wanbaohe.boardgame.ui.rememberAnimatedBoardDepth
import com.wanbaohe.boardgame.ui.rememberAnimatedBoardTilt
import com.wanbaohe.boardgame.ui.rememberBoardCueMotion
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.xiangqi.R
import com.wanbaohe.xiangqi.domain.model.BoardPoint
import com.wanbaohe.xiangqi.domain.model.BoardState
import com.wanbaohe.xiangqi.domain.model.Piece
import com.wanbaohe.xiangqi.domain.model.PieceType
import com.wanbaohe.xiangqi.domain.model.Side
import kotlin.math.roundToInt

/**
 * 中国象棋棋盘（单 Canvas 高性能渲染 + 金丝楠木宋刻质感 + 10KB 精简毛笔楷体 + 双圈车旋木雕棋子 + 抛物线走子动效）。
 * 彻底消除旧版 90 个嵌套点击 Box 与 32 个 PieceDisc Composable 造成的布局与重组开销。
 */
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
    val context = LocalContext.current
    val visualConfig = rememberBoardVisualConfig(BoardGameKind.XIANGQI)
    val palette = rememberBoardPalette(BoardGameKind.XIANGQI, visualConfig.theme, forExport = forExport)
    val onTapLatest by rememberUpdatedState(onCellTap)
    val onDropLatest by rememberUpdatedState(onPieceDrop)
    val dragTargetsLatest by rememberUpdatedState(dragTargets)

    val calligraphyTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.xiangqi_calligraphy) }.getOrNull()
            ?: Typeface.SERIF
    }
    val pieceTextPaint = remember(calligraphyTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = calligraphyTypeface
        }
    }
    val riverTextPaint = remember(calligraphyTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = calligraphyTypeface
        }
    }

    // 走子抛物线滑行与落点声波涟漪
    val moveAnim = remember { Animatable(1f) }
    LaunchedEffect(lastMove) {
        if (!forExport && lastMove != null) {
            moveAnim.snapTo(0f)
            moveAnim.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
        } else {
            moveAnim.snapTo(1f)
        }
    }

    SoundEffectOnInteraction(enabled = false) {
        if (!forExport) {
            GlXiangqiBoard(
                boardState = boardState,
                selectedPoint = selectedPoint,
                candidateTargets = candidateTargets,
                onCellTap = onTapLatest,
                modifier = modifier,
                bottomSide = bottomSide,
                riverNotice = riverNotice,
                lastMove = lastMove,
                onPieceDrop = onDropLatest,
                boardAspectRatio = boardAspectRatio,
                dragTargets = dragTargetsLatest,
                palette = palette,
                visualConfig = visualConfig,
                calligraphyTypeface = calligraphyTypeface,
            )
            return@SoundEffectOnInteraction
        }
        BoxWithConstraints(
            modifier = modifier.aspectRatio(boardAspectRatio),
        ) {
            val boardMaxWidth = constraints.maxWidth
            val boardMaxHeight = constraints.maxHeight
            val density = LocalDensity.current
            if (boardMaxWidth == 0 || boardMaxHeight == 0) return@BoxWithConstraints

            val paddingPx = xiangqiBoardPadding(
                basePaddingPx = minOf(
                    with(density) { 30.dp.toPx() },
                    boardMaxWidth / 15f,
                    boardMaxHeight / 17f,
                ),
                boardWidthPx = boardMaxWidth.toFloat(),
                boardHeightPx = boardMaxHeight.toFloat(),
                marginPx = with(density) { 4.dp.toPx() },
            )
            val boardWidthPx = boardMaxWidth - paddingPx * 2f
            val boardHeightPx = boardMaxHeight - paddingPx * 2f
            val hGapPx = boardHeightPx / 9f
            val vGapPx = boardWidthPx / 8f
            val pieceRadius = xiangqiPieceDiameter(vGapPx, hGapPx) / 2f

            var drag by remember(boardState, bottomSide, paddingPx) { mutableStateOf<BoardDrag<BoardPoint>?>(null) }
            var dragPosition by remember(boardState, bottomSide, paddingPx) { mutableStateOf<Offset?>(null) }

            fun pointAt(offset: Offset): BoardPoint? {
                val file = ((offset.x - paddingPx) / vGapPx).roundToInt()
                val rank = ((offset.y - paddingPx) / hGapPx).roundToInt()
                if (file !in 0..8 || rank !in 0..9) return null
                return displayPointToBoardPoint(file, rank, bottomSide)
            }

            fun centerOf(point: BoardPoint): Offset {
                val (f, r) = boardPointToDisplay(point, bottomSide)
                return Offset(paddingPx + f * vGapPx, paddingPx + r * hGapPx)
            }

            val activePoint = drag?.from ?: selectedPoint
            val targets = drag?.targets ?: candidateTargets
            val motion = rememberBoardCueMotion(lastMove, activePoint)
            val scheme = MaterialTheme.colorScheme

            val inputModifier = if (forExport) Modifier else Modifier
                .pointerInput(boardState, bottomSide, paddingPx, vGapPx, hGapPx) {
                    detectTapGestures { offset ->
                        pointAt(offset)?.let { onTapLatest(it.file, it.rank) }
                    }
                }
                .pointerInput(boardState, bottomSide, paddingPx, vGapPx, hGapPx, onPieceDrop != null) {
                    if (onPieceDrop == null) return@pointerInput
                    detectDragGestures(
                        onDragStart = { offset ->
                            drag = pointAt(offset)?.takeIf { boardState.pieceAt(it) != null }
                                ?.let { BoardDrag.start(it, dragTargetsLatest) }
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
                            if (from != null && to != null && from != to) {
                                onDropLatest?.invoke(from, to)
                            }
                        },
                        onDragCancel = {
                            drag = null
                            dragPosition = null
                        },
                    )
                }

            val boardShell: @Composable (@Composable () -> Unit) -> Unit = { inner ->
                if (palette.isTranslucentGlass && !forExport) {
                    FrostedGlassPanel(
                        shape = BoardShape,
                        modifier = Modifier.fillMaxSize(),
                    ) { inner() }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (forExport) Modifier
                                else Modifier.shadow(10.dp, BoardShape, ambientColor = Color.Black.copy(alpha = 0.28f), spotColor = Color.Black.copy(alpha = 0.30f)),
                            )
                            .clip(BoardShape)
                            .background(palette.surfacePrimary),
                    ) { inner() }
                }
            }

            boardShell {
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(modifier = Modifier.fillMaxSize().then(inputModifier)) {
                        drawCraftBoardSurface(palette, forExport)

                        val lineColor = palette.gridLine
                        val strokeWidth = if (forExport) 1.dp.toPx() else maxOf(1.2f, 0.9.dp.toPx())
                        val outerFrameGap = strokeWidth * 3.0f

                        // 传统宋刻双线外廓（外粗内细）
                        drawRect(
                            color = lineColor,
                            topLeft = Offset(paddingPx - outerFrameGap, paddingPx - outerFrameGap),
                            size = Size(boardWidthPx + outerFrameGap * 2f, boardHeightPx + outerFrameGap * 2f),
                            style = Stroke(width = strokeWidth * 2.0f),
                        )

                        // 横线
                        for (rank in 0..9) {
                            val y = paddingPx + rank * hGapPx
                            drawLine(lineColor, Offset(paddingPx, y), Offset(size.width - paddingPx, y), strokeWidth)
                        }
                        // 竖线（河界断开）
                        for (file in 0..8) {
                            val x = paddingPx + file * vGapPx
                            if (file == 0 || file == 8) {
                                drawLine(lineColor, Offset(x, paddingPx), Offset(x, size.height - paddingPx), strokeWidth)
                            } else {
                                drawLine(lineColor, Offset(x, paddingPx), Offset(x, paddingPx + 4 * hGapPx), strokeWidth)
                                drawLine(lineColor, Offset(x, paddingPx + 5 * hGapPx), Offset(x, size.height - paddingPx), strokeWidth)
                            }
                        }

                        // 九宫斜线
                        drawLine(lineColor, Offset(paddingPx + 3 * vGapPx, paddingPx), Offset(paddingPx + 5 * vGapPx, paddingPx + 2 * hGapPx), strokeWidth)
                        drawLine(lineColor, Offset(paddingPx + 5 * vGapPx, paddingPx), Offset(paddingPx + 3 * vGapPx, paddingPx + 2 * hGapPx), strokeWidth)
                        drawLine(lineColor, Offset(paddingPx + 3 * vGapPx, paddingPx + 7 * hGapPx), Offset(paddingPx + 5 * vGapPx, paddingPx + 9 * hGapPx), strokeWidth)
                        drawLine(lineColor, Offset(paddingPx + 5 * vGapPx, paddingPx + 7 * hGapPx), Offset(paddingPx + 3 * vGapPx, paddingPx + 9 * hGapPx), strokeWidth)

                        // 炮位与兵卒位十字星花
                        val markGap = minOf(vGapPx, hGapPx) * 0.09f
                        val markLen = minOf(vGapPx, hGapPx) * 0.18f
                        val starIntersections = listOf(
                            1 to 2, 7 to 2, 1 to 7, 7 to 7,
                            0 to 3, 2 to 3, 4 to 3, 6 to 3, 8 to 3,
                            0 to 6, 2 to 6, 4 to 6, 6 to 6, 8 to 6,
                        )
                        starIntersections.forEach { (f, r) ->
                            val cx = paddingPx + f * vGapPx
                            val cy = paddingPx + r * hGapPx
                            if (f > 0) {
                                listOf(-1, 1).forEach { dy ->
                                    val sx = cx - markGap
                                    val sy = cy + dy * markGap
                                    drawLine(lineColor, Offset(sx, sy), Offset(sx - markLen, sy), strokeWidth)
                                    drawLine(lineColor, Offset(sx, sy), Offset(sx, sy + dy * markLen), strokeWidth)
                                }
                            }
                            if (f < 8) {
                                listOf(-1, 1).forEach { dy ->
                                    val sx = cx + markGap
                                    val sy = cy + dy * markGap
                                    drawLine(lineColor, Offset(sx, sy), Offset(sx + markLen, sy), strokeWidth)
                                    drawLine(lineColor, Offset(sx, sy), Offset(sx, sy + dy * markLen), strokeWidth)
                                }
                            }
                        }

                        // 楚河 漢界（楷书雕刻浅浮雕感）
                        val riverCenterY = paddingPx + 4.5f * hGapPx
                        riverTextPaint.color = lineColor.copy(alpha = if (forExport) 0.72f else 0.56f).toArgb()
                        riverTextPaint.textSize = minOf(hGapPx * 0.62f, vGapPx * 0.72f)
                        val rfm = riverTextPaint.fontMetrics
                        val riverBaseline = riverCenterY - (rfm.ascent + rfm.descent) / 2f
                        val leftText = if (bottomSide == Side.RED) "楚  河" else "漢  界"
                        val rightText = if (bottomSide == Side.RED) "漢  界" else "楚  河"
                        drawContext.canvas.nativeCanvas.drawText(leftText, paddingPx + 2f * vGapPx, riverBaseline, riverTextPaint)
                        drawContext.canvas.nativeCanvas.drawText(rightText, paddingPx + 6f * vGapPx, riverBaseline, riverTextPaint)

                        // 上一步起点/落点光环（在棋子下方，干净不遮字）
                        lastMove?.let { move ->
                            val glow = if (forExport) 0.5f else motion.glow
                            val haloStroke = 1.4.dp.toPx()
                            if (move.first !in targets) {
                                drawMoveHalo(centerOf(move.first), pieceRadius * 0.84f, palette.lastMoveAccent, glow, haloStroke, strong = false)
                            }
                            if (!forExport && moveAnim.value < 0.99f) {
                                val ripT = moveAnim.value
                                drawCircle(
                                    color = palette.lastMoveAccent.copy(alpha = (1f - ripT) * 0.45f),
                                    radius = pieceRadius * (0.95f + ripT * 0.75f),
                                    center = centerOf(move.second),
                                    style = Stroke(width = 1.5.dp.toPx()),
                                )
                            }
                        }

                        // 渲染全部棋子（带走子抛物线插值）
                        val glideT = moveAnim.value
                        for (rank in 0 until BoardPoint.RANK_COUNT) {
                            for (file in 0 until BoardPoint.FILE_COUNT) {
                                val point = displayPointToBoardPoint(file, rank, bottomSide)
                                if (point == drag?.from) continue
                                val piece = boardState.pieceAt(point) ?: continue
                                val dest = centerOf(point)
                                val isMovingPiece = !forExport && glideT < 0.999f && lastMove != null && point == lastMove.second
                                val center = if (isMovingPiece) {
                                    val start = centerOf(lastMove!!.first)
                                    val arcLift = 4f * glideT * (1f - glideT) * pieceRadius * 0.45f
                                    Offset(
                                        x = start.x + (dest.x - start.x) * glideT,
                                        y = start.y + (dest.y - start.y) * glideT - arcLift,
                                    )
                                } else {
                                    dest
                                }
                                val isSelected = drag == null && point == selectedPoint
                                val lift = when {
                                    isSelected -> 1.07f
                                    isMovingPiece -> 1f + 0.08f * 4f * glideT * (1f - glideT)
                                    else -> 1f
                                }
                                drawXiangqiPieceDisc(
                                    piece = piece,
                                    center = center,
                                    radius = pieceRadius * lift,
                                    palette = palette,
                                    textPaint = pieceTextPaint,
                                    selected = isSelected,
                                    forExport = forExport,
                                )
                            }
                        }

                        // 选中态焦环 & 候选走法/吃子提示
                        activePoint?.let {
                            drawBoardFocus(centerOf(it), pieceRadius * 1.08f, palette.selectionAccent, if (forExport) 1f else motion.turn)
                        }
                        if (lastMove != null && lastMove.second != activePoint && lastMove.second !in targets) {
                            drawMoveHalo(
                                centerOf(lastMove.second),
                                pieceRadius,
                                palette.lastMoveAccent,
                                if (forExport) 0.5f else motion.glow,
                                1.4.dp.toPx(),
                                strong = true,
                            )
                        }
                        targets.forEach { pt ->
                            val c = centerOf(pt)
                            if (boardState.pieceAt(pt) != null) {
                                drawBoardFocus(c, pieceRadius * 1.06f, palette.checkAccent, if (forExport) 1f else motion.turn, capture = true)
                            } else {
                                drawPulsingDot(
                                    center = c,
                                    baseRadius = pieceRadius * 0.34f,
                                    color = palette.selectionAccent.copy(alpha = 0.78f),
                                    hint = if (forExport) 0.5f else motion.hint,
                                    edgeColor = scheme.surface,
                                    edgeWidth = 1.4.dp.toPx(),
                                )
                            }
                        }

                        // 拖拽中悬空棋子
                        val draggedPiece = drag?.from?.let(boardState::pieceAt)
                        val pos = dragPosition
                        if (draggedPiece != null && pos != null) {
                            drawXiangqiPieceDisc(
                                piece = draggedPiece,
                                center = Offset(pos.x, pos.y - pieceRadius * 0.25f),
                                radius = pieceRadius * 1.12f,
                                palette = palette,
                                textPaint = pieceTextPaint,
                                selected = true,
                                forExport = false,
                            )
                        }
                    }

                    if (riverNotice.isNotBlank()) {
                        GlassSurface(
                            modifier = Modifier.align(Alignment.Center),
                            shape = ThemeCorners(999.dp),
                            style = GlassStyle.Dense,
                            color = MaterialTheme.colorScheme.errorContainer,
                            borderWidth = 0.dp,
                        ) {
                            Text(
                                text = riverNotice,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 绘制车旋木胎双圈象棋子（供主棋盘与摆棋面板复用）。
 */
private fun DrawScope.drawXiangqiPieceDisc(
    piece: Piece,
    center: Offset,
    radius: Float,
    palette: BoardPalette,
    textPaint: Paint,
    selected: Boolean,
    forExport: Boolean,
) {
    val isRed = piece.side == Side.RED
    val ink = if (isRed) palette.redPieceInk else palette.blackPieceInk

    // 1. 立体木胎底沿厚度 + 柔和定向投影
    if (!forExport) {
        val liftOffset = if (selected) radius * 0.22f else radius * 0.11f
        drawCircle(
            color = Color.Black.copy(alpha = if (selected) 0.30f else 0.24f),
            radius = radius * 1.02f,
            center = Offset(center.x + liftOffset * 0.65f, center.y + liftOffset),
        )
        // 木棋子侧壁厚度弧（温润暗木底边）
        drawCircle(
            color = palette.pieceLightEdge.copy(alpha = 0.92f),
            radius = radius,
            center = Offset(center.x, center.y + radius * 0.06f),
        )
    }

    // 2. 棋面车旋木胎径向微光
    val faceBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color(0xFFFFFBF2),
            0.62f to palette.pieceLightFill,
            0.90f to Color(0xFFE4D1B0),
            1.0f to palette.pieceLightEdge,
        ),
        center = Offset(center.x - radius * 0.24f, center.y - radius * 0.26f),
        radius = radius * 1.35f,
    )
    drawCircle(brush = faceBrush, radius = radius, center = center)

    // 3. 外沿浅高光倒角
    drawCircle(
        color = Color.White.copy(alpha = 0.55f),
        radius = radius * 0.94f,
        center = center,
        style = Stroke(width = maxOf(0.8f, radius * 0.04f)),
    )

    // 4. 传统双圈车削刻槽
    drawCircle(
        color = ink.copy(alpha = 0.78f),
        radius = radius * 0.82f,
        center = center,
        style = Stroke(width = maxOf(1.3f, radius * 0.068f)),
    )
    drawCircle(
        color = ink.copy(alpha = 0.36f),
        radius = radius * 0.73f,
        center = center,
        style = Stroke(width = maxOf(0.75f, radius * 0.032f)),
    )

    // 5. 凹雕楷书填漆字（先绘 1px 浅亮高光底模拟刻槽反光，再绘朱砂/墨漆正文）
    textPaint.textSize = radius * 1.18f
    val fm = textPaint.fontMetrics
    val baseline = center.y - (fm.ascent + fm.descent) / 2f
    val glyph = pieceLabel(piece)
    if (!forExport) {
        textPaint.color = Color.White.copy(alpha = 0.55f).toArgb()
        drawContext.canvas.nativeCanvas.drawText(glyph, center.x, baseline + radius * 0.035f, textPaint)
    }
    textPaint.color = ink.toArgb()
    drawContext.canvas.nativeCanvas.drawText(glyph, center.x, baseline, textPaint)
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

/** 摆棋工具栏复用的单颗象棋子 Composable。 */
@Composable
internal fun PieceDisc(
    piece: Piece,
    selected: Boolean,
    forExport: Boolean = false,
) {
    val context = LocalContext.current
    val visualConfig = rememberBoardVisualConfig(BoardGameKind.XIANGQI)
    val palette = rememberBoardPalette(BoardGameKind.XIANGQI, visualConfig.theme, forExport = forExport)
    val calligraphyTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.xiangqi_calligraphy) }.getOrNull()
            ?: Typeface.SERIF
    }
    val paint = remember(calligraphyTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = calligraphyTypeface
        }
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawXiangqiPieceDisc(
            piece = piece,
            center = center,
            radius = size.minDimension * 0.46f,
            palette = palette,
            textPaint = paint,
            selected = selected,
            forExport = forExport,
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

private fun xiangqiGlyphIndex(piece: Piece): Int {
    val base = if (piece.side == Side.RED) 0 else 7
    val offset = when (piece.type) {
        PieceType.KING -> 0
        PieceType.ADVISOR -> 1
        PieceType.BISHOP -> 2
        PieceType.KNIGHT -> 3
        PieceType.ROOK -> 4
        PieceType.CANNON -> 5
        PieceType.PAWN -> 6
    }
    return base + offset
}

private const val GL_XIANGQI_PAD_X = 0.064f
private const val GL_XIANGQI_PAD_Y = 0.058f

@Composable
private fun GlXiangqiBoard(
    boardState: BoardState,
    selectedPoint: BoardPoint?,
    candidateTargets: Set<BoardPoint>,
    onCellTap: (file: Int, rank: Int) -> Unit,
    modifier: Modifier,
    bottomSide: Side,
    riverNotice: String,
    lastMove: Pair<BoardPoint, BoardPoint>?,
    onPieceDrop: ((BoardPoint, BoardPoint) -> Unit)?,
    boardAspectRatio: Float,
    dragTargets: ((BoardPoint) -> Set<BoardPoint>)?,
    palette: BoardPalette,
    visualConfig: com.wanbaohe.boardgame.model.BoardVisualConfig,
    calligraphyTypeface: Typeface,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.42f
    val tiltRad = rememberAnimatedBoardTilt(visualConfig.viewMode)
    val depthFactor = rememberAnimatedBoardDepth(visualConfig.viewMode)
    val onCellTapLatest by rememberUpdatedState(onCellTap)
    val onPieceDropLatest by rememberUpdatedState(onPieceDrop)
    val dragTargetsLatest by rememberUpdatedState(dragTargets)
    val atlas = remember(calligraphyTypeface) { bakeXiangqiGlyphAtlas(calligraphyTypeface) }

    val spanX = 1f - GL_XIANGQI_PAD_X * 2f
    val spanY = 1f - GL_XIANGQI_PAD_Y * 2f
    val worldGapX = (2f * boardAspectRatio * spanX) / 8f
    val worldGapY = (2f * spanY) / 9f
    val worldRadius = minOf(worldGapX, worldGapY) * 0.46f

    fun uvOf(point: BoardPoint): Offset {
        val (f, r) = boardPointToDisplay(point, bottomSide)
        return Offset(
            GL_XIANGQI_PAD_X + (f / 8f) * spanX,
            GL_XIANGQI_PAD_Y + (r / 9f) * spanY,
        )
    }

    var drag by remember(boardState, bottomSide) { mutableStateOf<BoardDrag<BoardPoint>?>(null) }
    var dragUv by remember(boardState, bottomSide) { mutableStateOf<Offset?>(null) }

    val piecesWithIndex = remember(boardState, bottomSide, selectedPoint, lastMove, drag, dragUv, worldRadius) {
        val list = ArrayList<GlPieceSpec>(32)
        var lastMovePieceIdx = -1
        for (rank in 0 until BoardPoint.RANK_COUNT) {
            for (file in 0 until BoardPoint.FILE_COUNT) {
                val pt = displayPointToBoardPoint(file, rank, bottomSide)
                val piece = boardState.pieceAt(pt) ?: continue
                val isDragged = pt == drag?.from && dragUv != null
                val uv = if (isDragged) dragUv!! else uvOf(pt)
                val isSel = (drag == null && pt == selectedPoint) || isDragged
                if (pt == lastMove?.second) lastMovePieceIdx = list.size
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
                        side = if (piece.side == Side.RED) 0 else 1,
                        glyphIndex = xiangqiGlyphIndex(piece),
                        selected = isSel,
                        isLastMove = pt == lastMove?.second,
                    ),
                )
            }
        }
        list to lastMovePieceIdx
    }

    var seq by remember { mutableIntStateOf(0) }
    var impactEvent by remember { mutableStateOf<GlImpactEvent?>(null) }
    var glideEvent by remember { mutableStateOf<GlGlideEvent?>(null) }
    var prevMove by remember { mutableStateOf(lastMove) }
    LaunchedEffect(lastMove, riverNotice) {
        if (lastMove != null && lastMove != prevMove) {
            val fromUv = uvOf(lastMove.first)
            val toUv = uvOf(lastMove.second)
            seq += 1
            val isCheck = riverNotice.isNotBlank()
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

    BoxWithConstraints(modifier.aspectRatio(boardAspectRatio)) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val viewportAspect = w / h

        fun pointAt(offset: Offset): BoardPoint? {
            val uv = BoardCameraProjection.screenToBoardUv(
                nx = offset.x / w,
                ny = offset.y / h,
                viewportAspect = viewportAspect,
                boardAspect = boardAspectRatio,
                tiltRad = tiltRad,
            ) ?: return null
            val f = (((uv.x - GL_XIANGQI_PAD_X) / spanX) * 8f).roundToInt()
            val r = (((uv.y - GL_XIANGQI_PAD_Y) / spanY) * 9f).roundToInt()
            if (f !in 0..8 || r !in 0..9) return null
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
            boardAspect = boardAspectRatio,
            tiltRad = tiltRad,
            worldY = worldY,
        )

        val activePoint = drag?.from ?: selectedPoint
        val targets = drag?.targets ?: candidateTargets
        val motion = rememberBoardCueMotion(lastMove, activePoint)

        val inputMod = Modifier
            .pointerInput(boardState, bottomSide, tiltRad, w, h, boardAspectRatio) {
                detectTapGestures { offset ->
                    pointAt(offset)?.let { onCellTapLatest(it.file, it.rank) }
                }
            }
            .pointerInput(boardState, bottomSide, tiltRad, w, h, boardAspectRatio, onPieceDrop != null) {
                if (onPieceDrop == null) return@pointerInput
                detectDragGestures(
                    onDragStart = { offset ->
                        val from = pointAt(offset)?.takeIf { boardState.pieceAt(it) != null }
                        drag = from?.let { BoardDrag.start(it, dragTargetsLatest) }
                        dragUv = if (drag != null) {
                            BoardCameraProjection.screenToBoardUv(offset.x / w, offset.y / h, viewportAspect, boardAspectRatio, tiltRad)
                        } else null
                    },
                    onDrag = { change, _ ->
                        if (drag != null) {
                            change.consume()
                            dragUv = BoardCameraProjection.screenToBoardUv(
                                change.position.x / w,
                                change.position.y / h,
                                viewportAspect,
                                boardAspectRatio,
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
                            val f = (((endUv.x - GL_XIANGQI_PAD_X) / spanX) * 8f).roundToInt()
                            val r = (((endUv.y - GL_XIANGQI_PAD_Y) / spanY) * 9f).roundToInt()
                            if (f in 0..8 && r in 0..9) {
                                val to = displayPointToBoardPoint(f, r, bottomSide)
                                if (to != from) onPieceDropLatest?.invoke(from, to)
                            }
                        }
                    },
                    onDragCancel = { drag = null; dragUv = null },
                )
            }

        GlBoardGameStage(
            kind = BoardGameKind.XIANGQI,
            gridCols = 9,
            gridRows = 10,
            boardAspect = boardAspectRatio,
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
                    kind = BoardGameKind.XIANGQI,
                    worldRadius = worldRadius,
                    lift = 0f,
                    selected = false,
                    depthFactor = depthFactor,
                )
                activePoint?.let { pt ->
                    val isDraggingActive = pt == drag?.from && dragUv != null
                    val uv = if (isDraggingActive) dragUv!! else uvOf(pt)
                    val lift = if (isDraggingActive) 0.14f else 0.055f
                    val topY = BoardCameraProjection.pieceTopY(
                        kind = BoardGameKind.XIANGQI,
                        worldRadius = worldRadius,
                        lift = lift,
                        selected = true,
                        depthFactor = depthFactor,
                    )
                    val disc = projectCueDisc(uv, worldRadius * 1.12f, topY)
                    drawBoardFocus(disc.center, disc.rx, palette.selectionAccent, motion.turn, radiusY = disc.ry)
                }
                lastMove?.let { mv ->
                    if (mv.first !in targets) {
                        val originDisc = projectCueDisc(uvOf(mv.first), worldRadius * 0.86f, 0.003f)
                        drawMoveHalo(
                            center = originDisc.center,
                            radius = originDisc.rx,
                            color = palette.lastMoveAccent,
                            glow = motion.glow,
                            strokeWidth = 1.3.dp.toPx(),
                            strong = false,
                            radiusY = originDisc.ry,
                        )
                    }
                    if (mv.second != activePoint && mv.second !in targets) {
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
                            strokeWidth = 1.4.dp.toPx(),
                            strong = true,
                            radiusY = destDisc.ry,
                        )
                    }
                }
                targets.forEach { pt ->
                    val uv = uvOf(pt)
                    if (boardState.pieceAt(pt) != null) {
                        val capDisc = projectCueDisc(uv, worldRadius * 1.08f, restingTopY)
                        drawBoardFocus(
                            center = capDisc.center,
                            radius = capDisc.rx,
                            color = palette.checkAccent,
                            turn = motion.turn,
                            capture = true,
                            radiusY = capDisc.ry,
                        )
                    } else {
                        val dotDisc = projectCueDisc(uv, worldRadius * 0.34f, 0.003f)
                        drawPulsingDot(
                            center = dotDisc.center,
                            baseRadius = dotDisc.rx,
                            color = palette.selectionAccent.copy(alpha = 0.80f),
                            hint = motion.hint,
                            edgeColor = scheme.surface,
                            edgeWidth = 1.4.dp.toPx(),
                            baseRadiusY = dotDisc.ry,
                        )
                    }
                }
            }
            if (riverNotice.isNotBlank()) {
                GlassSurface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = ThemeCorners(999.dp),
                    style = GlassStyle.Dense,
                    color = MaterialTheme.colorScheme.errorContainer,
                    borderWidth = 0.dp,
                ) {
                    Text(
                        text = riverNotice,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}
