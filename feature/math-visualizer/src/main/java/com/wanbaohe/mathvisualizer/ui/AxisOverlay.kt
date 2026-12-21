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

package com.wanbaohe.mathvisualizer.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.mathvisualizer.model.AxisOverlayState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * 叠加在全屏 GL 画布上的超轻文字刻度与 3D 轴标层（避免 GL 字体锯齿，完美跟随系统主题色）。
 */
@Composable
fun AxisOverlay(
    overlay: AxisOverlayState,
    showAxes: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!showAxes) return

    val colorScheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val tickTextPx = with(density) { 11.sp.toPx() }
    val axisLabelPx = with(density) { 12.5.sp.toPx() }
    val padPx = with(density) { 8.dp.toPx() }

    val tickPaint = remember(tickTextPx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tickTextPx
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
    }
    val axisPaint = remember(axisLabelPx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = axisLabelPx
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }

    val tickColor = colorScheme.onSurfaceVariant.copy(alpha = 0.72f).toArgb()
    val xColor = colorScheme.primary.toArgb()
    val yColor = colorScheme.tertiary.toArgb()
    val zColor = colorScheme.secondary.toArgb()

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val canvas = drawContext.canvas.nativeCanvas

        if (overlay.is3D) {
            fun drawAxisBadge(label: String, nx: Float, ny: Float, color: Int) {
                if (nx !in 0.04f..0.96f || ny !in 0.08f..0.92f) return
                axisPaint.color = color
                canvas.drawText(label, nx * w, ny * h + axisLabelPx * 0.35f, axisPaint)
            }
            drawAxisBadge("X", overlay.xEndNormX, overlay.xEndNormY, xColor)
            drawAxisBadge("Y", overlay.yEndNormX, overlay.yEndNormY, yColor)
            drawAxisBadge("Z", overlay.zEndNormX, overlay.zEndNormY, zColor)
            return@Canvas
        }

        // 2D 清晰刻度标注
        val spanX = (overlay.maxX - overlay.minX).coerceAtLeast(1e-4f)
        val spanY = (overlay.maxY - overlay.minY).coerceAtLeast(1e-4f)
        val step = overlay.gridStep2D.coerceAtLeast(1e-3f)

        val originSx = ((0f - overlay.minX) / spanX) * w
        val originSy = ((overlay.maxY - 0f) / spanY) * h
        val xLabelY = (originSy + tickTextPx + padPx * 0.6f).coerceIn(h * 0.14f, h * 0.86f)
        val yLabelX = (originSx + padPx * 1.9f).coerceIn(w * 0.08f, w * 0.92f)

        tickPaint.color = tickColor

        val startKx = ceil((overlay.minX / step).toDouble()).toInt()
        val endKx = floor((overlay.maxX / step).toDouble()).toInt()
        if (endKx - startKx <= 32) {
            for (k in startKx..endKx) {
                if (k == 0) continue
                val v = k * step
                val sx = ((v - overlay.minX) / spanX) * w
                if (sx > w * 0.05f && sx < w * 0.95f) {
                    canvas.drawText(formatTick(v), sx, xLabelY, tickPaint)
                }
            }
        }

        val startKy = ceil((overlay.minY / step).toDouble()).toInt()
        val endKy = floor((overlay.maxY / step).toDouble()).toInt()
        if (endKy - startKy <= 32) {
            for (k in startKy..endKy) {
                if (k == 0) continue
                val v = k * step
                val sy = ((overlay.maxY - v) / spanY) * h
                if (sy > h * 0.14f && sy < h * 0.86f) {
                    canvas.drawText(formatTick(v), yLabelX, sy + tickTextPx * 0.35f, tickPaint)
                }
            }
        }

        // X / Y 轴标识（留出顶部悬浮分段栏安全区）
        axisPaint.color = xColor
        canvas.drawText("x", w - padPx * 2.2f, (originSy - padPx).coerceIn(h * 0.20f, h * 0.80f), axisPaint)
        axisPaint.color = yColor
        canvas.drawText("y", (originSx + padPx * 1.8f).coerceIn(w * 0.08f, w * 0.92f), h * 0.20f, axisPaint)
    }
}

private fun formatTick(value: Float): String {
    val rounded = kotlin.math.round(value)
    return if (abs(value - rounded) < 1e-3f) {
        rounded.toInt().toString()
    } else if (abs(value) >= 1f) {
        String.format(Locale.US, "%.1f", value)
    } else {
        String.format(Locale.US, "%.2f", value)
    }
}
