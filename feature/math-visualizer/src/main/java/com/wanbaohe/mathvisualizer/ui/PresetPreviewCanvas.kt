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

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.wanbaohe.mathvisualizer.model.MathCategory
import com.wanbaohe.mathvisualizer.model.MathPreset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

@Immutable
private data class PreviewPolyline(
    val points: List<Pair<Float, Float>>, // 归一化 [-1, 1]
    val depth: Float = 0.5f,
    val colorSlot: Int = 0,
)

/**
 * 瀑布流示例卡片的高性能数学预览缩略图。
 * 按预设 id 一次性采样并缓存投影线段，跟随系统主题色渲染，不占用额外 OpenGL 上下文。
 */
@Composable
fun PresetPreviewCanvas(
    preset: MathPreset,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val polylines = remember(preset.id) { buildPreviewGeometry(preset) }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val scale = min(w, h) * 0.42f

        // 柔和中心参考坐标十字
        val axisBrush = colorScheme.onSurfaceVariant.copy(alpha = 0.16f)
        drawLine(axisBrush, Offset(w * 0.08f, cy), Offset(w * 0.92f, cy), strokeWidth = 1.2f)
        drawLine(axisBrush, Offset(cx, h * 0.08f), Offset(cx, h * 0.92f), strokeWidth = 1.2f)

        val palette = listOf(colorScheme.primary, colorScheme.tertiary, colorScheme.secondary)

        val strokeWidth = when (preset.category) {
            MathCategory.SPACE_SURFACE -> 1.55f
            MathCategory.SPACE_CURVE -> 2.8f
            MathCategory.PLANE_CURVE -> 2.6f
        }

        val path = Path()
        polylines.forEach { poly ->
            if (poly.points.size < 2) return@forEach
            path.reset()
            poly.points.forEachIndexed { idx, (nx, ny) ->
                val sx = cx + nx * scale
                val sy = cy - ny * scale
                if (idx == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
            }
            val baseCol = palette[poly.colorSlot % palette.size]
            val alpha = when (preset.category) {
                MathCategory.SPACE_SURFACE -> (0.34f + 0.56f * poly.depth).coerceIn(0.28f, 0.92f)
                else -> 0.92f
            }
            val brush = if (preset.category == MathCategory.SPACE_CURVE) {
                Brush.linearGradient(
                    colors = listOf(colorScheme.primary, colorScheme.tertiary, colorScheme.secondary),
                    start = Offset(0f, h),
                    end = Offset(w, 0f),
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        baseCol.copy(alpha = alpha),
                        palette[(poly.colorSlot + 1) % palette.size].copy(alpha = alpha),
                    ),
                )
            }
            drawPath(
                path = path,
                brush = brush,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

private data class Vec3D(val x: Float, val y: Float, val z: Float)

private fun project3D(p: Vec3D, yaw: Float = 0.62f, pitch: Float = 0.44f): Triple<Float, Float, Float> {
    // 数学坐标 (x, y, z朝上) -> 投影坐标
    val cy = cos(yaw)
    val sy = sin(yaw)
    val cp = cos(pitch)
    val sp = sin(pitch)

    val rx = p.x * cy - p.y * sy
    val ry = p.x * sy + p.y * cy
    val rz = p.z

    val sx = rx
    val syProj = rz * cp - ry * sp
    val depth = ry * cp + rz * sp
    return Triple(sx, syProj, depth)
}

private fun normalizeLines3D(rawLines: List<Pair<List<Vec3D>, Int>>): List<PreviewPolyline> {
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    var minD = Float.POSITIVE_INFINITY
    var maxD = Float.NEGATIVE_INFINITY

    val projected = rawLines.map { (pts, slot) ->
        val pList = pts.map { project3D(it) }
        pList.forEach { (x, y, d) ->
            minX = min(minX, x)
            maxX = max(maxX, x)
            minY = min(minY, y)
            maxY = max(maxY, y)
            minD = min(minD, d)
            maxD = max(maxD, d)
        }
        pList to slot
    }
    if (!minX.isFinite()) return emptyList()
    val cx = (minX + maxX) * 0.5f
    val cy = (minY + maxY) * 0.5f
    val halfSpan = max(max(maxX - minX, maxY - minY) * 0.5f, 0.001f)
    val dSpan = max(maxD - minD, 0.001f)

    return projected
        .map { (pts, slot) ->
            val avgD = pts.map { it.third }.average().toFloat()
            val normD = ((avgD - minD) / dSpan).coerceIn(0f, 1f)
            PreviewPolyline(
                points = pts.map { (x, y, _) -> ((x - cx) / halfSpan) to ((y - cy) / halfSpan) },
                depth = normD,
                colorSlot = slot,
            )
        }
        .sortedBy { it.depth }
}

private fun normalizeLines2D(rawLines: List<Pair<List<Pair<Float, Float>>, Int>>): List<PreviewPolyline> {
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    rawLines.forEach { (pts, _) ->
        pts.forEach { (x, y) ->
            minX = min(minX, x)
            maxX = max(maxX, x)
            minY = min(minY, y)
            maxY = max(maxY, y)
        }
    }
    if (!minX.isFinite()) return emptyList()
    val cx = (minX + maxX) * 0.5f
    val cy = (minY + maxY) * 0.5f
    val halfSpan = max(max(maxX - minX, maxY - minY) * 0.5f, 0.001f)
    return rawLines.map { (pts, slot) ->
        PreviewPolyline(
            points = pts.map { (x, y) -> ((x - cx) / halfSpan) to ((y - cy) / halfSpan) },
            depth = 1f,
            colorSlot = slot,
        )
    }
}

private fun buildPreviewGeometry(preset: MathPreset): List<PreviewPolyline> {
    val twoPi = (2.0 * PI).toFloat()
    val pi = PI.toFloat()

    if (preset.category == MathCategory.SPACE_SURFACE) {
        val eval: (Float, Float) -> Vec3D = when (preset.id) {
            "torus" -> { u, v ->
                val uu = u * twoPi
                val vv = v * twoPi
                val r = 2f + 0.68f * cos(vv)
                Vec3D(r * cos(uu), r * sin(uu), 0.68f * sin(vv))
            }
            "hyperboloid" -> { u, v ->
                val uu = -1.2f + 2.4f * u
                val vv = v * twoPi
                Vec3D(cosh(uu) * cos(vv), 0.85f * cosh(uu) * sin(vv), sinh(uu))
            }
            "mobius" -> { u, v ->
                val uu = u * twoPi
                val vv = -0.55f + 1.1f * v
                val r = 1.6f + vv * cos(uu * 0.5f)
                Vec3D(r * cos(uu), r * sin(uu), vv * sin(uu * 0.5f))
            }
            "ellipsoid" -> { u, v ->
                val uu = 0.04f + (pi - 0.08f) * u
                val vv = v * twoPi
                Vec3D(2f * sin(uu) * cos(vv), 1.45f * sin(uu) * sin(vv), 1.15f * cos(uu))
            }
            "cylinder" -> { u, v ->
                val uu = -1.8f + 3.6f * u
                val vv = v * twoPi
                Vec3D(1.3f * cos(vv), 1.3f * sin(vv), uu)
            }
            "cone" -> { u, v ->
                val uu = 0.05f + 2.1f * u
                val vv = v * twoPi
                Vec3D(uu * cos(vv), uu * sin(vv), uu)
            }
            "saddle" -> { u, v ->
                val x = -2.2f + 4.4f * u
                val y = -2.2f + 4.4f * v
                Vec3D(x, y, 0.42f * (x * x - y * y))
            }
            "ripple" -> { u, v ->
                val x = -3.6f + 7.2f * u
                val y = -3.6f + 7.2f * v
                val r2 = x * x + y * y
                Vec3D(x, y, 2.2f * sin(2.2f * sqrt(r2)) / (1f + 0.35f * r2))
            }
            "harmonic" -> { u, v ->
                val uu = 0.05f + (pi - 0.1f) * u
                val vv = v * twoPi
                val r = 1.4f + 0.45f * sin(4f * uu) * cos(3f * vv)
                Vec3D(r * sin(uu) * cos(vv), r * sin(uu) * sin(vv), r * cos(uu))
            }
            "helicoid" -> { u, v ->
                val uu = -1.7f + 3.4f * u
                val vv = -pi + twoPi * v
                Vec3D(uu * cos(1.5f * vv), uu * sin(1.5f * vv), 0.55f * vv)
            }
            else -> { u, v -> // klein_eight
                val uu = u * twoPi
                val vv = v * twoPi
                val r = 2.2f + cos(uu * 0.5f) * sin(vv) - sin(uu * 0.5f) * sin(2f * vv)
                Vec3D(r * cos(uu), r * sin(uu), sin(uu * 0.5f) * sin(vv) + cos(uu * 0.5f) * sin(2f * vv))
            }
        }

        val lines = mutableListOf<Pair<List<Vec3D>, Int>>()
        val gridU = 11
        val gridV = 11
        val segs = 28
        for (i in 0..gridU) {
            val u = i.toFloat() / gridU
            val pts = List(segs + 1) { s -> eval(u, s.toFloat() / segs) }
            lines.add(pts to 0)
        }
        for (j in 0..gridV) {
            val v = j.toFloat() / gridV
            val pts = List(segs + 1) { s -> eval(s.toFloat() / segs, v) }
            lines.add(pts to 1)
        }
        return normalizeLines3D(lines)
    }

    if (preset.category == MathCategory.SPACE_CURVE) {
        val count = 160
        val pts = List(count + 1) { i ->
            val p = i.toFloat() / count
            when (preset.id) {
                "trefoil_knot" -> {
                    val t = p * twoPi
                    Vec3D((2f + cos(3f * t)) * cos(2f * t), (2f + cos(3f * t)) * sin(2f * t), 1.25f * sin(3f * t))
                }
                "helix" -> {
                    val t = -3f * pi + 6f * pi * p
                    Vec3D(1.6f * cos(1.5f * t), 1.6f * sin(1.5f * t), 0.32f * t)
                }
                "lissajous_3d" -> {
                    val t = p * twoPi
                    Vec3D(2f * sin(3f * t + 0.7f), 2f * sin(4f * t), 1.8f * sin(5f * t))
                }
                "conical_spiral" -> {
                    val t = p * 5f * pi
                    Vec3D(0.16f * t * cos(1.6f * t), 0.16f * t * sin(1.6f * t), 0.24f * t)
                }
                "spherical_spiral" -> {
                    val t = -pi * 0.48f + pi * 0.96f * p
                    Vec3D(2f * cos(t) * cos(8f * t), 2f * cos(t) * sin(8f * t), 2f * sin(t))
                }
                else -> { // toroidal_coil
                    val t = p * twoPi
                    val r = 2f + 0.75f * cos(9f * t)
                    Vec3D(r * cos(t), r * sin(t), 0.75f * sin(9f * t))
                }
            }
        }
        return normalizeLines3D(listOf(pts to 0))
    }

    // 平面曲线预览
    val lines2D = mutableListOf<Pair<List<Pair<Float, Float>>, Int>>()
    when (preset.id) {
        "sin_cos" -> {
            lines2D.add(List(90) { i -> val x = -5f + 10f * i / 89f; x to (1.2f * sin(x)) } to 0)
            lines2D.add(List(90) { i -> val x = -5f + 10f * i / 89f; x to cos(x) } to 1)
        }
        "polar_rose" -> {
            lines2D.add(List(160) { i ->
                val th = twoPi * i / 159f
                val r = 2.6f * cos(5f * th)
                (r * cos(th)) to (r * sin(th))
            } to 0)
        }
        "heart_implicit" -> {
            // 心形参数近似用于缩略图
            lines2D.add(List(120) { i ->
                val t = twoPi * i / 119f
                val x = 16f * sin(t).pow(3)
                val y = 13f * cos(t) - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t)
                x to y
            } to 2)
        }
        "butterfly" -> {
            lines2D.add(List(220) { i ->
                val t = 12f * pi * i / 219f
                val r = exp(cos(t)) - 2f * cos(4f * t) + sin(t / 12f).pow(5)
                (sin(t) * r) to (cos(t) * r)
            } to 1)
        }
        "lissajous_2d" -> {
            lines2D.add(List(160) { i ->
                val t = twoPi * i / 159f
                (2.5f * sin(3f * t + 0.78f)) to (2.5f * sin(4f * t))
            } to 0)
        }
        "folium" -> {
            val pts = mutableListOf<Pair<Float, Float>>()
            for (i in 0..140) {
                val t = -3.8f + 7.6f * i / 140f
                val denom = 1f + t * t * t
                if (abs(denom) > 0.22f) {
                    val x = 3f * 1.4f * t / denom
                    val y = 3f * 1.4f * t * t / denom
                    if (abs(x) < 3.6f && abs(y) < 3.6f) pts.add(x to y)
                }
            }
            lines2D.add(pts to 2)
        }
        else -> { // damped_wave
            lines2D.add(List(110) { i ->
                val x = -6f + 12f * i / 109f
                x to (2.6f * exp(-0.28f * abs(x)) * cos(2.6f * x))
            } to 0)
            lines2D.add(List(90) { i ->
                val x = -6f + 12f * i / 89f
                x to (2.6f * exp(-0.28f * abs(x)))
            } to 2)
        }
    }
    return normalizeLines2D(lines2D)
}
