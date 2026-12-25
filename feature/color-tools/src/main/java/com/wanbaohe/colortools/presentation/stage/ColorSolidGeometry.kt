/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.colortools.presentation.stage

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class ColorSolidMode {
    HSV_CYLINDER,
    HSL_DOUBLE_CONE
}

internal class ColorSolidMesh(
    val positions: FloatArray,
    val normals: FloatArray,
    val baseColors: IntArray,
    val triangles: IntArray,
    val faceNormals: FloatArray
) {
    val vertexCount: Int = positions.size / 3
    val triangleCount: Int = triangles.size / 3

    init {
        check(normals.size == positions.size)
        check(baseColors.size == vertexCount)
        check(faceNormals.size == triangles.size)
    }
}

internal object ColorSolidGeometry {
    const val SEGMENTS = 72
    private const val HSV_VALUE_BANDS = 16
    private const val HSV_TOP_RINGS = 6
    private const val HSL_CONE_RINGS = 8

    fun projectTo(
        modelX: Float,
        modelY: Float,
        modelZ: Float,
        widthPx: Float,
        heightPx: Float,
        topReservePx: Float,
        bottomReservePx: Float,
        yawDeg: Float,
        pitchDeg: Float,
        zoom: Float,
        out: FloatArray,
        offset: Int = 0
    ) {
        val yaw = yawDeg * PI / 180.0
        val pitch = pitchDeg * PI / 180.0
        val cy = cos(yaw).toFloat()
        val sy = sin(yaw).toFloat()
        val cp = cos(pitch).toFloat()
        val sp = sin(pitch).toFloat()

        val x1 = cy * modelX + sy * modelZ
        val z1 = -sy * modelX + cy * modelZ
        val yView = cp * modelY - sp * z1
        val scale = scaleFor(widthPx, heightPx, topReservePx, bottomReservePx, zoom)

        out[offset] = centerXPx(widthPx) + x1 * scale
        out[offset + 1] = centerYPx(heightPx, topReservePx, bottomReservePx) - yView * scale
    }

    fun scaleFor(
        widthPx: Float,
        heightPx: Float,
        topReservePx: Float,
        bottomReservePx: Float,
        zoom: Float
    ): Float {
        val availableHeight = (heightPx - topReservePx - bottomReservePx).coerceAtLeast(24f)
        return min(widthPx * 0.43f, availableHeight * 0.445f) * zoom
    }

    fun centerXPx(widthPx: Float): Float = widthPx * 0.5f

    fun centerYPx(heightPx: Float, topReservePx: Float, bottomReservePx: Float): Float =
        (topReservePx + heightPx - bottomReservePx) * 0.5f

    fun isCompactStageHeight(heightPx: Float, density: Float): Boolean =
        heightPx > 0f && heightPx < 185f * density

    fun showsBottomHex(heightPx: Float, density: Float): Boolean =
        heightPx >= 150f * density

    fun showsStageHint(heightPx: Float, density: Float): Boolean =
        heightPx >= 195f * density

    fun resolveTopReservePx(heightPx: Float, measuredTopOverlayPx: Float, density: Float): Float =
        if (measuredTopOverlayPx > 0f) {
            measuredTopOverlayPx + 5f * density
        } else {
            (if (isCompactStageHeight(heightPx, density)) 48f else 72f) * density
        }

    fun resolveBottomReservePx(heightPx: Float, measuredBottomOverlayPx: Float, density: Float): Float = when {
        !showsBottomHex(heightPx, density) -> 4f * density
        measuredBottomOverlayPx > 0f -> measuredBottomOverlayPx + 4f * density
        else -> 50f * density
    }

    /**
     * 返回 [hitX, hitY, hitZ, hue, saturation, valueOrLightness]；未命中色体返回 null。
     */
    fun pick(
        screenX: Float,
        screenY: Float,
        widthPx: Float,
        heightPx: Float,
        topReservePx: Float,
        bottomReservePx: Float,
        yawDeg: Float,
        pitchDeg: Float,
        zoom: Float,
        mode: ColorSolidMode
    ): FloatArray? {
        val scale = scaleFor(widthPx, heightPx, topReservePx, bottomReservePx, zoom)
        val viewX = (screenX - centerXPx(widthPx)) / scale
        val viewY = -(screenY - centerYPx(heightPx, topReservePx, bottomReservePx)) / scale

        val yaw = yawDeg * PI / 180.0
        val pitch = pitchDeg * PI / 180.0
        val cy = cos(yaw).toFloat()
        val sy = sin(yaw).toFloat()
        val cp = cos(pitch).toFloat()
        val sp = sin(pitch).toFloat()

        // 相机在视图空间 +Z 方向，沿 -Z 发射平行射线，逆变换回模型空间。
        val rayViewX = viewX
        val rayViewY = viewY
        val rayViewZ = 10f

        // Rx(-pitch) * (0, 0, -1) 的方向分量
        val dir0X = 0f
        val dir0Y = -sp
        val dir0Z = -cp

        // Ry(-yaw) * dir0
        val dirX = cy * dir0X - sy * dir0Z
        val dirY = dir0Y
        val dirZ = sy * dir0X + cy * dir0Z

        // Rx(-pitch) 作用于 view origin（z=10），再做 Ry(-yaw)
        val orig0X = rayViewX
        val orig0Y = cp * rayViewY + sp * rayViewZ
        val orig0Z = -sp * rayViewY + cp * rayViewZ

        val originX = cy * orig0X - sy * orig0Z
        val originY = orig0Y
        val originZ = sy * orig0X + cy * orig0Z

        val distance = when (mode) {
            ColorSolidMode.HSV_CYLINDER -> intersectCylinder(originX, originY, originZ, dirX, dirY, dirZ)
            ColorSolidMode.HSL_DOUBLE_CONE -> intersectDoubleCone(originX, originY, originZ, dirX, dirY, dirZ)
        } ?: return null

        val x = originX + dirX * distance
        val y = originY + dirY * distance
        val z = originZ + dirZ * distance
        val hue = ((atan2(z, x) * 180.0 / PI).toFloat() + 360f) % 360f

        return when (mode) {
            ColorSolidMode.HSV_CYLINDER -> {
                val saturation = hypot(x, z).coerceIn(0f, 1f)
                val value = (y + 0.5f).coerceIn(0f, 1f)
                floatArrayOf(x, y, z, hue, saturation, value)
            }

            ColorSolidMode.HSL_DOUBLE_CONE -> {
                val lightness = (y + 0.5f).coerceIn(0f, 1f)
                val maxRadius = (1f - abs(2f * lightness - 1f)).coerceAtLeast(0f)
                val saturation = if (maxRadius > 1e-5f) {
                    (hypot(x, z) / maxRadius).coerceIn(0f, 1f)
                } else 0f
                floatArrayOf(x, y, z, hue, saturation, lightness)
            }
        }
    }

    fun hsvToArgb(hue: Float, saturation: Float, value: Float): Int {
        val h = ((hue % 360f) + 360f) % 360f / 60f
        val s = saturation.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1f - abs((h % 2f) - 1f))
        val m = v - c
        val (r, g, b) = when {
            h < 1f -> Triple(c, x, 0f)
            h < 2f -> Triple(x, c, 0f)
            h < 3f -> Triple(0f, c, x)
            h < 4f -> Triple(0f, x, c)
            h < 5f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return packArgb(r + m, g + m, b + m)
    }

    fun hslToArgb(hue: Float, saturation: Float, lightness: Float): Int {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)
        val c = (1f - abs(2f * l - 1f)) * s
        val hp = h / 60f
        val x = c * (1f - abs((hp % 2f) - 1f))
        val m = l - c * 0.5f
        val (r, g, b) = when {
            hp < 1f -> Triple(c, x, 0f)
            hp < 2f -> Triple(x, c, 0f)
            hp < 3f -> Triple(0f, c, x)
            hp < 4f -> Triple(0f, x, c)
            hp < 5f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return packArgb(r + m, g + m, b + m)
    }

    fun buildMesh(mode: ColorSolidMode): ColorSolidMesh {
        val builder = MeshBuilder()
        when (mode) {
            ColorSolidMode.HSV_CYLINDER -> buildHsvCylinder(builder)
            ColorSolidMode.HSL_DOUBLE_CONE -> buildHslDoubleCone(builder)
        }
        return builder.build()
    }

    private fun buildHsvCylinder(builder: MeshBuilder) {
        val stride = SEGMENTS + 1
        for (band in 0..HSV_VALUE_BANDS) {
            val value = band.toFloat() / HSV_VALUE_BANDS
            val y = value - 0.5f
            for (segment in 0..SEGMENTS) {
                val hue = segment.toFloat() / SEGMENTS * 360f
                val rad = hue * PI / 180.0
                val nx = cos(rad).toFloat()
                val nz = sin(rad).toFloat()
                builder.vertex(nx, y, nz, nx, 0f, nz, hsvToArgb(hue, 1f, value))
            }
        }
        for (band in 0 until HSV_VALUE_BANDS) {
            for (segment in 0 until SEGMENTS) {
                val a = band * stride + segment
                val b = a + 1
                val c = a + stride
                val d = c + 1
                builder.quad(a, c, d, b)
            }
        }

        val topCenter = builder.vertex(0f, 0.5f, 0f, 0f, 1f, 0f, hsvToArgb(0f, 0f, 1f))
        val topRings = Array(HSV_TOP_RINGS) { IntArray(SEGMENTS) }
        for (ring in 1..HSV_TOP_RINGS) {
            val saturation = ring.toFloat() / HSV_TOP_RINGS
            for (segment in 0 until SEGMENTS) {
                val hue = segment.toFloat() / SEGMENTS * 360f
                val rad = hue * PI / 180.0
                topRings[ring - 1][segment] = builder.vertex(
                    saturation * cos(rad).toFloat(),
                    0.5f,
                    saturation * sin(rad).toFloat(),
                    0f,
                    1f,
                    0f,
                    hsvToArgb(hue, saturation, 1f)
                )
            }
        }
        for (segment in 0 until SEGMENTS) {
            val next = (segment + 1) % SEGMENTS
            builder.tri(topCenter, topRings[0][next], topRings[0][segment])
        }
        for (ring in 0 until HSV_TOP_RINGS - 1) {
            for (segment in 0 until SEGMENTS) {
                val next = (segment + 1) % SEGMENTS
                builder.quad(
                    topRings[ring][segment],
                    topRings[ring][next],
                    topRings[ring + 1][next],
                    topRings[ring + 1][segment]
                )
            }
        }

        val bottomCenter = builder.vertex(0f, -0.5f, 0f, 0f, -1f, 0f, hsvToArgb(0f, 0f, 0f))
        val bottomRing = IntArray(SEGMENTS)
        for (segment in 0 until SEGMENTS) {
            val hue = segment.toFloat() / SEGMENTS * 360f
            val rad = hue * PI / 180.0
            bottomRing[segment] = builder.vertex(
                cos(rad).toFloat(),
                -0.5f,
                sin(rad).toFloat(),
                0f,
                -1f,
                0f,
                hsvToArgb(hue, 0f, 0f)
            )
        }
        for (segment in 0 until SEGMENTS) {
            val next = (segment + 1) % SEGMENTS
            builder.tri(bottomCenter, bottomRing[segment], bottomRing[next])
        }
    }

    private fun buildHslDoubleCone(builder: MeshBuilder) {
        val normalY = 2f / sqrt(5f)
        val normalRadial = 1f / sqrt(5f)
        for (upper in listOf(true, false)) {
            val sign = if (upper) 1f else -1f
            val rings = Array(HSL_CONE_RINGS) { IntArray(SEGMENTS) }
            for (ring in 0 until HSL_CONE_RINGS) {
                val fraction = ring.toFloat() / HSL_CONE_RINGS
                val radius = 1f - fraction
                val lightness = if (upper) 0.5f + 0.5f * fraction else 0.5f - 0.5f * fraction
                val y = lightness - 0.5f
                for (segment in 0 until SEGMENTS) {
                    val hue = segment.toFloat() / SEGMENTS * 360f
                    val rad = hue * PI / 180.0
                    val cosH = cos(rad).toFloat()
                    val sinH = sin(rad).toFloat()
                    rings[ring][segment] = builder.vertex(
                        radius * cosH,
                        y,
                        radius * sinH,
                        normalRadial * cosH,
                        normalY * sign,
                        normalRadial * sinH,
                        hslToArgb(hue, 1f, lightness)
                    )
                }
            }
            for (ring in 0 until HSL_CONE_RINGS - 1) {
                for (segment in 0 until SEGMENTS) {
                    val next = (segment + 1) % SEGMENTS
                    builder.quad(
                        rings[ring][segment],
                        rings[ring][next],
                        rings[ring + 1][next],
                        rings[ring + 1][segment]
                    )
                }
            }
            val apexLightness = if (upper) 1f else 0f
            val apex = builder.vertex(
                0f,
                sign * 0.5f,
                0f,
                0f,
                sign,
                0f,
                hslToArgb(0f, 0f, apexLightness)
            )
            val lastRing = rings[HSL_CONE_RINGS - 1]
            for (segment in 0 until SEGMENTS) {
                val next = (segment + 1) % SEGMENTS
                if (upper) {
                    builder.tri(apex, lastRing[segment], lastRing[next])
                } else {
                    builder.tri(apex, lastRing[next], lastRing[segment])
                }
            }
        }
    }

    private fun intersectCylinder(
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float
    ): Float? {
        var best = Float.MAX_VALUE
        val a = dx * dx + dz * dz
        if (a > 1e-8f) {
            val b = 2f * (ox * dx + oz * dz)
            val c = ox * ox + oz * oz - 1f
            val disc = b * b - 4f * a * c
            if (disc >= 0f) {
                val root = sqrt(disc)
                for (t in listOf((-b - root) / (2f * a), (-b + root) / (2f * a))) {
                    if (t > 1e-4f && t < best) {
                        val y = oy + t * dy
                        if (y in -0.5f..0.5f) best = t
                    }
                }
            }
        }
        if (abs(dy) > 1e-7f) {
            for (planeY in listOf(-0.5f, 0.5f)) {
                val t = (planeY - oy) / dy
                if (t > 1e-4f && t < best) {
                    val x = ox + t * dx
                    val z = oz + t * dz
                    if (x * x + z * z <= 1.0001f) best = t
                }
            }
        }
        return if (best < Float.MAX_VALUE) best else null
    }

    private fun intersectDoubleCone(
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float
    ): Float? {
        var best = Float.MAX_VALUE
        for (upper in listOf(true, false)) {
            val sign = if (upper) 1f else -1f
            // r = 2 * (0.5 - sign * y)，r² = 4 * (0.5 - sign * y)²
            val a = dx * dx + dz * dz - 4f * dy * dy
            val b = 2f * (ox * dx + oz * dz) + 8f * sign * (0.5f - sign * oy) * dy
            val c = ox * ox + oz * oz - 4f * (0.5f - sign * oy) * (0.5f - sign * oy)
            val candidates = if (abs(a) < 1e-7f) {
                if (abs(b) < 1e-7f) emptyList() else listOf(-c / b)
            } else {
                val disc = b * b - 4f * a * c
                if (disc < 0f) emptyList() else {
                    val root = sqrt(disc)
                    listOf((-b - root) / (2f * a), (-b + root) / (2f * a))
                }
            }
            for (t in candidates) {
                if (t > 1e-4f && t < best) {
                    val y = oy + t * dy
                    if (y >= -0.5001f && y <= 0.5001f && (if (upper) y >= -1e-4f else y <= 1e-4f)) {
                        best = t
                    }
                }
            }
        }
        return if (best < Float.MAX_VALUE) best else null
    }

    private fun packArgb(r: Float, g: Float, b: Float): Int {
        val ri = (r.coerceIn(0f, 1f) * 255f).roundToInt()
        val gi = (g.coerceIn(0f, 1f) * 255f).roundToInt()
        val bi = (b.coerceIn(0f, 1f) * 255f).roundToInt()
        return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
    }

    private class MeshBuilder {
        private val positions = ArrayList<Float>()
        private val normals = ArrayList<Float>()
        private val colors = ArrayList<Int>()
        private val triangles = ArrayList<Int>()
        private val faceNormals = ArrayList<Float>()
        private var vertexCount = 0

        fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, color: Int): Int {
            positions.add(x)
            positions.add(y)
            positions.add(z)
            normals.add(nx)
            normals.add(ny)
            normals.add(nz)
            colors.add(color)
            return vertexCount++
        }

        fun tri(a: Int, bIn: Int, cIn: Int) {
            val pA = a * 3
            val pB = bIn * 3
            val pC = cIn * 3
            val ax = positions[pA]
            val ay = positions[pA + 1]
            val az = positions[pA + 2]
            val ux = positions[pB] - ax
            val uy = positions[pB + 1] - ay
            val uz = positions[pB + 2] - az
            val vx = positions[pC] - ax
            val vy = positions[pC + 1] - ay
            val vz = positions[pC + 2] - az

            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val centerX = (ax + positions[pB] + positions[pC]) / 3f
            val centerY = (ay + positions[pB + 1] + positions[pC + 1]) / 3f
            val centerZ = (az + positions[pB + 2] + positions[pC + 2]) / 3f
            var b = bIn
            var c = cIn
            val outwardDot = nx * centerX + ny * centerY + nz * centerZ
            if (outwardDot < 0f) {
                b = cIn
                c = bIn
                nx = -nx
                ny = -ny
                nz = -nz
            }
            val length = sqrt(nx * nx + ny * ny + nz * nz)
            require(abs(outwardDot) > 1e-8f && length > 1e-8f)
            require(centerX * centerX + centerY * centerY + centerZ * centerZ > 1e-10f)
            triangles.add(a)
            triangles.add(b)
            triangles.add(c)
            faceNormals.add(nx / length)
            faceNormals.add(ny / length)
            faceNormals.add(nz / length)
        }

        fun quad(a: Int, b: Int, c: Int, d: Int) {
            tri(a, b, c)
            tri(a, c, d)
        }

        fun build() = ColorSolidMesh(
            positions = positions.toFloatArray(),
            normals = normals.toFloatArray(),
            baseColors = colors.toIntArray(),
            triangles = triangles.toIntArray(),
            faceNormals = faceNormals.toFloatArray()
        )
    }
}
