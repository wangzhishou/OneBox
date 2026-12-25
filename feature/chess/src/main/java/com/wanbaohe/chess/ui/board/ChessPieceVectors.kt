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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanbaohe.chess.domain.model.Piece
import com.wanbaohe.chess.domain.model.PieceType
import com.wanbaohe.chess.domain.model.Side

/**
 * 纯矢量 Staunton 国际象棋棋子绘制（45×45 标准坐标空间，零 PNG 位图、零系统 Unicode 字形依赖）。
 * - 白子：温润象牙白渐变 + 焦糖棕精雕轮廓 + 柔和底座投影；
 * - 黑子：深沉乌木炭黑渐变 + 丝缎暖灰高光勾线 + 细腻立体光泽。
 */
internal fun DrawScope.drawStauntonPiece(
    piece: Piece,
    topLeft: Offset,
    cellSize: Float,
    forExport: Boolean = false,
    elevationScale: Float = 1f,
) {
    val isWhite = piece.side == Side.WHITE
    val scale = (cellSize * 0.88f) / 45f * elevationScale
    val padX = (cellSize - 45f * scale) / 2f
    val padY = (cellSize - 45f * scale) / 2f

    val bodyBrush = if (isWhite) {
        Brush.linearGradient(
            colors = listOf(Color(0xFFFFFDF8), Color(0xFFF3E9D6), Color(0xFFDFCFB4)),
            start = Offset(10f, 6f),
            end = Offset(38f, 42f),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFF47423E), Color(0xFF262321), Color(0xFF141211)),
            start = Offset(10f, 6f),
            end = Offset(38f, 42f),
        )
    }
    val outlineColor = if (isWhite) Color(0xFF3E3024) else Color(0xFF12100E)
    val detailColor = if (isWhite) Color(0xFF4B3A2C) else Color(0xFFD7CBBA)
    val strokeW = if (isWhite) 1.55f else 1.35f

    withTransform({
        translate(left = topLeft.x + padX, top = topLeft.y + padY)
        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
    }) {
        // 底座柔和接触阴影
        if (!forExport) {
            drawOval(
                color = Color.Black.copy(alpha = 0.24f),
                topLeft = Offset(7.5f, 36.5f),
                size = Size(30f, 6.2f),
            )
        }
        when (piece.type) {
            PieceType.PAWN -> drawPawn(bodyBrush, outlineColor, detailColor, strokeW, isWhite)
            PieceType.ROOK -> drawRook(bodyBrush, outlineColor, detailColor, strokeW, isWhite)
            PieceType.KNIGHT -> drawKnight(bodyBrush, outlineColor, detailColor, strokeW, isWhite)
            PieceType.BISHOP -> drawBishop(bodyBrush, outlineColor, detailColor, strokeW, isWhite)
            PieceType.QUEEN -> drawQueen(bodyBrush, outlineColor, detailColor, strokeW, isWhite)
            PieceType.KING -> drawKing(bodyBrush, outlineColor, detailColor, strokeW, isWhite)
        }
    }
}

@Composable
fun StauntonPieceGlyph(
    piece: Piece,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        drawStauntonPiece(
            piece = piece,
            topLeft = Offset.Zero,
            cellSize = this.size.minDimension,
            forExport = false,
        )
    }
}

private fun DrawScope.strokeStyle(width: Float) =
    Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.drawPawn(fill: Brush, outline: Color, detail: Color, sw: Float, isWhite: Boolean) {
    val body = Path().apply {
        moveTo(12f, 39.5f)
        lineTo(33f, 39.5f)
        cubicTo(33f, 35.5f, 30.2f, 33.2f, 27.6f, 32f)
        cubicTo(26.5f, 28.5f, 25.8f, 25f, 26.8f, 22.5f)
        lineTo(18.2f, 22.5f)
        cubicTo(19.2f, 25f, 18.5f, 28.5f, 17.4f, 32f)
        cubicTo(14.8f, 33.2f, 12f, 35.5f, 12f, 39.5f)
        close()
    }
    drawPath(body, fill, style = Fill)
    drawPath(body, outline, style = strokeStyle(sw))

    // 颈环
    drawRoundRect(
        brush = fill,
        topLeft = Offset(16.2f, 20.4f),
        size = Size(12.6f, 3.0f),
        cornerRadius = CornerRadius(1.5f, 1.5f),
    )
    drawRoundRect(
        color = outline,
        topLeft = Offset(16.2f, 20.4f),
        size = Size(12.6f, 3.0f),
        cornerRadius = CornerRadius(1.5f, 1.5f),
        style = strokeStyle(sw * 0.85f),
    )

    // 球首
    drawCircle(brush = fill, radius = 5.4f, center = Offset(22.5f, 15.2f))
    drawCircle(color = outline, radius = 5.4f, center = Offset(22.5f, 15.2f), style = strokeStyle(sw))

    // 精致雕刻底线 & 柔光
    drawLine(detail.copy(alpha = if (isWhite) 0.55f else 0.72f), Offset(14.5f, 36.2f), Offset(30.5f, 36.2f), 1.1f, StrokeCap.Round)
    drawCircle(Color.White.copy(alpha = if (isWhite) 0.45f else 0.16f), 1.5f, Offset(20.6f, 13.4f))
}

private fun DrawScope.drawRook(fill: Brush, outline: Color, detail: Color, sw: Float, isWhite: Boolean) {
    val turret = Path().apply {
        moveTo(10.5f, 39.5f)
        lineTo(34.5f, 39.5f)
        lineTo(34.5f, 36.2f)
        lineTo(31.5f, 33.5f)
        lineTo(30.2f, 18.5f)
        lineTo(33.2f, 15.8f)
        lineTo(33.2f, 9.5f)
        lineTo(28.5f, 9.5f)
        lineTo(28.5f, 12.6f)
        lineTo(25.1f, 12.6f)
        lineTo(25.1f, 9.5f)
        lineTo(19.9f, 9.5f)
        lineTo(19.9f, 12.6f)
        lineTo(16.5f, 12.6f)
        lineTo(16.5f, 9.5f)
        lineTo(11.8f, 9.5f)
        lineTo(11.8f, 15.8f)
        lineTo(14.8f, 18.5f)
        lineTo(13.5f, 33.5f)
        lineTo(10.5f, 36.2f)
        close()
    }
    drawPath(turret, fill, style = Fill)
    drawPath(turret, outline, style = strokeStyle(sw))

    val accent = detail.copy(alpha = if (isWhite) 0.6f else 0.78f)
    drawLine(accent, Offset(12.6f, 15.8f), Offset(32.4f, 15.8f), 1.15f, StrokeCap.Round)
    drawLine(accent, Offset(15.2f, 18.7f), Offset(29.8f, 18.7f), 1.05f, StrokeCap.Round)
    drawLine(accent, Offset(14.0f, 33.5f), Offset(31.0f, 33.5f), 1.15f, StrokeCap.Round)
    drawLine(accent, Offset(11.8f, 36.4f), Offset(33.2f, 36.4f), 1.1f, StrokeCap.Round)
}

private fun DrawScope.drawKnight(fill: Brush, outline: Color, detail: Color, sw: Float, isWhite: Boolean) {
    val horse = Path().apply {
        moveTo(11.5f, 39.5f)
        lineTo(34.5f, 39.5f)
        lineTo(34.5f, 36.2f)
        cubicTo(34.2f, 29.5f, 33.6f, 19.8f, 29.2f, 14.0f)
        cubicTo(27.0f, 11.1f, 23.6f, 9.6f, 21.0f, 9.6f)
        // 尖耳
        lineTo(18.6f, 6.8f)
        lineTo(16.8f, 10.6f)
        // 马额与鼻梁
        cubicTo(14.2f, 12.2f, 11.4f, 16.2f, 10.0f, 20.5f)
        cubicTo(9.4f, 22.4f, 10.7f, 24.4f, 12.8f, 24.2f)
        cubicTo(14.8f, 24.0f, 16.7f, 22.6f, 18.4f, 21.2f)
        // 喉部与前胸曲线
        cubicTo(19.6f, 22.4f, 18.4f, 25.8f, 15.2f, 28.6f)
        cubicTo(12.8f, 30.8f, 11.5f, 33.5f, 11.5f, 36.2f)
        close()
    }
    drawPath(horse, fill, style = Fill)
    drawPath(horse, outline, style = strokeStyle(sw))

    // 鬃毛雕刻弧线 & 马眼
    val accent = detail.copy(alpha = if (isWhite) 0.65f else 0.80f)
    val mane = Path().apply {
        moveTo(22.4f, 12.4f)
        cubicTo(26.8f, 14.2f, 29.6f, 20.5f, 30.4f, 33.2f)
    }
    drawPath(mane, accent, style = strokeStyle(1.15f))
    drawCircle(accent, 1.35f, Offset(15.5f, 15.2f))
    drawLine(accent, Offset(12.8f, 36.2f), Offset(33.2f, 36.2f), 1.15f, StrokeCap.Round)
}

private fun DrawScope.drawBishop(fill: Brush, outline: Color, detail: Color, sw: Float, isWhite: Boolean) {
    // 顶部宝珠
    drawCircle(fill, 2.3f, Offset(22.5f, 8.0f))
    drawCircle(outline, 2.3f, Offset(22.5f, 8.0f), style = strokeStyle(sw * 0.9f))

    val mitre = Path().apply {
        moveTo(16.2f, 31.2f)
        cubicTo(12.8f, 26.2f, 13.0f, 16.8f, 22.5f, 10.6f)
        cubicTo(32.0f, 16.8f, 32.2f, 26.2f, 28.8f, 31.2f)
        close()
    }
    drawPath(mitre, fill, style = Fill)
    drawPath(mitre, outline, style = strokeStyle(sw))

    // 底座
    val base = Path().apply {
        moveTo(10.5f, 39.5f)
        lineTo(34.5f, 39.5f)
        cubicTo(34.0f, 35.8f, 31.6f, 33.5f, 28.8f, 32.0f)
        lineTo(16.2f, 32.0f)
        cubicTo(13.4f, 33.5f, 11.0f, 35.8f, 10.5f, 39.5f)
        close()
    }
    drawPath(base, fill, style = Fill)
    drawPath(base, outline, style = strokeStyle(sw))

    // 主教冠经典十字刻纹与飘带基线
    val accent = detail.copy(alpha = if (isWhite) 0.72f else 0.85f)
    drawLine(accent, Offset(22.5f, 15.4f), Offset(22.5f, 23.2f), 1.35f, StrokeCap.Round)
    drawLine(accent, Offset(19.0f, 19.0f), Offset(26.0f, 19.0f), 1.35f, StrokeCap.Round)
    drawLine(accent, Offset(16.8f, 28.4f), Offset(28.2f, 28.4f), 1.15f, StrokeCap.Round)
    drawLine(accent, Offset(13.0f, 36.5f), Offset(32.0f, 36.5f), 1.15f, StrokeCap.Round)
}

private fun DrawScope.drawQueen(fill: Brush, outline: Color, detail: Color, sw: Float, isWhite: Boolean) {
    val crown = Path().apply {
        moveTo(11.5f, 39.5f)
        lineTo(33.5f, 39.5f)
        lineTo(33.5f, 36.0f)
        lineTo(31.6f, 32.5f)
        lineTo(36.8f, 14.5f)
        lineTo(29.8f, 23.0f)
        lineTo(29.5f, 11.8f)
        lineTo(24.8f, 21.5f)
        lineTo(22.5f, 10.2f)
        lineTo(20.2f, 21.5f)
        lineTo(15.5f, 11.8f)
        lineTo(15.2f, 23.0f)
        lineTo(8.2f, 14.5f)
        lineTo(13.4f, 32.5f)
        lineTo(11.5f, 36.0f)
        close()
    }
    drawPath(crown, fill, style = Fill)
    drawPath(crown, outline, style = strokeStyle(sw))

    // 冠顶 5 枚圆珠
    listOf(
        Offset(8.0f, 13.0f),
        Offset(15.2f, 10.4f),
        Offset(22.5f, 8.8f),
        Offset(29.8f, 10.4f),
        Offset(37.0f, 13.0f),
    ).forEach { pt ->
        drawCircle(fill, 2.0f, pt)
        drawCircle(outline, 2.0f, pt, style = strokeStyle(sw * 0.85f))
    }

    val accent = detail.copy(alpha = if (isWhite) 0.65f else 0.82f)
    drawLine(accent, Offset(14.0f, 32.5f), Offset(31.0f, 32.5f), 1.2f, StrokeCap.Round)
    drawLine(accent, Offset(12.8f, 36.2f), Offset(32.2f, 36.2f), 1.15f, StrokeCap.Round)
}

private fun DrawScope.drawKing(fill: Brush, outline: Color, detail: Color, sw: Float, isWhite: Boolean) {
    // 顶部王冠十字架
    drawLine(outline, Offset(22.5f, 5.2f), Offset(22.5f, 12.6f), 2.1f, StrokeCap.Round)
    drawLine(outline, Offset(19.2f, 8.0f), Offset(25.8f, 8.0f), 2.1f, StrokeCap.Round)
    if (!isWhite) {
        drawLine(detail.copy(alpha = 0.78f), Offset(22.5f, 5.8f), Offset(22.5f, 11.8f), 0.9f, StrokeCap.Round)
        drawLine(detail.copy(alpha = 0.78f), Offset(19.8f, 8.0f), Offset(25.2f, 8.0f), 0.9f, StrokeCap.Round)
    }

    // 中央王冠瓣 + 两侧优雅弧冠
    val crown = Path().apply {
        moveTo(12.5f, 32.5f)
        cubicTo(8.0f, 26.8f, 7.6f, 18.2f, 13.8f, 15.8f)
        cubicTo(17.5f, 14.4f, 20.6f, 16.5f, 22.5f, 19.6f)
        cubicTo(24.4f, 16.5f, 27.5f, 14.4f, 31.2f, 15.8f)
        cubicTo(37.4f, 18.2f, 37.0f, 26.8f, 32.5f, 32.5f)
        close()
    }
    drawPath(crown, fill, style = Fill)
    drawPath(crown, outline, style = strokeStyle(sw))

    // 中央冠心
    val centerCrest = Path().apply {
        moveTo(19.2f, 19.6f)
        cubicTo(19.2f, 14.5f, 21.0f, 12.4f, 22.5f, 12.4f)
        cubicTo(24.0f, 12.4f, 25.8f, 14.5f, 25.8f, 19.6f)
        close()
    }
    drawPath(centerCrest, fill, style = Fill)
    drawPath(centerCrest, outline, style = strokeStyle(sw * 0.9f))

    // 底座
    val base = Path().apply {
        moveTo(11.2f, 39.5f)
        lineTo(33.8f, 39.5f)
        lineTo(33.8f, 35.8f)
        lineTo(32.0f, 32.5f)
        lineTo(13.0f, 32.5f)
        lineTo(11.2f, 35.8f)
        close()
    }
    drawPath(base, fill, style = Fill)
    drawPath(base, outline, style = strokeStyle(sw))

    val accent = detail.copy(alpha = if (isWhite) 0.65f else 0.82f)
    drawLine(accent, Offset(22.5f, 19.8f), Offset(22.5f, 31.2f), 1.15f, StrokeCap.Round)
    drawLine(accent, Offset(13.5f, 32.5f), Offset(31.5f, 32.5f), 1.2f, StrokeCap.Round)
    drawLine(accent, Offset(12.4f, 36.2f), Offset(32.6f, 36.2f), 1.15f, StrokeCap.Round)
}
