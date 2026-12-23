package com.wanbaohe.periodic

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin
import com.wanbaohe.core.interfaces.chemistry.Element
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.min

private const val ROWS = 9.38f
private val Element.column get() = when {
    group != 0 -> group - 1
    period == 6 -> number - 55
    else -> number - 87
}
private val Element.row get() = if (group == 0) period + 1.38f else period - 1f

@Stable
internal class TableCamera(private val scope: CoroutineScope) {
    private var size by mutableStateOf(IntSize.Zero)
    private var scale by mutableFloatStateOf(1f)
    private var pan by mutableStateOf(Offset.Zero)
    private var travel: Job? = null
    private var margin by mutableFloatStateOf(0f)
    private val center get() = Offset((size.width + margin) / 2, (size.height + margin) / 2)
    private val width get() = size.width - margin
    private val height get() = size.height - margin
    private val base get() = min(width / 18, height / (ROWS * 1.07f)).coerceAtLeast(1f)
    private val aspect get() = (height / ROWS / base).coerceIn(1.07f, 1.86f)
    val zoom get() = scale
    val cell get() = base * scale
    val step get() = cell * aspect
    val left get() = center.x + pan.x - 9 * cell
    val top get() = center.y + pan.y - ROWS * step / 2
    val axis get() = margin

    fun resize(newSize: IntSize, inset: Float) {
        travel?.cancel()
        size = newSize
        margin = inset
        move(scale, pan)
    }

    private fun move(zoom: Float, delta: Offset) {
        scale = zoom
        val maxX = ((18 * cell - width) / 2).coerceAtLeast(0f)
        val maxY = ((ROWS * step - height) / 2).coerceAtLeast(0f)
        pan = Offset(delta.x.coerceIn(-maxX, maxX), delta.y.coerceIn(-maxY, maxY))
    }

    fun transform(point: Offset, shift: Offset, factor: Float) {
        travel?.cancel()
        val next = (scale * factor).coerceIn(1f, 5f)
        val anchor = point - center
        move(next, anchor + shift - (anchor - pan) * (next / scale))
    }

    private fun fly(zoom: Float, destination: Offset) {
        travel?.cancel()
        val from = pan
        val start = scale
        // componentScope 只有 Dispatchers.Main,缺少 animate 所需的 MonotonicFrameClock,须切到 Compose 的 UI 调度器
        travel = scope.launch(AndroidUiDispatcher.Main) {
            animate(0f, 1f, animationSpec = tween(320)) { t, _ ->
                move(start + (zoom - start) * t, from + (destination - from) * t)
            }
        }
    }

    fun overview() = fly(1f, Offset.Zero)

    fun focus(element: Element, zoom: Float = 2.4f) {
        fly(zoom, Offset(8.5f - element.column, (ROWS / 2 - element.row - 0.5f) * aspect) * (base * zoom))
    }

    fun toggle(point: Offset) {
        if (scale > 1.2f) overview() else fly(2.6f, (center + pan - point) * (2.6f / scale))
    }
}

internal data class Highlight(val family: Int = 0, val group: Int = 0, val period: Int = 0) {
    fun matches(element: Element) = (family == 0 || family == element.family) &&
        (group == 0 || group == element.group) && (period == 0 || period == element.period)
}

private class GridPaint {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    val digits = Array(119) { it.toString() }
    val bold: Typeface = Typeface.DEFAULT_BOLD

    fun label(canvas: Canvas, text: String, x: Float, y: Float, font: Float, color: Int,
              strong: Boolean = false, width: Float = Float.MAX_VALUE) {
        paint.color = color
        paint.typeface = if (strong) bold else Typeface.DEFAULT
        paint.textSize = font
        if (width != Float.MAX_VALUE) {
            val measured = paint.measureText(text)
            if (measured > width) paint.textSize *= width / measured
        }
        canvas.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }
}

@Composable
internal fun PeriodicGrid(
    camera: TableCamera,
    elements: List<Element>,
    names: List<String>,
    selected: Element,
    scale: Scale,
    kelvin: Int,
    highlight: Highlight,
    onHighlight: (Highlight) -> Unit,
    onPick: (Element) -> Unit,
    modifier: Modifier,
) {
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(selected, scale, highlight) {
        pulse.snapTo(0f)
        pulse.animateTo(1f, tween(620))
    }
    val pen = remember { GridPaint() }
    val density = LocalDensity.current.density
    val scheme = MaterialTheme.colorScheme
    val axisColor = scheme.onSurfaceVariant.toArgb()
    val muted = scheme.outline.toArgb()
    val faded = scheme.surfaceContainer.toArgb()
    val values = remember(elements, scale) {
        elements.map { e ->
            if (scale.layer == Layer.Families || scale.layer == Layer.Phases) e.mass
            else scale.layer.value(e)?.display() ?: "—"
        }
    }
    val compactNames = remember(names) {
        names.all { it.codePointCount(0, it.length) == 1 }
    }
    val tap by rememberUpdatedState<(Offset) -> Unit> { point ->
        val col = (point.x - camera.left) / camera.cell
        val row = (point.y - camera.top) / camera.step
        val filter = when {
            point.y < maxOf(camera.axis, camera.top) && col >= 0 && col < 18 -> Highlight(group = col.toInt() + 1)
            point.x < maxOf(camera.axis, camera.left) && row >= 0 && row < 7 -> Highlight(period = row.toInt() + 1)
            else -> null
        }
        val hit = elements.firstOrNull {
            col >= it.column && col < it.column + 1 && row >= it.row && row < it.row + 1
        }
        when {
            filter != null -> onHighlight(if (filter == highlight) Highlight() else filter)
            hit != null -> {
                if (!highlight.matches(hit)) onHighlight(Highlight())
                onPick(hit)
            }
            else -> onHighlight(Highlight())
        }
    }
    Canvas(
        modifier.onSizeChanged { camera.resize(it, 19 * density) }
            .pointerInput(camera) { detectTapGestures(onTap = { tap(it) }, onDoubleTap = camera::toggle) }
            .pointerInput(camera) {
                detectTransformGestures { center, pan, zoom, _ -> camera.transform(center, pan, zoom) }
            }
    ) {
        drawIntoCanvas { target ->
            val c = target.nativeCanvas
            val w = camera.cell
            val h = camera.step
            val x0 = camera.left
            val y0 = camera.top
            val edge = camera.axis
            val gap = min(2.2f * density, w * 0.052f)
            val radius = w * 0.17f
            val detailed = w >= 38 * density && h >= 48 * density
            val compact = !detailed && compactNames && h >= 30 * density && h > w * 1.4f
            val numbered = w >= 28 * density || compact
            val phase = pulse.value
            val axisSize = min(11 * density, w * 0.54f)
            val axisY = maxOf(edge / 2, y0 - edge * 0.7f)
            val axisX = maxOf(edge / 2, x0 - edge * 0.7f)
            for (i in 1..18) {
                val x = x0 + (i - 0.5f) * w
                if (x > edge && x < size.width) pen.label(c, pen.digits[i], x, axisY, axisSize,
                    axisColor, i == highlight.group || i == selected.group)
            }
            for (i in 1..7) {
                val y = y0 + (i - 0.5f) * h
                if (y > edge && y < size.height) pen.label(c, pen.digits[i], axisX, y, axisSize,
                    axisColor, i == highlight.period || i == selected.period)
            }
            c.save()
            c.clipRect(edge, edge, size.width, size.height)
            // Magnified tile in the natural gap above the transition metals.
            val tone = scale.tone(selected, kelvin)
            val middle = y0 + h * 1.61f
            val center = x0 + w * 7
            val unit = min(w, 32 * density)
            pen.label(c, selected.symbol, center - 1.72f * unit, middle, unit * 1.94f, tone.text, true)
            pen.label(c, names[selected.number - 1], center + unit * 1.32f, middle - unit * 0.55f,
                unit * 0.97f, tone.text, true, unit * 3.92f)
            pen.label(c, selected.mass, center + unit * 1.32f, middle + unit * 0.57f,
                unit * 0.69f, axisColor, width = unit * 3.92f)
            for (i in 0..1) {
                val range = if (i == 0) "57–71" else "89–103"
                pen.label(c, range, x0 + 2.5f * w, y0 + (5.5f + i) * h,
                    w * 0.29f, axisColor, width = w * 0.94f)
                pen.label(c, range, x0 + w, y0 + (7.88f + i) * h,
                    w * 0.48f, axisColor, width = w * 1.9f)
            }
            for (index in elements.indices) {
                val element = elements[index]
                val x = x0 + element.column * w
                val y = y0 + element.row * h
                if (x + w <= edge || y + h <= edge || x >= size.width || y >= size.height) continue
                val colors = scale.tone(element, kelvin)
                val visible = highlight.matches(element)
                val focused = element == selected && visible
                val ink = if (!visible) muted else if (focused) colors.fill else colors.text
                pen.paint.color = if (!visible) faded else if (focused) colors.text else colors.fill
                val wave = if (phase < 1f && visible) {
                    val t = (phase * 2 - (element.column + element.row) / 27f).coerceIn(0f, 1f)
                    sin(t * Math.PI).toFloat()
                } else 0f
                val lift = wave * (if (focused) 0.12f else 0.036f) * w
                c.drawRoundRect(x + gap - lift, y + gap - lift, x + w - gap + lift, y + h - gap + lift,
                    radius, radius, pen.paint)
                val cx = x + w / 2
                val font = if (detailed) min(0.42f, 0.31f * h / w) else 0.55f
                val symbolY = when {
                    detailed -> 0.38f
                    compact -> 0.47f
                    numbered -> 0.59f
                    else -> 0.5f
                }
                pen.label(c, element.symbol, cx, y + h * symbolY, w * font, ink, true, w * 0.86f)
                if (compact) {
                    pen.label(c, pen.digits[element.number], cx, y + h * 0.16f, w * 0.32f, ink)
                    pen.label(c, names[index], cx, y + h * 0.78f, w * 0.40f, ink)
                } else if (numbered) {
                    pen.label(c, pen.digits[element.number], x + 0.28f * w, y + h * 0.15f,
                        min(w * 0.21f, h * 0.16f), ink, width = w * 0.41f)
                }
                if (detailed) {
                    pen.label(c, names[index], cx, y + h * 0.63f, min(w * 0.26f, h * 0.20f), ink, width = w * 0.87f)
                    pen.label(c, values[index], cx, y + h * 0.84f, min(w * 0.21f, h * 0.16f), ink, width = w * 0.86f)
                }
            }
            c.restore()
        }
    }
}
