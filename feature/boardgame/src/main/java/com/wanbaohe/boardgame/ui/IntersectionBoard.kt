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

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.magnifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import kotlin.math.roundToInt

private const val STONE_RATIO = 0.93f

/** 逻辑坐标按行排列，绘制、触摸和键盘操作使用同一映射。 */
private class Grid(val lines: Int, width: Float, val flipped: Boolean, margin: Float) {
    val padding = boardPaddingForPieces(
        width / (2 * lines), width, width,
        lines - 1f, lines - 1f, STONE_RATIO, margin,
    )
    val gap = (width - padding * 2) / (lines - 1)
    val radius = gap * STONE_RATIO / 2
    val end = width - padding
    val stars = buildList {
        val edge = if (lines == 9) 2 else 3
        val mid = lines / 2
        val far = lines - 1 - edge
        for (y in intArrayOf(edge, mid, far)) for (x in intArrayOf(edge, mid, far)) {
            if (lines == 19 || (x == mid) == (y == mid)) add(y * lines + x)
        }
    }

    fun map(point: Int) = if (flipped) lines * lines - 1 - point else point

    fun center(index: Int): Offset {
        val display = map(index)
        return Offset(padding + display % lines * gap, padding + display / lines * gap)
    }

    fun hit(offset: Offset): Int? {
        if (gap <= 0f) return null
        val x = ((offset.x - padding) / gap).roundToInt()
        val y = ((offset.y - padding) / gap).roundToInt()
        return if (x in 0 until lines && y in 0 until lines) map(y * lines + x) else null
    }
}

private class Discs(val radius: Float) {
    private val shine = Offset(-radius * .3f, -radius * .35f)
    val black = Brush.radialGradient(listOf(Color.DarkGray, Color.Black), shine, radius * 1.5f)
    val white = Brush.radialGradient(listOf(Color.White, Color.LightGray), shine, radius * 1.5f)
}

private fun DrawScope.stone(discs: Discs, black: Boolean, center: Offset, flat: Boolean, alpha: Float = 1f) {
    val radius = discs.radius
    translate(center.x, center.y) {
        if (flat) drawCircle(if (black) Color.Black else Color.White, radius, Offset.Zero, alpha)
        else {
            drawCircle(Color.Black, radius, Offset(0f, radius * .10f), alpha * .17f)
            drawCircle(if (black) discs.black else discs.white, radius, Offset.Zero, alpha)
        }
        drawCircle(
            if (black) Color.Black else Color.Gray, radius, Offset.Zero,
            alpha, style = Stroke(minOf(1.dp.toPx(), radius * .10f)),
        )
    }
}

@Composable
fun StoneDisc(black: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize().drawWithCache {
        val discs = Discs(size.minDimension * .46f)
        onDrawBehind { stone(discs, black, center, false) }
    }) {}
}

/** 共享交点盘，'B'/'W' 为棋子，'.' 为空点。动态提示层和静态盘面分开绘制。 */
@Composable
fun IntersectionBoard(
    lines: Int,
    stones: String,
    onPoint: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    flipped: Boolean = false,
    last: Int? = null,
    selected: Int? = null,
    candidates: Set<Int> = emptySet(),
    winning: List<Int> = emptyList(),
    turn: Char? = null,
    drag: Boolean = false,
    dead: Set<Int> = emptySet(),
    territory: String? = null,
    moveNumbers: Map<Int, Int> = emptyMap(),
    forExport: Boolean = false,
    pointLabel: (Int) -> String = { "" + ('A' + it % lines) + (it / lines + 1) },
) {
    val callback by rememberUpdatedState(onPoint)
    val scheme = MaterialTheme.colorScheme
    val numberPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }
    SoundEffectOnInteraction(enabled = false) {
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val density = androidx.compose.ui.platform.LocalDensity.current.density
        val width = constraints.maxWidth
        if (width == 0) return@BoxWithConstraints
        val grid = remember(lines, width, flipped, density) { Grid(lines, width.toFloat(), flipped, density) }
        val discs = remember(grid) { Discs(grid.radius) }
        var finger by remember(grid, stones, drag, onPoint != null) { mutableStateOf<Int?>(null) }
        var focus by remember(grid) { mutableIntStateOf(lines * lines / 2) }
        var showFocus by remember(grid) { mutableStateOf(false) }
        val input = if (onPoint == null || forExport) Modifier else Modifier
            .semantics {
                stateDescription = pointLabel(focus)
                progressBarRangeInfo = ProgressBarRangeInfo(focus.toFloat(), 0f..stones.lastIndex.toFloat(), stones.lastIndex - 1)
                setProgress { focus = it.roundToInt().coerceIn(stones.indices); showFocus = true; true }
                onClick { callback?.invoke(focus); true }
            }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val p = grid.map(focus)
                when (event.key) {
                    Key.DirectionLeft -> if (p % lines > 0) focus = grid.map(p - 1)
                    Key.DirectionRight -> if (p % lines < lines - 1) focus = grid.map(p + 1)
                    Key.DirectionDown -> if (p + lines < stones.length) focus = grid.map(p + lines)
                    Key.DirectionUp -> if (p >= lines) focus = grid.map(p - lines)
                    Key.Enter, Key.DirectionCenter, Key.Spacebar -> callback?.invoke(focus)
                    else -> return@onKeyEvent false
                }
                showFocus = true
                true
            }.focusable()
            .pointerInput(grid, stones, drag) {
                if (!drag) detectTapGestures(
                    onPress = { offset ->
                        finger = grid.hit(offset)
                        try { tryAwaitRelease() } finally { finger = null }
                    },
                ) { offset ->
                    showFocus = false
                    grid.hit(offset)?.let { focus = it; callback?.invoke(it) }
                } else awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    showFocus = false
                    finger = grid.hit(down.position)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.singleOrNull() ?: break
                            if (change.id != down.id || change.isConsumed) break
                            finger = grid.hit(change.position)
                            change.consume()
                            if (!change.pressed) {
                                finger?.let { focus = it; callback?.invoke(it) }
                                break
                            }
                        }
                    } finally {
                        finger = null
                    }
                }
            }.then(if (drag) Modifier.magnifier(
                sourceCenter = { finger?.let(grid::center) ?: Offset.Unspecified }, zoom = 2f,
            ) else Modifier)
        GlassSurface(
            modifier = Modifier.fillMaxSize(),
            shape = BoardShape,
            style = if (forExport) GlassStyle.None else GlassStyle.Medium,
            color = if (forExport) scheme.surfaceContainer else Color.Unspecified,
        ) {
            Canvas(Modifier.fillMaxSize().then(input)) {
                with(grid) {
                    val stroke = if (forExport) 1.dp.toPx() else maxOf(1f, .65.dp.toPx())
                    val ink = scheme.onSurface.copy(alpha = if (forExport) .60f else .38f)
                    for (i in 0 until lines) {
                        val v = padding + i * gap
                        drawLine(ink, Offset(padding, v), Offset(end, v), stroke)
                        drawLine(ink, Offset(v, padding), Offset(v, end), stroke)
                    }
                    stars.forEach { drawCircle(scheme.onSurface, gap * .09f, center(it)) }
                    for (p in stones.indices) {
                        val at = center(p)
                        if (stones[p] != '.') stone(discs, stones[p] == 'B', at, forExport, if (p in dead) .32f else 1f)
                        val owner = territory?.get(p)
                        if (owner == 'B' || owner == 'W') {
                            val r = gap * .14f
                            drawRect(if (owner == 'B') Color.Black else Color.White, at - Offset(r, r), Size(2*r, 2*r))
                        }
                        if (p in dead) {
                            val d = radius * .52f
                            val cross = Offset(d, d)
                            drawLine(scheme.error, at - cross, at + cross, stroke * 2)
                            drawLine(scheme.error, at + Offset(d, -d), at + Offset(-d, d), stroke * 2)
                        } else if (stones[p] != '.') {
                            val number = moveNumbers[p]
                            if (number != null) {
                                numberPaint.color = (if (stones[p] == 'B') Color.White else Color.Black).toArgb()
                                numberPaint.textSize = radius * when {
                                    number >= 100 -> 0.86f
                                    number >= 10 -> 1.02f
                                    else -> 1.16f
                                }
                                val baseline = at.y - (numberPaint.descent() + numberPaint.ascent()) / 2f
                                drawContext.canvas.nativeCanvas.drawText(number.toString(), at.x, baseline, numberPaint)
                            }
                        }
                    }
                    if (selected != null) drawCircle(scheme.primary, radius * 1.12f, center(selected), style = Stroke(stroke * 2))
                    if (last != null && last in stones.indices && last !in dead && last !in moveNumbers) {
                        drawCircle(if (stones[last] == 'B') Color.White else Color.Black, radius * .28f, center(last))
                    }
                    if (winning.isNotEmpty()) {
                        drawLine(scheme.error, center(winning.first()), center(winning.last()), 3.dp.toPx(), StrokeCap.Round)
                        winning.forEach { drawCircle(scheme.error, radius, center(it), style = Stroke(2.dp.toPx())) }
                    }
                    if (forExport) candidates.forEach { drawCircle(scheme.primary, radius * .35f, center(it)) }
                }
            }
            if (!forExport && (last != null || candidates.isNotEmpty())) {
                val motion = rememberBoardCueMotion(last, selected)
                Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                    last?.takeIf { it in stones.indices }?.let {
                        drawMoveHalo(grid.center(it), grid.radius, scheme.onPrimaryContainer, motion.glow, 1.15.dp.toPx(), true)
                    }
                    candidates.forEach {
                        if (it != last) drawPulsingDot(grid.center(it), grid.radius * .38f, scheme.tertiaryContainer,
                            motion.hint, edgeColor = scheme.onTertiaryContainer, edgeWidth = 1.5.dp.toPx())
                    }
                }
            }
            if (!forExport && onPoint != null) {
                Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                    val p = finger ?: if (showFocus) focus else return@Canvas
                    val at = grid.center(p)
                    if (turn != null && stones[p] == '.') stone(discs, turn == 'B', at, false, .65f)
                    if (finger != null) {
                        drawLine(scheme.primary, Offset(grid.padding, at.y), Offset(grid.end, at.y), 1.dp.toPx())
                        drawLine(scheme.primary, Offset(at.x, grid.padding), Offset(at.x, grid.end), 1.dp.toPx())
                    }
                    drawBoardFocus(at, grid.gap * .5f, scheme.primary, 1f)
                }
            }
        }
    }
    }
}
