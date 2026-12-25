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

package com.wanbaohe.blessingwall.screen

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.blessingwall.model.BlessingType
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * 祈福舞台前景轻绘制层（不拦截触摸）：
 * - 全屏粒子与体积光已下沉至 OpenGL ES 3.0 `GlBlessingRenderer`，本层仅负责三件高精度矢量工作：
 *   1. **极细祈愿周期呼吸弧 & 长按蓄力光环**：环绕圣物中心，敲击时柔和显现进度、长按时收束聚气；
 *   2. **全屏心愿微流光幕**：仅在用户写下心愿后，于两侧以极克制透明度缓升，绝不遮挡正文；
 *   3. **指尖精准连击飘字池（8 槽位零分配）**：跟随用户真实触摸坐标 `(tapNormX, tapNormY)` 上浮 `+1` / `+3` / `功德圆满`。
 */
@Composable
internal fun BlessingImmersiveForeground(
    type: BlessingType,
    isEasternStyle: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    wishPhrase: String,
    tapHighlightText: String,
    tapTrigger: Int,
    tapNormX: Float,
    tapNormY: Float,
    ritualProgress: Float,
    chargeProgress: Float,
    interactive: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animationsEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) > 0f
        }.getOrDefault(true)
    }

    val textMeasurer = rememberTextMeasurer()
    val phrasePool = remember(wishPhrase) { buildWishPhrasePool(wishPhrase) }

    val streamStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = if (isEasternStyle) 2.sp else 0.6.sp,
    )
    val floatingTapStyle = MaterialTheme.typography.titleLarge.copy(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        letterSpacing = 0.6.sp,
    )

    val measuredStreams = remember(phrasePool, isEasternStyle, streamStyle) {
        phrasePool.map { raw ->
            val display = if (isEasternStyle) toVerticalColumnText(raw) else raw
            textMeasurer.measure(
                text = display,
                style = streamStyle,
                maxLines = if (isEasternStyle) 10 else 1,
            )
        }
    }

    val streamSlots = remember(isEasternStyle) {
        buildStreamSlots(count = 12, isEasternStyle = isEasternStyle)
    }
    val tapPulses = remember(type) { Array(FLOATING_TAP_POOL_SIZE) { FloatingTapPulse() } }
    val tapWriteIndex = remember(type) { intArrayOf(0) }
    var frameClockNanos by remember(type) { mutableLongStateOf(0L) }

    val transition = rememberInfiniteTransition(label = "blessingPrayerCurtain")
    val curtainClock = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "prayerCurtainClock",
    )

    LaunchedEffect(tapTrigger, interactive) {
        if (!interactive || tapTrigger <= 0) return@LaunchedEffect
        val label = tapHighlightText.ifBlank { "+1" }
        val measured = textMeasurer.measure(
            text = label,
            style = floatingTapStyle,
            maxLines = 1,
        )
        val slotIndex = tapWriteIndex[0] % FLOATING_TAP_POOL_SIZE
        tapWriteIndex[0] += 1
        val jitter = ((slotIndex % 5) - 2) * 0.025f
        tapPulses[slotIndex].apply {
            startNanos = System.nanoTime()
            originNormX = (tapNormX + jitter).coerceIn(0.14f, 0.86f)
            originNormY = tapNormY.coerceIn(0.22f, 0.78f)
            layout = measured
        }
    }

    // 仅在有活跃飘字时驱动帧时钟，静止时零消耗
    LaunchedEffect(tapTrigger, interactive) {
        if (!interactive || tapTrigger <= 0) return@LaunchedEffect
        val durationNanos = if (animationsEnabled) FLOATING_TAP_DURATION_NANOS else 450_000_000L
        while (true) {
            val now = withFrameNanos { it }
            frameClockNanos = now
            val sysNow = System.nanoTime()
            var anyAlive = false
            for (i in tapPulses.indices) {
                val start = tapPulses[i].startNanos
                if (start > 0L && (sysNow - start) < durationNanos) {
                    anyAlive = true
                    break
                }
            }
            if (!anyAlive) break
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameClockNanos

        // 1. 极细祈愿周期呼吸弧 & 长按蓄力祈愿环
        val center = Offset(size.width * 0.5f, size.height * 0.44f)
        val baseRadius = min(size.width, size.height) * 0.34f
        if (ritualProgress > 0.001f || chargeProgress > 0.01f) {
            val arcRadius = baseRadius * (1f - chargeProgress * 0.14f)
            val topLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            if (ritualProgress > 0.001f) {
                drawArc(
                    color = accentColor.copy(alpha = 0.07f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = accentColor.copy(alpha = 0.32f),
                    startAngle = -90f,
                    sweepAngle = 360f * ritualProgress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            if (chargeProgress > 0.01f) {
                drawArc(
                    color = accentColor.copy(alpha = 0.20f + chargeProgress * 0.65f),
                    startAngle = -90f,
                    sweepAngle = 360f * chargeProgress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = (2.2f + chargeProgress * 2.2f).dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        // 2. 两侧心愿微流光幕（仅写下心愿后生效）
        if (animationsEnabled && measuredStreams.isNotEmpty()) {
            val clock = curtainClock.value
            val baseBoost = if (interactive) (0.075f + chargeProgress * 0.12f) else 0.06f
            for (i in streamSlots.indices) {
                val slot = streamSlots[i]
                val layout = measuredStreams[i % measuredStreams.size]
                val phase = (clock * slot.speedMultiplier + slot.phaseOffset) % 1f
                val edgeFade = sin(phase * PI).toFloat().coerceIn(0f, 1f)
                val alpha = (baseBoost * slot.depthAlpha * edgeFade).coerceIn(0f, 0.28f)
                if (alpha <= 0.008f) continue

                val x: Float
                val y: Float
                if (isEasternStyle) {
                    x = size.width * slot.xFraction - layout.size.width * 0.5f
                    y = size.height * (1.04f - phase * 1.14f) - layout.size.height * 0.5f
                } else {
                    x = size.width * (slot.xFraction + (phase - 0.5f) * 0.10f * slot.driftDir) -
                        layout.size.width * 0.5f
                    y = size.height * (0.94f - phase * 0.98f)
                }

                translate(left = x, top = y) {
                    scale(scale = slot.scale, pivot = Offset.Zero) {
                        drawText(
                            textLayoutResult = layout,
                            color = if (i % 3 == 0) secondaryColor.copy(alpha = alpha)
                            else accentColor.copy(alpha = alpha),
                        )
                    }
                }
            }
        }

        // 3. 跟随指尖真实落点的并发连击飘字池
        val sysNow = System.nanoTime()
        val durationNanos = if (animationsEnabled) FLOATING_TAP_DURATION_NANOS else 450_000_000L
        for (i in tapPulses.indices) {
            val pulse = tapPulses[i]
            val layout = pulse.layout ?: continue
            val elapsed = sysNow - pulse.startNanos
            if (pulse.startNanos <= 0L || elapsed < 0L || elapsed >= durationNanos) continue
            val progress = (elapsed.toFloat() / durationNanos.toFloat()).coerceIn(0f, 1f)
            val alpha = sin(progress * PI).toFloat().coerceIn(0f, 1f)
            val riseY = size.height * pulse.originNormY - progress * 92.dp.toPx() - layout.size.height * 0.5f
            val x = size.width * pulse.originNormX - layout.size.width * 0.5f
            val popScale = 0.88f + sin(progress.coerceAtMost(0.36f) / 0.36f * (PI * 0.5)).toFloat() * 0.20f
            translate(left = x, top = riseY) {
                scale(
                    scale = popScale,
                    pivot = Offset(layout.size.width * 0.5f, layout.size.height * 0.5f),
                ) {
                    drawText(
                        textLayoutResult = layout,
                        color = accentColor.copy(alpha = alpha * 0.92f),
                    )
                }
            }
        }
    }
}

private class FloatingTapPulse(
    var startNanos: Long = 0L,
    var originNormX: Float = 0.5f,
    var originNormY: Float = 0.42f,
    var layout: TextLayoutResult? = null,
)

private data class PrayerStreamSlot(
    val xFraction: Float,
    val phaseOffset: Float,
    val speedMultiplier: Float,
    val scale: Float,
    val depthAlpha: Float,
    val driftDir: Float,
)

private fun buildWishPhrasePool(wish: String): List<String> {
    val cleanWish = wish.trim()
    if (cleanWish.isEmpty()) return emptyList()
    val segments = cleanWish
        .split('，', '。', '、', '·', ',', '.', '\n', ' ')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { it.take(10) }
        .distinct()
    return segments.ifEmpty { listOf(cleanWish.take(10)) }
}

private fun toVerticalColumnText(text: String): String {
    val compact = text.replace(" ", "").take(8)
    return compact.toCharArray().joinToString("\n")
}

private fun buildStreamSlots(count: Int, isEasternStyle: Boolean): List<PrayerStreamSlot> {
    val rng = Random(if (isEasternStyle) 202601 else 202602)
    return List(count) { idx ->
        val isLeft = idx % 2 == 0
        val xFraction = if (isLeft) {
            0.07f + rng.nextFloat() * 0.16f
        } else {
            0.77f + rng.nextFloat() * 0.16f
        }
        val depth = 0.55f + rng.nextFloat() * 0.55f
        PrayerStreamSlot(
            xFraction = xFraction,
            phaseOffset = (idx.toFloat() / count) + rng.nextFloat() * 0.08f,
            speedMultiplier = 0.68f + rng.nextFloat() * 0.58f,
            scale = 0.78f + (depth - 0.55f) * 0.42f,
            depthAlpha = depth,
            driftDir = if (isLeft) 1f else -1f,
        )
    }
}

private const val FLOATING_TAP_POOL_SIZE = 8
private const val FLOATING_TAP_DURATION_NANOS = 940_000_000L
