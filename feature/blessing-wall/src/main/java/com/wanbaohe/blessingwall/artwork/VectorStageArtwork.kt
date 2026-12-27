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
 */

package com.wanbaohe.blessingwall.artwork

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.LruCache
import androidx.annotation.RawRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 高保真矢量舞台图层：
 * - 主体始终由屏幕分辨率原生 `drawPath` 直出，保留原始 SVG 配色、锐边与全部五官/发丝/衣纹细节；
 * - 天使翅膀采用「白色负空间」画法，在矢量层下方垫一层仅填充封闭负空间的象牙白背衬（不外溢轮廓、不填头顶光环），
 *   使其在浅色与深色舞台上都呈现饱满羽翼，同时描边依然锐利；
 * - 外轮廓柔影与背衬均只在后台预计算一次并缓存，逐帧绘制仅多 1~2 次贴图采样，零实时模糊开销。
 */
@Immutable
internal data class VectorStageLayers(
    val shadow: ImageBitmap,
    val backing: ImageBitmap?,
)

private data class VectorStageKey(
    val rawResId: Int,
    val dark: Boolean,
    val fillInlays: Boolean,
)

private const val STAGE_RASTER_SIZE = 768
private const val STAGE_SHADOW_BITMAP_SIZE = 384
private const val BACKING_COLOR = 0xFEFEFAF6.toInt()
private const val SHADOW_COLOR_LIGHT = 0xFF3A3026.toInt()
private const val SHADOW_COLOR_DARK = 0xFF000000.toInt()

private val vectorStageCache = LruCache<VectorStageKey, VectorStageLayers>(8)

@Composable
internal fun rememberVectorStageLayers(
    @RawRes rawResId: Int,
    document: ParsedSvgDocument?,
    isDark: Boolean,
    fillInlays: Boolean = false,
): VectorStageLayers? {
    val key = VectorStageKey(rawResId, isDark, fillInlays)
    val state = produceState<VectorStageLayers?>(
        initialValue = vectorStageCache.get(key),
        key1 = key,
        key2 = document,
    ) {
        val doc = document ?: run {
            value = null
            return@produceState
        }
        vectorStageCache.get(key)?.let {
            value = it
            return@produceState
        }
        val built = withContext(Dispatchers.Default) {
            buildVectorStageLayers(doc, isDark, fillInlays)
        }
        if (built != null) {
            vectorStageCache.put(key, built)
        }
        value = built
    }
    return state.value
}

/**
 * 矢量人物 3D 透视倾角状态：拖拽时实时跟手，松手弹性回正，短按触发弹簧轻摆。
 * 角度以 State 形式在 graphicsLayer / onDrawBehind 绘制阶段读取，逐帧旋转不触发重组。
 */
@Stable
internal class BlessingVectorTilt(
    private val scope: CoroutineScope,
    private val idlePhase: State<Float>,
    val rotX: Animatable<Float, AnimationVector1D> = Animatable(0f),
    val rotY: Animatable<Float, AnimationVector1D> = Animatable(0f),
) {
    fun effectiveRotX(idleEnabled: Boolean): Float =
        rotX.value + if (idleEnabled) cos(idlePhase.value * 0.8f) * 2.5f else 0f

    fun effectiveRotY(idleEnabled: Boolean): Float =
        rotY.value + if (idleEnabled) sin(idlePhase.value) * 4f else 0f

    private var targetX = 0f
    private var targetY = 0f
    private var dragging = false

    fun onDragStart() {
        dragging = true
        targetX = rotX.value
        targetY = rotY.value
    }

    fun onDragBy(deltaYawDeg: Float, deltaPitchDeg: Float) {
        if (!dragging) onDragStart()
        targetY = (targetY + deltaYawDeg).coerceIn(-48f, 48f)
        targetX = (targetX + deltaPitchDeg).coerceIn(-38f, 38f)
        scope.launch { rotY.snapTo(targetY) }
        scope.launch { rotX.snapTo(targetX) }
    }

    fun onDragEnd() {
        if (!dragging) return
        dragging = false
        targetX = 0f
        targetY = 0f
        scope.launch {
            rotY.animateTo(0f, spring(dampingRatio = 0.60f, stiffness = Spring.StiffnessMedium))
        }
        scope.launch {
            rotX.animateTo(0f, spring(dampingRatio = 0.60f, stiffness = Spring.StiffnessMedium))
        }
    }

    fun onTapKick() {
        if (dragging) return
        targetX = 0f
        targetY = 0f
        scope.launch {
            rotY.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.36f, stiffness = Spring.StiffnessMediumLow),
                initialVelocity = 280f,
            )
        }
        scope.launch {
            rotX.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow),
                initialVelocity = -150f,
            )
        }
    }
}

@Composable
internal fun rememberBlessingVectorTilt(key: Any?): BlessingVectorTilt {
    val scope = rememberCoroutineScope()
    val transition = rememberInfiniteTransition(label = "vectorStageIdleTilt")
    val idlePhase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 7600, easing = LinearEasing)),
        label = "vectorStageIdlePhase",
    )
    return remember(scope, key) { BlessingVectorTilt(scope, idlePhase) }
}

internal val LocalBlessingVectorTilt = staticCompositionLocalOf<BlessingVectorTilt?> { null }

internal fun Size.figureSize(onStage: Boolean, thumbnailHeight: Float = 0.64f): Float =
    if (onStage) minOf(width, height * 0.54f) * 0.85f else minOf(width * 0.98f, height * thumbnailHeight)

internal fun DrawScope.drawVectorStageFigure(
    shapes: List<CachedSvgShape>,
    layers: VectorStageLayers?,
    targetLeft: Float,
    targetTop: Float,
    figureSize: Float,
    showShadow: Boolean,
    tiltXDeg: Float = 0f,
    tiltYDeg: Float = 0f,
) {
    val dstOffset = IntOffset(targetLeft.roundToInt(), targetTop.roundToInt())
    val dstSize = IntSize(figureSize.roundToInt(), figureSize.roundToInt())
    val yawRad = tiltYDeg * (PI.toFloat() / 180f)
    val pitchRad = tiltXDeg * (PI.toFloat() / 180f)
    val sinYaw = sin(yawRad)
    val sinPitch = sin(pitchRad)

    // 按 SVG 画家绘制顺序分后/中/前三层连续切片：严格保持遮挡顺序、不切分任何路径，仅做轻微深度位移
    val parallax = figureSize * 0.032f
    val backDx = -sinYaw * parallax * 0.40f
    val backDy = sinPitch * parallax * 0.40f
    val frontDx = sinYaw * parallax * 0.55f
    val frontDy = -sinPitch * parallax * 0.55f

    val shadow = layers?.shadow
    if (showShadow && shadow != null) {
        // 投影随倾角朝反方向滑动，模拟光源固定时人物离地转动的体积感
        val shadowShiftX = (-sinYaw * figureSize * 0.03f).roundToInt()
        val shadowShiftY = (figureSize * 0.012f - sinPitch * figureSize * 0.02f).roundToInt()
        drawImage(
            image = shadow,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(shadow.width, shadow.height),
            dstOffset = IntOffset(dstOffset.x + shadowShiftX, dstOffset.y + shadowShiftY),
            dstSize = dstSize,
            filterQuality = FilterQuality.High,
        )
    }

    val backing = layers?.backing
    if (backing != null) {
        drawImage(
            image = backing,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(backing.width, backing.height),
            dstOffset = dstOffset,
            dstSize = dstSize,
            filterQuality = FilterQuality.High,
        )
    }

    val count = shapes.size
    val backEnd = (count * 0.34f).toInt().coerceIn(0, count)
    val midEnd = (count * 0.68f).toInt().coerceIn(backEnd, count)

    translate(left = backDx, top = backDy) {
        for (i in 0 until backEnd) {
            val shape = shapes[i]
            drawPath(path = shape.path, color = shape.fillColor)
        }
    }
    for (i in backEnd until midEnd) {
        val shape = shapes[i]
        drawPath(path = shape.path, color = shape.fillColor)
    }
    translate(left = frontDx, top = frontDy) {
        for (i in midEnd until count) {
            val shape = shapes[i]
            drawPath(path = shape.path, color = shape.fillColor)
        }
    }
}

private suspend fun buildVectorStageLayers(
    document: ParsedSvgDocument,
    isDark: Boolean,
    fillInlays: Boolean,
): VectorStageLayers? {
    if (document.viewBox.width <= 0f || document.viewBox.height <= 0f || document.shapes.isEmpty()) {
        return null
    }
    val n = STAGE_RASTER_SIZE
    val raster = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(raster)
    val scale = n / max(document.viewBox.width, document.viewBox.height)
    val scaledW = document.viewBox.width * scale
    val scaledH = document.viewBox.height * scale
    canvas.translate((n - scaledW) * 0.5f - document.viewBox.left * scale, (n - scaledH) * 0.5f - document.viewBox.top * scale)
    canvas.scale(scale, scale)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    for (shape in document.shapes) {
        paint.color = shape.fillColor.toArgb()
        canvas.drawPath(shape.path.asAndroidPath(), paint)
    }

    val pixels = IntArray(n * n)
    raster.getPixels(pixels, 0, n, 0, 0, n, n)
    raster.recycle()
    coroutineContext.ensureActive()

    val backMask = if (fillInlays) computeAngelBackingMask(pixels, n) else null
    coroutineContext.ensureActive()

    val backingBitmap = backMask?.let { mask ->
        val out = IntArray(n * n) { i -> if (mask[i]) BACKING_COLOR else 0 }
        Bitmap.createBitmap(out, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    val shadowBitmap = buildShadowBitmap(pixels, backMask, n, isDark).asImageBitmap()
    coroutineContext.ensureActive()
    return VectorStageLayers(shadow = shadowBitmap, backing = backingBitmap)
}

// Flood fill exterior over near-transparent pixels so anti-aliased feather outlines act as walls;
// backing only lives inside non-exterior pixels and never dilates into exterior background.
private fun computeAngelBackingMask(pixels: IntArray, n: Int): BooleanArray {
    val total = n * n
    val exterior = BooleanArray(total)
    val queue = IntArray(total)
    var head = 0
    var tail = 0

    fun visit(i: Int) {
        if (i in 0 until total && !exterior[i] && (pixels[i] ushr 24) < 16) {
            exterior[i] = true
            queue[tail++] = i
        }
    }

    for (x in 0 until n) {
        visit(x)
        visit((n - 1) * n + x)
    }
    for (y in 0 until n) {
        visit(y * n)
        visit(y * n + n - 1)
    }
    while (head < tail) {
        val i = queue[head++]
        val x = i % n
        if (x > 0) visit(i - 1)
        if (x < n - 1) visit(i + 1)
        if (i >= n) visit(i - n)
        if (i + n < total) visit(i + n)
    }

    fun inHaloSkip(x: Int, y: Int): Boolean =
        y < n * 0.15f && x > n * 0.30f && x < n * 0.70f

    var mask = BooleanArray(total)
    for (y in 0 until n) {
        for (x in 0 until n) {
            val i = y * n + x
            if (!exterior[i] && !inHaloSkip(x, y)) mask[i] = true
        }
    }

    // Dilate up to 3px strictly within non-exterior pixels so backing underlaps vector outlines cleanly.
    repeat(3) {
        val next = mask.copyOf()
        for (y in 1 until n - 1) {
            val row = y * n
            for (x in 1 until n - 1) {
                val i = row + x
                if (!mask[i]) continue
                if (!exterior[i - 1] && !inHaloSkip(x - 1, y)) next[i - 1] = true
                if (!exterior[i + 1] && !inHaloSkip(x + 1, y)) next[i + 1] = true
                if (!exterior[i - n] && !inHaloSkip(x, y - 1)) next[i - n] = true
                if (!exterior[i + n] && !inHaloSkip(x, y + 1)) next[i + n] = true
            }
        }
        mask = next
    }

    for (y in 0 until n) {
        for (x in 0 until n) {
            if (inHaloSkip(x, y)) mask[y * n + x] = false
        }
    }
    return mask
}

private fun buildShadowBitmap(
    pixels: IntArray,
    backMask: BooleanArray?,
    n: Int,
    isDark: Boolean,
): Bitmap {
    val field = FloatArray(n * n) { i ->
        if (backMask != null && backMask[i]) 1f else (pixels[i] ushr 24) / 255f
    }
    val scratch = FloatArray(n * n)
    val radius = (n * 0.012f).roundToInt().coerceAtLeast(1)

    // Two separable box passes approximate a smooth Gaussian falloff; result stays in field.
    repeat(2) {
        for (y in 0 until n) {
            val row = y * n
            var sum = 0f
            for (x in -radius until n) {
                if (x + radius < n) sum += field[row + x + radius]
                if (x > radius) sum -= field[row + x - radius - 1]
                if (x >= 0) scratch[row + x] = sum / (2 * radius + 1)
            }
        }
        for (x in 0 until n) {
            var sum = 0f
            for (y in -radius until n) {
                if (y + radius < n) sum += scratch[(y + radius) * n + x]
                if (y > radius) sum -= scratch[(y - radius - 1) * n + x]
                if (y >= 0) field[y * n + x] = sum / (2 * radius + 1)
            }
        }
    }

    // Downsample with box average: shadow is pure low-frequency falloff, quarter-size bitmap is ample.
    val outN = STAGE_SHADOW_BITMAP_SIZE
    val step = (n / outN).coerceAtLeast(1)
    val out = IntArray(outN * outN)
    val baseRgb = if (isDark) SHADOW_COLOR_DARK else SHADOW_COLOR_LIGHT
    val strength = if (isDark) 0.45f else 0.16f
    for (oy in 0 until outN) {
        for (ox in 0 until outN) {
            var acc = 0f
            var count = 0
            for (dy in 0 until step) {
                val sy = (oy * step + dy).coerceAtMost(n - 1)
                for (dx in 0 until step) {
                    val sx = (ox * step + dx).coerceAtMost(n - 1)
                    acc += field[sy * n + sx]
                    count++
                }
            }
            val a = ((acc / count) * strength).coerceIn(0f, 1f)
            out[oy * outN + ox] = ((a * 255f).roundToInt() shl 24) or (baseRgb and 0x00FFFFFF)
        }
    }
    return Bitmap.createBitmap(out, outN, outN, Bitmap.Config.ARGB_8888)
}
