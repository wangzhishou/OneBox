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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.magnifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.model.BoardMaterialTheme
import com.wanbaohe.boardgame.model.BoardPalette
import com.wanbaohe.boardgame.model.rememberBoardPalette
import com.wanbaohe.boardgame.model.rememberBoardVisualConfig
import com.wanbaohe.core.ui.widget.glass.FrostedGlassPanel
import kotlin.math.roundToInt
import kotlin.math.sin

private const val STONE_RATIO = 0.93f

/** 逻辑坐标按行排列，绘制、触摸和键盘操作使用同一映射。 */
private class Grid(val lines: Int, width: Float, val flipped: Boolean, margin: Float) {
    val padding = boardPaddingForPieces(
        basePaddingPx = maxOf(width / (2f * lines), width * 0.048f),
        boardWidthPx = width,
        boardHeightPx = width,
        fileGaps = lines - 1f,
        rankGaps = lines - 1f,
        pieceRatio = STONE_RATIO,
        marginPx = margin,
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

private class Discs(val radius: Float, palette: BoardPalette) {
    private val shine = Offset(-radius * .32f, -radius * .36f)
    val black = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color(0xFF4F575E),
            0.22f to Color(0xFF2A2E33),
            0.78f to palette.pieceDarkFill,
            1.0f to Color(0xFF0E1012),
        ),
        center = shine,
        radius = radius * 1.55f,
    )
    val white = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color(0xFFFFFFFF),
            0.48f to palette.pieceLightFill,
            0.85f to Color(0xFFE5DFD2),
            1.0f to palette.pieceLightEdge,
        ),
        center = shine,
        radius = radius * 1.55f,
    )
    val blackRim = palette.pieceDarkEdge.copy(alpha = 0.55f)
    val whiteRim = palette.pieceLightEdge.copy(alpha = 0.65f)
}

private fun DrawScope.stone(
    discs: Discs,
    black: Boolean,
    center: Offset,
    flat: Boolean,
    alpha: Float = 1f,
    scale: Float = 1f,
) {
    val radius = discs.radius * scale
    translate(center.x, center.y) {
        if (flat) {
            drawCircle(if (black) Color(0xFF1A1D20) else Color(0xFFFAF6EE), radius, Offset.Zero, alpha)
            drawCircle(
                if (black) Color(0xFF0E1012) else Color(0xFF9F9686),
                radius,
                Offset.Zero,
                alpha,
                style = Stroke(minOf(1.dp.toPx(), radius * .10f)),
            )
        } else {
            // 柔和双层接触投影：偏右下环境光 + 紧贴底沿 AO
            drawCircle(Color.Black, radius * 1.03f, Offset(radius * .12f, radius * .17f), alpha * .22f)
            drawCircle(Color.Black, radius * 0.99f, Offset(radius * .04f, radius * .07f), alpha * .20f)
            drawCircle(if (black) discs.black else discs.white, radius, Offset.Zero, alpha)
            // 细微高光反光点（蛤碁石/云子光泽）
            drawCircle(
                color = Color.White,
                radius = radius * 0.24f,
                center = Offset(-radius * 0.30f, -radius * 0.32f),
                alpha = alpha * if (black) 0.14f else 0.42f,
            )
            // 边缘微弱次表面轮廓
            drawCircle(
                color = if (black) discs.blackRim else discs.whiteRim,
                radius = radius - 0.5f,
                center = Offset.Zero,
                alpha = alpha * 0.7f,
                style = Stroke(minOf(0.9.dp.toPx(), radius * .08f)),
            )
        }
    }
}

@Composable
fun StoneDisc(black: Boolean, modifier: Modifier = Modifier) {
    val palette = rememberBoardPalette(BoardGameKind.WEIQI, BoardMaterialTheme.CRAFT)
    Canvas(modifier.fillMaxSize().drawWithCache {
        val discs = Discs(size.minDimension * .46f, palette)
        onDrawBehind { stone(discs, black, center, false) }
    }) {}
}

/**
 * 共享交点盘（围棋 & 五子棋），支持实体名木/玄石/素宣/琉璃材质、
 * 落子微弹与声波涟漪、可配置 3D 外部叠加桥接。
 */
@Composable
fun IntersectionBoard(
    lines: Int,
    stones: String,
    onPoint: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    kind: BoardGameKind = BoardGameKind.WEIQI,
    themeOverride: BoardMaterialTheme? = null,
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
    ghostStones: Map<Int, Boolean> = emptyMap(),
    pointLabel: (Int) -> String = { "" + ('A' + it % lines) + (it / lines + 1) },
) {
    val callback by rememberUpdatedState(onPoint)
    val scheme = MaterialTheme.colorScheme
    val visualConfig = rememberBoardVisualConfig(kind)
    val activeTheme = themeOverride ?: visualConfig.theme
    val palette = rememberBoardPalette(kind, activeTheme, forExport = forExport)

    val numberPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }
    val coordPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    // 落子微弹缩放与触盘声波涟漪
    val dropAnim = remember { Animatable(1f) }
    LaunchedEffect(last) {
        if (!forExport && last != null) {
            dropAnim.snapTo(0f)
            dropAnim.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
        } else {
            dropAnim.snapTo(1f)
        }
    }

    SoundEffectOnInteraction(enabled = false) {
        if (!forExport) {
            GlIntersectionBoard(
                lines = lines,
                stones = stones,
                onPoint = callback,
                modifier = modifier,
                kind = kind,
                flipped = flipped,
                last = last,
                selected = selected,
                candidates = candidates,
                winning = winning,
                turn = turn,
                drag = drag,
                dead = dead,
                territory = territory,
                moveNumbers = moveNumbers,
                ghostStones = ghostStones,
                palette = palette,
                visualConfig = visualConfig,
                numberPaint = numberPaint,
                pointLabel = pointLabel,
            )
            return@SoundEffectOnInteraction
        }
        BoxWithConstraints(modifier.aspectRatio(1f)) {
            val density = androidx.compose.ui.platform.LocalDensity.current.density
            val width = constraints.maxWidth
            if (width == 0) return@BoxWithConstraints
            val grid = remember(lines, width, flipped, density) { Grid(lines, width.toFloat(), flipped, density * 2.5f) }
            val discs = remember(grid, palette) { Discs(grid.radius, palette) }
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
                }
                .focusable()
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
                }
                .then(
                    if (drag) Modifier.magnifier(
                        sourceCenter = { finger?.let(grid::center) ?: Offset.Unspecified }, zoom = 2f,
                    ) else Modifier,
                )

            val boardContainer: @Composable (@Composable () -> Unit) -> Unit = { inner ->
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
                                else Modifier.shadow(10.dp, BoardShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.28f)),
                            )
                            .clip(BoardShape)
                            .background(palette.surfacePrimary),
                    ) { inner() }
                }
            }

            boardContainer {
                // 静态底层：木纹底面 + 倒角外框 + 网格 + 星位 + 棋子
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .then(input),
                ) {
                    drawCraftBoardSurface(palette, forExport)
                    with(grid) {
                        val baseStroke = if (forExport) 1.dp.toPx() else maxOf(1.1f, .82.dp.toPx())
                        val outerStroke = baseStroke * 1.45f
                        val ink = palette.gridLine
                        // 内网格线
                        for (i in 0 until lines) {
                            val v = padding + i * gap
                            val sw = if (i == 0 || i == lines - 1) outerStroke else baseStroke
                            drawLine(ink, Offset(padding, v), Offset(end, v), sw)
                            drawLine(ink, Offset(v, padding), Offset(v, end), sw)
                        }
                        // 星位（含轻微高光感）
                        val starRadius = (gap * .105f).coerceIn(2.2f, 5.2f)
                        stars.forEach { starIdx ->
                            val sc = center(starIdx)
                            drawCircle(ink.copy(alpha = (ink.alpha + 0.18f).coerceAtMost(0.95f)), starRadius, sc)
                        }
                        // 极简边路坐标（仅空间充足且路数 <= 15 或宽屏时显示，保持呼吸克制）
                        if (padding >= 14.dp.toPx() && lines <= 15) {
                            coordPaint.color = palette.coordInk.copy(alpha = 0.62f).toArgb()
                            coordPaint.textSize = (padding * 0.34f).coerceIn(7f * density, 11f * density)
                            val fm = coordPaint.fontMetrics
                            val bottomY = size.height - padding * 0.42f - (fm.ascent + fm.descent) / 2f
                            for (i in 0 until lines) {
                                val x = padding + i * gap
                                val fileChar = ('A' + if (flipped) lines - 1 - i else i).toString()
                                drawContext.canvas.nativeCanvas.drawText(fileChar, x, bottomY, coordPaint)
                            }
                        }

                        // 首屏无子时的柔和起手意象（不干扰真实棋局）
                        if (ghostStones.isNotEmpty() && stones.all { it == '.' }) {
                            ghostStones.forEach { (pt, isBlack) ->
                                if (pt in stones.indices) {
                                    stone(discs, isBlack, center(pt), forExport, alpha = 0.34f)
                                }
                            }
                        }

                        // 真实棋子
                        for (p in stones.indices) {
                            val ch = stones[p]
                            if (ch != '.') {
                                val at = center(p)
                                val isLatest = !forExport && p == last
                                val dropT = if (isLatest) dropAnim.value else 1f
                                val stoneScale = if (isLatest) 1.12f - 0.12f * dropT else 1f
                                stone(
                                    discs = discs,
                                    black = ch == 'B',
                                    center = at,
                                    flat = forExport,
                                    alpha = if (p in dead) .32f else 1f,
                                    scale = stoneScale,
                                )
                            }
                            val at = center(p)
                            val owner = territory?.get(p)
                            if (owner == 'B' || owner == 'W') {
                                val r = gap * .15f
                                drawRoundRect(
                                    color = if (owner == 'B') palette.pieceDarkFill.copy(alpha = 0.86f) else palette.pieceLightFill.copy(alpha = 0.92f),
                                    topLeft = at - Offset(r, r),
                                    size = Size(2 * r, 2 * r),
                                    cornerRadius = CornerRadius(r * 0.35f, r * 0.35f),
                                )
                            }
                            if (p in dead) {
                                val d = radius * .48f
                                val cross = Offset(d, d)
                                drawLine(palette.checkAccent, at - cross, at + cross, baseStroke * 2.2f, StrokeCap.Round)
                                drawLine(palette.checkAccent, at + Offset(d, -d), at + Offset(-d, d), baseStroke * 2.2f, StrokeCap.Round)
                            } else if (ch != '.') {
                                val number = moveNumbers[p]
                                if (number != null) {
                                    numberPaint.color = (if (ch == 'B') Color(0xFFF6F2EA) else Color(0xFF1D2024)).toArgb()
                                    numberPaint.textSize = radius * when {
                                        number >= 100 -> 0.84f
                                        number >= 10 -> 1.00f
                                        else -> 1.14f
                                    }
                                    val baseline = at.y - (numberPaint.descent() + numberPaint.ascent()) / 2f
                                    drawContext.canvas.nativeCanvas.drawText(number.toString(), at.x, baseline, numberPaint)
                                }
                            }
                        }
                        if (selected != null) {
                            drawCircle(palette.selectionAccent, radius * 1.10f, center(selected), style = Stroke(baseStroke * 2.2f))
                        }
                        // 最后一手克制标记：细环
                        if (last != null && last in stones.indices && last !in dead && last !in moveNumbers) {
                            drawCircle(
                                color = palette.lastMoveAccent,
                                radius = radius * .36f,
                                center = center(last),
                                style = Stroke(width = maxOf(1.6.dp.toPx(), radius * 0.14f)),
                            )
                        }
                        // 五子连珠温润金丝光脉
                        if (winning.isNotEmpty()) {
                            drawLine(
                                color = palette.lastMoveAccent.copy(alpha = 0.36f),
                                start = center(winning.first()),
                                end = center(winning.last()),
                                strokeWidth = 7.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = palette.lastMoveAccent,
                                start = center(winning.first()),
                                end = center(winning.last()),
                                strokeWidth = 2.8.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            winning.forEach {
                                drawCircle(palette.lastMoveAccent, radius * 1.04f, center(it), style = Stroke(2.dp.toPx()))
                            }
                        }
                        if (forExport) candidates.forEach { drawCircle(palette.selectionAccent, radius * .35f, center(it)) }
                    }
                }

                // 动态提示层：落子声波涟漪 + 候选点呼吸
                if (!forExport && (last != null || candidates.isNotEmpty())) {
                    val motion = rememberBoardCueMotion(last, selected)
                    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                        last?.takeIf { it in stones.indices }?.let { idx ->
                            val c = grid.center(idx)
                            val ripT = dropAnim.value
                            if (ripT < 0.99f) {
                                val ripR = grid.radius * (1.0f + ripT * 1.35f)
                                val ripA = (1f - ripT) * (1f - ripT) * 0.55f
                                drawCircle(
                                    color = palette.lastMoveAccent.copy(alpha = ripA),
                                    radius = ripR,
                                    center = c,
                                    style = Stroke(width = 1.6.dp.toPx()),
                                )
                            }
                            drawMoveHalo(c, grid.radius, palette.lastMoveAccent, motion.glow, 1.25.dp.toPx(), true)
                        }
                        candidates.forEach {
                            if (it != last) {
                                drawPulsingDot(
                                    center = grid.center(it),
                                    baseRadius = grid.radius * .36f,
                                    color = scheme.tertiaryContainer,
                                    hint = motion.hint,
                                    edgeColor = scheme.onTertiaryContainer,
                                    edgeWidth = 1.5.dp.toPx(),
                                )
                            }
                        }
                    }
                }

                // 触控/键盘悬停准星层
                if (!forExport && onPoint != null) {
                    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
                        val p = finger ?: if (showFocus) focus else return@Canvas
                        val at = grid.center(p)
                        if (turn != null && stones[p] == '.') {
                            stone(discs, turn == 'B', at, false, .58f, scale = 1.04f)
                        }
                        if (finger != null) {
                            val guideColor = palette.selectionAccent.copy(alpha = 0.65f)
                            drawLine(guideColor, Offset(grid.padding, at.y), Offset(grid.end, at.y), 1.dp.toPx())
                            drawLine(guideColor, Offset(at.x, grid.padding), Offset(at.x, grid.end), 1.dp.toPx())
                        }
                        drawBoardFocus(at, grid.gap * .5f, palette.selectionAccent, 1f)
                    }
                }
            }
        }
    }
}

/**
 * 程序化名木/玄石/素宣盘面绘制：零贴图开销，带微弱顺木纹、顶部暖漫射光与倒角边框。
 */
fun DrawScope.drawCraftBoardSurface(palette: BoardPalette, forExport: Boolean) {
    if (palette.isTranslucentGlass && !forExport) return
    // 基础柔和漫射渐变（模拟左上自然漫射窗光）
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(palette.surfacePrimary, palette.surfaceSecondary),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height),
        ),
    )
    // 程序微木纹（仅木质/纸质主题，极克制不抢格线）
    if (palette.woodGrainStrength > 0.01f && !forExport) {
        val bands = 28
        val bandH = size.height / bands
        val grainTint = palette.frameOuter
        for (i in 0 until bands) {
            val wave = 0.5f + 0.5f * sin(i * 1.47f + sin(i * 0.43f) * 2.1f)
            val alpha = wave * palette.woodGrainStrength * 0.14f
            drawRect(
                color = grainTint.copy(alpha = alpha),
                topLeft = Offset(0f, i * bandH),
                size = Size(size.width, bandH * 0.62f),
            )
        }
    }
    // 顶部柔光高光带 + 底部温润暗角
    if (!forExport) {
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.09f),
                    0.22f to Color.Transparent,
                    0.82f to Color.Transparent,
                    1.0f to Color.Black.copy(alpha = 0.08f),
                ),
            ),
        )
    }
    // 精致器物倒角木框（外实内亮）
    val outerW = 3.2.dp.toPx()
    drawRoundRect(
        color = palette.frameOuter.copy(alpha = 0.72f),
        topLeft = Offset(outerW / 2f, outerW / 2f),
        size = Size(size.width - outerW, size.height - outerW),
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
        style = Stroke(width = outerW),
    )
    val bevelInset = outerW + 0.8.dp.toPx()
    drawRoundRect(
        color = palette.frameInnerBevel.copy(alpha = 0.45f),
        topLeft = Offset(bevelInset, bevelInset),
        size = Size(size.width - bevelInset * 2f, size.height - bevelInset * 2f),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
        style = Stroke(width = 0.8.dp.toPx()),
    )
}

private const val GL_INTERSECTION_PAD = 0.048f

@Composable
private fun GlIntersectionBoard(
    lines: Int,
    stones: String,
    onPoint: ((Int) -> Unit)?,
    modifier: Modifier,
    kind: BoardGameKind,
    flipped: Boolean,
    last: Int?,
    selected: Int?,
    candidates: Set<Int>,
    winning: List<Int>,
    turn: Char?,
    drag: Boolean,
    dead: Set<Int>,
    territory: String?,
    moveNumbers: Map<Int, Int>,
    ghostStones: Map<Int, Boolean>,
    palette: BoardPalette,
    visualConfig: com.wanbaohe.boardgame.model.BoardVisualConfig,
    numberPaint: Paint,
    pointLabel: (Int) -> String,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.42f
    val tiltRad = rememberAnimatedBoardTilt(visualConfig.viewMode)
    val depthFactor = rememberAnimatedBoardDepth(visualConfig.viewMode)
    val onPointLatest by rememberUpdatedState(onPoint)
    val span = 1f - GL_INTERSECTION_PAD * 2f
    val worldGap = (2f * span) / (lines - 1).coerceAtLeast(1)
    val worldRadius = worldGap * 0.48f

    fun mapIdx(idx: Int) = if (flipped) lines * lines - 1 - idx else idx
    fun uvOf(idx: Int): Offset {
        val d = mapIdx(idx)
        val col = d % lines
        val row = d / lines
        return Offset(
            GL_INTERSECTION_PAD + (col.toFloat() / (lines - 1)) * span,
            GL_INTERSECTION_PAD + (row.toFloat() / (lines - 1)) * span,
        )
    }

    val glPieces = remember(stones, ghostStones, flipped, lines, dead, selected, last, worldRadius) {
        buildList {
            if (ghostStones.isNotEmpty() && stones.all { it == '.' }) {
                ghostStones.forEach { (idx, isBlack) ->
                    if (idx in stones.indices) {
                        val uv = uvOf(idx)
                        add(GlPieceSpec(uv.x, uv.y, radius = worldRadius, side = if (isBlack) 0 else 1, alpha = 0.90f))
                    }
                }
            } else {
                for (p in stones.indices) {
                    val ch = stones[p]
                    if (ch == '.') continue
                    val uv = uvOf(p)
                    add(
                        GlPieceSpec(
                            u = uv.x,
                            v = uv.y,
                            lift = if (p == selected) 0.055f else 0f,
                            radius = worldRadius,
                            side = if (ch == 'B') 0 else 1,
                            alpha = if (p in dead) 0.34f else 1f,
                            selected = p == selected,
                            isLastMove = p == last,
                        ),
                    )
                }
            }
        }
    }

    var impactSeq by remember { mutableIntStateOf(0) }
    var lastImpact by remember { mutableStateOf<GlImpactEvent?>(null) }
    var prevLast by remember { mutableStateOf(last) }
    LaunchedEffect(last) {
        if (last != null && last != prevLast && last in stones.indices) {
            val uv = uvOf(last)
            impactSeq += 1
            lastImpact = GlImpactEvent(impactSeq, uv.x, uv.y, isAlert = false, playAudio = false, soundProfile = 1)
        }
        prevLast = last
    }

    val winLine = remember(winning, flipped, lines) {
        if (winning.size >= 2) uvOf(winning.first()) to uvOf(winning.last()) else null
    }

    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val viewportAspect = w / h
        var finger by remember(lines, stones, drag, onPoint != null) { mutableStateOf<Int?>(null) }
        var focus by remember(lines) { mutableIntStateOf(lines * lines / 2) }
        var showFocus by remember(lines) { mutableStateOf(false) }

        fun hitPoint(offset: Offset): Int? {
            val uv = BoardCameraProjection.screenToBoardUv(
                nx = offset.x / w,
                ny = offset.y / h,
                viewportAspect = viewportAspect,
                boardAspect = 1f,
                tiltRad = tiltRad,
            ) ?: return null
            val col = (((uv.x - GL_INTERSECTION_PAD) / span) * (lines - 1)).roundToInt()
            val row = (((uv.y - GL_INTERSECTION_PAD) / span) * (lines - 1)).roundToInt()
            return if (col in 0 until lines && row in 0 until lines) mapIdx(row * lines + col) else null
        }

        fun screenCenter(idx: Int, worldY: Float = 0.003f): Offset {
            val uv = uvOf(idx)
            val norm = BoardCameraProjection.boardUvToScreen(uv.x, uv.y, viewportAspect, 1f, tiltRad, worldY = worldY)
            return Offset(norm.x * w, norm.y * h)
        }

        fun projectCueDisc(idx: Int, radiusWorld: Float, worldY: Float): BoardCameraProjection.ProjectedDisc {
            val uv = uvOf(idx)
            return BoardCameraProjection.projectBoardDisc(
                u = uv.x,
                v = uv.y,
                worldRadius = radiusWorld,
                widthPx = w,
                heightPx = h,
                boardAspect = 1f,
                tiltRad = tiltRad,
                worldY = worldY,
            )
        }

        val input = if (onPoint == null) Modifier else Modifier
            .semantics {
                stateDescription = pointLabel(focus)
                progressBarRangeInfo = ProgressBarRangeInfo(focus.toFloat(), 0f..stones.lastIndex.toFloat(), stones.lastIndex - 1)
                setProgress { focus = it.roundToInt().coerceIn(stones.indices); showFocus = true; true }
                onClick { onPointLatest?.invoke(focus); true }
            }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val p = mapIdx(focus)
                when (event.key) {
                    Key.DirectionLeft -> if (p % lines > 0) focus = mapIdx(p - 1)
                    Key.DirectionRight -> if (p % lines < lines - 1) focus = mapIdx(p + 1)
                    Key.DirectionDown -> if (p + lines < stones.length) focus = mapIdx(p + lines)
                    Key.DirectionUp -> if (p >= lines) focus = mapIdx(p - lines)
                    Key.Enter, Key.DirectionCenter, Key.Spacebar -> onPointLatest?.invoke(focus)
                    else -> return@onKeyEvent false
                }
                showFocus = true
                true
            }
            .focusable()
            .pointerInput(lines, stones, drag, tiltRad, w, h, flipped) {
                if (!drag) detectTapGestures(
                    onPress = { offset ->
                        finger = hitPoint(offset)
                        try { tryAwaitRelease() } finally { finger = null }
                    },
                ) { offset ->
                    showFocus = false
                    hitPoint(offset)?.let { focus = it; onPointLatest?.invoke(it) }
                } else awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    showFocus = false
                    finger = hitPoint(down.position)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.singleOrNull() ?: break
                            if (change.id != down.id || change.isConsumed) break
                            finger = hitPoint(change.position)
                            change.consume()
                            if (!change.pressed) {
                                finger?.let { focus = it; onPointLatest?.invoke(it) }
                                break
                            }
                        }
                    } finally {
                        finger = null
                    }
                }
            }
            .then(
                if (drag) Modifier.magnifier(
                    sourceCenter = { finger?.let { screenCenter(it) } ?: Offset.Unspecified },
                    zoom = 2f,
                ) else Modifier,
            )

        val motion = rememberBoardCueMotion(last, selected)
        val approxCellPx = (w * span) / (lines - 1).coerceAtLeast(1)
        val hoverDiscs = remember(approxCellPx, palette) { Discs(approxCellPx * 0.44f, palette) }
        GlBoardGameStage(
            kind = kind,
            gridCols = lines,
            gridRows = lines,
            boardAspect = 1f,
            flipped = flipped,
            palette = palette,
            isDark = isDark,
            visualConfig = visualConfig,
            pieces = glPieces,
            modifier = Modifier.fillMaxSize(),
            tiltRad = tiltRad,
            depthFactor = depthFactor,
            impactEvent = lastImpact,
            winningLine = winLine,
        ) {
            Canvas(Modifier.fillMaxSize().then(input)) {
                val restingTopY = BoardCameraProjection.pieceTopY(
                    kind = kind,
                    worldRadius = worldRadius,
                    lift = 0f,
                    selected = false,
                    depthFactor = depthFactor,
                )

                if (selected != null && selected in stones.indices) {
                    val isOccupied = stones[selected] != '.'
                    val selY = if (isOccupied) {
                        BoardCameraProjection.pieceTopY(
                            kind = kind,
                            worldRadius = worldRadius,
                            lift = 0.055f,
                            selected = true,
                            depthFactor = depthFactor,
                        )
                    } else 0.003f
                    val selDisc = projectCueDisc(selected, worldRadius * 1.10f, selY)
                    drawBoardFocus(
                        center = selDisc.center,
                        radius = selDisc.rx,
                        color = palette.selectionAccent,
                        turn = motion.turn,
                        radiusY = selDisc.ry,
                    )
                }

                if (last != null && last in stones.indices && last !in dead && last !in moveNumbers) {
                    val lastY = if (stones[last] != '.') restingTopY else 0.003f
                    val innerDisc = projectCueDisc(last, worldRadius * 0.36f, lastY)
                    drawOval(
                        color = palette.lastMoveAccent,
                        topLeft = Offset(innerDisc.center.x - innerDisc.rx, innerDisc.center.y - innerDisc.ry),
                        size = Size(innerDisc.rx * 2f, innerDisc.ry * 2f),
                        style = Stroke(width = maxOf(1.6.dp.toPx(), innerDisc.rx * 0.36f)),
                    )
                    val outerDisc = projectCueDisc(last, worldRadius * 1.02f, lastY)
                    drawMoveHalo(
                        center = outerDisc.center,
                        radius = outerDisc.rx,
                        color = palette.lastMoveAccent,
                        glow = motion.glow,
                        strokeWidth = 1.25.dp.toPx(),
                        strong = true,
                        radiusY = outerDisc.ry,
                    )
                }

                candidates.forEach { idx ->
                    if (idx != last) {
                        val dotDisc = projectCueDisc(idx, worldRadius * 0.34f, 0.003f)
                        drawPulsingDot(
                            center = dotDisc.center,
                            baseRadius = dotDisc.rx,
                            color = scheme.tertiaryContainer,
                            hint = motion.hint,
                            edgeColor = scheme.onTertiaryContainer,
                            edgeWidth = 1.4.dp.toPx(),
                            baseRadiusY = dotDisc.ry,
                        )
                    }
                }

                if (territory != null || dead.isNotEmpty() || moveNumbers.isNotEmpty()) {
                    for (p in stones.indices) {
                        val hasStone = stones[p] != '.'
                        val atY = if (hasStone) restingTopY else 0.003f
                        val owner = territory?.getOrNull(p)
                        if (owner == 'B' || owner == 'W') {
                            val tDisc = projectCueDisc(p, worldRadius * 0.32f, atY)
                            drawRoundRect(
                                color = if (owner == 'B') palette.pieceDarkFill.copy(alpha = 0.88f) else palette.pieceLightFill.copy(alpha = 0.92f),
                                topLeft = Offset(tDisc.center.x - tDisc.rx, tDisc.center.y - tDisc.ry),
                                size = Size(tDisc.rx * 2f, tDisc.ry * 2f),
                                cornerRadius = CornerRadius(tDisc.rx * 0.35f, tDisc.ry * 0.35f),
                            )
                        }
                        if (p in dead) {
                            val dDisc = projectCueDisc(p, worldRadius * 0.48f, atY)
                            drawLine(
                                palette.checkAccent,
                                Offset(dDisc.center.x - dDisc.rx, dDisc.center.y - dDisc.ry),
                                Offset(dDisc.center.x + dDisc.rx, dDisc.center.y + dDisc.ry),
                                2.dp.toPx(),
                                StrokeCap.Round,
                            )
                            drawLine(
                                palette.checkAccent,
                                Offset(dDisc.center.x + dDisc.rx, dDisc.center.y - dDisc.ry),
                                Offset(dDisc.center.x - dDisc.rx, dDisc.center.y + dDisc.ry),
                                2.dp.toPx(),
                                StrokeCap.Round,
                            )
                        } else if (hasStone) {
                            val num = moveNumbers[p]
                            if (num != null) {
                                val nDisc = projectCueDisc(p, worldRadius, restingTopY)
                                numberPaint.color = (if (stones[p] == 'B') Color(0xFFF6F2EA) else Color(0xFF1A1D21)).toArgb()
                                numberPaint.textSize = minOf(nDisc.rx, nDisc.ry) * if (num >= 100) 0.80f else 1.04f
                                val baseline = nDisc.center.y - (numberPaint.descent() + numberPaint.ascent()) / 2f
                                drawContext.canvas.nativeCanvas.drawText(num.toString(), nDisc.center.x, baseline, numberPaint)
                            }
                        }
                    }
                }

                val activeHover = finger ?: if (showFocus) focus else null
                if (activeHover != null && onPointLatest != null) {
                    val hoverY = if (activeHover in stones.indices && stones[activeHover] != '.') restingTopY else 0.003f
                    val hoverDisc = projectCueDisc(activeHover, worldRadius * 1.05f, hoverY)
                    if (finger != null) {
                        val disp = mapIdx(activeHover)
                        val row = disp / lines
                        val col = disp % lines
                        val rowStart = screenCenter(mapIdx(row * lines))
                        val rowEnd = screenCenter(mapIdx(row * lines + lines - 1))
                        val colStart = screenCenter(mapIdx(col))
                        val colEnd = screenCenter(mapIdx((lines - 1) * lines + col))
                        val guideColor = palette.selectionAccent.copy(alpha = 0.65f)
                        drawLine(guideColor, rowStart, rowEnd, 1.dp.toPx())
                        drawLine(guideColor, colStart, colEnd, 1.dp.toPx())
                    }
                    if (turn != null && activeHover in stones.indices && stones[activeHover] == '.') {
                        stone(hoverDiscs, turn == 'B', hoverDisc.center, false, alpha = 0.58f, scale = 1.04f)
                    }
                    drawBoardFocus(
                        center = hoverDisc.center,
                        radius = hoverDisc.rx,
                        color = palette.selectionAccent,
                        turn = 1f,
                        radiusY = hoverDisc.ry,
                    )
                }
            }
        }
    }
}
