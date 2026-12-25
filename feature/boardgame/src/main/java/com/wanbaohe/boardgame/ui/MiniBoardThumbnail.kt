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

package com.wanbaohe.boardgame.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.model.BoardMaterialTheme
import com.wanbaohe.boardgame.model.rememberBoardPalette
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

/**
 * 零包体微缩棋盘快照：供棋谱库卡片左侧使用，一眼识别棋种与局面特征。
 */
@Composable
fun MiniBoardThumbnail(
    kind: BoardGameKind,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
    stones: String? = null,
    lines: Int = 9,
    fen: String? = null,
    seed: Int = 0,
) {
    val palette = rememberBoardPalette(kind, BoardMaterialTheme.CRAFT)
    Canvas(
        modifier = modifier
            .size(size)
            .clip(ThemeCorners(12.dp))
            .drawWithCache {
                val bgBrush = Brush.linearGradient(
                    colors = listOf(palette.surfacePrimary, palette.surfaceSecondary),
                    start = Offset.Zero,
                    end = Offset(this.size.width, this.size.height),
                )
                onDrawBehind {
                    drawRect(bgBrush)
                    val pad = this.size.minDimension * 0.12f
                    val inner = this.size.minDimension - pad * 2f
                    when (kind) {
                        BoardGameKind.CHESS -> {
                            val cell = inner / 8f
                            for (r in 0..7) {
                                for (c in 0..7) {
                                    if ((r + c) % 2 == 1) {
                                        drawRect(
                                            color = palette.surfaceSecondary,
                                            topLeft = Offset(pad + c * cell, pad + r * cell),
                                            size = Size(cell, cell),
                                        )
                                    }
                                }
                            }
                            if (!fen.isNullOrBlank()) {
                                val ranks = fen.substringBefore(' ').split('/')
                                ranks.take(8).forEachIndexed { r, row ->
                                    var c = 0
                                    row.forEach { ch ->
                                        if (ch.isDigit()) c += ch - '0'
                                        else if (c < 8) {
                                            val isWhite = ch.isUpperCase()
                                            val center = Offset(pad + (c + 0.5f) * cell, pad + (r + 0.5f) * cell)
                                            drawCircle(
                                                color = if (isWhite) palette.pieceLightFill else palette.pieceDarkFill,
                                                radius = cell * 0.36f,
                                                center = center,
                                            )
                                            drawCircle(
                                                color = if (isWhite) palette.pieceLightEdge else palette.pieceDarkEdge,
                                                radius = cell * 0.36f,
                                                center = center,
                                                style = Stroke(0.7f),
                                            )
                                            c++
                                        }
                                    }
                                }
                            } else {
                                // 优雅的残局意象微缩
                                val dots = listOf(
                                    Triple(4, 0, false), Triple(3, 1, false), Triple(5, 2, false), Triple(2, 3, false),
                                    Triple(4, 7, true), Triple(4, 4, true), Triple(2, 5, true), Triple(5, 6, true),
                                )
                                dots.forEach { (c, r, isWhite) ->
                                    val center = Offset(pad + (c + 0.5f) * cell, pad + (r + 0.5f) * cell)
                                    drawCircle(
                                        color = if (isWhite) palette.pieceLightFill else palette.pieceDarkFill,
                                        radius = cell * 0.36f,
                                        center = center,
                                    )
                                }
                            }
                        }

                        BoardGameKind.XIANGQI -> {
                            val vGap = inner / 8f
                            val hGap = inner / 9f
                            val lineCol = palette.gridLine
                            for (r in 0..9) {
                                val y = pad + r * hGap
                                drawLine(lineCol, Offset(pad, y), Offset(pad + inner, y), 0.7f)
                            }
                            for (c in 0..8) {
                                val x = pad + c * vGap
                                if (c == 0 || c == 8) {
                                    drawLine(lineCol, Offset(x, pad), Offset(x, pad + inner), 0.7f)
                                } else {
                                    drawLine(lineCol, Offset(x, pad), Offset(x, pad + 4 * hGap), 0.7f)
                                    drawLine(lineCol, Offset(x, pad + 5 * hGap), Offset(x, pad + inner), 0.7f)
                                }
                            }
                            if (!fen.isNullOrBlank()) {
                                val ranks = fen.substringBefore(' ').split('/')
                                ranks.take(10).forEachIndexed { r, row ->
                                    var c = 0
                                    row.forEach { ch ->
                                        if (ch.isDigit()) c += ch - '0'
                                        else if (c < 9) {
                                            val isRed = ch.isUpperCase()
                                            val center = Offset(pad + c * vGap, pad + r * hGap)
                                            drawCircle(palette.pieceLightFill, vGap * 0.44f, center)
                                            drawCircle(
                                                if (isRed) palette.redPieceInk else palette.blackPieceInk,
                                                vGap * 0.28f,
                                                center,
                                            )
                                            c++
                                        }
                                    }
                                }
                            } else {
                                val sample = listOf(
                                    Triple(4, 0, false), Triple(1, 2, false), Triple(7, 2, false), Triple(4, 3, false),
                                    Triple(4, 9, true), Triple(4, 7, true), Triple(2, 6, true), Triple(7, 7, true),
                                )
                                sample.forEach { (c, r, isRed) ->
                                    val center = Offset(pad + c * vGap, pad + r * hGap)
                                    drawCircle(palette.pieceLightFill, vGap * 0.46f, center)
                                    drawCircle(
                                        if (isRed) palette.redPieceInk else palette.blackPieceInk,
                                        vGap * 0.28f,
                                        center,
                                    )
                                }
                            }
                        }

                        BoardGameKind.WEIQI, BoardGameKind.GOMOKU -> {
                            val gridLines = if (!stones.isNullOrBlank()) lines.coerceIn(5, 19) else 7
                            val gap = inner / (gridLines - 1).coerceAtLeast(1)
                            val lineCol = palette.gridLine
                            for (i in 0 until gridLines) {
                                val d = pad + i * gap
                                drawLine(lineCol, Offset(pad, d), Offset(pad + inner, d), 0.7f)
                                drawLine(lineCol, Offset(d, pad), Offset(d, pad + inner), 0.7f)
                            }
                            if (!stones.isNullOrBlank() && stones.length == gridLines * gridLines) {
                                val r = (gap * 0.46f).coerceAtLeast(1.4f)
                                for (i in stones.indices) {
                                    val ch = stones[i]
                                    if (ch != 'B' && ch != 'W') continue
                                    val cx = pad + (i % gridLines) * gap
                                    val cy = pad + (i / gridLines) * gap
                                    drawCircle(
                                        if (ch == 'B') palette.pieceDarkFill else palette.pieceLightFill,
                                        r,
                                        Offset(cx, cy),
                                    )
                                }
                            } else {
                                val offset = (seed and 1)
                                val sample = if (kind == BoardGameKind.GOMOKU) {
                                    listOf(
                                        Triple(2, 2, true), Triple(3, 3, true), Triple(4, 4, true),
                                        Triple(3, 2, false), Triple(4, 3, false), Triple(2, 4, false),
                                    )
                                } else {
                                    listOf(
                                        Triple(1 + offset, 1, true), Triple(5, 2, false), Triple(2, 5, false),
                                        Triple(4, 4 + (offset xor 1), true), Triple(5, 5, true),
                                    )
                                }
                                sample.forEach { (c, r, isBlack) ->
                                    val cx = pad + c.coerceIn(0, gridLines - 1) * gap
                                    val cy = pad + r.coerceIn(0, gridLines - 1) * gap
                                    drawCircle(
                                        color = if (isBlack) palette.pieceDarkFill else palette.pieceLightFill,
                                        radius = gap * 0.44f,
                                        center = Offset(cx, cy),
                                    )
                                }
                            }
                        }
                    }
                    // Subtle wooden bezel hairline
                    drawRect(
                        color = palette.frameOuter.copy(alpha = 0.55f),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            },
    ) {}
}
